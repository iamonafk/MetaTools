package com.example.data

import com.example.model.AmbiguousMatchScope
import com.example.model.AmbiguousResolutionAction
import com.example.model.ChangelogCompareResult
import com.example.model.ChangelogDiffLine
import com.example.model.ChangelogExportFormat
import com.example.model.ChangelogExportType
import com.example.model.ComparisonReport
import com.example.model.ExportCenterCardData
import com.example.model.ExportCenterCardOptions
import com.example.model.ExportCenterEntryItem
import com.example.model.ExportCenterHistoryRecord
import com.example.model.ExportCenterSortMode
import com.example.model.ExportCenterSubFlagParentGroup
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pure engine powering the 4 independent exports in
 * Tools -> Mapping Comparator -> Changelog & Export -> Changelog Export Center.
 */
object MappingChangelogExportCenterEngine {

    private val categoryOrderIndex: Map<String, Int> by lazy {
        MetaConfigParser.CATEGORY_NAMES.withIndex().associate { it.value to it.index }
    }

    fun buildAllCards(
        report: ComparisonReport,
        application: String,
        version: String,
        optionsByType: Map<ChangelogExportType, ExportCenterCardOptions> = emptyMap(),
        ambiguousResolutions: Map<String, AmbiguousResolutionAction> = emptyMap(),
        overriddenSplitReliableKeys: Set<String> = emptySet(),
        timestampMillis: Long = System.currentTimeMillis()
    ): Map<ChangelogExportType, ExportCenterCardData> {
        return ChangelogExportType.entries.associateWith { type ->
            buildCard(
                report = report,
                type = type,
                application = application,
                version = version,
                options = optionsByType[type] ?: ExportCenterCardOptions(),
                ambiguousResolutions = ambiguousResolutions,
                overriddenSplitReliableKeys = overriddenSplitReliableKeys,
                timestampMillis = timestampMillis
            )
        }
    }

    fun buildCard(
        report: ComparisonReport,
        type: ChangelogExportType,
        application: String = "Instagram",
        version: String = "",
        options: ExportCenterCardOptions = ExportCenterCardOptions(),
        ambiguousResolutions: Map<String, AmbiguousResolutionAction> = emptyMap(),
        overriddenSplitReliableKeys: Set<String> = emptySet(),
        timestampMillis: Long = System.currentTimeMillis()
    ): ExportCenterCardData {
        val cleanApp = application.trim().ifBlank { "Instagram" }
        val cleanVersion = version.trim()

        // Compute excluded reliable & confirmed renames so renamed flags don't falsely appear as BOTH New and Removed.
        val excludedNewUniversal = HashSet<String>()
        val excludedRemovedUniversal = HashSet<String>()
        val excludedNewSubs = HashSet<Pair<String, String>>()
        val excludedRemovedSubs = HashSet<Pair<String, String>>()

        for (rel in report.reliableRenames) {
            val relKey = reliableKey(rel.scope, rel.stableId, rel.oldName, rel.newName, rel.parentFlagName)
            if (overriddenSplitReliableKeys.contains(relKey)) continue
            when (rel.scope) {
                AmbiguousMatchScope.UNIVERSAL -> {
                    excludedNewUniversal.add(rel.newName)
                    excludedRemovedUniversal.add(rel.oldName)
                }
                AmbiguousMatchScope.SUBFLAG -> {
                    val parent = rel.parentFlagName ?: continue
                    excludedNewSubs.add(parent to rel.newName)
                    excludedRemovedSubs.add(parent to rel.oldName)
                }
            }
        }

        for (amb in report.ambiguousMatches) {
            if (ambiguousResolutions[amb.resolutionKey] != AmbiguousResolutionAction.TREAT_AS_RENAMED) continue
            when (amb.scope) {
                AmbiguousMatchScope.UNIVERSAL -> {
                    excludedNewUniversal.addAll(amb.newNames)
                    excludedRemovedUniversal.addAll(amb.oldNames)
                }
                AmbiguousMatchScope.SUBFLAG -> {
                    val parent = amb.parentFlagName ?: continue
                    amb.newNames.forEach { excludedNewSubs.add(parent to it) }
                    amb.oldNames.forEach { excludedRemovedSubs.add(parent to it) }
                }
            }
        }

        val rawEntries = extractDedupedEntries(
            report = report,
            type = type,
            excludedNewUniversal = excludedNewUniversal,
            excludedRemovedUniversal = excludedRemovedUniversal,
            excludedNewSubs = excludedNewSubs,
            excludedRemovedSubs = excludedRemovedSubs
        )

        val availableCategories = orderCategoryNames(rawEntries.mapTo(LinkedHashSet()) { it.category })

        val filtered = filterAndSortEntries(
            entries = rawEntries,
            options = options,
            selectedOnly = false
        )

        val generatedTxt = formatTxt(
            type = type,
            application = cleanApp,
            version = cleanVersion,
            entries = filtered,
            options = options,
            timestampMillis = timestampMillis
        )

        val override = options.customTextOverride
        val effectiveTxt = override ?: generatedTxt
        val isEdited = override != null && override != generatedTxt

        val parentCount = when (type) {
            ChangelogExportType.NEW_SUBFLAGS, ChangelogExportType.REMOVED_SUBFLAGS ->
                filtered.mapTo(HashSet()) { "${it.category}::${it.universalFlagName}" }.size
            else -> filtered.size
        }
        val categoryCount = filtered.mapTo(HashSet()) { it.category }.size

        return ExportCenterCardData(
            type = type,
            application = cleanApp,
            version = cleanVersion,
            options = options,
            entries = rawEntries,
            filteredEntries = filtered,
            availableCategories = availableCategories,
            totalCount = rawEntries.size,
            filteredCount = filtered.size,
            parentCount = parentCount,
            categoryCount = categoryCount,
            generatedText = generatedTxt,
            effectiveText = effectiveTxt,
            isEdited = isEdited,
            timestampMillis = timestampMillis
        )
    }

