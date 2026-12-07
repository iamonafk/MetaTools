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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.FlagTransferEngine
import com.example.data.FlagTransferParserEngine
import com.example.data.MetaConfigParser
import com.example.model.ConflictResolutionAction
import com.example.model.PendingTransferRequest
import com.example.model.SavedSelectionGroup
import com.example.model.TransferFileSide
import com.example.model.TransferFlagChangeEntry
import com.example.model.TransferSubFlag
import com.example.model.TransferUniversalFlag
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
import com.example.ui.theme.UpdatedOrange
import java.util.UUID

@Composable
private fun darkFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = AccentGreen,
    unfocusedBorderColor = AmoledBorder,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    cursorColor = AccentGreen,
    focusedLabelColor = AccentGreen,
    unfocusedLabelColor = TextSecondary
)

@Composable
fun FlagEditDetailDialog(
    flag: TransferUniversalFlag,
    side: TransferFileSide,
    flagChangeHistory: List<TransferFlagChangeEntry>,
    onDismiss: () -> Unit,
    onSaveChanges: (TransferUniversalFlag) -> Unit,
    onCopyEditedToB: (TransferUniversalFlag) -> Unit,
    onSaveAsDraft: (TransferUniversalFlag, String) -> Unit,
    onResetToOriginal: () -> Unit
) {
    var editedName by remember(flag.id) { mutableStateOf(flag.name) }
    var editedCode by remember(flag.id) { mutableStateOf(flag.code) }
    var editedCategory by remember(flag.id) { mutableStateOf(flag.category) }
    var editedSubs by remember(flag.id) { mutableStateOf(flag.subFlags) }
    var showPreview by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var validationErrors by remember { mutableStateOf<List<String>>(emptyList()) }

    fun buildCandidate(): TransferUniversalFlag {
        val updatedSubs = editedSubs.mapIndexed { idx, s ->
            val modifiedSub = s.code != s.originalCode || s.name != s.originalName || s.isModified
            s.copy(
                number = idx + 1,
                isUnknown = s.name.isBlank() || s.name.startsWith("Unknown"),
                isModified = modifiedSub
            )
        }
        return flag.copy(
            code = editedCode.trim(),
            name = editedName.trim(),
            category = editedCategory.trim().ifEmpty { MetaConfigParser.detectCategory(editedName) },
            subFlags = updatedSubs,
            isModified = editedCode.trim() != flag.originalCode || editedName.trim() != flag.originalName || updatedSubs != flag.originalSubFlags
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 680.dp)
                .border(1.dp, AmoledBorder, RoundedCornerShape(16.dp))
                .testTag("flag_edit_detail_dialog"),
            colors = CardDefaults.cardColors(containerColor = AmoledCard),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Edit Flag #${flag.sequenceNumber} (${side.label})",
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Original: ${flag.originalCode}:${flag.originalName}",
                            color = TextTertiary,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close editor", tint = TextSecondary)
                    }
                }

                if (validationErrors.isNotEmpty()) {
                    ValidationNoticeBanner(
                        title = "Validation Errors",
                        message = validationErrors.joinToString("\n"),
                        tone = BannerTone.ERROR
                    )
                }

                OutlinedTextField(
                    value = editedName,
                    onValueChange = {
                        editedName = it
                        validationErrors = emptyList()
                    },
                    label = { Text("Universal Flag Name") },
                    singleLine = true,
                    colors = darkFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_universal_name_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = editedCode,
                        onValueChange = {
                            editedCode = it
                            validationErrors = emptyList()
                        },
                        label = { Text("Universal Code") },
                        singleLine = true,
                        colors = darkFieldColors(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("edit_universal_code_input")
                    )
                    OutlinedTextField(
                        value = editedCategory,
                        onValueChange = { editedCategory = it },
                        label = { Text("Category") },
                        singleLine = true,
                        colors = darkFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                }

                // Subflags Editor Section
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SUBFLAGS (${editedSubs.size})",
                        color = AccentGreen,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedButton(
                        onClick = {
                            val nextNum = editedSubs.size + 1
                            editedSubs = editedSubs + TransferSubFlag(
                                number = nextNum,
                                code = "${editedSubs.size}",
                                name = "new_subflag_$nextNum",
                                originalCode = "",
                                originalName = "",
                                isModified = true
                            )
                        },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .testTag("btn_add_subflag")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Subflag", color = TextPrimary, fontSize = 11.5.sp)
                    }
                }

                editedSubs.forEachIndexed { idx, sub ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(AmoledBackground)
                            .border(1.dp, AmoledBorder, RoundedCornerShape(10.dp))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Subflag #${idx + 1} (orig: ${sub.originalCode}:${sub.originalName.ifBlank { "none" }})",
                                color = TextTertiary,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.weight(1f)
                            )
                            Row {
                                IconButton(
                                    enabled = idx > 0,
                                    onClick = {
                                        val m = editedSubs.toMutableList()
                                        val item = m.removeAt(idx)
                                        m.add(idx - 1, item)
                                        editedSubs = m
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Default.ArrowUpward, contentDescription = "Move up", tint = if (idx > 0) TextSecondary else TextTertiary, modifier = Modifier.size(15.dp))
                                }
                                IconButton(
                                    enabled = idx < editedSubs.lastIndex,
                                    onClick = {
                                        val m = editedSubs.toMutableList()
                                        val item = m.removeAt(idx)
                                        m.add(idx + 1, item)
                                        editedSubs = m
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Default.ArrowDownward, contentDescription = "Move down", tint = if (idx < editedSubs.lastIndex) TextSecondary else TextTertiary, modifier = Modifier.size(15.dp))
                                }
                                IconButton(
                                    onClick = {
                                        val copy = sub.copy(
                                            id = UUID.randomUUID().toString(),
                                            name = "${sub.name}_copy",
                                            isModified = true
                                        )
                                        val m = editedSubs.toMutableList()
                                        m.add(idx + 1, copy)
                                        editedSubs = m
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate subflag", tint = InfoBlue, modifier = Modifier.size(15.dp))
                                }
                                IconButton(
                                    onClick = {
                                        editedSubs = editedSubs.filterIndexed { i, _ -> i != idx }
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove subflag", tint = DangerRed, modifier = Modifier.size(15.dp))
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = sub.code,
                                onValueChange = { valStr ->
                                    editedSubs = editedSubs.mapIndexed { i, s ->
                                        if (i == idx) s.copy(code = valStr, isModified = true) else s
                                    }
                                },
                                label = { Text("Code") },
                                singleLine = true,
                                colors = darkFieldColors(),
                                modifier = Modifier.weight(0.32f)
                            )
                            OutlinedTextField(
                                value = sub.name,
                                onValueChange = { valStr ->
                                    editedSubs = editedSubs.mapIndexed { i, s ->
                                        if (i == idx) s.copy(name = valStr, isModified = true) else s
                                    }
                                },
                                label = { Text("Subflag Name") },
                                singleLine = true,
                                colors = darkFieldColors(),
                                modifier = Modifier.weight(0.50f)
                            )
                            if (sub.isBooleanValue) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.weight(0.18f)
                                ) {
                                    Text(
                                        text = if (sub.isEnabled) "ON" else "OFF",
                                        color = if (sub.isEnabled) AccentGreen else DangerRed,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Switch(
                                        checked = sub.isEnabled,
                                        onCheckedChange = { enabledNow ->
                                            editedSubs = editedSubs.mapIndexed { i, s ->
                                                if (i == idx) FlagTransferParserEngine.applySubFlagEnabled(s, enabledNow) else s
                                            }
                                        },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.Black,
                                            checkedTrackColor = AccentGreen,
                                            uncheckedThumbColor = TextSecondary,
                                            uncheckedTrackColor = AmoledCard
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                // Original vs Edited Preview & Per-Flag Change History Toggles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showPreview = !showPreview },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Preview, contentDescription = null, tint = InfoBlue, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(if (showPreview) "Hide Preview" else "Preview Entry", color = TextPrimary, fontSize = 11.5.sp)
                    }
                    OutlinedButton(
                        onClick = { showHistory = !showHistory },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text("History (${flagChangeHistory.size})", color = TextSecondary, fontSize = 11.5.sp)
                    }
                }

                if (showPreview) {
                    val candidate = buildCandidate()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(AmoledBackground)
                            .border(1.dp, InfoBlue.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("ORIGINAL vs EDITED PREVIEW", color = InfoBlue, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text("Before: ${flag.rawEntryString}", color = TextTertiary, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace)
                        Text("After:  ${FlagTransferParserEngine.buildMappingLineFromFlag(candidate)}", color = AccentGreen, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace)
                    }
                }

                if (showHistory) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(AmoledBackground)
                            .border(1.dp, AmoledBorder, RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("PER-FLAG CHANGE HISTORY", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        if (flagChangeHistory.isEmpty()) {
                            Text("No saved edits recorded for this flag yet.", color = TextTertiary, fontSize = 11.sp)
                        } else {
                            flagChangeHistory.take(10).forEach { h ->
                                Text("${h.fieldChanged}: ${h.oldValue} → ${h.newValue}", color = TextSecondary, fontSize = 10.5.sp)
                            }
                        }
                    }
                }

                HorizontalDivider(color = AmoledBorder)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            editedName = flag.originalName.ifBlank { flag.name }
                            editedCode = flag.originalCode.ifBlank { flag.code }
                            editedSubs = flag.originalSubFlags
                            onResetToOriginal()
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Restore, contentDescription = null, tint = UpdatedOrange, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reset Flag", color = UpdatedOrange, fontSize = 11.5.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            val cand = buildCandidate()
                            val errs = FlagTransferEngine.validateFlagEdit(cand)
                            if (errs.isNotEmpty()) {
                                validationErrors = errs
                            } else {
                                onSaveAsDraft(cand, "${cand.name} draft")
                            }
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text("Save Draft", color = TextPrimary, fontSize = 11.5.sp)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Cancel", color = TextSecondary)
                    }
                    OutlinedButton(
                        onClick = {
                            val cand = buildCandidate()
                            val errs = FlagTransferEngine.validateFlagEdit(cand)
                            if (errs.isNotEmpty()) {
                                validationErrors = errs
                            } else {
                                onSaveChanges(cand)
                                onDismiss()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_save_edited_flag")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, tint = InfoBlue, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Save Changes", color = TextPrimary, fontSize = 12.sp)
                    }
                    if (side == TransferFileSide.FILE_A) {
                        Button(
                            onClick = {
                                val cand = buildCandidate()
                                val errs = FlagTransferEngine.validateFlagEdit(cand)
                                if (errs.isNotEmpty()) {
                                    validationErrors = errs
                                } else {
                                    onSaveChanges(cand)
                                    onCopyEditedToB(cand)
                                    onDismiss()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AccentGreen, contentColor = Color.Black),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_copy_edited_to_b")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Copy to B", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TransferConfirmationAndConflictDialog(
    request: PendingTransferRequest,
    onActionChange: (String, ConflictResolutionAction) -> Unit,
    onApplyToAllConflicts: (ConflictResolutionAction, Boolean) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    var saveAsDefaultPref by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 640.dp)
                .border(
                    1.dp,
                    if (request.conflicts.isNotEmpty() || request.isCopyAllAction) UpdatedOrange else AccentGreen,
                    RoundedCornerShape(16.dp)
                )
                .testTag("transfer_confirm_conflict_dialog"),
            colors = CardDefaults.cardColors(containerColor = AmoledCard),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (request.conflicts.isNotEmpty()) "Confirm & Resolve Conflicts" else "Confirm Transfer",
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Cancel transfer", tint = TextSecondary)
                    }
                }

                Text(
                    text = request.title,
                    color = if (request.isCopyAllAction) UpdatedOrange else AccentGreen,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Text(
                    text = "${request.nonConflictingFlags.size} new entries ready • ${request.conflicts.size} duplicates/conflicts detected",
                    color = TextSecondary,
                    fontSize = 12.sp
                )

                if (request.conflicts.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(AmoledBackground)
                            .border(1.dp, UpdatedOrange.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "APPLY ACTION TO ALL ${request.conflicts.size} CONFLICTS",
                            color = UpdatedOrange,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ConflictResolutionAction.entries.forEach { action ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(AmoledCard)
                                        .border(1.dp, AmoledBorder, RoundedCornerShape(8.dp))
                                        .clickable { onApplyToAllConflicts(action, saveAsDefaultPref) }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(action.label, color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = saveAsDefaultPref,
                                onCheckedChange = { saveAsDefaultPref = it },
                                colors = CheckboxDefaults.colors(checkedColor = AccentGreen, checkmarkColor = Color.Black)
                            )
                            Text("Save choice as default conflict preference", color = TextSecondary, fontSize = 11.sp)
                        }
                    }

                    request.conflicts.take(40).forEach { conflict ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(AmoledBackground)
                                .border(1.dp, AmoledBorder, RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = UpdatedOrange, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "${conflict.incomingFlag.code}:${conflict.incomingFlag.name}",
                                    color = TextPrimary,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Text(conflict.matchReason, color = UpdatedOrange, fontSize = 11.sp)
                            Text(
                                text = "Existing: ${conflict.existingFlagInB.subFlags.size} subs | Incoming: ${conflict.incomingFlag.subFlags.size} subs",
                                color = TextSecondary,
                                fontSize = 10.5.sp,
                                fontFamily = FontFamily.Monospace
                            )
                            if (conflict.subFlagConflicts.isNotEmpty()) {
                                conflict.subFlagConflicts.take(4).forEach { sd ->
                                    Text(
                                        text = "• ${sd.conflictReason}: ${sd.existingSubCode ?: "?"}:${sd.existingSubName ?: "?"} → ${sd.incomingSubCode}:${sd.incomingSubName}",
                                        color = TextTertiary,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ConflictResolutionAction.entries.forEach { act ->
                                    if (act == ConflictResolutionAction.KEEP_BOTH && !conflict.canKeepBoth) return@forEach
                                    val selected = conflict.selectedAction == act
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (selected) AccentGreenContainer else AmoledCard)
                                            .border(
                                                1.dp,
                                                if (selected) AccentGreen else AmoledBorder,
                                                RoundedCornerShape(8.dp)
                                            )
                                            .clickable { onActionChange(conflict.incomingFlag.id, act) }
                                            .padding(horizontal = 8.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            text = act.label,
                                            color = if (selected) AccentGreen else TextSecondary,
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (request.conflicts.size > 40) {
                        Text(
                            text = "Showing first 40 conflicts (${request.conflicts.size - 40} more will follow the default/batch rule).",
                            color = TextTertiary,
                            fontSize = 11.sp
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text("Cancel", color = TextSecondary)
                    }
                    Button(
                        onClick = onConfirm,
                        colors = ButtonDefaults.buttonColors(containerColor = AccentGreen, contentColor = Color.Black),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_confirm_transfer")
                    ) {
                        Text("Transfer Now", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun AdvancedSelectionDialog(
    activeSide: TransferFileSide,
    activeCategoryFilter: String,
    categories: List<String>,
    categoryCounts: Map<String, Int>,
    savedGroups: List<SavedSelectionGroup>,
    onSelectNumberRange: (side: TransferFileSide, from: Int, to: Int, applyCategoryFilter: Boolean, replaceExisting: Boolean) -> Unit,
    onSelectCodeRange: (Long, Long) -> Unit,
    onSelectByName: (String) -> Unit,
    onSelectCategoryFlags: (side: TransferFileSide, category: String, includeSubFlags: Boolean) -> Unit,
    onDeselectCategoryFlags: (side: TransferFileSide, category: String) -> Unit,
    onSelectCategorySubFlags: (side: TransferFileSide, category: String) -> Unit,
    onSelectBySubFlagCount: (Int, Int?) -> Unit,
    onSaveSelectionGroup: (side: TransferFileSide, name: String) -> Unit,
    onRenameGroup: (groupId: String, newName: String) -> Unit,
    onRestoreGroup: (side: TransferFileSide, SavedSelectionGroup) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onExportGroup: (SavedSelectionGroup) -> Unit,
    onCopyGroupToB: (SavedSelectionGroup) -> Unit,
    onDismiss: () -> Unit
) {
    var targetSide by remember(activeSide) { mutableStateOf(activeSide) }
    var numFrom by remember { mutableStateOf("1") }
    var numTo by remember { mutableStateOf("50") }
    var applyCatFilterToRange by remember { mutableStateOf(true) }
    var replaceSelectionOnRange by remember { mutableStateOf(true) }
    var codeMin by remember { mutableStateOf("") }
    var codeMax by remember { mutableStateOf("") }
    var nameQuery by remember { mutableStateOf("") }
    var minSubCount by remember { mutableStateOf("1") }
    var maxSubCount by remember { mutableStateOf("") }
    var groupName by remember { mutableStateOf("") }
    var selectedCatForAction by remember(activeCategoryFilter) {
        mutableStateOf(
            if (activeCategoryFilter != "All Categories") activeCategoryFilter
            else categories.firstOrNull { it != "All Categories" } ?: "All Categories"
        )
    }
    var renamingGroup by remember { mutableStateOf<SavedSelectionGroup?>(null) }
    var renameText by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .border(1.dp, AmoledBorder, RoundedCornerShape(16.dp)),
            colors = CardDefaults.cardColors(containerColor = AmoledCard),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Selection Tools & Collections", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = TextSecondary)
                    }
                }

                // Target Side Switcher (File A vs File B kept independent)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TransferFileSide.entries.forEach { sideOption ->
                        val selected = targetSide == sideOption
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) AccentGreenContainer else AmoledBackground)
                                .border(1.dp, if (selected) AccentGreen else AmoledBorder, RoundedCornerShape(8.dp))
                                .clickable { targetSide = sideOption }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = sideOption.label,
                                color = if (selected) AccentGreen else TextSecondary,
                                fontSize = 11.5.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                // 1. Flag Number Range (Independent for File A and File B + category filter option)
                Text("Select by Flag Number Range (${targetSide.label})", color = AccentGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = numFrom,
                        onValueChange = { numFrom = it },
                        label = { Text("From Flag") },
                        singleLine = true,
                        colors = darkFieldColors(),
                        modifier = Modifier.weight(1f).testTag("input_range_from")
                    )
                    OutlinedTextField(
                        value = numTo,
                        onValueChange = { numTo = it },
                        label = { Text("To Flag") },
                        singleLine = true,
                        colors = darkFieldColors(),
                        modifier = Modifier.weight(1f).testTag("input_range_to")
                    )
                    Button(
                        onClick = {
                            onSelectNumberRange(
                                targetSide,
                                numFrom.toIntOrNull() ?: 1,
                                numTo.toIntOrNull() ?: 50,
                                applyCatFilterToRange,
                                replaceSelectionOnRange
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentGreen, contentColor = Color.Black),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("btn_apply_number_range")
                    ) { Text("Select") }
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = applyCatFilterToRange,
                        onCheckedChange = { applyCatFilterToRange = it },
                        colors = CheckboxDefaults.colors(checkedColor = AccentGreen, checkmarkColor = Color.Black)
                    )
                    Text("Apply category filter ($activeCategoryFilter)", color = TextSecondary, fontSize = 11.sp, modifier = Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = replaceSelectionOnRange,
                        onCheckedChange = { replaceSelectionOnRange = it },
                        colors = CheckboxDefaults.colors(checkedColor = AccentGreen, checkmarkColor = Color.Black)
                    )
                    Text("Select only this range (uncheck to add)", color = TextSecondary, fontSize = 11.sp)
                }

                // 2. Category-Wise Select All / Deselect All + Subflag selection
                HorizontalDivider(color = AmoledBorder)
                Text("Category-Wise Selection (${targetSide.label})", color = AccentGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.filter { it != "All Categories" }.forEach { cat ->
                        val count = categoryCounts[cat] ?: 0
                        val sel = selectedCatForAction == cat
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (sel) AccentGreenContainer else AmoledBackground)
                                .border(1.dp, if (sel) AccentGreen else AmoledBorder, RoundedCornerShape(8.dp))
                                .clickable { selectedCatForAction = cat }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "$cat ($count Flags)",
                                color = if (sel) AccentGreen else TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val catCount = categoryCounts[selectedCatForAction] ?: 0
                    OutlinedButton(
                        onClick = { onSelectCategoryFlags(targetSide, selectedCatForAction, false) },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.heightIn(min = 42.dp).testTag("btn_dialog_cat_select")
                    ) {
                        Text("Select All $selectedCatForAction Flags ($catCount)", color = AccentGreen, fontSize = 11.sp)
                    }
                    OutlinedButton(
                        onClick = { onDeselectCategoryFlags(targetSide, selectedCatForAction) },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.heightIn(min = 42.dp).testTag("btn_dialog_cat_deselect")
                    ) {
                        Text("Deselect All $selectedCatForAction Flags", color = TextSecondary, fontSize = 11.sp)
                    }
                    OutlinedButton(
                        onClick = { onSelectCategorySubFlags(targetSide, selectedCatForAction) },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.heightIn(min = 42.dp).testTag("btn_dialog_cat_subflags")
                    ) {
                        Text("Select $selectedCatForAction Subflags", color = InfoBlue, fontSize = 11.sp)
                    }
                }

                // 3. Code Range / Name Query / Subflag Count (File A helpers)
                if (targetSide == TransferFileSide.FILE_A) {
                    HorizontalDivider(color = AmoledBorder)
                    Text("Select by Universal Code Range", color = AccentGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = codeMin, onValueChange = { codeMin = it }, label = { Text("Min Code") }, singleLine = true, colors = darkFieldColors(), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = codeMax, onValueChange = { codeMax = it }, label = { Text("Max Code") }, singleLine = true, colors = darkFieldColors(), modifier = Modifier.weight(1f))
                        Button(
                            onClick = {
                                val lo = codeMin.toLongOrNull() ?: 0L
                                val hi = codeMax.toLongOrNull() ?: Long.MAX_VALUE
                                onSelectCodeRange(lo, hi)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AccentGreen, contentColor = Color.Black),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Select") }
                    }

                    Text("Select by Universal Flag Name", color = AccentGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = nameQuery, onValueChange = { nameQuery = it }, label = { Text("Name contains") }, singleLine = true, colors = darkFieldColors(), modifier = Modifier.weight(1f))
                        Button(
                            onClick = { onSelectByName(nameQuery) },
                            colors = ButtonDefaults.buttonColors(containerColor = AccentGreen, contentColor = Color.Black),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Select") }
                    }

                    Text("Select by Subflag Count", color = AccentGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = minSubCount, onValueChange = { minSubCount = it }, label = { Text("Min Subs") }, singleLine = true, colors = darkFieldColors(), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = maxSubCount, onValueChange = { maxSubCount = it }, label = { Text("Max (opt)") }, singleLine = true, colors = darkFieldColors(), modifier = Modifier.weight(1f))
                        Button(
                            onClick = { onSelectBySubFlagCount(minSubCount.toIntOrNull() ?: 0, maxSubCount.toIntOrNull()) },
                            colors = ButtonDefaults.buttonColors(containerColor = AccentGreen, contentColor = Color.Black),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Select") }
                    }
                }

                HorizontalDivider(color = AmoledBorder)

                // 4. Selection Collections (Save, Rename, Restore, Delete, Export, Copy to File B)
                val sideCollections = savedGroups.filter { it.side == targetSide }
                Text("Selection Collections (${sideCollections.size} in ${targetSide.label})", color = InfoBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = groupName,
                        onValueChange = { groupName = it },
                        label = { Text("Collection name (e.g. Reels Flags)") },
                        singleLine = true,
                        colors = darkFieldColors(),
                        modifier = Modifier.weight(1f).testTag("input_collection_name")
                    )
                    Button(
                        onClick = {
                            onSaveSelectionGroup(targetSide, groupName)
                            groupName = ""
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = InfoBlue, contentColor = Color.Black),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("btn_save_collection")
                    ) { Text("Save") }
                }

                if (sideCollections.isEmpty()) {
                    Text(
                        text = "No saved collections for ${targetSide.label} yet.",
                        color = TextTertiary,
                        fontSize = 11.sp
                    )
                } else {
                    sideCollections.forEach { g ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(AmoledBackground)
                                .border(1.dp, AmoledBorder, RoundedCornerShape(8.dp))
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(g.name, color = TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                    Text("${g.flagNames.size} flags • ${g.subFlagKeys.size} subflags • ${g.side.label}", color = TextTertiary, fontSize = 10.sp)
                                }
                                IconButton(
                                    onClick = {
                                        renamingGroup = g
                                        renameText = g.name
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Rename collection", tint = InfoBlue, modifier = Modifier.size(16.dp))
                                }
                                IconButton(onClick = { onDeleteGroup(g.id) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete collection", tint = DangerRed, modifier = Modifier.size(16.dp))
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                TextButton(onClick = { onRestoreGroup(targetSide, g) }) {
                                    Text("Restore", color = AccentGreen, fontSize = 11.sp)
                                }
                                TextButton(onClick = { onExportGroup(g) }) {
                                    Text("Export JSON", color = InfoBlue, fontSize = 11.sp)
                                }
                                if (g.side == TransferFileSide.FILE_A) {
                                    TextButton(onClick = { onCopyGroupToB(g) }) {
                                        Text("Copy to File B", color = UpdatedOrange, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    renamingGroup?.let { target ->
        AlertDialog(
            onDismissRequest = { renamingGroup = null },
            containerColor = AmoledCard,
            title = { Text("Rename Collection", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("New collection name") },
                    singleLine = true,
                    colors = darkFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRenameGroup(target.id, renameText)
                        renamingGroup = null
                    }
                ) { Text("Rename", color = AccentGreen, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { renamingGroup = null }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }
}

@Composable
fun BulkEditAndFindReplaceDialog(
    selectedCount: Int,
    onApply: (find: String, replace: String, targetNames: Boolean, targetCodes: Boolean, includeSubFlags: Boolean, categoryOverride: String?) -> Unit,
    onDismiss: () -> Unit
) {
    var findText by remember { mutableStateOf("") }
    var replaceText by remember { mutableStateOf("") }
    var targetNames by remember { mutableStateOf(true) }
    var targetCodes by remember { mutableStateOf(false) }
    var includeSubFlags by remember { mutableStateOf(true) }
    var categoryOverride by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, AmoledBorder, RoundedCornerShape(16.dp)),
            colors = CardDefaults.cardColors(containerColor = AmoledCard),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Bulk Edit & Find/Replace ($selectedCount selected)", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                OutlinedTextField(value = findText, onValueChange = { findText = it }, label = { Text("Find text or code") }, singleLine = true, colors = darkFieldColors(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = replaceText, onValueChange = { replaceText = it }, label = { Text("Replace with") }, singleLine = true, colors = darkFieldColors(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = categoryOverride, onValueChange = { categoryOverride = it }, label = { Text("Override Category (optional)") }, singleLine = true, colors = darkFieldColors(), modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Target Names", color = TextSecondary, fontSize = 12.sp)
                    Switch(checked = targetNames, onCheckedChange = { targetNames = it }, colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = AccentGreen))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Target Codes", color = TextSecondary, fontSize = 12.sp)
                    Switch(checked = targetCodes, onCheckedChange = { targetCodes = it }, colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = AccentGreen))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Include Subflags", color = TextSecondary, fontSize = 12.sp)
                    Switch(checked = includeSubFlags, onCheckedChange = { includeSubFlags = it }, colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = AccentGreen))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Text("Cancel", color = TextSecondary)
                    }
                    Button(
                        onClick = {
                            onApply(findText, replaceText, targetNames, targetCodes, includeSubFlags, categoryOverride.trim().ifEmpty { null })
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentGreen, contentColor = Color.Black),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text("Apply Edits", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun TransferFilenamePromptDialog(
    title: String,
    initialFileName: String,
    onConfirmFileName: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var fileName by remember(initialFileName) { mutableStateOf(initialFileName) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, AmoledBorder, RoundedCornerShape(16.dp)),
            colors = CardDefaults.cardColors(containerColor = AmoledCard),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text("Original imported files are never overwritten automatically. Choose a filename for SAF export:", color = TextSecondary, fontSize = 12.sp)
                OutlinedTextField(
                    value = fileName,
                    onValueChange = { fileName = it },
                    label = { Text("Export Filename (.json)") },
                    singleLine = true,
                    colors = darkFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("export_filename_input")
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Text("Cancel", color = TextSecondary)
                    }
                    Button(
                        onClick = {
                            val clean = fileName.trim().ifEmpty { initialFileName }
                            val finalName = if (clean.endsWith(".json", ignoreCase = true)) clean else "$clean.json"
                            onConfirmFileName(finalName)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentGreen, contentColor = Color.Black),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_confirm_export_filename")
                    ) {
                        Text("Save .json", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
