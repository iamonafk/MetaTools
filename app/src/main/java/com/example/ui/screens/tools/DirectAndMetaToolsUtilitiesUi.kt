package com.example.ui.screens.tools

import android.Manifest
import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.LocalProfileStore
import com.example.data.direct.DirectBackupEngine
import com.example.data.direct.DirectMediaManager
import com.example.data.direct.DirectNotificationManager
import com.example.data.direct.db.DirectLocalDatabase
import com.example.data.theme.LocalAppUiPresetSpec
import com.example.data.theme.ThemeStorageRepository
import com.example.data.tools.AdvancedToolCatalog
import com.example.data.tools.AdvancedToolsStore
import com.example.data.tools.QrCodeEncoder
import com.example.model.AdvancedToolId
import com.example.model.BackupConflictMode
import com.example.model.DirectConversation
import com.example.model.DirectUserProfile
import com.example.model.SavedCustomTheme
import com.example.model.ToolActivityRecord
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.MetaToolsViewModel
import com.example.viewmodel.ThemeEngineController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

// 51. Direct Profile Manager
@Composable
fun DirectProfileManagerScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    LocalProfileStore.ensureLoaded(context)
    val primary by LocalProfileStore.profile.collectAsStateWithLifecycle()
    var profiles by remember { mutableStateOf<List<DirectUserProfile>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        profiles = withContext(Dispatchers.IO) {
            DirectLocalDatabase.getInstance(context).directDao().getAllProfiles().map { it.toModel() }
        }
        loading = false
    }

    AdvancedToolScaffold(toolId, onBack, modifier, isLoading = loading) {
        ToolSectionCard("Primary MetaTools Identity", "Local-only single source of truth shared with Direct.") {
            ToolKeyValueRow("Display Name", primary.displayName.ifBlank { "Not set" })
            ToolKeyValueRow("Username", if (primary.username.isNotBlank()) "@${primary.username}" else "Not set")
            ToolKeyValueRow("Direct Profiles DB", "${profiles.size} local profile(s)")
        }
        profiles.forEach { p ->
            ToolSectionCard(p.displayName.ifBlank { p.username }, "@${p.username} • ${p.visibility}") {
                if (p.bio.isNotBlank()) Text(p.bio, color = theme.textSecondary, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (p.isPrimaryIdentity) ToolBadgeChip("PRIMARY")
                    ToolBadgeChip(p.allowMessageRequests)
                }
            }
        }
    }
}

// 52. Chat Exporter
@Composable
fun ChatExporterScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val theme = LocalMetaTheme.current
    var convs by remember { mutableStateOf<List<DirectConversation>>(emptyList()) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var format by remember { mutableStateOf("TXT") }
    var includeMediaPaths by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        convs = withContext(Dispatchers.IO) {
            DirectLocalDatabase.getInstance(context).directDao().getAllConversations().map { it.toModel() }
        }
    }
    val exporter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(if (format == "JSON") "application/json" else "text/plain")
    ) { uri ->
        uri?.let {
            scope.launch {
                withContext(Dispatchers.IO) { writeUriTextSafe(context, it, preview) }
                    .onSuccess { status = "Exported local Direct conversation ($format)." }
            }
        }
    }

    AdvancedToolScaffold(toolId, onBack, modifier, statusMessage = status, onDismissMessages = { status = null }) {
        ToolSectionCard("Export Options", "Reads strictly from local Direct DB (`metatools_direct_local.db`).") {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ToolSelectableChip("TXT Transcript", format == "TXT") { format = "TXT" }
                ToolSelectableChip("JSON Archive", format == "JSON") { format = "JSON" }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Include Local Attachment Paths", color = theme.textPrimary, fontSize = 12.5.sp)
                Switch(checked = includeMediaPaths, onCheckedChange = { includeMediaPaths = it })
            }
        }
        if (convs.isEmpty()) ToolEmptyState(Icons.Default.Share, "No local conversations", "Start a local chat inside Direct to export transcripts here.")
        convs.forEach { c ->
            ToolSectionCard(c.memberNames.values.joinToString(" & ").ifBlank { c.id }, c.lastMessagePreview.take(60)) {
                ToolPrimaryButton("Build $format Export", {
                    selectedId = c.id
                    scope.launch {
                        preview = withContext(Dispatchers.IO) {
                            val msgs = DirectLocalDatabase.getInstance(context).directDao().getMessagesForConversation(c.id).map { it.toModel() }
                            if (format == "JSON") {
                                JSONObject().put("conversationId", c.id).put("messages", JSONArray().apply {
                                    msgs.forEach { m ->
                                        put(JSONObject().apply {
                                            put("id", m.id); put("sender", m.senderUid); put("type", m.type)
                                            put("text", m.text); put("status", m.status); put("timestampMs", m.createdAtMs)
                                            if (includeMediaPaths && m.mediaLocalPath.isNotBlank()) put("mediaLocalPath", m.mediaLocalPath)
                                        })
                                    }
                                }).toString(2)
                            } else {
                                msgs.joinToString("\n") { m ->
                                    "[${formatToolTimestamp(m.createdAtMs)}] ${c.memberNames[m.senderUid] ?: m.senderUid}: ${m.text.ifBlank { "<${m.type}>" }}"
                                }
                            }
                        }
                    }
                })
            }
        }
        if (preview.isNotBlank() && selectedId != null) {
            ToolSectionCard("Preview") {
                ToolMonospaceBox(preview.take(4000))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToolPrimaryButton("Save File", { exporter.launch("direct_chat.${format.lowercase()}") }, icon = Icons.Default.FileUpload)
                    ToolSecondaryButton("Copy", { status = copyToolText(context, "Chat Export", preview) }, icon = Icons.Default.ContentCopy)
                }
            }
        }
    }
}

