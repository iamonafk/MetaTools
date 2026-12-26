package com.example.data.tools

import android.content.Context
import android.net.Uri
import com.example.model.SubFlag
import com.example.model.UniversalFlag
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.Locale

data class EditableMetaConfigEntry(
    val id: String,
    val flagName: String,
    val stableId: String,
    val subFlagName: String,
    val subFlagId: String,
    val valueText: String,
    val valueType: String, // BOOLEAN, NUMBER, STRING, JSON
    val category: String = ""
)

data class FlagDiffRow(
    val key: String,
    val status: FlagDiffStatus,
    val oldValue: String?,
    val newValue: String?
)

enum class FlagDiffStatus(val label: String) {
    ADDED("Added"),
    REMOVED("Removed"),
    MODIFIED("Modified"),
    UNCHANGED("Unchanged")
}

data class DependencyFinding(
    val title: String,
    val kind: String,
    val detail: String,
    val relatedKeys: List<String>
)

data class BackupIntegrityIssue(
    val severity: String, // ERROR, WARNING, INFO
    val field: String,
    val message: String
)

data class BackupIntegrityReport(
    val formatDetected: String,
    val isValid: Boolean,
    val totalKeys: Int,
    val qeOverrideCount: Int,
    val hasMetadata: Boolean,
    val issues: List<BackupIntegrityIssue>,
    val summaryText: String
)

data class BackupMetadataFields(
    val name: String,
    val author: String,
    val version: String,
    val description: String,
    val extraKeyCount: Int,
    val hasQeOverrides: Boolean
)

data class HexPage(
    val totalBytes: Long,
    val offset: Long,
    val pageBytes: ByteArray,
    val lines: List<String>
)

data class DuplicateGroup(
    val sha256: String,
    val sizeBytes: Long,
    val files: List<DuplicateFileItem>
)

data class DuplicateFileItem(
    val path: String,
    val name: String,
    val sizeBytes: Long,
    val sourceLabel: String,
    val canDeleteDirectly: Boolean
)

object MetaConfigAndBackupToolsEngine {

    // ---- MetaConfig Editor Helpers ----
    fun parseEditableEntries(rawJson: String): Result<List<EditableMetaConfigEntry>> = runCatching {
        val trimmed = rawJson.trim()
        require(trimmed.isNotEmpty()) { "JSON input is empty." }
        val root = JSONObject(trimmed)
        val out = ArrayList<EditableMetaConfigEntry>()
        val target = root.optJSONObject("_qe_overrides_") ?: root
        val keys = target.keys()
        var idx = 0
        while (keys.hasNext()) {
            val k = keys.next()
            val v = target.opt(k)
            if (v is JSONObject) {
                val subKeys = v.keys()
                if (!subKeys.hasNext()) {
                    out += EditableMetaConfigEntry(
                        id = "e_${idx++}",
                        flagName = k,
                        stableId = k.filter { it.isDigit() },
                        subFlagName = "",
                        subFlagId = "",
                        valueText = "{}",
                        valueType = "JSON"
                    )
                } else {
                    while (subKeys.hasNext()) {
                        val sk = subKeys.next()
                        val sv = v.opt(sk)
                        out += EditableMetaConfigEntry(
                            id = "e_${idx++}",
                            flagName = k,
                            stableId = k.takeIf { it.all(Char::isDigit) }.orEmpty(),
                            subFlagName = sk,
                            subFlagId = sk.takeIf { it.all(Char::isDigit) }.orEmpty(),
                            valueText = sv?.toString() ?: "null",
                            valueType = detectValueType(sv)
                        )
                    }
                }
            } else {
                out += EditableMetaConfigEntry(
                    id = "e_${idx++}",
                    flagName = k,
                    stableId = k.takeIf { it.all(Char::isDigit) }.orEmpty(),
                    subFlagName = "",
                    subFlagId = "",
                    valueText = v?.toString() ?: "null",
                    valueType = detectValueType(v)
                )
            }
        }
        out
    }

    fun validateEditableEntry(entry: EditableMetaConfigEntry): String? {
        if (entry.flagName.isBlank() && entry.stableId.isBlank()) {
            return "Universal Flag name or Stable ID is required."
        }
        if (entry.stableId.isNotBlank() && !entry.stableId.all(Char::isDigit)) {
            return "Stable ID must contain digits only."
        }
        if (entry.subFlagId.isNotBlank() && !entry.subFlagId.all(Char::isDigit)) {
            return "SubFlag ID must contain digits only."
        }
        return when (entry.valueType) {
            "BOOLEAN" -> if (entry.valueText.lowercase(Locale.ROOT) in setOf("true", "false")) null else "Boolean value must be 'true' or 'false'."
            "NUMBER" -> if (entry.valueText.toDoubleOrNull() != null) null else "Numeric value is invalid."
            "JSON" -> runCatching {
                val t = entry.valueText.trim()
                if (t.startsWith("[")) JSONArray(t) else JSONObject(t)
                null
            }.getOrElse { "Invalid JSON value: ${it.message}" }
            else -> null
        }
    }

