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

    fun savePreset(context: Context, preset: AppUiPreset) {
        val file = presetFile(context)
        val tmp = File(context.filesDir, "$FILE_NAME.tmp")
        val payload = JSONObject().apply {
            put(KEY_SCHEMA, 1)
            put(KEY_PRESET_ID, preset.id)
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
}

/**
 * Shared reactive controller for App UI Preset selection across the entire MetaTools app.
 * Updating [selectPreset] instantly updates every screen without requiring a restart.
 */
object AppUiPresetController {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var appContext: Context? = null

    private val _activePreset = MutableStateFlow(AppUiPreset.DEFAULT)
    val activePreset: StateFlow<AppUiPreset> = _activePreset.asStateFlow()

    fun ensureInitialized(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        val loaded = AppUiPresetStorage.loadPreset(ctx)
        _activePreset.value = loaded
    }

    fun selectPreset(preset: AppUiPreset, context: Context? = null) {
        _activePreset.value = preset
        val targetCtx = context?.applicationContext ?: appContext
        if (targetCtx != null) {
            appContext = targetCtx
            scope.launch {
                AppUiPresetStorage.savePreset(targetCtx, preset)
            }
        }
    }

    /**
     * Synchronous save helper for unit tests and shutdown flushes.
     */
    fun selectPresetSync(preset: AppUiPreset, context: Context) {
        appContext = context.applicationContext
        _activePreset.value = preset
        AppUiPresetStorage.savePreset(context.applicationContext, preset)
    }

    fun resetForTest() {
        _activePreset.value = AppUiPreset.DEFAULT
    }
}

val LocalAppUiPreset = staticCompositionLocalOf { AppUiPreset.DEFAULT }
val LocalAppUiPresetSpec = staticCompositionLocalOf { AppUiPresetSpec.DEFAULT_SPEC }
