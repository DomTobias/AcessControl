package br.com.accesscontrol.di

import android.app.Application
import br.com.accesscontrol.BuildConfig
import br.com.accesscontrol.call.CallManager
import br.com.accesscontrol.call.CallNotifications
import br.com.accesscontrol.call.SipLine
import br.com.accesscontrol.call.telecom.TelecomBridge
import br.com.accesscontrol.door.DoorController
import br.com.accesscontrol.history.HistoryRepository
import br.com.accesscontrol.media.AudioRouting
import br.com.accesscontrol.media.Ringer
import br.com.accesscontrol.security.ConfigRepository
import br.com.accesscontrol.security.SessionRepository
import br.com.accesscontrol.sip.NetworkMonitor
import br.com.accesscontrol.sip.RoutingSipEngine
import br.com.accesscontrol.sip.SimulatedSipEngine
import br.com.accesscontrol.sip.SipEngine
import br.com.accesscontrol.sip.SipEngineFactory
import br.com.accesscontrol.status.EquipmentMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Injeção de dependências manual (sem Hilt/Dagger): tudo preguiçoso, nada pesado no
 * Application.onCreate. A biblioteca SIP só é carregada quando o serviço inicia.
 */
class AppGraph(private val app: Application) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val config by lazy { ConfigRepository(app) }
    val session by lazy { SessionRepository(app) }
    val history by lazy { HistoryRepository(app, scope) }

    /** Só no build de debug: chamadas simuladas (botão "Simular chamada"). */
    val simulator: SimulatedSipEngine? by lazy { if (BuildConfig.DEBUG) SimulatedSipEngine() else null }

    val engine: SipEngine by lazy {
        val real = SipEngineFactory.create(app)
        simulator?.let { RoutingSipEngine(real, it) } ?: real
    }

    val telecom by lazy { TelecomBridge(app) }
    val notifications by lazy { CallNotifications(app) { config.config.value } }
    private val ringer by lazy { Ringer(app) }
    private val audio by lazy { AudioRouting(app) }
    private val door by lazy { DoorController(engine) { config.config.value } }
    private val network by lazy { NetworkMonitor(app) { available, changed -> engine.onNetworkChanged(available, changed) } }

    val callManager by lazy {
        CallManager(scope, engine, ringer, audio, door, history, telecom, notifications) { config.config.value }
    }

    val line by lazy { SipLine(scope, engine, config, network, telecom).also { callManager } }
    val equipment by lazy { EquipmentMonitor(scope, config.config) }
}
