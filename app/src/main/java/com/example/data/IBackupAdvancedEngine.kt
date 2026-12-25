package com.example.data

import android.content.Context
import com.example.model.BatchItemStatus
import com.example.model.ConversionMode
import com.example.model.ConversionPreview
import com.example.model.IBackupBackupDiffItem
import com.example.model.IBackupBatchQueueItem
import com.example.model.IBackupChangelogTemplate
import com.example.model.IBackupComparisonResult
import com.example.model.IBackupConversionVerification
import com.example.model.IBackupHistoryRecord
import com.example.model.IBackupInfo
import com.example.model.IBackupInputStructure
import com.example.model.IBackupMetadataDiffItem
import com.example.model.IBackupMetadataPreset
import com.example.model.IBackupRecoverySession
import com.example.model.IBackupStructureAnalysis
import com.example.model.IBackupValidationIssue
import com.example.model.IBackupValidationReport
import com.example.model.JsonFormatStyle
import com.example.model.ValidationSeverity
import kotlinx.coroutines.yield
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date
import java.util.UUID

object IBackupAdvancedEngine {

    private const val PREFS_NAME = "metatools_ibackup_advanced_v1"
    private const val KEY_PRESETS = "metadata_presets"
    private const val KEY_HISTORY = "conversion_history"
    private const val KEY_RECOVERY = "last_recovery_session"

