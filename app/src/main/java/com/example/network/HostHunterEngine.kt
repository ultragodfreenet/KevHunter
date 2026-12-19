package com.example.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLParameters
import javax.net.ssl.SSLSocket

enum class HostTestStatus(val label: String) {
    ALIVE("ALIVE"),
    DEAD("DEAD"),
    TIMEOUT("TIMEOUT"),
    DNS_ERROR("DNS ERROR"),
    OUT_OF_SCOPE("OUT OF SCOPE"),
    TLS_ERROR("TLS ERROR")
}

data class HostTestResult(
    val host: String,
    val sni: String,
    val port: Int,
    val connectionType: String,
    val category: String,
    val status: HostTestStatus,
    val responseTimeMs: Long,
    val dnsLatencyMs: Long,
    val tcpLatencyMs: Long,
    val tlsLatencyMs: Long,
    val resolvedIps: List<String>,
    val httpCode: Int?,
    val serverHeader: String?,
    val tlsProtocol: String?,
    val cipherSuite: String?,
    val certSubject: String?,
    val certIssuer: String?,
    val certExpiry: String?,
    val certValidNow: Boolean?,
    val logs: List<String>,
    val timestampMs: Long = System.currentTimeMillis()
)

class HostHunterEngine {

    private val timeFmt = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    private fun logLine(logs: MutableList<String>, msg: String) {
        logs.add("[${timeFmt.format(Date())}] $msg")
    }

