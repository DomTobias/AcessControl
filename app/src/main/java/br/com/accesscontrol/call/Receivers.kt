package br.com.accesscontrol.call

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import br.com.accesscontrol.AcApp
import br.com.accesscontrol.diag.AcLog

/** Ação "Recusar" da notificação de chamada: encerra sem enviar comando de abertura. */
class CallActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_DECLINE) {
            AcLog.i(AcLog.UI, "Recusar pela notificação")
            AcApp.graph(context).callManager.decline()
        }
    }

    companion object { const val ACTION_DECLINE = "br.com.accesscontrol.DECLINE" }
}

/** Religa o registro SIP após reiniciar o celular ou atualizar o app (se havia login). */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (AcApp.graph(context).session.loggedIn.value) {
            AcLog.i(AcLog.SIP, "Boot/atualização: iniciando serviço SIP")
            runCatching { SipService.start(context) }
                .onFailure { AcLog.e(AcLog.SIP, "Não foi possível iniciar o serviço no boot", it) }
        }
    }
}
