package com.example.data.devoptions

import com.example.model.DevSearchResult
import com.example.model.DevSettingDef
import com.example.model.DevSettingFilter
import java.util.Locale

/**
 * Fast inverted-token search engine for all 2,180+ Developer Options settings.
 * Supports instant partial keyword matching, case-insensitive lookup across
 * title, description, category title, aliases, and technical setting IDs,
 * multi-filter chips, ranking scores, suggestions, and µs latency tracking.
 */
object DevOptionsSearchEngine {

    private data class IndexedEntry(
        val setting: DevSettingDef,
        val idLower: String,
        val titleLower: String,
        val descLower: String,
        val catTitleLower: String,
        val aliasesLower: String,
        val blobLower: String
    )

    @Volatile
    private var entries: List<IndexedEntry> = emptyList()

    @Volatile
    private var tokenIndex: Map<String, IntArray> = emptyMap()

    @Volatile
    var lastBuildDurationMs: Long = 0L
        private set

    @Volatile
    var totalTokens: Int = 0
        private set

    private val defaultSuggestions = listOf(
        "long press", "amoled", "logging", "cache", "json",
        "memory", "refresh rate", "privacy", "experimental",
        "backup", "contrast", "console", "benchmark", "safe mode"
    )

    private val tokenSplitRegex = Regex("[^a-z0-9]+")

    fun ensureIndexed() {
        if (entries.isEmpty()) rebuildIndex()
    }

    fun rebuildIndex(): Long {
        val startNs = System.nanoTime()
        val allSettings = DevOptionsRegistry.settings
        val list = ArrayList<IndexedEntry>(allSettings.size)
        val map = HashMap<String, MutableList<Int>>(4096)

        allSettings.forEachIndexed { idx, s ->
            val catTitle = DevOptionsRegistry.getCategory(s.categoryId)?.title.orEmpty()
            val idL = s.id.lowercase(Locale.ROOT)
            val titleL = s.title.lowercase(Locale.ROOT)
            val descL = s.description.lowercase(Locale.ROOT)
            val catL = catTitle.lowercase(Locale.ROOT)
            val aliasesL = s.aliases.joinToString(" ").lowercase(Locale.ROOT)
            val blob = "$idL $titleL $descL $catL $aliasesL ${s.effectScope.lowercase(Locale.ROOT)}"

            list.add(IndexedEntry(s, idL, titleL, descL, catL, aliasesL, blob))

            val uniqueTokens = HashSet<String>()
            blob.split(tokenSplitRegex).forEach { tok ->
                if (tok.length >= 2) uniqueTokens.add(tok)
            }
            for (tok in uniqueTokens) {
                map.getOrPut(tok) { ArrayList(4) }.add(idx)
            }
        }

        val frozen = HashMap<String, IntArray>(map.size)
        map.forEach { (k, v) -> frozen[k] = v.toIntArray() }

        entries = list
        tokenIndex = frozen
        totalTokens = frozen.size
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
        lastBuildDurationMs = elapsedMs
        return elapsedMs
    }

