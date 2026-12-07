package com.example.data

import com.example.data.perf.PerformanceDiagnosticsManager
import com.example.data.perf.ProcessingStage
import com.example.model.AnalysisDashboardStats
import com.example.model.AnalysisExportOptions
import com.example.model.AnalysisHushGramExportMeta
import com.example.model.AnalysisIBackupExportMeta
import com.example.model.AnalysisInstaAirExportMeta
import com.example.model.AnalyzedSubFlag
import com.example.model.AnalyzedUniversalFlag
import com.example.model.BackupFileType
import com.example.model.CategoryAnalysisSummary
import com.example.model.FlagAnalysisExportFormat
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

object FlagAnalysisEngine {

    private val SHA256_HEX_REGEX = Regex("""^[a-fA-F0-9]{64}$""")
    private val BOOL_REGEX = Regex("""(?i)\b(true|false)\b""")

    /**
     * Parses an imported iBackup, JSON, InstaAir, or HushGram backup string against the active mapping database.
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
     * Supports flat JSON, iBackup (`backup` wrapper), and InstaAir/HushGram (`overrides` wrapper),
     * preserving envelope metadata, unknown properties, _qe_overrides_, duplicate key detection, and SHA-256 checksums.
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
            var hasOverridesObject = false
            var manifestVersion: Int? = null
            var info: IBackupInfo? = null
            var projectField: String? = null
            var formatField: Int? = null
            var hostPackage = "com.instagram.android"
            var hostVersion = ""
            var hostCodeText = ""
            var schemaSha256 = ""
            var schemaParamsText = ""

            val rootHeaderExtraRaw = LinkedHashMap<String, String>()
            val rootBackupExtraRaw = LinkedHashMap<String, String>()
            val rootFlags = ArrayList<AnalyzedUniversalFlag>(512)
            val rootSeenKeys = HashSet<String>(512)
            val rootDuplicateKeys = ArrayList<String>()
            val rootUnsupported = ArrayList<String>()
            var rootHasQe = false
            var rootNamedCount = 0
            var rootCodeCount = 0

            var wrappedExtraRaw: LinkedHashMap<String, String>? = null
            var wrappedFlags: ArrayList<AnalyzedUniversalFlag>? = null
            var wrappedDuplicateKeys: ArrayList<String>? = null
            var wrappedUnsupported: ArrayList<String>? = null
            var wrappedHasQe = false
            var wrappedNamedCount = 0
            var wrappedCodeCount = 0

            fun parseWrappedMap(reader: JsonReader) {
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
                        wrappedHasQe = true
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
                        wrappedNamedCount++
                    } else {
                        wrappedCodeCount++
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

                wrappedFlags = bFlags
                wrappedExtraRaw = bExtra
                wrappedDuplicateKeys = bDup
                wrappedUnsupported = bUnsup
            }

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
                            parseWrappedMap(reader)
                        }

                        rootKey == "backup" -> {
                            return Result.failure(
                                IllegalArgumentException("Invalid JSON format: 'backup' field exists but is not a valid JSON object.")
                            )
                        }

                        rootKey == "overrides" && peek == JsonReader.Token.BEGIN_OBJECT -> {
                            hasOverridesObject = true
                            parseWrappedMap(reader)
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

                        rootKey == "project" -> {
                            val rawVal = StreamingJsonIo.readCurrentValueAsRawJson(reader)
                            rootHeaderExtraRaw[rootKey] = rawVal
                            projectField = unquoteScalar(rawVal)
                        }

                        rootKey == "format" -> {
                            val rawVal = StreamingJsonIo.readCurrentValueAsRawJson(reader)
                            rootHeaderExtraRaw[rootKey] = rawVal
                            formatField = unquoteScalar(rawVal).toIntOrNull()
                        }

                        rootKey == "host" && peek == JsonReader.Token.BEGIN_OBJECT -> {
                            val rawHost = StreamingJsonIo.readCurrentValueAsRawJson(reader)
                            rootHeaderExtraRaw[rootKey] = rawHost
                            runCatching {
                                val o = JSONObject(rawHost)
                                hostPackage = o.optString("package", hostPackage)
                                hostVersion = o.optString("version", "")
                                val codeAny = o.opt("code")
                                if (codeAny != null && codeAny != JSONObject.NULL) {
                                    hostCodeText = codeAny.toString()
                                }
                            }
                        }

                        rootKey == "schema" && peek == JsonReader.Token.BEGIN_OBJECT -> {
                            val rawSchema = StreamingJsonIo.readCurrentValueAsRawJson(reader)
                            rootHeaderExtraRaw[rootKey] = rawSchema
                            runCatching {
                                val o = JSONObject(rawSchema)
                                schemaSha256 = o.optString("sha256", "")
                                val paramsAny = o.opt("parameters")
                                if (paramsAny != null && paramsAny != JSONObject.NULL) {
                                    schemaParamsText = paramsAny.toString()
                                }
                            }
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
            val finalFlags = wrappedFlags ?: rootFlags
            finalFlags.sortWith(
                compareBy<AnalyzedUniversalFlag> { it.isUnknown }
                    .thenBy { it.category }
                    .thenBy { it.name }
            )

            val lowerProj = projectField.orEmpty().lowercase(Locale.ROOT)
            val detectedExportFormat = when {
                isIbackup -> FlagAnalysisExportFormat.IBACKUP
                lowerProj.contains("hushgram") -> FlagAnalysisExportFormat.HUSH_GRAM
                lowerProj.contains("instaair") -> FlagAnalysisExportFormat.INSTA_AIR
                hasOverridesObject -> {
                    if (fileName.lowercase(Locale.ROOT).contains("hushgram")) {
                        FlagAnalysisExportFormat.HUSH_GRAM
                    } else {
                        FlagAnalysisExportFormat.INSTA_AIR
                    }
                }
                else -> FlagAnalysisExportFormat.JSON
            }

            val sourceInstaMeta = if (detectedExportFormat == FlagAnalysisExportFormat.INSTA_AIR) {
                AnalysisInstaAirExportMeta(
                    project = projectField?.takeIf { it.isNotBlank() } ?: "InstaAir-overrides",
                    format = formatField ?: 1,
                    hostPackage = hostPackage.ifBlank { "com.instagram.android" },
                    hostVersion = hostVersion,
                    hostCodeText = hostCodeText,
                    schemaSha256 = schemaSha256,
                    schemaParametersText = schemaParamsText
                )
            } else null

            val sourceHushMeta = if (detectedExportFormat == FlagAnalysisExportFormat.HUSH_GRAM) {
                AnalysisHushGramExportMeta(
                    project = projectField?.takeIf { it.isNotBlank() } ?: "HushGram-overrides",
                    format = formatField ?: 1,
                    hostPackage = hostPackage.ifBlank { "com.instagram.android" },
                    hostVersion = hostVersion,
                    hostCodeText = hostCodeText,
                    schemaSha256 = schemaSha256,
                    schemaParametersText = schemaParamsText
                )
            } else null

            val fileType = if (isIbackup) BackupFileType.IBACKUP else BackupFileType.JSON
            val finalManifest = if (isIbackup) (manifestVersion ?: 2) else manifestVersion
            val finalExtra = wrappedExtraRaw ?: rootBackupExtraRaw
            val finalDup = wrappedDuplicateKeys ?: rootDuplicateKeys
            val finalUnsup = wrappedUnsupported ?: rootUnsupported
            val finalHasQe = if (isIbackup || hasOverridesObject) wrappedHasQe else rootHasQe
            val finalNamedCount = if (isIbackup || hasOverridesObject) wrappedNamedCount else rootNamedCount
            val finalCodeCount = if (isIbackup || hasOverridesObject) wrappedCodeCount else rootCodeCount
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
                envelopeHeaderRawJson = if (isIbackup || hasOverridesObject) rootHeaderExtraRaw else emptyMap(),
                preservedBackupExtraRawJson = finalExtra,
                duplicateRawKeys = finalDup,
                unsupportedRawEntries = finalUnsup,
                fileChecksumSha256 = shaHex,
                byteSize = actualBytes,
                hasQeOverrides = finalHasQe,
                namedKeysCount = finalNamedCount,
                codeKeysCount = finalCodeCount,
                detectedExportFormat = detectedExportFormat,
                sourceInstaAirMeta = sourceInstaMeta,
                sourceHushGramMeta = sourceHushMeta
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

    private fun unquoteScalar(raw: String): String {
        val t = raw.trim()
        if (t == "null") return ""
        if (t.length >= 2 && t.startsWith("\"") && t.endsWith("\"")) {
            return runCatching { JSONObject("{\"v\":$t}").optString("v", "") }.getOrElse {
                t.substring(1, t.length - 1)
            }
        }
        return t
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

            val (subCode, isEnabled, isBool) = parseSubFlagEntryWithType(entryStr)
            if (!entryStr.contains(':') && unsupportedOut.size < 200) {
                unsupportedOut.add("Missing ':' delimiter in $key: '$entryStr'")
            } else if (!isBool && unsupportedOut.size < 200) {
                unsupportedOut.add("Non-boolean value preserved in $key -> '$entryStr'")
            }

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
                    rawEntryString = entryStr,
                    isBooleanValue = isBool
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
     * Extracts subflag code, boolean state, and whether the value is actually boolean.
     * Non-boolean values (e.g. integers, decimals, strings) are marked `isBooleanValue = false`
     * so bulk toggles and exports preserve their exact original values safely.
     */
    fun parseSubFlagEntryWithType(entry: String): Triple<String, Boolean, Boolean> {
        val trimmed = entry.trim()
        val subCode = trimmed.substringBefore(':').trim()
        val idxDouble = trimmed.indexOf(": :")
        val rawValuePart = when {
            idxDouble >= 0 -> trimmed.substring(idxDouble + 3).trim()
            trimmed.contains(':') -> trimmed.substringAfter(':').trim()
            else -> ""
        }.lowercase(Locale.ROOT)

        return when (rawValuePart) {
            "true" -> Triple(subCode, true, true)
            "false" -> Triple(subCode, false, true)
            "1" -> Triple(subCode, true, true)
            "0" -> Triple(subCode, false, true)
            else -> Triple(subCode, false, false)
        }
    }

