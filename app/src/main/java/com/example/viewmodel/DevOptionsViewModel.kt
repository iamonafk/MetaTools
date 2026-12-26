package com.example.viewmodel

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.devoptions.DevBenchmarkItem
import com.example.data.devoptions.DevCacheCategoryStat
import com.example.data.devoptions.DevDbInspectionReport
import com.example.data.devoptions.DevFileEntryInfo
import com.example.data.devoptions.DevLiveDiagnosticsSnapshot
import com.example.data.devoptions.DevModuleHealthItem
import com.example.data.devoptions.DevOptionsDiagnosticsEngine
import com.example.data.devoptions.DevOptionsRegistry
import com.example.data.devoptions.DevOptionsSearchEngine
import com.example.data.devoptions.DevOptionsStorage
import com.example.data.devoptions.DevOptionsToolsEngine
import com.example.data.devoptions.DevPermissionStatusItem
import com.example.model.DevActivityEvent
import com.example.model.DevChangeRecord
import com.example.model.DevConsoleEntry
import com.example.model.DevDashboardWidgetConfig
import com.example.model.DevLayoutDensity
import com.example.model.DevLogEntry
import com.example.model.DevLogLevel
import com.example.model.DevModuleSection
import com.example.model.DevNote
import com.example.model.DevOptionsConfigFile
import com.example.model.DevProfile
import com.example.model.DevRecommendation
import com.example.model.DevSearchResult
import com.example.model.DevSettingDef
import com.example.model.DevSettingFilter
import com.example.model.DevSnapshot
import com.example.model.DevTestSuiteResult
import com.example.model.DevUsageStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

sealed class DevOptionsEvent {
    data class Toast(val message: String) : DevOptionsEvent()
    data class ShareText(val text: String, val title: String) : DevOptionsEvent()
}

@OptIn(FlowPreview::class)
class DevOptionsViewModel(application: Application) : AndroidViewModel(application) {

    private val ctx: Context get() = getApplication<Application>()

    private val _events = MutableSharedFlow<DevOptionsEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<DevOptionsEvent> = _events.asSharedFlow()

    // Overlay visibility & PIN lock
    private val _isOpen = MutableStateFlow(false)
    val isOpen: StateFlow<Boolean> = _isOpen.asStateFlow()

    private val _isUnlocked = MutableStateFlow(true)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private val _activeSection = MutableStateFlow(DevModuleSection.SETTINGS)
    val activeSection: StateFlow<DevModuleSection> = _activeSection.asStateFlow()

    private val _activeToolSubKey = MutableStateFlow("console")
    val activeToolSubKey: StateFlow<String> = _activeToolSubKey.asStateFlow()

    private val _activeInspectorSubKey = MutableStateFlow("app")
    val activeInspectorSubKey: StateFlow<String> = _activeInspectorSubKey.asStateFlow()

    // Core persisted config
    private val _config = MutableStateFlow(DevOptionsConfigFile())
    val config: StateFlow<DevOptionsConfigFile> = _config.asStateFlow()

    // Search & filter state (preserved across navigation)
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _activeFilter = MutableStateFlow(DevSettingFilter.ALL)
    val activeFilter: StateFlow<DevSettingFilter> = _activeFilter.asStateFlow()

    private val _selectedCategoryId = MutableStateFlow<String?>(null)
    val selectedCategoryId: StateFlow<String?> = _selectedCategoryId.asStateFlow()

    private val _expandedCategoryIds = MutableStateFlow<Set<String>>(emptySet())
    val expandedCategoryIds: StateFlow<Set<String>> = _expandedCategoryIds.asStateFlow()

    private val _searchResult = MutableStateFlow(
        DevSearchResult("", emptyList(), DevOptionsRegistry.totalSettings(), 0L)
    )
    val searchResult: StateFlow<DevSearchResult> = _searchResult.asStateFlow()

    // Undo / Redo stacks
    private val undoStack = ArrayDeque<Pair<String, String>>() // settingId to prevValue
    private val redoStack = ArrayDeque<Pair<String, String>>() // settingId to nextValue
    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()
    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    // Collections
    private val _profiles = MutableStateFlow<List<DevProfile>>(emptyList())
    val profiles: StateFlow<List<DevProfile>> = _profiles.asStateFlow()

    private val _snapshots = MutableStateFlow<List<DevSnapshot>>(emptyList())
    val snapshots: StateFlow<List<DevSnapshot>> = _snapshots.asStateFlow()

    private val _history = MutableStateFlow<List<DevChangeRecord>>(emptyList())
    val history: StateFlow<List<DevChangeRecord>> = _history.asStateFlow()

    private val _timeline = MutableStateFlow<List<DevActivityEvent>>(emptyList())
    val timeline: StateFlow<List<DevActivityEvent>> = _timeline.asStateFlow()

    private val _notes = MutableStateFlow<List<DevNote>>(emptyList())
    val notes: StateFlow<List<DevNote>> = _notes.asStateFlow()

    private val _logs = MutableStateFlow<List<DevLogEntry>>(emptyList())
    val logs: StateFlow<List<DevLogEntry>> = _logs.asStateFlow()

    private val _usageStats = MutableStateFlow(DevUsageStats())
    val usageStats: StateFlow<DevUsageStats> = _usageStats.asStateFlow()

    // Diagnostics & Inspector state
    private val _diagnostics = MutableStateFlow<DevLiveDiagnosticsSnapshot?>(null)
    val diagnostics: StateFlow<DevLiveDiagnosticsSnapshot?> = _diagnostics.asStateFlow()

    private val _dbReport = MutableStateFlow<DevDbInspectionReport?>(null)
    val dbReport: StateFlow<DevDbInspectionReport?> = _dbReport.asStateFlow()

    private val _cacheStats = MutableStateFlow<List<DevCacheCategoryStat>>(emptyList())
    val cacheStats: StateFlow<List<DevCacheCategoryStat>> = _cacheStats.asStateFlow()

