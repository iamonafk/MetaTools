package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BackupFileMakerEngine
import com.example.data.BackupFileMakerStorage
import com.example.data.MappingIndex
import com.example.data.MappingIndexService
import com.example.data.MetaConfigParser
import com.example.data.StreamingJsonIo
import com.example.data.perf.OperationProgressState
import com.example.data.perf.PerformanceDiagnosticsManager
import com.example.data.perf.ProcessingStage
import com.example.model.BackupExportScope
import com.example.model.BackupMakerDraft
import com.example.model.BackupMakerExportFormat
import com.example.model.BackupMakerExportHistoryEntry
import com.example.model.BackupMakerMappingChoice
import com.example.model.BackupMakerSection
import com.example.model.BackupMakerWorkspaceSummary
import com.example.model.MakerCategoryStat
import com.example.model.MakerDashboardStats
import com.example.model.MakerEntryChangeRecord
import com.example.model.MakerFilterOption
import com.example.model.MakerHushGramMetadata
import com.example.model.MakerIBackupMetadata
import com.example.model.MakerInstaAirMetadata
import com.example.model.MakerMetadataPreset
import com.example.model.MakerSearchTarget
import com.example.model.MakerSortOrder
import com.example.model.MakerSubFlag
import com.example.model.MakerUniversalFlag
import com.example.model.MakerValidationReport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.UUID

sealed interface BackupMakerUiEvent {
    data class Toast(val message: String) : BackupMakerUiEvent
    data class Share(val title: String, val text: String) : BackupMakerUiEvent
}

private data class MakerUndoSnapshot(
    val flags: List<MakerUniversalFlag>,
    val iBackupMeta: MakerIBackupMetadata,
    val instaAirMeta: MakerInstaAirMetadata,
    val hushGramMeta: MakerHushGramMetadata,
    val qeOverridesRawJson: String,
    val selectedFlagIds: Set<String>
)

private data class MakerFilterQueryParams(
    val flags: List<MakerUniversalFlag>,
    val query: String,
    val searchTarget: MakerSearchTarget,
    val filterOption: MakerFilterOption,
    val categoryFilter: String,
    val sortOrder: MakerSortOrder,
    val selectedIds: Set<String>
)

@OptIn(FlowPreview::class)
class BackupFileMakerViewModel(application: Application) : AndroidViewModel(application) {

    private val _events = MutableSharedFlow<BackupMakerUiEvent>()
    val events: SharedFlow<BackupMakerUiEvent> = _events.asSharedFlow()

    private val _activeSection = MutableStateFlow(BackupMakerSection.DETAILS)
    val activeSection: StateFlow<BackupMakerSection> = _activeSection.asStateFlow()

    private val _workspaceId = MutableStateFlow("default_workspace")
    val workspaceId: StateFlow<String> = _workspaceId.asStateFlow()

    private val _workspaceName = MutableStateFlow("Workspace 1")
    val workspaceName: StateFlow<String> = _workspaceName.asStateFlow()

    private val _mappingChoice = MutableStateFlow(BackupMakerMappingChoice.BUILT_IN)
    val mappingChoice: StateFlow<BackupMakerMappingChoice> = _mappingChoice.asStateFlow()

    private val _sourceLabel = MutableStateFlow("Built-in Askxtylishh.json")
    val sourceLabel: StateFlow<String> = _sourceLabel.asStateFlow()

    private val _flags = MutableStateFlow<List<MakerUniversalFlag>>(emptyList())
    val flags: StateFlow<List<MakerUniversalFlag>> = _flags.asStateFlow()

    private val _filteredFlags = MutableStateFlow<List<MakerUniversalFlag>>(emptyList())
    val filteredFlags: StateFlow<List<MakerUniversalFlag>> = _filteredFlags.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchTarget = MutableStateFlow(MakerSearchTarget.ALL)
    val searchTarget: StateFlow<MakerSearchTarget> = _searchTarget.asStateFlow()

    private val _filterOption = MutableStateFlow(MakerFilterOption.ALL)
    val filterOption: StateFlow<MakerFilterOption> = _filterOption.asStateFlow()

    private val _categoryFilter = MutableStateFlow("See All Flags")
    val categoryFilter: StateFlow<String> = _categoryFilter.asStateFlow()

    private val _sortOrder = MutableStateFlow(MakerSortOrder.FLAG_NUMBER)
    val sortOrder: StateFlow<MakerSortOrder> = _sortOrder.asStateFlow()

    private val _pageSize = MutableStateFlow(50)
    val pageSize: StateFlow<Int> = _pageSize.asStateFlow()

    private val _visibleLimit = MutableStateFlow(50)
    val visibleLimit: StateFlow<Int> = _visibleLimit.asStateFlow()

    private val _selectedFlagIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedFlagIds: StateFlow<Set<String>> = _selectedFlagIds.asStateFlow()

    private val _selectedSubFlagIdsByParent = MutableStateFlow<Map<String, Set<String>>>(emptyMap())
    val selectedSubFlagIdsByParent: StateFlow<Map<String, Set<String>>> = _selectedSubFlagIdsByParent.asStateFlow()

    private val _selectedCategories = MutableStateFlow<Set<String>>(emptySet())
    val selectedCategories: StateFlow<Set<String>> = _selectedCategories.asStateFlow()

    private val _expandedFlagIds = MutableStateFlow<Set<String>>(emptySet())
    val expandedFlagIds: StateFlow<Set<String>> = _expandedFlagIds.asStateFlow()

    // Strictly separated format metadata
    private val _iBackupMeta = MutableStateFlow(
        MakerIBackupMetadata(releaseDate = BackupFileMakerEngine.nowUtcIsoTimestamp())
    )
    val iBackupMeta: StateFlow<MakerIBackupMetadata> = _iBackupMeta.asStateFlow()

    private val _instaAirMeta = MutableStateFlow(MakerInstaAirMetadata())
    val instaAirMeta: StateFlow<MakerInstaAirMetadata> = _instaAirMeta.asStateFlow()

    private val _hushGramMeta = MutableStateFlow(MakerHushGramMetadata())
    val hushGramMeta: StateFlow<MakerHushGramMetadata> = _hushGramMeta.asStateFlow()

    private val _qeOverridesRawJson = MutableStateFlow("[]")
    val qeOverridesRawJson: StateFlow<String> = _qeOverridesRawJson.asStateFlow()

    private val _qeOverridesCount = MutableStateFlow(0)
    val qeOverridesCount: StateFlow<Int> = _qeOverridesCount.asStateFlow()

    private val _preservedExtraEntries = MutableStateFlow<Map<String, String>>(emptyMap())

    private val _exportScope = MutableStateFlow(BackupExportScope.COMPLETE)
    val exportScope: StateFlow<BackupExportScope> = _exportScope.asStateFlow()

    private val _previewFormat = MutableStateFlow(BackupMakerExportFormat.IBACKUP)
    val previewFormat: StateFlow<BackupMakerExportFormat> = _previewFormat.asStateFlow()

    private val _dashboardStats = MutableStateFlow(MakerDashboardStats())
    val dashboardStats: StateFlow<MakerDashboardStats> = _dashboardStats.asStateFlow()

