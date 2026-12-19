package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.AppSettings
import com.example.data.local.SettingsStore
import com.example.data.remote.CyberGoogleSignInButton
import com.example.data.remote.FirestoreRepository
import com.example.data.remote.UserProfile
import com.example.data.remote.signOutUser
import com.example.ui.components.CyberOutlinedButton
import com.example.ui.components.GlowingActionButton
import com.example.ui.components.NeonCard
import com.example.ui.components.StatusPill
import com.example.ui.navigation.Routes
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
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    currentUser: FirebaseUser?,
    firestoreRepo: FirestoreRepository,
    settingsStore: SettingsStore,
    settings: AppSettings,
    savedHostsCount: Int,
    configsCount: Int,
    onNavigate: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var profile by remember { mutableStateOf<UserProfile?>(null) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch { settingsStore.setLocalAvatarUri(uri.toString()) }
        }
    }

    LaunchedEffect(currentUser?.uid) {
        if (currentUser != null) {
            firestoreRepo.ensureUserProfile().onSuccess { profile = it }
        } else {
            profile = null
        }
    }

    val isAdmin = remember(currentUser, profile) {
        firestoreRepo.isCurrentUserBootstrappedAdmin() || profile?.role == "ADMIN"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("PROFILE", style = MaterialTheme.typography.headlineLarge, color = NeonCyan)
            Text("Operator identity, reputation & settings", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }

        item {
            NeonCard(borderColors = listOf(NeonCyan, NeonPurple)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                            .border(2.dp, NeonCyan, CircleShape)
                            .clickable {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                    ) {
                        if (settings.localAvatarUri.isNotBlank()) {
                            AsyncImage(
                                model = settings.localAvatarUri,
                                contentDescription = stringResource(id = R.string.cd_user_avatar),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.img_avatar_cyber),
                                contentDescription = stringResource(id = R.string.cd_user_avatar),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile?.username ?: currentUser?.displayName ?: "Guest Operator",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = profile?.bio ?: if (currentUser == null) "Offline mode — core tools unlocked" else "KevHunter Explorer",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        StatusPill(
                            text = if (isAdmin) "ADMIN" else if (currentUser != null) profile?.role ?: "USER" else "LOCAL MODE",
                            color = if (isAdmin) StatusWarn else if (currentUser != null) StatusAlive else ElectricBlue
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProfileStat("REP", "${profile?.reputation ?: 0}", Modifier.weight(1f))
                    ProfileStat("XP", "${profile?.xp ?: 0}", Modifier.weight(1f))
                    ProfileStat("HOSTS", "$savedHostsCount", Modifier.weight(1f))
                    ProfileStat("CONFIGS", "$configsCount", Modifier.weight(1f))
                }

                if (currentUser != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    CyberOutlinedButton(
                        text = "Edit Profile",
                        icon = Icons.Filled.Edit,
                        onClick = { showEditDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Badges
        item {
            NeonCard(borderColors = listOf(ElectricBlue.copy(alpha = 0.5f), NeonPurple.copy(alpha = 0.4f))) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Badge, contentDescription = null, tint = StatusWarn)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Achievement Badges", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Spacer(modifier = Modifier.height(8.dp))
                val badges = (profile?.badges ?: listOf("Offline Ready")).ifEmpty { listOf("Newcomer") }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    badges.take(4).forEach { badge ->
                        StatusPill(badge, NeonCyan, showDot = false)
                    }
                }
            }
        }

        // Admin Panel shortcut (visible to verified admin)
        if (isAdmin && currentUser != null) {
            item {
                GlowingActionButton(
                    text = "Open Admin Panel",
                    icon = Icons.Filled.AdminPanelSettings,
                    testTag = "profile_admin_button",
                    onClick = { onNavigate(Routes.ADMIN) }
                )
            }
        }

        // Quick Actions
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CyberOutlinedButton(
                    text = "Settings",
                    icon = Icons.Filled.Settings,
                    testTag = "profile_settings_button",
                    onClick = { onNavigate(Routes.SETTINGS) },
                    modifier = Modifier.fillMaxWidth()
                )
                CyberOutlinedButton(
                    text = "About KevHunter",
                    icon = Icons.Filled.Info,
                    accentColor = NeonPurple,
                    testTag = "profile_about_button",
                    onClick = { showAboutDialog = true },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Auth action
        item {
            if (currentUser == null) {
                CyberGoogleSignInButton(
                    text = "Sign in with Google to Sync",
                    onAuthSuccess = {
                        scope.launch { firestoreRepo.ensureUserProfile().onSuccess { profile = it } }
                    },
                    onAuthError = { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
                )
            } else {
                GlowingActionButton(
                    text = "Logout",
                    icon = Icons.Filled.Logout,
                    brush = DeadGlowBrush,
                    testTag = "profile_logout_button",
                    onClick = {
                        signOutUser(credentialManager, scope) {
                            profile = null
                            Toast.makeText(context, "Signed out.", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
        }
    }

    if (showEditDialog && currentUser != null) {
        var newName by remember { mutableStateOf(profile?.username ?: currentUser.displayName.orEmpty()) }
        var newBio by remember { mutableStateOf(profile?.bio.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Edit Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text("Username") }, singleLine = true, colors = cyberTextFieldColors())
                    OutlinedTextField(value = newBio, onValueChange = { newBio = it }, label = { Text("Bio") }, colors = cyberTextFieldColors())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showEditDialog = false
                    scope.launch {
                        firestoreRepo.updateOwnProfile(newName, newBio)
                            .onSuccess {
                                profile = profile?.copy(username = newName.trim(), bio = newBio.trim())
                                Toast.makeText(context, "Profile updated.", Toast.LENGTH_SHORT).show()
                            }
                            .onFailure { Toast.makeText(context, it.localizedMessage ?: "Update failed", Toast.LENGTH_SHORT).show() }
                    }
                }) { Text("Save", color = NeonCyan) }
            },
            dismissButton = { TextButton(onClick = { showEditDialog = false }) { Text("Cancel") } }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text("About KevHunter") },
            text = {
                Text(
                    "KevHunter v1.0\nPowered by TaragonVPN\nDeveloper: KM PRODUCTION\n\nDiscover. Test. Connect. Share.\n\nAll host tests, port scans, DNS lookups, hashes, passwords, and VPN config checks execute directly on-device with zero third-party AI APIs.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            },
            confirmButton = { TextButton(onClick = { showAboutDialog = false }) { Text("Close", color = NeonCyan) } }
        )
    }
}

@Composable
private fun ProfileStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(CyberSurfaceElevated.copy(alpha = 0.7f))
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, fontFamily = JetBrainsMonoFamily, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = NeonCyan)
        Text(label, fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = TextMuted)
    }
}
