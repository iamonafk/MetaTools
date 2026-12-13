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
import androidx.compose.material3.FilterChipDefaults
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
import com.example.model.AppScreenTarget
import com.example.model.SavedFlagCollection
import com.example.ui.theme.LocalMetaTheme
import com.example.ui.theme.ScreenThemeScope
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FlagStateDistributionChartCard(
    state: ParsedBackupState,
    categoryStats: List<CategoryDistributionStat>
) {
    val theme = LocalMetaTheme.current
    val total = maxOf(1, state.totalSubFlags)
    val enabledAngle = (state.totalEnabledSubFlags.toFloat() / total) * 360f
    val disabledAngle = 360f - enabledAngle

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
            .testTag("analysis_distribution_chart"),
        colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
        shape = RoundedCornerShape(theme.cardRadius)
    ) {
        Column(modifier = Modifier.padding(theme.cardPadding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "FLAG STATE VISUALIZATION & CATEGORY %",
                color = theme.textTertiary,
                fontFamily = theme.fontHeading,
                fontSize = theme.scaledSp(11f),
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(modifier = Modifier.size(90.dp), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.size(84.dp)) {
                        val stroke = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Butt)
                        drawArc(
                            color = theme.successColor,
                            startAngle = -90f,
                            sweepAngle = enabledAngle,
                            useCenter = false,
                            style = stroke
                        )
                        drawArc(
                            color = theme.errorColor.copy(alpha = 0.75f),
                            startAngle = -90f + enabledAngle,
                            sweepAngle = disabledAngle,
                            useCenter = false,
                            style = stroke
                        )
                    }
                    val pct = if (state.totalSubFlags == 0) 0 else (state.totalEnabledSubFlags * 100 / state.totalSubFlags)
                    Text(
                        text = "$pct%",
                        color = theme.textPrimary,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(14f),
                        fontWeight = FontWeight.Bold
                    )
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Enabled: ${state.totalEnabledSubFlags}",
                        color = theme.successColor,
                        fontFamily = theme.fontBody,
                        fontSize = theme.scaledSp(12f),
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Disabled: ${state.totalDisabledSubFlags}",
                        color = theme.errorColor,
                        fontFamily = theme.fontBody,
                        fontSize = theme.scaledSp(12f),
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Modified This Session: ${state.totalModifiedSubFlags}",
                        color = theme.warningColor,
                        fontFamily = theme.fontBody,
                        fontSize = theme.scaledSp(12f),
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Universal Flags: ${state.totalUniversalFlags}",
                        color = theme.textSecondary,
                        fontFamily = theme.fontBody,
                        fontSize = theme.scaledSp(11.5f)
                    )
                }
            }

            categoryStats.take(8).forEach { cat ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = cat.category,
                            color = theme.textPrimary,
                            fontFamily = theme.fontBody,
                            fontSize = theme.scaledSp(11.5f),
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = String.format(Locale.US, "%.0f%% ON (%d/%d)", cat.enabledPercent, cat.enabledCount, cat.subFlagCount),
                            color = theme.textSecondary,
                            fontFamily = theme.fontBody,
                            fontSize = theme.scaledSp(11f)
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (cat.enabledPercent / 100f).coerceIn(0f, 1f) },
                        color = theme.progressActive,
                        trackColor = theme.errorColor.copy(alpha = 0.25f),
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
    onExportSelectedTxt: () -> Unit = {},
    onExportSelectedJson: () -> Unit = {},
    onSaveAsCollection: () -> Unit,
    onClearSelection: () -> Unit
) {
    if (selectedCount == 0) return
    val theme = LocalMetaTheme.current

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(theme.cardBorderWidth, theme.accentBorder, RoundedCornerShape(theme.cardRadius))
            .testTag("analysis_bulk_selection_bar"),
        colors = CardDefaults.cardColors(containerColor = theme.accentContainer),
        shape = RoundedCornerShape(theme.cardRadius)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$selectedCount Subflags Selected",
                    color = theme.accent,
                    fontFamily = theme.fontHeading,
                    fontSize = theme.scaledSp(13f),
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Clear",
                    color = theme.errorColor,
                    fontFamily = theme.fontButton,
                    fontSize = theme.scaledSp(11.5f),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clickable(onClick = onClearSelection)
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                BulkChip("Enable All", theme.successColor, onBulkEnable)
                BulkChip("Disable All", theme.errorColor, onBulkDisable)
                BulkChip("Restore", theme.warningColor, onBulkRestore)
                BulkChip("Invert", theme.infoColor, onInvertSelection)
                BulkChip("Copy Text", theme.textPrimary, onCopySelectedText)
                BulkChip("Copy JSON", theme.textPrimary, onCopySelectedJson)
                BulkChip("Export TXT", theme.infoColor, onExportSelectedTxt)
                BulkChip("Export JSON", theme.accent, onExportSelectedJson)
                BulkChip("+ Collection", theme.accent, onSaveAsCollection)
            }
        }
    }
}