    private val _categoryStats = MutableStateFlow<List<MakerCategoryStat>>(emptyList())
    val categoryStats: StateFlow<List<MakerCategoryStat>> = _categoryStats.asStateFlow()

    private val _changeHistory = MutableStateFlow<List<MakerEntryChangeRecord>>(emptyList())
    val changeHistory: StateFlow<List<MakerEntryChangeRecord>> = _changeHistory.asStateFlow()

    private val _workspaces = MutableStateFlow<List<BackupMakerWorkspaceSummary>>(emptyList())
    val workspaces: StateFlow<List<BackupMakerWorkspaceSummary>> = _workspaces.asStateFlow()

    private val _drafts = MutableStateFlow<List<BackupMakerDraft>>(emptyList())
    val drafts: StateFlow<List<BackupMakerDraft>> = _drafts.asStateFlow()

    private val _presets = MutableStateFlow<List<MakerMetadataPreset>>(emptyList())
    val presets: StateFlow<List<MakerMetadataPreset>> = _presets.asStateFlow()

    private val _exportHistory = MutableStateFlow<List<BackupMakerExportHistoryEntry>>(emptyList())
    val exportHistory: StateFlow<List<BackupMakerExportHistoryEntry>> = _exportHistory.asStateFlow()

    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    private val _hasRecoverySession = MutableStateFlow(false)
    val hasRecoverySession: StateFlow<Boolean> = _hasRecoverySession.asStateFlow()

    private val _autoSaveEnabled = MutableStateFlow(true)
    val autoSaveEnabled: StateFlow<Boolean> = _autoSaveEnabled.asStateFlow()

    private val _lastSavedTimestamp = MutableStateFlow(0L)
    val lastSavedTimestamp: StateFlow<Long> = _lastSavedTimestamp.asStateFlow()

    private val _operationProgress = MutableStateFlow<OperationProgressState?>(null)
    val operationProgress: StateFlow<OperationProgressState?> = _operationProgress.asStateFlow()

    private val undoStack = ArrayDeque<MakerUndoSnapshot>()
    private val redoStack = ArrayDeque<MakerUndoSnapshot>()
    private var activeLoadJob: Job? = null
    private var activeExportJob: Job? = null
    private var statsJob: Job? = null
    private var cachedMappingIndex: MappingIndex? = null

    init {
        val app = getApplication<Application>()
        _workspaces.value = BackupFileMakerStorage.loadWorkspaceSummaries(app)
        _drafts.value = BackupFileMakerStorage.loadDrafts(app)
        _presets.value = BackupFileMakerStorage.loadPresets(app)
        _exportHistory.value = BackupFileMakerStorage.loadExportHistory(app)
        _hasRecoverySession.value = BackupFileMakerStorage.hasRecoverySession(app)

        // Default initialize with built-in mapping cleanly off main thread
        loadBuiltInMapping(silent = true)

        viewModelScope.launch {
            combine(
                _flags,
                _searchQuery.debounce(280),
                _searchTarget,
                _filterOption,
                _categoryFilter
            ) { list, q, target, filter, cat ->
                MakerFilterQueryParams(list, q, target, filter, cat, _sortOrder.value, _selectedFlagIds.value)
            }.combine(_sortOrder) { p, sort ->
                p.copy(sortOrder = sort)
            }.combine(_selectedFlagIds) { p, selIds ->
                p.copy(selectedIds = selIds)
            }.collectLatest { params ->
                val result = withContext(Dispatchers.Default) {
                    BackupFileMakerEngine.searchAndFilter(
                        flags = params.flags,
                        query = params.query,
                        searchTarget = params.searchTarget,
                        filterOption = params.filterOption,
                        categoryFilter = params.categoryFilter,
                        sortOrder = params.sortOrder,
                        selectedFlagIds = params.selectedIds
                    )
                }
                _filteredFlags.value = result
            }
        }
    }

    fun setSection(section: BackupMakerSection) {
        _activeSection.value = section
    }

    fun updateSearchQuery(q: String) {
        _searchQuery.value = q
        _visibleLimit.value = _pageSize.value
    }

    fun setSearchTarget(target: MakerSearchTarget) {
        _searchTarget.value = target
        _visibleLimit.value = _pageSize.value
    }

    fun setFilterOption(option: MakerFilterOption) {
        _filterOption.value = option
        _visibleLimit.value = _pageSize.value
    }

    fun setCategoryFilter(cat: String) {
        _categoryFilter.value = cat
        _visibleLimit.value = _pageSize.value
    }

    fun setSortOrder(order: MakerSortOrder) {
        _sortOrder.value = order
        _visibleLimit.value = _pageSize.value
    }

    fun setPageSize(size: Int) {
        _pageSize.value = size
        _visibleLimit.value = size
    }

    fun loadMore() {
        _visibleLimit.value = _visibleLimit.value + _pageSize.value
    }

    fun setExportScope(scope: BackupExportScope) {
        _exportScope.value = scope
    }

    fun setPreviewFormat(format: BackupMakerExportFormat) {
        _previewFormat.value = format
    }

    fun setAutoSaveEnabled(enabled: Boolean) {
        _autoSaveEnabled.value = enabled
    }

    fun toggleFlagExpanded(flagId: String) {
        val next = _expandedFlagIds.value.toMutableSet()
        if (!next.add(flagId)) next.remove(flagId)
        _expandedFlagIds.value = next
    }

    fun cancelActiveOperation() {
        activeLoadJob?.cancel(CancellationException("User cancelled"))
        activeExportJob?.cancel(CancellationException("User cancelled"))
        _operationProgress.value?.jobId?.let { PerformanceDiagnosticsManager.cancelJob(it) }
        _operationProgress.value = OperationProgressState(
            isActive = false,
            stage = ProcessingStage.CANCELLED,
            toolId = "backup_file_maker",
            detail = "Cancelled by user",
            isCancelled = true
        )
    }

    fun dismissOperationProgress() {
        if (_operationProgress.value?.isActive != true) {
            _operationProgress.value = null
        }
    }

    // --- Mapping Sources & Empty / Template Workspaces ---

    fun createEmptyBackupWorkspace(name: String = "Blank Backup") {
        pushUndoSnapshot()
        _mappingChoice.value = BackupMakerMappingChoice.EMPTY_BACKUP
        _sourceLabel.value = "Empty Workspace ($name)"
        _workspaceName.value = name.ifBlank { "Blank Backup" }
        _flags.value = emptyList()
        _selectedFlagIds.value = emptySet()
        _selectedSubFlagIdsByParent.value = emptyMap()
        _selectedCategories.value = emptySet()
        _qeOverridesRawJson.value = "[]"
        _qeOverridesCount.value = 0
        _preservedExtraEntries.value = emptyMap()
        recomputeAllStats()
        persistWorkspaceIfAuto()
        viewModelScope.launch { _events.emit(BackupMakerUiEvent.Toast("Created empty backup workspace")) }
    }

    fun loadBuiltInMapping(silent: Boolean = false) {
        loadFromMappingIndex(useCustom = false, choice = BackupMakerMappingChoice.BUILT_IN, silent = silent)
    }

    fun loadCustomActiveMapping() {
        loadFromMappingIndex(useCustom = true, choice = BackupMakerMappingChoice.CUSTOM_ACTIVE, silent = false)
    }

