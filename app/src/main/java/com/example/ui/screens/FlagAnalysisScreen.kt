package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.FlagAnalysisAdvancedEngine
import com.example.data.FlagAnalysisEngine
import com.example.data.MetaToolsSharedUtils
import com.example.model.AnalyzedSubFlag
import com.example.model.AnalyzedUniversalFlag
import com.example.model.BackupFileType
import com.example.model.FlagAnalysisFilter
import com.example.model.ModifiedStateFilter
import com.example.model.OriginalStateFilter
import com.example.model.ParsedBackupState
import com.example.model.UniversalRollupState
import com.example.ui.components.BannerTone
import com.example.ui.components.FlagAnalysisBulkSelectionBar
import com.example.ui.components.FlagAnalysisCollectionsCard
import com.example.ui.components.FlagAnalysisHistoryAndSpecializedExportsCard
import com.example.ui.components.FlagAnalysisIntegrityCard
import com.example.ui.components.FlagAnalysisMultiBackupCompareCard
import com.example.ui.components.FlagStateDistributionChartCard
import com.example.ui.components.QuickTextExportModal
import com.example.ui.components.RecentActivityDrawerCard
import com.example.ui.components.ToolSubTabItem
import com.example.ui.components.ToolSubTabStrip
import com.example.ui.components.ValidationNoticeBanner
import com.example.ui.theme.AccentGreen
import com.example.ui.theme.AccentGreenContainer
import com.example.ui.theme.AmoledBackground
import com.example.ui.theme.AmoledBorder
import com.example.ui.theme.AmoledCard
import com.example.ui.theme.DangerRed
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.theme.WarningYellow
import com.example.viewmodel.MetaToolsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.Locale

private enum class FlagAnalysisSubTab {
    INSPECTOR,
    ANALYTICS,
    COMPARE,
    COLLECTIONS
}

