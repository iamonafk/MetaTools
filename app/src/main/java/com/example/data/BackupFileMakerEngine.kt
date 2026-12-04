package com.example.data

import com.example.model.BackupExportScope
import com.example.model.BackupMakerExportFormat
import com.example.model.MakerCategoryStat
import com.example.model.MakerDashboardStats
import com.example.model.MakerEntryChangeRecord
import com.example.model.MakerFilterOption
import com.example.model.MakerHushGramMetadata
import com.example.model.MakerIBackupMetadata
import com.example.model.MakerInstaAirMetadata
import com.example.model.MakerSearchTarget
import com.example.model.MakerSortOrder
import com.example.model.MakerSubFlag
import com.example.model.MakerUniversalFlag
import com.example.model.MakerValidationIssue
import com.example.model.MakerValidationReport
import com.example.model.MakerValueType
import com.example.model.UniversalFlag
import com.example.model.MakerValidationSeverity
import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter
import okio.Buffer
import okio.BufferedSink
import okio.buffer
import okio.source
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlin.math.abs
import kotlin.random.Random

data class ParsedMakerBackupResult(
    val detectedFormat: BackupMakerExportFormat,
    val flags: List<MakerUniversalFlag>,
    val iBackupMeta: MakerIBackupMetadata? = null,
    val instaAirMeta: MakerInstaAirMetadata? = null,
    val hushGramMeta: MakerHushGramMetadata? = null,
    val qeOverridesRawJson: String = "[]",
    val qeOverridesCount: Int = 0,
    val preservedExtraEntries: Map<String, String> = emptyMap(),
    val preservedExtraRootProps: Map<String, String> = emptyMap(),
    val sourceFileName: String = "",
    val byteSize: Long = 0L
)

data class ParsedMetadataImportResult(
    val detectedFormat: BackupMakerExportFormat,
    val iBackupMeta: MakerIBackupMetadata? = null,
    val instaAirMeta: MakerInstaAirMetadata? = null,
    val hushGramMeta: MakerHushGramMetadata? = null
)

object BackupFileMakerEngine {

    private val SHA256_HEX_REGEX = Regex("^[0-9a-fA-F]{64}$")

