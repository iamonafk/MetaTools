package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import com.example.model.ConflictResolutionAction
import com.example.model.SavedFlagDraft
import com.example.model.SavedSelectionGroup
import com.example.model.TransferFileMetadata
import com.example.model.TransferFileSide
import com.example.model.TransferFilterType
import com.example.model.TransferHistoryEntry
import com.example.model.TransferPreset
import com.example.model.TransferSnapshotRecord
import com.example.model.TransferSortOption
import com.example.model.TransferSubFlag
import com.example.model.TransferUniversalFlag
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object FlagTransferStorage {

    private const val PREFS_NAME = "metatools_flag_transfer_manager"
    private const val KEY_SELECTION_GROUPS = "selection_groups_v1"
    private const val KEY_SAVED_DRAFTS = "saved_flag_drafts_v1"
    private const val KEY_PRESETS = "transfer_presets_v1"
    private const val KEY_HISTORY = "transfer_history_v1"
    private const val KEY_PINNED_KEYS = "pinned_flag_keys_v1"
    private const val KEY_BOOKMARKED_KEYS = "bookmarked_flag_keys_v1"
    private const val KEY_RECENT_SEARCHES = "transfer_recent_searches_v1"
    private const val KEY_DEFAULT_CONFLICT_ACTION = "default_conflict_action_v1"
    private const val KEY_SNAPSHOT_INDEX = "transfer_snapshots_index_v1"
    private const val KEY_PENDING_BATCH_RECOVERY = "pending_batch_recovery_v1"

    private const val SESSION_FILE_A = "transfer_session_file_a.json"
    private const val SESSION_FILE_B = "transfer_session_file_b.json"

    data class UriFileDetails(
        val displayName: String,
        val sizeBytes: Long,
        val lastModifiedMillis: Long?
    )

    fun queryUriDetails(context: Context, uri: Uri, fallbackName: String): UriFileDetails {
        var name = fallbackName
        var size = 0L
        var modified: Long? = null
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0) {
                        cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { name = it }
                    }
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        size = cursor.getLong(sizeIdx)
                    }
                    val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                    if (modIdx >= 0 && !cursor.isNull(modIdx)) {
                        val valMod = cursor.getLong(modIdx)
                        if (valMod > 0L) modified = valMod
                    }
                }
            }
        } catch (_: Exception) {
        }
        return UriFileDetails(name, size, modified)
    }

    /**
     * Atomic file write to internal storage using temp file + rename so files are never partially written.
     */
    fun writeFileAtomically(targetFile: File, content: String) {
        targetFile.parentFile?.let { if (!it.exists()) it.mkdirs() }
        val tmp = File(targetFile.parentFile, "${targetFile.name}.tmp.${System.currentTimeMillis()}")
        tmp.outputStream().bufferedWriter(Charsets.UTF_8).use { writer ->
            writer.write(content)
            writer.flush()
        }
        if (targetFile.exists()) {
            targetFile.delete()
        }
        if (!tmp.renameTo(targetFile)) {
            tmp.copyTo(targetFile, overwrite = true)
            tmp.delete()
        }
    }

    fun writeUriSafely(context: Context, uri: Uri, content: String) {
        // Stage to cache atomically first to catch serialization/OOM issues before touching destination URI
        val stageFile = File(context.cacheDir, "export_stage_${System.currentTimeMillis()}.json")
        try {
            writeFileAtomically(stageFile, content)
            val stream = context.contentResolver.openOutputStream(uri, "wt")
                ?: context.contentResolver.openOutputStream(uri)
                ?: throw IllegalStateException("Cannot open destination URI for writing.")
            stream.use { out ->
                stageFile.inputStream().use { inp ->
                    inp.copyTo(out, bufferSize = 32 * 1024)
                }
                out.flush()
            }
        } finally {
            stageFile.delete()
        }
    }

    // --- Automatic Snapshots (Features 81-84) ---

    private fun snapshotsDir(context: Context): File =
        File(context.filesDir, "transfer_snapshots").apply { if (!exists()) mkdirs() }

    fun createSnapshot(
        context: Context,
        side: TransferFileSide,
        flags: List<TransferUniversalFlag>,
        metadata: TransferFileMetadata
    ): TransferSnapshotRecord {
        val record = TransferSnapshotRecord(
            side = side,
            fileName = metadata.fileName,
            flagCount = flags.size,
            subFlagCount = flags.sumOf { it.subFlags.size }
        )
        val payload = JSONObject().apply {
            put("side", side.name)
            put("fileName", metadata.fileName)
            put("format", metadata.format.name)
            put("checksum", metadata.checksum)
            put("json", FlagTransferParserEngine.serializeToJsonString(flags, metadata, pretty = false))
        }.toString()
        writeFileAtomically(File(snapshotsDir(context), "${record.id}.json"), payload)

        val current = loadSnapshotRecords(context).toMutableList()
        current.add(0, record)
        val trimmed = current.take(20)
        val keepIds = trimmed.map { "${it.id}.json" }.toSet()
        snapshotsDir(context).listFiles()?.forEach { f ->
            if (!keepIds.contains(f.name)) f.delete()
        }
        saveSnapshotIndex(context, trimmed)
        return record
    }

    fun loadSnapshotRecords(context: Context): List<TransferSnapshotRecord> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SNAPSHOT_INDEX, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                TransferSnapshotRecord(
                    id = o.getString("id"),
                    side = runCatching { TransferFileSide.valueOf(o.getString("side")) }.getOrDefault(TransferFileSide.FILE_A),
                    fileName = o.getString("fileName"),
                    flagCount = o.optInt("flagCount", 0),
                    subFlagCount = o.optInt("subFlagCount", 0),
                    timestamp = o.optLong("timestamp", 0L)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun readSnapshotPayload(context: Context, snapshotId: String): Pair<String, String>? {
        val file = File(snapshotsDir(context), "$snapshotId.json")
        if (!file.exists()) return null
        return try {
            val obj = JSONObject(file.readText())
            obj.getString("fileName") to obj.getString("json")
        } catch (_: Exception) {
            null
        }
    }

    private fun saveSnapshotIndex(context: Context, list: List<TransferSnapshotRecord>) {
        val arr = JSONArray()
        list.forEach { s ->
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("side", s.side.name)
                put("fileName", s.fileName)
                put("flagCount", s.flagCount)
                put("subFlagCount", s.subFlagCount)
                put("timestamp", s.timestamp)
            })
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_SNAPSHOT_INDEX, arr.toString()).apply()
    }

    // --- Automatic Session Recovery (Feature 91) ---

    fun saveSessionFile(
        context: Context,
        side: TransferFileSide,
        flags: List<TransferUniversalFlag>,
        metadata: TransferFileMetadata?
    ) {
        val target = File(
            context.filesDir,
            if (side == TransferFileSide.FILE_A) SESSION_FILE_A else SESSION_FILE_B
        )
        if (metadata == null) {
            target.delete()
            return
        }
        try {
            val jsonContent = FlagTransferParserEngine.serializeToJsonString(flags, metadata, pretty = false)
            val wrapper = JSONObject().apply {
                put("fileName", metadata.fileName)
                put("sizeBytes", metadata.fileSizeBytes)
                put("lastModifiedMillis", metadata.lastModifiedMillis ?: -1L)
                put("uriString", metadata.uriString ?: "")
                put("jsonContent", jsonContent)
            }.toString()
            writeFileAtomically(target, wrapper)
        } catch (_: Exception) {
        }
    }

    fun hasSavedSession(context: Context): Boolean {
        return File(context.filesDir, SESSION_FILE_A).exists() ||
            File(context.filesDir, SESSION_FILE_B).exists()
    }

    fun loadSessionRaw(context: Context, side: TransferFileSide): Triple<String, String, Long?>? {
        val target = File(
            context.filesDir,
            if (side == TransferFileSide.FILE_A) SESSION_FILE_A else SESSION_FILE_B
        )
        if (!target.exists()) return null
        return try {
            val o = JSONObject(target.readText())
            val fileName = o.getString("fileName")
            val jsonContent = o.getString("jsonContent")
            val mod = o.optLong("lastModifiedMillis", -1L).takeIf { it > 0L }
            Triple(fileName, jsonContent, mod)
        } catch (_: Exception) {
            null
        }
    }

    fun clearSavedSession(context: Context) {
        File(context.filesDir, SESSION_FILE_A).delete()
        File(context.filesDir, SESSION_FILE_B).delete()
    }

    // --- Interrupted Transfer Recovery (Feature 92) ---

    fun savePendingBatchIds(context: Context, pendingIds: List<String>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (pendingIds.isEmpty()) {
            prefs.edit().remove(KEY_PENDING_BATCH_RECOVERY).apply()
        } else {
            prefs.edit().putString(KEY_PENDING_BATCH_RECOVERY, JSONArray(pendingIds).toString()).apply()
        }
    }

    fun loadPendingBatchIds(context: Context): List<String> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PENDING_BATCH_RECOVERY, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { arr.getString(it) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    // --- Selection Groups (Features 9 & 10) ---

    fun saveSelectionGroups(context: Context, groups: List<SavedSelectionGroup>) {
        val arr = JSONArray()
        groups.forEach { g ->
            arr.put(JSONObject().apply {
                put("id", g.id)
                put("name", g.name)
                put("side", g.side.name)
                put("flagCodes", JSONArray(g.flagCodes))
                put("flagNames", JSONArray(g.flagNames))
                put("subFlagKeys", JSONArray(g.subFlagKeys))
                put("createdAt", g.createdAt)
            })
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_SELECTION_GROUPS, arr.toString()).apply()
    }

    fun loadSelectionGroups(context: Context): List<SavedSelectionGroup> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SELECTION_GROUPS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val codes = o.optJSONArray("flagCodes")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList()
                val names = o.optJSONArray("flagNames")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList()
                val subKeys = o.optJSONArray("subFlagKeys")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList()
                val side = runCatching { TransferFileSide.valueOf(o.optString("side", TransferFileSide.FILE_A.name)) }
                    .getOrDefault(TransferFileSide.FILE_A)
                SavedSelectionGroup(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    side = side,
                    flagCodes = codes,
                    flagNames = names,
                    subFlagKeys = subKeys,
                    createdAt = o.optLong("createdAt", 0L)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    // --- Saved Flag Drafts (Features 37 & 38) ---

    fun saveDrafts(context: Context, drafts: List<SavedFlagDraft>) {
        val arr = JSONArray()
        drafts.forEach { d ->
            arr.put(JSONObject().apply {
                put("id", d.id)
                put("draftName", d.draftName)
                put("savedAt", d.savedAt)
                put("flag", serializeFlag(d.flag))
            })
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_SAVED_DRAFTS, arr.toString()).apply()
    }

    fun loadDrafts(context: Context): List<SavedFlagDraft> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SAVED_DRAFTS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.getJSONObject(i)
                val flagObj = o.optJSONObject("flag") ?: return@mapNotNull null
                SavedFlagDraft(
                    id = o.getString("id"),
                    draftName = o.getString("draftName"),
                    flag = deserializeFlag(flagObj),
                    savedAt = o.optLong("savedAt", 0L)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun serializeFlag(flag: TransferUniversalFlag): JSONObject = JSONObject().apply {
        put("id", flag.id)
        put("sequenceNumber", flag.sequenceNumber)
        put("code", flag.code)
        put("name", flag.name)
        put("originalCode", flag.originalCode)
        put("originalName", flag.originalName)
        put("category", flag.category)
        put("isUnknown", flag.isUnknown)
        put("isModified", flag.isModified)
        put("isDraft", flag.isDraft)
        put("subFlags", JSONArray().apply {
            flag.subFlags.forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id)
                    put("number", s.number)
                    put("code", s.code)
                    put("name", s.name)
                    put("originalCode", s.originalCode)
                    put("originalName", s.originalName)
                    put("isUnknown", s.isUnknown)
                    put("rawValueSuffix", s.rawValueSuffix ?: "")
                    put("isModified", s.isModified)
                })
            }
        })
    }

    private fun deserializeFlag(o: JSONObject): TransferUniversalFlag {
        val subArr = o.optJSONArray("subFlags")
        val subs = if (subArr != null) {
            (0 until subArr.length()).map { idx ->
                val so = subArr.getJSONObject(idx)
                TransferSubFlag(
                    id = so.optString("id"),
                    number = so.optInt("number", idx + 1),
                    code = so.optString("code"),
                    name = so.optString("name"),
                    originalCode = so.optString("originalCode"),
                    originalName = so.optString("originalName"),
                    isUnknown = so.optBoolean("isUnknown", false),
                    rawValueSuffix = so.optString("rawValueSuffix").takeIf { it.isNotEmpty() },
                    isModified = so.optBoolean("isModified", false)
                )
            }
        } else emptyList()
        return TransferUniversalFlag(
            id = o.optString("id"),
            sequenceNumber = o.optInt("sequenceNumber", 1),
            code = o.optString("code"),
            name = o.optString("name"),
            originalCode = o.optString("originalCode"),
            originalName = o.optString("originalName"),
            category = o.optString("category", "Other"),
            isUnknown = o.optBoolean("isUnknown", false),
            subFlags = subs,
            originalSubFlags = subs,
            isModified = o.optBoolean("isModified", false),
            isDraft = o.optBoolean("isDraft", true)
        )
    }

    // --- Transfer Presets (Features 115 & 116) ---

    fun savePresets(context: Context, presets: List<TransferPreset>) {
        val arr = JSONArray()
        presets.forEach { p ->
            arr.put(JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("defaultConflictAction", p.defaultConflictAction.name)
                put("batchSize", p.batchSize)
                put("pageSize", p.pageSize)
                put("filterType", p.filterType.name)
                put("sortOption", p.sortOption.name)
                put("createdAt", p.createdAt)
            })
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_PRESETS, arr.toString()).apply()
    }

    fun loadPresets(context: Context): List<TransferPreset> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PRESETS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                TransferPreset(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    defaultConflictAction = runCatching { ConflictResolutionAction.valueOf(o.optString("defaultConflictAction")) }
                        .getOrDefault(ConflictResolutionAction.MERGE_SUBFLAGS),
                    batchSize = o.optInt("batchSize", 50),
                    pageSize = o.optInt("pageSize", 50),
                    filterType = runCatching { TransferFilterType.valueOf(o.optString("filterType")) }
                        .getOrDefault(TransferFilterType.ALL),
                    sortOption = runCatching { TransferSortOption.valueOf(o.optString("sortOption")) }
                        .getOrDefault(TransferSortOption.FLAG_NUMBER),
                    createdAt = o.optLong("createdAt", 0L)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    // --- Transfer History (Features 19, 108, 119) ---

    fun saveHistory(context: Context, history: List<TransferHistoryEntry>) {
        val arr = JSONArray()
        history.take(100).forEach { h ->
            arr.put(JSONObject().apply {
                put("id", h.id)
                put("directionLabel", h.directionLabel)
                put("flagCount", h.flagCount)
                put("subFlagCount", h.subFlagCount)
                put("copiedCount", h.copiedCount)
                put("skippedCount", h.skippedCount)
                put("errorCount", h.errorCount)
                put("flagSummaries", JSONArray(h.flagSummaries))
                put("timestamp", h.timestamp)
            })
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_HISTORY, arr.toString()).apply()
    }

    fun loadHistory(context: Context): List<TransferHistoryEntry> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_HISTORY, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val fArr = o.optJSONArray("flagSummaries")
                val summaries = if (fArr != null) (0 until fArr.length()).map { fArr.getString(it) } else emptyList()
                TransferHistoryEntry(
                    id = o.getString("id"),
                    directionLabel = o.getString("directionLabel"),
                    flagCount = o.optInt("flagCount", 0),
                    subFlagCount = o.optInt("subFlagCount", 0),
                    copiedCount = o.optInt("copiedCount", 0),
                    skippedCount = o.optInt("skippedCount", 0),
                    errorCount = o.optInt("errorCount", 0),
                    flagSummaries = summaries,
                    timestamp = o.optLong("timestamp", 0L)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    // --- Favorites / Bookmarks / Pinned, Recent Searches, Conflict Preference ---

    fun savePinnedKeys(context: Context, keys: Set<String>) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putStringSet(KEY_PINNED_KEYS, keys).apply()
    }

    fun loadPinnedKeys(context: Context): Set<String> =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getStringSet(KEY_PINNED_KEYS, emptySet())?.toSet() ?: emptySet()

    fun saveBookmarkedKeys(context: Context, keys: Set<String>) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putStringSet(KEY_BOOKMARKED_KEYS, keys).apply()
    }

    fun loadBookmarkedKeys(context: Context): Set<String> =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getStringSet(KEY_BOOKMARKED_KEYS, emptySet())?.toSet() ?: emptySet()

    fun saveRecentSearches(context: Context, queries: List<String>) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_RECENT_SEARCHES, JSONArray(queries.take(12)).toString()).apply()
    }

    fun loadRecentSearches(context: Context): List<String> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_RECENT_SEARCHES, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { arr.getString(it) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveDefaultConflictAction(context: Context, action: ConflictResolutionAction) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_DEFAULT_CONFLICT_ACTION, action.name).apply()
    }

    fun loadDefaultConflictAction(context: Context): ConflictResolutionAction {
        val name = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_DEFAULT_CONFLICT_ACTION, null) ?: return ConflictResolutionAction.MERGE_SUBFLAGS
        return runCatching { ConflictResolutionAction.valueOf(name) }.getOrDefault(ConflictResolutionAction.MERGE_SUBFLAGS)
    }
}
