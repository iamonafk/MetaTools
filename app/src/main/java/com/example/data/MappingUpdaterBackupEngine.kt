package com.example.data

import com.example.data.MappingUpdaterCompareEngine.codePairKey
import com.example.data.MappingUpdaterCompareEngine.normalizeSearchText
import com.example.data.MappingUpdaterCompareEngine.tokenizeQuery
import com.example.model.BackupKeyStyle
import com.example.model.BackupSubStyle
import com.example.model.DiffStatus
import com.example.model.IssueSeverity
import com.example.model.MappingIssueItem
import com.example.model.MappingOriginKind
import com.example.model.ParsedMappingBundle
import com.example.model.StudioBackupAnalysisStats
import com.example.model.StudioBackupCategoryStat
import com.example.model.StudioBackupDocument
import com.example.model.StudioBackupEntrySlot
import com.example.model.StudioBackupFormat
import com.example.model.StudioBackupMatchReport
import com.example.model.StudioBackupMetadata
import com.example.model.StudioBackupSubRecord
import com.example.model.StudioBackupValidationReport
import com.example.model.StudioComparisonResult
import com.example.model.StudioConflictItem
import com.example.model.StudioConflictResolutionAction
import com.example.model.StudioConflictType
import com.example.model.StudioExistingValueEdit
import com.example.model.StudioExportScope
import com.example.model.StudioExportValidationReport
import com.example.model.StudioExportVerificationResult
import com.example.model.StudioLiveCounts
import com.example.model.StudioMetadataOverride
import com.example.model.StudioParameterRow
import com.example.model.StudioPreviewFilter
import com.example.model.StudioPreviewFlagGroup
import com.example.model.StudioPreviewSubLine
import com.example.model.StudioStagedSubEntry
import com.example.model.StudioTemplateDocument
import com.example.model.StudioTypedValue
import com.example.model.StudioValueType
import com.example.model.StudioWorkingOverlay
import com.example.model.SubFlag
import com.example.model.UniversalFlag
import com.example.model.ValueFilterMode
import com.squareup.moshi.JsonDataException
import com.squareup.moshi.JsonEncodingException
import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter
import okio.Buffer
import okio.BufferedSink
import okio.buffer
import okio.source
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.math.BigInteger
import java.security.DigestInputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import kotlin.math.max

/**
 * Streaming parser, mapping matcher, strict typed value engine, immutable overlay mutator,
 * preview generator, pre-export validator, atomic streaming writer, and post-export verifier
 * for the Mapping Comparator & Backup Updater Studio.
 */
object MappingUpdaterBackupEngine {

    private const val MAX_ISSUES = 200
    private const val MAX_BACKUP_CONFLICTS = 1500
    private val INTEGER_REGEX = Regex("""^[+-]?\d+$""")
    private val DECIMAL_REGEX = Regex("""^[+-]?(?:\d+\.\d+|\.\d+|\d+\.)(?:[eE][+-]?\d+)?$|^[+-]?\d+[eE][+-]?\d+$""")

    data class StageOperationResult(
        val overlay: StudioWorkingOverlay,
        val addedCount: Int,
        val addedFromTemplateCount: Int,
        val unconfiguredCount: Int,
        val skippedExistingCount: Int,
        val skippedRemovedCount: Int,
        val newlyCreatedUniversalCount: Int
    )

    data class ToggleOperationResult(
        val overlay: StudioWorkingOverlay,
        val toggledCount: Int,
        val skippedNonBooleanCount: Int,
        val skippedUnconfiguredCount: Int
    )

    data class SyntheticBenchmarkDataset(
        val baseline: ParsedMappingBundle,
        val target: ParsedMappingBundle,
        val backupJson: String,
        val flagCount: Int,
        val subFlagCount: Int
    )

    // -------------------------------------------------------------------------
    // Streaming Backup & Template Parsing (Category 5)
    // -------------------------------------------------------------------------

    fun parseBackupText(
        rawText: String,
        fileName: String,
        internalCopyFileName: String? = null,
        uriString: String? = null,
        checkCancelled: () -> Unit = {},
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): StudioBackupDocument {
        val bytes = rawText.toByteArray(Charsets.UTF_8)
        val doc = parseBackupStream(
            inputStream = ByteArrayInputStream(bytes),
            fileName = fileName,
            expectedBytes = bytes.size.toLong(),
            internalCopyFileName = internalCopyFileName,
            uriString = uriString,
            checkCancelled = checkCancelled,
            onProgress = onProgress
        )
        // Enhance line/column error for malformed strings of bounded size
        if (!doc.validation.isValid && doc.validation.lineError == null && rawText.length <= 2_000_000) {
            val loc = MetaToolsSharedUtils.validateJsonWithLocation(rawText)
            if (!loc.isValid && (loc.line != null || loc.column != null)) {
                return StudioBackupDocument(
                    id = doc.id,
                    fileName = doc.fileName,
                    internalCopyFileName = doc.internalCopyFileName,
                    uriString = doc.uriString,
                    importedAt = doc.importedAt,
                    detectedFormat = doc.detectedFormat,
                    keyStyle = doc.keyStyle,
                    subStyle = doc.subStyle,
                    metadata = doc.metadata,
                    entriesInOrder = doc.entriesInOrder,
                    flagIndicesByUniversalCode = doc.flagIndicesByUniversalCode,
                    flagIndicesByNameLower = doc.flagIndicesByNameLower,
                    subRecordBySlotKey = doc.subRecordBySlotKey,
                    subSlotKeysByCodePair = doc.subSlotKeysByCodePair,
                    duplicateUniversalKeys = doc.duplicateUniversalKeys,
                    duplicateSubPairs = doc.duplicateSubPairs,
                    conflictingSubValuePairs = doc.conflictingSubValuePairs,
                    validation = doc.validation.copy(
                        lineError = loc.line,
                        columnError = loc.column,
                        errorSummary = loc.formattedMessage()
                    ),
                    parseDurationMs = doc.parseDurationMs
                )
            }
        }
        return doc
    }

