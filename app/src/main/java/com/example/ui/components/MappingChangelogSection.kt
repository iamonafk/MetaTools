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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import com.example.model.AmbiguousResolutionAction
import com.example.model.ChangelogCompareResult
import com.example.model.ChangelogDocument
import com.example.model.ChangelogExportFormat
import com.example.model.ChangelogExportType
import com.example.model.ChangelogSectionType
import com.example.model.ChangelogTemplateConfig
import com.example.model.ComparisonReport
import com.example.model.ExportCenterCardData
import com.example.model.ExportCenterHistoryRecord
import com.example.model.SavedChangelogRecord
import com.example.ui.theme.LocalMetaTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MappingChangelogSection(
    document: ChangelogDocument?,
    rawText: String,
    applicationInput: String,
    versionInput: String,
    activeTemplate: ChangelogTemplateConfig,
    availableTemplates: List<ChangelogTemplateConfig>,
    canUndo: Boolean,
    canRedo: Boolean,
    savedChangelogs: List<SavedChangelogRecord>,
    changelogCompareResult: ChangelogCompareResult?,
    onApplicationChange: (String) -> Unit,
    onVersionChange: (String) -> Unit,
    onSelectTemplate: (String) -> Unit,
    onSaveTemplate: (ChangelogTemplateConfig) -> Unit,
    onDeleteTemplate: (String) -> Unit,
    onRestoreDefaultTemplates: () -> Unit,
    onEditRawText: (String) -> Unit,
    onUpdateCustomSection: (String, String) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onRegenerate: () -> Unit,
    onCopyComplete: () -> Unit,
    onCopySection: (ChangelogSectionType) -> Unit,
    onShareText: () -> Unit,
    onShareFile: (ChangelogExportFormat) -> Unit,
    onSaveExportViaSaf: (ChangelogExportFormat) -> Unit,
    onSaveToLibrary: (String) -> Unit,
    onLoadSavedChangelog: (SavedChangelogRecord) -> Unit,
    onRenameSavedChangelog: (String, String) -> Unit,
    onDuplicateSavedChangelog: (String) -> Unit,
    onToggleFavoriteSavedChangelog: (String) -> Unit,
    onTogglePinSavedChangelog: (String) -> Unit,
    onDeleteSavedChangelog: (String) -> Unit,
    onCompareSavedChangelogs: (SavedChangelogRecord, SavedChangelogRecord) -> Unit,
    onClearChangelogCompare: () -> Unit,
    onMultiExportSavedChangelogs: (List<SavedChangelogRecord>, ChangelogExportFormat) -> Unit,
    report: ComparisonReport? = null,
    exportCenterCards: Map<ChangelogExportType, ExportCenterCardData> = emptyMap(),
    recentVersions: List<String> = emptyList(),
    ambiguousResolutions: Map<String, AmbiguousResolutionAction> = emptyMap(),
    overriddenSplitReliableKeys: Set<String> = emptySet(),
    exportCenterHistory: List<ExportCenterHistoryRecord> = emptyList(),
    exportCenterCompareResult: ChangelogCompareResult? = null,
    exportCenterCallbacks: ExportCenterUiCallbacks = ExportCenterUiCallbacks()
) {
    val theme = LocalMetaTheme.current
    var editorMode by remember { mutableStateOf(false) }
    var showTemplateDialog by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showCustomSectionBox by remember { mutableStateOf(false) }
    var shareFileMenuExpanded by remember { mutableStateOf(false) }
    var safSaveMenuExpanded by remember { mutableStateOf(false) }

    var customTitleDraft by remember(document?.customSectionTitle) {
        mutableStateOf(document?.customSectionTitle.orEmpty())
    }
    var customBodyDraft by remember(document?.customSectionBody) {
        mutableStateOf(document?.customSectionBody.orEmpty())
    }

    if (document == null) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(theme.cardRadius))
                .background(theme.cardContainerColor())
                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Run a mapping comparison to generate a Smart Changelog.",
                color = theme.textSecondary,
                fontSize = theme.scaledSp(12.5f)
            )
        }
        return
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Metadata Header (Application + Optional Version) & Template Strip
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(theme.cardRadius))
                .background(theme.cardContainerColor())
                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SMART CHANGELOG GENERATOR",
                    color = theme.accent,
                    fontFamily = theme.fontHeading,
                    fontSize = theme.scaledSp(11.5f),
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (document.isManuallyEdited) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(theme.warningContainer)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "EDITED",
                                color = theme.warningColor,
                                fontSize = theme.scaledSp(10f),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    IconButton(
                        onClick = { showTemplateDialog = true },
                        modifier = Modifier.testTag("button_changelog_template_settings")
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = "Customize changelog template", tint = theme.accent, modifier = Modifier.size(18.dp))
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = applicationInput,
                    onValueChange = onApplicationChange,
                    label = { Text("Application", fontSize = theme.scaledSp(11f)) },
                    placeholder = { Text("Instagram", fontSize = theme.scaledSp(12f)) },
                    singleLine = true,
                    colors = theme.outlinedFieldColors(theme.inputBackground),
                    shape = RoundedCornerShape(theme.searchRadius),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_changelog_application")
                )
                OutlinedTextField(
                    value = versionInput,
                    onValueChange = onVersionChange,
                    label = { Text("Version (Optional)", fontSize = theme.scaledSp(11f)) },
                    placeholder = { Text("e.g. 460.0.0.0.13", fontSize = theme.scaledSp(12f)) },
                    singleLine = true,
                    colors = theme.outlinedFieldColors(theme.inputBackground),
                    shape = RoundedCornerShape(theme.searchRadius),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_changelog_version")
                )
            }

            // Template selector chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Template:",
                    color = theme.textTertiary,
                    fontSize = theme.scaledSp(11f),
                    fontWeight = FontWeight.SemiBold
                )
                availableTemplates.forEach { tpl ->
                    val sel = tpl.id == activeTemplate.id
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (sel) theme.accentContainer else theme.inputBackground)
                            .border(1.dp, if (sel) theme.accent else theme.border, RoundedCornerShape(6.dp))
                            .clickable { onSelectTemplate(tpl.id) }
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                            .testTag("changelog_template_${tpl.id}")
                    ) {
                        Text(
                            text = tpl.name,
                            color = if (sel) theme.accent else theme.textSecondary,
                            fontSize = theme.scaledSp(11f),
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }

            // Preview vs Raw Editor Switch + Undo/Redo/Regenerate + Custom Section
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ModePill(
                        label = "Formatted",
                        icon = Icons.Default.Preview,
                        selected = !editorMode,
                        onClick = { editorMode = false },
                        testTag = "changelog_mode_formatted"
                    )
                    ModePill(
                        label = "Raw Editor",
                        icon = Icons.Default.Edit,
                        selected = editorMode,
                        onClick = { editorMode = true },
                        testTag = "changelog_mode_editor"
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onUndo, enabled = canUndo, modifier = Modifier.testTag("button_changelog_undo")) {
                        Icon(
                            Icons.AutoMirrored.Filled.Undo,
                            contentDescription = "Undo changelog edit",
                            tint = if (canUndo) theme.textPrimary else theme.textTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onRedo, enabled = canRedo, modifier = Modifier.testTag("button_changelog_redo")) {
                        Icon(
                            Icons.AutoMirrored.Filled.Redo,
                            contentDescription = "Redo changelog edit",
                            tint = if (canRedo) theme.textPrimary else theme.textTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onRegenerate, modifier = Modifier.testTag("button_changelog_regenerate")) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = "Regenerate auto changelog",
                            tint = theme.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Custom section editor quick expander
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { showCustomSectionBox = !showCustomSectionBox }) {
                    Icon(Icons.Default.Code, contentDescription = null, tint = theme.infoColor, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (showCustomSectionBox) "Hide Custom Notes Section" else "+ Add / Edit Custom Section",
                        color = theme.infoColor,
                        fontSize = theme.scaledSp(11.5f)
                    )
                }
            }

            if (showCustomSectionBox) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = customTitleDraft,
                        onValueChange = { customTitleDraft = it },
                        label = { Text("Custom Section Heading", fontSize = theme.scaledSp(11f)) },
                        singleLine = true,
                        colors = theme.outlinedFieldColors(theme.inputBackground),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = customBodyDraft,
                        onValueChange = { customBodyDraft = it },
                        label = { Text("Custom Section Content", fontSize = theme.scaledSp(11f)) },
                        minLines = 2,
                        maxLines = 5,
                        colors = theme.outlinedFieldColors(theme.inputBackground),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onUpdateCustomSection(customTitleDraft, customBodyDraft) },
                        colors = theme.primaryButtonColors(),
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Apply Custom Section", fontSize = theme.scaledSp(11.5f), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Dedicated Changelog Export Center (4 Independent Export Cards)
        if (report != null && exportCenterCards.isNotEmpty()) {
            ChangelogExportCenterSection(
                report = report,
                cards = exportCenterCards,
                versionInput = versionInput,
                recentVersions = recentVersions,
                ambiguousResolutions = ambiguousResolutions,
                overriddenSplitReliableKeys = overriddenSplitReliableKeys,
                exportHistory = exportCenterHistory,
                historyCompareResult = exportCenterCompareResult,
                callbacks = exportCenterCallbacks
            )
        }

        // 2. Action Bar: Copy All, Share Text, Share File (TXT/JSON/HTML), Save SAF, Save to Library
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ActionPill(
                label = "Copy All",
                icon = Icons.Default.ContentCopy,
                accent = theme.accent,
                onClick = onCopyComplete,
                testTag = "button_copy_complete_changelog"
            )
            ActionPill(
                label = "Share Text",
                icon = Icons.Default.Share,
                accent = theme.infoColor,
                onClick = onShareText,
                testTag = "button_share_changelog_text"
            )
            Box {
                ActionPill(
                    label = "Share File",
                    icon = Icons.Default.Share,
                    accent = theme.successColor,
                    onClick = { shareFileMenuExpanded = true },
                    testTag = "button_share_changelog_file"
                )
                DropdownMenu(
                    expanded = shareFileMenuExpanded,
                    onDismissRequest = { shareFileMenuExpanded = false },
                    modifier = Modifier
                        .background(theme.dialog)
                        .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                ) {
                    ChangelogExportFormat.entries.forEach { fmt ->
                        DropdownMenuItem(
                            text = { Text("Share as .${fmt.extension} (${fmt.label})", color = theme.textPrimary, fontSize = theme.scaledSp(12f)) },
                            onClick = {
                                shareFileMenuExpanded = false
                                onShareFile(fmt)
                            }
                        )
                    }
                }
            }
            Box {
                ActionPill(
                    label = "Export File",
                    icon = Icons.Default.Download,
                    accent = theme.warningColor,
                    onClick = { safSaveMenuExpanded = true },
                    testTag = "button_export_changelog_file"
                )
                DropdownMenu(
                    expanded = safSaveMenuExpanded,
                    onDismissRequest = { safSaveMenuExpanded = false },
                    modifier = Modifier
                        .background(theme.dialog)
                        .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                ) {
                    ChangelogExportFormat.entries.forEach { fmt ->
                        DropdownMenuItem(
                            text = { Text("Save .${fmt.extension} (${fmt.label})", color = theme.textPrimary, fontSize = theme.scaledSp(12f)) },
                            onClick = {
                                safSaveMenuExpanded = false
                                onSaveExportViaSaf(fmt)
                            }
                        )
                    }
                }
            }
            ActionPill(
                label = "Save to Library",
                icon = Icons.Default.BookmarkAdd,
                accent = theme.textPrimary,
                onClick = { showSaveDialog = true },
                testTag = "button_save_changelog_library"
            )
        }

        // 3. Body: Either Live Raw Text Editor OR Structured 6-Section Formatted View
        if (editorMode) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(theme.cardRadius))
                    .background(theme.cardContainerColor())
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "LIVE CHANGELOG EDITOR",
                        color = theme.textSecondary,
                        fontSize = theme.scaledSp(11f),
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${rawText.length} chars",
                        color = theme.textTertiary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = theme.scaledSp(10.5f)
                    )
                }
                OutlinedTextField(
                    value = rawText,
                    onValueChange = onEditRawText,
                    minLines = 12,
                    maxLines = 28,
                    colors = theme.outlinedFieldColors(theme.inputBackground),
                    textStyle = androidx.compose.ui.text.TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = theme.scaledSp(12f),
                        color = theme.textPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_changelog_raw_editor")
                )
            }
        } else {
            StructuredChangelogPreview(
                document = document,
                template = activeTemplate,
                onCopySection = onCopySection
            )
        }

        // 4. Saved Changelogs Library & Comparison
        SavedChangelogsManagerCard(
            savedChangelogs = savedChangelogs,
            compareResult = changelogCompareResult,
            onLoad = onLoadSavedChangelog,
            onRename = onRenameSavedChangelog,
            onDuplicate = onDuplicateSavedChangelog,
            onToggleFavorite = onToggleFavoriteSavedChangelog,
            onTogglePin = onTogglePinSavedChangelog,
            onDelete = onDeleteSavedChangelog,
            onCompareTwo = onCompareSavedChangelogs,
            onClearCompare = onClearChangelogCompare,
            onMultiExport = onMultiExportSavedChangelogs,
            onLoadRevisionText = onEditRawText
        )
    }

    if (showTemplateDialog) {
        ChangelogTemplateEditorDialog(
            initialTemplate = activeTemplate,
            onDismiss = { showTemplateDialog = false },
            onSaveTemplate = onSaveTemplate,
            onDeleteTemplate = onDeleteTemplate,
            onRestoreDefaults = onRestoreDefaultTemplates
        )
    }

    if (showSaveDialog) {
        val defTitle = buildString {
            append(document.application)
            if (document.version.isNotBlank()) append(" ${document.version}")
            append(" Changelog")
        }
        SaveChangelogTitleDialog(
            defaultTitle = defTitle,
            onDismiss = { showSaveDialog = false },
            onSave = onSaveToLibrary
        )
    }
}

