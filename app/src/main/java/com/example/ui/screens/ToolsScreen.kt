package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MergeType
import com.example.model.PdfDocToolId
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewStream
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.MappingChangelogEngine
import com.example.data.tools.AdvancedToolCatalog
import com.example.data.tools.AdvancedToolsStore
import com.example.ui.screens.flagsdesign.FlagsDesignRootScreen
import com.example.model.AdvancedToolId
import com.example.model.ChangelogExportFormat
import com.example.model.CompareMode
import com.example.model.ExportFileFormat
import com.example.model.ExportReportType
import com.example.model.ToolsHubSortMode
import com.example.ui.components.CompareModeSelector
import com.example.ui.components.ExportCenterUiCallbacks
import com.example.ui.components.FlagDetailInspectorDialog
import com.example.ui.components.MappingExportDialog
import com.example.ui.components.MappingHistorySection
import com.example.ui.components.MappingResultSectionsHub
import com.example.ui.components.MappingSourceSelectorCard
import com.example.ui.components.MappingThreeWaySetupAndResultsCard
import com.example.ui.components.MappingToolUpgradeCallbacks
import com.example.ui.components.MappingToolUpgradeState
import com.example.ui.components.MappingVersionHistoryAndTimelineSection
import com.example.ui.components.MultiCategoryFilterDialog
import com.example.ui.components.MultiFileCompareSetupSection
import com.example.ui.components.OperationProgressBanner
import com.example.ui.components.PasteMappingJsonDialog
import com.example.ui.components.SessionDiffSetupSection
import com.example.ui.screens.BackupFileMakerScreen
import com.example.ui.screens.FlagTransferManagerScreen
import com.example.ui.screens.backupchangelog.BackupChangelogsScreen
import com.example.ui.screens.pdfdoc.PdfDocToolIcon
import com.example.ui.screens.pdfdoc.PdfDocToolsRouter
import com.example.ui.screens.qr.QrScannerScreen
import com.example.ui.screens.tools.AdvancedToolsRouter
import com.example.ui.screens.tools.formatToolTimestamp
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.ActiveToolTab
import com.example.viewmodel.AppTab
import com.example.viewmodel.MetaToolsViewModel
import kotlinx.coroutines.launch

