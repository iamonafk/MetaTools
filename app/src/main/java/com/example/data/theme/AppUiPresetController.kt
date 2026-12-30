package com.example.data.theme

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.model.AppUiPreset
import com.example.model.AppUiPresetSpec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File

/**
 * Isolated atomic persistence for the selected MetaTools App UI Preset.
 * Never modifies user backups, mapping files, flag states, or unrelated theme settings.
 */
object AppUiPresetStorage {
    private const val FILE_NAME = "app_ui_preset.json"
    private const val KEY_PRESET_ID = "presetId"
    private const val KEY_APPEARANCE_MODE = "appearanceMode"
    private const val KEY_UPDATED_AT = "updatedAtMs"
    private const val KEY_SCHEMA = "schemaVersion"

    fun presetFile(context: Context): File = File(context.filesDir, FILE_NAME)

    fun loadPreset(context: Context): AppUiPreset {
        val file = presetFile(context)
        if (!file.exists()) return AppUiPreset.DEFAULT
        return runCatching {
            val json = JSONObject(file.readText(Charsets.UTF_8))
            AppUiPreset.fromId(json.optString(KEY_PRESET_ID, AppUiPreset.DEFAULT.id))
        }.getOrDefault(AppUiPreset.DEFAULT)
    }

    fun loadAppearanceMode(context: Context): com.example.model.ThemeAppearanceMode {
        val file = presetFile(context)
        if (!file.exists()) return com.example.model.ThemeAppearanceMode.SYSTEM
        return runCatching {
            val json = JSONObject(file.readText(Charsets.UTF_8))
            com.example.model.ThemeAppearanceMode.fromId(
                json.optString(KEY_APPEARANCE_MODE, com.example.model.ThemeAppearanceMode.SYSTEM.id)
            )
        }.getOrDefault(com.example.model.ThemeAppearanceMode.SYSTEM)
    }

    fun saveState(
        context: Context,
        preset: AppUiPreset,
        appearanceMode: com.example.model.ThemeAppearanceMode
    ) {
        val file = presetFile(context)
        val tmp = File(context.filesDir, "$FILE_NAME.tmp")
        val payload = JSONObject().apply {
            put(KEY_SCHEMA, 2)
            put(KEY_PRESET_ID, preset.id)
            put(KEY_APPEARANCE_MODE, appearanceMode.id)
            put(KEY_UPDATED_AT, System.currentTimeMillis())
        }.toString(2)
        runCatching {
            tmp.writeText(payload, Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
        }
    }

    fun savePreset(context: Context, preset: AppUiPreset) {
        saveState(context, preset, loadAppearanceMode(context))
    }
}

/**
 * Shared reactive controller for App UI Preset & Light/Dark/System mode across the entire MetaTools app.
 * Updating [selectPreset] or [selectAppearanceMode] instantly updates every screen without a restart.
 */
object AppUiPresetController {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var appContext: Context? = null

    private val _activePreset = MutableStateFlow(AppUiPreset.DEFAULT)
    val activePreset: StateFlow<AppUiPreset> = _activePreset.asStateFlow()

    private val _appearanceMode = MutableStateFlow(com.example.model.ThemeAppearanceMode.SYSTEM)
    val appearanceMode: StateFlow<com.example.model.ThemeAppearanceMode> = _appearanceMode.asStateFlow()

    fun ensureInitialized(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        _activePreset.value = AppUiPresetStorage.loadPreset(ctx)
        _appearanceMode.value = AppUiPresetStorage.loadAppearanceMode(ctx)
    }

    fun selectPreset(preset: AppUiPreset, context: Context? = null) {
        _activePreset.value = preset
        val targetCtx = context?.applicationContext ?: appContext
        val mode = _appearanceMode.value
        if (targetCtx != null) {
            appContext = targetCtx
            scope.launch {
                AppUiPresetStorage.saveState(targetCtx, preset, mode)
            }
        }
    }

    fun selectAppearanceMode(mode: com.example.model.ThemeAppearanceMode, context: Context? = null) {
        _appearanceMode.value = mode
        val targetCtx = context?.applicationContext ?: appContext
        val preset = _activePreset.value
        if (targetCtx != null) {
            appContext = targetCtx
            scope.launch {
                AppUiPresetStorage.saveState(targetCtx, preset, mode)
            }
        }
    }

    /**
     * Synchronous save helper for unit tests and shutdown flushes.
     */
    fun selectPresetSync(preset: AppUiPreset, context: Context) {
        appContext = context.applicationContext
        _activePreset.value = preset
        AppUiPresetStorage.saveState(context.applicationContext, preset, _appearanceMode.value)
    }

    fun selectAppearanceModeSync(mode: com.example.model.ThemeAppearanceMode, context: Context) {
        appContext = context.applicationContext
        _appearanceMode.value = mode
        AppUiPresetStorage.saveState(context.applicationContext, _activePreset.value, mode)
    }

    fun resetForTest() {
        _activePreset.value = AppUiPreset.DEFAULT
        _appearanceMode.value = com.example.model.ThemeAppearanceMode.SYSTEM
    }
}

val LocalAppUiPreset = staticCompositionLocalOf { AppUiPreset.DEFAULT }
val LocalAppUiPresetSpec = staticCompositionLocalOf { AppUiPresetSpec.DEFAULT_SPEC }
val LocalThemeAppearanceMode = staticCompositionLocalOf { com.example.model.ThemeAppearanceMode.SYSTEM }