// 53. Chat Backup Manager
@Composable
fun ChatBackupManagerScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val theme = LocalMetaTheme.current
    var includeMedia by remember { mutableStateOf(true) }
    var backups by remember { mutableStateOf(DirectMediaManager.let { DirectBackupEngine.listLocalBackups(context) }) }
    var loading by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var restoreTarget by remember { mutableStateOf<File?>(null) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            loading = true
            scope.launch {
                val res = withContext(Dispatchers.IO) { DirectBackupEngine.stageBackupFromUri(context, it) }
                res.onSuccess { staged ->
                    backups = DirectBackupEngine.listLocalBackups(context)
                    status = "Staged ${staged.name}. Review and tap Restore when ready."
                }.onFailure { error = it.message }
                loading = false
            }
        }
    }

    AdvancedToolScaffold(toolId, onBack, modifier, isLoading = loading, statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null }) {
        ToolSectionCard("Standalone Direct Backups", "Kept strictly separate from Instagram MetaConfig backups (`.mtdirect.zip` with SHA-256 verification).") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Include Media & Voice", color = theme.textPrimary, fontSize = 13.sp)
                Switch(checked = includeMedia, onCheckedChange = { includeMedia = it })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolPrimaryButton("Create Backup", {
                    loading = true
                    scope.launch {
                        val db = DirectLocalDatabase.getInstance(context)
                        DirectBackupEngine.exportBackup(context, db, includeMedia = includeMedia)
                            .onSuccess { backups = DirectBackupEngine.listLocalBackups(context); status = "Created ${it.name}." }
                            .onFailure { error = it.message }
                        loading = false
                    }
                })
                ToolSecondaryButton("Import ZIP", { importLauncher.launch(arrayOf("application/zip", "*/*")) }, icon = Icons.Default.FileOpen)
            }
        }
        if (backups.isEmpty()) ToolEmptyState(Icons.Default.FileUpload, "No Direct backups yet", "Create a local `.mtdirect.zip` archive above.")
        backups.forEach { file ->
            ToolSectionCard(file.name, "${DirectMediaManager.formatBytes(file.length())} • ${formatToolTimestamp(file.lastModified())}") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToolSecondaryButton("Share", { DirectBackupEngine.shareBackupFile(context, file) }, icon = Icons.Default.Share)
                    ToolPrimaryButton("Restore", { restoreTarget = file })
                }
            }
        }
    }
    restoreTarget?.let { f ->
        ToolConfirmDialog("Restore Direct Backup?", "Restore from '${f.name}'? Existing rows with matching IDs are kept (Skip Duplicates mode).", "Restore", false, {
            restoreTarget = null; loading = true
            scope.launch {
                val db = DirectLocalDatabase.getInstance(context)
                DirectBackupEngine.restoreBackup(context, db, f, BackupConflictMode.SKIP_EXISTING)
                    .onSuccess { status = "Restored Direct backup successfully." }
                    .onFailure { error = it.message }
                loading = false
            }
        }, { restoreTarget = null })
    }
}

