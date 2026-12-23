package com.example.data

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.model.CatalogFlagItem
import com.example.model.CatalogSubFlagDetail
import com.example.model.CategoryAnalyticsItem
import com.example.model.CategoryOrderMode
import com.example.model.ChangelogCompareResult
import com.example.model.ChangelogDiffLine
import com.example.model.ChangelogDocument
import com.example.model.ChangelogExportFormat
import com.example.model.ChangelogSectionType
import com.example.model.ChangelogSortMode
import com.example.model.ChangelogSubFlagDelta
import com.example.model.ChangelogSummaryCounts
import com.example.model.ChangelogTemplateConfig
import com.example.model.ChangelogUniversalEntry
import com.example.model.ChangelogUpdatedParentEntry
import com.example.model.CompareScopeMode
import com.example.model.ComparisonFilterConfig
import com.example.model.ComparisonReport
import com.example.model.FlagChangeStatus
import com.example.model.MappingAnalyticsSummaryMetrics
import com.example.model.NewFlagItem
import com.example.model.NewSubFlagItem
import com.example.model.RemovedFlagItem
import com.example.model.RemovedSubFlagItem
import com.example.model.SavedChangelogRecord
import com.example.model.UnchangedFlagItem
import com.example.model.UpdatedFlagCodeItem
import com.example.model.UpdatedSubFlagItem
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pure engine for Smart Changelog Generation, Multi-Format Exports (TXT/JSON/HTML),
 * Templates, Comparison Filtering, Analytics Computation, and Validation Reports.
 *
 * Strict Section Guarantees:
 * - Application (default "Instagram", editable)
 * - Version (user-entered; left blank if not provided — never invented)
 * - What's New: ONLY newly added Universal Flags grouped by MetaTools category
 * - Updated Flags: ONLY existing Universal Flags with added/removed/changed Sub-Flags or changed code;
 *   NEVER unchanged sub-flags, NEVER newly added or removed Universal Flags
 * - Removed: ONLY completely removed Universal Flags grouped by MetaTools category;
 *   NEVER individual removed sub-flags
 * - Summary: exact counts computed directly from ComparisonReport
 */
object MappingChangelogEngine {

    private val categoryOrderIndex: Map<String, Int> by lazy {
        MetaConfigParser.CATEGORY_NAMES.withIndex().associate { it.value to it.index }
    }

    fun builtInTemplates(): List<ChangelogTemplateConfig> = listOf(
        ChangelogTemplateConfig(
            id = "tpl_default",
            name = "Default",
            isBuiltIn = true,
            showApplication = true,
            showVersion = true,
            showWhatsNew = true,
            showUpdatedFlags = true,
            showRemoved = true,
            showSummary = true,
            showExtendedSummary = true,
            includeStableIds = true,
            includeSubFlagCodesInUpdated = false,
            includeUniversalCodeChangesInUpdated = true,
            hideEmptySections = false,
            hideEmptyCategories = true,
            compactFormat = false,
            sortMode = ChangelogSortMode.ALPHABETICAL,
            categoryOrderMode = CategoryOrderMode.METACONFIG_ORDER
        ),
        ChangelogTemplateConfig(
            id = "tpl_compact",
            name = "Compact",
            isBuiltIn = true,
            showApplication = true,
            showVersion = true,
            showWhatsNew = true,
            showUpdatedFlags = true,
            showRemoved = true,
            showSummary = true,
            showExtendedSummary = false,
            includeStableIds = false,
            includeSubFlagCodesInUpdated = false,
            includeUniversalCodeChangesInUpdated = false,
            hideEmptySections = true,
            hideEmptyCategories = true,
            compactFormat = true,
            sortMode = ChangelogSortMode.ALPHABETICAL,
            categoryOrderMode = CategoryOrderMode.CHANGE_VOLUME_DESC
        ),
        ChangelogTemplateConfig(
            id = "tpl_detailed",
            name = "Detailed",
            isBuiltIn = true,
            showApplication = true,
            showVersion = true,
            showWhatsNew = true,
            showUpdatedFlags = true,
            showRemoved = true,
            showSummary = true,
            showExtendedSummary = true,
            includeStableIds = true,
            includeSubFlagCodesInUpdated = true,
            includeUniversalCodeChangesInUpdated = true,
            hideEmptySections = false,
            hideEmptyCategories = true,
            compactFormat = false,
            sortMode = ChangelogSortMode.ALPHABETICAL,
            categoryOrderMode = CategoryOrderMode.ALPHABETICAL
        )
    )

