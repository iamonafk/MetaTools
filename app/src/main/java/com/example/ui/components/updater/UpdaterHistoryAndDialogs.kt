package com.example.ui.components.updater

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MappingUpdaterBackupEngine
import com.example.data.MappingUpdaterCompareEngine
import com.example.model.AppScreenTarget
import com.example.model.FontSlot
import com.example.model.StudioCategoryDiffStat
import com.example.model.StudioConfigDraft
import com.example.model.StudioErrorState
import com.example.model.StudioHistoryKind
import com.example.model.StudioNamedSession
import com.example.model.StudioTypedValue
import com.example.model.StudioValueType
import com.example.ui.theme.LocalMetaTheme
import com.example.ui.theme.ScreenThemeScope
import com.example.viewmodel.MappingUpdaterUiState

// -----------------------------------------------------------------------------
// History, Named Sessions, Change Log & Performance Benchmark Tab
// -----------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.updaterHistoryItems(
    state: MappingUpdaterUiState,
    onSetAutoSave: (Boolean) -> Unit,
    onOpenSaveSessionDialog: () -> Unit,
    onRestoreSession: (StudioNamedSession) -> Unit,
    onRequestRenameSession: (StudioNamedSession) -> Unit,
    onDuplicateSession: (String) -> Unit,
    onDeleteSession: (String) -> Unit,
    onSetHistoryFilter: (StudioHistoryKind?) -> Unit,
    onClearHistory: () -> Unit,
    onClearChangeLog: () -> Unit,
    onRunBenchmark: (Int) -> Unit
) {
    // Named Sessions & Auto-Save
    item(key = "hist_sessions") {
        val theme = LocalMetaTheme.current
        StudioCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Saved Sessions (${state.namedSessions.size})", style = theme.textStyle(FontSlot.HEADING, 14f, FontWeight.Bold))
                StudioSecondaryButton("Save Session", onOpenSaveSessionDialog, icon = Icons.Outlined.Save, modifier = Modifier.testTag("studio_save_session_btn"))
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Auto-save recovery drafts", style = theme.textStyle(FontSlot.BODY, 12.5f))
                Switch(checked = state.autoSaveEnabled, onCheckedChange = onSetAutoSave, colors = theme.switchColors())
            }
            if (state.namedSessions.isEmpty()) {
                Text("Save a snapshot of your baseline, target mapping, backup overlay, and selections to resume anytime.", style = theme.textStyle(FontSlot.BODY, 11.5f, color = theme.textSecondary))
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.namedSessions.forEach { sess ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(theme.surface)
                                .border(0.75.dp, theme.border, RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(sess.name, style = theme.textStyle(FontSlot.HEADING, 12.5f, FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${sess.summaryText} • ${formatShortTimestamp(sess.updatedAt)}", style = theme.textStyle(FontSlot.BODY, 11f, color = theme.textSecondary))
                                }
                                IconButton(onClick = { onRestoreSession(sess) }, modifier = Modifier.size(36.dp)) {
                                    Icon(Icons.Outlined.Restore, contentDescription = "Restore session ${sess.name}", tint = theme.accent, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onRequestRenameSession(sess) }, modifier = Modifier.size(36.dp)) {
                                    Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = "Rename session", tint = theme.iconTint, modifier = Modifier.size(17.dp))
                                }
                                IconButton(onClick = { onDuplicateSession(sess.id) }, modifier = Modifier.size(36.dp)) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Duplicate session", tint = theme.iconTint, modifier = Modifier.size(16.dp))
                                }
                                IconButton(onClick = { onDeleteSession(sess.id) }, modifier = Modifier.size(36.dp)) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Delete session", tint = theme.errorColor, modifier = Modifier.size(17.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Activity History
    item(key = "hist_activity") {
        val theme = LocalMetaTheme.current
        val filtered = if (state.historyFilter == null) state.historyEntries
        else state.historyEntries.filter { it.kind == state.historyFilter }
        StudioCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Activity History (${filtered.size})", style = theme.textStyle(FontSlot.HEADING, 14f, FontWeight.Bold))
                if (state.historyEntries.isNotEmpty()) {
                    TextButton(onClick = onClearHistory) {
                        Text("Clear", style = theme.textStyle(FontSlot.BODY, 11.5f, color = theme.errorColor))
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StudioFilterChip("All", state.historyFilter == null, { onSetHistoryFilter(null) })
                StudioHistoryKind.entries.forEach { k ->
                    StudioFilterChip(k.label, state.historyFilter == k, { onSetHistoryFilter(k) })
                }
            }
            if (filtered.isEmpty()) {
                Text("No recorded activity for this category yet.", style = theme.textStyle(FontSlot.BODY, 11.5f, color = theme.textSecondary))
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    filtered.take(25).forEach { h ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(theme.surface).padding(8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(h.title, style = theme.textStyle(FontSlot.BODY, 12f, FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(h.detail, style = theme.textStyle(FontSlot.BODY, 11f, color = theme.textSecondary))
                            }
                            Text(formatShortTimestamp(h.timestamp), style = theme.textStyle(FontSlot.BODY, 10f, color = theme.textTertiary))
                        }
                    }
                }
            }
        }
    }

    // Change Log
    if (state.changeLogEntries.isNotEmpty()) {
        item(key = "hist_changelog") {
            val theme = LocalMetaTheme.current
            StudioCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Edit Change Log (${state.changeLogEntries.size})", style = theme.textStyle(FontSlot.HEADING, 13.5f, FontWeight.Bold))
                    TextButton(onClick = onClearChangeLog) {
                        Text("Clear", style = theme.textStyle(FontSlot.BODY, 11f, color = theme.textTertiary))
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    state.changeLogEntries.take(20).forEach { entry ->
                        Text(
                            text = "[${formatShortTimestamp(entry.timestamp)}] ${entry.category}: ${entry.summary}",
                            style = theme.textStyle(FontSlot.FLAG_CODE, 10.5f, color = theme.textSecondary)
                        )
                    }
                }
            }
        }
    }

    // Performance & Scale Benchmark (Category 20)
    item(key = "hist_benchmark") {
        val theme = LocalMetaTheme.current
        StudioCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Outlined.Speed, contentDescription = null, tint = theme.accent, modifier = Modifier.size(19.dp))
                Text("Performance Benchmark", style = theme.textStyle(FontSlot.HEADING, 14f, FontWeight.Bold))
            }
            Text(
                "Run a synthetic on-device benchmark (cancellable) to verify streaming parse, indexed comparison, backup match, and export speed.",
                style = theme.textStyle(FontSlot.BODY, 11.5f, color = theme.textSecondary)
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(500, 5_000, 10_000, 20_000).forEach { count ->
                    StudioSecondaryButton("$count flags", { onRunBenchmark(count) }, enabled = !state.isBusy)
                }
            }
            state.lastBenchmark?.let { b ->
                HorizontalDivider(color = theme.divider)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioMetricTile("Parse", "${b.parseMs} ms", theme.infoColor, Modifier.weight(1f))
                    StudioMetricTile("Compare", "${b.compareMs} ms", theme.successColor, Modifier.weight(1f))
                    StudioMetricTile("Match", "${b.backupMatchMs} ms", theme.updatedColor, Modifier.weight(1f))
                    StudioMetricTile("Export", "${b.exportMs} ms", theme.accent, Modifier.weight(1f))
                }
                Text(
                    "Dataset: ${b.flagCount} universal flags / ${b.subFlagCount} sub-flags • Heap delta: ${b.peakDeltaKb} KB",
                    style = theme.textStyle(FontSlot.BODY, 11f, color = theme.textSecondary)
                )
            }
        }
    }
}

