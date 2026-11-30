package br.com.accesscontrol.sip.pjsip

import android.content.Context
import android.os.SystemClock
import android.view.Surface
import br.com.accesscontrol.BuildConfig
import br.com.accesscontrol.diag.AcLog
import br.com.accesscontrol.diag.Perf
import br.com.accesscontrol.sip.DtmfMode
import br.com.accesscontrol.sip.RegistrationState
import br.com.accesscontrol.sip.SipCallEvent
import br.com.accesscontrol.sip.SipConfig
import br.com.accesscontrol.sip.SipEngine
import br.com.accesscontrol.sip.SipTransport
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import org.pjsip.pjsua2.Account
import org.pjsip.pjsua2.AccountConfig
import org.pjsip.pjsua2.AudioMedia
import org.pjsip.pjsua2.AuthCredInfo
import org.pjsip.pjsua2.Call
import org.pjsip.pjsua2.CallOpParam
import org.pjsip.pjsua2.CallSendDtmfParam
import org.pjsip.pjsua2.Endpoint
import org.pjsip.pjsua2.EpConfig
import org.pjsip.pjsua2.IpChangeParam
import org.pjsip.pjsua2.LogEntry
import org.pjsip.pjsua2.LogWriter
import org.pjsip.pjsua2.OnCallMediaEventParam
import org.pjsip.pjsua2.OnCallMediaStateParam
import org.pjsip.pjsua2.OnCallStateParam
import org.pjsip.pjsua2.OnIncomingCallParam
import org.pjsip.pjsua2.OnRegStateParam
import org.pjsip.pjsua2.TransportConfig
import org.pjsip.pjsua2.VideoWindow
import org.pjsip.pjsua2.VideoWindowHandle
import org.pjsip.pjsua2.pjmedia_event_type
import org.pjsip.pjsua2.pjmedia_type
import org.pjsip.pjsua2.pjsip_inv_state
import org.pjsip.pjsua2.pjsip_status_code
import org.pjsip.pjsua2.pjsip_transport_type_e
import org.pjsip.pjsua2.pjsua_call_media_status
import org.pjsip.pjsua2.pjsua_dtmf_method
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume

/**
 * Motor SIP sobre PJSIP (pjsua2). Todas as chamadas à biblioteca passam por uma única
 * thread registrada no PJSIP ("pjsip-api"); os callbacks chegam nas threads do PJSIP.
 *
 * Mídia: G.711 (PCMA/PCMU) + H.264 só recepção (MediaCodec, decodificação por hardware).
 * Ouvir/Falar: o dispositivo de áudio é aberto já no atendimento silencioso (pré-aquecido);
 * os botões só mudam o nível (0/1) de cada sentido — sem re-INVITE, resposta imediata.
 */
class PjsipEngine(private val context: Context) : SipEngine {
    private val exec = Executors.newSingleThreadExecutor { r -> Thread(r, "pjsip-api") }
    private val _registration = MutableStateFlow<RegistrationState>(RegistrationState.Idle)
    override val registration: StateFlow<RegistrationState> = _registration
    private val _events = MutableSharedFlow<SipCallEvent>(extraBufferCapacity = 64)
    override val events: SharedFlow<SipCallEvent> = _events

    private var ep: Endpoint? = null
    private var account: AcAccount? = null
    private var logWriter: RedactingLogWriter? = null
    private var config: SipConfig? = null
    private var networkUp = true
    @Volatile private var everRegistered = false
    private val seq = AtomicInteger()
    private val calls = ConcurrentHashMap<String, AcCall>()

    // ---------------------------------------------------------------- ciclo de vida

    override fun start(config: SipConfig) = post {
        this.config = config
        if (ep == null) createEndpoint(config)
        createAccount(config)
    }

    override fun stop() = post {
        calls.values.forEach { runCatching { it.hangup(CallOpParam(true)) } }
        calls.clear()
        account?.let { runCatching { it.shutdown() }; it.delete() }
        account = null
        everRegistered = false
        ep?.let { e ->
            runCatching { e.libDestroy() }
            e.delete()
        }
        ep = null
        _registration.value = RegistrationState.Idle
        AcLog.i(AcLog.SIP, "PJSIP finalizado")
    }

    override fun onNetworkChanged(available: Boolean, ipChanged: Boolean) = post {
        val wasUp = networkUp
        networkUp = available
        if (!available) {
            _registration.value = RegistrationState.NoNetwork
            return@post
        }
        val e = ep ?: return@post
        val acc = account ?: return@post
        if (wasUp && !ipChanged) return@post
        _registration.value = RegistrationState.Registering
        if (everRegistered) {
            // Recria transportes/contato e re-registra no novo IP (Wi-Fi ↔ 4G).
            runCatching { e.handleIpChange(IpChangeParam()) }
                .onFailure { AcLog.e(AcLog.SIP, "handleIpChange falhou; refazendo registro", it); acc.setRegistration(true) }
        } else {
            // Ainda não houve registro: o PJSIP não tem sessão para migrar (handleIpChange abortaria).
            runCatching { acc.setRegistration(true) }
        }
    }