@Composable
fun FlagAnalysisScreen(
    viewModel: MetaToolsViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val clipboardManager = LocalClipboardManager.current

    val state by viewModel.flagAnalysisState.collectAsStateWithLifecycle()
    val isAnalyzing by viewModel.isAnalyzingBackup.collectAsStateWithLifecycle()
    val searchQuery by viewModel.flagAnalysisSearchQuery.collectAsStateWithLifecycle()
    val activeFilter by viewModel.flagAnalysisFilter.collectAsStateWithLifecycle()
    val originalStateFilter by viewModel.originalStateFilter.collectAsStateWithLifecycle()
    val modifiedStateFilter by viewModel.modifiedStateFilter.collectAsStateWithLifecycle()
    val selectedSubKeys by viewModel.selectedAnalysisSubFlags.collectAsStateWithLifecycle()
    val changeHistory by viewModel.analysisChangeHistory.collectAsStateWithLifecycle()
    val loadedSlots by viewModel.loadedBackupSlots.collectAsStateWithLifecycle()
    val activeSlotId by viewModel.activeBackupSlotId.collectAsStateWithLifecycle()
    val multiBackupCompareReport by viewModel.multiBackupCompareReport.collectAsStateWithLifecycle()
    val savedCollections by viewModel.savedAnalysisCollections.collectAsStateWithLifecycle()
    val collectionComparisonResult by viewModel.collectionComparisonResult.collectAsStateWithLifecycle()
    val integrityReport by viewModel.analysisIntegrityReport.collectAsStateWithLifecycle()
    val categoryStats by viewModel.analysisCategoryStats.collectAsStateWithLifecycle()
    val hasSavedSession by viewModel.hasSavedAnalysisSession.collectAsStateWithLifecycle()

    var activeSubTab by remember { mutableStateOf(FlagAnalysisSubTab.INSPECTOR) }
    var showCompareDialog by remember { mutableStateOf(false) }
    var showUnmappedDialog by remember { mutableStateOf(false) }
    var showCategorySummaryDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showSaveCollectionDialog by remember { mutableStateOf(false) }
    var exportFileNameInput by remember { mutableStateOf("") }
    var exportValidationErrors by remember { mutableStateOf<List<String>>(emptyList()) }
    var pendingExportContent by remember { mutableStateOf<String?>(null) }

    var quickModalTitle by remember { mutableStateOf<String?>(null) }
    var quickModalContent by remember { mutableStateOf("") }
    var quickModalSuggestedName by remember { mutableStateOf("flag_analysis_export.json") }

    // Intercept hardware/system back button
    BackHandler {
        onBack()
    }

    // SAF Import Launcher (iBackup and JSON)
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                try {
                    val displayName = MetaToolsSharedUtils.queryDisplayName(context, uri) ?: "imported_backup.json"
                    val content = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { inputStream ->
                            BufferedReader(InputStreamReader(inputStream)).readText()
                        } ?: throw IllegalStateException("Could not read file from storage")
                    }
                    viewModel.loadBackupForAnalysis(content, displayName)
                } catch (e: Exception) {
                    Toast.makeText(context, "Failed to read file: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // SAF Secondary Backup Slot Import Launcher
    val addBackupSlotLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                try {
                    val displayName = MetaToolsSharedUtils.queryDisplayName(context, uri) ?: "compare_backup.json"
                    val content = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { inputStream ->
                            BufferedReader(InputStreamReader(inputStream)).readText()
                        } ?: throw IllegalStateException("Could not read comparison file")
                    }
                    viewModel.addBackupSlotForComparison(content, displayName)
                } catch (e: Exception) {
                    Toast.makeText(context, "Failed to read slot: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // SAF Import Collections JSON Launcher
    val importCollectionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                try {
                    val content = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { inputStream ->
                            BufferedReader(InputStreamReader(inputStream)).readText()
                        } ?: throw IllegalStateException("Could not read collections file")
                    }
                    viewModel.importCollectionsFromJson(content)
                } catch (e: Exception) {
                    Toast.makeText(context, "Import error: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // SAF Export Launcher
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri: Uri? ->
        if (uri != null && pendingExportContent != null) {
            coroutineScope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                            outputStream.write(pendingExportContent!!.toByteArray(Charsets.UTF_8))
                            outputStream.flush()
                        } ?: throw IllegalStateException("Could not open destination file")
                    }
                    Toast.makeText(context, "Exported backup saved successfully!", Toast.LENGTH_LONG).show()
                    showExportDialog = false
                    pendingExportContent = null
                } catch (e: Exception) {
                    Toast.makeText(context, "Export error: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // SAF Quick Save Text/Report Launcher
    val quickSaveTextLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri: Uri? ->
        if (uri != null && quickModalTitle != null) {
            coroutineScope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                            outputStream.write(quickModalContent.toByteArray(Charsets.UTF_8))
                            outputStream.flush()
                        } ?: throw IllegalStateException("Could not open destination file")
                    }
                    Toast.makeText(context, "Saved $quickModalSuggestedName", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(context, "Save failed: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun openQuickExport(title: String, content: String, suggestedFileName: String) {
        quickModalTitle = title
        quickModalContent = content
        quickModalSuggestedName = suggestedFileName
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AmoledBackground)
    ) {
        // Top App Bar
        FlagAnalysisTopBar(
            backupState = state,
            isAnalyzing = isAnalyzing,
            onBack = onBack,
            onClear = {
                viewModel.clearFlagAnalysis()
                activeSubTab = FlagAnalysisSubTab.INSPECTOR
            }
        )

        if (isAnalyzing) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CircularProgressIndicator(color = AccentGreen)
                    Text(
                        text = "Analyzing MetaConfig backup and resolving flag names...",
                        color = TextSecondary,
                        fontSize = 14.sp
                    )
                }
            }
        } else if (state == null) {
            val recentFiles = remember(state) {
                MetaToolsSharedUtils.getRecentFiles(context, "flag_analysis")
            }
            // Import Welcome Screen
            EmptyAnalysisImportView(
                hasSavedSession = hasSavedSession,
                recentFiles = recentFiles,
                onRestoreSession = { viewModel.restoreSavedFlagAnalysisSession() },
                onDismissSession = { viewModel.dismissSavedFlagAnalysisSession() },
                onImportIBackup = {
                    importLauncher.launch(arrayOf("*/*", "application/json", "application/octet-stream"))
                },
                onImportJson = {
                    importLauncher.launch(arrayOf("application/json", "*/*"))
                }
            )
        } else {
            // Backup Loaded View
            val currentState = state!!
            val stats = remember(currentState) {
                FlagAnalysisEngine.calculateDashboardStats(currentState.flags)
            }

            // Filter flags using search, primary chip, original state filter, and modified state filter
            val filteredFlags = remember(
                currentState.flags,
                searchQuery,
                activeFilter,
                originalStateFilter,
                modifiedStateFilter
            ) {
                filterFlags(
                    flags = currentState.flags,
                    query = searchQuery,
                    filter = activeFilter,
                    origFilter = originalStateFilter,
                    modFilter = modifiedStateFilter
                )
            }

            // Group by category
            val categoryGroups = remember(filteredFlags) {
                filteredFlags.groupBy { it.category }
            }

            // Expanded categories state
            var expandedCategorySet by remember { mutableStateOf<Set<String>>(emptySet()) }

            ToolSubTabStrip(
                tabs = listOf(
                    ToolSubTabItem(
                        key = FlagAnalysisSubTab.INSPECTOR,
                        label = "Inspector",
                        badge = "${stats.totalUniversalFlags}",
                        testTag = "subtab_analysis_inspector"
                    ),
                    ToolSubTabItem(
                        key = FlagAnalysisSubTab.ANALYTICS,
                        label = "Analytics & Integrity",
                        badge = integrityReport?.let { "${it.integrityScore}%" },
                        accent = InfoBlue,
                        testTag = "subtab_analysis_analytics"
                    ),
                    ToolSubTabItem(
                        key = FlagAnalysisSubTab.COMPARE,
                        label = "Compare Backups",
                        badge = if (loadedSlots.isNotEmpty()) "${loadedSlots.size}" else null,
                        accent = WarningYellow,
                        testTag = "subtab_analysis_compare"
                    ),
                    ToolSubTabItem(
                        key = FlagAnalysisSubTab.COLLECTIONS,
                        label = "Collections & Exports",
                        badge = if (savedCollections.isNotEmpty() || changeHistory.isNotEmpty()) {
                            "${savedCollections.size}/${changeHistory.size}"
                        } else null,
                        testTag = "subtab_analysis_collections"
                    )
                ),
                selectedTab = activeSubTab,
                onSelectTab = { activeSubTab = it },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )

            when (activeSubTab) {
                FlagAnalysisSubTab.INSPECTOR -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item { Spacer(modifier = Modifier.height(2.dp)) }

                        // Dashboard Card
                        item {
                            AnalysisDashboardCard(
                                state = currentState,
                                stats = stats,
                                onExportClick = {
                                    val validationErrors = FlagAnalysisEngine.validateBackup(currentState)
                                    exportValidationErrors = validationErrors
                                    val exportResult = FlagAnalysisEngine.generateExportContent(currentState)
                                    if (exportResult.isSuccess) {
                                        pendingExportContent = exportResult.getOrThrow()
                                        exportFileNameInput = FlagAnalysisEngine.getSuggestedExportFileName(currentState)
                                        showExportDialog = true
                                    } else {
                                        Toast.makeText(
                                            context,
                                            "Error preparing export: ${exportResult.exceptionOrNull()?.message}",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                },
                                onCompareClick = { showCompareDialog = true },
                                onUnmappedClick = { showUnmappedDialog = true },
                                onCategorySummaryClick = { showCategorySummaryDialog = true },
                                onEnableAll = { viewModel.setAnalysisAllFlagsState(true) },
                                onDisableAll = { viewModel.setAnalysisAllFlagsState(false) },
                                onResetAll = { viewModel.resetAllAnalysisFlags() }
                            )
                        }

                        // Multi-select bulk bar
                        if (selectedSubKeys.isNotEmpty()) {
                            item {
                                FlagAnalysisBulkSelectionBar(
                                    selectedCount = selectedSubKeys.size,
                                    onBulkEnable = { viewModel.applyBulkStateToSelectedAnalysisSubFlags(true) },
                                    onBulkDisable = { viewModel.applyBulkStateToSelectedAnalysisSubFlags(false) },
                                    onBulkRestore = { viewModel.applyBulkStateToSelectedAnalysisSubFlags(null) },
                                    onInvertSelection = { viewModel.invertAnalysisSelection() },
                                    onCopySelectedText = {
                                        val txt = FlagAnalysisAdvancedEngine.formatSelectedEntriesForCopy(
                                            currentState.flags,
                                            selectedSubKeys,
                                            asJson = false
                                        )
                                        clipboardManager.setText(AnnotatedString(txt))
                                        Toast.makeText(context, "Copied ${selectedSubKeys.size} selected flags", Toast.LENGTH_SHORT).show()
                                    },
                                    onCopySelectedJson = {
                                        val jsonTxt = FlagAnalysisAdvancedEngine.formatSelectedEntriesForCopy(
                                            currentState.flags,
                                            selectedSubKeys,
                                            asJson = true
                                        )
                                        clipboardManager.setText(AnnotatedString(jsonTxt))
                                        Toast.makeText(context, "Copied selected flags as JSON", Toast.LENGTH_SHORT).show()
                                    },
                                    onSaveAsCollection = { showSaveCollectionDialog = true },
                                    onClearSelection = { viewModel.clearAnalysisSelection() }
                                )
                            }
                        }

                        // Search & Filter Section
                        item {
                            AnalysisSearchAndFilterBar(
                                searchQuery = searchQuery,
                                onQueryChanged = { viewModel.setFlagAnalysisSearchQuery(it) },
                                activeFilter = activeFilter,
                                onFilterSelected = { viewModel.setFlagAnalysisFilter(it) },
                                originalFilter = originalStateFilter,
                                onOriginalFilterSelected = { viewModel.setOriginalStateFilter(it) },
                                modifiedFilter = modifiedStateFilter,
                                onModifiedFilterSelected = { viewModel.setModifiedStateFilter(it) },
                                stats = stats
                            )
                        }

                        if (filteredFlags.isEmpty()) {
                            item {
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, AmoledBorder, RoundedCornerShape(12.dp)),
                                    colors = CardDefaults.cardColors(containerColor = AmoledCard)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.FilterList,
                                            contentDescription = null,
                                            tint = TextTertiary,
                                            modifier = Modifier.size(36.dp)
                                        )
                                        Text(
                                            text = "No flags match current filters",
                                            color = TextPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Try clearing your search query or resetting filter chips",
                                            color = TextSecondary,
                                            fontSize = 12.5.sp
                                        )
                                    }
                                }
                            }
                        } else {
                            // Category Accordion List
                            items(categoryGroups.keys.toList()) { categoryName ->
                                val flagsInCat = categoryGroups[categoryName] ?: emptyList()
                                val isExpanded = expandedCategorySet.contains(categoryName)
                                val catModifiedCount = flagsInCat.sumOf { f -> f.subFlags.count { it.isModified } }
                                val catEnabledCount = flagsInCat.sumOf { it.enabledSubFlags }
                                val catTotalSub = flagsInCat.sumOf { it.totalSubFlags }

                                CategoryAccordionCard(
                                    categoryName = categoryName,
                                    flags = flagsInCat,
                                    totalSubFlags = catTotalSub,
                                    enabledSubFlags = catEnabledCount,
                                    modifiedCount = catModifiedCount,
                                    isExpanded = isExpanded,
                                    selectedSubKeys = selectedSubKeys,
                                    onToggleExpand = {
                                        expandedCategorySet = if (isExpanded) {
                                            expandedCategorySet - categoryName
                                        } else {
                                            expandedCategorySet + categoryName
                                        }
                                    },
                                    onEnableAllInCat = {
                                        viewModel.setAnalysisCategoryState(categoryName, true)
                                    },
                                    onDisableAllInCat = {
                                        viewModel.setAnalysisCategoryState(categoryName, false)
                                    },
                                    onSelectAllInCat = {
                                        viewModel.selectAllInCategoryForAnalysis(categoryName)
                                    },
                                    onSelectUniversal = { uCode ->
                                        viewModel.selectUniversalFlagForAnalysis(uCode)
                                    },
                                    onToggleSelectSubFlag = { key ->
                                        viewModel.toggleSelectAnalysisSubFlag(key)
                                    },
                                    onToggleSubFlag = { uCode, sCode ->
                                        viewModel.toggleAnalysisSubFlag(uCode, sCode)
                                    },
                                    onResetSubFlag = { uCode, sCode ->
                                        viewModel.resetAnalysisSubFlag(uCode, sCode)
                                    }
                                )
                            }
                        }

                        item { Spacer(modifier = Modifier.height(24.dp)) }
                    }
                }

                FlagAnalysisSubTab.ANALYTICS -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        FlagStateDistributionChartCard(
                            state = currentState,
                            categoryStats = categoryStats
                        )
                        integrityReport?.let { report ->
                            FlagAnalysisIntegrityCard(
                                integrity = report,
                                onExportReport = {
                                    openQuickExport(
                                        title = "Backup Integrity Report",
                                        content = FlagAnalysisAdvancedEngine.generateValidationReport(report, asJson = false),
                                        suggestedFileName = "${currentState.fileName.substringBeforeLast('.')}_integrity.txt"
                                    )
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(20.dp))
                    }
                }

                FlagAnalysisSubTab.COMPARE -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        FlagAnalysisMultiBackupCompareCard(
                            slots = loadedSlots,
                            activeSlotId = activeSlotId,
                            comparisonReport = multiBackupCompareReport,
                            onImportAdditionalSlot = {
                                addBackupSlotLauncher.launch(arrayOf("*/*", "application/json", "application/octet-stream"))
                            },
                            onSwitchSlot = { slot -> viewModel.switchActiveBackupSlot(slot) },
                            onCompareBeforeAfterCurrent = { viewModel.compareBeforeAfterCurrentEdits() },
                            onCompareTwoSlots = { a, b -> viewModel.compareTwoLoadedSlots(a, b) }
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                    }
                }

                FlagAnalysisSubTab.COLLECTIONS -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        FlagAnalysisCollectionsCard(
                            collections = savedCollections,
                            selectedCount = selectedSubKeys.size,
                            onCreateFromSelection = { name, desc -> viewModel.saveAnalysisCollection(name, desc) },
                            onApplyCollection = { col -> viewModel.applyAnalysisCollection(col) },
                            onDeleteCollection = { id -> viewModel.deleteAnalysisCollection(id) },
                            onCompareTwoCollections = { a, b -> viewModel.compareSavedCollections(a, b) },
                            comparisonResult = collectionComparisonResult,
                            onExportCollectionsJson = {
                                openQuickExport(
                                    title = "Saved Flag Collections (JSON)",
                                    content = FlagAnalysisAdvancedEngine.serializeCollectionsJson(savedCollections),
                                    suggestedFileName = "flag_collections.json"
                                )
                            },
                            onImportCollections = {
                                importCollectionsLauncher.launch(arrayOf("application/json", "*/*"))
                            }
                        )

                        FlagAnalysisHistoryAndSpecializedExportsCard(
                            history = changeHistory,
                            onRevertEntry = { entry -> viewModel.undoAnalysisChangeEntry(entry) },
                            onExportEnabledOnly = {
                                val out = FlagAnalysisAdvancedEngine.generateEnabledOnlyBackupJson(currentState)
                                val ext = if (currentState.fileType == BackupFileType.IBACKUP) "ibackup" else "json"
                                openQuickExport(
                                    title = "Enabled-Only Backup",
                                    content = out,
                                    suggestedFileName = "${currentState.fileName.substringBeforeLast('.')}_enabled_only.$ext"
                                )
                            },
                            onExportDisabledOnly = {
                                openQuickExport(
                                    title = "Disabled-Only Flags Report",
                                    content = FlagAnalysisAdvancedEngine.generateDisabledOnlyReport(currentState, asJson = false),
                                    suggestedFileName = "${currentState.fileName.substringBeforeLast('.')}_disabled.txt"
                                )
                            },
                            onExportModifiedOnly = {
                                openQuickExport(
                                    title = "Modified-Only Changes Report",
                                    content = FlagAnalysisAdvancedEngine.generateModifiedOnlyReport(currentState, asJson = false),
                                    suggestedFileName = "${currentState.fileName.substringBeforeLast('.')}_modified.txt"
                                )
                            },
                            onExportUniversalRollup = {
                                openQuickExport(
                                    title = "Universal & Subflag State Summary",
                                    content = FlagAnalysisAdvancedEngine.generateUniversalAndSubFlagStateReport(currentState, asJson = false),
                                    suggestedFileName = "${currentState.fileName.substringBeforeLast('.')}_summary.txt"
                                )
                            },
                            onExportHistoryLog = {
                                openQuickExport(
                                    title = "Session Change History Log",
                                    content = FlagAnalysisAdvancedEngine.generateChangeHistoryReport(changeHistory, asJson = false),
                                    suggestedFileName = "${currentState.fileName.substringBeforeLast('.')}_history.txt"
                                )
                            }
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                    }
                }
            }
        }
    }

    // Save Selection as Collection Dialog (from Bulk Bar)
    if (showSaveCollectionDialog) {
        var colName by remember { mutableStateOf("") }
        var colDesc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSaveCollectionDialog = false },
            containerColor = AmoledCard,
            title = { Text("Save Selection as Collection", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = colName,
                        onValueChange = { colName = it },
                        label = { Text("Collection Name") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = colDesc,
                        onValueChange = { colDesc = it },
                        label = { Text("Description (Optional)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (colName.isNotBlank()) {
                            viewModel.saveAnalysisCollection(colName.trim(), colDesc.trim())
                            showSaveCollectionDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentGreen, contentColor = Color.Black)
                ) {
                    Text("Save (${selectedSubKeys.size})", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveCollectionDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    // Quick Export Modal (Copy / Share / Save to Device)
    if (quickModalTitle != null) {
        QuickTextExportModal(
            title = quickModalTitle!!,
            content = quickModalContent,
            onCopy = {
                clipboardManager.setText(AnnotatedString(quickModalContent))
                Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
            },
            onShare = {
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, quickModalTitle)
                    putExtra(Intent.EXTRA_TEXT, quickModalContent)
                }
                context.startActivity(Intent.createChooser(sendIntent, quickModalTitle))
            },
            onSaveToDevice = {
                quickSaveTextLauncher.launch(quickModalSuggestedName)
            },
            onDismiss = { quickModalTitle = null }
        )
    }

    // Compare Dialog
    if (showCompareDialog && state != null) {
        val modifiedList = remember(state) {
            FlagAnalysisEngine.getModifiedFlags(state!!.flags)
        }
        CompareChangesDialog(
            modifiedFlags = modifiedList,
            onDismiss = { showCompareDialog = false },
            onRevert = { uCode, sCode ->
                viewModel.resetAnalysisSubFlag(uCode, sCode)
            },
            onResetAll = {
                viewModel.resetAllAnalysisFlags()
                showCompareDialog = false
            }
        )
    }

    // Unmapped Flags Dialog
    if (showUnmappedDialog && state != null) {
        val unmappedList = remember(state) {
            FlagAnalysisEngine.getUnmappedFlags(state!!.flags)
        }
        UnmappedFlagsDialog(
            unmappedFlags = unmappedList,
            onDismiss = { showUnmappedDialog = false },
            onCopy = { text, label ->
                clipboardManager.setText(AnnotatedString(text))
                Toast.makeText(context, "Copied $label to clipboard", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // Category Summary Dialog
    if (showCategorySummaryDialog && state != null) {
        val summaries = remember(state) {
            FlagAnalysisEngine.getCategorySummaries(state!!.flags)
        }
        CategorySummaryDialog(
            summaries = summaries,
            onDismiss = { showCategorySummaryDialog = false }
        )
    }

    // Export Dialog
    if (showExportDialog && state != null) {
        ExportBackupDialog(
            state = state!!,
            fileNameInput = exportFileNameInput,
            validationErrors = exportValidationErrors,
            onFileNameChanged = { exportFileNameInput = it },
            onDismiss = { showExportDialog = false },
            onConfirmExport = {
                val finalName = exportFileNameInput.trim().ifEmpty {
                    FlagAnalysisEngine.getSuggestedExportFileName(state!!)
                }
                exportLauncher.launch(finalName)
            }
        )
    }
}

/**
 * Filter utility for flags based on search text, state chip, original state filter, and modified state filter.
 */
private fun filterFlags(
    flags: List<AnalyzedUniversalFlag>,
    query: String,
    filter: FlagAnalysisFilter,
    origFilter: OriginalStateFilter = OriginalStateFilter.ANY,
    modFilter: ModifiedStateFilter = ModifiedStateFilter.ANY
): List<AnalyzedUniversalFlag> {
    val trimmed = query.trim().lowercase(Locale.ROOT)

    return flags.mapNotNull { uFlag ->
        if (!FlagAnalysisAdvancedEngine.matchesOriginalAndModifiedFilters(uFlag, origFilter, modFilter)) {
            return@mapNotNull null
        }

        val matchesQuery = if (trimmed.isEmpty()) {
            true
        } else {
            uFlag.name.lowercase(Locale.ROOT).contains(trimmed) ||
                uFlag.code.contains(trimmed) ||
                uFlag.category.lowercase(Locale.ROOT).contains(trimmed) ||
                uFlag.subFlags.any {
                    it.name.lowercase(Locale.ROOT).contains(trimmed) || it.subCode.contains(trimmed)
                }
        }

        if (!matchesQuery) return@mapNotNull null

        val filteredSubFlags = when (filter) {
            FlagAnalysisFilter.ALL -> uFlag.subFlags
            FlagAnalysisFilter.ENABLED -> uFlag.subFlags.filter { it.isEnabled }
            FlagAnalysisFilter.DISABLED -> uFlag.subFlags.filter { !it.isEnabled }
            FlagAnalysisFilter.MODIFIED -> uFlag.subFlags.filter { it.isModified }
            FlagAnalysisFilter.UNKNOWN -> uFlag.subFlags.filter { it.isUnknown || uFlag.isUnknown }
        }

        // If subflags match filter or if filter is UNKNOWN and the parent flag is unknown
        if (filteredSubFlags.isNotEmpty() || (filter == FlagAnalysisFilter.UNKNOWN && uFlag.isUnknown)) {
            uFlag.copy(subFlags = if (filteredSubFlags.isNotEmpty()) filteredSubFlags else uFlag.subFlags)
        } else {
            null
        }
    }
}

@Composable
private fun FlagAnalysisTopBar(
    backupState: ParsedBackupState?,
    isAnalyzing: Boolean,
    onBack: () -> Unit,
    onClear: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("button_flag_analysis_back")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back to Tools",
                tint = TextPrimary
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Flag Analysis",
                color = TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (backupState != null) {
                    "${backupState.fileName} • ${backupState.fileType.name}"
                } else {
                    "MetaConfig backup inspector & flag manager"
                },
                color = TextSecondary,
                fontSize = 12.sp,
                maxLines = 1
            )
        }

        if (backupState != null && !isAnalyzing) {
            IconButton(
                onClick = onClear,
                modifier = Modifier.testTag("button_clear_analysis")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Close Backup",
                    tint = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun EmptyAnalysisImportView(
    hasSavedSession: Boolean,
    recentFiles: List<com.example.data.RecentFileEntry>,
    onRestoreSession: () -> Unit,
    onDismissSession: () -> Unit,
    onImportIBackup: () -> Unit,
    onImportJson: () -> Unit
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (hasSavedSession) {
            ValidationNoticeBanner(
                title = "Previous Analysis Session Available",
                message = "Resume your last inspected backup and unsaved flag edits where you left off.",
                tone = BannerTone.INFO,
                actionLabel = "Restore Last Session",
                onAction = onRestoreSession,
                onDismiss = onDismissSession,
                testTag = "analysis_session_restore_banner"
            )
        }
        // Welcome Header
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, AmoledBorder, RoundedCornerShape(14.dp)),
            colors = CardDefaults.cardColors(containerColor = AmoledCard)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(AccentGreenContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = AccentGreen,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "MetaConfig Flag Analysis",
                            color = TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Import & inspect Instagram backup files",
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Import an .ibackup or JSON backup file to automatically resolve numeric codes into readable flag names using the MetaTools mapping database, analyze enabled states by category, toggle flags, and export an updated backup file.",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
            }
        }

        // Import Options Title
        Text(
            text = "CHOOSE BACKUP TYPE TO IMPORT",
            color = TextTertiary,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp
        )

        // Card 1: Import iBackup
        Card(
            onClick = onImportIBackup,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, AmoledBorder, RoundedCornerShape(14.dp))
                .testTag("card_import_ibackup"),
            colors = CardDefaults.cardColors(containerColor = AmoledCard)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(AccentGreenContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.FileUpload,
                        contentDescription = null,
                        tint = AccentGreen,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Import iBackup",
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Standard Instagram backup file containing manifest_version and info block",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                }

                Button(
                    onClick = onImportIBackup,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AccentGreen,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("button_import_ibackup_action")
                ) {
                    Text("Select", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }

        // Card 2: Import JSON
        Card(
            onClick = onImportJson,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, AmoledBorder, RoundedCornerShape(14.dp))
                .testTag("card_import_json"),
            colors = CardDefaults.cardColors(containerColor = AmoledCard)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF262626)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Layers,
                        contentDescription = null,
                        tint = Color(0xFF64B5F6),
                        modifier = Modifier.size(26.dp)
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Import JSON Backup",
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Standalone JSON dictionary mapping universal flag codes to sub-flag states",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                }

                Button(
                    onClick = onImportJson,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF1E88E5),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("button_import_json_action")
                ) {
                    Text("Select", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }

        // Features Checklist
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, AmoledBorder, RoundedCornerShape(14.dp)),
            colors = CardDefaults.cardColors(containerColor = AmoledCard)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "WHAT THIS TOOL DOES",
                    color = TextTertiary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                )

                FeatureBenefitRow(
                    icon = Icons.Default.CheckCircle,
                    title = "Automatic Name Resolution",
                    description = "Resolves numeric universal codes and sub-flag codes to official human-readable names."
                )
                FeatureBenefitRow(
                    icon = Icons.Default.Layers,
                    title = "Category-Wise Grouping",
                    description = "Flags are organized into Camera, Direct, Reels, Feed, GenAI, and other categories."
                )
                FeatureBenefitRow(
                    icon = Icons.Default.Refresh,
                    title = "Interactive State Toggles & Batch Control",
                    description = "Toggle individual sub-flags or batch enable/disable by category with 1-click reset."
                )
                FeatureBenefitRow(
                    icon = Icons.Default.FileDownload,
                    title = "Lossless Export",
                    description = "Exports back to valid .ibackup or .json preserving original manifest, IDs, and qe_overrides."
                )
            }
        }

        if (recentFiles.isNotEmpty()) {
            RecentActivityDrawerCard(
                recentFiles = recentFiles,
                recentOps = emptyList(),
                testTag = "analysis_recent_files"
            )
        }
    }
}

@Composable
private fun FeatureBenefitRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = AccentGreen,
            modifier = Modifier
                .size(18.dp)
                .padding(top = 2.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(
                text = title,
                color = TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = description,
                color = TextSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }
    }
}