// 54. Media Organizer
@Composable
fun MediaOrganizerScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    var filter by remember { mutableStateOf("All") }
    var files by remember { mutableStateOf<List<Triple<String, String, File>>>(emptyList()) }

    fun reload() {
        val list = mutableListOf<Triple<String, String, File>>()
        DirectMediaManager.mediaDir(context).listFiles()?.filter { it.isFile }?.forEach { list += Triple("Media", it.name, it) }
        DirectMediaManager.voiceDir(context).listFiles()?.filter { it.isFile }?.forEach { list += Triple("Voice", it.name, it) }
        DirectMediaManager.thumbsDir(context).listFiles()?.filter { it.isFile }?.forEach { list += Triple("Thumb", it.name, it) }
        DirectMediaManager.avatarsDir(context).listFiles()?.filter { it.isFile }?.forEach { list += Triple("Avatar", it.name, it) }
        files = list.sortedByDescending { it.third.lastModified() }
    }
    LaunchedEffect(Unit) { reload() }

    val shown = files.filter { filter == "All" || it.first == filter }
    val totalBytes = shown.sumOf { it.third.length() }

    AdvancedToolScaffold(toolId, onBack, modifier) {
        ToolSectionCard("Local Direct Media", "${shown.size} file(s) • ${DirectMediaManager.formatBytes(totalBytes)}") {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("All", "Media", "Voice", "Thumb", "Avatar").forEach { f -> ToolSelectableChip(f, filter == f) { filter = f } }
                ToolSecondaryButton("Refresh", { reload() }, icon = Icons.Default.Refresh)
            }
        }
        if (shown.isEmpty()) ToolEmptyState(Icons.Default.FileOpen, "No local media files", "Photos, videos, and voice notes saved in Direct appear here.")
        shown.take(60).forEach { (kind, name, file) ->
            ToolSectionCard {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(name, color = theme.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        Text("${DirectMediaManager.formatBytes(file.length())} • ${formatToolTimestamp(file.lastModified())}", color = theme.textSecondary, fontSize = 11.sp)
                    }
                    ToolBadgeChip(kind)
                }
            }
        }
    }
}

// 55. Notification Tester
@Composable
fun NotificationTesterScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var hasPerm by remember { mutableStateOf(DirectNotificationManager.hasNotificationPermission(context)) }
    var title by remember { mutableStateOf("MetaTools Test Alert") }
    var body by remember { mutableStateOf("Local notification verification (v3.55.81).") }
    var hidePreview by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf<String?>(null) }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPerm = granted
        status = if (granted) "Notification permission granted." else "Permission denied — open system settings to enable."
    }

    AdvancedToolScaffold(toolId, onBack, modifier, statusMessage = status, onDismissMessages = { status = null }) {
        ToolSectionCard("Channel & Permission Diagnostics") {
            ToolKeyValueRow("POST_NOTIFICATIONS", if (hasPerm) "GRANTED" else "NOT GRANTED")
            ToolKeyValueRow("Mode", "Local-Only (No FCM)")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasPerm) {
                    ToolPrimaryButton("Request Permission", { permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) })
                }
                ToolSecondaryButton("System Settings", { DirectNotificationManager.openSystemNotificationSettings(context) })
            }
        }
        ToolSectionCard("Send Local Test Notification") {
            ToolTextField(title, { title = it }, "Title", singleLine = true)
            ToolTextField(body, { body = it }, "Message Body", singleLine = true)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Redact Preview on Lock Screen", fontSize = 12.5.sp)
                Switch(checked = hidePreview, onCheckedChange = { hidePreview = it })
            }
            ToolPrimaryButton("Fire Test Notification", {
                DirectNotificationManager.ensureChannels(context)
                DirectNotificationManager.showLocalNotification(
                    context = context,
                    conversationId = "diag_test",
                    senderName = title,
                    previewText = body,
                    channelId = DirectNotificationManager.CH_SECURITY,
                    hidePreviewOnLockScreen = hidePreview
                )
                status = if (hasPerm) "Dispatched local test notification." else "Cannot show alert without notification permission."
            }, icon = Icons.Default.NotificationsActive)
        }
    }
}

