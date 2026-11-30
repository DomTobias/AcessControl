package br.com.accesscontrol.call

import android.os.SystemClock
import br.com.accesscontrol.call.telecom.TelecomBridge
import br.com.accesscontrol.diag.AcLog
import br.com.accesscontrol.diag.Perf
import br.com.accesscontrol.door.DoorController
import br.com.accesscontrol.history.HistoryEntry
import br.com.accesscontrol.history.HistoryRepository
import br.com.accesscontrol.history.HistoryResult
import br.com.accesscontrol.media.AudioRouting
import br.com.accesscontrol.media.Ringer
import br.com.accesscontrol.security.ProvisionedConfig
import br.com.accesscontrol.sip.SipCallEvent
import br.com.accesscontrol.sip.SipEngine
import android.view.Surface
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Executa a máquina de estados ([CallReducer]) e seus efeitos. A UI só observa [state]
 * e chama as ações públicas — nunca a biblioteca SIP.
 * Tudo roda na main thread (scope com Dispatchers.Main.immediate).
 */
class CallManager(
    private val scope: CoroutineScope,
    private val engine: SipEngine,
    private val ringer: Ringer,
    private val audio: AudioRouting,
    private val door: DoorController,
    private val history: HistoryRepository,
    private val telecom: TelecomBridge,
    private val ui: CallUi,
    private val config: () -> ProvisionedConfig?,
) {
    /** Ações de interface/sistema que o gerenciador dispara (notificação, tela cheia, FGS). */
    interface CallUi {
        fun showIncoming(callId: String)
        fun callActive(callId: String)
        fun callEnded(callId: String)
    }

    private val _state = MutableStateFlow<CallState>(CallState.Idle)
    val state: StateFlow<CallState> = _state.asStateFlow()
    private var ticker: Job? = null

    init {
        scope.launch {
            engine.events.collect { ev ->
                val now = SystemClock.elapsedRealtime()
                when (ev) {
                    is SipCallEvent.Incoming -> {
                        val timeout = (config()?.ringTimeoutSec ?: 30) * 1000L
                        dispatch(CallEvent.Incoming(ev.callId, now, timeout))
                    }
                    is SipCallEvent.Connected -> dispatch(CallEvent.Connected(ev.callId))
                    is SipCallEvent.MediaReady -> {
                        AcLog.i(AcLog.MEDIA, "Mídia ativa (vídeo=${ev.hasVideo})")
                        dispatch(CallEvent.MediaReady(ev.callId))
                    }
                    is SipCallEvent.FirstVideoFrame -> {
                        Perf.since(Perf.INVITE, "INVITE → primeiro quadro de vídeo (${ev.width}x${ev.height})")
                        dispatch(CallEvent.FirstFrame(ev.callId, ev.width, ev.height))
                    }
                    is SipCallEvent.Ended -> dispatch(CallEvent.Ended(ev.callId, now))
                }
            }
        }
    }

    // --------------------------------------------------------------- ações da UI

    fun toggleRingSound() = dispatch(CallEvent.ToggleRingSound)
    fun toggleListen() { Perf.mark(Perf.AUDIO_REQ); dispatch(CallEvent.ToggleListen) }
    fun toggleTalk() { Perf.mark(Perf.AUDIO_REQ); dispatch(CallEvent.ToggleTalk) }
    fun askOpen() = dispatch(CallEvent.AskOpen)
    fun cancelOpen() = dispatch(CallEvent.CancelOpen)
    fun confirmOpen() { Perf.mark(Perf.DOOR_CONFIRM); dispatch(CallEvent.ConfirmOpen) }
    fun decline() = dispatch(CallEvent.Decline)
    fun dismissResult() = dispatch(CallEvent.Dismiss)
    fun systemBusy(callId: String) = dispatch(CallEvent.SystemBusy(callId, SystemClock.elapsedRealtime()))

    fun attachVideo(surface: Surface?) {
        val s = _state.value as? CallState.Ringing ?: return
        engine.setVideoSurface(s.call.callId, surface)
    }

    fun audioLevel(): Int {
        val s = _state.value as? CallState.Ringing ?: return 0
        return if (s.call.listening) engine.rxLevel(s.call.callId) else 0
    }

    // --------------------------------------------------------------- núcleo

    @Synchronized
    fun dispatch(event: CallEvent) {
        val before = _state.value
        val t = CallReducer.reduce(before, event)
        _state.value = t.state
        if (before::class != t.state::class) AcLog.i(AcLog.CALL, "Estado: ${name(before)} → ${name(t.state)} (${event.javaClass.simpleName})")
        t.effects.forEach(::run)
        manageTicker(t.state)
    }

    private fun run(effect: CallEffect) {
        when (effect) {
            is CallEffect.Ringing180 -> engine.ringing(effect.callId)
            is CallEffect.AnswerSilently -> {
                audio.enterCall()
                engine.answerSilently(effect.callId)
                telecom.markActive(effect.callId)
                ui.callActive(effect.callId)
            }
            is CallEffect.Reject -> {
                AcLog.i(AcLog.CALL, "Chamada ${effect.callId} recusada (${if (effect.busy) "486 ocupado" else "603"})")
                engine.reject(effect.callId, effect.busy)
            }
            is CallEffect.Hangup -> if (effect.delayMs <= 0) engine.hangup(effect.callId) else scope.launch {
                delay(effect.delayMs)       // espera o fim da transmissão do DTMF antes do BYE
                engine.hangup(effect.callId)
            }
            is CallEffect.SetAudio -> engine.setAudio(effect.callId, effect.speaker, effect.mic)
            CallEffect.StartRinger -> ringer.start()
            CallEffect.StopRinger -> ringer.stop()
            is CallEffect.SendDoorCommand -> scope.launch {
                val r = door.open(effect.callId)
                dispatch(CallEvent.DoorResult(effect.callId, r.success, r.message, r.hangupDelayMs))
            }
            is CallEffect.ShowCallUi -> {
                telecom.reportIncoming(effect.callId)
                ui.showIncoming(effect.callId)
            }
            is CallEffect.Record -> record(effect)
            is CallEffect.Release -> {
                ringer.stop()
                audio.leaveCall()
                telecom.end(effect.callId)
                door.forget(effect.callId)
                ui.callEnded(effect.callId)
            }
        }
    }

    private fun record(e: CallEffect.Record) {
        val cfg = config()
        val result = when (e.outcome) {
            Outcome.DOOR_COMMAND_SENT, Outcome.DOOR_OPEN_CONFIRMED -> HistoryResult.AUTHORIZED
            Outcome.DECLINED -> HistoryResult.DENIED
            Outcome.MISSED, Outcome.REMOTE_ENDED, Outcome.BUSY -> HistoryResult.EXPIRED
        }
        val detail = when (e.outcome) {
            Outcome.REMOTE_ENDED -> "Encerrada pelo vídeo porteiro"
            Outcome.BUSY -> "Celular ocupado em outra ligação"
            Outcome.DOOR_COMMAND_SENT -> "Comando enviado (sem confirmação do equipamento)"
            else -> null
        }
        val wallClockStart = System.currentTimeMillis() - (SystemClock.elapsedRealtime() - e.atMs)
        history.add(
            HistoryEntry(
                atMs = wallClockStart,
                result = result,
                durationSec = e.durationSec,
                extension = cfg?.extension ?: "",
                doorName = cfg?.doorName ?: "",
                confirmed = e.outcome == Outcome.DOOR_OPEN_CONFIRMED,
                detail = detail,
            )
        )
        AcLog.i(AcLog.CALL, "Histórico: $result (${e.durationSec} s)")
    }

    private fun manageTicker(s: CallState) {
        if (s is CallState.Ringing) {
            if (ticker?.isActive == true) return
            ticker = scope.launch {
                while (isActive) {
                    delay(250)
                    dispatch(CallEvent.Tick(SystemClock.elapsedRealtime()))
                }
            }
        } else {
            ticker?.cancel()
            ticker = null
        }
    }

    private fun name(s: CallState) = when (s) {
        CallState.Idle -> "Idle"
        is CallState.Ringing -> "Chamando"
        is CallState.Finished -> "Fim(${s.outcome})"
    }
}