    fun generateChangelog(
        report: ComparisonReport,
        application: String = "Instagram",
        version: String = "",
        template: ChangelogTemplateConfig = builtInTemplates().first()
    ): ChangelogDocument {
        val cleanApp = application.ifBlank { "Instagram" }.trim()
        val cleanVer = version.trim()

        // 1. What's New -> ONLY newly added Universal Flags (deduplicated by name)
        val newByCatRaw = LinkedHashMap<String, MutableList<ChangelogUniversalEntry>>()
        val seenNewNames = HashSet<String>(report.newFlags.size)
        for (item in report.newFlags) {
            val f = item.flag
            if (!seenNewNames.add(f.name)) continue
            val cat = f.category.ifBlank { MetaConfigParser.detectCategory(f.name) }
            newByCatRaw.getOrPut(cat) { ArrayList() }.add(
                ChangelogUniversalEntry(name = f.name, code = f.code, category = cat)
            )
        }
        val whatsNewByCategory = sortAndOrderUniversalMap(newByCatRaw, template)

        // 2. Updated Flags -> ONLY existing Universal Flags with status == UPDATED
        val updByCatRaw = LinkedHashMap<String, MutableList<ChangelogUpdatedParentEntry>>()
        for (item in report.catalogFlags) {
            if (item.status != FlagChangeStatus.UPDATED) continue
            val addedSubs = ArrayList<ChangelogSubFlagDelta>()
            val removedSubs = ArrayList<ChangelogSubFlagDelta>()
            val modifiedSubs = ArrayList<ChangelogSubFlagDelta>()
            for (sub in item.subFlags) {
                when (sub.status) {
                    FlagChangeStatus.NEW -> addedSubs.add(
                        ChangelogSubFlagDelta(
                            name = sub.name,
                            newCode = sub.newCode,
                            isAdded = true
                        )
                    )
                    FlagChangeStatus.REMOVED -> removedSubs.add(
                        ChangelogSubFlagDelta(
                            name = sub.name,
                            oldCode = sub.oldCode,
                            isRemoved = true
                        )
                    )
                    FlagChangeStatus.UPDATED -> modifiedSubs.add(
                        ChangelogSubFlagDelta(
                            name = sub.name,
                            oldCode = sub.oldCode,
                            newCode = sub.newCode,
                            isCodeChanged = true
                        )
                    )
                    FlagChangeStatus.UNCHANGED -> Unit // NEVER included
                }
            }
            val codeChanged = item.oldCode != null && item.newCode != null && item.oldCode != item.newCode
            if (addedSubs.isEmpty() && removedSubs.isEmpty() && modifiedSubs.isEmpty() && !codeChanged) {
                continue
            }
            val cat = item.category.ifBlank { MetaConfigParser.detectCategory(item.name) }
            updByCatRaw.getOrPut(cat) { ArrayList() }.add(
                ChangelogUpdatedParentEntry(
                    universalFlagName = item.name,
                    oldCode = item.oldCode,
                    newCode = item.newCode,
                    category = cat,
                    addedSubFlags = sortSubDeltas(addedSubs, template.sortMode),
                    removedSubFlags = sortSubDeltas(removedSubs, template.sortMode),
                    modifiedSubFlags = sortSubDeltas(modifiedSubs, template.sortMode)
                )
            )
        }
        val updatedFlagsByCategory = sortAndOrderUpdatedMap(updByCatRaw, template)

        // 3. Removed -> ONLY completely removed Universal Flags (NEVER individual removed sub-flags)
        val remByCatRaw = LinkedHashMap<String, MutableList<ChangelogUniversalEntry>>()
        val seenRemNames = HashSet<String>(report.removedFlags.size)
        for (item in report.removedFlags) {
            val f = item.flag
            if (!seenRemNames.add(f.name)) continue
            val cat = f.category.ifBlank { MetaConfigParser.detectCategory(f.name) }
            remByCatRaw.getOrPut(cat) { ArrayList() }.add(
                ChangelogUniversalEntry(name = f.name, code = f.code, category = cat)
            )
        }
        val removedByCategory = sortAndOrderUniversalMap(remByCatRaw, template)

        // 4. Exact Summary Counts from ComparisonReport
        val modifiedParentsCount = report.catalogFlags.count { it.status == FlagChangeStatus.UPDATED }
        val newParentSubsCount = report.newFlags.sumOf { it.flag.subFlags.size }
        val unchangedSubFlagsCount = (report.summary.totalNewSubFlags - newParentSubsCount - report.newSubFlags.size - report.updatedSubFlags.size)
            .coerceAtLeast(0)

        val summary = ChangelogSummaryCounts(
            newFlagsCount = report.newFlags.size,
            newSubFlagsCount = report.newSubFlags.size,
            removedFlagsCount = report.removedFlags.size,
            removedSubFlagsCount = report.removedSubFlags.size,
            modifiedUniversalFlagsCount = modifiedParentsCount,
            modifiedSubFlagsCount = report.updatedSubFlags.size,
            unchangedUniversalFlagsCount = report.unchangedFlags.size,
            unchangedSubFlagsCount = unchangedSubFlagsCount
        )

        return ChangelogDocument(
            application = cleanApp,
            version = cleanVer,
            whatsNewByCategory = whatsNewByCategory,
            updatedFlagsByCategory = updatedFlagsByCategory,
            removedByCategory = removedByCategory,
            summary = summary,
            customSectionTitle = template.customSectionTitle,
            customSectionBody = template.customSectionBody,
            rawTextOverride = null,
            isManuallyEdited = false
        )
    }

    private fun sortAndOrderUniversalMap(
        source: Map<String, List<ChangelogUniversalEntry>>,
        template: ChangelogTemplateConfig
    ): LinkedHashMap<String, List<ChangelogUniversalEntry>> {
        val orderedCats = orderCategories(source.keys, template) { cat -> source[cat]?.size ?: 0 }
        val out = LinkedHashMap<String, List<ChangelogUniversalEntry>>(orderedCats.size)
        for (cat in orderedCats) {
            val entries = source[cat].orEmpty()
            if (entries.isEmpty() && template.hideEmptyCategories) continue
            val sorted = when (template.sortMode) {
                ChangelogSortMode.ALPHABETICAL -> entries.sortedBy { it.name.lowercase(Locale.ROOT) }
                ChangelogSortMode.STABLE_ID -> entries.sortedWith(compareBy({ it.code.toLongOrNull() ?: Long.MAX_VALUE }, { it.code }, { it.name }))
                ChangelogSortMode.ORIGINAL -> entries
            }
            out[cat] = sorted
        }
        return out
    }

    private fun sortAndOrderUpdatedMap(
        source: Map<String, List<ChangelogUpdatedParentEntry>>,
        template: ChangelogTemplateConfig
    ): LinkedHashMap<String, List<ChangelogUpdatedParentEntry>> {
        val orderedCats = orderCategories(source.keys, template) { cat ->
            source[cat]?.sumOf { it.addedSubFlags.size + it.removedSubFlags.size + it.modifiedSubFlags.size + 1 } ?: 0
        }
        val out = LinkedHashMap<String, List<ChangelogUpdatedParentEntry>>(orderedCats.size)
        for (cat in orderedCats) {
            val entries = source[cat].orEmpty()
            if (entries.isEmpty() && template.hideEmptyCategories) continue
            val sorted = when (template.sortMode) {
                ChangelogSortMode.ALPHABETICAL -> entries.sortedBy { it.universalFlagName.lowercase(Locale.ROOT) }
                ChangelogSortMode.STABLE_ID -> entries.sortedWith(
                    compareBy({ (it.newCode ?: it.oldCode)?.toLongOrNull() ?: Long.MAX_VALUE }, { it.newCode ?: it.oldCode ?: "" }, { it.universalFlagName })
                )
                ChangelogSortMode.ORIGINAL -> entries
            }
            out[cat] = sorted
        }
        return out
    }

    private fun sortSubDeltas(list: List<ChangelogSubFlagDelta>, mode: ChangelogSortMode): List<ChangelogSubFlagDelta> {
        return when (mode) {
            ChangelogSortMode.ALPHABETICAL -> list.sortedBy { it.name.lowercase(Locale.ROOT) }
            ChangelogSortMode.STABLE_ID -> list.sortedWith(
                compareBy({ (it.newCode ?: it.oldCode)?.toLongOrNull() ?: Long.MAX_VALUE }, { it.newCode ?: it.oldCode ?: "" }, { it.name })
            )
            ChangelogSortMode.ORIGINAL -> list
        }
    }