// 56. Profile QR Generator
@Composable
fun ProfileQrGeneratorScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    LocalProfileStore.ensureLoaded(context)
    val profile by LocalProfileStore.profile.collectAsStateWithLifecycle()
    var includeName by remember { mutableStateOf(true) }
    var includeHandle by remember { mutableStateOf(true) }
    var customNote by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }

    val payload = buildString {
        appendLine("MetaTools Profile Card")
        if (includeName && profile.displayName.isNotBlank()) appendLine("Name: ${profile.displayName}")
        if (includeHandle && profile.username.isNotBlank()) appendLine("Username: @${profile.username}")
        if (customNote.isNotBlank()) appendLine("Note: ${customNote.trim()}")
        if (!contains("Name:") && !contains("Username:") && customNote.isBlank()) append("MetaTools Local User")
    }.trim()

    val qrResult = remember(payload) { QrCodeEncoder.encode(payload, QrCodeEncoder.EccLevel.M) }
    val exportPng = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        val matrix = qrResult.getOrNull() ?: return@rememberLauncherForActivityResult
        uri?.let {
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        val bmp = QrCodeEncoder.renderBitmap(matrix, 720)
                        context.contentResolver.openOutputStream(it)?.use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }
                        bmp.recycle()
                    }
                }.onSuccess { status = "Exported Profile QR PNG." }
            }
        }
    }

    AdvancedToolScaffold(toolId, onBack, modifier, statusMessage = status, onDismissMessages = { status = null }) {
        ToolSectionCard("Permitted Profile Fields", "Only non-sensitive local fields you toggle on are encoded.") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Include Display Name (${profile.displayName.ifBlank { "empty" }})", fontSize = 12.5.sp)
                Switch(checked = includeName, onCheckedChange = { includeName = it })
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Include Username (@${profile.username.ifBlank { "empty" }})", fontSize = 12.5.sp)
                Switch(checked = includeHandle, onCheckedChange = { includeHandle = it })
            }
            ToolTextField(customNote, { customNote = it }, "Optional Bio / Note", singleLine = true)
            ToolPrimaryButton("Export PNG", { exportPng.launch("metatools_profile_qr.png") }, enabled = qrResult.isSuccess, icon = Icons.Default.FileUpload)
        }
        qrResult.onSuccess { matrix ->
            ToolSectionCard("Profile QR Preview") {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.size(220.dp).clip(RoundedCornerShape(10.dp)).background(Color.White).padding(12.dp)) {
                        val cell = size.width / matrix.size.toFloat()
                        for (y in 0 until matrix.size) {
                            for (x in 0 until matrix.size) {
                                if (matrix.modules[y][x]) {
                                    drawRect(Color.Black, Offset(x * cell, y * cell), Size(cell + 0.5f, cell + 0.5f))
                                }
                            }
                        }
                    }
                }
                ToolMonospaceBox(payload)
            }
        }
    }
}

