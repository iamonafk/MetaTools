package com.example.data

import android.content.Context
import com.example.model.AdvancedCodeToNameResult
import com.example.model.BatchConversionItem
import com.example.model.BatchItemStatus
import com.example.model.CodeToNameConversionOptions
import com.example.model.CodeToNameDiffItem
import com.example.model.CodeToNameMappingSource
import com.example.model.CodeToNameRecoveryDraft
import com.example.model.CodeToNameResult
import com.example.model.ConversionAnalysisStats
import com.example.model.ConvertedSubFlag
import com.example.model.ConvertedUniversalFlag
import com.example.model.DetectedJsonFormat
import com.example.model.EntryCountVerification
import com.example.model.JsonFormatDetectionReport
import com.example.model.JsonFormatStyle
import com.example.model.ManualCodeCorrection
import com.example.model.MappingCollisionItem
import com.example.model.MappingConfidenceReport
import com.example.model.UniversalFlag
import com.example.model.UnmappedCodeItem
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

object CodeToNameAdvancedEngine {

    private const val PREFS_NAME = "metatools_c2n_advanced"
    private const val KEY_MANUAL_CORRECTIONS = "manual_code_corrections_v1"
    private const val KEY_RECOVERY_DRAFT = "c2n_recovery_draft_v1"

    /**
     * #1, #2, #3, #34 Automatic JSON format detection, multiple structure recognition,
     * mapping source auto-recommendation (Built-in vs Custom), and nested JSON validation.
     */
    fun analyzeInputJson(
        inputJson: String,
        builtInFlags: List<UniversalFlag>,
        customFlags: List<UniversalFlag>,
        builtInIndex: MappingIndex? = null,
        customIndex: MappingIndex? = null
    ): JsonFormatDetectionReport {
        val trimmed = inputJson.trim()
        if (trimmed.isEmpty()) {
            return JsonFormatDetectionReport(
                format = DetectedJsonFormat.UNKNOWN,
                totalTopKeys = 0,
                numericCodeKeys = 0,
                alreadyNamedKeys = 0,
                hasQeOverrides = false,
                hasNestedBackupEnvelope = false,
                validationIssues = listOf("Input JSON is empty"),
                recommendedSource = CodeToNameMappingSource.BUILT_IN,
                builtInMatchRate = 0f,
                customMatchRate = 0f
            )
        }

        val validationIssues = if (trimmed.length <= 2_000_000) {
            MetaToolsSharedUtils.validateJsonStructure(trimmed)
        } else emptyList()
        if (trimmed.startsWith("[")) {
            return JsonFormatDetectionReport(
                format = DetectedJsonFormat.MAPPING_ARRAY,
                totalTopKeys = 0,
                numericCodeKeys = 0,
                alreadyNamedKeys = 0,
                hasQeOverrides = false,
                hasNestedBackupEnvelope = false,
                validationIssues = validationIssues,
                recommendedSource = CodeToNameMappingSource.BUILT_IN,
                builtInMatchRate = 0f,
                customMatchRate = 0f
            )
        }

        return try {
            val rootMap = JsonCodeToNameEngine.parseOrderedJson(trimmed)
            val hasBackupEnvelope = rootMap.containsKey("backup") && rootMap["backup"] is Map<*, *>
            @Suppress("UNCHECKED_CAST")
            val targetMap = if (hasBackupEnvelope) {
                rootMap["backup"] as LinkedHashMap<String, Any?>
            } else {
                rootMap
            }

            var numericKeys = 0
            var namedKeys = 0
            var objectSubValues = 0
            val detectedCodes = ArrayList<String>(targetMap.size)
            val hasQe = targetMap.containsKey("_qe_overrides_") || targetMap.containsKey("qe_overrides")

            for ((rawKey, v) in targetMap) {
                val clean = rawKey.trim()
                if (clean == "_qe_overrides_" || clean == "qe_overrides") continue
                val colonIdx = clean.indexOf(':')
                val beforeColon = if (colonIdx >= 0) clean.substring(0, colonIdx).trim() else clean
                val afterColon = if (colonIdx >= 0) clean.substring(colonIdx + 1).trim() else ""
                if (beforeColon.isNotEmpty() && beforeColon.all { it.isDigit() }) {
                    if (afterColon.isEmpty()) {
                        numericKeys++
                        detectedCodes.add(beforeColon)
                    } else {
                        namedKeys++
                    }
                    if (v is Map<*, *>) objectSubValues++
                }
            }

            val format = when {
                hasBackupEnvelope -> DetectedJsonFormat.IBACKUP_ENVELOPE
                objectSubValues > 0 -> DetectedJsonFormat.NESTED_OBJECT_CODES
                numericKeys > 0 && numericKeys >= namedKeys -> DetectedJsonFormat.CODE_BASED_BACKUP
                namedKeys > 0 -> DetectedJsonFormat.NAME_BASED_BACKUP
                else -> DetectedJsonFormat.UNKNOWN
            }

            val builtInMap = builtInIndex?.universalByCode
                ?: HashSet<String>(builtInFlags.size.coerceAtLeast(16)).apply {
                    for (f in builtInFlags) add(f.code.trim())
                }.associateWith { Unit }
            val customMap = customIndex?.universalByCode
                ?: HashSet<String>(customFlags.size.coerceAtLeast(16)).apply {
                    for (f in customFlags) add(f.code.trim())
                }.associateWith { Unit }

            var builtInMatches = 0
            var customMatches = 0
            val checkCustom = customFlags.isNotEmpty() || customIndex != null
            for (c in detectedCodes) {
                if (builtInMap.containsKey(c)) builtInMatches++
                if (checkCustom && customMap.containsKey(c)) customMatches++
            }
            val builtInRate = if (detectedCodes.isEmpty()) 0f else (builtInMatches.toFloat() / detectedCodes.size) * 100f
            val customRate = if (detectedCodes.isEmpty() || !checkCustom) 0f else (customMatches.toFloat() / detectedCodes.size) * 100f

            val recommended = if (checkCustom && customRate > builtInRate) {
                CodeToNameMappingSource.CUSTOM
            } else {
                CodeToNameMappingSource.BUILT_IN
            }

            JsonFormatDetectionReport(
                format = format,
                totalTopKeys = targetMap.size,
                numericCodeKeys = numericKeys,
                alreadyNamedKeys = namedKeys,
                hasQeOverrides = hasQe,
                hasNestedBackupEnvelope = hasBackupEnvelope,
                validationIssues = validationIssues,
                recommendedSource = recommended,
                builtInMatchRate = builtInRate,
                customMatchRate = customRate
            )
        } catch (e: Exception) {
            JsonFormatDetectionReport(
                format = DetectedJsonFormat.UNKNOWN,
                totalTopKeys = 0,
                numericCodeKeys = 0,
                alreadyNamedKeys = 0,
                hasQeOverrides = false,
                hasNestedBackupEnvelope = false,
                validationIssues = listOf(e.message ?: "Failed to parse JSON"),
                recommendedSource = CodeToNameMappingSource.BUILT_IN,
                builtInMatchRate = 0f,
                customMatchRate = 0f
            )
        }
    }

