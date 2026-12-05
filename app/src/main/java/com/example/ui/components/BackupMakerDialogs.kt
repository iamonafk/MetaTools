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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.data.BackupFileMakerEngine
import com.example.data.MetaConfigParser
import com.example.model.BackupMakerDraft
import com.example.model.BackupMakerExportFormat
import com.example.model.BackupMakerWorkspaceSummary
import com.example.model.MakerEntryChangeRecord
import com.example.model.MakerHushGramMetadata
import com.example.model.MakerIBackupMetadata
import com.example.model.MakerInstaAirMetadata
import com.example.model.MakerSubFlag
import com.example.model.MakerUniversalFlag
import com.example.model.MakerValueType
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
import java.util.UUID

@Composable
private fun makerFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = AccentGreen,
    unfocusedBorderColor = AmoledBorder,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    cursorColor = AccentGreen,
    focusedLabelColor = AccentGreen,
    unfocusedLabelColor = TextSecondary
)

@Composable
fun MakerFlagEditDialog(
    flag: MakerUniversalFlag,
    changeHistory: List<MakerEntryChangeRecord>,
    iBackupMeta: MakerIBackupMetadata,
    instaAirMeta: MakerInstaAirMetadata,
    hushGramMeta: MakerHushGramMetadata,
    onDismiss: () -> Unit,
    onSaveChanges: (MakerUniversalFlag) -> Unit,
    onRestoreOriginal: () -> Unit
) {
    var editedCode by remember(flag.id) { mutableStateOf(flag.code) }
    var editedName by remember(flag.id) { mutableStateOf(flag.name) }
    var editedCategory by remember(flag.id) { mutableStateOf(flag.category) }
    var editedEnabled by remember(flag.id) { mutableStateOf(flag.isEnabled) }
    var editedSubs by remember(flag.id) { mutableStateOf(flag.subFlags) }
    var showPreview by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var subRenderLimit by remember(flag.id) { mutableIntStateOf(30) }
    var validationError by remember { mutableStateOf<String?>(null) }

    fun buildCandidate(): MakerUniversalFlag {
        val cleanSubs = editedSubs.mapIndexed { idx, s ->
            s.copy(
                number = idx + 1,
                valueType = BackupFileMakerEngine.inferValueType(s.value),
                isModified = s.value != s.originalValue || s.code != s.originalCode || s.name != s.originalName || s.isIncluded != s.originalIsIncluded || s.isModified
            )
        }
        return flag.copy(
            code = editedCode.trim(),
            name = editedName.trim(),
            category = editedCategory.trim().ifEmpty { "Other" },
            isEnabled = editedEnabled,
            subFlags = cleanSubs,
            isModified = true
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 690.dp)
                .border(1.dp, AmoledBorder, RoundedCornerShape(16.dp))
                .testTag("maker_flag_edit_dialog"),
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
                        Text("Edit Flag #${flag.sequenceNumber}", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text("${flag.code}:${flag.name}", color = TextTertiary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close editor", tint = TextSecondary)
                    }
                }

                validationError?.let { err ->
                    ValidationNoticeBanner(title = "Invalid Entry", message = err, tone = BannerTone.ERROR)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(AmoledBackground)
                        .border(1.dp, AmoledBorder, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Universal Flag Enabled in Backup", color = TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                        Text("Independent switch (does NOT overwrite subflag values)", color = TextTertiary, fontSize = 10.sp)
                    }
                    Switch(
                        checked = editedEnabled,
                        onCheckedChange = { editedEnabled = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = AccentGreen)
                    )
                }

                OutlinedTextField(
                    value = editedName,
                    onValueChange = { editedName = it; validationError = null },
                    label = { Text("Universal Flag Name") },
                    singleLine = true,
                    colors = makerFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editedCode,
                        onValueChange = { editedCode = it; validationError = null },
                        label = { Text("Universal Code") },
                        singleLine = true,
                        colors = makerFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = editedCategory,
                        onValueChange = { editedCategory = it },
                        label = { Text("Category") },
                        singleLine = true,
                        colors = makerFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("SUBFLAGS (${editedSubs.size})", color = AccentGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = {
                                val nextNum = editedSubs.size + 1
                                editedSubs = editedSubs + MakerSubFlag(
                                    number = nextNum,
                                    code = "${editedSubs.size}",
                                    name = "custom_subflag_$nextNum",
                                    value = "true",
                                    valueType = MakerValueType.BOOLEAN,
                                    isIncluded = true,
                                    isModified = true
                                )
                            },
                            modifier = Modifier.heightIn(min = 38.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Add Subflag", color = TextPrimary, fontSize = 11.sp)
                        }
                    }
                }

                // Explicit Subflag Bulk Shortcuts (user must trigger intentionally)
                if (editedSubs.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                editedSubs = editedSubs.map {
                                    it.copy(value = "true", valueType = MakerValueType.BOOLEAN, isIncluded = true, isModified = true)
                                }
                            },
                            modifier = Modifier.heightIn(min = 36.dp)
                        ) { Text("Set All Subs True", color = AccentGreen, fontSize = 10.5.sp) }
                        OutlinedButton(
                            onClick = {
                                editedSubs = editedSubs.map {
                                    it.copy(value = "false", valueType = MakerValueType.BOOLEAN, isIncluded = true, isModified = true)
                                }
                            },
                            modifier = Modifier.heightIn(min = 36.dp)
                        ) { Text("Set All Subs False", color = UpdatedOrange, fontSize = 10.5.sp) }
                    }
                }

                val visibleSubs = remember(editedSubs, subRenderLimit) {
                    if (editedSubs.size > subRenderLimit) editedSubs.take(subRenderLimit) else editedSubs
                }
                visibleSubs.forEachIndexed { index, sf ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(AmoledBackground)
                            .border(1.dp, if (sf.isModified) UpdatedOrange.copy(alpha = 0.55f) else AmoledBorder, RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Checkbox(
                                    checked = sf.isIncluded,
                                    onCheckedChange = { chk ->
                                        editedSubs = editedSubs.mapIndexed { i, item ->
                                            if (i == index) item.copy(isIncluded = chk, isModified = true) else item
                                        }
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = AccentGreen, checkmarkColor = Color.Black)
                                )
                                Text(
                                    text = "Subflag #${index + 1} (${sf.valueType.label})",
                                    color = InfoBlue,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row {
                                IconButton(
                                    enabled = index > 0,
                                    onClick = {
                                        val m = editedSubs.toMutableList()
                                        val tmp = m[index - 1]
                                        m[index - 1] = m[index]
                                        m[index] = tmp
                                        editedSubs = m
                                    },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(Icons.Default.ArrowUpward, contentDescription = "Move up", tint = if (index > 0) TextSecondary else TextTertiary, modifier = Modifier.size(16.dp))
                                }
                                IconButton(
                                    enabled = index < editedSubs.lastIndex,
                                    onClick = {
                                        val m = editedSubs.toMutableList()
                                        val tmp = m[index + 1]
                                        m[index + 1] = m[index]
                                        m[index] = tmp
                                        editedSubs = m
                                    },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(Icons.Default.ArrowDownward, contentDescription = "Move down", tint = if (index < editedSubs.lastIndex) TextSecondary else TextTertiary, modifier = Modifier.size(16.dp))
                                }
                                IconButton(
                                    onClick = { editedSubs = editedSubs.filterIndexed { i, _ -> i != index } },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove subflag", tint = DangerRed, modifier = Modifier.size(16.dp))
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = sf.code,
                                onValueChange = { nv ->
                                    editedSubs = editedSubs.mapIndexed { i, item -> if (i == index) item.copy(code = nv, isModified = true) else item }
                                },
                                label = { Text("Sub Code") },
                                singleLine = true,
                                colors = makerFieldColors(),
                                modifier = Modifier.weight(0.42f)
                            )
                            OutlinedTextField(
                                value = sf.name,
                                onValueChange = { nv ->
                                    editedSubs = editedSubs.mapIndexed { i, item -> if (i == index) item.copy(name = nv, isModified = true) else item }
                                },
                                label = { Text("Subflag Name") },
                                singleLine = true,
                                colors = makerFieldColors(),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Value Editor preserving Booleans, Integers ("10", "1"), Decimals, Strings, Empty ("")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = sf.value,
                                onValueChange = { nv ->
                                    editedSubs = editedSubs.mapIndexed { i, item ->
                                        if (i == index) item.copy(
                                            value = nv,
                                            valueType = BackupFileMakerEngine.inferValueType(nv),
                                            isModified = true
                                        ) else item
                                    }
                                },
                                label = { Text("Value (true/false/10/text/empty)") },
                                singleLine = true,
                                colors = makerFieldColors(),
                                modifier = Modifier.weight(1f).testTag("edit_subflag_value_$index")
                            )
                            if (sf.valueType == MakerValueType.BOOLEAN) {
                                Switch(
                                    checked = sf.value.equals("true", ignoreCase = true),
                                    onCheckedChange = { chk ->
                                        editedSubs = editedSubs.mapIndexed { i, item ->
                                            if (i == index) item.copy(value = chk.toString(), valueType = MakerValueType.BOOLEAN, isModified = true) else item
                                        }
                                    },
                                    colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = AccentGreen)
                                )
                            }
                        }
                    }
                }
                if (editedSubs.size > visibleSubs.size) {
                    OutlinedButton(
                        onClick = { subRenderLimit += 30 },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp)
                    ) {
                        Text(
                            text = "Show 30 more subflags (${editedSubs.size - visibleSubs.size} remaining)",
                            color = InfoBlue,
                            fontSize = 11.sp
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { showPreview = !showPreview }, modifier = Modifier.heightIn(min = 40.dp)) {
                        Text(if (showPreview) "Hide JSON Preview" else "Preview JSON Entry", color = InfoBlue, fontSize = 11.sp)
                    }
                    OutlinedButton(onClick = { showHistory = !showHistory }, modifier = Modifier.heightIn(min = 40.dp)) {
                        Text("History (${changeHistory.size})", color = TextSecondary, fontSize = 11.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            onRestoreOriginal()
                            onDismiss()
                        },
                        modifier = Modifier.heightIn(min = 40.dp)
                    ) {
                        Icon(Icons.Default.Restore, contentDescription = null, tint = UpdatedOrange, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Restore Original", color = UpdatedOrange, fontSize = 11.sp)
                    }
                }

                if (showPreview) {
                    val previewJson by produceState(
                        initialValue = "Generating preview...",
                        showPreview, editedCode, editedName, editedCategory, editedEnabled, editedSubs
                    ) {
                        value = withContext(Dispatchers.Default) {
                            val cand = buildCandidate()
                            BackupFileMakerEngine.serializeFormatToString(
                                format = BackupMakerExportFormat.STANDARD_JSON,
                                flagsToExport = listOf(cand),
                                iBackupMeta = iBackupMeta,
                                instaAirMeta = instaAirMeta,
                                hushGramMeta = hushGramMeta,
                                qeOverridesRawJson = "[]",
                                pretty = true
                            )
                        }
                    }
                    Text(
                        text = previewJson,
                        color = AccentGreen,
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(AmoledBackground)
                            .border(1.dp, AmoledBorder, RoundedCornerShape(8.dp))
                            .padding(10.dp)
                    )
                }

                if (showHistory && changeHistory.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        changeHistory.take(10).forEach { rec ->
                            Text(
                                text = "• ${rec.fieldChanged}: ${rec.oldValue} -> ${rec.newValue}",
                                color = TextSecondary,
                                fontSize = 10.5.sp
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Text("Cancel", color = TextSecondary)
                    }
                    Button(
                        onClick = {
                            if (editedCode.isBlank() && editedName.isBlank()) {
                                validationError = "Enter at least a universal code or flag name."
                            } else {
                                onSaveChanges(buildCandidate())
                                onDismiss()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentGreen, contentColor = Color.Black),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_save_maker_flag")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Save Entry", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun MakerAddCustomFlagDialog(
    onDismiss: () -> Unit,
    onAddFlag: (code: String, name: String, category: String, enabled: Boolean, subs: List<MakerSubFlag>) -> Unit
) {
    var code by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Other") }
    var enabled by remember { mutableStateOf(true) }
    var subCode by remember { mutableStateOf("0") }
    var subName by remember { mutableStateOf("is_enabled") }
    var subVal by remember { mutableStateOf("true") }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier.fillMaxWidth().border(1.dp, AmoledBorder, RoundedCornerShape(16.dp)),
            colors = CardDefaults.cardColors(containerColor = AmoledCard),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Add Custom Universal Flag", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Universal Numeric Code") }, singleLine = true, colors = makerFieldColors(), modifier = Modifier.fillMaxWidth().testTag("input_custom_flag_code"))
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Universal Flag Name") }, singleLine = true, colors = makerFieldColors(), modifier = Modifier.fillMaxWidth().testTag("input_custom_flag_name"))
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true, colors = makerFieldColors(), modifier = Modifier.fillMaxWidth())

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Include/Enable in Backup", color = TextPrimary, fontSize = 12.sp)
                    Switch(checked = enabled, onCheckedChange = { enabled = it }, colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = AccentGreen))
                }

                HorizontalDivider(color = AmoledBorder)
                Text("Initial Subflag (optional)", color = InfoBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = subCode, onValueChange = { subCode = it }, label = { Text("Sub Code") }, singleLine = true, colors = makerFieldColors(), modifier = Modifier.weight(0.4f))
                    OutlinedTextField(value = subName, onValueChange = { subName = it }, label = { Text("Sub Name") }, singleLine = true, colors = makerFieldColors(), modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = subVal, onValueChange = { subVal = it }, label = { Text("Sub Value (true/false/10/text/empty)") }, singleLine = true, colors = makerFieldColors(), modifier = Modifier.fillMaxWidth())

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Text("Cancel", color = TextSecondary)
                    }
                    Button(
                        onClick = {
                            val subs = if (subCode.isNotBlank() || subName.isNotBlank() || subVal.isNotBlank()) {
                                listOf(
                                    MakerSubFlag(
                                        number = 1,
                                        code = subCode.trim(),
                                        name = subName.trim().ifEmpty { "param_0" },
                                        value = subVal,
                                        valueType = BackupFileMakerEngine.inferValueType(subVal),
                                        isIncluded = true,
                                        isModified = true
                                    )
                                )
                            } else emptyList()
                            onAddFlag(code, name, category, enabled, subs)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentGreen, contentColor = Color.Black),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_confirm_add_custom_flag")
                    ) { Text("Add Flag", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
fun MakerBulkToolsDialog(
    selectedCount: Int,
    activeCategoryFilter: String,
    onSelectRange: (from: Int, to: Int, applyCatFilter: Boolean, replaceExisting: Boolean) -> Unit,
    onBulkSetUniversalEnabled: (Boolean) -> Unit,
    onBulkSetSubFlagValue: (String) -> Unit,
    onFindAndReplace: (find: String, replace: String, onlySel: Boolean, inNames: Boolean, inCodes: Boolean, inVals: Boolean, inSubs: Boolean) -> Unit,
    onRestoreAllModified: () -> Unit,
    onDismiss: () -> Unit
) {
    var fromNum by remember { mutableStateOf("1") }
    var toNum by remember { mutableStateOf("100") }
    var applyCat by remember { mutableStateOf(true) }
    var replaceSel by remember { mutableStateOf(true) }
    var customSubVal by remember { mutableStateOf("true") }
    var findText by remember { mutableStateOf("") }
    var replaceText by remember { mutableStateOf("") }
    var onlySel by remember { mutableStateOf(true) }
    var inNames by remember { mutableStateOf(true) }
    var inCodes by remember { mutableStateOf(false) }
    var inVals by remember { mutableStateOf(true) }
    var inSubs by remember { mutableStateOf(true) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier.fillMaxWidth().heightIn(max = 640.dp).border(1.dp, AmoledBorder, RoundedCornerShape(16.dp)),
            colors = CardDefaults.cardColors(containerColor = AmoledCard),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Bulk Selection & Value Tools ($selectedCount sel)", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close", tint = TextSecondary) }
                }

                Text("Select by Flag Number Range", color = AccentGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = fromNum, onValueChange = { fromNum = it }, label = { Text("From") }, singleLine = true, colors = makerFieldColors(), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = toNum, onValueChange = { toNum = it }, label = { Text("To") }, singleLine = true, colors = makerFieldColors(), modifier = Modifier.weight(1f))
                    Button(
                        onClick = {
                            onSelectRange(fromNum.toIntOrNull() ?: 1, toNum.toIntOrNull() ?: 100, applyCat, replaceSel)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentGreen, contentColor = Color.Black),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Select") }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = applyCat, onCheckedChange = { applyCat = it }, colors = CheckboxDefaults.colors(checkedColor = AccentGreen, checkmarkColor = Color.Black))
                    Text("Apply category filter ($activeCategoryFilter)", color = TextSecondary, fontSize = 11.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = replaceSel, onCheckedChange = { replaceSel = it }, colors = CheckboxDefaults.colors(checkedColor = AccentGreen, checkmarkColor = Color.Black))
                    Text("Replace existing selection", color = TextSecondary, fontSize = 11.sp)
                }

                HorizontalDivider(color = AmoledBorder)
                Text("Bulk Switches on Selected Flags", color = InfoBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { onBulkSetUniversalEnabled(true) }, modifier = Modifier.weight(1f).heightIn(min = 42.dp)) {
                        Text("Enable Universals", color = AccentGreen, fontSize = 11.sp)
                    }
                    OutlinedButton(onClick = { onBulkSetUniversalEnabled(false) }, modifier = Modifier.weight(1f).heightIn(min = 42.dp)) {
                        Text("Disable Universals", color = UpdatedOrange, fontSize = 11.sp)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = customSubVal, onValueChange = { customSubVal = it }, label = { Text("Set Subflags Value") }, singleLine = true, colors = makerFieldColors(), modifier = Modifier.weight(1f))
                    Button(
                        onClick = { onBulkSetSubFlagValue(customSubVal) },
                        colors = ButtonDefaults.buttonColors(containerColor = InfoBlue, contentColor = Color.Black),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Apply") }
                }

                HorizontalDivider(color = AmoledBorder)
                Text("Find & Replace", color = AccentGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                OutlinedTextField(value = findText, onValueChange = { findText = it }, label = { Text("Find text") }, singleLine = true, colors = makerFieldColors(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = replaceText, onValueChange = { replaceText = it }, label = { Text("Replace with") }, singleLine = true, colors = makerFieldColors(), modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = onlySel, onCheckedChange = { onlySel = it }); Text("Selected Only", color = TextSecondary, fontSize = 11.sp) }
                    Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = inNames, onCheckedChange = { inNames = it }); Text("Names", color = TextSecondary, fontSize = 11.sp) }
                    Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = inCodes, onCheckedChange = { inCodes = it }); Text("Codes", color = TextSecondary, fontSize = 11.sp) }
                    Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = inVals, onCheckedChange = { inVals = it }); Text("Values", color = TextSecondary, fontSize = 11.sp) }
                    Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = inSubs, onCheckedChange = { inSubs = it }); Text("Subflags", color = TextSecondary, fontSize = 11.sp) }
                }
                Button(
                    onClick = { onFindAndReplace(findText, replaceText, onlySel, inNames, inCodes, inVals, inSubs) },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentGreen, contentColor = Color.Black),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
                ) { Text("Run Find & Replace", fontWeight = FontWeight.Bold) }

                HorizontalDivider(color = AmoledBorder)
                OutlinedButton(
                    onClick = {
                        onRestoreAllModified()
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
                ) {
                    Icon(Icons.Default.Restore, contentDescription = null, tint = DangerRed, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Restore All Modified Entries to Original", color = DangerRed, fontSize = 11.5.sp)
                }
            }
        }
    }
}