    private fun orderCategories(
        cats: Set<String>,
        template: ChangelogTemplateConfig,
        volumeProvider: (String) -> Int
    ): List<String> {
        val list = cats.toList()
        return when (template.categoryOrderMode) {
            CategoryOrderMode.METACONFIG_ORDER -> list.sortedWith(
                compareBy({ categoryOrderIndex[it] ?: Int.MAX_VALUE }, { it.lowercase(Locale.ROOT) })
            )
            CategoryOrderMode.ALPHABETICAL -> list.sortedBy { it.lowercase(Locale.ROOT) }
            CategoryOrderMode.CHANGE_VOLUME_DESC -> list.sortedWith(
                compareByDescending<String> { volumeProvider(it) }.thenBy { it.lowercase(Locale.ROOT) }
            )
            CategoryOrderMode.CUSTOM -> {
                val customIdx = template.customCategoryOrder.withIndex().associate { it.value to it.index }
                list.sortedWith(compareBy({ customIdx[it] ?: Int.MAX_VALUE }, { categoryOrderIndex[it] ?: Int.MAX_VALUE }, { it }))
            }
        }
    }

    fun formatAsTxt(
        doc: ChangelogDocument,
        template: ChangelogTemplateConfig = builtInTemplates().first(),
        respectManualRawOverride: Boolean = true
    ): String {
        if (respectManualRawOverride && doc.rawTextOverride != null) {
            return doc.rawTextOverride
        }
        val sb = StringBuilder(4096)
        val blankLine = if (template.compactFormat) "" else "\n"

        // 1. Application & Version header
        var hasHeader = false
        if (template.showApplication) {
            sb.append(template.applicationLabel).append(": ").append(doc.application).append('\n')
            hasHeader = true
        }
        if (template.showVersion && doc.version.isNotBlank()) {
            sb.append(template.versionLabel).append(": ").append(doc.version.trim()).append('\n')
            hasHeader = true
        }
        if (hasHeader) sb.append('\n')

        // 2. What's New
        if (template.showWhatsNew && (!template.hideEmptySections || doc.whatsNewByCategory.isNotEmpty())) {
            sb.append(template.whatsNewTitle).append('\n')
            if (!template.compactFormat) sb.append('\n')
            if (doc.whatsNewByCategory.isEmpty()) {
                sb.append("- None").append('\n')
            } else {
                doc.whatsNewByCategory.forEach { (cat, entries) ->
                    val catDisplay = doc.categoryDisplayOverrides[cat]?.takeIf { it.isNotBlank() } ?: cat
                    sb.append(catDisplay).append(":-\n")
                    entries.forEach { e ->
                        if (template.includeStableIds && e.code.isNotBlank()) {
                            sb.append("- ").append(e.name).append(" (").append(e.code).append(")\n")
                        } else {
                            sb.append("- ").append(e.name).append('\n')
                        }
                    }
                    sb.append(blankLine)
                }
            }
            if (template.compactFormat || doc.whatsNewByCategory.isEmpty()) sb.append('\n')
        }

        // 3. Updated Flags
        if (template.showUpdatedFlags && (!template.hideEmptySections || doc.updatedFlagsByCategory.isNotEmpty())) {
            sb.append(template.updatedFlagsTitle).append('\n')
            if (!template.compactFormat) sb.append('\n')
            if (doc.updatedFlagsByCategory.isEmpty()) {
                sb.append("- None").append('\n')
            } else {
                doc.updatedFlagsByCategory.forEach { (cat, parents) ->
                    val catDisplay = doc.categoryDisplayOverrides[cat]?.takeIf { it.isNotBlank() } ?: cat
                    sb.append(catDisplay).append(":-\n")
                    parents.forEach { p ->
                        val codeChanged = p.oldCode != null && p.newCode != null && p.oldCode != p.newCode
                        if (template.includeUniversalCodeChangesInUpdated && codeChanged) {
                            sb.append(p.universalFlagName).append(" (").append(p.oldCode).append(" -> ").append(p.newCode).append(")\n")
                        } else {
                            sb.append(p.universalFlagName).append('\n')
                        }
                        p.addedSubFlags.forEach { sub ->
                            if (template.includeSubFlagCodesInUpdated && !sub.newCode.isNullOrBlank()) {
                                sb.append("- + ").append(sub.name).append(" (").append(sub.newCode).append(")\n")
                            } else {
                                sb.append("- + ").append(sub.name).append('\n')
                            }
                        }
                        p.removedSubFlags.forEach { sub ->
                            if (template.includeSubFlagCodesInUpdated && !sub.oldCode.isNullOrBlank()) {
                                sb.append("- - ").append(sub.name).append(" (").append(sub.oldCode).append(")\n")
                            } else {
                                sb.append("- - ").append(sub.name).append('\n')
                            }
                        }
                        p.modifiedSubFlags.forEach { sub ->
                            sb.append("- ~ ").append(sub.name)
                            if (template.includeSubFlagCodesInUpdated || (!sub.oldCode.isNullOrBlank() && !sub.newCode.isNullOrBlank())) {
                                sb.append(" (").append(sub.oldCode ?: "").append(" -> ").append(sub.newCode ?: "").append(")")
                            }
                            sb.append('\n')
                        }
                    }
                    sb.append(blankLine)
                }
            }
            if (template.compactFormat || doc.updatedFlagsByCategory.isEmpty()) sb.append('\n')
        }

        // 4. Removed
        if (template.showRemoved && (!template.hideEmptySections || doc.removedByCategory.isNotEmpty())) {
            sb.append(template.removedTitle).append('\n')
            if (!template.compactFormat) sb.append('\n')
            if (doc.removedByCategory.isEmpty()) {
                sb.append("- None").append('\n')
            } else {
                doc.removedByCategory.forEach { (cat, entries) ->
                    val catDisplay = doc.categoryDisplayOverrides[cat]?.takeIf { it.isNotBlank() } ?: cat
                    sb.append(catDisplay).append(":-\n")
                    entries.forEach { e ->
                        if (template.includeStableIds && e.code.isNotBlank()) {
                            sb.append("- ").append(e.name).append(" (").append(e.code).append(")\n")
                        } else {
                            sb.append("- ").append(e.name).append('\n')
                        }
                    }
                    sb.append(blankLine)
                }
            }
            if (template.compactFormat || doc.removedByCategory.isEmpty()) sb.append('\n')
        }

        // Optional Custom Section before Summary if provided
        val customTitle = doc.customSectionTitle.ifBlank { template.customSectionTitle }.trim()
        val customBody = doc.customSectionBody.ifBlank { template.customSectionBody }.trim()
        if (customTitle.isNotBlank() && customBody.isNotBlank()) {
            sb.append(customTitle).append('\n')
            if (!template.compactFormat) sb.append('\n')
            sb.append(customBody).append("\n\n")
        }

        // 5. Summary
        if (template.showSummary) {
            sb.append(template.summaryTitle).append('\n')
            if (!template.compactFormat) sb.append('\n')
            val ov = doc.summaryLabelOverrides
            sb.append("- ${doc.summary.newFlagsCount} ${ov["new_flags"] ?: "New Flags"}\n")
            sb.append("- ${doc.summary.newSubFlagsCount} ${ov["new_sub_flags"] ?: "New Sub-Flags"}\n")
            sb.append("- ${doc.summary.removedFlagsCount} ${ov["removed_flags"] ?: "Removed Flags"}\n")
            sb.append("- ${doc.summary.removedSubFlagsCount} ${ov["removed_sub_flags"] ?: "Removed Sub-Flags"}\n")
            if (template.showExtendedSummary) {
                sb.append("- ${doc.summary.modifiedUniversalFlagsCount} ${ov["modified_universal_flags"] ?: "Modified Universal Flags"}\n")
                sb.append("- ${doc.summary.modifiedSubFlagsCount} ${ov["modified_sub_flags"] ?: "Modified Sub-Flags"}\n")
                sb.append("- ${doc.summary.unchangedUniversalFlagsCount} ${ov["unchanged_universal_flags"] ?: "Unchanged Universal Flags"}\n")
                sb.append("- ${doc.summary.unchangedSubFlagsCount} ${ov["unchanged_sub_flags"] ?: "Unchanged Sub-Flags"}\n")
            }
        }

        return sb.toString().trimEnd()
    }

