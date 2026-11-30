package br.com.accesscontrol.call

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import br.com.accesscontrol.R
import br.com.accesscontrol.diag.AcLog
import br.com.accesscontrol.security.ProvisionedConfig
import br.com.accesscontrol.sip.RegistrationState
import br.com.accesscontrol.ui.CallActivity
import br.com.accesscontrol.ui.MainActivity

/** Notificações: status do serviço (discreta) e chamada recebida (tela cheia). */
class CallNotifications(private val context: Context, private val config: () -> ProvisionedConfig?) : CallManager.CallUi {
    private val nm = context.getSystemService(NotificationManager::class.java)
    private var lastStatus: RegistrationState = RegistrationState.Idle

    init {
        nm.createNotificationChannel(
            NotificationChannel(CH_STATUS, "Status do ramal", NotificationManager.IMPORTANCE_MIN).apply {
                description = "Mantém o ramal registrado para receber chamadas do vídeo porteiro"
                setShowBadge(false)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_CALL_QUIET, "Chamada em andamento", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Usado quando a tela da chamada já está aberta (sem aviso flutuante)"
                setSound(null, null)
                enableVibration(false)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_CALL, "Chamadas do vídeo porteiro", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Chamada recebida em tela cheia"
                setSound(null, null)          // o app toca o próprio toque (res/raw)
                enableVibration(false)        // o Ringer vibra junto com o toque
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
        )
    }

    fun statusNotification(): Notification {
        val ext = config()?.extension ?: ""
        val (title, text) = when (val r = lastStatus) {
            is RegistrationState.Registered -> "Pronto para receber chamadas" to "Ramal $ext registrado"
            RegistrationState.Registering -> "Conectando ao PABX…" to "Registrando ramal $ext"
            RegistrationState.NoNetwork -> "Sem rede" to "Aguardando Wi-Fi ou dados móveis"
            is RegistrationState.Failed -> "Falha no registro" to "Ramal $ext · ${r.code} ${r.reason}"
            RegistrationState.LibraryMissing -> "Biblioteca SIP não incluída" to "Este build não recebe chamadas reais"
            RegistrationState.Idle -> "Access Control" to "Iniciando…"
        }
        return NotificationCompat.Builder(context, CH_STATUS)
            .setSmallIcon(R.drawable.ic_stat_ac)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setContentIntent(mainIntent())
            .build()
    }

    fun updateStatus(reg: RegistrationState) {
        lastStatus = reg
        runCatching { nm.notify(ID_STATUS, statusNotification()) }
    }

    // ------------------------------------------------------------ CallManager.CallUi

    override fun showIncoming(callId: String) {
        val cfg = config()
        val full = PendingIntent.getActivity(
            context, 1, Intent(context, CallActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val decline = PendingIntent.getBroadcast(
            context, 2, Intent(context, CallActionReceiver::class.java).setAction(CallActionReceiver.ACTION_DECLINE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        // App em primeiro plano: a tela 3 abre direto; a notificação fica discreta (sem cobrir o vídeo).
        val foreground = isForeground()
        val n = NotificationCompat.Builder(context, if (foreground) CH_CALL_QUIET else CH_CALL)
            .setSmallIcon(R.drawable.ic_stat_ac)
            .setColor(0xFF22C55E.toInt())
            .setContentTitle("Tem alguém na portaria")
            .setContentText("${cfg?.doorName ?: "Porta"} · vídeo porteiro → ramal ${cfg?.extension ?: ""}")
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(full)
            .apply { if (!foreground) setFullScreenIntent(full, true) }
            .addAction(0, "Recusar", decline)
            .addAction(0, "Ver chamada", full)
            .build()
        runCatching { nm.notify(ID_CALL, n) }.onFailure { AcLog.w(AcLog.UI, "Notificação de chamada bloqueada", it) }

        // Em primeiro plano abre a tela 3 direto (a notificação em tela cheia cobre o caso bloqueado).
        if (foreground) {
            context.startActivity(Intent(context, CallActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    override fun callActive(callId: String) = SipService.callMode(context, active = true, mic = isForeground())

    override fun callEnded(callId: String) {
        nm.cancel(ID_CALL)
        SipService.callMode(context, active = false)
    }

    private fun isForeground() =
        ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)

    private fun mainIntent() = PendingIntent.getActivity(
        context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    companion object {
        const val CH_STATUS = "status"
        const val CH_CALL = "calls"
        const val CH_CALL_QUIET = "calls_quiet"
        const val ID_STATUS = 1
        const val ID_CALL = 2
    }
}
