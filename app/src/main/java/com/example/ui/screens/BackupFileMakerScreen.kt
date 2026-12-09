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
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.MetaToolsSharedUtils
import com.example.data.theme.ThemeColorMath
import com.example.model.BackupMakerExportFormat
import com.example.model.BackupMakerMappingChoice
import com.example.model.BackupMakerSection
import com.example.model.MakerDashboardStats
import com.example.model.MakerDirectSubFlagMatch
import com.example.model.MakerFilterOption
import com.example.model.MakerSearchTarget
import com.example.model.MakerSortOrder
import com.example.model.MakerUniversalFlag
import com.example.model.MakerValueType
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import com.example.ui.components.BackupMakerExportSection
import com.example.ui.components.BackupMakerPreviewSection
import com.example.ui.components.BannerTone
import com.example.ui.components.MakerAddCustomFlagDialog
import com.example.ui.components.MakerBulkToolsDialog
import com.example.ui.components.MakerFlagEditDialog
import com.example.ui.components.MakerWorkspacesAndDraftsDialog
import com.example.ui.components.OperationProgressBanner
import com.example.ui.components.QuickTextExportModal
import com.example.ui.components.TransferFilenamePromptDialog
import com.example.ui.components.ValidationNoticeBanner
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.BackupFileMakerViewModel
import com.example.viewmodel.BackupMakerUiEvent
import com.example.viewmodel.MetaToolsViewModel
import kotlinx.coroutines.launch