    private fun createEndpoint(cfg: SipConfig) {
        System.loadLibrary("c++_shared")
        System.loadLibrary("pjsua2")
        val e = Endpoint()
        e.libCreate()
        val epCfg = EpConfig()
        val writer = RedactingLogWriter()
        logWriter = writer
        epCfg.logConfig.level = cfg.libLogLevel.toLong()
        epCfg.logConfig.consoleLevel = cfg.libLogLevel.toLong()
        epCfg.logConfig.writer = writer
        epCfg.logConfig.msgLogging = if (BuildConfig.DEBUG) 1L else 0L
        epCfg.uaConfig.userAgent = "AccessControl/${BuildConfig.VERSION_NAME}"
        epCfg.uaConfig.maxCalls = 4L
        epCfg.medConfig.apply {
            clockRate = 8000L           // só G.711: evita reamostragem
            sndClockRate = 0L
            ptime = 20L
            noVad = true
            ecTailLen = 0L              // AEC/NS do próprio aparelho (VOICE_COMMUNICATION)
            jbInit = 40                 // jitter buffer pequeno e adaptativo (LAN)
            jbMinPre = 20
            jbMaxPre = 120
            jbMax = 300
            quality = 4L
        }
        e.libInit(epCfg)
        val tc = TransportConfig().apply { port = 0L }
        val type = if (cfg.transport == SipTransport.TCP) pjsip_transport_type_e.PJSIP_TRANSPORT_TCP
        else pjsip_transport_type_e.PJSIP_TRANSPORT_UDP
        e.transportCreate(type, tc)
        e.libStart()
        configureCodecs(e)
        ep = e
        AcLog.i(AcLog.SIP, "PJSIP ${e.libVersion().full} iniciado ($type)")
    }

    private fun configureCodecs(e: Endpoint) {
        val audio = e.codecEnum2()
        for (i in 0 until audio.size) {
            val id = audio[i].codecId
            val prio = when {
                id.startsWith("PCMA/") -> 255
                id.startsWith("PCMU/") -> 254
                else -> 0
            }
            e.codecSetPriority(id, prio.toShort())
        }
        val video = e.videoCodecEnum2()
        for (i in 0 until video.size) {
            val id = video[i].codecId
            e.videoCodecSetPriority(id, (if (id.startsWith("H264")) 255 else 0).toShort())
        }
        AcLog.i(AcLog.MEDIA, "Codecs: PCMA > PCMU, vídeo H.264 (MediaCodec)")
    }

    private fun createAccount(cfg: SipConfig) {
        account?.let { runCatching { it.shutdown() }; it.delete() }
        val tp = if (cfg.transport == SipTransport.TCP) ";transport=tcp" else ""
        val acfg = AccountConfig()
        acfg.idUri = "\"${cfg.displayName}\" <sip:${cfg.extension}@${cfg.server}>"
        acfg.regConfig.registrarUri = "sip:${cfg.server}:${cfg.port}$tp"
        acfg.regConfig.timeoutSec = cfg.regExpiresSec.toLong()
        acfg.regConfig.retryIntervalSec = 30L
        acfg.regConfig.firstRetryIntervalSec = 3L
        acfg.sipConfig.authCreds.add(AuthCredInfo("digest", "*", cfg.authId, 0, cfg.password))
        acfg.sipConfig.proxies.add("sip:${cfg.server}:${cfg.port}$tp;lr")
        acfg.natConfig.apply {
            iceEnabled = false              // LAN: sem ICE/STUN para não atrasar a mídia
            sdpNatRewriteUse = 0
            contactRewriteUse = 1
            viaRewriteUse = 1
            sipOutboundUse = 0
            udpKaIntervalSec = cfg.keepAliveSec.toLong()
        }
        acfg.videoConfig.apply {
            autoShowIncoming = false        // a janela é ligada à SurfaceView da tela 3
            autoTransmitOutgoing = false    // o app não envia vídeo (o leitor não exibe)
        }
        val acc = AcAccount()
        _registration.value = if (networkUp) RegistrationState.Registering else RegistrationState.NoNetwork
        acc.create(acfg, true)
        account = acc
        AcLog.i(AcLog.SIP, "Registrando ramal ${cfg.extension} em ${cfg.server}:${cfg.port}")
    }

