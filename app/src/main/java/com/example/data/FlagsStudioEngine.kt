package com.example.data

import com.example.model.*
import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter
import okio.Buffer
import okio.HashingSource
import okio.buffer
import okio.source
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Core data, validation, typed-value, import/merge, comparison, export, and analytics engine
 * for the upgraded MetaTools Flags Tab Management Studio.
 *
 * Uses sparse baseline + working overlay architecture on top of the shared MappingIndex
 * so 50,000+ Universal Flags operate with O(1) toggle/edit updates and zero OOM spikes.
 */
object FlagsStudioEngine {

    private val INT_REGEX = Regex("""^[+-]?\d+$""")
    private val DECIMAL_REGEX = Regex("""^[+-]?(?:\d+\.?\d*|\.\d+)(?:[eE][+-]?\d+)?[fFdD]?$""")

    fun compositeKey(universalCode: String, subCode: String): String = "$universalCode::$subCode"

    // =========================================================================
    // 1. Typed Value Parsing & Strict Validation (Cat 5 & Cat 12)
    // =========================================================================

    fun parseSubEntry(rawEntry: String): Pair<String, FlagParamValue> {
        val trimmed = rawEntry.trim()
        val sepDouble = trimmed.indexOf(": :")
        val subCode: String
        val rawVal: String
        if (sepDouble >= 0) {
            subCode = trimmed.substring(0, sepDouble).trim()
            rawVal = trimmed.substring(sepDouble + 3).trim()
        } else {
            val sepSingle = trimmed.indexOf(':')
            if (sepSingle >= 0) {
                subCode = trimmed.substring(0, sepSingle).trim()
                rawVal = trimmed.substring(sepSingle + 1).trim()
            } else {
                subCode = trimmed
                rawVal = ""
            }
        }
        return subCode to inferTypedValueFromRaw(rawVal)
    }

    fun inferTypedValueFromRaw(rawVal: String): FlagParamValue {
        val trimmed = rawVal.trim()
        return when {
            trimmed.equals("true", ignoreCase = true) -> FlagParamValue.ofBoolean(true)
            trimmed.equals("false", ignoreCase = true) -> FlagParamValue.ofBoolean(false)
            trimmed.equals("null", ignoreCase = true) -> FlagParamValue.ofNull()
            trimmed.isEmpty() -> FlagParamValue.ofString("")
            INT_REGEX.matches(trimmed) -> {
                val asLong = trimmed.toLongOrNull()
                if (asLong != null) {
                    if (asLong in Int.MIN_VALUE..Int.MAX_VALUE) {
                        FlagParamValue.ofInteger(asLong.toInt())
                    } else {
                        FlagParamValue.ofLong(asLong)
                    }
                } else {
                    FlagParamValue.ofString(rawVal)
                }
            }
            DECIMAL_REGEX.matches(trimmed) -> {
                if (trimmed.endsWith("f", ignoreCase = true)) {
                    val f = trimmed.dropLast(1).toFloatOrNull()
                    if (f != null && f.isFinite()) FlagParamValue.ofFloat(f) else FlagParamValue.ofString(rawVal)
                } else {
                    val d = trimmed.toDoubleOrNull()
                    if (d != null && d.isFinite()) FlagParamValue.ofDouble(d) else FlagParamValue.ofString(rawVal)
                }
            }
            (trimmed.startsWith("{") && trimmed.endsWith("}")) ||
                (trimmed.startsWith("[") && trimmed.endsWith("]")) -> {
                if (isStrictJsonValid(trimmed)) {
                    FlagParamValue.ofJson(trimmed)
                } else {
                    FlagParamValue.ofString(rawVal)
                }
            }
            else -> FlagParamValue.ofString(rawVal)
        }
    }