    fun buildJsonFromEntries(entries: List<EditableMetaConfigEntry>, wrapQeOverrides: Boolean = true): String {
        val inner = JSONObject()
        entries.forEach { e ->
            val parentKey = e.flagName.ifBlank { e.stableId }
            val typedVal: Any = when (e.valueType) {
                "BOOLEAN" -> e.valueText.equals("true", ignoreCase = true)
                "NUMBER" -> e.valueText.toLongOrNull() ?: e.valueText.toDoubleOrNull() ?: 0
                "JSON" -> runCatching {
                    val t = e.valueText.trim()
                    if (t.startsWith("[")) JSONArray(t) else JSONObject(t)
                }.getOrDefault(e.valueText)
                else -> e.valueText
            }
            if (e.subFlagName.isNotBlank() || e.subFlagId.isNotBlank()) {
                val subKey = e.subFlagName.ifBlank { e.subFlagId }
                val existing = inner.optJSONObject(parentKey) ?: JSONObject()
                existing.put(subKey, typedVal)
                inner.put(parentKey, existing)
            } else {
                inner.put(parentKey, typedVal)
            }
        }
        return if (wrapQeOverrides) {
            JSONObject().put("_qe_overrides_", inner).toString(2)
        } else {
            inner.toString(2)
        }
    }

    private fun detectValueType(v: Any?): String = when (v) {
        is Boolean -> "BOOLEAN"
        is Number -> "NUMBER"
        is JSONObject, is JSONArray -> "JSON"
        else -> "STRING"
    }

    // ---- Flag Diff Viewer ----
    fun diffFlagConfigs(rawA: String, rawB: String): Result<List<FlagDiffRow>> = runCatching {
        val mapA = flattenConfigToMap(rawA)
        val mapB = flattenConfigToMap(rawB)
        val allKeys = (mapA.keys + mapB.keys).toSortedSet()
        allKeys.map { key ->
            val a = mapA[key]
            val b = mapB[key]
            when {
                a == null && b != null -> FlagDiffRow(key, FlagDiffStatus.ADDED, null, b)
                a != null && b == null -> FlagDiffRow(key, FlagDiffStatus.REMOVED, a, null)
                a != b -> FlagDiffRow(key, FlagDiffStatus.MODIFIED, a, b)
                else -> FlagDiffRow(key, FlagDiffStatus.UNCHANGED, a, b)
            }
        }
    }

