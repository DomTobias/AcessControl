package br.com.accesscontrol.sip

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.view.Surface
import br.com.accesscontrol.diag.AcLog
import br.com.accesscontrol.diag.Perf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.sin

/**
 * Chamadas simuladas — SOMENTE no build de debug ("Simular chamada").
 * Percorre o mesmo fluxo do app (máquina de estados, toque, UI, histórico, DTMF)
 * sem rede: desenha um quadro de teste na superfície de vídeo e aceita DTMF.
 */
class SimulatedSipEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _events = MutableSharedFlow<SipCallEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<SipCallEvent> = _events
    private val seq = AtomicInteger()
    private val calls = ConcurrentHashMap<String, Sim>()

    private class Sim(var surface: Surface? = null, var render: Job? = null, var speaker: Boolean = false, var firstFrame: Boolean = false)

    fun owns(callId: String) = callId.startsWith(PREFIX)

    fun simulateIncoming() {
        val id = PREFIX + seq.incrementAndGet()
        calls[id] = Sim()
        Perf.mark(Perf.INVITE)
        AcLog.i(AcLog.SIP, "[SIM] INVITE recebido ($id)")
        _events.tryEmit(SipCallEvent.Incoming(id, "sip:simulador@local", offersVideo = true))
    }

    fun answerSilently(callId: String) {
        val s = calls[callId] ?: return
        scope.launch {
            delay(80)
            _events.emit(SipCallEvent.Connected(callId))
            delay(40)
            _events.emit(SipCallEvent.MediaReady(callId, hasVideo = true))
            startRender(callId, s)
        }
    }

    fun end(callId: String) {
        val s = calls.remove(callId) ?: return
        s.render?.cancel()
        _events.tryEmit(SipCallEvent.Ended(callId, 200, "Encerrada"))
    }

    fun setAudio(callId: String, speaker: Boolean) { calls[callId]?.speaker = speaker }

    fun rxLevel(callId: String): Int {
        val s = calls[callId] ?: return 0
        if (!s.speaker) return 0
        val t = System.currentTimeMillis() / 90.0
        return (60 + 180 * abs(sin(t))).toInt()
    }

    fun setSurface(callId: String, surface: Surface?) {
        val s = calls[callId] ?: return
        s.surface = surface
        if (surface != null && s.render == null) startRender(callId, s)
    }

    suspend fun sendDtmf(callId: String, digits: String): Result<Unit> {
        if (!calls.containsKey(callId)) return Result.failure(IllegalStateException("Chamada encerrada."))
        delay(30)
        AcLog.i(AcLog.DOOR, "[SIM] DTMF recebido pelo simulador (${digits.length} dígitos)")
        return Result.success(Unit)
    }

    private fun startRender(callId: String, s: Sim) {
        if (s.render != null) return
        s.render = scope.launch {
            val bg = Paint().apply { color = Color.rgb(8, 9, 11) }
            val fg = Paint().apply { color = Color.rgb(42, 48, 56); isAntiAlias = true }
            val bar = Paint().apply { color = Color.argb(40, 255, 255, 255) }
            val txt = Paint().apply {
                color = Color.rgb(154, 161, 172); textSize = 34f; isAntiAlias = true; typeface = Typeface.MONOSPACE
            }
            var y = 0f
            while (isActive) {
                val surface = s.surface
                if (surface != null && surface.isValid) {
                    runCatching {
                        val c = surface.lockCanvas(null)
                        try {
                            val w = c.width.toFloat(); val h = c.height.toFloat()
                            c.drawRect(0f, 0f, w, h, bg)
                            c.drawCircle(w / 2, h * 0.38f, h * 0.16f, fg)
                            c.drawOval(w / 2 - h * 0.32f, h * 0.62f, w / 2 + h * 0.32f, h * 1.3f, fg)
                            y = (y + h / 60f) % h
                            c.drawRect(0f, y, w, y + 30f, bar)
                            c.drawText("SIMULAÇÃO", 24f, h - 70f, txt)
                        } finally {
                            surface.unlockCanvasAndPost(c)
                        }
                        if (!s.firstFrame) {
                            s.firstFrame = true
                            _events.emit(SipCallEvent.FirstVideoFrame(callId, 640, 480))
                        }
                    }
                }
                delay(66)
            }
        }
    }

    companion object { const val PREFIX = "sim-" }
}

/** Encaminha chamadas "sim-*" ao simulador e as demais ao motor real. */
class RoutingSipEngine(private val real: SipEngine, val simulator: SimulatedSipEngine) : SipEngine by real {
    private val merged = MutableSharedFlow<SipCallEvent>(extraBufferCapacity = 64)
    override val events: SharedFlow<SipCallEvent> = merged

    init {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        scope.launch { real.events.collect { merged.emit(it) } }
        scope.launch { simulator.events.collect { merged.emit(it) } }
    }

    override fun ringing(callId: String) { if (!simulator.owns(callId)) real.ringing(callId) }
    override fun answerSilently(callId: String) =
        if (simulator.owns(callId)) simulator.answerSilently(callId) else real.answerSilently(callId)
    override fun reject(callId: String, busy: Boolean) =
        if (simulator.owns(callId)) simulator.end(callId) else real.reject(callId, busy)
    override fun hangup(callId: String) =
        if (simulator.owns(callId)) simulator.end(callId) else real.hangup(callId)
    override fun setAudio(callId: String, speaker: Boolean, mic: Boolean) =
        if (simulator.owns(callId)) simulator.setAudio(callId, speaker) else real.setAudio(callId, speaker, mic)
    override fun setVideoSurface(callId: String, surface: Surface?) =
        if (simulator.owns(callId)) simulator.setSurface(callId, surface) else real.setVideoSurface(callId, surface)
    override fun rxLevel(callId: String) =
        if (simulator.owns(callId)) simulator.rxLevel(callId) else real.rxLevel(callId)
    override suspend fun sendDtmf(callId: String, digits: String, mode: DtmfMode) =
        if (simulator.owns(callId)) simulator.sendDtmf(callId, digits) else real.sendDtmf(callId, digits, mode)
}