    private fun loadFromMappingIndex(
        useCustom: Boolean,
        choice: BackupMakerMappingChoice,
        silent: Boolean
    ) {
        activeLoadJob?.cancel(CancellationException("Superseded by new mapping load"))
        val jobId = PerformanceDiagnosticsManager.startJob(
            toolId = "backup_file_maker",
            title = "Load ${choice.label}",
            stage = ProcessingStage.PARSING_JSON
        )
        activeLoadJob = viewModelScope.launch {
            _operationProgress.value = OperationProgressState(
                isActive = true,
                stage = ProcessingStage.PARSING_JSON,
                toolId = "backup_file_maker",
                detail = "Loading ${choice.label}...",
                jobId = jobId
            )
            try {
                val app = getApplication<Application>()
                val idx = MappingIndexService.getOrLoadIndex(app, useCustom = useCustom)
                cachedMappingIndex = idx
                val built = withContext(Dispatchers.Default) {
                    BackupFileMakerEngine.buildFromMapping(idx.flags, enableAllInitially = false)
                }
                _mappingChoice.value = choice
                _sourceLabel.value = idx.sourceName
                _flags.value = built
                _selectedFlagIds.value = emptySet()
                _selectedSubFlagIdsByParent.value = emptyMap()
                _visibleLimit.value = _pageSize.value
                recomputeAllStats()
                PerformanceDiagnosticsManager.finishJob(jobId, success = true)
                _operationProgress.value = null
                if (!silent) {
                    _events.emit(BackupMakerUiEvent.Toast("Loaded ${built.size} flags from ${idx.sourceName}"))
                }
            } catch (ce: CancellationException) {
                PerformanceDiagnosticsManager.finishJob(jobId, success = false, cancelled = true)
                _operationProgress.value = null
            } catch (t: Throwable) {
                PerformanceDiagnosticsManager.finishJob(jobId, success = false)
                _operationProgress.value = null
                _events.emit(BackupMakerUiEvent.Toast("Failed to load mapping: ${t.message}"))
            }
        }
    }

    fun importAdditionalMappingOrTemplateFromUri(
        uri: Uri,
        fallbackName: String,
        asCompatibleTemplate: Boolean
    ) {
        activeLoadJob?.cancel(CancellationException("Replaced by newer import"))
        val jobId = PerformanceDiagnosticsManager.startJob(
            toolId = "backup_file_maker",
            title = "Import $fallbackName",
            stage = ProcessingStage.READING_FILE
        )
        activeLoadJob = viewModelScope.launch {
            _operationProgress.value = OperationProgressState(
                isActive = true,
                stage = ProcessingStage.READING_FILE,
                toolId = "backup_file_maker",
                detail = "Streaming $fallbackName...",
                jobId = jobId
            )
            try {
                val app = getApplication<Application>()
                val desc = withContext(Dispatchers.IO) {
                    StreamingJsonIo.querySafFileDescriptor(app, uri, fallbackName)
                }
                val idx = cachedMappingIndex ?: MappingIndexService.getOrLoadActiveIndex(app).also {
                    cachedMappingIndex = it
                }
                _operationProgress.value = _operationProgress.value?.copy(
                    stage = ProcessingStage.PARSING_JSON,
                    detail = "Parsing ${desc.displayName}..."
                )
                val res = withContext(Dispatchers.IO) {
                    ensureActive()
                    app.contentResolver.openInputStream(uri)?.use { stream ->
                        BackupFileMakerEngine.parseTemplateStream(
                            inputStream = stream,
                            fileName = desc.displayName,
                            mappingIndex = idx,
                            knownByteSize = desc.byteSize
                        )
                    } ?: Result.failure(IllegalStateException("Could not open selected file."))
                }
                if (res.isSuccess) {
                    val data = res.getOrThrow()
                    pushUndoSnapshot()
                    _mappingChoice.value = if (asCompatibleTemplate) {
                        BackupMakerMappingChoice.TEMPLATE_BACKUP
                    } else {
                        BackupMakerMappingChoice.IMPORTED_FILE
                    }
                    _sourceLabel.value = desc.displayName
                    _flags.value = data.flags
                    _qeOverridesRawJson.value = data.qeOverridesRawJson
                    _qeOverridesCount.value = data.qeOverridesCount
                    _preservedExtraEntries.value = data.preservedExtraEntries
                    _selectedFlagIds.value = emptySet()
                    _selectedSubFlagIdsByParent.value = emptyMap()
                    _visibleLimit.value = _pageSize.value

                    // Strictly update ONLY the detected format's own metadata!
                    data.iBackupMeta?.let { _iBackupMeta.value = it }
                    data.instaAirMeta?.let { _instaAirMeta.value = it }
                    data.hushGramMeta?.let { _hushGramMeta.value = it }

                    recomputeAllStats()
                    persistWorkspaceIfAuto()
                    PerformanceDiagnosticsManager.finishJob(jobId, success = true)
                    _operationProgress.value = OperationProgressState(
                        isActive = false,
                        stage = ProcessingStage.COMPLETED,
                        toolId = "backup_file_maker",
                        detail = "Loaded ${data.flags.size} flags (${data.detectedFormat.badge})",
                        progress = 1f
                    )
                    _events.emit(BackupMakerUiEvent.Toast("Imported ${data.flags.size} flags from ${desc.displayName}"))
                } else {
                    PerformanceDiagnosticsManager.finishJob(jobId, success = false)
                    _operationProgress.value = null
                    _events.emit(BackupMakerUiEvent.Toast("Import failed: ${res.exceptionOrNull()?.message}"))
                }
            } catch (ce: CancellationException) {
                PerformanceDiagnosticsManager.finishJob(jobId, success = false, cancelled = true)
                _operationProgress.value = null
            } catch (t: Throwable) {
                PerformanceDiagnosticsManager.finishJob(jobId, success = false)
                _operationProgress.value = null
                _events.emit(BackupMakerUiEvent.Toast("Import error: ${t.message}"))
            }
        }
    }

    fun importMetadataFromTemplateUri(
        uri: Uri,
        fallbackName: String,
        targetFormat: BackupMakerExportFormat
    ) {
        viewModelScope.launch {
            try {
                val app = getApplication<Application>()
                val desc = withContext(Dispatchers.IO) {
                    StreamingJsonIo.querySafFileDescriptor(app, uri, fallbackName)
                }
                val parsed = withContext(Dispatchers.IO) {
                    app.contentResolver.openInputStream(uri)?.use { stream ->
                        BackupFileMakerEngine.extractMetadataFromStream(stream, desc.displayName, targetFormat)
                    } ?: Result.failure(IllegalStateException("Cannot open metadata template."))
                }
                if (parsed.isSuccess) {
                    val m = parsed.getOrThrow()
                    when (targetFormat) {
                        BackupMakerExportFormat.IBACKUP -> m.iBackupMeta?.let { _iBackupMeta.value = it }
                        BackupMakerExportFormat.INSTA_AIR -> m.instaAirMeta?.let { _instaAirMeta.value = it }
                        BackupMakerExportFormat.HUSH_GRAM -> m.hushGramMeta?.let { _hushGramMeta.value = it }
                        BackupMakerExportFormat.STANDARD_JSON -> Unit
                    }
                    persistWorkspaceIfAuto()
                    _events.emit(BackupMakerUiEvent.Toast("Imported ${targetFormat.badge} metadata from ${desc.displayName}"))
                } else {
                    _events.emit(BackupMakerUiEvent.Toast("Metadata import failed: ${parsed.exceptionOrNull()?.message}"))
                }
            } catch (t: Throwable) {
                _events.emit(BackupMakerUiEvent.Toast("Metadata import error: ${t.message}"))
            }
        }
    }

