package com.example.data

import android.content.Context
import android.net.Uri
import com.example.model.BackupExportScope
import com.example.model.BackupMakerDraft
import com.example.model.BackupMakerExportFormat
import com.example.model.BackupMakerExportHistoryEntry
import com.example.model.BackupMakerMappingChoice
import com.example.model.BackupMakerWorkspaceSummary
import com.example.model.MakerHushGramMetadata
import com.example.model.MakerIBackupMetadata
import com.example.model.MakerInstaAirMetadata
import com.example.model.MakerMetadataPreset
import com.example.model.MakerSubFlag
import com.example.model.MakerUniversalFlag
import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter
import okio.buffer
import okio.sink
import okio.source
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Atomic storage manager for Backup File Maker workspaces, auto-saved session recovery,
 * drafts, metadata presets, and export history.
 */
object BackupFileMakerStorage {

    private const val DIR_NAME = "backup_maker"
    private const val WORKSPACES_INDEX_FILE = "workspaces_index.json"
    private const val DRAFTS_FILE = "maker_drafts.json"
    private const val PRESETS_FILE = "maker_metadata_presets.json"
    private const val EXPORT_HISTORY_FILE = "maker_export_history.json"
    private const val ACTIVE_WORKSPACE_PREF = "backup_maker_prefs"
    private const val KEY_ACTIVE_WS_ID = "active_workspace_id"
    private const val KEY_RECOVERY_WS_ID = "recovery_workspace_id"
    private const val KEY_SEARCH_HISTORY = "maker_search_history"

    private fun rootDir(context: Context): File = File(context.filesDir, DIR_NAME).apply {
        if (!exists()) mkdirs()
    }

    private fun workspaceFile(context: Context, workspaceId: String): File =
        File(rootDir(context), "ws_${workspaceId.replace(Regex("[^A-Za-z0-9_-]"), "_")}.json")

    fun getActiveWorkspaceId(context: Context): String =
        context.getSharedPreferences(ACTIVE_WORKSPACE_PREF, Context.MODE_PRIVATE)
            .getString(KEY_ACTIVE_WS_ID, "default_workspace") ?: "default_workspace"

    fun setActiveWorkspaceId(context: Context, id: String) {
        context.getSharedPreferences(ACTIVE_WORKSPACE_PREF, Context.MODE_PRIVATE)
            .edit().putString(KEY_ACTIVE_WS_ID, id).apply()
    }

    fun loadSearchHistory(context: Context): List<String> {
        val raw = context.getSharedPreferences(ACTIVE_WORKSPACE_PREF, Context.MODE_PRIVATE)
            .getString(KEY_SEARCH_HISTORY, "") ?: ""
        if (raw.isBlank()) return emptyList()
        return raw.split('\n').map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(12)
    }

    fun saveSearchHistory(context: Context, queries: List<String>) {
        context.getSharedPreferences(ACTIVE_WORKSPACE_PREF, Context.MODE_PRIVATE)
            .edit().putString(KEY_SEARCH_HISTORY, queries.take(12).joinToString("\n")).apply()
    }

    fun clearSearchHistory(context: Context) {
        context.getSharedPreferences(ACTIVE_WORKSPACE_PREF, Context.MODE_PRIVATE)
            .edit().remove(KEY_SEARCH_HISTORY).apply()
    }

    fun hasRecoverySession(context: Context): Boolean {
        val activeId = getActiveWorkspaceId(context)
        return workspaceFile(context, activeId).exists()
    }

    fun saveWorkspacePayload(
        context: Context,
        summary: BackupMakerWorkspaceSummary,
        iBackupMeta: MakerIBackupMetadata,
        instaAirMeta: MakerInstaAirMetadata,
        hushGramMeta: MakerHushGramMetadata,
        qeOverridesRawJson: String,
        preservedExtraEntries: Map<String, String>,
        flags: List<MakerUniversalFlag>,
        selectedFlagIds: Set<String>
    ) {
        val wsFile = workspaceFile(context, summary.id)
        val tmp = File(wsFile.parentFile, "${wsFile.name}.tmp")
        try {
            tmp.sink().buffer().use { sink ->
                val w = JsonWriter.of(sink).apply {
                    isLenient = true
                    serializeNulls = true
                }
                w.beginObject()
                w.name("id").value(summary.id)
                w.name("name").value(summary.name)
                w.name("mappingChoice").value(summary.mappingChoice.name)
                w.name("sourceLabel").value(summary.sourceLabel)
                w.name("updatedAt").value(System.currentTimeMillis())

                w.name("iBackupMeta"); writeIBackupMeta(w, iBackupMeta)
                w.name("instaAirMeta"); writeInstaAirMeta(w, instaAirMeta)
                w.name("hushGramMeta"); writeHushGramMeta(w, hushGramMeta)
                w.name("qeOverridesRawJson").value(qeOverridesRawJson)

                w.name("selectedFlagIds")
                w.beginArray()
                for (id in selectedFlagIds) w.value(id)
                w.endArray()

                w.name("preservedExtraEntries")
                w.beginObject()
                for ((k, v) in preservedExtraEntries) {
                    w.name(k).value(v)
                }
                w.endObject()

                w.name("flags")
                w.beginArray()
                for (i in flags.indices) {
                    writeMakerFlag(w, flags[i])
                }
                w.endArray()
                w.endObject()
                w.flush()
            }
            if (wsFile.exists() && !tmp.renameTo(wsFile)) {
                tmp.copyTo(wsFile, overwrite = true)
                tmp.delete()
            } else if (!wsFile.exists() && !tmp.renameTo(wsFile)) {
                tmp.copyTo(wsFile, overwrite = true)
                tmp.delete()
            }
        } catch (t: Throwable) {
            runCatching { tmp.delete() }
            throw t
        }

        val currentIndex = loadWorkspaceSummaries(context).filterNot { it.id == summary.id }
        saveWorkspaceSummaries(context, (listOf(summary) + currentIndex).take(25))
        setActiveWorkspaceId(context, summary.id)
    }

