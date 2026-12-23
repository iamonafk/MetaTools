package com.example.ui.components.changelog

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NavigateBefore
import androidx.compose.material.icons.filled.NavigateNext
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ChangelogPdfEngine
import com.example.model.AppScreenTarget
import com.example.model.ChangelogCustomizationGroup
import com.example.model.ChangelogDesignTemplate
import com.example.model.ChangelogDocument
import com.example.model.ChangelogFontFamilyOption
import com.example.model.ChangelogMode
import com.example.model.ChangelogPageSize
import com.example.model.ChangelogSeparateSection
import com.example.model.ChangelogSeparatorStyle
import com.example.model.ChangelogTemplateConfig
import com.example.model.ChangelogTextAlign
import com.example.model.ChangelogVisualStyle
import com.example.ui.theme.LocalMetaTheme
import com.example.ui.theme.ScreenThemeScope
import java.util.Locale

private enum class ColorTargetField(val label: String) {
    PAGE_BG("Page Background"),
    CAT_BG("Category Heading Background"),
    CAT_TEXT("Category Heading Text"),
    ENTRY_TEXT("Flag & Sub-Flag Text"),
    GENERAL_TEXT("General / Meta Text"),
    NEW_IND("NEW Entry Indicator"),
    UPD_IND("UPDATED Entry Indicator"),
    REM_IND("REMOVED Entry Indicator"),
    SEPARATOR("Separator & Divider")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChangelogCustomizeTemplateDialog(
    availableTemplates: List<ChangelogDesignTemplate>,
    selectedTemplateId: String,
    customizationsByTemplateId: Map<String, ChangelogVisualStyle>,
    sampleDocument: ChangelogDocument,
    templateConfig: ChangelogTemplateConfig,
    mode: ChangelogMode,
    separateSection: ChangelogSeparateSection,
    onSelectTemplate: (String) -> Unit,
    onSaveChanges: (templateId: String, style: ChangelogVisualStyle) -> Unit,
    onApplyChanges: (templateId: String, style: ChangelogVisualStyle) -> Unit,
    onResetToDefault: (templateId: String) -> ChangelogVisualStyle,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ScreenThemeScope(AppScreenTarget.DIALOGS) {
            val theme = LocalMetaTheme.current
            val activeTpl = availableTemplates.firstOrNull { it.id == selectedTemplateId } ?: availableTemplates.first()

            // Local unsaved draft strictly for the currently selected template
            var draft by remember(selectedTemplateId, customizationsByTemplateId[selectedTemplateId]) {
                mutableStateOf(customizationsByTemplateId[selectedTemplateId] ?: activeTpl.defaultStyle)
            }
            var activeGroup by remember(selectedTemplateId) {
                mutableStateOf(activeTpl.supportedOptions.firstOrNull() ?: ChangelogCustomizationGroup.TYPOGRAPHY)
            }
            var showFullLivePreview by remember { mutableStateOf(false) }
            var previewPageIdx by remember { mutableIntStateOf(0) }
            var pickingColorField by remember { mutableStateOf<ColorTargetField?>(null) }

            val livePagedDoc = remember(sampleDocument, templateConfig, activeTpl, draft, mode, separateSection) {
                ChangelogPdfEngine.buildPagedDocument(
                    doc = sampleDocument,
                    templateConfig = templateConfig,
                    designTemplate = activeTpl,
                    style = draft,
                    mode = mode,
                    separateSection = separateSection
                )
            }
            val safePageIdx = previewPageIdx.coerceIn(0, (livePagedDoc.pages.size - 1).coerceAtLeast(0))

            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("changelog_customize_template_dialog"),
                color = theme.background
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(theme.cardContainerColor())
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onDismiss, modifier = Modifier.testTag("customize_cancel_icon")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close customizer", tint = theme.textPrimary)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Customize Template",
                                color = theme.textPrimary,
                                fontFamily = theme.fontHeading,
                                fontSize = theme.scaledSp(15.5f),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${activeTpl.name} • Independent saved settings",
                                color = theme.textSecondary,
                                fontSize = theme.scaledSp(11f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(
                            onClick = { showFullLivePreview = !showFullLivePreview },
                            modifier = Modifier.testTag("customize_live_preview_toggle")
                        ) {
                            Icon(Icons.Default.Preview, contentDescription = null, tint = theme.accent, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (showFullLivePreview) "Controls" else "Live Preview",
                                color = theme.accent,
                                fontSize = theme.scaledSp(11.5f),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    HorizontalDivider(color = theme.divider)

                    // Template Switcher Bar (each restores its own saved customization!)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(theme.cardContainerColor())
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Template:", color = theme.textTertiary, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.SemiBold)
                        availableTemplates.forEach { tpl ->
                            val sel = tpl.id == selectedTemplateId
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .heightIn(min = 38.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (sel) theme.accentContainer else theme.inputBackground)
                                    .border(1.dp, if (sel) theme.accent else theme.border, RoundedCornerShape(8.dp))
                                    .clickable {
                                        previewPageIdx = 0
                                        onSelectTemplate(tpl.id)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                    .testTag("customize_switch_tpl_${tpl.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = tpl.shortLabel,
                                    color = if (sel) theme.accent else theme.textSecondary,
                                    fontSize = theme.scaledSp(11.5f),
                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = theme.divider)

                    // Main Body (either Full Page-by-Page Live Preview OR Controls + Compact Live Preview)
                    if (showFullLivePreview) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState())
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            PageNavRow(
                                currentIndex = safePageIdx,
                                totalPages = livePagedDoc.pages.size,
                                onPrev = { previewPageIdx = (safePageIdx - 1).coerceAtLeast(0) },
                                onNext = { previewPageIdx = (safePageIdx + 1).coerceAtMost(livePagedDoc.pages.lastIndex) }
                            )
                            livePagedDoc.pages.getOrNull(safePageIdx)?.let { pg ->
                                ChangelogRenderedPageSheet(
                                    page = pg,
                                    totalPages = livePagedDoc.pages.size,
                                    style = draft,
                                    versionFallback = sampleDocument.version,
                                    enforceAspectRatio = true
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState())
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Group Tabs
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                activeTpl.supportedOptions.forEach { group ->
                                    val sel = group == activeGroup
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .heightIn(min = 38.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (sel) theme.accentContainer else theme.cardContainerColor())
                                            .border(1.dp, if (sel) theme.accent else theme.border, RoundedCornerShape(8.dp))
                                            .clickable { activeGroup = group }
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                            .testTag("customize_tab_${group.name.lowercase()}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = group.label,
                                            color = if (sel) theme.accent else theme.textSecondary,
                                            fontSize = theme.scaledSp(11.5f),
                                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                }
                            }

                            // Active Inline Live Mini Preview
                            livePagedDoc.pages.firstOrNull()?.let { pg ->
                                ChangelogRenderedPageSheet(
                                    page = pg.copy(blocks = pg.blocks.take(5)),
                                    totalPages = livePagedDoc.pages.size,
                                    style = draft,
                                    versionFallback = sampleDocument.version,
                                    enforceAspectRatio = false
                                )
                            }

                            // Group Controls
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(theme.cardRadius))
                                    .background(theme.cardContainerColor())
                                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                when (activeGroup) {
                                    ChangelogCustomizationGroup.TYPOGRAPHY -> {
                                        LabeledSlider("Category Heading Size", draft.categoryFontSizeSp, 9f..24f, "sp") {
                                            draft = draft.copy(categoryFontSizeSp = it)
                                        }
                                        LabeledSlider("Flag & Sub-Flag Size", draft.entryFontSizeSp, 7.5f..18f, "sp") {
                                            draft = draft.copy(entryFontSizeSp = it)
                                        }
                                        LabeledSlider("Heading Weight", draft.headingFontWeight.toFloat(), 400f..800f, "", stepValue = 100f) {
                                            draft = draft.copy(headingFontWeight = (it.toInt() / 100) * 100)
                                        }
                                        LabeledSlider("Flag & Sub-Flag Weight", draft.entryFontWeight.toFloat(), 400f..700f, "", stepValue = 100f) {
                                            draft = draft.copy(entryFontWeight = (it.toInt() / 100) * 100)
                                        }
                                        LabeledSlider("Line Height", draft.lineHeightMultiplier, 1.05f..2.1f, "×") {
                                            draft = draft.copy(lineHeightMultiplier = it)
                                        }
                                        ChipChoiceRow(
                                            title = "Font Family",
                                            items = ChangelogFontFamilyOption.entries.toList(),
                                            selected = draft.fontFamily,
                                            labelOf = { it.label },
                                            onSelect = { draft = draft.copy(fontFamily = it) }
                                        )
                                        ChipChoiceRow(
                                            title = "Text Alignment",
                                            items = ChangelogTextAlign.entries.toList(),
                                            selected = draft.textAlign,
                                            labelOf = { it.label },
                                            onSelect = { draft = draft.copy(textAlign = it) }
                                        )
                                        SwitchRow("Uppercase Category Headings", draft.uppercaseCategoryHeadings) {
                                            draft = draft.copy(uppercaseCategoryHeadings = it)
                                        }
                                        SwitchRow("Separate Lines for ID / Index / Status", draft.showSeparateMetadataLines) {
                                            draft = draft.copy(showSeparateMetadataLines = it)
                                        }
                                    }

                                    ChangelogCustomizationGroup.COLORS -> {
                                        ColorTargetField.entries.forEach { field ->
                                            val argb = getColorForField(draft, field)
                                            ColorOptionRow(
                                                label = field.label,
                                                argb = argb,
                                                onClick = { pickingColorField = field }
                                            )
                                        }
                                    }

                                    ChangelogCustomizationGroup.LAYOUT -> {
                                        ChipChoiceRow(
                                            title = "Page Size",
                                            items = ChangelogPageSize.entries.toList(),
                                            selected = draft.pageSize,
                                            labelOf = { it.label },
                                            onSelect = { draft = draft.copy(pageSize = it) }
                                        )
                                        LabeledSlider("Page Margins", draft.pageMarginPt, 18f..64f, "pt") {
                                            draft = draft.copy(pageMarginPt = it)
                                        }
                                        LabeledSlider("Category Spacing", draft.categorySpacingPt, 4f..32f, "pt") {
                                            draft = draft.copy(categorySpacingPt = it)
                                        }
                                        LabeledSlider("Entry Spacing", draft.entrySpacingPt, 1f..18f, "pt") {
                                            draft = draft.copy(entrySpacingPt = it)
                                        }
                                        LabeledSlider("Line Spacing", draft.lineSpacingPt, 0f..10f, "pt") {
                                            draft = draft.copy(lineSpacingPt = it)
                                        }
                                        LabeledSlider("Header Spacing", draft.headerSpacingPt, 4f..32f, "pt") {
                                            draft = draft.copy(headerSpacingPt = it)
                                        }
                                        LabeledSlider("Footer Spacing", draft.footerSpacingPt, 4f..32f, "pt") {
                                            draft = draft.copy(footerSpacingPt = it)
                                        }
                                        ChipChoiceRow(
                                            title = "Separator Style",
                                            items = ChangelogSeparatorStyle.entries.toList(),
                                            selected = draft.separatorStyle,
                                            labelOf = { it.label },
                                            onSelect = { draft = draft.copy(separatorStyle = it) }
                                        )
                                        ChipChoiceRow(
                                            title = "Content Alignment",
                                            items = ChangelogTextAlign.entries.toList(),
                                            selected = draft.contentAlignment,
                                            labelOf = { it.label },
                                            onSelect = { draft = draft.copy(contentAlignment = it) }
                                        )
                                    }

                                    ChangelogCustomizationGroup.HEADER_FOOTER -> {
                                        SwitchRow("Show Header", draft.showHeader) { draft = draft.copy(showHeader = it) }
                                        SwitchRow("Show Subtitle", draft.showSubtitle) { draft = draft.copy(showSubtitle = it) }
                                        SwitchRow("Show Version Info", draft.showVersions) { draft = draft.copy(showVersions = it) }
                                        SwitchRow("Show Publisher Name", draft.showPublisher) { draft = draft.copy(showPublisher = it) }
                                        SwitchRow("Show Footer", draft.showFooter) { draft = draft.copy(showFooter = it) }
                                        SwitchRow("Show Page Numbering", draft.showPageNumbering) { draft = draft.copy(showPageNumbering = it) }

                                        OutlinedTextField(
                                            value = draft.changelogTitle,
                                            onValueChange = { draft = draft.copy(changelogTitle = it) },
                                            label = { Text("Changelog Title (Optional)", fontSize = theme.scaledSp(11f)) },
                                            singleLine = true,
                                            colors = theme.outlinedFieldColors(theme.inputBackground),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        OutlinedTextField(
                                            value = draft.releaseNotesSubtitle,
                                            onValueChange = { draft = draft.copy(releaseNotesSubtitle = it) },
                                            label = { Text("Release Notes Subtitle", fontSize = theme.scaledSp(11f)) },
                                            singleLine = true,
                                            colors = theme.outlinedFieldColors(theme.inputBackground),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedTextField(
                                                value = draft.previousVersion,
                                                onValueChange = { draft = draft.copy(previousVersion = it) },
                                                label = { Text("Previous Version", fontSize = theme.scaledSp(11f)) },
                                                singleLine = true,
                                                colors = theme.outlinedFieldColors(theme.inputBackground),
                                                modifier = Modifier.weight(1f)
                                            )
                                            OutlinedTextField(
                                                value = draft.currentVersion,
                                                onValueChange = { draft = draft.copy(currentVersion = it) },
                                                label = { Text("Current Version", fontSize = theme.scaledSp(11f)) },
                                                singleLine = true,
                                                colors = theme.outlinedFieldColors(theme.inputBackground),
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        OutlinedTextField(
                                            value = draft.publisherName,
                                            onValueChange = { draft = draft.copy(publisherName = it) },
                                            label = { Text("Publisher Name", fontSize = theme.scaledSp(11f)) },
                                            singleLine = true,
                                            colors = theme.outlinedFieldColors(theme.inputBackground),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        OutlinedTextField(
                                            value = draft.footerText,
                                            onValueChange = { draft = draft.copy(footerText = it) },
                                            label = { Text("Footer Text", fontSize = theme.scaledSp(11f)) },
                                            singleLine = true,
                                            colors = theme.outlinedFieldColors(theme.inputBackground),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = theme.divider)

                    // Footer Action Bar: Reset to Default | Cancel | Save Changes | Apply Changes
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(theme.cardContainerColor())
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TextButton(
                            onClick = {
                                draft = onResetToDefault(selectedTemplateId)
                            },
                            modifier = Modifier.testTag("customize_reset_default_button")
                        ) {
                            Icon(Icons.Default.RestartAlt, contentDescription = null, tint = theme.warningColor, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reset to Default", color = theme.warningColor, fontSize = theme.scaledSp(11.5f))
                        }
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("customize_cancel_button")
                        ) {
                            Text("Cancel", color = theme.textSecondary, fontSize = theme.scaledSp(11.5f))
                        }
                        OutlinedButton(
                            onClick = { onSaveChanges(selectedTemplateId, draft) },
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .testTag("customize_save_changes_button")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, tint = theme.accent, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Save Changes", color = theme.accent, fontSize = theme.scaledSp(11.5f), fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = { onApplyChanges(selectedTemplateId, draft) },
                            colors = theme.primaryButtonColors(),
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .testTag("customize_apply_changes_button")
                        ) {
                            Text("Apply Changes", fontSize = theme.scaledSp(11.5f), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Color Picker Modal
            pickingColorField?.let { field ->
                ChangelogColorPickerDialog(
                    title = "Pick ${field.label}",
                    initialColorArgb = getColorForField(draft, field),
                    onDismiss = { pickingColorField = null },
                    onColorSelected = { argb ->
                        draft = applyColorToField(draft, field, argb)
                        pickingColorField = null
                    }
                )
            }
        }
    }
}

private fun getColorForField(style: ChangelogVisualStyle, field: ColorTargetField): Long = when (field) {
    ColorTargetField.PAGE_BG -> style.pageBackgroundColor
    ColorTargetField.CAT_BG -> style.categoryBackgroundColor
    ColorTargetField.CAT_TEXT -> style.categoryTextColor
    ColorTargetField.ENTRY_TEXT -> style.entryTextColor
    ColorTargetField.GENERAL_TEXT -> style.generalTextColor
    ColorTargetField.NEW_IND -> style.newIndicatorColor
    ColorTargetField.UPD_IND -> style.updatedIndicatorColor
    ColorTargetField.REM_IND -> style.removedIndicatorColor
    ColorTargetField.SEPARATOR -> style.separatorColor
}

private fun applyColorToField(style: ChangelogVisualStyle, field: ColorTargetField, argb: Long): ChangelogVisualStyle = when (field) {
    ColorTargetField.PAGE_BG -> style.copy(pageBackgroundColor = argb)
    ColorTargetField.CAT_BG -> style.copy(categoryBackgroundColor = argb)
    ColorTargetField.CAT_TEXT -> style.copy(categoryTextColor = argb)
    ColorTargetField.ENTRY_TEXT -> style.copy(entryTextColor = argb)
    ColorTargetField.GENERAL_TEXT -> style.copy(generalTextColor = argb)
    ColorTargetField.NEW_IND -> style.copy(newIndicatorColor = argb)
    ColorTargetField.UPD_IND -> style.copy(updatedIndicatorColor = argb)
    ColorTargetField.REM_IND -> style.copy(removedIndicatorColor = argb)
    ColorTargetField.SEPARATOR -> style.copy(separatorColor = argb)
}

@Composable
private fun ColorOptionRow(
    label: String,
    argb: Long,
    onClick: () -> Unit
) {
    val theme = LocalMetaTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .background(theme.inputBackground)
            .border(1.dp, theme.border, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = theme.textPrimary, fontSize = theme.scaledSp(12f), modifier = Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = if ((argb ushr 24) == 0L) "Transparent" else String.format(Locale.US, "#%06X", (argb and 0xFFFFFFL).toInt()),
                color = theme.textSecondary,
                fontFamily = FontFamily.Monospace,
                fontSize = theme.scaledSp(11f)
            )
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color(argb))
                    .border(1.dp, theme.border, CircleShape)
            )
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    unit: String,
    stepValue: Float = 0f,
    onChange: (Float) -> Unit
) {
    val theme = LocalMetaTheme.current
    val steps = if (stepValue > 0f) (((range.endInclusive - range.start) / stepValue).toInt() - 1).coerceAtLeast(0) else 0
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = theme.textPrimary, fontSize = theme.scaledSp(11.5f))
            val formatted = if (stepValue >= 1f) "${value.toInt()}$unit" else String.format(Locale.US, "%.1f%s", value, unit)
            Text(formatted, color = theme.accent, fontFamily = FontFamily.Monospace, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            steps = steps,
            colors = SliderDefaults.colors(thumbColor = theme.accent, activeTrackColor = theme.accent)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> ChipChoiceRow(
    title: String,
    items: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit
) {
    val theme = LocalMetaTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, color = theme.textSecondary, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items.forEach { item ->
                val isSel = item == selected
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 36.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isSel) theme.accentContainer else theme.inputBackground)
                        .border(1.dp, if (isSel) theme.accent else theme.border, RoundedCornerShape(6.dp))
                        .clickable { onSelect(item) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = labelOf(item),
                        color = if (isSel) theme.accent else theme.textSecondary,
                        fontSize = theme.scaledSp(11f),
                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

@Composable
private fun SwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val theme = LocalMetaTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = theme.textPrimary, fontSize = theme.scaledSp(12f), modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
internal fun PageNavRow(
    currentIndex: Int,
    totalPages: Int,
    onPrev: () -> Unit,
    onNext: () -> Unit
) {
    val theme = LocalMetaTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(theme.cardContainerColor())
            .border(1.dp, theme.border, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrev, enabled = currentIndex > 0, modifier = Modifier.testTag("page_nav_prev")) {
            Icon(
                Icons.Default.NavigateBefore,
                contentDescription = "Previous page",
                tint = if (currentIndex > 0) theme.accent else theme.textTertiary
            )
        }
        Text(
            text = "Page ${currentIndex + 1} of ${totalPages.coerceAtLeast(1)}",
            color = theme.textPrimary,
            fontFamily = FontFamily.Monospace,
            fontSize = theme.scaledSp(12f),
            fontWeight = FontWeight.Bold
        )
        IconButton(
            onClick = onNext,
            enabled = currentIndex < totalPages - 1,
            modifier = Modifier.testTag("page_nav_next")
        ) {
            Icon(
                Icons.Default.NavigateNext,
                contentDescription = "Next page",
                tint = if (currentIndex < totalPages - 1) theme.accent else theme.textTertiary
            )
        }
    }
}