    // --- Strictly Isolated Metadata Updates ---

    fun updateIBackupMeta(meta: MakerIBackupMetadata) {
        _iBackupMeta.value = meta
        persistWorkspaceIfAuto()
    }

    fun regenerateIBackupReleaseInfo() {
        _iBackupMeta.value = _iBackupMeta.value.copy(
            id = BackupFileMakerEngine.generatePositiveBackupId(),
            releaseId = UUID.randomUUID().toString(),
            releaseDate = BackupFileMakerEngine.nowUtcIsoTimestamp()
        )
        persistWorkspaceIfAuto()
        viewModelScope.launch { _events.emit(BackupMakerUiEvent.Toast("Generated fresh UUID, ID, and UTC release date")) }
    }

    fun updateInstaAirMeta(meta: MakerInstaAirMetadata) {
        _instaAirMeta.value = meta
        persistWorkspaceIfAuto()
    }

    fun updateHushGramMeta(meta: MakerHushGramMetadata) {
        _hushGramMeta.value = meta
        persistWorkspaceIfAuto()
    }

    // --- Metadata Presets ---

    fun saveMetadataPreset(title: String, targetFormat: BackupMakerExportFormat) {
        val cleanTitle = title.trim().ifEmpty { "${targetFormat.badge} Preset" }
        val preset = when (targetFormat) {
            BackupMakerExportFormat.IBACKUP -> MakerMetadataPreset(title = cleanTitle, targetFormat = targetFormat, iBackupMeta = _iBackupMeta.value)
            BackupMakerExportFormat.INSTA_AIR -> MakerMetadataPreset(title = cleanTitle, targetFormat = targetFormat, instaAirMeta = _instaAirMeta.value)
            BackupMakerExportFormat.HUSH_GRAM -> MakerMetadataPreset(title = cleanTitle, targetFormat = targetFormat, hushGramMeta = _hushGramMeta.value)
            BackupMakerExportFormat.STANDARD_JSON -> MakerMetadataPreset(title = cleanTitle, targetFormat = targetFormat)
        }
        val updated = listOf(preset) + _presets.value
        _presets.value = updated
        BackupFileMakerStorage.savePresets(getApplication(), updated)
        viewModelScope.launch { _events.emit(BackupMakerUiEvent.Toast("Saved preset '$cleanTitle'")) }
    }

    fun applyMetadataPreset(preset: MakerMetadataPreset) {
        when (preset.targetFormat) {
            BackupMakerExportFormat.IBACKUP -> preset.iBackupMeta?.let { _iBackupMeta.value = it }
            BackupMakerExportFormat.INSTA_AIR -> preset.instaAirMeta?.let { _instaAirMeta.value = it }
            BackupMakerExportFormat.HUSH_GRAM -> preset.hushGramMeta?.let { _hushGramMeta.value = it }
            BackupMakerExportFormat.STANDARD_JSON -> Unit
        }
        persistWorkspaceIfAuto()
        viewModelScope.launch { _events.emit(BackupMakerUiEvent.Toast("Applied '${preset.title}'")) }
    }

    fun deleteMetadataPreset(id: String) {
        val updated = _presets.value.filterNot { it.id == id }
        _presets.value = updated
        BackupFileMakerStorage.savePresets(getApplication(), updated)
    }

