package com.example.viewmodel

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BatchControlSignal
import com.example.data.FlagTransferEngine
import com.example.data.FlagTransferParserEngine
import com.example.data.FlagTransferStorage
import com.example.data.MappingIndex
import com.example.data.MappingIndexService
import com.example.data.MetaConfigRepository
import com.example.data.MetaToolsSharedUtils
import com.example.data.RecentOperationEntry
import com.example.data.StreamingJsonIo
import com.example.data.TransferSearchIndex
import com.example.data.perf.OperationProgressState
import com.example.data.perf.PerformanceDiagnosticsManager
import com.example.data.perf.ProcessingStage
import com.example.model.ConflictResolutionAction
import com.example.model.PendingTransferRequest
import com.example.model.SavedFlagDraft
import com.example.model.SavedSelectionGroup
import com.example.model.TransferBatchProgress
import com.example.model.TransferConflictItem
import com.example.model.TransferDashboardStats
import com.example.model.TransferExportKind
import com.example.model.TransferFileComparisonReport
import com.example.model.TransferFileFormat
import com.example.model.TransferFileMetadata
import com.example.model.TransferFileSide
import com.example.model.TransferFilterType
import com.example.model.TransferFlagChangeEntry
import com.example.model.TransferHistoryEntry
import com.example.model.TransferPreset
import com.example.model.TransferSnapshotRecord
import com.example.model.TransferSortOption
import com.example.model.TransferSubFlag
import com.example.model.TransferUniversalFlag
import com.example.model.UniversalFlag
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

sealed class TransferUiEvent {
    data class Toast(val message: String) : TransferUiEvent()
    data class Share(val text: String, val title: String) : TransferUiEvent()
}

private data class SessionUndoSnapshot(
    val fileAFlags: List<TransferUniversalFlag>,
    val fileAMeta: TransferFileMetadata?,
    val fileBFlags: List<TransferUniversalFlag>,
    val fileBMeta: TransferFileMetadata?,
    val copiedCount: Int,
    val skippedCount: Int
)

