package com.example.data

import android.content.Context
import com.example.model.MappingFormatKind
import com.example.model.MappingOriginKind
import com.example.model.ParsedMappingBundle
import com.example.model.SavedMappingSourceRecord
import com.example.model.StudioChangeLogEntry
import com.example.model.StudioConfigDraft
import com.example.model.StudioConflictResolutionAction
import com.example.model.StudioExistingValueEdit
import com.example.model.StudioHistoryEntry
import com.example.model.StudioHistoryKind
import com.example.model.StudioMetadataOverride
import com.example.model.StudioNamedSession
import com.example.model.StudioStagedSubEntry
import com.example.model.StudioTypedValue
import com.example.model.StudioValueType
import com.example.model.StudioWorkingOverlay
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.util.UUID

/**
 * Local offline app-private storage for the Mapping Comparator & Backup Updater Studio.
 * Stores immutable working copies of imported mappings and backups under filesDir/mapping_updater_studio/
 * using atomic file writes so user originals are never overwritten and sessions survive interruption.
 */
object MappingUpdaterStorage {

    private const val PREFS_NAME = "metatools_updater_studio_v1"
    private const val KEY_SAVED_MAPPINGS = "saved_mappings"
    private const val KEY_HISTORY = "studio_history"
    private const val KEY_CHANGELOG = "studio_changelog"
    private const val KEY_SESSIONS = "studio_sessions"
    private const val KEY_CONFIG_DRAFTS = "studio_config_drafts"
    private const val KEY_RECENT_SEARCHES = "studio_recent_searches"
    private const val KEY_FAVORITE_SEARCHES = "studio_favorite_searches"
    private const val KEY_DIRTY_RECOVERY_FLAG = "studio_dirty_session"
    private const val KEY_PREV_ACTIVE_NAME = "prev_active_mapping_name"
    private const val KEY_AUTO_SAVE_ENABLED = "studio_autosave_enabled"
    private const val KEY_LAST_EXPORT_TREE_URI = "studio_last_export_tree_uri"
    private const val KEY_WORKFLOW_COLLAPSED = "studio_workflow_collapsed"

    private const val MAX_HISTORY = 120
    private const val MAX_CHANGELOG = 200
    private const val MAX_SEARCHES = 20
    private const val MAX_SESSIONS = 24
    private const val MAX_DRAFTS = 24
    private const val AUTO_SAVE_SESSION_ID = "__autosave__"

    data class PersistedSessionPayload(
        val sessionId: String,
        val baselineIsCustom: Boolean,
        val baselineSourceName: String,
        val targetSavedSourceId: String?,
        val backupInternalFileName: String?,
        val backupDisplayName: String?,
        val selectedUniversalKeys: Set<String>,
        val selectedSubKeys: Set<String>,
        val overlay: StudioWorkingOverlay
    )

    private fun rootDir(context: Context): File =
        File(context.filesDir, "mapping_updater_studio").apply { mkdirs() }

    private fun mappingsDir(context: Context): File =
        File(rootDir(context), "mappings").apply { mkdirs() }

    private fun backupsDir(context: Context): File =
        File(rootDir(context), "backups").apply { mkdirs() }

    private fun sessionsDir(context: Context): File =
        File(rootDir(context), "sessions").apply { mkdirs() }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // -------------------------------------------------------------------------
    // Preferences & Recovery Flags
    // -------------------------------------------------------------------------

