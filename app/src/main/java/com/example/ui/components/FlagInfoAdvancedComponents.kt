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
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.OutlinedTextFieldDefaults
import com.example.model.AppScreenTarget
import com.example.ui.theme.LocalMetaTheme
import com.example.ui.theme.ScreenThemeScope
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
    onExportAllJson: () -> Unit,
    onExportAllMarkdown: () -> Unit = {}
) {
    val theme = LocalMetaTheme.current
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
            .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
            .testTag("flag_info_enhanced_toolbox"),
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
                    text = "TEMPLATE & FIELD INTELLIGENCE",
                    color = theme.textTertiary,
                    fontFamily = theme.fontCategoryHeader,
                    fontSize = theme.scaledSp(11f),
                    fontWeight = FontWeight.Bold
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(theme.infoContainer)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = enhancedData.detectedTemplate.label,
                        color = theme.infoColor,
                        fontFamily = theme.fontBody,
                        fontSize = theme.scaledSp(10.5f),
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Text(
                text = "Inferred App: ${FlagInfoAdvancedEngine.inferApplicationName(activeFlag).ifBlank { "Unspecified" }} • Normalized Ver: ${enhancedData.normalizedVersion.ifBlank { "-" }} • Order: ${enhancedData.detectedFieldOrder.joinToString(" → ")}",
                color = theme.textSecondary,
                fontFamily = theme.fontBody,
                fontSize = theme.scaledSp(11f)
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
                Text(
                    "PARAMETERS TYPE & ORDER (${activeFlag.parameters.size})",
                    color = theme.textTertiary,
                    fontFamily = theme.fontCategoryHeader,
                    fontSize = theme.scaledSp(10.5f),
                    fontWeight = FontWeight.Bold
                )
                activeFlag.parameters.forEachIndexed { idx, param ->
                    val pType = FlagInfoAdvancedEngine.identifyParameterType(param.value)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(theme.inputBackground)
                            .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${param.name}: ${param.value}",
                                color = theme.textPrimary,
                                fontSize = theme.scaledSp(11.5f),
                                fontFamily = theme.fontFlagCode
                            )
                            Text(
                                "Type: ${pType.label}${if (param.isSubFlag) " • Sub Flag" else ""}",
                                color = theme.accent,
                                fontFamily = theme.fontBody,
                                fontSize = theme.scaledSp(10f)
                            )
                        }
                        IconButton(onClick = { onMoveParameter(idx, -1) }, enabled = idx > 0, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = "Move parameter up", tint = theme.textSecondary, modifier = Modifier.size(15.dp))
                        }
                        IconButton(onClick = { onMoveParameter(idx, 1) }, enabled = idx < activeFlag.parameters.lastIndex, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = "Move parameter down", tint = theme.textSecondary, modifier = Modifier.size(15.dp))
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
                Text(
                    "CUSTOM / PRESERVED FIELDS (${customFields.size})",
                    color = theme.textTertiary,
                    fontFamily = theme.fontCategoryHeader,
                    fontSize = theme.scaledSp(10.5f),
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "+ Add Field",
                    color = theme.accent,
                    fontFamily = theme.fontButton,
                    fontSize = theme.scaledSp(11.5f),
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
                        .background(theme.inputBackground)
                        .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${field.label}: ${field.value}", color = theme.textPrimary, fontFamily = theme.fontBody, fontSize = theme.scaledSp(11.5f))
                        if (field.isUnknownPreserved) {
                            Text("Preserved unknown field", color = theme.infoColor, fontFamily = theme.fontBody, fontSize = theme.scaledSp(10f))
                        }
                    }
                    IconButton(onClick = { onMoveCustomField(idx, -1) }, enabled = idx > 0, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.ArrowUpward, contentDescription = "Move field up", tint = theme.textSecondary, modifier = Modifier.size(14.dp))
                    }
                    IconButton(onClick = { onMoveCustomField(idx, 1) }, enabled = idx < customFields.lastIndex, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.ArrowDownward, contentDescription = "Move field down", tint = theme.textSecondary, modifier = Modifier.size(14.dp))
                    }
                    IconButton(onClick = { onDeleteCustomField(field.id) }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete custom field", tint = theme.errorColor, modifier = Modifier.size(14.dp))
                    }
                }
            }

            // Format Presets & Templates
            Text(
                "FORMAT PRESET & CUSTOM TEMPLATES",
                color = theme.textTertiary,
                fontFamily = theme.fontCategoryHeader,
                fontSize = theme.scaledSp(10.5f),
                fontWeight = FontWeight.Bold
            )
            val chipColors = FilterChipDefaults.filterChipColors(
                containerColor = theme.inputBackground,
                labelColor = theme.textSecondary,
                selectedContainerColor = theme.accentContainer,
                selectedLabelColor = theme.accent
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FlagInfoFormatPreset.entries.forEach { preset ->
                    val isSel = activeTemplate == null && selectedPreset == preset
                    FilterChip(
                        selected = isSel,
                        onClick = {
                            onSelectTemplate(null)
                            onSelectPreset(preset)
                        },
                        label = { Text(preset.label, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f)) },
                        colors = chipColors,
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSel,
                            borderColor = theme.border,
                            selectedBorderColor = theme.accent
                        )
                    )
                }
                savedTemplates.forEach { tpl ->
                    val isSel = activeTemplate?.id == tpl.id
                    FilterChip(
                        selected = isSel,
                        onClick = { onSelectTemplate(tpl) },
                        label = { Text("★ ${tpl.name}", fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f)) },
                        colors = chipColors,
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSel,
                            borderColor = theme.border,
                            selectedBorderColor = theme.accent
                        )
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(theme.inputBackground)
                    .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                    .padding(10.dp)
            ) {
                Text(formattedOutput, color = theme.textSecondary, fontSize = theme.scaledSp(11f), fontFamily = theme.fontFlagCode)
            }

            // Action Grid
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onCopyFormatted(formattedOutput, "Formatted Flag Info") },
                    border = androidx.compose.foundation.BorderStroke(1.dp, theme.border),
                    shape = RoundedCornerShape(theme.buttonRadius)
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp), tint = theme.accent)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Copy Preset", color = theme.textPrimary, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11.5f))
                }
                OutlinedButton(
                    onClick = { showSelectiveCopyDialog = true },
                    border = androidx.compose.foundation.BorderStroke(1.dp, theme.border),
                    shape = RoundedCornerShape(theme.buttonRadius)
                ) {
                    Text("Copy Selected Fields", color = theme.infoColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11.5f))
                }
                OutlinedButton(
                    onClick = { showBulkParamDialog = true },
                    enabled = activeFlag.parameters.isNotEmpty(),
                    border = androidx.compose.foundation.BorderStroke(1.dp, theme.border),
                    shape = RoundedCornerShape(theme.buttonRadius)
                ) {
                    Text("Bulk Edit Params", color = theme.warningColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11.5f))
                }
                OutlinedButton(
                    onClick = onRestoreOriginal,
                    border = androidx.compose.foundation.BorderStroke(1.dp, theme.border),
                    shape = RoundedCornerShape(theme.buttonRadius)
                ) {
                    Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(15.dp), tint = theme.textSecondary)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Restore Original", color = theme.textPrimary, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11.5f))
                }
                OutlinedButton(
                    onClick = { showTemplateDialog = true },
                    border = androidx.compose.foundation.BorderStroke(1.dp, theme.border),
                    shape = RoundedCornerShape(theme.buttonRadius)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp), tint = theme.accent)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Templates", color = theme.textPrimary, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11.5f))
                }
                if (allFlags.size > 1) {
                    OutlinedButton(
                        onClick = onOpenCompareModal,
                        modifier = Modifier.testTag("flag_info_compare_two"),
                        border = androidx.compose.foundation.BorderStroke(1.dp, theme.border),
                        shape = RoundedCornerShape(theme.buttonRadius)
                    ) {
                        Icon(Icons.Default.CompareArrows, contentDescription = null, modifier = Modifier.size(15.dp), tint = theme.infoColor)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Compare Two", color = theme.infoColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11.5f))
                    }
                    OutlinedButton(
                        onClick = onMergeSelectedFlags,
                        modifier = Modifier.testTag("flag_info_merge_all"),
                        border = androidx.compose.foundation.BorderStroke(1.dp, theme.border),
                        shape = RoundedCornerShape(theme.buttonRadius)
                    ) {
                        Icon(Icons.Default.MergeType, contentDescription = null, modifier = Modifier.size(15.dp), tint = theme.accent)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Merge (${allFlags.size})", color = theme.accent, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11.5f))
                    }
                }
                OutlinedButton(
                    onClick = onExportAllTxt,
                    border = androidx.compose.foundation.BorderStroke(1.dp, theme.border),
                    shape = RoundedCornerShape(theme.buttonRadius)
                ) {
                    Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(15.dp), tint = theme.accent)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Export TXT", color = theme.accent, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11.5f))
                }
                OutlinedButton(
                    onClick = onExportAllJson,
                    border = androidx.compose.foundation.BorderStroke(1.dp, theme.border),
                    shape = RoundedCornerShape(theme.buttonRadius)
                ) {
                    Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(15.dp), tint = theme.infoColor)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Save JSON", color = theme.infoColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11.5f))
                }
                OutlinedButton(
                    onClick = onExportAllMarkdown,
                    border = androidx.compose.foundation.BorderStroke(1.dp, theme.border),
                    shape = RoundedCornerShape(theme.buttonRadius)
                ) {
                    Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(15.dp), tint = theme.successColor)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Export MD", color = theme.successColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11.5f))
                }
            }

            if (allFlags.size > 1) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = groupMode == "APP",
                        onClick = { groupMode = if (groupMode == "APP") "NONE" else "APP" },
                        label = { Text("Group by App", fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f)) },
                        colors = chipColors,
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = groupMode == "APP",
                            borderColor = theme.border,
                            selectedBorderColor = theme.accent
                        )
                    )
                    FilterChip(
                        selected = groupMode == "VERSION",
                        onClick = { groupMode = if (groupMode == "VERSION") "NONE" else "VERSION" },
                        label = { Text("Group by Version", fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f)) },
                        colors = chipColors,
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = groupMode == "VERSION",
                            borderColor = theme.border,
                            selectedBorderColor = theme.accent
                        )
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
                                color = theme.textSecondary,
                                fontFamily = theme.fontBody,
                                fontSize = theme.scaledSp(11f)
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
        ScreenThemeScope(AppScreenTarget.DIALOGS) {
            val dlgTheme = LocalMetaTheme.current
            AlertDialog(
                onDismissRequest = { showAddFieldDialog = false },
                containerColor = dlgTheme.dialog,
                shape = RoundedCornerShape(dlgTheme.dialogRadius),
                title = {
                    Text(
                        "Add Custom Field",
                        color = dlgTheme.textPrimary,
                        fontFamily = dlgTheme.fontDialog,
                        fontSize = dlgTheme.scaledSp(16f),
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = label,
                            onValueChange = { label = it },
                            label = { Text("Field Name (e.g. Owner)") },
                            singleLine = true,
                            colors = dlgTheme.outlinedFieldColors(dlgTheme.inputBackground)
                        )
                        OutlinedTextField(
                            value = value,
                            onValueChange = { value = it },
                            label = { Text("Field Value") },
                            colors = dlgTheme.outlinedFieldColors(dlgTheme.inputBackground)
                        )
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
                        colors = dlgTheme.primaryButtonColors(),
                        shape = RoundedCornerShape(dlgTheme.buttonRadius)
                    ) { Text("Add", fontFamily = dlgTheme.fontButton, fontWeight = FontWeight.Bold) }
                },
                dismissButton = {
                    TextButton(onClick = { showAddFieldDialog = false }) {
                        Text("Cancel", color = dlgTheme.textSecondary, fontFamily = dlgTheme.fontButton)
                    }
                }
            )
        }
    }

    if (showBulkParamDialog) {
        var bulkValue by remember { mutableStateOf("") }
        var tagSub by remember { mutableStateOf(true) }
        ScreenThemeScope(AppScreenTarget.DIALOGS) {
            val dlgTheme = LocalMetaTheme.current
            AlertDialog(
                onDismissRequest = { showBulkParamDialog = false },
                containerColor = dlgTheme.dialog,
                shape = RoundedCornerShape(dlgTheme.dialogRadius),
                title = {
                    Text(
                        "Bulk Update All Parameters",
                        color = dlgTheme.textPrimary,
                        fontFamily = dlgTheme.fontDialog,
                        fontSize = dlgTheme.scaledSp(16f),
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = bulkValue,
                            onValueChange = { bulkValue = it },
                            label = { Text("New Value (leave blank to keep)") },
                            singleLine = true,
                            colors = dlgTheme.outlinedFieldColors(dlgTheme.inputBackground)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = tagSub,
                                onCheckedChange = { tagSub = it },
                                colors = dlgTheme.checkboxColors()
                            )
                            Text("Mark all as (Sub Flag)", color = dlgTheme.textPrimary, fontFamily = dlgTheme.fontBody, fontSize = dlgTheme.scaledSp(12f))
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            onBulkSetParameters(bulkValue.takeIf { it.isNotBlank() }, tagSub)
                            showBulkParamDialog = false
                        },
                        colors = dlgTheme.primaryButtonColors(),
                        shape = RoundedCornerShape(dlgTheme.buttonRadius)
                    ) { Text("Apply to All", fontFamily = dlgTheme.fontButton, fontWeight = FontWeight.Bold) }
                },
                dismissButton = {
                    TextButton(onClick = { showBulkParamDialog = false }) {
                        Text("Cancel", color = dlgTheme.textSecondary, fontFamily = dlgTheme.fontButton)
                    }
                }
            )
        }
    }

    if (showSelectiveCopyDialog) {
        val allSlots = listOf("Application", "Universe", "Stable Id", "Parameters", "Use", "Version", "Custom")
        var chosen by remember { mutableStateOf(setOf("Universe", "Parameters", "Use")) }
        ScreenThemeScope(AppScreenTarget.DIALOGS) {
            val dlgTheme = LocalMetaTheme.current
            AlertDialog(
                onDismissRequest = { showSelectiveCopyDialog = false },
                containerColor = dlgTheme.dialog,
                shape = RoundedCornerShape(dlgTheme.dialogRadius),
                title = {
                    Text(
                        "Copy Selected Fields",
                        color = dlgTheme.textPrimary,
                        fontFamily = dlgTheme.fontDialog,
                        fontSize = dlgTheme.scaledSp(16f),
                        fontWeight = FontWeight.Bold
                    )
                },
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
                                    onCheckedChange = { checked -> chosen = if (checked) chosen + slot else chosen - slot },
                                    colors = dlgTheme.checkboxColors()
                                )
                                Text(slot, color = dlgTheme.textPrimary, fontFamily = dlgTheme.fontBody, fontSize = dlgTheme.scaledSp(13f))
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
                        colors = dlgTheme.primaryButtonColors(),
                        shape = RoundedCornerShape(dlgTheme.buttonRadius)
                    ) { Text("Copy Selected", fontFamily = dlgTheme.fontButton, fontWeight = FontWeight.Bold) }
                },
                dismissButton = {
                    TextButton(onClick = { showSelectiveCopyDialog = false }) {
                        Text("Cancel", color = dlgTheme.textSecondary, fontFamily = dlgTheme.fontButton)
                    }
                }
            )
        }
    }

    if (showTemplateDialog) {
        var tplName by remember { mutableStateOf("") }
        var boldHeaders by remember { mutableStateOf(true) }
        ScreenThemeScope(AppScreenTarget.DIALOGS) {
            val dlgTheme = LocalMetaTheme.current
            AlertDialog(
                onDismissRequest = { showTemplateDialog = false },
                containerColor = dlgTheme.dialog,
                shape = RoundedCornerShape(dlgTheme.dialogRadius),
                title = {
                    Text(
                        "Custom Flag Templates",
                        color = dlgTheme.textPrimary,
                        fontFamily = dlgTheme.fontDialog,
                        fontSize = dlgTheme.scaledSp(16f),
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = tplName,
                            onValueChange = { tplName = it },
                            label = { Text("New Template Name") },
                            singleLine = true,
                            colors = dlgTheme.outlinedFieldColors(dlgTheme.inputBackground)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = boldHeaders,
                                onCheckedChange = { boldHeaders = it },
                                colors = dlgTheme.checkboxColors()
                            )
                            Text("Bold Markdown Headers (**Field:**)", color = dlgTheme.textPrimary, fontFamily = dlgTheme.fontBody, fontSize = dlgTheme.scaledSp(12f))
                        }
                        savedTemplates.forEach { tpl ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(tpl.name, color = dlgTheme.textSecondary, fontFamily = dlgTheme.fontBody, fontSize = dlgTheme.scaledSp(12f))
                                IconButton(onClick = { onDeleteTemplate(tpl.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete template", tint = dlgTheme.errorColor, modifier = Modifier.size(16.dp))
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
                        colors = dlgTheme.primaryButtonColors(),
                        shape = RoundedCornerShape(dlgTheme.buttonRadius)
                    ) { Text("Save Template", fontFamily = dlgTheme.fontButton, fontWeight = FontWeight.Bold) }
                },
                dismissButton = {
                    TextButton(onClick = { showTemplateDialog = false }) {
                        Text("Close", color = dlgTheme.textSecondary, fontFamily = dlgTheme.fontButton)
                    }
                }
            )
        }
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
        ScreenThemeScope(AppScreenTarget.DIALOGS) {
            val theme = LocalMetaTheme.current
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.dialogRadius)),
                colors = CardDefaults.cardColors(containerColor = theme.dialog),
                shape = RoundedCornerShape(theme.dialogRadius)
            ) {
                Column(
                    modifier = Modifier
                        .padding(theme.dialogPadding)
                        .heightIn(max = 520.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "Side-by-Side Comparison",
                        color = theme.textPrimary,
                        fontFamily = theme.fontDialog,
                        fontSize = theme.scaledSp(16f),
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "${comparison.flagATitle} ↔ ${comparison.flagBTitle}",
                        color = theme.accent,
                        fontFamily = theme.fontBody,
                        fontSize = theme.scaledSp(12f),
                        fontWeight = FontWeight.SemiBold
                    )
                    HorizontalDivider(color = theme.divider)

                    comparison.fieldDiffs.forEach { diff ->
                        val borderCol = if (diff.isDifferent) theme.warningColor else theme.border
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(theme.inputBackground)
                                .border(1.dp, borderCol, RoundedCornerShape(8.dp))
                                .padding(8.dp)
                        ) {
                            Text(
                                diff.fieldName,
                                color = if (diff.isDifferent) theme.warningColor else theme.textTertiary,
                                fontFamily = theme.fontCategoryHeader,
                                fontSize = theme.scaledSp(11f),
                                fontWeight = FontWeight.Bold
                            )
                            Text("A: ${diff.valueA.ifBlank { "-" }}", color = theme.textSecondary, fontFamily = theme.fontBody, fontSize = theme.scaledSp(11f))
                            Text("B: ${diff.valueB.ifBlank { "-" }}", color = theme.textPrimary, fontFamily = theme.fontBody, fontSize = theme.scaledSp(11f))
                        }
                    }

                    if (comparison.parameterDiffs.isNotEmpty()) {
                        Text(
                            "PARAMETER DIFFS",
                            color = theme.textTertiary,
                            fontFamily = theme.fontCategoryHeader,
                            fontSize = theme.scaledSp(11f),
                            fontWeight = FontWeight.Bold
                        )
                        comparison.parameterDiffs.forEach { diff ->
                            val borderCol = if (diff.isDifferent) theme.infoColor else theme.border
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(theme.inputBackground)
                                    .border(1.dp, borderCol, RoundedCornerShape(8.dp))
                                    .padding(8.dp)
                            ) {
                                Text(
                                    diff.fieldName,
                                    color = if (diff.isDifferent) theme.infoColor else theme.textSecondary,
                                    fontSize = theme.scaledSp(11f),
                                    fontFamily = theme.fontFlagCode,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "A: ${diff.valueA}   |   B: ${diff.valueB}",
                                    color = theme.textPrimary,
                                    fontSize = theme.scaledSp(11f),
                                    fontFamily = theme.fontFlagCode
                                )
                            }
                        }
                    }

                    TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                        Text("Close", color = theme.accent, fontFamily = theme.fontButton)
                    }
                }
            }
        }
    }
}