@Composable
private fun StructuredChangelogPreview(
    document: ChangelogDocument,
    template: ChangelogTemplateConfig,
    onCopySection: (ChangelogSectionType) -> Unit
) {
    val theme = LocalMetaTheme.current
    var whatsNewCatLimit by remember(document) { mutableIntStateOf(12) }
    var updatedCatLimit by remember(document) { mutableIntStateOf(12) }
    var removedCatLimit by remember(document) { mutableIntStateOf(12) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Section 1 & 2: Application & Version Header
        if (template.showApplication || (template.showVersion && document.version.isNotBlank())) {
            ChangelogCardShell(
                title = "Header",
                accent = theme.accent,
                onCopy = { onCopySection(ChangelogSectionType.HEADER) }
            ) {
                if (template.showApplication) {
                    Text(
                        text = "${template.applicationLabel}: ${document.application}",
                        color = theme.textPrimary,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(13.5f),
                        fontWeight = FontWeight.Bold
                    )
                }
                if (template.showVersion && document.version.isNotBlank()) {
                    Text(
                        text = "${template.versionLabel}: ${document.version}",
                        color = theme.textSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = theme.scaledSp(12f)
                    )
                }
            }
        }

        // Section 3: What's New (ONLY new Universal Flags)
        if (template.showWhatsNew && (!template.hideEmptySections || document.whatsNewByCategory.isNotEmpty())) {
            ChangelogCardShell(
                title = "${template.whatsNewTitle} (${document.summary.newFlagsCount})",
                accent = theme.successColor,
                onCopy = { onCopySection(ChangelogSectionType.WHATS_NEW) }
            ) {
                if (document.whatsNewByCategory.isEmpty()) {
                    Text("- None", color = theme.textTertiary, fontSize = theme.scaledSp(12f))
                } else {
                    val cats = document.whatsNewByCategory.entries.toList()
                    cats.take(whatsNewCatLimit).forEach { (cat, list) ->
                        Text(
                            text = "$cat:- (${list.size})",
                            color = theme.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = theme.scaledSp(12.5f)
                        )
                        list.take(40).forEach { entry ->
                            val line = if (template.includeStableIds && entry.code.isNotBlank()) {
                                "- ${entry.name} (${entry.code})"
                            } else {
                                "- ${entry.name}"
                            }
                            Text(
                                text = line,
                                color = theme.successColor,
                                fontFamily = FontFamily.Monospace,
                                fontSize = theme.scaledSp(11.5f)
                            )
                        }
                        if (list.size > 40) {
                            Text(
                                text = "  ... +${list.size - 40} more in export/editor",
                                color = theme.textTertiary,
                                fontSize = theme.scaledSp(10.5f)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                    if (cats.size > whatsNewCatLimit) {
                        OutlinedButton(
                            onClick = { whatsNewCatLimit += 15 },
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Show more categories (${cats.size - whatsNewCatLimit} left)", color = theme.accent, fontSize = theme.scaledSp(11.5f))
                        }
                    }
                }
            }
        }

        // Section 4: Updated Flags (ONLY existing parents with sub-flag deltas / code change)
        if (template.showUpdatedFlags && (!template.hideEmptySections || document.updatedFlagsByCategory.isNotEmpty())) {
            ChangelogCardShell(
                title = "${template.updatedFlagsTitle} (${document.summary.modifiedUniversalFlagsCount})",
                accent = theme.updatedColor,
                onCopy = { onCopySection(ChangelogSectionType.UPDATED_FLAGS) }
            ) {
                if (document.updatedFlagsByCategory.isEmpty()) {
                    Text("- None", color = theme.textTertiary, fontSize = theme.scaledSp(12f))
                } else {
                    val cats = document.updatedFlagsByCategory.entries.toList()
                    cats.take(updatedCatLimit).forEach { (cat, parents) ->
                        Text(
                            text = "$cat:- (${parents.size})",
                            color = theme.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = theme.scaledSp(12.5f)
                        )
                        parents.take(30).forEach { parent ->
                            val codeSuffix = if (template.includeUniversalCodeChangesInUpdated &&
                                parent.oldCode != null && parent.newCode != null && parent.oldCode != parent.newCode
                            ) " (${parent.oldCode} -> ${parent.newCode})" else ""
                            Text(
                                text = parent.universalFlagName + codeSuffix,
                                color = theme.textPrimary,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = theme.scaledSp(11.5f)
                            )
                            parent.addedSubFlags.forEach { s ->
                                val code = if (template.includeSubFlagCodesInUpdated && !s.newCode.isNullOrBlank()) " (${s.newCode})" else ""
                                Text(
                                    text = "- + ${s.name}$code",
                                    color = theme.successColor,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = theme.scaledSp(11f)
                                )
                            }
                            parent.removedSubFlags.forEach { s ->
                                val code = if (template.includeSubFlagCodesInUpdated && !s.oldCode.isNullOrBlank()) " (${s.oldCode})" else ""
                                Text(
                                    text = "- - ${s.name}$code",
                                    color = theme.errorColor,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = theme.scaledSp(11f)
                                )
                            }
                            parent.modifiedSubFlags.forEach { s ->
                                Text(
                                    text = "- ~ ${s.name} (${s.oldCode ?: ""} -> ${s.newCode ?: ""})",
                                    color = theme.updatedColor,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = theme.scaledSp(11f)
                                )
                            }
                        }
                        if (parents.size > 30) {
                            Text(
                                text = "  ... +${parents.size - 30} more parents in export/editor",
                                color = theme.textTertiary,
                                fontSize = theme.scaledSp(10.5f)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                    if (cats.size > updatedCatLimit) {
                        OutlinedButton(
                            onClick = { updatedCatLimit += 15 },
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Show more categories (${cats.size - updatedCatLimit} left)", color = theme.accent, fontSize = theme.scaledSp(11.5f))
                        }
                    }
                }
            }
        }

        // Section 5: Removed (ONLY completely removed Universal Flags)
        if (template.showRemoved && (!template.hideEmptySections || document.removedByCategory.isNotEmpty())) {
            ChangelogCardShell(
                title = "${template.removedTitle} (${document.summary.removedFlagsCount})",
                accent = theme.errorColor,
                onCopy = { onCopySection(ChangelogSectionType.REMOVED) }
            ) {
                if (document.removedByCategory.isEmpty()) {
                    Text("- None", color = theme.textTertiary, fontSize = theme.scaledSp(12f))
                } else {
                    val cats = document.removedByCategory.entries.toList()
                    cats.take(removedCatLimit).forEach { (cat, list) ->
                        Text(
                            text = "$cat:- (${list.size})",
                            color = theme.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = theme.scaledSp(12.5f)
                        )
                        list.take(40).forEach { entry ->
                            val line = if (template.includeStableIds && entry.code.isNotBlank()) {
                                "- ${entry.name} (${entry.code})"
                            } else {
                                "- ${entry.name}"
                            }
                            Text(
                                text = line,
                                color = theme.errorColor,
                                fontFamily = FontFamily.Monospace,
                                fontSize = theme.scaledSp(11.5f)
                            )
                        }
                        if (list.size > 40) {
                            Text(
                                text = "  ... +${list.size - 40} more in export/editor",
                                color = theme.textTertiary,
                                fontSize = theme.scaledSp(10.5f)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                    if (cats.size > removedCatLimit) {
                        OutlinedButton(
                            onClick = { removedCatLimit += 15 },
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Show more categories (${cats.size - removedCatLimit} left)", color = theme.accent, fontSize = theme.scaledSp(11.5f))
                        }
                    }
                }
            }
        }

        // Custom Section if populated
        val customTitle = document.customSectionTitle.ifBlank { template.customSectionTitle }.trim()
        val customBody = document.customSectionBody.ifBlank { template.customSectionBody }.trim()
        if (customTitle.isNotBlank() && customBody.isNotBlank()) {
            ChangelogCardShell(title = customTitle, accent = theme.infoColor, onCopy = null) {
                Text(text = customBody, color = theme.textSecondary, fontSize = theme.scaledSp(12f))
            }
        }

        // Section 6: Summary
        if (template.showSummary) {
            ChangelogCardShell(
                title = template.summaryTitle,
                accent = theme.accent,
                onCopy = { onCopySection(ChangelogSectionType.SUMMARY) }
            ) {
                Text("- ${document.summary.newFlagsCount} New Flags", color = theme.successColor, fontFamily = FontFamily.Monospace, fontSize = theme.scaledSp(12f))
                Text("- ${document.summary.newSubFlagsCount} New Sub-Flags", color = theme.successColor, fontFamily = FontFamily.Monospace, fontSize = theme.scaledSp(12f))
                Text("- ${document.summary.removedFlagsCount} Removed Flags", color = theme.errorColor, fontFamily = FontFamily.Monospace, fontSize = theme.scaledSp(12f))
                Text("- ${document.summary.removedSubFlagsCount} Removed Sub-Flags", color = theme.errorColor, fontFamily = FontFamily.Monospace, fontSize = theme.scaledSp(12f))
                if (template.showExtendedSummary) {
                    HorizontalDivider(color = theme.divider, modifier = Modifier.padding(vertical = 4.dp))
                    Text("- ${document.summary.modifiedUniversalFlagsCount} Modified Universal Flags", color = theme.updatedColor, fontFamily = FontFamily.Monospace, fontSize = theme.scaledSp(11.5f))
                    Text("- ${document.summary.modifiedSubFlagsCount} Modified Sub-Flags", color = theme.updatedColor, fontFamily = FontFamily.Monospace, fontSize = theme.scaledSp(11.5f))
                    Text("- ${document.summary.unchangedUniversalFlagsCount} Unchanged Universal Flags", color = theme.textSecondary, fontFamily = FontFamily.Monospace, fontSize = theme.scaledSp(11.5f))
                    Text("- ${document.summary.unchangedSubFlagsCount} Unchanged Sub-Flags", color = theme.textSecondary, fontFamily = FontFamily.Monospace, fontSize = theme.scaledSp(11.5f))
                }
            }
        }
    }
}

@Composable
private fun ChangelogCardShell(
    title: String,
    accent: Color,
    onCopy: (() -> Unit)?,
    content: @Composable () -> Unit
) {
    val theme = LocalMetaTheme.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(theme.cardRadius))
            .background(theme.cardContainerColor())
            .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                color = accent,
                fontFamily = theme.fontHeading,
                fontSize = theme.scaledSp(12.5f),
                fontWeight = FontWeight.Bold
            )
            if (onCopy != null) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(theme.inputBackground)
                        .border(1.dp, theme.border, RoundedCornerShape(6.dp))
                        .clickable(onClick = onCopy)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy $title", tint = theme.textSecondary, modifier = Modifier.size(12.dp))
                    Text("Copy", color = theme.textSecondary, fontSize = theme.scaledSp(10.5f), fontWeight = FontWeight.SemiBold)
                }
            }
        }
        HorizontalDivider(color = theme.divider)
        content()
    }
}

@Composable
private fun ModePill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val theme = LocalMetaTheme.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(theme.buttonRadius))
            .background(if (selected) theme.accentContainer else theme.inputBackground)
            .border(1.dp, if (selected) theme.accent else theme.border, RoundedCornerShape(theme.buttonRadius))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, contentDescription = null, tint = if (selected) theme.accent else theme.textSecondary, modifier = Modifier.size(14.dp))
        Text(
            text = label,
            color = if (selected) theme.accent else theme.textSecondary,
            fontSize = theme.scaledSp(11.5f),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun ActionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val theme = LocalMetaTheme.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(theme.buttonRadius))
            .background(theme.cardContainerColor())
            .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(theme.buttonRadius))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
        Text(text = label, color = accent, fontSize = theme.scaledSp(11.5f), fontWeight = FontWeight.SemiBold)
    }
}