    fun reliableKey(
        scope: AmbiguousMatchScope,
        stableId: String,
        oldName: String,
        newName: String,
        parentFlagName: String? = null
    ): String = "REL:${scope.name}:${parentFlagName.orEmpty()}:$stableId:$oldName->$newName"

    private fun extractDedupedEntries(
        report: ComparisonReport,
        type: ChangelogExportType,
        excludedNewUniversal: Set<String>,
        excludedRemovedUniversal: Set<String>,
        excludedNewSubs: Set<Pair<String, String>>,
        excludedRemovedSubs: Set<Pair<String, String>>
    ): List<ExportCenterEntryItem> {
        return when (type) {
            ChangelogExportType.NEW_UNIVERSAL_FLAGS -> {
                val seen = HashSet<String>(report.newFlags.size)
                report.newFlags.mapNotNull { item ->
                    val f = item.flag
                    val cleanName = f.name.trim()
                    if (cleanName.isEmpty()) return@mapNotNull null
                    if (excludedNewUniversal.contains(cleanName)) return@mapNotNull null
                    val cleanCode = f.code.trim()
                    val cat = f.category.trim().ifBlank { MetaConfigParser.detectCategory(cleanName) }
                    val dedupKey = "$cleanName|$cleanCode"
                    if (!seen.add(dedupKey)) return@mapNotNull null
                    ExportCenterEntryItem(
                        entryKey = "NU:$cleanName:$cleanCode",
                        category = cat,
                        universalFlagName = cleanName,
                        universalFlagCode = cleanCode,
                        isRemoval = false
                    )
                }
            }
            ChangelogExportType.NEW_SUBFLAGS -> {
                val seen = HashSet<String>(report.newSubFlags.size)
                report.newSubFlags.mapNotNull { item ->
                    val parentName = item.parentFlagName.trim()
                    val subName = item.subFlag.name.trim()
                    if (parentName.isEmpty() || subName.isEmpty()) return@mapNotNull null
                    if (excludedNewSubs.contains(parentName to subName)) return@mapNotNull null
                    val parentCode = item.parentFlagCode.trim()
                    val subCode = item.subFlag.code.trim()
                    val cat = item.category.trim().ifBlank { MetaConfigParser.detectCategory(parentName) }
                    val dedupKey = "$parentName|$subName|$subCode"
                    if (!seen.add(dedupKey)) return@mapNotNull null
                    ExportCenterEntryItem(
                        entryKey = "NS:$parentName:$subName:$subCode",
                        category = cat,
                        universalFlagName = parentName,
                        universalFlagCode = parentCode,
                        subFlagName = subName,
                        subFlagCode = subCode,
                        isRemoval = false
                    )
                }
            }
            ChangelogExportType.REMOVED_UNIVERSAL_FLAGS -> {
                val seen = HashSet<String>(report.removedFlags.size)
                report.removedFlags.mapNotNull { item ->
                    val f = item.flag
                    val cleanName = f.name.trim()
                    if (cleanName.isEmpty()) return@mapNotNull null
                    if (excludedRemovedUniversal.contains(cleanName)) return@mapNotNull null
                    val cleanCode = f.code.trim()
                    val cat = f.category.trim().ifBlank { MetaConfigParser.detectCategory(cleanName) }
                    val dedupKey = "$cleanName|$cleanCode"
                    if (!seen.add(dedupKey)) return@mapNotNull null
                    ExportCenterEntryItem(
                        entryKey = "RU:$cleanName:$cleanCode",
                        category = cat,
                        universalFlagName = cleanName,
                        universalFlagCode = cleanCode,
                        isRemoval = true
                    )
                }
            }
            ChangelogExportType.REMOVED_SUBFLAGS -> {
                val seen = HashSet<String>(report.removedSubFlags.size)
                report.removedSubFlags.mapNotNull { item ->
                    val parentName = item.parentFlagName.trim()
                    val subName = item.subFlag.name.trim()
                    if (parentName.isEmpty() || subName.isEmpty()) return@mapNotNull null
                    if (excludedRemovedSubs.contains(parentName to subName)) return@mapNotNull null
                    val parentCode = item.parentFlagCode.trim()
                    val subCode = item.subFlag.code.trim()
                    val cat = item.category.trim().ifBlank { MetaConfigParser.detectCategory(parentName) }
                    val dedupKey = "$parentName|$subName|$subCode"
                    if (!seen.add(dedupKey)) return@mapNotNull null
                    ExportCenterEntryItem(
                        entryKey = "RS:$parentName:$subName:$subCode",
                        category = cat,
                        universalFlagName = parentName,
                        universalFlagCode = parentCode,
                        subFlagName = subName,
                        subFlagCode = subCode,
                        isRemoval = true
                    )
                }
            }
        }
    }

