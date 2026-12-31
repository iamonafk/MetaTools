package com.example.data.filemanager

import android.content.Context
import com.example.model.FmBatchRenameRule
import com.example.model.FmCategory
import com.example.model.FmConflictPolicy
import com.example.model.FmFolderMeta
import com.example.model.FmOrgRule
import com.example.model.FmPrefs
import com.example.model.FmSavedSearch
import com.example.model.FmSearchQuery
import com.example.model.FmSortDirection
import com.example.model.FmSortField
import com.example.model.FmTaskRecord
import com.example.model.FmTaskStatus
import com.example.model.FmTrashEntry
import com.example.model.FmViewMode
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Atomic local JSON store for File Manager preferences, pinned/favorites, folder metadata,
 * saved searches, operation task logs, batch rename presets, org rules, and salted PIN lock hash.
 */
class FileManagerStore(context: Context) {

    private val dir = File(context.filesDir, "file_manager_store").apply { if (!exists()) mkdirs() }
    private val prefsFile = File(dir, "prefs.json")
    private val folderMetaFile = File(dir, "folder_meta.json")
    private val savedSearchesFile = File(dir, "saved_searches.json")
    private val tasksFile = File(dir, "tasks.json")
    private val renamePresetsFile = File(dir, "rename_presets.json")
    private val orgRulesFile = File(dir, "org_rules.json")
    private val trashManifestFile = File(dir, "trash_manifest.json")

    private fun writeAtomic(file: File, content: String) {
        val tmp = File(dir, "${file.name}.tmp")
        tmp.writeText(content, Charsets.UTF_8)
        if (!tmp.renameTo(file)) {
            file.writeText(content, Charsets.UTF_8)
            tmp.delete()
        }
    }

    // --- Salted SHA-256 Access Lock (Screen-entry protection; NOT file encryption) ---