    private fun flattenConfigToMap(raw: String): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return out
        if (trimmed.startsWith("{")) {
            val root = JSONObject(trimmed)
            val target = root.optJSONObject("_qe_overrides_") ?: root
            flattenJsonObject(target, "", out)
        } else {
            // Support simple iBackup key=value or key:value lines
            trimmed.lineSequence().forEach { line ->
                val l = line.trim()
                if (l.isNotEmpty() && !l.startsWith("#")) {
                    val sep = when {
                        l.contains("=") -> "="
                        l.contains(":") -> ":"
                        else -> null
                    }
                    if (sep != null) {
                        val k = l.substringBefore(sep).trim()
                        val v = l.substringAfter(sep).trim()
                        if (k.isNotEmpty()) out[k] = v
                    }
                }
            }
        }
        return out
    }

    private fun flattenJsonObject(obj: JSONObject, prefix: String, out: MutableMap<String, String>) {
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val full = if (prefix.isEmpty()) k else "$prefix.$k"
            val v = obj.opt(k)
            if (v is JSONObject) {
                if (v.length() == 0) out[full] = "{}"
                else flattenJsonObject(v, full, out)
            } else {
                out[full] = v?.toString() ?: "null"
            }
        }
    }

    // ---- Flag Dependency Analyzer (only real structural relationships) ----
    fun analyzeDependencies(flags: List<UniversalFlag>, optionalBackupJson: String = ""): List<DependencyFinding> {
        val findings = ArrayList<DependencyFinding>()
        // 1. Duplicate universal codes
        flags.groupBy { it.code }.filter { it.value.size > 1 }.forEach { (code, dupes) ->
            findings += DependencyFinding(
                title = "Duplicate Universal Code: $code",
                kind = "CONFLICT",
                detail = "${dupes.size} Universal Flags share code $code in the active mapping.",
                relatedKeys = dupes.map { it.name }
            )
        }
        // 2. Shared name prefixes (real naming clusters)
        val prefixGroups = flags.groupBy { f ->
            val parts = f.name.split('_')
            if (parts.size >= 3) parts.take(3).joinToString("_") else parts.take(2).joinToString("_")
        }.filter { it.key.length >= 4 && it.value.size >= 3 }
            .entries.sortedByDescending { it.value.size }
            .take(20)
        prefixGroups.forEach { (prefix, group) ->
            findings += DependencyFinding(
                title = "Prefix Cluster: ${prefix}_*",
                kind = "CLUSTER",
                detail = "${group.size} flags share the exact prefix '$prefix' across categories: ${group.map { it.category }.distinct().joinToString(", ")}.",
                relatedKeys = group.take(8).map { "${it.name} (${it.code})" }
            )
        }
        // 3. Large parent flags with many subflags
        flags.sortedByDescending { it.subFlags.size }.take(10).filter { it.subFlags.size >= 10 }.forEach { f ->
            findings += DependencyFinding(
                title = "Parent Hub: ${f.name}",
                kind = "PARENT_GROUP",
                detail = "Contains ${f.subFlags.size} SubFlags bound to Stable ID ${f.code} (${f.category}).",
                relatedKeys = f.subFlags.take(6).map { "${it.code}: ${it.name}" }
            )
        }
        // 4. Optional backup cross-check for missing parent references
        if (optionalBackupJson.isNotBlank()) {
            runCatching {
                val root = JSONObject(optionalBackupJson.trim())
                val overrides = root.optJSONObject("_qe_overrides_") ?: root
                val knownNames = flags.map { it.name }.toSet()
                val knownCodes = flags.map { it.code }.toSet()
                val unknownKeys = ArrayList<String>()
                overrides.keys().forEach { k ->
                    if (k !in knownNames && k !in knownCodes && !k.startsWith("_") && !k.startsWith("metatools")) {
                        unknownKeys += k
                    }
                }
                if (unknownKeys.isNotEmpty()) {
                    findings += DependencyFinding(
                        title = "Unmapped Keys in Backup",
                        kind = "WARNING",
                        detail = "${unknownKeys.size} key(s) in the pasted backup do not match any Universal Flag name or code in the active mapping.",
                        relatedKeys = unknownKeys.take(10)
                    )
                }
            }
        }
        return findings
    }

    // ---- Backup Integrity Checker ----
    fun checkBackupIntegrity(rawContent: String): BackupIntegrityReport {
        val trimmed = rawContent.trim()
        val issues = ArrayList<BackupIntegrityIssue>()
        if (trimmed.isEmpty()) {
            return BackupIntegrityReport(
                formatDetected = "Empty",
                isValid = false,
                totalKeys = 0,
                qeOverrideCount = 0,
                hasMetadata = false,
                issues = listOf(BackupIntegrityIssue("ERROR", "root", "File content is empty.")),
                summaryText = "Empty input cannot be validated."
            )
        }
        if (trimmed.startsWith("{")) {
            return try {
                val root = JSONObject(trimmed)
                val hasQe = root.has("_qe_overrides_")
                val qeObj = root.optJSONObject("_qe_overrides_")
                val format = when {
                    root.has("instaair_version") || root.optString("format").contains("instaair", true) -> "InstaAir JSON"
                    root.has("hushgram") || root.optString("format").contains("hushgram", true) -> "HushGram JSON"
                    hasQe -> "MetaConfig JSON (_qe_overrides_)"
                    else -> "Standard JSON Backup"
                }
                val hasMeta = root.has("_metadata") || root.has("metadata") || root.has("backup_name") || root.has("author")
                val target = qeObj ?: root
                var count = 0
                val keys = target.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    count++
                    val v = target.opt(k)
                    if (k.isBlank()) {
                        issues += BackupIntegrityIssue("ERROR", "(blank)", "Empty key name detected.")
                    }
                    if (v == null || v == JSONObject.NULL) {
                        issues += BackupIntegrityIssue("WARNING", k, "Value is null.")
                    } else if (v is String && v.isBlank()) {
                        issues += BackupIntegrityIssue("INFO", k, "Empty string value.")
                    } else if (v is JSONObject && v.length() == 0) {
                        issues += BackupIntegrityIssue("WARNING", k, "Nested object is empty.")
                    }
                }
                if (!hasQe && format == "Standard JSON Backup") {
                    issues += BackupIntegrityIssue("INFO", "_qe_overrides_", "No '_qe_overrides_' container detected; standard flat/nested JSON assumed.")
                }
                // Detect duplicate keys in raw text (basic check at top level)
                val keyPattern = Regex(""""([^"]+)"\s*:""")
                val dupKeys = keyPattern.findAll(trimmed).map { it.groupValues[1] }.groupingBy { it }.eachCount().filter { it.value > 1 }
                if (dupKeys.size > 0 && dupKeys.keys.any { it == "_qe_overrides_" || it == "_metadata" }) {
                    issues += BackupIntegrityIssue("ERROR", dupKeys.keys.first(), "Duplicate top-level reserved key detected.")
                }
                val hasError = issues.any { it.severity == "ERROR" }
                BackupIntegrityReport(
                    formatDetected = format,
                    isValid = !hasError,
                    totalKeys = root.length(),
                    qeOverrideCount = qeObj?.length() ?: count,
                    hasMetadata = hasMeta,
                    issues = issues,
                    summaryText = if (!hasError) "Valid $format with ${qeObj?.length() ?: count} entry key(s)." else "Structure contains errors."
                )
            } catch (e: Exception) {
                BackupIntegrityReport(
                    formatDetected = "Corrupted JSON",
                    isValid = false,
                    totalKeys = 0,
                    qeOverrideCount = 0,
                    hasMetadata = false,
                    issues = listOf(BackupIntegrityIssue("ERROR", "syntax", e.message ?: "Malformed JSON syntax.")),
                    summaryText = "Invalid JSON: ${e.message}"
                )
            }
        }
        // Check iBackup-like line/block structure
        val lines = trimmed.lines().filter { it.isNotBlank() }
        val looksLikeIBackup = lines.any { it.contains(":") || it.contains("=") }
        if (looksLikeIBackup) {
            var validLines = 0
            lines.forEachIndexed { idx, line ->
                val l = line.trim()
                if (l.startsWith("#") || l.startsWith("[")) return@forEachIndexed
                if (l.contains("=") || l.contains(":")) validLines++
                else issues += BackupIntegrityIssue("WARNING", "line ${idx + 1}", "Line lacks key/value separator: ${l.take(40)}")
            }
            return BackupIntegrityReport(
                formatDetected = "iBackup / Text Config",
                isValid = validLines > 0 && issues.none { it.severity == "ERROR" },
                totalKeys = validLines,
                qeOverrideCount = validLines,
                hasMetadata = lines.any { it.startsWith("#") },
                issues = issues,
                summaryText = "Parsed $validLines key-value line(s) in iBackup text format."
            )
        }
        return BackupIntegrityReport(
            formatDetected = "Unrecognized",
            isValid = false,
            totalKeys = 0,
            qeOverrideCount = 0,
            hasMetadata = false,
            issues = listOf(BackupIntegrityIssue("ERROR", "format", "Not a recognized JSON, iBackup, HushGram, or InstaAir backup.")),
            summaryText = "Unsupported or corrupted backup format."
        )
    }

    // ---- Backup Metadata Editor ----
    fun readBackupMetadata(rawJson: String): Result<BackupMetadataFields> = runCatching {
        val root = JSONObject(rawJson.trim())
        val meta = root.optJSONObject("_metadata") ?: root.optJSONObject("metadata") ?: JSONObject()
        BackupMetadataFields(
            name = meta.optString("name", root.optString("backup_name", "")),
            author = meta.optString("author", root.optString("author", "")),
            version = meta.optString("version", root.optString("app_version", "")),
            description = meta.optString("description", root.optString("description", "")),
            extraKeyCount = root.length(),
            hasQeOverrides = root.has("_qe_overrides_")
        )
    }

    fun applyBackupMetadata(rawJson: String, fields: BackupMetadataFields): Result<String> = runCatching {
        val root = JSONObject(rawJson.trim())
        val metaKey = if (root.has("metadata") && !root.has("_metadata")) "metadata" else "_metadata"
        val meta = root.optJSONObject(metaKey) ?: JSONObject()
        if (fields.name.isNotBlank()) meta.put("name", fields.name.trim()) else meta.remove("name")
        if (fields.author.isNotBlank()) meta.put("author", fields.author.trim()) else meta.remove("author")
        if (fields.version.isNotBlank()) meta.put("version", fields.version.trim()) else meta.remove("version")
        if (fields.description.isNotBlank()) meta.put("description", fields.description.trim()) else meta.remove("description")
        meta.put("updated_at_ms", System.currentTimeMillis())
        root.put(metaKey, meta)
        root.toString(2)
    }

    // ---- Binary File Inspector ----
    fun formatHexPage(bytes: ByteArray, baseOffset: Long = 0L, bytesPerLine: Int = 8, showBinary: Boolean = false): HexPage {
        val lines = ArrayList<String>()
        var i = 0
        while (i < bytes.size) {
            val sliceEnd = minOf(i + bytesPerLine, bytes.size)
            val offsetStr = String.format(Locale.US, "%08X", baseOffset + i)
            val encoded = (i until sliceEnd).joinToString(" ") { idx ->
                val b = bytes[idx].toInt() and 0xFF
                if (showBinary) Integer.toBinaryString(b).padStart(8, '0')
                else String.format(Locale.US, "%02X", b)
            }
            val ascii = (i until sliceEnd).joinToString("") { idx ->
                val c = bytes[idx].toInt() and 0xFF
                if (c in 32..126) c.toChar().toString() else "."
            }
            lines += "$offsetStr  $encoded  |$ascii|"
            i += bytesPerLine
        }
        return HexPage(
            totalBytes = baseOffset + bytes.size,
            offset = baseOffset,
            pageBytes = bytes,
            lines = lines
        )
    }

    fun findBytesInArray(data: ByteArray, query: String): List<Int> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        val needle = if (q.matches(Regex("^[0-9a-fA-F\\s]+$")) && q.replace(" ", "").length % 2 == 0) {
            val clean = q.replace(" ", "")
            ByteArray(clean.length / 2) { idx -> clean.substring(idx * 2, idx * 2 + 2).toInt(16).toByte() }
        } else {
            q.toByteArray(Charsets.UTF_8)
        }
        if (needle.isEmpty() || needle.size > data.size) return emptyList()
        val matches = ArrayList<Int>()
        for (i in 0..data.size - needle.size) {
            var ok = true
            for (j in needle.indices) {
                if (data[i + j] != needle[j]) { ok = false; break }
            }
            if (ok) {
                matches += i
                if (matches.size >= 50) break
            }
        }
        return matches
    }

    // ---- Duplicate File Finder ----
    fun findDuplicatesInAppDirs(context: Context): List<DuplicateGroup> {
        val targets = listOf(
            context.filesDir to "App Files",
            context.cacheDir to "Cache"
        )
        val candidates = ArrayList<File>()
        targets.forEach { (dir, _) ->
            dir.walkTopDown()
                .maxDepth(4)
                .filter { it.isFile && it.length() > 0L && it.length() < 100L * 1024L * 1024L }
                .forEach { candidates += it }
        }
        // Group by size first for speed
        val bySize = candidates.groupBy { it.length() }.filter { it.value.size > 1 }
        val byHash = HashMap<String, MutableList<DuplicateFileItem>>()
        bySize.values.flatten().forEach { file ->
            val sha = sha256File(file) ?: return@forEach
            val label = if (file.absolutePath.startsWith(context.cacheDir.absolutePath)) "Cache" else "App Files"
            byHash.getOrPut(sha) { mutableListOf() }.add(
                DuplicateFileItem(
                    path = file.absolutePath,
                    name = file.name,
                    sizeBytes = file.length(),
                    sourceLabel = label,
                    canDeleteDirectly = true
                )
            )
        }
        return byHash.entries
            .filter { it.value.size > 1 }
            .map { (sha, items) -> DuplicateGroup(sha, items.first().sizeBytes, items) }
            .sortedByDescending { it.sizeBytes * it.files.size }
    }

    fun sha256File(file: File): String? = runCatching {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        md.digest().joinToString("") { "%02x".format(it) }
    }.getOrNull()

    fun sha256Uri(context: Context, uri: Uri): String? = runCatching {
        val md = MessageDigest.getInstance("SHA-256")
        context.contentResolver.openInputStream(uri)?.use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        } ?: return null
        md.digest().joinToString("") { "%02x".format(it) }
    }.getOrNull()

    fun filterSubFlagsByQuery(flags: List<UniversalFlag>, query: String, limit: Int = 80): List<SubFlag> {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) return emptyList()
        val exact = ArrayList<SubFlag>()
        val partial = ArrayList<SubFlag>()
        for (f in flags) {
            for (sf in f.subFlags) {
                if (sf.code == q || sf.name.equals(q, ignoreCase = true)) {
                    exact += sf
                } else if (partial.size < limit && (sf.code.contains(q) || sf.name.lowercase(Locale.ROOT).contains(q))) {
                    partial += sf
                }
            }
            if (exact.size >= limit) break
        }
        return (exact + partial).take(limit)
    }
}
