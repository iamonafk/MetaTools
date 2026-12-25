package com.example.ui.screens.devoptions

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.DevSettingDef
import com.example.ui.theme.LocalMetaTheme

@Composable
fun DevPinLockScreen(
    onUnlock: (String) -> Boolean,
    onClose: () -> Unit
) {
    val theme = LocalMetaTheme.current
    var entered by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun submitDigit(d: String) {
        if (entered.length >= 4) return
        val next = entered + d
        entered = next
        errorMsg = null
        if (next.length == 4) {
            if (!onUnlock(next)) {
                errorMsg = "Incorrect PIN. Try again."
                entered = ""
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(theme.background)
            .padding(24.dp)
            .testTag("dev_pin_lock_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(theme.accentContainer)
                    .border(1.dp, theme.accent, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Lock, contentDescription = "Locked", tint = theme.accent)
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = "Developer Options Locked",
                color = theme.textPrimary,
                fontFamily = theme.fontHeading,
                fontSize = theme.scaledSp(19f),
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Enter your 4-digit access PIN",
                color = theme.textSecondary,
                fontSize = theme.scaledSp(12.5f)
            )
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                repeat(4) { i ->
                    val filled = i < entered.length
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(if (filled) theme.accent else Color.Transparent)
                            .border(1.5.dp, if (filled) theme.accent else theme.textTertiary, CircleShape)
                    )
                }
            }
            if (errorMsg != null) {
                Spacer(Modifier.height(10.dp))
                Text(errorMsg!!, color = theme.errorColor, fontSize = theme.scaledSp(12f))
            }
            Spacer(Modifier.height(24.dp))

            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("C", "0", "⌫")
            )
            rows.forEach { row ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier.padding(vertical = 6.dp)
                ) {
                    row.forEach { key ->
                        Surface(
                            shape = CircleShape,
                            color = theme.cardHover,
                            border = androidx.compose.foundation.BorderStroke(1.dp, theme.border),
                            modifier = Modifier
                                .size(68.dp)
                                .clickable {
                                    when (key) {
                                        "C" -> { entered = ""; errorMsg = null }
                                        "⌫" -> if (entered.isNotEmpty()) entered = entered.dropLast(1)
                                        else -> submitDigit(key)
                                    }
                                }
                                .testTag("dev_pin_key_$key")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (key == "⌫") {
                                    Icon(Icons.Default.Backspace, contentDescription = "Backspace", tint = theme.textPrimary)
                                } else {
                                    Text(
                                        text = key,
                                        color = theme.textPrimary,
                                        fontSize = theme.scaledSp(20f),
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            DevGhostButton(text = "Hide Developer Options", onClick = onClose, testTag = "dev_pin_close_button")
        }
    }
}

@Composable
fun DevConfigurePinDialog(
    currentlyEnabled: Boolean,
    onSavePin: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalMetaTheme.current
    var pin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = theme.cardContainerColor(),
        title = {
            Text(
                if (currentlyEnabled) "Update Access Lock PIN" else "Set 4-Digit Access Lock PIN",
                color = theme.textPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Stored locally as a SHA-256 hash — plaintext PIN is never saved.",
                    color = theme.textSecondary,
                    fontSize = theme.scaledSp(12f)
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pin = it },
                    label = { Text("New 4-digit PIN") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth().testTag("dev_set_pin_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = theme.textPrimary,
                        unfocusedTextColor = theme.textPrimary,
                        focusedBorderColor = theme.accent,
                        unfocusedBorderColor = theme.border
                    )
                )
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) confirm = it },
                    label = { Text("Confirm PIN") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth().testTag("dev_confirm_pin_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = theme.textPrimary,
                        unfocusedTextColor = theme.textPrimary,
                        focusedBorderColor = theme.accent,
                        unfocusedBorderColor = theme.border
                    )
                )
                if (err != null) {
                    Text(err!!, color = theme.errorColor, fontSize = theme.scaledSp(11.5f))
                }
            }
        },
        dismissButton = {
            Row {
                if (currentlyEnabled) {
                    TextButton(onClick = { onSavePin(null); onDismiss() }) {
                        Text("Disable", color = theme.errorColor)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = theme.textSecondary)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when {
                    pin.length != 4 -> err = "PIN must be exactly 4 digits."
                    pin != confirm -> err = "PIN entries do not match."
                    else -> {
                        onSavePin(pin)
                        onDismiss()
                    }
                }
            }) {
                Text("Save PIN", color = theme.accent, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
fun DevCommandPaletteDialog(
    onExecuteAction: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalMetaTheme.current
    var query by remember { mutableStateOf("") }

    val commands = remember {
        listOf(
            Triple("open_console", "Open Developer Console", "CLI & internal commands"),
            Triple("open_json_playground", "JSON Playground", "Format, minify, path lookup, diff"),
            Triple("open_anim_playground", "Animation Playground", "Live spring & duration preview"),
            Triple("open_gesture_playground", "Gesture Testing Lab", "Long-press, tap & drag telemetry"),
            Triple("open_network_center", "Network Diagnostics", "Offline & permission report"),
            Triple("open_api_playground", "API Mock Playground", "Local safe request/response simulator"),
            Triple("open_notif_center", "Notification Testing", "Inspect channels & send test alert"),
            Triple("open_benchmark_lab", "Run Performance Benchmarks", "Search, JSON, storage & WCAG timing"),
            Triple("run_test_suite", "Run Automated Self-Tests", "10 automated Developer Options checks"),
            Triple("open_app_inspector", "App Inspector", "Package, version, ABIs & BuildConfig"),
            Triple("open_ui_inspector", "UI & Insets Inspector", "Density, font scale & XML icon grid"),
            Triple("open_contrast_analyzer", "Contrast Analyzer", "WCAG 2.1 luminance & AA/AAA check"),
            Triple("open_db_inspector", "Room Database Inspector", "metatools_cache.db tables & integrity"),
            Triple("open_cache_inspector", "Cache Inspector", "Size breakdown & safe temp cleanup"),
            Triple("open_file_inspector", "File System Inspector", "Browse sandbox files & sizes"),
            Triple("open_perm_inspector", "Permission Inspector", "Manifest & runtime status"),
            Triple("clear_temp_cache", "Clear Safe Temp Cache", "Reclaim expired cache files"),
            Triple("rebuild_search_index", "Rebuild Search Index", "Re-index 2,000+ settings"),
            Triple("create_snapshot", "Create Recovery Snapshot", "Save current dev configuration"),
            Triple("disable_all_exp", "Disable All Experiments", "Turn off every experimental toggle"),
            Triple("export_dev_config", "Export Dev Config JSON", "Share versioned isolated JSON"),
            Triple("open_app_settings", "Open Android App Info", "Launch OS app settings page")
        )
    }

    val filtered = remember(query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) commands
        else commands.filter {
            it.second.lowercase().contains(q) || it.third.lowercase().contains(q) || it.first.contains(q)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .clip(RoundedCornerShape(16.dp))
                .background(theme.cardContainerColor())
                .border(1.dp, theme.border, RoundedCornerShape(16.dp))
                .padding(14.dp)
                .testTag("dev_command_palette")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Terminal, contentDescription = null, tint = theme.accent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Command Palette", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(15f))
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = theme.textSecondary)
                }
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Jump to tool, inspector, or action...", color = theme.textTertiary) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = theme.accent) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("dev_palette_search"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = theme.textPrimary,
                    unfocusedTextColor = theme.textPrimary,
                    focusedBorderColor = theme.accent,
                    unfocusedBorderColor = theme.border
                )
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(
                modifier = Modifier.heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(filtered, key = { it.first }) { (actionId, title, desc) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onExecuteAction(actionId) }
                            .padding(horizontal = 10.dp, vertical = 12.dp)
                            .heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(title, color = theme.textPrimary, fontSize = theme.scaledSp(13f), fontWeight = FontWeight.SemiBold)
                            Text(desc, color = theme.textSecondary, fontSize = theme.scaledSp(11f))
                        }
                        DevBadge("RUN", theme.accent)
                    }
                }
            }
        }
    }
}

