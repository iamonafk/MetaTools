package com.example.data.backupchangelog

import android.content.Context
import com.example.model.BackupChangelogDefaults
import com.example.model.BackupChangelogPresets
import com.example.model.BackupChangelogProject
import com.example.model.BackupChangelogTemplate
import com.example.model.BackupChangelogUsageStats
import com.example.model.ChangelogExportRecord
import com.example.model.ChangelogSuggestion
import com.example.model.SavedNoteEntry
import com.example.model.SelectedChangelogEntry
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Manages separated, atomic JSON persistence stores for Backup Changelogs under
 * `filesDir/backup_changelogs/` with rolling `.bak` recovery snapshots.
 *
 * The bundled suggestion asset (`Askxtylishh-changelogs.json`) is strictly read-only
 * and never modified by this store.
 */
class BackupChangelogStore(context: Context) {

    private val rootDir: File = File(context.filesDir, "backup_changelogs").apply { mkdirs() }

    private val projectsFile = File(rootDir, "projects.json")
    private val templatesFile = File(rootDir, "templates.json")
    private val customSuggestionsFile = File(rootDir, "custom_suggestions.json")
    private val favoritesFile = File(rootDir, "favorites.json")
    private val customCategoriesFile = File(rootDir, "custom_categories.json")
    private val presetsFile = File(rootDir, "presets.json")
    private val notesFile = File(rootDir, "notes_library.json")
    private val exportHistoryFile = File(rootDir, "export_history.json")
    private val searchHistoryFile = File(rootDir, "search_history.json")
    private val statsFile = File(rootDir, "usage_stats.json")

    // --- Atomic I/O with .bak recovery ---

    private fun atomicWrite(target: File, content: String) {
        if (!rootDir.exists()) rootDir.mkdirs()
        val bak = File(rootDir, "${target.name}.bak")
        if (target.exists() && target.length() > 0L) {
            runCatching { target.copyTo(bak, overwrite = true) }
        }
        val tmp = File(rootDir, "${target.name}.tmp")
        tmp.writeText(content, Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(content, Charsets.UTF_8)
            tmp.delete()
        }
    }

    private fun safeRead(target: File): String? {
        val primary = runCatching {
            if (target.exists() && target.length() > 0L) target.readText(Charsets.UTF_8) else null
        }.getOrNull()
        if (!primary.isNullOrBlank()) return primary

        val bak = File(rootDir, "${target.name}.bak")
        return runCatching {
            if (bak.exists() && bak.length() > 0L) bak.readText(Charsets.UTF_8) else null
        }.getOrNull()
    }

    fun checkIntegrity(): Map<String, Boolean> = listOf(
        projectsFile, templatesFile, customSuggestionsFile, favoritesFile,
        customCategoriesFile, presetsFile, notesFile, exportHistoryFile,
        searchHistoryFile, statsFile
    ).associate { f ->
        val ok = if (!f.exists()) true else runCatching {
            val txt = f.readText(Charsets.UTF_8).trim()
            if (txt.startsWith("[")) JSONArray(txt) else JSONObject(txt)
            true
        }.getOrDefault(false)
        f.name to ok
    }

    // --- 1. Projects ---

