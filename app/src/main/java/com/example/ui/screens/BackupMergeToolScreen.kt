package com.example.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.model.BackupMergeSection
import com.example.ui.components.BackupMergeConflictsSection
import com.example.ui.components.BackupMergeExportSection
import com.example.ui.components.BackupMergePreviewSection
import com.example.ui.components.BackupMergeSelectFilesSection
import com.example.ui.components.BackupMergeSettingsSection
import com.example.ui.components.OperationProgressBanner
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.BackupMergeUiEvent
import com.example.viewmodel.BackupMergeViewModel

@Composable
fun BackupMergeToolScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activityOwner = context as? ComponentActivity
    val viewModel: BackupMergeViewModel = if (activityOwner != null) {
        viewModel(viewModelStoreOwner = activityOwner)
    } else {
        viewModel()
    }
    val theme = LocalMetaTheme.current

    BackHandler { onBack() }

    val activeSection by viewModel.activeSection.collectAsStateWithLifecycle()
    val sourceFiles by viewModel.sourceFiles.collectAsStateWithLifecycle()
    val sortMode by viewModel.sortMode.collectAsStateWithLifecycle()
    val ruleConfig by viewModel.ruleConfig.collectAsStateWithLifecycle()
    val exportMetadata by viewModel.exportMetadata.collectAsStateWithLifecycle()
    val mergeResult by viewModel.mergeResult.collectAsStateWithLifecycle()
    val previewFilter by viewModel.previewFilter.collectAsStateWithLifecycle()
    val outputValidation by viewModel.outputValidation.collectAsStateWithLifecycle()
    val presets by viewModel.presets.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val duplicatePrompt by viewModel.duplicatePrompt.collectAsStateWithLifecycle()
    val destructiveConfirm by viewModel.destructiveConfirm.collectAsStateWithLifecycle()

    var pendingReplaceFileId by remember { mutableStateOf<String?>(null) }

    val availableCategories = remember(sourceFiles) {
        val cats = LinkedHashSet<String>()
        sourceFiles.forEach { file ->
            if (file.isValid) {
                file.flagsByKey.values.forEach { flag ->
                    if (flag.category.isNotBlank()) {
                        cats.add(flag.category)
                    }
                }
            }
        }
        cats.sorted()
    }

    val multiFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.addFilesFromUris(uris)
        }
    }

    val singleFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val replaceId = pendingReplaceFileId
        pendingReplaceFileId = null
        if (uri != null) {
            viewModel.addFilesFromUris(listOf(uri), replaceFileId = replaceId)
        }
    }

    val folderTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            viewModel.addFilesFromFolderTree(treeUri)
        }
    }

    val exportCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { destinationUri ->
        if (destinationUri != null) {
            viewModel.exportToUri(destinationUri)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is BackupMergeUiEvent.Toast -> {
                    Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
                }
                is BackupMergeUiEvent.ShareText -> {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, event.title)
                        putExtra(Intent.EXTRA_TEXT, event.text)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(shareIntent, event.title))
                    }.onFailure {
                        Toast.makeText(context, "Unable to open share sheet.", Toast.LENGTH_SHORT).show()
                    }
                }
                is BackupMergeUiEvent.ShareFile -> {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = event.mimeType
                        putExtra(Intent.EXTRA_STREAM, event.uri)
                        putExtra(Intent.EXTRA_SUBJECT, event.title)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(shareIntent, event.title))
                    }.onFailure {
                        Toast.makeText(context, "Unable to share merged backup file.", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    val verticalScroll = rememberScrollState()
    val tabScroll = rememberScrollState()
    val validFileCount = remember(sourceFiles) { sourceFiles.count { it.isValid } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(verticalScroll)
            .padding(horizontal = theme.screenHorizontalPadding, vertical = theme.screenVerticalPadding)
            .testTag("backup_merge_tool_screen"),
        verticalArrangement = Arrangement.spacedBy(theme.sectionSpacing)
    ) {
        // Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("backup_merge_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.tool_backup_merge_back_cd),
                    tint = theme.textPrimary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.tool_backup_merge_title),
                    color = theme.textPrimary,
                    fontFamily = theme.fontHeading,
                    fontSize = theme.headingSize,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Merge multiple JSON & iBackup files into one clean backup",
                    color = theme.textSecondary,
                    fontFamily = theme.fontBody,
                    fontSize = theme.scaledSp(12f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (validFileCount > 0) {
                IconButton(
                    onClick = { viewModel.runMergePreview() },
                    modifier = Modifier.testTag("backup_merge_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Re-run merge preview",
                        tint = theme.accent
                    )
                }
            }
        }

        // 5-Section Horizontal Tab Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(theme.cardRadius))
                .background(theme.cardContainerColor())
                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                .horizontalScroll(tabScroll)
                .padding(4.dp)
                .testTag("backup_merge_section_tabs"),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BackupMergeSection.entries.forEach { section ->
                val isSelected = activeSection == section
                val badgeCount = when (section) {
                    BackupMergeSection.SELECT_FILES -> sourceFiles.size
                    BackupMergeSection.CONFLICTS -> mergeResult?.stats?.unresolvedConflicts ?: 0
                    else -> 0
                }
                val icon = when (section) {
                    BackupMergeSection.SELECT_FILES -> Icons.Default.MergeType
                    BackupMergeSection.MERGE_SETTINGS -> Icons.Default.Tune
                    BackupMergeSection.CONFLICTS -> Icons.Default.CompareArrows
                    BackupMergeSection.PREVIEW -> Icons.Default.Description
                    BackupMergeSection.EXPORT -> Icons.Default.FileDownload
                }
                Surface(
                    onClick = { viewModel.selectSection(section) },
                    shape = RoundedCornerShape(theme.buttonRadius),
                    color = if (isSelected) theme.accentContainer else theme.cardContainerColor(),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .border(
                            width = if (isSelected) 1.dp else 0.dp,
                            color = if (isSelected) theme.accentBorder else theme.cardContainerColor(),
                            shape = RoundedCornerShape(theme.buttonRadius)
                        )
                        .testTag("backup_merge_tab_${section.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (isSelected) theme.accent else theme.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = section.title,
                            color = if (isSelected) theme.accent else theme.textSecondary,
                            fontFamily = theme.fontButton,
                            fontSize = theme.scaledSp(12f),
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                        if (badgeCount > 0) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        if (section == BackupMergeSection.CONFLICTS) theme.warningColor
                                        else theme.accent
                                    )
                                    .padding(horizontal = 6.dp, vertical = 1.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = badgeCount.toString(),
                                    color = theme.onAccent,
                                    fontSize = theme.scaledSp(10f),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Operation Progress / Error / Retry Banner
        if (progress.isActive || progress.errorMessage != null || progress.isCancelled) {
            OperationProgressBanner(
                state = progress,
                onCancel = { viewModel.cancelActiveOperation() },
                onDismiss = { viewModel.dismissProgressBanner() },
                onRetry = if (progress.errorMessage != null && progress.canRetry) {
                    { viewModel.retryLastFailedOperation() }
                } else {
                    null
                },
                testTag = "backup_merge_progress_banner"
            )
        }

        // Active Section Body
        when (activeSection) {
            BackupMergeSection.SELECT_FILES -> {
                BackupMergeSelectFilesSection(
                    files = sourceFiles,
                    sortMode = sortMode,
                    onAddMultipleFiles = {
                        multiFileLauncher.launch(arrayOf("*/*"))
                    },
                    onAddSingleFile = {
                        pendingReplaceFileId = null
                        singleFileLauncher.launch(arrayOf("*/*"))
                    },
                    onAddFolder = {
                        folderTreeLauncher.launch(null)
                    },
                    onReplaceFile = { fileId ->
                        pendingReplaceFileId = fileId
                        singleFileLauncher.launch(arrayOf("*/*"))
                    },
                    onRemoveFile = { viewModel.removeFile(it) },
                    onClearAllFiles = { viewModel.clearAllFiles() },
                    onRenameLabel = { fileId, label -> viewModel.renameDisplayLabel(fileId, label) },
                    onMovePriority = { fileId, moveUp -> viewModel.moveFilePriority(fileId, moveUp) },
                    onToggleIncludeDuplicate = { viewModel.toggleIncludeDuplicateFile(it) },
                    onChangeSortMode = { viewModel.setSortMode(it) },
                    onProceedToSettings = { viewModel.selectSection(BackupMergeSection.MERGE_SETTINGS) }
                )
            }

            BackupMergeSection.MERGE_SETTINGS -> {
                BackupMergeSettingsSection(
                    files = sourceFiles,
                    config = ruleConfig,
                    availableCategories = availableCategories,
                    presets = presets,
                    onSelectStrategy = { strat ->
                        viewModel.updateRuleConfig { it.copy(strategy = strat) }
                    },
                    onSelectPriorityFile = { fileId ->
                        viewModel.updateRuleConfig { it.copy(selectedPriorityFileId = fileId) }
                    },
                    onSelectGlobalConflictRule = { rule ->
                        viewModel.requestApplyGlobalConflictRule(rule)
                    },
                    onSelectStateFilter = { filter ->
                        viewModel.setStateFilter(filter)
                    },
                    onToggleExcludedCategory = { cat ->
                        viewModel.toggleExcludedCategory(cat)
                    },
                    onToggleIncludedCategory = { cat ->
                        viewModel.toggleIncludedCategory(cat)
                    },
                    onSetPerFileStrategy = { fileId, strat ->
                        viewModel.setPerFileStrategy(fileId, strat)
                    },
                    onSavePreset = { name ->
                        viewModel.saveRulePreset(name)
                    },
                    onApplyPreset = { preset ->
                        viewModel.applyRulePreset(preset)
                    },
                    onDeletePreset = { presetId ->
                        viewModel.deleteRulePreset(presetId)
                    },
                    onRunMerge = {
                        viewModel.runMergePreview()
                    }
                )
            }

            BackupMergeSection.CONFLICTS -> {
                BackupMergeConflictsSection(
                    result = mergeResult,
                    onApplyRuleToAll = { rule ->
                        viewModel.requestApplyGlobalConflictRule(rule)
                    },
                    onResolveConflict = { conflictId, rule, chosenFileId, manualRaw, manualType ->
                        viewModel.resolveConflict(
                            conflictId = conflictId,
                            rule = rule,
                            chosenSourceFileId = chosenFileId,
                            manualRawValue = manualRaw,
                            manualValueType = manualType
                        )
                    }
                )
            }

            BackupMergeSection.PREVIEW -> {
                BackupMergePreviewSection(
                    result = mergeResult,
                    filter = previewFilter,
                    onUpdateFilter = { transform -> viewModel.updatePreviewFilter(transform) },
                    onCopySummary = { viewModel.copyMergeSummary() },
                    onCopyEntry = { label, text -> viewModel.copyText(label, text) },
                    onBackToFiles = { viewModel.selectSection(BackupMergeSection.SELECT_FILES) }
                )
            }

            BackupMergeSection.EXPORT -> {
                BackupMergeExportSection(
                    result = mergeResult,
                    metadata = exportMetadata,
                    validationReport = outputValidation,
                    history = history,
                    onUpdateMetadata = { transform -> viewModel.updateExportMetadata(transform) },
                    onValidateOutput = { viewModel.validateFinalOutput() },
                    onSaveOutput = { suggestedFileName ->
                        exportCreateLauncher.launch(suggestedFileName)
                    },
                    onCopyOutput = { viewModel.copyMergedOutput() },
                    onShareOutput = { viewModel.shareMergedFile() },
                    onReopenHistory = { record -> viewModel.reopenHistoryRecord(record) },
                    onDeleteHistory = { recordId -> viewModel.deleteHistoryRecord(recordId) }
                )
            }
        }

        Spacer(modifier = Modifier.padding(bottom = 16.dp))
    }

    // Duplicate File Content Detection Prompt
    duplicatePrompt?.let { prompt ->
        AlertDialog(
            onDismissRequest = { viewModel.resolveDuplicatePrompt(includeAnyway = false) },
            containerColor = theme.cardContainerColor(),
            titleContentColor = theme.textPrimary,
            textContentColor = theme.textSecondary,
            title = {
                Text(
                    text = "Duplicate File Detected",
                    fontFamily = theme.fontHeading,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "\"${prompt.file.fileName}\" has identical content (SHA-256) to \"${prompt.existingFileName}\". Skip it to avoid redundant entries, or include it explicitly?",
                    fontFamily = theme.fontBody,
                    fontSize = theme.scaledSp(13f)
                )
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.resolveDuplicatePrompt(includeAnyway = true) },
                    colors = theme.primaryButtonColors(),
                    modifier = Modifier.testTag("duplicate_prompt_include")
                ) {
                    Text("Include Anyway")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.resolveDuplicatePrompt(includeAnyway = false) },
                    modifier = Modifier.testTag("duplicate_prompt_skip")
                ) {
                    Text("Skip Duplicate", color = theme.textSecondary)
                }
            }
        )
    }

    // Destructive Global Conflict Rule Confirmation Dialog
    destructiveConfirm?.let { pending ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissDestructiveAction() },
            containerColor = theme.cardContainerColor(),
            titleContentColor = theme.textPrimary,
            textContentColor = theme.textSecondary,
            title = {
                Text(
                    text = "Confirm Global Rule Change",
                    fontFamily = theme.fontHeading,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Apply \"${pending.rule.label}\" to ${pending.targetDescription}? This will replace existing manual conflict choices.",
                    fontFamily = theme.fontBody,
                    fontSize = theme.scaledSp(13f)
                )
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.confirmDestructiveAction() },
                    colors = theme.primaryButtonColors(),
                    modifier = Modifier.testTag("destructive_rule_confirm")
                ) {
                    Text("Confirm")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.dismissDestructiveAction() },
                    modifier = Modifier.testTag("destructive_rule_cancel")
                ) {
                    Text("Cancel", color = theme.textSecondary)
                }
            }
        )
    }
}
