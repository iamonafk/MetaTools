package com.example.ui.screens.devoptions

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.devoptions.DevOptionsDiagnosticsEngine
import com.example.data.devoptions.DevOptionsRegistry
import com.example.data.devoptions.DevOptionsStorage
import com.example.data.devoptions.DevOptionsToolsEngine
import com.example.model.DevOptionsConfigFile
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.DevOptionsViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DevOptionsConfigTab(
    viewModel: DevOptionsViewModel
) {
    val theme = LocalMetaTheme.current
    val context = LocalContext.current
    val config by viewModel.config.collectAsStateWithLifecycle()
    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
    val snapshots by viewModel.snapshots.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val timeline by viewModel.timeline.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val canUndo by viewModel.canUndo.collectAsStateWithLifecycle()
    val canRedo by viewModel.canRedo.collectAsStateWithLifecycle()

    var showPinDialog by remember { mutableStateOf(false) }
    var showRawConfig by remember { mutableStateOf(false) }
    var confirmResetAll by remember { mutableStateOf(false) }
    var confirmFactory by remember { mutableStateOf(false) }
    var profileName by remember { mutableStateOf("") }
    var noteInput by remember { mutableStateOf("") }
    var redactionSample by remember { mutableStateOf("User dev@example.com path /data/user/0/com.example/files/backup.json Bearer secretToken12345") }

    // SAF Export JSON
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { os ->
                    os.write(viewModel.buildExportConfigJson().toByteArray(Charsets.UTF_8))
                }
                viewModel.emitToast("Exported Developer Options JSON")
            }.onFailure { viewModel.emitToast("Export failed: ${it.message}") }
        }
    }

    // SAF Import JSON
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                viewModel.importConfigJson(raw)
            }.onFailure { viewModel.emitToast("Read failed: ${it.message}") }
        }
    }

    val diffs = remember(config.values) {
        DevOptionsToolsEngine.computeDiff(DevOptionsRegistry.defaultValues, config.values, includeUnchanged = false)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("dev_config_tab"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Stealth Entry & Access Lock
        item {
            DevCard {
                DevSectionHeader("Hidden Entry & Access Lock", "Isolated from normal MetaTools navigation")
                Spacer(Modifier.height(6.dp))
                val dur = viewModel.longPressDurationMs()
                Text("Home Long-Press Duration: $dur ms", color = theme.textPrimary, fontSize = theme.scaledSp(12f))
                Slider(
                    value = dur.toFloat(),
                    onValueChange = { viewModel.setValue("gestures.long_press_ms", it.toInt().toString(), source = "Config") },
                    valueRange = 350f..2000f,
                    colors = SliderDefaults.colors(thumbColor = theme.accent, activeTrackColor = theme.accent)
                )
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Enable Home Long-Press Trigger", color = theme.textPrimary, fontSize = theme.scaledSp(12f))
                    Switch(
                        checked = viewModel.isHomeLongPressEnabled(),
                        onCheckedChange = { viewModel.setValue("home_tab.enable_long_press_hook", it.toString()) },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = theme.accent)
                    )
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Safe Mode (bypass experiments)", color = theme.textPrimary, fontSize = theme.scaledSp(12f))
                    Switch(
                        checked = config.safeModeEnabled,
                        onCheckedChange = { viewModel.toggleSafeMode() },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = theme.warningColor)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DevPrimaryButton(
                        text = if (config.accessLockEnabled) "Manage PIN" else "Set Access PIN",
                        icon = Icons.Default.Lock,
                        modifier = Modifier.weight(1f),
                        onClick = { showPinDialog = true }
                    )
                    if (config.accessLockEnabled) {
                        DevGhostButton(text = "Lock Now", onClick = { viewModel.lockNow() }, modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        // Import / Export & Raw Read-Only Config
        item {
            DevCard {
                DevSectionHeader("Import / Export Center", "Versioned JSON (schema v${DevOptionsConfigFile.CURRENT_SCHEMA_VERSION}, SHA-256)")
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DevPrimaryButton(text = "Export JSON", onClick = {
                        exportLauncher.launch("metatools_dev_options_v3.42.76.json")
                    }, modifier = Modifier.weight(1f), icon = Icons.Default.Upload)
                    DevGhostButton(text = "Import JSON", onClick = {
                        importLauncher.launch(arrayOf("application/json", "text/*"))
                    }, modifier = Modifier.weight(1f), icon = Icons.Default.Download)
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DevGhostButton(text = "Share Config", onClick = {
                        viewModel.shareText(viewModel.buildExportConfigJson(), "MetaTools Dev Config JSON")
                    }, modifier = Modifier.weight(1f), icon = Icons.Default.Share)
                    DevGhostButton(text = if (showRawConfig) "Hide Raw JSON" else "View Raw JSON", onClick = { showRawConfig = !showRawConfig }, modifier = Modifier.weight(1f))
                }
                if (showRawConfig) {
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(theme.cardHover).padding(10.dp)) {
                        Text(
                            viewModel.buildExportConfigJson().take(1800),
                            color = theme.textSecondary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = theme.scaledSp(10f)
                        )
                    }
                }
            }
        }

        // Profiles / Presets
        item {
            DevCard {
                DevSectionHeader("Profiles & Presets", "${profiles.size} saved")
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = profileName,
                        onValueChange = { profileName = it },
                        placeholder = { Text("New profile name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = theme.textPrimary, unfocusedTextColor = theme.textPrimary, focusedBorderColor = theme.accent, unfocusedBorderColor = theme.border)
                    )
                    Spacer(Modifier.width(8.dp))
                    DevPrimaryButton("Save", icon = Icons.Default.Save, onClick = {
                        viewModel.saveCurrentAsProfile(profileName, "Saved snapshot profile")
                        profileName = ""
                    })
                }
                Spacer(Modifier.height(8.dp))
                profiles.forEach { p ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(theme.cardHover)
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(p.name, color = theme.textPrimary, fontSize = theme.scaledSp(12f), fontWeight = FontWeight.SemiBold)
                            Text("${p.values.size} overrides • ${p.description}", color = theme.textTertiary, fontSize = theme.scaledSp(10.5f))
                        }
                        DevGhostButton("Apply", onClick = { viewModel.applyProfile(p) })
                    }
                    Spacer(Modifier.height(6.dp))
                }
            }
        }

        // Recovery Snapshots
        item {
            DevCard {
                DevSectionHeader(
                    "Recovery Snapshots",
                    "${snapshots.size} stored separately in developer_options/",
                    trailing = {
                        DevGhostButton("Snapshot", onClick = {
                            viewModel.createSnapshot("Manual ${SimpleDateFormat("HH:mm", Locale.US).format(Date())}")
                            viewModel.emitToast("Snapshot created")
                        })
                    }
                )
                Spacer(Modifier.height(6.dp))
                if (snapshots.isEmpty()) {
                    Text("Automatic snapshots are taken before imports and resets.", color = theme.textSecondary, fontSize = theme.scaledSp(11.5f))
                } else {
                    snapshots.take(6).forEach { s ->
                        val ts = remember(s.createdAt) { SimpleDateFormat("MM-dd HH:mm", Locale.US).format(Date(s.createdAt)) }
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(s.label, color = theme.textPrimary, fontSize = theme.scaledSp(12f))
                                Text("$ts • v${s.schemaVersion} • ${s.values.size} override(s)", color = theme.textTertiary, fontSize = theme.scaledSp(10f))
                            }
                            DevGhostButton("Restore", icon = Icons.Default.Restore, onClick = { viewModel.restoreSnapshot(s) })
                        }
                    }
                }
            }
        }

        // Diff Viewer & Undo / Redo
        item {
            DevCard {
                DevSectionHeader("Diff Viewer & Change History", "${diffs.size} modified vs defaults")
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DevGhostButton(text = "Undo", onClick = { if (canUndo) viewModel.undo() }, modifier = Modifier.weight(1f), icon = Icons.Default.Undo, tint = if (canUndo) theme.accent else theme.textTertiary)
                    DevGhostButton(text = "Redo", onClick = { if (canRedo) viewModel.redo() }, modifier = Modifier.weight(1f), icon = Icons.Default.Redo, tint = if (canRedo) theme.accent else theme.textTertiary)
                }
                Spacer(Modifier.height(6.dp))
                if (diffs.isEmpty()) {
                    Text("All developer settings match defaults.", color = theme.successColor, fontSize = theme.scaledSp(11.5f))
                } else {
                    diffs.take(12).forEach { d ->
                        DevKeyValueRow(d.settingId, "${d.leftValue} → ${d.rightValue}", valueColor = theme.warningColor)
                    }
                }
                if (history.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text("Recent Changes (${history.size})", color = theme.textTertiary, fontSize = theme.scaledSp(10.5f), fontWeight = FontWeight.Bold)
                    history.take(5).forEach { h ->
                        Text("${h.source}: ${h.settingId} (${h.oldValue} → ${h.newValue})", color = theme.textSecondary, fontFamily = FontFamily.Monospace, fontSize = theme.scaledSp(10f))
                    }
                }
            }
        }

        // Migration Inspector & Privacy Redaction
        item {
            val preview = remember {
                DevOptionsStorage.previewMigration("""{"schemaVersion":1,"values":{"dev.log_level":"DEBUG","dev.experimental":"true","old.unused":"1"}}""")
            }
            val (redactedOut, hits) = remember(redactionSample) {
                DevOptionsDiagnosticsEngine.redactText(redactionSample)
            }
            DevCard {
                DevSectionHeader("Migration Preview & Privacy Inspector")
                Spacer(Modifier.height(6.dp))
                DevKeyValueRow("Schema Path", "v${preview.sourceSchemaVersion} → v${preview.targetSchemaVersion}")
                DevKeyValueRow("Legacy Auto-Map", "${preview.migratedKeys.size} migrated, ${preview.unknownKeys.size} unknown")
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = redactionSample,
                    onValueChange = { redactionSample = it },
                    label = { Text("Test Privacy Redaction ($hits hits)") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = theme.textPrimary, unfocusedTextColor = theme.textPrimary, focusedBorderColor = theme.accent, unfocusedBorderColor = theme.border)
                )
                Spacer(Modifier.height(4.dp))
                Text(redactedOut, color = theme.successColor, fontFamily = FontFamily.Monospace, fontSize = theme.scaledSp(10.5f))
            }
        }

        // Developer Notes
        item {
            DevCard {
                DevSectionHeader("Developer Notes", "${notes.size} note(s)")
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = noteInput, onValueChange = { noteInput = it },
                        placeholder = { Text("Add workspace note...") }, singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = theme.textPrimary, unfocusedTextColor = theme.textPrimary, focusedBorderColor = theme.accent, unfocusedBorderColor = theme.border)
                    )
                    Spacer(Modifier.width(8.dp))
                    DevPrimaryButton("Add", onClick = {
                        viewModel.saveNote("workspace", "MODULE", noteInput)
                        noteInput = ""
                    })
                }
                notes.take(6).forEach { n ->
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(n.targetId, color = theme.accent, fontFamily = FontFamily.Monospace, fontSize = theme.scaledSp(10f))
                            Text(n.content, color = theme.textPrimary, fontSize = theme.scaledSp(11.5f))
                        }
                        Text("Del", color = theme.errorColor, fontSize = theme.scaledSp(11f), modifier = Modifier.heightIn(min = 48.dp).clickable { viewModel.deleteNote(n.id) }.padding(12.dp))
                    }
                }
            }
        }

        // Activity Timeline
        item {
            DevCard {
                DevSectionHeader("Activity Timeline", "${timeline.size} event(s)")
                Spacer(Modifier.height(4.dp))
                timeline.take(8).forEach { ev ->
                    val ts = remember(ev.timestamp) { SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(ev.timestamp)) }
                    Text("$ts [${ev.kind}] ${ev.title} — ${ev.detail}", color = theme.textSecondary, fontSize = theme.scaledSp(10.5f))
                }
            }
        }

        // Granular Reset Center
        item {
            DevCard {
                DevSectionHeader("Reset Center", "Never touches user backups or mapping files")
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DevGhostButton(text = "Disable Exp.", onClick = { viewModel.disableAllExperimental() }, modifier = Modifier.weight(1f), tint = theme.warningColor)
                    DevGhostButton(text = "Clear Searches", onClick = { viewModel.resetSearchHistory() }, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DevGhostButton(text = "Reset Settings", onClick = { confirmResetAll = true }, modifier = Modifier.weight(1f), tint = theme.warningColor)
                    DevGhostButton(text = "Factory Reset", onClick = { confirmFactory = true }, modifier = Modifier.weight(1f), tint = theme.errorColor)
                }
            }
        }

        // Keyboard Shortcuts & Help Center
        item {
            DevCard {
                DevSectionHeader("Keyboard Shortcuts & Help")
                Spacer(Modifier.height(6.dp))
                DevOptionsConfigFile.defaultShortcutBindings().forEach { s ->
                    DevKeyValueRow(s.label, s.keyChord)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Long-press anywhere on the Home tab to open Developer Options. All settings are isolated under filesDir/developer_options/ with atomic writes, SHA-256 checksum verification, and automatic corrupt-config recovery.",
                    color = theme.textSecondary,
                    fontSize = theme.scaledSp(11.5f)
                )
            }
        }
        item { Spacer(Modifier.height(28.dp)) }
    }

    if (showPinDialog) {
        DevConfigurePinDialog(
            currentlyEnabled = config.accessLockEnabled,
            onSavePin = { viewModel.configurePin(it) },
            onDismiss = { showPinDialog = false }
        )
    }
    if (confirmResetAll) {
        DevConfirmDialog(
            title = "Reset All Developer Settings?",
            message = "All developer overrides will return to defaults. An automatic snapshot is saved first. User backups and mapping files are NOT affected.",
            confirmLabel = "Reset Settings",
            isDestructive = true,
            onConfirm = { viewModel.resetAllDeveloperSettings(restoreFactory = false) },
            onDismiss = { confirmResetAll = false }
        )
    }
    if (confirmFactory) {
        DevConfirmDialog(
            title = "Factory Reset Developer Options?",
            message = "This clears developer overrides, favorites, pinned items, PIN lock, and layout customizations. User backups and mapping files remain completely untouched.",
            confirmLabel = "Factory Reset",
            isDestructive = true,
            onConfirm = { viewModel.resetAllDeveloperSettings(restoreFactory = true) },
            onDismiss = { confirmFactory = false }
        )
    }
}