    fun loadProjects(): List<BackupChangelogProject> {
        val raw = safeRead(projectsFile) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                arr.optJSONObject(i)?.let { projectFromJson(it) }
            }
        }.getOrDefault(emptyList())
    }

    fun saveProjects(projects: List<BackupChangelogProject>) {
        val arr = JSONArray()
        projects.forEach { arr.put(projectToJson(it)) }
        atomicWrite(projectsFile, arr.toString())
    }

    fun projectToJson(p: BackupChangelogProject): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("projectName", p.projectName)
        put("backupFile", p.backupFile)
        put("backupVersion", p.backupVersion)
        put("author", p.author)
        put("authors", JSONArray(p.authors))
        put("channel", BackupChangelogDefaults.FIXED_CHANNEL)
        put("compatibility", p.compatibility)
        put("releaseDate", p.releaseDate)
        put("dateFormat", p.dateFormat)
        put("hasCustomDate", p.hasCustomDate)
        put("entries", JSONArray().apply {
            p.entries.forEach { e -> put(entryToJson(e)) }
        })
        put("categoryOrder", JSONArray(p.categoryOrder))
        put("hiddenCategories", JSONArray(p.hiddenCategories.toList()))
        put("note", p.note)
        put("includeHeader", p.includeHeader)
        put("includeNote", p.includeNote)
        put("createdAtMs", p.createdAtMs)
        put("updatedAtMs", p.updatedAtMs)
        put("isFavorite", p.isFavorite)
        put("isArchived", p.isArchived)
    }

    fun projectFromJson(obj: JSONObject): BackupChangelogProject = BackupChangelogProject(
        id = obj.optString("id"),
        projectName = obj.optString("projectName", "Untitled Changelog"),
        backupFile = obj.optString("backupFile"),
        backupVersion = obj.optString("backupVersion"),
        author = obj.optString("author"),
        authors = jsonArrayToStringList(obj.optJSONArray("authors")),
        channel = BackupChangelogDefaults.FIXED_CHANNEL,
        compatibility = obj.optString("compatibility"),
        releaseDate = obj.optString("releaseDate", BackupChangelogDefaults.currentDateFormatted()),
        dateFormat = obj.optString("dateFormat", "dd.MM.yyyy"),
        hasCustomDate = obj.optBoolean("hasCustomDate", false),
        entries = obj.optJSONArray("entries")?.let { arr ->
            (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let { entryFromJson(it) } }
        } ?: emptyList(),
        categoryOrder = jsonArrayToStringList(obj.optJSONArray("categoryOrder")),
        hiddenCategories = jsonArrayToStringList(obj.optJSONArray("hiddenCategories")).toSet(),
        note = obj.optString("note"),
        includeHeader = obj.optBoolean("includeHeader", true),
        includeNote = obj.optBoolean("includeNote", true),
        createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis()),
        updatedAtMs = obj.optLong("updatedAtMs", System.currentTimeMillis()),
        isFavorite = obj.optBoolean("isFavorite", false),
        isArchived = obj.optBoolean("isArchived", false)
    )

    private fun entryToJson(e: SelectedChangelogEntry): JSONObject = JSONObject().apply {
        put("id", e.id)
        if (e.sourceSuggestionId != null) put("sourceSuggestionId", e.sourceSuggestionId)
        put("category", e.category)
        put("title", e.title)
        put("description", e.description)
        put("bracketNumber", e.bracketNumber)
        put("order", e.order)
        put("isCustom", e.isCustom)
        put("createdAtMs", e.createdAtMs)
    }

    private fun entryFromJson(obj: JSONObject): SelectedChangelogEntry = SelectedChangelogEntry(
        id = obj.optString("id"),
        sourceSuggestionId = obj.optString("sourceSuggestionId").takeIf { it.isNotEmpty() },
        category = obj.optString("category", "OTHER"),
        title = obj.optString("title"),
        description = obj.optString("description"),
        bracketNumber = obj.optInt("bracketNumber", 1).coerceAtLeast(1),
        order = obj.optInt("order", 0),
        isCustom = obj.optBoolean("isCustom", false),
        createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis())
    )

    // --- 2. Templates ---

    fun loadCustomTemplates(): List<BackupChangelogTemplate> {
        val raw = safeRead(templatesFile) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                arr.optJSONObject(i)?.let { templateFromJson(it) }
            }
        }.getOrDefault(emptyList())
    }

    fun saveCustomTemplates(templates: List<BackupChangelogTemplate>) {
        val arr = JSONArray()
        templates.filter { !it.isBuiltIn }.forEach { arr.put(templateToJson(it)) }
        atomicWrite(templatesFile, arr.toString())
    }

    fun templateToJson(t: BackupChangelogTemplate): JSONObject = JSONObject().apply {
        put("id", t.id)
        put("name", t.name)
        put("description", t.description)
        put("isBuiltIn", false)
        put("backupFileHint", t.backupFileHint)
        put("compatibilityHint", t.compatibilityHint)
        put("defaultCategories", JSONArray(t.defaultCategories))
        put("defaultNote", t.defaultNote)
        put("sampleEntries", JSONArray().apply { t.sampleEntries.forEach { put(entryToJson(it)) } })
        put("createdAtMs", t.createdAtMs)
    }

    fun templateFromJson(obj: JSONObject): BackupChangelogTemplate = BackupChangelogTemplate(
        id = obj.optString("id"),
        name = obj.optString("name", "Custom Template"),
        description = obj.optString("description"),
        isBuiltIn = false,
        backupFileHint = obj.optString("backupFileHint"),
        compatibilityHint = obj.optString("compatibilityHint", "Instagram Base V461+"),
        defaultCategories = jsonArrayToStringList(obj.optJSONArray("defaultCategories")),
        defaultNote = obj.optString("defaultNote"),
        sampleEntries = obj.optJSONArray("sampleEntries")?.let { arr ->
            (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let { entryFromJson(it) } }
        } ?: emptyList(),
        createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis())
    )

    // --- 3. Custom Suggestions ---

    fun loadCustomSuggestions(): List<ChangelogSuggestion> {
        val raw = safeRead(customSuggestionsFile) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                ChangelogSuggestion(
                    id = obj.optString("id"),
                    category = obj.optString("category", "OTHER"),
                    title = obj.optString("title"),
                    description = obj.optString("description"),
                    isCustom = true,
                    createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis())
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveCustomSuggestions(items: List<ChangelogSuggestion>) {
        val arr = JSONArray()
        items.forEach { s ->
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("category", s.category)
                put("title", s.title)
                put("description", s.description)
                put("isCustom", true)
                put("createdAtMs", s.createdAtMs)
            })
        }
        atomicWrite(customSuggestionsFile, arr.toString())
    }

    // --- 4. Favorites ---

    fun loadFavoriteIds(): Set<String> {
        val raw = safeRead(favoritesFile) ?: return emptySet()
        return runCatching { jsonArrayToStringList(JSONArray(raw)).toSet() }.getOrDefault(emptySet())
    }

    fun saveFavoriteIds(ids: Set<String>) {
        atomicWrite(favoritesFile, JSONArray(ids.toList()).toString())
    }

    // --- 5. Custom Categories ---

    fun loadCustomCategories(): List<String> {
        val raw = safeRead(customCategoriesFile) ?: return emptyList()
        return runCatching { jsonArrayToStringList(JSONArray(raw)) }.getOrDefault(emptyList())
    }

    fun saveCustomCategories(categories: List<String>) {
        atomicWrite(customCategoriesFile, JSONArray(categories).toString())
    }

    // --- 6. Presets ---

    fun loadPresets(): BackupChangelogPresets {
        val raw = safeRead(presetsFile) ?: return BackupChangelogPresets()
        return runCatching {
            val obj = JSONObject(raw)
            BackupChangelogPresets(
                customBackupNames = jsonArrayToStringList(obj.optJSONArray("customBackupNames")),
                favoriteBackupNames = jsonArrayToStringList(obj.optJSONArray("favoriteBackupNames")).toSet(),
                recentBackupNames = jsonArrayToStringList(obj.optJSONArray("recentBackupNames")),
                customVersions = jsonArrayToStringList(obj.optJSONArray("customVersions")),
                customAuthors = jsonArrayToStringList(obj.optJSONArray("customAuthors")),
                favoriteAuthors = jsonArrayToStringList(obj.optJSONArray("favoriteAuthors")).toSet(),
                recentAuthors = jsonArrayToStringList(obj.optJSONArray("recentAuthors")),
                customCompatibilities = jsonArrayToStringList(obj.optJSONArray("customCompatibilities")),
                recentCompatibilities = jsonArrayToStringList(obj.optJSONArray("recentCompatibilities")),
                recentCategories = jsonArrayToStringList(obj.optJSONArray("recentCategories")),
                defaultDateFormat = obj.optString("defaultDateFormat", "dd.MM.yyyy"),
                defaultAuthor = obj.optString("defaultAuthor"),
                defaultCompatibility = obj.optString("defaultCompatibility"),
                autoSaveEnabled = obj.optBoolean("autoSaveEnabled", true)
            )
        }.getOrDefault(BackupChangelogPresets())
    }

    fun savePresets(presets: BackupChangelogPresets) {
        val obj = JSONObject().apply {
            put("customBackupNames", JSONArray(presets.customBackupNames))
            put("favoriteBackupNames", JSONArray(presets.favoriteBackupNames.toList()))
            put("recentBackupNames", JSONArray(presets.recentBackupNames))
            put("customVersions", JSONArray(presets.customVersions))
            put("customAuthors", JSONArray(presets.customAuthors))
            put("favoriteAuthors", JSONArray(presets.favoriteAuthors.toList()))
            put("recentAuthors", JSONArray(presets.recentAuthors))
            put("customCompatibilities", JSONArray(presets.customCompatibilities))
            put("recentCompatibilities", JSONArray(presets.recentCompatibilities))
            put("recentCategories", JSONArray(presets.recentCategories))
            put("defaultDateFormat", presets.defaultDateFormat)
            put("defaultAuthor", presets.defaultAuthor)
            put("defaultCompatibility", presets.defaultCompatibility)
            put("autoSaveEnabled", presets.autoSaveEnabled)
        }
        atomicWrite(presetsFile, obj.toString())
    }

    // --- 7. Notes Library ---

    fun loadNotes(): List<SavedNoteEntry> {
        val raw = safeRead(notesFile) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                SavedNoteEntry(
                    id = obj.optString("id"),
                    title = obj.optString("title", "Saved Note"),
                    body = obj.optString("body"),
                    isTemplate = obj.optBoolean("isTemplate", false),
                    isFavorite = obj.optBoolean("isFavorite", false),
                    updatedAtMs = obj.optLong("updatedAtMs", System.currentTimeMillis())
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveNotes(notes: List<SavedNoteEntry>) {
        val arr = JSONArray()
        notes.forEach { n ->
            arr.put(JSONObject().apply {
                put("id", n.id)
                put("title", n.title)
                put("body", n.body)
                put("isTemplate", n.isTemplate)
                put("isFavorite", n.isFavorite)
                put("updatedAtMs", n.updatedAtMs)
            })
        }
        atomicWrite(notesFile, arr.toString())
    }

    // --- 8. Export History ---

    fun loadExportHistory(): List<ChangelogExportRecord> {
        val raw = safeRead(exportHistoryFile) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                ChangelogExportRecord(
                    id = obj.optString("id"),
                    projectId = obj.optString("projectId"),
                    projectName = obj.optString("projectName"),
                    fileName = obj.optString("fileName"),
                    format = obj.optString("format"),
                    entryCount = obj.optInt("entryCount", 0),
                    categoryCount = obj.optInt("categoryCount", 0),
                    exportedAtMs = obj.optLong("exportedAtMs", System.currentTimeMillis())
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveExportHistory(records: List<ChangelogExportRecord>) {
        val arr = JSONArray()
        records.take(100).forEach { r ->
            arr.put(JSONObject().apply {
                put("id", r.id)
                put("projectId", r.projectId)
                put("projectName", r.projectName)
                put("fileName", r.fileName)
                put("format", r.format)
                put("entryCount", r.entryCount)
                put("categoryCount", r.categoryCount)
                put("exportedAtMs", r.exportedAtMs)
            })
        }
        atomicWrite(exportHistoryFile, arr.toString())
    }

    // --- 9. Search History ---

    fun loadSearchHistory(): List<String> {
        val raw = safeRead(searchHistoryFile) ?: return emptyList()
        return runCatching { jsonArrayToStringList(JSONArray(raw)) }.getOrDefault(emptyList())
    }

    fun saveSearchHistory(queries: List<String>) {
        atomicWrite(searchHistoryFile, JSONArray(queries.take(25)).toString())
    }

    // --- 10. Usage Stats & Settings ---

    fun loadUsageStats(): BackupChangelogUsageStats {
        val raw = safeRead(statsFile) ?: return BackupChangelogUsageStats()
        return runCatching {
            val obj = JSONObject(raw)
            val countsObj = obj.optJSONObject("suggestionUseCounts") ?: JSONObject()
            val counts = mutableMapOf<String, Int>()
            countsObj.keys().forEach { k -> counts[k] = countsObj.optInt(k, 0) }
            BackupChangelogUsageStats(
                suggestionUseCounts = counts,
                totalExports = obj.optInt("totalExports", 0),
                totalCopies = obj.optInt("totalCopies", 0),
                lastOpenedProjectId = obj.optString("lastOpenedProjectId").takeIf { it.isNotEmpty() },
                databaseVersion = obj.optInt("databaseVersion", BackupChangelogDefaults.DATABASE_SCHEMA_VERSION),
                actionHistory = jsonArrayToStringList(obj.optJSONArray("actionHistory"))
            )
        }.getOrDefault(BackupChangelogUsageStats())
    }

    fun saveUsageStats(stats: BackupChangelogUsageStats) {
        val countsObj = JSONObject().apply {
            stats.suggestionUseCounts.forEach { (k, v) -> put(k, v) }
        }
        val obj = JSONObject().apply {
            put("suggestionUseCounts", countsObj)
            put("totalExports", stats.totalExports)
            put("totalCopies", stats.totalCopies)
            if (stats.lastOpenedProjectId != null) put("lastOpenedProjectId", stats.lastOpenedProjectId)
            put("databaseVersion", stats.databaseVersion)
            put("actionHistory", JSONArray(stats.actionHistory.take(50)))
        }
        atomicWrite(statsFile, obj.toString())
    }

    fun resetCustomDatabaseAndPreferences() {
        listOf(
            customSuggestionsFile, customCategoriesFile, favoritesFile,
            presetsFile, searchHistoryFile
        ).forEach { f ->
            if (f.exists()) f.delete()
            val bak = File(rootDir, "${f.name}.bak")
            if (bak.exists()) bak.delete()
        }
    }

    private fun jsonArrayToStringList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val s = arr.optString(i)
                if (s.isNotEmpty()) add(s)
            }
        }
    }
}
