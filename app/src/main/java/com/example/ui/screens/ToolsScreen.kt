package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import com.example.ui.screens.BackupFileMakerScreen
import com.example.ui.screens.FlagTransferManagerScreen
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.data.MappingChangelogEngine
import com.example.model.ChangelogExportFormat
import com.example.model.CompareMode
import com.example.model.ExportFileFormat
import com.example.model.ExportReportType
import com.example.ui.components.CompareModeSelector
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
import com.example.ui.components.PasteMappingJsonDialog
import com.example.ui.components.SessionDiffSetupSection
import com.example.ui.components.OperationProgressBanner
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
    modifier: Modifier = Modifier
) {
    val activeToolTab by viewModel.activeToolTab.collectAsStateWithLifecycle()
    val operationProgress by viewModel.operationProgress.collectAsStateWithLifecycle()

    if (activeToolTab == ActiveToolTab.CODE_TO_NAME_CONVERTER) {
        JsonCodeToNameConverterScreen(
            viewModel = viewModel,
            onBack = { viewModel.selectToolTab(ActiveToolTab.MAPPING_COMPARE) },
            modifier = modifier
        )
        return
    }

    if (activeToolTab == ActiveToolTab.FLAG_INFORMATION) {
        FlagInformationScreen(
            onBack = { viewModel.selectToolTab(ActiveToolTab.MAPPING_COMPARE) },
            modifier = modifier
        )
        return
    }

    if (activeToolTab == ActiveToolTab.IBACKUP_CONVERTER) {
        IBackupConverterScreen(
            onBack = { viewModel.selectToolTab(ActiveToolTab.MAPPING_COMPARE) },
            modifier = modifier
        )
        return
    }

    if (activeToolTab == ActiveToolTab.FLAG_ANALYSIS) {
        FlagAnalysisScreen(
            viewModel = viewModel,
            onBack = { viewModel.selectToolTab(ActiveToolTab.MAPPING_COMPARE) },
            modifier = modifier
        )
        return
    }

    if (activeToolTab == ActiveToolTab.FLAG_TRANSFER_MANAGER) {
        FlagTransferManagerScreen(
            metaToolsViewModel = viewModel,
            onBack = { viewModel.selectToolTab(ActiveToolTab.MAPPING_COMPARE) },
            modifier = modifier
        )
        return
    }

    if (activeToolTab == ActiveToolTab.BACKUP_FILE_MAKER) {
        BackupFileMakerScreen(
            metaToolsViewModel = viewModel,
            onBack = { viewModel.selectToolTab(ActiveToolTab.MAPPING_COMPARE) },
            modifier = modifier
        )
        return
    }

    if (activeToolTab == ActiveToolTab.MAPPING_COMPARATOR_BACKUP_UPDATER) {
        MappingComparatorBackupUpdaterScreen(
            onBack = { viewModel.selectToolTab(ActiveToolTab.MAPPING_COMPARE) },
            modifier = modifier
        )
        return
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
    val selectedFlagDetail by viewModel.selectedCatalogFlagDetail.collectAsStateWithLifecycle()
    val compareHistory by viewModel.compareHistory.collectAsStateWithLifecycle()
    val threeWayBase by viewModel.threeWayBaseSource.collectAsStateWithLifecycle()
    val threeWayA by viewModel.threeWaySourceA.collectAsStateWithLifecycle()
    val threeWayB by viewModel.threeWaySourceB.collectAsStateWithLifecycle()
    val threeWayReport by viewModel.threeWayReport.collectAsStateWithLifecycle()
    val governanceAudit by viewModel.governanceAudit.collectAsStateWithLifecycle()
    val growthForecast by viewModel.growthForecast.collectAsStateWithLifecycle()
    val mappingSnapshots by viewModel.mappingSnapshots.collectAsStateWithLifecycle()
    val customRules by viewModel.customValidationRules.collectAsStateWithLifecycle()
    val bulkValidationResults by viewModel.bulkCategoryValidation.collectAsStateWithLifecycle()
    val selectedSubFlagKeys by viewModel.selectedSubFlagKeys.collectAsStateWithLifecycle()
    val frequentlyModified by viewModel.frequentlyModifiedFlags.collectAsStateWithLifecycle()
    val flagActivityTimeline by viewModel.flagActivityTimeline.collectAsStateWithLifecycle()
    val activitySearchQuery by viewModel.activitySearchQuery.collectAsStateWithLifecycle()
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
        // Screen Title
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Tools",
                    color = theme.textPrimary,
                    fontFamily = theme.fontHeading,
                    fontSize = theme.headingSize,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Mapping comparisons and MetaConfig inspection tools",
                    color = theme.textSecondary,
                    fontFamily = theme.fontBody,
                    fontSize = theme.scaledSp(13f)
                )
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

        // Tool Mode Switcher Bar (Single-line horizontally scrollable tabs, no wrapping/truncation)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(theme.cardRadius))
                .background(if (hasPhoto) theme.cardContainerColor().copy(alpha = 0.88f) else theme.cardContainerColor())
                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                .horizontalScroll(shortcutScrollState)
                .padding(4.dp)
                .testTag("tools_shortcut_bar"),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ToolSwitcherTab(
                title = "Compare",
                icon = Icons.Default.CompareArrows,
                isSelected = activeToolTab == ActiveToolTab.MAPPING_COMPARE,
                onClick = {
                    viewModel.selectToolTab(ActiveToolTab.MAPPING_COMPARE)
                    coroutineScope.launch { shortcutScrollState.animateScrollTo(0) }
                },
                testTag = "tab_mapping_compare"
            )
            ToolSwitcherTab(
                title = "Code → Name",
                icon = Icons.Default.AutoFixHigh,
                isSelected = activeToolTab == ActiveToolTab.CODE_TO_NAME_CONVERTER,
                onClick = { viewModel.selectToolTab(ActiveToolTab.CODE_TO_NAME_CONVERTER) },
                testTag = "tab_code_to_name"
            )
            ToolSwitcherTab(
                title = "Flag Info",
                icon = Icons.Default.Info,
                isSelected = activeToolTab == ActiveToolTab.FLAG_INFORMATION,
                onClick = { viewModel.selectToolTab(ActiveToolTab.FLAG_INFORMATION) },
                testTag = "tab_flag_information"
            )
            ToolSwitcherTab(
                title = "Analysis",
                icon = Icons.Default.Search,
                isSelected = activeToolTab == ActiveToolTab.FLAG_ANALYSIS,
                onClick = { viewModel.selectToolTab(ActiveToolTab.FLAG_ANALYSIS) },
                testTag = "tab_flag_analysis"
            )
            ToolSwitcherTab(
                title = "Converter",
                icon = Icons.Default.SwapVert,
                isSelected = activeToolTab == ActiveToolTab.IBACKUP_CONVERTER,
                onClick = { viewModel.selectToolTab(ActiveToolTab.IBACKUP_CONVERTER) },
                testTag = "tab_ibackup_converter"
            )
            ToolSwitcherTab(
                title = "Transfer",
                icon = Icons.Default.DriveFileMove,
                isSelected = activeToolTab == ActiveToolTab.FLAG_TRANSFER_MANAGER,
                onClick = { viewModel.selectToolTab(ActiveToolTab.FLAG_TRANSFER_MANAGER) },
                testTag = "tab_flag_transfer"
            )
            ToolSwitcherTab(
                title = "Backup Maker",
                icon = Icons.Default.Build,
                isSelected = activeToolTab == ActiveToolTab.BACKUP_FILE_MAKER,
                onClick = { viewModel.selectToolTab(ActiveToolTab.BACKUP_FILE_MAKER) },
                testTag = "tab_backup_maker"
            )
            ToolSwitcherTab(
                title = stringResource(R.string.tool_updater_studio_short_tab),
                icon = Icons.Default.CompareArrows,
                isSelected = activeToolTab == ActiveToolTab.MAPPING_COMPARATOR_BACKUP_UPDATER,
                onClick = { viewModel.selectToolTab(ActiveToolTab.MAPPING_COMPARATOR_BACKUP_UPDATER) },
                testTag = "tab_mapping_updater_studio"
            )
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

        // Quick Launch Card for JSON Code to Name Converter
        Card(
            onClick = { viewModel.selectToolTab(ActiveToolTab.CODE_TO_NAME_CONVERTER) },
            modifier = Modifier
                .fillMaxWidth()
                .border(theme.cardBorderWidth, theme.accentBorder, RoundedCornerShape(theme.cardRadius))
                .testTag("card_open_code_to_name"),
            shape = RoundedCornerShape(theme.cardRadius),
            colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor())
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
                        .background(theme.accentContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoFixHigh,
                        contentDescription = null,
                        tint = theme.accent,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "JSON Code to Name Converter",
                        color = theme.textPrimary,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(14f),
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Convert numeric-code JSON backups into readable name-based JSON backups with coverage analysis",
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

        // Quick Launch Card for Flag Information
        Card(
            onClick = { viewModel.selectToolTab(ActiveToolTab.FLAG_INFORMATION) },
            modifier = Modifier
                .fillMaxWidth()
                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                .testTag("card_open_flag_information"),
            shape = RoundedCornerShape(theme.cardRadius),
            colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor())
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
                        .background(theme.accentContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = theme.accent,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Flag Information",
                        color = theme.textPrimary,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(14f),
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Paste raw flag info, separate into editable cards, copy fields individually, or copy all",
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

        // Quick Launch Card for Flag Analysis
        Card(
            onClick = { viewModel.selectToolTab(ActiveToolTab.FLAG_ANALYSIS) },
            modifier = Modifier
                .fillMaxWidth()
                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                .testTag("card_open_flag_analysis"),
            shape = RoundedCornerShape(theme.cardRadius),
            colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor())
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
                        .background(theme.accentContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = theme.accent,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Flag Analysis",
                        color = theme.textPrimary,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(14f),
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Import iBackup/JSON, resolve numeric codes with database, toggle flags, and export",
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

        // Quick Launch Card for iBackup Converter
        Card(
            onClick = { viewModel.selectToolTab(ActiveToolTab.IBACKUP_CONVERTER) },
            modifier = Modifier
                .fillMaxWidth()
                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                .testTag("card_open_ibackup_converter"),
            shape = RoundedCornerShape(theme.cardRadius),
            colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor())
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
                        .background(theme.infoContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.SwapVert,
                        contentDescription = null,
                        tint = theme.infoColor,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "iBackup ↔ JSON Converter",
                        color = theme.textPrimary,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(14f),
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Convert Instagram iBackup to JSON or package JSON into .ibackup",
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

        // Quick Launch Card for Flag Transfer Manager
        Card(
            onClick = { viewModel.selectToolTab(ActiveToolTab.FLAG_TRANSFER_MANAGER) },
            modifier = Modifier
                .fillMaxWidth()
                .border(theme.cardBorderWidth, theme.accentBorder, RoundedCornerShape(theme.cardRadius))
                .testTag("card_open_flag_transfer"),
            shape = RoundedCornerShape(theme.cardRadius),
            colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor())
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
                        .background(theme.accentContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.DriveFileMove,
                        contentDescription = null,
                        tint = theme.accent,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Flag Transfer Manager",
                        color = theme.textPrimary,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(14f),
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Browse File A & B, select & edit individual flags or subflags, resolve conflicts, and export",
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

        // Quick Launch Card for Backup File Maker
        Card(
            onClick = { viewModel.selectToolTab(ActiveToolTab.BACKUP_FILE_MAKER) },
            modifier = Modifier
                .fillMaxWidth()
                .border(theme.cardBorderWidth, theme.accentBorder, RoundedCornerShape(theme.cardRadius))
                .testTag("card_open_backup_maker"),
            shape = RoundedCornerShape(theme.cardRadius),
            colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor())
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
                        .background(theme.accentContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Build,
                        contentDescription = null,
                        tint = theme.accent,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Backup File Maker",
                        color = theme.textPrimary,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(14f),
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Create MetaConfig backups from mapping or scratch; export as iBackup, Standard JSON, InstaAir, or HushGram",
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

        // Quick Launch Card for Mapping Comparator & Backup Updater Studio
        Card(
            onClick = { viewModel.selectToolTab(ActiveToolTab.MAPPING_COMPARATOR_BACKUP_UPDATER) },
            modifier = Modifier
                .fillMaxWidth()
                .border(theme.cardBorderWidth, theme.accentBorder, RoundedCornerShape(theme.cardRadius))
                .testTag("card_open_mapping_updater_studio"),
            shape = RoundedCornerShape(theme.cardRadius),
            colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor())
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
                        .background(theme.accentContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CompareArrows,
                        contentDescription = null,
                        tint = theme.accent,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Mapping Comparator & Backup Updater",
                        color = theme.textPrimary,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(14f),
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Automatically compare a new Instagram mapping with your active mapping, detect new flags and integrate selected entries into an existing backup safely.",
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
                onOpenMultiCategoryDialog = { showMultiCategoryDialog = true },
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
                        pendingSpecializedKind = kind
                        pendingSpecializedFormat = fmt
                        specializedExportSaveLauncher.launch("${kind.lowercase()}_export.${fmt.extension}")
                    } else if (kind.startsWith("SHARE_")) {
                        viewModel.shareText(content, "Share $kind Report")
                    } else {
                        viewModel.copyText(content, "$kind Report")
                    }
                },
                onResetSavedFilterPreferences = { viewModel.resetCompareFilterPreferences() },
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
                    flagTimelineResult = flagTimelineResult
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
                            pendingTextExportContent = content
                            pendingTextExportToast = "Saved ${fmt.label} changelog"
                            genericTextExportLauncher.launch(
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
                            pendingTextExportContent = bundled
                            pendingTextExportToast = "Exported ${records.size} changelogs (${fmt.label})"
                            genericTextExportLauncher.launch("MetaTools_Changelogs_Bundle.${fmt.extension}")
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
                            pendingTextExportContent = txt
                            pendingTextExportToast = "Saved validation report"
                            genericTextExportLauncher.launch("Mapping_Validation_Report.txt")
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
                            pendingTextExportContent = content
                            pendingTextExportToast = "Saved mapping version history"
                            genericTextExportLauncher.launch(if (asJson) "Mapping_History.json" else "Mapping_History.txt")
                        }
                    }
                )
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

        // Section: Other Utilities
        Text(
            text = "OTHER UTILITIES",
            color = theme.textTertiary,
            fontSize = theme.scaledSp(11f),
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp,
            modifier = Modifier.padding(top = 8.dp)
        )

        UtilityItem(
            title = "Manage Mapping Source",
            subtitle = "Switch between built-in Askxtylishh.json and imported custom JSON",
            icon = {
                Icon(
                    imageVector = Icons.Default.Layers,
                    contentDescription = null,
                    tint = theme.accent,
                    modifier = Modifier.size(20.dp)
                )
            },
            onClick = { viewModel.openSourceDialog() },
            testTag = "tool_manage_mapping"
        )

        UtilityItem(
            title = "Explore MetaConfig Flags",
            subtitle = "Access the comprehensive 66-category flag hierarchy",
            icon = {
                Icon(
                    painter = painterResource(id = R.drawable.ic_flags),
                    contentDescription = null,
                    tint = theme.accent,
                    modifier = Modifier.size(20.dp)
                )
            },
            onClick = { viewModel.selectTab(AppTab.FLAGS) },
            testTag = "tool_explore_flags"
        )

        UtilityItem(
            title = "MetaTools Settings",
            subtitle = "Configure search preferences and file management",
            icon = {
                Icon(
                    painter = painterResource(id = R.drawable.ic_settings),
                    contentDescription = null,
                    tint = theme.accent,
                    modifier = Modifier.size(20.dp)
                )
            },
            onClick = { viewModel.openSettings() },
            testTag = "tool_open_settings"
        )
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