@Composable
private fun AnalysisDashboardCard(
    state: ParsedBackupState,
    stats: com.example.model.AnalysisDashboardStats,
    onExportClick: () -> Unit,
    onCompareClick: () -> Unit,
    onUnmappedClick: () -> Unit,
    onCategorySummaryClick: () -> Unit,
    onEnableAll: () -> Unit,
    onDisableAll: () -> Unit,
    onResetAll: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, AmoledBorder, RoundedCornerShape(14.dp)),
        colors = CardDefaults.cardColors(containerColor = AmoledCard)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header with file info
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.info?.name ?: state.fileName,
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    if (state.info != null && state.info.author.isNotBlank()) {
                        Text(
                            text = "Author: ${state.info.author} • v${state.info.version}",
                            color = TextSecondary,
                            fontSize = 11.5.sp
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (state.fileType == BackupFileType.IBACKUP) AccentGreenContainer else Color(0xFF1E3A5F))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (state.fileType == BackupFileType.IBACKUP) "iBackup v${state.manifestVersion ?: 2}" else "JSON Backup",
                        color = if (state.fileType == BackupFileType.IBACKUP) AccentGreen else Color(0xFF64B5F6),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Stats grid (5 metrics)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MetricItem(
                    label = "Universal",
                    value = stats.totalUniversalFlags.toString(),
                    color = TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                MetricItem(
                    label = "Sub-Flags",
                    value = stats.totalSubFlags.toString(),
                    color = TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                MetricItem(
                    label = "Enabled",
                    value = stats.enabledSubFlags.toString(),
                    color = AccentGreen,
                    modifier = Modifier.weight(1f)
                )
                MetricItem(
                    label = "Disabled",
                    value = stats.disabledSubFlags.toString(),
                    color = DangerRed,
                    modifier = Modifier.weight(1f)
                )
                MetricItem(
                    label = "Modified",
                    value = stats.modifiedCount.toString(),
                    color = if (stats.modifiedCount > 0) Color(0xFFBA68C8) else TextTertiary,
                    modifier = Modifier.weight(1f)
                )
            }

            // Progress bar
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Enabled Ratio",
                        color = TextSecondary,
                        fontSize = 11.5.sp
                    )
                    Text(
                        text = String.format("%.1f%%", stats.enabledPercentage),
                        color = AccentGreen,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                LinearProgressIndicator(
                    progress = { stats.enabledPercentage / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = AccentGreen,
                    trackColor = Color(0xFF262626)
                )
            }

            HorizontalDivider(color = AmoledBorder)

            // Quick Action Buttons
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onEnableAll,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("button_enable_all_backup"),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AccentGreen),
                        border = androidx.compose.foundation.BorderStroke(1.dp, AccentGreen.copy(alpha = 0.5f))
                    ) {
                        Text("Enable All", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = onDisableAll,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("button_disable_all_backup"),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerRed),
                        border = androidx.compose.foundation.BorderStroke(1.dp, DangerRed.copy(alpha = 0.5f))
                    ) {
                        Text("Disable All", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }

                    if (stats.modifiedCount > 0) {
                        OutlinedButton(
                            onClick = onResetAll,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("button_reset_all_backup"),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = WarningYellow),
                            border = androidx.compose.foundation.BorderStroke(1.dp, WarningYellow.copy(alpha = 0.5f))
                        ) {
                            Text("Reset (${stats.modifiedCount})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                // Sub-tools pills row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ActionPillButton(
                        icon = Icons.Default.CompareArrows,
                        title = "Changes (${stats.modifiedCount})",
                        onClick = onCompareClick,
                        highlight = stats.modifiedCount > 0
                    )
                    ActionPillButton(
                        icon = Icons.Default.Warning,
                        title = "Unmapped (${stats.unknownCount})",
                        onClick = onUnmappedClick,
                        highlight = stats.unknownCount > 0
                    )
                    ActionPillButton(
                        icon = Icons.Default.Layers,
                        title = "Categories",
                        onClick = onCategorySummaryClick
                    )
                }

                // Primary Export Button
                Button(
                    onClick = onExportClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("button_export_analyzed_backup"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AccentGreen,
                        contentColor = Color.Black
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.FileDownload,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Export Updated Backup",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricItem(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF181818))
            .border(1.dp, Color(0xFF262626), RoundedCornerShape(8.dp))
            .padding(vertical = 8.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = value,
                color = color,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                color = TextTertiary,
                fontSize = 10.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ActionPillButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    onClick: () -> Unit,
    highlight: Boolean = false
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (highlight) AccentGreenContainer.copy(alpha = 0.4f) else Color(0xFF1E1E1E))
            .border(
                1.dp,
                if (highlight) AccentGreen.copy(alpha = 0.5f) else AmoledBorder,
                RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (highlight) AccentGreen else TextSecondary,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = title,
                color = if (highlight) TextPrimary else TextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun AnalysisSearchAndFilterBar(
    searchQuery: String,
    onQueryChanged: (String) -> Unit,
    activeFilter: FlagAnalysisFilter,
    onFilterSelected: (FlagAnalysisFilter) -> Unit,
    originalFilter: OriginalStateFilter,
    onOriginalFilterSelected: (OriginalStateFilter) -> Unit,
    modifiedFilter: ModifiedStateFilter,
    onModifiedFilterSelected: (ModifiedStateFilter) -> Unit,
    stats: com.example.model.AnalysisDashboardStats
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Search Input
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onQueryChanged,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_flag_analysis_search"),
            placeholder = {
                Text("Search flag name, sub-flag, or code...", color = TextTertiary, fontSize = 13.sp)
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search",
                    tint = TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onQueryChanged("") }) {
                        Icon(
                            imageVector = Icons.Default.Clear,
                            contentDescription = "Clear",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = AmoledCard,
                unfocusedContainerColor = AmoledCard,
                focusedBorderColor = AccentGreen,
                unfocusedBorderColor = AmoledBorder,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary
            )
        )

        // Filter chips row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnalysisFilterChip(
                label = "All Flags (${stats.totalSubFlags})",
                selected = activeFilter == FlagAnalysisFilter.ALL,
                onClick = { onFilterSelected(FlagAnalysisFilter.ALL) }
            )
            AnalysisFilterChip(
                label = "Enabled (${stats.enabledSubFlags})",
                selected = activeFilter == FlagAnalysisFilter.ENABLED,
                onClick = { onFilterSelected(FlagAnalysisFilter.ENABLED) }
            )
            AnalysisFilterChip(
                label = "Disabled (${stats.disabledSubFlags})",
                selected = activeFilter == FlagAnalysisFilter.DISABLED,
                onClick = { onFilterSelected(FlagAnalysisFilter.DISABLED) }
            )
            AnalysisFilterChip(
                label = "Modified (${stats.modifiedCount})",
                selected = activeFilter == FlagAnalysisFilter.MODIFIED,
                onClick = { onFilterSelected(FlagAnalysisFilter.MODIFIED) }
            )
            AnalysisFilterChip(
                label = "Unknown (${stats.unknownCount})",
                selected = activeFilter == FlagAnalysisFilter.UNKNOWN,
                onClick = { onFilterSelected(FlagAnalysisFilter.UNKNOWN) }
            )
        }

        // Original State filter chips row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OriginalStateFilter.entries.forEach { orig ->
                AnalysisFilterChip(
                    label = orig.label,
                    selected = originalFilter == orig,
                    onClick = { onOriginalFilterSelected(orig) }
                )
            }
        }

        // Edit State filter chips row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ModifiedStateFilter.entries.forEach { mod ->
                AnalysisFilterChip(
                    label = mod.label,
                    selected = modifiedFilter == mod,
                    onClick = { onModifiedFilterSelected(mod) }
                )
            }
        }
    }
}

