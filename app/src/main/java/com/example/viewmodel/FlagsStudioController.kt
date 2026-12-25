package com.example.viewmodel

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import com.example.data.FlagsStudioEngine
import com.example.data.FlagsStudioSearchAndFilterEngine
import com.example.data.FlagsStudioStorage
import com.example.data.MappingIndex
import com.example.data.MappingIndexService
import com.example.data.MetaConfigParser
import com.example.model.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Modular, high-performance MVVM controller for the upgraded Flags Tab Flag Management Studio.
 * Owned by [MetaToolsViewModel] so all state survives tab switches and configuration changes cleanly.
 */
@OptIn(FlowPreview::class)
class FlagsStudioController(
    private val application: Application,
    private val scope: CoroutineScope,
    private val emitUiEvent: suspend (UiEvent) -> Unit
) {
    // Active studio tab inside Flags Tab
    private val _activeSectionTab = MutableStateFlow(FlagsStudioSectionTab.BROWSER)
    val activeSectionTab: StateFlow<FlagsStudioSectionTab> = _activeSectionTab.asStateFlow()

    // Core sparse data state (never mutates original MappingIndex flags)
    private val _allFlags = MutableStateFlow<List<UniversalFlag>>(emptyList())
    val allFlags: StateFlow<List<UniversalFlag>> = _allFlags.asStateFlow()

    private val _baselineMap = MutableStateFlow<Map<String, Map<String, BaselineSubParam>>>(emptyMap())
    val baselineMap: StateFlow<Map<String, Map<String, BaselineSubParam>>> = _baselineMap.asStateFlow()

    private val _workingEdits = MutableStateFlow<Map<String, WorkingSubEdit>>(emptyMap())
    val workingEdits: StateFlow<Map<String, WorkingSubEdit>> = _workingEdits.asStateFlow()

    private val _preservedEnvelope = MutableStateFlow<PreservedBackupEnvelope?>(null)
    val preservedEnvelope: StateFlow<PreservedBackupEnvelope?> = _preservedEnvelope.asStateFlow()

    // Delta markers from comparison/import
    private val _newFlagCodes = MutableStateFlow<Set<String>>(emptySet())
    val newFlagCodes: StateFlow<Set<String>> = _newFlagCodes.asStateFlow()
    private val _removedFlagCodes = MutableStateFlow<Set<String>>(emptySet())
    private val _updatedFlagCodes = MutableStateFlow<Set<String>>(emptySet())
    private val _newSubKeys = MutableStateFlow<Set<String>>(emptySet())
    private val _removedSubKeys = MutableStateFlow<Set<String>>(emptySet())
    private val _updatedSubKeys = MutableStateFlow<Set<String>>(emptySet())

    // Search, Filter, Sort & Presets
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchMode = MutableStateFlow(FlagsSearchMode.GLOBAL)
    val searchMode: StateFlow<FlagsSearchMode> = _searchMode.asStateFlow()

    private val _searchScope = MutableStateFlow(FlagsSearchScope.ALL_FLAGS)
    val searchScope: StateFlow<FlagsSearchScope> = _searchScope.asStateFlow()

    private val _filterMode = MutableStateFlow(FlagsFilterMode.ALL)
    val filterMode: StateFlow<FlagsFilterMode> = _filterMode.asStateFlow()

    private val _sortMode = MutableStateFlow(FlagsSortMode.DEFAULT_MAPPING)
    val sortMode: StateFlow<FlagsSortMode> = _sortMode.asStateFlow()

    private val _categoryFilter = MutableStateFlow<String?>(null)
    val categoryFilter: StateFlow<String?> = _categoryFilter.asStateFlow()

    private val _isComputingQuery = MutableStateFlow(false)
    val isComputingQuery: StateFlow<Boolean> = _isComputingQuery.asStateFlow()

    private val _computedView = MutableStateFlow(FlagsStudioComputedView())
    val computedView: StateFlow<FlagsStudioComputedView> = _computedView.asStateFlow()

    // Multi-Selection & Selection Groups
    private val _isSelectionMode = MutableStateFlow(false)
    val isSelectionMode: StateFlow<Boolean> = _isSelectionMode.asStateFlow()

    private val _selectedUniversalCodes = MutableStateFlow<Set<String>>(emptySet())
    val selectedUniversalCodes: StateFlow<Set<String>> = _selectedUniversalCodes.asStateFlow()

    private val _selectedSubKeys = MutableStateFlow<Set<String>>(emptySet())
    val selectedSubKeys: StateFlow<Set<String>> = _selectedSubKeys.asStateFlow()

    private val _selectionGroups = MutableStateFlow<List<FlagsSelectionGroup>>(emptyList())
    val selectionGroups: StateFlow<List<FlagsSelectionGroup>> = _selectionGroups.asStateFlow()

    // Favorites, Pinned, Labels, Notes, Recents
    private val _favoriteUniversalCodes = MutableStateFlow<Set<String>>(emptySet())
    val favoriteUniversalCodes: StateFlow<Set<String>> = _favoriteUniversalCodes.asStateFlow()

    private val _favoriteSubKeys = MutableStateFlow<Set<String>>(emptySet())
    val favoriteSubKeys: StateFlow<Set<String>> = _favoriteSubKeys.asStateFlow()

    private val _pinnedCodes = MutableStateFlow<Set<String>>(emptySet())
    val pinnedCodes: StateFlow<Set<String>> = _pinnedCodes.asStateFlow()

    private val _favoriteLabels = MutableStateFlow<Map<String, String>>(emptyMap())
    val favoriteLabels: StateFlow<Map<String, String>> = _favoriteLabels.asStateFlow()

    private val _favoriteNotes = MutableStateFlow<Map<String, String>>(emptyMap())
    val favoriteNotes: StateFlow<Map<String, String>> = _favoriteNotes.asStateFlow()

    private val _categoryOverrides = MutableStateFlow<Map<String, String>>(emptyMap())
    val categoryOverrides: StateFlow<Map<String, String>> = _categoryOverrides.asStateFlow()

    private val _recentlyViewedCodes = MutableStateFlow<List<String>>(emptyList())
    val recentlyViewedCodes: StateFlow<List<String>> = _recentlyViewedCodes.asStateFlow()

    private val _recentlyEnabledCodes = MutableStateFlow<List<String>>(emptyList())
    val recentlyEnabledCodes: StateFlow<List<String>> = _recentlyEnabledCodes.asStateFlow()

    private val _recentlyDisabledCodes = MutableStateFlow<List<String>>(emptyList())
    val recentlyDisabledCodes: StateFlow<List<String>> = _recentlyDisabledCodes.asStateFlow()

    private val _recentlyResetCodes = MutableStateFlow<List<String>>(emptyList())
    val recentlyResetCodes: StateFlow<List<String>> = _recentlyResetCodes.asStateFlow()

    private val _favoriteSearches = MutableStateFlow<List<String>>(emptyList())
    val favoriteSearches: StateFlow<List<String>> = _favoriteSearches.asStateFlow()

    // Filter Presets
    private val _filterPresets = MutableStateFlow<List<FlagsFilterPreset>>(FlagsStudioStorage.builtInFilterPresets())
    val filterPresets: StateFlow<List<FlagsFilterPreset>> = _filterPresets.asStateFlow()

    private val _recentPresetIds = MutableStateFlow<List<String>>(emptyList())
    val recentPresetIds: StateFlow<List<String>> = _recentPresetIds.asStateFlow()

    // History, Undo/Redo, Snapshots
    private val undoStack = ArrayDeque<FlagsUndoTransaction>(30)
    private val redoStack = ArrayDeque<FlagsUndoTransaction>(30)

    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    private val _historyEntries = MutableStateFlow<List<FlagsHistoryEntry>>(emptyList())
    val historyEntries: StateFlow<List<FlagsHistoryEntry>> = _historyEntries.asStateFlow()

    private val _savedHistoryFilterOp = MutableStateFlow<FlagsHistoryOperation?>(null)
    val savedHistoryFilterOp: StateFlow<FlagsHistoryOperation?> = _savedHistoryFilterOp.asStateFlow()

    private val _snapshots = MutableStateFlow<List<FlagsSnapshotRecord>>(emptyList())
    val snapshots: StateFlow<List<FlagsSnapshotRecord>> = _snapshots.asStateFlow()

    // Bulk Operation state
    private val _pendingBulkPreview = MutableStateFlow<FlagsBulkPreview?>(null)
    val pendingBulkPreview: StateFlow<FlagsBulkPreview?> = _pendingBulkPreview.asStateFlow()

    private val _lastBulkReport = MutableStateFlow<FlagsBulkOperationReport?>(null)
    val lastBulkReport: StateFlow<FlagsBulkOperationReport?> = _lastBulkReport.asStateFlow()

    // Import, Validation, Comparison, Analytics
    private val _importPreview = MutableStateFlow<FlagsImportPreviewResult?>(null)
    val importPreview: StateFlow<FlagsImportPreviewResult?> = _importPreview.asStateFlow()

    private val _universalProvenance = MutableStateFlow<Map<String, BackupProvenanceRecord>>(emptyMap())
    val universalProvenance: StateFlow<Map<String, BackupProvenanceRecord>> = _universalProvenance.asStateFlow()

    private val _subProvenance = MutableStateFlow<Map<String, BackupProvenanceRecord>>(emptyMap())
    val subProvenance: StateFlow<Map<String, BackupProvenanceRecord>> = _subProvenance.asStateFlow()

    private val _backupSessions = MutableStateFlow<List<BackupImportSession>>(emptyList())
    val backupSessions: StateFlow<List<BackupImportSession>> = _backupSessions.asStateFlow()

    private val _activeBackupSessionFilter = MutableStateFlow<String?>(null)
    val activeBackupSessionFilter: StateFlow<String?> = _activeBackupSessionFilter.asStateFlow()

    private val _preImportBackupBaseline = MutableStateFlow<Map<String, Map<String, BaselineSubParam>>?>(null)
    private val _preImportBackupEdits = MutableStateFlow<Map<String, WorkingSubEdit>?>(null)
    private val _preImportUniversalProvenance = MutableStateFlow<Map<String, BackupProvenanceRecord>?>(null)
    private val _preImportSubProvenance = MutableStateFlow<Map<String, BackupProvenanceRecord>?>(null)
    private val _preImportBackupSessions = MutableStateFlow<List<BackupImportSession>?>(null)

    private val _canRollbackImport = MutableStateFlow(false)
    val canRollbackImport: StateFlow<Boolean> = _canRollbackImport.asStateFlow()

    private val _validationReport = MutableStateFlow<StudioValidationReport?>(null)
    val validationReport: StateFlow<StudioValidationReport?> = _validationReport.asStateFlow()

    private val _comparisonReport = MutableStateFlow<FlagsConfigComparisonReport?>(null)
    val comparisonReport: StateFlow<FlagsConfigComparisonReport?> = _comparisonReport.asStateFlow()

    private val _analyticsReport = MutableStateFlow<FlagsAnalyticsReport?>(null)
    val analyticsReport: StateFlow<FlagsAnalyticsReport?> = _analyticsReport.asStateFlow()

    private val _preferences = MutableStateFlow(FlagsStudioPreferences())
    val preferences: StateFlow<FlagsStudioPreferences> = _preferences.asStateFlow()

    private val _hasRecoverableDraft = MutableStateFlow(false)
    val hasRecoverableDraft: StateFlow<Boolean> = _hasRecoverableDraft.asStateFlow()

    private val _hasUnsavedDraftChanges = MutableStateFlow(false)
    val hasUnsavedDraftChanges: StateFlow<Boolean> = _hasUnsavedDraftChanges.asStateFlow()

    private val _busyMessage = MutableStateFlow<String?>(null)
    val busyMessage: StateFlow<String?> = _busyMessage.asStateFlow()

    private val _initialLoadDone = MutableStateFlow(false)
    val initialLoadDone: StateFlow<Boolean> = _initialLoadDone.asStateFlow()

    private var activeBgJob: Job? = null
    private var autosaveJob: Job? = null
    private var provenanceSaveJob: Job? = null
    private var maxResultsCap = 400

    init {
        loadPersistedState()
        startSearchAndFilterPipeline()
    }

    private fun loadPersistedState() {
        scope.launch(Dispatchers.IO) {
            try {
                val meta = FlagsStudioStorage.loadMeta(application)
                val hist = FlagsStudioStorage.loadHistory(application)
                val snaps = FlagsStudioStorage.loadSnapshots(application)
                val draft = FlagsStudioStorage.loadWorkingDraft(application)
                val env = FlagsStudioStorage.loadPreservedEnvelope(application)
                val prov = FlagsStudioStorage.loadBackupProvenance(application)

                _preferences.value = meta.preferences
                _favoriteUniversalCodes.value = meta.favoriteUniversalCodes
                _favoriteSubKeys.value = meta.favoriteSubKeys
                _pinnedCodes.value = meta.pinnedCodes
                _favoriteLabels.value = meta.favoriteLabels
                _favoriteNotes.value = meta.favoriteNotes
                _categoryOverrides.value = meta.categoryOverrides
                _recentlyViewedCodes.value = meta.recentlyViewedCodes
                _recentlyEnabledCodes.value = meta.recentlyEnabledCodes
                _recentlyDisabledCodes.value = meta.recentlyDisabledCodes
                _recentlyResetCodes.value = meta.recentlyResetCodes
                _favoriteSearches.value = meta.favoriteSearches
                _recentPresetIds.value = meta.recentPresetIds
                _selectionGroups.value = meta.selectionGroups
                _filterPresets.value = FlagsStudioStorage.builtInFilterPresets() + meta.customPresets
                _savedHistoryFilterOp.value = meta.savedHistoryFilterOp?.let {
                    runCatching { FlagsHistoryOperation.valueOf(it) }.getOrNull()
                }
                _historyEntries.value = hist
                _snapshots.value = snaps
                _universalProvenance.value = prov.universalProvenance
                _subProvenance.value = prov.subProvenance
                _backupSessions.value = prov.sessions
                if (env != null && _preservedEnvelope.value == null) {
                    _preservedEnvelope.value = env
                }
                if (draft != null && (draft.edits.isNotEmpty() || draft.baseline.isNotEmpty())) {
                    if (_baselineMap.value.isEmpty() && _workingEdits.value.isEmpty()) {
                        _baselineMap.value = draft.baseline
                        _workingEdits.value = draft.edits
                        _hasRecoverableDraft.value = false
                    } else {
                        _hasRecoverableDraft.value = true
                    }
                }
            } finally {
                _initialLoadDone.value = true
            }
        }
    }

    fun onMappingReloaded(flags: List<UniversalFlag>) {
        _allFlags.value = flags
        refreshAnalyticsAsync()
    }

    private fun startSearchAndFilterPipeline() {
        scope.launch {
            val debouncedQuery = _searchQuery.debounce(180).distinctUntilChanged()
            val criteriaFlow = combine(
                debouncedQuery,
                _searchMode,
                _searchScope,
                _filterMode,
                _sortMode
            ) { q, mode, sc, flt, srt ->
                listOf(q, mode, sc, flt, srt)
            }
            val dataFlow = combine(
                _allFlags,
                _baselineMap,
                _workingEdits,
                _categoryFilter,
                _preferences
            ) { flags, base, edits, catF, prefs ->
                listOf(flags, base, edits, catF, prefs)
            }
            val auxFlow = combine(
                _favoriteUniversalCodes,
                _favoriteSubKeys,
                _pinnedCodes,
                _selectedUniversalCodes,
                _selectedSubKeys
            ) { favU, favS, pin, selU, selS ->
                listOf(favU, favS, pin, selU, selS)
            }
            val provFlow = combine(
                _universalProvenance,
                _subProvenance,
                _backupSessions,
                _activeBackupSessionFilter
            ) { uProv, sProv, sessions, sessFilter ->
                listOf(uProv, sProv, sessions, sessFilter)
            }

            combine(criteriaFlow, dataFlow, auxFlow, provFlow) { crit, dat, aux, prov ->
                listOf(crit, dat, aux, prov)
            }.collectLatest { tuple ->
                @Suppress("UNCHECKED_CAST")
                val crit = tuple[0] as List<Any?>
                @Suppress("UNCHECKED_CAST")
                val dat = tuple[1] as List<Any?>
                @Suppress("UNCHECKED_CAST")
                val aux = tuple[2] as List<Any?>
                @Suppress("UNCHECKED_CAST")
                val prov = tuple[3] as List<Any?>

                @Suppress("UNCHECKED_CAST")
                val flags = dat[0] as List<UniversalFlag>
                if (flags.isEmpty()) {
                    _computedView.value = FlagsStudioComputedView()
                    return@collectLatest
                }
                val q = crit[0] as String
                val sMode = crit[1] as FlagsSearchMode
                val sScope = crit[2] as FlagsSearchScope
                val fMode = crit[3] as FlagsFilterMode
                val sort = crit[4] as FlagsSortMode

                @Suppress("UNCHECKED_CAST")
                val base = dat[1] as Map<String, Map<String, BaselineSubParam>>
                @Suppress("UNCHECKED_CAST")
                val edits = dat[2] as Map<String, WorkingSubEdit>
                val catF = dat[3] as String?
                val prefs = dat[4] as FlagsStudioPreferences

                @Suppress("UNCHECKED_CAST")
                val favU = aux[0] as Set<String>
                @Suppress("UNCHECKED_CAST")
                val favS = aux[1] as Set<String>
                @Suppress("UNCHECKED_CAST")
                val pin = aux[2] as Set<String>
                @Suppress("UNCHECKED_CAST")
                val selU = aux[3] as Set<String>
                @Suppress("UNCHECKED_CAST")
                val selS = aux[4] as Set<String>

                @Suppress("UNCHECKED_CAST")
                val uProv = prov[0] as Map<String, BackupProvenanceRecord>
                @Suppress("UNCHECKED_CAST")
                val sProv = prov[1] as Map<String, BackupProvenanceRecord>
                @Suppress("UNCHECKED_CAST")
                val sessionsList = prov[2] as List<BackupImportSession>
                val sessFilter = prov[3] as String?
                val sessById = sessionsList.associateBy { it.sessionId }

                _isComputingQuery.value = true
                val computed = withContext(Dispatchers.Default) {
                    ensureActive()
                    val mainRes = FlagsStudioSearchAndFilterEngine.queryAndFilter(
                        allFlags = flags,
                        query = q,
                        searchMode = sMode,
                        searchScope = sScope,
                        filterMode = fMode,
                        sortMode = sort,
                        categoryFilter = catF,
                        baselineMap = base,
                        workingEdits = edits,
                        favoriteUniversalCodes = favU,
                        favoriteSubKeys = favS,
                        pinnedCodes = pin,
                        favoriteLabels = _favoriteLabels.value,
                        favoriteNotes = _favoriteNotes.value,
                        categoryOverrides = _categoryOverrides.value,
                        customCategoryOrder = prefs.customCategoryOrder,
                        selectedUniversalCodes = selU,
                        selectedSubKeys = selS,
                        newFlagCodes = _newFlagCodes.value,
                        removedFlagCodes = _removedFlagCodes.value,
                        updatedFlagCodes = _updatedFlagCodes.value,
                        newSubKeys = _newSubKeys.value,
                        removedSubKeys = _removedSubKeys.value,
                        updatedSubKeys = _updatedSubKeys.value,
                        maxMaterialize = maxResultsCap,
                        universalProvenanceMap = uProv,
                        subProvenanceMap = sProv,
                        backupSessionsById = sessById,
                        activeBackupSessionIdFilter = sessFilter
                    )
                    // Only recompute Favorites/Modified lists when their underlying section is active or inputs actually changed
                    val activeSec = _activeSectionTab.value
                    val prevView = _computedView.value
                    val favViews = if (activeSec == FlagsStudioSectionTab.FAVORITES || prevView.favoriteViews.isEmpty()) {
                        if (favU.isEmpty() && favS.isEmpty()) {
                            emptyList()
                        } else {
                            FlagsStudioSearchAndFilterEngine.queryAndFilter(
                                allFlags = flags,
                                query = "",
                                searchMode = FlagsSearchMode.GLOBAL,
                                searchScope = FlagsSearchScope.FAVORITES,
                                filterMode = FlagsFilterMode.ALL,
                                sortMode = FlagsSortMode.ALPHABETICAL_ASC,
                                categoryFilter = null,
                                baselineMap = base,
                                workingEdits = edits,
                                favoriteUniversalCodes = favU,
                                favoriteSubKeys = favS,
                                pinnedCodes = pin,
                                favoriteLabels = _favoriteLabels.value,
                                favoriteNotes = _favoriteNotes.value,
                                categoryOverrides = _categoryOverrides.value,
                                customCategoryOrder = prefs.customCategoryOrder,
                                selectedUniversalCodes = emptySet(),
                                selectedSubKeys = emptySet(),
                                newFlagCodes = _newFlagCodes.value,
                                removedFlagCodes = _removedFlagCodes.value,
                                updatedFlagCodes = _updatedFlagCodes.value,
                                newSubKeys = _newSubKeys.value,
                                removedSubKeys = _removedSubKeys.value,
                                updatedSubKeys = _updatedSubKeys.value,
                                maxMaterialize = 400,
                                universalProvenanceMap = uProv,
                                subProvenanceMap = sProv,
                                backupSessionsById = sessById
                            ).displayViews
                        }
                    } else {
                        prevView.favoriteViews
                    }
                    val modViews = if (activeSec == FlagsStudioSectionTab.RECENTLY_MODIFIED || prevView.recentlyModifiedViews.isEmpty()) {
                        if (edits.isEmpty()) {
                            emptyList()
                        } else {
                            FlagsStudioSearchAndFilterEngine.queryAndFilter(
                                allFlags = flags,
                                query = "",
                                searchMode = FlagsSearchMode.GLOBAL,
                                searchScope = FlagsSearchScope.RECENTLY_MODIFIED,
                                filterMode = FlagsFilterMode.ALL,
                                sortMode = FlagsSortMode.RECENTLY_MODIFIED_DESC,
                                categoryFilter = null,
                                baselineMap = base,
                                workingEdits = edits,
                                favoriteUniversalCodes = favU,
                                favoriteSubKeys = favS,
                                pinnedCodes = pin,
                                favoriteLabels = _favoriteLabels.value,
                                favoriteNotes = _favoriteNotes.value,
                                categoryOverrides = _categoryOverrides.value,
                                customCategoryOrder = prefs.customCategoryOrder,
                                selectedUniversalCodes = emptySet(),
                                selectedSubKeys = emptySet(),
                                newFlagCodes = _newFlagCodes.value,
                                removedFlagCodes = _removedFlagCodes.value,
                                updatedFlagCodes = _updatedFlagCodes.value,
                                newSubKeys = _newSubKeys.value,
                                removedSubKeys = _removedSubKeys.value,
                                updatedSubKeys = _updatedSubKeys.value,
                                maxMaterialize = 400,
                                universalProvenanceMap = uProv,
                                subProvenanceMap = sProv,
                                backupSessionsById = sessById
                            ).displayViews
                        }
                    } else {
                        prevView.recentlyModifiedViews
                    }

                    mainRes.copy(
                        favoriteViews = favViews,
                        recentlyModifiedViews = modViews
                    )
                }
                _computedView.value = computed
                _isComputingQuery.value = false
            }
        }
    }

    // =========================================================================
    // Navigation, Search, Filter & Sort Controls
    // =========================================================================

    fun selectSectionTab(tab: FlagsStudioSectionTab) {
        _activeSectionTab.value = tab
        if (tab == FlagsStudioSectionTab.ANALYTICS && _analyticsReport.value == null) {
            refreshAnalyticsAsync()
        }
    }

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun setSearchMode(mode: FlagsSearchMode) {
        _searchMode.value = mode
    }

    fun setSearchScope(scopeVal: FlagsSearchScope) {
        _searchScope.value = scopeVal
    }

    fun setFilterMode(mode: FlagsFilterMode) {
        _filterMode.value = mode
    }

    fun setSortMode(sort: FlagsSortMode) {
        _sortMode.value = sort
    }

    fun setCategoryFilter(category: String?) {
        _categoryFilter.value = category
        updatePreferences { it.copy(lastOpenedCategory = category) }
    }

    fun loadMoreQueryResults(step: Int = 300) {
        maxResultsCap += step
        // Trigger re-emit by toggling sort/query flow cleanly via preferences copy or explicit recompute
        _searchQuery.value = _searchQuery.value
        recomputeNowAsync()
    }

    fun resetAllFilters() {
        _searchQuery.value = ""
        _searchMode.value = FlagsSearchMode.GLOBAL
        _searchScope.value = FlagsSearchScope.ALL_FLAGS
        _filterMode.value = FlagsFilterMode.ALL
        _sortMode.value = FlagsSortMode.DEFAULT_MAPPING
        _categoryFilter.value = null
        _activeBackupSessionFilter.value = null
    }

    fun setBackupSessionFilter(sessionId: String?) {
        _activeBackupSessionFilter.value = sessionId
    }

    fun toggleFavoriteSearch(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        val cur = _favoriteSearches.value.toMutableList()
        if (!cur.removeAll { it.equals(clean, ignoreCase = true) }) {
            cur.add(0, clean)
        }
        _favoriteSearches.value = cur.take(15)
        persistMetaAsync()
    }

    private fun recomputeNowAsync() {
        val flags = _allFlags.value
        if (flags.isEmpty()) return
        scope.launch {
            val res = withContext(Dispatchers.Default) {
                FlagsStudioSearchAndFilterEngine.queryAndFilter(
                    allFlags = flags,
                    query = _searchQuery.value,
                    searchMode = _searchMode.value,
                    searchScope = _searchScope.value,
                    filterMode = _filterMode.value,
                    sortMode = _sortMode.value,
                    categoryFilter = _categoryFilter.value,
                    baselineMap = _baselineMap.value,
                    workingEdits = _workingEdits.value,
                    favoriteUniversalCodes = _favoriteUniversalCodes.value,
                    favoriteSubKeys = _favoriteSubKeys.value,
                    pinnedCodes = _pinnedCodes.value,
                    favoriteLabels = _favoriteLabels.value,
                    favoriteNotes = _favoriteNotes.value,
                    categoryOverrides = _categoryOverrides.value,
                    customCategoryOrder = _preferences.value.customCategoryOrder,
                    selectedUniversalCodes = _selectedUniversalCodes.value,
                    selectedSubKeys = _selectedSubKeys.value,
                    newFlagCodes = _newFlagCodes.value,
                    removedFlagCodes = _removedFlagCodes.value,
                    updatedFlagCodes = _updatedFlagCodes.value,
                    newSubKeys = _newSubKeys.value,
                    removedSubKeys = _removedSubKeys.value,
                    updatedSubKeys = _updatedSubKeys.value,
                    maxMaterialize = maxResultsCap,
                    universalProvenanceMap = _universalProvenance.value,
                    subProvenanceMap = _subProvenance.value,
                    backupSessionsById = _backupSessions.value.associateBy { it.sessionId },
                    activeBackupSessionIdFilter = _activeBackupSessionFilter.value
                )
            }
            _computedView.value = res.copy(
                favoriteViews = _computedView.value.favoriteViews,
                recentlyModifiedViews = _computedView.value.recentlyModifiedViews
            )
        }
    }

    // =========================================================================
    // Build Lazy Runtime View for Any Single Card / Inspector (O(k))
    // =========================================================================

    fun buildRuntimeView(flag: UniversalFlag): UniversalFlagRuntimeView {
        return FlagsStudioEngine.buildUniversalRuntimeView(
            flag = flag,
            baselineMap = _baselineMap.value,
            workingEdits = _workingEdits.value,
            favoriteUniversalCodes = _favoriteUniversalCodes.value,
            favoriteSubKeys = _favoriteSubKeys.value,
            pinnedCodes = _pinnedCodes.value,
            favoriteLabels = _favoriteLabels.value,
            favoriteNotes = _favoriteNotes.value,
            categoryOverrides = _categoryOverrides.value,
            newFlagCodes = _newFlagCodes.value,
            removedFlagCodes = _removedFlagCodes.value,
            updatedFlagCodes = _updatedFlagCodes.value,
            newSubKeys = _newSubKeys.value,
            removedSubKeys = _removedSubKeys.value,
            updatedSubKeys = _updatedSubKeys.value,
            universalProvenanceMap = _universalProvenance.value,
            subProvenanceMap = _subProvenance.value,
            backupSessionsById = _backupSessions.value.associateBy { it.sessionId }
        )
    }

    // =========================================================================
    // Single Universal & Sub-Flag Controls + Strict Typed Editing
    // =========================================================================

    fun toggleSubFlagBoolean(
        universalFlag: UniversalFlag,
        subFlag: SubFlag,
        desiredEnabled: Boolean? = null,
        sourceLabel: String = "Sub-Flag Toggle"
    ) {
        val comp = FlagsStudioEngine.compositeKey(universalFlag.code, subFlag.code)
        val baseVal = _baselineMap.value[universalFlag.code]?.get(subFlag.code)?.value
        val curEdit = _workingEdits.value[comp]
        val effVal = curEdit?.currentValue ?: baseVal
        val effType = effVal?.type ?: StudioParamDataType.UNSET

        if (effType != StudioParamDataType.BOOLEAN && effType != StudioParamDataType.UNSET) {
            scope.launch {
                emitUiEvent(UiEvent.ShowToast("${subFlag.name} is ${effType.label} — use Edit Value instead"))
            }
            return
        }

        val targetBool = desiredEnabled ?: !(effVal?.boolValue ?: false)
        val newParam = FlagParamValue.ofBoolean(targetBool)
        applySingleSubEdit(
            universalFlag = universalFlag,
            subCode = subFlag.code,
            subName = subFlag.name,
            newValue = newParam,
            operation = if (targetBool) FlagsHistoryOperation.ENABLE else FlagsHistoryOperation.DISABLE,
            sourceLabel = sourceLabel
        )
        if (targetBool) recordRecentCode(_recentlyEnabledCodes, universalFlag.code)
        else recordRecentCode(_recentlyDisabledCodes, universalFlag.code)
    }

    fun editSubFlagTypedValue(
        universalFlag: UniversalFlag,
        subCode: String,
        subName: String,
        targetType: StudioParamDataType,
        rawInput: String
    ): String? {
        val (validated, error) = FlagsStudioEngine.validateTypedInput(targetType, rawInput)
        if (error != null) return error
        applySingleSubEdit(
            universalFlag = universalFlag,
            subCode = subCode,
            subName = subName,
            newValue = validated,
            operation = FlagsHistoryOperation.EDIT_VALUE,
            sourceLabel = "Value Editor (${targetType.shortTag})"
        )
        return null
    }

    fun resetSubFlag(universalFlag: UniversalFlag, subCode: String, subName: String) {
        val comp = FlagsStudioEngine.compositeKey(universalFlag.code, subCode)
        val before = _workingEdits.value
        val existingEdit = before[comp] ?: return
        val orig = _baselineMap.value[universalFlag.code]?.get(subCode)?.value
        val after = before.toMutableMap().apply { remove(comp) }
        val entry = FlagsHistoryEntry(
            universalCode = universalFlag.code,
            universalName = universalFlag.name,
            subCode = subCode,
            subName = subName,
            category = _categoryOverrides.value[universalFlag.code] ?: universalFlag.category,
            operation = FlagsHistoryOperation.RESET,
            previousValueSummary = existingEdit.currentValue?.displayValue ?: "Unset",
            newValueSummary = orig?.displayValue ?: "Unset",
            sourceLabel = "Sub-Flag Reset"
        )
        markProvenanceModifiedIfTracked(universalFlag.code, listOf(comp), FlagsModificationSource.RESET)
        commitTransaction("Reset $subName", before, after, listOf(entry))
        recordRecentCode(_recentlyResetCodes, universalFlag.code)
    }

    fun setUniversalFlagEnabled(universalFlag: UniversalFlag, enable: Boolean) {
        val before = _workingEdits.value
        val after = before.toMutableMap()
        val now = System.currentTimeMillis()
        val entries = ArrayList<FlagsHistoryEntry>()
        val touchedSubKeys = ArrayList<String>()
        val effCat = _categoryOverrides.value[universalFlag.code] ?: universalFlag.category
        var updatedCount = 0
        var skippedNonBool = 0

        val allSubDescriptors = LinkedHashMap<String, String>(universalFlag.subFlags.size + 4)
        universalFlag.subFlags.forEach { allSubDescriptors[it.code] = it.name }
        _baselineMap.value[universalFlag.code]?.values?.forEach { baseSub ->
            if (!allSubDescriptors.containsKey(baseSub.subCode)) {
                allSubDescriptors[baseSub.subCode] = baseSub.subName
            }
        }

        for ((sCode, sName) in allSubDescriptors) {
            val comp = FlagsStudioEngine.compositeKey(universalFlag.code, sCode)
            val orig = _baselineMap.value[universalFlag.code]?.get(sCode)?.value
            val prevEdit = before[comp]
            val eff = prevEdit?.currentValue ?: orig
            val type = eff?.type ?: StudioParamDataType.UNSET
            if (type != StudioParamDataType.BOOLEAN && type != StudioParamDataType.UNSET) {
                skippedNonBool++
                continue
            }
            val newVal = FlagParamValue.ofBoolean(enable)
            if (eff == newVal) continue
            updatedCount++
            touchedSubKeys.add(comp)
            if (newVal == orig) {
                after.remove(comp)
            } else {
                after[comp] = WorkingSubEdit(
                    universalCode = universalFlag.code,
                    universalName = universalFlag.name,
                    subCode = sCode,
                    subName = sName,
                    category = effCat,
                    currentValue = newVal,
                    firstModifiedAt = prevEdit?.firstModifiedAt ?: now,
                    lastModifiedAt = now,
                    modificationCount = (prevEdit?.modificationCount ?: 0) + 1,
                    lastModifiedSummary = if (enable) "Enabled" else "Disabled"
                )
            }
            entries.add(
                FlagsHistoryEntry(
                    universalCode = universalFlag.code,
                    universalName = universalFlag.name,
                    subCode = sCode,
                    subName = sName,
                    category = effCat,
                    operation = if (enable) FlagsHistoryOperation.ENABLE else FlagsHistoryOperation.DISABLE,
                    previousValueSummary = eff?.displayValue ?: "Unset",
                    newValueSummary = newVal.displayValue,
                    sourceLabel = "Universal Control"
                )
            )
        }
        if (updatedCount > 0) {
            markProvenanceModifiedIfTracked(universalFlag.code, touchedSubKeys, FlagsModificationSource.USER_TOGGLE)
            commitTransaction(
                label = "${if (enable) "Enable" else "Disable"} ${universalFlag.name}",
                before = before,
                after = after,
                newEntries = entries
            )
            if (enable) recordRecentCode(_recentlyEnabledCodes, universalFlag.code)
            else recordRecentCode(_recentlyDisabledCodes, universalFlag.code)
        }
        scope.launch {
            val msg = when {
                updatedCount == 0 && skippedNonBool > 0 -> "Skipped $skippedNonBool non-Boolean parameter(s)"
                skippedNonBool > 0 -> "${if (enable) "Enabled" else "Disabled"} $updatedCount param(s); $skippedNonBool non-Boolean preserved"
                else -> "${if (enable) "Enabled" else "Disabled"} ${universalFlag.name} ($updatedCount param(s))"
            }
            emitUiEvent(UiEvent.ShowToast(msg))
        }
    }

    fun resetUniversalFlag(universalFlag: UniversalFlag) {
        val before = _workingEdits.value
        val after = before.toMutableMap()
        val entries = ArrayList<FlagsHistoryEntry>()
        val touchedSubKeys = ArrayList<String>()
        val effCat = _categoryOverrides.value[universalFlag.code] ?: universalFlag.category
        var resetCnt = 0
        for ((comp, edit) in before) {
            if (edit.universalCode == universalFlag.code) {
                after.remove(comp)
                touchedSubKeys.add(comp)
                resetCnt++
                val orig = _baselineMap.value[universalFlag.code]?.get(edit.subCode)?.value
                entries.add(
                    FlagsHistoryEntry(
                        universalCode = universalFlag.code,
                        universalName = universalFlag.name,
                        subCode = edit.subCode,
                        subName = edit.subName,
                        category = effCat,
                        operation = FlagsHistoryOperation.RESET,
                        previousValueSummary = edit.currentValue?.displayValue ?: "Unset",
                        newValueSummary = orig?.displayValue ?: "Unset",
                        sourceLabel = "Reset Universal"
                    )
                )
            }
        }
        if (resetCnt > 0) {
            markProvenanceModifiedIfTracked(universalFlag.code, touchedSubKeys, FlagsModificationSource.RESET)
            commitTransaction("Reset ${universalFlag.name}", before, after, entries)
            recordRecentCode(_recentlyResetCodes, universalFlag.code)
            scope.launch { emitUiEvent(UiEvent.ShowToast("Reset $resetCnt parameter(s) on ${universalFlag.name}")) }
        }
    }

    fun resetAllModifiedFlags() {
        val before = _workingEdits.value
        if (before.isEmpty()) return
        val entry = FlagsHistoryEntry(
            universalCode = "*",
            universalName = "All Modified Flags",
            category = "All",
            operation = FlagsHistoryOperation.BULK_RESET,
            previousValueSummary = "${before.size} modified param(s)",
            newValueSummary = "Original values restored",
            sourceLabel = "Reset All"
        )
        markBulkProvenanceModifiedIfTracked(before.keys, FlagsModificationSource.RESET)
        commitTransaction("Reset All Modified (${before.size})", before, emptyMap(), listOf(entry))
        scope.launch { emitUiEvent(UiEvent.ShowToast("Restored all modified flags to original values")) }
    }

    private fun applySingleSubEdit(
        universalFlag: UniversalFlag,
        subCode: String,
        subName: String,
        newValue: FlagParamValue?,
        operation: FlagsHistoryOperation,
        sourceLabel: String
    ) {
        val comp = FlagsStudioEngine.compositeKey(universalFlag.code, subCode)
        val before = _workingEdits.value
        val prevEdit = before[comp]
        val origVal = _baselineMap.value[universalFlag.code]?.get(subCode)?.value
        val prevEff = prevEdit?.currentValue ?: origVal
        if (prevEff == newValue) return

        val now = System.currentTimeMillis()
        val effCat = _categoryOverrides.value[universalFlag.code] ?: universalFlag.category
        val after = before.toMutableMap()
        if (newValue == origVal) {
            after.remove(comp)
        } else {
            after[comp] = WorkingSubEdit(
                universalCode = universalFlag.code,
                universalName = universalFlag.name,
                subCode = subCode,
                subName = subName,
                category = effCat,
                currentValue = newValue,
                firstModifiedAt = prevEdit?.firstModifiedAt ?: now,
                lastModifiedAt = now,
                modificationCount = (prevEdit?.modificationCount ?: 0) + 1,
                lastModifiedSummary = newValue?.displayValue ?: "Unset"
            )
        }
        val entry = FlagsHistoryEntry(
            universalCode = universalFlag.code,
            universalName = universalFlag.name,
            subCode = subCode,
            subName = subName,
            category = effCat,
            operation = operation,
            previousValueSummary = prevEff?.displayValue ?: "Unset",
            newValueSummary = newValue?.displayValue ?: "Unset",
            sourceLabel = sourceLabel
        )
        val modSource = when (operation) {
            FlagsHistoryOperation.ENABLE, FlagsHistoryOperation.DISABLE, FlagsHistoryOperation.TOGGLE -> FlagsModificationSource.USER_TOGGLE
            FlagsHistoryOperation.RESET -> FlagsModificationSource.RESET
            FlagsHistoryOperation.ROLLBACK -> FlagsModificationSource.ROLLBACK
            else -> FlagsModificationSource.USER_EDIT
        }
        markProvenanceModifiedIfTracked(universalFlag.code, listOf(comp), modSource)
        commitTransaction("${operation.label} $subName", before, after, listOf(entry))
    }

    // =========================================================================
    // Bulk Operations with Preview -> Confirmation -> Result Report + Rollback
    // =========================================================================

    fun prepareBulkOperation(
        title: String,
        actionKind: FlagsBulkActionKind,
        targetFlags: List<UniversalFlag>,
        editValueText: String? = null,
        editValueType: StudioParamDataType? = null
    ) {
        if (targetFlags.isEmpty()) {
            scope.launch { emitUiEvent(UiEvent.ShowToast("No flags matched target scope")) }
            return
        }
        if (actionKind == FlagsBulkActionKind.FAVORITE || actionKind == FlagsBulkActionKind.UNFAVORITE) {
            executeFavoriteBulk(targetFlags, add = actionKind == FlagsBulkActionKind.FAVORITE)
            return
        }

        val base = _baselineMap.value
        val edits = _workingEdits.value
        var totalSub = 0
        var compatible = 0
        var skipped = 0
        val samples = ArrayList<String>(5)
        val parsedTarget = if (actionKind == FlagsBulkActionKind.EDIT_VALUE && editValueText != null) {
            if (editValueType != null) {
                FlagsStudioEngine.validateTypedInput(editValueType, editValueText).first
            } else {
                FlagsStudioEngine.inferTypedValueFromRaw(editValueText)
            }
        } else null

        for (uFlag in targetFlags) {
            if (samples.size < 5) samples.add(uFlag.name)
            val baseSubs = base[uFlag.code]
            for (sf in uFlag.subFlags) {
                totalSub++
                val eff = edits[FlagsStudioEngine.compositeKey(uFlag.code, sf.code)]?.currentValue ?: baseSubs?.get(sf.code)?.value
                val type = eff?.type ?: StudioParamDataType.UNSET
                when (actionKind) {
                    FlagsBulkActionKind.ENABLE, FlagsBulkActionKind.DISABLE -> {
                        if (type == StudioParamDataType.BOOLEAN || type == StudioParamDataType.UNSET) compatible++ else skipped++
                    }
                    FlagsBulkActionKind.INVERT_BOOLEAN -> {
                        if (type == StudioParamDataType.BOOLEAN) compatible++ else skipped++
                    }
                    FlagsBulkActionKind.RESET -> {
                        if (edits.containsKey(FlagsStudioEngine.compositeKey(uFlag.code, sf.code))) compatible++ else skipped++
                    }
                    FlagsBulkActionKind.EDIT_VALUE -> {
                        if (parsedTarget != null && (type == StudioParamDataType.UNSET || type == parsedTarget.type)) compatible++
                        else skipped++
                    }
                    else -> Unit
                }
            }
        }

        val preview = FlagsBulkPreview(
            title = title,
            actionKind = actionKind,
            targetUniversalCount = targetFlags.size,
            targetSubFlagCount = totalSub,
            compatibleSubCount = compatible,
            skippedNonBooleanCount = skipped,
            sampleNames = samples,
            editValueText = editValueText,
            editValueType = editValueType
        )

        if (_preferences.value.confirmBulkOperations) {
            _pendingBulkPreview.value = preview
            pendingBulkTargetFlags = targetFlags
        } else {
            executePendingBulk(preview, targetFlags)
        }
    }

    private var pendingBulkTargetFlags: List<UniversalFlag> = emptyList()

    fun dismissBulkPreview() {
        _pendingBulkPreview.value = null
        pendingBulkTargetFlags = emptyList()
    }

    fun confirmAndExecutePendingBulk() {
        val preview = _pendingBulkPreview.value ?: return
        val targets = pendingBulkTargetFlags
        _pendingBulkPreview.value = null
        pendingBulkTargetFlags = emptyList()
        executePendingBulk(preview, targets)
    }

    private fun executeFavoriteBulk(targets: List<UniversalFlag>, add: Boolean) {
        val favU = _favoriteUniversalCodes.value.toMutableSet()
        targets.forEach { if (add) favU.add(it.code) else favU.remove(it.code) }
        _favoriteUniversalCodes.value = favU
        persistMetaAsync()
        scope.launch {
            emitUiEvent(UiEvent.ShowToast("${if (add) "Added" else "Removed"} ${targets.size} favorite(s)"))
        }
    }

    private fun executePendingBulk(preview: FlagsBulkPreview, targets: List<UniversalFlag>) {
        activeBgJob?.cancel()
        activeBgJob = scope.launch {
            _busyMessage.value = "${preview.title} (${targets.size} flags)..."
            val before = _workingEdits.value
            val result = withContext(Dispatchers.Default) {
                ensureActive()
                val after = before.toMutableMap()
                val base = _baselineMap.value
                val catOv = _categoryOverrides.value
                val now = System.currentTimeMillis()
                var affectedU = 0
                var affectedSub = 0
                var skipped = 0
                val parsedBulkEdit = preview.editValueText?.let { raw ->
                    preview.editValueType?.let { t ->
                        FlagsStudioEngine.validateTypedInput(t, raw).first
                    } ?: FlagsStudioEngine.inferTypedValueFromRaw(raw)
                }

                for (uFlag in targets) {
                    ensureActive()
                    var uTouched = false
                    val effCat = catOv[uFlag.code] ?: uFlag.category
                    val baseSubs = base[uFlag.code]
                    for (sf in uFlag.subFlags) {
                        val comp = FlagsStudioEngine.compositeKey(uFlag.code, sf.code)
                        val prevEdit = before[comp]
                        val orig = baseSubs?.get(sf.code)?.value
                        val eff = prevEdit?.currentValue ?: orig
                        val type = eff?.type ?: StudioParamDataType.UNSET

                        val nextVal: FlagParamValue? = when (preview.actionKind) {
                            FlagsBulkActionKind.ENABLE -> {
                                if (type == StudioParamDataType.BOOLEAN || type == StudioParamDataType.UNSET) FlagParamValue.ofBoolean(true)
                                else { skipped++; continue }
                            }
                            FlagsBulkActionKind.DISABLE -> {
                                if (type == StudioParamDataType.BOOLEAN || type == StudioParamDataType.UNSET) FlagParamValue.ofBoolean(false)
                                else { skipped++; continue }
                            }
                            FlagsBulkActionKind.INVERT_BOOLEAN -> {
                                if (type == StudioParamDataType.BOOLEAN) FlagParamValue.ofBoolean(!(eff?.boolValue ?: false))
                                else { skipped++; continue }
                            }
                            FlagsBulkActionKind.RESET -> {
                                if (prevEdit == null) { skipped++; continue }
                                orig
                            }
                            FlagsBulkActionKind.EDIT_VALUE -> {
                                val target = parsedBulkEdit ?: continue
                                if (type != StudioParamDataType.UNSET && type != target.type) {
                                    skipped++; continue
                                }
                                target
                            }
                            else -> continue
                        }

                        if (nextVal == eff && preview.actionKind != FlagsBulkActionKind.RESET) continue
                        uTouched = true
                        affectedSub++
                        if (nextVal == orig || preview.actionKind == FlagsBulkActionKind.RESET) {
                            after.remove(comp)
                        } else {
                            after[comp] = WorkingSubEdit(
                                universalCode = uFlag.code,
                                universalName = uFlag.name,
                                subCode = sf.code,
                                subName = sf.name,
                                category = effCat,
                                currentValue = nextVal,
                                firstModifiedAt = prevEdit?.firstModifiedAt ?: now,
                                lastModifiedAt = now,
                                modificationCount = (prevEdit?.modificationCount ?: 0) + 1,
                                lastModifiedSummary = preview.title
                            )
                        }
                    }
                    if (uTouched) affectedU++
                }
                Triple(after, affectedU, Triple(affectedSub, skipped, now))
            }

            // Auto-create recovery checkpoint before applying bulk mutation
            if (result.second > 0) {
                createSnapshotInternal("Auto Pre-Bulk: ${preview.title}", isAuto = true, editsOverride = before)
                val op = when (preview.actionKind) {
                    FlagsBulkActionKind.ENABLE -> FlagsHistoryOperation.BULK_ENABLE
                    FlagsBulkActionKind.DISABLE -> FlagsHistoryOperation.BULK_DISABLE
                    FlagsBulkActionKind.RESET -> FlagsHistoryOperation.BULK_RESET
                    FlagsBulkActionKind.INVERT_BOOLEAN -> FlagsHistoryOperation.INVERT
                    else -> FlagsHistoryOperation.BULK_EDIT
                }
                val entry = FlagsHistoryEntry(
                    universalCode = "BULK_${result.second}",
                    universalName = preview.title,
                    category = _categoryFilter.value ?: "Multiple",
                    operation = op,
                    previousValueSummary = "${before.size} modified param(s)",
                    newValueSummary = "${result.third.first} sub-flag(s) across ${result.second} universal flag(s)",
                    sourceLabel = preview.title
                )
                val txId = commitTransaction(preview.title, before, result.first, listOf(entry))
                markBulkProvenanceModifiedIfTracked(
                    subKeys = (before.keys + result.first.keys),
                    source = FlagsModificationSource.BULK_OPERATION
                )
                _lastBulkReport.value = FlagsBulkOperationReport(
                    title = preview.title,
                    affectedUniversalCount = result.second,
                    affectedSubFlagCount = result.third.first,
                    skippedCount = result.third.second,
                    transactionId = txId
                )
            } else {
                _lastBulkReport.value = FlagsBulkOperationReport(
                    title = preview.title,
                    affectedUniversalCount = 0,
                    affectedSubFlagCount = 0,
                    skippedCount = result.third.second,
                    transactionId = null
                )
            }
            _busyMessage.value = null
        }
    }

    fun dismissBulkReport() {
        _lastBulkReport.value = null
    }

    fun rollbackLastBulkOperation() {
        if (undoLastChange()) {
            _lastBulkReport.value = null
            scope.launch { emitUiEvent(UiEvent.ShowToast("Bulk operation rolled back")) }
        }
    }

    // =========================================================================
    // Target Collect Helpers for 25 Advanced Controls & Category Actions
    // =========================================================================

    fun targetsAllFlags(): List<UniversalFlag> = _allFlags.value

    fun targetsVisibleFlags(): List<UniversalFlag> = _computedView.value.displayViews.map { it.flag }

    fun targetsFilteredFlags(): List<UniversalFlag> {
        val flags = _allFlags.value
        if (flags.isEmpty()) return emptyList()
        return FlagsStudioSearchAndFilterEngine.queryAndFilter(
            allFlags = flags,
            query = _searchQuery.value,
            searchMode = _searchMode.value,
            searchScope = _searchScope.value,
            filterMode = _filterMode.value,
            sortMode = _sortMode.value,
            categoryFilter = _categoryFilter.value,
            baselineMap = _baselineMap.value,
            workingEdits = _workingEdits.value,
            favoriteUniversalCodes = _favoriteUniversalCodes.value,
            favoriteSubKeys = _favoriteSubKeys.value,
            pinnedCodes = _pinnedCodes.value,
            favoriteLabels = _favoriteLabels.value,
            favoriteNotes = _favoriteNotes.value,
            categoryOverrides = _categoryOverrides.value,
            customCategoryOrder = _preferences.value.customCategoryOrder,
            selectedUniversalCodes = _selectedUniversalCodes.value,
            selectedSubKeys = _selectedSubKeys.value,
            newFlagCodes = _newFlagCodes.value,
            removedFlagCodes = _removedFlagCodes.value,
            updatedFlagCodes = _updatedFlagCodes.value,
            newSubKeys = _newSubKeys.value,
            removedSubKeys = _removedSubKeys.value,
            updatedSubKeys = _updatedSubKeys.value,
            maxMaterialize = flags.size.coerceAtLeast(1),
            universalProvenanceMap = _universalProvenance.value,
            subProvenanceMap = _subProvenance.value,
            backupSessionsById = _backupSessions.value.associateBy { it.sessionId },
            activeBackupSessionIdFilter = _activeBackupSessionFilter.value
        ).displayViews.map { it.flag }
    }

    fun targetsCategory(categoryName: String): List<UniversalFlag> {
        val catOv = _categoryOverrides.value
        return _allFlags.value.filter { (catOv[it.code] ?: it.category) == categoryName }
    }

    fun targetsSelectedFlags(): List<UniversalFlag> {
        val selU = _selectedUniversalCodes.value
        val selS = _selectedSubKeys.value
        return _allFlags.value.filter { f ->
            selU.contains(f.code) || f.subFlags.any { selS.contains(FlagsStudioEngine.compositeKey(f.code, it.code)) }
        }
    }

    fun targetsFavorites(): List<UniversalFlag> {
        val favU = _favoriteUniversalCodes.value
        val favS = _favoriteSubKeys.value
        return _allFlags.value.filter { f ->
            favU.contains(f.code) || f.subFlags.any { favS.contains(FlagsStudioEngine.compositeKey(f.code, it.code)) }
        }
    }

    fun targetsNewFlags(): List<UniversalFlag> = _allFlags.value.filter { _newFlagCodes.value.contains(it.code) }

    fun targetsModifiedFlags(): List<UniversalFlag> {
        val modCodes = _workingEdits.value.values.map { it.universalCode }.toSet()
        return _allFlags.value.filter { modCodes.contains(it.code) }
    }

    // =========================================================================
    // Multi-Selection & Saved Selection Groups (Category 6)
    // =========================================================================

    fun setSelectionMode(enabled: Boolean) {
        _isSelectionMode.value = enabled
        if (!enabled) {
            _selectedUniversalCodes.value = emptySet()
            _selectedSubKeys.value = emptySet()
        }
    }

    fun toggleUniversalSelection(code: String) {
        val cur = _selectedUniversalCodes.value.toMutableSet()
        if (!cur.add(code)) cur.remove(code)
        _selectedUniversalCodes.value = cur
        if (cur.isNotEmpty()) _isSelectionMode.value = true
    }

    fun toggleSubFlagSelection(universalCode: String, subCode: String) {
        val comp = FlagsStudioEngine.compositeKey(universalCode, subCode)
        val cur = _selectedSubKeys.value.toMutableSet()
        if (!cur.add(comp)) cur.remove(comp)
        _selectedSubKeys.value = cur
        if (cur.isNotEmpty()) _isSelectionMode.value = true
    }

    fun selectAllFlags() {
        _selectedUniversalCodes.value = _allFlags.value.map { it.code }.toSet()
        _isSelectionMode.value = true
    }

    fun selectVisibleFlags() {
        _selectedUniversalCodes.value = _computedView.value.displayViews.map { it.flag.code }.toSet()
        _isSelectionMode.value = true
    }

    fun selectCategoryFlags(categoryName: String) {
        val add = targetsCategory(categoryName).map { it.code }
        _selectedUniversalCodes.value = _selectedUniversalCodes.value + add
        _isSelectionMode.value = true
    }

    fun selectByStableIdRange(startId: Long, endId: Long) {
        val hits = FlagsStudioSearchAndFilterEngine.selectByStableIdRange(_allFlags.value, startId, endId)
        _selectedUniversalCodes.value = hits
        if (hits.isNotEmpty()) _isSelectionMode.value = true
        scope.launch { emitUiEvent(UiEvent.ShowToast("Selected ${hits.size} flag(s) in Stable ID range")) }
    }

    fun selectByNumberRange(startOneBased: Int, endOneBased: Int) {
        val hits = FlagsStudioSearchAndFilterEngine.selectByNumberRange(_allFlags.value, startOneBased, endOneBased)
        _selectedUniversalCodes.value = hits
        if (hits.isNotEmpty()) _isSelectionMode.value = true
        scope.launch { emitUiEvent(UiEvent.ShowToast("Selected ${hits.size} flag(s) in index range")) }
    }

    fun selectAllFavorites() {
        _selectedUniversalCodes.value = targetsFavorites().map { it.code }.toSet()
        _isSelectionMode.value = true
    }

    fun selectAllModified() {
        _selectedUniversalCodes.value = targetsModifiedFlags().map { it.code }.toSet()
        _isSelectionMode.value = true
    }

    fun selectAllNew() {
        _selectedUniversalCodes.value = targetsNewFlags().map { it.code }.toSet()
        _isSelectionMode.value = true
    }

    fun invertSelection() {
        val cur = _selectedUniversalCodes.value
        val inverted = HashSet<String>(_allFlags.value.size)
        for (f in _allFlags.value) {
            if (!cur.contains(f.code)) inverted.add(f.code)
        }
        _selectedUniversalCodes.value = inverted
        _isSelectionMode.value = true
    }

    fun deselectAll() {
        _selectedUniversalCodes.value = emptySet()
        _selectedSubKeys.value = emptySet()
    }

    fun saveSelectionGroup(name: String, markFavorite: Boolean = false) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val grp = FlagsSelectionGroup(
            name = clean,
            isFavorite = markFavorite,
            universalCodes = _selectedUniversalCodes.value,
            subFlagKeys = _selectedSubKeys.value
        )
        _selectionGroups.value = listOf(grp) + _selectionGroups.value
        persistMetaAsync()
        scope.launch { emitUiEvent(UiEvent.ShowToast("Saved selection group '$clean'")) }
    }

    fun restoreSelectionGroup(group: FlagsSelectionGroup) {
        _selectedUniversalCodes.value = group.universalCodes
        _selectedSubKeys.value = group.subFlagKeys
        _isSelectionMode.value = true
        scope.launch { emitUiEvent(UiEvent.ShowToast("Restored '${group.name}'")) }
    }

    fun renameSelectionGroup(id: String, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        _selectionGroups.value = _selectionGroups.value.map { if (it.id == id) it.copy(name = clean) else it }
        persistMetaAsync()
    }

    fun deleteSelectionGroup(id: String) {
        _selectionGroups.value = _selectionGroups.value.filterNot { it.id == id }
        persistMetaAsync()
    }

    // =========================================================================
    // Favorites, Pinned, Labels, Notes & Recently Viewed (Category 7)
    // =========================================================================

    fun toggleFavoriteUniversal(code: String) {
        val cur = _favoriteUniversalCodes.value.toMutableSet()
        val added = cur.add(code)
        if (!added) cur.remove(code)
        _favoriteUniversalCodes.value = cur
        persistMetaAsync()
        scope.launch { emitUiEvent(UiEvent.ShowToast(if (added) "Added to Favorites" else "Removed from Favorites")) }
    }

    fun toggleFavoriteSubFlag(universalCode: String, subCode: String) {
        val comp = FlagsStudioEngine.compositeKey(universalCode, subCode)
        val cur = _favoriteSubKeys.value.toMutableSet()
        val added = cur.add(comp)
        if (!added) cur.remove(comp)
        _favoriteSubKeys.value = cur
        persistMetaAsync()
        scope.launch { emitUiEvent(UiEvent.ShowToast(if (added) "Sub-Flag favorited" else "Sub-Flag unfavorited")) }
    }

    fun togglePinUniversal(code: String) {
        val cur = _pinnedCodes.value.toMutableSet()
        val added = cur.add(code)
        if (!added) cur.remove(code)
        _pinnedCodes.value = cur
        persistMetaAsync()
    }

    fun updateFavoriteMetadata(code: String, label: String, note: String) {
        val nextLabels = _favoriteLabels.value.toMutableMap()
        if (label.isBlank()) nextLabels.remove(code) else nextLabels[code] = label.trim()
        val nextNotes = _favoriteNotes.value.toMutableMap()
        if (note.isBlank()) nextNotes.remove(code) else nextNotes[code] = note.trim()
        _favoriteLabels.value = nextLabels
        _favoriteNotes.value = nextNotes
        persistMetaAsync()
    }

    fun markFlagViewed(code: String) {
        recordRecentCode(_recentlyViewedCodes, code)
    }

    private fun recordRecentCode(flow: MutableStateFlow<List<String>>, code: String) {
        val next = flow.value.toMutableList()
        next.remove(code)
        next.add(0, code)
        flow.value = next.take(30)
        persistMetaAsync()
    }

    fun reassignFlagCategory(universalCode: String, newCategory: String) {
        val next = _categoryOverrides.value.toMutableMap()
        next[universalCode] = newCategory
        _categoryOverrides.value = next
        persistMetaAsync()
    }

    fun restoreOriginalCategory(universalCode: String) {
        val next = _categoryOverrides.value.toMutableMap()
        next.remove(universalCode)
        _categoryOverrides.value = next
        persistMetaAsync()
    }

    // =========================================================================
    // Undo / Redo / History / Snapshots (Category 8 & 16)
    // =========================================================================

    private fun commitTransaction(
        label: String,
        before: Map<String, WorkingSubEdit>,
        after: Map<String, WorkingSubEdit>,
        newEntries: List<FlagsHistoryEntry>
    ): String {
        val tx = FlagsUndoTransaction(
            label = label,
            beforeEdits = before,
            afterEdits = after,
            historyEntryIds = newEntries.map { it.id }
        )
        if (undoStack.size >= 30) undoStack.removeFirst()
        undoStack.addLast(tx)
        redoStack.clear()
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = false

        _workingEdits.value = after
        _hasUnsavedDraftChanges.value = true
        if (newEntries.isNotEmpty()) {
            val nextHist = (newEntries.reversed() + _historyEntries.value).take(500)
            _historyEntries.value = nextHist
            scope.launch(Dispatchers.IO) { FlagsStudioStorage.saveHistory(application, nextHist) }
        }
        scheduleAutosaveDraft()
        refreshAnalyticsAsync()
        return tx.id
    }

    fun undoLastChange(): Boolean {
        if (undoStack.isEmpty()) return false
        val tx = undoStack.removeLast()
        redoStack.addLast(tx)
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()

        _workingEdits.value = tx.beforeEdits
        _hasUnsavedDraftChanges.value = true
        val undoneIds = tx.historyEntryIds.toSet()
        if (undoneIds.isNotEmpty()) {
            val nextHist = _historyEntries.value.map { if (undoneIds.contains(it.id)) it.copy(isUndone = true) else it }
            _historyEntries.value = nextHist
            scope.launch(Dispatchers.IO) { FlagsStudioStorage.saveHistory(application, nextHist) }
        }
        scheduleAutosaveDraft()
        refreshAnalyticsAsync()
        return true
    }

    fun redoLastChange(): Boolean {
        if (redoStack.isEmpty()) return false
        val tx = redoStack.removeLast()
        undoStack.addLast(tx)
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()

        _workingEdits.value = tx.afterEdits
        _hasUnsavedDraftChanges.value = true
        val redoneIds = tx.historyEntryIds.toSet()
        if (redoneIds.isNotEmpty()) {
            val nextHist = _historyEntries.value.map { if (redoneIds.contains(it.id)) it.copy(isUndone = false) else it }
            _historyEntries.value = nextHist
            scope.launch(Dispatchers.IO) { FlagsStudioStorage.saveHistory(application, nextHist) }
        }
        scheduleAutosaveDraft()
        refreshAnalyticsAsync()
        return true
    }

    fun undoSpecificSubFlagHistoryEntry(entry: FlagsHistoryEntry) {
        if (entry.subCode.isNullOrBlank()) {
            scope.launch { emitUiEvent(UiEvent.ShowToast("Use Undo or Snapshot Restore for multi-flag entries")) }
            return
        }
        val uFlag = _allFlags.value.firstOrNull { it.code == entry.universalCode } ?: return
        val restoredVal = if (entry.previousValueSummary == "Unset") {
            null
        } else {
            val cleanPrev = entry.previousValueSummary
                .removeSuffix(" (Enabled)")
                .removeSuffix(" (Disabled)")
            FlagsStudioEngine.inferTypedValueFromRaw(cleanPrev)
        }
        applySingleSubEdit(
            universalFlag = uFlag,
            subCode = entry.subCode,
            subName = entry.subName ?: entry.subCode,
            newValue = restoredVal,
            operation = FlagsHistoryOperation.ROLLBACK,
            sourceLabel = "History Revert"
        )
        _historyEntries.value = _historyEntries.value.map { if (it.id == entry.id) it.copy(isUndone = true) else it }
    }

    fun saveHistoryFilterOp(op: FlagsHistoryOperation?) {
        _savedHistoryFilterOp.value = op
        persistMetaAsync()
    }

    fun clearHistoryConfirmed() {
        _historyEntries.value = emptyList()
        undoStack.clear()
        redoStack.clear()
        _canUndo.value = false
        _canRedo.value = false
        scope.launch(Dispatchers.IO) { FlagsStudioStorage.saveHistory(application, emptyList()) }
        scope.launch { emitUiEvent(UiEvent.ShowToast("Modification history cleared")) }
    }

    fun verifyHistoryIntegrity(): String {
        val entries = _historyEntries.value
        val broken = entries.count { it.universalCode.isBlank() || it.universalName.isBlank() }
        return if (broken == 0) {
            "History Integrity OK (${entries.size} verified records)"
        } else {
            "Warning: $broken incomplete record(s) across ${entries.size} entries"
        }
    }

    fun createSnapshot(label: String) {
        createSnapshotInternal(label.ifBlank { "Snapshot #${_snapshots.value.size + 1}" }, isAuto = false, editsOverride = null)
        scope.launch { emitUiEvent(UiEvent.ShowToast("Recovery snapshot saved")) }
    }

    private fun createSnapshotInternal(
        label: String,
        isAuto: Boolean,
        editsOverride: Map<String, WorkingSubEdit>?
    ) {
        val edits = editsOverride ?: _workingEdits.value
        val snap = FlagsSnapshotRecord(
            label = label,
            isAutoCheckpoint = isAuto,
            modifiedCount = edits.size,
            edits = HashMap(edits)
        )
        val next = (listOf(snap) + _snapshots.value).take(25)
        _snapshots.value = next
        scope.launch(Dispatchers.IO) { FlagsStudioStorage.saveSnapshots(application, next) }
    }

    fun restoreSnapshot(snapshot: FlagsSnapshotRecord) {
        val before = _workingEdits.value
        val entry = FlagsHistoryEntry(
            universalCode = "*",
            universalName = snapshot.label,
            category = "Snapshot",
            operation = FlagsHistoryOperation.SNAPSHOT_RESTORE,
            previousValueSummary = "${before.size} modified param(s)",
            newValueSummary = "${snapshot.modifiedCount} param(s) from snapshot",
            sourceLabel = "Snapshot Restore"
        )
        commitTransaction("Restore ${snapshot.label}", before, HashMap(snapshot.edits), listOf(entry))
        scope.launch { emitUiEvent(UiEvent.ShowToast("Restored snapshot '${snapshot.label}'")) }
    }

    fun compareSnapshotToCurrent(snapshot: FlagsSnapshotRecord) {
        val report = FlagsStudioEngine.compareOriginalVsCurrent(
            allFlags = _allFlags.value,
            baselineMap = snapshot.edits.values.groupBy { it.universalCode }.mapValues { (_, list) ->
                list.associate { it.subCode to BaselineSubParam(it.subCode, it.subName, it.currentValue ?: FlagParamValue.ofNull()) }
            },
            workingEdits = _workingEdits.value,
            categoryOverrides = _categoryOverrides.value
        ).copy(leftLabel = snapshot.label, rightLabel = "Current Working State")
        _comparisonReport.value = report
    }

    fun compareOriginalVsCurrent() {
        val report = FlagsStudioEngine.compareOriginalVsCurrent(
            allFlags = _allFlags.value,
            baselineMap = _baselineMap.value,
            workingEdits = _workingEdits.value,
            categoryOverrides = _categoryOverrides.value
        )
        _comparisonReport.value = report
    }

    fun compareWithSafFile(uri: Uri, fileName: String) {
        scope.launch {
            _busyMessage.value = "Comparing against $fileName..."
            val idx = MappingIndexService.getOrLoadActiveIndex(application)
            val preview = withContext(Dispatchers.IO) {
                application.contentResolver.openInputStream(uri)?.use { stream ->
                    FlagsStudioEngine.previewImportStream(
                        inputStream = stream,
                        fileName = fileName,
                        mappingIndex = idx,
                        currentBaseline = _baselineMap.value,
                        currentWorkingEdits = _workingEdits.value
                    )
                }
            }
            if (preview == null || !preview.isValid) {
                _busyMessage.value = null
                emitUiEvent(UiEvent.ShowToast(preview?.errorMessage ?: "Could not read $fileName for comparison"))
                return@launch
            }
            val report = withContext(Dispatchers.Default) {
                FlagsStudioEngine.compareOriginalVsCurrent(
                    allFlags = _allFlags.value,
                    baselineMap = preview.parsedBaseline,
                    workingEdits = _workingEdits.value,
                    categoryOverrides = _categoryOverrides.value
                ).copy(leftLabel = fileName, rightLabel = "Current Working State")
            }
            _comparisonReport.value = report
            _busyMessage.value = null
        }
    }

    fun restoreOriginalConfiguration() {
        val before = _workingEdits.value
        if (before.isEmpty()) {
            scope.launch { emitUiEvent(UiEvent.ShowToast("Working configuration already matches original")) }
            return
        }
        createSnapshotInternal("Auto Pre-Restore Original", isAuto = true, editsOverride = before)
        val entry = FlagsHistoryEntry(
            universalCode = "*",
            universalName = "Restore Original Configuration",
            category = "All",
            operation = FlagsHistoryOperation.ROLLBACK,
            previousValueSummary = "${before.size} modified param(s)",
            newValueSummary = "Original imported baseline restored",
            sourceLabel = "Restore Original"
        )
        commitTransaction("Restore Original Configuration", before, emptyMap(), listOf(entry))
        scope.launch { emitUiEvent(UiEvent.ShowToast("Restored original baseline configuration")) }
    }

    fun clearComparisonReport() {
        _comparisonReport.value = null
    }

    // =========================================================================
    // Draft Autosave, Recovery & Manual Save (Category 16)
    // =========================================================================

    private fun scheduleAutosaveDraft() {
        if (!_preferences.value.autosaveEnabled) return
        autosaveJob?.cancel()
        autosaveJob = scope.launch(Dispatchers.IO) {
            kotlinx.coroutines.delay(650L)
            FlagsStudioStorage.saveWorkingDraft(
                context = application,
                baseline = _baselineMap.value,
                edits = _workingEdits.value,
                sourceLabel = _preservedEnvelope.value?.fileName
            )
            _hasUnsavedDraftChanges.value = false
        }
    }

    fun saveManualDraft() {
        scope.launch(Dispatchers.IO) {
            FlagsStudioStorage.saveWorkingDraft(
                context = application,
                baseline = _baselineMap.value,
                edits = _workingEdits.value,
                sourceLabel = _preservedEnvelope.value?.fileName
            )
            _preservedEnvelope.value?.let { FlagsStudioStorage.savePreservedEnvelope(application, it) }
            _hasUnsavedDraftChanges.value = false
            _hasRecoverableDraft.value = false
            emitUiEvent(UiEvent.ShowToast("Working configuration saved to draft storage"))
        }
    }

    fun recoverInterruptedDraft() {
        scope.launch(Dispatchers.IO) {
            val draft = FlagsStudioStorage.loadWorkingDraft(application)
            val env = FlagsStudioStorage.loadPreservedEnvelope(application)
            if (draft != null) {
                _baselineMap.value = draft.baseline
                _workingEdits.value = draft.edits
                if (env != null) _preservedEnvelope.value = env
                _hasRecoverableDraft.value = false
                refreshAnalyticsAsync()
                emitUiEvent(UiEvent.ShowToast("Recovered ${draft.edits.size} working edit(s)"))
            }
        }
    }

    fun dismissDraftRecoveryBanner() {
        _hasRecoverableDraft.value = false
    }

    // =========================================================================
    // Import & Merge System (Category 10)
    // =========================================================================

    private suspend fun resolveEffectiveIndex(): MappingIndex {
        val current = _allFlags.value
        val serviceIdx = MappingIndexService.getOrLoadActiveIndex(application)
        if (current.isEmpty()) return serviceIdx
        val matchesService = current.size == serviceIdx.flags.size &&
            current.firstOrNull()?.code == serviceIdx.flags.firstOrNull()?.code &&
            current.lastOrNull()?.code == serviceIdx.flags.lastOrNull()?.code
        return if (matchesService) {
            serviceIdx
        } else {
            withContext(Dispatchers.Default) {
                MappingIndex.build(
                    flags = current,
                    sourceName = serviceIdx.sourceName,
                    isCustom = serviceIdx.isCustom,
                    fingerprint = "studio:${current.size}:${current.firstOrNull()?.code}:${current.lastOrNull()?.code}"
                )
            }
        }
    }

    fun previewImportFromUri(uri: Uri, fileName: String) {
        scope.launch {
            _busyMessage.value = "Inspecting & validating $fileName..."
            val idx = resolveEffectiveIndex()
            val preview = withContext(Dispatchers.IO) {
                application.contentResolver.openInputStream(uri)?.use { stream ->
                    FlagsStudioEngine.previewImportStream(
                        inputStream = stream,
                        fileName = fileName,
                        mappingIndex = idx,
                        currentBaseline = _baselineMap.value,
                        currentWorkingEdits = _workingEdits.value
                    )
                } ?: FlagsImportPreviewResult(
                    fileName = fileName,
                    detectedFormat = StudioConfigFormat.FLAT_JSON,
                    isValid = false,
                    errorMessage = "Could not open selected file"
                )
            }
            _importPreview.value = preview
            _busyMessage.value = null
        }
    }

    fun previewImportFromRawJson(rawJson: String, sourceLabel: String = "Clipboard JSON") {
        if (rawJson.isBlank()) {
            scope.launch { emitUiEvent(UiEvent.ShowToast("Clipboard or input JSON is empty")) }
            return
        }
        scope.launch {
            _busyMessage.value = "Parsing $sourceLabel..."
            val idx = resolveEffectiveIndex()
            val preview = withContext(Dispatchers.Default) {
                FlagsStudioEngine.previewImportText(
                    rawJson = rawJson,
                    fileName = sourceLabel,
                    mappingIndex = idx,
                    currentBaseline = _baselineMap.value,
                    currentWorkingEdits = _workingEdits.value
                )
            }
            _importPreview.value = preview
            _busyMessage.value = null
        }
    }

    fun previewImportFromClipboard() {
        val cm = application.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val txt = cm.primaryClip?.getItemAt(0)?.coerceToText(application)?.toString().orEmpty()
        previewImportFromRawJson(txt, "Clipboard JSON")
    }

    fun dismissImportPreview() {
        _importPreview.value = null
    }

    fun applyImportPreview(
        mergeMode: StudioImportMergeMode,
        importScope: StudioImportScope,
        selectedCategory: String?,
        importFavoritesToo: Boolean,
        selectedEntryKeys: Set<String>? = null
    ) {
        val preview = _importPreview.value ?: return
        if (!preview.isValid) return

        scope.launch {
            _busyMessage.value = "Merging configuration..."
            val idx = resolveEffectiveIndex()
            // Save pre-import rollback point (including provenance)
            _preImportBackupBaseline.value = _baselineMap.value
            _preImportBackupEdits.value = _workingEdits.value
            _preImportUniversalProvenance.value = _universalProvenance.value
            _preImportSubProvenance.value = _subProvenance.value
            _preImportBackupSessions.value = _backupSessions.value
            createSnapshotInternal("Auto Pre-Import: ${preview.fileName}", isAuto = true, editsOverride = _workingEdits.value)

            val prevBaseline = _baselineMap.value
            val prevEdits = _workingEdits.value
            val (nextBase, nextEdits, count) = withContext(Dispatchers.Default) {
                FlagsStudioEngine.mergeImportedConfiguration(
                    preview = preview,
                    mergeMode = mergeMode,
                    scope = importScope,
                    selectedCategory = selectedCategory,
                    selectedUniversalCodes = _selectedUniversalCodes.value,
                    favoriteUniversalCodes = _favoriteUniversalCodes.value,
                    mappingIndex = idx,
                    currentBaseline = prevBaseline,
                    currentEdits = prevEdits,
                    selectedEntryKeys = selectedEntryKeys
                )
            }

            // Record Backup Provenance strictly reflecting imported backup provenance
            val now = System.currentTimeMillis()
            val sessionId = "bsess_${java.util.UUID.randomUUID().toString().take(8)}"
            val nextSubProv = _subProvenance.value.toMutableMap()
            val nextUniProv = _universalProvenance.value.toMutableMap()

            var enUni = 0
            var disUni = 0
            var enSub = 0
            var disSub = 0

            for ((uCode, importedSubs) in preview.parsedBaseline) {
                val uFlag = idx?.resolveUniversal(uCode)
                val cat = uFlag?.category ?: MetaConfigParser.detectCategory(uCode)
                val inScope = when (importScope) {
                    StudioImportScope.CATEGORY_ONLY -> selectedCategory.isNullOrBlank() || cat == selectedCategory
                    StudioImportScope.UNIVERSAL_ONLY -> _selectedUniversalCodes.value.contains(uCode)
                    StudioImportScope.FAVORITES_ONLY -> _favoriteUniversalCodes.value.contains(uCode)
                    StudioImportScope.ALL_ENTRIES, StudioImportScope.MODIFIED_ONLY -> true
                }
                if (!inScope) continue

                var uHadAppliedSub = false
                var uEnabledThisImport = false
                var uAllDisabledThisImport = true
                var uSawBoolInImport = false
                var firstSubImportedVal: FlagParamValue? = null
                var firstSubPreVal: FlagParamValue? = null

                for ((sCode, importedParam) in importedSubs) {
                    val comp = FlagsStudioEngine.compositeKey(uCode, sCode)
                    if (selectedEntryKeys != null && !selectedEntryKeys.contains(comp)) continue

                    val preBase = prevBaseline[uCode]?.get(sCode)?.value
                    val preEff = prevEdits[comp]?.currentValue ?: preBase
                    if (importScope == StudioImportScope.MODIFIED_ONLY && preEff == importedParam.value) continue

                    val appliedFromBackup = when (mergeMode) {
                        StudioImportMergeMode.SKIP_EXISTING -> preEff == null
                        StudioImportMergeMode.KEEP_EXISTING -> preBase == null && prevEdits[comp] == null
                        StudioImportMergeMode.REPLACE_AFTER_CONFIRM -> true
                        StudioImportMergeMode.MERGE_COMPATIBLE ->
                            preEff == null || preEff.type == importedParam.value.type || preEff.type == StudioParamDataType.UNSET
                    }
                    if (!appliedFromBackup) continue

                    uHadAppliedSub = true
                    if (firstSubImportedVal == null) {
                        firstSubImportedVal = importedParam.value
                        firstSubPreVal = preEff
                    }
                    val isBool = importedParam.value.type == StudioParamDataType.BOOLEAN
                    val isEnabledInBackup = isBool && importedParam.value.boolValue == true
                    if (isBool) {
                        uSawBoolInImport = true
                        if (isEnabledInBackup) {
                            uEnabledThisImport = true
                            uAllDisabledThisImport = false
                            enSub++
                        } else {
                            disSub++
                        }
                    } else {
                        uAllDisabledThisImport = false
                    }

                    val existingProv = nextSubProv[comp]
                    // Strict rule: BACKUP badge reflects backup provenance ONLY:
                    // enabled in an imported backup (never set true for manually enabled flags)
                    val resolvedEnabledByBackup = isEnabledInBackup || (existingProv?.enabledByBackup == true)
                    nextSubProv[comp] = BackupProvenanceRecord(
                        key = comp,
                        universalCode = uCode,
                        subCode = sCode,
                        includedInBackup = true,
                        enabledByBackup = resolvedEnabledByBackup,
                        originalPreImportValue = existingProv?.originalPreImportValue ?: preEff,
                        importedBackupValue = importedParam.value,
                        manuallyModifiedAfterImport = false,
                        lastModificationSource = FlagsModificationSource.BACKUP_IMPORT,
                        lastModificationTimestamp = now,
                        importSessionId = sessionId,
                        backupName = preview.fileName,
                        backupFormat = preview.detectedFormat
                    )
                }

                if (uHadAppliedSub) {
                    if (uEnabledThisImport) enUni++
                    else if (uSawBoolInImport && uAllDisabledThisImport) disUni++

                    val prevUProv = nextUniProv[uCode]
                    val anySubBacked = uEnabledThisImport ||
                        (prevUProv?.enabledByBackup == true) ||
                        nextSubProv.values.any { it.universalCode == uCode && it.enabledByBackup }
                    nextUniProv[uCode] = BackupProvenanceRecord(
                        key = uCode,
                        universalCode = uCode,
                        subCode = null,
                        includedInBackup = true,
                        enabledByBackup = anySubBacked,
                        originalPreImportValue = prevUProv?.originalPreImportValue ?: firstSubPreVal,
                        importedBackupValue = firstSubImportedVal,
                        manuallyModifiedAfterImport = false,
                        lastModificationSource = FlagsModificationSource.BACKUP_IMPORT,
                        lastModificationTimestamp = now,
                        importSessionId = sessionId,
                        backupName = preview.fileName,
                        backupFormat = preview.detectedFormat
                    )
                }
            }

            val session = BackupImportSession(
                sessionId = sessionId,
                backupName = preview.fileName,
                backupFormat = preview.detectedFormat,
                importedAt = now,
                checksumSha256 = preview.envelope?.checksumSha256.orEmpty(),
                mergeMode = mergeMode,
                enabledUniversalCount = enUni,
                enabledSubFlagCount = enSub,
                disabledUniversalCount = disUni,
                disabledSubFlagCount = disSub,
                totalAppliedCount = count,
                unmatchedCount = preview.unmappedCount,
                conflictCount = preview.conflictCount
            )
            val nextSessions = (listOf(session) + _backupSessions.value).take(50)

            // Compute automatic comparison markers (New, Removed, Updated vs previous baseline)
            val newCodes = LinkedHashSet<String>()
            val remCodes = LinkedHashSet<String>()
            val updCodes = LinkedHashSet<String>()
            if (prevBaseline.isNotEmpty()) {
                for ((k, subs) in nextBase) {
                    if (!prevBaseline.containsKey(k)) newCodes.add(k)
                    else if (prevBaseline[k] != subs) updCodes.add(k)
                }
                for (k in prevBaseline.keys) {
                    if (!nextBase.containsKey(k)) remCodes.add(k)
                }
            }
            _newFlagCodes.value = newCodes
            _removedFlagCodes.value = remCodes
            _updatedFlagCodes.value = updCodes

            _baselineMap.value = nextBase
            _subProvenance.value = nextSubProv
            _universalProvenance.value = nextUniProv
            _backupSessions.value = nextSessions
            if (preview.envelope != null) _preservedEnvelope.value = preview.envelope
            if (importFavoritesToo && preview.importedFavorites.isNotEmpty()) {
                _favoriteUniversalCodes.value = _favoriteUniversalCodes.value + preview.importedFavorites
                persistMetaAsync()
            }

            val entry = FlagsHistoryEntry(
                universalCode = "IMPORT",
                universalName = preview.fileName,
                category = "Import",
                operation = FlagsHistoryOperation.IMPORT,
                previousValueSummary = "${prevBaseline.size} baseline flags",
                newValueSummary = "$count entries merged (${mergeMode.label})",
                sourceLabel = preview.detectedFormat.label
            )
            commitTransaction("Import ${preview.fileName}", prevEdits, nextEdits, listOf(entry))
            withContext(Dispatchers.IO) {
                FlagsStudioStorage.saveBackupProvenance(
                    application,
                    FlagsStudioStorage.PersistedBackupProvenanceState(
                        subProvenance = nextSubProv,
                        universalProvenance = nextUniProv,
                        sessions = nextSessions
                    )
                )
                FlagsStudioStorage.saveWorkingDraft(
                    context = application,
                    baseline = nextBase,
                    edits = nextEdits,
                    sourceLabel = preview.envelope?.fileName ?: preview.fileName
                )
                preview.envelope?.let { FlagsStudioStorage.savePreservedEnvelope(application, it) }
            }
            _canRollbackImport.value = true
            _importPreview.value = null
            _busyMessage.value = null
            revalidateAsync(silent = true)
            emitUiEvent(UiEvent.ShowToast("Merged $count entries from ${preview.fileName}"))
        }
    }

    fun rollbackLastImport() {
        val prevBase = _preImportBackupBaseline.value ?: return
        val prevEdits = _preImportBackupEdits.value ?: return
        _baselineMap.value = prevBase
        _workingEdits.value = prevEdits
        _preImportUniversalProvenance.value?.let { _universalProvenance.value = it }
        _preImportSubProvenance.value?.let { _subProvenance.value = it }
        _preImportBackupSessions.value?.let { _backupSessions.value = it }
        _preImportBackupBaseline.value = null
        _preImportBackupEdits.value = null
        _preImportUniversalProvenance.value = null
        _preImportSubProvenance.value = null
        _preImportBackupSessions.value = null
        _canRollbackImport.value = false
        _newFlagCodes.value = emptySet()
        _removedFlagCodes.value = emptySet()
        _updatedFlagCodes.value = emptySet()
        persistProvenanceAndDraftAsync()
        refreshAnalyticsAsync()
        scope.launch { emitUiEvent(UiEvent.ShowToast("Rolled back last import cleanly")) }
    }

    // =========================================================================
    // Backup Provenance Tracking & Management (Part B)
    // =========================================================================

    private fun markProvenanceModifiedIfTracked(
        universalCode: String,
        subKeys: Collection<String>,
        source: FlagsModificationSource
    ) {
        val curSub = _subProvenance.value
        val curUni = _universalProvenance.value
        val hasTrackedSub = subKeys.any { curSub.containsKey(it) }
        val hasTrackedUni = curUni.containsKey(universalCode)
        if (!hasTrackedSub && !hasTrackedUni) return

        val now = System.currentTimeMillis()
        if (hasTrackedSub) {
            val nextSub = curSub.toMutableMap()
            for (comp in subKeys) {
                val rec = nextSub[comp] ?: continue
                nextSub[comp] = rec.copy(
                    manuallyModifiedAfterImport = true,
                    lastModificationSource = source,
                    lastModificationTimestamp = now
                )
            }
            _subProvenance.value = nextSub
        }
        if (hasTrackedUni) {
            val nextUni = curUni.toMutableMap()
            val uRec = nextUni[universalCode]
            if (uRec != null) {
                nextUni[universalCode] = uRec.copy(
                    manuallyModifiedAfterImport = true,
                    lastModificationSource = source,
                    lastModificationTimestamp = now
                )
                _universalProvenance.value = nextUni
            }
        }
        persistProvenanceAsync()
    }

    private fun markBulkProvenanceModifiedIfTracked(
        subKeys: Collection<String>,
        source: FlagsModificationSource
    ) {
        val curSub = _subProvenance.value
        val curUni = _universalProvenance.value
        if (curSub.isEmpty() && curUni.isEmpty()) return

        val now = System.currentTimeMillis()
        val touchedUni = HashSet<String>()
        var subChanged = false
        val nextSub = curSub.toMutableMap()
        for (comp in subKeys) {
            val rec = nextSub[comp] ?: continue
            subChanged = true
            touchedUni.add(rec.universalCode)
            nextSub[comp] = rec.copy(
                manuallyModifiedAfterImport = true,
                lastModificationSource = source,
                lastModificationTimestamp = now
            )
        }
        var uniChanged = false
        val nextUni = curUni.toMutableMap()
        for (uCode in touchedUni) {
            val uRec = nextUni[uCode] ?: continue
            uniChanged = true
            nextUni[uCode] = uRec.copy(
                manuallyModifiedAfterImport = true,
                lastModificationSource = source,
                lastModificationTimestamp = now
            )
        }
        if (subChanged) _subProvenance.value = nextSub
        if (uniChanged) _universalProvenance.value = nextUni
        if (subChanged || uniChanged) persistProvenanceAsync()
    }

    fun clearSelectedProvenance(universalCodes: Set<String>) {
        if (universalCodes.isEmpty()) return
        val nextUni = _universalProvenance.value.toMutableMap()
        val nextSub = _subProvenance.value.toMutableMap()
        universalCodes.forEach { uCode ->
            nextUni.remove(uCode)
            val toRemove = nextSub.keys.filter { it.startsWith("$uCode::") }
            toRemove.forEach { nextSub.remove(it) }
        }
        _universalProvenance.value = nextUni
        _subProvenance.value = nextSub
        persistProvenanceAsync()
        scope.launch { emitUiEvent(UiEvent.ShowToast("Cleared backup metadata for ${universalCodes.size} flag(s); states preserved")) }
    }

    fun clearSessionProvenance(sessionId: String) {
        val nextSub = _subProvenance.value.filterValues { it.importSessionId != sessionId }
        val nextUni = _universalProvenance.value.filterValues { it.importSessionId != sessionId }
        val nextSessions = _backupSessions.value.filterNot { it.sessionId == sessionId }
        if (_activeBackupSessionFilter.value == sessionId) {
            _activeBackupSessionFilter.value = null
        }
        _subProvenance.value = nextSub
        _universalProvenance.value = nextUni
        _backupSessions.value = nextSessions
        persistProvenanceAsync()
        scope.launch { emitUiEvent(UiEvent.ShowToast("Cleared session metadata; flag states preserved")) }
    }

    fun clearAllProvenance() {
        _subProvenance.value = emptyMap()
        _universalProvenance.value = emptyMap()
        _backupSessions.value = emptyList()
        _activeBackupSessionFilter.value = null
        persistProvenanceAsync()
        scope.launch { emitUiEvent(UiEvent.ShowToast("Cleared all backup provenance badges; flag states preserved")) }
    }

    private fun persistProvenanceAsync() {
        provenanceSaveJob?.cancel()
        provenanceSaveJob = scope.launch(Dispatchers.IO) {
            kotlinx.coroutines.delay(750L)
            val state = FlagsStudioStorage.PersistedBackupProvenanceState(
                subProvenance = _subProvenance.value,
                universalProvenance = _universalProvenance.value,
                sessions = _backupSessions.value
            )
            FlagsStudioStorage.saveBackupProvenance(application, state)
        }
    }

    private fun persistProvenanceAndDraftAsync() {
        val state = FlagsStudioStorage.PersistedBackupProvenanceState(
            subProvenance = _subProvenance.value,
            universalProvenance = _universalProvenance.value,
            sessions = _backupSessions.value
        )
        val base = _baselineMap.value
        val edits = _workingEdits.value
        val src = _preservedEnvelope.value?.fileName
        provenanceSaveJob?.cancel()
        provenanceSaveJob = scope.launch(Dispatchers.IO) {
            FlagsStudioStorage.saveBackupProvenance(application, state)
            FlagsStudioStorage.saveWorkingDraft(application, base, edits, src)
        }
    }

    suspend fun flushPendingPersistence() {
        autosaveJob?.join()
        provenanceSaveJob?.join()
    }

    // =========================================================================
    // Validation, Exports, Shares & Filter Presets (Categories 11, 12, 13, 15)
    // =========================================================================

    fun revalidateAsync(silent: Boolean = false) {
        scope.launch {
            val report = withContext(Dispatchers.Default) {
                FlagsStudioEngine.validateConfiguration(
                    allFlags = _allFlags.value,
                    baselineMap = _baselineMap.value,
                    workingEdits = _workingEdits.value,
                    envelope = _preservedEnvelope.value
                )
            }
            _validationReport.value = report
            if (!silent) {
                val msg = if (report.isValid) {
                    "Validation passed (${report.warningCount} warnings)"
                } else {
                    "Validation found ${report.errorCount} error(s)"
                }
                emitUiEvent(UiEvent.ShowToast(msg))
            }
        }
    }

    fun refreshAnalyticsAsync() {
        val flags = _allFlags.value
        if (flags.isEmpty()) return
        scope.launch {
            val rep = withContext(Dispatchers.Default) {
                FlagsStudioEngine.computeAnalytics(
                    allFlags = flags,
                    baselineMap = _baselineMap.value,
                    workingEdits = _workingEdits.value,
                    favoriteUniversalCodes = _favoriteUniversalCodes.value,
                    favoriteSubKeys = _favoriteSubKeys.value,
                    newFlagCodes = _newFlagCodes.value,
                    removedFlagCodes = _removedFlagCodes.value,
                    updatedFlagCodes = _updatedFlagCodes.value,
                    validationReport = _validationReport.value,
                    historyEntries = _historyEntries.value,
                    categoryOverrides = _categoryOverrides.value
                )
            }
            _analyticsReport.value = rep
        }
    }

    fun buildExportPayload(
        exportScope: FlagsExportScope,
        format: FlagsExportFormat,
        categoryName: String? = null
    ): Pair<String, Int> {
        return FlagsStudioEngine.exportConfiguration(
            scope = exportScope,
            format = format,
            allFlags = _allFlags.value,
            baselineMap = _baselineMap.value,
            workingEdits = _workingEdits.value,
            envelope = _preservedEnvelope.value,
            selectedUniversalCodes = _selectedUniversalCodes.value,
            selectedSubKeys = _selectedSubKeys.value,
            favoriteUniversalCodes = _favoriteUniversalCodes.value,
            favoriteSubKeys = _favoriteSubKeys.value,
            categoryOverrides = _categoryOverrides.value,
            categoryFilter = categoryName ?: _categoryFilter.value
        )
    }

    fun exportPayloadToUri(uri: Uri, content: String, label: String) {
        scope.launch(Dispatchers.IO) {
            if (content.isBlank()) {
                emitUiEvent(UiEvent.ShowToast("Export aborted: generated payload is empty"))
                return@launch
            }
            try {
                val out = application.contentResolver.openOutputStream(uri)
                    ?: throw IllegalStateException("Could not open destination file stream")
                out.use { stream ->
                    stream.write(content.toByteArray(Charsets.UTF_8))
                    stream.flush()
                }
                com.example.data.MetaToolsSharedUtils.recordOperation(
                    application,
                    com.example.data.RecentOperationEntry(
                        toolId = "flags_studio",
                        title = "Exported backup",
                        detail = label,
                        success = true
                    )
                )
                emitUiEvent(UiEvent.ShowToast("Exported $label"))
            } catch (e: Exception) {
                com.example.data.MetaToolsSharedUtils.recordOperation(
                    application,
                    com.example.data.RecentOperationEntry(
                        toolId = "flags_studio",
                        title = "Export failed",
                        detail = e.message ?: label,
                        success = false
                    )
                )
                emitUiEvent(UiEvent.ShowToast("Export failed: ${e.message}"))
            }
        }
    }

    fun shareFileContent(fileName: String, content: String, mimeType: String, chooserTitle: String) {
        scope.launch(Dispatchers.IO) {
            try {
                val uri = com.example.data.MappingChangelogEngine.writeShareTempFile(application, fileName, content)
                emitUiEvent(UiEvent.ShareFile(uri, mimeType, chooserTitle))
            } catch (e: Exception) {
                emitUiEvent(UiEvent.ShowToast("Share failed: ${e.message}"))
            }
        }
    }

    fun copyRawText(text: String, toastMessage: String = "Copied to clipboard") {
        val cm = application.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("MetaTools Flags Studio", text))
        scope.launch { emitUiEvent(UiEvent.ShowToast(toastMessage)) }
    }

    fun exportFavoritesBundleJson(): String {
        return FlagsStudioEngine.exportFavoritesBundle(
            favoriteUniversalCodes = _favoriteUniversalCodes.value,
            favoriteSubKeys = _favoriteSubKeys.value,
            pinnedCodes = _pinnedCodes.value,
            labels = _favoriteLabels.value,
            notes = _favoriteNotes.value
        )
    }

    // Filter Presets CRUD
    fun applyFilterPreset(preset: FlagsFilterPreset) {
        _searchQuery.value = preset.searchQuery
        _searchMode.value = preset.searchMode
        _searchScope.value = preset.searchScope
        _filterMode.value = preset.filterMode
        _sortMode.value = preset.sortMode
        _categoryFilter.value = preset.categoryFilter
        val rec = _recentPresetIds.value.toMutableList()
        rec.remove(preset.id)
        rec.add(0, preset.id)
        _recentPresetIds.value = rec.take(10)
        persistMetaAsync()
    }

    fun saveCurrentAsFilterPreset(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val preset = FlagsFilterPreset(
            name = clean,
            searchQuery = _searchQuery.value,
            searchMode = _searchMode.value,
            searchScope = _searchScope.value,
            filterMode = _filterMode.value,
            sortMode = _sortMode.value,
            categoryFilter = _categoryFilter.value
        )
        _filterPresets.value = _filterPresets.value + preset
        persistMetaAsync()
        scope.launch { emitUiEvent(UiEvent.ShowToast("Saved filter preset '$clean'")) }
    }

    fun renameFilterPreset(id: String, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        _filterPresets.value = _filterPresets.value.map { if (it.id == id && !it.isBuiltIn) it.copy(name = clean) else it }
        persistMetaAsync()
    }

    fun duplicateFilterPreset(preset: FlagsFilterPreset) {
        val copy = preset.copy(
            id = "fp_${java.util.UUID.randomUUID().toString().take(8)}",
            name = "${preset.name} (Copy)",
            isBuiltIn = false
        )
        _filterPresets.value = _filterPresets.value + copy
        persistMetaAsync()
    }

    fun toggleFavoriteFilterPreset(id: String) {
        _filterPresets.value = _filterPresets.value.map { if (it.id == id) it.copy(isFavorite = !it.isFavorite) else it }
        persistMetaAsync()
    }

    fun deleteFilterPreset(id: String) {
        _filterPresets.value = _filterPresets.value.filterNot { it.id == id && !it.isBuiltIn }
        persistMetaAsync()
    }

    fun importFilterPresetFromJson(rawJson: String): Boolean {
        val imported = FlagsStudioStorage.importFilterPresetJson(rawJson) ?: return false
        _filterPresets.value = _filterPresets.value + imported
        persistMetaAsync()
        return true
    }

    fun updatePreferences(transform: (FlagsStudioPreferences) -> FlagsStudioPreferences) {
        _preferences.value = transform(_preferences.value)
        persistMetaAsync()
    }

    private fun persistMetaAsync() {
        scope.launch(Dispatchers.IO) {
            val customOnly = _filterPresets.value.filterNot { it.isBuiltIn }
            FlagsStudioStorage.saveMeta(
                application,
                FlagsStudioStorage.StudioPersistedMeta(
                    preferences = _preferences.value,
                    favoriteUniversalCodes = _favoriteUniversalCodes.value,
                    favoriteSubKeys = _favoriteSubKeys.value,
                    pinnedCodes = _pinnedCodes.value,
                    favoriteLabels = _favoriteLabels.value,
                    favoriteNotes = _favoriteNotes.value,
                    categoryOverrides = _categoryOverrides.value,
                    recentlyViewedCodes = _recentlyViewedCodes.value,
                    recentlyEnabledCodes = _recentlyEnabledCodes.value,
                    recentlyDisabledCodes = _recentlyDisabledCodes.value,
                    recentlyResetCodes = _recentlyResetCodes.value,
                    favoriteSearches = _favoriteSearches.value,
                    customPresets = customOnly,
                    recentPresetIds = _recentPresetIds.value,
                    selectionGroups = _selectionGroups.value,
                    savedHistoryFilterOp = _savedHistoryFilterOp.value?.name
                )
            )
        }
    }
}
