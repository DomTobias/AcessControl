package br.com.accesscontrol.call

import br.com.accesscontrol.BuildConfig
import br.com.accesscontrol.call.telecom.TelecomBridge
import br.com.accesscontrol.diag.AcLog
import br.com.accesscontrol.security.ConfigRepository
import br.com.accesscontrol.sip.NetworkMonitor
import br.com.accesscontrol.sip.SipConfig
import br.com.accesscontrol.sip.SipEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Liga/desliga o ramal: registro SIP, monitor de rede e conta Telecom. Dono: SipService. */
class SipLine(
    private val scope: CoroutineScope,
    private val engine: SipEngine,
    private val configRepo: ConfigRepository,
    private val network: NetworkMonitor,
    private val telecom: TelecomBridge,
) {
    private var started = false

    fun start() {
        if (started) return
        started = true
        scope.launch {
            configRepo.refresh()
            val cfg = configRepo.config.value
            if (cfg == null) {
                AcLog.w(AcLog.SIP, "Sem configuração provisionada; registro não iniciado")
                return@launch
            }
            telecom.register()
            engine.start(
                SipConfig(
                    server = cfg.sipServer,
                    port = cfg.sipPort,
                    transport = cfg.sipTransport,
                    extension = cfg.extension,
                    authId = cfg.authId,
                    password = cfg.sipPassword,
                    displayName = "${cfg.sectorShort} ${cfg.extension}",
                    libLogLevel = if (BuildConfig.DEBUG) 4 else 1,
                )
            )
            network.start()
        }
    }

    fun stop() {
        if (!started) return
        started = false
        network.stop()
        engine.stop()
    }
}