    fun parseBackupStream(
        inputStream: InputStream,
        fileName: String,
        expectedBytes: Long = -1L,
        internalCopyFileName: String? = null,
        uriString: String? = null,
        checkCancelled: () -> Unit = {},
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): StudioBackupDocument {
        val startNs = System.nanoTime()
        val digest = MessageDigest.getInstance("SHA-256")
        val counting = CountingOkioSource(DigestInputStream(inputStream, digest).source())
        val buffered = counting.buffer()

        val rootOrder = ArrayList<String>(8)
        val rawRootFields = LinkedHashMap<String, String>()
        var manifestVersion: Int? = null
        var hasInfoObject = false
        var backupId: String? = null
        var releaseId: String? = null
        var infoName: String? = null
        var infoAuthor: String? = null
        var infoAuthorId: String? = null
        var infoVersion: String? = null
        var infoReleaseDate: String? = null
        var infoChangelog: String? = null
        val extraInfoRaw = LinkedHashMap<String, String>()

        var wrapperKey: String? = null
        val wrappedEntries = ArrayList<StudioBackupEntrySlot>()
        val flatEntries = ArrayList<StudioBackupEntrySlot>()
        val issues = ArrayList<MappingIssueItem>()

        fun addIssue(severity: IssueSeverity, code: String, message: String) {
            if (issues.size < MAX_ISSUES) issues.add(MappingIssueItem(severity, code, message))
        }

        val keyStyleVotes = IntArray(BackupKeyStyle.entries.size)
        val subStyleVotes = IntArray(BackupSubStyle.entries.size)
        val flatKeyVotes = IntArray(BackupKeyStyle.entries.size)
        val flatSubVotes = IntArray(BackupSubStyle.entries.size)

        try {
            // Skip UTF-8 BOM if present
            if (buffered.request(3) &&
                buffered.buffer[0] == 0xEF.toByte() &&
                buffered.buffer[1] == 0xBB.toByte() &&
                buffered.buffer[2] == 0xBF.toByte()
            ) {
                buffered.skip(3)
            }
            val reader = JsonReader.of(buffered)
            reader.isLenient = false
            if (reader.peek() != JsonReader.Token.BEGIN_OBJECT) {
                return buildInvalidBackupDoc(
                    fileName = fileName,
                    internalCopyFileName = internalCopyFileName,
                    uriString = uriString,
                    byteSize = max(counting.bytesReadCount, expectedBytes.coerceAtLeast(0L)),
                    sha256 = digestToHex(digest),
                    summary = "Backup root must be a JSON object (found ${reader.peek()}).",
                    startNs = startNs
                )
            }

            reader.beginObject()
            var rootIdx = 0
            while (reader.hasNext()) {
                if ((rootIdx and 511) == 0) {
                    checkCancelled()
                    val p = if (expectedBytes > 0L) (counting.bytesReadCount.toFloat() / expectedBytes).coerceIn(0f, 0.92f) else 0.4f
                    onProgress(p, "Reading backup entries…")
                }
                val key = reader.nextName()
                val token = reader.peek()

                when {
                    key == "manifest_version" && token == JsonReader.Token.NUMBER -> {
                        val raw = reader.nextString()
                        manifestVersion = raw.toIntOrNull()
                        rootOrder.add(key)
                        if (manifestVersion == null) {
                            rawRootFields[key] = raw
                        }
                    }
                    key == "info" && token == JsonReader.Token.BEGIN_OBJECT -> {
                        hasInfoObject = true
                        rootOrder.add(key)
                        reader.beginObject()
                        while (reader.hasNext()) {
                            val ik = reader.nextName()
                            val itok = reader.peek()
                            fun readNullableTextOrExtra() {
                                when (itok) {
                                    JsonReader.Token.STRING -> {
                                        val v = reader.nextString()
                                        when (ik) {
                                            "id" -> backupId = v
                                            "release_id" -> releaseId = v
                                            "name" -> infoName = v
                                            "author" -> infoAuthor = v
                                            "author_id" -> infoAuthorId = v
                                            "version" -> infoVersion = v
                                            "release_date" -> infoReleaseDate = v
                                            "changelog" -> infoChangelog = v
                                        }
                                    }
                                    JsonReader.Token.NUMBER -> {
                                        val v = reader.nextString()
                                        when (ik) {
                                            "id" -> backupId = v
                                            "release_id" -> releaseId = v
                                            "name" -> infoName = v
                                            "author" -> infoAuthor = v
                                            "author_id" -> infoAuthorId = v
                                            "version" -> infoVersion = v
                                            "release_date" -> infoReleaseDate = v
                                            "changelog" -> infoChangelog = v
                                        }
                                    }
                                    JsonReader.Token.NULL -> {
                                        reader.nextNull<Any?>()
                                        extraInfoRaw[ik] = "null"
                                    }
                                    else -> extraInfoRaw[ik] = StreamingJsonIo.readCurrentValueAsRawJson(reader)
                                }
                            }
                            when (ik) {
                                "id", "release_id", "name", "author", "author_id", "version", "release_date", "changelog" -> readNullableTextOrExtra()
                                else -> extraInfoRaw[ik] = StreamingJsonIo.readCurrentValueAsRawJson(reader)
                            }
                        }
                        reader.endObject()
                    }
                    (key == "backup" || key == "overrides") && token == JsonReader.Token.BEGIN_OBJECT && wrapperKey == null -> {
                        wrapperKey = key
                        rootOrder.add(key)
                        reader.beginObject()
                        var entryIdx = 0
                        while (reader.hasNext()) {
                            if ((entryIdx and 511) == 0) {
                                checkCancelled()
                                val p = if (expectedBytes > 0L) (counting.bytesReadCount.toFloat() / expectedBytes).coerceIn(0f, 0.92f) else 0.5f
                                onProgress(p, "Streaming backup flag #$entryIdx…")
                            }
                            val ek = reader.nextName()
                            wrappedEntries.add(readBackupSlot(ek, entryIdx, reader, keyStyleVotes, subStyleVotes))
                            entryIdx++
                        }
                        reader.endObject()
                    }
                    else -> {
                        // Could be flat JSON backup OR unknown root envelope property inside an iBackup
                        if (wrapperKey != null || hasInfoObject || manifestVersion != null) {
                            rootOrder.add(key)
                            rawRootFields[key] = StreamingJsonIo.readCurrentValueAsRawJson(reader)
                        } else {
                            // Keep slot parsed for flat backup mode; if wrapperKey shows up later we still retain order & raw json
                            val slot = readBackupSlot(key, flatEntries.size, reader, flatKeyVotes, flatSubVotes)
                            flatEntries.add(slot)
                            rootOrder.add(key)
                        }
                    }
                }
                rootIdx++
            }
            reader.endObject()

            val trailing = runCatching { reader.peek() }.getOrNull()
            if (trailing != null && trailing != JsonReader.Token.END_DOCUMENT) {
                throw JsonEncodingException("Unexpected trailing content near ${reader.path}")
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            val (line, col) = extractLineCol(e.message)
            val reason = when (e) {
                is JsonEncodingException -> "Malformed backup JSON: ${e.message ?: "syntax error"}"
                is JsonDataException -> "Invalid backup structure: ${e.message ?: "unexpected token"}"
                else -> e.message ?: "Failed to read backup file."
            }
            return buildInvalidBackupDoc(
                fileName = fileName,
                internalCopyFileName = internalCopyFileName,
                uriString = uriString,
                byteSize = max(counting.bytesReadCount, expectedBytes.coerceAtLeast(0L)),
                sha256 = digestToHex(digest),
                summary = reason,
                line = line,
                column = col,
                startNs = startNs
            )
        }

        // If a wrapped envelope appeared AFTER earlier root properties, convert those flatEntries into rawRootFields faithfully
        val isWrapped = wrapperKey != null
        if (isWrapped && flatEntries.isNotEmpty()) {
            for (slot in flatEntries) {
                rawRootFields[slot.rawKey] = serializeSlotValueToRawJson(slot)
            }
            flatEntries.clear()
        } else if (!isWrapped && rawRootFields.isNotEmpty()) {
            // Rare case: had manifest_version/info with flat flag keys sitting next to them
            for ((k, raw) in rawRootFields) {
                val r = JsonReader.of(Buffer().writeUtf8(raw)).apply { isLenient = true }
                flatEntries.add(readBackupSlot(k, flatEntries.size, r, flatKeyVotes, flatSubVotes))
            }
            rawRootFields.clear()
        }

        val entries = if (isWrapped) wrappedEntries else flatEntries
        val kVotes = if (isWrapped) keyStyleVotes else flatKeyVotes
        val sVotes = if (isWrapped) subStyleVotes else flatSubVotes

        val detectedFormat = when {
            wrapperKey == "backup" -> StudioBackupFormat.IBACKUP
            wrapperKey == "overrides" -> StudioBackupFormat.TEMPLATE_WRAPPED
            hasInfoObject && manifestVersion != null && fileName.endsWith(".ibackup", ignoreCase = true) -> StudioBackupFormat.IBACKUP
            else -> StudioBackupFormat.STANDARD_JSON
        }
        val keyStyle = pickWinningKeyStyle(kVotes)
        val subStyle = pickWinningSubStyle(sVotes)

        // Build indices and collect diagnostics
        val byCode = HashMap<String, MutableList<Int>>(entries.size * 2)
        val byNameLower = HashMap<String, MutableList<Int>>(entries.size)
        val bySlotKey = HashMap<String, Pair<Int, Int>>(entries.size * 2)
        val slotsByCodePair = HashMap<String, MutableList<String>>(entries.size * 2)
        val seenRawKeys = HashSet<String>(entries.size * 2)
        val dupUniversalKeys = LinkedHashSet<String>()
        val dupSubPairs = LinkedHashSet<String>()
        val conflictingSubPairs = LinkedHashSet<String>()
        val firstValueByPair = HashMap<String, String>(entries.size * 2)

        var universalCount = 0
        var subCount = 0
        var hasQe = false
        var unknownNonArrayCount = 0
        var emptyListCount = 0
        var nonStringItemCount = 0
        var malformedCount = 0

        for (i in entries.indices) {
            if ((i and 2047) == 0) checkCancelled()
            val slot = entries[i]
            if (!seenRawKeys.add(slot.rawKey)) {
                dupUniversalKeys.add(slot.rawKey)
            }
            if (slot.isQeOverrides) {
                hasQe = true
                continue
            }
            if (!slot.isFlagArray) {
                unknownNonArrayCount++
                continue
            }
            universalCount++
            byCode.getOrPut(slot.universalCode) { ArrayList(1) }.add(i)
            slot.embeddedUniversalName?.let { emb ->
                if (emb.isNotEmpty()) {
                    byNameLower.getOrPut(emb.lowercase(Locale.ROOT)) { ArrayList(1) }.add(i)
                }
            }
            if (slot.subRecords.isEmpty()) {
                emptyListCount++
            }
            for (si in slot.subRecords.indices) {
                val sr = slot.subRecords[si]
                subCount++
                bySlotKey[sr.slotKey] = i to si
                if (sr.isRawJsonElement) {
                    nonStringItemCount++
                    continue
                }
                if (sr.hasMalformedDelimiter) {
                    malformedCount++
                    addIssue(
                        IssueSeverity.WARNING,
                        "MALFORMED_SUB_ITEM",
                        "Preserved unparsed element '${sr.rawElement.take(60)}' in key '${slot.rawKey}'."
                    )
                    continue
                }
                val pair = codePairKey(slot.universalCode, sr.subCode)
                val list = slotsByCodePair.getOrPut(pair) { ArrayList(1) }
                list.add(sr.slotKey)
                val valSig = "${sr.originalValue.type.name}:${sr.originalValue.rawText}"
                val prev = firstValueByPair.putIfAbsent(pair, valSig)
                if (prev != null) {
                    dupSubPairs.add(pair)
                    if (prev != valSig) {
                        conflictingSubPairs.add(pair)
                    }
                }
            }
        }

        if (dupUniversalKeys.isNotEmpty()) {
            addIssue(
                IssueSeverity.WARNING,
                "DUP_BACKUP_KEYS",
                "${dupUniversalKeys.size} duplicate key(s) found in source backup; all preserved in order."
            )
        }
        if (conflictingSubPairs.isNotEmpty()) {
            addIssue(
                IssueSeverity.WARNING,
                "CONFLICT_BACKUP_VALUES",
                "${conflictingSubPairs.size} sub-flag pair(s) appear with conflicting values in source backup."
            )
        }

        val sha = digestToHex(digest)
        val byteSize = counting.bytesReadCount
        val metadata = StudioBackupMetadata(
            manifestVersion = manifestVersion,
            backupId = backupId,
            releaseId = releaseId,
            name = infoName,
            author = infoAuthor,
            authorId = infoAuthorId,
            version = infoVersion,
            releaseDate = infoReleaseDate,
            changelog = infoChangelog,
            extraInfoRawJson = extraInfoRaw,
            wrapperObjectKey = wrapperKey,
            hasInfoObject = hasInfoObject,
            rawRootEnvelopeOrder = rootOrder,
            rawRootEnvelopeFields = rawRootFields
        )
        val validation = StudioBackupValidationReport(
            isValid = true,
            detectedFormat = detectedFormat,
            byteSize = byteSize,
            sha256 = sha,
            totalEntryCount = entries.size,
            universalFlagCount = universalCount,
            subFlagCount = subCount,
            hasQeOverrides = hasQe,
            unknownKeyCount = unknownNonArrayCount,
            duplicateUniversalKeyCount = dupUniversalKeys.size,
            duplicateSubCodeCount = dupSubPairs.size,
            emptyParameterListCount = emptyListCount,
            nonStringArrayElementCount = nonStringItemCount,
            malformedEntryCount = malformedCount,
            issues = issues
        )
        val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(0L)
        onProgress(1f, "Loaded backup ($universalCount flags, $subCount sub-flags)")

        return StudioBackupDocument(
            id = "bkp_${sha.take(16)}",
            fileName = fileName,
            internalCopyFileName = internalCopyFileName,
            uriString = uriString,
            importedAt = System.currentTimeMillis(),
            detectedFormat = detectedFormat,
            keyStyle = keyStyle,
            subStyle = subStyle,
            metadata = metadata,
            entriesInOrder = entries,
            flagIndicesByUniversalCode = byCode,
            flagIndicesByNameLower = byNameLower,
            subRecordBySlotKey = bySlotKey,
            subSlotKeysByCodePair = slotsByCodePair,
            duplicateUniversalKeys = dupUniversalKeys.toList(),
            duplicateSubPairs = dupSubPairs.toList(),
            conflictingSubValuePairs = conflictingSubPairs.toList(),
            validation = validation,
            parseDurationMs = elapsedMs
        )
    }

    fun parseTemplateStream(inputStream: InputStream, fileName: String): StudioTemplateDocument? {
        val doc = parseBackupStream(inputStream, fileName)
        if (!doc.validation.isValid) return null
        val defaults = HashMap<String, StudioTypedValue>(doc.subRecordBySlotKey.size)
        for (slot in doc.entriesInOrder) {
            if (!slot.isFlagArray) continue
            for (sr in slot.subRecords) {
                if (sr.isRawJsonElement || sr.hasMalformedDelimiter || !sr.originalValue.isConfigured) continue
                val pair = codePairKey(slot.universalCode, sr.subCode)
                defaults.putIfAbsent(pair, sr.originalValue.copy(fromTemplate = true))
            }
        }
        return StudioTemplateDocument(
            fileName = fileName,
            format = doc.detectedFormat,
            keyStyle = doc.keyStyle,
            subStyle = doc.subStyle,
            metadata = doc.metadata,
            defaultValuesByCodePair = defaults,
            importedAt = System.currentTimeMillis()
        )
    }

    // -------------------------------------------------------------------------
    // Backup Analysis & Mapping Matching (Category 6)
    // -------------------------------------------------------------------------

    fun analyzeBackupAgainstMappings(
        backup: StudioBackupDocument,
        baseline: ParsedMappingBundle?,
        target: ParsedMappingBundle?,
        comparison: StudioComparisonResult?,
        checkCancelled: () -> Unit = {},
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): StudioBackupMatchReport {
        onProgress(0.1f, "Matching backup entries against mappings…")

        val baseCodeMap = HashMap<String, UniversalFlag>((baseline?.flags?.size ?: 0) * 2)
        baseline?.flags?.forEach { baseCodeMap.putIfAbsent(it.code, it) }

        val targetCodeMap = HashMap<String, UniversalFlag>((target?.flags?.size ?: 0) * 2)
        target?.flags?.forEach { targetCodeMap.putIfAbsent(it.code, it) }

        val presentInActive = HashSet<String>()
        val presentOnlyInNew = HashSet<String>()
        val unmappedCodes = HashSet<String>()
        val existingBackupCodes = HashSet<String>(backup.flagIndicesByUniversalCode.keys)
        val existingBackupSubPairs = HashSet<String>(backup.subSlotKeysByCodePair.keys)

        class CatAcc {
            var u = 0; var s = 0; var missU = 0; var missS = 0
            var en = 0; var dis = 0; var nonBool = 0
        }
        val catMap = HashMap<String, CatAcc>(48)

        var unknownSubCount = 0
        var enabledBool = 0
        var disabledBool = 0
        var boolCount = 0
        var nonBoolCount = 0
        var partialParents = 0

        for (i in backup.entriesInOrder.indices) {
            if ((i and 2047) == 0) checkCancelled()
            val slot = backup.entriesInOrder[i]
            if (!slot.isFlagArray) continue
            val uCode = slot.universalCode
            val inBase = baseCodeMap[uCode]
            val inTarget = targetCodeMap[uCode]
            when {
                inBase != null -> presentInActive.add(uCode)
                inTarget != null -> presentOnlyInNew.add(uCode)
                else -> unmappedCodes.add(uCode)
            }
            val resolvedFlag = inTarget ?: inBase
            val cat = resolvedFlag?.category
                ?: slot.embeddedUniversalName?.takeIf { it.isNotEmpty() }?.let { MetaConfigParser.detectCategory(it) }
                ?: "Other"
            val ca = catMap.getOrPut(cat) { CatAcc() }
            ca.u++

            val knownSubCodes = resolvedFlag?.subFlags?.mapTo(HashSet(resolvedFlag.subFlags.size * 2)) { it.code }
            var hasTrue = false
            var hasFalse = false
            for (sr in slot.subRecords) {
                ca.s++
                if (knownSubCodes != null && !sr.isRawJsonElement && !sr.hasMalformedDelimiter && sr.subCode !in knownSubCodes) {
                    unknownSubCount++
                }
                val v = sr.originalValue
                if (v.type == StudioValueType.BOOLEAN && v.boolValue != null) {
                    boolCount++
                    if (v.boolValue) {
                        enabledBool++
                        ca.en++
                        hasTrue = true
                    } else {
                        disabledBool++
                        ca.dis++
                        hasFalse = true
                    }
                } else {
                    nonBoolCount++
                    ca.nonBool++
                }
            }
            if ((hasTrue && hasFalse) || (resolvedFlag != null && resolvedFlag.subFlags.size > slot.subRecords.size && slot.subRecords.isNotEmpty())) {
                partialParents++
            }
        }

        val missingNewUniversals = LinkedHashSet<String>()
        val missingNewSubs = LinkedHashSet<String>()
        if (comparison != null) {
            for (d in comparison.universalDiffs) {
                if (d.status == DiffStatus.NEW && d.code !in existingBackupCodes) {
                    missingNewUniversals.add(d.code)
                    catMap.getOrPut(d.category) { CatAcc() }.missU++
                }
                if (d.status != DiffStatus.REMOVED && d.newSubCount > 0) {
                    for (sf in d.subFlags) {
                        if (sf.status == DiffStatus.NEW) {
                            val pair = codePairKey(d.code, sf.code)
                            if (pair !in existingBackupSubPairs) {
                                missingNewSubs.add(pair)
                                catMap.getOrPut(d.category) { CatAcc() }.missS++
                            }
                        }
                    }
                }
            }
        }

        val backupConflicts = ArrayList<StudioConflictItem>()
        for (dupKey in backup.duplicateUniversalKeys.take(MAX_BACKUP_CONFLICTS / 2)) {
            val (code, emb) = splitUniversalKey(dupKey)
            val resolved = targetCodeMap[code] ?: baseCodeMap[code]
            backupConflicts.add(
                StudioConflictItem(
                    id = "bkp_dup_key_$dupKey",
                    type = StudioConflictType.DUPLICATE_UNIVERSAL_CODE,
                    severity = IssueSeverity.WARNING,
                    universalCode = code,
                    universalName = resolved?.name ?: emb ?: dupKey,
                    category = resolved?.category ?: "Other",
                    baselineDetail = if (baseCodeMap.containsKey(code)) "Mapped" else "Unmapped",
                    targetDetail = if (targetCodeMap.containsKey(code)) "Mapped" else "Unmapped",
                    backupDetail = "Duplicate key '$dupKey' in imported backup",
                    isAutoSkippableDuplicate = true
                )
            )
        }
        for (pair in backup.conflictingSubValuePairs.take(MAX_BACKUP_CONFLICTS / 2)) {
            val parts = pair.split('\u0000')
            val uCode = parts.getOrElse(0) { "" }
            val sCode = parts.getOrElse(1) { "" }
            val resolved = targetCodeMap[uCode] ?: baseCodeMap[uCode]
            val subName = resolved?.subFlags?.firstOrNull { it.code == sCode }?.name
            val vals = backup.subSlotKeysByCodePair[pair].orEmpty()
                .mapNotNull { sk ->
                    backup.subRecordBySlotKey[sk]?.let { (ei, si) ->
                        backup.entriesInOrder[ei].subRecords[si].originalValue.displayLabel()
                    }
                }
                .distinct()
                .take(4)
                .joinToString(" vs ")
            backupConflicts.add(
                StudioConflictItem(
                    id = "bkp_conf_val_${uCode}_$sCode",
                    type = StudioConflictType.CONFLICTING_BACKUP_VALUE,
                    severity = IssueSeverity.WARNING,
                    universalCode = uCode,
                    universalName = resolved?.name ?: uCode,
                    subCode = sCode,
                    subName = subName,
                    category = resolved?.category ?: "Other",
                    baselineDetail = if (baseCodeMap.containsKey(uCode)) "Mapped" else "Unmapped",
                    targetDetail = if (targetCodeMap.containsKey(uCode)) "Mapped" else "Unmapped",
                    backupDetail = "Multiple values: $vals"
                )
            )
        }

        val activeMatchedInBase = if (baseCodeMap.isEmpty()) 0 else existingBackupCodes.count { it in baseCodeMap }
        val newMatchedInTarget = if (targetCodeMap.isEmpty()) 0 else existingBackupCodes.count { it in targetCodeMap }
        val totalUniqueBackupFlags = existingBackupCodes.size
        val mappedBackupFlags = presentInActive.size + presentOnlyInNew.size

        val activeCov = if (baseCodeMap.isEmpty()) 0f else (activeMatchedInBase * 100f / baseCodeMap.size).coerceIn(0f, 100f)
        val newCov = if (targetCodeMap.isEmpty()) 0f else (newMatchedInTarget * 100f / targetCodeMap.size).coerceIn(0f, 100f)
        val bkpCov = if (totalUniqueBackupFlags == 0) 0f else (mappedBackupFlags * 100f / totalUniqueBackupFlags).coerceIn(0f, 100f)

        val stats = StudioBackupAnalysisStats(
            totalBackupEntries = backup.entriesInOrder.size,
            backupUniversalCount = backup.validation.universalFlagCount,
            backupSubFlagCount = backup.validation.subFlagCount,
            presentInActiveMappingCount = presentInActive.size,
            presentOnlyInNewMappingCount = presentOnlyInNew.size,
            unmappedBackupUniversalCount = unmappedCodes.size,
            unknownBackupSubCodeCount = unknownSubCount,
            missingUniversalDefCount = unmappedCodes.size,
            newlyAvailableUniversalMissingCount = missingNewUniversals.size,
            newlyAvailableSubMissingCount = missingNewSubs.size,
            existingMatchedUniversalCount = mappedBackupFlags,
            duplicateBackupEntryCount = backup.duplicateUniversalKeys.size + backup.duplicateSubPairs.size,
            conflictingBackupValueCount = backup.conflictingSubValuePairs.size,
            emptyParameterListCount = backup.validation.emptyParameterListCount,
            enabledBooleanCount = enabledBool,
            disabledBooleanCount = disabledBool,
            partialParentCount = partialParents,
            booleanSubCount = boolCount,
            nonBooleanSubCount = nonBoolCount,
            activeMappingCoveragePercent = activeCov,
            newMappingCoveragePercent = newCov,
            backupMappingCoveragePercent = bkpCov,
            unmatchedEntryCount = unmappedCodes.size + unknownSubCount,
            statusLabel = when {
                !backup.validation.isValid -> "Invalid Backup"
                backup.conflictingSubValuePairs.isNotEmpty() -> "Analyzed (Value Conflicts)"
                unmappedCodes.isNotEmpty() -> "Analyzed (Unmapped Preserved)"
                else -> "Fully Analyzed"
            }
        )

        val catStats = catMap.entries
            .map { (c, a) -> StudioBackupCategoryStat(c, a.u, a.s, a.missU, a.missS, a.en, a.dis, a.nonBool) }
            .sortedByDescending { it.missingNewUniversalCount + it.missingNewSubFlagCount + it.universalCount }

        onProgress(1f, "Backup analysis complete")
        return StudioBackupMatchReport(
            stats = stats,
            presentInActiveCodes = presentInActive,
            presentOnlyInNewCodes = presentOnlyInNew,
            unmappedBackupCodes = unmappedCodes,
            existingBackupUniversalCodes = existingBackupCodes,
            existingBackupSubPairs = existingBackupSubPairs,
            missingNewUniversalCodes = missingNewUniversals,
            missingNewSubPairs = missingNewSubs,
            categoryStats = catStats,
            backupConflicts = backupConflicts,
            analyzedAt = System.currentTimeMillis()
        )
    }

    // -------------------------------------------------------------------------
    // Strict Typed Value Parsing, Validation & Formatting (Category 9)
    // -------------------------------------------------------------------------

    fun parseTypedValueToken(token: String): StudioTypedValue {
        if (token.isEmpty()) return StudioTypedValue.ofString("")
        val trimmed = token.trim()
        if (trimmed.isEmpty()) return StudioTypedValue.ofString("")
        return when {
            trimmed.equals("true", ignoreCase = true) -> StudioTypedValue.ofBoolean(true)
            trimmed.equals("false", ignoreCase = true) -> StudioTypedValue.ofBoolean(false)
            trimmed.equals("null", ignoreCase = true) -> StudioTypedValue.ofNull()
            INTEGER_REGEX.matches(trimmed) -> StudioTypedValue.ofInteger(trimmed)
            DECIMAL_REGEX.matches(trimmed) -> StudioTypedValue.ofDecimal(trimmed)
            else -> StudioTypedValue.ofString(token)
        }
    }

    fun validateTypedInput(type: StudioValueType, input: String): Pair<StudioTypedValue?, String?> {
        return when (type) {
            StudioValueType.UNCONFIGURED -> StudioTypedValue.UNCONFIGURED to null
            StudioValueType.BOOLEAN -> {
                when (input.trim().lowercase(Locale.ROOT)) {
                    "true" -> StudioTypedValue.ofBoolean(true) to null
                    "false" -> StudioTypedValue.ofBoolean(false) to null
                    else -> null to "Boolean value must be strictly 'true' or 'false'."
                }
            }
            StudioValueType.INTEGER -> {
                val t = input.trim()
                if (!INTEGER_REGEX.matches(t)) {
                    null to "Enter a whole integer (e.g. 0, 42, -10)."
                } else {
                    val ok = runCatching { BigInteger(t) }.isSuccess
                    if (ok) StudioTypedValue.ofInteger(t) to null
                    else null to "Invalid integer format."
                }
            }
            StudioValueType.DECIMAL -> {
                val t = input.trim()
                if (!DECIMAL_REGEX.matches(t)) {
                    null to "Enter a decimal number (e.g. 1.5, -0.25)."
                } else {
                    val d = t.toDoubleOrNull()
                    if (d != null && d.isFinite()) StudioTypedValue.ofDecimal(t) to null
                    else null to "Decimal number must be finite."
                }
            }
            StudioValueType.EMPTY_STRING -> StudioTypedValue.ofString("") to null
            StudioValueType.STRING -> StudioTypedValue.ofString(input) to null
            StudioValueType.NULL -> StudioTypedValue.ofNull() to null
            StudioValueType.RAW_JSON -> {
                val t = input.trim()
                if (t.isEmpty()) return null to "Raw JSON value cannot be empty."
                val ok = isValidRawJsonFragment(t)
                if (ok) StudioTypedValue(StudioValueType.RAW_JSON, t) to null
                else null to "Raw JSON value is not syntactically valid JSON."
            }
        }
    }

    fun isValidRawJsonFragment(raw: String): Boolean {
        return try {
            val reader = JsonReader.of(Buffer().writeUtf8(raw))
            reader.isLenient = false
            val out = Buffer()
            val writer = JsonWriter.of(out).apply { serializeNulls = true }
            StreamingJsonIo.copyJsonValue(reader, writer)
            reader.peek() == JsonReader.Token.END_DOCUMENT
        } catch (_: Exception) {
            false
        }
    }

    fun formatUniversalKey(code: String, name: String, style: BackupKeyStyle): String = when (style) {
        BackupKeyStyle.CODE_WITH_COLON -> "$code:"
        BackupKeyStyle.CODE_ONLY -> code
        BackupKeyStyle.CODE_AND_NAME -> if (name.isNotEmpty()) "$code:$name" else "$code:"
    }

    fun formatTypedValueText(value: StudioTypedValue): String = when (value.type) {
        StudioValueType.UNCONFIGURED -> ""
        StudioValueType.BOOLEAN -> if (value.boolValue == true) "true" else "false"
        StudioValueType.INTEGER -> value.rawText
        StudioValueType.DECIMAL -> value.rawText
        StudioValueType.STRING -> value.rawText
        StudioValueType.EMPTY_STRING -> ""
        StudioValueType.NULL -> "null"
        StudioValueType.RAW_JSON -> value.rawText
    }

    fun formatStagedSubItem(entry: StudioStagedSubEntry, style: BackupSubStyle): String {
        val valText = formatTypedValueText(entry.value)
        return when (style) {
            BackupSubStyle.CODE_DOUBLE_COLON_SPACE -> "${entry.subCode}: : $valText"
            BackupSubStyle.CODE_DOUBLE_COLON_TIGHT -> "${entry.subCode}: :$valText"
            BackupSubStyle.CODE_SINGLE_COLON -> "${entry.subCode}:$valText"
            BackupSubStyle.NAME_DOUBLE_COLON_SPACE ->
                if (entry.subName.isNotEmpty()) "${entry.subCode}:${entry.subName}: : $valText"
                else "${entry.subCode}: : $valText"
            BackupSubStyle.NAME_SINGLE_COLON_SPACE ->
                if (entry.subName.isNotEmpty()) "${entry.subCode}:${entry.subName}: $valText"
                else "${entry.subCode}: $valText"
        }
    }

    fun formatExistingSubRecord(record: StudioBackupSubRecord, overrideValue: StudioTypedValue?): String {
        if (overrideValue == null) return record.rawElement
        if (record.isRawJsonElement) return overrideValue.rawText
        return "${record.prefixBeforeValue}${formatTypedValueText(overrideValue)}"
    }

    // -------------------------------------------------------------------------
    // O(1)/O(k) Immutable Overlay Mutations (Categories 7, 8, 9, 12)
    // -------------------------------------------------------------------------

    /**
     * Stages selected universal flags and/or individual sub-flags onto [overlay].
     * Never duplicates or overwrites existing backup sub-flags.
     * Newly staged entries without an explicit template default start strictly as UNCONFIGURED.
     */
    fun stageSelectedFlags(
        backup: StudioBackupDocument,
        comparison: StudioComparisonResult,
        overlay: StudioWorkingOverlay,
        selectedUniversalKeys: Set<String>,
        selectedSubKeys: Set<String>,
        template: StudioTemplateDocument?,
        onlyNewSubFlagsWhenParentSelected: Boolean = false
    ): StageOperationResult {
        val newStaged = LinkedHashMap(overlay.stagedEntries)
        val newOrder = ArrayList(overlay.stagedOrder)
        val newSkipped = LinkedHashSet(overlay.skippedPairKeys)
        val touchedNewUniversals = HashSet<String>()

        var added = 0
        var fromTemplate = 0
        var unconfigured = 0
        var skippedExisting = 0
        var skippedRemoved = 0

        fun addCandidate(uCode: String, uName: String, sCode: String, sName: String, category: String, status: DiffStatus) {
            if (status == DiffStatus.REMOVED) {
                skippedRemoved++
                return
            }
            if (uCode.isEmpty() || sCode.isEmpty()) return
            val pair = codePairKey(uCode, sCode)
            if (backup.subSlotKeysByCodePair.containsKey(pair)) {
                skippedExisting++
                newSkipped.add(pair)
                return
            }
            if (newStaged.containsKey(pair)) {
                // Re-commit if user previously skipped it
                newSkipped.remove(pair)
                val existing = newStaged[pair]!!
                if (!existing.isCommittedToBackup) {
                    newStaged[pair] = existing.copy(isCommittedToBackup = true)
                    added++
                } else {
                    skippedExisting++
                }
                return
            }
            val tmplVal = template?.defaultValuesByCodePair?.get(pair)
            val initialVal = tmplVal ?: StudioTypedValue.UNCONFIGURED
            newStaged[pair] = StudioStagedSubEntry(
                universalCode = uCode,
                universalName = uName,
                subCode = sCode,
                subName = sName,
                category = category,
                value = initialVal,
                defaultValueSnapshot = initialVal,
                isCommittedToBackup = true
            )
            newOrder.add(pair)
            newSkipped.remove(pair)
            added++
            if (tmplVal != null) fromTemplate++ else unconfigured++
            if (!backup.flagIndicesByUniversalCode.containsKey(uCode)) {
                touchedNewUniversals.add(uCode)
            }
        }

        // First collect explicit sub-flags grouped by parentKey
        val selectedSubsByParent = HashMap<String, MutableList<String>>()
        if (selectedSubKeys.isNotEmpty()) {
            for (d in comparison.universalDiffs) {
                for (sf in d.subFlags) {
                    if (sf.key in selectedSubKeys) {
                        selectedSubsByParent.getOrPut(d.key) { ArrayList() }.add(sf.key)
                    }
                }
            }
        }

        // Process selected universal flags
        for (uKey in selectedUniversalKeys) {
            val d = comparison.universalByKey[uKey] ?: continue
            if (d.status == DiffStatus.REMOVED) {
                skippedRemoved++
                continue
            }
            val chosenSubSet = selectedSubsByParent[uKey]?.toSet()
            for (sf in d.subFlags) {
                val include = when {
                    sf.status == DiffStatus.REMOVED -> false
                    chosenSubSet != null && chosenSubSet.isNotEmpty() -> sf.key in chosenSubSet
                    onlyNewSubFlagsWhenParentSelected && d.status != DiffStatus.NEW -> sf.status == DiffStatus.NEW
                    else -> true
                }
                if (include) {
                    addCandidate(d.code, d.name, sf.code, sf.name, d.category, sf.status)
                }
            }
        }

        // Process individually selected sub-flags whose parent wasn't checked
        for ((pKey, subKeyList) in selectedSubsByParent) {
            if (pKey in selectedUniversalKeys) continue
            val d = comparison.universalByKey[pKey] ?: continue
            val subSet = subKeyList.toSet()
            for (sf in d.subFlags) {
                if (sf.key in subSet) {
                    addCandidate(d.code, d.name, sf.code, sf.name, d.category, sf.status)
                }
            }
        }

        return StageOperationResult(
            overlay = overlay.copy(
                stagedEntries = newStaged,
                stagedOrder = newOrder,
                skippedPairKeys = newSkipped
            ),
            addedCount = added,
            addedFromTemplateCount = fromTemplate,
            unconfiguredCount = unconfigured,
            skippedExistingCount = skippedExisting,
            skippedRemovedCount = skippedRemoved,
            newlyCreatedUniversalCount = touchedNewUniversals.size
        )
    }

    fun removeStagedEntry(overlay: StudioWorkingOverlay, pairKey: String): StudioWorkingOverlay {
        if (!overlay.stagedEntries.containsKey(pairKey)) return overlay
        val next = LinkedHashMap(overlay.stagedEntries).apply { remove(pairKey) }
        val nextOrder = overlay.stagedOrder.filterNot { it == pairKey }
        return overlay.copy(stagedEntries = next, stagedOrder = nextOrder)
    }

    fun removeStagedUniversal(overlay: StudioWorkingOverlay, universalCode: String): StudioWorkingOverlay {
        val next = LinkedHashMap<String, StudioStagedSubEntry>(overlay.stagedEntries.size)
        val removed = HashSet<String>()
        for ((k, v) in overlay.stagedEntries) {
            if (v.universalCode == universalCode) removed.add(k) else next[k] = v
        }
        if (removed.isEmpty()) return overlay
        return overlay.copy(
            stagedEntries = next,
            stagedOrder = overlay.stagedOrder.filterNot { it in removed }
        )
    }

    fun applyValueEditToExisting(
        backup: StudioBackupDocument,
        overlay: StudioWorkingOverlay,
        slotKey: String,
        subName: String,
        category: String,
        newValue: StudioTypedValue
    ): StudioWorkingOverlay {
        val loc = backup.subRecordBySlotKey[slotKey] ?: return overlay
        val slot = backup.entriesInOrder[loc.first]
        val rec = slot.subRecords[loc.second]
        val nextEdits = LinkedHashMap(overlay.existingEdits)
        if (newValue.type == rec.originalValue.type &&
            newValue.rawText == rec.originalValue.rawText &&
            newValue.boolValue == rec.originalValue.boolValue
        ) {
            nextEdits.remove(slotKey)
        } else {
            nextEdits[slotKey] = StudioExistingValueEdit(
                slotKey = slotKey,
                universalCode = slot.universalCode,
                subCode = rec.subCode,
                subName = subName,
                category = category,
                originalValue = rec.originalValue,
                updatedValue = newValue
            )
        }
        return overlay.copy(existingEdits = nextEdits)
    }

    fun applyValueEditToStaged(
        overlay: StudioWorkingOverlay,
        pairKey: String,
        newValue: StudioTypedValue
    ): StudioWorkingOverlay {
        val current = overlay.stagedEntries[pairKey] ?: return overlay
        val next = LinkedHashMap(overlay.stagedEntries)
        next[pairKey] = current.copy(value = newValue)
        return overlay.copy(stagedEntries = next)
    }

    /**
     * Toggles a single existing backup record ONLY if its current value is strictly Boolean.
     * Never coerces integers, decimals, strings, empty strings, nulls, or raw JSON to Boolean.
     */
    fun toggleExistingSubBoolean(
        backup: StudioBackupDocument,
        overlay: StudioWorkingOverlay,
        slotKey: String,
        subName: String,
        category: String,
        targetValue: Boolean? = null
    ): ToggleOperationResult {
        val loc = backup.subRecordBySlotKey[slotKey] ?: return ToggleOperationResult(overlay, 0, 0, 0)
        val rec = backup.entriesInOrder[loc.first].subRecords[loc.second]
        val current = overlay.existingEdits[slotKey]?.updatedValue ?: rec.originalValue
        if (!current.isBoolean) {
            return ToggleOperationResult(overlay, 0, 1, 0)
        }
        val nextBool = targetValue ?: !current.boolValue!!
        val updated = applyValueEditToExisting(backup, overlay, slotKey, subName, category, StudioTypedValue.ofBoolean(nextBool))
        return ToggleOperationResult(updated, 1, 0, 0)
    }

    /**
     * Toggles a staged new sub-flag ONLY if already configured as Boolean.
     * For explicit first-time setting on an UNCONFIGURED entry, call [applyValueEditToStaged].
     */
    fun toggleStagedSubBoolean(
        overlay: StudioWorkingOverlay,
        pairKey: String,
        targetValue: Boolean? = null
    ): ToggleOperationResult {
        val entry = overlay.stagedEntries[pairKey] ?: return ToggleOperationResult(overlay, 0, 0, 0)
        if (!entry.value.isConfigured) {
            return ToggleOperationResult(overlay, 0, 0, 1)
        }
        if (!entry.value.isBoolean) {
            return ToggleOperationResult(overlay, 0, 1, 0)
        }
        val nextBool = targetValue ?: !entry.value.boolValue!!
        return ToggleOperationResult(
            overlay = applyValueEditToStaged(overlay, pairKey, StudioTypedValue.ofBoolean(nextBool)),
            toggledCount = 1,
            skippedNonBooleanCount = 0,
            skippedUnconfiguredCount = 0
        )
    }

    /**
     * Sets Boolean state (or inverts if [targetValue] == null) across all matching rows.
     * Strictly skips non-Boolean rows and, when [includeUnconfiguredOnExplicitSet] is false, skips UNCONFIGURED rows.
     */
    fun bulkToggleRows(
        backup: StudioBackupDocument,
        overlay: StudioWorkingOverlay,
        rows: List<StudioParameterRow>,
        targetValue: Boolean?,
        includeUnconfiguredOnExplicitSet: Boolean = false
    ): ToggleOperationResult {
        var workingEdits: LinkedHashMap<String, StudioExistingValueEdit>? = null
        var workingStaged: LinkedHashMap<String, StudioStagedSubEntry>? = null
        var toggled = 0
        var skippedNonBool = 0
        var skippedUnconf = 0

        for (row in rows) {
            if (row.isSkipped || row.isRawJson) {
                skippedNonBool++
                continue
            }
            val cur = row.currentValue
            val nextBool: Boolean = when {
                cur.isBoolean -> targetValue ?: !cur.boolValue!!
                !cur.isConfigured -> {
                    if (includeUnconfiguredOnExplicitSet && targetValue != null && row.isStagedNew) {
                        targetValue
                    } else {
                        skippedUnconf++
                        continue
                    }
                }
                else -> {
                    skippedNonBool++
                    continue
                }
            }
            val nextTyped = StudioTypedValue.ofBoolean(nextBool)
            if (row.isStagedNew) {
                val map = workingStaged ?: LinkedHashMap(overlay.stagedEntries).also { workingStaged = it }
                val existing = map[row.pairKey] ?: continue
                map[row.pairKey] = existing.copy(value = nextTyped)
                toggled++
            } else if (row.slotKey != null) {
                val map = workingEdits ?: LinkedHashMap(overlay.existingEdits).also { workingEdits = it }
                val loc = backup.subRecordBySlotKey[row.slotKey] ?: continue
                val rec = backup.entriesInOrder[loc.first].subRecords[loc.second]
                if (rec.originalValue.isBoolean && rec.originalValue.boolValue == nextBool) {
                    map.remove(row.slotKey)
                } else {
                    map[row.slotKey] = StudioExistingValueEdit(
                        slotKey = row.slotKey,
                        universalCode = row.universalCode,
                        subCode = row.subCode,
                        subName = row.subName,
                        category = row.category,
                        originalValue = rec.originalValue,
                        updatedValue = nextTyped
                    )
                }
                toggled++
            }
        }
        val nextOverlay = overlay.copy(
            stagedEntries = workingStaged ?: overlay.stagedEntries,
            existingEdits = workingEdits ?: overlay.existingEdits
        )
        return ToggleOperationResult(nextOverlay, toggled, skippedNonBool, skippedUnconf)
    }

    fun bulkEditCompatibleValues(
        backup: StudioBackupDocument,
        overlay: StudioWorkingOverlay,
        rows: List<StudioParameterRow>,
        newValue: StudioTypedValue,
        applyToUnconfiguredStaged: Boolean = true
    ): Pair<StudioWorkingOverlay, Int> {
        var workingEdits: LinkedHashMap<String, StudioExistingValueEdit>? = null
        var workingStaged: LinkedHashMap<String, StudioStagedSubEntry>? = null
        var updated = 0

        fun isCompatible(cur: StudioValueType, target: StudioValueType, isStaged: Boolean): Boolean {
            if (cur == StudioValueType.UNCONFIGURED) return isStaged && applyToUnconfiguredStaged
            if (cur == target) return true
            if ((cur == StudioValueType.STRING || cur == StudioValueType.EMPTY_STRING) &&
                (target == StudioValueType.STRING || target == StudioValueType.EMPTY_STRING)
            ) return true
            return false
        }

        for (row in rows) {
            if (row.isSkipped || row.isRawJson) continue
            if (!isCompatible(row.currentValue.type, newValue.type, row.isStagedNew)) continue
            if (row.isStagedNew) {
                val map = workingStaged ?: LinkedHashMap(overlay.stagedEntries).also { workingStaged = it }
                val ex = map[row.pairKey] ?: continue
                map[row.pairKey] = ex.copy(value = newValue)
                updated++
            } else if (row.slotKey != null) {
                val map = workingEdits ?: LinkedHashMap(overlay.existingEdits).also { workingEdits = it }
                val loc = backup.subRecordBySlotKey[row.slotKey] ?: continue
                val rec = backup.entriesInOrder[loc.first].subRecords[loc.second]
                if (rec.originalValue.type == newValue.type && rec.originalValue.rawText == newValue.rawText) {
                    map.remove(row.slotKey)
                } else {
                    map[row.slotKey] = StudioExistingValueEdit(
                        slotKey = row.slotKey,
                        universalCode = row.universalCode,
                        subCode = row.subCode,
                        subName = row.subName,
                        category = row.category,
                        originalValue = rec.originalValue,
                        updatedValue = newValue
                    )
                }
                updated++
            }
        }
        return overlay.copy(
            stagedEntries = workingStaged ?: overlay.stagedEntries,
            existingEdits = workingEdits ?: overlay.existingEdits
        ) to updated
    }

    fun applyTemplateDefaultsToUnconfigured(
        overlay: StudioWorkingOverlay,
        template: StudioTemplateDocument
    ): Pair<StudioWorkingOverlay, Int> {
        var applied = 0
        val next = LinkedHashMap<String, StudioStagedSubEntry>(overlay.stagedEntries.size)
        for ((k, v) in overlay.stagedEntries) {
            val tmpl = if (!v.value.isConfigured) template.defaultValuesByCodePair[k] else null
            if (tmpl != null) {
                next[k] = v.copy(value = tmpl, defaultValueSnapshot = tmpl)
                applied++
            } else {
                next[k] = v
            }
        }
        return overlay.copy(stagedEntries = next) to applied
    }

    fun resolveConflict(
        overlay: StudioWorkingOverlay,
        conflict: StudioConflictItem,
        action: StudioConflictResolutionAction
    ): StudioWorkingOverlay {
        val nextRes = LinkedHashMap(overlay.conflictResolutions)
        if (action == StudioConflictResolutionAction.UNRESOLVED) {
            nextRes.remove(conflict.id)
        } else {
            nextRes[conflict.id] = action
        }
        val nextSkipped = LinkedHashSet(overlay.skippedPairKeys)
        val nextLabels = LinkedHashMap(overlay.labelMetadataOverrides)
        val nextStaged = LinkedHashMap(overlay.stagedEntries)
        if (conflict.subCode != null && conflict.universalCode.isNotEmpty()) {
            val pair = codePairKey(conflict.universalCode, conflict.subCode)
            when (action) {
                StudioConflictResolutionAction.SKIP_ENTRY,
                StudioConflictResolutionAction.KEEP_EXISTING_BACKUP -> {
                    nextSkipped.add(pair)
                    nextStaged.remove(pair)
                }
                StudioConflictResolutionAction.UNRESOLVED -> nextSkipped.remove(pair)
                StudioConflictResolutionAction.USE_NEW_MAPPING_METADATA -> {
                    if (conflict.universalName.isNotEmpty()) {
                        nextLabels[conflict.universalCode] = conflict.universalName
                    }
                }
            }
        } else if (action == StudioConflictResolutionAction.USE_NEW_MAPPING_METADATA && conflict.universalCode.isNotEmpty()) {
            nextLabels[conflict.universalCode] = conflict.universalName
        }
        return overlay.copy(
            conflictResolutions = nextRes,
            skippedPairKeys = nextSkipped,
            stagedEntries = nextStaged,
            stagedOrder = overlay.stagedOrder.filter { it in nextStaged },
            labelMetadataOverrides = nextLabels
        )
    }

    fun bulkSkipAutoDuplicates(
        overlay: StudioWorkingOverlay,
        allConflicts: List<StudioConflictItem>
    ): Pair<StudioWorkingOverlay, Int> {
        var current = overlay
        var count = 0
        for (c in allConflicts) {
            if (!c.isAutoSkippableDuplicate) continue
            if (current.conflictResolutions[c.id] == StudioConflictResolutionAction.SKIP_ENTRY) continue
            current = resolveConflict(current, c, StudioConflictResolutionAction.SKIP_ENTRY)
            count++
        }
        return current to count
    }

    fun computeLiveCounts(
        backup: StudioBackupDocument?,
        matchReport: StudioBackupMatchReport?,
        overlay: StudioWorkingOverlay,
        totalConflicts: Int,
        format: StudioBackupFormat,
        scope: StudioExportScope
    ): StudioLiveCounts {
        if (backup == null) return StudioLiveCounts()
        var enabled = matchReport?.stats?.enabledBooleanCount ?: 0
        var disabled = matchReport?.stats?.disabledBooleanCount ?: 0
        var nonBool = matchReport?.stats?.nonBooleanSubCount ?: 0

        if (matchReport == null) {
            for (slot in backup.entriesInOrder) {
                if (!slot.isFlagArray) continue
                for (sr in slot.subRecords) {
                    val v = sr.originalValue
                    when {
                        v.isBoolean && v.boolValue == true -> enabled++
                        v.isBoolean && v.boolValue == false -> disabled++
                        else -> nonBool++
                    }
                }
            }
        }

        // Apply existing edit deltas in O(existingEdits.size)
        for (edit in overlay.existingEdits.values) {
            when {
                edit.originalValue.isBoolean && edit.originalValue.boolValue == true -> enabled--
                edit.originalValue.isBoolean && edit.originalValue.boolValue == false -> disabled--
                else -> nonBool--
            }
            when {
                edit.updatedValue.isBoolean && edit.updatedValue.boolValue == true -> enabled++
                edit.updatedValue.isBoolean && edit.updatedValue.boolValue == false -> disabled++
                else -> nonBool++
            }
        }

        val addedUniversalCodes = HashSet<String>()
        var addedSub = 0
        var unconfigured = 0
        for (entry in overlay.stagedEntries.values) {
            if (!entry.isCommittedToBackup || entry.pairKey in overlay.skippedPairKeys) continue
            addedSub++
            if (!backup.flagIndicesByUniversalCode.containsKey(entry.universalCode)) {
                addedUniversalCodes.add(entry.universalCode)
            }
            when {
                !entry.value.isConfigured -> unconfigured++
                entry.value.isBoolean && entry.value.boolValue == true -> enabled++
                entry.value.isBoolean && entry.value.boolValue == false -> disabled++
                else -> nonBool++
            }
        }

        val resolved = overlay.conflictResolutions.values.count { it != StudioConflictResolutionAction.UNRESOLVED }
        val estimated = estimateExportBytes(backup, overlay, format, scope)
        val preservedSubs = (backup.validation.subFlagCount - overlay.existingEdits.size).coerceAtLeast(0)

        return StudioLiveCounts(
            enabledCount = enabled.coerceAtLeast(0),
            disabledCount = disabled.coerceAtLeast(0),
            nonBooleanCount = nonBool.coerceAtLeast(0),
            partialParentCount = matchReport?.stats?.partialParentCount ?: 0,
            addedUniversalCount = addedUniversalCodes.size,
            addedSubCount = addedSub,
            modifiedExistingCount = overlay.existingEdits.size,
            skippedCount = overlay.skippedPairKeys.size,
            preservedUniversalCount = backup.validation.universalFlagCount,
            preservedSubCount = preservedSubs,
            unconfiguredStagedCount = unconfigured,
            resolvedConflictCount = resolved,
            unresolvedConflictCount = (totalConflicts - resolved).coerceAtLeast(0),
            estimatedExportBytes = estimated
        )
    }

    fun buildParameterRows(
        backup: StudioBackupDocument?,
        overlay: StudioWorkingOverlay,
        baseline: ParsedMappingBundle?,
        target: ParsedMappingBundle?,
        filterMode: ValueFilterMode,
        query: String,
        maxRows: Int = 5000
    ): List<StudioParameterRow> {
        val out = ArrayList<StudioParameterRow>(minOf(maxRows, 256))
        val tokens = tokenizeQuery(query)

        fun matches(uCode: String, uName: String, sCode: String, sName: String, cat: String, valText: String, cur: StudioTypedValue, isMod: Boolean, isStaged: Boolean): Boolean {
            val modeOk = when (filterMode) {
                ValueFilterMode.ALL -> true
                ValueFilterMode.UNCONFIGURED -> !cur.isConfigured
                ValueFilterMode.MODIFIED -> isMod || isStaged
                ValueFilterMode.UNMODIFIED -> !isMod && !isStaged
                ValueFilterMode.STAGED_NEW -> isStaged
                ValueFilterMode.BOOLEAN_ONLY -> cur.isBoolean
                ValueFilterMode.NON_BOOLEAN -> cur.isConfigured && !cur.isBoolean
            }
            if (!modeOk) return false
            if (tokens.isEmpty()) return true
            val hay = normalizeSearchText("$uCode $uName $sCode $sName $cat $valText")
            return tokens.all { t ->
                hay.contains(t) || (t == "reels" && (cat.equals("Reels App", true) || cat.equals("Clips", true)))
            }
        }

        // 1. Staged newly added entries first (highest priority for user configuration)
        for (pairKey in overlay.stagedOrder) {
            if (out.size >= maxRows) return out
            val e = overlay.stagedEntries[pairKey] ?: continue
            val isSkipped = pairKey in overlay.skippedPairKeys
            if (!matches(e.universalCode, e.universalName, e.subCode, e.subName, e.category, e.value.rawText, e.value, e.value != e.defaultValueSnapshot, true)) {
                continue
            }
            out.add(
                StudioParameterRow(
                    rowId = "stg:$pairKey",
                    isStagedNew = true,
                    pairKey = pairKey,
                    slotKey = null,
                    universalCode = e.universalCode,
                    universalName = e.universalName,
                    subCode = e.subCode,
                    subName = e.subName,
                    category = e.category,
                    originalValue = e.defaultValueSnapshot,
                    currentValue = e.value,
                    isModified = e.value != e.defaultValueSnapshot,
                    isSkipped = isSkipped
                )
            )
        }

        if (backup == null || filterMode == ValueFilterMode.STAGED_NEW || filterMode == ValueFilterMode.UNCONFIGURED) {
            return out
        }

        val nameLookup = HashMap<String, UniversalFlag>()
        baseline?.flags?.forEach { nameLookup.putIfAbsent(it.code, it) }
        target?.flags?.forEach { nameLookup[it.code] = it }

        // 2. Modified existing fast path
        if (filterMode == ValueFilterMode.MODIFIED) {
            for (edit in overlay.existingEdits.values) {
                if (out.size >= maxRows) return out
                val uFlag = nameLookup[edit.universalCode]
                val uName = overlay.labelMetadataOverrides[edit.universalCode] ?: uFlag?.name ?: edit.universalCode
                if (!matches(edit.universalCode, uName, edit.subCode, edit.subName, edit.category, edit.updatedValue.rawText, edit.updatedValue, true, false)) {
                    continue
                }
                out.add(
                    StudioParameterRow(
                        rowId = "ext:${edit.slotKey}",
                        isStagedNew = false,
                        pairKey = codePairKey(edit.universalCode, edit.subCode),
                        slotKey = edit.slotKey,
                        universalCode = edit.universalCode,
                        universalName = uName,
                        subCode = edit.subCode,
                        subName = edit.subName,
                        category = edit.category,
                        originalValue = edit.originalValue,
                        currentValue = edit.updatedValue,
                        isModified = true,
                        isSkipped = false
                    )
                )
            }
            return out
        }

        // 3. Stream existing backup entries up to maxRows
        for (slot in backup.entriesInOrder) {
            if (!slot.isFlagArray) continue
            val uFlag = nameLookup[slot.universalCode]
            val uName = overlay.labelMetadataOverrides[slot.universalCode]
                ?: uFlag?.name
                ?: slot.embeddedUniversalName
                ?: slot.rawKey
            val cat = uFlag?.category ?: "Other"
            for (sr in slot.subRecords) {
                if (out.size >= maxRows) return out
                val edit = overlay.existingEdits[sr.slotKey]
                val cur = edit?.updatedValue ?: sr.originalValue
                val sName = uFlag?.subFlags?.firstOrNull { it.code == sr.subCode }?.name
                    ?: sr.embeddedSubName
                    ?: ""
                if (!matches(slot.universalCode, uName, sr.subCode, sName, cat, cur.rawText, cur, edit != null, false)) {
                    continue
                }
                out.add(
                    StudioParameterRow(
                        rowId = "ext:${sr.slotKey}",
                        isStagedNew = false,
                        pairKey = codePairKey(slot.universalCode, sr.subCode),
                        slotKey = sr.slotKey,
                        universalCode = slot.universalCode,
                        universalName = uName,
                        subCode = sr.subCode,
                        subName = sName,
                        category = cat,
                        originalValue = sr.originalValue,
                        currentValue = cur,
                        isModified = edit != null,
                        isSkipped = false,
                        isRawJson = sr.isRawJsonElement
                    )
                )
            }
        }
        return out
    }

    // -------------------------------------------------------------------------
    // Preview Builder (Category 14 — all 12 modes)
    // -------------------------------------------------------------------------

    fun buildPreviewGroups(
        backup: StudioBackupDocument,
        overlay: StudioWorkingOverlay,
        baseline: ParsedMappingBundle?,
        target: ParsedMappingBundle?,
        comparison: StudioComparisonResult?,
        filter: StudioPreviewFilter,
        query: String,
        selectedUniversalKeys: Set<String>,
        selectedSubKeys: Set<String>,
        maxGroups: Int = 600
    ): List<StudioPreviewFlagGroup> {
        val tokens = tokenizeQuery(query)
        val uLookup = HashMap<String, UniversalFlag>()
        baseline?.flags?.forEach { uLookup.putIfAbsent(it.code, it) }
        target?.flags?.forEach { uLookup[it.code] = it }

        val selectedUCodes = if (comparison != null && selectedUniversalKeys.isNotEmpty()) {
            selectedUniversalKeys.mapNotNull { comparison.universalByKey[it]?.code }.toSet()
        } else emptySet()
        val selectedPairSet = if (comparison != null && selectedSubKeys.isNotEmpty()) {
            val s = HashSet<String>(selectedSubKeys.size)
            for (d in comparison.universalDiffs) {
                for (sf in d.subFlags) {
                    if (sf.key in selectedSubKeys) s.add(codePairKey(d.code, sf.code))
                }
            }
            s
        } else emptySet()

        // Group active staged entries by universalCode preserving insertion order
        val stagedByUCode = LinkedHashMap<String, MutableList<StudioStagedSubEntry>>()
        for (pk in overlay.stagedOrder) {
            val e = overlay.stagedEntries[pk] ?: continue
            if (!e.isCommittedToBackup || pk in overlay.skippedPairKeys) continue
            stagedByUCode.getOrPut(e.universalCode) { ArrayList() }.add(e)
        }

        val groups = ArrayList<StudioPreviewFlagGroup>(minOf(maxGroups, 128))
        val consumedStagedUCodes = HashSet<String>()

        fun queryMatches(rawKey: String, uCode: String, uName: String, cat: String, lines: List<StudioPreviewSubLine>): Boolean {
            if (tokens.isEmpty()) return true
            val head = normalizeSearchText("$rawKey $uCode $uName $cat")
            return tokens.all { t ->
                head.contains(t) ||
                    (t == "reels" && (cat.equals("Reels App", true) || cat.equals("Clips", true))) ||
                    lines.any { l -> l.subCode.contains(t) || normalizeSearchText(l.subName).contains(t) || l.updatedFormatted?.lowercase(Locale.ROOT)?.contains(t) == true }
            }
        }

        if (filter == StudioPreviewFilter.SKIPPED_ONLY) {
            val byU = overlay.skippedPairKeys.groupBy { it.substringBefore('\u0000') }
            for ((uCode, pairs) in byU) {
                if (groups.size >= maxGroups) break
                val uf = uLookup[uCode]
                val uName = uf?.name ?: uCode
                val cat = uf?.category ?: "Other"
                val lines = pairs.map { pk ->
                    val sCode = pk.substringAfter('\u0000', "")
                    val sName = uf?.subFlags?.firstOrNull { it.code == sCode }?.name ?: ""
                    StudioPreviewSubLine(pk, null, sCode, sName, "Existing preserved", null, StudioTypedValue.ofString("skipped"), "SKIPPED")
                }
                if (queryMatches("$uCode:", uCode, uName, cat, lines)) {
                    groups.add(StudioPreviewFlagGroup("skip:$uCode", formatUniversalKey(uCode, uName, backup.keyStyle), uCode, uName, cat, "SKIPPED", lines))
                }
            }
            return groups
        }

        for (slot in backup.entriesInOrder) {
            if (groups.size >= maxGroups) break
            if (!slot.isFlagArray) {
                val showNonArray = filter == StudioPreviewFilter.FULL_UPDATED ||
                    filter == StudioPreviewFilter.PRESERVED_ONLY ||
                    filter == StudioPreviewFilter.ORIGINAL_BACKUP ||
                    filter == StudioPreviewFilter.SIDE_BY_SIDE
                if (showNonArray && queryMatches(slot.rawKey, "", slot.rawKey, "System", emptyList())) {
                    groups.add(
                        StudioPreviewFlagGroup(
                            groupKey = "raw:${slot.orderIndex}:${slot.rawKey}",
                            rawKey = slot.rawKey,
                            universalCode = "",
                            universalName = if (slot.isQeOverrides) "QE Overrides (Preserved Verbatim)" else "Preserved Extra Entry",
                            category = "Other",
                            badge = if (slot.isQeOverrides) "QE" else "EXTRA",
                            subLines = emptyList(),
                            rawExtraJson = slot.rawNonArrayJson?.take(400)
                        )
                    )
                }
                continue
            }

            val uf = uLookup[slot.universalCode]
            val uName = overlay.labelMetadataOverrides[slot.universalCode] ?: uf?.name ?: slot.embeddedUniversalName ?: slot.rawKey
            val cat = uf?.category ?: "Other"
            val appended = if (consumedStagedUCodes.add(slot.universalCode)) stagedByUCode[slot.universalCode].orEmpty() else emptyList()

            val lines = ArrayList<StudioPreviewSubLine>(slot.subRecords.size + appended.size)
            var anyMod = false
            for (sr in slot.subRecords) {
                val edit = overlay.existingEdits[sr.slotKey]
                val effVal = if (filter == StudioPreviewFilter.ORIGINAL_BACKUP) sr.originalValue else (edit?.updatedValue ?: sr.originalValue)
                val updatedStr = if (filter == StudioPreviewFilter.ORIGINAL_BACKUP) sr.rawElement else formatExistingSubRecord(sr, edit?.updatedValue)
                val badge = when {
                    sr.isRawJsonElement -> "RAW"
                    edit != null && filter != StudioPreviewFilter.ORIGINAL_BACKUP -> {
                        anyMod = true
                        "MODIFIED"
                    }
                    else -> "PRESERVED"
                }
                val pair = codePairKey(slot.universalCode, sr.subCode)
                val include = when (filter) {
                    StudioPreviewFilter.FULL_UPDATED, StudioPreviewFilter.ORIGINAL_BACKUP,
                    StudioPreviewFilter.SIDE_BY_SIDE, StudioPreviewFilter.BY_CATEGORY -> true
                    StudioPreviewFilter.ADDED_ONLY -> false
                    StudioPreviewFilter.PRESERVED_ONLY -> edit == null
                    StudioPreviewFilter.MODIFIED_ONLY -> edit != null
                    StudioPreviewFilter.SELECTED_UNIVERSAL -> slot.universalCode in selectedUCodes
                    StudioPreviewFilter.SELECTED_SUBFLAGS -> pair in selectedPairSet
                    StudioPreviewFilter.ENABLED_ONLY -> effVal.isBoolean && effVal.boolValue == true
                    StudioPreviewFilter.DISABLED_ONLY -> effVal.isBoolean && effVal.boolValue == false
                    StudioPreviewFilter.SKIPPED_ONLY -> false
                }
                if (include) {
                    val sName = uf?.subFlags?.firstOrNull { it.code == sr.subCode }?.name ?: sr.embeddedSubName ?: ""
                    lines.add(StudioPreviewSubLine(pair, sr.slotKey, sr.subCode, sName, sr.rawElement, updatedStr, effVal, badge, sr.isRawJsonElement))
                }
            }

            if (filter != StudioPreviewFilter.ORIGINAL_BACKUP && filter != StudioPreviewFilter.PRESERVED_ONLY && filter != StudioPreviewFilter.MODIFIED_ONLY) {
                for (st in appended) {
                    val formatted = formatStagedSubItem(st, backup.subStyle)
                    val include = when (filter) {
                        StudioPreviewFilter.FULL_UPDATED, StudioPreviewFilter.ADDED_ONLY,
                        StudioPreviewFilter.SIDE_BY_SIDE, StudioPreviewFilter.BY_CATEGORY -> true
                        StudioPreviewFilter.SELECTED_UNIVERSAL -> st.universalCode in selectedUCodes
                        StudioPreviewFilter.SELECTED_SUBFLAGS -> st.pairKey in selectedPairSet
                        StudioPreviewFilter.ENABLED_ONLY -> st.value.isBoolean && st.value.boolValue == true
                        StudioPreviewFilter.DISABLED_ONLY -> st.value.isBoolean && st.value.boolValue == false
                        else -> false
                    }
                    if (include) {
                        lines.add(
                            StudioPreviewSubLine(
                                pairKey = st.pairKey,
                                slotKey = null,
                                subCode = st.subCode,
                                subName = st.subName,
                                originalFormatted = null,
                                updatedFormatted = formatted,
                                value = st.value,
                                badge = if (st.value.isConfigured) "NEW" else "UNCONFIGURED"
                            )
                        )
                    }
                }
            }

            val includeEmptySlot = slot.subRecords.isEmpty() && appended.isEmpty() &&
                (filter == StudioPreviewFilter.FULL_UPDATED || filter == StudioPreviewFilter.ORIGINAL_BACKUP || filter == StudioPreviewFilter.PRESERVED_ONLY)
            if ((lines.isNotEmpty() || includeEmptySlot) && queryMatches(slot.rawKey, slot.universalCode, uName, cat, lines)) {
                val gBadge = when {
                    filter == StudioPreviewFilter.ORIGINAL_BACKUP -> "PRESERVED"
                    anyMod || appended.isNotEmpty() -> "UPDATED"
                    else -> "PRESERVED"
                }
                groups.add(StudioPreviewFlagGroup("ext:${slot.orderIndex}:${slot.rawKey}", slot.rawKey, slot.universalCode, uName, cat, gBadge, lines))
            }
        }

        // Brand-new universal flag parents added from staged entries
        if (filter != StudioPreviewFilter.ORIGINAL_BACKUP && filter != StudioPreviewFilter.PRESERVED_ONLY && filter != StudioPreviewFilter.MODIFIED_ONLY) {
            for ((uCode, list) in stagedByUCode) {
                if (groups.size >= maxGroups) break
                if (uCode in consumedStagedUCodes || list.isEmpty()) continue
                val first = list[0]
                val rawKey = formatUniversalKey(uCode, first.universalName, backup.keyStyle)
                val lines = list.mapNotNull { st ->
                    val include = when (filter) {
                        StudioPreviewFilter.FULL_UPDATED, StudioPreviewFilter.ADDED_ONLY,
                        StudioPreviewFilter.SIDE_BY_SIDE, StudioPreviewFilter.BY_CATEGORY -> true
                        StudioPreviewFilter.SELECTED_UNIVERSAL -> uCode in selectedUCodes
                        StudioPreviewFilter.SELECTED_SUBFLAGS -> st.pairKey in selectedPairSet
                        StudioPreviewFilter.ENABLED_ONLY -> st.value.isBoolean && st.value.boolValue == true
                        StudioPreviewFilter.DISABLED_ONLY -> st.value.isBoolean && st.value.boolValue == false
                        else -> false
                    }
                    if (!include) null
                    else StudioPreviewSubLine(
                        pairKey = st.pairKey,
                        slotKey = null,
                        subCode = st.subCode,
                        subName = st.subName,
                        originalFormatted = null,
                        updatedFormatted = formatStagedSubItem(st, backup.subStyle),
                        value = st.value,
                        badge = if (st.value.isConfigured) "NEW" else "UNCONFIGURED"
                    )
                }
                if (lines.isNotEmpty() && queryMatches(rawKey, uCode, first.universalName, first.category, lines)) {
                    groups.add(StudioPreviewFlagGroup("new:$uCode", rawKey, uCode, first.universalName, first.category, "NEW", lines))
                }
            }
        }

        return if (filter == StudioPreviewFilter.BY_CATEGORY) {
            groups.sortedWith(compareBy<StudioPreviewFlagGroup> { it.category }.thenBy { it.universalName })
        } else {
            groups
        }
    }

    fun formatSingleGroupJson(group: StudioPreviewFlagGroup): String {
        val buf = Buffer()
        val w = JsonWriter.of(buf).apply {
            indent = "  "
            serializeNulls = true
        }
        w.beginObject()
        w.name(group.rawKey)
        if (group.rawExtraJson != null && group.subLines.isEmpty()) {
            StreamingJsonIo.writeRawJsonValue(w, group.rawExtraJson)
        } else {
            w.beginArray()
            for (line in group.subLines) {
                val text = line.updatedFormatted ?: line.originalFormatted ?: continue
                if (line.isRawJson) StreamingJsonIo.writeRawJsonValue(w, text) else w.value(text)
            }
            w.endArray()
        }
        w.endObject()
        w.flush()
        return buf.readUtf8()
    }

    fun estimateExportBytes(
        backup: StudioBackupDocument,
        overlay: StudioWorkingOverlay,
        format: StudioBackupFormat,
        scope: StudioExportScope
    ): Long {
        val addedBytes = overlay.stagedEntries.values.sumOf {
            if (!it.isCommittedToBackup || it.pairKey in overlay.skippedPairKeys) 0L
            else (it.subCode.length + it.value.rawText.length + 18L)
        }
        val envelopeOverhead = if (format != StudioBackupFormat.STANDARD_JSON && backup.detectedFormat == StudioBackupFormat.STANDARD_JSON) 160L else 0L
        return if (scope == StudioExportScope.FULL_UPDATED_BACKUP) {
            backup.validation.byteSize + addedBytes + envelopeOverhead
        } else {
            max(32L, addedBytes + overlay.existingEdits.size * 24L + envelopeOverhead)
        }
    }

    // -------------------------------------------------------------------------
    // Pre-Export Integrity Validation (Category 17)
    // -------------------------------------------------------------------------

    fun validateBeforeExport(
        backup: StudioBackupDocument?,
        overlay: StudioWorkingOverlay,
        comparison: StudioComparisonResult?,
        format: StudioBackupFormat,
        scope: StudioExportScope,
        selectedUniversalKeys: Set<String>,
        selectedSubKeys: Set<String>,
        template: StudioTemplateDocument?
    ): StudioExportValidationReport {
        val issues = ArrayList<MappingIssueItem>()
        if (backup == null || !backup.validation.isValid) {
            issues.add(
                MappingIssueItem(
                    IssueSeverity.CRITICAL,
                    "NO_VALID_BACKUP",
                    "Import a valid existing backup file before exporting."
                )
            )
            return StudioExportValidationReport(
                canExport = false,
                hasCriticalFailures = true,
                warningCount = 0,
                criticalCount = 1,
                originalEntryCount = 0,
                projectedEntryCount = 0,
                originalSubCount = 0,
                projectedSubCount = 0,
                addedSubCount = 0,
                modifiedSubCount = 0,
                skippedSubCount = 0,
                qeOverridesPreserved = false,
                originalMetadataPreserved = false,
                parentChildValid = false,
                estimatedBytes = 0L,
                integrityStatusLabel = "Blocked: No valid backup",
                issues = issues
            )
        }

        val activeStaged = overlay.stagedOrder.mapNotNull { pk ->
            val e = overlay.stagedEntries[pk]
            if (e != null && e.isCommittedToBackup && pk !in overlay.skippedPairKeys) e else null
        }

        val unconfigured = activeStaged.filter { !it.value.isConfigured }
        if (unconfigured.isNotEmpty()) {
            issues.add(
                MappingIssueItem(
                    IssueSeverity.CRITICAL,
                    "UNCONFIGURED_STAGED_VALUES",
                    "${unconfigured.size} newly added sub-flag(s) still require an explicit value configuration (never auto-guessed). Configure or remove them in the Values tab."
                )
            )
        }

        // Validate every raw JSON fragment in edits or staged entries
        for (edit in overlay.existingEdits.values) {
            if (edit.updatedValue.type == StudioValueType.RAW_JSON && !isValidRawJsonFragment(edit.updatedValue.rawText)) {
                issues.add(
                    MappingIssueItem(
                        IssueSeverity.CRITICAL,
                        "INVALID_RAW_JSON_EDIT",
                        "Invalid raw JSON edit on ${edit.universalCode}:${edit.subCode}."
                    )
                )
            }
        }
        var parentChildValid = true
        for (st in activeStaged) {
            if (st.universalCode.isBlank() || st.subCode.isBlank()) {
                parentChildValid = false
                issues.add(
                    MappingIssueItem(
                        IssueSeverity.CRITICAL,
                        "BROKEN_PARENT_CHILD",
                        "Staged entry missing parent universal code or sub-flag code."
                    )
                )
            }
            if (st.value.type == StudioValueType.RAW_JSON && !isValidRawJsonFragment(st.value.rawText)) {
                issues.add(
                    MappingIssueItem(
                        IssueSeverity.CRITICAL,
                        "INVALID_RAW_JSON_STAGED",
                        "Invalid raw JSON value on staged entry ${st.universalCode}:${st.subCode}."
                    )
                )
            }
        }

        val newUniversalCodes = activeStaged
            .map { it.universalCode }
            .filter { !backup.flagIndicesByUniversalCode.containsKey(it) }
            .toSet()

        val projectedEntryCount: Int
        val projectedSubCount: Int
        if (scope == StudioExportScope.FULL_UPDATED_BACKUP) {
            projectedEntryCount = backup.entriesInOrder.size + newUniversalCodes.size
            projectedSubCount = backup.validation.subFlagCount + activeStaged.size
            if (projectedEntryCount < backup.entriesInOrder.size) {
                issues.add(
                    MappingIssueItem(
                        IssueSeverity.CRITICAL,
                        "UNEXPECTED_ENTRY_DROP",
                        "Projected backup entry count dropped below the original backup."
                    )
                )
            }
        } else {
            val selUCodes = resolveSelectedUniversalCodes(comparison, selectedUniversalKeys)
            val selPairs = resolveSelectedCodePairs(comparison, selectedSubKeys)
            val matchedExisting = backup.entriesInOrder.count { slot ->
                slot.isFlagArray && (slot.universalCode in selUCodes || slot.subRecords.any { codePairKey(slot.universalCode, it.subCode) in selPairs })
            }
            val matchedStaged = activeStaged.filter { st ->
                st.universalCode in selUCodes || st.pairKey in selPairs || (selUCodes.isEmpty() && selPairs.isEmpty())
            }
            val matchedNewU = matchedStaged.map { it.universalCode }.filter { !backup.flagIndicesByUniversalCode.containsKey(it) }.toSet().size
            projectedEntryCount = matchedExisting + matchedNewU
            projectedSubCount = matchedStaged.size + backup.entriesInOrder.sumOf { slot ->
                if (!slot.isFlagArray) 0
                else slot.subRecords.count { slot.universalCode in selUCodes || codePairKey(slot.universalCode, it.subCode) in selPairs }
            }
            if (projectedEntryCount == 0) {
                issues.add(
                    MappingIssueItem(
                        IssueSeverity.CRITICAL,
                        "EMPTY_SELECTED_EXPORT",
                        "Selected-only export matches 0 entries. Select flags or switch to Full Updated Backup."
                    )
                )
            }
        }

        // Warnings (non-blocking)
        if (backup.duplicateUniversalKeys.isNotEmpty()) {
            issues.add(
                MappingIssueItem(
                    IssueSeverity.WARNING,
                    "SOURCE_DUPLICATES",
                    "${backup.duplicateUniversalKeys.size} duplicate key(s) from the original backup will be preserved verbatim."
                )
            )
        }
        if (format == StudioBackupFormat.IBACKUP && !backup.metadata.hasInfoObject && template?.metadata?.hasInfoObject != true && !overlay.metadataOverride.useOverride) {
            issues.add(
                MappingIssueItem(
                    IssueSeverity.WARNING,
                    "IBACKUP_NO_SOURCE_INFO",
                    "Source backup is flat JSON with no info metadata. Exporting wrapped iBackup object without inventing missing metadata fields."
                )
            )
        }
        if (format == StudioBackupFormat.TEMPLATE_WRAPPED && template == null && backup.detectedFormat != StudioBackupFormat.TEMPLATE_WRAPPED) {
            issues.add(
                MappingIssueItem(
                    IssueSeverity.WARNING,
                    "NO_TEMPLATE_IMPORTED",
                    "No compatible template file loaded; using source backup formatting rules."
                )
            )
        }
        val unresolvedCount = (comparison?.conflicts?.size ?: 0) -
            overlay.conflictResolutions.values.count { it != StudioConflictResolutionAction.UNRESOLVED }
        if (unresolvedCount > 0) {
            issues.add(
                MappingIssueItem(
                    IssueSeverity.INFO,
                    "UNRESOLVED_NOTICES",
                    "$unresolvedCount comparison notice(s)/conflict(s) remain unreviewed."
                )
            )
        }

        val critCount = issues.count { it.severity == IssueSeverity.CRITICAL }
        val warnCount = issues.count { it.severity == IssueSeverity.WARNING }
        val canExport = critCount == 0
        val label = when {
            critCount > 0 -> "Blocked ($critCount critical issue${if (critCount == 1) "" else "s"})"
            warnCount > 0 -> "Ready with $warnCount warning${if (warnCount == 1) "" else "s"}"
            else -> "Verified & Ready to Export"
        }
        return StudioExportValidationReport(
            canExport = canExport,
            hasCriticalFailures = critCount > 0,
            warningCount = warnCount,
            criticalCount = critCount,
            originalEntryCount = backup.entriesInOrder.size,
            projectedEntryCount = projectedEntryCount,
            originalSubCount = backup.validation.subFlagCount,
            projectedSubCount = projectedSubCount,
            addedSubCount = activeStaged.size,
            modifiedSubCount = overlay.existingEdits.size,
            skippedSubCount = overlay.skippedPairKeys.size,
            qeOverridesPreserved = !backup.validation.hasQeOverrides || scope == StudioExportScope.FULL_UPDATED_BACKUP,
            originalMetadataPreserved = !overlay.metadataOverride.useOverride,
            parentChildValid = parentChildValid,
            estimatedBytes = estimateExportBytes(backup, overlay, format, scope),
            integrityStatusLabel = label,
            issues = issues
        )
    }

    // -------------------------------------------------------------------------
    // Streaming Export Writer (Category 15 & 17)
    // -------------------------------------------------------------------------

    fun writeUpdatedBackupStreaming(
        sink: BufferedSink,
        backup: StudioBackupDocument,
        overlay: StudioWorkingOverlay,
        comparison: StudioComparisonResult?,
        format: StudioBackupFormat,
        scope: StudioExportScope,
        selectedUniversalKeys: Set<String>,
        selectedSubKeys: Set<String>,
        template: StudioTemplateDocument?,
        pretty: Boolean = true,
        checkCancelled: () -> Unit = {},
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): Int {
        val keyStyle = if (format == StudioBackupFormat.TEMPLATE_WRAPPED && template != null) template.keyStyle else backup.keyStyle
        val subStyle = if (format == StudioBackupFormat.TEMPLATE_WRAPPED && template != null) template.subStyle else backup.subStyle
        val activeMeta = when {
            format == StudioBackupFormat.TEMPLATE_WRAPPED && template != null -> template.metadata
            else -> backup.metadata
        }
        val selUCodes = if (scope == StudioExportScope.SELECTED_ENTRIES_ONLY) {
            resolveSelectedUniversalCodes(comparison, selectedUniversalKeys)
        } else emptySet()
        val selPairs = if (scope == StudioExportScope.SELECTED_ENTRIES_ONLY) {
            resolveSelectedCodePairs(comparison, selectedSubKeys)
        } else emptySet()

        val stagedByUCode = LinkedHashMap<String, MutableList<StudioStagedSubEntry>>()
        for (pk in overlay.stagedOrder) {
            val e = overlay.stagedEntries[pk] ?: continue
            if (!e.isCommittedToBackup || pk in overlay.skippedPairKeys || !e.value.isConfigured) continue
            if (scope == StudioExportScope.SELECTED_ENTRIES_ONLY &&
                (selUCodes.isNotEmpty() || selPairs.isNotEmpty()) &&
                e.universalCode !in selUCodes &&
                e.pairKey !in selPairs
            ) {
                continue
            }
            stagedByUCode.getOrPut(e.universalCode) { ArrayList() }.add(e)
        }

        val writer = JsonWriter.of(sink).apply {
            indent = if (pretty) "  " else ""
            serializeNulls = true
        }

        var entriesWritten = 0
        fun writeEntriesBody() {
            val consumedStaged = HashSet<String>()
            val total = backup.entriesInOrder.size + stagedByUCode.size
            for (i in backup.entriesInOrder.indices) {
                if ((i and 511) == 0) {
                    checkCancelled()
                    onProgress(if (total > 0) i.toFloat() / total else 0.5f, "Writing backup entry $i / $total…")
                }
                val slot = backup.entriesInOrder[i]
                if (!slot.isFlagArray) {
                    if (scope == StudioExportScope.FULL_UPDATED_BACKUP) {
                        writer.name(slot.rawKey)
                        StreamingJsonIo.writeRawJsonValue(writer, slot.rawNonArrayJson ?: "null")
                        entriesWritten++
                    }
                    continue
                }
                val appended = if (consumedStaged.add(slot.universalCode)) stagedByUCode[slot.universalCode].orEmpty() else emptyList()
                val includeSlot = if (scope == StudioExportScope.FULL_UPDATED_BACKUP) {
                    true
                } else {
                    slot.universalCode in selUCodes ||
                        appended.isNotEmpty() ||
                        slot.subRecords.any { codePairKey(slot.universalCode, it.subCode) in selPairs }
                }
                if (!includeSlot) continue

                writer.name(slot.rawKey)
                writer.beginArray()
                for (sr in slot.subRecords) {
                    if (scope == StudioExportScope.SELECTED_ENTRIES_ONLY &&
                        slot.universalCode !in selUCodes &&
                        codePairKey(slot.universalCode, sr.subCode) !in selPairs
                    ) {
                        continue
                    }
                    val edit = overlay.existingEdits[sr.slotKey]
                    val raw = formatExistingSubRecord(sr, edit?.updatedValue)
                    if (sr.isRawJsonElement) {
                        StreamingJsonIo.writeRawJsonValue(writer, raw)
                    } else {
                        writer.value(raw)
                    }
                }
                for (st in appended) {
                    writer.value(formatStagedSubItem(st, subStyle))
                }
                writer.endArray()
                entriesWritten++
            }

            // Append newly added universal flags
            for ((uCode, list) in stagedByUCode) {
                checkCancelled()
                if (uCode in consumedStaged || list.isEmpty()) continue
                val first = list[0]
                writer.name(formatUniversalKey(uCode, first.universalName, keyStyle))
                writer.beginArray()
                for (st in list) {
                    writer.value(formatStagedSubItem(st, subStyle))
                }
                writer.endArray()
                entriesWritten++
            }
        }

        writer.beginObject()
        when (format) {
            StudioBackupFormat.STANDARD_JSON -> writeEntriesBody()
            StudioBackupFormat.IBACKUP, StudioBackupFormat.TEMPLATE_WRAPPED -> {
                val payloadKey = when {
                    format == StudioBackupFormat.TEMPLATE_WRAPPED -> activeMeta.wrapperObjectKey ?: "backup"
                    else -> "backup"
                }
                val writtenKeys = HashSet<String>()
                for (rk in activeMeta.rawRootEnvelopeOrder) {
                    if (!writtenKeys.add(rk)) continue
                    when {
                        rk == "manifest_version" && activeMeta.manifestVersion != null -> {
                            writer.name("manifest_version").value(activeMeta.manifestVersion)
                        }
                        rk == "info" && (activeMeta.hasInfoObject || overlay.metadataOverride.useOverride) -> {
                            writeInfoObject(writer, activeMeta, overlay.metadataOverride)
                        }
                        rk == activeMeta.wrapperObjectKey -> {
                            writer.name(payloadKey).beginObject()
                            writeEntriesBody()
                            writer.endObject()
                        }
                        activeMeta.rawRootEnvelopeFields.containsKey(rk) -> {
                            writer.name(rk)
                            StreamingJsonIo.writeRawJsonValue(writer, activeMeta.rawRootEnvelopeFields[rk]!!)
                        }
                    }
                }
                // Emit envelope members if converting from flat JSON (without inventing missing metadata fields!)
                if (activeMeta.manifestVersion != null && writtenKeys.add("manifest_version")) {
                    writer.name("manifest_version").value(activeMeta.manifestVersion)
                }
                if ((activeMeta.hasInfoObject || hasAnyOverrideValue(overlay.metadataOverride)) && writtenKeys.add("info")) {
                    writeInfoObject(writer, activeMeta, overlay.metadataOverride)
                }
                if (activeMeta.wrapperObjectKey !in writtenKeys) {
                    writer.name(payloadKey).beginObject()
                    writeEntriesBody()
                    writer.endObject()
                }
            }
        }
        writer.endObject()
        writer.flush()
        onProgress(1f, "Finished writing $entriesWritten entries")
        return entriesWritten
    }

    private fun writeInfoObject(writer: JsonWriter, meta: StudioBackupMetadata, ov: StudioMetadataOverride) {
        val useOv = ov.useOverride
        fun pick(overrideVal: String?, origVal: String?): String? =
            if (useOv) overrideVal?.takeIf { it.isNotEmpty() } else origVal

        val written = HashSet<String>(12)
        fun writeField(key: String, value: String?) {
            if (value != null) {
                writer.name(key).value(value)
                written.add(key)
            }
        }
        writer.name("info").beginObject()
        writeField("id", pick(ov.backupId, meta.backupId))
        writeField("release_id", pick(ov.releaseId, meta.releaseId))
        writeField("name", pick(ov.name, meta.name))
        writeField("author_id", meta.authorId)
        writeField("author", pick(ov.author, meta.author))
        writeField("version", pick(ov.version, meta.version))
        writeField("release_date", pick(ov.releaseDate, meta.releaseDate))
        writeField("changelog", pick(ov.changelog, meta.changelog))
        for ((k, raw) in meta.extraInfoRawJson) {
            if (k !in written) {
                writer.name(k)
                StreamingJsonIo.writeRawJsonValue(writer, raw)
            }
        }
        writer.endObject()
    }

    private fun hasAnyOverrideValue(ov: StudioMetadataOverride): Boolean {
        if (!ov.useOverride) return false
        return listOf(ov.name, ov.author, ov.version, ov.releaseDate, ov.changelog, ov.backupId, ov.releaseId)
            .any { !it.isNullOrEmpty() }
    }

    // -------------------------------------------------------------------------
    // Post-Export Streaming Verification (Category 15 & 17)
    // -------------------------------------------------------------------------

    fun verifyExportedStream(
        inputStream: InputStream,
        fileName: String,
        expectedFormat: StudioBackupFormat,
        scope: StudioExportScope,
        expectedEntryCount: Int,
        sourceBackup: StudioBackupDocument,
        overlay: StudioWorkingOverlay,
        bytesWritten: Long,
        durationMs: Long
    ): StudioExportVerificationResult {
        val reparsed = parseBackupStream(inputStream, fileName, expectedBytes = bytesWritten)
        if (!reparsed.validation.isValid) {
            return StudioExportVerificationResult(
                success = false,
                fileName = fileName,
                format = expectedFormat,
                scope = scope,
                bytesWritten = bytesWritten,
                verifiedJsonValid = false,
                verifiedStructureValid = false,
                verifiedMetadataValid = false,
                verifiedEntryCount = 0,
                expectedEntryCount = expectedEntryCount,
                verifiedValuesMatched = 0,
                verifiedValuesTotal = 0,
                verifiedQeOverridesPreserved = false,
                durationMs = durationMs,
                exportedAt = System.currentTimeMillis(),
                summaryMessage = "Verification failed: ${reparsed.validation.errorSummary}"
            )
        }
        val structureOk = when (expectedFormat) {
            StudioBackupFormat.STANDARD_JSON -> reparsed.metadata.wrapperObjectKey == null
            StudioBackupFormat.IBACKUP -> reparsed.metadata.wrapperObjectKey == "backup"
            StudioBackupFormat.TEMPLATE_WRAPPED -> true
        }
        val qeOk = if (sourceBackup.validation.hasQeOverrides && scope == StudioExportScope.FULL_UPDATED_BACKUP) {
            val origQe = sourceBackup.entriesInOrder.firstOrNull { it.isQeOverrides }?.rawNonArrayJson
            val outQe = reparsed.entriesInOrder.firstOrNull { it.isQeOverrides }?.rawNonArrayJson
            reparsed.validation.hasQeOverrides && origQe == outQe
        } else true

        val metaOk = if (expectedFormat == StudioBackupFormat.IBACKUP && !overlay.metadataOverride.useOverride) {
            reparsed.metadata.manifestVersion == sourceBackup.metadata.manifestVersion &&
                reparsed.metadata.backupId == sourceBackup.metadata.backupId &&
                reparsed.metadata.name == sourceBackup.metadata.name &&
                reparsed.metadata.version == sourceBackup.metadata.version &&
                reparsed.metadata.author == sourceBackup.metadata.author
        } else true

        var totalChecked = 0
        var matchedChecked = 0
        if (scope == StudioExportScope.FULL_UPDATED_BACKUP) {
            for (edit in overlay.existingEdits.values) {
                totalChecked++
                val loc = reparsed.subRecordBySlotKey[edit.slotKey]
                val actual = loc?.let { reparsed.entriesInOrder[it.first].subRecords[it.second].originalValue }
                if (actual != null && actual.type == edit.updatedValue.type && actual.rawText == edit.updatedValue.rawText) {
                    matchedChecked++
                }
            }
            for (st in overlay.stagedEntries.values) {
                if (!st.isCommittedToBackup || st.pairKey in overlay.skippedPairKeys || !st.value.isConfigured) continue
                totalChecked++
                val slotKeys = reparsed.subSlotKeysByCodePair[st.pairKey].orEmpty()
                val hit = slotKeys.any { sk ->
                    val loc = reparsed.subRecordBySlotKey[sk] ?: return@any false
                    val actual = reparsed.entriesInOrder[loc.first].subRecords[loc.second].originalValue
                    actual.type == st.value.type && actual.rawText == st.value.rawText
                }
                if (hit) matchedChecked++
            }
        }

        val countOk = reparsed.entriesInOrder.size == expectedEntryCount
        val valuesOk = matchedChecked == totalChecked
        val ok = structureOk && qeOk && metaOk && countOk && valuesOk
        val msg = if (ok) {
            "Verified valid ${expectedFormat.label}: $expectedEntryCount entries, $matchedChecked/$totalChecked updated values matched" +
                if (sourceBackup.validation.hasQeOverrides && scope == StudioExportScope.FULL_UPDATED_BACKUP) ", _qe_overrides_ intact." else "."
        } else {
            buildString {
                append("Verification mismatch: ")
                if (!structureOk) append("envelope format; ")
                if (!countOk) append("count ${reparsed.entriesInOrder.size} != $expectedEntryCount; ")
                if (!qeOk) append("_qe_overrides_ altered; ")
                if (!metaOk) append("metadata altered; ")
                if (!valuesOk) append("values $matchedChecked/$totalChecked matched; ")
            }
        }
        return StudioExportVerificationResult(
            success = ok,
            fileName = fileName,
            format = expectedFormat,
            scope = scope,
            bytesWritten = bytesWritten,
            verifiedJsonValid = true,
            verifiedStructureValid = structureOk,
            verifiedMetadataValid = metaOk,
            verifiedEntryCount = reparsed.entriesInOrder.size,
            expectedEntryCount = expectedEntryCount,
            verifiedValuesMatched = matchedChecked,
            verifiedValuesTotal = totalChecked,
            verifiedQeOverridesPreserved = qeOk,
            durationMs = durationMs,
            exportedAt = System.currentTimeMillis(),
            summaryMessage = msg
        )
    }

    fun suggestExportFileName(backup: StudioBackupDocument?, format: StudioBackupFormat, scope: StudioExportScope): String {
        val rawBase = (backup?.fileName ?: "metatools_backup")
            .substringBeforeLast('.')
            .replace(Regex("""[^A-Za-z0-9._-]"""), "_")
            .take(40)
            .ifEmpty { "metatools_backup" }
        val suffix = if (scope == StudioExportScope.SELECTED_ENTRIES_ONLY) "selected" else "updated"
        val stamp = java.text.SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(java.util.Date())
        return "${rawBase}_${suffix}_${stamp}.${format.defaultExtension}"
    }

    // -------------------------------------------------------------------------
    // Synthetic Large-Dataset Generator (In-App Benchmark & Automated Tests)
    // -------------------------------------------------------------------------

    fun generateSyntheticBenchmarkData(flagCount: Int, subsPerFlag: Int = 3): SyntheticBenchmarkDataset {
        val prefixes = arrayOf("ig_android_reels", "ig_stories", "ig_direct", "ig_feed", "ig_camera", "ig_explore", "ig_clips", "ig_profile")
        val baseList = ArrayList<UniversalFlag>(flagCount)
        val targetList = ArrayList<UniversalFlag>(flagCount + flagCount / 10)
        val backupSb = StringBuilder(flagCount * 52)
        backupSb.append("""{"manifest_version":2,"info":{"id":"bench","name":"Benchmark","version":"1.0"},"backup":{"_qe_overrides_":{"qe_keep":[1,2,3]}""")

        val removedStep = 50
        val updatedStep = 10
        val codeChangeStep = 100
        var totalTargetSubs = 0

        for (i in 0 until flagCount) {
            val code = (100_000 + i).toString()
            val prefix = prefixes[i % prefixes.size]
            val name = "${prefix}_feature_$i"
            val cat = MetaConfigParser.detectCategory(name)
            val baseSubs = ArrayList<SubFlag>(subsPerFlag)
            for (s in 0 until subsPerFlag) {
                baseSubs.add(SubFlag(s.toString(), "param_${s}_$i", code, name, cat))
            }
            baseList.add(UniversalFlag(code, name, baseSubs, cat, "$code:$name"))

            if (i % 3 == 0) {
                backupSb.append(",\"").append(code).append(":\":[\"0: : ")
                backupSb.append(if (i % 2 == 0) "true" else "false")
                backupSb.append("\",\"1: : ").append(i % 100).append("\"]")
            }

            when {
                i % removedStep == 0 -> Unit // removed
                i % codeChangeStep == 7 -> {
                    val newCode = (900_000 + i).toString()
                    val tSubs = baseSubs.map { it.copy(parentFlagCode = newCode) }
                    targetList.add(UniversalFlag(newCode, name, tSubs, cat, "$newCode:$name"))
                    totalTargetSubs += tSubs.size
                }
                i % updatedStep == 0 -> {
                    val tSubs = ArrayList(baseSubs)
                    tSubs.add(SubFlag(subsPerFlag.toString(), "new_param_$i", code, name, cat))
                    targetList.add(UniversalFlag(code, name, tSubs, cat, "$code:$name"))
                    totalTargetSubs += tSubs.size
                }
                else -> {
                    targetList.add(UniversalFlag(code, name, baseSubs, cat, "$code:$name"))
                    totalTargetSubs += baseSubs.size
                }
            }
        }
        val newExtras = max(1, flagCount / 10)
        for (j in 0 until newExtras) {
            val code = (500_000 + j).toString()
            val name = "${prefixes[j % prefixes.size]}_new_rollout_$j"
            val cat = MetaConfigParser.detectCategory(name)
            val subs = List(subsPerFlag) { s -> SubFlag(s.toString(), "enable_sub_$s", code, name, cat) }
            targetList.add(UniversalFlag(code, name, subs, cat, "$code:$name"))
            totalTargetSubs += subs.size
        }
        backupSb.append("}}")

        fun wrapBundle(id: String, name: String, list: List<UniversalFlag>, subTotal: Int): ParsedMappingBundle {
            val report = com.example.model.MappingValidationReport(
                isValid = true,
                formatKind = com.example.model.MappingFormatKind.COLON_STRING_ARRAY,
                totalRawEntries = list.size,
                validUniversalCount = list.size,
                totalSubFlagCount = subTotal,
                invalidEntryCount = 0,
                emptyParameterCount = 0,
                duplicateUniversalCodeCount = 0,
                duplicateUniversalNameCount = 0,
                duplicateSubFlagCount = 0,
                orphanedSubFlagCount = 0,
                nonNumericCodeCount = 0,
                parentChildValid = true,
                detectedVersion = null
            )
            return ParsedMappingBundle(
                id = id,
                displayName = name,
                originKind = MappingOriginKind.BUILT_IN,
                formatKind = com.example.model.MappingFormatKind.COLON_STRING_ARRAY,
                byteSize = list.size * 48L,
                sha256 = id,
                importedAt = System.currentTimeMillis(),
                detectedVersion = null,
                flags = list,
                validation = report,
                duplicateUniversalCodes = emptySet(),
                duplicateUniversalNames = emptySet(),
                duplicateSubKeys = emptySet(),
                orphanedSubEntries = emptyList(),
                emptyParamUniversalCodes = emptySet(),
                invalidRawSamples = emptyList(),
                parseDurationMs = 0L
            )
        }
        return SyntheticBenchmarkDataset(
            baseline = wrapBundle("bench_base_$flagCount", "Synthetic Base ($flagCount)", baseList, flagCount * subsPerFlag),
            target = wrapBundle("bench_target_$flagCount", "Synthetic New (${targetList.size})", targetList, totalTargetSubs),
            backupJson = backupSb.toString(),
            flagCount = flagCount,
            subFlagCount = totalTargetSubs
        )
    }

    // -------------------------------------------------------------------------
    // Internal Slot Reading & Delimiter Parsers
    // -------------------------------------------------------------------------

    private fun readBackupSlot(
        rawKey: String,
        orderIndex: Int,
        reader: JsonReader,
        keyStyleVotes: IntArray,
        subStyleVotes: IntArray
    ): StudioBackupEntrySlot {
        val isQe = rawKey == "_qe_overrides_" || rawKey == "qe_overrides"
        if (isQe || reader.peek() != JsonReader.Token.BEGIN_ARRAY) {
            return StudioBackupEntrySlot(
                rawKey = rawKey,
                orderIndex = orderIndex,
                isFlagArray = false,
                isQeOverrides = isQe,
                rawNonArrayJson = StreamingJsonIo.readCurrentValueAsRawJson(reader)
            )
        }
        val (uCode, embName, detectedKeyStyle) = parseUniversalKeyWithStyle(rawKey)
        keyStyleVotes[detectedKeyStyle.ordinal]++
        val subs = ArrayList<StudioBackupSubRecord>(4)
        var subIdx = 0
        reader.beginArray()
        while (reader.hasNext()) {
            val slotKey = "$rawKey\u0000$orderIndex\u0000$subIdx"
            if (reader.peek() == JsonReader.Token.STRING) {
                val raw = reader.nextString()
                subs.add(parseSubStringRecord(slotKey, subIdx, raw, subStyleVotes))
            } else {
                val rawJson = StreamingJsonIo.readCurrentValueAsRawJson(reader)
                subs.add(
                    StudioBackupSubRecord(
                        slotKey = slotKey,
                        indexInArray = subIdx,
                        isRawJsonElement = true,
                        rawElement = rawJson,
                        subCode = "",
                        embeddedSubName = null,
                        prefixBeforeValue = "",
                        originalValue = StudioTypedValue(StudioValueType.RAW_JSON, rawJson)
                    )
                )
            }
            subIdx++
        }
        reader.endArray()
        return StudioBackupEntrySlot(
            rawKey = rawKey,
            orderIndex = orderIndex,
            isFlagArray = true,
            isQeOverrides = false,
            universalCode = uCode,
            embeddedUniversalName = embName,
            subRecords = subs
        )
    }

    private fun splitUniversalKey(rawKey: String): Pair<String, String?> {
        val (code, name, _) = parseUniversalKeyWithStyle(rawKey)
        return code to name
    }

    private fun parseUniversalKeyWithStyle(rawKey: String): Triple<String, String?, BackupKeyStyle> {
        val colon = rawKey.indexOf(':')
        return when {
            colon < 0 -> Triple(rawKey.trim(), null, BackupKeyStyle.CODE_ONLY)
            colon == rawKey.lastIndex -> Triple(rawKey.substring(0, colon).trim(), null, BackupKeyStyle.CODE_WITH_COLON)
            else -> {
                val code = rawKey.substring(0, colon).trim()
                val rest = rawKey.substring(colon + 1).trim()
                if (rest.isEmpty()) Triple(code, null, BackupKeyStyle.CODE_WITH_COLON)
                else Triple(code, rest, BackupKeyStyle.CODE_AND_NAME)
            }
        }
    }

    private fun parseSubStringRecord(
        slotKey: String,
        indexInArray: Int,
        raw: String,
        subStyleVotes: IntArray
    ): StudioBackupSubRecord {
        // Check double-colon delimiter ": :" first (handles "4: : true", "4: :true", "4:sub_name: : true", "4: : https://...")
        val dblColonIdx = raw.indexOf(": :")
        if (dblColonIdx > 0) {
            val left = raw.substring(0, dblColonIdx)
            val afterDbl = dblColonIdx + 3
            val hasTrailingSpace = afterDbl < raw.length && raw[afterDbl] == ' '
            val valueStart = if (hasTrailingSpace) afterDbl + 1 else afterDbl
            val prefix = raw.substring(0, valueStart)
            val valuePart = if (valueStart <= raw.length) raw.substring(valueStart) else ""
            val innerColon = left.indexOf(':')
            val subCode: String
            val subName: String?
            if (innerColon >= 0) {
                subCode = left.substring(0, innerColon).trim()
                subName = left.substring(innerColon + 1).trim().ifEmpty { null }
                subStyleVotes[BackupSubStyle.NAME_DOUBLE_COLON_SPACE.ordinal]++
            } else {
                subCode = left.trim()
                subName = null
                val style = if (hasTrailingSpace) BackupSubStyle.CODE_DOUBLE_COLON_SPACE else BackupSubStyle.CODE_DOUBLE_COLON_TIGHT
                subStyleVotes[style.ordinal]++
            }
            return StudioBackupSubRecord(
                slotKey = slotKey,
                indexInArray = indexInArray,
                isRawJsonElement = false,
                rawElement = raw,
                subCode = subCode,
                embeddedSubName = subName,
                prefixBeforeValue = prefix,
                originalValue = parseTypedValueToken(valuePart)
            )
        }

        val firstColon = raw.indexOf(':')
        if (firstColon <= 0) {
            return StudioBackupSubRecord(
                slotKey = slotKey,
                indexInArray = indexInArray,
                isRawJsonElement = false,
                rawElement = raw,
                subCode = "",
                embeddedSubName = null,
                prefixBeforeValue = "",
                originalValue = StudioTypedValue.ofString(raw),
                hasMalformedDelimiter = true
            )
        }
        val subCode = raw.substring(0, firstColon).trim()
        val secondColon = raw.indexOf(':', firstColon + 1)
        if (secondColon > firstColon + 1) {
            val mid = raw.substring(firstColon + 1, secondColon).trim()
            val afterSecond = secondColon + 1
            val looksLikeIdentifier = mid.isNotEmpty() && !mid.contains(' ') && !mid.startsWith("http", ignoreCase = true)
            if (looksLikeIdentifier) {
                val valStart = if (afterSecond < raw.length && raw[afterSecond] == ' ') afterSecond + 1 else afterSecond
                subStyleVotes[BackupSubStyle.NAME_SINGLE_COLON_SPACE.ordinal]++
                return StudioBackupSubRecord(
                    slotKey = slotKey,
                    indexInArray = indexInArray,
                    isRawJsonElement = false,
                    rawElement = raw,
                    subCode = subCode,
                    embeddedSubName = mid,
                    prefixBeforeValue = raw.substring(0, valStart),
                    originalValue = parseTypedValueToken(raw.substring(valStart))
                )
            }
        }
        val afterFirst = firstColon + 1
        val valStart = if (afterFirst < raw.length && raw[afterFirst] == ' ') afterFirst + 1 else afterFirst
        subStyleVotes[BackupSubStyle.CODE_SINGLE_COLON.ordinal]++
        return StudioBackupSubRecord(
            slotKey = slotKey,
            indexInArray = indexInArray,
            isRawJsonElement = false,
            rawElement = raw,
            subCode = subCode,
            embeddedSubName = null,
            prefixBeforeValue = raw.substring(0, valStart),
            originalValue = parseTypedValueToken(raw.substring(valStart))
        )
    }

    private fun serializeSlotValueToRawJson(slot: StudioBackupEntrySlot): String {
        if (!slot.isFlagArray) return slot.rawNonArrayJson ?: "null"
        val buf = Buffer()
        val w = JsonWriter.of(buf).apply { serializeNulls = true }
        w.beginArray()
        for (sr in slot.subRecords) {
            if (sr.isRawJsonElement) StreamingJsonIo.writeRawJsonValue(w, sr.rawElement) else w.value(sr.rawElement)
        }
        w.endArray()
        w.flush()
        return buf.readUtf8()
    }

    private fun pickWinningKeyStyle(votes: IntArray): BackupKeyStyle {
        var best = 0
        for (i in votes.indices) {
            if (votes[i] > votes[best]) best = i
        }
        return if (votes[best] == 0) BackupKeyStyle.CODE_WITH_COLON else BackupKeyStyle.entries[best]
    }

    private fun pickWinningSubStyle(votes: IntArray): BackupSubStyle {
        var best = 0
        for (i in votes.indices) {
            if (votes[i] > votes[best]) best = i
        }
        return if (votes[best] == 0) BackupSubStyle.CODE_DOUBLE_COLON_SPACE else BackupSubStyle.entries[best]
    }

    private fun resolveSelectedUniversalCodes(comparison: StudioComparisonResult?, keys: Set<String>): Set<String> {
        if (comparison == null || keys.isEmpty()) return emptySet()
        return keys.mapNotNullTo(HashSet(keys.size)) { comparison.universalByKey[it]?.code }
    }

    private fun resolveSelectedCodePairs(comparison: StudioComparisonResult?, subKeys: Set<String>): Set<String> {
        if (comparison == null || subKeys.isEmpty()) return emptySet()
        val out = HashSet<String>(subKeys.size)
        for (d in comparison.universalDiffs) {
            for (sf in d.subFlags) {
                if (sf.key in subKeys) out.add(codePairKey(d.code, sf.code))
            }
        }
        return out
    }

    private fun buildInvalidBackupDoc(
        fileName: String,
        internalCopyFileName: String?,
        uriString: String?,
        byteSize: Long,
        sha256: String,
        summary: String,
        line: Int? = null,
        column: Int? = null,
        startNs: Long
    ): StudioBackupDocument {
        val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(0L)
        return StudioBackupDocument(
            id = "bkp_err_${UUID.randomUUID().toString().take(8)}",
            fileName = fileName,
            internalCopyFileName = internalCopyFileName,
            uriString = uriString,
            importedAt = System.currentTimeMillis(),
            detectedFormat = StudioBackupFormat.STANDARD_JSON,
            keyStyle = BackupKeyStyle.CODE_WITH_COLON,
            subStyle = BackupSubStyle.CODE_DOUBLE_COLON_SPACE,
            metadata = StudioBackupMetadata(),
            entriesInOrder = emptyList(),
            flagIndicesByUniversalCode = emptyMap(),
            flagIndicesByNameLower = emptyMap(),
            subRecordBySlotKey = emptyMap(),
            subSlotKeysByCodePair = emptyMap(),
            duplicateUniversalKeys = emptyList(),
            duplicateSubPairs = emptyList(),
            conflictingSubValuePairs = emptyList(),
            validation = StudioBackupValidationReport(
                isValid = false,
                detectedFormat = StudioBackupFormat.STANDARD_JSON,
                byteSize = byteSize,
                sha256 = sha256,
                totalEntryCount = 0,
                universalFlagCount = 0,
                subFlagCount = 0,
                hasQeOverrides = false,
                unknownKeyCount = 0,
                duplicateUniversalKeyCount = 0,
                duplicateSubCodeCount = 0,
                emptyParameterListCount = 0,
                nonStringArrayElementCount = 0,
                malformedEntryCount = 0,
                lineError = line,
                columnError = column,
                errorSummary = summary,
                issues = listOf(MappingIssueItem(IssueSeverity.CRITICAL, "BACKUP_PARSE_ERROR", summary))
            ),
            parseDurationMs = elapsedMs
        )
    }

    private fun extractLineCol(message: String?): Pair<Int?, Int?> {
        if (message.isNullOrBlank()) return null to null
        val l = Regex("""(?i)line\s+(\d+)""").find(message)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val c = Regex("""(?i)col(?:umn)?\s+(\d+)""").find(message)?.groupValues?.getOrNull(1)?.toIntOrNull()
        return l to c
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
