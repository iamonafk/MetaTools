package com.example.ui.components

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BackupComparisonReport
import com.example.model.BackupIntegrityReport
import com.example.model.CategoryDistributionStat
import com.example.model.CollectionComparisonResult
import com.example.model.FlagChangeHistoryEntry
import com.example.model.LoadedBackupSlot
import com.example.model.ParsedBackupState
import com.example.model.SavedFlagCollection
import com.example.ui.theme.AccentGreen
import com.example.ui.theme.AccentGreenContainer
import com.example.ui.theme.AmoledBackground
import com.example.ui.theme.AmoledBorder
import com.example.ui.theme.AmoledCard
import com.example.ui.theme.AmoledCardHover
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
fun FlagStateDistributionChartCard(
    state: ParsedBackupState,
    categoryStats: List<CategoryDistributionStat>
) {
    val total = maxOf(1, state.totalSubFlags)
    val enabledAngle = (state.totalEnabledSubFlags.toFloat() / total) * 360f
    val disabledAngle = 360f - enabledAngle

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, AmoledBorder, RoundedCornerShape(14.dp))
            .testTag("analysis_distribution_chart"),
        colors = CardDefaults.cardColors(containerColor = AmoledCard),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("FLAG STATE VISUALIZATION & CATEGORY %", color = TextTertiary, fontSize = 11.sp, fontWeight = FontWeight.Bold)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(modifier = Modifier.size(90.dp), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.size(84.dp)) {
                        val stroke = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Butt)
                        drawArc(
                            color = AccentGreen,
                            startAngle = -90f,
                            sweepAngle = enabledAngle,
                            useCenter = false,
                            style = stroke
                        )
                        drawArc(
                            color = DangerRed.copy(alpha = 0.75f),
                            startAngle = -90f + enabledAngle,
                            sweepAngle = disabledAngle,
                            useCenter = false,
                            style = stroke
                        )
                    }
                    val pct = if (state.totalSubFlags == 0) 0 else (state.totalEnabledSubFlags * 100 / state.totalSubFlags)
                    Text("$pct%", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Enabled: ${state.totalEnabledSubFlags}", color = AccentGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("Disabled: ${state.totalDisabledSubFlags}", color = DangerRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("Modified This Session: ${state.totalModifiedSubFlags}", color = WarningYellow, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text("Universal Flags: ${state.totalUniversalFlags}", color = TextSecondary, fontSize = 11.5.sp)
                }
            }

            categoryStats.take(8).forEach { cat ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(cat.category, color = TextPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                        Text(
                            text = String.format(Locale.US, "%.0f%% ON (%d/%d)", cat.enabledPercent, cat.enabledCount, cat.subFlagCount),
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (cat.enabledPercent / 100f).coerceIn(0f, 1f) },
                        color = AccentGreen,
                        trackColor = DangerRed.copy(alpha = 0.35f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FlagAnalysisBulkSelectionBar(
    selectedCount: Int,
    onBulkEnable: () -> Unit,
    onBulkDisable: () -> Unit,
    onBulkRestore: () -> Unit,
    onInvertSelection: () -> Unit,
    onCopySelectedText: () -> Unit,
    onCopySelectedJson: () -> Unit,
    onSaveAsCollection: () -> Unit,
    onClearSelection: () -> Unit
) {
    if (selectedCount == 0) return

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, AccentGreen, RoundedCornerShape(12.dp))
            .testTag("analysis_bulk_selection_bar"),
        colors = CardDefaults.cardColors(containerColor = AccentGreenContainer),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("$selectedCount Subflags Selected", color = AccentGreen, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = "Clear",
                    color = DangerRed,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable(onClick = onClearSelection)
                )
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                BulkChip("Enable All", AccentGreen, onBulkEnable)
                BulkChip("Disable All", DangerRed, onBulkDisable)
                BulkChip("Restore", WarningYellow, onBulkRestore)
                BulkChip("Invert", InfoBlue, onInvertSelection)
                BulkChip("Copy Text", TextPrimary, onCopySelectedText)
                BulkChip("Copy JSON", TextPrimary, onCopySelectedJson)
                BulkChip("+ Collection", AccentGreen, onSaveAsCollection)
            }
        }
    }
}

