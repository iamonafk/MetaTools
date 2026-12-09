package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.MetaConfigParser
import com.example.data.MetaToolsSharedUtils
import com.example.model.SavedSelectionGroup
import com.example.model.TransferExportKind
import com.example.model.TransferFileSide
import com.example.model.TransferFilterType
import com.example.model.TransferSortOption
import com.example.model.TransferUniversalFlag
import com.example.ui.components.AdvancedSelectionDialog
import com.example.ui.components.BannerTone
import com.example.ui.components.BatchProgressBanner
import com.example.ui.components.BulkEditAndFindReplaceDialog
import com.example.ui.components.FlagEditDetailDialog
import com.example.ui.components.OperationProgressBanner
import com.example.ui.components.QuickTextExportModal
import com.example.ui.components.ToolEmptyStateCard
import com.example.ui.components.ToolSubTabItem
import com.example.ui.components.ToolSubTabStrip
import com.example.ui.components.TransferCompareAndConflictsSection
import com.example.ui.components.TransferConfirmationAndConflictDialog
import com.example.ui.components.TransferDashboardCard
import com.example.ui.components.TransferFilePanelCard
import com.example.ui.components.TransferFilenamePromptDialog
import com.example.ui.components.TransferReportsAndProductivitySection
import com.example.ui.components.TransferUniversalFlagCard
import com.example.ui.components.ValidationNoticeBanner
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.FlagTransferViewModel
import com.example.viewmodel.MetaToolsViewModel
import com.example.viewmodel.TransferUiEvent
import kotlinx.coroutines.launch
import java.util.Locale

enum class TransferSubTab {
    FILE_A_TRANSFER,
    FILE_B_BROWSER,
    COMPARE_CONFLICTS,
    REPORTS_EXPORTS
}

