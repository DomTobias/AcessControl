package br.com.accesscontrol.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import br.com.accesscontrol.AcApp
import br.com.accesscontrol.diag.AcLog

/**
 * Só no debug. Simula uma chamada do vídeo porteiro mesmo com o app em segundo plano ou a tela bloqueada:
 *   adb shell am broadcast -n br.com.accesscontrol.debug/br.com.accesscontrol.debug.DebugSimulateReceiver
 */
class DebugSimulateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        AcLog.i(AcLog.UI, "[SIM] chamada simulada via ADB")
        val g = AcApp.graph(context)
        g.callManager   // garante o coletor de eventos
        g.simulator?.simulateIncoming()
    }
}
