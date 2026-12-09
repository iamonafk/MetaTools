package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.theme.ThemeColorMath
import com.example.data.RecentOperationEntry
import com.example.model.SavedFlagDraft
import com.example.model.TransferExportKind
import com.example.model.TransferFileComparisonReport
import com.example.model.TransferFileSide
import com.example.model.TransferHistoryEntry
import com.example.model.TransferPreset
import com.example.model.TransferSnapshotRecord
import com.example.model.AppScreenTarget
import com.example.ui.theme.LocalMetaTheme
import com.example.ui.theme.ScreenThemeScope
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TransferCompareAndConflictsSection(
    report: TransferFileComparisonReport?,
    onExportConflictReport: () -> Unit,
    onExportDiffReport: () -> Unit,
    onPreviewReport: (TransferExportKind) -> Unit
) {
    if (report == null) {
        ToolEmptyStateCard(
            icon = Icons.Default.CompareArrows,
            title = "Import File A and File B to Compare",
            subtitle = "Automatically detects missing flags, identical matches, modified flags, renamed candidates, universal code/name conflicts, and duplicate subflags."
        )
        return
    }

    val theme = LocalMetaTheme.current
    var focusSection by remember { mutableStateOf("MISSING_B") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
            colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
            shape = RoundedCornerShape(theme.cardRadius)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("FILE A vs FILE B COMPARISON MATRIX", color = theme.accent, fontFamily = theme.fontCategoryHeader, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CompareStatChip("Missing B", report.missingFromB.size, theme.infoColor, focusSection == "MISSING_B", Modifier.weight(1f)) { focusSection = "MISSING_B" }
                    CompareStatChip("Missing A", report.missingFromA.size, theme.updatedColor, focusSection == "MISSING_A", Modifier.weight(1f)) { focusSection = "MISSING_A" }
                    CompareStatChip("Identical", report.identicalFlags.size, theme.successColor, focusSection == "IDENTICAL", Modifier.weight(1f)) { focusSection = "IDENTICAL" }
                    CompareStatChip("Modified", report.modifiedFlags.size, theme.infoColor, focusSection == "MODIFIED", Modifier.weight(1f)) { focusSection = "MODIFIED" }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CompareStatChip("Code Conf", report.universalCodeConflicts.size, theme.errorColor, focusSection == "CODE_CONF", Modifier.weight(1f)) { focusSection = "CODE_CONF" }
                    CompareStatChip("Name Conf", report.universalNameConflicts.size, theme.updatedColor, focusSection == "NAME_CONF", Modifier.weight(1f)) { focusSection = "NAME_CONF" }
                    CompareStatChip("Sub Conf", report.subFlagConflicts.size, theme.updatedColor, focusSection == "SUB_CONF", Modifier.weight(1f)) { focusSection = "SUB_CONF" }
                    CompareStatChip("Duplicates", report.duplicateUniversalInA.size + report.duplicateUniversalInB.size, theme.errorColor, focusSection == "DUPS", Modifier.weight(1f)) { focusSection = "DUPS" }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onExportConflictReport, shape = RoundedCornerShape(theme.buttonRadius), modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Icon(Icons.Default.FileDownload, contentDescription = null, tint = theme.updatedColor, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Conflict Report", color = theme.textPrimary, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11.5f))
                    }
                    OutlinedButton(onClick = onExportDiffReport, shape = RoundedCornerShape(theme.buttonRadius), modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Icon(Icons.Default.FileDownload, contentDescription = null, tint = theme.accent, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Final Diff Report", color = theme.textPrimary, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11.5f))
                    }
                }
                TextButton(
                    onClick = { onPreviewReport(TransferExportKind.CONFLICT_REPORT) },
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Preview JSON Conflict Report", color = theme.infoColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11.5f))
                }
            }
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
            colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
            shape = RoundedCornerShape(theme.cardRadius)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val sectionTitle = when (focusSection) {
                    "MISSING_B" -> "Missing from File B (${report.missingFromB.size})"
                    "MISSING_A" -> "Only in File B / Missing from A (${report.missingFromA.size})"
                    "IDENTICAL" -> "Identical Flags (${report.identicalFlags.size})"
                    "MODIFIED" -> "Modified / Differing Flags (${report.modifiedFlags.size})"
                    "CODE_CONF" -> "Universal Code Conflicts (${report.universalCodeConflicts.size})"
                    "NAME_CONF" -> "Renamed / Universal Name Conflicts (${report.universalNameConflicts.size})"
                    "SUB_CONF" -> "Subflag Conflicts (${report.subFlagConflicts.size})"
                    else -> "Duplicates (A=${report.duplicateUniversalInA.size}, B=${report.duplicateUniversalInB.size})"
                }
                Text(sectionTitle, color = theme.textPrimary, fontFamily = theme.fontHeading, fontSize = theme.scaledSp(13.5f), fontWeight = FontWeight.Bold)

                when (focusSection) {
                    "MISSING_B" -> report.missingFromB.take(50).forEach { f ->
                        ComparisonLineRow("#${f.sequenceNumber} ${f.name}", "Code ${f.code} • ${f.subFlags.size} subs", theme.infoColor)
                    }
                    "MISSING_A" -> report.missingFromA.take(50).forEach { f ->
                        ComparisonLineRow("#${f.sequenceNumber} ${f.name}", "Code ${f.code} • ${f.subFlags.size} subs", theme.updatedColor)
                    }
                    "IDENTICAL" -> report.identicalFlags.take(50).forEach { f ->
                        ComparisonLineRow(f.name, "Code ${f.code} • ${f.subFlags.size} subs", theme.successColor)
                    }
                    "MODIFIED" -> report.modifiedFlags.take(50).forEach { (a, b) ->
                        ComparisonLineRow(a.name, "A: ${a.subFlags.size} subs vs B: ${b.subFlags.size} subs", theme.infoColor)
                    }
                    "CODE_CONF" -> report.universalCodeConflicts.take(50).forEach { c ->
                        ComparisonLineRow(c.universalName, "${c.fileASummary} vs ${c.fileBSummary}", theme.errorColor)
                    }
                    "NAME_CONF" -> report.universalNameConflicts.take(50).forEach { c ->
                        ComparisonLineRow("Code ${c.universalCode}: ${c.universalName}", "Possible rename detected", theme.updatedColor)
                    }
                    "SUB_CONF" -> report.subFlagConflicts.take(50).forEach { c ->
                        ComparisonLineRow(c.universalName, "A: ${c.fileASummary} vs B: ${c.fileBSummary}", theme.updatedColor)
                    }
                    else -> {
                        report.duplicateUniversalInA.take(25).forEach { f ->
                            ComparisonLineRow("Dup in File A: ${f.name}", "Code ${f.code}", theme.errorColor)
                        }
                        report.duplicateUniversalInB.take(25).forEach { f ->
                            ComparisonLineRow("Dup in File B: ${f.name}", "Code ${f.code}", theme.updatedColor)
                        }
                        report.duplicateSubFlagsInA.take(20).forEach { s ->
                            ComparisonLineRow("Dup Sub in A", s, theme.textSecondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompareStatChip(
    label: String,
    count: Int,
    accent: Color,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val theme = LocalMetaTheme.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) accent.copy(alpha = 0.16f) else theme.background)
            .border(1.dp, if (selected) accent else theme.border, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(count.toString(), color = accent, fontSize = theme.scaledSp(13f), fontWeight = FontWeight.Bold, fontFamily = theme.fontFlagCode)
        Text(label, color = if (selected) theme.textPrimary else theme.textTertiary, fontSize = theme.scaledSp(9.5f), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ComparisonLineRow(title: String, subtitle: String, accent: Color) {
    val theme = LocalMetaTheme.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(theme.background)
            .border(1.dp, theme.border, RoundedCornerShape(8.dp))
            .padding(8.dp)
    ) {
        Text(title, color = theme.textPrimary, fontFamily = theme.fontFlagName, fontSize = theme.scaledSp(12f), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(subtitle, color = accent, fontSize = theme.scaledSp(10.5f), fontFamily = theme.fontFlagCode, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun TransferReportsAndProductivitySection(
    history: List<TransferHistoryEntry>,
    presets: List<TransferPreset>,
    savedDrafts: List<SavedFlagDraft>,
    snapshots: List<TransferSnapshotRecord>,
    recentOperations: List<RecentOperationEntry>,
    onTriggerExport: (TransferExportKind) -> Unit,
    onPreviewExport: (TransferExportKind) -> Unit,
    onShareReport: () -> Unit,
    onShareSelectedFlags: () -> Unit,
    onCopySelectedAsJson: () -> Unit,
    onSavePreset: (String) -> Unit,
    onApplyPreset: (TransferPreset) -> Unit,
    onDeletePreset: (String) -> Unit,
    onRestoreDraft: (TransferFileSide, SavedFlagDraft) -> Unit,
    onDeleteDraft: (String) -> Unit,
    onRestoreSnapshot: (TransferSnapshotRecord) -> Unit,
    onClearHistory: () -> Unit
) {
    val theme = LocalMetaTheme.current
    var presetNameInput by remember { mutableStateOf("") }
    var showClearConfirm by remember { mutableStateOf(false) }
    val fmt = SimpleDateFormat("MM-dd HH:mm", Locale.US)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Export Hub Card (All 14 Export Types + Copy/Share)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
            colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
            shape = RoundedCornerShape(theme.cardRadius)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("SAF EXPORTS & PRODUCTIVITY REPORTS", color = theme.accent, fontFamily = theme.fontCategoryHeader, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onTriggerExport(TransferExportKind.FILE_B) },
                        colors = theme.primaryButtonColors(),
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_export_file_b")
                    ) {
                        Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export File B", fontFamily = theme.fontButton, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(12f))
                    }
                    OutlinedButton(
                        onClick = { onTriggerExport(TransferExportKind.FILE_A) },
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_export_file_a")
                    ) {
                        Icon(Icons.Default.FileDownload, contentDescription = null, tint = theme.infoColor, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export File A", color = theme.textPrimary, fontFamily = theme.fontButton, fontSize = theme.scaledSp(12f))
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onCopySelectedAsJson, shape = RoundedCornerShape(theme.buttonRadius), modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, tint = theme.accent, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Copy Sel JSON", color = theme.textPrimary, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11.5f))
                    }
                    OutlinedButton(onClick = onShareSelectedFlags, shape = RoundedCornerShape(theme.buttonRadius), modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Icon(Icons.Default.Share, contentDescription = null, tint = theme.infoColor, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Share Sel Flags", color = theme.textPrimary, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11.5f))
                    }
                }

                val extraKinds = TransferExportKind.entries.filter {
                    it != TransferExportKind.FILE_A && it != TransferExportKind.FILE_B
                }
                extraKinds.chunked(2).forEach { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { kind ->
                            OutlinedButton(
                                onClick = { onTriggerExport(kind) },
                                shape = RoundedCornerShape(theme.buttonRadius),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text(
                                    text = kind.title.removePrefix("Export "),
                                    color = theme.textPrimary,
                                    fontFamily = theme.fontButton,
                                    fontSize = theme.scaledSp(11f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { onPreviewExport(TransferExportKind.TRANSFER_REPORT) }) {
                        Text("Preview Summary", color = theme.infoColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11.5f))
                    }
                    TextButton(onClick = onShareReport) {
                        Text("Share Transfer Report", color = theme.accent, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11.5f))
                    }
                }
            }
        }

        // Transfer Presets Card
        Card(
            modifier = Modifier.fillMaxWidth().border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
            colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
            shape = RoundedCornerShape(theme.cardRadius)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Tune, contentDescription = null, tint = theme.infoColor, modifier = Modifier.size(16.dp))
                    Text("TRANSFER PRESETS (${presets.size})", color = theme.infoColor, fontFamily = theme.fontCategoryHeader, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = presetNameInput,
                        onValueChange = { presetNameInput = it },
                        label = { Text("New preset name") },
                        singleLine = true,
                        colors = theme.outlinedFieldColors(theme.background),
                        modifier = Modifier.weight(1f)
                    )
                    val onInfo = Color(ThemeColorMath.ensureReadableForeground(0xFFFFFFFFL, theme.infoColor.toArgb().toLong()))
                    Button(
                        onClick = {
                            onSavePreset(presetNameInput)
                            presetNameInput = ""
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = theme.infoColor, contentColor = onInfo),
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Save", fontFamily = theme.fontButton) }
                }
                presets.forEach { preset ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(theme.background)
                            .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(preset.name, color = theme.textPrimary, fontSize = theme.scaledSp(12f), fontWeight = FontWeight.SemiBold)
                            Text("${preset.defaultConflictAction.label} • Page ${preset.pageSize}", color = theme.textTertiary, fontSize = theme.scaledSp(10f))
                        }
                        TextButton(onClick = { onApplyPreset(preset) }) { Text("Apply", color = theme.accent, fontFamily = theme.fontButton) }
                        IconButton(onClick = { onDeletePreset(preset.id) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete preset", tint = theme.errorColor, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
        }

        // Saved Flag Drafts Card
        if (savedDrafts.isNotEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth().border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
                colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
                shape = RoundedCornerShape(theme.cardRadius)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("SAVED EDITED FLAG DRAFTS (${savedDrafts.size})", color = theme.updatedColor, fontFamily = theme.fontCategoryHeader, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                    savedDrafts.forEach { draft ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(theme.background)
                                .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(draft.draftName, color = theme.textPrimary, fontSize = theme.scaledSp(12f), fontWeight = FontWeight.SemiBold)
                                Text("${draft.flag.code}:${draft.flag.name} (${draft.flag.subFlags.size} subs)", color = theme.textTertiary, fontSize = theme.scaledSp(10f))
                            }
                            TextButton(onClick = { onRestoreDraft(TransferFileSide.FILE_A, draft) }) { Text("To A", color = theme.infoColor, fontSize = theme.scaledSp(11f)) }
                            TextButton(onClick = { onRestoreDraft(TransferFileSide.FILE_B, draft) }) { Text("To B", color = theme.accent, fontSize = theme.scaledSp(11f)) }
                            IconButton(onClick = { onDeleteDraft(draft.id) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete draft", tint = theme.errorColor, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }
            }
        }

        // Automatic Snapshots Card
        if (snapshots.isNotEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth().border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
                colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
                shape = RoundedCornerShape(theme.cardRadius)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Restore, contentDescription = null, tint = theme.accent, modifier = Modifier.size(16.dp))
                        Text("AUTO BACKUP SNAPSHOTS (${snapshots.size})", color = theme.accent, fontFamily = theme.fontCategoryHeader, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                    }
                    snapshots.take(8).forEach { snap ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(theme.background)
                                .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${snap.side.label}: ${snap.fileName}", color = theme.textPrimary, fontSize = theme.scaledSp(12f), fontWeight = FontWeight.SemiBold)
                                Text("${snap.flagCount} flags • ${snap.subFlagCount} subs • ${fmt.format(Date(snap.timestamp))}", color = theme.textTertiary, fontSize = theme.scaledSp(10f))
                            }
                            TextButton(onClick = { onRestoreSnapshot(snap) }) { Text("Restore", color = theme.accent, fontFamily = theme.fontButton) }
                        }
                    }
                }
            }
        }

        // Transfer History Card
        Card(
            modifier = Modifier.fillMaxWidth().border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
            colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
            shape = RoundedCornerShape(theme.cardRadius)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.History, contentDescription = null, tint = theme.infoColor, modifier = Modifier.size(16.dp))
                        Text("TRANSFER HISTORY (${history.size})", color = theme.infoColor, fontFamily = theme.fontCategoryHeader, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                    }
                    if (history.isNotEmpty()) {
                        TextButton(onClick = { showClearConfirm = true }) {
                            Text("Clear", color = theme.errorColor, fontSize = theme.scaledSp(11.5f))
                        }
                    }
                }
                if (history.isEmpty()) {
                    Text("No transfers completed yet.", color = theme.textTertiary, fontSize = theme.scaledSp(12f))
                } else {
                    history.take(12).forEach { h ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(theme.background)
                                .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(h.directionLabel, color = theme.accent, fontSize = theme.scaledSp(11.5f), fontWeight = FontWeight.Bold)
                                Text(fmt.format(Date(h.timestamp)), color = theme.textTertiary, fontSize = theme.scaledSp(10f), fontFamily = theme.fontFlagCode)
                            }
                            Text("Copied ${h.copiedCount} • Skipped ${h.skippedCount} • Errors ${h.errorCount}", color = theme.textSecondary, fontSize = theme.scaledSp(11f))
                        }
                    }
                }
            }
        }

        RecentActivityDrawerCard(
            recentFiles = emptyList(),
            recentOps = recentOperations
        )
    }

    if (showClearConfirm) {
        ScreenThemeScope(AppScreenTarget.DIALOGS) {
            val dTheme = LocalMetaTheme.current
            AlertDialog(
                onDismissRequest = { showClearConfirm = false },
                containerColor = dTheme.dialog,
                shape = RoundedCornerShape(dTheme.dialogRadius),
                title = { Text("Clear Transfer History?", color = dTheme.textPrimary, fontFamily = dTheme.fontDialog) },
                text = { Text("This will remove all saved transfer history records and reset transfer counters.", color = dTheme.textSecondary) },
                confirmButton = {
                    TextButton(onClick = {
                        showClearConfirm = false
                        onClearHistory()
                    }) {
                        Text("Clear History", color = dTheme.errorColor, fontFamily = dTheme.fontButton, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showClearConfirm = false }) {
                        Text("Cancel", color = dTheme.textSecondary, fontFamily = dTheme.fontButton)
                    }
                }
            )
        }
    }
}