    data class LoadedWorkspaceData(
        val summary: BackupMakerWorkspaceSummary,
        val iBackupMeta: MakerIBackupMetadata,
        val instaAirMeta: MakerInstaAirMetadata,
        val hushGramMeta: MakerHushGramMetadata,
        val qeOverridesRawJson: String,
        val preservedExtraEntries: Map<String, String>,
        val flags: List<MakerUniversalFlag>,
        val selectedFlagIds: Set<String>
    )

    fun loadWorkspacePayload(context: Context, workspaceId: String): LoadedWorkspaceData? {
        val f = workspaceFile(context, workspaceId)
        if (!f.exists()) return null
        return runCatching {
            var id = workspaceId
            var name = "Workspace"
            var choice = BackupMakerMappingChoice.EMPTY_BACKUP
            var sourceLabel = ""
            var updatedAt = System.currentTimeMillis()
            var iMeta = MakerIBackupMetadata()
            var airMeta = MakerInstaAirMetadata()
            var hushMeta = MakerHushGramMetadata()
            var qeRaw = "[]"
            val extraMap = LinkedHashMap<String, String>()
            val selSet = HashSet<String>()
            val flags = ArrayList<MakerUniversalFlag>(512)

            f.source().buffer().use { src ->
                val r = JsonReader.of(src).apply { isLenient = true }
                r.beginObject()
                while (r.hasNext()) {
                    when (r.nextName()) {
                        "id" -> id = readStringSafe(r, workspaceId)
                        "name" -> name = readStringSafe(r, "Workspace")
                        "mappingChoice" -> {
                            val raw = readStringSafe(r, BackupMakerMappingChoice.EMPTY_BACKUP.name)
                            choice = runCatching { BackupMakerMappingChoice.valueOf(raw) }
                                .getOrDefault(BackupMakerMappingChoice.EMPTY_BACKUP)
                        }
                        "sourceLabel" -> sourceLabel = readStringSafe(r, "")
                        "updatedAt" -> updatedAt = readLongSafe(r, System.currentTimeMillis())
                        "iBackupMeta" -> iMeta = readIBackupMetaStream(r)
                        "instaAirMeta" -> airMeta = readInstaAirMetaStream(r)
                        "hushGramMeta" -> hushMeta = readHushGramMetaStream(r)
                        "qeOverridesRawJson" -> qeRaw = readStringSafe(r, "[]")
                        "selectedFlagIds" -> {
                            r.beginArray()
                            while (r.hasNext()) selSet.add(readStringSafe(r, ""))
                            r.endArray()
                        }
                        "preservedExtraEntries" -> {
                            r.beginObject()
                            while (r.hasNext()) {
                                val k = r.nextName()
                                extraMap[k] = readStringSafe(r, "[]")
                            }
                            r.endObject()
                        }
                        "flags" -> {
                            r.beginArray()
                            while (r.hasNext()) {
                                flags.add(readMakerFlagStream(r, flags.size + 1))
                            }
                            r.endArray()
                        }
                        else -> r.skipValue()
                    }
                }
                r.endObject()
            }

            val summary = BackupMakerWorkspaceSummary(
                id = id,
                name = name,
                mappingChoice = choice,
                sourceLabel = sourceLabel,
                universalCount = flags.size,
                enabledCount = flags.count { it.isEnabled },
                modifiedCount = flags.count { it.isModified },
                updatedAt = updatedAt
            )
            LoadedWorkspaceData(
                summary = summary,
                iBackupMeta = iMeta,
                instaAirMeta = airMeta,
                hushGramMeta = hushMeta,
                qeOverridesRawJson = qeRaw,
                preservedExtraEntries = extraMap,
                flags = flags,
                selectedFlagIds = selSet
            )
        }.getOrNull()
    }