    fun search(
        query: String,
        filter: DevSettingFilter,
        selectedCategoryId: String?,
        currentValues: Map<String, String>,
        favorites: Set<String>,
        pinned: Set<String>,
        recentlyModified: List<String>,
        maxResults: Int = 250
    ): DevSearchResult {
        ensureIndexed()
        val startNs = System.nanoTime()
        val trimmed = query.trim()
        val lower = trimmed.lowercase(Locale.ROOT)
        val queryTerms = if (lower.isEmpty()) emptyList() else lower.split(Regex("\\s+")).filter { it.isNotBlank() }
        val recentSet = recentlyModified.toHashSet()

        fun passesFilter(s: DevSettingDef): Boolean {
            if (selectedCategoryId != null && s.categoryId != selectedCategoryId) return false
            return when (filter) {
                DevSettingFilter.ALL -> true
                DevSettingFilter.MODIFIED -> {
                    val cur = currentValues[s.id]
                    cur != null && cur != s.defaultValue
                }
                DevSettingFilter.FAVORITES -> favorites.contains(s.id)
                DevSettingFilter.PINNED -> pinned.contains(s.id)
                DevSettingFilter.RECENT -> recentSet.contains(s.id)
                DevSettingFilter.EXPERIMENTAL -> s.isExperimental
                DevSettingFilter.RESTART -> s.requiresRestart
                DevSettingFilter.UNSUPPORTED -> !s.isSupportedOnDevice
            }
        }

        val idxEntries = entries
        val scored = ArrayList<Pair<DevSettingDef, Int>>()
        val matchingCats = LinkedHashSet<String>()

        if (queryTerms.isEmpty()) {
            for (e in idxEntries) {
                if (passesFilter(e.setting)) {
                    scored.add(e.setting to 0)
                    matchingCats.add(e.setting.categoryId)
                }
            }
        } else {
            // Fast candidate narrowing when first token matches inverted index exactly
            val firstTerm = queryTerms.first()
            val exactBucket = tokenIndex[firstTerm]
            val candidates: Iterable<IndexedEntry> = if (exactBucket != null && exactBucket.size < idxEntries.size / 2) {
                exactBucket.map { idxEntries[it] }
            } else {
                idxEntries
            }

            for (e in candidates) {
                if (!passesFilter(e.setting)) continue
                var allHit = true
                var score = 0
                for (t in queryTerms) {
                    var hit = false
                    if (e.idLower == t || e.idLower.contains(t)) {
                        score += if (e.idLower == t) 120 else 60
                        hit = true
                    }
                    if (e.titleLower.startsWith(t)) {
                        score += 100
                        hit = true
                    } else if (e.titleLower.contains(t)) {
                        score += 75
                        hit = true
                    }
                    if (e.aliasesLower.contains(t)) {
                        score += 55
                        hit = true
                    }
                    if (e.catTitleLower.contains(t)) {
                        score += 40
                        hit = true
                    }
                    if (e.descLower.contains(t)) {
                        score += 20
                        hit = true
                    }
                    if (!hit) {
                        allHit = false
                        break
                    }
                }
                if (allHit) {
                    if (favorites.contains(e.setting.id)) score += 12
                    if (pinned.contains(e.setting.id)) score += 10
                    scored.add(e.setting to score)
                    matchingCats.add(e.setting.categoryId)
                }
            }

            // Fuzzy fallback on zero hits for minor typos
            if (scored.isEmpty() && lower.length >= 3) {
                for (e in idxEntries) {
                    if (!passesFilter(e.setting)) continue
                    if (isSubsequenceMatch(lower, e.titleLower) || isSubsequenceMatch(lower, e.idLower)) {
                        scored.add(e.setting to 10)
                        matchingCats.add(e.setting.categoryId)
                    }
                }
            }

            scored.sortWith(compareByDescending<Pair<DevSettingDef, Int>> { it.second }.thenBy { it.first.title })
        }

        val elapsedUs = (System.nanoTime() - startNs) / 1_000L
        val suggestions = if (trimmed.isEmpty()) {
            defaultSuggestions.take(8)
        } else {
            buildSuggestions(lower)
        }

        return DevSearchResult(
            query = trimmed,
            items = scored.take(maxResults.coerceAtLeast(10)).map { it.first },
            totalMatches = scored.size,
            executionTimeMicros = elapsedUs,
            suggestions = suggestions,
            matchingCategoryIds = matchingCats
        )
    }

    private fun buildSuggestions(lowerQuery: String): List<String> {
        val out = LinkedHashSet<String>()
        defaultSuggestions.filter { it.contains(lowerQuery) && it != lowerQuery }.forEach { out.add(it) }
        if (out.size < 6) {
            for (tok in tokenIndex.keys) {
                if (tok.startsWith(lowerQuery) && tok != lowerQuery && tok.length <= 18) {
                    out.add(tok)
                    if (out.size >= 6) break
                }
            }
        }
        return out.take(6)
    }

    private fun isSubsequenceMatch(needle: String, haystack: String): Boolean {
        var ni = 0
        var hi = 0
        while (ni < needle.length && hi < haystack.length) {
            if (needle[ni] == haystack[hi]) ni++
            hi++
        }
        return ni == needle.length
    }
}