    fun formatSectionAsTxt(
        doc: ChangelogDocument,
        section: ChangelogSectionType,
        template: ChangelogTemplateConfig = builtInTemplates().first()
    ): String {
        if (section == ChangelogSectionType.COMPLETE) {
            return formatAsTxt(doc, template, respectManualRawOverride = true)
        }
        val sb = StringBuilder()
        when (section) {
            ChangelogSectionType.HEADER -> {
                if (template.showApplication) sb.append(template.applicationLabel).append(": ").append(doc.application).append('\n')
                if (template.showVersion && doc.version.isNotBlank()) sb.append(template.versionLabel).append(": ").append(doc.version).append('\n')
            }
            ChangelogSectionType.WHATS_NEW -> {
                sb.append(template.whatsNewTitle).append("\n\n")
                if (doc.whatsNewByCategory.isEmpty()) sb.append("- None\n")
                doc.whatsNewByCategory.forEach { (cat, entries) ->
                    val catDisplay = doc.categoryDisplayOverrides[cat]?.takeIf { it.isNotBlank() } ?: cat
                    sb.append(catDisplay).append(":-\n")
                    entries.forEach { e ->
                        sb.append(if (template.includeStableIds && e.code.isNotBlank()) "- ${e.name} (${e.code})\n" else "- ${e.name}\n")
                    }
                    sb.append('\n')
                }
            }
            ChangelogSectionType.UPDATED_FLAGS -> {
                sb.append(template.updatedFlagsTitle).append("\n\n")
                if (doc.updatedFlagsByCategory.isEmpty()) sb.append("- None\n")
                doc.updatedFlagsByCategory.forEach { (cat, parents) ->
                    val catDisplay = doc.categoryDisplayOverrides[cat]?.takeIf { it.isNotBlank() } ?: cat
                    sb.append(catDisplay).append(":-\n")
                    parents.forEach { p ->
                        sb.append(p.universalFlagName).append('\n')
                        p.addedSubFlags.forEach { sb.append("- + ${it.name}\n") }
                        p.removedSubFlags.forEach { sb.append("- - ${it.name}\n") }
                        p.modifiedSubFlags.forEach { sb.append("- ~ ${it.name} (${it.oldCode ?: ""} -> ${it.newCode ?: ""})\n") }
                    }
                    sb.append('\n')
                }
            }
            ChangelogSectionType.REMOVED -> {
                sb.append(template.removedTitle).append("\n\n")
                if (doc.removedByCategory.isEmpty()) sb.append("- None\n")
                doc.removedByCategory.forEach { (cat, entries) ->
                    val catDisplay = doc.categoryDisplayOverrides[cat]?.takeIf { it.isNotBlank() } ?: cat
                    sb.append(catDisplay).append(":-\n")
                    entries.forEach { e ->
                        sb.append(if (template.includeStableIds && e.code.isNotBlank()) "- ${e.name} (${e.code})\n" else "- ${e.name}\n")
                    }
                    sb.append('\n')
                }
            }
            ChangelogSectionType.SUMMARY -> {
                sb.append(template.summaryTitle).append("\n\n")
                sb.append("- ${doc.summary.newFlagsCount} New Flags\n")
                sb.append("- ${doc.summary.newSubFlagsCount} New Sub-Flags\n")
                sb.append("- ${doc.summary.removedFlagsCount} Removed Flags\n")
                sb.append("- ${doc.summary.removedSubFlagsCount} Removed Sub-Flags\n")
                if (template.showExtendedSummary) {
                    sb.append("- ${doc.summary.modifiedUniversalFlagsCount} Modified Universal Flags\n")
                    sb.append("- ${doc.summary.modifiedSubFlagsCount} Modified Sub-Flags\n")
                    sb.append("- ${doc.summary.unchangedUniversalFlagsCount} Unchanged Universal Flags\n")
                    sb.append("- ${doc.summary.unchangedSubFlagsCount} Unchanged Sub-Flags\n")
                }
            }
            ChangelogSectionType.COMPLETE -> Unit
        }
        return sb.toString().trimEnd()
    }

