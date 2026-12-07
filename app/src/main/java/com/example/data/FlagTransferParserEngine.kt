package com.example.data

import com.example.model.ParsedTransferFile
import com.example.model.TransferFileFormat
import com.example.model.TransferFileMetadata
import com.example.model.TransferSubFlag
import com.example.model.TransferUniversalFlag
import com.example.model.UniversalFlag
import com.squareup.moshi.JsonReader
import okio.Buffer
import okio.BufferedSink
import okio.BufferedSource
import okio.HashingSource
import okio.buffer
import okio.source
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.Locale

object FlagTransferParserEngine {

    fun parseJsonString(
        rawJson: String,
        fileName: String,
        mappingFlags: List<UniversalFlag>,
        uriString: String? = null,
        lastModifiedMillis: Long? = null
    ): Result<ParsedTransferFile> {
        val bytes = rawJson.toByteArray(Charsets.UTF_8)
        return parseStream(
            inputStream = ByteArrayInputStream(bytes),
            fileName = fileName,
            mappingFlags = mappingFlags,
            knownByteSize = bytes.size.toLong(),
            uriString = uriString,
            lastModifiedMillis = lastModifiedMillis
        )
    }

    fun parseStream(
        inputStream: InputStream,
        fileName: String,
        mappingFlags: List<UniversalFlag>,
        knownByteSize: Long = -1L,
        uriString: String? = null,
        lastModifiedMillis: Long? = null,
        mappingIndex: MappingIndex? = null
    ): Result<ParsedTransferFile> {
        return try {
            val startNs = System.nanoTime()
            val counting = CountingOkioSource(inputStream.source())
            val hashing = okio.HashingSource.sha256(counting)
            val bufferedSource = hashing.buffer()

            val mappingByCode: Map<String, UniversalFlag>
            val mappingByName: Map<String, UniversalFlag>
            if (mappingIndex != null && mappingIndex.flags === mappingFlags) {
                mappingByCode = mappingIndex.universalByCode
                mappingByName = mappingIndex.universalByName
            } else {
                val byCode = HashMap<String, UniversalFlag>(mappingFlags.size.coerceAtLeast(16))
                val byName = HashMap<String, UniversalFlag>(mappingFlags.size.coerceAtLeast(16))
                for (mf in mappingFlags) {
                    val c = mf.code.trim()
                    if (c.isNotEmpty() && !byCode.containsKey(c)) byCode[c] = mf
                    val n = mf.name.trim()
                    if (n.isNotEmpty() && !byName.containsKey(n)) byName[n] = mf
                }
                mappingByCode = byCode
                mappingByName = byName
            }

            val parsed = bufferedSource.use { src ->
                val reader = JsonReader.of(src)
                reader.isLenient = true
                if (!src.request(1L) && counting.bytesReadCount == 0L) {
                    return Result.failure(IllegalArgumentException("Selected file is empty."))
                }
                val rootToken = reader.peek()
                when (rootToken) {
                    JsonReader.Token.BEGIN_ARRAY -> parseMappingArrayStream(
                        reader = reader,
                        fileName = fileName,
                        fileSizeBytes = knownByteSize,
                        uriString = uriString,
                        lastModifiedMillis = lastModifiedMillis,
                        checksum = "",
                        mappingByCode = mappingByCode,
                        mappingByName = mappingByName
                    )
                    JsonReader.Token.BEGIN_OBJECT -> parseJsonObjectStreamingReader(
                        reader = reader,
                        fileName = fileName,
                        fileSizeBytes = knownByteSize,
                        uriString = uriString,
                        lastModifiedMillis = lastModifiedMillis,
                        checksum = "",
                        mappingByCode = mappingByCode,
                        mappingByName = mappingByName
                    )
                    else -> return Result.failure(
                        IllegalArgumentException("Unsupported JSON root type ($rootToken). Expected JSON array or object.")
                    )
                }
            }

            val actualSize = if (knownByteSize >= 0L) knownByteSize else counting.bytesReadCount
            val shaShort = hashing.hash.hex().take(12)
            val finalized = parsed.copy(
                metadata = parsed.metadata.copy(
                    fileSizeBytes = actualSize,
                    checksum = shaShort
                )
            )
            val durationMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(0L)
            com.example.data.perf.PerformanceDiagnosticsManager.recordTiming(
                toolId = "flag_transfer",
                stage = com.example.data.perf.ProcessingStage.PARSING_JSON,
                durationMs = durationMs,
                itemCount = finalized.flags.size,
                byteSize = actualSize
            )
            com.example.data.perf.PerformanceDiagnosticsManager.recordFileMetrics(
                actualSize,
                finalized.metadata.totalUniversalFlags,
                finalized.metadata.totalSubFlags
            )
            Result.success(finalized)
        } catch (oom: OutOfMemoryError) {
            com.example.data.perf.PerformanceDiagnosticsManager.recordFailure(
                "flag_transfer", com.example.data.perf.ProcessingStage.PARSING_JSON, oom
            )
            Result.failure(IllegalStateException("File exceeds available device memory. Close background apps or split the file."))
        } catch (e: Exception) {
            com.example.data.perf.PerformanceDiagnosticsManager.recordFailure(
                "flag_transfer", com.example.data.perf.ProcessingStage.PARSING_JSON, e
            )
            Result.failure(IllegalArgumentException("Failed to parse JSON: ${e.message ?: "Malformed JSON"}"))
        }
    }

