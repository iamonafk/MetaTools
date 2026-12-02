package com.example.data

import com.example.model.ParsedTransferFile
import com.example.model.TransferFileFormat
import com.example.model.TransferFileMetadata
import com.example.model.TransferSubFlag
import com.example.model.TransferUniversalFlag
import com.example.model.UniversalFlag
import com.squareup.moshi.JsonReader
import okio.Buffer
import okio.BufferedSource
import okio.source
import org.json.JSONArray
import org.json.JSONObject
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
        lastModifiedMillis: Long? = null
    ): Result<ParsedTransferFile> {
        return try {
            val allBytes = inputStream.readBytes()
            val actualSize = if (knownByteSize >= 0L) knownByteSize else allBytes.size.toLong()
            if (allBytes.isEmpty()) {
                return Result.failure(IllegalArgumentException("Selected file is empty."))
            }

            val mappingByCode = HashMap<String, UniversalFlag>(mappingFlags.size.coerceAtLeast(16))
            val mappingByName = HashMap<String, UniversalFlag>(mappingFlags.size.coerceAtLeast(16))
            for (mf in mappingFlags) {
                val c = mf.code.trim()
                if (c.isNotEmpty() && !mappingByCode.containsKey(c)) mappingByCode[c] = mf
                val n = mf.name.trim()
                if (n.isNotEmpty() && !mappingByName.containsKey(n)) mappingByName[n] = mf
            }

            val checksum = MetaToolsSharedUtils.shortChecksum(String(allBytes, 0, minOf(allBytes.size, 65536), Charsets.UTF_8) + "|$actualSize")
            val source: BufferedSource = Buffer().write(allBytes)
            val reader = JsonReader.of(source)
            reader.isLenient = true

            val rootToken = reader.peek()
            val parsed = when (rootToken) {
                JsonReader.Token.BEGIN_ARRAY -> parseMappingArrayStream(
                    reader = reader,
                    fileName = fileName,
                    fileSizeBytes = actualSize,
                    uriString = uriString,
                    lastModifiedMillis = lastModifiedMillis,
                    checksum = checksum,
                    mappingByCode = mappingByCode,
                    mappingByName = mappingByName
                )
                JsonReader.Token.BEGIN_OBJECT -> parseJsonObjectStream(
                    rawString = String(allBytes, Charsets.UTF_8),
                    fileName = fileName,
                    fileSizeBytes = actualSize,
                    uriString = uriString,
                    lastModifiedMillis = lastModifiedMillis,
                    checksum = checksum,
                    mappingByCode = mappingByCode,
                    mappingByName = mappingByName
                )
                else -> return Result.failure(
                    IllegalArgumentException("Unsupported JSON root type ($rootToken). Expected JSON array or object.")
                )
            }
            Result.success(parsed)
        } catch (oom: OutOfMemoryError) {
            Result.failure(IllegalStateException("File exceeds available device memory. Close background apps or split the file."))
        } catch (e: Exception) {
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

    private fun parseJsonObjectStream(
        rawString: String,
        fileName: String,
        fileSizeBytes: Long,
        uriString: String?,
        lastModifiedMillis: Long?,
        checksum: String,
        mappingByCode: Map<String, UniversalFlag>,
        mappingByName: Map<String, UniversalFlag>
    ): ParsedTransferFile {
        val rootObj = JSONObject(rawString)
        val isIbackup = rootObj.has("backup") && rootObj.opt("backup") is JSONObject
        val format = if (isIbackup) TransferFileFormat.IBACKUP_ENVELOPE else TransferFileFormat.JSON_OVERRIDES

        val envelopeHeaderJson = if (isIbackup) {
            JSONObject().apply {
                val rKeys = rootObj.keys()
                while (rKeys.hasNext()) {
                    val k = rKeys.next()
                    if (k != "backup") {
                        put(k, rootObj.opt(k))
                    }
                }
            }.toString()
        } else null

        val targetObj = if (isIbackup) rootObj.getJSONObject("backup") else rootObj
        val preservedExtraEntries = LinkedHashMap<String, String>()
        val flags = ArrayList<TransferUniversalFlag>(256)
        val warnings = ArrayList<String>()
        val seenKeys = HashSet<String>(256)

        var seq = 0
        var totalSub = 0
        var unknownCount = 0
        var dupCount = 0
        var emptySubCount = 0

        val keys = targetObj.keys()
        while (keys.hasNext()) {
            val rawKey = keys.next()
            val value = targetObj.opt(rawKey)
            if (rawKey == "_qe_overrides_" || rawKey == "qe_overrides" || value !is JSONArray) {
                preservedExtraEntries[rawKey] = when (value) {
                    is JSONArray -> value.toString()
                    is JSONObject -> value.toString()
                    JSONObject.NULL, null -> "null"
                    is String -> JSONObject.quote(value)
                    else -> value.toString()
                }
                continue
            }

            seq++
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

            if (isUniversalUnknown) unknownCount++

            val category = when {
                resolvedUniversal != null -> resolvedUniversal.category
                universalName.isNotBlank() && !universalName.startsWith("Unknown") -> MetaConfigParser.detectCategory(universalName)
                else -> "Other"
            }

            val subMapByCode = resolvedUniversal?.subFlags?.associateBy { it.code.trim() }.orEmpty()
            val subMapByName = resolvedUniversal?.subFlags?.associateBy { it.name.trim() }.orEmpty()

            val subFlags = ArrayList<TransferSubFlag>(value.length())
            for (i in 0 until value.length()) {
                val rawSubEntry = value.optString(i, "").trim()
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

                subFlags.add(
                    TransferSubFlag(
                        number = subFlags.size + 1,
                        code = subCode,
                        name = subName,
                        originalCode = sLeft,
                        originalName = if (!sLeftIsNum) sLeft else "",
                        isUnknown = isSubUnknown,
                        rawValueSuffix = suffix,
                        rawEntryString = rawSubEntry
                    )
                )
            }

            if (subFlags.isEmpty()) emptySubCount++
            totalSub += subFlags.size

            val sig = if (universalCode.isNotBlank()) "C:$universalCode" else "N:$universalName"
            if (!seenKeys.add(sig)) dupCount++

            flags.add(
                TransferUniversalFlag(
                    sequenceNumber = seq,
                    code = universalCode,
                    name = universalName,
                    originalCode = universalCode,
                    originalName = universalName,
                    category = category,
                    isUnknown = isUniversalUnknown,
                    rawKeyString = rawKey,
                    rawEntryString = "$rawKey = ${value}",
                    subFlags = subFlags,
                    originalSubFlags = subFlags
                )
            )
        }

        val summary = buildString {
            append("Valid ${format.label} (${flags.size} flags)")
            if (dupCount > 0) append(" • $dupCount duplicates")
            if (unknownCount > 0) append(" • $unknownCount unknown")
        }

        val metadata = TransferFileMetadata(
            fileName = fileName,
            uriString = uriString,
            fileSizeBytes = fileSizeBytes,
            lastModifiedMillis = lastModifiedMillis,
            format = format,
            totalUniversalFlags = flags.size,
            totalSubFlags = totalSub,
            isValid = true,
            validationSummary = summary,
            validationWarnings = warnings.take(50),
            unknownEntriesCount = unknownCount,
            duplicateEntriesCount = dupCount,
            emptySubFlagEntriesCount = emptySubCount,
            checksum = checksum,
            envelopeHeaderJson = envelopeHeaderJson,
            preservedExtraEntries = preservedExtraEntries
        )
        return ParsedTransferFile(metadata = metadata, flags = flags)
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
        return when (metadata.format) {
            TransferFileFormat.MAPPING_ARRAY -> {
                val arr = JSONArray()
                for (flag in flags) {
                    arr.put(buildMappingLineFromFlag(flag))
                }
                if (pretty) arr.toString(2) else arr.toString()
            }
            TransferFileFormat.JSON_OVERRIDES -> {
                val obj = serializeOverridesObject(flags, metadata.preservedExtraEntries)
                if (pretty) obj.toString(2) else obj.toString()
            }
            TransferFileFormat.IBACKUP_ENVELOPE -> {
                val root = if (!metadata.envelopeHeaderJson.isNullOrBlank()) {
                    runCatching { JSONObject(metadata.envelopeHeaderJson) }.getOrElse { JSONObject() }
                } else {
                    JSONObject().apply { put("manifest_version", 2) }
                }
                root.put("backup", serializeOverridesObject(flags, metadata.preservedExtraEntries))
                if (pretty) root.toString(2) else root.toString()
            }
        }
    }

    private fun serializeOverridesObject(
        flags: List<TransferUniversalFlag>,
        preservedExtraEntries: Map<String, String>
    ): JSONObject {
        val obj = JSONObject()
        for (flag in flags) {
            val key = when {
                !flag.isModified && !flag.rawKeyString.isNullOrBlank() -> flag.rawKeyString
                flag.code.isNotBlank() && flag.name.isNotBlank() && !flag.name.startsWith("Unknown") -> "${flag.code}:${flag.name}"
                flag.code.isNotBlank() -> "${flag.code}:"
                else -> "${flag.name}:"
            }
            val arr = JSONArray()
            for (sub in flag.subFlags) {
                val line = when {
                    !sub.isModified && !sub.rawEntryString.isNullOrBlank() -> sub.rawEntryString
                    sub.rawValueSuffix != null -> {
                        val prefix = if (sub.code.isNotBlank()) sub.code else sub.name
                        "$prefix${sub.rawValueSuffix}"
                    }
                    sub.code.isNotBlank() && sub.name.isNotBlank() && !sub.name.startsWith("Unknown") -> "${sub.code}:${sub.name}"
                    sub.code.isNotBlank() -> "${sub.code}: : true"
                    else -> "${sub.name}: : true"
                }
                arr.put(line)
            }
            obj.put(key, arr)
        }
        for ((k, rawVal) in preservedExtraEntries) {
            if (!obj.has(k)) {
                val parsedVal: Any = when {
                    rawVal.trim().startsWith("[") -> runCatching { JSONArray(rawVal) }.getOrDefault(rawVal)
                    rawVal.trim().startsWith("{") -> runCatching { JSONObject(rawVal) }.getOrDefault(rawVal)
                    rawVal == "null" -> JSONObject.NULL
                    rawVal == "true" -> true
                    rawVal == "false" -> false
                    rawVal.startsWith("\"") && rawVal.endsWith("\"") && rawVal.length >= 2 ->
                        rawVal.substring(1, rawVal.length - 1)
                    else -> rawVal
                }
                obj.put(k, parsedVal)
            }
        }
        return obj
    }

    fun validateExportJson(jsonString: String): List<String> {
        return MetaToolsSharedUtils.validateJsonStructure(jsonString)
    }
}