@OptIn(FlowPreview::class)
class FlagTransferViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = MetaConfigRepository(application)
    private val batchControl = BatchControlSignal()

    private val _events = MutableSharedFlow<TransferUiEvent>()
    val events: SharedFlow<TransferUiEvent> = _events.asSharedFlow()

    private val _mappingFlags = MutableStateFlow<List<UniversalFlag>>(emptyList())

    private val _fileAMetadata = MutableStateFlow<TransferFileMetadata?>(null)
    val fileAMetadata: StateFlow<TransferFileMetadata?> = _fileAMetadata.asStateFlow()

    private val _fileBMetadata = MutableStateFlow<TransferFileMetadata?>(null)
    val fileBMetadata: StateFlow<TransferFileMetadata?> = _fileBMetadata.asStateFlow()

    private val _fileAFlags = MutableStateFlow<List<TransferUniversalFlag>>(emptyList())
    val fileAFlags: StateFlow<List<TransferUniversalFlag>> = _fileAFlags.asStateFlow()

    private val _fileBFlags = MutableStateFlow<List<TransferUniversalFlag>>(emptyList())
    val fileBFlags: StateFlow<List<TransferUniversalFlag>> = _fileBFlags.asStateFlow()

    private val _searchIndexA = MutableStateFlow(TransferSearchIndex(emptyList()))
    private val _searchIndexB = MutableStateFlow(TransferSearchIndex(emptyList()))

    private val _filteredFileAFlags = MutableStateFlow<List<TransferUniversalFlag>>(emptyList())
    val filteredFileAFlags: StateFlow<List<TransferUniversalFlag>> = _filteredFileAFlags.asStateFlow()

    private val _filteredFileBFlags = MutableStateFlow<List<TransferUniversalFlag>>(emptyList())
    val filteredFileBFlags: StateFlow<List<TransferUniversalFlag>> = _filteredFileBFlags.asStateFlow()

    private val _isLoadingFile = MutableStateFlow(false)
    val isLoadingFile: StateFlow<Boolean> = _isLoadingFile.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _fileBSearchQuery = MutableStateFlow("")
    val fileBSearchQuery: StateFlow<String> = _fileBSearchQuery.asStateFlow()

    private val _recentSearches = MutableStateFlow<List<String>>(emptyList())
    val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()

    private val _filterType = MutableStateFlow(TransferFilterType.ALL)
    val filterType: StateFlow<TransferFilterType> = _filterType.asStateFlow()

    private val _categoryFilter = MutableStateFlow("All Categories")
    val categoryFilter: StateFlow<String> = _categoryFilter.asStateFlow()

    private val _fileBFilterType = MutableStateFlow(TransferFilterType.ALL)
    val fileBFilterType: StateFlow<TransferFilterType> = _fileBFilterType.asStateFlow()

    private val _fileBCategoryFilter = MutableStateFlow("All Categories")
    val fileBCategoryFilter: StateFlow<String> = _fileBCategoryFilter.asStateFlow()

    private val _categoryCountsA = MutableStateFlow<Map<String, Int>>(emptyMap())
    val categoryCountsA: StateFlow<Map<String, Int>> = _categoryCountsA.asStateFlow()

    private val _categoryCountsB = MutableStateFlow<Map<String, Int>>(emptyMap())
    val categoryCountsB: StateFlow<Map<String, Int>> = _categoryCountsB.asStateFlow()

    private val _sortOption = MutableStateFlow(TransferSortOption.FLAG_NUMBER)
    val sortOption: StateFlow<TransferSortOption> = _sortOption.asStateFlow()

    private val _pageSize = MutableStateFlow(50)
    val pageSize: StateFlow<Int> = _pageSize.asStateFlow()

    private val _visibleLimitA = MutableStateFlow(50)
    val visibleLimitA: StateFlow<Int> = _visibleLimitA.asStateFlow()

    private val _visibleLimitB = MutableStateFlow(50)
    val visibleLimitB: StateFlow<Int> = _visibleLimitB.asStateFlow()

    private val _selectedFlagIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedFlagIds: StateFlow<Set<String>> = _selectedFlagIds.asStateFlow()

    private val _selectedFileBIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedFileBIds: StateFlow<Set<String>> = _selectedFileBIds.asStateFlow()

    private val _selectedSubFlagIdsByParent = MutableStateFlow<Map<String, Set<String>>>(emptyMap())
    val selectedSubFlagIdsByParent: StateFlow<Map<String, Set<String>>> = _selectedSubFlagIdsByParent.asStateFlow()

    private val _selectedFileBSubFlagIdsByParent = MutableStateFlow<Map<String, Set<String>>>(emptyMap())
    val selectedFileBSubFlagIdsByParent: StateFlow<Map<String, Set<String>>> = _selectedFileBSubFlagIdsByParent.asStateFlow()

    private val _expandedFlagIds = MutableStateFlow<Set<String>>(emptySet())
    val expandedFlagIds: StateFlow<Set<String>> = _expandedFlagIds.asStateFlow()

    private val _dashboardStats = MutableStateFlow(TransferDashboardStats())
    val dashboardStats: StateFlow<TransferDashboardStats> = _dashboardStats.asStateFlow()

    private val _pendingTransfer = MutableStateFlow<PendingTransferRequest?>(null)
    val pendingTransfer: StateFlow<PendingTransferRequest?> = _pendingTransfer.asStateFlow()

    private val _batchProgress = MutableStateFlow(TransferBatchProgress())
    val batchProgress: StateFlow<TransferBatchProgress> = _batchProgress.asStateFlow()

    private val _comparisonReport = MutableStateFlow<TransferFileComparisonReport?>(null)
    val comparisonReport: StateFlow<TransferFileComparisonReport?> = _comparisonReport.asStateFlow()

    private val _transferHistory = MutableStateFlow<List<TransferHistoryEntry>>(emptyList())
    val transferHistory: StateFlow<List<TransferHistoryEntry>> = _transferHistory.asStateFlow()

    private val _changeHistory = MutableStateFlow<List<TransferFlagChangeEntry>>(emptyList())
    val changeHistory: StateFlow<List<TransferFlagChangeEntry>> = _changeHistory.asStateFlow()

    private val _selectionGroups = MutableStateFlow<List<SavedSelectionGroup>>(emptyList())
    val selectionGroups: StateFlow<List<SavedSelectionGroup>> = _selectionGroups.asStateFlow()

    private val _savedDrafts = MutableStateFlow<List<SavedFlagDraft>>(emptyList())
    val savedDrafts: StateFlow<List<SavedFlagDraft>> = _savedDrafts.asStateFlow()

    private val _transferPresets = MutableStateFlow<List<TransferPreset>>(emptyList())
    val transferPresets: StateFlow<List<TransferPreset>> = _transferPresets.asStateFlow()

    private val _snapshots = MutableStateFlow<List<TransferSnapshotRecord>>(emptyList())
    val snapshots: StateFlow<List<TransferSnapshotRecord>> = _snapshots.asStateFlow()

    private val _defaultConflictAction = MutableStateFlow(ConflictResolutionAction.MERGE_SUBFLAGS)
    val defaultConflictAction: StateFlow<ConflictResolutionAction> = _defaultConflictAction.asStateFlow()

    private val _pinnedKeys = MutableStateFlow<Set<String>>(emptySet())
    val pinnedKeys: StateFlow<Set<String>> = _pinnedKeys.asStateFlow()

    private val _bookmarkedKeys = MutableStateFlow<Set<String>>(emptySet())
    val bookmarkedKeys: StateFlow<Set<String>> = _bookmarkedKeys.asStateFlow()

    private val _recentOperations = MutableStateFlow<List<RecentOperationEntry>>(emptyList())
    val recentOperations: StateFlow<List<RecentOperationEntry>> = _recentOperations.asStateFlow()

    private val _canUndoLastTransfer = MutableStateFlow(false)
    val canUndoLastTransfer: StateFlow<Boolean> = _canUndoLastTransfer.asStateFlow()

    private val _deletedFileBCount = MutableStateFlow(0)
    val deletedFileBCount: StateFlow<Int> = _deletedFileBCount.asStateFlow()

    private val _hasSavedSession = MutableStateFlow(false)
    val hasSavedSession: StateFlow<Boolean> = _hasSavedSession.asStateFlow()

    private val _interruptedBatchIds = MutableStateFlow<List<String>>(emptyList())
    val interruptedBatchIds: StateFlow<List<String>> = _interruptedBatchIds.asStateFlow()

    private val _operationProgress = MutableStateFlow<OperationProgressState?>(null)
    val operationProgress: StateFlow<OperationProgressState?> = _operationProgress.asStateFlow()

    private var importJobA: Job? = null
    private var importJobB: Job? = null
    private var transferJob: Job? = null
    private var exportJob: Job? = null
    private var compareJob: Job? = null
    private var statsJob: Job? = null
    private var activeMappingIndex: MappingIndex? = null

    private var copiedTotalCount = 0
    private var skippedTotalCount = 0
    private var errorTotalCount = 0
    private var lastBatchFailedCandidates: List<TransferUniversalFlag> = emptyList()
    private val undoStack = ArrayDeque<SessionUndoSnapshot>()
    private val deletedFileBStack = ArrayDeque<List<TransferUniversalFlag>>()

    init {
        val app = getApplication<Application>()
        _selectionGroups.value = FlagTransferStorage.loadSelectionGroups(app)
        _savedDrafts.value = FlagTransferStorage.loadDrafts(app)
        _transferPresets.value = FlagTransferStorage.loadPresets(app)
        _transferHistory.value = FlagTransferStorage.loadHistory(app)
        _snapshots.value = FlagTransferStorage.loadSnapshotRecords(app)
        _pinnedKeys.value = FlagTransferStorage.loadPinnedKeys(app)
        _bookmarkedKeys.value = FlagTransferStorage.loadBookmarkedKeys(app)
        _recentSearches.value = FlagTransferStorage.loadRecentSearches(app)
        _defaultConflictAction.value = FlagTransferStorage.loadDefaultConflictAction(app)
        _recentOperations.value = MetaToolsSharedUtils.getRecentOperations(app, "flag_transfer")
        _hasSavedSession.value = FlagTransferStorage.hasSavedSession(app)
        _interruptedBatchIds.value = FlagTransferStorage.loadPendingBatchIds(app)

        viewModelScope.launch {
            val idx = MappingIndexService.getOrLoadActiveIndex(app)
            activeMappingIndex = idx
            _mappingFlags.value = idx.flags
        }

        // Debounced indexed query pipeline for File A (250ms debounce for large datasets)
        viewModelScope.launch {
            combine(
                _searchIndexA,
                _searchQuery.debounce(250),
                _filterType,
                _categoryFilter,
                _sortOption
            ) { index, query, filter, cat, sort ->
                SearchParams(index, query, filter, cat, sort)
            }.combine(_selectedFlagIds) { p, selIds -> p to selIds }
                .combine(_fileBFlags) { (p, selIds), bFlags -> Triple(p, selIds, bFlags) }
                .collectLatest { (p, selIds, bFlags) ->
                    val filtered = withContext(Dispatchers.Default) {
                        val bCodes = bFlags.mapNotNull { it.code.takeIf { c -> c.isNotBlank() } }.toSet()
                        val bNames = bFlags.mapNotNull {
                            if (!it.isUnknown && it.name.isNotBlank()) it.name.lowercase(Locale.ROOT) else null
                        }.toSet()
                        val dupSigs = FlagTransferEngine.computeDuplicateSignatures(p.index.flags)
                        p.index.query(
                            rawQuery = p.query,
                            filterType = p.filter,
                            categoryFilter = p.cat,
                            sortOption = p.sort,
                            selectedIds = selIds,
                            fileBCodes = bCodes,
                            fileBNames = bNames,
                            duplicateSignatures = dupSigs
                        )
                    }
                    _filteredFileAFlags.value = filtered
                }
        }

        // Debounced indexed query pipeline for File B
        viewModelScope.launch {
            combine(
                _searchIndexB,
                _fileBSearchQuery.debounce(250),
                _fileBFilterType,
                _fileBCategoryFilter,
                _sortOption
            ) { index, query, filterB, catB, sort ->
                SearchParams(index, query, filterB, catB, sort)
            }.combine(_selectedFileBIds) { p, selB -> p to selB }
                .combine(_fileAFlags) { (p, selB), aFlags -> Triple(p, selB, aFlags) }
                .collectLatest { (p, selB, aFlags) ->
                    val filtered = withContext(Dispatchers.Default) {
                        val aCodes = aFlags.mapNotNull { it.code.takeIf { c -> c.isNotBlank() } }.toSet()
                        val aNames = aFlags.mapNotNull {
                            if (!it.isUnknown && it.name.isNotBlank()) it.name.lowercase(Locale.ROOT) else null
                        }.toSet()
                        val dupSigs = FlagTransferEngine.computeDuplicateSignatures(p.index.flags)
                        p.index.query(
                            rawQuery = p.query,
                            filterType = p.filter,
                            categoryFilter = p.cat,
                            sortOption = p.sort,
                            selectedIds = selB,
                            fileBCodes = aCodes,
                            fileBNames = aNames,
                            duplicateSignatures = dupSigs
                        )
                    }
                    _filteredFileBFlags.value = filtered
                }
        }
    }

    private data class SearchParams(
        val index: TransferSearchIndex,
        val query: String,
        val filter: TransferFilterType,
        val cat: String,
        val sort: TransferSortOption
    )

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    fun refreshMappingDatabase() {
        viewModelScope.launch {
            val idx = MappingIndexService.getOrLoadActiveIndex(getApplication())
            activeMappingIndex = idx
            _mappingFlags.value = idx.flags
        }
    }

    fun cancelActiveOperation() {
        importJobA?.cancel(CancellationException("User cancelled"))
        importJobB?.cancel(CancellationException("User cancelled"))
        exportJob?.cancel(CancellationException("User cancelled"))
        cancelBatchTransfer()
        _operationProgress.value?.jobId?.let { PerformanceDiagnosticsManager.cancelJob(it) }
        _operationProgress.value = OperationProgressState(
            isActive = false,
            stage = ProcessingStage.CANCELLED,
            toolId = "flag_transfer",
            detail = "Operation cancelled",
            isCancelled = true
        )
    }

    fun dismissOperationProgress() {
        if (_operationProgress.value?.isActive != true) {
            _operationProgress.value = null
        }
    }

    // --- File Import / Refresh / Swap / Snapshots / Recovery ---

    fun importFileFromUri(side: TransferFileSide, uri: Uri, fallbackName: String) {
        val prevJob = if (side == TransferFileSide.FILE_A) importJobA else importJobB
        prevJob?.cancel(CancellationException("Superseded by new import"))

        val jobId = PerformanceDiagnosticsManager.startJob(
            toolId = "flag_transfer",
            title = "Import ${side.label}: $fallbackName",
            stage = ProcessingStage.READING_FILE
        )
        val launched = viewModelScope.launch {
            _isLoadingFile.value = true
            _operationProgress.value = OperationProgressState(
                isActive = true,
                stage = ProcessingStage.READING_FILE,
                toolId = "flag_transfer",
                detail = "Reading ${side.label}: $fallbackName",
                jobId = jobId
            )
            try {
                val app = getApplication<Application>()
                val details = withContext(Dispatchers.IO) {
                    FlagTransferStorage.queryUriDetails(app, uri, fallbackName)
                }
                val idx = activeMappingIndex ?: MappingIndexService.getOrLoadActiveIndex(app).also {
                    activeMappingIndex = it
                    _mappingFlags.value = it.flags
                }
                PerformanceDiagnosticsManager.updateJobStage(jobId, ProcessingStage.PARSING_JSON)
                _operationProgress.value = _operationProgress.value?.copy(
                    stage = ProcessingStage.PARSING_JSON,
                    detail = "Streaming JSON & resolving names (${details.displayName})"
                )
                val parsed = withContext(Dispatchers.IO) {
                    ensureActive()
                    app.contentResolver.openInputStream(uri)?.use { stream ->
                        FlagTransferParserEngine.parseStream(
                            inputStream = stream,
                            fileName = details.displayName,
                            mappingFlags = idx.flags,
                            knownByteSize = details.sizeBytes,
                            uriString = uri.toString(),
                            lastModifiedMillis = details.lastModifiedMillis,
                            mappingIndex = idx
                        )
                    } ?: Result.failure(IllegalStateException("Could not open selected file stream."))
                }
                if (parsed.isSuccess) {
                    val data = parsed.getOrThrow()
                    PerformanceDiagnosticsManager.updateJobStage(
                        jobId,
                        ProcessingStage.BUILDING_INDEX,
                        processed = data.flags.size,
                        total = data.flags.size
                    )
                    _operationProgress.value = _operationProgress.value?.copy(
                        stage = ProcessingStage.BUILDING_INDEX,
                        detail = "Indexing ${data.flags.size} flags..."
                    )
                    applyLoadedFile(side, data.metadata, data.flags, createSnapshot = true)
                    PerformanceDiagnosticsManager.recordFileMetrics(
                        byteSize = data.metadata.fileSizeBytes,
                        universalCount = data.flags.size,
                        subFlagCount = data.metadata.totalSubFlags
                    )
                    PerformanceDiagnosticsManager.finishJob(jobId, success = true)
                    _operationProgress.value = OperationProgressState(
                        isActive = false,
                        stage = ProcessingStage.COMPLETED,
                        toolId = "flag_transfer",
                        detail = "Loaded ${details.displayName}: ${data.flags.size} flags",
                        progress = 1f,
                        processedCount = data.flags.size,
                        totalCount = data.flags.size
                    )
                    recordOp("Imported ${side.label}", "${details.displayName} (${data.flags.size} flags)", true)
                    _events.emit(
                        TransferUiEvent.Toast(
                            "Loaded ${details.displayName}: ${data.flags.size} flags, ${data.metadata.totalSubFlags} subflags"
                        )
                    )
                } else {
                    errorTotalCount++
                    recomputeDashboardStats()
                    val msg = parsed.exceptionOrNull()?.message ?: "Invalid mapping JSON"
                    PerformanceDiagnosticsManager.finishJob(jobId, success = false)
                    _operationProgress.value = OperationProgressState(
                        isActive = false,
                        stage = ProcessingStage.FAILED,
                        toolId = "flag_transfer",
                        detail = "Import failed",
                        errorMessage = msg
                    )
                    recordOp("Import ${side.label} failed", msg, false)
                    _events.emit(TransferUiEvent.Toast("Import failed: $msg"))
                }
            } catch (ce: CancellationException) {
                PerformanceDiagnosticsManager.finishJob(jobId, success = false, cancelled = true)
                _operationProgress.value = OperationProgressState(
                    isActive = false,
                    stage = ProcessingStage.CANCELLED,
                    toolId = "flag_transfer",
                    detail = "Import cancelled",
                    isCancelled = true
                )
            } catch (e: Exception) {
                errorTotalCount++
                recomputeDashboardStats()
                PerformanceDiagnosticsManager.recordFailure("flag_transfer", ProcessingStage.PARSING_JSON, e)
                PerformanceDiagnosticsManager.finishJob(jobId, success = false)
                _operationProgress.value = OperationProgressState(
                    isActive = false,
                    stage = ProcessingStage.FAILED,
                    toolId = "flag_transfer",
                    detail = "Error reading file",
                    errorMessage = e.message
                )
                _events.emit(TransferUiEvent.Toast("Error reading file: ${e.message}"))
            } finally {
                _isLoadingFile.value = false
            }
        }
        PerformanceDiagnosticsManager.attachJobHandle(jobId, launched)
        if (side == TransferFileSide.FILE_A) importJobA = launched else importJobB = launched
    }

    fun initializeEmptyFileB(fileName: String = "destination_mapping.json") {
        val meta = TransferFileMetadata(
            fileName = fileName,
            format = _fileAMetadata.value?.format ?: TransferFileFormat.MAPPING_ARRAY,
            totalUniversalFlags = 0,
            totalSubFlags = 0,
            isValid = true,
            validationSummary = "New empty destination file"
        )
        applyLoadedFile(TransferFileSide.FILE_B, meta, emptyList(), createSnapshot = false)
        viewModelScope.launch { _events.emit(TransferUiEvent.Toast("Created blank File B ($fileName)")) }
    }

    fun loadActiveMappingInto(side: TransferFileSide) {
        viewModelScope.launch {
            _isLoadingFile.value = true
            try {
                val flags = _mappingFlags.value.ifEmpty { repository.getAllFlags() }
                val src = repository.getActiveMappingSource()
                val transferFlags = withContext(Dispatchers.Default) {
                    flags.mapIndexed { idx, uf ->
                        val subs = uf.subFlags.mapIndexed { sIdx, sf ->
                            TransferSubFlag(
                                number = sIdx + 1,
                                code = sf.code,
                                name = sf.name,
                                originalCode = sf.code,
                                originalName = sf.name
                            )
                        }
                        TransferUniversalFlag(
                            sequenceNumber = idx + 1,
                            code = uf.code,
                            name = uf.name,
                            originalCode = uf.code,
                            originalName = uf.name,
                            category = uf.category,
                            rawEntryString = uf.originalEntry,
                            subFlags = subs,
                            originalSubFlags = subs
                        )
                    }
                }
                val meta = TransferFileMetadata(
                    fileName = src.name,
                    fileSizeBytes = transferFlags.sumOf { it.rawEntryString.length.toLong() },
                    format = TransferFileFormat.MAPPING_ARRAY,
                    totalUniversalFlags = transferFlags.size,
                    totalSubFlags = transferFlags.sumOf { it.subFlags.size },
                    isValid = true,
                    validationSummary = "Active MetaTools Mapping (${transferFlags.size} flags)",
                    lastModifiedMillis = src.lastUpdated
                )
                applyLoadedFile(side, meta, transferFlags, createSnapshot = true)
                _events.emit(TransferUiEvent.Toast("Loaded ${src.name} into ${side.label}"))
            } finally {
                _isLoadingFile.value = false
            }
        }
    }

    fun refreshSide(side: TransferFileSide) {
        val meta = if (side == TransferFileSide.FILE_A) _fileAMetadata.value else _fileBMetadata.value
        if (meta == null) return
        val uriStr = meta.uriString
        if (!uriStr.isNullOrBlank()) {
            importFileFromUri(side, Uri.parse(uriStr), meta.fileName)
        } else {
            val currentFlags = if (side == TransferFileSide.FILE_A) _fileAFlags.value else _fileBFlags.value
            val renumbered = FlagTransferEngine.renumberSequences(currentFlags)
            applyLoadedFile(side, meta, renumbered, createSnapshot = false)
            viewModelScope.launch { _events.emit(TransferUiEvent.Toast("Refreshed ${side.label} index")) }
        }
    }

    fun swapFiles() {
        val aMeta = _fileAMetadata.value
        val bMeta = _fileBMetadata.value
        val aFlags = _fileAFlags.value
        val bFlags = _fileBFlags.value

        _fileAMetadata.value = bMeta
        _fileBMetadata.value = aMeta
        setFlagsForSide(TransferFileSide.FILE_A, bFlags)
        setFlagsForSide(TransferFileSide.FILE_B, aFlags)
        _selectedFlagIds.value = emptySet()
        _selectedFileBIds.value = emptySet()
        _selectedSubFlagIdsByParent.value = emptyMap()
        _selectedFileBSubFlagIdsByParent.value = emptyMap()
        recomputeComparison()
        recomputeDashboardStats()
        persistSessionsAsync()
        recordOp("Swapped File A ↔ File B", "${bMeta?.fileName ?: "Empty"} ↔ ${aMeta?.fileName ?: "Empty"}", true)
        viewModelScope.launch { _events.emit(TransferUiEvent.Toast("Swapped File A and File B")) }
    }

    fun restoreSavedSession() {
        viewModelScope.launch {
            _isLoadingFile.value = true
            try {
                val app = getApplication<Application>()
                val mapping = _mappingFlags.value.ifEmpty { repository.getAllFlags() }
                val rawA = withContext(Dispatchers.IO) { FlagTransferStorage.loadSessionRaw(app, TransferFileSide.FILE_A) }
                val rawB = withContext(Dispatchers.IO) { FlagTransferStorage.loadSessionRaw(app, TransferFileSide.FILE_B) }

                rawA?.let { (name, json, mod) ->
                    FlagTransferParserEngine.parseJsonString(json, name, mapping, lastModifiedMillis = mod).getOrNull()?.let {
                        applyLoadedFile(TransferFileSide.FILE_A, it.metadata, it.flags, createSnapshot = false)
                    }
                }
                rawB?.let { (name, json, mod) ->
                    FlagTransferParserEngine.parseJsonString(json, name, mapping, lastModifiedMillis = mod).getOrNull()?.let {
                        applyLoadedFile(TransferFileSide.FILE_B, it.metadata, it.flags, createSnapshot = false)
                    }
                }
                _hasSavedSession.value = false
                _events.emit(TransferUiEvent.Toast("Restored previous Transfer Manager session"))
            } finally {
                _isLoadingFile.value = false
            }
        }
    }

    fun dismissSavedSession() {
        FlagTransferStorage.clearSavedSession(getApplication())
        _hasSavedSession.value = false
    }

    fun restoreSnapshot(record: TransferSnapshotRecord) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val payload = withContext(Dispatchers.IO) { FlagTransferStorage.readSnapshotPayload(app, record.id) }
            if (payload == null) {
                _events.emit(TransferUiEvent.Toast("Snapshot file unavailable"))
                return@launch
            }
            val mapping = _mappingFlags.value.ifEmpty { repository.getAllFlags() }
            val parsed = withContext(Dispatchers.Default) {
                FlagTransferParserEngine.parseJsonString(payload.second, payload.first, mapping)
            }
            if (parsed.isSuccess) {
                val res = parsed.getOrThrow()
                applyLoadedFile(record.side, res.metadata, res.flags, createSnapshot = false)
                recordOp("Restored Snapshot", "${record.side.label}: ${record.fileName}", true)
                _events.emit(TransferUiEvent.Toast("Restored ${record.side.label} snapshot (${res.flags.size} flags)"))
            }
        }
    }

    private fun applyLoadedFile(
        side: TransferFileSide,
        metadata: TransferFileMetadata,
        flags: List<TransferUniversalFlag>,
        createSnapshot: Boolean
    ) {
        val pinSet = _pinnedKeys.value
        val bmSet = _bookmarkedKeys.value
        val decorated = flags.map { f ->
            val key = flagPersistKey(f)
            f.copy(
                isPinned = pinSet.contains(key),
                isBookmarked = bmSet.contains(key)
            )
        }
        if (side == TransferFileSide.FILE_A) {
            _fileAMetadata.value = metadata.copy(
                totalUniversalFlags = decorated.size,
                totalSubFlags = decorated.sumOf { it.subFlags.size }
            )
            setFlagsForSide(TransferFileSide.FILE_A, decorated)
            _selectedFlagIds.value = emptySet()
            _selectedSubFlagIdsByParent.value = emptyMap()
            _visibleLimitA.value = _pageSize.value
        } else {
            _fileBMetadata.value = metadata.copy(
                totalUniversalFlags = decorated.size,
                totalSubFlags = decorated.sumOf { it.subFlags.size }
            )
            setFlagsForSide(TransferFileSide.FILE_B, decorated)
            _selectedFileBIds.value = emptySet()
            _selectedFileBSubFlagIdsByParent.value = emptyMap()
            _visibleLimitB.value = _pageSize.value
        }
        if (createSnapshot) {
            viewModelScope.launch(Dispatchers.IO) {
                FlagTransferStorage.createSnapshot(getApplication(), side, decorated, metadata)
                _snapshots.value = FlagTransferStorage.loadSnapshotRecords(getApplication())
            }
        }
        recomputeComparison()
        recomputeDashboardStats()
        persistSessionsAsync()
    }

    private fun setFlagsForSide(side: TransferFileSide, flags: List<TransferUniversalFlag>) {
        val renumbered = FlagTransferEngine.renumberSequences(flags)
        val counts = LinkedHashMap<String, Int>(64)
        for (f in renumbered) {
            counts[f.category] = (counts[f.category] ?: 0) + 1
        }
        if (side == TransferFileSide.FILE_A) {
            _fileAFlags.value = renumbered
            _categoryCountsA.value = counts
            _searchIndexA.value = TransferSearchIndex(renumbered)
            _fileAMetadata.value = _fileAMetadata.value?.copy(
                totalUniversalFlags = renumbered.size,
                totalSubFlags = renumbered.sumOf { it.subFlags.size }
            )
        } else {
            _fileBFlags.value = renumbered
            _categoryCountsB.value = counts
            _searchIndexB.value = TransferSearchIndex(renumbered)
            _fileBMetadata.value = _fileBMetadata.value?.copy(
                totalUniversalFlags = renumbered.size,
                totalSubFlags = renumbered.sumOf { it.subFlags.size }
            )
        }
    }

    // --- Search, Filters, Pagination, Pins & Bookmarks ---

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        _visibleLimitA.value = _pageSize.value
    }

    fun commitSearchToHistory() {
        val q = _searchQuery.value.trim()
        if (q.isEmpty()) return
        val next = (listOf(q) + _recentSearches.value.filterNot { it.equals(q, ignoreCase = true) }).take(12)
        _recentSearches.value = next
        FlagTransferStorage.saveRecentSearches(getApplication(), next)
    }

    fun updateFileBSearchQuery(query: String) {
        _fileBSearchQuery.value = query
        _visibleLimitB.value = _pageSize.value
    }

    fun setFilterType(type: TransferFilterType) {
        _filterType.value = type
        _visibleLimitA.value = _pageSize.value
    }

    fun setCategoryFilter(category: String) {
        _categoryFilter.value = category
        _visibleLimitA.value = _pageSize.value
    }

    fun setFileBFilterType(type: TransferFilterType) {
        _fileBFilterType.value = type
        _visibleLimitB.value = _pageSize.value
    }

    fun setFileBCategoryFilter(category: String) {
        _fileBCategoryFilter.value = category
        _visibleLimitB.value = _pageSize.value
    }

    fun setSortOption(option: TransferSortOption) {
        _sortOption.value = option
    }

    fun setPageSize(size: Int) {
        _pageSize.value = size
        _visibleLimitA.value = size
        _visibleLimitB.value = size
    }

    fun loadMoreA() {
        _visibleLimitA.value = _visibleLimitA.value + _pageSize.value
    }

    fun loadMoreB() {
        _visibleLimitB.value = _visibleLimitB.value + _pageSize.value
    }

    fun toggleFlagExpanded(flagId: String) {
        val next = _expandedFlagIds.value.toMutableSet()
        if (!next.add(flagId)) next.remove(flagId)
        _expandedFlagIds.value = next
    }

    fun togglePinFlag(side: TransferFileSide, flagId: String) {
        val list = if (side == TransferFileSide.FILE_A) _fileAFlags.value else _fileBFlags.value
        val target = list.firstOrNull { it.id == flagId } ?: return
        val key = flagPersistKey(target)
        val nextPins = _pinnedKeys.value.toMutableSet()
        val pinnedNow = nextPins.add(key)
        if (!pinnedNow) nextPins.remove(key)
        _pinnedKeys.value = nextPins
        FlagTransferStorage.savePinnedKeys(getApplication(), nextPins)
        setFlagsForSide(side, list.map { if (it.id == flagId) it.copy(isPinned = pinnedNow) else it })
    }

    fun toggleBookmarkFlag(side: TransferFileSide, flagId: String) {
        val list = if (side == TransferFileSide.FILE_A) _fileAFlags.value else _fileBFlags.value
        val target = list.firstOrNull { it.id == flagId } ?: return
        val key = flagPersistKey(target)
        val nextBm = _bookmarkedKeys.value.toMutableSet()
        val bookmarkedNow = nextBm.add(key)
        if (!bookmarkedNow) nextBm.remove(key)
        _bookmarkedKeys.value = nextBm
        FlagTransferStorage.saveBookmarkedKeys(getApplication(), nextBm)
        setFlagsForSide(side, list.map { if (it.id == flagId) it.copy(isBookmarked = bookmarkedNow) else it })
    }

    private fun flagPersistKey(f: TransferUniversalFlag): String =
        if (f.code.isNotBlank()) f.code.trim() else f.name.trim().lowercase(Locale.ROOT)

    // --- Individual & Advanced Selection (Section 3 + Features 1–10) ---

    private fun buildFullSubSelectionMap(flags: List<TransferUniversalFlag>, parentIds: Set<String>): Map<String, Set<String>> {
        if (parentIds.isEmpty()) return emptyMap()
        val out = HashMap<String, Set<String>>(parentIds.size * 2)
        for (f in flags) {
            if (parentIds.contains(f.id) && f.subFlags.isNotEmpty()) {
                out[f.id] = f.subFlags.map { it.id }.toSet()
            }
        }
        return out
    }

    fun toggleFlagSelection(flagId: String) {
        val flag = _fileAFlags.value.firstOrNull { it.id == flagId } ?: return
        val nextParents = _selectedFlagIds.value.toMutableSet()
        val nextSubs = _selectedSubFlagIdsByParent.value.toMutableMap()
        if (flag.subFlags.isEmpty()) {
            if (!nextParents.add(flagId)) nextParents.remove(flagId)
        } else {
            val allSubIds = flag.subFlags.map { it.id }.toSet()
            val curSubs = nextSubs[flagId] ?: emptySet()
            val allCurrentlySelected = nextParents.contains(flagId) && curSubs.size == allSubIds.size
            if (allCurrentlySelected) {
                nextParents.remove(flagId)
                nextSubs.remove(flagId)
            } else {
                nextParents.add(flagId)
                nextSubs[flagId] = allSubIds
            }
        }
        _selectedFlagIds.value = nextParents
        _selectedSubFlagIdsByParent.value = nextSubs
        recomputeDashboardStats()
    }

    fun toggleSubFlagSelection(parentId: String, subId: String) {
        val nextParents = _selectedFlagIds.value.toMutableSet()
        val map = _selectedSubFlagIdsByParent.value.toMutableMap()
        val current = (map[parentId] ?: emptySet()).toMutableSet()
        if (!current.add(subId)) current.remove(subId)
        if (current.isEmpty()) {
            map.remove(parentId)
            nextParents.remove(parentId)
        } else {
            map[parentId] = current
            nextParents.add(parentId)
        }
        _selectedFlagIds.value = nextParents
        _selectedSubFlagIdsByParent.value = map
        recomputeDashboardStats()
    }

    fun selectAllFlagsInA() {
        val all = _fileAFlags.value
        val allIds = all.map { it.id }.toSet()
        _selectedFlagIds.value = allIds
        _selectedSubFlagIdsByParent.value = buildFullSubSelectionMap(all, allIds)
        recomputeDashboardStats()
    }

    fun deselectAllFlagsInA() {
        _selectedFlagIds.value = emptySet()
        _selectedSubFlagIdsByParent.value = emptyMap()
        recomputeDashboardStats()
    }

    fun invertSelectionInA() {
        val all = _fileAFlags.value
        val allIds = all.map { it.id }.toSet()
        val nextIds = allIds - _selectedFlagIds.value
        _selectedFlagIds.value = nextIds
        _selectedSubFlagIdsByParent.value = buildFullSubSelectionMap(all, nextIds)
        recomputeDashboardStats()
    }

    fun selectByCategory(category: String) {
        selectCategoryFlags(TransferFileSide.FILE_A, category, includeSubFlags = true)
    }

    /**
     * Category-wise universal + subflag selection for File A or File B independently.
     * Preserves selections in all other categories and keeps parent-child synced.
     */
    fun selectCategoryFlags(
        side: TransferFileSide,
        category: String,
        includeSubFlags: Boolean = true
    ) {
        val source = if (side == TransferFileSide.FILE_A) _fileAFlags.value else _fileBFlags.value
        val matching = if (category == "All Categories") source else source.filter {
            it.category.equals(category, ignoreCase = true)
        }
        val ids = matching.map { it.id }.toSet()
        if (side == TransferFileSide.FILE_A) {
            _selectedFlagIds.value = _selectedFlagIds.value + ids
            if (includeSubFlags) {
                val subMap = _selectedSubFlagIdsByParent.value.toMutableMap()
                for (f in matching) {
                    if (f.subFlags.isNotEmpty()) {
                        subMap[f.id] = f.subFlags.map { it.id }.toSet()
                    }
                }
                _selectedSubFlagIdsByParent.value = subMap
            }
        } else {
            _selectedFileBIds.value = _selectedFileBIds.value + ids
            if (includeSubFlags) {
                val subMap = _selectedFileBSubFlagIdsByParent.value.toMutableMap()
                for (f in matching) {
                    if (f.subFlags.isNotEmpty()) {
                        subMap[f.id] = f.subFlags.map { it.id }.toSet()
                    }
                }
                _selectedFileBSubFlagIdsByParent.value = subMap
            }
        }
        recomputeDashboardStats()
        viewModelScope.launch {
            _events.emit(
                TransferUiEvent.Toast(
                    "Selected ${ids.size} $category flags in ${side.label}"
                )
            )
        }
    }

    fun deselectCategoryFlags(
        side: TransferFileSide,
        category: String,
        includeSubFlags: Boolean = true
    ) {
        val source = if (side == TransferFileSide.FILE_A) _fileAFlags.value else _fileBFlags.value
        val ids = (if (category == "All Categories") source else source.filter {
            it.category.equals(category, ignoreCase = true)
        }).map { it.id }.toSet()
        if (side == TransferFileSide.FILE_A) {
            _selectedFlagIds.value = _selectedFlagIds.value - ids
            if (includeSubFlags) {
                val subMap = _selectedSubFlagIdsByParent.value.toMutableMap()
                ids.forEach { subMap.remove(it) }
                _selectedSubFlagIdsByParent.value = subMap
            }
        } else {
            _selectedFileBIds.value = _selectedFileBIds.value - ids
            if (includeSubFlags) {
                val subMap = _selectedFileBSubFlagIdsByParent.value.toMutableMap()
                ids.forEach { subMap.remove(it) }
                _selectedFileBSubFlagIdsByParent.value = subMap
            }
        }
        recomputeDashboardStats()
        viewModelScope.launch {
            _events.emit(
                TransferUiEvent.Toast(
                    "Deselected ${ids.size} $category flags in ${side.label}"
                )
            )
        }
    }

    fun selectCategorySubFlags(side: TransferFileSide, category: String) {
        val source = if (side == TransferFileSide.FILE_A) _fileAFlags.value else _fileBFlags.value
        val matching = if (category == "All Categories") source else source.filter {
            it.category.equals(category, ignoreCase = true)
        }
        val subMap = (if (side == TransferFileSide.FILE_A) _selectedSubFlagIdsByParent.value else _selectedFileBSubFlagIdsByParent.value).toMutableMap()
        val parentSet = (if (side == TransferFileSide.FILE_A) _selectedFlagIds.value else _selectedFileBIds.value).toMutableSet()
        var subCount = 0
        for (f in matching) {
            if (f.subFlags.isNotEmpty()) {
                subMap[f.id] = f.subFlags.map { it.id }.toSet()
                parentSet.add(f.id)
                subCount += f.subFlags.size
            }
        }
        if (side == TransferFileSide.FILE_A) {
            _selectedSubFlagIdsByParent.value = subMap
            _selectedFlagIds.value = parentSet
        } else {
            _selectedFileBSubFlagIdsByParent.value = subMap
            _selectedFileBIds.value = parentSet
        }
        recomputeDashboardStats()
        viewModelScope.launch {
            _events.emit(TransferUiEvent.Toast("Selected $subCount subflags in $category (${side.label})"))
        }
    }

    fun deselectCategorySubFlags(side: TransferFileSide, category: String) {
        val source = if (side == TransferFileSide.FILE_A) _fileAFlags.value else _fileBFlags.value
        val matchingWithSubs = (if (category == "All Categories") source else source.filter {
            it.category.equals(category, ignoreCase = true)
        }).filter { it.subFlags.isNotEmpty() }.map { it.id }.toSet()
        val subMap = (if (side == TransferFileSide.FILE_A) _selectedSubFlagIdsByParent.value else _selectedFileBSubFlagIdsByParent.value).toMutableMap()
        matchingWithSubs.forEach { subMap.remove(it) }
        if (side == TransferFileSide.FILE_A) {
            _selectedSubFlagIdsByParent.value = subMap
            _selectedFlagIds.value = _selectedFlagIds.value - matchingWithSubs
        } else {
            _selectedFileBSubFlagIdsByParent.value = subMap
            _selectedFileBIds.value = _selectedFileBIds.value - matchingWithSubs
        }
        recomputeDashboardStats()
    }

    fun selectOnlyWithSubFlags() {
        val matching = _fileAFlags.value.filter { it.subFlags.isNotEmpty() }
        val ids = matching.map { it.id }.toSet()
        _selectedFlagIds.value = ids
        _selectedSubFlagIdsByParent.value = buildFullSubSelectionMap(matching, ids)
        recomputeDashboardStats()
    }

    fun selectOnlyWithoutSubFlags() {
        _selectedFlagIds.value = _fileAFlags.value.filter { it.subFlags.isEmpty() }.map { it.id }.toSet()
        _selectedSubFlagIdsByParent.value = emptyMap()
        recomputeDashboardStats()
    }

    fun selectSearchResults() {
        val matching = _filteredFileAFlags.value
        val ids = matching.map { it.id }.toSet()
        _selectedFlagIds.value = _selectedFlagIds.value + ids
        _selectedSubFlagIdsByParent.value = _selectedSubFlagIdsByParent.value + buildFullSubSelectionMap(matching, ids)
        recomputeDashboardStats()
        viewModelScope.launch { _events.emit(TransferUiEvent.Toast("Selected ${ids.size} matching flags")) }
    }

    fun selectByNumberRange(startNum: Int, endNum: Int) {
        selectByNumberRange(TransferFileSide.FILE_A, startNum, endNum, applyCategoryFilter = false, replaceExisting = false)
    }

    /**
     * Feature 4: Select by Flag Number Range independently for File A or File B,
     * optionally scoped to the side's active category filter.
     */
    fun selectByNumberRange(
        side: TransferFileSide,
        startNum: Int,
        endNum: Int,
        applyCategoryFilter: Boolean = true,
        replaceExisting: Boolean = true
    ) {
        val allSideFlags = if (side == TransferFileSide.FILE_A) _fileAFlags.value else _fileBFlags.value
        val activeCat = if (side == TransferFileSide.FILE_A) _categoryFilter.value else _fileBCategoryFilter.value
        val scoped = if (applyCategoryFilter && activeCat != "All Categories") {
            allSideFlags.filter { it.category.equals(activeCat, ignoreCase = true) }
        } else {
            allSideFlags
        }
        val ids = FlagTransferEngine.selectByNumberRange(scoped, startNum, endNum)
        val subs = buildFullSubSelectionMap(allSideFlags, ids)
        if (side == TransferFileSide.FILE_A) {
            _selectedFlagIds.value = if (replaceExisting) ids else (_selectedFlagIds.value + ids)
            _selectedSubFlagIdsByParent.value = if (replaceExisting) subs else (_selectedSubFlagIdsByParent.value + subs)
        } else {
            _selectedFileBIds.value = if (replaceExisting) ids else (_selectedFileBIds.value + ids)
            _selectedFileBSubFlagIdsByParent.value = if (replaceExisting) subs else (_selectedFileBSubFlagIdsByParent.value + subs)
        }
        recomputeDashboardStats()
        val lo = minOf(startNum, endNum)
        val hi = maxOf(startNum, endNum)
        val catNote = if (applyCategoryFilter && activeCat != "All Categories") " in $activeCat" else ""
        viewModelScope.launch {
            _events.emit(TransferUiEvent.Toast("Selected ${ids.size} flags (#$lo–#$hi$catNote) in ${side.label}"))
        }
    }

    fun selectByCodeRange(minCode: Long, maxCode: Long) {
        val all = _fileAFlags.value
        val ids = FlagTransferEngine.selectByCodeRange(all, minCode, maxCode)
        _selectedFlagIds.value = _selectedFlagIds.value + ids
        _selectedSubFlagIdsByParent.value = _selectedSubFlagIdsByParent.value + buildFullSubSelectionMap(all, ids)
        recomputeDashboardStats()
        viewModelScope.launch { _events.emit(TransferUiEvent.Toast("Selected ${ids.size} flags by code range")) }
    }

    fun selectByUniversalName(query: String) {
        val all = _fileAFlags.value
        val ids = FlagTransferEngine.selectByUniversalNameQuery(all, query)
        _selectedFlagIds.value = _selectedFlagIds.value + ids
        _selectedSubFlagIdsByParent.value = _selectedSubFlagIdsByParent.value + buildFullSubSelectionMap(all, ids)
        recomputeDashboardStats()
        viewModelScope.launch { _events.emit(TransferUiEvent.Toast("Selected ${ids.size} flags matching '$query'")) }
    }

    fun selectBySubFlagCount(minCount: Int, maxCount: Int?) {
        val all = _fileAFlags.value
        val ids = FlagTransferEngine.selectBySubFlagCount(all, minCount, maxCount)
        _selectedFlagIds.value = _selectedFlagIds.value + ids
        _selectedSubFlagIdsByParent.value = _selectedSubFlagIdsByParent.value + buildFullSubSelectionMap(all, ids)
        recomputeDashboardStats()
        viewModelScope.launch { _events.emit(TransferUiEvent.Toast("Selected ${ids.size} flags by subflag count")) }
    }

    fun saveSelectionGroup(name: String) {
        saveSelectionCollection(TransferFileSide.FILE_A, name)
    }

    /**
     * Feature 5: Selection Collections (Save, Rename, Restore, Delete, Export, Copy to File B)
     * kept strictly independent per side (File A vs File B).
     */
    fun saveSelectionCollection(side: TransferFileSide, name: String) {
        val allFlags = if (side == TransferFileSide.FILE_A) _fileAFlags.value else _fileBFlags.value
        val selIds = if (side == TransferFileSide.FILE_A) _selectedFlagIds.value else _selectedFileBIds.value
        val subSelMap = if (side == TransferFileSide.FILE_A) _selectedSubFlagIdsByParent.value else _selectedFileBSubFlagIdsByParent.value
        val selected = allFlags.filter { selIds.contains(it.id) }
        if (selected.isEmpty() && subSelMap.isEmpty()) {
            viewModelScope.launch { _events.emit(TransferUiEvent.Toast("Select flags in ${side.label} first")) }
            return
        }
        val parentById = allFlags.associateBy { it.id }
        val subKeys = subSelMap.flatMap { (pId, subSet) ->
            val parent = parentById[pId]
            val pKey = parent?.let { flagPersistKey(it) } ?: ""
            parent?.subFlags?.filter { subSet.contains(it.id) }?.map { "$pKey::${it.code}:${it.name}" }.orEmpty()
        }
        val group = SavedSelectionGroup(
            name = name.ifBlank { "${side.label} (${selected.size} flags)" },
            side = side,
            flagCodes = selected.map { it.code }.filter { it.isNotBlank() },
            flagNames = selected.map { it.name },
            subFlagKeys = subKeys
        )
        val updated = listOf(group) + _selectionGroups.value
        _selectionGroups.value = updated
        FlagTransferStorage.saveSelectionGroups(getApplication(), updated)
        viewModelScope.launch { _events.emit(TransferUiEvent.Toast("Saved collection '${group.name}' for ${side.label}")) }
    }

    fun renameSelectionCollection(groupId: String, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        val updated = _selectionGroups.value.map {
            if (it.id == groupId) it.copy(name = clean) else it
        }
        _selectionGroups.value = updated
        FlagTransferStorage.saveSelectionGroups(getApplication(), updated)
        viewModelScope.launch { _events.emit(TransferUiEvent.Toast("Renamed collection to '$clean'")) }
    }

    fun restoreSelectionGroup(group: SavedSelectionGroup) {
        restoreSelectionCollection(group.side, group)
    }

    fun restoreSelectionCollection(side: TransferFileSide, group: SavedSelectionGroup) {
        val targetFlags = if (side == TransferFileSide.FILE_A) _fileAFlags.value else _fileBFlags.value
        val codeSet = group.flagCodes.toSet()
        val nameSet = group.flagNames.map { it.lowercase(Locale.ROOT) }.toSet()
        val matchedIds = targetFlags.filter {
            (it.code.isNotBlank() && codeSet.contains(it.code)) || nameSet.contains(it.name.lowercase(Locale.ROOT))
        }.map { it.id }.toSet()

        if (side == TransferFileSide.FILE_A) {
            _selectedFlagIds.value = matchedIds
        } else {
            _selectedFileBIds.value = matchedIds
        }

        if (group.subFlagKeys.isNotEmpty()) {
            val subMap = HashMap<String, Set<String>>()
            val keySet = group.subFlagKeys.toSet()
            for (parent in targetFlags) {
                val pKey = flagPersistKey(parent)
                val matchedSubs = parent.subFlags.filter { s ->
                    keySet.contains("$pKey::${s.code}:${s.name}")
                }.map { it.id }.toSet()
                if (matchedSubs.isNotEmpty()) subMap[parent.id] = matchedSubs
            }
            if (side == TransferFileSide.FILE_A) _selectedSubFlagIdsByParent.value = subMap
            else _selectedFileBSubFlagIdsByParent.value = subMap
        }
        recomputeDashboardStats()
        viewModelScope.launch { _events.emit(TransferUiEvent.Toast("Restored ${matchedIds.size} flags from '${group.name}' in ${side.label}")) }
    }

    fun deleteSelectionGroup(groupId: String) {
        val updated = _selectionGroups.value.filterNot { it.id == groupId }
        _selectionGroups.value = updated
        FlagTransferStorage.saveSelectionGroups(getApplication(), updated)
    }

    fun resolveFlagsForCollection(group: SavedSelectionGroup): List<TransferUniversalFlag> {
        val sourceList = if (group.side == TransferFileSide.FILE_A) _fileAFlags.value else _fileBFlags.value
        val codeSet = group.flagCodes.toSet()
        val nameSet = group.flagNames.map { it.lowercase(Locale.ROOT) }.toSet()
        return sourceList.filter {
            (it.code.isNotBlank() && codeSet.contains(it.code)) || nameSet.contains(it.name.lowercase(Locale.ROOT))
        }
    }

    fun buildCollectionExportJson(group: SavedSelectionGroup): String {
        val resolved = resolveFlagsForCollection(group)
        val meta = if (group.side == TransferFileSide.FILE_A) {
            _fileAMetadata.value ?: TransferFileMetadata(fileName = "${group.name}.json")
        } else {
            _fileBMetadata.value ?: TransferFileMetadata(fileName = "${group.name}.json")
        }
        return if (resolved.isNotEmpty()) {
            FlagTransferParserEngine.serializeToJsonString(resolved, meta, pretty = true)
        } else {
            org.json.JSONObject().apply {
                put("collectionName", group.name)
                put("side", group.side.name)
                put("flagCodes", org.json.JSONArray(group.flagCodes))
                put("flagNames", org.json.JSONArray(group.flagNames))
                put("subFlagKeys", org.json.JSONArray(group.subFlagKeys))
            }.toString(2)
        }
    }

    fun exportSelectionCollectionToUri(uri: Uri, group: SavedSelectionGroup) {
        viewModelScope.launch {
            try {
                val app = getApplication<Application>()
                val resolved = withContext(Dispatchers.Default) { resolveFlagsForCollection(group) }
                val meta = if (group.side == TransferFileSide.FILE_A) {
                    _fileAMetadata.value ?: TransferFileMetadata(fileName = "${group.name}.json")
                } else {
                    _fileBMetadata.value ?: TransferFileMetadata(fileName = "${group.name}.json")
                }
                withContext(Dispatchers.IO) {
                    if (resolved.isNotEmpty()) {
                        StreamingJsonIo.writeToUriStreaming(app, uri, "flag_transfer") { sink ->
                            FlagTransferParserEngine.writeToSink(sink, resolved, meta, pretty = true)
                        }
                    } else {
                        val payload = buildCollectionExportJson(group)
                        StreamingJsonIo.writeTextToUriStreaming(app, uri, payload, "flag_transfer")
                    }
                }
                _events.emit(TransferUiEvent.Toast("Exported collection '${group.name}'"))
            } catch (e: Exception) {
                _events.emit(TransferUiEvent.Toast("Collection export failed: ${e.message}"))
            }
        }
    }

    fun copySelectionCollectionToFileB(group: SavedSelectionGroup) {
        val codeSet = group.flagCodes.toSet()
        val nameSet = group.flagNames.map { it.lowercase(Locale.ROOT) }.toSet()
        val candidates = _fileAFlags.value.filter {
            (it.code.isNotBlank() && codeSet.contains(it.code)) || nameSet.contains(it.name.lowercase(Locale.ROOT))
        }
        if (candidates.isEmpty()) {
            viewModelScope.launch { _events.emit(TransferUiEvent.Toast("No matching flags in File A for '${group.name}'")) }
            return
        }
        val subMap = HashMap<String, Set<String>>()
        if (group.subFlagKeys.isNotEmpty()) {
            val keySet = group.subFlagKeys.toSet()
            for (parent in candidates) {
                val pKey = flagPersistKey(parent)
                val matchedSubs = parent.subFlags.filter { s ->
                    keySet.contains("$pKey::${s.code}:${s.name}")
                }.map { it.id }.toSet()
                if (matchedSubs.isNotEmpty()) subMap[parent.id] = matchedSubs
            }
        }
        val destFormat = _fileBMetadata.value?.format ?: _fileAMetadata.value?.format ?: TransferFileFormat.MAPPING_ARRAY
        _pendingTransfer.value = FlagTransferEngine.analyzePendingTransfer(
            title = "Copy collection '${group.name}' (${candidates.size} flags) to File B?",
            candidates = candidates,
            destinationFlags = _fileBFlags.value,
            selectedSubFlagIdsByParentId = subMap,
            toFileB = true,
            isCopyAllAction = false,
            defaultAction = _defaultConflictAction.value,
            destinationFormat = destFormat
        )
    }

    // --- File B Selection, Delete & Restore ---

    fun toggleFileBSelection(flagId: String) {
        val flag = _fileBFlags.value.firstOrNull { it.id == flagId } ?: return
        val nextParents = _selectedFileBIds.value.toMutableSet()
        val nextSubs = _selectedFileBSubFlagIdsByParent.value.toMutableMap()
        if (flag.subFlags.isEmpty()) {
            if (!nextParents.add(flagId)) nextParents.remove(flagId)
        } else {
            val allSubIds = flag.subFlags.map { it.id }.toSet()
            val curSubs = nextSubs[flagId] ?: emptySet()
            val allCurrentlySelected = nextParents.contains(flagId) && curSubs.size == allSubIds.size
            if (allCurrentlySelected) {
                nextParents.remove(flagId)
                nextSubs.remove(flagId)
            } else {
                nextParents.add(flagId)
                nextSubs[flagId] = allSubIds
            }
        }
        _selectedFileBIds.value = nextParents
        _selectedFileBSubFlagIdsByParent.value = nextSubs
    }

    fun toggleFileBSubFlagSelection(parentId: String, subId: String) {
        val nextParents = _selectedFileBIds.value.toMutableSet()
        val map = _selectedFileBSubFlagIdsByParent.value.toMutableMap()
        val current = (map[parentId] ?: emptySet()).toMutableSet()
        if (!current.add(subId)) current.remove(subId)
        if (current.isEmpty()) {
            map.remove(parentId)
            nextParents.remove(parentId)
        } else {
            map[parentId] = current
            nextParents.add(parentId)
        }
        _selectedFileBIds.value = nextParents
        _selectedFileBSubFlagIdsByParent.value = map
    }

    fun selectAllFileB() {
        val all = _fileBFlags.value
        val allIds = all.map { it.id }.toSet()
        _selectedFileBIds.value = allIds
        _selectedFileBSubFlagIdsByParent.value = buildFullSubSelectionMap(all, allIds)
    }

    fun deselectAllFileB() {
        _selectedFileBIds.value = emptySet()
        _selectedFileBSubFlagIdsByParent.value = emptyMap()
    }

    // --- Sub-Flag Enable / Disable Controls (Bug A.2) ---

    fun setSubFlagEnabled(
        side: TransferFileSide,
        parentFlagId: String,
        subFlagId: String,
        enabled: Boolean
    ) {
        val list = if (side == TransferFileSide.FILE_A) _fileAFlags.value else _fileBFlags.value
        val beforeFlag = list.firstOrNull { it.id == parentFlagId } ?: return
        val targetSub = beforeFlag.subFlags.firstOrNull { it.id == subFlagId } ?: return
        if (!targetSub.isBooleanValue) {
            viewModelScope.launch {
                _events.emit(TransferUiEvent.Toast("${targetSub.name} is non-boolean and kept unchanged"))
            }
            return
        }
        val (updatedList, updatedFlag) = FlagTransferEngine.setSingleSubFlagEnabled(
            flags = list,
            parentFlagId = parentFlagId,
            subFlagId = subFlagId,
            enabled = enabled
        )
        if (updatedFlag == null) return
        setFlagsForSide(side, updatedList)
        val diffs = FlagTransferEngine.computeEditChangeEntries(beforeFlag, updatedFlag)
        if (diffs.isNotEmpty()) {
            _changeHistory.value = (diffs + _changeHistory.value).take(200)
        }
        recomputeComparison()
        recomputeDashboardStats()
        persistSessionsAsync()
        val stateLabel = if (enabled) "Enabled" else "Disabled"
        recordOp("$stateLabel subflag", "${updatedFlag.name} → ${targetSub.name}", true)
    }

    fun setAllSubFlagsEnabledForParent(
        side: TransferFileSide,
        parentFlagId: String,
        enabled: Boolean
    ) {
        val list = if (side == TransferFileSide.FILE_A) _fileAFlags.value else _fileBFlags.value
        val (updatedList, count) = FlagTransferEngine.setAllSubFlagsEnabledInParent(list, parentFlagId, enabled)
        if (count == 0) return
        setFlagsForSide(side, updatedList)
        recomputeComparison()
        recomputeDashboardStats()
        persistSessionsAsync()
        val verb = if (enabled) "Enabled" else "Disabled"
        viewModelScope.launch { _events.emit(TransferUiEvent.Toast("$verb $count boolean subflag(s)")) }
    }

    fun setSelectedSubFlagsEnabled(
        side: TransferFileSide,
        enabled: Boolean
    ) {
        val list = if (side == TransferFileSide.FILE_A) _fileAFlags.value else _fileBFlags.value
        val selParents = if (side == TransferFileSide.FILE_A) _selectedFlagIds.value else _selectedFileBIds.value
        val selSubs = if (side == TransferFileSide.FILE_A) _selectedSubFlagIdsByParent.value else _selectedFileBSubFlagIdsByParent.value
        val (updatedList, count) = FlagTransferEngine.setSelectedSubFlagsEnabled(list, selParents, selSubs, enabled)
        if (count == 0) {
            viewModelScope.launch { _events.emit(TransferUiEvent.Toast("Select boolean subflags in ${side.label} first")) }
            return
        }
        setFlagsForSide(side, updatedList)
        recomputeComparison()
        recomputeDashboardStats()
        persistSessionsAsync()
        val verb = if (enabled) "Enabled" else "Disabled"
        recordOp("Bulk $verb subflags", "$count subflag(s) in ${side.label}", true)
        viewModelScope.launch { _events.emit(TransferUiEvent.Toast("$verb $count selected subflag(s) in ${side.label}")) }
    }

    fun deleteFlagFromFileB(flagId: String) {
        val current = _fileBFlags.value
        val target = current.firstOrNull { it.id == flagId } ?: return
        deletedFileBStack.addFirst(listOf(target))
        _deletedFileBCount.value = deletedFileBStack.sumOf { it.size }
        setFlagsForSide(TransferFileSide.FILE_B, current.filterNot { it.id == flagId })
        _selectedFileBIds.value = _selectedFileBIds.value - flagId
        _selectedFileBSubFlagIdsByParent.value = _selectedFileBSubFlagIdsByParent.value - flagId
        recomputeComparison()
        recomputeDashboardStats()
        persistSessionsAsync()
        recordOp("Deleted from File B", "${target.code}:${target.name}", true)
    }

    fun deleteSelectedFromFileB() {
        val sel = _selectedFileBIds.value
        if (sel.isEmpty()) return
        val current = _fileBFlags.value
        val toDelete = current.filter { sel.contains(it.id) }
        if (toDelete.isEmpty()) return
        deletedFileBStack.addFirst(toDelete)
        _deletedFileBCount.value = deletedFileBStack.sumOf { it.size }
        setFlagsForSide(TransferFileSide.FILE_B, current.filterNot { sel.contains(it.id) })
        _selectedFileBIds.value = emptySet()
        _selectedFileBSubFlagIdsByParent.value = emptyMap()
        recomputeComparison()
        recomputeDashboardStats()
        persistSessionsAsync()
        recordOp("Deleted ${toDelete.size} flags from File B", "Available for session restore", true)
        viewModelScope.launch { _events.emit(TransferUiEvent.Toast("Removed ${toDelete.size} flags from File B")) }
    }

    fun restoreLastDeletedFromFileB() {
        if (deletedFileBStack.isEmpty()) return
        val restored = deletedFileBStack.removeFirst()
        _deletedFileBCount.value = deletedFileBStack.sumOf { it.size }
        setFlagsForSide(TransferFileSide.FILE_B, _fileBFlags.value + restored)
        recomputeComparison()
        recomputeDashboardStats()
        persistSessionsAsync()
        viewModelScope.launch { _events.emit(TransferUiEvent.Toast("Restored ${restored.size} deleted File B entries")) }
    }

    // --- Transfer Preparation, Conflict Handling, Batch Processing, Pause/Resume/Cancel/Undo ---

    fun prepareTransferSelectedToB() {
        val selIds = _selectedFlagIds.value
        val subSelectionMap = _selectedSubFlagIdsByParent.value
        val candidates = _fileAFlags.value.filter {
            selIds.contains(it.id) || subSelectionMap.containsKey(it.id)
        }
        if (candidates.isEmpty()) {
            viewModelScope.launch { _events.emit(TransferUiEvent.Toast("Select at least 1 flag in File A first")) }
            return
        }
        val destFlags = _fileBFlags.value
        val destFormat = _fileBMetadata.value?.format ?: _fileAMetadata.value?.format ?: TransferFileFormat.MAPPING_ARRAY
        val req = FlagTransferEngine.analyzePendingTransfer(
            title = "${candidates.size} universal flag${if (candidates.size == 1) "" else "s"} selected. Transfer to File B?",
            candidates = candidates,
            destinationFlags = destFlags,
            selectedSubFlagIdsByParentId = subSelectionMap,
            toFileB = true,
            isCopyAllAction = false,
            defaultAction = _defaultConflictAction.value,
            destinationFormat = destFormat
        )
        _pendingTransfer.value = req
    }

    fun prepareTransferSingleFlagToB(flag: TransferUniversalFlag) {
        val destFormat = _fileBMetadata.value?.format ?: _fileAMetadata.value?.format ?: TransferFileFormat.MAPPING_ARRAY
        val subSelection = _selectedSubFlagIdsByParent.value[flag.id]
        val subMap = if (!subSelection.isNullOrEmpty()) mapOf(flag.id to subSelection) else emptyMap()
        val req = FlagTransferEngine.analyzePendingTransfer(
            title = "Transfer Flag #${flag.sequenceNumber} (${flag.name}) to File B?",
            candidates = listOf(flag),
            destinationFlags = _fileBFlags.value,
            selectedSubFlagIdsByParentId = subMap,
            toFileB = true,
            isCopyAllAction = false,
            defaultAction = _defaultConflictAction.value,
            destinationFormat = destFormat
        )
        _pendingTransfer.value = req
    }

    fun prepareTransferSelectedCategoryToB(category: String) {
        val targetCat = if (category == "All Categories") _categoryFilter.value else category
        val candidates = if (targetCat == "All Categories") {
            _fileAFlags.value.filter { _selectedFlagIds.value.contains(it.id) }
        } else {
            _fileAFlags.value.filter { it.category.equals(targetCat, ignoreCase = true) }
        }
        if (candidates.isEmpty()) {
            viewModelScope.launch { _events.emit(TransferUiEvent.Toast("No flags found in category '$targetCat'")) }
            return
        }
        val destFormat = _fileBMetadata.value?.format ?: _fileAMetadata.value?.format ?: TransferFileFormat.MAPPING_ARRAY
        val req = FlagTransferEngine.analyzePendingTransfer(
            title = "${candidates.size} flags in category '$targetCat'. Transfer to File B?",
            candidates = candidates,
            destinationFlags = _fileBFlags.value,
            toFileB = true,
            isCopyAllAction = false,
            defaultAction = _defaultConflictAction.value,
            destinationFormat = destFormat
        )
        _pendingTransfer.value = req
    }

    fun prepareTransferSelectedSubFlagsToB(parentOverride: TransferUniversalFlag? = null, subIdsOverride: Set<String>? = null) {
        val subMap = if (parentOverride != null && !subIdsOverride.isNullOrEmpty()) {
            mapOf(parentOverride.id to subIdsOverride)
        } else if (parentOverride != null) {
            val allSubIds = parentOverride.subFlags.map { it.id }.toSet()
            mapOf(parentOverride.id to allSubIds)
        } else {
            _selectedSubFlagIdsByParent.value
        }

        if (subMap.isEmpty()) {
            viewModelScope.launch { _events.emit(TransferUiEvent.Toast("Expand a universal flag and select subflags first")) }
            return
        }

        val candidates = _fileAFlags.value.filter { subMap.containsKey(it.id) }
        if (candidates.isEmpty()) return
        val totalSubCount = subMap.values.sumOf { it.size }
        val destFormat = _fileBMetadata.value?.format ?: _fileAMetadata.value?.format ?: TransferFileFormat.MAPPING_ARRAY
        val req = FlagTransferEngine.analyzePendingTransfer(
            title = "$totalSubCount subflag${if (totalSubCount == 1) "" else "s"} across ${candidates.size} parent flag${if (candidates.size == 1) "" else "s"}. Transfer to File B?",
            candidates = candidates,
            destinationFlags = _fileBFlags.value,
            selectedSubFlagIdsByParentId = subMap,
            toFileB = true,
            isCopyAllAction = false,
            defaultAction = _defaultConflictAction.value,
            destinationFormat = destFormat
        )
        _pendingTransfer.value = req
    }

    fun prepareTransferSingleSubFlagToB(parent: TransferUniversalFlag, subFlag: TransferSubFlag) {
        prepareTransferSelectedSubFlagsToB(parent, setOf(subFlag.id))
    }

    fun prepareCopyAllToB() {
        val all = _fileAFlags.value
        if (all.isEmpty()) {
            viewModelScope.launch { _events.emit(TransferUiEvent.Toast("Import File A first")) }
            return
        }
        val destFormat = _fileBMetadata.value?.format ?: _fileAMetadata.value?.format ?: TransferFileFormat.MAPPING_ARRAY
        val req = FlagTransferEngine.analyzePendingTransfer(
            title = "Copy All Warning: All ${all.size} universal flags in File A will be transferred to File B. Continue?",
            candidates = all,
            destinationFlags = _fileBFlags.value,
            toFileB = true,
            isCopyAllAction = true,
            defaultAction = _defaultConflictAction.value,
            destinationFormat = destFormat
        )
        _pendingTransfer.value = req
    }

    fun prepareTransferFromBToA(singleFlag: TransferUniversalFlag? = null) {
        val bSubMap = _selectedFileBSubFlagIdsByParent.value
        val candidates = if (singleFlag != null) {
            listOf(singleFlag)
        } else {
            val selParentIds = _selectedFileBIds.value
            val subParentIds = bSubMap.keys
            _fileBFlags.value.filter { selParentIds.contains(it.id) || subParentIds.contains(it.id) }
        }
        if (candidates.isEmpty()) {
            viewModelScope.launch { _events.emit(TransferUiEvent.Toast("Select flags in File B to copy back to File A")) }
            return
        }
        val effectiveSubMap = if (singleFlag != null) {
            val singleSubs = bSubMap[singleFlag.id]
            if (!singleSubs.isNullOrEmpty()) mapOf(singleFlag.id to singleSubs) else emptyMap()
        } else {
            bSubMap
        }
        val destFormat = _fileAMetadata.value?.format ?: _fileBMetadata.value?.format ?: TransferFileFormat.MAPPING_ARRAY
        val req = FlagTransferEngine.analyzePendingTransfer(
            title = "${candidates.size} File B flag${if (candidates.size == 1) "" else "s"} selected. Copy back to File A?",
            candidates = candidates,
            destinationFlags = _fileAFlags.value,
            selectedSubFlagIdsByParentId = effectiveSubMap,
            toFileB = false,
            isCopyAllAction = false,
            defaultAction = _defaultConflictAction.value,
            destinationFormat = destFormat
        )
        _pendingTransfer.value = req
    }

    fun updateConflictActionForItem(incomingId: String, action: ConflictResolutionAction) {
        val current = _pendingTransfer.value ?: return
        val updated = current.conflicts.map {
            if (it.incomingFlag.id == incomingId) it.copy(selectedAction = action) else it
        }
        _pendingTransfer.value = current.copy(conflicts = updated)
    }

    fun applyActionToAllPendingConflicts(action: ConflictResolutionAction, saveAsDefault: Boolean = false) {
        val current = _pendingTransfer.value ?: return
        val updated = current.conflicts.map {
            val safeAction = if (action == ConflictResolutionAction.KEEP_BOTH && !it.canKeepBoth) {
                ConflictResolutionAction.MERGE_SUBFLAGS
            } else action
            it.copy(selectedAction = safeAction)
        }
        _pendingTransfer.value = current.copy(conflicts = updated)
        if (saveAsDefault) {
            _defaultConflictAction.value = action
            FlagTransferStorage.saveDefaultConflictAction(getApplication(), action)
        }
    }

    fun dismissPendingTransfer() {
        _pendingTransfer.value = null
    }

    fun confirmPendingTransfer() {
        val req = _pendingTransfer.value ?: return
        _pendingTransfer.value = null
        executePendingTransferBatched(req)
    }

    fun pauseBatchTransfer() {
        batchControl.pause()
        _batchProgress.value = _batchProgress.value.copy(isPaused = true)
    }

    fun resumeBatchTransfer() {
        batchControl.resume()
        _batchProgress.value = _batchProgress.value.copy(isPaused = false)
    }

    fun cancelBatchTransfer() {
        batchControl.cancel()
        _batchProgress.value = _batchProgress.value.copy(isRunning = false, isPaused = false)
    }

    fun retryFailedTransfers() {
        if (lastBatchFailedCandidates.isEmpty()) return
        val destFormat = _fileBMetadata.value?.format ?: _fileAMetadata.value?.format ?: TransferFileFormat.MAPPING_ARRAY
        val req = FlagTransferEngine.analyzePendingTransfer(
            title = "Retry ${lastBatchFailedCandidates.size} pending/failed transfers to File B?",
            candidates = lastBatchFailedCandidates,
            destinationFlags = _fileBFlags.value,
            toFileB = true,
            defaultAction = _defaultConflictAction.value,
            destinationFormat = destFormat
        )
        _pendingTransfer.value = req
    }

    fun resumeInterruptedBatchRecovery() {
        val ids = _interruptedBatchIds.value
        if (ids.isEmpty()) return
        val idSet = ids.toSet()
        val remaining = _fileAFlags.value.filter { idSet.contains(it.id) || idSet.contains(it.code) }
        _interruptedBatchIds.value = emptyList()
        FlagTransferStorage.savePendingBatchIds(getApplication(), emptyList())
        if (remaining.isEmpty()) {
            viewModelScope.launch { _events.emit(TransferUiEvent.Toast("No matching source flags found for recovery")) }
            return
        }
        val destFormat = _fileBMetadata.value?.format ?: TransferFileFormat.MAPPING_ARRAY
        _pendingTransfer.value = FlagTransferEngine.analyzePendingTransfer(
            title = "Resume ${remaining.size} interrupted transfers to File B?",
            candidates = remaining,
            destinationFlags = _fileBFlags.value,
            toFileB = true,
            defaultAction = _defaultConflictAction.value,
            destinationFormat = destFormat
        )
    }

    fun dismissInterruptedBatchRecovery() {
        _interruptedBatchIds.value = emptyList()
        FlagTransferStorage.savePendingBatchIds(getApplication(), emptyList())
    }

    private fun executePendingTransferBatched(req: PendingTransferRequest) {
        transferJob?.cancel(CancellationException("Replaced by newer transfer"))
        val jobId = PerformanceDiagnosticsManager.startJob(
            toolId = "flag_transfer",
            title = "Flag Transfer (${req.nonConflictingFlags.size + req.conflicts.size})",
            stage = ProcessingStage.ANALYZING_ENTRIES,
            onCancel = { cancelBatchTransfer() }
        )
        transferJob = viewModelScope.launch {
            try {
                // Save undo snapshot before mutating
                undoStack.addFirst(
                    SessionUndoSnapshot(
                        fileAFlags = _fileAFlags.value,
                        fileAMeta = _fileAMetadata.value,
                        fileBFlags = _fileBFlags.value,
                        fileBMeta = _fileBMetadata.value,
                        copiedCount = copiedTotalCount,
                        skippedCount = skippedTotalCount
                    )
                )
                if (undoStack.size > 15) undoStack.removeLast()
                _canUndoLastTransfer.value = undoStack.isNotEmpty()

                // Ensure destination metadata exists
                if (req.toFileB && _fileBMetadata.value == null) {
                    _fileBMetadata.value = TransferFileMetadata(
                        fileName = "destination_${_fileAMetadata.value?.fileName ?: "mapping.json"}",
                        format = _fileAMetadata.value?.format ?: TransferFileFormat.MAPPING_ARRAY,
                        validationSummary = "Created from File A transfers"
                    )
                } else if (!req.toFileB && _fileAMetadata.value == null) {
                    _fileAMetadata.value = TransferFileMetadata(
                        fileName = "source_${_fileBMetadata.value?.fileName ?: "mapping.json"}",
                        format = _fileBMetadata.value?.format ?: TransferFileFormat.MAPPING_ARRAY,
                        validationSummary = "Created from File B transfers"
                    )
                }

                val totalWork = req.nonConflictingFlags.size + req.conflicts.size
                if (totalWork == 0) {
                    PerformanceDiagnosticsManager.finishJob(jobId, success = true)
                    return@launch
                }

                batchControl.reset()
                val batchSize = 500
                val allPendingIds = (req.nonConflictingFlags.map { it.id } + req.conflicts.map { it.incomingFlag.id })
                withContext(Dispatchers.IO) {
                    FlagTransferStorage.savePendingBatchIds(getApplication(), allPendingIds)
                }

                _batchProgress.value = TransferBatchProgress(
                    isRunning = totalWork > 30,
                    isPaused = false,
                    processedCount = 0,
                    totalCount = totalWork,
                    currentFlagLabel = "Preparing transfer..."
                )
                _operationProgress.value = OperationProgressState(
                    isActive = true,
                    stage = ProcessingStage.GENERATING_OUTPUT,
                    toolId = "flag_transfer",
                    detail = "Transferring $totalWork entries...",
                    progress = 0f,
                    processedCount = 0,
                    totalCount = totalWork,
                    jobId = jobId
                )

                var workingDest = if (req.toFileB) _fileBFlags.value else _fileAFlags.value
                var sessionCopied = 0
                var sessionSkipped = 0
                val sessionErrors = 0
                val transferredIds = HashSet<String>(totalWork)
                val allSummaries = ArrayList<String>(40)
                val failedList = ArrayList<TransferUniversalFlag>()
                val transferStartNs = System.nanoTime()

                var processedSoFar = 0
                for (chunk in req.nonConflictingFlags.chunked(batchSize)) {
                    batchControl.awaitIfPaused()
                    if (batchControl.isCancelled.value) {
                        failedList.addAll(req.nonConflictingFlags.drop(processedSoFar))
                        failedList.addAll(req.conflicts.map { it.incomingFlag })
                        break
                    }
                    val chunkRes = withContext(Dispatchers.Default) {
                        FlagTransferEngine.executeTransfer(workingDest, chunk, emptyList(), renumberAtEnd = false)
                    }
                    workingDest = chunkRes.updatedDestination
                    sessionCopied += chunkRes.copiedCount
                    transferredIds.addAll(chunkRes.transferredFlagIds)
                    if (allSummaries.size < 40) {
                        allSummaries.addAll(chunkRes.summaryLines.take(40 - allSummaries.size))
                    }
                    processedSoFar += chunk.size

                    PerformanceDiagnosticsManager.updateJobStage(jobId, ProcessingStage.GENERATING_OUTPUT, processedSoFar, totalWork)
                    _batchProgress.value = _batchProgress.value.copy(
                        processedCount = processedSoFar,
                        currentFlagLabel = chunk.lastOrNull()?.name.orEmpty()
                    )
                    _operationProgress.value = _operationProgress.value?.copy(
                        processedCount = processedSoFar,
                        totalCount = totalWork,
                        progress = processedSoFar.toFloat() / totalWork.toFloat()
                    )
                }

                if (!batchControl.isCancelled.value) {
                    var confProcessed = 0
                    for (chunk in req.conflicts.chunked(batchSize)) {
                        batchControl.awaitIfPaused()
                        if (batchControl.isCancelled.value) {
                            failedList.addAll(req.conflicts.drop(confProcessed).map { it.incomingFlag })
                            break
                        }
                        val chunkRes = withContext(Dispatchers.Default) {
                            FlagTransferEngine.executeTransfer(workingDest, emptyList(), chunk, renumberAtEnd = false)
                        }
                        workingDest = chunkRes.updatedDestination
                        sessionCopied += chunkRes.copiedCount
                        sessionSkipped += chunkRes.skippedCount
                        transferredIds.addAll(chunkRes.transferredFlagIds)
                        if (allSummaries.size < 40) {
                            allSummaries.addAll(chunkRes.summaryLines.take(40 - allSummaries.size))
                        }
                        confProcessed += chunk.size

                        val totalDone = processedSoFar + confProcessed
                        PerformanceDiagnosticsManager.updateJobStage(jobId, ProcessingStage.GENERATING_OUTPUT, totalDone, totalWork)
                        _batchProgress.value = _batchProgress.value.copy(
                            processedCount = totalDone,
                            currentFlagLabel = chunk.lastOrNull()?.incomingFlag?.name.orEmpty()
                        )
                        _operationProgress.value = _operationProgress.value?.copy(
                            processedCount = totalDone,
                            totalCount = totalWork,
                            progress = totalDone.toFloat() / totalWork.toFloat()
                        )
                    }
                }

                // Single O(N) renumber once all batches finish
                workingDest = withContext(Dispatchers.Default) {
                    FlagTransferEngine.renumberSequences(workingDest)
                }

                PerformanceDiagnosticsManager.recordTiming(
                    toolId = "flag_transfer",
                    stage = ProcessingStage.GENERATING_OUTPUT,
                    durationMs = ((System.nanoTime() - transferStartNs) / 1_000_000L).coerceAtLeast(0L),
                    itemCount = sessionCopied + sessionSkipped,
                    success = !batchControl.isCancelled.value
                )

                lastBatchFailedCandidates = failedList
                withContext(Dispatchers.IO) {
                    val remainingIds = failedList.map { it.id }
                    FlagTransferStorage.savePendingBatchIds(getApplication(), remainingIds)
                }
                _interruptedBatchIds.value = if (batchControl.isCancelled.value) failedList.map { it.id } else emptyList()

                val now = System.currentTimeMillis()
                val updatedSourceFlags = withContext(Dispatchers.Default) {
                    val srcList = if (req.toFileB) _fileAFlags.value else _fileBFlags.value
                    srcList.map { f ->
                        if (transferredIds.contains(f.id)) f.copy(lastTransferredAt = now, transferCount = f.transferCount + 1)
                        else f
                    }
                }
                if (req.toFileB) {
                    setFlagsForSide(TransferFileSide.FILE_B, workingDest)
                    setFlagsForSide(TransferFileSide.FILE_A, updatedSourceFlags)
                } else {
                    setFlagsForSide(TransferFileSide.FILE_A, workingDest)
                    setFlagsForSide(TransferFileSide.FILE_B, updatedSourceFlags)
                }

                copiedTotalCount += sessionCopied
                skippedTotalCount += sessionSkipped
                errorTotalCount += sessionErrors

                val histEntry = TransferHistoryEntry(
                    directionLabel = if (req.toFileB) "File A → File B" else "File B → File A",
                    flagCount = totalWork,
                    subFlagCount = req.flagsToTransfer.sumOf { it.subFlags.size },
                    copiedCount = sessionCopied,
                    skippedCount = sessionSkipped,
                    errorCount = sessionErrors,
                    flagSummaries = allSummaries,
                    timestamp = now
                )
                val updatedHistory = listOf(histEntry) + _transferHistory.value
                _transferHistory.value = updatedHistory
                withContext(Dispatchers.IO) {
                    FlagTransferStorage.saveHistory(getApplication(), updatedHistory)
                }

                _batchProgress.value = TransferBatchProgress(
                    isRunning = false,
                    isPaused = false,
                    processedCount = 0,
                    totalCount = 0,
                    failedFlagIds = failedList.map { it.id }.toSet()
                )

                recomputeComparison()
                recomputeDashboardStats()
                persistSessionsAsync()

                val cancelled = batchControl.isCancelled.value
                PerformanceDiagnosticsManager.finishJob(jobId, success = !cancelled, cancelled = cancelled)
                _operationProgress.value = OperationProgressState(
                    isActive = false,
                    stage = if (cancelled) ProcessingStage.CANCELLED else ProcessingStage.COMPLETED,
                    toolId = "flag_transfer",
                    detail = if (cancelled) "Cancelled (${failedList.size} remaining)" else "Transferred $sessionCopied entries",
                    progress = if (cancelled) null else 1f,
                    isCancelled = cancelled
                )

                val verb = if (cancelled) "Cancelled (${failedList.size} remaining)" else "Transfer complete"
                recordOp(verb, "Copied $sessionCopied, skipped $sessionSkipped", !cancelled)
                _events.emit(
                    TransferUiEvent.Toast(
                        "$verb: $sessionCopied copied${if (sessionSkipped > 0) ", $sessionSkipped skipped" else ""}"
                    )
                )
            } catch (ce: CancellationException) {
                PerformanceDiagnosticsManager.finishJob(jobId, success = false, cancelled = true)
            }
        }
        transferJob?.let { PerformanceDiagnosticsManager.attachJobHandle(jobId, it) }
    }

    fun undoLastTransfer() {
        val snap = undoStack.removeFirstOrNull() ?: return
        _canUndoLastTransfer.value = undoStack.isNotEmpty()
        _fileAMetadata.value = snap.fileAMeta
        _fileBMetadata.value = snap.fileBMeta
        setFlagsForSide(TransferFileSide.FILE_A, snap.fileAFlags)
        setFlagsForSide(TransferFileSide.FILE_B, snap.fileBFlags)
        copiedTotalCount = snap.copiedCount
        skippedTotalCount = snap.skippedCount
        recomputeComparison()
        recomputeDashboardStats()
        persistSessionsAsync()
        recordOp("Undo Transfer", "Reverted File A & File B to previous state", true)
        viewModelScope.launch { _events.emit(TransferUiEvent.Toast("Undid last transfer")) }
    }

    // --- Individual Editing, Bulk Editing, Drafts & Find/Replace (Section 5, 6, Features 21–40) ---

    fun saveEditedFlag(
        side: TransferFileSide,
        editedFlag: TransferUniversalFlag
    ) {
        val now = System.currentTimeMillis()
        val list = if (side == TransferFileSide.FILE_A) _fileAFlags.value else _fileBFlags.value
        val before = list.firstOrNull { it.id == editedFlag.id }
        val numberedSubs = editedFlag.subFlags.mapIndexed { idx, s -> s.copy(number = idx + 1) }
        val finalized = editedFlag.copy(
            subFlags = numberedSubs,
            isModified = true,
            lastEditedAt = now,
            isUnknown = editedFlag.name.isBlank() || editedFlag.name.startsWith("Unknown")
        )
        val updatedList = list.map { if (it.id == finalized.id) finalized else it }
        setFlagsForSide(side, updatedList)

        if (before != null) {
            val diffs = FlagTransferEngine.computeEditChangeEntries(before, finalized)
            if (diffs.isNotEmpty()) {
                _changeHistory.value = (diffs + _changeHistory.value).take(200)
            }
        }
        recomputeComparison()
        recomputeDashboardStats()
        persistSessionsAsync()
        recordOp("Edited ${finalized.name}", "${side.label} • ${finalized.subFlags.size} subflags", true)
        viewModelScope.launch { _events.emit(TransferUiEvent.Toast("Saved edits to ${finalized.name}")) }
    }

    fun resetEditedFlag(side: TransferFileSide, flagId: String) {
        val list = if (side == TransferFileSide.FILE_A) _fileAFlags.value else _fileBFlags.value
        val target = list.firstOrNull { it.id == flagId } ?: return
        val restored = FlagTransferEngine.restoreOriginalFlag(target)
        setFlagsForSide(side, list.map { if (it.id == flagId) restored else it })
        recomputeComparison()
        recomputeDashboardStats()
        persistSessionsAsync()
        viewModelScope.launch { _events.emit(TransferUiEvent.Toast("Restored original values for ${restored.name}")) }
    }

    fun duplicateFlagAsDraft(side: TransferFileSide, flag: TransferUniversalFlag) {
        val list = if (side == TransferFileSide.FILE_A) _fileAFlags.value else _fileBFlags.value
        val draftSubs = flag.subFlags.mapIndexed { idx, s -> s.copy(id = UUID.randomUUID().toString(), number = idx + 1) }
        val draftFlag = flag.copy(
            id = UUID.randomUUID().toString(),
            name = "${flag.name}_draft",
            subFlags = draftSubs,
            originalSubFlags = draftSubs,
            isModified = true,
            isDraft = true,
            lastEditedAt = System.currentTimeMillis()
        )
        val idx = list.indexOfFirst { it.id == flag.id }
        val mutable = list.toMutableList()
        if (idx >= 0) mutable.add(idx + 1, draftFlag) else mutable.add(draftFlag)
        setFlagsForSide(side, mutable)
        recomputeDashboardStats()
        viewModelScope.launch { _events.emit(TransferUiEvent.Toast("Duplicated '${flag.name}' as separate draft")) }
    }

    fun saveFlagAsLocalDraft(flag: TransferUniversalFlag, draftTitle: String) {
        val draft = SavedFlagDraft(
            draftName = draftTitle.ifBlank { "${flag.name} (${flag.code})" },
            flag = flag.copy(isDraft = true)
        )
        val updated = listOf(draft) + _savedDrafts.value
        _savedDrafts.value = updated
        FlagTransferStorage.saveDrafts(getApplication(), updated)
        viewModelScope.launch { _events.emit(TransferUiEvent.Toast("Saved draft '${draft.draftName}'")) }
    }

    fun restoreSavedDraftInto(side: TransferFileSide, draft: SavedFlagDraft) {
        val list = if (side == TransferFileSide.FILE_A) _fileAFlags.value else _fileBFlags.value
        val existingIdx = list.indexOfFirst {
            (draft.flag.code.isNotBlank() && it.code == draft.flag.code) || it.name == draft.flag.name
        }
        val restored = draft.flag.copy(
            id = if (existingIdx >= 0) list[existingIdx].id else UUID.randomUUID().toString(),
            isModified = true,
            isDraft = true,
            lastEditedAt = System.currentTimeMillis()
        )
        val updated = if (existingIdx >= 0) {
            list.mapIndexed { idx, f -> if (idx == existingIdx) restored else f }
        } else {
            list + restored
        }
        if (side == TransferFileSide.FILE_A && _fileAMetadata.value == null) {
            _fileAMetadata.value = TransferFileMetadata(fileName = "restored_drafts.json")
        } else if (side == TransferFileSide.FILE_B && _fileBMetadata.value == null) {
            _fileBMetadata.value = TransferFileMetadata(fileName = "restored_drafts.json")
        }
        setFlagsForSide(side, updated)
        recomputeComparison()
        recomputeDashboardStats()
        viewModelScope.launch { _events.emit(TransferUiEvent.Toast("Restored draft '${draft.draftName}' to ${side.label}")) }
    }

    fun deleteSavedDraft(draftId: String) {
        val updated = _savedDrafts.value.filterNot { it.id == draftId }
        _savedDrafts.value = updated
        FlagTransferStorage.saveDrafts(getApplication(), updated)
    }

    fun applyBulkFindAndReplace(
        findText: String,
        replaceText: String,
        targetNames: Boolean,
        targetCodes: Boolean,
        includeSubFlags: Boolean,
        newCategoryOverride: String? = null
    ) {
        val sel = _selectedFlagIds.value
        if (sel.isEmpty()) {
            viewModelScope.launch { _events.emit(TransferUiEvent.Toast("Select flags in File A first")) }
            return
        }
        val (updatedByText, changedCount) = if (findText.isNotEmpty()) {
            FlagTransferEngine.applyBulkFindAndReplace(
                flags = _fileAFlags.value,
                targetIds = sel,
                findText = findText,
                replaceText = replaceText,
                targetNames = targetNames,
                targetCodes = targetCodes,
                includeSubFlags = includeSubFlags
            )
        } else {
            _fileAFlags.value to 0
        }

        val now = System.currentTimeMillis()
        val finalUpdated = if (!newCategoryOverride.isNullOrBlank()) {
            updatedByText.map {
                if (sel.contains(it.id)) it.copy(category = newCategoryOverride, isModified = true, lastEditedAt = now) else it
            }
        } else updatedByText

        setFlagsForSide(TransferFileSide.FILE_A, finalUpdated)
        recomputeComparison()
        recomputeDashboardStats()
        persistSessionsAsync()
        recordOp("Bulk Edit / Find & Replace", "Updated $changedCount flags", true)
        viewModelScope.launch {
            _events.emit(
                TransferUiEvent.Toast(
                    if (!newCategoryOverride.isNullOrBlank()) "Bulk updated ${sel.size} selected flags"
                    else "Find & Replace updated $changedCount flags"
                )
            )
        }
    }

    // --- Presets, History Clear, Export, Copy/Share (Features 101–120) ---

    fun saveCurrentAsPreset(name: String) {
        val preset = TransferPreset(
            name = name.ifBlank { "Preset (${_defaultConflictAction.value.label})" },
            defaultConflictAction = _defaultConflictAction.value,
            pageSize = _pageSize.value,
            filterType = _filterType.value,
            sortOption = _sortOption.value
        )
        val updated = listOf(preset) + _transferPresets.value
        _transferPresets.value = updated
        FlagTransferStorage.savePresets(getApplication(), updated)
        viewModelScope.launch { _events.emit(TransferUiEvent.Toast("Saved preset '${preset.name}'")) }
    }

    fun applyPreset(preset: TransferPreset) {
        _defaultConflictAction.value = preset.defaultConflictAction
        FlagTransferStorage.saveDefaultConflictAction(getApplication(), preset.defaultConflictAction)
        setPageSize(preset.pageSize)
        setFilterType(preset.filterType)
        setSortOption(preset.sortOption)
        viewModelScope.launch { _events.emit(TransferUiEvent.Toast("Applied preset '${preset.name}'")) }
    }

    fun deletePreset(presetId: String) {
        val updated = _transferPresets.value.filterNot { it.id == presetId }
        _transferPresets.value = updated
        FlagTransferStorage.savePresets(getApplication(), updated)
    }

    fun clearTransferHistoryConfirmed() {
        _transferHistory.value = emptyList()
        FlagTransferStorage.saveHistory(getApplication(), emptyList())
        copiedTotalCount = 0
        skippedTotalCount = 0
        errorTotalCount = 0
        recomputeDashboardStats()
        viewModelScope.launch { _events.emit(TransferUiEvent.Toast("Cleared transfer history")) }
    }

    fun buildExportContent(kind: TransferExportKind): String {
        return FlagTransferEngine.buildExportPayload(
            kind = kind,
            fileAFlags = _fileAFlags.value,
            fileAMeta = _fileAMetadata.value,
            fileBFlags = _fileBFlags.value,
            fileBMeta = _fileBMetadata.value,
            selectedFlagIds = _selectedFlagIds.value,
            selectedSubFlagIdsByParent = _selectedSubFlagIdsByParent.value,
            selectedCategory = _categoryFilter.value,
            history = _transferHistory.value,
            compareReport = _comparisonReport.value
        )
    }

    fun saveExportToUri(uri: Uri, kind: TransferExportKind) {
        exportJob?.cancel(CancellationException("Replaced by newer export"))
        val jobId = PerformanceDiagnosticsManager.startJob(
            toolId = "flag_transfer",
            title = "Export ${kind.title}",
            stage = ProcessingStage.GENERATING_OUTPUT
        )
        exportJob = viewModelScope.launch {
            _operationProgress.value = OperationProgressState(
                isActive = true,
                stage = ProcessingStage.GENERATING_OUTPUT,
                toolId = "flag_transfer",
                detail = "Streaming ${kind.title}...",
                jobId = jobId
            )
            try {
                val app = getApplication<Application>()
                val aFlags = _fileAFlags.value
                val bFlags = _fileBFlags.value
                val metaA = _fileAMetadata.value ?: TransferFileMetadata(fileName = "file_a.json")
                val metaB = _fileBMetadata.value ?: TransferFileMetadata(fileName = "file_b.json")
                val selFlagIds = _selectedFlagIds.value
                val selSubMap = _selectedSubFlagIdsByParent.value
                val selCat = _categoryFilter.value

                val streamSpec: Pair<List<TransferUniversalFlag>, TransferFileMetadata>? = withContext(Dispatchers.Default) {
                    when (kind) {
                        TransferExportKind.FILE_A -> aFlags to metaA
                        TransferExportKind.FILE_B -> bFlags to metaB
                        TransferExportKind.SELECTED_FLAGS -> aFlags.filter { selFlagIds.contains(it.id) } to metaA
                        TransferExportKind.SELECTED_SUBFLAGS -> aFlags.mapNotNull { parent ->
                            val chosen = selSubMap[parent.id]
                            if (chosen.isNullOrEmpty()) null
                            else parent.copy(subFlags = parent.subFlags.filter { chosen.contains(it.id) })
                        } to metaA
                        TransferExportKind.MODIFIED_FLAGS -> (aFlags + bFlags).filter { it.isModified || it.subFlags.any { s -> s.isModified } } to metaA
                        TransferExportKind.EDITED_DRAFTS -> aFlags.filter { it.isModified || it.isDraft } to metaA
                        TransferExportKind.CATEGORY_WISE -> (if (selCat == "All Categories") aFlags else aFlags.filter { it.category.equals(selCat, ignoreCase = true) }) to metaA
                        TransferExportKind.DUPLICATES -> {
                            val sigs = FlagTransferEngine.computeDuplicateSignatures(aFlags)
                            aFlags.filter { sigs.contains(TransferSearchIndex.signatureOf(it)) } to metaA
                        }
                        else -> null
                    }
                }

                PerformanceDiagnosticsManager.updateJobStage(jobId, ProcessingStage.SAVING_FILE)
                _operationProgress.value = _operationProgress.value?.copy(
                    stage = ProcessingStage.SAVING_FILE,
                    detail = "Writing export file..."
                )
                withContext(Dispatchers.IO) {
                    if (streamSpec != null) {
                        StreamingJsonIo.writeToUriStreaming(app, uri, "flag_transfer") { sink ->
                            FlagTransferParserEngine.writeToSink(sink, streamSpec.first, streamSpec.second, pretty = true)
                        }
                    } else {
                        val payload = withContext(Dispatchers.Default) { buildExportContent(kind) }
                        StreamingJsonIo.writeTextToUriStreaming(app, uri, payload, "flag_transfer")
                    }
                }
                PerformanceDiagnosticsManager.finishJob(jobId, success = true)
                _operationProgress.value = OperationProgressState(
                    isActive = false,
                    stage = ProcessingStage.COMPLETED,
                    toolId = "flag_transfer",
                    detail = "${kind.title} saved",
                    progress = 1f
                )
                val countNote = streamSpec?.first?.size?.let { "$it flags" } ?: "report"
                recordOp("Exported ${kind.title}", "Streamed $countNote safely", true)
                _events.emit(TransferUiEvent.Toast("${kind.title} saved safely"))
            } catch (ce: CancellationException) {
                PerformanceDiagnosticsManager.finishJob(jobId, success = false, cancelled = true)
                _operationProgress.value = OperationProgressState(
                    isActive = false,
                    stage = ProcessingStage.CANCELLED,
                    toolId = "flag_transfer",
                    detail = "Export cancelled",
                    isCancelled = true
                )
            } catch (e: Exception) {
                errorTotalCount++
                recomputeDashboardStats()
                PerformanceDiagnosticsManager.recordFailure("flag_transfer", ProcessingStage.SAVING_FILE, e)
                PerformanceDiagnosticsManager.finishJob(jobId, success = false)
                _operationProgress.value = OperationProgressState(
                    isActive = false,
                    stage = ProcessingStage.FAILED,
                    toolId = "flag_transfer",
                    detail = "Export failed",
                    errorMessage = e.message
                )
                _events.emit(TransferUiEvent.Toast("Export failed: ${e.message}"))
            }
        }
        exportJob?.let { PerformanceDiagnosticsManager.attachJobHandle(jobId, it) }
    }

    fun copyFlagAsJsonToClipboard(flag: TransferUniversalFlag) {
        val meta = _fileAMetadata.value ?: TransferFileMetadata(fileName = "flag.json")
        val json = FlagTransferParserEngine.serializeToJsonString(listOf(flag), meta, pretty = true)
        copyToClipboard(json, "Copied '${flag.name}' as JSON")
    }

    fun copySelectedFlagsAsJsonToClipboard() {
        val payload = buildExportContent(TransferExportKind.SELECTED_FLAGS)
        copyToClipboard(payload, "Copied ${_selectedFlagIds.value.size} selected flags as JSON")
    }

    fun shareSelectedFlags() {
        val payload = buildExportContent(TransferExportKind.SELECTED_FLAGS)
        viewModelScope.launch {
            _events.emit(TransferUiEvent.Share(payload, "Share Selected Flags JSON"))
        }
    }

    fun shareTransferReport() {
        val payload = buildExportContent(TransferExportKind.TRANSFER_REPORT)
        viewModelScope.launch {
            _events.emit(TransferUiEvent.Share(payload, "Share Transfer Summary Report"))
        }
    }

    private fun copyToClipboard(text: String, toastMessage: String) {
        val cb = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cb.setPrimaryClip(ClipData.newPlainText("FlagTransferManager", text))
        viewModelScope.launch { _events.emit(TransferUiEvent.Toast(toastMessage)) }
    }

    private fun recomputeComparison() {
        compareJob?.cancel()
        val a = _fileAFlags.value
        val b = _fileBFlags.value
        if (a.isEmpty() && b.isEmpty()) {
            _comparisonReport.value = null
            return
        }
        compareJob = viewModelScope.launch(Dispatchers.Default) {
            _comparisonReport.value = FlagTransferEngine.compareFiles(a, b)
        }
    }

    private fun recomputeDashboardStats() {
        statsJob?.cancel()
        val a = _fileAFlags.value
        val b = _fileBFlags.value
        val selFlagIds = _selectedFlagIds.value
        val selSubMap = _selectedSubFlagIdsByParent.value
        val copied = copiedTotalCount
        val skipped = skippedTotalCount
        val errors = errorTotalCount

        statsJob = viewModelScope.launch(Dispatchers.Default) {
            var exactSelectedSubs = 0
            var modCount = 0
            for (f in a) {
                val explicitSubs = selSubMap[f.id]
                if (explicitSubs != null) {
                    exactSelectedSubs += f.subFlags.count { explicitSubs.contains(it.id) }
                } else if (selFlagIds.contains(f.id)) {
                    exactSelectedSubs += f.subFlags.size
                }
                if (f.isModified || f.subFlags.any { it.isModified }) modCount++
            }
            for (f in b) {
                if (f.isModified || f.subFlags.any { it.isModified }) modCount++
            }

            _dashboardStats.value = TransferDashboardStats(
                fileATotalFlags = a.size,
                fileBTotalFlags = b.size,
                selectedFlagsCount = selFlagIds.size,
                selectedSubFlagsCount = exactSelectedSubs,
                successfullyCopiedCount = copied,
                skippedDuplicatesCount = skipped,
                modifiedFlagsCount = modCount,
                transferErrorsCount = errors
            )
        }
    }

    private fun persistSessionsAsync() {
        viewModelScope.launch(Dispatchers.IO) {
            val app = getApplication<Application>()
            FlagTransferStorage.saveSessionFile(app, TransferFileSide.FILE_A, _fileAFlags.value, _fileAMetadata.value)
            FlagTransferStorage.saveSessionFile(app, TransferFileSide.FILE_B, _fileBFlags.value, _fileBMetadata.value)
        }
    }

    private fun recordOp(title: String, detail: String, success: Boolean) {
        val entry = RecentOperationEntry(toolId = "flag_transfer", title = title, detail = detail, success = success)
        MetaToolsSharedUtils.recordOperation(getApplication(), entry)
        _recentOperations.value = MetaToolsSharedUtils.getRecentOperations(getApplication(), "flag_transfer")
    }
}