    suspend fun runDiagnostic(
        rawHost: String,
        rawSni: String,
        port: Int,
        connectionType: String,
        category: String,
        timeoutMs: Int = 5000
    ): HostTestResult = withContext(Dispatchers.IO) {
        val host = cleanHost(rawHost)
        val sni = cleanHost(rawSni).ifBlank { host }
        val safePort = port.coerceIn(1, 65535)
        val logs = mutableListOf<String>()
        val startTotal = System.nanoTime()

        logLine(logs, "Target: $host:$safePort ($connectionType | $category)")
        if (sni != host) logLine(logs, "SNI override: $sni")
        logLine(logs, "Note: Reachability does NOT confirm zero-rated billing.")

        // 1. DNS Resolution
        var dnsLatencyMs = 0L
        val resolvedAddresses: List<InetAddress> = try {
            val dnsStart = System.nanoTime()
            val addrs = InetAddress.getAllByName(host).toList()
            dnsLatencyMs = nanosToMs(System.nanoTime() - dnsStart)
            logLine(logs, "DNS OK -> ${addrs.joinToString { it.hostAddress ?: "?" }} (${dnsLatencyMs}ms)")
            addrs
        } catch (e: UnknownHostException) {
            logLine(logs, "DNS ERROR -> Unable to resolve host '$host': ${e.message}")
            return@withContext HostTestResult(
                host = host, sni = sni, port = safePort, connectionType = connectionType,
                category = category, status = HostTestStatus.DNS_ERROR,
                responseTimeMs = nanosToMs(System.nanoTime() - startTotal),
                dnsLatencyMs = 0, tcpLatencyMs = 0, tlsLatencyMs = 0,
                resolvedIps = emptyList(), httpCode = null, serverHeader = null,
                tlsProtocol = null, cipherSuite = null, certSubject = null,
                certIssuer = null, certExpiry = null, certValidNow = null, logs = logs
            )
        } catch (e: Exception) {
            logLine(logs, "DNS ERROR -> ${e.javaClass.simpleName}: ${e.message}")
            return@withContext HostTestResult(
                host = host, sni = sni, port = safePort, connectionType = connectionType,
                category = category, status = HostTestStatus.DNS_ERROR,
                responseTimeMs = nanosToMs(System.nanoTime() - startTotal),
                dnsLatencyMs = 0, tcpLatencyMs = 0, tlsLatencyMs = 0,
                resolvedIps = emptyList(), httpCode = null, serverHeader = null,
                tlsProtocol = null, cipherSuite = null, certSubject = null,
                certIssuer = null, certExpiry = null, certValidNow = null, logs = logs
            )
        }

        val localSubnets = LocalNetworkScope.getLocalSubnets()
        val localAddresses = resolvedAddresses.filter { LocalNetworkScope.isLocalAddress(it, localSubnets) }
        val resolvedIps = localAddresses.mapNotNull { it.hostAddress }.distinct()
        val primaryIp = resolvedIps.firstOrNull()
        if (primaryIp == null) {
            logLine(logs, "OUT OF SCOPE -> Only hosts in the device's private local IPv4 subnet can be tested.")
            return@withContext HostTestResult(
                host = host, sni = sni, port = safePort, connectionType = connectionType,
                category = category, status = HostTestStatus.OUT_OF_SCOPE,
                responseTimeMs = nanosToMs(System.nanoTime() - startTotal),
                dnsLatencyMs = dnsLatencyMs, tcpLatencyMs = 0, tlsLatencyMs = 0,
                resolvedIps = emptyList(), httpCode = null, serverHeader = null,
                tlsProtocol = null, cipherSuite = null, certSubject = null,
                certIssuer = null, certExpiry = null, certValidNow = null, logs = logs
            )
        }

        // 2. TCP Connectivity Test
        var tcpLatencyMs = 0L
        try {
            val tcpStart = System.nanoTime()
            Socket().use { socket ->
                socket.connect(InetSocketAddress(primaryIp, safePort), timeoutMs)
            }
            tcpLatencyMs = nanosToMs(System.nanoTime() - tcpStart)
            logLine(logs, "TCP OK -> $primaryIp:$safePort reachable (${tcpLatencyMs}ms)")
        } catch (e: SocketTimeoutException) {
            logLine(logs, "TIMEOUT -> TCP connect timed out after ${timeoutMs}ms on $primaryIp:$safePort")
            return@withContext HostTestResult(
                host = host, sni = sni, port = safePort, connectionType = connectionType,
                category = category, status = HostTestStatus.TIMEOUT,
                responseTimeMs = nanosToMs(System.nanoTime() - startTotal),
                dnsLatencyMs = dnsLatencyMs, tcpLatencyMs = 0, tlsLatencyMs = 0,
                resolvedIps = resolvedIps, httpCode = null, serverHeader = null,
                tlsProtocol = null, cipherSuite = null, certSubject = null,
                certIssuer = null, certExpiry = null, certValidNow = null, logs = logs
            )
        } catch (e: IOException) {
            logLine(logs, "DEAD -> TCP connect refused/failed: ${e.message}")
            return@withContext HostTestResult(
                host = host, sni = sni, port = safePort, connectionType = connectionType,
                category = category, status = HostTestStatus.DEAD,
                responseTimeMs = nanosToMs(System.nanoTime() - startTotal),
                dnsLatencyMs = dnsLatencyMs, tcpLatencyMs = 0, tlsLatencyMs = 0,
                resolvedIps = resolvedIps, httpCode = null, serverHeader = null,
                tlsProtocol = null, cipherSuite = null, certSubject = null,
                certIssuer = null, certExpiry = null, certValidNow = null, logs = logs
            )
        }

        // 3. TLS Handshake & Certificate Validation (when TLS/HTTPS/SNI or port 443)
        var tlsLatencyMs = 0L
        var tlsProtocol: String? = null
        var cipherSuite: String? = null
        var certSubject: String? = null
        var certIssuer: String? = null
        var certExpiry: String? = null
        var certValidNow: Boolean? = null

        val shouldProbeTls = category.equals("TLS", ignoreCase = true) ||
            connectionType.contains("HTTPS", ignoreCase = true) ||
            connectionType.contains("TLS", ignoreCase = true) ||
            connectionType.contains("SNI", ignoreCase = true) ||
            safePort == 443

        if (shouldProbeTls) {
            try {
                val tlsStart = System.nanoTime()
                val sslContext = SSLContext.getInstance("TLS")
                sslContext.init(null, null, null)
                val factory = sslContext.socketFactory
                Socket().use { rawSocket ->
                    rawSocket.connect(InetSocketAddress(primaryIp, safePort), timeoutMs)
                    val sslSocket = factory.createSocket(rawSocket, sni, safePort, true) as SSLSocket
                    sslSocket.soTimeout = timeoutMs
                    val params: SSLParameters = sslSocket.sslParameters
                    params.serverNames = listOf(SNIHostName(sni))
                    sslSocket.sslParameters = params
                    sslSocket.startHandshake()
                    tlsLatencyMs = nanosToMs(System.nanoTime() - tlsStart)

                    val session = sslSocket.session
                    tlsProtocol = session.protocol
                    cipherSuite = session.cipherSuite
                    logLine(logs, "TLS OK -> $tlsProtocol | $cipherSuite (${tlsLatencyMs}ms)")

                    val peerCert = session.peerCertificates.firstOrNull() as? X509Certificate
                    if (peerCert != null) {
                        certSubject = peerCert.subjectX500Principal.name
                        certIssuer = peerCert.issuerX500Principal.name
                        val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                        certExpiry = dateFmt.format(peerCert.notAfter)
                        certValidNow = runCatching { peerCert.checkValidity(); true }.getOrDefault(false)
                        logLine(logs, "CERT -> Subject: ${certSubject?.take(64)} | Expires: $certExpiry | Valid: $certValidNow")
                    }
                    sslSocket.close()
                }
            } catch (e: SSLHandshakeException) {
                logLine(logs, "TLS ERROR -> Handshake failed (SNI=$sni): ${e.message}")
                return@withContext HostTestResult(
                    host = host, sni = sni, port = safePort, connectionType = connectionType,
                    category = category, status = HostTestStatus.TLS_ERROR,
                    responseTimeMs = nanosToMs(System.nanoTime() - startTotal),
                    dnsLatencyMs = dnsLatencyMs, tcpLatencyMs = tcpLatencyMs, tlsLatencyMs = 0,
                    resolvedIps = resolvedIps, httpCode = null, serverHeader = null,
                    tlsProtocol = null, cipherSuite = null, certSubject = null,
                    certIssuer = null, certExpiry = null, certValidNow = false, logs = logs
                )
            } catch (e: SocketTimeoutException) {
                logLine(logs, "TIMEOUT -> TLS handshake timed out after ${timeoutMs}ms")
                return@withContext HostTestResult(
                    host = host, sni = sni, port = safePort, connectionType = connectionType,
                    category = category, status = HostTestStatus.TIMEOUT,
                    responseTimeMs = nanosToMs(System.nanoTime() - startTotal),
                    dnsLatencyMs = dnsLatencyMs, tcpLatencyMs = tcpLatencyMs, tlsLatencyMs = 0,
                    resolvedIps = resolvedIps, httpCode = null, serverHeader = null,
                    tlsProtocol = null, cipherSuite = null, certSubject = null,
                    certIssuer = null, certExpiry = null, certValidNow = null, logs = logs
                )
            } catch (e: Exception) {
                logLine(logs, "TLS ERROR -> ${e.javaClass.simpleName}: ${e.message}")
                return@withContext HostTestResult(
                    host = host, sni = sni, port = safePort, connectionType = connectionType,
                    category = category, status = HostTestStatus.TLS_ERROR,
                    responseTimeMs = nanosToMs(System.nanoTime() - startTotal),
                    dnsLatencyMs = dnsLatencyMs, tcpLatencyMs = tcpLatencyMs, tlsLatencyMs = 0,
                    resolvedIps = resolvedIps, httpCode = null, serverHeader = null,
                    tlsProtocol = null, cipherSuite = null, certSubject = null,
                    certIssuer = null, certExpiry = null, certValidNow = false, logs = logs
                )
            }
        }

        // 4. HTTP / HTTPS Probe (for Advanced / HTTP / HTTPS)
        var httpCode: Int? = null
        var serverHeader: String? = null
        val shouldProbeHttp = category.equals("Advanced", ignoreCase = true) ||
            connectionType.contains("HTTP", ignoreCase = true)

        if (shouldProbeHttp && !connectionType.equals("TCP", ignoreCase = true)) {
            val scheme = if (shouldProbeTls) "https" else "http"
            val url = "$scheme://$host:$safePort/"
            val client = OkHttpClient.Builder()
                .connectTimeout(timeoutMs.toLong(), TimeUnit.MILLISECONDS)
                .readTimeout(timeoutMs.toLong(), TimeUnit.MILLISECONDS)
                .followRedirects(false)
                .build()
            try {
                val reqBuilder = Request.Builder().url(url).head()
                    .header("User-Agent", "KevHunter-Diagnostics/1.0")
                if (sni.isNotBlank() && sni != host) {
                    reqBuilder.header("Host", sni)
                }
                val httpStart = System.nanoTime()
                client.newCall(reqBuilder.build()).execute().use { resp ->
                    val httpMs = nanosToMs(System.nanoTime() - httpStart)
                    httpCode = resp.code
                    serverHeader = resp.header("Server")
                    logLine(logs, "HTTP OK -> ${resp.protocol} ${resp.code} ${resp.message} (${httpMs}ms)")
                    if (!serverHeader.isNullOrBlank()) logLine(logs, "HEADER -> Server: $serverHeader")
                    resp.header("Location")?.let { logLine(logs, "HEADER -> Location: $it") }
                }
            } catch (e: Exception) {
                logLine(logs, "WARN -> HTTP probe note: ${e.javaClass.simpleName}: ${e.message}")
            }
        }

        val totalMs = nanosToMs(System.nanoTime() - startTotal)
        logLine(logs, "RESULT: ALIVE | Total diagnostic time: ${totalMs}ms")

        HostTestResult(
            host = host,
            sni = sni,
            port = safePort,
            connectionType = connectionType,
            category = category,
            status = HostTestStatus.ALIVE,
            responseTimeMs = totalMs,
            dnsLatencyMs = dnsLatencyMs,
            tcpLatencyMs = tcpLatencyMs,
            tlsLatencyMs = tlsLatencyMs,
            resolvedIps = resolvedIps,
            httpCode = httpCode,
            serverHeader = serverHeader,
            tlsProtocol = tlsProtocol,
            cipherSuite = cipherSuite,
            certSubject = certSubject,
            certIssuer = certIssuer,
            certExpiry = certExpiry,
            certValidNow = certValidNow,
            logs = logs
        )
    }

    private fun cleanHost(input: String): String {
        return input.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore("/")
            .substringBefore("?")
            .trim()
    }

    private fun nanosToMs(nanos: Long): Long = (nanos / 1_000_000L).coerceAtLeast(1L)
}
