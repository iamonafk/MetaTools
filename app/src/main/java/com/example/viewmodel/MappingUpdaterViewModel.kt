package com.example.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ClipboardReadResult
import com.example.data.ClipboardWriteResult
import com.example.data.MappingCompareHandoffPayload
import com.example.data.MappingIndex
import com.example.data.MappingIndexService
import com.example.data.MappingUpdaterBackupEngine
import com.example.data.MappingUpdaterCompareEngine
import com.example.data.MappingUpdaterStorage
import com.example.data.MetaToolsSharedUtils
import com.example.data.RecentFileEntry
import com.example.data.RecentOperationEntry
import com.example.data.SafeClipboardHelper
import com.example.data.StreamingJsonIo
import com.example.data.perf.PerformanceDiagnosticsManager
import com.example.data.perf.ProcessingStage
import com.example.model.DiffStatus
import com.example.model.MappingOriginKind
import com.example.model.ParsedMappingBundle
import com.example.model.SavedMappingSourceRecord
import com.example.model.SelectionFilterMode
import com.example.model.StudioBackupDocument
import com.example.model.StudioBackupFormat
import com.example.model.StudioBackupMatchReport
import com.example.model.StudioBenchmarkResult
import com.example.model.StudioChangeLogEntry
import com.example.model.StudioComparisonResult
import com.example.model.StudioConfigDraft
import com.example.model.StudioConflictItem
import com.example.model.StudioConflictResolutionAction
import com.example.model.StudioErrorState
import com.example.model.StudioExportScope
import com.example.model.StudioExportValidationReport
import com.example.model.StudioExportVerificationResult
import com.example.model.StudioHistoryEntry
import com.example.model.StudioHistoryKind
import com.example.model.StudioLiveCounts
import com.example.model.StudioMetadataOverride
import com.example.model.StudioNamedSession
import com.example.model.StudioParameterRow
import com.example.model.StudioPreviewFilter
import com.example.model.StudioPreviewFlagGroup
import com.example.model.StudioReportKind
import com.example.model.StudioSearchFilterState
import com.example.model.StudioSubFlagDiff
import com.example.model.StudioTemplateDocument
import com.example.model.StudioTypedValue
import com.example.model.StudioUndoAction
import com.example.model.StudioUndoKind
import com.example.model.StudioUniversalDiff
import com.example.model.StudioWorkflowChecklistItem
import com.example.model.StudioWorkflowStep
import com.example.model.StudioWorkspaceTab
import com.example.model.StudioWorkingOverlay
import com.example.model.ValueFilterMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okio.Buffer
import java.io.ByteArrayInputStream
import java.io.File
import java.util.Locale

data class MappingUpdaterUiState(
    val currentStep: StudioWorkflowStep = StudioWorkflowStep.MAPPING_IMPORT,
    val activeTab: StudioWorkspaceTab = StudioWorkspaceTab.OVERVIEW,
    val isWorkflowCollapsed: Boolean = false,
    val isBusy: Boolean = false,
    val busyStageLabel: String = "",
    val busyProgress: Float = 0f,
    val statusMessage: String? = null,
    val errorState: StudioErrorState? = null,

    // Sources & comparison
    val baselineMapping: ParsedMappingBundle? = null,
    val baselineIsCustom: Boolean = false,
    val previousActiveName: String? = null,
    val targetMapping: ParsedMappingBundle? = null,
    val targetSavedSourceId: String? = null,
    val savedMappings: List<SavedMappingSourceRecord> = emptyList(),
    val comparison: StudioComparisonResult? = null,

    // Backup & template
    val backup: StudioBackupDocument? = null,
    val template: StudioTemplateDocument? = null,
    val matchReport: StudioBackupMatchReport? = null,
    val overlay: StudioWorkingOverlay = StudioWorkingOverlay(),
    val liveCounts: StudioLiveCounts = StudioLiveCounts(),

    // Selection
    val selectedUniversalKeys: Set<String> = emptySet(),
    val selectedSubKeys: Set<String> = emptySet(),
    val savedSubSelectionSnapshot: Set<String>? = null,

    // Filters & paginated slices
    val universalFilter: StudioSearchFilterState = StudioSearchFilterState(),
    val filteredUniversalTotal: Int = 0,
    val visibleUniversalDiffs: List<StudioUniversalDiff> = emptyList(),
    val universalPageLimit: Int = PAGE_SIZE,

    val subFilter: StudioSearchFilterState = StudioSearchFilterState(),
    val filteredSubTotal: Int = 0,
    val visibleSubDiffs: List<StudioSubFlagDiff> = emptyList(),
    val subPageLimit: Int = PAGE_SIZE,

    val valueFilterMode: ValueFilterMode = ValueFilterMode.ALL,
    val valueQuery: String = "",
    val filteredValueTotal: Int = 0,
    val visibleValueRows: List<StudioParameterRow> = emptyList(),
    val valuePageLimit: Int = PAGE_SIZE,

    // Conflicts
    val conflictQuery: String = "",
    val showResolvedConflicts: Boolean = true,
    val visibleConflicts: List<StudioConflictItem> = emptyList(),
    val totalConflictsCount: Int = 0,

    // Preview
    val previewFilter: StudioPreviewFilter = StudioPreviewFilter.FULL_UPDATED,
    val previewQuery: String = "",
    val previewGroupsTotal: Int = 0,
    val visiblePreviewGroups: List<StudioPreviewFlagGroup> = emptyList(),
    val previewPageLimit: Int = 40,
    val expandedPreviewGroupKeys: Set<String> = emptySet(),

    // Export
    val exportFormat: StudioBackupFormat = StudioBackupFormat.IBACKUP,
    val exportScope: StudioExportScope = StudioExportScope.FULL_UPDATED_BACKUP,
    val prettyExport: Boolean = true,
    val exportFileName: String = "metatools_backup_updated.ibackup",
    val lastExportTreeUri: String? = null,
    val exportValidation: StudioExportValidationReport? = null,
    val lastVerification: StudioExportVerificationResult? = null,
    val pendingReportKind: StudioReportKind = StudioReportKind.COMPARISON_DETAILED,
    val pendingReportAsJson: Boolean = false,

    // Undo / Redo
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val undoLabel: String? = null,
    val redoLabel: String? = null,
    val undoDepth: Int = 0,
    val redoDepth: Int = 0,

    // Persistence / Discovery / Diagnostics
    val autoSaveEnabled: Boolean = true,
    val showInterruptedRecoveryBanner: Boolean = false,
    val namedSessions: List<StudioNamedSession> = emptyList(),
    val configDrafts: List<StudioConfigDraft> = emptyList(),
    val historyFilter: StudioHistoryKind? = null,
    val historyEntries: List<StudioHistoryEntry> = emptyList(),
    val changeLogEntries: List<StudioChangeLogEntry> = emptyList(),
    val recentSearches: List<String> = emptyList(),
    val favoriteSearches: List<String> = emptyList(),
    val searchSuggestions: List<String> = emptyList(),
    val workflowChecklist: List<StudioWorkflowChecklistItem> = emptyList(),
    val lastBenchmark: StudioBenchmarkResult? = null
) {
    companion object {
        const val PAGE_SIZE = 60
    }
}

class MappingUpdaterViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        private const val TOOL_ID = "mapping_comparator_backup_updater"
        private const val MAX_UNDO_DEPTH = 64
        private const val SEARCH_DEBOUNCE_MS = 200L
    }

    private val appContext = application.applicationContext
    private val _uiState = MutableStateFlow(MappingUpdaterUiState())
    val uiState: StateFlow<MappingUpdaterUiState> = _uiState.asStateFlow()

    // Full filtered lists kept outside StateFlow to prevent large Snapshot equality checks on 50k rows
    private var cachedFilteredUniversals: List<StudioUniversalDiff> = emptyList()
    private var cachedFilteredSubs: List<StudioSubFlagDiff> = emptyList()
    private var cachedFilteredValues: List<StudioParameterRow> = emptyList()
    private var cachedPreviewGroups: List<StudioPreviewFlagGroup> = emptyList()

    private val undoStack = ArrayDeque<StudioUndoAction>(MAX_UNDO_DEPTH)
    private val redoStack = ArrayDeque<StudioUndoAction>(MAX_UNDO_DEPTH)

    private var activeTaskJob: Job? = null
    private var universalFilterJob: Job? = null
    private var subFilterJob: Job? = null
    private var valueFilterJob: Job? = null
    private var previewFilterJob: Job? = null
    private var autoSaveJob: Job? = null

    init {
        loadInitialLocalState()
        loadActiveBaselineMapping()
    }

    private fun loadInitialLocalState() {
        val saved = MappingUpdaterStorage.listSavedMappings(appContext)
        val sessions = MappingUpdaterStorage.listNamedSessions(appContext)
        val drafts = MappingUpdaterStorage.listConfigDrafts(appContext)
        val history = MappingUpdaterStorage.listHistory(appContext)
        val changelog = MappingUpdaterStorage.listChangeLog(appContext)
        val recent = MappingUpdaterStorage.listRecentSearches(appContext)
        val favs = MappingUpdaterStorage.listFavoriteSearches(appContext)
        val prevActive = MappingUpdaterStorage.getPreviousActiveSnapshot(appContext)?.first
        val autoSave = MappingUpdaterStorage.isAutoSaveEnabled(appContext)
        val hasDirty = MappingUpdaterStorage.hasInterruptedSession(appContext)
        val collapsed = MappingUpdaterStorage.isWorkflowCollapsed(appContext)
        val treeUri = MappingUpdaterStorage.getLastExportTreeUri(appContext)

        _uiState.update { st ->
            st.copy(
                savedMappings = saved,
                namedSessions = sessions,
                configDrafts = drafts,
                historyEntries = history,
                changeLogEntries = changelog,
                recentSearches = recent,
                favoriteSearches = favs,
                previousActiveName = prevActive,
                autoSaveEnabled = autoSave,
                showInterruptedRecoveryBanner = hasDirty,
                isWorkflowCollapsed = collapsed,
                lastExportTreeUri = treeUri
            ).withChecklist()
        }
    }

    // -------------------------------------------------------------------------
    // Navigation & Utility
    // -------------------------------------------------------------------------

    fun selectStep(step: StudioWorkflowStep) {
        val targetTab = when (step) {
            StudioWorkflowStep.MAPPING_IMPORT,
            StudioWorkflowStep.COMPARISON,
            StudioWorkflowStep.BACKUP_IMPORT -> StudioWorkspaceTab.OVERVIEW
            StudioWorkflowStep.FLAG_SELECTION -> StudioWorkspaceTab.UNIVERSAL
            StudioWorkflowStep.VALUE_CONFIG -> StudioWorkspaceTab.VALUES
            StudioWorkflowStep.PREVIEW_REVIEW -> StudioWorkspaceTab.PREVIEW
            StudioWorkflowStep.EXPORT -> StudioWorkspaceTab.EXPORT
        }
        _uiState.update { it.copy(currentStep = step, activeTab = targetTab) }
        if (targetTab == StudioWorkspaceTab.VALUES) refreshValueRows(immediate = true)
        if (targetTab == StudioWorkspaceTab.PREVIEW) refreshPreviewGroups(immediate = true)
        if (targetTab == StudioWorkspaceTab.EXPORT) recomputeDerivedMetrics()
    }

    fun selectTab(tab: StudioWorkspaceTab) {
        val linkedStep = when (tab) {
            StudioWorkspaceTab.OVERVIEW -> if (_uiState.value.comparison != null) StudioWorkflowStep.COMPARISON else StudioWorkflowStep.MAPPING_IMPORT
            StudioWorkspaceTab.UNIVERSAL, StudioWorkspaceTab.SUBFLAGS -> StudioWorkflowStep.FLAG_SELECTION
            StudioWorkspaceTab.VALUES -> StudioWorkflowStep.VALUE_CONFIG
            StudioWorkspaceTab.CONFLICTS -> StudioWorkflowStep.COMPARISON
            StudioWorkspaceTab.PREVIEW -> StudioWorkflowStep.PREVIEW_REVIEW
            StudioWorkspaceTab.EXPORT -> StudioWorkflowStep.EXPORT
            StudioWorkspaceTab.HISTORY -> _uiState.value.currentStep
        }
        _uiState.update { it.copy(activeTab = tab, currentStep = linkedStep) }
        when (tab) {
            StudioWorkspaceTab.SUBFLAGS -> refreshSubDiffs(immediate = true)
            StudioWorkspaceTab.VALUES -> refreshValueRows(immediate = true)
            StudioWorkspaceTab.PREVIEW -> refreshPreviewGroups(immediate = true)
            StudioWorkspaceTab.CONFLICTS -> refreshConflictsList()
            StudioWorkspaceTab.EXPORT -> recomputeDerivedMetrics()
            else -> Unit
        }
    }

    fun toggleWorkflowCollapsed() {
        val next = !_uiState.value.isWorkflowCollapsed
        MappingUpdaterStorage.setWorkflowCollapsed(appContext, next)
        _uiState.update { it.copy(isWorkflowCollapsed = next) }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorState = null) }
    }

    fun cancelActiveTask() {
        activeTaskJob?.cancel()
        activeTaskJob = null
        _uiState.update {
            it.copy(
                isBusy = false,
                busyStageLabel = "",
                busyProgress = 0f,
                statusMessage = "Operation cancelled safely."
            )
        }
    }

    private fun runExclusiveTask(initialLabel: String, block: suspend () -> Unit) {
        activeTaskJob?.cancel()
        activeTaskJob = viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyStageLabel = initialLabel, busyProgress = 0.05f, errorState = null) }
            try {
                block()
            } catch (_: CancellationException) {
                // Handled gracefully
            } catch (t: Throwable) {
                PerformanceDiagnosticsManager.recordFailure(TOOL_ID, ProcessingStage.FAILED, t)
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        busyStageLabel = "",
                        busyProgress = 0f,
                        errorState = StudioErrorState(
                            title = "Operation Failed",
                            detail = t.message ?: t.javaClass.simpleName,
                            recoveryHint = "Check the selected file format and try again. Your loaded backup remains untouched."
                        )
                    )
                }
            } finally {
                _uiState.update { it.copy(isBusy = false, busyStageLabel = "", busyProgress = 0f) }
            }
        }
    }

    private fun reportProgress(progress: Float, label: String) {
        _uiState.update { it.copy(busyProgress = progress.coerceIn(0f, 1f), busyStageLabel = label) }
    }

    // -------------------------------------------------------------------------
    // Baseline & Target Mapping Import + Auto-Compare (Categories 1 & 2)
    // -------------------------------------------------------------------------

    fun loadActiveBaselineMapping(forceCustom: Boolean? = null) {
        runExclusiveTask("Loading active baseline mapping…") {
            val previous = _uiState.value.baselineMapping
            val bundle = withContext(Dispatchers.IO) {
                val index = when (forceCustom) {
                    null -> MappingIndexService.getOrLoadActiveIndex(appContext)
                    true -> MappingIndexService.getOrLoadIndex(appContext, useCustom = true)
                    false -> MappingIndexService.getOrLoadIndex(appContext, useCustom = false)
                }
                if (previous != null && previous.sha256 != index.fingerprint) {
                    MappingUpdaterStorage.savePreviousActiveSnapshot(appContext, previous)
                }
                MappingUpdaterCompareEngine.bundleFromMappingIndex(index)
            }
            val prevName = MappingUpdaterStorage.getPreviousActiveSnapshot(appContext)?.first
            _uiState.update {
                it.copy(
                    baselineMapping = bundle,
                    baselineIsCustom = bundle.originKind == MappingOriginKind.ACTIVE_CUSTOM,
                    previousActiveName = prevName,
                    statusMessage = "Active baseline ready: ${bundle.displayName} (${bundle.totalUniversalFlags} flags)"
                ).withChecklist()
            }
            if (_uiState.value.targetMapping != null) {
                executeComparisonInternal(bundle, _uiState.value.targetMapping!!)
            } else if (_uiState.value.backup != null) {
                reanalyzeBackupInternal()
            }
        }
    }

    /**
     * Imports a user-selected JSON mapping strictly as the local Active Baseline Mapping
     * inside Comparator & Backup Updater without modifying the global MetaTools mapping.
     */
    fun importCustomBaselineFromUri(uri: Uri) {
        runExclusiveTask("Importing custom baseline mapping…") {
            val desc = withContext(Dispatchers.IO) {
                StreamingJsonIo.querySafFileDescriptor(appContext, uri, "custom_baseline.json")
            }
            val parsed = withContext(Dispatchers.IO) {
                val isZip = desc.displayName.endsWith(".zip", ignoreCase = true) || peekIsZip(uri)
                appContext.contentResolver.openInputStream(uri)?.use { rawStream ->
                    if (isZip) {
                        MappingUpdaterCompareEngine.parseMappingZipStream(
                            inputStream = rawStream,
                            archiveName = desc.displayName,
                            checkCancelled = { coroutineContext.ensureActive() },
                            onProgress = ::reportProgress
                        )
                    } else {
                        MappingUpdaterCompareEngine.parseMappingStream(
                            inputStream = rawStream,
                            displayName = desc.displayName,
                            originKind = MappingOriginKind.SAF_DOCUMENT,
                            expectedBytes = desc.byteSize,
                            checkCancelled = { coroutineContext.ensureActive() },
                            onProgress = ::reportProgress
                        )
                    }
                } ?: throw IllegalStateException("Cannot open the selected document stream.")
            }
            if (!parsed.validation.isValid || parsed.flags.isEmpty()) {
                _uiState.update {
                    it.copy(
                        errorState = StudioErrorState(
                            title = "Custom Baseline Invalid",
                            detail = parsed.validation.errorSummary ?: "Selected file did not contain valid mapping entries.",
                            recoveryHint = "Choose a valid MetaConfig JSON mapping file. Your previous baseline was preserved."
                        )
                    )
                }
                return@runExclusiveTask
            }
            _uiState.value.baselineMapping?.let { prev ->
                withContext(Dispatchers.IO) {
                    MappingUpdaterStorage.savePreviousActiveSnapshot(appContext, prev)
                }
            }
            _uiState.update {
                it.copy(
                    baselineMapping = parsed,
                    baselineIsCustom = true,
                    previousActiveName = _uiState.value.baselineMapping?.displayName ?: it.previousActiveName,
                    statusMessage = "Custom baseline loaded: ${parsed.displayName} (${parsed.totalUniversalFlags} flags)"
                ).withChecklist()
            }
            val currentTarget = _uiState.value.targetMapping
            if (currentTarget != null) {
                executeComparisonInternal(parsed, currentTarget)
            } else if (_uiState.value.backup != null) {
                reanalyzeBackupInternal()
            }
        }
    }

    fun restorePreviousActiveBaseline() {
        runExclusiveTask("Restoring previous active snapshot…") {
            val snap = MappingUpdaterStorage.getPreviousActiveSnapshot(appContext)
            if (snap == null) {
                _uiState.update { it.copy(statusMessage = "No previous active mapping snapshot stored yet.") }
                return@runExclusiveTask
            }
            val (name, file) = snap
            val parsed = withContext(Dispatchers.IO) {
                file.inputStream().buffered(65536).use { stream ->
                    MappingUpdaterCompareEngine.parseMappingStream(
                        inputStream = stream,
                        displayName = name,
                        originKind = MappingOriginKind.PREVIOUS_ACTIVE,
                        expectedBytes = file.length(),
                        checkCancelled = { coroutineContext.ensureActive() },
                        onProgress = ::reportProgress
                    )
                }
            }
            if (!parsed.validation.isValid) {
                _uiState.update {
                    it.copy(
                        errorState = StudioErrorState(
                            title = "Snapshot Invalid",
                            detail = parsed.validation.errorSummary ?: "Unable to parse snapshot.",
                            recoveryHint = "Switch back to Built-In or Active Custom baseline."
                        )
                    )
                }
                return@runExclusiveTask
            }
            _uiState.update { it.copy(baselineMapping = parsed, statusMessage = "Baseline restored: $name").withChecklist() }
            _uiState.value.targetMapping?.let { executeComparisonInternal(parsed, it) }
        }
    }

    fun swapBaselineAndTarget() {
        val base = _uiState.value.baselineMapping
        val target = _uiState.value.targetMapping
        if (base == null || target == null) {
            _uiState.update { it.copy(statusMessage = "Import a new mapping before swapping baseline and target.") }
            return
        }
        runExclusiveTask("Swapping mappings and re-comparing…") {
            _uiState.update {
                it.copy(baselineMapping = target, targetMapping = base, statusMessage = "Swapped baseline and target mappings.")
            }
            executeComparisonInternal(target, base)
        }
    }

    fun importNewMappingFromUri(uri: Uri) {
        runExclusiveTask("Importing new mapping file…") {
            val desc = withContext(Dispatchers.IO) { StreamingJsonIo.querySafFileDescriptor(appContext, uri, "mapping.json") }
            val startNs = System.nanoTime()
            val parsed = withContext(Dispatchers.IO) {
                val isZip = desc.displayName.endsWith(".zip", ignoreCase = true) || peekIsZip(uri)
                appContext.contentResolver.openInputStream(uri)?.use { rawStream ->
                    if (isZip) {
                        MappingUpdaterCompareEngine.parseMappingZipStream(
                            inputStream = rawStream,
                            archiveName = desc.displayName,
                            checkCancelled = { coroutineContext.ensureActive() },
                            onProgress = ::reportProgress
                        )
                    } else {
                        MappingUpdaterCompareEngine.parseMappingStream(
                            inputStream = rawStream,
                            displayName = desc.displayName,
                            originKind = MappingOriginKind.SAF_DOCUMENT,
                            expectedBytes = desc.byteSize,
                            checkCancelled = { coroutineContext.ensureActive() },
                            onProgress = ::reportProgress
                        )
                    }
                } ?: throw IllegalStateException("Cannot open the selected document stream.")
            }
            val ms = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(0L)
            PerformanceDiagnosticsManager.recordTiming(TOOL_ID, ProcessingStage.PARSING_JSON, ms, itemCount = parsed.totalUniversalFlags, byteSize = parsed.byteSize)
            handleImportedTargetMapping(parsed, uri.toString())
        }
    }

    fun importMultipleMappingsFromUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        if (uris.size == 1) {
            importNewMappingFromUri(uris.first())
            return
        }
        runExclusiveTask("Merging ${uris.size} mapping files…") {
            val bundles = ArrayList<ParsedMappingBundle>(uris.size)
            withContext(Dispatchers.IO) {
                uris.forEachIndexed { idx, uri ->
                    coroutineContext.ensureActive()
                    val desc = StreamingJsonIo.querySafFileDescriptor(appContext, uri, "mapping_${idx + 1}.json")
                    reportProgress(idx.toFloat() / uris.size, "Reading ${desc.displayName} (${idx + 1}/${uris.size})…")
                    appContext.contentResolver.openInputStream(uri)?.use { stream ->
                        val isZip = desc.displayName.endsWith(".zip", ignoreCase = true) || peekIsZip(uri)
                        val b = if (isZip) {
                            MappingUpdaterCompareEngine.parseMappingZipStream(stream, desc.displayName, { coroutineContext.ensureActive() })
                        } else {
                            MappingUpdaterCompareEngine.parseMappingStream(stream, desc.displayName, MappingOriginKind.MULTI_DOCUMENT, desc.byteSize, { coroutineContext.ensureActive() })
                        }
                        if (b.validation.isValid && b.flags.isNotEmpty()) bundles.add(b)
                    }
                }
            }
            if (bundles.isEmpty()) {
                _uiState.update {
                    it.copy(
                        errorState = StudioErrorState(
                            title = "No Valid Mappings Found",
                            detail = "None of the ${uris.size} selected files contained valid mapping entries.",
                            recoveryHint = "Select colon-delimited JSON arrays, wrapped mapping JSON files, TXT lists, or ZIP archives."
                        )
                    )
                }
                return@runExclusiveTask
            }
            val merged = withContext(Dispatchers.Default) {
                MappingUpdaterCompareEngine.mergeParsedMappings(bundles)
            }
            handleImportedTargetMapping(merged, null)
        }
    }

    fun importNewMappingFromClipboard() {
        runExclusiveTask("Reading mapping from clipboard…") {
            val res = withContext(Dispatchers.Main) { SafeClipboardHelper.readClipboardText(appContext) }
            when (res) {
                is ClipboardReadResult.Success -> importNewMappingTextInternal(res.text, "clipboard_mapping.json", MappingOriginKind.CLIPBOARD)
                ClipboardReadResult.Empty -> _uiState.update { it.copy(statusMessage = "Clipboard is empty.") }
                is ClipboardReadResult.NonText -> _uiState.update { it.copy(statusMessage = "Clipboard does not contain text or JSON.") }
                is ClipboardReadResult.TooLarge -> _uiState.update { it.copy(statusMessage = res.message) }
                is ClipboardReadResult.Error -> _uiState.update { it.copy(statusMessage = res.message) }
            }
        }
    }

    fun importNewMappingFromText(rawText: String, label: String = "pasted_mapping.json") {
        if (rawText.isBlank()) {
            _uiState.update { it.copy(statusMessage = "Paste or type mapping content first.") }
            return
        }
        runExclusiveTask("Parsing pasted mapping…") {
            importNewMappingTextInternal(rawText, label.trim().ifEmpty { "pasted_mapping.json" }, MappingOriginKind.TEXT_INPUT)
        }
    }

    private suspend fun importNewMappingTextInternal(rawText: String, label: String, origin: MappingOriginKind) {
        val parsed = withContext(Dispatchers.Default) {
            MappingUpdaterCompareEngine.parseMappingText(
                rawText = rawText,
                displayName = label,
                originKind = origin,
                checkCancelled = { coroutineContext.ensureActive() },
                onProgress = ::reportProgress
            )
        }
        handleImportedTargetMapping(parsed, null)
    }

    fun loadSavedMappingAsTarget(record: SavedMappingSourceRecord) {
        runExclusiveTask("Loading saved source ${record.displayName}…") {
            val file = MappingUpdaterStorage.getSavedMappingFile(appContext, record)
            if (file == null) {
                _uiState.update { it.copy(statusMessage = "Saved mapping file no longer exists.") }
                return@runExclusiveTask
            }
            val parsed = withContext(Dispatchers.IO) {
                file.inputStream().buffered(65536).use { stream ->
                    MappingUpdaterCompareEngine.parseMappingStream(
                        inputStream = stream,
                        displayName = record.displayName,
                        originKind = MappingOriginKind.SAVED_LIBRARY,
                        expectedBytes = file.length(),
                        checkCancelled = { coroutineContext.ensureActive() },
                        onProgress = ::reportProgress
                    )
                }
            }
            handleImportedTargetMapping(parsed, record.uriString, existingRecordId = record.id)
        }
    }

    fun loadSavedMappingAsBaseline(record: SavedMappingSourceRecord) {
        runExclusiveTask("Setting baseline to ${record.displayName}…") {
            val file = MappingUpdaterStorage.getSavedMappingFile(appContext, record) ?: return@runExclusiveTask
            val previous = _uiState.value.baselineMapping
            val parsed = withContext(Dispatchers.IO) {
                if (previous != null) MappingUpdaterStorage.savePreviousActiveSnapshot(appContext, previous)
                file.inputStream().buffered(65536).use {
                    MappingUpdaterCompareEngine.parseMappingStream(it, record.displayName, MappingOriginKind.SAVED_LIBRARY, file.length(), { coroutineContext.ensureActive() })
                }
            }
            if (parsed.validation.isValid) {
                _uiState.update {
                    it.copy(
                        baselineMapping = parsed,
                        previousActiveName = previous?.displayName ?: it.previousActiveName,
                        statusMessage = "Baseline switched to ${record.displayName}"
                    ).withChecklist()
                }
                _uiState.value.targetMapping?.let { executeComparisonInternal(parsed, it) }
            }
        }
    }

    fun toggleSavedMappingFavorite(id: String) {
        val list = MappingUpdaterStorage.toggleSavedMappingFavorite(appContext, id)
        _uiState.update { it.copy(savedMappings = list) }
    }

    fun renameSavedMapping(id: String, newName: String) {
        val list = MappingUpdaterStorage.renameSavedMapping(appContext, id, newName)
        _uiState.update { it.copy(savedMappings = list, statusMessage = "Renamed saved mapping source.") }
    }

    fun deleteSavedMapping(id: String) {
        val list = MappingUpdaterStorage.deleteSavedMapping(appContext, id)
        _uiState.update { it.copy(savedMappings = list, statusMessage = "Removed saved mapping source.") }
    }

    private suspend fun handleImportedTargetMapping(
        parsed: ParsedMappingBundle,
        uriString: String?,
        existingRecordId: String? = null
    ) {
        if (!parsed.validation.isValid) {
            MappingUpdaterStorage.appendHistory(appContext, StudioHistoryKind.MAPPING_IMPORT, parsed.displayName, parsed.validation.errorSummary ?: "Invalid mapping", success = false)
            _uiState.update {
                it.copy(
                    historyEntries = MappingUpdaterStorage.listHistory(appContext),
                    errorState = StudioErrorState(
                        title = "Invalid Mapping File",
                        detail = parsed.validation.errorSummary ?: "The file could not be parsed as an Instagram MetaConfig mapping.",
                        line = parsed.validation.lineError,
                        column = parsed.validation.columnError,
                        recoveryHint = "Verify JSON syntax or use a colon-separated mapping export."
                    )
                )
            }
            return
        }

        val (savedId, wasDup) = withContext(Dispatchers.IO) {
            if (existingRecordId != null) {
                existingRecordId to false
            } else {
                val (rec, dup) = MappingUpdaterStorage.saveMappingBundle(appContext, parsed, uriString)
                rec.id to dup
            }
        }
        MetaToolsSharedUtils.recordRecentFile(
            appContext,
            RecentFileEntry(TOOL_ID, parsed.displayName, uriString, "${parsed.totalUniversalFlags} flags / ${parsed.totalSubFlags} subs")
        )
        val hist = MappingUpdaterStorage.appendHistory(
            appContext,
            StudioHistoryKind.MAPPING_IMPORT,
            parsed.displayName,
            "${parsed.totalUniversalFlags} universal • ${parsed.totalSubFlags} subs • ${parsed.formatKind.label}" + if (wasDup) " (deduplicated)" else ""
        )
        val savedList = MappingUpdaterStorage.listSavedMappings(appContext)
        _uiState.update {
            it.copy(
                targetMapping = parsed,
                targetSavedSourceId = savedId,
                savedMappings = savedList,
                historyEntries = hist,
                currentStep = StudioWorkflowStep.COMPARISON
            ).withChecklist()
        }

        // Ensure baseline is present, then auto-compare immediately!
        val baseline = _uiState.value.baselineMapping ?: withContext(Dispatchers.IO) {
            MappingUpdaterCompareEngine.bundleFromMappingIndex(MappingIndexService.getOrLoadActiveIndex(appContext))
        }.also { b -> _uiState.update { it.copy(baselineMapping = b) } }

        executeComparisonInternal(baseline, parsed, dedupNotice = wasDup)
    }

    fun loadComparedMappingsFromHandoff(payload: MappingCompareHandoffPayload) {
        if (payload.oldFlags.isEmpty() || payload.newFlags.isEmpty()) return
        runExclusiveTask("Loading comparison into Backup Updater…") {
            val (oldBundle, newBundle) = withContext(Dispatchers.Default) {
                val oldIdx = MappingIndex.build(
                    flags = payload.oldFlags,
                    sourceName = payload.oldSourceName,
                    isCustom = true,
                    fingerprint = "handoff_old_${payload.createdAt}",
                    byteSize = 0L
                )
                val newIdx = MappingIndex.build(
                    flags = payload.newFlags,
                    sourceName = payload.newSourceName,
                    isCustom = false,
                    fingerprint = "handoff_new_${payload.createdAt}",
                    byteSize = 0L
                )
                val ob = MappingUpdaterCompareEngine.bundleFromMappingIndex(oldIdx, MappingOriginKind.ACTIVE_CUSTOM)
                val nb = MappingUpdaterCompareEngine.bundleFromMappingIndex(newIdx, MappingOriginKind.SAF_DOCUMENT)
                ob to nb
            }
            _uiState.update {
                it.copy(
                    baselineMapping = oldBundle,
                    targetMapping = newBundle,
                    currentStep = StudioWorkflowStep.COMPARISON,
                    statusMessage = "Loaded ${payload.oldSourceName} → ${payload.newSourceName} into Backup Updater."
                ).withChecklist()
            }
            executeComparisonInternal(oldBundle, newBundle)
        }
    }

    fun rerunComparison() {
        val base = _uiState.value.baselineMapping
        val target = _uiState.value.targetMapping
        if (base == null || target == null) {
            _uiState.update { it.copy(statusMessage = "Load both active baseline and new mapping to compare.") }
            return
        }
        runExclusiveTask("Re-comparing mappings…") {
            executeComparisonInternal(base, target)
        }
    }

    private suspend fun executeComparisonInternal(
        baseline: ParsedMappingBundle,
        target: ParsedMappingBundle,
        dedupNotice: Boolean = false
    ) {
        val result = withContext(Dispatchers.Default) {
            MappingUpdaterCompareEngine.compareMappings(
                baseline = baseline,
                target = target,
                checkCancelled = { coroutineContext.ensureActive() },
                onProgress = ::reportProgress
            )
        }
        PerformanceDiagnosticsManager.recordTiming(TOOL_ID, ProcessingStage.COMPARING_FILES, result.summary.durationMs, itemCount = result.universalDiffs.size, byteSize = target.byteSize)
        val s = result.summary
        val hist = MappingUpdaterStorage.appendHistory(
            appContext,
            StudioHistoryKind.COMPARISON,
            "${baseline.displayName} → ${target.displayName}",
            "+${s.newUniversalCount} new flags, +${s.newSubFlagCount} new subs, ${s.updatedUniversalCount} updated, -${s.removedUniversalCount} removed (${s.durationMs} ms)"
        )
        MetaToolsSharedUtils.recordOperation(
            appContext,
            RecentOperationEntry(TOOL_ID, "Mapping Comparison", "+${s.newUniversalCount} new universal, +${s.newSubFlagCount} new sub-flags")
        )
        val defaultFilter = StudioSearchFilterState(statusFilters = setOf(DiffStatus.NEW))
        _uiState.update { st ->
            st.copy(
                comparison = result,
                selectedUniversalKeys = emptySet(),
                selectedSubKeys = emptySet(),
                universalFilter = defaultFilter,
                subFilter = defaultFilter,
                universalPageLimit = MappingUpdaterUiState.PAGE_SIZE,
                subPageLimit = MappingUpdaterUiState.PAGE_SIZE,
                historyEntries = hist,
                currentStep = if (st.backup == null) StudioWorkflowStep.BACKUP_IMPORT else StudioWorkflowStep.FLAG_SELECTION,
                statusMessage = buildString {
                    append("Compared in ${s.durationMs} ms: +${s.newUniversalCount} new flags, +${s.newSubFlagCount} new subs, ${s.updatedUniversalCount} updated.")
                    if (dedupNotice) append(" (Reused saved copy via SHA-256)")
                }
            ).withChecklist()
        }
        if (_uiState.value.backup != null) {
            reanalyzeBackupInternal()
        }
        refreshUniversalDiffs(immediate = true)
        refreshSubDiffs(immediate = true)
        refreshConflictsList()
        recomputeDerivedMetrics()
        scheduleAutoSave()
    }

    // -------------------------------------------------------------------------
    // Backup & Template Import + Analysis (Categories 5 & 6)
    // -------------------------------------------------------------------------

    fun importBackupFromUri(uri: Uri) {
        runExclusiveTask("Importing backup safely (working copy)…") {
            val desc = withContext(Dispatchers.IO) { StreamingJsonIo.querySafFileDescriptor(appContext, uri, "backup.ibackup") }
            val internalCopy = withContext(Dispatchers.IO) {
                appContext.contentResolver.openInputStream(uri)?.use { stream ->
                    MappingUpdaterStorage.copyBackupStreamToPrivateCopy(appContext, stream)
                } ?: throw IllegalStateException("Unable to open backup file stream.")
            }
            val file = MappingUpdaterStorage.getBackupPrivateFile(appContext, internalCopy)
                ?: throw IllegalStateException("Failed to create private working copy.")
            val doc = withContext(Dispatchers.IO) {
                file.inputStream().buffered(65536).use { stream ->
                    MappingUpdaterBackupEngine.parseBackupStream(
                        inputStream = stream,
                        fileName = desc.displayName,
                        expectedBytes = file.length(),
                        internalCopyFileName = internalCopy,
                        uriString = uri.toString(),
                        checkCancelled = { coroutineContext.ensureActive() },
                        onProgress = ::reportProgress
                    )
                }
            }
            handleImportedBackup(doc, uri.toString())
        }
    }

    fun importBackupFromClipboard() {
        runExclusiveTask("Reading backup JSON from clipboard…") {
            val res = withContext(Dispatchers.Main) { SafeClipboardHelper.readClipboardText(appContext) }
            when (res) {
                is ClipboardReadResult.Success -> importBackupTextInternal(res.text, "clipboard_backup.json")
                ClipboardReadResult.Empty -> _uiState.update { it.copy(statusMessage = "Clipboard is empty.") }
                is ClipboardReadResult.NonText -> _uiState.update { it.copy(statusMessage = "Clipboard contains non-text data.") }
                is ClipboardReadResult.TooLarge -> _uiState.update { it.copy(statusMessage = res.message) }
                is ClipboardReadResult.Error -> _uiState.update { it.copy(statusMessage = res.message) }
            }
        }
    }

    fun importBackupFromText(rawText: String, fileName: String = "pasted_backup.json") {
        if (rawText.isBlank()) {
            _uiState.update { it.copy(statusMessage = "Paste backup JSON first.") }
            return
        }
        runExclusiveTask("Parsing pasted backup JSON…") {
            importBackupTextInternal(rawText, fileName.trim().ifEmpty { "pasted_backup.json" })
        }
    }

    private suspend fun importBackupTextInternal(rawText: String, fileName: String) {
        val internalCopy = withContext(Dispatchers.IO) { MappingUpdaterStorage.copyBackupTextToPrivateCopy(appContext, rawText) }
        val doc = withContext(Dispatchers.Default) {
            MappingUpdaterBackupEngine.parseBackupText(
                rawText = rawText,
                fileName = fileName,
                internalCopyFileName = internalCopy,
                checkCancelled = { coroutineContext.ensureActive() },
                onProgress = ::reportProgress
            )
        }
        handleImportedBackup(doc, null)
    }

    private suspend fun handleImportedBackup(doc: StudioBackupDocument, uriString: String?) {
        if (!doc.validation.isValid) {
            MappingUpdaterStorage.appendHistory(appContext, StudioHistoryKind.BACKUP_IMPORT, doc.fileName, doc.validation.errorSummary ?: "Invalid JSON", success = false)
            _uiState.update {
                it.copy(
                    historyEntries = MappingUpdaterStorage.listHistory(appContext),
                    errorState = StudioErrorState(
                        title = "Invalid Backup File",
                        detail = doc.validation.errorSummary ?: "Backup JSON is malformed.",
                        line = doc.validation.lineError,
                        column = doc.validation.columnError,
                        recoveryHint = "Check the line/column reported above. Ensure the root element is a valid JSON object."
                    )
                )
            }
            return
        }
        PerformanceDiagnosticsManager.recordTiming(TOOL_ID, ProcessingStage.PARSING_JSON, doc.parseDurationMs, itemCount = doc.validation.universalFlagCount, byteSize = doc.validation.byteSize)
        MetaToolsSharedUtils.recordRecentFile(
            appContext,
            RecentFileEntry(TOOL_ID, doc.fileName, uriString, "${doc.validation.universalFlagCount} flags (${doc.detectedFormat.label})")
        )
        val hist = MappingUpdaterStorage.appendHistory(
            appContext,
            StudioHistoryKind.BACKUP_IMPORT,
            doc.fileName,
            "${doc.validation.universalFlagCount} flags • ${doc.validation.subFlagCount} subs • ${doc.detectedFormat.label}" +
                if (doc.validation.hasQeOverrides) " • _qe_overrides_" else ""
        )
        val suggested = MappingUpdaterBackupEngine.suggestExportFileName(doc, doc.detectedFormat, StudioExportScope.FULL_UPDATED_BACKUP)
        val initialMetaOverride = StudioMetadataOverride(
            name = doc.metadata.name,
            author = doc.metadata.author,
            version = doc.metadata.version,
            releaseDate = doc.metadata.releaseDate,
            changelog = doc.metadata.changelog,
            backupId = doc.metadata.backupId,
            releaseId = doc.metadata.releaseId,
            useOverride = false
        )
        undoStack.clear()
        redoStack.clear()
        _uiState.update { st ->
            st.copy(
                backup = doc,
                overlay = StudioWorkingOverlay(metadataOverride = initialMetaOverride),
                exportFormat = doc.detectedFormat,
                exportFileName = suggested,
                lastVerification = null,
                historyEntries = hist,
                currentStep = if (st.comparison != null) StudioWorkflowStep.FLAG_SELECTION else StudioWorkflowStep.MAPPING_IMPORT,
                statusMessage = "Loaded immutable copy of ${doc.fileName}: ${doc.validation.universalFlagCount} flags, ${doc.validation.subFlagCount} subs."
            ).withUndoMeta(undoStack, redoStack).withChecklist()
        }
        reanalyzeBackupInternal()
        refreshUniversalDiffs(immediate = true)
        refreshSubDiffs(immediate = true)
        refreshValueRows(immediate = true)
        refreshPreviewGroups(immediate = true)
        scheduleAutoSave()
    }

    fun importTemplateFromUri(uri: Uri) {
        runExclusiveTask("Importing compatible template…") {
            val desc = withContext(Dispatchers.IO) { StreamingJsonIo.querySafFileDescriptor(appContext, uri, "template.json") }
            val tmpl = withContext(Dispatchers.IO) {
                appContext.contentResolver.openInputStream(uri)?.use { stream ->
                    MappingUpdaterBackupEngine.parseTemplateStream(stream, desc.displayName)
                }
            }
            if (tmpl == null) {
                _uiState.update { it.copy(statusMessage = "Selected file is not a valid compatible template JSON.") }
                return@runExclusiveTask
            }
            _uiState.update {
                it.copy(
                    template = tmpl,
                    statusMessage = "Template loaded: ${tmpl.fileName} (${tmpl.defaultValuesByCodePair.size} documented defaults)."
                )
            }
            recomputeDerivedMetrics()
        }
    }

    fun clearTemplate() {
        _uiState.update { it.copy(template = null, statusMessage = "Cleared compatible template.") }
        recomputeDerivedMetrics()
    }

    fun applyTemplateDefaultsToUnconfigured() {
        val tmpl = _uiState.value.template ?: return
        val prev = _uiState.value.overlay
        val (next, count) = MappingUpdaterBackupEngine.applyTemplateDefaultsToUnconfigured(prev, tmpl)
        if (count == 0) {
            _uiState.update { it.copy(statusMessage = "No unconfigured entries matched keys in template ${tmpl.fileName}.") }
            return
        }
        commitOverlayChange(StudioUndoKind.VALUE_EDIT, "Applied $count template default(s)", next)
        _uiState.update { it.copy(statusMessage = "Filled $count unconfigured entry value(s) from template.") }
    }

    fun restoreOriginalBackup() {
        val bkp = _uiState.value.backup ?: return
        val prev = _uiState.value.overlay
        if (!prev.hasChanges) {
            _uiState.update { it.copy(statusMessage = "Backup working copy already matches the original file.") }
            return
        }
        val cleanMeta = StudioMetadataOverride(
            name = bkp.metadata.name,
            author = bkp.metadata.author,
            version = bkp.metadata.version,
            releaseDate = bkp.metadata.releaseDate,
            changelog = bkp.metadata.changelog,
            backupId = bkp.metadata.backupId,
            releaseId = bkp.metadata.releaseId,
            useOverride = false
        )
        commitOverlayChange(StudioUndoKind.RESTORE_BACKUP, "Restored original backup", StudioWorkingOverlay(metadataOverride = cleanMeta))
        appendChangeLog("Backup", "Restored working copy of ${bkp.fileName} to original imported state")
        _uiState.update { it.copy(statusMessage = "Restored working copy to original backup state (Undo available).") }
    }

    private suspend fun reanalyzeBackupInternal() {
        val st = _uiState.value
        val bkp = st.backup ?: return
        val report = withContext(Dispatchers.Default) {
            MappingUpdaterBackupEngine.analyzeBackupAgainstMappings(
                backup = bkp,
                baseline = st.baselineMapping,
                target = st.targetMapping,
                comparison = st.comparison,
                checkCancelled = { coroutineContext.ensureActive() },
                onProgress = ::reportProgress
            )
        }
        _uiState.update { it.copy(matchReport = report).withChecklist() }
        refreshConflictsList()
        recomputeDerivedMetrics()
    }

    // -------------------------------------------------------------------------
    // Selection & Staging Controls (Categories 3, 4, 7)
    // -------------------------------------------------------------------------

    private fun commitSelectionChange(label: String, nextU: Set<String>, nextS: Set<String>) {
        val st = _uiState.value
        if (nextU == st.selectedUniversalKeys && nextS == st.selectedSubKeys) return
        pushUndo(
            StudioUndoAction(
                kind = StudioUndoKind.SELECTION,
                description = label,
                prevSelectedUniversalKeys = st.selectedUniversalKeys,
                nextSelectedUniversalKeys = nextU,
                prevSelectedSubKeys = st.selectedSubKeys,
                nextSelectedSubKeys = nextS
            )
        )
        _uiState.update {
            it.copy(selectedUniversalKeys = nextU, selectedSubKeys = nextS)
                .withUndoMeta(undoStack, redoStack)
                .withChecklist()
        }
        if (st.universalFilter.selectionFilter != SelectionFilterMode.ALL) refreshUniversalDiffs(immediate = true)
        if (st.subFilter.selectionFilter != SelectionFilterMode.ALL) refreshSubDiffs(immediate = true)
        recomputeDerivedMetrics()
        scheduleAutoSave()
    }

    fun toggleUniversalSelection(key: String) {
        val st = _uiState.value
        val nextU = LinkedHashSet(st.selectedUniversalKeys)
        if (!nextU.add(key)) nextU.remove(key)
        commitSelectionChange("Toggle universal flag", nextU, st.selectedSubKeys)
    }

    fun toggleSubSelection(sub: StudioSubFlagDiff) {
        val st = _uiState.value
        val nextS = LinkedHashSet(st.selectedSubKeys)
        if (!nextS.add(sub.key)) nextS.remove(sub.key)
        commitSelectionChange("Toggle sub-flag ${sub.code}", st.selectedUniversalKeys, nextS)
    }

    fun selectSubFlagsOfParent(diff: StudioUniversalDiff, select: Boolean, onlyNew: Boolean = false) {
        val st = _uiState.value
        val nextS = LinkedHashSet(st.selectedSubKeys)
        for (sf in diff.subFlags) {
            if (sf.status == DiffStatus.REMOVED) continue
            if (onlyNew && sf.status != DiffStatus.NEW) continue
            if (select) nextS.add(sf.key) else nextS.remove(sf.key)
        }
        val label = if (select) "Select subs of ${diff.code}" else "Deselect subs of ${diff.code}"
        commitSelectionChange(label, st.selectedUniversalKeys, nextS)
    }

    fun selectAllNewUniversal() {
        val cmp = _uiState.value.comparison ?: return
        val nextU = LinkedHashSet(_uiState.value.selectedUniversalKeys).apply { addAll(cmp.allNewUniversalKeys) }
        commitSelectionChange("Select all new universal flags", nextU, _uiState.value.selectedSubKeys)
    }

    fun selectAllVisibleUniversal() {
        val nextU = LinkedHashSet(_uiState.value.selectedUniversalKeys)
        for (d in cachedFilteredUniversals) {
            if (d.status != DiffStatus.REMOVED) nextU.add(d.key)
        }
        commitSelectionChange("Select visible universal flags", nextU, _uiState.value.selectedSubKeys)
    }

    fun deselectAllUniversal() {
        commitSelectionChange("Deselect all universal flags", emptySet(), _uiState.value.selectedSubKeys)
    }

    fun invertVisibleUniversalSelection() {
        val nextU = LinkedHashSet(_uiState.value.selectedUniversalKeys)
        for (d in cachedFilteredUniversals) {
            if (d.status == DiffStatus.REMOVED) continue
            if (!nextU.add(d.key)) nextU.remove(d.key)
        }
        commitSelectionChange("Invert visible selection", nextU, _uiState.value.selectedSubKeys)
    }

    fun selectUniversalByCategory(category: String, select: Boolean) {
        val cmp = _uiState.value.comparison ?: return
        val nextU = LinkedHashSet(_uiState.value.selectedUniversalKeys)
        val nextS = LinkedHashSet(_uiState.value.selectedSubKeys)
        for (d in cmp.universalDiffs) {
            if (d.category != category || d.status == DiffStatus.REMOVED) continue
            if (select) nextU.add(d.key) else {
                nextU.remove(d.key)
                d.subFlags.forEach { nextS.remove(it.key) }
            }
        }
        commitSelectionChange(if (select) "Select category $category" else "Deselect category $category", nextU, nextS)
    }

    fun selectUniversalByCodeRange(startCode: Long, endCode: Long) {
        val cmp = _uiState.value.comparison ?: return
        val hits = MappingUpdaterCompareEngine.selectUniversalKeysByCodeRange(cmp.universalDiffs, startCode, endCode)
        val nextU = LinkedHashSet(_uiState.value.selectedUniversalKeys).apply { addAll(hits) }
        commitSelectionChange("Select range $startCode..$endCode (${hits.size})", nextU, _uiState.value.selectedSubKeys)
        _uiState.update { it.copy(statusMessage = "Selected ${hits.size} universal flag(s) in range $startCode–$endCode.") }
    }

    fun selectAllNewSubFlags() {
        val cmp = _uiState.value.comparison ?: return
        val nextS = LinkedHashSet(_uiState.value.selectedSubKeys).apply { addAll(cmp.allNewSubKeys) }
        commitSelectionChange("Select all new sub-flags", _uiState.value.selectedUniversalKeys, nextS)
    }

    fun selectAllVisibleSubFlags() {
        val nextS = LinkedHashSet(_uiState.value.selectedSubKeys)
        for (sf in cachedFilteredSubs) {
            if (sf.status != DiffStatus.REMOVED) nextS.add(sf.key)
        }
        commitSelectionChange("Select visible sub-flags", _uiState.value.selectedUniversalKeys, nextS)
    }

    fun deselectAllSubFlags() {
        commitSelectionChange("Deselect all sub-flags", _uiState.value.selectedUniversalKeys, emptySet())
    }

    fun invertVisibleSubSelection() {
        val nextS = LinkedHashSet(_uiState.value.selectedSubKeys)
        for (sf in cachedFilteredSubs) {
            if (sf.status == DiffStatus.REMOVED) continue
            if (!nextS.add(sf.key)) nextS.remove(sf.key)
        }
        commitSelectionChange("Invert visible sub-flag selection", _uiState.value.selectedUniversalKeys, nextS)
    }

    fun resetAllSelections() {
        commitSelectionChange("Reset all selections", emptySet(), emptySet())
    }

    fun saveSubSelectionSnapshot() {
        val cur = _uiState.value.selectedSubKeys
        _uiState.update {
            it.copy(savedSubSelectionSnapshot = cur, statusMessage = "Saved snapshot of ${cur.size} selected sub-flag(s).")
        }
    }

    fun restoreSubSelectionSnapshot() {
        val snap = _uiState.value.savedSubSelectionSnapshot ?: return
        commitSelectionChange("Restore sub-flag selection snapshot", _uiState.value.selectedUniversalKeys, snap)
    }

    fun stageSelectedToBackup(onlyNewSubsWhenParentSelected: Boolean = false) {
        val st = _uiState.value
        val bkp = st.backup ?: run {
            _uiState.update { it.copy(statusMessage = "Import an existing backup first to stage new flags.") }
            return
        }
        val cmp = st.comparison ?: run {
            _uiState.update { it.copy(statusMessage = "Import and compare a new mapping first.") }
            return
        }
        if (st.selectedUniversalKeys.isEmpty() && st.selectedSubKeys.isEmpty()) {
            _uiState.update { it.copy(statusMessage = "Select at least one universal flag or sub-flag first.") }
            return
        }
        val res = MappingUpdaterBackupEngine.stageSelectedFlags(
            backup = bkp,
            comparison = cmp,
            overlay = st.overlay,
            selectedUniversalKeys = st.selectedUniversalKeys,
            selectedSubKeys = st.selectedSubKeys,
            template = st.template,
            onlyNewSubFlagsWhenParentSelected = onlyNewSubsWhenParentSelected
        )
        if (res.addedCount == 0) {
            _uiState.update {
                it.copy(statusMessage = "No new sub-flags added (${res.skippedExistingCount} already in backup, ${res.skippedRemovedCount} removed).")
            }
            return
        }
        commitOverlayChange(StudioUndoKind.ADD_FLAGS, "Added ${res.addedCount} sub-flag(s) to backup", res.overlay)
        val summary = "Staged +${res.addedCount} sub-flag(s) (${res.newlyCreatedUniversalCount} new parent(s), ${res.addedFromTemplateCount} from template, ${res.unconfiguredCount} need config, ${res.skippedExistingCount} existing skipped)."
        appendChangeLog("Add Flags", summary)
        MappingUpdaterStorage.appendHistory(appContext, StudioHistoryKind.BACKUP_UPDATE, "Staged +${res.addedCount} sub-flags", summary)
        _uiState.update {
            it.copy(
                historyEntries = MappingUpdaterStorage.listHistory(appContext),
                currentStep = StudioWorkflowStep.VALUE_CONFIG,
                valueFilterMode = if (res.unconfiguredCount > 0) ValueFilterMode.UNCONFIGURED else ValueFilterMode.STAGED_NEW,
                statusMessage = summary
            )
        }
        refreshValueRows(immediate = true)
    }

    fun stageSingleUniversal(diff: StudioUniversalDiff, onlyNewSubs: Boolean = false) {
        val st = _uiState.value
        val bkp = st.backup ?: run {
            _uiState.update { it.copy(statusMessage = "Import an existing backup first.") }
            return
        }
        val cmp = st.comparison ?: return
        val res = MappingUpdaterBackupEngine.stageSelectedFlags(bkp, cmp, st.overlay, setOf(diff.key), emptySet(), st.template, onlyNewSubs)
        if (res.addedCount == 0) {
            _uiState.update { it.copy(statusMessage = "${diff.code} already has all selectable sub-flags in backup.") }
            return
        }
        commitOverlayChange(StudioUndoKind.ADD_FLAGS, "Added ${diff.name}", res.overlay)
        appendChangeLog("Add Flags", "Added ${diff.code}:${diff.name} (+${res.addedCount} subs)")
        _uiState.update {
            it.copy(statusMessage = "Added +${res.addedCount} sub-flag(s) for ${diff.code} (${res.unconfiguredCount} require config).")
        }
    }

    fun stageSingleSub(sub: StudioSubFlagDiff) {
        val st = _uiState.value
        val bkp = st.backup ?: run {
            _uiState.update { it.copy(statusMessage = "Import an existing backup first.") }
            return
        }
        val cmp = st.comparison ?: return
        val res = MappingUpdaterBackupEngine.stageSelectedFlags(bkp, cmp, st.overlay, emptySet(), setOf(sub.key), st.template)
        if (res.addedCount == 0) {
            _uiState.update { it.copy(statusMessage = "${sub.parentCode}:${sub.code} already exists in backup.") }
            return
        }
        commitOverlayChange(StudioUndoKind.ADD_FLAGS, "Added sub-flag ${sub.parentCode}:${sub.code}", res.overlay)
        appendChangeLog("Add Flags", "Added sub-flag ${sub.parentCode}:${sub.code} (${sub.name})")
        _uiState.update {
            it.copy(statusMessage = "Added ${sub.parentCode}:${sub.code}" + if (res.unconfiguredCount > 0) " — configure value in Values tab." else " (from template).")
        }
    }

    fun removeStagedEntry(pairKey: String) {
        val next = MappingUpdaterBackupEngine.removeStagedEntry(_uiState.value.overlay, pairKey)
        commitOverlayChange(StudioUndoKind.ADD_FLAGS, "Removed staged entry", next)
    }

    fun removeAllUnconfiguredStaged() {
        val cur = _uiState.value.overlay
        val keep = cur.stagedEntries.filterValues { it.value.isConfigured }
        val removed = cur.stagedEntries.size - keep.size
        if (removed == 0) return
        val next = cur.copy(stagedEntries = keep, stagedOrder = cur.stagedOrder.filter { it in keep })
        commitOverlayChange(StudioUndoKind.ADD_FLAGS, "Removed $removed unconfigured staged entries", next)
        _uiState.update { it.copy(statusMessage = "Removed $removed unconfigured staged entry(ies).") }
    }

    fun toggleSkipPair(pairKey: String) {
        val cur = _uiState.value.overlay
        val nextSkipped = LinkedHashSet(cur.skippedPairKeys)
        if (!nextSkipped.add(pairKey)) nextSkipped.remove(pairKey)
        commitOverlayChange(StudioUndoKind.ADD_FLAGS, "Toggled skip state", cur.copy(skippedPairKeys = nextSkipped))
    }

    // -------------------------------------------------------------------------
    // Value Editing & Boolean Toggles (Categories 8 & 9)
    // -------------------------------------------------------------------------

    fun toggleRowBoolean(row: StudioParameterRow) {
        val st = _uiState.value
        val bkp = st.backup ?: return
        val res = if (row.isStagedNew) {
            MappingUpdaterBackupEngine.toggleStagedSubBoolean(st.overlay, row.pairKey)
        } else if (row.slotKey != null) {
            MappingUpdaterBackupEngine.toggleExistingSubBoolean(bkp, st.overlay, row.slotKey, row.subName, row.category)
        } else return

        when {
            res.toggledCount > 0 -> {
                commitOverlayChange(StudioUndoKind.VALUE_EDIT, "Toggled ${row.universalCode}:${row.subCode}", res.overlay)
            }
            res.skippedUnconfiguredCount > 0 -> {
                _uiState.update { it.copy(statusMessage = "Tap 'true', 'false', or Edit to assign an explicit initial value.") }
            }
            res.skippedNonBooleanCount > 0 -> {
                _uiState.update {
                    it.copy(statusMessage = "${row.universalCode}:${row.subCode} is ${row.currentValue.type.label} — use Edit to change non-Boolean values safely.")
                }
            }
        }
    }

    fun setRowExplicitValue(row: StudioParameterRow, newValue: StudioTypedValue) {
        val st = _uiState.value
        val next = if (row.isStagedNew) {
            MappingUpdaterBackupEngine.applyValueEditToStaged(st.overlay, row.pairKey, newValue)
        } else {
            val bkp = st.backup ?: return
            val slotKey = row.slotKey ?: return
            MappingUpdaterBackupEngine.applyValueEditToExisting(bkp, st.overlay, slotKey, row.subName, row.category, newValue)
        }
        commitOverlayChange(StudioUndoKind.VALUE_EDIT, "Set ${row.universalCode}:${row.subCode} = ${newValue.displayLabel()}", next)
        appendChangeLog("Value Edit", "${row.universalCode}:${row.subCode} -> ${newValue.displayLabel()}")
    }

    fun resetRowToOriginal(row: StudioParameterRow) {
        val st = _uiState.value
        val next = if (row.isStagedNew) {
            val existing = st.overlay.stagedEntries[row.pairKey] ?: return
            MappingUpdaterBackupEngine.applyValueEditToStaged(st.overlay, row.pairKey, existing.defaultValueSnapshot)
        } else {
            val slotKey = row.slotKey ?: return
            val nextEdits = LinkedHashMap(st.overlay.existingEdits).apply { remove(slotKey) }
            st.overlay.copy(existingEdits = nextEdits)
        }
        commitOverlayChange(StudioUndoKind.VALUE_EDIT, "Reset ${row.universalCode}:${row.subCode}", next)
    }

    fun bulkToggleFilteredRows(targetValue: Boolean?, includeUnconfiguredOnExplicitSet: Boolean = false) {
        val st = _uiState.value
        val bkp = st.backup ?: return
        val res = MappingUpdaterBackupEngine.bulkToggleRows(bkp, st.overlay, cachedFilteredValues, targetValue, includeUnconfiguredOnExplicitSet)
        if (res.toggledCount == 0) {
            _uiState.update {
                it.copy(statusMessage = "No eligible entries updated (${res.skippedNonBooleanCount} non-Boolean, ${res.skippedUnconfiguredCount} unconfigured skipped).")
            }
            return
        }
        val verb = when (targetValue) {
            true -> "Enabled"
            false -> "Disabled"
            null -> "Inverted"
        }
        commitOverlayChange(StudioUndoKind.VALUE_EDIT, "$verb ${res.toggledCount} parameter(s)", res.overlay)
        appendChangeLog("Bulk Toggle", "$verb ${res.toggledCount} Boolean entry(ies)")
        _uiState.update {
            it.copy(
                statusMessage = "$verb ${res.toggledCount} entry(ies)." +
                    if (res.skippedNonBooleanCount > 0) " Preserved ${res.skippedNonBooleanCount} non-Boolean." else ""
            )
        }
    }

    fun bulkEditFilteredCompatible(newValue: StudioTypedValue, applyToUnconfigured: Boolean = true) {
        val st = _uiState.value
        val bkp = st.backup ?: return
        val (next, count) = MappingUpdaterBackupEngine.bulkEditCompatibleValues(bkp, st.overlay, cachedFilteredValues, newValue, applyToUnconfigured)
        if (count == 0) {
            _uiState.update { it.copy(statusMessage = "No compatible entries matched ${newValue.type.label}.") }
            return
        }
        commitOverlayChange(StudioUndoKind.VALUE_EDIT, "Bulk set $count to ${newValue.displayLabel()}", next)
        appendChangeLog("Bulk Edit", "Updated $count compatible entry(ies) to ${newValue.displayLabel()}")
        _uiState.update { it.copy(statusMessage = "Updated $count compatible parameter(s).") }
    }

    fun saveConfigDraft(name: String) {
        val list = MappingUpdaterStorage.saveConfigDraft(appContext, name, _uiState.value.overlay)
        _uiState.update { it.copy(configDrafts = list, statusMessage = "Saved configuration draft '$name'.") }
    }

    fun applyConfigDraft(draft: StudioConfigDraft) {
        val values = MappingUpdaterStorage.parseConfigDraftValues(draft)
        if (values.isEmpty()) return
        val st = _uiState.value
        var ov = st.overlay
        var applied = 0
        for ((pairKey, tv) in values) {
            if (ov.stagedEntries.containsKey(pairKey)) {
                ov = MappingUpdaterBackupEngine.applyValueEditToStaged(ov, pairKey, tv)
                applied++
            } else {
                val bkp = st.backup ?: continue
                val firstSlot = bkp.subSlotKeysByCodePair[pairKey]?.firstOrNull() ?: continue
                val parts = pairKey.split('\u0000')
                ov = MappingUpdaterBackupEngine.applyValueEditToExisting(bkp, ov, firstSlot, parts.getOrElse(1) { "" }, "Other", tv)
                applied++
            }
        }
        if (applied > 0) {
            commitOverlayChange(StudioUndoKind.VALUE_EDIT, "Applied draft '${draft.name}' ($applied)", ov)
            _uiState.update { it.copy(statusMessage = "Restored $applied value(s) from draft '${draft.name}'.") }
        } else {
            _uiState.update { it.copy(statusMessage = "No entries in draft '${draft.name}' matched active staged/backup pairs.") }
        }
    }

    fun deleteConfigDraft(id: String) {
        val list = MappingUpdaterStorage.deleteConfigDraft(appContext, id)
        _uiState.update { it.copy(configDrafts = list) }
    }

    // -------------------------------------------------------------------------
    // Filters, Search & Pagination (Categories 10, 11)
    // -------------------------------------------------------------------------

    fun updateUniversalFilter(transform: (StudioSearchFilterState) -> StudioSearchFilterState, recordQuery: Boolean = false) {
        val next = transform(_uiState.value.universalFilter)
        val suggestions = MappingUpdaterCompareEngine.buildSearchSuggestions(_uiState.value.comparison, next.query)
        val recent = if (recordQuery && next.query.trim().length >= 2) {
            MappingUpdaterStorage.recordRecentSearch(appContext, next.query)
        } else _uiState.value.recentSearches
        val queryChanged = next.query != _uiState.value.universalFilter.query
        _uiState.update {
            it.copy(
                universalFilter = next,
                universalPageLimit = MappingUpdaterUiState.PAGE_SIZE,
                searchSuggestions = suggestions,
                recentSearches = recent
            )
        }
        refreshUniversalDiffs(immediate = !queryChanged)
    }

    fun loadMoreUniversal() {
        val nextLimit = _uiState.value.universalPageLimit + MappingUpdaterUiState.PAGE_SIZE
        _uiState.update {
            it.copy(
                universalPageLimit = nextLimit,
                visibleUniversalDiffs = cachedFilteredUniversals.take(nextLimit)
            )
        }
    }

    fun updateSubFilter(transform: (StudioSearchFilterState) -> StudioSearchFilterState, recordQuery: Boolean = false) {
        val next = transform(_uiState.value.subFilter)
        val recent = if (recordQuery && next.query.trim().length >= 2) {
            MappingUpdaterStorage.recordRecentSearch(appContext, next.query)
        } else _uiState.value.recentSearches
        val queryChanged = next.query != _uiState.value.subFilter.query
        _uiState.update {
            it.copy(
                subFilter = next,
                subPageLimit = MappingUpdaterUiState.PAGE_SIZE,
                recentSearches = recent
            )
        }
        refreshSubDiffs(immediate = !queryChanged)
    }

    fun loadMoreSubFlags() {
        val nextLimit = _uiState.value.subPageLimit + MappingUpdaterUiState.PAGE_SIZE
        _uiState.update {
            it.copy(
                subPageLimit = nextLimit,
                visibleSubDiffs = cachedFilteredSubs.take(nextLimit)
            )
        }
    }

    fun setValueFilterMode(mode: ValueFilterMode) {
        _uiState.update { it.copy(valueFilterMode = mode, valuePageLimit = MappingUpdaterUiState.PAGE_SIZE) }
        refreshValueRows(immediate = true)
    }

    fun setValueQuery(query: String) {
        _uiState.update { it.copy(valueQuery = query, valuePageLimit = MappingUpdaterUiState.PAGE_SIZE) }
        refreshValueRows(immediate = false)
    }

    fun loadMoreValues() {
        val nextLimit = _uiState.value.valuePageLimit + MappingUpdaterUiState.PAGE_SIZE
        _uiState.update {
            it.copy(valuePageLimit = nextLimit, visibleValueRows = cachedFilteredValues.take(nextLimit))
        }
    }

    fun toggleFavoriteSearch(query: String) {
        val list = MappingUpdaterStorage.toggleFavoriteSearch(appContext, query)
        _uiState.update { it.copy(favoriteSearches = list) }
    }

    fun clearRecentSearches() {
        MappingUpdaterStorage.clearRecentSearches(appContext)
        _uiState.update { it.copy(recentSearches = emptyList()) }
    }

    private fun refreshUniversalDiffs(immediate: Boolean) {
        universalFilterJob?.cancel()
        universalFilterJob = viewModelScope.launch {
            if (!immediate) delay(SEARCH_DEBOUNCE_MS)
            val st = _uiState.value
            val cmp = st.comparison
            if (cmp == null) {
                cachedFilteredUniversals = emptyList()
                _uiState.update { it.copy(filteredUniversalTotal = 0, visibleUniversalDiffs = emptyList()) }
                return@launch
            }
            val list = withContext(Dispatchers.Default) {
                MappingUpdaterCompareEngine.filterUniversalDiffs(
                    result = cmp,
                    filter = st.universalFilter,
                    selectedUniversalKeys = st.selectedUniversalKeys,
                    matchReport = st.matchReport,
                    checkCancelled = { coroutineContext.ensureActive() }
                )
            }
            cachedFilteredUniversals = list
            _uiState.update {
                it.copy(
                    filteredUniversalTotal = list.size,
                    visibleUniversalDiffs = list.take(it.universalPageLimit)
                )
            }
        }
    }

    private fun refreshSubDiffs(immediate: Boolean) {
        subFilterJob?.cancel()
        subFilterJob = viewModelScope.launch {
            if (!immediate) delay(SEARCH_DEBOUNCE_MS)
            val st = _uiState.value
            val cmp = st.comparison
            if (cmp == null) {
                cachedFilteredSubs = emptyList()
                _uiState.update { it.copy(filteredSubTotal = 0, visibleSubDiffs = emptyList()) }
                return@launch
            }
            val list = withContext(Dispatchers.Default) {
                MappingUpdaterCompareEngine.filterSubFlagDiffs(
                    result = cmp,
                    filter = st.subFilter,
                    selectedSubKeys = st.selectedSubKeys,
                    matchReport = st.matchReport,
                    checkCancelled = { coroutineContext.ensureActive() }
                )
            }
            cachedFilteredSubs = list
            _uiState.update {
                it.copy(
                    filteredSubTotal = list.size,
                    visibleSubDiffs = list.take(it.subPageLimit)
                )
            }
        }
    }

    private fun refreshValueRows(immediate: Boolean) {
        valueFilterJob?.cancel()
        valueFilterJob = viewModelScope.launch {
            if (!immediate) delay(SEARCH_DEBOUNCE_MS)
            val st = _uiState.value
            val rows = withContext(Dispatchers.Default) {
                MappingUpdaterBackupEngine.buildParameterRows(
                    backup = st.backup,
                    overlay = st.overlay,
                    baseline = st.baselineMapping,
                    target = st.targetMapping,
                    filterMode = st.valueFilterMode,
                    query = st.valueQuery
                )
            }
            cachedFilteredValues = rows
            _uiState.update {
                it.copy(
                    filteredValueTotal = rows.size,
                    visibleValueRows = rows.take(it.valuePageLimit)
                )
            }
        }
    }

    // -------------------------------------------------------------------------
    // Conflicts (Category 12)
    // -------------------------------------------------------------------------

    fun setConflictQuery(q: String) {
        _uiState.update { it.copy(conflictQuery = q) }
        refreshConflictsList()
    }

    fun toggleShowResolvedConflicts() {
        _uiState.update { it.copy(showResolvedConflicts = !it.showResolvedConflicts) }
        refreshConflictsList()
    }

    fun resolveConflict(conflict: StudioConflictItem, action: StudioConflictResolutionAction) {
        val next = MappingUpdaterBackupEngine.resolveConflict(_uiState.value.overlay, conflict, action)
        commitOverlayChange(StudioUndoKind.CONFLICT_RESOLUTION, "${action.label}: ${conflict.universalCode}", next)
        MappingUpdaterStorage.appendHistory(appContext, StudioHistoryKind.CONFLICT, conflict.type.label, "${conflict.universalCode} -> ${action.label}")
        _uiState.update { it.copy(historyEntries = MappingUpdaterStorage.listHistory(appContext)) }
        refreshConflictsList()
    }

    fun bulkSkipAutoDuplicates() {
        val all = combinedConflicts()
        val (next, count) = MappingUpdaterBackupEngine.bulkSkipAutoDuplicates(_uiState.value.overlay, all)
        if (count == 0) {
            _uiState.update { it.copy(statusMessage = "No unresolved duplicate conflicts to auto-skip.") }
            return
        }
        commitOverlayChange(StudioUndoKind.CONFLICT_RESOLUTION, "Auto-skipped $count duplicate(s)", next)
        _uiState.update { it.copy(statusMessage = "Marked $count duplicate conflict(s) as Skip Entry.") }
        refreshConflictsList()
    }

    private fun combinedConflicts(): List<StudioConflictItem> {
        val st = _uiState.value
        val list = ArrayList<StudioConflictItem>()
        st.comparison?.conflicts?.let { list.addAll(it) }
        st.matchReport?.backupConflicts?.let { list.addAll(it) }
        return list
    }

    private fun refreshConflictsList() {
        val st = _uiState.value
        val all = combinedConflicts()
        val norm = MappingUpdaterCompareEngine.normalizeSearchText(st.conflictQuery)
        val filtered = all.filter { c ->
            val res = st.overlay.conflictResolutions[c.id] ?: StudioConflictResolutionAction.UNRESOLVED
            val resOk = st.showResolvedConflicts || res == StudioConflictResolutionAction.UNRESOLVED
            val qOk = norm.isEmpty() ||
                c.universalCode.contains(norm) ||
                MappingUpdaterCompareEngine.normalizeSearchText("${c.universalName} ${c.type.label} ${c.category}").contains(norm)
            resOk && qOk
        }
        _uiState.update {
            it.copy(
                totalConflictsCount = all.size,
                visibleConflicts = filtered.take(300)
            )
        }
    }

    // -------------------------------------------------------------------------
    // Preview (Category 14)
    // -------------------------------------------------------------------------

    fun setPreviewFilter(filter: StudioPreviewFilter) {
        _uiState.update { it.copy(previewFilter = filter, previewPageLimit = 40) }
        refreshPreviewGroups(immediate = true)
    }

    fun setPreviewQuery(query: String) {
        _uiState.update { it.copy(previewQuery = query, previewPageLimit = 40) }
        refreshPreviewGroups(immediate = false)
    }

    fun loadMorePreview() {
        val next = _uiState.value.previewPageLimit + 40
        _uiState.update { it.copy(previewPageLimit = next, visiblePreviewGroups = cachedPreviewGroups.take(next)) }
    }

    fun togglePreviewGroupExpanded(groupKey: String) {
        _uiState.update { st ->
            val next = LinkedHashSet(st.expandedPreviewGroupKeys)
            if (!next.add(groupKey)) next.remove(groupKey)
            st.copy(expandedPreviewGroupKeys = next)
        }
    }

    fun expandAllVisiblePreview() {
        _uiState.update { st ->
            st.copy(expandedPreviewGroupKeys = st.visiblePreviewGroups.mapTo(LinkedHashSet()) { it.groupKey })
        }
    }

    fun collapseAllPreview() {
        _uiState.update { it.copy(expandedPreviewGroupKeys = emptySet()) }
    }

    fun copyPreviewGroupJson(group: StudioPreviewFlagGroup) {
        val json = MappingUpdaterBackupEngine.formatSingleGroupJson(group)
        when (val r = SafeClipboardHelper.copyToClipboard(appContext, group.rawKey, json)) {
            is ClipboardWriteResult.Success -> _uiState.update { it.copy(statusMessage = "Copied ${group.rawKey} (${MetaToolsSharedUtils.formatBytes(r.byteSize.toLong())}).") }
            is ClipboardWriteResult.TooLarge -> _uiState.update { it.copy(statusMessage = r.message) }
            is ClipboardWriteResult.Error -> _uiState.update { it.copy(statusMessage = r.message) }
        }
    }

    fun copyFullPreviewSafe() {
        val st = _uiState.value
        val bkp = st.backup ?: return
        val valReport = st.exportValidation
        if (valReport != null && !valReport.canExport) {
            _uiState.update { it.copy(statusMessage = "Resolve critical validation issues before copying full updated output.") }
            return
        }
        val est = valReport?.estimatedBytes ?: st.liveCounts.estimatedExportBytes
        if (est > SafeClipboardHelper.MAX_SAFE_IPC_BYTES) {
            _uiState.update {
                it.copy(statusMessage = "Updated backup (~${MetaToolsSharedUtils.formatBytes(est)}) exceeds Android's safe clipboard limit. Use Export to File.")
            }
            return
        }
        runExclusiveTask("Formatting preview JSON for clipboard…") {
            val text = withContext(Dispatchers.Default) {
                val buf = Buffer()
                MappingUpdaterBackupEngine.writeUpdatedBackupStreaming(
                    sink = buf,
                    backup = bkp,
                    overlay = st.overlay,
                    comparison = st.comparison,
                    format = st.exportFormat,
                    scope = st.exportScope,
                    selectedUniversalKeys = st.selectedUniversalKeys,
                    selectedSubKeys = st.selectedSubKeys,
                    template = st.template,
                    pretty = st.prettyExport
                )
                buf.readUtf8()
            }
            val r = withContext(Dispatchers.Main) { SafeClipboardHelper.copyToClipboard(appContext, st.exportFileName, text) }
            val msg = when (r) {
                is ClipboardWriteResult.Success -> "Copied updated backup (${MetaToolsSharedUtils.formatBytes(r.byteSize.toLong())})."
                is ClipboardWriteResult.TooLarge -> r.message
                is ClipboardWriteResult.Error -> r.message
            }
            _uiState.update { it.copy(statusMessage = msg) }
        }
    }

    private fun refreshPreviewGroups(immediate: Boolean) {
        previewFilterJob?.cancel()
        previewFilterJob = viewModelScope.launch {
            if (!immediate) delay(SEARCH_DEBOUNCE_MS)
            val st = _uiState.value
            val bkp = st.backup
            if (bkp == null) {
                cachedPreviewGroups = emptyList()
                _uiState.update { it.copy(previewGroupsTotal = 0, visiblePreviewGroups = emptyList()) }
                return@launch
            }
            val groups = withContext(Dispatchers.Default) {
                MappingUpdaterBackupEngine.buildPreviewGroups(
                    backup = bkp,
                    overlay = st.overlay,
                    baseline = st.baselineMapping,
                    target = st.targetMapping,
                    comparison = st.comparison,
                    filter = st.previewFilter,
                    query = st.previewQuery,
                    selectedUniversalKeys = st.selectedUniversalKeys,
                    selectedSubKeys = st.selectedSubKeys
                )
            }
            cachedPreviewGroups = groups
            val defaultExpanded = if (st.expandedPreviewGroupKeys.isEmpty()) {
                groups.take(6).mapTo(LinkedHashSet()) { it.groupKey }
            } else st.expandedPreviewGroupKeys
            _uiState.update {
                it.copy(
                    previewGroupsTotal = groups.size,
                    visiblePreviewGroups = groups.take(it.previewPageLimit),
                    expandedPreviewGroupKeys = defaultExpanded
                )
            }
        }
    }

    // -------------------------------------------------------------------------
    // Export Configuration, Atomic Streaming Write & Reports (Categories 13 & 15)
    // -------------------------------------------------------------------------

    fun setExportFormat(format: StudioBackupFormat) {
        _uiState.update { st ->
            val currentBase = st.exportFileName.substringBeforeLast('.').ifEmpty { "metatools_backup_updated" }
            st.copy(exportFormat = format, exportFileName = "$currentBase.${format.defaultExtension}")
        }
        recomputeDerivedMetrics()
    }

    fun setExportScope(scope: StudioExportScope) {
        _uiState.update { st ->
            st.copy(
                exportScope = scope,
                exportFileName = MappingUpdaterBackupEngine.suggestExportFileName(st.backup, st.exportFormat, scope)
            )
        }
        recomputeDerivedMetrics()
    }

    fun setPrettyExport(pretty: Boolean) {
        _uiState.update { it.copy(prettyExport = pretty) }
    }

    fun setExportFileName(name: String) {
        _uiState.update { it.copy(exportFileName = name) }
    }

    fun updateMetadataOverride(override: StudioMetadataOverride) {
        commitOverlayChange(StudioUndoKind.METADATA_EDIT, "Updated export metadata override", _uiState.value.overlay.copy(metadataOverride = override))
    }

    fun prefillMetadataOverrideFromSource() {
        val st = _uiState.value
        val meta = st.backup?.metadata ?: st.template?.metadata ?: return
        updateMetadataOverride(
            StudioMetadataOverride(
                name = meta.name,
                author = meta.author,
                version = meta.version,
                releaseDate = meta.releaseDate,
                changelog = meta.changelog,
                backupId = meta.backupId,
                releaseId = meta.releaseId,
                useOverride = st.overlay.metadataOverride.useOverride
            )
        )
    }

    fun setPendingReport(kind: StudioReportKind, asJson: Boolean) {
        _uiState.update { it.copy(pendingReportKind = kind, pendingReportAsJson = asJson) }
    }

    fun exportBackupToUri(uri: Uri, explicitFileName: String? = null) {
        val st = _uiState.value
        val bkp = st.backup ?: return
        val validation = MappingUpdaterBackupEngine.validateBeforeExport(
            backup = bkp,
            overlay = st.overlay,
            comparison = st.comparison,
            format = st.exportFormat,
            scope = st.exportScope,
            selectedUniversalKeys = st.selectedUniversalKeys,
            selectedSubKeys = st.selectedSubKeys,
            template = st.template
        )
        _uiState.update { it.copy(exportValidation = validation) }
        if (!validation.canExport) {
            _uiState.update { it.copy(statusMessage = "Export blocked: ${validation.integrityStatusLabel}") }
            return
        }
        runExclusiveTask("Writing updated backup atomically…") {
            val startNs = System.nanoTime()
            val outName = explicitFileName ?: StreamingJsonIo.querySafFileDescriptor(appContext, uri, st.exportFileName).displayName
            var expectedCount = 0
            val bytesWritten = withContext(Dispatchers.IO) {
                StreamingJsonIo.writeToUriSafeAtomic(appContext, uri, TOOL_ID) { sink ->
                    expectedCount = MappingUpdaterBackupEngine.writeUpdatedBackupStreaming(
                        sink = sink,
                        backup = bkp,
                        overlay = st.overlay,
                        comparison = st.comparison,
                        format = st.exportFormat,
                        scope = st.exportScope,
                        selectedUniversalKeys = st.selectedUniversalKeys,
                        selectedSubKeys = st.selectedSubKeys,
                        template = st.template,
                        pretty = st.prettyExport,
                        checkCancelled = { coroutineContext.ensureActive() },
                        onProgress = { p, lbl -> reportProgress(p * 0.78f, lbl) }
                    )
                }
            }
            reportProgress(0.84f, "Running post-export verification pass…")
            val durationMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(0L)
            val verification = withContext(Dispatchers.IO) {
                appContext.contentResolver.openInputStream(uri)?.use { verifyStream ->
                    MappingUpdaterBackupEngine.verifyExportedStream(
                        inputStream = verifyStream,
                        fileName = outName,
                        expectedFormat = st.exportFormat,
                        scope = st.exportScope,
                        expectedEntryCount = expectedCount,
                        sourceBackup = bkp,
                        overlay = st.overlay,
                        bytesWritten = bytesWritten,
                        durationMs = durationMs
                    )
                } ?: StudioExportVerificationResult(
                    success = false,
                    fileName = outName,
                    format = st.exportFormat,
                    scope = st.exportScope,
                    bytesWritten = bytesWritten,
                    verifiedJsonValid = false,
                    verifiedStructureValid = false,
                    verifiedMetadataValid = false,
                    verifiedEntryCount = 0,
                    expectedEntryCount = expectedCount,
                    verifiedValuesMatched = 0,
                    verifiedValuesTotal = 0,
                    verifiedQeOverridesPreserved = false,
                    durationMs = durationMs,
                    exportedAt = System.currentTimeMillis(),
                    summaryMessage = "File was written, but stream could not be reopened for verification."
                )
            }
            val hist = MappingUpdaterStorage.appendHistory(
                appContext,
                StudioHistoryKind.EXPORT,
                outName,
                "${MetaToolsSharedUtils.formatBytes(bytesWritten)} • ${verification.summaryMessage}",
                success = verification.success
            )
            MetaToolsSharedUtils.recordOperation(
                appContext,
                RecentOperationEntry(TOOL_ID, "Backup Exported", "$outName (${MetaToolsSharedUtils.formatBytes(bytesWritten)})", verification.success)
            )
            if (verification.success) {
                MappingUpdaterStorage.setDirtySessionFlag(appContext, false)
            }
            _uiState.update {
                it.copy(
                    lastVerification = verification,
                    historyEntries = hist,
                    showInterruptedRecoveryBanner = false,
                    statusMessage = verification.summaryMessage
                ).withChecklist()
            }
        }
    }

    fun exportBackupToFolderTree(treeUri: Uri) {
        val st = _uiState.value
        runCatching {
            appContext.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
        MappingUpdaterStorage.setLastExportTreeUri(appContext, treeUri.toString())
        _uiState.update { it.copy(lastExportTreeUri = treeUri.toString()) }

        val fileName = st.exportFileName.trim().ifEmpty {
            MappingUpdaterBackupEngine.suggestExportFileName(st.backup, st.exportFormat, st.exportScope)
        }
        val parentDocUri = runCatching {
            DocumentsContract.buildDocumentUriUsingTree(treeUri, DocumentsContract.getTreeDocumentId(treeUri))
        }.getOrNull()
        val mime = if (st.exportFormat == StudioBackupFormat.IBACKUP) "application/octet-stream" else "application/json"
        val createdUri = runCatching {
            parentDocUri?.let { DocumentsContract.createDocument(appContext.contentResolver, it, mime, fileName) }
        }.getOrNull()

        if (createdUri == null) {
            _uiState.update { it.copy(statusMessage = "Could not create '$fileName' inside the chosen folder.") }
            return
        }
        exportBackupToUri(createdUri, fileName)
    }

    fun formatReport(kind: StudioReportKind, asJson: Boolean): String {
        val st = _uiState.value
        return if (asJson) {
            MappingUpdaterCompareEngine.formatReportJson(
                kind, st.comparison, st.matchReport, st.overlay.conflictResolutions,
                st.exportValidation, st.selectedUniversalKeys, st.selectedSubKeys
            )
        } else {
            MappingUpdaterCompareEngine.formatReportText(
                kind, st.comparison, st.matchReport, st.overlay.conflictResolutions,
                st.exportValidation, st.selectedUniversalKeys, st.selectedSubKeys
            )
        }
    }

    fun copyReportToClipboard(kind: StudioReportKind, asJson: Boolean) {
        val text = formatReport(kind, asJson)
        val r = SafeClipboardHelper.copyToClipboard(appContext, kind.label, text)
        val msg = when (r) {
            is ClipboardWriteResult.Success -> "Copied ${kind.label} (${MetaToolsSharedUtils.formatBytes(r.byteSize.toLong())})."
            is ClipboardWriteResult.TooLarge -> r.message
            is ClipboardWriteResult.Error -> r.message
        }
        _uiState.update { it.copy(statusMessage = msg) }
    }

    fun exportReportToUri(uri: Uri, kind: StudioReportKind = _uiState.value.pendingReportKind, asJson: Boolean = _uiState.value.pendingReportAsJson) {
        runExclusiveTask("Exporting ${kind.label}…") {
            val content = withContext(Dispatchers.Default) { formatReport(kind, asJson) }
            val bytes = withContext(Dispatchers.IO) {
                StreamingJsonIo.writeToUriSafeAtomic(appContext, uri, TOOL_ID) { sink ->
                    sink.writeUtf8(content)
                }
            }
            val hist = MappingUpdaterStorage.appendHistory(
                appContext,
                StudioHistoryKind.EXPORT,
                kind.label,
                "Saved ${if (asJson) "JSON" else "TXT"} report (${MetaToolsSharedUtils.formatBytes(bytes)})"
            )
            _uiState.update {
                it.copy(
                    historyEntries = hist,
                    statusMessage = "Exported ${kind.label} (${MetaToolsSharedUtils.formatBytes(bytes)})."
                )
            }
        }
    }

    fun buildShareSummaryText(kind: StudioReportKind = StudioReportKind.COMPARISON_COMPACT): String =
        formatReport(kind, asJson = false).take(24_000)

    // -------------------------------------------------------------------------
    // Undo / Redo, Sessions, History & Benchmark (Categories 16 & 20)
    // -------------------------------------------------------------------------

    private fun commitOverlayChange(kind: StudioUndoKind, label: String, nextOverlay: StudioWorkingOverlay) {
        val prev = _uiState.value.overlay
        if (prev == nextOverlay) return
        pushUndo(StudioUndoAction(kind = kind, description = label, prevOverlay = prev, nextOverlay = nextOverlay))
        _uiState.update {
            it.copy(overlay = nextOverlay)
                .withUndoMeta(undoStack, redoStack)
                .withChecklist()
        }
        recomputeDerivedMetrics()
        if (_uiState.value.activeTab == StudioWorkspaceTab.VALUES) refreshValueRows(immediate = true)
        if (_uiState.value.activeTab == StudioWorkspaceTab.PREVIEW) refreshPreviewGroups(immediate = true)
        scheduleAutoSave()
    }

    private fun pushUndo(action: StudioUndoAction) {
        if (undoStack.size >= MAX_UNDO_DEPTH) undoStack.removeFirst()
        undoStack.addLast(action)
        redoStack.clear()
    }

    fun undo() {
        val action = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(action)
        _uiState.update { st ->
            st.copy(
                selectedUniversalKeys = action.prevSelectedUniversalKeys ?: st.selectedUniversalKeys,
                selectedSubKeys = action.prevSelectedSubKeys ?: st.selectedSubKeys,
                overlay = action.prevOverlay ?: st.overlay,
                statusMessage = "Undid: ${action.description}"
            ).withUndoMeta(undoStack, redoStack).withChecklist()
        }
        recomputeDerivedMetrics()
        refreshValueRows(immediate = true)
        refreshPreviewGroups(immediate = true)
        refreshConflictsList()
        scheduleAutoSave()
    }

    fun redo() {
        val action = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(action)
        _uiState.update { st ->
            st.copy(
                selectedUniversalKeys = action.nextSelectedUniversalKeys ?: st.selectedUniversalKeys,
                selectedSubKeys = action.nextSelectedSubKeys ?: st.selectedSubKeys,
                overlay = action.nextOverlay ?: st.overlay,
                statusMessage = "Redid: ${action.description}"
            ).withUndoMeta(undoStack, redoStack).withChecklist()
        }
        recomputeDerivedMetrics()
        refreshValueRows(immediate = true)
        refreshPreviewGroups(immediate = true)
        refreshConflictsList()
        scheduleAutoSave()
    }

    fun setAutoSaveEnabled(enabled: Boolean) {
        MappingUpdaterStorage.setAutoSaveEnabled(appContext, enabled)
        _uiState.update { it.copy(autoSaveEnabled = enabled) }
    }

    private fun scheduleAutoSave() {
        if (!_uiState.value.autoSaveEnabled) return
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch(Dispatchers.IO) {
            delay(800L)
            val payload = buildSessionPayload("auto") ?: return@launch
            MappingUpdaterStorage.saveSession(
                context = appContext,
                name = "Auto-Saved Draft",
                payload = payload,
                targetDisplayName = _uiState.value.targetMapping?.displayName,
                isAutoSave = true
            )
        }
    }

    private fun buildSessionPayload(id: String): MappingUpdaterStorage.PersistedSessionPayload? {
        val st = _uiState.value
        val base = st.baselineMapping ?: return null
        if (st.targetSavedSourceId == null && st.backup == null) return null
        return MappingUpdaterStorage.PersistedSessionPayload(
            sessionId = id,
            baselineIsCustom = st.baselineIsCustom,
            baselineSourceName = base.displayName,
            targetSavedSourceId = st.targetSavedSourceId,
            backupInternalFileName = st.backup?.internalCopyFileName,
            backupDisplayName = st.backup?.fileName,
            selectedUniversalKeys = st.selectedUniversalKeys,
            selectedSubKeys = st.selectedSubKeys,
            overlay = st.overlay
        )
    }

    fun saveNamedSession(name: String) {
        val payload = buildSessionPayload("new") ?: run {
            _uiState.update { it.copy(statusMessage = "Import a mapping or backup before saving a session.") }
            return
        }
        MappingUpdaterStorage.saveSession(appContext, name, payload, _uiState.value.targetMapping?.displayName, isAutoSave = false)
        _uiState.update {
            it.copy(
                namedSessions = MappingUpdaterStorage.listNamedSessions(appContext),
                statusMessage = "Saved session '$name'."
            )
        }
    }

    fun recoverInterruptedSession() {
        val payload = MappingUpdaterStorage.loadAutoSavePayload(appContext)
        if (payload == null) {
            dismissRecoveryBanner()
            return
        }
        restoreSessionPayload(payload, "Recovered auto-saved draft.")
    }

    fun dismissRecoveryBanner() {
        MappingUpdaterStorage.clearAutoSave(appContext)
        _uiState.update { it.copy(showInterruptedRecoveryBanner = false) }
    }

    fun restoreNamedSession(session: StudioNamedSession) {
        val payload = MappingUpdaterStorage.loadSessionPayload(appContext, session.id)
        if (payload == null) {
            _uiState.update { it.copy(statusMessage = "Session snapshot could not be read.") }
            return
        }
        restoreSessionPayload(payload, "Restored session '${session.name}'.")
    }

    private fun restoreSessionPayload(payload: MappingUpdaterStorage.PersistedSessionPayload, doneMessage: String) {
        runExclusiveTask("Restoring workspace session…") {
            val baseBundle = withContext(Dispatchers.IO) {
                val idx = MappingIndexService.getOrLoadIndex(appContext, useCustom = payload.baselineIsCustom)
                MappingUpdaterCompareEngine.bundleFromMappingIndex(idx)
            }
            val targetBundle = withContext(Dispatchers.IO) {
                payload.targetSavedSourceId?.let { id ->
                    val rec = MappingUpdaterStorage.getSavedMappingById(appContext, id) ?: return@let null
                    val file = MappingUpdaterStorage.getSavedMappingFile(appContext, rec) ?: return@let null
                    file.inputStream().buffered(65536).use {
                        MappingUpdaterCompareEngine.parseMappingStream(it, rec.displayName, MappingOriginKind.SAVED_LIBRARY, file.length())
                    }
                }
            }
            val backupDoc = withContext(Dispatchers.IO) {
                val file = MappingUpdaterStorage.getBackupPrivateFile(appContext, payload.backupInternalFileName) ?: return@withContext null
                file.inputStream().buffered(65536).use {
                    MappingUpdaterBackupEngine.parseBackupStream(it, payload.backupDisplayName ?: file.name, file.length(), payload.backupInternalFileName)
                }
            }
            val cmp = if (targetBundle != null && targetBundle.validation.isValid) {
                withContext(Dispatchers.Default) {
                    MappingUpdaterCompareEngine.compareMappings(baseBundle, targetBundle)
                }
            } else null

            _uiState.update { st ->
                st.copy(
                    baselineMapping = baseBundle,
                    baselineIsCustom = payload.baselineIsCustom,
                    targetMapping = targetBundle,
                    targetSavedSourceId = payload.targetSavedSourceId,
                    backup = backupDoc,
                    comparison = cmp,
                    selectedUniversalKeys = payload.selectedUniversalKeys,
                    selectedSubKeys = payload.selectedSubKeys,
                    overlay = payload.overlay,
                    exportFormat = backupDoc?.detectedFormat ?: st.exportFormat,
                    exportFileName = MappingUpdaterBackupEngine.suggestExportFileName(backupDoc, backupDoc?.detectedFormat ?: st.exportFormat, st.exportScope),
                    showInterruptedRecoveryBanner = false,
                    statusMessage = doneMessage
                ).withChecklist()
            }
            reanalyzeBackupInternal()
            refreshUniversalDiffs(immediate = true)
            refreshSubDiffs(immediate = true)
            refreshValueRows(immediate = true)
            refreshPreviewGroups(immediate = true)
            recomputeDerivedMetrics()
        }
    }

    fun renameNamedSession(id: String, name: String) {
        _uiState.update { it.copy(namedSessions = MappingUpdaterStorage.renameSession(appContext, id, name)) }
    }

    fun duplicateNamedSession(id: String) {
        _uiState.update { it.copy(namedSessions = MappingUpdaterStorage.duplicateSession(appContext, id), statusMessage = "Session duplicated.") }
    }

    fun deleteNamedSession(id: String) {
        _uiState.update { it.copy(namedSessions = MappingUpdaterStorage.deleteSession(appContext, id)) }
    }

    fun setHistoryFilter(kind: StudioHistoryKind?) {
        _uiState.update { it.copy(historyFilter = kind) }
    }

    fun clearHistory() {
        MappingUpdaterStorage.clearHistory(appContext)
        _uiState.update { it.copy(historyEntries = emptyList(), statusMessage = "Studio history cleared.") }
    }

    fun clearChangeLog() {
        MappingUpdaterStorage.clearChangeLog(appContext)
        _uiState.update { it.copy(changeLogEntries = emptyList()) }
    }

    fun runBenchmark(flagCount: Int) {
        runExclusiveTask("Benchmarking $flagCount universal flags…") {
            val res = withContext(Dispatchers.Default) {
                val rt = Runtime.getRuntime()
                val memBefore = (rt.totalMemory() - rt.freeMemory()) / 1024L
                reportProgress(0.15f, "Generating $flagCount synthetic flags…")
                val data = MappingUpdaterBackupEngine.generateSyntheticBenchmarkData(flagCount)
                coroutineContext.ensureActive()

                reportProgress(0.35f, "Streaming backup parse…")
                val t0 = System.nanoTime()
                val bkp = MappingUpdaterBackupEngine.parseBackupStream(
                    ByteArrayInputStream(data.backupJson.toByteArray(Charsets.UTF_8)),
                    "bench_$flagCount.ibackup",
                    checkCancelled = { coroutineContext.ensureActive() }
                )
                val parseMs = (System.nanoTime() - t0) / 1_000_000L

                reportProgress(0.55f, "Comparing $flagCount universal flags…")
                val t1 = System.nanoTime()
                val cmp = MappingUpdaterCompareEngine.compareMappings(
                    data.baseline, data.target,
                    checkCancelled = { coroutineContext.ensureActive() }
                )
                val compareMs = (System.nanoTime() - t1) / 1_000_000L

                reportProgress(0.75f, "Matching backup against mappings…")
                val t2 = System.nanoTime()
                MappingUpdaterBackupEngine.analyzeBackupAgainstMappings(
                    bkp, data.baseline, data.target, cmp,
                    checkCancelled = { coroutineContext.ensureActive() }
                )
                val matchMs = (System.nanoTime() - t2) / 1_000_000L

                reportProgress(0.90f, "Streaming updated export…")
                val t3 = System.nanoTime()
                val sink = Buffer()
                MappingUpdaterBackupEngine.writeUpdatedBackupStreaming(
                    sink = sink,
                    backup = bkp,
                    overlay = StudioWorkingOverlay(),
                    comparison = cmp,
                    format = StudioBackupFormat.IBACKUP,
                    scope = StudioExportScope.FULL_UPDATED_BACKUP,
                    selectedUniversalKeys = emptySet(),
                    selectedSubKeys = emptySet(),
                    template = null,
                    pretty = false,
                    checkCancelled = { coroutineContext.ensureActive() }
                )
                sink.clear()
                val exportMs = (System.nanoTime() - t3) / 1_000_000L
                val memAfter = (rt.totalMemory() - rt.freeMemory()) / 1024L

                StudioBenchmarkResult(
                    flagCount = flagCount,
                    subFlagCount = data.subFlagCount,
                    parseMs = parseMs,
                    compareMs = compareMs,
                    backupMatchMs = matchMs,
                    exportMs = exportMs,
                    peakDeltaKb = (memAfter - memBefore).coerceAtLeast(0L),
                    completedAt = System.currentTimeMillis()
                )
            }
            _uiState.update {
                it.copy(
                    lastBenchmark = res,
                    statusMessage = String.format(Locale.US, "Benchmark (%d flags): compare %d ms, parse %d ms, export %d ms.", res.flagCount, res.compareMs, res.parseMs, res.exportMs)
                )
            }
        }
    }

    private fun appendChangeLog(category: String, summary: String) {
        val next = MappingUpdaterStorage.appendChangeLog(appContext, category, summary)
        _uiState.update { it.copy(changeLogEntries = next) }
    }

    private fun recomputeDerivedMetrics() {
        val st = _uiState.value
        val totalConflicts = (st.comparison?.conflicts?.size ?: 0) + (st.matchReport?.backupConflicts?.size ?: 0)
        val live = MappingUpdaterBackupEngine.computeLiveCounts(
            backup = st.backup,
            matchReport = st.matchReport,
            overlay = st.overlay,
            totalConflicts = totalConflicts,
            format = st.exportFormat,
            scope = st.exportScope
        )
        val expVal = MappingUpdaterBackupEngine.validateBeforeExport(
            backup = st.backup,
            overlay = st.overlay,
            comparison = st.comparison,
            format = st.exportFormat,
            scope = st.exportScope,
            selectedUniversalKeys = st.selectedUniversalKeys,
            selectedSubKeys = st.selectedSubKeys,
            template = st.template
        )
        _uiState.update {
            it.copy(liveCounts = live, exportValidation = expVal, totalConflictsCount = totalConflicts).withChecklist()
        }
    }

    private fun peekIsZip(uri: Uri): Boolean {
        return runCatching {
            appContext.contentResolver.openInputStream(uri)?.use { stream ->
                val header = ByteArray(2)
                stream.read(header) == 2 && header[0] == 0x50.toByte() && header[1] == 0x4B.toByte()
            } ?: false
        }.getOrDefault(false)
    }

    private fun MappingUpdaterUiState.withUndoMeta(
        undo: ArrayDeque<StudioUndoAction>,
        redo: ArrayDeque<StudioUndoAction>
    ): MappingUpdaterUiState = copy(
        canUndo = undo.isNotEmpty(),
        canRedo = redo.isNotEmpty(),
        undoLabel = undo.lastOrNull()?.description,
        redoLabel = redo.lastOrNull()?.description,
        undoDepth = undo.size,
        redoDepth = redo.size
    )

    private fun MappingUpdaterUiState.withChecklist(): MappingUpdaterUiState {
        val items = listOf(
            StudioWorkflowChecklistItem(
                StudioWorkflowStep.MAPPING_IMPORT,
                "Import New Mapping",
                targetMapping?.displayName ?: "Awaiting mapping file (JSON/TXT/ZIP)",
                isComplete = targetMapping?.validation?.isValid == true
            ),
            StudioWorkflowChecklistItem(
                StudioWorkflowStep.COMPARISON,
                "Automatic Comparison",
                comparison?.summary?.let { "+${it.newUniversalCount} new • ${it.updatedUniversalCount} updated • ${it.conflictCount} notices" }
                    ?: "Runs automatically after import",
                isComplete = comparison != null,
                hasWarning = (comparison?.summary?.conflictCount ?: 0) > 0
            ),
            StudioWorkflowChecklistItem(
                StudioWorkflowStep.BACKUP_IMPORT,
                "Import Existing Backup",
                backup?.let { "${it.fileName} (${it.validation.universalFlagCount} flags)" } ?: "Load iBackup or Standard JSON",
                isComplete = backup?.validation?.isValid == true
            ),
            StudioWorkflowChecklistItem(
                StudioWorkflowStep.FLAG_SELECTION,
                "Select & Stage New Flags",
                "${selectedUniversalKeys.size} flags, ${selectedSubKeys.size} subs selected • ${overlay.addedCount} staged",
                isComplete = overlay.addedCount > 0 || selectedUniversalKeys.isNotEmpty() || selectedSubKeys.isNotEmpty()
            ),
            StudioWorkflowChecklistItem(
                StudioWorkflowStep.VALUE_CONFIG,
                "Configure Values",
                if (overlay.unconfiguredAddedCount > 0) "${overlay.unconfiguredAddedCount} staged entry(ies) require configuration"
                else "${overlay.modifiedExistingCount} edited • all staged configured",
                isComplete = backup != null && overlay.unconfiguredAddedCount == 0 && (overlay.addedCount > 0 || overlay.modifiedExistingCount > 0),
                hasWarning = overlay.unconfiguredAddedCount > 0
            ),
            StudioWorkflowChecklistItem(
                StudioWorkflowStep.PREVIEW_REVIEW,
                "Validate & Preview",
                exportValidation?.integrityStatusLabel ?: "Pending backup",
                isComplete = exportValidation?.canExport == true,
                hasWarning = exportValidation?.hasCriticalFailures == true
            ),
            StudioWorkflowChecklistItem(
                StudioWorkflowStep.EXPORT,
                "Export & Verify",
                lastVerification?.summaryMessage ?: "Ready to export ${exportFormat.defaultExtension.uppercase(Locale.US)}",
                isComplete = lastVerification?.success == true
            )
        )
        return copy(workflowChecklist = items)
    }
}
