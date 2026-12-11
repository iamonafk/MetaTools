package com.example.data

import com.example.model.DiffStatus
import com.example.model.IssueSeverity
import com.example.model.MappingFormatKind
import com.example.model.MappingIssueItem
import com.example.model.MappingOriginKind
import com.example.model.MappingValidationReport
import com.example.model.ParsedMappingBundle
import com.example.model.SelectionFilterMode
import com.example.model.StudioBackupMatchReport
import com.example.model.StudioCategoryDiffStat
import com.example.model.StudioComparisonResult
import com.example.model.StudioComparisonSummary
import com.example.model.StudioConflictItem
import com.example.model.StudioConflictResolutionAction
import com.example.model.StudioConflictType
import com.example.model.StudioExportValidationReport
import com.example.model.StudioReportKind
import com.example.model.StudioSearchFilterState
import com.example.model.StudioSubFlagDiff
import com.example.model.StudioUniversalDiff
import com.example.model.SubFlag
import com.example.model.UniversalFlag
import com.squareup.moshi.JsonDataException
import com.squareup.moshi.JsonEncodingException
import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter
import okio.Buffer
import okio.buffer
import okio.source
import java.io.BufferedReader
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.security.DigestInputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipInputStream
import kotlin.math.max

/**
 * Streaming parser, validator, indexed Rule-4A comparator, search engine, and report formatter
 * for the unified Mapping Comparator & Backup Updater Studio.
 */
object MappingUpdaterCompareEngine {

    private const val MAX_ISSUES_STORED = 200
    private const val MAX_CONFLICTS_STORED = 2500
    private const val MAX_INVALID_SAMPLES = 50
    private const val MAX_ZIP_ENTRIES = 64
    private const val MAX_ZIP_ENTRY_BYTES = 64L * 1024L * 1024L
    private const val MAX_ZIP_TOTAL_BYTES = 128L * 1024L * 1024L

    private val VERSION_REGEX = Regex(
        """(?i)(?:^|[_\-\sv])(\d{2,4}\.\d+(?:\.\d+){1,3})(?:$|[_\-\s.])"""
    )
    private val WRAPPER_ARRAY_KEYS = setOf("mappings", "flags", "entries", "data", "items", "universal_flags")
    private val VERSION_META_KEYS = setOf("version", "app_version", "ig_version", "schema_version", "mapping_version", "build")
    private val CATEGORY_ORDER: Map<String, Int> by lazy {
        MetaConfigParser.CATEGORY_NAMES.withIndex().associate { it.value to it.index }
    }

    fun universalIdentityKey(code: String, name: String): String = "$code\u0000$name"
    fun subIdentityKey(parentKey: String, subCode: String, subName: String): String = "$parentKey\u0000$subCode\u0000$subName"
    fun codePairKey(universalCode: String, subCode: String): String = "$universalCode\u0000$subCode"

    fun bundleFromMappingIndex(
        index: MappingIndex,
        originOverride: MappingOriginKind? = null
    ): ParsedMappingBundle {
        val origin = originOverride ?: if (index.isCustom) {
            MappingOriginKind.ACTIVE_CUSTOM
        } else {
            MappingOriginKind.BUILT_IN
        }
        val codeCounts = HashMap<String, Int>(index.flags.size * 2)
        val nameCounts = HashMap<String, Int>(index.flags.size * 2)
        val dupCodes = HashSet<String>()
        val dupNames = HashSet<String>()
        val dupSubKeys = HashSet<String>()
        val emptyParamCodes = HashSet<String>()
        var nonNumeric = 0
        var totalSubs = 0

        for (flag in index.flags) {
            if (!isNumericCode(flag.code)) nonNumeric++
            val cc = (codeCounts[flag.code] ?: 0) + 1
            codeCounts[flag.code] = cc
            if (cc > 1) dupCodes.add(flag.code)
            val nc = (nameCounts[flag.name] ?: 0) + 1
            nameCounts[flag.name] = nc
            if (nc > 1) dupNames.add(flag.name)
            if (flag.subFlags.isEmpty()) emptyParamCodes.add(flag.code)
            val seenSubCodes = HashSet<String>(flag.subFlags.size * 2)
            for (sf in flag.subFlags) {
                totalSubs++
                if (!isNumericCode(sf.code)) nonNumeric++
                if (sf.code.isNotEmpty() && !seenSubCodes.add(sf.code)) {
                    dupSubKeys.add(codePairKey(flag.code, sf.code))
                }
            }
        }

        val version = extractVersionFromFileName(index.sourceName)
        val confidence = computeConfidence(
            validUniversals = index.flags.size,
            invalidCount = 0,
            orphanCount = 0,
            dupCodeCount = dupCodes.size,
            nonNumericCount = nonNumeric
        )
        val validation = MappingValidationReport(
            isValid = index.flags.isNotEmpty(),
            formatKind = MappingFormatKind.COLON_STRING_ARRAY,
            totalRawEntries = index.flags.size,
            validUniversalCount = index.flags.size,
            totalSubFlagCount = totalSubs,
            invalidEntryCount = 0,
            emptyParameterCount = emptyParamCodes.size,
            duplicateUniversalCodeCount = dupCodes.size,
            duplicateUniversalNameCount = dupNames.size,
            duplicateSubFlagCount = dupSubKeys.size,
            orphanedSubFlagCount = 0,
            nonNumericCodeCount = nonNumeric,
            parentChildValid = true,
            detectedVersion = version,
            confidencePercent = confidence,
            statusLabel = if (dupCodes.isEmpty()) "Validated" else "Valid with duplicates"
        )
        return ParsedMappingBundle(
            id = "idx_${index.fingerprint.take(16)}",
            displayName = index.sourceName,
            originKind = origin,
            formatKind = MappingFormatKind.COLON_STRING_ARRAY,
            byteSize = index.byteSize,
            sha256 = index.fingerprint,
            importedAt = System.currentTimeMillis(),
            detectedVersion = version,
            flags = index.flags,
            validation = validation,
            duplicateUniversalCodes = dupCodes,
            duplicateUniversalNames = dupNames,
            duplicateSubKeys = dupSubKeys,
            orphanedSubEntries = emptyList(),
            emptyParamUniversalCodes = emptyParamCodes,
            invalidRawSamples = emptyList(),
            parseDurationMs = 0L,
            sourceFileNames = listOf(index.sourceName),
            existingIndex = index
        )
    }

    fun parseMappingText(
        rawText: String,
        displayName: String,
        originKind: MappingOriginKind,
        checkCancelled: () -> Unit = {},
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): ParsedMappingBundle {
        val bytes = rawText.toByteArray(Charsets.UTF_8)
        return parseMappingStream(
            inputStream = ByteArrayInputStream(bytes),
            displayName = displayName,
            originKind = originKind,
            expectedBytes = bytes.size.toLong(),
            checkCancelled = checkCancelled,
            onProgress = onProgress
        )
    }