    /**
     * Exact JSON export schema:
     * { "application", "version", "whats_new", "updated_flags", "removed", "summary" }
     */
    fun formatAsJson(
        doc: ChangelogDocument,
        template: ChangelogTemplateConfig = builtInTemplates().first()
    ): String {
        val root = JSONObject()
        root.put("application", doc.application)
        root.put("version", doc.version)

        val whatsNewObj = JSONObject()
        if (template.showWhatsNew) {
            doc.whatsNewByCategory.forEach { (cat, list) ->
                val catKey = doc.categoryDisplayOverrides[cat]?.takeIf { it.isNotBlank() } ?: cat
                val arr = JSONArray()
                list.forEach { e ->
                    arr.put(JSONObject().apply {
                        put("name", e.name)
                        if (template.includeStableIds) put("code", e.code)
                    })
                }
                whatsNewObj.put(catKey, arr)
            }
        }
        root.put("whats_new", whatsNewObj)

        val updatedObj = JSONObject()
        if (template.showUpdatedFlags) {
            doc.updatedFlagsByCategory.forEach { (cat, parents) ->
                val catKey = doc.categoryDisplayOverrides[cat]?.takeIf { it.isNotBlank() } ?: cat
                val arr = JSONArray()
                parents.forEach { p ->
                    arr.put(JSONObject().apply {
                        put("universal_flag", p.universalFlagName)
                        if (template.includeUniversalCodeChangesInUpdated && p.oldCode != null && p.newCode != null && p.oldCode != p.newCode) {
                            put("old_code", p.oldCode)
                            put("new_code", p.newCode)
                        }
                        put("added_sub_flags", JSONArray().apply {
                            p.addedSubFlags.forEach { s ->
                                if (template.includeSubFlagCodesInUpdated && !s.newCode.isNullOrBlank()) {
                                    put(JSONObject().apply { put("name", s.name); put("code", s.newCode) })
                                } else {
                                    put(s.name)
                                }
                            }
                        })
                        put("removed_sub_flags", JSONArray().apply {
                            p.removedSubFlags.forEach { s ->
                                if (template.includeSubFlagCodesInUpdated && !s.oldCode.isNullOrBlank()) {
                                    put(JSONObject().apply { put("name", s.name); put("code", s.oldCode) })
                                } else {
                                    put(s.name)
                                }
                            }
                        })
                        if (p.modifiedSubFlags.isNotEmpty()) {
                            put("modified_sub_flags", JSONArray().apply {
                                p.modifiedSubFlags.forEach { s ->
                                    put(JSONObject().apply {
                                        put("name", s.name)
                                        put("old_code", s.oldCode ?: "")
                                        put("new_code", s.newCode ?: "")
                                    })
                                }
                            })
                        }
                    })
                }
                updatedObj.put(catKey, arr)
            }
        }
        root.put("updated_flags", updatedObj)

        val removedObj = JSONObject()
        if (template.showRemoved) {
            doc.removedByCategory.forEach { (cat, list) ->
                val catKey = doc.categoryDisplayOverrides[cat]?.takeIf { it.isNotBlank() } ?: cat
                val arr = JSONArray()
                list.forEach { e ->
                    arr.put(JSONObject().apply {
                        put("name", e.name)
                        if (template.includeStableIds) put("code", e.code)
                    })
                }
                removedObj.put(catKey, arr)
            }
        }
        root.put("removed", removedObj)

        val summaryObj = JSONObject().apply {
            put("new_flags", doc.summary.newFlagsCount)
            put("new_sub_flags", doc.summary.newSubFlagsCount)
            put("removed_flags", doc.summary.removedFlagsCount)
            put("removed_sub_flags", doc.summary.removedSubFlagsCount)
            put("modified_universal_flags", doc.summary.modifiedUniversalFlagsCount)
            put("modified_sub_flags", doc.summary.modifiedSubFlagsCount)
            put("unchanged_universal_flags", doc.summary.unchangedUniversalFlagsCount)
            put("unchanged_sub_flags", doc.summary.unchangedSubFlagsCount)
        }
        root.put("summary", summaryObj)

        val customTitle = doc.customSectionTitle.ifBlank { template.customSectionTitle }.trim()
        val customBody = doc.customSectionBody.ifBlank { template.customSectionBody }.trim()
        if (customTitle.isNotBlank() && customBody.isNotBlank()) {
            root.put("custom_section", JSONObject().apply {
                put("title", customTitle)
                put("body", customBody)
            })
        }
        if (doc.isManuallyEdited && doc.rawTextOverride != null) {
            root.put("edited_text_override", doc.rawTextOverride)
        }
        return root.toString(2)
    }