    private fun filterAndSortEntries(
        entries: List<ExportCenterEntryItem>,
        options: ExportCenterCardOptions,
        selectedOnly: Boolean
    ): List<ExportCenterEntryItem> {
        val query = options.searchQuery.trim()
        val selectedCats = options.selectedCategories
        val selectedKeys = options.selectedEntryKeys

        val filtered = entries.filter { item ->
            if (selectedOnly && !selectedKeys.contains(item.entryKey)) return@filter false
            if (selectedCats.isNotEmpty() && !selectedCats.contains(item.category)) return@filter false
            if (query.isNotEmpty()) {
                val hit = MappingCompareEngine.matchesQuery(
                    query,
                    item.universalFlagName,
                    item.universalFlagCode,
                    item.subFlagName,
                    item.subFlagCode,
                    item.category
                )
                if (!hit) return@filter false
            }
            true
        }

        return when (options.sortMode) {
            ExportCenterSortMode.ALPHABETICAL -> filtered.sortedWith(
                compareBy(
                    { categoryOrderIndex[it.category] ?: Int.MAX_VALUE },
                    { it.category.lowercase(Locale.ROOT) },
                    { it.universalFlagName.lowercase(Locale.ROOT) },
                    { it.subFlagName?.lowercase(Locale.ROOT) ?: "" }
                )
            )
            ExportCenterSortMode.STABLE_ID -> filtered.sortedWith(
                compareBy(
                    { categoryOrderIndex[it.category] ?: Int.MAX_VALUE },
                    { it.category.lowercase(Locale.ROOT) },
                    { it.universalFlagCode.toLongOrNull() ?: Long.MAX_VALUE },
                    { it.universalFlagCode },
                    { it.universalFlagName.lowercase(Locale.ROOT) },
                    { it.subFlagCode?.toLongOrNull() ?: Long.MAX_VALUE },
                    { it.subFlagCode ?: "" },
                    { it.subFlagName?.lowercase(Locale.ROOT) ?: "" }
                )
            )
        }
    }