    private fun parseMappingArrayStream(
        reader: JsonReader,
        fileName: String,
        fileSizeBytes: Long,
        uriString: String?,
        lastModifiedMillis: Long?,
        checksum: String,
        mappingByCode: Map<String, UniversalFlag>,
        mappingByName: Map<String, UniversalFlag>
    ): ParsedTransferFile {
        val flags = ArrayList<TransferUniversalFlag>(1024)
        val warnings = ArrayList<String>()
        val seenKeys = HashSet<String>(1024)

        var seq = 0
        var totalSub = 0
        var unknownCount = 0
        var dupCount = 0
        var emptySubCount = 0

        reader.beginArray()
        while (reader.hasNext()) {
            val token = reader.peek()
            if (token != JsonReader.Token.STRING) {
                reader.skipValue()
                warnings.add("Skipped non-string entry near index ${seq + 1}")
                continue
            }
            val rawEntry = reader.nextString().trim()
            if (rawEntry.isEmpty()) {
                warnings.add("Skipped blank string entry near index ${seq + 1}")
                continue
            }

            seq++
            val parsed = parseMappingLine(
                rawEntry = rawEntry,
                sequenceNumber = seq,
                mappingByCode = mappingByCode,
                mappingByName = mappingByName
            )
            if (parsed.isUnknown) unknownCount++
            if (parsed.subFlags.isEmpty()) emptySubCount++
            totalSub += parsed.subFlags.size

            val dupSig = if (parsed.code.isNotBlank()) "C:${parsed.code}" else "N:${parsed.name}"
            if (!seenKeys.add(dupSig)) {
                dupCount++
            }
            flags.add(parsed)
        }
        reader.endArray()

        val summary = buildString {
            append("Valid Mapping Array (${flags.size} flags)")
            if (dupCount > 0) append(" • $dupCount duplicates")
            if (unknownCount > 0) append(" • $unknownCount unknown")
        }

        val metadata = TransferFileMetadata(
            fileName = fileName,
            uriString = uriString,
            fileSizeBytes = fileSizeBytes,
            lastModifiedMillis = lastModifiedMillis,
            format = TransferFileFormat.MAPPING_ARRAY,
            totalUniversalFlags = flags.size,
            totalSubFlags = totalSub,
            isValid = true,
            validationSummary = summary,
            validationWarnings = warnings.take(50),
            unknownEntriesCount = unknownCount,
            duplicateEntriesCount = dupCount,
            emptySubFlagEntriesCount = emptySubCount,
            checksum = checksum
        )
        return ParsedTransferFile(metadata = metadata, flags = flags)
    }

