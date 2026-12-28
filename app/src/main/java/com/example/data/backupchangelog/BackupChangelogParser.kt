package com.example.data.backupchangelog

import android.content.Context
import com.example.model.BackupChangelogDefaults
import com.example.model.ChangelogCategoryGroup
import com.example.model.ChangelogSuggestion
import com.example.model.ParsedChangelogDatabase
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Dual-format parser for Askxtylishh-changelogs.json.
 * Supports:
 * 1) Structured JSON schema (`categories: [ { name, suggestions: [ { id, title, description } ] } ]`)
 * 2) Plain-text heading + `- bullet` format (like the original uploaded file)
 *
 * Preserves original wording verbatim, ignores empty lines and decorative separators,
 * flags duplicates accurately, and skips malformed entries without crashing.
 */
object BackupChangelogParser {

    @Volatile
    private var cachedBundledDb: ParsedChangelogDatabase? = null

    private val DECORATIVE_LINE_REGEX = Regex("""^[-_=*#~\s]{3,}$""")

    fun loadBundledDatabase(context: Context, forceReload: Boolean = false): ParsedChangelogDatabase {
        if (!forceReload) {
            cachedBundledDb?.let { return it }
        }
        val raw = runCatching {
            context.assets.open(BackupChangelogDefaults.BUNDLED_ASSET_NAME)
                .bufferedReader(Charsets.UTF_8)
                .use { it.readText() }
        }.getOrElse { "" }

        val parsed = parse(raw, BackupChangelogDefaults.BUNDLED_ASSET_NAME)
        cachedBundledDb = parsed
        return parsed
    }

    fun clearCache() {
        cachedBundledDb = null
    }

