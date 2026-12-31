package com.example.data.jsonviewer

import android.content.Context
import com.example.model.JsonFormatProfile
import com.example.model.JsonViewerPrefs
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Atomic local JSON preferences store for JSON Viewer Pro (font size, wrap, line numbers,
 * recent files, favorite JSON paths, search history, saved patterns, and format profiles).
 */
class JsonViewerStore(context: Context) {

    private val file = File(context.filesDir, "json_viewer_pro_prefs.json")

    fun load(): JsonViewerPrefs = runCatching {
        if (!file.exists()) return JsonViewerPrefs()
        val o = JSONObject(file.readText(Charsets.UTF_8))
        val profilesArr = o.optJSONArray("formatProfiles")
        val profiles = if (profilesArr != null && profilesArr.length() > 0) {
            (0 until profilesArr.length()).map { i ->
                val p = profilesArr.getJSONObject(i)
                JsonFormatProfile(
                    id = p.optString("id"),
                    name = p.optString("name", "Profile"),
                    indentSpaces = p.optInt("indentSpaces", 2),
                    sortKeys = p.optBoolean("sortKeys", false)
                )
            }
        } else JsonViewerPrefs().formatProfiles

        JsonViewerPrefs(
            fontSizeSp = o.optInt("fontSizeSp", 12).coerceIn(10, 20),
            wordWrap = o.optBoolean("wordWrap", true),
            showLineNumbers = o.optBoolean("showLineNumbers", true),
            showIndentGuides = o.optBoolean("showIndentGuides", true),
            indentSpaces = o.optInt("indentSpaces", 2),
            recentFiles = jsonList(o.optJSONArray("recentFiles")),
            favoritePaths = jsonList(o.optJSONArray("favoritePaths")),
            searchHistory = jsonList(o.optJSONArray("searchHistory")),
            savedPatterns = jsonList(o.optJSONArray("savedPatterns")),
            formatProfiles = profiles
        )
    }.getOrDefault(JsonViewerPrefs())

    fun save(prefs: JsonViewerPrefs) {
        val o = JSONObject().apply {
            put("fontSizeSp", prefs.fontSizeSp)
            put("wordWrap", prefs.wordWrap)
            put("showLineNumbers", prefs.showLineNumbers)
            put("showIndentGuides", prefs.showIndentGuides)
            put("indentSpaces", prefs.indentSpaces)
            put("recentFiles", JSONArray(prefs.recentFiles.take(30)))
            put("favoritePaths", JSONArray(prefs.favoritePaths.take(50)))
            put("searchHistory", JSONArray(prefs.searchHistory.take(40)))
            put("savedPatterns", JSONArray(prefs.savedPatterns.take(40)))
            put("formatProfiles", JSONArray().apply {
                prefs.formatProfiles.forEach { p ->
                    put(JSONObject().apply {
                        put("id", p.id)
                        put("name", p.name)
                        put("indentSpaces", p.indentSpaces)
                        put("sortKeys", p.sortKeys)
                    })
                }
            })
        }
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(o.toString(), Charsets.UTF_8)
        if (!tmp.renameTo(file)) {
            file.writeText(o.toString(), Charsets.UTF_8)
            tmp.delete()
        }
    }

    private fun jsonList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
    }
}
