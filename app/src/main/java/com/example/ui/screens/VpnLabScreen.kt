package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.VpnService
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.ActivityEventEntity
import com.example.data.local.LocalDatabase
import com.example.data.local.SecureConfigStore
import com.example.data.local.VpnConfigEntity
import com.example.network.LiveNetworkInfo
import com.example.ui.components.CyberOutlinedButton
import com.example.ui.components.GlowingActionButton
import com.example.ui.components.NeonCard
import com.example.ui.components.PulsingCyberRing
import com.example.ui.components.StatusPill
import com.example.ui.components.TerminalLogBox
import com.example.ui.theme.CyberBorderSubtle
import com.example.ui.theme.CyberSurfaceElevated
import com.example.ui.theme.DeadGlowBrush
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
import com.example.vpn.ParsedVpnConfig
import com.example.vpn.TaragonVpnService
import com.example.vpn.VpnConfigParser
import com.example.vpn.VpnConnectionState
import com.example.vpn.VpnDiagnosticCheck
import com.example.vpn.VpnTesterEngine
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun VpnLabScreen(
    localDb: LocalDatabase,
    secureStore: SecureConfigStore,
    configs: List<VpnConfigEntity>,
    vpnStatus: com.example.vpn.VpnRuntimeStatus,
    networkInfo: LiveNetworkInfo
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val testerEngine = remember { VpnTesterEngine() }

    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedConfigId by remember(configs) { mutableStateOf(configs.firstOrNull()?.configId) }
    var importFeedback by remember { mutableStateOf<String?>(null) }

    // VPN Tester state
    var testHost by remember { mutableStateOf("1.1.1.1") }
    var testSni by remember { mutableStateOf("cloudflare.com") }
    var testPort by remember { mutableStateOf("443") }
    var isRunningSuite by remember { mutableStateOf(false) }
    var testChecks by remember { mutableStateOf<List<VpnDiagnosticCheck>>(emptyList()) }

    val selectedConfig = configs.firstOrNull { it.configId == selectedConfigId } ?: configs.firstOrNull()
    val activeParsed: ParsedVpnConfig? = remember(selectedConfig) {
        selectedConfig?.let {
            val raw = secureStore.readDecrypted(it.encryptedFileKey).orEmpty()
            if (raw.isNotBlank()) VpnConfigParser.parseAndValidate(it.name, raw) else null
        }
    }

    fun startVpnServiceProbe(cfg: VpnConfigEntity, parsed: ParsedVpnConfig) {
        val intent = Intent(context, TaragonVpnService::class.java).apply {
            action = TaragonVpnService.ACTION_PROBE_AND_PREPARE
            putExtra(TaragonVpnService.EXTRA_CONFIG_NAME, cfg.name)
            putExtra(TaragonVpnService.EXTRA_PROTOCOL, parsed.protocol)
            putExtra(TaragonVpnService.EXTRA_HOST, parsed.serverHost)
            putExtra(TaragonVpnService.EXTRA_PORT, parsed.serverPort)
            putExtra(TaragonVpnService.EXTRA_TRANSPORT, parsed.transportProto)
        }
        context.startService(intent)
        scope.launch {
            localDb.activityEventDao().insert(
                ActivityEventEntity(
                    type = "VPN",
                    title = "TaragonVPN Probe: ${cfg.name}",
                    detail = "${parsed.protocol} ${parsed.serverHost}:${parsed.serverPort}",
                    status = "INFO",
                    timestampEpochMs = System.currentTimeMillis()
                )
            )
        }
    }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && selectedConfig != null && activeParsed != null) {
            startVpnServiceProbe(selectedConfig, activeParsed)
        } else {
            importFeedback = "VPN permission declined by user."
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            var fileName = "imported_config.conf"
            context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (c.moveToFirst() && idx >= 0) fileName = c.getString(idx) ?: fileName
            }
            val rawText = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (rawText.length > 65536) {
                importFeedback = "Config file too large (> 64 KB)."
                return@runCatching
            }
            val parsed = VpnConfigParser.parseAndValidate(fileName, rawText)
            val cfgId = "cfg_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            secureStore.saveEncrypted(cfgId, rawText)
            val entity = VpnConfigEntity(
                configId = cfgId,
                name = fileName,
                protocol = parsed.protocol,
                serverEndpoint = parsed.serverHost.ifBlank { "invalid" },
                port = parsed.serverPort,
                encryptedFileKey = cfgId,
                validationSummary = if (parsed.isValid) parsed.summary else parsed.errors.firstOrNull() ?: parsed.summary,
                isValid = parsed.isValid,
                importedAtEpochMs = System.currentTimeMillis()
            )
            scope.launch {
                localDb.vpnConfigDao().upsert(entity)
                localDb.activityEventDao().insert(
                    ActivityEventEntity(
                        type = "CONFIG",
                        title = "Imported $fileName",
                        detail = if (parsed.isValid) "Encrypted & Valid (${parsed.protocol})" else "Invalid config format",
                        status = if (parsed.isValid) "OK" else "WARN",
                        timestampEpochMs = System.currentTimeMillis()
                    )
                )
            }
            selectedConfigId = cfgId
            importFeedback = if (parsed.isValid) "Encrypted & saved: $fileName" else "Saved with warnings: ${parsed.errors.joinToString()}"
        }.onFailure {
            importFeedback = "Failed to import file: ${it.localizedMessage}"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text("TARAGONVPN LAB", style = MaterialTheme.typography.headlineLarge, color = NeonCyan)
            Text("Honest Android VpnService • AES-256 encrypted configs", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = Color.Transparent,
            contentColor = NeonCyan
        ) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Tunnel") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Configs") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Tester") })
            Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Logs") })
        }

        when (selectedTab) {
            0 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    val stateColor = when (vpnStatus.state) {
                        VpnConnectionState.CONNECTING -> StatusWarn
                        VpnConnectionState.ENGINE_REQUIRED -> ElectricBlue
                        VpnConnectionState.FAILED -> StatusDead
                        VpnConnectionState.DISCONNECTED -> NeonPurple
                    }
                    NeonCard(borderColors = listOf(ElectricBlue, NeonPurple)) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(modifier = Modifier.size(136.dp), contentAlignment = Alignment.Center) {
                                PulsingCyberRing(
                                    color = stateColor,
                                    isActive = vpnStatus.state == VpnConnectionState.CONNECTING,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Image(
                                    painter = painterResource(id = R.drawable.img_taragon_shield),
                                    contentDescription = stringResource(id = R.string.cd_taragon_shield),
                                    modifier = Modifier.size(96.dp).clip(CircleShape),
                                    contentScale = ContentScale.Crop
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            StatusPill(text = vpnStatus.state.label, color = stateColor)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = vpnStatus.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StatTile("VPN IP", vpnStatus.vpnIp, Modifier.weight(1f))
                            StatTile("Endpoint", selectedConfig?.let { "${it.serverEndpoint}:${it.port}" } ?: "—", Modifier.weight(1f))
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StatTile("Protocol", selectedConfig?.protocol ?: "—", Modifier.weight(1f))
                            StatTile("Tx / Rx", "${vpnStatus.txBytes}B / ${vpnStatus.rxBytes}B", Modifier.weight(1f))
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            GlowingActionButton(
                                text = "Connect",
                                icon = Icons.Filled.Shield,
                                testTag = "vpn_connect_button",
                                modifier = Modifier.weight(1f),
                                enabled = selectedConfig?.isValid == true,
                                onClick = {
                                    val cfg = selectedConfig ?: return@GlowingActionButton
                                    val parsed = activeParsed ?: return@GlowingActionButton
                                    val prep = VpnService.prepare(context)
                                    if (prep != null) vpnPermissionLauncher.launch(prep)
                                    else startVpnServiceProbe(cfg, parsed)
                                }
                            )
                            GlowingActionButton(
                                text = "Disconnect",
                                icon = Icons.Filled.Stop,
                                brush = DeadGlowBrush,
                                testTag = "vpn_disconnect_button",
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    context.startService(
                                        Intent(context, TaragonVpnService::class.java).apply {
                                            action = TaragonVpnService.ACTION_DISCONNECT
                                        }
                                    )
                                }
                            )
                        }
                    }
                }

                item {
                    NeonCard(borderColors = listOf(CyberBorderSubtle, NeonCyan.copy(alpha = 0.4f))) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = NeonCyan)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Genuine Engine Architecture", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "TaragonVPN validates real WireGuard (.conf) and OpenVPN (.ovpn) files, encrypts them with Android Keystore AES-256-GCM, requests real VpnService permission, and probes your endpoint. Because native libwg-go.so / libopenvpn3.so binaries aren't bundled in this template APK, it will never display a false CONNECTED state.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        CyberOutlinedButton(
                            text = "Import VPN File (.conf / .ovpn)",
                            icon = Icons.Filled.FileUpload,
                            testTag = "vpn_import_button",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { filePickerLauncher.launch(arrayOf("*/*")) }
                        )
                        importFeedback?.let {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(it, style = MaterialTheme.typography.bodySmall, color = NeonCyan)
                        }
                    }
                }
            }

            1 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    CyberOutlinedButton(
                        text = "Import .conf / .ovpn Configuration",
                        icon = Icons.Filled.FileUpload,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { filePickerLauncher.launch(arrayOf("*/*")) }
                    )
                }
                if (configs.isEmpty()) {
                    item {
                        NeonCard {
                            Text("No VPN configurations imported yet. Select a WireGuard (.conf) or OpenVPN (.ovpn) file using Android's secure document picker.", color = TextMuted)
                        }
                    }
                } else {
                    items(configs, key = { it.configId }) { cfg ->
                        val isSelected = cfg.configId == selectedConfig?.configId
                        NeonCard(
                            borderColors = if (isSelected) listOf(NeonCyan, NeonPurple) else listOf(CyberBorderSubtle, CyberBorderSubtle),
                            onClick = { selectedConfigId = cfg.configId }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cfg.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(cfg.validationSummary, fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = TextSecondary)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    StatusPill(
                                        text = if (cfg.isValid) "${cfg.protocol} VALID" else "INVALID",
                                        color = if (cfg.isValid) StatusAlive else StatusDead
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        secureStore.deleteEncrypted(cfg.encryptedFileKey)
                                        scope.launch { localDb.vpnConfigDao().delete(cfg) }
                                    }
                                ) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete config", tint = StatusDead)
                                }
                            }
                        }
                    }
                }
            }

            2 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    NeonCard {
                        Text("9-Point VPN Diagnostics", style = MaterialTheme.typography.titleMedium, color = NeonCyan)
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = testHost,
                            onValueChange = { testHost = it },
                            label = { Text("Server / Host") },
                            singleLine = true,
                            colors = cyberTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = testSni,
                                onValueChange = { testSni = it },
                                label = { Text("SNI") },
                                singleLine = true,
                                colors = cyberTextFieldColors(),
                                modifier = Modifier.weight(1.3f)
                            )
                            OutlinedTextField(
                                value = testPort,
                                onValueChange = { testPort = it.filter(Char::isDigit).take(5) },
                                label = { Text("Port") },
                                singleLine = true,
                                colors = cyberTextFieldColors(),
                                modifier = Modifier.weight(0.7f)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        GlowingActionButton(
                            text = if (isRunningSuite) "Running Suite..." else "Run VPN Tester",
                            icon = Icons.Filled.PlayArrow,
                            loading = isRunningSuite,
                            testTag = "vpn_tester_run_button",
                            onClick = {
                                isRunningSuite = true
                                scope.launch {
                                    testChecks = testerEngine.runFullSuite(
                                        host = testHost,
                                        sni = testSni,
                                        port = testPort.toIntOrNull() ?: 443,
                                        activeConfig = activeParsed,
                                        isVpnInterfaceUp = networkInfo.isVpnActive,
                                        isInternetValidated = networkInfo.validated
                                    )
                                    isRunningSuite = false
                                }
                            }
                        )
                    }
                }
                items(testChecks) { check ->
                    NeonCard(
                        borderColors = listOf(
                            (if (check.passed) StatusAlive else StatusDead).copy(alpha = 0.55f),
                            CyberBorderSubtle
                        ),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (check.passed) Icons.Filled.CheckCircle else Icons.Filled.Error,
                                contentDescription = null,
                                tint = if (check.passed) StatusAlive else StatusDead,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(check.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(check.detail, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                            if (check.latencyMs > 0) {
                                Text("${check.latencyMs}ms", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = NeonCyan)
                            }
                        }
                    }
                }
            }

            3 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp)
            ) {
                item {
                    TerminalLogBox(
                        logs = vpnStatus.logs,
                        emptyText = "TaragonVPN service logs will appear here when probing or connecting."
                    )
                }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(CyberSurfaceElevated.copy(alpha = 0.7f))
            .padding(10.dp)
    ) {
        Text(label.uppercase(), fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = TextMuted)
        Text(value, fontFamily = JetBrainsMonoFamily, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NeonCyan, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