// -----------------------------------------------------------------------------
// Theme-Scoped Dialogs (ScreenThemeScope(AppScreenTarget.DIALOGS))
// -----------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TypedValueEditorDialog(
    title: String,
    subtitle: String,
    initialValue: StudioTypedValue,
    allowRawJson: Boolean,
    onDismiss: () -> Unit,
    onSave: (StudioTypedValue) -> Unit
) {
    ScreenThemeScope(AppScreenTarget.DIALOGS) {
        val theme = LocalMetaTheme.current
        val selectableTypes = remember(allowRawJson) {
            buildList {
                add(StudioValueType.BOOLEAN)
                add(StudioValueType.INTEGER)
                add(StudioValueType.DECIMAL)
                add(StudioValueType.STRING)
                add(StudioValueType.EMPTY_STRING)
                add(StudioValueType.NULL)
                if (allowRawJson) add(StudioValueType.RAW_JSON)
            }
        }
        var selectedType by remember {
            mutableStateOf(
                if (initialValue.type == StudioValueType.UNCONFIGURED) StudioValueType.BOOLEAN
                else initialValue.type
            )
        }
        var textInput by remember {
            mutableStateOf(
                when (initialValue.type) {
                    StudioValueType.UNCONFIGURED -> "true"
                    StudioValueType.BOOLEAN -> (initialValue.boolValue == true).toString()
                    StudioValueType.EMPTY_STRING -> ""
                    StudioValueType.NULL -> "null"
                    else -> initialValue.rawText
                }
            )
        }
        val (validated, error) = remember(selectedType, textInput) {
            MappingUpdaterBackupEngine.validateTypedInput(selectedType, textInput)
        }

        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = theme.dialog,
            shape = RoundedCornerShape(theme.dialogRadius),
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = theme.textStyle(FontSlot.DIALOG, 16f, FontWeight.Bold))
                    Text(subtitle, style = theme.textStyle(FontSlot.BODY, 11.5f, color = theme.textSecondary))
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        selectableTypes.forEach { t ->
                            StudioFilterChip(
                                label = t.label,
                                selected = selectedType == t,
                                onClick = {
                                    selectedType = t
                                    when (t) {
                                        StudioValueType.BOOLEAN -> if (textInput != "true" && textInput != "false") textInput = "true"
                                        StudioValueType.EMPTY_STRING -> textInput = ""
                                        StudioValueType.NULL -> textInput = "null"
                                        else -> Unit
                                    }
                                }
                            )
                        }
                    }
                    when (selectedType) {
                        StudioValueType.BOOLEAN -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StudioFilterChip("true (Enabled)", textInput == "true", { textInput = "true" }, accentOverride = theme.successColor)
                                StudioFilterChip("false (Disabled)", textInput == "false", { textInput = "false" }, accentOverride = theme.errorColor)
                            }
                        }
                        StudioValueType.EMPTY_STRING -> {
                            Text("Will write an explicit empty string (\"\").", style = theme.textStyle(FontSlot.BODY, 12f, color = theme.textSecondary))
                        }
                        StudioValueType.NULL -> {
                            Text("Will write an explicit null token.", style = theme.textStyle(FontSlot.BODY, 12f, color = theme.textSecondary))
                        }
                        else -> {
                            OutlinedTextField(
                                value = textInput,
                                onValueChange = { textInput = it },
                                label = { Text("${selectedType.label} value") },
                                isError = error != null,
                                supportingText = error?.let { msg -> { Text(msg, color = theme.errorColor) } },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = when (selectedType) {
                                        StudioValueType.INTEGER -> KeyboardType.Number
                                        StudioValueType.DECIMAL -> KeyboardType.Decimal
                                        else -> KeyboardType.Text
                                    }
                                ),
                                maxLines = if (selectedType == StudioValueType.RAW_JSON || selectedType == StudioValueType.STRING) 4 else 1,
                                colors = theme.outlinedFieldColors(),
                                modifier = Modifier.fillMaxWidth().testTag("studio_typed_value_input")
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { validated?.let { onSave(it) } },
                    enabled = validated != null,
                    modifier = Modifier.testTag("studio_typed_value_save_btn")
                ) {
                    Text("Save", style = theme.textStyle(FontSlot.BUTTON, 13f, FontWeight.Bold, color = if (validated != null) theme.accent else theme.textTertiary))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text("Cancel", style = theme.textStyle(FontSlot.BUTTON, 13f, color = theme.textSecondary))
                }
            }
        )
    }
}

