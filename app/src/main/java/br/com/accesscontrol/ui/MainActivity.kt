package br.com.accesscontrol.ui

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import br.com.accesscontrol.AcApp
import br.com.accesscontrol.BuildConfig
import br.com.accesscontrol.call.SipService
import br.com.accesscontrol.diag.AcLog
import br.com.accesscontrol.security.ConfigRepository
import br.com.accesscontrol.security.SessionRepository
import br.com.accesscontrol.ui.components.BottomNav
import br.com.accesscontrol.ui.components.NavTab
import br.com.accesscontrol.ui.history.HistoryScreen
import br.com.accesscontrol.ui.home.HomeScreen
import br.com.accesscontrol.ui.home.HomeUi
import br.com.accesscontrol.ui.home.Notice
import br.com.accesscontrol.ui.login.LoginScreen
import br.com.accesscontrol.ui.login.LoginUi
import br.com.accesscontrol.ui.theme.AcColors
import kotlinx.coroutines.launch

/** Login → Início ↔ Histórico. A tela de chamada fica em [CallActivity]. */
class MainActivity : ComponentActivity() {
    private val graph by lazy { AcApp.graph(this) }
    private var permTick by mutableIntStateOf(0)
    private var loginError by mutableStateOf<String?>(null)

    private val permLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        permTick++
        if (graph.session.loggedIn.value) SipService.start(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { App() }
    }

    override fun onResume() {
        super.onResume()
        permTick++
        lifecycleScope.launch {
            // Importa provision.json, se o administrador acabou de enviar (e o apaga).
            val r = graph.config.refresh()
            if (r == ConfigRepository.ImportResult.Imported && graph.session.loggedIn.value) {
                graph.session.logout()          // nova configuração exige novo login
                SipService.stop(this@MainActivity)
            }
            if (graph.session.loggedIn.value && graph.config.config.value != null) SipService.start(this@MainActivity)
        }
    }

    @Composable
    private fun App() {
        val loaded by graph.config.loaded.collectAsStateWithLifecycle()
        val cfg by graph.config.config.collectAsStateWithLifecycle()
        val logged by graph.session.loggedIn.collectAsStateWithLifecycle()
        val lastImport by graph.config.lastImport.collectAsStateWithLifecycle()
        var tab by rememberSaveable { mutableStateOf(NavTab.HOME) }

        Box(Modifier.fillMaxSize().background(AcColors.bg)) {
            if (!loaded) return@Box
            val c = cfg
            if (!logged || c == null) {
                LoginScreen(
                    LoginUi(
                        provisioned = c != null,
                        extension = c?.extension ?: "",
                        sectorShort = c?.sectorShort ?: "",
                        error = loginError,
                        importProblem = (lastImport as? ConfigRepository.ImportResult.Invalid)?.problems?.joinToString(),
                    ),
                    versionLabel = "Integração Intelbras · v${BuildConfig.VERSION_NAME}",
                    onLogin = ::login,
                )
                return@Box
            }

            val reg by graph.engine.registration.collectAsStateWithLifecycle()
            val equipment by graph.equipment.status.collectAsStateWithLifecycle()
            val history by graph.history.entries.collectAsStateWithLifecycle()
            LifecycleStartEffect(Unit) {
                graph.equipment.setVisible(true)
                onStopOrDispose { graph.equipment.setVisible(false) }
            }
            val notices = remember(permTick) { notices() }

            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                when (tab) {
                    NavTab.HOME -> HomeScreen(
                        HomeUi(
                            sectorName = c.sectorName, sectorShort = c.sectorShort, extension = c.extension,
                            doorName = c.doorName, doorLocation = c.doorLocation, readerLabel = c.readerLabel,
                            readerHost = c.readerHost, lockLabel = c.lockLabel, lockDetail = c.lockDetail,
                            registration = reg, equipment = equipment, recent = history.take(3), notices = notices,
                            showSimulate = BuildConfig.DEBUG,
                        ),
                        onSeeAll = { tab = NavTab.HISTORY },
                        onSimulate = { graph.simulator?.simulateIncoming() },
                        modifier = Modifier.weight(1f),
                    )
                    NavTab.HISTORY -> HistoryScreen(history, c.doorName, c.extension, Modifier.weight(1f))
                }
                BottomNav(tab, onHome = { tab = NavTab.HOME }, onHistory = { tab = NavTab.HISTORY }, onLogout = ::logout)
            }
        }
    }

    private fun login(ext: String, pwd: CharArray) {
        when (val r = graph.session.login(graph.config.config.value, ext, pwd)) {
            SessionRepository.LoginResult.Ok -> {
                loginError = null
                // Permissões pedidas no momento do uso: notificações (chamada) e microfone (Falar).
                val perms = buildList {
                    if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
                    add(Manifest.permission.RECORD_AUDIO)
                }.filter { !granted(it) }
                if (perms.isEmpty()) SipService.start(this) else permLauncher.launch(perms.toTypedArray())
            }
            SessionRepository.LoginResult.WrongCredentials -> loginError = "Ramal ou senha incorretos."
            SessionRepository.LoginResult.NotProvisioned -> loginError = "Celular ainda não configurado."
            is SessionRepository.LoginResult.LockedOut -> loginError = "Muitas tentativas. Aguarde ${r.seconds} s."
        }
    }

    private fun logout() {
        AcLog.i(AcLog.UI, "Sair")
        graph.session.logout()
        SipService.stop(this)
    }

    /** Avisos de permissões/ajustes que afetam o recebimento de chamadas. */
    private fun notices(): List<Notice> = buildList {
        if (Build.VERSION.SDK_INT >= 33 && !granted(Manifest.permission.POST_NOTIFICATIONS)) {
            add(Notice("Notificações desativadas: a chamada não aparece com o app fechado.", "Permitir") {
                requestOrSettings(Manifest.permission.POST_NOTIFICATIONS)
            })
        }
        if (Build.VERSION.SDK_INT >= 34 && !getSystemService(NotificationManager::class.java).canUseFullScreenIntent()) {
            add(Notice("Permita a chamada em tela cheia para tocar com o celular bloqueado.", "Ajustar") {
                openSettings(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
            })
        }
        if (!getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)) {
            add(Notice("Desative a otimização de bateria para não perder chamadas.", "Ajustar") {
                @Suppress("BatteryLife")
                openSettings(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
            })
        }
        if (!granted(Manifest.permission.RECORD_AUDIO)) {
            add(Notice("Microfone não autorizado: o botão Falar não funciona.", "Permitir") {
                requestOrSettings(Manifest.permission.RECORD_AUDIO)
            })
        }
    }

    private fun granted(p: String) = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    private fun requestOrSettings(p: String) {
        val prefs = getSharedPreferences("perms", MODE_PRIVATE)
        val askedBefore = prefs.getBoolean(p, false)
        if (askedBefore && !shouldShowRequestPermissionRationale(p)) {
            // Recusada com "não perguntar novamente": só pelas configurações do app.
            openSettings(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        } else {
            prefs.edit().putBoolean(p, true).apply()
            permLauncher.launch(arrayOf(p))
        }
    }

    private fun openSettings(action: String) {
        runCatching { startActivity(Intent(action, Uri.parse("package:$packageName"))) }
            .recoverCatching { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))) }
    }
}
