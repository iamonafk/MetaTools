package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.theme.ThemeBitmapCache
import com.example.data.theme.ThemeColorMath
import com.example.data.theme.ThemeFontManager
import com.example.data.theme.ThemePresetCatalog
import com.example.data.theme.ThemeStorageRepository
import com.example.data.theme.ThemeCategoryId
import com.example.model.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Shared application-wide theme controller ensuring MainActivity, Settings, and all screens
 * observe identical reactive StateFlows without duplicate instances or restarts.
 */
object ThemeEngineController {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile
    private var initialized = false
    private lateinit var appContext: Context

    private val _appliedConfig = MutableStateFlow(ThemePresetCatalog.defaultBlackAndWhiteTheme())
    val appliedConfig: StateFlow<MetaThemeConfig> = _appliedConfig.asStateFlow()

    private val _draftConfig = MutableStateFlow<MetaThemeConfig?>(null)
    val draftConfig: StateFlow<MetaThemeConfig?> = _draftConfig.asStateFlow()

    private val _livePreviewEnabled = MutableStateFlow(true)
    val livePreviewEnabled: StateFlow<Boolean> = _livePreviewEnabled.asStateFlow()

    private val _activeConfig = MutableStateFlow(ThemePresetCatalog.defaultBlackAndWhiteTheme())
    val activeConfig: StateFlow<MetaThemeConfig> = _activeConfig.asStateFlow()

    private val _editingConfig = MutableStateFlow(ThemePresetCatalog.defaultBlackAndWhiteTheme())
    val editingConfig: StateFlow<MetaThemeConfig> = _editingConfig.asStateFlow()

    private val _hasUnappliedChanges = MutableStateFlow(false)
    val hasUnappliedChanges: StateFlow<Boolean> = _hasUnappliedChanges.asStateFlow()

    private fun syncDerivedFlows() {
        val applied = _appliedConfig.value
        val draft = _draftConfig.value
        val preview = _livePreviewEnabled.value
        _activeConfig.value = if (preview && draft != null) draft else applied
        _editingConfig.value = draft ?: applied
        _hasUnappliedChanges.value = (draft != null && draft != applied)
    }

    private val _savedThemes = MutableStateFlow<List<SavedCustomTheme>>(emptyList())
    val savedThemes: StateFlow<List<SavedCustomTheme>> = _savedThemes.asStateFlow()

    private val _historyEntries = MutableStateFlow<List<ThemeHistoryEntry>>(emptyList())
    val historyEntries: StateFlow<List<ThemeHistoryEntry>> = _historyEntries.asStateFlow()

    private val _recentPresetIds = MutableStateFlow<List<String>>(emptyList())
    val recentPresetIds: StateFlow<List<String>> = _recentPresetIds.asStateFlow()

    private val _deviceFonts = MutableStateFlow(ThemeFontManager.builtInFonts)
    val deviceFonts: StateFlow<List<RegisteredFontEntry>> = _deviceFonts.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _diagnostics = MutableStateFlow(ThemeDiagnosticsSnapshot())
    val diagnostics: StateFlow<ThemeDiagnosticsSnapshot> = _diagnostics.asStateFlow()

    private var diskSaveJob: Job? = null