@Composable
fun DirectTextImportDialog(
    title: String,
    defaultFileName: String,
    placeholder: String,
    onDismiss: () -> Unit,
    onImport: (String, String) -> Unit
) {
    ScreenThemeScope(AppScreenTarget.DIALOGS) {
        val theme = LocalMetaTheme.current
        var fileName by remember { mutableStateOf(defaultFileName) }
        var body by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = theme.dialog,
            shape = RoundedCornerShape(theme.dialogRadius),
            title = { Text(title, style = theme.textStyle(FontSlot.DIALOG, 16f, FontWeight.Bold)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = fileName,
                        onValueChange = { fileName = it },
                        label = { Text("Source Label / Filename") },
                        singleLine = true,
                        colors = theme.outlinedFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text("JSON or Mapping Entries") },
                        placeholder = { Text(placeholder) },
                        minLines = 6,
                        maxLines = 12,
                        colors = theme.outlinedFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("studio_direct_text_input")
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { onImport(body, fileName) },
                    enabled = body.isNotBlank(),
                    modifier = Modifier.testTag("studio_direct_text_import_btn")
                ) {
                    Text("Import", style = theme.textStyle(FontSlot.BUTTON, 13f, FontWeight.Bold, color = if (body.isNotBlank()) theme.accent else theme.textTertiary))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text("Cancel", style = theme.textStyle(FontSlot.BUTTON, 13f, color = theme.textSecondary))
                }
            }
        )
    }
}

