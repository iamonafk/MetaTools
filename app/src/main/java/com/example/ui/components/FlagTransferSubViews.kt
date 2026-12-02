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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.RecentOperationEntry
import com.example.model.SavedFlagDraft
import com.example.model.TransferExportKind
import com.example.model.TransferFileComparisonReport
import com.example.model.TransferFileSide
import com.example.model.TransferHistoryEntry
import com.example.model.TransferPreset
import com.example.model.TransferSnapshotRecord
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
import com.example.ui.theme.UpdatedOrange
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

    var focusSection by remember { mutableStateOf("MISSING_B") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, AmoledBorder, RoundedCornerShape(14.dp)),
            colors = CardDefaults.cardColors(containerColor = AmoledCard),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("FILE A vs FILE B COMPARISON MATRIX", color = AccentGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CompareStatChip("Missing B", report.missingFromB.size, InfoBlue, focusSection == "MISSING_B", Modifier.weight(1f)) { focusSection = "MISSING_B" }
                    CompareStatChip("Missing A", report.missingFromA.size, UpdatedOrange, focusSection == "MISSING_A", Modifier.weight(1f)) { focusSection = "MISSING_A" }
                    CompareStatChip("Identical", report.identicalFlags.size, AccentGreen, focusSection == "IDENTICAL", Modifier.weight(1f)) { focusSection = "IDENTICAL" }
                    CompareStatChip("Modified", report.modifiedFlags.size, InfoBlue, focusSection == "MODIFIED", Modifier.weight(1f)) { focusSection = "MODIFIED" }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CompareStatChip("Code Conf", report.universalCodeConflicts.size, DangerRed, focusSection == "CODE_CONF", Modifier.weight(1f)) { focusSection = "CODE_CONF" }
                    CompareStatChip("Name Conf", report.universalNameConflicts.size, UpdatedOrange, focusSection == "NAME_CONF", Modifier.weight(1f)) { focusSection = "NAME_CONF" }
                    CompareStatChip("Sub Conf", report.subFlagConflicts.size, UpdatedOrange, focusSection == "SUB_CONF", Modifier.weight(1f)) { focusSection = "SUB_CONF" }
                    CompareStatChip("Duplicates", report.duplicateUniversalInA.size + report.duplicateUniversalInB.size, DangerRed, focusSection == "DUPS", Modifier.weight(1f)) { focusSection = "DUPS" }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onExportConflictReport, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Icon(Icons.Default.FileDownload, contentDescription = null, tint = UpdatedOrange, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Conflict Report", color = TextPrimary, fontSize = 11.5.sp)
                    }
                    OutlinedButton(onClick = onExportDiffReport, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Icon(Icons.Default.FileDownload, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Final Diff Report", color = TextPrimary, fontSize = 11.5.sp)
                    }
                }
                TextButton(
                    onClick = { onPreviewReport(TransferExportKind.CONFLICT_REPORT) },
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Preview JSON Conflict Report", color = InfoBlue, fontSize = 11.5.sp)
                }
            }
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, AmoledBorder, RoundedCornerShape(14.dp)),
            colors = CardDefaults.cardColors(containerColor = AmoledCard),
            shape = RoundedCornerShape(14.dp)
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
                Text(sectionTitle, color = TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)

                when (focusSection) {
                    "MISSING_B" -> report.missingFromB.take(50).forEach { f ->
                        ComparisonLineRow("#${f.sequenceNumber} ${f.name}", "Code ${f.code} • ${f.subFlags.size} subs", InfoBlue)
                    }
                    "MISSING_A" -> report.missingFromA.take(50).forEach { f ->
                        ComparisonLineRow("#${f.sequenceNumber} ${f.name}", "Code ${f.code} • ${f.subFlags.size} subs", UpdatedOrange)
                    }
                    "IDENTICAL" -> report.identicalFlags.take(50).forEach { f ->
                        ComparisonLineRow(f.name, "Code ${f.code} • ${f.subFlags.size} subs", AccentGreen)
                    }
                    "MODIFIED" -> report.modifiedFlags.take(50).forEach { (a, b) ->
                        ComparisonLineRow(a.name, "A: ${a.subFlags.size} subs vs B: ${b.subFlags.size} subs", InfoBlue)
                    }
                    "CODE_CONF" -> report.universalCodeConflicts.take(50).forEach { c ->
                        ComparisonLineRow(c.universalName, "${c.fileASummary} vs ${c.fileBSummary}", DangerRed)
                    }
                    "NAME_CONF" -> report.universalNameConflicts.take(50).forEach { c ->
                        ComparisonLineRow("Code ${c.universalCode}: ${c.universalName}", "Possible rename detected", UpdatedOrange)
                    }
                    "SUB_CONF" -> report.subFlagConflicts.take(50).forEach { c ->
                        ComparisonLineRow(c.universalName, "A: ${c.fileASummary} vs B: ${c.fileBSummary}", UpdatedOrange)
                    }
                    else -> {
                        report.duplicateUniversalInA.take(25).forEach { f ->
                            ComparisonLineRow("Dup in File A: ${f.name}", "Code ${f.code}", DangerRed)
                        }
                        report.duplicateUniversalInB.take(25).forEach { f ->
                            ComparisonLineRow("Dup in File B: ${f.name}", "Code ${f.code}", UpdatedOrange)
                        }
                        report.duplicateSubFlagsInA.take(20).forEach { s ->
                            ComparisonLineRow("Dup Sub in A", s, TextSecondary)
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
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) accent.copy(alpha = 0.16f) else AmoledBackground)
            .border(1.dp, if (selected) accent else AmoledBorder, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(count.toString(), color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        Text(label, color = if (selected) TextPrimary else TextTertiary, fontSize = 9.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ComparisonLineRow(title: String, subtitle: String, accent: Color) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(AmoledBackground)
            .border(1.dp, AmoledBorder, RoundedCornerShape(8.dp))
            .padding(8.dp)
    ) {
        Text(title, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(subtitle, color = accent, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
    var presetNameInput by remember { mutableStateOf("") }
    var showClearConfirm by remember { mutableStateOf(false) }
    val fmt = SimpleDateFormat("MM-dd HH:mm", Locale.US)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Export Hub Card (All 14 Export Types + Copy/Share)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, AmoledBorder, RoundedCornerShape(14.dp)),
            colors = CardDefaults.cardColors(containerColor = AmoledCard),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("SAF EXPORTS & PRODUCTIVITY REPORTS", color = AccentGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onTriggerExport(TransferExportKind.FILE_B) },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentGreen, contentColor = Color.Black),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_export_file_b")
                    ) {
                        Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export File B", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = { onTriggerExport(TransferExportKind.FILE_A) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_export_file_a")
                    ) {
                        Icon(Icons.Default.FileDownload, contentDescription = null, tint = InfoBlue, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export File A", color = TextPrimary, fontSize = 12.sp)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onCopySelectedAsJson, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Copy Sel JSON", color = TextPrimary, fontSize = 11.5.sp)
                    }
                    OutlinedButton(onClick = onShareSelectedFlags, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Icon(Icons.Default.Share, contentDescription = null, tint = InfoBlue, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Share Sel Flags", color = TextPrimary, fontSize = 11.5.sp)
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
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text(
                                    text = kind.title.removePrefix("Export "),
                                    color = TextPrimary,
                                    fontSize = 11.sp,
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
                        Text("Preview Summary", color = InfoBlue, fontSize = 11.5.sp)
                    }
                    TextButton(onClick = onShareReport) {
                        Text("Share Transfer Report", color = AccentGreen, fontSize = 11.5.sp)
                    }
                }
            }
        }

        // Transfer Presets Card
        Card(
            modifier = Modifier.fillMaxWidth().border(1.dp, AmoledBorder, RoundedCornerShape(14.dp)),
            colors = CardDefaults.cardColors(containerColor = AmoledCard),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Tune, contentDescription = null, tint = InfoBlue, modifier = Modifier.size(16.dp))
                    Text("TRANSFER PRESETS (${presets.size})", color = InfoBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = presetNameInput,
                        onValueChange = { presetNameInput = it },
                        label = { Text("New preset name") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = AccentGreen, unfocusedBorderColor = AmoledBorder, focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            onSavePreset(presetNameInput)
                            presetNameInput = ""
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = InfoBlue, contentColor = Color.Black),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Save") }
                }
                presets.forEach { preset ->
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
                            Text(preset.name, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text("${preset.defaultConflictAction.label} • Page ${preset.pageSize}", color = TextTertiary, fontSize = 10.sp)
                        }
                        TextButton(onClick = { onApplyPreset(preset) }) { Text("Apply", color = AccentGreen) }
                        IconButton(onClick = { onDeletePreset(preset.id) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete preset", tint = DangerRed, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
        }

        // Saved Flag Drafts Card
        if (savedDrafts.isNotEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth().border(1.dp, AmoledBorder, RoundedCornerShape(14.dp)),
                colors = CardDefaults.cardColors(containerColor = AmoledCard),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("SAVED EDITED FLAG DRAFTS (${savedDrafts.size})", color = UpdatedOrange, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    savedDrafts.forEach { draft ->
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
                                Text(draft.draftName, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Text("${draft.flag.code}:${draft.flag.name} (${draft.flag.subFlags.size} subs)", color = TextTertiary, fontSize = 10.sp)
                            }
                            TextButton(onClick = { onRestoreDraft(TransferFileSide.FILE_A, draft) }) { Text("To A", color = InfoBlue, fontSize = 11.sp) }
                            TextButton(onClick = { onRestoreDraft(TransferFileSide.FILE_B, draft) }) { Text("To B", color = AccentGreen, fontSize = 11.sp) }
                            IconButton(onClick = { onDeleteDraft(draft.id) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete draft", tint = DangerRed, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }
            }
        }

        // Automatic Snapshots Card
        if (snapshots.isNotEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth().border(1.dp, AmoledBorder, RoundedCornerShape(14.dp)),
                colors = CardDefaults.cardColors(containerColor = AmoledCard),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Restore, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(16.dp))
                        Text("AUTO BACKUP SNAPSHOTS (${snapshots.size})", color = AccentGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    snapshots.take(8).forEach { snap ->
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
                                Text("${snap.side.label}: ${snap.fileName}", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Text("${snap.flagCount} flags • ${snap.subFlagCount} subs • ${fmt.format(Date(snap.timestamp))}", color = TextTertiary, fontSize = 10.sp)
                            }
                            TextButton(onClick = { onRestoreSnapshot(snap) }) { Text("Restore", color = AccentGreen) }
                        }
                    }
                }
            }
        }

        // Transfer History Card
        Card(
            modifier = Modifier.fillMaxWidth().border(1.dp, AmoledBorder, RoundedCornerShape(14.dp)),
            colors = CardDefaults.cardColors(containerColor = AmoledCard),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.History, contentDescription = null, tint = InfoBlue, modifier = Modifier.size(16.dp))
                        Text("TRANSFER HISTORY (${history.size})", color = InfoBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    if (history.isNotEmpty()) {
                        TextButton(onClick = { showClearConfirm = true }) {
                            Text("Clear", color = DangerRed, fontSize = 11.5.sp)
                        }
                    }
                }
                if (history.isEmpty()) {
                    Text("No transfers completed yet.", color = TextTertiary, fontSize = 12.sp)
                } else {
                    history.take(12).forEach { h ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(AmoledBackground)
                                .border(1.dp, AmoledBorder, RoundedCornerShape(8.dp))
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(h.directionLabel, color = AccentGreen, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                Text(fmt.format(Date(h.timestamp)), color = TextTertiary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                            }
                            Text("Copied ${h.copiedCount} • Skipped ${h.skippedCount} • Errors ${h.errorCount}", color = TextSecondary, fontSize = 11.sp)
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
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = AmoledCard,
            title = { Text("Clear Transfer History?", color = TextPrimary) },
            text = { Text("This will remove all saved transfer history records and reset transfer counters.", color = TextSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    showClearConfirm = false
                    onClearHistory()
                }) {
                    Text("Clear History", color = DangerRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}
