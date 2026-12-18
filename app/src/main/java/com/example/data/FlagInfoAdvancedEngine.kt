package com.example.data

import android.content.Context
import com.example.model.CustomFlagField
import com.example.model.EnhancedParsedFlagData
import com.example.model.FlagInfoFieldDiff
import com.example.model.FlagInfoFormatPreset
import com.example.model.FlagInfoSideBySideComparison
import com.example.model.FlagInfoTemplate
import com.example.model.FlagInfoTextSearchHit
import com.example.model.FlagParameter
import com.example.model.ParameterValueType
import com.example.model.ParsedFlagItem
import com.example.model.RecognizedFlagTemplateKind
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

object FlagInfoAdvancedEngine {

    private const val PREFS_NAME = "metatools_flag_info_advanced"
    private const val KEY_TEMPLATES = "custom_flag_templates_v1"

    private val APP_HEADER = Regex("""(?i)^\s*[*_]*(Application|App)[*_]*\s*:\s*(.*)$""")
    private val UNIVERSE_HEADER = Regex("""(?i)^\s*[*_]*(Universe|Universal\s+Flag|Flag\s+Name|QE)[*_]*\s*:\s*(.*)$""")
    private val STABLE_ID_HEADER = Regex("""(?i)^\s*[*_]*(Stable\s*Id|Stable\s*ID|StableId|GK\s*ID|ID)[*_]*\s*:\s*(.*)$""")
    private val PARAMS_HEADER = Regex("""(?i)^\s*[*_]*(Parameters|Params|Parameter)[*_]*\s*:\s*(.*)$""")
    private val USE_HEADER = Regex("""(?i)^\s*[*_]*(Use|Usage|Description|Fix)[*_]*\s*:\s*(.*)$""")
    private val VERSION_HEADER = Regex("""(?i)^\s*[*_]*((?:Instagram|Threads|Barcelona|App)?\s*Version)[*_]*\s*:\s*(.*)$""")
    private val GENERIC_KV = Regex("""^\s*([A-Za-z][A-Za-z0-9 _-]{1,28})\s*:\s*(.+)$""")

    private val VERSION_EXTRACT = Regex("""(\d{2,3}\.\d+\.\d+(?:\.\d+){1,2}(?:\s*\(\d+\))?)""")
    private val INT_REGEX = Regex("""^-?\d+$""")
    private val FLOAT_REGEX = Regex("""^-?\d+\.\d+$""")

    /**
     * #1-#16, #23-#27 Full enhanced analysis of a ParsedFlagItem (or directly from raw block).
     */
    fun analyzeParsedItem(item: ParsedFlagItem): EnhancedParsedFlagData {
        val rawLines = item.rawPastedText.lines()
        val fieldOrder = ArrayList<String>()
        val fieldCounts = HashMap<String, Int>()
        val unknownFields = ArrayList<CustomFlagField>()

        var inParams = false
        var inUse = false
        var markdownCount = 0
        var bulletParamCount = 0

        for (rawLine in rawLines) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) continue
            if (trimmed.contains("**") || trimmed.startsWith(">") || trimmed.startsWith("`")) {
                markdownCount++
            }
            val cleanedMd = trimmed.removePrefix("-").removePrefix("*").removePrefix("•").trim()
                .replace("**", "").replace("__", "").trim()

