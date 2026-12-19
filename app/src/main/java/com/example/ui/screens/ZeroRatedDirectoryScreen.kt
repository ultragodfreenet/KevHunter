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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.remote.FirestoreRepository
import com.example.data.remote.SouthAfricanCarriers
import com.example.data.remote.ZeroRatedSite
import com.example.network.HostHunterEngine
import com.example.ui.components.CyberOutlinedButton
import com.example.ui.components.NeonCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.CyberBorderSubtle
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.StatusAlive
import com.example.ui.theme.StatusDead
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

@Composable
fun ZeroRatedDirectoryScreen(
    currentUser: FirebaseUser?,
    firestoreRepo: FirestoreRepository
) {
    if (currentUser == null) {
        CommunitySignInGate(
            title = "ZERO-RATED DIRECTORY",
            subtitle = "Sign in with Google to view admin-verified South African zero-rated listings and submit official suggestions."
        )
        return
    }
    key(currentUser.uid) {
        DirectoryContent(firestoreRepo = firestoreRepo)
    }
}

@Composable
private fun DirectoryContent(firestoreRepo: FirestoreRepository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val hunter = remember { HostHunterEngine() }

    var selectedCarrier by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }
    var showSuggestDialog by remember { mutableStateOf(false) }
    var availabilityResults by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    val verifiedSites by remember {
        firestoreRepo.observeVerifiedSites().catch { emit(emptyList()) }
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val filtered = verifiedSites.filter { site ->
        val carrierOk = selectedCarrier == "ALL" || site.carrier.equals(selectedCarrier, ignoreCase = true)
        val queryOk = searchQuery.isBlank() ||
            site.name.contains(searchQuery, true) ||
            site.domain.contains(searchQuery, true) ||
            site.category.contains(searchQuery, true)
        carrierOk && queryOk
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text("ZERO-RATED ZA", style = MaterialTheme.typography.headlineLarge, color = NeonCyan)
            Text("Only admin-verified official listings • No billing bypasses", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }

        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Search website, domain, or category") },
                singleLine = true,
                colors = cyberTextFieldColors(),
                modifier = Modifier.fillMaxWidth().testTag("directory_search_input")
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                (listOf("ALL") + SouthAfricanCarriers).forEach { carrier ->
                    FilterChip(
                        selected = selectedCarrier == carrier,
                        onClick = { selectedCarrier = carrier },
                        label = { Text(carrier) },
                        colors = cyberChipColors()
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            CyberOutlinedButton(
                text = "Suggest Official Zero-Rated Site",
                icon = Icons.Filled.Add,
                testTag = "directory_suggest_button",
                onClick = { showSuggestDialog = true },
                modifier = Modifier.fillMaxWidth()
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (filtered.isEmpty()) {
                item {
                    NeonCard {
                        Text(
                            "No admin-verified zero-rated listings match this filter yet. Ordinary reachable hosts are never advertised as zero-rated; submit an official carrier-confirmed listing for admin verification.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                }
            } else {
                items(filtered, key = { it.id }) { site ->
                    ZeroRatedSiteCard(
                        site = site,
                        liveStatus = availabilityResults[site.id],
                        onTestAvailability = {
                            availabilityResults = availabilityResults + (site.id to "Testing...")
                            scope.launch {
                                val res = hunter.runDiagnostic(site.domain, site.domain, 443, "HTTPS", "Basic", 4000)
                                availabilityResults = availabilityResults + (site.id to "${res.status.label} (${res.responseTimeMs}ms)")
                            }
                        }
                    )
                }
            }
        }
    }

    if (showSuggestDialog) {
        SuggestSiteDialog(
            onDismiss = { showSuggestDialog = false },
            onSubmit = { name, domain, carrier, category, source, notes ->
                showSuggestDialog = false
                scope.launch {
                    firestoreRepo.submitZeroRatedSite(domain, name, carrier, category, source, notes)
                        .onSuccess { Toast.makeText(context, "Suggestion sent for admin verification.", Toast.LENGTH_SHORT).show() }
                        .onFailure { Toast.makeText(context, it.localizedMessage ?: "Failed to submit", Toast.LENGTH_LONG).show() }
                }
            }
        )
    }
}

@Composable
private fun ZeroRatedSiteCard(
    site: ZeroRatedSite,
    liveStatus: String?,
    onTestAvailability: () -> Unit
) {
    NeonCard(borderColors = listOf(StatusAlive.copy(alpha = 0.6f), CyberBorderSubtle)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Verified, contentDescription = "Verified", tint = StatusAlive, modifier = Modifier.padding(end = 6.dp))
                    Text(site.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Text(site.domain, fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = NeonCyan)
            }
            StatusPill(site.carrier, NeonPurple, showDot = false)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text("Category: ${site.category} • Verified: ${site.lastVerifiedDate ?: "Admin Approved"}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Text("Source: ${site.officialSource}", style = MaterialTheme.typography.bodySmall, color = TextMuted)
        Spacer(modifier = Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            liveStatus?.let {
                Text(it, fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = if (it.startsWith("ALIVE")) StatusAlive else StatusDead)
            } ?: Spacer(modifier = Modifier.width(1.dp))
            CyberOutlinedButton(text = "Test Availability", icon = Icons.Filled.NetworkCheck, onClick = onTestAvailability)
        }
    }
}

@Composable
private fun SuggestSiteDialog(
    onDismiss: () -> Unit,
    onSubmit: (name: String, domain: String, carrier: String, category: String, source: String, notes: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var domain by remember { mutableStateOf("") }
    var carrier by remember { mutableStateOf("MTN") }
    var category by remember { mutableStateOf("Education") }
    var source by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Suggest Zero-Rated Site") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Site Name") }, singleLine = true, colors = cyberTextFieldColors())
                OutlinedTextField(value = domain, onValueChange = { domain = it }, label = { Text("Domain (e.g. site.gov.za)") }, singleLine = true, colors = cyberTextFieldColors())
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SouthAfricanCarriers.forEach { c ->
                        FilterChip(selected = carrier == c, onClick = { carrier = c }, label = { Text(c) }, colors = cyberChipColors())
                    }
                }
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true, colors = cyberTextFieldColors())
                OutlinedTextField(value = source, onValueChange = { source = it }, label = { Text("Official Carrier Source URL") }, singleLine = true, colors = cyberTextFieldColors())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes (optional)") }, colors = cyberTextFieldColors())
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.length >= 2 && domain.length >= 3 && source.length >= 3) {
                    onSubmit(name, domain, carrier, category, source, notes)
                }
            }) { Text("Submit", color = NeonCyan) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