    fun ensureInitialized(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            appContext = context.applicationContext
            initialized = true
            scope.launch {
                val loaded = ThemeStorageRepository.loadActiveTheme(appContext)
                _appliedConfig.value = loaded
                syncDerivedFlows()
                ThemeBitmapCache.updateCacheLimitMb(loaded.performance.maxBitmapCacheMb)
                ThemeFontManager.updateCacheCapacity(loaded.performance.maxFontCacheEntries)

                _savedThemes.value = ThemeStorageRepository.loadSavedThemes(appContext)
                _historyEntries.value = ThemeStorageRepository.loadHistory(appContext)
                _recentPresetIds.value = ThemeStorageRepository.loadRecentThemeIds(appContext)
                _deviceFonts.value = ThemeFontManager.discoverDeviceFonts()
                refreshDiagnostics()
            }
        }
    }

    fun startEditingSession() {
        if (_draftConfig.value == null) {
            _draftConfig.value = _appliedConfig.value
            syncDerivedFlows()
        }
    }

    fun setLivePreview(enabled: Boolean) {
        _livePreviewEnabled.value = enabled
        syncDerivedFlows()
    }

    fun updateDraft(transform: (MetaThemeConfig) -> MetaThemeConfig) {
        val current = _draftConfig.value ?: _appliedConfig.value
        val next = transform(current)
        _draftConfig.value = next
        syncDerivedFlows()
        ThemeBitmapCache.updateCacheLimitMb(next.performance.maxBitmapCacheMb)
        ThemeFontManager.updateCacheCapacity(next.performance.maxFontCacheEntries)
        refreshDiagnostics()
    }

    fun applyDraft(historyLabel: String = "Applied Theme Changes") {
        val draft = _draftConfig.value ?: return
        commitAppliedConfig(draft, historyLabel)
        _draftConfig.value = null
        syncDerivedFlows()
        _statusBanner.value = "Applied \"${draft.themeName}\""
    }

    fun cancelDraft() {
        _draftConfig.value = null
        syncDerivedFlows()
        val restored = _appliedConfig.value
        ThemeBitmapCache.updateCacheLimitMb(restored.performance.maxBitmapCacheMb)
        ThemeFontManager.updateCacheCapacity(restored.performance.maxFontCacheEntries)
        refreshDiagnostics()
        _statusBanner.value = "Discarded unapplied theme edits"
    }

    fun restoreDefaultBlackAndWhite(applyImmediately: Boolean = true) {
        val defaultTheme = ThemePresetCatalog.defaultBlackAndWhiteTheme().copy(
            fonts = editingConfig.value.fonts.copy(
                activeGlobalFontId = "system_default",
                globalFontScale = 1.0f,
                headingSizeSp = 20f,
                bodySizeSp = 14f,
                globalFontWeight = 500,
                letterSpacingSp = 0f,
                lineHeightMultiplier = 1.35f,
                slotConfigs = emptyMap()
            )
        )
        if (applyImmediately) {
            _draftConfig.value = null
            commitAppliedConfig(defaultTheme, "Restored Default Black & White")
            ThemeBitmapCache.clearAll()
        } else {
            _draftConfig.value = defaultTheme
        }
        syncDerivedFlows()
        refreshDiagnostics()
        _statusBanner.value = "Restored Default Black & White theme"
    }

    fun selectPreset(preset: ThemePresetId, preservePhotoAndFonts: Boolean = true, applyImmediately: Boolean = false) {
        val current = editingConfig.value
        val next = ThemePresetCatalog.buildPresetConfig(preset, preservePhotoAndFonts, current)
        if (applyImmediately) {
            commitAppliedConfig(next, "Preset: ${preset.displayName}")
            _draftConfig.value = null
        } else {
            _draftConfig.value = next
        }
        syncDerivedFlows()
        recordRecentPreset(preset.id)
        refreshDiagnostics()
    }

    fun applyConfigDirectly(next: MetaThemeConfig, historyLabel: String = "Theme Variant Changed") {
        _draftConfig.value = null
        commitAppliedConfig(next, historyLabel)
        refreshDiagnostics()
    }

    private fun commitAppliedConfig(next: MetaThemeConfig, historyLabel: String) {
        val prev = _appliedConfig.value
        if (prev != next) {
            pushHistoryEntry(historyLabel, prev, next.advanced.maxUndoHistoryEntries)
        }
        _appliedConfig.value = next
        syncDerivedFlows()
        if (next.performance.releaseOldBitmapsOnSwitch &&
            prev.background.globalPhoto.internalFilePath != next.background.globalPhoto.internalFilePath
        ) {
            prev.background.globalPhoto.internalFilePath?.let { ThemeBitmapCache.evictPath(it) }
        }
        scheduleDiskPersist(next, immediate = true)
        refreshDiagnostics()
    }

    private fun scheduleDiskPersist(config: MetaThemeConfig, immediate: Boolean = false) {
        if (!::appContext.isInitialized) return
        diskSaveJob?.cancel()
        diskSaveJob = scope.launch {
            if (!immediate) {
                delay(config.performance.debounceDiskPersistMs.coerceIn(50L, 1500L))
            }
            ThemeStorageRepository.saveActiveTheme(appContext, config)
        }
    }

    private fun pushHistoryEntry(label: String, snapshot: MetaThemeConfig, maxEntries: Int) {
        val entry = ThemeHistoryEntry(
            id = UUID.randomUUID().toString(),
            label = label,
            timestampMs = System.currentTimeMillis(),
            config = snapshot
        )
        val updated = (listOf(entry) + _historyEntries.value).take(maxEntries.coerceIn(5, 50))
        _historyEntries.value = updated
        if (::appContext.isInitialized) {
            scope.launch { ThemeStorageRepository.saveHistory(appContext, updated) }
        }
    }

    private fun recordRecentPreset(presetId: String) {
        val updated = (listOf(presetId) + _recentPresetIds.value.filterNot { it == presetId }).take(10)
        _recentPresetIds.value = updated
        if (::appContext.isInitialized) {
            scope.launch { ThemeStorageRepository.saveRecentThemeIds(appContext, updated) }
        }
    }

    fun restoreHistoryEntry(entryId: String) {
        val target = _historyEntries.value.firstOrNull { it.id == entryId } ?: return
        _draftConfig.value = target.config
        syncDerivedFlows()
        _statusBanner.value = "Loaded history snapshot (${target.label}) into preview"
        refreshDiagnostics()
    }

    fun saveCurrentAsCustomTheme(name: String) {
        val cleanName = name.trim().ifBlank { "Custom Theme ${_savedThemes.value.size + 1}" }
        val cfg = editingConfig.value.copy(themeName = cleanName, presetId = ThemePresetId.CUSTOM_PRESET)
        val now = System.currentTimeMillis()
        val saved = SavedCustomTheme(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            createdAtMs = now,
            updatedAtMs = now,
            config = cfg
        )
        val updated = listOf(saved) + _savedThemes.value
        _savedThemes.value = updated
        if (::appContext.isInitialized) {
            scope.launch { ThemeStorageRepository.saveSavedThemes(appContext, updated) }
        }
        refreshDiagnostics()
        _statusBanner.value = "Saved theme \"$cleanName\""
    }

    fun renameSavedTheme(id: String, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        val updated = _savedThemes.value.map {
            if (it.id == id) it.copy(name = clean, updatedAtMs = System.currentTimeMillis(), config = it.config.copy(themeName = clean))
            else it
        }
        _savedThemes.value = updated
        if (::appContext.isInitialized) {
            scope.launch { ThemeStorageRepository.saveSavedThemes(appContext, updated) }
        }
    }

    fun duplicateSavedTheme(id: String) {
        val src = _savedThemes.value.firstOrNull { it.id == id } ?: return
        val now = System.currentTimeMillis()
        val copyItem = src.copy(
            id = UUID.randomUUID().toString(),
            name = "${src.name} Copy",
            createdAtMs = now,
            updatedAtMs = now,
            isFavorite = false,
            config = src.config.copy(themeName = "${src.name} Copy")
        )
        val updated = listOf(copyItem) + _savedThemes.value
        _savedThemes.value = updated
        if (::appContext.isInitialized) {
            scope.launch { ThemeStorageRepository.saveSavedThemes(appContext, updated) }
        }
        refreshDiagnostics()
    }

    fun deleteSavedTheme(id: String) {
        val updated = _savedThemes.value.filterNot { it.id == id }
        _savedThemes.value = updated
        if (::appContext.isInitialized) {
            scope.launch { ThemeStorageRepository.saveSavedThemes(appContext, updated) }
        }
        refreshDiagnostics()
    }

    fun toggleFavoriteSavedTheme(id: String) {
        val updated = _savedThemes.value.map {
            if (it.id == id) it.copy(isFavorite = !it.isFavorite) else it
        }
        _savedThemes.value = updated
        if (::appContext.isInitialized) {
            scope.launch { ThemeStorageRepository.saveSavedThemes(appContext, updated) }
        }
    }

    fun applySavedTheme(id: String) {
        val found = _savedThemes.value.firstOrNull { it.id == id } ?: return
        _draftConfig.value = null
        commitAppliedConfig(found.config, "Saved Theme: ${found.name}")
        _statusBanner.value = "Activated saved theme \"${found.name}\""
    }

    fun importPhoto(context: Context, uri: Uri, target: AppScreenTarget) {
        ensureInitialized(context)
        scope.launch {
            val maxMb = editingConfig.value.performance.strictFileSizeCapMb
            val result = ThemeBitmapCache.importPhotoFromUri(context, uri, maxMb)
            result.onSuccess { imported ->
                val photoCfg = PhotoTransformConfig(
                    internalFilePath = imported.internalPath,
                    sourceDisplayName = imported.displayName,
                    widthPx = imported.widthPx,
                    heightPx = imported.heightPx
                )
                updateDraft { cfg ->
                    if (target == AppScreenTarget.GLOBAL) {
                        cfg.copy(background = cfg.background.copy(globalPhoto = photoCfg))
                    } else {
                        val updatedMap = cfg.background.screenPhotos + (target to photoCfg)
                        cfg.copy(background = cfg.background.copy(screenPhotos = updatedMap))
                    }
                }
                _statusBanner.value = "Loaded photo \"${imported.displayName}\" (${target.label})"
            }.onFailure { err ->
                _statusBanner.value = "Photo error: ${err.message}"
                refreshDiagnostics()
            }
        }
    }

    fun removePhoto(context: Context, target: AppScreenTarget) {
        ensureInitialized(context)
        val current = editingConfig.value.background
        val oldPath = if (target == AppScreenTarget.GLOBAL) current.globalPhoto.internalFilePath
        else current.screenPhotos[target]?.internalFilePath

        updateDraft { cfg ->
            if (target == AppScreenTarget.GLOBAL) {
                cfg.copy(background = cfg.background.copy(globalPhoto = PhotoTransformConfig()))
            } else {
                cfg.copy(background = cfg.background.copy(screenPhotos = cfg.background.screenPhotos - target))
            }
        }
        // Only delete physical file if not referenced by appliedConfig
        val appliedPath = if (target == AppScreenTarget.GLOBAL) _appliedConfig.value.background.globalPhoto.internalFilePath
        else _appliedConfig.value.background.screenPhotos[target]?.internalFilePath
        if (oldPath != null && oldPath != appliedPath) {
            ThemeBitmapCache.deletePhotoFileIfInternal(context, oldPath)
        }
        _statusBanner.value = "Removed photo for ${target.label}"
    }

    fun importCustomFont(context: Context, uri: Uri, slot: FontSlot = FontSlot.GLOBAL) {
        ensureInitialized(context)
        scope.launch {
            val maxMb = editingConfig.value.performance.strictFontSizeCapMb
            val result = ThemeFontManager.importFontFromUri(context, uri, maxMb)
            result.onSuccess { entry ->
                updateDraft { cfg ->
                    val fonts = cfg.fonts
                    val updatedList = (listOf(entry) + fonts.importedFonts)
                    val updatedRecent = (listOf(entry.id) + fonts.recentFontIds).take(12)
                    val updatedSlots = if (slot == FontSlot.GLOBAL) fonts.slotConfigs
                    else fonts.slotConfigs + (slot to (fonts.slotConfigs[slot]?.copy(fontId = entry.id) ?: FontSlotConfig(fontId = entry.id)))
                    cfg.copy(
                        fonts = fonts.copy(
                            importedFonts = updatedList,
                            recentFontIds = updatedRecent,
                            activeGlobalFontId = if (slot == FontSlot.GLOBAL) entry.id else fonts.activeGlobalFontId,
                            slotConfigs = updatedSlots
                        )
                    )
                }
                _statusBanner.value = "Imported font \"${entry.displayName}\""
            }.onFailure { err ->
                _statusBanner.value = "Invalid font: ${err.message}"
                refreshDiagnostics()
            }
        }
    }

    fun removeImportedFont(context: Context, entry: RegisteredFontEntry) {
        ensureInitialized(context)
        ThemeFontManager.deleteImportedFontFile(context, entry)
        updateDraft { cfg ->
            val fonts = cfg.fonts
            val cleanedSlots = fonts.slotConfigs.mapValues { (_, sc) ->
                if (sc.fontId == entry.id) sc.copy(fontId = "system_default") else sc
            }
            cfg.copy(
                fonts = fonts.copy(
                    importedFonts = fonts.importedFonts.filterNot { it.id == entry.id },
                    favoriteFontIds = fonts.favoriteFontIds - entry.id,
                    recentFontIds = fonts.recentFontIds.filterNot { it == entry.id },
                    activeGlobalFontId = if (fonts.activeGlobalFontId == entry.id) "system_default" else fonts.activeGlobalFontId,
                    slotConfigs = cleanedSlots
                )
            )
        }
        _statusBanner.value = "Removed imported font \"${entry.displayName}\""
    }

    fun selectFontForSlot(fontId: String, slot: FontSlot) {
        updateDraft { cfg ->
            val f = cfg.fonts
            val recent = (listOf(fontId) + f.recentFontIds.filterNot { it == fontId }).take(12)
            if (slot == FontSlot.GLOBAL) {
                cfg.copy(fonts = f.copy(activeGlobalFontId = fontId, recentFontIds = recent))
            } else {
                val existing = f.slotConfigs[slot] ?: FontSlotConfig()
                cfg.copy(fonts = f.copy(slotConfigs = f.slotConfigs + (slot to existing.copy(fontId = fontId)), recentFontIds = recent))
            }
        }
    }

    fun toggleFavoriteFont(fontId: String) {
        updateDraft { cfg ->
            val favs = cfg.fonts.favoriteFontIds
            val next = if (fontId in favs) favs - fontId else favs + fontId
            cfg.copy(fonts = cfg.fonts.copy(favoriteFontIds = next))
        }
    }

    fun resetCategorySection(category: ThemeCategoryId) {
        val base = ThemePresetCatalog.buildPresetConfig(editingConfig.value.presetId)
        updateDraft { cfg ->
            when (category) {
                ThemeCategoryId.PRESETS -> ThemePresetCatalog.defaultBlackAndWhiteTheme()
                ThemeCategoryId.BACKGROUND -> cfg.copy(background = base.background)
                ThemeCategoryId.COLORS -> cfg.copy(colors = base.colors)
                ThemeCategoryId.FONTS -> cfg.copy(
                    fonts = FontThemeConfig(
                        importedFonts = cfg.fonts.importedFonts,
                        favoriteFontIds = cfg.fonts.favoriteFontIds
                    )
                )
                ThemeCategoryId.APP_BAR -> cfg.copy(appBar = AppBarConfig())
                ThemeCategoryId.BOTTOM_NAV -> cfg.copy(bottomNav = BottomNavConfig())
                ThemeCategoryId.CARDS -> cfg.copy(cards = CardStyleConfig())
                ThemeCategoryId.BUTTONS -> cfg.copy(buttons = ButtonStyleConfig())
                ThemeCategoryId.ICONS -> cfg.copy(icons = IconStyleConfig())
                ThemeCategoryId.DIALOGS -> cfg.copy(dialogs = DialogSheetConfig())
                ThemeCategoryId.SEARCH_UI -> cfg.copy(searchUi = SearchUiConfig())
                ThemeCategoryId.CONTROLS -> cfg.copy(controls = ControlsStyleConfig())
                ThemeCategoryId.ANIMATIONS -> cfg.copy(animations = AnimationMotionConfig())
                ThemeCategoryId.LAYOUT -> cfg.copy(layout = LayoutSpacingConfig())
                ThemeCategoryId.SYSTEM_BARS -> cfg.copy(systemBars = SystemBarConfig())
                ThemeCategoryId.ACCESSIBILITY -> cfg.copy(accessibility = AccessibilityConfig())
                ThemeCategoryId.SETTINGS_UI -> cfg.copy(settingsUi = SettingsUiConfig())
                ThemeCategoryId.ADVANCED -> cfg.copy(advanced = AdvancedThemeConfig(), screenOverrides = emptyMap())
                ThemeCategoryId.PERFORMANCE -> cfg.copy(performance = PerformanceStabilityConfig())
                ThemeCategoryId.MANAGEMENT -> cfg.copy(schedule = ThemeScheduleConfig())
            }
        }
        _statusBanner.value = "Reset ${category.title} to defaults"
    }

    fun exportActiveThemeJson(): String = ThemeStorageRepository.exportThemeJson(editingConfig.value)

    fun exportAllBackupJson(): String = ThemeStorageRepository.exportFullBackupJson(editingConfig.value, _savedThemes.value)

    fun importThemeJson(rawJson: String, applyImmediately: Boolean = false): Result<MetaThemeConfig> {
        val strict = editingConfig.value.advanced.validateJsonOnImportStrict
        val res = ThemeStorageRepository.importThemeJson(rawJson, strict)
        res.onSuccess { imported ->
            if (applyImmediately) {
                _draftConfig.value = null
                commitAppliedConfig(imported, "Imported JSON Theme")
            } else {
                _draftConfig.value = imported
                syncDerivedFlows()
            }
            _statusBanner.value = "Imported theme \"${imported.themeName}\""
        }.onFailure { err ->
            _statusBanner.value = "Import failed: ${err.message}"
        }
        refreshDiagnostics()
        return res
    }

    suspend fun reloadFromDisk(context: Context) {
        val loaded = ThemeStorageRepository.loadActiveTheme(context.applicationContext)
        _appliedConfig.value = loaded
        _draftConfig.value = null
        syncDerivedFlows()
        refreshDiagnostics()
    }

    fun syncAutomaticScheduleIfNeeded(isSystemDark: Boolean) {
        val current = _appliedConfig.value
        val desired = ThemeStorageRepository.evaluateAutomaticPreset(current, isSystemDark) ?: return
        val next = ThemePresetCatalog.buildPresetConfig(desired, preservePhotoAndFonts = true, current = current)
        commitAppliedConfig(next, "Auto Schedule/System Switch")
    }

    fun clearImageAndFontCaches() {
        ThemeBitmapCache.clearAll()
        ThemeFontManager.clearCache()
        refreshDiagnostics()
        _statusBanner.value = "Cleared bitmap and font memory caches"
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun refreshDiagnostics() {
        val cfg = editingConfig.value
        val (bmpCount, bmpKb, bmpMaxKb) = ThemeBitmapCache.cacheStats()
        val fontCount = ThemeFontManager.cacheCount()
        val primaryRatio = ThemeColorMath.computeContrastRatio(cfg.colors.primaryTextColor, cfg.colors.backgroundColor)
        val secondaryRatio = ThemeColorMath.computeContrastRatio(cfg.colors.secondaryTextColor, cfg.colors.cardColor)
        val blurActive = (cfg.background.globalPhoto.internalFilePath != null && cfg.background.globalPhoto.blurEnabled) &&
            !(cfg.animations.performanceMode && cfg.performance.skipBlurWhenPerformanceMode) &&
            !cfg.accessibility.reduceBlur

        _diagnostics.value = ThemeDiagnosticsSnapshot(
            activePresetName = cfg.themeName,
            bitmapCacheCount = bmpCount,
            bitmapCacheBytesKb = bmpKb,
            bitmapCacheMaxKb = bmpMaxKb,
            fontCacheCount = fontCount,
            importedFontCount = cfg.fonts.importedFonts.size,
            savedThemeCount = _savedThemes.value.size,
            historyCount = _historyEntries.value.size,
            screenOverrideCount = cfg.screenOverrides.values.count { it.enabled },
            lastPhotoDecodeMs = ThemeBitmapCache.lastDecodeMs,
            lastFontLoadMs = ThemeFontManager.lastFontLoadMs,
            lastErrorMessage = ThemeBitmapCache.lastDecodeError ?: ThemeFontManager.lastFontError,
            primaryContrastRatio = primaryRatio,
            secondaryContrastRatio = secondaryRatio,
            performanceModeActive = cfg.animations.performanceMode,
            blurActive = blurActive
        )
    }
}