    private fun parseMappingLine(
        rawEntry: String,
        sequenceNumber: Int,
        mappingByCode: Map<String, UniversalFlag>,
        mappingByName: Map<String, UniversalFlag>
    ): TransferUniversalFlag {
        val parts = rawEntry.split(':')
        val rawFirst = parts.getOrNull(0)?.trim().orEmpty()
        val rawSecond = parts.getOrNull(1)?.trim().orEmpty()

        val firstIsNumeric = rawFirst.isNotEmpty() && rawFirst.all { it.isDigit() }
        val resolvedFromDb = when {
            rawFirst.isNotEmpty() && mappingByCode.containsKey(rawFirst) -> mappingByCode[rawFirst]
            rawSecond.isNotEmpty() && mappingByName.containsKey(rawSecond) -> mappingByName[rawSecond]
            !firstIsNumeric && rawFirst.isNotEmpty() && mappingByName.containsKey(rawFirst) -> mappingByName[rawFirst]
            else -> null
        }

        val code: String
        val name: String
        val isUnknown: Boolean

        if (parts.size == 1) {
            if (firstIsNumeric) {
                code = rawFirst
                name = resolvedFromDb?.name ?: "Unknown ($rawFirst)"
                isUnknown = resolvedFromDb == null
            } else {
                code = resolvedFromDb?.code ?: ""
                name = rawFirst
                isUnknown = resolvedFromDb == null
            }
        } else {
            code = if (rawFirst.isNotEmpty()) rawFirst else (resolvedFromDb?.code ?: "")
            if (rawSecond.isNotEmpty()) {
                name = rawSecond
                isUnknown = false
            } else if (resolvedFromDb != null) {
                name = resolvedFromDb.name
                isUnknown = false
            } else {
                name = if (code.isNotEmpty()) "Unknown ($code)" else "Unknown"
                isUnknown = true
            }
        }

        val category = when {
            resolvedFromDb != null -> resolvedFromDb.category
            !isUnknown && name.isNotBlank() -> MetaConfigParser.detectCategory(name)
            else -> "Other"
        }

        val subMapByCode = resolvedFromDb?.subFlags?.associateBy { it.code.trim() }.orEmpty()
        val subMapByName = resolvedFromDb?.subFlags?.associateBy { it.name.trim() }.orEmpty()

        val subFlags = ArrayList<TransferSubFlag>()
        var idx = 2
        var subNumber = 0
        while (idx < parts.size) {
            val sCodeRaw = parts[idx].trim()
            val sNameRaw = if (idx + 1 < parts.size) parts[idx + 1].trim() else ""
            if (sCodeRaw.isNotEmpty() || sNameRaw.isNotEmpty()) {
                subNumber++
                val mappedSub = subMapByCode[sCodeRaw] ?: subMapByName[sNameRaw]
                val finalSubCode = sCodeRaw.ifEmpty { mappedSub?.code ?: "" }
                val finalSubName = when {
                    sNameRaw.isNotEmpty() -> sNameRaw
                    mappedSub != null -> mappedSub.name
                    finalSubCode.isNotEmpty() -> "Unknown Subflag ($finalSubCode)"
                    else -> "Unknown Subflag"
                }
                val subUnknown = sNameRaw.isEmpty() && mappedSub == null
                subFlags.add(
                    TransferSubFlag(
                        number = subNumber,
                        code = finalSubCode,
                        name = finalSubName,
                        originalCode = sCodeRaw,
                        originalName = sNameRaw,
                        isUnknown = subUnknown,
                        rawEntryString = if (sNameRaw.isNotEmpty()) "$finalSubCode:$finalSubName" else finalSubCode
                    )
                )
            }
            idx += 2
        }

        return TransferUniversalFlag(
            sequenceNumber = sequenceNumber,
            code = code,
            name = name,
            originalCode = rawFirst,
            originalName = rawSecond,
            category = category,
            isUnknown = isUnknown,
            rawEntryString = rawEntry,
            subFlags = subFlags,
            originalSubFlags = subFlags
        )
    }

