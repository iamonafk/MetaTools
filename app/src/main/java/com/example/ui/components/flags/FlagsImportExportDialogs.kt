package com.example.ui.components.flags

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.FlagsStudioEngine
import com.example.model.*
import com.example.ui.theme.LocalMetaTheme
import com.example.ui.theme.ScreenThemeScope

@Composable
fun FlagsImportMergeDialog(
    importPreview: FlagsImportPreviewResult?,
    canRollbackImport: Boolean,
    allCategories: List<String>,
    currentCategoryFilter: String?,
    onPickSafFile: () -> Unit,
    onLoadClipboard: () -> Unit,
    onParseRawJson: (String) -> Unit,
    onApplyMerge: (StudioImportMergeMode, StudioImportScope, String?, Boolean, Set<String>?) -> Unit,
    onRollbackLastImport: () -> Unit,
    onClearPreview: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ScreenThemeScope(AppScreenTarget.DIALOGS) {
            val theme = LocalMetaTheme.current
            var pastedJson by remember { mutableStateOf("") }
            var mergeMode by remember { mutableStateOf(StudioImportMergeMode.MERGE_COMPATIBLE) }
            var importScope by remember { mutableStateOf(StudioImportScope.ALL_ENTRIES) }
            var selectedCategory by remember(currentCategoryFilter) { mutableStateOf(currentCategoryFilter ?: allCategories.firstOrNull()) }
            var importFavorites by remember { mutableStateOf(true) }
            var selectedEntryKeys by remember(importPreview) {
                mutableStateOf(importPreview?.previewEntries?.map { it.compositeKey }?.toSet() ?: emptySet())
            }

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
                        .fillMaxHeight(0.9f)
                        .clip(RoundedCornerShape(theme.dialogRadius))
                        .background(theme.dialog)
                        .border(1.dp, theme.border, RoundedCornerShape(theme.dialogRadius))
                        .padding(14.dp)
                        .verticalScroll(rememberScrollState())
                        .testTag("flags_import_dialog")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Import & Merge Configuration",
                                color = theme.textPrimary,
                                fontFamily = theme.fontHeading,
                                fontSize = theme.scaledSp(16f),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Supports Flat JSON, iBackup, InstaAir, HushGram & _qe_overrides_",
                                color = theme.textSecondary,
                                fontSize = theme.scaledSp(11.5f)
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close import dialog", tint = theme.textPrimary)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Source Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onPickSafFile,
                            colors = theme.primaryButtonColors(),
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("import_pick_file_btn")
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Choose JSON File", fontSize = theme.scaledSp(12f))
                        }
                        OutlinedButton(
                            onClick = onLoadClipboard,
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("import_clipboard_btn")
                        ) {
                            Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp), tint = theme.accent)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("From Clipboard", color = theme.textPrimary, fontSize = theme.scaledSp(12f))
                        }
                    }

                    if (canRollbackImport) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onRollbackLastImport,
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("rollback_last_import_btn")
                        ) {
                            Icon(Icons.Default.Undo, contentDescription = null, tint = theme.warningColor, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Rollback Last Import", color = theme.warningColor, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (importPreview == null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = pastedJson,
                            onValueChange = { pastedJson = it },
                            label = { Text("Or Paste Raw JSON Backup / Override Content") },
                            minLines = 5,
                            maxLines = 9,
                            colors = theme.outlinedFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("import_paste_input")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = { onParseRawJson(pastedJson) },
                            enabled = pastedJson.isNotBlank(),
                            colors = theme.primaryButtonColors(),
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("import_preview_raw_btn")
                        ) {
                            Text("Inspect & Preview Pasted JSON", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(theme.card)
                                .border(1.dp, if (importPreview.isValid) theme.accent else theme.errorColor, RoundedCornerShape(10.dp))
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = importPreview.fileName,
                                    color = theme.textPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = theme.scaledSp(13.5f),
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                StatusPill(text = importPreview.detectedFormat.label, color = theme.accent)
                            }
                            if (!importPreview.isValid) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = importPreview.errorMessage ?: "Invalid configuration file",
                                    color = theme.errorColor,
                                    fontSize = theme.scaledSp(12f)
                                )
                            } else {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Universal Flags: ${importPreview.totalUniversalInFile} • Sub-Flags: ${importPreview.totalSubFlagsInFile} • Unmapped: ${importPreview.unmappedCount}",
                                    color = theme.textSecondary,
                                    fontSize = theme.scaledSp(11.5f)
                                )
                                Text(
                                    text = "Universals: +${importPreview.universalsToEnableCount} Enable / -${importPreview.universalsToDisableCount} Disable • Sub-Flags: +${importPreview.subsToEnableCount} Enable / -${importPreview.subsToDisableCount} Disable",
                                    color = theme.accent,
                                    fontSize = theme.scaledSp(11.5f),
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "New: ${importPreview.newEntriesCount} • Updated: ${importPreview.updatedEntriesCount} • Unchanged: ${importPreview.unchangedCount} • Conflicts: ${importPreview.conflictCount} • Duplicates: ${importPreview.duplicateCount}",
                                    color = theme.textSecondary,
                                    fontSize = theme.scaledSp(11f)
                                )
                                if (importPreview.hasQeOverrides) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    StatusPill(text = "_qe_overrides_ detected & preserved", color = theme.successColor)
                                }
                            }
                        }

                        if (importPreview.isValid) {
                            if (importPreview.conflicts.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Detected Conflicts (${importPreview.conflicts.size})",
                                    color = theme.warningColor,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = theme.scaledSp(12f)
                                )
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(theme.card)
                                        .padding(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    importPreview.conflicts.take(15).forEach { c ->
                                        Text(
                                            text = "[${c.kind.label}] ${c.universalName} • ${c.subName}: ${c.existingValueSummary} → ${c.importedValueSummary}",
                                            color = theme.textSecondary,
                                            fontSize = theme.scaledSp(11f)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Merge Mode",
                                color = theme.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = theme.scaledSp(12f)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StudioImportMergeMode.entries.forEach { m ->
                                    QuickStudioChip(
                                        label = m.label,
                                        color = if (mergeMode == m) theme.accent else theme.textSecondary,
                                        onClick = { mergeMode = m },
                                        testTag = "merge_mode_${m.name}"
                                    )
                                }
                            }
                            Text(
                                text = mergeMode.description,
                                color = theme.textTertiary,
                                fontSize = theme.scaledSp(11f)
                            )

                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Import Scope",
                                color = theme.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = theme.scaledSp(12f)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StudioImportScope.entries.forEach { sc ->
                                    QuickStudioChip(
                                        label = sc.label,
                                        color = if (importScope == sc) theme.accent else theme.textSecondary,
                                        onClick = { importScope = sc },
                                        testTag = "import_scope_${sc.name}"
                                    )
                                }
                            }

                            if (importPreview.importedFavorites.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = importFavorites,
                                        onCheckedChange = { importFavorites = it },
                                        colors = theme.checkboxColors()
                                    )
                                    Text(
                                        text = "Also import ${importPreview.importedFavorites.size} favorite(s)",
                                        color = theme.textPrimary,
                                        fontSize = theme.scaledSp(12f)
                                    )
                                }
                            }

                            if (importPreview.previewEntries.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Preview Entries (${selectedEntryKeys.size}/${importPreview.previewEntries.size} selected)",
                                        color = theme.textPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = theme.scaledSp(12f)
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        QuickStudioChip(
                                            label = "All",
                                            color = theme.successColor,
                                            onClick = { selectedEntryKeys = importPreview.previewEntries.map { it.compositeKey }.toSet() },
                                            testTag = "import_select_all_entries_btn"
                                        )
                                        QuickStudioChip(
                                            label = "None",
                                            color = theme.textSecondary,
                                            onClick = { selectedEntryKeys = emptySet() },
                                            testTag = "import_deselect_all_entries_btn"
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 210.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(theme.card)
                                        .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                                        .padding(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    items(
                                        items = importPreview.previewEntries.take(300),
                                        key = { it.compositeKey }
                                    ) { pe ->
                                        val isChecked = selectedEntryKeys.contains(pe.compositeKey)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Checkbox(
                                                checked = isChecked,
                                                onCheckedChange = { chk ->
                                                    selectedEntryKeys = if (chk) selectedEntryKeys + pe.compositeKey else selectedEntryKeys - pe.compositeKey
                                                },
                                                colors = theme.checkboxColors(),
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("import_entry_chk_${pe.universalCode}_${pe.subCode}")
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${pe.universalName} • ${pe.subName}",
                                                    color = theme.textPrimary,
                                                    fontSize = theme.scaledSp(11f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                val willEnable = pe.actionLabel == "ENABLE"
                                                val willDisable = pe.actionLabel == "DISABLE"
                                                Text(
                                                    text = "${pe.currentValue?.displayValue ?: "Unset"} → ${pe.importedValue.displayValue}",
                                                    color = if (willEnable) theme.successColor else theme.textSecondary,
                                                    fontFamily = theme.fontFlagCode,
                                                    fontSize = theme.scaledSp(10f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (pe.actionLabel == "ENABLE") {
                                                StatusPill(text = "BACKUP ON", color = theme.infoColor)
                                            } else if (pe.actionLabel == "DISABLE") {
                                                StatusPill(text = "OFF", color = theme.textSecondary)
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onClearPreview,
                                    shape = RoundedCornerShape(theme.buttonRadius),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Back", color = theme.textPrimary)
                                }
                                Button(
                                    onClick = {
                                        val passKeys = if (
                                            importPreview.previewEntries.isNotEmpty() &&
                                            selectedEntryKeys.size < importPreview.previewEntries.size
                                        ) selectedEntryKeys else null
                                        onApplyMerge(mergeMode, importScope, selectedCategory, importFavorites, passKeys)
                                    },
                                    enabled = importPreview.previewEntries.isEmpty() || selectedEntryKeys.isNotEmpty(),
                                    colors = theme.primaryButtonColors(),
                                    shape = RoundedCornerShape(theme.buttonRadius),
                                    modifier = Modifier
                                        .weight(1.4f)
                                        .testTag("confirm_apply_import_btn")
                                ) {
                                    Text("Apply Merge", fontWeight = FontWeight.Bold)
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(onClick = onClearPreview, modifier = Modifier.fillMaxWidth()) {
                                Text("Try Another File", color = theme.textPrimary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FlagsExportShareDialog(
    allCategories: List<String>,
    initialScope: FlagsExportScope,
    initialCategory: String?,
    blockOnValidationError: Boolean,
    validationReport: StudioValidationReport?,
    buildPayload: (FlagsExportScope, FlagsExportFormat, String?) -> Pair<String, Int>,
    onExportToSaf: (String, String, String) -> Unit,
    onShareFile: (String, String, String, String) -> Unit,
    onCopyText: (String, String) -> Unit,
    onRevalidate: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ScreenThemeScope(AppScreenTarget.DIALOGS) {
            val theme = LocalMetaTheme.current
            var scope by remember { mutableStateOf(initialScope) }
            var format by remember { mutableStateOf(FlagsExportFormat.JSON) }
            var selectedCat by remember { mutableStateOf(initialCategory ?: allCategories.firstOrNull()) }
            var fileName by remember(scope, format, selectedCat) {
                mutableStateOf(FlagsStudioEngine.suggestedExportFileName(scope, format, selectedCat))
            }

            val payloadPair = remember(scope, format, selectedCat) {
                buildPayload(scope, format, selectedCat)
            }
            val payloadText = payloadPair.first
            val flagCount = payloadPair.second
            val blockedByErrors = blockOnValidationError && (validationReport?.errorCount ?: 0) > 0 && format == FlagsExportFormat.JSON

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
                        .fillMaxHeight(0.9f)
                        .clip(RoundedCornerShape(theme.dialogRadius))
                        .background(theme.dialog)
                        .border(1.dp, theme.border, RoundedCornerShape(theme.dialogRadius))
                        .padding(14.dp)
                        .verticalScroll(rememberScrollState())
                        .testTag("flags_export_dialog")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Export & Share Flags",
                                color = theme.textPrimary,
                                fontFamily = theme.fontHeading,
                                fontSize = theme.scaledSp(16f),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Matched in scope: $flagCount Universal Flag(s)",
                                color = theme.accent,
                                fontSize = theme.scaledSp(12f),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close export dialog", tint = theme.textPrimary)
                        }
                    }

                    if (blockedByErrors) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(theme.errorContainer)
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Export gated: ${validationReport?.errorCount} validation error(s)",
                                color = theme.errorColor,
                                fontSize = theme.scaledSp(11.5f),
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onRevalidate) {
                                Text("Revalidate", color = theme.accent, fontSize = theme.scaledSp(11f))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Export Scope", color = theme.textSecondary, fontSize = theme.scaledSp(11.5f), fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FlagsExportScope.entries.forEach { sc ->
                            QuickStudioChip(
                                label = sc.label,
                                color = if (scope == sc) theme.accent else theme.textSecondary,
                                onClick = { scope = sc },
                                testTag = "export_scope_${sc.name}"
                            )
                        }
                    }

                    if (scope == FlagsExportScope.CATEGORY && allCategories.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            allCategories.forEach { cat ->
                                QuickStudioChip(
                                    label = cat,
                                    color = if (selectedCat == cat) theme.accent else theme.textSecondary,
                                    onClick = { selectedCat = cat },
                                    testTag = "export_cat_$cat"
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Format", color = theme.textSecondary, fontSize = theme.scaledSp(11.5f), fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FlagsExportFormat.entries.forEach { fmt ->
                            QuickStudioChip(
                                label = fmt.label,
                                color = if (format == fmt) theme.accent else theme.textSecondary,
                                onClick = { format = fmt },
                                testTag = "export_fmt_${fmt.name}"
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = fileName,
                        onValueChange = { fileName = it },
                        label = { Text("Export Filename") },
                        singleLine = true,
                        colors = theme.outlinedFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Preview", color = theme.textTertiary, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 100.dp, max = 210.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(theme.card)
                            .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                            .padding(10.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = payloadText.take(3000) + if (payloadText.length > 3000) "\n... (${payloadText.length} chars)" else "",
                            color = theme.textSecondary,
                            fontFamily = theme.fontFlagCode,
                            fontSize = theme.scaledSp(10.5f)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onCopyText(payloadText, "Copied ${format.label} to clipboard") },
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Copy", color = theme.textPrimary)
                        }
                        OutlinedButton(
                            onClick = {
                                onShareFile(fileName, payloadText, format.mimeType, "Share ${scope.label}")
                            },
                            enabled = !blockedByErrors,
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Share File", color = theme.accent)
                        }
                        Button(
                            onClick = { onExportToSaf(fileName, format.mimeType, payloadText) },
                            enabled = !blockedByErrors,
                            colors = theme.primaryButtonColors(),
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier
                                .weight(1.2f)
                                .testTag("confirm_export_saf_btn")
                        ) {
                            Text("Save File", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FlagsComparisonReportDialog(
    report: FlagsConfigComparisonReport,
    onCompareWithFile: (() -> Unit)? = null,
    onExportReport: (String, String, String) -> Unit,
    onShareReport: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ScreenThemeScope(AppScreenTarget.DIALOGS) {
            val theme = LocalMetaTheme.current
            var filterKind by remember { mutableStateOf<String?>(null) }
            val filteredItems = remember(report, filterKind) {
                if (filterKind == null) report.items else report.items.filter { it.changeKind == filterKind }
            }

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
                        .fillMaxHeight(0.9f)
                        .clip(RoundedCornerShape(theme.dialogRadius))
                        .background(theme.dialog)
                        .border(1.dp, theme.border, RoundedCornerShape(theme.dialogRadius))
                        .padding(14.dp)
                        .testTag("flags_comparison_dialog")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Configuration Comparison",
                                color = theme.textPrimary,
                                fontFamily = theme.fontHeading,
                                fontSize = theme.scaledSp(16f),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${report.leftLabel} vs ${report.rightLabel}",
                                color = theme.textSecondary,
                                fontSize = theme.scaledSp(11.5f)
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close comparison", tint = theme.textPrimary)
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        QuickStudioChip("All (${report.items.size})", if (filterKind == null) theme.accent else theme.textSecondary, { filterKind = null }, "cmp_all")
                        QuickStudioChip("Added (${report.addedCount})", if (filterKind == "ADDED") theme.successColor else theme.textSecondary, { filterKind = "ADDED" }, "cmp_add")
                        QuickStudioChip("Modified (${report.modifiedCount})", if (filterKind == "MODIFIED") theme.updatedColor else theme.textSecondary, { filterKind = "MODIFIED" }, "cmp_mod")
                        QuickStudioChip("Type (${report.typeChangeCount})", if (filterKind == "TYPE_CHANGED") theme.infoColor else theme.textSecondary, { filterKind = "TYPE_CHANGED" }, "cmp_type")
                        QuickStudioChip("Removed (${report.removedCount})", if (filterKind == "REMOVED") theme.errorColor else theme.textSecondary, { filterKind = "REMOVED" }, "cmp_rem")
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (filteredItems.isEmpty()) {
                            item {
                                Text(
                                    text = "No differences in current comparison filter.",
                                    color = theme.textSecondary,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        } else {
                            items(filteredItems.take(500)) { item ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(theme.card)
                                        .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                                        .padding(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = item.universalName,
                                            color = theme.textPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = theme.scaledSp(12.5f),
                                            modifier = Modifier.weight(1f)
                                        )
                                        StatusPill(text = item.changeKind, color = theme.accent)
                                    }
                                    if (!item.subName.isNullOrBlank()) {
                                        Text(
                                            text = "Sub-Flag: ${item.subName} (${item.subCode ?: ""})",
                                            color = theme.textSecondary,
                                            fontSize = theme.scaledSp(11f)
                                        )
                                    }
                                    Text(
                                        text = "${item.leftSummary} → ${item.rightSummary}",
                                        color = theme.accent,
                                        fontFamily = theme.fontFlagCode,
                                        fontSize = theme.scaledSp(11f)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    val txt = remember(report) { FlagsStudioEngine.exportComparisonReportText(report) }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        if (onCompareWithFile != null) {
                            OutlinedButton(
                                onClick = onCompareWithFile,
                                shape = RoundedCornerShape(theme.buttonRadius),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("cmp_pick_file_btn")
                            ) {
                                Text("Compare File", color = theme.textPrimary, fontSize = theme.scaledSp(11.5f))
                            }
                        }
                        OutlinedButton(
                            onClick = { onShareReport(txt, "Share Config Comparison") },
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Share", color = theme.accent, fontSize = theme.scaledSp(11.5f))
                        }
                        Button(
                            onClick = { onExportReport("metatools_comparison.txt", "text/plain", txt) },
                            colors = theme.primaryButtonColors(),
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Save TXT", fontSize = theme.scaledSp(11.5f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FlagsValidationReportDialog(
    report: StudioValidationReport,
    onRevalidate: () -> Unit,
    onShareReport: (String, String) -> Unit,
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
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.85f)
                        .clip(RoundedCornerShape(theme.dialogRadius))
                        .background(theme.dialog)
                        .border(1.dp, theme.border, RoundedCornerShape(theme.dialogRadius))
                        .padding(14.dp)
                        .testTag("flags_validation_dialog")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Configuration Validation",
                                color = theme.textPrimary,
                                fontFamily = theme.fontHeading,
                                fontSize = theme.scaledSp(16f),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (report.isValid) "All schema checks passed" else "${report.errorCount} Errors • ${report.warningCount} Warnings",
                                color = if (report.isValid) theme.successColor else theme.errorColor,
                                fontSize = theme.scaledSp(12f),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close validation", tint = theme.textPrimary)
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Checked ${report.totalFlagsChecked} Universal / ${report.totalSubFlagsChecked} Sub-Flags • Dup IDs: ${report.duplicateIdCount} • Dup Params: ${report.duplicateParamCount} • Nulls: ${report.nullValueCount}",
                        color = theme.textSecondary,
                        fontSize = theme.scaledSp(11f)
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (report.issues.isEmpty()) {
                            item {
                                Text(
                                    text = "Zero errors, warnings, or conflicts detected.",
                                    color = theme.successColor,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        } else {
                            items(report.issues, key = { it.id }) { issue ->
                                val col = when (issue.severity) {
                                    StudioValidationSeverity.ERROR -> theme.errorColor
                                    StudioValidationSeverity.WARNING -> theme.warningColor
                                    StudioValidationSeverity.INFO -> theme.infoColor
                                    StudioValidationSeverity.VALID -> theme.successColor
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(theme.card)
                                        .border(1.dp, col.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                        .padding(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${issue.universalName} (${issue.universalCode})",
                                            color = theme.textPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = theme.scaledSp(12f),
                                            modifier = Modifier.weight(1f)
                                        )
                                        StatusPill(text = issue.severity.label, color = col)
                                    }
                                    Text(
                                        text = issue.message,
                                        color = theme.textSecondary,
                                        fontSize = theme.scaledSp(11.5f)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = onRevalidate,
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Revalidate", color = theme.textPrimary)
                        }
                        Button(
                            onClick = { onShareReport(FlagsStudioEngine.exportValidationReport(report), "Share Validation Report") },
                            colors = theme.primaryButtonColors(),
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Share Report")
                        }
                    }
                }
            }
        }
    }
}
