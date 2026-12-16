package com.example.ui.components.flags

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.FlagsStudioEngine
import com.example.data.FlagsStudioStorage
import com.example.model.*
import com.example.ui.theme.LocalMetaTheme
import com.example.ui.theme.ScreenThemeScope

@Composable
fun FlagsBulkConfirmDialog(
    preview: FlagsBulkPreview,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        ScreenThemeScope(AppScreenTarget.DIALOGS) {
            val theme = LocalMetaTheme.current
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(theme.dialogRadius))
                    .background(theme.dialog)
                    .border(1.dp, theme.border, RoundedCornerShape(theme.dialogRadius))
                    .padding(16.dp)
                    .testTag("bulk_confirm_dialog")
            ) {
                Text(
                    text = preview.title,
                    color = theme.textPrimary,
                    fontFamily = theme.fontHeading,
                    fontSize = theme.scaledSp(16f),
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Target Universal Flags: ${preview.targetUniversalCount} • Sub-Flags: ${preview.targetSubFlagCount}",
                    color = theme.textSecondary,
                    fontSize = theme.scaledSp(12.5f)
                )
                Text(
                    text = "Compatible Changes: ${preview.compatibleSubCount} • Skipped Non-Compatible: ${preview.skippedNonBooleanCount}",
                    color = theme.accent,
                    fontSize = theme.scaledSp(12.5f),
                    fontWeight = FontWeight.SemiBold
                )
                if (preview.sampleNames.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Sample affected: ${preview.sampleNames.joinToString(", ")}",
                        color = theme.textTertiary,
                        fontSize = theme.scaledSp(11f)
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cancel", color = theme.textPrimary)
                    }
                    Button(
                        onClick = onConfirm,
                        colors = theme.primaryButtonColors(),
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bulk_confirm_execute_btn")
                    ) {
                        Text("Confirm (${preview.compatibleSubCount})", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun FlagsBulkResultBanner(
    report: FlagsBulkOperationReport,
    onRollback: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(theme.accentContainer)
            .border(1.dp, theme.accentBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp)
            .testTag("bulk_result_banner"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${report.title} Complete",
                color = theme.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = theme.scaledSp(12f)
            )
            Text(
                text = "Updated ${report.affectedUniversalCount} flag(s), ${report.affectedSubFlagCount} param(s) • Skipped ${report.skippedCount}",
                color = theme.textSecondary,
                fontSize = theme.scaledSp(11f)
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (report.transactionId != null) {
                TextButton(
                    onClick = onRollback,
                    modifier = Modifier.testTag("bulk_rollback_btn")
                ) {
                    Text("Rollback", color = theme.warningColor, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(11.5f))
                }
            }
            IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Default.Close, contentDescription = "Dismiss report", tint = theme.textSecondary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
fun FlagsPresetsDialog(
    presets: List<FlagsFilterPreset>,
    recentPresetIds: List<String>,
    onApplyPreset: (FlagsFilterPreset) -> Unit,
    onSaveCurrentAsPreset: (String) -> Unit,
    onToggleFavoritePreset: (String) -> Unit,
    onDuplicatePreset: (FlagsFilterPreset) -> Unit,
    onRenamePreset: (String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onSharePresetJson: (String) -> Unit,
    onImportPresetJson: (String) -> Boolean,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ScreenThemeScope(AppScreenTarget.DIALOGS) {
            val theme = LocalMetaTheme.current
            var newPresetName by remember { mutableStateOf("") }
            var importJsonText by remember { mutableStateOf("") }
            var showImportBox by remember { mutableStateOf(false) }
            var renamingPresetId by remember { mutableStateOf<String?>(null) }
            var renameInput by remember { mutableStateOf("") }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(theme.background.copy(alpha = 0.72f))
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.86f)
                        .clip(RoundedCornerShape(theme.dialogRadius))
                        .background(theme.dialog)
                        .border(1.dp, theme.border, RoundedCornerShape(theme.dialogRadius))
                        .padding(14.dp)
                        .testTag("flags_presets_dialog")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Filter Presets (${presets.size})",
                            color = theme.textPrimary,
                            fontFamily = theme.fontHeading,
                            fontSize = theme.scaledSp(16f),
                            fontWeight = FontWeight.Bold
                        )
                        Row {
                            TextButton(onClick = { showImportBox = !showImportBox }) {
                                Text("Import JSON", color = theme.accent, fontSize = theme.scaledSp(11.5f))
                            }
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Default.Close, contentDescription = "Close presets", tint = theme.textPrimary)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newPresetName,
                            onValueChange = { newPresetName = it },
                            label = { Text("Save Current Filter As Preset") },
                            singleLine = true,
                            colors = theme.outlinedFieldColors(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("new_preset_name_input")
                        )
                        Button(
                            onClick = {
                                onSaveCurrentAsPreset(newPresetName)
                                newPresetName = ""
                            },
                            enabled = newPresetName.isNotBlank(),
                            colors = theme.primaryButtonColors(),
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier.testTag("save_preset_btn")
                        ) {
                            Text("Save")
                        }
                    }

                    if (showImportBox) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = importJsonText,
                                onValueChange = { importJsonText = it },
                                label = { Text("Paste Preset JSON") },
                                singleLine = true,
                                colors = theme.outlinedFieldColors(),
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    if (onImportPresetJson(importJsonText)) {
                                        importJsonText = ""
                                        showImportBox = false
                                    }
                                },
                                colors = theme.primaryButtonColors()
                            ) {
                                Text("Add")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val sortedPresets = presets.sortedByDescending {
                            (if (it.isFavorite) 2 else 0) + (if (recentPresetIds.contains(it.id)) 1 else 0)
                        }
                        items(sortedPresets, key = { it.id }) { preset ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(theme.card)
                                    .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                                    .clickable {
                                        if (renamingPresetId != preset.id) {
                                            onApplyPreset(preset)
                                            onDismiss()
                                        }
                                    }
                                    .padding(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = preset.name,
                                                color = theme.textPrimary,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = theme.scaledSp(13f)
                                            )
                                            if (preset.isBuiltIn) {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                StatusPill(text = "Built-in", color = theme.infoColor)
                                            }
                                        }
                                        Text(
                                            text = "Filter: ${preset.filterMode.label} • Scope: ${preset.searchScope.label} • Sort: ${preset.sortMode.label}",
                                            color = theme.textSecondary,
                                            fontSize = theme.scaledSp(11f)
                                        )
                                    }
                                    Row {
                                        IconButton(onClick = { onToggleFavoritePreset(preset.id) }, modifier = Modifier.size(30.dp)) {
                                            Icon(
                                                imageVector = if (preset.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                                                contentDescription = "Favorite preset",
                                                tint = if (preset.isFavorite) theme.warningColor else theme.textTertiary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        IconButton(onClick = { onDuplicatePreset(preset) }, modifier = Modifier.size(30.dp)) {
                                            Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate preset", tint = theme.textSecondary, modifier = Modifier.size(15.dp))
                                        }
                                        if (!preset.isBuiltIn) {
                                            IconButton(
                                                onClick = {
                                                    if (renamingPresetId == preset.id) {
                                                        renamingPresetId = null
                                                    } else {
                                                        renamingPresetId = preset.id
                                                        renameInput = preset.name
                                                    }
                                                },
                                                modifier = Modifier
                                                    .size(30.dp)
                                                    .testTag("rename_preset_btn_${preset.id}")
                                            ) {
                                                Icon(Icons.Default.Edit, contentDescription = "Rename preset", tint = theme.textSecondary, modifier = Modifier.size(15.dp))
                                            }
                                        }
                                        IconButton(
                                            onClick = { onSharePresetJson(FlagsStudioStorage.exportFilterPresetJson(preset)) },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(Icons.Default.Share, contentDescription = "Export preset JSON", tint = theme.accent, modifier = Modifier.size(15.dp))
                                        }
                                        if (!preset.isBuiltIn) {
                                            IconButton(onClick = { onDeletePreset(preset.id) }, modifier = Modifier.size(30.dp)) {
                                                Icon(Icons.Default.Delete, contentDescription = "Delete preset", tint = theme.errorColor, modifier = Modifier.size(15.dp))
                                            }
                                        }
                                    }
                                }
                                if (renamingPresetId == preset.id) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        OutlinedTextField(
                                            value = renameInput,
                                            onValueChange = { renameInput = it },
                                            label = { Text("New Name") },
                                            singleLine = true,
                                            colors = theme.outlinedFieldColors(),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("rename_preset_input")
                                        )
                                        Button(
                                            onClick = {
                                                onRenamePreset(preset.id, renameInput)
                                                renamingPresetId = null
                                            },
                                            enabled = renameInput.isNotBlank(),
                                            colors = theme.primaryButtonColors(),
                                            shape = RoundedCornerShape(theme.buttonRadius),
                                            modifier = Modifier.testTag("save_rename_preset_btn")
                                        ) {
                                            Text("Save")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FlagsSelectionGroupsAndRangeDialog(
    selectedCount: Int,
    groups: List<FlagsSelectionGroup>,
    onSelectAll: () -> Unit,
    onSelectVisible: () -> Unit,
    onSelectFavorites: () -> Unit,
    onSelectModified: () -> Unit,
    onSelectNew: () -> Unit,
    onInvertSelection: () -> Unit,
    onDeselectAll: () -> Unit,
    onSelectByStableIdRange: (Long, Long) -> Unit,
    onSelectByIndexRange: (Int, Int) -> Unit,
    onSaveGroup: (String) -> Unit,
    onRestoreGroup: (FlagsSelectionGroup) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ScreenThemeScope(AppScreenTarget.DIALOGS) {
            val theme = LocalMetaTheme.current
            var startRange by remember { mutableStateOf("") }
            var endRange by remember { mutableStateOf("") }
            var groupName by remember { mutableStateOf("") }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(theme.background.copy(alpha = 0.72f))
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.86f)
                        .clip(RoundedCornerShape(theme.dialogRadius))
                        .background(theme.dialog)
                        .border(1.dp, theme.border, RoundedCornerShape(theme.dialogRadius))
                        .padding(14.dp)
                        .verticalScroll(rememberScrollState())
                        .testTag("selection_groups_dialog")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Selection & Groups ($selectedCount selected)",
                            color = theme.textPrimary,
                            fontFamily = theme.fontHeading,
                            fontSize = theme.scaledSp(15.5f),
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close selection tools", tint = theme.textPrimary)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        QuickStudioChip("Select All", theme.accent, onSelectAll, "sel_all")
                        QuickStudioChip("Select Visible", theme.accent, onSelectVisible, "sel_visible")
                        QuickStudioChip("Select Favorites", theme.warningColor, onSelectFavorites, "sel_favs")
                        QuickStudioChip("Select Modified", theme.updatedColor, onSelectModified, "sel_mod")
                        QuickStudioChip("Select New", theme.successColor, onSelectNew, "sel_new")
                        QuickStudioChip("Invert", theme.infoColor, onInvertSelection, "sel_invert")
                        QuickStudioChip("Clear", theme.errorColor, onDeselectAll, "sel_clear")
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Range Selector (Stable ID or 1-Based Index)", color = theme.textSecondary, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(12f))
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = startRange,
                            onValueChange = { startRange = it },
                            label = { Text("Start") },
                            singleLine = true,
                            colors = theme.outlinedFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = endRange,
                            onValueChange = { endRange = it },
                            label = { Text("End") },
                            singleLine = true,
                            colors = theme.outlinedFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                val s = startRange.trim().toLongOrNull() ?: 0L
                                val e = endRange.trim().toLongOrNull() ?: Long.MAX_VALUE
                                onSelectByStableIdRange(s, e)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("By Stable ID", color = theme.accent, fontSize = theme.scaledSp(11.5f))
                        }
                        OutlinedButton(
                            onClick = {
                                val s = startRange.trim().toIntOrNull() ?: 1
                                val e = endRange.trim().toIntOrNull() ?: 100
                                onSelectByIndexRange(s, e)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("By Flag # Range", color = theme.accent, fontSize = theme.scaledSp(11.5f))
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Saved Selection Groups (${groups.size})", color = theme.textSecondary, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(12f))
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = groupName,
                            onValueChange = { groupName = it },
                            label = { Text("New Group Name") },
                            singleLine = true,
                            colors = theme.outlinedFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                onSaveGroup(groupName)
                                groupName = ""
                            },
                            enabled = groupName.isNotBlank() && selectedCount > 0,
                            colors = theme.primaryButtonColors()
                        ) {
                            Text("Save")
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    groups.forEach { grp ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(theme.card)
                                .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                                .clickable {
                                    onRestoreGroup(grp)
                                    onDismiss()
                                }
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(grp.name, color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(12.5f))
                                Text(
                                    "${grp.universalCodes.size} Universal • ${grp.subFlagKeys.size} Sub-Flags",
                                    color = theme.textSecondary,
                                    fontSize = theme.scaledSp(11f)
                                )
                            }
                            IconButton(onClick = { onDeleteGroup(grp.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete group", tint = theme.errorColor, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FlagsBulkEditValueDialog(
    selectedUniversalCount: Int,
    selectedSubCount: Int,
    onApply: (StudioParamDataType, String) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        ScreenThemeScope(AppScreenTarget.DIALOGS) {
            val theme = LocalMetaTheme.current
            val editableTypes = remember {
                listOf(
                    StudioParamDataType.BOOLEAN,
                    StudioParamDataType.INTEGER,
                    StudioParamDataType.LONG,
                    StudioParamDataType.FLOAT,
                    StudioParamDataType.DOUBLE,
                    StudioParamDataType.STRING,
                    StudioParamDataType.JSON,
                    StudioParamDataType.NULL
                )
            }
            var selectedType by remember { mutableStateOf(StudioParamDataType.STRING) }
            var rawInput by remember { mutableStateOf("") }
            var errorText by remember { mutableStateOf<String?>(null) }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(theme.dialogRadius))
                    .background(theme.dialog)
                    .border(1.dp, theme.border, RoundedCornerShape(theme.dialogRadius))
                    .padding(16.dp)
                    .testTag("bulk_edit_value_dialog")
            ) {
                Text(
                    text = "Bulk Edit Compatible Values",
                    color = theme.textPrimary,
                    fontFamily = theme.fontHeading,
                    fontSize = theme.scaledSp(16f),
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Targets $selectedUniversalCount Universal / $selectedSubCount Sub-Flags (incompatible types skipped safely).",
                    color = theme.textSecondary,
                    fontSize = theme.scaledSp(11.5f)
                )

                Spacer(modifier = Modifier.height(10.dp))
                Text("Target Type", color = theme.textSecondary, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(11.5f))
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    editableTypes.forEach { t ->
                        QuickStudioChip(
                            label = t.label,
                            color = if (selectedType == t) theme.accent else theme.textSecondary,
                            onClick = {
                                selectedType = t
                                errorText = null
                                if (t == StudioParamDataType.BOOLEAN && rawInput !in listOf("true", "false")) {
                                    rawInput = "true"
                                } else if (t == StudioParamDataType.NULL) {
                                    rawInput = "null"
                                }
                            },
                            testTag = "bulk_type_${t.name}"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                if (selectedType == StudioParamDataType.BOOLEAN) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QuickStudioChip("true", if (rawInput.equals("true", true)) theme.successColor else theme.textSecondary, { rawInput = "true"; errorText = null }, "bulk_bool_true")
                        QuickStudioChip("false", if (rawInput.equals("false", true)) theme.errorColor else theme.textSecondary, { rawInput = "false"; errorText = null }, "bulk_bool_false")
                    }
                } else if (selectedType != StudioParamDataType.NULL) {
                    OutlinedTextField(
                        value = rawInput,
                        onValueChange = {
                            rawInput = it
                            errorText = null
                        },
                        label = { Text("New ${selectedType.label} Value") },
                        singleLine = selectedType != StudioParamDataType.JSON && selectedType != StudioParamDataType.STRING,
                        maxLines = 4,
                        isError = errorText != null,
                        colors = theme.outlinedFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bulk_edit_value_input")
                    )
                }

                if (errorText != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = errorText!!, color = theme.errorColor, fontSize = theme.scaledSp(11.5f))
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cancel", color = theme.textPrimary)
                    }
                    Button(
                        onClick = {
                            val (_, err) = FlagsStudioEngine.validateTypedInput(selectedType, rawInput)
                            if (err != null) {
                                errorText = err
                            } else {
                                onApply(selectedType, rawInput)
                                onDismiss()
                            }
                        },
                        colors = theme.primaryButtonColors(),
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bulk_edit_apply_btn")
                    ) {
                        Text("Preview Apply", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun FlagsStudioPreferencesDialog(
    preferences: FlagsStudioPreferences,
    onUpdatePreferences: ((FlagsStudioPreferences) -> FlagsStudioPreferences) -> Unit,
    onLoadLastDraft: (() -> Unit)? = null,
    onRestoreOriginal: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ScreenThemeScope(AppScreenTarget.DIALOGS) {
            val theme = LocalMetaTheme.current
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(theme.background.copy(alpha = 0.72f))
                    .padding(14.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(theme.dialogRadius))
                        .background(theme.dialog)
                        .border(1.dp, theme.border, RoundedCornerShape(theme.dialogRadius))
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState())
                        .testTag("studio_preferences_dialog")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Flags Studio Preferences",
                            color = theme.textPrimary,
                            fontFamily = theme.fontHeading,
                            fontSize = theme.scaledSp(16f),
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close settings", tint = theme.textPrimary)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Card Density", color = theme.textSecondary, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(12f))
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FlagCardDensity.entries.forEach { d ->
                            QuickStudioChip(
                                label = d.label,
                                color = if (preferences.cardDensity == d) theme.accent else theme.textSecondary,
                                onClick = { onUpdatePreferences { it.copy(cardDensity = d) } },
                                testTag = "density_${d.name}"
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    PrefToggleRow("Show Metadata Badges", preferences.showMetadataBadges) { v ->
                        onUpdatePreferences { it.copy(showMetadataBadges = v) }
                    }
                    PrefToggleRow("Show Sub-Flag Parameter Codes", preferences.showSubFlagCodes) { v ->
                        onUpdatePreferences { it.copy(showSubFlagCodes = v) }
                    }
                    PrefToggleRow("Show Modification Timestamps", preferences.showTimestamps) { v ->
                        onUpdatePreferences { it.copy(showTimestamps = v) }
                    }
                    PrefToggleRow("Confirm Bulk Operations (Preview Dialog)", preferences.confirmBulkOperations) { v ->
                        onUpdatePreferences { it.copy(confirmBulkOperations = v) }
                    }
                    PrefToggleRow("Confirm Clear History", preferences.confirmClearHistory) { v ->
                        onUpdatePreferences { it.copy(confirmClearHistory = v) }
                    }
                    PrefToggleRow("Automatic Draft Autosave", preferences.autosaveEnabled) { v ->
                        onUpdatePreferences { it.copy(autosaveEnabled = v) }
                    }
                    PrefToggleRow("Block JSON Export on Validation Errors", preferences.blockExportOnValidationError) { v ->
                        onUpdatePreferences { it.copy(blockExportOnValidationError = v) }
                    }

                    if (onLoadLastDraft != null || onRestoreOriginal != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(color = theme.divider)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Configuration Recovery", color = theme.textSecondary, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(12f))
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            if (onLoadLastDraft != null) {
                                OutlinedButton(
                                    onClick = {
                                        onLoadLastDraft()
                                        onDismiss()
                                    },
                                    shape = RoundedCornerShape(theme.buttonRadius),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("prefs_load_draft_btn")
                                ) {
                                    Text("Load Last Draft", color = theme.accent, fontSize = theme.scaledSp(11.5f))
                                }
                            }
                            if (onRestoreOriginal != null) {
                                OutlinedButton(
                                    onClick = {
                                        onRestoreOriginal()
                                        onDismiss()
                                    },
                                    shape = RoundedCornerShape(theme.buttonRadius),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("prefs_restore_original_btn")
                                ) {
                                    Text("Restore Original", color = theme.warningColor, fontSize = theme.scaledSp(11.5f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrefToggleRow(label: String, checked: Boolean, onChanged: (Boolean) -> Unit) {
    val theme = LocalMetaTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, color = theme.textPrimary, fontSize = theme.scaledSp(12.5f), modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChanged, colors = theme.switchColors())
    }
}