@Composable
fun DevEditValueDialog(
    setting: DevSettingDef,
    currentValue: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalMetaTheme.current
    var text by remember(setting.id) { mutableStateOf(currentValue) }
    val presets = remember {
        listOf("#00E5FF", "#34D399", "#F59E0B", "#EF4444", "#A78BFA", "#FFFFFF", "#121212", "#000000")
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = theme.cardContainerColor(),
        title = {
            Column {
                Text(setting.title, color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(15.5f))
                Text(setting.id, color = theme.textTertiary, fontFamily = FontFamily.Monospace, fontSize = theme.scaledSp(10.5f))
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(setting.description, color = theme.textSecondary, fontSize = theme.scaledSp(12f))
                if (setting.controlType == com.example.model.DevControlType.COLOR) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        presets.forEach { hex ->
                            val col = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(theme.accent)
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(col)
                                    .border(
                                        if (text.equals(hex, true)) 2.dp else 1.dp,
                                        if (text.equals(hex, true)) theme.accent else theme.border,
                                        CircleShape
                                    )
                                    .clickable { text = hex }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(setting.supportedValuesSummary()) },
                    singleLine = setting.controlType != com.example.model.DevControlType.TEXT,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (setting.controlType == com.example.model.DevControlType.NUMBER) KeyboardType.Number else KeyboardType.Text
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = theme.textPrimary,
                        unfocusedTextColor = theme.textPrimary,
                        focusedBorderColor = theme.accent,
                        unfocusedBorderColor = theme.border
                    )
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = theme.textSecondary) }
        },
        confirmButton = {
            TextButton(onClick = { onSave(text); onDismiss() }) {
                Text("Apply", color = theme.accent, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
fun DevNoteDialog(
    targetId: String,
    existingContent: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalMetaTheme.current
    var content by remember(targetId) { mutableStateOf(existingContent) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = theme.cardContainerColor(),
        title = {
            Column {
                Text("Developer Note", color = theme.textPrimary, fontWeight = FontWeight.Bold)
                Text(targetId, color = theme.textTertiary, fontFamily = FontFamily.Monospace, fontSize = theme.scaledSp(10.5f))
            }
        },
        text = {
            OutlinedTextField(
                value = content,
                onValueChange = { content = it },
                placeholder = { Text("Write a note, test observation, or reminder...") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = theme.textPrimary,
                    unfocusedTextColor = theme.textPrimary,
                    focusedBorderColor = theme.accent,
                    unfocusedBorderColor = theme.border
                )
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = theme.textSecondary) } },
        confirmButton = {
            TextButton(onClick = { onSave(content); onDismiss() }) {
                Text("Save Note", color = theme.accent, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
fun DevConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String = "Confirm",
    isDestructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalMetaTheme.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = theme.cardContainerColor(),
        title = { Text(title, color = theme.textPrimary, fontWeight = FontWeight.Bold) },
        text = { Text(message, color = theme.textSecondary, fontSize = theme.scaledSp(12.5f)) },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = theme.textSecondary) } },
        confirmButton = {
            TextButton(onClick = { onConfirm(); onDismiss() }) {
                Text(
                    confirmLabel,
                    color = if (isDestructive) theme.errorColor else theme.accent,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    )
}