    // ---------------------------------------------------------------- chamadas

    override fun ringing(callId: String) = withCall(callId) { c ->
        c.answer(CallOpParam(true).apply { statusCode = pjsip_status_code.PJSIP_SC_RINGING })
    }

    override fun answerSilently(callId: String) = withCall(callId) { c ->
        val p = CallOpParam(true).apply { statusCode = pjsip_status_code.PJSIP_SC_OK }
        p.opt.audioCount = 1L
        p.opt.videoCount = 1L
        c.answer(p)
        AcLog.i(AcLog.CALL, "Atendimento silencioso enviado (200 OK, áudio mudo, vídeo recepção)")
    }

    override fun reject(callId: String, busy: Boolean) = withCall(callId) { c ->
        c.hangup(CallOpParam(true).apply {
            statusCode = if (busy) pjsip_status_code.PJSIP_SC_BUSY_HERE else pjsip_status_code.PJSIP_SC_DECLINE
        })
    }

    override fun hangup(callId: String) = withCall(callId) { c -> c.hangup(CallOpParam(true)) }

    override fun setAudio(callId: String, speaker: Boolean, mic: Boolean) = withCall(callId) { c ->
        c.wantSpeaker = speaker
        c.wantMic = mic
        c.applyAudio()
        Perf.since(Perf.AUDIO_REQ, "Ouvir/Falar → áudio ativo", once = true)
    }

    override fun setVideoSurface(callId: String, surface: Surface?) = withCall(callId) { c ->
        c.surface = surface
        c.applyVideo()
    }

    override fun rxLevel(callId: String): Int = calls[callId]?.audio?.let { a ->
        runCatching { a.rxLevel.toInt() }.getOrDefault(0)
    } ?: 0

    override suspend fun sendDtmf(callId: String, digits: String, mode: DtmfMode): Result<Unit> =
        suspendCancellableCoroutine { cont ->
            post {
                val c = calls[callId]
                val r = if (c == null) {
                    Result.failure(IllegalStateException("A chamada não está mais ativa."))
                } else runCatching {
                    val p = CallSendDtmfParam()
                    p.digits = digits
                    p.duration = 160L
                    p.method = if (mode == DtmfMode.RFC2833) pjsua_dtmf_method.PJSUA_DTMF_METHOD_RFC2833
                    else pjsua_dtmf_method.PJSUA_DTMF_METHOD_SIP_INFO
                    c.sendDtmf(p)
                }.recoverCatching { throw IllegalStateException("Falha no envio do comando pela chamada.") }
                if (cont.isActive) cont.resume(r)
            }
        }

    // ---------------------------------------------------------------- auxiliares

    private fun post(block: () -> Unit) {
        exec.execute {
            try {
                ep?.let { if (!it.libIsThreadRegistered()) it.libRegisterThread("pjsip-api") }
                block()
            } catch (t: Throwable) {
                AcLog.e(AcLog.SIP, "Erro no motor SIP", t)
            }
        }
    }

    private fun withCall(callId: String, block: (AcCall) -> Unit) = post {
        val c = calls[callId]
        if (c == null) AcLog.w(AcLog.SIP, "Chamada $callId não encontrada") else block(c)
    }

    private inner class AcAccount : Account() {
        override fun onRegState(prm: OnRegStateParam) {
            val code = prm.code
            val active = runCatching { info.regIsActive }.getOrDefault(false)
            _registration.value = when {
                !networkUp -> RegistrationState.NoNetwork
                code / 100 == 2 && active -> { everRegistered = true; RegistrationState.Registered(prm.expiration.toInt()) }
                code / 100 == 2 -> RegistrationState.Idle
                else -> RegistrationState.Failed(code, prm.reason ?: "")
            }
            AcLog.i(AcLog.SIP, "Registro: $code ${prm.reason} (ativo=$active)")
        }

        override fun onIncomingCall(prm: OnIncomingCallParam) {
            Perf.mark(Perf.INVITE)
            val id = "pj-" + seq.incrementAndGet()
            val call = AcCall(this, prm.callId, id)
            calls[id] = call
            val msg = runCatching { prm.rdata.wholeMsg }.getOrDefault("")
            val remote = runCatching { call.info.remoteUri }.getOrDefault("?")
            AcLog.i(AcLog.CALL, "INVITE recebido de $remote ($id)")
            _events.tryEmit(SipCallEvent.Incoming(id, remote, offersVideo = msg.contains("m=video")))
        }
    }

