package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AppSettings
import com.example.data.local.LocalDatabase
import com.example.data.local.SettingsStore
import com.example.data.remote.SouthAfricanCarriers
import com.example.ui.components.CyberOutlinedButton
import com.example.ui.components.NeonCard
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.StatusDead
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    settingsStore: SettingsStore,
    settings: AppSettings,
    localDb: LocalDatabase,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(id = R.string.cd_back), tint = NeonCyan)
            }
            Text("SETTINGS", style = MaterialTheme.typography.headlineMedium, color = NeonCyan)
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                NeonCard {
                    Text("Diagnostic Timeout: ${settings.timeoutMs}ms", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Slider(
                        value = settings.timeoutMs.toFloat(),
                        onValueChange = { scope.launch { settingsStore.setTimeoutMs(it.toInt()) } },
                        valueRange = 1500f..15000f
                    )
                    Text("Applies to Host Hunter DNS, TCP, TLS, and HTTP probes.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                }
            }

            item {
                NeonCard {
                    Text("Default South African Carrier", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SouthAfricanCarriers.forEach { carrier ->
                            FilterChip(
                                selected = settings.defaultCarrier == carrier,
                                onClick = { scope.launch { settingsStore.setDefaultCarrier(carrier) } },
                                label = { Text(carrier) },
                                colors = cyberChipColors()
                            )
                        }
                    }
                }
            }

            item {
                NeonCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Cyber Glow Animations", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("Smooth pulsing neon rings and transitions", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                        }
                        Switch(
                            checked = settings.glowAnimationsEnabled,
                            onCheckedChange = { scope.launch { settingsStore.setGlowAnimations(it) } }
                        )
                    }
                }
            }

            item {
                NeonCard {
                    Text("Local Data", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                    CyberOutlinedButton(
                        text = "Clear Host History & Activity Log",
                        icon = Icons.Filled.DeleteSweep,
                        accentColor = StatusDead,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            scope.launch {
                                localDb.hostHistoryDao().clearAll()
                                localDb.activityEventDao().clearAll()
                                Toast.makeText(context, "Local logs cleared.", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }
            }

            item {
                NeonCard {
                    Text("APK Build & Engine Info", style = MaterialTheme.typography.titleMedium, color = NeonCyan)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "• Native Kotlin + Jetpack Compose + Material 3\n" +
                            "• Zero third-party AI APIs or API keys required\n" +
                            "• Release APK: ./gradlew assembleRelease\n" +
                            "• TaragonVPN native tunnel cores (libwg-go.so / libopenvpn3.so) can be added under app/src/main/jniLibs/<abi>/ for full userspace packet forwarding.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}
