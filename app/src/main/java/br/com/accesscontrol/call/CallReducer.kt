package br.com.accesscontrol.call

/**
 * Máquina de estados da chamada — função pura (sem Android), testada em CallReducerTest.
 *
 * Fluxo aprovado (docs/analise/05-video-antes-decisao.md):
 * INVITE → 180 + toque local + tela 3 → 200 OK silencioso (vídeo chega já) →
 * Ouvir/Falar só mudam o áudio local → Abrir porta (confirmação) → DTMF → "Comando enviado" → BYE.
 */

enum class Outcome {
    /** DTMF de abertura enviado. Não há confirmação do equipamento nesta versão. */
    DOOR_COMMAND_SENT,
    /** Abertura confirmada por retorno real do equipamento (reservado; não há fonte de retorno ainda). */
    DOOR_OPEN_CONFIRMED,
    DECLINED,
    MISSED,
    /** O vídeo porteiro encerrou antes de uma decisão. */
    REMOTE_ENDED,
    /** Sistema recusou (ex.: outra ligação em andamento no celular). */
    BUSY,
}

sealed interface DoorPhase {
    data object Idle : DoorPhase
    data object Sending : DoorPhase
    data object Sent : DoorPhase
    data class Failed(val message: String) : DoorPhase
}

data class ActiveCall(
    val callId: String,
    val startedAtMs: Long,
    val deadlineMs: Long,
    val nowMs: Long,
    val connected: Boolean = false,
    val mediaReady: Boolean = false,
    val videoVisible: Boolean = false,
    /** Largura/altura do vídeo recebido (para manter a proporção na tela). */
    val videoAspect: Float? = null,
    val ringOn: Boolean = true,
    val listening: Boolean = false,
    val talking: Boolean = false,
    val confirmSheet: Boolean = false,
    val door: DoorPhase = DoorPhase.Idle,
) {
    val secondsLeft: Int get() = ((deadlineMs - nowMs).coerceAtLeast(0) + 999).toInt() / 1000
    /** "Abrir porta" só com chamada estabelecida e sem envio em curso. */
    val canOpen: Boolean get() = connected && door !is DoorPhase.Sending && door !is DoorPhase.Sent
}

sealed interface CallState {
    data object Idle : CallState
    data class Ringing(val call: ActiveCall) : CallState
    data class Finished(val callId: String, val outcome: Outcome, val durationSec: Int) : CallState
}

sealed interface CallEvent {
    data class Incoming(val callId: String, val nowMs: Long, val timeoutMs: Long) : CallEvent
    data class Connected(val callId: String) : CallEvent
    data class MediaReady(val callId: String) : CallEvent
    data class FirstFrame(val callId: String, val width: Int = 0, val height: Int = 0) : CallEvent
    data class Tick(val nowMs: Long) : CallEvent
    data object ToggleRingSound : CallEvent
    data object ToggleListen : CallEvent
    data object ToggleTalk : CallEvent
    data object AskOpen : CallEvent
    data object CancelOpen : CallEvent
    data object ConfirmOpen : CallEvent
    data class DoorResult(val callId: String, val success: Boolean, val message: String?, val hangupDelayMs: Long) : CallEvent
    data object Decline : CallEvent
    data class Ended(val callId: String, val nowMs: Long) : CallEvent
    data class SystemBusy(val callId: String, val nowMs: Long) : CallEvent
    data object Dismiss : CallEvent
}

sealed interface CallEffect {
    data class Ringing180(val callId: String) : CallEffect
    data class AnswerSilently(val callId: String) : CallEffect
    data class Reject(val callId: String, val busy: Boolean) : CallEffect
    data class Hangup(val callId: String, val delayMs: Long = 0) : CallEffect
    data class SetAudio(val callId: String, val speaker: Boolean, val mic: Boolean) : CallEffect
    data object StartRinger : CallEffect
    data object StopRinger : CallEffect
    data class SendDoorCommand(val callId: String) : CallEffect
    data class ShowCallUi(val callId: String) : CallEffect
    data class Record(val outcome: Outcome, val durationSec: Int, val atMs: Long) : CallEffect
    data class Release(val callId: String) : CallEffect
}

data class Transition(val state: CallState, val effects: List<CallEffect> = emptyList())

object CallReducer {
    const val MSG_NOT_CONNECTED = "A chamada ainda não foi estabelecida. Aguarde o vídeo e tente novamente."

