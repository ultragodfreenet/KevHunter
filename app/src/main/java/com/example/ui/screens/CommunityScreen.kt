package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.LocalDatabase
import com.example.data.local.SecureConfigStore
import com.example.data.local.VpnConfigEntity
import com.example.data.remote.Announcement
import com.example.data.remote.ChatMessage
import com.example.data.remote.CommunityChannels
import com.example.data.remote.CyberGoogleSignInButton
import com.example.data.remote.FirestoreRepository
import com.example.data.remote.SharedConfig
import com.example.data.remote.SouthAfricanCarriers
import com.example.data.remote.UserProfile
import com.example.ui.components.CyberOutlinedButton
import com.example.ui.components.GlowingActionButton
import com.example.ui.components.NeonCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.CyberBorderSubtle
import com.example.ui.theme.CyberSurfaceElevated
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
import com.example.vpn.VpnConfigParser
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.UUID

@Composable
fun CommunityScreen(
    currentUser: FirebaseUser?,
    firestoreRepo: FirestoreRepository,
    localDb: LocalDatabase,
    secureStore: SecureConfigStore
) {
    if (currentUser == null) {
        CommunitySignInGate(
            title = "KEVHUNTER COMMUNITY",
            subtitle = "Sign in with Google to join the live shared server, 9 carrier channels, announcements, and approved config sharing."
        )
        return
    }

    key(currentUser.uid) {
        AuthenticatedCommunityContent(
            currentUser = currentUser,
            firestoreRepo = firestoreRepo,
            localDb = localDb,
            secureStore = secureStore
        )
    }
}

