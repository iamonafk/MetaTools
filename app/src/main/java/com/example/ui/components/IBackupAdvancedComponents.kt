package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.IBackupAdvancedEngine
import com.example.data.MetaToolsSharedUtils
import com.example.model.BatchItemStatus
import com.example.model.ConversionMode
import com.example.model.IBackupBatchQueueItem
import com.example.model.IBackupComparisonResult
import com.example.model.IBackupConversionVerification
import com.example.model.IBackupHistoryRecord
import com.example.model.IBackupInfo
import com.example.model.IBackupMetadataPreset
import com.example.model.IBackupStructureAnalysis
import com.example.model.IBackupValidationReport
import com.example.model.JsonFormatStyle
import com.example.model.AppScreenTarget
import com.example.model.ValidationSeverity
import com.example.ui.theme.LocalMetaTheme
import com.example.ui.theme.ScreenThemeScope
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun IBackupValidationAndStructureCard(
    analysis: IBackupStructureAnalysis?,
    validation: IBackupValidationReport?,
    extractedInfo: IBackupInfo?,
    onSwitchToRecommendedMode: (ConversionMode) -> Unit,
    onIncrementVersion: () -> Unit
) {
    if (analysis == null || validation == null) return
    val theme = LocalMetaTheme.current

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
            .testTag("ibackup_structure_validation_card"),
        colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
        shape = RoundedCornerShape(theme.cardRadius)
    ) {
        Column(modifier = Modifier.padding(theme.cardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "STRUCTURE & MANIFEST VALIDATION",
                    color = theme.textTertiary,
                    fontFamily = theme.fontHeading,
                    fontSize = theme.scaledSp(11f),
                    fontWeight = FontWeight.Bold
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(theme.infoContainer)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = analysis.detectedStructure.label,
                        color = theme.infoColor,
                        fontFamily = theme.fontBody,
                        fontSize = theme.scaledSp(10.5f),
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Text(
                text = "Size: ${MetaToolsSharedUtils.formatBytes(analysis.byteSize)} • Universals: ${analysis.totalUniversalKeys} • SubFlags: ${analysis.totalSubFlagEntries} • Empty Arrays: ${analysis.emptyArrayKeys.size} • QE: ${analysis.qeOverridesCount} • Unknown Props: ${analysis.unknownBackupPropertyCount}",
                color = theme.textSecondary,
                fontFamily = theme.fontBody,
                fontSize = theme.scaledSp(11.5f)
            )
            Text(
                text = "Input SHA-256: ${analysis.inputSha256.take(20)}… • Dup Keys: ${analysis.duplicateRawJsonKeys.size}",
                color = theme.textTertiary,
                fontSize = theme.scaledSp(10.5f),
                fontFamily = FontFamily.Monospace
            )

            if (extractedInfo != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(theme.inputBackground)
                        .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Manifest Inspector • Release ID: ${extractedInfo.releaseId.take(18)}…",
                        color = theme.accent,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(11f),
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Backup ID: ${extractedInfo.id} | Author: ${extractedInfo.author} (ID ${extractedInfo.authorId}) | v${extractedInfo.version}",
                        color = theme.textPrimary,
                        fontFamily = theme.fontBody,
                        fontSize = theme.scaledSp(11f)
                    )
                    if (extractedInfo.changelog.isNotBlank()) {
                        Text(
                            text = "Changelog: ${extractedInfo.changelog}",
                            color = theme.textSecondary,
                            fontFamily = theme.fontBody,
                            fontSize = theme.scaledSp(11f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Use ${analysis.recommendedMode.displayName}",
                    color = theme.accent,
                    fontFamily = theme.fontButton,
                    fontSize = theme.scaledSp(11.5f),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(theme.accentContainer)
                        .clickable { onSwitchToRecommendedMode(analysis.recommendedMode) }
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                )
                Text(
                    text = "+1 Version Bump",
                    color = theme.infoColor,
                    fontFamily = theme.fontButton,
                    fontSize = theme.scaledSp(11.5f),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(theme.infoContainer)
                        .clickable(onClick = onIncrementVersion)
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                )
            }

            validation.issues.take(5).forEach { issue ->
                val toneColor = when (issue.severity) {
                    ValidationSeverity.ERROR -> theme.errorColor
                    ValidationSeverity.WARNING -> theme.warningColor
                    ValidationSeverity.INFO -> theme.infoColor
                }
                Text(
                    text = "• [${issue.field}] ${issue.message}",
                    color = toneColor,
                    fontFamily = theme.fontBody,
                    fontSize = theme.scaledSp(11f)
                )
            }
        }
    }
}

@Composable
fun IBackupMetadataPresetsAndTemplatesCard(
    presets: List<IBackupMetadataPreset>,
    formatStyle: JsonFormatStyle,
    onSelectFormatStyle: (JsonFormatStyle) -> Unit,
    onApplyPreset: (IBackupMetadataPreset) -> Unit,
    onSaveCurrentAsPreset: (presetName: String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onExportPresetsJson: () -> Unit,
    onImportPresets: () -> Unit,
    onApplyChangelogTemplate: (String) -> Unit
) {
    val theme = LocalMetaTheme.current
    var showSaveDialog by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
            .testTag("ibackup_presets_card"),
        colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
        shape = RoundedCornerShape(theme.cardRadius)
    ) {
        Column(modifier = Modifier.padding(theme.cardPadding), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "METADATA PRESETS & FORMAT",
                    color = theme.textTertiary,
                    fontFamily = theme.fontHeading,
                    fontSize = theme.scaledSp(11f),
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Import",
                        color = theme.infoColor,
                        fontFamily = theme.fontButton,
                        fontSize = theme.scaledSp(11f),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable(onClick = onImportPresets).padding(4.dp)
                    )
                    Text(
                        text = "Export",
                        color = theme.accent,
                        fontFamily = theme.fontButton,
                        fontSize = theme.scaledSp(11f),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable(onClick = onExportPresetsJson).padding(4.dp)
                    )
                    Text(
                        text = "+ Save",
                        color = theme.accent,
                        fontFamily = theme.fontButton,
                        fontSize = theme.scaledSp(11f),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { showSaveDialog = true }.padding(4.dp)
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val isPretty = formatStyle == JsonFormatStyle.PRETTY
                FilterChip(
                    selected = isPretty,
                    onClick = { onSelectFormatStyle(JsonFormatStyle.PRETTY) },
                    label = { Text("Pretty JSON", fontFamily = theme.fontBody, fontSize = theme.scaledSp(11f)) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = theme.inputBackground,
                        labelColor = theme.textSecondary,
                        selectedContainerColor = theme.accentContainer,
                        selectedLabelColor = theme.accent
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isPretty,
                        borderColor = theme.border,
                        selectedBorderColor = theme.accentBorder
                    )
                )
                val isCompact = formatStyle == JsonFormatStyle.COMPACT
                FilterChip(
                    selected = isCompact,
                    onClick = { onSelectFormatStyle(JsonFormatStyle.COMPACT) },
                    label = { Text("Compact JSON", fontFamily = theme.fontBody, fontSize = theme.scaledSp(11f)) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = theme.inputBackground,
                        labelColor = theme.textSecondary,
                        selectedContainerColor = theme.accentContainer,
                        selectedLabelColor = theme.accent
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isCompact,
                        borderColor = theme.border,
                        selectedBorderColor = theme.accentBorder
                    )
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                presets.forEach { preset ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(theme.inputBackground)
                            .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                            .clickable { onApplyPreset(preset) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Column {
                            Text(
                                text = preset.presetName,
                                color = theme.textPrimary,
                                fontFamily = theme.fontHeading,
                                fontSize = theme.scaledSp(11.5f),
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${preset.author} • v${preset.version}",
                                color = theme.textTertiary,
                                fontFamily = theme.fontBody,
                                fontSize = theme.scaledSp(10f)
                            )
                        }
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Delete preset",
                            tint = theme.errorColor,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable { onDeletePreset(preset.id) }
                        )
                    }
                }
            }

            Text(
                text = "CHANGELOG TEMPLATES",
                color = theme.textTertiary,
                fontFamily = theme.fontHeading,
                fontSize = theme.scaledSp(10.5f),
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IBackupAdvancedEngine.defaultChangelogTemplates.forEach { tpl ->
                    FilterChip(
                        selected = false,
                        onClick = { onApplyChangelogTemplate(tpl.content) },
                        label = { Text(tpl.title, fontFamily = theme.fontBody, fontSize = theme.scaledSp(11f)) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = theme.inputBackground,
                            labelColor = theme.textSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = false,
                            borderColor = theme.border
                        )
                    )
                }
            }
        }
    }

    if (showSaveDialog) {
        var presetName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            containerColor = theme.dialog,
            shape = RoundedCornerShape(theme.dialogRadius),
            title = {
                ScreenThemeScope(AppScreenTarget.DIALOGS) {
                    val dlgTheme = LocalMetaTheme.current
                    Text(
                        text = "Save Metadata Preset",
                        color = dlgTheme.textPrimary,
                        fontFamily = dlgTheme.fontDialog,
                        fontSize = dlgTheme.scaledSp(16f),
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            text = {
                ScreenThemeScope(AppScreenTarget.DIALOGS) {
                    val dlgTheme = LocalMetaTheme.current
                    OutlinedTextField(
                        value = presetName,
                        onValueChange = { presetName = it },
                        label = { Text("Preset Title") },
                        singleLine = true,
                        shape = RoundedCornerShape(dlgTheme.searchRadius),
                        colors = dlgTheme.outlinedFieldColors()
                    )
                }
            },
            confirmButton = {
                ScreenThemeScope(AppScreenTarget.DIALOGS) {
                    val dlgTheme = LocalMetaTheme.current
                    Button(
                        onClick = {
                            if (presetName.isNotBlank()) {
                                onSaveCurrentAsPreset(presetName.trim())
                                showSaveDialog = false
                            }
                        },
                        colors = dlgTheme.primaryButtonColors(),
                        shape = RoundedCornerShape(dlgTheme.buttonRadius)
                    ) { Text("Save", fontFamily = dlgTheme.fontButton, fontWeight = FontWeight.Bold) }
                }
            },
            dismissButton = {
                ScreenThemeScope(AppScreenTarget.DIALOGS) {
                    val dlgTheme = LocalMetaTheme.current
                    TextButton(onClick = { showSaveDialog = false }) {
                        Text("Cancel", color = dlgTheme.textSecondary, fontFamily = dlgTheme.fontButton)
                    }
                }
            }
        )
    }
}

@Composable
fun IBackupVerificationAndDiffCard(
    verification: IBackupConversionVerification?,
    comparison: IBackupComparisonResult?,
    onPickCompareFile: () -> Unit,
    onCompareBeforeAfter: () -> Unit,
    onCopyChecksums: () -> Unit
) {
    if (verification == null && comparison == null) return
    val theme = LocalMetaTheme.current

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
            .testTag("ibackup_verification_diff_card"),
        colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
        shape = RoundedCornerShape(theme.cardRadius)
    ) {
        Column(modifier = Modifier.padding(theme.cardPadding), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (verification != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            Icons.Default.Verified,
                            contentDescription = null,
                            tint = if (verification.countsMatchExactly) theme.successColor else theme.warningColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (verification.countsMatchExactly) "PRE-SAVE VERIFICATION PASSED" else "COUNT DELTA WARNING",
                            color = if (verification.countsMatchExactly) theme.successColor else theme.warningColor,
                            fontFamily = theme.fontHeading,
                            fontSize = theme.scaledSp(11.5f),
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "Copy SHA",
                        color = theme.infoColor,
                        fontFamily = theme.fontButton,
                        fontSize = theme.scaledSp(11f),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable(onClick = onCopyChecksums).padding(4.dp)
                    )
                }
                Text(
                    text = "Backup Keys: ${verification.inputBackupKeyCount}→${verification.outputBackupKeyCount} • SubFlags: ${verification.inputSubFlagEntries}→${verification.outputSubFlagEntries} • Empty Arrays Preserved=${verification.emptyArraysPreserved} • QE=${verification.qeOverridesPreserved}",
                    color = theme.textSecondary,
                    fontFamily = theme.fontBody,
                    fontSize = theme.scaledSp(11.5f)
                )
                Text(
                    text = "In: ${verification.inputSha256.take(14)}… (${MetaToolsSharedUtils.formatBytes(verification.inputBytes)}) | Out: ${verification.outputSha256.take(14)}… (${MetaToolsSharedUtils.formatBytes(verification.outputBytes)})",
                    color = theme.textTertiary,
                    fontSize = theme.scaledSp(10.5f),
                    fontFamily = FontFamily.Monospace
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onCompareBeforeAfter,
                    shape = RoundedCornerShape(theme.buttonRadius),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.CompareArrows, contentDescription = null, modifier = Modifier.size(16.dp), tint = theme.accent)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Before vs After", color = theme.accent, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                }
                OutlinedButton(
                    onClick = onPickCompareFile,
                    shape = RoundedCornerShape(theme.buttonRadius),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Compare 2nd File", color = theme.infoColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                }
            }

            if (comparison != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(theme.inputBackground)
                        .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Metadata Changes: ${comparison.metadataDiffs.count { it.changed }} | Backup Diffs: +${comparison.addedBackupKeys} -${comparison.removedBackupKeys} ~${comparison.modifiedBackupKeys}",
                        color = theme.infoColor,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(11.5f),
                        fontWeight = FontWeight.Bold
                    )
                    comparison.metadataDiffs.filter { it.changed }.forEach { md ->
                        Text(
                            text = "• [Meta:${md.field}] ${md.leftValue} → ${md.rightValue}",
                            color = theme.warningColor,
                            fontFamily = theme.fontBody,
                            fontSize = theme.scaledSp(10.5f)
                        )
                    }
                    comparison.backupDiffs.take(6).forEach { bd ->
                        Text(
                            text = "• [${bd.status}] ${bd.key}",
                            color = theme.textSecondary,
                            fontFamily = theme.fontBody,
                            fontSize = theme.scaledSp(10.5f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun IBackupBatchQueueCard(
    queue: List<IBackupBatchQueueItem>,
    isBatchRunning: Boolean,
    isPaused: Boolean,
    onAddFiles: () -> Unit,
    onToggleItemDirection: (String) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onRemoveItem: (String) -> Unit,
    onStartBatch: (retryFailedOnly: Boolean) -> Unit,
    onPauseResume: () -> Unit,
    onCancelBatch: () -> Unit,
    onSaveOutputItem: (IBackupBatchQueueItem) -> Unit,
    onExportBatchSummary: () -> Unit
) {
    val theme = LocalMetaTheme.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
            .testTag("ibackup_batch_queue_card"),
        colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
        shape = RoundedCornerShape(theme.cardRadius)
    ) {
        Column(modifier = Modifier.padding(theme.cardPadding), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "BATCH iBACKUP ↔ JSON QUEUE (${queue.size})",
                    color = theme.textTertiary,
                    fontFamily = theme.fontHeading,
                    fontSize = theme.scaledSp(11f),
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (queue.any { it.status == BatchItemStatus.COMPLETED || it.status == BatchItemStatus.FAILED }) {
                        Text(
                            text = "Report",
                            color = theme.infoColor,
                            fontFamily = theme.fontButton,
                            fontSize = theme.scaledSp(11.5f),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable(onClick = onExportBatchSummary).padding(4.dp)
                        )
                    }
                    Text(
                        text = "+ Add Files",
                        color = theme.accent,
                        fontFamily = theme.fontButton,
                        fontSize = theme.scaledSp(11.5f),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clickable(onClick = onAddFiles)
                            .padding(4.dp)
                            .testTag("ibackup_batch_add")
                    )
                }
            }

            if (isBatchRunning) {
                val done = queue.count { it.status == BatchItemStatus.COMPLETED || it.status == BatchItemStatus.FAILED }
                val curr = queue.firstOrNull { it.status == BatchItemStatus.RUNNING }?.fileName ?: "Working..."
                BatchProgressBanner(
                    title = "Batch Converting Files",
                    processedCount = done,
                    totalCount = queue.size,
                    currentLabel = curr,
                    isPaused = isPaused,
                    onPauseResume = onPauseResume,
                    onCancel = onCancelBatch,
                    testTag = "ibackup_batch_progress"
                )
            }

            queue.forEachIndexed { idx, item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(theme.inputBackground)
                        .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${idx + 1}. ${item.fileName}",
                            color = theme.textPrimary,
                            fontFamily = theme.fontHeading,
                            fontSize = theme.scaledSp(12f),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${item.direction.displayName} • ${item.status.label}",
                            color = if (item.status == BatchItemStatus.FAILED) theme.errorColor else theme.accent,
                            fontFamily = theme.fontBody,
                            fontSize = theme.scaledSp(10.5f),
                            modifier = Modifier.clickable(enabled = !isBatchRunning) { onToggleItemDirection(item.id) }
                        )
                    }
                    if (!isBatchRunning) {
                        IconButton(onClick = { onMoveItem(idx, -1) }, enabled = idx > 0, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = "Move up", tint = theme.textSecondary, modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = { onMoveItem(idx, 1) }, enabled = idx < queue.lastIndex, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = "Move down", tint = theme.textSecondary, modifier = Modifier.size(16.dp))
                        }
                    }
                    if (item.outputContent != null) {
                        IconButton(onClick = { onSaveOutputItem(item) }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Download, contentDescription = "Save converted", tint = theme.accent, modifier = Modifier.size(16.dp))
                        }
                    }
                    IconButton(onClick = { onRemoveItem(item.id) }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "Remove", tint = theme.errorColor, modifier = Modifier.size(16.dp))
                    }
                }
            }

            if (queue.isNotEmpty()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onStartBatch(false) },
                        enabled = !isBatchRunning,
                        colors = theme.primaryButtonColors(),
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Convert All (${queue.size})", fontFamily = theme.fontButton, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(12f))
                    }
                    if (queue.any { it.status == BatchItemStatus.FAILED || it.status == BatchItemStatus.CANCELLED }) {
                        OutlinedButton(
                            onClick = { onStartBatch(true) },
                            enabled = !isBatchRunning,
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = theme.warningColor)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Retry Failed", color = theme.warningColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(12f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun IBackupHistoryCard(
    history: List<IBackupHistoryRecord>,
    hasRecoverySession: Boolean,
    onRestoreSession: () -> Unit,
    onDismissRecovery: () -> Unit
) {
    if (!hasRecoverySession && history.isEmpty()) return
    val theme = LocalMetaTheme.current
    val fmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.US) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (hasRecoverySession) {
            ValidationNoticeBanner(
                title = "Interrupted Session Found",
                message = "Restore your previous iBackup/JSON input and metadata draft.",
                tone = BannerTone.INFO,
                actionLabel = "Restore Previous Draft",
                onAction = onRestoreSession,
                onDismiss = onDismissRecovery,
                testTag = "ibackup_recovery_banner"
            )
        }
        if (history.isNotEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
                colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
                shape = RoundedCornerShape(theme.cardRadius)
            ) {
                Column(modifier = Modifier.padding(theme.cardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.History, contentDescription = null, tint = theme.accent, modifier = Modifier.size(16.dp))
                        Text(
                            text = "RECENT iBACKUP CONVERSIONS (${history.size})",
                            color = theme.textTertiary,
                            fontFamily = theme.fontHeading,
                            fontSize = theme.scaledSp(11f),
                            fontWeight = FontWeight.Bold
                        )
                    }
                    history.take(6).forEach { rec ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${rec.sourceFileName} → ${rec.suggestedOutputName}",
                                    color = theme.textPrimary,
                                    fontFamily = theme.fontBody,
                                    fontSize = theme.scaledSp(11.5f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${rec.mode.displayName} • ${rec.universalCount} flags • SHA ${rec.outputSha256Short}",
                                    color = theme.textSecondary,
                                    fontFamily = theme.fontBody,
                                    fontSize = theme.scaledSp(10.5f)
                                )
                            }
                            Text(fmt.format(Date(rec.timestamp)), color = theme.textTertiary, fontSize = theme.scaledSp(10f), fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }
        }
    }
}
