package com.example.data.devoptions

import android.content.Context
import com.example.model.DevActivityEvent
import com.example.model.DevChangeRecord
import com.example.model.DevDashboardWidgetConfig
import com.example.model.DevLayoutDensity
import com.example.model.DevLogEntry
import com.example.model.DevLogLevel
import com.example.model.DevMigrationPreview
import com.example.model.DevNote
import com.example.model.DevOptionsConfigFile
import com.example.model.DevProfile
import com.example.model.DevShortcutBinding
import com.example.model.DevSnapshot
import com.example.model.DevUsageStats
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.UUID

/**
 * Versioned, isolated storage for Developer Options under `filesDir/developer_options/`.
 * Strictly never touches user backup files, mapping files, or Room database caches.
 */
object DevOptionsStorage {

    private const val ROOT_DIR = "developer_options"
    private const val CONFIG_FILE = "config.json"
    private const val PROFILES_FILE = "profiles.json"
    private const val SNAPSHOTS_FILE = "snapshots.json"
    private const val HISTORY_FILE = "history.json"
    private const val TIMELINE_FILE = "timeline.json"
    private const val NOTES_FILE = "notes.json"
    private const val LOGS_FILE = "logs.json"
    private const val ANALYTICS_FILE = "analytics.json"
    private const val BACKUPS_SUBDIR = "recovery_backups"

    private val writeLock = Any()

    fun rootDir(context: Context): File = File(context.filesDir, ROOT_DIR).apply { mkdirs() }
    private fun backupsDir(context: Context): File = File(rootDir(context), BACKUPS_SUBDIR).apply { mkdirs() }