    fun deleteWorkspace(context: Context, workspaceId: String) {
        runCatching { workspaceFile(context, workspaceId).delete() }
        val updated = loadWorkspaceSummaries(context).filterNot { it.id == workspaceId }
        saveWorkspaceSummaries(context, updated)
    }

    fun loadWorkspaceSummaries(context: Context): List<BackupMakerWorkspaceSummary> {
        val file = File(rootDir(context), WORKSPACES_INDEX_FILE)
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).mapNotNull { idx ->
                val o = arr.optJSONObject(idx) ?: return@mapNotNull null
                val choice = runCatching {
                    BackupMakerMappingChoice.valueOf(o.optString("mappingChoice", BackupMakerMappingChoice.EMPTY_BACKUP.name))
                }.getOrDefault(BackupMakerMappingChoice.EMPTY_BACKUP)
                BackupMakerWorkspaceSummary(
                    id = o.optString("id"),
                    name = o.optString("name"),
                    mappingChoice = choice,
                    sourceLabel = o.optString("sourceLabel"),
                    universalCount = o.optInt("universalCount", 0),
                    enabledCount = o.optInt("enabledCount", 0),
                    modifiedCount = o.optInt("modifiedCount", 0),
                    updatedAt = o.optLong("updatedAt", 0L)
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun saveWorkspaceSummaries(context: Context, list: List<BackupMakerWorkspaceSummary>) {
        val file = File(rootDir(context), WORKSPACES_INDEX_FILE)
        StreamingJsonIo.writeFileAtomic(file) { w ->
            val arr = JSONArray()
            list.forEach { ws ->
                arr.put(JSONObject().apply {
                    put("id", ws.id)
                    put("name", ws.name)
                    put("mappingChoice", ws.mappingChoice.name)
                    put("sourceLabel", ws.sourceLabel)
                    put("universalCount", ws.universalCount)
                    put("enabledCount", ws.enabledCount)
                    put("modifiedCount", ws.modifiedCount)
                    put("updatedAt", ws.updatedAt)
                })
            }
            w.write(arr.toString())
        }
    }

    // --- Drafts ---

    fun saveDrafts(context: Context, drafts: List<BackupMakerDraft>) {
        val file = File(rootDir(context), DRAFTS_FILE)
        StreamingJsonIo.writeFileAtomic(file) { w ->
            val arr = JSONArray()
            drafts.take(30).forEach { d ->
                arr.put(JSONObject().apply {
                    put("id", d.id)
                    put("name", d.name)
                    put("sourceLabel", d.sourceLabel)
                    put("iBackupMeta", encodeIBackupMeta(d.iBackupMeta))
                    put("instaAirMeta", encodeInstaAirMeta(d.instaAirMeta))
                    put("hushGramMeta", encodeHushGramMeta(d.hushGramMeta))
                    put("qeOverridesRawJson", d.qeOverridesRawJson)
                    put("modifiedFlagsPayload", d.modifiedFlagsPayload)
                    put("universalCount", d.universalCount)
                    put("enabledCount", d.enabledCount)
                    put("createdAt", d.createdAt)
                })
            }
            w.write(arr.toString())
        }
    }

    fun loadDrafts(context: Context): List<BackupMakerDraft> {
        val file = File(rootDir(context), DRAFTS_FILE)
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).mapNotNull { idx ->
                val o = arr.optJSONObject(idx) ?: return@mapNotNull null
                BackupMakerDraft(
                    id = o.optString("id"),
                    name = o.optString("name"),
                    sourceLabel = o.optString("sourceLabel"),
                    iBackupMeta = decodeIBackupMeta(o.optJSONObject("iBackupMeta")),
                    instaAirMeta = decodeInstaAirMeta(o.optJSONObject("instaAirMeta")),
                    hushGramMeta = decodeHushGramMeta(o.optJSONObject("hushGramMeta")),
                    qeOverridesRawJson = o.optString("qeOverridesRawJson", "[]"),
                    modifiedFlagsPayload = o.optString("modifiedFlagsPayload", "[]"),
                    universalCount = o.optInt("universalCount", 0),
                    enabledCount = o.optInt("enabledCount", 0),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            }
        }.getOrDefault(emptyList())
    }

    // --- Metadata Presets ---

    fun savePresets(context: Context, presets: List<MakerMetadataPreset>) {
        val file = File(rootDir(context), PRESETS_FILE)
        StreamingJsonIo.writeFileAtomic(file) { w ->
            w.write(encodePresetsJson(presets))
        }
    }

    fun encodePresetsJson(presets: List<MakerMetadataPreset>): String {
        val arr = JSONArray()
        presets.take(40).forEach { p ->
            arr.put(JSONObject().apply {
                put("id", p.id)
                put("title", p.title)
                put("targetFormat", p.targetFormat.name)
                p.iBackupMeta?.let { put("iBackupMeta", encodeIBackupMeta(it)) }
                p.instaAirMeta?.let { put("instaAirMeta", encodeInstaAirMeta(it)) }
                p.hushGramMeta?.let { put("hushGramMeta", encodeHushGramMeta(it)) }
                put("createdAt", p.createdAt)
            })
        }
        return arr.toString(2)
    }

    fun decodePresetsJson(rawJson: String): List<MakerMetadataPreset> {
        return runCatching {
            val arr = JSONArray(rawJson)
            (0 until arr.length()).mapNotNull { idx ->
                val o = arr.optJSONObject(idx) ?: return@mapNotNull null
                val fmt = runCatching {
                    BackupMakerExportFormat.valueOf(o.optString("targetFormat", BackupMakerExportFormat.IBACKUP.name))
                }.getOrDefault(BackupMakerExportFormat.IBACKUP)
                MakerMetadataPreset(
                    id = o.optString("id"),
                    title = o.optString("title"),
                    targetFormat = fmt,
                    iBackupMeta = o.optJSONObject("iBackupMeta")?.let { decodeIBackupMeta(it) },
                    instaAirMeta = o.optJSONObject("instaAirMeta")?.let { decodeInstaAirMeta(it) },
                    hushGramMeta = o.optJSONObject("hushGramMeta")?.let { decodeHushGramMeta(it) },
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            }
        }.getOrDefault(emptyList())
    }

    fun loadPresets(context: Context): List<MakerMetadataPreset> {
        val file = File(rootDir(context), PRESETS_FILE)
        if (!file.exists()) return emptyList()
        return decodePresetsJson(file.readText())
    }

    // --- Export History ---

    fun saveExportHistory(context: Context, history: List<BackupMakerExportHistoryEntry>) {
        val file = File(rootDir(context), EXPORT_HISTORY_FILE)
        StreamingJsonIo.writeFileAtomic(file) { w ->
            val arr = JSONArray()
            history.take(15).forEach { e ->
                arr.put(JSONObject().apply {
                    put("id", e.id)
                    put("fileName", e.fileName)
                    put("format", e.format.name)
                    put("scope", e.scope.name)
                    put("universalCount", e.universalCount)
                    put("subFlagCount", e.subFlagCount)
                    put("byteSize", e.byteSize)
                    put("snapshotPayload", e.snapshotPayload.take(65_536))
                    put("exportedAt", e.exportedAt)
                })
            }
            w.write(arr.toString())
        }
    }

    fun loadExportHistory(context: Context): List<BackupMakerExportHistoryEntry> {
        val file = File(rootDir(context), EXPORT_HISTORY_FILE)
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).mapNotNull { idx ->
                val o = arr.optJSONObject(idx) ?: return@mapNotNull null
                val fmt = runCatching { BackupMakerExportFormat.valueOf(o.optString("format")) }
                    .getOrDefault(BackupMakerExportFormat.STANDARD_JSON)
                val sc = runCatching { BackupExportScope.valueOf(o.optString("scope")) }
                    .getOrDefault(BackupExportScope.COMPLETE)
                BackupMakerExportHistoryEntry(
                    id = o.optString("id"),
                    fileName = o.optString("fileName"),
                    format = fmt,
                    scope = sc,
                    universalCount = o.optInt("universalCount", 0),
                    subFlagCount = o.optInt("subFlagCount", 0),
                    byteSize = o.optLong("byteSize", 0L),
                    snapshotPayload = o.optString("snapshotPayload", ""),
                    exportedAt = o.optLong("exportedAt", 0L)
                )
            }
        }.getOrDefault(emptyList())
    }

