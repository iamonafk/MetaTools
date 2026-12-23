package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BackupMergeEngine
import com.example.data.BackupMergeParserEngine
import com.example.data.BackupMergeStorage
import com.example.data.ClipboardWriteResult
import com.example.data.MappingIndexService
import com.example.data.MetaToolsSharedUtils
import com.example.data.SafeClipboardHelper
import com.example.data.StreamingJsonIo
import com.example.data.perf.OperationProgressState
import com.example.data.perf.ProcessingStage
import com.example.model.BackupConflictResolutionEntry
import com.example.model.BackupConflictRule
import com.example.model.BackupFileSortMode
import com.example.model.BackupMergeExportMetadata
import com.example.model.BackupMergeHistoryRecord
import com.example.model.BackupMergePreset
import com.example.model.BackupMergePreviewFilterState
import com.example.model.BackupMergeResult
import com.example.model.BackupMergeRuleConfig
import com.example.model.BackupMergeSection
import com.example.model.BackupMergeSourceFile
import com.example.model.BackupMergeStrategy
import com.example.model.BackupOutputFormat
import com.example.model.BackupOutputValidationReport
import com.example.model.BackupStateFilter
import com.example.model.BackupValueType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okio.buffer
import okio.sink
import java.io.File
import java.io.FileInputStream
import java.util.Locale

sealed class BackupMergeUiEvent {
    data class Toast(val message: String) : BackupMergeUiEvent()
    data class ShareText(val text: String, val title: String) : BackupMergeUiEvent()
    data class ShareFile(val uri: Uri, val mimeType: String, val title: String) : BackupMergeUiEvent()
}

data class PendingDuplicateImportPrompt(
    val file: BackupMergeSourceFile,
    val existingFileName: String
)

data class PendingDestructiveRuleConfirmation(
    val rule: BackupConflictRule,
    val targetDescription: String,
    val onConfirmAction: () -> Unit
)

class BackupMergeViewModel(application: Application) : AndroidViewModel(application) {

    private val _events = MutableSharedFlow<BackupMergeUiEvent>()
    val events: SharedFlow<BackupMergeUiEvent> = _events.asSharedFlow()

    private val _activeSection = MutableStateFlow(BackupMergeSection.SELECT_FILES)
    val activeSection: StateFlow<BackupMergeSection> = _activeSection.asStateFlow()

    private val _sourceFiles = MutableStateFlow<List<BackupMergeSourceFile>>(emptyList())
    val sourceFiles: StateFlow<List<BackupMergeSourceFile>> = _sourceFiles.asStateFlow()

    private val _sortMode = MutableStateFlow(BackupFileSortMode.PRIORITY)
    val sortMode: StateFlow<BackupFileSortMode> = _sortMode.asStateFlow()

    private val _ruleConfig = MutableStateFlow(BackupMergeRuleConfig())
    val ruleConfig: StateFlow<BackupMergeRuleConfig> = _ruleConfig.asStateFlow()

    private val _exportMetadata = MutableStateFlow(BackupMergeExportMetadata())
    val exportMetadata: StateFlow<BackupMergeExportMetadata> = _exportMetadata.asStateFlow()

    private val _mergeResult = MutableStateFlow<BackupMergeResult?>(null)
    val mergeResult: StateFlow<BackupMergeResult?> = _mergeResult.asStateFlow()

    private val _previewFilter = MutableStateFlow(BackupMergePreviewFilterState())
    val previewFilter: StateFlow<BackupMergePreviewFilterState> = _previewFilter.asStateFlow()

    private val _outputValidation = MutableStateFlow<BackupOutputValidationReport?>(null)
    val outputValidation: StateFlow<BackupOutputValidationReport?> = _outputValidation.asStateFlow()

    private val _presets = MutableStateFlow<List<BackupMergePreset>>(emptyList())
    val presets: StateFlow<List<BackupMergePreset>> = _presets.asStateFlow()

    private val _history = MutableStateFlow<List<BackupMergeHistoryRecord>>(emptyList())
    val history: StateFlow<List<BackupMergeHistoryRecord>> = _history.asStateFlow()

