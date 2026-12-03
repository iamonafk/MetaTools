package com.example.data

import com.example.data.perf.PerformanceDiagnosticsManager
import com.example.data.perf.ProcessingStage
import com.example.model.AnalysisDashboardStats
import com.example.model.AnalyzedSubFlag
import com.example.model.AnalyzedUniversalFlag
import com.example.model.BackupFileType
import com.example.model.CategoryAnalysisSummary
import com.example.model.IBackupInfo
import com.example.model.ModifiedFlagItem
import com.example.model.ParsedBackupState
import com.example.model.UniversalFlag
import com.example.model.UnmappedFlagItem
import com.squareup.moshi.JsonReader
import okio.Buffer
import okio.BufferedSink
import okio.HashingSource
import okio.buffer
import okio.source
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.Locale

object FlagAnalysisEngine {

    /**
     * Parses an imported iBackup or normal JSON backup string against the active mapping database.
     */
    fun parseBackup(
        content: String,
        fileName: String,
        mappingFlags: List<UniversalFlag>,
        mappingIndex: MappingIndex? = null
    ): Result<ParsedBackupState> {
        val trimmed = content.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Imported file is empty."))
        }
        val bytes = trimmed.toByteArray(Charsets.UTF_8)
        return parseBackupStream(
            inputStream = ByteArrayInputStream(bytes),
            fileName = fileName,
            mappingFlags = mappingFlags,
            mappingIndex = mappingIndex,
            knownByteSize = bytes.size.toLong()
        )
    }

    /**
     * Streaming Moshi JsonReader parser for Flag Analysis.
     * Eliminates org.json.JSONObject DOM trees and duplicate string copies while preserving
     * envelope metadata, unknown properties, _qe_overrides_, duplicate key detection, and SHA-256 checksums.
     */
    fun parseBackupStream(
        inputStream: InputStream,
        fileName: String,
        mappingFlags: List<UniversalFlag>,
        mappingIndex: MappingIndex? = null,
        knownByteSize: Long = -1L,
        onProgress: ((parsedFlags: Int) -> Unit)? = null
    ): Result<ParsedBackupState> {
        val startNs = System.nanoTime()
        return try {
            val counting = CountingOkioSource(inputStream.source())
            val hashing = HashingSource.sha256(counting)
            val bufferedSource = hashing.buffer()

            val universalMap: Map<String, UniversalFlag> = if (mappingIndex != null && mappingIndex.flags === mappingFlags) {
                mappingIndex.universalByCode
            } else {
                HashMap<String, UniversalFlag>(mappingFlags.size.coerceAtLeast(16)).apply {
                    for (f in mappingFlags) {
                        val c = f.code.trim()
                        if (c.isNotEmpty() && !containsKey(c)) put(c, f)
                    }
                }
            }
            val subLookupIndex = if (mappingIndex != null && mappingIndex.flags === mappingFlags) mappingIndex else null

            var isIbackup = false
            var manifestVersion: Int? = null
            var info: IBackupInfo? = null
            val rootHeaderExtraRaw = LinkedHashMap<String, String>()
            val rootBackupExtraRaw = LinkedHashMap<String, String>()
            val rootFlags = ArrayList<AnalyzedUniversalFlag>(512)
            val rootSeenKeys = HashSet<String>(512)
            val rootDuplicateKeys = ArrayList<String>()
            val rootUnsupported = ArrayList<String>()
            var rootHasQe = false
            var rootNamedCount = 0
            var rootCodeCount = 0

            var backupExtraRaw: LinkedHashMap<String, String>? = null
            var backupFlags: ArrayList<AnalyzedUniversalFlag>? = null
            var backupDuplicateKeys: ArrayList<String>? = null
            var backupUnsupported: ArrayList<String>? = null
            var backupHasQe = false
            var backupNamedCount = 0
            var backupCodeCount = 0

            bufferedSource.use { src ->
                if (!src.request(1L) && counting.bytesReadCount == 0L) {
                    return Result.failure(IllegalArgumentException("Imported file is empty."))
                }
                val reader = JsonReader.of(src)
                reader.isLenient = true
                if (reader.peek() != JsonReader.Token.BEGIN_OBJECT) {
                    return Result.failure(IllegalArgumentException("Invalid JSON format: Root must be a JSON object."))
                }

                reader.beginObject()
                while (reader.hasNext()) {
                    val rootKey = reader.nextName()
                    val peek = reader.peek()
                    when {
                        rootKey == "backup" && peek == JsonReader.Token.BEGIN_OBJECT -> {
                            isIbackup = true
                            val bFlags = ArrayList<AnalyzedUniversalFlag>(512)
                            val bExtra = LinkedHashMap<String, String>()
                            val bSeen = HashSet<String>(512)
                            val bDup = ArrayList<String>()
                            val bUnsup = ArrayList<String>()

                            reader.beginObject()
                            while (reader.hasNext()) {
                                val bKey = reader.nextName()
                                if (!bSeen.add(bKey) && bDup.size < 200) {
                                    bDup.add(bKey)
                                }
                                if (bKey == "_qe_overrides_" || bKey == "qe_overrides") {
                                    backupHasQe = true
                                    bExtra[bKey] = StreamingJsonIo.readCurrentValueAsRawJson(reader)
                                    continue
                                }
                                val bPeek = reader.peek()
                                if (bPeek != JsonReader.Token.BEGIN_ARRAY) {
                                    val rawVal = StreamingJsonIo.readCurrentValueAsRawJson(reader)
                                    bExtra[bKey] = rawVal
                                    if (bUnsup.size < 200) {
                                        bUnsup.add("Key '$bKey' has non-array value type (${bPeek.name})")
                                    }
                                    continue
                                }
                                if (bKey.contains(':') && bKey.substringAfter(':').trim().isNotEmpty()) {
                                    backupNamedCount++
                                } else {
                                    backupCodeCount++
                                }
                                val parsedFlag = readUniversalFlagEntryStreaming(
                                    reader = reader,
                                    key = bKey,
                                    universalMap = universalMap,
                                    subLookupIndex = subLookupIndex,
                                    unsupportedOut = bUnsup
                                )
                                bFlags.add(parsedFlag)
                                if (onProgress != null && bFlags.size % 500 == 0) {
                                    onProgress(bFlags.size)
                                }
                            }
                            reader.endObject()

                            backupFlags = bFlags
                            backupExtraRaw = bExtra
                            backupDuplicateKeys = bDup
                            backupUnsupported = bUnsup
                        }

                        rootKey == "backup" -> {
                            return Result.failure(
                                IllegalArgumentException("Invalid JSON format: 'backup' field exists but is not a valid JSON object.")
                            )
                        }

                        rootKey == "manifest_version" -> {
                            val rawVal = StreamingJsonIo.readCurrentValueAsRawJson(reader)
                            rootHeaderExtraRaw[rootKey] = rawVal
                            manifestVersion = rawVal.toIntOrNull()
                        }

                        rootKey == "info" && peek == JsonReader.Token.BEGIN_OBJECT -> {
                            val rawInfo = StreamingJsonIo.readCurrentValueAsRawJson(reader)
                            rootHeaderExtraRaw[rootKey] = rawInfo
                            info = parseIBackupInfoSafe(rawInfo, fileName)
                        }

                        else -> {
                            if (!rootSeenKeys.add(rootKey) && rootDuplicateKeys.size < 200) {
                                rootDuplicateKeys.add(rootKey)
                            }
                            if (rootKey == "_qe_overrides_" || rootKey == "qe_overrides") {
                                rootHasQe = true
                                val rawVal = StreamingJsonIo.readCurrentValueAsRawJson(reader)
                                rootHeaderExtraRaw[rootKey] = rawVal
                                rootBackupExtraRaw[rootKey] = rawVal
                            } else if (peek != JsonReader.Token.BEGIN_ARRAY) {
                                val rawVal = StreamingJsonIo.readCurrentValueAsRawJson(reader)
                                rootHeaderExtraRaw[rootKey] = rawVal
                                rootBackupExtraRaw[rootKey] = rawVal
                                if (rootUnsupported.size < 200) {
                                    rootUnsupported.add("Key '$rootKey' has non-array value type (${peek.name})")
                                }
                            } else {
                                if (rootKey.contains(':') && rootKey.substringAfter(':').trim().isNotEmpty()) {
                                    rootNamedCount++
                                } else {
                                    rootCodeCount++
                                }
                                val parsedFlag = readUniversalFlagEntryStreaming(
                                    reader = reader,
                                    key = rootKey,
                                    universalMap = universalMap,
                                    subLookupIndex = subLookupIndex,
                                    unsupportedOut = rootUnsupported
                                )
                                rootFlags.add(parsedFlag)
                                if (onProgress != null && rootFlags.size % 500 == 0) {
                                    onProgress(rootFlags.size)
                                }
                            }
                        }
                    }
                }
                reader.endObject()
            }

            val actualBytes = if (knownByteSize >= 0L) knownByteSize else counting.bytesReadCount
            val shaHex = hashing.hash.hex()
            val finalFlags = backupFlags ?: rootFlags
            finalFlags.sortWith(
                compareBy<AnalyzedUniversalFlag> { it.isUnknown }
                    .thenBy { it.category }
                    .thenBy { it.name }
            )

            val fileType = if (isIbackup) BackupFileType.IBACKUP else BackupFileType.JSON
            val finalManifest = if (isIbackup) (manifestVersion ?: 2) else manifestVersion
            val finalExtra = backupExtraRaw ?: rootBackupExtraRaw
            val finalDup = backupDuplicateKeys ?: rootDuplicateKeys
            val finalUnsup = backupUnsupported ?: rootUnsupported
            val finalHasQe = if (isIbackup) backupHasQe else rootHasQe
            val finalNamedCount = if (isIbackup) backupNamedCount else rootNamedCount
            val finalCodeCount = if (isIbackup) backupCodeCount else rootCodeCount
            val totalSubs = finalFlags.sumOf { it.totalSubFlags }

            val durationMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(0L)
            PerformanceDiagnosticsManager.recordTiming(
                toolId = "flag_analysis",
                stage = ProcessingStage.PARSING_JSON,
                durationMs = durationMs,
                itemCount = finalFlags.size,
                byteSize = actualBytes
            )
            PerformanceDiagnosticsManager.recordFileMetrics(actualBytes, finalFlags.size, totalSubs)

            val parsedState = ParsedBackupState(
                fileName = fileName,
                fileType = fileType,
                rawRootJson = JSONObject(),
                rawBackupJson = JSONObject(),
                info = info,
                manifestVersion = finalManifest,
                flags = finalFlags,
                envelopeHeaderRawJson = if (isIbackup) rootHeaderExtraRaw else emptyMap(),
                preservedBackupExtraRawJson = finalExtra,
                duplicateRawKeys = finalDup,
                unsupportedRawEntries = finalUnsup,
                fileChecksumSha256 = shaHex,
                byteSize = actualBytes,
                hasQeOverrides = finalHasQe,
                namedKeysCount = finalNamedCount,
                codeKeysCount = finalCodeCount
            )
            Result.success(parsedState)
        } catch (oom: OutOfMemoryError) {
            PerformanceDiagnosticsManager.recordFailure("flag_analysis", ProcessingStage.PARSING_JSON, oom)
            Result.failure(IllegalStateException("File exceeds available device memory."))
        } catch (e: Exception) {
            PerformanceDiagnosticsManager.recordFailure("flag_analysis", ProcessingStage.PARSING_JSON, e)
            Result.failure(IllegalArgumentException("Invalid JSON format: ${e.message}"))
        }
    }

    private fun readUniversalFlagEntryStreaming(
        reader: JsonReader,
        key: String,
        universalMap: Map<String, UniversalFlag>,
        subLookupIndex: MappingIndex?,
        unsupportedOut: MutableList<String>
    ): AnalyzedUniversalFlag {
        val universalCode = key.substringBefore(':').trim()
        val mappedUniversal = universalMap[universalCode]
        val isUniversalUnknown = mappedUniversal == null
        val flagName = mappedUniversal?.name ?: "Unknown Flag ($universalCode)"
        val category = when {
            mappedUniversal != null && mappedUniversal.category.isNotBlank() -> mappedUniversal.category
            mappedUniversal != null -> MetaConfigParser.detectCategory(mappedUniversal.name)
            else -> "Other"
        }

        val subFlagMap = if (subLookupIndex == null && mappedUniversal != null && mappedUniversal.subFlags.isNotEmpty()) {
            mappedUniversal.subFlags.associateBy { it.code.trim() }
        } else null

        val subFlagsList = ArrayList<AnalyzedSubFlag>(4)
        var arrIdx = 0
        reader.beginArray()
        while (reader.hasNext()) {
            val tok = reader.peek()
            if (tok != JsonReader.Token.STRING) {
                reader.skipValue()
                if (unsupportedOut.size < 200) {
                    unsupportedOut.add("Non-string subflag entry at $key[$arrIdx]")
                }
                arrIdx++
                continue
            }
            val entryStr = reader.nextString().trim()
            arrIdx++
            if (entryStr.isEmpty()) continue

            if (!entryStr.contains(':') && unsupportedOut.size < 200) {
                unsupportedOut.add("Missing ':' delimiter in $key: '$entryStr'")
            } else {
                val lower = entryStr.lowercase(Locale.ROOT)
                val hasBool = lower.endsWith("true") || lower.endsWith("false") ||
                    lower.endsWith(": 1") || lower.endsWith(":1") ||
                    lower.endsWith(": 0") || lower.endsWith(":0")
                if (!hasBool && unsupportedOut.size < 200) {
                    unsupportedOut.add("Non-boolean value in $key -> '$entryStr'")
                }
            }

            val (subCode, isEnabled) = parseSubFlagEntry(entryStr)
            val mappedSub = if (subLookupIndex != null) {
                subLookupIndex.subByParentAndCode[MappingIndex.composeKey(universalCode, subCode)]
            } else {
                subFlagMap?.get(subCode)
            }
            val isSubUnknown = mappedSub == null
            val subName = mappedSub?.name ?: "Unknown Sub-Flag ($subCode)"

            subFlagsList.add(
                AnalyzedSubFlag(
                    subCode = subCode,
                    name = subName,
                    isUnknown = isSubUnknown,
                    isEnabled = isEnabled,
                    originalEnabled = isEnabled,
                    rawEntryString = entryStr
                )
            )
        }
        reader.endArray()

        return AnalyzedUniversalFlag(
            code = universalCode,
            rawKey = key,
            name = flagName,
            category = category,
            isUnknown = isUniversalUnknown,
            subFlags = subFlagsList
        )
    }

    private fun parseIBackupInfoSafe(rawJson: String, fileName: String): IBackupInfo? {
        return runCatching {
            val o = JSONObject(rawJson)
            IBackupInfo(
                id = o.optLong("id", System.currentTimeMillis()),
                releaseId = o.optString("release_id", ""),
                name = o.optString("name", fileName.substringBeforeLast('.')),
                author = o.optString("author", "MetaTools User"),
                authorId = o.optLong("author_id", 0L),
                version = o.optString("version", "1"),
                releaseDate = o.optString("release_date", ""),
                changelog = o.optString("changelog", "")
            )
        }.getOrNull()
    }

    /**
     * Extracts the subflag code and boolean value from strings like:
     * "23: : false", "0: : true", "4: : true", "12:true", "5: : 1"
     */
    fun parseSubFlagEntry(entry: String): Pair<String, Boolean> {
        val trimmed = entry.trim()
        val subCode = trimmed.substringBefore(':').trim()

        val lower = trimmed.lowercase(Locale.ROOT)
        val isEnabled = when {
            lower.endsWith("true") -> true
            lower.endsWith(": 1") || lower.endsWith(":1") -> true
            lower.endsWith("false") -> false
            lower.endsWith(": 0") || lower.endsWith(":0") -> false
            else -> false
        }

        return Pair(subCode, isEnabled)
    }

    /**
     * Generates a new subflag entry string preserving original colon spacing and layout.
     */
    private val BOOL_REGEX = Regex("""(?i)\b(true|false)\b""")

    fun formatSubFlagEntry(originalEntry: String, newEnabled: Boolean): String {
        return if (BOOL_REGEX.containsMatchIn(originalEntry)) {
            originalEntry.replace(BOOL_REGEX, newEnabled.toString())
        } else {
            val subCode = originalEntry.substringBefore(':').trim()
            "$subCode: : $newEnabled"
        }
    }

    /**
     * Updates an individual subflag's enabled state without cloning unaffected elements' sublists.
     */
    fun updateSubFlagState(
        flags: List<AnalyzedUniversalFlag>,
        universalCode: String,
        subCode: String,
        newEnabled: Boolean
    ): List<AnalyzedUniversalFlag> {
        val idx = flags.indexOfFirst { it.code == universalCode }
        if (idx < 0) return flags
        val uFlag = flags[idx]
        val updatedSubs = uFlag.subFlags.map { s ->
            if (s.subCode == subCode) s.copy(isEnabled = newEnabled) else s
        }
        val copy = ArrayList(flags)
        copy[idx] = uFlag.copy(subFlags = updatedSubs)
        return copy
    }

    /**
     * Toggles an individual subflag's enabled state cleanly.
     */
    fun toggleSubFlagState(
        flags: List<AnalyzedUniversalFlag>,
        universalCode: String,
        subCode: String
    ): List<AnalyzedUniversalFlag> {
        val idx = flags.indexOfFirst { it.code == universalCode }
        if (idx < 0) return flags
        val uFlag = flags[idx]
        val updatedSubs = uFlag.subFlags.map { s ->
            if (s.subCode == subCode) s.copy(isEnabled = !s.isEnabled) else s
        }
        val copy = ArrayList(flags)
        copy[idx] = uFlag.copy(subFlags = updatedSubs)
        return copy
    }

    fun setCategoryFlagsState(
        flags: List<AnalyzedUniversalFlag>,
        category: String,
        newEnabled: Boolean
    ): List<AnalyzedUniversalFlag> {
        return flags.map { uFlag ->
            if (uFlag.category == category) {
                uFlag.copy(subFlags = uFlag.subFlags.map { it.copy(isEnabled = newEnabled) })
            } else {
                uFlag
            }
        }
    }

    fun setAllFlagsState(
        flags: List<AnalyzedUniversalFlag>,
        newEnabled: Boolean
    ): List<AnalyzedUniversalFlag> {
        return flags.map { uFlag ->
            uFlag.copy(subFlags = uFlag.subFlags.map { it.copy(isEnabled = newEnabled) })
        }
    }

    fun resetSubFlagToOriginal(
        flags: List<AnalyzedUniversalFlag>,
        universalCode: String,
        subCode: String
    ): List<AnalyzedUniversalFlag> {
        val idx = flags.indexOfFirst { it.code == universalCode }
        if (idx < 0) return flags
        val uFlag = flags[idx]
        val updatedSubs = uFlag.subFlags.map { s ->
            if (s.subCode == subCode) s.copy(isEnabled = s.originalEnabled) else s
        }
        val copy = ArrayList(flags)
        copy[idx] = uFlag.copy(subFlags = updatedSubs)
        return copy
    }

    fun resetAllFlagsToOriginal(
        flags: List<AnalyzedUniversalFlag>
    ): List<AnalyzedUniversalFlag> {
        return flags.map { uFlag ->
            uFlag.copy(subFlags = uFlag.subFlags.map { it.copy(isEnabled = it.originalEnabled) })
        }
    }

    fun getModifiedFlags(flags: List<AnalyzedUniversalFlag>): List<ModifiedFlagItem> {
        val list = ArrayList<ModifiedFlagItem>()
        for (uFlag in flags) {
            for (sFlag in uFlag.subFlags) {
                if (sFlag.isModified) {
                    list.add(
                        ModifiedFlagItem(
                            universalCode = uFlag.code,
                            universalName = uFlag.name,
                            subCode = sFlag.subCode,
                            subName = sFlag.name,
                            category = uFlag.category,
                            originalState = sFlag.originalEnabled,
                            currentState = sFlag.isEnabled
                        )
                    )
                }
            }
        }
        return list
    }

    fun getUnmappedFlags(flags: List<AnalyzedUniversalFlag>): List<UnmappedFlagItem> {
        val list = ArrayList<UnmappedFlagItem>()
        for (uFlag in flags) {
            val unmappedSubCodes = uFlag.subFlags.filter { it.isUnknown }.map { it.subCode }
            if (uFlag.isUnknown || unmappedSubCodes.isNotEmpty()) {
                list.add(
                    UnmappedFlagItem(
                        universalCode = uFlag.code,
                        rawKey = uFlag.rawKey,
                        unmappedSubCodes = unmappedSubCodes,
                        isUniversalUnmapped = uFlag.isUnknown
                    )
                )
            }
        }
        return list
    }

    fun getCategorySummaries(flags: List<AnalyzedUniversalFlag>): List<CategoryAnalysisSummary> {
        return flags.groupBy { it.category }
            .map { (cat, catFlags) ->
                var totalSub = 0
                var enabledSub = 0
                var disabledSub = 0
                var modifiedSub = 0
                for (f in catFlags) {
                    totalSub += f.totalSubFlags
                    for (s in f.subFlags) {
                        if (s.isEnabled) enabledSub++ else disabledSub++
                        if (s.isModified) modifiedSub++
                    }
                }
                CategoryAnalysisSummary(
                    category = cat,
                    universalCount = catFlags.size,
                    subFlagCount = totalSub,
                    enabledCount = enabledSub,
                    disabledCount = disabledSub,
                    modifiedCount = modifiedSub
                )
            }
            .sortedWith(
                compareByDescending<CategoryAnalysisSummary> { it.modifiedCount }
                    .thenByDescending { it.universalCount }
            )
    }

    fun calculateDashboardStats(flags: List<AnalyzedUniversalFlag>): AnalysisDashboardStats {
        var totalSub = 0
        var enabledSub = 0
        var disabledSub = 0
        var unknownCount = 0
        var modifiedCount = 0
        for (f in flags) {
            if (f.isUnknown) unknownCount++
            for (s in f.subFlags) {
                totalSub++
                if (s.isEnabled) enabledSub++ else disabledSub++
                if (s.isUnknown) unknownCount++
                if (s.isModified) modifiedCount++
            }
        }
        val percentage = if (totalSub == 0) 0f else (enabledSub.toFloat() / totalSub.toFloat()) * 100f

        return AnalysisDashboardStats(
            totalUniversalFlags = flags.size,
            totalSubFlags = totalSub,
            enabledSubFlags = enabledSub,
            disabledSubFlags = disabledSub,
            unknownCount = unknownCount,
            modifiedCount = modifiedCount,
            enabledPercentage = percentage
        )
    }

    fun validateBackup(state: ParsedBackupState): List<String> {
        val errors = ArrayList<String>()
        if (state.flags.isEmpty()) {
            errors.add("Backup does not contain any universal flag entries.")
        }
        if (state.fileType == BackupFileType.IBACKUP) {
            if (state.manifestVersion == null || state.manifestVersion < 1) {
                errors.add("iBackup manifest_version is missing or invalid.")
            }
        }
        return errors
    }

    /**
     * Streams updated backup directly to an Okio BufferedSink preserving original metadata,
     * _qe_overrides_, untouched keys, and exact entry layout — zero DOM clones.
     */
    fun writeExportToSink(
        sink: BufferedSink,
        state: ParsedBackupState,
        pretty: Boolean = true
    ) {
        val startNs = System.nanoTime()
        val writer = StreamingJsonIo.createJsonWriter(sink, pretty)
        if (state.fileType == BackupFileType.IBACKUP) {
            writer.beginObject()
            var wroteManifest = false
            if (state.envelopeHeaderRawJson.isNotEmpty()) {
                for ((hk, hvRaw) in state.envelopeHeaderRawJson) {
                    if (hk == "backup") continue
                    if (hk == "manifest_version") wroteManifest = true
                    writer.name(hk)
                    StreamingJsonIo.writeRawJsonValue(writer, hvRaw)
                }
            } else {
                val rKeys = state.rawRootJson.keys()
                while (rKeys.hasNext()) {
                    val k = rKeys.next()
                    if (k == "backup") continue
                    if (k == "manifest_version") wroteManifest = true
                    writer.name(k)
                    val v = state.rawRootJson.opt(k)
                    StreamingJsonIo.writeRawJsonValue(
                        writer,
                        when (v) {
                            is JSONObject, is org.json.JSONArray -> v.toString()
                            JSONObject.NULL, null -> "null"
                            is String -> JSONObject.quote(v)
                            else -> v.toString()
                        }
                    )
                }
            }
            if (!wroteManifest) {
                writer.name("manifest_version")
                writer.value((state.manifestVersion ?: 2).toLong())
            }
            writer.name("backup")
            writeBackupPayloadToWriter(writer, state)
            writer.endObject()
        } else {
            writeBackupPayloadToWriter(writer, state)
        }
        writer.flush()
        PerformanceDiagnosticsManager.recordTiming(
            toolId = "flag_analysis",
            stage = ProcessingStage.GENERATING_OUTPUT,
            durationMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(0L),
            itemCount = state.flags.size
        )
    }

    private fun writeBackupPayloadToWriter(
        writer: com.squareup.moshi.JsonWriter,
        state: ParsedBackupState
    ) {
        writer.beginObject()
        val writtenKeys = HashSet<String>(state.flags.size * 4 / 3 + 16)
        for (uFlag in state.flags) {
            writtenKeys.add(uFlag.rawKey)
            writer.name(uFlag.rawKey)
            writer.beginArray()
            for (sFlag in uFlag.subFlags) {
                val entry = if (sFlag.isModified) {
                    formatSubFlagEntry(sFlag.rawEntryString, sFlag.isEnabled)
                } else {
                    sFlag.rawEntryString.ifBlank { formatSubFlagEntry("${sFlag.subCode}: : ${sFlag.isEnabled}", sFlag.isEnabled) }
                }
                writer.value(entry)
            }
            writer.endArray()
        }
        if (state.preservedBackupExtraRawJson.isNotEmpty()) {
            for ((ek, evRaw) in state.preservedBackupExtraRawJson) {
                if (writtenKeys.add(ek)) {
                    writer.name(ek)
                    StreamingJsonIo.writeRawJsonValue(writer, evRaw)
                }
            }
        } else {
            val keys = state.rawBackupJson.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                if (writtenKeys.add(k)) {
                    writer.name(k)
                    val v = state.rawBackupJson.opt(k)
                    StreamingJsonIo.writeRawJsonValue(
                        writer,
                        when (v) {
                            is JSONObject, is org.json.JSONArray -> v.toString()
                            JSONObject.NULL, null -> "null"
                            is String -> JSONObject.quote(v)
                            else -> v.toString()
                        }
                    )
                }
            }
        }
        writer.endObject()
    }

    /**
     * Generates export JSON string via streaming Moshi JsonWriter.
     */
    fun generateExportContent(state: ParsedBackupState): Result<String> {
        return try {
            val buf = Buffer()
            writeExportToSink(buf, state, pretty = true)
            Result.success(buf.readUtf8())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun getSuggestedExportFileName(state: ParsedBackupState): String {
        val baseName = state.fileName.substringBeforeLast('.')
            .replace(Regex("""[^a-zA-Z0-9_\- ]"""), "_")
            .trim()
            .ifEmpty { "modified_backup" }

        val ext = if (state.fileType == BackupFileType.IBACKUP) "ibackup" else "json"
        return "${baseName}_modified.$ext"
    }
}
