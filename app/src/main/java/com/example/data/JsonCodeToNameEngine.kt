package com.example.data

import com.example.data.perf.PerformanceDiagnosticsManager
import com.example.data.perf.ProcessingStage
import com.example.model.CodeToNameResult
import com.example.model.ConversionAnalysisStats
import com.example.model.ConvertedSubFlag
import com.example.model.ConvertedUniversalFlag
import com.example.model.JsonFormatStyle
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
     * Converts a code-based JSON string into a name-based JSON output using the provided mapping database.
     */
    fun convert(
        inputJson: String,
        mappingFlags: List<UniversalFlag>,
        mappingIndex: MappingIndex? = null,
        preferredStyle: JsonFormatStyle? = null
    ): Result<CodeToNameResult> {
        val trimmed = inputJson.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Input JSON is empty."))
        }

        val startNs = System.nanoTime()
        return try {
            val rawMap = parseOrderedJson(trimmed)
            val mappingMap: Map<String, UniversalFlag> = if (mappingIndex != null && mappingIndex.flags === mappingFlags) {
                mappingIndex.universalByCode
            } else {
                HashMap<String, UniversalFlag>(mappingFlags.size.coerceAtLeast(16)).apply {
                    for (f in mappingFlags) {
                        val c = f.code.trim()
                        if (c.isNotEmpty() && !containsKey(c)) put(c, f)
                    }
                }
            }
            val fastIndex = if (mappingIndex != null && mappingIndex.flags === mappingFlags) mappingIndex else null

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
                val potentialCode = cleanKey.trimEnd(':').trim()

                val isUniversalCode = potentialCode.isNotEmpty() && potentialCode.all { it.isDigit() } &&
                    cleanKey != "_qe_overrides_" && cleanKey != "qe_overrides"

                if (isUniversalCode && value is List<*>) {
                    totalUniversalCount++
                    val isDupUniversal = !seenUniversalCodes.add(potentialCode)
                    if (isDupUniversal) duplicateUniversalCount++

                    val mappedUniversal = mappingMap[potentialCode]
                    val isUniversalMapped = mappedUniversal != null
                    if (isUniversalMapped) mappedUniversalCount++ else unmappedUniversalCount++

                    val outputKey = if (isUniversalMapped) "$potentialCode:${mappedUniversal!!.name}" else cleanKey

                    val subFlagEntries = ArrayList<ConvertedSubFlag>(value.size)
                    val outputSubFlagStrings = ArrayList<String>(value.size)
                    val seenSubCodesInFlag = HashSet<String>(value.size.coerceAtLeast(4))
                    val localSubMap = if (fastIndex == null && mappedUniversal != null && mappedUniversal.subFlags.isNotEmpty()) {
                        mappedUniversal.subFlags.associateBy { it.code.trim() }
                    } else null

                    for (rawItem in value) {
                        if (rawItem == null) continue
                        val rawStr = rawItem.toString().trim()
                        totalSubFlagCount++

                        val (subCode, subValue) = parseSubFlagCodeAndValue(rawStr)
                        if (!seenSubCodesInFlag.add(subCode)) duplicateSubFlagCount++

                        val mappedSub = if (fastIndex != null) {
                            fastIndex.subByParentAndCode[MappingIndex.composeKey(potentialCode, subCode)]
                        } else {
                            localSubMap?.get(subCode)
                        }
                        val isSubMapped = mappedSub != null
                        if (isSubMapped) {
                            mappedSubFlagCount++
                        } else {
                            unmappedSubflagCount++
                            unmappedItems.add(
                                UnmappedCodeItem(
                                    universalCode = potentialCode,
                                    universalName = mappedUniversal?.name,
                                    subFlagCode = subCode,
                                    rawEntry = rawStr,
                                    isUniversalUnmapped = !isUniversalMapped
                                )
                            )
                        }

                        val formattedSubString = if (isSubMapped) {
                            formatSubFlagOutput(subCode, mappedSub!!.name, subValue)
                        } else {
                            rawStr
                        }

                        subFlagEntries.add(
                            ConvertedSubFlag(
                                numericCode = subCode,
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
                serializeOrderedJson(orderedConvertedMap, JsonFormatStyle.PRETTY)
            } else ""
            val compactJson = if (buildBoth || preferredStyle == JsonFormatStyle.COMPACT) {
                serializeOrderedJson(orderedConvertedMap, JsonFormatStyle.COMPACT)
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
                    errorMessages = errorMessages
                )
            )
        } catch (e: Exception) {
            PerformanceDiagnosticsManager.recordFailure("code_to_name", ProcessingStage.PARSING_JSON, e)
            Result.failure(IllegalArgumentException("Failed to parse and convert JSON: ${e.message}"))
        }
    }

    /**
     * Returns formatted JSON for the requested style, generating it from convertedFlags + preservedRawEntries
     * if it was skipped on initial conversion to conserve heap on 50K+ flag backups.
     */
    fun getFormattedOutput(result: CodeToNameResult, style: JsonFormatStyle): String {
        return when (style) {
            JsonFormatStyle.PRETTY -> result.convertedJsonPretty.ifEmpty {
                val buf = Buffer()
                writeConvertedResultToSink(buf, result, JsonFormatStyle.PRETTY)
                buf.readUtf8()
            }
            JsonFormatStyle.COMPACT -> result.convertedJsonCompact.ifEmpty {
                val buf = Buffer()
                writeConvertedResultToSink(buf, result, JsonFormatStyle.COMPACT)
                buf.readUtf8()
            }
        }
    }

    fun writeConvertedResultToSink(
        sink: BufferedSink,
        result: CodeToNameResult,
        style: JsonFormatStyle
    ) {
        val writer = StreamingJsonIo.createJsonWriter(sink, pretty = (style == JsonFormatStyle.PRETTY))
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

    fun parseSubFlagCodeAndValue(rawEntry: String): Pair<String, String> {
        val trimmed = rawEntry.trim()
        val colonIdx = trimmed.indexOf(':')
        if (colonIdx < 0) return Pair(trimmed, "")

        val subCode = trimmed.substring(0, colonIdx).trim()
        val secondColon = trimmed.indexOf(':', startIndex = colonIdx + 1)
        val value = if (secondColon >= 0) {
            trimmed.substring(secondColon + 1).trim()
        } else {
            trimmed.substring(colonIdx + 1).trim()
        }
        return Pair(subCode, value)
    }

    fun formatSubFlagOutput(subCode: String, subFlagName: String, value: String): String {
        return if (value.isEmpty()) {
            "$subCode: $subFlagName: "
        } else {
            "$subCode: $subFlagName: $value"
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

    fun writeOrderedJsonToSink(sink: BufferedSink, map: Map<String, Any?>, style: JsonFormatStyle) {
        val writer = StreamingJsonIo.createJsonWriter(sink, pretty = (style == JsonFormatStyle.PRETTY))
        writeMapValue(writer, map)
        writer.flush()
    }

    fun serializeOrderedJson(map: Map<String, Any?>, style: JsonFormatStyle): String {
        val buf = Buffer()
        writeOrderedJsonToSink(buf, map, style)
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
