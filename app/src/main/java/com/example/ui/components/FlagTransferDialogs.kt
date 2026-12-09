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
import androidx.compose.ui.graphics.toArgb
import com.example.data.FlagTransferEngine
import com.example.data.FlagTransferParserEngine
import com.example.data.MetaConfigParser
import com.example.data.theme.ThemeColorMath
import com.example.model.AppScreenTarget
import com.example.model.ConflictResolutionAction
import com.example.model.PendingTransferRequest
import com.example.model.SavedSelectionGroup
import com.example.model.TransferFileSide
import com.example.model.TransferFlagChangeEntry
import com.example.model.TransferSubFlag
import com.example.model.TransferUniversalFlag
import com.example.ui.theme.LocalMetaTheme
import com.example.ui.theme.ScreenThemeScope
import java.util.UUID

@Composable
private fun darkFieldColors() = LocalMetaTheme.current.outlinedFieldColors(LocalMetaTheme.current.background)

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

    ScreenThemeScope(AppScreenTarget.DIALOGS) {
        val theme = LocalMetaTheme.current
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth(0.95f)
                    .heightIn(max = 680.dp)
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.dialogRadius))
                    .testTag("flag_edit_detail_dialog"),
                colors = CardDefaults.cardColors(containerColor = theme.dialog),
                shape = RoundedCornerShape(theme.dialogRadius)
            ) {
                Column(
                    modifier = Modifier
                        .padding(theme.dialogPadding)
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
                                color = theme.textPrimary,
                                fontFamily = theme.fontDialog,
                                fontSize = theme.scaledSp(15f),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Original: ${flag.originalCode}:${flag.originalName}",
                                color = theme.textTertiary,
                                fontSize = theme.scaledSp(11f),
                                fontFamily = theme.fontFlagCode
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close editor", tint = theme.textSecondary)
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
                            color = theme.accent,
                            fontFamily = theme.fontCategoryHeader,
                            fontSize = theme.scaledSp(11f),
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
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .testTag("btn_add_subflag")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = theme.accent, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add Subflag", color = theme.textPrimary, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11.5f))
                        }
                    }

                    editedSubs.forEachIndexed { idx, sub ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(theme.background)
                                .border(1.dp, theme.border, RoundedCornerShape(10.dp))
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
                                    color = theme.textTertiary,
                                    fontSize = theme.scaledSp(10f),
                                    fontFamily = theme.fontFlagCode,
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
                                        Icon(Icons.Default.ArrowUpward, contentDescription = "Move up", tint = if (idx > 0) theme.textSecondary else theme.textTertiary, modifier = Modifier.size(15.dp))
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
                                        Icon(Icons.Default.ArrowDownward, contentDescription = "Move down", tint = if (idx < editedSubs.lastIndex) theme.textSecondary else theme.textTertiary, modifier = Modifier.size(15.dp))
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
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate subflag", tint = theme.infoColor, modifier = Modifier.size(15.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            editedSubs = editedSubs.filterIndexed { i, _ -> i != idx }
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Remove subflag", tint = theme.errorColor, modifier = Modifier.size(15.dp))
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
                                            color = if (sub.isEnabled) theme.successColor else theme.errorColor,
                                            fontSize = theme.scaledSp(9.5f),
                                            fontWeight = FontWeight.Bold
                                        )
                                        Switch(
                                            checked = sub.isEnabled,
                                            onCheckedChange = { enabledNow ->
                                                editedSubs = editedSubs.mapIndexed { i, s ->
                                                    if (i == idx) FlagTransferParserEngine.applySubFlagEnabled(s, enabledNow) else s
                                                }
                                            },
                                            colors = theme.switchColors()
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
                            modifier = Modifier.weight(1f).heightIn(min = theme.minTouchTarget)
                        ) {
                            Icon(Icons.Default.Preview, contentDescription = null, tint = theme.infoColor, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(if (showPreview) "Hide Preview" else "Preview Entry", color = theme.textPrimary, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11.5f))
                        }
                        OutlinedButton(
                            onClick = { showHistory = !showHistory },
                            modifier = Modifier.weight(1f).heightIn(min = theme.minTouchTarget)
                        ) {
                            Text("History (${flagChangeHistory.size})", color = theme.textSecondary, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11.5f))
                        }
                    }

                    if (showPreview) {
                        val candidate = buildCandidate()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(theme.background)
                                .border(1.dp, theme.infoColor.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("ORIGINAL vs EDITED PREVIEW", color = theme.infoColor, fontSize = theme.scaledSp(10f), fontWeight = FontWeight.Bold)
                            Text("Before: ${flag.rawEntryString}", color = theme.textTertiary, fontSize = theme.scaledSp(10.5f), fontFamily = theme.fontFlagCode)
                            Text("After:  ${FlagTransferParserEngine.buildMappingLineFromFlag(candidate)}", color = theme.successColor, fontSize = theme.scaledSp(10.5f), fontFamily = theme.fontFlagCode)
                        }
                    }

                    if (showHistory) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(theme.background)
                                .border(1.dp, theme.border, RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("PER-FLAG CHANGE HISTORY", color = theme.textSecondary, fontSize = theme.scaledSp(10f), fontWeight = FontWeight.Bold)
                            if (flagChangeHistory.isEmpty()) {
                                Text("No saved edits recorded for this flag yet.", color = theme.textTertiary, fontSize = theme.scaledSp(11f))
                            } else {
                                flagChangeHistory.take(10).forEach { h ->
                                    Text("${h.fieldChanged}: ${h.oldValue} → ${h.newValue}", color = theme.textSecondary, fontSize = theme.scaledSp(10.5f))
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = theme.divider)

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
                            modifier = Modifier.weight(1f).heightIn(min = theme.minTouchTarget)
                        ) {
                            Icon(Icons.Default.Restore, contentDescription = null, tint = theme.updatedColor, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reset Flag", color = theme.updatedColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11.5f))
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
                            modifier = Modifier.weight(1f).heightIn(min = theme.minTouchTarget)
                        ) {
                            Text("Save Draft", color = theme.textPrimary, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11.5f))
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.heightIn(min = theme.minTouchTarget)
                        ) {
                            Text("Cancel", color = theme.textSecondary, fontFamily = theme.fontButton)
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
                                .heightIn(min = theme.minTouchTarget)
                                .testTag("btn_save_edited_flag")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, tint = theme.infoColor, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Save Changes", color = theme.textPrimary, fontFamily = theme.fontButton, fontSize = theme.scaledSp(12f))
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
                                colors = theme.primaryButtonColors(),
                                shape = RoundedCornerShape(theme.buttonRadius),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = theme.minTouchTarget)
                                    .testTag("btn_copy_edited_to_b")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Copy to B", fontFamily = theme.fontButton, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(12f))
                            }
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

    ScreenThemeScope(AppScreenTarget.DIALOGS) {
        val theme = LocalMetaTheme.current
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth(0.95f)
                    .heightIn(max = 640.dp)
                    .border(
                        theme.cardBorderWidth,
                        if (request.conflicts.isNotEmpty() || request.isCopyAllAction) theme.updatedColor else theme.accentBorder,
                        RoundedCornerShape(theme.dialogRadius)
                    )
                    .testTag("transfer_confirm_conflict_dialog"),
                colors = CardDefaults.cardColors(containerColor = theme.dialog),
                shape = RoundedCornerShape(theme.dialogRadius)
            ) {
                Column(
                    modifier = Modifier
                        .padding(theme.dialogPadding)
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
                            color = theme.textPrimary,
                            fontFamily = theme.fontDialog,
                            fontSize = theme.scaledSp(16f),
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Cancel transfer", tint = theme.textSecondary)
                        }
                    }

                    Text(
                        text = request.title,
                        color = if (request.isCopyAllAction) theme.updatedColor else theme.accent,
                        fontSize = theme.scaledSp(13.5f),
                        fontWeight = FontWeight.SemiBold
                    )

                    Text(
                        text = "${request.nonConflictingFlags.size} new entries ready • ${request.conflicts.size} duplicates/conflicts detected",
                        color = theme.textSecondary,
                        fontSize = theme.scaledSp(12f)
                    )

                    if (request.conflicts.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(theme.background)
                                .border(1.dp, theme.updatedColor.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "APPLY ACTION TO ALL ${request.conflicts.size} CONFLICTS",
                                color = theme.updatedColor,
                                fontSize = theme.scaledSp(10f),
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
                                            .background(theme.cardContainerColor())
                                            .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                                            .clickable { onApplyToAllConflicts(action, saveAsDefaultPref) }
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Text(action.label, color = theme.textPrimary, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = saveAsDefaultPref,
                                    onCheckedChange = { saveAsDefaultPref = it },
                                    colors = theme.checkboxColors()
                                )
                                Text("Save choice as default conflict preference", color = theme.textSecondary, fontSize = theme.scaledSp(11f))
                            }
                        }

                        request.conflicts.take(40).forEach { conflict ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(theme.background)
                                    .border(1.dp, theme.border, RoundedCornerShape(10.dp))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Default.Warning, contentDescription = null, tint = theme.updatedColor, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = "${conflict.incomingFlag.code}:${conflict.incomingFlag.name}",
                                        color = theme.textPrimary,
                                        fontFamily = theme.fontFlagName,
                                        fontSize = theme.scaledSp(12.5f),
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Text(conflict.matchReason, color = theme.updatedColor, fontSize = theme.scaledSp(11f))
                                Text(
                                    text = "Existing: ${conflict.existingFlagInB.subFlags.size} subs | Incoming: ${conflict.incomingFlag.subFlags.size} subs",
                                    color = theme.textSecondary,
                                    fontSize = theme.scaledSp(10.5f),
                                    fontFamily = theme.fontFlagCode
                                )
                                if (conflict.subFlagConflicts.isNotEmpty()) {
                                    conflict.subFlagConflicts.take(4).forEach { sd ->
                                        Text(
                                            text = "• ${sd.conflictReason}: ${sd.existingSubCode ?: "?"}:${sd.existingSubName ?: "?"} → ${sd.incomingSubCode}:${sd.incomingSubName}",
                                            color = theme.textTertiary,
                                            fontSize = theme.scaledSp(10f)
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
                                                .background(if (selected) theme.accentContainer else theme.cardContainerColor())
                                                .border(
                                                    1.dp,
                                                    if (selected) theme.accent else theme.border,
                                                    RoundedCornerShape(8.dp)
                                                )
                                                .clickable { onActionChange(conflict.incomingFlag.id, act) }
                                                .padding(horizontal = 8.dp, vertical = 5.dp)
                                        ) {
                                            Text(
                                                text = act.label,
                                                color = if (selected) theme.accent else theme.textSecondary,
                                                fontSize = theme.scaledSp(11f),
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
                                color = theme.textTertiary,
                                fontSize = theme.scaledSp(11f)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f).heightIn(min = theme.minTouchTarget)
                        ) {
                            Text("Cancel", color = theme.textSecondary, fontFamily = theme.fontButton)
                        }
                        Button(
                            onClick = onConfirm,
                            colors = theme.primaryButtonColors(),
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = theme.minTouchTarget)
                                .testTag("btn_confirm_transfer")
                        ) {
                            Text("Transfer Now", fontFamily = theme.fontButton, fontWeight = FontWeight.Bold)
                        }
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

    ScreenThemeScope(AppScreenTarget.DIALOGS) {
        val theme = LocalMetaTheme.current
        val infoArgb = theme.infoColor.toArgb().toLong() and 0xFFFFFFFFL
        val onInfo = Color(
            ThemeColorMath.ensureReadableForeground(
                if (ThemeColorMath.isLightColor(infoArgb)) 0xFF0F172AL else 0xFFFFFFFFL,
                infoArgb,
                4.5f
            )
        )
        Dialog(onDismissRequest = onDismiss) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 640.dp)
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.dialogRadius)),
                colors = CardDefaults.cardColors(containerColor = theme.dialog),
                shape = RoundedCornerShape(theme.dialogRadius)
            ) {
                Column(
                    modifier = Modifier
                        .padding(theme.dialogPadding)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Selection Tools & Collections", color = theme.textPrimary, fontFamily = theme.fontDialog, fontSize = theme.scaledSp(15f), fontWeight = FontWeight.Bold)
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = theme.textSecondary)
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
                                    .background(if (selected) theme.accentContainer else theme.background)
                                    .border(1.dp, if (selected) theme.accent else theme.border, RoundedCornerShape(8.dp))
                                    .clickable { targetSide = sideOption }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = sideOption.label,
                                    color = if (selected) theme.accent else theme.textSecondary,
                                    fontSize = theme.scaledSp(11.5f),
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }

                    // 1. Flag Number Range (Independent for File A and File B + category filter option)
                    Text("Select by Flag Number Range (${targetSide.label})", color = theme.accent, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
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
                            colors = theme.primaryButtonColors(),
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier.heightIn(min = theme.minTouchTarget).testTag("btn_apply_number_range")
                        ) { Text("Select", fontFamily = theme.fontButton) }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = applyCatFilterToRange,
                            onCheckedChange = { applyCatFilterToRange = it },
                            colors = theme.checkboxColors()
                        )
                        Text("Apply category filter ($activeCategoryFilter)", color = theme.textSecondary, fontSize = theme.scaledSp(11f), modifier = Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = replaceSelectionOnRange,
                            onCheckedChange = { replaceSelectionOnRange = it },
                            colors = theme.checkboxColors()
                        )
                        Text("Select only this range (uncheck to add)", color = theme.textSecondary, fontSize = theme.scaledSp(11f))
                    }

                    // 2. Category-Wise Select All / Deselect All + Subflag selection
                    HorizontalDivider(color = theme.divider)
                    Text("Category-Wise Selection (${targetSide.label})", color = theme.accent, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        categories.filter { it != "All Categories" }.forEach { cat ->
                            val count = categoryCounts[cat] ?: 0
                            val sel = selectedCatForAction == cat
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (sel) theme.accentContainer else theme.background)
                                    .border(1.dp, if (sel) theme.accent else theme.border, RoundedCornerShape(8.dp))
                                    .clickable { selectedCatForAction = cat }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "$cat ($count Flags)",
                                    color = if (sel) theme.accent else theme.textPrimary,
                                    fontSize = theme.scaledSp(11f),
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
                            Text("Select All $selectedCatForAction Flags ($catCount)", color = theme.accent, fontSize = theme.scaledSp(11f))
                        }
                        OutlinedButton(
                            onClick = { onDeselectCategoryFlags(targetSide, selectedCatForAction) },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.heightIn(min = 42.dp).testTag("btn_dialog_cat_deselect")
                        ) {
                            Text("Deselect All $selectedCatForAction Flags", color = theme.textSecondary, fontSize = theme.scaledSp(11f))
                        }
                        OutlinedButton(
                            onClick = { onSelectCategorySubFlags(targetSide, selectedCatForAction) },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.heightIn(min = 42.dp).testTag("btn_dialog_cat_subflags")
                        ) {
                            Text("Select $selectedCatForAction Subflags", color = theme.infoColor, fontSize = theme.scaledSp(11f))
                        }
                    }

                    // 3. Code Range / Name Query / Subflag Count (File A helpers)
                    if (targetSide == TransferFileSide.FILE_A) {
                        HorizontalDivider(color = theme.divider)
                        Text("Select by Universal Code Range", color = theme.accent, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(value = codeMin, onValueChange = { codeMin = it }, label = { Text("Min Code") }, singleLine = true, colors = darkFieldColors(), modifier = Modifier.weight(1f))
                            OutlinedTextField(value = codeMax, onValueChange = { codeMax = it }, label = { Text("Max Code") }, singleLine = true, colors = darkFieldColors(), modifier = Modifier.weight(1f))
                            Button(
                                onClick = {
                                    val lo = codeMin.toLongOrNull() ?: 0L
                                    val hi = codeMax.toLongOrNull() ?: Long.MAX_VALUE
                                    onSelectCodeRange(lo, hi)
                                },
                                colors = theme.primaryButtonColors(),
                                shape = RoundedCornerShape(theme.buttonRadius),
                                modifier = Modifier.heightIn(min = theme.minTouchTarget)
                            ) { Text("Select", fontFamily = theme.fontButton) }
                        }

                        Text("Select by Universal Flag Name", color = theme.accent, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(value = nameQuery, onValueChange = { nameQuery = it }, label = { Text("Name contains") }, singleLine = true, colors = darkFieldColors(), modifier = Modifier.weight(1f))
                            Button(
                                onClick = { onSelectByName(nameQuery) },
                                colors = theme.primaryButtonColors(),
                                shape = RoundedCornerShape(theme.buttonRadius),
                                modifier = Modifier.heightIn(min = theme.minTouchTarget)
                            ) { Text("Select", fontFamily = theme.fontButton) }
                        }

                        Text("Select by Subflag Count", color = theme.accent, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(value = minSubCount, onValueChange = { minSubCount = it }, label = { Text("Min Subs") }, singleLine = true, colors = darkFieldColors(), modifier = Modifier.weight(1f))
                            OutlinedTextField(value = maxSubCount, onValueChange = { maxSubCount = it }, label = { Text("Max (opt)") }, singleLine = true, colors = darkFieldColors(), modifier = Modifier.weight(1f))
                            Button(
                                onClick = { onSelectBySubFlagCount(minSubCount.toIntOrNull() ?: 0, maxSubCount.toIntOrNull()) },
                                colors = theme.primaryButtonColors(),
                                shape = RoundedCornerShape(theme.buttonRadius),
                                modifier = Modifier.heightIn(min = theme.minTouchTarget)
                            ) { Text("Select", fontFamily = theme.fontButton) }
                        }
                    }

                    HorizontalDivider(color = theme.divider)

                    // 4. Selection Collections (Save, Rename, Restore, Delete, Export, Copy to File B)
                    val sideCollections = savedGroups.filter { it.side == targetSide }
                    Text("Selection Collections (${sideCollections.size} in ${targetSide.label})", color = theme.infoColor, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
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
                            colors = ButtonDefaults.buttonColors(containerColor = theme.infoColor, contentColor = onInfo),
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier.heightIn(min = theme.minTouchTarget).testTag("btn_save_collection")
                        ) { Text("Save", fontFamily = theme.fontButton) }
                    }

                    if (sideCollections.isEmpty()) {
                        Text(
                            text = "No saved collections for ${targetSide.label} yet.",
                            color = theme.textTertiary,
                            fontSize = theme.scaledSp(11f)
                        )
                    } else {
                        sideCollections.forEach { g ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(theme.background)
                                    .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(g.name, color = theme.textPrimary, fontSize = theme.scaledSp(12.5f), fontWeight = FontWeight.SemiBold)
                                        Text("${g.flagNames.size} flags • ${g.subFlagKeys.size} subflags • ${g.side.label}", color = theme.textTertiary, fontSize = theme.scaledSp(10f))
                                    }
                                    IconButton(
                                        onClick = {
                                            renamingGroup = g
                                            renameText = g.name
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = "Rename collection", tint = theme.infoColor, modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(onClick = { onDeleteGroup(g.id) }, modifier = Modifier.size(32.dp)) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete collection", tint = theme.errorColor, modifier = Modifier.size(16.dp))
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    TextButton(onClick = { onRestoreGroup(targetSide, g) }) {
                                        Text("Restore", color = theme.accent, fontSize = theme.scaledSp(11f))
                                    }
                                    TextButton(onClick = { onExportGroup(g) }) {
                                        Text("Export JSON", color = theme.infoColor, fontSize = theme.scaledSp(11f))
                                    }
                                    if (g.side == TransferFileSide.FILE_A) {
                                        TextButton(onClick = { onCopyGroupToB(g) }) {
                                            Text("Copy to File B", color = theme.updatedColor, fontSize = theme.scaledSp(11f))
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
                containerColor = theme.dialog,
                title = { Text("Rename Collection", color = theme.textPrimary, fontFamily = theme.fontDialog, fontSize = theme.scaledSp(15f), fontWeight = FontWeight.Bold) },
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
                    ) { Text("Rename", color = theme.accent, fontWeight = FontWeight.Bold) }
                },
                dismissButton = {
                    TextButton(onClick = { renamingGroup = null }) { Text("Cancel", color = theme.textSecondary) }
                }
            )
        }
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

    ScreenThemeScope(AppScreenTarget.DIALOGS) {
        val theme = LocalMetaTheme.current
        Dialog(onDismissRequest = onDismiss) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.dialogRadius)),
                colors = CardDefaults.cardColors(containerColor = theme.dialog),
                shape = RoundedCornerShape(theme.dialogRadius)
            ) {
                Column(modifier = Modifier.padding(theme.dialogPadding), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Bulk Edit & Find/Replace ($selectedCount selected)", color = theme.textPrimary, fontFamily = theme.fontDialog, fontSize = theme.scaledSp(15f), fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = findText, onValueChange = { findText = it }, label = { Text("Find text or code") }, singleLine = true, colors = darkFieldColors(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = replaceText, onValueChange = { replaceText = it }, label = { Text("Replace with") }, singleLine = true, colors = darkFieldColors(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = categoryOverride, onValueChange = { categoryOverride = it }, label = { Text("Override Category (optional)") }, singleLine = true, colors = darkFieldColors(), modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Target Names", color = theme.textSecondary, fontSize = theme.scaledSp(12f))
                        Switch(checked = targetNames, onCheckedChange = { targetNames = it }, colors = theme.switchColors())
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Target Codes", color = theme.textSecondary, fontSize = theme.scaledSp(12f))
                        Switch(checked = targetCodes, onCheckedChange = { targetCodes = it }, colors = theme.switchColors())
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Include Subflags", color = theme.textSecondary, fontSize = theme.scaledSp(12f))
                        Switch(checked = includeSubFlags, onCheckedChange = { includeSubFlags = it }, colors = theme.switchColors())
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).heightIn(min = theme.minTouchTarget)) {
                            Text("Cancel", color = theme.textSecondary, fontFamily = theme.fontButton)
                        }
                        Button(
                            onClick = {
                                onApply(findText, replaceText, targetNames, targetCodes, includeSubFlags, categoryOverride.trim().ifEmpty { null })
                                onDismiss()
                            },
                            colors = theme.primaryButtonColors(),
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier.weight(1f).heightIn(min = theme.minTouchTarget)
                        ) {
                            Text("Apply Edits", fontFamily = theme.fontButton, fontWeight = FontWeight.Bold)
                        }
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

    ScreenThemeScope(AppScreenTarget.DIALOGS) {
        val theme = LocalMetaTheme.current
        Dialog(onDismissRequest = onDismiss) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.dialogRadius)),
                colors = CardDefaults.cardColors(containerColor = theme.dialog),
                shape = RoundedCornerShape(theme.dialogRadius)
            ) {
                Column(modifier = Modifier.padding(theme.dialogPadding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(title, color = theme.textPrimary, fontFamily = theme.fontDialog, fontSize = theme.scaledSp(15f), fontWeight = FontWeight.Bold)
                    Text("Original imported files are never overwritten automatically. Choose a filename for SAF export:", color = theme.textSecondary, fontSize = theme.scaledSp(12f))
                    OutlinedTextField(
                        value = fileName,
                        onValueChange = { fileName = it },
                        label = { Text("Export Filename (.json)") },
                        singleLine = true,
                        colors = darkFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("export_filename_input")
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).heightIn(min = theme.minTouchTarget)) {
                            Text("Cancel", color = theme.textSecondary, fontFamily = theme.fontButton)
                        }
                        Button(
                            onClick = {
                                val clean = fileName.trim().ifEmpty { initialFileName }
                                val finalName = if (clean.endsWith(".json", ignoreCase = true)) clean else "$clean.json"
                                onConfirmFileName(finalName)
                            },
                            colors = theme.primaryButtonColors(),
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier.weight(1f).heightIn(min = theme.minTouchTarget).testTag("btn_confirm_export_filename")
                        ) {
                            Text("Save .json", fontFamily = theme.fontButton, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