    fun parse(rawContent: String, sourceName: String = BackupChangelogDefaults.BUNDLED_ASSET_NAME): ParsedChangelogDatabase {
        val trimmed = rawContent.trim()
        if (trimmed.isEmpty()) {
            return ParsedChangelogDatabase(
                schemaVersion = BackupChangelogDefaults.DATABASE_SCHEMA_VERSION,
                sourceName = sourceName,
                title = "INSTAGRAM COMPLETE CHANGELOG",
                formatDetected = "EMPTY",
                categories = emptyList(),
                duplicateCount = 0,
                skippedMalformedLines = 0,
                totalSuggestions = 0
            )
        }
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            val jsonResult = runCatching { parseStructuredJson(trimmed, sourceName) }.getOrNull()
            if (jsonResult != null && jsonResult.categories.isNotEmpty()) {
                return jsonResult
            }
        }
        return parsePlainText(rawContent, sourceName)
    }

    fun parseStructuredJson(jsonText: String, sourceName: String): ParsedChangelogDatabase {
        val categories = mutableListOf<ChangelogCategoryGroup>()
        val seenGlobal = mutableSetOf<String>()
        var duplicateCount = 0
        var skippedMalformed = 0
        var title = "INSTAGRAM COMPLETE CHANGELOG"
        var schemaVersion = BackupChangelogDefaults.DATABASE_SCHEMA_VERSION

        val rootArray: JSONArray? = if (jsonText.trimStart().startsWith("[")) {
            JSONArray(jsonText)
        } else {
            val root = JSONObject(jsonText)
            title = root.optString("title").takeIf { it.isNotBlank() } ?: title
            schemaVersion = root.optInt("schemaVersion", schemaVersion)
            root.optJSONArray("categories")
        }

        if (rootArray != null) {
            for (i in 0 until rootArray.length()) {
                val catObj = rootArray.optJSONObject(i)
                if (catObj == null) {
                    skippedMalformed++
                    continue
                }
                val catName = catObj.optString("name").trim()
                if (catName.isEmpty()) {
                    skippedMalformed++
                    continue
                }
                val arr = catObj.optJSONArray("suggestions") ?: JSONArray()
                val items = mutableListOf<ChangelogSuggestion>()
                for (j in 0 until arr.length()) {
                    val itemObj = arr.optJSONObject(j)
                    val rawTitle: String
                    val rawDesc: String
                    val rawId: String
                    val explicitDup: Boolean
                    when {
                        itemObj != null -> {
                            rawTitle = itemObj.optString("title").trim()
                            rawDesc = itemObj.optString("description").trim()
                            rawId = itemObj.optString("id").trim()
                                .ifEmpty { "${slugify(catName)}_${(items.size + 1).toString().padStart(3, '0')}" }
                            explicitDup = itemObj.optBoolean("isDuplicateInSource", false)
                        }
                        else -> {
                            val strVal = arr.optString(j).trim()
                            if (strVal.isEmpty()) {
                                skippedMalformed++
                                continue
                            }
                            rawTitle = strVal
                            rawDesc = ""
                            rawId = "${slugify(catName)}_${(items.size + 1).toString().padStart(3, '0')}"
                            explicitDup = false
                        }
                    }
                    if (rawTitle.isEmpty()) {
                        skippedMalformed++
                        continue
                    }
                    val norm = rawTitle.lowercase(Locale.ROOT)
                    val isDup = explicitDup || !seenGlobal.add(norm)
                    if (isDup) duplicateCount++
                    items.add(
                        ChangelogSuggestion(
                            id = rawId,
                            category = catName,
                            title = rawTitle,
                            description = rawDesc,
                            isCustom = false,
                            isDuplicateInSource = isDup
                        )
                    )
                }
                categories.add(
                    ChangelogCategoryGroup(
                        name = catName,
                        suggestions = items,
                        isCustom = false,
                        isBundled = true
                    )
                )
            }
        }

        val total = categories.sumOf { it.suggestions.size }
        return ParsedChangelogDatabase(
            schemaVersion = schemaVersion,
            sourceName = sourceName,
            title = title,
            formatDetected = "JSON",
            categories = categories,
            duplicateCount = duplicateCount,
            skippedMalformedLines = skippedMalformed,
            totalSuggestions = total
        )
    }

    fun parsePlainText(rawText: String, sourceName: String): ParsedChangelogDatabase {
        val lines = rawText.lines()
        val buckets = linkedMapOf<String, MutableList<ChangelogSuggestion>>()
        val seenGlobal = mutableSetOf<String>()
        var duplicateCount = 0
        var skippedMalformed = 0
        var title = "INSTAGRAM COMPLETE CHANGELOG"
        var currentCategory: String? = null

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isEmpty() || DECORATIVE_LINE_REGEX.matches(line)) {
                continue
            }
            val bulletContent = when {
                line.startsWith("- ") -> line.substring(2).trim()
                line.startsWith("• ") -> line.substring(2).trim()
                line.startsWith("* ") -> line.substring(2).trim()
                line == "-" || line == "•" || line == "*" -> {
                    skippedMalformed++
                    continue
                }
                else -> null
            }
            if (bulletContent != null) {
                if (bulletContent.isEmpty()) {
                    skippedMalformed++
                    continue
                }
                val catName = currentCategory ?: "OTHER".also { currentCategory = it }
                val list = buckets.getOrPut(catName) { mutableListOf() }
                val norm = bulletContent.lowercase(Locale.ROOT)
                val isDup = !seenGlobal.add(norm)
                if (isDup) duplicateCount++
                val sid = "${slugify(catName)}_${(list.size + 1).toString().padStart(3, '0')}"
                list.add(
                    ChangelogSuggestion(
                        id = sid,
                        category = catName,
                        title = bulletContent,
                        description = "",
                        isCustom = false,
                        isDuplicateInSource = isDup
                    )
                )
            } else if (line.equals("INSTAGRAM COMPLETE CHANGELOG", ignoreCase = true) && currentCategory == null) {
                title = line
            } else {
                // Treat standalone non-bullet line as a category heading
                currentCategory = line
                buckets.getOrPut(line) { mutableListOf() }
            }
        }

        val categories = buckets.map { (name, items) ->
            ChangelogCategoryGroup(
                name = name,
                suggestions = items,
                isCustom = false,
                isBundled = true
            )
        }
        val total = categories.sumOf { it.suggestions.size }
        return ParsedChangelogDatabase(
            schemaVersion = BackupChangelogDefaults.DATABASE_SCHEMA_VERSION,
            sourceName = sourceName,
            title = title,
            formatDetected = "PLAIN_TEXT",
            categories = categories,
            duplicateCount = duplicateCount,
            skippedMalformedLines = skippedMalformed,
            totalSuggestions = total
        )
    }

    /**
     * Merges bundled categories, custom categories, custom suggestions, and deduplicated
     * MetaConfig directory categories without duplicating category names.
     */
    fun buildUnifiedCategories(
        bundled: ParsedChangelogDatabase,
        customSuggestions: List<ChangelogSuggestion>,
        customCategories: List<String>,
        includeMetaConfigCatalog: Boolean = true
    ): List<ChangelogCategoryGroup> {
        val byNormName = linkedMapOf<String, ChangelogCategoryGroup>()

        for (cat in bundled.categories) {
            byNormName[normalizeCategoryKey(cat.name)] = cat
        }

        for (customCat in customCategories) {
            val trimmed = customCat.trim()
            if (trimmed.isEmpty()) continue
            val key = normalizeCategoryKey(trimmed)
            if (key !in byNormName) {
                byNormName[key] = ChangelogCategoryGroup(
                    name = trimmed,
                    suggestions = emptyList(),
                    isCustom = true,
                    isBundled = false
                )
            }
        }

        for (sug in customSuggestions) {
            val key = normalizeCategoryKey(sug.category)
            val existing = byNormName[key]
            if (existing != null) {
                byNormName[key] = existing.copy(suggestions = existing.suggestions + sug)
            } else {
                byNormName[key] = ChangelogCategoryGroup(
                    name = sug.category.trim().ifEmpty { "OTHER" },
                    suggestions = listOf(sug),
                    isCustom = true,
                    isBundled = false
                )
            }
        }

        if (includeMetaConfigCatalog) {
            for (extra in BackupChangelogDefaults.EXTRA_METACONFIG_CATEGORIES) {
                val key = normalizeCategoryKey(extra)
                if (key !in byNormName) {
                    byNormName[key] = ChangelogCategoryGroup(
                        name = extra,
                        suggestions = emptyList(),
                        isCustom = false,
                        isBundled = false
                    )
                }
            }
        }

        return byNormName.values.toList()
    }

    fun normalizeCategoryKey(name: String): String =
        name.trim().replace(Regex("\\s+"), " ").lowercase(Locale.ROOT)

    fun slugify(text: String): String =
        text.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "_").trim('_').take(40).ifEmpty { "item" }
}