    private fun parseJsonObjectStreamingReader(
        reader: JsonReader,
        fileName: String,
        fileSizeBytes: Long,
        uriString: String?,
        lastModifiedMillis: Long?,
        checksum: String,
        mappingByCode: Map<String, UniversalFlag>,
        mappingByName: Map<String, UniversalFlag>
    ): ParsedTransferFile {
        var isIbackup = false
        val rootHeaderRaw = LinkedHashMap<String, String>()
        val rootPreservedEntries = LinkedHashMap<String, String>()
        val rootFlags = ArrayList<TransferUniversalFlag>(256)
        val rootWarnings = ArrayList<String>()
        val rootSeenKeys = HashSet<String>(256)

        var rootSeq = 0
        var rootTotalSub = 0
        var rootUnknownCount = 0
        var rootDupCount = 0
        var rootEmptySubCount = 0

        var backupFlags: ArrayList<TransferUniversalFlag>? = null
        var backupPreservedEntries: LinkedHashMap<String, String>? = null
        var backupWarnings: ArrayList<String>? = null
        var backupTotalSub = 0
        var backupUnknownCount = 0
        var backupDupCount = 0
        var backupEmptySubCount = 0

        reader.beginObject()
        while (reader.hasNext()) {
            val rawKey = reader.nextName()
            val peek = reader.peek()
            if (rawKey == "backup" && peek == JsonReader.Token.BEGIN_OBJECT) {
                isIbackup = true
                val bPreserved = LinkedHashMap<String, String>()
                val bFlags = ArrayList<TransferUniversalFlag>(512)
                val bWarnings = ArrayList<String>()
                val bSeen = HashSet<String>(512)
                var bSeq = 0
                var bSub = 0
                var bUnk = 0
                var bDup = 0
                var bEmp = 0

                reader.beginObject()
                while (reader.hasNext()) {
                    val bKey = reader.nextName()
                    val bPeek = reader.peek()
                    if (bKey == "_qe_overrides_" || bKey == "qe_overrides" || bPeek != JsonReader.Token.BEGIN_ARRAY) {
                        bPreserved[bKey] = StreamingJsonIo.readCurrentValueAsRawJson(reader)
                        continue
                    }
                    bSeq++
                    val parsedFlag = parseOverridesEntryStreaming(
                        reader = reader,
                        rawKey = bKey,
                        seq = bSeq,
                        mappingByCode = mappingByCode,
                        mappingByName = mappingByName
                    )
                    if (parsedFlag.isUnknown) bUnk++
                    if (parsedFlag.subFlags.isEmpty()) bEmp++
                    bSub += parsedFlag.subFlags.size
                    val sig = if (parsedFlag.code.isNotBlank()) "C:${parsedFlag.code}" else "N:${parsedFlag.name}"
                    if (!bSeen.add(sig)) bDup++
                    bFlags.add(parsedFlag)
                }
                reader.endObject()

                backupFlags = bFlags
                backupPreservedEntries = bPreserved
                backupWarnings = bWarnings
                backupTotalSub = bSub
                backupUnknownCount = bUnk
                backupDupCount = bDup
                backupEmptySubCount = bEmp
            } else if (rawKey == "_qe_overrides_" || rawKey == "qe_overrides" || peek != JsonReader.Token.BEGIN_ARRAY) {
                val rawFragment = StreamingJsonIo.readCurrentValueAsRawJson(reader)
                rootHeaderRaw[rawKey] = rawFragment
                rootPreservedEntries[rawKey] = rawFragment
            } else {
                rootSeq++
                val parsedFlag = parseOverridesEntryStreaming(
                    reader = reader,
                    rawKey = rawKey,
                    seq = rootSeq,
                    mappingByCode = mappingByCode,
                    mappingByName = mappingByName
                )
                if (parsedFlag.isUnknown) rootUnknownCount++
                if (parsedFlag.subFlags.isEmpty()) rootEmptySubCount++
                rootTotalSub += parsedFlag.subFlags.size
                val sig = if (parsedFlag.code.isNotBlank()) "C:${parsedFlag.code}" else "N:${parsedFlag.name}"
                if (!rootSeenKeys.add(sig)) rootDupCount++
                rootFlags.add(parsedFlag)
            }
        }
        reader.endObject()

        val format = if (isIbackup) TransferFileFormat.IBACKUP_ENVELOPE else TransferFileFormat.JSON_OVERRIDES
        val finalFlags = backupFlags ?: rootFlags
        val finalPreserved = backupPreservedEntries ?: rootPreservedEntries
        val finalWarnings = backupWarnings ?: rootWarnings
        val finalSub = if (isIbackup) backupTotalSub else rootTotalSub
        val finalUnk = if (isIbackup) backupUnknownCount else rootUnknownCount
        val finalDup = if (isIbackup) backupDupCount else rootDupCount
        val finalEmp = if (isIbackup) backupEmptySubCount else rootEmptySubCount

        val envelopeHeaderJson = if (isIbackup) {
            val hdrBuf = Buffer()
            val hdrWriter = StreamingJsonIo.createJsonWriter(hdrBuf, pretty = false)
            hdrWriter.beginObject()
            for ((hk, hvRaw) in rootHeaderRaw) {
                hdrWriter.name(hk)
                StreamingJsonIo.writeRawJsonValue(hdrWriter, hvRaw)
            }
            hdrWriter.endObject()
            hdrWriter.flush()
            hdrBuf.readUtf8()
        } else null

        val summary = buildString {
            append("Valid ${format.label} (${finalFlags.size} flags)")
            if (finalDup > 0) append(" • $finalDup duplicates")
            if (finalUnk > 0) append(" • $finalUnk unknown")
        }

        val metadata = TransferFileMetadata(
            fileName = fileName,
            uriString = uriString,
            fileSizeBytes = fileSizeBytes,
            lastModifiedMillis = lastModifiedMillis,
            format = format,
            totalUniversalFlags = finalFlags.size,
            totalSubFlags = finalSub,
            isValid = true,
            validationSummary = summary,
            validationWarnings = finalWarnings.take(50),
            unknownEntriesCount = finalUnk,
            duplicateEntriesCount = finalDup,
            emptySubFlagEntriesCount = finalEmp,
            checksum = checksum,
            envelopeHeaderJson = envelopeHeaderJson,
            preservedExtraEntries = finalPreserved
        )
        return ParsedTransferFile(metadata = metadata, flags = finalFlags)
    }

