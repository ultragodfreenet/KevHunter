package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ActivityEventEntity
import com.example.data.local.LocalDatabase
import com.example.network.CyberToolsEngine
import com.example.network.DnsRecordItem
import com.example.network.LanHostItem
import com.example.network.PingSummary
import com.example.network.PortScanItem
import com.example.ui.components.GlowingActionButton
import com.example.ui.components.NeonCard
import com.example.ui.components.StatusPill
import com.example.ui.components.TerminalLogBox
import com.example.ui.theme.CyberBorderSubtle
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.StatusAlive
import com.example.ui.theme.StatusDead
import com.example.ui.theme.StatusWarn
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@Composable
fun CyberToolsScreen(localDb: LocalDatabase) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val engine = remember { CyberToolsEngine() }

    val toolTabs = listOf("Port Scan", "LAN Scan", "DNS", "Password", "Hash", "Ping", "Traceroute")
    var activeTool by remember { mutableIntStateOf(0) }

    // Shared / per-tool states
    var targetHost by remember { mutableStateOf("") }
    var customPorts by remember { mutableStateOf("22,53,80,443,1194,8080,8443,51820") }
    var portResults by remember { mutableStateOf<List<PortScanItem>>(emptyList()) }
    var lanResults by remember { mutableStateOf<List<LanHostItem>>(emptyList()) }
    var dnsType by remember { mutableStateOf("ALL") }
    var dnsResults by remember { mutableStateOf<List<DnsRecordItem>>(emptyList()) }
    var pingSummary by remember { mutableStateOf<PingSummary?>(null) }
    var traceLines by remember { mutableStateOf<List<String>>(emptyList()) }
    var isRunning by remember { mutableStateOf(false) }
    var scopeError by remember { mutableStateOf<String?>(null) }

    // Password generator state
    var pwdLength by remember { mutableFloatStateOf(20f) }
    var useUpper by remember { mutableStateOf(true) }
    var useLower by remember { mutableStateOf(true) }
    var useDigits by remember { mutableStateOf(true) }
    var useSymbols by remember { mutableStateOf(true) }
    var generatedPwd by remember { mutableStateOf("") }
    var pwdEntropy by remember { mutableStateOf(0.0) }

    // Hash calculator state
    var hashInput by remember { mutableStateOf("") }
    val hashOutputs = remember(hashInput) {
        if (hashInput.isEmpty()) emptyMap() else engine.computeHashes(hashInput)
    }

    fun copyToClipboard(label: String, value: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, value))
        Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text("CYBER TOOLS", style = MaterialTheme.typography.headlineLarge, color = NeonCyan)
            Text("Network probes are limited to this device's private local subnet.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            toolTabs.forEachIndexed { idx, label ->
                FilterChip(
                    selected = activeTool == idx,
                    onClick = { activeTool = idx },
                    label = { Text(label) },
                    colors = cyberChipColors(if (idx % 2 == 0) NeonCyan else NeonPurple)
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (scopeError != null) {
                item {
                    Text(scopeError.orEmpty(), color = StatusDead, style = MaterialTheme.typography.bodySmall)
                }
            }

            // Authorised-use banner for active scanners
            if (activeTool in listOf(0, 1, 5, 6)) {
                item {
                    NeonCard(
                        borderColors = listOf(StatusWarn.copy(alpha = 0.5f), CyberBorderSubtle),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Security, contentDescription = null, tint = StatusWarn)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "Authorised testing only. Scan only networks and hosts you own or have permission to test.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            when (activeTool) {
                // 0: Port Scanner
                0 -> {
                    item {
                        NeonCard {
                            OutlinedTextField(value = targetHost, onValueChange = { targetHost = it; scopeError = null }, label = { Text("Local subnet host / IPv4") }, singleLine = true, colors = cyberTextFieldColors(), modifier = Modifier.fillMaxWidth())
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(value = customPorts, onValueChange = { customPorts = it }, label = { Text("Ports (comma-separated)") }, singleLine = true, colors = cyberTextFieldColors(), modifier = Modifier.fillMaxWidth())
                            Spacer(modifier = Modifier.height(10.dp))
                            GlowingActionButton(
                                text = if (isRunning) "Scanning Ports..." else "Start Port Scan",
                                icon = Icons.Filled.PlayArrow,
                                loading = isRunning,
                                testTag = "tool_port_scan_button",
                                onClick = {
                                    val ports = customPorts.split(",").mapNotNull { it.trim().toIntOrNull() }.filter { it in 1..65535 }
                                    if (targetHost.isBlank() || ports.isEmpty()) {
                                        scopeError = "Enter a local subnet host and at least one valid port."
                                        return@GlowingActionButton
                                    }
                                    isRunning = true
                                    scopeError = null
                                    scope.launch {
                                        try {
                                            portResults = engine.scanPorts(targetHost, ports)
                                            localDb.activityEventDao().insert(
                                                ActivityEventEntity(type = "TOOL", title = "Port Scan: $targetHost", detail = "${portResults.count { it.isOpen }}/${portResults.size} open", status = "INFO", timestampEpochMs = System.currentTimeMillis())
                                            )
                                        } catch (e: IllegalArgumentException) {
                                            scopeError = e.message
                                        } finally {
                                            isRunning = false
                                        }
                                    }
                                }
                            )
                        }
                    }
                    items(portResults) { item ->
                        NeonCard(
                            borderColors = listOf((if (item.isOpen) StatusAlive else CyberBorderSubtle), CyberBorderSubtle),
                            contentPadding = PaddingValues(12.dp)
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Port ${item.port} (${item.service})", fontFamily = JetBrainsMonoFamily, color = TextPrimary)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (item.isOpen) Text("${item.latencyMs}ms", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = NeonCyan)
                                    StatusPill(if (item.isOpen) "OPEN" else "CLOSED", if (item.isOpen) StatusAlive else StatusDead, showDot = false)
                                }
                            }
                        }
                    }
                }

                // 1: Network / LAN Scanner
                1 -> {
                    item {
                        val subnets = remember { engine.getLocalSubnets() }
                        NeonCard {
                            Text("Active Subnets: ${subnets.joinToString { it.cidr }.ifEmpty { "Unavailable" }}", style = MaterialTheme.typography.titleMedium, color = NeonCyan)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Probes common service ports on private IPv4 subnets from /24 through /30 attached to this device.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            Spacer(modifier = Modifier.height(10.dp))
                            GlowingActionButton(
                                text = if (isRunning) "Scanning LAN..." else "Scan Local Network",
                                loading = isRunning,
                                enabled = subnets.isNotEmpty(),
                                testTag = "tool_lan_scan_button",
                                onClick = {
                                    if (subnets.isEmpty()) return@GlowingActionButton
                                    isRunning = true
                                    scopeError = null
                                    scope.launch {
                                        try {
                                            lanResults = engine.scanLocalSubnet()
                                        } catch (e: IllegalStateException) {
                                            scopeError = e.message
                                        } finally {
                                            isRunning = false
                                        }
                                    }
                                }
                            )
                        }
                    }
                    items(lanResults) { host ->
                        NeonCard(contentPadding = PaddingValues(12.dp)) {
                            Text(host.ip, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, color = StatusAlive)
                            Text("Host: ${host.hostname}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            Text("Open ports: ${host.openPorts.joinToString()} • ${host.latencyMs}ms", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = NeonCyan)
                        }
                    }
                }

                // 2: Native DNS Lookup (NO external API!)
                2 -> {
                    item {
                        NeonCard {
                            OutlinedTextField(value = targetHost, onValueChange = { targetHost = it }, label = { Text("Domain / Hostname") }, singleLine = true, colors = cyberTextFieldColors(), modifier = Modifier.fillMaxWidth())
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("ALL", "A", "AAAA", "PTR").forEach { t ->
                                    FilterChip(selected = dnsType == t, onClick = { dnsType = t }, label = { Text(t) }, colors = cyberChipColors())
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            GlowingActionButton(
                                text = if (isRunning) "Resolving..." else "Run Native DNS Lookup",
                                loading = isRunning,
                                testTag = "tool_dns_button",
                                onClick = {
                                    isRunning = true
                                    scope.launch {
                                        dnsResults = engine.dnsLookup(targetHost, dnsType)
                                        isRunning = false
                                    }
                                }
                            )
                        }
                    }
                    items(dnsResults) { rec ->
                        NeonCard(contentPadding = PaddingValues(12.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                StatusPill(rec.type, ElectricBlue, showDot = false)
                                Text(rec.name, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(rec.data, fontFamily = JetBrainsMonoFamily, fontSize = 12.sp, color = StatusAlive)
                        }
                    }
                }

                // 3: Password Generator
                3 -> {
                    item {
                        NeonCard {
                            Text("Length: ${pwdLength.toInt()} chars", style = MaterialTheme.typography.titleMedium, color = NeonCyan)
                            Slider(value = pwdLength, onValueChange = { pwdLength = it }, valueRange = 8f..48f)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                ToggleLabel("A–Z", useUpper) { useUpper = it }
                                ToggleLabel("a–z", useLower) { useLower = it }
                                ToggleLabel("0–9", useDigits) { useDigits = it }
                                ToggleLabel("!@#", useSymbols) { useSymbols = it }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            GlowingActionButton(
                                text = "Generate Secure Password",
                                testTag = "tool_pwd_button",
                                onClick = {
                                    val (p, ent) = engine.generatePassword(pwdLength.toInt(), useUpper, useLower, useDigits, useSymbols)
                                    generatedPwd = p
                                    pwdEntropy = ent
                                }
                            )
                            if (generatedPwd.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(12.dp))
                                NeonCard(borderColors = listOf(StatusAlive, NeonCyan), contentPadding = PaddingValues(12.dp)) {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(generatedPwd, fontFamily = JetBrainsMonoFamily, fontSize = 13.sp, color = StatusAlive, modifier = Modifier.weight(1f))
                                        IconButton(onClick = { copyToClipboard("Password", generatedPwd) }) {
                                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy password", tint = NeonCyan)
                                        }
                                    }
                                    Text("Estimated entropy: ${"%.1f".format(pwdEntropy)} bits (SecureRandom)", fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = TextMuted)
                                }
                            }
                        }
                    }
                }

                // 4: Hash Calculator
                4 -> {
                    item {
                        NeonCard {
                            OutlinedTextField(
                                value = hashInput,
                                onValueChange = { hashInput = it },
                                label = { Text("Input text to hash") },
                                minLines = 2,
                                maxLines = 4,
                                colors = cyberTextFieldColors(),
                                modifier = Modifier.fillMaxWidth().testTag("tool_hash_input")
                            )
                        }
                    }
                    items(hashOutputs.entries.toList()) { (algo, digest) ->
                        NeonCard(contentPadding = PaddingValues(12.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                StatusPill(algo, NeonPurple, showDot = false)
                                IconButton(onClick = { copyToClipboard(algo, digest) }) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copy $algo hash", tint = NeonCyan)
                                }
                            }
                            Text(digest, fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = TextPrimary)
                        }
                    }
                }

                // 5: Ping Tool
                5 -> {
                    item {
                        NeonCard {
                            OutlinedTextField(value = targetHost, onValueChange = { targetHost = it; scopeError = null }, label = { Text("Local subnet host / IPv4 to ping") }, singleLine = true, colors = cyberTextFieldColors(), modifier = Modifier.fillMaxWidth())
                            Spacer(modifier = Modifier.height(10.dp))
                            GlowingActionButton(
                                text = if (isRunning) "Pinging..." else "Run Ping (4 packets)",
                                loading = isRunning,
                                testTag = "tool_ping_button",
                                onClick = {
                                    if (targetHost.isBlank()) {
                                        scopeError = "Enter a host in the device's local subnet."
                                        return@GlowingActionButton
                                    }
                                    isRunning = true
                                    scopeError = null
                                    scope.launch {
                                        try {
                                            pingSummary = engine.runPing(targetHost, 4)
                                        } catch (e: IllegalArgumentException) {
                                            scopeError = e.message
                                        } finally {
                                            isRunning = false
                                        }
                                    }
                                }
                            )
                        }
                    }
                    pingSummary?.let { p ->
                        item {
                            NeonCard(borderColors = listOf(if (p.received > 0) StatusAlive else StatusDead, ElectricBlue)) {
                                Text("Method: ${p.methodUsed} • Loss: ${"%.0f".format(p.lossPercent)}% (${p.received}/${p.sent})", fontFamily = JetBrainsMonoFamily, color = NeonCyan, fontSize = 12.sp)
                                Text("Min ${p.minMs}ms | Avg ${p.avgMs}ms | Max ${p.maxMs}ms", fontFamily = JetBrainsMonoFamily, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        item { TerminalLogBox(logs = p.lines) }
                    }
                }

                // 6: Traceroute
                6 -> {
                    item {
                        NeonCard {
                            OutlinedTextField(value = targetHost, onValueChange = { targetHost = it; scopeError = null }, label = { Text("Local subnet destination IPv4") }, singleLine = true, colors = cyberTextFieldColors(), modifier = Modifier.fillMaxWidth())
                            Spacer(modifier = Modifier.height(10.dp))
                            GlowingActionButton(
                                text = if (isRunning) "Tracing Route..." else "Run Traceroute",
                                loading = isRunning,
                                testTag = "tool_trace_button",
                                onClick = {
                                    if (targetHost.isBlank()) {
                                        scopeError = "Enter a host in the device's local subnet."
                                        return@GlowingActionButton
                                    }
                                    isRunning = true
                                    scopeError = null
                                    scope.launch {
                                        try {
                                            traceLines = engine.runTraceroute(targetHost, 12)
                                        } catch (e: IllegalArgumentException) {
                                            scopeError = e.message
                                        } finally {
                                            isRunning = false
                                        }
                                    }
                                }
                            )
                        }
                    }
                    if (traceLines.isNotEmpty()) {
                        item { TerminalLogBox(logs = traceLines) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleLabel(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onChange)
        Text(label, fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = TextPrimary)
    }
}