    fun isAutoSaveEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_AUTO_SAVE_ENABLED, true)
    fun setAutoSaveEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_SAVE_ENABLED, enabled).apply()
    }

    fun hasInterruptedSession(context: Context): Boolean =
        prefs(context).getBoolean(KEY_DIRTY_RECOVERY_FLAG, false) &&
            File(sessionsDir(context), "$AUTO_SAVE_SESSION_ID.json").exists()

    fun setDirtySessionFlag(context: Context, dirty: Boolean) {
        prefs(context).edit().putBoolean(KEY_DIRTY_RECOVERY_FLAG, dirty).apply()
    }

    fun getLastExportTreeUri(context: Context): String? = prefs(context).getString(KEY_LAST_EXPORT_TREE_URI, null)
    fun setLastExportTreeUri(context: Context, uriString: String?) {
        prefs(context).edit().putString(KEY_LAST_EXPORT_TREE_URI, uriString).apply()
    }

    fun isWorkflowCollapsed(context: Context): Boolean = prefs(context).getBoolean(KEY_WORKFLOW_COLLAPSED, false)
    fun setWorkflowCollapsed(context: Context, collapsed: Boolean) {
        prefs(context).edit().putBoolean(KEY_WORKFLOW_COLLAPSED, collapsed).apply()
    }

    // -------------------------------------------------------------------------
    // Saved Mapping Library (SHA-256 deduplicated)
    // -------------------------------------------------------------------------

    fun listSavedMappings(context: Context): List<SavedMappingSourceRecord> {
        val raw = prefs(context).getString(KEY_SAVED_MAPPINGS, null) ?: return emptyList()
        val out = ArrayList<SavedMappingSourceRecord>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(
                    SavedMappingSourceRecord(
                        id = o.getString("id"),
                        displayName = o.getString("displayName"),
                        internalFileName = o.getString("internalFileName"),
                        originKind = runCatching { MappingOriginKind.valueOf(o.getString("originKind")) }.getOrDefault(MappingOriginKind.SAVED_LIBRARY),
                        formatKind = runCatching { MappingFormatKind.valueOf(o.getString("formatKind")) }.getOrDefault(MappingFormatKind.COLON_STRING_ARRAY),
                        byteSize = o.optLong("byteSize", 0L),
                        sha256 = o.optString("sha256", ""),
                        detectedVersion = o.optString("detectedVersion", "").ifEmpty { null },
                        universalCount = o.optInt("universalCount", 0),
                        subFlagCount = o.optInt("subFlagCount", 0),
                        importedAt = o.optLong("importedAt", 0L),
                        isFavorite = o.optBoolean("isFavorite", false),
                        uriString = o.optString("uriString", "").ifEmpty { null }
                    )
                )
            }
        }
        return out.sortedWith(compareByDescending<SavedMappingSourceRecord> { it.isFavorite }.thenByDescending { it.importedAt })
    }

    private fun saveMappingRecords(context: Context, list: List<SavedMappingSourceRecord>) {
        val arr = JSONArray()
        for (r in list) {
            arr.put(JSONObject().apply {
                put("id", r.id)
                put("displayName", r.displayName)
                put("internalFileName", r.internalFileName)
                put("originKind", r.originKind.name)
                put("formatKind", r.formatKind.name)
                put("byteSize", r.byteSize)
                put("sha256", r.sha256)
                put("detectedVersion", r.detectedVersion ?: "")
                put("universalCount", r.universalCount)
                put("subFlagCount", r.subFlagCount)
                put("importedAt", r.importedAt)
                put("isFavorite", r.isFavorite)
                put("uriString", r.uriString ?: "")
            })
        }
        prefs(context).edit().putString(KEY_SAVED_MAPPINGS, arr.toString()).apply()
    }

    /**
     * Persists a parsed mapping bundle as normalized colon-delimited JSON array using atomic writes.
     * Deduplicates automatically by SHA-256. Returns (record, wasDuplicate).
     */
    fun saveMappingBundle(
        context: Context,
        bundle: ParsedMappingBundle,
        uriString: String? = null
    ): Pair<SavedMappingSourceRecord, Boolean> {
        val existing = listSavedMappings(context).toMutableList()
        val dupIdx = existing.indexOfFirst { it.sha256.isNotEmpty() && it.sha256 == bundle.sha256 }
        if (dupIdx >= 0) {
            val prev = existing[dupIdx]
            val targetFile = File(mappingsDir(context), prev.internalFileName)
            if (targetFile.exists()) {
                val refreshed = prev.copy(importedAt = System.currentTimeMillis(), uriString = uriString ?: prev.uriString)
                existing[dupIdx] = refreshed
                saveMappingRecords(context, existing)
                return refreshed to true
            }
        }
        val id = "msrc_${UUID.randomUUID().toString().take(8)}"
        val fileName = "$id.json"
        val outFile = File(mappingsDir(context), fileName)
        writeBundleAsColonJsonFile(outFile, bundle)
        val record = SavedMappingSourceRecord(
            id = id,
            displayName = bundle.displayName,
            internalFileName = fileName,
            originKind = bundle.originKind,
            formatKind = bundle.formatKind,
            byteSize = outFile.length(),
            sha256 = bundle.sha256,
            detectedVersion = bundle.detectedVersion,
            universalCount = bundle.totalUniversalFlags,
            subFlagCount = bundle.totalSubFlags,
            importedAt = System.currentTimeMillis(),
            isFavorite = false,
            uriString = uriString
        )
        existing.add(0, record)
        // Cap library at 30 non-favorite entries to keep app storage tidy
        if (existing.size > 30) {
            val victim = existing.lastOrNull { !it.isFavorite && it.id != id }
            if (victim != null) {
                File(mappingsDir(context), victim.internalFileName).delete()
                existing.remove(victim)
            }
        }
        saveMappingRecords(context, existing)
        return record to false
    }

    fun getSavedMappingFile(context: Context, record: SavedMappingSourceRecord): File? {
        val safe = File(record.internalFileName).name
        val f = File(mappingsDir(context), safe)
        return if (f.exists()) f else null
    }

    fun getSavedMappingById(context: Context, id: String): SavedMappingSourceRecord? =
        listSavedMappings(context).firstOrNull { it.id == id }

    fun toggleSavedMappingFavorite(context: Context, id: String): List<SavedMappingSourceRecord> {
        val updated = listSavedMappings(context).map { if (it.id == id) it.copy(isFavorite = !it.isFavorite) else it }
        saveMappingRecords(context, updated)
        return listSavedMappings(context)
    }

    fun renameSavedMapping(context: Context, id: String, newName: String): List<SavedMappingSourceRecord> {
        val clean = newName.trim().ifEmpty { return listSavedMappings(context) }
        val updated = listSavedMappings(context).map { if (it.id == id) it.copy(displayName = clean) else it }
        saveMappingRecords(context, updated)
        return listSavedMappings(context)
    }

    fun deleteSavedMapping(context: Context, id: String): List<SavedMappingSourceRecord> {
        val current = listSavedMappings(context)
        current.firstOrNull { it.id == id }?.let {
            File(mappingsDir(context), File(it.internalFileName).name).delete()
        }
        val remaining = current.filterNot { it.id == id }
        saveMappingRecords(context, remaining)
        return remaining
    }

    // Previous active mapping snapshot (for baseline quick-switch/restore)
    fun savePreviousActiveSnapshot(context: Context, bundle: ParsedMappingBundle) {
        val file = File(mappingsDir(context), "previous_active_snapshot.json")
        writeBundleAsColonJsonFile(file, bundle)
        prefs(context).edit().putString(KEY_PREV_ACTIVE_NAME, bundle.displayName).apply()
    }

    fun getPreviousActiveSnapshot(context: Context): Pair<String, File>? {
        val file = File(mappingsDir(context), "previous_active_snapshot.json")
        if (!file.exists()) return null
        val name = prefs(context).getString(KEY_PREV_ACTIVE_NAME, null) ?: "Previous Active Mapping"
        return name to file
    }

    private fun writeBundleAsColonJsonFile(target: File, bundle: ParsedMappingBundle) {
        StreamingJsonIo.writeFileAtomic(target) { bw ->
            bw.write("[\n")
            val flags = bundle.flags
            for (i in flags.indices) {
                val f = flags[i]
                val line = if (f.originalEntry.contains(':')) {
                    f.originalEntry
                } else {
                    buildString {
                        append(f.code).append(':').append(f.name)
                        for (sf in f.subFlags) {
                            append(':').append(sf.code).append(':').append(sf.name)
                        }
                    }
                }
                bw.write(JSONObject.quote(line))
                if (i < flags.lastIndex) bw.write(",\n") else bw.write("\n")
            }
            bw.write("]")
        }
    }

    // -------------------------------------------------------------------------
    // Immutable Backup Working Copy (never mutates user's original document)
    // -------------------------------------------------------------------------

    fun copyBackupStreamToPrivateCopy(context: Context, inputStream: InputStream): String {
        val name = "bkp_${UUID.randomUUID().toString().take(8)}.json"
        val dest = File(backupsDir(context), name)
        val tmp = File(backupsDir(context), "$name.tmp")
        tmp.outputStream().buffered(65536).use { out ->
            val buf = ByteArray(65536)
            while (true) {
                val n = inputStream.read(buf)
                if (n < 0) break
                out.write(buf, 0, n)
            }
            out.flush()
        }
        if (dest.exists()) dest.delete()
        if (!tmp.renameTo(dest)) {
            tmp.copyTo(dest, overwrite = true)
            tmp.delete()
        }
        pruneUnusedBackupCopies(context, keepFileName = name)
        return name
    }

    fun copyBackupTextToPrivateCopy(context: Context, text: String): String {
        val name = "bkp_${UUID.randomUUID().toString().take(8)}.json"
        val dest = File(backupsDir(context), name)
        StreamingJsonIo.writeFileAtomic(dest) { it.write(text) }
        pruneUnusedBackupCopies(context, keepFileName = name)
        return name
    }

    fun getBackupPrivateFile(context: Context, internalFileName: String?): File? {
        if (internalFileName.isNullOrBlank()) return null
        val safe = File(internalFileName).name
        val f = File(backupsDir(context), safe)
        return if (f.exists()) f else null
    }

    private fun pruneUnusedBackupCopies(context: Context, keepFileName: String) {
        val referenced = listNamedSessions(context, includeAutoSave = true)
            .mapNotNullTo(HashSet()) { it.backupInternalFileName }
        referenced.add(keepFileName)
        backupsDir(context).listFiles()?.forEach { file ->
            if (file.isFile && file.name !in referenced && System.currentTimeMillis() - file.lastModified() > 60_000L) {
                file.delete()
            }
        }
    }

    // -------------------------------------------------------------------------
    // Named Sessions & Auto-Save Draft Recovery
    // -------------------------------------------------------------------------

    fun listNamedSessions(context: Context, includeAutoSave: Boolean = false): List<StudioNamedSession> {
        val raw = prefs(context).getString(KEY_SESSIONS, null) ?: return emptyList()
        val out = ArrayList<StudioNamedSession>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val isAuto = o.optBoolean("isAutoSave", false)
                if (!includeAutoSave && isAuto) continue
                out.add(
                    StudioNamedSession(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        createdAt = o.optLong("createdAt", 0L),
                        updatedAt = o.optLong("updatedAt", 0L),
                        baselineSourceName = o.optString("baselineSourceName", "Built-In"),
                        baselineIsCustom = o.optBoolean("baselineIsCustom", false),
                        targetSavedSourceId = o.optString("targetSavedSourceId", "").ifEmpty { null },
                        targetDisplayName = o.optString("targetDisplayName", "").ifEmpty { null },
                        backupInternalFileName = o.optString("backupInternalFileName", "").ifEmpty { null },
                        backupDisplayName = o.optString("backupDisplayName", "").ifEmpty { null },
                        summaryText = o.optString("summaryText", ""),
                        addedCount = o.optInt("addedCount", 0),
                        modifiedCount = o.optInt("modifiedCount", 0),
                        selectedUniversalCount = o.optInt("selectedUniversalCount", 0),
                        selectedSubCount = o.optInt("selectedSubCount", 0),
                        isAutoSave = isAuto
                    )
                )
            }
        }
        return out.sortedByDescending { it.updatedAt }
    }

    private fun writeSessionList(context: Context, list: List<StudioNamedSession>) {
        val arr = JSONArray()
        for (s in list) {
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("name", s.name)
                put("createdAt", s.createdAt)
                put("updatedAt", s.updatedAt)
                put("baselineSourceName", s.baselineSourceName)
                put("baselineIsCustom", s.baselineIsCustom)
                put("targetSavedSourceId", s.targetSavedSourceId ?: "")
                put("targetDisplayName", s.targetDisplayName ?: "")
                put("backupInternalFileName", s.backupInternalFileName ?: "")
                put("backupDisplayName", s.backupDisplayName ?: "")
                put("summaryText", s.summaryText)
                put("addedCount", s.addedCount)
                put("modifiedCount", s.modifiedCount)
                put("selectedUniversalCount", s.selectedUniversalCount)
                put("selectedSubCount", s.selectedSubCount)
                put("isAutoSave", s.isAutoSave)
            })
        }
        prefs(context).edit().putString(KEY_SESSIONS, arr.toString()).apply()
    }

    fun saveSession(
        context: Context,
        name: String,
        payload: PersistedSessionPayload,
        targetDisplayName: String?,
        isAutoSave: Boolean = false
    ): StudioNamedSession {
        val now = System.currentTimeMillis()
        val id = if (isAutoSave) AUTO_SAVE_SESSION_ID else "sess_${UUID.randomUUID().toString().take(8)}"
        val file = File(sessionsDir(context), "$id.json")
        val json = serializeSessionPayload(payload.copy(sessionId = id))
        StreamingJsonIo.writeFileAtomic(file) { it.write(json) }

        val meta = StudioNamedSession(
            id = id,
            name = if (isAutoSave) "Auto-Saved Draft" else name.trim().ifEmpty { "Studio Session" },
            createdAt = now,
            updatedAt = now,
            baselineSourceName = payload.baselineSourceName,
            baselineIsCustom = payload.baselineIsCustom,
            targetSavedSourceId = payload.targetSavedSourceId,
            targetDisplayName = targetDisplayName,
            backupInternalFileName = payload.backupInternalFileName,
            backupDisplayName = payload.backupDisplayName,
            summaryText = "+${payload.overlay.addedCount} added • ~${payload.overlay.modifiedExistingCount} edited",
            addedCount = payload.overlay.addedCount,
            modifiedCount = payload.overlay.modifiedExistingCount,
            selectedUniversalCount = payload.selectedUniversalKeys.size,
            selectedSubCount = payload.selectedSubKeys.size,
            isAutoSave = isAutoSave
        )
        val all = listNamedSessions(context, includeAutoSave = true).filterNot { it.id == id }.toMutableList()
        all.add(0, meta)
        val trimmed = all.take(MAX_SESSIONS)
        writeSessionList(context, trimmed)
        if (isAutoSave) setDirtySessionFlag(context, true)
        return meta
    }

    fun loadSessionPayload(context: Context, sessionId: String): PersistedSessionPayload? {
        val safe = File(sessionId).name
        val file = File(sessionsDir(context), "$safe.json")
        if (!file.exists()) return null
        return runCatching { deserializeSessionPayload(file.readText(Charsets.UTF_8)) }.getOrNull()
    }

    fun loadAutoSavePayload(context: Context): PersistedSessionPayload? =
        loadSessionPayload(context, AUTO_SAVE_SESSION_ID)

    fun clearAutoSave(context: Context) {
        File(sessionsDir(context), "$AUTO_SAVE_SESSION_ID.json").delete()
        val rest = listNamedSessions(context, includeAutoSave = true).filterNot { it.id == AUTO_SAVE_SESSION_ID }
        writeSessionList(context, rest)
        setDirtySessionFlag(context, false)
    }

    fun renameSession(context: Context, sessionId: String, newName: String): List<StudioNamedSession> {
        val clean = newName.trim().ifEmpty { return listNamedSessions(context) }
        val updated = listNamedSessions(context, includeAutoSave = true).map {
            if (it.id == sessionId) it.copy(name = clean, updatedAt = System.currentTimeMillis()) else it
        }
        writeSessionList(context, updated)
        return listNamedSessions(context)
    }

    fun duplicateSession(context: Context, sessionId: String): List<StudioNamedSession> {
        val meta = listNamedSessions(context, includeAutoSave = true).firstOrNull { it.id == sessionId }
            ?: return listNamedSessions(context)
        val payload = loadSessionPayload(context, sessionId) ?: return listNamedSessions(context)
        saveSession(context, "${meta.name} (Copy)", payload, meta.targetDisplayName, isAutoSave = false)
        return listNamedSessions(context)
    }

    fun deleteSession(context: Context, sessionId: String): List<StudioNamedSession> {
        File(sessionsDir(context), "${File(sessionId).name}.json").delete()
        val rest = listNamedSessions(context, includeAutoSave = true).filterNot { it.id == sessionId }
        writeSessionList(context, rest)
        return listNamedSessions(context)
    }

    // -------------------------------------------------------------------------
    // Configuration Drafts (Category 9 #22 & #23)
    // -------------------------------------------------------------------------

    fun listConfigDrafts(context: Context): List<StudioConfigDraft> {
        val raw = prefs(context).getString(KEY_CONFIG_DRAFTS, null) ?: return emptyList()
        val out = ArrayList<StudioConfigDraft>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(
                    StudioConfigDraft(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        savedAt = o.optLong("savedAt", 0L),
                        entryCount = o.optInt("entryCount", 0),
                        entriesJson = o.getString("entriesJson")
                    )
                )
            }
        }
        return out.sortedByDescending { it.savedAt }
    }

    fun saveConfigDraft(context: Context, name: String, overlay: StudioWorkingOverlay): List<StudioConfigDraft> {
        val map = JSONObject()
        var count = 0
        for ((pk, st) in overlay.stagedEntries) {
            if (st.value.isConfigured) {
                map.put(pk, serializeTypedValue(st.value))
                count++
            }
        }
        for (edit in overlay.existingEdits.values) {
            map.put("${edit.universalCode}\u0000${edit.subCode}", serializeTypedValue(edit.updatedValue))
            count++
        }
        val draft = StudioConfigDraft(
            id = "dft_${UUID.randomUUID().toString().take(8)}",
            name = name.trim().ifEmpty { "Config Draft" },
            savedAt = System.currentTimeMillis(),
            entryCount = count,
            entriesJson = map.toString()
        )
        val next = (listOf(draft) + listConfigDrafts(context)).take(MAX_DRAFTS)
        val arr = JSONArray()
        for (d in next) {
            arr.put(JSONObject().apply {
                put("id", d.id)
                put("name", d.name)
                put("savedAt", d.savedAt)
                put("entryCount", d.entryCount)
                put("entriesJson", d.entriesJson)
            })
        }
        prefs(context).edit().putString(KEY_CONFIG_DRAFTS, arr.toString()).apply()
        return next
    }

    fun parseConfigDraftValues(draft: StudioConfigDraft): Map<String, StudioTypedValue> {
        val out = LinkedHashMap<String, StudioTypedValue>()
        runCatching {
            val obj = JSONObject(draft.entriesJson)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                out[k] = deserializeTypedValue(obj.getJSONObject(k))
            }
        }
        return out
    }

    fun deleteConfigDraft(context: Context, id: String): List<StudioConfigDraft> {
        val next = listConfigDrafts(context).filterNot { it.id == id }
        val arr = JSONArray()
        for (d in next) {
            arr.put(JSONObject().apply {
                put("id", d.id)
                put("name", d.name)
                put("savedAt", d.savedAt)
                put("entryCount", d.entryCount)
                put("entriesJson", d.entriesJson)
            })
        }
        prefs(context).edit().putString(KEY_CONFIG_DRAFTS, arr.toString()).apply()
        return next
    }

    // -------------------------------------------------------------------------
    // History, Change Log, Recent & Favorite Searches
    // -------------------------------------------------------------------------

    fun listHistory(context: Context): List<StudioHistoryEntry> {
        val raw = prefs(context).getString(KEY_HISTORY, null) ?: return emptyList()
        val out = ArrayList<StudioHistoryEntry>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(
                    StudioHistoryEntry(
                        id = o.getString("id"),
                        kind = runCatching { StudioHistoryKind.valueOf(o.getString("kind")) }.getOrDefault(StudioHistoryKind.COMPARISON),
                        title = o.getString("title"),
                        detail = o.optString("detail", ""),
                        timestamp = o.optLong("timestamp", 0L),
                        success = o.optBoolean("success", true)
                    )
                )
            }
        }
        return out
    }

    fun appendHistory(context: Context, kind: StudioHistoryKind, title: String, detail: String, success: Boolean = true): List<StudioHistoryEntry> {
        val entry = StudioHistoryEntry(
            id = "h_${UUID.randomUUID().toString().take(8)}",
            kind = kind,
            title = title,
            detail = detail,
            timestamp = System.currentTimeMillis(),
            success = success
        )
        val next = (listOf(entry) + listHistory(context)).take(MAX_HISTORY)
        val arr = JSONArray()
        for (h in next) {
            arr.put(JSONObject().apply {
                put("id", h.id)
                put("kind", h.kind.name)
                put("title", h.title)
                put("detail", h.detail)
                put("timestamp", h.timestamp)
                put("success", h.success)
            })
        }
        prefs(context).edit().putString(KEY_HISTORY, arr.toString()).apply()
        return next
    }

    fun clearHistory(context: Context) {
        prefs(context).edit().remove(KEY_HISTORY).apply()
    }

    fun listChangeLog(context: Context): List<StudioChangeLogEntry> {
        val raw = prefs(context).getString(KEY_CHANGELOG, null) ?: return emptyList()
        val out = ArrayList<StudioChangeLogEntry>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(StudioChangeLogEntry(o.getString("id"), o.optLong("timestamp", 0L), o.optString("category", ""), o.optString("summary", "")))
            }
        }
        return out
    }

    fun appendChangeLog(context: Context, category: String, summary: String): List<StudioChangeLogEntry> {
        val entry = StudioChangeLogEntry("cl_${UUID.randomUUID().toString().take(8)}", System.currentTimeMillis(), category, summary)
        val next = (listOf(entry) + listChangeLog(context)).take(MAX_CHANGELOG)
        val arr = JSONArray()
        for (c in next) {
            arr.put(JSONObject().apply {
                put("id", c.id)
                put("timestamp", c.timestamp)
                put("category", c.category)
                put("summary", c.summary)
            })
        }
        prefs(context).edit().putString(KEY_CHANGELOG, arr.toString()).apply()
        return next
    }

    fun clearChangeLog(context: Context) {
        prefs(context).edit().remove(KEY_CHANGELOG).apply()
    }

    fun listRecentSearches(context: Context): List<String> = readStringList(context, KEY_RECENT_SEARCHES)
    fun recordRecentSearch(context: Context, query: String): List<String> {
        val clean = query.trim()
        if (clean.length < 2) return listRecentSearches(context)
        val next = (listOf(clean) + listRecentSearches(context).filterNot { it.equals(clean, ignoreCase = true) }).take(MAX_SEARCHES)
        writeStringList(context, KEY_RECENT_SEARCHES, next)
        return next
    }
    fun clearRecentSearches(context: Context) {
        prefs(context).edit().remove(KEY_RECENT_SEARCHES).apply()
    }

    fun listFavoriteSearches(context: Context): List<String> = readStringList(context, KEY_FAVORITE_SEARCHES)
    fun toggleFavoriteSearch(context: Context, query: String): List<String> {
        val clean = query.trim()
        if (clean.isEmpty()) return listFavoriteSearches(context)
        val cur = listFavoriteSearches(context)
        val next = if (cur.any { it.equals(clean, ignoreCase = true) }) {
            cur.filterNot { it.equals(clean, ignoreCase = true) }
        } else {
            (listOf(clean) + cur).take(MAX_SEARCHES)
        }
        writeStringList(context, KEY_FAVORITE_SEARCHES, next)
        return next
    }

    private fun readStringList(context: Context, key: String): List<String> {
        val raw = prefs(context).getString(key, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { arr.getString(it) }
        }.getOrDefault(emptyList())
    }

    private fun writeStringList(context: Context, key: String, list: List<String>) {
        val arr = JSONArray()
        list.forEach { arr.put(it) }
        prefs(context).edit().putString(key, arr.toString()).apply()
    }

    // -------------------------------------------------------------------------
    // JSON Serialization Helpers
    // -------------------------------------------------------------------------

    private fun serializeTypedValue(v: StudioTypedValue): JSONObject = JSONObject().apply {
        put("t", v.type.name)
        put("r", v.rawText)
        if (v.boolValue != null) put("b", v.boolValue)
        if (v.fromTemplate) put("ft", true)
    }

    private fun deserializeTypedValue(o: JSONObject): StudioTypedValue {
        val type = runCatching { StudioValueType.valueOf(o.getString("t")) }.getOrDefault(StudioValueType.UNCONFIGURED)
        val raw = o.optString("r", "")
        val boolVal = if (o.has("b")) o.getBoolean("b") else null
        val ft = o.optBoolean("ft", false)
        return StudioTypedValue(type, raw, boolVal, ft)
    }

    private fun serializeSessionPayload(p: PersistedSessionPayload): String {
        val root = JSONObject()
        root.put("sessionId", p.sessionId)
        root.put("baselineIsCustom", p.baselineIsCustom)
        root.put("baselineSourceName", p.baselineSourceName)
        root.put("targetSavedSourceId", p.targetSavedSourceId ?: "")
        root.put("backupInternalFileName", p.backupInternalFileName ?: "")
        root.put("backupDisplayName", p.backupDisplayName ?: "")
        root.put("selU", JSONArray(p.selectedUniversalKeys.toList()))
        root.put("selS", JSONArray(p.selectedSubKeys.toList()))

        val ov = p.overlay
        val ovObj = JSONObject()
        val stagedArr = JSONArray()
        for (pk in ov.stagedOrder) {
            val st = ov.stagedEntries[pk] ?: continue
            stagedArr.put(JSONObject().apply {
                put("uc", st.universalCode)
                put("un", st.universalName)
                put("sc", st.subCode)
                put("sn", st.subName)
                put("cat", st.category)
                put("v", serializeTypedValue(st.value))
                put("dv", serializeTypedValue(st.defaultValueSnapshot))
                put("cm", st.isCommittedToBackup)
            })
        }
        ovObj.put("staged", stagedArr)

        val editsArr = JSONArray()
        for (ed in ov.existingEdits.values) {
            editsArr.put(JSONObject().apply {
                put("sk", ed.slotKey)
                put("uc", ed.universalCode)
                put("sc", ed.subCode)
                put("sn", ed.subName)
                put("cat", ed.category)
                put("ov", serializeTypedValue(ed.originalValue))
                put("uv", serializeTypedValue(ed.updatedValue))
            })
        }
        ovObj.put("edits", editsArr)
        ovObj.put("skipped", JSONArray(ov.skippedPairKeys.toList()))

        val resObj = JSONObject()
        for ((cid, act) in ov.conflictResolutions) resObj.put(cid, act.name)
        ovObj.put("resolutions", resObj)

        val lblObj = JSONObject()
        for ((uc, nm) in ov.labelMetadataOverrides) lblObj.put(uc, nm)
        ovObj.put("labels", lblObj)

        val mo = ov.metadataOverride
        ovObj.put("metaOverride", JSONObject().apply {
            put("use", mo.useOverride)
            put("name", mo.name ?: "")
            put("author", mo.author ?: "")
            put("version", mo.version ?: "")
            put("releaseDate", mo.releaseDate ?: "")
            put("changelog", mo.changelog ?: "")
            put("backupId", mo.backupId ?: "")
            put("releaseId", mo.releaseId ?: "")
        })
        root.put("overlay", ovObj)
        return root.toString()
    }

    private fun deserializeSessionPayload(raw: String): PersistedSessionPayload {
        val root = JSONObject(raw)
        val selU = LinkedHashSet<String>()
        root.optJSONArray("selU")?.let { a -> for (i in 0 until a.length()) selU.add(a.getString(i)) }
        val selS = LinkedHashSet<String>()
        root.optJSONArray("selS")?.let { a -> for (i in 0 until a.length()) selS.add(a.getString(i)) }

        val ovObj = root.optJSONObject("overlay") ?: JSONObject()
        val staged = LinkedHashMap<String, StudioStagedSubEntry>()
        val stagedOrder = ArrayList<String>()
        ovObj.optJSONArray("staged")?.let { a ->
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                val entry = StudioStagedSubEntry(
                    universalCode = o.getString("uc"),
                    universalName = o.optString("un", ""),
                    subCode = o.getString("sc"),
                    subName = o.optString("sn", ""),
                    category = o.optString("cat", "Other"),
                    value = deserializeTypedValue(o.getJSONObject("v")),
                    defaultValueSnapshot = o.optJSONObject("dv")?.let { deserializeTypedValue(it) } ?: StudioTypedValue.UNCONFIGURED,
                    isCommittedToBackup = o.optBoolean("cm", true)
                )
                staged[entry.pairKey] = entry
                stagedOrder.add(entry.pairKey)
            }
        }
        val edits = LinkedHashMap<String, StudioExistingValueEdit>()
        ovObj.optJSONArray("edits")?.let { a ->
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                val ed = StudioExistingValueEdit(
                    slotKey = o.getString("sk"),
                    universalCode = o.getString("uc"),
                    subCode = o.getString("sc"),
                    subName = o.optString("sn", ""),
                    category = o.optString("cat", "Other"),
                    originalValue = deserializeTypedValue(o.getJSONObject("ov")),
                    updatedValue = deserializeTypedValue(o.getJSONObject("uv"))
                )
                edits[ed.slotKey] = ed
            }
        }
        val skipped = LinkedHashSet<String>()
        ovObj.optJSONArray("skipped")?.let { a -> for (i in 0 until a.length()) skipped.add(a.getString(i)) }

        val resolutions = LinkedHashMap<String, StudioConflictResolutionAction>()
        ovObj.optJSONObject("resolutions")?.let { o ->
            val it = o.keys()
            while (it.hasNext()) {
                val k = it.next()
                resolutions[k] = runCatching { StudioConflictResolutionAction.valueOf(o.getString(k)) }.getOrDefault(StudioConflictResolutionAction.UNRESOLVED)
            }
        }
        val labels = LinkedHashMap<String, String>()
        ovObj.optJSONObject("labels")?.let { o ->
            val it = o.keys()
            while (it.hasNext()) {
                val k = it.next()
                labels[k] = o.getString(k)
            }
        }
        val moObj = ovObj.optJSONObject("metaOverride")
        val metaOv = if (moObj != null) {
            StudioMetadataOverride(
                name = moObj.optString("name", "").ifEmpty { null },
                author = moObj.optString("author", "").ifEmpty { null },
                version = moObj.optString("version", "").ifEmpty { null },
                releaseDate = moObj.optString("releaseDate", "").ifEmpty { null },
                changelog = moObj.optString("changelog", "").ifEmpty { null },
                backupId = moObj.optString("backupId", "").ifEmpty { null },
                releaseId = moObj.optString("releaseId", "").ifEmpty { null },
                useOverride = moObj.optBoolean("use", false)
            )
        } else StudioMetadataOverride()

        return PersistedSessionPayload(
            sessionId = root.optString("sessionId", ""),
            baselineIsCustom = root.optBoolean("baselineIsCustom", false),
            baselineSourceName = root.optString("baselineSourceName", "Built-In"),
            targetSavedSourceId = root.optString("targetSavedSourceId", "").ifEmpty { null },
            backupInternalFileName = root.optString("backupInternalFileName", "").ifEmpty { null },
            backupDisplayName = root.optString("backupDisplayName", "").ifEmpty { null },
            selectedUniversalKeys = selU,
            selectedSubKeys = selS,
            overlay = StudioWorkingOverlay(
                stagedEntries = staged,
                stagedOrder = stagedOrder,
                existingEdits = edits,
                skippedPairKeys = skipped,
                labelMetadataOverrides = labels,
                conflictResolutions = resolutions,
                metadataOverride = metaOv
            )
        )
    }
}