class ThemeViewModel(application: Application) : AndroidViewModel(application) {
    init {
        ThemeEngineController.ensureInitialized(application)
    }

    val appliedConfig: StateFlow<MetaThemeConfig> = ThemeEngineController.appliedConfig
    val draftConfig: StateFlow<MetaThemeConfig?> = ThemeEngineController.draftConfig
    val activeConfig: StateFlow<MetaThemeConfig> = ThemeEngineController.activeConfig
    val editingConfig: StateFlow<MetaThemeConfig> = ThemeEngineController.editingConfig
    val livePreviewEnabled: StateFlow<Boolean> = ThemeEngineController.livePreviewEnabled
    val hasUnappliedChanges: StateFlow<Boolean> = ThemeEngineController.hasUnappliedChanges
    val savedThemes: StateFlow<List<SavedCustomTheme>> = ThemeEngineController.savedThemes
    val historyEntries: StateFlow<List<ThemeHistoryEntry>> = ThemeEngineController.historyEntries
    val recentPresetIds: StateFlow<List<String>> = ThemeEngineController.recentPresetIds
    val deviceFonts: StateFlow<List<RegisteredFontEntry>> = ThemeEngineController.deviceFonts
    val statusBanner: StateFlow<String?> = ThemeEngineController.statusBanner
    val diagnostics: StateFlow<ThemeDiagnosticsSnapshot> = ThemeEngineController.diagnostics

