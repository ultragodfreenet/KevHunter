package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ActivityEventEntity
import com.example.data.local.FavouriteHostEntity
import com.example.data.local.HostHistoryEntity
import com.example.data.local.LocalDatabase
import com.example.network.HostHunterEngine
import com.example.network.HostTestResult
import com.example.network.HostTestStatus
import com.example.ui.components.CyberOutlinedButton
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HostHunterScreen(
    localDb: LocalDatabase,
    history: List<HostHistoryEntity>,
    favourites: List<FavouriteHostEntity>,
    defaultTimeoutMs: Int
) {
    val engine = remember { HostHunterEngine() }
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) }
    var hostInput by remember { mutableStateOf("") }
    var sniInput by remember { mutableStateOf("") }
    var portInput by remember { mutableStateOf("443") }
    var connectionType by remember { mutableStateOf("HTTPS") }
    var category by remember { mutableStateOf("Basic") }
    var isTesting by remember { mutableStateOf(false) }
    var latestResult by remember { mutableStateOf<HostTestResult?>(null) }
    var inputError by remember { mutableStateOf<String?>(null) }

    val connectionTypes = listOf("HTTPS", "HTTP", "TLS/SNI", "TCP")
    val categories = listOf("Basic", "Advanced", "TLS")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text("HOST HUNTER", style = MaterialTheme.typography.headlineLarge, color = NeonCyan)
            Text(
                "DNS, TCP, SNI/TLS & HTTP diagnostics for the device's private local subnet",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = Color.Transparent,
            contentColor = NeonCyan
        ) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Scanner") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("History (${history.size})") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Saved (${favourites.size})") })
        }

        when (selectedTab) {
            0 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    NeonCard(borderColors = listOf(ElectricBlue, NeonPurple)) {
                        OutlinedTextField(
                            value = hostInput,
                            onValueChange = { hostInput = it; inputError = null },
                            label = { Text("Local subnet host / IPv4") },
                            placeholder = { Text("e.g. 192.168.1.10") },
                            singleLine = true,
                            colors = cyberTextFieldColors(),
                            modifier = Modifier.fillMaxWidth().testTag("hunter_host_input")
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = sniInput,
                                onValueChange = { sniInput = it },
                                label = { Text("SNI (optional)") },
                                placeholder = { Text("Default: host") },
                                singleLine = true,
                                colors = cyberTextFieldColors(),
                                modifier = Modifier.weight(1.4f).testTag("hunter_sni_input")
                            )
                            OutlinedTextField(
                                value = portInput,
                                onValueChange = { portInput = it.filter(Char::isDigit).take(5) },
                                label = { Text("Port") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                colors = cyberTextFieldColors(),
                                modifier = Modifier.weight(0.7f).testTag("hunter_port_input")
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Connection Type", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            connectionTypes.forEach { type ->
                                FilterChip(
                                    selected = connectionType == type,
                                    onClick = {
                                        connectionType = type
                                        if (type == "HTTP" && portInput == "443") portInput = "80"
                                        if (type == "HTTPS" && portInput == "80") portInput = "443"
                                    },
                                    label = { Text(type) },
                                    colors = cyberChipColors()
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Testing Category", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            categories.forEach { cat ->
                                FilterChip(
                                    selected = category == cat,
                                    onClick = { category = cat },
                                    label = { Text(cat) },
                                    colors = cyberChipColors(NeonPurple)
                                )
                            }
                        }
                        if (inputError != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(inputError!!, color = StatusDead, style = MaterialTheme.typography.bodySmall)
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        GlowingActionButton(
                            text = if (isTesting) "Running Diagnostics..." else "Test Host",
                            icon = Icons.Filled.Radar,
                            loading = isTesting,
                            testTag = "hunter_test_button",
                            onClick = {
                                if (hostInput.isBlank()) {
                                    inputError = "Enter a hostname or IPv4 address in the device's local subnet."
                                    return@GlowingActionButton
                                }
                                val parsedPort = portInput.toIntOrNull() ?: 443
                                if (parsedPort !in 1..65535) {
                                    inputError = "Port must be between 1 and 65535."
                                    return@GlowingActionButton
                                }
                                isTesting = true
                                scope.launch {
                                    val res = engine.runDiagnostic(
                                        rawHost = hostInput,
                                        rawSni = sniInput,
                                        port = parsedPort,
                                        connectionType = connectionType,
                                        category = category,
                                        timeoutMs = defaultTimeoutMs
                                    )
                                    latestResult = res
                                    isTesting = false
                                    localDb.hostHistoryDao().insert(
                                        HostHistoryEntity(
                                            host = res.host,
                                            sni = res.sni,
                                            port = res.port,
                                            connectionType = res.connectionType,
                                            category = res.category,
                                            status = res.status.label,
                                            responseTimeMs = res.responseTimeMs,
                                            resolvedIp = res.resolvedIps.firstOrNull().orEmpty(),
                                            httpCode = res.httpCode,
                                            tlsInfo = listOfNotNull(res.tlsProtocol, res.cipherSuite).joinToString(" | "),
                                            logDump = res.logs.joinToString("\n"),
                                            testedAtEpochMs = res.timestampMs
                                        )
                                    )
                                    localDb.activityEventDao().insert(
                                        ActivityEventEntity(
                                            type = "HOST_TEST",
                                            title = "Host Hunter: ${res.host}:${res.port}",
                                            detail = "${res.status.label} • ${res.responseTimeMs}ms (${res.connectionType})",
                                            status = if (res.status == HostTestStatus.ALIVE) "OK" else "FAIL",
                                            timestampEpochMs = res.timestampMs
                                        )
                                    )
                                }
                            }
                        )
                    }
                }

                // Compliance Notice
                item {
                    NeonCard(
                        borderColors = listOf(StatusWarn.copy(alpha = 0.5f), CyberBorderSubtle),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = StatusWarn)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "Reachability results (ALIVE/TLS OK) only measure network response—they never confirm zero-rated billing.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }

                // Result Card
                latestResult?.let { res ->
                    val statusColor = when (res.status) {
                        HostTestStatus.ALIVE -> StatusAlive
                        HostTestStatus.TIMEOUT -> StatusWarn
                        HostTestStatus.DEAD, HostTestStatus.DNS_ERROR, HostTestStatus.OUT_OF_SCOPE, HostTestStatus.TLS_ERROR -> StatusDead
                    }
                    val isFav = favourites.any { it.host.equals(res.host, true) && it.port == res.port }

                    item {
                        NeonCard(borderColors = listOf(statusColor, ElectricBlue.copy(alpha = 0.5f))) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${res.host}:${res.port}", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    StatusPill(text = res.status.label, color = statusColor)
                                }
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            if (isFav) {
                                                localDb.favouriteHostDao().deleteByHostAndPort(res.host, res.port)
                                            } else {
                                                localDb.favouriteHostDao().insert(
                                                    FavouriteHostEntity(
                                                        host = res.host,
                                                        sni = res.sni,
                                                        port = res.port,
                                                        connectionType = res.connectionType,
                                                        lastStatus = res.status.label,
                                                        lastLatencyMs = res.responseTimeMs,
                                                        addedAtEpochMs = System.currentTimeMillis()
                                                    )
                                                )
                                            }
                                        }
                                    },
                                    modifier = Modifier.testTag("hunter_fav_button")
                                ) {
                                    Icon(
                                        imageVector = if (isFav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                        contentDescription = "Save host to favourites",
                                        tint = if (isFav) StatusDead else NeonCyan
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                DiagnosticMetric("Total", "${res.responseTimeMs}ms")
                                DiagnosticMetric("DNS", "${res.dnsLatencyMs}ms")
                                DiagnosticMetric("TCP", "${res.tcpLatencyMs}ms")
                                DiagnosticMetric("TLS", "${res.tlsLatencyMs}ms")
                            }
                            if (res.resolvedIps.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("Resolved IP: ${res.resolvedIps.joinToString()}", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = NeonCyan)
                            }
                            res.httpCode?.let {
                                Text("HTTP Status: $it ${res.serverHeader?.let { s -> "• $s" }.orEmpty()}", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = StatusAlive)
                            }
                            res.tlsProtocol?.let {
                                Text("TLS: $it | ${res.cipherSuite.orEmpty()}", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = TextSecondary)
                                Text("Cert Expires: ${res.certExpiry ?: "—"} | Valid: ${res.certValidNow}", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = if (res.certValidNow == true) StatusAlive else StatusDead)
                            }
                        }
                    }

                    item {
                        TerminalLogBox(logs = res.logs)
                    }
                }
            }

            1 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (history.isNotEmpty()) {
                    item {
                        CyberOutlinedButton(
                            text = "Clear History",
                            icon = Icons.Filled.Delete,
                            accentColor = StatusDead,
                            onClick = { scope.launch { localDb.hostHistoryDao().clearAll() } },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                if (history.isEmpty()) {
                    item {
                        NeonCard { Text("No test history yet.", color = TextMuted) }
                    }
                } else {
                    items(history, key = { it.id }) { item ->
                        val color = when (item.status) {
                            "ALIVE" -> StatusAlive
                            "TIMEOUT" -> StatusWarn
                            else -> StatusDead
                        }
                        NeonCard(
                            borderColors = listOf(color.copy(alpha = 0.45f), CyberBorderSubtle),
                            onClick = {
                                hostInput = item.host
                                sniInput = item.sni
                                portInput = item.port.toString()
                                connectionType = item.connectionType
                                selectedTab = 0
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${item.host}:${item.port}", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text("${item.connectionType} • ${item.resolvedIp.ifBlank { "No IP" }} • ${item.responseTimeMs}ms", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = TextSecondary)
                                }
                                StatusPill(text = item.status, color = color, showDot = false)
                            }
                            Text(
                                SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(item.testedAtEpochMs)),
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.sp,
                                color = TextMuted
                            )
                        }
                    }
                }
            }

            2 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (favourites.isEmpty()) {
                    item {
                        NeonCard { Text("No favourite hosts saved. Tap the heart icon after testing a host.", color = TextMuted) }
                    }
                } else {
                    items(favourites, key = { it.id }) { fav ->
                        NeonCard(
                            borderColors = listOf(NeonCyan.copy(alpha = 0.5f), NeonPurple.copy(alpha = 0.35f)),
                            onClick = {
                                hostInput = fav.host
                                sniInput = fav.sni
                                portInput = fav.port.toString()
                                connectionType = fav.connectionType
                                selectedTab = 0
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${fav.host}:${fav.port}", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text("${fav.connectionType} • Last: ${fav.lastStatus} (${fav.lastLatencyMs}ms)", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = TextSecondary)
                                }
                                IconButton(onClick = { scope.launch { localDb.favouriteHostDao().delete(fav) } }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Remove favourite", tint = StatusDead)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticMetric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = TextMuted)
        Text(value, fontFamily = JetBrainsMonoFamily, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = NeonCyan)
    }
}

@Composable
fun cyberTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = NeonCyan,
    unfocusedBorderColor = CyberBorderSubtle,
    focusedLabelColor = NeonCyan,
    unfocusedLabelColor = TextSecondary,
    cursorColor = NeonCyan,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary
)

@Composable
fun cyberChipColors(accent: Color = NeonCyan) = FilterChipDefaults.filterChipColors(
    selectedContainerColor = accent.copy(alpha = 0.2f),
    selectedLabelColor = accent,
    labelColor = TextSecondary
)
