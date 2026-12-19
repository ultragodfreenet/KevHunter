package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.ActivityEventEntity
import com.example.network.LiveNetworkInfo
import com.example.ui.components.GlowingActionButton
import com.example.ui.components.NeonCard
import com.example.ui.components.PulsingCyberRing
import com.example.ui.components.SectionHeader
import com.example.ui.components.SouthAfricanFlag
import com.example.ui.components.StatusPill
import com.example.ui.navigation.Routes
import com.example.ui.theme.CyberSurfaceElevated
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.OrbitronFamily
import com.example.ui.theme.StatusAlive
import com.example.ui.theme.StatusDead
import com.example.ui.theme.StatusWarn
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.vpn.VpnConnectionState
import com.example.vpn.VpnRuntimeStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    networkInfo: LiveNetworkInfo,
    vpnStatus: VpnRuntimeStatus,
    recentActivity: List<ActivityEventEntity>,
    onNavigate: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Brand Header with KevHunter Logo, South African flag, and Settings
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.img_launcher_kevhunter),
                        contentDescription = stringResource(id = R.string.cd_app_logo),
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, NeonCyan.copy(alpha = 0.6f), RoundedCornerShape(10.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "KEVHUNTER",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = OrbitronFamily,
                                brush = Brush.horizontalGradient(listOf(NeonCyan, ElectricBlue, NeonPurple))
                            )
                        )
                        Text(
                            text = "KM PRODUCTION • ZA",
                            color = TextMuted,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SouthAfricanFlag()
                    IconButton(
                        onClick = { onNavigate(Routes.SETTINGS) },
                        modifier = Modifier.testTag("home_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = stringResource(id = R.string.cd_settings),
                            tint = NeonCyan
                        )
                    }
                }
            }
        }

        // Live Network Status Card
        item {
            NeonCard(
                borderColors = listOf(
                    if (networkInfo.connected) StatusAlive.copy(alpha = 0.65f) else StatusDead.copy(alpha = 0.65f),
                    ElectricBlue.copy(alpha = 0.45f)
                )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    (if (networkInfo.connected) StatusAlive else StatusDead).copy(alpha = 0.14f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (networkInfo.connected) Icons.Filled.Wifi else Icons.Filled.WifiOff,
                                contentDescription = "Network status",
                                tint = if (networkInfo.connected) StatusAlive else StatusDead,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = networkInfo.transport,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = if (networkInfo.validated) "Internet validated" else if (networkInfo.connected) "Connected • Unvalidated" else "No active internet",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                    StatusPill(
                        text = if (networkInfo.connected) "ONLINE" else "OFFLINE",
                        color = if (networkInfo.connected) StatusAlive else StatusDead
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    InfoMiniMetric("IPv4", networkInfo.ipv4Address)
                    InfoMiniMetric("DNS", networkInfo.dnsServers.firstOrNull() ?: "System")
                    InfoMiniMetric("METERED", if (networkInfo.isMetered) "Yes" else "No")
                }
            }
        }

        // TaragonVPN Hero Card
        item {
            val statusColor = when (vpnStatus.state) {
                VpnConnectionState.CONNECTING -> StatusWarn
                VpnConnectionState.ENGINE_REQUIRED -> ElectricBlue
                VpnConnectionState.FAILED -> StatusDead
                VpnConnectionState.DISCONNECTED -> NeonPurple
            }
            NeonCard(
                borderColors = listOf(ElectricBlue, NeonPurple),
                containerColor = Color(0xFF0A142B)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.size(84.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        PulsingCyberRing(
                            color = statusColor,
                            isActive = vpnStatus.state == VpnConnectionState.CONNECTING,
                            modifier = Modifier.fillMaxSize()
                        )
                        Image(
                            painter = painterResource(id = R.drawable.img_taragon_shield),
                            contentDescription = stringResource(id = R.string.cd_taragon_shield),
                            modifier = Modifier
                                .size(60.dp)
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "TARAGONVPN ENGINE",
                            style = MaterialTheme.typography.labelLarge.copy(color = NeonCyan)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        StatusPill(text = vpnStatus.state.label, color = statusColor)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = vpnStatus.activeConfigName,
                            color = TextSecondary,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                GlowingActionButton(
                    text = if (vpnStatus.state == VpnConnectionState.CONNECTING) "Open VPN Lab" else "Connect via TaragonVPN",
                    icon = Icons.Filled.Shield,
                    testTag = "home_vpn_connect_button",
                    onClick = { onNavigate(Routes.VPN_LAB) }
                )
            }
        }

        // Shortcuts Section
        item {
            SectionHeader(title = "Command Modules", subtitle = "Tap any tool to launch live workflow")
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ShortcutCard(
                        title = "Host Hunter",
                        subtitle = "DNS • TCP • TLS",
                        icon = Icons.Filled.Radar,
                        accent = NeonCyan,
                        testTag = "shortcut_host_hunter",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(Routes.HOST_HUNTER) }
                    )
                    ShortcutCard(
                        title = "VPN Lab",
                        subtitle = "Import • Tester",
                        icon = Icons.Filled.Shield,
                        accent = NeonPurple,
                        testTag = "shortcut_vpn_lab",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(Routes.VPN_LAB) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ShortcutCard(
                        title = "Zero-Rated",
                        subtitle = "ZA Verified Directory",
                        icon = Icons.Filled.Public,
                        accent = StatusAlive,
                        testTag = "shortcut_directory",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(Routes.DIRECTORY) }
                    )
                    ShortcutCard(
                        title = "Community",
                        subtitle = "9 Live Channels",
                        icon = Icons.Filled.Forum,
                        accent = ElectricBlue,
                        testTag = "shortcut_community",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(Routes.COMMUNITY) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ShortcutCard(
                        title = "Cyber Tools",
                        subtitle = "Scan • Ping • Hash",
                        icon = Icons.Filled.Build,
                        accent = StatusWarn,
                        testTag = "shortcut_tools",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(Routes.TOOLS) }
                    )
                    ShortcutCard(
                        title = "VPN Tester",
                        subtitle = "9-Point Diagnostics",
                        icon = Icons.Filled.Speed,
                        accent = NeonCyan,
                        testTag = "shortcut_vpn_tester",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(Routes.VPN_LAB) }
                    )
                }
            }
        }

        // Recent Activity
        item {
            SectionHeader(title = "Recent Activity", subtitle = "Real diagnostics & local operations")
        }

        if (recentActivity.isEmpty()) {
            item {
                NeonCard(borderColors = listOf(ElectricBlue.copy(alpha = 0.25f), NeonPurple.copy(alpha = 0.2f))) {
                    Text(
                        text = "No activity recorded yet. Run a Host Hunter scan, import a VPN config, or use Cyber Tools to log live events here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
            }
        } else {
            items(recentActivity.take(8), key = { it.id }) { event ->
                val color = when (event.status) {
                    "OK" -> StatusAlive
                    "FAIL" -> StatusDead
                    "WARN" -> StatusWarn
                    else -> ElectricBlue
                }
                NeonCard(
                    borderColors = listOf(color.copy(alpha = 0.45f), Color(0xFF1A294B)),
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(event.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(event.detail, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            StatusPill(text = event.status, color = color, showDot = false)
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = SimpleDateFormat("HH:mm", Locale.US).format(Date(event.timestampEpochMs)),
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.sp,
                                color = TextMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoMiniMetric(label: String, value: String) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(CyberSurfaceElevated.copy(alpha = 0.7f))
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(label, fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = TextMuted)
        Text(
            value,
            fontFamily = JetBrainsMonoFamily,
            fontSize = 11.sp,
            color = NeonCyan,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ShortcutCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    NeonCard(
        modifier = modifier.testTag(testTag),
        borderColors = listOf(accent.copy(alpha = 0.65f), Color(0xFF1E325C)),
        onClick = onClick,
        contentPadding = PaddingValues(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = title, tint = accent, modifier = Modifier.size(20.dp))
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextMuted, maxLines = 1)
    }
}