    fun encodeFlagsSubsetJson(flags: List<MakerUniversalFlag>): String {
        val arr = JSONArray()
        flags.forEach { arr.put(encodeMakerFlag(it)) }
        return arr.toString()
    }

    fun decodeFlagsSubsetJson(rawJson: String): List<MakerUniversalFlag> {
        return runCatching {
            val arr = JSONArray(rawJson)
            (0 until arr.length()).mapNotNull { idx ->
                arr.optJSONObject(idx)?.let { decodeMakerFlag(it, idx + 1) }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeMakerFlag(f: MakerUniversalFlag): JSONObject {
        return JSONObject().apply {
            put("id", f.id)
            put("seq", f.sequenceNumber)
            put("code", f.code)
            put("name", f.name)
            put("category", f.category)
            put("isEnabled", f.isEnabled)
            put("rawBackupKey", f.rawBackupKey)
            put("originalCode", f.originalCode)
            put("originalName", f.originalName)
            put("originalIsEnabled", f.originalIsEnabled)
            put("isUnknown", f.isUnknown)
            put("isModified", f.isModified)
            put("isCustomAdded", f.isCustomAdded)
            put("isFavorite", f.isFavorite)
            put("wasInTemplate", f.wasInTemplate)
            put("note", f.note)
            put("subs", JSONArray().apply {
                f.subFlags.forEach { s ->
                    put(JSONObject().apply {
                        put("id", s.id)
                        put("number", s.number)
                        put("code", s.code)
                        put("name", s.name)
                        put("value", s.value)
                        put("isIncluded", s.isIncluded)
                        put("originalCode", s.originalCode)
                        put("originalName", s.originalName)
                        put("originalValue", s.originalValue)
                        put("originalIsIncluded", s.originalIsIncluded)
                        put("isUnknown", s.isUnknown)
                        put("isModified", s.isModified)
                        put("note", s.note)
                    })
                }
            })
        }
    }

    private fun decodeMakerFlag(o: JSONObject, fallbackSeq: Int): MakerUniversalFlag {
        val subsArr = o.optJSONArray("subs") ?: JSONArray()
        val subs = ArrayList<MakerSubFlag>(subsArr.length())
        for (i in 0 until subsArr.length()) {
            val so = subsArr.optJSONObject(i) ?: continue
            val valStr = so.optString("value", "true")
            subs.add(
                MakerSubFlag(
                    id = so.optString("id"),
                    number = so.optInt("number", i + 1),
                    code = so.optString("code", ""),
                    name = so.optString("name", ""),
                    value = valStr,
                    valueType = BackupFileMakerEngine.inferValueType(valStr),
                    isIncluded = so.optBoolean("isIncluded", true),
                    originalCode = so.optString("originalCode", so.optString("code", "")),
                    originalName = so.optString("originalName", so.optString("name", "")),
                    originalValue = so.optString("originalValue", valStr),
                    originalIsIncluded = so.optBoolean("originalIsIncluded", true),
                    isUnknown = so.optBoolean("isUnknown", false),
                    isModified = so.optBoolean("isModified", false),
                    note = so.optString("note", "")
                )
            )
        }
        return MakerUniversalFlag(
            id = o.optString("id"),
            sequenceNumber = o.optInt("seq", fallbackSeq),
            code = o.optString("code", ""),
            name = o.optString("name", ""),
            category = o.optString("category", "Other"),
            isEnabled = o.optBoolean("isEnabled", false),
            subFlags = subs,
            rawBackupKey = o.optString("rawBackupKey", ""),
            originalCode = o.optString("originalCode", o.optString("code", "")),
            originalName = o.optString("originalName", o.optString("name", "")),
            originalIsEnabled = o.optBoolean("originalIsEnabled", false),
            originalSubFlags = subs,
            isUnknown = o.optBoolean("isUnknown", false),
            isModified = o.optBoolean("isModified", false),
            isCustomAdded = o.optBoolean("isCustomAdded", false),
            isFavorite = o.optBoolean("isFavorite", false),
            wasInTemplate = o.optBoolean("wasInTemplate", false),
            note = o.optString("note", "")
        )
    }

    private fun encodeIBackupMeta(m: MakerIBackupMetadata): JSONObject = JSONObject().apply {
        put("id", m.id)
        put("releaseId", m.releaseId)
        put("name", m.name)
        put("author", m.author)
        put("authorId", m.authorId)
        put("version", m.version)
        put("releaseDate", m.releaseDate)
        put("changelog", m.changelog)
    }

    private fun decodeIBackupMeta(o: JSONObject?): MakerIBackupMetadata {
        if (o == null) return MakerIBackupMetadata()
        return MakerIBackupMetadata(
            id = o.optLong("id", 1000001L),
            releaseId = o.optString("releaseId", ""),
            name = o.optString("name", "Askxtylishh Backup"),
            author = o.optString("author", "MetaTools User"),
            authorId = o.optString("authorId", ""),
            version = o.optString("version", "1.0"),
            releaseDate = o.optString("releaseDate", ""),
            changelog = o.optString("changelog", "")
        )
    }

    private fun encodeInstaAirMeta(m: MakerInstaAirMetadata): JSONObject = JSONObject().apply {
        put("project", m.project)
        put("format", m.format)
        put("hostPackage", m.hostPackage)
        put("hostVersion", m.hostVersion)
        put("hostCodeText", m.hostCodeText)
        put("schemaSha256", m.schemaSha256)
        put("schemaParametersText", m.schemaParametersText)
    }

    private fun decodeInstaAirMeta(o: JSONObject?): MakerInstaAirMetadata {
        if (o == null) return MakerInstaAirMetadata()
        return MakerInstaAirMetadata(
            project = o.optString("project", "InstaAir-overrides"),
            format = o.optInt("format", 1),
            hostPackage = o.optString("hostPackage", "com.instagram.android"),
            hostVersion = o.optString("hostVersion", ""),
            hostCodeText = o.optString("hostCodeText", ""),
            schemaSha256 = o.optString("schemaSha256", ""),
            schemaParametersText = o.optString("schemaParametersText", "")
        )
    }

    private fun encodeHushGramMeta(m: MakerHushGramMetadata): JSONObject = JSONObject().apply {
        put("project", m.project)
        put("format", m.format)
        put("hostPackage", m.hostPackage)
        put("hostVersion", m.hostVersion)
        put("hostCodeText", m.hostCodeText)
        put("schemaSha256", m.schemaSha256)
        put("schemaParametersText", m.schemaParametersText)
    }

    private fun decodeHushGramMeta(o: JSONObject?): MakerHushGramMetadata {
        if (o == null) return MakerHushGramMetadata()
        return MakerHushGramMetadata(
            project = o.optString("project", "HushGram-overrides"),
            format = o.optInt("format", 1),
            hostPackage = o.optString("hostPackage", "com.instagram.android"),
            hostVersion = o.optString("hostVersion", ""),
            hostCodeText = o.optString("hostCodeText", ""),
            schemaSha256 = o.optString("schemaSha256", ""),
            schemaParametersText = o.optString("schemaParametersText", "")
        )
    }

    // --- Streaming Moshi Helpers for Large Workspaces ---

    private fun writeIBackupMeta(w: JsonWriter, m: MakerIBackupMetadata) {
        w.beginObject()
        w.name("id").value(m.id)
        w.name("releaseId").value(m.releaseId)
        w.name("name").value(m.name)
        w.name("author").value(m.author)
        w.name("authorId").value(m.authorId)
        w.name("version").value(m.version)
        w.name("releaseDate").value(m.releaseDate)
        w.name("changelog").value(m.changelog)
        w.endObject()
    }

    private fun writeInstaAirMeta(w: JsonWriter, m: MakerInstaAirMetadata) {
        w.beginObject()
        w.name("project").value(m.project)
        w.name("format").value(m.format)
        w.name("hostPackage").value(m.hostPackage)
        w.name("hostVersion").value(m.hostVersion)
        w.name("hostCodeText").value(m.hostCodeText)
        w.name("schemaSha256").value(m.schemaSha256)
        w.name("schemaParametersText").value(m.schemaParametersText)
        w.endObject()
    }

    private fun writeHushGramMeta(w: JsonWriter, m: MakerHushGramMetadata) {
        w.beginObject()
        w.name("project").value(m.project)
        w.name("format").value(m.format)
        w.name("hostPackage").value(m.hostPackage)
        w.name("hostVersion").value(m.hostVersion)
        w.name("hostCodeText").value(m.hostCodeText)
        w.name("schemaSha256").value(m.schemaSha256)
        w.name("schemaParametersText").value(m.schemaParametersText)
        w.endObject()
    }

    private fun writeMakerFlag(w: JsonWriter, f: MakerUniversalFlag) {
        w.beginObject()
        w.name("id").value(f.id)
        w.name("seq").value(f.sequenceNumber)
        w.name("code").value(f.code)
        w.name("name").value(f.name)
        if (f.category != "Other") w.name("category").value(f.category)
        if (f.isEnabled) w.name("isEnabled").value(true)
        if (f.rawBackupKey.isNotEmpty()) w.name("rawBackupKey").value(f.rawBackupKey)
        if (f.originalCode != f.code) w.name("originalCode").value(f.originalCode)
        if (f.originalName != f.name) w.name("originalName").value(f.originalName)
        if (f.originalIsEnabled) w.name("originalIsEnabled").value(true)
        if (f.isUnknown) w.name("isUnknown").value(true)
        if (f.isModified) w.name("isModified").value(true)
        if (f.isCustomAdded) w.name("isCustomAdded").value(true)
        if (f.isFavorite) w.name("isFavorite").value(true)
        if (f.wasInTemplate) w.name("wasInTemplate").value(true)
        if (f.note.isNotEmpty()) w.name("note").value(f.note)
        w.name("subs")
        w.beginArray()
        for (i in f.subFlags.indices) {
            val s = f.subFlags[i]
            w.beginObject()
            w.name("id").value(s.id)
            w.name("number").value(s.number)
            w.name("code").value(s.code)
            w.name("name").value(s.name)
            w.name("value").value(s.value)
            if (!s.isIncluded) w.name("isIncluded").value(false)
            if (s.originalCode != s.code) w.name("originalCode").value(s.originalCode)
            if (s.originalName != s.name) w.name("originalName").value(s.originalName)
            if (s.originalValue != s.value) w.name("originalValue").value(s.originalValue)
            if (!s.originalIsIncluded) w.name("originalIsIncluded").value(false)
            if (s.isUnknown) w.name("isUnknown").value(true)
            if (s.isModified) w.name("isModified").value(true)
            if (s.note.isNotEmpty()) w.name("note").value(s.note)
            w.endObject()
        }
        w.endArray()
        w.endObject()
    }

    private fun readStringSafe(r: JsonReader, fallback: String): String = when (r.peek()) {
        JsonReader.Token.STRING -> r.nextString()
        JsonReader.Token.NUMBER -> r.nextString()
        JsonReader.Token.BOOLEAN -> r.nextBoolean().toString()
        JsonReader.Token.NULL -> { r.nextNull<Any?>(); fallback }
        else -> { r.skipValue(); fallback }
    }

    private fun readLongSafe(r: JsonReader, fallback: Long): Long =
        readStringSafe(r, fallback.toString()).toLongOrNull() ?: fallback

    private fun readIntSafe(r: JsonReader, fallback: Int): Int =
        readStringSafe(r, fallback.toString()).toIntOrNull() ?: fallback

    private fun readBoolSafe(r: JsonReader, fallback: Boolean): Boolean = when (r.peek()) {
        JsonReader.Token.BOOLEAN -> r.nextBoolean()
        JsonReader.Token.STRING -> r.nextString().equals("true", ignoreCase = true)
        JsonReader.Token.NULL -> { r.nextNull<Any?>(); fallback }
        else -> { r.skipValue(); fallback }
    }

    private fun readIBackupMetaStream(r: JsonReader): MakerIBackupMetadata {
        if (r.peek() != JsonReader.Token.BEGIN_OBJECT) { r.skipValue(); return MakerIBackupMetadata() }
        var id = 1000001L; var releaseId = ""; var name = "Askxtylishh Backup"
        var author = "MetaTools User"; var authorId = ""; var version = "1.0"
        var releaseDate = ""; var changelog = ""
        r.beginObject()
        while (r.hasNext()) {
            when (r.nextName()) {
                "id" -> id = readLongSafe(r, 1000001L)
                "releaseId" -> releaseId = readStringSafe(r, "")
                "name" -> name = readStringSafe(r, "Askxtylishh Backup")
                "author" -> author = readStringSafe(r, "MetaTools User")
                "authorId" -> authorId = readStringSafe(r, "")
                "version" -> version = readStringSafe(r, "1.0")
                "releaseDate" -> releaseDate = readStringSafe(r, "")
                "changelog" -> changelog = readStringSafe(r, "")
                else -> r.skipValue()
            }
        }
        r.endObject()
        return MakerIBackupMetadata(id, releaseId, name, author, authorId, version, releaseDate, changelog)
    }

    private fun readInstaAirMetaStream(r: JsonReader): MakerInstaAirMetadata {
        if (r.peek() != JsonReader.Token.BEGIN_OBJECT) { r.skipValue(); return MakerInstaAirMetadata() }
        var project = "InstaAir-overrides"; var format = 1; var hostPackage = "com.instagram.android"
        var hostVersion = ""; var hostCodeText = ""; var sha256 = ""; var params = ""
        r.beginObject()
        while (r.hasNext()) {
            when (r.nextName()) {
                "project" -> project = readStringSafe(r, "InstaAir-overrides")
                "format" -> format = readIntSafe(r, 1)
                "hostPackage" -> hostPackage = readStringSafe(r, "com.instagram.android")
                "hostVersion" -> hostVersion = readStringSafe(r, "")
                "hostCodeText" -> hostCodeText = readStringSafe(r, "")
                "schemaSha256" -> sha256 = readStringSafe(r, "")
                "schemaParametersText" -> params = readStringSafe(r, "")
                else -> r.skipValue()
            }
        }
        r.endObject()
        return MakerInstaAirMetadata(project, format, hostPackage, hostVersion, hostCodeText, sha256, params)
    }

    private fun readHushGramMetaStream(r: JsonReader): MakerHushGramMetadata {
        if (r.peek() != JsonReader.Token.BEGIN_OBJECT) { r.skipValue(); return MakerHushGramMetadata() }
        var project = "HushGram-overrides"; var format = 1; var hostPackage = "com.instagram.android"
        var hostVersion = ""; var hostCodeText = ""; var sha256 = ""; var params = ""
        r.beginObject()
        while (r.hasNext()) {
            when (r.nextName()) {
                "project" -> project = readStringSafe(r, "HushGram-overrides")
                "format" -> format = readIntSafe(r, 1)
                "hostPackage" -> hostPackage = readStringSafe(r, "com.instagram.android")
                "hostVersion" -> hostVersion = readStringSafe(r, "")
                "hostCodeText" -> hostCodeText = readStringSafe(r, "")
                "schemaSha256" -> sha256 = readStringSafe(r, "")
                "schemaParametersText" -> params = readStringSafe(r, "")
                else -> r.skipValue()
            }
        }
        r.endObject()
        return MakerHushGramMetadata(project, format, hostPackage, hostVersion, hostCodeText, sha256, params)
    }

    private fun readMakerFlagStream(r: JsonReader, fallbackSeq: Int): MakerUniversalFlag {
        var id = ""; var seq = fallbackSeq; var code = ""; var name = ""; var category = "Other"
        var isEnabled = false; var rawKey = ""; var origCode: String? = null; var origName: String? = null
        var origEnabled = false; var isUnknown = false; var isModified = false
        var isCustomAdded = false; var isFavorite = false; var wasInTemplate = false; var note = ""
        val subs = ArrayList<MakerSubFlag>(4)

        r.beginObject()
        while (r.hasNext()) {
            when (r.nextName()) {
                "id" -> id = readStringSafe(r, "")
                "seq" -> seq = readIntSafe(r, fallbackSeq)
                "code" -> code = readStringSafe(r, "")
                "name" -> name = readStringSafe(r, "")
                "category" -> category = readStringSafe(r, "Other")
                "isEnabled" -> isEnabled = readBoolSafe(r, false)
                "rawBackupKey" -> rawKey = readStringSafe(r, "")
                "originalCode" -> origCode = readStringSafe(r, "")
                "originalName" -> origName = readStringSafe(r, "")
                "originalIsEnabled" -> origEnabled = readBoolSafe(r, false)
                "isUnknown" -> isUnknown = readBoolSafe(r, false)
                "isModified" -> isModified = readBoolSafe(r, false)
                "isCustomAdded" -> isCustomAdded = readBoolSafe(r, false)
                "isFavorite" -> isFavorite = readBoolSafe(r, false)
                "wasInTemplate" -> wasInTemplate = readBoolSafe(r, false)
                "note" -> note = readStringSafe(r, "")
                "subs" -> {
                    r.beginArray()
                    while (r.hasNext()) {
                        var sId = ""; var sNum = subs.size + 1; var sCode = ""; var sName = ""
                        var sVal = "true"; var sInc = true; var sOrigCode: String? = null
                        var sOrigName: String? = null; var sOrigVal: String? = null
                        var sOrigInc = true; var sUnk = false; var sMod = false; var sNote = ""
                        r.beginObject()
                        while (r.hasNext()) {
                            when (r.nextName()) {
                                "id" -> sId = readStringSafe(r, "")
                                "number" -> sNum = readIntSafe(r, subs.size + 1)
                                "code" -> sCode = readStringSafe(r, "")
                                "name" -> sName = readStringSafe(r, "")
                                "value" -> sVal = readStringSafe(r, "true")
                                "isIncluded" -> sInc = readBoolSafe(r, true)
                                "originalCode" -> sOrigCode = readStringSafe(r, "")
                                "originalName" -> sOrigName = readStringSafe(r, "")
                                "originalValue" -> sOrigVal = readStringSafe(r, "true")
                                "originalIsIncluded" -> sOrigInc = readBoolSafe(r, true)
                                "isUnknown" -> sUnk = readBoolSafe(r, false)
                                "isModified" -> sMod = readBoolSafe(r, false)
                                "note" -> sNote = readStringSafe(r, "")
                                else -> r.skipValue()
                            }
                        }
                        r.endObject()
                        subs.add(
                            MakerSubFlag(
                                id = sId.ifEmpty { "ms_${seq}_${sNum}" },
                                number = sNum,
                                code = sCode,
                                name = sName,
                                value = sVal,
                                valueType = BackupFileMakerEngine.inferValueType(sVal),
                                isIncluded = sInc,
                                originalCode = sOrigCode ?: sCode,
                                originalName = sOrigName ?: sName,
                                originalValue = sOrigVal ?: sVal,
                                originalIsIncluded = sOrigInc,
                                isUnknown = sUnk,
                                isModified = sMod,
                                note = sNote
                            )
                        )
                    }
                    r.endArray()
                }
                else -> r.skipValue()
            }
        }
        r.endObject()
        return MakerUniversalFlag(
            id = id.ifEmpty { "mf_${seq}" },
            sequenceNumber = seq,
            code = code,
            name = name,
            category = category,
            isEnabled = isEnabled,
            subFlags = subs,
            rawBackupKey = rawKey,
            originalCode = origCode ?: code,
            originalName = origName ?: name,
            originalIsEnabled = origEnabled,
            originalSubFlags = null,
            isUnknown = isUnknown,
            isModified = isModified,
            isCustomAdded = isCustomAdded,
            isFavorite = isFavorite,
            wasInTemplate = wasInTemplate,
            note = note
        )
    }
}