    fun formatAsHtml(
        doc: ChangelogDocument,
        template: ChangelogTemplateConfig = builtInTemplates().first()
    ): String {
        fun esc(s: String): String = s
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")

        val sb = StringBuilder(4096)
        sb.append(
            """
            <!DOCTYPE html>
            <html lang="en">
            <head>
            <meta charset="UTF-8"/>
            <meta name="viewport" content="width=device-width, initial-scale=1.0"/>
            <title>${esc(doc.application)}${if (doc.version.isNotBlank()) " ${esc(doc.version)}" else ""} Changelog</title>
            <style>
            body{background:#0b0e14;color:#e6edf3;font-family:-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif;margin:0;padding:20px;line-height:1.5}
            .wrap{max-width:860px;margin:0 auto}
            .header{background:#151b23;border:1px solid #2b3441;border-radius:12px;padding:16px 20px;margin-bottom:16px}
            .title{font-size:20px;font-weight:700;margin:0 0 4px 0;color:#ffffff}
            .meta{color:#9da7b3;font-size:14px}
            .section{background:#151b23;border:1px solid #2b3441;border-radius:12px;padding:16px 20px;margin-bottom:16px}
            .section h2{margin:0 0 12px 0;font-size:17px;border-bottom:1px solid #2b3441;padding-bottom:8px;color:#58a6ff}
            .cat{font-weight:700;margin:12px 0 6px 0;color:#d2a8ff;font-size:14px}
            ul{margin:4px 0 10px 18px;padding:0}
            li{margin:3px 0;font-family:ui-monospace,SFMono-Regular,Menlo,monospace;font-size:13px}
            .add{color:#3fb950}
            .rem{color:#f85149}
            .mod{color:#d29922}
            .parent{font-weight:700;color:#f0f6fc;margin-top:8px;font-family:ui-monospace,SFMono-Regular,Menlo,monospace;font-size:13px}
            .summary-grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(160px,1fr));gap:10px}
            .stat{background:#0d1117;border:1px solid #2b3441;border-radius:8px;padding:10px}
            .stat b{display:block;font-size:18px;color:#58a6ff}
            </style>
            </head>
            <body><div class="wrap">
            """.trimIndent()
        ).append('\n')

        sb.append("<div class=\"header\">")
        if (template.showApplication) {
            sb.append("<div class=\"title\">").append(esc(doc.application)).append(" Changelog</div>")
        }
        if (template.showVersion && doc.version.isNotBlank()) {
            sb.append("<div class=\"meta\">").append(esc(template.versionLabel)).append(": ").append(esc(doc.version)).append("</div>")
        }
        sb.append("</div>\n")

        if (template.showWhatsNew && (!template.hideEmptySections || doc.whatsNewByCategory.isNotEmpty())) {
            sb.append("<div class=\"section\"><h2>").append(esc(template.whatsNewTitle)).append("</h2>")
            if (doc.whatsNewByCategory.isEmpty()) {
                sb.append("<div class=\"meta\">None</div>")
            } else {
                doc.whatsNewByCategory.forEach { (cat, list) ->
                    val catDisplay = doc.categoryDisplayOverrides[cat]?.takeIf { it.isNotBlank() } ?: cat
                    sb.append("<div class=\"cat\">").append(esc(catDisplay)).append(":-</div><ul>")
                    list.forEach { e ->
                        val label = if (template.includeStableIds && e.code.isNotBlank()) "${e.name} (${e.code})" else e.name
                        sb.append("<li class=\"add\">").append(esc(label)).append("</li>")
                    }
                    sb.append("</ul>")
                }
            }
            sb.append("</div>\n")
        }

        if (template.showUpdatedFlags && (!template.hideEmptySections || doc.updatedFlagsByCategory.isNotEmpty())) {
            sb.append("<div class=\"section\"><h2>").append(esc(template.updatedFlagsTitle)).append("</h2>")
            if (doc.updatedFlagsByCategory.isEmpty()) {
                sb.append("<div class=\"meta\">None</div>")
            } else {
                doc.updatedFlagsByCategory.forEach { (cat, parents) ->
                    val catDisplay = doc.categoryDisplayOverrides[cat]?.takeIf { it.isNotBlank() } ?: cat
                    sb.append("<div class=\"cat\">").append(esc(catDisplay)).append(":-</div>")
                    parents.forEach { p ->
                        val pLabel = if (template.includeUniversalCodeChangesInUpdated && p.oldCode != null && p.newCode != null && p.oldCode != p.newCode) {
                            "${p.universalFlagName} (${p.oldCode} -> ${p.newCode})"
                        } else p.universalFlagName
                        sb.append("<div class=\"parent\">").append(esc(pLabel)).append("</div><ul>")
                        p.addedSubFlags.forEach { s ->
                            sb.append("<li class=\"add\">+ ").append(esc(s.name)).append("</li>")
                        }
                        p.removedSubFlags.forEach { s ->
                            sb.append("<li class=\"rem\">- ").append(esc(s.name)).append("</li>")
                        }
                        p.modifiedSubFlags.forEach { s ->
                            sb.append("<li class=\"mod\">~ ").append(esc("${s.name} (${s.oldCode ?: ""} -> ${s.newCode ?: ""})")).append("</li>")
                        }
                        sb.append("</ul>")
                    }
                }
            }
            sb.append("</div>\n")
        }

        if (template.showRemoved && (!template.hideEmptySections || doc.removedByCategory.isNotEmpty())) {
            sb.append("<div class=\"section\"><h2>").append(esc(template.removedTitle)).append("</h2>")
            if (doc.removedByCategory.isEmpty()) {
                sb.append("<div class=\"meta\">None</div>")
            } else {
                doc.removedByCategory.forEach { (cat, list) ->
                    val catDisplay = doc.categoryDisplayOverrides[cat]?.takeIf { it.isNotBlank() } ?: cat
                    sb.append("<div class=\"cat\">").append(esc(catDisplay)).append(":-</div><ul>")
                    list.forEach { e ->
                        val label = if (template.includeStableIds && e.code.isNotBlank()) "${e.name} (${e.code})" else e.name
                        sb.append("<li class=\"rem\">").append(esc(label)).append("</li>")
                    }
                    sb.append("</ul>")
                }
            }
            sb.append("</div>\n")
        }

        val customTitle = doc.customSectionTitle.ifBlank { template.customSectionTitle }.trim()
        val customBody = doc.customSectionBody.ifBlank { template.customSectionBody }.trim()
        if (customTitle.isNotBlank() && customBody.isNotBlank()) {
            sb.append("<div class=\"section\"><h2>").append(esc(customTitle)).append("</h2><pre style=\"white-space:pre-wrap\">")
                .append(esc(customBody)).append("</pre></div>\n")
        }

        if (template.showSummary) {
            sb.append("<div class=\"section\"><h2>").append(esc(template.summaryTitle)).append("</h2><div class=\"summary-grid\">")
            sb.append("<div class=\"stat\"><b class=\"add\">${doc.summary.newFlagsCount}</b>New Flags</div>")
            sb.append("<div class=\"stat\"><b class=\"add\">${doc.summary.newSubFlagsCount}</b>New Sub-Flags</div>")
            sb.append("<div class=\"stat\"><b class=\"rem\">${doc.summary.removedFlagsCount}</b>Removed Flags</div>")
            sb.append("<div class=\"stat\"><b class=\"rem\">${doc.summary.removedSubFlagsCount}</b>Removed Sub-Flags</div>")
            if (template.showExtendedSummary) {
                sb.append("<div class=\"stat\"><b class=\"mod\">${doc.summary.modifiedUniversalFlagsCount}</b>Modified Universal</div>")
                sb.append("<div class=\"stat\"><b class=\"mod\">${doc.summary.modifiedSubFlagsCount}</b>Modified Sub-Flags</div>")
                sb.append("<div class=\"stat\"><b>${doc.summary.unchangedUniversalFlagsCount}</b>Unchanged Universal</div>")
                sb.append("<div class=\"stat\"><b>${doc.summary.unchangedSubFlagsCount}</b>Unchanged Sub-Flags</div>")
            }
            sb.append("</div></div>\n")
        }

        sb.append("</div></body></html>")
        return sb.toString()
    }

    fun suggestedFileName(application: String, version: String, extension: String): String {
        val appSlug = application.trim().ifBlank { "Instagram" }
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
        val verSlug = version.trim()
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
        return if (verSlug.isNotBlank()) {
            "${appSlug}_${verSlug}_changelog.$extension"
        } else {
            "${appSlug}_changelog.$extension"
        }
    }

    fun writeShareTempFile(context: Context, fileName: String, content: String): Uri {
        val dir = File(context.cacheDir, "shared_exports").apply { mkdirs() }
        val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val outFile = File(dir, safeName)
        outFile.writeText(content, Charsets.UTF_8)
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    }

    fun compareSavedChangelogs(left: SavedChangelogRecord, right: SavedChangelogRecord): ChangelogCompareResult {
        val leftLines = left.txtContent.lines()
        val rightLines = right.txtContent.lines()
        val leftSet = leftLines.toSet()
        val rightSet = rightLines.toSet()

        val diffLines = ArrayList<ChangelogDiffLine>(leftLines.size + rightLines.size)
        var added = 0
        var removed = 0
        var same = 0

        for (line in leftLines) {
            if (line.isBlank()) continue
            if (!rightSet.contains(line)) {
                removed++
                diffLines.add(ChangelogDiffLine("REMOVED", line))
            }
        }
        for (line in rightLines) {
            if (line.isBlank()) continue
            if (!leftSet.contains(line)) {
                added++
                diffLines.add(ChangelogDiffLine("ADDED", line))
            } else {
                same++
                diffLines.add(ChangelogDiffLine("SAME", line))
            }
        }
        return ChangelogCompareResult(
            leftTitle = left.title,
            rightTitle = right.title,
            addedLinesCount = added,
            removedLinesCount = removed,
            unchangedLinesCount = same,
            lines = diffLines
        )
    }

