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
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.FlagInfoAdvancedEngine
import com.example.model.CustomFlagField
import com.example.model.EnhancedParsedFlagData
import com.example.model.FlagInfoFormatPreset
import com.example.model.FlagInfoSideBySideComparison
import com.example.model.FlagInfoTemplate
import com.example.model.ParsedFlagItem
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
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FlagInfoEnhancedToolboxCard(
    activeFlag: ParsedFlagItem,
    allFlags: List<ParsedFlagItem>,
    enhancedData: EnhancedParsedFlagData,
    customFields: List<CustomFlagField>,
    selectedPreset: FlagInfoFormatPreset,
    savedTemplates: List<FlagInfoTemplate>,
    activeTemplate: FlagInfoTemplate?,
    onSelectPreset: (FlagInfoFormatPreset) -> Unit,
    onSelectTemplate: (FlagInfoTemplate?) -> Unit,
    onAddCustomField: (CustomFlagField) -> Unit,
    onDeleteCustomField: (String) -> Unit,
    onMoveCustomField: (Int, Int) -> Unit,
    onMoveParameter: (Int, Int) -> Unit,
    onBulkSetParameters: (value: String?, isSubFlag: Boolean?) -> Unit,
    onRestoreOriginal: () -> Unit,
    onCopyFormatted: (String, String) -> Unit,
    onSaveTemplate: (FlagInfoTemplate) -> Unit,
    onDeleteTemplate: (String) -> Unit,
    onOpenCompareModal: () -> Unit,
    onMergeSelectedFlags: () -> Unit,
    onExportAllTxt: () -> Unit,
    onExportAllJson: () -> Unit
) {
    var showAddFieldDialog by remember { mutableStateOf(false) }
    var showTemplateDialog by remember { mutableStateOf(false) }
    var showBulkParamDialog by remember { mutableStateOf(false) }
    var showSelectiveCopyDialog by remember { mutableStateOf(false) }
    var groupMode by remember { mutableStateOf("NONE") } // NONE, APP, VERSION

    val formattedOutput = remember(activeFlag, customFields, selectedPreset, activeTemplate) {
        FlagInfoAdvancedEngine.formatWithPreset(activeFlag, selectedPreset, customFields, activeTemplate)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, AmoledBorder, RoundedCornerShape(14.dp))
            .testTag("flag_info_enhanced_toolbox"),
        colors = CardDefaults.cardColors(containerColor = AmoledCard),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TEMPLATE & FIELD INTELLIGENCE",
                    color = TextTertiary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(InfoBlue.copy(alpha = 0.16f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = enhancedData.detectedTemplate.label,
                        color = InfoBlue,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Text(
                text = "Inferred App: ${FlagInfoAdvancedEngine.inferApplicationName(activeFlag).ifBlank { "Unspecified" }} • Normalized Ver: ${enhancedData.normalizedVersion.ifBlank { "-" }} • Order: ${enhancedData.detectedFieldOrder.joinToString(" → ")}",
                color = TextSecondary,
                fontSize = 11.sp
            )

            if (enhancedData.duplicateFieldsInBlock.isNotEmpty() || enhancedData.duplicateParameterNames.isNotEmpty()) {
                ValidationNoticeBanner(
                    title = "Duplicate Fields / Parameters Detected",
                    message = "Fields: ${enhancedData.duplicateFieldsInBlock.joinToString().ifBlank { "none" }} • Params: ${enhancedData.duplicateParameterNames.joinToString().ifBlank { "none" }}",
                    tone = BannerTone.WARNING,
                    testTag = "flag_info_dup_warning"
                )
            }

            // Parameter Value Types Summary + Quick Reorder / Bulk Edit
            if (activeFlag.parameters.isNotEmpty()) {
                Text("PARAMETERS TYPE & ORDER (${activeFlag.parameters.size})", color = TextTertiary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                activeFlag.parameters.forEachIndexed { idx, param ->
                    val pType = FlagInfoAdvancedEngine.identifyParameterType(param.value)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(AmoledBackground)
                            .border(1.dp, AmoledBorder, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${param.name}: ${param.value}", color = TextPrimary, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace)
                            Text("Type: ${pType.label}${if (param.isSubFlag) " • Sub Flag" else ""}", color = AccentGreen, fontSize = 10.sp)
                        }
                        IconButton(onClick = { onMoveParameter(idx, -1) }, enabled = idx > 0, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = "Move parameter up", tint = TextSecondary, modifier = Modifier.size(15.dp))
                        }
                        IconButton(onClick = { onMoveParameter(idx, 1) }, enabled = idx < activeFlag.parameters.lastIndex, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = "Move parameter down", tint = TextSecondary, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }

            // Unknown & Custom Fields Editor
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("CUSTOM / PRESERVED FIELDS (${customFields.size})", color = TextTertiary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = "+ Add Field",
                    color = AccentGreen,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clickable { showAddFieldDialog = true }
                        .testTag("flag_info_add_custom_field")
                )
            }
            customFields.forEachIndexed { idx, field ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(AmoledBackground)
                        .border(1.dp, AmoledBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${field.label}: ${field.value}", color = TextPrimary, fontSize = 11.5.sp)
                        if (field.isUnknownPreserved) {
                            Text("Preserved unknown field", color = InfoBlue, fontSize = 10.sp)
                        }
                    }
                    IconButton(onClick = { onMoveCustomField(idx, -1) }, enabled = idx > 0, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.ArrowUpward, contentDescription = "Move field up", tint = TextSecondary, modifier = Modifier.size(14.dp))
                    }
                    IconButton(onClick = { onMoveCustomField(idx, 1) }, enabled = idx < customFields.lastIndex, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.ArrowDownward, contentDescription = "Move field down", tint = TextSecondary, modifier = Modifier.size(14.dp))
                    }
                    IconButton(onClick = { onDeleteCustomField(field.id) }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete custom field", tint = DangerRed, modifier = Modifier.size(14.dp))
                    }
                }
            }

            // Format Presets & Templates
            Text("FORMAT PRESET & CUSTOM TEMPLATES", color = TextTertiary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FlagInfoFormatPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = activeTemplate == null && selectedPreset == preset,
                        onClick = {
                            onSelectTemplate(null)
                            onSelectPreset(preset)
                        },
                        label = { Text(preset.label, fontSize = 11.sp) }
                    )
                }
                savedTemplates.forEach { tpl ->
                    FilterChip(
                        selected = activeTemplate?.id == tpl.id,
                        onClick = { onSelectTemplate(tpl) },
                        label = { Text("★ ${tpl.name}", fontSize = 11.sp) }
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(AmoledBackground)
                    .border(1.dp, AmoledBorder, RoundedCornerShape(8.dp))
                    .padding(10.dp)
            ) {
                Text(formattedOutput, color = TextSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
            }

            // Action Grid
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = { onCopyFormatted(formattedOutput, "Formatted Flag Info") }) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp), tint = AccentGreen)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Copy Preset", color = TextPrimary, fontSize = 11.5.sp)
                }
                OutlinedButton(onClick = { showSelectiveCopyDialog = true }) {
                    Text("Copy Selected Fields", color = InfoBlue, fontSize = 11.5.sp)
                }
                OutlinedButton(onClick = { showBulkParamDialog = true }, enabled = activeFlag.parameters.isNotEmpty()) {
                    Text("Bulk Edit Params", color = WarningYellow, fontSize = 11.5.sp)
                }
                OutlinedButton(onClick = onRestoreOriginal) {
                    Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(15.dp), tint = TextSecondary)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Restore Original", color = TextPrimary, fontSize = 11.5.sp)
                }
                OutlinedButton(onClick = { showTemplateDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp), tint = AccentGreen)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Templates", color = TextPrimary, fontSize = 11.5.sp)
                }
                if (allFlags.size > 1) {
                    OutlinedButton(onClick = onOpenCompareModal, modifier = Modifier.testTag("flag_info_compare_two")) {
                        Icon(Icons.Default.CompareArrows, contentDescription = null, modifier = Modifier.size(15.dp), tint = InfoBlue)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Compare Two", color = InfoBlue, fontSize = 11.5.sp)
                    }
                    OutlinedButton(onClick = onMergeSelectedFlags, modifier = Modifier.testTag("flag_info_merge_all")) {
                        Icon(Icons.Default.MergeType, contentDescription = null, modifier = Modifier.size(15.dp), tint = AccentGreen)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Merge (${allFlags.size})", color = AccentGreen, fontSize = 11.5.sp)
                    }
                }
                OutlinedButton(onClick = onExportAllTxt) {
                    Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(15.dp), tint = AccentGreen)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Export TXT", color = AccentGreen, fontSize = 11.5.sp)
                }
                OutlinedButton(onClick = onExportAllJson) {
                    Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(15.dp), tint = InfoBlue)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Save JSON", color = InfoBlue, fontSize = 11.5.sp)
                }
            }

            if (allFlags.size > 1) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = groupMode == "APP",
                        onClick = { groupMode = if (groupMode == "APP") "NONE" else "APP" },
                        label = { Text("Group by App", fontSize = 11.sp) }
                    )
                    FilterChip(
                        selected = groupMode == "VERSION",
                        onClick = { groupMode = if (groupMode == "VERSION") "NONE" else "VERSION" },
                        label = { Text("Group by Version", fontSize = 11.sp) }
                    )
                }
                if (groupMode != "NONE") {
                    val groups = if (groupMode == "APP") {
                        FlagInfoAdvancedEngine.groupByApplication(allFlags)
                    } else {
                        FlagInfoAdvancedEngine.groupByVersion(allFlags)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        groups.forEach { (grp, list) ->
                            Text(
                                text = "• $grp (${list.size}): ${list.joinToString(", ") { it.universe.ifBlank { "Flag" } }}",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddFieldDialog) {
        var label by remember { mutableStateOf("") }
        var value by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddFieldDialog = false },
            containerColor = AmoledCard,
            title = { Text("Add Custom Field", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Field Name (e.g. Owner)") }, singleLine = true)
                    OutlinedTextField(value = value, onValueChange = { value = it }, label = { Text("Field Value") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (label.isNotBlank()) {
                            onAddCustomField(CustomFlagField(label = label.trim(), value = value.trim()))
                            showAddFieldDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentGreen, contentColor = Color.Black)
                ) { Text("Add", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showAddFieldDialog = false }) { Text("Cancel", color = TextSecondary) } }
        )
    }

    if (showBulkParamDialog) {
        var bulkValue by remember { mutableStateOf("") }
        var tagSub by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { showBulkParamDialog = false },
            containerColor = AmoledCard,
            title = { Text("Bulk Update All Parameters", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = bulkValue, onValueChange = { bulkValue = it }, label = { Text("New Value (leave blank to keep)") }, singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = tagSub, onCheckedChange = { tagSub = it })
                        Text("Mark all as (Sub Flag)", color = TextPrimary, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onBulkSetParameters(bulkValue.takeIf { it.isNotBlank() }, tagSub)
                        showBulkParamDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentGreen, contentColor = Color.Black)
                ) { Text("Apply to All", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showBulkParamDialog = false }) { Text("Cancel", color = TextSecondary) } }
        )
    }

    if (showSelectiveCopyDialog) {
        val allSlots = listOf("Application", "Universe", "Stable Id", "Parameters", "Use", "Version", "Custom")
        var chosen by remember { mutableStateOf(setOf("Universe", "Parameters", "Use")) }
        AlertDialog(
            onDismissRequest = { showSelectiveCopyDialog = false },
            containerColor = AmoledCard,
            title = { Text("Copy Selected Fields", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    allSlots.forEach { slot ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    chosen = if (chosen.contains(slot)) chosen - slot else chosen + slot
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = chosen.contains(slot),
                                onCheckedChange = { checked -> chosen = if (checked) chosen + slot else chosen - slot }
                            )
                            Text(slot, color = TextPrimary, fontSize = 13.sp)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val txt = FlagInfoAdvancedEngine.formatSelectedFields(activeFlag, chosen, customFields)
                        onCopyFormatted(txt, "Selected Fields")
                        showSelectiveCopyDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentGreen, contentColor = Color.Black)
                ) { Text("Copy Selected", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showSelectiveCopyDialog = false }) { Text("Cancel", color = TextSecondary) } }
        )
    }

    if (showTemplateDialog) {
        var tplName by remember { mutableStateOf("") }
        var boldHeaders by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { showTemplateDialog = false },
            containerColor = AmoledCard,
            title = { Text("Custom Flag Templates", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = tplName, onValueChange = { tplName = it }, label = { Text("New Template Name") }, singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = boldHeaders, onCheckedChange = { boldHeaders = it })
                        Text("Bold Markdown Headers (**Field:**)", color = TextPrimary, fontSize = 12.sp)
                    }
                    savedTemplates.forEach { tpl ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(tpl.name, color = TextSecondary, fontSize = 12.sp)
                            IconButton(onClick = { onDeleteTemplate(tpl.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete template", tint = DangerRed, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (tplName.isNotBlank()) {
                            onSaveTemplate(
                                FlagInfoTemplate(
                                    id = UUID.randomUUID().toString(),
                                    name = tplName.trim(),
                                    fieldOrder = listOf("Application", "Universe", "Stable Id", "Parameters", "Use", "Version", "Custom"),
                                    boldHeaders = boldHeaders
                                )
                            )
                            showTemplateDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentGreen, contentColor = Color.Black)
                ) { Text("Save Template", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showTemplateDialog = false }) { Text("Close", color = TextSecondary) } }
        )
    }
}