// 57. App Activity History
@Composable
fun AppActivityHistoryScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    var history by remember { mutableStateOf(AdvancedToolsStore.loadActivityHistory(context)) }
    var search by remember { mutableStateOf("") }
    var confirmClear by remember { mutableStateOf(false) }

    val shown = history.filter {
        val q = search.trim().lowercase()
        q.isEmpty() || it.action.lowercase().contains(q) || it.detail.lowercase().contains(q) || it.toolId.lowercase().contains(q)
    }

    AdvancedToolScaffold(toolId, onBack, modifier) {
        ToolSectionCard("Local Activity Log (${history.size})") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolSecondaryButton("Refresh", { history = AdvancedToolsStore.loadActivityHistory(context) }, icon = Icons.Default.Refresh)
                ToolSecondaryButton("Clear", { confirmClear = true }, enabled = history.isNotEmpty())
            }
            ToolTextField(search, { search = it }, "Filter activity records", singleLine = true)
        }
        if (shown.isEmpty()) ToolEmptyState(Icons.Default.Refresh, "No activity logged yet", "Operations across the 60 tools are recorded locally here.")
        shown.take(100).forEach { rec: ToolActivityRecord ->
            ToolSectionCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(rec.detail, color = theme.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    ToolBadgeChip(rec.action)
                }
                Text("${rec.toolId} • ${formatToolTimestamp(rec.timestampMs)}", color = theme.textTertiary, fontSize = 11.sp)
            }
        }
    }
    if (confirmClear) {
        ToolConfirmDialog("Clear Activity History?", "Erase all local tool activity entries?", "Clear", true, {
            AdvancedToolsStore.clearActivityHistory(context); history = emptyList(); confirmClear = false
        }, { confirmClear = false })
    }
}