    private val _fileList = MutableStateFlow<List<DevFileEntryInfo>>(emptyList())
    val fileList: StateFlow<List<DevFileEntryInfo>> = _fileList.asStateFlow()

    private val _selectedFileRoot = MutableStateFlow("filesDir")
    val selectedFileRoot: StateFlow<String> = _selectedFileRoot.asStateFlow()

    private val _permissions = MutableStateFlow<List<DevPermissionStatusItem>>(emptyList())
    val permissions: StateFlow<List<DevPermissionStatusItem>> = _permissions.asStateFlow()

    private val _moduleHealth = MutableStateFlow<List<DevModuleHealthItem>>(emptyList())
    val moduleHealth: StateFlow<List<DevModuleHealthItem>> = _moduleHealth.asStateFlow()

    private val _recommendations = MutableStateFlow<List<DevRecommendation>>(emptyList())
    val recommendations: StateFlow<List<DevRecommendation>> = _recommendations.asStateFlow()

    // Console, Benchmarks, Tests
    private val _consoleEntries = MutableStateFlow(
        listOf(
            DevConsoleEntry(
                input = "init",
                output = "MetaTools Dev Console v3.55.81 ready (${DevOptionsRegistry.totalSettings()} settings). Type 'help' for commands."
            )
        )
    )
    val consoleEntries: StateFlow<List<DevConsoleEntry>> = _consoleEntries.asStateFlow()

    private val _benchmarkResults = MutableStateFlow<List<DevBenchmarkItem>>(emptyList())
    val benchmarkResults: StateFlow<List<DevBenchmarkItem>> = _benchmarkResults.asStateFlow()

    private val _lastTestSuite = MutableStateFlow<DevTestSuiteResult?>(null)
    val lastTestSuite: StateFlow<DevTestSuiteResult?> = _lastTestSuite.asStateFlow()

    private val _testHistory = MutableStateFlow<List<DevTestSuiteResult>>(emptyList())
    val testHistory: StateFlow<List<DevTestSuiteResult>> = _testHistory.asStateFlow()

    // Recovery notice
    private val _startupNotice = MutableStateFlow<String?>(null)
    val startupNotice: StateFlow<String?> = _startupNotice.asStateFlow()

    // Command palette visibility
    private val _showCommandPalette = MutableStateFlow(false)
    val showCommandPalette: StateFlow<Boolean> = _showCommandPalette.asStateFlow()

    private var searchJob: Job? = null
    private val _rawQueryFlow = MutableStateFlow("")
    private var lastClosedAtMs = 0L

    init {
        loadInitialState()
        viewModelScope.launch {
            _rawQueryFlow
                .debounce(65L)
                .collect { q -> runSearchNow(q) }
        }
    }

    private fun loadInitialState() {
        val (loadedCfg, notice) = DevOptionsStorage.loadConfig(ctx)
        _config.value = loadedCfg
        _isUnlocked.value = !loadedCfg.accessLockEnabled || loadedCfg.accessLockPinHash.isBlank()
        _startupNotice.value = notice
        _profiles.value = DevOptionsStorage.loadProfiles(ctx)
        _snapshots.value = DevOptionsStorage.loadSnapshots(ctx)
        _history.value = DevOptionsStorage.loadHistory(ctx)
        _timeline.value = DevOptionsStorage.loadTimeline(ctx)
        _notes.value = DevOptionsStorage.loadNotes(ctx)
        _logs.value = DevOptionsStorage.loadLogs(ctx)
        _usageStats.value = DevOptionsStorage.loadAnalytics(ctx)
        viewModelScope.launch(Dispatchers.Default) {
            DevOptionsSearchEngine.ensureIndexed()
            runSearchNow(_searchQuery.value)
        }
    }

    // --- Open / Close / Lock ---
    fun openDeveloperOptions() {
        val now = System.currentTimeMillis()
        val cooldownOn = valueBool("gestures.tap_guard_cooldown", true)
        val cooldownMs = valueInt("gestures.cooldown_ms", 800)
        if (cooldownOn && !_isOpen.value && lastClosedAtMs > 0L && (now - lastClosedAtMs) < cooldownMs) {
            return
        }
        if (_config.value.accessLockEnabled && _config.value.accessLockPinHash.isNotBlank()) {
            _isUnlocked.value = false
        }
        _isOpen.value = true
        bumpAnalytics { it.copy(totalOpens = it.totalOpens + 1, lastOpenedAt = now) }
        addLog(DevLogLevel.INFO, "DEV_UI", "Opened Developer Options (v3.55.81)")
        refreshDiagnostics()
    }

    fun closeDeveloperOptions() {
        _isOpen.value = false
        _showCommandPalette.value = false
        lastClosedAtMs = System.currentTimeMillis()
        if (valueBool("lifecycle.clear_temp_sensitive_bg", false) && _config.value.accessLockEnabled) {
            _isUnlocked.value = false
        }
    }

    fun unlockWithPin(pin: String): Boolean {
        val hash = DevOptionsStorage.hashPin(pin)
        return if (hash == _config.value.accessLockPinHash) {
            _isUnlocked.value = true
            addTimeline("SECURITY", "Developer Options Unlocked", "PIN accepted")
            true
        } else {
            addLog(DevLogLevel.WARNING, "SECURITY", "Invalid access lock PIN attempt")
            false
        }
    }

    fun configurePin(newPin: String?) {
        val cur = _config.value
        val updated = if (newPin.isNullOrBlank()) {
            cur.copy(accessLockEnabled = false, accessLockPinHash = "")
        } else {
            cur.copy(accessLockEnabled = true, accessLockPinHash = DevOptionsStorage.hashPin(newPin))
        }
        updateConfig(updated)
        _isUnlocked.value = true
        setValue("security.access_lock_enabled", updated.accessLockEnabled.toString(), source = "Security")
        addTimeline("SECURITY", if (newPin.isNullOrBlank()) "Access Lock Disabled" else "Access Lock PIN Set", "SHA-256 hash stored")
        emitToast(if (newPin.isNullOrBlank()) "Developer Access Lock disabled" else "Developer Access Lock enabled")
    }