    private val _progress = MutableStateFlow(OperationProgressState())
    val progress: StateFlow<OperationProgressState> = _progress.asStateFlow()

    private val _duplicatePrompt = MutableStateFlow<PendingDuplicateImportPrompt?>(null)
    val duplicatePrompt: StateFlow<PendingDuplicateImportPrompt?> = _duplicatePrompt.asStateFlow()

    private val _destructiveConfirm = MutableStateFlow<PendingDestructiveRuleConfirmation?>(null)
    val destructiveConfirm: StateFlow<PendingDestructiveRuleConfirmation?> = _destructiveConfirm.asStateFlow()

    private var activeJob: Job? = null
    private var lastRetryAction: (() -> Unit)? = null

    init {
        viewModelScope.launch(Dispatchers.IO) {
            _presets.value = BackupMergeStorage.loadPresets(getApplication())
            _history.value = BackupMergeStorage.loadHistory(getApplication())
        }
    }

    fun selectSection(section: BackupMergeSection) {
        _activeSection.value = section
        if (section in listOf(BackupMergeSection.CONFLICTS, BackupMergeSection.PREVIEW, BackupMergeSection.EXPORT) &&
            _mergeResult.value == null &&
            _sourceFiles.value.any { it.isValid }
        ) {
            runMergePreview()
        }
    }

    fun cancelActiveOperation() {
        activeJob?.cancel()
        activeJob = null
        _progress.value = OperationProgressState(
            isActive = false,
            stage = ProcessingStage.CANCELLED,
            toolId = "backup_merge",
            detail = "Operation cancelled safely.",
            isCancelled = true
        )
    }

    fun retryLastFailedOperation() {
        lastRetryAction?.invoke()
    }

    fun dismissProgressBanner() {
        _progress.value = OperationProgressState()
    }

    fun addFilesFromUris(uris: List<Uri>, replaceFileId: String? = null) {
        if (uris.isEmpty()) return
        val action = { addFilesFromUrisInternal(uris, replaceFileId) }
        lastRetryAction = action
        action()
    }