            when {
                APP_HEADER.containsMatchIn(cleanedMd) -> {
                    inParams = false; inUse = false
                    fieldOrder.add("Application")
                    fieldCounts["Application"] = (fieldCounts["Application"] ?: 0) + 1
                }
                UNIVERSE_HEADER.containsMatchIn(cleanedMd) -> {
                    inParams = false; inUse = false
                    fieldOrder.add("Universe")
                    fieldCounts["Universe"] = (fieldCounts["Universe"] ?: 0) + 1
                }
                STABLE_ID_HEADER.containsMatchIn(cleanedMd) -> {
                    inParams = false; inUse = false
                    fieldOrder.add("Stable Id")
                    fieldCounts["Stable Id"] = (fieldCounts["Stable Id"] ?: 0) + 1
                }
                PARAMS_HEADER.containsMatchIn(cleanedMd) -> {
                    inParams = true; inUse = false
                    fieldOrder.add("Parameters")
                    fieldCounts["Parameters"] = (fieldCounts["Parameters"] ?: 0) + 1
                }
                USE_HEADER.containsMatchIn(cleanedMd) -> {
                    inParams = false; inUse = true
                    fieldOrder.add("Use")
                    fieldCounts["Use"] = (fieldCounts["Use"] ?: 0) + 1
                }
                VERSION_HEADER.containsMatchIn(cleanedMd) -> {
                    inParams = false; inUse = false
                    fieldOrder.add("Version")
                    fieldCounts["Version"] = (fieldCounts["Version"] ?: 0) + 1
                }
                else -> {
                    if (inParams && (trimmed.startsWith("-") || trimmed.startsWith("*") || trimmed.startsWith("•"))) {
                        bulletParamCount++
                    }
                    // #16 Unknown field preservation if line looks like Key: Value outside Parameters/Use
                    if (!inParams && !inUse) {
                        val m = GENERIC_KV.matchEntire(cleanedMd)
                        if (m != null) {
                            val k = m.groupValues[1].trim()
                            val v = m.groupValues[2].trim()
                            unknownFields.add(
                                CustomFlagField(
                                    label = k,
                                    value = v,
                                    isUnknownPreserved = true
                                )
                            )
                            fieldOrder.add("Custom:$k")
                        }
                    }
                }
            }
        }

        val duplicateFields = fieldCounts.filter { it.value > 1 }.keys.toList()
        val duplicateParams = item.parameters
            .groupingBy { it.name.trim().lowercase(Locale.ROOT) }
            .eachCount()
            .filter { it.key.isNotEmpty() && it.value > 1 }
            .keys.toList()

        // #2 Multiple flag template recognition
        val templateKind = when {
            markdownCount >= 2 -> RecognizedFlagTemplateKind.MARKDOWN_SHARED
            item.application.contains("Threads", ignoreCase = true) ||
                item.versionLabel.contains("Threads", ignoreCase = true) ||
                item.universe.startsWith("p92_", ignoreCase = true) ||
                item.universe.startsWith("barcelona_", ignoreCase = true) -> RecognizedFlagTemplateKind.THREADS_BARCELONA
            bulletParamCount > 0 || item.rawPastedText.contains("QE:", ignoreCase = true) -> RecognizedFlagTemplateKind.QE_EXPERIMENT
            fieldOrder.size <= 2 -> RecognizedFlagTemplateKind.COMPACT_KV
            else -> RecognizedFlagTemplateKind.INSTAGRAM_STANDARD
        }

        val paramTypes = item.parameters.associate { param ->
            param.id to identifyParameterType(param.value)
        }

        return EnhancedParsedFlagData(
            itemId = item.id,
            detectedTemplate = templateKind,
            detectedFieldOrder = fieldOrder.distinct(),
            duplicateFieldsInBlock = duplicateFields,
            duplicateParameterNames = duplicateParams,
            normalizedVersion = normalizeVersionFormat(item.appVersion),
            unknownPreservedFields = unknownFields,
            customFields = unknownFields,
            parameterTypes = paramTypes
        )
    }

    /**
     * #7 Smart Application recognition & inference when Application header is missing or abbreviated.
     */
    fun inferApplicationName(item: ParsedFlagItem): String {
        val raw = item.application.trim()
        if (raw.isNotEmpty()) {
            return when (raw.lowercase(Locale.ROOT)) {
                "ig", "ig4a", "insta", "instagram" -> "Instagram"
                "threads", "p92", "barcelona", "b4a" -> "Threads"
                "fb", "fb4a", "facebook" -> "Facebook"
                "msgr", "messenger", "orca" -> "Messenger"
                else -> raw
            }
        }
        val u = item.universe.lowercase(Locale.ROOT)
        val vLabel = item.versionLabel.lowercase(Locale.ROOT)
        return when {
            vLabel.contains("threads") || u.startsWith("p92_") || u.startsWith("barcelona_") || u.startsWith("threads_") -> "Threads"
            u.startsWith("ig_") || u.startsWith("ig4a_") || u.startsWith("igd_") || vLabel.contains("instagram") -> "Instagram"
            else -> ""
        }
    }

    /**
     * #12 Automatic version format recognition & normalization.
     */
    fun normalizeVersionFormat(rawVersion: String): String {
        val cleaned = rawVersion.trim()
            .removePrefix("—")
            .removePrefix("-")
            .removePrefix("v")
            .removePrefix("V")
            .trim()
        if (cleaned.isEmpty()) return ""
        return VERSION_EXTRACT.find(cleaned)?.groupValues?.getOrNull(1) ?: cleaned
    }

    /**
     * #10 & #11 Parses multi-line, bulleted, and comma-separated parameter text cleanly.
     */
    fun parseParameterBlockText(blockText: String): List<FlagParameter> {
        val results = ArrayList<FlagParameter>()
        for (line in blockText.lines()) {
            val cleaned = line.trim().removePrefix("-").removePrefix("*").removePrefix("•").trim()
            if (cleaned.isEmpty()) continue
            // Split comma-separated multiple parameters only if multiple `key: val` segments appear
            val segments = if (cleaned.count { it == ':' } > 1 && cleaned.contains(',')) {
                cleaned.split(',').map { it.trim() }.filter { it.isNotEmpty() }
            } else {
                listOf(cleaned)
            }
            for (seg in segments) {
                results.add(FlagInformationParser.parseParameterLine(seg))
            }
        }
        return results
    }

    /**
     * #23-#27 Parameter value type identification (Boolean, Integer, Float, String, Empty).
     */
    fun identifyParameterType(value: String): ParameterValueType {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return ParameterValueType.EMPTY
        val lower = trimmed.lowercase(Locale.ROOT)
        return when {
            lower == "true" || lower == "false" -> ParameterValueType.BOOLEAN
            INT_REGEX.matches(trimmed) -> ParameterValueType.INTEGER
            FLOAT_REGEX.matches(trimmed) -> ParameterValueType.FLOAT
            else -> ParameterValueType.STRING
        }
    }

    /**
     * #19 & #20 Reorder helpers for parameters and custom fields.
     */
    fun <T> moveListItem(list: List<T>, index: Int, delta: Int): List<T> {
        val target = index + delta
        if (index !in list.indices || target !in list.indices) return list
        val mutable = list.toMutableList()
        val item = mutable.removeAt(index)
        mutable.add(target, item)
        return mutable
    }

    /**
     * #22 Bulk parameter editing operations.
     */
    fun bulkUpdateParameters(
        parameters: List<FlagParameter>,
        selectedIds: Set<String>,
        newValue: String? = null,
        setSubFlagTag: Boolean? = null
    ): List<FlagParameter> {
        return parameters.map { p ->
            if (!selectedIds.contains(p.id)) p
            else p.copy(
                value = newValue ?: p.value,
                isSubFlag = setSubFlagTag ?: p.isSubFlag,
                rawText = ""
            )
        }
    }

    /**
     * #28 Original formatting restoration.
     */
    fun restoreOriginalFromRaw(item: ParsedFlagItem): ParsedFlagItem {
        if (item.rawPastedText.isBlank()) return item
        val reparsed = FlagInformationParser.parse(item.rawPastedText).firstOrNull()
        return reparsed?.copy(id = item.id) ?: item
    }

    /**
     * #29, #30, #31 Format item with preset or custom template (supporting custom fields).
     */
    fun formatWithPreset(
        item: ParsedFlagItem,
        preset: FlagInfoFormatPreset,
        customFields: List<CustomFlagField> = emptyList(),
        customTemplate: FlagInfoTemplate? = null
    ): String {
        if (customTemplate != null) {
            return formatWithTemplate(item, customFields, customTemplate)
        }
        return when (preset) {
            FlagInfoFormatPreset.STANDARD -> buildString {
                append(item.toStandardTextFormat())
                if (customFields.isNotEmpty()) {
                    appendLine()
                    customFields.forEach { appendLine("${it.label}: ${it.value}") }
                }
            }.trim()
            FlagInfoFormatPreset.COMPACT -> buildString {
                val app = inferApplicationName(item).ifBlank { "App" }
                append("[$app] ${item.universe.ifBlank { "unknown" }}")
                if (item.stableId.isNotBlank()) append(" (#${item.stableId})")
                if (item.appVersion.isNotBlank()) append(" • v${normalizeVersionFormat(item.appVersion)}")
                if (item.parameters.isNotEmpty()) {
                    append("\nParams: ")
                    append(item.parameters.joinToString(", ") { "${it.name}=${it.value}" })
                }
                if (item.useDescription.isNotBlank()) {
                    append("\nUse: ${item.useDescription.replace('\n', ' ').take(180)}")
                }
            }
            FlagInfoFormatPreset.DISCORD_MARKDOWN -> buildString {
                if (item.application.isNotBlank()) appendLine("**Application:** ${item.application}")
                if (item.universe.isNotBlank()) appendLine("**Universe:** `${item.universe}`")
                if (item.stableId.isNotBlank()) appendLine("**Stable Id:** `${item.stableId}`")
                if (item.parameters.isNotEmpty()) {
                    appendLine("**Parameters:**")
                    item.parameters.forEach { p ->
                        val tag = if (p.isSubFlag) " _(Sub Flag)_" else ""
                        appendLine("- `${p.name}: ${p.value}`$tag")
                    }
                }
                if (item.useDescription.isNotBlank()) appendLine("**Use:** ${item.useDescription}")
                if (item.appVersion.isNotBlank()) appendLine("**${item.versionLabel}:** ${item.appVersion}")
                customFields.forEach { appendLine("**${it.label}:** ${it.value}") }
            }.trim()
            FlagInfoFormatPreset.KEY_VALUE_FLAT -> buildString {
                if (item.application.isNotBlank()) appendLine("application=${item.application}")
                if (item.universe.isNotBlank()) appendLine("universe=${item.universe}")
                if (item.stableId.isNotBlank()) appendLine("stable_id=${item.stableId}")
                item.parameters.forEach { appendLine("param.${it.name}=${it.value}") }
                if (item.useDescription.isNotBlank()) appendLine("use=${item.useDescription.replace('\n', ' ')}")
                if (item.appVersion.isNotBlank()) appendLine("version=${item.appVersion}")
                customFields.forEach { appendLine("custom.${it.label}=${it.value}") }
            }.trim()
        }
    }

    fun formatWithTemplate(
        item: ParsedFlagItem,
        customFields: List<CustomFlagField>,
        template: FlagInfoTemplate
    ): String {
        val parts = ArrayList<String>()
        val hPrefix = if (template.boldHeaders) "**" else ""
        val hSuffix = if (template.boldHeaders) "**" else ""

        for (slot in template.fieldOrder) {
            when (slot) {
                "Application" -> if (item.application.isNotBlank() || template.includeEmptyFields) {
                    parts.add("${hPrefix}Application:$hSuffix ${item.application}")
                }
                "Universe" -> if (item.universe.isNotBlank() || template.includeEmptyFields) {
                    parts.add("${hPrefix}Universe:$hSuffix ${item.universe}")
                }
                "Stable Id" -> if (item.stableId.isNotBlank() || template.includeEmptyFields) {
                    parts.add("${hPrefix}Stable Id:$hSuffix ${item.stableId}")
                }
                "Parameters" -> if (item.parameters.isNotEmpty() || template.includeEmptyFields) {
                    val pText = buildString {
                        appendLine("${hPrefix}Parameters:$hSuffix")
                        item.parameters.forEach { appendLine(it.toFormattedString()) }
                    }.trim()
                    parts.add(pText)
                }
                "Use" -> if (item.useDescription.isNotBlank() || template.includeEmptyFields) {
                    parts.add("${hPrefix}Use:$hSuffix ${item.useDescription}")
                }
                "Version" -> if (item.appVersion.isNotBlank() || template.includeEmptyFields) {
                    val lbl = item.versionLabel.ifBlank { "Instagram Version" }
                    parts.add("${hPrefix}$lbl:$hSuffix ${item.appVersion}")
                }
                "Custom" -> if (customFields.isNotEmpty()) {
                    parts.add(customFields.joinToString("\n") { "${hPrefix}${it.label}:$hSuffix ${it.value}" })
                }
            }
        }
        return parts.joinToString("\n\n")
    }

    /**
     * #32 & #34 Side-by-side comparison of two parsed flags (also used for duplicate flag resolution).
     */
    fun compareTwoFlags(flagA: ParsedFlagItem, flagB: ParsedFlagItem): FlagInfoSideBySideComparison {
        val fields = listOf(
            FlagInfoFieldDiff("Application", flagA.application, flagB.application, flagA.application != flagB.application),
            FlagInfoFieldDiff("Universe", flagA.universe, flagB.universe, flagA.universe != flagB.universe),
            FlagInfoFieldDiff("Stable Id", flagA.stableId, flagB.stableId, flagA.stableId != flagB.stableId),
            FlagInfoFieldDiff("Use Description", flagA.useDescription, flagB.useDescription, flagA.useDescription != flagB.useDescription),
            FlagInfoFieldDiff("Version", flagA.appVersion, flagB.appVersion, flagA.appVersion != flagB.appVersion)
        )

        val mapA = flagA.parameters.associateBy { it.name }
        val mapB = flagB.parameters.associateBy { it.name }
        val allParamNames = (mapA.keys + mapB.keys).distinct()
        val pDiffs = allParamNames.map { pName ->
            val vA = mapA[pName]?.let { "${it.value}${if (it.isSubFlag) " (Sub Flag)" else ""}" } ?: "(missing)"
            val vB = mapB[pName]?.let { "${it.value}${if (it.isSubFlag) " (Sub Flag)" else ""}" } ?: "(missing)"
            FlagInfoFieldDiff(pName, vA, vB, vA != vB)
        }

        return FlagInfoSideBySideComparison(
            flagATitle = flagA.universe.ifBlank { "Flag A" },
            flagBTitle = flagB.universe.ifBlank { "Flag B" },
            fieldDiffs = fields,
            parameterDiffs = pDiffs
        )
    }

    /**
     * #33 Merge multiple parsed flags into one combined ParsedFlagItem.
     */
    fun mergeFlags(items: List<ParsedFlagItem>): ParsedFlagItem? {
        if (items.isEmpty()) return null
        val mergedParams = LinkedHashMap<String, FlagParameter>()
        items.forEach { item ->
            item.parameters.forEach { p ->
                val existing = mergedParams[p.name]
                if (existing == null || existing.value.isBlank()) {
                    mergedParams[p.name] = p
                }
            }
        }
        val first = items.first()
        val mergedUse = items.map { it.useDescription.trim() }.filter { it.isNotEmpty() }.distinct().joinToString("\n\n")
        return ParsedFlagItem(
            application = items.firstNotNullOfOrNull { it.application.takeIf { s -> s.isNotBlank() } } ?: "",
            universe = items.firstNotNullOfOrNull { it.universe.takeIf { s -> s.isNotBlank() } } ?: "",
            stableId = items.firstNotNullOfOrNull { it.stableId.takeIf { s -> s.isNotBlank() } } ?: "",
            parameters = mergedParams.values.toList(),
            useDescription = mergedUse,
            appVersion = items.lastOrNull { it.appVersion.isNotBlank() }?.appVersion ?: first.appVersion,
            versionLabel = items.firstNotNullOfOrNull { it.versionLabel.takeIf { s -> s.isNotBlank() } } ?: "Instagram Version",
            rawPastedText = items.joinToString("\n\n---\n\n") { it.rawPastedText }
        )
    }

    /**
     * #35 & #36 Application-wise & Version-wise flag grouping.
     */
    fun groupByApplication(flags: List<ParsedFlagItem>): Map<String, List<ParsedFlagItem>> {
        return flags.groupBy { inferApplicationName(it).ifBlank { "Unspecified App" } }
    }

    fun groupByVersion(flags: List<ParsedFlagItem>): Map<String, List<ParsedFlagItem>> {
        return flags.groupBy { normalizeVersionFormat(it.appVersion).ifBlank { "No Version" } }
    }

    /**
     * #37 Search within raw pasted information text.
     */
    fun searchInRawPastedText(rawText: String, query: String): List<FlagInfoTextSearchHit> {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty() || rawText.isBlank()) return emptyList()
        return rawText.lines().mapIndexedNotNull { idx, line ->
            if (line.lowercase(Locale.ROOT).contains(q)) {
                FlagInfoTextSearchHit(lineNumber = idx + 1, lineText = line.trim())
            } else null
        }
    }

    /**
     * #38 Copy selected fields together cleanly.
     */
    fun formatSelectedFields(
        item: ParsedFlagItem,
        selectedFields: Set<String>,
        customFields: List<CustomFlagField> = emptyList()
    ): String {
        val parts = ArrayList<String>()
        if (selectedFields.contains("Application") && item.application.isNotBlank()) {
            parts.add("Application: ${item.application}")
        }
        if (selectedFields.contains("Universe") && item.universe.isNotBlank()) {
            parts.add("Universe: ${item.universe}")
        }
        if (selectedFields.contains("Stable Id") && item.stableId.isNotBlank()) {
            parts.add("Stable Id: ${item.stableId}")
        }
        if (selectedFields.contains("Parameters") && item.parameters.isNotEmpty()) {
            parts.add("Parameters:\n" + item.parameters.joinToString("\n") { it.toFormattedString() })
        }
        if (selectedFields.contains("Use") && item.useDescription.isNotBlank()) {
            parts.add("Use: ${item.useDescription}")
        }
        if (selectedFields.contains("Version") && item.appVersion.isNotBlank()) {
            parts.add("${item.versionLabel.ifBlank { "Instagram Version" }}: ${item.appVersion}")
        }
        if (selectedFields.contains("Custom") && customFields.isNotEmpty()) {
            parts.add(customFields.joinToString("\n") { "${it.label}: ${it.value}" })
        }
        return parts.joinToString("\n\n")
    }

    /**
     * #39 & #40 Export selected flags as TXT / JSON.
     */
    fun exportFlagsAsTxt(flags: List<ParsedFlagItem>, divider: String = "---"): String {
        return flags.joinToString("\n\n$divider\n\n") { it.toStandardTextFormat() }
    }

    fun exportFlagsAsMarkdown(flags: List<ParsedFlagItem>): String {
        return flags.joinToString("\n\n---\n\n") { item ->
            formatWithPreset(item, FlagInfoFormatPreset.DISCORD_MARKDOWN)
        }
    }

    // --- #4, #5, #6 Local Custom Templates Persistence + Import/Export ---

    fun saveTemplates(context: Context, templates: List<FlagInfoTemplate>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val arr = JSONArray()
        templates.forEach { t ->
            arr.put(JSONObject().apply {
                put("id", t.id)
                put("name", t.name)
                put("fieldOrder", JSONArray(t.fieldOrder))
                put("divider", t.divider)
                put("boldHeaders", t.boldHeaders)
                put("includeEmptyFields", t.includeEmptyFields)
            })
        }
        prefs.edit().putString(KEY_TEMPLATES, arr.toString()).apply()
    }

    fun loadTemplates(context: Context): List<FlagInfoTemplate> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_TEMPLATES, null) ?: return emptyList()
        return parseTemplatesJson(raw)
    }

    fun exportTemplatesJson(templates: List<FlagInfoTemplate>): String {
        val arr = JSONArray()
        templates.forEach { t ->
            arr.put(JSONObject().apply {
                put("id", t.id)
                put("name", t.name)
                put("fieldOrder", JSONArray(t.fieldOrder))
                put("divider", t.divider)
                put("boldHeaders", t.boldHeaders)
                put("includeEmptyFields", t.includeEmptyFields)
            })
        }
        return arr.toString(2)
    }

    fun parseTemplatesJson(rawJson: String): List<FlagInfoTemplate> {
        return try {
            val arr = JSONArray(rawJson)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val orderArr = o.optJSONArray("fieldOrder")
                val order = if (orderArr != null) {
                    (0 until orderArr.length()).map { orderArr.getString(it) }
                } else {
                    listOf("Application", "Universe", "Stable Id", "Parameters", "Use", "Version", "Custom")
                }
                FlagInfoTemplate(
                    id = o.optString("id"),
                    name = o.optString("name", "Custom Template"),
                    fieldOrder = order,
                    divider = o.optString("divider", "---"),
                    boldHeaders = o.optBoolean("boldHeaders", false),
                    includeEmptyFields = o.optBoolean("includeEmptyFields", false)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
