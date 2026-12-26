package com.example.data.tools

import android.content.Context
import com.example.model.AdvancedToolId
import com.example.model.BackupCatalogRecord
import com.example.model.ClipboardHistoryRecord
import com.example.model.CodeSnippetRecord
import com.example.model.CustomDashboardWidget
import com.example.model.DevNoteRecord
import com.example.model.FeatureNoteRecord
import com.example.model.FeatureTrackerRecord
import com.example.model.FlagCollectionRecord
import com.example.model.FlagPresetRecord
import com.example.model.IgVersionRecord
import com.example.model.ToolMappingSnapshotRecord
import com.example.model.ToolActivityRecord
import com.example.model.ToolsHubPreferences
import com.example.model.TrackedFeatureStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Atomic, app-private local storage for all 60 Advanced Tools records, Tools hub preferences,
 * recovery snapshots, and local activity history. Completely isolated from Mapping Source DB
 * and Direct local DB.
 */
object AdvancedToolsStore {
    private const val DIR_NAME = "advanced_tools"
    private const val SNAPSHOT_DIR = "snapshots"
    private const val FILE_PREFS = "tools_hub_prefs.json"
    private const val FILE_PRESETS = "flag_presets.json"
    private const val FILE_BACKUP_CATALOG = "backup_catalog.json"
    private const val FILE_IG_VERSIONS = "ig_versions.json"
    private const val FILE_FEATURES = "feature_tracker.json"
    private const val FILE_MC_HISTORY = "metaconfig_history.json"
    private const val FILE_FEATURE_NOTES = "feature_notes.json"
    private const val FILE_COLLECTIONS = "flag_collections.json"
    private const val FILE_CLIPBOARD = "clipboard_history.json"
    private const val FILE_NOTES = "dev_notes.json"
    private const val FILE_SNIPPETS = "code_snippets.json"
    private const val FILE_ACTIVITY = "activity_history.json"

    private val _prefsFlow = MutableStateFlow(ToolsHubPreferences())
    val prefsFlow: StateFlow<ToolsHubPreferences> = _prefsFlow.asStateFlow()

    @Volatile
    private var prefsLoaded = false

    fun baseDir(context: Context): File =
        File(context.applicationContext.filesDir, DIR_NAME).apply { mkdirs() }

    private fun snapshotsDir(context: Context): File =
        File(baseDir(context), SNAPSHOT_DIR).apply { mkdirs() }

    fun ensurePrefsLoaded(context: Context): ToolsHubPreferences {
        if (prefsLoaded) return _prefsFlow.value
        synchronized(this) {
            if (prefsLoaded) return _prefsFlow.value
            val loaded = loadPrefs(context)
            _prefsFlow.value = loaded
            prefsLoaded = true
            return loaded
        }
    }