@Composable
fun FlagTransferManagerScreen(
    metaToolsViewModel: MetaToolsViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    transferViewModel: FlagTransferViewModel = viewModel()
) {
    BackHandler { onBack() }

    val theme = LocalMetaTheme.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val activeMappingSource by metaToolsViewModel.mappingSource.collectAsStateWithLifecycle()

    LaunchedEffect(activeMappingSource) {
        transferViewModel.refreshMappingDatabase()
    }

    LaunchedEffect(Unit) {
        transferViewModel.events.collect { ev ->
            when (ev) {
                is TransferUiEvent.Toast -> Toast.makeText(context, ev.message, Toast.LENGTH_SHORT).show()
                is TransferUiEvent.Share -> {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, ev.text)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, ev.title))
                }
            }
        }
    }

    val coroutineScope = rememberCoroutineScope()
    var activeSubTab by remember { mutableStateOf(TransferSubTab.FILE_A_TRANSFER) }
    var editingTarget by remember { mutableStateOf<Pair<TransferFileSide, TransferUniversalFlag>?>(null) }
    var showAdvancedSelection by remember { mutableStateOf(false) }
    var advancedSelectionSide by remember { mutableStateOf(TransferFileSide.FILE_A) }
    var showBulkEditDialog by remember { mutableStateOf(false) }
    var filenamePromptKind by remember { mutableStateOf<TransferExportKind?>(null) }
    var pendingSafExportKind by remember { mutableStateOf<TransferExportKind?>(null) }
    var pendingExportCollection by remember { mutableStateOf<SavedSelectionGroup?>(null) }
    var previewExportKind by remember { mutableStateOf<TransferExportKind?>(null) }

    val fileAMeta by transferViewModel.fileAMetadata.collectAsStateWithLifecycle()
    val fileBMeta by transferViewModel.fileBMetadata.collectAsStateWithLifecycle()
    val fileAFlags by transferViewModel.fileAFlags.collectAsStateWithLifecycle()
    val fileBFlags by transferViewModel.fileBFlags.collectAsStateWithLifecycle()
    val filteredA by transferViewModel.filteredFileAFlags.collectAsStateWithLifecycle()
    val filteredB by transferViewModel.filteredFileBFlags.collectAsStateWithLifecycle()
    val isLoadingFile by transferViewModel.isLoadingFile.collectAsStateWithLifecycle()
    val searchQuery by transferViewModel.searchQuery.collectAsStateWithLifecycle()
    val fileBSearchQuery by transferViewModel.fileBSearchQuery.collectAsStateWithLifecycle()
    val recentSearches by transferViewModel.recentSearches.collectAsStateWithLifecycle()
    val filterType by transferViewModel.filterType.collectAsStateWithLifecycle()
    val categoryFilter by transferViewModel.categoryFilter.collectAsStateWithLifecycle()
    val fileBFilterType by transferViewModel.fileBFilterType.collectAsStateWithLifecycle()
    val fileBCategoryFilter by transferViewModel.fileBCategoryFilter.collectAsStateWithLifecycle()
    val categoryCountsA by transferViewModel.categoryCountsA.collectAsStateWithLifecycle()
    val categoryCountsB by transferViewModel.categoryCountsB.collectAsStateWithLifecycle()
    val sortOption by transferViewModel.sortOption.collectAsStateWithLifecycle()
    val pageSize by transferViewModel.pageSize.collectAsStateWithLifecycle()
    val visibleLimitA by transferViewModel.visibleLimitA.collectAsStateWithLifecycle()
    val visibleLimitB by transferViewModel.visibleLimitB.collectAsStateWithLifecycle()
    val selectedFlagIds by transferViewModel.selectedFlagIds.collectAsStateWithLifecycle()
    val selectedFileBIds by transferViewModel.selectedFileBIds.collectAsStateWithLifecycle()
    val selectedSubFlagIdsByParent by transferViewModel.selectedSubFlagIdsByParent.collectAsStateWithLifecycle()
    val selectedFileBSubFlagIdsByParent by transferViewModel.selectedFileBSubFlagIdsByParent.collectAsStateWithLifecycle()
    val expandedFlagIds by transferViewModel.expandedFlagIds.collectAsStateWithLifecycle()
    val dashboardStats by transferViewModel.dashboardStats.collectAsStateWithLifecycle()
    val pendingTransfer by transferViewModel.pendingTransfer.collectAsStateWithLifecycle()
    val batchProgress by transferViewModel.batchProgress.collectAsStateWithLifecycle()
    val comparisonReport by transferViewModel.comparisonReport.collectAsStateWithLifecycle()
    val transferHistory by transferViewModel.transferHistory.collectAsStateWithLifecycle()
    val changeHistory by transferViewModel.changeHistory.collectAsStateWithLifecycle()
    val selectionGroups by transferViewModel.selectionGroups.collectAsStateWithLifecycle()
    val savedDrafts by transferViewModel.savedDrafts.collectAsStateWithLifecycle()
    val transferPresets by transferViewModel.transferPresets.collectAsStateWithLifecycle()
    val snapshots by transferViewModel.snapshots.collectAsStateWithLifecycle()
    val recentOperations by transferViewModel.recentOperations.collectAsStateWithLifecycle()
    val canUndoLastTransfer by transferViewModel.canUndoLastTransfer.collectAsStateWithLifecycle()
    val deletedFileBCount by transferViewModel.deletedFileBCount.collectAsStateWithLifecycle()
    val hasSavedSession by transferViewModel.hasSavedSession.collectAsStateWithLifecycle()
    val interruptedBatchIds by transferViewModel.interruptedBatchIds.collectAsStateWithLifecycle()
    val operationProgress by transferViewModel.operationProgress.collectAsStateWithLifecycle()

    val pickFileALauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val name = MetaToolsSharedUtils.queryDisplayName(context, uri) ?: "file_a.json"
            transferViewModel.importFileFromUri(TransferFileSide.FILE_A, uri, name)
        }
    }

    val pickFileBLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val name = MetaToolsSharedUtils.queryDisplayName(context, uri) ?: "file_b.json"
            transferViewModel.importFileFromUri(TransferFileSide.FILE_B, uri, name)
        }
    }

    val exportSaveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        val kind = pendingSafExportKind
        if (uri != null && kind != null) {
            transferViewModel.saveExportToUri(uri, kind)
        }
        pendingSafExportKind = null
    }

    val exportCollectionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        val col = pendingExportCollection
        if (uri != null && col != null) {
            transferViewModel.exportSelectionCollectionToUri(uri, col)
        }
        pendingExportCollection = null
    }

    val fileBCodesSet = remember(fileBFlags) { fileBFlags.mapNotNull { it.code.takeIf { c -> c.isNotBlank() } }.toSet() }
    val fileBNamesSet = remember(fileBFlags) { fileBFlags.mapNotNull { if (!it.isUnknown) it.name.lowercase(Locale.ROOT) else null }.toSet() }
    val fileACodesSet = remember(fileAFlags) { fileAFlags.mapNotNull { it.code.takeIf { c -> c.isNotBlank() } }.toSet() }
    val fileANamesSet = remember(fileAFlags) { fileAFlags.mapNotNull { if (!it.isUnknown) it.name.lowercase(Locale.ROOT) else null }.toSet() }

    val availableCategories = remember(fileAFlags) {
        val present = fileAFlags.map { it.category }.distinct().sorted()
        listOf("All Categories") + present.ifEmpty { MetaConfigParser.CATEGORY_NAMES.drop(1) }
    }
    val availableCategoriesB = remember(fileBFlags) {
        val present = fileBFlags.map { it.category }.distinct().sorted()
        listOf("All Categories") + present.ifEmpty { MetaConfigParser.CATEGORY_NAMES.drop(1) }
    }

    val pagedA = remember(filteredA, visibleLimitA) { filteredA.take(visibleLimitA) }
    val pagedB = remember(filteredB, visibleLimitB) { filteredB.take(visibleLimitB) }

    // Independent LazyListStates per File A / File B (Feature 3: Scroll-to-Beginning button)
    val listStateA = rememberLazyListState()
    val listStateB = rememberLazyListState()
    val listStateOther = rememberLazyListState()
    val activeListState = when (activeSubTab) {
        TransferSubTab.FILE_A_TRANSFER -> listStateA
        TransferSubTab.FILE_B_BROWSER -> listStateB
        else -> listStateOther
    }

    val prefixItemsCount = 1 + // header
        (if (operationProgress != null) 1 else 0) +
        (if (isLoadingFile && operationProgress == null) 1 else 0) +
        (if (hasSavedSession && fileAMeta == null && fileBMeta == null) 1 else 0) +
        (if (interruptedBatchIds.isNotEmpty() && !batchProgress.isRunning) 1 else 0) +
        (if (batchProgress.isRunning || batchProgress.failedFlagIds.isNotEmpty()) 1 else 0) +
        1 + // dashboard
        1 + // file_panels
        1   // subtab_strip

    val firstFlagIndexA = prefixItemsCount + 2 // file_a_controls + file_a_selection_transfer_bar
    val firstFlagIndexB = prefixItemsCount + 1 // file_b_controls

    val showToBeginningButton by remember(activeSubTab, fileAFlags.size, fileBFlags.size, firstFlagIndexA, firstFlagIndexB) {
        derivedStateOf {
            when (activeSubTab) {
                TransferSubTab.FILE_A_TRANSFER ->
                    fileAFlags.isNotEmpty() && listStateA.firstVisibleItemIndex >= firstFlagIndexA + 4
                TransferSubTab.FILE_B_BROWSER ->
                    fileBFlags.isNotEmpty() && listStateB.firstVisibleItemIndex >= firstFlagIndexB + 4
                else -> false
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (theme.activePhoto.internalFilePath.isNullOrBlank()) theme.background else Color.Transparent)
            .testTag("flag_transfer_manager_screen")
    ) {
        LazyColumn(
            state = activeListState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = theme.screenHorizontalPadding, vertical = theme.screenVerticalPadding),
            verticalArrangement = Arrangement.spacedBy(theme.sectionSpacing)
        ) {
        // Header
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("btn_transfer_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Tools", tint = theme.textPrimary)
                    }
                    Column {
                        Text(
                            text = "Flag Transfer Manager",
                            color = theme.textPrimary,
                            fontFamily = theme.fontHeading,
                            fontSize = theme.scaledSp(19f),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Select, edit & transfer individual universal flags & subflags",
                            color = theme.textSecondary,
                            fontFamily = theme.fontBody,
                            fontSize = theme.scaledSp(11.5f)
                        )
                    }
                }
                if (canUndoLastTransfer) {
                    OutlinedButton(
                        onClick = { transferViewModel.undoLastTransfer() },
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier.heightIn(min = theme.minTouchTarget).testTag("btn_undo_last_transfer")
                    ) {
                        Icon(Icons.Default.Undo, contentDescription = null, tint = theme.updatedColor, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Undo", color = theme.updatedColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(12f))
                    }
                }
            }
        }

        // Stage Progress & Cancel Banner
        operationProgress?.let { progress ->
            item(key = "transfer_operation_progress") {
                OperationProgressBanner(
                    state = progress,
                    onCancel = { transferViewModel.cancelActiveOperation() },
                    onDismiss = { transferViewModel.dismissOperationProgress() },
                    testTag = "transfer_operation_progress_banner"
                )
            }
        }

        // Loading Indicator fallback
        if (isLoadingFile && operationProgress == null) {
            item(key = "loading_indicator") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LinearProgressIndicator(color = theme.progressActive, trackColor = theme.progressTrack, modifier = Modifier.fillMaxWidth())
                    Text("Streaming & indexing mapping file...", color = theme.accent, fontSize = theme.scaledSp(11.5f))
                }
            }
        }

        // Session Recovery Banner
        if (hasSavedSession && fileAMeta == null && fileBMeta == null) {
            item(key = "session_recovery_banner") {
                ValidationNoticeBanner(
                    title = "Previous Session Found",
                    message = "Restore your previous File A & File B workspace automatically.",
                    tone = BannerTone.INFO,
                    actionLabel = "Restore Session",
                    onAction = { transferViewModel.restoreSavedSession() },
                    onDismiss = { transferViewModel.dismissSavedSession() },
                    testTag = "transfer_session_recovery_banner"
                )
            }
        }

        // Interrupted Batch Recovery Banner
        if (interruptedBatchIds.isNotEmpty() && !batchProgress.isRunning) {
            item(key = "interrupted_recovery") {
                ValidationNoticeBanner(
                    title = "Interrupted Transfer Detected",
                    message = "${interruptedBatchIds.size} flags were queued before interruption.",
                    tone = BannerTone.WARNING,
                    actionLabel = "Resume Transfer",
                    onAction = { transferViewModel.resumeInterruptedBatchRecovery() },
                    onDismiss = { transferViewModel.dismissInterruptedBatchRecovery() }
                )
            }
        }

        // Live Batch Progress Banner
        if (batchProgress.isRunning) {
            item(key = "batch_progress") {
                BatchProgressBanner(
                    title = "Transferring Flags in Batches",
                    processedCount = batchProgress.processedCount,
                    totalCount = batchProgress.totalCount,
                    currentLabel = batchProgress.currentFlagLabel,
                    isPaused = batchProgress.isPaused,
                    onPauseResume = {
                        if (batchProgress.isPaused) transferViewModel.resumeBatchTransfer()
                        else transferViewModel.pauseBatchTransfer()
                    },
                    onCancel = { transferViewModel.cancelBatchTransfer() }
                )
            }
        } else if (batchProgress.failedFlagIds.isNotEmpty()) {
            item(key = "retry_failed_banner") {
                ValidationNoticeBanner(
                    title = "Incomplete Batch (${batchProgress.failedFlagIds.size} pending)",
                    message = "Some transfers were paused or cancelled before finishing.",
                    tone = BannerTone.WARNING,
                    actionLabel = "Retry Pending Transfers",
                    onAction = { transferViewModel.retryFailedTransfers() }
                )
            }
        }

        // Live Transfer Dashboard
        item(key = "dashboard") {
            TransferDashboardCard(stats = dashboardStats)
        }

        // Independent File A & File B Panels + Swap
        item(key = "file_panels") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TransferFilePanelCard(
                    side = TransferFileSide.FILE_A,
                    metadata = fileAMeta,
                    onImportOrReplace = { pickFileALauncher.launch(arrayOf("application/json", "text/*", "*/*")) },
                    onViewFlags = { activeSubTab = TransferSubTab.FILE_A_TRANSFER },
                    onRefresh = { transferViewModel.refreshSide(TransferFileSide.FILE_A) },
                    onLoadActiveMapping = { transferViewModel.loadActiveMappingInto(TransferFileSide.FILE_A) }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    OutlinedButton(
                        onClick = { transferViewModel.swapFiles() },
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier.heightIn(min = theme.minTouchTarget).testTag("btn_swap_file_a_b")
                    ) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = theme.infoColor, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Swap File A ↔ File B", color = theme.textPrimary, fontFamily = theme.fontButton, fontSize = theme.scaledSp(12f), fontWeight = FontWeight.SemiBold)
                    }
                }

                TransferFilePanelCard(
                    side = TransferFileSide.FILE_B,
                    metadata = fileBMeta,
                    onImportOrReplace = { pickFileBLauncher.launch(arrayOf("application/json", "text/*", "*/*")) },
                    onViewFlags = { activeSubTab = TransferSubTab.FILE_B_BROWSER },
                    onRefresh = { transferViewModel.refreshSide(TransferFileSide.FILE_B) },
                    onLoadActiveMapping = { transferViewModel.loadActiveMappingInto(TransferFileSide.FILE_B) },
                    onCreateBlankFileB = { transferViewModel.initializeEmptyFileB() }
                )
            }
        }

        // Sub-tab Switcher
        item(key = "subtab_strip") {
            ToolSubTabStrip(
                tabs = listOf(
                    ToolSubTabItem(TransferSubTab.FILE_A_TRANSFER, "File A Flags", "${fileAFlags.size}", theme.infoColor, "subtab_file_a"),
                    ToolSubTabItem(TransferSubTab.FILE_B_BROWSER, "File B Browser", "${fileBFlags.size}", theme.accent, "subtab_file_b"),
                    ToolSubTabItem(TransferSubTab.COMPARE_CONFLICTS, "Compare & Conflicts", null, theme.updatedColor, "subtab_compare"),
                    ToolSubTabItem(TransferSubTab.REPORTS_EXPORTS, "Exports & Reports", null, theme.accent, "subtab_exports")
                ),
                selectedTab = activeSubTab,
                onSelectTab = { activeSubTab = it }
            )
        }

        when (activeSubTab) {
            TransferSubTab.FILE_A_TRANSFER -> {
                if (fileAFlags.isEmpty()) {
                    item(key = "empty_file_a") {
                        ToolEmptyStateCard(
                            icon = Icons.Default.FileOpen,
                            title = "Import File A to Browse Flags",
                            subtitle = "Import any MetaConfig JSON mapping file (supports 10,000+ flags via streaming & pagination) or load your active mapping database.",
                            actionLabel = "Import File A",
                            onAction = { pickFileALauncher.launch(arrayOf("application/json", "text/*", "*/*")) },
                            testTag = "empty_file_a_card"
                        )
                    }
                } else {
                    // Search, Filters, Sorting, Page Size
                    item(key = "file_a_controls") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { transferViewModel.updateSearchQuery(it) },
                                placeholder = { Text("Search name, code, subflag, category, or #number...", color = theme.textTertiary, fontSize = theme.scaledSp(12.5f)) },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = theme.accent) },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { transferViewModel.updateSearchQuery("") }) {
                                            Icon(Icons.Default.Close, contentDescription = "Clear search", tint = theme.textSecondary)
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(theme.searchRadius),
                                colors = theme.outlinedFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("search_file_a_input")
                            )

                            if (recentSearches.isNotEmpty() && searchQuery.isEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text("Recent:", color = theme.textTertiary, fontSize = theme.scaledSp(11f), modifier = Modifier.align(Alignment.CenterVertically))
                                    recentSearches.take(6).forEach { rs ->
                                        FilterPill(label = rs, selected = false) { transferViewModel.updateSearchQuery(rs) }
                                    }
                                }
                            }

                            // Filter Chips
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                TransferFilterType.entries.forEach { ft ->
                                    FilterPill(
                                        label = ft.label,
                                        selected = filterType == ft,
                                        onClick = { transferViewModel.setFilterType(ft) }
                                    )
                                }
                            }

                            // Category + Sort + Page Size Row
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                TransferSortOption.entries.forEach { so ->
                                    FilterPill(
                                        label = "Sort: ${so.label}",
                                        selected = sortOption == so,
                                        accent = theme.infoColor,
                                        onClick = { transferViewModel.setSortOption(so) }
                                    )
                                }
                                listOf(50, 100).forEach { sz ->
                                    FilterPill(
                                        label = "Page $sz",
                                        selected = pageSize == sz,
                                        accent = theme.updatedColor,
                                        onClick = { transferViewModel.setPageSize(sz) }
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                availableCategories.take(35).forEach { cat ->
                                    val labelText = if (cat == "All Categories") {
                                        "All (${fileAFlags.size})"
                                    } else {
                                        "$cat (${categoryCountsA[cat] ?: 0} Flags)"
                                    }
                                    FilterPill(
                                        label = labelText,
                                        selected = categoryFilter == cat,
                                        accent = theme.accent,
                                        onClick = { transferViewModel.setCategoryFilter(cat) }
                                    )
                                }
                            }
                        }
                    }

                    // Selection & Primary Transfer Bar
                    item(key = "file_a_selection_transfer_bar") {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(theme.cardBorderWidth, theme.accentBorder, RoundedCornerShape(theme.cardRadius)),
                            colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
                            shape = RoundedCornerShape(theme.cardRadius)
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Showing ${pagedA.size} of ${filteredA.size} flags • ${selectedFlagIds.size} selected",
                                        color = theme.accent,
                                        fontSize = theme.scaledSp(11.5f),
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${selectedSubFlagIdsByParent.values.sumOf { it.size }} subflags sel",
                                        color = theme.infoColor,
                                        fontSize = theme.scaledSp(11f)
                                    )
                                }

                                // Selection Quick Actions
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedButton(onClick = { transferViewModel.selectAllFlagsInA() }, modifier = Modifier.heightIn(min = 42.dp).testTag("btn_select_all_a")) {
                                        Text("Select All (${fileAFlags.size})", color = theme.textPrimary, fontSize = theme.scaledSp(11f))
                                    }
                                    OutlinedButton(onClick = { transferViewModel.deselectAllFlagsInA() }, modifier = Modifier.heightIn(min = 42.dp).testTag("btn_deselect_all_a")) {
                                        Text("Deselect All", color = theme.textSecondary, fontSize = theme.scaledSp(11f))
                                    }
                                    OutlinedButton(onClick = { transferViewModel.invertSelectionInA() }, modifier = Modifier.heightIn(min = 42.dp)) {
                                        Text("Invert", color = theme.textPrimary, fontSize = theme.scaledSp(11f))
                                    }
                                    OutlinedButton(onClick = { transferViewModel.selectOnlyWithSubFlags() }, modifier = Modifier.heightIn(min = 42.dp)) {
                                        Text("With Subs", color = theme.textPrimary, fontSize = theme.scaledSp(11f))
                                    }
                                    OutlinedButton(onClick = { transferViewModel.selectOnlyWithoutSubFlags() }, modifier = Modifier.heightIn(min = 42.dp)) {
                                        Text("No Subs", color = theme.textPrimary, fontSize = theme.scaledSp(11f))
                                    }
                                    OutlinedButton(onClick = {
                                        transferViewModel.commitSearchToHistory()
                                        transferViewModel.selectSearchResults()
                                    }, modifier = Modifier.heightIn(min = 42.dp)) {
                                        Text("Select Search", color = theme.infoColor, fontSize = theme.scaledSp(11f))
                                    }
                                    OutlinedButton(onClick = {
                                        advancedSelectionSide = TransferFileSide.FILE_A
                                        showAdvancedSelection = true
                                    }, modifier = Modifier.heightIn(min = 42.dp).testTag("btn_advanced_selection")) {
                                        Icon(Icons.Default.SelectAll, contentDescription = null, tint = theme.accent, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Range & Collections", color = theme.accent, fontSize = theme.scaledSp(11f))
                                    }
                                    OutlinedButton(onClick = { showBulkEditDialog = true }, modifier = Modifier.heightIn(min = 42.dp)) {
                                        Icon(Icons.Default.Edit, contentDescription = null, tint = theme.infoColor, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Bulk Edit", color = theme.infoColor, fontSize = theme.scaledSp(11f))
                                    }
                                    OutlinedButton(
                                        onClick = { transferViewModel.setSelectedSubFlagsEnabled(TransferFileSide.FILE_A, true) },
                                        modifier = Modifier.heightIn(min = 42.dp).testTag("btn_bulk_enable_subs_a")
                                    ) {
                                        Text("Enable Sel Subs", color = theme.accent, fontSize = theme.scaledSp(11f))
                                    }
                                    OutlinedButton(
                                        onClick = { transferViewModel.setSelectedSubFlagsEnabled(TransferFileSide.FILE_A, false) },
                                        modifier = Modifier.heightIn(min = 42.dp).testTag("btn_bulk_disable_subs_a")
                                    ) {
                                        Text("Disable Sel Subs", color = theme.updatedColor, fontSize = theme.scaledSp(11f))
                                    }
                                }

                                // Category-Wise Selection Controls for File A
                                if (categoryFilter != "All Categories") {
                                    val catCount = categoryCountsA[categoryFilter] ?: 0
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { transferViewModel.selectCategoryFlags(TransferFileSide.FILE_A, categoryFilter, includeSubFlags = true) },
                                            modifier = Modifier.heightIn(min = 42.dp).testTag("btn_cat_select_all_a")
                                        ) {
                                            Text("Select All $categoryFilter Flags ($catCount)", color = theme.accent, fontSize = theme.scaledSp(11f))
                                        }
                                        OutlinedButton(
                                            onClick = { transferViewModel.deselectCategoryFlags(TransferFileSide.FILE_A, categoryFilter) },
                                            modifier = Modifier.heightIn(min = 42.dp).testTag("btn_cat_deselect_all_a")
                                        ) {
                                            Text("Deselect All $categoryFilter Flags", color = theme.textSecondary, fontSize = theme.scaledSp(11f))
                                        }
                                        OutlinedButton(
                                            onClick = { transferViewModel.selectCategorySubFlags(TransferFileSide.FILE_A, categoryFilter) },
                                            modifier = Modifier.heightIn(min = 42.dp).testTag("btn_cat_select_subs_a")
                                        ) {
                                            Text("Select $categoryFilter Subflags", color = theme.infoColor, fontSize = theme.scaledSp(11f))
                                        }
                                    }
                                }

                                // Primary Transfer Buttons
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { transferViewModel.prepareTransferSelectedToB() },
                                        colors = theme.primaryButtonColors(),
                                        shape = RoundedCornerShape(theme.buttonRadius),
                                        modifier = Modifier
                                            .weight(1.3f)
                                            .heightIn(min = theme.minTouchTarget)
                                            .testTag("btn_copy_selected_to_b")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text("Copy Selected (${selectedFlagIds.size}) to B", fontFamily = theme.fontButton, fontSize = theme.scaledSp(12f), fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = { transferViewModel.prepareTransferSelectedSubFlagsToB() },
                                        shape = RoundedCornerShape(theme.buttonRadius),
                                        modifier = Modifier.weight(1f).heightIn(min = theme.minTouchTarget).testTag("btn_copy_selected_subflags_to_b")
                                    ) {
                                        Text("Copy Sel Subs (${selectedSubFlagIdsByParent.values.sumOf { it.size }})", color = theme.infoColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f), maxLines = 1)
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { transferViewModel.prepareTransferSelectedCategoryToB(categoryFilter) },
                                        modifier = Modifier.heightIn(min = 42.dp)
                                    ) {
                                        Text("Copy Category ($categoryFilter) to B", color = theme.textPrimary, fontSize = theme.scaledSp(11f))
                                    }
                                    OutlinedButton(
                                        onClick = { transferViewModel.prepareCopyAllToB() },
                                        modifier = Modifier.heightIn(min = 42.dp).testTag("btn_copy_all_to_b_optional")
                                    ) {
                                        Text("Copy All (${fileAFlags.size}) to B (Optional)", color = theme.updatedColor, fontSize = theme.scaledSp(11f))
                                    }
                                }
                            }
                        }
                    }

                    // Paginated Virtualized Universal Flag List
                    items(items = pagedA, key = { it.id }) { flag ->
                        val isInB = (flag.code.isNotBlank() && fileBCodesSet.contains(flag.code)) ||
                            (!flag.isUnknown && fileBNamesSet.contains(flag.name.lowercase(Locale.ROOT)))
                        TransferUniversalFlagCard(
                            flag = flag,
                            side = TransferFileSide.FILE_A,
                            isSelected = selectedFlagIds.contains(flag.id),
                            isExpanded = expandedFlagIds.contains(flag.id),
                            isAlreadyInPeer = isInB,
                            selectedSubFlagIds = selectedSubFlagIdsByParent[flag.id] ?: emptySet(),
                            onToggleSelect = { transferViewModel.toggleFlagSelection(flag.id) },
                            onToggleExpand = { transferViewModel.toggleFlagExpanded(flag.id) },
                            onEdit = { editingTarget = TransferFileSide.FILE_A to flag },
                            onPrimaryTransfer = { transferViewModel.prepareTransferSingleFlagToB(flag) },
                            onTogglePin = { transferViewModel.togglePinFlag(TransferFileSide.FILE_A, flag.id) },
                            onToggleBookmark = { transferViewModel.toggleBookmarkFlag(TransferFileSide.FILE_A, flag.id) },
                            onCopyAsJson = { transferViewModel.copyFlagAsJsonToClipboard(flag) },
                            onDuplicateDraft = { transferViewModel.duplicateFlagAsDraft(TransferFileSide.FILE_A, flag) },
                            onResetFlag = { transferViewModel.resetEditedFlag(TransferFileSide.FILE_A, flag.id) },
                            onToggleSubFlagSelect = { subId -> transferViewModel.toggleSubFlagSelection(flag.id, subId) },
                            onToggleSubFlagEnabled = { subId, enabledNow ->
                                transferViewModel.setSubFlagEnabled(TransferFileSide.FILE_A, flag.id, subId, enabledNow)
                            },
                            onSetAllSubFlagsEnabledInParent = { enabledNow ->
                                transferViewModel.setAllSubFlagsEnabledForParent(TransferFileSide.FILE_A, flag.id, enabledNow)
                            },
                            onCopySingleSubFlag = { sub -> transferViewModel.prepareTransferSingleSubFlagToB(flag, sub) },
                            onCopySelectedSubFlagsInParent = { transferViewModel.prepareTransferSelectedSubFlagsToB(flag, selectedSubFlagIdsByParent[flag.id]) },
                            onCopyAllSubFlagsInParent = { transferViewModel.prepareTransferSelectedSubFlagsToB(flag, null) }
                        )
                    }

                    if (pagedA.size < filteredA.size) {
                        item(key = "load_more_a") {
                            Button(
                                onClick = { transferViewModel.loadMoreA() },
                                colors = ButtonDefaults.buttonColors(containerColor = theme.cardContainerColor(), contentColor = theme.accent),
                                shape = RoundedCornerShape(theme.buttonRadius),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = theme.minTouchTarget)
                                    .border(1.dp, theme.accentBorder, RoundedCornerShape(theme.buttonRadius))
                                    .testTag("btn_load_more_a")
                            ) {
                                Text(
                                    text = "Load More (${filteredA.size - pagedA.size} remaining of ${filteredA.size})",
                                    fontFamily = theme.fontButton,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            TransferSubTab.FILE_B_BROWSER -> {
                item(key = "file_b_controls") {
                    Card(
                        modifier = Modifier.fillMaxWidth().border(theme.cardBorderWidth, theme.accentBorder, RoundedCornerShape(theme.cardRadius)),
                        colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
                        shape = RoundedCornerShape(theme.cardRadius)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("FILE B DESTINATION (${fileBFlags.size} flags)", color = theme.accent, fontFamily = theme.fontCategoryHeader, fontSize = theme.scaledSp(11.5f), fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${selectedFileBIds.size} sel • ${selectedFileBSubFlagIdsByParent.values.sumOf { it.size }} subs",
                                    color = theme.infoColor,
                                    fontSize = theme.scaledSp(11f)
                                )
                            }
                            OutlinedTextField(
                                value = fileBSearchQuery,
                                onValueChange = { transferViewModel.updateFileBSearchQuery(it) },
                                placeholder = { Text("Search File B flags...", color = theme.textTertiary, fontSize = theme.scaledSp(12f)) },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = theme.accent) },
                                singleLine = true,
                                shape = RoundedCornerShape(theme.searchRadius),
                                colors = theme.outlinedFieldColors(),
                                modifier = Modifier.fillMaxWidth().testTag("search_file_b_input")
                            )
                            // File B filter chips
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                TransferFilterType.entries.forEach { ft ->
                                    FilterPill(
                                        label = ft.label,
                                        selected = fileBFilterType == ft,
                                        onClick = { transferViewModel.setFileBFilterType(ft) }
                                    )
                                }
                            }
                            // File B Category Chips with counts
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                availableCategoriesB.take(35).forEach { cat ->
                                    val labelText = if (cat == "All Categories") {
                                        "All (${fileBFlags.size})"
                                    } else {
                                        "$cat (${categoryCountsB[cat] ?: 0} Flags)"
                                    }
                                    FilterPill(
                                        label = labelText,
                                        selected = fileBCategoryFilter == cat,
                                        accent = theme.accent,
                                        onClick = { transferViewModel.setFileBCategoryFilter(cat) }
                                    )
                                }
                            }
                            if (fileBCategoryFilter != "All Categories") {
                                val catCountB = categoryCountsB[fileBCategoryFilter] ?: 0
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { transferViewModel.selectCategoryFlags(TransferFileSide.FILE_B, fileBCategoryFilter, includeSubFlags = true) },
                                        modifier = Modifier.heightIn(min = 42.dp).testTag("btn_cat_select_all_b")
                                    ) {
                                        Text("Select All $fileBCategoryFilter Flags ($catCountB)", color = theme.accent, fontSize = theme.scaledSp(11f))
                                    }
                                    OutlinedButton(
                                        onClick = { transferViewModel.deselectCategoryFlags(TransferFileSide.FILE_B, fileBCategoryFilter) },
                                        modifier = Modifier.heightIn(min = 42.dp).testTag("btn_cat_deselect_all_b")
                                    ) {
                                        Text("Deselect All $fileBCategoryFilter Flags", color = theme.textSecondary, fontSize = theme.scaledSp(11f))
                                    }
                                    OutlinedButton(
                                        onClick = { transferViewModel.selectCategorySubFlags(TransferFileSide.FILE_B, fileBCategoryFilter) },
                                        modifier = Modifier.heightIn(min = 42.dp).testTag("btn_cat_select_subs_b")
                                    ) {
                                        Text("Select $fileBCategoryFilter Subflags", color = theme.infoColor, fontSize = theme.scaledSp(11f))
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedButton(onClick = { transferViewModel.selectAllFileB() }, modifier = Modifier.heightIn(min = 42.dp).testTag("btn_select_all_b")) {
                                    Text("Select All (${fileBFlags.size})", color = theme.textPrimary, fontSize = theme.scaledSp(11f))
                                }
                                OutlinedButton(onClick = { transferViewModel.deselectAllFileB() }, modifier = Modifier.heightIn(min = 42.dp).testTag("btn_deselect_all_b")) {
                                    Text("Deselect All", color = theme.textSecondary, fontSize = theme.scaledSp(11f))
                                }
                                OutlinedButton(onClick = {
                                    advancedSelectionSide = TransferFileSide.FILE_B
                                    showAdvancedSelection = true
                                }, modifier = Modifier.heightIn(min = 42.dp).testTag("btn_advanced_selection_b")) {
                                    Icon(Icons.Default.SelectAll, contentDescription = null, tint = theme.accent, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Range & Collections", color = theme.accent, fontSize = theme.scaledSp(11f))
                                }
                                OutlinedButton(onClick = { transferViewModel.prepareTransferFromBToA() }, modifier = Modifier.heightIn(min = 42.dp)) {
                                    Text("Copy Sel to A (${selectedFileBIds.size})", color = theme.infoColor, fontSize = theme.scaledSp(11f))
                                }
                                OutlinedButton(
                                    onClick = { transferViewModel.setSelectedSubFlagsEnabled(TransferFileSide.FILE_B, true) },
                                    modifier = Modifier.heightIn(min = 42.dp).testTag("btn_bulk_enable_subs_b")
                                ) {
                                    Text("Enable Sel Subs", color = theme.accent, fontSize = theme.scaledSp(11f))
                                }
                                OutlinedButton(
                                    onClick = { transferViewModel.setSelectedSubFlagsEnabled(TransferFileSide.FILE_B, false) },
                                    modifier = Modifier.heightIn(min = 42.dp).testTag("btn_bulk_disable_subs_b")
                                ) {
                                    Text("Disable Sel Subs", color = theme.updatedColor, fontSize = theme.scaledSp(11f))
                                }
                                OutlinedButton(onClick = { transferViewModel.deleteSelectedFromFileB() }, modifier = Modifier.heightIn(min = 42.dp)) {
                                    Icon(Icons.Default.Delete, contentDescription = null, tint = theme.errorColor, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("Delete Sel", color = theme.errorColor, fontSize = theme.scaledSp(11f))
                                }
                                if (deletedFileBCount > 0) {
                                    OutlinedButton(onClick = { transferViewModel.restoreLastDeletedFromFileB() }, modifier = Modifier.heightIn(min = 42.dp)) {
                                        Icon(Icons.Default.Restore, contentDescription = null, tint = theme.accent, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text("Restore Deleted ($deletedFileBCount)", color = theme.accent, fontSize = theme.scaledSp(11f))
                                    }
                                }
                            }
                            Button(
                                onClick = { filenamePromptKind = TransferExportKind.FILE_B },
                                colors = theme.primaryButtonColors(),
                                shape = RoundedCornerShape(theme.buttonRadius),
                                modifier = Modifier.fillMaxWidth().heightIn(min = theme.minTouchTarget).testTag("btn_export_final_file_b")
                            ) {
                                Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Export Destination File B (.json)", fontFamily = theme.fontButton, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                if (fileBFlags.isEmpty()) {
                    item(key = "empty_file_b") {
                        ToolEmptyStateCard(
                            icon = Icons.Default.FileOpen,
                            title = "File B Destination Is Empty",
                            subtitle = "Transfer individual flags from File A or import an existing destination JSON file to browse and manage entries.",
                            actionLabel = "Import File B",
                            onAction = { pickFileBLauncher.launch(arrayOf("application/json", "text/*", "*/*")) }
                        )
                    }
                } else {
                    items(items = pagedB, key = { it.id }) { flag ->
                        val isInA = (flag.code.isNotBlank() && fileACodesSet.contains(flag.code)) ||
                            (!flag.isUnknown && fileANamesSet.contains(flag.name.lowercase(Locale.ROOT)))
                        TransferUniversalFlagCard(
                            flag = flag,
                            side = TransferFileSide.FILE_B,
                            isSelected = selectedFileBIds.contains(flag.id),
                            isExpanded = expandedFlagIds.contains(flag.id),
                            isAlreadyInPeer = isInA,
                            selectedSubFlagIds = selectedFileBSubFlagIdsByParent[flag.id] ?: emptySet(),
                            onToggleSelect = { transferViewModel.toggleFileBSelection(flag.id) },
                            onToggleExpand = { transferViewModel.toggleFlagExpanded(flag.id) },
                            onEdit = { editingTarget = TransferFileSide.FILE_B to flag },
                            onPrimaryTransfer = { transferViewModel.prepareTransferFromBToA(flag) },
                            onDelete = { transferViewModel.deleteFlagFromFileB(flag.id) },
                            onTogglePin = { transferViewModel.togglePinFlag(TransferFileSide.FILE_B, flag.id) },
                            onToggleBookmark = { transferViewModel.toggleBookmarkFlag(TransferFileSide.FILE_B, flag.id) },
                            onCopyAsJson = { transferViewModel.copyFlagAsJsonToClipboard(flag) },
                            onDuplicateDraft = { transferViewModel.duplicateFlagAsDraft(TransferFileSide.FILE_B, flag) },
                            onResetFlag = { transferViewModel.resetEditedFlag(TransferFileSide.FILE_B, flag.id) },
                            onToggleSubFlagSelect = { subId -> transferViewModel.toggleFileBSubFlagSelection(flag.id, subId) },
                            onToggleSubFlagEnabled = { subId, enabledNow ->
                                transferViewModel.setSubFlagEnabled(TransferFileSide.FILE_B, flag.id, subId, enabledNow)
                            },
                            onSetAllSubFlagsEnabledInParent = { enabledNow ->
                                transferViewModel.setAllSubFlagsEnabledForParent(TransferFileSide.FILE_B, flag.id, enabledNow)
                            },
                            onCopySingleSubFlag = {},
                            onCopySelectedSubFlagsInParent = {},
                            onCopyAllSubFlagsInParent = {}
                        )
                    }

                    if (pagedB.size < filteredB.size) {
                        item(key = "load_more_b") {
                            Button(
                                onClick = { transferViewModel.loadMoreB() },
                                colors = ButtonDefaults.buttonColors(containerColor = theme.cardContainerColor(), contentColor = theme.accent),
                                shape = RoundedCornerShape(theme.buttonRadius),
                                modifier = Modifier.fillMaxWidth().heightIn(min = theme.minTouchTarget).border(1.dp, theme.accentBorder, RoundedCornerShape(theme.buttonRadius))
                            ) {
                                Text("Load More File B (${filteredB.size - pagedB.size} remaining)", fontFamily = theme.fontButton, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            TransferSubTab.COMPARE_CONFLICTS -> {
                item(key = "compare_conflicts_section") {
                    TransferCompareAndConflictsSection(
                        report = comparisonReport,
                        onExportConflictReport = { filenamePromptKind = TransferExportKind.CONFLICT_REPORT },
                        onExportDiffReport = { filenamePromptKind = TransferExportKind.DIFF_REPORT },
                        onPreviewReport = { previewExportKind = it }
                    )
                }
            }

            TransferSubTab.REPORTS_EXPORTS -> {
                item(key = "reports_exports_section") {
                    TransferReportsAndProductivitySection(
                        history = transferHistory,
                        presets = transferPresets,
                        savedDrafts = savedDrafts,
                        snapshots = snapshots,
                        recentOperations = recentOperations,
                        onTriggerExport = { filenamePromptKind = it },
                        onPreviewExport = { previewExportKind = it },
                        onShareReport = { transferViewModel.shareTransferReport() },
                        onShareSelectedFlags = { transferViewModel.shareSelectedFlags() },
                        onCopySelectedAsJson = { transferViewModel.copySelectedFlagsAsJsonToClipboard() },
                        onSavePreset = { transferViewModel.saveCurrentAsPreset(it) },
                        onApplyPreset = { transferViewModel.applyPreset(it) },
                        onDeletePreset = { transferViewModel.deletePreset(it) },
                        onRestoreDraft = { side, draft -> transferViewModel.restoreSavedDraftInto(side, draft) },
                        onDeleteDraft = { transferViewModel.deleteSavedDraft(it) },
                        onRestoreSnapshot = { transferViewModel.restoreSnapshot(it) },
                        onClearHistory = { transferViewModel.clearTransferHistoryConfirmed() }
                    )
                }
            }
        }
    } // end LazyColumn

        // Floating Scroll-to-Beginning Button (independent for File A & File B)
        AnimatedVisibility(
            visible = showToBeginningButton,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp)
        ) {
            Surface(
                onClick = {
                    coroutineScope.launch {
                        if (activeSubTab == TransferSubTab.FILE_A_TRANSFER) {
                            listStateA.animateScrollToItem(firstFlagIndexA)
                        } else if (activeSubTab == TransferSubTab.FILE_B_BROWSER) {
                            listStateB.animateScrollToItem(firstFlagIndexB)
                        }
                    }
                },
                color = theme.accent,
                contentColor = theme.onAccent,
                shape = RoundedCornerShape(24.dp),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .heightIn(min = theme.minTouchTarget)
                    .testTag("btn_to_beginning")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowUpward,
                        contentDescription = "Jump to first flag",
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "↑ To Beginning",
                        fontFamily = theme.fontButton,
                        fontSize = theme.scaledSp(12f),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    } // end root Box

    // Individual Flag Detail & Editor Dialog
    editingTarget?.let { (side, targetFlag) ->
        val historyForFlag = changeHistory.filter { it.flagId == targetFlag.id || it.flagCode == targetFlag.code }
        FlagEditDetailDialog(
            flag = targetFlag,
            side = side,
            flagChangeHistory = historyForFlag,
            onDismiss = { editingTarget = null },
            onSaveChanges = { edited -> transferViewModel.saveEditedFlag(side, edited) },
            onCopyEditedToB = { edited -> transferViewModel.prepareTransferSingleFlagToB(edited) },
            onSaveAsDraft = { edited, title -> transferViewModel.saveFlagAsLocalDraft(edited, title) },
            onResetToOriginal = { transferViewModel.resetEditedFlag(side, targetFlag.id) }
        )
    }

    // Transfer Confirmation & Conflict Resolution Dialog
    pendingTransfer?.let { req ->
        TransferConfirmationAndConflictDialog(
            request = req,
            onActionChange = { incomingId, action -> transferViewModel.updateConflictActionForItem(incomingId, action) },
            onApplyToAllConflicts = { action, saveDefault -> transferViewModel.applyActionToAllPendingConflicts(action, saveDefault) },
            onConfirm = {
                transferViewModel.confirmPendingTransfer()
                if (req.toFileB) activeSubTab = TransferSubTab.FILE_B_BROWSER
            },
            onDismiss = { transferViewModel.dismissPendingTransfer() }
        )
    }

    // Advanced Selection & Collections Dialog (Independent File A / File B)
    if (showAdvancedSelection) {
        AdvancedSelectionDialog(
            activeSide = advancedSelectionSide,
            activeCategoryFilter = if (advancedSelectionSide == TransferFileSide.FILE_A) categoryFilter else fileBCategoryFilter,
            categories = if (advancedSelectionSide == TransferFileSide.FILE_A) availableCategories else availableCategoriesB,
            categoryCounts = if (advancedSelectionSide == TransferFileSide.FILE_A) categoryCountsA else categoryCountsB,
            savedGroups = selectionGroups,
            onSelectNumberRange = { side, from, to, applyCatFilter, replaceExisting ->
                transferViewModel.selectByNumberRange(side, from, to, applyCatFilter, replaceExisting)
            },
            onSelectCodeRange = { minC, maxC -> transferViewModel.selectByCodeRange(minC, maxC) },
            onSelectByName = { q -> transferViewModel.selectByUniversalName(q) },
            onSelectCategoryFlags = { side, cat, includeSubs ->
                transferViewModel.selectCategoryFlags(side, cat, includeSubs)
            },
            onDeselectCategoryFlags = { side, cat ->
                transferViewModel.deselectCategoryFlags(side, cat)
            },
            onSelectCategorySubFlags = { side, cat ->
                transferViewModel.selectCategorySubFlags(side, cat)
            },
            onSelectBySubFlagCount = { minS, maxS -> transferViewModel.selectBySubFlagCount(minS, maxS) },
            onSaveSelectionGroup = { side, name -> transferViewModel.saveSelectionCollection(side, name) },
            onRenameGroup = { groupId, newName -> transferViewModel.renameSelectionCollection(groupId, newName) },
            onRestoreGroup = { side, g ->
                transferViewModel.restoreSelectionCollection(side, g)
                showAdvancedSelection = false
            },
            onDeleteGroup = { id -> transferViewModel.deleteSelectionGroup(id) },
            onExportGroup = { g ->
                pendingExportCollection = g
                val safeName = g.name.replace(Regex("[^A-Za-z0-9._-]"), "_") + ".json"
                exportCollectionLauncher.launch(safeName)
            },
            onCopyGroupToB = { g ->
                showAdvancedSelection = false
                transferViewModel.copySelectionCollectionToFileB(g)
            },
            onDismiss = { showAdvancedSelection = false }
        )
    }

    // Bulk Edit & Find/Replace Dialog
    if (showBulkEditDialog) {
        BulkEditAndFindReplaceDialog(
            selectedCount = selectedFlagIds.size,
            onApply = { find, replace, names, codes, subs, cat ->
                transferViewModel.applyBulkFindAndReplace(find, replace, names, codes, subs, cat)
            },
            onDismiss = { showBulkEditDialog = false }
        )
    }

    // Ask-Filename Prompt before SAF Export
    filenamePromptKind?.let { kind ->
        val suggestedName = when (kind) {
            TransferExportKind.FILE_B -> fileBMeta?.fileName?.let {
                if (it.endsWith(".json")) it.removeSuffix(".json") + "_updated.json" else "${it}_updated.json"
            } ?: kind.defaultFileName
            TransferExportKind.FILE_A -> fileAMeta?.fileName?.let {
                if (it.endsWith(".json")) it.removeSuffix(".json") + "_edited.json" else "${it}_edited.json"
            } ?: kind.defaultFileName
            else -> kind.defaultFileName
        }
        TransferFilenamePromptDialog(
            title = kind.title,
            initialFileName = suggestedName,
            onConfirmFileName = { chosenName ->
                filenamePromptKind = null
                pendingSafExportKind = kind
                exportSaveLauncher.launch(chosenName)
            },
            onDismiss = { filenamePromptKind = null }
        )
    }

    // Quick Report / Export Preview Modal
    previewExportKind?.let { kind ->
        val content = remember(kind) { transferViewModel.buildExportContent(kind) }
        QuickTextExportModal(
            title = kind.title,
            content = content,
            onCopy = {
                clipboard.setPrimaryClip(AnnotatedString(content))
                Toast.makeText(context, "Copied ${kind.title}", Toast.LENGTH_SHORT).show()
            },
            onShare = {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, content)
                }
                context.startActivity(Intent.createChooser(shareIntent, kind.title))
            },
            onSaveToDevice = {
                previewExportKind = null
                filenamePromptKind = kind
            },
            onDismiss = { previewExportKind = null }
        )
    }
}

private fun androidx.compose.ui.platform.ClipboardManager.setPrimaryClip(text: AnnotatedString) {
    setText(text)
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
    accent: Color? = null,
    onClick: () -> Unit
) {
    val theme = LocalMetaTheme.current
    val resolvedAccent = accent ?: theme.accent
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) resolvedAccent.copy(alpha = 0.18f) else theme.cardContainerColor())
            .border(1.dp, if (selected) resolvedAccent else theme.border, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = if (selected) resolvedAccent else theme.textSecondary,
            fontFamily = theme.fontButton,
            fontSize = theme.scaledSp(11f),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false
        )
    }
}