    private fun orderCategoryNames(cats: Set<String>): List<String> {
        return cats.sortedWith(
            compareBy(
                { categoryOrderIndex[it] ?: Int.MAX_VALUE },
                { it.lowercase(Locale.ROOT) }
            )
        )
    }

    fun resolveEntriesForExport(card: ExportCenterCardData, selectedOnly: Boolean): List<ExportCenterEntryItem> {
        if (!selectedOnly) return card.filteredEntries
        return filterAndSortEntries(card.entries, card.options, selectedOnly = true)
    }

    fun formatCard(
        card: ExportCenterCardData,
        format: ChangelogExportFormat,
        selectedOnly: Boolean = false
    ): String {
        val entries = resolveEntriesForExport(card, selectedOnly)
        return when (format) {
            ChangelogExportFormat.TXT -> {
                if (!selectedOnly && card.isEdited && card.options.customTextOverride != null) {
                    card.options.customTextOverride
                } else {
                    formatTxt(
                        type = card.type,
                        application = card.application,
                        version = card.version,
                        entries = entries,
                        options = card.options,
                        timestampMillis = card.timestampMillis
                    )
                }
            }
            ChangelogExportFormat.JSON -> formatJson(
                type = card.type,
                application = card.application,
                version = card.version,
                entries = entries,
                options = card.options,
                timestampMillis = card.timestampMillis
            )
            ChangelogExportFormat.HTML -> formatHtml(
                type = card.type,
                application = card.application,
                version = card.version,
                entries = entries,
                options = card.options,
                timestampMillis = card.timestampMillis
            )
            ChangelogExportFormat.PDF -> formatTxt(
                type = card.type,
                application = card.application,
                version = card.version,
                entries = entries,
                options = card.options,
                timestampMillis = card.timestampMillis
            )
        }
    }

    fun formatTxt(
        type: ChangelogExportType,
        application: String,
        version: String,
        entries: List<ExportCenterEntryItem>,
        options: ExportCenterCardOptions = ExportCenterCardOptions(),
        timestampMillis: Long = System.currentTimeMillis()
    ): String {
        val sb = StringBuilder(2048)
        val tsText = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(timestampMillis))

        if (options.includeMetadata) {
            sb.append("Application: ").append(application.ifBlank { "Instagram" }).append('\n')
            if (version.isNotBlank()) {
                sb.append("Version: ").append(version.trim()).append('\n')
            } else {
                sb.append("Version:\n")
            }
        }
        if (options.includeTimestamp) {
            sb.append("Generated: ").append(tsText).append('\n')
        }

        sb.append(type.sectionHeader).append('\n')
        if (type == ChangelogExportType.NEW_UNIVERSAL_FLAGS) {
            sb.append('\n')
            sb.append("What's new\n")
        }
        sb.append('\n')

        if (entries.isEmpty()) {
            sb.append("None")
            return sb.toString().trimEnd()
        }

        val orderedCats = orderCategoryNames(entries.mapTo(LinkedHashSet()) { it.category })
        val byCat = entries.groupBy { it.category }

