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
        StreamingJsonIo.writeFileAtomic(wsFile) { writer ->
            val obj = JSONObject()
            obj.put("id", summary.id)
            obj.put("name", summary.name)
            obj.put("mappingChoice", summary.mappingChoice.name)
            obj.put("sourceLabel", summary.sourceLabel)
            obj.put("updatedAt", System.currentTimeMillis())
            obj.put("iBackupMeta", encodeIBackupMeta(iBackupMeta))
            obj.put("instaAirMeta", encodeInstaAirMeta(instaAirMeta))
            obj.put("hushGramMeta", encodeHushGramMeta(hushGramMeta))
            obj.put("qeOverridesRawJson", qeOverridesRawJson)
            obj.put("selectedFlagIds", JSONArray(selectedFlagIds.toList()))
            val extraObj = JSONObject()
            preservedExtraEntries.forEach { (k, v) -> extraObj.put(k, v) }
            obj.put("preservedExtraEntries", extraObj)

            // Store modified/enabled flags and template flags compactly so 50K+ flags never blow prefs
            val storedFlags = JSONArray()
            for (f in flags) {
                if (f.isEnabled || f.isModified || f.wasInTemplate || f.isCustomAdded || f.isFavorite) {
                    storedFlags.put(encodeMakerFlag(f))
                }
            }
            obj.put("flags", storedFlags)
            writer.write(obj.toString())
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
            val obj = JSONObject(f.readText())
            val choice = runCatching {
                BackupMakerMappingChoice.valueOf(obj.optString("mappingChoice", BackupMakerMappingChoice.EMPTY_BACKUP.name))
            }.getOrDefault(BackupMakerMappingChoice.EMPTY_BACKUP)
            val flagsArr = obj.optJSONArray("flags") ?: JSONArray()
            val flags = ArrayList<MakerUniversalFlag>(flagsArr.length())
            for (i in 0 until flagsArr.length()) {
                val item = flagsArr.optJSONObject(i) ?: continue
                flags.add(decodeMakerFlag(item, i + 1))
            }
            val extraMap = LinkedHashMap<String, String>()
            obj.optJSONObject("preservedExtraEntries")?.let { eo ->
                eo.keys().forEach { k -> extraMap[k] = eo.optString(k, "[]") }
            }
            val selSet = HashSet<String>()
            obj.optJSONArray("selectedFlagIds")?.let { sa ->
                for (i in 0 until sa.length()) selSet.add(sa.optString(i))
            }
            val summary = BackupMakerWorkspaceSummary(
                id = obj.optString("id", workspaceId),
                name = obj.optString("name", "Workspace"),
                mappingChoice = choice,
                sourceLabel = obj.optString("sourceLabel", ""),
                universalCount = flags.size,
                enabledCount = flags.count { it.isEnabled },
                modifiedCount = flags.count { it.isModified },
                updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
            )
            LoadedWorkspaceData(
                summary = summary,
                iBackupMeta = decodeIBackupMeta(obj.optJSONObject("iBackupMeta")),
                instaAirMeta = decodeInstaAirMeta(obj.optJSONObject("instaAirMeta")),
                hushGramMeta = decodeHushGramMeta(obj.optJSONObject("hushGramMeta")),
                qeOverridesRawJson = obj.optString("qeOverridesRawJson", "[]"),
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
            history.take(30).forEach { e ->
                arr.put(JSONObject().apply {
                    put("id", e.id)
                    put("fileName", e.fileName)
                    put("format", e.format.name)
                    put("scope", e.scope.name)
                    put("universalCount", e.universalCount)
                    put("subFlagCount", e.subFlagCount)
                    put("byteSize", e.byteSize)
                    put("snapshotPayload", e.snapshotPayload.take(120_000))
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
}