@Composable
private fun BulkChip(label: String, color: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(AmoledBackground)
            .border(1.dp, AmoledBorder, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(label, color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun FlagAnalysisIntegrityCard(
    integrity: BackupIntegrityReport,
    onExportReport: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, AmoledBorder, RoundedCornerShape(14.dp))
            .testTag("analysis_integrity_card"),
        colors = CardDefaults.cardColors(containerColor = AmoledCard),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Verified, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(18.dp))
                    Text("BACKUP INTEGRITY CHECK (${integrity.integrityScore}%)", color = AccentGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Text(
                    text = "Export Report",
                    color = InfoBlue,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clickable(onClick = onExportReport)
                        .testTag("analysis_export_integrity")
                )
            }
            Text("Schema: ${integrity.detectedSchema}", color = TextPrimary, fontSize = 12.sp)
            Text("SHA-256: ${integrity.fileChecksum.take(24)}…", color = TextTertiary, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace)
            Text(
                text = "Dup Raw Keys: ${integrity.duplicateRawKeys.size} • Dup Subflags: ${integrity.duplicateSubFlagEntries.size} • Conflicts: ${integrity.conflictingStates.size} • Unsupported: ${integrity.unsupportedEntries.size} • Unknowns: ${integrity.unknownUniversalCount}/${integrity.unknownSubFlagCount}",
                color = TextSecondary,
                fontSize = 11.5.sp
            )
            integrity.conflictingStates.take(3).forEach { conflict ->
                Text("• $conflict", color = WarningYellow, fontSize = 11.sp)
            }
            integrity.unsupportedEntries.take(3).forEach { unsup ->
                Text("• $unsup", color = DangerRed, fontSize = 11.sp)
            }
        }
    }
}