    private fun parseOverridesEntryStreaming(
        reader: JsonReader,
        rawKey: String,
        seq: Int,
        mappingByCode: Map<String, UniversalFlag>,
        mappingByName: Map<String, UniversalFlag>
    ): TransferUniversalFlag {
        val cleanKey = rawKey.trim()
        val keyParts = cleanKey.split(':')
        val leftPart = keyParts.getOrNull(0)?.trim().orEmpty()
        val rightPart = keyParts.getOrNull(1)?.trim().orEmpty()
        val leftIsNumeric = leftPart.isNotEmpty() && leftPart.all { it.isDigit() }

        val resolvedUniversal = when {
            leftIsNumeric && mappingByCode.containsKey(leftPart) -> mappingByCode[leftPart]
            rightPart.isNotEmpty() && mappingByName.containsKey(rightPart) -> mappingByName[rightPart]
            !leftIsNumeric && leftPart.isNotEmpty() && mappingByName.containsKey(leftPart) -> mappingByName[leftPart]
            else -> null
        }

        val universalCode = when {
            leftIsNumeric -> leftPart
            resolvedUniversal != null -> resolvedUniversal.code
            else -> ""
        }
        val universalName = when {
            rightPart.isNotEmpty() -> rightPart
            !leftIsNumeric && leftPart.isNotEmpty() -> leftPart
            resolvedUniversal != null -> resolvedUniversal.name
            universalCode.isNotEmpty() -> "Unknown ($universalCode)"
            else -> "Unknown"
        }
        val isUniversalUnknown = (rightPart.isEmpty() && leftIsNumeric && resolvedUniversal == null) ||
            (!leftIsNumeric && resolvedUniversal == null && universalCode.isEmpty())

        val category = when {
            resolvedUniversal != null -> resolvedUniversal.category
            universalName.isNotBlank() && !universalName.startsWith("Unknown") -> MetaConfigParser.detectCategory(universalName)
            else -> "Other"
        }

        val resolvedSubs = resolvedUniversal?.subFlags.orEmpty()
        val subMapByCode = if (resolvedSubs.isNotEmpty()) resolvedSubs.associateBy { it.code.trim() } else emptyMap()
        val subMapByName = if (resolvedSubs.isNotEmpty()) resolvedSubs.associateBy { it.name.trim() } else emptyMap()

        val subFlags = ArrayList<TransferSubFlag>(4)
        reader.beginArray()
        while (reader.hasNext()) {
            val rawSubEntry = when (reader.peek()) {
                JsonReader.Token.STRING -> reader.nextString().trim()
                JsonReader.Token.NULL -> {
                    reader.nextNull<Any?>()
                    ""
                }
                JsonReader.Token.NUMBER, JsonReader.Token.BOOLEAN -> reader.nextString().trim()
                else -> {
                    reader.skipValue()
                    ""
                }
            }
            if (rawSubEntry.isEmpty()) continue
            val subParts = rawSubEntry.split(':')
            val sLeft = subParts.getOrNull(0)?.trim().orEmpty()
            val sLeftIsNum = sLeft.isNotEmpty() && sLeft.all { it.isDigit() }
            val suffix = if (subParts.size > 1) ":" + subParts.drop(1).joinToString(":") else null

            val mappedSub = when {
                sLeftIsNum -> subMapByCode[sLeft]
                sLeft.isNotEmpty() -> subMapByName[sLeft]
                else -> null
            }

            val subCode = if (sLeftIsNum) sLeft else (mappedSub?.code ?: "")
            val subName = when {
                !sLeftIsNum && sLeft.isNotEmpty() -> sLeft
                mappedSub != null -> mappedSub.name
                subCode.isNotEmpty() -> "Unknown Subflag ($subCode)"
                else -> "Unknown Subflag"
            }
            val isSubUnknown = sLeftIsNum && mappedSub == null
            val (subEnabled, subIsBoolean) = parseSubFlagValueState(rawSubEntry, suffix)

            subFlags.add(
                TransferSubFlag(
                    number = subFlags.size + 1,
                    code = subCode,
                    name = subName,
                    originalCode = sLeft,
                    originalName = if (!sLeftIsNum) sLeft else "",
                    isUnknown = isSubUnknown,
                    rawValueSuffix = suffix,
                    rawEntryString = rawSubEntry,
                    isEnabled = subEnabled,
                    isBooleanValue = subIsBoolean
                )
            )
        }
        reader.endArray()

        return TransferUniversalFlag(
            sequenceNumber = seq,
            code = universalCode,
            name = universalName,
            originalCode = universalCode,
            originalName = universalName,
            category = category,
            isUnknown = isUniversalUnknown,
            rawKeyString = rawKey,
            rawEntryString = "",
            subFlags = subFlags,
            originalSubFlags = subFlags
        )
    }

