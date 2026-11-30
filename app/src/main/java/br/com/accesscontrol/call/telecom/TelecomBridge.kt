package br.com.accesscontrol.call.telecom

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.telecom.Connection
import android.telecom.ConnectionRequest
import android.telecom.ConnectionService
import android.telecom.DisconnectCause
import android.telecom.PhoneAccount
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import br.com.accesscontrol.AcApp
import br.com.accesscontrol.diag.AcLog
import java.util.concurrent.ConcurrentHashMap

/**
 * Integração com o Telecom do Android (ConnectionService self-managed):
 * o sistema sabe que há uma chamada VoIP (prioridade de áudio, Bluetooth, convivência com
 * ligações GSM). Se o sistema recusar (ex.: ligação GSM em andamento), a chamada SIP recebe 486.
 */
class TelecomBridge(private val context: Context) {
    private val tm = context.getSystemService(TelecomManager::class.java)
    private val handle = PhoneAccountHandle(ComponentName(context, AcConnectionService::class.java), "accesscontrol")
    internal val connections = ConcurrentHashMap<String, AcConnection>()
    private var registered = false

    // CAPABILITY_SELF_MANAGED foi marcado como obsoleto na API 37 (o Google recomenda a biblioteca
    // androidx.core:core-telecom). Continua funcional; migração prevista se aparecer problema.
    @Suppress("DEPRECATION")
    fun register() {
        if (registered) return
        runCatching {
            val account = PhoneAccount.builder(handle, "Access Control")
                .setCapabilities(PhoneAccount.CAPABILITY_SELF_MANAGED)
                .build()
            tm.registerPhoneAccount(account)
            registered = true
        }.onFailure { AcLog.w(AcLog.CALL, "Telecom indisponível; seguindo sem ConnectionService", it) }
    }

    fun reportIncoming(callId: String) {
        if (!registered) return
        runCatching {
            val extras = Bundle().apply {
                putParcelable(TelecomManager.EXTRA_INCOMING_CALL_ADDRESS, Uri.fromParts("sip", "porteiro", null))
                putBundle(TelecomManager.EXTRA_INCOMING_CALL_EXTRAS, Bundle().apply { putString(EXTRA_CALL_ID, callId) })
            }
            tm.addNewIncomingCall(handle, extras)
        }.onFailure { AcLog.w(AcLog.CALL, "addNewIncomingCall falhou", it) }
    }

    fun markActive(callId: String) { connections[callId]?.setActive() }

    fun end(callId: String) {
        connections.remove(callId)?.let {
            it.setDisconnected(DisconnectCause(DisconnectCause.LOCAL))
            it.destroy()
        }
    }

    companion object { const val EXTRA_CALL_ID = "ac_call_id" }
}

class AcConnection(private val callId: String) : Connection() {
    init {
        connectionProperties = PROPERTY_SELF_MANAGED
        audioModeIsVoip = true
        setCallerDisplayName("Vídeo porteiro", TelecomManager.PRESENTATION_ALLOWED)
    }

    // Ações vindas do sistema (ex.: botão do fone Bluetooth, carro): recusar = encerrar sem DTMF.
    override fun onReject() = decline()
    override fun onDisconnect() = decline()
    override fun onAbort() = decline()

    private fun decline() {
        AcLog.i(AcLog.CALL, "Telecom pediu encerramento ($callId)")
        val cm = AcApp.graphOrNull()?.callManager ?: return
        cm.decline()
    }
}

class AcConnectionService : ConnectionService() {
    private val bridge get() = AcApp.graph(this).telecom

    override fun onCreateIncomingConnection(account: PhoneAccountHandle?, request: ConnectionRequest?): Connection {
        val id = request?.extras?.getString(TelecomBridge.EXTRA_CALL_ID)
            ?: request?.extras?.getBundle(TelecomManager.EXTRA_INCOMING_CALL_EXTRAS)?.getString(TelecomBridge.EXTRA_CALL_ID)
            ?: ""
        val c = AcConnection(id)
        bridge.connections[id] = c
        // O atendimento silencioso já pode ter ocorrido antes do Telecom responder.
        val st = AcApp.graph(this).callManager.state.value
        if (st is br.com.accesscontrol.call.CallState.Ringing && st.call.callId == id) c.setActive() else c.setRinging()
        return c
    }

    override fun onCreateIncomingConnectionFailed(account: PhoneAccountHandle?, request: ConnectionRequest?) {
        val id = request?.extras?.getString(TelecomBridge.EXTRA_CALL_ID)
            ?: request?.extras?.getBundle(TelecomManager.EXTRA_INCOMING_CALL_EXTRAS)?.getString(TelecomBridge.EXTRA_CALL_ID)
            ?: return
        AcLog.w(AcLog.CALL, "Sistema recusou a chamada (outra ligação em andamento?)")
        AcApp.graph(this).callManager.systemBusy(id)
    }
}