    /**
     * Parses a mapping source stream via Okio/Moshi without materializing a full DOM.
     */
    fun parseMappingStream(
        inputStream: InputStream,
        displayName: String,
        originKind: MappingOriginKind,
        expectedBytes: Long = -1L,
        checkCancelled: () -> Unit = {},
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): ParsedMappingBundle {
        val startNs = System.nanoTime()
        val digest = MessageDigest.getInstance("SHA-256")
        val digestStream = DigestInputStream(inputStream, digest)
        val counting = CountingOkioSource(digestStream.source())
        val buffered = counting.buffer()

        val accumulator = ParseAccumulator(displayName)

        try {
            // Skip UTF-8 BOM if present
            if (buffered.request(3) &&
                buffered.buffer[0] == 0xEF.toByte() &&
                buffered.buffer[1] == 0xBB.toByte() &&
                buffered.buffer[2] == 0xBF.toByte()
            ) {
                buffered.skip(3)
            }

            // Peek first non-whitespace byte without consuming stream
            val firstChar = peekFirstNonWhitespaceChar(buffered)
            if (firstChar == null) {
                return buildErrorBundle(
                    displayName = displayName,
                    originKind = originKind,
                    formatKind = MappingFormatKind.UNKNOWN,
                    byteSize = counting.bytesReadCount,
                    sha256 = digestToHex(digest),
                    summary = "Mapping source is empty.",
                    startNs = startNs
                )
            }

            if (firstChar == '[' || firstChar == '{') {
                val reader = JsonReader.of(buffered)
                reader.isLenient = false
                if (firstChar == '[') {
                    accumulator.formatKind = MappingFormatKind.COLON_STRING_ARRAY
                    parseJsonMappingArray(reader, accumulator, expectedBytes, counting, checkCancelled, onProgress)
                } else {
                    parseJsonMappingObject(reader, accumulator, expectedBytes, counting, checkCancelled, onProgress)
                }
                // Drain remaining whitespace so digest covers whole file and catch trailing garbage
                val trailing = runCatching { reader.peek() }.getOrNull()
                if (trailing != null && trailing != JsonReader.Token.END_DOCUMENT) {
                    throw JsonEncodingException("Unexpected trailing JSON content near ${reader.path}")
                }
            } else {
                accumulator.formatKind = MappingFormatKind.NEWLINE_DELIMITED_TEXT
                parseNewlineDelimitedText(buffered.inputStream(), accumulator, expectedBytes, counting, checkCancelled, onProgress)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            val (line, col) = extractLineAndColumn(e.message)
            val reason = when (e) {
                is JsonEncodingException -> "Malformed JSON syntax: ${e.message ?: "unexpected token"}"
                is JsonDataException -> "Unexpected JSON structure: ${e.message ?: "invalid value type"}"
                else -> e.message ?: "Failed to parse mapping file."
            }
            return buildErrorBundle(
                displayName = displayName,
                originKind = originKind,
                formatKind = accumulator.formatKind,
                byteSize = max(counting.bytesReadCount, expectedBytes.coerceAtLeast(0L)),
                sha256 = digestToHex(digest),
                summary = reason,
                line = line,
                column = col,
                startNs = startNs,
                partialIssues = accumulator.issues
            )
        }

        val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(0L)
        onProgress(1f, "Parsed ${accumulator.flags.size} universal flags")
        return accumulator.toBundle(
            originKind = originKind,
            byteSize = counting.bytesReadCount,
            sha256 = digestToHex(digest),
            parseDurationMs = elapsedMs
        )
    }

    /**
     * Safely extracts and parses JSON/TXT mapping entries inside a ZIP archive.
     * Enforces Zip Slip path-traversal protection plus per-entry, total byte, and entry count caps.
     */
    fun parseMappingZipStream(
        inputStream: InputStream,
        archiveName: String,
        checkCancelled: () -> Unit = {},
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): ParsedMappingBundle {
        val startNs = System.nanoTime()
        val bundles = ArrayList<ParsedMappingBundle>()
        val rejectedIssues = ArrayList<MappingIssueItem>()
        var entryCount = 0
        var totalUncompressed = 0L

        try {
            ZipInputStream(inputStream.buffered(65536)).use { zis ->
                while (true) {
                    checkCancelled()
                    val entry = zis.nextEntry ?: break
                    entryCount++
                    if (entryCount > MAX_ZIP_ENTRIES) {
                        rejectedIssues.add(
                            MappingIssueItem(
                                IssueSeverity.CRITICAL,
                                "ZIP_ENTRY_LIMIT",
                                "Archive exceeded maximum allowed entry count ($MAX_ZIP_ENTRIES)."
                            )
                        )
                        break
                    }
                    val rawEntryName = entry.name ?: ""
                    if (isUnsafeZipPath(rawEntryName)) {
                        zis.closeEntry()
                        return buildErrorBundle(
                            displayName = archiveName,
                            originKind = MappingOriginKind.ZIP_DOCUMENT,
                            formatKind = MappingFormatKind.ZIP_ARCHIVE,
                            byteSize = totalUncompressed,
                            sha256 = MetaToolsSharedUtils.sha256(archiveName),
                            summary = "Rejected unsafe ZIP archive entry path: $rawEntryName",
                            startNs = startNs,
                            partialIssues = listOf(
                                MappingIssueItem(
                                    IssueSeverity.CRITICAL,
                                    "ZIP_SLIP_BLOCKED",
                                    "Unsafe relative or absolute path detected in ZIP entry '$rawEntryName'."
                                )
                            )
                        )
                    }
                    if (entry.isDirectory) {
                        zis.closeEntry()
                        continue
                    }
                    val safeBaseName = rawEntryName.substringAfterLast('/').substringAfterLast('\\')
                    val lower = safeBaseName.lowercase(Locale.ROOT)
                    if (!lower.endsWith(".json") && !lower.endsWith(".txt") && !lower.endsWith(".map")) {
                        zis.closeEntry()
                        continue
                    }
                    if (safeBaseName.startsWith("._") || rawEntryName.startsWith("__MACOSX/")) {
                        zis.closeEntry()
                        continue
                    }

                    onProgress(0.2f, "Reading archive entry $safeBaseName…")
                    val baos = ByteArrayOutputStream(16384)
                    val buffer = ByteArray(16384)
                    var entryBytes = 0L
                    while (true) {
                        checkCancelled()
                        val n = zis.read(buffer)
                        if (n < 0) break
                        entryBytes += n
                        totalUncompressed += n
                        if (entryBytes > MAX_ZIP_ENTRY_BYTES || totalUncompressed > MAX_ZIP_TOTAL_BYTES) {
                            zis.closeEntry()
                            return buildErrorBundle(
                                displayName = archiveName,
                                originKind = MappingOriginKind.ZIP_DOCUMENT,
                                formatKind = MappingFormatKind.ZIP_ARCHIVE,
                                byteSize = totalUncompressed,
                                sha256 = MetaToolsSharedUtils.sha256(archiveName),
                                summary = "ZIP archive uncompressed size exceeded safety cap.",
                                startNs = startNs
                            )
                        }
                        baos.write(buffer, 0, n)
                    }
                    zis.closeEntry()

                    val parsed = parseMappingStream(
                        inputStream = ByteArrayInputStream(baos.toByteArray()),
                        displayName = safeBaseName,
                        originKind = MappingOriginKind.ZIP_DOCUMENT,
                        expectedBytes = entryBytes,
                        checkCancelled = checkCancelled
                    )
                    if (parsed.validation.isValid && parsed.flags.isNotEmpty()) {
                        bundles.add(parsed)
                    } else {
                        rejectedIssues.add(
                            MappingIssueItem(
                                IssueSeverity.WARNING,
                                "ZIP_ENTRY_SKIPPED",
                                "Skipped '$safeBaseName': ${parsed.validation.errorSummary ?: "no valid entries"}"
                            )
                        )
                    }
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            return buildErrorBundle(
                displayName = archiveName,
                originKind = MappingOriginKind.ZIP_DOCUMENT,
                formatKind = MappingFormatKind.ZIP_ARCHIVE,
                byteSize = totalUncompressed,
                sha256 = MetaToolsSharedUtils.sha256(archiveName),
                summary = "Unable to read ZIP archive: ${e.message ?: "corrupted stream"}",
                startNs = startNs
            )
        }

        if (bundles.isEmpty()) {
            return buildErrorBundle(
                displayName = archiveName,
                originKind = MappingOriginKind.ZIP_DOCUMENT,
                formatKind = MappingFormatKind.ZIP_ARCHIVE,
                byteSize = totalUncompressed,
                sha256 = MetaToolsSharedUtils.sha256(archiveName),
                summary = "No valid JSON or TXT mapping files were found inside '$archiveName'.",
                startNs = startNs,
                partialIssues = rejectedIssues
            )
        }

        val combined = if (bundles.size == 1) {
            val single = bundles[0]
            ParsedMappingBundle(
                id = single.id,
                displayName = "$archiveName (${single.displayName})",
                originKind = MappingOriginKind.ZIP_DOCUMENT,
                formatKind = MappingFormatKind.ZIP_ARCHIVE,
                byteSize = single.byteSize,
                sha256 = single.sha256,
                importedAt = System.currentTimeMillis(),
                detectedVersion = single.detectedVersion ?: extractVersionFromFileName(archiveName),
                flags = single.flags,
                validation = single.validation.copy(
                    formatKind = MappingFormatKind.ZIP_ARCHIVE,
                    issues = (single.validation.issues + rejectedIssues).take(MAX_ISSUES_STORED)
                ),
                duplicateUniversalCodes = single.duplicateUniversalCodes,
                duplicateUniversalNames = single.duplicateUniversalNames,
                duplicateSubKeys = single.duplicateSubKeys,
                orphanedSubEntries = single.orphanedSubEntries,
                emptyParamUniversalCodes = single.emptyParamUniversalCodes,
                invalidRawSamples = single.invalidRawSamples,
                parseDurationMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(0L),
                sourceFileNames = listOf(single.displayName)
            )
        } else {
            mergeParsedMappings(
                bundles = bundles,
                displayName = archiveName,
                originKind = MappingOriginKind.ZIP_DOCUMENT,
                formatKind = MappingFormatKind.ZIP_ARCHIVE
            )
        }
        onProgress(1f, "Loaded ${combined.totalUniversalFlags} flags from archive")
        return combined
    }

    /**
     * Merges multiple parsed mappings while accurately flagging any cross-file duplicate codes/names.
     */
    fun mergeParsedMappings(
        bundles: List<ParsedMappingBundle>,
        displayName: String = "Merged (${bundles.size} files)",
        originKind: MappingOriginKind = MappingOriginKind.MULTI_DOCUMENT,
        formatKind: MappingFormatKind = MappingFormatKind.MERGED_MULTI_FILE
    ): ParsedMappingBundle {
        val startNs = System.nanoTime()
        val acc = ParseAccumulator(displayName)
        acc.formatKind = formatKind
        var totalBytes = 0L
        val hashBuilder = StringBuilder()
        val names = ArrayList<String>()

        for (b in bundles) {
            totalBytes += b.byteSize
            hashBuilder.append(b.sha256).append('|')
            names.addAll(b.sourceFileNames)
            if (acc.detectedVersion == null && b.detectedVersion != null) {
                acc.detectedVersion = b.detectedVersion
            }
            for (orphan in b.orphanedSubEntries) {
                acc.recordOrphan(orphan)
            }
            for (sample in b.invalidRawSamples) {
                acc.recordInvalid(sample, "Invalid entry in ${b.displayName}")
            }
            for (flag in b.flags) {
                acc.addUniversalFlag(flag)
            }
        }
        val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(0L)
        return acc.toBundle(
            originKind = originKind,
            byteSize = totalBytes,
            sha256 = MetaToolsSharedUtils.sha256(hashBuilder.toString()),
            parseDurationMs = elapsedMs,
            sourceFileNames = names
        )
    }

    /**
     * Deterministic, O(N + M) mapping comparison obeying Rule 4A strictly.
     */
    fun compareMappings(
        baseline: ParsedMappingBundle,
        target: ParsedMappingBundle,
        checkCancelled: () -> Unit = {},
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): StudioComparisonResult {
        val startNs = System.nanoTime()
        onProgress(0.05f, "Indexing baseline and target mappings…")

        val baseFlags = baseline.flags
        val targetFlags = target.flags

        val baseByCode = HashMap<String, MutableList<Int>>(baseFlags.size * 2)
        val baseByName = HashMap<String, MutableList<Int>>(baseFlags.size * 2)
        for (i in baseFlags.indices) {
            if ((i and 2047) == 0) checkCancelled()
            val f = baseFlags[i]
            baseByCode.getOrPut(f.code) { ArrayList(1) }.add(i)
            baseByName.getOrPut(f.name) { ArrayList(1) }.add(i)
        }

        val targetByCode = HashMap<String, MutableList<Int>>(targetFlags.size * 2)
        val targetByName = HashMap<String, MutableList<Int>>(targetFlags.size * 2)
        for (i in targetFlags.indices) {
            if ((i and 2047) == 0) checkCancelled()
            val f = targetFlags[i]
            targetByCode.getOrPut(f.code) { ArrayList(1) }.add(i)
            targetByName.getOrPut(f.name) { ArrayList(1) }.add(i)
        }

        val baseMatched = BooleanArray(baseFlags.size)
        val targetMatched = BooleanArray(targetFlags.size)

        val diffs = ArrayList<StudioUniversalDiff>(max(baseFlags.size, targetFlags.size) + 64)
        val conflicts = ArrayList<StudioConflictItem>(128)
        var totalConflictCount = 0

        fun emitConflict(item: StudioConflictItem) {
            totalConflictCount++
            if (conflicts.size < MAX_CONFLICTS_STORED) {
                conflicts.add(item)
            }
        }

        onProgress(0.30f, "Comparing universal flags and sub-flags…")

        // Phase 1: Match by exact code (unique 1-to-1 first, then exact (code, name) when duplicates exist)
        for (ti in targetFlags.indices) {
            if ((ti and 1023) == 0) {
                checkCancelled()
                onProgress(0.30f + 0.35f * (ti.toFloat() / max(1, targetFlags.size)), "Comparing universal flags ($ti / ${targetFlags.size})…")
            }
            val tf = targetFlags[ti]
            val tCodeList = targetByCode[tf.code] ?: continue
            val bCodeList = baseByCode[tf.code] ?: continue

            val matchedBaseIdx: Int? = if (tCodeList.size == 1 && bCodeList.size == 1 && !baseMatched[bCodeList[0]]) {
                bCodeList[0]
            } else {
                bCodeList.firstOrNull { !baseMatched[it] && baseFlags[it].name == tf.name }
            }

            if (matchedBaseIdx != null) {
                baseMatched[matchedBaseIdx] = true
                targetMatched[ti] = true
                val bf = baseFlags[matchedBaseIdx]
                val isDupCode = tCodeList.size > 1 || bCodeList.size > 1
                val isDupName = (targetByName[tf.name]?.size ?: 0) > 1
                val pairDiff = buildMatchedUniversalDiff(
                    ordinal = diffs.size,
                    base = bf,
                    target = tf,
                    codeChanged = false,
                    isDupCode = isDupCode,
                    isDupName = isDupName,
                    emitConflict = ::emitConflict
                )
                diffs.add(pairDiff)
            }
        }

        onProgress(0.68f, "Detecting unique code changes and additions…")

        // Phase 2: Unique exact name with different numeric code -> CODE_CHANGED
        for (ti in targetFlags.indices) {
            if (targetMatched[ti]) continue
            if ((ti and 1023) == 0) checkCancelled()
            val tf = targetFlags[ti]
            val tNameList = targetByName[tf.name] ?: continue
            val bNameList = baseByName[tf.name] ?: continue
            if (tNameList.size == 1 && bNameList.size == 1) {
                val bi = bNameList[0]
                if (!baseMatched[bi]) {
                    val bf = baseFlags[bi]
                    baseMatched[bi] = true
                    targetMatched[ti] = true
                    val isDupCode = (targetByCode[tf.code]?.size ?: 0) > 1
                    val pairDiff = buildMatchedUniversalDiff(
                        ordinal = diffs.size,
                        base = bf,
                        target = tf,
                        codeChanged = bf.code != tf.code,
                        isDupCode = isDupCode,
                        isDupName = false,
                        emitConflict = ::emitConflict
                    )
                    diffs.add(pairDiff)
                }
            }
        }

        // Phase 3: Remaining unmatched target entries -> NEW (strictly no fuzzy matching!)
        for (ti in targetFlags.indices) {
            if (targetMatched[ti]) continue
            if ((ti and 1023) == 0) checkCancelled()
            val tf = targetFlags[ti]
            val isDupCode = (targetByCode[tf.code]?.size ?: 0) > 1
            val isDupName = (targetByName[tf.name]?.size ?: 0) > 1
            val key = uniqueDiffKey(universalIdentityKey(tf.code, tf.name), ti, isDupCode || isDupName)
            val subDiffs = buildSingleSideSubDiffs(key, tf, DiffStatus.NEW, ::emitConflict)
            val emptyParams = tf.subFlags.isEmpty()
            val note = buildList {
                if (isDupCode) add("Duplicate universal code ${tf.code} in imported mapping")
                if (isDupName) add("Duplicate universal name in imported mapping")
                if (emptyParams) add("No sub-flags defined")
            }.joinToString(" • ").ifEmpty { null }

            diffs.add(
                StudioUniversalDiff(
                    key = key,
                    ordinal = diffs.size,
                    code = tf.code,
                    name = tf.name,
                    category = tf.category,
                    status = DiffStatus.NEW,
                    subFlags = subDiffs,
                    newSubCount = subDiffs.size,
                    removedSubCount = 0,
                    updatedSubCount = 0,
                    unchangedSubCount = 0,
                    isDuplicateCode = isDupCode,
                    isDuplicateName = isDupName,
                    isConflicting = isDupCode || isDupName,
                    hasEmptyParams = emptyParams,
                    isCodeNumeric = isNumericCode(tf.code),
                    conflictNote = note
                )
            )
            if (emptyParams) {
                emitConflict(
                    StudioConflictItem(
                        id = "empty_${tf.code}_${ti}",
                        type = StudioConflictType.EMPTY_PARAMETERS,
                        severity = IssueSeverity.INFO,
                        universalCode = tf.code,
                        universalName = tf.name,
                        category = tf.category,
                        baselineDetail = "Not present",
                        targetDetail = "Universal flag defines 0 sub-flags"
                    )
                )
            }
        }

        // Phase 4: Remaining unmatched baseline entries -> REMOVED
        for (bi in baseFlags.indices) {
            if (baseMatched[bi]) continue
            if ((bi and 1023) == 0) checkCancelled()
            val bf = baseFlags[bi]
            val isDupCode = (baseByCode[bf.code]?.size ?: 0) > 1
            val isDupName = (baseByName[bf.name]?.size ?: 0) > 1
            val key = uniqueDiffKey("rem:${universalIdentityKey(bf.code, bf.name)}", bi, isDupCode || isDupName)
            val subDiffs = buildSingleSideSubDiffs(key, bf, DiffStatus.REMOVED, ::emitConflict)
            diffs.add(
                StudioUniversalDiff(
                    key = key,
                    ordinal = diffs.size,
                    code = bf.code,
                    name = bf.name,
                    category = bf.category,
                    status = DiffStatus.REMOVED,
                    subFlags = subDiffs,
                    newSubCount = 0,
                    removedSubCount = subDiffs.size,
                    updatedSubCount = 0,
                    unchangedSubCount = 0,
                    isDuplicateCode = isDupCode,
                    isDuplicateName = isDupName,
                    isConflicting = isDupCode || isDupName,
                    hasEmptyParams = bf.subFlags.isEmpty(),
                    isCodeNumeric = isNumericCode(bf.code)
                )
            )
        }

        // Emit duplicate universal code/name conflicts for target mapping
        for (dupCode in target.duplicateUniversalCodes) {
            val group = targetByCode[dupCode].orEmpty().map { targetFlags[it] }
            val first = group.firstOrNull() ?: continue
            emitConflict(
                StudioConflictItem(
                    id = "dup_ucode_$dupCode",
                    type = StudioConflictType.DUPLICATE_UNIVERSAL_CODE,
                    severity = IssueSeverity.WARNING,
                    universalCode = dupCode,
                    universalName = first.name,
                    category = first.category,
                    baselineDetail = "${baseByCode[dupCode]?.size ?: 0} occurrence(s) in active",
                    targetDetail = "${group.size} occurrence(s) in new mapping: ${group.take(3).joinToString { it.name }}",
                    isAutoSkippableDuplicate = true
                )
            )
        }
        for (dupName in target.duplicateUniversalNames) {
            val group = targetByName[dupName].orEmpty().map { targetFlags[it] }
            val first = group.firstOrNull() ?: continue
            emitConflict(
                StudioConflictItem(
                    id = "dup_uname_${dupName.hashCode()}",
                    type = StudioConflictType.DUPLICATE_UNIVERSAL_NAME,
                    severity = IssueSeverity.WARNING,
                    universalCode = first.code,
                    universalName = dupName,
                    category = first.category,
                    baselineDetail = "${baseByName[dupName]?.size ?: 0} occurrence(s) in active",
                    targetDetail = "${group.size} occurrence(s) with codes: ${group.take(3).joinToString { it.code }}",
                    isAutoSkippableDuplicate = true
                )
            )
        }
        // Orphaned sub-flags & invalid sample entries from target mapping
        target.orphanedSubEntries.forEachIndexed { idx, raw ->
            emitConflict(
                StudioConflictItem(
                    id = "orphan_$idx",
                    type = StudioConflictType.MISSING_PARENT,
                    severity = IssueSeverity.WARNING,
                    universalCode = "",
                    universalName = "(Orphaned entry #$idx)",
                    category = "Other",
                    baselineDetail = "N/A",
                    targetDetail = raw.take(160)
                )
            )
        }
        target.invalidRawSamples.forEachIndexed { idx, raw ->
            emitConflict(
                StudioConflictItem(
                    id = "invalid_$idx",
                    type = StudioConflictType.INVALID_MAPPING_ENTRY,
                    severity = IssueSeverity.WARNING,
                    universalCode = "",
                    universalName = "(Invalid entry #$idx)",
                    category = "Other",
                    baselineDetail = "N/A",
                    targetDetail = raw.take(160)
                )
            )
        }

        onProgress(0.86f, "Aggregating category breakdown and search keys…")

        // Build lookup maps, normalized arrays, category stats, and totals
        val byKey = HashMap<String, StudioUniversalDiff>(diffs.size * 2)
        val byCode = HashMap<String, MutableList<StudioUniversalDiff>>(diffs.size * 2)
        val normalizedNames = Array(diffs.size) { "" }
        val normalizedCats = Array(diffs.size) { "" }
        val allNewUniversalKeys = LinkedHashSet<String>()
        val allNewSubKeys = LinkedHashSet<String>()

        var newU = 0; var remU = 0; var updU = 0; var ccU = 0; var uncU = 0
        var newS = 0; var remS = 0; var updS = 0; var ccS = 0; var uncS = 0
        var subDiffTotal = 0

        class MutableCatAcc {
            var baseU = 0; var targetU = 0
            var newU = 0; var remU = 0; var updU = 0; var ccU = 0; var uncU = 0
            var newS = 0; var remS = 0; var dup = 0; var conf = 0
        }
        val catAccMap = HashMap<String, MutableCatAcc>(68)
        for (bf in baseFlags) {
            catAccMap.getOrPut(bf.category) { MutableCatAcc() }.baseU++
        }
        for (tf in targetFlags) {
            catAccMap.getOrPut(tf.category) { MutableCatAcc() }.targetU++
        }

        for (i in diffs.indices) {
            val d = diffs[i]
            byKey[d.key] = d
            byCode.getOrPut(d.code) { ArrayList(1) }.add(d)
            normalizedNames[i] = normalizeSearchText(d.name)
            normalizedCats[i] = normalizeSearchText(d.category)
            val catAcc = catAccMap.getOrPut(d.category) { MutableCatAcc() }
            when (d.status) {
                DiffStatus.NEW -> {
                    newU++
                    catAcc.newU++
                    allNewUniversalKeys.add(d.key)
                }
                DiffStatus.REMOVED -> {
                    remU++
                    catAcc.remU++
                }
                DiffStatus.UPDATED -> {
                    updU++
                    catAcc.updU++
                }
                DiffStatus.CODE_CHANGED -> {
                    ccU++
                    catAcc.ccU++
                }
                DiffStatus.UNCHANGED -> {
                    uncU++
                    catAcc.uncU++
                }
            }
            if (d.isDuplicate) catAcc.dup++
            if (d.isConflicting) catAcc.conf++
            catAcc.newS += d.newSubCount
            catAcc.remS += d.removedSubCount

            subDiffTotal += d.subFlags.size
            for (sf in d.subFlags) {
                when (sf.status) {
                    DiffStatus.NEW -> {
                        newS++
                        allNewSubKeys.add(sf.key)
                    }
                    DiffStatus.REMOVED -> remS++
                    DiffStatus.UPDATED -> updS++
                    DiffStatus.CODE_CHANGED -> ccS++
                    DiffStatus.UNCHANGED -> uncS++
                }
            }
        }

        val categoryStats = catAccMap.entries
            .map { (cat, a) ->
                StudioCategoryDiffStat(
                    category = cat,
                    baselineUniversalCount = a.baseU,
                    targetUniversalCount = a.targetU,
                    newUniversalCount = a.newU,
                    removedUniversalCount = a.remU,
                    updatedUniversalCount = a.updU,
                    codeChangedCount = a.ccU,
                    unchangedUniversalCount = a.uncU,
                    newSubFlagCount = a.newS,
                    removedSubFlagCount = a.remS,
                    duplicateCount = a.dup,
                    conflictCount = a.conf
                )
            }
            .sortedWith(compareBy<StudioCategoryDiffStat> { CATEGORY_ORDER[it.category] ?: Int.MAX_VALUE }.thenBy { it.category })
        val categoryStatMap = categoryStats.associateBy { it.category }

        val dupUniversalTotal = target.duplicateUniversalCodes.size + target.duplicateUniversalNames.size
        val confidence = computeConfidence(
            validUniversals = target.totalUniversalFlags,
            invalidCount = target.validation.invalidEntryCount,
            orphanCount = target.validation.orphanedSubFlagCount,
            dupCodeCount = target.duplicateUniversalCodes.size,
            nonNumericCount = target.validation.nonNumericCodeCount
        )
        val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(0L)
        val summary = StudioComparisonSummary(
            baselineName = baseline.displayName,
            targetName = target.displayName,
            baselineUniversalCount = baseline.totalUniversalFlags,
            baselineSubFlagCount = baseline.totalSubFlags,
            targetUniversalCount = target.totalUniversalFlags,
            targetSubFlagCount = target.totalSubFlags,
            newUniversalCount = newU,
            newSubFlagCount = newS,
            removedUniversalCount = remU,
            removedSubFlagCount = remS,
            updatedUniversalCount = updU,
            updatedSubFlagCount = updS,
            codeChangedUniversalCount = ccU,
            codeChangedSubFlagCount = ccS,
            unchangedUniversalCount = uncU,
            unchangedSubFlagCount = uncS,
            duplicateUniversalCount = dupUniversalTotal,
            duplicateSubFlagCount = target.duplicateSubKeys.size,
            conflictCount = totalConflictCount,
            missingEntryCount = target.orphanedSubEntries.size,
            emptyParameterCount = target.emptyParamUniversalCodes.size,
            invalidEntryCount = target.validation.invalidEntryCount,
            orphanedSubFlagCount = target.orphanedSubEntries.size,
            parentChildValid = baseline.validation.parentChildValid && target.validation.parentChildValid,
            confidencePercent = confidence,
            validationStatusLabel = when {
                !target.validation.isValid -> "Validation Failed"
                totalConflictCount == 0 -> "Clean Match"
                target.duplicateUniversalCodes.isNotEmpty() -> "Verified with Conflicts"
                else -> "Verified with Notices"
            },
            durationMs = elapsedMs,
            comparedAt = System.currentTimeMillis()
        )

        onProgress(1f, "Comparison complete")
        return StudioComparisonResult(
            id = "cmp_${UUID.randomUUID().toString().take(8)}",
            baselineId = baseline.id,
            targetId = target.id,
            summary = summary,
            universalDiffs = diffs,
            universalByKey = byKey,
            universalByCode = byCode,
            subDiffCount = subDiffTotal,
            conflicts = conflicts,
            categoryStats = categoryStats,
            categoryStatMap = categoryStatMap,
            normalizedUniversalNames = normalizedNames,
            normalizedCategories = normalizedCats,
            allNewUniversalKeys = allNewUniversalKeys,
            allNewSubKeys = allNewSubKeys
        )
    }

    private fun buildMatchedUniversalDiff(
        ordinal: Int,
        base: UniversalFlag,
        target: UniversalFlag,
        codeChanged: Boolean,
        isDupCode: Boolean,
        isDupName: Boolean,
        emitConflict: (StudioConflictItem) -> Unit
    ): StudioUniversalDiff {
        val parentKey = uniqueDiffKey(universalIdentityKey(target.code, target.name), ordinal, isDupCode || isDupName)
        val baseSubs = base.subFlags
        val targetSubs = target.subFlags

        val baseSubByCode = HashMap<String, MutableList<Int>>(baseSubs.size * 2)
        val baseSubByName = HashMap<String, MutableList<Int>>(baseSubs.size * 2)
        for (i in baseSubs.indices) {
            val s = baseSubs[i]
            baseSubByCode.getOrPut(s.code) { ArrayList(1) }.add(i)
            if (s.name.isNotEmpty()) baseSubByName.getOrPut(s.name) { ArrayList(1) }.add(i)
        }
        val targetSubByCode = HashMap<String, MutableList<Int>>(targetSubs.size * 2)
        val targetSubByName = HashMap<String, MutableList<Int>>(targetSubs.size * 2)
        for (i in targetSubs.indices) {
            val s = targetSubs[i]
            targetSubByCode.getOrPut(s.code) { ArrayList(1) }.add(i)
            if (s.name.isNotEmpty()) targetSubByName.getOrPut(s.name) { ArrayList(1) }.add(i)
        }

        val bSubMatched = BooleanArray(baseSubs.size)
        val tSubMatched = BooleanArray(targetSubs.size)
        val subDiffs = ArrayList<StudioSubFlagDiff>(max(baseSubs.size, targetSubs.size))
        var newSub = 0; var remSub = 0; var updSub = 0; var uncSub = 0; var overlappingSubs = 0

        for (ti in targetSubs.indices) {
            val ts = targetSubs[ti]
            val tList = targetSubByCode[ts.code].orEmpty()
            val bList = baseSubByCode[ts.code].orEmpty()
            val matchBi = if (tList.size == 1 && bList.size == 1 && !bSubMatched[bList[0]]) {
                bList[0]
            } else {
                bList.firstOrNull { !bSubMatched[it] && baseSubs[it].name == ts.name }
            }
            if (matchBi != null) {
                bSubMatched[matchBi] = true
                tSubMatched[ti] = true
                val bs = baseSubs[matchBi]
                val sDup = tList.size > 1 || (ts.name.isNotEmpty() && (targetSubByName[ts.name]?.size ?: 0) > 1)
                if (bs.name == ts.name) {
                    overlappingSubs++
                    uncSub++
                    subDiffs.add(
                        StudioSubFlagDiff(
                            key = uniqueDiffKey(subIdentityKey(parentKey, ts.code, ts.name), ti, sDup),
                            parentKey = parentKey,
                            parentCode = target.code,
                            parentName = target.name,
                            category = target.category,
                            code = ts.code,
                            name = ts.name,
                            status = DiffStatus.UNCHANGED,
                            isDuplicate = sDup,
                            isCodeNumeric = isNumericCode(ts.code)
                        )
                    )
                } else {
                    updSub++
                    subDiffs.add(
                        StudioSubFlagDiff(
                            key = uniqueDiffKey(subIdentityKey(parentKey, ts.code, ts.name), ti, sDup),
                            parentKey = parentKey,
                            parentCode = target.code,
                            parentName = target.name,
                            category = target.category,
                            code = ts.code,
                            name = ts.name,
                            previousName = bs.name,
                            status = DiffStatus.UPDATED,
                            isDuplicate = sDup,
                            isCodeNumeric = isNumericCode(ts.code)
                        )
                    )
                }
            }
        }

        // Sub-flag unique exact name with changed code -> CODE_CHANGED
        for (ti in targetSubs.indices) {
            if (tSubMatched[ti]) continue
            val ts = targetSubs[ti]
            if (ts.name.isEmpty()) continue
            val tList = targetSubByName[ts.name].orEmpty()
            val bList = baseSubByName[ts.name].orEmpty()
            if (tList.size == 1 && bList.size == 1 && !bSubMatched[bList[0]]) {
                val bi = bList[0]
                bSubMatched[bi] = true
                tSubMatched[ti] = true
                val bs = baseSubs[bi]
                overlappingSubs++
                updSub++
                subDiffs.add(
                    StudioSubFlagDiff(
                        key = subIdentityKey(parentKey, ts.code, ts.name),
                        parentKey = parentKey,
                        parentCode = target.code,
                        parentName = target.name,
                        category = target.category,
                        code = ts.code,
                        name = ts.name,
                        previousCode = bs.code,
                        status = DiffStatus.CODE_CHANGED,
                        isCodeNumeric = isNumericCode(ts.code)
                    )
                )
            }
        }

        for (ti in targetSubs.indices) {
            if (tSubMatched[ti]) continue
            val ts = targetSubs[ti]
            val sDup = (targetSubByCode[ts.code]?.size ?: 0) > 1
            newSub++
            subDiffs.add(
                StudioSubFlagDiff(
                    key = uniqueDiffKey(subIdentityKey(parentKey, ts.code, ts.name), ti, sDup),
                    parentKey = parentKey,
                    parentCode = target.code,
                    parentName = target.name,
                    category = target.category,
                    code = ts.code,
                    name = ts.name,
                    status = DiffStatus.NEW,
                    isDuplicate = sDup,
                    isConflicting = sDup,
                    isCodeNumeric = isNumericCode(ts.code)
                )
            )
        }

        for (bi in baseSubs.indices) {
            if (bSubMatched[bi]) continue
            val bs = baseSubs[bi]
            remSub++
            subDiffs.add(
                StudioSubFlagDiff(
                    key = uniqueDiffKey("rem:${subIdentityKey(parentKey, bs.code, bs.name)}", bi, (baseSubByCode[bs.code]?.size ?: 0) > 1),
                    parentKey = parentKey,
                    parentCode = target.code,
                    parentName = target.name,
                    category = target.category,
                    code = bs.code,
                    name = bs.name,
                    status = DiffStatus.REMOVED,
                    isCodeNumeric = isNumericCode(bs.code)
                )
            )
        }

        // Duplicate sub-flag code/name conflict check inside target parent
        for ((sCode, list) in targetSubByCode) {
            if (list.size > 1 && sCode.isNotEmpty()) {
                val first = targetSubs[list[0]]
                emitConflict(
                    StudioConflictItem(
                        id = "dup_subcode_${target.code}_$sCode",
                        type = StudioConflictType.DUPLICATE_SUBFLAG_CODE,
                        severity = IssueSeverity.WARNING,
                        universalCode = target.code,
                        universalName = target.name,
                        subCode = sCode,
                        subName = first.name,
                        category = target.category,
                        baselineDetail = "${baseSubByCode[sCode]?.size ?: 0} occurrence(s)",
                        targetDetail = "${list.size} duplicate entries for sub-code $sCode",
                        isAutoSkippableDuplicate = true
                    )
                )
            }
        }
        for ((sName, list) in targetSubByName) {
            if (list.size > 1) {
                val first = targetSubs[list[0]]
                emitConflict(
                    StudioConflictItem(
                        id = "dup_subname_${target.code}_${sName.hashCode()}",
                        type = StudioConflictType.DUPLICATE_SUBFLAG_NAME,
                        severity = IssueSeverity.INFO,
                        universalCode = target.code,
                        universalName = target.name,
                        subCode = first.code,
                        subName = sName,
                        category = target.category,
                        baselineDetail = "${baseSubByName[sName]?.size ?: 0} occurrence(s)",
                        targetDetail = "${list.size} entries share sub-flag name '$sName'",
                        isAutoSkippableDuplicate = true
                    )
                )
            }
        }

        val nameChanged = base.name != target.name
        val categoryChanged = base.category != target.category
        var ambiguous = false
        val notes = ArrayList<String>()

        if (nameChanged && !codeChanged && baseSubs.size >= 2 && targetSubs.size >= 2 && overlappingSubs == 0) {
            ambiguous = true
            notes.add("Same code ${target.code} changed name from '${base.name}' with 0 overlapping sub-flags")
            emitConflict(
                StudioConflictItem(
                    id = "ambig_code_${target.code}",
                    type = StudioConflictType.AMBIGUOUS_CODE_REASSIGNMENT,
                    severity = IssueSeverity.WARNING,
                    universalCode = target.code,
                    universalName = target.name,
                    category = target.category,
                    baselineDetail = "${base.code}: ${base.name} (${baseSubs.size} subs)",
                    targetDetail = "${target.code}: ${target.name} (${targetSubs.size} subs)"
                )
            )
        }
        if (categoryChanged) {
            notes.add("Category shifted: ${base.category} → ${target.category}")
            emitConflict(
                StudioConflictItem(
                    id = "cat_shift_${target.code}",
                    type = StudioConflictType.CONFLICTING_CATEGORY,
                    severity = IssueSeverity.INFO,
                    universalCode = target.code,
                    universalName = target.name,
                    category = target.category,
                    baselineDetail = base.category,
                    targetDetail = target.category
                )
            )
        }

        val status = when {
            codeChanged -> DiffStatus.CODE_CHANGED
            nameChanged || newSub > 0 || remSub > 0 || updSub > 0 -> DiffStatus.UPDATED
            else -> DiffStatus.UNCHANGED
        }

        return StudioUniversalDiff(
            key = parentKey,
            ordinal = ordinal,
            code = target.code,
            name = target.name,
            previousCode = if (codeChanged) base.code else null,
            previousName = if (nameChanged) base.name else null,
            category = target.category,
            previousCategory = if (categoryChanged) base.category else null,
            status = status,
            subFlags = subDiffs,
            newSubCount = newSub,
            removedSubCount = remSub,
            updatedSubCount = updSub,
            unchangedSubCount = uncSub,
            isDuplicateCode = isDupCode,
            isDuplicateName = isDupName,
            isConflicting = ambiguous || isDupCode || isDupName,
            hasEmptyParams = targetSubs.isEmpty(),
            isCodeNumeric = isNumericCode(target.code),
            nameChanged = nameChanged,
            codeChanged = codeChanged,
            categoryChanged = categoryChanged,
            conflictNote = notes.joinToString(" • ").ifEmpty { null }
        )
    }

    private fun buildSingleSideSubDiffs(
        parentKey: String,
        flag: UniversalFlag,
        status: DiffStatus,
        emitConflict: (StudioConflictItem) -> Unit
    ): List<StudioSubFlagDiff> {
        val subs = flag.subFlags
        if (subs.isEmpty()) return emptyList()
        val codeCounts = HashMap<String, Int>(subs.size * 2)
        for (s in subs) {
            codeCounts[s.code] = (codeCounts[s.code] ?: 0) + 1
        }
        val emittedDup = HashSet<String>()
        val result = ArrayList<StudioSubFlagDiff>(subs.size)
        for (i in subs.indices) {
            val s = subs[i]
            val isDup = s.code.isNotEmpty() && (codeCounts[s.code] ?: 0) > 1
            if (isDup && status == DiffStatus.NEW && emittedDup.add(s.code)) {
                emitConflict(
                    StudioConflictItem(
                        id = "dup_new_sub_${flag.code}_${s.code}",
                        type = StudioConflictType.DUPLICATE_SUBFLAG_CODE,
                        severity = IssueSeverity.WARNING,
                        universalCode = flag.code,
                        universalName = flag.name,
                        subCode = s.code,
                        subName = s.name,
                        category = flag.category,
                        baselineDetail = "Not present",
                        targetDetail = "${codeCounts[s.code]} duplicate entries for sub-code ${s.code}",
                        isAutoSkippableDuplicate = true
                    )
                )
            }
            result.add(
                StudioSubFlagDiff(
                    key = uniqueDiffKey(
                        if (status == DiffStatus.REMOVED) "rem:${subIdentityKey(parentKey, s.code, s.name)}"
                        else subIdentityKey(parentKey, s.code, s.name),
                        i,
                        isDup
                    ),
                    parentKey = parentKey,
                    parentCode = flag.code,
                    parentName = flag.name,
                    category = flag.category,
                    code = s.code,
                    name = s.name,
                    status = status,
                    isDuplicate = isDup,
                    isConflicting = isDup,
                    isCodeNumeric = isNumericCode(s.code)
                )
            )
        }
        return result
    }

    // -------------------------------------------------------------------------
    // Fast Indexed Filtering & Search (Category 10 & 11)
    // -------------------------------------------------------------------------

    fun normalizeSearchText(text: String): String {
        if (text.isEmpty()) return ""
        val sb = StringBuilder(text.length)
        var lastSpace = true
        for (ch in text) {
            val c = ch.lowercaseChar()
            if (c == '_' || c == '-' || c == '.' || c == '/' || c.isWhitespace()) {
                if (!lastSpace) {
                    sb.append(' ')
                    lastSpace = true
                }
            } else {
                sb.append(c)
                lastSpace = false
            }
        }
        return if (sb.isNotEmpty() && sb[sb.length - 1] == ' ') {
            sb.substring(0, sb.length - 1)
        } else {
            sb.toString()
        }
    }

    fun tokenizeQuery(rawQuery: String): List<String> {
        val norm = normalizeSearchText(rawQuery)
        if (norm.isEmpty()) return emptyList()
        return norm.split(' ').filter { it.isNotEmpty() }
    }

    private fun tokenMatchesCategoryOrText(token: String, normName: String, code: String, normCat: String, prevCode: String?, prevName: String?): Boolean {
        if (code.contains(token) || normName.contains(token) || normCat.contains(token)) return true
        if (prevCode != null && prevCode.contains(token)) return true
        if (prevName != null && normalizeSearchText(prevName).contains(token)) return true
        // Alias "reels" to both canonical Instagram categories ("Reels App" and "Clips")
        if (token == "reels" && (normCat == "reels app" || normCat == "clips")) return true
        return false
    }

    fun matchesCategorySelection(category: String, selectedCategories: Set<String>): Boolean {
        if (selectedCategories.isEmpty()) return true
        return category in selectedCategories
    }

    fun filterUniversalDiffs(
        result: StudioComparisonResult,
        filter: StudioSearchFilterState,
        selectedUniversalKeys: Set<String>,
        matchReport: StudioBackupMatchReport?,
        checkCancelled: () -> Unit = {}
    ): List<StudioUniversalDiff> {
        val diffs = result.universalDiffs
        val normNames = result.normalizedUniversalNames
        val normCats = result.normalizedCategories
        val tokens = tokenizeQuery(filter.query)
        val hasStatusFilter = filter.statusFilters.isNotEmpty() && filter.statusFilters.size < DiffStatus.entries.size
        val missingCodes = matchReport?.missingNewUniversalCodes
        val missingSubPairs = matchReport?.missingNewSubPairs
        val existingBackupCodes = matchReport?.existingBackupUniversalCodes

        val out = ArrayList<StudioUniversalDiff>(minOf(diffs.size, 256))
        for (i in diffs.indices) {
            if ((i and 2047) == 0) checkCancelled()
            val d = diffs[i]
            if (hasStatusFilter && d.status !in filter.statusFilters) continue
            if (filter.duplicatesOnly && !d.isDuplicate) continue
            if (filter.conflictsOnly && !d.isConflicting) continue
            if (!matchesCategorySelection(d.category, filter.selectedCategories)) continue
            when (filter.selectionFilter) {
                SelectionFilterMode.SELECTED_ONLY -> if (d.key !in selectedUniversalKeys) continue
                SelectionFilterMode.UNSELECTED_ONLY -> if (d.key in selectedUniversalKeys) continue
                SelectionFilterMode.ALL -> Unit
            }
            if (filter.missingFromBackupOnly && matchReport != null) {
                val isMissingUniversal = d.status == DiffStatus.NEW && (missingCodes?.contains(d.code) == true || existingBackupCodes?.contains(d.code) != true)
                val hasMissingNewSub = d.newSubCount > 0 && d.subFlags.any { sf ->
                    sf.status == DiffStatus.NEW && missingSubPairs?.contains(codePairKey(d.code, sf.code)) == true
                }
                if (!isMissingUniversal && !hasMissingNewSub) continue
            }
            if (tokens.isNotEmpty()) {
                val nName = normNames[i]
                val nCat = normCats[i]
                var allMatched = true
                for (tok in tokens) {
                    val parentHit = tokenMatchesCategoryOrText(tok, nName, d.code, nCat, d.previousCode, d.previousName)
                    if (!parentHit) {
                        val subHit = d.subFlags.any { sf ->
                            sf.code.contains(tok) || normalizeSearchText(sf.name).contains(tok)
                        }
                        if (!subHit) {
                            allMatched = false
                            break
                        }
                    }
                }
                if (!allMatched) continue
            }
            out.add(d)
        }
        return out
    }

    fun filterSubFlagDiffs(
        result: StudioComparisonResult,
        filter: StudioSearchFilterState,
        selectedSubKeys: Set<String>,
        matchReport: StudioBackupMatchReport?,
        checkCancelled: () -> Unit = {}
    ): List<StudioSubFlagDiff> {
        val diffs = result.universalDiffs
        val normNames = result.normalizedUniversalNames
        val normCats = result.normalizedCategories
        val tokens = tokenizeQuery(filter.query)
        val hasStatusFilter = filter.statusFilters.isNotEmpty() && filter.statusFilters.size < DiffStatus.entries.size
        val existingSubPairs = matchReport?.existingBackupSubPairs

        val out = ArrayList<StudioSubFlagDiff>(256)
        for (i in diffs.indices) {
            if ((i and 1023) == 0) checkCancelled()
            val d = diffs[i]
            if (!matchesCategorySelection(d.category, filter.selectedCategories)) continue
            // Quick skip if user only wants NEW sub-flags and parent has none
            if (hasStatusFilter && filter.statusFilters.size == 1) {
                val only = filter.statusFilters.first()
                if (only == DiffStatus.NEW && d.newSubCount == 0) continue
                if (only == DiffStatus.REMOVED && d.removedSubCount == 0) continue
            }
            val nParent = normNames[i]
            val nCat = normCats[i]
            for (sf in d.subFlags) {
                if (hasStatusFilter && sf.status !in filter.statusFilters) continue
                if (filter.duplicatesOnly && !sf.isDuplicate) continue
                if (filter.conflictsOnly && !sf.isConflicting && !sf.isOrphaned) continue
                when (filter.selectionFilter) {
                    SelectionFilterMode.SELECTED_ONLY -> if (sf.key !in selectedSubKeys) continue
                    SelectionFilterMode.UNSELECTED_ONLY -> if (sf.key in selectedSubKeys) continue
                    SelectionFilterMode.ALL -> Unit
                }
                if (filter.missingFromBackupOnly && existingSubPairs != null) {
                    if (sf.status == DiffStatus.REMOVED) continue
                    if (codePairKey(sf.parentCode, sf.code) in existingSubPairs) continue
                }
                if (tokens.isNotEmpty()) {
                    val nSub = normalizeSearchText(sf.name)
                    var allMatch = true
                    for (tok in tokens) {
                        val hit = sf.code.contains(tok) ||
                            nSub.contains(tok) ||
                            tokenMatchesCategoryOrText(tok, nParent, sf.parentCode, nCat, sf.previousCode, sf.previousName)
                        if (!hit) {
                            allMatch = false
                            break
                        }
                    }
                    if (!allMatch) continue
                }
                out.add(sf)
            }
        }
        return out
    }

    fun selectUniversalKeysByCodeRange(
        diffs: List<StudioUniversalDiff>,
        startCode: Long,
        endCode: Long,
        onlySelectableTargetEntries: Boolean = true
    ): Set<String> {
        val lo = minOf(startCode, endCode)
        val hi = maxOf(startCode, endCode)
        val out = LinkedHashSet<String>()
        for (d in diffs) {
            if (onlySelectableTargetEntries && d.status == DiffStatus.REMOVED) continue
            val n = d.numericCodeOrNull ?: continue
            if (n in lo..hi) out.add(d.key)
        }
        return out
    }

    fun filterCategoryList(categoryStats: List<StudioCategoryDiffStat>, query: String): List<StudioCategoryDiffStat> {
        val norm = normalizeSearchText(query)
        if (norm.isEmpty()) return categoryStats
        return categoryStats.filter { stat ->
            val catNorm = normalizeSearchText(stat.category)
            catNorm.contains(norm) || (norm.contains("reel") && (catNorm == "reels app" || catNorm == "clips"))
        }
    }

    fun buildSearchSuggestions(
        result: StudioComparisonResult?,
        query: String,
        limit: Int = 8
    ): List<String> {
        if (result == null) return emptyList()
        val norm = normalizeSearchText(query)
        if (norm.length < 2) return emptyList()
        val seen = LinkedHashSet<String>(limit)
        if ("reels".startsWith(norm) || norm == "reels") {
            seen.add("reels")
        }
        for (stat in result.categoryStats) {
            if (seen.size >= limit) break
            if (normalizeSearchText(stat.category).contains(norm)) {
                seen.add(stat.category)
            }
        }
        val diffs = result.universalDiffs
        val normNames = result.normalizedUniversalNames
        for (i in diffs.indices) {
            if (seen.size >= limit) break
            val d = diffs[i]
            if (d.code.startsWith(norm)) {
                seen.add(d.code)
            } else if (normNames[i].contains(norm)) {
                seen.add(d.name)
            }
        }
        return seen.toList()
    }

    // -------------------------------------------------------------------------
    // Reports (TXT & JSON) — Category 13
    // -------------------------------------------------------------------------

    fun formatReportText(
        kind: StudioReportKind,
        comparison: StudioComparisonResult?,
        matchReport: StudioBackupMatchReport?,
        resolutions: Map<String, StudioConflictResolutionAction>,
        exportValidation: StudioExportValidationReport?,
        selectedUniversalKeys: Set<String>,
        selectedSubKeys: Set<String>
    ): String {
        val sb = StringBuilder(4096)
        val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        sb.appendLine("MetaTools v3.01.22 — ${kind.label}")
        sb.appendLine("Generated: $ts")
        sb.appendLine("=".repeat(56))

        val s = comparison?.summary
        when (kind) {
            StudioReportKind.COMPARISON_COMPACT -> {
                if (s == null) return sb.appendLine("No comparison available.").toString()
                sb.appendLine("Baseline: ${s.baselineName} (${s.baselineUniversalCount} flags / ${s.baselineSubFlagCount} subs)")
                sb.appendLine("Target:   ${s.targetName} (${s.targetUniversalCount} flags / ${s.targetSubFlagCount} subs)")
                sb.appendLine("New: +${s.newUniversalCount} universal, +${s.newSubFlagCount} sub-flags")
                sb.appendLine("Updated: ${s.updatedUniversalCount} universal (${s.updatedSubFlagCount} renamed subs)")
                sb.appendLine("Code Changed: ${s.codeChangedUniversalCount} universal (${s.codeChangedSubFlagCount} subs)")
                sb.appendLine("Removed: -${s.removedUniversalCount} universal, -${s.removedSubFlagCount} sub-flags")
                sb.appendLine("Unchanged: ${s.unchangedUniversalCount} universal")
                sb.appendLine("Duplicates: ${s.duplicateUniversalCount} universal, ${s.duplicateSubFlagCount} sub-flags")
                sb.appendLine("Conflicts: ${s.conflictCount} | Confidence: ${s.confidencePercent}% (${s.validationStatusLabel})")
                sb.appendLine("Duration: ${s.durationMs} ms")
            }
            StudioReportKind.COMPARISON_DETAILED -> {
                sb.append(formatReportText(StudioReportKind.COMPARISON_COMPACT, comparison, matchReport, resolutions, exportValidation, selectedUniversalKeys, selectedSubKeys))
                if (comparison != null) {
                    sb.appendLine()
                    sb.appendLine("-- Newly Added Universal Flags (${s?.newUniversalCount ?: 0}) --")
                    var count = 0
                    for (d in comparison.universalDiffs) {
                        if (d.status != DiffStatus.NEW) continue
                        sb.appendLine("[NEW] ${d.code}: ${d.name} (${d.category}, ${d.totalSubCount} subs)")
                        if (++count >= 500) {
                            sb.appendLine("... truncated remaining entries ...")
                            break
                        }
                    }
                    sb.appendLine()
                    sb.appendLine("-- Updated & Code-Changed Universal Flags --")
                    count = 0
                    for (d in comparison.universalDiffs) {
                        if (d.status != DiffStatus.UPDATED && d.status != DiffStatus.CODE_CHANGED) continue
                        sb.appendLine("[${d.status.name}] ${d.code}: ${d.name} (+${d.newSubCount} / -${d.removedSubCount} / ~${d.updatedSubCount} subs)")
                        if (++count >= 500) {
                            sb.appendLine("... truncated remaining entries ...")
                            break
                        }
                    }
                    sb.appendLine()
                    sb.appendLine("-- Removed Universal Flags (${s?.removedUniversalCount ?: 0}) --")
                    count = 0
                    for (d in comparison.universalDiffs) {
                        if (d.status != DiffStatus.REMOVED) continue
                        sb.appendLine("[REMOVED] ${d.code}: ${d.name} (${d.category})")
                        if (++count >= 500) {
                            sb.appendLine("... truncated remaining entries ...")
                            break
                        }
                    }
                }
            }
            StudioReportKind.BACKUP_ANALYSIS -> {
                val st = matchReport?.stats ?: return sb.appendLine("No backup analyzed yet.").toString()
                sb.appendLine("Total backup entries: ${st.totalBackupEntries}")
                sb.appendLine("Universal flags in backup: ${st.backupUniversalCount}")
                sb.appendLine("Sub-flags in backup: ${st.backupSubFlagCount}")
                sb.appendLine("Present in active mapping: ${st.presentInActiveMappingCount}")
                sb.appendLine("Present only in new mapping: ${st.presentOnlyInNewMappingCount}")
                sb.appendLine("Unmapped backup flags: ${st.unmappedBackupUniversalCount}")
                sb.appendLine("Unknown backup sub-codes: ${st.unknownBackupSubCodeCount}")
                sb.appendLine("New mapping universal flags missing from backup: ${st.newlyAvailableUniversalMissingCount}")
                sb.appendLine("New mapping sub-flags missing from backup: ${st.newlyAvailableSubMissingCount}")
                sb.appendLine("Boolean enabled: ${st.enabledBooleanCount} | disabled: ${st.disabledBooleanCount} | non-Boolean: ${st.nonBooleanSubCount}")
                sb.appendLine("Partially configured parents: ${st.partialParentCount}")
                sb.appendLine("Duplicates: ${st.duplicateBackupEntryCount} | Conflicting values: ${st.conflictingBackupValueCount} | Empty arrays: ${st.emptyParameterListCount}")
                sb.appendLine(String.format(Locale.US, "Active mapping coverage: %.1f%%", st.activeMappingCoveragePercent))
                sb.appendLine(String.format(Locale.US, "New mapping coverage: %.1f%%", st.newMappingCoveragePercent))
                sb.appendLine(String.format(Locale.US, "Backup mapped ratio: %.1f%%", st.backupMappingCoveragePercent))
                sb.appendLine("Status: ${st.statusLabel}")
            }
            StudioReportKind.CONFLICT_RESOLUTION -> {
                val all = buildList {
                    comparison?.conflicts?.let { addAll(it) }
                    matchReport?.backupConflicts?.let { addAll(it) }
                }
                sb.appendLine("Total recorded conflicts: ${all.size}")
                sb.appendLine("Resolved: ${resolutions.values.count { it != StudioConflictResolutionAction.UNRESOLVED }}")
                sb.appendLine()
                for (c in all.take(1000)) {
                    val action = resolutions[c.id] ?: StudioConflictResolutionAction.UNRESOLVED
                    sb.appendLine("[${c.severity.name}] ${c.type.label} | ${c.universalCode} ${c.universalName} -> ${action.label}")
                    sb.appendLine("  Baseline: ${c.baselineDetail} | Target: ${c.targetDetail}")
                    if (c.backupDetail != null) sb.appendLine("  Backup: ${c.backupDetail}")
                }
            }
            StudioReportKind.VALIDATION -> {
                if (exportValidation == null) return sb.appendLine("No backup validation report yet.").toString()
                sb.appendLine("Integrity Status: ${exportValidation.integrityStatusLabel}")
                sb.appendLine("Can Export: ${exportValidation.canExport}")
                sb.appendLine("Critical: ${exportValidation.criticalCount} | Warnings: ${exportValidation.warningCount}")
                sb.appendLine("Entries: ${exportValidation.originalEntryCount} -> ${exportValidation.projectedEntryCount}")
                sb.appendLine("Sub-Flags: ${exportValidation.originalSubCount} -> ${exportValidation.projectedSubCount} (+${exportValidation.addedSubCount} / ~${exportValidation.modifiedSubCount} / skip ${exportValidation.skippedSubCount})")
                sb.appendLine("_qe_overrides_ preserved: ${exportValidation.qeOverridesPreserved}")
                sb.appendLine("Original metadata preserved: ${exportValidation.originalMetadataPreserved}")
                sb.appendLine("Estimated size: ${MetaToolsSharedUtils.formatBytes(exportValidation.estimatedBytes)}")
                sb.appendLine()
                for (issue in exportValidation.issues) {
                    sb.appendLine("[${issue.severity.name}] ${issue.code}: ${issue.message}")
                }
            }
            StudioReportKind.SELECTED_FLAGS -> {
                sb.appendLine("Selected Universal Flags: ${selectedUniversalKeys.size}")
                sb.appendLine("Selected Sub-Flags: ${selectedSubKeys.size}")
                sb.appendLine()
                if (comparison != null) {
                    for (key in selectedUniversalKeys.take(1000)) {
                        val d = comparison.universalByKey[key] ?: continue
                        sb.appendLine("${d.code}: ${d.name} [${d.status.label}] (${d.category})")
                    }
                }
            }
            StudioReportKind.CATEGORY_WISE -> {
                val cats = comparison?.categoryStats.orEmpty()
                sb.appendLine("Categories with entries: ${cats.size}")
                sb.appendLine()
                for (c in cats) {
                    sb.appendLine("${c.category}: base=${c.baselineUniversalCount}, newTotal=${c.targetUniversalCount}, +${c.newUniversalCount}U / +${c.newSubFlagCount}S / ~${c.updatedUniversalCount}U / -${c.removedUniversalCount}U / conflicts=${c.conflictCount}")
                }
            }
        }
        return sb.toString()
    }

    fun formatReportJson(
        kind: StudioReportKind,
        comparison: StudioComparisonResult?,
        matchReport: StudioBackupMatchReport?,
        resolutions: Map<String, StudioConflictResolutionAction>,
        exportValidation: StudioExportValidationReport?,
        selectedUniversalKeys: Set<String>,
        selectedSubKeys: Set<String>
    ): String {
        val buf = Buffer()
        val w = JsonWriter.of(buf).apply {
            indent = "  "
            serializeNulls = true
        }
        w.beginObject()
        w.name("app_version").value("3.01.22")
        w.name("report_kind").value(kind.name)
        w.name("generated_at_epoch_ms").value(System.currentTimeMillis())

        comparison?.summary?.let { s ->
            w.name("comparison_summary").beginObject()
            w.name("baseline_name").value(s.baselineName)
            w.name("target_name").value(s.targetName)
            w.name("baseline_universal_count").value(s.baselineUniversalCount)
            w.name("baseline_sub_flag_count").value(s.baselineSubFlagCount)
            w.name("target_universal_count").value(s.targetUniversalCount)
            w.name("target_sub_flag_count").value(s.targetSubFlagCount)
            w.name("new_universal_count").value(s.newUniversalCount)
            w.name("new_sub_flag_count").value(s.newSubFlagCount)
            w.name("removed_universal_count").value(s.removedUniversalCount)
            w.name("removed_sub_flag_count").value(s.removedSubFlagCount)
            w.name("updated_universal_count").value(s.updatedUniversalCount)
            w.name("code_changed_universal_count").value(s.codeChangedUniversalCount)
            w.name("unchanged_universal_count").value(s.unchangedUniversalCount)
            w.name("duplicate_universal_count").value(s.duplicateUniversalCount)
            w.name("duplicate_sub_flag_count").value(s.duplicateSubFlagCount)
            w.name("conflict_count").value(s.conflictCount)
            w.name("confidence_percent").value(s.confidencePercent)
            w.name("duration_ms").value(s.durationMs)
            w.endObject()
        }

        when (kind) {
            StudioReportKind.CATEGORY_WISE -> {
                w.name("categories").beginArray()
                for (c in comparison?.categoryStats.orEmpty()) {
                    w.beginObject()
                    w.name("category").value(c.category)
                    w.name("baseline_universal").value(c.baselineUniversalCount)
                    w.name("target_universal").value(c.targetUniversalCount)
                    w.name("new_universal").value(c.newUniversalCount)
                    w.name("removed_universal").value(c.removedUniversalCount)
                    w.name("updated_universal").value(c.updatedUniversalCount)
                    w.name("code_changed").value(c.codeChangedCount)
                    w.name("new_sub_flags").value(c.newSubFlagCount)
                    w.name("removed_sub_flags").value(c.removedSubFlagCount)
                    w.name("conflicts").value(c.conflictCount)
                    w.endObject()
                }
                w.endArray()
            }
            StudioReportKind.BACKUP_ANALYSIS -> {
                matchReport?.stats?.let { st ->
                    w.name("backup_analysis").beginObject()
                    w.name("total_entries").value(st.totalBackupEntries)
                    w.name("universal_flags").value(st.backupUniversalCount)
                    w.name("sub_flags").value(st.backupSubFlagCount)
                    w.name("in_active_mapping").value(st.presentInActiveMappingCount)
                    w.name("only_in_new_mapping").value(st.presentOnlyInNewMappingCount)
                    w.name("unmapped_universal").value(st.unmappedBackupUniversalCount)
                    w.name("missing_new_universal").value(st.newlyAvailableUniversalMissingCount)
                    w.name("missing_new_sub_flags").value(st.newlyAvailableSubMissingCount)
                    w.name("enabled_boolean").value(st.enabledBooleanCount)
                    w.name("disabled_boolean").value(st.disabledBooleanCount)
                    w.name("non_boolean").value(st.nonBooleanSubCount)
                    w.name("active_coverage_percent").value(st.activeMappingCoveragePercent.toDouble())
                    w.name("new_coverage_percent").value(st.newMappingCoveragePercent.toDouble())
                    w.endObject()
                }
            }
            StudioReportKind.CONFLICT_RESOLUTION -> {
                val all = buildList {
                    comparison?.conflicts?.let { addAll(it) }
                    matchReport?.backupConflicts?.let { addAll(it) }
                }
                w.name("conflicts").beginArray()
                for (c in all.take(1000)) {
                    w.beginObject()
                    w.name("id").value(c.id)
                    w.name("type").value(c.type.name)
                    w.name("severity").value(c.severity.name)
                    w.name("universal_code").value(c.universalCode)
                    w.name("universal_name").value(c.universalName)
                    w.name("resolution").value((resolutions[c.id] ?: StudioConflictResolutionAction.UNRESOLVED).name)
                    w.name("baseline").value(c.baselineDetail)
                    w.name("target").value(c.targetDetail)
                    w.endObject()
                }
                w.endArray()
            }
            StudioReportKind.VALIDATION -> {
                exportValidation?.let { ev ->
                    w.name("validation").beginObject()
                    w.name("can_export").value(ev.canExport)
                    w.name("status").value(ev.integrityStatusLabel)
                    w.name("critical_count").value(ev.criticalCount)
                    w.name("warning_count").value(ev.warningCount)
                    w.name("original_entries").value(ev.originalEntryCount)
                    w.name("projected_entries").value(ev.projectedEntryCount)
                    w.name("qe_overrides_preserved").value(ev.qeOverridesPreserved)
                    w.name("metadata_preserved").value(ev.originalMetadataPreserved)
                    w.name("estimated_bytes").value(ev.estimatedBytes)
                    w.name("issues").beginArray()
                    for (issue in ev.issues) {
                        w.beginObject()
                        w.name("severity").value(issue.severity.name)
                        w.name("code").value(issue.code)
                        w.name("message").value(issue.message)
                        w.endObject()
                    }
                    w.endArray()
                    w.endObject()
                }
            }
            StudioReportKind.SELECTED_FLAGS -> {
                w.name("selected_universal_count").value(selectedUniversalKeys.size)
                w.name("selected_sub_count").value(selectedSubKeys.size)
                w.name("selected_universal").beginArray()
                if (comparison != null) {
                    for (key in selectedUniversalKeys.take(1000)) {
                        val d = comparison.universalByKey[key] ?: continue
                        w.beginObject()
                        w.name("code").value(d.code)
                        w.name("name").value(d.name)
                        w.name("status").value(d.status.name)
                        w.name("category").value(d.category)
                        w.endObject()
                    }
                }
                w.endArray()
            }
            StudioReportKind.COMPARISON_DETAILED -> {
                w.name("changed_entries").beginArray()
                var count = 0
                for (d in comparison?.universalDiffs.orEmpty()) {
                    if (d.status == DiffStatus.UNCHANGED) continue
                    w.beginObject()
                    w.name("code").value(d.code)
                    w.name("name").value(d.name)
                    w.name("status").value(d.status.name)
                    w.name("category").value(d.category)
                    w.name("new_sub_count").value(d.newSubCount)
                    w.name("removed_sub_count").value(d.removedSubCount)
                    w.endObject()
                    if (++count >= 1500) break
                }
                w.endArray()
            }
            StudioReportKind.COMPARISON_COMPACT -> Unit
        }

        w.endObject()
        w.flush()
        return buf.readUtf8()
    }

    // -------------------------------------------------------------------------
    // Internal Streaming Parse Helpers
    // -------------------------------------------------------------------------

    private fun parseJsonMappingArray(
        reader: JsonReader,
        acc: ParseAccumulator,
        expectedBytes: Long,
        counting: CountingOkioSource,
        checkCancelled: () -> Unit,
        onProgress: (Float, String) -> Unit
    ) {
        reader.beginArray()
        var idx = 0
        while (reader.hasNext()) {
            if ((idx and 511) == 0) {
                checkCancelled()
                val p = if (expectedBytes > 0L) (counting.bytesReadCount.toFloat() / expectedBytes).coerceIn(0f, 0.95f) else 0.5f
                onProgress(p, "Streaming mapping entry #$idx…")
            }
            when (reader.peek()) {
                JsonReader.Token.STRING -> acc.parseColonLine(reader.nextString(), idx)
                JsonReader.Token.BEGIN_OBJECT -> {
                    acc.formatKind = MappingFormatKind.WRAPPED_OBJECT_ARRAY
                    parseStructuredFlagObject(reader, acc, idx)
                }
                else -> {
                    val raw = StreamingJsonIo.readCurrentValueAsRawJson(reader)
                    acc.recordInvalid(raw, "Unsupported array element at index $idx")
                }
            }
            idx++
        }
        reader.endArray()
    }

    private fun parseJsonMappingObject(
        reader: JsonReader,
        acc: ParseAccumulator,
        expectedBytes: Long,
        counting: CountingOkioSource,
        checkCancelled: () -> Unit,
        onProgress: (Float, String) -> Unit
    ) {
        reader.beginObject()
        var idx = 0
        var sawWrappedArray = false
        while (reader.hasNext()) {
            if ((idx and 511) == 0) {
                checkCancelled()
                val p = if (expectedBytes > 0L) (counting.bytesReadCount.toFloat() / expectedBytes).coerceIn(0f, 0.95f) else 0.5f
                onProgress(p, "Streaming mapping keys ($idx)…")
            }
            val key = reader.nextName()
            val keyLower = key.lowercase(Locale.ROOT)
            val token = reader.peek()
            when {
                keyLower in VERSION_META_KEYS && (token == JsonReader.Token.STRING || token == JsonReader.Token.NUMBER) -> {
                    val v = reader.nextString().trim()
                    if (v.isNotEmpty() && acc.detectedVersion == null) acc.detectedVersion = v
                }
                keyLower in WRAPPER_ARRAY_KEYS && token == JsonReader.Token.BEGIN_ARRAY -> {
                    sawWrappedArray = true
                    acc.formatKind = MappingFormatKind.WRAPPED_OBJECT_ARRAY
                    parseJsonMappingArray(reader, acc, expectedBytes, counting, checkCancelled, onProgress)
                }
                !sawWrappedArray && token == JsonReader.Token.BEGIN_ARRAY -> {
                    acc.formatKind = MappingFormatKind.KEY_ARRAY_OBJECT
                    parseKeyToSubArrayEntry(key, reader, acc, idx)
                }
                keyLower == "metadata" && token == JsonReader.Token.BEGIN_OBJECT -> {
                    reader.beginObject()
                    while (reader.hasNext()) {
                        val mk = reader.nextName().lowercase(Locale.ROOT)
                        val mt = reader.peek()
                        if (mk in VERSION_META_KEYS && (mt == JsonReader.Token.STRING || mt == JsonReader.Token.NUMBER)) {
                            val v = reader.nextString().trim()
                            if (v.isNotEmpty() && acc.detectedVersion == null) acc.detectedVersion = v
                        } else {
                            reader.skipValue()
                        }
                    }
                    reader.endObject()
                }
                else -> reader.skipValue()
            }
            idx++
        }
        reader.endObject()
    }

    private fun parseKeyToSubArrayEntry(key: String, reader: JsonReader, acc: ParseAccumulator, idx: Int) {
        val trimmedKey = key.trim()
        val colon = trimmedKey.indexOf(':')
        val uCode: String
        val uName: String
        if (colon >= 0) {
            uCode = trimmedKey.substring(0, colon).trim()
            uName = trimmedKey.substring(colon + 1).trim()
        } else {
            uCode = trimmedKey
            uName = ""
        }
        val subs = ArrayList<SubFlag>()
        val category = if (uName.isNotEmpty()) MetaConfigParser.detectCategory(uName) else "Other"
        reader.beginArray()
        while (reader.hasNext()) {
            if (reader.peek() == JsonReader.Token.STRING) {
                val item = reader.nextString().trim()
                val scColon = item.indexOf(':')
                if (scColon >= 0) {
                    val sCode = item.substring(0, scColon).trim()
                    val sName = item.substring(scColon + 1).trim()
                    if (sCode.isNotEmpty() || sName.isNotEmpty()) {
                        subs.add(SubFlag(sCode, sName, uCode, uName, category))
                    }
                } else if (item.isNotEmpty()) {
                    subs.add(SubFlag(item, "", uCode, uName, category))
                }
            } else {
                reader.skipValue()
            }
        }
        reader.endArray()
        if (uCode.isEmpty() || uName.isEmpty()) {
            if (subs.isNotEmpty()) {
                acc.recordOrphan("$trimmedKey (${subs.size} sub-entries missing parent identity)")
            } else {
                acc.recordInvalid(trimmedKey, "Missing universal code or name at key #$idx")
            }
            return
        }
        acc.addUniversalFlag(
            UniversalFlag(
                code = uCode,
                name = uName,
                subFlags = subs,
                category = category,
                originalEntry = "$uCode:$uName"
            )
        )
    }

    private fun parseStructuredFlagObject(reader: JsonReader, acc: ParseAccumulator, idx: Int) {
        var code = ""
        var name = ""
        var explicitCategory: String? = null
        val rawSubs = ArrayList<Pair<String, String>>()
        reader.beginObject()
        while (reader.hasNext()) {
            val k = reader.nextName().lowercase(Locale.ROOT)
            when (k) {
                "code", "id", "universal_code", "flag_code" -> {
                    if (reader.peek() == JsonReader.Token.STRING || reader.peek() == JsonReader.Token.NUMBER) {
                        code = reader.nextString().trim()
                    } else reader.skipValue()
                }
                "name", "universal_name", "flag_name" -> {
                    if (reader.peek() == JsonReader.Token.STRING) {
                        name = reader.nextString().trim()
                    } else reader.skipValue()
                }
                "category" -> {
                    if (reader.peek() == JsonReader.Token.STRING) {
                        explicitCategory = reader.nextString().trim().ifEmpty { null }
                    } else reader.skipValue()
                }
                "subflags", "sub_flags", "params", "parameters", "subs" -> {
                    if (reader.peek() == JsonReader.Token.BEGIN_ARRAY) {
                        reader.beginArray()
                        while (reader.hasNext()) {
                            when (reader.peek()) {
                                JsonReader.Token.STRING -> {
                                    val s = reader.nextString().trim()
                                    val c = s.indexOf(':')
                                    if (c >= 0) rawSubs.add(s.substring(0, c).trim() to s.substring(c + 1).trim())
                                    else if (s.isNotEmpty()) rawSubs.add(s to "")
                                }
                                JsonReader.Token.BEGIN_OBJECT -> {
                                    var sc = ""; var sn = ""
                                    reader.beginObject()
                                    while (reader.hasNext()) {
                                        val sk = reader.nextName().lowercase(Locale.ROOT)
                                        if ((sk == "code" || sk == "id" || sk == "sub_code") &&
                                            (reader.peek() == JsonReader.Token.STRING || reader.peek() == JsonReader.Token.NUMBER)
                                        ) {
                                            sc = reader.nextString().trim()
                                        } else if ((sk == "name" || sk == "sub_name") && reader.peek() == JsonReader.Token.STRING) {
                                            sn = reader.nextString().trim()
                                        } else reader.skipValue()
                                    }
                                    reader.endObject()
                                    if (sc.isNotEmpty() || sn.isNotEmpty()) rawSubs.add(sc to sn)
                                }
                                else -> reader.skipValue()
                            }
                        }
                        reader.endArray()
                    } else reader.skipValue()
                }
                else -> reader.skipValue()
            }
        }
        reader.endObject()
        if (code.isEmpty() || name.isEmpty()) {
            if (rawSubs.isNotEmpty()) acc.recordOrphan("Object #$idx missing parent code/name (${rawSubs.size} subs)")
            else acc.recordInvalid("Object #$idx", "Object entry missing required code or name")
            return
        }
        val cat = explicitCategory ?: MetaConfigParser.detectCategory(name)
        val subs = rawSubs.map { (sc, sn) -> SubFlag(sc, sn, code, name, cat) }
        acc.addUniversalFlag(UniversalFlag(code, name, subs, cat, "$code:$name"))
    }

    private fun parseNewlineDelimitedText(
        stream: InputStream,
        acc: ParseAccumulator,
        expectedBytes: Long,
        counting: CountingOkioSource,
        checkCancelled: () -> Unit,
        onProgress: (Float, String) -> Unit
    ) {
        val br = BufferedReader(InputStreamReader(stream, Charsets.UTF_8), 32768)
        var lineIdx = 0
        while (true) {
            if ((lineIdx and 511) == 0) {
                checkCancelled()
                val p = if (expectedBytes > 0L) (counting.bytesReadCount.toFloat() / expectedBytes).coerceIn(0f, 0.95f) else 0.5f
                onProgress(p, "Reading line #$lineIdx…")
            }
            val line = br.readLine() ?: break
            val trimmed = line.trim().trimEnd(',').trim('"')
            if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("//")) continue
            acc.parseColonLine(trimmed, lineIdx)
            lineIdx++
        }
    }

    private class ParseAccumulator(val displayName: String) {
        var formatKind: MappingFormatKind = MappingFormatKind.COLON_STRING_ARRAY
        var detectedVersion: String? = extractVersionFromFileName(displayName)
        val flags = ArrayList<UniversalFlag>(1024)
        val issues = ArrayList<MappingIssueItem>(32)
        val duplicateUniversalCodes = HashSet<String>()
        val duplicateUniversalNames = HashSet<String>()
        val duplicateSubKeys = HashSet<String>()
        val orphanedSubEntries = ArrayList<String>()
        val emptyParamUniversalCodes = HashSet<String>()
        val invalidRawSamples = ArrayList<String>()

        private val seenCodes = HashSet<String>(2048)
        private val seenNames = HashSet<String>(2048)

        var totalRawEntries = 0
        var totalSubFlags = 0
        var invalidEntryCount = 0
        var nonNumericCodeCount = 0

        fun parseColonLine(raw: String, index: Int) {
            totalRawEntries++
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) {
                recordInvalid("(empty)", "Empty entry at index $index", countAsRaw = false)
                return
            }
            val parts = trimmed.split(':')
            if (parts.size < 2) {
                recordInvalid(trimmed, "Missing ':' delimiter at index $index", countAsRaw = false)
                return
            }
            val uCode = parts[0].trim()
            val uName = parts[1].trim()
            if (uCode.isEmpty() || uName.isEmpty()) {
                if (parts.size >= 4) {
                    recordOrphan(trimmed, countAsRaw = false)
                } else {
                    recordInvalid(trimmed, "Missing universal code or name at index $index", countAsRaw = false)
                }
                return
            }
            val parsed = MetaConfigParser.parseEntry(trimmed)
            if (parsed == null) {
                recordInvalid(trimmed, "Could not parse mapping entry at index $index", countAsRaw = false)
                return
            }
            addUniversalFlag(parsed, countAsRaw = false)
        }

        fun addUniversalFlag(flag: UniversalFlag, countAsRaw: Boolean = true) {
            if (countAsRaw) totalRawEntries++
            if (!isNumericCode(flag.code)) nonNumericCodeCount++
            if (!seenCodes.add(flag.code)) duplicateUniversalCodes.add(flag.code)
            if (!seenNames.add(flag.name)) duplicateUniversalNames.add(flag.name)
            if (flag.subFlags.isEmpty()) emptyParamUniversalCodes.add(flag.code)
            val seenSubCodes = HashSet<String>(flag.subFlags.size * 2)
            for (sf in flag.subFlags) {
                totalSubFlags++
                if (!isNumericCode(sf.code)) nonNumericCodeCount++
                if (sf.code.isNotEmpty() && !seenSubCodes.add(sf.code)) {
                    duplicateSubKeys.add(codePairKey(flag.code, sf.code))
                }
            }
            flags.add(flag)
        }

        fun recordOrphan(raw: String, countAsRaw: Boolean = true) {
            if (countAsRaw) totalRawEntries++
            if (orphanedSubEntries.size < MAX_INVALID_SAMPLES * 4) {
                orphanedSubEntries.add(raw)
            }
            addIssue(IssueSeverity.WARNING, "ORPHAN_SUBFLAG", "Orphaned sub-flag missing parent definition: ${raw.take(80)}")
        }

        fun recordInvalid(sample: String, message: String, countAsRaw: Boolean = true) {
            if (countAsRaw) totalRawEntries++
            invalidEntryCount++
            if (invalidRawSamples.size < MAX_INVALID_SAMPLES) {
                invalidRawSamples.add(sample.take(160))
            }
            addIssue(IssueSeverity.WARNING, "INVALID_ENTRY", message)
        }

        fun addIssue(severity: IssueSeverity, code: String, message: String) {
            if (issues.size < MAX_ISSUES_STORED) {
                issues.add(MappingIssueItem(severity, code, message))
            }
        }

        fun toBundle(
            originKind: MappingOriginKind,
            byteSize: Long,
            sha256: String,
            parseDurationMs: Long,
            sourceFileNames: List<String> = listOf(displayName)
        ): ParsedMappingBundle {
            val isValid = flags.isNotEmpty()
            val errorSummary = if (!isValid) {
                "No valid universal mapping entries were found ($invalidEntryCount invalid)."
            } else null
            val confidence = computeConfidence(
                validUniversals = flags.size,
                invalidCount = invalidEntryCount,
                orphanCount = orphanedSubEntries.size,
                dupCodeCount = duplicateUniversalCodes.size,
                nonNumericCount = nonNumericCodeCount
            )
            val statusLabel = when {
                !isValid -> "Invalid Mapping"
                duplicateUniversalCodes.isNotEmpty() || orphanedSubEntries.isNotEmpty() -> "Valid with warnings"
                invalidEntryCount > 0 -> "Valid (partial skips)"
                else -> "Validated"
            }
            val report = MappingValidationReport(
                isValid = isValid,
                formatKind = formatKind,
                totalRawEntries = totalRawEntries,
                validUniversalCount = flags.size,
                totalSubFlagCount = totalSubFlags,
                invalidEntryCount = invalidEntryCount,
                emptyParameterCount = emptyParamUniversalCodes.size,
                duplicateUniversalCodeCount = duplicateUniversalCodes.size,
                duplicateUniversalNameCount = duplicateUniversalNames.size,
                duplicateSubFlagCount = duplicateSubKeys.size,
                orphanedSubFlagCount = orphanedSubEntries.size,
                nonNumericCodeCount = nonNumericCodeCount,
                parentChildValid = orphanedSubEntries.isEmpty(),
                detectedVersion = detectedVersion,
                errorSummary = errorSummary,
                issues = issues,
                confidencePercent = confidence,
                statusLabel = statusLabel
            )
            return ParsedMappingBundle(
                id = "map_${sha256.take(16)}",
                displayName = displayName,
                originKind = originKind,
                formatKind = formatKind,
                byteSize = byteSize,
                sha256 = sha256,
                importedAt = System.currentTimeMillis(),
                detectedVersion = detectedVersion,
                flags = flags,
                validation = report,
                duplicateUniversalCodes = duplicateUniversalCodes,
                duplicateUniversalNames = duplicateUniversalNames,
                duplicateSubKeys = duplicateSubKeys,
                orphanedSubEntries = orphanedSubEntries,
                emptyParamUniversalCodes = emptyParamUniversalCodes,
                invalidRawSamples = invalidRawSamples,
                parseDurationMs = parseDurationMs,
                sourceFileNames = sourceFileNames
            )
        }
    }

    private fun buildErrorBundle(
        displayName: String,
        originKind: MappingOriginKind,
        formatKind: MappingFormatKind,
        byteSize: Long,
        sha256: String,
        summary: String,
        line: Int? = null,
        column: Int? = null,
        startNs: Long,
        partialIssues: List<MappingIssueItem> = emptyList()
    ): ParsedMappingBundle {
        val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(0L)
        val issues = (listOf(MappingIssueItem(IssueSeverity.CRITICAL, "PARSE_ERROR", summary)) + partialIssues)
            .take(MAX_ISSUES_STORED)
        return ParsedMappingBundle(
            id = "err_${UUID.randomUUID().toString().take(8)}",
            displayName = displayName,
            originKind = originKind,
            formatKind = formatKind,
            byteSize = byteSize,
            sha256 = sha256,
            importedAt = System.currentTimeMillis(),
            detectedVersion = extractVersionFromFileName(displayName),
            flags = emptyList(),
            validation = MappingValidationReport(
                isValid = false,
                formatKind = formatKind,
                totalRawEntries = 0,
                validUniversalCount = 0,
                totalSubFlagCount = 0,
                invalidEntryCount = 0,
                emptyParameterCount = 0,
                duplicateUniversalCodeCount = 0,
                duplicateUniversalNameCount = 0,
                duplicateSubFlagCount = 0,
                orphanedSubFlagCount = 0,
                nonNumericCodeCount = 0,
                parentChildValid = false,
                detectedVersion = extractVersionFromFileName(displayName),
                lineError = line,
                columnError = column,
                errorSummary = summary,
                issues = issues,
                confidencePercent = 0,
                statusLabel = "Parse Failed"
            ),
            duplicateUniversalCodes = emptySet(),
            duplicateUniversalNames = emptySet(),
            duplicateSubKeys = emptySet(),
            orphanedSubEntries = emptyList(),
            emptyParamUniversalCodes = emptySet(),
            invalidRawSamples = emptyList(),
            parseDurationMs = elapsedMs
        )
    }

    private fun peekFirstNonWhitespaceChar(source: okio.BufferedSource): Char? {
        var offset = 0L
        while (offset < 4096L) {
            if (!source.request(offset + 1L)) return null
            val b = source.buffer[offset].toInt() and 0xFF
            val ch = b.toChar()
            if (!ch.isWhitespace()) return ch
            offset++
        }
        return null
    }

    fun isUnsafeZipPath(entryName: String): Boolean {
        if (entryName.isEmpty()) return true
        if (entryName.startsWith("/") || entryName.startsWith("\\")) return true
        if (entryName.contains('\u0000')) return true
        if (entryName.length >= 2 && entryName[1] == ':') return true // Windows drive prefix
        val normalized = entryName.replace('\\', '/')
        return normalized.split('/').any { it == ".." }
    }

    fun extractVersionFromFileName(name: String): String? {
        return VERSION_REGEX.find(name)?.groupValues?.getOrNull(1)
    }

    fun isNumericCode(code: String): Boolean {
        if (code.isEmpty()) return false
        for (ch in code) {
            if (!ch.isDigit()) return false
        }
        return true
    }

    private fun uniqueDiffKey(baseKey: String, index: Int, hasDuplicate: Boolean): String {
        return if (hasDuplicate) "$baseKey\u0000#$index" else baseKey
    }

    private fun computeConfidence(
        validUniversals: Int,
        invalidCount: Int,
        orphanCount: Int,
        dupCodeCount: Int,
        nonNumericCount: Int
    ): Int {
        if (validUniversals <= 0) return 0
        val denom = (validUniversals + invalidCount + orphanCount).coerceAtLeast(1).toFloat()
        val invalidPenalty = (invalidCount / denom) * 45f
        val orphanPenalty = (orphanCount / denom) * 25f
        val dupPenalty = (dupCodeCount.toFloat() / validUniversals) * 25f
        val nonNumPenalty = minOf(10f, (nonNumericCount.toFloat() / validUniversals) * 5f)
        return (100f - invalidPenalty - orphanPenalty - dupPenalty - nonNumPenalty).toInt().coerceIn(5, 100)
    }

    private fun extractLineAndColumn(message: String?): Pair<Int?, Int?> {
        if (message.isNullOrBlank()) return null to null
        val lineMatch = Regex("""(?i)line\s+(\d+)""").find(message)
        val colMatch = Regex("""(?i)col(?:umn)?\s+(\d+)""").find(message)
        return lineMatch?.groupValues?.getOrNull(1)?.toIntOrNull() to
            colMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
    }

    private fun digestToHex(digest: MessageDigest): String {
        val bytes = digest.digest()
        val chars = CharArray(bytes.size * 2)
        val hex = "0123456789abcdef"
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            chars[i * 2] = hex[v ushr 4]
            chars[i * 2 + 1] = hex[v and 0x0F]
        }
        return String(chars)
    }
}