    fun startEditing() = ThemeEngineController.startEditingSession()
    fun setLivePreview(enabled: Boolean) = ThemeEngineController.setLivePreview(enabled)
    fun updateDraft(block: (MetaThemeConfig) -> MetaThemeConfig) = ThemeEngineController.updateDraft(block)
    fun applyDraft() = ThemeEngineController.applyDraft()
    fun cancelDraft() = ThemeEngineController.cancelDraft()
    fun restoreDefaultTheme() = ThemeEngineController.restoreDefaultBlackAndWhite(applyImmediately = true)
    fun selectPreset(preset: ThemePresetId, preserveMedia: Boolean = true, applyImmediately: Boolean = false) =
        ThemeEngineController.selectPreset(preset, preserveMedia, applyImmediately)

    fun importPhoto(uri: Uri, target: AppScreenTarget) =
        ThemeEngineController.importPhoto(getApplication(), uri, target)

    fun removePhoto(target: AppScreenTarget) =
        ThemeEngineController.removePhoto(getApplication(), target)

    fun importFont(uri: Uri, slot: FontSlot = FontSlot.GLOBAL) =
        ThemeEngineController.importCustomFont(getApplication(), uri, slot)

    fun removeFont(entry: RegisteredFontEntry) =
        ThemeEngineController.removeImportedFont(getApplication(), entry)