@Composable
fun ToolsScreen(
    viewModel: MetaToolsViewModel,
    onPickOldFile: () -> Unit,
    onPickNewFile: () -> Unit,
    modifier: Modifier = Modifier,
    searchActive: Boolean = false,
    searchQuery: String = "",
    onSearchQueryChange: (String) -> Unit = {},
    onCloseSearch: () -> Unit = {}
) {
    val activeToolTab by viewModel.activeToolTab.collectAsStateWithLifecycle()
    val operationProgress by viewModel.operationProgress.collectAsStateWithLifecycle()
    var showCompareAnalyzer by rememberSaveable { mutableStateOf(false) }
    var showFeatureRegistry by rememberSaveable { mutableStateOf(false) }
    var showBackupChangelogs by rememberSaveable { mutableStateOf(false) }
    var showQrScanner by rememberSaveable { mutableStateOf(false) }
    var showFlagsDesign by rememberSaveable { mutableStateOf(false) }
    var activePdfDocToolKey by rememberSaveable { mutableStateOf<String?>(null) }
    val activePdfDocTool = remember(activePdfDocToolKey) {
        activePdfDocToolKey?.let { key -> PdfDocToolId.entries.find { it.key == key } }
    }
    var activeAdvancedToolKey by rememberSaveable { mutableStateOf<String?>(null) }
    val activeAdvancedTool = remember(activeAdvancedToolKey) {
        activeAdvancedToolKey?.let { key -> AdvancedToolId.entries.find { it.key == key } }
    }
    val hubContext = LocalContext.current
    val uiGov by com.example.data.ui.UiPreferencesRepository.state.collectAsStateWithLifecycle()
    var pendingDisabledTool by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    val launchAdvancedSafely: (AdvancedToolId) -> Unit = { toolId ->
        if (toolId.key in uiGov.disabledToolKeys) {
            pendingDisabledTool = toolId.title to {
                com.example.data.ui.UiPreferencesRepository.setToolEnabled(toolId.key, true, hubContext)
                AdvancedToolsStore.markToolOpened(hubContext, toolId)
                activeAdvancedToolKey = toolId.key
            }
        } else {
            AdvancedToolsStore.markToolOpened(hubContext, toolId)
            activeAdvancedToolKey = toolId.key
        }
    }
    val launchPdfSafely: (PdfDocToolId) -> Unit = { toolId ->
        if (toolId.key in uiGov.disabledToolKeys) {
            pendingDisabledTool = toolId.title to {
                com.example.data.ui.UiPreferencesRepository.setToolEnabled(toolId.key, true, hubContext)
                activePdfDocToolKey = toolId.key
            }
        } else {
            activePdfDocToolKey = toolId.key
        }
    }
    val pendingFilePayload by com.example.data.filemanager.MetaToolsFileRouter.pendingPayload.collectAsStateWithLifecycle()

    LaunchedEffect(pendingFilePayload?.requestId) {
        val payload = pendingFilePayload ?: return@LaunchedEffect
        when (payload.action) {
            com.example.model.FmCrossToolAction.JSON_VIEWER,
            com.example.model.FmCrossToolAction.JSON_TREE -> launchAdvancedSafely(AdvancedToolId.JSON_VIEWER_PRO)
            com.example.model.FmCrossToolAction.JSON_FORMATTER -> launchAdvancedSafely(AdvancedToolId.JSON_FORMATTER)
            com.example.model.FmCrossToolAction.JSON_VALIDATOR -> launchAdvancedSafely(AdvancedToolId.JSON_VALIDATOR_PRO)
            com.example.model.FmCrossToolAction.JSON_COMPARE -> launchAdvancedSafely(AdvancedToolId.JSON_COMPARE)
            com.example.model.FmCrossToolAction.XML_VIEWER -> launchAdvancedSafely(AdvancedToolId.XML_VIEWER)
            com.example.model.FmCrossToolAction.XML_TO_JSON -> launchAdvancedSafely(AdvancedToolId.XML_TO_JSON)
            com.example.model.FmCrossToolAction.MARKDOWN_EDITOR -> launchAdvancedSafely(AdvancedToolId.MARKDOWN_EDITOR)
            com.example.model.FmCrossToolAction.TXT_MANAGER -> launchPdfSafely(PdfDocToolId.TXT_MANAGER)
            com.example.model.FmCrossToolAction.DOC_CONVERTER -> launchPdfSafely(PdfDocToolId.DOC_FORMAT_CONVERTER)
            com.example.model.FmCrossToolAction.WORD_TO_PDF -> launchPdfSafely(PdfDocToolId.WORD_TO_PDF)
            com.example.model.FmCrossToolAction.IMAGE_TO_PDF -> launchPdfSafely(PdfDocToolId.IMAGE_TO_PDF)
            com.example.model.FmCrossToolAction.PDF_READER -> launchPdfSafely(PdfDocToolId.PDF_READER_PRO)
            com.example.model.FmCrossToolAction.PDF_EDITOR -> launchPdfSafely(PdfDocToolId.PDF_EDITOR)
            com.example.model.FmCrossToolAction.PDF_COMPRESS -> launchPdfSafely(PdfDocToolId.PDF_COMPRESSOR)
            com.example.model.FmCrossToolAction.PDF_MERGE -> launchPdfSafely(PdfDocToolId.PDF_MERGER)
            com.example.model.FmCrossToolAction.PDF_SPLIT -> launchPdfSafely(PdfDocToolId.PDF_SPLITTER)
            com.example.model.FmCrossToolAction.PDF_EXTRACT_TEXT -> launchPdfSafely(PdfDocToolId.PDF_TEXT_EXTRACTOR)
            com.example.model.FmCrossToolAction.PDF_OCR -> launchPdfSafely(PdfDocToolId.PDF_OCR_SCANNER)
            com.example.model.FmCrossToolAction.PDF_METADATA -> launchPdfSafely(PdfDocToolId.PDF_METADATA_EDITOR)
            com.example.model.FmCrossToolAction.PDF_COMPARE -> launchPdfSafely(PdfDocToolId.PDF_COMPARE)
            com.example.model.FmCrossToolAction.BACKUP_CHANGELOGS -> {
                showBackupChangelogs = true
            }
            com.example.model.FmCrossToolAction.IBACKUP_CONVERTER -> {
                viewModel.selectToolTab(ActiveToolTab.IBACKUP_CONVERTER)
            }
            com.example.model.FmCrossToolAction.FLAG_ANALYSIS -> {
                viewModel.selectToolTab(ActiveToolTab.FLAG_ANALYSIS)
            }
            com.example.model.FmCrossToolAction.BACKUP_MAKER -> {
                viewModel.selectToolTab(ActiveToolTab.BACKUP_FILE_MAKER)
            }
            com.example.model.FmCrossToolAction.BACKUP_MERGE -> {
                viewModel.selectToolTab(ActiveToolTab.BACKUP_MERGE_TOOL)
            }
            com.example.model.FmCrossToolAction.MAPPING_COMPARATOR -> {
                viewModel.selectToolTab(ActiveToolTab.MAPPING_COMPARATOR_BACKUP_UPDATER)
            }
        }
    }

    if (showBackupChangelogs) {
        BackupChangelogsScreen(
            onBack = { showBackupChangelogs = false },
            modifier = modifier
        )
        return
    }

    if (showQrScanner) {
        QrScannerScreen(
            onBack = { showQrScanner = false },
            onOpenGenerator = {
                showQrScanner = false
                AdvancedToolsStore.markToolOpened(hubContext, AdvancedToolId.QR_CODE_GENERATOR)
                activeAdvancedToolKey = AdvancedToolId.QR_CODE_GENERATOR.key
            },
            modifier = modifier
        )
        return
    }

    if (showFlagsDesign) {
        FlagsDesignRootScreen(
            onBack = { showFlagsDesign = false }
        )
        return
    }

    if (activePdfDocTool != null) {
        val routedPdf = pendingFilePayload?.takeIf {
            activePdfDocTool == PdfDocToolId.PDF_READER_PRO &&
                it.action == com.example.model.FmCrossToolAction.PDF_READER
        }
        PdfDocToolsRouter(
            toolId = activePdfDocTool,
            onBack = { activePdfDocToolKey = null },
            modifier = modifier,
            initialPdfUri = routedPdf?.uri,
            initialPdfRequestId = routedPdf?.requestId ?: 0L
        )
        return
    }

    if (showFeatureRegistry) {
        FeatureRegistryDashboardScreen(
            onBack = { showFeatureRegistry = false },
            modifier = modifier
        )
        return
    }

    if (activeAdvancedTool != null) {
        AdvancedToolsRouter(
            toolId = activeAdvancedTool,
            metaToolsViewModel = viewModel,
            onBack = { activeAdvancedToolKey = null },
            onOpenQrScanner = {
                activeAdvancedToolKey = null
                showQrScanner = true
            },
            modifier = modifier
        )
        return
    }

    if (activeToolTab == ActiveToolTab.CODE_TO_NAME_CONVERTER) {
        JsonCodeToNameConverterScreen(
            viewModel = viewModel,
            onBack = {
                showCompareAnalyzer = false
                viewModel.selectToolTab(ActiveToolTab.MAPPING_COMPARE)
            },
            modifier = modifier
        )
        return
    }

    if (activeToolTab == ActiveToolTab.FLAG_INFORMATION) {
        FlagInformationScreen(
            onBack = {
                showCompareAnalyzer = false
                viewModel.selectToolTab(ActiveToolTab.MAPPING_COMPARE)
            },
            modifier = modifier
        )
        return
    }

    if (activeToolTab == ActiveToolTab.IBACKUP_CONVERTER) {
        IBackupConverterScreen(
            onBack = {
                showCompareAnalyzer = false
                viewModel.selectToolTab(ActiveToolTab.MAPPING_COMPARE)
            },
            modifier = modifier
        )
        return
    }

    if (activeToolTab == ActiveToolTab.FLAG_ANALYSIS) {
        FlagAnalysisScreen(
            viewModel = viewModel,
            onBack = {
                showCompareAnalyzer = false
                viewModel.selectToolTab(ActiveToolTab.MAPPING_COMPARE)
            },
            modifier = modifier
        )
        return
    }

    if (activeToolTab == ActiveToolTab.FLAG_TRANSFER_MANAGER) {
        FlagTransferManagerScreen(
            metaToolsViewModel = viewModel,
            onBack = {
                showCompareAnalyzer = false
                viewModel.selectToolTab(ActiveToolTab.MAPPING_COMPARE)
            },
            modifier = modifier
        )
        return
    }

    if (activeToolTab == ActiveToolTab.BACKUP_FILE_MAKER) {
        BackupFileMakerScreen(
            metaToolsViewModel = viewModel,
            onBack = {
                showCompareAnalyzer = false
                viewModel.selectToolTab(ActiveToolTab.MAPPING_COMPARE)
            },
            modifier = modifier
        )
        return
    }

    if (activeToolTab == ActiveToolTab.MAPPING_COMPARATOR_BACKUP_UPDATER) {
        MappingComparatorBackupUpdaterScreen(
            onBack = {
                showCompareAnalyzer = false
                viewModel.selectToolTab(ActiveToolTab.MAPPING_COMPARE)
            },
            modifier = modifier
        )
        return
    }

    if (activeToolTab == ActiveToolTab.BACKUP_MERGE_TOOL) {
        BackupMergeToolScreen(
            onBack = {
                showCompareAnalyzer = false
                viewModel.selectToolTab(ActiveToolTab.MAPPING_COMPARE)
            },
            modifier = modifier
        )
        return
    }

    if (!showCompareAnalyzer) {
        pendingDisabledTool?.let { (toolTitle, enableAndOpen) ->
            AlertDialog(
                onDismissRequest = { pendingDisabledTool = null },
                title = { Text("Tool Disabled") },
                text = { Text("$toolTitle is currently disabled in Settings → Tools Management. Enable and open it now? Your saved data was preserved.") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            pendingDisabledTool = null
                            enableAndOpen()
                        },
                        modifier = Modifier.testTag("tool_disabled_enable_open")
                    ) { Text("Enable & Open") }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDisabledTool = null }) { Text("Cancel") }
                }
            )
        }
        ToolsCategorizedHub(
            viewModel = viewModel,
            operationProgress = operationProgress,
            searchActive = searchActive,
            searchQuery = searchQuery,
            onSearchQueryChange = onSearchQueryChange,
            onCloseSearch = onCloseSearch,
            onOpenCompareAnalyzer = { showCompareAnalyzer = true },
            onOpenAdvancedTool = { toolId -> launchAdvancedSafely(toolId) },
            onOpenFeatureRegistry = { showFeatureRegistry = true },
            onOpenBackupChangelogs = { showBackupChangelogs = true },
            onOpenQrScanner = { showQrScanner = true },
            onOpenFlagsDesign = {
                if ("flags_design" in uiGov.disabledToolKeys) {
                    pendingDisabledTool = "Flags Design" to { showFlagsDesign = true }
                } else {
                    showFlagsDesign = true
                }
            },
            onOpenPdfDocTool = { toolId -> launchPdfSafely(toolId) },
            modifier = modifier
        )
        return
    }

    BackHandler {
        showCompareAnalyzer = false
    }

    val context = LocalContext.current
    val scrollState = rememberScrollState()
    val shortcutScrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()

    val availableSources by viewModel.availableCompareSources.collectAsStateWithLifecycle()
    val compareMode by viewModel.compareMode.collectAsStateWithLifecycle()
    val oldSource by viewModel.oldCompareSource.collectAsStateWithLifecycle()
    val newSource by viewModel.newCompareSource.collectAsStateWithLifecycle()
    val oldSourcePreview by viewModel.oldSourcePreview.collectAsStateWithLifecycle()
    val newSourcePreview by viewModel.newSourcePreview.collectAsStateWithLifecycle()
    val multiSlots by viewModel.multiCompareSlots.collectAsStateWithLifecycle()
    val isComparing by viewModel.isComparing.collectAsStateWithLifecycle()
    val report by viewModel.comparisonReport.collectAsStateWithLifecycle()
    val catalogCategory by viewModel.catalogCategoryFilter.collectAsStateWithLifecycle()
    val selectedCatalogCategories by viewModel.selectedCatalogCategories.collectAsStateWithLifecycle()
    val favoriteFlagNames by viewModel.favoriteFlagNames.collectAsStateWithLifecycle()
    val selectedResultKeys by viewModel.selectedResultKeys.collectAsStateWithLifecycle()
    val selectedFlagDetail by viewModel.selectedCatalogFlagDetail.collectAsStateWithLifecycle()
    val compareHistory by viewModel.compareHistory.collectAsStateWithLifecycle()
    val threeWayBase by viewModel.threeWayBaseSource.collectAsStateWithLifecycle()
    val threeWayA by viewModel.threeWaySourceA.collectAsStateWithLifecycle()
    val threeWayB by viewModel.threeWaySourceB.collectAsStateWithLifecycle()
    val threeWayReport by viewModel.threeWayReport.collectAsStateWithLifecycle()
    val selectedSubFlagKeys by viewModel.selectedSubFlagKeys.collectAsStateWithLifecycle()
    val mappingVersionHistory by viewModel.mappingVersionHistory.collectAsStateWithLifecycle()
    val flagTimelineQuery by viewModel.flagTimelineQuery.collectAsStateWithLifecycle()
    val flagTimelineResult by viewModel.flagTimelineResult.collectAsStateWithLifecycle()

    var showExportDialog by remember { mutableStateOf(false) }
    var showMultiCategoryDialog by remember { mutableStateOf(false) }
    var pasteTargetIsOld by remember { mutableStateOf<Boolean?>(null) }
    var pasteMultiSlotId by remember { mutableStateOf<String?>(null) }
    var pasteThreeWaySlot by remember { mutableStateOf<Int?>(null) }
    var pendingThreeWaySlot by remember { mutableStateOf<Int?>(null) }
    var pendingMultiFileSlotId by remember { mutableStateOf<String?>(null) }
    var pendingExportType by remember { mutableStateOf(ExportReportType.COMPLETE_COMPARISON) }
    var pendingExportFormat by remember { mutableStateOf(ExportFileFormat.JSON) }
    var pendingExportCategory by remember { mutableStateOf<String?>(null) }
    var pendingExportSelectedOnly by remember { mutableStateOf(false) }
    var pendingSpecializedKind by remember { mutableStateOf<String?>(null) }
    var pendingSpecializedFormat by remember { mutableStateOf(ExportFileFormat.JSON) }
    var pendingTextExportContent by remember { mutableStateOf<String?>(null) }
    var pendingTextExportToast by remember { mutableStateOf("Export saved") }

    val multiSlotFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        val slotId = pendingMultiFileSlotId
        if (uri != null && slotId != null) {
            val fileName = runCatching {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (cursor.moveToFirst() && idx >= 0) cursor.getString(idx) else null
                }
            }.getOrNull() ?: "mapping.json"
            viewModel.setMultiSlotFromUri(slotId, uri, fileName)
        }
        pendingMultiFileSlotId = null
    }

    val threeWayFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        val idxSlot = pendingThreeWaySlot
        if (uri != null && idxSlot != null) {
            val fileName = runCatching {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (cursor.moveToFirst() && idx >= 0) cursor.getString(idx) else null
                }
            }.getOrNull() ?: "mapping.json"
            viewModel.setThreeWaySourceFromUri(idxSlot, uri, fileName)
        }
        pendingThreeWaySlot = null
    }

    val specializedExportSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri: Uri? ->
        val currentReport = report
        val kind = pendingSpecializedKind
        if (uri != null && currentReport != null && kind != null) {
            val content = viewModel.buildSpecializedCompareExport(currentReport, kind, pendingSpecializedFormat)
            viewModel.saveRawTextToUri(uri, content, "Saved $kind export")
        }
        pendingSpecializedKind = null
    }

    val exportSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri: Uri? ->
        val currentReport = report
        if (uri != null && currentReport != null) {
            viewModel.saveExportToUri(
                uri = uri,
                report = currentReport,
                type = pendingExportType,
                format = pendingExportFormat,
                categoryOverride = pendingExportCategory,
                selectedOnly = pendingExportSelectedOnly
            )
        }
    }

    val genericTextExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri: Uri? ->
        val content = pendingTextExportContent
        if (uri != null && content != null) {
            viewModel.saveRawTextToUri(uri, content, pendingTextExportToast)
        }
        pendingTextExportContent = null
    }

    LaunchedEffect(Unit) {
        viewModel.refreshAvailableCompareSources()
    }

    val theme = LocalMetaTheme.current
    val hasPhoto = !theme.activePhoto.internalFilePath.isNullOrBlank()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = theme.screenHorizontalPadding, vertical = theme.screenVerticalPadding),
        verticalArrangement = Arrangement.spacedBy(theme.sectionSpacing)
    ) {
        // Header row with back button to return to the categorized Tools Hub
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                IconButton(
                    onClick = { showCompareAnalyzer = false },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("button_compare_back_to_tools")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Tools",
                        tint = theme.textPrimary
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Column {
                    Text(
                        text = "Mapping File Compare & Analyzer",
                        color = theme.textPrimary,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(18f),
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "2-File, 3-Way, Multi-File & Session Diff analysis",
                        color = theme.textSecondary,
                        fontFamily = theme.fontBody,
                        fontSize = theme.scaledSp(12f)
                    )
                }
            }

            if (report != null) {
                IconButton(
                    onClick = { viewModel.clearComparison() },
                    modifier = Modifier.testTag("button_clear_comparison")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Clear comparison",
                        tint = theme.textSecondary
                    )
                }
            }
        }

        operationProgress?.let { prog ->
            if (prog.isActive || prog.errorMessage != null) {
                OperationProgressBanner(
                    state = prog,
                    onCancel = { viewModel.cancelActiveOperation() },
                    onDismiss = { viewModel.dismissOperationProgress() },
                    testTag = "tools_operation_progress"
                )
            }
        }

        // Section: Mapping File Compare & Analyzer
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "MAPPING FILE COMPARE & ANALYZER",
                color = theme.accent,
                fontFamily = theme.fontCategoryHeader,
                fontSize = theme.scaledSp(11f),
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            )
            if (compareHistory.isNotEmpty() && report == null) {
                Text(
                    text = "History (${compareHistory.size})",
                    color = theme.accent,
                    fontSize = theme.scaledSp(11f),
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { viewModel.loadHistorySession(compareHistory.first()) }
                )
            }
        }

        // Compare Setup Box (2-File Diff | Multi-File 3+ | Session Diff)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(theme.cardRadius))
                .background(theme.cardContainerColor())
                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CompareModeSelector(
                selectedMode = compareMode,
                onModeSelected = { viewModel.setCompareMode(it) }
            )

            when (compareMode) {
                CompareMode.TWO_FILE -> {
                    MappingSourceSelectorCard(
                        title = "Old Mapping (Baseline)",
                        selectedSource = oldSource,
                        previewInfo = oldSourcePreview,
                        availableSources = availableSources,
                        onSelectSource = { viewModel.setOldCompareSource(it) },
                        onPickStorageFile = onPickOldFile,
                        onOpenPasteDialog = { pasteTargetIsOld = true },
                        testTagPrefix = "old_mapping"
                    )

                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        IconButton(
                            onClick = { viewModel.swapCompareSources() },
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(theme.cardHover)
                                .border(1.dp, theme.border, RoundedCornerShape(18.dp))
                                .testTag("button_swap_sources")
                        ) {
                            Icon(
                                imageVector = Icons.Default.SwapVert,
                                contentDescription = "Swap Old and New Mapping",
                                tint = theme.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    MappingSourceSelectorCard(
                        title = "New Mapping (Target)",
                        selectedSource = newSource,
                        previewInfo = newSourcePreview,
                        availableSources = availableSources,
                        onSelectSource = { viewModel.setNewCompareSource(it) },
                        onPickStorageFile = onPickNewFile,
                        onOpenPasteDialog = { pasteTargetIsOld = false },
                        testTagPrefix = "new_mapping"
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Button(
                        onClick = { viewModel.runComparison() },
                        enabled = !isComparing && newSource != null,
                        colors = theme.primaryButtonColors(),
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(theme.buttonHeight)
                            .testTag("button_compare_files")
                    ) {
                        if (isComparing) {
                            CircularProgressIndicator(
                                color = theme.onAccent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Analyzing & Comparing...",
                                fontFamily = theme.fontButton,
                                fontWeight = FontWeight.Bold,
                                fontSize = theme.scaledSp(14f)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.CompareArrows,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Compare Files",
                                fontFamily = theme.fontButton,
                                fontWeight = FontWeight.Bold,
                                fontSize = theme.scaledSp(14f)
                            )
                        }
                    }
                }

                CompareMode.THREE_WAY -> {
                    MappingThreeWaySetupAndResultsCard(
                        baseSource = threeWayBase,
                        sourceA = threeWayA,
                        sourceB = threeWayB,
                        availableSources = availableSources,
                        isComparing = isComparing,
                        threeWayReport = threeWayReport,
                        onSelectSource = { idx, src -> viewModel.setThreeWaySource(idx, src) },
                        onPickStorageFile = { idx ->
                            pendingThreeWaySlot = idx
                            threeWayFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        onOpenPasteDialog = { idx -> pasteThreeWaySlot = idx },
                        onRunThreeWayCompare = { viewModel.runThreeWayComparison() },
                        onOpenFlagDetailByName = { viewModel.openFlagDetailByName(it) }
                    )
                }

                CompareMode.MULTI_FILE -> {
                    MultiFileCompareSetupSection(
                        slots = multiSlots,
                        availableSources = availableSources,
                        isComparing = isComparing,
                        onSelectSlotSource = { id, src -> viewModel.setMultiSlotSource(id, src) },
                        onPickSlotFile = { id ->
                            pendingMultiFileSlotId = id
                            multiSlotFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        onPasteSlotJson = { id -> pasteMultiSlotId = id },
                        onRemoveSlot = { id -> viewModel.removeMultiCompareSlot(id) },
                        onAddSlot = { viewModel.addMultiCompareSlot() },
                        onRunMultiCompare = { viewModel.runMultiFileComparison() }
                    )
                }

                CompareMode.SESSION_DIFF -> {
                    SessionDiffSetupSection(
                        history = compareHistory,
                        isComparing = isComparing,
                        onCompareSessions = { recA, recB -> viewModel.compareTwoHistorySessions(recA, recB) }
                    )
                }
            }
        }

        // Dedicated Comparison Results, Catalog, Intelligence & Governance Hub
        if (report != null) {
            val currentReport = report!!
            ToolsComparisonResultsSection(
                viewModel = viewModel,
                currentReport = currentReport,
                onOpenMultiCategoryDialog = { showMultiCategoryDialog = true },
                onLaunchSpecializedSave = { kind, fmt ->
                    pendingSpecializedKind = kind
                    pendingSpecializedFormat = fmt
                    specializedExportSaveLauncher.launch("${kind.lowercase()}_export.${fmt.extension}")
                },
                onOpenExportDialog = { type, cat ->
                    pendingExportType = type
                    pendingExportCategory = cat
                    pendingExportSelectedOnly = false
                    showExportDialog = true
                },
                onDirectSaveReport = { type, fmt, cat, selOnly ->
                    pendingExportType = type
                    pendingExportFormat = fmt
                    pendingExportCategory = cat
                    pendingExportSelectedOnly = selOnly
                    val name = when {
                        selOnly -> "Selected_Flags_${selectedResultKeys.size}.${fmt.extension}"
                        cat != null -> "Category_${cat.replace(" ", "_")}.${fmt.extension}"
                        else -> "${type.defaultFileName}.${fmt.extension}"
                    }
                    exportSaveLauncher.launch(name)
                },
                onLaunchGenericTextSave = { content, toast, fileName ->
                    pendingTextExportContent = content
                    pendingTextExportToast = toast
                    genericTextExportLauncher.launch(fileName)
                }
            )
        } else {
            if (compareHistory.isNotEmpty()) {
                MappingHistorySection(
                    history = compareHistory,
                    onLoadRecord = { viewModel.loadHistorySession(it) },
                    onDeleteRecord = { viewModel.deleteHistorySession(it) },
                    onClearAll = { viewModel.clearAllCompareHistory() }
                )
            }
            if (mappingVersionHistory.isNotEmpty() || newSource != null) {
                MappingVersionHistoryAndTimelineSection(
                    versions = mappingVersionHistory,
                    timelineQuery = flagTimelineQuery,
                    timelineResult = flagTimelineResult,
                    onSaveCurrentVersion = { isNew, lbl, ver -> viewModel.saveCurrentMappingVersion(isNew, lbl, ver) },
                    onRenameVersion = { id, lbl, ver -> viewModel.renameMappingVersion(id, lbl, ver) },
                    onDeleteVersion = { viewModel.deleteMappingVersion(it) },
                    onCompareTwoVersions = { a, b -> viewModel.compareTwoMappingVersions(a, b) },
                    onRestoreVersionIntoCompare = { e, asOld -> viewModel.restoreMappingVersionIntoCompare(e, asOld) },
                    onLookupFlagTimeline = { viewModel.lookupFlagTimeline(it) },
                    onExportHistory = { asJson ->
                        val content = viewModel.buildMappingHistoryExportText(asJson)
                        if (content.isNotBlank()) {
                            pendingTextExportContent = content
                            pendingTextExportToast = "Saved mapping version history"
                            genericTextExportLauncher.launch(if (asJson) "Mapping_History.json" else "Mapping_History.txt")
                        }
                    }
                )
            }
        }

    }

    // Export Dialog
    if (showExportDialog && report != null) {
        val currentReport = report!!
        MappingExportDialog(
            initialType = pendingExportType,
            initialCategory = pendingExportCategory ?: catalogCategory,
            selectedEntriesCount = selectedResultKeys.size,
            onDismiss = { showExportDialog = false },
            onSaveViaSaf = { type, format, suggestedFileName, categoryName, selectedOnly ->
                pendingExportType = type
                pendingExportFormat = format
                pendingExportCategory = categoryName
                pendingExportSelectedOnly = selectedOnly
                exportSaveLauncher.launch(suggestedFileName)
            },
            onCopyReport = { type, format, categoryName, selectedOnly ->
                val content = viewModel.buildExportContentForReport(
                    report = currentReport,
                    type = type,
                    format = format,
                    categoryOverride = categoryName,
                    selectedOnly = selectedOnly
                )
                viewModel.copyText(content, type.title)
            },
            onShareReport = { type, format, categoryName, selectedOnly ->
                val content = viewModel.buildExportContentForReport(
                    report = currentReport,
                    type = type,
                    format = format,
                    categoryOverride = categoryName,
                    selectedOnly = selectedOnly
                )
                viewModel.shareText(content, type.title)
            }
        )
    }

    // Multi-Category Filter Dialog
    if (showMultiCategoryDialog) {
        MultiCategoryFilterDialog(
            selectedCategories = selectedCatalogCategories,
            onToggleCategory = { viewModel.toggleCatalogCategorySelection(it) },
            onClearAll = { viewModel.clearCatalogCategoryFilters() },
            onDismiss = { showMultiCategoryDialog = false }
        )
    }

    // Paste JSON Dialog (Old / New / Multi Slot)
    if (pasteTargetIsOld != null) {
        val isOld = pasteTargetIsOld!!
        PasteMappingJsonDialog(
            targetLabel = if (isOld) "Old Mapping" else "New Mapping",
            onDismiss = { pasteTargetIsOld = null },
            onApplyPastedJson = { rawJson, name ->
                if (isOld) {
                    viewModel.setOldCompareSourceFromPaste(rawJson, name)
                } else {
                    viewModel.setNewCompareSourceFromPaste(rawJson, name)
                }
                pasteTargetIsOld = null
            }
        )
    } else if (pasteMultiSlotId != null) {
        val targetSlotId = pasteMultiSlotId!!
        PasteMappingJsonDialog(
            targetLabel = "Mapping Slot",
            onDismiss = { pasteMultiSlotId = null },
            onApplyPastedJson = { rawJson, name ->
                viewModel.setMultiSlotFromPaste(targetSlotId, rawJson, name)
                pasteMultiSlotId = null
            }
        )
    } else if (pasteThreeWaySlot != null) {
        val idxSlot = pasteThreeWaySlot!!
        PasteMappingJsonDialog(
            targetLabel = when (idxSlot) { 0 -> "Base Mapping"; 1 -> "Branch A Mapping"; else -> "Branch B Mapping" },
            onDismiss = { pasteThreeWaySlot = null },
            onApplyPastedJson = { rawJson, name ->
                viewModel.setThreeWaySourceFromPaste(idxSlot, rawJson, name)
                pasteThreeWaySlot = null
            }
        )
    }

    // Flag Detail Inspector Dialog
    if (selectedFlagDetail != null) {
        val flagDetail = selectedFlagDetail!!
        FlagDetailInspectorDialog(
            flag = flagDetail,
            isFavorite = favoriteFlagNames.contains(flagDetail.name),
            onToggleFavorite = { viewModel.toggleFavoriteFlag(flagDetail.name) },
            onShare = { text, title -> viewModel.shareText(text, title) },
            selectedSubFlagKeys = selectedSubFlagKeys,
            onToggleSubFlagSelection = { viewModel.toggleSubFlagSelection(it) },
            onDismiss = { viewModel.closeFlagDetail() },
            onCopy = { text, label -> viewModel.copyText(text, label) }
        )
    }
}

@Composable
private fun UtilityItem(
    title: String,
    subtitle: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    testTag: String
) {
    val theme = LocalMetaTheme.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(theme.cardRadius))
            .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
            .clickable(onClick = onClick)
            .testTag(testTag),
        colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor())
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(theme.cardHover),
                contentAlignment = Alignment.Center
            ) {
                icon()
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = theme.textPrimary,
                    fontFamily = theme.fontHeading,
                    fontSize = theme.scaledSp(14f),
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = theme.textSecondary,
                    fontFamily = theme.fontBody,
                    fontSize = theme.scaledSp(12f),
                    lineHeight = 16.sp
                )
            }

            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = theme.textTertiary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun ToolSwitcherTab(
    title: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = ""
) {
    val theme = LocalMetaTheme.current
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) theme.accentContainer else Color.Transparent,
        label = "shortcutBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) theme.accentBorder else Color.Transparent,
        label = "shortcutBorder"
    )

    Row(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isSelected) theme.accent else theme.textSecondary,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = title,
            color = if (isSelected) theme.textPrimary else theme.textSecondary,
            fontFamily = theme.fontNav,
            fontSize = theme.scaledSp(12.5f),
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false
        )
    }
}