@Composable
fun CategoryMultiSelectDialog(
    categories: List<StudioCategoryDiffStat>,
    selectedCategories: Set<String>,
    onDismiss: () -> Unit,
    onApplyFilter: (Set<String>) -> Unit,
    onSelectAllFlagsInCategory: (String, Boolean) -> Unit
) {
    ScreenThemeScope(AppScreenTarget.DIALOGS) {
        val theme = LocalMetaTheme.current
        var query by remember { mutableStateOf("") }
        var working by remember { mutableStateOf(selectedCategories) }
        val filtered = remember(categories, query) {
            MappingUpdaterCompareEngine.filterCategoryList(categories, query)
        }

        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = theme.dialog,
            shape = RoundedCornerShape(theme.dialogRadius),
            title = { Text("Filter by Category (${working.size})", style = theme.textStyle(FontSlot.DIALOG, 16f, FontWeight.Bold)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search categories ('reels' matches Reels App & Clips)…") },
                        singleLine = true,
                        colors = theme.outlinedFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 340.dp)) {
                        items(filtered, key = { it.category }) { stat ->
                            val checked = stat.category in working
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        working = if (checked) working - stat.category else working + stat.category
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { working = if (checked) working - stat.category else working + stat.category },
                                    colors = theme.checkboxColors()
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(stat.category, style = theme.textStyle(FontSlot.BODY, 12.5f, FontWeight.SemiBold))
                                    Text(
                                        "+${stat.newUniversalCount} new • ~${stat.updatedUniversalCount} upd • ${stat.targetUniversalCount} total",
                                        style = theme.textStyle(FontSlot.BODY, 10.5f, color = theme.textSecondary)
                                    )
                                }
                                TextButton(onClick = { onSelectAllFlagsInCategory(stat.category, true) }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                                    Text("+Sel", style = theme.textStyle(FontSlot.BODY, 10.5f, color = theme.accent))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { onApplyFilter(working); onDismiss() }) {
                    Text("Apply", style = theme.textStyle(FontSlot.BUTTON, 13f, FontWeight.Bold, color = theme.accent))
                }
            },
            dismissButton = {
                Row {
                    if (working.isNotEmpty()) {
                        TextButton(onClick = { working = emptySet() }) {
                            Text("Clear", style = theme.textStyle(FontSlot.BUTTON, 12f, color = theme.warningColor))
                        }
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", style = theme.textStyle(FontSlot.BUTTON, 13f, color = theme.textSecondary))
                    }
                }
            }
        )
    }
}

