package com.example.ui.screens

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.FlagsStudioEngine
import com.example.data.theme.LocalAppUiPresetSpec
import com.example.model.*
import com.example.ui.components.CategoryHeaderCard
import com.example.ui.components.ToolSubTabItem
import com.example.ui.components.ToolSubTabStrip
import com.example.ui.components.flags.*
import com.example.ui.components.preset.FloatingActionMenuFab
import com.example.ui.components.preset.FloatingMenuItem
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.MetaToolsViewModel
import kotlinx.coroutines.launch

@Composable
fun FlagsScreen(
    viewModel: MetaToolsViewModel,
    modifier: Modifier = Modifier
) {
    val studio = viewModel.flagsStudio
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val theme = LocalMetaTheme.current
    val coroutineScope = rememberCoroutineScope()

    // Core mapping state
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val mappingSource by viewModel.mappingSource.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val expandedCategories by viewModel.expandedCategories.collectAsStateWithLifecycle()
    val expandedFlags by viewModel.expandedFlags.collectAsStateWithLifecycle()
    val categoryFlagsMap by viewModel.categoryFlagsMap.collectAsStateWithLifecycle()
    val categoryDisplayLimits by viewModel.categoryDisplayLimits.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()

    // Studio state
    val activeSectionTab by studio.activeSectionTab.collectAsStateWithLifecycle()
    val allFlags by studio.allFlags.collectAsStateWithLifecycle()
    val baselineMap by studio.baselineMap.collectAsStateWithLifecycle()
    val workingEdits by studio.workingEdits.collectAsStateWithLifecycle()
    val searchQuery by studio.searchQuery.collectAsStateWithLifecycle()
    val searchMode by studio.searchMode.collectAsStateWithLifecycle()
    val searchScope by studio.searchScope.collectAsStateWithLifecycle()
    val filterMode by studio.filterMode.collectAsStateWithLifecycle()
    val sortMode by studio.sortMode.collectAsStateWithLifecycle()
    val categoryFilter by studio.categoryFilter.collectAsStateWithLifecycle()
    val isComputingQuery by studio.isComputingQuery.collectAsStateWithLifecycle()
    val computedView by studio.computedView.collectAsStateWithLifecycle()

    val isSelectionMode by studio.isSelectionMode.collectAsStateWithLifecycle()
    val selectedUniversalCodes by studio.selectedUniversalCodes.collectAsStateWithLifecycle()
    val selectedSubKeys by studio.selectedSubKeys.collectAsStateWithLifecycle()
    val selectionGroups by studio.selectionGroups.collectAsStateWithLifecycle()

    val favoriteUniversalCodes by studio.favoriteUniversalCodes.collectAsStateWithLifecycle()
    val favoriteSubKeys by studio.favoriteSubKeys.collectAsStateWithLifecycle()
    val pinnedCodes by studio.pinnedCodes.collectAsStateWithLifecycle()
    val favoriteLabels by studio.favoriteLabels.collectAsStateWithLifecycle()
    val favoriteNotes by studio.favoriteNotes.collectAsStateWithLifecycle()
    val categoryOverrides by studio.categoryOverrides.collectAsStateWithLifecycle()
    val newFlagCodes by studio.newFlagCodes.collectAsStateWithLifecycle()
    val recentlyViewedCodes by studio.recentlyViewedCodes.collectAsStateWithLifecycle()
    val recentlyEnabledCodes by studio.recentlyEnabledCodes.collectAsStateWithLifecycle()
    val recentlyDisabledCodes by studio.recentlyDisabledCodes.collectAsStateWithLifecycle()
    val recentlyResetCodes by studio.recentlyResetCodes.collectAsStateWithLifecycle()
    val favoriteSearches by studio.favoriteSearches.collectAsStateWithLifecycle()

    val filterPresets by studio.filterPresets.collectAsStateWithLifecycle()
    val recentPresetIds by studio.recentPresetIds.collectAsStateWithLifecycle()

    val canUndo by studio.canUndo.collectAsStateWithLifecycle()
    val canRedo by studio.canRedo.collectAsStateWithLifecycle()
    val historyEntries by studio.historyEntries.collectAsStateWithLifecycle()
    val savedHistoryFilterOp by studio.savedHistoryFilterOp.collectAsStateWithLifecycle()
    val snapshots by studio.snapshots.collectAsStateWithLifecycle()

    val pendingBulkPreview by studio.pendingBulkPreview.collectAsStateWithLifecycle()
    val lastBulkReport by studio.lastBulkReport.collectAsStateWithLifecycle()
    val importPreview by studio.importPreview.collectAsStateWithLifecycle()
    val canRollbackImport by studio.canRollbackImport.collectAsStateWithLifecycle()
    val validationReport by studio.validationReport.collectAsStateWithLifecycle()
    val comparisonReport by studio.comparisonReport.collectAsStateWithLifecycle()
    val analyticsReport by studio.analyticsReport.collectAsStateWithLifecycle()
    val universalProvenance by studio.universalProvenance.collectAsStateWithLifecycle()
    val subProvenance by studio.subProvenance.collectAsStateWithLifecycle()
    val backupSessions by studio.backupSessions.collectAsStateWithLifecycle()
    val activeBackupSessionFilter by studio.activeBackupSessionFilter.collectAsStateWithLifecycle()
    val preferences by studio.preferences.collectAsStateWithLifecycle()
    val hasRecoverableDraft by studio.hasRecoverableDraft.collectAsStateWithLifecycle()
    val hasUnsavedDraftChanges by studio.hasUnsavedDraftChanges.collectAsStateWithLifecycle()
    val busyMessage by studio.busyMessage.collectAsStateWithLifecycle()

    // Hoisted scroll states so positions persist across sub-tab switches
    val categoriesListState = rememberLazyListState()
    val searchListState = rememberLazyListState()

    // Modal state
    var inspectedFlag by remember { mutableStateOf<UniversalFlag?>(null) }
    var editingSubPair by remember { mutableStateOf<Pair<UniversalFlag, SubFlagRuntimeState>?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }
    var exportDialogConfig by remember { mutableStateOf<Pair<FlagsExportScope, String?>?>(null) }
    var showValidationDialog by remember { mutableStateOf(false) }
    var showPresetsDialog by remember { mutableStateOf(false) }
    var showSelectionDialog by remember { mutableStateOf(false) }
    var showBulkEditDialog by remember { mutableStateOf(false) }
    var showPrefsDialog by remember { mutableStateOf(false) }
    var showBackupsManagerDialog by remember { mutableStateOf(false) }
    var showSearchOptionsBar by remember { mutableStateOf(false) }
    var fabMenuExpanded by remember { mutableStateOf(false) }
    val presetSpec = LocalAppUiPresetSpec.current

    // SAF Pending Export buffer
    var pendingExportContent by remember { mutableStateOf("") }
    var pendingExportLabel by remember { mutableStateOf("Config") }

    val safImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val name = queryUriDisplayName(context, uri) ?: "backup_config.json"
            studio.previewImportFromUri(uri, name)
            showImportDialog = true
        }
    }

    val safCompareLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val name = queryUriDisplayName(context, uri) ?: "compare_config.json"
            studio.compareWithSafFile(uri, name)
        }
    }

    val safCreateDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri: Uri? ->
        if (uri != null && pendingExportContent.isNotEmpty()) {
            studio.exportPayloadToUri(uri, pendingExportContent, pendingExportLabel)
        }
    }

    BackHandler(enabled = activeSectionTab != FlagsStudioSectionTab.BROWSER || isSelectionMode) {
        if (isSelectionMode) {
            studio.setSelectionMode(false)
        } else if (activeSectionTab != FlagsStudioSectionTab.BROWSER) {
            studio.selectSectionTab(FlagsStudioSectionTab.BROWSER)
        }
    }

    val searchCfg = theme.config.searchUi
    val hasPhoto = !theme.activePhoto.internalFilePath.isNullOrBlank()
    val searchBg = searchCfg.backgroundColorOverride?.let { androidx.compose.ui.graphics.Color(it) }
        ?: (if (hasPhoto) theme.cardContainerColor().copy(alpha = 0.90f) else theme.cardContainerColor())
    val searchBorder = searchCfg.borderColorOverride?.let { androidx.compose.ui.graphics.Color(it) } ?: theme.border
    val searchRadius = when (searchCfg.shapeStyle) {
        SearchFieldShape.SHARP -> 6.dp
        SearchFieldShape.ROUNDED -> 12.dp
        SearchFieldShape.PILL -> theme.searchRadius
    }

    val allCategoryNames = remember(categories) {
        categories.map { it.name }.filterNot { it == "See All Flags" }
    }

    val sectionTabs = remember(
        allFlags.size,
        favoriteUniversalCodes.size,
        workingEdits.size,
        historyEntries.size
    ) {
        listOf(
            ToolSubTabItem(
                key = FlagsStudioSectionTab.BROWSER,
                label = "Flags",
                badge = if (allFlags.isNotEmpty()) "${allFlags.size}" else null,
                testTag = "studio_tab_browser"
            ),
            ToolSubTabItem(
                key = FlagsStudioSectionTab.FAVORITES,
                label = "Favorites",
                badge = if (favoriteUniversalCodes.isNotEmpty()) "${favoriteUniversalCodes.size}" else null,
                testTag = "studio_tab_favorites"
            ),
            ToolSubTabItem(
                key = FlagsStudioSectionTab.RECENTLY_MODIFIED,
                label = "Modified",
                badge = if (workingEdits.isNotEmpty()) "${workingEdits.size}" else null,
                testTag = "studio_tab_modified"
            ),
            ToolSubTabItem(
                key = FlagsStudioSectionTab.HISTORY,
                label = "History",
                badge = if (historyEntries.isNotEmpty()) "${historyEntries.size}" else null,
                testTag = "studio_tab_history"
            ),
            ToolSubTabItem(
                key = FlagsStudioSectionTab.ANALYTICS,
                label = "Analytics",
                testTag = "studio_tab_analytics"
            )
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 2.dp)
    ) {
        // 1. Studio Section Switcher (Flags / Favorites / Modified / History / Analytics)
        ToolSubTabStrip(
            tabs = sectionTabs,
            selectedTab = activeSectionTab,
            onSelectTab = { studio.selectSectionTab(it) },
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
        )

        // 2. Sticky Action Bar (Import, Export, Undo, Redo, Select, Presets, Validate, Compare, Settings)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            QuickStudioChip("Import", theme.accent, { showImportDialog = true }, "studio_import_btn")
            QuickStudioChip(
                label = if (backupSessions.isNotEmpty()) "Backups (${backupSessions.size})" else "Backups",
                color = if (activeBackupSessionFilter != null || backupSessions.isNotEmpty()) theme.infoColor else theme.textSecondary,
                onClick = { showBackupsManagerDialog = true },
                testTag = "studio_backups_btn"
            )
            QuickStudioChip("Export", theme.infoColor, { exportDialogConfig = FlagsExportScope.ALL_FLAGS to null }, "studio_export_btn")
            QuickStudioChip(
                label = if (canUndo) "Undo" else "Undo",
                color = if (canUndo) theme.warningColor else theme.textTertiary,
                onClick = { studio.undoLastChange() },
                testTag = "studio_undo_btn"
            )
            QuickStudioChip(
                label = "Redo",
                color = if (canRedo) theme.accent else theme.textTertiary,
                onClick = { studio.redoLastChange() },
                testTag = "studio_redo_btn"
            )
            QuickStudioChip(
                label = if (isSelectionMode) "Selecting (${selectedUniversalCodes.size})" else "Select",
                color = if (isSelectionMode) theme.accent else theme.textSecondary,
                onClick = {
                    if (!isSelectionMode) studio.setSelectionMode(true) else showSelectionDialog = true
                },
                testTag = "studio_select_btn"
            )
            QuickStudioChip("Presets", theme.textSecondary, { showPresetsDialog = true }, "studio_presets_btn")
            QuickStudioChip("Compare", theme.textSecondary, { studio.compareOriginalVsCurrent() }, "studio_compare_btn")
            QuickStudioChip(
                label = if (validationReport?.isValid == false) "Errors (${validationReport?.errorCount})" else "Validate",
                color = if (validationReport?.isValid == false) theme.errorColor else theme.successColor,
                onClick = {
                    studio.revalidateAsync()
                    showValidationDialog = true
                },
                testTag = "studio_validate_btn"
            )
            QuickStudioChip(
                label = if (hasUnsavedDraftChanges) "Save Draft*" else "Save Draft",
                color = if (hasUnsavedDraftChanges) theme.updatedColor else theme.textSecondary,
                onClick = { studio.saveManualDraft() },
                testTag = "studio_save_draft_btn"
            )
            QuickStudioChip("Prefs", theme.textSecondary, { showPrefsDialog = true }, "studio_prefs_btn")
        }

        // Draft Recovery Banner (if interrupted draft detected)
        if (hasRecoverableDraft) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 3.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(theme.warningContainer)
                    .border(1.dp, theme.warningColor, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("draft_recovery_banner"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recover unsaved working draft?",
                    color = theme.textPrimary,
                    fontSize = theme.scaledSp(12f),
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Row {
                    TextButton(onClick = { studio.recoverInterruptedDraft() }) {
                        Text("Recover", color = theme.accent, fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = { studio.dismissDraftRecoveryBanner() }) {
                        Text("Dismiss", color = theme.textSecondary)
                    }
                }
            }
        }

        // Busy Processing Indicator
        if (!busyMessage.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LinearProgressIndicator(
                    color = theme.progressActive,
                    trackColor = theme.progressTrack,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(busyMessage!!, color = theme.textSecondary, fontSize = theme.scaledSp(11f))
            }
        }

        // Bulk Result + Rollback Banner
        lastBulkReport?.let { rep ->
            FlagsBulkResultBanner(
                report = rep,
                onRollback = { studio.rollbackLastBulkOperation() },
                onDismiss = { studio.dismissBulkReport() },
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 3.dp)
            )
        }

        // Active Selection Mode Action Bar
        if (isSelectionMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(theme.accentContainer)
                    .border(1.dp, theme.accentBorder, RoundedCornerShape(8.dp))
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .testTag("selection_action_bar"),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${selectedUniversalCodes.size}U / ${selectedSubKeys.size}S",
                    color = theme.accent,
                    fontWeight = FontWeight.Bold,
                    fontSize = theme.scaledSp(12f)
                )
                QuickStudioChip("Enable", theme.successColor, {
                    studio.prepareBulkOperation("Enable Selected", FlagsBulkActionKind.ENABLE, studio.targetsSelectedFlags())
                }, "sel_act_enable")
                QuickStudioChip("Disable", theme.textPrimary, {
                    studio.prepareBulkOperation("Disable Selected", FlagsBulkActionKind.DISABLE, studio.targetsSelectedFlags())
                }, "sel_act_disable")
                QuickStudioChip("Invert", theme.infoColor, {
                    studio.prepareBulkOperation("Invert Selected", FlagsBulkActionKind.INVERT_BOOLEAN, studio.targetsSelectedFlags())
                }, "sel_act_invert")
                QuickStudioChip("Edit Value", theme.accent, {
                    showBulkEditDialog = true
                }, "sel_act_edit_value")
                QuickStudioChip("Reset", theme.warningColor, {
                    studio.prepareBulkOperation("Reset Selected", FlagsBulkActionKind.RESET, studio.targetsSelectedFlags())
                }, "sel_act_reset")
                QuickStudioChip("Fav", theme.warningColor, {
                    studio.prepareBulkOperation("Favorite Selected", FlagsBulkActionKind.FAVORITE, studio.targetsSelectedFlags())
                }, "sel_act_fav")
                QuickStudioChip("Export", theme.infoColor, {
                    exportDialogConfig = FlagsExportScope.SELECTED to null
                }, "sel_act_export")
                QuickStudioChip("Groups/Range", theme.accent, { showSelectionDialog = true }, "sel_act_groups")
                QuickStudioChip("Done", theme.errorColor, { studio.setSelectionMode(false) }, "sel_act_done")
            }
        }

        // 3. Browser Header (Search Bar, Mapping Source, Filter/Sort Controls)
        if (activeSectionTab == FlagsStudioSectionTab.BROWSER) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
            ) {
                // Rounded Search Field (Preserves flags_search_input testTag)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(theme.searchHeight),
                    shape = RoundedCornerShape(searchRadius),
                    color = searchBg,
                    shadowElevation = if (presetSpec.floatingSearchBar && !theme.config.accessibility.disableDecorativeShadows) 6.dp else 0.dp,
                    border = if (searchCfg.showBorder) {
                        androidx.compose.foundation.BorderStroke(
                            searchCfg.borderWidthDp.coerceIn(0.5f, 3f).dp,
                            if (searchQuery.isNotEmpty() && presetSpec.usesPurpleIndigoBrand) theme.accent else searchBorder
                        )
                    } else null
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = searchCfg.horizontalPaddingDp.coerceIn(8, 24).dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_search),
                            contentDescription = "Search",
                            tint = if (searchQuery.isNotEmpty()) theme.searchHighlight else theme.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Search flags, IDs, sub-flags, values (${searchMode.label})...",
                                    color = theme.textTertiary,
                                    fontFamily = theme.fontInput,
                                    fontSize = theme.scaledSp(searchCfg.textSizeSp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { viewModel.onSearchQueryChanged(it) },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = theme.textPrimary,
                                    fontFamily = theme.fontInput,
                                    fontSize = theme.scaledSp(searchCfg.textSizeSp),
                                    fontWeight = FontWeight.Normal
                                ),
                                cursorBrush = SolidColor(theme.searchHighlight),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        focusManager.clearFocus()
                                        viewModel.executeSearch(searchQuery)
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("flags_search_input")
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { studio.toggleFavoriteSearch(searchQuery) },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = if (favoriteSearches.any { it.equals(searchQuery.trim(), true) }) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                    contentDescription = "Save favorite search",
                                    tint = theme.accent,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                            IconButton(
                                onClick = { viewModel.clearSearch() },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Clear search",
                                    tint = theme.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = { showSearchOptionsBar = !showSearchOptionsBar },
                            modifier = Modifier
                                .size(32.dp)
                                .testTag("toggle_search_filters_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.FilterList,
                                contentDescription = "Toggle search & sort options",
                                tint = if (computedView.isFilteredOrSorted || showSearchOptionsBar) theme.accent else theme.textSecondary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Mapping Source Status & Quick Global Actions Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(theme.cardHover.copy(alpha = if (hasPhoto) 0.9f else theme.cardAlpha))
                        .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(8.dp))
                        .clickable { viewModel.openSourceDialog() }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f, fill = false)) {
                        Icon(imageVector = Icons.Default.Layers, contentDescription = null, tint = theme.accent, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (mappingSource?.isCustom == true) "Custom: " else "Built-in: ",
                            color = theme.textTertiary,
                            fontSize = theme.scaledSp(11.5f)
                        )
                        Text(
                            text = mappingSource?.name ?: "Loading...",
                            color = theme.textPrimary,
                            fontFamily = theme.fontHeading,
                            fontSize = theme.scaledSp(11.5f),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusPill(text = "${mappingSource?.totalFlags ?: 0} flags", color = theme.accent)
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(imageVector = Icons.Default.SwapHoriz, contentDescription = "Switch mapping", tint = theme.textSecondary, modifier = Modifier.size(15.dp))
                    }
                }

                // Expandable Filter / Search Mode / Scope / Sort Strip
                AnimatedVisibility(visible = showSearchOptionsBar || computedView.isFilteredOrSorted) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        // Filter Modes
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            FlagsFilterMode.entries.forEach { fm ->
                                QuickStudioChip(
                                    label = fm.label,
                                    color = if (filterMode == fm) theme.accent else theme.textSecondary,
                                    onClick = { studio.setFilterMode(fm) },
                                    testTag = "filter_mode_${fm.name}"
                                )
                            }
                        }
                        // Search Modes & Scopes
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            FlagsSearchScope.entries.forEach { sc ->
                                QuickStudioChip(
                                    label = "Scope: ${sc.label}",
                                    color = if (searchScope == sc) theme.infoColor else theme.textSecondary,
                                    onClick = { studio.setSearchScope(sc) },
                                    testTag = "search_scope_${sc.name}"
                                )
                            }
                            FlagsSearchMode.entries.forEach { sm ->
                                QuickStudioChip(
                                    label = "Mode: ${sm.label}",
                                    color = if (searchMode == sm) theme.accent else theme.textSecondary,
                                    onClick = { studio.setSearchMode(sm) },
                                    testTag = "search_mode_${sm.name}"
                                )
                            }
                        }
                        // Sort Modes & Bulk Actions for Current View
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            FlagsSortMode.entries.forEach { srt ->
                                QuickStudioChip(
                                    label = "Sort: ${srt.label}",
                                    color = if (sortMode == srt) theme.accent else theme.textSecondary,
                                    onClick = { studio.setSortMode(srt) },
                                    testTag = "sort_mode_${srt.name}"
                                )
                            }
                            if (computedView.isFilteredOrSorted) {
                                QuickStudioChip("Clear All Filters", theme.errorColor, { studio.resetAllFilters() }, "reset_all_filters_btn")
                            }
                        }
                    }
                }

                // Recent & Favorite Search Chips
                if (searchCfg.showRecentSearchChips && searchQuery.isEmpty() && !computedView.isFilteredOrSorted &&
                    (recentSearches.isNotEmpty() || favoriteSearches.isNotEmpty())
                ) {
                    Spacer(modifier = Modifier.height(5.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(vertical = 2.dp)
                    ) {
                        items(items = favoriteSearches, key = { favQ -> "fav_q_$favQ" }) { favQ ->
                            QuickStudioChip("★ $favQ", theme.warningColor, { viewModel.executeSearch(favQ) }, "fav_search_$favQ")
                        }
                        items(items = recentSearches, key = { query -> "rec_q_$query" }) { query ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(searchCfg.chipRadiusDp.coerceIn(4, 24).dp))
                                    .background(theme.cardContainerColor())
                                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(searchCfg.chipRadiusDp.coerceIn(4, 24).dp))
                                    .clickable { viewModel.executeSearch(query) }
                                    .padding(horizontal = 9.dp, vertical = 4.dp)
                            ) {
                                Icon(imageVector = Icons.Default.History, contentDescription = null, tint = theme.textTertiary, modifier = Modifier.size(12.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(text = query, color = theme.textSecondary, fontSize = theme.scaledSp(11f))
                            }
                        }
                    }
                }
            }
        }

        // 4. Main Workspace Content per Studio Section Tab
        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = theme.progressActive, modifier = Modifier.size(40.dp))
                    Spacer(modifier = Modifier.height(14.dp))
                    Text("Loading and indexing MetaConfigs...", color = theme.textSecondary, fontSize = theme.scaledSp(13f))
                }
            }
        } else {
            when (activeSectionTab) {
                FlagsStudioSectionTab.BROWSER -> {
                    if (computedView.isFilteredOrSorted || searchQuery.trim().isNotEmpty()) {
                        StudioFilteredResultsView(
                            listState = searchListState,
                            query = searchQuery,
                            computedView = computedView,
                            isSearching = isComputingQuery,
                            preferences = preferences,
                            expandedFlagCodes = expandedFlags,
                            isSelectionMode = isSelectionMode,
                            selectedUniversalCodes = selectedUniversalCodes,
                            selectedSubKeys = selectedSubKeys,
                            favoriteSubKeys = favoriteSubKeys,
                            onToggleFlag = { viewModel.toggleFlagExpansion(it) },
                            onExpandAllVisible = {
                                viewModel.expandFlags(computedView.displayViews.map { it.flag.code })
                            },
                            onCollapseAll = { viewModel.collapseAllFlags() },
                            onInspectFlag = { f ->
                                studio.markFlagViewed(f.code)
                                inspectedFlag = f
                            },
                            onEnableUniversal = { studio.setUniversalFlagEnabled(it, true) },
                            onDisableUniversal = { studio.setUniversalFlagEnabled(it, false) },
                            onResetUniversal = { studio.resetUniversalFlag(it) },
                            onToggleFavorite = { studio.toggleFavoriteUniversal(it) },
                            onTogglePin = { studio.togglePinUniversal(it) },
                            onToggleSelect = { studio.toggleUniversalSelection(it) },
                            onToggleSubSelect = { u, s -> studio.toggleSubFlagSelection(u, s) },
                            onToggleSubBoolean = { f, sf -> studio.toggleSubFlagBoolean(f, SubFlag(sf.subCode, sf.subName, sf.parentCode, sf.parentName, sf.category)) },
                            onEditSubValue = { f, sf -> editingSubPair = f to sf },
                            onResetSub = { f, sf -> studio.resetSubFlag(f, sf.subCode, sf.subName) },
                            onToggleFavoriteSub = { f, sf -> studio.toggleFavoriteSubFlag(f.code, sf.subCode) },
                            onCopyUniversalName = { viewModel.copyUniversalFlagName(it) },
                            onCopyUniversalCode = { viewModel.copyUniversalFlagCode(it) },
                            onCopySubName = { sf -> studio.copyRawText(sf.subName, "Copied sub-flag name") },
                            onCopySubCode = { sf -> studio.copyRawText(sf.subCode, "Copied sub-flag code") },
                            onShareFlag = { viewModel.shareUniversalFlag(it) },
                            onShareSubFlag = { sf -> studio.shareFileContent("${sf.subCode}.txt", "${sf.subName} (${sf.subCode})", "text/plain", "Share Sub-Flag") },
                            onEnableVisible = {
                                studio.prepareBulkOperation("Enable Visible Flags", FlagsBulkActionKind.ENABLE, studio.targetsVisibleFlags())
                            },
                            onDisableVisible = {
                                studio.prepareBulkOperation("Disable Visible Flags", FlagsBulkActionKind.DISABLE, studio.targetsVisibleFlags())
                            },
                            onEnableFiltered = {
                                studio.prepareBulkOperation("Enable All Filtered Flags", FlagsBulkActionKind.ENABLE, studio.targetsFilteredFlags())
                            },
                            onDisableFiltered = {
                                studio.prepareBulkOperation("Disable All Filtered Flags", FlagsBulkActionKind.DISABLE, studio.targetsFilteredFlags())
                            },
                            onLoadMore = { studio.loadMoreQueryResults() }
                        )
                    } else {
                        StudioCategoriesBrowserView(
                            listState = categoriesListState,
                            categories = categories,
                            expandedCategoryIds = expandedCategories,
                            expandedFlagCodes = expandedFlags,
                            categoryFlagsMap = categoryFlagsMap,
                            categoryDisplayLimits = categoryDisplayLimits,
                            preferences = preferences,
                            isSelectionMode = isSelectionMode,
                            selectedUniversalCodes = selectedUniversalCodes,
                            selectedSubKeys = selectedSubKeys,
                            favoriteUniversalCodes = favoriteUniversalCodes,
                            favoriteSubKeys = favoriteSubKeys,
                            pinnedCodes = pinnedCodes,
                            favoriteLabels = favoriteLabels,
                            favoriteNotes = favoriteNotes,
                            categoryOverrides = categoryOverrides,
                            newFlagCodes = newFlagCodes,
                            workingEdits = workingEdits,
                            baselineMap = baselineMap,
                            universalProvenance = universalProvenance,
                            subProvenance = subProvenance,
                            buildRuntimeView = { studio.buildRuntimeView(it) },
                            onToggleCategory = { viewModel.toggleCategory(it) },
                            onLoadMoreCategory = { viewModel.loadMoreCategoryFlags(it) },
                            onExpandAllVisible = {
                                val visibleCodes = expandedCategories.flatMap { catId ->
                                    val list = categoryFlagsMap[catId].orEmpty()
                                    val lim = categoryDisplayLimits[catId] ?: 60
                                    list.take(lim).map { it.code }
                                }
                                viewModel.expandFlags(visibleCodes)
                            },
                            onCollapseAll = { viewModel.collapseAllFlags() },
                            onEnableAllGlobal = {
                                studio.prepareBulkOperation("Enable All Flags", FlagsBulkActionKind.ENABLE, studio.targetsAllFlags())
                            },
                            onDisableAllGlobal = {
                                studio.prepareBulkOperation("Disable All Flags", FlagsBulkActionKind.DISABLE, studio.targetsAllFlags())
                            },
                            onEnableNewFlags = {
                                studio.prepareBulkOperation("Enable New Flags", FlagsBulkActionKind.ENABLE, studio.targetsNewFlags())
                            },
                            onDisableNewFlags = {
                                studio.prepareBulkOperation("Disable New Flags", FlagsBulkActionKind.DISABLE, studio.targetsNewFlags())
                            },
                            onResetAllGlobal = {
                                studio.prepareBulkOperation("Reset All Modified Flags", FlagsBulkActionKind.RESET, studio.targetsModifiedFlags())
                            },
                            onRestoreOriginal = { studio.restoreOriginalConfiguration() },
                            onEnableCategory = { cat ->
                                studio.prepareBulkOperation("Enable $cat", FlagsBulkActionKind.ENABLE, studio.targetsCategory(cat))
                            },
                            onDisableCategory = { cat ->
                                studio.prepareBulkOperation("Disable $cat", FlagsBulkActionKind.DISABLE, studio.targetsCategory(cat))
                            },
                            onResetCategory = { cat ->
                                studio.prepareBulkOperation("Reset $cat", FlagsBulkActionKind.RESET, studio.targetsCategory(cat))
                            },
                            onSelectCategory = { cat -> studio.selectCategoryFlags(cat) },
                            onFavoriteCategory = { cat ->
                                studio.prepareBulkOperation("Favorite $cat", FlagsBulkActionKind.FAVORITE, studio.targetsCategory(cat))
                            },
                            onExportCategory = { cat -> exportDialogConfig = FlagsExportScope.CATEGORY to cat },
                            onToggleFlag = { viewModel.toggleFlagExpansion(it) },
                            onInspectFlag = { f ->
                                studio.markFlagViewed(f.code)
                                inspectedFlag = f
                            },
                            onEnableUniversal = { studio.setUniversalFlagEnabled(it, true) },
                            onDisableUniversal = { studio.setUniversalFlagEnabled(it, false) },
                            onResetUniversal = { studio.resetUniversalFlag(it) },
                            onToggleFavorite = { studio.toggleFavoriteUniversal(it) },
                            onTogglePin = { studio.togglePinUniversal(it) },
                            onToggleSelect = { studio.toggleUniversalSelection(it) },
                            onToggleSubSelect = { u, s -> studio.toggleSubFlagSelection(u, s) },
                            onToggleSubBoolean = { f, sf -> studio.toggleSubFlagBoolean(f, SubFlag(sf.subCode, sf.subName, sf.parentCode, sf.parentName, sf.category)) },
                            onEditSubValue = { f, sf -> editingSubPair = f to sf },
                            onResetSub = { f, sf -> studio.resetSubFlag(f, sf.subCode, sf.subName) },
                            onToggleFavoriteSub = { f, sf -> studio.toggleFavoriteSubFlag(f.code, sf.subCode) },
                            onCopyUniversalName = { viewModel.copyUniversalFlagName(it) },
                            onCopyUniversalCode = { viewModel.copyUniversalFlagCode(it) },
                            onCopySubName = { sf -> studio.copyRawText(sf.subName, "Copied sub-flag name") },
                            onCopySubCode = { sf -> studio.copyRawText(sf.subCode, "Copied sub-flag code") },
                            onShareFlag = { viewModel.shareUniversalFlag(it) },
                            onShareSubFlag = { sf -> studio.shareFileContent("${sf.subCode}.txt", "${sf.subName} (${sf.subCode})", "text/plain", "Share Sub-Flag") }
                        )
                    }
                }
                FlagsStudioSectionTab.FAVORITES -> {
                    FlagsFavoritesView(
                        favoriteViews = computedView.favoriteViews,
                        pinnedCodes = pinnedCodes,
                        recentlyViewedCodes = recentlyViewedCodes,
                        recentlyEnabledCodes = recentlyEnabledCodes,
                        recentlyDisabledCodes = recentlyDisabledCodes,
                        recentlyResetCodes = recentlyResetCodes,
                        preferences = preferences,
                        expandedFlagCodes = expandedFlags,
                        selectedUniversalCodes = selectedUniversalCodes,
                        selectedSubKeys = selectedSubKeys,
                        favoriteSubKeys = favoriteSubKeys,
                        isSelectionMode = isSelectionMode,
                        onToggleExpand = { viewModel.toggleFlagExpansion(it) },
                        onInspectFlag = { f ->
                            studio.markFlagViewed(f.code)
                            inspectedFlag = f
                        },
                        onEnableUniversal = { studio.setUniversalFlagEnabled(it, true) },
                        onDisableUniversal = { studio.setUniversalFlagEnabled(it, false) },
                        onResetUniversal = { studio.resetUniversalFlag(it) },
                        onToggleFavorite = { studio.toggleFavoriteUniversal(it) },
                        onTogglePin = { studio.togglePinUniversal(it) },
                        onToggleSelect = { studio.toggleUniversalSelection(it) },
                        onToggleSubSelect = { u, s -> studio.toggleSubFlagSelection(u, s) },
                        onToggleSubBoolean = { f, sf -> studio.toggleSubFlagBoolean(f, SubFlag(sf.subCode, sf.subName, sf.parentCode, sf.parentName, sf.category)) },
                        onEditSubValue = { f, sf -> editingSubPair = f to sf },
                        onResetSub = { f, sf -> studio.resetSubFlag(f, sf.subCode, sf.subName) },
                        onToggleFavoriteSub = { f, sf -> studio.toggleFavoriteSubFlag(f.code, sf.subCode) },
                        onCopyText = { txt, msg -> studio.copyRawText(txt, msg) },
                        onShareText = { txt, title -> studio.shareFileContent("flag_share.txt", txt, "text/plain", title) },
                        onExportFavorites = {
                            val json = studio.exportFavoritesBundleJson()
                            pendingExportContent = json
                            pendingExportLabel = "Favorites Bundle"
                            safCreateDocLauncher.launch("metatools_favorites.json")
                        },
                        onImportFavorites = { showImportDialog = true },
                        onBulkEnableFavorites = {
                            studio.prepareBulkOperation("Enable Favorites", FlagsBulkActionKind.ENABLE, studio.targetsFavorites())
                        },
                        onBulkDisableFavorites = {
                            studio.prepareBulkOperation("Disable Favorites", FlagsBulkActionKind.DISABLE, studio.targetsFavorites())
                        },
                        onOpenCodeByInspector = { code ->
                            allFlags.firstOrNull { it.code == code }?.let { inspectedFlag = it }
                        }
                    )
                }
                FlagsStudioSectionTab.RECENTLY_MODIFIED -> {
                    FlagsRecentlyModifiedView(
                        modifiedViews = computedView.recentlyModifiedViews,
                        preferences = preferences,
                        expandedFlagCodes = expandedFlags,
                        selectedUniversalCodes = selectedUniversalCodes,
                        selectedSubKeys = selectedSubKeys,
                        favoriteSubKeys = favoriteSubKeys,
                        isSelectionMode = isSelectionMode,
                        onToggleExpand = { viewModel.toggleFlagExpansion(it) },
                        onInspectFlag = { f ->
                            studio.markFlagViewed(f.code)
                            inspectedFlag = f
                        },
                        onEnableUniversal = { studio.setUniversalFlagEnabled(it, true) },
                        onDisableUniversal = { studio.setUniversalFlagEnabled(it, false) },
                        onResetUniversal = { studio.resetUniversalFlag(it) },
                        onToggleFavorite = { studio.toggleFavoriteUniversal(it) },
                        onTogglePin = { studio.togglePinUniversal(it) },
                        onToggleSelect = { studio.toggleUniversalSelection(it) },
                        onToggleSubSelect = { u, s -> studio.toggleSubFlagSelection(u, s) },
                        onToggleSubBoolean = { f, sf -> studio.toggleSubFlagBoolean(f, SubFlag(sf.subCode, sf.subName, sf.parentCode, sf.parentName, sf.category)) },
                        onEditSubValue = { f, sf -> editingSubPair = f to sf },
                        onResetSub = { f, sf -> studio.resetSubFlag(f, sf.subCode, sf.subName) },
                        onToggleFavoriteSub = { f, sf -> studio.toggleFavoriteSubFlag(f.code, sf.subCode) },
                        onCopyText = { txt, msg -> studio.copyRawText(txt, msg) },
                        onShareText = { txt, title -> studio.shareFileContent("flag_share.txt", txt, "text/plain", title) },
                        onCompareOriginalVsCurrent = { studio.compareOriginalVsCurrent() },
                        onResetAllModified = {
                            studio.prepareBulkOperation("Reset All Modified", FlagsBulkActionKind.RESET, studio.targetsModifiedFlags())
                        },
                        onExportModified = { exportDialogConfig = FlagsExportScope.MODIFIED to null }
                    )
                }
                FlagsStudioSectionTab.HISTORY -> {
                    FlagsHistoryView(
                        historyEntries = historyEntries,
                        savedFilterOp = savedHistoryFilterOp,
                        snapshots = snapshots,
                        canUndo = canUndo,
                        canRedo = canRedo,
                        confirmClearHistory = preferences.confirmClearHistory,
                        onUndo = { studio.undoLastChange() },
                        onRedo = { studio.redoLastChange() },
                        onSaveFilterOp = { studio.saveHistoryFilterOp(it) },
                        onRevertEntry = { studio.undoSpecificSubFlagHistoryEntry(it) },
                        onVerifyIntegrity = { studio.verifyHistoryIntegrity() },
                        onClearHistory = { studio.clearHistoryConfirmed() },
                        onCreateSnapshot = { studio.createSnapshot(it) },
                        onRestoreSnapshot = { studio.restoreSnapshot(it) },
                        onCompareSnapshot = { studio.compareSnapshotToCurrent(it) },
                        onExportHistory = {
                            val txt = FlagsStudioEngine.exportHistoryReport(historyEntries)
                            pendingExportContent = txt
                            pendingExportLabel = "History Report"
                            safCreateDocLauncher.launch("metatools_flag_history.txt")
                        }
                    )
                }
                FlagsStudioSectionTab.ANALYTICS -> {
                    FlagsAnalyticsView(
                        analytics = analyticsReport,
                        onRefreshAnalytics = { studio.refreshAnalyticsAsync() },
                        onExportAnalytics = {
                            analyticsReport?.let { rep ->
                                val txt = FlagsStudioEngine.exportAnalyticsReportText(rep)
                                pendingExportContent = txt
                                pendingExportLabel = "Analytics Report"
                                safCreateDocLauncher.launch("metatools_flags_analytics.txt")
                            }
                        },
                        onJumpToCategory = { cat ->
                            studio.setCategoryFilter(cat)
                            studio.selectSectionTab(FlagsStudioSectionTab.BROWSER)
                        }
                    )
                }
            }
        }
    }

    // Preset 2 (Floating UI) Quick Actions FAB Menu — strictly no-op in Preset 1 & Preset 3
    if (presetSpec.showFabMenus) {
        FloatingActionMenuFab(
            expanded = fabMenuExpanded,
            onToggleExpanded = { fabMenuExpanded = !fabMenuExpanded },
            mainLabel = "Actions",
            items = listOf(
                FloatingMenuItem(
                    label = "Enable All Flags",
                    icon = Icons.Default.CheckCircle,
                    tint = theme.successColor,
                    testTag = "fab_enable_all_flags"
                ) {
                    studio.prepareBulkOperation("Enable All Flags", FlagsBulkActionKind.ENABLE, studio.targetsAllFlags())
                },
                FloatingMenuItem(
                    label = "Disable All Flags",
                    icon = Icons.Default.DoNotDisturbOn,
                    tint = theme.textSecondary,
                    testTag = "fab_disable_all_flags"
                ) {
                    studio.prepareBulkOperation("Disable All Flags", FlagsBulkActionKind.DISABLE, studio.targetsAllFlags())
                },
                FloatingMenuItem(
                    label = "Reset Modified (${workingEdits.size})",
                    icon = Icons.Default.RestartAlt,
                    tint = theme.warningColor,
                    testTag = "fab_reset_modified_flags"
                ) {
                    studio.prepareBulkOperation("Reset All Modified Flags", FlagsBulkActionKind.RESET, studio.targetsModifiedFlags())
                },
                FloatingMenuItem(
                    label = "Restore Original",
                    icon = Icons.Default.History,
                    tint = theme.errorColor,
                    testTag = "fab_restore_original_flags"
                ) {
                    studio.restoreOriginalConfiguration()
                },
                FloatingMenuItem(
                    label = "Collapse All",
                    icon = Icons.Default.UnfoldLess,
                    tint = theme.secondary,
                    testTag = "fab_collapse_all_flags"
                ) {
                    viewModel.collapseAllFlags()
                }
            ),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 14.dp)
        )
    }
    }

    // ==================== DIALOGS & SHEETS ====================

    inspectedFlag?.let { uFlag ->
        val runtimeView = remember(
            uFlag,
            baselineMap,
            workingEdits,
            favoriteUniversalCodes,
            favoriteSubKeys,
            pinnedCodes,
            favoriteLabels,
            favoriteNotes,
            categoryOverrides,
            newFlagCodes,
            universalProvenance[uFlag.code],
            subProvenance
        ) {
            studio.buildRuntimeView(uFlag)
        }
        FlagsInspectorSheet(
            runtimeView = runtimeView,
            allCategories = allCategoryNames,
            historyEntries = historyEntries,
            favoriteSubKeys = favoriteSubKeys,
            onDismiss = { inspectedFlag = null },
            onEnableAllCompatible = { studio.setUniversalFlagEnabled(uFlag, true) },
            onDisableAllCompatible = { studio.setUniversalFlagEnabled(uFlag, false) },
            onInvertBooleans = {
                studio.prepareBulkOperation("Invert Booleans on ${uFlag.name}", FlagsBulkActionKind.INVERT_BOOLEAN, listOf(uFlag))
            },
            onResetAll = { studio.resetUniversalFlag(uFlag) },
            onToggleFavorite = { studio.toggleFavoriteUniversal(uFlag.code) },
            onTogglePin = { studio.togglePinUniversal(uFlag.code) },
            onReassignCategory = { cat -> studio.reassignFlagCategory(uFlag.code, cat) },
            onRestoreOriginalCategory = { studio.restoreOriginalCategory(uFlag.code) },
            onToggleSubBoolean = { sf -> studio.toggleSubFlagBoolean(uFlag, SubFlag(sf.subCode, sf.subName, sf.parentCode, sf.parentName, sf.category)) },
            onEditSubFlag = { sf -> editingSubPair = uFlag to sf },
            onResetSubFlag = { sf -> studio.resetSubFlag(uFlag, sf.subCode, sf.subName) },
            onToggleFavoriteSub = { sf -> studio.toggleFavoriteSubFlag(uFlag.code, sf.subCode) },
            onCopyText = { txt, msg -> studio.copyRawText(txt, msg) },
            onShareText = { txt, title -> studio.shareFileContent("${uFlag.code}_details.txt", txt, "text/plain", title) },
            onSaveFavoriteMeta = { lbl, note -> studio.updateFavoriteMetadata(uFlag.code, lbl, note) }
        )
    }

    editingSubPair?.let { (uFlag, sf) ->
        FlagsSubFlagEditorDialog(
            universalFlag = uFlag,
            subState = sf,
            historyEntries = historyEntries,
            onDismiss = { editingSubPair = null },
            onSave = { t, raw -> studio.editSubFlagTypedValue(uFlag, sf.subCode, sf.subName, t, raw) },
            onReset = { studio.resetSubFlag(uFlag, sf.subCode, sf.subName) },
            onCopyText = { txt, msg -> studio.copyRawText(txt, msg) }
        )
    }

    pendingBulkPreview?.let { preview ->
        FlagsBulkConfirmDialog(
            preview = preview,
            onConfirm = { studio.confirmAndExecutePendingBulk() },
            onDismiss = { studio.dismissBulkPreview() }
        )
    }

    if (showImportDialog) {
        FlagsImportMergeDialog(
            importPreview = importPreview,
            canRollbackImport = canRollbackImport,
            allCategories = allCategoryNames,
            currentCategoryFilter = categoryFilter,
            onPickSafFile = { safImportLauncher.launch(arrayOf("application/json", "text/*", "*/*")) },
            onLoadClipboard = { studio.previewImportFromClipboard() },
            onParseRawJson = { studio.previewImportFromRawJson(it, "Pasted Config JSON") },
            onApplyMerge = { mode, sc, cat, fav, selKeys ->
                studio.applyImportPreview(mode, sc, cat, fav, selKeys)
                showImportDialog = false
            },
            onRollbackLastImport = { studio.rollbackLastImport() },
            onClearPreview = { studio.dismissImportPreview() },
            onDismiss = { showImportDialog = false }
        )
    }

    if (showBackupsManagerDialog) {
        BackupProvenanceManagerDialog(
            sessions = backupSessions,
            universalProvenance = universalProvenance,
            subProvenance = subProvenance,
            activeSessionFilterId = activeBackupSessionFilter,
            activeFilterMode = filterMode,
            selectedUniversalCount = selectedUniversalCodes.size,
            onSelectFilterMode = { fm -> studio.setFilterMode(fm) },
            onSelectSessionFilter = { sessId -> studio.setBackupSessionFilter(sessId) },
            onClearSelectedProvenance = { studio.clearSelectedProvenance(selectedUniversalCodes) },
            onClearSessionProvenance = { sessId -> studio.clearSessionProvenance(sessId) },
            onClearAllProvenance = { studio.clearAllProvenance() },
            onDismiss = { showBackupsManagerDialog = false }
        )
    }

    exportDialogConfig?.let { (initScope, initCat) ->
        FlagsExportShareDialog(
            allCategories = allCategoryNames,
            initialScope = initScope,
            initialCategory = initCat,
            blockOnValidationError = preferences.blockExportOnValidationError,
            validationReport = validationReport,
            buildPayload = { sc, fmt, cat -> studio.buildExportPayload(sc, fmt, cat) },
            onExportToSaf = { fileName, _, content ->
                pendingExportContent = content
                pendingExportLabel = fileName
                safCreateDocLauncher.launch(fileName)
                exportDialogConfig = null
            },
            onShareFile = { fileName, content, mime, title ->
                studio.shareFileContent(fileName, content, mime, title)
            },
            onCopyText = { txt, msg -> studio.copyRawText(txt, msg) },
            onRevalidate = { studio.revalidateAsync() },
            onDismiss = { exportDialogConfig = null }
        )
    }

    comparisonReport?.let { rep ->
        FlagsComparisonReportDialog(
            report = rep,
            onCompareWithFile = { safCompareLauncher.launch(arrayOf("application/json", "text/*", "*/*")) },
            onExportReport = { name, _, content ->
                pendingExportContent = content
                pendingExportLabel = name
                safCreateDocLauncher.launch(name)
            },
            onShareReport = { txt, title -> studio.shareFileContent("comparison_report.txt", txt, "text/plain", title) },
            onDismiss = { studio.clearComparisonReport() }
        )
    }

    if (showValidationDialog && validationReport != null) {
        FlagsValidationReportDialog(
            report = validationReport!!,
            onRevalidate = { studio.revalidateAsync() },
            onShareReport = { txt, title -> studio.shareFileContent("validation_report.txt", txt, "text/plain", title) },
            onDismiss = { showValidationDialog = false }
        )
    }

    if (showPresetsDialog) {
        FlagsPresetsDialog(
            presets = filterPresets,
            recentPresetIds = recentPresetIds,
            onApplyPreset = { studio.applyFilterPreset(it) },
            onSaveCurrentAsPreset = { studio.saveCurrentAsFilterPreset(it) },
            onToggleFavoritePreset = { studio.toggleFavoriteFilterPreset(it) },
            onDuplicatePreset = { studio.duplicateFilterPreset(it) },
            onRenamePreset = { id, n -> studio.renameFilterPreset(id, n) },
            onDeletePreset = { studio.deleteFilterPreset(it) },
            onSharePresetJson = { json -> studio.copyRawText(json, "Copied preset JSON") },
            onImportPresetJson = { studio.importFilterPresetFromJson(it) },
            onDismiss = { showPresetsDialog = false }
        )
    }

    if (showSelectionDialog) {
        FlagsSelectionGroupsAndRangeDialog(
            selectedCount = selectedUniversalCodes.size,
            groups = selectionGroups,
            onSelectAll = { studio.selectAllFlags() },
            onSelectVisible = { studio.selectVisibleFlags() },
            onSelectFavorites = { studio.selectAllFavorites() },
            onSelectModified = { studio.selectAllModified() },
            onSelectNew = { studio.selectAllNew() },
            onInvertSelection = { studio.invertSelection() },
            onDeselectAll = { studio.deselectAll() },
            onSelectByStableIdRange = { s, e -> studio.selectByStableIdRange(s, e) },
            onSelectByIndexRange = { s, e -> studio.selectByNumberRange(s, e) },
            onSaveGroup = { studio.saveSelectionGroup(it) },
            onRestoreGroup = { studio.restoreSelectionGroup(it) },
            onDeleteGroup = { studio.deleteSelectionGroup(it) },
            onDismiss = { showSelectionDialog = false }
        )
    }

    if (showBulkEditDialog) {
        FlagsBulkEditValueDialog(
            selectedUniversalCount = selectedUniversalCodes.size,
            selectedSubCount = selectedSubKeys.size,
            onApply = { targetType, rawVal ->
                studio.prepareBulkOperation(
                    title = "Bulk Edit Selected (${targetType.shortTag})",
                    actionKind = FlagsBulkActionKind.EDIT_VALUE,
                    targetFlags = studio.targetsSelectedFlags(),
                    editValueText = rawVal,
                    editValueType = targetType
                )
            },
            onDismiss = { showBulkEditDialog = false }
        )
    }

    if (showPrefsDialog) {
        FlagsStudioPreferencesDialog(
            preferences = preferences,
            onUpdatePreferences = { studio.updatePreferences(it) },
            onLoadLastDraft = { studio.recoverInterruptedDraft() },
            onRestoreOriginal = { studio.restoreOriginalConfiguration() },
            onDismiss = { showPrefsDialog = false }
        )
    }
}

