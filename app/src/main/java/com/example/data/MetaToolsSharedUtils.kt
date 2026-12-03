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

    /**
     * Validates nested JSON structure safely and returns a list of path-scoped issues.
     */
    fun validateJsonStructure(jsonString: String): List<String> {
        val issues = ArrayList<String>()
        val trimmed = jsonString.trim()
        if (trimmed.isEmpty()) {
            issues.add("JSON content is empty.")
            return issues
        }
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