    /**
     * #11-#15, #19-#38 Full advanced conversion supporting:
     * - Multiple JSON structures (colon arrays, nested objects, iBackup envelopes)
     * - Manual code corrections overlay
     * - Ambiguous & multi-match collision detection
     * - Selective universal, subflag, include/exclude categories
     * - Null / Empty / Strict value-type / Key-order / Unknown-property preservation
     * - Entry-level progress callback, SHA-256 checksums, verification, and diff report
     */
    fun convertAdvanced(
        inputJson: String,
        mappingFlags: List<UniversalFlag>,
        manualCorrections: List<ManualCodeCorrection> = emptyList(),
        options: CodeToNameConversionOptions = CodeToNameConversionOptions(),
        onEntryProgress: ((processed: Int, total: Int) -> Unit)? = null,
        mappingIndex: MappingIndex? = null,
        preferredStyle: JsonFormatStyle? = null
    ): Result<AdvancedCodeToNameResult> {
        val trimmed = inputJson.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Input JSON is empty."))
        }

        val startNs = System.nanoTime()
        return try {
            val rawRootMap = JsonCodeToNameEngine.parseOrderedJson(trimmed)
            val isIbackupEnvelope = rawRootMap.containsKey("backup") && rawRootMap["backup"] is Map<*, *>
            @Suppress("UNCHECKED_CAST")
            val rawTargetMap: LinkedHashMap<String, Any?> = if (isIbackupEnvelope) {
                rawRootMap["backup"] as LinkedHashMap<String, Any?>
            } else {
                rawRootMap
            }

            // Use O(1) MappingIndex when available and detect duplicate universal names only for keys actually colliding
            val fastIndex = if (mappingIndex != null && mappingIndex.flags === mappingFlags) mappingIndex else null
            val universalByCode: Map<String, UniversalFlag> = fastIndex?.universalByCode
                ?: HashMap<String, UniversalFlag>(mappingFlags.size.coerceAtLeast(16)).apply {
                    for (flag in mappingFlags) {
                        val c = flag.code.trim()
                        if (c.isNotEmpty() && !containsKey(c)) put(c, flag)
                    }
                }

            val collidingUniversals = HashMap<String, MutableList<UniversalFlag>>()
            run {
                val firstByCode = HashMap<String, UniversalFlag>(mappingFlags.size.coerceAtLeast(16))
                for (flag in mappingFlags) {
                    val c = flag.code.trim()
                    val existing = firstByCode[c]
                    if (existing == null) {
                        firstByCode[c] = flag
                    } else if (existing.name != flag.name) {
                        val list = collidingUniversals.getOrPut(c) { ArrayList<UniversalFlag>(2).apply { add(existing) } }
                        list.add(flag)
                    }
                }
            }
            val collisions = ArrayList<MappingCollisionItem>(collidingUniversals.size)
            val recordedSubCollisions = HashSet<String>()
            for ((code, group) in collidingUniversals) {
                val distinctNames = group.map { it.name }.distinct()
                if (distinctNames.size > 1) {
                    collisions.add(MappingCollisionItem(scope = "UNIVERSAL", code = code, candidateNames = distinctNames))
                }
            }

            val manualUniversalMap = if (options.useManualCorrections) {
                manualCorrections.filter { it.scope == "UNIVERSAL" && it.assignedName.isNotBlank() }
                    .associateBy { it.universalCode.trim() }
            } else emptyMap()

            val manualSubMap = if (options.useManualCorrections) {
                manualCorrections.filter { it.scope == "SUBFLAG" && it.assignedName.isNotBlank() }
                    .associateBy { "${it.universalCode.trim()}::${it.subFlagCode.trim()}" }
            } else emptyMap()

            val convertedFlags = ArrayList<ConvertedUniversalFlag>()
            val unmappedItems = ArrayList<UnmappedCodeItem>()
            val preservedRawEntries = LinkedHashMap<String, Any?>()
            val orderedConvertedMap = LinkedHashMap<String, Any?>()
            val diffItems = ArrayList<CodeToNameDiffItem>()
            val flagCategories = LinkedHashMap<String, String>()
            val seenUniversalCodes = HashSet<String>()
            val errorMessages = ArrayList<String>()

            var totalUniversalCount = 0
            var totalSubFlagCount = 0
            var mappedUniversalCount = 0
            var mappedSubFlagCount = 0
            var unmappedUniversalCount = 0
            var unmappedSubflagCount = 0
            var duplicateUniversalCount = 0
            var duplicateSubFlagCount = 0

            var exactUniMatches = 0
            var manualUniOverrides = 0
            var ambiguousUniCount = 0
            var exactSubMatches = 0
            var manualSubOverrides = 0
            var ambiguousSubCount = 0

            var nullPreservedCount = 0
            var emptyPreservedCount = 0
            var inputNonFlagCount = 0
            var outputNonFlagCount = 0

            val totalEntries = rawTargetMap.size
            var processedCount = 0

            for ((key, value) in rawTargetMap) {
                processedCount++
                if (processedCount % 100 == 0 || processedCount == totalEntries) {
                    onEntryProgress?.invoke(processedCount, totalEntries)
                }

                val cleanKey = key.trim()
                val potentialCode = cleanKey.substringBefore(':').trim()
                val hasNumericPrefix = potentialCode.isNotEmpty() && potentialCode.all { it.isDigit() } &&
                    cleanKey != "_qe_overrides_" && cleanKey != "qe_overrides"

                // Recognize either list of colon entries or nested object subflag map (#3)
                if (hasNumericPrefix && (value is List<*> || value is Map<*, *>)) {
                    totalUniversalCount++
                    val isDupUniversal = !seenUniversalCodes.add(potentialCode)
                    if (isDupUniversal) duplicateUniversalCount++

                    val candidates = collidingUniversals[potentialCode]
                    if (candidates != null) ambiguousUniCount++

                    val mappedUniversal = universalByCode[potentialCode]
                    val manualUni = manualUniversalMap[potentialCode]
                    val resolvedUniName = manualUni?.assignedName ?: mappedUniversal?.name
                    val isUniversalMapped = resolvedUniName != null
                    val detectedCat = when {
                        mappedUniversal != null -> mappedUniversal.category
                        resolvedUniName != null -> MetaConfigParser.detectCategory(resolvedUniName)
                        else -> "Other"
                    }
                    flagCategories[potentialCode] = detectedCat

                    // Check category include/exclude & selective universal conversion (#25, #27, #28)
                    val allowedByInclude = options.includeOnlyCategories.isEmpty() || options.includeOnlyCategories.contains(detectedCat)
                    val blockedByExclude = options.excludeCategories.contains(detectedCat)
                    val allowedBySelectiveUni = options.selectedUniversalCodes == null || options.selectedUniversalCodes.contains(potentialCode)
                    val shouldConvertUniversal = allowedByInclude && !blockedByExclude && allowedBySelectiveUni

                    if (shouldConvertUniversal && isUniversalMapped) {
                        mappedUniversalCount++
                        if (manualUni != null) manualUniOverrides++ else exactUniMatches++
                    } else {
                        unmappedUniversalCount++
                    }

                    val outputKey = if (shouldConvertUniversal && resolvedUniName != null) {
                        "$potentialCode:$resolvedUniName"
                    } else {
                        cleanKey
                    }

                    val localSubMap = if (fastIndex == null && candidates == null && mappedUniversal != null && mappedUniversal.subFlags.isNotEmpty()) {
                        mappedUniversal.subFlags.associateBy { it.code.trim() }
                    } else null

                    if (outputKey != cleanKey) {
                        diffItems.add(
                            CodeToNameDiffItem(
                                scope = "UNIVERSAL",
                                parentCode = potentialCode,
                                originalKeyOrEntry = cleanKey,
                                convertedKeyOrEntry = outputKey,
                                category = detectedCat
                            )
                        )
                    }

                    val subFlagEntries = ArrayList<ConvertedSubFlag>()
                    val seenSubCodesInFlag = HashSet<String>()

                    if (value is List<*>) {
                        if (value.isEmpty()) emptyPreservedCount++
                        val outputSubValues = ArrayList<Any?>(value.size)

                        for (rawItem in value) {
                            // Strictly preserve JSON null items (#33)
                            if (rawItem == null) {
                                nullPreservedCount++
                                totalSubFlagCount++
                                outputSubValues.add(null)
                                subFlagEntries.add(
                                    ConvertedSubFlag(
                                        numericCode = "null",
                                        resolvedName = null,
                                        value = "null",
                                        originalEntryString = "null",
                                        formattedOutputString = "null",
                                        isMapped = false
                                    )
                                )
                                continue
                            }

                            val rawStr = rawItem.toString().trim()
                            totalSubFlagCount++
                            val (subCode, subValue) = JsonCodeToNameEngine.parseSubFlagCodeAndValue(rawStr)
                            if (subValue.isEmpty()) emptyPreservedCount++

                            if (!seenSubCodesInFlag.add(subCode)) duplicateSubFlagCount++

                            val mappedSub = when {
                                candidates != null -> {
                                    val subCandidates = candidates.flatMap { it.subFlags }.filter { it.code.trim() == subCode }
                                    val distinctSubNames = subCandidates.map { it.name }.distinct()
                                    if (distinctSubNames.size > 1) {
                                        ambiguousSubCount++
                                        val colKey = "$potentialCode::$subCode"
                                        if (recordedSubCollisions.add(colKey)) {
                                            collisions.add(
                                                MappingCollisionItem(
                                                    scope = "SUBFLAG",
                                                    code = subCode,
                                                    parentCode = potentialCode,
                                                    candidateNames = distinctSubNames
                                                )
                                            )
                                        }
                                    }
                                    subCandidates.firstOrNull()
                                }
                                fastIndex != null -> fastIndex.subByParentAndCode[MappingIndex.composeKey(potentialCode, subCode)]
                                else -> localSubMap?.get(subCode)
                            }
                            val manualSub = manualSubMap["$potentialCode::$subCode"]
                            val resolvedSubName = manualSub?.assignedName ?: mappedSub?.name
                            val subAllowed = shouldConvertUniversal && !options.excludedSubFlagKeys.contains("$potentialCode::$subCode")
                            val isSubMapped = subAllowed && resolvedSubName != null

                            if (isSubMapped) {
                                mappedSubFlagCount++
                                if (manualSub != null) manualSubOverrides++ else exactSubMatches++
                            } else {
                                unmappedSubflagCount++
                                unmappedItems.add(
                                    UnmappedCodeItem(
                                        universalCode = potentialCode,
                                        universalName = resolvedUniName,
                                        subFlagCode = subCode,
                                        rawEntry = rawStr,
                                        isUniversalUnmapped = !isUniversalMapped
                                    )
                                )
                            }

                            // Strict value-type preservation if non-string JSON primitive was inside list (#31)
                            val formattedOutValue: Any = if (rawItem !is String && !isSubMapped) {
                                rawItem
                            } else if (isSubMapped) {
                                val formatted = JsonCodeToNameEngine.formatSubFlagOutput(subCode, resolvedSubName!!, subValue)
                                if (formatted != rawStr) {
                                    diffItems.add(
                                        CodeToNameDiffItem(
                                            scope = "SUBFLAG",
                                            parentCode = potentialCode,
                                            originalKeyOrEntry = rawStr,
                                            convertedKeyOrEntry = formatted,
                                            category = detectedCat
                                        )
                                    )
                                }
                                formatted
                            } else {
                                rawStr
                            }

                            subFlagEntries.add(
                                ConvertedSubFlag(
                                    numericCode = subCode,
                                    resolvedName = resolvedSubName,
                                    value = subValue,
                                    originalEntryString = rawStr,
                                    formattedOutputString = formattedOutValue.toString(),
                                    isMapped = isSubMapped
                                )
                            )
                            outputSubValues.add(formattedOutValue)
                        }

                        orderedConvertedMap[outputKey] = outputSubValues
                    } else if (value is Map<*, *>) {
                        // Nested object structure: preserve exact primitive types (Boolean, Number, Null, String) (#3, #31, #32, #33)
                        if (value.isEmpty()) emptyPreservedCount++
                        val outSubMap = LinkedHashMap<String, Any?>(value.size)
                        for ((subK, subV) in value) {
                            val subCode = subK.toString().trim()
                            totalSubFlagCount++
                            if (subV == null) nullPreservedCount++
                            if (subV is String && subV.isEmpty()) emptyPreservedCount++

                            val mappedSub = when {
                                candidates != null -> candidates.asSequence().flatMap { it.subFlags.asSequence() }.firstOrNull { it.code.trim() == subCode }
                                fastIndex != null -> fastIndex.subByParentAndCode[MappingIndex.composeKey(potentialCode, subCode)]
                                else -> localSubMap?.get(subCode)
                            }
                            val manualSub = manualSubMap["$potentialCode::$subCode"]
                            val resolvedSubName = manualSub?.assignedName ?: mappedSub?.name
                            val subAllowed = shouldConvertUniversal && !options.excludedSubFlagKeys.contains("$potentialCode::$subCode")
                            val isSubMapped = subAllowed && resolvedSubName != null

                            if (isSubMapped) {
                                mappedSubFlagCount++
                                if (manualSub != null) manualSubOverrides++ else exactSubMatches++
                            } else {
                                unmappedSubflagCount++
                                unmappedItems.add(
                                    UnmappedCodeItem(
                                        universalCode = potentialCode,
                                        universalName = resolvedUniName,
                                        subFlagCode = subCode,
                                        rawEntry = "$subCode: $subV",
                                        isUniversalUnmapped = !isUniversalMapped
                                    )
                                )
                            }

                            val outSubKey = if (isSubMapped) "$subCode:$resolvedSubName" else subCode
                            outSubMap[outSubKey] = subV
                            subFlagEntries.add(
                                ConvertedSubFlag(
                                    numericCode = subCode,
                                    resolvedName = resolvedSubName,
                                    value = subV?.toString() ?: "null",
                                    originalEntryString = "$subCode: $subV",
                                    formattedOutputString = "$outSubKey: $subV",
                                    isMapped = isSubMapped
                                )
                            )
                        }
                        orderedConvertedMap[outputKey] = outSubMap
                    }

                    convertedFlags.add(
                        ConvertedUniversalFlag(
                            numericCode = potentialCode,
                            resolvedName = resolvedUniName,
                            originalKey = cleanKey,
                            formattedKey = outputKey,
                            subFlags = subFlagEntries,
                            isMapped = isUniversalMapped && shouldConvertUniversal,
                            isDuplicate = isDupUniversal
                        )
                    )
                } else {
                    inputNonFlagCount++
                    if (value == null) nullPreservedCount++
                    if (value is List<*> && value.isEmpty()) emptyPreservedCount++
                    if (options.preserveUnknownProperties || cleanKey == "_qe_overrides_" || cleanKey == "qe_overrides") {
                        outputNonFlagCount++
                        preservedRawEntries[cleanKey] = value
                        orderedConvertedMap[cleanKey] = value
                    }
                }
            }

            // Re-wrap iBackup envelope if source was wrapped (#29, #30)
            val finalRootMap: Map<String, Any?> = if (isIbackupEnvelope) {
                LinkedHashMap(rawRootMap).apply {
                    put("backup", orderedConvertedMap)
                }
            } else {
                orderedConvertedMap
            }

            val buildBoth = preferredStyle == null || totalUniversalCount <= 500
            val prettyJson = if (buildBoth || preferredStyle == JsonFormatStyle.PRETTY) {
                JsonCodeToNameEngine.serializeOrderedJson(finalRootMap, JsonFormatStyle.PRETTY)
            } else ""
            val compactJson = if (buildBoth || preferredStyle == JsonFormatStyle.COMPACT) {
                JsonCodeToNameEngine.serializeOrderedJson(finalRootMap, JsonFormatStyle.COMPACT)
            } else ""

            val primaryOutForHash = prettyJson.ifEmpty { compactJson }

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

            val outputUniversal = convertedFlags.size
            val outputSub = convertedFlags.sumOf { it.totalSubFlags }
            val verification = EntryCountVerification(
                inputTopKeys = rawTargetMap.size,
                outputTopKeys = orderedConvertedMap.size,
                inputUniversalCount = totalUniversalCount,
                outputUniversalCount = outputUniversal,
                inputSubFlagCount = totalSubFlagCount,
                outputSubFlagCount = outputSub,
                inputNonFlagCount = inputNonFlagCount,
                outputNonFlagCount = outputNonFlagCount,
                nullPreservedCount = nullPreservedCount,
                emptyPreservedCount = emptyPreservedCount,
                isVerifiedMatch = totalUniversalCount == outputUniversal &&
                    totalSubFlagCount == outputSub &&
                    (!options.preserveUnknownProperties || inputNonFlagCount == outputNonFlagCount)
            )

            val confidenceReport = MappingConfidenceReport(
                exactUniversalMatches = exactUniMatches,
                manualUniversalOverrides = manualUniOverrides,
                ambiguousUniversalCodes = ambiguousUniCount,
                unmappedUniversalCodes = unmappedUniversalCount,
                exactSubFlagMatches = exactSubMatches,
                manualSubFlagOverrides = manualSubOverrides,
                ambiguousSubFlagCodes = ambiguousSubCount,
                unmappedSubFlagCodes = unmappedSubflagCount
            )

            val baseResult = CodeToNameResult(
                convertedJsonPretty = prettyJson,
                convertedJsonCompact = compactJson,
                stats = stats,
                convertedFlags = convertedFlags,
                unmappedItems = unmappedItems,
                preservedRawEntries = preservedRawEntries,
                errorMessages = errorMessages
            )

            com.example.data.perf.PerformanceDiagnosticsManager.recordTiming(
                toolId = "code_to_name",
                stage = com.example.data.perf.ProcessingStage.RESOLVING_NAMES,
                durationMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(0L),
                itemCount = totalUniversalCount
            )
            com.example.data.perf.PerformanceDiagnosticsManager.recordFileMetrics(
                trimmed.length.toLong(), totalUniversalCount, totalSubFlagCount
            )

            Result.success(
                AdvancedCodeToNameResult(
                    baseResult = baseResult,
                    inputChecksum = MetaToolsSharedUtils.sha256(trimmed),
                    outputChecksum = MetaToolsSharedUtils.sha256(primaryOutForHash),
                    verification = verification,
                    confidenceReport = confidenceReport,
                    collisions = collisions,
                    diffItems = diffItems,
                    flagCategories = flagCategories
                )
            )
        } catch (e: Exception) {
            com.example.data.perf.PerformanceDiagnosticsManager.recordFailure(
                "code_to_name", com.example.data.perf.ProcessingStage.PARSING_JSON, e
            )
            Result.failure(IllegalArgumentException("Failed to convert JSON: ${e.message}"))
        }
    }

    /**
     * #39 Tolerant recovery converter: attempts to extract valid `"code:": [...]` lines even from broken/truncated JSON.
     */
    fun recoverPartialJsonEntries(brokenText: String): String {
        val entryRegex = Regex(""""(\d+\s*:?)"\s*:\s*\[([^\]]*)\]""")
        val matches = entryRegex.findAll(brokenText).toList()
        if (matches.isEmpty()) return "{}"
        val map = LinkedHashMap<String, List<String>>()
        for (m in matches) {
            val key = m.groupValues[1].trim()
            val body = m.groupValues[2].trim()
            val items = if (body.isEmpty()) emptyList() else {
                Regex(""""([^"]*)"""").findAll(body).map { it.groupValues[1] }.toList()
            }
            map[key] = items
        }
        return JsonCodeToNameEngine.serializeOrderedJson(map, JsonFormatStyle.PRETTY)
    }

    /**
     * #6 Queue reordering helper.
     */
    fun moveBatchQueueItem(
        queue: List<BatchConversionItem>,
        index: Int,
        delta: Int
    ): List<BatchConversionItem> {
        val target = index + delta
        if (index !in queue.indices || target !in queue.indices) return queue
        val mutable = queue.toMutableList()
        val item = mutable.removeAt(index)
        mutable.add(target, item)
        return mutable
    }

    /**
     * #15, #40 Export Mapping Collisions Report & Batch Conversion Summary Report.
     */
    fun generateCollisionReport(collisions: List<MappingCollisionItem>, asJson: Boolean): String {
        if (asJson) {
            return JSONObject().apply {
                put("reportType", "Mapping Collision Report")
                put("count", collisions.size)
                put("collisions", JSONArray().apply {
                    collisions.forEach { c ->
                        put(JSONObject().apply {
                            put("scope", c.scope)
                            put("code", c.code)
                            put("parentCode", c.parentCode ?: JSONObject.NULL)
                            put("candidates", JSONArray(c.candidateNames))
                        })
                    }
                })
            }.toString(2)
        }
        return buildString {
            appendLine("=== Mapping Collision Report (${collisions.size}) ===")
            collisions.forEach { c ->
                val parentInfo = if (c.parentCode != null) " [Parent: ${c.parentCode}]" else ""
                appendLine("• [${c.scope}] Code ${c.code}$parentInfo -> ${c.candidateNames.joinToString(" | ")}")
            }
        }
    }

    fun generateBatchSummaryReport(items: List<BatchConversionItem>, asJson: Boolean): String {
        val completed = items.count { it.status == BatchItemStatus.COMPLETED }
        val failed = items.count { it.status == BatchItemStatus.FAILED }
        if (asJson) {
            return JSONObject().apply {
                put("reportType", "Code-to-Name Batch Conversion Summary")
                put("totalFiles", items.size)
                put("completed", completed)
                put("failed", failed)
                put("files", JSONArray().apply {
                    items.forEach { item ->
                        put(JSONObject().apply {
                            put("fileName", item.fileName)
                            put("status", item.status.name)
                            put("byteSize", item.byteSize)
                            item.result?.let { res ->
                                put("coveragePercent", res.baseResult.stats.mappingCoveragePercentage.toDouble())
                                put("totalUniversal", res.baseResult.stats.totalUniversalFlags)
                                put("totalSubFlags", res.baseResult.stats.totalSubFlags)
                                put("verifiedMatch", res.verification.isVerifiedMatch)
                                put("inputChecksum", res.inputChecksum)
                                put("outputChecksum", res.outputChecksum)
                            }
                            if (item.errorMessage != null) put("error", item.errorMessage)
                        })
                    }
                })
            }.toString(2)
        }
        return buildString {
            appendLine("=== MetaTools Code-to-Name Batch Summary ===")
            appendLine("Total Files: ${items.size} | Completed: $completed | Failed: $failed")
            items.forEach { item ->
                val res = item.result
                if (res != null) {
                    val cov = String.format(Locale.US, "%.1f%%", res.baseResult.stats.mappingCoveragePercentage)
                    appendLine("• ${item.fileName}: ${item.status.label} | Coverage=$cov | Verified=${res.verification.isVerifiedMatch} | SHA=${res.outputChecksum.take(12)}")
                } else {
                    appendLine("• ${item.fileName}: ${item.status.label}${item.errorMessage?.let { " ($it)" } ?: ""}")
                }
            }
        }
    }

    /**
     * #20, #21, #22 Manual corrections local persistence & export.
     */
    fun saveManualCorrections(context: Context, corrections: List<ManualCodeCorrection>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val arr = JSONArray()
        corrections.forEach { c ->
            arr.put(JSONObject().apply {
                put("id", c.id)
                put("scope", c.scope)
                put("universalCode", c.universalCode)
                put("subFlagCode", c.subFlagCode)
                put("assignedName", c.assignedName)
                put("updatedAt", c.updatedAt)
            })
        }
        prefs.edit().putString(KEY_MANUAL_CORRECTIONS, arr.toString()).apply()
    }

    fun loadManualCorrections(context: Context): List<ManualCodeCorrection> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_MANUAL_CORRECTIONS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                ManualCodeCorrection(
                    id = o.optString("id"),
                    scope = o.optString("scope", "UNIVERSAL"),
                    universalCode = o.optString("universalCode"),
                    subFlagCode = o.optString("subFlagCode", ""),
                    assignedName = o.optString("assignedName"),
                    updatedAt = o.optLong("updatedAt", 0L)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun exportManualCorrectionsAsMappingJson(corrections: List<ManualCodeCorrection>): String {
        val obj = JSONObject()
        val arr = JSONArray()
        corrections.filter { it.scope == "UNIVERSAL" }.forEach { uni ->
            val subs = corrections.filter { it.scope == "SUBFLAG" && it.universalCode == uni.universalCode }
            val entry = buildString {
                append("${uni.universalCode}:${uni.assignedName}")
                subs.forEach { s -> append(":${s.subFlagCode}:${s.assignedName}") }
            }
            arr.put(entry)
        }
        obj.put("manualCorrections", JSONArray().apply {
            corrections.forEach { c ->
                put(JSONObject().apply {
                    put("scope", c.scope)
                    put("universalCode", c.universalCode)
                    put("subFlagCode", c.subFlagCode)
                    put("assignedName", c.assignedName)
                })
            }
        })
        obj.put("mappingEntriesPreview", arr)
        return obj.toString(2)
    }

    /**
     * #39 Local failed conversion / session draft recovery.
     */
    fun saveRecoveryDraft(context: Context, draft: CodeToNameRecoveryDraft) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        // Cap draft at 400KB to keep SharedPreferences safe
        if (draft.inputJson.length > 400_000) return
        prefs.edit().putString(
            KEY_RECOVERY_DRAFT,
            JSONObject().apply {
                put("inputJson", draft.inputJson)
                put("fileName", draft.fileName)
                put("mappingSource", draft.mappingSource.name)
                put("timestamp", draft.timestamp)
            }.toString()
        ).apply()
    }

    fun loadRecoveryDraft(context: Context): CodeToNameRecoveryDraft? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_RECOVERY_DRAFT, null) ?: return null
        return try {
            val o = JSONObject(raw)
            CodeToNameRecoveryDraft(
                inputJson = o.getString("inputJson"),
                fileName = o.optString("fileName", "recovered.json"),
                mappingSource = runCatching { CodeToNameMappingSource.valueOf(o.optString("mappingSource")) }.getOrDefault(CodeToNameMappingSource.BUILT_IN),
                timestamp = o.optLong("timestamp", 0L)
            )
        } catch (_: Exception) {
            null
        }
    }
}