@Composable
private fun StudioCategoriesBrowserView(
    listState: LazyListState,
    categories: List<FlagCategory>,
    expandedCategoryIds: Set<String>,
    expandedFlagCodes: Set<String>,
    categoryFlagsMap: Map<String, List<UniversalFlag>>,
    categoryDisplayLimits: Map<String, Int>,
    preferences: FlagsStudioPreferences,
    isSelectionMode: Boolean,
    selectedUniversalCodes: Set<String>,
    selectedSubKeys: Set<String>,
    favoriteUniversalCodes: Set<String>,
    favoriteSubKeys: Set<String>,
    pinnedCodes: Set<String>,
    favoriteLabels: Map<String, String>,
    favoriteNotes: Map<String, String>,
    categoryOverrides: Map<String, String>,
    newFlagCodes: Set<String>,
    workingEdits: Map<String, WorkingSubEdit>,
    baselineMap: Map<String, Map<String, BaselineSubParam>>,
    universalProvenance: Map<String, BackupProvenanceRecord>,
    subProvenance: Map<String, BackupProvenanceRecord>,
    buildRuntimeView: (UniversalFlag) -> UniversalFlagRuntimeView,
    onToggleCategory: (String) -> Unit,
    onLoadMoreCategory: (String) -> Unit,
    onExpandAllVisible: () -> Unit,
    onCollapseAll: () -> Unit,
    onEnableAllGlobal: () -> Unit,
    onDisableAllGlobal: () -> Unit,
    onEnableNewFlags: () -> Unit,
    onDisableNewFlags: () -> Unit,
    onResetAllGlobal: () -> Unit,
    onRestoreOriginal: () -> Unit,
    onEnableCategory: (String) -> Unit,
    onDisableCategory: (String) -> Unit,
    onResetCategory: (String) -> Unit,
    onSelectCategory: (String) -> Unit,
    onFavoriteCategory: (String) -> Unit,
    onExportCategory: (String) -> Unit,
    onToggleFlag: (String) -> Unit,
    onInspectFlag: (UniversalFlag) -> Unit,
    onEnableUniversal: (UniversalFlag) -> Unit,
    onDisableUniversal: (UniversalFlag) -> Unit,
    onResetUniversal: (UniversalFlag) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onToggleSelect: (String) -> Unit,
    onToggleSubSelect: (String, String) -> Unit,
    onToggleSubBoolean: (UniversalFlag, SubFlagRuntimeState) -> Unit,
    onEditSubValue: (UniversalFlag, SubFlagRuntimeState) -> Unit,
    onResetSub: (UniversalFlag, SubFlagRuntimeState) -> Unit,
    onToggleFavoriteSub: (UniversalFlag, SubFlagRuntimeState) -> Unit,
    onCopyUniversalName: (UniversalFlag) -> Unit,
    onCopyUniversalCode: (UniversalFlag) -> Unit,
    onCopySubName: (SubFlagRuntimeState) -> Unit,
    onCopySubCode: (SubFlagRuntimeState) -> Unit,
    onShareFlag: (UniversalFlag) -> Unit,
    onShareSubFlag: (SubFlagRuntimeState) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    val uiGov = com.example.data.ui.LocalUiGovernance.current
    val displayedCategories = remember(categories, uiGov.hiddenFlagCategoryIds, uiGov.categorySortAlphabetical) {
        val filtered = categories.filter { it.name !in uiGov.hiddenFlagCategoryIds }
        if (uiGov.categorySortAlphabetical) {
            filtered.sortedBy { it.name.lowercase(java.util.Locale.ROOT) }
        } else filtered
    }
    val scope = rememberCoroutineScope()
    val showToTop by remember { derivedStateOf { listState.firstVisibleItemIndex > 4 } }

    Box(modifier = modifier.fillMaxSize()) {
        val browserSpec = LocalAppUiPresetSpec.current
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("categories_list"),
            contentPadding = PaddingValues(
                start = 14.dp,
                end = 14.dp,
                top = 6.dp,
                bottom = if (browserSpec.showFabMenus) 84.dp else 12.dp
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Global Quick Control Bar
            item(key = "global_flag_controls_bar") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QuickStudioChip("Enable All Flags", theme.successColor, onEnableAllGlobal, "global_enable_all_btn")
                    QuickStudioChip("Disable All Flags", theme.textSecondary, onDisableAllGlobal, "global_disable_all_btn")
                    if (expandedCategoryIds.isNotEmpty()) {
                        QuickStudioChip("Expand All", theme.infoColor, onExpandAllVisible, "global_expand_all_btn")
                    }
                    if (expandedFlagCodes.isNotEmpty()) {
                        QuickStudioChip("Collapse All", theme.textSecondary, onCollapseAll, "global_collapse_all_btn")
                    }
                    if (newFlagCodes.isNotEmpty()) {
                        QuickStudioChip("Enable New (${newFlagCodes.size})", theme.successColor, onEnableNewFlags, "global_enable_new_btn")
                        QuickStudioChip("Disable New", theme.textSecondary, onDisableNewFlags, "global_disable_new_btn")
                    }
                    if (workingEdits.isNotEmpty()) {
                        QuickStudioChip("Reset All (${workingEdits.size})", theme.warningColor, onResetAllGlobal, "global_reset_all_btn")
                        QuickStudioChip("Restore Original", theme.errorColor, onRestoreOriginal, "global_restore_orig_btn")
                    }
                }
            }

            if (uiGov.hiddenFlagCategoryIds.isNotEmpty()) {
                item(key = "hidden_categories_notice") {
                    Text(
                        text = "${uiGov.hiddenFlagCategoryIds.size} flag categor${if (uiGov.hiddenFlagCategoryIds.size == 1) "y" else "ies"} hidden via Settings → Categories Management (data preserved).",
                        color = theme.textTertiary,
                        fontSize = theme.scaledSp(11f),
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
            }
            displayedCategories.forEach { category ->
                val isExpanded = expandedCategoryIds.contains(category.id)
                val allFlags = categoryFlagsMap[category.id]

                item(key = "cat_hdr_${category.id}") {
                    CategoryHeaderCard(
                        category = category,
                        isExpanded = isExpanded,
                        isLoadingFlags = isExpanded && allFlags == null,
                        isEmptyAfterLoad = isExpanded && allFlags != null && allFlags.isEmpty(),
                        onToggleCategory = { onToggleCategory(category.id) }
                    )
                }

                if (isExpanded && !allFlags.isNullOrEmpty()) {
                    item(key = "cat_actions_${category.id}") {
                        CategoryActionsRow(
                            categoryName = category.name,
                            onEnableCategory = { onEnableCategory(category.name) },
                            onDisableCategory = { onDisableCategory(category.name) },
                            onResetCategory = { onResetCategory(category.name) },
                            onSelectCategory = { onSelectCategory(category.name) },
                            onFavoriteCategory = { onFavoriteCategory(category.name) },
                            onExportCategory = { onExportCategory(category.name) }
                        )
                    }

                    val limit = categoryDisplayLimits[category.id] ?: 60
                    val visibleSlice = if (allFlags.size <= limit) allFlags else allFlags.take(limit)

                    items(
                        items = visibleSlice,
                        key = { flag -> "cat_flag_${category.id}_${flag.code}_${flag.name}" }
                    ) { flag ->
                        val flagCode = flag.code
                        val flagEdit = workingEdits[flagCode]
                        val flagIsFav = favoriteUniversalCodes.contains(flagCode)
                        val flagIsPinned = pinnedCodes.contains(flagCode)
                        val flagFavLabel = favoriteLabels[flagCode]
                        val flagFavNote = favoriteNotes[flagCode]
                        val flagCatOverride = categoryOverrides[flagCode]
                        val flagIsNew = newFlagCodes.contains(flagCode)
                        val flagProv = universalProvenance[flagCode]
                        val runtimeView = remember(
                            flag,
                            baselineMap[flagCode],
                            flagEdit,
                            flagIsFav,
                            flagIsPinned,
                            flagFavLabel,
                            flagFavNote,
                            flagCatOverride,
                            flagIsNew,
                            flagProv,
                            favoriteSubKeys,
                            subProvenance
                        ) {
                            buildRuntimeView(flag)
                        }
                        FlagsStudioCard(
                            runtimeView = runtimeView,
                            preferences = preferences,
                            isExpanded = expandedFlagCodes.contains(flag.code),
                            isSelectionMode = isSelectionMode,
                            isSelected = selectedUniversalCodes.contains(flag.code),
                            selectedSubKeys = selectedSubKeys,
                            favoriteSubKeys = favoriteSubKeys,
                            onToggleExpand = { onToggleFlag(flag.code) },
                            onToggleSelect = { onToggleSelect(flag.code) },
                            onToggleSubSelect = { s -> onToggleSubSelect(flag.code, s) },
                            onEnableUniversal = { onEnableUniversal(flag) },
                            onDisableUniversal = { onDisableUniversal(flag) },
                            onResetUniversal = { onResetUniversal(flag) },
                            onToggleFavorite = { onToggleFavorite(flag.code) },
                            onTogglePin = { onTogglePin(flag.code) },
                            onInspect = { onInspectFlag(flag) },
                            onToggleSubBoolean = { sf -> onToggleSubBoolean(flag, sf) },
                            onEditSubValue = { sf -> onEditSubValue(flag, sf) },
                            onResetSub = { sf -> onResetSub(flag, sf) },
                            onToggleFavoriteSub = { sf -> onToggleFavoriteSub(flag, sf) },
                            onCopyUniversalName = { onCopyUniversalName(flag) },
                            onCopyUniversalCode = { onCopyUniversalCode(flag) },
                            onCopySubName = onCopySubName,
                            onCopySubCode = onCopySubCode,
                            onShareFlag = { onShareFlag(flag) },
                            onShareSubFlag = onShareSubFlag,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }

                    if (visibleSlice.size < allFlags.size) {
                        item(key = "cat_more_${category.id}") {
                            OutlinedButton(
                                onClick = { onLoadMoreCategory(category.id) },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = theme.accent),
                                shape = RoundedCornerShape(theme.buttonRadius),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp)
                                    .testTag("load_more_cat_${category.id}")
                            ) {
                                Text(
                                    text = "Show more (${visibleSlice.size} of ${allFlags.size})",
                                    fontFamily = theme.fontButton,
                                    fontSize = theme.scaledSp(12.5f),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showToTop) {
            SmallFloatingActionButton(
                onClick = { scope.launch { listState.animateScrollToItem(0) } },
                containerColor = theme.accent,
                contentColor = theme.onAccent,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("scroll_to_beginning_btn")
            ) {
                Icon(Icons.Default.ArrowUpward, contentDescription = "Jump to top")
            }
        }
    }
}

@Composable
private fun StudioFilteredResultsView(
    listState: LazyListState,
    query: String,
    computedView: FlagsStudioComputedView,
    isSearching: Boolean,
    preferences: FlagsStudioPreferences,
    expandedFlagCodes: Set<String>,
    isSelectionMode: Boolean,
    selectedUniversalCodes: Set<String>,
    selectedSubKeys: Set<String>,
    favoriteSubKeys: Set<String>,
    onToggleFlag: (String) -> Unit,
    onExpandAllVisible: () -> Unit,
    onCollapseAll: () -> Unit,
    onInspectFlag: (UniversalFlag) -> Unit,
    onEnableUniversal: (UniversalFlag) -> Unit,
    onDisableUniversal: (UniversalFlag) -> Unit,
    onResetUniversal: (UniversalFlag) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onToggleSelect: (String) -> Unit,
    onToggleSubSelect: (String, String) -> Unit,
    onToggleSubBoolean: (UniversalFlag, SubFlagRuntimeState) -> Unit,
    onEditSubValue: (UniversalFlag, SubFlagRuntimeState) -> Unit,
    onResetSub: (UniversalFlag, SubFlagRuntimeState) -> Unit,
    onToggleFavoriteSub: (UniversalFlag, SubFlagRuntimeState) -> Unit,
    onCopyUniversalName: (UniversalFlag) -> Unit,
    onCopyUniversalCode: (UniversalFlag) -> Unit,
    onCopySubName: (SubFlagRuntimeState) -> Unit,
    onCopySubCode: (SubFlagRuntimeState) -> Unit,
    onShareFlag: (UniversalFlag) -> Unit,
    onShareSubFlag: (SubFlagRuntimeState) -> Unit,
    onEnableVisible: () -> Unit,
    onDisableVisible: () -> Unit,
    onEnableFiltered: () -> Unit,
    onDisableFiltered: () -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    val scope = rememberCoroutineScope()
    val showToTop by remember { derivedStateOf { listState.firstVisibleItemIndex > 4 } }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Result Summary + Visible/Filtered Bulk & Expand Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isSearching) {
                    CircularProgressIndicator(color = theme.progressActive, strokeWidth = 2.dp, modifier = Modifier.size(12.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = "${computedView.totalMatchingCount} flags • ${computedView.matchingSubFlagCount} sub-flags",
                    color = theme.accent,
                    fontSize = theme.scaledSp(12f),
                    fontWeight = FontWeight.Bold
                )
            }
            if (computedView.displayViews.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    QuickStudioChip("Enable Visible", theme.successColor, onEnableVisible, "enable_visible_btn")
                    QuickStudioChip("Disable Visible", theme.textSecondary, onDisableVisible, "disable_visible_btn")
                    if (computedView.totalMatchingCount > computedView.displayViews.size) {
                        QuickStudioChip("Enable Filtered (${computedView.totalMatchingCount})", theme.successColor, onEnableFiltered, "enable_filtered_btn")
                        QuickStudioChip("Disable Filtered", theme.textSecondary, onDisableFiltered, "disable_filtered_btn")
                    }
                    QuickStudioChip("Expand All", theme.infoColor, onExpandAllVisible, "filtered_expand_all_btn")
                    if (expandedFlagCodes.isNotEmpty()) {
                        QuickStudioChip("Collapse All", theme.textSecondary, onCollapseAll, "filtered_collapse_all_btn")
                    }
                }
            }

            if (computedView.regexError != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(theme.errorContainer)
                        .padding(12.dp)
                ) {
                    Text(
                        text = "Invalid Regex: ${computedView.regexError}",
                        color = theme.errorColor,
                        fontSize = theme.scaledSp(12.5f),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            } else if (computedView.displayViews.isEmpty() && !isSearching) {
                Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(imageVector = Icons.Default.SearchOff, contentDescription = null, tint = theme.textTertiary, modifier = Modifier.size(44.dp))
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (query.isNotBlank()) "No flags match \"$query\"" else "No flags match current filters",
                            color = theme.textPrimary,
                            fontFamily = theme.fontHeading,
                            fontSize = theme.scaledSp(15f),
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Try adjusting search mode, scope, or active filter chips.",
                            color = theme.textSecondary,
                            fontSize = theme.scaledSp(12f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("search_results_list"),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        items = computedView.displayViews,
                        key = { v -> "sr_${v.flag.code}_${v.flag.name}" }
                    ) { view ->
                        val forceExpandForSubMatch = view.matchedSubCodes.isNotEmpty()
                        FlagsStudioCard(
                            runtimeView = view,
                            preferences = preferences,
                            isExpanded = expandedFlagCodes.contains(view.flag.code) || forceExpandForSubMatch,
                            isSelectionMode = isSelectionMode,
                            isSelected = selectedUniversalCodes.contains(view.flag.code),
                            selectedSubKeys = selectedSubKeys,
                            favoriteSubKeys = favoriteSubKeys,
                            onToggleExpand = { onToggleFlag(view.flag.code) },
                            onToggleSelect = { onToggleSelect(view.flag.code) },
                            onToggleSubSelect = { s -> onToggleSubSelect(view.flag.code, s) },
                            onEnableUniversal = { onEnableUniversal(view.flag) },
                            onDisableUniversal = { onDisableUniversal(view.flag) },
                            onResetUniversal = { onResetUniversal(view.flag) },
                            onToggleFavorite = { onToggleFavorite(view.flag.code) },
                            onTogglePin = { onTogglePin(view.flag.code) },
                            onInspect = { onInspectFlag(view.flag) },
                            onToggleSubBoolean = { sf -> onToggleSubBoolean(view.flag, sf) },
                            onEditSubValue = { sf -> onEditSubValue(view.flag, sf) },
                            onResetSub = { sf -> onResetSub(view.flag, sf) },
                            onToggleFavoriteSub = { sf -> onToggleFavoriteSub(view.flag, sf) },
                            onCopyUniversalName = { onCopyUniversalName(view.flag) },
                            onCopyUniversalCode = { onCopyUniversalCode(view.flag) },
                            onCopySubName = onCopySubName,
                            onCopySubCode = onCopySubCode,
                            onShareFlag = { onShareFlag(view.flag) },
                            onShareSubFlag = onShareSubFlag,
                            showCategoryPill = true
                        )
                    }

                    if (computedView.displayViews.size < computedView.totalMatchingCount) {
                        item(key = "sr_load_more") {
                            OutlinedButton(
                                onClick = onLoadMore,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = theme.accent),
                                shape = RoundedCornerShape(theme.buttonRadius),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("search_load_more")
                            ) {
                                Text(
                                    text = "Show more (${computedView.displayViews.size} of ${computedView.totalMatchingCount})",
                                    fontFamily = theme.fontButton,
                                    fontSize = theme.scaledSp(12.5f),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showToTop) {
            SmallFloatingActionButton(
                onClick = { scope.launch { listState.animateScrollToItem(0) } },
                containerColor = theme.accent,
                contentColor = theme.onAccent,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("search_scroll_to_top_btn")
            ) {
                Icon(Icons.Default.ArrowUpward, contentDescription = "Jump to top")
            }
        }
    }
}

private fun queryUriDisplayName(context: Context, uri: Uri): String? {
    if (uri.scheme == "content") {
        runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return cursor.getString(idx)
                }
            }
        }
    }
    return uri.path?.substringAfterLast('/')
}
