package com.example.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.net.Inet4Address
import java.net.NetworkInterface

data class LiveNetworkInfo(
    val connected: Boolean = false,
    val transport: String = "Offline",
    val isVpnActive: Boolean = false,
    val isMetered: Boolean = false,
    val ipv4Address: String = "Unavailable",
    val ipv6Address: String = "Unavailable",
    val dnsServers: List<String> = emptyList(),
    val interfaceName: String = "—",
    val downstreamKbps: Int = 0,
    val upstreamKbps: Int = 0,
    val validated: Boolean = false
)

class NetworkInfoProvider(private val context: Context) {

    private val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    fun snapshot(): LiveNetworkInfo {
        val activeNetwork = cm.activeNetwork ?: return LiveNetworkInfo()
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return LiveNetworkInfo()
        val lp = cm.getLinkProperties(activeNetwork)
        return buildInfo(caps, lp)
    }

    fun observe(): Flow<LiveNetworkInfo> = callbackFlow {
        trySend(snapshot())

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(snapshot())
            }

            override fun onLost(network: Network) {
                trySend(snapshot())
            }

            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                trySend(buildInfo(caps, cm.getLinkProperties(network)))
            }

            override fun onLinkPropertiesChanged(network: Network, lp: LinkProperties) {
                val caps = cm.getNetworkCapabilities(network)
                if (caps != null) trySend(buildInfo(caps, lp))
            }
        }

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        runCatching { cm.registerNetworkCallback(request, callback) }
        awaitClose { runCatching { cm.unregisterNetworkCallback(callback) } }
    }

    private fun buildInfo(caps: NetworkCapabilities, lp: LinkProperties?): LiveNetworkInfo {
        val transport = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile Data"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            else -> "Connected"
        }
        val linkAddrs = lp?.linkAddresses?.map { it.address }.orEmpty()
        val ipv4 = linkAddrs.firstOrNull { it is Inet4Address }?.hostAddress
            ?: findFallbackIpv4()
            ?: "Unavailable"
        val ipv6 = linkAddrs.firstOrNull { it !is Inet4Address }?.hostAddress ?: "—"
        val dns = lp?.dnsServers?.mapNotNull { it.hostAddress }.orEmpty()
        val isValidated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        return LiveNetworkInfo(
            connected = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
            transport = transport,
            isVpnActive = caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN),
            isMetered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED),
            ipv4Address = ipv4,
            ipv6Address = ipv6,
            dnsServers = dns,
            interfaceName = lp?.interfaceName ?: "—",
            downstreamKbps = caps.linkDownstreamBandwidthKbps,
            upstreamKbps = caps.linkUpstreamBandwidthKbps,
            validated = isValidated
        )
    }

    private fun findFallbackIpv4(): String? {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        return addr.hostAddress
                    }
                }
            }
            null
        }.getOrNull()
    }
}