    fun exportPresetsToUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val payload = BackupFileMakerStorage.encodePresetsJson(_presets.value)
                withContext(Dispatchers.IO) {
                    StreamingJsonIo.writeTextToUriStreaming(getApplication(), uri, payload, "backup_file_maker")
                }
                _events.emit(BackupMakerUiEvent.Toast("Exported ${_presets.value.size} presets"))
            } catch (t: Throwable) {
                _events.emit(BackupMakerUiEvent.Toast("Preset export failed: ${t.message}"))
            }
        }
    }

    fun importPresetsFromUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val (_, raw) = withContext(Dispatchers.IO) {
                    StreamingJsonIo.readUriTextStreaming(getApplication(), uri, "backup_file_maker")
                }
                val parsed = BackupFileMakerStorage.decodePresetsJson(raw)
                if (parsed.isEmpty()) {
                    _events.emit(BackupMakerUiEvent.Toast("No valid presets found in file"))
                    return@launch
                }
                val merged = (parsed + _presets.value).distinctBy { it.id }.take(40)
                _presets.value = merged
                BackupFileMakerStorage.savePresets(getApplication(), merged)
                _events.emit(BackupMakerUiEvent.Toast("Imported ${parsed.size} presets"))
            } catch (t: Throwable) {
                _events.emit(BackupMakerUiEvent.Toast("Preset import failed: ${t.message}"))
            }
        }
    }

    // --- Selection Controls ---

    fun toggleSelectFlag(flagId: String) {
        val next = _selectedFlagIds.value.toMutableSet()
        if (!next.add(flagId)) next.remove(flagId)
        _selectedFlagIds.value = next
        recomputeAllStats()
    }

    fun toggleSelectSubFlag(parentId: String, subId: String) {
        val map = _selectedSubFlagIdsByParent.value.toMutableMap()
        val cur = (map[parentId] ?: emptySet()).toMutableSet()
        if (!cur.add(subId)) cur.remove(subId)
        if (cur.isEmpty()) map.remove(parentId) else map[parentId] = cur
        _selectedSubFlagIdsByParent.value = map
        recomputeAllStats()
    }

    fun selectAllUniversalFlags() {
        _selectedFlagIds.value = _flags.value.map { it.id }.toSet()
        recomputeAllStats()
    }

    fun deselectAllUniversalFlags() {
        _selectedFlagIds.value = emptySet()
        _selectedSubFlagIdsByParent.value = emptyMap()
        recomputeAllStats()
    }

    fun invertSelection() {
        val all = _flags.value.map { it.id }.toSet()
        _selectedFlagIds.value = all - _selectedFlagIds.value
        recomputeAllStats()
    }

    fun selectCategoryFlags(category: String, includeSubFlags: Boolean = false) {
        val matching = if (category == "See All Flags") _flags.value else _flags.value.filter {
            it.category.equals(category, ignoreCase = true)
        }
        val ids = matching.map { it.id }.toSet()
        _selectedFlagIds.value = _selectedFlagIds.value + ids
        if (includeSubFlags) {
            val subMap = _selectedSubFlagIdsByParent.value.toMutableMap()
            for (f in matching) {
                if (f.subFlags.isNotEmpty()) subMap[f.id] = f.subFlags.map { it.id }.toSet()
            }
            _selectedSubFlagIdsByParent.value = subMap
        }
        recomputeAllStats()
        viewModelScope.launch { _events.emit(BackupMakerUiEvent.Toast("Selected ${ids.size} $category flags")) }
    }

    fun deselectCategoryFlags(category: String) {
        val matchingIds = (if (category == "See All Flags") _flags.value else _flags.value.filter {
            it.category.equals(category, ignoreCase = true)
        }).map { it.id }.toSet()
        _selectedFlagIds.value = _selectedFlagIds.value - matchingIds
        val subMap = _selectedSubFlagIdsByParent.value.toMutableMap()
        matchingIds.forEach { subMap.remove(it) }
        _selectedSubFlagIdsByParent.value = subMap
        recomputeAllStats()
    }

    fun selectByNumberRange(fromNum: Int, toNum: Int, applyCategoryFilter: Boolean = true, replaceExisting: Boolean = true) {
        val lo = minOf(fromNum, toNum)
        val hi = maxOf(fromNum, toNum)
        val cat = _categoryFilter.value
        val scoped = if (applyCategoryFilter && cat != "See All Flags") {
            _flags.value.filter { it.category.equals(cat, ignoreCase = true) }
        } else {
            _flags.value
        }
        val ids = scoped.filter { it.sequenceNumber in lo..hi }.map { it.id }.toSet()
        _selectedFlagIds.value = if (replaceExisting) ids else (_selectedFlagIds.value + ids)
        recomputeAllStats()
        viewModelScope.launch { _events.emit(BackupMakerUiEvent.Toast("Selected ${ids.size} flags (#$lo–#$hi)")) }
    }

    fun toggleCategorySelection(cat: String) {
        val next = _selectedCategories.value.toMutableSet()
        if (!next.add(cat)) next.remove(cat)
        _selectedCategories.value = next
    }

    // --- Flag Toggling, Individual Editing & Bulk Editing ---

    /**
     * Toggling the Universal Flag switch NEVER overwrites subflag values!
     */
    fun toggleUniversalSwitch(flagId: String) {
        pushUndoSnapshot()
        val now = System.currentTimeMillis()
        _flags.value = _flags.value.map { f ->
            if (f.id == flagId) {
                val nextEnabled = !f.isEnabled
                f.copy(
                    isEnabled = nextEnabled,
                    isModified = nextEnabled != f.originalIsEnabled || f.isModified,
                    lastEditedAt = now
                )
            } else f
        }
        recomputeAllStats()
        persistWorkspaceIfAuto()
    }

    /**
     * Explicit user-triggered bulk action on one parent flag's subflags.
     */
    fun setAllSubFlagsInParent(flagId: String, newValue: String) {
        pushUndoSnapshot()
        val now = System.currentTimeMillis()
        val vType = BackupFileMakerEngine.inferValueType(newValue)
        _flags.value = _flags.value.map { f ->
            if (f.id == flagId) {
                val nextSubs = f.subFlags.map { s ->
                    s.copy(
                        value = newValue,
                        valueType = vType,
                        isIncluded = true,
                        isModified = newValue != s.originalValue || s.isModified
                    )
                }
                f.copy(subFlags = nextSubs, isModified = true, lastEditedAt = now)
            } else f
        }
        recomputeAllStats()
        persistWorkspaceIfAuto()
    }

    fun toggleSingleSubFlagBoolean(flagId: String, subFlagId: String) {
        pushUndoSnapshot()
        val now = System.currentTimeMillis()
        _flags.value = _flags.value.map { f ->
            if (f.id != flagId) f
            else {
                val nextSubs = f.subFlags.map { s ->
                    if (s.id != subFlagId) s
                    else {
                        val flipped = if (s.value.equals("true", ignoreCase = true)) "false" else "true"
                        s.copy(
                            value = flipped,
                            valueType = BackupFileMakerEngine.inferValueType(flipped),
                            isModified = flipped != s.originalValue || s.isModified
                        )
                    }
                }
                f.copy(isEnabled = true, subFlags = nextSubs, isModified = true, lastEditedAt = now)
            }
        }
        recomputeAllStats()
        persistWorkspaceIfAuto()
    }

    fun saveEditedFlag(editedFlag: MakerUniversalFlag) {
        pushUndoSnapshot()
        val now = System.currentTimeMillis()
        val before = _flags.value.firstOrNull { it.id == editedFlag.id }
        val cleanSubs = editedFlag.subFlags.mapIndexed { idx, s ->
            s.copy(
                number = idx + 1,
                valueType = BackupFileMakerEngine.inferValueType(s.value),
                isUnknown = s.name.isBlank() || s.name.startsWith("Unknown"),
                isModified = s.value != s.originalValue || s.code != s.originalCode || s.name != s.originalName || s.isIncluded != s.originalIsIncluded || s.isModified
            )
        }
        val finalized = editedFlag.copy(
            code = editedFlag.code.trim(),
            name = editedFlag.name.trim(),
            rawBackupKey = if (editedFlag.code.trim().all { it.isDigit() } && editedFlag.code.isNotBlank()) "${editedFlag.code.trim()}:" else editedFlag.rawBackupKey,
            subFlags = cleanSubs,
            isModified = true,
            lastEditedAt = now,
            isUnknown = editedFlag.name.isBlank() || editedFlag.name.startsWith("Unknown")
        )
        _flags.value = _flags.value.map { if (it.id == finalized.id) finalized else it }
        if (before != null) {
            val diffs = BackupFileMakerEngine.computeChangeRecords(before, finalized)
            if (diffs.isNotEmpty()) {
                _changeHistory.value = (diffs + _changeHistory.value).take(250)
            }
        }
        recomputeAllStats()
        persistWorkspaceIfAuto()
        viewModelScope.launch { _events.emit(BackupMakerUiEvent.Toast("Saved ${finalized.name}")) }
    }

    fun addCustomUniversalFlag(
        code: String,
        name: String,
        category: String,
        isEnabled: Boolean,
        initialSubs: List<MakerSubFlag>
    ) {
        val cleanCode = code.trim()
        val cleanName = name.trim()
        if (cleanCode.isEmpty() && cleanName.isEmpty()) {
            viewModelScope.launch { _events.emit(BackupMakerUiEvent.Toast("Enter a flag code or name")) }
            return
        }
        pushUndoSnapshot()
        val nextSeq = (_flags.value.maxOfOrNull { it.sequenceNumber } ?: 0) + 1
        val numberedSubs = initialSubs.mapIndexed { idx, s ->
            s.copy(
                number = idx + 1,
                valueType = BackupFileMakerEngine.inferValueType(s.value),
                isModified = true
            )
        }
        val detectedCat = category.trim().ifEmpty {
            if (cleanName.isNotEmpty()) MetaConfigParser.detectCategory(cleanName) else "Other"
        }
        val entry = MakerUniversalFlag(
            sequenceNumber = nextSeq,
            code = cleanCode,
            name = cleanName.ifEmpty { "Unknown ($cleanCode)" },
            category = detectedCat,
            isEnabled = isEnabled,
            subFlags = numberedSubs,
            rawBackupKey = if (cleanCode.isNotEmpty() && cleanCode.all { it.isDigit() }) "$cleanCode:" else cleanName,
            originalSubFlags = numberedSubs,
            isUnknown = cleanName.isEmpty(),
            isModified = true,
            isCustomAdded = true,
            lastEditedAt = System.currentTimeMillis()
        )
        _flags.value = listOf(entry) + _flags.value
        recomputeAllStats()
        persistWorkspaceIfAuto()
        viewModelScope.launch { _events.emit(BackupMakerUiEvent.Toast("Added custom universal flag ${entry.name}")) }
    }

    fun removeUniversalFlag(flagId: String) {
        pushUndoSnapshot()
        _flags.value = _flags.value.filterNot { it.id == flagId }
        _selectedFlagIds.value = _selectedFlagIds.value - flagId
        recomputeAllStats()
        persistWorkspaceIfAuto()
    }

    fun duplicateFlagEntry(flag: MakerUniversalFlag) {
        pushUndoSnapshot()
        val nextSeq = (_flags.value.maxOfOrNull { it.sequenceNumber } ?: 0) + 1
        val subsCopy = flag.subFlags.mapIndexed { idx, s -> s.copy(id = UUID.randomUUID().toString(), number = idx + 1) }
        val dup = flag.copy(
            id = UUID.randomUUID().toString(),
            sequenceNumber = nextSeq,
            name = "${flag.name}_copy",
            subFlags = subsCopy,
            originalSubFlags = subsCopy,
            isModified = true,
            lastEditedAt = System.currentTimeMillis()
        )
        _flags.value = _flags.value + dup
        recomputeAllStats()
        persistWorkspaceIfAuto()
    }

    fun toggleFavoriteFlag(flagId: String) {
        _flags.value = _flags.value.map {
            if (it.id == flagId) it.copy(isFavorite = !it.isFavorite) else it
        }
    }

    fun restoreSingleFlagOriginal(flagId: String) {
        pushUndoSnapshot()
        _flags.value = _flags.value.map {
            if (it.id == flagId) BackupFileMakerEngine.restoreOriginalFlag(it) else it
        }
        recomputeAllStats()
        persistWorkspaceIfAuto()
        viewModelScope.launch { _events.emit(BackupMakerUiEvent.Toast("Restored original values")) }
    }

    fun restoreAllModifiedToOriginal() {
        pushUndoSnapshot()
        _flags.value = _flags.value.map {
            if (it.isModified || it.subFlags.any { s -> s.isModified }) BackupFileMakerEngine.restoreOriginalFlag(it) else it
        }
        recomputeAllStats()
        persistWorkspaceIfAuto()
        viewModelScope.launch { _events.emit(BackupMakerUiEvent.Toast("Restored all modified flags to original state")) }
    }

    fun bulkSetSelectedUniversalSwitch(enabled: Boolean) {
        val sel = _selectedFlagIds.value
        if (sel.isEmpty()) {
            viewModelScope.launch { _events.emit(BackupMakerUiEvent.Toast("Select flags first")) }
            return
        }
        pushUndoSnapshot()
        val now = System.currentTimeMillis()
        _flags.value = _flags.value.map { f ->
            if (sel.contains(f.id)) f.copy(isEnabled = enabled, isModified = true, lastEditedAt = now) else f
        }
        recomputeAllStats()
        persistWorkspaceIfAuto()
        viewModelScope.launch {
            _events.emit(BackupMakerUiEvent.Toast("${if (enabled) "Enabled" else "Disabled"} ${sel.size} universal flags (subflags preserved)"))
        }
    }

    fun bulkSetSelectedSubFlagValue(newValue: String) {
        val sel = _selectedFlagIds.value
        if (sel.isEmpty()) {
            viewModelScope.launch { _events.emit(BackupMakerUiEvent.Toast("Select parent flags first")) }
            return
        }
        pushUndoSnapshot()
        val now = System.currentTimeMillis()
        val vType = BackupFileMakerEngine.inferValueType(newValue)
        _flags.value = _flags.value.map { f ->
            if (!sel.contains(f.id)) f
            else {
                val nextSubs = f.subFlags.map { s ->
                    s.copy(value = newValue, valueType = vType, isIncluded = true, isModified = true)
                }
                f.copy(subFlags = nextSubs, isModified = true, lastEditedAt = now)
            }
        }
        recomputeAllStats()
        persistWorkspaceIfAuto()
        viewModelScope.launch { _events.emit(BackupMakerUiEvent.Toast("Updated subflags in ${sel.size} flags to '$newValue'")) }
    }

    fun applyBulkFindAndReplace(
        findText: String,
        replaceText: String,
        onlySelected: Boolean,
        inNames: Boolean,
        inCodes: Boolean,
        inValues: Boolean,
        inSubFlags: Boolean
    ) {
        if (findText.isEmpty()) return
        pushUndoSnapshot()
        val targetSet = if (onlySelected) _selectedFlagIds.value else null
        val (updated, count) = BackupFileMakerEngine.applyFindAndReplace(
            flags = _flags.value,
            targetIds = targetSet,
            findText = findText,
            replaceText = replaceText,
            inNames = inNames,
            inCodes = inCodes,
            inValues = inValues,
            inSubFlags = inSubFlags
        )
        _flags.value = updated
        recomputeAllStats()
        persistWorkspaceIfAuto()
        viewModelScope.launch { _events.emit(BackupMakerUiEvent.Toast("Updated $count flags via Find & Replace")) }
    }

    // --- Undo / Redo ---

    private fun pushUndoSnapshot() {
        undoStack.addFirst(
            MakerUndoSnapshot(
                flags = _flags.value,
                iBackupMeta = _iBackupMeta.value,
                instaAirMeta = _instaAirMeta.value,
                hushGramMeta = _hushGramMeta.value,
                qeOverridesRawJson = _qeOverridesRawJson.value,
                selectedFlagIds = _selectedFlagIds.value
            )
        )
        if (undoStack.size > 20) undoStack.removeLast()
        redoStack.clear()
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = false
    }

    fun undo() {
        val snap = undoStack.removeFirstOrNull() ?: return
        redoStack.addFirst(
            MakerUndoSnapshot(
                flags = _flags.value,
                iBackupMeta = _iBackupMeta.value,
                instaAirMeta = _instaAirMeta.value,
                hushGramMeta = _hushGramMeta.value,
                qeOverridesRawJson = _qeOverridesRawJson.value,
                selectedFlagIds = _selectedFlagIds.value
            )
        )
        applySnapshot(snap)
    }

    fun redo() {
        val snap = redoStack.removeFirstOrNull() ?: return
        undoStack.addFirst(
            MakerUndoSnapshot(
                flags = _flags.value,
                iBackupMeta = _iBackupMeta.value,
                instaAirMeta = _instaAirMeta.value,
                hushGramMeta = _hushGramMeta.value,
                qeOverridesRawJson = _qeOverridesRawJson.value,
                selectedFlagIds = _selectedFlagIds.value
            )
        )
        applySnapshot(snap)
    }

    private fun applySnapshot(snap: MakerUndoSnapshot) {
        _flags.value = snap.flags
        _iBackupMeta.value = snap.iBackupMeta
        _instaAirMeta.value = snap.instaAirMeta
        _hushGramMeta.value = snap.hushGramMeta
        _qeOverridesRawJson.value = snap.qeOverridesRawJson
        _selectedFlagIds.value = snap.selectedFlagIds
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
        recomputeAllStats()
        persistWorkspaceIfAuto()
    }

    // --- Workspaces & Drafts ---

    fun manualSaveWorkspace() {
        saveCurrentWorkspaceNow()
        viewModelScope.launch { _events.emit(BackupMakerUiEvent.Toast("Saved workspace '${_workspaceName.value}'")) }
    }

    private fun persistWorkspaceIfAuto() {
        if (_autoSaveEnabled.value) saveCurrentWorkspaceNow()
    }

    private fun saveCurrentWorkspaceNow() {
        val app = getApplication<Application>()
        val currentList = _flags.value
        val summary = BackupMakerWorkspaceSummary(
            id = _workspaceId.value,
            name = _workspaceName.value,
            mappingChoice = _mappingChoice.value,
            sourceLabel = _sourceLabel.value,
            universalCount = currentList.size,
            enabledCount = currentList.count { it.isEnabled },
            modifiedCount = currentList.count { it.isModified },
            updatedAt = System.currentTimeMillis()
        )
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                BackupFileMakerStorage.saveWorkspacePayload(
                    context = app,
                    summary = summary,
                    iBackupMeta = _iBackupMeta.value,
                    instaAirMeta = _instaAirMeta.value,
                    hushGramMeta = _hushGramMeta.value,
                    qeOverridesRawJson = _qeOverridesRawJson.value,
                    preservedExtraEntries = _preservedExtraEntries.value,
                    flags = currentList,
                    selectedFlagIds = _selectedFlagIds.value
                )
                _workspaces.value = BackupFileMakerStorage.loadWorkspaceSummaries(app)
                _lastSavedTimestamp.value = System.currentTimeMillis()
            }
        }
    }

    fun restoreRecoverySession() {
        val activeId = BackupFileMakerStorage.getActiveWorkspaceId(getApplication())
        switchWorkspace(activeId)
        _hasRecoverySession.value = false
    }

    fun dismissRecoverySession() {
        _hasRecoverySession.value = false
    }

    fun createNewWorkspace(name: String) {
        saveCurrentWorkspaceNow()
        val newId = "ws_${UUID.randomUUID().toString().take(8)}"
        _workspaceId.value = newId
        _workspaceName.value = name.trim().ifEmpty { "Workspace ${_workspaces.value.size + 1}" }
        _instaAirMeta.value = MakerInstaAirMetadata()
        _hushGramMeta.value = MakerHushGramMetadata()
        _iBackupMeta.value = MakerIBackupMetadata(releaseDate = BackupFileMakerEngine.nowUtcIsoTimestamp())
        createEmptyBackupWorkspace(_workspaceName.value)
    }

    fun switchWorkspace(id: String) {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                BackupFileMakerStorage.loadWorkspacePayload(getApplication(), id)
            } ?: return@launch
            _workspaceId.value = loaded.summary.id
            _workspaceName.value = loaded.summary.name
            _mappingChoice.value = loaded.summary.mappingChoice
            _sourceLabel.value = loaded.summary.sourceLabel
            _iBackupMeta.value = loaded.iBackupMeta
            _instaAirMeta.value = loaded.instaAirMeta
            _hushGramMeta.value = loaded.hushGramMeta
            _qeOverridesRawJson.value = loaded.qeOverridesRawJson
            _preservedExtraEntries.value = loaded.preservedExtraEntries
            _flags.value = loaded.flags
            _selectedFlagIds.value = loaded.selectedFlagIds
            BackupFileMakerStorage.setActiveWorkspaceId(getApplication(), id)
            recomputeAllStats()
            _events.emit(BackupMakerUiEvent.Toast("Switched to '${loaded.summary.name}'"))
        }
    }

    fun deleteWorkspace(id: String) {
        BackupFileMakerStorage.deleteWorkspace(getApplication(), id)
        _workspaces.value = BackupFileMakerStorage.loadWorkspaceSummaries(getApplication())
    }

    fun saveDraft(draftName: String) {
        val subset = _flags.value.filter { it.isEnabled || it.isModified || it.wasInTemplate }.take(500)
        val draft = BackupMakerDraft(
            name = draftName.trim().ifEmpty { "${_workspaceName.value} Draft" },
            sourceLabel = _sourceLabel.value,
            iBackupMeta = _iBackupMeta.value,
            instaAirMeta = _instaAirMeta.value,
            hushGramMeta = _hushGramMeta.value,
            qeOverridesRawJson = _qeOverridesRawJson.value,
            modifiedFlagsPayload = BackupFileMakerStorage.encodeFlagsSubsetJson(subset),
            universalCount = subset.size,
            enabledCount = subset.count { it.isEnabled }
        )
        val updated = listOf(draft) + _drafts.value
        _drafts.value = updated
        BackupFileMakerStorage.saveDrafts(getApplication(), updated)
        viewModelScope.launch { _events.emit(BackupMakerUiEvent.Toast("Saved draft '${draft.name}'")) }
    }

    fun restoreDraft(draft: BackupMakerDraft) {
        pushUndoSnapshot()
        _iBackupMeta.value = draft.iBackupMeta
        _instaAirMeta.value = draft.instaAirMeta
        _hushGramMeta.value = draft.hushGramMeta
        _qeOverridesRawJson.value = draft.qeOverridesRawJson
        val decoded = BackupFileMakerStorage.decodeFlagsSubsetJson(draft.modifiedFlagsPayload)
        if (decoded.isNotEmpty()) {
            _flags.value = decoded
        }
        recomputeAllStats()
        viewModelScope.launch { _events.emit(BackupMakerUiEvent.Toast("Restored draft '${draft.name}'")) }
    }

    fun deleteDraft(draftId: String) {
        val updated = _drafts.value.filterNot { it.id == draftId }
        _drafts.value = updated
        BackupFileMakerStorage.saveDrafts(getApplication(), updated)
    }

    // --- Validation, Previews, Export & Reports ---

    fun getScopedFlags(scope: BackupExportScope = _exportScope.value): List<MakerUniversalFlag> {
        return BackupFileMakerEngine.scopedFlagsForExport(
            allFlags = _flags.value,
            scope = scope,
            selectedFlagIds = _selectedFlagIds.value,
            selectedCategories = _selectedCategories.value,
            selectedSubFlagIdsByParent = _selectedSubFlagIdsByParent.value,
            singleCategory = _categoryFilter.value
        )
    }

    fun validateFormat(
        format: BackupMakerExportFormat,
        scope: BackupExportScope = _exportScope.value
    ): MakerValidationReport {
        val scoped = getScopedFlags(scope)
        return BackupFileMakerEngine.validateFormat(
            format = format,
            flagsToExport = scoped,
            iBackupMeta = _iBackupMeta.value,
            instaAirMeta = _instaAirMeta.value,
            hushGramMeta = _hushGramMeta.value,
            qeOverridesCount = _qeOverridesCount.value
        )
    }

    fun buildPreviewText(
        format: BackupMakerExportFormat = _previewFormat.value,
        scope: BackupExportScope = _exportScope.value,
        maxFlags: Int = 40
    ): String {
        val scoped = getScopedFlags(scope)
        return BackupFileMakerEngine.buildLivePreview(
            format = format,
            flagsToExport = scoped,
            iBackupMeta = _iBackupMeta.value,
            instaAirMeta = _instaAirMeta.value,
            hushGramMeta = _hushGramMeta.value,
            qeOverridesRawJson = _qeOverridesRawJson.value,
            maxFlagsInPreview = maxFlags
        )
    }

    fun buildReportText(kind: String): String {
        return when (kind) {
            "analysis" -> BackupFileMakerEngine.buildAnalysisReportJson(_flags.value, _dashboardStats.value, _categoryStats.value)
            "validation" -> BackupFileMakerEngine.buildValidationReportJson(validateFormat(_previewFormat.value))
            "unknown" -> BackupFileMakerEngine.buildUnknownReportJson(_flags.value)
            "duplicates" -> BackupFileMakerEngine.buildDuplicatesReportJson(_flags.value)
            else -> buildPreviewText(_previewFormat.value, _exportScope.value)
        }
    }

    fun exportBackupToUri(
        uri: Uri,
        fileName: String,
        format: BackupMakerExportFormat,
        scope: BackupExportScope = _exportScope.value
    ) {
        val validation = validateFormat(format, scope)
        if (!validation.isValid) {
            val firstErr = validation.issues.firstOrNull()?.message ?: "Validation failed"
            viewModelScope.launch { _events.emit(BackupMakerUiEvent.Toast(firstErr)) }
            return
        }
        activeExportJob?.cancel(CancellationException("Replaced by newer export"))
        val jobId = PerformanceDiagnosticsManager.startJob(
            toolId = "backup_file_maker",
            title = "Export $fileName",
            stage = ProcessingStage.GENERATING_OUTPUT
        )
        activeExportJob = viewModelScope.launch {
            _operationProgress.value = OperationProgressState(
                isActive = true,
                stage = ProcessingStage.GENERATING_OUTPUT,
                toolId = "backup_file_maker",
                detail = "Writing ${format.badge} ($fileName)...",
                jobId = jobId
            )
            try {
                val app = getApplication<Application>()
                val scoped = withContext(Dispatchers.Default) { getScopedFlags(scope) }
                val iMeta = _iBackupMeta.value
                val airMeta = _instaAirMeta.value
                val hushMeta = _hushGramMeta.value
                val qeRaw = _qeOverridesRawJson.value
                val extras = _preservedExtraEntries.value

                withContext(Dispatchers.IO) {
                    StreamingJsonIo.writeToUriStreaming(app, uri, "backup_file_maker") { sink ->
                        BackupFileMakerEngine.writeFormatToSink(
                            sink = sink,
                            format = format,
                            flagsToExport = scoped,
                            iBackupMeta = iMeta,
                            instaAirMeta = airMeta,
                            hushGramMeta = hushMeta,
                            qeOverridesRawJson = qeRaw,
                            preservedExtraEntries = extras,
                            pretty = true
                        )
                    }
                }
                val snapshotText = if (scoped.size <= 250) {
                    withContext(Dispatchers.Default) {
                        BackupFileMakerEngine.serializeFormatToString(
                            format, scoped, iMeta, airMeta, hushMeta, qeRaw, extras, pretty = false
                        )
                    }
                } else ""

                val entry = BackupMakerExportHistoryEntry(
                    fileName = fileName,
                    format = format,
                    scope = scope,
                    universalCount = scoped.size,
                    subFlagCount = scoped.sumOf { f -> f.subFlags.count { it.isIncluded } },
                    byteSize = snapshotText.length.toLong(),
                    snapshotPayload = snapshotText
                )
                val updatedHistory = listOf(entry) + _exportHistory.value
                _exportHistory.value = updatedHistory
                BackupFileMakerStorage.saveExportHistory(app, updatedHistory)

                PerformanceDiagnosticsManager.finishJob(jobId, success = true)
                _operationProgress.value = OperationProgressState(
                    isActive = false,
                    stage = ProcessingStage.COMPLETED,
                    toolId = "backup_file_maker",
                    detail = "Saved $fileName (${scoped.size} universal flags)",
                    progress = 1f
                )
                _events.emit(BackupMakerUiEvent.Toast("Saved $fileName (${scoped.size} flags)"))
            } catch (ce: CancellationException) {
                PerformanceDiagnosticsManager.finishJob(jobId, success = false, cancelled = true)
                _operationProgress.value = null
            } catch (t: Throwable) {
                PerformanceDiagnosticsManager.finishJob(jobId, success = false)
                _operationProgress.value = null
                _events.emit(BackupMakerUiEvent.Toast("Export failed: ${t.message}"))
            }
        }
    }

    fun restoreFromExportHistory(entry: BackupMakerExportHistoryEntry) {
        if (entry.snapshotPayload.isBlank()) {
            viewModelScope.launch { _events.emit(BackupMakerUiEvent.Toast("Large export snapshots are not stored inline; import the exported file directly.")) }
            return
        }
        viewModelScope.launch {
            val res = withContext(Dispatchers.Default) {
                val idx = cachedMappingIndex
                entry.snapshotPayload.byteInputStream().use {
                    BackupFileMakerEngine.parseTemplateStream(it, entry.fileName, idx)
                }
            }
            if (res.isSuccess) {
                val data = res.getOrThrow()
                pushUndoSnapshot()
                _flags.value = data.flags
                data.iBackupMeta?.let { _iBackupMeta.value = it }
                data.instaAirMeta?.let { _instaAirMeta.value = it }
                data.hushGramMeta?.let { _hushGramMeta.value = it }
                _qeOverridesRawJson.value = data.qeOverridesRawJson
                recomputeAllStats()
                _events.emit(BackupMakerUiEvent.Toast("Restored ${entry.fileName} from history"))
            }
        }
    }

    fun exportTextReportToUri(uri: Uri, reportKind: String) {
        viewModelScope.launch {
            try {
                val text = withContext(Dispatchers.Default) { buildReportText(reportKind) }
                withContext(Dispatchers.IO) {
                    StreamingJsonIo.writeTextToUriStreaming(getApplication(), uri, text, "backup_file_maker")
                }
                _events.emit(BackupMakerUiEvent.Toast("Exported $reportKind report"))
            } catch (t: Throwable) {
                _events.emit(BackupMakerUiEvent.Toast("Report export failed: ${t.message}"))
            }
        }
    }

    fun shareCurrentBackupPreview() {
        viewModelScope.launch {
            val preview = withContext(Dispatchers.Default) {
                buildPreviewText(_previewFormat.value, _exportScope.value, maxFlags = 200)
            }
            _events.emit(BackupMakerUiEvent.Share("Backup Preview (${_previewFormat.value.badge})", preview))
        }
    }

    private fun recomputeAllStats() {
        statsJob?.cancel()
        val currentFlags = _flags.value
        val selIds = _selectedFlagIds.value
        val selSubs = _selectedSubFlagIdsByParent.value
        val qeCnt = _qeOverridesCount.value
        statsJob = viewModelScope.launch(Dispatchers.Default) {
            val stats = BackupFileMakerEngine.computeDashboardStats(currentFlags, selIds, selSubs, qeCnt)
            val catStats = BackupFileMakerEngine.computeCategoryStats(currentFlags, selIds)
            _dashboardStats.value = stats
            _categoryStats.value = catStats
        }
    }
}