@Composable
fun FlagInfoSideBySideCompareDialog(
    flagA: ParsedFlagItem,
    flagB: ParsedFlagItem,
    onDismiss: () -> Unit
) {
    val comparison: FlagInfoSideBySideComparison = remember(flagA, flagB) {
        FlagInfoAdvancedEngine.compareTwoFlags(flagA, flagB)
    }
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, AmoledBorder, RoundedCornerShape(16.dp)),
            colors = CardDefaults.cardColors(containerColor = AmoledCard),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Side-by-Side Comparison", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text("${comparison.flagATitle} ↔ ${comparison.flagBTitle}", color = AccentGreen, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                HorizontalDivider(color = AmoledBorder)

                comparison.fieldDiffs.forEach { diff ->
                    val borderCol = if (diff.isDifferent) WarningYellow else AmoledBorder
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(AmoledBackground)
                            .border(1.dp, borderCol, RoundedCornerShape(8.dp))
                            .padding(8.dp)
                    ) {
                        Text(diff.fieldName, color = if (diff.isDifferent) WarningYellow else TextTertiary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text("A: ${diff.valueA.ifBlank { "-" }}", color = TextSecondary, fontSize = 11.sp)
                        Text("B: ${diff.valueB.ifBlank { "-" }}", color = TextPrimary, fontSize = 11.sp)
                    }
                }

                if (comparison.parameterDiffs.isNotEmpty()) {
                    Text("PARAMETER DIFFS", color = TextTertiary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    comparison.parameterDiffs.forEach { diff ->
                        val borderCol = if (diff.isDifferent) InfoBlue else AmoledBorder
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(AmoledBackground)
                                .border(1.dp, borderCol, RoundedCornerShape(8.dp))
                                .padding(8.dp)
                        ) {
                            Text(diff.fieldName, color = if (diff.isDifferent) InfoBlue else TextSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                            Text("A: ${diff.valueA}   |   B: ${diff.valueB}", color = TextPrimary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                }

                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                    Text("Close", color = AccentGreen)
                }
            }
        }
    }
}