    fun buildMultiChangelogExport(records: List<SavedChangelogRecord>, format: ChangelogExportFormat): String {
        return when (format) {
            ChangelogExportFormat.TXT -> records.joinToString("\n\n====================\n\n") { rec ->
                "### ${rec.title}\n${rec.txtContent}"
            }
            ChangelogExportFormat.JSON -> {
                val arr = JSONArray()
                records.forEach { rec ->
                    val obj = runCatching { JSONObject(rec.jsonContent) }.getOrElse {
                        JSONObject().apply {
                            put("application", rec.application)
                            put("version", rec.version)
                            put("txt", rec.txtContent)
                        }
                    }
                    obj.put("saved_title", rec.title)
                    obj.put("saved_at", rec.updatedAt)
                    arr.put(obj)
                }
                JSONObject().put("changelogs", arr).toString(2)
            }
            ChangelogExportFormat.HTML -> {
                val body = records.joinToString("\n<hr/>\n") { rec ->
                    "<h2>${rec.title.replace("<", "&lt;")}</h2><pre>${rec.txtContent.replace("<", "&lt;")}</pre>"
                }
                "<!DOCTYPE html><html><body style=\"background:#0b0e14;color:#e6edf3;font-family:sans-serif;padding:20px;\">$body</body></html>"
            }
            ChangelogExportFormat.PDF -> records.joinToString("\n\n====================\n\n") { rec ->
                "### ${rec.title}\n${rec.txtContent}"
            }
        }
    }

    fun computeAnalyticsMetrics(report: ComparisonReport): MappingAnalyticsSummaryMetrics {
        val oldU = report.summary.totalOldFlags
        val newU = report.summary.totalNewFlags
        val oldS = report.summary.totalOldSubFlags
        val newS = report.summary.totalNewSubFlags
        val newUDelta = report.newFlags.size
        val remU = report.removedFlags.size
        val modU = report.catalogFlags.count { it.status == FlagChangeStatus.UPDATED }
        val uncU = report.unchangedFlags.size

        val newSDelta = report.newSubFlags.size
        val remS = report.removedSubFlags.size
        val modS = report.updatedSubFlags.size
        val uncS = (newS - newSDelta - modS).coerceAtLeast(0)

        val growthPct = if (oldU == 0) {
            if (newU > 0) 100f else 0f
        } else {
            ((newU - oldU).toFloat() / oldU.toFloat()) * 100f
        }
        val subGrowthPct = if (oldS == 0) {
            if (newS > 0) 100f else 0f
        } else {
            ((newS - oldS).toFloat() / oldS.toFloat()) * 100f
        }
        val totalChanged = newUDelta + remU + modU
        val denom = maxOf(oldU, newU, 1)
        val changePct = ((totalChanged.toFloat() / denom.toFloat()) * 100f).coerceIn(0f, 100f)

        val ratioText = when {
            remU == 0 && newUDelta == 0 -> "0 : 0"
            remU == 0 -> "$newUDelta : 0 (All Added)"
            else -> String.format(Locale.US, "%.2f : 1", newUDelta.toFloat() / remU.toFloat())
        }

        // Mapping coverage = percentage of flags classified in known categories (not "Other") & structurally valid
        val knownCatCount = report.catalogFlags.count { !it.isUnknownCategory }
        val coveragePct = if (report.catalogFlags.isEmpty()) 100f else (knownCatCount.toFloat() / report.catalogFlags.size.toFloat()) * 100f

        val oldConsistency = report.oldDiagnostics?.subFlagConsistencyIssues?.size ?: 0
        val newConsistency = report.newDiagnostics?.subFlagConsistencyIssues?.size ?: 0
        val valErrors = report.summary.invalidEntriesCount + oldConsistency + newConsistency
        val dupCount = report.summary.duplicateEntriesCount

        val status = when {
            valErrors > 0 -> "Completed with $valErrors Validation Errors"
            dupCount > 0 -> "Completed ($dupCount Duplicates Detected)"
            else -> "Completed Cleanly"
        }

        return MappingAnalyticsSummaryMetrics(
            oldUniversalCount = oldU,
            newUniversalCount = newU,
            oldSubFlagCount = oldS,
            newSubFlagCount = newS,
            newUniversalCountDelta = newUDelta,
            removedUniversalCount = remU,
            modifiedUniversalCount = modU,
            unchangedUniversalCount = uncU,
            newSubFlagsCount = newSDelta,
            removedSubFlagsCount = remS,
            modifiedSubFlagsCount = modS,
            unchangedSubFlagsCount = uncS,
            totalMappingGrowthPercent = growthPct,
            subFlagGrowthPercent = subGrowthPct,
            mappingChangePercent = changePct,
            addedToRemovedRatioText = ratioText,
            mappingCoveragePercent = coveragePct,
            duplicateCount = dupCount,
            validationErrorsCount = valErrors,
            potentialRenamesCount = report.potentialRenames.size,
            completionStatus = status
        )
    }