@Composable
fun BackupFileMakerScreen(
    metaToolsViewModel: MetaToolsViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    makerViewModel: BackupFileMakerViewModel = viewModel()
) {
    BackHandler { onBack() }

    val theme = LocalMetaTheme.current
    val hasPhoto = !theme.activePhoto.internalFilePath.isNullOrBlank()
    val cardBg = theme.cardContainerColor()
    val cardShape = RoundedCornerShape(theme.cardRadius)
    val chipShape = RoundedCornerShape(theme.buttonRadius)
    val fieldColors = theme.outlinedFieldColors()
    val onInfo = remember(theme.infoColor) {
        Color(ThemeColorMath.ensureReadableForeground(0xFF0F172AL, theme.infoColor.toArgb().toLong(), 4.5f))
    }

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        makerViewModel.events.collect { ev ->
            when (ev) {
                is BackupMakerUiEvent.Toast -> Toast.makeText(context, ev.message, Toast.LENGTH_SHORT).show()
                is BackupMakerUiEvent.Share -> {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, ev.text)
                    }
                    context.startActivity(Intent.createChooser(intent, ev.title))
                }
            }
        }
    }

    val activeSection by makerViewModel.activeSection.collectAsStateWithLifecycle()
    val workspaceId by makerViewModel.workspaceId.collectAsStateWithLifecycle()
    val workspaceName by makerViewModel.workspaceName.collectAsStateWithLifecycle()
    val mappingChoice by makerViewModel.mappingChoice.collectAsStateWithLifecycle()
    val sourceLabel by makerViewModel.sourceLabel.collectAsStateWithLifecycle()
    val allFlags by makerViewModel.flags.collectAsStateWithLifecycle()
    val displayedFlags by makerViewModel.displayedFlags.collectAsStateWithLifecycle()
    val directSubFlagMatches by makerViewModel.directSubFlagMatches.collectAsStateWithLifecycle()
    val searchQuery by makerViewModel.searchQuery.collectAsStateWithLifecycle()
    val searchHistory by makerViewModel.searchHistory.collectAsStateWithLifecycle()
    val searchTarget by makerViewModel.searchTarget.collectAsStateWithLifecycle()
    val filterOption by makerViewModel.filterOption.collectAsStateWithLifecycle()
    val categoryFilter by makerViewModel.categoryFilter.collectAsStateWithLifecycle()
    val sortOrder by makerViewModel.sortOrder.collectAsStateWithLifecycle()
    val pageSize by makerViewModel.pageSize.collectAsStateWithLifecycle()
    val visibleLimit by makerViewModel.visibleLimit.collectAsStateWithLifecycle()
    val selectedFlagIds by makerViewModel.selectedFlagIds.collectAsStateWithLifecycle()
    val selectedSubFlagIdsByParent by makerViewModel.selectedSubFlagIdsByParent.collectAsStateWithLifecycle()
    val selectedCategories by makerViewModel.selectedCategories.collectAsStateWithLifecycle()
    val expandedFlagIds by makerViewModel.expandedFlagIds.collectAsStateWithLifecycle()
    val expandedCategoryNames by makerViewModel.expandedCategoryNames.collectAsStateWithLifecycle()
    val categoryPreviewLimits by makerViewModel.categoryPreviewLimits.collectAsStateWithLifecycle()
    val categoryFlagsByCat by makerViewModel.categoryFlagsByCat.collectAsStateWithLifecycle()
    val iBackupMeta by makerViewModel.iBackupMeta.collectAsStateWithLifecycle()
    val instaAirMeta by makerViewModel.instaAirMeta.collectAsStateWithLifecycle()
    val hushGramMeta by makerViewModel.hushGramMeta.collectAsStateWithLifecycle()
    val exportScope by makerViewModel.exportScope.collectAsStateWithLifecycle()
    val previewFormat by makerViewModel.previewFormat.collectAsStateWithLifecycle()
    val dashboardStats by makerViewModel.dashboardStats.collectAsStateWithLifecycle()
    val categoryStats by makerViewModel.categoryStats.collectAsStateWithLifecycle()
    val validationReportsByFormat by makerViewModel.validationReportsByFormat.collectAsStateWithLifecycle()
    val previewState by makerViewModel.previewState.collectAsStateWithLifecycle()
    val reportPreviewState by makerViewModel.reportPreviewState.collectAsStateWithLifecycle()
    val changeHistory by makerViewModel.changeHistory.collectAsStateWithLifecycle()
    val workspaces by makerViewModel.workspaces.collectAsStateWithLifecycle()
    val drafts by makerViewModel.drafts.collectAsStateWithLifecycle()
    val presets by makerViewModel.presets.collectAsStateWithLifecycle()
    val exportHistory by makerViewModel.exportHistory.collectAsStateWithLifecycle()
    val canUndo by makerViewModel.canUndo.collectAsStateWithLifecycle()
    val canRedo by makerViewModel.canRedo.collectAsStateWithLifecycle()
    val hasRecoverySession by makerViewModel.hasRecoverySession.collectAsStateWithLifecycle()
    val autoSaveEnabled by makerViewModel.autoSaveEnabled.collectAsStateWithLifecycle()
    val operationProgress by makerViewModel.operationProgress.collectAsStateWithLifecycle()

    val isBusy = operationProgress?.isActive == true

    var editingFlag by remember { mutableStateOf<MakerUniversalFlag?>(null) }
    var showAddCustomDialog by remember { mutableStateOf(false) }
    var showBulkToolsDialog by remember { mutableStateOf(false) }
    var showWorkspacesDialog by remember { mutableStateOf(false) }
    var promptExportFormat by remember { mutableStateOf<BackupMakerExportFormat?>(null) }
    var pendingSafExport by remember { mutableStateOf<Pair<BackupMakerExportFormat, String>?>(null) }
    var pendingMetadataImportFormat by remember { mutableStateOf<BackupMakerExportFormat?>(null) }
    var pendingTemplateImportMode by remember { mutableStateOf(false) }
    var pendingReportExportKind by remember { mutableStateOf<String?>(null) }
    var presetTitleInput by remember { mutableStateOf("") }

    // SAF Launchers
    val importMappingOrTemplateLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val name = MetaToolsSharedUtils.queryDisplayName(context, uri) ?: "imported.json"
            makerViewModel.importAdditionalMappingOrTemplateFromUri(uri, name, asCompatibleTemplate = pendingTemplateImportMode)
        }
    }

    val importMetadataTemplateLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        val fmt = pendingMetadataImportFormat
        if (uri != null && fmt != null) {
            val name = MetaToolsSharedUtils.queryDisplayName(context, uri) ?: "template.json"
            makerViewModel.importMetadataFromTemplateUri(uri, name, fmt)
        }
        pendingMetadataImportFormat = null
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri: Uri? ->
        val target = pendingSafExport
        if (uri != null && target != null) {
            makerViewModel.exportBackupToUri(uri, target.second, target.first, exportScope)
        }
        pendingSafExport = null
    }

    val exportReportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        val kind = pendingReportExportKind
        if (uri != null && kind != null) {
            makerViewModel.exportTextReportToUri(uri, kind)
        }
        pendingReportExportKind = null
    }

    val exportPresetsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) makerViewModel.exportPresetsToUri(uri)
    }

    val importPresetsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) makerViewModel.importPresetsFromUri(uri)
    }

    val pagedFlags = remember(displayedFlags, visibleLimit) { displayedFlags.take(visibleLimit) }
    val pagedDirectSubs = remember(directSubFlagMatches, visibleLimit) { directSubFlagMatches.take(visibleLimit) }

    val initialPos = remember { makerViewModel.getSectionScrollPosition(activeSection) }
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = initialPos.first,
        initialFirstVisibleItemScrollOffset = initialPos.second
    )
    var lastRestoredSection by remember { mutableStateOf(activeSection) }

    LaunchedEffect(activeSection) {
        if (lastRestoredSection != activeSection) {
            val saved = makerViewModel.getSectionScrollPosition(activeSection)
            lastRestoredSection = activeSection
            listState.scrollToItem(saved.first, saved.second)
        }
    }

    LaunchedEffect(activeSection, listState) {
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .distinctUntilChanged()
            .collect { (idx, off) ->
                if (lastRestoredSection == activeSection) {
                    makerViewModel.saveSectionScrollPosition(activeSection, idx, off)
                }
            }
    }

    // Automatic infinite scroll pagination before hitting bottom
    LaunchedEffect(listState, pagedFlags.size, displayedFlags.size) {
        snapshotFlow {
            val totalItems = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible to totalItems
        }.distinctUntilChanged().collect { (lastVisible, totalItems) ->
            if (pagedFlags.size < displayedFlags.size && totalItems > 0 && lastVisible >= totalItems - 6) {
                makerViewModel.loadMore()
            }
        }
    }

    val showScrollToTop by remember(activeSection) {
        derivedStateOf {
            (activeSection == BackupMakerSection.UNIVERSAL_FLAGS ||
                activeSection == BackupMakerSection.SUBFLAGS ||
                activeSection == BackupMakerSection.SELECTED_FLAGS ||
                activeSection == BackupMakerSection.CATEGORIES) &&
                listState.firstVisibleItemIndex >= 6
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (hasPhoto) Color.Transparent else theme.background)
            .testTag("backup_file_maker_screen")
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = theme.screenHorizontalPadding, vertical = theme.screenVerticalPadding),
            verticalArrangement = Arrangement.spacedBy(theme.sectionSpacing)
        ) {
            // Sticky Header Controls
            item(key = "maker_header") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            IconButton(onClick = onBack, modifier = Modifier.size(48.dp).testTag("btn_maker_back")) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Tools", tint = theme.textPrimary)
                            }
                            Column {
                                Text(
                                    text = "Backup File Maker",
                                    color = theme.textPrimary,
                                    fontFamily = theme.fontHeading,
                                    fontSize = theme.scaledSp(19f),
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = sourceLabel,
                                    color = theme.textSecondary,
                                    fontFamily = theme.fontBody,
                                    fontSize = theme.scaledSp(11.5f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(enabled = canUndo, onClick = { makerViewModel.undo() }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", tint = if (canUndo) theme.updatedColor else theme.textTertiary)
                            }
                            IconButton(enabled = canRedo, onClick = { makerViewModel.redo() }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo", tint = if (canRedo) theme.infoColor else theme.textTertiary)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(onClick = { showWorkspacesDialog = true }, shape = chipShape, modifier = Modifier.heightIn(min = 48.dp)) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, tint = theme.infoColor, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Workspaces ($workspaceName)", color = theme.infoColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                        }
                        OutlinedButton(onClick = { showAddCustomDialog = true }, shape = chipShape, modifier = Modifier.heightIn(min = 48.dp).testTag("btn_add_custom_flag")) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = theme.accent, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add Custom Flag", color = theme.accent, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                        }
                        OutlinedButton(onClick = { showBulkToolsDialog = true }, shape = chipShape, modifier = Modifier.heightIn(min = 48.dp)) {
                            Icon(Icons.Default.SelectAll, contentDescription = null, tint = theme.updatedColor, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Range & Bulk Tools", color = theme.updatedColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                        }
                    }
                }
            }

            // Active Operation Banner (Progress, Error/Retry, Cancelled)
            operationProgress?.let { prog ->
                item(key = "maker_progress") {
                    OperationProgressBanner(
                        state = prog,
                        onCancel = { makerViewModel.cancelActiveOperation() },
                        onDismiss = { makerViewModel.dismissOperationProgress() },
                        onRetry = { makerViewModel.retryLastFailedOperation() }
                    )
                }
            }

            // Session Recovery Banner
            if (hasRecoverySession) {
                item(key = "maker_recovery_banner") {
                    ValidationNoticeBanner(
                        title = "Saved Backup Workspace Available",
                        message = "Restore your previous unsaved edits & metadata from storage.",
                        tone = BannerTone.INFO,
                        actionLabel = "Restore Workspace",
                        onAction = { makerViewModel.restoreRecoverySession() },
                        onDismiss = { makerViewModel.dismissRecoverySession() }
                    )
                }
            }

            // Dynamic 6-Metric Dashboard Counters
            item(key = "maker_dashboard") {
                MakerDashboardCountersCard(stats = dashboardStats)
            }

            // 8-Section Navigation Strip (Single-Line Horizontally Scrollable)
            item(key = "maker_sections_strip") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BackupMakerSection.entries.forEach { sec ->
                        val selected = sec == activeSection
                        Box(
                            modifier = Modifier
                                .clip(chipShape)
                                .background(if (selected) theme.accentContainer else cardBg)
                                .border(1.dp, if (selected) theme.accent else theme.border, chipShape)
                                .clickable { makerViewModel.setSection(sec) }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("maker_tab_${sec.name}")
                        ) {
                            Text(
                                text = sec.title,
                                color = if (selected) theme.accent else theme.textSecondary,
                                fontFamily = theme.fontButton,
                                fontSize = theme.scaledSp(12f),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            when (activeSection) {
                BackupMakerSection.DETAILS -> {
                    item(key = "section_details") {
                        Column(verticalArrangement = Arrangement.spacedBy(theme.cardSpacing)) {
                            // 1. iBackup Metadata Card
                            Card(
                                modifier = Modifier.fillMaxWidth().border(theme.cardBorderWidth, theme.accentBorder, cardShape),
                                colors = CardDefaults.cardColors(containerColor = cardBg),
                                shape = cardShape
                            ) {
                                Column(modifier = Modifier.padding(theme.cardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("iBackup METADATA (.ibackup • manifest v2)", color = theme.accent, fontFamily = theme.fontCategoryHeader, fontSize = theme.scaledSp(11.5f), fontWeight = FontWeight.Bold)
                                        TextButton(onClick = {
                                            pendingMetadataImportFormat = BackupMakerExportFormat.IBACKUP
                                            importMetadataTemplateLauncher.launch(arrayOf("*/*"))
                                        }) {
                                            Text("Import .ibackup Meta", color = theme.infoColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(10.5f))
                                        }
                                    }
                                    OutlinedTextField(
                                        value = iBackupMeta.name,
                                        onValueChange = { makerViewModel.updateIBackupMeta(iBackupMeta.copy(name = it)) },
                                        label = { Text("Backup Name", fontFamily = theme.fontInput) },
                                        singleLine = true,
                                        colors = fieldColors,
                                        modifier = Modifier.fillMaxWidth().testTag("input_ibackup_name")
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = iBackupMeta.author,
                                            onValueChange = { makerViewModel.updateIBackupMeta(iBackupMeta.copy(author = it)) },
                                            label = { Text("Author Name", fontFamily = theme.fontInput) },
                                            singleLine = true,
                                            colors = fieldColors,
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = iBackupMeta.version,
                                            onValueChange = { makerViewModel.updateIBackupMeta(iBackupMeta.copy(version = it)) },
                                            label = { Text("Version", fontFamily = theme.fontInput) },
                                            singleLine = true,
                                            colors = fieldColors,
                                            modifier = Modifier.weight(0.55f)
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = iBackupMeta.authorId,
                                            onValueChange = { makerViewModel.updateIBackupMeta(iBackupMeta.copy(authorId = it)) },
                                            label = { Text("Author ID (Optional)", fontFamily = theme.fontInput) },
                                            singleLine = true,
                                            colors = fieldColors,
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = iBackupMeta.id.toString(),
                                            onValueChange = { v ->
                                                v.toLongOrNull()?.let { makerViewModel.updateIBackupMeta(iBackupMeta.copy(id = it)) }
                                            },
                                            label = { Text("Backup ID", fontFamily = theme.fontInput) },
                                            singleLine = true,
                                            colors = fieldColors,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    OutlinedTextField(
                                        value = iBackupMeta.changelog,
                                        onValueChange = { makerViewModel.updateIBackupMeta(iBackupMeta.copy(changelog = it)) },
                                        label = { Text("Changelog / Notes", fontFamily = theme.fontInput) },
                                        colors = fieldColors,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Text(
                                        text = "UUID: ${iBackupMeta.releaseId} • UTC: ${iBackupMeta.releaseDate}",
                                        color = theme.textTertiary,
                                        fontSize = theme.scaledSp(10f),
                                        fontFamily = theme.fontFlagCode
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = { makerViewModel.regenerateIBackupReleaseInfo() }, shape = chipShape, modifier = Modifier.weight(1f).heightIn(min = 42.dp)) {
                                            Icon(Icons.Default.Refresh, contentDescription = null, tint = theme.accent, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("New UUID & UTC", color = theme.accent, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                                        }
                                        OutlinedButton(onClick = { makerViewModel.saveMetadataPreset(presetTitleInput, BackupMakerExportFormat.IBACKUP) }, shape = chipShape, modifier = Modifier.weight(1f).heightIn(min = 42.dp)) {
                                            Text("Save as Preset", color = theme.infoColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                                        }
                                    }
                                }
                            }

                            // 2. Strictly Isolated InstaAir Metadata Card
                            Card(
                                modifier = Modifier.fillMaxWidth().border(theme.cardBorderWidth, theme.infoColor.copy(alpha = 0.55f), cardShape),
                                colors = CardDefaults.cardColors(containerColor = cardBg),
                                shape = cardShape
                            ) {
                                Column(modifier = Modifier.padding(theme.cardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("INSTAAIR METADATA (Strictly Isolated)", color = theme.infoColor, fontFamily = theme.fontCategoryHeader, fontSize = theme.scaledSp(11.5f), fontWeight = FontWeight.Bold)
                                        TextButton(onClick = {
                                            pendingMetadataImportFormat = BackupMakerExportFormat.INSTA_AIR
                                            importMetadataTemplateLauncher.launch(arrayOf("application/json", "*/*"))
                                        }) {
                                            Text("Import InstaAir Meta", color = theme.accent, fontFamily = theme.fontButton, fontSize = theme.scaledSp(10.5f))
                                        }
                                    }
                                    Text(
                                        text = "Genuine host & schema metadata required for InstaAir exports. Never auto-faked or shared with HushGram.",
                                        color = theme.textTertiary,
                                        fontFamily = theme.fontBody,
                                        fontSize = theme.scaledSp(10.5f)
                                    )
                                    OutlinedTextField(
                                        value = instaAirMeta.hostPackage,
                                        onValueChange = { makerViewModel.updateInstaAirMeta(instaAirMeta.copy(hostPackage = it)) },
                                        label = { Text("Host Package Name", fontFamily = theme.fontInput) },
                                        singleLine = true,
                                        colors = fieldColors,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = instaAirMeta.hostVersion,
                                            onValueChange = { makerViewModel.updateInstaAirMeta(instaAirMeta.copy(hostVersion = it)) },
                                            label = { Text("Host App Version (e.g. 429.0.0.51.114)", fontFamily = theme.fontInput) },
                                            singleLine = true,
                                            colors = fieldColors,
                                            modifier = Modifier.weight(1.2f).testTag("input_instaair_host_version")
                                        )
                                        OutlinedTextField(
                                            value = instaAirMeta.hostCodeText,
                                            onValueChange = { makerViewModel.updateInstaAirMeta(instaAirMeta.copy(hostCodeText = it)) },
                                            label = { Text("Host Build Code", fontFamily = theme.fontInput) },
                                            singleLine = true,
                                            colors = fieldColors,
                                            modifier = Modifier.weight(0.8f).testTag("input_instaair_host_code")
                                        )
                                    }
                                    OutlinedTextField(
                                        value = instaAirMeta.schemaSha256,
                                        onValueChange = { makerViewModel.updateInstaAirMeta(instaAirMeta.copy(schemaSha256 = it)) },
                                        label = { Text("Schema SHA-256 (64-char hex)", fontFamily = theme.fontInput) },
                                        singleLine = true,
                                        colors = fieldColors,
                                        modifier = Modifier.fillMaxWidth().testTag("input_instaair_sha256")
                                    )
                                    OutlinedTextField(
                                        value = instaAirMeta.schemaParametersText,
                                        onValueChange = { makerViewModel.updateInstaAirMeta(instaAirMeta.copy(schemaParametersText = it)) },
                                        label = { Text("Schema Parameters Count", fontFamily = theme.fontInput) },
                                        singleLine = true,
                                        colors = fieldColors,
                                        modifier = Modifier.fillMaxWidth().testTag("input_instaair_params")
                                    )
                                    OutlinedButton(onClick = { makerViewModel.saveMetadataPreset(presetTitleInput, BackupMakerExportFormat.INSTA_AIR) }, shape = chipShape, modifier = Modifier.fillMaxWidth().heightIn(min = 42.dp)) {
                                        Text("Save InstaAir Metadata Preset", color = theme.infoColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                                    }
                                }
                            }

                            // 3. Strictly Isolated HushGram Metadata Card
                            Card(
                                modifier = Modifier.fillMaxWidth().border(theme.cardBorderWidth, theme.updatedColor.copy(alpha = 0.55f), cardShape),
                                colors = CardDefaults.cardColors(containerColor = cardBg),
                                shape = cardShape
                            ) {
                                Column(modifier = Modifier.padding(theme.cardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("HUSHGRAM METADATA (Strictly Isolated)", color = theme.updatedColor, fontFamily = theme.fontCategoryHeader, fontSize = theme.scaledSp(11.5f), fontWeight = FontWeight.Bold)
                                        TextButton(onClick = {
                                            pendingMetadataImportFormat = BackupMakerExportFormat.HUSH_GRAM
                                            importMetadataTemplateLauncher.launch(arrayOf("application/json", "*/*"))
                                        }) {
                                            Text("Import HushGram Meta", color = theme.accent, fontFamily = theme.fontButton, fontSize = theme.scaledSp(10.5f))
                                        }
                                    }
                                    Text(
                                        text = "Independent HushGram-overrides container. Editing InstaAir never modifies HushGram.",
                                        color = theme.textTertiary,
                                        fontFamily = theme.fontBody,
                                        fontSize = theme.scaledSp(10.5f)
                                    )
                                    OutlinedTextField(
                                        value = hushGramMeta.hostPackage,
                                        onValueChange = { makerViewModel.updateHushGramMeta(hushGramMeta.copy(hostPackage = it)) },
                                        label = { Text("Host Package Name", fontFamily = theme.fontInput) },
                                        singleLine = true,
                                        colors = fieldColors,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = hushGramMeta.hostVersion,
                                            onValueChange = { makerViewModel.updateHushGramMeta(hushGramMeta.copy(hostVersion = it)) },
                                            label = { Text("Host App Version", fontFamily = theme.fontInput) },
                                            singleLine = true,
                                            colors = fieldColors,
                                            modifier = Modifier.weight(1.2f).testTag("input_hushgram_host_version")
                                        )
                                        OutlinedTextField(
                                            value = hushGramMeta.hostCodeText,
                                            onValueChange = { makerViewModel.updateHushGramMeta(hushGramMeta.copy(hostCodeText = it)) },
                                            label = { Text("Host Build Code", fontFamily = theme.fontInput) },
                                            singleLine = true,
                                            colors = fieldColors,
                                            modifier = Modifier.weight(0.8f).testTag("input_hushgram_host_code")
                                        )
                                    }
                                    OutlinedTextField(
                                        value = hushGramMeta.schemaSha256,
                                        onValueChange = { makerViewModel.updateHushGramMeta(hushGramMeta.copy(schemaSha256 = it)) },
                                        label = { Text("Schema SHA-256 (64-char hex)", fontFamily = theme.fontInput) },
                                        singleLine = true,
                                        colors = fieldColors,
                                        modifier = Modifier.fillMaxWidth().testTag("input_hushgram_sha256")
                                    )
                                    OutlinedTextField(
                                        value = hushGramMeta.schemaParametersText,
                                        onValueChange = { makerViewModel.updateHushGramMeta(hushGramMeta.copy(schemaParametersText = it)) },
                                        label = { Text("Schema Parameters Count", fontFamily = theme.fontInput) },
                                        singleLine = true,
                                        colors = fieldColors,
                                        modifier = Modifier.fillMaxWidth().testTag("input_hushgram_params")
                                    )
                                    OutlinedButton(onClick = { makerViewModel.saveMetadataPreset(presetTitleInput, BackupMakerExportFormat.HUSH_GRAM) }, shape = chipShape, modifier = Modifier.fillMaxWidth().heightIn(min = 42.dp)) {
                                        Text("Save HushGram Metadata Preset", color = theme.updatedColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                                    }
                                }
                            }

                            // 4. Saved Metadata Presets
                            Card(
                                modifier = Modifier.fillMaxWidth().border(theme.cardBorderWidth, theme.border, cardShape),
                                colors = CardDefaults.cardColors(containerColor = cardBg),
                                shape = cardShape
                            ) {
                                Column(modifier = Modifier.padding(theme.cardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("METADATA PRESETS (${presets.size})", color = theme.textPrimary, fontFamily = theme.fontCategoryHeader, fontSize = theme.scaledSp(12f), fontWeight = FontWeight.Bold)
                                    OutlinedTextField(
                                        value = presetTitleInput,
                                        onValueChange = { presetTitleInput = it },
                                        label = { Text("Preset name (used when saving above)", fontFamily = theme.fontInput) },
                                        singleLine = true,
                                        colors = fieldColors,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = { exportPresetsLauncher.launch("metatools_presets.json") }, shape = chipShape, modifier = Modifier.weight(1f).heightIn(min = 42.dp)) {
                                            Text("Export Presets", color = theme.infoColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                                        }
                                        OutlinedButton(onClick = { importPresetsLauncher.launch(arrayOf("application/json", "*/*")) }, shape = chipShape, modifier = Modifier.weight(1f).heightIn(min = 42.dp)) {
                                            Text("Import Presets", color = theme.accent, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                                        }
                                    }
                                    presets.forEach { preset ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(theme.inputBackground)
                                                .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                                                .padding(8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(preset.title, color = theme.textPrimary, fontFamily = theme.fontBody, fontSize = theme.scaledSp(12f), fontWeight = FontWeight.SemiBold)
                                                Text(preset.targetFormat.title, color = theme.textTertiary, fontFamily = theme.fontBody, fontSize = theme.scaledSp(10f))
                                            }
                                            TextButton(onClick = { makerViewModel.applyMetadataPreset(preset) }) {
                                                Text("Apply", color = theme.accent, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                                            }
                                            IconButton(onClick = { makerViewModel.deleteMetadataPreset(preset.id) }, modifier = Modifier.size(48.dp)) {
                                                Icon(Icons.Default.Delete, contentDescription = "Delete preset", tint = theme.errorColor, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                BackupMakerSection.MAPPING_SOURCE -> {
                    item(key = "section_mapping_source") {
                        Card(
                            modifier = Modifier.fillMaxWidth().border(theme.cardBorderWidth, theme.accentBorder, cardShape),
                            colors = CardDefaults.cardColors(containerColor = cardBg),
                            shape = cardShape
                        ) {
                            Column(modifier = Modifier.padding(theme.cardPadding), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("CHOOSE MAPPING OR BACKUP TEMPLATE SOURCE", color = theme.accent, fontFamily = theme.fontCategoryHeader, fontSize = theme.scaledSp(11.5f), fontWeight = FontWeight.Bold)
                                Text(
                                    text = "Current: ${mappingChoice.label} • $sourceLabel (${allFlags.size} universal flags)",
                                    color = theme.textSecondary,
                                    fontFamily = theme.fontBody,
                                    fontSize = theme.scaledSp(12f)
                                )
                                Button(
                                    onClick = {
                                        makerViewModel.createEmptyBackupWorkspace()
                                        makerViewModel.setSection(BackupMakerSection.UNIVERSAL_FLAGS)
                                    },
                                    enabled = !isBusy,
                                    colors = ButtonDefaults.buttonColors(containerColor = theme.infoColor, contentColor = onInfo, disabledContainerColor = theme.cardHover, disabledContentColor = theme.textTertiary),
                                    shape = chipShape,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_create_empty_backup")
                                ) {
                                    Text("Create Empty Backup (From Scratch)", fontFamily = theme.fontButton, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { makerViewModel.loadBuiltInMapping(silent = false) },
                                    enabled = !isBusy,
                                    shape = chipShape,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                ) {
                                    Text("Use Built-in Mapping (Askxtylishh.json)", color = theme.accent, fontFamily = theme.fontButton, fontWeight = FontWeight.SemiBold)
                                }
                                OutlinedButton(
                                    onClick = { makerViewModel.loadCustomActiveMapping() },
                                    enabled = !isBusy,
                                    shape = chipShape,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                ) {
                                    Text("Use Active Custom Mapping", color = theme.textPrimary, fontFamily = theme.fontButton, fontWeight = FontWeight.SemiBold)
                                }
                                OutlinedButton(
                                    onClick = {
                                        pendingTemplateImportMode = false
                                        importMappingOrTemplateLauncher.launch(arrayOf("application/json", "*/*"))
                                    },
                                    enabled = !isBusy,
                                    shape = chipShape,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Default.FileOpen, contentDescription = null, tint = theme.infoColor, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Import Another Mapping JSON File", color = theme.infoColor, fontFamily = theme.fontButton, fontWeight = FontWeight.SemiBold)
                                }
                                OutlinedButton(
                                    onClick = {
                                        pendingTemplateImportMode = true
                                        importMappingOrTemplateLauncher.launch(arrayOf("application/json", "*/*"))
                                    },
                                    enabled = !isBusy,
                                    shape = chipShape,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_import_compatible_template")
                                ) {
                                    Icon(Icons.Default.FileOpen, contentDescription = null, tint = theme.updatedColor, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Import Backup Template (.json / .ibackup / InstaAir / HushGram)", color = theme.updatedColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11.5f), fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }

                BackupMakerSection.CATEGORIES -> {
                    items(items = categoryStats, key = { "cat_${it.categoryName}" }) { stat ->
                        val isCatSelected = selectedCategories.contains(stat.categoryName)
                        val isCatExpanded = expandedCategoryNames.contains(stat.categoryName)
                        val catLimit = categoryPreviewLimits[stat.categoryName] ?: 10
                        val catFlagsAll = if (stat.categoryName == "See All Flags") allFlags else categoryFlagsByCat[stat.categoryName].orEmpty()

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(theme.cardBorderWidth, if (isCatSelected) theme.accent else theme.border, cardShape),
                            colors = CardDefaults.cardColors(containerColor = cardBg),
                            shape = cardShape
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            makerViewModel.setCategoryFilter(stat.categoryName)
                                            makerViewModel.setSection(BackupMakerSection.UNIVERSAL_FLAGS)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (stat.categoryName != "See All Flags") {
                                        Checkbox(
                                            checked = isCatSelected,
                                            onCheckedChange = { makerViewModel.toggleCategorySelection(stat.categoryName) },
                                            colors = theme.checkboxColors()
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${stat.categoryName} (${stat.universalCount} Flags)",
                                            color = if (stat.universalCount > 0) theme.textPrimary else theme.textTertiary,
                                            fontFamily = theme.fontCategoryHeader,
                                            fontSize = theme.scaledSp(13f),
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "${stat.subFlagCount} subflags • ${stat.enabledCount} enabled • ${stat.modifiedCount} modified",
                                            color = theme.textSecondary,
                                            fontFamily = theme.fontBody,
                                            fontSize = theme.scaledSp(10.5f)
                                        )
                                    }
                                    if (stat.universalCount > 0 && stat.categoryName != "See All Flags") {
                                        TextButton(
                                            onClick = { makerViewModel.setCategoryEnabled(stat.categoryName, enabled = true) },
                                            modifier = Modifier.testTag("btn_cat_enable_${stat.categoryName}")
                                        ) {
                                            Text("On", color = theme.accent, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                                        }
                                        TextButton(
                                            onClick = { makerViewModel.setCategoryEnabled(stat.categoryName, enabled = false) },
                                            modifier = Modifier.testTag("btn_cat_disable_${stat.categoryName}")
                                        ) {
                                            Text("Off", color = theme.updatedColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                                        }
                                        TextButton(onClick = { makerViewModel.selectCategoryFlags(stat.categoryName, includeSubFlags = false) }) {
                                            Text("Sel", color = theme.infoColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                                        }
                                    }
                                    if (stat.universalCount > 0) {
                                        IconButton(
                                            onClick = { makerViewModel.toggleCategoryExpanded(stat.categoryName) },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isCatExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                                contentDescription = if (isCatExpanded) "Collapse category preview" else "Expand category preview",
                                                tint = theme.infoColor
                                            )
                                        }
                                    }
                                }

                                if (isCatExpanded && stat.universalCount > 0) {
                                    HorizontalDivider(color = theme.divider)
                                    val previewSlice = remember(catFlagsAll, catLimit) { catFlagsAll.take(catLimit) }
                                    Column(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        previewSlice.forEach { flag ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(theme.inputBackground)
                                                    .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                                                    .clickable { editingFlag = flag }
                                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "#${flag.sequenceNumber} • ${flag.name}",
                                                        color = theme.textPrimary,
                                                        fontFamily = theme.fontFlagName,
                                                        fontSize = theme.scaledSp(11.5f),
                                                        fontWeight = FontWeight.Medium,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "Code ${flag.code} • ${flag.subFlags.size} subflags",
                                                        color = theme.textTertiary,
                                                        fontSize = theme.scaledSp(10f),
                                                        fontFamily = theme.fontFlagCode
                                                    )
                                                }
                                                Switch(
                                                    checked = flag.isEnabled,
                                                    onCheckedChange = { makerViewModel.toggleUniversalSwitch(flag.id) },
                                                    colors = theme.switchColors()
                                                )
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            if (catFlagsAll.size > previewSlice.size) {
                                                OutlinedButton(
                                                    onClick = { makerViewModel.loadMoreInCategory(stat.categoryName) },
                                                    shape = chipShape,
                                                    modifier = Modifier.weight(1f).heightIn(min = 42.dp)
                                                ) {
                                                    Text(
                                                        text = "Show more (${catFlagsAll.size - previewSlice.size})",
                                                        color = theme.infoColor,
                                                        fontFamily = theme.fontButton,
                                                        fontSize = theme.scaledSp(11f)
                                                    )
                                                }
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    makerViewModel.setCategoryFilter(stat.categoryName)
                                                    makerViewModel.setSection(BackupMakerSection.UNIVERSAL_FLAGS)
                                                },
                                                shape = chipShape,
                                                modifier = Modifier.weight(1f).heightIn(min = 42.dp)
                                            ) {
                                                Text("Open All", color = theme.accent, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                BackupMakerSection.UNIVERSAL_FLAGS,
                BackupMakerSection.SUBFLAGS,
                BackupMakerSection.SELECTED_FLAGS -> {
                    item(key = "flags_filter_bar") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { makerViewModel.updateSearchQuery(it) },
                                placeholder = {
                                    Text(
                                        text = "Search code, name, subflag, value, or #number...",
                                        color = theme.textTertiary,
                                        fontFamily = theme.fontInput,
                                        fontSize = theme.scaledSp(12f)
                                    )
                                },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = theme.accent) },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(
                                            onClick = {
                                                makerViewModel.commitSearchToHistory()
                                                makerViewModel.updateSearchQuery("")
                                            },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(Icons.Default.Close, contentDescription = "Clear", tint = theme.textSecondary)
                                        }
                                    }
                                },
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { makerViewModel.commitSearchToHistory() }),
                                singleLine = true,
                                shape = RoundedCornerShape(theme.searchRadius),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth().testTag("search_maker_flags_input")
                            )

                            if (searchHistory.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Recent:", color = theme.textTertiary, fontFamily = theme.fontBody, fontSize = theme.scaledSp(10f))
                                    searchHistory.forEach { term ->
                                        MakerPill(
                                            label = term,
                                            selected = searchQuery.equals(term, ignoreCase = true),
                                            accent = theme.accent
                                        ) { makerViewModel.updateSearchQuery(term) }
                                    }
                                    TextButton(
                                        onClick = { makerViewModel.clearSearchHistory() },
                                        modifier = Modifier.heightIn(min = 36.dp).testTag("btn_maker_clear_search_history")
                                    ) {
                                        Text("Clear", color = theme.errorColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(10f))
                                    }
                                }
                            }

                            // Search Target Chips
                            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                MakerSearchTarget.entries.forEach { target ->
                                    MakerPill(
                                        label = "Target: ${target.label}",
                                        selected = searchTarget == target,
                                        accent = theme.infoColor
                                    ) { makerViewModel.setSearchTarget(target) }
                                }
                            }

                            // Status Filter Chips
                            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                MakerFilterOption.entries.forEach { opt ->
                                    MakerPill(
                                        label = opt.label,
                                        selected = filterOption == opt,
                                        accent = theme.accent
                                    ) { makerViewModel.setFilterOption(opt) }
                                }
                            }

                            // Sort + Page Size + Category Chips
                            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                MakerSortOrder.entries.forEach { ord ->
                                    MakerPill(
                                        label = "Sort: ${ord.label}",
                                        selected = sortOrder == ord,
                                        accent = theme.updatedColor
                                    ) { makerViewModel.setSortOrder(ord) }
                                }
                                listOf(50, 100).forEach { ps ->
                                    MakerPill(
                                        label = "Page $ps",
                                        selected = pageSize == ps,
                                        accent = theme.infoColor
                                    ) { makerViewModel.setPageSize(ps) }
                                }
                            }

                            if (categoryFilter != "See All Flags") {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Category: $categoryFilter", color = theme.accent, fontFamily = theme.fontCategoryHeader, fontSize = theme.scaledSp(11.5f), fontWeight = FontWeight.Bold)
                                    TextButton(onClick = { makerViewModel.setCategoryFilter("See All Flags") }) {
                                        Text("Reset", color = theme.textSecondary, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                                    }
                                    TextButton(onClick = { makerViewModel.selectCategoryFlags(categoryFilter) }) {
                                        Text("Select Category", color = theme.infoColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                                    }
                                }
                            }

                            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(onClick = { makerViewModel.selectAllUniversalFlags() }, shape = chipShape, modifier = Modifier.heightIn(min = 44.dp)) {
                                    Text("Select All (${allFlags.size})", color = theme.textPrimary, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                                }
                                OutlinedButton(onClick = { makerViewModel.deselectAllUniversalFlags() }, shape = chipShape, modifier = Modifier.heightIn(min = 44.dp)) {
                                    Text("Deselect All", color = theme.textSecondary, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                                }
                                OutlinedButton(onClick = { makerViewModel.invertSelection() }, shape = chipShape, modifier = Modifier.heightIn(min = 44.dp)) {
                                    Text("Invert", color = theme.infoColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                                }
                                OutlinedButton(onClick = { makerViewModel.bulkSetSelectedUniversalSwitch(true) }, shape = chipShape, modifier = Modifier.heightIn(min = 44.dp)) {
                                    Text("Enable Sel (${selectedFlagIds.size})", color = theme.accent, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                                }
                                OutlinedButton(onClick = { makerViewModel.bulkSetSelectedUniversalSwitch(false) }, shape = chipShape, modifier = Modifier.heightIn(min = 44.dp)) {
                                    Text("Disable Sel", color = theme.updatedColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                                }
                                if (activeSection == BackupMakerSection.SUBFLAGS) {
                                    OutlinedButton(
                                        onClick = {
                                            makerViewModel.expandFlagsByIds(pagedFlags.take(10).map { it.id })
                                        },
                                        shape = chipShape,
                                        modifier = Modifier.heightIn(min = 44.dp)
                                    ) {
                                        Text("Expand First 10", color = theme.infoColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                                    }
                                    OutlinedButton(
                                        onClick = { makerViewModel.collapseAllFlags() },
                                        shape = chipShape,
                                        modifier = Modifier.heightIn(min = 44.dp)
                                    ) {
                                        Text("Collapse All", color = theme.textSecondary, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                                    }
                                }
                            }
                        }
                    }

                    if (pagedFlags.isEmpty() && pagedDirectSubs.isEmpty()) {
                        item(key = "maker_empty_flags") {
                            Card(
                                modifier = Modifier.fillMaxWidth().border(theme.cardBorderWidth, theme.border, cardShape),
                                colors = CardDefaults.cardColors(containerColor = cardBg),
                                shape = cardShape
                            ) {
                                Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = if (activeSection == BackupMakerSection.SELECTED_FLAGS) "No Flags Selected Yet" else "No Matching Flags",
                                        color = theme.textPrimary,
                                        fontFamily = theme.fontHeading,
                                        fontSize = theme.scaledSp(14f),
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (activeSection == BackupMakerSection.SELECTED_FLAGS) {
                                            "Select flags in the Universal Flags section or add a custom flag."
                                        } else {
                                            "Adjust your search filter or import/load a mapping source."
                                        },
                                        color = theme.textSecondary,
                                        fontFamily = theme.fontBody,
                                        fontSize = theme.scaledSp(12f)
                                    )
                                }
                            }
                        }
                    } else {
                        if (pagedDirectSubs.isNotEmpty() && activeSection != BackupMakerSection.SELECTED_FLAGS) {
                            item(key = "maker_direct_sub_header") {
                                Text(
                                    text = "MATCHING SUB-FLAGS (${directSubFlagMatches.size})",
                                    color = theme.infoColor,
                                    fontFamily = theme.fontCategoryHeader,
                                    fontSize = theme.scaledSp(11f),
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 2.dp)
                                )
                            }
                            items(
                                items = pagedDirectSubs,
                                key = { m -> "dsub_${m.parentFlagId}_${m.subFlag.id}" }
                            ) { match ->
                                val parentFlag = remember(allFlags, match.parentFlagId) {
                                    allFlags.firstOrNull { it.id == match.parentFlagId }
                                }
                                val isSubSelected = selectedSubFlagIdsByParent[match.parentFlagId]?.contains(match.subFlag.id) == true
                                MakerDirectSubFlagCard(
                                    match = match,
                                    highlightQuery = searchQuery,
                                    isSelected = isSubSelected,
                                    onToggleSelect = { makerViewModel.toggleSelectSubFlag(match.parentFlagId, match.subFlag.id) },
                                    onToggleBooleanOrIncluded = { makerViewModel.toggleSingleSubFlagBoolean(match.parentFlagId, match.subFlag.id) },
                                    onEditParent = { if (parentFlag != null) editingFlag = parentFlag },
                                    onCopySubCode = {
                                        val codeTxt = match.subFlag.code.ifBlank { match.subFlag.name }
                                        clipboard.setText(AnnotatedString(codeTxt))
                                        Toast.makeText(context, "Copied subflag code: $codeTxt", Toast.LENGTH_SHORT).show()
                                    },
                                    onCopySubName = {
                                        clipboard.setText(AnnotatedString(match.subFlag.name))
                                        Toast.makeText(context, "Copied subflag name: ${match.subFlag.name}", Toast.LENGTH_SHORT).show()
                                    }
                                )
                            }
                        }

                        if (pagedFlags.isNotEmpty()) {
                            items(items = pagedFlags, key = { it.id }) { flag ->
                                val isSelected = selectedFlagIds.contains(flag.id)
                                val isExpanded = expandedFlagIds.contains(flag.id)
                                MakerUniversalFlagCard(
                                    flag = flag,
                                    highlightQuery = searchQuery,
                                    isSelected = isSelected,
                                    isExpanded = isExpanded,
                                    selectedSubIds = selectedSubFlagIdsByParent[flag.id] ?: emptySet(),
                                    onToggleSelect = { makerViewModel.toggleSelectFlag(flag.id) },
                                    onToggleExpand = { makerViewModel.toggleFlagExpanded(flag.id) },
                                    onToggleUniversalSwitch = { makerViewModel.toggleUniversalSwitch(flag.id) },
                                    onEdit = { editingFlag = flag },
                                    onToggleFavorite = { makerViewModel.toggleFavoriteFlag(flag.id) },
                                    onDuplicate = { makerViewModel.duplicateFlagEntry(flag) },
                                    onRestoreOriginal = { makerViewModel.restoreSingleFlagOriginal(flag.id) },
                                    onDelete = { makerViewModel.removeUniversalFlag(flag.id) },
                                    onToggleSubSelect = { subId -> makerViewModel.toggleSelectSubFlag(flag.id, subId) },
                                    onToggleSubBoolean = { subId -> makerViewModel.toggleSingleSubFlagBoolean(flag.id, subId) },
                                    onSetAllSubs = { newVal -> makerViewModel.setAllSubFlagsInParent(flag.id, newVal) },
                                    onCopyText = { label, text ->
                                        clipboard.setText(AnnotatedString(text))
                                        Toast.makeText(context, "Copied $label: $text", Toast.LENGTH_SHORT).show()
                                    }
                                )
                            }
                        }

                        val remainingUniversal = (displayedFlags.size - pagedFlags.size).coerceAtLeast(0)
                        val remainingDirectSubs = (directSubFlagMatches.size - pagedDirectSubs.size).coerceAtLeast(0)
                        if (remainingUniversal > 0 || remainingDirectSubs > 0) {
                            item(key = "maker_load_more") {
                                val rem = maxOf(remainingUniversal, remainingDirectSubs)
                                Button(
                                    onClick = { makerViewModel.loadMore() },
                                    colors = ButtonDefaults.buttonColors(containerColor = cardBg, contentColor = theme.accent),
                                    shape = chipShape,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .border(1.dp, theme.accent, chipShape)
                                        .testTag("btn_maker_load_more")
                                ) {
                                    Text("Load More ($rem remaining)", fontFamily = theme.fontButton, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                BackupMakerSection.PREVIEW -> {
                    item(key = "section_preview") {
                        val report = validationReportsByFormat[previewFormat]
                            ?: com.example.model.MakerValidationReport(format = previewFormat, isValid = false)
                        BackupMakerPreviewSection(
                            selectedFormat = previewFormat,
                            selectedScope = exportScope,
                            validationReport = report,
                            previewText = previewState.text,
                            isPreviewGenerating = previewState.isGenerating,
                            previewError = previewState.error,
                            isBusy = isBusy,
                            onSelectFormat = { makerViewModel.setPreviewFormat(it) },
                            onSelectScope = { makerViewModel.setExportScope(it) },
                            onCopyPreview = {
                                makerViewModel.copyPreviewToClipboard { full ->
                                    clipboard.setText(AnnotatedString(full))
                                    Toast.makeText(context, "Copied ${previewFormat.badge} preview", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onSharePreview = { makerViewModel.shareCurrentBackupPreview() },
                            onTriggerExport = { fmt -> promptExportFormat = fmt },
                            onOpenDetailsSection = { makerViewModel.setSection(BackupMakerSection.DETAILS) }
                        )
                    }
                }

                BackupMakerSection.EXPORT -> {
                    item(key = "section_export") {
                        BackupMakerExportSection(
                            selectedScope = exportScope,
                            validationReportsByFormat = validationReportsByFormat,
                            exportHistory = exportHistory,
                            isBusy = isBusy,
                            onSelectScope = { makerViewModel.setExportScope(it) },
                            onExportFormat = { fmt -> promptExportFormat = fmt },
                            onPreviewFormat = { fmt ->
                                makerViewModel.setPreviewFormat(fmt)
                                makerViewModel.setSection(BackupMakerSection.PREVIEW)
                            },
                            onOpenDetailsSection = { makerViewModel.setSection(BackupMakerSection.DETAILS) },
                            onPreviewReport = { kind -> makerViewModel.openReportPreview(kind) },
                            onExportReport = { kind ->
                                pendingReportExportKind = kind
                                exportReportLauncher.launch("metatools_${kind}_report.json")
                            },
                            onRestoreExportHistory = { entry -> makerViewModel.restoreFromExportHistory(entry) }
                        )
                    }
                }
            }
        }

        // Floating Scroll-to-Beginning Button
        AnimatedVisibility(
            visible = showScrollToTop,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp)
        ) {
            Surface(
                onClick = { coroutineScope.launch { listState.animateScrollToItem(4) } },
                color = theme.accent,
                contentColor = theme.onAccent,
                shape = RoundedCornerShape(24.dp),
                shadowElevation = 6.dp,
                modifier = Modifier.heightIn(min = 48.dp).testTag("btn_maker_to_beginning")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.ArrowUpward, contentDescription = "Jump to first flag", modifier = Modifier.size(16.dp))
                    Text("↑ To Beginning", fontFamily = theme.fontButton, fontSize = theme.scaledSp(12f), fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // Individual Flag & Subflag Editor
    editingFlag?.let { target ->
        val flagHistory = changeHistory.filter { it.flagId == target.id }
        MakerFlagEditDialog(
            flag = target,
            changeHistory = flagHistory,
            iBackupMeta = iBackupMeta,
            instaAirMeta = instaAirMeta,
            hushGramMeta = hushGramMeta,
            onDismiss = { editingFlag = null },
            onSaveChanges = { updated -> makerViewModel.saveEditedFlag(updated) },
            onRestoreOriginal = { makerViewModel.restoreSingleFlagOriginal(target.id) }
        )
    }

    if (showAddCustomDialog) {
        MakerAddCustomFlagDialog(
            onDismiss = { showAddCustomDialog = false },
            onAddFlag = { c, n, cat, en, subs -> makerViewModel.addCustomUniversalFlag(c, n, cat, en, subs) }
        )
    }

    if (showBulkToolsDialog) {
        MakerBulkToolsDialog(
            selectedCount = selectedFlagIds.size,
            activeCategoryFilter = categoryFilter,
            onSelectRange = { f, t, catFilter, replace -> makerViewModel.selectByNumberRange(f, t, catFilter, replace) },
            onBulkSetUniversalEnabled = { en -> makerViewModel.bulkSetSelectedUniversalSwitch(en) },
            onBulkSetSubFlagValue = { v -> makerViewModel.bulkSetSelectedSubFlagValue(v) },
            onFindAndReplace = { find, rep, sel, names, codes, vals, subs ->
                makerViewModel.applyBulkFindAndReplace(find, rep, sel, names, codes, vals, subs)
            },
            onRestoreAllModified = { makerViewModel.restoreAllModifiedToOriginal() },
            onDismiss = { showBulkToolsDialog = false }
        )
    }

    if (showWorkspacesDialog) {
        MakerWorkspacesAndDraftsDialog(
            activeWorkspaceId = workspaceId,
            activeWorkspaceName = workspaceName,
            workspaces = workspaces,
            drafts = drafts,
            autoSaveEnabled = autoSaveEnabled,
            onToggleAutoSave = { makerViewModel.setAutoSaveEnabled(it) },
            onManualSave = { makerViewModel.manualSaveWorkspace() },
            onCreateWorkspace = { makerViewModel.createNewWorkspace(it) },
            onSwitchWorkspace = { makerViewModel.switchWorkspace(it) },
            onDeleteWorkspace = { makerViewModel.deleteWorkspace(it) },
            onSaveDraft = { makerViewModel.saveDraft(it) },
            onRestoreDraft = { makerViewModel.restoreDraft(it) },
            onDeleteDraft = { makerViewModel.deleteDraft(it) },
            onDismiss = { showWorkspacesDialog = false }
        )
    }

    promptExportFormat?.let { fmt ->
        TransferFilenamePromptDialog(
            title = "Save ${fmt.title}",
            initialFileName = fmt.defaultFileName,
            onConfirmFileName = { chosen ->
                val clean = if (chosen.endsWith(fmt.extension, ignoreCase = true)) chosen else chosen + fmt.extension
                promptExportFormat = null
                pendingSafExport = fmt to clean
                exportBackupLauncher.launch(clean)
            },
            onDismiss = { promptExportFormat = null }
        )
    }

    reportPreviewState?.let { rep ->
        val txt = if (rep.isLoading) "Generating report in background..." else rep.content
        QuickTextExportModal(
            title = rep.title,
            content = txt,
            onCopy = {
                clipboard.setText(AnnotatedString(txt))
                Toast.makeText(context, "Copied report", Toast.LENGTH_SHORT).show()
            },
            onShare = {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, txt)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Share Report"))
            },
            onSaveToDevice = {
                val kind = rep.kind
                makerViewModel.dismissReportPreview()
                pendingReportExportKind = kind
                exportReportLauncher.launch("metatools_${kind}_report.json")
            },
            onDismiss = { makerViewModel.dismissReportPreview() }
        )
    }
}

@Composable
private fun MakerDashboardCountersCard(stats: MakerDashboardStats) {
    val theme = LocalMetaTheme.current
    val cardShape = RoundedCornerShape(theme.cardRadius)
    Card(
        modifier = Modifier.fillMaxWidth().border(theme.cardBorderWidth, theme.border, cardShape),
        colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
        shape = cardShape
    ) {
        Column(modifier = Modifier.padding(theme.cardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatChip("Universal", stats.totalUniversalFlags.toString(), theme.textPrimary, Modifier.weight(1f))
                StatChip("Subflags", stats.totalSubFlags.toString(), theme.infoColor, Modifier.weight(1f))
                StatChip("Enabled", stats.enabledFlags.toString(), theme.accent, Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatChip("Disabled", stats.disabledFlags.toString(), theme.textSecondary, Modifier.weight(1f))
                StatChip("Modified", stats.modifiedFlags.toString(), theme.updatedColor, Modifier.weight(1f))
                StatChip("Selected", stats.selectedFlags.toString(), theme.infoColor, Modifier.weight(1f))
            }
            if (stats.unknownFlags > 0 || stats.qeOverridesCount > 0 || stats.duplicateCount > 0 || stats.estimatedExportBytes > 0L) {
                val estText = MetaToolsSharedUtils.formatBytes(stats.estimatedExportBytes)
                Text(
                    text = "Unknown: ${stats.unknownFlags} • Dups: ${stats.duplicateCount} (${stats.duplicateSubFlagsCount} sub) • _qe_: ${stats.qeOverridesCount} • Est Size: $estText",
                    color = theme.textTertiary,
                    fontFamily = theme.fontBody,
                    fontSize = theme.scaledSp(10.5f)
                )
            }
        }
    }
}

@Composable
private fun StatChip(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    val theme = LocalMetaTheme.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(theme.inputBackground)
            .border(1.dp, theme.border, RoundedCornerShape(8.dp))
            .padding(vertical = 6.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, color = color, fontFamily = theme.fontHeading, fontSize = theme.scaledSp(14f), fontWeight = FontWeight.Bold)
        Text(label, color = theme.textTertiary, fontFamily = theme.fontBody, fontSize = theme.scaledSp(10f))
    }
}

private fun highlightMatchText(
    text: String,
    query: String,
    highlightColor: Color,
    highlightTextColor: Color
): AnnotatedString {
    val q = query.trim()
    if (q.isEmpty()) return AnnotatedString(text)
    val start = text.indexOf(q, ignoreCase = true)
    if (start < 0) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text.substring(0, start))
        withStyle(SpanStyle(color = highlightTextColor, background = highlightColor, fontWeight = FontWeight.Bold)) {
            append(text.substring(start, start + q.length))
        }
        append(text.substring(start + q.length))
    }
}

@Composable
private fun MakerDirectSubFlagCard(
    match: MakerDirectSubFlagMatch,
    highlightQuery: String,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onToggleBooleanOrIncluded: () -> Unit,
    onEditParent: () -> Unit,
    onCopySubCode: () -> Unit,
    onCopySubName: () -> Unit
) {
    val theme = LocalMetaTheme.current
    val onInfo = remember(theme.infoColor) {
        Color(ThemeColorMath.ensureReadableForeground(0xFF0F172AL, theme.infoColor.toArgb().toLong(), 4.5f))
    }
    val cardShape = RoundedCornerShape(theme.cardRadius)
    val chipShape = RoundedCornerShape(theme.buttonRadius)
    val sub = match.subFlag
    val borderColor = when {
        isSelected -> theme.infoColor
        sub.isModified -> theme.updatedColor
        sub.valueType == MakerValueType.BOOLEAN && sub.value.equals("true", true) -> theme.accentBorder
        else -> theme.border
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(theme.cardBorderWidth, borderColor, cardShape)
            .testTag("maker_direct_subflag_card_${match.parentSequenceNumber}_${sub.code}"),
        colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
        shape = cardShape
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onToggleSelect() },
                    colors = theme.checkboxColors()
                )
                Column(modifier = Modifier.weight(1f).clickable { onEditParent() }) {
                    Text(
                        text = remember(sub.name, highlightQuery, theme.accent, theme.onAccent) {
                            highlightMatchText(sub.name, highlightQuery, theme.accent, theme.onAccent)
                        },
                        color = theme.textPrimary,
                        fontFamily = theme.fontFlagName,
                        fontSize = theme.scaledSp(13f),
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (sub.code.isNotBlank()) {
                            Text(
                                text = remember(sub.code, highlightQuery, theme.infoColor, onInfo) {
                                    highlightMatchText("Sub ${sub.code}", highlightQuery, theme.infoColor, onInfo)
                                },
                                color = theme.infoColor,
                                fontSize = theme.scaledSp(10.5f),
                                fontFamily = theme.fontFlagCode
                            )
                        }
                        Text(
                            text = "${sub.valueType.label}: ${sub.value.ifEmpty { "<empty>" }}",
                            color = theme.accent,
                            fontSize = theme.scaledSp(10.5f),
                            fontFamily = theme.fontFlagCode
                        )
                        if (!sub.isIncluded) {
                            Text("Excluded", color = theme.errorColor, fontFamily = theme.fontBody, fontSize = theme.scaledSp(10f), fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Switch(
                    checked = if (sub.valueType == MakerValueType.BOOLEAN) sub.value.equals("true", ignoreCase = true) else sub.isIncluded,
                    onCheckedChange = { onToggleBooleanOrIncluded() },
                    colors = theme.switchColors(),
                    modifier = Modifier.testTag("switch_direct_subflag_${sub.code}")
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(onClick = onEditParent, shape = chipShape, modifier = Modifier.heightIn(min = 42.dp)) {
                    Icon(Icons.Default.Edit, contentDescription = null, tint = theme.accent, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Edit Value", color = theme.accent, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                }
                if (sub.code.isNotBlank()) {
                    OutlinedButton(onClick = onCopySubCode, shape = chipShape, modifier = Modifier.heightIn(min = 42.dp)) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, tint = theme.infoColor, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Copy Code", color = theme.infoColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                    }
                }
                OutlinedButton(onClick = onCopySubName, shape = chipShape, modifier = Modifier.heightIn(min = 42.dp)) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, tint = theme.textSecondary, modifier = Modifier.size(13.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("Copy Name", color = theme.textSecondary, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                }
            }
        }
    }
}

@Composable
private fun MakerUniversalFlagCard(
    flag: MakerUniversalFlag,
    highlightQuery: String = "",
    isSelected: Boolean,
    isExpanded: Boolean,
    selectedSubIds: Set<String>,
    onToggleSelect: () -> Unit,
    onToggleExpand: () -> Unit,
    onToggleUniversalSwitch: () -> Unit,
    onEdit: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDuplicate: () -> Unit,
    onRestoreOriginal: () -> Unit,
    onDelete: () -> Unit,
    onToggleSubSelect: (String) -> Unit,
    onToggleSubBoolean: (String) -> Unit,
    onSetAllSubs: (String) -> Unit,
    onCopyText: (label: String, text: String) -> Unit = { _, _ -> }
) {
    val theme = LocalMetaTheme.current
    val onInfo = remember(theme.infoColor) {
        Color(ThemeColorMath.ensureReadableForeground(0xFF0F172AL, theme.infoColor.toArgb().toLong(), 4.5f))
    }
    val cardShape = RoundedCornerShape(theme.cardRadius)
    val chipShape = RoundedCornerShape(theme.buttonRadius)
    val borderColor = when {
        isSelected -> theme.infoColor
        flag.isModified -> theme.updatedColor
        flag.isEnabled -> theme.accentBorder
        else -> theme.border
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(theme.cardBorderWidth, borderColor, cardShape)
            .testTag("maker_flag_card_${flag.sequenceNumber}"),
        colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
        shape = cardShape
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onToggleSelect() },
                    colors = theme.checkboxColors()
                )
                Column(modifier = Modifier.weight(1f).clickable { onToggleExpand() }) {
                    Text(
                        text = remember(flag.sequenceNumber, flag.name, highlightQuery, theme.accent, theme.onAccent) {
                            highlightMatchText("#${flag.sequenceNumber} • ${flag.name}", highlightQuery, theme.accent, theme.onAccent)
                        },
                        color = theme.textPrimary,
                        fontFamily = theme.fontFlagName,
                        fontSize = theme.scaledSp(13f),
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (flag.code.isNotBlank()) {
                            Text(
                                text = remember(flag.code, highlightQuery, theme.infoColor, onInfo) {
                                    highlightMatchText("Code ${flag.code}", highlightQuery, theme.infoColor, onInfo)
                                },
                                color = theme.infoColor,
                                fontSize = theme.scaledSp(10.5f),
                                fontFamily = theme.fontFlagCode
                            )
                        }
                        Text(flag.category, color = theme.accent, fontFamily = theme.fontBody, fontSize = theme.scaledSp(10.5f))
                        Text("${flag.subFlags.size} subs", color = theme.textSecondary, fontFamily = theme.fontBody, fontSize = theme.scaledSp(10.5f))
                        if (flag.isUnknown) Text("Unknown", color = theme.updatedColor, fontFamily = theme.fontBody, fontSize = theme.scaledSp(10.5f))
                    }
                }
                IconButton(onClick = onToggleFavorite, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = if (flag.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = "Favorite",
                        tint = if (flag.isFavorite) theme.updatedColor else theme.textTertiary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Switch(
                    checked = flag.isEnabled,
                    onCheckedChange = { onToggleUniversalSwitch() },
                    colors = theme.switchColors(),
                    modifier = Modifier.testTag("switch_universal_${flag.sequenceNumber}")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(onClick = onEdit, shape = chipShape, modifier = Modifier.heightIn(min = 42.dp).testTag("btn_edit_maker_flag_${flag.sequenceNumber}")) {
                    Icon(Icons.Default.Edit, contentDescription = null, tint = theme.accent, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Edit", color = theme.accent, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                }
                OutlinedButton(onClick = onToggleExpand, shape = chipShape, modifier = Modifier.heightIn(min = 42.dp)) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = theme.infoColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(if (isExpanded) "Hide Subs" else "Subflags (${flag.subFlags.size})", color = theme.infoColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                }
                if (flag.code.isNotBlank()) {
                    OutlinedButton(onClick = { onCopyText("Universal Code", flag.code) }, shape = chipShape, modifier = Modifier.heightIn(min = 42.dp)) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, tint = theme.infoColor, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Copy Code", color = theme.infoColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                    }
                }
                OutlinedButton(onClick = { onCopyText("Universal Name", flag.name) }, shape = chipShape, modifier = Modifier.heightIn(min = 42.dp)) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, tint = theme.textSecondary, modifier = Modifier.size(13.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("Copy Name", color = theme.textSecondary, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                }
                OutlinedButton(onClick = onDuplicate, shape = chipShape, modifier = Modifier.heightIn(min = 42.dp)) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, tint = theme.textSecondary, modifier = Modifier.size(13.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("Duplicate", color = theme.textSecondary, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                }
                if (flag.isModified) {
                    OutlinedButton(onClick = onRestoreOriginal, shape = chipShape, modifier = Modifier.heightIn(min = 42.dp)) {
                        Icon(Icons.Default.Restore, contentDescription = null, tint = theme.updatedColor, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Reset", color = theme.updatedColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                    }
                }
                OutlinedButton(onClick = onDelete, shape = chipShape, modifier = Modifier.heightIn(min = 42.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete flag", tint = theme.errorColor, modifier = Modifier.size(14.dp))
                }
            }

            if (isExpanded && flag.subFlags.isNotEmpty()) {
                var subDisplayLimit by remember(flag.id) { mutableIntStateOf(25) }
                val visibleSubs = remember(flag.subFlags, subDisplayLimit) {
                    if (flag.subFlags.size > subDisplayLimit) flag.subFlags.take(subDisplayLimit) else flag.subFlags
                }
                HorizontalDivider(color = theme.divider)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Bulk Subflags:", color = theme.textTertiary, fontFamily = theme.fontBody, fontSize = theme.scaledSp(10.5f), modifier = Modifier.align(Alignment.CenterVertically))
                    TextButton(onClick = { onSetAllSubs("true") }) { Text("All True", color = theme.accent, fontFamily = theme.fontButton, fontSize = theme.scaledSp(10.5f)) }
                    TextButton(onClick = { onSetAllSubs("false") }) { Text("All False", color = theme.updatedColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(10.5f)) }
                }
                visibleSubs.forEach { sub ->
                    val subSel = selectedSubIds.contains(sub.id)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(theme.inputBackground)
                            .border(1.dp, if (sub.isModified) theme.updatedColor.copy(alpha = 0.5f) else theme.border, RoundedCornerShape(8.dp))
                            .clickable { onEdit() }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Checkbox(
                            checked = subSel,
                            onCheckedChange = { onToggleSubSelect(sub.id) },
                            colors = theme.checkboxColors()
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = remember(sub.number, sub.name, highlightQuery, theme.accent, theme.onAccent) {
                                    highlightMatchText("${sub.number}. ${sub.name}", highlightQuery, theme.accent, theme.onAccent)
                                },
                                color = theme.textPrimary,
                                fontFamily = theme.fontFlagName,
                                fontSize = theme.scaledSp(11.5f),
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Code ${sub.code} • ${sub.valueType.label}: ${sub.value.ifEmpty { "<empty>" }}",
                                color = theme.textSecondary,
                                fontSize = theme.scaledSp(10f),
                                fontFamily = theme.fontFlagCode
                            )
                        }
                        IconButton(
                            onClick = { onCopyText("Subflag", "${sub.code}:${sub.name}") },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy subflag", tint = theme.textTertiary, modifier = Modifier.size(15.dp))
                        }
                        Switch(
                            checked = if (sub.valueType == MakerValueType.BOOLEAN) sub.value.equals("true", ignoreCase = true) else sub.isIncluded,
                            onCheckedChange = { onToggleSubBoolean(sub.id) },
                            colors = theme.switchColors()
                        )
                    }
                }
                if (flag.subFlags.size > visibleSubs.size) {
                    TextButton(
                        onClick = { subDisplayLimit += 25 },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Show 25 more subflags (${flag.subFlags.size - visibleSubs.size} remaining)",
                            color = theme.infoColor,
                            fontFamily = theme.fontButton,
                            fontSize = theme.scaledSp(11f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MakerPill(label: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    val theme = LocalMetaTheme.current
    val pillShape = RoundedCornerShape(theme.buttonRadius)
    Box(
        modifier = Modifier
            .clip(pillShape)
            .background(if (selected) accent.copy(alpha = 0.18f) else theme.cardContainerColor())
            .border(1.dp, if (selected) accent else theme.border, pillShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            color = if (selected) accent else theme.textSecondary,
            fontFamily = theme.fontButton,
            fontSize = theme.scaledSp(11f),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false
        )
    }
}