    private fun addFilesFromUrisInternal(uris: List<Uri>, replaceFileId: String?) {
        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            val ctx = getApplication<Application>()
            val existingList = _sourceFiles.value.toMutableList()
            val addedNames = ArrayList<String>()
            var skippedDupCount = 0

            _progress.value = OperationProgressState(
                isActive = true,
                stage = ProcessingStage.PARSING_JSON,
                toolId = "backup_merge",
                detail = "Preparing ${uris.size} file(s)...",
                processedCount = 0,
                totalCount = uris.size
            )

            try {
                val mappingIndex = withContext(Dispatchers.IO) {
                    runCatching { MappingIndexService.getOrLoadActiveIndex(ctx) }.getOrNull()
                }

                uris.forEachIndexed { idx, uri ->
                    coroutineContext.ensureActive()
                    runCatching {
                        ctx.contentResolver.takePersistableUriPermission(
                            uri,
                            android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    }
                    val descriptor = withContext(Dispatchers.IO) {
                        StreamingJsonIo.querySafFileDescriptor(ctx, uri, "backup_${idx + 1}.json")
                    }
                    val lastMod = withContext(Dispatchers.IO) { querySafLastModified(ctx, uri) }
                    _progress.value = _progress.value.copy(
                        detail = "Parsing ${descriptor.displayName} (${idx + 1}/${uris.size})",
                        processedCount = idx,
                        progress = idx.toFloat() / uris.size.coerceAtLeast(1)
                    )

                    val parsed = withContext(Dispatchers.IO) {
                        val stream = ctx.contentResolver.openInputStream(uri)
                            ?: throw IllegalStateException("Could not open ${descriptor.displayName}")
                        stream.use { input ->
                            BackupMergeParserEngine.parseStream(
                                inputStream = input,
                                fileName = descriptor.displayName,
                                knownSizeBytes = descriptor.byteSize,
                                mappingIndex = mappingIndex,
                                lastModifiedMillis = lastMod,
                                hasReliableTimestamp = lastMod != null && lastMod > 0L,
                                uriString = uri.toString()
                            )
                        }
                    }

                    if (replaceFileId != null) {
                        val targetIdx = existingList.indexOfFirst { it.id == replaceFileId }
                        if (targetIdx >= 0) {
                            val oldItem = existingList[targetIdx]
                            existingList[targetIdx] = parsed.copy(
                                id = oldItem.id,
                                priorityIndex = oldItem.priorityIndex
                            )
                            addedNames.add(parsed.fileName)
                        }
                    } else {
                        val sameUri = existingList.firstOrNull { it.uriString != null && it.uriString == parsed.uriString }
                        val sameHash = existingList.firstOrNull { it.sha256.isNotEmpty() && it.sha256 == parsed.sha256 }
                        if (sameUri != null || sameHash != null) {
                            skippedDupCount++
                            val match = sameUri ?: sameHash!!
                            if (uris.size == 1) {
                                _duplicatePrompt.value = PendingDuplicateImportPrompt(
                                    file = parsed.copy(
                                        isDuplicateContent = true,
                                        duplicateOfFileId = match.id,
                                        priorityIndex = existingList.size
                                    ),
                                    existingFileName = match.effectiveName
                                )
                            } else {
                                existingList.add(
                                    parsed.copy(
                                        isDuplicateContent = true,
                                        duplicateOfFileId = match.id,
                                        includeExplicitDuplicate = false,
                                        priorityIndex = existingList.size
                                    )
                                )
                            }
                        } else {
                            existingList.add(parsed.copy(priorityIndex = existingList.size))
                            addedNames.add(parsed.fileName)
                        }
                    }
                }

                reindexAndApplyFiles(existingList)
                _progress.value = OperationProgressState(
                    isActive = false,
                    stage = ProcessingStage.COMPLETED,
                    toolId = "backup_merge",
                    detail = buildString {
                        append("Imported ${addedNames.size} file(s)")
                        if (skippedDupCount > 0) append(" • $skippedDupCount duplicate detected")
                    }
                )
                if (skippedDupCount > 0 && uris.size > 1) {
                    _events.emit(BackupMergeUiEvent.Toast("$skippedDupCount duplicate file(s) flagged — toggle to include if needed"))
                } else if (addedNames.isNotEmpty()) {
                    _events.emit(BackupMergeUiEvent.Toast("Added ${addedNames.size} backup file(s)"))
                }
            } catch (ce: CancellationException) {
                _progress.value = OperationProgressState(
                    isActive = false,
                    stage = ProcessingStage.CANCELLED,
                    toolId = "backup_merge",
                    detail = "Import cancelled.",
                    isCancelled = true
                )
            } catch (t: Throwable) {
                _progress.value = OperationProgressState(
                    isActive = false,
                    stage = ProcessingStage.FAILED,
                    toolId = "backup_merge",
                    detail = "Import failed: ${t.message ?: "Unknown error"}",
                    errorMessage = t.message ?: "Unable to import selected file(s).",
                    canRetry = true
                )
            }
        }
    }

