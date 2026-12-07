package com.example.data

import com.example.data.perf.PerformanceDiagnosticsManager
import com.example.data.perf.ProcessingStage
import com.example.model.CodeToNameResult
import com.example.model.ConversionAnalysisStats
import com.example.model.ConversionDirection
import com.example.model.ConvertedSubFlag
import com.example.model.ConvertedUniversalFlag
import com.example.model.JsonFormatStyle
import com.example.model.JsonIndentOption
import com.example.model.UniversalFlag
import com.example.model.UnmappedCodeItem
import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter
import okio.Buffer
import okio.BufferedSink
import okio.buffer
import okio.source
import java.io.IOException
import java.io.InputStream
import java.util.Locale

object JsonCodeToNameEngine {

    const val EXAMPLE_INPUT = """{
  "69718:": ["4: : true", "1: : true"],
  "53982:": ["0: : true"],
  "70831:": ["15: : true", "10: : true", "12: : true", "4: : false"],
  "102290:": ["0: : true", "1: : true"],
  "73763:": ["14: : true", "8: : true", "21: : true"],
  "64040:": ["1: : false", "2: : false"],
  "_qe_overrides_": []
}"""

    /**
     * Converts a code-based JSON string into a name-based JSON output (or vice versa in NAME_TO_CODE mode)
     * using the provided mapping database.
     */
    fun convert(
        inputJson: String,
        mappingFlags: List<UniversalFlag>,
        mappingIndex: MappingIndex? = null,
        preferredStyle: JsonFormatStyle? = null,
        direction: ConversionDirection = ConversionDirection.CODE_TO_NAME,
        indentOption: JsonIndentOption = JsonIndentOption.TWO_SPACES
    ): Result<CodeToNameResult> {
        val trimmed = inputJson.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Input JSON is empty."))
        }

        val validation = MetaToolsSharedUtils.validateJsonWithLocation(trimmed)
        if (!validation.isValid) {
            return Result.failure(IllegalArgumentException(validation.formattedMessage()))
        }

