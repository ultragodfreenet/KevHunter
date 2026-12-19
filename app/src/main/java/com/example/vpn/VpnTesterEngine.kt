package com.example.vpn

import com.example.network.HostHunterEngine
import com.example.network.HostTestStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.TimeUnit

data class VpnDiagnosticCheck(
    val title: String,
    val passed: Boolean,
    val detail: String,
    val latencyMs: Long = 0L
)

class VpnTesterEngine {

    private val hostHunter = HostHunterEngine()
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .build()

    suspend fun runFullSuite(
        host: String,
        sni: String,
        port: Int,
        activeConfig: ParsedVpnConfig?,
        isVpnInterfaceUp: Boolean,
        isInternetValidated: Boolean
    ): List<VpnDiagnosticCheck> = withContext(Dispatchers.IO) {
        val checks = mutableListOf<VpnDiagnosticCheck>()
        val cleanHost = host.trim().ifBlank { activeConfig?.serverHost.orEmpty() }
        val safePort = if (port in 1..65535) port else (activeConfig?.serverPort ?: 443)

        // 1. DNS Resolution Check
        val dnsStart = System.nanoTime()
        val resolved = runCatching { InetAddress.getAllByName(cleanHost).mapNotNull { it.hostAddress } }.getOrNull()
        val dnsMs = ((System.nanoTime() - dnsStart) / 1_000_000L).coerceAtLeast(1L)
        checks.add(
            VpnDiagnosticCheck(
                "DNS Resolution",
                !resolved.isNullOrEmpty(),
                if (!resolved.isNullOrEmpty()) "Resolved to ${resolved.first()}" else "Failed to resolve '$cleanHost'",
                dnsMs
            )
        )

        // 2. Host Reachability & TCP Port Test
        val diag = hostHunter.runDiagnostic(cleanHost, sni, safePort, "HTTPS", "TLS", 4000)
        checks.add(
            VpnDiagnosticCheck(
                "TCP Port ($safePort)",
                diag.tcpLatencyMs > 0,
                if (diag.tcpLatencyMs > 0) "Port open & accepting connections" else diag.status.label,
                diag.tcpLatencyMs
            )
        )

        // 3. SNI / TLS Diagnostics
        checks.add(
            VpnDiagnosticCheck(
                "SNI / TLS Handshake",
                diag.tlsProtocol != null && diag.status != HostTestStatus.TLS_ERROR,
                diag.tlsProtocol?.let { "$it | Valid cert: ${diag.certValidNow}" } ?: "No TLS session (${diag.status.label})",
                diag.tlsLatencyMs
            )
        )

        // 4. Server HTTP Response Test
        val httpStart = System.nanoTime()
        val httpCheck = runCatching {
            val req = Request.Builder().url("https://$cleanHost:$safePort/").head().build()
            httpClient.newCall(req).execute().use { r -> r.code }
        }.getOrNull()
        val httpMs = ((System.nanoTime() - httpStart) / 1_000_000L).coerceAtLeast(1L)
        checks.add(
            VpnDiagnosticCheck(
                "Server Response",
                httpCheck != null,
                if (httpCheck != null) "HTTP $httpCheck received" else "No HTTPS response on port $safePort",
                httpMs
            )
        )

        // 5. VPN Auth / Config Validation
        checks.add(
            VpnDiagnosticCheck(
                "VPN Config Auth Check",
                activeConfig?.isValid == true,
                activeConfig?.summary ?: "No configuration imported yet",
                0L
            )
        )

        // 6. Latency & Packet Loss (4 TCP samples)
        val ip = resolved?.firstOrNull()
        val rtts = mutableListOf<Long>()
        if (ip != null) {
            repeat(4) {
                val t0 = System.nanoTime()
                val ok = runCatching { Socket().use { s -> s.connect(InetSocketAddress(ip, safePort), 2000); true } }.getOrDefault(false)
                if (ok) rtts.add(((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(1L))
            }
        }
        val lossPct = ((4 - rtts.size) / 4.0) * 100.0
        val avg = if (rtts.isNotEmpty()) rtts.sum() / rtts.size else 0L
        checks.add(
            VpnDiagnosticCheck(
                "Latency & Jitter",
                rtts.isNotEmpty(),
                if (rtts.isNotEmpty()) "Min ${rtts.min()}ms / Avg ${avg}ms / Max ${rtts.max()}ms" else "All probes failed",
                avg
            )
        )
        checks.add(
            VpnDiagnosticCheck(
                "Packet Loss",
                lossPct <= 25.0,
                "${lossPct.toInt()}% loss (${rtts.size}/4 TCP probes ok)",
                0L
            )
        )

        // 7. Tunnel Interface State
        checks.add(
            VpnDiagnosticCheck(
                "Tunnel Connectivity",
                isVpnInterfaceUp,
                if (isVpnInterfaceUp) "Active OS VPN transport detected" else "No active OS VPN tunnel interface",
                0L
            )
        )

        // 8. Native OS Internet Verification
        checks.add(
            VpnDiagnosticCheck(
                "Internet Verification",
                isInternetValidated,
                if (isInternetValidated) "Android NetworkCapabilities validated" else "No validated internet capability",
                0L
            )
        )

        checks
    }
}
