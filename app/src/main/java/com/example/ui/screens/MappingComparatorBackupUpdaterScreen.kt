package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.LibraryAdd
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.model.AppScreenTarget
import com.example.model.FontSlot
import com.example.model.SavedMappingSourceRecord
import com.example.model.StudioBackupFormat
import com.example.model.StudioNamedSession
import com.example.model.StudioParameterRow
import com.example.model.StudioTypedValue
import com.example.model.StudioWorkspaceTab
import com.example.model.ValueFilterMode
import com.example.ui.components.updater.CategoryMultiSelectDialog
import com.example.ui.components.updater.CodeRangeSelectDialog
import com.example.ui.components.updater.ConfigDraftsDialog
import com.example.ui.components.updater.DirectTextImportDialog
import com.example.ui.components.updater.StudioErrorDialog
import com.example.ui.components.updater.StudioPrimaryButton
import com.example.ui.components.updater.StudioStatusPill
import com.example.ui.components.updater.StudioWorkflowStepperCard
import com.example.ui.components.updater.TextPromptDialog
import com.example.ui.components.updater.TypedValueEditorDialog
import com.example.ui.components.updater.updaterConflictsItems
import com.example.ui.components.updater.updaterExportItems
import com.example.ui.components.updater.updaterHistoryItems
import com.example.ui.components.updater.updaterOverviewItems
import com.example.ui.components.updater.updaterPreviewItems
import com.example.ui.components.updater.updaterSubFlagItems
import com.example.ui.components.updater.updaterUniversalItems
import com.example.ui.components.updater.updaterValuesItems
import com.example.ui.theme.LocalMetaTheme
import com.example.ui.theme.ScreenThemeScope
import com.example.viewmodel.MappingUpdaterViewModel
import kotlinx.coroutines.launch

/**
 * Unified Mapping Comparator & Backup Updater Studio.
 * Single combined workflow connecting mapping import, automatic Rule-4A comparison,
 * immutable backup analysis, flag/sub-flag selection, strict typed value configuration,
 * 12-mode live preview, integrity validation, and atomic verified SAF export.
 */