    fun buildMappingLineFromFlag(flag: TransferUniversalFlag): String {
        val codePart = flag.code.trim()
        val namePart = flag.name.trim().let {
            if (flag.isUnknown && it.startsWith("Unknown")) "" else it
        }
        val base = when {
            codePart.isNotEmpty() && namePart.isNotEmpty() -> "$codePart:$namePart"
            codePart.isNotEmpty() -> "$codePart:"
            else -> namePart
        }
        if (flag.subFlags.isEmpty()) {
            return if (!flag.isModified && flag.rawEntryString.isNotBlank() && !flag.rawEntryString.contains(" = ")) {
                flag.rawEntryString
            } else {
                base
            }
        }
        val sb = StringBuilder(base)
        for (sub in flag.subFlags) {
            val sCode = sub.code.trim()
            val sName = sub.name.trim().let {
                if (sub.isUnknown && it.startsWith("Unknown")) "" else it
            }
            sb.append(':').append(sCode).append(':').append(sName)
        }
        return sb.toString()
    }

    fun serializeToJsonString(
        flags: List<TransferUniversalFlag>,
        metadata: TransferFileMetadata,
        pretty: Boolean = true
    ): String {
        val buffer = Buffer()
        writeToSink(buffer, flags, metadata, pretty)
        return buffer.readUtf8()
    }