@Composable
fun CommunitySignInGate(title: String, subtitle: String) {
    val context = LocalContext.current
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        NeonCard(borderColors = listOf(NeonCyan, NeonPurple)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Filled.Forum, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(48.dp))
                Spacer(modifier = Modifier.height(12.dp))
                Text(title, style = MaterialTheme.typography.headlineMedium, color = NeonCyan)
                Spacer(modifier = Modifier.height(8.dp))
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Spacer(modifier = Modifier.height(18.dp))
                CyberGoogleSignInButton(
                    text = "Sign in with Google",
                    onAuthSuccess = { errorMsg = null },
                    onAuthError = {
                        errorMsg = it
                        Toast.makeText(context, it, Toast.LENGTH_LONG).show()
                    }
                )
                errorMsg?.let {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(it, color = StatusDead, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedCommunityContent(
    currentUser: FirebaseUser,
    firestoreRepo: FirestoreRepository,
    localDb: LocalDatabase,
    secureStore: SecureConfigStore
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) }
    var activeChannel by remember { mutableStateOf(CommunityChannels.first()) }
    var messageText by remember { mutableStateOf("") }
    var replyTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var reportTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var reportReason by remember { mutableStateOf("") }
    var showUploadDialog by remember { mutableStateOf(false) }

    var profile by remember { mutableStateOf<UserProfile?>(null) }
    var streamError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(currentUser.uid) {
        firestoreRepo.ensureUserProfile().onSuccess { profile = it }
    }

    val messages by remember(activeChannel.id) {
        firestoreRepo.observeMessages(activeChannel.id).catch { e ->
            streamError = e.localizedMessage
            emit(emptyList())
        }
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val blockedIds by remember {
        firestoreRepo.observeBlockedUsers().catch { emit(emptySet()) }
    }.collectAsStateWithLifecycle(initialValue = emptySet())

    val announcements by remember {
        firestoreRepo.observeAnnouncements().catch { emit(emptyList()) }
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val approvedConfigs by remember {
        firestoreRepo.observeApprovedConfigs().catch { emit(emptyList()) }
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val visibleMessages = messages.filterNot { blockedIds.contains(it.userId) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text("COMMUNITY", style = MaterialTheme.typography.headlineLarge, color = NeonCyan)
            Text("Shared live server • ${currentUser.displayName ?: "Operator"}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }

        TabRow(selectedTabIndex = selectedTab, containerColor = Color.Transparent, contentColor = NeonCyan) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Live Chat") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Alerts (${announcements.size})") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Configs (${approvedConfigs.size})") })
        }

        when (selectedTab) {
            0 -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CommunityChannels.forEach { ch ->
                        FilterChip(
                            selected = activeChannel.id == ch.id,
                            onClick = { activeChannel = ch; streamError = null },
                            label = { Text("# ${ch.label}") },
                            colors = cyberChipColors()
                        )
                    }
                }

                streamError?.let {
                    Text(it, color = StatusDead, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 16.dp))
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (visibleMessages.isEmpty()) {
                        item {
                            NeonCard { Text("No messages in #${activeChannel.label} yet. Start the conversation!", color = TextMuted) }
                        }
                    } else {
                        items(visibleMessages, key = { it.id }) { msg ->
                            MessageCard(
                                msg = msg,
                                currentUid = currentUser.uid,
                                onReply = { replyTarget = msg },
                                onReact = { emoji ->
                                    scope.launch { firestoreRepo.toggleReaction(activeChannel.id, msg, emoji) }
                                },
                                onReport = { reportTarget = msg },
                                onBlock = {
                                    scope.launch {
                                        firestoreRepo.blockUser(msg.userId, msg.username)
                                            .onSuccess { Toast.makeText(context, "Blocked ${msg.username}", Toast.LENGTH_SHORT).show() }
                                    }
                                }
                            )
                        }
                    }
                }

                // Composer
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF060C1C))
                        .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 84.dp)
                ) {
                    replyTarget?.let { rt ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(CyberSurfaceElevated)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Replying to @${rt.username}: ${rt.text.take(40)}", fontSize = 11.sp, color = NeonCyan)
                            IconButton(onClick = { replyTarget = null }) {
                                Icon(Icons.Filled.Close, contentDescription = "Cancel reply", tint = TextMuted, modifier = Modifier.size(16.dp))
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = messageText,
                            onValueChange = { messageText = it },
                            placeholder = { Text("Message #${activeChannel.label}...") },
                            singleLine = true,
                            colors = cyberTextFieldColors(),
                            modifier = Modifier.weight(1f).testTag("chat_message_input")
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        IconButton(
                            onClick = {
                                val textToSend = messageText.trim()
                                if (textToSend.isEmpty()) return@IconButton
                                messageText = ""
                                val reply = replyTarget
                                replyTarget = null
                                scope.launch {
                                    firestoreRepo.sendMessage(
                                        channelId = activeChannel.id,
                                        username = profile?.username ?: currentUser.displayName ?: "Operator",
                                        photoUrl = profile?.photoUrl ?: currentUser.photoUrl?.toString(),
                                        text = textToSend,
                                        replyTo = reply
                                    ).onFailure {
                                        Toast.makeText(context, it.localizedMessage ?: "Failed to send", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier.testTag("chat_send_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send message", tint = NeonCyan)
                        }
                    }
                }
            }

            1 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (announcements.isEmpty()) {
                    item { NeonCard { Text("No official announcements posted yet.", color = TextMuted) } }
                } else {
                    items(announcements, key = { it.id }) { ann ->
                        AnnouncementCard(ann)
                    }
                }
            }

            2 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    CyberOutlinedButton(
                        text = "Submit Config for Approval",
                        icon = Icons.Filled.UploadFile,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { showUploadDialog = true }
                    )
                }
                if (approvedConfigs.isEmpty()) {
                    item { NeonCard { Text("No admin-approved configurations published yet.", color = TextMuted) } }
                } else {
                    items(approvedConfigs, key = { it.id }) { cfg ->
                        SharedConfigCard(
                            cfg = cfg,
                            onSaveToLab = {
                                scope.launch {
                                    val parsed = VpnConfigParser.parseAndValidate("${cfg.title}.${if (cfg.protocol == "OPENVPN") "ovpn" else "conf"}", cfg.configContent)
                                    val id = "shared_${UUID.randomUUID().toString().replace("-", "").take(10)}"
                                    secureStore.saveEncrypted(id, cfg.configContent)
                                    localDb.vpnConfigDao().upsert(
                                        VpnConfigEntity(
                                            configId = id,
                                            name = "${cfg.title}.${if (cfg.protocol == "OPENVPN") "ovpn" else "conf"}",
                                            protocol = cfg.protocol,
                                            serverEndpoint = parsed.serverHost.ifBlank { "shared" },
                                            port = parsed.serverPort,
                                            encryptedFileKey = id,
                                            validationSummary = parsed.summary,
                                            isValid = parsed.isValid,
                                            importedAtEpochMs = System.currentTimeMillis()
                                        )
                                    )
                                    firestoreRepo.incrementConfigDownload(cfg.id)
                                    Toast.makeText(context, "Saved encrypted to TaragonVPN Lab", Toast.LENGTH_SHORT).show()
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    reportTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { reportTarget = null; reportReason = "" },
            title = { Text("Report Message") },
            text = {
                OutlinedTextField(
                    value = reportReason,
                    onValueChange = { reportReason = it },
                    label = { Text("Reason") },
                    colors = cyberTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val reason = reportReason.trim().ifBlank { "Inappropriate content" }
                    reportTarget = null; reportReason = ""
                    scope.launch {
                        firestoreRepo.submitReport("MESSAGE", target.id, "channels/${target.channelId}/messages/${target.id}", reason)
                            .onSuccess { Toast.makeText(context, "Report submitted to admins.", Toast.LENGTH_SHORT).show() }
                    }
                }) { Text("Submit", color = StatusDead) }
            },
            dismissButton = { TextButton(onClick = { reportTarget = null }) { Text("Cancel") } }
        )
    }

    if (showUploadDialog) {
        ShareConfigDialog(
            onDismiss = { showUploadDialog = false },
            onSubmit = { title, protocol, carrier, desc, content ->
                showUploadDialog = false
                scope.launch {
                    firestoreRepo.submitSharedConfig(
                        username = profile?.username ?: currentUser.displayName ?: "Operator",
                        title = title, protocol = protocol, carrier = carrier,
                        description = desc, configContent = content
                    ).onSuccess {
                        Toast.makeText(context, "Submitted for admin approval.", Toast.LENGTH_SHORT).show()
                    }.onFailure {
                        Toast.makeText(context, it.localizedMessage ?: "Submission failed", Toast.LENGTH_LONG).show()
                    }
                }
            }
        )
    }
}

@Composable
private fun MessageCard(
    msg: ChatMessage,
    currentUid: String,
    onReply: () -> Unit,
    onReact: (String) -> Unit,
    onReport: () -> Unit,
    onBlock: () -> Unit
) {
    val isMine = msg.userId == currentUid
    val timeText = msg.createdAt?.toDate()?.let { SimpleDateFormat("HH:mm", Locale.US).format(it) } ?: "now"
    NeonCard(
        borderColors = if (isMine) listOf(NeonCyan, ElectricBlue) else listOf(CyberBorderSubtle, NeonPurple.copy(alpha = 0.4f)),
        contentPadding = PaddingValues(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(8.dp).clip(CircleShape).background(StatusAlive)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(msg.username, fontWeight = FontWeight.Bold, color = if (isMine) NeonCyan else TextPrimary, fontSize = 13.sp)
            }
            Text(timeText, fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = TextMuted)
        }
        msg.replyToSnippet?.let { snip ->
            Spacer(modifier = Modifier.height(4.dp))
            Text("↳ @${msg.replyToUsername ?: "user"}: $snip", fontSize = 11.sp, color = TextMuted)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(msg.text, style = MaterialTheme.typography.bodyMedium, color = if (msg.removed) TextMuted else TextPrimary)
        if (!msg.removed) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("👍", "🔥", "⚡").forEach { emoji ->
                    val count = msg.reactions[emoji]?.size ?: 0
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(CyberSurfaceElevated)
                            .border(0.6.dp, CyberBorderSubtle, RoundedCornerShape(50))
                            .clickable { onReact(emoji) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(if (count > 0) "$emoji $count" else emoji, fontSize = 11.sp, color = TextPrimary)
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onReply) { Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = "Reply", tint = NeonCyan, modifier = Modifier.size(18.dp)) }
                if (!isMine) {
                    IconButton(onClick = onReport) { Icon(Icons.Filled.Flag, contentDescription = "Report", tint = StatusWarn, modifier = Modifier.size(16.dp)) }
                    IconButton(onClick = onBlock) { Icon(Icons.Filled.Block, contentDescription = "Block", tint = StatusDead, modifier = Modifier.size(16.dp)) }
                }
            }
        }
    }
}

@Composable
private fun AnnouncementCard(ann: Announcement) {
    val color = when (ann.severity) {
        "ALERT" -> StatusDead
        "UPDATE" -> NeonCyan
        else -> ElectricBlue
    }
    NeonCard(borderColors = listOf(color, CyberBorderSubtle)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Campaign, contentDescription = null, tint = color)
            Spacer(modifier = Modifier.width(8.dp))
            StatusPill(ann.severity, color, showDot = false)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(ann.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Text(ann.body, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
    }
}

@Composable
private fun SharedConfigCard(cfg: SharedConfig, onSaveToLab: () -> Unit) {
    NeonCard(borderColors = listOf(ElectricBlue, NeonPurple)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(cfg.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text("By @${cfg.username} • ${cfg.carrier} • ${cfg.downloads} downloads", fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = TextMuted)
            }
            StatusPill(cfg.protocol, StatusAlive, showDot = false)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(cfg.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Spacer(modifier = Modifier.height(8.dp))
        CyberOutlinedButton(text = "Save to TaragonVPN Lab", icon = Icons.Filled.Download, onClick = onSaveToLab, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun ShareConfigDialog(
    onDismiss: () -> Unit,
    onSubmit: (title: String, protocol: String, carrier: String, desc: String, content: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var protocol by remember { mutableStateOf("WIREGUARD") }
    var carrier by remember { mutableStateOf("ALL") }
    var desc by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Share VPN Configuration") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, colors = cyberTextFieldColors())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("WIREGUARD", "OPENVPN").forEach { p ->
                        FilterChip(selected = protocol == p, onClick = { protocol = p }, label = { Text(p) }, colors = cyberChipColors())
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (listOf("ALL") + SouthAfricanCarriers).forEach { c ->
                        FilterChip(selected = carrier == c, onClick = { carrier = c }, label = { Text(c) }, colors = cyberChipColors(NeonPurple))
                    }
                }
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, colors = cyberTextFieldColors())
                OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text("Config Content (no private keys!)") }, minLines = 3, maxLines = 5, colors = cyberTextFieldColors())
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (title.length >= 3 && desc.length >= 3 && content.length >= 10) {
                    onSubmit(title, protocol, carrier, desc, content)
                }
            }) { Text("Submit", color = NeonCyan) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
