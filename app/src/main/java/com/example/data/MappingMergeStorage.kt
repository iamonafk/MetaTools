package com.example.data

import android.content.Context
import com.example.model.*
import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter
import okio.Buffer
import okio.HashingSource
import okio.buffer
import okio.sink
import okio.source
import java.io.File
import java.security.MessageDigest
import java.util.UUID

/**
 * Atomic snapshot, backup, merge history, and verified mapping persistence storage for Part A.
 */
object MappingMergeStorage {

    private const val DIR_ROOT = "mapping_merges"
    private const val DIR_SNAPSHOTS = "snapshots"
    private const val HISTORY_FILE = "merge_history.json"
    private const val PREFS_NAME = "metatools_prefs"
    private const val KEY_IS_MERGED_MAPPING = "key_is_merged_mapping"
    private const val KEY_MERGED_BASE_LABEL = "key_merged_base_label"
    private const val KEY_LAST_MERGE_SNAPSHOT_ID = "key_last_merge_snapshot_id"
    private val ioLock = Any()

    private fun rootDir(context: Context): File = File(context.filesDir, DIR_ROOT).apply { mkdirs() }
    private fun snapshotsDir(context: Context): File = File(rootDir(context), DIR_SNAPSHOTS).apply { mkdirs() }

    fun markMergedActive(context: Context, baseLabel: String, snapshotId: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_IS_MERGED_MAPPING, true)
            .putString(KEY_MERGED_BASE_LABEL, baseLabel)
            .putString(KEY_LAST_MERGE_SNAPSHOT_ID, snapshotId)
            .apply()
    }

    fun clearMergedMarker(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_IS_MERGED_MAPPING, false)
            .remove(KEY_MERGED_BASE_LABEL)
            .apply()
    }

    fun isMergedMappingActive(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_IS_MERGED_MAPPING, false)

    fun getMergedBaseLabel(context: Context): String? =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_MERGED_BASE_LABEL, null)

    fun getLastMergeSnapshotId(context: Context): String? =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LAST_MERGE_SNAPSHOT_ID, null)

    fun serializeFlagsToMappingJson(flags: List<UniversalFlag>, sinkFile: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val tmp = File(sinkFile.parentFile, "${sinkFile.name}.${UUID.randomUUID()}.tmp")
        tmp.sink().buffer().use { bufferedSink ->
            val writer = JsonWriter.of(bufferedSink)
            writer.indent = "  "
            writer.beginArray()
            for (flag in flags) {
                val entryStr = buildCanonicalEntryString(flag)
                writer.value(entryStr)
            }
            writer.endArray()
            writer.flush()
        }
        tmp.source().use { src ->
            HashingSource.sha256(src).buffer().use { hb ->
                val drain = Buffer()
                while (hb.read(drain, 8192L) != -1L) {
                    drain.clear()
                }
                // Hash already updated
            }
        }
        // Compute exact SHA-256 of written tmp file cleanly
        val sha256 = HashingSource.sha256(tmp.source()).let { hs ->
            hs.buffer().use { buf ->
                val sink = okio.blackholeSink()
                buf.readAll(sink)
            }
            hs.hash.hex()
        }
        if (!tmp.renameTo(sinkFile)) {
            tmp.copyTo(sinkFile, overwrite = true)
            tmp.delete()
        }
        return sha256
    }

    fun buildCanonicalEntryString(flag: UniversalFlag): String {
        val sb = StringBuilder(64 + flag.subFlags.size * 24)
        sb.append(flag.code.trim()).append(':').append(flag.name.trim())
        for (sf in flag.subFlags) {
            sb.append(':').append(sf.code.trim()).append(':').append(sf.name.trim())
        }
        return sb.toString()
    }

    fun createPreMergeSnapshot(
        context: Context,
        baseFlags: List<UniversalFlag>,
        baseSourceName: String,
        wasCustom: Boolean
    ): MappingMergeSnapshotRecord = synchronized(ioLock) {
        val id = "msnap_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
        val fileName = "$id.json"
        val file = File(snapshotsDir(context), fileName)
        val sha = serializeFlagsToMappingJson(baseFlags, file)
        val record = MappingMergeSnapshotRecord(
            id = id,
            timestamp = System.currentTimeMillis(),
            sourceName = baseSourceName,
            wasCustom = wasCustom,
            universalCount = baseFlags.size,
            subFlagCount = baseFlags.sumOf { it.subFlags.size },
            sha256 = sha,
            fileName = fileName
        )
        pruneOldSnapshotsLocked(context)
        record
    }

    private fun pruneOldSnapshotsLocked(context: Context, keepMax: Int = 15) {
        val files = snapshotsDir(context).listFiles()
            ?.filter { it.isFile && it.name.endsWith(".json") }
            ?.sortedByDescending { it.lastModified() }
            ?: return
        if (files.size > keepMax) {
            files.drop(keepMax).forEach { it.delete() }
        }
    }

    fun loadSnapshotFlags(context: Context, snapshotId: String): Pair<List<UniversalFlag>, String>? = synchronized(ioLock) {
        val file = File(snapshotsDir(context), "$snapshotId.json")
        if (!file.exists()) return@synchronized null
        return@synchronized runCatching {
            val sha = HashingSource.sha256(file.source()).let { hs ->
                hs.buffer().use { it.readAll(okio.blackholeSink()) }
                hs.hash.hex()
            }
            val flags = file.inputStream().buffered(32768).use { MappingIndexService.parseFlagsStreaming(it) }
            flags to sha
        }.getOrNull()
    }

    fun listSnapshots(context: Context): List<MappingMergeSnapshotRecord> = synchronized(ioLock) {
        val files = snapshotsDir(context).listFiles()
            ?.filter { it.isFile && it.name.endsWith(".json") }
            ?.sortedByDescending { it.lastModified() }
            ?: return@synchronized emptyList()
        val historyBySnap = loadHistory(context).associateBy { it.snapshotId }
        files.map { f ->
            val id = f.nameWithoutExtension
            val hist = historyBySnap[id]
            MappingMergeSnapshotRecord(
                id = id,
                timestamp = hist?.timestamp ?: f.lastModified(),
                sourceName = hist?.baseSourceName ?: id,
                wasCustom = hist?.baseSourceName?.equals("Askxtylishh.json", true) == false,
                universalCount = hist?.preMergeUniversalCount ?: 0,
                subFlagCount = hist?.preMergeSubFlagCount ?: 0,
                sha256 = "",
                fileName = f.name
            )
        }
    }

    fun saveHistory(context: Context, records: List<MappingMergeHistoryRecord>) {
        val target = File(rootDir(context), HISTORY_FILE)
        synchronized(ioLock) {
            val tmp = File(rootDir(context), "${HISTORY_FILE}.${UUID.randomUUID()}.tmp")
            tmp.sink().buffer().use { sink ->
                val w = JsonWriter.of(sink)
                w.indent = "  "
                w.beginArray()
                records.take(40).forEach { r ->
                    w.beginObject()
                    w.name("id").value(r.id)
                    w.name("timestamp").value(r.timestamp)
                    w.name("baseSourceName").value(r.baseSourceName)
                    w.name("incomingSourceName").value(r.incomingSourceName)
                    w.name("mergeMode").value(r.mergeMode.name)
                    w.name("conflictResolution").value(r.conflictResolution.name)
                    w.name("snapshotId").value(r.snapshotId)
                    w.name("preMergeUniversalCount").value(r.preMergeUniversalCount)
                    w.name("preMergeSubFlagCount").value(r.preMergeSubFlagCount)
                    w.name("postMergeUniversalCount").value(r.postMergeUniversalCount)
                    w.name("postMergeSubFlagCount").value(r.postMergeSubFlagCount)
                    w.name("addedUniversals").value(r.addedUniversals)
                    w.name("addedSubFlags").value(r.addedSubFlags)
                    w.name("updatedEntries").value(r.updatedEntries)
                    w.name("removedEntries").value(r.removedEntries)
                    w.name("conflictsDetected").value(r.conflictsDetected)
                    w.name("postMergeSha256").value(r.postMergeSha256)
                    w.name("success").value(r.success)
                    w.name("notes").value(r.notes)
                    w.endObject()
                }
                w.endArray()
                w.flush()
            }
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
        }
    }

    fun appendHistory(context: Context, record: MappingMergeHistoryRecord): List<MappingMergeHistoryRecord> {
        val next = (listOf(record) + loadHistory(context)).take(40)
        saveHistory(context, next)
        return next
    }

    fun loadHistory(context: Context): List<MappingMergeHistoryRecord> = synchronized(ioLock) {
        val file = File(rootDir(context), HISTORY_FILE)
        if (!file.exists()) return@synchronized emptyList()
        return@synchronized runCatching {
            file.source().buffer().use { src ->
                val r = JsonReader.of(src)
                r.isLenient = true
                val list = ArrayList<MappingMergeHistoryRecord>()
                r.beginArray()
                while (r.hasNext()) {
                    var id = ""
                    var ts = 0L
                    var baseName = ""
                    var incName = ""
                    var mode = MergeExecutionMode.FULL_ADDITIVE
                    var res = MergeConflictResolution.KEEP_BASE
                    var snapId = ""
                    var preU = 0
                    var preS = 0
                    var postU = 0
                    var postS = 0
                    var addU = 0
                    var addS = 0
                    var upd = 0
                    var rem = 0
                    var conf = 0
                    var sha = ""
                    var ok = true
                    var notes = ""
                    r.beginObject()
                    while (r.hasNext()) {
                        when (r.nextName()) {
                            "id" -> id = r.nextString()
                            "timestamp" -> ts = r.nextLong()
                            "baseSourceName" -> baseName = r.nextString()
                            "incomingSourceName" -> incName = r.nextString()
                            "mergeMode" -> mode = runCatching { MergeExecutionMode.valueOf(r.nextString()) }.getOrDefault(MergeExecutionMode.FULL_ADDITIVE)
                            "conflictResolution" -> res = runCatching { MergeConflictResolution.valueOf(r.nextString()) }.getOrDefault(MergeConflictResolution.KEEP_BASE)
                            "snapshotId" -> snapId = r.nextString()
                            "preMergeUniversalCount" -> preU = r.nextInt()
                            "preMergeSubFlagCount" -> preS = r.nextInt()
                            "postMergeUniversalCount" -> postU = r.nextInt()
                            "postMergeSubFlagCount" -> postS = r.nextInt()
                            "addedUniversals" -> addU = r.nextInt()
                            "addedSubFlags" -> addS = r.nextInt()
                            "updatedEntries" -> upd = r.nextInt()
                            "removedEntries" -> rem = r.nextInt()
                            "conflictsDetected" -> conf = r.nextInt()
                            "postMergeSha256" -> sha = r.nextString()
                            "success" -> ok = r.nextBoolean()
                            "notes" -> notes = r.nextString()
                            else -> r.skipValue()
                        }
                    }
                    r.endObject()
                    if (id.isNotBlank()) {
                        list.add(
                            MappingMergeHistoryRecord(
                                id = id,
                                timestamp = ts,
                                baseSourceName = baseName,
                                incomingSourceName = incName,
                                mergeMode = mode,
                                conflictResolution = res,
                                snapshotId = snapId,
                                preMergeUniversalCount = preU,
                                preMergeSubFlagCount = preS,
                                postMergeUniversalCount = postU,
                                postMergeSubFlagCount = postS,
                                addedUniversals = addU,
                                addedSubFlags = addS,
                                updatedEntries = upd,
                                removedEntries = rem,
                                conflictsDetected = conf,
                                postMergeSha256 = sha,
                                success = ok,
                                notes = notes
                            )
                        )
                    }
                }
                r.endArray()
                list
            }
        }.getOrDefault(emptyList())
    }

    fun deleteAllSnapshotsAndHistory(context: Context): Int = synchronized(ioLock) {
        var deleted = 0
        snapshotsDir(context).listFiles()?.forEach {
            if (it.delete()) deleted++
        }
        val hist = File(rootDir(context), HISTORY_FILE)
        if (hist.exists() && hist.delete()) deleted++
        deleted
    }
}