    fun hashPinWithSalt(pin: String, saltHex: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(saltHex.toByteArray(Charsets.UTF_8))
        md.update(":".toByteArray(Charsets.UTF_8))
        md.update(pin.toByteArray(Charsets.UTF_8))
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    fun generateSaltHex(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun verifyPin(prefs: FmPrefs, candidatePin: String): Boolean {
        if (!prefs.lockEnabled || prefs.lockPinHash.isBlank() || prefs.lockPinSalt.isBlank()) return true
        return hashPinWithSalt(candidatePin, prefs.lockPinSalt) == prefs.lockPinHash
    }

    // --- Prefs ---

    fun loadPrefs(): FmPrefs = runCatching {
        if (!prefsFile.exists()) return FmPrefs()
        val o = JSONObject(prefsFile.readText(Charsets.UTF_8))
        FmPrefs(
            viewMode = FmViewMode.entries.find { it.name == o.optString("viewMode") } ?: FmViewMode.LIST,
            gridColumns = o.optInt("gridColumns", 3).coerceIn(2, 5),
            compactDensity = o.optBoolean("compactDensity", false),
            thumbnailSizeDp = o.optInt("thumbnailSizeDp", 56).coerceIn(40, 120),
            sortField = FmSortField.entries.find { it.name == o.optString("sortField") } ?: FmSortField.NAME,
            sortDirection = FmSortDirection.entries.find { it.name == o.optString("sortDirection") } ?: FmSortDirection.ASC,
            foldersFirst = o.optBoolean("foldersFirst", true),
            showHiddenFiles = o.optBoolean("showHiddenFiles", false),
            showFileExtensions = o.optBoolean("showFileExtensions", true),
            defaultStartMode = o.optString("defaultStartMode", "DASHBOARD"),
            recentLimit = o.optInt("recentLimit", 40).coerceIn(10, 200),
            conflictPolicy = FmConflictPolicy.entries.find { it.name == o.optString("conflictPolicy") } ?: FmConflictPolicy.ASK,
            indexContentLocally = o.optBoolean("indexContentLocally", false),
            excludedIndexPaths = jsonList(o.optJSONArray("excludedIndexPaths")).toSet(),
            lockEnabled = o.optBoolean("lockEnabled", false),
            lockPinSalt = o.optString("lockPinSalt", ""),
            lockPinHash = o.optString("lockPinHash", ""),
            safTreeUris = jsonList(o.optJSONArray("safTreeUris")),
            pinnedPaths = jsonList(o.optJSONArray("pinnedPaths")),
            favoritePaths = jsonList(o.optJSONArray("favoritePaths")),
            recentFilePaths = jsonList(o.optJSONArray("recentFilePaths")),
            recentLocations = jsonList(o.optJSONArray("recentLocations")),
            searchHistory = jsonList(o.optJSONArray("searchHistory"))
        )
    }.getOrDefault(FmPrefs())

    fun savePrefs(prefs: FmPrefs) {
        val o = JSONObject().apply {
            put("viewMode", prefs.viewMode.name)
            put("gridColumns", prefs.gridColumns)
            put("compactDensity", prefs.compactDensity)
            put("thumbnailSizeDp", prefs.thumbnailSizeDp)
            put("sortField", prefs.sortField.name)
            put("sortDirection", prefs.sortDirection.name)
            put("foldersFirst", prefs.foldersFirst)
            put("showHiddenFiles", prefs.showHiddenFiles)
            put("showFileExtensions", prefs.showFileExtensions)
            put("defaultStartMode", prefs.defaultStartMode)
            put("recentLimit", prefs.recentLimit)
            put("conflictPolicy", prefs.conflictPolicy.name)
            put("indexContentLocally", prefs.indexContentLocally)
            put("excludedIndexPaths", JSONArray(prefs.excludedIndexPaths.toList()))
            put("lockEnabled", prefs.lockEnabled)
            put("lockPinSalt", prefs.lockPinSalt)
            put("lockPinHash", prefs.lockPinHash)
            put("safTreeUris", JSONArray(prefs.safTreeUris))
            put("pinnedPaths", JSONArray(prefs.pinnedPaths))
            put("favoritePaths", JSONArray(prefs.favoritePaths))
            put("recentFilePaths", JSONArray(prefs.recentFilePaths.take(prefs.recentLimit)))
            put("recentLocations", JSONArray(prefs.recentLocations.take(30)))
            put("searchHistory", JSONArray(prefs.searchHistory.take(40)))
        }
        writeAtomic(prefsFile, o.toString())
    }

    // --- Folder Metadata (Color, Note, Description, Version Label) ---

    fun loadFolderMetaMap(): Map<String, FmFolderMeta> = runCatching {
        if (!folderMetaFile.exists()) return emptyMap()
        val arr = JSONArray(folderMetaFile.readText(Charsets.UTF_8))
        val out = mutableMapOf<String, FmFolderMeta>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val key = o.optString("pathOrUri")
            if (key.isNotBlank()) {
                out[key] = FmFolderMeta(
                    pathOrUri = key,
                    customColorHex = o.optString("customColorHex").takeIf { it.isNotBlank() },
                    description = o.optString("description", ""),
                    note = o.optString("note", ""),
                    isPinned = o.optBoolean("isPinned", false),
                    isFavorite = o.optBoolean("isFavorite", false),
                    versionLabel = o.optString("versionLabel", "")
                )
            }
        }
        out
    }.getOrDefault(emptyMap())

    fun saveFolderMeta(metaMap: Map<String, FmFolderMeta>) {
        val arr = JSONArray()
        metaMap.values.forEach { m ->
            arr.put(JSONObject().apply {
                put("pathOrUri", m.pathOrUri)
                put("customColorHex", m.customColorHex.orEmpty())
                put("description", m.description)
                put("note", m.note)
                put("isPinned", m.isPinned)
                put("isFavorite", m.isFavorite)
                put("versionLabel", m.versionLabel)
            })
        }
        writeAtomic(folderMetaFile, arr.toString())
    }

    // --- Saved Searches ---

    fun loadSavedSearches(): List<FmSavedSearch> = runCatching {
        if (!savedSearchesFile.exists()) return emptyList()
        val arr = JSONArray(savedSearchesFile.readText(Charsets.UTF_8))
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val q = o.optJSONObject("query") ?: JSONObject()
            FmSavedSearch(
                id = o.optString("id"),
                name = o.optString("name", "Saved Search"),
                createdAtMs = o.optLong("createdAtMs", 0L),
                query = FmSearchQuery(
                    queryText = q.optString("queryText", ""),
                    extensionFilter = q.optString("extensionFilter", ""),
                    categoryFilter = FmCategory.entries.find { it.name == q.optString("categoryFilter") } ?: FmCategory.ALL,
                    minSizeBytes = q.optLong("minSizeBytes", 0L),
                    maxSizeBytes = q.optLong("maxSizeBytes", 0L),
                    includeContent = q.optBoolean("includeContent", false),
                    discoveryMode = q.optString("discoveryMode", "NONE")
                )
            )
        }
    }.getOrDefault(emptyList())

