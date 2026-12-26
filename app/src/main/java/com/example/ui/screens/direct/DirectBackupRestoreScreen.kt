package com.example.ui.screens.direct

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.direct.DirectMediaManager
import com.example.model.BackupConflictMode
import com.example.model.DirectBackupPreview
import com.example.ui.components.preset.PresetSurfaceCard
import com.example.ui.theme.LocalMetaTheme
import java.io.File

@Composable
fun DirectBackupRestoreScreen(
    localBackups: List<File>,
    preview: DirectBackupPreview?,
    busy: Boolean,
    statusBanner: String?,
    errorMessage: String?,
    onDismissBanner: () -> Unit,
    onBackClick: () -> Unit,
    onCreateBackup: (Boolean) -> Unit,
    onPickImportUri: (android.net.Uri) -> Unit,
    onInspectLocalBackup: (File) -> Unit,
    onShareBackup: (File) -> Unit,
    onClearPreview: () -> Unit,
    onConfirmRestore: (BackupConflictMode) -> Unit
) {
    val theme = LocalMetaTheme.current
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    var includeMedia by remember { mutableStateOf(true) }
    var conflictMode by remember { mutableStateOf(BackupConflictMode.SKIP_EXISTING) }

    val importPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onPickImportUri(uri)
    }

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
            IconButton(onClick = onBackClick, modifier = Modifier.size(48.dp).testTag("direct_backup_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = theme.textPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Direct Backup & Restore", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("Separate local archive (.mtdirect.zip)", color = theme.textSecondary, fontSize = 11.sp)
            }
        }

        DirectBannerBar(statusBanner, errorMessage, onDismissBanner)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                LocalOnlyModePill("Direct backups are strictly separate from MetaConfig backups and include SHA-256 integrity checks plus automatic pre-restore recovery snapshots.")
            }

            item {
                PresetSurfaceCard(padding = 16.dp) {
                    Text("Export Local Direct Backup", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Include media & voice files", color = theme.textPrimary, fontSize = 13.sp)
                            Text("Turn off for a lightweight database + settings archive", color = theme.textSecondary, fontSize = 11.sp)
                        }
                        Switch(checked = includeMedia, onCheckedChange = { includeMedia = it })
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = !busy,
                            onClick = { onCreateBackup(includeMedia) },
                            colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Archive, null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Create Backup", color = Color.White, fontSize = 12.sp)
                        }
                        OutlinedButton(
                            enabled = !busy,
                            onClick = { importPicker.launch(arrayOf("application/zip", "application/octet-stream")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.FolderOpen, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Import ZIP", fontSize = 12.sp)
                        }
                    }
                }
            }

            item {
                Text("Saved Archives (${localBackups.size})", color = theme.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }

            if (localBackups.isEmpty()) {
                item {
                    PresetSurfaceCard(padding = 16.dp) {
                        Text("No Direct backup archives saved yet.", color = theme.textSecondary, fontSize = 12.sp)
                    }
                }
            } else {
                items(localBackups, key = { it.absolutePath }) { file ->
                    PresetSurfaceCard(padding = 12.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(file.name, color = theme.textPrimary, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                                Text(DirectMediaManager.formatBytes(file.length()), color = theme.textSecondary, fontSize = 11.sp)
                            }
                            IconButton(onClick = { onInspectLocalBackup(file) }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Default.Restore, "Inspect & Restore", tint = theme.accent)
                            }
                            IconButton(onClick = { onShareBackup(file) }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Default.Share, "Share backup", tint = theme.textSecondary)
                            }
                        }
                    }
                }
            }
        }
    }

    preview?.let { p ->
        AlertDialog(
            onDismissRequest = onClearPreview,
            containerColor = theme.surface,
            title = { Text("Backup Import Preview", color = theme.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(p.fileName, color = theme.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = if (p.checksumValid) "SHA-256 checksum valid" else "CHECKSUM INVALID — restore blocked",
                        color = if (p.checksumValid) Color(0xFF4ADE80) else Color(0xFFEF4444),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text("Profiles: ${p.profileCount} · Chats: ${p.conversationCount} · Messages: ${p.messageCount}", color = theme.textPrimary, fontSize = 12.sp)
                    Text("Settings overrides: ${p.settingsCount} · Media files: ${p.mediaFileCount}", color = theme.textSecondary, fontSize = 12.sp)
                    if (p.warnings.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        p.warnings.forEach { w ->
                            Text("• $w", color = Color(0xFFFCD34D), fontSize = 11.sp)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Conflict Handling", color = theme.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    BackupConflictMode.entries.forEach { mode ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = conflictMode == mode, onClick = { conflictMode = mode })
                            Column {
                                Text(mode.label, color = theme.textPrimary, fontSize = 12.sp)
                                Text(mode.description, color = theme.textSecondary, fontSize = 10.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = p.checksumValid && !busy,
                    onClick = { onConfirmRestore(conflictMode) }
                ) { Text("Restore") }
            },
            dismissButton = { TextButton(onClick = onClearPreview) { Text("Cancel") } }
        )
    }
}
