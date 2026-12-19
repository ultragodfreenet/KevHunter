package com.example.vpn

import android.util.Base64

data class ParsedVpnConfig(
    val protocol: String, // WIREGUARD or OPENVPN
    val serverHost: String,
    val serverPort: Int,
    val transportProto: String, // UDP / TCP
    val isValid: Boolean,
    val summary: String,
    val errors: List<String>,
    val warnings: List<String>
)

object VpnConfigParser {

    fun parseAndValidate(filename: String, rawContent: String): ParsedVpnConfig {
        val text = rawContent.trim()
        val lower = text.lowercase()
        val isWireGuard = filename.endsWith(".conf", ignoreCase = true) ||
            (lower.contains("[interface]") && lower.contains("[peer]"))
        val isOpenVpn = filename.endsWith(".ovpn", ignoreCase = true) ||
            lower.contains("remote ") || lower.contains("<ca>")

        return when {
            isWireGuard && !isOpenVpn -> parseWireGuard(text)
            isOpenVpn -> parseOpenVpn(text)
            else -> ParsedVpnConfig(
                protocol = "UNKNOWN",
                serverHost = "",
                serverPort = 0,
                transportProto = "UDP",
                isValid = false,
                summary = "Unrecognized configuration format.",
                errors = listOf("Expected WireGuard (.conf with [Interface]/[Peer]) or OpenVPN (.ovpn with remote directive)."),
                warnings = emptyList()
            )
        }
    }

    private fun parseWireGuard(text: String): ParsedVpnConfig {
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        var section = ""
        val iface = mutableMapOf<String, String>()
        val peer = mutableMapOf<String, String>()

        text.lines().forEach { rawLine ->
            val line = rawLine.substringBefore("#").trim()
            if (line.isEmpty()) return@forEach
            when {
                line.equals("[Interface]", ignoreCase = true) -> section = "IFACE"
                line.equals("[Peer]", ignoreCase = true) -> section = "PEER"
                line.contains("=") -> {
                    val key = line.substringBefore("=").trim().lowercase()
                    val value = line.substringAfter("=").trim()
                    if (section == "IFACE") iface[key] = value
                    else if (section == "PEER") peer[key] = value
                }
            }
        }

        val privKey = iface["privatekey"].orEmpty()
        val address = iface["address"].orEmpty()
        val pubKey = peer["publickey"].orEmpty()
        val endpoint = peer["endpoint"].orEmpty()
        val allowedIps = peer["allowedips"].orEmpty()

        if (!isValidWgKey(privKey)) errors.add("Invalid or missing [Interface] PrivateKey (must be 32-byte base64).")
        if (address.isBlank() || !address.contains("/")) errors.add("Missing or invalid [Interface] Address CIDR.")
        if (!isValidWgKey(pubKey)) errors.add("Invalid or missing [Peer] PublicKey (must be 32-byte base64).")
        if (allowedIps.isBlank()) warnings.add("No AllowedIPs specified; default routing may not apply.")
        if (!iface.containsKey("dns")) warnings.add("No DNS server set in [Interface].")

        var host = ""
        var port = 51820
        if (endpoint.isBlank()) {
            errors.add("Missing [Peer] Endpoint (host:port).")
        } else {
            val lastColon = endpoint.lastIndexOf(':')
            if (lastColon <= 0 || lastColon == endpoint.lastIndex) {
                errors.add("Endpoint must include host:port format.")
            } else {
                host = endpoint.substring(0, lastColon).trim('[', ']')
                val p = endpoint.substring(lastColon + 1).toIntOrNull()
                if (p == null || p !in 1..65535) errors.add("Invalid WireGuard endpoint port.")
                else port = p
            }
        }

        val isValid = errors.isEmpty()
        val summary = if (isValid) {
            "WireGuard | $host:$port | Addr: $address"
        } else {
            "WireGuard invalid (${errors.size} issue${if (errors.size == 1) "" else "s"})"
        }
        return ParsedVpnConfig("WIREGUARD", host, port, "UDP", isValid, summary, errors, warnings)
    }

    private fun parseOpenVpn(text: String): ParsedVpnConfig {
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        var host = ""
        var port = 1194
        var proto = "UDP"
        var hasClient = false
        var hasDev = false

        text.lines().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#") || line.startsWith(";")) return@forEach
            val tokens = line.split(Regex("\\s+"))
            when (tokens[0].lowercase()) {
                "remote" -> {
                    if (tokens.size >= 2) host = tokens[1]
                    if (tokens.size >= 3) port = tokens[2].toIntOrNull() ?: port
                    if (tokens.size >= 4) proto = tokens[3].uppercase()
                }
                "proto" -> if (tokens.size >= 2) proto = tokens[1].uppercase().removeSuffix("4").removeSuffix("6")
                "client" -> hasClient = true
                "dev" -> hasDev = true
            }
        }

        if (host.isBlank()) errors.add("Missing 'remote <host> <port>' directive.")
        if (port !in 1..65535) errors.add("Invalid OpenVPN remote port: $port.")
        if (!text.contains("<ca>", ignoreCase = true) && !text.contains("ca ", ignoreCase = true)) {
            errors.add("Missing CA certificate (<ca> block or ca directive).")
        }
        if (!hasClient) warnings.add("Missing 'client' directive.")
        if (!hasDev) warnings.add("Missing 'dev tun' directive.")
        if (!text.contains("<cert>", ignoreCase = true) && !text.contains("auth-user-pass", ignoreCase = true)) {
            warnings.add("No client <cert> or auth-user-pass found.")
        }

        val isValid = errors.isEmpty()
        val summary = if (isValid) {
            "OpenVPN ($proto) | $host:$port"
        } else {
            "OpenVPN invalid (${errors.size} issue${if (errors.size == 1) "" else "s"})"
        }
        return ParsedVpnConfig("OPENVPN", host, port, proto, isValid, summary, errors, warnings)
    }

    private fun isValidWgKey(key: String): Boolean {
        if (key.length != 44) return false
        return runCatching {
            Base64.decode(key, Base64.DEFAULT).size == 32
        }.getOrDefault(false)
    }
}