private data class ToolHubEntry(
    val id: String,
    val title: String,
    val subtitle: String,
    val keywords: String = "",
    val icon: ImageVector? = null,
    val iconRes: Int? = null,
    val isInfoTint: Boolean = false,
    val accentBorder: Boolean = false,
    val testTag: String,
    val advancedToolId: AdvancedToolId? = null,
    val onClick: () -> Unit
)

private data class ToolHubCategory(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val entries: List<ToolHubEntry>,
    val defaultExpanded: Boolean = true
)

@Composable
private fun ToolsCategorizedHub(
    viewModel: MetaToolsViewModel,
    operationProgress: com.example.data.perf.OperationProgressState?,
    searchActive: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onCloseSearch: () -> Unit,
    onOpenCompareAnalyzer: () -> Unit,
    onOpenAdvancedTool: (AdvancedToolId) -> Unit,
    onOpenFeatureRegistry: () -> Unit,
    onOpenBackupChangelogs: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onOpenFlagsDesign: () -> Unit,
    onOpenPdfDocTool: (PdfDocToolId) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    val scrollState = rememberScrollState()
    val backupMergeTitle = stringResource(R.string.tool_backup_merge_title)
    val backupMergeSubtitle = stringResource(R.string.tool_backup_merge_description)

    LaunchedEffect(Unit) {
        AdvancedToolsStore.ensurePrefsLoaded(context)
    }
    val prefs by AdvancedToolsStore.prefsFlow.collectAsStateWithLifecycle()
    var sortModeName by rememberSaveable { mutableStateOf(ToolsHubSortMode.DEFAULT.name) }
    val sortMode = remember(sortModeName) {
        ToolsHubSortMode.entries.find { it.name == sortModeName } ?: ToolsHubSortMode.DEFAULT
    }
    var showCategoryManager by rememberSaveable { mutableStateOf(false) }
    var inlineSearchVisible by rememberSaveable { mutableStateOf(false) }

    val baseCategories = remember(backupMergeTitle, backupMergeSubtitle) {
        buildList {
            addAll(
                listOf(
                    ToolHubCategory(
                id = "converters",
                title = "Converters & Formatting",
                subtitle = "Convert backups between JSON, iBackup, InstaAir, and code/name formats",
                icon = Icons.Default.SwapHoriz,
                defaultExpanded = true,
                entries = listOf(
                    ToolHubEntry(
                        id = "backup_converter",
                        title = "Backup Converter",
                        subtitle = "Convert between JSON, Instagram iBackup (.ibackup), and InstaAir (JSON)",
                        keywords = "ibackup json instaair converter format",
                        icon = Icons.Default.SwapVert,
                        isInfoTint = true,
                        testTag = "card_open_ibackup_converter",
                        onClick = { viewModel.selectToolTab(ActiveToolTab.IBACKUP_CONVERTER) }
                    ),
                    ToolHubEntry(
                        id = "code_to_name",
                        title = "JSON Code to Name Converter",
                        subtitle = "Convert numeric-code JSON backups into readable name-based JSON backups with coverage analysis",
                        keywords = "code name converter mapping numeric readable",
                        icon = Icons.Default.AutoFixHigh,
                        accentBorder = true,
                        testTag = "card_open_code_to_name",
                        onClick = { viewModel.selectToolTab(ActiveToolTab.CODE_TO_NAME_CONVERTER) }
                    )
                )
            ),
            ToolHubCategory(
                id = "analysis",
                title = "Analysis & Inspection",
                subtitle = "Inspect raw flag definitions and analyze existing backup payloads",
                icon = Icons.Default.Analytics,
                defaultExpanded = true,
                entries = listOf(
                    ToolHubEntry(
                        id = "flag_info",
                        title = "Flag Information",
                        subtitle = "Paste raw flag info, separate into editable cards, copy fields individually, or copy all",
                        keywords = "flag info inspector paste raw copy",
                        icon = Icons.Default.Info,
                        testTag = "card_open_flag_information",
                        onClick = { viewModel.selectToolTab(ActiveToolTab.FLAG_INFORMATION) }
                    ),
                    ToolHubEntry(
                        id = "flag_analysis",
                        title = "Flag Analysis",
                        subtitle = "Import iBackup/JSON, resolve numeric codes with database, toggle flags, and export",
                        keywords = "flag analysis inspect resolve toggle export",
                        icon = Icons.Default.Search,
                        testTag = "card_open_flag_analysis",
                        onClick = { viewModel.selectToolTab(ActiveToolTab.FLAG_ANALYSIS) }
                    )
                )
            ),
            ToolHubCategory(
                id = "comparison",
                title = "Comparison & Updating",
                subtitle = "Compare mappings, update backups safely, and transfer flags between files",
                icon = Icons.Default.CompareArrows,
                defaultExpanded = true,
                entries = listOf(
                    ToolHubEntry(
                        id = "mapping_compare_analyzer",
                        title = "Mapping File Compare & Analyzer",
                        subtitle = "Run 2-File, 3-Way, Multi-File, and Session Diff comparisons with changelog export",
                        keywords = "compare analyzer diff 2-file 3-way multi-file session changelog",
                        icon = Icons.Default.CompareArrows,
                        accentBorder = true,
                        testTag = "card_open_mapping_compare_analyzer",
                        onClick = onOpenCompareAnalyzer
                    ),
                    ToolHubEntry(
                        id = "mapping_comparator_updater",
                        title = "Mapping Comparator & Backup Updater",
                        subtitle = "Automatically compare a new Instagram mapping with your active mapping, detect new flags and integrate selected entries into an existing backup safely.",
                        keywords = "comparator updater baseline backup safe integrate",
                        icon = Icons.Default.CompareArrows,
                        accentBorder = true,
                        testTag = "card_open_mapping_updater_studio",
                        onClick = { viewModel.selectToolTab(ActiveToolTab.MAPPING_COMPARATOR_BACKUP_UPDATER) }
                    ),
                    ToolHubEntry(
                        id = "flag_transfer",
                        title = "Flag Transfer Manager",
                        subtitle = "Browse File A & B, select & edit individual flags or subflags, resolve conflicts, and export",
                        keywords = "transfer manager move conflict file a b",
                        icon = Icons.Default.DriveFileMove,
                        accentBorder = true,
                        testTag = "card_open_flag_transfer",
                        onClick = { viewModel.selectToolTab(ActiveToolTab.FLAG_TRANSFER_MANAGER) }
                    )
                )
            ),
            ToolHubCategory(
                id = "backup_creation",
                title = "Backup Creation & Merging",
                subtitle = "Build new backups from scratch or merge multiple backups into one file",
                icon = Icons.Default.Build,
                defaultExpanded = true,
                entries = listOf(
                    ToolHubEntry(
                        id = "backup_maker",
                        title = "Backup File Maker",
                        subtitle = "Create MetaConfig backups from mapping or scratch; export as iBackup, Standard JSON, InstaAir, or HushGram",
                        keywords = "backup maker create scratch instaair hushgram ibackup",
                        icon = Icons.Default.Build,
                        accentBorder = true,
                        testTag = "card_open_backup_maker",
                        onClick = { viewModel.selectToolTab(ActiveToolTab.BACKUP_FILE_MAKER) }
                    ),
                    ToolHubEntry(
                        id = "backup_merge",
                        title = backupMergeTitle,
                        subtitle = backupMergeSubtitle,
                        keywords = "merge combine multi backup json ibackup",
                        icon = Icons.Default.MergeType,
                        accentBorder = true,
                        testTag = "card_open_backup_merge_tool",
                        onClick = { viewModel.selectToolTab(ActiveToolTab.BACKUP_MERGE_TOOL) }
                    ),
                    ToolHubEntry(
                        id = "backup_changelogs",
                        title = "Backup Changelogs",
                        subtitle = "Build formatted Instagram backup release changelogs with ready-made suggestions, templates, and TXT/PDF/MD/HTML/JSON export",
                        keywords = "backup changelogs release notes askxtylishh instaconfigs pdf txt builder suggestions templates",
                        icon = Icons.Default.Description,
                        accentBorder = true,
                        testTag = "card_open_backup_changelogs",
                        onClick = onOpenBackupChangelogs
                    ),
                    ToolHubEntry(
                        id = "flags_design",
                        title = "Flags Design",
                        subtitle = "Professional photo editor & graphic studio with gallery, multi-layer overlays, 34 mask shapes, 12 border styles, text, brush, and PNG/JPG/WebP/PDF export",
                        keywords = "flags design photo editor graphic studio instagram metaconfig announcement poster canvas layers mask border brush text templates",
                        icon = Icons.Default.AutoFixHigh,
                        accentBorder = true,
                        testTag = "card_open_flags_design",
                        onClick = onOpenFlagsDesign
                    )
                )
            ),
            ToolHubCategory(
                id = "other_utilities",
                title = "Other Utilities",
                subtitle = "Mapping management, flag explorer, file diagnostics, and settings",
                icon = Icons.Default.Tune,
                defaultExpanded = false,
                entries = listOf(
                    ToolHubEntry(
                        id = "manage_mapping",
                        title = "Manage Mapping Source",
                        subtitle = "Switch between built-in Askxtylishh.json and imported custom JSON",
                        keywords = "mapping source custom built-in switch",
                        icon = Icons.Default.Layers,
                        testTag = "tool_manage_mapping",
                        onClick = { viewModel.openSourceDialog() }
                    ),
                    ToolHubEntry(
                        id = "explore_flags",
                        title = "Explore MetaConfig Flags",
                        subtitle = "Access the comprehensive 66-category flag hierarchy",
                        keywords = "explore flags metaconfig hierarchy categories",
                        iconRes = R.drawable.ic_flags,
                        testTag = "tool_explore_flags",
                        onClick = { viewModel.selectTab(AppTab.FLAGS) }
                    ),
                    ToolHubEntry(
                        id = "file_manager_diagnostics",
                        title = "Global File Manager & Diagnostics",
                        subtitle = "Browse mappings & backups, verify SHA-256 integrity, find duplicates & manage storage",
                        keywords = "file manager diagnostics sha-256 storage duplicates",
                        icon = Icons.Default.FolderOpen,
                        isInfoTint = true,
                        testTag = "tool_open_global_file_manager",
                        onClick = { viewModel.openDiagnostics() }
                    ),
                    ToolHubEntry(
                        id = "central_feature_registry",
                        title = "Central Feature Registry (5,000 Plan)",
                        subtitle = "Honest audit dashboard, 18-module allocations, status tracking & JSON/MD/CSV export",
                        keywords = "registry inventory 5000 audit dashboard status tested planned unsupported",
                        icon = Icons.Default.Analytics,
                        isInfoTint = true,
                        testTag = "tool_open_feature_registry",
                        onClick = onOpenFeatureRegistry
                    ),
                    ToolHubEntry(
                        id = "qr_code_scanner",
                        title = "QR Code Scanner",
                        subtitle = "Built-in offline CameraX & gallery scanner with safe URL previews and Multi-QR reconstruction",
                        keywords = "qr scanner barcode camera gallery multi-qr decode reader offline",
                        icon = Icons.Default.QrCodeScanner,
                        accentBorder = true,
                        testTag = "card_open_qr_scanner",
                        onClick = onOpenQrScanner
                    ),
                    ToolHubEntry(
                        id = "settings",
                        title = "MetaTools Settings",
                        subtitle = "Configure search preferences and file management",
                        keywords = "settings preferences theme presets",
                        iconRes = R.drawable.ic_settings,
                        testTag = "tool_open_settings",
                        onClick = { viewModel.openSettings() }
                    )
                )
            ),
            ToolHubCategory(
                id = "pdf_documents",
                title = "PDF & Documents",
                subtitle = "25 offline PDF, Word, Excel, OCR, scanner, Markdown & document utilities",
                icon = Icons.Default.PictureAsPdf,
                defaultExpanded = true,
                entries = PdfDocToolId.entries.map { toolId ->
                    ToolHubEntry(
                        id = toolId.key,
                        title = toolId.title,
                        subtitle = toolId.subtitle,
                        keywords = "${toolId.key} ${toolId.keywords} ${toolId.group.label} pdf document",
                        icon = PdfDocToolIcon(toolId),
                        accentBorder = true,
                        testTag = "card_open_pdf_${toolId.key}",
                        onClick = { onOpenPdfDocTool(toolId) }
                    )
                }
            )
            )
            )
            AdvancedToolCatalog.allCategories.forEach { advCat ->
                val catTools = AdvancedToolCatalog.toolsInCategory(advCat)
                add(
                    ToolHubCategory(
                        id = advCat.id,
                        title = advCat.title,
                        subtitle = advCat.subtitle,
                        icon = AdvancedToolCatalog.categoryIcon(advCat),
                        defaultExpanded = advCat.defaultExpanded,
                        entries = catTools.map { tool ->
                            ToolHubEntry(
                                id = tool.key,
                                title = tool.title,
                                subtitle = tool.shortDescription,
                                keywords = "${tool.key} ${tool.keywords} ${advCat.title}",
                                icon = AdvancedToolCatalog.toolIcon(tool),
                                isInfoTint = advCat == com.example.model.AdvancedToolCategory.ANDROID_SYSTEM,
                                testTag = "adv_tool_${tool.key}",
                                advancedToolId = tool,
                                onClick = { onOpenAdvancedTool(tool) }
                            )
                        }
                    )
                )
            }
        }
    }

    var expandedState by remember {
        mutableStateOf(baseCategories.associate { it.id to it.defaultExpanded })
    }

    val totalToolCount = remember(baseCategories) {
        baseCategories.sumOf { it.entries.size }
    }

    val normalizedQuery = remember(searchQuery) {
        searchQuery.trim().lowercase().replace('_', ' ')
    }

    val uiGov = com.example.data.ui.LocalUiGovernance.current
    val visibleCategories = remember(
        baseCategories,
        prefs.hiddenCategoryIds,
        uiGov.hiddenToolCategoryKeys,
        uiGov.disabledToolKeys,
        uiGov.hiddenPdfCategoryKeys,
        uiGov.categorySortAlphabetical
    ) {
        val base = baseCategories
            .filter { it.id !in prefs.hiddenCategoryIds && it.id !in uiGov.hiddenToolCategoryKeys }
            .mapNotNull { cat ->
                val activeEntries = cat.entries.filter { e ->
                    if (e.id in uiGov.disabledToolKeys) return@filter false
                    if (cat.id == "pdf_documents") {
                        val pdfTool = PdfDocToolId.entries.find { it.key == e.id }
                        if (pdfTool != null && pdfTool.group.name in uiGov.hiddenPdfCategoryKeys) return@filter false
                    }
                    true
                }
                if (activeEntries.isEmpty() && uiGov.disabledToolKeys.isNotEmpty()) null
                else cat.copy(entries = activeEntries)
            }
        if (uiGov.categorySortAlphabetical) {
            base.sortedBy { it.title.lowercase() }
        } else base
    }

    val filteredCategories = remember(visibleCategories, normalizedQuery, sortMode, prefs.favoriteToolKeys, prefs.recentToolTimestamps) {
        val tokens = normalizedQuery.split(Regex("\\s+")).filter { it.isNotBlank() }
        visibleCategories.mapNotNull { cat ->
            val matched = cat.entries.filter { entry ->
                val matchesQuery = tokens.isEmpty() || run {
                    val hay = "${entry.id} ${entry.title} ${entry.subtitle} ${entry.keywords} ${cat.title}"
                        .lowercase()
                        .replace('_', ' ')
                    tokens.all { hay.contains(it) }
                }
                val matchesFav = sortMode != ToolsHubSortMode.FAVORITES ||
                    (entry.advancedToolId?.key in prefs.favoriteToolKeys)
                matchesQuery && matchesFav
            }
            if (matched.isEmpty()) {
                null
            } else {
                val sortedEntries = when (sortMode) {
                    ToolsHubSortMode.DEFAULT -> matched
                    ToolsHubSortMode.ALPHABETICAL -> matched.sortedBy { it.title.lowercase() }
                    ToolsHubSortMode.RECENT -> matched.sortedByDescending { e ->
                        e.advancedToolId?.let { prefs.recentToolTimestamps[it.key] } ?: 0L
                    }
                    ToolsHubSortMode.FAVORITES -> matched.sortedBy { it.title.lowercase() }
                }
                cat.copy(entries = sortedEntries)
            }
        }
    }

    val pinnedTools = remember(prefs.pinnedToolKeys) {
        prefs.pinnedToolKeys.mapNotNull { k -> AdvancedToolId.entries.find { it.key == k } }
    }
    val favoriteTools = remember(prefs.favoriteToolKeys, prefs.pinnedToolKeys) {
        prefs.favoriteToolKeys
            .filter { it !in prefs.pinnedToolKeys }
            .mapNotNull { k -> AdvancedToolId.entries.find { it.key == k } }
    }
    val recentTools = remember(prefs.recentToolTimestamps) {
        prefs.recentToolTimestamps.entries
            .sortedByDescending { it.value }
            .take(8)
            .mapNotNull { (k, ts) -> AdvancedToolId.entries.find { it.key == k }?.let { it to ts } }
    }

    val isSearchShown = searchActive || inlineSearchVisible || searchQuery.isNotEmpty()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = theme.screenHorizontalPadding, vertical = theme.screenVerticalPadding),
        verticalArrangement = Arrangement.spacedBy(if (prefs.compactMode) 10.dp else theme.sectionSpacing)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Tools",
                    color = theme.textPrimary,
                    fontFamily = theme.fontHeading,
                    fontSize = theme.headingSize,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "$totalToolCount MetaConfig, backup, research, dev & utility tools",
                    color = theme.textSecondary,
                    fontFamily = theme.fontBody,
                    fontSize = theme.scaledSp(12.5f)
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        if (isSearchShown) {
                            inlineSearchVisible = false
                            onSearchQueryChange("")
                            onCloseSearch()
                        } else {
                            inlineSearchVisible = true
                        }
                    },
                    modifier = Modifier.testTag("button_toggle_tools_search")
                ) {
                    Icon(
                        imageVector = if (isSearchShown) Icons.Default.Close else Icons.Default.Search,
                        contentDescription = if (isSearchShown) "Hide tools search" else "Search tools",
                        tint = if (isSearchShown) theme.accent else theme.textSecondary
                    )
                }
                IconButton(
                    onClick = { AdvancedToolsStore.setCompactMode(context, !prefs.compactMode) },
                    modifier = Modifier.testTag("button_toggle_tools_compact")
                ) {
                    Icon(
                        imageVector = if (prefs.compactMode) Icons.Default.ViewAgenda else Icons.Default.ViewStream,
                        contentDescription = if (prefs.compactMode) "Switch to standard cards" else "Switch to compact cards",
                        tint = if (prefs.compactMode) theme.accent else theme.textSecondary
                    )
                }
                IconButton(
                    onClick = { showCategoryManager = true },
                    modifier = Modifier.testTag("button_manage_tool_categories")
                ) {
                    Icon(
                        imageVector = Icons.Default.Visibility,
                        contentDescription = "Show or hide tool categories",
                        tint = if (prefs.hiddenCategoryIds.isNotEmpty()) theme.accent else theme.textSecondary
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = isSearchShown,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            com.example.ui.components.preset.PresetSearchBar(
                query = searchQuery,
                onQueryChange = onSearchQueryChange,
                placeholder = "Search all $totalToolCount tools, IDs, categories...",
                onClear = {
                    if (searchQuery.isNotEmpty()) {
                        onSearchQueryChange("")
                    } else {
                        inlineSearchVisible = false
                        onCloseSearch()
                    }
                },
                trailingContent = {
                    IconButton(
                        onClick = {
                            inlineSearchVisible = false
                            onSearchQueryChange("")
                            onCloseSearch()
                        },
                        modifier = Modifier.testTag("button_close_tools_search")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close search",
                            tint = theme.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                },
                testTag = "tools_inline_search_bar"
            )
        }

        // Sort & filter controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ToolsHubSortMode.entries.forEach { mode ->
                val selected = sortMode == mode
                FilterChip(
                    selected = selected,
                    onClick = { sortModeName = mode.name },
                    label = {
                        Text(
                            text = mode.label,
                            fontSize = theme.scaledSp(12f),
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = theme.accentContainer,
                        selectedLabelColor = theme.accent
                    ),
                    modifier = Modifier.testTag("tools_sort_${mode.name.lowercase()}")
                )
            }
            if (prefs.hiddenCategoryIds.isNotEmpty()) {
                FilterChip(
                    selected = true,
                    onClick = { showCategoryManager = true },
                    label = {
                        Text(
                            text = "${prefs.hiddenCategoryIds.size} hidden",
                            fontSize = theme.scaledSp(12f),
                            maxLines = 1
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = theme.infoContainer,
                        selectedLabelColor = theme.infoColor
                    ),
                    modifier = Modifier.testTag("tools_hidden_categories_chip")
                )
            }
        }

        operationProgress?.let { prog ->
            if (prog.isActive || prog.errorMessage != null) {
                OperationProgressBanner(
                    state = prog,
                    onCancel = { viewModel.cancelActiveOperation() },
                    onDismiss = { viewModel.dismissOperationProgress() },
                    testTag = "tools_operation_progress"
                )
            }
        }

        // Quick-access Pinned / Favorites / Recently Used strips
        if (prefs.showQuickAccess && normalizedQuery.isEmpty() && sortMode == ToolsHubSortMode.DEFAULT) {
            if (pinnedTools.isNotEmpty() || favoriteTools.isNotEmpty()) {
                QuickAccessToolsStrip(
                    title = "Pinned & Favorites",
                    icon = Icons.Default.PushPin,
                    items = (pinnedTools + favoriteTools).map { tool ->
                        Triple(tool, tool.key in prefs.pinnedToolKeys, tool.key in prefs.favoriteToolKeys)
                    },
                    timestamps = prefs.recentToolTimestamps,
                    onOpenTool = onOpenAdvancedTool
                )
            }
            if (recentTools.isNotEmpty()) {
                QuickAccessRecentStrip(
                    recentTools = recentTools,
                    onOpenTool = onOpenAdvancedTool
                )
            }
        }

        if (filteredCategories.isEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
                shape = RoundedCornerShape(theme.cardRadius),
                colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor())
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (sortMode == ToolsHubSortMode.FAVORITES) Icons.Default.Star else Icons.Default.Search,
                        contentDescription = null,
                        tint = theme.textTertiary,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = if (sortMode == ToolsHubSortMode.FAVORITES && normalizedQuery.isEmpty()) {
                            "No favorite tools yet"
                        } else {
                            "No matching tools"
                        },
                        color = theme.textPrimary,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(15f),
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (sortMode == ToolsHubSortMode.FAVORITES && normalizedQuery.isEmpty()) {
                            "Open any advanced tool and tap the star icon to keep it handy here."
                        } else {
                            "Try a keyword like metaconfig, json, xml, qr, diff, regex, apk, or direct."
                        },
                        color = theme.textSecondary,
                        fontFamily = theme.fontBody,
                        fontSize = theme.scaledSp(12.5f)
                    )
                }
            }
        } else {
            filteredCategories.forEach { category ->
                val isExpanded = if (normalizedQuery.isNotEmpty() || sortMode != ToolsHubSortMode.DEFAULT) {
                    true
                } else {
                    expandedState[category.id] ?: category.defaultExpanded
                }
                ExpandableToolCategoryCard(
                    category = category,
                    expanded = isExpanded,
                    compactMode = prefs.compactMode,
                    favoriteToolKeys = prefs.favoriteToolKeys,
                    pinnedToolKeys = prefs.pinnedToolKeys,
                    onToggleExpand = {
                        expandedState = expandedState.toMutableMap().apply {
                            put(category.id, !isExpanded)
                        }
                    }
                )
            }
        }
    }

    if (showCategoryManager) {
        AlertDialog(
            onDismissRequest = { showCategoryManager = false },
            containerColor = theme.surface,
            title = {
                Text(
                    text = "Manage Tool Categories",
                    color = theme.textPrimary,
                    fontFamily = theme.fontHeading,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Hiding a category only declutters the Tools hub. No tools or saved data are deleted.",
                        color = theme.textSecondary,
                        fontSize = theme.scaledSp(12f),
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    baseCategories.forEach { cat ->
                        val isVisible = cat.id !in prefs.hiddenCategoryIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { AdvancedToolsStore.toggleHiddenCategory(context, cat.id) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isVisible,
                                onCheckedChange = { AdvancedToolsStore.toggleHiddenCategory(context, cat.id) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = cat.title,
                                    color = theme.textPrimary,
                                    fontSize = theme.scaledSp(13.5f),
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "${cat.entries.size} tools",
                                    color = theme.textTertiary,
                                    fontSize = theme.scaledSp(11.5f)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCategoryManager = false }) {
                    Text("Done", color = theme.accent, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun QuickAccessToolsStrip(
    title: String,
    icon: ImageVector,
    items: List<Triple<AdvancedToolId, Boolean, Boolean>>,
    timestamps: Map<String, Long>,
    onOpenTool: (AdvancedToolId) -> Unit
) {
    val theme = LocalMetaTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = theme.accent, modifier = Modifier.size(16.dp))
            Text(
                text = title.uppercase(),
                color = theme.accent,
                fontFamily = theme.fontCategoryHeader,
                fontSize = theme.scaledSp(11f),
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items.forEach { (tool, isPinned, isFav) ->
                val lastUsed = timestamps[tool.key] ?: 0L
                Card(
                    onClick = { onOpenTool(tool) },
                    shape = RoundedCornerShape(theme.cardRadius),
                    colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
                    modifier = Modifier
                        .width(172.dp)
                        .border(theme.cardBorderWidth, theme.accentBorder, RoundedCornerShape(theme.cardRadius))
                        .testTag("quick_tool_${tool.key}")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = AdvancedToolCatalog.toolIcon(tool),
                                contentDescription = null,
                                tint = theme.accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                if (isPinned) {
                                    Icon(Icons.Default.PushPin, contentDescription = "Pinned", tint = theme.accent, modifier = Modifier.size(12.dp))
                                }
                                if (isFav) {
                                    Icon(Icons.Default.Star, contentDescription = "Favorite", tint = theme.accent, modifier = Modifier.size(12.dp))
                                }
                            }
                        }
                        Text(
                            text = tool.title,
                            color = theme.textPrimary,
                            fontFamily = theme.fontHeading,
                            fontSize = theme.scaledSp(12.5f),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (lastUsed > 0L) formatToolTimestamp(lastUsed) else tool.category.title,
                            color = theme.textTertiary,
                            fontSize = theme.scaledSp(10.5f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickAccessRecentStrip(
    recentTools: List<Pair<AdvancedToolId, Long>>,
    onOpenTool: (AdvancedToolId) -> Unit
) {
    val theme = LocalMetaTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Default.History, contentDescription = null, tint = theme.textSecondary, modifier = Modifier.size(16.dp))
            Text(
                text = "RECENTLY USED",
                color = theme.textSecondary,
                fontFamily = theme.fontCategoryHeader,
                fontSize = theme.scaledSp(11f),
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            recentTools.forEach { (tool, timestampMs) ->
                Card(
                    onClick = { onOpenTool(tool) },
                    shape = RoundedCornerShape(theme.cardRadius),
                    colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
                    modifier = Modifier
                        .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                        .testTag("recent_tool_${tool.key}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = AdvancedToolCatalog.toolIcon(tool),
                            contentDescription = null,
                            tint = theme.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Column {
                            Text(
                                text = tool.title,
                                color = theme.textPrimary,
                                fontSize = theme.scaledSp(12f),
                                fontWeight = FontWeight.Medium,
                                maxLines = 1
                            )
                            Text(
                                text = formatToolTimestamp(timestampMs),
                                color = theme.textTertiary,
                                fontSize = theme.scaledSp(10.5f),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpandableToolCategoryCard(
    category: ToolHubCategory,
    expanded: Boolean,
    compactMode: Boolean,
    favoriteToolKeys: Set<String>,
    pinnedToolKeys: Set<String>,
    onToggleExpand: () -> Unit
) {
    val theme = LocalMetaTheme.current
    val spec = com.example.data.theme.LocalAppUiPresetSpec.current

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
            .testTag("tool_category_${category.id}"),
        shape = RoundedCornerShape(theme.cardRadius),
        colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (spec.isFloating && !theme.config.accessibility.disableDecorativeShadows) spec.cardElevation else 0.dp
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 14.dp, vertical = if (compactMode) 10.dp else 14.dp)
                    .testTag("tool_category_header_${category.id}"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(if (compactMode) 32.dp else 38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(theme.accentContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = category.icon,
                        contentDescription = null,
                        tint = theme.accent,
                        modifier = Modifier.size(if (compactMode) 18.dp else 20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = category.title,
                            color = theme.textPrimary,
                            fontFamily = theme.fontHeading,
                            fontSize = theme.scaledSp(if (compactMode) 14f else 15f),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(theme.accentContainer)
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "${category.entries.size}",
                                color = theme.accent,
                                fontFamily = theme.fontBody,
                                fontSize = theme.scaledSp(11f),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (!compactMode) {
                        Text(
                            text = category.subtitle,
                            color = theme.textSecondary,
                            fontFamily = theme.fontBody,
                            fontSize = theme.scaledSp(12f),
                            lineHeight = 16.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse ${category.title}" else "Expand ${category.title}",
                    tint = theme.textSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(if (compactMode) 6.dp else 8.dp)
                ) {
                    category.entries.forEach { entry ->
                        val tint = if (entry.isInfoTint) theme.infoColor else theme.accent
                        val bg = if (entry.isInfoTint) theme.infoContainer else theme.accentContainer
                        val isFav = entry.advancedToolId?.key in favoriteToolKeys
                        val isPin = entry.advancedToolId?.key in pinnedToolKeys
                        Card(
                            onClick = entry.onClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = theme.cardBorderWidth,
                                    color = if (entry.accentBorder || isPin) theme.accentBorder else theme.border,
                                    shape = RoundedCornerShape(theme.cardRadius)
                                )
                                .testTag(entry.testTag),
                            shape = RoundedCornerShape(theme.cardRadius),
                            colors = CardDefaults.cardColors(containerColor = theme.cardHover.copy(alpha = 0.55f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(if (compactMode) 8.dp else 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(if (compactMode) 30.dp else 36.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(bg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (entry.icon != null) {
                                        Icon(
                                            imageVector = entry.icon,
                                            contentDescription = null,
                                            tint = tint,
                                            modifier = Modifier.size(if (compactMode) 17.dp else 20.dp)
                                        )
                                    } else if (entry.iconRes != null) {
                                        Icon(
                                            painter = painterResource(id = entry.iconRes),
                                            contentDescription = null,
                                            tint = tint,
                                            modifier = Modifier.size(if (compactMode) 17.dp else 20.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text(
                                            text = entry.title,
                                            color = theme.textPrimary,
                                            fontFamily = theme.fontHeading,
                                            fontSize = theme.scaledSp(if (compactMode) 13f else 14f),
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f, fill = false),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (isPin) {
                                            Icon(Icons.Default.PushPin, contentDescription = "Pinned", tint = theme.accent, modifier = Modifier.size(13.dp))
                                        }
                                        if (isFav) {
                                            Icon(Icons.Default.Star, contentDescription = "Favorite", tint = theme.accent, modifier = Modifier.size(13.dp))
                                        }
                                    }
                                    if (!compactMode) {
                                        Text(
                                            text = entry.subtitle,
                                            color = theme.textSecondary,
                                            fontFamily = theme.fontBody,
                                            fontSize = theme.scaledSp(12f),
                                            lineHeight = 15.sp
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = null,
                                    tint = theme.textTertiary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickLaunchToolCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    accentBorder: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val theme = LocalMetaTheme.current
    val spec = com.example.data.theme.LocalAppUiPresetSpec.current
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                theme.cardBorderWidth,
                if (accentBorder) theme.accentBorder else theme.border,
                RoundedCornerShape(theme.cardRadius)
            )
            .testTag(testTag),
        shape = RoundedCornerShape(theme.cardRadius),
        colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (spec.isFloating && !theme.config.accessibility.disableDecorativeShadows) spec.cardElevation else 0.dp
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = theme.textPrimary,
                    fontFamily = theme.fontHeading,
                    fontSize = theme.scaledSp(14f),
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    color = theme.textSecondary,
                    fontFamily = theme.fontBody,
                    fontSize = theme.scaledSp(12f),
                    lineHeight = 15.sp
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = theme.textTertiary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun ToolsComparisonResultsSection(
    viewModel: MetaToolsViewModel,
    currentReport: com.example.model.ComparisonReport,
    onOpenMultiCategoryDialog: () -> Unit,
    onLaunchSpecializedSave: (String, ExportFileFormat) -> Unit,
    onOpenExportDialog: (ExportReportType, String?) -> Unit,
    onDirectSaveReport: (ExportReportType, ExportFileFormat, String?, Boolean) -> Unit,
    onLaunchGenericTextSave: (String, String, String) -> Unit
) {
    val multiFileReport by viewModel.multiFileReport.collectAsStateWithLifecycle()
    val sessionDiffReport by viewModel.sessionDiffReport.collectAsStateWithLifecycle()
    val activeResultSection by viewModel.activeResultSection.collectAsStateWithLifecycle()
    val quickFilter by viewModel.compareQuickFilter.collectAsStateWithLifecycle()
    val searchQuery by viewModel.compareSearchQuery.collectAsStateWithLifecycle()
    val compareSearchHistory by viewModel.compareSearchHistory.collectAsStateWithLifecycle()
    val catalogCategory by viewModel.catalogCategoryFilter.collectAsStateWithLifecycle()
    val selectedCatalogCategories by viewModel.selectedCatalogCategories.collectAsStateWithLifecycle()
    val catalogSort by viewModel.catalogSortOption.collectAsStateWithLifecycle()
    val catalogScope by viewModel.catalogScopeFilter.collectAsStateWithLifecycle()
    val namespaceFilter by viewModel.namespaceFilter.collectAsStateWithLifecycle()
    val exactSubflagCount by viewModel.exactSubflagCountFilter.collectAsStateWithLifecycle()
    val onlyInOneMapping by viewModel.onlyInOneMappingFilter.collectAsStateWithLifecycle()
    val favoritesOnly by viewModel.favoritesOnlyFilter.collectAsStateWithLifecycle()
    val favoriteFlagNames by viewModel.favoriteFlagNames.collectAsStateWithLifecycle()
    val catalogDisplayMode by viewModel.catalogDisplayMode.collectAsStateWithLifecycle()
    val expandAllCategories by viewModel.expandAllCatalogCategories.collectAsStateWithLifecycle()
    val selectedResultKeys by viewModel.selectedResultKeys.collectAsStateWithLifecycle()
    val searchIndex by viewModel.compareSearchIndex.collectAsStateWithLifecycle()
    val compareHistory by viewModel.compareHistory.collectAsStateWithLifecycle()
    val governanceAudit by viewModel.governanceAudit.collectAsStateWithLifecycle()
    val growthForecast by viewModel.growthForecast.collectAsStateWithLifecycle()
    val mappingSnapshots by viewModel.mappingSnapshots.collectAsStateWithLifecycle()
    val customRules by viewModel.customValidationRules.collectAsStateWithLifecycle()
    val bulkValidationResults by viewModel.bulkCategoryValidation.collectAsStateWithLifecycle()
    val selectedSubFlagKeys by viewModel.selectedSubFlagKeys.collectAsStateWithLifecycle()
    val frequentlyModified by viewModel.frequentlyModifiedFlags.collectAsStateWithLifecycle()
    val flagActivityTimeline by viewModel.flagActivityTimeline.collectAsStateWithLifecycle()
    val activitySearchQuery by viewModel.activitySearchQuery.collectAsStateWithLifecycle()
    val mappingVersionHistory by viewModel.mappingVersionHistory.collectAsStateWithLifecycle()
    val flagTimelineQuery by viewModel.flagTimelineQuery.collectAsStateWithLifecycle()
    val flagTimelineResult by viewModel.flagTimelineResult.collectAsStateWithLifecycle()
    val changelogDocument by viewModel.currentChangelogDoc.collectAsStateWithLifecycle()
    val changelogRawText by viewModel.changelogRawText.collectAsStateWithLifecycle()
    val changelogApplication by viewModel.changelogApplication.collectAsStateWithLifecycle()
    val changelogVersion by viewModel.changelogVersion.collectAsStateWithLifecycle()
    val activeChangelogTemplate by viewModel.activeChangelogTemplate.collectAsStateWithLifecycle()
    val availableChangelogTemplates by viewModel.availableChangelogTemplates.collectAsStateWithLifecycle()
    val canUndoChangelog by viewModel.canUndoChangelog.collectAsStateWithLifecycle()
    val canRedoChangelog by viewModel.canRedoChangelog.collectAsStateWithLifecycle()
    val savedChangelogs by viewModel.savedChangelogs.collectAsStateWithLifecycle()
    val changelogCompareResult by viewModel.changelogCompareResult.collectAsStateWithLifecycle()
    val comparisonFilterConfig by viewModel.comparisonFilterConfig.collectAsStateWithLifecycle()
    val savedFilterPresets by viewModel.savedFilterPresets.collectAsStateWithLifecycle()
    val analyticsMetrics by viewModel.analyticsMetrics.collectAsStateWithLifecycle()
    val exportCenterCards by viewModel.exportCenterCards.collectAsStateWithLifecycle()
    val recentChangelogVersions by viewModel.recentChangelogVersions.collectAsStateWithLifecycle()
    val ambiguousResolutions by viewModel.ambiguousResolutions.collectAsStateWithLifecycle()
    val overriddenSplitReliableKeys by viewModel.overriddenSplitReliableKeys.collectAsStateWithLifecycle()
    val exportCenterHistory by viewModel.exportCenterHistory.collectAsStateWithLifecycle()
    val exportCenterCompareResult by viewModel.exportCenterCompareResult.collectAsStateWithLifecycle()

    MappingResultSectionsHub(
        report = currentReport,
        multiFileReport = multiFileReport,
        sessionDiffReport = sessionDiffReport,
        activeSection = activeResultSection,
        onSelectSection = { viewModel.setActiveResultSection(it) },
        searchQuery = searchQuery,
        onSearchQueryChanged = { viewModel.onCompareSearchQueryChanged(it) },
        onCommitSearchHistory = { viewModel.commitCompareSearchToHistory(it) },
        onClearSearch = { viewModel.clearCompareSearch() },
        compareSearchHistory = compareSearchHistory,
        onClearSearchHistory = { viewModel.clearCompareSearchHistory() },
        quickFilter = quickFilter,
        onQuickFilterSelected = { viewModel.setCompareQuickFilter(it) },
        catalogCategory = catalogCategory,
        selectedCatalogCategories = selectedCatalogCategories,
        onSelectCatalogCategory = { viewModel.setCatalogCategoryFilter(it) },
        onOpenMultiCategoryDialog = onOpenMultiCategoryDialog,
        catalogSort = catalogSort,
        onSelectCatalogSort = { viewModel.setCatalogSortOption(it) },
        catalogScope = catalogScope,
        onSelectCatalogScope = { viewModel.setCatalogScopeFilter(it) },
        namespaceFilter = namespaceFilter,
        onSelectNamespaceFilter = { viewModel.setNamespaceFilter(it) },
        exactSubflagCount = exactSubflagCount,
        onSelectExactSubflagCount = { viewModel.setExactSubflagCountFilter(it) },
        onlyInOneMapping = onlyInOneMapping,
        onToggleOnlyInOneMapping = { viewModel.setOnlyInOneMappingFilter(it) },
        favoritesOnly = favoritesOnly,
        onToggleFavoritesOnly = { viewModel.setFavoritesOnlyFilter(it) },
        favoriteFlagNames = favoriteFlagNames,
        onToggleFavoriteFlag = { viewModel.toggleFavoriteFlag(it) },
        catalogDisplayMode = catalogDisplayMode,
        onSelectCatalogDisplayMode = { viewModel.setCatalogDisplayMode(it) },
        expandAllCategories = expandAllCategories,
        onToggleExpandAllCategories = { viewModel.toggleExpandAllCatalogCategories() },
        selectedResultKeys = selectedResultKeys,
        onToggleResultSelection = { viewModel.toggleResultSelection(it) },
        onClearResultSelection = { viewModel.clearResultSelection() },
        onBulkCopySelected = { viewModel.bulkCopySelected(currentReport) },
        selectedSubFlagKeys = selectedSubFlagKeys,
        onToggleSubFlagSelection = { viewModel.toggleSubFlagSelection(it) },
        governanceAudit = governanceAudit,
        growthForecast = growthForecast,
        snapshots = mappingSnapshots,
        customRules = customRules,
        bulkValidationResults = bulkValidationResults,
        frequentlyModified = frequentlyModified,
        flagActivityTimeline = flagActivityTimeline,
        activitySearchQuery = activitySearchQuery,
        onActivitySearchQueryChange = { viewModel.updateActivitySearchQuery(it) },
        onCreateSnapshot = { viewModel.createMappingSnapshot(it) },
        onRestoreSnapshot = { viewModel.restoreMappingSnapshot(it) },
        onDeleteSnapshot = { viewModel.deleteMappingSnapshot(it) },
        onAddCustomRule = { n, t, p, c -> viewModel.addCustomValidationRule(n, t, p, c) },
        onToggleCustomRule = { viewModel.toggleCustomValidationRule(it) },
        onDeleteCustomRule = { viewModel.deleteCustomValidationRule(it) },
        onRunBulkCategoryValidation = { viewModel.runBulkCategoryValidation() },
        onExportSpecialized = { kind, fmt, save ->
            val content = viewModel.buildSpecializedCompareExport(currentReport, kind, fmt)
            if (save) {
                onLaunchSpecializedSave(kind, fmt)
            } else if (kind.startsWith("SHARE_")) {
                viewModel.shareText(content, "Share $kind Report")
            } else {
                viewModel.copyText(content, "$kind Report")
            }
        },
        onResetSavedFilterPreferences = { viewModel.resetCompareFilterPreferences() },
        onOpenExportDialog = onOpenExportDialog,
        onDirectSaveReport = onDirectSaveReport,
        onDirectCopyReport = { type, fmt, cat ->
            val content = viewModel.buildExportContentForReport(currentReport, type, fmt, cat)
            viewModel.copyText(content, type.title)
        },
        onDirectShareReport = { type, fmt, cat ->
            val content = viewModel.buildExportContentForReport(currentReport, type, fmt, cat)
            viewModel.shareText(content, type.title)
        },
        onCopyAllInCategory = { cat -> viewModel.copyAllFlagsInCategory(currentReport, cat) },
        onOpenFlagDetail = { viewModel.openFlagDetail(it) },
        onOpenFlagDetailByName = { viewModel.openFlagDetailByName(it) },
        onCopy = { text, label -> viewModel.copyText(text, label) },
        onShare = { text, title -> viewModel.shareText(text, title) },
        onRefreshReindex = { viewModel.refreshAndReindexComparison() },
        searchIndex = searchIndex,
        compareHistory = compareHistory,
        onLoadHistoryRecord = { viewModel.loadHistorySession(it) },
        onDeleteHistoryRecord = { viewModel.deleteHistorySession(it) },
        onClearAllHistory = { viewModel.clearAllCompareHistory() },
        upgradeState = MappingToolUpgradeState(
            changelogDocument = changelogDocument,
            changelogRawText = changelogRawText,
            changelogApplication = changelogApplication,
            changelogVersion = changelogVersion,
            activeTemplate = activeChangelogTemplate,
            availableTemplates = availableChangelogTemplates,
            canUndoChangelog = canUndoChangelog,
            canRedoChangelog = canRedoChangelog,
            savedChangelogs = savedChangelogs,
            changelogCompareResult = changelogCompareResult,
            filterConfig = comparisonFilterConfig,
            savedFilterPresets = savedFilterPresets,
            analyticsMetrics = analyticsMetrics,
            versionHistory = mappingVersionHistory,
            flagTimelineQuery = flagTimelineQuery,
            flagTimelineResult = flagTimelineResult,
            exportCenterCards = exportCenterCards,
            recentChangelogVersions = recentChangelogVersions,
            ambiguousResolutions = ambiguousResolutions,
            overriddenSplitReliableKeys = overriddenSplitReliableKeys,
            exportCenterHistory = exportCenterHistory,
            exportCenterCompareResult = exportCenterCompareResult
        ),
        upgradeCallbacks = MappingToolUpgradeCallbacks(
            onChangelogAppChange = { viewModel.setChangelogApplication(it) },
            onChangelogVersionChange = { viewModel.setChangelogVersion(it) },
            onSelectChangelogTemplate = { viewModel.selectChangelogTemplate(it) },
            onSaveChangelogTemplate = { viewModel.saveOrUpdateChangelogTemplate(it) },
            onDeleteChangelogTemplate = { viewModel.deleteChangelogTemplate(it) },
            onRestoreDefaultTemplates = { viewModel.restoreDefaultChangelogTemplates() },
            onEditChangelogRaw = { viewModel.editChangelogRawText(it) },
            onUpdateChangelogCustomSection = { t, b -> viewModel.updateChangelogCustomSection(t, b) },
            onUndoChangelog = { viewModel.undoChangelogEdit() },
            onRedoChangelog = { viewModel.redoChangelogEdit() },
            onRegenerateChangelog = { viewModel.regenerateChangelog() },
            onCopyChangelogComplete = { viewModel.copyChangelogComplete() },
            onCopyChangelogSection = { viewModel.copyChangelogSection(it) },
            onShareChangelogText = { viewModel.shareChangelogAsText() },
            onShareChangelogFile = { viewModel.shareChangelogAsFile(it) },
            onSaveChangelogSaf = { fmt ->
                val doc = changelogDocument
                val content = viewModel.buildChangelogExportContent(fmt)
                if (doc != null && content.isNotBlank()) {
                    onLaunchGenericTextSave(
                        content,
                        "Saved ${fmt.label} changelog",
                        MappingChangelogEngine.suggestedFileName(doc.application, doc.version, fmt.extension)
                    )
                }
            },
            onSaveChangelogToLibrary = { viewModel.saveCurrentChangelogToLibrary(it) },
            onLoadSavedChangelog = { viewModel.loadSavedChangelog(it) },
            onRenameSavedChangelog = { id, title -> viewModel.renameSavedChangelog(id, title) },
            onDuplicateSavedChangelog = { viewModel.duplicateSavedChangelog(it) },
            onToggleFavoriteSavedChangelog = { viewModel.toggleSavedChangelogFavorite(it) },
            onTogglePinSavedChangelog = { viewModel.toggleSavedChangelogPin(it) },
            onDeleteSavedChangelog = { viewModel.deleteSavedChangelog(it) },
            onCompareSavedChangelogs = { l, r -> viewModel.compareTwoSavedChangelogs(l, r) },
            onClearChangelogCompare = { viewModel.clearChangelogCompareResult() },
            onMultiExportSavedChangelogs = { records, fmt ->
                val bundled = MappingChangelogEngine.buildMultiChangelogExport(records, fmt)
                if (bundled.isNotBlank()) {
                    onLaunchGenericTextSave(
                        bundled,
                        "Exported ${records.size} changelogs (${fmt.label})",
                        "MetaTools_Changelogs_Bundle.${fmt.extension}"
                    )
                }
            },
            onUpdateFilterConfig = { viewModel.updateComparisonFilterConfig(it) },
            onResetComparisonFilters = { viewModel.resetComparisonFilters() },
            onSaveFilterPreset = { viewModel.saveComparisonFilterPreset(it) },
            onApplyFilterPreset = { viewModel.applyComparisonFilterPreset(it) },
            onDeleteFilterPreset = { viewModel.deleteComparisonFilterPreset(it) },
            onRevalidateMapping = { viewModel.revalidateCurrentComparison() },
            onExportValidationReport = {
                val txt = viewModel.buildValidationReportText()
                if (txt.isNotBlank()) {
                    onLaunchGenericTextSave(txt, "Saved validation report", "Mapping_Validation_Report.txt")
                }
            },
            onSendToBackupUpdater = { viewModel.sendComparisonToBackupUpdater() },
            onSaveMappingVersion = { isNew, lbl, ver -> viewModel.saveCurrentMappingVersion(isNew, lbl, ver) },
            onRenameMappingVersion = { id, lbl, ver -> viewModel.renameMappingVersion(id, lbl, ver) },
            onDeleteMappingVersion = { viewModel.deleteMappingVersion(it) },
            onCompareTwoMappingVersions = { a, b -> viewModel.compareTwoMappingVersions(a, b) },
            onRestoreMappingVersion = { e, asOld -> viewModel.restoreMappingVersionIntoCompare(e, asOld) },
            onLookupFlagTimeline = { viewModel.lookupFlagTimeline(it) },
            onExportMappingHistory = { asJson ->
                val content = viewModel.buildMappingHistoryExportText(asJson)
                if (content.isNotBlank()) {
                    onLaunchGenericTextSave(
                        content,
                        "Saved mapping version history",
                        if (asJson) "Mapping_History.json" else "Mapping_History.txt"
                    )
                }
            },
            exportCenterCallbacks = ExportCenterUiCallbacks(
                onSearchChange = { type, q -> viewModel.updateExportCenterSearch(type, q) },
                onToggleCategory = { type, cat -> viewModel.toggleExportCenterCategory(type, cat) },
                onClearCategories = { type -> viewModel.clearExportCenterCategories(type) },
                onSortChange = { type, sort -> viewModel.setExportCenterSort(type, sort) },
                onToggleIncludeMetadata = { type, inc -> viewModel.setExportCenterIncludeMetadata(type, inc) },
                onToggleIncludeTimestamp = { type, inc -> viewModel.setExportCenterIncludeTimestamp(type, inc) },
                onToggleEntrySelection = { type, key -> viewModel.toggleExportCenterEntrySelection(type, key) },
                onSelectAllEntries = { type -> viewModel.selectAllExportCenterEntries(type) },
                onDeselectAllEntries = { type -> viewModel.deselectAllExportCenterEntries(type) },
                onEditText = { type, txt -> viewModel.editExportCenterText(type, txt) },
                onResetText = { type -> viewModel.resetExportCenterText(type) },
                onCopyCard = { type, selOnly -> viewModel.copyExportCenterCard(type, selOnly) },
                onShareCardText = { type, selOnly -> viewModel.shareExportCenterCardText(type, selOnly) },
                onShareCardFile = { type, fmt, selOnly -> viewModel.shareExportCenterCardFile(type, fmt, selOnly) },
                onExportCardSaf = { type, fmt, selOnly ->
                    val content = viewModel.buildExportCenterContent(type, fmt, selOnly)
                    if (content.isNotBlank()) {
                        onLaunchGenericTextSave(
                            content,
                            "Exported ${type.shortLabel} (.${fmt.extension})",
                            viewModel.suggestedExportCenterFileName(type, fmt, selOnly)
                        )
                    }
                },
                onSaveCardToHistory = { type -> viewModel.saveExportCenterCardToHistory(type) },
                onReopenHistoryRecord = { rec -> viewModel.reopenExportCenterHistoryRecord(rec) },
                onDeleteHistoryRecord = { id -> viewModel.deleteExportCenterHistoryRecord(id) },
                onCompareHistoryRecords = { l, r -> viewModel.compareExportCenterHistoryRecords(l, r) },
                onClearHistoryCompare = { viewModel.clearExportCenterCompareResult() },
                onResolveAmbiguousMatch = { key, act -> viewModel.resolveAmbiguousMatch(key, act) },
                onToggleSplitReliableRename = { key -> viewModel.toggleSplitReliableRename(key) },
                onCommitVersionPreset = { ver -> viewModel.commitChangelogVersionPreset(ver) },
                onSelectRecentVersion = { ver -> viewModel.setChangelogVersion(ver) }
            )
        )
    )
}