    private inner class AcCall(acc: Account, pjCallId: Int, val id: String) : Call(acc, pjCallId) {
        @Volatile var audio: AudioMedia? = null
        var wantSpeaker = false
        var wantMic = false
        var surface: Surface? = null
        private var videoWinId = -1
        private var speakerConnected = false
        private var micConnected = false
        private var firstFrame = false

        override fun onCallState(prm: OnCallStateParam) {
            val ci = runCatching { info }.getOrNull() ?: return
            when (ci.state) {
                pjsip_inv_state.PJSIP_INV_STATE_CONFIRMED -> _events.tryEmit(SipCallEvent.Connected(id))
                pjsip_inv_state.PJSIP_INV_STATE_DISCONNECTED -> {
                    val code = ci.lastStatusCode
                    AcLog.i(AcLog.CALL, "Chamada $id encerrada: $code ${ci.lastReason}")
                    calls.remove(id)
                    audio = null
                    _events.tryEmit(SipCallEvent.Ended(id, code, ci.lastReason ?: ""))
                    exec.execute { runCatching { delete() } }
                }
                else -> Unit
            }
        }

        override fun onCallMediaState(prm: OnCallMediaStateParam) {
            val ci = runCatching { info }.getOrNull() ?: return
            var hasVideo = false
            val media = ci.media
            for (i in 0 until media.size) {
                val m = media[i]
                if (m.status != pjsua_call_media_status.PJSUA_CALL_MEDIA_ACTIVE) continue
                if (m.type == pjmedia_type.PJMEDIA_TYPE_AUDIO) {
                    audio = getAudioMedia(i)
                    speakerConnected = false; micConnected = false
                } else if (m.type == pjmedia_type.PJMEDIA_TYPE_VIDEO) {
                    videoWinId = m.videoIncomingWindowId
                    hasVideo = videoWinId >= 0
                }
            }
            applyAudio()
            applyVideo()
            _events.tryEmit(SipCallEvent.MediaReady(id, hasVideo))
        }

        override fun onCallMediaEvent(prm: OnCallMediaEventParam) {
            val ev = prm.ev
            if (ev.type == pjmedia_event_type.PJMEDIA_EVENT_FMT_CHANGED && !firstFrame) {
                firstFrame = true
                val fc = ev.data.fmtChanged
                _events.tryEmit(SipCallEvent.FirstVideoFrame(id, fc.newWidth.toInt(), fc.newHeight.toInt()))
            }
        }

        /**
         * Pré-aquecimento: conecta playback e captura já na mídia ativa, com nível 0.
         * Ouvir/Falar apenas mudam o nível → áudio em poucos ms após o toque.
         */
        fun applyAudio() {
            val a = audio ?: return
            val e = ep ?: return
            val mgr = e.audDevManager()
            if (!speakerConnected) { a.startTransmit(mgr.playbackDevMedia); speakerConnected = true }
            if (!micConnected && hasMicPermission()) { mgr.captureDevMedia.startTransmit(a); micConnected = true }
            a.adjustRxLevel(if (wantSpeaker) 1.0f else 0.0f)   // remoto → alto-falante
            a.adjustTxLevel(if (wantMic) 1.0f else 0.0f)       // microfone → remoto
        }

        fun applyVideo() {
            if (videoWinId < 0) return
            runCatching {
                val win = VideoWindow(videoWinId)
                val s = surface
                if (s != null) {
                    val h = VideoWindowHandle()
                    h.handle.setWindow(s)
                    win.setWindow(h)
                    win.Show(true)
                } else {
                    win.Show(false)
                }
            }.onFailure { AcLog.w(AcLog.MEDIA, "Falha ao ligar a janela de vídeo", it) }
        }
    }

    private fun hasMicPermission() = context.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) ==
        android.content.pm.PackageManager.PERMISSION_GRANTED

    /** Repassa os logs do PJSIP ao logcat, ocultando dígitos DTMF e credenciais. */
    private class RedactingLogWriter : LogWriter() {
        private val dtmf = Regex("(?i)(dtmf[^\\n]*?(digits?|seq(uence)?|signal)\\s*[=:]?\\s*)([0-9#*A-D]+)")
        private val signal = Regex("(?im)^(Signal\\s*=\\s*).+$")
        private val auth = Regex("(?i)(response=\")[^\"]+")
        override fun write(entry: LogEntry) {
            var msg = entry.msg ?: return
            msg = dtmf.replace(msg) { it.groupValues[1] + "***" }
            msg = signal.replace(msg) { it.groupValues[1] + "***" }
            msg = auth.replace(msg) { it.groupValues[1] + "***" }
            if (msg.contains("DTMF", ignoreCase = true)) msg = msg.replace(Regex("[0-9#*]{3,}"), "***")
            android.util.Log.d("AC-PJSIP", msg.trimEnd())
        }
    }

    @Suppress("unused")
    private fun now() = SystemClock.elapsedRealtime()
}