    /**
     * Writes UTF-8 text atomically via temp file + rename, keeping a rolling `.bak` recovery snapshot.
     */
    fun writeTextAtomic(context: Context, fileName: String, content: String) {
        val target = File(baseDir(context), fileName)
        if (target.exists() && target.length() > 0L) {
            runCatching {
                val snap = File(snapshotsDir(context), "$fileName.bak")
                target.copyTo(snap, overwrite = true)
            }
        }
        val tmp = File(baseDir(context), "$fileName.tmp")
        tmp.writeText(content, Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
    }

    fun readTextSafe(context: Context, fileName: String): String? {
        val target = File(baseDir(context), fileName)
        if (!target.exists()) return null
        return runCatching { target.readText(Charsets.UTF_8) }.getOrNull()
    }

    fun restoreSnapshot(context: Context, fileName: String): Boolean {
        val snap = File(snapshotsDir(context), "$fileName.bak")
        if (!snap.exists()) return false
        return runCatching {
            snap.copyTo(File(baseDir(context), fileName), overwrite = true)
            true
        }.getOrDefault(false)
    }

    // ---- Hub Preferences ----
    fun loadPrefs(context: Context): ToolsHubPreferences {
        val raw = readTextSafe(context, FILE_PREFS) ?: return ToolsHubPreferences()
        return runCatching {
            val o = JSONObject(raw)
            val favs = o.optJSONArray("favoriteToolKeys")?.toStringList()?.toSet() ?: emptySet()
            val pins = o.optJSONArray("pinnedToolKeys")?.toStringList()?.toSet() ?: emptySet()
            val hidden = o.optJSONArray("hiddenCategoryIds")?.toStringList()?.toSet() ?: emptySet()
            val recentObj = o.optJSONObject("recentToolTimestamps")
            val recents = buildMap {
                recentObj?.keys()?.forEach { k -> put(k, recentObj.optLong(k, 0L)) }
            }
            val widgetsArr = o.optJSONArray("dashboardWidgets")
            val widgets = if (widgetsArr != null && widgetsArr.length() > 0) {
                (0 until widgetsArr.length()).map { i ->
                    val w = widgetsArr.getJSONObject(i)
                    CustomDashboardWidget(
                        id = w.optString("id"),
                        title = w.optString("title"),
                        enabled = w.optBoolean("enabled", true),
                        order = w.optInt("order", i)
                    )
                }.sortedBy { it.order }
            } else {
                CustomDashboardWidget.defaults()
            }
            ToolsHubPreferences(
                favoriteToolKeys = favs,
                pinnedToolKeys = pins,
                recentToolTimestamps = recents,
                hiddenCategoryIds = hidden,
                compactMode = o.optBoolean("compactMode", false),
                showQuickAccess = o.optBoolean("showQuickAccess", true),
                dashboardWidgets = widgets
            )
        }.getOrDefault(ToolsHubPreferences())
    }

    fun savePrefs(context: Context, prefs: ToolsHubPreferences) {
        val o = JSONObject().apply {
            put("favoriteToolKeys", JSONArray(prefs.favoriteToolKeys.toList()))
            put("pinnedToolKeys", JSONArray(prefs.pinnedToolKeys.toList()))
            put("hiddenCategoryIds", JSONArray(prefs.hiddenCategoryIds.toList()))
            put("recentToolTimestamps", JSONObject().apply {
                prefs.recentToolTimestamps.forEach { (k, v) -> put(k, v) }
            })
            put("compactMode", prefs.compactMode)
            put("showQuickAccess", prefs.showQuickAccess)
            put("dashboardWidgets", JSONArray().apply {
                prefs.dashboardWidgets.forEachIndexed { idx, w ->
                    put(JSONObject().apply {
                        put("id", w.id)
                        put("title", w.title)
                        put("enabled", w.enabled)
                        put("order", idx)
                    })
                }
            })
        }
        writeTextAtomic(context, FILE_PREFS, o.toString(2))
        _prefsFlow.value = prefs
        prefsLoaded = true
    }

    fun toggleFavorite(context: Context, tool: AdvancedToolId) {
        val cur = ensurePrefsLoaded(context)
        val next = cur.favoriteToolKeys.toMutableSet().apply {
            if (!add(tool.key)) remove(tool.key)
        }
        savePrefs(context, cur.copy(favoriteToolKeys = next))
    }

    fun togglePinned(context: Context, tool: AdvancedToolId) {
        val cur = ensurePrefsLoaded(context)
        val next = cur.pinnedToolKeys.toMutableSet().apply {
            if (!add(tool.key)) remove(tool.key)
        }
        savePrefs(context, cur.copy(pinnedToolKeys = next))
    }

    fun toggleHiddenCategory(context: Context, categoryId: String) {
        val cur = ensurePrefsLoaded(context)
        val next = cur.hiddenCategoryIds.toMutableSet().apply {
            if (!add(categoryId)) remove(categoryId)
        }
        savePrefs(context, cur.copy(hiddenCategoryIds = next))
    }

    fun setCompactMode(context: Context, compact: Boolean) {
        val cur = ensurePrefsLoaded(context)
        savePrefs(context, cur.copy(compactMode = compact))
    }

    fun setShowQuickAccess(context: Context, show: Boolean) {
        val cur = ensurePrefsLoaded(context)
        savePrefs(context, cur.copy(showQuickAccess = show))
    }

    fun updateDashboardWidgets(context: Context, widgets: List<CustomDashboardWidget>) {
        val cur = ensurePrefsLoaded(context)
        savePrefs(context, cur.copy(dashboardWidgets = widgets.mapIndexed { i, w -> w.copy(order = i) }))
    }

    fun markToolOpened(context: Context, tool: AdvancedToolId) {
        val cur = ensurePrefsLoaded(context)
        val nextRecents = cur.recentToolTimestamps.toMutableMap().apply {
            put(tool.key, System.currentTimeMillis())
        }
        // Keep latest 60
        val trimmed = nextRecents.entries.sortedByDescending { it.value }.take(60).associate { it.key to it.value }
        savePrefs(context, cur.copy(recentToolTimestamps = trimmed))
        recordActivity(context, tool.key, "Opened", tool.title)
    }

    // ---- Activity History ----
    fun recordActivity(context: Context, toolId: String, action: String, detail: String) {
        val existing = loadActivityHistory(context).toMutableList()
        existing.add(
            0,
            ToolActivityRecord(
                id = UUID.randomUUID().toString(),
                toolId = toolId,
                action = action,
                detail = detail.take(240),
                timestampMs = System.currentTimeMillis()
            )
        )
        saveActivityHistory(context, existing.take(200))
    }

    fun loadActivityHistory(context: Context): List<ToolActivityRecord> =
        readArray(context, FILE_ACTIVITY) { o ->
            ToolActivityRecord(
                id = o.optString("id"),
                toolId = o.optString("toolId"),
                action = o.optString("action"),
                detail = o.optString("detail"),
                timestampMs = o.optLong("timestampMs", 0L)
            )
        }

    fun clearActivityHistory(context: Context) {
        saveActivityHistory(context, emptyList())
    }

    private fun saveActivityHistory(context: Context, list: List<ToolActivityRecord>) {
        writeArray(context, FILE_ACTIVITY, list) { r ->
            JSONObject().apply {
                put("id", r.id); put("toolId", r.toolId); put("action", r.action)
                put("detail", r.detail); put("timestampMs", r.timestampMs)
            }
        }
    }

    // ---- Flag Presets ----
    fun loadPresets(context: Context): List<FlagPresetRecord> =
        readArray(context, FILE_PRESETS) { o ->
            FlagPresetRecord(
                id = o.optString("id"),
                name = o.optString("name"),
                description = o.optString("description"),
                tags = o.optJSONArray("tags")?.toStringList().orEmpty(),
                entriesJson = o.optString("entriesJson", "{}"),
                entryCount = o.optInt("entryCount", 0),
                updatedAtMs = o.optLong("updatedAtMs", 0L)
            )
        }

    fun savePresets(context: Context, list: List<FlagPresetRecord>) {
        writeArray(context, FILE_PRESETS, list) { r ->
            JSONObject().apply {
                put("id", r.id); put("name", r.name); put("description", r.description)
                put("tags", JSONArray(r.tags)); put("entriesJson", r.entriesJson)
                put("entryCount", r.entryCount); put("updatedAtMs", r.updatedAtMs)
            }
        }
    }

    fun restoreLastPresetsSnapshot(context: Context): Boolean = restoreSnapshot(context, FILE_PRESETS)

    // ---- Backup Organizer Catalog ----
    fun loadBackupCatalog(context: Context): List<BackupCatalogRecord> =
        readArray(context, FILE_BACKUP_CATALOG) { o ->
            BackupCatalogRecord(
                id = o.optString("id"),
                name = o.optString("name"),
                folder = o.optString("folder", "General"),
                category = o.optString("category", "Instagram"),
                version = o.optString("version"),
                tags = o.optJSONArray("tags")?.toStringList().orEmpty(),
                format = o.optString("format", "JSON"),
                sizeBytes = o.optLong("sizeBytes", 0L),
                notes = o.optString("notes"),
                isFavorite = o.optBoolean("isFavorite", false),
                updatedAtMs = o.optLong("updatedAtMs", 0L)
            )
        }

    fun saveBackupCatalog(context: Context, list: List<BackupCatalogRecord>) {
        writeArray(context, FILE_BACKUP_CATALOG, list) { r ->
            JSONObject().apply {
                put("id", r.id); put("name", r.name); put("folder", r.folder)
                put("category", r.category); put("version", r.version)
                put("tags", JSONArray(r.tags)); put("format", r.format)
                put("sizeBytes", r.sizeBytes); put("notes", r.notes)
                put("isFavorite", r.isFavorite); put("updatedAtMs", r.updatedAtMs)
            }
        }
    }

    // ---- Instagram Version Tracker ----
    fun loadIgVersions(context: Context): List<IgVersionRecord> =
        readArray(context, FILE_IG_VERSIONS) { o ->
            IgVersionRecord(
                id = o.optString("id"),
                version = o.optString("version"),
                buildCode = o.optString("buildCode"),
                channel = o.optString("channel", "Stable"),
                releaseDate = o.optString("releaseDate"),
                notes = o.optString("notes"),
                updatedAtMs = o.optLong("updatedAtMs", 0L)
            )
        }

    fun saveIgVersions(context: Context, list: List<IgVersionRecord>) {
        writeArray(context, FILE_IG_VERSIONS, list) { r ->
            JSONObject().apply {
                put("id", r.id); put("version", r.version); put("buildCode", r.buildCode)
                put("channel", r.channel); put("releaseDate", r.releaseDate)
                put("notes", r.notes); put("updatedAtMs", r.updatedAtMs)
            }
        }
    }

    // ---- Feature Tracker ----
    fun loadFeatures(context: Context): List<FeatureTrackerRecord> =
        readArray(context, FILE_FEATURES) { o ->
            FeatureTrackerRecord(
                id = o.optString("id"),
                title = o.optString("title"),
                category = o.optString("category", "General"),
                status = TrackedFeatureStatus.fromRaw(o.optString("status")),
                linkedFlag = o.optString("linkedFlag"),
                notes = o.optString("notes"),
                updatedAtMs = o.optLong("updatedAtMs", 0L)
            )
        }

    fun saveFeatures(context: Context, list: List<FeatureTrackerRecord>) {
        writeArray(context, FILE_FEATURES, list) { r ->
            JSONObject().apply {
                put("id", r.id); put("title", r.title); put("category", r.category)
                put("status", r.status.name); put("linkedFlag", r.linkedFlag)
                put("notes", r.notes); put("updatedAtMs", r.updatedAtMs)
            }
        }
    }

    // ---- MetaConfig History ----
    fun loadMappingSnapshots(context: Context): List<ToolMappingSnapshotRecord> =
        readArray(context, FILE_MC_HISTORY) { o ->
            ToolMappingSnapshotRecord(
                id = o.optString("id"),
                label = o.optString("label"),
                sourceName = o.optString("sourceName"),
                flagCount = o.optInt("flagCount", 0),
                subFlagCount = o.optInt("subFlagCount", 0),
                flagKeys = o.optJSONArray("flagKeys")?.toStringList().orEmpty(),
                createdAtMs = o.optLong("createdAtMs", 0L)
            )
        }

    fun saveMappingSnapshots(context: Context, list: List<ToolMappingSnapshotRecord>) {
        writeArray(context, FILE_MC_HISTORY, list) { r ->
            JSONObject().apply {
                put("id", r.id); put("label", r.label); put("sourceName", r.sourceName)
                put("flagCount", r.flagCount); put("subFlagCount", r.subFlagCount)
                put("flagKeys", JSONArray(r.flagKeys)); put("createdAtMs", r.createdAtMs)
            }
        }
    }

    // ---- Feature Notes ----
    fun loadFeatureNotes(context: Context): List<FeatureNoteRecord> =
        readArray(context, FILE_FEATURE_NOTES) { o ->
            FeatureNoteRecord(
                id = o.optString("id"),
                flagCode = o.optString("flagCode"),
                flagName = o.optString("flagName"),
                subFlagCode = o.optString("subFlagCode"),
                note = o.optString("note"),
                reference = o.optString("reference"),
                updatedAtMs = o.optLong("updatedAtMs", 0L)
            )
        }

    fun saveFeatureNotes(context: Context, list: List<FeatureNoteRecord>) {
        writeArray(context, FILE_FEATURE_NOTES, list) { r ->
            JSONObject().apply {
                put("id", r.id); put("flagCode", r.flagCode); put("flagName", r.flagName)
                put("subFlagCode", r.subFlagCode); put("note", r.note)
                put("reference", r.reference); put("updatedAtMs", r.updatedAtMs)
            }
        }
    }

    // ---- Flag Collections ----
    fun loadCollections(context: Context): List<FlagCollectionRecord> =
        readArray(context, FILE_COLLECTIONS) { o ->
            FlagCollectionRecord(
                id = o.optString("id"),
                name = o.optString("name"),
                description = o.optString("description"),
                items = o.optJSONArray("items")?.toStringList().orEmpty(),
                updatedAtMs = o.optLong("updatedAtMs", 0L)
            )
        }

    fun saveCollections(context: Context, list: List<FlagCollectionRecord>) {
        writeArray(context, FILE_COLLECTIONS, list) { r ->
            JSONObject().apply {
                put("id", r.id); put("name", r.name); put("description", r.description)
                put("items", JSONArray(r.items)); put("updatedAtMs", r.updatedAtMs)
            }
        }
    }

    // ---- Clipboard History ----
    fun loadClipboardHistory(context: Context): List<ClipboardHistoryRecord> =
        readArray(context, FILE_CLIPBOARD) { o ->
            ClipboardHistoryRecord(
                id = o.optString("id"),
                text = o.optString("text"),
                label = o.optString("label", "Copied Text"),
                isPinned = o.optBoolean("isPinned", false),
                isFavorite = o.optBoolean("isFavorite", false),
                capturedAtMs = o.optLong("capturedAtMs", 0L)
            )
        }

    fun saveClipboardHistory(context: Context, list: List<ClipboardHistoryRecord>) {
        writeArray(context, FILE_CLIPBOARD, list.take(100)) { r ->
            JSONObject().apply {
                put("id", r.id); put("text", r.text); put("label", r.label)
                put("isPinned", r.isPinned); put("isFavorite", r.isFavorite)
                put("capturedAtMs", r.capturedAtMs)
            }
        }
    }

    // ---- Developer Notes ----
    fun loadNotes(context: Context): List<DevNoteRecord> =
        readArray(context, FILE_NOTES) { o ->
            DevNoteRecord(
                id = o.optString("id"),
                title = o.optString("title"),
                body = o.optString("body"),
                tags = o.optJSONArray("tags")?.toStringList().orEmpty(),
                isPinned = o.optBoolean("isPinned", false),
                updatedAtMs = o.optLong("updatedAtMs", 0L)
            )
        }

    fun saveNotes(context: Context, list: List<DevNoteRecord>) {
        writeArray(context, FILE_NOTES, list) { r ->
            JSONObject().apply {
                put("id", r.id); put("title", r.title); put("body", r.body)
                put("tags", JSONArray(r.tags)); put("isPinned", r.isPinned)
                put("updatedAtMs", r.updatedAtMs)
            }
        }
    }

    // ---- Code Snippets ----
    fun loadSnippets(context: Context): List<CodeSnippetRecord> =
        readArray(context, FILE_SNIPPETS) { o ->
            CodeSnippetRecord(
                id = o.optString("id"),
                title = o.optString("title"),
                language = o.optString("language", "JSON"),
                code = o.optString("code"),
                description = o.optString("description"),
                isFavorite = o.optBoolean("isFavorite", false),
                updatedAtMs = o.optLong("updatedAtMs", 0L)
            )
        }

    fun saveSnippets(context: Context, list: List<CodeSnippetRecord>) {
        writeArray(context, FILE_SNIPPETS, list) { r ->
            JSONObject().apply {
                put("id", r.id); put("title", r.title); put("language", r.language)
                put("code", r.code); put("description", r.description)
                put("isFavorite", r.isFavorite); put("updatedAtMs", r.updatedAtMs)
            }
        }
    }

    // ---- Helpers ----
    private inline fun <T> readArray(context: Context, fileName: String, parse: (JSONObject) -> T): List<T> {
        val raw = readTextSafe(context, fileName) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                arr.optJSONObject(i)?.let(parse)
            }
        }.getOrDefault(emptyList())
    }

    private inline fun <T> writeArray(context: Context, fileName: String, list: List<T>, toJson: (T) -> JSONObject) {
        val arr = JSONArray()
        list.forEach { arr.put(toJson(it)) }
        writeTextAtomic(context, fileName, arr.toString(2))
    }

    private fun JSONArray.toStringList(): List<String> =
        (0 until length()).mapNotNull { i -> optString(i).takeIf { it.isNotBlank() } }
}
