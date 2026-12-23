package com.example.data

import com.example.model.BackupInputFormat
import com.example.model.BackupIssueSeverity
import com.example.model.BackupMergeSourceFile
import com.example.model.BackupMergeSubFlag
import com.example.model.BackupMergeUniversalFlag
import com.example.model.BackupValidationIssue
import com.example.model.BackupValueType
import com.squareup.moshi.JsonReader
import okio.Buffer
import okio.HashingSource
import okio.buffer
import okio.source
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.ensureActive

/**
 * Streaming Moshi-based parser and format detector for the Multi-File Backup Merge Tool.
 * Supports direct JSON backups, nested JSON backups, and iBackup v2 / other manifest envelopes.
 * Never mutates source files or active mapping databases.
 */
object BackupMergeParserEngine {

    private val NUMERIC_CODE_REGEX = Regex("^\\d+$")

    suspend fun parseString(
        rawJson: String,
        fileName: String,
        mappingIndex: MappingIndex? = null,
        lastModifiedMillis: Long? = null,
        hasReliableTimestamp: Boolean = false,
        uriString: String? = null,
        id: String = UUID.randomUUID().toString(),
        displayLabel: String = fileName
    ): BackupMergeSourceFile {
        val bytes = rawJson.toByteArray(Charsets.UTF_8)
        return parseStream(
            inputStream = ByteArrayInputStream(bytes),
            fileName = fileName,
            knownSizeBytes = bytes.size.toLong(),
            mappingIndex = mappingIndex,
            lastModifiedMillis = lastModifiedMillis,
            hasReliableTimestamp = hasReliableTimestamp,
            uriString = uriString,
            id = id,
            displayLabel = displayLabel
        )
    }