    fun nowUtcIsoTimestamp(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date())
    }

    fun generatePositiveBackupId(): Long = abs(Random.nextLong(100_000_000L, 9_999_999_999L))

    fun inferValueType(rawValue: String): MakerValueType {
        val t = rawValue.trim()
        if (t.isEmpty()) return MakerValueType.EMPTY
        if (t.equals("true", ignoreCase = true) || t.equals("false", ignoreCase = true)) {
            return MakerValueType.BOOLEAN
        }
        if (t.toLongOrNull() != null) return MakerValueType.INTEGER
        if (t.toDoubleOrNull() != null) return MakerValueType.DECIMAL
        return MakerValueType.STRING
    }

    fun buildFromMapping(
        mappingFlags: List<UniversalFlag>,
        enableAllInitially: Boolean = false
    ): List<MakerUniversalFlag> {
        val out = ArrayList<MakerUniversalFlag>(mappingFlags.size)
        for (i in mappingFlags.indices) {
            val u = mappingFlags[i]
            val subs = ArrayList<MakerSubFlag>(u.subFlags.size)
            for (j in u.subFlags.indices) {
                val s = u.subFlags[j]
                val sf = MakerSubFlag(
                    number = j + 1,
                    code = s.code,
                    name = s.name,
                    value = "true",
                    valueType = MakerValueType.BOOLEAN,
                    isIncluded = true,
                    originalCode = s.code,
                    originalName = s.name,
                    originalValue = "true",
                    originalIsIncluded = true,
                    isUnknown = s.name.isBlank() || s.name.startsWith("Unknown"),
                    isModified = false
                )
                subs.add(sf)
            }
            out.add(
                MakerUniversalFlag(
                    sequenceNumber = i + 1,
                    code = u.code,
                    name = u.name,
                    category = u.category,
                    isEnabled = enableAllInitially,
                    subFlags = subs,
                    rawBackupKey = if (u.code.isNotBlank()) "${u.code.trim()}:" else u.name,
                    originalCode = u.code,
                    originalName = u.name,
                    originalIsEnabled = enableAllInitially,
                    originalSubFlags = subs,
                    isUnknown = u.name.isBlank() || u.name.startsWith("Unknown"),
                    isModified = false,
                    wasInTemplate = false
                )
            )
        }
        return out
    }

    fun parseTemplateStream(
        inputStream: InputStream,
        fileName: String,
        mappingIndex: MappingIndex? = null,
        knownByteSize: Long = -1L
    ): Result<ParsedMakerBackupResult> {
        return try {
            val countingSource = CountingOkioSource(inputStream.source())
            val buffered = countingSource.buffer()
            val reader = JsonReader.of(buffered)
            reader.isLenient = true

            val firstToken = reader.peek()
            val result = when (firstToken) {
                JsonReader.Token.BEGIN_ARRAY -> {
                    val parsedMapping = ArrayList<UniversalFlag>(1024)
                    reader.beginArray()
                    while (reader.hasNext()) {
                        if (reader.peek() == JsonReader.Token.STRING) {
                            MetaConfigParser.parseEntry(reader.nextString())?.let { parsedMapping.add(it) }
                        } else {
                            reader.skipValue()
                        }
                    }
                    reader.endArray()
                    val makerFlags = buildFromMapping(parsedMapping, enableAllInitially = false)
                    ParsedMakerBackupResult(
                        detectedFormat = BackupMakerExportFormat.STANDARD_JSON,
                        flags = makerFlags,
                        sourceFileName = fileName,
                        byteSize = if (knownByteSize >= 0L) knownByteSize else countingSource.bytesReadCount
                    )
                }
                JsonReader.Token.BEGIN_OBJECT -> {
                    parseRootObjectStream(reader, fileName, mappingIndex, knownByteSize, countingSource)
                }
                else -> return Result.failure(IllegalArgumentException("Unsupported JSON root token: $firstToken"))
            }
            Result.success(result)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private fun parseRootObjectStream(
        reader: JsonReader,
        fileName: String,
        mappingIndex: MappingIndex?,
        knownByteSize: Long,
        countingSource: CountingOkioSource
    ): ParsedMakerBackupResult {
        var isIbackup = false
        var projectField: String? = null
        var formatField: Int? = null

        var iBackupId = 1000001L
        var iReleaseId = ""
        var iName = ""
        var iAuthor = ""
        var iAuthorId = ""
        var iVersion = "1.0"
        var iReleaseDate = ""
        var iChangelog = ""

        var hostPackage = "com.instagram.android"
        var hostVersion = ""
        var hostCodeText = ""
        var schemaSha256 = ""
        var schemaParamsText = ""

        var hasOverridesObject = false
        var hasBackupObject = false

        var qeRaw = "[]"
        var qeCount = 0
        val extraRootProps = LinkedHashMap<String, String>()
        val extraBackupEntries = LinkedHashMap<String, String>()
        val flags = ArrayList<MakerUniversalFlag>(512)

        fun readOverrideMapIntoFlags(mapReader: JsonReader) {
            mapReader.beginObject()
            while (mapReader.hasNext()) {
                val rawKey = mapReader.nextName()
                if (rawKey == "_qe_overrides_") {
                    val rawVal = StreamingJsonIo.readCurrentValueAsRawJson(mapReader)
                    qeRaw = rawVal
                    qeCount = countArrayItemsQuick(rawVal)
                } else if (mapReader.peek() == JsonReader.Token.BEGIN_ARRAY) {
                    val items = ArrayList<String>()
                    mapReader.beginArray()
                    while (mapReader.hasNext()) {
                        when (mapReader.peek()) {
                            JsonReader.Token.STRING -> items.add(mapReader.nextString())
                            JsonReader.Token.BOOLEAN -> items.add(mapReader.nextBoolean().toString())
                            JsonReader.Token.NUMBER -> items.add(mapReader.nextString())
                            JsonReader.Token.NULL -> {
                                mapReader.nextNull<Any?>()
                                items.add("")
                            }
                            else -> items.add(StreamingJsonIo.readCurrentValueAsRawJson(mapReader))
                        }
                    }
                    mapReader.endArray()
                    flags.add(buildMakerFlagFromEntry(flags.size + 1, rawKey, items, mappingIndex))
                } else {
                    extraBackupEntries[rawKey] = StreamingJsonIo.readCurrentValueAsRawJson(mapReader)
                }
            }
            mapReader.endObject()
        }

        reader.beginObject()
        while (reader.hasNext()) {
            val key = reader.nextName()
            when (key) {
                "manifest_version" -> {
                    isIbackup = true
                    extraRootProps[key] = StreamingJsonIo.readCurrentValueAsRawJson(reader)
                }
                "info" -> {
                    if (reader.peek() == JsonReader.Token.BEGIN_OBJECT) {
                        isIbackup = true
                        reader.beginObject()
                        while (reader.hasNext()) {
                            when (val ik = reader.nextName()) {
                                "id" -> iBackupId = readScalarAsString(reader).toLongOrNull() ?: iBackupId
                                "release_id" -> iReleaseId = readScalarAsString(reader)
                                "name" -> iName = readScalarAsString(reader)
                                "author" -> iAuthor = readScalarAsString(reader)
                                "author_id" -> iAuthorId = readScalarAsString(reader)
                                "version" -> iVersion = readScalarAsString(reader)
                                "release_date" -> iReleaseDate = readScalarAsString(reader)
                                "changelog" -> iChangelog = readScalarAsString(reader)
                                else -> reader.skipValue()
                            }
                        }
                        reader.endObject()
                    } else {
                        reader.skipValue()
                    }
                }
                "backup" -> {
                    if (reader.peek() == JsonReader.Token.BEGIN_OBJECT) {
                        hasBackupObject = true
                        isIbackup = true
                        readOverrideMapIntoFlags(reader)
                    } else {
                        reader.skipValue()
                    }
                }
                "project" -> {
                    projectField = readScalarAsString(reader)
                }
                "format" -> {
                    formatField = readScalarAsString(reader).toIntOrNull()
                }
                "host" -> {
                    if (reader.peek() == JsonReader.Token.BEGIN_OBJECT) {
                        reader.beginObject()
                        while (reader.hasNext()) {
                            when (reader.nextName()) {
                                "package" -> hostPackage = readScalarAsString(reader)
                                "version" -> hostVersion = readScalarAsString(reader)
                                "code" -> hostCodeText = readScalarAsString(reader)
                                else -> reader.skipValue()
                            }
                        }
                        reader.endObject()
                    } else {
                        reader.skipValue()
                    }
                }
                "schema" -> {
                    if (reader.peek() == JsonReader.Token.BEGIN_OBJECT) {
                        reader.beginObject()
                        while (reader.hasNext()) {
                            when (reader.nextName()) {
                                "sha256" -> schemaSha256 = readScalarAsString(reader)
                                "parameters" -> schemaParamsText = readScalarAsString(reader)
                                else -> reader.skipValue()
                            }
                        }
                        reader.endObject()
                    } else {
                        reader.skipValue()
                    }
                }
                "overrides" -> {
                    if (reader.peek() == JsonReader.Token.BEGIN_OBJECT) {
                        hasOverridesObject = true
                        readOverrideMapIntoFlags(reader)
                    } else {
                        reader.skipValue()
                    }
                }
                "_qe_overrides_" -> {
                    val rawVal = StreamingJsonIo.readCurrentValueAsRawJson(reader)
                    qeRaw = rawVal
                    qeCount = countArrayItemsQuick(rawVal)
                }
                else -> {
                    if (reader.peek() == JsonReader.Token.BEGIN_ARRAY) {
                        val items = ArrayList<String>()
                        reader.beginArray()
                        while (reader.hasNext()) {
                            when (reader.peek()) {
                                JsonReader.Token.STRING -> items.add(reader.nextString())
                                JsonReader.Token.BOOLEAN -> items.add(reader.nextBoolean().toString())
                                JsonReader.Token.NUMBER -> items.add(reader.nextString())
                                JsonReader.Token.NULL -> {
                                    reader.nextNull<Any?>()
                                    items.add("")
                                }
                                else -> items.add(StreamingJsonIo.readCurrentValueAsRawJson(reader))
                            }
                        }
                        reader.endArray()
                        flags.add(buildMakerFlagFromEntry(flags.size + 1, key, items, mappingIndex))
                    } else {
                        extraRootProps[key] = StreamingJsonIo.readCurrentValueAsRawJson(reader)
                    }
                }
            }
        }
        reader.endObject()

        val lowerProj = projectField.orEmpty().lowercase(Locale.ROOT)
        val detectedFormat = when {
            lowerProj.contains("hushgram") -> BackupMakerExportFormat.HUSH_GRAM
            lowerProj.contains("instaair") -> BackupMakerExportFormat.INSTA_AIR
            hasOverridesObject -> {
                if (fileName.lowercase(Locale.ROOT).contains("hushgram")) {
                    BackupMakerExportFormat.HUSH_GRAM
                } else {
                    BackupMakerExportFormat.INSTA_AIR
                }
            }
            isIbackup || hasBackupObject -> BackupMakerExportFormat.IBACKUP
            else -> BackupMakerExportFormat.STANDARD_JSON
        }

        val iMeta = if (detectedFormat == BackupMakerExportFormat.IBACKUP) {
            MakerIBackupMetadata(
                id = iBackupId,
                releaseId = iReleaseId.ifBlank { UUID.randomUUID().toString() },
                name = iName.ifBlank { fileName.substringBeforeLast('.').ifBlank { "Askxtylishh Backup" } },
                author = iAuthor.ifBlank { "MetaTools User" },
                authorId = iAuthorId,
                version = iVersion.ifBlank { "1.0" },
                releaseDate = iReleaseDate.ifBlank { nowUtcIsoTimestamp() },
                changelog = iChangelog
            )
        } else null

        val instaMeta = if (detectedFormat == BackupMakerExportFormat.INSTA_AIR) {
            MakerInstaAirMetadata(
                project = projectField?.takeIf { it.isNotBlank() } ?: "InstaAir-overrides",
                format = formatField ?: 1,
                hostPackage = hostPackage,
                hostVersion = hostVersion,
                hostCodeText = hostCodeText,
                schemaSha256 = schemaSha256,
                schemaParametersText = schemaParamsText
            )
        } else null

        val hushMeta = if (detectedFormat == BackupMakerExportFormat.HUSH_GRAM) {
            MakerHushGramMetadata(
                project = projectField?.takeIf { it.isNotBlank() } ?: "HushGram-overrides",
                format = formatField ?: 1,
                hostPackage = hostPackage,
                hostVersion = hostVersion,
                hostCodeText = hostCodeText,
                schemaSha256 = schemaSha256,
                schemaParametersText = schemaParamsText
            )
        } else null

        return ParsedMakerBackupResult(
            detectedFormat = detectedFormat,
            flags = flags,
            iBackupMeta = iMeta,
            instaAirMeta = instaMeta,
            hushGramMeta = hushMeta,
            qeOverridesRawJson = qeRaw,
            qeOverridesCount = qeCount,
            preservedExtraEntries = extraBackupEntries,
            preservedExtraRootProps = if (detectedFormat == BackupMakerExportFormat.STANDARD_JSON) extraRootProps else emptyMap(),
            sourceFileName = fileName,
            byteSize = if (knownByteSize >= 0L) knownByteSize else countingSource.bytesReadCount
        )
    }

    fun extractMetadataFromStream(
        inputStream: InputStream,
        fileName: String,
        expectedFormat: BackupMakerExportFormat
    ): Result<ParsedMetadataImportResult> {
        val parsed = parseTemplateStream(inputStream, fileName, mappingIndex = null)
        return parsed.mapCatching { res ->
            when (expectedFormat) {
                BackupMakerExportFormat.IBACKUP -> {
                    val m = res.iBackupMeta
                        ?: throw IllegalArgumentException("Selected file does not contain iBackup 'info' metadata.")
                    ParsedMetadataImportResult(BackupMakerExportFormat.IBACKUP, iBackupMeta = m)
                }
                BackupMakerExportFormat.INSTA_AIR -> {
                    val m = res.instaAirMeta
                        ?: throw IllegalArgumentException("Selected file does not contain InstaAir 'host'/'schema' metadata.")
                    ParsedMetadataImportResult(BackupMakerExportFormat.INSTA_AIR, instaAirMeta = m)
                }
                BackupMakerExportFormat.HUSH_GRAM -> {
                    val m = res.hushGramMeta
                        ?: throw IllegalArgumentException("Selected file does not contain HushGram 'host'/'schema' metadata.")
                    ParsedMetadataImportResult(BackupMakerExportFormat.HUSH_GRAM, hushGramMeta = m)
                }
                BackupMakerExportFormat.STANDARD_JSON -> {
                    ParsedMetadataImportResult(BackupMakerExportFormat.STANDARD_JSON)
                }
            }
        }
    }

    private fun buildMakerFlagFromEntry(
        sequenceNumber: Int,
        rawKey: String,
        rawItems: List<String>,
        mappingIndex: MappingIndex?
    ): MakerUniversalFlag {
        val cleanKey = rawKey.trim().trimEnd(':').trim()
        val isNumericKey = cleanKey.isNotEmpty() && cleanKey.all { it.isDigit() }
        val resolvedU = mappingIndex?.resolveUniversal(cleanKey)

        val code = when {
            isNumericKey -> cleanKey
            resolvedU != null -> resolvedU.code
            else -> ""
        }
        val name = when {
            resolvedU != null -> resolvedU.name
            !isNumericKey && cleanKey.isNotBlank() -> cleanKey
            else -> "Unknown ($cleanKey)"
        }
        val isUnknown = resolvedU == null && isNumericKey
        val category = resolvedU?.category
            ?: if (!isNumericKey && name.isNotBlank()) MetaConfigParser.detectCategory(name) else "Other"

        val subs = ArrayList<MakerSubFlag>(rawItems.size)
        for (idx in rawItems.indices) {
            val rawItem = rawItems[idx]
            val parsedSub = parseBackupArrayItem(
                number = idx + 1,
                parentCode = code,
                rawItem = rawItem,
                mappingIndex = mappingIndex
            )
            subs.add(parsedSub)
        }

        return MakerUniversalFlag(
            sequenceNumber = sequenceNumber,
            code = code,
            name = name,
            category = category,
            isEnabled = true,
            subFlags = subs,
            rawBackupKey = rawKey,
            originalCode = code,
            originalName = name,
            originalIsEnabled = true,
            originalSubFlags = subs,
            isUnknown = isUnknown,
            isModified = false,
            wasInTemplate = true
        )
    }

    private fun parseBackupArrayItem(
        number: Int,
        parentCode: String,
        rawItem: String,
        mappingIndex: MappingIndex?
    ): MakerSubFlag {
        val doubleColonIdx = rawItem.indexOf(": :")
        val subKey: String
        val rawValue: String
        if (doubleColonIdx >= 0) {
            subKey = rawItem.substring(0, doubleColonIdx).trim()
            rawValue = rawItem.substring(doubleColonIdx + 3).trimStart()
        } else {
            val singleColonIdx = rawItem.indexOf(':')
            if (singleColonIdx >= 0) {
                subKey = rawItem.substring(0, singleColonIdx).trim()
                rawValue = rawItem.substring(singleColonIdx + 1).trimStart()
            } else {
                subKey = ""
                rawValue = rawItem
            }
        }

        val resolvedSub = if (parentCode.isNotBlank() && subKey.isNotBlank()) {
            mappingIndex?.resolveSubFlag(parentCode, subKey)
        } else null

        val isNumericSub = subKey.isNotEmpty() && subKey.all { it.isDigit() }
        val finalCode = when {
            isNumericSub -> subKey
            resolvedSub != null -> resolvedSub.code
            else -> subKey
        }
        val finalName = when {
            resolvedSub != null -> resolvedSub.name
            !isNumericSub && subKey.isNotBlank() -> subKey
            subKey.isNotBlank() -> "Unknown Sub ($subKey)"
            else -> "Value Entry #$number"
        }
        val vType = inferValueType(rawValue)
        return MakerSubFlag(
            number = number,
            code = finalCode,
            name = finalName,
            value = rawValue,
            valueType = vType,
            isIncluded = true,
            originalCode = finalCode,
            originalName = finalName,
            originalValue = rawValue,
            originalIsIncluded = true,
            isUnknown = resolvedSub == null && (isNumericSub || finalName.startsWith("Unknown")),
            isModified = false
        )
    }

    private fun readScalarAsString(reader: JsonReader): String {
        return when (reader.peek()) {
            JsonReader.Token.STRING -> reader.nextString()
            JsonReader.Token.NUMBER -> reader.nextString()
            JsonReader.Token.BOOLEAN -> reader.nextBoolean().toString()
            JsonReader.Token.NULL -> {
                reader.nextNull<Any?>()
                ""
            }
            else -> {
                reader.skipValue()
                ""
            }
        }
    }

    private fun countArrayItemsQuick(rawJson: String): Int {
        val t = rawJson.trim()
        if (!t.startsWith("[")) return 0
        return runCatching { JSONArray(t).length() }.getOrDefault(0)
    }

    // --- Export Scope Selection ---

    fun scopedFlagsForExport(
        allFlags: List<MakerUniversalFlag>,
        scope: BackupExportScope,
        selectedFlagIds: Set<String>,
        selectedCategories: Set<String>,
        selectedSubFlagIdsByParent: Map<String, Set<String>>,
        singleCategory: String
    ): List<MakerUniversalFlag> {
        return when (scope) {
            BackupExportScope.COMPLETE -> allFlags.filter { it.isEnabled }
            BackupExportScope.SELECTED_FLAGS -> allFlags.filter { selectedFlagIds.contains(it.id) }
            BackupExportScope.SELECTED_CATEGORIES -> allFlags.filter {
                selectedCategories.contains(it.category) && it.isEnabled
            }.ifEmpty {
                allFlags.filter { selectedCategories.contains(it.category) }
            }
            BackupExportScope.ENABLED_ONLY -> allFlags.filter { it.isEnabled }
            BackupExportScope.DISABLED_ONLY -> allFlags.filter { !it.isEnabled }
            BackupExportScope.MODIFIED_ONLY -> allFlags.filter {
                it.isModified || it.subFlags.any { s -> s.isModified }
            }
            BackupExportScope.SINGLE_CATEGORY -> {
                val target = if (singleCategory == "See All Flags") null else singleCategory
                allFlags.filter { (target == null || it.category.equals(target, ignoreCase = true)) && it.isEnabled }
                    .ifEmpty {
                        allFlags.filter { target == null || it.category.equals(target, ignoreCase = true) }
                    }
            }
            BackupExportScope.UNIVERSAL_ONLY -> {
                allFlags.filter { it.isEnabled || selectedFlagIds.contains(it.id) }
                    .map { it.copy(subFlags = emptyList()) }
            }
            BackupExportScope.SELECTED_SUBFLAGS -> {
                allFlags.mapNotNull { parent ->
                    val chosen = selectedSubFlagIdsByParent[parent.id]
                    if (chosen.isNullOrEmpty()) null
                    else parent.copy(
                        isEnabled = true,
                        subFlags = parent.subFlags.filter { chosen.contains(it.id) }.map { it.copy(isIncluded = true) }
                    )
                }
            }
        }
    }

    // --- Strict Validation Per Export Format ---

    fun validateFormat(
        format: BackupMakerExportFormat,
        flagsToExport: List<MakerUniversalFlag>,
        iBackupMeta: MakerIBackupMetadata,
        instaAirMeta: MakerInstaAirMetadata,
        hushGramMeta: MakerHushGramMetadata,
        qeOverridesCount: Int
    ): MakerValidationReport {
        val issues = ArrayList<MakerValidationIssue>()
        val exportedSubsCount = flagsToExport.sumOf { f -> f.subFlags.count { it.isIncluded } }

        // Common backup entry & structural checks
        if (flagsToExport.isEmpty() && qeOverridesCount == 0) {
            issues.add(
                MakerValidationIssue(
                    severity = MakerValidationSeverity.WARNING,
                    code = "EMPTY_BACKUP",
                    message = "No enabled or selected flags found in this export scope. Output will contain empty entries.",
                    targetFormat = format
                )
            )
        }

        val seenKeys = HashSet<String>(flagsToExport.size + 16)
        var duplicateCount = 0
        var emptyCodeCount = 0
        for (f in flagsToExport) {
            val k = exportKeyForFlag(f)
            if (k.isBlank() || k == ":") {
                emptyCodeCount++
            } else if (!seenKeys.add(k)) {
                duplicateCount++
            }
        }
        if (emptyCodeCount > 0) {
            issues.add(
                MakerValidationIssue(
                    severity = MakerValidationSeverity.ERROR,
                    code = "MISSING_UNIVERSAL_CODE",
                    message = "$emptyCodeCount universal flag(s) have missing universal codes/keys.",
                    targetFormat = format
                )
            )
        }
        if (duplicateCount > 0) {
            issues.add(
                MakerValidationIssue(
                    severity = MakerValidationSeverity.WARNING,
                    code = "DUPLICATE_UNIVERSAL_KEYS",
                    message = "$duplicateCount duplicate universal flag key(s) detected; later entries overwrite earlier ones in JSON objects.",
                    targetFormat = format
                )
            )
        }

        when (format) {
            BackupMakerExportFormat.STANDARD_JSON -> {
                // Pure numeric format requires no external wrapper metadata
            }
            BackupMakerExportFormat.IBACKUP -> {
                if (iBackupMeta.name.isBlank()) {
                    issues.add(MakerValidationIssue(MakerValidationSeverity.ERROR, "IBACKUP_NAME", "iBackup Backup Name is required.", format))
                }
                if (iBackupMeta.author.isBlank()) {
                    issues.add(MakerValidationIssue(MakerValidationSeverity.ERROR, "IBACKUP_AUTHOR", "iBackup Author Name is required.", format))
                }
                if (iBackupMeta.version.isBlank()) {
                    issues.add(MakerValidationIssue(MakerValidationSeverity.ERROR, "IBACKUP_VERSION", "iBackup Version is required.", format))
                }
                if (iBackupMeta.id <= 0L) {
                    issues.add(MakerValidationIssue(MakerValidationSeverity.ERROR, "IBACKUP_ID", "iBackup numeric ID must be positive.", format))
                }
                if (iBackupMeta.changelog.isBlank()) {
                    issues.add(MakerValidationIssue(MakerValidationSeverity.WARNING, "IBACKUP_CHANGELOG", "Changelog is blank.", format))
                }
            }
            BackupMakerExportFormat.INSTA_AIR -> {
                validateWrappedHostSchemaMeta(
                    format = format,
                    project = instaAirMeta.project,
                    expectedProjectPrefix = "InstaAir",
                    hostPackage = instaAirMeta.hostPackage,
                    hostVersion = instaAirMeta.hostVersion,
                    hostCodeText = instaAirMeta.hostCodeText,
                    sha256 = instaAirMeta.schemaSha256,
                    paramsText = instaAirMeta.schemaParametersText,
                    issues = issues
                )
            }
            BackupMakerExportFormat.HUSH_GRAM -> {
                validateWrappedHostSchemaMeta(
                    format = format,
                    project = hushGramMeta.project,
                    expectedProjectPrefix = "HushGram",
                    hostPackage = hushGramMeta.hostPackage,
                    hostVersion = hushGramMeta.hostVersion,
                    hostCodeText = hushGramMeta.hostCodeText,
                    sha256 = hushGramMeta.schemaSha256,
                    paramsText = hushGramMeta.schemaParametersText,
                    issues = issues
                )
            }
        }

        val hasErrors = issues.any { it.severity == MakerValidationSeverity.ERROR }
        return MakerValidationReport(
            format = format,
            isValid = !hasErrors,
            issues = issues,
            exportedUniversalCount = flagsToExport.size,
            exportedSubFlagCount = exportedSubsCount
        )
    }

    private fun validateWrappedHostSchemaMeta(
        format: BackupMakerExportFormat,
        project: String,
        expectedProjectPrefix: String,
        hostPackage: String,
        hostVersion: String,
        hostCodeText: String,
        sha256: String,
        paramsText: String,
        issues: MutableList<MakerValidationIssue>
    ) {
        if (project.isBlank()) {
            issues.add(MakerValidationIssue(MakerValidationSeverity.ERROR, "META_PROJECT", "$expectedProjectPrefix project identifier is missing.", format))
        }
        if (hostPackage.isBlank()) {
            issues.add(MakerValidationIssue(MakerValidationSeverity.ERROR, "HOST_PACKAGE", "$expectedProjectPrefix host.package is required.", format))
        }
        if (hostVersion.isBlank()) {
            issues.add(MakerValidationIssue(MakerValidationSeverity.ERROR, "HOST_VERSION", "$expectedProjectPrefix host.version is missing. Enter actual Instagram version or import an existing ${format.badge} template.", format))
        }
        val codeNum = hostCodeText.trim().toLongOrNull()
        if (codeNum == null || codeNum <= 0L) {
            issues.add(MakerValidationIssue(MakerValidationSeverity.ERROR, "HOST_CODE", "$expectedProjectPrefix host.code must be a valid positive build number (never auto-faked).", format))
        }
        val cleanSha = sha256.trim()
        if (!SHA256_HEX_REGEX.matches(cleanSha)) {
            issues.add(MakerValidationIssue(MakerValidationSeverity.ERROR, "SCHEMA_SHA256", "$expectedProjectPrefix schema.sha256 must be a genuine 64-character hex SHA-256 hash (enter or import from compatible template).", format))
        }
        val paramsCount = paramsText.trim().toLongOrNull()
        if (paramsCount == null || paramsCount <= 0L) {
            issues.add(MakerValidationIssue(MakerValidationSeverity.ERROR, "SCHEMA_PARAMS", "$expectedProjectPrefix schema.parameters must be a valid positive parameter count.", format))
        }
    }

    private fun exportKeyForFlag(flag: MakerUniversalFlag): String {
        val c = flag.code.trim()
        return if (c.isNotEmpty() && c.all { it.isDigit() }) "$c:"
        else if (flag.rawBackupKey.isNotBlank()) flag.rawBackupKey
        else flag.name.trim()
    }

    // --- Streaming Format Writers (Capable of 50,000+ flags without OOM) ---

    fun writeFormatToSink(
        sink: BufferedSink,
        format: BackupMakerExportFormat,
        flagsToExport: List<MakerUniversalFlag>,
        iBackupMeta: MakerIBackupMetadata,
        instaAirMeta: MakerInstaAirMetadata,
        hushGramMeta: MakerHushGramMetadata,
        qeOverridesRawJson: String,
        preservedExtraEntries: Map<String, String> = emptyMap(),
        pretty: Boolean = true
    ) {
        val writer = StreamingJsonIo.createJsonWriter(sink, pretty)
        when (format) {
            BackupMakerExportFormat.STANDARD_JSON -> {
                writeOverridesObject(
                    writer = writer,
                    flags = flagsToExport,
                    qeOverridesRawJson = qeOverridesRawJson,
                    preservedExtraEntries = preservedExtraEntries
                )
            }
            BackupMakerExportFormat.IBACKUP -> {
                val safeReleaseId = iBackupMeta.releaseId.trim().ifEmpty { UUID.randomUUID().toString() }
                val safeReleaseDate = iBackupMeta.releaseDate.trim().ifEmpty { nowUtcIsoTimestamp() }
                val safeId = if (iBackupMeta.id > 0L) iBackupMeta.id else generatePositiveBackupId()

                writer.beginObject()
                writer.name("manifest_version").value(2)
                writer.name("info")
                writer.beginObject()
                writer.name("id").value(safeId)
                writer.name("release_id").value(safeReleaseId)
                writer.name("name").value(iBackupMeta.name.ifBlank { "Askxtylishh Backup" })
                writer.name("author").value(iBackupMeta.author.ifBlank { "MetaTools User" })
                val trimmedAuthorId = iBackupMeta.authorId.trim()
                if (trimmedAuthorId.isNotEmpty()) {
                    val numId = trimmedAuthorId.toLongOrNull()
                    if (numId != null) writer.name("author_id").value(numId)
                    else writer.name("author_id").value(trimmedAuthorId)
                }
                writer.name("version").value(iBackupMeta.version.ifBlank { "1.0" })
                writer.name("release_date").value(safeReleaseDate)
                writer.name("changelog").value(iBackupMeta.changelog)
                writer.endObject()

                writer.name("backup")
                writeOverridesObject(
                    writer = writer,
                    flags = flagsToExport,
                    qeOverridesRawJson = qeOverridesRawJson,
                    preservedExtraEntries = preservedExtraEntries
                )
                writer.endObject()
            }
            BackupMakerExportFormat.INSTA_AIR -> {
                writer.beginObject()
                writer.name("project").value(instaAirMeta.project.ifBlank { "InstaAir-overrides" })
                writer.name("format").value(instaAirMeta.format)
                writer.name("host")
                writer.beginObject()
                writer.name("package").value(instaAirMeta.hostPackage.trim())
                writer.name("version").value(instaAirMeta.hostVersion.trim())
                val hCode = instaAirMeta.hostCodeText.trim().toLongOrNull() ?: 0L
                writer.name("code").value(hCode)
                writer.endObject()

                writer.name("schema")
                writer.beginObject()
                writer.name("sha256").value(instaAirMeta.schemaSha256.trim().lowercase(Locale.ROOT))
                val sParams = instaAirMeta.schemaParametersText.trim().toLongOrNull() ?: 0L
                writer.name("parameters").value(sParams)
                writer.endObject()

                writer.name("overrides")
                writeOverridesObject(
                    writer = writer,
                    flags = flagsToExport,
                    qeOverridesRawJson = qeOverridesRawJson,
                    preservedExtraEntries = preservedExtraEntries
                )
                writer.endObject()
            }
            BackupMakerExportFormat.HUSH_GRAM -> {
                writer.beginObject()
                writer.name("project").value(hushGramMeta.project.ifBlank { "HushGram-overrides" })
                writer.name("format").value(hushGramMeta.format)
                writer.name("host")
                writer.beginObject()
                writer.name("package").value(hushGramMeta.hostPackage.trim())
                writer.name("version").value(hushGramMeta.hostVersion.trim())
                val hCode = hushGramMeta.hostCodeText.trim().toLongOrNull() ?: 0L
                writer.name("code").value(hCode)
                writer.endObject()

                writer.name("schema")
                writer.beginObject()
                writer.name("sha256").value(hushGramMeta.schemaSha256.trim().lowercase(Locale.ROOT))
                val sParams = hushGramMeta.schemaParametersText.trim().toLongOrNull() ?: 0L
                writer.name("parameters").value(sParams)
                writer.endObject()

                writer.name("overrides")
                writeOverridesObject(
                    writer = writer,
                    flags = flagsToExport,
                    qeOverridesRawJson = qeOverridesRawJson,
                    preservedExtraEntries = preservedExtraEntries
                )
                writer.endObject()
            }
        }
        writer.flush()
    }

    private fun writeOverridesObject(
        writer: JsonWriter,
        flags: List<MakerUniversalFlag>,
        qeOverridesRawJson: String,
        preservedExtraEntries: Map<String, String>
    ) {
        writer.beginObject()
        for (i in flags.indices) {
            val flag = flags[i]
            val key = exportKeyForFlag(flag)
            writer.name(key)
            writer.beginArray()
            for (s in flag.subFlags) {
                if (s.isIncluded) {
                    writer.value(s.toBackupArrayEntry())
                }
            }
            writer.endArray()
        }
        for ((k, rawVal) in preservedExtraEntries) {
            if (k != "_qe_overrides_") {
                writer.name(k)
                StreamingJsonIo.writeRawJsonValue(writer, rawVal)
            }
        }
        writer.name("_qe_overrides_")
        val safeQe = qeOverridesRawJson.trim().ifEmpty { "[]" }
        runCatching {
            StreamingJsonIo.writeRawJsonValue(writer, safeQe)
        }.onFailure {
            writer.beginArray()
            writer.endArray()
        }
        writer.endObject()
    }

    fun serializeFormatToString(
        format: BackupMakerExportFormat,
        flagsToExport: List<MakerUniversalFlag>,
        iBackupMeta: MakerIBackupMetadata,
        instaAirMeta: MakerInstaAirMetadata,
        hushGramMeta: MakerHushGramMetadata,
        qeOverridesRawJson: String,
        preservedExtraEntries: Map<String, String> = emptyMap(),
        pretty: Boolean = true
    ): String {
        val buf = Buffer()
        writeFormatToSink(
            sink = buf,
            format = format,
            flagsToExport = flagsToExport,
            iBackupMeta = iBackupMeta,
            instaAirMeta = instaAirMeta,
            hushGramMeta = hushGramMeta,
            qeOverridesRawJson = qeOverridesRawJson,
            preservedExtraEntries = preservedExtraEntries,
            pretty = pretty
        )
        return buf.readUtf8()
    }

    fun buildLivePreview(
        format: BackupMakerExportFormat,
        flagsToExport: List<MakerUniversalFlag>,
        iBackupMeta: MakerIBackupMetadata,
        instaAirMeta: MakerInstaAirMetadata,
        hushGramMeta: MakerHushGramMetadata,
        qeOverridesRawJson: String,
        maxFlagsInPreview: Int = 40
    ): String {
        val sample = if (flagsToExport.size > maxFlagsInPreview) {
            flagsToExport.take(maxFlagsInPreview)
        } else {
            flagsToExport
        }
        val rendered = serializeFormatToString(
            format = format,
            flagsToExport = sample,
            iBackupMeta = iBackupMeta,
            instaAirMeta = instaAirMeta,
            hushGramMeta = hushGramMeta,
            qeOverridesRawJson = qeOverridesRawJson,
            pretty = true
        )
        return if (flagsToExport.size > maxFlagsInPreview) {
            "$rendered\n\n// Preview truncated at $maxFlagsInPreview of ${flagsToExport.size} flags. Full export streams all entries safely."
        } else {
            rendered
        }
    }

    // --- Stats, Search, Filter, Sort, Bulk Edit, Reports ---

    fun computeDuplicateSignatures(flags: List<MakerUniversalFlag>): Set<String> {
        val seenCodes = HashSet<String>(flags.size + 16)
        val dupCodes = HashSet<String>()
        for (f in flags) {
            val c = f.code.trim()
            if (c.isNotEmpty() && !seenCodes.add(c)) {
                dupCodes.add(c)
            }
        }
        return dupCodes
    }

    fun computeDashboardStats(
        flags: List<MakerUniversalFlag>,
        selectedFlagIds: Set<String>,
        selectedSubFlagIdsByParent: Map<String, Set<String>>,
        qeOverridesCount: Int
    ): MakerDashboardStats {
        var totalSubs = 0
        var enabled = 0
        var disabled = 0
        var modified = 0
        var unknown = 0
        val seen = HashSet<String>(flags.size + 16)
        var dups = 0

        for (i in flags.indices) {
            val f = flags[i]
            totalSubs += f.subFlags.size
            if (f.isEnabled) enabled++ else disabled++
            if (f.isModified || f.subFlags.any { it.isModified }) modified++
            if (f.isUnknown) unknown++
            val c = f.code.trim()
            if (c.isNotEmpty() && !seen.add(c)) dups++
        }
        val selectedSubs = selectedSubFlagIdsByParent.values.sumOf { it.size }
        return MakerDashboardStats(
            totalUniversalFlags = flags.size,
            totalSubFlags = totalSubs,
            enabledFlags = enabled,
            disabledFlags = disabled,
            modifiedFlags = modified,
            selectedFlags = selectedFlagIds.size,
            selectedSubFlags = selectedSubs,
            unknownFlags = unknown,
            duplicateCount = dups,
            qeOverridesCount = qeOverridesCount
        )
    }

    fun computeCategoryStats(
        flags: List<MakerUniversalFlag>,
        selectedFlagIds: Set<String>
    ): List<MakerCategoryStat> {
        val map = HashMap<String, MutableList<MakerUniversalFlag>>(72)
        for (f in flags) {
            map.getOrPut(f.category) { ArrayList() }.add(f)
        }
        val out = ArrayList<MakerCategoryStat>(MetaConfigParser.CATEGORY_NAMES.size + 4)
        for (catName in MetaConfigParser.CATEGORY_NAMES) {
            if (catName == "See All Flags") {
                out.add(
                    MakerCategoryStat(
                        categoryName = catName,
                        universalCount = flags.size,
                        subFlagCount = flags.sumOf { it.subFlags.size },
                        enabledCount = flags.count { it.isEnabled },
                        disabledCount = flags.count { !it.isEnabled },
                        modifiedCount = flags.count { it.isModified || it.subFlags.any { s -> s.isModified } },
                        selectedCount = selectedFlagIds.size
                    )
                )
            } else {
                val bucket = map[catName].orEmpty()
                out.add(
                    MakerCategoryStat(
                        categoryName = catName,
                        universalCount = bucket.size,
                        subFlagCount = bucket.sumOf { it.subFlags.size },
                        enabledCount = bucket.count { it.isEnabled },
                        disabledCount = bucket.count { !it.isEnabled },
                        modifiedCount = bucket.count { it.isModified || it.subFlags.any { s -> s.isModified } },
                        selectedCount = bucket.count { selectedFlagIds.contains(it.id) }
                    )
                )
            }
        }
        // Any unexpected extra category falls safely after predefined 66 list
        for ((extraCat, bucket) in map) {
            if (!MetaConfigParser.CATEGORY_NAMES.contains(extraCat)) {
                out.add(
                    MakerCategoryStat(
                        categoryName = extraCat,
                        universalCount = bucket.size,
                        subFlagCount = bucket.sumOf { it.subFlags.size },
                        enabledCount = bucket.count { it.isEnabled },
                        disabledCount = bucket.count { !it.isEnabled },
                        modifiedCount = bucket.count { it.isModified || it.subFlags.any { s -> s.isModified } },
                        selectedCount = bucket.count { selectedFlagIds.contains(it.id) }
                    )
                )
            }
        }
        return out
    }

    fun searchAndFilter(
        flags: List<MakerUniversalFlag>,
        query: String,
        searchTarget: MakerSearchTarget,
        filterOption: MakerFilterOption,
        categoryFilter: String,
        sortOrder: MakerSortOrder,
        selectedFlagIds: Set<String>
    ): List<MakerUniversalFlag> {
        val dupCodes = if (filterOption == MakerFilterOption.DUPLICATE) computeDuplicateSignatures(flags) else emptySet()
        val q = query.trim().lowercase(Locale.ROOT)
        val filtered = ArrayList<MakerUniversalFlag>(minOf(flags.size, 256))

        for (i in flags.indices) {
            val f = flags[i]
            if (categoryFilter != "See All Flags" && !f.category.equals(categoryFilter, ignoreCase = true)) {
                continue
            }
            val filterMatch = when (filterOption) {
                MakerFilterOption.ALL -> true
                MakerFilterOption.ENABLED -> f.isEnabled
                MakerFilterOption.DISABLED -> !f.isEnabled
                MakerFilterOption.MODIFIED -> f.isModified || f.subFlags.any { it.isModified }
                MakerFilterOption.NO_SUBFLAGS -> f.subFlags.isEmpty()
                MakerFilterOption.HAS_SUBFLAGS -> f.subFlags.isNotEmpty()
                MakerFilterOption.UNKNOWN -> f.isUnknown || f.subFlags.any { it.isUnknown }
                MakerFilterOption.DUPLICATE -> f.code.isNotBlank() && dupCodes.contains(f.code.trim())
                MakerFilterOption.SELECTED -> selectedFlagIds.contains(f.id)
                MakerFilterOption.FAVORITE -> f.isFavorite
            }
            if (!filterMatch) continue

            if (q.isNotEmpty()) {
                val queryMatch = when (searchTarget) {
                    MakerSearchTarget.ALL -> {
                        f.name.lowercase(Locale.ROOT).contains(q) ||
                            f.code.lowercase(Locale.ROOT).contains(q) ||
                            f.category.lowercase(Locale.ROOT).contains(q) ||
                            "#${f.sequenceNumber}" == q ||
                            f.subFlags.any { s ->
                                s.name.lowercase(Locale.ROOT).contains(q) ||
                                    s.code.lowercase(Locale.ROOT).contains(q) ||
                                    s.value.lowercase(Locale.ROOT).contains(q)
                            }
                    }
                    MakerSearchTarget.UNIVERSAL_CODE -> f.code.lowercase(Locale.ROOT).contains(q)
                    MakerSearchTarget.SUBFLAG_CODE -> f.subFlags.any { it.code.lowercase(Locale.ROOT).contains(q) }
                    MakerSearchTarget.UNIVERSAL_NAME -> f.name.lowercase(Locale.ROOT).contains(q)
                    MakerSearchTarget.SUBFLAG_NAME -> f.subFlags.any { it.name.lowercase(Locale.ROOT).contains(q) }
                    MakerSearchTarget.CATEGORY -> f.category.lowercase(Locale.ROOT).contains(q)
                    MakerSearchTarget.VALUE -> f.subFlags.any { it.value.lowercase(Locale.ROOT).contains(q) }
                }
                if (!queryMatch) continue
            }
            filtered.add(f)
        }

        return when (sortOrder) {
            MakerSortOrder.FLAG_NUMBER -> filtered
            MakerSortOrder.NAME_ASC -> filtered.sortedBy { it.name.lowercase(Locale.ROOT) }
            MakerSortOrder.CODE_ASC -> filtered.sortedBy { it.code.toLongOrNull() ?: Long.MAX_VALUE }
            MakerSortOrder.SUBFLAGS_DESC -> filtered.sortedByDescending { it.subFlags.size }
            MakerSortOrder.MODIFIED_FIRST -> filtered.sortedByDescending { if (it.isModified || it.subFlags.any { s -> s.isModified }) 1 else 0 }
        }
    }

    fun applyFindAndReplace(
        flags: List<MakerUniversalFlag>,
        targetIds: Set<String>?,
        findText: String,
        replaceText: String,
        inNames: Boolean,
        inCodes: Boolean,
        inValues: Boolean,
        inSubFlags: Boolean
    ): Pair<List<MakerUniversalFlag>, Int> {
        if (findText.isEmpty()) return flags to 0
        var changedCount = 0
        val now = System.currentTimeMillis()
        val updated = flags.map { flag ->
            if (targetIds != null && !targetIds.contains(flag.id)) {
                flag
            } else {
                var uChanged = false
                var newName = flag.name
                var newCode = flag.code
                if (inNames && newName.contains(findText, ignoreCase = true)) {
                    newName = newName.replace(findText, replaceText, ignoreCase = true)
                    uChanged = true
                }
                if (inCodes && newCode.contains(findText)) {
                    newCode = newCode.replace(findText, replaceText)
                    uChanged = true
                }
                val newSubs = if (inSubFlags) {
                    flag.subFlags.map { sf ->
                        var sName = sf.name
                        var sCode = sf.code
                        var sVal = sf.value
                        var sChanged = false
                        if (inNames && sName.contains(findText, ignoreCase = true)) {
                            sName = sName.replace(findText, replaceText, ignoreCase = true)
                            sChanged = true
                        }
                        if (inCodes && sCode.contains(findText)) {
                            sCode = sCode.replace(findText, replaceText)
                            sChanged = true
                        }
                        if (inValues && sVal.contains(findText, ignoreCase = true)) {
                            sVal = sVal.replace(findText, replaceText, ignoreCase = true)
                            sChanged = true
                        }
                        if (sChanged) {
                            uChanged = true
                            sf.copy(
                                name = sName,
                                code = sCode,
                                value = sVal,
                                valueType = inferValueType(sVal),
                                isModified = true
                            )
                        } else sf
                    }
                } else flag.subFlags

                if (uChanged) {
                    changedCount++
                    flag.copy(
                        name = newName,
                        code = newCode,
                        subFlags = newSubs,
                        isModified = true,
                        lastEditedAt = now
                    )
                } else flag
            }
        }
        return updated to changedCount
    }

    fun restoreOriginalFlag(flag: MakerUniversalFlag): MakerUniversalFlag {
        val restoredSubs = flag.originalSubFlags.mapIndexed { idx, s ->
            s.copy(
                number = idx + 1,
                code = s.originalCode,
                name = s.originalName,
                value = s.originalValue,
                valueType = inferValueType(s.originalValue),
                isIncluded = s.originalIsIncluded,
                isModified = false
            )
        }
        return flag.copy(
            code = flag.originalCode,
            name = flag.originalName,
            isEnabled = flag.originalIsEnabled,
            subFlags = restoredSubs,
            isModified = false,
            lastEditedAt = System.currentTimeMillis()
        )
    }

    fun computeChangeRecords(before: MakerUniversalFlag, after: MakerUniversalFlag): List<MakerEntryChangeRecord> {
        val list = ArrayList<MakerEntryChangeRecord>()
        if (before.isEnabled != after.isEnabled) {
            list.add(MakerEntryChangeRecord(flagId = after.id, flagCode = after.code, flagName = after.name, fieldChanged = "Universal Switch", oldValue = before.isEnabled.toString(), newValue = after.isEnabled.toString()))
        }
        if (before.code != after.code) {
            list.add(MakerEntryChangeRecord(flagId = after.id, flagCode = after.code, flagName = after.name, fieldChanged = "Universal Code", oldValue = before.code, newValue = after.code))
        }
        if (before.name != after.name) {
            list.add(MakerEntryChangeRecord(flagId = after.id, flagCode = after.code, flagName = after.name, fieldChanged = "Universal Name", oldValue = before.name, newValue = after.name))
        }
        if (before.category != after.category) {
            list.add(MakerEntryChangeRecord(flagId = after.id, flagCode = after.code, flagName = after.name, fieldChanged = "Category", oldValue = before.category, newValue = after.category))
        }
        if (before.subFlags.size != after.subFlags.size) {
            list.add(MakerEntryChangeRecord(flagId = after.id, flagCode = after.code, flagName = after.name, fieldChanged = "Subflags Count", oldValue = before.subFlags.size.toString(), newValue = after.subFlags.size.toString()))
        } else {
            for (i in after.subFlags.indices) {
                val b = before.subFlags[i]
                val a = after.subFlags[i]
                if (b.value != a.value || b.name != a.name || b.code != a.code || b.isIncluded != a.isIncluded) {
                    list.add(
                        MakerEntryChangeRecord(
                            flagId = after.id,
                            flagCode = after.code,
                            flagName = after.name,
                            fieldChanged = "Subflag ${a.code}:${a.name}",
                            oldValue = "${b.value} (inc=${b.isIncluded})",
                            newValue = "${a.value} (inc=${a.isIncluded})"
                        )
                    )
                }
            }
        }
        return list
    }

    // --- Diagnostic & Specialized Reports ---

    fun buildAnalysisReportJson(
        flags: List<MakerUniversalFlag>,
        stats: MakerDashboardStats,
        categoryStats: List<MakerCategoryStat>
    ): String {
        val root = JSONObject()
        root.put("generatedAt", nowUtcIsoTimestamp())
        root.put("totalUniversalFlags", stats.totalUniversalFlags)
        root.put("totalSubFlags", stats.totalSubFlags)
        root.put("enabledFlags", stats.enabledFlags)
        root.put("disabledFlags", stats.disabledFlags)
        root.put("modifiedFlags", stats.modifiedFlags)
        root.put("unknownFlags", stats.unknownFlags)
        root.put("duplicateCodes", stats.duplicateCount)
        root.put("qeOverridesCount", stats.qeOverridesCount)
        val catsArr = JSONArray()
        for (c in categoryStats) {
            if (c.universalCount > 0 && c.categoryName != "See All Flags") {
                catsArr.put(
                    JSONObject().apply {
                        put("category", c.categoryName)
                        put("universalCount", c.universalCount)
                        put("subFlagCount", c.subFlagCount)
                        put("enabledCount", c.enabledCount)
                        put("modifiedCount", c.modifiedCount)
                    }
                )
            }
        }
        root.put("categories", catsArr)
        root.put("sampleModified", JSONArray(flags.filter { it.isModified }.take(100).map { "${it.code}:${it.name}" }))
        return root.toString(2)
    }

    fun buildValidationReportJson(report: MakerValidationReport): String {
        val root = JSONObject()
        root.put("format", report.format.name)
        root.put("isValid", report.isValid)
        root.put("exportedUniversalCount", report.exportedUniversalCount)
        root.put("exportedSubFlagCount", report.exportedSubFlagCount)
        val arr = JSONArray()
        for (issue in report.issues) {
            arr.put(
                JSONObject().apply {
                    put("severity", issue.severity.name)
                    put("code", issue.code)
                    put("message", issue.message)
                }
            )
        }
        root.put("issues", arr)
        return root.toString(2)
    }

    fun buildUnknownReportJson(flags: List<MakerUniversalFlag>): String {
        val root = JSONObject()
        val unknownU = flags.filter { it.isUnknown }
        root.put("unknownUniversalCount", unknownU.size)
        root.put("unknownUniversalFlags", JSONArray(unknownU.map { "${it.code}:${it.name}" }))
        val unknownSubs = JSONArray()
        for (f in flags) {
            for (s in f.subFlags) {
                if (s.isUnknown) {
                    unknownSubs.put("${f.code}:${f.name} -> ${s.code}:${s.name}=${s.value}")
                }
            }
        }
        root.put("unknownSubFlagsCount", unknownSubs.length())
        root.put("unknownSubFlags", unknownSubs)
        return root.toString(2)
    }

    fun buildDuplicatesReportJson(flags: List<MakerUniversalFlag>): String {
        val dupCodes = computeDuplicateSignatures(flags)
        val root = JSONObject()
        root.put("duplicateUniversalCount", dupCodes.size)
        root.put("duplicateCodes", JSONArray(dupCodes.sorted()))
        val details = JSONArray()
        for (code in dupCodes.sorted()) {
            val matches = flags.filter { it.code.trim() == code }
            details.put(
                JSONObject().apply {
                    put("code", code)
                    put("occurrences", matches.size)
                    put("entries", JSONArray(matches.map { "#${it.sequenceNumber} ${it.name} (${it.subFlags.size} subs)" }))
                }
            )
        }
        root.put("details", details)
        return root.toString(2)
    }
}