    fun writeToSink(
        sink: okio.BufferedSink,
        flags: List<TransferUniversalFlag>,
        metadata: TransferFileMetadata,
        pretty: Boolean = true
    ) {
        val startNs = System.nanoTime()
        val writer = StreamingJsonIo.createJsonWriter(sink, pretty)
        when (metadata.format) {
            TransferFileFormat.MAPPING_ARRAY -> {
                writer.beginArray()
                for (flag in flags) {
                    writer.value(buildMappingLineFromFlag(flag))
                }
                writer.endArray()
            }
            TransferFileFormat.JSON_OVERRIDES -> {
                writeOverridesObjectToWriter(writer, flags, metadata.preservedExtraEntries)
            }
            TransferFileFormat.IBACKUP_ENVELOPE -> {
                writer.beginObject()
                var wroteManifest = false
                if (!metadata.envelopeHeaderJson.isNullOrBlank()) {
                    runCatching {
                        val hdrReader = JsonReader.of(Buffer().writeUtf8(metadata.envelopeHeaderJson))
                        hdrReader.isLenient = true
                        hdrReader.beginObject()
                        while (hdrReader.hasNext()) {
                            val hk = hdrReader.nextName()
                            if (hk == "backup") {
                                hdrReader.skipValue()
                            } else {
                                if (hk == "manifest_version") wroteManifest = true
                                writer.name(hk)
                                StreamingJsonIo.copyJsonValue(hdrReader, writer)
                            }
                        }
                        hdrReader.endObject()
                    }
                }
                if (!wroteManifest) {
                    writer.name("manifest_version")
                    writer.value(2L)
                }
                writer.name("backup")
                writeOverridesObjectToWriter(writer, flags, metadata.preservedExtraEntries)
                writer.endObject()
            }
        }
        writer.flush()
        com.example.data.perf.PerformanceDiagnosticsManager.recordTiming(
            toolId = "flag_transfer",
            stage = com.example.data.perf.ProcessingStage.GENERATING_OUTPUT,
            durationMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(0L),
            itemCount = flags.size
        )
    }