    suspend fun parseStream(
        inputStream: InputStream,
        fileName: String,
        knownSizeBytes: Long = -1L,
        mappingIndex: MappingIndex? = null,
        lastModifiedMillis: Long? = null,
        hasReliableTimestamp: Boolean = false,
        uriString: String? = null,
        id: String = UUID.randomUUID().toString(),
        displayLabel: String = fileName
    ): BackupMergeSourceFile {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val errors = ArrayList<BackupValidationIssue>()
        val warnings = ArrayList<BackupValidationIssue>()
        val counting = CountingOkioSource(inputStream.source())
        val hashing = HashingSource.sha256(counting)
        val buffered = hashing.buffer()

        var detectedFormat = BackupInputFormat.UNKNOWN
        var manifestVersion: Int? = null
        var hasBackupObject = false
        var infoObj: JSONObject? = null
        val rootMetadata = LinkedHashMap<String, String>()
        val rootFlags = LinkedHashMap<String, BackupMergeUniversalFlag>()
        val rootExtras = LinkedHashMap<String, String>()
        var rootQeJson: String? = null
        var rootQeKey = "_qe_overrides_"
        var rootDupUni = 0
        var rootDupSub = 0

        var backupFlags = LinkedHashMap<String, BackupMergeUniversalFlag>()
        val backupExtras = LinkedHashMap<String, String>()
        var backupQeJson: String? = null
        var backupQeKey = "_qe_overrides_"
        var backupDupUni = 0
        var backupDupSub = 0
        var nonObjectBackupError = false

        try {
            buffered.use { src ->
                if (!src.request(1L) && counting.bytesReadCount == 0L) {
                    errors.add(
                        BackupValidationIssue(
                            severity = BackupIssueSeverity.ERROR,
                            code = "EMPTY_FILE",
                            message = "Selected file is empty."
                        )
                    )
                    return buildInvalidFile(
                        id = id,
                        displayLabel = displayLabel,
                        fileName = fileName,
                        ext = ext,
                        uriString = uriString,
                        sizeBytes = if (knownSizeBytes >= 0L) knownSizeBytes else 0L,
                        lastModifiedMillis = lastModifiedMillis,
                        hasReliableTimestamp = hasReliableTimestamp,
                        sha256 = "",
                        errors = errors,
                        warnings = warnings
                    )
                }

                val reader = JsonReader.of(src)
                reader.isLenient = false
                if (reader.peek() != JsonReader.Token.BEGIN_OBJECT) {
                    val actual = reader.peek().name
                    errors.add(
                        BackupValidationIssue(
                            severity = BackupIssueSeverity.ERROR,
                            code = "UNSUPPORTED_ROOT",
                            message = "Expected a JSON object at root, found $actual."
                        )
                    )
                    return buildInvalidFile(
                        id = id,
                        displayLabel = displayLabel,
                        fileName = fileName,
                        ext = ext,
                        uriString = uriString,
                        sizeBytes = if (knownSizeBytes >= 0L) knownSizeBytes else counting.bytesReadCount,
                        lastModifiedMillis = lastModifiedMillis,
                        hasReliableTimestamp = hasReliableTimestamp,
                        sha256 = "",
                        errors = errors,
                        warnings = warnings
                    )
                }

                reader.beginObject()
                var counter = 0
                while (reader.hasNext()) {
                    if (++counter % 256 == 0) coroutineContext.ensureActive()
                    val key = reader.nextName()
                    val token = reader.peek()

                    when {
                        key == "manifest_version" -> {
                            val raw = StreamingJsonIo.readCurrentValueAsRawJson(reader)
                            rootMetadata[key] = raw
                            manifestVersion = raw.trim().toIntOrNull()
                            if (manifestVersion == null) {
                                warnings.add(
                                    BackupValidationIssue(
                                        severity = BackupIssueSeverity.WARNING,
                                        code = "INVALID_MANIFEST_VERSION",
                                        message = "manifest_version value '$raw' is not an integer.",
                                        location = key
                                    )
                                )
                            } else if (manifestVersion != 2) {
                                warnings.add(
                                    BackupValidationIssue(
                                        severity = BackupIssueSeverity.WARNING,
                                        code = "UNSUPPORTED_MANIFEST_VERSION",
                                        message = "manifest_version $manifestVersion differs from standard v2; data will still be preserved.",
                                        location = key
                                    )
                                )
                            }
                        }

                        key == "info" && token == JsonReader.Token.BEGIN_OBJECT -> {
                            val raw = StreamingJsonIo.readCurrentValueAsRawJson(reader)
                            rootMetadata[key] = raw
                            infoObj = runCatching { JSONObject(raw) }.getOrNull()
                        }

                        key == "backup" -> {
                            if (token == JsonReader.Token.BEGIN_OBJECT) {
                                hasBackupObject = true
                                val parsedBackup = parseBackupObjectStreaming(
                                    reader = reader,
                                    sourceFileId = id,
                                    sourceFileName = displayLabel.ifBlank { fileName },
                                    mappingIndex = mappingIndex,
                                    warnings = warnings
                                )
                                backupFlags = parsedBackup.flags
                                backupExtras.putAll(parsedBackup.extras)
                                backupQeJson = parsedBackup.qeJson
                                backupQeKey = parsedBackup.qeKeyName
                                backupDupUni = parsedBackup.dupUniversalCount
                                backupDupSub = parsedBackup.dupSubFlagCount
                            } else {
                                nonObjectBackupError = true
                                val raw = StreamingJsonIo.readCurrentValueAsRawJson(reader)
                                rootMetadata[key] = raw
                                errors.add(
                                    BackupValidationIssue(
                                        severity = BackupIssueSeverity.ERROR,
                                        code = "INVALID_BACKUP_FIELD",
                                        message = "The 'backup' field must be a JSON object, found $token.",
                                        location = "backup"
                                    )
                                )
                            }
                        }

                        key == "_qe_overrides_" || key == "qe_overrides" -> {
                            rootQeKey = key
                            rootQeJson = StreamingJsonIo.readCurrentValueAsRawJson(reader)
                        }

                        token == JsonReader.Token.BEGIN_ARRAY -> {
                            val dupTracker = DupCounter()
                            val flag = parseFlagFromArray(
                                reader = reader,
                                rawKey = key,
                                sourceFileId = id,
                                sourceFileName = displayLabel.ifBlank { fileName },
                                mappingIndex = mappingIndex,
                                warnings = warnings,
                                dupCounter = dupTracker
                            )
                            rootDupSub += dupTracker.subDuplicates
                            val existing = rootFlags[flag.reliableKey]
                            if (existing != null) {
                                rootDupUni++
                                warnings.add(
                                    BackupValidationIssue(
                                        severity = BackupIssueSeverity.WARNING,
                                        code = "DUPLICATE_UNIVERSAL_IN_FILE",
                                        message = "Duplicate Universal Flag '${flag.name}' (${flag.code.ifBlank { flag.reliableKey }}) merged within file.",
                                        location = key
                                    )
                                )
                                mergeInPlaceWithinSameFile(existing, flag)
                            } else {
                                rootFlags[flag.reliableKey] = flag
                            }
                        }

                        token == JsonReader.Token.BEGIN_OBJECT -> {
                            val rawObj = StreamingJsonIo.readCurrentValueAsRawJson(reader)
                            if (looksLikeFlagKey(key, mappingIndex)) {
                                val dupTracker = DupCounter()
                                val flag = parseFlagFromObjectRaw(
                                    rawKey = key,
                                    rawObjJson = rawObj,
                                    sourceFileId = id,
                                    sourceFileName = displayLabel.ifBlank { fileName },
                                    mappingIndex = mappingIndex,
                                    warnings = warnings,
                                    dupCounter = dupTracker
                                )
                                rootDupSub += dupTracker.subDuplicates
                                val existing = rootFlags[flag.reliableKey]
                                if (existing != null) {
                                    rootDupUni++
                                    mergeInPlaceWithinSameFile(existing, flag)
                                } else {
                                    rootFlags[flag.reliableKey] = flag
                                }
                            } else {
                                rootExtras[key] = rawObj
                                rootMetadata[key] = rawObj
                            }
                        }

                        else -> {
                            val raw = StreamingJsonIo.readCurrentValueAsRawJson(reader)
                            rootExtras[key] = raw
                            if (looksLikeMetadataKey(key)) {
                                rootMetadata[key] = raw
                            }
                        }
                    }
                }
                reader.endObject()

                // Verify no trailing garbage after closing root brace
                if (reader.peek() != JsonReader.Token.END_DOCUMENT) {
                    errors.add(
                        BackupValidationIssue(
                            severity = BackupIssueSeverity.ERROR,
                            code = "TRAILING_CONTENT",
                            message = "Unexpected trailing content after root JSON object."
                        )
                    )
                }
            }
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (oom: OutOfMemoryError) {
            errors.add(
                BackupValidationIssue(
                    severity = BackupIssueSeverity.ERROR,
                    code = "OUT_OF_MEMORY",
                    message = "File exceeds available device memory. Try merging fewer files at once."
                )
            )
            return buildInvalidFile(
                id = id,
                displayLabel = displayLabel,
                fileName = fileName,
                ext = ext,
                uriString = uriString,
                sizeBytes = if (knownSizeBytes >= 0L) knownSizeBytes else counting.bytesReadCount,
                lastModifiedMillis = lastModifiedMillis,
                hasReliableTimestamp = hasReliableTimestamp,
                sha256 = "",
                errors = errors,
                warnings = warnings
            )
        } catch (e: Exception) {
            errors.add(
                BackupValidationIssue(
                    severity = BackupIssueSeverity.ERROR,
                    code = "MALFORMED_JSON",
                    message = "Malformed JSON: ${e.message ?: "syntax error"}"
                )
            )
            return buildInvalidFile(
                id = id,
                displayLabel = displayLabel,
                fileName = fileName,
                ext = ext,
                uriString = uriString,
                sizeBytes = if (knownSizeBytes >= 0L) knownSizeBytes else counting.bytesReadCount,
                lastModifiedMillis = lastModifiedMillis,
                hasReliableTimestamp = hasReliableTimestamp,
                sha256 = "",
                errors = errors,
                warnings = warnings
            )
        }

        // Validate missing backup object when manifest_version is declared
        if (manifestVersion != null && !hasBackupObject && !nonObjectBackupError) {
            errors.add(
                BackupValidationIssue(
                    severity = BackupIssueSeverity.ERROR,
                    code = "MISSING_BACKUP_OBJECT",
                    message = "Invalid iBackup structure: manifest_version is present but 'backup' object is missing."
                )
            )
        }

        detectedFormat = when {
            errors.isNotEmpty() -> BackupInputFormat.UNKNOWN
            manifestVersion == 2 && hasBackupObject -> BackupInputFormat.IBACKUP_V2
            manifestVersion != null && hasBackupObject -> BackupInputFormat.IBACKUP_OTHER
            hasBackupObject -> BackupInputFormat.JSON_NESTED
            else -> BackupInputFormat.JSON_DIRECT
        }

        val finalFlags = if (hasBackupObject) backupFlags else rootFlags
        val finalExtras = if (hasBackupObject) backupExtras else rootExtras
        val finalQeJson = if (hasBackupObject) backupQeJson ?: rootQeJson else rootQeJson
        val finalQeKey = if (hasBackupObject && backupQeJson != null) backupQeKey else rootQeKey
        val finalDupUni = if (hasBackupObject) backupDupUni else rootDupUni
        val finalDupSub = if (hasBackupObject) backupDupSub else rootDupSub

        val subCount = finalFlags.values.sumOf { it.subFlags.size }
        val totalSettings = subCount + finalExtras.size + if (finalQeJson != null) 1 else 0
        val isEmpty = finalFlags.isEmpty() && finalExtras.isEmpty() && finalQeJson == null

        if (isEmpty && errors.isEmpty()) {
            warnings.add(
                BackupValidationIssue(
                    severity = BackupIssueSeverity.WARNING,
                    code = "EMPTY_BACKUP",
                    message = "Backup contains zero Universal Flags or settings."
                )
            )
        }

        // Check info metadata
        val infoName = infoObj?.optString("name")?.trim().orEmpty()
        val infoAuthor = infoObj?.optString("author")?.trim().orEmpty()
        val infoAuthorId = infoObj?.optString("author_id")?.trim().orEmpty()
        val infoReleaseId = infoObj?.optString("release_id")?.trim().orEmpty()
        val infoVersion = infoObj?.optString("version")?.trim().orEmpty()
        val infoReleaseDate = infoObj?.optString("release_date")?.trim().orEmpty()
        val infoChangelog = infoObj?.optString("changelog")?.trim().orEmpty()
        val pkgName = infoObj?.optString("package")?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: infoObj?.optString("package_name")?.trim().orEmpty()

        val actualSize = if (knownSizeBytes >= 0L) knownSizeBytes else counting.bytesReadCount
        val sha256 = runCatching { hashing.hash.hex() }.getOrDefault("")

        return BackupMergeSourceFile(
            id = id,
            displayLabel = displayLabel.ifBlank { fileName },
            fileName = fileName,
            extension = ext,
            uriString = uriString,
            sizeBytes = actualSize,
            lastModifiedMillis = lastModifiedMillis,
            hasReliableTimestamp = hasReliableTimestamp,
            sha256 = sha256,
            detectedFormat = detectedFormat,
            manifestVersion = manifestVersion,
            backupVersion = infoVersion,
            packageName = pkgName,
            infoName = infoName,
            author = infoAuthor,
            authorId = infoAuthorId,
            releaseId = infoReleaseId,
            releaseDate = infoReleaseDate,
            changelog = infoChangelog,
            universalFlagCount = finalFlags.size,
            subFlagCount = subCount,
            totalSettingsCount = totalSettings,
            duplicateUniversalCount = finalDupUni,
            duplicateSubFlagCount = finalDupSub,
            isValid = errors.isEmpty(),
            isEmptyBackup = isEmpty,
            errors = errors,
            warnings = warnings.take(100),
            flagsByKey = finalFlags,
            qeOverridesRawJson = finalQeJson,
            qeOverridesKeyName = finalQeKey,
            preservedBackupExtras = finalExtras,
            preservedRootMetadata = rootMetadata
        )
    }

    private data class ParsedBackupSection(
        val flags: LinkedHashMap<String, BackupMergeUniversalFlag>,
        val extras: LinkedHashMap<String, String>,
        val qeJson: String?,
        val qeKeyName: String,
        val dupUniversalCount: Int,
        val dupSubFlagCount: Int
    )

    private data class DupCounter(var subDuplicates: Int = 0)

    private suspend fun parseBackupObjectStreaming(
        reader: JsonReader,
        sourceFileId: String,
        sourceFileName: String,
        mappingIndex: MappingIndex?,
        warnings: MutableList<BackupValidationIssue>
    ): ParsedBackupSection {
        val flags = LinkedHashMap<String, BackupMergeUniversalFlag>(256)
        val extras = LinkedHashMap<String, String>()
        var qeJson: String? = null
        var qeKeyName = "_qe_overrides_"
        var dupUni = 0
        var dupSub = 0

        reader.beginObject()
        var counter = 0
        while (reader.hasNext()) {
            if (++counter % 256 == 0) coroutineContext.ensureActive()
            val key = reader.nextName()
            val token = reader.peek()

            when {
                key == "_qe_overrides_" || key == "qe_overrides" -> {
                    qeKeyName = key
                    qeJson = StreamingJsonIo.readCurrentValueAsRawJson(reader)
                }

                token == JsonReader.Token.BEGIN_ARRAY -> {
                    val dupTracker = DupCounter()
                    val flag = parseFlagFromArray(
                        reader = reader,
                        rawKey = key,
                        sourceFileId = sourceFileId,
                        sourceFileName = sourceFileName,
                        mappingIndex = mappingIndex,
                        warnings = warnings,
                        dupCounter = dupTracker
                    )
                    dupSub += dupTracker.subDuplicates
                    val existing = flags[flag.reliableKey]
                    if (existing != null) {
                        dupUni++
                        warnings.add(
                            BackupValidationIssue(
                                severity = BackupIssueSeverity.WARNING,
                                code = "DUPLICATE_UNIVERSAL_IN_FILE",
                                message = "Duplicate Universal Flag '${flag.name}' (${flag.code.ifBlank { flag.reliableKey }}) merged within file.",
                                location = "backup.$key"
                            )
                        )
                        mergeInPlaceWithinSameFile(existing, flag)
                    } else {
                        flags[flag.reliableKey] = flag
                    }
                }

                token == JsonReader.Token.BEGIN_OBJECT -> {
                    val rawObj = StreamingJsonIo.readCurrentValueAsRawJson(reader)
                    if (looksLikeFlagKey(key, mappingIndex)) {
                        val dupTracker = DupCounter()
                        val flag = parseFlagFromObjectRaw(
                            rawKey = key,
                            rawObjJson = rawObj,
                            sourceFileId = sourceFileId,
                            sourceFileName = sourceFileName,
                            mappingIndex = mappingIndex,
                            warnings = warnings,
                            dupCounter = dupTracker
                        )
                        dupSub += dupTracker.subDuplicates
                        val existing = flags[flag.reliableKey]
                        if (existing != null) {
                            dupUni++
                            mergeInPlaceWithinSameFile(existing, flag)
                        } else {
                            flags[flag.reliableKey] = flag
                        }
                    } else {
                        extras[key] = rawObj
                    }
                }

                else -> {
                    // Unexpected scalar or null value at backup root — preserve verbatim + warn
                    val raw = StreamingJsonIo.readCurrentValueAsRawJson(reader)
                    extras[key] = raw
                    warnings.add(
                        BackupValidationIssue(
                            severity = BackupIssueSeverity.WARNING,
                            code = "PRESERVED_NON_ARRAY_ENTRY",
                            message = "Preserved non-array backup entry '$key' (${token.name}).",
                            location = "backup.$key"
                        )
                    )
                }
            }
        }
        reader.endObject()

        return ParsedBackupSection(
            flags = flags,
            extras = extras,
            qeJson = qeJson,
            qeKeyName = qeKeyName,
            dupUniversalCount = dupUni,
            dupSubFlagCount = dupSub
        )
    }

    private fun parseFlagFromArray(
        reader: JsonReader,
        rawKey: String,
        sourceFileId: String,
        sourceFileName: String,
        mappingIndex: MappingIndex?,
        warnings: MutableList<BackupValidationIssue>,
        dupCounter: DupCounter
    ): BackupMergeUniversalFlag {
        val header = resolveUniversalHeader(rawKey, mappingIndex, warnings)
        val subs = LinkedHashMap<String, BackupMergeSubFlag>()

        reader.beginArray()
        var idx = 0
        while (reader.hasNext()) {
            val token = reader.peek()
            val sub = when (token) {
                JsonReader.Token.STRING -> {
                    val str = reader.nextString()
                    parseSubFlagStringEntry(
                        rawEntry = str,
                        index = idx,
                        parentCode = header.code,
                        mappingIndex = mappingIndex,
                        sourceFileId = sourceFileId,
                        sourceFileName = sourceFileName,
                        warnings = warnings
                    )
                }
                JsonReader.Token.BOOLEAN -> {
                    val b = reader.nextBoolean()
                    BackupMergeSubFlag(
                        reliableKey = "IDX:$idx",
                        code = "",
                        name = "item_$idx",
                        rawKeyToken = "$idx",
                        rawEntry = b.toString(),
                        valueType = BackupValueType.BOOLEAN,
                        rawValueJson = b.toString(),
                        displayValue = b.toString(),
                        isEnabledBool = b,
                        sourceFileId = sourceFileId,
                        sourceFileName = sourceFileName,
                        isStringArrayItem = false
                    )
                }
                JsonReader.Token.NUMBER -> {
                    val raw = reader.nextString()
                    val vType = classifyNumberToken(raw)
                    BackupMergeSubFlag(
                        reliableKey = "IDX:$idx",
                        code = "",
                        name = "item_$idx",
                        rawKeyToken = "$idx",
                        rawEntry = raw,
                        valueType = vType,
                        rawValueJson = raw,
                        displayValue = raw,
                        isEnabledBool = null,
                        sourceFileId = sourceFileId,
                        sourceFileName = sourceFileName,
                        isStringArrayItem = false
                    )
                }
                JsonReader.Token.NULL -> {
                    reader.nextNull<Any?>()
                    BackupMergeSubFlag(
                        reliableKey = "IDX:$idx",
                        code = "",
                        name = "item_$idx",
                        rawKeyToken = "$idx",
                        rawEntry = "null",
                        valueType = BackupValueType.NULL,
                        rawValueJson = "null",
                        displayValue = "null",
                        isEnabledBool = null,
                        sourceFileId = sourceFileId,
                        sourceFileName = sourceFileName,
                        isStringArrayItem = false
                    )
                }
                else -> {
                    val raw = StreamingJsonIo.readCurrentValueAsRawJson(reader)
                    val vType = if (token == JsonReader.Token.BEGIN_ARRAY) BackupValueType.ARRAY else BackupValueType.OBJECT
                    BackupMergeSubFlag(
                        reliableKey = "RAW:${raw.hashCode()}:$idx",
                        code = "",
                        name = "entry_$idx",
                        rawKeyToken = "$idx",
                        rawEntry = raw,
                        valueType = vType,
                        rawValueJson = raw,
                        displayValue = raw.take(80),
                        isEnabledBool = null,
                        sourceFileId = sourceFileId,
                        sourceFileName = sourceFileName,
                        isStringArrayItem = false
                    )
                }
            }
            idx++
            if (subs.containsKey(sub.reliableKey)) {
                dupCounter.subDuplicates++
                warnings.add(
                    BackupValidationIssue(
                        severity = BackupIssueSeverity.WARNING,
                        code = "DUPLICATE_SUBFLAG_IN_FILE",
                        message = "Duplicate SubFlag '${sub.name.ifBlank { sub.rawKeyToken }}' in '${header.name}'.",
                        location = rawKey
                    )
                )
            }
            subs[sub.reliableKey] = sub
        }
        reader.endArray()

        return BackupMergeUniversalFlag(
            reliableKey = header.reliableKey,
            code = header.code,
            name = header.name,
            rawBackupKey = rawKey,
            category = header.category,
            isUnknown = header.isUnknown,
            isObjectValue = false,
            subFlags = subs,
            sourceFileId = sourceFileId,
            sourceFileName = sourceFileName,
            hasInvalidCode = header.hasInvalidCode,
            duplicateSubKeysSeen = dupCounter.subDuplicates
        )
    }

    private fun parseFlagFromObjectRaw(
        rawKey: String,
        rawObjJson: String,
        sourceFileId: String,
        sourceFileName: String,
        mappingIndex: MappingIndex?,
        warnings: MutableList<BackupValidationIssue>,
        dupCounter: DupCounter
    ): BackupMergeUniversalFlag {
        val header = resolveUniversalHeader(rawKey, mappingIndex, warnings)
        val subs = LinkedHashMap<String, BackupMergeSubFlag>()

        val reader = JsonReader.of(Buffer().writeUtf8(rawObjJson))
        reader.isLenient = true
        reader.beginObject()
        while (reader.hasNext()) {
            val sKey = reader.nextName()
            val sToken = reader.peek()
            val rawVal = StreamingJsonIo.readCurrentValueAsRawJson(reader)
            val parsedVal = classifyJsonFragment(rawVal, sToken)

            val parts = sKey.split(':', limit = 2)
            val left = parts[0].trim()
            val right = parts.getOrNull(1)?.trim().orEmpty()
            val leftNum = isNumericCode(left)
            val resolvedSub = if (header.code.isNotEmpty() && mappingIndex != null) {
                mappingIndex.resolveSubFlag(header.code, if (leftNum) left else right.ifBlank { left })
            } else null

            val sCode = when {
                leftNum -> left
                resolvedSub != null -> resolvedSub.code
                else -> ""
            }
            val sName = when {
                right.isNotEmpty() -> right
                !leftNum -> left
                resolvedSub != null -> resolvedSub.name
                else -> left
            }
            val reliableSubKey = when {
                sCode.isNotEmpty() -> "CODE:$sCode"
                sName.isNotEmpty() -> "NAME:$sName"
                else -> "RAW:$sKey"
            }

            if (subs.containsKey(reliableSubKey)) {
                dupCounter.subDuplicates++
            }
            subs[reliableSubKey] = BackupMergeSubFlag(
                reliableKey = reliableSubKey,
                code = sCode,
                name = sName,
                rawKeyToken = sKey,
                rawEntry = sKey,
                valueType = parsedVal.type,
                rawValueJson = rawVal,
                displayValue = parsedVal.displayValue,
                isEnabledBool = parsedVal.boolValue,
                sourceFileId = sourceFileId,
                sourceFileName = sourceFileName,
                isStructuredEntry = true,
                isStringArrayItem = false
            )
        }
        reader.endObject()

        return BackupMergeUniversalFlag(
            reliableKey = header.reliableKey,
            code = header.code,
            name = header.name,
            rawBackupKey = rawKey,
            category = header.category,
            isUnknown = header.isUnknown,
            isObjectValue = true,
            rawNonArrayValueJson = rawObjJson,
            subFlags = subs,
            sourceFileId = sourceFileId,
            sourceFileName = sourceFileName,
            hasInvalidCode = header.hasInvalidCode,
            duplicateSubKeysSeen = dupCounter.subDuplicates
        )
    }

    private fun parseSubFlagStringEntry(
        rawEntry: String,
        index: Int,
        parentCode: String,
        mappingIndex: MappingIndex?,
        sourceFileId: String,
        sourceFileName: String,
        warnings: MutableList<BackupValidationIssue>
    ): BackupMergeSubFlag {
        val trimmed = rawEntry.trim()
        if (trimmed.isEmpty()) {
            warnings.add(
                BackupValidationIssue(
                    severity = BackupIssueSeverity.WARNING,
                    code = "INVALID_SUBFLAG_ENTRY",
                    message = "Empty SubFlag string entry preserved at index $index."
                )
            )
            return BackupMergeSubFlag(
                reliableKey = "EMPTY:$index",
                code = "",
                name = "",
                rawKeyToken = "",
                rawEntry = rawEntry,
                valueType = BackupValueType.EMPTY,
                rawValueJson = "\"\"",
                displayValue = "(empty)",
                isEnabledBool = null,
                sourceFileId = sourceFileId,
                sourceFileName = sourceFileName,
                isInvalidEntry = true
            )
        }

        // Split into key token and optional value token preserving original separator & types
        val eqIdx = trimmed.indexOf('=')
        val keyPart: String
        val valPart: String?
        val sep: String
        if (eqIdx > 0) {
            keyPart = trimmed.substring(0, eqIdx).trim()
            valPart = trimmed.substring(eqIdx + 1)
            sep = "="
        } else {
            // Check formats like "0:true", "1:false", "2:42", "0:enabled:true"
            val parts = trimmed.split(':')
            when {
                parts.size >= 3 -> {
                    keyPart = "${parts[0].trim()}:${parts[1].trim()}"
                    valPart = parts.drop(2).joinToString(":")
                    sep = ":"
                }
                parts.size == 2 && (isLiteralValueToken(parts[1].trim()) || isNumericCode(parts[0].trim())) -> {
                    keyPart = parts[0].trim()
                    valPart = parts[1].trim()
                    sep = ":"
                }
                else -> {
                    keyPart = trimmed
                    valPart = null
                    sep = ""
                }
            }
        }

        val keyPieces = keyPart.split(':', limit = 2)
        val first = keyPieces[0].trim()
        val second = keyPieces.getOrNull(1)?.trim().orEmpty()
        val firstIsNum = isNumericCode(first)
        val resolvedSub = if (parentCode.isNotEmpty() && mappingIndex != null) {
            mappingIndex.resolveSubFlag(parentCode, if (firstIsNum) first else second.ifBlank { first })
        } else null

        val subCode = when {
            firstIsNum -> first
            resolvedSub != null -> resolvedSub.code
            else -> ""
        }
        val subName = when {
            second.isNotEmpty() -> second
            !firstIsNum && first.isNotEmpty() -> first
            resolvedSub != null -> resolvedSub.name
            subCode.isNotEmpty() -> "sub_$subCode"
            else -> keyPart
        }

        val reliableSubKey = when {
            subCode.isNotEmpty() -> "CODE:$subCode"
            subName.isNotEmpty() -> "NAME:$subName"
            else -> "RAW:$keyPart"
        }

        val classified = if (valPart == null) {
            ClassifiedValue(BackupValueType.EMPTY, "\"$rawEntry\"", "(present)", null)
        } else {
            classifyScalarStringValue(valPart)
        }

        return BackupMergeSubFlag(
            reliableKey = reliableSubKey,
            code = subCode,
            name = subName,
            rawKeyToken = keyPart,
            rawEntry = rawEntry,
            valueType = classified.type,
            rawValueJson = classified.rawJson,
            displayValue = classified.displayValue,
            isEnabledBool = classified.boolValue,
            sourceFileId = sourceFileId,
            sourceFileName = sourceFileName,
            isStringArrayItem = true,
            hasExplicitSeparator = valPart != null,
            separator = sep
        )
    }

    private data class UniversalHeader(
        val reliableKey: String,
        val code: String,
        val name: String,
        val category: String,
        val isUnknown: Boolean,
        val hasInvalidCode: Boolean
    )

    private fun resolveUniversalHeader(
        rawKey: String,
        mappingIndex: MappingIndex?,
        warnings: MutableList<BackupValidationIssue>
    ): UniversalHeader {
        val clean = rawKey.trim()
        val parts = clean.split(':', limit = 2)
        val left = parts[0].trim()
        val right = parts.getOrNull(1)?.trim().orEmpty()
        val leftIsNum = isNumericCode(left)
        val hasInvalidCode = parts.size == 2 && left.isNotEmpty() && !leftIsNum && right.isNotEmpty() && left.any { it.isDigit() }

        if (hasInvalidCode) {
            warnings.add(
                BackupValidationIssue(
                    severity = BackupIssueSeverity.WARNING,
                    code = "INVALID_UNIVERSAL_CODE",
                    message = "Universal Flag key '$rawKey' has a non-numeric code prefix.",
                    location = rawKey
                )
            )
        }

        val resolved = if (mappingIndex != null) {
            when {
                leftIsNum -> mappingIndex.resolveUniversal(left)
                right.isNotEmpty() -> mappingIndex.resolveUniversal(right)
                else -> mappingIndex.resolveUniversal(left)
            }
        } else null

        val code = when {
            leftIsNum -> left
            resolved != null -> resolved.code
            else -> ""
        }
        val name = when {
            right.isNotEmpty() -> right
            !leftIsNum && left.isNotEmpty() -> left
            resolved != null -> resolved.name
            code.isNotEmpty() -> "Unknown ($code)"
            else -> clean.ifBlank { "Unknown" }
        }
        val isUnknown = resolved == null && (right.isEmpty() && leftIsNum)
        val category = when {
            resolved != null -> resolved.category
            name.isNotBlank() && !name.startsWith("Unknown") -> MetaConfigParser.detectCategory(name)
            else -> "Other"
        }
        val reliableKey = when {
            code.isNotEmpty() -> "CODE:$code"
            name.isNotEmpty() -> "NAME:$name"
            else -> "RAW:$clean"
        }
        return UniversalHeader(
            reliableKey = reliableKey,
            code = code,
            name = name,
            category = category,
            isUnknown = isUnknown,
            hasInvalidCode = hasInvalidCode
        )
    }

    private fun mergeInPlaceWithinSameFile(
        target: BackupMergeUniversalFlag,
        incoming: BackupMergeUniversalFlag
    ) {
        for ((k, v) in incoming.subFlags) {
            target.subFlags[k] = v
        }
    }

    private data class ClassifiedValue(
        val type: BackupValueType,
        val rawJson: String,
        val displayValue: String,
        val boolValue: Boolean?
    )

    private fun classifyScalarStringValue(raw: String): ClassifiedValue {
        val t = raw.trim()
        return when {
            t.equals("true", ignoreCase = true) -> ClassifiedValue(BackupValueType.BOOLEAN, "true", "true", true)
            t.equals("false", ignoreCase = true) -> ClassifiedValue(BackupValueType.BOOLEAN, "false", "false", false)
            t.equals("null", ignoreCase = true) -> ClassifiedValue(BackupValueType.NULL, "null", "null", null)
            t.isEmpty() -> ClassifiedValue(BackupValueType.EMPTY, "\"\"", "(empty)", null)
            t.toLongOrNull() != null -> ClassifiedValue(BackupValueType.INTEGER, t, t, null)
            t.toDoubleOrNull() != null && !t.toDouble().isNaN() && !t.toDouble().isInfinite() ->
                ClassifiedValue(BackupValueType.DECIMAL, t, t, null)
            else -> {
                val escaped = JSONObject.quote(raw)
                ClassifiedValue(BackupValueType.STRING, escaped, raw, null)
            }
        }
    }

    private fun classifyJsonFragment(rawJson: String, token: JsonReader.Token): ClassifiedValue {
        val trimmed = rawJson.trim()
        return when (token) {
            JsonReader.Token.BOOLEAN -> {
                val b = trimmed.equals("true", ignoreCase = true)
                ClassifiedValue(BackupValueType.BOOLEAN, if (b) "true" else "false", b.toString(), b)
            }
            JsonReader.Token.NUMBER -> {
                val vType = classifyNumberToken(trimmed)
                ClassifiedValue(vType, trimmed, trimmed, null)
            }
            JsonReader.Token.NULL -> ClassifiedValue(BackupValueType.NULL, "null", "null", null)
            JsonReader.Token.STRING -> {
                val unquoted = runCatching {
                    val r = JsonReader.of(Buffer().writeUtf8(trimmed))
                    r.nextString()
                }.getOrDefault(trimmed)
                val type = if (unquoted.isEmpty()) BackupValueType.EMPTY else BackupValueType.STRING
                ClassifiedValue(type, trimmed, unquoted, null)
            }
            JsonReader.Token.BEGIN_ARRAY -> ClassifiedValue(BackupValueType.ARRAY, trimmed, trimmed.take(80), null)
            JsonReader.Token.BEGIN_OBJECT -> ClassifiedValue(BackupValueType.OBJECT, trimmed, trimmed.take(80), null)
            else -> ClassifiedValue(BackupValueType.STRING, trimmed, trimmed, null)
        }
    }

    private fun classifyNumberToken(raw: String): BackupValueType {
        return if (raw.contains('.') || raw.contains('e', ignoreCase = true)) {
            BackupValueType.DECIMAL
        } else {
            BackupValueType.INTEGER
        }
    }

    private fun isLiteralValueToken(token: String): Boolean {
        return token.equals("true", ignoreCase = true) ||
            token.equals("false", ignoreCase = true) ||
            token.equals("null", ignoreCase = true) ||
            token.toLongOrNull() != null ||
            token.toDoubleOrNull() != null
    }

    private fun looksLikeFlagKey(key: String, mappingIndex: MappingIndex?): Boolean {
        if (key == "info" || key == "metadata" || key == "meta" || key == "headers" || key == "config") {
            return false
        }
        val first = key.substringBefore(':').trim()
        if (isNumericCode(first)) return true
        if (mappingIndex?.resolveUniversal(key) != null) return true
        return key.contains(':')
    }

    private fun looksLikeMetadataKey(key: String): Boolean {
        val lower = key.lowercase(Locale.ROOT)
        return lower in setOf("manifest_version", "info", "version", "author", "author_id", "release_id", "release_date", "package", "package_name", "name", "changelog")
    }

    private fun isNumericCode(s: String): Boolean = s.isNotEmpty() && NUMERIC_CODE_REGEX.matches(s)

    private fun buildInvalidFile(
        id: String,
        displayLabel: String,
        fileName: String,
        ext: String,
        uriString: String?,
        sizeBytes: Long,
        lastModifiedMillis: Long?,
        hasReliableTimestamp: Boolean,
        sha256: String,
        errors: List<BackupValidationIssue>,
        warnings: List<BackupValidationIssue>
    ): BackupMergeSourceFile {
        return BackupMergeSourceFile(
            id = id,
            displayLabel = displayLabel.ifBlank { fileName },
            fileName = fileName,
            extension = ext,
            uriString = uriString,
            sizeBytes = sizeBytes,
            lastModifiedMillis = lastModifiedMillis,
            hasReliableTimestamp = hasReliableTimestamp,
            sha256 = sha256,
            detectedFormat = BackupInputFormat.UNKNOWN,
            isValid = false,
            errors = errors,
            warnings = warnings
        )
    }
}
