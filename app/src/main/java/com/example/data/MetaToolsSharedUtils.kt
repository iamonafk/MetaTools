package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.squareup.moshi.JsonReader
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import okio.Buffer
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.Locale

data class RecentFileEntry(
    val toolId: String,
    val fileName: String,
    val uriString: String? = null,
    val summary: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

data class RecentOperationEntry(
    val toolId: String,
    val title: String,
    val detail: String,
    val success: Boolean = true,
    val timestamp: Long = System.currentTimeMillis()
)

class BatchControlSignal {
    val isPaused = MutableStateFlow(false)
    val isCancelled = MutableStateFlow(false)

    fun pause() {
        isPaused.value = true
    }

    fun resume() {
        isPaused.value = false
    }

    fun cancel() {
        isCancelled.value = true
        isPaused.value = false
    }

    fun reset() {
        isCancelled.value = false
        isPaused.value = false
    }

    suspend fun awaitIfPaused() {
        while (isPaused.value && !isCancelled.value) {
            delay(120L)
        }
    }
}

object MetaToolsSharedUtils {

    private const val PREFS_NAME = "metatools_shared_history"
    private const val KEY_RECENT_FILES = "recent_files_v1"
    private const val KEY_RECENT_OPS = "recent_ops_v1"

    fun sha256(text: String): String {
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            val hash = digest.digest(text.toByteArray(Charsets.UTF_8))
            hash.joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            text.hashCode().toString(16)
        }
    }

    fun shortChecksum(text: String): String {
        val full = sha256(text)
        return if (full.length >= 12) full.substring(0, 12) else full
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        return when {
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
            else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
        }
    }

    fun queryDisplayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
            } ?: uri.lastPathSegment
        } catch (_: Exception) {
            uri.lastPathSegment
        }
    }

    /**
     * Walks raw JSON using Moshi's streaming JsonReader to detect duplicate keys in any JSON object
     * (including root, backup, and nested objects), plus optional nested validation errors.
     */
    fun scanDuplicateJsonKeys(jsonString: String): List<String> {
        val duplicates = ArrayList<String>()
        try {
            val reader = JsonReader.of(Buffer().writeUtf8(jsonString))
            reader.isLenient = true
            scanObjectDuplicates(reader, "$", duplicates)
        } catch (_: Exception) {
            // Structural errors handled by main validator
        }
        return duplicates
    }

    private fun scanObjectDuplicates(reader: JsonReader, parentKey: String, duplicates: MutableList<String>) {
        if (duplicates.size >= 200) {
            reader.skipValue()
            return
        }
        when (reader.peek()) {
            JsonReader.Token.BEGIN_OBJECT -> {
                reader.beginObject()
                val seen = HashSet<String>(16)
                while (reader.hasNext()) {
                    val key = reader.nextName()
                    if (!seen.add(key) && duplicates.size < 200) {
                        duplicates.add("$parentKey.$key")
                    }
                    when (reader.peek()) {
                        JsonReader.Token.BEGIN_OBJECT -> scanObjectDuplicates(reader, key, duplicates)
                        JsonReader.Token.BEGIN_ARRAY -> {
                            reader.beginArray()
                            while (reader.hasNext()) {
                                val t = reader.peek()
                                if (t == JsonReader.Token.BEGIN_OBJECT || t == JsonReader.Token.BEGIN_ARRAY) {
                                    scanObjectDuplicates(reader, key, duplicates)
                                } else {
                                    reader.skipValue()
                                }
                            }
                            reader.endArray()
                        }
                        else -> reader.skipValue()
                    }
                }
                reader.endObject()
            }
            JsonReader.Token.BEGIN_ARRAY -> {
                reader.beginArray()
                while (reader.hasNext()) {
                    val t = reader.peek()
                    if (t == JsonReader.Token.BEGIN_OBJECT || t == JsonReader.Token.BEGIN_ARRAY) {
                        scanObjectDuplicates(reader, parentKey, duplicates)
                    } else {
                        reader.skipValue()
                    }
                }
                reader.endArray()
            }
            else -> reader.skipValue()
        }
    }

    data class JsonValidationReport(
        val isValid: Boolean,
        val line: Int? = null,
        val column: Int? = null,
        val reason: String = "",
        val topLevelKeys: Int = 0,
        val duplicateKeys: List<String> = emptyList()
    ) {
        fun formattedMessage(): String {
            return if (isValid) {
                "Valid JSON ($topLevelKeys top-level entries)"
            } else if (line != null && column != null) {
                "Invalid JSON at Line $line, Col $column: $reason"
            } else {
                "Invalid JSON: $reason"
            }
        }
    }

    /**
     * Validates strict JSON syntax with exact 1-based line and column error reporting, plus optional
     * duplicate-key scanning for objects. Safe on malformed, truncated, or multi-MB inputs.
     */
    fun validateJsonWithLocation(jsonString: String): JsonValidationReport {
        if (jsonString.isBlank()) {
            return JsonValidationReport(
                isValid = false,
                line = 1,
                column = 1,
                reason = "JSON content is empty."
            )
        }

        val scanner = JsonSyntaxScanner(jsonString)
        val syntaxError = scanner.validate()
        if (syntaxError != null) {
            return JsonValidationReport(
                isValid = false,
                line = syntaxError.line,
                column = syntaxError.column,
                reason = syntaxError.reason
            )
        }

        val duplicates = if (jsonString.length <= 2_000_000) {
            scanDuplicateJsonKeys(jsonString)
        } else {
            emptyList()
        }

        return JsonValidationReport(
            isValid = true,
            topLevelKeys = scanner.rootObjectKeyCount,
            duplicateKeys = duplicates
        )
    }

    private data class JsonSyntaxLocation(val line: Int, val column: Int, val reason: String)

    private class JsonSyntaxScanner(private val text: String) {
        private var pos = 0
        private var line = 1
        private var col = 1
        private val len = text.length
        var rootObjectKeyCount = 0
            private set

        fun validate(): JsonSyntaxLocation? {
            skipWhitespace()
            if (pos >= len) {
                return JsonSyntaxLocation(line, col, "JSON content is empty.")
            }
            val err = parseValue(depth = 0)
            if (err != null) return err
            skipWhitespace()
            if (pos < len) {
                return JsonSyntaxLocation(line, col, "Unexpected trailing character '${describeChar(text[pos])}' after root JSON value.")
            }
            return null
        }

        private fun parseValue(depth: Int): JsonSyntaxLocation? {
            if (depth > 128) {
                return JsonSyntaxLocation(line, col, "Maximum JSON nesting depth (>128) exceeded.")
            }
            skipWhitespace()
            if (pos >= len) {
                return JsonSyntaxLocation(line, col, "Unexpected end of JSON input while expecting a value.")
            }
            return when (val ch = text[pos]) {
                '{' -> parseObject(depth)
                '[' -> parseArray(depth)
                '"' -> parseString()
                't' -> parseLiteral("true")
                'f' -> parseLiteral("false")
                'n' -> parseLiteral("null")
                '-', in '0'..'9' -> parseNumber()
                else -> JsonSyntaxLocation(line, col, "Unexpected character '${describeChar(ch)}' while expecting a JSON value.")
            }
        }

        private fun parseObject(depth: Int): JsonSyntaxLocation? {
            advance() // '{'
            skipWhitespace()
            if (pos >= len) {
                return JsonSyntaxLocation(line, col, "Unclosed JSON object '{'; reached end of input.")
            }
            if (text[pos] == '}') {
                advance()
                return null
            }
            while (true) {
                skipWhitespace()
                if (pos >= len) {
                    return JsonSyntaxLocation(line, col, "Expected object key or '}' before end of input.")
                }
                if (text[pos] != '"') {
                    return JsonSyntaxLocation(line, col, "Expected quoted property key, found '${describeChar(text[pos])}'.")
                }
                val keyErr = parseString()
                if (keyErr != null) return keyErr
                if (depth == 0) rootObjectKeyCount++

                skipWhitespace()
                if (pos >= len) {
                    return JsonSyntaxLocation(line, col, "Expected ':' after object property key.")
                }
                if (text[pos] != ':') {
                    return JsonSyntaxLocation(line, col, "Expected ':' after object property key, found '${describeChar(text[pos])}'.")
                }
                advance() // ':'

                val valErr = parseValue(depth + 1)
                if (valErr != null) return valErr

                skipWhitespace()
                if (pos >= len) {
                    return JsonSyntaxLocation(line, col, "Expected ',' or '}' in JSON object before end of input.")
                }
                when (text[pos]) {
                    ',' -> {
                        val commaLine = line
                        val commaCol = col
                        advance()
                        skipWhitespace()
                        if (pos < len && text[pos] == '}') {
                            return JsonSyntaxLocation(commaLine, commaCol, "Trailing comma before '}' is not allowed in JSON.")
                        }
                    }
                    '}' -> {
                        advance()
                        return null
                    }
                    else -> {
                        return JsonSyntaxLocation(line, col, "Expected ',' or '}', found '${describeChar(text[pos])}'.")
                    }
                }
            }
        }

        private fun parseArray(depth: Int): JsonSyntaxLocation? {
            advance() // '['
            skipWhitespace()
            if (pos >= len) {
                return JsonSyntaxLocation(line, col, "Unclosed JSON array '['; reached end of input.")
            }
            if (text[pos] == ']') {
                advance()
                return null
            }
            while (true) {
                val valErr = parseValue(depth + 1)
                if (valErr != null) return valErr

                skipWhitespace()
                if (pos >= len) {
                    return JsonSyntaxLocation(line, col, "Expected ',' or ']' in JSON array before end of input.")
                }
                when (text[pos]) {
                    ',' -> {
                        val commaLine = line
                        val commaCol = col
                        advance()
                        skipWhitespace()
                        if (pos < len && text[pos] == ']') {
                            return JsonSyntaxLocation(commaLine, commaCol, "Trailing comma before ']' is not allowed in JSON.")
                        }
                    }
                    ']' -> {
                        advance()
                        return null
                    }
                    else -> {
                        return JsonSyntaxLocation(line, col, "Expected ',' or ']', found '${describeChar(text[pos])}'.")
                    }
                }
            }
        }

        private fun parseString(): JsonSyntaxLocation? {
            val startLine = line
            val startCol = col
            advance() // opening '"'
            while (pos < len) {
                val ch = text[pos]
                when {
                    ch == '"' -> {
                        advance()
                        return null
                    }
                    ch == '\\' -> {
                        advance()
                        if (pos >= len) {
                            return JsonSyntaxLocation(line, col, "Unterminated escape sequence in string.")
                        }
                        when (val esc = text[pos]) {
                            '"', '\\', '/', 'b', 'f', 'n', 'r', 't' -> advance()
                            'u' -> {
                                advance()
                                repeat(4) {
                                    if (pos >= len || !isHexDigit(text[pos])) {
                                        return JsonSyntaxLocation(line, col, "Invalid \\uXXXX unicode escape sequence.")
                                    }
                                    advance()
                                }
                            }
                            else -> {
                                return JsonSyntaxLocation(line, col, "Invalid escape '\\$esc' in JSON string.")
                            }
                        }
                    }
                    ch.code < 0x20 -> {
                        return JsonSyntaxLocation(line, col, "Unescaped control character in JSON string.")
                    }
                    else -> advance()
                }
            }
            return JsonSyntaxLocation(startLine, startCol, "Unterminated string literal.")
        }

        private fun parseNumber(): JsonSyntaxLocation? {
            val startLine = line
            val startCol = col
            if (text[pos] == '-') {
                advance()
                if (pos >= len || text[pos] !in '0'..'9') {
                    return JsonSyntaxLocation(startLine, startCol, "Invalid number after '-'.")
                }
            }
            if (text[pos] == '0') {
                advance()
                if (pos < len && text[pos] in '0'..'9') {
                    return JsonSyntaxLocation(line, col, "Leading zeros are not allowed in JSON numbers.")
                }
            } else {
                while (pos < len && text[pos] in '0'..'9') advance()
            }
            if (pos < len && text[pos] == '.') {
                advance()
                if (pos >= len || text[pos] !in '0'..'9') {
                    return JsonSyntaxLocation(line, col, "Expected digit after decimal point in number.")
                }
                while (pos < len && text[pos] in '0'..'9') advance()
            }
            if (pos < len && (text[pos] == 'e' || text[pos] == 'E')) {
                advance()
                if (pos < len && (text[pos] == '+' || text[pos] == '-')) advance()
                if (pos >= len || text[pos] !in '0'..'9') {
                    return JsonSyntaxLocation(line, col, "Expected exponent digit in number.")
                }
                while (pos < len && text[pos] in '0'..'9') advance()
            }
            return null
        }

        private fun parseLiteral(expected: String): JsonSyntaxLocation? {
            val startLine = line
            val startCol = col
            for (i in expected.indices) {
                if (pos >= len || text[pos] != expected[i]) {
                    return JsonSyntaxLocation(startLine, startCol, "Invalid JSON literal while expecting '$expected'.")
                }
                advance()
            }
            return null
        }

        private fun skipWhitespace() {
            while (pos < len) {
                when (text[pos]) {
                    ' ', '\t', '\r', '\n', '\uFEFF' -> advance()
                    else -> return
                }
            }
        }

        private fun advance() {
            if (text[pos] == '\n') {
                line++
                col = 1
            } else {
                col++
            }
            pos++
        }

        private fun isHexDigit(ch: Char): Boolean =
            ch in '0'..'9' || ch in 'a'..'f' || ch in 'A'..'F'

        private fun describeChar(ch: Char): String = when (ch) {
            '\n' -> "\\n"
            '\r' -> "\\r"
            '\t' -> "\\t"
            else -> ch.toString()
        }
    }

    /**
     * Validates nested JSON structure safely and returns a list of path-scoped issues.
     */
    fun validateJsonStructure(jsonString: String): List<String> {
        val locationReport = validateJsonWithLocation(jsonString)
        if (!locationReport.isValid) {
            return listOf(locationReport.formattedMessage())
        }
        val issues = ArrayList<String>()
        val trimmed = jsonString.trim()
        fun walk(reader: JsonReader, depth: Int) {
            if (depth > 64) {
                if (issues.size < 200) issues.add("Excessive JSON nesting depth (> 64 levels).")
                reader.skipValue()
                return
            }
            when (reader.peek()) {
                JsonReader.Token.BEGIN_OBJECT -> {
                    reader.beginObject()
                    val seen = HashSet<String>(16)
                    while (reader.hasNext()) {
                        val name = reader.nextName()
                        if (!seen.add(name) && issues.size < 200) {
                            issues.add("Duplicate key '$name' at depth $depth")
                        }
                        walk(reader, depth + 1)
                    }
                    reader.endObject()
                }
                JsonReader.Token.BEGIN_ARRAY -> {
                    reader.beginArray()
                    while (reader.hasNext()) {
                        walk(reader, depth + 1)
                    }
                    reader.endArray()
                }
                else -> reader.skipValue()
            }
        }
        return try {
            val reader = JsonReader.of(Buffer().writeUtf8(trimmed))
            walk(reader, 0)
            if (reader.peek() != JsonReader.Token.END_DOCUMENT) {
                issues.add("Unexpected trailing content after root JSON element.")
            }
            issues
        } catch (e: Exception) {
            listOf("JSON syntax error: ${e.message ?: "Malformed JSON"}")
        }
    }

    fun recordRecentFile(context: Context, entry: RecentFileEntry) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val list = getRecentFiles(context).toMutableList()
        list.removeAll { it.toolId == entry.toolId && it.fileName == entry.fileName }
        list.add(0, entry)
        val trimmed = list.take(25)
        val arr = JSONArray()
        trimmed.forEach { item ->
            arr.put(JSONObject().apply {
                put("toolId", item.toolId)
                put("fileName", item.fileName)
                put("uriString", item.uriString ?: "")
                put("summary", item.summary)
                put("timestamp", item.timestamp)
            })
        }
        prefs.edit().putString(KEY_RECENT_FILES, arr.toString()).apply()
    }

    fun getRecentFiles(context: Context, toolId: String? = null): List<RecentFileEntry> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_RECENT_FILES, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = ArrayList<RecentFileEntry>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val entry = RecentFileEntry(
                    toolId = o.optString("toolId"),
                    fileName = o.optString("fileName"),
                    uriString = o.optString("uriString").takeIf { it.isNotBlank() },
                    summary = o.optString("summary"),
                    timestamp = o.optLong("timestamp", 0L)
                )
                if (toolId == null || entry.toolId == toolId) {
                    list.add(entry)
                }
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun recordOperation(context: Context, entry: RecentOperationEntry) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val list = getRecentOperations(context).toMutableList()
        list.add(0, entry)
        val trimmed = list.take(30)
        val arr = JSONArray()
        trimmed.forEach { item ->
            arr.put(JSONObject().apply {
                put("toolId", item.toolId)
                put("title", item.title)
                put("detail", item.detail)
                put("success", item.success)
                put("timestamp", item.timestamp)
            })
        }
        prefs.edit().putString(KEY_RECENT_OPS, arr.toString()).apply()
    }

    fun getRecentOperations(context: Context, toolId: String? = null): List<RecentOperationEntry> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_RECENT_OPS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = ArrayList<RecentOperationEntry>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val entry = RecentOperationEntry(
                    toolId = o.optString("toolId"),
                    title = o.optString("title"),
                    detail = o.optString("detail"),
                    success = o.optBoolean("success", true),
                    timestamp = o.optLong("timestamp", 0L)
                )
                if (toolId == null || entry.toolId == toolId) {
                    list.add(entry)
                }
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }
}