    fun saveSavedSearches(list: List<FmSavedSearch>) {
        val arr = JSONArray()
        list.take(50).forEach { s ->
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("name", s.name)
                put("createdAtMs", s.createdAtMs)
                put("query", JSONObject().apply {
                    put("queryText", s.query.queryText)
                    put("extensionFilter", s.query.extensionFilter)
                    put("categoryFilter", s.query.categoryFilter.name)
                    put("minSizeBytes", s.query.minSizeBytes)
                    put("maxSizeBytes", s.query.maxSizeBytes)
                    put("includeContent", s.query.includeContent)
                    put("discoveryMode", s.query.discoveryMode)
                })
            })
        }
        writeAtomic(savedSearchesFile, arr.toString())
    }

    // --- Operation Task History ---

    fun loadTasks(): List<FmTaskRecord> = runCatching {
        if (!tasksFile.exists()) return emptyList()
        val arr = JSONArray(tasksFile.readText(Charsets.UTF_8))
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            FmTaskRecord(
                id = o.optString("id"),
                title = o.optString("title"),
                operationType = o.optString("operationType"),
                status = FmTaskStatus.entries.find { it.name == o.optString("status") } ?: FmTaskStatus.COMPLETED,
                totalItems = o.optInt("totalItems", 1),
                completedItems = o.optInt("completedItems", 0),
                failedItems = o.optInt("failedItems", 0),
                detail = o.optString("detail", ""),
                errorMessage = o.optString("errorMessage").takeIf { it.isNotBlank() },
                startedAtMs = o.optLong("startedAtMs", 0L),
                finishedAtMs = o.optLong("finishedAtMs", 0L).takeIf { it > 0L }
            )
        }
    }.getOrDefault(emptyList())

    fun saveTasks(tasks: List<FmTaskRecord>) {
        val arr = JSONArray()
        tasks.take(200).forEach { t ->
            arr.put(JSONObject().apply {
                put("id", t.id)
                put("title", t.title)
                put("operationType", t.operationType)
                put("status", t.status.name)
                put("totalItems", t.totalItems)
                put("completedItems", t.completedItems)
                put("failedItems", t.failedItems)
                put("detail", t.detail)
                put("errorMessage", t.errorMessage.orEmpty())
                put("startedAtMs", t.startedAtMs)
                put("finishedAtMs", t.finishedAtMs ?: 0L)
            })
        }
        writeAtomic(tasksFile, arr.toString())
    }

    // --- Batch Rename Presets ---

    fun loadRenamePresets(): List<FmBatchRenameRule> = runCatching {
        if (!renamePresetsFile.exists()) return defaultRenamePresets()
        val arr = JSONArray(renamePresetsFile.readText(Charsets.UTF_8))
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            FmBatchRenameRule(
                id = o.optString("id"),
                name = o.optString("name"),
                prefix = o.optString("prefix"),
                suffix = o.optString("suffix"),
                findText = o.optString("findText"),
                replaceText = o.optString("replaceText"),
                addNumbering = o.optBoolean("addNumbering", false),
                startNumber = o.optInt("startNumber", 1),
                padDigits = o.optInt("padDigits", 2),
                appendDate = o.optBoolean("appendDate", false),
                caseMode = o.optString("caseMode", "KEEP"),
                preserveExtension = o.optBoolean("preserveExtension", true)
            )
        }.ifEmpty { defaultRenamePresets() }
    }.getOrDefault(defaultRenamePresets())

    fun saveRenamePresets(list: List<FmBatchRenameRule>) {
        val arr = JSONArray()
        list.take(40).forEach { r ->
            arr.put(JSONObject().apply {
                put("id", r.id)
                put("name", r.name)
                put("prefix", r.prefix)
                put("suffix", r.suffix)
                put("findText", r.findText)
                put("replaceText", r.replaceText)
                put("addNumbering", r.addNumbering)
                put("startNumber", r.startNumber)
                put("padDigits", r.padDigits)
                put("appendDate", r.appendDate)
                put("caseMode", r.caseMode)
                put("preserveExtension", r.preserveExtension)
            })
        }
        writeAtomic(renamePresetsFile, arr.toString())
    }

    private fun defaultRenamePresets() = listOf(
        FmBatchRenameRule(name = "Backup Release Prefix", prefix = "MetaTools_", appendDate = true, addNumbering = false),
        FmBatchRenameRule(name = "Sequential Numbering", addNumbering = true, startNumber = 1, padDigits = 3),
        FmBatchRenameRule(name = "Clean Lowercase", findText = " ", replaceText = "_", caseMode = "LOWER")
    )

    // --- Organization Rules (Manual Preview Only) ---

    fun loadOrgRules(): List<FmOrgRule> = runCatching {
        if (!orgRulesFile.exists()) return defaultOrgRules()
        val arr = JSONArray(orgRulesFile.readText(Charsets.UTF_8))
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            FmOrgRule(
                id = o.optString("id"),
                name = o.optString("name"),
                matchExtension = o.optString("matchExtension"),
                matchNameContains = o.optString("matchNameContains"),
                matchCategory = FmCategory.entries.find { it.name == o.optString("matchCategory") } ?: FmCategory.ALL,
                targetSubfolderName = o.optString("targetSubfolderName")
            )
        }.ifEmpty { defaultOrgRules() }
    }.getOrDefault(defaultOrgRules())

    fun saveOrgRules(rules: List<FmOrgRule>) {
        val arr = JSONArray()
        rules.take(60).forEach { r ->
            arr.put(JSONObject().apply {
                put("id", r.id)
                put("name", r.name)
                put("matchExtension", r.matchExtension)
                put("matchNameContains", r.matchNameContains)
                put("matchCategory", r.matchCategory.name)
                put("targetSubfolderName", r.targetSubfolderName)
            })
        }
        writeAtomic(orgRulesFile, arr.toString())
    }

    private fun defaultOrgRules() = listOf(
        FmOrgRule(name = "Move PDFs to Documents", matchCategory = FmCategory.PDF, targetSubfolderName = "Documents"),
        FmOrgRule(name = "Move Backups to Backups", matchCategory = FmCategory.BACKUPS, targetSubfolderName = "Backups"),
        FmOrgRule(name = "Move Archives to Archives", matchCategory = FmCategory.ARCHIVES, targetSubfolderName = "Archives"),
        FmOrgRule(name = "Move Images to Images", matchCategory = FmCategory.IMAGES, targetSubfolderName = "Images")
    )

    // --- Trash Manifest (Original Path Preservation) ---

    fun loadTrashManifest(): List<FmTrashEntry> = runCatching {
        if (!trashManifestFile.exists()) return emptyList()
        val arr = JSONArray(trashManifestFile.readText(Charsets.UTF_8))
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            FmTrashEntry(
                trashPath = o.optString("trashPath"),
                originalPath = o.optString("originalPath"),
                name = o.optString("name"),
                isDirectory = o.optBoolean("isDirectory", false),
                sizeBytes = o.optLong("sizeBytes", 0L),
                deletedAtMs = o.optLong("deletedAtMs", 0L)
            )
        }.filter { it.trashPath.isNotBlank() && it.originalPath.isNotBlank() }
    }.getOrDefault(emptyList())

    fun saveTrashManifest(entries: List<FmTrashEntry>) {
        val arr = JSONArray()
        entries.take(500).forEach { e ->
            arr.put(JSONObject().apply {
                put("trashPath", e.trashPath)
                put("originalPath", e.originalPath)
                put("name", e.name)
                put("isDirectory", e.isDirectory)
                put("sizeBytes", e.sizeBytes)
                put("deletedAtMs", e.deletedAtMs)
            })
        }
        writeAtomic(trashManifestFile, arr.toString())
    }

    private fun jsonList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
    }
}