@Composable
fun CodeRangeSelectDialog(
    onDismiss: () -> Unit,
    onSelectRange: (Long, Long) -> Unit
) {
    ScreenThemeScope(AppScreenTarget.DIALOGS) {
        val theme = LocalMetaTheme.current
        var startText by remember { mutableStateOf("") }
        var endText by remember { mutableStateOf("") }
        val startVal = startText.trim().toLongOrNull()
        val endVal = endText.trim().toLongOrNull()

        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = theme.dialog,
            shape = RoundedCornerShape(theme.dialogRadius),
            title = { Text("Select by Numeric Code Range", style = theme.textStyle(FontSlot.DIALOG, 16f, FontWeight.Bold)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startText,
                        onValueChange = { startText = it.filter(Char::isDigit) },
                        label = { Text("Start Universal Code") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = theme.outlinedFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = endText,
                        onValueChange = { endText = it.filter(Char::isDigit) },
                        label = { Text("End Universal Code") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = theme.outlinedFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { if (startVal != null && endVal != null) { onSelectRange(startVal, endVal); onDismiss() } },
                    enabled = startVal != null && endVal != null
                ) {
                    Text("Select Flags", style = theme.textStyle(FontSlot.BUTTON, 13f, FontWeight.Bold, color = theme.accent))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text("Cancel", style = theme.textStyle(FontSlot.BUTTON, 13f, color = theme.textSecondary))
                }
            }
        )
    }
}

@Composable
fun TextPromptDialog(
    title: String,
    label: String,
    initialText: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    ScreenThemeScope(AppScreenTarget.DIALOGS) {
        val theme = LocalMetaTheme.current
        var text by remember { mutableStateOf(initialText) }
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = theme.dialog,
            shape = RoundedCornerShape(theme.dialogRadius),
            title = { Text(title, style = theme.textStyle(FontSlot.DIALOG, 16f, FontWeight.Bold)) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(label) },
                    singleLine = true,
                    colors = theme.outlinedFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = { onConfirm(text); onDismiss() }, enabled = text.isNotBlank()) {
                    Text(confirmLabel, style = theme.textStyle(FontSlot.BUTTON, 13f, FontWeight.Bold, color = theme.accent))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text("Cancel", style = theme.textStyle(FontSlot.BUTTON, 13f, color = theme.textSecondary))
                }
            }
        )
    }
}

@Composable
fun ConfigDraftsDialog(
    drafts: List<StudioConfigDraft>,
    onDismiss: () -> Unit,
    onApply: (StudioConfigDraft) -> Unit,
    onDelete: (String) -> Unit
) {
    ScreenThemeScope(AppScreenTarget.DIALOGS) {
        val theme = LocalMetaTheme.current
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = theme.dialog,
            shape = RoundedCornerShape(theme.dialogRadius),
            title = { Text("Configuration Drafts", style = theme.textStyle(FontSlot.DIALOG, 16f, FontWeight.Bold)) },
            text = {
                if (drafts.isEmpty()) {
                    Text("No saved drafts yet. Configure values and tap Save Draft to reuse them later.", style = theme.textStyle(FontSlot.BODY, 12f, color = theme.textSecondary))
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(drafts, key = { it.id }) { d ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(theme.surface).padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(d.name, style = theme.textStyle(FontSlot.BODY, 12.5f, FontWeight.SemiBold))
                                    Text("${d.entryCount} values • ${formatShortTimestamp(d.savedAt)}", style = theme.textStyle(FontSlot.BODY, 10.5f, color = theme.textSecondary))
                                }
                                TextButton(onClick = { onApply(d); onDismiss() }) {
                                    Text("Apply", style = theme.textStyle(FontSlot.BUTTON, 11.5f, color = theme.accent))
                                }
                                IconButton(onClick = { onDelete(d.id) }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Delete draft", tint = theme.errorColor, modifier = Modifier.size(17.dp))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismiss) {
                    Text("Close", style = theme.textStyle(FontSlot.BUTTON, 13f, color = theme.textSecondary))
                }
            }
        )
    }
}

@Composable
fun StudioErrorDialog(
    error: StudioErrorState,
    onDismiss: () -> Unit
) {
    ScreenThemeScope(AppScreenTarget.DIALOGS) {
        val theme = LocalMetaTheme.current
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = theme.dialog,
            shape = RoundedCornerShape(theme.dialogRadius),
            title = { Text(error.title, style = theme.textStyle(FontSlot.DIALOG, 16f, FontWeight.Bold, color = theme.errorColor)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(error.detail, style = theme.textStyle(FontSlot.BODY, 12.5f))
                    if (error.line != null || error.column != null) {
                        Text(
                            text = "Location: Line ${error.line ?: "?"}, Column ${error.column ?: "?"}",
                            style = theme.textStyle(FontSlot.FLAG_CODE, 11.5f, color = theme.warningColor)
                        )
                    }
                    Text(error.recoveryHint, style = theme.textStyle(FontSlot.BODY, 11.5f, color = theme.textSecondary))
                }
            },
            confirmButton = {
                TextButton(onClick = onDismiss) {
                    Text("Dismiss", style = theme.textStyle(FontSlot.BUTTON, 13f, FontWeight.Bold, color = theme.accent))
                }
            }
        )
    }
}