@Composable
private fun BulkChip(label: String, color: Color, onClick: () -> Unit) {
    val theme = LocalMetaTheme.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(theme.buttonRadius))
            .background(theme.inputBackground)
            .border(1.dp, theme.border, RoundedCornerShape(theme.buttonRadius))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            color = color,
            fontFamily = theme.fontButton,
            fontSize = theme.scaledSp(11f),
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun FlagAnalysisIntegrityCard(
    integrity: BackupIntegrityReport,
    onExportReport: () -> Unit
) {
    val theme = LocalMetaTheme.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
            .testTag("analysis_integrity_card"),
        colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
        shape = RoundedCornerShape(theme.cardRadius)
    ) {
        Column(modifier = Modifier.padding(theme.cardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Verified, contentDescription = null, tint = theme.accent, modifier = Modifier.size(18.dp))
                    Text(
                        text = "BACKUP INTEGRITY CHECK (${integrity.integrityScore}%)",
                        color = theme.accent,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(12f),
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "Export Report",
                    color = theme.infoColor,
                    fontFamily = theme.fontButton,
                    fontSize = theme.scaledSp(11.5f),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clickable(onClick = onExportReport)
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("analysis_export_integrity")
                )
            }
            Text("Schema: ${integrity.detectedSchema}", color = theme.textPrimary, fontFamily = theme.fontBody, fontSize = theme.scaledSp(12f))
            Text("SHA-256: ${integrity.fileChecksum.take(24)}…", color = theme.textTertiary, fontSize = theme.scaledSp(10.5f), fontFamily = FontFamily.Monospace)
            Text(
                text = "Dup Raw Keys: ${integrity.duplicateRawKeys.size} • Dup Subflags: ${integrity.duplicateSubFlagEntries.size} • Conflicts: ${integrity.conflictingStates.size} • Unsupported: ${integrity.unsupportedEntries.size} • Unknowns: ${integrity.unknownUniversalCount}/${integrity.unknownSubFlagCount}",
                color = theme.textSecondary,
                fontFamily = theme.fontBody,
                fontSize = theme.scaledSp(11.5f)
            )
            integrity.conflictingStates.take(3).forEach { conflict ->
                Text("• $conflict", color = theme.warningColor, fontFamily = theme.fontBody, fontSize = theme.scaledSp(11f))
            }
            integrity.unsupportedEntries.take(3).forEach { unsup ->
                Text("• $unsup", color = theme.errorColor, fontFamily = theme.fontBody, fontSize = theme.scaledSp(11f))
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
    val theme = LocalMetaTheme.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
            .testTag("analysis_multi_backup_card"),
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
                    text = "MULTI-BACKUP SLOTS & DIFF (${slots.size})",
                    color = theme.textTertiary,
                    fontFamily = theme.fontHeading,
                    fontSize = theme.scaledSp(11f),
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "+ Load Backup Slot",
                    color = theme.accent,
                    fontFamily = theme.fontButton,
                    fontSize = theme.scaledSp(11.5f),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clickable(onClick = onImportAdditionalSlot)
                        .padding(horizontal = 6.dp, vertical = 4.dp)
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
                    val isSelected = slot.id == activeSlotId
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSwitchSlot(slot) },
                        label = {
                            Text(
                                text = slot.state.fileName,
                                fontFamily = theme.fontBody,
                                fontSize = theme.scaledSp(11f),
                                maxLines = 1
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = theme.inputBackground,
                            labelColor = theme.textSecondary,
                            selectedContainerColor = theme.accentContainer,
                            selectedLabelColor = theme.accent
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = theme.border,
                            selectedBorderColor = theme.accentBorder
                        )
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onCompareBeforeAfterCurrent,
                    shape = RoundedCornerShape(theme.buttonRadius),
                    modifier = Modifier.weight(1f).testTag("analysis_compare_before_after")
                ) {
                    Icon(Icons.Default.CompareArrows, contentDescription = null, modifier = Modifier.size(16.dp), tint = theme.warningColor)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Before vs After Edits",
                        color = theme.warningColor,
                        fontFamily = theme.fontButton,
                        fontSize = theme.scaledSp(11f)
                    )
                }
                if (slots.size >= 2) {
                    OutlinedButton(
                        onClick = { onCompareTwoSlots(slots[0], slots[1]) },
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier.weight(1f).testTag("analysis_compare_two_slots")
                    ) {
                        Text(
                            text = "Compare #1 vs #2",
                            color = theme.infoColor,
                            fontFamily = theme.fontButton,
                            fontSize = theme.scaledSp(11f)
                        )
                    }
                }
            }

            if (comparisonReport != null) {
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
                        text = "${comparisonReport.labelA} ↔ ${comparisonReport.labelB}",
                        color = theme.textPrimary,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(12f),
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Shared=${comparisonReport.sharedFlagsCount} • Changed=${comparisonReport.changedStateCount} • Added=${comparisonReport.addedInBCount} • Removed=${comparisonReport.removedInBCount}",
                        color = theme.accent,
                        fontFamily = theme.fontBody,
                        fontSize = theme.scaledSp(11f)
                    )
                    comparisonReport.entries.take(8).forEach { entry ->
                        Text(
                            text = "• [${entry.diffKind}] ${entry.universalName} -> ${entry.subName}: ${entry.stateInA} → ${entry.stateInB}",
                            color = theme.textSecondary,
                            fontFamily = theme.fontBody,
                            fontSize = theme.scaledSp(10.5f),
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
    val theme = LocalMetaTheme.current
    var showCreateDialog by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
            .testTag("analysis_collections_card"),
        colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
        shape = RoundedCornerShape(theme.cardRadius)
    ) {
        Column(modifier = Modifier.padding(theme.cardPadding), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Bookmarks, contentDescription = null, tint = theme.accent, modifier = Modifier.size(16.dp))
                    Text(
                        text = "SAVED FLAG COLLECTIONS (${collections.size})",
                        color = theme.textTertiary,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(11f),
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Import",
                        color = theme.infoColor,
                        fontFamily = theme.fontButton,
                        fontSize = theme.scaledSp(11f),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clickable(onClick = onImportCollections)
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                    )
                    if (collections.isNotEmpty()) {
                        Text(
                            text = "Export",
                            color = theme.accent,
                            fontFamily = theme.fontButton,
                            fontSize = theme.scaledSp(11f),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clickable(onClick = onExportCollectionsJson)
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (selectedCount > 0) {
                Button(
                    onClick = { showCreateDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = theme.accentContainer, contentColor = theme.accent),
                    shape = RoundedCornerShape(theme.buttonRadius),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Save $selectedCount Selected Flags as Collection",
                        fontFamily = theme.fontButton,
                        fontSize = theme.scaledSp(12f),
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            collections.forEach { col ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(theme.inputBackground)
                        .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = col.name,
                            color = theme.textPrimary,
                            fontFamily = theme.fontHeading,
                            fontSize = theme.scaledSp(12.5f),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${col.entries.size} subflags • ${col.description.ifBlank { "Saved preset" }}",
                            color = theme.textSecondary,
                            fontFamily = theme.fontBody,
                            fontSize = theme.scaledSp(11f)
                        )
                    }
                    TextButton(onClick = { onApplyCollection(col) }) {
                        Text(
                            text = "Apply",
                            color = theme.accent,
                            fontFamily = theme.fontButton,
                            fontSize = theme.scaledSp(11.5f),
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(onClick = { onDeleteCollection(col.id) }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete collection", tint = theme.errorColor, modifier = Modifier.size(18.dp))
                    }
                }
            }

            if (collections.size >= 2) {
                OutlinedButton(
                    onClick = { onCompareTwoCollections(collections[0], collections[1]) },
                    shape = RoundedCornerShape(theme.buttonRadius),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Compare '${collections[0].name}' vs '${collections[1].name}'",
                        color = theme.infoColor,
                        fontFamily = theme.fontButton,
                        fontSize = theme.scaledSp(11.5f)
                    )
                }
            }

            if (comparisonResult != null) {
                Text(
                    text = "Comparison (${comparisonResult.collectionAName} vs ${comparisonResult.collectionBName}): Same=${comparisonResult.sharedSameStateCount}, Conflicts=${comparisonResult.stateConflictsCount}, Only A=${comparisonResult.onlyInACount}, Only B=${comparisonResult.onlyInBCount}",
                    color = theme.warningColor,
                    fontFamily = theme.fontBody,
                    fontSize = theme.scaledSp(11f)
                )
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = theme.dialog,
            shape = RoundedCornerShape(theme.dialogRadius),
            title = {
                ScreenThemeScope(AppScreenTarget.DIALOGS) {
                    val dlgTheme = LocalMetaTheme.current
                    Text(
                        text = "Save Flag Collection",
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
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Collection Name") },
                            singleLine = true,
                            shape = RoundedCornerShape(dlgTheme.searchRadius),
                            colors = dlgTheme.outlinedFieldColors()
                        )
                        OutlinedTextField(
                            value = desc,
                            onValueChange = { desc = it },
                            label = { Text("Description (Optional)") },
                            singleLine = true,
                            shape = RoundedCornerShape(dlgTheme.searchRadius),
                            colors = dlgTheme.outlinedFieldColors()
                        )
                    }
                }
            },
            confirmButton = {
                ScreenThemeScope(AppScreenTarget.DIALOGS) {
                    val dlgTheme = LocalMetaTheme.current
                    Button(
                        onClick = {
                            if (name.isNotBlank()) {
                                onCreateFromSelection(name.trim(), desc.trim())
                                showCreateDialog = false
                            }
                        },
                        colors = dlgTheme.primaryButtonColors(),
                        shape = RoundedCornerShape(dlgTheme.buttonRadius)
                    ) {
                        Text("Save", fontFamily = dlgTheme.fontButton, fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                ScreenThemeScope(AppScreenTarget.DIALOGS) {
                    val dlgTheme = LocalMetaTheme.current
                    TextButton(onClick = { showCreateDialog = false }) {
                        Text("Cancel", color = dlgTheme.textSecondary, fontFamily = dlgTheme.fontButton)
                    }
                }
            }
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
    val theme = LocalMetaTheme.current
    val fmt = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
            .testTag("analysis_history_reports_card"),
        colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
        shape = RoundedCornerShape(theme.cardRadius)
    ) {
        Column(modifier = Modifier.padding(theme.cardPadding), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "SPECIALIZED EXPORTS & SESSION HISTORY (${history.size})",
                color = theme.textTertiary,
                fontFamily = theme.fontHeading,
                fontSize = theme.scaledSp(11f),
                fontWeight = FontWeight.Bold
            )

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                BulkChip("Enabled-Only Backup", theme.successColor, onExportEnabledOnly)
                BulkChip("Disabled-Only Report", theme.errorColor, onExportDisabledOnly)
                BulkChip("Modified-Only Diff", theme.warningColor, onExportModifiedOnly)
                BulkChip("State Summary", theme.infoColor, onExportUniversalRollup)
                BulkChip("History Log", theme.textPrimary, onExportHistoryLog)
            }

            history.take(10).forEach { h ->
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
                            text = "${h.universalName} -> ${h.subName}",
                            color = theme.textPrimary,
                            fontFamily = theme.fontFlagName,
                            fontSize = theme.scaledSp(11.5f),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${fmt.format(Date(h.timestamp))} [${h.actionSource}] ${h.previousState} → ${h.newState}",
                            color = theme.textSecondary,
                            fontFamily = theme.fontBody,
                            fontSize = theme.scaledSp(10.5f)
                        )
                    }
                    IconButton(onClick = { onRevertEntry(h) }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Undo, contentDescription = "Revert change", tint = theme.warningColor, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