@Composable
private fun AnalysisFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = AmoledCard,
            labelColor = TextSecondary,
            selectedContainerColor = AccentGreenContainer,
            selectedLabelColor = AccentGreen
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = AmoledBorder,
            selectedBorderColor = AccentGreen
        ),
        shape = RoundedCornerShape(8.dp)
    )
}

@Composable
private fun CategoryAccordionCard(
    categoryName: String,
    flags: List<AnalyzedUniversalFlag>,
    totalSubFlags: Int,
    enabledSubFlags: Int,
    modifiedCount: Int,
    isExpanded: Boolean,
    selectedSubKeys: Set<String>,
    onToggleExpand: () -> Unit,
    onEnableAllInCat: () -> Unit,
    onDisableAllInCat: () -> Unit,
    onSelectAllInCat: () -> Unit,
    onSelectUniversal: (String) -> Unit,
    onToggleSelectSubFlag: (String) -> Unit,
    onToggleSubFlag: (String, String) -> Unit,
    onResetSubFlag: (String, String) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, AmoledBorder, RoundedCornerShape(12.dp)),
        colors = CardDefaults.cardColors(containerColor = AmoledCard)
    ) {
        Column {
            // Category Header Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = categoryName,
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (modifiedCount > 0) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0xFF4A148C))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "$modifiedCount modified",
                                    color = Color(0xFFE1BEE7),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${flags.size} flags • $totalSubFlags sub-flags ($enabledSubFlags enabled)",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }

                // Quick Enable/Disable/Select buttons for category
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onSelectAllInCat,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.SelectAll,
                            contentDescription = "Select all in $categoryName",
                            tint = InfoBlue,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    TextButton(
                        onClick = onEnableAllInCat,
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text("All ON", fontSize = 11.sp, color = AccentGreen)
                    }

                    TextButton(
                        onClick = onDisableAllInCat,
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text("All OFF", fontSize = 11.sp, color = DangerRed)
                    }

                    Icon(
                        imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = if (isExpanded) "Collapse" else "Expand",
                        tint = TextSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // Expanded Flags List
            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = AmoledBorder)

                    flags.forEachIndexed { index, uFlag ->
                        if (index > 0) {
                            HorizontalDivider(
                                color = Color(0xFF222222),
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                        }
                        UniversalFlagSection(
                            flag = uFlag,
                            selectedSubKeys = selectedSubKeys,
                            onSelectUniversal = { onSelectUniversal(uFlag.code) },
                            onToggleSelectSubFlag = onToggleSelectSubFlag,
                            onToggleSubFlag = onToggleSubFlag,
                            onResetSubFlag = onResetSubFlag
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UniversalFlagSection(
    flag: AnalyzedUniversalFlag,
    selectedSubKeys: Set<String>,
    onSelectUniversal: () -> Unit,
    onToggleSelectSubFlag: (String) -> Unit,
    onToggleSubFlag: (String, String) -> Unit,
    onResetSubFlag: (String, String) -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val rollupState = remember(flag) { FlagAnalysisAdvancedEngine.getUniversalRollupState(flag) }
    val allSubSelected = flag.subFlags.isNotEmpty() && flag.subFlags.all {
        selectedSubKeys.contains("${flag.code}::${it.subCode}")
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Universal Flag Header (flat inside CategoryAccordionCard to prevent nested rounded boxes)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onSelectUniversal,
                modifier = Modifier
                    .size(34.dp)
                    .testTag("select_universal_${flag.code}")
            ) {
                Icon(
                    imageVector = if (allSubSelected) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                    contentDescription = "Select all subflags in ${flag.name}",
                    tint = if (allSubSelected) AccentGreen else TextTertiary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable {
                        clipboardManager.setText(AnnotatedString(flag.name))
                        Toast.makeText(context, "Copied ${flag.name}", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text(
                        text = flag.name,
                        color = if (flag.isUnknown) WarningYellow else TextPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Copy universal flag name",
                        tint = TextTertiary,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable {
                            clipboardManager.setText(AnnotatedString(flag.code))
                            Toast.makeText(context, "Copied code ${flag.code}", Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Text(
                            text = "Code: ${flag.code}",
                            color = AccentGreen,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copy universal flag code",
                            tint = AccentGreen,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                    if (flag.isUnknown) {
                        Text(
                            text = "• Unmapped",
                            color = WarningYellow,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                val (rollupColor, rollupBg) = when (rollupState) {
                    UniversalRollupState.ALL_ENABLED -> AccentGreen to AccentGreenContainer.copy(alpha = 0.6f)
                    UniversalRollupState.ALL_DISABLED -> DangerRed to Color(0xFF331414)
                    UniversalRollupState.MIXED -> WarningYellow to Color(0xFF33280B)
                    UniversalRollupState.EMPTY -> TextTertiary to Color(0xFF222222)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(rollupBg)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = rollupState.label,
                        color = rollupColor,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (flag.isModified) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFF2E7D32).copy(alpha = 0.3f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "MODIFIED",
                            color = AccentGreen,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Sub-flags list: each subflag has ONE clean rounded container
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            flag.subFlags.forEach { sFlag ->
                val subKey = "${flag.code}::${sFlag.subCode}"
                SubFlagRow(
                    universalCode = flag.code,
                    subFlag = sFlag,
                    isSelected = selectedSubKeys.contains(subKey),
                    onToggleSelect = { onToggleSelectSubFlag(subKey) },
                    onToggle = { onToggleSubFlag(flag.code, sFlag.subCode) },
                    onReset = { onResetSubFlag(flag.code, sFlag.subCode) },
                    onCopyName = {
                        clipboardManager.setText(AnnotatedString(sFlag.name))
                        Toast.makeText(context, "Copied ${sFlag.name}", Toast.LENGTH_SHORT).show()
                    },
                    onCopyCode = {
                        clipboardManager.setText(AnnotatedString(sFlag.subCode))
                        Toast.makeText(context, "Copied ID ${sFlag.subCode}", Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }
    }
}

@Composable
private fun SubFlagRow(
    universalCode: String,
    subFlag: AnalyzedSubFlag,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onToggle: () -> Unit,
    onReset: () -> Unit,
    onCopyName: () -> Unit,
    onCopyCode: () -> Unit
) {
    val containerBorder = when {
        isSelected -> InfoBlue
        subFlag.isModified -> AccentGreen.copy(alpha = 0.55f)
        subFlag.isEnabled -> AccentGreen.copy(alpha = 0.25f)
        else -> AmoledBorder
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (isSelected) Color(0xFF13202E) else Color(0xFF161616))
            .border(1.dp, containerBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onToggleSelect,
            modifier = Modifier
                .size(32.dp)
                .testTag("check_${universalCode}_${subFlag.subCode}")
        ) {
            Icon(
                imageVector = if (isSelected) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                contentDescription = "Select ${subFlag.name}",
                tint = if (isSelected) InfoBlue else TextTertiary,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(4.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable(onClick = onCopyName)
            ) {
                Text(
                    text = subFlag.name,
                    color = if (subFlag.isUnknown) WarningYellow else TextPrimary,
                    fontSize = 12.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = "Copy subflag name",
                    tint = TextTertiary,
                    modifier = Modifier.size(12.dp)
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable(onClick = onCopyCode)
                ) {
                    Text(
                        text = "Code: ${subFlag.subCode}",
                        color = AccentGreen,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Copy subflag code",
                        tint = AccentGreen,
                        modifier = Modifier.size(11.dp)
                    )
                }
                if (subFlag.isModified) {
                    Text(
                        text = "• was: ${if (subFlag.originalEnabled) "ON" else "OFF"}",
                        color = Color(0xFFBA68C8),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (subFlag.isModified) {
            IconButton(
                onClick = onReset,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Undo,
                    contentDescription = "Undo change",
                    tint = TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
        }

        Switch(
            checked = subFlag.isEnabled,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = AccentGreen,
                uncheckedThumbColor = Color(0xFF757575),
                uncheckedTrackColor = Color(0xFF2E2E2E)
            ),
            modifier = Modifier.testTag("switch_${universalCode}_${subFlag.subCode}")
        )
    }
}

// =========================================================================
// Dialogs: Compare Changes, Unmapped Flags, Category Summary, Export
// =========================================================================

@Composable
private fun CompareChangesDialog(
    modifiedFlags: List<com.example.model.ModifiedFlagItem>,
    onDismiss: () -> Unit,
    onRevert: (String, String) -> Unit,
    onResetAll: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, AmoledBorder, RoundedCornerShape(16.dp)),
            colors = CardDefaults.cardColors(containerColor = AmoledCard)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Modified Flags",
                            color = TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${modifiedFlags.size} flag${if (modifiedFlags.size != 1) "s" else ""} changed from original",
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = TextSecondary
                        )
                    }
                }

                HorizontalDivider(color = AmoledBorder)

                if (modifiedFlags.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No changes have been made yet.",
                            color = TextSecondary,
                            fontSize = 13.sp
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(modifiedFlags) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF1E1E1E))
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.universalName,
                                        color = TextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${item.subName} (${item.subCode})",
                                        color = TextSecondary,
                                        fontSize = 12.sp
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = if (item.originalState) "ON" else "OFF",
                                            color = if (item.originalState) AccentGreen else DangerRed,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(text = "➔", color = TextTertiary, fontSize = 11.sp)
                                        Text(
                                            text = if (item.currentState) "ON" else "OFF",
                                            color = if (item.currentState) AccentGreen else DangerRed,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = { onRevert(item.universalCode, item.subCode) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Undo,
                                        contentDescription = "Revert",
                                        tint = AccentGreen,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onResetAll,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerRed)
                        ) {
                            Text("Reset All", fontSize = 12.sp)
                        }

                        Button(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AccentGreen, contentColor = Color.Black)
                        ) {
                            Text("Done", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UnmappedFlagsDialog(
    unmappedFlags: List<com.example.model.UnmappedFlagItem>,
    onDismiss: () -> Unit,
    onCopy: (String, String) -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, AmoledBorder, RoundedCornerShape(16.dp)),
            colors = CardDefaults.cardColors(containerColor = AmoledCard)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Unmapped Codes",
                            color = TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${unmappedFlags.size} unmapped universal code entries",
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = TextSecondary
                        )
                    }
                }

                HorizontalDivider(color = AmoledBorder)

                if (unmappedFlags.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "All flags in this backup are recognized by the mapping database!",
                            color = AccentGreen,
                            fontSize = 13.sp
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(unmappedFlags) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF1E1E1E))
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Universal Code: ${item.universalCode}",
                                        color = WarningYellow,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                    if (item.unmappedSubCodes.isNotEmpty()) {
                                        Text(
                                            text = "Unmapped sub-codes: ${item.unmappedSubCodes.joinToString(", ")}",
                                            color = TextSecondary,
                                            fontSize = 11.5.sp
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = { onCopy(item.universalCode, "Code ${item.universalCode}") },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "Copy code",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        onClick = {
                            val allCodes = unmappedFlags.joinToString("\n") { u ->
                                "${u.universalCode}: ${u.unmappedSubCodes.joinToString(",")}"
                            }
                            onCopy(allCodes, "All unmapped codes")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF262626), contentColor = TextPrimary)
                    ) {
                        Icon(imageVector = Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Copy All Unmapped Codes", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun CategorySummaryDialog(
    summaries: List<com.example.model.CategoryAnalysisSummary>,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, AmoledBorder, RoundedCornerShape(16.dp)),
            colors = CardDefaults.cardColors(containerColor = AmoledCard)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Category Breakdown",
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close", tint = TextSecondary)
                    }
                }

                HorizontalDivider(color = AmoledBorder)

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(summaries) { cat ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF1E1E1E))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = cat.category,
                                    color = TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${cat.universalCount} flags • ${cat.subFlagCount} sub-flags",
                                    color = TextSecondary,
                                    fontSize = 11.5.sp
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(AccentGreenContainer)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "${cat.enabledCount} ON",
                                        color = AccentGreen,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color(0xFF331414))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "${cat.disabledCount} OFF",
                                        color = DangerRed,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentGreen, contentColor = Color.Black)
                ) {
                    Text("Close", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ExportBackupDialog(
    state: ParsedBackupState,
    fileNameInput: String,
    validationErrors: List<String>,
    onFileNameChanged: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirmExport: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, AmoledBorder, RoundedCornerShape(16.dp)),
            colors = CardDefaults.cardColors(containerColor = AmoledCard)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Export Updated Backup",
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close", tint = TextSecondary)
                    }
                }

                Text(
                    text = "Specify a filename to save the updated backup to your device storage. All original structures, metadata, and untouched entries are preserved.",
                    color = TextSecondary,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp
                )

                // Validation Status
                if (validationErrors.isEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(AccentGreenContainer.copy(alpha = 0.5f))
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Validation passed: structure is intact and ready for MetaConfig import.",
                            color = TextPrimary,
                            fontSize = 12.sp
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF331414))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Validation Warnings:",
                            color = DangerRed,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        validationErrors.forEach { err ->
                            Text(text = "• $err", color = TextPrimary, fontSize = 11.5.sp)
                        }
                    }
                }

                // File name input
                OutlinedTextField(
                    value = fileNameInput,
                    onValueChange = onFileNameChanged,
                    label = { Text("Output Filename") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_export_filename"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFF1E1E1E),
                        unfocusedContainerColor = Color(0xFF1E1E1E),
                        focusedBorderColor = AccentGreen,
                        unfocusedBorderColor = AmoledBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Cancel")
                    }

                    Button(
                        onClick = onConfirmExport,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("button_confirm_export"),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentGreen, contentColor = Color.Black)
                    ) {
                        Text("Save File", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
