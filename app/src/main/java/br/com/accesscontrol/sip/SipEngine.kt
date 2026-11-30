package br.com.accesscontrol.sip

import android.view.Surface
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

enum class SipTransport { UDP, TCP }

/** RFC 2833/4733 (telephone-event no RTP) ou SIP INFO. Ver docs/analise/04-dtmf.md. */
enum class DtmfMode { RFC2833, SIP_INFO }

data class SipConfig(
    val server: String,
    val port: Int,
    val transport: SipTransport,
    val extension: String,
    val authId: String,
    val password: String,
    val displayName: String,
    val regExpiresSec: Int = 300,
    val keepAliveSec: Int = 90,
    /** Nível de log da biblioteca SIP (0–5). Debug: 4; release: 1. */
    val libLogLevel: Int = 1,
) {
    override fun toString() = "SipConfig(server=$server:$port/$transport, ext=$extension)"
}

sealed interface RegistrationState {
    data object Idle : RegistrationState
    data object Registering : RegistrationState
    data class Registered(val expiresSec: Int) : RegistrationState
    data object NoNetwork : RegistrationState
    data class Failed(val code: Int, val reason: String) : RegistrationState
    /** Build sem a biblioteca SIP (tools/pjsip/build-pjsip.sh não foi executado). */
    data object LibraryMissing : RegistrationState
}

sealed interface SipCallEvent {
    val callId: String

    data class Incoming(override val callId: String, val remoteUri: String, val offersVideo: Boolean) : SipCallEvent
    /** Chamada estabelecida (200 OK + ACK). */
    data class Connected(override val callId: String) : SipCallEvent
    /** Mídia ativa (RTP fluindo). */
    data class MediaReady(override val callId: String, val hasVideo: Boolean) : SipCallEvent
    data class FirstVideoFrame(override val callId: String, val width: Int, val height: Int) : SipCallEvent
    data class Ended(override val callId: String, val statusCode: Int, val reason: String) : SipCallEvent
}

/**
 * Fronteira da biblioteca SIP. Nenhuma outra camada importa PJSIP diretamente.
 * Todas as operações são assíncronas e seguras para chamar da main thread.
 */
interface SipEngine {
    val registration: StateFlow<RegistrationState>
    val events: SharedFlow<SipCallEvent>

    fun start(config: SipConfig)
    fun stop()
    /** [ipChanged] = troca real de rede (Wi-Fi ↔ 4G ou retorno após perda), não a primeira rede ao iniciar. */
    fun onNetworkChanged(available: Boolean, ipChanged: Boolean)

    /** 180 Ringing. */
    fun ringing(callId: String)
    /** 200 OK com áudio (mudo) e vídeo só de recepção — estratégia aprovada (05-video-antes-decisao.md). */
    fun answerSilently(callId: String)
    fun reject(callId: String, busy: Boolean)
    fun hangup(callId: String)

    /** Ouvir (alto-falante) / Falar (microfone). Sem renegociação SIP. */
    fun setAudio(callId: String, speaker: Boolean, mic: Boolean)
    fun setVideoSurface(callId: String, surface: Surface?)
    /** Nível do áudio recebido (0–255) para o indicador de nível. */
    fun rxLevel(callId: String): Int

    /** Envia a sequência DTMF. Retorna falha com mensagem amigável (sem a sequência). */
    suspend fun sendDtmf(callId: String, digits: String, mode: DtmfMode): Result<Unit>
}
