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
import com.example.model.MakerDirectSubFlagMatch
import com.example.model.MakerEntryChangeRecord
import com.example.model.MakerFilterOption
import com.example.model.MakerHushGramMetadata
import com.example.model.MakerIBackupMetadata
import com.example.model.MakerInstaAirMetadata
import com.example.model.MakerMetadataPreset
import com.example.model.MakerPreviewState
import com.example.model.MakerSearchTarget
import com.example.model.MakerSortOrder
import com.example.model.MakerSubFlag
import com.example.model.MakerUniversalFlag
import com.example.model.MakerValidationReport
import com.example.model.MakerValueType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.UUID

sealed interface BackupMakerUiEvent {
    data class Toast(val message: String) : BackupMakerUiEvent
    data class Share(val title: String, val text: String) : BackupMakerUiEvent
}

data class MakerReportPreviewState(
    val kind: String,
    val title: String,
    val content: String = "",
    val isLoading: Boolean = false
)

private sealed interface MakerUndoEntry {
    data class SingleFlagDelta(
        val index: Int,
        val before: MakerUniversalFlag,
        val after: MakerUniversalFlag
    ) : MakerUndoEntry

    data class FullSnapshot(
        val flags: List<MakerUniversalFlag>,
        val iBackupMeta: MakerIBackupMetadata,
        val instaAirMeta: MakerInstaAirMetadata,
        val hushGramMeta: MakerHushGramMetadata,
        val qeOverridesRawJson: String,
        val selectedFlagIds: Set<String>
    ) : MakerUndoEntry
}

private data class MakerFilterRequest(
    val version: Long,
    val query: String,
    val searchTarget: MakerSearchTarget,
    val filterOption: MakerFilterOption,
    val categoryFilter: String,
    val sortOrder: MakerSortOrder,
    val selectedOnlyTrigger: Set<String>
)

private data class MakerValidationTrigger(
    val activeSection: BackupMakerSection,
    val exportScope: BackupExportScope,
    val categoryFilter: String,
    val iBackupMeta: MakerIBackupMetadata,
    val instaAirMeta: MakerInstaAirMetadata,
    val hushGramMeta: MakerHushGramMetadata,
    val qeCount: Int,
    val statsVersion: MakerDashboardStats,
    val selectedFlagCount: Int,
    val selectedCatCount: Int
)

private data class MakerPreviewTrigger(
    val activeSection: BackupMakerSection,
    val previewFormat: BackupMakerExportFormat,
    val exportScope: BackupExportScope,
    val categoryFilter: String,
    val iBackupMeta: MakerIBackupMetadata,
    val instaAirMeta: MakerInstaAirMetadata,
    val hushGramMeta: MakerHushGramMetadata,
    val qeRaw: String,
    val statsVersion: MakerDashboardStats,
    val selectedFlagCount: Int
)

@OptIn(FlowPreview::class)
class BackupFileMakerViewModel(application: Application) : AndroidViewModel(application) {

    private val _events = MutableSharedFlow<BackupMakerUiEvent>(extraBufferCapacity = 16)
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

    private val _directSubFlagMatches = MutableStateFlow<List<MakerDirectSubFlagMatch>>(emptyList())
    val directSubFlagMatches: StateFlow<List<MakerDirectSubFlagMatch>> = _directSubFlagMatches.asStateFlow()

    private val _displayedFlags = MutableStateFlow<List<MakerUniversalFlag>>(emptyList())
    val displayedFlags: StateFlow<List<MakerUniversalFlag>> = _displayedFlags.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchHistory = MutableStateFlow<List<String>>(emptyList())
    val searchHistory: StateFlow<List<String>> = _searchHistory.asStateFlow()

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

    private val _expandedCategoryNames = MutableStateFlow<Set<String>>(emptySet())
    val expandedCategoryNames: StateFlow<Set<String>> = _expandedCategoryNames.asStateFlow()

    private val _categoryPreviewLimits = MutableStateFlow<Map<String, Int>>(emptyMap())
    val categoryPreviewLimits: StateFlow<Map<String, Int>> = _categoryPreviewLimits.asStateFlow()

    private val _categoryFlagsByCat = MutableStateFlow<Map<String, List<MakerUniversalFlag>>>(emptyMap())
    val categoryFlagsByCat: StateFlow<Map<String, List<MakerUniversalFlag>>> = _categoryFlagsByCat.asStateFlow()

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

    private val _validationReportsByFormat = MutableStateFlow<Map<BackupMakerExportFormat, MakerValidationReport>>(emptyMap())
    val validationReportsByFormat: StateFlow<Map<BackupMakerExportFormat, MakerValidationReport>> = _validationReportsByFormat.asStateFlow()

    private val _previewState = MutableStateFlow(MakerPreviewState())
    val previewState: StateFlow<MakerPreviewState> = _previewState.asStateFlow()

    private val _reportPreviewState = MutableStateFlow<MakerReportPreviewState?>(null)
    val reportPreviewState: StateFlow<MakerReportPreviewState?> = _reportPreviewState.asStateFlow()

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

    // Preserved LazyColumn scroll indices across sections & bottom-nav tab switches
    private val sectionScrollPositions = HashMap<BackupMakerSection, Pair<Int, Int>>()

    private val undoStack = ArrayDeque<MakerUndoEntry>()
    private val redoStack = ArrayDeque<MakerUndoEntry>()
    private val _structureVersion = MutableStateFlow(0L)

    @Volatile
    private var currentSearchIndex: BackupFileMakerEngine.MakerSearchIndex? = null

    private var activeLoadJob: Job? = null
    private var activeLoadIsSilentBoot: Boolean = false
    private var activeExportJob: Job? = null
    private var statsJob: Job? = null
    private var indexBuildJob: Job? = null
    private var autoSaveDebounceJob: Job? = null
    private var lastRetryAction: (() -> Unit)? = null
    private val saveMutex = Mutex()
    private val saveScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var hasPendingAutoSave: Boolean = false

    @Volatile
    private var cachedMappingIndex: MappingIndex? = null

