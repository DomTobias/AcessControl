package br.com.accesscontrol.sip

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import br.com.accesscontrol.diag.AcLog

/**
 * Detecta perda/retorno de rede e troca Wi-Fi ↔ 4G (sem polling) e avisa o motor SIP,
 * que refaz o transporte e o registro imediatamente.
 */
class NetworkMonitor(context: Context, private val onChange: (available: Boolean, ipChanged: Boolean) -> Unit) {
    private val cm = context.getSystemService(ConnectivityManager::class.java)
    private var current: Network? = null
    private var registered = false
    private var lost = false

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            if (network != current) {
                val first = current == null
                current = network
                AcLog.i(AcLog.SIP, "Rede disponível (${describe(network)})${if (first && !lost) "" else " — troca/retorno de rede"}")
                onChange(true, !first || lost)
                lost = false
            }
        }

        override fun onLost(network: Network) {
            if (network == current) {
                current = null
                AcLog.w(AcLog.SIP, "Rede perdida")
                lost = true
                onChange(false, false)
            }
        }
    }

    fun start() {
        if (registered) return
        cm.registerDefaultNetworkCallback(callback)
        registered = true
    }

    fun stop() {
        if (!registered) return
        runCatching { cm.unregisterNetworkCallback(callback) }
        registered = false
        current = null
        lost = false
    }

    private fun describe(n: Network): String {
        val caps = cm.getNetworkCapabilities(n) ?: return "?"
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "dados móveis"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "outra"
        }
    }
}