    fun reduce(state: CallState, event: CallEvent): Transition {
        if (event is CallEvent.Incoming) return incoming(state, event)
        if (event is CallEvent.Dismiss) return Transition(if (state is CallState.Ringing) state else CallState.Idle)

        val ringing = state as? CallState.Ringing
        if (ringing == null) {
            // Após o término, só limpamos recursos (BYE/Ended tardio etc.).
            if (event is CallEvent.Ended && state is CallState.Finished && state.callId == event.callId) {
                return Transition(state, listOf(CallEffect.Release(event.callId)))
            }
            return Transition(state)
        }
        val c = ringing.call
        val id = c.callId

        return when (event) {
            is CallEvent.Connected -> if (event.callId == id) Transition(CallState.Ringing(c.copy(connected = true))) else Transition(state)
            is CallEvent.MediaReady -> if (event.callId == id) Transition(CallState.Ringing(c.copy(mediaReady = true, connected = true))) else Transition(state)
            is CallEvent.FirstFrame -> if (event.callId == id) {
                val aspect = if (event.width > 0 && event.height > 0) event.width.toFloat() / event.height else null
                Transition(CallState.Ringing(c.copy(videoVisible = true, videoAspect = aspect)))
            } else Transition(state)

            is CallEvent.Tick -> {
                val now = c.copy(nowMs = event.nowMs)
                val busyWithDoor = c.door is DoorPhase.Sending || c.door is DoorPhase.Sent
                if (event.nowMs >= c.deadlineMs && !busyWithDoor) finish(now, Outcome.MISSED, hangup = true)
                else Transition(CallState.Ringing(now))
            }

            CallEvent.ToggleRingSound -> {
                val on = !c.ringOn
                Transition(CallState.Ringing(c.copy(ringOn = on)), listOf(if (on) CallEffect.StartRinger else CallEffect.StopRinger))
            }

            CallEvent.ToggleListen -> {
                val listen = !c.listening
                val talk = if (listen) c.talking else false   // desligar Ouvir também fecha o microfone
                val n = c.copy(listening = listen, talking = talk, ringOn = if (listen) false else c.ringOn)
                Transition(CallState.Ringing(n), buildList {
                    if (listen) add(CallEffect.StopRinger)
                    add(CallEffect.SetAudio(id, speaker = listen, mic = talk))
                })
            }

            CallEvent.ToggleTalk -> {
                val talk = !c.talking
                val listen = if (talk) true else c.listening      // Falar liga também o áudio
                val n = c.copy(talking = talk, listening = listen, ringOn = if (talk) false else c.ringOn)
                Transition(CallState.Ringing(n), buildList {
                    if (talk) add(CallEffect.StopRinger)
                    add(CallEffect.SetAudio(id, speaker = listen, mic = talk))
                })
            }

            CallEvent.AskOpen ->
                if (c.door is DoorPhase.Sending || c.door is DoorPhase.Sent) Transition(state)
                else Transition(CallState.Ringing(c.copy(confirmSheet = true)))

            CallEvent.CancelOpen -> Transition(CallState.Ringing(c.copy(confirmSheet = false)))

            CallEvent.ConfirmOpen -> when {
                c.door is DoorPhase.Sending || c.door is DoorPhase.Sent -> Transition(CallState.Ringing(c.copy(confirmSheet = false)))
                !c.connected -> Transition(CallState.Ringing(c.copy(confirmSheet = false, door = DoorPhase.Failed(MSG_NOT_CONNECTED))))
                else -> Transition(
                    CallState.Ringing(c.copy(confirmSheet = false, door = DoorPhase.Sending, ringOn = false)),
                    listOf(CallEffect.StopRinger, CallEffect.SendDoorCommand(id)),
                )
            }

            is CallEvent.DoorResult -> when {
                event.callId != id -> Transition(state)
                event.success -> {
                    val sent = c.copy(door = DoorPhase.Sent)
                    val t = finish(sent, Outcome.DOOR_COMMAND_SENT, hangup = false)
                    t.copy(effects = t.effects + CallEffect.Hangup(id, event.hangupDelayMs))
                }
                else -> Transition(CallState.Ringing(c.copy(door = DoorPhase.Failed(event.message ?: "Falha ao enviar o comando."))))
            }

            CallEvent.Decline -> finish(c, Outcome.DECLINED, hangup = true)

            is CallEvent.Ended ->
                if (event.callId == id) finish(c.copy(nowMs = event.nowMs), Outcome.REMOTE_ENDED, hangup = false) else Transition(state)

            is CallEvent.SystemBusy ->
                if (event.callId == id) {
                    val t = finish(c.copy(nowMs = event.nowMs), Outcome.BUSY, hangup = false)
                    t.copy(effects = listOf(CallEffect.Reject(id, busy = true)) + t.effects)
                } else Transition(state)
        }
    }

    private fun incoming(state: CallState, e: CallEvent.Incoming): Transition {
        if (state is CallState.Ringing) {
            // Uma chamada por vez: a segunda recebe 486 Busy Here.
            return Transition(state, listOf(CallEffect.Reject(e.callId, busy = true)))
        }
        val call = ActiveCall(callId = e.callId, startedAtMs = e.nowMs, deadlineMs = e.nowMs + e.timeoutMs, nowMs = e.nowMs)
        return Transition(
            CallState.Ringing(call),
            listOf(
                CallEffect.Ringing180(e.callId),
                CallEffect.StartRinger,
                CallEffect.ShowCallUi(e.callId),
                CallEffect.AnswerSilently(e.callId),
            ),
        )
    }

    private fun finish(c: ActiveCall, outcome: Outcome, hangup: Boolean): Transition {
        val dur = ((c.nowMs - c.startedAtMs).coerceAtLeast(0) / 1000).toInt()
        return Transition(
            CallState.Finished(c.callId, outcome, dur),
            buildList {
                add(CallEffect.StopRinger)
                add(CallEffect.SetAudio(c.callId, speaker = false, mic = false))
                if (hangup) add(CallEffect.Hangup(c.callId))
                add(CallEffect.Record(outcome, dur, c.startedAtMs))
                if (outcome != Outcome.DOOR_COMMAND_SENT) add(CallEffect.Release(c.callId))
            },
        )
    }
}