    init {
        val app = getApplication<Application>()

        // 1. Move all disk storage reads off the main thread completely
        viewModelScope.launch(Dispatchers.IO) {
            val loadedWorkspaces = BackupFileMakerStorage.loadWorkspaceSummaries(app)
            val loadedDrafts = BackupFileMakerStorage.loadDrafts(app)
            val loadedPresets = BackupFileMakerStorage.loadPresets(app)
            val loadedHistory = BackupFileMakerStorage.loadExportHistory(app)
            val hasRecovery = BackupFileMakerStorage.hasRecoverySession(app)
            val loadedSearches = BackupFileMakerStorage.loadSearchHistory(app)
            _workspaces.value = loadedWorkspaces
            _drafts.value = loadedDrafts
            _presets.value = loadedPresets
            _exportHistory.value = loadedHistory
            _hasRecoverySession.value = hasRecovery
            _searchHistory.value = loadedSearches
        }

        // 2. Reuse already-loaded global MappingIndex if present or stream-load cleanly in background
        loadBuiltInMapping(silent = true)

        // 3. Indexed background Search / Filter pipeline (decoupled from unrelated selection state)
        viewModelScope.launch {
            val baseParams = combine(
                _structureVersion,
                _searchQuery.debounce(200),
                _searchTarget,
                _filterOption,
                _categoryFilter
            ) { ver, q, target, filter, cat ->
                MakerFilterRequest(ver, q, target, filter, cat, _sortOrder.value, emptySet())
            }.combine(_sortOrder) { req, sort ->
                req.copy(sortOrder = sort)
            }

            baseParams.combine(_selectedFlagIds) { req, selIds ->
                if (req.filterOption == MakerFilterOption.SELECTED) {
                    req.copy(selectedOnlyTrigger = selIds)
                } else {
                    req
                }
            }.distinctUntilChanged().collectLatest { req ->
                val listSnapshot = _flags.value
                val idxSnapshot = currentSearchIndex?.takeIf { it.flagsCount == listSnapshot.size }
                val selIdsSnapshot = if (req.filterOption == MakerFilterOption.SELECTED) _selectedFlagIds.value else emptySet()
                val result = withContext(Dispatchers.Default) {
                    val job = coroutineContext[Job]
                    BackupFileMakerEngine.searchAndFilterWithSubMatches(
                        flags = listSnapshot,
                        query = req.query,
                        searchTarget = req.searchTarget,
                        filterOption = req.filterOption,
                        categoryFilter = req.categoryFilter,
                        sortOrder = req.sortOrder,
                        selectedFlagIds = selIdsSnapshot,
                        searchIndex = idxSnapshot,
                        checkCancelled = { if (job?.isActive == false) throw CancellationException("Search superseded") }
                    )
                }
                _filteredFlags.value = result.universalMatches
                _directSubFlagMatches.value = result.directSubFlagMatches
            }
        }

        // 4. Async displayedFlags projection (handles SELECTED_FLAGS off main thread cleanly)
        viewModelScope.launch {
            combine(_activeSection, _filteredFlags, _selectedFlagIds) { sec, filtered, selIds ->
                Triple(sec, filtered, selIds)
            }.collectLatest { (sec, filtered, selIds) ->
                _displayedFlags.value = if (sec == BackupMakerSection.SELECTED_FLAGS) {
                    withContext(Dispatchers.Default) {
                        filtered.filter { selIds.contains(it.id) }
                    }
                } else {
                    filtered
                }
            }
        }

        // 5. Async validation reports (computed on Dispatchers.Default only when active or needed)
        viewModelScope.launch {
            val triggerFlow = combine(
                _activeSection,
                _exportScope,
                _categoryFilter,
                _iBackupMeta,
                _instaAirMeta
            ) { sec, scope, cat, ib, air ->
                MakerValidationTrigger(sec, scope, cat, ib, air, _hushGramMeta.value, _qeOverridesCount.value, _dashboardStats.value, _selectedFlagIds.value.size, _selectedCategories.value.size)
            }.combine(_hushGramMeta) { t, hg -> t.copy(hushGramMeta = hg) }
                .combine(_qeOverridesCount) { t, qec -> t.copy(qeCount = qec) }
                .combine(_dashboardStats) { t, st -> t.copy(statsVersion = st) }
                .combine(_selectedFlagIds) { t, sids -> t.copy(selectedFlagCount = sids.size) }
                .combine(_selectedCategories) { t, scats -> t.copy(selectedCatCount = scats.size) }
                .debounce(90)

            triggerFlow.collectLatest { trig ->
                if (trig.activeSection == BackupMakerSection.PREVIEW ||
                    trig.activeSection == BackupMakerSection.EXPORT ||
                    trig.activeSection == BackupMakerSection.DETAILS ||
                    _validationReportsByFormat.value.isEmpty()
                ) {
                    val computed = withContext(Dispatchers.Default) {
                        computeAllValidationReportsSnapshot()
                    }
                    _validationReportsByFormat.value = computed
                }
            }
        }

        // 6. Async Live Preview generator (computed strictly on Dispatchers.Default and only on PREVIEW tab)
        viewModelScope.launch {
            val previewTriggerFlow = combine(
                _activeSection,
                _previewFormat,
                _exportScope,
                _categoryFilter,
                _iBackupMeta
            ) { sec, fmt, scope, cat, ib ->
                MakerPreviewTrigger(sec, fmt, scope, cat, ib, _instaAirMeta.value, _hushGramMeta.value, _qeOverridesRawJson.value, _dashboardStats.value, _selectedFlagIds.value.size)
            }.combine(_instaAirMeta) { t, air -> t.copy(instaAirMeta = air) }
                .combine(_hushGramMeta) { t, hg -> t.copy(hushGramMeta = hg) }
                .combine(_qeOverridesRawJson) { t, qe -> t.copy(qeRaw = qe) }
                .combine(_dashboardStats) { t, st -> t.copy(statsVersion = st) }
                .combine(_selectedFlagIds) { t, s -> t.copy(selectedFlagCount = s.size) }
                .debounce(110)

            previewTriggerFlow.collectLatest { trig ->
                if (trig.activeSection == BackupMakerSection.PREVIEW) {
                    _previewState.value = _previewState.value.copy(isGenerating = true, error = null)
                    val built = withContext(Dispatchers.Default) {
                        runCatching {
                            val scoped = getScopedFlags(trig.exportScope)
                            val text = BackupFileMakerEngine.buildLivePreview(
                                format = trig.previewFormat,
                                flagsToExport = scoped,
                                iBackupMeta = trig.iBackupMeta,
                                instaAirMeta = trig.instaAirMeta,
                                hushGramMeta = trig.hushGramMeta,
                                qeOverridesRawJson = trig.qeRaw,
                                maxFlagsInPreview = 40
                            )
                            MakerPreviewState(text = text, isGenerating = false, error = null, totalFlagsInScope = scoped.size)
                        }.getOrElse { err ->
                            MakerPreviewState(text = "", isGenerating = false, error = err.message ?: "Preview generation failed")
                        }
                    }
                    _previewState.value = built
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        autoSaveDebounceJob?.cancel()
        if (hasPendingAutoSave && _autoSaveEnabled.value) {
            val app = getApplication<Application>()
            val currentList = _flags.value
            val summary = buildWorkspaceSummary(currentList)
            val ib = _iBackupMeta.value
            val air = _instaAirMeta.value
            val hg = _hushGramMeta.value
            val qe = _qeOverridesRawJson.value
            val extras = _preservedExtraEntries.value
            val sel = _selectedFlagIds.value
            saveScope.launch {
                saveMutex.withLock {
                    runCatching {
                        BackupFileMakerStorage.saveWorkspacePayload(
                            context = app,
                            summary = summary,
                            iBackupMeta = ib,
                            instaAirMeta = air,
                            hushGramMeta = hg,
                            qeOverridesRawJson = qe,
                            preservedExtraEntries = extras,
                            flags = currentList,
                            selectedFlagIds = sel
                        )
                    }
                }
            }
        }
    }

    fun getSectionScrollPosition(section: BackupMakerSection): Pair<Int, Int> =
        sectionScrollPositions[section] ?: (0 to 0)

    fun saveSectionScrollPosition(section: BackupMakerSection, index: Int, offset: Int) {
        sectionScrollPositions[section] = index to offset
    }

    fun setSection(section: BackupMakerSection) {
        _activeSection.value = section
    }

    fun updateSearchQuery(q: String) {
        _searchQuery.value = q
        _visibleLimit.value = _pageSize.value
    }

    fun commitSearchToHistory() {
        val q = _searchQuery.value.trim()
        if (q.isEmpty()) return
        val next = (listOf(q) + _searchHistory.value.filterNot { it.equals(q, ignoreCase = true) }).take(12)
        _searchHistory.value = next
        BackupFileMakerStorage.saveSearchHistory(getApplication(), next)
    }

    fun clearSearchHistory() {
        _searchHistory.value = emptyList()
        BackupFileMakerStorage.clearSearchHistory(getApplication())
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
        val displayedCount = _displayedFlags.value.size
        if (_visibleLimit.value < displayedCount) {
            _visibleLimit.value = (_visibleLimit.value + _pageSize.value).coerceAtMost(displayedCount)
        }
    }

    fun toggleCategoryExpanded(categoryName: String) {
        val next = _expandedCategoryNames.value.toMutableSet()
        if (!next.add(categoryName)) {
            next.remove(categoryName)
        } else if (!_categoryPreviewLimits.value.containsKey(categoryName)) {
            _categoryPreviewLimits.value = _categoryPreviewLimits.value + (categoryName to 10)
        }
        _expandedCategoryNames.value = next
    }

    fun loadMoreInCategory(categoryName: String) {
        val cur = _categoryPreviewLimits.value[categoryName] ?: 10
        _categoryPreviewLimits.value = _categoryPreviewLimits.value + (categoryName to (cur + 15))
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

    fun expandFlagsByIds(flagIds: Collection<String>) {
        if (flagIds.isEmpty()) return
        _expandedFlagIds.value = _expandedFlagIds.value + flagIds
    }

    fun collapseAllFlags() {
        _expandedFlagIds.value = emptySet()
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
            isCancelled = true,
            canRetry = lastRetryAction != null
        )
    }

    fun retryLastFailedOperation() {
        val action = lastRetryAction ?: return
        lastRetryAction = null
        action.invoke()
    }

    fun dismissOperationProgress() {
        if (_operationProgress.value?.isActive != true) {
            _operationProgress.value = null
        }
    }

    // --- Mapping Sources & Empty / Template Workspaces ---

    fun createEmptyBackupWorkspace(name: String = "Blank Backup") {
        viewModelScope.launch {
            if (activeLoadJob?.isActive == true && !activeLoadIsSilentBoot) {
                _events.emit(BackupMakerUiEvent.Toast("Another load is in progress; wait or cancel first."))
                return@launch
            }
            if (activeLoadJob?.isActive == true && activeLoadIsSilentBoot) {
                activeLoadJob?.cancelAndJoin()
            }
            pushFullUndoSnapshot()
            _mappingChoice.value = BackupMakerMappingChoice.EMPTY_BACKUP
            _sourceLabel.value = "Empty Workspace ($name)"
            _workspaceName.value = name.ifBlank { "Blank Backup" }
            _flags.value = emptyList()
            _selectedFlagIds.value = emptySet()
            _selectedSubFlagIdsByParent.value = emptyMap()
            _selectedCategories.value = emptySet()
            _expandedFlagIds.value = emptySet()
            _expandedCategoryNames.value = emptySet()
            _qeOverridesRawJson.value = "[]"
            _qeOverridesCount.value = 0
            _preservedExtraEntries.value = emptyMap()
            onFullDatasetReplaced(emptyList())
            scheduleAutoSaveWorkspace()
            _events.emit(BackupMakerUiEvent.Toast("Created empty backup workspace"))
        }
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
        if (activeLoadJob?.isActive == true && !activeLoadIsSilentBoot && !silent) {
            viewModelScope.launch {
                _events.emit(BackupMakerUiEvent.Toast("Import/load already in progress"))
            }
            return
        }
        val prevJob = activeLoadJob
        lastRetryAction = { loadFromMappingIndex(useCustom, choice, silent = false) }

        val jobId = PerformanceDiagnosticsManager.startJob(
            toolId = "backup_file_maker",
            title = "Load ${choice.label}",
            stage = ProcessingStage.PARSING_JSON
        )
        activeLoadIsSilentBoot = silent
        activeLoadJob = viewModelScope.launch {
            prevJob?.cancelAndJoin()
            _operationProgress.value = OperationProgressState(
                isActive = true,
                stage = ProcessingStage.PARSING_JSON,
                toolId = "backup_file_maker",
                detail = "Loading ${choice.label}...",
                jobId = jobId
            )
            PerformanceDiagnosticsManager.attachJobHandle(jobId, coroutineContext[Job]!!)
            try {
                val app = getApplication<Application>()
                val idx = if (useCustom) {
                    MappingIndexService.getOrLoadIndex(app, useCustom = true)
                } else {
                    MappingIndexService.getCachedIndexByType(useCustom = false)
                        ?: MappingIndexService.getOrLoadIndex(app, useCustom = false)
                }
                cachedMappingIndex = idx
                val totalCount = idx.flags.size
                var lastProgressMs = 0L

                val built = withContext(Dispatchers.Default) {
                    val job = coroutineContext[Job]
                    BackupFileMakerEngine.buildFromMapping(
                        mappingFlags = idx.flags,
                        enableAllInitially = false,
                        checkCancelled = { if (job?.isActive == false) throw CancellationException("Cancelled") },
                        onProgress = { processed, total ->
                            val now = System.currentTimeMillis()
                            if (now - lastProgressMs >= 80L || processed == total) {
                                lastProgressMs = now
                                val frac = if (total > 0) processed.toFloat() / total.toFloat() else null
                                _operationProgress.value = _operationProgress.value?.copy(
                                    stage = ProcessingStage.BUILDING_INDEX,
                                    detail = "Preparing ${choice.label}...",
                                    processedCount = processed,
                                    totalCount = total,
                                    progress = frac
                                )
                                PerformanceDiagnosticsManager.updateJobStage(jobId, ProcessingStage.BUILDING_INDEX, processed, total, frac)
                            }
                        }
                    )
                }
                _mappingChoice.value = choice
                _sourceLabel.value = idx.sourceName
                _flags.value = built
                _selectedFlagIds.value = emptySet()
                _selectedSubFlagIdsByParent.value = emptyMap()
                _expandedFlagIds.value = emptySet()
                _visibleLimit.value = _pageSize.value
                onFullDatasetReplaced(built)
                PerformanceDiagnosticsManager.finishJob(jobId, success = true)
                lastRetryAction = null
                _operationProgress.value = null
                if (!silent) {
                    _events.emit(BackupMakerUiEvent.Toast("Loaded $totalCount flags from ${idx.sourceName}"))
                }
            } catch (ce: CancellationException) {
                PerformanceDiagnosticsManager.finishJob(jobId, success = false, cancelled = true)
                if (!silent) {
                    _operationProgress.value = OperationProgressState(
                        isActive = false,
                        stage = ProcessingStage.CANCELLED,
                        toolId = "backup_file_maker",
                        detail = "Cancelled loading ${choice.label}",
                        isCancelled = true,
                        canRetry = true
                    )
                } else {
                    _operationProgress.value = null
                }
            } catch (t: Throwable) {
                PerformanceDiagnosticsManager.finishJob(jobId, success = false)
                PerformanceDiagnosticsManager.recordFailure("backup_file_maker", ProcessingStage.PARSING_JSON, t)
                _operationProgress.value = OperationProgressState(
                    isActive = false,
                    stage = ProcessingStage.FAILED,
                    toolId = "backup_file_maker",
                    detail = "Failed to load ${choice.label}",
                    errorMessage = t.message ?: "Unknown error",
                    canRetry = true
                )
                _events.emit(BackupMakerUiEvent.Toast("Failed to load mapping: ${t.message}"))
            }
        }
    }

    fun importAdditionalMappingOrTemplateFromUri(
        uri: Uri,
        fallbackName: String,
        asCompatibleTemplate: Boolean
    ) {
        if (activeLoadJob?.isActive == true && !activeLoadIsSilentBoot) {
            viewModelScope.launch {
                _events.emit(BackupMakerUiEvent.Toast("An import is already running. Cancel or wait first."))
            }
            return
        }
        val prevJob = activeLoadJob
        lastRetryAction = { importAdditionalMappingOrTemplateFromUri(uri, fallbackName, asCompatibleTemplate) }

        val jobId = PerformanceDiagnosticsManager.startJob(
            toolId = "backup_file_maker",
            title = "Import $fallbackName",
            stage = ProcessingStage.READING_FILE
        )
        activeLoadIsSilentBoot = false
        activeLoadJob = viewModelScope.launch {
            if (prevJob?.isActive == true) {
                prevJob.cancelAndJoin()
            }
            _operationProgress.value = OperationProgressState(
                isActive = true,
                stage = ProcessingStage.READING_FILE,
                toolId = "backup_file_maker",
                detail = "Streaming $fallbackName...",
                jobId = jobId
            )
            PerformanceDiagnosticsManager.attachJobHandle(jobId, coroutineContext[Job]!!)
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
                var lastProgressMs = 0L
                val res = withContext(Dispatchers.IO) {
                    val job = coroutineContext[Job]
                    ensureActive()
                    app.contentResolver.openInputStream(uri)?.use { stream ->
                        BackupFileMakerEngine.parseTemplateStream(
                            inputStream = stream,
                            fileName = desc.displayName,
                            mappingIndex = idx,
                            knownByteSize = desc.byteSize,
                            checkCancelled = { if (job?.isActive == false) throw CancellationException("Import cancelled") },
                            onBytesProgress = { bytesRead, totalBytes ->
                                val now = System.currentTimeMillis()
                                if (now - lastProgressMs >= 80L) {
                                    lastProgressMs = now
                                    val frac = if (totalBytes > 0L) {
                                        (bytesRead.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                                    } else null
                                    _operationProgress.value = _operationProgress.value?.copy(
                                        stage = ProcessingStage.PARSING_JSON,
                                        detail = "Parsing ${desc.displayName}...",
                                        progress = frac
                                    )
                                }
                            }
                        )
                    } ?: Result.failure(IllegalStateException("Could not open selected file."))
                }
                if (res.isSuccess) {
                    val data = res.getOrThrow()
                    pushFullUndoSnapshot()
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
                    _expandedFlagIds.value = emptySet()
                    _visibleLimit.value = _pageSize.value

                    // Strictly update ONLY the detected format's own metadata
                    data.iBackupMeta?.let { _iBackupMeta.value = it }
                    data.instaAirMeta?.let { _instaAirMeta.value = it }
                    data.hushGramMeta?.let { _hushGramMeta.value = it }

                    onFullDatasetReplaced(data.flags)
                    scheduleAutoSaveWorkspace()
                    PerformanceDiagnosticsManager.finishJob(jobId, success = true)
                    PerformanceDiagnosticsManager.recordFileMetrics(
                        data.byteSize,
                        data.flags.size,
                        data.flags.sumOf { it.subFlags.size }
                    )
                    lastRetryAction = null
                    _operationProgress.value = OperationProgressState(
                        isActive = false,
                        stage = ProcessingStage.COMPLETED,
                        toolId = "backup_file_maker",
                        detail = "Loaded ${data.flags.size} flags (${data.detectedFormat.badge})",
                        processedCount = data.flags.size,
                        totalCount = data.flags.size,
                        progress = 1f
                    )
                    _events.emit(BackupMakerUiEvent.Toast("Imported ${data.flags.size} flags from ${desc.displayName}"))
                } else {
                    val err = res.exceptionOrNull()
                    if (err is CancellationException) throw err
                    PerformanceDiagnosticsManager.finishJob(jobId, success = false)
                    err?.let { PerformanceDiagnosticsManager.recordFailure("backup_file_maker", ProcessingStage.PARSING_JSON, it) }
                    _operationProgress.value = OperationProgressState(
                        isActive = false,
                        stage = ProcessingStage.FAILED,
                        toolId = "backup_file_maker",
                        detail = "Import failed (${desc.displayName})",
                        errorMessage = err?.message ?: "Unrecognized or invalid JSON structure",
                        canRetry = true
                    )
                    _events.emit(BackupMakerUiEvent.Toast("Import failed: ${err?.message}"))
                }
            } catch (ce: CancellationException) {
                PerformanceDiagnosticsManager.finishJob(jobId, success = false, cancelled = true)
                _operationProgress.value = OperationProgressState(
                    isActive = false,
                    stage = ProcessingStage.CANCELLED,
                    toolId = "backup_file_maker",
                    detail = "Import cancelled",
                    isCancelled = true,
                    canRetry = true
                )
            } catch (t: Throwable) {
                PerformanceDiagnosticsManager.finishJob(jobId, success = false)
                PerformanceDiagnosticsManager.recordFailure("backup_file_maker", ProcessingStage.PARSING_JSON, t)
                _operationProgress.value = OperationProgressState(
                    isActive = false,
                    stage = ProcessingStage.FAILED,
                    toolId = "backup_file_maker",
                    detail = "Import failed ($fallbackName)",
                    errorMessage = t.message ?: "Unexpected import error",
                    canRetry = true
                )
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
                    scheduleAutoSaveWorkspace()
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
        scheduleAutoSaveWorkspace()
    }

    fun regenerateIBackupReleaseInfo() {
        _iBackupMeta.value = _iBackupMeta.value.copy(
            id = BackupFileMakerEngine.generatePositiveBackupId(),
            releaseId = UUID.randomUUID().toString(),
            releaseDate = BackupFileMakerEngine.nowUtcIsoTimestamp()
        )
        scheduleAutoSaveWorkspace()
        viewModelScope.launch { _events.emit(BackupMakerUiEvent.Toast("Generated fresh UUID, ID, and UTC release date")) }
    }

    fun updateInstaAirMeta(meta: MakerInstaAirMetadata) {
        _instaAirMeta.value = meta
        scheduleAutoSaveWorkspace()
    }

    fun updateHushGramMeta(meta: MakerHushGramMetadata) {
        _hushGramMeta.value = meta
        scheduleAutoSaveWorkspace()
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
        viewModelScope.launch(Dispatchers.IO) {
            BackupFileMakerStorage.savePresets(getApplication(), updated)
            _events.emit(BackupMakerUiEvent.Toast("Saved preset '$cleanTitle'"))
        }
    }

    fun applyMetadataPreset(preset: MakerMetadataPreset) {
        when (preset.targetFormat) {
            BackupMakerExportFormat.IBACKUP -> preset.iBackupMeta?.let { _iBackupMeta.value = it }
            BackupMakerExportFormat.INSTA_AIR -> preset.instaAirMeta?.let { _instaAirMeta.value = it }
            BackupMakerExportFormat.HUSH_GRAM -> preset.hushGramMeta?.let { _hushGramMeta.value = it }
            BackupMakerExportFormat.STANDARD_JSON -> Unit
        }
        scheduleAutoSaveWorkspace()
        viewModelScope.launch { _events.emit(BackupMakerUiEvent.Toast("Applied '${preset.title}'")) }
    }

    fun deleteMetadataPreset(id: String) {
        val updated = _presets.value.filterNot { it.id == id }
        _presets.value = updated
        viewModelScope.launch(Dispatchers.IO) {
            BackupFileMakerStorage.savePresets(getApplication(), updated)
        }
    }

    fun exportPresetsToUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val snap = _presets.value
                withContext(Dispatchers.IO) {
                    val payload = BackupFileMakerStorage.encodePresetsJson(snap)
                    StreamingJsonIo.writeTextToUriStreaming(getApplication(), uri, payload, "backup_file_maker")
                }
                _events.emit(BackupMakerUiEvent.Toast("Exported ${snap.size} presets"))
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
                val parsed = withContext(Dispatchers.Default) {
                    BackupFileMakerStorage.decodePresetsJson(raw)
                }
                if (parsed.isEmpty()) {
                    _events.emit(BackupMakerUiEvent.Toast("No valid presets found in file"))
                    return@launch
                }
                val merged = (parsed + _presets.value).distinctBy { it.id }.take(40)
                _presets.value = merged
                withContext(Dispatchers.IO) {
                    BackupFileMakerStorage.savePresets(getApplication(), merged)
                }
                _events.emit(BackupMakerUiEvent.Toast("Imported ${parsed.size} presets"))
            } catch (t: Throwable) {
                _events.emit(BackupMakerUiEvent.Toast("Preset import failed: ${t.message}"))
            }
        }
    }

    // --- Selection Controls (O(1) single-checkbox updates, async bulk updates) ---

    fun toggleSelectFlag(flagId: String) {
        val prev = _selectedFlagIds.value
        val next = prev.toMutableSet()
        val added = next.add(flagId)
        if (!added) next.remove(flagId)
        _selectedFlagIds.value = next

        val delta = if (added) 1 else -1
        val curList = _flags.value
        val idx = resolveIndexForFlag(curList, flagId)
        val catName = if (idx >= 0) curList[idx].category else null

        _dashboardStats.value = _dashboardStats.value.copy(selectedFlags = next.size)
        if (catName != null) {
            _categoryStats.value = _categoryStats.value.map { cs ->
                when (cs.categoryName) {
                    "See All Flags" -> cs.copy(selectedCount = next.size)
                    catName -> cs.copy(selectedCount = (cs.selectedCount + delta).coerceAtLeast(0))
                    else -> cs
                }
            }
        }
    }

    fun toggleSelectSubFlag(parentId: String, subId: String) {
        val map = _selectedSubFlagIdsByParent.value.toMutableMap()
        val cur = (map[parentId] ?: emptySet()).toMutableSet()
        val added = cur.add(subId)
        if (!added) cur.remove(subId)
        if (cur.isEmpty()) map.remove(parentId) else map[parentId] = cur
        _selectedSubFlagIdsByParent.value = map

        val delta = if (added) 1 else -1
        _dashboardStats.value = _dashboardStats.value.copy(
            selectedSubFlags = (_dashboardStats.value.selectedSubFlags + delta).coerceAtLeast(0)
        )
    }

    fun selectAllUniversalFlags() {
        viewModelScope.launch(Dispatchers.Default) {
            val current = _flags.value
            val ids = HashSet<String>(current.size * 4 / 3 + 16)
            for (i in current.indices) ids.add(current[i].id)
            _selectedFlagIds.value = ids
            recomputeAllStatsAsync()
        }
    }

    fun deselectAllUniversalFlags() {
        _selectedFlagIds.value = emptySet()
        _selectedSubFlagIdsByParent.value = emptyMap()
        _dashboardStats.value = _dashboardStats.value.copy(selectedFlags = 0, selectedSubFlags = 0)
        _categoryStats.value = _categoryStats.value.map { it.copy(selectedCount = 0) }
    }

    fun invertSelection() {
        viewModelScope.launch(Dispatchers.Default) {
            val current = _flags.value
            val prev = _selectedFlagIds.value
            val next = HashSet<String>(current.size)
            for (i in current.indices) {
                val id = current[i].id
                if (!prev.contains(id)) next.add(id)
            }
            _selectedFlagIds.value = next
            recomputeAllStatsAsync()
        }
    }

    fun selectCategoryFlags(category: String, includeSubFlags: Boolean = false) {
        viewModelScope.launch {
            val ids = withContext(Dispatchers.Default) {
                val idx = currentSearchIndex
                val bucket = if (category == "See All Flags") {
                    _flags.value
                } else {
                    idx?.categoryFlagsMap?.get(category)
                        ?: _flags.value.filter { it.category.equals(category, ignoreCase = true) }
                }
                val newFlagIds = HashSet<String>(bucket.size + 8)
                for (f in bucket) newFlagIds.add(f.id)
                val updatedSel = _selectedFlagIds.value + newFlagIds
                val updatedSubMap = if (includeSubFlags) {
                    val m = _selectedSubFlagIdsByParent.value.toMutableMap()
                    for (f in bucket) {
                        if (f.subFlags.isNotEmpty()) m[f.id] = f.subFlags.map { it.id }.toSet()
                    }
                    m
                } else _selectedSubFlagIdsByParent.value
                Triple(newFlagIds.size, updatedSel, updatedSubMap)
            }
            _selectedFlagIds.value = ids.second
            _selectedSubFlagIdsByParent.value = ids.third
            recomputeAllStatsAsync()
            _events.emit(BackupMakerUiEvent.Toast("Selected ${ids.first} $category flags"))
        }
    }

    fun deselectCategoryFlags(category: String) {
        viewModelScope.launch(Dispatchers.Default) {
            val idx = currentSearchIndex
            val bucket = if (category == "See All Flags") {
                _flags.value
            } else {
                idx?.categoryFlagsMap?.get(category)
                    ?: _flags.value.filter { it.category.equals(category, ignoreCase = true) }
            }
            val removeIds = HashSet<String>(bucket.size + 8)
            for (f in bucket) removeIds.add(f.id)
            _selectedFlagIds.value = _selectedFlagIds.value - removeIds
            val subMap = _selectedSubFlagIdsByParent.value.toMutableMap()
            removeIds.forEach { subMap.remove(it) }
            _selectedSubFlagIdsByParent.value = subMap
            recomputeAllStatsAsync()
        }
    }

    fun selectByNumberRange(fromNum: Int, toNum: Int, applyCategoryFilter: Boolean = true, replaceExisting: Boolean = true) {
        viewModelScope.launch {
            val lo = minOf(fromNum, toNum)
            val hi = maxOf(fromNum, toNum)
            val cat = _categoryFilter.value
            val ids = withContext(Dispatchers.Default) {
                val scoped = if (applyCategoryFilter && cat != "See All Flags") {
                    currentSearchIndex?.categoryFlagsMap?.get(cat)
                        ?: _flags.value.filter { it.category.equals(cat, ignoreCase = true) }
                } else {
                    _flags.value
                }
                scoped.asSequence().filter { it.sequenceNumber in lo..hi }.map { it.id }.toSet()
            }
            _selectedFlagIds.value = if (replaceExisting) ids else (_selectedFlagIds.value + ids)
            recomputeAllStatsAsync()
            _events.emit(BackupMakerUiEvent.Toast("Selected ${ids.size} flags (#$lo–#$hi)"))
        }
    }

    fun toggleCategorySelection(cat: String) {
        val next = _selectedCategories.value.toMutableSet()
        if (!next.add(cat)) next.remove(cat)
        _selectedCategories.value = next
    }

    // --- Flag Toggling, O(1) Single Editing & Bulk Editing ---

    /**
     * Toggling the Universal Flag switch NEVER overwrites subflag values!
     * O(1) index lookup + delta stats + incremental list replacement (zero 50k rescan on toggle).
     */
    fun toggleUniversalSwitch(flagId: String) {
        val curList = _flags.value
        val idx = resolveIndexForFlag(curList, flagId)
        if (idx < 0) return

        val before = curList[idx]
        val nextEnabled = !before.isEnabled
        val after = before.copy(
            isEnabled = nextEnabled,
            isModified = nextEnabled != before.originalIsEnabled || before.isModified,
            lastEditedAt = System.currentTimeMillis()
        )
        applySingleFlagMutation(idx, before, after, recordDeltaUndo = true, contentTextChanged = false)
    }

    /**
     * Explicit user-triggered bulk action on one parent flag's subflags.
     */
    fun setAllSubFlagsInParent(flagId: String, newValue: String) {
        val curList = _flags.value
        val idx = resolveIndexForFlag(curList, flagId)
        if (idx < 0) return

        val before = curList[idx]
        val vType = BackupFileMakerEngine.inferValueType(newValue)
        val nextSubs = before.subFlags.map { s ->
            s.copy(
                value = newValue,
                valueType = vType,
                isIncluded = true,
                isModified = newValue != s.originalValue || s.isModified
            )
        }
        val after = before.copy(
            subFlags = nextSubs,
            isModified = true,
            lastEditedAt = System.currentTimeMillis()
        )
        applySingleFlagMutation(idx, before, after, recordDeltaUndo = true, contentTextChanged = true)
    }

    fun toggleSingleSubFlagBoolean(flagId: String, subFlagId: String) {
        val curList = _flags.value
        val idx = resolveIndexForFlag(curList, flagId)
        if (idx < 0) return

        val before = curList[idx]
        val subIdx = before.subFlags.indexOfFirst { it.id == subFlagId }
        if (subIdx < 0) return

        val subBefore = before.subFlags[subIdx]
        val subAfter = if (subBefore.valueType == MakerValueType.BOOLEAN) {
            val flipped = if (subBefore.value.equals("true", ignoreCase = true)) "false" else "true"
            subBefore.copy(
                value = flipped,
                valueType = MakerValueType.BOOLEAN,
                isIncluded = true,
                isModified = flipped != subBefore.originalValue || subBefore.isModified
            )
        } else {
            // Preserve numeric/decimal/string value & type — toggle inclusion only
            val nextInc = !subBefore.isIncluded
            subBefore.copy(
                isIncluded = nextInc,
                isModified = nextInc != subBefore.originalIsIncluded || subBefore.isModified
            )
        }
        val nextSubs = before.subFlags.toMutableList().apply { set(subIdx, subAfter) }
        val nextParentEnabled = if (subAfter.isIncluded && (subAfter.valueType != MakerValueType.BOOLEAN || subAfter.value.equals("true", true))) {
            true
        } else {
            before.isEnabled
        }
        val after = before.copy(
            isEnabled = nextParentEnabled,
            subFlags = nextSubs,
            isModified = true,
            lastEditedAt = System.currentTimeMillis()
        )
        applySingleFlagMutation(idx, before, after, recordDeltaUndo = true, contentTextChanged = true)
    }

    fun toggleSubFlagIncluded(flagId: String, subFlagId: String) {
        val curList = _flags.value
        val idx = resolveIndexForFlag(curList, flagId)
        if (idx < 0) return
        val before = curList[idx]
        val subIdx = before.subFlags.indexOfFirst { it.id == subFlagId }
        if (subIdx < 0) return
        val subBefore = before.subFlags[subIdx]
        val nextInc = !subBefore.isIncluded
        val subAfter = subBefore.copy(
            isIncluded = nextInc,
            isModified = nextInc != subBefore.originalIsIncluded || subBefore.isModified
        )
        val nextSubs = before.subFlags.toMutableList().apply { set(subIdx, subAfter) }
        val after = before.copy(
            subFlags = nextSubs,
            isModified = true,
            lastEditedAt = System.currentTimeMillis()
        )
        applySingleFlagMutation(idx, before, after, recordDeltaUndo = true, contentTextChanged = false)
    }

    fun setCategoryEnabled(categoryName: String, enabled: Boolean) {
        viewModelScope.launch {
            pushFullUndoSnapshot()
            val now = System.currentTimeMillis()
            val allCats = categoryName == "See All Flags"
            var affected = 0
            val next = withContext(Dispatchers.Default) {
                _flags.value.map { f ->
                    if (allCats || f.category.equals(categoryName, ignoreCase = true)) {
                        affected++
                        f.copy(
                            isEnabled = enabled,
                            isModified = enabled != f.originalIsEnabled || f.isModified,
                            lastEditedAt = now
                        )
                    } else f
                }
            }
            _flags.value = next
            onFullDatasetReplaced(next)
            scheduleAutoSaveWorkspace()
            _events.emit(
                BackupMakerUiEvent.Toast(
                    "${if (enabled) "Enabled" else "Disabled"} $affected flags in $categoryName"
                )
            )
        }
    }

    fun bulkSetCategorySubFlagValue(categoryName: String, newValue: String) {
        viewModelScope.launch {
            pushFullUndoSnapshot()
            val now = System.currentTimeMillis()
            val vType = BackupFileMakerEngine.inferValueType(newValue)
            val allCats = categoryName == "See All Flags"
            var affected = 0
            val next = withContext(Dispatchers.Default) {
                _flags.value.map { f ->
                    if ((allCats || f.category.equals(categoryName, ignoreCase = true)) && f.subFlags.isNotEmpty()) {
                        affected++
                        val nextSubs = f.subFlags.map { s ->
                            s.copy(value = newValue, valueType = vType, isIncluded = true, isModified = true)
                        }
                        f.copy(subFlags = nextSubs, isModified = true, lastEditedAt = now)
                    } else f
                }
            }
            _flags.value = next
            onFullDatasetReplaced(next)
            scheduleAutoSaveWorkspace()
            _events.emit(BackupMakerUiEvent.Toast("Updated $affected flags in $categoryName to '$newValue'"))
        }
    }

    fun saveEditedFlag(editedFlag: MakerUniversalFlag) {
        val curList = _flags.value
        val idx = resolveIndexForFlag(curList, editedFlag.id)
        if (idx < 0) return

        val before = curList[idx]
        val now = System.currentTimeMillis()
        val cleanSubs = editedFlag.subFlags.mapIndexed { sIdx, s ->
            s.copy(
                number = sIdx + 1,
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
        val diffs = BackupFileMakerEngine.computeChangeRecords(before, finalized)
        if (diffs.isNotEmpty()) {
            _changeHistory.value = (diffs + _changeHistory.value).take(250)
        }
        val structuralChange = before.code != finalized.code || before.name != finalized.name || before.category != finalized.category
        applySingleFlagMutation(
            idx = idx,
            before = before,
            after = finalized,
            recordDeltaUndo = true,
            contentTextChanged = true,
            needsIndexRebuild = structuralChange
        )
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
        pushFullUndoSnapshot()
        val current = _flags.value
        val nextSeq = (current.maxOfOrNull { it.sequenceNumber } ?: 0) + 1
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
            originalSubFlags = null,
            isUnknown = cleanName.isEmpty(),
            isModified = true,
            isCustomAdded = true,
            lastEditedAt = System.currentTimeMillis()
        )
        val next = ArrayList<MakerUniversalFlag>(current.size + 1).apply {
            add(entry)
            addAll(current)
        }
        _flags.value = next
        onFullDatasetReplaced(next)
        scheduleAutoSaveWorkspace()
        viewModelScope.launch { _events.emit(BackupMakerUiEvent.Toast("Added custom universal flag ${entry.name}")) }
    }

    fun removeUniversalFlag(flagId: String) {
        pushFullUndoSnapshot()
        val next = _flags.value.filterNot { it.id == flagId }
        _flags.value = next
        _selectedFlagIds.value = _selectedFlagIds.value - flagId
        onFullDatasetReplaced(next)
        scheduleAutoSaveWorkspace()
    }

    fun duplicateFlagEntry(flag: MakerUniversalFlag) {
        pushFullUndoSnapshot()
        val current = _flags.value
        val nextSeq = (current.maxOfOrNull { it.sequenceNumber } ?: 0) + 1
        val subsCopy = flag.subFlags.mapIndexed { idx, s -> s.copy(id = UUID.randomUUID().toString(), number = idx + 1) }
        val dup = flag.copy(
            id = UUID.randomUUID().toString(),
            sequenceNumber = nextSeq,
            name = "${flag.name}_copy",
            subFlags = subsCopy,
            originalSubFlags = null,
            isModified = true,
            lastEditedAt = System.currentTimeMillis()
        )
        val next = ArrayList<MakerUniversalFlag>(current.size + 1).apply {
            addAll(current)
            add(dup)
        }
        _flags.value = next
        onFullDatasetReplaced(next)
        scheduleAutoSaveWorkspace()
    }

    fun toggleFavoriteFlag(flagId: String) {
        val curList = _flags.value
        val idx = resolveIndexForFlag(curList, flagId)
        if (idx < 0) return

        val before = curList[idx]
        val after = before.copy(isFavorite = !before.isFavorite)
        applySingleFlagMutation(idx, before, after, recordDeltaUndo = false, contentTextChanged = false, skipAutoSave = true)
    }

    fun restoreSingleFlagOriginal(flagId: String) {
        val curList = _flags.value
        val idx = resolveIndexForFlag(curList, flagId)
        if (idx < 0) return

        val before = curList[idx]
        val after = BackupFileMakerEngine.restoreOriginalFlag(before)
        val structural = before.code != after.code || before.name != after.name
        applySingleFlagMutation(
            idx = idx,
            before = before,
            after = after,
            recordDeltaUndo = true,
            contentTextChanged = true,
            needsIndexRebuild = structural
        )
        viewModelScope.launch { _events.emit(BackupMakerUiEvent.Toast("Restored original values")) }
    }

    fun restoreAllModifiedToOriginal() {
        viewModelScope.launch {
            pushFullUndoSnapshot()
            val restored = withContext(Dispatchers.Default) {
                _flags.value.map {
                    if (it.isModified || it.subFlags.any { s -> s.isModified }) BackupFileMakerEngine.restoreOriginalFlag(it) else it
                }
            }
            _flags.value = restored
            onFullDatasetReplaced(restored)
            scheduleAutoSaveWorkspace()
            _events.emit(BackupMakerUiEvent.Toast("Restored all modified flags to original state"))
        }
    }

    fun bulkSetSelectedUniversalSwitch(enabled: Boolean) {
        val sel = _selectedFlagIds.value
        if (sel.isEmpty()) {
            viewModelScope.launch { _events.emit(BackupMakerUiEvent.Toast("Select flags first")) }
            return
        }
        viewModelScope.launch {
            pushFullUndoSnapshot()
            val now = System.currentTimeMillis()
            val next = withContext(Dispatchers.Default) {
                _flags.value.map { f ->
                    if (sel.contains(f.id)) f.copy(isEnabled = enabled, isModified = true, lastEditedAt = now) else f
                }
            }
            _flags.value = next
            onFullDatasetReplaced(next, skipIndexRebuild = true)
            scheduleAutoSaveWorkspace()
            _events.emit(BackupMakerUiEvent.Toast("${if (enabled) "Enabled" else "Disabled"} ${sel.size} universal flags (subflags preserved)"))
        }
    }

    fun bulkSetSelectedSubFlagValue(newValue: String) {
        val sel = _selectedFlagIds.value
        if (sel.isEmpty()) {
            viewModelScope.launch { _events.emit(BackupMakerUiEvent.Toast("Select parent flags first")) }
            return
        }
        viewModelScope.launch {
            pushFullUndoSnapshot()
            val now = System.currentTimeMillis()
            val vType = BackupFileMakerEngine.inferValueType(newValue)
            val next = withContext(Dispatchers.Default) {
                _flags.value.map { f ->
                    if (!sel.contains(f.id)) f
                    else {
                        val nextSubs = f.subFlags.map { s ->
                            s.copy(value = newValue, valueType = vType, isIncluded = true, isModified = true)
                        }
                        f.copy(subFlags = nextSubs, isModified = true, lastEditedAt = now)
                    }
                }
            }
            _flags.value = next
            onFullDatasetReplaced(next)
            scheduleAutoSaveWorkspace()
            _events.emit(BackupMakerUiEvent.Toast("Updated subflags in ${sel.size} flags to '$newValue'"))
        }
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
        viewModelScope.launch {
            pushFullUndoSnapshot()
            val targetSet = if (onlySelected) _selectedFlagIds.value else null
            val (updated, count) = withContext(Dispatchers.Default) {
                BackupFileMakerEngine.applyFindAndReplace(
                    flags = _flags.value,
                    targetIds = targetSet,
                    findText = findText,
                    replaceText = replaceText,
                    inNames = inNames,
                    inCodes = inCodes,
                    inValues = inValues,
                    inSubFlags = inSubFlags
                )
            }
            _flags.value = updated
            onFullDatasetReplaced(updated)
            scheduleAutoSaveWorkspace()
            _events.emit(BackupMakerUiEvent.Toast("Updated $count flags via Find & Replace"))
        }
    }

    // --- Core O(1) Single-Flag Mutation Helper ---

    private fun resolveIndexForFlag(list: List<MakerUniversalFlag>, flagId: String): Int {
        val si = currentSearchIndex
        if (si != null && si.flagsCount == list.size) {
            val mapped = si.idToIndex[flagId]
            if (mapped != null && mapped in list.indices && list[mapped].id == flagId) {
                return mapped
            }
        }
        return list.indexOfFirst { it.id == flagId }
    }

    private fun applySingleFlagMutation(
        idx: Int,
        before: MakerUniversalFlag,
        after: MakerUniversalFlag,
        recordDeltaUndo: Boolean,
        contentTextChanged: Boolean,
        needsIndexRebuild: Boolean = false,
        skipAutoSave: Boolean = false
    ) {
        val current = _flags.value
        val nextList = ArrayList<MakerUniversalFlag>(current).apply {
            set(idx, after)
        }
        if (recordDeltaUndo) {
            undoStack.addFirst(MakerUndoEntry.SingleFlagDelta(idx, before, after))
            trimUndoStack()
            redoStack.clear()
            _canUndo.value = undoStack.isNotEmpty()
            _canRedo.value = false
        }
        _flags.value = nextList

        // Update search index subflag text in-place AND emit a fresh category map for Compose
        val si = currentSearchIndex
        if (si != null && si.flagsCount == nextList.size) {
            if (contentTextChanged && !needsIndexRebuild) {
                if (after.subFlags.isEmpty()) {
                    si.subValuesJoinedLower[idx] = ""
                } else {
                    val sb = StringBuilder(after.subFlags.size * 8)
                    for (j in after.subFlags.indices) {
                        if (j > 0) sb.append('\u0000')
                        sb.append(after.subFlags[j].value.lowercase(Locale.ROOT))
                    }
                    si.subValuesJoinedLower[idx] = sb.toString()
                }
            }
            if (!needsIndexRebuild) {
                val catBucket = si.categoryFlagsMap[after.category]
                if (catBucket != null) {
                    val bIdx = catBucket.indexOfFirst { it.id == after.id }
                    if (bIdx >= 0) {
                        val updatedBucket = ArrayList<MakerUniversalFlag>(catBucket).apply { set(bIdx, after) }
                        if (si.categoryFlagsMap is MutableMap) {
                            @Suppress("UNCHECKED_CAST")
                            (si.categoryFlagsMap as MutableMap<String, List<MakerUniversalFlag>>)[after.category] = updatedBucket
                        }
                        val nextCatMap = LinkedHashMap<String, List<MakerUniversalFlag>>(_categoryFlagsByCat.value).apply {
                            put(after.category, updatedBucket)
                        }
                        _categoryFlagsByCat.value = nextCatMap
                    }
                }
            }
        } else if (!needsIndexRebuild) {
            val existingMap = _categoryFlagsByCat.value
            val bucket = existingMap[after.category]
            if (bucket != null) {
                val bIdx = bucket.indexOfFirst { it.id == after.id }
                if (bIdx >= 0) {
                    val updatedBucket = ArrayList<MakerUniversalFlag>(bucket).apply { set(bIdx, after) }
                    _categoryFlagsByCat.value = LinkedHashMap<String, List<MakerUniversalFlag>>(existingMap).apply {
                        put(after.category, updatedBucket)
                    }
                }
            }
        }

        // O(1) Stats Update (~60 categories instead of 50,000 flags)
        val (nextDash, nextCats) = BackupFileMakerEngine.updateStatsAfterSingleFlagChange(
            currentStats = _dashboardStats.value,
            currentCatStats = _categoryStats.value,
            before = before,
            after = after
        )
        _dashboardStats.value = nextDash
        _categoryStats.value = nextCats

        if (needsIndexRebuild) {
            rebuildSearchIndexAsync(nextList)
            _structureVersion.value = _structureVersion.value + 1L
        } else {
            // Check whether current filter/sort requires a full re-filter
            val fOpt = _filterOption.value
            val sOrd = _sortOrder.value
            val mustRefilter =
                fOpt == MakerFilterOption.ENABLED ||
                    fOpt == MakerFilterOption.DISABLED ||
                    fOpt == MakerFilterOption.MODIFIED ||
                    fOpt == MakerFilterOption.UNMODIFIED ||
                    (fOpt == MakerFilterOption.FAVORITE && before.isFavorite != after.isFavorite) ||
                    sOrd == MakerSortOrder.MODIFIED_FIRST ||
                    (contentTextChanged && _searchQuery.value.isNotBlank())

            if (mustRefilter) {
                _structureVersion.value = _structureVersion.value + 1L
            } else {
                // Replace inline inside filteredFlags, displayedFlags & directSubFlagMatches in microseconds
                replaceInDisplayedLists(after)
            }
        }

        if (!skipAutoSave) scheduleAutoSaveWorkspace()
    }

    private fun replaceInDisplayedLists(updated: MakerUniversalFlag) {
        val curFiltered = _filteredFlags.value
        val fIdx = curFiltered.indexOfFirst { it.id == updated.id }
        if (fIdx >= 0) {
            val nextFiltered = ArrayList<MakerUniversalFlag>(curFiltered).apply { set(fIdx, updated) }
            _filteredFlags.value = nextFiltered
        }
        val curDisp = _displayedFlags.value
        val dIdx = curDisp.indexOfFirst { it.id == updated.id }
        if (dIdx >= 0) {
            val nextDisp = ArrayList<MakerUniversalFlag>(curDisp).apply { set(dIdx, updated) }
            _displayedFlags.value = nextDisp
        }
        val curDirect = _directSubFlagMatches.value
        if (curDirect.isNotEmpty() && curDirect.any { it.parentFlagId == updated.id }) {
            val subById = updated.subFlags.associateBy { it.id }
            _directSubFlagMatches.value = curDirect.mapNotNull { m ->
                if (m.parentFlagId != updated.id) m
                else subById[m.subFlag.id]?.let { newSub ->
                    m.copy(
                        parentCode = updated.code,
                        parentName = updated.name,
                        parentCategory = updated.category,
                        parentIsEnabled = updated.isEnabled,
                        subFlag = newSub
                    )
                }
            }
        }
    }

    private fun onFullDatasetReplaced(newFlags: List<MakerUniversalFlag>, skipIndexRebuild: Boolean = false) {
        if (!skipIndexRebuild) {
            rebuildSearchIndexAsync(newFlags)
        }
        _structureVersion.value = _structureVersion.value + 1L
        recomputeAllStatsAsync(newFlags)
    }

    private fun rebuildSearchIndexAsync(list: List<MakerUniversalFlag>) {
        indexBuildJob?.cancel()
        indexBuildJob = viewModelScope.launch(Dispatchers.Default) {
            val job = coroutineContext[Job]
            val idx = BackupFileMakerEngine.buildSearchIndex(
                flags = list,
                checkCancelled = { if (job?.isActive == false) throw CancellationException("Index rebuild cancelled") }
            )
            currentSearchIndex = idx
            _categoryFlagsByCat.value = idx.categoryFlagsMap
            // If a query or category filter ran before index was ready, refresh once quickly
            if (_searchQuery.value.isNotBlank() || _categoryFilter.value != "See All Flags") {
                _structureVersion.value = _structureVersion.value + 1L
            }
        }
    }

    // --- Undo / Redo (Hybrid Delta + Bounded Snapshot) ---

    private fun pushFullUndoSnapshot() {
        undoStack.addFirst(
            MakerUndoEntry.FullSnapshot(
                flags = _flags.value,
                iBackupMeta = _iBackupMeta.value,
                instaAirMeta = _instaAirMeta.value,
                hushGramMeta = _hushGramMeta.value,
                qeOverridesRawJson = _qeOverridesRawJson.value,
                selectedFlagIds = _selectedFlagIds.value
            )
        )
        trimUndoStack()
        redoStack.clear()
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = false
    }

    private fun trimUndoStack() {
        // Keep SingleFlagDeltas up to 30, but cap heavy FullSnapshots at 8 to prevent OOM
        var fullCount = 0
        val it = undoStack.iterator()
        while (it.hasNext()) {
            val item = it.next()
            if (item is MakerUndoEntry.FullSnapshot) {
                fullCount++
                if (fullCount > 8) it.remove()
            }
        }
        while (undoStack.size > 30) {
            undoStack.removeLast()
        }
    }

    fun undo() {
        val entry = undoStack.removeFirstOrNull() ?: return
        when (entry) {
            is MakerUndoEntry.SingleFlagDelta -> {
                redoStack.addFirst(entry)
                val current = _flags.value
                if (entry.index in current.indices && current[entry.index].id == entry.after.id) {
                    applySingleFlagMutation(
                        idx = entry.index,
                        before = entry.after,
                        after = entry.before,
                        recordDeltaUndo = false,
                        contentTextChanged = true,
                        needsIndexRebuild = entry.before.name != entry.after.name || entry.before.code != entry.after.code || entry.before.category != entry.after.category
                    )
                }
            }
            is MakerUndoEntry.FullSnapshot -> {
                redoStack.addFirst(
                    MakerUndoEntry.FullSnapshot(
                        flags = _flags.value,
                        iBackupMeta = _iBackupMeta.value,
                        instaAirMeta = _instaAirMeta.value,
                        hushGramMeta = _hushGramMeta.value,
                        qeOverridesRawJson = _qeOverridesRawJson.value,
                        selectedFlagIds = _selectedFlagIds.value
                    )
                )
                applySnapshot(entry)
            }
        }
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
    }

    fun redo() {
        val entry = redoStack.removeFirstOrNull() ?: return
        when (entry) {
            is MakerUndoEntry.SingleFlagDelta -> {
                undoStack.addFirst(entry)
                val current = _flags.value
                if (entry.index in current.indices && current[entry.index].id == entry.before.id) {
                    applySingleFlagMutation(
                        idx = entry.index,
                        before = entry.before,
                        after = entry.after,
                        recordDeltaUndo = false,
                        contentTextChanged = true,
                        needsIndexRebuild = entry.before.name != entry.after.name || entry.before.code != entry.after.code || entry.before.category != entry.after.category
                    )
                }
            }
            is MakerUndoEntry.FullSnapshot -> {
                undoStack.addFirst(
                    MakerUndoEntry.FullSnapshot(
                        flags = _flags.value,
                        iBackupMeta = _iBackupMeta.value,
                        instaAirMeta = _instaAirMeta.value,
                        hushGramMeta = _hushGramMeta.value,
                        qeOverridesRawJson = _qeOverridesRawJson.value,
                        selectedFlagIds = _selectedFlagIds.value
                    )
                )
                applySnapshot(entry)
            }
        }
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
    }

    private fun applySnapshot(snap: MakerUndoEntry.FullSnapshot) {
        _flags.value = snap.flags
        _iBackupMeta.value = snap.iBackupMeta
        _instaAirMeta.value = snap.instaAirMeta
        _hushGramMeta.value = snap.hushGramMeta
        _qeOverridesRawJson.value = snap.qeOverridesRawJson
        _selectedFlagIds.value = snap.selectedFlagIds
        onFullDatasetReplaced(snap.flags)
        scheduleAutoSaveWorkspace()
    }

    // --- Workspaces & Drafts (Debounced Single-Flight IO) ---

    fun manualSaveWorkspace() {
        autoSaveDebounceJob?.cancel()
        hasPendingAutoSave = false
        saveCurrentWorkspaceInternal(showToast = true)
    }

    private fun scheduleAutoSaveWorkspace() {
        if (!_autoSaveEnabled.value) return
        hasPendingAutoSave = true
        autoSaveDebounceJob?.cancel()
        autoSaveDebounceJob = viewModelScope.launch {
            delay(850L)
            hasPendingAutoSave = false
            saveCurrentWorkspaceInternal(showToast = false)
        }
    }

    private fun buildWorkspaceSummary(currentList: List<MakerUniversalFlag>): BackupMakerWorkspaceSummary {
        var enabledCnt = 0
        var modifiedCnt = 0
        for (i in currentList.indices) {
            val f = currentList[i]
            if (f.isEnabled) enabledCnt++
            if (f.isModified) modifiedCnt++
        }
        return BackupMakerWorkspaceSummary(
            id = _workspaceId.value,
            name = _workspaceName.value,
            mappingChoice = _mappingChoice.value,
            sourceLabel = _sourceLabel.value,
            universalCount = currentList.size,
            enabledCount = enabledCnt,
            modifiedCount = modifiedCnt,
            updatedAt = System.currentTimeMillis()
        )
    }

    private fun saveCurrentWorkspaceInternal(showToast: Boolean) {
        val app = getApplication<Application>()
        val currentList = _flags.value
        val ib = _iBackupMeta.value
        val air = _instaAirMeta.value
        val hg = _hushGramMeta.value
        val qe = _qeOverridesRawJson.value
        val extras = _preservedExtraEntries.value
        val sel = _selectedFlagIds.value

        viewModelScope.launch(Dispatchers.Default) {
            val summary = buildWorkspaceSummary(currentList)
            withContext(Dispatchers.IO) {
                saveMutex.withLock {
                    runCatching {
                        BackupFileMakerStorage.saveWorkspacePayload(
                            context = app,
                            summary = summary,
                            iBackupMeta = ib,
                            instaAirMeta = air,
                            hushGramMeta = hg,
                            qeOverridesRawJson = qe,
                            preservedExtraEntries = extras,
                            flags = currentList,
                            selectedFlagIds = sel
                        )
                        _workspaces.value = BackupFileMakerStorage.loadWorkspaceSummaries(app)
                        _lastSavedTimestamp.value = System.currentTimeMillis()
                    }
                }
            }
            if (showToast) {
                _events.emit(BackupMakerUiEvent.Toast("Saved workspace '${summary.name}'"))
            }
        }
    }

    fun restoreRecoverySession() {
        viewModelScope.launch {
            val activeId = withContext(Dispatchers.IO) {
                BackupFileMakerStorage.getActiveWorkspaceId(getApplication())
            }
            switchWorkspace(activeId)
            _hasRecoverySession.value = false
        }
    }

    fun dismissRecoverySession() {
        _hasRecoverySession.value = false
    }

    fun createNewWorkspace(name: String) {
        saveCurrentWorkspaceInternal(showToast = false)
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
            withContext(Dispatchers.IO) {
                BackupFileMakerStorage.setActiveWorkspaceId(getApplication(), id)
            }
            onFullDatasetReplaced(loaded.flags)
            _events.emit(BackupMakerUiEvent.Toast("Switched to '${loaded.summary.name}'"))
        }
    }

    fun deleteWorkspace(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            BackupFileMakerStorage.deleteWorkspace(getApplication(), id)
            _workspaces.value = BackupFileMakerStorage.loadWorkspaceSummaries(getApplication())
        }
    }

    fun saveDraft(draftName: String) {
        val cleanName = draftName.trim().ifEmpty { "${_workspaceName.value} Draft" }
        val srcLabel = _sourceLabel.value
        val ib = _iBackupMeta.value
        val air = _instaAirMeta.value
        val hg = _hushGramMeta.value
        val qe = _qeOverridesRawJson.value
        val currentFlags = _flags.value
        viewModelScope.launch {
            val draft = withContext(Dispatchers.Default) {
                val subset = currentFlags.asSequence().filter { it.isEnabled || it.isModified || it.wasInTemplate }.take(500).toList()
                BackupMakerDraft(
                    name = cleanName,
                    sourceLabel = srcLabel,
                    iBackupMeta = ib,
                    instaAirMeta = air,
                    hushGramMeta = hg,
                    qeOverridesRawJson = qe,
                    modifiedFlagsPayload = BackupFileMakerStorage.encodeFlagsSubsetJson(subset),
                    universalCount = subset.size,
                    enabledCount = subset.count { it.isEnabled }
                )
            }
            val updated = listOf(draft) + _drafts.value
            _drafts.value = updated
            withContext(Dispatchers.IO) {
                BackupFileMakerStorage.saveDrafts(getApplication(), updated)
            }
            _events.emit(BackupMakerUiEvent.Toast("Saved draft '${draft.name}'"))
        }
    }

    fun restoreDraft(draft: BackupMakerDraft) {
        viewModelScope.launch {
            pushFullUndoSnapshot()
            _iBackupMeta.value = draft.iBackupMeta
            _instaAirMeta.value = draft.instaAirMeta
            _hushGramMeta.value = draft.hushGramMeta
            _qeOverridesRawJson.value = draft.qeOverridesRawJson
            val decoded = withContext(Dispatchers.Default) {
                BackupFileMakerStorage.decodeFlagsSubsetJson(draft.modifiedFlagsPayload)
            }
            if (decoded.isNotEmpty()) {
                _flags.value = decoded
                onFullDatasetReplaced(decoded)
            }
            scheduleAutoSaveWorkspace()
            _events.emit(BackupMakerUiEvent.Toast("Restored draft '${draft.name}'"))
        }
    }

    fun deleteDraft(draftId: String) {
        val updated = _drafts.value.filterNot { it.id == draftId }
        _drafts.value = updated
        viewModelScope.launch(Dispatchers.IO) {
            BackupFileMakerStorage.saveDrafts(getApplication(), updated)
        }
    }

    // --- Validation, Previews, Export & Reports (Off Main Thread) ---

    fun getScopedFlags(scope: BackupExportScope = _exportScope.value): List<MakerUniversalFlag> {
        return BackupFileMakerEngine.scopedFlagsForExport(
            allFlags = _flags.value,
            scope = scope,
            selectedFlagIds = _selectedFlagIds.value,
            selectedCategories = _selectedCategories.value,
            selectedSubFlagIdsByParent = _selectedSubFlagIdsByParent.value,
            singleCategory = _categoryFilter.value,
            currentSearchResults = _filteredFlags.value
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

    private fun computeAllValidationReportsSnapshot(): Map<BackupMakerExportFormat, MakerValidationReport> {
        val scoped = getScopedFlags(_exportScope.value)
        val ib = _iBackupMeta.value
        val air = _instaAirMeta.value
        val hg = _hushGramMeta.value
        val qeCnt = _qeOverridesCount.value
        return BackupMakerExportFormat.entries.associateWith { fmt ->
            BackupFileMakerEngine.validateFormat(
                format = fmt,
                flagsToExport = scoped,
                iBackupMeta = ib,
                instaAirMeta = air,
                hushGramMeta = hg,
                qeOverridesCount = qeCnt
            )
        }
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
            "missing_mapping" -> BackupFileMakerEngine.buildMissingMappingReportJson(_flags.value, cachedMappingIndex)
            else -> buildPreviewText(_previewFormat.value, _exportScope.value)
        }
    }

    fun openReportPreview(kind: String) {
        val title = "${kind.replaceFirstChar { it.uppercase() }} Report"
        _reportPreviewState.value = MakerReportPreviewState(kind = kind, title = title, content = "", isLoading = true)
        viewModelScope.launch {
            val content = withContext(Dispatchers.Default) { buildReportText(kind) }
            _reportPreviewState.value = MakerReportPreviewState(kind = kind, title = title, content = content, isLoading = false)
        }
    }

    fun dismissReportPreview() {
        _reportPreviewState.value = null
    }

    fun copyPreviewToClipboard(onReady: (String) -> Unit) {
        val fmt = _previewFormat.value
        val scope = _exportScope.value
        viewModelScope.launch {
            val text = withContext(Dispatchers.Default) {
                buildPreviewText(fmt, scope, maxFlags = 500)
            }
            onReady(text)
        }
    }

    suspend fun buildSingleFlagJsonPreview(flag: MakerUniversalFlag): String = withContext(Dispatchers.Default) {
        BackupFileMakerEngine.serializeFormatToString(
            format = BackupMakerExportFormat.STANDARD_JSON,
            flagsToExport = listOf(flag),
            iBackupMeta = _iBackupMeta.value,
            instaAirMeta = _instaAirMeta.value,
            hushGramMeta = _hushGramMeta.value,
            qeOverridesRawJson = "[]",
            pretty = true
        )
    }

    fun exportBackupToUri(
        uri: Uri,
        fileName: String,
        format: BackupMakerExportFormat,
        scope: BackupExportScope = _exportScope.value
    ) {
        if (activeExportJob?.isActive == true) {
            viewModelScope.launch {
                _events.emit(BackupMakerUiEvent.Toast("An export is already in progress. Please wait or cancel it."))
            }
            return
        }
        lastRetryAction = { exportBackupToUri(uri, fileName, format, scope) }

        val jobId = PerformanceDiagnosticsManager.startJob(
            toolId = "backup_file_maker",
            title = "Export $fileName",
            stage = ProcessingStage.VALIDATING_BACKUP
        )
        activeExportJob = viewModelScope.launch {
            _operationProgress.value = OperationProgressState(
                isActive = true,
                stage = ProcessingStage.VALIDATING_BACKUP,
                toolId = "backup_file_maker",
                detail = "Validating ${format.badge} ($fileName)...",
                jobId = jobId
            )
            PerformanceDiagnosticsManager.attachJobHandle(jobId, coroutineContext[Job]!!)
            try {
                val app = getApplication<Application>()
                val iMeta = _iBackupMeta.value
                val airMeta = _instaAirMeta.value
                val hushMeta = _hushGramMeta.value
                val qeRaw = _qeOverridesRawJson.value
                val qeCnt = _qeOverridesCount.value
                val extras = _preservedExtraEntries.value

                val (scoped, validation) = withContext(Dispatchers.Default) {
                    val s = getScopedFlags(scope)
                    val v = BackupFileMakerEngine.validateFormat(format, s, iMeta, airMeta, hushMeta, qeCnt)
                    s to v
                }

                if (!validation.isValid) {
                    val firstErr = validation.issues.firstOrNull()?.message ?: "Validation failed"
                    PerformanceDiagnosticsManager.finishJob(jobId, success = false)
                    _operationProgress.value = OperationProgressState(
                        isActive = false,
                        stage = ProcessingStage.FAILED,
                        toolId = "backup_file_maker",
                        detail = "${format.badge} validation failed",
                        errorMessage = firstErr,
                        canRetry = false
                    )
                    _events.emit(BackupMakerUiEvent.Toast(firstErr))
                    return@launch
                }

                var lastProgressMs = 0L
                val totalToExport = scoped.size
                _operationProgress.value = _operationProgress.value?.copy(
                    stage = ProcessingStage.GENERATING_OUTPUT,
                    detail = "Writing ${format.badge} ($fileName)...",
                    processedCount = 0,
                    totalCount = totalToExport,
                    progress = 0f
                )

                val writtenBytes = withContext(Dispatchers.IO) {
                    val job = coroutineContext[Job]
                    StreamingJsonIo.writeToUriSafeAtomic(app, uri, "backup_file_maker") { sink ->
                        BackupFileMakerEngine.writeFormatToSink(
                            sink = sink,
                            format = format,
                            flagsToExport = scoped,
                            iBackupMeta = iMeta,
                            instaAirMeta = airMeta,
                            hushGramMeta = hushMeta,
                            qeOverridesRawJson = qeRaw,
                            preservedExtraEntries = extras,
                            pretty = true,
                            checkCancelled = { if (job?.isActive == false) throw CancellationException("Export cancelled") },
                            onProgress = { written, total ->
                                val now = System.currentTimeMillis()
                                if (now - lastProgressMs >= 80L || written == total) {
                                    lastProgressMs = now
                                    val frac = if (total > 0) written.toFloat() / total.toFloat() else null
                                    _operationProgress.value = _operationProgress.value?.copy(
                                        stage = if (written >= total) ProcessingStage.SAVING_FILE else ProcessingStage.GENERATING_OUTPUT,
                                        detail = "Exporting ${format.badge} ($fileName)...",
                                        processedCount = written,
                                        totalCount = total,
                                        progress = frac
                                    )
                                    PerformanceDiagnosticsManager.updateJobStage(jobId, ProcessingStage.GENERATING_OUTPUT, written, total, frac)
                                }
                            }
                        )
                    }
                }

                val (snapshotText, subsCount) = withContext(Dispatchers.Default) {
                    val subC = scoped.sumOf { f -> f.subFlags.count { it.isIncluded } }
                    val snap = if (scoped.size <= 250) {
                        BackupFileMakerEngine.serializeFormatToString(
                            format, scoped, iMeta, airMeta, hushMeta, qeRaw, extras, pretty = false
                        )
                    } else ""
                    snap to subC
                }

                val entry = BackupMakerExportHistoryEntry(
                    fileName = fileName,
                    format = format,
                    scope = scope,
                    universalCount = scoped.size,
                    subFlagCount = subsCount,
                    byteSize = writtenBytes,
                    snapshotPayload = snapshotText
                )
                val updatedHistory = listOf(entry) + _exportHistory.value
                _exportHistory.value = updatedHistory
                withContext(Dispatchers.IO) {
                    BackupFileMakerStorage.saveExportHistory(app, updatedHistory)
                }

                PerformanceDiagnosticsManager.finishJob(jobId, success = true)
                lastRetryAction = null
                _operationProgress.value = OperationProgressState(
                    isActive = false,
                    stage = ProcessingStage.COMPLETED,
                    toolId = "backup_file_maker",
                    detail = "Saved $fileName (${scoped.size} universal flags)",
                    processedCount = scoped.size,
                    totalCount = scoped.size,
                    progress = 1f
                )
                _events.emit(BackupMakerUiEvent.Toast("Saved $fileName (${scoped.size} flags)"))
            } catch (ce: CancellationException) {
                PerformanceDiagnosticsManager.finishJob(jobId, success = false, cancelled = true)
                _operationProgress.value = OperationProgressState(
                    isActive = false,
                    stage = ProcessingStage.CANCELLED,
                    toolId = "backup_file_maker",
                    detail = "Export cancelled",
                    isCancelled = true,
                    canRetry = true
                )
            } catch (t: Throwable) {
                PerformanceDiagnosticsManager.finishJob(jobId, success = false)
                PerformanceDiagnosticsManager.recordFailure("backup_file_maker", ProcessingStage.SAVING_FILE, t)
                _operationProgress.value = OperationProgressState(
                    isActive = false,
                    stage = ProcessingStage.FAILED,
                    toolId = "backup_file_maker",
                    detail = "Export failed ($fileName)",
                    errorMessage = t.message ?: "Unable to write output file",
                    canRetry = true
                )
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
                pushFullUndoSnapshot()
                _flags.value = data.flags
                data.iBackupMeta?.let { _iBackupMeta.value = it }
                data.instaAirMeta?.let { _instaAirMeta.value = it }
                data.hushGramMeta?.let { _hushGramMeta.value = it }
                _qeOverridesRawJson.value = data.qeOverridesRawJson
                onFullDatasetReplaced(data.flags)
                scheduleAutoSaveWorkspace()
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

    private fun recomputeAllStatsAsync(flagsOverride: List<MakerUniversalFlag>? = null) {
        statsJob?.cancel()
        val currentFlags = flagsOverride ?: _flags.value
        val selIds = _selectedFlagIds.value
        val selSubs = _selectedSubFlagIdsByParent.value
        val qeCnt = _qeOverridesCount.value
        val qeRaw = _qeOverridesRawJson.value
        statsJob = viewModelScope.launch(Dispatchers.Default) {
            val stats = BackupFileMakerEngine.computeDashboardStats(currentFlags, selIds, selSubs, qeCnt, qeRaw)
            val catStats = BackupFileMakerEngine.computeCategoryStats(currentFlags, selIds)
            _dashboardStats.value = stats
            _categoryStats.value = catStats
        }
    }
}