    private fun atomicWrite(file: File, content: String) {
        synchronized(writeLock) {
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(content, Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
        }
    }

    fun sha256(text: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        val bytes = md.digest(text.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hashPin(pin: String): String = sha256("metatools_dev_pin_v2:$pin")

    fun computeConfigChecksum(values: Map<String, String>, schemaVersion: Int): String {
        val sorted = values.toSortedMap().entries.joinToString("|") { "${it.key}=${it.value}" }
        return sha256("v$schemaVersion::$sorted")
    }

    fun folderSizeBytes(context: Context): Long {
        val root = rootDir(context)
        if (!root.exists()) return 0L
        return root.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    /**
     * Loads config with checksum verification, automatic v1→v2 migration, and
     * corruption recovery backup.
     */
    fun loadConfig(context: Context): Pair<DevOptionsConfigFile, String?> {
        val file = File(rootDir(context), CONFIG_FILE)
        if (!file.exists()) {
            return DevOptionsConfigFile() to null
        }
        return try {
            val raw = file.readText(Charsets.UTF_8)
            val parsed = parseConfigJson(raw)
            if (parsed.schemaVersion < DevOptionsConfigFile.CURRENT_SCHEMA_VERSION) {
                val backupFile = File(backupsDir(context), "pre_migrate_v${parsed.schemaVersion}_${System.currentTimeMillis()}.json")
                atomicWrite(backupFile, raw)
                val migrated = migrateConfig(parsed)
                saveConfig(context, migrated)
                migrated to "Migrated Developer Options config from v${parsed.schemaVersion} to v${migrated.schemaVersion}"
            } else {
                val expected = computeConfigChecksum(parsed.values, parsed.schemaVersion)
                val notice = if (parsed.checksumSha256.isNotBlank() && parsed.checksumSha256 != expected) {
                    "Config checksum mismatch detected — values loaded safely with warning."
                } else null
                parsed to notice
            }
        } catch (e: Exception) {
            // Preserve corrupt file for inspection & recover cleanly to safe defaults
            runCatching {
                val corruptCopy = File(backupsDir(context), "corrupt_${System.currentTimeMillis()}.json")
                file.copyTo(corruptCopy, overwrite = true)
            }
            val recovered = DevOptionsConfigFile()
            saveConfig(context, recovered)
            recovered to "Recovered Developer Options from corrupt config (${e.javaClass.simpleName}). Backup archived."
        }
    }

    fun saveConfig(context: Context, config: DevOptionsConfigFile) {
        val checksum = computeConfigChecksum(config.values, config.schemaVersion)
        val stamped = config.copy(
            savedAt = System.currentTimeMillis(),
            checksumSha256 = checksum
        )
        atomicWrite(File(rootDir(context), CONFIG_FILE), serializeConfigJson(stamped, pretty = true))
    }

    fun exportRawConfigJson(context: Context): String {
        val file = File(rootDir(context), CONFIG_FILE)
        return if (file.exists()) file.readText(Charsets.UTF_8)
        else serializeConfigJson(DevOptionsConfigFile(), pretty = true)
    }

    fun serializeConfigJson(config: DevOptionsConfigFile, pretty: Boolean = true): String {
        val root = JSONObject()
        root.put("schemaVersion", config.schemaVersion)
        root.put("appVersion", config.appVersion)
        root.put("savedAt", config.savedAt)
        root.put("safeModeEnabled", config.safeModeEnabled)
        root.put("experimentalModeEnabled", config.experimentalModeEnabled)
        root.put("accessLockEnabled", config.accessLockEnabled)
        root.put("accessLockPinHash", config.accessLockPinHash)
        root.put("longPressDurationMs", config.longPressDurationMs)
        root.put("showQuickAccessPin", config.showQuickAccessPin)
        root.put("layoutDensity", config.layoutDensity.name)
        val checksum = config.checksumSha256.ifBlank {
            computeConfigChecksum(config.values, config.schemaVersion)
        }
        root.put("checksumSha256", checksum)

        val valsObj = JSONObject()
        config.values.toSortedMap().forEach { (k, v) -> valsObj.put(k, v) }
        root.put("values", valsObj)

        root.put("favorites", JSONArray(config.favorites.sorted()))
        root.put("pinned", JSONArray(config.pinned.sorted()))
        root.put("recentSearches", JSONArray(config.recentSearches))
        root.put("recentlyModified", JSONArray(config.recentlyModified))
        root.put("favoriteCommands", JSONArray(config.favoriteCommands.sorted()))
        root.put("pinnedTools", JSONArray(config.pinnedTools.sorted()))

        val wArr = JSONArray()
        config.dashboardWidgets.sortedBy { it.order }.forEach { w ->
            wArr.put(JSONObject().apply {
                put("id", w.id)
                put("title", w.title)
                put("visible", w.visible)
                put("order", w.order)
            })
        }
        root.put("dashboardWidgets", wArr)

        val sArr = JSONArray()
        config.shortcutBindings.forEach { s ->
            sArr.put(JSONObject().apply {
                put("actionId", s.actionId)
                put("label", s.label)
                put("keyChord", s.keyChord)
            })
        }
        root.put("shortcutBindings", sArr)

        return if (pretty) root.toString(2) else root.toString()
    }

    fun parseConfigJson(raw: String): DevOptionsConfigFile {
        val o = JSONObject(raw)
        val schemaVer = o.optInt("schemaVersion", 1)
        val values = LinkedHashMap<String, String>()
        val valsObj = o.optJSONObject("values")
        if (valsObj != null) {
            val keys = valsObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                values[k] = valsObj.optString(k, "")
            }
        }
        fun readSet(key: String): Set<String> {
            val arr = o.optJSONArray(key) ?: return emptySet()
            val out = LinkedHashSet<String>()
            for (i in 0 until arr.length()) arr.optString(i).takeIf { it.isNotBlank() }?.let(out::add)
            return out
        }
        fun readList(key: String): List<String> {
            val arr = o.optJSONArray(key) ?: return emptyList()
            val out = ArrayList<String>(arr.length())
            for (i in 0 until arr.length()) arr.optString(i).takeIf { it.isNotBlank() }?.let(out::add)
            return out
        }
        val widgets = mutableListOf<DevDashboardWidgetConfig>()
        o.optJSONArray("dashboardWidgets")?.let { arr ->
            for (i in 0 until arr.length()) {
                val wo = arr.optJSONObject(i) ?: continue
                widgets.add(
                    DevDashboardWidgetConfig(
                        id = wo.optString("id"),
                        title = wo.optString("title"),
                        visible = wo.optBoolean("visible", true),
                        order = wo.optInt("order", i)
                    )
                )
            }
        }
        val shortcuts = mutableListOf<DevShortcutBinding>()
        o.optJSONArray("shortcutBindings")?.let { arr ->
            for (i in 0 until arr.length()) {
                val so = arr.optJSONObject(i) ?: continue
                shortcuts.add(
                    DevShortcutBinding(
                        actionId = so.optString("actionId"),
                        label = so.optString("label"),
                        keyChord = so.optString("keyChord")
                    )
                )
            }
        }
        val density = runCatching {
            DevLayoutDensity.valueOf(o.optString("layoutDensity", DevLayoutDensity.STANDARD.name))
        }.getOrDefault(DevLayoutDensity.STANDARD)

        return DevOptionsConfigFile(
            schemaVersion = schemaVer,
            appVersion = o.optString("appVersion", DevOptionsConfigFile.APP_VERSION),
            savedAt = o.optLong("savedAt", System.currentTimeMillis()),
            values = values,
            favorites = readSet("favorites"),
            pinned = readSet("pinned"),
            recentSearches = readList("recentSearches"),
            recentlyModified = readList("recentlyModified"),
            favoriteCommands = readSet("favoriteCommands"),
            pinnedTools = readSet("pinnedTools"),
            dashboardWidgets = widgets.ifEmpty { DevOptionsConfigFile.defaultDashboardWidgets() },
            shortcutBindings = shortcuts.ifEmpty { DevOptionsConfigFile.defaultShortcutBindings() },
            safeModeEnabled = o.optBoolean("safeModeEnabled", false),
            experimentalModeEnabled = o.optBoolean("experimentalModeEnabled", false),
            accessLockEnabled = o.optBoolean("accessLockEnabled", false),
            accessLockPinHash = o.optString("accessLockPinHash", ""),
            longPressDurationMs = o.optInt("longPressDurationMs", 650).coerceIn(350, 2000),
            showQuickAccessPin = o.optBoolean("showQuickAccessPin", false),
            layoutDensity = density,
            checksumSha256 = o.optString("checksumSha256", "")
        )
    }

    private val legacyKeyRenames = mapOf(
        "dev.experimental" to "general.experimental_mode",
        "dev.log_level" to "logging.level",
        "dev.long_press_ms" to "gestures.long_press_ms",
        "dev.search_debounce" to "search_engine.debounce_ms",
        "dev.density" to "developer_ui.layout_density"
    )

    fun previewMigration(rawJson: String): DevMigrationPreview {
        val parsed = parseConfigJson(rawJson)
        val migrated = ArrayList<Pair<String, String>>()
        val deprecated = ArrayList<String>()
        val unknown = ArrayList<String>()
        var compatible = 0
        for ((k, _) in parsed.values) {
            when {
                legacyKeyRenames.containsKey(k) -> migrated.add(k to legacyKeyRenames[k]!!)
                DevOptionsRegistry.settingById.containsKey(k) -> compatible++
                k.startsWith("legacy.") -> deprecated.add(k)
                else -> unknown.add(k)
            }
        }
        return DevMigrationPreview(
            sourceSchemaVersion = parsed.schemaVersion,
            targetSchemaVersion = DevOptionsConfigFile.CURRENT_SCHEMA_VERSION,
            compatibleKeys = compatible,
            migratedKeys = migrated,
            deprecatedKeys = deprecated,
            unknownKeys = unknown,
            canMigrateSafely = parsed.schemaVersion <= DevOptionsConfigFile.CURRENT_SCHEMA_VERSION
        )
    }

    fun migrateConfig(source: DevOptionsConfigFile): DevOptionsConfigFile {
        val newValues = LinkedHashMap<String, String>()
        for ((k, v) in source.values) {
            val mappedKey = legacyKeyRenames[k] ?: k
            newValues[mappedKey] = v
        }
        return source.copy(
            schemaVersion = DevOptionsConfigFile.CURRENT_SCHEMA_VERSION,
            appVersion = DevOptionsConfigFile.APP_VERSION,
            values = newValues,
            checksumSha256 = computeConfigChecksum(newValues, DevOptionsConfigFile.CURRENT_SCHEMA_VERSION)
        )
    }

    // --- Profiles ---
    fun loadProfiles(context: Context): List<DevProfile> {
        val file = File(rootDir(context), PROFILES_FILE)
        val defaults = builtInProfiles()
        if (!file.exists()) return defaults
        return runCatching {
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            val out = mutableListOf<DevProfile>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val vals = LinkedHashMap<String, String>()
                o.optJSONObject("values")?.let { vo ->
                    val keys = vo.keys()
                    while (keys.hasNext()) { val k = keys.next(); vals[k] = vo.optString(k) }
                }
                out.add(
                    DevProfile(
                        id = o.optString("id", "prof_${UUID.randomUUID().toString().take(8)}"),
                        name = o.optString("name", "Profile"),
                        description = o.optString("description", ""),
                        values = vals,
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
                        triggerEvent = o.optString("triggerEvent", "Manual")
                    )
                )
            }
            if (out.isEmpty()) defaults else out
        }.getOrDefault(defaults)
    }

    fun saveProfiles(context: Context, profiles: List<DevProfile>) {
        val arr = JSONArray()
        profiles.forEach { p ->
            val vo = JSONObject()
            p.values.forEach { (k, v) -> vo.put(k, v) }
            arr.put(JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("description", p.description)
                put("values", vo)
                put("createdAt", p.createdAt)
                put("updatedAt", p.updatedAt)
                put("triggerEvent", p.triggerEvent)
            })
        }
        atomicWrite(File(rootDir(context), PROFILES_FILE), arr.toString(2))
    }

    fun builtInProfiles(): List<DevProfile> = listOf(
        DevProfile(
            id = "builtin_perf",
            name = "Performance Mode",
            description = "Minimal motion, fast search, flat AMOLED surfaces.",
            values = mapOf(
                "animations.reduce_motion" to "true",
                "animations.duration_scale" to "0.0",
                "transitions.disable_all_transitions" to "true",
                "search_engine.debounce_ms" to "40",
                "developer_ui.layout_density" to "Compact",
                "ui_custom.true_amoled_black" to "true"
            ),
            triggerEvent = "Built-In"
        ),
        DevProfile(
            id = "builtin_diag",
            name = "Deep Diagnostics",
            description = "Verbose logging, setting IDs, query timings, and metadata badges.",
            values = mapOf(
                "logging.level" to "DEBUG",
                "general.show_setting_ids" to "true",
                "search_engine.show_query_time" to "true",
                "debugging.show_setting_metadata" to "true",
                "perf_mon.measure_search_micros" to "true",
                "logging.include_thread_name" to "true"
            ),
            triggerEvent = "Built-In"
        ),
        DevProfile(
            id = "builtin_safe",
            name = "Minimal Safe",
            description = "Conservative defaults with experimental mode off.",
            values = mapOf(
                "general.experimental_mode" to "false",
                "experimental.master_enable" to "false",
                "general.confirm_risky" to "true",
                "privacy.redact_before_share" to "true",
                "logging.level" to "WARNING"
            ),
            triggerEvent = "Built-In"
        )
    )

    // --- Snapshots ---
    fun loadSnapshots(context: Context): List<DevSnapshot> {
        val file = File(rootDir(context), SNAPSHOTS_FILE)
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val vals = LinkedHashMap<String, String>()
                    o.optJSONObject("values")?.let { vo ->
                        val keys = vo.keys()
                        while (keys.hasNext()) { val k = keys.next(); vals[k] = vo.optString(k) }
                    }
                    add(
                        DevSnapshot(
                            id = o.optString("id"),
                            label = o.optString("label"),
                            schemaVersion = o.optInt("schemaVersion", DevOptionsConfigFile.CURRENT_SCHEMA_VERSION),
                            values = vals,
                            createdAt = o.optLong("createdAt"),
                            checksumSha256 = o.optString("checksumSha256")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveSnapshots(context: Context, snapshots: List<DevSnapshot>) {
        val arr = JSONArray()
        snapshots.take(25).forEach { s ->
            val vo = JSONObject()
            s.values.forEach { (k, v) -> vo.put(k, v) }
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("label", s.label)
                put("schemaVersion", s.schemaVersion)
                put("values", vo)
                put("createdAt", s.createdAt)
                put("checksumSha256", s.checksumSha256)
            })
        }
        atomicWrite(File(rootDir(context), SNAPSHOTS_FILE), arr.toString(2))
    }

    // --- Change History ---
    fun loadHistory(context: Context): List<DevChangeRecord> {
        val file = File(rootDir(context), HISTORY_FILE)
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        DevChangeRecord(
                            id = o.optString("id"),
                            timestamp = o.optLong("timestamp"),
                            settingId = o.optString("settingId"),
                            oldValue = o.optString("oldValue"),
                            newValue = o.optString("newValue"),
                            source = o.optString("source", "User")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveHistory(context: Context, history: List<DevChangeRecord>) {
        val arr = JSONArray()
        history.take(300).forEach { h ->
            arr.put(JSONObject().apply {
                put("id", h.id)
                put("timestamp", h.timestamp)
                put("settingId", h.settingId)
                put("oldValue", h.oldValue)
                put("newValue", h.newValue)
                put("source", h.source)
            })
        }
        atomicWrite(File(rootDir(context), HISTORY_FILE), arr.toString())
    }

    // --- Activity Timeline ---
    fun loadTimeline(context: Context): List<DevActivityEvent> {
        val file = File(rootDir(context), TIMELINE_FILE)
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        DevActivityEvent(
                            id = o.optString("id"),
                            timestamp = o.optLong("timestamp"),
                            kind = o.optString("kind"),
                            title = o.optString("title"),
                            detail = o.optString("detail")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveTimeline(context: Context, timeline: List<DevActivityEvent>) {
        val arr = JSONArray()
        timeline.take(300).forEach { e ->
            arr.put(JSONObject().apply {
                put("id", e.id)
                put("timestamp", e.timestamp)
                put("kind", e.kind)
                put("title", e.title)
                put("detail", e.detail)
            })
        }
        atomicWrite(File(rootDir(context), TIMELINE_FILE), arr.toString())
    }

    // --- Developer Notes ---
    fun loadNotes(context: Context): List<DevNote> {
        val file = File(rootDir(context), NOTES_FILE)
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        DevNote(
                            id = o.optString("id"),
                            targetId = o.optString("targetId"),
                            targetType = o.optString("targetType", "SETTING"),
                            content = o.optString("content"),
                            updatedAt = o.optLong("updatedAt")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveNotes(context: Context, notes: List<DevNote>) {
        val arr = JSONArray()
        notes.take(200).forEach { n ->
            arr.put(JSONObject().apply {
                put("id", n.id)
                put("targetId", n.targetId)
                put("targetType", n.targetType)
                put("content", n.content)
                put("updatedAt", n.updatedAt)
            })
        }
        atomicWrite(File(rootDir(context), NOTES_FILE), arr.toString(2))
    }

    // --- Logs ---
    fun loadLogs(context: Context): List<DevLogEntry> {
        val file = File(rootDir(context), LOGS_FILE)
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val lvl = runCatching { DevLogLevel.valueOf(o.optString("level", "INFO")) }.getOrDefault(DevLogLevel.INFO)
                    add(
                        DevLogEntry(
                            id = o.optString("id"),
                            timestamp = o.optLong("timestamp"),
                            level = lvl,
                            tag = o.optString("tag"),
                            message = o.optString("message")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveLogs(context: Context, logs: List<DevLogEntry>) {
        val arr = JSONArray()
        logs.take(500).forEach { l ->
            arr.put(JSONObject().apply {
                put("id", l.id)
                put("timestamp", l.timestamp)
                put("level", l.level.name)
                put("tag", l.tag)
                put("message", l.message)
            })
        }
        atomicWrite(File(rootDir(context), LOGS_FILE), arr.toString())
    }

    // --- Usage Analytics (Local Only) ---
    fun loadAnalytics(context: Context): DevUsageStats {
        val file = File(rootDir(context), ANALYTICS_FILE)
        if (!file.exists()) return DevUsageStats()
        return runCatching {
            val o = JSONObject(file.readText(Charsets.UTF_8))
            DevUsageStats(
                totalOpens = o.optInt("totalOpens", 0),
                totalSearches = o.optInt("totalSearches", 0),
                totalChanges = o.optInt("totalChanges", 0),
                totalDiagnosticsRuns = o.optInt("totalDiagnosticsRuns", 0),
                totalConsoleCommands = o.optInt("totalConsoleCommands", 0),
                totalTestsRun = o.optInt("totalTestsRun", 0),
                trackingEnabled = o.optBoolean("trackingEnabled", true),
                lastOpenedAt = o.optLong("lastOpenedAt", 0L)
            )
        }.getOrDefault(DevUsageStats())
    }

    fun saveAnalytics(context: Context, stats: DevUsageStats) {
        val o = JSONObject().apply {
            put("totalOpens", stats.totalOpens)
            put("totalSearches", stats.totalSearches)
            put("totalChanges", stats.totalChanges)
            put("totalDiagnosticsRuns", stats.totalDiagnosticsRuns)
            put("totalConsoleCommands", stats.totalConsoleCommands)
            put("totalTestsRun", stats.totalTestsRun)
            put("trackingEnabled", stats.trackingEnabled)
            put("lastOpenedAt", stats.lastOpenedAt)
        }
        atomicWrite(File(rootDir(context), ANALYTICS_FILE), o.toString())
    }
}