    /**
     * Extracts the subflag code and boolean value from strings like:
     * "23: : false", "0: : true", "4: : true", "12:true", "5: : 1"
     */
    fun parseSubFlagEntry(entry: String): Pair<String, Boolean> {
        val (subCode, isEnabled, _) = parseSubFlagEntryWithType(entry)
        return Pair(subCode, isEnabled)
    }

    /**
     * Generates a new subflag entry string preserving original colon spacing and layout.
     * Never alters non-boolean entries if passed raw.
     */
    fun formatSubFlagEntry(originalEntry: String, newEnabled: Boolean): String {
        if (BOOL_REGEX.containsMatchIn(originalEntry)) {
            return originalEntry.replace(BOOL_REGEX, newEnabled.toString())
        }
        val trimmed = originalEntry.trim()
        val bit = if (newEnabled) "1" else "0"
        if (trimmed.endsWith(": 1") || trimmed.endsWith(": 0")) {
            return trimmed.dropLast(1) + bit
        }
        if (trimmed.endsWith(":1") || trimmed.endsWith(":0")) {
            return trimmed.dropLast(1) + bit
        }
        val subCode = trimmed.substringBefore(':').trim()
        return "$subCode: : $newEnabled"
    }

    /**
     * Updates an individual boolean subflag's enabled state without touching non-boolean values.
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
        var changed = false
        val updatedSubs = uFlag.subFlags.map { s ->
            if (s.subCode == subCode && s.isBooleanValue && s.isEnabled != newEnabled) {
                changed = true
                s.copy(isEnabled = newEnabled)
            } else s
        }
        if (!changed) return flags
        val copy = ArrayList(flags)
        copy[idx] = uFlag.copy(subFlags = updatedSubs)
        return copy
    }

    /**
     * Toggles an individual boolean subflag's enabled state cleanly.
     */
    fun toggleSubFlagState(
        flags: List<AnalyzedUniversalFlag>,
        universalCode: String,
        subCode: String
    ): List<AnalyzedUniversalFlag> {
        val idx = flags.indexOfFirst { it.code == universalCode }
        if (idx < 0) return flags
        val uFlag = flags[idx]
        var changed = false
        val updatedSubs = uFlag.subFlags.map { s ->
            if (s.subCode == subCode && s.isBooleanValue) {
                changed = true
                s.copy(isEnabled = !s.isEnabled)
            } else s
        }
        if (!changed) return flags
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
                uFlag.copy(subFlags = uFlag.subFlags.map {
                    if (it.isBooleanValue) it.copy(isEnabled = newEnabled) else it
                })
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
            uFlag.copy(subFlags = uFlag.subFlags.map {
                if (it.isBooleanValue) it.copy(isEnabled = newEnabled) else it
            })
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
            if (s.subCode == subCode && s.isBooleanValue) s.copy(isEnabled = s.originalEnabled) else s
        }
        val copy = ArrayList(flags)
        copy[idx] = uFlag.copy(subFlags = updatedSubs)
        return copy
    }

    fun resetAllFlagsToOriginal(
        flags: List<AnalyzedUniversalFlag>
    ): List<AnalyzedUniversalFlag> {
        return flags.map { uFlag ->
            uFlag.copy(subFlags = uFlag.subFlags.map {
                if (it.isBooleanValue) it.copy(isEnabled = it.originalEnabled) else it
            })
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
                        if (s.isBooleanValue) {
                            if (s.isEnabled) enabledSub++ else disabledSub++
                        }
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

    fun calculateDashboardStats(
        flags: List<AnalyzedUniversalFlag>,
        originalByteSize: Long = 0L,
        estimatedExportBytes: Long = 0L
    ): AnalysisDashboardStats {
        var totalSub = 0
        var enabledSub = 0
        var disabledSub = 0
        var nonBoolSub = 0
        var unknownCount = 0
        var modifiedCount = 0
        var allEnUni = 0
        var allDisUni = 0
        var mixedUni = 0

        for (f in flags) {
            if (f.isUnknown) unknownCount++
            var boolEn = 0
            var boolDis = 0
            for (s in f.subFlags) {
                totalSub++
                if (s.isBooleanValue) {
                    if (s.isEnabled) {
                        enabledSub++
                        boolEn++
                    } else {
                        disabledSub++
                        boolDis++
                    }
                } else {
                    nonBoolSub++
                }
                if (s.isUnknown) unknownCount++
                if (s.isModified) modifiedCount++
            }
            if (boolEn > 0 && boolDis == 0) allEnUni++
            else if (boolDis > 0 && boolEn == 0) allDisUni++
            else if (boolEn > 0 && boolDis > 0) mixedUni++
        }
        val boolTotal = enabledSub + disabledSub
        val percentage = if (boolTotal == 0) 0f else (enabledSub.toFloat() / boolTotal.toFloat()) * 100f

        return AnalysisDashboardStats(
            totalUniversalFlags = flags.size,
            totalSubFlags = totalSub,
            enabledSubFlags = enabledSub,
            disabledSubFlags = disabledSub,
            unknownCount = unknownCount,
            modifiedCount = modifiedCount,
            enabledPercentage = percentage,
            allEnabledUniversalCount = allEnUni,
            allDisabledUniversalCount = allDisUni,
            mixedUniversalCount = mixedUni,
            nonBooleanSubFlags = nonBoolSub,
            originalByteSize = originalByteSize,
            estimatedExportBytes = estimatedExportBytes
        )
    }

    fun estimateExportSizeBytes(
        state: ParsedBackupState,
        format: FlagAnalysisExportFormat = state.detectedExportFormat
    ): Long {
        val headerOverhead = when (format) {
            FlagAnalysisExportFormat.JSON -> 12L
            FlagAnalysisExportFormat.IBACKUP -> 340L
            FlagAnalysisExportFormat.INSTA_AIR, FlagAnalysisExportFormat.HUSH_GRAM -> 290L
        }
        var total = headerOverhead
        for (u in state.flags) {
            total += 10L + u.rawKey.length
            for (s in u.subFlags) {
                total += 8L + s.rawEntryString.length.coerceAtLeast(s.subCode.length + 10)
            }
        }
        for ((k, rawVal) in state.preservedBackupExtraRawJson) {
            total += 8L + k.length + rawVal.length
        }
        return total
    }

    fun defaultExportOptionsForState(state: ParsedBackupState): AnalysisExportOptions {
        val iMeta = AnalysisIBackupExportMeta(
            id = state.info?.id ?: 1000001L,
            releaseId = state.info?.releaseId ?: "",
            name = state.info?.name?.ifBlank { state.fileName.substringBeforeLast('.') }
                ?: state.fileName.substringBeforeLast('.').ifBlank { "MetaTools Backup" },
            author = state.info?.author?.ifBlank { "MetaTools User" } ?: "MetaTools User",
            authorId = state.info?.authorId?.takeIf { it > 0L }?.toString() ?: "",
            version = state.info?.version?.ifBlank { "1.0" } ?: "1.0",
            releaseDate = state.info?.releaseDate ?: "",
            changelog = state.info?.changelog ?: ""
        )
        return AnalysisExportOptions(
            format = state.detectedExportFormat,
            iBackupMeta = iMeta,
            instaAirMeta = state.sourceInstaAirMeta ?: AnalysisInstaAirExportMeta(),
            hushGramMeta = state.sourceHushGramMeta ?: AnalysisHushGramExportMeta()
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

    fun validateBackupForFormat(
        state: ParsedBackupState,
        options: AnalysisExportOptions
    ): List<String> {
        val errors = ArrayList<String>()
        if (state.flags.isEmpty()) {
            errors.add("Backup does not contain any universal flag entries.")
        }
        when (options.format) {
            FlagAnalysisExportFormat.JSON -> Unit
            FlagAnalysisExportFormat.IBACKUP -> {
                if (options.iBackupMeta.name.isBlank()) {
                    errors.add("iBackup info.name cannot be empty.")
                }
            }
            FlagAnalysisExportFormat.INSTA_AIR -> {
                val m = options.instaAirMeta
                validateHostedFormatMeta("InstaAir", m.project, m.hostPackage, m.hostVersion, m.hostCodeText, m.schemaSha256, m.schemaParametersText, errors)
            }
            FlagAnalysisExportFormat.HUSH_GRAM -> {
                val m = options.hushGramMeta
                validateHostedFormatMeta("HushGram", m.project, m.hostPackage, m.hostVersion, m.hostCodeText, m.schemaSha256, m.schemaParametersText, errors)
            }
        }
        return errors
    }

    private fun validateHostedFormatMeta(
        label: String,
        project: String,
        hostPackage: String,
        hostVersion: String,
        hostCodeText: String,
        sha256: String,
        paramsText: String,
        errorsOut: MutableList<String>
    ) {
        if (project.isBlank()) errorsOut.add("$label project identifier is required.")
        if (hostPackage.isBlank()) errorsOut.add("$label host.package is required.")
        if (hostVersion.isBlank()) errorsOut.add("$label host.version is required (not auto-generated).")
        val code = hostCodeText.trim().toLongOrNull()
        if (code == null || code <= 0L) errorsOut.add("$label host.code must be a valid positive build number.")
        if (!SHA256_HEX_REGEX.matches(sha256.trim())) {
            errorsOut.add("$label schema.sha256 must be a valid 64-char hex SHA-256 hash.")
        }
        val params = paramsText.trim().toLongOrNull()
        if (params == null || params <= 0L) errorsOut.add("$label schema.parameters must be a valid positive integer.")
    }

    /**
     * Streams updated backup directly to an Okio BufferedSink preserving original metadata,
     * _qe_overrides_, untouched keys, non-boolean entries, and exact entry layout — zero DOM clones.
     */
    fun writeExportToSink(
        sink: BufferedSink,
        state: ParsedBackupState,
        pretty: Boolean = true,
        options: AnalysisExportOptions? = null
    ) {
        val startNs = System.nanoTime()
        val effectiveOptions = options ?: defaultExportOptionsForState(state)
        val writer = StreamingJsonIo.createJsonWriter(sink, pretty)
        when (effectiveOptions.format) {
            FlagAnalysisExportFormat.JSON -> {
                writeBackupPayloadToWriter(writer, state)
            }
            FlagAnalysisExportFormat.IBACKUP -> {
                writeIBackupEnvelope(writer, state, effectiveOptions.iBackupMeta)
            }
            FlagAnalysisExportFormat.INSTA_AIR -> {
                val m = effectiveOptions.instaAirMeta
                writeOverridesEnvelope(
                    writer = writer,
                    state = state,
                    project = m.project.ifBlank { "InstaAir-overrides" },
                    format = m.format,
                    hostPackage = m.hostPackage.trim(),
                    hostVersion = m.hostVersion.trim(),
                    hostCode = m.hostCodeText.trim().toLongOrNull() ?: 0L,
                    schemaSha = m.schemaSha256.trim().lowercase(Locale.ROOT),
                    schemaParams = m.schemaParametersText.trim().toLongOrNull() ?: 0L
                )
            }
            FlagAnalysisExportFormat.HUSH_GRAM -> {
                val m = effectiveOptions.hushGramMeta
                writeOverridesEnvelope(
                    writer = writer,
                    state = state,
                    project = m.project.ifBlank { "HushGram-overrides" },
                    format = m.format,
                    hostPackage = m.hostPackage.trim(),
                    hostVersion = m.hostVersion.trim(),
                    hostCode = m.hostCodeText.trim().toLongOrNull() ?: 0L,
                    schemaSha = m.schemaSha256.trim().lowercase(Locale.ROOT),
                    schemaParams = m.schemaParametersText.trim().toLongOrNull() ?: 0L
                )
            }
        }
        writer.flush()
        PerformanceDiagnosticsManager.recordTiming(
            toolId = "flag_analysis",
            stage = ProcessingStage.GENERATING_OUTPUT,
            durationMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(0L),
            itemCount = state.flags.size
        )
    }

    private fun writeIBackupEnvelope(
        writer: com.squareup.moshi.JsonWriter,
        state: ParsedBackupState,
        meta: AnalysisIBackupExportMeta
    ) {
        writer.beginObject()
        val hasPreservedEnvelope = state.fileType == BackupFileType.IBACKUP &&
            state.envelopeHeaderRawJson.isNotEmpty()
        var wroteManifest = false
        var wroteInfo = false
        if (hasPreservedEnvelope) {
            for ((hk, hvRaw) in state.envelopeHeaderRawJson) {
                if (hk == "backup") continue
                if (hk == "manifest_version") wroteManifest = true
                if (hk == "info") {
                    wroteInfo = true
                    writeIBackupInfoObject(writer, state, meta)
                    continue
                }
                writer.name(hk)
                StreamingJsonIo.writeRawJsonValue(writer, hvRaw)
            }
        }
        if (!wroteManifest) {
            writer.name("manifest_version")
            writer.value((state.manifestVersion ?: 2).toLong())
        }
        if (!wroteInfo) {
            writeIBackupInfoObject(writer, state, meta)
        }
        writer.name("backup")
        writeBackupPayloadToWriter(writer, state)
        writer.endObject()
    }

    private fun writeIBackupInfoObject(
        writer: com.squareup.moshi.JsonWriter,
        state: ParsedBackupState,
        meta: AnalysisIBackupExportMeta
    ) {
        val safeReleaseId = meta.releaseId.trim().ifEmpty { state.info?.releaseId?.ifEmpty { UUID.randomUUID().toString() } ?: UUID.randomUUID().toString() }
        val safeDate = meta.releaseDate.trim().ifEmpty {
            state.info?.releaseDate?.ifEmpty { nowUtcIso() } ?: nowUtcIso()
        }
        val safeId = if (meta.id > 0L) meta.id else (state.info?.id ?: 1000001L)
        val safeName = meta.name.trim().ifEmpty { state.info?.name ?: state.fileName.substringBeforeLast('.') }.ifBlank { "MetaTools Backup" }
        val safeAuthor = meta.author.trim().ifEmpty { state.info?.author ?: "MetaTools User" }
        val safeVersion = meta.version.trim().ifEmpty { state.info?.version ?: "1.0" }
        val safeAuthorId = meta.authorId.trim().toLongOrNull() ?: (state.info?.authorId ?: 0L)

        writer.name("info")
        writer.beginObject()
        writer.name("id").value(safeId)
        writer.name("release_id").value(safeReleaseId)
        writer.name("name").value(safeName)
        writer.name("author").value(safeAuthor)
        writer.name("author_id").value(safeAuthorId)
        writer.name("version").value(safeVersion)
        writer.name("release_date").value(safeDate)
        writer.name("changelog").value(meta.changelog)
        writer.endObject()
    }

    private fun writeOverridesEnvelope(
        writer: com.squareup.moshi.JsonWriter,
        state: ParsedBackupState,
        project: String,
        format: Int,
        hostPackage: String,
        hostVersion: String,
        hostCode: Long,
        schemaSha: String,
        schemaParams: Long
    ) {
        writer.beginObject()
        writer.name("project").value(project)
        writer.name("format").value(format)
        writer.name("host")
        writer.beginObject()
        writer.name("package").value(hostPackage)
        writer.name("version").value(hostVersion)
        writer.name("code").value(hostCode)
        writer.endObject()
        writer.name("schema")
        writer.beginObject()
        writer.name("sha256").value(schemaSha)
        writer.name("parameters").value(schemaParams)
        writer.endObject()
        writer.name("overrides")
        writeBackupPayloadToWriter(writer, state)
        writer.endObject()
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
                val entry = if (sFlag.isBooleanValue && sFlag.isModified) {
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
    fun generateExportContent(
        state: ParsedBackupState,
        options: AnalysisExportOptions? = null
    ): Result<String> {
        return try {
            val buf = Buffer()
            writeExportToSink(buf, state, pretty = true, options = options)
            Result.success(buf.readUtf8())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun getSuggestedExportFileName(
        state: ParsedBackupState,
        format: FlagAnalysisExportFormat = state.detectedExportFormat
    ): String {
        val baseName = state.fileName.substringBeforeLast('.')
            .replace(Regex("""[^a-zA-Z0-9_\- ]"""), "_")
            .trim()
            .ifEmpty { "modified_backup" }

        return when (format) {
            FlagAnalysisExportFormat.IBACKUP -> "${baseName}_modified.ibackup"
            FlagAnalysisExportFormat.HUSH_GRAM -> "${baseName}_hushgram.json"
            FlagAnalysisExportFormat.INSTA_AIR -> "${baseName}_instaair.json"
            FlagAnalysisExportFormat.JSON -> "${baseName}_modified.json"
        }
    }

    fun replaceFileExtensionForFormat(
        currentFileName: String,
        targetFormat: FlagAnalysisExportFormat
    ): String {
        val clean = currentFileName.trim()
        val extNoDot = targetFormat.extension.removePrefix(".")
        if (clean.isEmpty()) return "modified_backup.$extNoDot"
        val base = clean.substringBeforeLast('.', missingDelimiterValue = clean)
        return "$base.$extNoDot"
    }

    private fun nowUtcIso(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date())
    }
}