// 58. Theme Preset Manager
@Composable
fun ThemePresetManagerScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val savedThemes by ThemeEngineController.savedThemes.collectAsStateWithLifecycle()
    val activeConfig by ThemeEngineController.activeConfig.collectAsStateWithLifecycle()
    var name by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let {
            val json = ThemeStorageRepository.exportThemeJson(activeConfig)
            runCatching { writeUriTextSafe(context, it, json) }.onSuccess { status = "Exported active theme JSON." }
        }
    }

    AdvancedToolScaffold(toolId, onBack, modifier, statusMessage = status, onDismissMessages = { status = null }) {
        ToolSectionCard("Active Theme: ${activeConfig.themeName}") {
            ToolTextField(name, { name = it }, "New Preset Name", singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolPrimaryButton("Save Copy", {
                    ThemeEngineController.saveCurrentAsCustomTheme(name.trim().ifEmpty { "${activeConfig.themeName} Copy" })
                    name = ""; status = "Saved custom theme preset."
                })
                ToolSecondaryButton("Export JSON", { exportLauncher.launch("metatools_theme.json") }, icon = Icons.Default.FileUpload)
            }
        }
        if (savedThemes.isEmpty()) ToolEmptyState(Icons.Default.FileUpload, "No custom themes saved", "Save a copy of your active theme above.")
        savedThemes.forEach { t: SavedCustomTheme ->
            ToolSectionCard(t.name, "Updated ${formatToolTimestamp(t.updatedAtMs)}") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToolPrimaryButton("Apply", { ThemeEngineController.applySavedTheme(t.id); status = "Applied '${t.name}'." })
                    ToolSecondaryButton("Duplicate", { ThemeEngineController.duplicateSavedTheme(t.id); status = "Duplicated '${t.name}'." })
                    IconButton(onClick = { ThemeEngineController.deleteSavedTheme(t.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete theme", tint = Color(0xFFFF6B6B), modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

// 59. Custom Dashboard Builder
@Composable
fun CustomDashboardBuilderScreen(toolId: AdvancedToolId, viewModel: MetaToolsViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val prefs by AdvancedToolsStore.prefsFlow.collectAsStateWithLifecycle()
    val mappingSource by viewModel.mappingSource.collectAsStateWithLifecycle()
    val theme = LocalMetaTheme.current
    val widgets = prefs.dashboardWidgets.sortedBy { it.order }

    AdvancedToolScaffold(toolId, onBack, modifier) {
        ToolSectionCard("Customize Widgets", "Reorder and toggle live dashboard cards saved locally.") {
            widgets.forEachIndexed { idx, w ->
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(w.title, color = theme.textPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    IconButton(onClick = {
                        if (idx > 0) {
                            val next = widgets.toMutableList().also { val tmp = it[idx - 1]; it[idx - 1] = it[idx]; it[idx] = tmp }
                            AdvancedToolsStore.updateDashboardWidgets(context, next)
                        }
                    }) { Icon(Icons.Default.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(18.dp)) }
                    IconButton(onClick = {
                        if (idx < widgets.lastIndex) {
                            val next = widgets.toMutableList().also { val tmp = it[idx + 1]; it[idx + 1] = it[idx]; it[idx] = tmp }
                            AdvancedToolsStore.updateDashboardWidgets(context, next)
                        }
                    }) { Icon(Icons.Default.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(18.dp)) }
                    Switch(checked = w.enabled, onCheckedChange = { on ->
                        AdvancedToolsStore.updateDashboardWidgets(context, widgets.map { if (it.id == w.id) it.copy(enabled = on) else it })
                    })
                }
            }
        }
        widgets.filter { it.enabled }.forEach { w ->
            when (w.id) {
                "mapping_stats" -> ToolSectionCard("Active Mapping Stats") {
                    ToolKeyValueRow("Source", mappingSource?.name ?: "None")
                    ToolKeyValueRow("Universal Flags", "${mappingSource?.totalFlags ?: 0}")
                    ToolKeyValueRow("SubFlags", "${mappingSource?.totalSubFlags ?: 0}")
                }
                "favorite_tools" -> ToolSectionCard("Favorite Tools") {
                    val favs = prefs.favoriteToolKeys.mapNotNull { AdvancedToolId.fromKey(it) }
                    Text(if (favs.isEmpty()) "No favorites starred yet." else favs.joinToString(" • ") { it.title }, color = theme.textSecondary, fontSize = 12.sp)
                }
                "recent_tools" -> ToolSectionCard("Recently Used Tools") {
                    val rec = prefs.recentToolTimestamps.entries.sortedByDescending { it.value }.take(5).mapNotNull { AdvancedToolId.fromKey(it.key) }
                    Text(if (rec.isEmpty()) "No recent tools yet." else rec.joinToString(" • ") { it.title }, color = theme.textSecondary, fontSize = 12.sp)
                }
                else -> ToolSectionCard(w.title) { Text("Live summary active inside MetaTools.", color = theme.textSecondary, fontSize = 12.sp) }
            }
        }
    }
}

// 60. App Configuration Inspector
@Composable
fun AppConfigurationInspectorScreen(toolId: AdvancedToolId, viewModel: MetaToolsViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val mappingSource by viewModel.mappingSource.collectAsStateWithLifecycle()
    val theme = LocalMetaTheme.current
    val uiPreset = LocalAppUiPresetSpec.current
    val prefs by AdvancedToolsStore.prefsFlow.collectAsStateWithLifecycle()
    var status by remember { mutableStateOf<String?>(null) }

    val configMap = linkedMapOf(
        "App Name" to "MetaTools",
        "Version" to "3.55.81 (35581)",
        "Package" to context.packageName,
        "Active Mapping" to (mappingSource?.name ?: "None"),
        "Custom Mapping" to if (mappingSource?.isCustom == true) "Yes" else "Built-in",
        "Total Flags / SubFlags" to "${mappingSource?.totalFlags ?: 0} / ${mappingSource?.totalSubFlags ?: 0}",
        "Active Theme" to theme.config.themeName,
        "UI Preset" to uiPreset.preset.name,
        "Tools Catalog Size" to "${AdvancedToolCatalog.allTools.size} Advanced Tools",
        "Favorites / Pinned" to "${prefs.favoriteToolKeys.size} / ${prefs.pinnedToolKeys.size}",
        "Compact Tools Mode" to if (prefs.compactMode) "Enabled" else "Standard",
        "Direct Backend" to "100% Local Room + DataStore"
    )

    AdvancedToolScaffold(toolId, onBack, modifier, statusMessage = status, onDismissMessages = { status = null }) {
        ToolSectionCard("Runtime Configuration") {
            configMap.forEach { (k, v) -> ToolKeyValueRow(k, v) }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Compact Tools Hub Layout", fontSize = 12.5.sp)
                Switch(checked = prefs.compactMode, onCheckedChange = { AdvancedToolsStore.setCompactMode(context, it) })
            }
            ToolSecondaryButton("Copy Configuration", {
                status = copyToolText(context, "MetaTools Config", configMap.entries.joinToString("\n") { "${it.key}: ${it.value}" })
            }, icon = Icons.Default.ContentCopy)
        }
    }
}