        val startNs = System.nanoTime()
        return try {
            val rawMap = parseOrderedJson(trimmed)
            val fastIndex = if (mappingIndex != null && mappingIndex.flags === mappingFlags) mappingIndex else null
            val mappingMap: Map<String, UniversalFlag> = fastIndex?.universalByCode
                ?: HashMap<String, UniversalFlag>(mappingFlags.size.coerceAtLeast(16)).apply {
                    for (f in mappingFlags) {
                        val c = f.code.trim()
                        if (c.isNotEmpty() && !containsKey(c)) put(c, f)
                    }
                }
            val universalByNameLower: Map<String, UniversalFlag> = fastIndex?.universalByNameLower
                ?: if (direction == ConversionDirection.NAME_TO_CODE) {
                    HashMap<String, UniversalFlag>(mappingFlags.size.coerceAtLeast(16)).apply {
                        for (f in mappingFlags) {
                            val n = f.name.trim().lowercase(Locale.ROOT)
                            if (n.isNotEmpty() && !containsKey(n)) put(n, f)
                        }
                    }
                } else emptyMap()

            val convertedFlags = ArrayList<ConvertedUniversalFlag>(rawMap.size)
            val unmappedItems = ArrayList<UnmappedCodeItem>()
            val preservedRawEntries = LinkedHashMap<String, Any?>()
            val orderedConvertedMap = LinkedHashMap<String, Any?>(rawMap.size)
            val seenUniversalCodes = HashSet<String>(rawMap.size)
            val errorMessages = ArrayList<String>()

            var totalUniversalCount = 0
            var totalSubFlagCount = 0
            var mappedUniversalCount = 0
            var mappedSubFlagCount = 0
            var unmappedUniversalCount = 0
            var unmappedSubflagCount = 0
            var duplicateUniversalCount = 0
            var duplicateSubFlagCount = 0

            for ((key, value) in rawMap) {
                val cleanKey = key.trim()
                val isQe = cleanKey == "_qe_overrides_" || cleanKey == "qe_overrides"
                val colonIdx = cleanKey.indexOf(':')
                val prefixToken = if (colonIdx >= 0) cleanKey.substring(0, colonIdx).trim() else cleanKey
                val suffixName = if (colonIdx >= 0) cleanKey.substring(colonIdx + 1).trim() else ""

                val isNumericPrefix = prefixToken.isNotEmpty() && prefixToken.all { it.isDigit() } && !isQe
                val matchedByPureName = if (!isQe && !isNumericPrefix && direction == ConversionDirection.NAME_TO_CODE && (value is List<*> || value is Map<*, *>)) {
                    universalByNameLower[cleanKey.lowercase(Locale.ROOT)]
                } else null

                val isUniversalEntry = (isNumericPrefix || matchedByPureName != null) && !isQe && value is List<*>

                if (isUniversalEntry) {
                    val listVal = value as List<*>
                    val potentialCode = if (isNumericPrefix) prefixToken else matchedByPureName!!.code.trim()
                    totalUniversalCount++
                    val isDupUniversal = !seenUniversalCodes.add(potentialCode)
                    if (isDupUniversal) duplicateUniversalCount++

                    val mappedUniversal = if (isNumericPrefix) {
                        mappingMap[potentialCode] ?: suffixName.takeIf { it.isNotEmpty() }?.let { universalByNameLower[it.lowercase(Locale.ROOT)] }
                    } else {
                        matchedByPureName
                    }
                    val isUniversalMapped = mappedUniversal != null
                    if (isUniversalMapped) mappedUniversalCount++ else unmappedUniversalCount++

                    val outputKey = when (direction) {
                        ConversionDirection.CODE_TO_NAME -> {
                            if (isUniversalMapped) "$potentialCode:${mappedUniversal!!.name}" else cleanKey
                        }
                        ConversionDirection.NAME_TO_CODE -> {
                            if (isUniversalMapped) "$potentialCode:" else cleanKey
                        }
                    }

                    val subFlagEntries = ArrayList<ConvertedSubFlag>(listVal.size)
                    val outputSubFlagStrings = ArrayList<String>(listVal.size)
                    val seenSubCodesInFlag = HashSet<String>(listVal.size.coerceAtLeast(4))
                    val localSubByCode = if (fastIndex == null && mappedUniversal != null && mappedUniversal.subFlags.isNotEmpty()) {
                        mappedUniversal.subFlags.associateBy { it.code.trim() }
                    } else null
                    val localSubByNameLower = if (fastIndex == null && direction == ConversionDirection.NAME_TO_CODE && mappedUniversal != null && mappedUniversal.subFlags.isNotEmpty()) {
                        mappedUniversal.subFlags.associateBy { it.name.trim().lowercase(Locale.ROOT) }
                    } else null

                    for (rawItem in listVal) {
                        if (rawItem == null) continue
                        val rawStr = rawItem.toString().trim()
                        totalSubFlagCount++

                        val parts = parseSubFlagParts(rawStr)
                        val rawFirst = parts.firstToken
                        val isFirstNumeric = rawFirst.isNotEmpty() && rawFirst.all { it.isDigit() }

                        val mappedSub = if (direction == ConversionDirection.CODE_TO_NAME) {
                            if (fastIndex != null) {
                                fastIndex.subByParentAndCode[MappingIndex.composeKey(potentialCode, rawFirst)]
                            } else {
                                localSubByCode?.get(rawFirst)
                            }
                        } else {
                            if (isFirstNumeric) {
                                val byCode = if (fastIndex != null) {
                                    fastIndex.subByParentAndCode[MappingIndex.composeKey(potentialCode, rawFirst)]
                                } else {
                                    localSubByCode?.get(rawFirst)
                                }
                                byCode ?: parts.secondToken.takeIf { it.isNotEmpty() }?.lowercase(Locale.ROOT)?.let { sName ->
                                    if (fastIndex != null) {
                                        fastIndex.subByParentAndNameLower[MappingIndex.composeKey(potentialCode, sName)]
                                    } else {
                                        localSubByNameLower?.get(sName)
                                    }
                                }
                            } else {
                                val sNameLower = rawFirst.lowercase(Locale.ROOT)
                                if (fastIndex != null) {
                                    fastIndex.subByParentAndNameLower[MappingIndex.composeKey(potentialCode, sNameLower)]
                                } else {
                                    localSubByNameLower?.get(sNameLower)
                                }
                            }
                        }

                        val resolvedSubCode = when {
                            isFirstNumeric -> rawFirst
                            mappedSub != null -> mappedSub.code.trim()
                            else -> rawFirst
                        }
                        if (!seenSubCodesInFlag.add(resolvedSubCode)) duplicateSubFlagCount++

                        val subValue = parts.value
                        val isSubMapped = mappedSub != null
                        if (isSubMapped) {
                            mappedSubFlagCount++
                        } else {
                            unmappedSubflagCount++
                            unmappedItems.add(
                                UnmappedCodeItem(
                                    universalCode = potentialCode,
                                    universalName = mappedUniversal?.name,
                                    subFlagCode = resolvedSubCode,
                                    rawEntry = rawStr,
                                    isUniversalUnmapped = !isUniversalMapped
                                )
                            )
                        }

                        val formattedSubString = when (direction) {
                            ConversionDirection.CODE_TO_NAME -> {
                                if (isSubMapped) formatSubFlagOutput(resolvedSubCode, mappedSub!!.name, subValue) else rawStr
                            }
                            ConversionDirection.NAME_TO_CODE -> {
                                if (isSubMapped && resolvedSubCode.all { it.isDigit() }) {
                                    formatSubFlagCodeOutput(resolvedSubCode, subValue)
                                } else {
                                    rawStr
                                }
                            }
                        }

                        subFlagEntries.add(
                            ConvertedSubFlag(
                                numericCode = resolvedSubCode,
                                resolvedName = mappedSub?.name,
                                value = subValue,
                                originalEntryString = rawStr,
                                formattedOutputString = formattedSubString,
                                isMapped = isSubMapped
                            )
                        )
                        outputSubFlagStrings.add(formattedSubString)
                    }

                    convertedFlags.add(
                        ConvertedUniversalFlag(
                            numericCode = potentialCode,
                            resolvedName = mappedUniversal?.name,
                            originalKey = cleanKey,
                            formattedKey = outputKey,
                            subFlags = subFlagEntries,
                            isMapped = isUniversalMapped,
                            isDuplicate = isDupUniversal
                        )
                    )
                    orderedConvertedMap[outputKey] = outputSubFlagStrings
                } else {
                    preservedRawEntries[cleanKey] = value
                    orderedConvertedMap[cleanKey] = value
                }
            }

            val totalCodes = totalUniversalCount + totalSubFlagCount
            val totalMappedCodes = mappedUniversalCount + mappedSubFlagCount
            val coverage = if (totalCodes > 0) (totalMappedCodes.toFloat() / totalCodes.toFloat()) * 100f else 100f

            val stats = ConversionAnalysisStats(
                totalUniversalFlags = totalUniversalCount,
                totalSubFlags = totalSubFlagCount,
                mappedUniversalFlags = mappedUniversalCount,
                mappedSubFlags = mappedSubFlagCount,
                unmappedUniversalCodes = unmappedUniversalCount,
                unmappedSubflagCodes = unmappedSubflagCount,
                totalConvertedEntries = orderedConvertedMap.size,
                conversionErrors = errorMessages.size,
                duplicateUniversalCount = duplicateUniversalCount,
                duplicateSubFlagCount = duplicateSubFlagCount,
                mappingCoveragePercentage = coverage
            )

            // On large inputs (>500 flags) with a known preferredStyle, skip eagerly building the unused copy in RAM
            val buildBoth = preferredStyle == null || totalUniversalCount <= 500
            val prettyJson = if (buildBoth || preferredStyle == JsonFormatStyle.PRETTY) {
                serializeOrderedJson(orderedConvertedMap, JsonFormatStyle.PRETTY, indentOption)
            } else ""
            val compactJson = if (buildBoth || preferredStyle == JsonFormatStyle.COMPACT) {
                serializeOrderedJson(orderedConvertedMap, JsonFormatStyle.COMPACT, indentOption)
            } else ""

            PerformanceDiagnosticsManager.recordTiming(
                toolId = "code_to_name",
                stage = ProcessingStage.RESOLVING_NAMES,
                durationMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(0L),
                itemCount = totalUniversalCount
            )
            PerformanceDiagnosticsManager.recordFileMetrics(trimmed.length.toLong(), totalUniversalCount, totalSubFlagCount)

            Result.success(
                CodeToNameResult(
                    convertedJsonPretty = prettyJson,
                    convertedJsonCompact = compactJson,
                    stats = stats,
                    convertedFlags = convertedFlags,
                    unmappedItems = unmappedItems,
                    preservedRawEntries = preservedRawEntries,
                    errorMessages = errorMessages,
                    direction = direction,
                    indentOption = indentOption
                )
            )
        } catch (e: Exception) {
            PerformanceDiagnosticsManager.recordFailure("code_to_name", ProcessingStage.PARSING_JSON, e)
            Result.failure(IllegalArgumentException("Failed to parse and convert JSON: ${e.message}"))
        }
    }

    /**
     * Streams JSON input directly through JsonReader -> JsonWriter to Format (Pretty with 2 or 4 spaces)
     * or Minify (Compact) without altering keys, values, or data types. Validates line/column syntax first.
     */
    fun reformatJson(
        inputJson: String,
        pretty: Boolean,
        indentOption: JsonIndentOption = JsonIndentOption.TWO_SPACES
    ): Result<String> {
        val validation = MetaToolsSharedUtils.validateJsonWithLocation(inputJson)
        if (!validation.isValid) {
            return Result.failure(IllegalArgumentException(validation.formattedMessage()))
        }
        return try {
            val buf = Buffer()
            val reader = JsonReader.of(Buffer().writeUtf8(inputJson.trim()))
            reader.isLenient = true
            val writer = StreamingJsonIo.createJsonWriter(
                sink = buf,
                pretty = pretty,
                indentString = indentOption.indentString
            )
            StreamingJsonIo.copyJsonValue(reader, writer)
            writer.flush()
            Result.success(buf.readUtf8())
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Unable to format JSON: ${e.message ?: "Malformed JSON"}"))
        }
    }

    /**
     * Returns formatted JSON for the requested style & indent, generating it from convertedFlags + preservedRawEntries
     * if it was skipped on initial conversion or if indentOption changed.
     */
    fun getFormattedOutput(
        result: CodeToNameResult,
        style: JsonFormatStyle,
        indentOption: JsonIndentOption = result.indentOption
    ): String {
        val sameIndent = indentOption == result.indentOption
        return when (style) {
            JsonFormatStyle.PRETTY -> {
                if (sameIndent && result.convertedJsonPretty.isNotEmpty()) {
                    result.convertedJsonPretty
                } else {
                    val buf = Buffer()
                    writeConvertedResultToSink(buf, result, JsonFormatStyle.PRETTY, indentOption)
                    buf.readUtf8()
                }
            }
            JsonFormatStyle.COMPACT -> {
                result.convertedJsonCompact.ifEmpty {
                    val buf = Buffer()
                    writeConvertedResultToSink(buf, result, JsonFormatStyle.COMPACT, indentOption)
                    buf.readUtf8()
                }
            }
        }
    }

    fun writeConvertedResultToSink(
        sink: BufferedSink,
        result: CodeToNameResult,
        style: JsonFormatStyle,
        indentOption: JsonIndentOption = result.indentOption
    ) {
        val writer = StreamingJsonIo.createJsonWriter(
            sink = sink,
            pretty = (style == JsonFormatStyle.PRETTY),
            indentString = indentOption.indentString
        )
        writer.beginObject()
        for (flag in result.convertedFlags) {
            writer.name(flag.formattedKey)
            writer.beginArray()
            for (sub in flag.subFlags) {
                writer.value(sub.formattedOutputString)
            }
            writer.endArray()
        }
        for ((k, v) in result.preservedRawEntries) {
            writer.name(k)
            writeAnyValue(writer, v)
        }
        writer.endObject()
        writer.flush()
    }

    data class SubFlagEntryParts(
        val firstToken: String,
        val secondToken: String,
        val value: String
    )

    fun parseSubFlagParts(rawEntry: String): SubFlagEntryParts {
        val trimmed = rawEntry.trim()
        val colonIdx = trimmed.indexOf(':')
        if (colonIdx < 0) return SubFlagEntryParts(trimmed, "", "")

        val first = trimmed.substring(0, colonIdx).trim()
        val secondColon = trimmed.indexOf(':', startIndex = colonIdx + 1)
        return if (secondColon >= 0) {
            val second = trimmed.substring(colonIdx + 1, secondColon).trim()
            val value = trimmed.substring(secondColon + 1).trim()
            SubFlagEntryParts(first, second, value)
        } else {
            val value = trimmed.substring(colonIdx + 1).trim()
            SubFlagEntryParts(first, "", value)
        }
    }

    fun parseSubFlagCodeAndValue(rawEntry: String): Pair<String, String> {
        val parts = parseSubFlagParts(rawEntry)
        return Pair(parts.firstToken, parts.value)
    }

    fun formatSubFlagOutput(subCode: String, subFlagName: String, value: String): String {
        return if (value.isEmpty()) {
            "$subCode: $subFlagName: "
        } else {
            "$subCode: $subFlagName: $value"
        }
    }

    fun formatSubFlagCodeOutput(subCode: String, value: String): String {
        return if (value.isEmpty()) {
            "$subCode: : "
        } else {
            "$subCode: : $value"
        }
    }

    fun parseOrderedJsonStream(inputStream: InputStream): LinkedHashMap<String, Any?> {
        inputStream.source().buffer().use { bufSource ->
            val reader = JsonReader.of(bufSource)
            reader.isLenient = true
            val result = readNextValue(reader)
            if (result is LinkedHashMap<*, *>) {
                @Suppress("UNCHECKED_CAST")
                return result as LinkedHashMap<String, Any?>
            } else {
                throw IOException("Root of JSON must be an object { ... }")
            }
        }
    }

    fun parseOrderedJson(jsonString: String): LinkedHashMap<String, Any?> {
        val buffer = Buffer().writeUtf8(jsonString)
        val reader = JsonReader.of(buffer)
        reader.isLenient = true
        val result = readNextValue(reader)

        if (result is LinkedHashMap<*, *>) {
            @Suppress("UNCHECKED_CAST")
            return result as LinkedHashMap<String, Any?>
        } else {
            throw IOException("Root of JSON must be an object { ... }")
        }
    }

    private fun readNextValue(reader: JsonReader): Any? {
        return when (reader.peek()) {
            JsonReader.Token.BEGIN_OBJECT -> {
                val map = LinkedHashMap<String, Any?>(16)
                reader.beginObject()
                while (reader.hasNext()) {
                    val name = reader.nextName()
                    val value = readNextValue(reader)
                    map[name] = value
                }
                reader.endObject()
                map
            }
            JsonReader.Token.BEGIN_ARRAY -> {
                val list = ArrayList<Any?>(8)
                reader.beginArray()
                while (reader.hasNext()) {
                    list.add(readNextValue(reader))
                }
                reader.endArray()
                list
            }
            JsonReader.Token.STRING -> reader.nextString()
            JsonReader.Token.NUMBER -> {
                val numStr = reader.nextString()
                numStr.toLongOrNull() ?: numStr.toDoubleOrNull() ?: numStr
            }
            JsonReader.Token.BOOLEAN -> reader.nextBoolean()
            JsonReader.Token.NULL -> {
                reader.nextNull<Unit>()
                null
            }
            else -> {
                reader.skipValue()
                null
            }
        }
    }

    fun writeOrderedJsonToSink(
        sink: BufferedSink,
        map: Map<String, Any?>,
        style: JsonFormatStyle,
        indentOption: JsonIndentOption = JsonIndentOption.TWO_SPACES
    ) {
        val writer = StreamingJsonIo.createJsonWriter(
            sink = sink,
            pretty = (style == JsonFormatStyle.PRETTY),
            indentString = indentOption.indentString
        )
        writeMapValue(writer, map)
        writer.flush()
    }

    fun serializeOrderedJson(
        map: Map<String, Any?>,
        style: JsonFormatStyle,
        indentOption: JsonIndentOption = JsonIndentOption.TWO_SPACES
    ): String {
        val buf = Buffer()
        writeOrderedJsonToSink(buf, map, style, indentOption)
        return buf.readUtf8()
    }

    private fun writeMapValue(writer: JsonWriter, map: Map<*, *>) {
        writer.beginObject()
        for ((k, v) in map) {
            writer.name(k?.toString() ?: "null")
            writeAnyValue(writer, v)
        }
        writer.endObject()
    }

    private fun writeListValue(writer: JsonWriter, list: List<*>) {
        writer.beginArray()
        for (item in list) {
            writeAnyValue(writer, item)
        }
        writer.endArray()
    }

    private fun writeAnyValue(writer: JsonWriter, value: Any?) {
        when (value) {
            null -> writer.nullValue()
            is Boolean -> writer.value(value)
            is Byte -> writer.value(value.toLong())
            is Short -> writer.value(value.toLong())
            is Int -> writer.value(value.toLong())
            is Long -> writer.value(value)
            is Float -> writer.value(value.toDouble())
            is Double -> writer.value(value)
            is Number -> writer.value(value)
            is String -> writer.value(value)
            is Map<*, *> -> writeMapValue(writer, value)
            is List<*> -> writeListValue(writer, value)
            else -> writer.value(value.toString())
        }
    }

    /**
     * Looks up an individual universal or subflag numeric code in mapping flags.
     */
    fun lookupCode(
        code: String,
        mappingFlags: List<UniversalFlag>,
        mappingIndex: MappingIndex? = null
    ): List<Pair<String, String>> {
        val query = code.trim().lowercase(Locale.ROOT)
        if (query.isEmpty()) return emptyList()

        if (mappingIndex != null && mappingIndex.flags === mappingFlags) {
            return mappingIndex.lookupByCodePrefixOrExact(query, limit = 100)
        }

        val results = ArrayList<Pair<String, String>>(16)
        for (flag in mappingFlags) {
            if (flag.code == query) {
                results.add(Pair("Universal Flag: ${flag.name}", "Code: ${flag.code} • Category: ${flag.category}"))
            }
            for (sub in flag.subFlags) {
                if (sub.code == query) {
                    results.add(Pair("Sub-Flag: ${sub.name}", "Code: ${sub.code} • Under Universal Flag: ${flag.name} (${flag.code})"))
                }
            }
            if (results.size >= 100) break
        }
        return results
    }

    fun generateReportText(
        fileName: String,
        mappingSource: String,
        stats: ConversionAnalysisStats,
        unmappedItems: List<UnmappedCodeItem>
    ): String {
        val sb = StringBuilder()
        sb.appendLine("==============================================")
        sb.appendLine("  MetaTools JSON Code-to-Name Conversion Report")
        sb.appendLine("==============================================")
        sb.appendLine("File: $fileName")
        sb.appendLine("Mapping Source: $mappingSource")
        sb.appendLine("Timestamp: ${java.util.Date()}")
        sb.appendLine("----------------------------------------------")
        sb.appendLine("Total Universal Flags: ${stats.totalUniversalFlags}")
        sb.appendLine("Mapped Universal Flags: ${stats.mappedUniversalFlags}")
        sb.appendLine("Unmapped Universal Flags: ${stats.unmappedUniversalCodes}")
        sb.appendLine("Total Sub-Flags: ${stats.totalSubFlags}")
        sb.appendLine("Mapped Sub-Flags: ${stats.mappedSubFlags}")
        sb.appendLine("Unmapped Sub-Flags: ${stats.unmappedSubflagCodes}")
        sb.appendLine("Mapping Coverage: ${String.format("%.1f", stats.mappingCoveragePercentage)}%")
        sb.appendLine("Duplicate Universal Flags: ${stats.duplicateUniversalCount}")
        sb.appendLine("Duplicate Sub-Flags: ${stats.duplicateSubFlagCount}")
        sb.appendLine("----------------------------------------------")

        if (unmappedItems.isNotEmpty()) {
            sb.appendLine("UNMAPPED CODES (${unmappedItems.size}):")
            for (item in unmappedItems.take(500)) {
                if (item.isUniversalUnmapped) {
                    sb.appendLine("• Universal Flag Code ${item.universalCode}: unmapped (Entry: ${item.rawEntry})")
                } else {
                    sb.appendLine("• Sub-Flag Code ${item.subFlagCode} under ${item.universalName ?: item.universalCode}: unmapped")
                }
            }
            if (unmappedItems.size > 500) {
                sb.appendLine("... and ${unmappedItems.size - 500} more unmapped items.")
            }
        } else {
            sb.appendLine("All universal flags and sub-flags were successfully mapped!")
        }

        return sb.toString()
    }
}
