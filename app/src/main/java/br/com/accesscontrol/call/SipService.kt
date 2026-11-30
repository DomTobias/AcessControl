package br.com.accesscontrol.call

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import br.com.accesscontrol.AcApp
import br.com.accesscontrol.diag.AcLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Serviço em primeiro plano PERMANENTE (decisão aprovada): mantém o registro SIP vivo para
 * receber chamadas com o app fechado. Em repouso: tipo specialUse + notificação discreta.
 * Durante a chamada: phoneCall (+ microphone quando permitido).
 */
class SipService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var inCall = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val g = AcApp.graph(this)
        goForeground(call = false, mic = false)
        g.line.start()
        scope.launch {
            g.engine.registration.collect { reg ->
                if (!inCall) g.notifications.updateStatus(reg)
            }
        }
        AcLog.i(AcLog.SIP, "Serviço SIP iniciado")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CALL -> { inCall = true; goForeground(call = true, mic = intent.getBooleanExtra(EXTRA_MIC, false)) }
            ACTION_IDLE -> { inCall = false; goForeground(call = false, mic = false) }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        AcApp.graph(this).line.stop()
        scope.cancel()
        AcLog.i(AcLog.SIP, "Serviço SIP finalizado")
        super.onDestroy()
    }

    private fun goForeground(call: Boolean, mic: Boolean) {
        val n = AcApp.graph(this).notifications
        var type = 0
        if (Build.VERSION.SDK_INT >= 34) {
            type = ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            if (call) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL
            if (call && mic && hasMic()) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        }
        try {
            ServiceCompat.startForeground(this, CallNotifications.ID_STATUS, n.statusNotification(), type)
        } catch (t: Throwable) {
            // Ex.: microfone em segundo plano não permitido — mantém o tipo básico.
            AcLog.w(AcLog.CALL, "startForeground($type) recusado; usando tipo básico", t)
            val basic = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
            runCatching { ServiceCompat.startForeground(this, CallNotifications.ID_STATUS, n.statusNotification(), basic) }
        }
    }

    private fun hasMic() = checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    companion object {
        private const val ACTION_CALL = "br.com.accesscontrol.CALL"
        private const val ACTION_IDLE = "br.com.accesscontrol.IDLE"
        private const val EXTRA_MIC = "mic"

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, SipService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, SipService::class.java))
        }

        fun callMode(context: Context, active: Boolean, mic: Boolean = false) {
            val i = Intent(context, SipService::class.java)
                .setAction(if (active) ACTION_CALL else ACTION_IDLE)
                .putExtra(EXTRA_MIC, mic)
            runCatching { context.startService(i) }
                .onFailure { AcLog.w(AcLog.CALL, "Não foi possível mudar o modo do serviço", it) }
        }
    }
}
