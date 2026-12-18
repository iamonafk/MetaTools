package com.example.data

import android.content.Context
import android.net.Uri
import com.example.model.FlagCategory
import com.example.model.FlagSearchResult
import com.example.model.MappingSource
import com.example.model.MatchType
import com.example.model.SubFlag
import com.example.model.UniversalFlag
import com.squareup.moshi.JsonReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.buffer
import okio.source
import java.io.File
import java.io.InputStream
import java.util.Locale

class MetaConfigRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences("metatools_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_USE_CUSTOM = "key_use_custom_mapping"
        private const val KEY_CUSTOM_FILENAME = "key_custom_filename"
        private const val CUSTOM_FILE_NAME = "custom_mapping.json"
        private const val BUILTIN_FILE_NAME = "Askxtylishh.json"
        private const val KEY_FAVORITE_FLAGS = "key_favorite_universal_flags"
        private const val KEY_COMPARE_SEARCH_HISTORY = "key_compare_search_history"
    }

    private var cachedIndex: MappingIndex? = null

    suspend fun getActiveMappingSource(): MappingSource {
        val idx = cachedIndex ?: MappingIndexService.getOrLoadActiveIndex(context).also { cachedIndex = it }
        return MappingSource(
            name = idx.sourceName,
            isCustom = idx.isCustom,
            totalFlags = idx.flags.size,
            totalSubFlags = idx.totalSubFlags
        )
    }

    suspend fun getAllFlags(): List<UniversalFlag> {
        val idx = cachedIndex ?: MappingIndexService.getOrLoadActiveIndex(context).also { cachedIndex = it }
        return idx.flags
    }

    suspend fun getCategories(): List<FlagCategory> {
        val idx = cachedIndex ?: MappingIndexService.getOrLoadActiveIndex(context).also { cachedIndex = it }
        return idx.categoriesSummary
    }

    suspend fun getFlagsForCategory(categoryName: String): List<UniversalFlag> {
        val idx = cachedIndex ?: MappingIndexService.getOrLoadActiveIndex(context).also { cachedIndex = it }
        return if (categoryName == "See All Flags" || categoryName == "Show all overridden MetaConfigs") {
            idx.flags
        } else {
            idx.flagsByCategory[categoryName] ?: emptyList()
        }
    }

    suspend fun loadActiveMapping(): MappingResult = withContext(Dispatchers.IO) {
        return@withContext try {
            val idx = MappingIndexService.getOrLoadActiveIndex(context)
            cachedIndex = idx
            MappingResult.Success(
                MappingSource(
                    name = idx.sourceName,
                    isCustom = idx.isCustom,
                    totalFlags = idx.flags.size,
                    totalSubFlags = idx.totalSubFlags
                )
            )
        } catch (e: Exception) {
            MappingResult.Error("Error loading mapping: ${e.message}")
        }
    }

    suspend fun importCustomMapping(uri: Uri, displayName: String): MappingResult = withContext(Dispatchers.IO) {
        val inputStream = context.contentResolver.openInputStream(uri)
            ?: return@withContext MappingResult.Error("Could not open file stream from selected URI")

        val tempFile = File(context.cacheDir, "temp_import.json")
        try {
            inputStream.use { input ->
                tempFile.outputStream().buffered(32768).use { out ->
                    input.copyTo(out, bufferSize = 32768)
                }
            }

            val parsedFlags = tempFile.inputStream().use { MappingIndexService.parseFlagsStreaming(it) }
            if (parsedFlags.isEmpty()) {
                tempFile.delete()
                return@withContext MappingResult.Error("File contains no valid MetaConfig mapping entries")
            }

            val destinationFile = File(context.filesDir, CUSTOM_FILE_NAME)
            val tmpDest = File(context.filesDir, "$CUSTOM_FILE_NAME.tmp")
            tempFile.copyTo(tmpDest, overwrite = true)
            if (!tmpDest.renameTo(destinationFile)) {
                tmpDest.copyTo(destinationFile, overwrite = true)
                tmpDest.delete()
            }
            tempFile.delete()

            prefs.edit()
                .putBoolean(KEY_USE_CUSTOM, true)
                .putString(KEY_CUSTOM_FILENAME, displayName)
                .apply()

            val fp = "custom:${destinationFile.length()}:${destinationFile.lastModified()}:$displayName"
            val idx = MappingIndexService.installPreParsedCustomIndex(
                context = context,
                flags = parsedFlags,
                sourceName = displayName,
                byteSize = destinationFile.length(),
                fingerprint = fp
            )
            cachedIndex = idx

            return@withContext MappingResult.Success(
                MappingSource(
                    name = idx.sourceName,
                    isCustom = idx.isCustom,
                    totalFlags = idx.flags.size,
                    totalSubFlags = idx.totalSubFlags
                )
            )
        } catch (e: Exception) {
            tempFile.delete()
            return@withContext MappingResult.Error("Failed to parse mapping file: ${e.localizedMessage ?: "Invalid JSON format"}")
        }
    }

    suspend fun restoreBuiltInMapping(): MappingResult = withContext(Dispatchers.IO) {
        prefs.edit().putBoolean(KEY_USE_CUSTOM, false).apply()
        MappingMergeStorage.clearMergedMarker(context)
        return@withContext try {
            val idx = MappingIndexService.getOrLoadIndex(context, useCustom = false)
            cachedIndex = idx
            MappingResult.Success(
                MappingSource(
                    name = idx.sourceName,
                    isCustom = idx.isCustom,
                    totalFlags = idx.flags.size,
                    totalSubFlags = idx.totalSubFlags
                )
            )
        } catch (e: Exception) {
            MappingResult.Error("Error loading $BUILTIN_FILE_NAME: ${e.message}")
        }
    }

    suspend fun hasCustomMappingAvailable(): Boolean = withContext(Dispatchers.IO) {
        File(context.filesDir, CUSTOM_FILE_NAME).exists()
    }

    suspend fun switchToCustomMapping(): MappingResult = withContext(Dispatchers.IO) {
        val customFile = File(context.filesDir, CUSTOM_FILE_NAME)
        if (!customFile.exists()) {
            return@withContext MappingResult.Error("No custom mapping file has been imported yet")
        }
        prefs.edit().putBoolean(KEY_USE_CUSTOM, true).apply()
        return@withContext try {
            val idx = MappingIndexService.getOrLoadIndex(context, useCustom = true)
            cachedIndex = idx
            MappingResult.Success(
                MappingSource(
                    name = idx.sourceName,
                    isCustom = idx.isCustom,
                    totalFlags = idx.flags.size,
                    totalSubFlags = idx.totalSubFlags
                )
            )
        } catch (e: Exception) {
            MappingResult.Error("Error loading custom mapping: ${e.message}")
        }
    }

    /**
     * Part A — Transactional Mapping Merge:
     * 1. Snapshots the currently active base mapping (Inbuilt or Custom).
     * 2. Transforms base + incoming preview safely without touching user backup/flag toggle values.
     * 3. Writes atomically to custom_mapping.json, reopens & verifies integrity and expected counts.
     * 4. Installs into shared MappingIndexService + Room cache, or rolls back cleanly on any failure.
     */
    suspend fun executeTransactionalMerge(
        preview: com.example.model.MergePreviewReport,
        mode: com.example.model.MergeExecutionMode,
        conflictResolution: com.example.model.MergeConflictResolution
    ): Pair<com.example.model.MappingMergeResult, MappingSource?> = withContext(Dispatchers.IO) {
        if (!preview.isValid) {
            return@withContext com.example.model.MappingMergeResult(
                success = false,
                message = preview.validationError ?: "Cannot merge invalid mapping file"
            ) to null
        }

        val activeIndex = getActiveMappingIndex()
        val baseFlags = activeIndex.flags
        val preMergeCustomPref = prefs.getBoolean(KEY_USE_CUSTOM, false)
        val preMergeFilenamePref = prefs.getString(KEY_CUSTOM_FILENAME, null)
        val customFile = File(context.filesDir, CUSTOM_FILE_NAME)
        val prevCustomBackupBytes = if (customFile.exists()) runCatching { customFile.readBytes() }.getOrNull() else null

        val snapshot = MappingMergeStorage.createPreMergeSnapshot(
            context = context,
            baseFlags = baseFlags,
            baseSourceName = activeIndex.sourceName,
            wasCustom = activeIndex.isCustom
        )

        try {
            val (mergedFlags, stats) = MappingMergeEngine.applyMergeTransform(
                baseFlags = baseFlags,
                preview = preview,
                mode = mode,
                conflictResolution = conflictResolution
            )

            if (mergedFlags.isEmpty()) {
                return@withContext com.example.model.MappingMergeResult(
                    success = false,
                    message = "Merged mapping cannot be empty; merge aborted safely",
                    snapshotId = snapshot.id
                ) to null
            }

            // Write atomically to custom_mapping.json
            val postSha = MappingMergeStorage.serializeFlagsToMappingJson(mergedFlags, customFile)

            // Post-save verification: reopen written file and verify structure & expected count
            val verifiedFlags = customFile.inputStream().buffered(65536).use {
                MappingIndexService.parseFlagsStreaming(it)
            }
            if (verifiedFlags.size != mergedFlags.size) {
                throw IllegalStateException(
                    "Post-write verification mismatch: expected ${mergedFlags.size} flags, reopened ${verifiedFlags.size}"
                )
            }

            val mergedDisplayName = buildMergedDisplayName(activeIndex.sourceName, preview.incomingSourceName)
            prefs.edit()
                .putBoolean(KEY_USE_CUSTOM, true)
                .putString(KEY_CUSTOM_FILENAME, mergedDisplayName)
                .apply()
            MappingMergeStorage.markMergedActive(context, activeIndex.sourceName, snapshot.id)

            val fp = "merged:${customFile.length()}:${customFile.lastModified()}:$postSha"
            val installedIdx = MappingIndexService.installPreParsedCustomIndex(
                context = context,
                flags = verifiedFlags,
                sourceName = mergedDisplayName,
                byteSize = customFile.length(),
                fingerprint = fp
            )
            cachedIndex = installedIdx

            val histRecord = com.example.model.MappingMergeHistoryRecord(
                baseSourceName = activeIndex.sourceName,
                incomingSourceName = preview.incomingSourceName,
                mergeMode = mode,
                conflictResolution = conflictResolution,
                snapshotId = snapshot.id,
                preMergeUniversalCount = baseFlags.size,
                preMergeSubFlagCount = baseFlags.sumOf { it.subFlags.size },
                postMergeUniversalCount = installedIdx.flags.size,
                postMergeSubFlagCount = installedIdx.totalSubFlags,
                addedUniversals = stats.addedUniversals,
                addedSubFlags = stats.addedSubFlags,
                updatedEntries = stats.updatedEntries,
                removedEntries = stats.removedEntries,
                conflictsDetected = preview.conflictCount,
                postMergeSha256 = postSha,
                success = true,
                notes = "Merged ${preview.incomingSourceName} into ${activeIndex.sourceName}"
            )
            MappingMergeStorage.appendHistory(context, histRecord)

            val source = MappingSource(
                name = installedIdx.sourceName,
                isCustom = true,
                totalFlags = installedIdx.flags.size,
                totalSubFlags = installedIdx.totalSubFlags
            )
            com.example.model.MappingMergeResult(
                success = true,
                message = "Mapping Merged Successfully!",
                snapshotId = snapshot.id,
                mergedUniversalCount = installedIdx.flags.size,
                mergedSubFlagCount = installedIdx.totalSubFlags,
                addedUniversalsCount = stats.addedUniversals,
                addedSubFlagsCount = stats.addedSubFlags,
                updatedCount = stats.updatedEntries,
                removedCount = stats.removedEntries,
                preservedCount = stats.preservedEntries,
                skippedCount = stats.skippedEntries,
                verificationSha256 = postSha,
                historyRecord = histRecord
            ) to source
        } catch (e: Exception) {
            // Rollback custom_mapping.json & prefs to exact pre-merge state
            runCatching {
                if (prevCustomBackupBytes != null) {
                    customFile.writeBytes(prevCustomBackupBytes)
                } else if (customFile.exists()) {
                    customFile.delete()
                }
                val ed = prefs.edit().putBoolean(KEY_USE_CUSTOM, preMergeCustomPref)
                if (preMergeFilenamePref != null) ed.putString(KEY_CUSTOM_FILENAME, preMergeFilenamePref)
                else ed.remove(KEY_CUSTOM_FILENAME)
                ed.apply()
                MappingIndexService.invalidateAll()
                cachedIndex = MappingIndexService.getOrLoadActiveIndex(context)
            }
            com.example.model.MappingMergeResult(
                success = false,
                message = "Merge failed & rolled back safely: ${e.localizedMessage ?: "Write verification error"}",
                snapshotId = snapshot.id
            ) to null
        }
    }

    suspend fun restorePreMergeSnapshot(snapshotId: String): MappingResult = withContext(Dispatchers.IO) {
        val loaded = MappingMergeStorage.loadSnapshotFlags(context, snapshotId)
            ?: return@withContext MappingResult.Error("Pre-merge snapshot not found")
        val (flags, sha) = loaded
        val history = MappingMergeStorage.loadHistory(context).firstOrNull { it.snapshotId == snapshotId }
        val wasCustomBase = history?.baseSourceName?.equals(BUILTIN_FILE_NAME, ignoreCase = true) == false
        return@withContext if (!wasCustomBase) {
            restoreBuiltInMapping()
        } else {
            val customFile = File(context.filesDir, CUSTOM_FILE_NAME)
            MappingMergeStorage.serializeFlagsToMappingJson(flags, customFile)
            val baseName = history?.baseSourceName ?: "Custom Mapping"
            prefs.edit()
                .putBoolean(KEY_USE_CUSTOM, true)
                .putString(KEY_CUSTOM_FILENAME, baseName)
                .apply()
            MappingMergeStorage.clearMergedMarker(context)
            val fp = "restored:${customFile.length()}:${customFile.lastModified()}:$sha"
            val idx = MappingIndexService.installPreParsedCustomIndex(
                context = context,
                flags = flags,
                sourceName = baseName,
                byteSize = customFile.length(),
                fingerprint = fp
            )
            cachedIndex = idx
            MappingResult.Success(
                MappingSource(
                    name = idx.sourceName,
                    isCustom = true,
                    totalFlags = idx.flags.size,
                    totalSubFlags = idx.totalSubFlags
                )
            )
        }
    }

    private fun buildMergedDisplayName(baseName: String, incomingName: String): String {
        val cleanBase = baseName.substringBefore(" + ").take(28)
        val cleanIncoming = incomingName.substringAfterLast('/').take(24)
        return "$cleanBase + $cleanIncoming (Merged)"
    }

    suspend fun getAvailableCompareSources(): List<com.example.model.CompareSource> = withContext(Dispatchers.IO) {
        val list = mutableListOf<com.example.model.CompareSource>(com.example.model.CompareSource.BuiltIn)
        val customFile = File(context.filesDir, CUSTOM_FILE_NAME)
        if (customFile.exists()) {
            val name = prefs.getString(KEY_CUSTOM_FILENAME, "Custom Mapping") ?: "Custom Mapping"
            list.add(com.example.model.CompareSource.ActiveCustom(name))
        }
        list
    }

    suspend fun loadDiagnosticsFromSource(source: com.example.model.CompareSource): com.example.model.MappingParseDiagnostics = withContext(Dispatchers.IO) {
        when (source) {
            is com.example.model.CompareSource.BuiltIn -> {
                val assetStream = context.assets.open(BUILTIN_FILE_NAME)
                MappingDiagnosticsParser.parseStream(assetStream, source.getLabel())
            }
            is com.example.model.CompareSource.ActiveCustom -> {
                val customFile = File(context.filesDir, CUSTOM_FILE_NAME)
                if (customFile.exists()) {
                    MappingDiagnosticsParser.parseStream(customFile.inputStream(), source.getLabel(), customFile.length())
                } else {
                    val assetStream = context.assets.open(BUILTIN_FILE_NAME)
                    MappingDiagnosticsParser.parseStream(assetStream, source.getLabel())
                }
            }
            is com.example.model.CompareSource.DeviceFile -> {
                val stream = context.contentResolver.openInputStream(source.uri)
                    ?: throw IllegalArgumentException("Cannot open stream for ${source.name}")
                MappingDiagnosticsParser.parseStream(stream, source.getLabel())
            }
            is com.example.model.CompareSource.PastedJson -> {
                MappingDiagnosticsParser.parseJsonString(source.rawJson, source.getLabel())
            }
        }
    }

    suspend fun loadFlagsFromSource(source: com.example.model.CompareSource): List<UniversalFlag> = withContext(Dispatchers.IO) {
        loadDiagnosticsFromSource(source).validFlags
    }

    suspend fun compareMappings(
        oldSource: com.example.model.CompareSource,
        newSource: com.example.model.CompareSource
    ): com.example.model.ComparisonReport = withContext(Dispatchers.Default) {
        val oldDiag = loadDiagnosticsFromSource(oldSource)
        val newDiag = loadDiagnosticsFromSource(newSource)
        if (!oldDiag.isValid) {
            throw IllegalArgumentException("Old mapping invalid: ${oldDiag.validationError ?: "No valid entries"}")
        }
        if (!newDiag.isValid) {
            throw IllegalArgumentException("New mapping invalid: ${newDiag.validationError ?: "No valid entries"}")
        }
        MappingCompareEngine.compareWithDiagnostics(
            oldFlags = oldDiag.validFlags,
            newFlags = newDiag.validFlags,
            oldSourceName = oldSource.getLabel(),
            newSourceName = newSource.getLabel(),
            oldDiagnostics = oldDiag,
            newDiagnostics = newDiag
        )
    }

    suspend fun compareMultipleMappings(
        sources: List<com.example.model.CompareSource>
    ): com.example.model.MultiFileComparisonReport = withContext(Dispatchers.Default) {
        val loaded = sources.mapIndexed { index, src ->
            val diag = loadDiagnosticsFromSource(src)
            if (!diag.isValid) {
                throw IllegalArgumentException("Source #${index + 1} (${src.getLabel()}) invalid: ${diag.validationError ?: "No valid entries"}")
            }
            val label = "${index + 1}. ${src.getLabel()}"
            label to diag
        }
        MappingIntelligenceAnalyzer.compareMultipleMappings(loaded)
    }

    fun getFavoriteFlagNames(): Set<String> {
        return prefs.getStringSet(KEY_FAVORITE_FLAGS, emptySet())?.toSet() ?: emptySet()
    }

    fun toggleFavoriteFlag(flagName: String): Set<String> {
        val current = getFavoriteFlagNames().toMutableSet()
        if (!current.add(flagName)) {
            current.remove(flagName)
        }
        prefs.edit().putStringSet(KEY_FAVORITE_FLAGS, current).apply()
        return current
    }

    fun getCompareSearchHistory(): List<String> {
        val raw = prefs.getString(KEY_COMPARE_SEARCH_HISTORY, "") ?: ""
        if (raw.isBlank()) return emptyList()
        return raw.split("\n").map { it.trim() }.filter { it.isNotEmpty() }.take(12)
    }

    fun saveCompareSearchQuery(query: String): List<String> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return getCompareSearchHistory()
        val list = getCompareSearchHistory().toMutableList()
        list.removeAll { it.equals(trimmed, ignoreCase = true) }
        list.add(0, trimmed)
        val trimmedList = list.take(12)
        prefs.edit().putString(KEY_COMPARE_SEARCH_HISTORY, trimmedList.joinToString("\n")).apply()
        return trimmedList
    }

    fun clearCompareSearchHistory() {
        prefs.edit().remove(KEY_COMPARE_SEARCH_HISTORY).apply()
    }

    private fun historyDir(): File {
        return File(context.filesDir, "compare_history").apply {
            if (!exists()) mkdirs()
        }
    }

    suspend fun saveComparisonToHistory(report: com.example.model.ComparisonReport): com.example.model.CompareHistoryRecord = withContext(Dispatchers.IO) {
        val id = "cmp_${report.summary.timestamp}"
        val snapshotFile = File(historyDir(), "$id.json")
        val snapshotJson = MappingCompareEngine.serializeSnapshot(report)
        snapshotFile.writeText(snapshotJson)

        val record = com.example.model.CompareHistoryRecord(
            id = id,
            oldSourceName = report.summary.oldSourceName,
            newSourceName = report.summary.newSourceName,
            totalOldFlags = report.summary.totalOldFlags,
            totalNewFlags = report.summary.totalNewFlags,
            newCount = report.totalNewCount,
            removedCount = report.totalRemovedCount,
            updatedCount = report.totalUpdatedCount,
            unchangedCount = report.summary.unchangedFlagsCount,
            healthScore = report.summary.newHealthScore,
            timestamp = report.summary.timestamp,
            hasSnapshotFile = true
        )

        val existing = loadCompareHistoryList().filterNot { it.id == id }.toMutableList()
        existing.add(0, record)
        val trimmed = existing.take(20)
        // Remove stale snapshot files beyond 20
        val keepIds = trimmed.map { "${it.id}.json" }.toSet()
        historyDir().listFiles()?.forEach { f ->
            if (f.name.startsWith("cmp_") && !keepIds.contains(f.name)) {
                f.delete()
            }
        }
        saveHistoryMetadataList(trimmed)
        prefs.edit().putString("key_last_compare_id", id).apply()
        record
    }

    suspend fun loadCompareHistoryList(): List<com.example.model.CompareHistoryRecord> = withContext(Dispatchers.IO) {
        val raw = prefs.getString("key_compare_history_index", null) ?: return@withContext emptyList()
        return@withContext try {
            val arr = org.json.JSONArray(raw)
            val list = ArrayList<com.example.model.CompareHistoryRecord>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val id = o.getString("id")
                val hasFile = File(historyDir(), "$id.json").exists()
                list.add(
                    com.example.model.CompareHistoryRecord(
                        id = id,
                        oldSourceName = o.getString("oldSourceName"),
                        newSourceName = o.getString("newSourceName"),
                        totalOldFlags = o.optInt("totalOldFlags", 0),
                        totalNewFlags = o.optInt("totalNewFlags", 0),
                        newCount = o.optInt("newCount", 0),
                        removedCount = o.optInt("removedCount", 0),
                        updatedCount = o.optInt("updatedCount", 0),
                        unchangedCount = o.optInt("unchangedCount", 0),
                        healthScore = o.optInt("healthScore", 100),
                        timestamp = o.optLong("timestamp", 0L),
                        hasSnapshotFile = hasFile
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun loadComparisonHistorySnapshot(id: String): com.example.model.ComparisonReport? = withContext(Dispatchers.IO) {
        val file = File(historyDir(), "$id.json")
        if (!file.exists()) return@withContext null
        return@withContext MappingCompareEngine.deserializeSnapshot(file.readText())
    }

    suspend fun loadLastComparisonSnapshot(): com.example.model.ComparisonReport? = withContext(Dispatchers.IO) {
        val lastId = prefs.getString("key_last_compare_id", null) ?: return@withContext null
        loadComparisonHistorySnapshot(lastId)
    }

    suspend fun deleteComparisonHistoryItem(id: String): List<com.example.model.CompareHistoryRecord> = withContext(Dispatchers.IO) {
        File(historyDir(), "$id.json").delete()
        if (prefs.getString("key_last_compare_id", null) == id) {
            prefs.edit().remove("key_last_compare_id").apply()
        }
        val updated = loadCompareHistoryList().filterNot { it.id == id }
        saveHistoryMetadataList(updated)
        updated
    }

    suspend fun clearAllComparisonHistory() = withContext(Dispatchers.IO) {
        historyDir().listFiles()?.forEach { it.delete() }
        prefs.edit().remove("key_compare_history_index").remove("key_last_compare_id").apply()
    }

    private fun saveHistoryMetadataList(list: List<com.example.model.CompareHistoryRecord>) {
        val arr = org.json.JSONArray()
        for (item in list) {
            arr.put(org.json.JSONObject().apply {
                put("id", item.id)
                put("oldSourceName", item.oldSourceName)
                put("newSourceName", item.newSourceName)
                put("totalOldFlags", item.totalOldFlags)
                put("totalNewFlags", item.totalNewFlags)
                put("newCount", item.newCount)
                put("removedCount", item.removedCount)
                put("updatedCount", item.updatedCount)
                put("unchangedCount", item.unchangedCount)
                put("healthScore", item.healthScore)
                put("timestamp", item.timestamp)
            })
        }
        prefs.edit().putString("key_compare_history_index", arr.toString()).apply()
    }

    suspend fun getActiveMappingIndex(): MappingIndex {
        return cachedIndex ?: MappingIndexService.getOrLoadActiveIndex(context).also { cachedIndex = it }
    }

    /**
     * Performs intelligent multi-token indexed search across universal flags, codes, sub-flags, and categories.
     */
    suspend fun search(query: String, maxResults: Int = 150): List<FlagSearchResult> = withContext(Dispatchers.Default) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()
        val idx = cachedIndex ?: MappingIndexService.getOrLoadActiveIndex(context).also { cachedIndex = it }
        idx.search(trimmed, maxResults)
    }
}

sealed class MappingResult {
    data class Success(val source: MappingSource) : MappingResult()
    data class Error(val message: String) : MappingResult()
}
