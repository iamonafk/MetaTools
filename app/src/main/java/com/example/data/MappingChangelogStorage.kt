package com.example.data

import android.content.Context
import com.example.model.CategoryOrderMode
import com.example.model.ChangelogExportType
import com.example.model.ChangelogSortMode
import com.example.model.ChangelogSummaryCounts
import com.example.model.ChangelogTemplateConfig
import com.example.model.CompareScopeMode
import com.example.model.ComparisonFilterConfig
import com.example.model.ExportCenterHistoryRecord
import com.example.model.SavedChangelogRecord
import com.example.model.SavedChangelogRevision
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Local storage for Smart Changelog Templates, Saved Changelogs (with revision history),
 * and Comparison Filter Presets.
 */
object MappingChangelogStorage {

    private const val DIR_NAME = "mapping_changelog"
    private const val TEMPLATES_FILE = "templates.json"
    private const val CHANGELOGS_FILE = "saved_changelogs.json"
    private const val EXPORT_CENTER_HISTORY_FILE = "export_center_history.json"
    private const val FILTERS_FILE = "filter_presets.json"
    private const val PREFS_NAME = "metatools_changelog_prefs"
    private const val KEY_ACTIVE_TEMPLATE_ID = "active_template_id"
    private const val KEY_LAST_APP_NAME = "last_changelog_app_name"
    private const val KEY_RECENT_VERSIONS = "recent_changelog_versions"

    private fun dir(context: Context): File = File(context.filesDir, DIR_NAME).apply { mkdirs() }

    private fun atomicWrite(file: File, content: String) {
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(content, Charsets.UTF_8)
        if (!tmp.renameTo(file)) {
            tmp.copyTo(file, overwrite = true)
            tmp.delete()
        }
    }