    /**
     * Filters a ComparisonReport according to user filter settings without mutating the source report.
     */
    fun applyComparisonFilters(report: ComparisonReport, config: ComparisonFilterConfig): ComparisonReport {
        val hasCustomFilters = config.scopeMode != CompareScopeMode.ALL_CHANGES ||
            config.includedCategories.isNotEmpty() ||
            config.excludedCategories.isNotEmpty() ||
            config.excludedUniversalNames.isNotEmpty() ||
            config.excludedSubFlagNames.isNotEmpty() ||
            config.compareCodesOnly ||
            config.compareNamesOnly ||
            config.hideUnchanged
        if (!hasCustomFilters) return report

        fun keepCat(cat: String): Boolean {
            if (config.includedCategories.isNotEmpty() && !config.includedCategories.contains(cat)) return false
            if (config.excludedCategories.contains(cat)) return false
            return true
        }

        fun keepUniversal(name: String, cat: String): Boolean {
            if (!keepCat(cat)) return false
            if (config.excludedUniversalNames.contains(name)) return false
            return true
        }

        fun keepSub(name: String, parentName: String, cat: String): Boolean {
            if (!keepUniversal(parentName, cat)) return false
            if (config.excludedSubFlagNames.contains(name)) return false
            return true
        }

        val allowNew = config.scopeMode in setOf(CompareScopeMode.ALL_CHANGES, CompareScopeMode.ACTUAL_CHANGES_ONLY, CompareScopeMode.ADDED_AND_REMOVED_ONLY)
        val allowRemoved = config.scopeMode in setOf(CompareScopeMode.ALL_CHANGES, CompareScopeMode.ACTUAL_CHANGES_ONLY, CompareScopeMode.ADDED_AND_REMOVED_ONLY)
        val allowUpdated = config.scopeMode in setOf(CompareScopeMode.ALL_CHANGES, CompareScopeMode.ACTUAL_CHANGES_ONLY, CompareScopeMode.CODE_CHANGES_ONLY)
        val allowUnchanged = !config.hideUnchanged && config.scopeMode == CompareScopeMode.ALL_CHANGES

        val filteredNew = if (allowNew) report.newFlags.filter { keepUniversal(it.flag.name, it.flag.category) } else emptyList()
        val filteredRemoved = if (allowRemoved) report.removedFlags.filter { keepUniversal(it.flag.name, it.flag.category) } else emptyList()
        val filteredNewSubs = if (allowNew) report.newSubFlags.filter { keepSub(it.subFlag.name, it.parentFlagName, it.category) } else emptyList()
        val filteredRemSubs = if (allowRemoved) report.removedSubFlags.filter { keepSub(it.subFlag.name, it.parentFlagName, it.category) } else emptyList()
        val filteredUpdCodes = if (allowUpdated) report.updatedFlagCodes.filter { keepUniversal(it.flagName, it.category) } else emptyList()
        val filteredUpdSubs = if (allowUpdated) report.updatedSubFlags.filter { keepSub(it.subFlagName, it.parentFlagName, it.category) } else emptyList()
        val filteredUnchanged = if (allowUnchanged) report.unchangedFlags.filter { keepUniversal(it.flag.name, it.flag.category) } else emptyList()

        val filteredCatalog = report.catalogFlags.mapNotNull { item ->
            if (!keepUniversal(item.name, item.category)) return@mapNotNull null
            val keepByStatus = when (item.status) {
                FlagChangeStatus.NEW -> allowNew
                FlagChangeStatus.REMOVED -> allowRemoved
                FlagChangeStatus.UPDATED -> {
                    if (!allowUpdated) false
                    else if (config.scopeMode == CompareScopeMode.CODE_CHANGES_ONLY) {
                        (item.oldCode != null && item.newCode != null && item.oldCode != item.newCode) ||
                            item.subFlags.any { it.status == FlagChangeStatus.UPDATED }
                    } else true
                }
                FlagChangeStatus.UNCHANGED -> allowUnchanged
            }
            if (!keepByStatus) return@mapNotNull null
            val keptSubs = item.subFlags.filter { !config.excludedSubFlagNames.contains(it.name) }
            item.copy(subFlags = keptSubs)
        }

        val filteredParentMoves = if (config.scopeMode == CompareScopeMode.ALL_CHANGES || config.scopeMode == CompareScopeMode.PARENT_CHILD_ONLY) {
            report.parentChildChanges.filter { keepCat(it.category) && !config.excludedSubFlagNames.contains(it.subFlagName) }
        } else emptyList()

        val filteredRenames = if (config.scopeMode == CompareScopeMode.ALL_CHANGES || config.scopeMode == CompareScopeMode.RENAME_CANDIDATES_ONLY) {
            report.potentialRenames.filter { keepCat(it.category) }
        } else emptyList()

        val newSummary = report.summary.copy(
            newUniversalFlagsCount = filteredNew.size,
            removedUniversalFlagsCount = filteredRemoved.size,
            updatedUniversalFlagsCount = filteredCatalog.count { it.status == FlagChangeStatus.UPDATED },
            unchangedFlagsCount = filteredUnchanged.size,
            newSubFlagsCount = filteredNewSubs.size,
            removedSubFlagsCount = filteredRemSubs.size,
            updatedSubFlagsCount = filteredUpdSubs.size,
            newFlagsCount = filteredNew.size + filteredNewSubs.size,
            removedFlagsCount = filteredRemoved.size + filteredRemSubs.size,
            updatedFlagsCount = filteredUpdCodes.size + filteredUpdSubs.size,
            potentialRenamesCount = filteredRenames.size,
            parentChildChangesCount = filteredParentMoves.size
        )

        return report.copy(
            summary = newSummary,
            newFlags = filteredNew,
            newSubFlags = filteredNewSubs,
            removedFlags = filteredRemoved,
            removedSubFlags = filteredRemSubs,
            updatedFlagCodes = filteredUpdCodes,
            updatedSubFlags = filteredUpdSubs,
            unchangedFlags = filteredUnchanged,
            potentialRenames = filteredRenames,
            catalogFlags = filteredCatalog,
            parentChildChanges = filteredParentMoves
        )
    }

    fun buildValidationReportText(report: ComparisonReport): String {
        val sb = StringBuilder(2048)
        val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        sb.append("MetaTools Mapping Validation Report\n")
        sb.append("Generated: ").append(ts).append('\n')
        sb.append("Old Mapping: ").append(report.summary.oldSourceName).append(" (Health ").append(report.summary.oldHealthScore).append("%)\n")
        sb.append("New Mapping: ").append(report.summary.newSourceName).append(" (Health ").append(report.summary.newHealthScore).append("%)\n\n")

        fun appendDiag(title: String, diag: com.example.model.MappingParseDiagnostics?) {
            sb.append("=== ").append(title).append(" ===\n")
            if (diag == null) {
                sb.append("Diagnostics unavailable\n\n")
                return
            }
            sb.append("Valid: ").append(diag.isValid).append(" | Entries: ").append(diag.validEntryCount).append('/').append(diag.rawEntryCount)
                .append(" | Completeness: ").append(diag.completenessPercent).append("%\n")
            sb.append("Duplicate Universal Flags: ").append(diag.duplicateUniversalEntries.size).append('\n')
            sb.append("Duplicate Sub-Flags: ").append(diag.duplicateSubFlagEntries.size).append('\n')
            sb.append("Malformed Entries: ").append(diag.malformedEntries.size).append('\n')
            sb.append("Missing Names/Codes: ").append(diag.missingNameEntries.size).append('\n')
            sb.append("Empty Sub-Flags: ").append(diag.emptySubFlagEntries.size).append('\n')
            sb.append("Missing Parent / Consistency Conflicts: ").append(diag.subFlagConsistencyIssues.size).append('\n')
            sb.append("Unknown Category ('Other'): ").append(diag.unknownCategoryEntries.size).append("\n\n")

            (diag.malformedEntries + diag.missingNameEntries + diag.subFlagConsistencyIssues + diag.duplicateUniversalEntries).take(50).forEach { issue ->
                sb.append("  [").append(issue.type.name).append(" #").append(issue.entryIndex).append("] ").append(issue.reason).append('\n')
            }
            sb.append('\n')
        }

        appendDiag("OLD MAPPING DIAGNOSTICS", report.oldDiagnostics)
        appendDiag("NEW MAPPING DIAGNOSTICS", report.newDiagnostics)
        return sb.toString().trimEnd()
    }
}
