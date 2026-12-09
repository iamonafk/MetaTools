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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.data.BackupFileMakerEngine
import com.example.data.theme.ThemeColorMath
import com.example.model.AppScreenTarget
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
import com.example.ui.theme.LocalMetaTheme
import com.example.ui.theme.ScreenThemeScope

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
        ScreenThemeScope(AppScreenTarget.DIALOGS) {
            val theme = LocalMetaTheme.current
            val dialogShape = RoundedCornerShape(theme.dialogRadius)
            val fieldColors = theme.outlinedFieldColors()

            Card(
                modifier = Modifier
                    .fillMaxWidth(0.95f)
                    .heightIn(max = 690.dp)
                    .border(theme.cardBorderWidth, theme.border, dialogShape)
                    .testTag("maker_flag_edit_dialog"),
                colors = CardDefaults.cardColors(containerColor = theme.dialog),
                shape = dialogShape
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
                            Text("Edit Flag #${flag.sequenceNumber}", color = theme.textPrimary, fontFamily = theme.fontDialog, fontSize = theme.scaledSp(15f), fontWeight = FontWeight.Bold)
                            Text("${flag.code}:${flag.name}", color = theme.textTertiary, fontSize = theme.scaledSp(11f), fontFamily = theme.fontFlagCode)
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Close editor", tint = theme.iconTint)
                        }
                    }

                    validationError?.let { err ->
                        ValidationNoticeBanner(title = "Invalid Entry", message = err, tone = BannerTone.ERROR)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(theme.inputBackground)
                            .border(1.dp, theme.border, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Universal Flag Enabled in Backup", color = theme.textPrimary, fontFamily = theme.fontDialog, fontSize = theme.scaledSp(12.5f), fontWeight = FontWeight.SemiBold)
                            Text("Independent switch (does NOT overwrite subflag values)", color = theme.textTertiary, fontFamily = theme.fontBody, fontSize = theme.scaledSp(10f))
                        }
                        Switch(checked = editedEnabled, onCheckedChange = { editedEnabled = it }, colors = theme.switchColors())
                    }

                    OutlinedTextField(
                        value = editedName,
                        onValueChange = { editedName = it; validationError = null },
                        label = { Text("Universal Flag Name", fontFamily = theme.fontInput) },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = editedCode,
                            onValueChange = { editedCode = it; validationError = null },
                            label = { Text("Universal Code", fontFamily = theme.fontInput) },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = editedCategory,
                            onValueChange = { editedCategory = it },
                            label = { Text("Category", fontFamily = theme.fontInput) },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("SUBFLAGS (${editedSubs.size})", color = theme.accent, fontFamily = theme.fontCategoryHeader, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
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
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier.heightIn(min = 40.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = theme.accent, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Add Subflag", color = theme.textPrimary, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                        }
                    }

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
                                shape = RoundedCornerShape(theme.buttonRadius),
                                modifier = Modifier.heightIn(min = 38.dp)
                            ) { Text("Set All Subs True", color = theme.accent, fontFamily = theme.fontButton, fontSize = theme.scaledSp(10.5f)) }
                            OutlinedButton(
                                onClick = {
                                    editedSubs = editedSubs.map {
                                        it.copy(value = "false", valueType = MakerValueType.BOOLEAN, isIncluded = true, isModified = true)
                                    }
                                },
                                shape = RoundedCornerShape(theme.buttonRadius),
                                modifier = Modifier.heightIn(min = 38.dp)
                            ) { Text("Set All Subs False", color = theme.updatedColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(10.5f)) }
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
                                .background(theme.inputBackground)
                                .border(1.dp, if (sf.isModified) theme.updatedColor.copy(alpha = 0.55f) else theme.border, RoundedCornerShape(10.dp))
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
                                        colors = theme.checkboxColors()
                                    )
                                    Text(
                                        text = "Subflag #${index + 1} (${sf.valueType.label})",
                                        color = theme.infoColor,
                                        fontFamily = theme.fontBody,
                                        fontSize = theme.scaledSp(11f),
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
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Default.ArrowUpward, contentDescription = "Move up", tint = if (index > 0) theme.textSecondary else theme.textTertiary, modifier = Modifier.size(16.dp))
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
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Default.ArrowDownward, contentDescription = "Move down", tint = if (index < editedSubs.lastIndex) theme.textSecondary else theme.textTertiary, modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(
                                        onClick = { editedSubs = editedSubs.filterIndexed { i, _ -> i != index } },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Remove subflag", tint = theme.errorColor, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(
                                    value = sf.code,
                                    onValueChange = { nv ->
                                        editedSubs = editedSubs.mapIndexed { i, item -> if (i == index) item.copy(code = nv, isModified = true) else item }
                                    },
                                    label = { Text("Sub Code", fontFamily = theme.fontInput) },
                                    singleLine = true,
                                    colors = fieldColors,
                                    modifier = Modifier.weight(0.42f)
                                )
                                OutlinedTextField(
                                    value = sf.name,
                                    onValueChange = { nv ->
                                        editedSubs = editedSubs.mapIndexed { i, item -> if (i == index) item.copy(name = nv, isModified = true) else item }
                                    },
                                    label = { Text("Subflag Name", fontFamily = theme.fontInput) },
                                    singleLine = true,
                                    colors = fieldColors,
                                    modifier = Modifier.weight(1f)
                                )
                            }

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
                                    label = { Text("Value (true/false/10/text/empty)", fontFamily = theme.fontInput) },
                                    singleLine = true,
                                    colors = fieldColors,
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
                                        colors = theme.switchColors()
                                    )
                                }
                            }
                        }
                    }
                    if (editedSubs.size > visibleSubs.size) {
                        OutlinedButton(
                            onClick = { subRenderLimit += 30 },
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 42.dp)
                        ) {
                            Text("Show 30 more subflags (${editedSubs.size - visibleSubs.size} remaining)", color = theme.infoColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { showPreview = !showPreview }, shape = RoundedCornerShape(theme.buttonRadius), modifier = Modifier.heightIn(min = 40.dp)) {
                            Text(if (showPreview) "Hide JSON Preview" else "Preview JSON Entry", color = theme.infoColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                        }
                        OutlinedButton(onClick = { showHistory = !showHistory }, shape = RoundedCornerShape(theme.buttonRadius), modifier = Modifier.heightIn(min = 40.dp)) {
                            Text("History (${changeHistory.size})", color = theme.textSecondary, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                        }
                        OutlinedButton(
                            onClick = {
                                onRestoreOriginal()
                                onDismiss()
                            },
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier.heightIn(min = 40.dp)
                        ) {
                            Icon(Icons.Default.Restore, contentDescription = null, tint = theme.updatedColor, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Restore Original", color = theme.updatedColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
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
                            color = theme.accent,
                            fontSize = theme.scaledSp(10.5f),
                            fontFamily = theme.fontFlagCode,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(theme.inputBackground)
                                .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                                .padding(10.dp)
                        )
                    }

                    if (showHistory && changeHistory.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            changeHistory.take(10).forEach { rec ->
                                Text("• ${rec.fieldChanged}: ${rec.oldValue} -> ${rec.newValue}", color = theme.textSecondary, fontFamily = theme.fontBody, fontSize = theme.scaledSp(10.5f))
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(theme.buttonRadius), modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                            Text("Cancel", color = theme.textSecondary, fontFamily = theme.fontButton)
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
                            colors = theme.primaryButtonColors(),
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_save_maker_flag")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Save Entry", fontFamily = theme.fontButton, fontWeight = FontWeight.Bold)
                        }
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
        ScreenThemeScope(AppScreenTarget.DIALOGS) {
            val theme = LocalMetaTheme.current
            val dialogShape = RoundedCornerShape(theme.dialogRadius)
            val fieldColors = theme.outlinedFieldColors()

            Card(
                modifier = Modifier.fillMaxWidth().border(theme.cardBorderWidth, theme.border, dialogShape),
                colors = CardDefaults.cardColors(containerColor = theme.dialog),
                shape = dialogShape
            ) {
                Column(
                    modifier = Modifier.padding(theme.dialogPadding).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Add Custom Universal Flag",
                        color = theme.textPrimary,
                        fontFamily = theme.fontDialog,
                        fontSize = theme.scaledSp(15f),
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Universal Numeric Code", fontFamily = theme.fontInput) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth().testTag("input_custom_flag_code"))
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Universal Flag Name", fontFamily = theme.fontInput) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth().testTag("input_custom_flag_name"))
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category", fontFamily = theme.fontInput) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Include/Enable in Backup", color = theme.textPrimary, fontFamily = theme.fontDialog, fontSize = theme.scaledSp(12f))
                        Switch(checked = enabled, onCheckedChange = { enabled = it }, colors = theme.switchColors())
                    }

                    HorizontalDivider(color = theme.divider)
                    Text("Initial Subflag (optional)", color = theme.infoColor, fontFamily = theme.fontCategoryHeader, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = subCode, onValueChange = { subCode = it }, label = { Text("Sub Code", fontFamily = theme.fontInput) }, singleLine = true, colors = fieldColors, modifier = Modifier.weight(0.4f))
                        OutlinedTextField(value = subName, onValueChange = { subName = it }, label = { Text("Sub Name", fontFamily = theme.fontInput) }, singleLine = true, colors = fieldColors, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = subVal, onValueChange = { subVal = it }, label = { Text("Sub Value (true/false/10/text/empty)", fontFamily = theme.fontInput) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(theme.buttonRadius), modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                            Text("Cancel", color = theme.textSecondary, fontFamily = theme.fontButton)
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
                            colors = theme.primaryButtonColors(),
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_confirm_add_custom_flag")
                        ) { Text("Add Flag", fontFamily = theme.fontButton, fontWeight = FontWeight.Bold) }
                    }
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
        ScreenThemeScope(AppScreenTarget.DIALOGS) {
            val theme = LocalMetaTheme.current
            val dialogShape = RoundedCornerShape(theme.dialogRadius)
            val fieldColors = theme.outlinedFieldColors()
            val onInfo = remember(theme.infoColor) {
                Color(ThemeColorMath.ensureReadableForeground(0xFF0F172AL, theme.infoColor.toArgb().toLong(), 4.5f))
            }

            Card(
                modifier = Modifier.fillMaxWidth().heightIn(max = 640.dp).border(theme.cardBorderWidth, theme.border, dialogShape),
                colors = CardDefaults.cardColors(containerColor = theme.dialog),
                shape = dialogShape
            ) {
                Column(
                    modifier = Modifier.padding(theme.dialogPadding).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Bulk Selection & Value Tools ($selectedCount sel)",
                            color = theme.textPrimary,
                            fontFamily = theme.fontDialog,
                            fontSize = theme.scaledSp(15f),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = theme.iconTint)
                        }
                    }

                    Text("Select by Flag Number Range", color = theme.accent, fontFamily = theme.fontCategoryHeader, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = fromNum, onValueChange = { fromNum = it }, label = { Text("From", fontFamily = theme.fontInput) }, singleLine = true, colors = fieldColors, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = toNum, onValueChange = { toNum = it }, label = { Text("To", fontFamily = theme.fontInput) }, singleLine = true, colors = fieldColors, modifier = Modifier.weight(1f))
                        Button(
                            onClick = { onSelectRange(fromNum.toIntOrNull() ?: 1, toNum.toIntOrNull() ?: 100, applyCat, replaceSel) },
                            colors = theme.primaryButtonColors(),
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Select", fontFamily = theme.fontButton, fontWeight = FontWeight.Bold) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = applyCat, onCheckedChange = { applyCat = it }, colors = theme.checkboxColors())
                        Text("Apply category filter ($activeCategoryFilter)", color = theme.textSecondary, fontFamily = theme.fontBody, fontSize = theme.scaledSp(11f))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = replaceSel, onCheckedChange = { replaceSel = it }, colors = theme.checkboxColors())
                        Text("Replace existing selection", color = theme.textSecondary, fontFamily = theme.fontBody, fontSize = theme.scaledSp(11f))
                    }

                    HorizontalDivider(color = theme.divider)
                    Text("Bulk Switches on Selected Flags", color = theme.infoColor, fontFamily = theme.fontCategoryHeader, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { onBulkSetUniversalEnabled(true) }, shape = RoundedCornerShape(theme.buttonRadius), modifier = Modifier.weight(1f).heightIn(min = 44.dp)) {
                            Text("Enable Universals", color = theme.accent, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                        }
                        OutlinedButton(onClick = { onBulkSetUniversalEnabled(false) }, shape = RoundedCornerShape(theme.buttonRadius), modifier = Modifier.weight(1f).heightIn(min = 44.dp)) {
                            Text("Disable Universals", color = theme.updatedColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = customSubVal, onValueChange = { customSubVal = it }, label = { Text("Set Subflags Value", fontFamily = theme.fontInput) }, singleLine = true, colors = fieldColors, modifier = Modifier.weight(1f))
                        Button(
                            onClick = { onBulkSetSubFlagValue(customSubVal) },
                            colors = ButtonDefaults.buttonColors(containerColor = theme.infoColor, contentColor = onInfo),
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Apply", fontFamily = theme.fontButton, fontWeight = FontWeight.Bold) }
                    }

                    HorizontalDivider(color = theme.divider)
                    Text("Find & Replace", color = theme.accent, fontFamily = theme.fontCategoryHeader, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = findText, onValueChange = { findText = it }, label = { Text("Find text", fontFamily = theme.fontInput) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = replaceText, onValueChange = { replaceText = it }, label = { Text("Replace with", fontFamily = theme.fontInput) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = onlySel, onCheckedChange = { onlySel = it }, colors = theme.checkboxColors()); Text("Selected Only", color = theme.textSecondary, fontFamily = theme.fontBody, fontSize = theme.scaledSp(11f)) }
                        Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = inNames, onCheckedChange = { inNames = it }, colors = theme.checkboxColors()); Text("Names", color = theme.textSecondary, fontFamily = theme.fontBody, fontSize = theme.scaledSp(11f)) }
                        Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = inCodes, onCheckedChange = { inCodes = it }, colors = theme.checkboxColors()); Text("Codes", color = theme.textSecondary, fontFamily = theme.fontBody, fontSize = theme.scaledSp(11f)) }
                        Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = inVals, onCheckedChange = { inVals = it }, colors = theme.checkboxColors()); Text("Values", color = theme.textSecondary, fontFamily = theme.fontBody, fontSize = theme.scaledSp(11f)) }
                        Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = inSubs, onCheckedChange = { inSubs = it }, colors = theme.checkboxColors()); Text("Subflags", color = theme.textSecondary, fontFamily = theme.fontBody, fontSize = theme.scaledSp(11f)) }
                    }
                    Button(
                        onClick = { onFindAndReplace(findText, replaceText, onlySel, inNames, inCodes, inVals, inSubs) },
                        colors = theme.primaryButtonColors(),
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text("Run Find & Replace", fontFamily = theme.fontButton, fontWeight = FontWeight.Bold) }

                    HorizontalDivider(color = theme.divider)
                    OutlinedButton(
                        onClick = {
                            onRestoreAllModified()
                            onDismiss()
                        },
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Restore, contentDescription = null, tint = theme.errorColor, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Restore All Modified Entries to Original", color = theme.errorColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11.5f))
                    }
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
        ScreenThemeScope(AppScreenTarget.DIALOGS) {
            val theme = LocalMetaTheme.current
            val dialogShape = RoundedCornerShape(theme.dialogRadius)
            val fieldColors = theme.outlinedFieldColors()
            val onInfo = remember(theme.infoColor) {
                Color(ThemeColorMath.ensureReadableForeground(0xFF0F172AL, theme.infoColor.toArgb().toLong(), 4.5f))
            }

            Card(
                modifier = Modifier.fillMaxWidth().heightIn(max = 640.dp).border(theme.cardBorderWidth, theme.border, dialogShape),
                colors = CardDefaults.cardColors(containerColor = theme.dialog),
                shape = dialogShape
            ) {
                Column(
                    modifier = Modifier.padding(theme.dialogPadding).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Workspaces & Drafts", color = theme.textPrimary, fontFamily = theme.fontDialog, fontSize = theme.scaledSp(15f), fontWeight = FontWeight.Bold)
                        IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = theme.iconTint)
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Auto-save active workspace ($activeWorkspaceName)", color = theme.textSecondary, fontFamily = theme.fontBody, fontSize = theme.scaledSp(11.5f), modifier = Modifier.weight(1f))
                        Switch(checked = autoSaveEnabled, onCheckedChange = onToggleAutoSave, colors = theme.switchColors())
                    }
                    OutlinedButton(onClick = onManualSave, shape = RoundedCornerShape(theme.buttonRadius), modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)) {
                        Icon(Icons.Default.Save, contentDescription = null, tint = theme.accent, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Current Workspace Now", color = theme.accent, fontFamily = theme.fontButton, fontSize = theme.scaledSp(12f))
                    }

                    HorizontalDivider(color = theme.divider)
                    Text("WORKSPACES (${workspaces.size})", color = theme.accent, fontFamily = theme.fontCategoryHeader, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = wsName, onValueChange = { wsName = it }, label = { Text("New workspace name", fontFamily = theme.fontInput) }, singleLine = true, colors = fieldColors, modifier = Modifier.weight(1f))
                        Button(
                            onClick = { onCreateWorkspace(wsName); wsName = "" },
                            colors = theme.primaryButtonColors(),
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Create", fontFamily = theme.fontButton, fontWeight = FontWeight.Bold) }
                    }
                    workspaces.forEach { ws ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (ws.id == activeWorkspaceId) theme.accentContainer else theme.inputBackground)
                                .border(1.dp, if (ws.id == activeWorkspaceId) theme.accent else theme.border, RoundedCornerShape(8.dp))
                                .clickable { onSwitchWorkspace(ws.id); onDismiss() }
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ws.name, color = theme.textPrimary, fontFamily = theme.fontBody, fontSize = theme.scaledSp(12.5f), fontWeight = FontWeight.SemiBold)
                                Text("${ws.universalCount} flags • ${ws.enabledCount} enabled • ${ws.modifiedCount} modified", color = theme.textTertiary, fontFamily = theme.fontBody, fontSize = theme.scaledSp(10f))
                            }
                            if (ws.id != activeWorkspaceId) {
                                IconButton(onClick = { onDeleteWorkspace(ws.id) }, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete workspace", tint = theme.errorColor, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = theme.divider)
                    Text("SAVED DRAFTS (${drafts.size})", color = theme.infoColor, fontFamily = theme.fontCategoryHeader, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = draftName, onValueChange = { draftName = it }, label = { Text("Draft snapshot name", fontFamily = theme.fontInput) }, singleLine = true, colors = fieldColors, modifier = Modifier.weight(1f))
                        Button(
                            onClick = { onSaveDraft(draftName); draftName = "" },
                            colors = ButtonDefaults.buttonColors(containerColor = theme.infoColor, contentColor = onInfo),
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Save", fontFamily = theme.fontButton, fontWeight = FontWeight.Bold) }
                    }
                    drafts.forEach { d ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(theme.inputBackground)
                                .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(d.name, color = theme.textPrimary, fontFamily = theme.fontBody, fontSize = theme.scaledSp(12f), fontWeight = FontWeight.SemiBold)
                                Text("${d.universalCount} flags • ${d.enabledCount} enabled", color = theme.textTertiary, fontFamily = theme.fontBody, fontSize = theme.scaledSp(10f))
                            }
                            TextButton(onClick = { onRestoreDraft(d); onDismiss() }) {
                                Text("Restore", color = theme.accent, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                            }
                            IconButton(onClick = { onDeleteDraft(d.id) }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete draft", tint = theme.errorColor, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