    private val UUID_REGEX = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")
    private val ISO_DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d{1,6})?Z?$")

    val defaultChangelogTemplates: List<IBackupChangelogTemplate> = listOf(
        IBackupChangelogTemplate(
            id = "tpl_release",
            title = "Standard Release",
            content = "- Updated MetaConfig overrides\n- Verified flag stability on latest build\n- Preserved existing user preferences"
        ),
        IBackupChangelogTemplate(
            id = "tpl_hotfix",
            title = "Bugfix / Regression Fix",
            content = "- Disabled unstable experimental flags\n- Restored default playback & UI behavior\n- Verified clean JSON structure"
        ),
        IBackupChangelogTemplate(
            id = "tpl_clean",
            title = "Clean Backup Snapshot",
            content = "Converted and verified offline using MetaTools Backup Utility."
        )
    )

    /**
     * Analyzes input text to detect iBackup vs Code JSON vs Named JSON vs Custom JSON,
     * preserving nested structure stats, empty arrays, _qe_overrides_, duplicate keys, and SHA-256.
     */
    fun analyzeStructure(rawInput: String): IBackupStructureAnalysis {
        val trimmed = rawInput.trim()
        val inputHash = MetaToolsSharedUtils.sha256(rawInput)
        val byteSize = rawInput.length.toLong()
        if (trimmed.isEmpty()) {
            return IBackupStructureAnalysis(
                detectedStructure = IBackupInputStructure.INVALID,
                recommendedMode = ConversionMode.IBACKUP_TO_JSON,
                hasManifestVersion = false,
                manifestVersionValue = null,
                hasInfoBlock = false,
                hasBackupBlock = false,
                extraRootKeys = emptyList(),
                emptyArrayKeys = emptyList(),
                qeOverridesCount = 0,
                totalUniversalKeys = 0,
                totalSubFlagEntries = 0,
                numericUniversalCount = 0,
                namedUniversalCount = 0,
                unknownBackupPropertyCount = 0,
                duplicateRawJsonKeys = emptyList(),
                inputSha256 = inputHash,
                byteSize = byteSize
            )
        }

        val duplicateKeys = ArrayList<String>()
        return try {
            val reader = com.squareup.moshi.JsonReader.of(okio.Buffer().writeUtf8(trimmed))
            reader.isLenient = true
            if (reader.peek() != com.squareup.moshi.JsonReader.Token.BEGIN_OBJECT) {
                throw IllegalArgumentException("Root is not a JSON object")
            }

            var hasManifest = false
            var manifestVal: Int? = null
            var hasInfo = false
            var hasBackup = false
            val extraRoot = ArrayList<String>()
            val knownRoot = setOf("manifest_version", "info", "backup")

            // Accumulators when backup object is NOT separated yet
            val rootEmptyArrays = ArrayList<String>()
            var rootQeCount = 0
            var rootTotalUni = 0
            var rootTotalSub = 0
            var rootNumUni = 0
            var rootNamedUni = 0
            var rootUnknownProps = 0

            val bEmptyArrays = ArrayList<String>()
            var bQeCount = 0
            var bTotalUni = 0
            var bTotalSub = 0
            var bNumUni = 0
            var bNamedUni = 0
            var bUnknownProps = 0

            val seenRoot = HashSet<String>(32)
            reader.beginObject()
            while (reader.hasNext()) {
                val key = reader.nextName()
                if (!seenRoot.add(key) && duplicateKeys.size < 200) duplicateKeys.add("$.$key")
                if (key !in knownRoot) extraRoot.add(key)
                val peek = reader.peek()
                when {
                    key == "manifest_version" -> {
                        hasManifest = true
                        manifestVal = reader.nextString().toIntOrNull()
                    }
                    key == "info" && peek == com.squareup.moshi.JsonReader.Token.BEGIN_OBJECT -> {
                        hasInfo = true
                        reader.skipValue()
                    }
                    key == "backup" && peek == com.squareup.moshi.JsonReader.Token.BEGIN_OBJECT -> {
                        hasBackup = true
                        val seenBackup = HashSet<String>(256)
                        reader.beginObject()
                        while (reader.hasNext()) {
                            val bk = reader.nextName()
                            if (!seenBackup.add(bk) && duplicateKeys.size < 200) duplicateKeys.add("$.backup.$bk")
                            val bPeek = reader.peek()
                            if (bk == "_qe_overrides_" || bk == "qe_overrides") {
                                if (bPeek == com.squareup.moshi.JsonReader.Token.BEGIN_ARRAY) {
                                    var cnt = 0
                                    reader.beginArray()
                                    while (reader.hasNext()) { reader.skipValue(); cnt++ }
                                    reader.endArray()
                                    bQeCount += cnt
                                    if (cnt == 0) bEmptyArrays.add(bk)
                                } else {
                                    bUnknownProps++
                                    reader.skipValue()
                                }
                            } else if (bPeek == com.squareup.moshi.JsonReader.Token.BEGIN_ARRAY) {
                                bTotalUni++
                                var cnt = 0
                                reader.beginArray()
                                while (reader.hasNext()) { reader.skipValue(); cnt++ }
                                reader.endArray()
                                bTotalSub += cnt
                                if (cnt == 0) bEmptyArrays.add(bk)
                                val cleanKey = bk.substringBefore(':').trim()
                                if (cleanKey.isNotEmpty() && cleanKey.all { it.isDigit() }) bNumUni++ else bNamedUni++
                            } else {
                                bUnknownProps++
                                reader.skipValue()
                            }
                        }
                        reader.endObject()
                    }
                    else -> {
                        if (key == "_qe_overrides_" || key == "qe_overrides") {
                            if (peek == com.squareup.moshi.JsonReader.Token.BEGIN_ARRAY) {
                                var cnt = 0
                                reader.beginArray()
                                while (reader.hasNext()) { reader.skipValue(); cnt++ }
                                reader.endArray()
                                rootQeCount += cnt
                                if (cnt == 0) rootEmptyArrays.add(key)
                            } else {
                                rootUnknownProps++
                                reader.skipValue()
                            }
                        } else if (peek == com.squareup.moshi.JsonReader.Token.BEGIN_ARRAY) {
                            rootTotalUni++
                            var cnt = 0
                            reader.beginArray()
                            while (reader.hasNext()) { reader.skipValue(); cnt++ }
                            reader.endArray()
                            rootTotalSub += cnt
                            if (cnt == 0) rootEmptyArrays.add(key)
                            val cleanKey = key.substringBefore(':').trim()
                            if (cleanKey.isNotEmpty() && cleanKey.all { it.isDigit() }) rootNumUni++ else rootNamedUni++
                        } else {
                            rootUnknownProps++
                            reader.skipValue()
                        }
                    }
                }
            }
            reader.endObject()

            val emptyArrays = if (hasBackup) bEmptyArrays else rootEmptyArrays
            val qeCount = if (hasBackup) bQeCount else rootQeCount
            val totalUniversal = if (hasBackup) bTotalUni else rootTotalUni
            val totalSubEntries = if (hasBackup) bTotalSub else rootTotalSub
            val numericUniversals = if (hasBackup) bNumUni else rootNumUni
            val namedUniversals = if (hasBackup) bNamedUni else rootNamedUni
            val unknownProps = if (hasBackup) bUnknownProps else rootUnknownProps

            val structure = when {
                hasBackup || hasManifest || hasInfo -> IBackupInputStructure.IBACKUP_ENVELOPE
                numericUniversals > 0 && numericUniversals >= namedUniversals -> IBackupInputStructure.CODE_BASED_JSON
                namedUniversals > 0 -> IBackupInputStructure.NAME_BASED_JSON
                else -> IBackupInputStructure.MIXED_OR_CUSTOM_JSON
            }

            val recommended = if (structure == IBackupInputStructure.IBACKUP_ENVELOPE) {
                ConversionMode.IBACKUP_TO_JSON
            } else {
                ConversionMode.JSON_TO_IBACKUP
            }

            IBackupStructureAnalysis(
                detectedStructure = structure,
                recommendedMode = recommended,
                hasManifestVersion = hasManifest,
                manifestVersionValue = manifestVal,
                hasInfoBlock = hasInfo,
                hasBackupBlock = hasBackup,
                extraRootKeys = extraRoot,
                emptyArrayKeys = emptyArrays,
                qeOverridesCount = qeCount,
                totalUniversalKeys = totalUniversal,
                totalSubFlagEntries = totalSubEntries,
                numericUniversalCount = numericUniversals,
                namedUniversalCount = namedUniversals,
                unknownBackupPropertyCount = unknownProps,
                duplicateRawJsonKeys = duplicateKeys,
                inputSha256 = inputHash,
                byteSize = byteSize
            )
        } catch (_: Exception) {
            IBackupStructureAnalysis(
                detectedStructure = IBackupInputStructure.INVALID,
                recommendedMode = ConversionMode.IBACKUP_TO_JSON,
                hasManifestVersion = false,
                manifestVersionValue = null,
                hasInfoBlock = false,
                hasBackupBlock = false,
                extraRootKeys = emptyList(),
                emptyArrayKeys = emptyList(),
                qeOverridesCount = 0,
                totalUniversalKeys = 0,
                totalSubFlagEntries = 0,
                numericUniversalCount = 0,
                namedUniversalCount = 0,
                unknownBackupPropertyCount = 0,
                duplicateRawJsonKeys = duplicateKeys,
                inputSha256 = inputHash,
                byteSize = byteSize
            )
        }
    }

    /**
     * Validates manifest_version, info metadata block, release_id UUID, backup id / author id,
     * and backup map integrity for either iBackup extraction or JSON-to-iBackup wrapping.
     */
    fun validateIBackupOrJson(
        rawInput: String,
        targetMode: ConversionMode,
        metadataOverride: IBackupInfo? = null
    ): IBackupValidationReport {
        val issues = ArrayList<IBackupValidationIssue>()
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return IBackupValidationReport(
                isValidForConversion = false,
                manifestValid = false,
                metadataValid = false,
                releaseIdValid = false,
                backupIdValid = false,
                backupPayloadValid = false,
                issues = listOf(
                    IBackupValidationIssue(
                        field = "input",
                        severity = ValidationSeverity.ERROR,
                        message = "Input JSON content is empty."
                    )
                )
            )
        }

        val structureIssues = if (trimmed.length <= 2_000_000) {
            MetaToolsSharedUtils.validateJsonStructure(trimmed)
        } else emptyList()
        for (err in structureIssues) {
            issues.add(
                IBackupValidationIssue(
                    field = "json_syntax",
                    severity = if (err.startsWith("Duplicate key")) ValidationSeverity.WARNING else ValidationSeverity.ERROR,
                    message = err
                )
            )
        }

        val root = try {
            JsonCodeToNameEngine.parseOrderedJson(trimmed)
        } catch (e: Exception) {
            issues.add(
                IBackupValidationIssue(
                    field = "root",
                    severity = ValidationSeverity.ERROR,
                    message = "Root JSON object cannot be parsed: ${e.message}"
                )
            )
            return IBackupValidationReport(
                isValidForConversion = false,
                manifestValid = false,
                metadataValid = false,
                releaseIdValid = false,
                backupIdValid = false,
                backupPayloadValid = false,
                issues = issues
            )
        }

        var manifestValid = true
        var metadataValid = true
        var releaseIdValid = true
        var backupIdValid = true
        var backupPayloadValid = true

        if (targetMode == ConversionMode.IBACKUP_TO_JSON) {
            if (!root.containsKey("manifest_version")) {
                manifestValid = false
                issues.add(
                    IBackupValidationIssue(
                        field = "manifest_version",
                        severity = ValidationSeverity.INFO,
                        message = "No 'manifest_version' present; input will be treated as a plain backup JSON object."
                    )
                )
            } else {
                val mv = (root["manifest_version"] as? Number)?.toInt()
                if (mv == null || mv <= 0) {
                    manifestValid = false
                    issues.add(
                        IBackupValidationIssue(
                            field = "manifest_version",
                            severity = ValidationSeverity.WARNING,
                            message = "Invalid manifest_version '${root["manifest_version"]}'; expected positive integer (e.g., 2)."
                        )
                    )
                }
            }

            if (root.containsKey("backup") && root["backup"] !is Map<*, *>) {
                backupPayloadValid = false
                issues.add(
                    IBackupValidationIssue(
                        field = "backup",
                        severity = ValidationSeverity.ERROR,
                        message = "'backup' property exists but is not a JSON object."
                    )
                )
            }

            val infoMap = root["info"] as? Map<*, *>
            if (root.containsKey("info") && infoMap == null) {
                metadataValid = false
                issues.add(
                    IBackupValidationIssue(
                        field = "info",
                        severity = ValidationSeverity.WARNING,
                        message = "'info' property is present but not an object."
                    )
                )
            } else if (infoMap != null) {
                val relId = infoMap["release_id"]?.toString() ?: ""
                if (relId.isNotBlank() && !UUID_REGEX.matches(relId)) {
                    releaseIdValid = false
                    issues.add(
                        IBackupValidationIssue(
                            field = "info.release_id",
                            severity = ValidationSeverity.WARNING,
                            message = "release_id '$relId' is not a standard UUID.",
                            autoFixHint = "Regenerate UUID on export"
                        )
                    )
                }
                val idNum = (infoMap["id"] as? Number)?.toLong() ?: infoMap["id"]?.toString()?.toLongOrNull()
                if (idNum == null || idNum <= 0L) {
                    backupIdValid = false
                    issues.add(
                        IBackupValidationIssue(
                            field = "info.id",
                            severity = ValidationSeverity.WARNING,
                            message = "info.id is missing or non-positive."
                        )
                    )
                }
                val releaseDate = infoMap["release_date"]?.toString() ?: ""
                if (releaseDate.isNotBlank() && !ISO_DATE_REGEX.matches(releaseDate)) {
                    issues.add(
                        IBackupValidationIssue(
                            field = "info.release_date",
                            severity = ValidationSeverity.WARNING,
                            message = "release_date '$releaseDate' is not ISO-8601 UTC format."
                        )
                    )
                }
            }
        } else {
            val info = metadataOverride
            if (info != null) {
                if (info.name.isBlank()) {
                    metadataValid = false
                    issues.add(
                        IBackupValidationIssue(
                            field = "info.name",
                            severity = ValidationSeverity.WARNING,
                            message = "Backup name is blank; a default name will be used.",
                            autoFixHint = "Set backup name"
                        )
                    )
                }
                if (info.author.isBlank()) {
                    issues.add(
                        IBackupValidationIssue(
                            field = "info.author",
                            severity = ValidationSeverity.INFO,
                            message = "Author is blank; defaults to MetaTools."
                        )
                    )
                }
                if (!UUID_REGEX.matches(info.releaseId)) {
                    releaseIdValid = false
                    issues.add(
                        IBackupValidationIssue(
                            field = "info.release_id",
                            severity = ValidationSeverity.WARNING,
                            message = "Release ID is not a valid UUID.",
                            autoFixHint = "Auto-generate UUID"
                        )
                    )
                }
                if (info.id <= 0L) {
                    backupIdValid = false
                    issues.add(
                        IBackupValidationIssue(
                            field = "info.id",
                            severity = ValidationSeverity.WARNING,
                            message = "Backup ID must be positive."
                        )
                    )
                }
                if (info.version.isBlank()) {
                    issues.add(
                        IBackupValidationIssue(
                            field = "info.version",
                            severity = ValidationSeverity.WARNING,
                            message = "Version string is empty."
                        )
                    )
                }
            }
            if (root.isEmpty()) {
                backupPayloadValid = false
                issues.add(
                    IBackupValidationIssue(
                        field = "backup",
                        severity = ValidationSeverity.WARNING,
                        message = "Backup JSON object contains 0 entries."
                    )
                )
            }
        }

        val hasBlockingError = issues.any { it.severity == ValidationSeverity.ERROR }
        return IBackupValidationReport(
            isValidForConversion = !hasBlockingError,
            manifestValid = manifestValid,
            metadataValid = metadataValid,
            releaseIdValid = releaseIdValid,
            backupIdValid = backupIdValid,
            backupPayloadValid = backupPayloadValid,
            issues = issues
        )
    }

    /**
     * Ordered-key-preserving iBackup -> JSON conversion.
     * Strictly preserves original key order, booleans, numbers, nulls, strings, empty arrays,
     * _qe_overrides_ / qe_overrides, and unknown backup properties.
     */
    fun convertIbackupToJsonOrdered(
        inputContent: String,
        sourceFileName: String? = null,
        formatStyle: JsonFormatStyle = JsonFormatStyle.PRETTY
    ): Result<Triple<String, ConversionPreview, String>> {
        val trimmed = inputContent.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Input file content is empty."))
        }

        return try {
            val root = JsonCodeToNameEngine.parseOrderedJson(trimmed)
            @Suppress("UNCHECKED_CAST")
            val infoMap = root["info"] as? Map<String, Any?>
            val manifestVersion = (root["manifest_version"] as? Number)?.toInt()

            @Suppress("UNCHECKED_CAST")
            val backupMap: LinkedHashMap<String, Any?> = when {
                root.containsKey("backup") -> {
                    val candidate = root["backup"]
                    if (candidate is LinkedHashMap<*, *>) {
                        candidate as LinkedHashMap<String, Any?>
                    } else {
                        return Result.failure(
                            IllegalArgumentException("The 'backup' field exists but is not a valid JSON object.")
                        )
                    }
                }
                manifestVersion != null -> {
                    return Result.failure(
                        IllegalArgumentException("Invalid iBackup format: missing required 'backup' field.")
                    )
                }
                else -> root
            }

            val rawName = infoMap?.get("name")?.toString()?.trim().takeIf { !it.isNullOrBlank() }
                ?: sourceFileName?.substringBeforeLast('.')?.trim().takeIf { !it.isNullOrBlank() }
                ?: "converted_backup"

            val preview = calculateOrderedStats(
                backupMap = backupMap,
                backupName = rawName,
                mode = ConversionMode.IBACKUP_TO_JSON,
                author = infoMap?.get("author")?.toString() ?: "",
                version = infoMap?.get("version")?.toString() ?: "",
                releaseDate = infoMap?.get("release_date")?.toString() ?: "",
                changelog = infoMap?.get("changelog")?.toString() ?: ""
            )

            val formattedJson = JsonCodeToNameEngine.serializeOrderedJson(backupMap, formatStyle)
            val suggestedFileName = "${IBackupConverterEngine.sanitizeFileName(rawName)}.json"
            Result.success(Triple(formattedJson, preview, suggestedFileName))
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Failed to parse input as valid JSON: ${e.message}"))
        }
    }

    /**
     * Ordered-key-preserving JSON -> iBackup conversion.
     * Preserves every key order, data type, empty array, _qe_overrides_, and optional extra root properties.
     */
    fun convertJsonToIbackupOrdered(
        inputContent: String,
        info: IBackupInfo,
        formatStyle: JsonFormatStyle = JsonFormatStyle.PRETTY,
        preserveExtraRootProperties: Boolean = true
    ): Result<Triple<String, ConversionPreview, String>> {
        val trimmed = inputContent.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Input JSON content is empty."))
        }

        return try {
            val parsed = JsonCodeToNameEngine.parseOrderedJson(trimmed)
            @Suppress("UNCHECKED_CAST")
            val backupMap = if (parsed["backup"] is LinkedHashMap<*, *>) {
                parsed["backup"] as LinkedHashMap<String, Any?>
            } else {
                parsed
            }

            val root = LinkedHashMap<String, Any?>()
            root["manifest_version"] = 2

            val infoMap = LinkedHashMap<String, Any?>()
            infoMap["id"] = info.id
            infoMap["release_id"] = info.releaseId
            infoMap["name"] = info.name
            infoMap["author"] = info.author
            infoMap["author_id"] = info.authorId
            infoMap["version"] = info.version
            infoMap["release_date"] = info.releaseDate
            infoMap["changelog"] = info.changelog
            root["info"] = infoMap

            if (preserveExtraRootProperties && parsed["backup"] is Map<*, *>) {
                val known = setOf("manifest_version", "info", "backup")
                for ((k, v) in parsed) {
                    if (k !in known) {
                        root[k] = v
                    }
                }
            }

            root["backup"] = backupMap

            val preview = calculateOrderedStats(
                backupMap = backupMap,
                backupName = info.name,
                mode = ConversionMode.JSON_TO_IBACKUP,
                author = info.author,
                version = info.version,
                releaseDate = info.releaseDate,
                changelog = info.changelog
            )

            val formatted = JsonCodeToNameEngine.serializeOrderedJson(root, formatStyle)
            val suggestedFileName = "${IBackupConverterEngine.sanitizeFileName(info.name)}.ibackup"
            Result.success(Triple(formatted, preview, suggestedFileName))
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Input is not a valid JSON object: ${e.message}"))
        }
    }

    /**
     * Lossless ordered conversion from standard JSON, iBackup JSON, or InstaAir JSON
     * into the InstaAir-overrides JSON schema.
     */
    @Suppress("UNCHECKED_CAST")
    fun convertJsonToInstaAirOrdered(
        inputContent: String,
        sourceFileName: String? = null,
        formatStyle: JsonFormatStyle = JsonFormatStyle.PRETTY,
        hostPackage: String = "com.instagram.android",
        hostVersion: String = "",
        hostCode: Long = 0L
    ): Result<Triple<String, ConversionPreview, String>> {
        val trimmed = inputContent.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Input JSON content is empty."))
        }
        return try {
            val parsed = JsonCodeToNameEngine.parseOrderedJson(trimmed)
            val overridesMap: LinkedHashMap<String, Any?> = when {
                parsed["overrides"] is LinkedHashMap<*, *> -> parsed["overrides"] as LinkedHashMap<String, Any?>
                parsed["backup"] is LinkedHashMap<*, *> -> parsed["backup"] as LinkedHashMap<String, Any?>
                else -> parsed
            }
            val existingHost = parsed["host"] as? Map<*, *>
            val existingSchema = parsed["schema"] as? Map<*, *>
            val existingInfo = parsed["info"] as? Map<*, *>

            var paramCount = 0L
            for ((_, v) in overridesMap) {
                if (v is List<*>) paramCount += v.size
            }

            val overridesCompact = JsonCodeToNameEngine.serializeOrderedJson(overridesMap, JsonFormatStyle.COMPACT)
            val computedSha = MetaToolsSharedUtils.sha256(overridesCompact)

            val root = LinkedHashMap<String, Any?>()
            val project = (parsed["project"] as? String)?.takeIf { it.isNotBlank() } ?: "InstaAir-overrides"
            val format = ((parsed["format"] as? Number)?.toInt() ?: 1).takeIf { it > 0 } ?: 1
            root["project"] = project
            root["format"] = format

            val host = LinkedHashMap<String, Any?>()
            host["package"] = (existingHost?.get("package") as? String)?.takeIf { it.isNotBlank() } ?: hostPackage.trim()
            host["version"] = hostVersion.trim().ifBlank {
                (existingHost?.get("version") as? String)?.takeIf { it.isNotBlank() }
                    ?: (existingInfo?.get("version") as? String)
                    ?: ""
            }
            host["code"] = if (hostCode > 0L) hostCode else ((existingHost?.get("code") as? Number)?.toLong() ?: 0L)
            root["host"] = host

            val schema = LinkedHashMap<String, Any?>()
            schema["sha256"] = (existingSchema?.get("sha256") as? String)?.takeIf { it.isNotBlank() } ?: computedSha
            schema["parameters"] = ((existingSchema?.get("parameters") as? Number)?.toLong() ?: 0L).takeIf { it > 0L } ?: paramCount
            root["schema"] = schema

            root["overrides"] = overridesMap

            val rawName = (existingInfo?.get("name") as? String)?.trim().takeIf { !it.isNullOrBlank() }
                ?: sourceFileName?.substringBeforeLast('.')?.trim().takeIf { !it.isNullOrBlank() }
                ?: "instaair_backup"

            val preview = calculateOrderedStats(
                backupMap = overridesMap,
                backupName = rawName,
                mode = ConversionMode.JSON_TO_INSTAAIR_JSON,
                author = (existingInfo?.get("author") as? String) ?: "",
                version = host["version"] as? String ?: "",
                releaseDate = (existingInfo?.get("release_date") as? String) ?: "",
                changelog = (existingInfo?.get("changelog") as? String) ?: ""
            )

            val formatted = JsonCodeToNameEngine.serializeOrderedJson(root, formatStyle)
            val suggestedFileName = "${IBackupConverterEngine.sanitizeFileName(rawName)}_instaair.json"
            Result.success(Triple(formatted, preview, suggestedFileName))
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Input is not a valid JSON object: ${e.message}"))
        }
    }

    fun calculateOrderedStats(
        backupMap: Map<String, Any?>,
        backupName: String,
        mode: ConversionMode,
        author: String = "",
        version: String = "",
        releaseDate: String = "",
        changelog: String = ""
    ): ConversionPreview {
        var universalFlagCount = 0
        var subFlagEntryCount = 0
        for ((key, value) in backupMap) {
            if (value is List<*>) {
                if (key != "qe_overrides" && key != "_qe_overrides_") {
                    universalFlagCount++
                }
                subFlagEntryCount += value.size
            }
        }
        return ConversionPreview(
            backupName = backupName,
            totalUniversalFlags = universalFlagCount,
            totalSubFlagEntries = subFlagEntryCount,
            totalBackupEntries = backupMap.size,
            mode = mode,
            releaseVersion = version,
            author = author,
            releaseDate = releaseDate,
            changelog = changelog
        )
    }

    /**
     * Verifies pre-save integrity: compares backup payload counts, empty array & qe_overrides preservation,
     * and computes input/output SHA-256 checksums.
     */
    fun verifyConversion(inputContent: String, outputContent: String): IBackupConversionVerification {
        val warnings = ArrayList<String>()
        val inRoot = runCatching { JsonCodeToNameEngine.parseOrderedJson(inputContent) }.getOrNull()
        val outRoot = runCatching { JsonCodeToNameEngine.parseOrderedJson(outputContent) }.getOrNull()

        @Suppress("UNCHECKED_CAST")
        val inBackup = (inRoot?.get("backup") as? Map<String, Any?>) ?: inRoot.orEmpty()
        @Suppress("UNCHECKED_CAST")
        val outBackup = (outRoot?.get("backup") as? Map<String, Any?>) ?: outRoot.orEmpty()

        val inStats = calculateOrderedStats(inBackup, "", ConversionMode.IBACKUP_TO_JSON)
        val outStats = calculateOrderedStats(outBackup, "", ConversionMode.IBACKUP_TO_JSON)

        val inEmptyKeys = inBackup.filterValues { it is List<*> && it.isEmpty() }.keys
        val outEmptyKeys = outBackup.filterValues { it is List<*> && it.isEmpty() }.keys
        val emptyPreserved = inEmptyKeys.all { it in outEmptyKeys }
        if (!emptyPreserved) warnings.add("Some empty array entries were altered.")

        val inQe = inBackup["_qe_overrides_"] ?: inBackup["qe_overrides"]
        val outQe = outBackup["_qe_overrides_"] ?: outBackup["qe_overrides"]
        val qePreserved = (inQe == null) || (outQe != null)
        if (!qePreserved) warnings.add("QE overrides array was not preserved.")

        val countsMatch = inBackup.size == outBackup.size &&
            inStats.totalUniversalFlags == outStats.totalUniversalFlags &&
            inStats.totalSubFlagEntries == outStats.totalSubFlagEntries
        if (!countsMatch) {
            warnings.add("Entry count mismatch (in=${inBackup.size}, out=${outBackup.size}).")
        }

        return IBackupConversionVerification(
            inputBackupKeyCount = inBackup.size,
            outputBackupKeyCount = outBackup.size,
            inputUniversalFlags = inStats.totalUniversalFlags,
            outputUniversalFlags = outStats.totalUniversalFlags,
            inputSubFlagEntries = inStats.totalSubFlagEntries,
            outputSubFlagEntries = outStats.totalSubFlagEntries,
            emptyArraysPreserved = emptyPreserved,
            qeOverridesPreserved = qePreserved,
            countsMatchExactly = countsMatch,
            inputSha256 = MetaToolsSharedUtils.sha256(inputContent),
            outputSha256 = MetaToolsSharedUtils.sha256(outputContent),
            inputBytes = inputContent.toByteArray(Charsets.UTF_8).size.toLong(),
            outputBytes = outputContent.toByteArray(Charsets.UTF_8).size.toLong(),
            warnings = warnings
        )
    }

    /**
     * Extracts readable metadata preview from an iBackup JSON string.
     */
    fun extractMetadataInfo(rawInput: String): IBackupInfo? {
        return try {
            val root = JsonCodeToNameEngine.parseOrderedJson(rawInput)
            @Suppress("UNCHECKED_CAST")
            val info = root["info"] as? Map<String, Any?> ?: return null
            IBackupInfo(
                id = (info["id"] as? Number)?.toLong() ?: info["id"]?.toString()?.toLongOrNull() ?: 0L,
                releaseId = info["release_id"]?.toString() ?: "",
                name = info["name"]?.toString() ?: "",
                author = info["author"]?.toString() ?: "",
                authorId = (info["author_id"] as? Number)?.toLong() ?: info["author_id"]?.toString()?.toLongOrNull() ?: 0L,
                version = info["version"]?.toString() ?: "",
                releaseDate = info["release_date"]?.toString() ?: "",
                changelog = info["changelog"]?.toString() ?: ""
            )
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Compares two JSON/iBackup payloads separated into Metadata-Only Diff and Backup-Only Diff
     * (can compare before vs after conversion or two iBackup/JSON files).
     */
    fun comparePayloads(leftRaw: String, rightRaw: String): IBackupComparisonResult {
        val leftRoot = runCatching { JsonCodeToNameEngine.parseOrderedJson(leftRaw) }.getOrDefault(linkedMapOf())
        val rightRoot = runCatching { JsonCodeToNameEngine.parseOrderedJson(rightRaw) }.getOrDefault(linkedMapOf())

        val leftInfo = extractMetadataInfo(leftRaw)
        val rightInfo = extractMetadataInfo(rightRaw)

        val metadataDiffs = listOf(
            buildMetaDiff("manifest_version", leftRoot["manifest_version"]?.toString() ?: "-", rightRoot["manifest_version"]?.toString() ?: "-"),
            buildMetaDiff("id", leftInfo?.id?.toString() ?: "-", rightInfo?.id?.toString() ?: "-"),
            buildMetaDiff("release_id", leftInfo?.releaseId ?: "-", rightInfo?.releaseId ?: "-"),
            buildMetaDiff("name", leftInfo?.name ?: "-", rightInfo?.name ?: "-"),
            buildMetaDiff("author", leftInfo?.author ?: "-", rightInfo?.author ?: "-"),
            buildMetaDiff("author_id", leftInfo?.authorId?.toString() ?: "-", rightInfo?.authorId?.toString() ?: "-"),
            buildMetaDiff("version", leftInfo?.version ?: "-", rightInfo?.version ?: "-"),
            buildMetaDiff("release_date", leftInfo?.releaseDate ?: "-", rightInfo?.releaseDate ?: "-"),
            buildMetaDiff("changelog", leftInfo?.changelog ?: "-", rightInfo?.changelog ?: "-")
        )

        @Suppress("UNCHECKED_CAST")
        val leftBackup = (leftRoot["backup"] as? Map<String, Any?>) ?: leftRoot
        @Suppress("UNCHECKED_CAST")
        val rightBackup = (rightRoot["backup"] as? Map<String, Any?>) ?: rightRoot

        val allKeys = LinkedHashSet<String>().apply {
            addAll(leftBackup.keys)
            addAll(rightBackup.keys)
        }

        val backupDiffs = ArrayList<IBackupBackupDiffItem>()
        var added = 0
        var removed = 0
        var modified = 0
        var unchanged = 0

        for (key in allKeys) {
            val inLeft = leftBackup.containsKey(key)
            val inRight = rightBackup.containsKey(key)
            val lVal = leftBackup[key]
            val rVal = rightBackup[key]
            when {
                !inLeft && inRight -> {
                    added++
                    backupDiffs.add(IBackupBackupDiffItem(key, "ADDED", "-", summarizeBackupVal(rVal)))
                }
                inLeft && !inRight -> {
                    removed++
                    backupDiffs.add(IBackupBackupDiffItem(key, "REMOVED", summarizeBackupVal(lVal), "-"))
                }
                lVal != rVal -> {
                    modified++
                    backupDiffs.add(IBackupBackupDiffItem(key, "MODIFIED", summarizeBackupVal(lVal), summarizeBackupVal(rVal)))
                }
                else -> unchanged++
            }
        }

        return IBackupComparisonResult(
            metadataDiffs = metadataDiffs,
            backupDiffs = backupDiffs,
            addedBackupKeys = added,
            removedBackupKeys = removed,
            modifiedBackupKeys = modified,
            unchangedBackupKeys = unchanged
        )
    }

    private fun buildMetaDiff(field: String, left: String, right: String): IBackupMetadataDiffItem {
        return IBackupMetadataDiffItem(field = field, leftValue = left, rightValue = right, changed = left != right)
    }

    private fun summarizeBackupVal(value: Any?): String {
        return when (value) {
            null -> "null"
            is List<*> -> "${value.size} entries: ${value.take(3).joinToString(", ")}"
            is Map<*, *> -> "object(${value.size} keys)"
            else -> value.toString()
        }
    }

    fun incrementVersionString(currentVersion: String): String {
        val trimmed = currentVersion.trim()
        if (trimmed.isEmpty()) return "1"
        val asInt = trimmed.toIntOrNull()
        if (asInt != null) return (asInt + 1).toString()
        val parts = trimmed.split(".").toMutableList()
        val lastNum = parts.lastOrNull()?.toIntOrNull()
        return if (lastNum != null) {
            parts[parts.lastIndex] = (lastNum + 1).toString()
            parts.joinToString(".")
        } else {
            "$trimmed.1"
        }
    }

    fun createBatchQueueItem(
        fileName: String,
        rawContent: String,
        overrideDirection: ConversionMode? = null
    ): IBackupBatchQueueItem {
        val analysis = analyzeStructure(rawContent)
        return IBackupBatchQueueItem(
            id = UUID.randomUUID().toString(),
            fileName = fileName,
            rawContent = rawContent,
            direction = overrideDirection ?: analysis.recommendedMode,
            detectedStructure = analysis.detectedStructure
        )
    }

    fun moveBatchItem(
        items: List<IBackupBatchQueueItem>,
        fromIndex: Int,
        toIndex: Int
    ): List<IBackupBatchQueueItem> {
        if (fromIndex !in items.indices || toIndex !in items.indices || fromIndex == toIndex) return items
        val mutable = items.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        return mutable
    }

    suspend fun processBatchQueue(
        items: List<IBackupBatchQueueItem>,
        baseInfo: IBackupInfo,
        formatStyle: JsonFormatStyle,
        controlSignal: BatchControlSignal,
        onlyFailedOrPending: Boolean = false,
        onItemUpdated: (IBackupBatchQueueItem) -> Unit
    ): List<IBackupBatchQueueItem> {
        val updatedList = items.toMutableList()
        for (i in updatedList.indices) {
            val item = updatedList[i]
            if (onlyFailedOrPending && item.status == BatchItemStatus.COMPLETED) {
                continue
            }
            if (controlSignal.isCancelled.value) {
                val cancelled = item.copy(status = BatchItemStatus.CANCELLED)
                updatedList[i] = cancelled
                onItemUpdated(cancelled)
                continue
            }
            controlSignal.awaitIfPaused()
            if (controlSignal.isCancelled.value) break

            val running = item.copy(status = BatchItemStatus.RUNNING, progressPercent = 25, errorMessage = null)
            updatedList[i] = running
            onItemUpdated(running)
            yield()

            val result = when (item.direction) {
                ConversionMode.IBACKUP_TO_JSON -> {
                    convertIbackupToJsonOrdered(
                        inputContent = item.rawContent,
                        sourceFileName = item.fileName,
                        formatStyle = formatStyle
                    )
                }
                ConversionMode.JSON_TO_IBACKUP -> {
                    val itemInfo = baseInfo.copy(
                        id = IBackupConverterEngine.generateRandomId(),
                        releaseId = IBackupConverterEngine.generateReleaseId(),
                        name = baseInfo.name.ifBlank { item.fileName.substringBeforeLast('.').ifBlank { "MetaConfig" } },
                        releaseDate = IBackupConverterEngine.generateUtcTimestamp()
                    )
                    convertJsonToIbackupOrdered(
                        inputContent = item.rawContent,
                        info = itemInfo,
                        formatStyle = formatStyle
                    )
                }
                ConversionMode.JSON_TO_INSTAAIR_JSON -> {
                    convertJsonToInstaAirOrdered(
                        inputContent = item.rawContent,
                        sourceFileName = item.fileName,
                        formatStyle = formatStyle
                    )
                }
            }

            val finished = result.fold(
                onSuccess = { (output, preview, fileName) ->
                    val verification = verifyConversion(item.rawContent, output)
                    item.copy(
                        status = BatchItemStatus.COMPLETED,
                        progressPercent = 100,
                        outputContent = output,
                        suggestedOutputName = fileName,
                        preview = preview,
                        verification = verification,
                        errorMessage = null
                    )
                },
                onFailure = { err ->
                    item.copy(
                        status = BatchItemStatus.FAILED,
                        progressPercent = 0,
                        errorMessage = err.message ?: "Conversion failed"
                    )
                }
            )
            updatedList[i] = finished
            onItemUpdated(finished)
        }
        return updatedList
    }

    fun generateBatchSummaryReport(items: List<IBackupBatchQueueItem>): String {
        val sb = StringBuilder()
        sb.appendLine("==============================================")
        sb.appendLine("   MetaTools iBackup <-> JSON Batch Report")
        sb.appendLine("==============================================")
        sb.appendLine("Generated: ${Date()}")
        sb.appendLine("Total Files: ${items.size}")
        sb.appendLine("Completed: ${items.count { it.status == BatchItemStatus.COMPLETED }}")
        sb.appendLine("Failed: ${items.count { it.status == BatchItemStatus.FAILED }}")
        sb.appendLine("----------------------------------------------")
        for (item in items) {
            sb.appendLine("• ${item.fileName} [${item.direction.displayName}] -> ${item.status.name}")
            item.preview?.let { p ->
                sb.appendLine("  Output: ${item.suggestedOutputName} • Universals=${p.totalUniversalFlags}, SubFlags=${p.totalSubFlagEntries}")
            }
            item.verification?.let { v ->
                sb.appendLine("  SHA256 In=${v.inputSha256.take(12)} Out=${v.outputSha256.take(12)} • ExactCountMatch=${v.countsMatchExactly}")
            }
            item.errorMessage?.let { err ->
                sb.appendLine("  Error: $err")
            }
        }
        return sb.toString()
    }

    // ---- Presets Persistence ----

    fun loadMetadataPresets(context: Context): List<IBackupMetadataPreset> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_PRESETS, null) ?: return defaultPresets()
        return parsePresetsJson(raw).ifEmpty { defaultPresets() }
    }

    fun saveMetadataPresets(context: Context, presets: List<IBackupMetadataPreset>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_PRESETS, exportPresetsJson(presets)).apply()
    }

    fun exportPresetsJson(presets: List<IBackupMetadataPreset>): String {
        val arr = JSONArray()
        presets.forEach { p ->
            arr.put(JSONObject().apply {
                put("id", p.id)
                put("presetName", p.presetName)
                put("backupName", p.backupName)
                put("author", p.author)
                put("authorId", p.authorId)
                put("version", p.version)
                put("changelog", p.changelog)
                put("createdAt", p.createdAt)
            })
        }
        return arr.toString(2)
    }

    fun parsePresetsJson(json: String): List<IBackupMetadataPreset> {
        return try {
            val arr = JSONArray(json)
            val list = ArrayList<IBackupMetadataPreset>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    IBackupMetadataPreset(
                        id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                        presetName = o.optString("presetName", "Preset ${i + 1}"),
                        backupName = o.optString("backupName", "MetaConfig Backup"),
                        author = o.optString("author", "MetaTools"),
                        authorId = o.optLong("authorId", 100001L),
                        version = o.optString("version", "1"),
                        changelog = o.optString("changelog", ""),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun defaultPresets(): List<IBackupMetadataPreset> = listOf(
        IBackupMetadataPreset(
            id = "preset_ig_release",
            presetName = "Instagram Stable Preset",
            backupName = "IG_Stable_Config",
            author = "MetaTools",
            authorId = 100001L,
            version = "1.0",
            changelog = "Clean MetaConfig release snapshot"
        ),
        IBackupMetadataPreset(
            id = "preset_threads_tweaks",
            presetName = "Threads Tweaks Preset",
            backupName = "Threads_Tweaks",
            author = "MetaTools",
            authorId = 100002L,
            version = "1.0",
            changelog = "Threads UI & feed configuration overrides"
        )
    )

    // ---- Conversion History & Session Recovery ----

    fun recordConversionHistory(context: Context, record: IBackupHistoryRecord) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = loadConversionHistory(context).toMutableList()
        current.add(0, record)
        val trimmed = current.take(40)
        val arr = JSONArray()
        trimmed.forEach { r ->
            arr.put(JSONObject().apply {
                put("id", r.id)
                put("timestamp", r.timestamp)
                put("sourceFileName", r.sourceFileName)
                put("suggestedOutputName", r.suggestedOutputName)
                put("mode", r.mode.name)
                put("universalCount", r.universalCount)
                put("subFlagCount", r.subFlagCount)
                put("inputSha256Short", r.inputSha256Short)
                put("outputSha256Short", r.outputSha256Short)
                put("validationPassed", r.validationPassed)
            })
        }
        prefs.edit().putString(KEY_HISTORY, arr.toString()).apply()
    }

    fun loadConversionHistory(context: Context): List<IBackupHistoryRecord> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = ArrayList<IBackupHistoryRecord>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    IBackupHistoryRecord(
                        id = o.optString("id"),
                        timestamp = o.optLong("timestamp"),
                        sourceFileName = o.optString("sourceFileName"),
                        suggestedOutputName = o.optString("suggestedOutputName"),
                        mode = runCatching { ConversionMode.valueOf(o.optString("mode")) }.getOrDefault(ConversionMode.IBACKUP_TO_JSON),
                        universalCount = o.optInt("universalCount"),
                        subFlagCount = o.optInt("subFlagCount"),
                        inputSha256Short = o.optString("inputSha256Short"),
                        outputSha256Short = o.optString("outputSha256Short"),
                        validationPassed = o.optBoolean("validationPassed", true)
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveRecoverySession(context: Context, session: IBackupRecoverySession) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val obj = JSONObject().apply {
            put("mode", session.mode.name)
            put("sourceFileName", session.sourceFileName ?: "")
            put("rawInputContent", session.rawInputContent.take(250_000))
            put("convertedOutput", session.convertedOutput?.take(250_000) ?: "")
            put("inputBackupName", session.inputBackupName)
            put("inputAuthor", session.inputAuthor)
            put("inputVersion", session.inputVersion)
            put("inputChangelog", session.inputChangelog)
            put("inputBackupId", session.inputBackupId)
            put("inputAuthorId", session.inputAuthorId)
            put("savedAt", session.savedAt)
        }
        prefs.edit().putString(KEY_RECOVERY, obj.toString()).apply()
    }

    fun loadRecoverySession(context: Context): IBackupRecoverySession? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_RECOVERY, null) ?: return null
        return try {
            val o = JSONObject(raw)
            val input = o.optString("rawInputContent")
            if (input.isBlank()) return null
            IBackupRecoverySession(
                mode = runCatching { ConversionMode.valueOf(o.optString("mode")) }.getOrDefault(ConversionMode.IBACKUP_TO_JSON),
                sourceFileName = o.optString("sourceFileName").takeIf { it.isNotBlank() },
                rawInputContent = input,
                convertedOutput = o.optString("convertedOutput").takeIf { it.isNotBlank() },
                inputBackupName = o.optString("inputBackupName"),
                inputAuthor = o.optString("inputAuthor"),
                inputVersion = o.optString("inputVersion", "1"),
                inputChangelog = o.optString("inputChangelog"),
                inputBackupId = o.optString("inputBackupId"),
                inputAuthorId = o.optString("inputAuthorId"),
                savedAt = o.optLong("savedAt")
            )
        } catch (_: Exception) {
            null
        }
    }

    fun clearRecoverySession(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().remove(KEY_RECOVERY).apply()
    }
}