        when (type) {
            ChangelogExportType.NEW_UNIVERSAL_FLAGS, ChangelogExportType.REMOVED_UNIVERSAL_FLAGS -> {
                orderedCats.forEachIndexed { cIdx, cat ->
                    val list = byCat[cat].orEmpty()
                    if (list.isEmpty()) return@forEachIndexed
                    sb.append(cat).append(":-\n")
                    list.forEach { entry ->
                        if (entry.universalFlagCode.isNotBlank()) {
                            sb.append(entry.universalFlagName).append(" (").append(entry.universalFlagCode).append(")\n")
                        } else {
                            sb.append(entry.universalFlagName).append('\n')
                        }
                    }
                    if (cIdx < orderedCats.lastIndex) sb.append('\n')
                }
            }
            ChangelogExportType.NEW_SUBFLAGS, ChangelogExportType.REMOVED_SUBFLAGS -> {
                val prefix = if (type == ChangelogExportType.NEW_SUBFLAGS) "  + " else "  - "
                orderedCats.forEachIndexed { cIdx, cat ->
                    val list = byCat[cat].orEmpty()
                    if (list.isEmpty()) return@forEachIndexed
                    sb.append(cat).append(":-\n")
                    val parentGroups = groupByParent(cat, list)
                    parentGroups.forEach { group ->
                        if (group.parentFlagCode.isNotBlank()) {
                            sb.append(group.parentFlagName).append(" (").append(group.parentFlagCode).append(")\n")
                        } else {
                            sb.append(group.parentFlagName).append('\n')
                        }
                        group.subFlags.forEach { sub ->
                            val sName = sub.subFlagName.orEmpty()
                            val sCode = sub.subFlagCode.orEmpty()
                            if (sCode.isNotBlank()) {
                                sb.append(prefix).append(sName).append(" (").append(sCode).append(")\n")
                            } else {
                                sb.append(prefix).append(sName).append('\n')
                            }
                        }
                    }
                    if (cIdx < orderedCats.lastIndex) sb.append('\n')
                }
            }
        }

