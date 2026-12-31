package com.example.viewmodel

import android.app.Application
import android.content.Intent
import android.database.ContentObserver
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.FileObserver
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.filemanager.FileManagerFormatIntelligence
import com.example.data.filemanager.FileManagerPermissionHelper
import com.example.data.filemanager.FileManagerStorageEngine
import com.example.data.filemanager.FileManagerStore
import com.example.data.filemanager.StorageAccessLevel
import com.example.data.filemanager.StorageAccessStatus
import com.example.model.FmArchiveEntry
import com.example.model.FmBatchRenameRule
import com.example.model.FmBreadcrumb
import com.example.model.FmCategory
import com.example.model.FmCategoryBreakdown
import com.example.model.FmConflictPolicy
import com.example.model.FmFileInspection
import com.example.model.FmFolderMeta
import com.example.model.FmItem
import com.example.model.FmOrgRule
import com.example.model.FmPrefs
import com.example.model.FmSavedSearch
import com.example.model.FmSearchQuery
import com.example.model.FmSortDirection
import com.example.model.FmSortField
import com.example.model.FmStorageAnalysis
import com.example.model.FmStorageVolume
import com.example.model.FmTab
import com.example.model.FmTaskRecord
import com.example.model.FmTaskStatus
import com.example.model.FmTrashEntry
import com.example.model.FmUndoAction
import com.example.model.FmViewMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.Deflater

enum class FmClipboardOp { COPY, MOVE }

