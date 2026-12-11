package com.example.ui.components.updater

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.UnfoldLess
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MetaToolsSharedUtils
import com.example.model.FontSlot
import com.example.model.IssueSeverity
import com.example.model.StudioBackupFormat
import com.example.model.StudioConflictItem
import com.example.model.StudioConflictResolutionAction
import com.example.model.StudioExportScope
import com.example.model.StudioMetadataOverride
import com.example.model.StudioPreviewFilter
import com.example.model.StudioPreviewFlagGroup
import com.example.model.StudioReportKind
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.MappingUpdaterUiState
import java.util.Locale

// -----------------------------------------------------------------------------
// Conflicts & Duplicate Resolution Tab (Category 12)
// -----------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.updaterConflictsItems(
    state: MappingUpdaterUiState,
    onSetQuery: (String) -> Unit,
    onToggleShowResolved: () -> Unit,
    onAutoSkipDuplicates: () -> Unit,
    onResolveConflict: (StudioConflictItem, StudioConflictResolutionAction) -> Unit
) {
    item(key = "conf_header") {
        val theme = LocalMetaTheme.current
        StudioCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Conflicts & Notices (${state.totalConflictsCount})", style = theme.textStyle(FontSlot.HEADING, 14f, FontWeight.Bold))
                StudioStatusPill(
                    label = "${state.liveCounts.resolvedConflictCount} resolved",
                    foreground = if (state.liveCounts.unresolvedConflictCount == 0) theme.successColor else theme.warningColor,
                    background = if (state.liveCounts.unresolvedConflictCount == 0) theme.successColor.copy(alpha = 0.14f) else theme.warningContainer
                )
            }
            OutlinedTextField(
                value = state.conflictQuery,
                onValueChange = onSetQuery,
                placeholder = { Text("Search code, flag name, conflict type…") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.conflictQuery.isNotEmpty()) {
                        IconButton(onClick = { onSetQuery("") }) {
                            Icon(Icons.Outlined.Clear, contentDescription = "Clear conflict search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(theme.searchRadius),
                colors = theme.outlinedFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StudioFilterChip("Show Resolved", state.showResolvedConflicts, onToggleShowResolved)
                StudioFilterChip("Auto-Skip Duplicates", false, onAutoSkipDuplicates, Modifier.testTag("studio_autoskip_dups_btn"))
            }
        }
    }

    if (state.visibleConflicts.isEmpty()) {
        item(key = "conf_empty") {
            val theme = LocalMetaTheme.current
            StudioCard {
                Text("No conflicts matching the current filter.", style = theme.textStyle(FontSlot.BODY, 12.5f, color = theme.textSecondary))
            }
        }
        return
    }

    items(items = state.visibleConflicts, key = { it.id }) { conflict ->
        val theme = LocalMetaTheme.current
        val currentAction = state.overlay.conflictResolutions[conflict.id] ?: StudioConflictResolutionAction.UNRESOLVED
        val sevColor = when (conflict.severity) {
            IssueSeverity.CRITICAL -> theme.errorColor
            IssueSeverity.WARNING -> theme.warningColor
            IssueSeverity.INFO -> theme.infoColor
        }
        StudioCard(
            borderColor = if (currentAction != StudioConflictResolutionAction.UNRESOLVED) theme.successColor.copy(alpha = 0.5f) else sevColor.copy(alpha = 0.45f),
            contentPadding = PaddingValues(12.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StudioStatusPill(conflict.type.label, sevColor, sevColor.copy(alpha = 0.14f))
                if (currentAction != StudioConflictResolutionAction.UNRESOLVED) {
                    StudioStatusPill(currentAction.label, theme.successColor, theme.successColor.copy(alpha = 0.14f))
                }
            }
            Text(
                text = buildString {
                    if (conflict.universalCode.isNotEmpty()) append("${conflict.universalCode}: ")
                    append(conflict.universalName)
                    conflict.subCode?.let { append("  →  sub $it") }
                },
                style = theme.textStyle(FontSlot.FLAG_NAME, 12.5f, FontWeight.SemiBold)
            )
            Text("Baseline: ${conflict.baselineDetail}", style = theme.textStyle(FontSlot.BODY, 11f, color = theme.textSecondary))
            Text("Target: ${conflict.targetDetail}", style = theme.textStyle(FontSlot.BODY, 11f, color = theme.textSecondary))
            conflict.backupDetail?.let {
                Text("Backup: $it", style = theme.textStyle(FontSlot.BODY, 11f, color = theme.warningColor))
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StudioFilterChip(
                    "Keep Existing",
                    currentAction == StudioConflictResolutionAction.KEEP_EXISTING_BACKUP,
                    { onResolveConflict(conflict, StudioConflictResolutionAction.KEEP_EXISTING_BACKUP) }
                )
                StudioFilterChip(
                    "Skip Entry",
                    currentAction == StudioConflictResolutionAction.SKIP_ENTRY,
                    { onResolveConflict(conflict, StudioConflictResolutionAction.SKIP_ENTRY) }
                )
                StudioFilterChip(
                    "Use Label Only",
                    currentAction == StudioConflictResolutionAction.USE_NEW_MAPPING_METADATA,
                    { onResolveConflict(conflict, StudioConflictResolutionAction.USE_NEW_MAPPING_METADATA) }
                )
                if (currentAction != StudioConflictResolutionAction.UNRESOLVED) {
                    TextButton(onClick = { onResolveConflict(conflict, StudioConflictResolutionAction.UNRESOLVED) }) {
                        Text("Reset", style = theme.textStyle(FontSlot.BODY, 11f, color = theme.textTertiary))
                    }
                }
            }
        }
    }
}

// -----------------------------------------------------------------------------
// Backup Preview Tab — All 12 View Modes (Category 14)
// -----------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.updaterPreviewItems(
    state: MappingUpdaterUiState,
    onSetFilter: (StudioPreviewFilter) -> Unit,
    onSetQuery: (String) -> Unit,
    onToggleGroupExpanded: (String) -> Unit,
    onExpandAll: () -> Unit,
    onCollapseAll: () -> Unit,
    onCopyGroup: (StudioPreviewFlagGroup) -> Unit,
    onCopyFullSafe: () -> Unit,
    onLoadMore: () -> Unit
) {
    if (state.backup == null) {
        item(key = "prev_empty") {
            val theme = LocalMetaTheme.current
            StudioCard {
                Text("No Backup to Preview", style = theme.textStyle(FontSlot.HEADING, 14f, FontWeight.Bold))
                Text("Import an existing backup to inspect the exact full, added, preserved, modified, enabled/disabled, or side-by-side output.", style = theme.textStyle(FontSlot.BODY, 12f, color = theme.textSecondary))
            }
        }
        return
    }

    item(key = "prev_controls") {
        val theme = LocalMetaTheme.current
        StudioCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Backup Preview (${state.previewGroupsTotal})", style = theme.textStyle(FontSlot.HEADING, 14f, FontWeight.Bold))
                StudioStatusPill(
                    "~${MetaToolsSharedUtils.formatBytes(state.liveCounts.estimatedExportBytes)}",
                    theme.infoColor,
                    theme.infoContainer
                )
            }
            OutlinedTextField(
                value = state.previewQuery,
                onValueChange = onSetQuery,
                placeholder = { Text("Search preview keys, names, or values…") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.previewQuery.isNotEmpty()) {
                        IconButton(onClick = { onSetQuery("") }) {
                            Icon(Icons.Outlined.Clear, contentDescription = "Clear preview search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(theme.searchRadius),
                colors = theme.outlinedFieldColors(),
                modifier = Modifier.fillMaxWidth().testTag("studio_preview_search_input")
            )
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StudioPreviewFilter.entries.forEach { mode ->
                    StudioFilterChip(
                        label = mode.label,
                        selected = state.previewFilter == mode,
                        onClick = { onSetFilter(mode) },
                        modifier = Modifier.testTag("studio_prev_mode_${mode.name.lowercase(Locale.ROOT)}")
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StudioSecondaryButton("Expand All", onExpandAll, icon = Icons.Outlined.UnfoldMore)
                StudioSecondaryButton("Collapse All", onCollapseAll, icon = Icons.Outlined.UnfoldLess)
                StudioSecondaryButton("Copy JSON (Safe)", onCopyFullSafe, icon = Icons.Outlined.ContentCopy, modifier = Modifier.testTag("studio_copy_preview_btn"))
            }
        }
    }

    if (state.visiblePreviewGroups.isEmpty()) {
        item(key = "prev_none") {
            val theme = LocalMetaTheme.current
            StudioCard {
                Text("No entries match preview filter '${state.previewFilter.label}'.", style = theme.textStyle(FontSlot.BODY, 12.5f, color = theme.textSecondary))
            }
        }
        return
    }

    val isSideBySide = state.previewFilter == StudioPreviewFilter.SIDE_BY_SIDE
    items(items = state.visiblePreviewGroups, key = { it.groupKey }) { group ->
        val theme = LocalMetaTheme.current
        val expanded = group.groupKey in state.expandedPreviewGroupKeys
        val badgeColor = when (group.badge) {
            "NEW" -> theme.successColor
            "UPDATED" -> theme.updatedColor
            "SKIPPED" -> theme.warningColor
            "QE" -> theme.infoColor
            else -> theme.textSecondary
        }
        StudioCard(contentPadding = PaddingValues(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().clickable { onToggleGroupExpanded(group.groupKey) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(group.rawKey, style = theme.textStyle(FontSlot.FLAG_CODE, 12f, FontWeight.Bold, color = theme.accent))
                        StudioStatusPill(group.badge, badgeColor, badgeColor.copy(alpha = 0.14f))
                        if (group.subLines.isNotEmpty()) {
                            Text("${group.subLines.size} items", style = theme.textStyle(FontSlot.BODY, 10.5f, color = theme.textTertiary))
                        }
                    }
                    Text("${group.universalName} • ${group.category}", style = theme.textStyle(FontSlot.BODY, 11f, color = theme.textSecondary), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = { onCopyGroup(group) }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy ${group.rawKey} JSON", tint = theme.iconTint, modifier = Modifier.size(17.dp))
                }
                IconButton(onClick = { onToggleGroupExpanded(group.groupKey) }, modifier = Modifier.size(36.dp)) {
                    Icon(if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = "Toggle preview group", tint = theme.iconTint)
                }
            }

            if (expanded) {
                HorizontalDivider(color = theme.divider)
                if (group.rawExtraJson != null && group.subLines.isEmpty()) {
                    Text(
                        text = group.rawExtraJson,
                        style = theme.textStyle(FontSlot.FLAG_CODE, 10.5f, color = theme.textSecondary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(theme.surface)
                            .padding(8.dp)
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        group.subLines.forEach { line ->
                            val lineColor = when (line.badge) {
                                "NEW" -> theme.successColor
                                "MODIFIED" -> theme.updatedColor
                                "UNCONFIGURED" -> theme.errorColor
                                "SKIPPED" -> theme.warningColor
                                else -> theme.textPrimary
                            }
                            if (isSideBySide) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(theme.surface)
                                        .padding(6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = line.originalFormatted ?: "(absent)",
                                        style = theme.textStyle(FontSlot.FLAG_CODE, 10.5f, color = theme.textTertiary),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = line.updatedFormatted ?: "(skipped)",
                                        style = theme.textStyle(FontSlot.FLAG_CODE, 10.5f, color = lineColor),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            } else {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(theme.surface)
                                        .padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (line.badge == "UNCONFIGURED") "\"${line.subCode}: : <REQUIRED>\"" else "\"${line.updatedFormatted ?: line.originalFormatted}\"",
                                        style = theme.textStyle(FontSlot.FLAG_CODE, 11f, color = lineColor),
                                        modifier = Modifier.weight(1f)
                                    )
                                    StudioStatusPill(line.badge, lineColor, lineColor.copy(alpha = 0.14f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.visiblePreviewGroups.size < state.previewGroupsTotal) {
        item(key = "prev_load_more") {
            StudioSecondaryButton(
                text = "Load More Groups (${state.visiblePreviewGroups.size} / ${state.previewGroupsTotal})",
                onClick = onLoadMore,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

// -----------------------------------------------------------------------------
// Export, Validation, Metadata Override & Reports Tab (Categories 13, 15, 17)
// -----------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.updaterExportItems(
    state: MappingUpdaterUiState,
    onSetFormat: (StudioBackupFormat) -> Unit,
    onSetScope: (StudioExportScope) -> Unit,
    onSetPretty: (Boolean) -> Unit,
    onSetFileName: (String) -> Unit,
    onUpdateMetadataOverride: (StudioMetadataOverride) -> Unit,
    onPrefillMetadata: () -> Unit,
    onJumpFixUnconfigured: () -> Unit,
    onExportCreateDocument: () -> Unit,
    onExportToFolderTree: () -> Unit,
    onCopyReport: (StudioReportKind, Boolean) -> Unit,
    onSaveReport: (StudioReportKind, Boolean) -> Unit,
    onShareReport: (StudioReportKind) -> Unit
) {
    // 1. Pre-Export Deep Integrity Validation
    item(key = "exp_validation") {
        val theme = LocalMetaTheme.current
        val v = state.exportValidation
        val border = when {
            v == null -> theme.border
            v.hasCriticalFailures -> theme.errorColor
            v.warningCount > 0 -> theme.warningColor.copy(alpha = 0.7f)
            else -> theme.successColor
        }
        StudioCard(borderColor = border) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    imageVector = when {
                        v?.hasCriticalFailures == true -> Icons.Outlined.ErrorOutline
                        (v?.warningCount ?: 0) > 0 -> Icons.Outlined.WarningAmber
                        else -> Icons.Outlined.CheckCircle
                    },
                    contentDescription = null,
                    tint = border
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text("Pre-Export Integrity Check", style = theme.textStyle(FontSlot.HEADING, 14f, FontWeight.Bold))
                    Text(v?.integrityStatusLabel ?: "Import a backup to run validation.", style = theme.textStyle(FontSlot.BODY, 11.5f, color = theme.textSecondary))
                }
            }
            if (v != null && state.backup != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioMetricTile("Entries", "${v.originalEntryCount}→${v.projectedEntryCount}", theme.textPrimary, Modifier.weight(1f))
                    StudioMetricTile("Sub-Flags", "${v.originalSubCount}→${v.projectedSubCount}", theme.successColor, Modifier.weight(1f))
                    StudioMetricTile("Est. Size", MetaToolsSharedUtils.formatBytes(v.estimatedBytes), theme.infoColor, Modifier.weight(1f))
                }
                Text(
                    "_qe_overrides_: ${if (v.qeOverridesPreserved) "Preserved" else "Omitted (selected-only)"} • Metadata: ${if (v.originalMetadataPreserved) "Original verbatim" else "Explicit override"}",
                    style = theme.textStyle(FontSlot.BODY, 11f, color = theme.textSecondary)
                )
                v.issues.forEach { issue ->
                    val ic = when (issue.severity) {
                        IssueSeverity.CRITICAL -> theme.errorColor
                        IssueSeverity.WARNING -> theme.warningColor
                        IssueSeverity.INFO -> theme.infoColor
                    }
                    Text(
                        text = "• [${issue.severity.label}] ${issue.message}",
                        style = theme.textStyle(FontSlot.BODY, 11.5f, color = ic)
                    )
                }
                if (state.liveCounts.unconfiguredStagedCount > 0) {
                    StudioPrimaryButton(
                        text = "Configure ${state.liveCounts.unconfiguredStagedCount} Unconfigured Value(s)",
                        onClick = onJumpFixUnconfigured,
                        modifier = Modifier.fillMaxWidth().testTag("studio_fix_unconfigured_btn")
                    )
                }
            }
        }
    }

    // 2. Output Format, Scope, Filename & Metadata Override
    item(key = "exp_options") {
        val theme = LocalMetaTheme.current
        var metaExpanded by remember { mutableStateOf(false) }
        val mo = state.overlay.metadataOverride

        StudioCard {
            Text("Export Configuration", style = theme.textStyle(FontSlot.HEADING, 14f, FontWeight.Bold))
            Text("Output Format", style = theme.textStyle(FontSlot.BODY, 11.5f, FontWeight.SemiBold, color = theme.textSecondary))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StudioBackupFormat.entries.forEach { fmt ->
                    StudioFilterChip(fmt.label, state.exportFormat == fmt, { onSetFormat(fmt) }, Modifier.testTag("studio_fmt_${fmt.name.lowercase(Locale.ROOT)}"))
                }
            }
            Text("Export Scope", style = theme.textStyle(FontSlot.BODY, 11.5f, FontWeight.SemiBold, color = theme.textSecondary))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StudioExportScope.entries.forEach { sc ->
                    StudioFilterChip(sc.label, state.exportScope == sc, { onSetScope(sc) })
                }
            }
            OutlinedTextField(
                value = state.exportFileName,
                onValueChange = onSetFileName,
                label = { Text("Suggested Filename (.${state.exportFormat.defaultExtension})") },
                singleLine = true,
                shape = RoundedCornerShape(theme.searchRadius),
                colors = theme.outlinedFieldColors(),
                modifier = Modifier.fillMaxWidth().testTag("studio_export_filename_input")
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Pretty-print JSON indentation", style = theme.textStyle(FontSlot.BODY, 12.5f))
                Switch(checked = state.prettyExport, onCheckedChange = onSetPretty, colors = theme.switchColors())
            }

            if (state.exportFormat != StudioBackupFormat.STANDARD_JSON) {
                HorizontalDivider(color = theme.divider)
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { metaExpanded = !metaExpanded }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Optional Metadata Override", style = theme.textStyle(FontSlot.BODY, 12.5f, FontWeight.SemiBold))
                        Text(
                            if (mo.useOverride) "Custom metadata enabled (blank fields stay omitted)" else "Off — original source metadata preserved verbatim",
                            style = theme.textStyle(FontSlot.BODY, 11f, color = theme.textSecondary)
                        )
                    }
                    Icon(if (metaExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = "Toggle metadata override", tint = theme.iconTint)
                }
                if (metaExpanded) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Apply override fields on export", style = theme.textStyle(FontSlot.BODY, 12f))
                        Switch(checked = mo.useOverride, onCheckedChange = { onUpdateMetadataOverride(mo.copy(useOverride = it)) }, colors = theme.switchColors())
                    }
                    TextButton(onClick = onPrefillMetadata) {
                        Text("Prefill from Source / Template", style = theme.textStyle(FontSlot.BUTTON, 11.5f, color = theme.accent))
                    }
                    OutlinedTextField(value = mo.name.orEmpty(), onValueChange = { onUpdateMetadataOverride(mo.copy(name = it.ifEmpty { null })) }, label = { Text("Name") }, singleLine = true, colors = theme.outlinedFieldColors(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = mo.author.orEmpty(), onValueChange = { onUpdateMetadataOverride(mo.copy(author = it.ifEmpty { null })) }, label = { Text("Author") }, singleLine = true, colors = theme.outlinedFieldColors(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = mo.version.orEmpty(), onValueChange = { onUpdateMetadataOverride(mo.copy(version = it.ifEmpty { null })) }, label = { Text("Version") }, singleLine = true, colors = theme.outlinedFieldColors(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = mo.releaseDate.orEmpty(), onValueChange = { onUpdateMetadataOverride(mo.copy(releaseDate = it.ifEmpty { null })) }, label = { Text("Release Date") }, singleLine = true, colors = theme.outlinedFieldColors(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = mo.changelog.orEmpty(), onValueChange = { onUpdateMetadataOverride(mo.copy(changelog = it.ifEmpty { null })) }, label = { Text("Changelog") }, maxLines = 3, colors = theme.outlinedFieldColors(), modifier = Modifier.fillMaxWidth())
                }
            }

            val canExport = state.exportValidation?.canExport == true && !state.isBusy
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StudioPrimaryButton(
                    text = "Export Updated Backup",
                    onClick = onExportCreateDocument,
                    icon = Icons.Outlined.Download,
                    enabled = canExport,
                    modifier = Modifier.testTag("studio_export_save_btn")
                )
                StudioSecondaryButton(
                    text = "Save to Folder",
                    onClick = onExportToFolderTree,
                    icon = Icons.Outlined.CreateNewFolder,
                    enabled = canExport,
                    modifier = Modifier.testTag("studio_export_folder_btn")
                )
            }
        }
    }

    // 3. Post-Export Streaming Verification Result
    state.lastVerification?.let { ver ->
        item(key = "exp_verification") {
            val theme = LocalMetaTheme.current
            val col = if (ver.success) theme.successColor else theme.errorColor
            StudioCard(borderColor = col) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(if (ver.success) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline, contentDescription = null, tint = col)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(if (ver.success) "Post-Export Verification Passed" else "Verification Issue Detected", style = theme.textStyle(FontSlot.HEADING, 13.5f, FontWeight.Bold, color = col))
                        Text(ver.fileName, style = theme.textStyle(FontSlot.FLAG_NAME, 12f))
                    }
                }
                Text(ver.summaryMessage, style = theme.textStyle(FontSlot.BODY, 11.5f, color = theme.textSecondary))
                Text(
                    "Written: ${MetaToolsSharedUtils.formatBytes(ver.bytesWritten)} • Duration: ${ver.durationMs} ms • Entries: ${ver.verifiedEntryCount}/${ver.expectedEntryCount} • Values verified: ${ver.verifiedValuesMatched}/${ver.verifiedValuesTotal}",
                    style = theme.textStyle(FontSlot.FLAG_CODE, 10.5f, color = theme.textTertiary)
                )
            }
        }
    }

    // 4. Reports Export & Share (All 7 StudioReportKind items in TXT & JSON)
    item(key = "exp_reports") {
        val theme = LocalMetaTheme.current
        var selectedKind by remember { mutableStateOf(StudioReportKind.COMPARISON_DETAILED) }
        StudioCard {
            Text("Comparison & Integrity Reports", style = theme.textStyle(FontSlot.HEADING, 14f, FontWeight.Bold))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StudioReportKind.entries.forEach { kind ->
                    StudioFilterChip(kind.label.removeSuffix(" Report"), selectedKind == kind, { selectedKind = kind })
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StudioSecondaryButton("Save TXT", { onSaveReport(selectedKind, false) }, icon = Icons.Outlined.Download)
                StudioSecondaryButton("Save JSON", { onSaveReport(selectedKind, true) }, icon = Icons.Outlined.Download)
                StudioSecondaryButton("Copy TXT", { onCopyReport(selectedKind, false) }, icon = Icons.Outlined.ContentCopy)
                StudioSecondaryButton("Copy JSON", { onCopyReport(selectedKind, true) }, icon = Icons.Outlined.ContentCopy)
                StudioSecondaryButton("Share", { onShareReport(selectedKind) }, icon = Icons.Outlined.Share)
            }
        }
    }
}