        return sb.toString().trimEnd()
    }

    fun groupByParent(
        category: String,
        entries: List<ExportCenterEntryItem>
    ): List<ExportCenterSubFlagParentGroup> {
        val grouped = LinkedHashMap<String, MutableList<ExportCenterEntryItem>>()
        val codeByParent = HashMap<String, String>()
        for (item in entries) {
            val list = grouped.getOrPut(item.universalFlagName) { ArrayList() }
            list.add(item)
            if (codeByParent[item.universalFlagName].isNullOrBlank() && item.universalFlagCode.isNotBlank()) {
                codeByParent[item.universalFlagName] = item.universalFlagCode
            }
        }
        return grouped.entries.map { (pName, items) ->
            ExportCenterSubFlagParentGroup(
                category = category,
                parentFlagName = pName,
                parentFlagCode = codeByParent[pName].orEmpty(),
                subFlags = items
            )
        }
    }

    fun formatJson(
        type: ChangelogExportType,
        application: String,
        version: String,
        entries: List<ExportCenterEntryItem>,
        options: ExportCenterCardOptions = ExportCenterCardOptions(),
        timestampMillis: Long = System.currentTimeMillis()
    ): String {
        val root = JSONObject()
        if (options.includeMetadata) {
            root.put("application", application.ifBlank { "Instagram" })
            root.put("version", version.trim())
        }
        if (options.includeTimestamp) {
            root.put("generated_at", SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(timestampMillis)))
            root.put("timestamp_ms", timestampMillis)
        }
        root.put("export_type", type.jsonKey)
        root.put("title", type.sectionHeader)
        root.put("total_count", entries.size)

        val categoriesObj = JSONObject()
        val orderedCats = orderCategoryNames(entries.mapTo(LinkedHashSet()) { it.category })
        val byCat = entries.groupBy { it.category }

        when (type) {
            ChangelogExportType.NEW_UNIVERSAL_FLAGS, ChangelogExportType.REMOVED_UNIVERSAL_FLAGS -> {
                for (cat in orderedCats) {
                    val arr = JSONArray()
                    byCat[cat].orEmpty().forEach { e ->
                        arr.put(JSONObject().apply {
                            put("name", e.universalFlagName)
                            if (e.universalFlagCode.isNotBlank()) put("stable_id", e.universalFlagCode)
                        })
                    }
                    categoriesObj.put(cat, arr)
                }
            }
            ChangelogExportType.NEW_SUBFLAGS, ChangelogExportType.REMOVED_SUBFLAGS -> {
                for (cat in orderedCats) {
                    val arr = JSONArray()
                    groupByParent(cat, byCat[cat].orEmpty()).forEach { g ->
                        arr.put(JSONObject().apply {
                            put("universal_flag", g.parentFlagName)
                            if (g.parentFlagCode.isNotBlank()) put("stable_id", g.parentFlagCode)
                            val subKey = if (type == ChangelogExportType.NEW_SUBFLAGS) "new_subflags" else "removed_subflags"
                            put(subKey, JSONArray().apply {
                                g.subFlags.forEach { s ->
                                    put(JSONObject().apply {
                                        put("name", s.subFlagName.orEmpty())
                                        if (!s.subFlagCode.isNullOrBlank()) put("subflag_id", s.subFlagCode)
                                    })
                                }
                            })
                        })
                    }
                    categoriesObj.put(cat, arr)
                }
            }
        }
        root.put("categories", categoriesObj)
        return root.toString(2)
    }

    fun formatHtml(
        type: ChangelogExportType,
        application: String,
        version: String,
        entries: List<ExportCenterEntryItem>,
        options: ExportCenterCardOptions = ExportCenterCardOptions(),
        timestampMillis: Long = System.currentTimeMillis()
    ): String {
        fun esc(s: String): String = s
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")

        val accentHex = when (type) {
            ChangelogExportType.NEW_UNIVERSAL_FLAGS, ChangelogExportType.NEW_SUBFLAGS -> "#3fb950"
            ChangelogExportType.REMOVED_UNIVERSAL_FLAGS, ChangelogExportType.REMOVED_SUBFLAGS -> "#f85149"
        }
        val sb = StringBuilder(2048)
        sb.append(
            """
            <!DOCTYPE html>
            <html lang="en">
            <head>
            <meta charset="UTF-8"/>
            <meta name="viewport" content="width=device-width, initial-scale=1.0"/>
            <title>${esc(type.title)} - ${esc(application)}</title>
            <style>
            body{background:#0b0e14;color:#e6edf3;font-family:-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif;margin:0;padding:20px;line-height:1.5}
            .wrap{max-width:860px;margin:0 auto}
            .card{background:#151b23;border:1px solid #2b3441;border-radius:12px;padding:16px 20px;margin-bottom:16px}
            .title{font-size:20px;font-weight:700;color:$accentHex;margin:0 0 6px 0}
            .meta{color:#9da7b3;font-size:13px}
            .cat{font-weight:700;color:#d2a8ff;margin:14px 0 6px 0}
            .parent{font-weight:600;color:#f0f6fc;font-family:ui-monospace,Menlo,monospace;font-size:13px;margin-top:6px}
            ul{margin:4px 0 8px 18px;padding:0}
            li{font-family:ui-monospace,Menlo,monospace;font-size:13px;margin:2px 0;color:$accentHex}
            </style>
            </head>
            <body><div class="wrap"><div class="card">
            <div class="title">${esc(type.sectionHeader)} (${entries.size})</div>
            """.trimIndent()
        ).append('\n')

        if (options.includeMetadata) {
            sb.append("<div class=\"meta\">Application: ").append(esc(application.ifBlank { "Instagram" })).append("</div>")
            sb.append("<div class=\"meta\">Version: ").append(esc(version.trim())).append("</div>")
        }
        if (options.includeTimestamp) {
            val tsText = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(timestampMillis))
            sb.append("<div class=\"meta\">Generated: ").append(esc(tsText)).append("</div>")
        }
        if (type == ChangelogExportType.NEW_UNIVERSAL_FLAGS) {
            sb.append("<h3>What's new</h3>")
        }

        if (entries.isEmpty()) {
            sb.append("<div class=\"meta\">None</div>")
        } else {
            val orderedCats = orderCategoryNames(entries.mapTo(LinkedHashSet()) { it.category })
            val byCat = entries.groupBy { it.category }
            for (cat in orderedCats) {
                val list = byCat[cat].orEmpty()
                sb.append("<div class=\"cat\">").append(esc(cat)).append(":-</div>")
                when (type) {
                    ChangelogExportType.NEW_UNIVERSAL_FLAGS, ChangelogExportType.REMOVED_UNIVERSAL_FLAGS -> {
                        sb.append("<ul>")
                        list.forEach { e ->
                            val label = if (e.universalFlagCode.isNotBlank()) "${e.universalFlagName} (${e.universalFlagCode})" else e.universalFlagName
                            sb.append("<li>").append(esc(label)).append("</li>")
                        }
                        sb.append("</ul>")
                    }
                    ChangelogExportType.NEW_SUBFLAGS, ChangelogExportType.REMOVED_SUBFLAGS -> {
                        val sign = if (type == ChangelogExportType.NEW_SUBFLAGS) "+ " else "- "
                        groupByParent(cat, list).forEach { g ->
                            val pLabel = if (g.parentFlagCode.isNotBlank()) "${g.parentFlagName} (${g.parentFlagCode})" else g.parentFlagName
                            sb.append("<div class=\"parent\">").append(esc(pLabel)).append("</div><ul>")
                            g.subFlags.forEach { s ->
                                val sLabel = if (!s.subFlagCode.isNullOrBlank()) "$sign${s.subFlagName.orEmpty()} (${s.subFlagCode})" else "$sign${s.subFlagName.orEmpty()}"
                                sb.append("<li>").append(esc(sLabel)).append("</li>")
                            }
                            sb.append("</ul>")
                        }
                    }
                }
            }
        }
        sb.append("</div></div></body></html>")
        return sb.toString()
    }

    fun suggestedFileName(
        type: ChangelogExportType,
        application: String,
        version: String,
        format: ChangelogExportFormat,
        selectedOnly: Boolean = false
    ): String {
        val appSlug = application.trim().ifBlank { "Instagram" }.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val verPart = version.trim().replace(Regex("[^A-Za-z0-9._-]"), "_").let { if (it.isNotEmpty()) "_$it" else "" }
        val selPart = if (selectedOnly) "_selected" else ""
        return "${appSlug}${verPart}_${type.fileSlug}${selPart}.${format.extension}"
    }

    fun compareHistoryRecords(
        left: ExportCenterHistoryRecord,
        right: ExportCenterHistoryRecord
    ): ChangelogCompareResult {
        val leftLines = left.txtContent.lines().filter { it.isNotBlank() }
        val rightLines = right.txtContent.lines().filter { it.isNotBlank() }
        val leftSet = leftLines.toSet()
        val rightSet = rightLines.toSet()
        val diff = ArrayList<ChangelogDiffLine>(leftLines.size + rightLines.size)
        var added = 0
        var removed = 0
        var same = 0
        leftLines.forEach { l ->
            if (!rightSet.contains(l)) {
                removed++
                diff.add(ChangelogDiffLine("REMOVED", l))
            }
        }
        rightLines.forEach { r ->
            if (!leftSet.contains(r)) {
                added++
                diff.add(ChangelogDiffLine("ADDED", r))
            } else {
                same++
                diff.add(ChangelogDiffLine("SAME", r))
            }
        }
        return ChangelogCompareResult(
            leftTitle = left.title,
            rightTitle = right.title,
            addedLinesCount = added,
            removedLinesCount = removed,
            unchangedLinesCount = same,
            lines = diff
        )
    }
}
