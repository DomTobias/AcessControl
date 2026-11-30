package br.com.accesscontrol.ui

import android.app.KeyguardManager
import android.content.Intent
import android.os.Bundle
import android.view.Surface
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.accesscontrol.AcApp
import br.com.accesscontrol.BuildConfig
import br.com.accesscontrol.call.CallState
import br.com.accesscontrol.call.SipService
import br.com.accesscontrol.diag.AcLog
import br.com.accesscontrol.ui.call.CallActions
import br.com.accesscontrol.ui.call.CallLabels
import br.com.accesscontrol.ui.call.CallScreen

/**
 * Tela 3. Aparece sobre a tela bloqueada (showWhenLocked/turnScreenOn no manifesto) via
 * notificação em tela cheia. Abrir a porta com o celular bloqueado exige desbloqueá-lo antes.
 */
class CallActivity : ComponentActivity() {
    private val graph by lazy { AcApp.graph(this) }
    private val cm get() = graph.callManager

    private val actions = object : CallActions {
        override fun toggleRing() = cm.toggleRingSound()
        override fun toggleListen() = cm.toggleListen()
        override fun toggleTalk() = cm.toggleTalk()
        override fun askOpen() = cm.askOpen()
        override fun cancelOpen() = cm.cancelOpen()
        override fun confirmOpen() = confirmWithUnlock()
        override fun decline() = cm.decline()
        override fun backHome() {
            cm.dismissResult()
            startActivity(Intent(this@CallActivity, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            finish()
        }
        override fun simulateAgain() {
            cm.dismissResult()
            graph.simulator?.simulateIncoming()
        }
        override fun surface(surface: Surface?) = cm.attachVideo(surface)
        override fun audioLevel() = cm.audioLevel()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when (val s = cm.state.value) {
                    is CallState.Ringing -> if (s.call.confirmSheet) cm.cancelOpen() else moveTaskToBack(true)
                    else -> actions.backHome()
                }
            }
        })
        setContent {
            val state by cm.state.collectAsStateWithLifecycle()
            LaunchedEffect(state) { if (state is CallState.Idle) finish() }
            val cfg = graph.config.config.value
            CallScreen(
                state = state,
                labels = CallLabels(
                    doorName = cfg?.doorName ?: "Porta",
                    extension = cfg?.extension ?: "",
                    readerLabel = cfg?.readerLabel ?: "Vídeo porteiro",
                    cameraLabel = cfg?.cameraLabel ?: "CAM",
                ),
                actions = actions,
                debug = BuildConfig.DEBUG,
            )
        }
    }

    override fun onResume() {
        super.onResume()
        // Com a tela visível o app pode usar o microfone: promove o serviço (phoneCall + microphone).
        if (cm.state.value is CallState.Ringing) SipService.callMode(this, active = true, mic = true)
    }

    private fun confirmWithUnlock() {
        val km = getSystemService(KeyguardManager::class.java)
        if (!km.isKeyguardLocked) { cm.confirmOpen(); return }
        AcLog.i(AcLog.UI, "Abrir porta com o celular bloqueado: pedindo desbloqueio")
        km.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
            override fun onDismissSucceeded() = cm.confirmOpen()
            override fun onDismissCancelled() = cm.cancelOpen()
            override fun onDismissError() = cm.cancelOpen()
        })
    }
}