    fun addFilesFromFolderTree(treeUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            val discovered = ArrayList<Uri>()
            try {
                val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)
                ctx.contentResolver.query(
                    childrenUri,
                    arrayOf(
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        DocumentsContract.Document.COLUMN_MIME_TYPE
                    ),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    while (cursor.moveToNext()) {
                        val docId = cursor.getString(0) ?: continue
                        val name = cursor.getString(1)?.lowercase(Locale.ROOT) ?: ""
                        val mime = cursor.getString(2) ?: ""
                        if (mime != DocumentsContract.Document.MIME_TYPE_DIR &&
                            (name.endsWith(".json") || name.endsWith(".ibackup") || mime == "application/json")
                        ) {
                            discovered.add(DocumentsContract.buildDocumentUriUsingTree(treeUri, docId))
                        }
                    }
                }
                withContext(Dispatchers.Main) {
                    if (discovered.isEmpty()) {
                        viewModelScope.launch {
                            _events.emit(BackupMergeUiEvent.Toast("No .json or .ibackup files found in selected folder"))
                        }
                    } else {
                        addFilesFromUris(discovered)
                    }
                }
            } catch (e: Exception) {
                _events.emit(BackupMergeUiEvent.Toast("Folder scan failed: ${e.message ?: "Unsupported provider"}"))
            }
        }
    }

    fun resolveDuplicatePrompt(includeAnyway: Boolean) {
        val prompt = _duplicatePrompt.value ?: return
        _duplicatePrompt.value = null
        if (includeAnyway) {
            val updated = _sourceFiles.value + prompt.file.copy(
                includeExplicitDuplicate = true,
                priorityIndex = _sourceFiles.value.size
            )
            reindexAndApplyFiles(updated)
            viewModelScope.launch {
                _events.emit(BackupMergeUiEvent.Toast("Included duplicate file '${prompt.file.fileName}'"))
            }
        }
    }

    fun toggleIncludeDuplicateFile(fileId: String) {
        val updated = _sourceFiles.value.map { f ->
            if (f.id == fileId) f.copy(includeExplicitDuplicate = !f.includeExplicitDuplicate) else f
        }
        reindexAndApplyFiles(updated)
    }

    fun removeFile(fileId: String) {
        val updated = _sourceFiles.value.filterNot { it.id == fileId }
        reindexAndApplyFiles(updated)
    }

    fun clearAllFiles() {
        _sourceFiles.value = emptyList()
        _mergeResult.value = null
        _outputValidation.value = null
    }

    fun renameDisplayLabel(fileId: String, newLabel: String) {
        val clean = newLabel.trim()
        if (clean.isEmpty()) return
        val updated = _sourceFiles.value.map { f ->
            if (f.id == fileId) f.copy(displayLabel = clean) else f
        }
        _sourceFiles.value = updated
        if (_mergeResult.value != null) runMergePreview()
    }

    fun moveFilePriority(fileId: String, moveUp: Boolean) {
        val sorted = _sourceFiles.value.sortedBy { it.priorityIndex }.toMutableList()
        val idx = sorted.indexOfFirst { it.id == fileId }
        if (idx < 0) return
        val target = if (moveUp) idx - 1 else idx + 1
        if (target !in sorted.indices) return
        val item = sorted.removeAt(idx)
        sorted.add(target, item)
        _sortMode.value = BackupFileSortMode.PRIORITY
        reindexAndApplyFiles(sorted)
    }

    fun setSortMode(mode: BackupFileSortMode) {
        _sortMode.value = mode
        if (mode == BackupFileSortMode.PRIORITY) return
        val sorted = when (mode) {
            BackupFileSortMode.NAME -> _sourceFiles.value.sortedBy { it.effectiveName.lowercase(Locale.ROOT) }
            BackupFileSortMode.SIZE -> _sourceFiles.value.sortedByDescending { it.sizeBytes }
            BackupFileSortMode.FORMAT -> _sourceFiles.value.sortedBy { it.detectedFormat.label }
            BackupFileSortMode.DATE -> _sourceFiles.value.sortedByDescending { it.lastModifiedMillis ?: 0L }
            BackupFileSortMode.PRIORITY -> _sourceFiles.value.sortedBy { it.priorityIndex }
        }
        _sourceFiles.value = sorted
    }

    private fun reindexAndApplyFiles(list: List<BackupMergeSourceFile>) {
        val reindexed = list.mapIndexed { idx, file -> file.copy(priorityIndex = idx) }
        _sourceFiles.value = reindexed
        _outputValidation.value = null
        if (reindexed.isEmpty()) {
            _mergeResult.value = null
        } else if (_activeSection.value != BackupMergeSection.SELECT_FILES) {
            runMergePreview()
        }
    }

    // --- Strategy & Rule Config ---

    fun updateRuleConfig(transform: (BackupMergeRuleConfig) -> BackupMergeRuleConfig) {
        _ruleConfig.value = transform(_ruleConfig.value)
        _outputValidation.value = null
        if (_sourceFiles.value.any { it.isValid }) {
            runMergePreview()
        }
    }

    fun requestApplyGlobalConflictRule(rule: BackupConflictRule) {
        val action = {
            updateRuleConfig { cfg ->
                cfg.copy(
                    globalConflictRule = rule,
                    conflictResolutions = emptyMap()
                )
            }
        }
        if (rule.isDestructive && (_mergeResult.value?.stats?.totalConflicts ?: 0) > 0) {
            _destructiveConfirm.value = PendingDestructiveRuleConfirmation(
                rule = rule,
                targetDescription = "Apply '${rule.label}' to all ${_mergeResult.value?.stats?.totalConflicts ?: 0} conflict(s)?",
                onConfirmAction = action
            )
        } else {
            action()
        }
    }

    fun confirmDestructiveAction() {
        val pending = _destructiveConfirm.value ?: return
        _destructiveConfirm.value = null
        pending.onConfirmAction()
    }

    fun dismissDestructiveAction() {
        _destructiveConfirm.value = null
    }

    fun resolveConflict(
        conflictId: String,
        rule: BackupConflictRule,
        chosenSourceFileId: String? = null,
        manualRawValue: String? = null,
        manualValueType: BackupValueType? = null
    ) {
        updateRuleConfig { cfg ->
            val updated = LinkedHashMap(cfg.conflictResolutions)
            updated[conflictId] = BackupConflictResolutionEntry(
                rule = rule,
                chosenSourceFileId = chosenSourceFileId,
                manualRawValue = manualRawValue,
                manualValueType = manualValueType
            )
            cfg.copy(conflictResolutions = updated)
        }
    }

    fun setPerFileStrategy(fileId: String, strategy: BackupMergeStrategy?) {
        updateRuleConfig { cfg ->
            val map = LinkedHashMap(cfg.perFileStrategies)
            if (strategy == null) map.remove(fileId) else map[fileId] = strategy
            cfg.copy(perFileStrategies = map)
        }
    }

    fun setCategoryRuleOverride(category: String, rule: BackupConflictRule?) {
        updateRuleConfig { cfg ->
            val map = LinkedHashMap(cfg.categoryRuleOverrides)
            if (rule == null) map.remove(category) else map[category] = rule
            cfg.copy(categoryRuleOverrides = map)
        }
    }

    fun toggleExcludedCategory(category: String) {
        updateRuleConfig { cfg ->
            val next = cfg.excludedCategories.toMutableSet()
            if (!next.add(category)) next.remove(category)
            cfg.copy(excludedCategories = next)
        }
    }

    fun toggleIncludedCategory(category: String) {
        updateRuleConfig { cfg ->
            val next = cfg.includedCategories.toMutableSet()
            if (!next.add(category)) next.remove(category)
            cfg.copy(includedCategories = next)
        }
    }

    fun setStateFilter(filter: BackupStateFilter) {
        updateRuleConfig { it.copy(stateFilter = filter) }
    }

    fun updatePreviewFilter(transform: (BackupMergePreviewFilterState) -> BackupMergePreviewFilterState) {
        _previewFilter.value = transform(_previewFilter.value)
    }

    fun updateExportMetadata(transform: (BackupMergeExportMetadata) -> BackupMergeExportMetadata) {
        _exportMetadata.value = transform(_exportMetadata.value)
        _outputValidation.value = null
    }

    fun runMergePreview() {
        val files = _sourceFiles.value
        if (files.isEmpty()) return
        val cfg = _ruleConfig.value
        val meta = _exportMetadata.value

        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            _progress.value = OperationProgressState(
                isActive = true,
                stage = ProcessingStage.COMPARING_FILES,
                toolId = "backup_merge",
                detail = "Merging ${files.size} backup file(s)..."
            )
            try {
                val result = withContext(Dispatchers.Default) {
                    BackupMergeEngine.merge(
                        sourceFiles = files,
                        config = cfg,
                        exportMetadata = meta,
                        onProgress = { done, total, detail ->
                            _progress.value = OperationProgressState(
                                isActive = true,
                                stage = ProcessingStage.GENERATING_OUTPUT,
                                toolId = "backup_merge",
                                detail = detail,
                                processedCount = done,
                                totalCount = total,
                                progress = if (total > 0) done.toFloat() / total else null
                            )
                        }
                    )
                }
                _mergeResult.value = result
                _exportMetadata.value = result.mergedMetadata.copy(
                    outputFormat = meta.outputFormat,
                    outputFileName = meta.outputFileName,
                    prettyPrint = meta.prettyPrint
                )
                _progress.value = OperationProgressState(
                    isActive = false,
                    stage = ProcessingStage.COMPLETED,
                    toolId = "backup_merge",
                    detail = "Merged ${result.stats.uniqueUniversal} Universal Flags & ${result.stats.uniqueSubFlags} SubFlags"
                )
            } catch (ce: CancellationException) {
                _progress.value = OperationProgressState(
                    isActive = false,
                    stage = ProcessingStage.CANCELLED,
                    toolId = "backup_merge",
                    detail = "Merge cancelled safely.",
                    isCancelled = true
                )
            } catch (t: Throwable) {
                _progress.value = OperationProgressState(
                    isActive = false,
                    stage = ProcessingStage.FAILED,
                    toolId = "backup_merge",
                    detail = "Merge failed: ${t.message ?: "Unknown error"}",
                    errorMessage = t.message ?: "Merge error occurred.",
                    canRetry = true
                )
            }
        }
    }

    // --- Validation, Copy, Export & Share ---

    fun validateFinalOutput() {
        val result = _mergeResult.value ?: return
        val meta = _exportMetadata.value
        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            _progress.value = OperationProgressState(
                isActive = true,
                stage = ProcessingStage.VALIDATING_BACKUP,
                toolId = "backup_merge",
                detail = "Validating ${meta.outputFormat.label} output..."
            )
            val tmp = File(getApplication<Application>().cacheDir, "merge_validate_${System.nanoTime()}.tmp")
            try {
                val report = withContext(Dispatchers.IO) {
                    tmp.sink().buffer().use { sink ->
                        BackupMergeEngine.writeMergedOutput(result, meta, sink)
                    }
                    FileInputStream(tmp).use { input ->
                        BackupMergeEngine.validateOutputStream(input, meta.outputFormat, tmp.length())
                    }
                }
                _outputValidation.value = report
                _progress.value = OperationProgressState(
                    isActive = false,
                    stage = if (report.isValid) ProcessingStage.COMPLETED else ProcessingStage.FAILED,
                    toolId = "backup_merge",
                    detail = if (report.isValid) {
                        "Valid ${meta.outputFormat.label} (${report.universalFlagCount} flags, ${MetaToolsSharedUtils.formatBytes(report.byteSize)})"
                    } else {
                        report.errors.firstOrNull() ?: "Validation failed"
                    }
                )
                _events.emit(
                    BackupMergeUiEvent.Toast(
                        if (report.isValid) "Output validation passed!" else "Validation found error(s)"
                    )
                )
            } catch (ce: CancellationException) {
                _progress.value = OperationProgressState(isActive = false, stage = ProcessingStage.CANCELLED, toolId = "backup_merge", isCancelled = true)
            } catch (t: Throwable) {
                _progress.value = OperationProgressState(
                    isActive = false,
                    stage = ProcessingStage.FAILED,
                    toolId = "backup_merge",
                    errorMessage = t.message ?: "Validation error",
                    canRetry = true
                )
            } finally {
                runCatching { if (tmp.exists()) tmp.delete() }
            }
        }
    }

    fun exportToUri(destinationUri: Uri) {
        val action = { exportToUriInternal(destinationUri) }
        lastRetryAction = action
        action()
    }

    private fun exportToUriInternal(destinationUri: Uri) {
        val result = _mergeResult.value ?: return
        val meta = _exportMetadata.value
        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            _progress.value = OperationProgressState(
                isActive = true,
                stage = ProcessingStage.SAVING_FILE,
                toolId = "backup_merge",
                detail = "Writing merged ${meta.outputFormat.label} atomically..."
            )
            try {
                val bytesWritten = withContext(Dispatchers.IO) {
                    StreamingJsonIo.writeToUriSafeAtomic(
                        context = getApplication(),
                        uri = destinationUri,
                        toolId = "backup_merge"
                    ) { sink ->
                        BackupMergeEngine.writeMergedOutput(result, meta, sink)
                    }
                }
                // Record merge history
                val fileName = BackupMergeEngine.buildSafeOutputFileName(meta.outputFileName, meta.outputFormat)
                recordHistory(result, meta, fileName)
                _progress.value = OperationProgressState(
                    isActive = false,
                    stage = ProcessingStage.COMPLETED,
                    toolId = "backup_merge",
                    detail = "Saved $fileName (${MetaToolsSharedUtils.formatBytes(bytesWritten)})"
                )
                _events.emit(BackupMergeUiEvent.Toast("Saved $fileName successfully!"))
            } catch (ce: CancellationException) {
                _progress.value = OperationProgressState(
                    isActive = false,
                    stage = ProcessingStage.CANCELLED,
                    toolId = "backup_merge",
                    detail = "Export cancelled — destination untouched.",
                    isCancelled = true
                )
            } catch (t: Throwable) {
                _progress.value = OperationProgressState(
                    isActive = false,
                    stage = ProcessingStage.FAILED,
                    toolId = "backup_merge",
                    detail = "Export failed: ${t.message ?: "Write error"}",
                    errorMessage = "Export failed: ${t.message ?: "Unable to write file."}",
                    canRetry = true
                )
            }
        }
    }

    fun copyMergedOutput() {
        val result = _mergeResult.value ?: return
        val meta = _exportMetadata.value
        viewModelScope.launch {
            val content = withContext(Dispatchers.Default) {
                BackupMergeEngine.serializeToString(result, meta)
            }
            when (val r = SafeClipboardHelper.copyToClipboard(getApplication(), meta.outputFileName, content)) {
                is ClipboardWriteResult.Success -> _events.emit(BackupMergeUiEvent.Toast("Copied merged ${meta.outputFormat.label}!"))
                is ClipboardWriteResult.TooLarge -> _events.emit(BackupMergeUiEvent.Toast(r.message))
                is ClipboardWriteResult.Error -> _events.emit(BackupMergeUiEvent.Toast(r.message))
            }
        }
    }

    fun copyText(label: String, text: String) {
        viewModelScope.launch {
            when (val r = SafeClipboardHelper.copyToClipboard(getApplication(), label, text)) {
                is ClipboardWriteResult.Success -> _events.emit(BackupMergeUiEvent.Toast("Copied $label"))
                is ClipboardWriteResult.TooLarge -> _events.emit(BackupMergeUiEvent.Toast(r.message))
                is ClipboardWriteResult.Error -> _events.emit(BackupMergeUiEvent.Toast(r.message))
            }
        }
    }

    fun copyMergeSummary() {
        val result = _mergeResult.value ?: return
        val text = BackupMergeEngine.formatMergeSummaryText(result, _exportMetadata.value.outputFormat)
        copyText("Merge Summary", text)
    }

    fun shareMergedFile() {
        val result = _mergeResult.value ?: return
        val meta = _exportMetadata.value
        viewModelScope.launch {
            try {
                val fileName = BackupMergeEngine.buildSafeOutputFileName(meta.outputFileName, meta.outputFormat)
                val uri = withContext(Dispatchers.IO) {
                    val shareDir = File(getApplication<Application>().cacheDir, "shared_exports").apply { mkdirs() }
                    val target = File(shareDir, fileName)
                    val tmp = File(shareDir, "$fileName.tmp")
                    tmp.sink().buffer().use { sink ->
                        BackupMergeEngine.writeMergedOutput(result, meta, sink)
                    }
                    if (!tmp.renameTo(target)) {
                        tmp.copyTo(target, overwrite = true)
                        tmp.delete()
                    }
                    FileProvider.getUriForFile(
                        getApplication(),
                        "${getApplication<Application>().packageName}.fileprovider",
                        target
                    )
                }
                _events.emit(BackupMergeUiEvent.ShareFile(uri, meta.outputFormat.mimeType, "Share $fileName"))
            } catch (e: Exception) {
                _events.emit(BackupMergeUiEvent.Toast("Share failed: ${e.message ?: "Unable to create share file"}"))
            }
        }
    }

    // --- Presets & History ---

    fun saveRulePreset(name: String) {
        val clean = name.trim().ifBlank { "Merge Preset ${_presets.value.size + 1}" }
        val updated = listOf(BackupMergePreset(name = clean, config = _ruleConfig.value)) + _presets.value
        _presets.value = updated
        viewModelScope.launch(Dispatchers.IO) {
            BackupMergeStorage.savePresets(getApplication(), updated)
        }
        viewModelScope.launch { _events.emit(BackupMergeUiEvent.Toast("Saved preset '$clean'")) }
    }

    fun applyRulePreset(preset: BackupMergePreset) {
        _ruleConfig.value = preset.config
        if (_sourceFiles.value.any { it.isValid }) runMergePreview()
        viewModelScope.launch { _events.emit(BackupMergeUiEvent.Toast("Applied preset '${preset.name}'")) }
    }

    fun deleteRulePreset(presetId: String) {
        val updated = _presets.value.filterNot { it.id == presetId }
        _presets.value = updated
        viewModelScope.launch(Dispatchers.IO) {
            BackupMergeStorage.savePresets(getApplication(), updated)
        }
    }

    fun reopenHistoryRecord(record: BackupMergeHistoryRecord) {
        _ruleConfig.value = record.configSnapshot
        _exportMetadata.value = _exportMetadata.value.copy(
            outputFormat = record.outputFormat,
            outputFileName = record.outputFileName.removeSuffix(".json").removeSuffix(".ibackup")
        )
        val uris = record.sourceUriStrings.mapNotNull { runCatching { Uri.parse(it) }.getOrNull() }
        if (uris.isNotEmpty()) {
            _sourceFiles.value = emptyList()
            addFilesFromUris(uris)
            _activeSection.value = BackupMergeSection.SELECT_FILES
        } else {
            viewModelScope.launch {
                _events.emit(BackupMergeUiEvent.Toast("Restored rules & output format from history"))
            }
        }
    }

    fun deleteHistoryRecord(recordId: String) {
        val updated = _history.value.filterNot { it.id == recordId }
        _history.value = updated
        viewModelScope.launch(Dispatchers.IO) {
            BackupMergeStorage.saveHistory(getApplication(), updated)
        }
    }

    private fun recordHistory(
        result: BackupMergeResult,
        meta: BackupMergeExportMetadata,
        fileName: String
    ) {
        val active = _sourceFiles.value.filter { it.isValid }
        val rec = BackupMergeHistoryRecord(
            sourceFileNames = active.map { it.effectiveName },
            sourceUriStrings = active.mapNotNull { it.uriString },
            strategyLabel = _ruleConfig.value.strategy.label,
            outputFormat = meta.outputFormat,
            outputFileName = fileName,
            totalUniversal = result.stats.uniqueUniversal,
            totalSubFlags = result.stats.uniqueSubFlags,
            totalConflicts = result.stats.totalConflicts,
            unresolvedConflicts = result.stats.unresolvedConflicts,
            resultSummary = "${result.stats.uniqueUniversal} universal • ${result.stats.uniqueSubFlags} subflags • ${result.stats.totalConflicts} conflicts",
            configSnapshot = _ruleConfig.value
        )
        val updated = listOf(rec) + _history.value
        _history.value = updated
        viewModelScope.launch(Dispatchers.IO) {
            BackupMergeStorage.saveHistory(getApplication(), updated)
        }
    }

    private fun querySafLastModified(context: Context, uri: Uri): Long? {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(DocumentsContract.Document.COLUMN_LAST_MODIFIED),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else null
            }
        }.getOrNull()
    }
}
