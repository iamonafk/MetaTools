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
import com.example.data.MetaConfigRepository
import com.example.data.MetaToolsSharedUtils
import com.example.data.RecentOperationEntry
import com.example.data.TransferSearchIndex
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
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
            _mappingFlags.value = repository.getAllFlags()
        }

        // Debounced indexed query pipeline for File A
        viewModelScope.launch {
            combine(
                _searchIndexA,
                _searchQuery.debounce(150),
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
                _fileBSearchQuery.debounce(150),
                _selectedFileBIds,
                _sortOption
            ) { index, query, selB, sort ->
                Quad(index, query, selB, sort)
            }.collectLatest { (index, query, selB, sort) ->
                val filtered = withContext(Dispatchers.Default) {
                    val dupSigs = FlagTransferEngine.computeDuplicateSignatures(index.flags)
                    index.query(
                        rawQuery = query,
                        filterType = TransferFilterType.ALL,
                        categoryFilter = "All Categories",
                        sortOption = sort,
                        selectedIds = selB,
                        fileBCodes = emptySet(),
                        fileBNames = emptySet(),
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
            val freshRepo = MetaConfigRepository(getApplication())
            _mappingFlags.value = freshRepo.getAllFlags()
        }
    }

    // --- File Import / Refresh / Swap / Snapshots / Recovery ---

    fun importFileFromUri(side: TransferFileSide, uri: Uri, fallbackName: String) {
        viewModelScope.launch {
            _isLoadingFile.value = true
            try {
                val app = getApplication<Application>()
                val details = withContext(Dispatchers.IO) {
                    FlagTransferStorage.queryUriDetails(app, uri, fallbackName)
                }
                val mapping = _mappingFlags.value.ifEmpty { repository.getAllFlags() }
                val parsed = withContext(Dispatchers.IO) {
                    app.contentResolver.openInputStream(uri)?.use { stream ->
                        FlagTransferParserEngine.parseStream(
                            inputStream = stream,
                            fileName = details.displayName,
                            mappingFlags = mapping,
                            knownByteSize = details.sizeBytes,
                            uriString = uri.toString(),
                            lastModifiedMillis = details.lastModifiedMillis
                        )
                    } ?: Result.failure(IllegalStateException("Could not open selected file stream."))
                }
                if (parsed.isSuccess) {
                    val data = parsed.getOrThrow()
                    applyLoadedFile(side, data.metadata, data.flags, createSnapshot = true)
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
                    recordOp("Import ${side.label} failed", msg, false)
                    _events.emit(TransferUiEvent.Toast("Import failed: $msg"))
                }
            } catch (e: Exception) {
                errorTotalCount++
                recomputeDashboardStats()
                _events.emit(TransferUiEvent.Toast("Error reading file: ${e.message}"))
            } finally {
                _isLoadingFile.value = false
            }
        }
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
        if (side == TransferFileSide.FILE_A) {
            _fileAFlags.value = renumbered
            _searchIndexA.value = TransferSearchIndex(renumbered)
            _fileAMetadata.value = _fileAMetadata.value?.copy(
                totalUniversalFlags = renumbered.size,
                totalSubFlags = renumbered.sumOf { it.subFlags.size }
            )
        } else {
            _fileBFlags.value = renumbered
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

    fun toggleFlagSelection(flagId: String) {
        val next = _selectedFlagIds.value.toMutableSet()
        if (!next.add(flagId)) next.remove(flagId)
        _selectedFlagIds.value = next
        recomputeDashboardStats()
    }

    fun toggleSubFlagSelection(parentId: String, subId: String) {
        val map = _selectedSubFlagIdsByParent.value.toMutableMap()
        val current = (map[parentId] ?: emptySet()).toMutableSet()
        if (!current.add(subId)) current.remove(subId)
        if (current.isEmpty()) map.remove(parentId) else map[parentId] = current
        _selectedSubFlagIdsByParent.value = map
        recomputeDashboardStats()
    }

    fun selectAllFlagsInA() {
        _selectedFlagIds.value = _fileAFlags.value.map { it.id }.toSet()
        recomputeDashboardStats()
    }

    fun deselectAllFlagsInA() {
        _selectedFlagIds.value = emptySet()
        _selectedSubFlagIdsByParent.value = emptyMap()
        recomputeDashboardStats()
    }

    fun invertSelectionInA() {
        val allIds = _fileAFlags.value.map { it.id }.toSet()
        _selectedFlagIds.value = allIds - _selectedFlagIds.value
        recomputeDashboardStats()
    }

    fun selectByCategory(category: String) {
        val ids = _fileAFlags.value.filter { it.category.equals(category, ignoreCase = true) }.map { it.id }.toSet()
        _selectedFlagIds.value = _selectedFlagIds.value + ids
        recomputeDashboardStats()
        viewModelScope.launch { _events.emit(TransferUiEvent.Toast("Selected ${ids.size} flags in $category")) }
    }

    fun selectOnlyWithSubFlags() {
        _selectedFlagIds.value = _fileAFlags.value.filter { it.subFlags.isNotEmpty() }.map { it.id }.toSet()
        recomputeDashboardStats()
    }

    fun selectOnlyWithoutSubFlags() {
        _selectedFlagIds.value = _fileAFlags.value.filter { it.subFlags.isEmpty() }.map { it.id }.toSet()
        recomputeDashboardStats()
    }

    fun selectSearchResults() {
        val ids = _filteredFileAFlags.value.map { it.id }.toSet()
        _selectedFlagIds.value = _selectedFlagIds.value + ids
        recomputeDashboardStats()
        viewModelScope.launch { _events.emit(TransferUiEvent.Toast("Selected ${ids.size} matching flags")) }
    }

    fun selectByNumberRange(startNum: Int, endNum: Int) {
        val ids = FlagTransferEngine.selectByNumberRange(_fileAFlags.value, startNum, endNum)
        _selectedFlagIds.value = _selectedFlagIds.value + ids
        recomputeDashboardStats()
        viewModelScope.launch { _events.emit(TransferUiEvent.Toast("Selected ${ids.size} flags (#$startNum–#$endNum)")) }
    }

    fun selectByCodeRange(minCode: Long, maxCode: Long) {
        val ids = FlagTransferEngine.selectByCodeRange(_fileAFlags.value, minCode, maxCode)
        _selectedFlagIds.value = _selectedFlagIds.value + ids
        recomputeDashboardStats()
        viewModelScope.launch { _events.emit(TransferUiEvent.Toast("Selected ${ids.size} flags by code range")) }
    }

    fun selectByUniversalName(query: String) {
        val ids = FlagTransferEngine.selectByUniversalNameQuery(_fileAFlags.value, query)
        _selectedFlagIds.value = _selectedFlagIds.value + ids
        recomputeDashboardStats()
        viewModelScope.launch { _events.emit(TransferUiEvent.Toast("Selected ${ids.size} flags matching '$query'")) }
    }

    fun selectBySubFlagCount(minCount: Int, maxCount: Int?) {
        val ids = FlagTransferEngine.selectBySubFlagCount(_fileAFlags.value, minCount, maxCount)
        _selectedFlagIds.value = _selectedFlagIds.value + ids
        recomputeDashboardStats()
        viewModelScope.launch { _events.emit(TransferUiEvent.Toast("Selected ${ids.size} flags by subflag count")) }
    }

    fun saveSelectionGroup(name: String) {
        val selIds = _selectedFlagIds.value
        val selected = _fileAFlags.value.filter { selIds.contains(it.id) }
        if (selected.isEmpty() && _selectedSubFlagIdsByParent.value.isEmpty()) return
        val subKeys = _selectedSubFlagIdsByParent.value.flatMap { (pId, subSet) ->
            val parent = _fileAFlags.value.firstOrNull { it.id == pId }
            val pKey = parent?.let { flagPersistKey(it) } ?: ""
            parent?.subFlags?.filter { subSet.contains(it.id) }?.map { "$pKey::${it.code}:${it.name}" }.orEmpty()
        }
        val group = SavedSelectionGroup(
            name = name.ifBlank { "Group (${selected.size} flags)" },
            flagCodes = selected.map { it.code }.filter { it.isNotBlank() },
            flagNames = selected.map { it.name },
            subFlagKeys = subKeys
        )
        val updated = listOf(group) + _selectionGroups.value
        _selectionGroups.value = updated
        FlagTransferStorage.saveSelectionGroups(getApplication(), updated)
        viewModelScope.launch { _events.emit(TransferUiEvent.Toast("Saved selection group '${group.name}'")) }
    }

    fun restoreSelectionGroup(group: SavedSelectionGroup) {
        val codeSet = group.flagCodes.toSet()
        val nameSet = group.flagNames.map { it.lowercase(Locale.ROOT) }.toSet()
        val matchedIds = _fileAFlags.value.filter {
            (it.code.isNotBlank() && codeSet.contains(it.code)) || nameSet.contains(it.name.lowercase(Locale.ROOT))
        }.map { it.id }.toSet()
        _selectedFlagIds.value = matchedIds

        if (group.subFlagKeys.isNotEmpty()) {
            val subMap = HashMap<String, Set<String>>()
            val keySet = group.subFlagKeys.toSet()
            for (parent in _fileAFlags.value) {
                val pKey = flagPersistKey(parent)
                val matchedSubs = parent.subFlags.filter { s ->
                    keySet.contains("$pKey::${s.code}:${s.name}")
                }.map { it.id }.toSet()
                if (matchedSubs.isNotEmpty()) subMap[parent.id] = matchedSubs
            }
            _selectedSubFlagIdsByParent.value = subMap
        }
        recomputeDashboardStats()
        viewModelScope.launch { _events.emit(TransferUiEvent.Toast("Restored ${matchedIds.size} flags from '${group.name}'")) }
    }

    fun deleteSelectionGroup(groupId: String) {
        val updated = _selectionGroups.value.filterNot { it.id == groupId }
        _selectionGroups.value = updated
        FlagTransferStorage.saveSelectionGroups(getApplication(), updated)
    }

    // --- File B Selection, Delete & Restore ---

    fun toggleFileBSelection(flagId: String) {
        val next = _selectedFileBIds.value.toMutableSet()
        if (!next.add(flagId)) next.remove(flagId)
        _selectedFileBIds.value = next
    }

    fun selectAllFileB() {
        _selectedFileBIds.value = _fileBFlags.value.map { it.id }.toSet()
    }

    fun deselectAllFileB() {
        _selectedFileBIds.value = emptySet()
    }

    fun deleteFlagFromFileB(flagId: String) {
        val current = _fileBFlags.value
        val target = current.firstOrNull { it.id == flagId } ?: return
        deletedFileBStack.addFirst(listOf(target))
        _deletedFileBCount.value = deletedFileBStack.sumOf { it.size }
        setFlagsForSide(TransferFileSide.FILE_B, current.filterNot { it.id == flagId })
        _selectedFileBIds.value = _selectedFileBIds.value - flagId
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
        val candidates = _fileAFlags.value.filter { selIds.contains(it.id) }
        if (candidates.isEmpty()) {
            viewModelScope.launch { _events.emit(TransferUiEvent.Toast("Select at least 1 flag in File A first")) }
            return
        }
        val destFlags = _fileBFlags.value
        val destFormat = _fileBMetadata.value?.format ?: _fileAMetadata.value?.format ?: TransferFileFormat.MAPPING_ARRAY
        val subSelectionMap = _selectedSubFlagIdsByParent.value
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
        val candidates = if (singleFlag != null) listOf(singleFlag)
        else _fileBFlags.value.filter { _selectedFileBIds.value.contains(it.id) }
        if (candidates.isEmpty()) {
            viewModelScope.launch { _events.emit(TransferUiEvent.Toast("Select flags in File B to copy back to File A")) }
            return
        }
        val destFormat = _fileAMetadata.value?.format ?: _fileBMetadata.value?.format ?: TransferFileFormat.MAPPING_ARRAY
        val req = FlagTransferEngine.analyzePendingTransfer(
            title = "${candidates.size} File B flag${if (candidates.size == 1) "" else "s"} selected. Copy back to File A?",
            candidates = candidates,
            destinationFlags = _fileAFlags.value,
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
        viewModelScope.launch {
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
            if (totalWork == 0) return@launch

            batchControl.reset()
            val batchSize = 50
            val pendingIdList = (req.nonConflictingFlags.map { it.id } + req.conflicts.map { it.incomingFlag.id }).toMutableList()
            FlagTransferStorage.savePendingBatchIds(getApplication(), pendingIdList)

            _batchProgress.value = TransferBatchProgress(
                isRunning = totalWork > 30,
                isPaused = false,
                processedCount = 0,
                totalCount = totalWork,
                currentFlagLabel = "Preparing transfer..."
            )

            var workingDest = if (req.toFileB) _fileBFlags.value else _fileAFlags.value
            var sessionCopied = 0
            var sessionSkipped = 0
            var sessionErrors = 0
            val transferredIds = HashSet<String>()
            val allSummaries = ArrayList<String>()
            val failedList = ArrayList<TransferUniversalFlag>()

            // Process non-conflicting in batches
            val nonConfBatches = req.nonConflictingFlags.chunked(batchSize)
            var processedSoFar = 0

            for (chunk in nonConfBatches) {
                batchControl.awaitIfPaused()
                if (batchControl.isCancelled.value) {
                    val remainingNonConf = req.nonConflictingFlags.drop(processedSoFar)
                    failedList.addAll(remainingNonConf)
                    failedList.addAll(req.conflicts.map { it.incomingFlag })
                    break
                }
                val chunkRes = withContext(Dispatchers.Default) {
                    FlagTransferEngine.executeTransfer(workingDest, chunk, emptyList())
                }
                workingDest = chunkRes.updatedDestination
                sessionCopied += chunkRes.copiedCount
                transferredIds.addAll(chunkRes.transferredFlagIds)
                allSummaries.addAll(chunkRes.summaryLines)
                processedSoFar += chunk.size
                pendingIdList.removeAll(chunk.map { it.id }.toSet())
                FlagTransferStorage.savePendingBatchIds(getApplication(), pendingIdList)

                _batchProgress.value = _batchProgress.value.copy(
                    processedCount = processedSoFar,
                    currentFlagLabel = chunk.lastOrNull()?.name.orEmpty()
                )
            }

            // Process conflicts in batches if not cancelled
            if (!batchControl.isCancelled.value) {
                var confProcessed = 0
                for (chunk in req.conflicts.chunked(batchSize)) {
                    batchControl.awaitIfPaused()
                    if (batchControl.isCancelled.value) {
                        failedList.addAll(req.conflicts.drop(confProcessed).map { it.incomingFlag })
                        break
                    }
                    val chunkRes = withContext(Dispatchers.Default) {
                        FlagTransferEngine.executeTransfer(workingDest, emptyList(), chunk)
                    }
                    workingDest = chunkRes.updatedDestination
                    sessionCopied += chunkRes.copiedCount
                    sessionSkipped += chunkRes.skippedCount
                    transferredIds.addAll(chunkRes.transferredFlagIds)
                    allSummaries.addAll(chunkRes.summaryLines)
                    confProcessed += chunk.size
                    pendingIdList.removeAll(chunk.map { it.incomingFlag.id }.toSet())
                    FlagTransferStorage.savePendingBatchIds(getApplication(), pendingIdList)

                    _batchProgress.value = _batchProgress.value.copy(
                        processedCount = processedSoFar + confProcessed,
                        currentFlagLabel = chunk.lastOrNull()?.incomingFlag?.name.orEmpty()
                    )
                }
            }

            lastBatchFailedCandidates = failedList
            FlagTransferStorage.savePendingBatchIds(getApplication(), emptyList())
            _interruptedBatchIds.value = emptyList()

            // Update destination and source transfer timestamps
            val now = System.currentTimeMillis()
            if (req.toFileB) {
                setFlagsForSide(TransferFileSide.FILE_B, workingDest)
                setFlagsForSide(
                    TransferFileSide.FILE_A,
                    _fileAFlags.value.map { f ->
                        if (transferredIds.contains(f.id)) f.copy(lastTransferredAt = now, transferCount = f.transferCount + 1)
                        else f
                    }
                )
            } else {
                setFlagsForSide(TransferFileSide.FILE_A, workingDest)
                setFlagsForSide(
                    TransferFileSide.FILE_B,
                    _fileBFlags.value.map { f ->
                        if (transferredIds.contains(f.id)) f.copy(lastTransferredAt = now, transferCount = f.transferCount + 1)
                        else f
                    }
                )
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
                flagSummaries = allSummaries.take(40),
                timestamp = now
            )
            val updatedHistory = listOf(histEntry) + _transferHistory.value
            _transferHistory.value = updatedHistory
            FlagTransferStorage.saveHistory(getApplication(), updatedHistory)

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

            val verb = if (batchControl.isCancelled.value) "Cancelled (${failedList.size} remaining)" else "Transfer complete"
            recordOp(verb, "Copied $sessionCopied, skipped $sessionSkipped", !batchControl.isCancelled.value)
            _events.emit(
                TransferUiEvent.Toast(
                    "$verb: $sessionCopied copied${if (sessionSkipped > 0) ", $sessionSkipped skipped" else ""}"
                )
            )
        }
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
        viewModelScope.launch {
            try {
                val payload = withContext(Dispatchers.Default) { buildExportContent(kind) }
                val validationIssues = withContext(Dispatchers.Default) {
                    FlagTransferParserEngine.validateExportJson(payload)
                }
                val syntaxError = validationIssues.firstOrNull { it.startsWith("JSON syntax error") || it.contains("empty") }
                if (syntaxError != null) {
                    errorTotalCount++
                    recomputeDashboardStats()
                    _events.emit(TransferUiEvent.Toast("Export validation failed: $syntaxError"))
                    return@launch
                }
                withContext(Dispatchers.IO) {
                    FlagTransferStorage.writeUriSafely(getApplication(), uri, payload)
                }
                recordOp("Exported ${kind.title}", "Validated & saved cleanly (${payload.length} chars)", true)
                _events.emit(TransferUiEvent.Toast("${kind.title} saved safely"))
            } catch (e: Exception) {
                errorTotalCount++
                recomputeDashboardStats()
                _events.emit(TransferUiEvent.Toast("Export failed: ${e.message}"))
            }
        }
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
        val a = _fileAFlags.value
        val b = _fileBFlags.value
        if (a.isEmpty() && b.isEmpty()) {
            _comparisonReport.value = null
            return
        }
        viewModelScope.launch(Dispatchers.Default) {
            _comparisonReport.value = FlagTransferEngine.compareFiles(a, b)
        }
    }

    private fun recomputeDashboardStats() {
        val a = _fileAFlags.value
        val b = _fileBFlags.value
        val selFlagIds = _selectedFlagIds.value
        val selSubMap = _selectedSubFlagIdsByParent.value
        val explicitlySelectedSubCount = selSubMap.values.sumOf { it.size }
        val selectedParentSubs = a.filter { selFlagIds.contains(it.id) }.sumOf { it.subFlags.size }
        val totalSelectedSubs = if (explicitlySelectedSubCount > 0 && selFlagIds.isEmpty()) {
            explicitlySelectedSubCount
        } else {
            maxOf(selectedParentSubs, explicitlySelectedSubCount)
        }
        val modCount = a.count { it.isModified || it.subFlags.any { s -> s.isModified } } +
            b.count { it.isModified || it.subFlags.any { s -> s.isModified } }

        _dashboardStats.value = TransferDashboardStats(
            fileATotalFlags = a.size,
            fileBTotalFlags = b.size,
            selectedFlagsCount = selFlagIds.size,
            selectedSubFlagsCount = totalSelectedSubs,
            successfullyCopiedCount = copiedTotalCount,
            skippedDuplicatesCount = skippedTotalCount,
            modifiedFlagsCount = modCount,
            transferErrorsCount = errorTotalCount
        )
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