    fun isStrictJsonValid(rawJson: String): Boolean {
        val t = rawJson.trim()
        if (t.isEmpty()) return false
        return try {
            val reader = JsonReader.of(Buffer().writeUtf8(t))
            reader.isLenient = false
            val token = reader.peek()
            if (token != JsonReader.Token.BEGIN_OBJECT && token != JsonReader.Token.BEGIN_ARRAY) {
                return false
            }
            reader.skipValue()
            reader.peek() == JsonReader.Token.END_DOCUMENT
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Strictly validates user input for the target data type.
     * Never silently coerces incompatible types or accepts NaN/Infinity/invalid JSON.
     */
    fun validateTypedInput(
        targetType: StudioParamDataType,
        rawInput: String
    ): Pair<FlagParamValue?, String?> {
        val trimmed = rawInput.trim()
        return when (targetType) {
            StudioParamDataType.UNSET -> null to null
            StudioParamDataType.NULL -> FlagParamValue.ofNull() to null
            StudioParamDataType.BOOLEAN -> when {
                trimmed.equals("true", ignoreCase = true) -> FlagParamValue.ofBoolean(true) to null
                trimmed.equals("false", ignoreCase = true) -> FlagParamValue.ofBoolean(false) to null
                else -> null to "Boolean requires exact 'true' or 'false'"
            }
            StudioParamDataType.STRING -> FlagParamValue.ofString(rawInput) to null
            StudioParamDataType.INTEGER -> {
                if (trimmed.isEmpty()) return null to "Integer value cannot be empty"
                val parsed = trimmed.toIntOrNull()
                    ?: return null to "Invalid Integer (must be between ${Int.MIN_VALUE} and ${Int.MAX_VALUE})"
                FlagParamValue.ofInteger(parsed) to null
            }
            StudioParamDataType.LONG -> {
                if (trimmed.isEmpty()) return null to "Long value cannot be empty"
                val parsed = trimmed.toLongOrNull()
                    ?: return null to "Invalid Long (must be a 64-bit integer)"
                FlagParamValue.ofLong(parsed) to null
            }
            StudioParamDataType.FLOAT -> {
                if (trimmed.isEmpty()) return null to "Float value cannot be empty"
                val clean = if (trimmed.endsWith("f", ignoreCase = true)) trimmed.dropLast(1) else trimmed
                val parsed = clean.toFloatOrNull()
                if (parsed == null || !parsed.isFinite()) {
                    null to "Invalid finite Float value"
                } else {
                    FlagParamValue.ofFloat(parsed) to null
                }
            }
            StudioParamDataType.DOUBLE -> {
                if (trimmed.isEmpty()) return null to "Double value cannot be empty"
                val clean = if (trimmed.endsWith("d", ignoreCase = true)) trimmed.dropLast(1) else trimmed
                val parsed = clean.toDoubleOrNull()
                if (parsed == null || !parsed.isFinite()) {
                    null to "Invalid finite Double value"
                } else {
                    FlagParamValue.ofDouble(parsed) to null
                }
            }
            StudioParamDataType.JSON -> {
                if (!isStrictJsonValid(rawInput)) {
                    null to "Invalid JSON syntax (expected valid JSON object {...} or array [...])"
                } else {
                    FlagParamValue.ofJson(trimmed) to null
                }
            }
            StudioParamDataType.UNKNOWN -> FlagParamValue(StudioParamDataType.UNKNOWN, rawInput) to null
        }
    }

    fun serializeRawSubEntry(
        subCode: String,
        value: FlagParamValue,
        rawKeyPrefix: String = subCode
    ): String {
        val valPart = when (value.type) {
            StudioParamDataType.BOOLEAN -> if (value.boolValue == true) "true" else "false"
            StudioParamDataType.NULL -> "null"
            StudioParamDataType.UNSET -> ""
            else -> value.rawText
        }
        return "$rawKeyPrefix: :$valPart"
    }

    // =========================================================================
    // 2. Lazy Runtime View Materialization (O(k) per flag)
    // =========================================================================

    fun buildUniversalRuntimeView(
        flag: UniversalFlag,
        baselineMap: Map<String, Map<String, BaselineSubParam>>,
        workingEdits: Map<String, WorkingSubEdit>,
        favoriteUniversalCodes: Set<String>,
        favoriteSubKeys: Set<String>,
        pinnedCodes: Set<String>,
        favoriteLabels: Map<String, String>,
        favoriteNotes: Map<String, String>,
        categoryOverrides: Map<String, String>,
        newFlagCodes: Set<String>,
        removedFlagCodes: Set<String>,
        updatedFlagCodes: Set<String>,
        newSubKeys: Set<String>,
        removedSubKeys: Set<String>,
        updatedSubKeys: Set<String>,
        matchedSubCodes: Set<String> = emptySet(),
        restrictToMatchedSubs: Boolean = false,
        isUnknownUniversal: Boolean = false,
        universalProvenanceMap: Map<String, BackupProvenanceRecord> = emptyMap(),
        subProvenanceMap: Map<String, BackupProvenanceRecord> = emptyMap(),
        backupSessionsById: Map<String, BackupImportSession> = emptyMap()
    ): UniversalFlagRuntimeView {
        val baseSubs = baselineMap[flag.code]
        val totalDefinedSubs = flag.subFlags.size
        val subStates = ArrayList<SubFlagRuntimeState>(
            if (restrictToMatchedSubs && matchedSubCodes.isNotEmpty()) matchedSubCodes.size else totalDefinedSubs
        )

        var enabledCnt = 0
        var disabledCnt = 0
        var modifiedCnt = 0
        var invalidCnt = if (flag.code.isBlank() || flag.name.isBlank()) 1 else 0
        var nonBoolCnt = 0
        var hasBoolOrUnset = false
        var firstMod: Long? = null
        var lastMod: Long? = null
        var modTotal = 0
        var lastSummary: String? = null

        val seenSubCodes = HashSet<String>(flag.subFlags.size + 4)
        val duplicateSubCodes = HashSet<String>()
        for (sf in flag.subFlags) {
            if (!seenSubCodes.add(sf.code)) duplicateSubCodes.add(sf.code)
        }

        // Track extra unknown sub-flags present in baseline/edits for this universal flag
        val definedCodes = seenSubCodes
        val extraBaselineSubs = baseSubs?.values?.filter { !definedCodes.contains(it.subCode) }.orEmpty()

        fun processSub(
            subCode: String,
            subName: String,
            isUnknownSub: Boolean
        ) {
            val compKey = compositeKey(flag.code, subCode)
            val baseParam = baseSubs?.get(subCode)
            val edit = workingEdits[compKey]
            val origVal = baseParam?.value
            val currVal = edit?.currentValue
            val effVal = currVal ?: origVal
            val effType = effVal?.type ?: StudioParamDataType.UNSET

            val isDup = duplicateSubCodes.contains(subCode)
            val isInvalidType = effType == StudioParamDataType.UNKNOWN ||
                effType == StudioParamDataType.NULL ||
                isDup ||
                subCode.isBlank() ||
                subName.isBlank()
            if (effType == StudioParamDataType.BOOLEAN) {
                hasBoolOrUnset = true
                if (effVal?.boolValue == true) enabledCnt++ else disabledCnt++
            } else if (effType == StudioParamDataType.UNSET) {
                hasBoolOrUnset = true
            } else {
                nonBoolCnt++
            }
            if (isInvalidType) invalidCnt++

            val isMod = currVal != null && currVal != origVal
            if (isMod) modifiedCnt++

            if (edit != null) {
                modTotal += edit.modificationCount
                val fAt = edit.firstModifiedAt
                val lAt = edit.lastModifiedAt
                if (firstMod == null || fAt < firstMod!!) firstMod = fAt
                if (lastMod == null || lAt >= lastMod!!) {
                    lastMod = lAt
                    lastSummary = edit.lastModifiedSummary
                }
            }

            if (!restrictToMatchedSubs || matchedSubCodes.isEmpty() || matchedSubCodes.contains(subCode)) {
                val isDup = duplicateSubCodes.contains(subCode)
                val sev = when {
                    effType == StudioParamDataType.UNKNOWN -> StudioValidationSeverity.ERROR
                    isDup || effType == StudioParamDataType.NULL -> StudioValidationSeverity.WARNING
                    else -> StudioValidationSeverity.VALID
                }
                val msg = when {
                    effType == StudioParamDataType.UNKNOWN -> "Unsupported parameter type"
                    isDup -> "Duplicate sub-flag code '$subCode'"
                    effType == StudioParamDataType.NULL -> "Parameter value is null"
                    else -> null
                }
                val subProv = subProvenanceMap[compKey]
                subStates.add(
                    SubFlagRuntimeState(
                        subCode = subCode,
                        subName = subName,
                        parentCode = flag.code,
                        parentName = flag.name,
                        category = categoryOverrides[flag.code] ?: flag.category,
                        originalValue = origVal,
                        currentValue = currVal,
                        isUnknownFromBackup = isUnknownSub || isUnknownUniversal || baseParam?.isUnknownSub == true,
                        isNewFromCompare = newSubKeys.contains(compKey),
                        isRemovedFromCompare = removedSubKeys.contains(compKey),
                        isUpdatedFromCompare = updatedSubKeys.contains(compKey),
                        firstModifiedAt = edit?.firstModifiedAt,
                        lastModifiedAt = edit?.lastModifiedAt,
                        modificationCount = edit?.modificationCount ?: 0,
                        lastModifiedSummary = edit?.lastModifiedSummary,
                        validationSeverity = sev,
                        validationMessage = msg,
                        isDuplicateWarning = isDup,
                        hasBackupSourceBadge = subProv?.enabledByBackup == true,
                        backupProvenance = subProv,
                        isModifiedAfterBackupImport = subProv?.manuallyModifiedAfterImport == true
                    )
                )
            }
        }

        for (sf in flag.subFlags) {
            processSub(sf.code, sf.name, isUnknownSub = false)
        }
        for (extra in extraBaselineSubs) {
            processSub(extra.subCode, extra.subName, isUnknownSub = true)
        }

        val totalSubs = flag.subFlags.size + extraBaselineSubs.size
        val derivedStatus = deriveUniversalStatus(
            totalSubFlags = totalSubs,
            enabledCount = enabledCnt,
            disabledCount = disabledCnt,
            nonBooleanCount = nonBoolCnt,
            invalidCount = invalidCnt
        )

        val anyFavSub = flag.subFlags.any { favoriteSubKeys.contains(compositeKey(flag.code, it.code)) }
        val effCat = categoryOverrides[flag.code] ?: flag.category
        val uProv = universalProvenanceMap[flag.code]
        val anySubHasBadge = subStates.any { it.hasBackupSourceBadge } ||
            (subProvenanceMap.isNotEmpty() && flag.subFlags.any { subProvenanceMap[compositeKey(flag.code, it.code)]?.enabledByBackup == true })
        val hasUniversalBackupBadge = (uProv?.enabledByBackup == true) || anySubHasBadge
        val isModAfterBackup = (uProv?.manuallyModifiedAfterImport == true) || subStates.any { it.isModifiedAfterBackupImport }
        val sessionName = uProv?.backupName?.takeIf { it.isNotBlank() }
            ?: uProv?.importSessionId?.let { backupSessionsById[it]?.backupName }

        return UniversalFlagRuntimeView(
            flag = flag,
            effectiveCategory = effCat,
            derivedStatus = derivedStatus,
            subFlags = subStates,
            totalSubFlagCount = totalSubs,
            enabledCount = enabledCnt,
            disabledCount = disabledCnt,
            modifiedCount = modifiedCnt,
            invalidCount = invalidCnt,
            nonBooleanCount = nonBoolCnt,
            isFavorite = favoriteUniversalCodes.contains(flag.code) || anyFavSub,
            isPinned = pinnedCodes.contains(flag.code),
            isUnknown = isUnknownUniversal,
            isNewFromCompare = newFlagCodes.contains(flag.code),
            isRemovedFromCompare = removedFlagCodes.contains(flag.code),
            isUpdatedFromCompare = updatedFlagCodes.contains(flag.code) || modifiedCnt > 0,
            matchedSubCodes = matchedSubCodes,
            firstModifiedAt = firstMod,
            lastModifiedAt = lastMod,
            totalModificationCount = modTotal,
            lastModifiedSummary = lastSummary,
            favoriteLabel = favoriteLabels[flag.code],
            favoriteNote = favoriteNotes[flag.code],
            hasBackupSourceBadge = hasUniversalBackupBadge,
            backupProvenance = uProv,
            isModifiedAfterBackupImport = isModAfterBackup,
            backupSessionName = sessionName
        )
    }

    /**
     * Accurately derives Universal Flag status from its actual supported parameters.
     * Never claims ALL_ENABLED when only a subset is enabled or when non-Boolean values exist alongside.
     */
    fun deriveUniversalStatus(
        totalSubFlags: Int,
        enabledCount: Int,
        disabledCount: Int,
        nonBooleanCount: Int,
        invalidCount: Int
    ): UniversalFlagDerivedStatus {
        val boolConfigured = enabledCount + disabledCount
        return when {
            invalidCount > 0 && enabledCount == 0 && disabledCount == 0 && nonBooleanCount == 0 ->
                UniversalFlagDerivedStatus.INVALID
            boolConfigured == 0 && nonBooleanCount > 0 ->
                UniversalFlagDerivedStatus.NON_BOOLEAN_ONLY
            boolConfigured == 0 ->
                UniversalFlagDerivedStatus.UNSET
            enabledCount > 0 && disabledCount == 0 && enabledCount == totalSubFlags ->
                UniversalFlagDerivedStatus.ALL_ENABLED
            enabledCount > 0 && disabledCount == 0 && nonBooleanCount == 0 && totalSubFlags > 0 && enabledCount < totalSubFlags ->
                UniversalFlagDerivedStatus.PARTIAL_ENABLED
            enabledCount > 0 && (disabledCount > 0 || nonBooleanCount > 0) ->
                UniversalFlagDerivedStatus.PARTIAL_ENABLED
            disabledCount > 0 && enabledCount == 0 ->
                UniversalFlagDerivedStatus.ALL_DISABLED
            else -> UniversalFlagDerivedStatus.UNSET
        }
    }

    // =========================================================================
    // 3. Streaming Import, Format Detection, Conflict & Validation Engine
    // =========================================================================

    fun previewImportText(
        rawJson: String,
        fileName: String,
        mappingIndex: MappingIndex?,
        currentBaseline: Map<String, Map<String, BaselineSubParam>>,
        currentWorkingEdits: Map<String, WorkingSubEdit>
    ): FlagsImportPreviewResult {
        val bytes = rawJson.toByteArray(Charsets.UTF_8)
        return previewImportStream(
            inputStream = ByteArrayInputStream(bytes),
            fileName = fileName,
            mappingIndex = mappingIndex,
            currentBaseline = currentBaseline,
            currentWorkingEdits = currentWorkingEdits
        )
    }

    fun previewImportStream(
        inputStream: InputStream,
        fileName: String,
        mappingIndex: MappingIndex?,
        currentBaseline: Map<String, Map<String, BaselineSubParam>>,
        currentWorkingEdits: Map<String, WorkingSubEdit>
    ): FlagsImportPreviewResult {
        return try {
            val hashing = HashingSource.sha256(inputStream.source())
            val buffered = hashing.buffer()
            val reader = JsonReader.of(buffered)
            reader.isLenient = true

            val rootToken = reader.peek()
            if (rootToken == JsonReader.Token.BEGIN_ARRAY) {
                return parseMappingArrayPreview(reader, fileName)
            }
            if (rootToken != JsonReader.Token.BEGIN_OBJECT) {
                return FlagsImportPreviewResult(
                    fileName = fileName,
                    detectedFormat = StudioConfigFormat.FLAT_JSON,
                    isValid = false,
                    errorMessage = "Root JSON must be an object {...} or mapping array [...]"
                )
            }

            var isIbackup = false
            var hasOverrides = false
            var projectName: String? = null
            val rawRootHeaderExtra = LinkedHashMap<String, String>()
            val rawBackupExtra = LinkedHashMap<String, String>()
            var qeOverridesRaw: String? = null
            val importedFavs = LinkedHashSet<String>()

            val rootParsedBaseline = LinkedHashMap<String, MutableMap<String, BaselineSubParam>>()
            val wrappedParsedBaseline = LinkedHashMap<String, MutableMap<String, BaselineSubParam>>()
            val unmappedFlags = ArrayList<UniversalFlag>()
            val orderedKeys = ArrayList<String>()
            val duplicateIds = ArrayList<String>()
            val seenRootKeys = HashSet<String>()
            val conflicts = ArrayList<StudioImportConflictItem>()
            val issues = ArrayList<StudioValidationIssue>()
            var invalidCnt = 0
            var dupCount = 0
            var totalSubInFile = 0

            fun readFlagArrayEntries(
                arrReader: JsonReader,
                rawKey: String,
                targetMap: MutableMap<String, MutableMap<String, BaselineSubParam>>
            ) {
                val uCode = rawKey.substringBefore(':').trim()
                val rawKeyName = rawKey.substringAfter(':', "").trim()
                val mappedUniversal = mappingIndex?.resolveUniversal(uCode)
                    ?: if (rawKeyName.isNotEmpty()) mappingIndex?.resolveUniversal(rawKeyName) else null
                val resolvedCode = mappedUniversal?.code ?: uCode
                val resolvedName = mappedUniversal?.name ?: rawKeyName.ifEmpty { "Unknown_$uCode" }
                val isUnmapped = mappedUniversal == null

                if (uCode.isEmpty()) {
                    invalidCnt++
                    issues.add(
                        StudioValidationIssue(
                            severity = StudioValidationSeverity.ERROR,
                            scope = "UNIVERSAL",
                            universalCode = rawKey,
                            universalName = resolvedName,
                            code = "MISSING_PARENT_ID",
                            message = "Universal entry '$rawKey' has an empty Stable ID"
                        )
                    )
                }

                val subMap = targetMap.getOrPut(resolvedCode) { LinkedHashMap() }
                val subSeen = HashSet<String>()

                arrReader.beginArray()
                while (arrReader.hasNext()) {
                    val itemTok = arrReader.peek()
                    if (itemTok != JsonReader.Token.STRING) {
                        val skipped = StreamingJsonIo.readCurrentValueAsRawJson(arrReader)
                        invalidCnt++
                        issues.add(
                            StudioValidationIssue(
                                severity = StudioValidationSeverity.WARNING,
                                scope = "SUBFLAG",
                                universalCode = resolvedCode,
                                universalName = resolvedName,
                                code = "NON_STRING_ARRAY_ELEMENT",
                                message = "Expected colon-delimited sub-flag string, found $itemTok ($skipped)"
                            )
                        )
                        continue
                    }
                    val rawStr = arrReader.nextString()
                    totalSubInFile++
                    val (sCode, parsedVal) = parseSubEntry(rawStr)
                    if (sCode.isEmpty()) {
                        invalidCnt++
                        issues.add(
                            StudioValidationIssue(
                                severity = StudioValidationSeverity.ERROR,
                                scope = "RELATIONSHIP",
                                universalCode = resolvedCode,
                                universalName = resolvedName,
                                code = "MISSING_SUBFLAG_CODE",
                                message = "Sub-flag entry '$rawStr' is missing its parameter code"
                            )
                        )
                        continue
                    }
                    if (!subSeen.add(sCode)) {
                        dupCount++
                        issues.add(
                            StudioValidationIssue(
                                severity = StudioValidationSeverity.WARNING,
                                scope = "SUBFLAG",
                                universalCode = resolvedCode,
                                universalName = resolvedName,
                                subCode = sCode,
                                code = "DUPLICATE_SUBFLAG_CODE",
                                message = "Duplicate sub-flag code '$sCode' inside '$resolvedName'"
                            )
                        )
                    }
                    val mappedSub = mappingIndex?.resolveSubFlag(resolvedCode, sCode)
                    val sName = mappedSub?.name ?: "param_$sCode"
                    subMap[sCode] = BaselineSubParam(
                        subCode = sCode,
                        subName = sName,
                        value = parsedVal,
                        rawKeyPrefix = sCode,
                        rawEntryString = rawStr,
                        isUnknownSub = mappedSub == null
                    )
                }
                arrReader.endArray()

                if (isUnmapped && resolvedCode.isNotEmpty()) {
                    val cat = MetaConfigParser.detectCategory(resolvedName)
                    val subs = subMap.values.map {
                        SubFlag(it.subCode, it.subName, resolvedCode, resolvedName, cat)
                    }
                    unmappedFlags.add(
                        UniversalFlag(
                            code = resolvedCode,
                            name = resolvedName,
                            subFlags = subs,
                            category = cat,
                            originalEntry = rawKey
                        )
                    )
                }
            }

            fun readWrappedFlagObject(objReader: JsonReader) {
                val seenWrapped = HashSet<String>()
                objReader.beginObject()
                while (objReader.hasNext()) {
                    val k = objReader.nextName()
                    if (!seenWrapped.add(k)) {
                        dupCount++
                        duplicateIds.add(k)
                    }
                    orderedKeys.add(k)
                    if (k == "_qe_overrides_" || k == "qe_overrides") {
                        qeOverridesRaw = StreamingJsonIo.readCurrentValueAsRawJson(objReader)
                        rawBackupExtra[k] = qeOverridesRaw!!
                        continue
                    }
                    if (objReader.peek() == JsonReader.Token.BEGIN_ARRAY) {
                        readFlagArrayEntries(objReader, k, wrappedParsedBaseline)
                    } else {
                        rawBackupExtra[k] = StreamingJsonIo.readCurrentValueAsRawJson(objReader)
                    }
                }
                objReader.endObject()
            }

            reader.beginObject()
            while (reader.hasNext()) {
                val key = reader.nextName()
                if (!seenRootKeys.add(key)) {
                    dupCount++
                    duplicateIds.add(key)
                }
                when (key) {
                    "info" -> {
                        isIbackup = true
                        rawRootHeaderExtra[key] = StreamingJsonIo.readCurrentValueAsRawJson(reader)
                    }
                    "manifest_version", "format", "host_package", "host_version",
                    "host_code", "schema_sha256", "schema_parameters" -> {
                        val v = StreamingJsonIo.readCurrentValueAsRawJson(reader)
                        rawRootHeaderExtra[key] = v
                    }
                    "project" -> {
                        val v = StreamingJsonIo.readCurrentValueAsRawJson(reader)
                        rawRootHeaderExtra[key] = v
                        projectName = v.trim('"')
                    }
                    "backup" -> {
                        isIbackup = true
                        if (reader.peek() == JsonReader.Token.BEGIN_OBJECT) {
                            readWrappedFlagObject(reader)
                        } else {
                            rawRootHeaderExtra[key] = StreamingJsonIo.readCurrentValueAsRawJson(reader)
                        }
                    }
                    "overrides" -> {
                        hasOverrides = true
                        if (reader.peek() == JsonReader.Token.BEGIN_OBJECT) {
                            readWrappedFlagObject(reader)
                        } else {
                            rawRootHeaderExtra[key] = StreamingJsonIo.readCurrentValueAsRawJson(reader)
                        }
                    }
                    "metatools_favorites", "favorites" -> {
                        if (reader.peek() == JsonReader.Token.BEGIN_ARRAY) {
                            reader.beginArray()
                            while (reader.hasNext()) {
                                if (reader.peek() == JsonReader.Token.STRING) {
                                    importedFavs.add(reader.nextString())
                                } else {
                                    reader.skipValue()
                                }
                            }
                            reader.endArray()
                        } else {
                            rawRootHeaderExtra[key] = StreamingJsonIo.readCurrentValueAsRawJson(reader)
                        }
                    }
                    "_qe_overrides_", "qe_overrides" -> {
                        qeOverridesRaw = StreamingJsonIo.readCurrentValueAsRawJson(reader)
                        rawBackupExtra[key] = qeOverridesRaw!!
                    }
                    else -> {
                        if (reader.peek() == JsonReader.Token.BEGIN_ARRAY) {
                            orderedKeys.add(key)
                            readFlagArrayEntries(reader, key, rootParsedBaseline)
                        } else {
                            rawRootHeaderExtra[key] = StreamingJsonIo.readCurrentValueAsRawJson(reader)
                        }
                    }
                }
            }
            reader.endObject()

            val effectiveBaseline = if (wrappedParsedBaseline.isNotEmpty()) wrappedParsedBaseline else rootParsedBaseline
            val format = when {
                isIbackup -> StudioConfigFormat.IBACKUP
                hasOverrides && projectName?.contains("hushgram", ignoreCase = true) == true -> StudioConfigFormat.HUSHGRAM_OVERRIDES
                hasOverrides -> StudioConfigFormat.INSTAAIR_OVERRIDES
                else -> StudioConfigFormat.FLAT_JSON
            }

            var newEntries = 0
            var updatedEntries = 0
            var universalsToEnable = 0
            var universalsToDisable = 0
            var subsToEnable = 0
            var subsToDisable = 0
            var unchangedCount = 0
            val previewEntries = ArrayList<BackupImportPreviewEntry>(minOf(totalSubInFile, 2000))

            for ((uCode, importedSubs) in effectiveBaseline) {
                val mappedU = mappingIndex?.resolveUniversal(uCode)
                val uName = mappedU?.name
                    ?: unmappedFlags.firstOrNull { it.code == uCode }?.name
                    ?: uCode
                val uCategory = mappedU?.category ?: MetaConfigParser.detectCategory(uName)
                val curSubs = currentBaseline[uCode]

                var uHasBackupEnable = false
                var uHasBackupBool = false
                var uCurHasEnabled = false
                if (mappedU != null) {
                    for (sf in mappedU.subFlags) {
                        val eff = currentWorkingEdits[compositeKey(uCode, sf.code)]?.currentValue ?: curSubs?.get(sf.code)?.value
                        if (eff?.type == StudioParamDataType.BOOLEAN && eff.boolValue == true) {
                            uCurHasEnabled = true
                            break
                        }
                    }
                } else if (curSubs != null) {
                    for ((sCode, baseP) in curSubs) {
                        val eff = currentWorkingEdits[compositeKey(uCode, sCode)]?.currentValue ?: baseP.value
                        if (eff.type == StudioParamDataType.BOOLEAN && eff.boolValue == true) {
                            uCurHasEnabled = true
                            break
                        }
                    }
                }

                for ((sCode, importedParam) in importedSubs) {
                    val comp = compositeKey(uCode, sCode)
                    val curEdit = currentWorkingEdits[comp]
                    val curVal = curEdit?.currentValue ?: curSubs?.get(sCode)?.value
                    val isBool = importedParam.value.type == StudioParamDataType.BOOLEAN
                    if (isBool) {
                        uHasBackupBool = true
                        if (importedParam.value.boolValue == true) uHasBackupEnable = true
                    }
                    val actionLabel = when {
                        curVal == importedParam.value -> {
                            unchangedCount++
                            "UNCHANGED"
                        }
                        isBool && importedParam.value.boolValue == true -> {
                            subsToEnable++
                            "ENABLE"
                        }
                        isBool && importedParam.value.boolValue == false -> {
                            subsToDisable++
                            "DISABLE"
                        }
                        curVal != null && curVal.type != importedParam.value.type -> "CONFLICT"
                        else -> "VALUE_UPDATE"
                    }
                    if (previewEntries.size < 2000) {
                        previewEntries.add(
                            BackupImportPreviewEntry(
                                compositeKey = comp,
                                universalCode = uCode,
                                universalName = uName,
                                category = uCategory,
                                subCode = sCode,
                                subName = importedParam.subName,
                                importedValue = importedParam.value,
                                currentValue = curVal,
                                isMapped = mappedU != null,
                                actionLabel = actionLabel
                            )
                        )
                    }

                    if (curVal == null) {
                        newEntries++
                    } else if (curVal != importedParam.value) {
                        updatedEntries++
                        val kind = if (curVal.type != importedParam.value.type) {
                            StudioConflictKind.TYPE_MISMATCH
                        } else {
                            StudioConflictKind.VALUE_DIFF
                        }
                        if (conflicts.size < 400) {
                            conflicts.add(
                                StudioImportConflictItem(
                                    universalCode = uCode,
                                    universalName = uName,
                                    subCode = sCode,
                                    subName = importedParam.subName,
                                    kind = kind,
                                    existingValueSummary = curVal.displayValue,
                                    importedValueSummary = importedParam.value.displayValue
                                )
                            )
                        }
                    }
                }
                if (uHasBackupEnable && !uCurHasEnabled) {
                    universalsToEnable++
                } else if (uHasBackupBool && !uHasBackupEnable && uCurHasEnabled) {
                    universalsToDisable++
                }
            }

            val errCnt = issues.count { it.severity == StudioValidationSeverity.ERROR }
            val warnCnt = issues.count { it.severity == StudioValidationSeverity.WARNING }
            val valReport = StudioValidationReport(
                isValid = errCnt == 0 && (effectiveBaseline.isNotEmpty() || importedFavs.isNotEmpty()),
                errorCount = errCnt,
                warningCount = warnCnt,
                infoCount = issues.count { it.severity == StudioValidationSeverity.INFO },
                totalFlagsChecked = effectiveBaseline.size,
                totalSubFlagsChecked = totalSubInFile,
                duplicateIdCount = dupCount,
                duplicateParamCount = dupCount,
                nullValueCount = effectiveBaseline.values.sumOf { m -> m.values.count { it.value.type == StudioParamDataType.NULL } },
                invalidRelationCount = issues.count { it.scope == "RELATIONSHIP" },
                issues = issues
            )

            val sha256 = hashing.hash.hex()
            val envelope = PreservedBackupEnvelope(
                fileName = fileName,
                detectedFormat = format,
                rawRootHeaderExtra = rawRootHeaderExtra,
                rawBackupExtra = rawBackupExtra,
                qeOverridesRaw = qeOverridesRaw,
                unmappedBackupFlags = unmappedFlags,
                unmappedBaselineParams = effectiveBaseline.filterKeys { k -> mappingIndex?.resolveUniversal(k) == null },
                orderedUniversalKeys = orderedKeys,
                duplicateIdentifiers = duplicateIds,
                checksumSha256 = sha256
            )

            FlagsImportPreviewResult(
                fileName = fileName,
                detectedFormat = format,
                isValid = effectiveBaseline.isNotEmpty() || importedFavs.isNotEmpty(),
                errorMessage = if (effectiveBaseline.isEmpty() && importedFavs.isEmpty()) "No valid MetaConfig override entries found in file" else null,
                totalUniversalInFile = effectiveBaseline.size,
                totalSubFlagsInFile = totalSubInFile,
                newEntriesCount = newEntries,
                updatedEntriesCount = updatedEntries,
                conflictCount = conflicts.size,
                duplicateCount = dupCount,
                invalidCount = invalidCnt,
                unmappedCount = unmappedFlags.size,
                hasQeOverrides = qeOverridesRaw != null,
                conflicts = conflicts,
                validationReport = valReport,
                parsedBaseline = effectiveBaseline,
                envelope = envelope,
                importedFavorites = importedFavs,
                universalsToEnableCount = universalsToEnable,
                universalsToDisableCount = universalsToDisable,
                subsToEnableCount = subsToEnable,
                subsToDisableCount = subsToDisable,
                unchangedCount = unchangedCount,
                previewEntries = previewEntries
            )
        } catch (e: Exception) {
            FlagsImportPreviewResult(
                fileName = fileName,
                detectedFormat = StudioConfigFormat.FLAT_JSON,
                isValid = false,
                errorMessage = e.localizedMessage ?: "Malformed JSON configuration"
            )
        }
    }

    private fun parseMappingArrayPreview(reader: JsonReader, fileName: String): FlagsImportPreviewResult {
        var count = 0
        var subCount = 0
        val previewBaseline = LinkedHashMap<String, MutableMap<String, BaselineSubParam>>()
        reader.beginArray()
        while (reader.hasNext()) {
            if (reader.peek() == JsonReader.Token.STRING) {
                val parsed = MetaConfigParser.parseEntry(reader.nextString())
                if (parsed != null) {
                    count++
                    val subMap = previewBaseline.getOrPut(parsed.code) { LinkedHashMap() }
                    parsed.subFlags.forEach { sf ->
                        subCount++
                        subMap[sf.code] = BaselineSubParam(sf.code, sf.name, FlagParamValue(StudioParamDataType.UNSET, ""))
                    }
                }
            } else {
                reader.skipValue()
            }
        }
        reader.endArray()
        return FlagsImportPreviewResult(
            fileName = fileName,
            detectedFormat = StudioConfigFormat.COLON_MAPPING_ARRAY,
            isValid = count > 0,
            errorMessage = if (count == 0) "Empty mapping array" else "Detected a MetaConfig mapping schema array ($count universal flags). To edit values, import an override/backup JSON or use Source Switcher to load this as the active mapping.",
            totalUniversalInFile = count,
            totalSubFlagsInFile = subCount,
            parsedBaseline = previewBaseline
        )
    }

    /**
     * Merges an import preview into current baseline & working edits using the selected merge policy & scope.
     */
    fun mergeImportedConfiguration(
        preview: FlagsImportPreviewResult,
        mergeMode: StudioImportMergeMode,
        scope: StudioImportScope,
        selectedCategory: String?,
        selectedUniversalCodes: Set<String>,
        favoriteUniversalCodes: Set<String>,
        mappingIndex: MappingIndex?,
        currentBaseline: Map<String, Map<String, BaselineSubParam>>,
        currentEdits: Map<String, WorkingSubEdit>,
        selectedEntryKeys: Set<String>? = null
    ): Triple<Map<String, Map<String, BaselineSubParam>>, Map<String, WorkingSubEdit>, Int> {
        val nextBaseline = LinkedHashMap<String, MutableMap<String, BaselineSubParam>>(currentBaseline.size + preview.parsedBaseline.size)
        currentBaseline.forEach { (k, v) -> nextBaseline[k] = LinkedHashMap(v) }
        val nextEdits = LinkedHashMap(currentEdits)
        val now = System.currentTimeMillis()
        var mergedCount = 0

        for ((uCode, importedSubs) in preview.parsedBaseline) {
            val uFlag = mappingIndex?.resolveUniversal(uCode)
            val cat = uFlag?.category ?: MetaConfigParser.detectCategory(uCode)
            when (scope) {
                StudioImportScope.CATEGORY_ONLY -> if (!selectedCategory.isNullOrBlank() && cat != selectedCategory) continue
                StudioImportScope.UNIVERSAL_ONLY -> if (!selectedUniversalCodes.contains(uCode)) continue
                StudioImportScope.FAVORITES_ONLY -> if (!favoriteUniversalCodes.contains(uCode)) continue
                StudioImportScope.ALL_ENTRIES, StudioImportScope.MODIFIED_ONLY -> Unit
            }

            val destSubMap = nextBaseline.getOrPut(uCode) { LinkedHashMap() }
            for ((sCode, importedParam) in importedSubs) {
                val comp = compositeKey(uCode, sCode)
                if (selectedEntryKeys != null && !selectedEntryKeys.contains(comp)) continue
                val existingEdit = nextEdits[comp]
                val existingBase = destSubMap[sCode]
                val existingEff = existingEdit?.currentValue ?: existingBase?.value

                if (scope == StudioImportScope.MODIFIED_ONLY && existingEff == importedParam.value) continue

                when (mergeMode) {
                    StudioImportMergeMode.SKIP_EXISTING -> {
                        if (existingEff == null) {
                            destSubMap[sCode] = importedParam
                            mergedCount++
                        }
                    }
                    StudioImportMergeMode.KEEP_EXISTING -> {
                        if (existingBase == null) {
                            destSubMap[sCode] = importedParam
                            if (existingEdit == null) mergedCount++
                        }
                    }
                    StudioImportMergeMode.REPLACE_AFTER_CONFIRM -> {
                        destSubMap[sCode] = importedParam
                        nextEdits[comp] = WorkingSubEdit(
                            universalCode = uCode,
                            universalName = uFlag?.name ?: uCode,
                            subCode = sCode,
                            subName = importedParam.subName,
                            category = cat,
                            currentValue = importedParam.value,
                            firstModifiedAt = existingEdit?.firstModifiedAt ?: now,
                            lastModifiedAt = now,
                            modificationCount = (existingEdit?.modificationCount ?: 0) + 1,
                            lastModifiedSummary = "Imported (${importedParam.value.displayValue})"
                        )
                        mergedCount++
                    }
                    StudioImportMergeMode.MERGE_COMPATIBLE -> {
                        if (existingEff == null || existingEff.type == importedParam.value.type || existingEff.type == StudioParamDataType.UNSET) {
                            destSubMap[sCode] = importedParam
                            if (existingEff != importedParam.value) {
                                nextEdits[comp] = WorkingSubEdit(
                                    universalCode = uCode,
                                    universalName = uFlag?.name ?: uCode,
                                    subCode = sCode,
                                    subName = importedParam.subName,
                                    category = cat,
                                    currentValue = importedParam.value,
                                    firstModifiedAt = existingEdit?.firstModifiedAt ?: now,
                                    lastModifiedAt = now,
                                    modificationCount = (existingEdit?.modificationCount ?: 0) + 1,
                                    lastModifiedSummary = "Merged (${importedParam.value.displayValue})"
                                )
                            }
                            mergedCount++
                        }
                    }
                }
            }
        }
        return Triple(nextBaseline, nextEdits, mergedCount)
    }

    // =========================================================================
    // 4. Configuration Validation (Category 12)
    // =========================================================================

    fun validateConfiguration(
        allFlags: List<UniversalFlag>,
        baselineMap: Map<String, Map<String, BaselineSubParam>>,
        workingEdits: Map<String, WorkingSubEdit>,
        envelope: PreservedBackupEnvelope?
    ): StudioValidationReport {
        val issues = ArrayList<StudioValidationIssue>()
        val seenCodes = HashSet<String>(allFlags.size)
        var dupIds = envelope?.duplicateIdentifiers?.size ?: 0
        var dupParams = 0
        var nullCount = 0
        var relErrors = 0
        var totalSub = 0

        for (uFlag in allFlags) {
            if (uFlag.code.isBlank() || uFlag.name.isBlank()) {
                issues.add(
                    StudioValidationIssue(
                        severity = StudioValidationSeverity.ERROR,
                        scope = "UNIVERSAL",
                        universalCode = uFlag.code,
                        universalName = uFlag.name,
                        code = "INVALID_UNIVERSAL_METADATA",
                        message = "Universal flag is missing Stable ID or Universe name"
                    )
                )
            }
            if (!seenCodes.add(uFlag.code)) {
                dupIds++
                issues.add(
                    StudioValidationIssue(
                        severity = StudioValidationSeverity.WARNING,
                        scope = "UNIVERSAL",
                        universalCode = uFlag.code,
                        universalName = uFlag.name,
                        code = "DUPLICATE_STABLE_ID",
                        message = "Duplicate Stable ID '${uFlag.code}' on '${uFlag.name}'"
                    )
                )
            }

            val subSeen = HashSet<String>(uFlag.subFlags.size)
            val baseSubs = baselineMap[uFlag.code]
            for (sf in uFlag.subFlags) {
                totalSub++
                if (sf.code.isBlank()) {
                    relErrors++
                    issues.add(
                        StudioValidationIssue(
                            severity = StudioValidationSeverity.ERROR,
                            scope = "RELATIONSHIP",
                            universalCode = uFlag.code,
                            universalName = uFlag.name,
                            subName = sf.name,
                            code = "INVALID_SUBFLAG_CODE",
                            message = "Sub-flag '${sf.name}' has blank parameter code"
                        )
                    )
                } else if (!subSeen.add(sf.code)) {
                    dupParams++
                    issues.add(
                        StudioValidationIssue(
                            severity = StudioValidationSeverity.WARNING,
                            scope = "SUBFLAG",
                            universalCode = uFlag.code,
                            universalName = uFlag.name,
                            subCode = sf.code,
                            subName = sf.name,
                            code = "DUPLICATE_PARAM_CODE",
                            message = "Duplicate parameter code '${sf.code}' in '${uFlag.name}'"
                        )
                    )
                }
                val eff = workingEdits[compositeKey(uFlag.code, sf.code)]?.currentValue ?: baseSubs?.get(sf.code)?.value
                if (eff != null) {
                    if (eff.type == StudioParamDataType.NULL) {
                        nullCount++
                        issues.add(
                            StudioValidationIssue(
                                severity = StudioValidationSeverity.INFO,
                                scope = "SUBFLAG",
                                universalCode = uFlag.code,
                                universalName = uFlag.name,
                                subCode = sf.code,
                                subName = sf.name,
                                code = "NULL_VALUE",
                                message = "${sf.name} holds an explicit null value"
                            )
                        )
                    } else if (eff.type == StudioParamDataType.UNKNOWN) {
                        issues.add(
                            StudioValidationIssue(
                                severity = StudioValidationSeverity.ERROR,
                                scope = "SUBFLAG",
                                universalCode = uFlag.code,
                                universalName = uFlag.name,
                                subCode = sf.code,
                                subName = sf.name,
                                code = "UNSUPPORTED_TYPE",
                                message = "Unsupported parameter value '${eff.rawText}'"
                            )
                        )
                    } else if (eff.type == StudioParamDataType.JSON && !isStrictJsonValid(eff.rawText)) {
                        issues.add(
                            StudioValidationIssue(
                                severity = StudioValidationSeverity.ERROR,
                                scope = "SUBFLAG",
                                universalCode = uFlag.code,
                                universalName = uFlag.name,
                                subCode = sf.code,
                                subName = sf.name,
                                code = "MALFORMED_JSON_PARAM",
                                message = "Malformed JSON parameter inside '${sf.name}'"
                            )
                        )
                    }
                }
            }
        }

        val errCnt = issues.count { it.severity == StudioValidationSeverity.ERROR }
        val warnCnt = issues.count { it.severity == StudioValidationSeverity.WARNING }
        val infoCnt = issues.count { it.severity == StudioValidationSeverity.INFO }
        return StudioValidationReport(
            isValid = errCnt == 0,
            errorCount = errCnt,
            warningCount = warnCnt,
            infoCount = infoCnt,
            totalFlagsChecked = allFlags.size,
            totalSubFlagsChecked = totalSub,
            duplicateIdCount = dupIds,
            duplicateParamCount = dupParams,
            nullValueCount = nullCount,
            invalidRelationCount = relErrors,
            issues = issues.take(500)
        )
    }

    // =========================================================================
    // 5. Export & Report Builders (Category 11)
    // =========================================================================

    fun suggestedExportFileName(
        scope: FlagsExportScope,
        format: FlagsExportFormat,
        categoryName: String? = null
    ): String {
        val ts = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val slug = when (scope) {
            FlagsExportScope.CATEGORY -> (categoryName ?: "category").lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "_")
            else -> scope.name.lowercase(Locale.ROOT)
        }
        return "metatools_flags_${slug}_$ts.${format.extension}"
    }

    fun exportConfiguration(
        scope: FlagsExportScope,
        format: FlagsExportFormat,
        allFlags: List<UniversalFlag>,
        baselineMap: Map<String, Map<String, BaselineSubParam>>,
        workingEdits: Map<String, WorkingSubEdit>,
        envelope: PreservedBackupEnvelope?,
        selectedUniversalCodes: Set<String>,
        selectedSubKeys: Set<String>,
        favoriteUniversalCodes: Set<String>,
        favoriteSubKeys: Set<String>,
        categoryOverrides: Map<String, String>,
        categoryFilter: String? = null
    ): Pair<String, Int> {
        val combinedFlags = if (envelope != null && envelope.unmappedBackupFlags.isNotEmpty()) {
            allFlags + envelope.unmappedBackupFlags
        } else {
            allFlags
        }

        val includedEntries = ArrayList<Pair<UniversalFlag, List<Pair<String, FlagParamValue>>>>()

        for (uFlag in combinedFlags) {
            val effCat = categoryOverrides[uFlag.code] ?: uFlag.category
            if (scope == FlagsExportScope.CATEGORY && !categoryFilter.isNullOrBlank() && effCat != categoryFilter) {
                continue
            }
            val baseSubs = baselineMap[uFlag.code]
            val subKeys = LinkedHashSet<String>()
            uFlag.subFlags.forEach { subKeys.add(it.code) }
            baseSubs?.keys?.forEach { subKeys.add(it) }

            val matchedSubs = ArrayList<Pair<String, FlagParamValue>>()
            for (sCode in subKeys) {
                val comp = compositeKey(uFlag.code, sCode)
                val baseVal = baseSubs?.get(sCode)?.value
                val editVal = workingEdits[comp]?.currentValue
                val effVal = editVal ?: baseVal ?: continue
                if (effVal.type == StudioParamDataType.UNSET) continue

                val include = when (scope) {
                    FlagsExportScope.ALL_FLAGS, FlagsExportScope.CATEGORY, FlagsExportScope.UNIVERSAL_ONLY -> true
                    FlagsExportScope.SELECTED ->
                        selectedUniversalCodes.contains(uFlag.code) || selectedSubKeys.contains(comp)
                    FlagsExportScope.MODIFIED -> editVal != null && editVal != baseVal
                    FlagsExportScope.UNMODIFIED -> editVal == null || editVal == baseVal
                    FlagsExportScope.FAVORITES ->
                        favoriteUniversalCodes.contains(uFlag.code) || favoriteSubKeys.contains(comp)
                    FlagsExportScope.ENABLED -> effVal.type == StudioParamDataType.BOOLEAN && effVal.boolValue == true
                    FlagsExportScope.DISABLED -> effVal.type == StudioParamDataType.BOOLEAN && effVal.boolValue == false
                    FlagsExportScope.SUBFLAGS_ONLY ->
                        selectedSubKeys.isEmpty() || selectedSubKeys.contains(comp)
                }
                if (include) {
                    matchedSubs.add(sCode to effVal)
                }
            }
            if (matchedSubs.isNotEmpty()) {
                includedEntries.add(uFlag to matchedSubs)
            }
        }

        return when (format) {
            FlagsExportFormat.JSON -> {
                val buf = Buffer()
                val w = JsonWriter.of(buf).apply { indent = "  " }
                val isWrappedBackup = envelope?.detectedFormat in setOf(
                    StudioConfigFormat.IBACKUP,
                    StudioConfigFormat.INSTAAIR_OVERRIDES,
                    StudioConfigFormat.HUSHGRAM_OVERRIDES
                ) && scope == FlagsExportScope.ALL_FLAGS

                fun writeFlagEntriesObject() {
                    w.beginObject()
                    if (envelope?.qeOverridesRaw != null && scope == FlagsExportScope.ALL_FLAGS) {
                        w.name("_qe_overrides_").jsonValue(envelope.qeOverridesRaw)
                    }
                    if (isWrappedBackup && envelope != null) {
                        for ((k, v) in envelope.rawBackupExtra) {
                            if (k != "_qe_overrides_" && k != "qe_overrides") {
                                w.name(k).jsonValue(v)
                            }
                        }
                    }
                    for ((uFlag, subs) in includedEntries) {
                        val key = if (uFlag.originalEntry.contains(':')) uFlag.code else uFlag.code
                        w.name(key).beginArray()
                        for ((sCode, sVal) in subs) {
                            val prefix = baselineMap[uFlag.code]?.get(sCode)?.rawKeyPrefix ?: sCode
                            w.value(serializeRawSubEntry(sCode, sVal, prefix))
                        }
                        w.endArray()
                    }
                    w.endObject()
                }

                if (isWrappedBackup && envelope != null) {
                    w.beginObject()
                    for ((k, v) in envelope.rawRootHeaderExtra) {
                        w.name(k).jsonValue(v)
                    }
                    val wrapperKey = if (envelope.detectedFormat == StudioConfigFormat.IBACKUP) "backup" else "overrides"
                    w.name(wrapperKey)
                    writeFlagEntriesObject()
                    w.endObject()
                } else {
                    writeFlagEntriesObject()
                }
                buf.readUtf8() to includedEntries.size
            }
            FlagsExportFormat.TXT -> {
                val sb = StringBuilder(2048)
                sb.appendLine("MetaTools v3.42.76 — ${scope.label}")
                sb.appendLine("Universal Flags: ${includedEntries.size}")
                sb.appendLine("=".repeat(50))
                for ((uFlag, subs) in includedEntries) {
                    val effCat = categoryOverrides[uFlag.code] ?: uFlag.category
                    sb.appendLine("${uFlag.name} (${uFlag.code}) [$effCat]")
                    val subNameByCode = uFlag.subFlags.associate { it.code to it.name }
                    for ((sCode, sVal) in subs) {
                        val sName = subNameByCode[sCode] ?: "param_$sCode"
                        sb.appendLine("  - $sName ($sCode) [${sVal.type.shortTag}] = ${sVal.displayValue}")
                    }
                }
                sb.toString().trimEnd() to includedEntries.size
            }
            FlagsExportFormat.CSV -> {
                val sb = StringBuilder(2048)
                sb.appendLine("universal_code,universal_name,category,sub_code,sub_name,type,value,modified")
                fun csvEsc(v: String): String = "\"${v.replace("\"", "\"\"")}\""
                for ((uFlag, subs) in includedEntries) {
                    val effCat = categoryOverrides[uFlag.code] ?: uFlag.category
                    val subNameByCode = uFlag.subFlags.associate { it.code to it.name }
                    for ((sCode, sVal) in subs) {
                        val sName = subNameByCode[sCode] ?: "param_$sCode"
                        val isMod = workingEdits.containsKey(compositeKey(uFlag.code, sCode))
                        sb.append(csvEsc(uFlag.code)).append(',')
                            .append(csvEsc(uFlag.name)).append(',')
                            .append(csvEsc(effCat)).append(',')
                            .append(csvEsc(sCode)).append(',')
                            .append(csvEsc(sName)).append(',')
                            .append(csvEsc(sVal.type.name)).append(',')
                            .append(csvEsc(sVal.rawText)).append(',')
                            .append(isMod).append('\n')
                    }
                }
                sb.toString().trimEnd() to includedEntries.size
            }
        }
    }

    fun exportSingleFlagDetails(view: UniversalFlagRuntimeView): String {
        val sb = StringBuilder(512)
        sb.appendLine("Universal Flag: ${view.flag.name}")
        sb.appendLine("Stable ID: ${view.flag.code}")
        sb.appendLine("Category: ${view.effectiveCategory}")
        sb.appendLine("Derived Status: ${view.derivedStatus.label}")
        sb.appendLine("Sub-Flags: ${view.totalSubFlagCount} (Enabled: ${view.enabledCount}, Disabled: ${view.disabledCount}, Modified: ${view.modifiedCount})")
        sb.appendLine("-".repeat(44))
        for (sf in view.subFlags) {
            sb.appendLine("- ${sf.subName} (${sf.subCode}) [${sf.effectiveType.shortTag}]: ${sf.effectiveValue?.displayValue ?: "Unset"}")
            if (sf.isModified) {
                sb.appendLine("    Original: ${sf.originalValue?.displayValue ?: "Unset"}")
            }
        }
        return sb.toString().trimEnd()
    }

    fun exportFavoritesBundle(
        favoriteUniversalCodes: Set<String>,
        favoriteSubKeys: Set<String>,
        pinnedCodes: Set<String>,
        labels: Map<String, String>,
        notes: Map<String, String>
    ): String {
        val buf = Buffer()
        val w = JsonWriter.of(buf).apply { indent = "  " }
        w.beginObject()
        w.name("app_version").value("3.42.76")
        w.name("metatools_favorites").beginArray()
        favoriteUniversalCodes.forEach { w.value(it) }
        w.endArray()
        w.name("favorite_sub_keys").beginArray()
        favoriteSubKeys.forEach { w.value(it) }
        w.endArray()
        w.name("pinned_codes").beginArray()
        pinnedCodes.forEach { w.value(it) }
        w.endArray()
        w.name("labels").beginObject()
        labels.forEach { (k, v) -> w.name(k).value(v) }
        w.endObject()
        w.name("notes").beginObject()
        notes.forEach { (k, v) -> w.name(k).value(v) }
        w.endObject()
        w.endObject()
        return buf.readUtf8()
    }

    fun exportHistoryReport(entries: List<FlagsHistoryEntry>): String {
        val df = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val sb = StringBuilder(2048)
        sb.appendLine("MetaTools Flags Studio Modification History (${entries.size} entries)")
        sb.appendLine("=".repeat(56))
        for (e in entries) {
            val ts = df.format(Date(e.timestamp))
            val undoneTag = if (e.isUndone) " [UNDONE]" else ""
            sb.appendLine("[$ts] ${e.operation.label}$undoneTag • ${e.universalName} (${e.universalCode})")
            if (e.subName != null) {
                sb.appendLine("  Sub-Flag: ${e.subName} (${e.subCode ?: ""})")
            }
            sb.appendLine("  ${e.previousValueSummary} -> ${e.newValueSummary} (Source: ${e.sourceLabel})")
        }
        return sb.toString().trimEnd()
    }

    fun exportValidationReport(report: StudioValidationReport): String {
        val sb = StringBuilder(1024)
        sb.appendLine("MetaTools Flags Studio Validation Report")
        sb.appendLine("Valid: ${report.isValid} | Errors: ${report.errorCount} | Warnings: ${report.warningCount} | Info: ${report.infoCount}")
        sb.appendLine("Checked: ${report.totalFlagsChecked} Universal / ${report.totalSubFlagsChecked} Sub-Flags")
        sb.appendLine("Duplicates (IDs/Params): ${report.duplicateIdCount} / ${report.duplicateParamCount} | Nulls: ${report.nullValueCount} | Relations: ${report.invalidRelationCount}")
        sb.appendLine("=".repeat(56))
        for (issue in report.issues) {
            sb.appendLine("[${issue.severity.name}] ${issue.code} | ${issue.universalName} (${issue.universalCode}): ${issue.message}")
        }
        return sb.toString().trimEnd()
    }

    // =========================================================================
    // 6. Configuration Comparison & Analytics (Categories 9 & 13)
    // =========================================================================

    fun compareOriginalVsCurrent(
        allFlags: List<UniversalFlag>,
        baselineMap: Map<String, Map<String, BaselineSubParam>>,
        workingEdits: Map<String, WorkingSubEdit>,
        categoryOverrides: Map<String, String>
    ): FlagsConfigComparisonReport {
        val items = ArrayList<FlagsConfigComparisonItem>()
        val catCounts = LinkedHashMap<String, Int>()
        var added = 0
        var removed = 0
        var modified = 0
        var typeChanged = 0

        val flagByCode = allFlags.associateBy { it.code }
        for ((compKey, edit) in workingEdits) {
            val uCode = edit.universalCode
            val sCode = edit.subCode
            val orig = baselineMap[uCode]?.get(sCode)?.value
            val cur = edit.currentValue
            if (cur == orig) continue

            val cat = categoryOverrides[uCode] ?: flagByCode[uCode]?.category ?: edit.category
            catCounts[cat] = (catCounts[cat] ?: 0) + 1

            val kind = when {
                orig == null || orig.type == StudioParamDataType.UNSET -> {
                    added++; "ADDED"
                }
                cur == null || cur.type == StudioParamDataType.UNSET -> {
                    removed++; "REMOVED"
                }
                orig.type != cur.type -> {
                    typeChanged++; modified++; "TYPE_CHANGED"
                }
                else -> {
                    modified++; "MODIFIED"
                }
            }
            items.add(
                FlagsConfigComparisonItem(
                    universalCode = uCode,
                    universalName = edit.universalName,
                    category = cat,
                    subCode = sCode,
                    subName = edit.subName,
                    changeKind = kind,
                    leftSummary = orig?.displayValue ?: "Unset",
                    rightSummary = cur?.displayValue ?: "Unset"
                )
            )
        }

        val unchanged = (allFlags.sumOf { it.subFlags.size } - added - removed - modified).coerceAtLeast(0)
        return FlagsConfigComparisonReport(
            leftLabel = "Original Configuration",
            rightLabel = "Current Working State",
            addedCount = added,
            removedCount = removed,
            modifiedCount = modified,
            unchangedCount = unchanged,
            typeChangeCount = typeChanged,
            duplicateCount = 0,
            missingParentCount = 0,
            categoryCounts = catCounts,
            items = items
        )
    }

    fun exportComparisonReportText(report: FlagsConfigComparisonReport): String {
        val sb = StringBuilder(2048)
        sb.appendLine("MetaTools Configuration Comparison: ${report.leftLabel} vs ${report.rightLabel}")
        sb.appendLine("Added: ${report.addedCount} | Removed: ${report.removedCount} | Modified: ${report.modifiedCount} | Type Changes: ${report.typeChangeCount} | Unchanged: ${report.unchangedCount}")
        sb.appendLine("=".repeat(56))
        report.items.forEach { item ->
            sb.appendLine("[${item.changeKind}] ${item.universalName} (${item.universalCode}) -> ${item.subName ?: ""} (${item.subCode ?: ""})")
            sb.appendLine("  Before: ${item.leftSummary}  |  After: ${item.rightSummary}")
        }
        return sb.toString().trimEnd()
    }

    fun computeAnalytics(
        allFlags: List<UniversalFlag>,
        baselineMap: Map<String, Map<String, BaselineSubParam>>,
        workingEdits: Map<String, WorkingSubEdit>,
        favoriteUniversalCodes: Set<String>,
        favoriteSubKeys: Set<String>,
        newFlagCodes: Set<String>,
        removedFlagCodes: Set<String>,
        updatedFlagCodes: Set<String>,
        validationReport: StudioValidationReport?,
        historyEntries: List<FlagsHistoryEntry>,
        categoryOverrides: Map<String, String>
    ): FlagsAnalyticsReport {
        var totalSubs = 0
        var configuredSubs = 0
        var enabledSubs = 0
        var disabledSubs = 0
        var modifiedUniversals = 0
        var modifiedSubs = 0
        val typeDist = LinkedHashMap<StudioParamDataType, Int>()
        val catRowsMap = LinkedHashMap<String, IntArray>() // [uCount, sCount, enCount, disCount, modCount]
        val mostModified = ArrayList<Pair<String, Int>>()

        for (uFlag in allFlags) {
            val cat = categoryOverrides[uFlag.code] ?: uFlag.category
            val row = catRowsMap.getOrPut(cat) { IntArray(5) }
            row[0]++
            val baseSubs = baselineMap[uFlag.code]
            var flagModCount = 0
            var flagModTotalHist = 0
            for (sf in uFlag.subFlags) {
                totalSubs++
                row[1]++
                val comp = compositeKey(uFlag.code, sf.code)
                val baseVal = baseSubs?.get(sf.code)?.value
                val edit = workingEdits[comp]
                val eff = edit?.currentValue ?: baseVal
                val effType = eff?.type ?: StudioParamDataType.UNSET
                typeDist[effType] = (typeDist[effType] ?: 0) + 1
                if (eff != null && eff.type != StudioParamDataType.UNSET) {
                    configuredSubs++
                    if (eff.type == StudioParamDataType.BOOLEAN) {
                        if (eff.boolValue == true) {
                            enabledSubs++; row[2]++
                        } else {
                            disabledSubs++; row[3]++
                        }
                    }
                }
                if (edit != null && edit.currentValue != baseVal) {
                    modifiedSubs++
                    flagModCount++
                    row[4]++
                    flagModTotalHist += edit.modificationCount
                }
            }
            if (flagModCount > 0) {
                modifiedUniversals++
                mostModified.add("${uFlag.name} (${uFlag.code})" to maxOf(flagModCount, flagModTotalHist))
            }
        }

        val catRows = catRowsMap.entries.map { (cat, arr) ->
            FlagsCategoryAnalyticsRow(
                category = cat,
                universalCount = arr[0],
                subFlagCount = arr[1],
                enabledCount = arr[2],
                disabledCount = arr[3],
                modifiedCount = arr[4]
            )
        }

        val recentCats = historyEntries.asSequence()
            .filter { !it.isUndone }
            .map { it.category }
            .distinct()
            .take(8)
            .toList()

        val changePct = if (totalSubs == 0) 0f else (modifiedSubs.toFloat() / totalSubs.toFloat()) * 100f
        val integrity = if (validationReport == null) {
            "Not yet validated"
        } else if (validationReport.isValid) {
            "Healthy (${validationReport.warningCount} warnings)"
        } else {
            "${validationReport.errorCount} Errors / ${validationReport.warningCount} Warnings"
        }

        return FlagsAnalyticsReport(
            totalUniversalFlags = allFlags.size,
            totalSubFlags = totalSubs,
            configuredSubFlags = configuredSubs,
            enabledSubFlags = enabledSubs,
            disabledSubFlags = disabledSubs,
            modifiedUniversalFlags = modifiedUniversals,
            modifiedSubFlags = modifiedSubs,
            unmodifiedUniversalFlags = (allFlags.size - modifiedUniversals).coerceAtLeast(0),
            favoriteUniversalCount = favoriteUniversalCodes.size,
            favoriteSubCount = favoriteSubKeys.size,
            newFlagCount = newFlagCodes.size,
            removedFlagCount = removedFlagCodes.size,
            updatedFlagCount = updatedFlagCodes.size + modifiedUniversals,
            invalidCount = validationReport?.errorCount ?: 0,
            changePercentage = changePct,
            typeDistribution = typeDist,
            categoryBreakdown = catRows,
            mostModifiedFlags = mostModified.sortedByDescending { it.second }.take(12),
            recentlyChangedCategories = recentCats,
            integritySummary = integrity
        )
    }

    fun exportAnalyticsReportText(report: FlagsAnalyticsReport): String {
        val sb = StringBuilder(2048)
        sb.appendLine("MetaTools v3.42.76 — Flags Studio Analytics Report")
        sb.appendLine("=".repeat(56))
        sb.appendLine("Total Universal Flags: ${report.totalUniversalFlags}")
        sb.appendLine("Total Sub-Flags: ${report.totalSubFlags} (Configured: ${report.configuredSubFlags})")
        sb.appendLine("Enabled: ${report.enabledSubFlags} | Disabled: ${report.disabledSubFlags}")
        sb.appendLine("Modified Universal: ${report.modifiedUniversalFlags} | Modified Sub-Flags: ${report.modifiedSubFlags}")
        sb.appendLine("Favorites (Universal / Sub): ${report.favoriteUniversalCount} / ${report.favoriteSubCount}")
        sb.appendLine("New: ${report.newFlagCount} | Removed: ${report.removedFlagCount} | Updated: ${report.updatedFlagCount} | Invalid: ${report.invalidCount}")
        sb.appendLine(String.format(Locale.US, "Configuration Change %%: %.2f%%", report.changePercentage))
        sb.appendLine("Integrity Summary: ${report.integritySummary}")
        sb.appendLine()
        sb.appendLine("Data Type Distribution:")
        report.typeDistribution.forEach { (t, cnt) -> sb.appendLine("  - ${t.label}: $cnt") }
        sb.appendLine()
        sb.appendLine("Category Breakdown:")
        report.categoryBreakdown.take(66).forEach { r ->
            sb.appendLine("  - ${r.category}: ${r.universalCount} flags, ${r.subFlagCount} subs (en=${r.enabledCount}, dis=${r.disabledCount}, mod=${r.modifiedCount})")
        }
        return sb.toString().trimEnd()
    }
}
