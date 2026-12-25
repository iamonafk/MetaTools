package com.example.ui.screens.direct

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.direct.DirectMediaManager
import com.example.data.direct.DirectPreferencesRegistry
import com.example.model.DirectBlockEntry
import com.example.model.DirectDeviceSession
import com.example.model.DirectNotificationDiagnostics
import com.example.model.DirectRestrictedEntry
import com.example.model.DirectSecurityEvent
import com.example.model.DirectUserProfile
import com.example.model.DirectUsernameValidator
import com.example.model.MediaQuality
import com.example.model.MessagePermission
import com.example.model.ProfileVisibility
import com.example.ui.components.preset.PresetSurfaceCard
import com.example.ui.theme.LocalMetaTheme
import kotlinx.coroutines.launch

@Composable
fun MetaToolsUsersScreen(
    uid: String,
    profile: DirectUserProfile?,
    blocks: List<DirectBlockEntry>,
    restricted: List<DirectRestrictedEntry>,
    sessions: List<DirectDeviceSession>,
    securityEvents: List<DirectSecurityEvent>,
    diagnostics: DirectNotificationDiagnostics,
    busy: Boolean,
    statusBanner: String?,
    errorMessage: String?,
    onDismissBanner: () -> Unit,
    onBackClick: () -> Unit,
    onOpenSettingsBrowser: () -> Unit,
    onCheckUsername: suspend (String) -> Result<Boolean>,
    onSaveProfile: (
        displayName: String,
        username: String,
        bio: String,
        avatarBase64: String,
        visibility: ProfileVisibility,
        discoverable: Boolean,
        showOnline: Boolean,
        showLastSeen: Boolean,
        showTyping: Boolean,
        showActivity: Boolean,
        allowRequests: MessagePermission,
        readReceipts: Boolean,
        minorSafeMode: Boolean
    ) -> Unit,
    onUnblock: (String) -> Unit,
    onUnrestrict: (String) -> Unit,
    onRevokeSession: (String) -> Unit,
    onDeactivate: () -> Unit,
    onSignOut: () -> Unit
) {
    val theme = LocalMetaTheme.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    var displayName by remember(profile) { mutableStateOf(profile?.displayName.orEmpty().ifBlank { "MetaTools User" }) }
    var username by remember(profile) { mutableStateOf(profile?.username.orEmpty().ifBlank { "user_${uid.take(6).lowercase()}" }) }
    var bio by remember(profile) { mutableStateOf(profile?.bio.orEmpty()) }
    var avatarBase64 by remember(profile) { mutableStateOf(profile?.avatarBase64.orEmpty()) }
    var visibility by remember(profile) { mutableStateOf(ProfileVisibility.fromRaw(profile?.visibility)) }
    var discoverable by remember(profile) { mutableStateOf(profile?.discoverable ?: false) }
    var showOnline by remember(profile) { mutableStateOf(profile?.showOnlineStatus ?: true) }
    var showLastSeen by remember(profile) { mutableStateOf(profile?.showLastSeen ?: false) }
    var showTyping by remember(profile) { mutableStateOf(profile?.showTypingIndicator ?: true) }
    var showActivity by remember(profile) { mutableStateOf(profile?.showActivityStatus ?: true) }
    var allowRequests by remember(profile) { mutableStateOf(MessagePermission.fromRaw(profile?.allowMessageRequests)) }
    var readReceipts by remember(profile) { mutableStateOf(profile?.readReceiptsEnabled ?: true) }
    var minorSafeMode by remember(profile) { mutableStateOf(profile?.minorSafeMode ?: true) }

    var usernameStatus by remember { mutableStateOf<String?>(null) }
    var showPreview by remember { mutableStateOf(false) }
    var confirmDeactivate by remember { mutableStateOf(false) }

    val avatarPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = DirectMediaManager.encodeImageFromUri(
                    context, uri, "avatar.jpg", MediaQuality.STANDARD, avatarMode = true
                )
                res.onSuccess { avatarBase64 = it.mediaBase64 }
            }
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* diagnostics updates on next open */ }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(theme.background)
            .padding(top = statusTop, bottom = navBottom)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("metatools_users_back_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = theme.textPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("MetaTools Users", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                Text("Profile, Privacy & Direct Account", color = theme.textSecondary, fontSize = 12.sp)
            }
            IconButton(onClick = onSignOut, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Filled.Logout, "Sign out", tint = Color(0xFFFCA5A5))
            }
        }

        DirectBannerBar(statusBanner, errorMessage, onDismissBanner)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Direct Settings 1,000+ Controls Entry Card
            item {
                PresetSurfaceCard(
                    padding = 16.dp,
                    accentBorder = true,
                    onClick = onOpenSettingsBrowser,
                    modifier = Modifier.testTag("direct_open_settings_browser")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Tune, null, tint = theme.accent, modifier = Modifier.size(28.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Direct Settings Registry", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text(
                                "${DirectPreferencesRegistry.totalCount} distinct privacy, media, voice & security controls",
                                color = theme.textSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            // Profile Editor
            item {
                PresetSurfaceCard(padding = 16.dp) {
                    Text("Edit Profile", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DirectAvatar(displayName = displayName, avatarBase64 = avatarBase64, size = 64.dp)
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = {
                                    avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }
                            ) {
                                Icon(Icons.Default.PhotoCamera, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Change Photo")
                            }
                            if (avatarBase64.isNotBlank()) {
                                TextButton(onClick = { avatarBase64 = "" }) {
                                    Icon(Icons.Default.Delete, null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Remove photo", fontSize = 12.sp)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it.take(60) },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = username,
                            onValueChange = {
                                username = DirectUsernameValidator.normalize(it)
                                usernameStatus = null
                            },
                            label = { Text("Username (@handle)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = {
                                val err = DirectUsernameValidator.validate(username)
                                if (err != null) {
                                    usernameStatus = err
                                } else {
                                    scope.launch {
                                        onCheckUsername(username)
                                            .onSuccess { avail ->
                                                usernameStatus = if (avail) "Available!" else "Already taken."
                                            }
                                            .onFailure { usernameStatus = it.message ?: "Check failed." }
                                    }
                                }
                            }
                        ) { Text("Check") }
                    }
                    usernameStatus?.let {
                        Text(
                            text = it,
                            color = if (it == "Available!") Color(0xFF4ADE80) else Color(0xFFFCA5A5),
                            fontSize = 11.sp,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = bio,
                        onValueChange = { bio = it.take(240) },
                        label = { Text("Bio (public, no personal info)") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Profile Visibility", color = theme.textSecondary, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ProfileVisibility.entries.forEach { vis ->
                            FilterChip(
                                selected = visibility == vis,
                                onClick = { visibility = vis },
                                label = { Text(vis.name.lowercase().replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = !busy,
                            onClick = {
                                onSaveProfile(
                                    displayName, username, bio, avatarBase64, visibility,
                                    discoverable, showOnline, showLastSeen, showTyping,
                                    showActivity, allowRequests, readReceipts, minorSafeMode
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                            modifier = Modifier.weight(1f).testTag("direct_save_profile_button")
                        ) {
                            Icon(Icons.Default.Save, null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save Changes", color = Color.White)
                        }
                        OutlinedButton(onClick = { showPreview = true }) { Text("Preview") }
                    }
                }
            }

            // Privacy & Safety Center
            item {
                PresetSurfaceCard(padding = 16.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Security, null, tint = theme.accent, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Privacy & Safety Center", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "Email, phone number, and precise location are never exposed to other users.",
                        color = theme.textSecondary,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    PrivacySwitchRow("Discoverable in Find People", "Allow search results to show your handle", discoverable) { discoverable = it }
                    PrivacySwitchRow("Show Online Status", "Let allowed users see active dot", showOnline) { showOnline = it }
                    PrivacySwitchRow("Show Last Seen", "Share last active timestamp", showLastSeen) { showLastSeen = it }
                    PrivacySwitchRow("Typing Indicator", "Show when you are typing", showTyping) { showTyping = it }
                    PrivacySwitchRow("Media Activity Status", "Show recording/uploading indicator", showActivity) { showActivity = it }
                    PrivacySwitchRow("Read Receipts", "Share blue read checkmarks", readReceipts) { readReceipts = it }
                    PrivacySwitchRow("Minor-Safe Defaults", "Stricter request filters & preview blur", minorSafeMode) { minorSafeMode = it }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Who can send Message Requests", color = theme.textSecondary, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MessagePermission.entries.forEach { perm ->
                            FilterChip(
                                selected = allowRequests == perm,
                                onClick = { allowRequests = perm },
                                label = {
                                    Text(
                                        when (perm) {
                                            MessagePermission.EVERYONE -> "Everyone"
                                            MessagePermission.CONNECTIONS_ONLY -> "Connections"
                                            MessagePermission.NOBODY -> "Nobody"
                                        },
                                        fontSize = 11.sp
                                    )
                                }
                            )
                        }
                    }
                }
            }

            // Notification Delivery Diagnostics
            item {
                PresetSurfaceCard(padding = 16.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.NotificationsActive, null, tint = theme.accent, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Notification Diagnostics", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    DiagLine("Permission Granted", if (diagnostics.postNotificationGranted) "Yes" else "Not granted")
                    DiagLine("Registered Channels", "${diagnostics.channelsRegistered} Direct channels")
                    DiagLine("Real-Time In-App Alerts", if (diagnostics.inAppRealtimeActive) "Active" else "Idle")
                    DiagLine("Lock-Screen Privacy", if (diagnostics.lockScreenPrivacyHidden) "Content hidden" else "Visible")
                    DiagLine("Remote Push (FCM)", "Manual setup required in Firebase Console")
                    if (!diagnostics.postNotificationGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                        ) { Text("Enable Notifications") }
                    }
                }
            }

            // Blocked & Restricted
            item {
                PresetSurfaceCard(padding = 16.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Block, null, tint = theme.accent, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Blocked (${blocks.size}) & Restricted (${restricted.size})", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                    if (blocks.isEmpty() && restricted.isEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("No blocked or restricted accounts.", color = theme.textSecondary, fontSize = 12.sp)
                    } else {
                        blocks.forEach { entry ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${entry.displayName} (@${entry.username})", color = theme.textPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                TextButton(onClick = { onUnblock(entry.blockedUid) }) { Text("Unblock") }
                            }
                        }
                        restricted.forEach { entry ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${entry.displayName} (Restricted)", color = theme.textPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                TextButton(onClick = { onUnrestrict(entry.restrictedUid) }) { Text("Remove") }
                            }
                        }
                    }
                }
            }

            // Active Sessions & Security Alerts
            item {
                PresetSurfaceCard(padding = 16.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Devices, null, tint = theme.accent, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Sessions & Security Log", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    sessions.take(5).forEach { s ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(s.deviceLabel, color = theme.textPrimary, fontSize = 13.sp)
                                Text(if (s.revoked) "Revoked" else "Active · v${s.appVersion}", color = if (s.revoked) Color(0xFFFCA5A5) else Color(0xFF4ADE80), fontSize = 11.sp)
                            }
                            if (!s.revoked) {
                                TextButton(onClick = { onRevokeSession(s.id) }) { Text("Revoke") }
                            }
                        }
                    }
                    if (securityEvents.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Recent Security Alerts", color = theme.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        securityEvents.take(5).forEach { ev ->
                            Text("• ${ev.title}: ${ev.detail}", color = theme.textSecondary, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
                        }
                    }
                }
            }

            // Account Controls
            item {
                PresetSurfaceCard(padding = 16.dp) {
                    OutlinedButton(
                        onClick = { confirmDeactivate = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Deactivate Direct Profile", color = Color(0xFFFCA5A5))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = onSignOut,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7F1D1D)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Sign Out of Direct", color = Color.White)
                    }
                }
            }
        }
    }

    if (showPreview) {
        AlertDialog(
            onDismissRequest = { showPreview = false },
            containerColor = theme.surface,
            title = { Text("Profile Preview", color = theme.textPrimary) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    DirectAvatar(displayName = displayName, avatarBase64 = avatarBase64, size = 72.dp, online = showOnline)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(displayName, color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text("@$username · ${visibility.name}", color = theme.accent, fontSize = 12.sp)
                    if (bio.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(bio, color = theme.textSecondary, fontSize = 13.sp)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPreview = false }) { Text("Close") } }
        )
    }

    if (confirmDeactivate) {
        AlertDialog(
            onDismissRequest = { confirmDeactivate = false },
            containerColor = theme.surface,
            title = { Text("Deactivate Profile?", color = theme.textPrimary) },
            text = { Text("Your profile will be hidden from discovery and presence, and you will be signed out of Direct.", color = theme.textSecondary) },
            confirmButton = {
                Button(onClick = { confirmDeactivate = false; onDeactivate() }) { Text("Deactivate") }
            },
            dismissButton = { TextButton(onClick = { confirmDeactivate = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun PrivacySwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val theme = LocalMetaTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = theme.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = theme.textSecondary, fontSize = 11.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun DiagLine(label: String, value: String) {
    val theme = LocalMetaTheme.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = theme.textSecondary, fontSize = 12.sp)
        Text(value, color = theme.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}