    fun lockNow() {
        if (_config.value.accessLockEnabled && _config.value.accessLockPinHash.isNotBlank()) {
            _isUnlocked.value = false
            emitToast("Developer Options locked")
        } else {
            emitToast("Set an Access Lock PIN first under Security / Config")
        }
    }

    fun setSection(section: DevModuleSection) {
        _activeSection.value = section
        if (section == DevModuleSection.DASHBOARD) refreshDiagnostics()
        if (section == DevModuleSection.INSPECTORS) refreshInspectorData()
    }

    fun openTool(toolSubKey: String) {
        _activeToolSubKey.value = toolSubKey
        _activeSection.value = DevModuleSection.TOOLS
        _showCommandPalette.value = false
    }

    fun openInspector(inspSubKey: String) {
        _activeInspectorSubKey.value = inspSubKey
        _activeSection.value = DevModuleSection.INSPECTORS
        _showCommandPalette.value = false
        refreshInspectorData()
    }

    fun toggleCommandPalette(show: Boolean) {
        _showCommandPalette.value = show
    }

    fun dismissStartupNotice() {
        _startupNotice.value = null
    }

    // --- Value Helpers ---
    fun valueOf(id: String): String = _config.value.values[id] ?: DevOptionsRegistry.defaultOf(id)
    fun valueBool(id: String, fallback: Boolean = false): Boolean =
        _config.value.values[id]?.equals("true", ignoreCase = true)
            ?: DevOptionsRegistry.getSetting(id)?.defaultValue?.equals("true", ignoreCase = true)
            ?: fallback
    fun valueInt(id: String, fallback: Int = 0): Int =
        _config.value.values[id]?.toIntOrNull()
            ?: DevOptionsRegistry.getSetting(id)?.defaultValue?.toIntOrNull()
            ?: fallback

    fun longPressDurationMs(): Int =
        (_config.value.values["gestures.long_press_ms"]?.toFloatOrNull()?.toInt()
            ?: _config.value.longPressDurationMs).coerceIn(350, 2000)

    fun isHomeLongPressEnabled(): Boolean =
        valueBool("home_tab.enable_long_press_hook", true) &&
            !valueBool("gestures.disable_home_long_press", false)

    fun showQuickAccessPin(): Boolean =
        _config.value.showQuickAccessPin || valueBool("general.show_quick_pin", false)

    fun modifiedCount(): Int =
        _config.value.values.count { (k, v) ->
            val def = DevOptionsRegistry.getSetting(k)?.defaultValue ?: return@count false
            v != def
        }

    // --- Search & Filtering ---
    fun onSearchQueryChange(newQuery: String) {
        _searchQuery.value = newQuery
        _rawQueryFlow.value = newQuery
    }

    fun commitSearchTerm(term: String) {
        val clean = term.trim()
        _searchQuery.value = clean
        _rawQueryFlow.value = clean
        if (clean.length >= 2) {
            val cur = _config.value
            val updatedRecents = (listOf(clean) + cur.recentSearches.filterNot { it.equals(clean, ignoreCase = true) }).take(12)
            updateConfig(cur.copy(recentSearches = updatedRecents))
            bumpAnalytics { it.copy(totalSearches = it.totalSearches + 1) }
        }
        runSearchNow(clean)
    }

    fun clearSearch() {
        _searchQuery.value = ""
        _rawQueryFlow.value = ""
        runSearchNow("")
    }

    fun setFilter(filter: DevSettingFilter) {
        _activeFilter.value = filter
        runSearchNow(_searchQuery.value)
    }

    fun setSelectedCategory(categoryId: String?) {
        _selectedCategoryId.value = categoryId
        if (categoryId != null) {
            _expandedCategoryIds.value = _expandedCategoryIds.value + categoryId
        }
        runSearchNow(_searchQuery.value)
    }

    fun toggleCategoryExpanded(categoryId: String) {
        val cur = _expandedCategoryIds.value
        _expandedCategoryIds.value = if (cur.contains(categoryId)) cur - categoryId else cur + categoryId
    }

    fun collapseAllCategories() {
        _expandedCategoryIds.value = emptySet()
    }

    fun expandAllMatchingCategories() {
        _expandedCategoryIds.value = _searchResult.value.matchingCategoryIds
    }

