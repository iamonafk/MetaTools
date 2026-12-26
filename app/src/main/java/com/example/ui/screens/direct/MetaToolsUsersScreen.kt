package com.example.ui.screens.direct

import android.Manifest
import android.net.Uri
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.direct.DirectPreferencesRegistry
import com.example.model.DirectBlockEntry
import com.example.model.DirectFavoriteProfileEntry
import com.example.model.DirectNotificationDiagnostics
import com.example.model.DirectRecentProfileEntry
import com.example.model.DirectReportRecord
import com.example.model.DirectRestrictedEntry
import com.example.model.DirectSecurityEvent
import com.example.model.DirectUserProfile
import com.example.model.DirectUsernameValidator
import com.example.model.MessagePermission
import com.example.model.ProfileVisibility
import com.example.ui.components.preset.PresetSurfaceCard
import com.example.ui.theme.LocalMetaTheme
import kotlinx.coroutines.launch

@Composable
fun MetaToolsUsersScreen(
    activeProfile: DirectUserProfile?,
    allProfiles: List<DirectUserProfile>,
    blocks: List<DirectBlockEntry>,
    restricted: List<DirectRestrictedEntry>,
    favorites: List<DirectFavoriteProfileEntry>,
    recents: List<DirectRecentProfileEntry>,
    reports: List<DirectReportRecord>,
    securityEvents: List<DirectSecurityEvent>,
    diagnostics: DirectNotificationDiagnostics,
    busy: Boolean,
    statusBanner: String?,
    errorMessage: String?,
    onDismissBanner: () -> Unit,
    onBackClick: () -> Unit,
    onOpenSettingsBrowser: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenBackupRestore: () -> Unit,
    onSwitchProfile: (String) -> Unit,
    onCreateProfile: (String, String, String, ProfileVisibility, MessagePermission) -> Unit,
    onDeleteProfile: (String) -> Unit,
    onPickAvatarUri: (Uri) -> Unit,
    onCheckUsername: suspend (String) -> Result<Boolean>,
    onSaveProfile: (
        displayName: String,
        username: String,
        bio: String,
        avatarFilePath: String,
        avatarPresetIndex: Int,
        visibility: ProfileVisibility,
        discoverable: Boolean,
        allowMessageRequests: MessagePermission,
        readReceiptsEnabled: Boolean,
        minorSafeMode: Boolean
    ) -> Unit,
    onUnblock: (String) -> Unit,
    onUnrestrict: (String) -> Unit,
    onOpenSystemNotifications: () -> Unit
) {
    val theme = LocalMetaTheme.current
    val scope = rememberCoroutineScope()
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    var displayName by remember(activeProfile?.id) { mutableStateOf(activeProfile?.displayName ?: "MetaTools User") }
    var username by remember(activeProfile?.id) { mutableStateOf(activeProfile?.username ?: "metatools.local") }
    var bio by remember(activeProfile?.id) { mutableStateOf(activeProfile?.bio.orEmpty()) }
    var avatarPath by remember(activeProfile?.id) { mutableStateOf(activeProfile?.avatarFilePath.orEmpty()) }
    var visibility by remember(activeProfile?.id) { mutableStateOf(ProfileVisibility.fromRaw(activeProfile?.visibility)) }
    var discoverable by remember(activeProfile?.id) { mutableStateOf(activeProfile?.discoverable ?: true) }
    var allowRequests by remember(activeProfile?.id) { mutableStateOf(MessagePermission.fromRaw(activeProfile?.allowMessageRequests)) }
    var readReceipts by remember(activeProfile?.id) { mutableStateOf(activeProfile?.readReceiptsEnabled ?: true) }
    var minorSafeMode by remember(activeProfile?.id) { mutableStateOf(activeProfile?.minorSafeMode ?: true) }
    var usernameStatus by remember { mutableStateOf<String?>(null) }
    var showPreview by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }

    LaunchedEffect(activeProfile?.avatarFilePath) {
        if (activeProfile != null) avatarPath = activeProfile.avatarFilePath
    }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onPickAvatarUri(uri)
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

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
                    .testTag("users_hub_back_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = theme.textPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("MetaTools Users", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("Local identity, privacy & Direct tools", color = theme.textSecondary, fontSize = 11.sp)
            }
        }

        DirectBannerBar(statusBanner, errorMessage, onDismissBanner)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                LocalOnlyModePill("Single identity source: edits to your primary profile sync immediately with the MetaTools Profile tab. All profiles are stored locally on this device.")
            }

            // Navigation Shortcut Cards
            item {
                PresetSurfaceCard(padding = 14.dp, accentBorder = true, onClick = onOpenSettingsBrowser, modifier = Modifier.testTag("open_direct_settings_browser")) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Tune, null, tint = theme.accent, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Direct Settings (${DirectPreferencesRegistry.totalCount}+)", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("Account, Privacy, Messages, Media, Storage, Voice, Notifications & Help", color = theme.textSecondary, fontSize = 11.sp)
                        }
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    PresetSurfaceCard(
                        padding = 14.dp,
                        onClick = onOpenDiagnostics,
                        modifier = Modifier.weight(1f).testTag("open_direct_diagnostics")
                    ) {
                        Icon(Icons.Default.BugReport, null, tint = theme.accent, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Diagnostics", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("Counts, DB check, storage & report", color = theme.textSecondary, fontSize = 11.sp)
                    }
                    PresetSurfaceCard(
                        padding = 14.dp,
                        onClick = onOpenBackupRestore,
                        modifier = Modifier.weight(1f).testTag("open_direct_backup")
                    ) {
                        Icon(Icons.Default.Backup, null, tint = theme.accent, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Direct Backup", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("Separate ZIP export & restore", color = theme.textSecondary, fontSize = 11.sp)
                    }
                }
            }

            // Local Profiles Switcher & Manager
            item {
                PresetSurfaceCard(padding = 16.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.People, null, tint = theme.accent, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Local Profiles (${allProfiles.size})", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = { showCreateDialog = true }) {
                            Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add Local", fontSize = 11.sp)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Create extra installation-local profiles to test 1-to-1 messaging, requests, and privacy rules without any online accounts.",
                        color = theme.textSecondary,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    allProfiles.forEach { p ->
                        val isActive = p.id == activeProfile?.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSwitchProfile(p.id) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DirectAvatar(p.displayName, p.avatarFilePath, size = 38.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = p.displayName + if (p.isPrimaryIdentity) " (Primary)" else "",
                                    color = if (isActive) theme.accent else theme.textPrimary,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 13.sp
                                )
                                Text("@${p.username} · ${p.visibility}", color = theme.textSecondary, fontSize = 11.sp)
                            }
                            if (isActive) {
                                Text("Active", color = theme.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            } else {
                                TextButton(onClick = { onSwitchProfile(p.id) }) { Text("Use", fontSize = 12.sp) }
                            }
                            if (!p.isPrimaryIdentity) {
                                IconButton(onClick = { onDeleteProfile(p.id) }, modifier = Modifier.size(40.dp)) {
                                    Icon(Icons.Default.Delete, "Delete local profile", tint = Color(0xFFFCA5A5), modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Edit Active Profile Card
            item {
                PresetSurfaceCard(padding = 16.dp) {
                    Text("Edit Active Local Profile", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DirectAvatar(displayName = displayName, avatarFilePath = avatarPath, size = 64.dp)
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
                            if (avatarPath.isNotBlank()) {
                                TextButton(onClick = { avatarPath = "" }) {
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
                                if (err != null) usernameStatus = err
                                else {
                                    scope.launch {
                                        onCheckUsername(username)
                                            .onSuccess { avail -> usernameStatus = if (avail) "Available locally!" else "Used by another local profile." }
                                            .onFailure { usernameStatus = it.message ?: "Check failed." }
                                    }
                                }
                            }
                        ) { Text("Check") }
                    }
                    usernameStatus?.let {
                        Text(
                            text = it,
                            color = if (it.startsWith("Available")) Color(0xFF4ADE80) else Color(0xFFFCA5A5),
                            fontSize = 11.sp,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = bio,
                        onValueChange = { bio = it.take(240) },
                        label = { Text("Bio (stored locally)") },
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
                                    displayName, username, bio, avatarPath,
                                    activeProfile?.avatarPresetIndex ?: 0,
                                    visibility, discoverable, allowRequests, readReceipts, minorSafeMode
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

            // Privacy & Messaging Permissions
            item {
                PresetSurfaceCard(padding = 16.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Security, null, tint = theme.accent, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Local Privacy & Messaging Rules", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    PrivacySwitchRow("Visible in Local Profile Search", "Let other local profiles search this handle", discoverable) { discoverable = it }
                    PrivacySwitchRow("Read Receipts", "Mark messages as Read when opened locally", readReceipts) { readReceipts = it }
                    PrivacySwitchRow("Minor-Safe Defaults", "Stricter request routing and lock-screen redaction", minorSafeMode) { minorSafeMode = it }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Who can start conversations with this profile", color = theme.textSecondary, fontSize = 12.sp)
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

            // Recently Viewed & Favorites
            if (favorites.isNotEmpty() || recents.isNotEmpty()) {
                item {
                    PresetSurfaceCard(padding = 16.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Favorite, null, tint = theme.accent, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Favorites (${favorites.size}) & Recents (${recents.size})", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                        favorites.take(5).forEach { fav ->
                            val p = allProfiles.firstOrNull { it.id == fav.profileId } ?: return@forEach
                            Text("★ ${p.displayName} (@${p.username})", color = theme.textPrimary, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                        if (recents.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.History, null, tint = theme.textSecondary, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Recently viewed", color = theme.textSecondary, fontSize = 11.sp)
                            }
                            recents.take(5).forEach { rec ->
                                val p = allProfiles.firstOrNull { it.id == rec.profileId } ?: return@forEach
                                Text("• ${p.displayName} (@${p.username})", color = theme.textSecondary, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
                            }
                        }
                    }
                }
            }

            // Local Notification Diagnostics
            item {
                PresetSurfaceCard(padding = 16.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.NotificationsActive, null, tint = theme.accent, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Local Notifications", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    DiagLine("Permission Granted", if (diagnostics.postNotificationGranted) "Yes" else "Not granted")
                    DiagLine("Registered Channels", "${diagnostics.channelsRegistered} Direct channels")
                    DiagLine("Lock-Screen Privacy", if (diagnostics.lockScreenPrivacyHidden) "Redacted" else "Visible")
                    DiagLine("Remote Push", "Unavailable (local-only mode)")
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!diagnostics.postNotificationGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            OutlinedButton(onClick = { notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                                Text("Allow Alerts", fontSize = 12.sp)
                            }
                        }
                        OutlinedButton(onClick = onOpenSystemNotifications) {
                            Icon(Icons.Default.Settings, null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("System Settings", fontSize = 12.sp)
                        }
                    }
                }
            }

            // Blocked, Restricted & Local Reports
            item {
                PresetSurfaceCard(padding = 16.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Block, null, tint = theme.accent, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Blocked (${blocks.size}) · Restricted (${restricted.size}) · Reports (${reports.size})", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    if (blocks.isEmpty() && restricted.isEmpty() && reports.isEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("No blocked profiles, restrictions, or local reports.", color = theme.textSecondary, fontSize = 12.sp)
                    } else {
                        blocks.forEach { entry ->
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("${entry.displayName} (@${entry.username})", color = theme.textPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                TextButton(onClick = { onUnblock(entry.blockedUid) }) { Text("Unblock") }
                            }
                        }
                        restricted.forEach { entry ->
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("${entry.displayName} (Restricted)", color = theme.textPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                TextButton(onClick = { onUnrestrict(entry.restrictedUid) }) { Text("Remove") }
                            }
                        }
                        if (securityEvents.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            securityEvents.take(5).forEach { ev ->
                                Text("• ${ev.title}: ${ev.detail}", color = theme.textSecondary, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPreview) {
        AlertDialog(
            onDismissRequest = { showPreview = false },
            containerColor = theme.surface,
            title = { Text("Local Profile Preview", color = theme.textPrimary) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    DirectAvatar(displayName = displayName, avatarFilePath = avatarPath, size = 72.dp)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(displayName, color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text("@$username · ${visibility.name} · Local", color = theme.accent, fontSize = 12.sp)
                    if (bio.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(bio, color = theme.textSecondary, fontSize = 13.sp)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPreview = false }) { Text("Close") } }
        )
    }

    if (showCreateDialog) {
        var newName by remember { mutableStateOf("") }
        var newHandle by remember { mutableStateOf("") }
        var newBio by remember { mutableStateOf("") }
        var newVis by remember { mutableStateOf(ProfileVisibility.PUBLIC) }
        var newPerm by remember { mutableStateOf(MessagePermission.EVERYONE) }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = theme.surface,
            title = { Text("Create Local Profile", color = theme.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Stored only on this device installation. Not an online account.",
                        color = theme.textSecondary,
                        fontSize = 11.sp
                    )
                    OutlinedTextField(value = newName, onValueChange = { newName = it.take(60) }, label = { Text("Display Name") }, singleLine = true)
                    OutlinedTextField(value = newHandle, onValueChange = { newHandle = DirectUsernameValidator.normalize(it) }, label = { Text("Username") }, singleLine = true)
                    OutlinedTextField(value = newBio, onValueChange = { newBio = it.take(200) }, label = { Text("Bio (optional)") }, maxLines = 2)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ProfileVisibility.entries.forEach { v ->
                            FilterChip(selected = newVis == v, onClick = { newVis = v }, label = { Text(v.name, fontSize = 11.sp) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    showCreateDialog = false
                    onCreateProfile(newName, newHandle, newBio, newVis, newPerm)
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") } }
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