    fun selectFont(fontId: String, slot: FontSlot = FontSlot.GLOBAL) =
        ThemeEngineController.selectFontForSlot(fontId, slot)

    fun toggleFavoriteFont(fontId: String) = ThemeEngineController.toggleFavoriteFont(fontId)
    fun resetSection(category: ThemeCategoryId) = ThemeEngineController.resetCategorySection(category)

    fun saveCustomTheme(name: String) = ThemeEngineController.saveCurrentAsCustomTheme(name)
    fun renameSavedTheme(id: String, name: String) = ThemeEngineController.renameSavedTheme(id, name)
    fun duplicateSavedTheme(id: String) = ThemeEngineController.duplicateSavedTheme(id)
    fun deleteSavedTheme(id: String) = ThemeEngineController.deleteSavedTheme(id)
    fun toggleFavoriteSavedTheme(id: String) = ThemeEngineController.toggleFavoriteSavedTheme(id)
    fun applySavedTheme(id: String) = ThemeEngineController.applySavedTheme(id)
    fun restoreHistory(id: String) = ThemeEngineController.restoreHistoryEntry(id)

    fun exportThemeJson(): String = ThemeEngineController.exportActiveThemeJson()
    fun exportFullBackupJson(): String = ThemeEngineController.exportAllBackupJson()
    fun importThemeJson(raw: String, applyImmediately: Boolean = false) =
        ThemeEngineController.importThemeJson(raw, applyImmediately)

    fun clearCaches() = ThemeEngineController.clearImageAndFontCaches()
    fun dismissBanner() = ThemeEngineController.clearStatusBanner()
    fun refreshDiagnostics() = ThemeEngineController.refreshDiagnostics()
}
