package br.com.accesscontrol.status

import android.os.SystemClock
import br.com.accesscontrol.security.ProvisionedConfig
import br.com.accesscontrol.sip.SipTransport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket

enum class Health { UNKNOWN, ONLINE, UNSTABLE, OFFLINE }

data class EquipmentStatus(val reader: Health = Health.UNKNOWN, val pbxLatencyMs: Long? = null)

/**
 * Status do card "Porta deste setor": alcance do leitor na rede (conexão TCP à porta web)
 * e latência até o PABX. Só roda com a tela Início visível (sem polling em segundo plano).
 * A fechadura é acionada pelo leitor: o app não tem retorno próprio dela.
 */
class EquipmentMonitor(private val scope: CoroutineScope, private val config: StateFlow<ProvisionedConfig?>) {
    private val _status = MutableStateFlow(EquipmentStatus())
    val status: StateFlow<EquipmentStatus> = _status.asStateFlow()
    private var job: Job? = null
    private var failures = 0

    fun setVisible(visible: Boolean) {
        if (!visible) { job?.cancel(); job = null; return }
        if (job?.isActive == true) return
        job = scope.launch {
            while (isActive) {
                probeOnce()
                delay(20_000)
            }
        }
    }

    private suspend fun probeOnce() = withContext(Dispatchers.IO) {
        val cfg = config.value ?: return@withContext
        val reader = if (cfg.readerHost.isBlank()) Health.UNKNOWN else {
            val t = connectMs(cfg.readerHost, cfg.readerProbePort)
            when {
                t == null -> { failures++; if (failures >= 2) Health.OFFLINE else Health.UNSTABLE }
                t < 300 -> { failures = 0; Health.ONLINE }
                else -> { failures = 0; Health.UNSTABLE }
            }
        }
        val pbx = if (cfg.sipTransport == SipTransport.TCP) connectMs(cfg.sipServer, cfg.sipPort) else null
        _status.value = EquipmentStatus(reader, pbx)
    }

    private fun connectMs(host: String, port: Int): Long? = runCatching {
        val t0 = SystemClock.elapsedRealtime()
        Socket().use { it.connect(InetSocketAddress(host, port), 1500) }
        SystemClock.elapsedRealtime() - t0
    }.getOrNull()
}
