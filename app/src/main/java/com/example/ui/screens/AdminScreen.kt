package com.example.ui.screens

import android.widget.Toast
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.remote.FirestoreRepository
import com.example.ui.components.CyberOutlinedButton
import com.example.ui.components.GlowingActionButton
import com.example.ui.components.NeonCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.StatusAlive
import com.example.ui.theme.StatusDead
import com.example.ui.theme.StatusWarn
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AdminScreen(
    currentUser: FirebaseUser?,
    firestoreRepo: FirestoreRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isAdmin = remember(currentUser) { firestoreRepo.isCurrentUserBootstrappedAdmin() }

    if (currentUser == null || !isAdmin) {
        Column(
            modifier = Modifier.fillMaxSize().statusBarsPadding().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            NeonCard(borderColors = listOf(StatusDead, NeonPurple)) {
                Text("ACCESS RESTRICTED", style = MaterialTheme.typography.headlineMedium, color = StatusDead)
                Spacer(modifier = Modifier.height(8.dp))
                Text("Administrator privileges are enforced server-side by Firestore security rules.", color = TextSecondary)
                Spacer(modifier = Modifier.height(12.dp))
                CyberOutlinedButton(text = "Go Back", onClick = onBack, modifier = Modifier.fillMaxWidth())
            }
        }
        return
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var annTitle by remember { mutableStateOf("") }
    var annBody by remember { mutableStateOf("") }
    var annSeverity by remember { mutableStateOf("INFO") }

    val users by remember { firestoreRepo.observeUsersForAdmin().catch { emit(emptyList()) } }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val configs by remember { firestoreRepo.observeAllConfigsForAdmin().catch { emit(emptyList()) } }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val sites by remember { firestoreRepo.observeAllSitesForAdmin().catch { emit(emptyList()) } }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val reports by remember { firestoreRepo.observeReportsForAdmin().catch { emit(emptyList()) } }
        .collectAsStateWithLifecycle(initialValue = emptyList())

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(id = R.string.cd_back), tint = NeonCyan)
            }
            Column {
                Text("ADMIN PANEL", style = MaterialTheme.typography.headlineMedium, color = StatusWarn)
                Text("Server-enforced RBAC console", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }

        // Stats Strip
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AdminStat("USERS", "${users.size}", Modifier.weight(1f))
            AdminStat("CONFIGS", "${configs.count { it.status == "PENDING" }}", Modifier.weight(1f))
            AdminStat("SITES", "${sites.count { it.verificationStatus == "PENDING" }}", Modifier.weight(1f))
            AdminStat("REPORTS", "${reports.count { it.status == "OPEN" }}", Modifier.weight(1f))
        }

        TabRow(selectedTabIndex = selectedTab, containerColor = Color.Transparent, contentColor = NeonCyan) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Users") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Configs") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Sites") })
            Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Reports") })
            Tab(selected = selectedTab == 4, onClick = { selectedTab = 4 }, text = { Text("Announce") })
        }

        when (selectedTab) {
            0 -> LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(users, key = { it.userId }) { u ->
                    NeonCard(contentPadding = PaddingValues(12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(u.username, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text("UID: ${u.userId.take(10)}… • ${u.role} • ${u.postsCount} posts", fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = TextMuted)
                            }
                            StatusPill(if (u.suspended) "SUSPENDED" else "ACTIVE", if (u.suspended) StatusDead else StatusAlive, showDot = false)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        CyberOutlinedButton(
                            text = if (u.suspended) "Restore User" else "Suspend User",
                            accentColor = if (u.suspended) StatusAlive else StatusDead,
                            onClick = {
                                scope.launch { firestoreRepo.adminSetUserSuspended(u.userId, !u.suspended) }
                            }
                        )
                    }
                }
            }

            1 -> LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(configs, key = { it.id }) { cfg ->
                    NeonCard(contentPadding = PaddingValues(12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(cfg.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            StatusPill(cfg.status, if (cfg.status == "APPROVED") StatusAlive else if (cfg.status == "REJECTED") StatusDead else StatusWarn, showDot = false)
                        }
                        Text("${cfg.protocol} • ${cfg.carrier} • By @${cfg.username}", fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = TextMuted)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CyberOutlinedButton("Approve", accentColor = StatusAlive, modifier = Modifier.weight(1f), onClick = {
                                scope.launch { firestoreRepo.adminUpdateConfigStatus(cfg.id, "APPROVED") }
                            })
                            CyberOutlinedButton("Reject", accentColor = StatusDead, modifier = Modifier.weight(1f), onClick = {
                                scope.launch { firestoreRepo.adminUpdateConfigStatus(cfg.id, "REJECTED") }
                            })
                        }
                    }
                }
            }

            2 -> LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(sites, key = { it.id }) { site ->
                    NeonCard(contentPadding = PaddingValues(12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(site.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            StatusPill(site.verificationStatus, if (site.verificationStatus == "VERIFIED") StatusAlive else StatusWarn, showDot = false)
                        }
                        Text("${site.domain} • ${site.carrier}", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = NeonCyan)
                        Text("Source: ${site.officialSource}", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                        Spacer(modifier = Modifier.height(6.dp))
                        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CyberOutlinedButton("Verify", accentColor = StatusAlive, modifier = Modifier.weight(1f), onClick = {
                                scope.launch { firestoreRepo.adminUpdateSiteStatus(site.id, "VERIFIED", today) }
                            })
                            CyberOutlinedButton("Reject", accentColor = StatusDead, modifier = Modifier.weight(1f), onClick = {
                                scope.launch { firestoreRepo.adminUpdateSiteStatus(site.id, "REJECTED", today) }
                            })
                        }
                    }
                }
            }

            3 -> LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(reports, key = { it.id }) { rep ->
                    NeonCard(contentPadding = PaddingValues(12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${rep.targetType} Report", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            StatusPill(rep.status, if (rep.status == "OPEN") StatusDead else StatusAlive, showDot = false)
                        }
                        Text(rep.reason, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CyberOutlinedButton("Resolve", accentColor = StatusAlive, modifier = Modifier.weight(1f), onClick = {
                                scope.launch { firestoreRepo.adminResolveReport(rep.id, "RESOLVED") }
                            })
                            CyberOutlinedButton("Dismiss", accentColor = TextMuted, modifier = Modifier.weight(1f), onClick = {
                                scope.launch { firestoreRepo.adminResolveReport(rep.id, "DISMISSED") }
                            })
                        }
                    }
                }
            }

            4 -> LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    NeonCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Campaign, contentDescription = null, tint = NeonCyan)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Publish Official Announcement", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(value = annTitle, onValueChange = { annTitle = it }, label = { Text("Title") }, singleLine = true, colors = cyberTextFieldColors(), modifier = Modifier.fillMaxWidth())
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(value = annBody, onValueChange = { annBody = it }, label = { Text("Body") }, minLines = 3, colors = cyberTextFieldColors(), modifier = Modifier.fillMaxWidth())
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("INFO", "UPDATE", "ALERT").forEach { sev ->
                                FilterChip(selected = annSeverity == sev, onClick = { annSeverity = sev }, label = { Text(sev) }, colors = cyberChipColors())
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        GlowingActionButton(
                            text = "Publish Announcement",
                            onClick = {
                                if (annTitle.length < 3 || annBody.length < 3) return@GlowingActionButton
                                scope.launch {
                                    firestoreRepo.publishAnnouncement(annTitle, annBody, annSeverity)
                                        .onSuccess {
                                            annTitle = ""; annBody = ""
                                            Toast.makeText(context, "Announcement published!", Toast.LENGTH_SHORT).show()
                                        }
                                        .onFailure { Toast.makeText(context, it.localizedMessage ?: "Failed", Toast.LENGTH_LONG).show() }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminStat(label: String, value: String, modifier: Modifier = Modifier) {
    NeonCard(modifier = modifier, contentPadding = PaddingValues(8.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Text(value, fontFamily = JetBrainsMonoFamily, fontSize = 15.sp, color = NeonCyan)
            Text(label, fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = TextMuted)
        }
    }
}
