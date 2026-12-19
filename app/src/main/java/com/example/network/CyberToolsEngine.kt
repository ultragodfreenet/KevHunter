package com.example.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.zip.CRC32
import kotlin.math.log2

data class PortScanItem(val port: Int, val service: String, val isOpen: Boolean, val latencyMs: Long)
data class LanHostItem(val ip: String, val hostname: String, val openPorts: List<Int>, val latencyMs: Long)
data class DnsRecordItem(val type: String, val name: String, val data: String, val ttl: Int)
data class PingSummary(
    val target: String,
    val sent: Int,
    val received: Int,
    val lossPercent: Double,
    val minMs: Long,
    val avgMs: Long,
    val maxMs: Long,
    val lines: List<String>,
    val methodUsed: String
)

class CyberToolsEngine {

    private val commonServices = mapOf(
        21 to "FTP", 22 to "SSH", 23 to "Telnet", 25 to "SMTP",
        53 to "DNS", 80 to "HTTP", 110 to "POP3", 143 to "IMAP",
        443 to "HTTPS", 465 to "SMTPS", 587 to "Submission", 993 to "IMAPS",
        1080 to "SOCKS", 1194 to "OpenVPN", 3128 to "HTTP-Proxy",
        3306 to "MySQL", 5432 to "PostgreSQL", 8080 to "HTTP-Alt",
        8443 to "HTTPS-Alt", 8888 to "Proxy-Alt", 51820 to "WireGuard"
    )

