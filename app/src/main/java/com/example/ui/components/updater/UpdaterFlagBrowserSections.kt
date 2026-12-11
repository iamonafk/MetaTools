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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FilterListOff
import androidx.compose.material.icons.outlined.LibraryAdd
import androidx.compose.material.icons.outlined.Pin
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MappingUpdaterCompareEngine.codePairKey
import com.example.model.DiffStatus
import com.example.model.FontSlot
import com.example.model.SelectionFilterMode
import com.example.model.StudioParameterRow
import com.example.model.StudioSearchFilterState
import com.example.model.StudioSubFlagDiff
import com.example.model.StudioTypedValue
import com.example.model.StudioUniversalDiff
import com.example.model.StudioValueType
import com.example.model.ValueFilterMode
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.MappingUpdaterUiState

// -----------------------------------------------------------------------------
// Universal Flags Diff Browser (Categories 3, 7, 10, 11)
// -----------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.updaterUniversalItems(
    state: MappingUpdaterUiState,
    expandedUniversalKeys: Set<String>,
    onToggleExpandUniversal: (String) -> Unit,
    onUpdateFilter: ((StudioSearchFilterState) -> StudioSearchFilterState, Boolean) -> Unit,
    onToggleFavoriteSearch: (String) -> Unit,
    onClearRecentSearches: () -> Unit,
    onOpenCategoryPicker: () -> Unit,
    onOpenRangePicker: () -> Unit,
    onToggleSelectUniversal: (String) -> Unit,
    onToggleSelectSub: (StudioSubFlagDiff) -> Unit,
    onSelectSubsOfParent: (StudioUniversalDiff, Boolean, Boolean) -> Unit,
    onSelectAllNew: () -> Unit,
    onSelectAllVisible: () -> Unit,
    onDeselectAll: () -> Unit,
    onInvertVisible: () -> Unit,
    onStageSelected: (Boolean) -> Unit,
    onStageSingleUniversal: (StudioUniversalDiff, Boolean) -> Unit,
    onStageSingleSub: (StudioSubFlagDiff) -> Unit,
    onLoadMore: () -> Unit
) {
    if (state.comparison == null) {
        item(key = "univ_empty") {
            StudioCard {
                val theme = LocalMetaTheme.current
                Text("No Comparison Yet", style = theme.textStyle(FontSlot.HEADING, 14f, FontWeight.Bold))
                Text(
                    "Import a new Instagram mapping in the Dashboard tab to automatically detect newly added, updated, removed, and code-changed universal flags.",
                    style = theme.textStyle(FontSlot.BODY, 12f, color = theme.textSecondary)
                )
            }
        }
        return
    }

    item(key = "univ_controls") {
        DiffFilterControlCard(
            testPrefix = "univ",
            filter = state.universalFilter,
            resultCount = state.filteredUniversalTotal,
            selectedCount = state.selectedUniversalKeys.size,
            hasBackup = state.backup != null,
            suggestions = state.searchSuggestions,
            recentSearches = state.recentSearches,
            favoriteSearches = state.favoriteSearches,
            onUpdateFilter = onUpdateFilter,
            onToggleFavoriteSearch = onToggleFavoriteSearch,
            onClearRecentSearches = onClearRecentSearches,
            onOpenCategoryPicker = onOpenCategoryPicker,
            onOpenRangePicker = onOpenRangePicker
        ) {
            StudioFilterChip("All New (${state.comparison.allNewUniversalKeys.size})", false, onSelectAllNew, Modifier.testTag("studio_univ_select_new_btn"))
            StudioFilterChip("All Visible", false, onSelectAllVisible, Modifier.testTag("studio_univ_select_vis_btn"))
            StudioFilterChip("Deselect", false, onDeselectAll, Modifier.testTag("studio_univ_deselect_btn"))
            StudioFilterChip("Invert", false, onInvertVisible, Modifier.testTag("studio_univ_invert_btn"))
            if (state.backup != null) {
                StudioFilterChip(
                    label = "+ Stage Selected",
                    selected = state.selectedUniversalKeys.isNotEmpty() || state.selectedSubKeys.isNotEmpty(),
                    onClick = { onStageSelected(false) },
                    modifier = Modifier.testTag("studio_stage_selected_btn")
                )
                StudioFilterChip(
                    label = "+ New Subs Only",
                    selected = false,
                    onClick = { onStageSelected(true) }
                )
            }
        }
    }

    if (state.visibleUniversalDiffs.isEmpty()) {
        item(key = "univ_no_matches") {
            val theme = LocalMetaTheme.current
            StudioCard {
                Text("No matching universal flags.", style = theme.textStyle(FontSlot.BODY, 13f, FontWeight.SemiBold))
                Text("Try clearing search keywords or expanding the status filter pills above.", style = theme.textStyle(FontSlot.BODY, 11.5f, color = theme.textSecondary))
                StudioSecondaryButton("Reset Filters", { onUpdateFilter({ StudioSearchFilterState(statusFilters = emptySet()) }, false) }, icon = Icons.Outlined.FilterListOff)
            }
        }
    } else {
        val existingBackupCodes = state.matchReport?.existingBackupUniversalCodes.orEmpty()
        val existingBackupPairs = state.matchReport?.existingBackupSubPairs.orEmpty()
        val stagedPairs = state.overlay.stagedEntries.keys
        val compact = state.universalFilter.compactCards

        items(items = state.visibleUniversalDiffs, key = { it.key }) { diff ->
            val isExpanded = diff.key in expandedUniversalKeys
            val isSelected = diff.key in state.selectedUniversalKeys
            val inBackup = diff.code in existingBackupCodes
            UniversalDiffRowCard(
                diff = diff,
                compact = compact,
                isSelected = isSelected,
                isExpanded = isExpanded,
                inBackup = inBackup,
                hasBackup = state.backup != null,
                selectedSubKeys = state.selectedSubKeys,
                existingBackupPairs = existingBackupPairs,
                stagedPairs = stagedPairs,
                onToggleSelect = { onToggleSelectUniversal(diff.key) },
                onToggleExpand = { onToggleExpandUniversal(diff.key) },
                onToggleSelectSub = onToggleSelectSub,
                onSelectSubsOfParent = onSelectSubsOfParent,
                onStageSingleUniversal = onStageSingleUniversal,
                onStageSingleSub = onStageSingleSub
            )
        }

        if (state.visibleUniversalDiffs.size < state.filteredUniversalTotal) {
            item(key = "univ_load_more") {
                StudioSecondaryButton(
                    text = "Load More (${state.visibleUniversalDiffs.size} / ${state.filteredUniversalTotal})",
                    onClick = onLoadMore,
                    modifier = Modifier.fillMaxWidth().testTag("studio_univ_load_more_btn")
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UniversalDiffRowCard(
    diff: StudioUniversalDiff,
    compact: Boolean,
    isSelected: Boolean,
    isExpanded: Boolean,
    inBackup: Boolean,
    hasBackup: Boolean,
    selectedSubKeys: Set<String>,
    existingBackupPairs: Set<String>,
    stagedPairs: Set<String>,
    onToggleSelect: () -> Unit,
    onToggleExpand: () -> Unit,
    onToggleSelectSub: (StudioSubFlagDiff) -> Unit,
    onSelectSubsOfParent: (StudioUniversalDiff, Boolean, Boolean) -> Unit,
    onStageSingleUniversal: (StudioUniversalDiff, Boolean) -> Unit,
    onStageSingleSub: (StudioSubFlagDiff) -> Unit
) {
    val theme = LocalMetaTheme.current
    val (statusFg, statusBg) = diffStatusColors(diff.status, theme)
    val selectable = diff.status != DiffStatus.REMOVED
    val pad = if (compact) PaddingValues(horizontal = 10.dp, vertical = 6.dp) else PaddingValues(12.dp)

    StudioCard(
        borderColor = if (isSelected) theme.accent else if (diff.isConflicting) theme.warningColor.copy(alpha = 0.55f) else theme.border,
        contentPadding = pad
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Checkbox(
                checked = isSelected,
                onCheckedChange = if (selectable) { _ -> onToggleSelect() } else null,
                enabled = selectable,
                colors = theme.checkboxColors(),
                modifier = Modifier.testTag("univ_chk_${diff.code}")
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onToggleExpand),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = diff.code,
                        style = theme.textStyle(FontSlot.FLAG_CODE, 12f, FontWeight.Bold, color = theme.accent)
                    )
                    StudioStatusPill(diff.status.label, statusFg, statusBg)
                    if (inBackup) {
                        StudioStatusPill("In Backup", theme.infoColor, theme.infoContainer)
                    }
                    if (diff.isDuplicate) {
                        StudioStatusPill("Dup", theme.warningColor, theme.warningContainer)
                    }
                }
                Text(
                    text = diff.name,
                    style = theme.textStyle(FontSlot.FLAG_NAME, 12.5f, FontWeight.SemiBold),
                    maxLines = if (isExpanded) 3 else 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!compact) {
                    Text(
                        text = "${diff.category} • ${diff.totalSubCount} subs" +
                            buildString {
                                if (diff.newSubCount > 0) append(" (+${diff.newSubCount} new)")
                                if (diff.removedSubCount > 0) append(" (-${diff.removedSubCount} rem)")
                                if (diff.updatedSubCount > 0) append(" (~${diff.updatedSubCount} upd)")
                            },
                        style = theme.textStyle(FontSlot.BODY, 11f, color = theme.textSecondary)
                    )
                }
                diff.previousCode?.let {
                    Text("Previous code: $it", style = theme.textStyle(FontSlot.FLAG_CODE, 10.5f, color = theme.infoColor))
                }
                diff.previousName?.let {
                    Text("Previous name: $it", style = theme.textStyle(FontSlot.BODY, 10.5f, color = theme.updatedColor), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                diff.conflictNote?.let {
                    Text(it, style = theme.textStyle(FontSlot.BODY, 10.5f, color = theme.warningColor))
                }
            }
            if (hasBackup && selectable && diff.subFlags.isNotEmpty()) {
                IconButton(
                    onClick = { onStageSingleUniversal(diff, diff.status == DiffStatus.UPDATED && diff.newSubCount > 0) },
                    modifier = Modifier.size(40.dp).testTag("univ_add_${diff.code}")
                ) {
                    Icon(Icons.Outlined.LibraryAdd, contentDescription = "Add ${diff.name} to backup", tint = theme.accent, modifier = Modifier.size(19.dp))
                }
            }
            IconButton(
                onClick = onToggleExpand,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = if (isExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = if (isExpanded) "Collapse sub-flags" else "Expand sub-flags",
                    tint = theme.iconTint
                )
            }
        }

        if (isExpanded && diff.subFlags.isNotEmpty()) {
            HorizontalDivider(color = theme.divider)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { onSelectSubsOfParent(diff, true, false) }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)) {
                    Text("Select All Subs", style = theme.textStyle(FontSlot.BODY, 11f, color = theme.accent))
                }
                if (diff.newSubCount > 0) {
                    TextButton(onClick = { onSelectSubsOfParent(diff, true, true) }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)) {
                        Text("Only New (${diff.newSubCount})", style = theme.textStyle(FontSlot.BODY, 11f, color = theme.successColor))
                    }
                }
                TextButton(onClick = { onSelectSubsOfParent(diff, false, false) }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)) {
                    Text("Deselect Subs", style = theme.textStyle(FontSlot.BODY, 11f, color = theme.textSecondary))
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                diff.subFlags.take(80).forEach { sf ->
                    val (sFg, sBg) = diffStatusColors(sf.status, theme)
                    val pair = codePairKey(sf.parentCode, sf.code)
                    val subInBkp = pair in existingBackupPairs
                    val subStaged = pair in stagedPairs
                    val subCanSelect = sf.status != DiffStatus.REMOVED
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(theme.surface)
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Checkbox(
                            checked = sf.key in selectedSubKeys,
                            onCheckedChange = if (subCanSelect) { _ -> onToggleSelectSub(sf) } else null,
                            enabled = subCanSelect,
                            colors = theme.checkboxColors()
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(sf.code, style = theme.textStyle(FontSlot.FLAG_CODE, 11.5f, FontWeight.Bold, color = theme.accent))
                                StudioStatusPill(sf.status.label, sFg, sBg)
                                if (subStaged) StudioStatusPill("Staged", theme.successColor, theme.successColor.copy(alpha = 0.14f))
                                else if (subInBkp) StudioStatusPill("Exists", theme.infoColor, theme.infoContainer)
                            }
                            Text(
                                text = sf.name.ifEmpty { "(unnamed parameter)" },
                                style = theme.textStyle(FontSlot.FLAG_NAME, 11.5f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (hasBackup && subCanSelect && !subInBkp && !subStaged) {
                            IconButton(onClick = { onStageSingleSub(sf) }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Outlined.Add, contentDescription = "Stage sub-flag ${sf.code}", tint = theme.accent, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                if (diff.subFlags.size > 80) {
                    Text(
                        "Showing first 80 of ${diff.subFlags.size} sub-flags. Open the Sub-Flags tab to search all.",
                        style = theme.textStyle(FontSlot.BODY, 11f, color = theme.textTertiary)
                    )
                }
            }
        }
    }
}

// -----------------------------------------------------------------------------
// Independent Sub-Flags Browser Tab (Category 4)
// -----------------------------------------------------------------------------

fun LazyListScope.updaterSubFlagItems(
    state: MappingUpdaterUiState,
    onUpdateFilter: ((StudioSearchFilterState) -> StudioSearchFilterState, Boolean) -> Unit,
    onToggleFavoriteSearch: (String) -> Unit,
    onClearRecentSearches: () -> Unit,
    onOpenCategoryPicker: () -> Unit,
    onToggleSelectSub: (StudioSubFlagDiff) -> Unit,
    onSelectAllNewSubs: () -> Unit,
    onSelectAllVisibleSubs: () -> Unit,
    onDeselectAllSubs: () -> Unit,
    onInvertVisibleSubs: () -> Unit,
    onSaveSubSnapshot: () -> Unit,
    onRestoreSubSnapshot: () -> Unit,
    onStageSelected: () -> Unit,
    onStageSingleSub: (StudioSubFlagDiff) -> Unit,
    onLoadMore: () -> Unit
) {
    if (state.comparison == null) {
        item(key = "sub_empty") {
            val theme = LocalMetaTheme.current
            StudioCard {
                Text("No Comparison Loaded", style = theme.textStyle(FontSlot.HEADING, 14f, FontWeight.Bold))
                Text("Import a new mapping in the Dashboard tab to inspect sub-flag differences independently.", style = theme.textStyle(FontSlot.BODY, 12f, color = theme.textSecondary))
            }
        }
        return
    }

    item(key = "sub_controls") {
        DiffFilterControlCard(
            testPrefix = "sub",
            filter = state.subFilter,
            resultCount = state.filteredSubTotal,
            selectedCount = state.selectedSubKeys.size,
            hasBackup = state.backup != null,
            suggestions = emptyList(),
            recentSearches = state.recentSearches,
            favoriteSearches = state.favoriteSearches,
            onUpdateFilter = onUpdateFilter,
            onToggleFavoriteSearch = onToggleFavoriteSearch,
            onClearRecentSearches = onClearRecentSearches,
            onOpenCategoryPicker = onOpenCategoryPicker,
            onOpenRangePicker = null
        ) {
            StudioFilterChip("All New (${state.comparison.allNewSubKeys.size})", false, onSelectAllNewSubs, Modifier.testTag("studio_sub_select_new_btn"))
            StudioFilterChip("All Visible", false, onSelectAllVisibleSubs)
            StudioFilterChip("Deselect", false, onDeselectAllSubs)
            StudioFilterChip("Invert", false, onInvertVisibleSubs)
            StudioFilterChip("Save Selection", false, onSaveSubSnapshot)
            if (state.savedSubSelectionSnapshot != null) {
                StudioFilterChip("Restore (${state.savedSubSelectionSnapshot.size})", false, onRestoreSubSnapshot)
            }
            if (state.backup != null) {
                StudioFilterChip("+ Stage Selected", state.selectedSubKeys.isNotEmpty(), onStageSelected, Modifier.testTag("studio_sub_stage_btn"))
            }
        }
    }

    val existingPairs = state.matchReport?.existingBackupSubPairs.orEmpty()
    val stagedPairs = state.overlay.stagedEntries.keys

    items(items = state.visibleSubDiffs, key = { it.key }) { sf ->
        val theme = LocalMetaTheme.current
        val (fg, bg) = diffStatusColors(sf.status, theme)
        val pair = codePairKey(sf.parentCode, sf.code)
        val exists = pair in existingPairs
        val staged = pair in stagedPairs
        val selected = sf.key in state.selectedSubKeys
        val selectable = sf.status != DiffStatus.REMOVED

        StudioCard(
            borderColor = if (selected) theme.accent else theme.border,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Checkbox(
                    checked = selected,
                    onCheckedChange = if (selectable) { _ -> onToggleSelectSub(sf) } else null,
                    enabled = selectable,
                    colors = theme.checkboxColors()
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${sf.parentCode}:${sf.code}", style = theme.textStyle(FontSlot.FLAG_CODE, 11.5f, FontWeight.Bold, color = theme.accent))
                        StudioStatusPill(sf.status.label, fg, bg)
                        if (staged) StudioStatusPill("Staged", theme.successColor, theme.successColor.copy(alpha = 0.14f))
                        else if (exists) StudioStatusPill("In Backup", theme.infoColor, theme.infoContainer)
                    }
                    Text(sf.name.ifEmpty { "(unnamed sub-flag)" }, style = theme.textStyle(FontSlot.FLAG_NAME, 12.5f, FontWeight.SemiBold), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("Parent: ${sf.parentName} • ${sf.category}", style = theme.textStyle(FontSlot.BODY, 11f, color = theme.textSecondary), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (state.backup != null && selectable && !exists && !staged) {
                    IconButton(onClick = { onStageSingleSub(sf) }, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Outlined.Add, contentDescription = "Add sub-flag ${sf.parentCode}:${sf.code}", tint = theme.accent)
                    }
                }
            }
        }
    }

    if (state.visibleSubDiffs.size < state.filteredSubTotal) {
        item(key = "sub_load_more") {
            StudioSecondaryButton(
                text = "Load More Sub-Flags (${state.visibleSubDiffs.size} / ${state.filteredSubTotal})",
                onClick = onLoadMore,
                modifier = Modifier.fillMaxWidth().testTag("studio_sub_load_more_btn")
            )
        }
    }
}

// -----------------------------------------------------------------------------
// Typed Values & Safe Toggle Configuration Tab (Categories 8 & 9)
// -----------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.updaterValuesItems(
    state: MappingUpdaterUiState,
    onSetFilterMode: (ValueFilterMode) -> Unit,
    onSetQuery: (String) -> Unit,
    onToggleBoolean: (StudioParameterRow) -> Unit,
    onQuickSetBoolean: (StudioParameterRow, Boolean) -> Unit,
    onOpenValueEditor: (StudioParameterRow) -> Unit,
    onResetRow: (StudioParameterRow) -> Unit,
    onRemoveStaged: (String) -> Unit,
    onBulkToggle: (Boolean?, Boolean) -> Unit,
    onOpenBulkValueDialog: () -> Unit,
    onOpenSaveDraftDialog: () -> Unit,
    onOpenDraftsDialog: () -> Unit,
    onApplyTemplateDefaults: () -> Unit,
    onRemoveAllUnconfigured: () -> Unit,
    onLoadMore: () -> Unit
) {
    if (state.backup == null) {
        item(key = "val_empty") {
            val theme = LocalMetaTheme.current
            StudioCard {
                Text("No Backup Loaded", style = theme.textStyle(FontSlot.HEADING, 14f, FontWeight.Bold))
                Text("Import an existing backup in the Dashboard tab to configure existing or newly staged sub-flag values safely.", style = theme.textStyle(FontSlot.BODY, 12f, color = theme.textSecondary))
            }
        }
        return
    }

    item(key = "val_controls") {
        val theme = LocalMetaTheme.current
        val unconf = state.liveCounts.unconfiguredStagedCount
        StudioCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Configure Values (${state.filteredValueTotal})", style = theme.textStyle(FontSlot.HEADING, 14f, FontWeight.Bold))
                if (unconf > 0) {
                    StudioStatusPill("$unconf need config", theme.warningColor, theme.warningContainer)
                } else {
                    StudioStatusPill("All configured", theme.successColor, theme.successColor.copy(alpha = 0.14f))
                }
            }
            Text(
                "Enabled: ${state.liveCounts.enabledCount} • Disabled: ${state.liveCounts.disabledCount} • Non-Boolean: ${state.liveCounts.nonBooleanCount} • Staged: +${state.liveCounts.addedSubCount} • Edited: ${state.liveCounts.modifiedExistingCount}",
                style = theme.textStyle(FontSlot.BODY, 11f, color = theme.textSecondary)
            )
            OutlinedTextField(
                value = state.valueQuery,
                onValueChange = onSetQuery,
                placeholder = { Text("Search code, name, category, or value…") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.valueQuery.isNotEmpty()) {
                        IconButton(onClick = { onSetQuery("") }) {
                            Icon(Icons.Outlined.Clear, contentDescription = "Clear value search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(theme.searchRadius),
                colors = theme.outlinedFieldColors(),
                modifier = Modifier.fillMaxWidth().testTag("studio_value_search_input")
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ValueFilterMode.entries.forEach { mode ->
                    val lbl = if (mode == ValueFilterMode.UNCONFIGURED && unconf > 0) "${mode.label} ($unconf)" else mode.label
                    StudioFilterChip(
                        label = lbl,
                        selected = state.valueFilterMode == mode,
                        onClick = { onSetFilterMode(mode) },
                        accentOverride = if (mode == ValueFilterMode.UNCONFIGURED && unconf > 0) theme.warningColor else null
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StudioFilterChip("Enable Booleans", false, { onBulkToggle(true, false) }, Modifier.testTag("studio_bulk_enable_bool_btn"))
                StudioFilterChip("Disable Booleans", false, { onBulkToggle(false, false) }, Modifier.testTag("studio_bulk_disable_bool_btn"))
                StudioFilterChip("Invert Booleans", false, { onBulkToggle(null, false) }, Modifier.testTag("studio_bulk_invert_bool_btn"))
                if (unconf > 0) {
                    StudioFilterChip("Set Unconf → true", false, { onBulkToggle(true, true) }, Modifier.testTag("studio_set_unconf_true_btn"), accentOverride = theme.successColor)
                    StudioFilterChip("Set Unconf → false", false, { onBulkToggle(false, true) }, Modifier.testTag("studio_set_unconf_false_btn"), accentOverride = theme.warningColor)
                    StudioFilterChip("Drop Unconf", false, onRemoveAllUnconfigured)
                }
                StudioFilterChip("Bulk Typed Edit", false, onOpenBulkValueDialog)
                StudioFilterChip("Save Draft", false, onOpenSaveDraftDialog)
                StudioFilterChip("Drafts (${state.configDrafts.size})", false, onOpenDraftsDialog)
                if (state.template != null && unconf > 0) {
                    StudioFilterChip("Fill from Template", false, onApplyTemplateDefaults)
                }
            }
        }
    }

    if (state.visibleValueRows.isEmpty()) {
        item(key = "val_no_rows") {
            val theme = LocalMetaTheme.current
            StudioCard {
                Text("No parameters match this filter.", style = theme.textStyle(FontSlot.BODY, 12.5f, color = theme.textSecondary))
            }
        }
    } else {
        items(items = state.visibleValueRows, key = { it.rowId }) { row ->
            ParameterValueRowCard(
                row = row,
                onToggleBoolean = { onToggleBoolean(row) },
                onQuickSetBoolean = { b -> onQuickSetBoolean(row, b) },
                onEdit = { onOpenValueEditor(row) },
                onReset = { onResetRow(row) },
                onRemove = { onRemoveStaged(row.pairKey) }
            )
        }

        if (state.visibleValueRows.size < state.filteredValueTotal) {
            item(key = "val_load_more") {
                StudioSecondaryButton(
                    text = "Load More Parameters (${state.visibleValueRows.size} / ${state.filteredValueTotal})",
                    onClick = onLoadMore,
                    modifier = Modifier.fillMaxWidth().testTag("studio_val_load_more_btn")
                )
            }
        }
    }
}

@Composable
private fun ParameterValueRowCard(
    row: StudioParameterRow,
    onToggleBoolean: () -> Unit,
    onQuickSetBoolean: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onReset: () -> Unit,
    onRemove: () -> Unit
) {
    val theme = LocalMetaTheme.current
    val cur = row.currentValue
    val isUnconf = cur.type == StudioValueType.UNCONFIGURED
    val border = when {
        isUnconf -> theme.warningColor.copy(alpha = 0.75f)
        row.isStagedNew -> theme.successColor.copy(alpha = 0.55f)
        row.isModified -> theme.updatedColor.copy(alpha = 0.6f)
        else -> theme.border
    }

    StudioCard(borderColor = border, contentPadding = PaddingValues(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${row.universalCode}:${row.subCode}", style = theme.textStyle(FontSlot.FLAG_CODE, 11.5f, FontWeight.Bold, color = theme.accent))
                    if (row.isStagedNew) {
                        StudioStatusPill("NEW", theme.successColor, theme.successColor.copy(alpha = 0.14f))
                    } else if (row.isModified) {
                        StudioStatusPill("MODIFIED", theme.updatedColor, theme.updatedContainer)
                    }
                    StudioStatusPill(
                        label = cur.type.label,
                        foreground = if (isUnconf) theme.warningColor else theme.textSecondary,
                        background = if (isUnconf) theme.warningContainer else theme.surface
                    )
                }
                Text(
                    text = row.subName.ifEmpty { row.universalName },
                    style = theme.textStyle(FontSlot.FLAG_NAME, 12.5f, FontWeight.SemiBold),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${row.universalName} • ${row.category}",
                    style = theme.textStyle(FontSlot.BODY, 11f, color = theme.textSecondary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (row.isModified && row.originalValue.isConfigured) {
                        "${row.originalValue.displayLabel()}  →  ${cur.displayLabel()}"
                    } else {
                        cur.displayLabel()
                    },
                    style = theme.textStyle(FontSlot.FLAG_CODE, 11.5f, color = if (isUnconf) theme.warningColor else theme.textPrimary)
                )
            }

            if (cur.isBoolean) {
                Switch(
                    checked = cur.boolValue == true,
                    onCheckedChange = { onToggleBoolean() },
                    colors = theme.switchColors(),
                    modifier = Modifier.testTag("val_switch_${row.universalCode}_${row.subCode}")
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (isUnconf) {
                StudioFilterChip("Set true", false, { onQuickSetBoolean(true) }, Modifier.testTag("val_set_true_${row.universalCode}_${row.subCode}"), accentOverride = theme.successColor)
                StudioFilterChip("Set false", false, { onQuickSetBoolean(false) }, Modifier.testTag("val_set_false_${row.universalCode}_${row.subCode}"), accentOverride = theme.infoColor)
            }
            TextButton(onClick = onEdit, contentPadding = PaddingValues(horizontal = 8.dp), modifier = Modifier.testTag("val_edit_${row.universalCode}_${row.subCode}")) {
                Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(15.dp), tint = theme.accent)
                Spacer(Modifier.width(4.dp))
                Text("Edit Value", style = theme.textStyle(FontSlot.BUTTON, 11.5f, FontWeight.SemiBold, color = theme.accent))
            }
            if (row.isModified) {
                IconButton(onClick = onReset, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Outlined.RestartAlt, contentDescription = "Reset value to original", tint = theme.textSecondary, modifier = Modifier.size(18.dp))
                }
            }
            if (row.isStagedNew) {
                IconButton(onClick = onRemove, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove staged entry", tint = theme.errorColor, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

// -----------------------------------------------------------------------------
// Shared Diff Search + Multi-Filter Control Card
// -----------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DiffFilterControlCard(
    testPrefix: String,
    filter: StudioSearchFilterState,
    resultCount: Int,
    selectedCount: Int,
    hasBackup: Boolean,
    suggestions: List<String>,
    recentSearches: List<String>,
    favoriteSearches: List<String>,
    onUpdateFilter: ((StudioSearchFilterState) -> StudioSearchFilterState, Boolean) -> Unit,
    onToggleFavoriteSearch: (String) -> Unit,
    onClearRecentSearches: () -> Unit,
    onOpenCategoryPicker: () -> Unit,
    onOpenRangePicker: (() -> Unit)?,
    selectionActions: @Composable () -> Unit
) {
    val theme = LocalMetaTheme.current
    val isFav = filter.query.isNotBlank() && favoriteSearches.any { it.equals(filter.query.trim(), ignoreCase = true) }

    StudioCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Matches: $resultCount • Selected: $selectedCount",
                style = theme.textStyle(FontSlot.HEADING, 13f, FontWeight.Bold)
            )
            if (filter.activeFilterCount > 0) {
                TextButton(
                    onClick = { onUpdateFilter({ StudioSearchFilterState(statusFilters = emptySet()) }, false) },
                    contentPadding = PaddingValues(horizontal = 6.dp)
                ) {
                    Text("Show All", style = theme.textStyle(FontSlot.BODY, 11.5f, color = theme.accent))
                }
            }
        }

        OutlinedTextField(
            value = filter.query,
            onValueChange = { q -> onUpdateFilter({ it.copy(query = q) }, false) },
            placeholder = { Text("Search code, name, keywords (try 'reels')…") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (filter.query.isNotBlank()) {
                        IconButton(onClick = { onToggleFavoriteSearch(filter.query) }) {
                            Icon(
                                imageVector = if (isFav) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                                contentDescription = "Save favorite search",
                                tint = if (isFav) theme.warningColor else theme.textTertiary
                            )
                        }
                        IconButton(onClick = { onUpdateFilter({ it.copy(query = "") }, false) }) {
                            Icon(Icons.Outlined.Clear, contentDescription = "Clear search")
                        }
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(theme.searchRadius),
            colors = theme.outlinedFieldColors(),
            modifier = Modifier.fillMaxWidth().testTag("studio_${testPrefix}_search_input")
        )

        if (suggestions.isNotEmpty()) {
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                suggestions.forEach { sug ->
                    StudioFilterChip(sug, false, { onUpdateFilter({ it.copy(query = sug) }, true) })
                }
            }
        } else if (filter.query.isEmpty() && (favoriteSearches.isNotEmpty() || recentSearches.isNotEmpty())) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                favoriteSearches.take(5).forEach { fav ->
                    StudioFilterChip("★ $fav", false, { onUpdateFilter({ it.copy(query = fav) }, false) }, accentOverride = theme.warningColor)
                }
                recentSearches.take(5).forEach { rec ->
                    StudioFilterChip(rec, false, { onUpdateFilter({ it.copy(query = rec) }, false) })
                }
                if (recentSearches.isNotEmpty()) {
                    TextButton(onClick = onClearRecentSearches, contentPadding = PaddingValues(horizontal = 6.dp)) {
                        Text("Clear", style = theme.textStyle(FontSlot.BODY, 11f, color = theme.textTertiary))
                    }
                }
            }
        }

        // DiffStatus multi-select chips
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DiffStatus.entries.forEach { st ->
                val active = st in filter.statusFilters
                val (fg, _) = diffStatusColors(st, theme)
                StudioFilterChip(
                    label = st.label,
                    selected = active,
                    onClick = {
                        onUpdateFilter({ cur ->
                            val next = LinkedHashSet(cur.statusFilters)
                            if (!next.add(st)) next.remove(st)
                            cur.copy(statusFilters = next)
                        }, false)
                    },
                    accentOverride = fg
                )
            }
        }

        // Modifier chips
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (hasBackup) {
                StudioFilterChip("Missing in Backup", filter.missingFromBackupOnly, { onUpdateFilter({ it.copy(missingFromBackupOnly = !it.missingFromBackupOnly) }, false) })
            }
            StudioFilterChip("Duplicates", filter.duplicatesOnly, { onUpdateFilter({ it.copy(duplicatesOnly = !it.duplicatesOnly) }, false) })
            StudioFilterChip("Conflicts", filter.conflictsOnly, { onUpdateFilter({ it.copy(conflictsOnly = !it.conflictsOnly) }, false) })
            StudioFilterChip(
                label = when (filter.selectionFilter) {
                    SelectionFilterMode.ALL -> "Selection: All"
                    SelectionFilterMode.SELECTED_ONLY -> "Selected Only"
                    SelectionFilterMode.UNSELECTED_ONLY -> "Unselected Only"
                },
                selected = filter.selectionFilter != SelectionFilterMode.ALL,
                onClick = {
                    val entries = SelectionFilterMode.entries
                    val next = entries[(filter.selectionFilter.ordinal + 1) % entries.size]
                    onUpdateFilter({ it.copy(selectionFilter = next) }, false)
                }
            )
            StudioFilterChip(
                label = if (filter.selectedCategories.isEmpty()) "Categories" else "Categories (${filter.selectedCategories.size})",
                selected = filter.selectedCategories.isNotEmpty(),
                onClick = onOpenCategoryPicker,
                modifier = Modifier.testTag("studio_${testPrefix}_categories_btn")
            )
            if (onOpenRangePicker != null) {
                StudioFilterChip("Code Range", false, onOpenRangePicker, Modifier.testTag("studio_code_range_btn"))
            }
            StudioFilterChip("Compact", filter.compactCards, { onUpdateFilter({ it.copy(compactCards = !it.compactCards) }, false) })
        }

        HorizontalDivider(color = theme.divider)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            selectionActions()
        }
    }
}
