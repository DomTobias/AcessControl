package br.com.accesscontrol.sip

import android.content.Context
import android.view.Surface
import br.com.accesscontrol.BuildConfig
import br.com.accesscontrol.diag.AcLog
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

object SipEngineFactory {
    /** PJSIP se o build o contém; senão, um motor que só informa a ausência da biblioteca. */
    fun create(context: Context): SipEngine {
        if (BuildConfig.HAS_PJSIP) {
            try {
                val cls = Class.forName("br.com.accesscontrol.sip.pjsip.PjsipEngine")
                return cls.getConstructor(Context::class.java).newInstance(context.applicationContext) as SipEngine
            } catch (t: Throwable) {
                AcLog.e(AcLog.SIP, "Falha ao carregar o PJSIP", t)
            }
        }
        return UnavailableSipEngine()
    }
}

/** Usado quando o APK não contém a biblioteca SIP (o app continua utilizável no modo simulação). */
class UnavailableSipEngine : SipEngine {
    private val _registration = MutableStateFlow<RegistrationState>(RegistrationState.Idle)
    override val registration: StateFlow<RegistrationState> = _registration
    override val events: SharedFlow<SipCallEvent> = MutableSharedFlow()

    override fun start(config: SipConfig) { _registration.value = RegistrationState.LibraryMissing }
    override fun stop() { _registration.value = RegistrationState.Idle }
    override fun onNetworkChanged(available: Boolean, ipChanged: Boolean) = Unit
    override fun ringing(callId: String) = Unit
    override fun answerSilently(callId: String) = Unit
    override fun reject(callId: String, busy: Boolean) = Unit
    override fun hangup(callId: String) = Unit
    override fun setAudio(callId: String, speaker: Boolean, mic: Boolean) = Unit
    override fun setVideoSurface(callId: String, surface: Surface?) = Unit
    override fun rxLevel(callId: String) = 0
    override suspend fun sendDtmf(callId: String, digits: String, mode: DtmfMode) =
        Result.failure<Unit>(IllegalStateException("Biblioteca SIP não incluída neste build."))
}