    fun loadActiveTemplateId(context: Context): String {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ACTIVE_TEMPLATE_ID, "tpl_default") ?: "tpl_default"
    }

    fun saveActiveTemplateId(context: Context, id: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_ACTIVE_TEMPLATE_ID, id).apply()
    }

    fun loadLastApplicationName(context: Context): String {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LAST_APP_NAME, "Instagram") ?: "Instagram"
    }

    fun saveLastApplicationName(context: Context, name: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_LAST_APP_NAME, name.ifBlank { "Instagram" }).apply()
    }

    fun loadRecentVersions(context: Context): List<String> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_RECENT_VERSIONS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optString(it).trim().takeIf { v -> v.isNotEmpty() } }
        }.getOrDefault(emptyList())
    }

    fun recordRecentVersion(context: Context, version: String): List<String> {
        val clean = version.trim()
        val existing = loadRecentVersions(context)
        if (clean.isEmpty()) return existing
        val updated = (listOf(clean) + existing.filterNot { it == clean }).take(10)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_RECENT_VERSIONS, JSONArray(updated).toString()).apply()
        return updated
    }

    fun loadTemplates(context: Context): List<ChangelogTemplateConfig> {
        val builtIn = MappingChangelogEngine.builtInTemplates()
        val file = File(dir(context), TEMPLATES_FILE)
        if (!file.exists()) return builtIn
        val custom = runCatching {
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                ChangelogTemplateConfig(
                    id = o.optString("id"),
                    name = o.optString("name"),
                    isBuiltIn = o.optBoolean("isBuiltIn", false),
                    showApplication = o.optBoolean("showApplication", true),
                    showVersion = o.optBoolean("showVersion", true),
                    showWhatsNew = o.optBoolean("showWhatsNew", true),
                    showUpdatedFlags = o.optBoolean("showUpdatedFlags", true),
                    showRemoved = o.optBoolean("showRemoved", true),
                    showSummary = o.optBoolean("showSummary", true),
                    showExtendedSummary = o.optBoolean("showExtendedSummary", true),
                    includeStableIds = o.optBoolean("includeStableIds", true),
                    includeSubFlagCodesInUpdated = o.optBoolean("includeSubFlagCodesInUpdated", false),
                    includeUniversalCodeChangesInUpdated = o.optBoolean("includeUniversalCodeChangesInUpdated", true),
                    hideEmptySections = o.optBoolean("hideEmptySections", false),
                    hideEmptyCategories = o.optBoolean("hideEmptyCategories", true),
                    compactFormat = o.optBoolean("compactFormat", false),
                    sortMode = runCatching { ChangelogSortMode.valueOf(o.optString("sortMode")) }.getOrDefault(ChangelogSortMode.ALPHABETICAL),
                    categoryOrderMode = runCatching { CategoryOrderMode.valueOf(o.optString("categoryOrderMode")) }.getOrDefault(CategoryOrderMode.METACONFIG_ORDER),
                    customCategoryOrder = (0 until (o.optJSONArray("customCategoryOrder")?.length() ?: 0)).mapNotNull { idx ->
                        o.optJSONArray("customCategoryOrder")?.optString(idx)
                    },
                    applicationLabel = o.optString("applicationLabel", "Application"),
                    versionLabel = o.optString("versionLabel", "Version"),
                    whatsNewTitle = o.optString("whatsNewTitle", "What's New"),
                    updatedFlagsTitle = o.optString("updatedFlagsTitle", "Updated Flags"),
                    removedTitle = o.optString("removedTitle", "Removed"),
                    summaryTitle = o.optString("summaryTitle", "Summary"),
                    customSectionTitle = o.optString("customSectionTitle", ""),
                    customSectionBody = o.optString("customSectionBody", "")
                )
            }
        }.getOrDefault(emptyList())
        val customOnly = custom.filterNot { c -> builtIn.any { it.id == c.id } }
        return builtIn + customOnly
    }

    fun saveCustomTemplates(context: Context, allTemplates: List<ChangelogTemplateConfig>) {
        val custom = allTemplates.filterNot { it.isBuiltIn }
        val arr = JSONArray()
        custom.forEach { t ->
            arr.put(JSONObject().apply {
                put("id", t.id)
                put("name", t.name)
                put("isBuiltIn", false)
                put("showApplication", t.showApplication)
                put("showVersion", t.showVersion)
                put("showWhatsNew", t.showWhatsNew)
                put("showUpdatedFlags", t.showUpdatedFlags)
                put("showRemoved", t.showRemoved)
                put("showSummary", t.showSummary)
                put("showExtendedSummary", t.showExtendedSummary)
                put("includeStableIds", t.includeStableIds)
                put("includeSubFlagCodesInUpdated", t.includeSubFlagCodesInUpdated)
                put("includeUniversalCodeChangesInUpdated", t.includeUniversalCodeChangesInUpdated)
                put("hideEmptySections", t.hideEmptySections)
                put("hideEmptyCategories", t.hideEmptyCategories)
                put("compactFormat", t.compactFormat)
                put("sortMode", t.sortMode.name)
                put("categoryOrderMode", t.categoryOrderMode.name)
                put("customCategoryOrder", JSONArray(t.customCategoryOrder))
                put("applicationLabel", t.applicationLabel)
                put("versionLabel", t.versionLabel)
                put("whatsNewTitle", t.whatsNewTitle)
                put("updatedFlagsTitle", t.updatedFlagsTitle)
                put("removedTitle", t.removedTitle)
                put("summaryTitle", t.summaryTitle)
                put("customSectionTitle", t.customSectionTitle)
                put("customSectionBody", t.customSectionBody)
            })
        }
        atomicWrite(File(dir(context), TEMPLATES_FILE), arr.toString())
    }

    fun loadSavedChangelogs(context: Context): List<SavedChangelogRecord> {
        val file = File(dir(context), CHANGELOGS_FILE)
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val sumObj = o.optJSONObject("summary")
                val summary = if (sumObj != null) {
                    ChangelogSummaryCounts(
                        newFlagsCount = sumObj.optInt("newFlagsCount"),
                        newSubFlagsCount = sumObj.optInt("newSubFlagsCount"),
                        removedFlagsCount = sumObj.optInt("removedFlagsCount"),
                        removedSubFlagsCount = sumObj.optInt("removedSubFlagsCount"),
                        modifiedUniversalFlagsCount = sumObj.optInt("modifiedUniversalFlagsCount"),
                        modifiedSubFlagsCount = sumObj.optInt("modifiedSubFlagsCount"),
                        unchangedUniversalFlagsCount = sumObj.optInt("unchangedUniversalFlagsCount"),
                        unchangedSubFlagsCount = sumObj.optInt("unchangedSubFlagsCount")
                    )
                } else ChangelogSummaryCounts()
                val revArr = o.optJSONArray("revisions") ?: JSONArray()
                val revisions = (0 until revArr.length()).mapNotNull { rIdx ->
                    val ro = revArr.optJSONObject(rIdx) ?: return@mapNotNull null
                    SavedChangelogRevision(
                        revisionNumber = ro.optInt("revisionNumber"),
                        savedAt = ro.optLong("savedAt"),
                        application = ro.optString("application"),
                        version = ro.optString("version"),
                        txtContent = ro.optString("txtContent"),
                        note = ro.optString("note")
                    )
                }
                SavedChangelogRecord(
                    id = o.optString("id"),
                    title = o.optString("title"),
                    application = o.optString("application", "Instagram"),
                    version = o.optString("version", ""),
                    oldSourceName = o.optString("oldSourceName", ""),
                    newSourceName = o.optString("newSourceName", ""),
                    txtContent = o.optString("txtContent", ""),
                    jsonContent = o.optString("jsonContent", ""),
                    htmlContent = o.optString("htmlContent", ""),
                    templateId = o.optString("templateId", "tpl_default"),
                    summary = summary,
                    createdAt = o.optLong("createdAt"),
                    updatedAt = o.optLong("updatedAt"),
                    isFavorite = o.optBoolean("isFavorite", false),
                    isPinned = o.optBoolean("isPinned", false),
                    revisions = revisions
                )
            }.sortedWith(compareByDescending<SavedChangelogRecord> { it.isPinned }.thenByDescending { it.updatedAt })
        }.getOrDefault(emptyList())
    }

    fun saveSavedChangelogs(context: Context, list: List<SavedChangelogRecord>) {
        val arr = JSONArray()
        list.forEach { rec ->
            arr.put(JSONObject().apply {
                put("id", rec.id)
                put("title", rec.title)
                put("application", rec.application)
                put("version", rec.version)
                put("oldSourceName", rec.oldSourceName)
                put("newSourceName", rec.newSourceName)
                put("txtContent", rec.txtContent)
                put("jsonContent", rec.jsonContent)
                put("htmlContent", rec.htmlContent)
                put("templateId", rec.templateId)
                put("createdAt", rec.createdAt)
                put("updatedAt", rec.updatedAt)
                put("isFavorite", rec.isFavorite)
                put("isPinned", rec.isPinned)
                put("summary", JSONObject().apply {
                    put("newFlagsCount", rec.summary.newFlagsCount)
                    put("newSubFlagsCount", rec.summary.newSubFlagsCount)
                    put("removedFlagsCount", rec.summary.removedFlagsCount)
                    put("removedSubFlagsCount", rec.summary.removedSubFlagsCount)
                    put("modifiedUniversalFlagsCount", rec.summary.modifiedUniversalFlagsCount)
                    put("modifiedSubFlagsCount", rec.summary.modifiedSubFlagsCount)
                    put("unchangedUniversalFlagsCount", rec.summary.unchangedUniversalFlagsCount)
                    put("unchangedSubFlagsCount", rec.summary.unchangedSubFlagsCount)
                })
                put("revisions", JSONArray().apply {
                    rec.revisions.forEach { r ->
                        put(JSONObject().apply {
                            put("revisionNumber", r.revisionNumber)
                            put("savedAt", r.savedAt)
                            put("application", r.application)
                            put("version", r.version)
                            put("txtContent", r.txtContent)
                            put("note", r.note)
                        })
                    }
                })
            })
        }
        atomicWrite(File(dir(context), CHANGELOGS_FILE), arr.toString())
    }

    fun loadFilterPresets(context: Context): List<ComparisonFilterConfig> {
        val file = File(dir(context), FILTERS_FILE)
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                fun readSet(key: String): Set<String> {
                    val a = o.optJSONArray(key) ?: return emptySet()
                    return (0 until a.length()).mapNotNull { a.optString(it) }.toSet()
                }
                ComparisonFilterConfig(
                    id = o.optString("id"),
                    name = o.optString("name"),
                    scopeMode = runCatching { CompareScopeMode.valueOf(o.optString("scopeMode")) }.getOrDefault(CompareScopeMode.ALL_CHANGES),
                    includedCategories = readSet("includedCategories"),
                    excludedCategories = readSet("excludedCategories"),
                    excludedUniversalNames = readSet("excludedUniversalNames"),
                    excludedSubFlagNames = readSet("excludedSubFlagNames"),
                    compareCodesOnly = o.optBoolean("compareCodesOnly", false),
                    compareNamesOnly = o.optBoolean("compareNamesOnly", false),
                    hideUnchanged = o.optBoolean("hideUnchanged", false)
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveFilterPresets(context: Context, list: List<ComparisonFilterConfig>) {
        val arr = JSONArray()
        list.forEach { c ->
            arr.put(JSONObject().apply {
                put("id", c.id)
                put("name", c.name)
                put("scopeMode", c.scopeMode.name)
                put("includedCategories", JSONArray(c.includedCategories.toList()))
                put("excludedCategories", JSONArray(c.excludedCategories.toList()))
                put("excludedUniversalNames", JSONArray(c.excludedUniversalNames.toList()))
                put("excludedSubFlagNames", JSONArray(c.excludedSubFlagNames.toList()))
                put("compareCodesOnly", c.compareCodesOnly)
                put("compareNamesOnly", c.compareNamesOnly)
                put("hideUnchanged", c.hideUnchanged)
            })
        }
        atomicWrite(File(dir(context), FILTERS_FILE), arr.toString())
    }

    fun loadExportCenterHistory(context: Context): List<ExportCenterHistoryRecord> {
        val file = File(dir(context), EXPORT_CENTER_HISTORY_FILE)
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val type = runCatching {
                    ChangelogExportType.valueOf(o.optString("exportType"))
                }.getOrDefault(ChangelogExportType.NEW_UNIVERSAL_FLAGS)
                ExportCenterHistoryRecord(
                    id = o.optString("id"),
                    exportType = type,
                    title = o.optString("title"),
                    application = o.optString("application", "Instagram"),
                    version = o.optString("version", ""),
                    entryCount = o.optInt("entryCount", 0),
                    categoryCount = o.optInt("categoryCount", 0),
                    txtContent = o.optString("txtContent", ""),
                    jsonContent = o.optString("jsonContent", ""),
                    htmlContent = o.optString("htmlContent", ""),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            }.sortedByDescending { it.createdAt }
        }.getOrDefault(emptyList())
    }

    fun saveExportCenterHistory(context: Context, records: List<ExportCenterHistoryRecord>) {
        val arr = JSONArray()
        records.take(40).forEach { rec ->
            arr.put(JSONObject().apply {
                put("id", rec.id)
                put("exportType", rec.exportType.name)
                put("title", rec.title)
                put("application", rec.application)
                put("version", rec.version)
                put("entryCount", rec.entryCount)
                put("categoryCount", rec.categoryCount)
                put("txtContent", rec.txtContent)
                put("jsonContent", rec.jsonContent)
                put("htmlContent", rec.htmlContent)
                put("createdAt", rec.createdAt)
            })
        }
        atomicWrite(File(dir(context), EXPORT_CENTER_HISTORY_FILE), arr.toString())
    }
}