    suspend fun scanPorts(host: String, ports: List<Int>, timeoutMs: Int = 900): List<PortScanItem> =
        withContext(Dispatchers.IO) {
            val cleanHost = host.trim().removePrefix("https://").removePrefix("http://").substringBefore("/")
            val resolvedIp = InetAddress.getByName(cleanHost).hostAddress ?: cleanHost
            val semaphore = Semaphore(16)
            coroutineScope {
                ports.distinct().sorted().map { port ->
                    async {
                        semaphore.withPermit {
                            val start = System.nanoTime()
                            val open = runCatching {
                                Socket().use { s ->
                                    s.connect(InetSocketAddress(resolvedIp, port), timeoutMs)
                                    true
                                }
                            }.getOrDefault(false)
                            val ms = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)
                            PortScanItem(port, commonServices[port] ?: "TCP", open, if (open) ms else 0L)
                        }
                    }
                }.awaitAll()
            }
        }

    fun getLocalSubnetPrefix(): String? {
        return runCatching {
            val ifaces = NetworkInterface.getNetworkInterfaces() ?: return null
            while (ifaces.hasMoreElements()) {
                val iface = ifaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress ?: continue
                        val parts = ip.split(".")
                        if (parts.size == 4) return "${parts[0]}.${parts[1]}.${parts[2]}"
                    }
                }
            }
            null
        }.getOrNull()
    }

    suspend fun scanLocalSubnet(prefix: String, rangeEnd: Int = 32): List<LanHostItem> =
        withContext(Dispatchers.IO) {
            val semaphore = Semaphore(16)
            val probePorts = listOf(80, 443, 22, 53, 8080)
            coroutineScope {
                (1..rangeEnd.coerceIn(1, 254)).map { lastOctet ->
                    async {
                        semaphore.withPermit {
                            val ip = "$prefix.$lastOctet"
                            val start = System.nanoTime()
                            val open = mutableListOf<Int>()
                            for (p in probePorts) {
                                val reachable = runCatching {
                                    Socket().use { s -> s.connect(InetSocketAddress(ip, p), 250); true }
                                }.getOrDefault(false)
                                if (reachable) open.add(p)
                            }
                            if (open.isNotEmpty()) {
                                val ms = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)
                                val name = runCatching { InetAddress.getByName(ip).canonicalHostName }.getOrDefault(ip)
                                LanHostItem(ip, name, open, ms)
                            } else null
                        }
                    }
                }.awaitAll().filterNotNull()
            }
        }

    suspend fun dnsLookup(domain: String, recordType: String): List<DnsRecordItem> =
        withContext(Dispatchers.IO) {
            val clean = domain.trim().removePrefix("https://").removePrefix("http://").substringBefore("/")
            val out = mutableListOf<DnsRecordItem>()
            runCatching {
                InetAddress.getAllByName(clean).forEach { addr ->
                    val resolvedType = if (addr is Inet4Address) "A" else "AAAA"
                    if (recordType == "ALL" || recordType == resolvedType || recordType == "PTR") {
                        out.add(
                            DnsRecordItem(
                                type = resolvedType,
                                name = if (recordType == "PTR") addr.canonicalHostName else clean,
                                data = addr.hostAddress ?: "",
                                ttl = 0
                            )
                        )
                    }
                }
            }
            if (out.isEmpty() && recordType !in listOf("A", "AAAA", "ALL", "PTR")) {
                out.add(
                    DnsRecordItem(
                        type = recordType,
                        name = clean,
                        data = "Native Android resolver supports A / AAAA / PTR records (no external DNS API).",
                        ttl = 0
                    )
                )
            }
            out
        }

    fun generatePassword(
        length: Int,
        includeUpper: Boolean,
        includeLower: Boolean,
        includeDigits: Boolean,
        includeSymbols: Boolean
    ): Pair<String, Double> {
        val pool = buildString {
            if (includeUpper) append("ABCDEFGHIJKLMNOPQRSTUVWXYZ")
            if (includeLower) append("abcdefghijklmnopqrstuvwxyz")
            if (includeDigits) append("0123456789")
            if (includeSymbols) append("!@#\$%^&*()-_=+[]{}<>?")
        }.ifEmpty { "abcdefghijklmnopqrstuvwxyz0123456789" }
        val rng = SecureRandom()
        val safeLen = length.coerceIn(6, 64)
        val pwd = buildString(safeLen) {
            repeat(safeLen) { append(pool[rng.nextInt(pool.length)]) }
        }
        val entropyBits = safeLen * log2(pool.length.toDouble())
        return pwd to entropyBits
    }

    fun computeHashes(input: String): Map<String, String> {
        val bytes = input.toByteArray(Charsets.UTF_8)
        val result = linkedMapOf<String, String>()
        listOf("MD5", "SHA-1", "SHA-256", "SHA-512").forEach { algo ->
            val digest = MessageDigest.getInstance(algo).digest(bytes)
            result[algo] = digest.joinToString("") { "%02x".format(it) }
        }
        val crc = CRC32().apply { update(bytes) }.value
        result["CRC32"] = "%08x".format(crc)
        return result
    }

    suspend fun runPing(target: String, count: Int = 4, fallbackPort: Int = 443): PingSummary =
        withContext(Dispatchers.IO) {
            val clean = target.trim().removePrefix("https://").removePrefix("http://").substringBefore("/")
            val safeCount = count.coerceIn(1, 10)
            // First try real system ICMP ping
            val icmpLines = mutableListOf<String>()
            val rtts = mutableListOf<Long>()
            val icmpWorked = runCatching {
                val proc = ProcessBuilder("/system/bin/ping", "-c", safeCount.toString(), "-W", "2", clean)
                    .redirectErrorStream(true)
                    .start()
                BufferedReader(InputStreamReader(proc.inputStream)).useLines { seq ->
                    seq.forEach { line ->
                        icmpLines.add(line)
                        val match = Regex("time=([0-9.]+)").find(line)
                        if (match != null) {
                            match.groupValues[1].toDoubleOrNull()?.let { rtts.add(it.toLong().coerceAtLeast(1L)) }
                        }
                    }
                }
                proc.waitFor()
                rtts.isNotEmpty()
            }.getOrDefault(false)

            if (icmpWorked) {
                val loss = ((safeCount - rtts.size).toDouble() / safeCount.toDouble()) * 100.0
                return@withContext PingSummary(
                    target = clean, sent = safeCount, received = rtts.size,
                    lossPercent = loss.coerceAtLeast(0.0),
                    minMs = rtts.minOrNull() ?: 0L,
                    avgMs = if (rtts.isNotEmpty()) rtts.sum() / rtts.size else 0L,
                    maxMs = rtts.maxOrNull() ?: 0L,
                    lines = icmpLines,
                    methodUsed = "ICMP"
                )
            }

            // Fallback to real TCP RTT probe (for devices/emulators blocking raw ICMP sockets)
            val lines = mutableListOf("ICMP restricted by OS — measuring real TCP RTT on port $fallbackPort")
            val ip = runCatching { InetAddress.getByName(clean).hostAddress ?: clean }.getOrElse {
                lines.add("DNS ERROR: Unable to resolve $clean")
                return@withContext PingSummary(clean, safeCount, 0, 100.0, 0, 0, 0, lines, "TCP-RTT")
            }
            val tcpRtts = mutableListOf<Long>()
            for (i in 1..safeCount) {
                val start = System.nanoTime()
                val ok = runCatching {
                    Socket().use { s -> s.connect(InetSocketAddress(ip, fallbackPort), 2500); true }
                }.getOrDefault(false)
                val ms = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)
                if (ok) {
                    tcpRtts.add(ms)
                    lines.add("Reply from $ip:$fallbackPort seq=$i time=${ms}ms")
                } else {
                    lines.add("Request timed out seq=$i ($ip:$fallbackPort)")
                }
            }
            val loss = ((safeCount - tcpRtts.size).toDouble() / safeCount.toDouble()) * 100.0
            PingSummary(
                target = clean, sent = safeCount, received = tcpRtts.size,
                lossPercent = loss.coerceAtLeast(0.0),
                minMs = tcpRtts.minOrNull() ?: 0L,
                avgMs = if (tcpRtts.isNotEmpty()) tcpRtts.sum() / tcpRtts.size else 0L,
                maxMs = tcpRtts.maxOrNull() ?: 0L,
                lines = lines,
                methodUsed = "TCP-RTT"
            )
        }

    suspend fun runTraceroute(target: String, maxHops: Int = 12): List<String> =
        withContext(Dispatchers.IO) {
            val clean = target.trim().removePrefix("https://").removePrefix("http://").substringBefore("/")
            val output = mutableListOf<String>()
            val resolvedIp = runCatching { InetAddress.getByName(clean).hostAddress ?: clean }.getOrElse {
                return@withContext listOf("DNS ERROR: Cannot resolve '$clean'")
            }
            output.add("Traceroute to $clean ($resolvedIp), max $maxHops hops:")
            for (ttl in 1..maxHops.coerceIn(1, 20)) {
                val line = runCatching {
                    val proc = ProcessBuilder("/system/bin/ping", "-c", "1", "-t", ttl.toString(), "-W", "2", resolvedIp)
                        .redirectErrorStream(true).start()
                    val text = proc.inputStream.bufferedReader().readText()
                    proc.waitFor()
                    val fromMatch = Regex("From ([0-9.]+)").find(text)
                    val timeMatch = Regex("time=([0-9.]+)").find(text)
                    val reached = text.contains("bytes from $resolvedIp", ignoreCase = true)
                    when {
                        reached -> "$ttl   $resolvedIp   ${timeMatch?.groupValues?.get(1) ?: "?"} ms  [DESTINATION]"
                        fromMatch != null -> "$ttl   ${fromMatch.groupValues[1]}   TTL exceeded"
                        else -> "$ttl   *   Request timed out / ICMP blocked"
                    }
                }.getOrElse { "$ttl   ICMP unavailable in current OS sandbox" }
                output.add(line)
                if (line.contains("[DESTINATION]")) break
            }
            output
        }
}