@Composable
fun MappingComparatorBackupUpdaterScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MappingUpdaterViewModel = viewModel()
) {
    BackHandler(onBack = onBack)

    ScreenThemeScope(AppScreenTarget.TOOLS) {
        val theme = LocalMetaTheme.current
        val context = LocalContext.current
        val state by viewModel.uiState.collectAsStateWithLifecycle()
        val listState = rememberLazyListState()
        val scope = rememberCoroutineScope()

        LaunchedEffect(Unit) {
            com.example.data.MappingCompareHandoff.consumePending()?.let { payload ->
                viewModel.loadComparedMappingsFromHandoff(payload)
            }
        }
        val showScrollTop by remember { derivedStateOf { listState.firstVisibleItemIndex >= 3 } }

        // Local UI-only overlay/dialog states
        var expandedUniversalKeys by remember { mutableStateOf(emptySet<String>()) }
        var showMappingTextDialog by remember { mutableStateOf(false) }
        var showBackupTextDialog by remember { mutableStateOf(false) }
        var categoryDialogForSubs by remember { mutableStateOf<Boolean?>(null) }
        var showRangeDialog by remember { mutableStateOf(false) }
        var editingRow by remember { mutableStateOf<StudioParameterRow?>(null) }
        var showBulkValueDialog by remember { mutableStateOf(false) }
        var showSaveDraftDialog by remember { mutableStateOf(false) }
        var showDraftsDialog by remember { mutableStateOf(false) }
        var showSaveSessionDialog by remember { mutableStateOf(false) }
        var renamingSession by remember { mutableStateOf<StudioNamedSession?>(null) }
        var renamingSavedMapping by remember { mutableStateOf<SavedMappingSourceRecord?>(null) }

        // Zero-permission Android Storage Access Framework launchers
        val pickMappingLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let { viewModel.importNewMappingFromUri(it) }
        }
        val pickCustomBaselineLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let { viewModel.importCustomBaselineFromUri(it) }
        }
        val pickMultipleMappingsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            if (uris.isNotEmpty()) viewModel.importMultipleMappingsFromUris(uris)
        }
        val pickBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let { viewModel.importBackupFromUri(it) }
        }
        val pickTemplateLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let { viewModel.importTemplateFromUri(it) }
        }
        val exportJsonDocLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            uri?.let { viewModel.exportBackupToUri(it) }
        }
        val exportBinaryDocLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
            uri?.let { viewModel.exportBackupToUri(it) }
        }
        val exportFolderTreeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            uri?.let { viewModel.exportBackupToFolderTree(it) }
        }
        val exportReportTxtLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
            uri?.let { viewModel.exportReportToUri(it) }
        }
        val exportReportJsonLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            uri?.let { viewModel.exportReportToUri(it) }
        }

        val hasPhotoBg = !theme.activePhoto.internalFilePath.isNullOrBlank()
        val rootBg = if (hasPhotoBg) Color.Transparent else theme.background

        fun launchBackupSavePicker() {
            val fname = state.exportFileName.trim().ifEmpty { "metatools_backup_updated.${state.exportFormat.defaultExtension}" }
            if (state.exportFormat == StudioBackupFormat.IBACKUP) {
                exportBinaryDocLauncher.launch(fname)
            } else {
                exportJsonDocLauncher.launch(fname)
            }
        }

        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .background(rootBg)
                .statusBarsPadding()
                .onPreviewKeyEvent { ev ->
                    if (ev.type == KeyEventType.KeyDown && ev.isCtrlPressed) {
                        when {
                            ev.key == Key.Z && ev.isShiftPressed -> { viewModel.redo(); true }
                            ev.key == Key.Z -> { viewModel.undo(); true }
                            ev.key == Key.Y -> { viewModel.redo(); true }
                            else -> false
                        }
                    } else false
                }
                .testTag("mapping_comparator_backup_updater_screen")
        ) {
            val isWide = maxWidth >= 700.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 960.dp)
                    .align(Alignment.TopCenter)
            ) {
                // Top Studio Header Bar
                Surface(
                    color = if (hasPhotoBg) theme.toolbarBg.copy(alpha = 0.88f) else theme.toolbarBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier
                                    .defaultMinSize(minWidth = theme.minTouchTarget, minHeight = theme.minTouchTarget)
                                    .testTag("studio_back_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                    contentDescription = stringResource(R.string.tool_updater_back_cd),
                                    tint = theme.textPrimary
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.tool_updater_studio_title),
                                    style = theme.textStyle(FontSlot.HEADING, 15.5f, FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        val cmp = state.comparison?.summary
                                        if (cmp != null) append("+${cmp.newUniversalCount}U / +${cmp.newSubFlagCount}S")
                                        else append("Unified 7-step updater")
                                        if (state.backup != null) {
                                            append(" • +${state.liveCounts.addedSubCount} staged")
                                            if (state.liveCounts.modifiedExistingCount > 0) append(" • ~${state.liveCounts.modifiedExistingCount} edited")
                                        }
                                    },
                                    style = theme.textStyle(FontSlot.BODY, 11f, color = theme.textSecondary),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { viewModel.undo() },
                                enabled = state.canUndo,
                                modifier = Modifier.size(40.dp).testTag("studio_undo_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.Undo,
                                    contentDescription = stringResource(R.string.tool_updater_undo_cd),
                                    tint = if (state.canUndo) theme.textPrimary else theme.textTertiary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = { viewModel.redo() },
                                enabled = state.canRedo,
                                modifier = Modifier.size(40.dp).testTag("studio_redo_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.Redo,
                                    contentDescription = stringResource(R.string.tool_updater_redo_cd),
                                    tint = if (state.canRedo) theme.textPrimary else theme.textTertiary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = { showSaveSessionDialog = true },
                                enabled = state.targetMapping != null || state.backup != null,
                                modifier = Modifier.size(40.dp).testTag("studio_header_save_session_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Save,
                                    contentDescription = stringResource(R.string.tool_updater_save_session_cd),
                                    tint = if (state.targetMapping != null || state.backup != null) theme.accent else theme.textTertiary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        // Horizontal Unified Workspace Tabs
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StudioWorkspaceTab.entries.forEach { tab ->
                                val selected = state.activeTab == tab
                                val badge = when (tab) {
                                    StudioWorkspaceTab.UNIVERSAL -> state.comparison?.summary?.newUniversalCount?.takeIf { it > 0 }?.let { "+$it" }
                                    StudioWorkspaceTab.SUBFLAGS -> state.comparison?.summary?.newSubFlagCount?.takeIf { it > 0 }?.let { "+$it" }
                                    StudioWorkspaceTab.VALUES -> state.liveCounts.unconfiguredStagedCount.takeIf { it > 0 }?.let { "!$it" }
                                    StudioWorkspaceTab.CONFLICTS -> state.liveCounts.unresolvedConflictCount.takeIf { it > 0 }?.toString()
                                    else -> null
                                }
                                Row(
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 36.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (selected) theme.selectedItem else theme.surface)
                                        .border(1.dp, if (selected) theme.accent else theme.border, RoundedCornerShape(999.dp))
                                        .clickable {
                                            viewModel.selectTab(tab)
                                            scope.launch { listState.scrollToItem(0) }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                        .testTag("studio_tab_${tab.name.lowercase()}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = tab.label,
                                        style = theme.textStyle(
                                            FontSlot.NAVIGATION,
                                            baseSp = 12f,
                                            weight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) theme.onAccent else theme.textSecondary
                                        )
                                    )
                                    if (badge != null) {
                                        Text(
                                            text = badge,
                                            style = theme.textStyle(
                                                FontSlot.BODY,
                                                baseSp = 10f,
                                                weight = FontWeight.Bold,
                                                color = if (selected) theme.onAccent else if (tab == StudioWorkspaceTab.VALUES) theme.warningColor else theme.accent
                                            )
                                        )
                                    }
                                }
                            }
                        }

                        if (state.isBusy) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = state.busyStageLabel.ifEmpty { "Processing…" },
                                        style = theme.textStyle(FontSlot.BODY, 11.5f, color = theme.accent),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = { viewModel.cancelActiveTask() },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        modifier = Modifier.testTag("studio_cancel_task_btn")
                                    ) {
                                        Text("Cancel", style = theme.textStyle(FontSlot.BUTTON, 11.5f, color = theme.errorColor))
                                    }
                                }
                                LinearProgressIndicator(
                                    progress = { state.busyProgress.coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(999.dp)),
                                    color = theme.progressActive,
                                    trackColor = theme.progressTrack
                                )
                            }
                        }

                        state.statusMessage?.let { msg ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(theme.accentContainer)
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = msg,
                                    style = theme.textStyle(FontSlot.BODY, 11.5f, color = theme.textPrimary),
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { viewModel.clearStatusMessage() },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Dismiss status banner", tint = theme.textSecondary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                        HorizontalDivider(color = theme.divider)
                    }
                }

                // Virtualized Main Content Host
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            horizontal = theme.screenHorizontalPadding,
                            vertical = 10.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item(key = "workflow_stepper") {
                            StudioWorkflowStepperCard(
                                state = state,
                                onSelectStep = {
                                    viewModel.selectStep(it)
                                    scope.launch { listState.scrollToItem(0) }
                                },
                                onToggleCollapsed = { viewModel.toggleWorkflowCollapsed() }
                            )
                        }

                        when (state.activeTab) {
                            StudioWorkspaceTab.OVERVIEW -> updaterOverviewItems(
                                state = state,
                                isWide = isWide,
                                onRecoverDraft = { viewModel.recoverInterruptedSession() },
                                onDismissDraft = { viewModel.dismissRecoveryBanner() },
                                onLoadBaselineBuiltIn = { viewModel.loadActiveBaselineMapping(forceCustom = false) },
                                onLoadBaselineCustom = { viewModel.loadActiveBaselineMapping(forceCustom = true) },
                                onPickBaselineCustom = { pickCustomBaselineLauncher.launch(arrayOf("application/json", "text/*", "*/*")) },
                                onRestorePreviousBaseline = { viewModel.restorePreviousActiveBaseline() },
                                onSwapBaselineTarget = { viewModel.swapBaselineAndTarget() },
                                onPickMappingFile = { pickMappingLauncher.launch(arrayOf("*/*")) },
                                onPickMultipleMappings = { pickMultipleMappingsLauncher.launch(arrayOf("*/*")) },
                                onPasteMappingClipboard = { viewModel.importNewMappingFromClipboard() },
                                onOpenMappingTextDialog = { showMappingTextDialog = true },
                                onLoadSavedAsTarget = { viewModel.loadSavedMappingAsTarget(it) },
                                onLoadSavedAsBaseline = { viewModel.loadSavedMappingAsBaseline(it) },
                                onToggleSavedFavorite = { viewModel.toggleSavedMappingFavorite(it) },
                                onRequestRenameSaved = { renamingSavedMapping = it },
                                onDeleteSaved = { viewModel.deleteSavedMapping(it) },
                                onRerunCompare = { viewModel.rerunComparison() },
                                onPickBackupFile = { pickBackupLauncher.launch(arrayOf("*/*")) },
                                onPasteBackupClipboard = { viewModel.importBackupFromClipboard() },
                                onOpenBackupTextDialog = { showBackupTextDialog = true },
                                onPickTemplateFile = { pickTemplateLauncher.launch(arrayOf("*/*")) },
                                onClearTemplate = { viewModel.clearTemplate() },
                                onRestoreOriginalBackup = { viewModel.restoreOriginalBackup() },
                                onJumpToStatus = { diffStatus ->
                                    viewModel.updateUniversalFilter({ it.copy(statusFilters = setOf(diffStatus)) })
                                    viewModel.selectTab(StudioWorkspaceTab.UNIVERSAL)
                                    scope.launch { listState.scrollToItem(0) }
                                },
                                onJumpToCategory = { cat ->
                                    viewModel.updateUniversalFilter({ it.copy(selectedCategories = setOf(cat), statusFilters = emptySet()) })
                                    viewModel.selectTab(StudioWorkspaceTab.UNIVERSAL)
                                    scope.launch { listState.scrollToItem(0) }
                                },
                                onSelectTab = {
                                    viewModel.selectTab(it)
                                    scope.launch { listState.scrollToItem(0) }
                                }
                            )

                            StudioWorkspaceTab.UNIVERSAL -> updaterUniversalItems(
                                state = state,
                                expandedUniversalKeys = expandedUniversalKeys,
                                onToggleExpandUniversal = { key ->
                                    expandedUniversalKeys = if (key in expandedUniversalKeys) expandedUniversalKeys - key else expandedUniversalKeys + key
                                },
                                onUpdateFilter = { fn, rec -> viewModel.updateUniversalFilter(fn, rec) },
                                onToggleFavoriteSearch = { viewModel.toggleFavoriteSearch(it) },
                                onClearRecentSearches = { viewModel.clearRecentSearches() },
                                onOpenCategoryPicker = { categoryDialogForSubs = false },
                                onOpenRangePicker = { showRangeDialog = true },
                                onToggleSelectUniversal = { viewModel.toggleUniversalSelection(it) },
                                onToggleSelectSub = { viewModel.toggleSubSelection(it) },
                                onSelectSubsOfParent = { d, sel, onlyNew -> viewModel.selectSubFlagsOfParent(d, sel, onlyNew) },
                                onSelectAllNew = { viewModel.selectAllNewUniversal() },
                                onSelectAllVisible = { viewModel.selectAllVisibleUniversal() },
                                onDeselectAll = { viewModel.deselectAllUniversal() },
                                onInvertVisible = { viewModel.invertVisibleUniversalSelection() },
                                onStageSelected = { onlyNew -> viewModel.stageSelectedToBackup(onlyNew) },
                                onStageSingleUniversal = { d, onlyNew -> viewModel.stageSingleUniversal(d, onlyNew) },
                                onStageSingleSub = { sf -> viewModel.stageSingleSub(sf) },
                                onLoadMore = { viewModel.loadMoreUniversal() }
                            )

                            StudioWorkspaceTab.SUBFLAGS -> updaterSubFlagItems(
                                state = state,
                                onUpdateFilter = { fn, rec -> viewModel.updateSubFilter(fn, rec) },
                                onToggleFavoriteSearch = { viewModel.toggleFavoriteSearch(it) },
                                onClearRecentSearches = { viewModel.clearRecentSearches() },
                                onOpenCategoryPicker = { categoryDialogForSubs = true },
                                onToggleSelectSub = { viewModel.toggleSubSelection(it) },
                                onSelectAllNewSubs = { viewModel.selectAllNewSubFlags() },
                                onSelectAllVisibleSubs = { viewModel.selectAllVisibleSubFlags() },
                                onDeselectAllSubs = { viewModel.deselectAllSubFlags() },
                                onInvertVisibleSubs = { viewModel.invertVisibleSubSelection() },
                                onSaveSubSnapshot = { viewModel.saveSubSelectionSnapshot() },
                                onRestoreSubSnapshot = { viewModel.restoreSubSelectionSnapshot() },
                                onStageSelected = { viewModel.stageSelectedToBackup(false) },
                                onStageSingleSub = { viewModel.stageSingleSub(it) },
                                onLoadMore = { viewModel.loadMoreSubFlags() }
                            )

                            StudioWorkspaceTab.VALUES -> updaterValuesItems(
                                state = state,
                                onSetFilterMode = { viewModel.setValueFilterMode(it) },
                                onSetQuery = { viewModel.setValueQuery(it) },
                                onToggleBoolean = { viewModel.toggleRowBoolean(it) },
                                onQuickSetBoolean = { row, b -> viewModel.setRowExplicitValue(row, StudioTypedValue.ofBoolean(b)) },
                                onOpenValueEditor = { editingRow = it },
                                onResetRow = { viewModel.resetRowToOriginal(it) },
                                onRemoveStaged = { viewModel.removeStagedEntry(it) },
                                onBulkToggle = { targetVal, includeUnconf -> viewModel.bulkToggleFilteredRows(targetVal, includeUnconf) },
                                onOpenBulkValueDialog = { showBulkValueDialog = true },
                                onOpenSaveDraftDialog = { showSaveDraftDialog = true },
                                onOpenDraftsDialog = { showDraftsDialog = true },
                                onApplyTemplateDefaults = { viewModel.applyTemplateDefaultsToUnconfigured() },
                                onRemoveAllUnconfigured = { viewModel.removeAllUnconfiguredStaged() },
                                onLoadMore = { viewModel.loadMoreValues() }
                            )

                            StudioWorkspaceTab.CONFLICTS -> updaterConflictsItems(
                                state = state,
                                onSetQuery = { viewModel.setConflictQuery(it) },
                                onToggleShowResolved = { viewModel.toggleShowResolvedConflicts() },
                                onAutoSkipDuplicates = { viewModel.bulkSkipAutoDuplicates() },
                                onResolveConflict = { c, a -> viewModel.resolveConflict(c, a) }
                            )

                            StudioWorkspaceTab.PREVIEW -> updaterPreviewItems(
                                state = state,
                                onSetFilter = { viewModel.setPreviewFilter(it) },
                                onSetQuery = { viewModel.setPreviewQuery(it) },
                                onToggleGroupExpanded = { viewModel.togglePreviewGroupExpanded(it) },
                                onExpandAll = { viewModel.expandAllVisiblePreview() },
                                onCollapseAll = { viewModel.collapseAllPreview() },
                                onCopyGroup = { viewModel.copyPreviewGroupJson(it) },
                                onCopyFullSafe = { viewModel.copyFullPreviewSafe() },
                                onLoadMore = { viewModel.loadMorePreview() }
                            )

                            StudioWorkspaceTab.EXPORT -> updaterExportItems(
                                state = state,
                                onSetFormat = { viewModel.setExportFormat(it) },
                                onSetScope = { viewModel.setExportScope(it) },
                                onSetPretty = { viewModel.setPrettyExport(it) },
                                onSetFileName = { viewModel.setExportFileName(it) },
                                onUpdateMetadataOverride = { viewModel.updateMetadataOverride(it) },
                                onPrefillMetadata = { viewModel.prefillMetadataOverrideFromSource() },
                                onJumpFixUnconfigured = {
                                    viewModel.setValueFilterMode(ValueFilterMode.UNCONFIGURED)
                                    viewModel.selectTab(StudioWorkspaceTab.VALUES)
                                    scope.launch { listState.scrollToItem(0) }
                                },
                                onExportCreateDocument = { launchBackupSavePicker() },
                                onExportToFolderTree = { exportFolderTreeLauncher.launch(null) },
                                onCopyReport = { k, asJson -> viewModel.copyReportToClipboard(k, asJson) },
                                onSaveReport = { k, asJson ->
                                    viewModel.setPendingReport(k, asJson)
                                    val ext = if (asJson) "json" else "txt"
                                    val name = "metatools_${k.fileSlug}.$ext"
                                    if (asJson) exportReportJsonLauncher.launch(name) else exportReportTxtLauncher.launch(name)
                                },
                                onShareReport = { k ->
                                    val text = viewModel.buildShareSummaryText(k)
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, k.label)
                                        putExtra(Intent.EXTRA_TEXT, text)
                                    }
                                    runCatching { context.startActivity(Intent.createChooser(shareIntent, k.label)) }
                                }
                            )

                            StudioWorkspaceTab.HISTORY -> updaterHistoryItems(
                                state = state,
                                onSetAutoSave = { viewModel.setAutoSaveEnabled(it) },
                                onOpenSaveSessionDialog = { showSaveSessionDialog = true },
                                onRestoreSession = { viewModel.restoreNamedSession(it) },
                                onRequestRenameSession = { renamingSession = it },
                                onDuplicateSession = { viewModel.duplicateNamedSession(it) },
                                onDeleteSession = { viewModel.deleteNamedSession(it) },
                                onSetHistoryFilter = { viewModel.setHistoryFilter(it) },
                                onClearHistory = { viewModel.clearHistory() },
                                onClearChangeLog = { viewModel.clearChangeLog() },
                                onRunBenchmark = { viewModel.runBenchmark(it) }
                            )
                        }

                        item(key = "bottom_spacer") { Spacer(Modifier.height(16.dp)) }
                    }

                    if (showScrollTop) {
                        SmallFloatingActionButton(
                            onClick = { scope.launch { listState.animateScrollToItem(0) } },
                            containerColor = theme.accent,
                            contentColor = theme.onAccent,
                            shape = CircleShape,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(14.dp)
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("studio_scroll_top_fab")
                        ) {
                            Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = stringResource(R.string.tool_updater_scroll_top_cd))
                        }
                    }
                }

                // Sticky Context-Aware Bottom Action Bar
                Surface(
                    color = if (hasPhotoBg) theme.navigationBg.copy(alpha = 0.92f) else theme.navigationBg,
                    border = BorderStroke(0.75.dp, theme.divider),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    state.backup == null && state.comparison == null -> "Step 1: Import mapping"
                                    state.backup == null -> "Step 3: Import backup"
                                    state.liveCounts.unconfiguredStagedCount > 0 -> "${state.liveCounts.unconfiguredStagedCount} value(s) need config"
                                    else -> "+${state.liveCounts.addedSubCount} added • ~${state.liveCounts.modifiedExistingCount} edited"
                                },
                                style = theme.textStyle(
                                    FontSlot.BODY,
                                    baseSp = 11.5f,
                                    weight = FontWeight.SemiBold,
                                    color = if (state.liveCounts.unconfiguredStagedCount > 0) theme.warningColor else theme.textPrimary
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${state.selectedUniversalKeys.size} flags • ${state.selectedSubKeys.size} subs selected",
                                style = theme.textStyle(FontSlot.BODY, 10.5f, color = theme.textSecondary),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        val hasSel = state.selectedUniversalKeys.isNotEmpty() || state.selectedSubKeys.isNotEmpty()
                        when {
                            hasSel && state.backup != null && (state.activeTab == StudioWorkspaceTab.UNIVERSAL || state.activeTab == StudioWorkspaceTab.SUBFLAGS) -> {
                                StudioPrimaryButton(
                                    text = "Stage to Backup",
                                    onClick = { viewModel.stageSelectedToBackup(false) },
                                    icon = Icons.Outlined.LibraryAdd,
                                    modifier = Modifier.testTag("studio_sticky_stage_btn")
                                )
                            }
                            state.liveCounts.unconfiguredStagedCount > 0 && state.activeTab != StudioWorkspaceTab.VALUES -> {
                                StudioPrimaryButton(
                                    text = "Configure",
                                    onClick = {
                                        viewModel.setValueFilterMode(ValueFilterMode.UNCONFIGURED)
                                        viewModel.selectTab(StudioWorkspaceTab.VALUES)
                                    },
                                    icon = Icons.Outlined.Tune
                                )
                            }
                            state.backup != null && state.activeTab != StudioWorkspaceTab.EXPORT -> {
                                StudioPrimaryButton(
                                    text = if (state.activeTab == StudioWorkspaceTab.PREVIEW) "Go to Export" else "Preview",
                                    onClick = {
                                        viewModel.selectTab(
                                            if (state.activeTab == StudioWorkspaceTab.PREVIEW) StudioWorkspaceTab.EXPORT else StudioWorkspaceTab.PREVIEW
                                        )
                                    },
                                    icon = if (state.activeTab == StudioWorkspaceTab.PREVIEW) Icons.Outlined.Download else Icons.Outlined.Visibility
                                )
                            }
                            state.activeTab == StudioWorkspaceTab.EXPORT && state.exportValidation?.canExport == true -> {
                                StudioPrimaryButton(
                                    text = "Export Now",
                                    onClick = { launchBackupSavePicker() },
                                    icon = Icons.Outlined.Download,
                                    enabled = !state.isBusy
                                )
                            }
                            else -> {
                                StudioStatusPill(
                                    label = "v3.42.76",
                                    foreground = theme.textSecondary,
                                    background = theme.surface
                                )
                            }
                        }
                    }
                }
            }
        }

        // Theme-Scoped Dialogs
        if (showMappingTextDialog) {
            DirectTextImportDialog(
                title = "Import Mapping Text / JSON",
                defaultFileName = "pasted_mapping.json",
                placeholder = "[\"129737:ig_flag_name:0:enable_feature\"]",
                onDismiss = { showMappingTextDialog = false },
                onImport = { body, name ->
                    showMappingTextDialog = false
                    viewModel.importNewMappingFromText(body, name)
                }
            )
        }
        if (showBackupTextDialog) {
            DirectTextImportDialog(
                title = "Import Backup JSON",
                defaultFileName = "pasted_backup.json",
                placeholder = "{\"69718:\": [\"0: : true\"]}",
                onDismiss = { showBackupTextDialog = false },
                onImport = { body, name ->
                    showBackupTextDialog = false
                    viewModel.importBackupFromText(body, name)
                }
            )
        }
        categoryDialogForSubs?.let { forSubs ->
            CategoryMultiSelectDialog(
                categories = state.comparison?.categoryStats.orEmpty(),
                selectedCategories = if (forSubs) state.subFilter.selectedCategories else state.universalFilter.selectedCategories,
                onDismiss = { categoryDialogForSubs = null },
                onApplyFilter = { cats ->
                    if (forSubs) viewModel.updateSubFilter({ it.copy(selectedCategories = cats) })
                    else viewModel.updateUniversalFilter({ it.copy(selectedCategories = cats) })
                },
                onSelectAllFlagsInCategory = { cat, sel -> viewModel.selectUniversalByCategory(cat, sel) }
            )
        }
        if (showRangeDialog) {
            CodeRangeSelectDialog(
                onDismiss = { showRangeDialog = false },
                onSelectRange = { lo, hi -> viewModel.selectUniversalByCodeRange(lo, hi) }
            )
        }
        editingRow?.let { row ->
            TypedValueEditorDialog(
                title = "Edit ${row.universalCode}:${row.subCode}",
                subtitle = row.subName.ifEmpty { row.universalName },
                initialValue = row.currentValue,
                allowRawJson = row.isRawJson || !row.isStagedNew,
                onDismiss = { editingRow = null },
                onSave = { tv ->
                    editingRow = null
                    viewModel.setRowExplicitValue(row, tv)
                }
            )
        }
        if (showBulkValueDialog) {
            TypedValueEditorDialog(
                title = "Bulk Set Compatible Values",
                subtitle = "Applies only to filtered entries matching the chosen type (plus unconfigured staged entries).",
                initialValue = StudioTypedValue.ofBoolean(true),
                allowRawJson = false,
                onDismiss = { showBulkValueDialog = false },
                onSave = { tv ->
                    showBulkValueDialog = false
                    viewModel.bulkEditFilteredCompatible(tv, applyToUnconfigured = true)
                }
            )
        }
        if (showSaveDraftDialog) {
            TextPromptDialog(
                title = "Save Configuration Draft",
                label = "Draft Name",
                initialText = "Draft ${state.configDrafts.size + 1}",
                confirmLabel = "Save",
                onDismiss = { showSaveDraftDialog = false },
                onConfirm = { viewModel.saveConfigDraft(it) }
            )
        }
        if (showDraftsDialog) {
            ConfigDraftsDialog(
                drafts = state.configDrafts,
                onDismiss = { showDraftsDialog = false },
                onApply = { viewModel.applyConfigDraft(it) },
                onDelete = { viewModel.deleteConfigDraft(it) }
            )
        }
        if (showSaveSessionDialog) {
            TextPromptDialog(
                title = "Save Studio Session",
                label = "Session Name",
                initialText = state.targetMapping?.displayName?.substringBeforeLast('.') ?: "Session ${state.namedSessions.size + 1}",
                confirmLabel = "Save",
                onDismiss = { showSaveSessionDialog = false },
                onConfirm = { viewModel.saveNamedSession(it) }
            )
        }
        renamingSession?.let { sess ->
            TextPromptDialog(
                title = "Rename Session",
                label = "New Name",
                initialText = sess.name,
                confirmLabel = "Rename",
                onDismiss = { renamingSession = null },
                onConfirm = { viewModel.renameNamedSession(sess.id, it) }
            )
        }
        renamingSavedMapping?.let { rec ->
            TextPromptDialog(
                title = "Rename Saved Mapping",
                label = "Display Name",
                initialText = rec.displayName,
                confirmLabel = "Rename",
                onDismiss = { renamingSavedMapping = null },
                onConfirm = { viewModel.renameSavedMapping(rec.id, it) }
            )
        }
        state.errorState?.let { err ->
            StudioErrorDialog(error = err, onDismiss = { viewModel.clearError() })
        }
    }
}
