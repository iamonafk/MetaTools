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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.example.model.ValidationSeverity
import com.example.ui.theme.AccentGreen
import com.example.ui.theme.AccentGreenContainer
import com.example.ui.theme.AmoledBackground
import com.example.ui.theme.AmoledBorder
import com.example.ui.theme.AmoledCard
import com.example.ui.theme.DangerRed
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.theme.WarningYellow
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

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, AmoledBorder, RoundedCornerShape(14.dp))
            .testTag("ibackup_structure_validation_card"),
        colors = CardDefaults.cardColors(containerColor = AmoledCard),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("STRUCTURE & MANIFEST VALIDATION", color = TextTertiary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(InfoBlue.copy(alpha = 0.16f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(analysis.detectedStructure.label, color = InfoBlue, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                }
            }

            Text(
                text = "Size: ${MetaToolsSharedUtils.formatBytes(analysis.byteSize)} • Universals: ${analysis.totalUniversalKeys} • SubFlags: ${analysis.totalSubFlagEntries} • Empty Arrays: ${analysis.emptyArrayKeys.size} • QE: ${analysis.qeOverridesCount} • Unknown Props: ${analysis.unknownBackupPropertyCount}",
                color = TextSecondary,
                fontSize = 11.5.sp
            )
            Text(
                text = "Input SHA-256: ${analysis.inputSha256.take(20)}… • Dup Keys: ${analysis.duplicateRawJsonKeys.size}",
                color = TextTertiary,
                fontSize = 10.5.sp,
                fontFamily = FontFamily.Monospace
            )

            if (extractedInfo != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(AmoledBackground)
                        .border(1.dp, AmoledBorder, RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text("Manifest Inspector • Release ID: ${extractedInfo.releaseId.take(18)}…", color = AccentGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text("Backup ID: ${extractedInfo.id} | Author: ${extractedInfo.author} (ID ${extractedInfo.authorId}) | v${extractedInfo.version}", color = TextPrimary, fontSize = 11.sp)
                    if (extractedInfo.changelog.isNotBlank()) {
                        Text("Changelog: ${extractedInfo.changelog}", color = TextSecondary, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Use ${analysis.recommendedMode.displayName}",
                    color = AccentGreen,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(AccentGreenContainer)
                        .clickable { onSwitchToRecommendedMode(analysis.recommendedMode) }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
                Text(
                    text = "+1 Version Bump",
                    color = InfoBlue,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(InfoBlue.copy(alpha = 0.14f))
                        .clickable(onClick = onIncrementVersion)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            validation.issues.take(5).forEach { issue ->
                val toneColor = when (issue.severity) {
                    ValidationSeverity.ERROR -> DangerRed
                    ValidationSeverity.WARNING -> WarningYellow
                    ValidationSeverity.INFO -> InfoBlue
                }
                Text("• [${issue.field}] ${issue.message}", color = toneColor, fontSize = 11.sp)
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
    var showSaveDialog by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, AmoledBorder, RoundedCornerShape(14.dp))
            .testTag("ibackup_presets_card"),
        colors = CardDefaults.cardColors(containerColor = AmoledCard),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("METADATA PRESETS & FORMAT", color = TextTertiary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Import", color = InfoBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onImportPresets))
                    Text("Export", color = AccentGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onExportPresetsJson))
                    Text("+ Save", color = AccentGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { showSaveDialog = true })
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = formatStyle == JsonFormatStyle.PRETTY,
                    onClick = { onSelectFormatStyle(JsonFormatStyle.PRETTY) },
                    label = { Text("Pretty JSON", fontSize = 11.sp) }
                )
                FilterChip(
                    selected = formatStyle == JsonFormatStyle.COMPACT,
                    onClick = { onSelectFormatStyle(JsonFormatStyle.COMPACT) },
                    label = { Text("Compact JSON", fontSize = 11.sp) }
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
                            .background(AmoledBackground)
                            .border(1.dp, AmoledBorder, RoundedCornerShape(8.dp))
                            .clickable { onApplyPreset(preset) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Column {
                            Text(preset.presetName, color = TextPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                            Text("${preset.author} • v${preset.version}", color = TextTertiary, fontSize = 10.sp)
                        }
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Delete preset",
                            tint = DangerRed,
                            modifier = Modifier
                                .size(14.dp)
                                .clickable { onDeletePreset(preset.id) }
                        )
                    }
                }
            }

            Text("CHANGELOG TEMPLATES", color = TextTertiary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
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
                        label = { Text(tpl.title, fontSize = 11.sp) }
                    )
                }
            }
        }
    }

    if (showSaveDialog) {
        var presetName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            containerColor = AmoledCard,
            title = { Text("Save Metadata Preset", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(value = presetName, onValueChange = { presetName = it }, label = { Text("Preset Title") }, singleLine = true)
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (presetName.isNotBlank()) {
                            onSaveCurrentAsPreset(presetName.trim())
                            showSaveDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentGreen, contentColor = Color.Black)
                ) { Text("Save", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showSaveDialog = false }) { Text("Cancel", color = TextSecondary) } }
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

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, AmoledBorder, RoundedCornerShape(14.dp))
            .testTag("ibackup_verification_diff_card"),
        colors = CardDefaults.cardColors(containerColor = AmoledCard),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                            tint = if (verification.countsMatchExactly) AccentGreen else WarningYellow,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (verification.countsMatchExactly) "PRE-SAVE VERIFICATION PASSED" else "COUNT DELTA WARNING",
                            color = if (verification.countsMatchExactly) AccentGreen else WarningYellow,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text("Copy SHA", color = InfoBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onCopyChecksums))
                }
                Text(
                    text = "Backup Keys: ${verification.inputBackupKeyCount}→${verification.outputBackupKeyCount} • SubFlags: ${verification.inputSubFlagEntries}→${verification.outputSubFlagEntries} • Empty Arrays Preserved=${verification.emptyArraysPreserved} • QE=${verification.qeOverridesPreserved}",
                    color = TextSecondary,
                    fontSize = 11.5.sp
                )
                Text(
                    text = "In: ${verification.inputSha256.take(14)}… (${MetaToolsSharedUtils.formatBytes(verification.inputBytes)}) | Out: ${verification.outputSha256.take(14)}… (${MetaToolsSharedUtils.formatBytes(verification.outputBytes)})",
                    color = TextTertiary,
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onCompareBeforeAfter, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.CompareArrows, contentDescription = null, modifier = Modifier.size(16.dp), tint = AccentGreen)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Before vs After", color = AccentGreen, fontSize = 11.sp)
                }
                OutlinedButton(onClick = onPickCompareFile, modifier = Modifier.weight(1f)) {
                    Text("Compare 2nd File", color = InfoBlue, fontSize = 11.sp)
                }
            }

            if (comparison != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(AmoledBackground)
                        .border(1.dp, AmoledBorder, RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Metadata Changes: ${comparison.metadataDiffs.count { it.changed }} | Backup Diffs: +${comparison.addedBackupKeys} -${comparison.removedBackupKeys} ~${comparison.modifiedBackupKeys}",
                        color = InfoBlue,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    comparison.metadataDiffs.filter { it.changed }.forEach { md ->
                        Text("• [Meta:${md.field}] ${md.leftValue} → ${md.rightValue}", color = WarningYellow, fontSize = 10.5.sp)
                    }
                    comparison.backupDiffs.take(6).forEach { bd ->
                        Text("• [${bd.status}] ${bd.key}", color = TextSecondary, fontSize = 10.5.sp)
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
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, AmoledBorder, RoundedCornerShape(14.dp))
            .testTag("ibackup_batch_queue_card"),
        colors = CardDefaults.cardColors(containerColor = AmoledCard),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("BATCH iBACKUP ↔ JSON QUEUE (${queue.size})", color = TextTertiary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (queue.any { it.status == BatchItemStatus.COMPLETED || it.status == BatchItemStatus.FAILED }) {
                        Text("Report", color = InfoBlue, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onExportBatchSummary))
                    }
                    Text("+ Add Files", color = AccentGreen, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onAddFiles).testTag("ibackup_batch_add"))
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
                        .background(AmoledBackground)
                        .border(1.dp, AmoledBorder, RoundedCornerShape(8.dp))
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${idx + 1}. ${item.fileName}", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = "${item.direction.displayName} • ${item.status.label}",
                            color = if (item.status == BatchItemStatus.FAILED) DangerRed else AccentGreen,
                            fontSize = 10.5.sp,
                            modifier = Modifier.clickable(enabled = !isBatchRunning) { onToggleItemDirection(item.id) }
                        )
                    }
                    if (!isBatchRunning) {
                        IconButton(onClick = { onMoveItem(idx, -1) }, enabled = idx > 0, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = "Move up", tint = TextSecondary, modifier = Modifier.size(15.dp))
                        }
                        IconButton(onClick = { onMoveItem(idx, 1) }, enabled = idx < queue.lastIndex, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = "Move down", tint = TextSecondary, modifier = Modifier.size(15.dp))
                        }
                    }
                    if (item.outputContent != null) {
                        IconButton(onClick = { onSaveOutputItem(item) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.Download, contentDescription = "Save converted", tint = AccentGreen, modifier = Modifier.size(15.dp))
                        }
                    }
                    IconButton(onClick = { onRemoveItem(item.id) }, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "Remove", tint = DangerRed, modifier = Modifier.size(15.dp))
                    }
                }
            }

            if (queue.isNotEmpty()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onStartBatch(false) },
                        enabled = !isBatchRunning,
                        colors = ButtonDefaults.buttonColors(containerColor = AccentGreen, contentColor = Color.Black),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Convert All (${queue.size})", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    if (queue.any { it.status == BatchItemStatus.FAILED || it.status == BatchItemStatus.CANCELLED }) {
                        OutlinedButton(onClick = { onStartBatch(true) }, enabled = !isBatchRunning, modifier = Modifier.heightIn(min = 48.dp)) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = WarningYellow)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Retry Failed", color = WarningYellow, fontSize = 12.sp)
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
                    .border(1.dp, AmoledBorder, RoundedCornerShape(14.dp)),
                colors = CardDefaults.cardColors(containerColor = AmoledCard),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.History, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(16.dp))
                        Text("RECENT iBACKUP CONVERSIONS (${history.size})", color = TextTertiary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    history.take(6).forEach { rec ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${rec.sourceFileName} → ${rec.suggestedOutputName}", color = TextPrimary, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${rec.mode.displayName} • ${rec.universalCount} flags • SHA ${rec.outputSha256Short}", color = TextSecondary, fontSize = 10.5.sp)
                            }
                            Text(fmt.format(Date(rec.timestamp)), color = TextTertiary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }
        }
    }
}