data class FmUiState(
    val activeTab: FmTab = FmTab.DASHBOARD,
    val prefs: FmPrefs = FmPrefs(),
    val isLocked: Boolean = false,
    val volumes: List<FmStorageVolume> = emptyList(),
    val currentPathOrUri: String = "",
    val currentIsSaf: Boolean = false,
    val breadcrumbs: List<FmBreadcrumb> = emptyList(),
    val activeCategoryFilter: FmCategory? = null,
    val currentItems: List<FmItem> = emptyList(),
    val selectedIds: Set<String> = emptySet(),
    val clipboardItems: List<FmItem> = emptyList(),
    val clipboardOp: FmClipboardOp? = null,
    val allIndexedItems: List<FmItem> = emptyList(),
    val categoryBreakdown: List<FmCategoryBreakdown> = emptyList(),
    val searchQuery: FmSearchQuery = FmSearchQuery(),
    val searchResults: List<FmItem> = emptyList(),
    val isSearching: Boolean = false,
    val savedSearches: List<FmSavedSearch> = emptyList(),
    val folderMetaMap: Map<String, FmFolderMeta> = emptyMap(),
    val inspectedFile: FmFileInspection? = null,
    val isInspecting: Boolean = false,
    val inspectedArchiveItem: FmItem? = null,
    val archiveEntries: List<FmArchiveEntry> = emptyList(),
    val storageAnalysis: FmStorageAnalysis? = null,
    val isAnalyzing: Boolean = false,
    val tasks: List<FmTaskRecord> = emptyList(),
    val undoStack: List<FmUndoAction> = emptyList(),
    val renamePresets: List<FmBatchRenameRule> = emptyList(),
    val orgRules: List<FmOrgRule> = emptyList(),
    val accessStatus: StorageAccessStatus = StorageAccessStatus(
        level = StorageAccessLevel.SAF_AND_WORKSPACE,
        hasAllFilesAccess = false,
        hasLegacyReadWrite = false,
        hasMediaImages = false,
        hasMediaVideo = false,
        hasMediaAudio = false,
        canBrowseDeviceRoot = false,
        needsAllFilesSettingsFlow = true,
        explanation = "Checking Android storage access...",
        policyNote = ""
    ),
    val quickLocations: List<FmItem> = emptyList(),
    val trashManifest: List<FmTrashEntry> = emptyList(),
    val folderSizeCache: Map<String, Pair<Int, Long>> = emptyMap(),
    val calculatedFolderResult: Triple<String, Int, Long>? = null, // name, fileCount, totalBytes
    val lastScanDurationMs: Long = 0L,
    val indexLastUpdatedMs: Long = 0L,
    val isLoading: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class FileManagerViewModel(application: Application) : AndroidViewModel(application) {

    private val ctx get() = getApplication<Application>()
    private val store = FileManagerStore(application)
    private val _state = MutableStateFlow(FmUiState())
    val state: StateFlow<FmUiState> = _state.asStateFlow()

    private val navHistory = ArrayDeque<Triple<String, Boolean, String>>() // path, isSaf, label
    private var scanJob: Job? = null
    private var searchJob: Job? = null
    private var analysisJob: Job? = null
    private var observerDebounceJob: Job? = null
    private var mediaObserver: ContentObserver? = null
    private var activeFileObserver: FileObserver? = null
    private var observedDirPath: String? = null
    private var initialized = false

    fun ensureInitialized() {
        if (initialized) return
        initialized = true
        FileManagerStorageEngine.ensureDefaultWorkspaceFolders(ctx)
        val prefs = store.loadPrefs()
        val access = FileManagerPermissionHelper.inspectStatus(ctx)
        val extRoot = runCatching { Environment.getExternalStorageDirectory() }.getOrNull()
        val startDir = if (access.canBrowseDeviceRoot && extRoot != null && extRoot.exists()) {
            extRoot.absolutePath to "Internal Storage"
        } else {
            FileManagerStorageEngine.workspaceRoot(ctx).absolutePath to "Workspace"
        }
        _state.update {
            it.copy(
                prefs = prefs,
                accessStatus = access,
                isLocked = prefs.lockEnabled && prefs.lockPinHash.isNotBlank(),
                currentPathOrUri = startDir.first,
                currentIsSaf = false,
                breadcrumbs = listOf(FmBreadcrumb(startDir.second, startDir.first, false)),
                savedSearches = store.loadSavedSearches(),
                folderMetaMap = store.loadFolderMetaMap(),
                tasks = store.loadTasks(),
                renamePresets = store.loadRenamePresets(),
                orgRules = store.loadOrgRules(),
                trashManifest = store.loadTrashManifest(),
                quickLocations = FileManagerStorageEngine.listExternalQuickLocations(ctx)
            )
        }
        registerMediaObserver()
        refreshDashboardAndListing()
    }

    /**
     * Re-checks Android storage permissions on Activity resume or after Settings return.
     * Automatically rescans & navigates to device root if access was just granted.
     */
    fun onPermissionsChanged() {
        if (!initialized) {
            ensureInitialized()
            return
        }
        val prev = _state.value.accessStatus
        val latest = FileManagerPermissionHelper.inspectStatus(ctx)
        _state.update {
            it.copy(
                accessStatus = latest,
                quickLocations = FileManagerStorageEngine.listExternalQuickLocations(ctx)
            )
        }
        val newlyGranted = (!prev.canBrowseDeviceRoot && latest.canBrowseDeviceRoot) ||
            (!prev.hasAnyMediaPermission && latest.hasAnyMediaPermission)
        if (newlyGranted) {
            if (latest.canBrowseDeviceRoot) {
                val extRoot = runCatching { Environment.getExternalStorageDirectory() }.getOrNull()
                if (extRoot != null && _state.value.currentPathOrUri == FileManagerStorageEngine.workspaceRoot(ctx).absolutePath) {
                    _state.update {
                        it.copy(
                            currentPathOrUri = extRoot.absolutePath,
                            currentIsSaf = false,
                            breadcrumbs = listOf(FmBreadcrumb("Internal Storage", extRoot.absolutePath, false))
                        )
                    }
                }
            }
            postStatus("Storage access granted — scanning device files automatically.")
            rebuildFullIndex()
        } else if (prev.hasAllFilesAccess && !latest.hasAllFilesAccess) {
            postError("All Files Access was revoked in Android Settings. Showing limited accessible storage.")
            rebuildFullIndex()
        }
    }

    fun startLiveObservers() {
        registerMediaObserver()
        val st = _state.value
        if (!st.currentIsSaf && st.currentPathOrUri.isNotBlank()) {
            watchLocalDirectory(st.currentPathOrUri)
        }
    }

    fun stopLiveObservers() {
        stopFileObserver()
        mediaObserver?.let { obs ->
            runCatching { ctx.contentResolver.unregisterContentObserver(obs) }
        }
        mediaObserver = null
    }

    private fun registerMediaObserver() {
        if (mediaObserver != null) return
        val handler = Handler(Looper.getMainLooper())
        val obs = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                scheduleIncrementalRefresh()
            }
        }
        runCatching {
            ctx.contentResolver.registerContentObserver(
                MediaStore.Files.getContentUri("external"),
                true,
                obs
            )
            mediaObserver = obs
        }
    }

    @Suppress("DEPRECATION")
    private fun watchLocalDirectory(path: String) {
        if (observedDirPath == path && activeFileObserver != null) return
        stopFileObserver()
        val dir = File(path)
        if (!dir.exists() || !dir.isDirectory || !dir.canRead()) return
        val mask = FileObserver.CREATE or FileObserver.DELETE or FileObserver.MOVED_FROM or FileObserver.MOVED_TO
        val observer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            object : FileObserver(dir, mask) {
                override fun onEvent(event: Int, p: String?) {
                    scheduleIncrementalRefresh()
                }
            }
        } else {
            object : FileObserver(dir.absolutePath, mask) {
                override fun onEvent(event: Int, p: String?) {
                    scheduleIncrementalRefresh()
                }
            }
        }
        runCatching {
            observer.startWatching()
            activeFileObserver = observer
            observedDirPath = path
        }
    }

    private fun stopFileObserver() {
        runCatching { activeFileObserver?.stopWatching() }
        activeFileObserver = null
        observedDirPath = null
    }

    private fun scheduleIncrementalRefresh() {
        observerDebounceJob?.cancel()
        observerDebounceJob = viewModelScope.launch {
            delay(800)
            refreshActiveFolderIncremental()
        }
    }

    override fun onCleared() {
        stopLiveObservers()
        observerDebounceJob?.cancel()
        super.onCleared()
    }

    // --- Access Lock (Salted SHA-256) ---

    fun unlockWithPin(pin: String): Boolean {
        val ok = store.verifyPin(_state.value.prefs, pin)
        if (ok) {
            _state.update { it.copy(isLocked = false, errorMessage = null) }
        } else {
            _state.update { it.copy(errorMessage = "Incorrect File Manager PIN.") }
        }
        return ok
    }

    fun enablePinLock(pin: String) {
        if (pin.length < 4) {
            postError("Choose a PIN with at least 4 digits/characters.")
            return
        }
        val salt = store.generateSaltHex()
        val hash = store.hashPinWithSalt(pin, salt)
        updatePrefs { it.copy(lockEnabled = true, lockPinSalt = salt, lockPinHash = hash) }
        postStatus("File Manager screen lock enabled (protects entry; does not encrypt files).")
    }

    fun disablePinLock() {
        updatePrefs { it.copy(lockEnabled = false, lockPinSalt = "", lockPinHash = "") }
        _state.update { it.copy(isLocked = false) }
        postStatus("File Manager screen lock disabled.")
    }

    fun lockNow() {
        if (_state.value.prefs.lockEnabled && _state.value.prefs.lockPinHash.isNotBlank()) {
            _state.update { it.copy(isLocked = true) }
        }
    }

    // --- Navigation ---

    fun selectTab(tab: FmTab) {
        _state.update { it.copy(activeTab = tab, errorMessage = null) }
        if (tab == FmTab.ANALYZER && _state.value.storageAnalysis == null && !_state.value.isAnalyzing) {
            runStorageAnalysis()
        }
    }

    fun navigateToDirectory(pathOrUri: String, isSaf: Boolean, label: String, resetBreadcrumbs: Boolean = false) {
        val cur = _state.value
        if (cur.currentPathOrUri.isNotBlank() && cur.currentPathOrUri != pathOrUri) {
            navHistory.addLast(Triple(cur.currentPathOrUri, cur.currentIsSaf, cur.breadcrumbs.lastOrNull()?.label ?: "Folder"))
            if (navHistory.size > 40) navHistory.removeFirst()
        }
        val newCrumbs = if (resetBreadcrumbs) {
            listOf(FmBreadcrumb(label, pathOrUri, isSaf))
        } else {
            val existingIdx = cur.breadcrumbs.indexOfFirst { it.pathOrUri == pathOrUri }
            if (existingIdx >= 0) cur.breadcrumbs.take(existingIdx + 1)
            else cur.breadcrumbs + FmBreadcrumb(label, pathOrUri, isSaf)
        }
        updatePrefs { p ->
            p.copy(recentLocations = (listOf(pathOrUri) + p.recentLocations.filter { it != pathOrUri }).take(30))
        }
        _state.update {
            it.copy(
                activeTab = FmTab.BROWSER,
                activeCategoryFilter = null,
                currentPathOrUri = pathOrUri,
                currentIsSaf = isSaf,
                breadcrumbs = newCrumbs,
                selectedIds = emptySet(),
                errorMessage = null
            )
        }
        loadCurrentDirectory()
    }

    fun openTrash() {
        val trash = FileManagerStorageEngine.trashRoot(ctx)
        navigateToDirectory(trash.absolutePath, false, "Trash", resetBreadcrumbs = true)
    }

    fun navigateUp(): Boolean {
        val st = _state.value
        if (st.inspectedFile != null) {
            _state.update { it.copy(inspectedFile = null) }
            return true
        }
        if (st.inspectedArchiveItem != null) {
            _state.update { it.copy(inspectedArchiveItem = null, archiveEntries = emptyList()) }
            return true
        }
        if (st.selectedIds.isNotEmpty()) {
            _state.update { it.copy(selectedIds = emptySet()) }
            return true
        }
        if (st.activeTab == FmTab.BROWSER && st.activeCategoryFilter != null) {
            _state.update { it.copy(activeCategoryFilter = null) }
            loadCurrentDirectory()
            return true
        }
        if (st.activeTab == FmTab.BROWSER && st.breadcrumbs.size > 1) {
            val target = st.breadcrumbs[st.breadcrumbs.size - 2]
            _state.update {
                it.copy(
                    currentPathOrUri = target.pathOrUri,
                    currentIsSaf = target.isSafUri,
                    breadcrumbs = st.breadcrumbs.dropLast(1),
                    selectedIds = emptySet()
                )
            }
            loadCurrentDirectory()
            return true
        }
        if (st.activeTab != FmTab.DASHBOARD) {
            _state.update { it.copy(activeTab = FmTab.DASHBOARD) }
            return true
        }
        return false
    }

    fun openCategory(category: FmCategory) {
        _state.update {
            it.copy(
                activeTab = FmTab.BROWSER,
                activeCategoryFilter = category,
                selectedIds = emptySet(),
                isLoading = true,
                errorMessage = null
            )
        }
        viewModelScope.launch {
            val items = withContext(Dispatchers.IO) {
                val base = _state.value.allIndexedItems.filter { !it.isDirectory }
                val filtered = when (category) {
                    FmCategory.ALL -> base
                    FmCategory.RECENT -> base.sortedByDescending { it.lastModifiedMs }.take(_state.value.prefs.recentLimit)
                    FmCategory.DOCUMENTS -> base.filter { it.category in setOf(FmCategory.PDF, FmCategory.OFFICE, FmCategory.TEXT) }
                    FmCategory.IMAGES, FmCategory.VIDEOS, FmCategory.AUDIO, FmCategory.DOWNLOADS -> {
                        val msItems = FileManagerStorageEngine.queryMediaStoreCategory(ctx, category, limit = 400)
                        val localItems = base.filter { it.category == category }
                        (localItems + msItems).distinctBy { "${it.name}_${it.sizeBytes}" }
                    }
                    else -> base.filter { it.category == category }
                }
                sortItems(filtered, _state.value.prefs)
            }
            _state.update { it.copy(currentItems = items, isLoading = false) }
        }
    }

    fun navigateBackInHistory(): Boolean {
        val prev = navHistory.removeLastOrNull() ?: return false
        _state.update {
            it.copy(
                activeTab = FmTab.BROWSER,
                activeCategoryFilter = null,
                currentPathOrUri = prev.first,
                currentIsSaf = prev.second,
                breadcrumbs = listOf(FmBreadcrumb(prev.third, prev.first, prev.second)),
                selectedIds = emptySet()
            )
        }
        loadCurrentDirectory()
        return true
    }

    // --- SAF Folder Grants ---

    fun addSafTreeUri(uri: Uri) {
        val uriStr = uri.toString()
        runCatching {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            ctx.contentResolver.takePersistableUriPermission(uri, flags)
        }.onFailure {
            runCatching {
                ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        updatePrefs { p ->
            p.copy(safTreeUris = (listOf(uriStr) + p.safTreeUris.filter { it != uriStr }).distinct())
        }
        postStatus("Folder access granted via Android SAF.")
        refreshDashboardAndListing()
        navigateToDirectory(uriStr, isSaf = true, label = uri.lastPathSegment?.substringAfterLast(':') ?: "Folder", resetBreadcrumbs = true)
    }

    fun removeSafTreeUri(uriStr: String) {
        runCatching {
            ctx.contentResolver.releasePersistableUriPermission(
                Uri.parse(uriStr),
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
        updatePrefs { p -> p.copy(safTreeUris = p.safTreeUris.filter { it != uriStr }) }
        postStatus("Removed folder access link.")
        refreshDashboardAndListing()
    }

    fun importFileViaPicker(uri: Uri) {
        viewModelScope.launch {
            val task = startTask("Import file", "SAF Import", 1)
            val result = withContext(Dispatchers.IO) {
                val displayName = queryDisplayName(uri) ?: "imported_${System.currentTimeMillis()}"
                val destDir = if (!_state.value.currentIsSaf && _state.value.currentPathOrUri.isNotBlank()) {
                    File(_state.value.currentPathOrUri)
                } else {
                    File(FileManagerStorageEngine.workspaceRoot(ctx), "Downloads")
                }
                FileManagerStorageEngine.importUriToLocal(ctx, uri, displayName, destDir)
            }
            result.onSuccess { saved ->
                finishTask(task, FmTaskStatus.COMPLETED, 1, 0, "Saved ${saved.name} (${FileManagerFormatIntelligence.formatBytes(saved.length())})")
                postStatus("Imported '${saved.name}'.")
                refreshDashboardAndListing()
            }.onFailure { e ->
                finishTask(task, FmTaskStatus.FAILED, 0, 1, error = e.message)
                postError("Import failed: ${e.message}")
            }
        }
    }

    // --- Refresh & Scanning ---

    fun refreshActiveFolderIncremental() {
        val st = _state.value
        if (st.activeCategoryFilter != null) {
            openCategory(st.activeCategoryFilter)
        } else {
            loadCurrentDirectory()
        }
    }

    fun rebuildFullIndex() {
        refreshDashboardAndListing()
    }

    fun refreshDashboardAndListing() {
        scanJob?.cancel()
        val prefs = _state.value.prefs
        scanJob = viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }
            val startMs = System.currentTimeMillis()
            val (access, quick, volumes, indexed, breakdown) = withContext(Dispatchers.IO) {
                val acc = FileManagerPermissionHelper.inspectStatus(ctx)
                val ql = FileManagerStorageEngine.listExternalQuickLocations(ctx)
                val vols = FileManagerStorageEngine.getStorageVolumes(ctx, prefs.safTreeUris)
                val all = FileManagerStorageEngine.scanAllAccessibleFiles(
                    context = ctx,
                    safTreeUris = prefs.safTreeUris,
                    excludedPaths = prefs.excludedIndexPaths,
                    includeHidden = prefs.showHiddenFiles,
                    maxItems = 25_000,
                    isCancelled = { scanJob?.isCancelled == true }
                )
                val files = all.filter { !it.isDirectory }
                val counts = mutableMapOf<FmCategory, Pair<Int, Long>>()
                files.forEach { f ->
                    val cur = counts[f.category] ?: (0 to 0L)
                    counts[f.category] = (cur.first + 1) to (cur.second + f.sizeBytes)
                }
                val bd = FmCategory.entries
                    .filter { it != FmCategory.ALL && it != FmCategory.RECENT }
                    .map { cat ->
                        val pair = when (cat) {
                            FmCategory.DOCUMENTS -> {
                                val sub = files.filter { it.category in setOf(FmCategory.PDF, FmCategory.OFFICE, FmCategory.TEXT) }
                                sub.size to sub.sumOf { it.sizeBytes }
                            }
                            else -> counts[cat] ?: (0 to 0L)
                        }
                        FmCategoryBreakdown(cat, pair.first, pair.second)
                    }
                ScanSnapshot(acc, ql, vols, all, bd)
            }
            val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            _state.update {
                it.copy(
                    accessStatus = access,
                    quickLocations = quick,
                    volumes = volumes,
                    allIndexedItems = indexed,
                    categoryBreakdown = breakdown,
                    lastScanDurationMs = elapsed,
                    indexLastUpdatedMs = System.currentTimeMillis(),
                    isLoading = false
                )
            }
            if (_state.value.activeCategoryFilter == null) loadCurrentDirectory()
        }
    }

    private data class ScanSnapshot(
        val access: StorageAccessStatus,
        val quickLocations: List<FmItem>,
        val volumes: List<FmStorageVolume>,
        val indexed: List<FmItem>,
        val breakdown: List<FmCategoryBreakdown>
    )

    fun loadCurrentDirectory() {
        val st = _state.value
        val showHidden = st.prefs.showHiddenFiles || st.currentPathOrUri.endsWith("/.trash")
        if (!st.currentIsSaf && st.currentPathOrUri.isNotBlank()) {
            watchLocalDirectory(st.currentPathOrUri)
        } else {
            stopFileObserver()
        }
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, errorMessage = null) }
            val res = withContext(Dispatchers.IO) {
                if (st.currentIsSaf) {
                    FileManagerStorageEngine.listSafDirectory(ctx, st.currentPathOrUri, showHidden)
                } else {
                    val dir = File(st.currentPathOrUri)
                    if (!dir.exists() || !dir.canRead()) {
                        Result.failure(IllegalStateException("Folder '${dir.name}' is not readable. Check Android storage permissions."))
                    } else {
                        Result.success(FileManagerStorageEngine.listLocalDirectory(dir, showHidden))
                    }
                }
            }
            res.onSuccess { list ->
                _state.update { it.copy(currentItems = sortItems(list, it.prefs), isLoading = false) }
            }.onFailure { err ->
                _state.update { it.copy(currentItems = emptyList(), isLoading = false, errorMessage = err.message ?: "Unable to read folder.") }
            }
        }
    }

    private fun sortItems(items: List<FmItem>, prefs: FmPrefs): List<FmItem> {
        val comp: Comparator<FmItem> = when (prefs.sortField) {
            FmSortField.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            FmSortField.TYPE -> compareBy<FmItem> { it.category.label }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            FmSortField.EXTENSION -> compareBy<FmItem, String>(String.CASE_INSENSITIVE_ORDER) { it.extension }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            FmSortField.SIZE -> compareBy<FmItem> { it.sizeBytes }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            FmSortField.MODIFIED -> compareBy<FmItem> { it.lastModifiedMs }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            FmSortField.CREATED -> compareBy<FmItem> { it.createdMs }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            FmSortField.CUSTOM -> compareByDescending<FmItem> { it.pathOrUri in prefs.pinnedPaths }
                .thenByDescending { it.pathOrUri in prefs.favoritePaths }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        }
        val directed = if (prefs.sortDirection == FmSortDirection.ASC) comp else comp.reversed()
        return if (prefs.foldersFirst) {
            items.sortedWith(compareByDescending<FmItem> { it.isDirectory }.then(directed))
        } else {
            items.sortedWith(directed)
        }
    }

    // --- Selection ---

    fun toggleSelect(item: FmItem) {
        _state.update { st ->
            val next = if (item.id in st.selectedIds) st.selectedIds - item.id else st.selectedIds + item.id
            st.copy(selectedIds = next)
        }
    }

    fun selectAll() {
        _state.update { it.copy(selectedIds = it.currentItems.map { item -> item.id }.toSet()) }
    }

    fun clearSelection() {
        _state.update { it.copy(selectedIds = emptySet()) }
    }

    fun invertSelection() {
        _state.update { st ->
            val all = st.currentItems.map { it.id }.toSet()
            st.copy(selectedIds = all - st.selectedIds)
        }
    }

    fun selectedItems(): List<FmItem> {
        val ids = _state.value.selectedIds
        return _state.value.currentItems.filter { it.id in ids }
    }

    // --- Core CRUD Operations ---

    fun createFolder(rawName: String) {
        val st = _state.value
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                FileManagerStorageEngine.createFolder(ctx, st.currentPathOrUri, st.currentIsSaf, rawName)
            }
            res.onSuccess { createdPath ->
                if (!st.currentIsSaf) {
                    pushUndo(FmUndoAction(label = "Create folder '${rawName.trim()}'", type = "CREATE_FOLDER", sourcePath = "", targetPath = createdPath))
                }
                postStatus("Created folder '${rawName.trim()}'.")
                refreshDashboardAndListing()
            }.onFailure { postError(it.message ?: "Could not create folder.") }
        }
    }

    fun createTextFile(fileName: String, content: String = "") {
        val st = _state.value
        if (st.currentIsSaf) {
            postError("Switch to MetaTools Workspace to create a new blank file directly.")
            return
        }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val clean = FileManagerFormatIntelligence.sanitizeFileName(fileName)
                    val target = FileManagerStorageEngine.uniqueChildFile(File(st.currentPathOrUri), clean)
                    FileManagerStorageEngine.writeBytesAtomic(target, content.toByteArray(Charsets.UTF_8))
                    target
                }
            }
            res.onSuccess { file ->
                pushUndo(FmUndoAction(label = "Create '${file.name}'", type = "COPY_CREATED", sourcePath = "", targetPath = file.absolutePath))
                postStatus("Created '${file.name}'.")
                refreshDashboardAndListing()
            }.onFailure { postError(it.message ?: "Could not create file.") }
        }
    }

    fun renameItem(item: FmItem, newName: String) {
        viewModelScope.launch {
            val task = startTask("Rename ${item.name}", "Rename", 1)
            val res = withContext(Dispatchers.IO) {
                FileManagerStorageEngine.renameItem(ctx, item, newName)
            }
            res.onSuccess { newPath ->
                if (!item.isSafUri) {
                    pushUndo(FmUndoAction(label = "Rename '${item.name}'", type = "RENAME", sourcePath = item.pathOrUri, targetPath = newPath))
                }
                finishTask(task, FmTaskStatus.COMPLETED, 1, 0, "Renamed to ${File(newPath).name}")
                postStatus("Renamed to '${newName.trim()}'.")
                clearSelection()
                refreshDashboardAndListing()
            }.onFailure { e ->
                finishTask(task, FmTaskStatus.FAILED, 0, 1, error = e.message)
                postError(e.message ?: "Rename failed.")
            }
        }
    }

    fun duplicateItems(items: List<FmItem>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            val task = startTask("Duplicate ${items.size} item(s)", "Duplicate", items.size)
            var ok = 0
            var fail = 0
            withContext(Dispatchers.IO) {
                val destDir = if (!_state.value.currentIsSaf) File(_state.value.currentPathOrUri) else FileManagerStorageEngine.workspaceRoot(ctx)
                items.forEach { item ->
                    val res = FileManagerStorageEngine.copyFileSafe(ctx, item, destDir, FmConflictPolicy.AUTO_RENAME)
                    if (res.isSuccess) {
                        ok++
                        pushUndo(FmUndoAction(label = "Duplicate '${item.name}'", type = "COPY_CREATED", sourcePath = item.pathOrUri, targetPath = res.getOrThrow().absolutePath))
                    } else fail++
                }
            }
            finishTask(task, if (fail == 0) FmTaskStatus.COMPLETED else FmTaskStatus.FAILED, ok, fail, "Duplicated $ok, failed $fail")
            postStatus("Duplicated $ok item(s)" + if (fail > 0) " ($fail failed)." else ".")
            clearSelection()
            refreshDashboardAndListing()
        }
    }

    fun stageClipboard(items: List<FmItem>, op: FmClipboardOp) {
        if (items.isEmpty()) return
        _state.update { it.copy(clipboardItems = items, clipboardOp = op, selectedIds = emptySet()) }
        postStatus("${items.size} item(s) ready to ${if (op == FmClipboardOp.COPY) "copy" else "move"}. Navigate to destination and tap Paste.")
    }

    fun clearClipboard() {
        _state.update { it.copy(clipboardItems = emptyList(), clipboardOp = null) }
    }

    fun pasteClipboardHere(policyOverride: FmConflictPolicy? = null) {
        val st = _state.value
        val items = st.clipboardItems
        val op = st.clipboardOp ?: return
        if (items.isEmpty()) return
        if (st.currentIsSaf) {
            postError("Paste currently writes safely to local MetaTools Workspace folders.")
            return
        }
        val destDir = File(st.currentPathOrUri)
        val policy = policyOverride ?: if (st.prefs.conflictPolicy == FmConflictPolicy.ASK) FmConflictPolicy.AUTO_RENAME else st.prefs.conflictPolicy
        viewModelScope.launch {
            val task = startTask("${if (op == FmClipboardOp.COPY) "Copy" else "Move"} ${items.size} item(s)", op.name, items.size)
            var ok = 0
            var fail = 0
            var lastErr: String? = null
            withContext(Dispatchers.IO) {
                items.forEach { item ->
                    val copyRes = FileManagerStorageEngine.copyFileSafe(ctx, item, destDir, policy)
                    if (copyRes.isSuccess) {
                        val targetFile = copyRes.getOrThrow()
                        if (op == FmClipboardOp.MOVE && !item.isSafUri) {
                            FileManagerStorageEngine.deletePermanently(ctx, item)
                        }
                        if (op == FmClipboardOp.COPY) {
                            pushUndo(FmUndoAction(label = "Copy '${item.name}'", type = "COPY_CREATED", sourcePath = item.pathOrUri, targetPath = targetFile.absolutePath))
                        }
                        ok++
                    } else {
                        fail++
                        lastErr = copyRes.exceptionOrNull()?.message
                    }
                }
            }
            finishTask(task, if (fail == 0) FmTaskStatus.COMPLETED else FmTaskStatus.FAILED, ok, fail, "$ok succeeded, $fail failed", lastErr)
            _state.update { it.copy(clipboardItems = emptyList(), clipboardOp = null) }
            postStatus("${if (op == FmClipboardOp.COPY) "Copied" else "Moved"} $ok item(s)" + if (fail > 0) " ($fail failed)." else ".")
            refreshDashboardAndListing()
        }
    }

    fun deleteItems(items: List<FmItem>, permanent: Boolean) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            val task = startTask("${if (permanent) "Delete" else "Trash"} ${items.size} item(s)", if (permanent) "Delete" else "Trash", items.size)
            var ok = 0
            var fail = 0
            val newManifestEntries = mutableListOf<FmTrashEntry>()
            val removedTrashPaths = mutableSetOf<String>()
            withContext(Dispatchers.IO) {
                items.forEach { item ->
                    if (!permanent && !item.isSafUri && !item.pathOrUri.contains("/.trash/")) {
                        val tr = FileManagerStorageEngine.moveItemToTrash(ctx, item)
                        if (tr.isSuccess) {
                            val dest = tr.getOrThrow()
                            newManifestEntries.add(
                                FmTrashEntry(
                                    trashPath = dest.absolutePath,
                                    originalPath = item.pathOrUri,
                                    name = item.name,
                                    isDirectory = item.isDirectory,
                                    sizeBytes = item.sizeBytes,
                                    deletedAtMs = System.currentTimeMillis()
                                )
                            )
                            pushUndo(FmUndoAction(label = "Trash '${item.name}'", type = "TRASH_MOVE", sourcePath = item.pathOrUri, targetPath = dest.absolutePath))
                            ok++
                        } else fail++
                    } else {
                        if (FileManagerStorageEngine.deletePermanently(ctx, item).isSuccess) {
                            removedTrashPaths.add(item.pathOrUri)
                            ok++
                        } else fail++
                    }
                }
            }
            if (newManifestEntries.isNotEmpty() || removedTrashPaths.isNotEmpty()) {
                val updated = (newManifestEntries + _state.value.trashManifest.filter { it.trashPath !in removedTrashPaths }).take(500)
                store.saveTrashManifest(updated)
                _state.update { it.copy(trashManifest = updated) }
            }
            finishTask(task, if (fail == 0) FmTaskStatus.COMPLETED else FmTaskStatus.FAILED, ok, fail, "Processed $ok item(s)")
            postStatus(if (permanent) "Permanently deleted $ok item(s)." else "Moved $ok item(s) to recoverable Trash.")
            clearSelection()
            refreshDashboardAndListing()
        }
    }

    fun restoreTrashItems(items: List<FmItem>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            var ok = 0
            var fail = 0
            val restoredTrashPaths = mutableSetOf<String>()
            val manifestByTrash = _state.value.trashManifest.associateBy { it.trashPath }
            withContext(Dispatchers.IO) {
                items.forEach { item ->
                    val entry = manifestByTrash[item.pathOrUri]
                    val origPath = entry?.originalPath
                        ?: File(FileManagerStorageEngine.workspaceRoot(ctx), "Documents/${item.name}").absolutePath
                    val res = FileManagerStorageEngine.restoreFromTrash(ctx, File(item.pathOrUri), origPath)
                    if (res.isSuccess) {
                        restoredTrashPaths.add(item.pathOrUri)
                        ok++
                    } else fail++
                }
            }
            if (restoredTrashPaths.isNotEmpty()) {
                val updated = _state.value.trashManifest.filter { it.trashPath !in restoredTrashPaths }
                store.saveTrashManifest(updated)
                _state.update { it.copy(trashManifest = updated) }
            }
            postStatus("Restored $ok item(s)" + if (fail > 0) " ($fail failed)." else ".")
            clearSelection()
            refreshDashboardAndListing()
        }
    }

    fun calculateFolderSize(item: FmItem) {
        if (!item.isDirectory || item.isSafUri) return
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                FileManagerStorageEngine.calculateFolderSize(File(item.pathOrUri))
            }
            _state.update {
                it.copy(
                    folderSizeCache = it.folderSizeCache + (item.pathOrUri to res),
                    calculatedFolderResult = Triple(item.name, res.first, res.second)
                )
            }
        }
    }

    fun dismissCalculatedFolderResult() {
        _state.update { it.copy(calculatedFolderResult = null) }
    }

    fun createFolderShortcut(item: FmItem) {
        val ok = FileManagerStorageEngine.createFolderShortcut(ctx, item).getOrDefault(false)
        if (ok) postStatus("Shortcut request sent to launcher for '${item.name}'.")
        else postError("Your launcher does not support pinned folder shortcuts.")
    }

    fun openSystemAppChooser(item: FmItem) {
        FileManagerStorageEngine.getShareableUri(ctx, item).onSuccess { uri ->
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, item.mimeType.ifBlank { "*/*" })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(viewIntent, "Open '${item.name}' with…").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { ctx.startActivity(chooser) }
                .onFailure { postError("No external app found to open '${item.name}'.") }
        }.onFailure {
            postError("Unable to share URI for '${item.name}': ${it.message}")
        }
    }

    fun isInTrash(pathOrUri: String): Boolean = pathOrUri.contains("/.trash/") || pathOrUri.endsWith("/.trash")

    fun undoLastAction() {
        val last = _state.value.undoStack.firstOrNull() ?: return
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    when (last.type) {
                        "RENAME" -> File(last.targetPath).renameTo(File(last.sourcePath))
                        "TRASH_MOVE" -> {
                            val src = File(last.targetPath)
                            val dst = File(last.sourcePath)
                            dst.parentFile?.mkdirs()
                            src.renameTo(dst)
                        }
                        "CREATE_FOLDER", "COPY_CREATED" -> File(last.targetPath).deleteRecursively()
                        "BATCH_RENAME" -> {
                            last.extraPairs.all { (orig, renamed) -> File(renamed).renameTo(File(orig)) }
                        }
                        else -> false
                    }
                }.getOrDefault(false)
            }
            _state.update { it.copy(undoStack = it.undoStack.drop(1)) }
            if (ok) postStatus("Undid: ${last.label}") else postError("Could not undo '${last.label}' (files may have changed).")
            refreshDashboardAndListing()
        }
    }

    fun applyBatchRename(items: List<FmItem>, rule: FmBatchRenameRule) {
        val preview = FileManagerStorageEngine.previewBatchRename(items, rule)
        viewModelScope.launch {
            val task = startTask("Batch rename ${preview.size} items", "Batch Rename", preview.size)
            val pairs = mutableListOf<Pair<String, String>>()
            var ok = 0
            var fail = 0
            withContext(Dispatchers.IO) {
                preview.forEach { (item, targetName) ->
                    val res = FileManagerStorageEngine.renameItem(ctx, item, targetName)
                    if (res.isSuccess) {
                        ok++
                        if (!item.isSafUri) pairs.add(item.pathOrUri to res.getOrThrow())
                    } else fail++
                }
            }
            if (pairs.isNotEmpty()) {
                pushUndo(FmUndoAction(label = "Batch rename ($ok files)", type = "BATCH_RENAME", sourcePath = "", targetPath = "", extraPairs = pairs))
            }
            finishTask(task, if (fail == 0) FmTaskStatus.COMPLETED else FmTaskStatus.FAILED, ok, fail, "Renamed $ok, failed $fail")
            postStatus("Batch renamed $ok item(s).")
            clearSelection()
            refreshDashboardAndListing()
        }
    }

    // --- Archive Operations ---

    fun createZipFromItems(items: List<FmItem>, archiveName: String, level: Int = Deflater.DEFAULT_COMPRESSION) {
        viewModelScope.launch {
            val clean = FileManagerFormatIntelligence.sanitizeFileName(archiveName).let {
                if (it.lowercase().endsWith(".zip")) it else "$it.zip"
            }
            val outDir = if (!_state.value.currentIsSaf) File(_state.value.currentPathOrUri) else File(FileManagerStorageEngine.workspaceRoot(ctx), "Archives")
            val target = FileManagerStorageEngine.uniqueChildFile(outDir, clean)
            val task = startTask("Create ${target.name}", "Compress ZIP", items.size)
            val res = withContext(Dispatchers.IO) {
                FileManagerStorageEngine.createZipArchive(ctx, items, target, level)
            }
            res.onSuccess { file ->
                finishTask(task, FmTaskStatus.COMPLETED, items.size, 0, "Saved ${file.name} (${FileManagerFormatIntelligence.formatBytes(file.length())})")
                postStatus("Created archive '${file.name}'.")
                clearSelection()
                refreshDashboardAndListing()
            }.onFailure { e ->
                finishTask(task, FmTaskStatus.FAILED, 0, items.size, error = e.message)
                postError("Archive creation failed: ${e.message}")
            }
        }
    }

    fun inspectArchive(item: FmItem) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, activeTab = FmTab.ARCHIVES, inspectedArchiveItem = item) }
            val res = withContext(Dispatchers.IO) { FileManagerStorageEngine.inspectZipEntries(ctx, item) }
            res.onSuccess { entries ->
                _state.update { it.copy(archiveEntries = entries, isLoading = false) }
            }.onFailure { e ->
                _state.update { it.copy(archiveEntries = emptyList(), isLoading = false, errorMessage = "Cannot inspect archive: ${e.message}") }
            }
        }
    }

    fun extractArchive(item: FmItem, selectedEntryNames: Set<String>? = null) {
        viewModelScope.launch {
            val stem = item.name.substringBeforeLast('.').ifBlank { "extracted" }
            val baseDest = File(FileManagerStorageEngine.workspaceRoot(ctx), "Archives")
            val destDir = FileManagerStorageEngine.uniqueChildFile(baseDest, stem)
            val task = startTask("Extract ${item.name}", "Extract ZIP", 1)
            val res = withContext(Dispatchers.IO) {
                FileManagerStorageEngine.extractZipSafely(ctx, item, destDir, selectedEntryNames)
            }
            res.onSuccess { count ->
                finishTask(task, FmTaskStatus.COMPLETED, 1, 0, "Extracted $count file(s) to ${destDir.name}")
                postStatus("Extracted $count file(s) safely to Archives/${destDir.name}.")
                refreshDashboardAndListing()
            }.onFailure { e ->
                finishTask(task, FmTaskStatus.FAILED, 0, 1, error = e.message)
                postError("Extraction blocked/failed: ${e.message}")
            }
        }
    }

    fun verifyArchive(item: FmItem) {
        viewModelScope.launch {
            val task = startTask("Verify ${item.name}", "Verify ZIP", 1)
            val res = withContext(Dispatchers.IO) { FileManagerStorageEngine.verifyZipIntegrity(ctx, item) }
            res.onSuccess { (count, bytes) ->
                val msg = "Integrity OK: $count entries (${FileManagerFormatIntelligence.formatBytes(bytes)} uncompressed)."
                finishTask(task, FmTaskStatus.COMPLETED, 1, 0, msg)
                postStatus(msg)
            }.onFailure { e ->
                finishTask(task, FmTaskStatus.FAILED, 0, 1, error = e.message)
                postError("Archive check failed: ${e.message}")
            }
        }
    }

    // --- File Inspector & Image Transform ---

    fun inspectItem(item: FmItem) {
        recordRecentFile(item.pathOrUri)
        _state.update { it.copy(isInspecting = true, errorMessage = null) }
        viewModelScope.launch {
            val info = withContext(Dispatchers.IO) { FileManagerStorageEngine.inspectFile(ctx, item) }
            _state.update { it.copy(inspectedFile = info, isInspecting = false) }
        }
    }

    fun closeInspector() {
        _state.update { it.copy(inspectedFile = null) }
    }

    fun transformImage(item: FmItem, rotateDeg: Float, maxSizePx: Int, format: Bitmap.CompressFormat, ext: String, quality: Int) {
        viewModelScope.launch {
            val destDir = File(FileManagerStorageEngine.workspaceRoot(ctx), "Images")
            val stem = item.name.substringBeforeLast('.')
            val out = FileManagerStorageEngine.uniqueChildFile(destDir, "${stem}_edited.$ext")
            val res = withContext(Dispatchers.IO) {
                FileManagerStorageEngine.transformAndSaveImage(ctx, item, out, rotateDeg, maxSizePx, format, quality)
            }
            res.onSuccess {
                postStatus("Saved copy '${it.name}' (${FileManagerFormatIntelligence.formatBytes(it.length())}). Original preserved.")
                refreshDashboardAndListing()
            }.onFailure { postError("Image transform failed: ${it.message}") }
        }
    }

    // --- Search & Discovery ---

    fun updateSearchQuery(query: FmSearchQuery) {
        _state.update { it.copy(searchQuery = query) }
        runSearch(query)
    }

    fun runSearch(query: FmSearchQuery = _state.value.searchQuery) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(180)
            _state.update { it.copy(isSearching = true) }
            val results = withContext(Dispatchers.IO) {
                val base = if (query.currentFolderOnly) _state.value.currentItems else _state.value.allIndexedItems
                val text = query.queryText.trim().lowercase()
                val tokens = text.split(Regex("\\s+")).filter { it.isNotBlank() }
                val extFilter = query.extensionFilter.trim().trimStart('.').lowercase()

                when (query.discoveryMode) {
                    "EMPTY_FOLDERS" -> base.filter { it.isDirectory && !it.isSafUri && File(it.pathOrUri).list()?.isEmpty() == true }
                    "LARGE_FILES" -> base.filter { !it.isDirectory && it.sizeBytes >= 5L * 1024L * 1024L }.sortedByDescending { it.sizeBytes }
                    "OLD_FILES" -> {
                        val cutoff = System.currentTimeMillis() - 90L * 24L * 60L * 60L * 1000L
                        base.filter { !it.isDirectory && it.lastModifiedMs in 1..cutoff }.sortedBy { it.lastModifiedMs }
                    }
                    "NO_EXT" -> base.filter { !it.isDirectory && it.extension.isEmpty() }
                    "RECENT" -> base.filter { !it.isDirectory }.sortedByDescending { it.lastModifiedMs }.take(50)
                    "DUPLICATES" -> {
                        val analysis = FileManagerStorageEngine.analyzeFiles(ctx, base)
                        analysis.duplicateGroups.flatMap { it.files }
                    }
                    else -> base.filter { item ->
                        if (query.categoryFilter != FmCategory.ALL && item.category != query.categoryFilter) return@filter false
                        if (extFilter.isNotEmpty() && !item.extension.equals(extFilter, true)) return@filter false
                        if (query.minSizeBytes > 0L && item.sizeBytes < query.minSizeBytes) return@filter false
                        if (query.maxSizeBytes > 0L && item.sizeBytes > query.maxSizeBytes) return@filter false
                        if (query.modifiedAfterMs > 0L && item.lastModifiedMs < query.modifiedAfterMs) return@filter false
                        if (query.modifiedBeforeMs > 0L && item.lastModifiedMs > query.modifiedBeforeMs) return@filter false
                        if (tokens.isEmpty()) return@filter true
                        val nameMatch = tokens.all { t ->
                            item.name.lowercase().contains(t) || item.extension.lowercase().contains(t) || item.category.label.lowercase().contains(t)
                        }
                        if (nameMatch) return@filter true
                        if (query.includeContent && !item.isDirectory && item.sizeBytes <= 512_000L &&
                            item.category in setOf(FmCategory.TEXT, FmCategory.JSON, FmCategory.XML, FmCategory.CODE, FmCategory.BACKUPS)
                        ) {
                            runCatching {
                                FileManagerStorageEngine.openInputStream(ctx, item).use { s ->
                                    val txt = s.readBytes().toString(Charsets.UTF_8).lowercase()
                                    tokens.all { txt.contains(it) }
                                }
                            }.getOrDefault(false)
                        } else false
                    }.take(300)
                }
            }
            if (query.queryText.isNotBlank()) {
                updatePrefs { p ->
                    p.copy(searchHistory = (listOf(query.queryText.trim()) + p.searchHistory.filter { it != query.queryText.trim() }).take(30))
                }
            }
            _state.update { it.copy(searchResults = results, isSearching = false) }
        }
    }

    fun saveCurrentSearch(name: String) {
        val clean = name.trim().ifBlank { "Saved Search" }
        val next = (listOf(FmSavedSearch(name = clean, query = _state.value.searchQuery)) + _state.value.savedSearches).take(50)
        store.saveSavedSearches(next)
        _state.update { it.copy(savedSearches = next) }
        postStatus("Saved search '$clean'.")
    }

    fun deleteSavedSearch(id: String) {
        val next = _state.value.savedSearches.filter { it.id != id }
        store.saveSavedSearches(next)
        _state.update { it.copy(savedSearches = next) }
    }

    // --- Storage Analysis ---

    fun runStorageAnalysis() {
        analysisJob?.cancel()
        analysisJob = viewModelScope.launch {
            _state.update { it.copy(isAnalyzing = true) }
            val task = startTask("Analyze storage & hash duplicates", "Storage Analysis", 1)
            val analysis = withContext(Dispatchers.IO) {
                FileManagerStorageEngine.analyzeFiles(ctx, _state.value.allIndexedItems, isCancelled = { analysisJob?.isCancelled == true })
            }
            finishTask(task, FmTaskStatus.COMPLETED, 1, 0, "Scanned ${analysis.totalScannedFiles} files, ${analysis.duplicateGroups.size} duplicate group(s)")
            _state.update { it.copy(storageAnalysis = analysis, isAnalyzing = false) }
        }
    }

    fun cancelAnalysis() {
        analysisJob?.cancel()
        _state.update { it.copy(isAnalyzing = false) }
    }

    // --- Pins, Favorites, Folder Meta, Rules, Prefs ---

    fun togglePin(pathOrUri: String) {
        updatePrefs { p ->
            val next = if (pathOrUri in p.pinnedPaths) p.pinnedPaths - pathOrUri else listOf(pathOrUri) + p.pinnedPaths
            p.copy(pinnedPaths = next.distinct())
        }
    }

    fun toggleFavorite(pathOrUri: String) {
        updatePrefs { p ->
            val next = if (pathOrUri in p.favoritePaths) p.favoritePaths - pathOrUri else listOf(pathOrUri) + p.favoritePaths
            p.copy(favoritePaths = next.distinct())
        }
    }

    fun saveFolderMeta(meta: FmFolderMeta) {
        val next = _state.value.folderMetaMap + (meta.pathOrUri to meta)
        store.saveFolderMeta(next)
        _state.update { it.copy(folderMetaMap = next) }
        postStatus("Folder notes updated.")
    }

    fun addOrgRule(rule: FmOrgRule) {
        val next = listOf(rule) + _state.value.orgRules
        store.saveOrgRules(next)
        _state.update { it.copy(orgRules = next) }
        postStatus("Added organization rule '${rule.name}'.")
    }

    fun deleteOrgRule(id: String) {
        val next = _state.value.orgRules.filter { it.id != id }
        store.saveOrgRules(next)
        _state.update { it.copy(orgRules = next) }
    }

    fun executeOrganizationPlan(plan: List<Pair<FmItem, String>>) {
        if (plan.isEmpty()) return
        viewModelScope.launch {
            val task = startTask("Organize ${plan.size} file(s)", "Auto Organize", plan.size)
            var ok = 0
            var fail = 0
            withContext(Dispatchers.IO) {
                val root = FileManagerStorageEngine.workspaceRoot(ctx)
                plan.forEach { (item, folderName) ->
                    val dest = File(root, folderName)
                    val res = FileManagerStorageEngine.copyFileSafe(ctx, item, dest, FmConflictPolicy.AUTO_RENAME)
                    if (res.isSuccess) {
                        if (!item.isSafUri) FileManagerStorageEngine.deletePermanently(ctx, item)
                        ok++
                    } else fail++
                }
            }
            finishTask(task, if (fail == 0) FmTaskStatus.COMPLETED else FmTaskStatus.FAILED, ok, fail, "Organized $ok file(s)")
            postStatus("Organized $ok file(s)" + if (fail > 0) " ($fail failed)." else ".")
            refreshDashboardAndListing()
        }
    }

    fun saveRenamePreset(rule: FmBatchRenameRule) {
        val next = listOf(rule) + _state.value.renamePresets.filter { it.id != rule.id }
        store.saveRenamePresets(next)
        _state.update { it.copy(renamePresets = next) }
        postStatus("Saved rename preset '${rule.name}'.")
    }

    fun clearTaskHistory() {
        val activeOnly = _state.value.tasks.filter { it.status == FmTaskStatus.RUNNING || it.status == FmTaskStatus.PENDING }
        store.saveTasks(activeOnly)
        _state.update { it.copy(tasks = activeOnly) }
        postStatus("Cleared finished task logs.")
    }

    fun clearTempShareCache() {
        viewModelScope.launch(Dispatchers.IO) {
            FileManagerStorageEngine.shareStagingRoot(ctx).listFiles()?.forEach { it.deleteRecursively() }
        }
        postStatus("Temporary share cache cleared.")
    }

    fun updateViewMode(mode: FmViewMode) = updatePrefs { it.copy(viewMode = mode) }
    fun updateSort(field: FmSortField, dir: FmSortDirection) {
        updatePrefs { it.copy(sortField = field, sortDirection = dir) }
        _state.update { it.copy(currentItems = sortItems(it.currentItems, it.prefs)) }
    }
    fun updatePrefs(transform: (FmPrefs) -> FmPrefs) {
        val next = transform(_state.value.prefs)
        store.savePrefs(next)
        _state.update { it.copy(prefs = next) }
    }

    fun dismissMessages() {
        _state.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    private fun recordRecentFile(path: String) {
        updatePrefs { p ->
            p.copy(recentFilePaths = (listOf(path) + p.recentFilePaths.filter { it != path }).take(p.recentLimit))
        }
    }

    private fun pushUndo(action: FmUndoAction) {
        _state.update { it.copy(undoStack = (listOf(action) + it.undoStack).take(30)) }
    }

    private fun startTask(title: String, opType: String, total: Int): FmTaskRecord {
        val rec = FmTaskRecord(title = title, operationType = opType, status = FmTaskStatus.RUNNING, totalItems = total)
        val next = (listOf(rec) + _state.value.tasks).take(200)
        store.saveTasks(next)
        _state.update { it.copy(tasks = next) }
        return rec
    }

    private fun finishTask(rec: FmTaskRecord, status: FmTaskStatus, ok: Int, fail: Int, detail: String = "", error: String? = null) {
        val done = rec.copy(status = status, completedItems = ok, failedItems = fail, detail = detail, errorMessage = error, finishedAtMs = System.currentTimeMillis())
        val next = _state.value.tasks.map { if (it.id == rec.id) done else it }
        store.saveTasks(next)
        _state.update { it.copy(tasks = next) }
    }

    private fun postStatus(msg: String) {
        _state.update { it.copy(statusMessage = msg, errorMessage = null) }
    }

    private fun postError(msg: String) {
        _state.update { it.copy(errorMessage = msg) }
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()
}