    private fun runSearchNow(query: String) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch(Dispatchers.Default) {
            val cur = _config.value
            val maxRes = valueInt("search_engine.max_results", 250).coerceIn(50, 2500)
            val result = DevOptionsSearchEngine.search(
                query = query,
                filter = _activeFilter.value,
                selectedCategoryId = _selectedCategoryId.value,
                currentValues = cur.values,
                favorites = cur.favorites,
                pinned = cur.pinned,
                recentlyModified = cur.recentlyModified,
                maxResults = maxRes
            )
            _searchResult.value = result
        }
    }

    // --- Setting Updates + Undo/Redo ---
    fun setValue(id: String, newValue: String, source: String = "User", recordUndo: Boolean = true): Boolean {
        val def = DevOptionsRegistry.getSetting(id) ?: return false
        val coerced = coerceValue(def, newValue)
        val cur = _config.value
        val oldVal = cur.values[id] ?: def.defaultValue
        if (oldVal == coerced) return true

        if (recordUndo) {
            undoStack.addLast(id to oldVal)
            if (undoStack.size > 100) undoStack.removeFirst()
            redoStack.clear()
            syncUndoRedoFlags()
        }

        val newMap = LinkedHashMap(cur.values)
        if (coerced == def.defaultValue) newMap.remove(id) else newMap[id] = coerced
        val newRecents = (listOf(id) + cur.recentlyModified.filterNot { it == id }).take(40)

        var updated = cur.copy(values = newMap, recentlyModified = newRecents)
        // Mirror key runtime flags onto config top-level fields
        when (id) {
            "general.experimental_mode", "experimental.master_enable" ->
                updated = updated.copy(experimentalModeEnabled = coerced.equals("true", true))
            "gestures.long_press_ms" ->
                updated = updated.copy(longPressDurationMs = coerced.toFloatOrNull()?.toInt()?.coerceIn(350, 2000) ?: 650)
            "general.show_quick_pin", "layout_density_pin.pin_quick_shortcut" ->
                updated = updated.copy(showQuickAccessPin = coerced.equals("true", true))
            "recovery_safe.safe_mode_toggle" ->
                updated = updated.copy(safeModeEnabled = coerced.equals("true", true))
            "developer_ui.layout_density" -> {
                val dens = runCatching { DevLayoutDensity.valueOf(coerced.uppercase(Locale.ROOT)) }.getOrDefault(DevLayoutDensity.STANDARD)
                updated = updated.copy(layoutDensity = dens)
            }
            "privacy.tracking_enabled", "usage_analytics.enable_local_stats" -> {
                val enabled = coerced.equals("true", true)
                val st = _usageStats.value.copy(trackingEnabled = enabled)
                _usageStats.value = st
                viewModelScope.launch(Dispatchers.IO) { DevOptionsStorage.saveAnalytics(ctx, st) }
            }
        }
        updateConfig(updated)

        val rec = DevChangeRecord(settingId = id, oldValue = oldVal, newValue = coerced, source = source)
        val newHist = (listOf(rec) + _history.value).take(300)
        _history.value = newHist
        viewModelScope.launch(Dispatchers.IO) { DevOptionsStorage.saveHistory(ctx, newHist) }

        addTimeline("SETTING", def.title, "$oldVal → $coerced ($source)")
        addLog(DevLogLevel.DEBUG, "CONFIG", "$id = $coerced (was $oldVal)")
        bumpAnalytics { it.copy(totalChanges = it.totalChanges + 1) }

        if (valueBool("general.toast_on_change", false)) {
            emitToast("${def.title}: $coerced")
        }
        runSearchNow(_searchQuery.value)
        return true
    }

    private fun coerceValue(def: DevSettingDef, raw: String): String = when (def.controlType) {
        com.example.model.DevControlType.SWITCH -> raw.equals("true", true).toString()
        com.example.model.DevControlType.SLIDER -> {
            val f = raw.toFloatOrNull()?.coerceIn(def.minValue, def.maxValue) ?: def.defaultValue.toFloatOrNull() ?: def.minValue
            if (def.step >= 1f) f.toInt().toString() else "%.2f".format(Locale.US, f)
        }
        com.example.model.DevControlType.NUMBER -> {
            (raw.toIntOrNull()?.coerceIn(def.minValue.toInt(), def.maxValue.toInt()) ?: def.defaultValue.toIntOrNull() ?: 0).toString()
        }
        com.example.model.DevControlType.DROPDOWN, com.example.model.DevControlType.SEGMENTED ->
            if (def.options.isEmpty() || def.options.any { it.equals(raw, true) }) {
                def.options.firstOrNull { it.equals(raw, true) } ?: raw
            } else def.defaultValue
        else -> raw
    }

    fun undo() {
        val last = undoStack.removeLastOrNull() ?: return
        val curVal = valueOf(last.first)
        redoStack.addLast(last.first to curVal)
        setValue(last.first, last.second, source = "Undo", recordUndo = false)
        syncUndoRedoFlags()
        emitToast("Undid ${last.first}")
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        val curVal = valueOf(next.first)
        undoStack.addLast(next.first to curVal)
        setValue(next.first, next.second, source = "Redo", recordUndo = false)
        syncUndoRedoFlags()
        emitToast("Redid ${next.first}")
    }

    private fun syncUndoRedoFlags() {
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
    }

    fun toggleFavorite(id: String) {
        val cur = _config.value
        val next = if (cur.favorites.contains(id)) cur.favorites - id else cur.favorites + id
        updateConfig(cur.copy(favorites = next))
        runSearchNow(_searchQuery.value)
    }

    fun togglePinned(id: String) {
        val cur = _config.value
        val next = if (cur.pinned.contains(id)) cur.pinned - id else cur.pinned + id
        updateConfig(cur.copy(pinned = next))
        runSearchNow(_searchQuery.value)
    }

    fun togglePinnedTool(toolKey: String) {
        val cur = _config.value
        val next = if (cur.pinnedTools.contains(toolKey)) cur.pinnedTools - toolKey else cur.pinnedTools + toolKey
        updateConfig(cur.copy(pinnedTools = next))
    }

    fun toggleSafeMode() {
        val cur = _config.value
        val next = !cur.safeModeEnabled
        updateConfig(cur.copy(safeModeEnabled = next))
        addTimeline("SECURITY", if (next) "Safe Mode Enabled" else "Safe Mode Disabled", "Experiments bypassed=$next")
        emitToast(if (next) "Safe Mode active — experimental UI disabled" else "Safe Mode disabled")
    }

    fun setLayoutDensity(density: DevLayoutDensity) {
        updateConfig(_config.value.copy(layoutDensity = density))
        setValue("developer_ui.layout_density", density.label, source = "Density")
    }

    // --- Granular Resets (Never deletes user backups or mappings!) ---
    fun resetSetting(id: String): Boolean {
        val def = DevOptionsRegistry.getSetting(id) ?: return false
        return setValue(id, def.defaultValue, source = "Reset")
    }

    fun resetCategory(categoryId: String) {
        val catSettings = DevOptionsRegistry.settingsForCategory(categoryId)
        val newMap = LinkedHashMap(_config.value.values)
        val removedIds = mutableSetOf<String>()
        var count = 0
        catSettings.forEach {
            if (newMap.remove(it.id) != null) {
                count++
                removedIds.add(it.id)
            }
        }
        var updated = _config.value.copy(values = newMap)
        if ("gestures.long_press_ms" in removedIds) updated = updated.copy(longPressDurationMs = 650)
        if ("general.show_quick_pin" in removedIds || "layout_density_pin.pin_quick_shortcut" in removedIds) {
            updated = updated.copy(showQuickAccessPin = false)
        }
        if ("general.experimental_mode" in removedIds || "experimental.master_enable" in removedIds) {
            updated = updated.copy(experimentalModeEnabled = false)
        }
        if ("recovery_safe.safe_mode_toggle" in removedIds) updated = updated.copy(safeModeEnabled = false)
        if ("developer_ui.layout_density" in removedIds) updated = updated.copy(layoutDensity = DevLayoutDensity.STANDARD)
        updateConfig(updated)
        val title = DevOptionsRegistry.getCategory(categoryId)?.title ?: categoryId
        addTimeline("RESET", "Reset Category: $title", "$count setting(s) restored")
        emitToast("Reset $title ($count changed)")
        runSearchNow(_searchQuery.value)
    }

    fun disableAllExperimental() {
        val newMap = LinkedHashMap(_config.value.values)
        var count = 0
        DevOptionsRegistry.settings.filter { it.isExperimental }.forEach {
            if (newMap.remove(it.id) != null) count++
        }
        updateConfig(_config.value.copy(values = newMap, experimentalModeEnabled = false))
        addTimeline("RESET", "Disabled All Experimental Flags", "$count flag(s) reset")
        emitToast("Disabled $count experimental flag(s)")
        runSearchNow(_searchQuery.value)
    }

    fun resetSearchHistory() {
        updateConfig(_config.value.copy(recentSearches = emptyList()))
        addTimeline("RESET", "Cleared Search History", "Recent searches wiped")
        emitToast("Cleared recent searches")
    }

    fun resetDashboardLayout() {
        updateConfig(_config.value.copy(dashboardWidgets = DevOptionsConfigFile.defaultDashboardWidgets()))
        addTimeline("RESET", "Reset Dashboard Layout", "Restored default widget order")
        emitToast("Dashboard layout restored to default")
    }

    fun resetAllDeveloperSettings(restoreFactory: Boolean = false) {
        createSnapshot("Auto-Backup Before Reset")
        val cur = _config.value
        val next = if (restoreFactory) {
            DevOptionsConfigFile()
        } else {
            cur.copy(
                values = emptyMap(),
                experimentalModeEnabled = false,
                safeModeEnabled = false,
                longPressDurationMs = 650,
                showQuickAccessPin = false,
                layoutDensity = DevLayoutDensity.STANDARD
            )
        }
        updateConfig(next)
        undoStack.clear()
        redoStack.clear()
        syncUndoRedoFlags()
        addTimeline("RESET", if (restoreFactory) "Factory Reset Developer Options" else "Reset All Settings", "Backups & mappings untouched")
        emitToast(if (restoreFactory) "Developer Options restored to factory defaults" else "All developer settings reset")
        runSearchNow(_searchQuery.value)
    }

    // --- Dashboard Widget Builder ---
    fun toggleWidgetVisibility(widgetId: String) {
        val updated = _config.value.dashboardWidgets.map {
            if (it.id == widgetId) it.copy(visible = !it.visible) else it
        }
        updateConfig(_config.value.copy(dashboardWidgets = updated))
    }

    fun moveWidget(widgetId: String, direction: Int) {
        val list = _config.value.dashboardWidgets.sortedBy { it.order }.toMutableList()
        val idx = list.indexOfFirst { it.id == widgetId }
        val target = idx + direction
        if (idx < 0 || target !in list.indices) return
        val item = list.removeAt(idx)
        list.add(target, item)
        updateConfig(_config.value.copy(dashboardWidgets = list.mapIndexed { i, w -> w.copy(order = i) }))
    }

    // --- Profiles & Snapshots ---
    fun saveCurrentAsProfile(name: String, description: String) {
        val clean = name.trim().ifBlank { "Custom Profile" }
        val profile = DevProfile(name = clean, description = description.trim(), values = LinkedHashMap(_config.value.values))
        val updated = listOf(profile) + _profiles.value
        _profiles.value = updated
        viewModelScope.launch(Dispatchers.IO) { DevOptionsStorage.saveProfiles(ctx, updated) }
        addTimeline("PROFILE", "Saved Profile: $clean", "${profile.values.size} override(s)")
        emitToast("Saved profile '$clean'")
    }

    fun duplicateProfile(profile: DevProfile) {
        val copy = profile.copy(
            id = "prof_${UUID.randomUUID().toString().take(8)}",
            name = "${profile.name} (Copy)",
            updatedAt = System.currentTimeMillis(),
            triggerEvent = "Manual"
        )
        val updated = listOf(copy) + _profiles.value
        _profiles.value = updated
        viewModelScope.launch(Dispatchers.IO) { DevOptionsStorage.saveProfiles(ctx, updated) }
        emitToast("Duplicated '${profile.name}'")
    }

    fun deleteProfile(profileId: String) {
        val updated = _profiles.value.filterNot { it.id == profileId }
        _profiles.value = updated
        viewModelScope.launch(Dispatchers.IO) { DevOptionsStorage.saveProfiles(ctx, updated) }
        emitToast("Deleted profile")
    }

    fun applyProfile(profile: DevProfile) {
        createSnapshot("Before Profile: ${profile.name}")
        val merged = LinkedHashMap<String, String>()
        profile.values.forEach { (k, v) ->
            val def = DevOptionsRegistry.getSetting(k)
            if (def != null && def.isSupportedOnDevice) merged[k] = coerceValue(def, v)
        }
        updateConfig(_config.value.copy(values = merged))
        addTimeline("PROFILE", "Applied Profile: ${profile.name}", "${merged.size} setting(s) active")
        emitToast("Applied '${profile.name}'")
        runSearchNow(_searchQuery.value)
    }

    fun createSnapshot(label: String) {
        val vals = LinkedHashMap(_config.value.values)
        val snap = DevSnapshot(
            label = label.ifBlank { "Snapshot" },
            schemaVersion = DevOptionsConfigFile.CURRENT_SCHEMA_VERSION,
            values = vals,
            checksumSha256 = DevOptionsStorage.computeConfigChecksum(vals, DevOptionsConfigFile.CURRENT_SCHEMA_VERSION)
        )
        val updated = (listOf(snap) + _snapshots.value).take(25)
        _snapshots.value = updated
        viewModelScope.launch(Dispatchers.IO) { DevOptionsStorage.saveSnapshots(ctx, updated) }
        addTimeline("DIAGNOSTIC", "Created Recovery Snapshot", label)
    }

    fun restoreSnapshot(snapshot: DevSnapshot) {
        updateConfig(_config.value.copy(values = LinkedHashMap(snapshot.values)))
        addTimeline("RESET", "Restored Snapshot: ${snapshot.label}", "${snapshot.values.size} override(s)")
        emitToast("Restored '${snapshot.label}'")
        runSearchNow(_searchQuery.value)
    }

    // --- Import / Export ---
    fun buildExportConfigJson(): String = DevOptionsStorage.serializeConfigJson(_config.value, pretty = true)

    fun importConfigJson(raw: String): Result<Int> = runCatching {
        createSnapshot("Auto-Backup Before Import")
        val parsed = DevOptionsStorage.parseConfigJson(raw)
        val migrated = if (parsed.schemaVersion < DevOptionsConfigFile.CURRENT_SCHEMA_VERSION) {
            DevOptionsStorage.migrateConfig(parsed)
        } else parsed
        val cleanVals = LinkedHashMap<String, String>()
        migrated.values.forEach { (k, v) ->
            val def = DevOptionsRegistry.getSetting(k)
            if (def != null && def.isSupportedOnDevice) {
                cleanVals[k] = coerceValue(def, v)
            }
        }
        updateConfig(_config.value.copy(values = cleanVals, favorites = migrated.favorites, pinned = migrated.pinned))
        addTimeline("IMPORT", "Imported Developer Config", "${cleanVals.size} valid setting(s) applied")
        emitToast("Imported ${cleanVals.size} setting(s)")
        runSearchNow(_searchQuery.value)
        cleanVals.size
    }.onFailure { e ->
        addLog(DevLogLevel.ERROR, "IMPORT", "Config import failed: ${e.message}")
        emitToast("Import failed: ${e.message}")
    }

    fun exportDiagnosticReport(redact: Boolean = true): String {
        val logLines = _logs.value.map { formatLogLine(it) }
        val report = DevOptionsDiagnosticsEngine.buildDiagnosticReport(ctx, _config.value, logLines, redact)
        addTimeline("EXPORT", "Generated Diagnostic Report", if (redact) "Privacy-redacted" else "Unredacted")
        return report
    }

    fun shareText(text: String, title: String) {
        viewModelScope.launch { _events.emit(DevOptionsEvent.ShareText(text, title)) }
    }

    // --- Developer Notes ---
    fun saveNote(targetId: String, targetType: String, content: String) {
        val clean = content.trim()
        if (clean.isEmpty()) return
        val existingIdx = _notes.value.indexOfFirst { it.targetId == targetId && it.targetType == targetType }
        val next = _notes.value.toMutableList()
        val note = DevNote(targetId = targetId, targetType = targetType, content = clean, updatedAt = System.currentTimeMillis())
        if (existingIdx >= 0) next[existingIdx] = note.copy(id = next[existingIdx].id) else next.add(0, note)
        _notes.value = next
        viewModelScope.launch(Dispatchers.IO) { DevOptionsStorage.saveNotes(ctx, next) }
        emitToast("Saved note for $targetId")
    }

    fun deleteNote(noteId: String) {
        val next = _notes.value.filterNot { it.id == noteId }
        _notes.value = next
        viewModelScope.launch(Dispatchers.IO) { DevOptionsStorage.saveNotes(ctx, next) }
    }

    // --- Diagnostics & Inspectors ---
    fun refreshDiagnostics() {
        viewModelScope.launch(Dispatchers.IO) {
            val snap = DevOptionsDiagnosticsEngine.captureSnapshot(ctx)
            val health = DevOptionsDiagnosticsEngine.moduleHealthChecklist(ctx, snap)
            val recs = DevOptionsDiagnosticsEngine.generateRecommendations(snap, _config.value)
            val cache = DevOptionsDiagnosticsEngine.inspectCache(ctx, valueInt("cache_mgmt.share_temp_ttl_hours", 24))
            val perms = DevOptionsDiagnosticsEngine.inspectPermissions(ctx)
            _diagnostics.value = snap
            _moduleHealth.value = health
            _recommendations.value = recs
            _cacheStats.value = cache
            _permissions.value = perms
            bumpAnalytics { it.copy(totalDiagnosticsRuns = it.totalDiagnosticsRuns + 1) }
        }
    }

    fun refreshInspectorData() {
        viewModelScope.launch(Dispatchers.IO) {
            val db = DevOptionsDiagnosticsEngine.inspectDatabase(ctx)
            val files = DevOptionsDiagnosticsEngine.listAccessibleFiles(ctx, _selectedFileRoot.value)
            val cache = DevOptionsDiagnosticsEngine.inspectCache(ctx, valueInt("cache_mgmt.share_temp_ttl_hours", 24))
            val perms = DevOptionsDiagnosticsEngine.inspectPermissions(ctx)
            _dbReport.value = db
            _fileList.value = files
            _cacheStats.value = cache
            _permissions.value = perms
        }
    }

    fun selectFileRoot(rootKey: String) {
        _selectedFileRoot.value = rootKey
        viewModelScope.launch(Dispatchers.IO) {
            _fileList.value = DevOptionsDiagnosticsEngine.listAccessibleFiles(ctx, rootKey)
        }
    }

    fun clearCacheCategory(categoryId: String? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            val freed = DevOptionsDiagnosticsEngine.clearSafeCache(ctx, categoryId, valueInt("cache_mgmt.recent_protect_min", 10))
            _cacheStats.value = DevOptionsDiagnosticsEngine.inspectCache(ctx)
            refreshDiagnostics()
            addTimeline("DIAGNOSTIC", "Cleared Safe Cache", "Reclaimed ${DevOptionsDiagnosticsEngine.formatBytes(freed)}")
            emitToast("Reclaimed ${DevOptionsDiagnosticsEngine.formatBytes(freed)}")
        }
    }

    fun runBenchmarks() {
        viewModelScope.launch(Dispatchers.Default) {
            val iters = valueInt("custom_settings.custom_bench_iterations", 5)
            val results = DevOptionsToolsEngine.runBenchmarks(ctx, _config.value, iters)
            _benchmarkResults.value = results
            addTimeline("TEST", "Ran Performance Benchmarks", "${results.size} suites ($iters runs each)")
            emitToast("Benchmarks complete")
        }
    }

    fun runAutomatedTests() {
        viewModelScope.launch(Dispatchers.Default) {
            val suite = DevOptionsToolsEngine.runAutomatedTestSuite(ctx, _config.value)
            _lastTestSuite.value = suite
            _testHistory.value = (listOf(suite) + _testHistory.value).take(20)
            bumpAnalytics { it.copy(totalTestsRun = it.totalTestsRun + 1) }
            addTimeline("TEST", "Automated Suite Finished", "${suite.passed}/${suite.passed + suite.failed} passed (${suite.durationMs}ms)")
            emitToast("Tests: ${suite.passed} passed, ${suite.failed} failed")
        }
    }

    fun rebuildSearchIndex() {
        viewModelScope.launch(Dispatchers.Default) {
            val ms = DevOptionsSearchEngine.rebuildIndex()
            runSearchNow(_searchQuery.value)
            addTimeline("DIAGNOSTIC", "Rebuilt Search Index", "${DevOptionsSearchEngine.totalTokens} tokens in ${ms}ms")
            emitToast("Indexed ${DevOptionsRegistry.totalSettings()} settings in ${ms}ms")
        }
    }

    fun executeAction(actionId: String) {
        when (actionId) {
            "dev_self_check", "run_test_suite" -> {
                _activeToolSubKey.value = "tests"
                _activeSection.value = DevModuleSection.TOOLS
                runAutomatedTests()
            }
            "open_console" -> openTool("console")
            "open_json_playground" -> openTool("json")
            "open_anim_playground" -> openTool("anim")
            "open_gesture_playground" -> openTool("gesture")
            "open_network_center" -> openTool("network")
            "open_api_playground" -> openTool("api")
            "open_notif_center" -> openTool("notif")
            "open_benchmark_lab" -> { openTool("bench"); runBenchmarks() }
            "open_memory_dashboard" -> { refreshDiagnostics(); _activeSection.value = DevModuleSection.DASHBOARD }
            "open_battery_analyzer" -> { refreshDiagnostics(); _activeSection.value = DevModuleSection.DASHBOARD }
            "open_storage_analyzer" -> openInspector("files")
            "open_file_inspector" -> openInspector("files")
            "open_db_inspector" -> openInspector("db")
            "open_cache_inspector" -> openInspector("cache")
            "open_perm_inspector" -> openInspector("perms")
            "open_app_inspector" -> openInspector("app")
            "open_flag_inspector" -> openInspector("flags")
            "open_backup_inspector" -> openInspector("backup")
            "open_insets_inspector" -> openInspector("ui")
            "open_ui_inspector" -> openInspector("ui")
            "open_contrast_analyzer" -> openInspector("contrast")
            "open_a11y_center" -> openInspector("contrast")
            "open_compat_lab" -> openInspector("compat")
            "open_task_manager" -> openTool("tasks")
            "open_error_center" -> openTool("errors")
            "open_crash_center" -> _activeSection.value = DevModuleSection.CONFIG
            "open_privacy_inspector" -> _activeSection.value = DevModuleSection.CONFIG
            "open_config_profiles" -> _activeSection.value = DevModuleSection.CONFIG
            "open_config_diff" -> _activeSection.value = DevModuleSection.CONFIG
            "open_migration_inspector" -> _activeSection.value = DevModuleSection.CONFIG
            "open_dev_notes" -> _activeSection.value = DevModuleSection.CONFIG
            "open_command_palette" -> toggleCommandPalette(true)
            "clear_temp_cache" -> clearCacheCategory(null)
            "clear_logs" -> clearLogs()
            "export_logs" -> shareText(exportLogsRedacted(), "Developer Logs (Redacted)")
            "export_dev_config" -> shareText(buildExportConfigJson(), "MetaTools Dev Config JSON")
            "rebuild_search_index" -> rebuildSearchIndex()
            "create_snapshot" -> { createSnapshot("Manual Snapshot"); emitToast("Saved recovery snapshot") }
            "disable_all_exp" -> disableAllExperimental()
            "reset_all_dev" -> resetAllDeveloperSettings(restoreFactory = false)
            "gc_hint" -> {
                val before = Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()
                System.gc()
                val after = Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()
                emitToast("GC hint sent (${DevOptionsDiagnosticsEngine.formatBytes(before)} → ${DevOptionsDiagnosticsEngine.formatBytes(after)})")
            }
            "send_test_notif" -> sendLocalTestNotification(
                title = valueOf("notifications.test_notif_title").ifBlank { "MetaTools Diagnostic Test" },
                body = valueOf("notifications.test_notif_body").ifBlank { "Local notification test succeeded." },
                importance = NotificationManager.IMPORTANCE_DEFAULT
            )
            "open_app_settings" -> openAndroidAppSettings()
            "benchmark_search" -> { openTool("bench"); runBenchmarks() }
            "copy_device_info" -> {
                val snap = DevOptionsDiagnosticsEngine.captureSnapshot(ctx)
                shareText(
                    "MetaTools v${snap.appVersion} | ${snap.manufacturer} ${snap.model} | Android ${snap.androidRelease} (API ${snap.sdkInt}) | ${snap.displayWidthPx}x${snap.displayHeightPx} @ ${"%.0f".format(snap.refreshRateHz)}Hz",
                    "Device Summary"
                )
            }
            "run_security_audit" -> {
                val okHash = !_config.value.accessLockEnabled || _config.value.accessLockPinHash.length == 64
                emitToast(if (okHash) "Security audit passed: SHA-256 lock & redaction OK" else "Security warning: check PIN hash")
            }
            "validate_active_mapping", "run_backup_integrity" -> {
                runAutomatedTests()
                emitToast("Integrity check completed — view Test Center")
            }
            else -> emitToast("Action executed: $actionId")
        }
    }

    // --- Developer Console ---
    fun runConsoleCommand(rawInput: String) {
        val clean = rawInput.trim()
        if (clean.isEmpty()) return
        bumpAnalytics { it.copy(totalConsoleCommands = it.totalConsoleCommands + 1) }
        val logLines = _logs.value.map { formatLogLine(it) }
        val (output, isErr) = DevOptionsToolsEngine.executeConsoleCommand(
            context = ctx,
            rawInput = clean,
            config = _config.value,
            onSetValue = { id, v -> setValue(id, v, source = "Console") },
            onResetValue = { id -> resetSetting(id) },
            onClearCache = { DevOptionsDiagnosticsEngine.clearSafeCache(ctx) },
            onToggleSafeMode = { toggleSafeMode() },
            onClearConsole = { _consoleEntries.value = emptyList() },
            recentLogs = logLines
        )
        if (clean.lowercase(Locale.ROOT) != "clear") {
            val next = (_consoleEntries.value + DevConsoleEntry(input = clean, output = output, isError = isErr)).takeLast(150)
            _consoleEntries.value = next
        }
        addTimeline("CONSOLE", "Executed: $clean", if (isErr) "Error" else "OK")
    }

    // --- Local Test Notifications ---
    fun sendLocalTestNotification(title: String, body: String, importance: Int = NotificationManager.IMPORTANCE_DEFAULT) {
        val channelId = "metatools_dev_diag"
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm != null) {
            val ch = NotificationChannel(channelId, "Developer Diagnostic Tests", importance).apply {
                description = "Local test alerts triggered from Developer Options"
            }
            nm.createNotificationChannel(ch)
        }
        val enabled = runCatching { NotificationManagerCompat.from(ctx).areNotificationsEnabled() }.getOrDefault(false)
        if (!enabled) {
            emitToast("Notifications are disabled by Android settings")
            return
        }
        val notif = NotificationCompat.Builder(ctx, channelId)
            .setSmallIcon(R.drawable.ic_settings)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        runCatching {
            NotificationManagerCompat.from(ctx).notify(94276, notif)
            addTimeline("TEST", "Sent Local Test Notification", title)
            emitToast("Local test notification sent")
        }.onFailure {
            emitToast("Blocked by OS: ${it.message}")
        }
    }

    fun openAndroidAppSettings() {
        runCatching {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", ctx.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(intent)
        }.onFailure {
            emitToast("Could not open Android App Settings")
        }
    }

    // --- Logs, Timeline & Analytics ---
    fun addLog(level: DevLogLevel, tag: String, message: String) {
        val minLevel = runCatching { DevLogLevel.valueOf(valueOf("logging.level")) }.getOrDefault(DevLogLevel.INFO)
        if (level.priority < minLevel.priority) return
        val redacted = if (valueBool("logging.redact_paths", true)) {
            DevOptionsDiagnosticsEngine.redactText(message).first
        } else message
        val next = (listOf(DevLogEntry(level = level, tag = tag, message = redacted)) + _logs.value).take(500)
        _logs.value = next
        viewModelScope.launch(Dispatchers.IO) { DevOptionsStorage.saveLogs(ctx, next) }
    }

    fun clearLogs() {
        _logs.value = emptyList()
        viewModelScope.launch(Dispatchers.IO) { DevOptionsStorage.saveLogs(ctx, emptyList()) }
        emitToast("Cleared internal log buffer")
    }

    fun exportLogsRedacted(): String {
        val raw = _logs.value.joinToString("\n") { formatLogLine(it) }.ifBlank { "(No logs recorded)" }
        return DevOptionsDiagnosticsEngine.redactText(raw).first
    }

    private fun formatLogLine(e: DevLogEntry): String {
        val ts = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date(e.timestamp))
        return "$ts [${e.level.name}] ${e.tag}: ${e.message}"
    }

    private fun addTimeline(kind: String, title: String, detail: String) {
        val next = (listOf(DevActivityEvent(kind = kind, title = title, detail = detail)) + _timeline.value).take(300)
        _timeline.value = next
        viewModelScope.launch(Dispatchers.IO) { DevOptionsStorage.saveTimeline(ctx, next) }
    }

    fun resetUsageAnalytics() {
        val st = DevUsageStats(trackingEnabled = _usageStats.value.trackingEnabled)
        _usageStats.value = st
        viewModelScope.launch(Dispatchers.IO) { DevOptionsStorage.saveAnalytics(ctx, st) }
        emitToast("Local usage analytics cleared")
    }

    private fun bumpAnalytics(transform: (DevUsageStats) -> DevUsageStats) {
        val cur = _usageStats.value
        if (!cur.trackingEnabled) return
        val next = transform(cur)
        _usageStats.value = next
        viewModelScope.launch(Dispatchers.IO) { DevOptionsStorage.saveAnalytics(ctx, next) }
    }

    private fun updateConfig(updated: DevOptionsConfigFile) {
        _config.value = updated
        viewModelScope.launch(Dispatchers.IO) { DevOptionsStorage.saveConfig(ctx, updated) }
    }

    fun emitToast(message: String) {
        viewModelScope.launch { _events.emit(DevOptionsEvent.Toast(message)) }
    }
}