@Composable
fun FlagAnalysisMultiBackupCompareCard(
    slots: List<LoadedBackupSlot>,
    activeSlotId: String?,
    comparisonReport: BackupComparisonReport?,
    onImportAdditionalSlot: () -> Unit,
    onSwitchSlot: (LoadedBackupSlot) -> Unit,
    onCompareBeforeAfterCurrent: () -> Unit,
    onCompareTwoSlots: (LoadedBackupSlot, LoadedBackupSlot) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, AmoledBorder, RoundedCornerShape(14.dp))
            .testTag("analysis_multi_backup_card"),
        colors = CardDefaults.cardColors(containerColor = AmoledCard),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("MULTI-BACKUP SLOTS & DIFF (${slots.size})", color = TextTertiary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = "+ Load Backup Slot",
                    color = AccentGreen,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clickable(onClick = onImportAdditionalSlot)
                        .testTag("analysis_add_slot")
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                slots.forEach { slot ->
                    FilterChip(
                        selected = slot.id == activeSlotId,
                        onClick = { onSwitchSlot(slot) },
                        label = { Text(slot.state.fileName, fontSize = 11.sp, maxLines = 1) }
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onCompareBeforeAfterCurrent,
                    modifier = Modifier.weight(1f).testTag("analysis_compare_before_after")
                ) {
                    Icon(Icons.Default.CompareArrows, contentDescription = null, modifier = Modifier.size(16.dp), tint = WarningYellow)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Before vs After Edits", color = WarningYellow, fontSize = 11.sp)
                }
                if (slots.size >= 2) {
                    OutlinedButton(
                        onClick = { onCompareTwoSlots(slots[0], slots[1]) },
                        modifier = Modifier.weight(1f).testTag("analysis_compare_two_slots")
                    ) {
                        Text("Compare #1 vs #2", color = InfoBlue, fontSize = 11.sp)
                    }
                }
            }

            if (comparisonReport != null) {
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
                        text = "${comparisonReport.labelA} ↔ ${comparisonReport.labelB}",
                        color = TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Shared=${comparisonReport.sharedFlagsCount} • Changed=${comparisonReport.changedStateCount} • Added=${comparisonReport.addedInBCount} • Removed=${comparisonReport.removedInBCount}",
                        color = AccentGreen,
                        fontSize = 11.sp
                    )
                    comparisonReport.entries.take(8).forEach { entry ->
                        Text(
                            text = "• [${entry.diffKind}] ${entry.universalName} -> ${entry.subName}: ${entry.stateInA} → ${entry.stateInB}",
                            color = TextSecondary,
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FlagAnalysisCollectionsCard(
    collections: List<SavedFlagCollection>,
    selectedCount: Int,
    onCreateFromSelection: (name: String, desc: String) -> Unit,
    onApplyCollection: (SavedFlagCollection) -> Unit,
    onDeleteCollection: (String) -> Unit,
    onCompareTwoCollections: (SavedFlagCollection, SavedFlagCollection) -> Unit,
    comparisonResult: CollectionComparisonResult?,
    onExportCollectionsJson: () -> Unit,
    onImportCollections: () -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, AmoledBorder, RoundedCornerShape(14.dp))
            .testTag("analysis_collections_card"),
        colors = CardDefaults.cardColors(containerColor = AmoledCard),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Bookmarks, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(16.dp))
                    Text("SAVED FLAG COLLECTIONS (${collections.size})", color = TextTertiary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Import", color = InfoBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onImportCollections))
                    if (collections.isNotEmpty()) {
                        Text("Export", color = AccentGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onExportCollectionsJson))
                    }
                }
            }

            if (selectedCount > 0) {
                Button(
                    onClick = { showCreateDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentGreenContainer, contentColor = AccentGreen),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save $selectedCount Selected Flags as Collection", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            collections.forEach { col ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(AmoledBackground)
                        .border(1.dp, AmoledBorder, RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(col.name, color = TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        Text("${col.entries.size} subflags • ${col.description.ifBlank { "Saved preset" }}", color = TextSecondary, fontSize = 11.sp)
                    }
                    TextButton(onClick = { onApplyCollection(col) }) {
                        Text("Apply", color = AccentGreen, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = { onDeleteCollection(col.id) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete collection", tint = DangerRed, modifier = Modifier.size(16.dp))
                    }
                }
            }

            if (collections.size >= 2) {
                OutlinedButton(
                    onClick = { onCompareTwoCollections(collections[0], collections[1]) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Compare '${collections[0].name}' vs '${collections[1].name}'", color = InfoBlue, fontSize = 11.5.sp)
                }
            }

            if (comparisonResult != null) {
                Text(
                    text = "Comparison (${comparisonResult.collectionAName} vs ${comparisonResult.collectionBName}): Same=${comparisonResult.sharedSameStateCount}, Conflicts=${comparisonResult.stateConflictsCount}, Only A=${comparisonResult.onlyInACount}, Only B=${comparisonResult.onlyInBCount}",
                    color = WarningYellow,
                    fontSize = 11.sp
                )
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = AmoledCard,
            title = { Text("Save Flag Collection", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Collection Name") }, singleLine = true)
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description (Optional)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            onCreateFromSelection(name.trim(), desc.trim())
                            showCreateDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentGreen, contentColor = Color.Black)
                ) { Text("Save", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("Cancel", color = TextSecondary) } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FlagAnalysisHistoryAndSpecializedExportsCard(
    history: List<FlagChangeHistoryEntry>,
    onRevertEntry: (FlagChangeHistoryEntry) -> Unit,
    onExportEnabledOnly: () -> Unit,
    onExportDisabledOnly: () -> Unit,
    onExportModifiedOnly: () -> Unit,
    onExportUniversalRollup: () -> Unit,
    onExportHistoryLog: () -> Unit
) {
    val fmt = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, AmoledBorder, RoundedCornerShape(14.dp))
            .testTag("analysis_history_reports_card"),
        colors = CardDefaults.cardColors(containerColor = AmoledCard),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("SPECIALIZED EXPORTS & SESSION HISTORY (${history.size})", color = TextTertiary, fontSize = 11.sp, fontWeight = FontWeight.Bold)

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                BulkChip("Enabled-Only Backup", AccentGreen, onExportEnabledOnly)
                BulkChip("Disabled-Only Report", DangerRed, onExportDisabledOnly)
                BulkChip("Modified-Only Diff", WarningYellow, onExportModifiedOnly)
                BulkChip("State Summary", InfoBlue, onExportUniversalRollup)
                BulkChip("History Log", TextPrimary, onExportHistoryLog)
            }

            history.take(10).forEach { h ->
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
                        Text("${h.universalName} -> ${h.subName}", color = TextPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${fmt.format(Date(h.timestamp))} [${h.actionSource}] ${h.previousState} → ${h.newState}", color = TextSecondary, fontSize = 10.5.sp)
                    }
                    IconButton(onClick = { onRevertEntry(h) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Undo, contentDescription = "Revert change", tint = WarningYellow, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}
