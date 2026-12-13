package com.example.data

import android.content.Context
import com.example.model.ComparisonReport
import com.example.model.FlagTimelinePoint
import com.example.model.FlagVersionLifecycle
import com.example.model.SavedMappingVersionEntry
import com.example.model.UniversalFlag
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Manages persisted Mapping Version History snapshots and tracks individual
 * Universal Flag & Sub-Flag lifecycles across saved versions.
 *
 * Strictly preserves `userVersion = null` when the user did not supply a version label.
 */
object MappingVersionHistoryEngine {

    private const val DIR_NAME = "mapping_versions"
    private const val INDEX_FILE = "versions_index.json"

    private fun rootDir(context: Context): File = File(context.filesDir, DIR_NAME).apply { mkdirs() }

    fun loadVersionEntries(context: Context): List<SavedMappingVersionEntry> {
        val indexFile = File(rootDir(context), INDEX_FILE)
        if (!indexFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(indexFile.readText(Charsets.UTF_8))
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                SavedMappingVersionEntry(
                    id = o.optString("id"),
                    label = o.optString("label"),
                    sourceName = o.optString("sourceName"),
                    userVersion = if (o.has("userVersion") && !o.isNull("userVersion")) {
                        o.optString("userVersion").takeIf { it.isNotBlank() }
                    } else null,
                    importedAt = o.optLong("importedAt"),
                    universalCount = o.optInt("universalCount"),
                    subFlagCount = o.optInt("subFlagCount"),
                    fingerprintSha256 = o.optString("fingerprintSha256"),
                    byteSize = o.optLong("byteSize"),
                    healthScore = o.optInt("healthScore", 100)
                )
            }.sortedByDescending { it.importedAt }
        }.getOrDefault(emptyList())
    }

    private fun saveVersionEntries(context: Context, entries: List<SavedMappingVersionEntry>) {
        val arr = JSONArray()
        entries.forEach { e ->
            arr.put(JSONObject().apply {
                put("id", e.id)
                put("label", e.label)
                put("sourceName", e.sourceName)
                if (!e.userVersion.isNullOrBlank()) put("userVersion", e.userVersion)
                else put("userVersion", JSONObject.NULL)
                put("importedAt", e.importedAt)
                put("universalCount", e.universalCount)
                put("subFlagCount", e.subFlagCount)
                put("fingerprintSha256", e.fingerprintSha256)
                put("byteSize", e.byteSize)
                put("healthScore", e.healthScore)
            })
        }
        val target = File(rootDir(context), INDEX_FILE)
        val tmp = File(rootDir(context), "$INDEX_FILE.tmp")
        tmp.writeText(arr.toString(), Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
    }

    fun saveMappingVersion(
        context: Context,
        flags: List<UniversalFlag>,
        sourceName: String,
        customLabel: String? = null,
        userVersion: String? = null,
        byteSize: Long = 0L,
        healthScore: Int = 100
    ): SavedMappingVersionEntry {
        val cleanUserVersion = userVersion?.trim()?.takeIf { it.isNotEmpty() }
        val cleanLabel = customLabel?.trim()?.takeIf { it.isNotEmpty() }
            ?: if (cleanUserVersion != null) "$sourceName ($cleanUserVersion)" else sourceName
        val subCount = flags.sumOf { it.subFlags.size }
        val fp = computeFingerprint(flags)
        val entry = SavedMappingVersionEntry(
            label = cleanLabel,
            sourceName = sourceName,
            userVersion = cleanUserVersion,
            importedAt = System.currentTimeMillis(),
            universalCount = flags.size,
            subFlagCount = subCount,
            fingerprintSha256 = fp,
            byteSize = byteSize,
            healthScore = healthScore
        )

        // Write compact mapping entries JSON array (same colon-separated format as MetaConfig mappings)
        val payloadArr = JSONArray()
        for (f in flags) {
            if (f.originalEntry.isNotBlank()) {
                payloadArr.put(f.originalEntry)
            } else {
                val sb = StringBuilder()
                sb.append(f.code).append(':').append(f.name)
                for (sub in f.subFlags) {
                    sb.append(':').append(sub.code).append(':').append(sub.name)
                }
                payloadArr.put(sb.toString())
            }
        }
        val file = File(rootDir(context), "${entry.id}.json")
        val tmp = File(rootDir(context), "${entry.id}.json.tmp")
        tmp.writeText(payloadArr.toString(), Charsets.UTF_8)
        if (!tmp.renameTo(file)) {
            tmp.copyTo(file, overwrite = true)
            tmp.delete()
        }

        val updated = listOf(entry) + loadVersionEntries(context)
        saveVersionEntries(context, updated)
        return entry
    }

    fun loadVersionFlags(context: Context, versionId: String): List<UniversalFlag>? {
        val file = File(rootDir(context), "$versionId.json")
        if (!file.exists()) return null
        return runCatching {
            file.inputStream().buffered(65536).use { MappingIndexService.parseFlagsStreaming(it) }
        }.getOrNull()
    }

    fun renameVersion(
        context: Context,
        versionId: String,
        newLabel: String,
        newUserVersion: String?
    ): List<SavedMappingVersionEntry> {
        val cleanLabel = newLabel.trim()
        val cleanVer = newUserVersion?.trim()?.takeIf { it.isNotEmpty() }
        val updated = loadVersionEntries(context).map { e ->
            if (e.id == versionId) {
                e.copy(
                    label = cleanLabel.ifBlank { e.label },
                    userVersion = cleanVer
                )
            } else e
        }
        saveVersionEntries(context, updated)
        return updated
    }

    fun deleteVersion(context: Context, versionId: String): List<SavedMappingVersionEntry> {
        File(rootDir(context), "$versionId.json").delete()
        val updated = loadVersionEntries(context).filterNot { it.id == versionId }
        saveVersionEntries(context, updated)
        return updated
    }

    fun compareSavedVersions(
        context: Context,
        olderEntry: SavedMappingVersionEntry,
        newerEntry: SavedMappingVersionEntry
    ): ComparisonReport? {
        val oldFlags = loadVersionFlags(context, olderEntry.id) ?: return null
        val newFlags = loadVersionFlags(context, newerEntry.id) ?: return null
        return MappingCompareEngine.compareWithDiagnostics(
            oldFlags = oldFlags,
            newFlags = newFlags,
            oldSourceName = olderEntry.label,
            newSourceName = newerEntry.label
        )
    }

    /**
     * Computes chronological lifecycle timeline for a Universal Flag or Sub-Flag across saved versions.
     * Pure in-memory helper so unit tests can invoke it directly without disk I/O.
     */
    fun computeFlagLifecycleFromSnapshots(
        queryName: String,
        snapshotsChronological: List<Pair<SavedMappingVersionEntry, List<UniversalFlag>>>
    ): FlagVersionLifecycle? {
        val needle = queryName.trim()
        if (needle.isEmpty() || snapshotsChronological.isEmpty()) return null
        val ordered = snapshotsChronological.sortedBy { it.first.importedAt }

        // First search exact universal name (case-insensitive), then exact sub-flag, then partial universal/sub
        var resolvedScope = "UNIVERSAL"
        var parentName: String? = null
        var exactTargetName = needle

        val allUniversals = ordered.flatMap { it.second }
        val exactU = allUniversals.firstOrNull { it.name.equals(needle, ignoreCase = true) || it.code == needle }
        if (exactU != null) {
            resolvedScope = "UNIVERSAL"
            exactTargetName = exactU.name
        } else {
            val exactSubParent = allUniversals.firstOrNull { u ->
                u.subFlags.any { it.name.equals(needle, ignoreCase = true) || it.code == needle }
            }
            if (exactSubParent != null) {
                val sub = exactSubParent.subFlags.first { it.name.equals(needle, ignoreCase = true) || it.code == needle }
                resolvedScope = "SUBFLAG"
                exactTargetName = sub.name
                parentName = exactSubParent.name
            } else {
                val partialU = allUniversals.firstOrNull { it.name.contains(needle, ignoreCase = true) }
                if (partialU != null) {
                    resolvedScope = "UNIVERSAL"
                    exactTargetName = partialU.name
                } else {
                    val partialSubParent = allUniversals.firstOrNull { u ->
                        u.subFlags.any { it.name.contains(needle, ignoreCase = true) }
                    } ?: return null
                    val sub = partialSubParent.subFlags.first { it.name.contains(needle, ignoreCase = true) }
                    resolvedScope = "SUBFLAG"
                    exactTargetName = sub.name
                    parentName = partialSubParent.name
                }
            }
        }

        val points = ArrayList<FlagTimelinePoint>(ordered.size)
        var firstEntry: SavedMappingVersionEntry? = null
        var lastEntry: SavedMappingVersionEntry? = null
        var lastModifiedEntry: SavedMappingVersionEntry? = null
        var removedEntry: SavedMappingVersionEntry? = null
        var prevSignature: String? = null
        var wasPresent = false

        for ((ver, flags) in ordered) {
            if (resolvedScope == "UNIVERSAL") {
                val match = flags.firstOrNull { it.name == exactTargetName }
                if (match != null) {
                    val sig = "${match.code}|${match.category}|${match.subFlags.joinToString(",") { "${it.name}:${it.code}" }}"
                    val status = when {
                        firstEntry == null -> {
                            firstEntry = ver
                            "FIRST_SEEN"
                        }
                        prevSignature != null && prevSignature != sig -> {
                            lastModifiedEntry = ver
                            "MODIFIED"
                        }
                        !wasPresent -> {
                            lastModifiedEntry = ver
                            "REINTRODUCED"
                        }
                        else -> "PRESENT"
                    }
                    prevSignature = sig
                    lastEntry = ver
                    removedEntry = null
                    wasPresent = true
                    points.add(
                        FlagTimelinePoint(
                            versionId = ver.id,
                            versionLabel = ver.label,
                            userVersion = ver.userVersion,
                            timestamp = ver.importedAt,
                            status = status,
                            code = match.code,
                            category = match.category,
                            subFlagCount = match.subFlags.size
                        )
                    )
                } else if (wasPresent) {
                    removedEntry = ver
                    wasPresent = false
                    points.add(
                        FlagTimelinePoint(
                            versionId = ver.id,
                            versionLabel = ver.label,
                            userVersion = ver.userVersion,
                            timestamp = ver.importedAt,
                            status = "REMOVED",
                            code = null,
                            category = null,
                            subFlagCount = 0
                        )
                    )
                }
            } else {
                var matchedSubCode: String? = null
                var matchedCat: String? = null
                var matchedParent: String? = null
                for (u in flags) {
                    val sub = u.subFlags.firstOrNull { it.name == exactTargetName }
                    if (sub != null) {
                        matchedSubCode = sub.code
                        matchedCat = u.category
                        matchedParent = u.name
                        parentName = u.name
                        break
                    }
                }
                if (matchedSubCode != null) {
                    val sig = "$matchedParent|$matchedSubCode|$matchedCat"
                    val status = when {
                        firstEntry == null -> {
                            firstEntry = ver
                            "FIRST_SEEN"
                        }
                        prevSignature != null && prevSignature != sig -> {
                            lastModifiedEntry = ver
                            "MODIFIED"
                        }
                        !wasPresent -> {
                            lastModifiedEntry = ver
                            "REINTRODUCED"
                        }
                        else -> "PRESENT"
                    }
                    prevSignature = sig
                    lastEntry = ver
                    removedEntry = null
                    wasPresent = true
                    points.add(
                        FlagTimelinePoint(
                            versionId = ver.id,
                            versionLabel = ver.label,
                            userVersion = ver.userVersion,
                            timestamp = ver.importedAt,
                            status = status,
                            code = matchedSubCode,
                            category = matchedCat,
                            subFlagCount = 0
                        )
                    )
                } else if (wasPresent) {
                    removedEntry = ver
                    wasPresent = false
                    points.add(
                        FlagTimelinePoint(
                            versionId = ver.id,
                            versionLabel = ver.label,
                            userVersion = ver.userVersion,
                            timestamp = ver.importedAt,
                            status = "REMOVED",
                            code = null,
                            category = null,
                            subFlagCount = 0
                        )
                    )
                }
            }
        }

        val first = firstEntry ?: return null
        val last = lastEntry ?: first

        return FlagVersionLifecycle(
            flagName = exactTargetName,
            scope = resolvedScope,
            parentFlagName = parentName,
            firstSeenLabel = first.label,
            firstSeenVersion = first.userVersion,
            firstSeenTimestamp = first.importedAt,
            lastSeenLabel = last.label,
            lastSeenVersion = last.userVersion,
            lastSeenTimestamp = last.importedAt,
            lastModifiedLabel = lastModifiedEntry?.label,
            lastModifiedVersion = lastModifiedEntry?.userVersion,
            removedLabel = removedEntry?.label,
            removedVersion = removedEntry?.userVersion,
            points = points
        )
    }

    fun computeFlagLifecycle(context: Context, queryName: String): FlagVersionLifecycle? {
        val entries = loadVersionEntries(context)
        if (entries.isEmpty()) return null
        val loaded = entries.mapNotNull { entry ->
            loadVersionFlags(context, entry.id)?.let { entry to it }
        }
        return computeFlagLifecycleFromSnapshots(queryName, loaded)
    }

    fun exportHistoryReport(
        entries: List<SavedMappingVersionEntry>,
        lifecycle: FlagVersionLifecycle? = null,
        asJson: Boolean = false
    ): String {
        if (asJson) {
            val root = JSONObject()
            val verArr = JSONArray()
            entries.forEach { e ->
                verArr.put(JSONObject().apply {
                    put("id", e.id)
                    put("label", e.label)
                    put("source_name", e.sourceName)
                    put("user_version", e.userVersion ?: JSONObject.NULL)
                    put("imported_at", e.importedAt)
                    put("universal_count", e.universalCount)
                    put("sub_flag_count", e.subFlagCount)
                    put("health_score", e.healthScore)
                    put("sha256", e.fingerprintSha256)
                })
            }
            root.put("versions", verArr)
            if (lifecycle != null) {
                root.put("flag_timeline", JSONObject().apply {
                    put("flag_name", lifecycle.flagName)
                    put("scope", lifecycle.scope)
                    put("first_seen", lifecycle.firstSeenVersion ?: lifecycle.firstSeenLabel)
                    put("last_seen", lifecycle.lastSeenVersion ?: lifecycle.lastSeenLabel)
                    put("last_modified", lifecycle.lastModifiedVersion ?: lifecycle.lastModifiedLabel ?: JSONObject.NULL)
                    put("removed_in", lifecycle.removedVersion ?: lifecycle.removedLabel ?: JSONObject.NULL)
                })
            }
            return root.toString(2)
        }
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val sb = StringBuilder()
        sb.append("MetaTools Mapping Version History (${entries.size} saved)\n\n")
        entries.forEach { e ->
            sb.append("- ").append(e.label)
            if (!e.userVersion.isNullOrBlank()) sb.append(" [Version: ").append(e.userVersion).append("]")
            sb.append(" • ").append(e.universalCount).append(" flags / ").append(e.subFlagCount).append(" subs")
            sb.append(" • ").append(fmt.format(Date(e.importedAt))).append('\n')
        }
        if (lifecycle != null) {
            sb.append("\nTimeline for ").append(lifecycle.flagName).append(" (").append(lifecycle.scope).append(")\n")
            sb.append("First Seen: ").append(lifecycle.firstSeenVersion ?: lifecycle.firstSeenLabel).append('\n')
            sb.append("Last Seen: ").append(lifecycle.lastSeenVersion ?: lifecycle.lastSeenLabel).append('\n')
            sb.append("Last Modified: ").append(lifecycle.lastModifiedVersion ?: lifecycle.lastModifiedLabel ?: "Unchanged").append('\n')
            if (lifecycle.removedLabel != null) {
                sb.append("Removed In: ").append(lifecycle.removedVersion ?: lifecycle.removedLabel).append('\n')
            }
            lifecycle.points.forEach { pt ->
                sb.append("  • ").append(pt.userVersion ?: pt.versionLabel).append(" [").append(pt.status).append("] Code=").append(pt.code ?: "-").append('\n')
            }
        }
        return sb.toString().trimEnd()
    }

    private fun computeFingerprint(flags: List<UniversalFlag>): String {
        val md = MessageDigest.getInstance("SHA-256")
        for (f in flags) {
            md.update(f.code.toByteArray(Charsets.UTF_8))
            md.update(f.name.toByteArray(Charsets.UTF_8))
        }
        return md.digest().joinToString("") { "%02x".format(it) }.take(16)
    }
}