    private fun writeOverridesObjectToWriter(
        writer: com.squareup.moshi.JsonWriter,
        flags: List<TransferUniversalFlag>,
        preservedExtraEntries: Map<String, String>
    ) {
        writer.beginObject()
        val writtenKeys = HashSet<String>(flags.size * 4 / 3 + 16)
        for (flag in flags) {
            val key = when {
                !flag.isModified && !flag.rawKeyString.isNullOrBlank() -> flag.rawKeyString
                flag.code.isNotBlank() && flag.name.isNotBlank() && !flag.name.startsWith("Unknown") -> "${flag.code}:${flag.name}"
                flag.code.isNotBlank() -> "${flag.code}:"
                else -> "${flag.name}:"
            }
            writtenKeys.add(key)
            writer.name(key)
            writer.beginArray()
            for (sub in flag.subFlags) {
                val prefix = if (sub.code.isNotBlank()) sub.code else sub.name
                val line = when {
                    !sub.isModified && !sub.rawEntryString.isNullOrBlank() -> sub.rawEntryString
                    !sub.isBooleanValue && sub.rawValueSuffix != null -> "$prefix${sub.rawValueSuffix}"
                    sub.isBooleanValue && sub.isModified -> {
                        val updatedSuffix = formatSubFlagBooleanSuffix(sub.rawValueSuffix, sub.isEnabled)
                        "$prefix$updatedSuffix"
                    }
                    sub.rawValueSuffix != null -> "$prefix${sub.rawValueSuffix}"
                    else -> "$prefix: : ${sub.isEnabled}"
                }
                writer.value(line)
            }
            writer.endArray()
        }
        for ((k, rawVal) in preservedExtraEntries) {
            if (writtenKeys.add(k)) {
                writer.name(k)
                runCatching {
                    StreamingJsonIo.writeRawJsonValue(writer, rawVal)
                }.onFailure {
                    writer.value(rawVal)
                }
            }
        }
        writer.endObject()
    }

    private val BOOL_WORD_REGEX = Regex("""(?i)\b(true|false)\b""")
    private val TRAILING_BIT_REGEX = Regex("""(:\s*)([01])\s*$""")

    fun parseSubFlagValueState(rawSubEntry: String, suffix: String?): Pair<Boolean, Boolean> {
        val tail = (suffix ?: rawSubEntry).trim().lowercase(Locale.ROOT)
        if (suffix.isNullOrBlank()) return true to true
        return when {
            tail.endsWith("true") -> true to true
            tail.endsWith("false") -> false to true
            tail.endsWith(": 1") || tail.endsWith(":1") -> true to true
            tail.endsWith(": 0") || tail.endsWith(":0") -> false to true
            else -> true to false
        }
    }

    fun formatSubFlagBooleanSuffix(existingSuffix: String?, newEnabled: Boolean): String {
        if (existingSuffix.isNullOrBlank()) return ": : $newEnabled"
        if (BOOL_WORD_REGEX.containsMatchIn(existingSuffix)) {
            return existingSuffix.replace(BOOL_WORD_REGEX, newEnabled.toString())
        }
        if (TRAILING_BIT_REGEX.containsMatchIn(existingSuffix)) {
            return existingSuffix.replace(TRAILING_BIT_REGEX) { mr ->
                mr.groupValues[1] + if (newEnabled) "1" else "0"
            }
        }
        return ": : $newEnabled"
    }

    fun applySubFlagEnabled(sub: TransferSubFlag, newEnabled: Boolean): TransferSubFlag {
        if (!sub.isBooleanValue) return sub
        val nextSuffix = formatSubFlagBooleanSuffix(sub.rawValueSuffix, newEnabled)
        val prefix = if (sub.code.isNotBlank()) sub.code else sub.name
        val nextRawEntry = "$prefix$nextSuffix"
        return sub.copy(
            isEnabled = newEnabled,
            rawValueSuffix = nextSuffix,
            rawEntryString = nextRawEntry,
            isModified = true,
            lastEditedAt = System.currentTimeMillis()
        )
    }

    fun validateExportJson(jsonString: String): List<String> {
        return MetaToolsSharedUtils.validateJsonStructure(jsonString)
    }
}