@Composable
fun MakerWorkspacesAndDraftsDialog(
    activeWorkspaceId: String,
    activeWorkspaceName: String,
    workspaces: List<BackupMakerWorkspaceSummary>,
    drafts: List<BackupMakerDraft>,
    autoSaveEnabled: Boolean,
    onToggleAutoSave: (Boolean) -> Unit,
    onManualSave: () -> Unit,
    onCreateWorkspace: (String) -> Unit,
    onSwitchWorkspace: (String) -> Unit,
    onDeleteWorkspace: (String) -> Unit,
    onSaveDraft: (String) -> Unit,
    onRestoreDraft: (BackupMakerDraft) -> Unit,
    onDeleteDraft: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var wsName by remember { mutableStateOf("") }
    var draftName by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier.fillMaxWidth().heightIn(max = 640.dp).border(1.dp, AmoledBorder, RoundedCornerShape(16.dp)),
            colors = CardDefaults.cardColors(containerColor = AmoledCard),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Workspaces & Drafts", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close", tint = TextSecondary) }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Auto-save active workspace ($activeWorkspaceName)", color = TextSecondary, fontSize = 11.5.sp, modifier = Modifier.weight(1f))
                    Switch(checked = autoSaveEnabled, onCheckedChange = onToggleAutoSave, colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = AccentGreen))
                }
                OutlinedButton(onClick = onManualSave, modifier = Modifier.fillMaxWidth().heightIn(min = 42.dp)) {
                    Icon(Icons.Default.Save, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save Current Workspace Now", color = AccentGreen, fontSize = 12.sp)
                }

                HorizontalDivider(color = AmoledBorder)
                Text("WORKSPACES (${workspaces.size})", color = AccentGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = wsName, onValueChange = { wsName = it }, label = { Text("New workspace name") }, singleLine = true, colors = makerFieldColors(), modifier = Modifier.weight(1f))
                    Button(
                        onClick = { onCreateWorkspace(wsName); wsName = "" },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentGreen, contentColor = Color.Black),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Create") }
                }
                workspaces.forEach { ws ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (ws.id == activeWorkspaceId) AccentGreenContainer else AmoledBackground)
                            .border(1.dp, if (ws.id == activeWorkspaceId) AccentGreen else AmoledBorder, RoundedCornerShape(8.dp))
                            .clickable { onSwitchWorkspace(ws.id); onDismiss() }
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ws.name, color = TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            Text("${ws.universalCount} flags • ${ws.enabledCount} enabled • ${ws.modifiedCount} modified", color = TextTertiary, fontSize = 10.sp)
                        }
                        if (ws.id != activeWorkspaceId) {
                            IconButton(onClick = { onDeleteWorkspace(ws.id) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete workspace", tint = DangerRed, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                HorizontalDivider(color = AmoledBorder)
                Text("SAVED DRAFTS (${drafts.size})", color = InfoBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = draftName, onValueChange = { draftName = it }, label = { Text("Draft snapshot name") }, singleLine = true, colors = makerFieldColors(), modifier = Modifier.weight(1f))
                    Button(
                        onClick = { onSaveDraft(draftName); draftName = "" },
                        colors = ButtonDefaults.buttonColors(containerColor = InfoBlue, contentColor = Color.Black),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Save") }
                }
                drafts.forEach { d ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(AmoledBackground)
                            .border(1.dp, AmoledBorder, RoundedCornerShape(8.dp))
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(d.name, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text("${d.universalCount} flags • ${d.enabledCount} enabled", color = TextTertiary, fontSize = 10.sp)
                        }
                        TextButton(onClick = { onRestoreDraft(d); onDismiss() }) {
                            Text("Restore", color = AccentGreen, fontSize = 11.sp)
                        }
                        IconButton(onClick = { onDeleteDraft(d.id) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete draft", tint = DangerRed, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}
