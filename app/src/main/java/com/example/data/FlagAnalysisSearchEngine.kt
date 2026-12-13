package com.example.data

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.example.model.AnalyzedSubFlag
import com.example.model.AnalyzedUniversalFlag
import com.example.model.FlagAnalysisDisplayItem
import com.example.model.FlagAnalysisFilter
import com.example.model.FlagAnalysisMatchKind
import com.example.model.FlagAnalysisSearchMode
import com.example.model.ModifiedStateFilter
import com.example.model.OriginalStateFilter
import java.util.Locale

/**
 * High-performance off-Main search & filter engine for Flag Analysis.
 *
 * Fixes the sub-flag search bug so searching for an individual sub-flag displays
 * ONLY the matching sub-flag(s) while keeping the parent Universal Flag visible,
 * and distinguishes Parent Match, Sub-Flag Match, and Parent + Sub Match.
 */
object FlagAnalysisSearchEngine {

    fun normalizeTokenText(raw: String): String {
        if (raw.isEmpty()) return ""
        val sb = StringBuilder(raw.length)
        var prevSpace = false
        for (ch in raw.lowercase(Locale.ROOT)) {
            val mapped = if (ch == '_' || ch == '-' || ch == '.' || ch == '/') ' ' else ch
            if (mapped.isWhitespace()) {
                if (!prevSpace && sb.isNotEmpty()) {
                    sb.append(' ')
                    prevSpace = true
                }
            } else {
                sb.append(mapped)
                prevSpace = false
            }
        }
        if (sb.isNotEmpty() && sb[sb.length - 1] == ' ') sb.setLength(sb.length - 1)
        return sb.toString()
    }

    fun matchesField(
        rawValue: String,
        rawQuery: String,
        normalizedQuery: String,
        queryTokens: List<String>,
        searchMode: FlagAnalysisSearchMode
    ): Boolean {
        if (rawQuery.isEmpty()) return true
        val lowerVal = rawValue.lowercase(Locale.ROOT)
        val normVal = normalizeTokenText(rawValue)

        return when (searchMode) {
            FlagAnalysisSearchMode.EXACT -> {
                lowerVal == rawQuery || (normalizedQuery.isNotEmpty() && normVal == normalizedQuery)
            }
            FlagAnalysisSearchMode.PREFIX -> {
                lowerVal.startsWith(rawQuery) || (normalizedQuery.isNotEmpty() && normVal.startsWith(normalizedQuery))
            }
            FlagAnalysisSearchMode.SUFFIX -> {
                lowerVal.endsWith(rawQuery) || (normalizedQuery.isNotEmpty() && normVal.endsWith(normalizedQuery))
            }
            FlagAnalysisSearchMode.PARTIAL -> {
                if (lowerVal.contains(rawQuery)) return true
                if (normalizedQuery.isNotEmpty() && normVal.contains(normalizedQuery)) return true
                if (queryTokens.size > 1) {
                    queryTokens.all { tok -> lowerVal.contains(tok) || normVal.contains(tok) }
                } else false
            }
        }
    }

    fun filterAndClassifyFlags(
        flags: List<AnalyzedUniversalFlag>,
        query: String,
        filter: FlagAnalysisFilter = FlagAnalysisFilter.ALL,
        origFilter: OriginalStateFilter = OriginalStateFilter.ANY,
        modFilter: ModifiedStateFilter = ModifiedStateFilter.ANY,
        searchMode: FlagAnalysisSearchMode = FlagAnalysisSearchMode.PARTIAL,
        subFlagsOnlySearch: Boolean = false,
        mappedOnly: Boolean = false,
        selectedOnly: Boolean = false,
        selectedSubKeys: Set<String> = emptySet()
    ): List<FlagAnalysisDisplayItem> {
        val rawQuery = query.trim().lowercase(Locale.ROOT)
        val normalizedQuery = normalizeTokenText(rawQuery)
        val queryTokens = if (normalizedQuery.isEmpty()) emptyList() else normalizedQuery.split(' ').filter { it.isNotEmpty() }
        val hasQuery = rawQuery.isNotEmpty()

        val result = ArrayList<FlagAnalysisDisplayItem>(if (hasQuery) minOf(flags.size, 256) else flags.size)

        for (uFlag in flags) {
            if (mappedOnly && uFlag.isUnknown) continue
            if (!FlagAnalysisAdvancedEngine.matchesOriginalAndModifiedFilters(uFlag, origFilter, modFilter)) continue

            // 1. State filter on sub-flags first (so counts and visible sub-flags stay consistent)
            val stateFilteredSubs = when (filter) {
                FlagAnalysisFilter.ALL -> if (mappedOnly) uFlag.subFlags.filter { !it.isUnknown } else uFlag.subFlags
                FlagAnalysisFilter.ENABLED -> uFlag.subFlags.filter { it.isEnabled && (!mappedOnly || !it.isUnknown) }
                FlagAnalysisFilter.DISABLED -> uFlag.subFlags.filter { !it.isEnabled && (!mappedOnly || !it.isUnknown) }
                FlagAnalysisFilter.MODIFIED -> uFlag.subFlags.filter { it.isModified && (!mappedOnly || !it.isUnknown) }
                FlagAnalysisFilter.UNKNOWN -> uFlag.subFlags.filter { it.isUnknown || uFlag.isUnknown }
            }.let { list ->
                if (selectedOnly) {
                    list.filter { selectedSubKeys.contains("${uFlag.code}::${it.subCode}") }
                } else list
            }

            if (stateFilteredSubs.isEmpty() && !(filter == FlagAnalysisFilter.UNKNOWN && uFlag.isUnknown && !selectedOnly && !mappedOnly)) {
                continue
            }

            if (!hasQuery) {
                result.add(
                    FlagAnalysisDisplayItem(
                        flag = if (stateFilteredSubs === uFlag.subFlags) uFlag else uFlag.copy(subFlags = stateFilteredSubs),
                        matchKind = FlagAnalysisMatchKind.NONE,
                        matchingSubCodes = emptySet(),
                        totalStateFilteredSubCount = stateFilteredSubs.size
                    )
                )
                continue
            }

            val parentMatches = !subFlagsOnlySearch && (
                matchesField(uFlag.name, rawQuery, normalizedQuery, queryTokens, searchMode) ||
                    matchesField(uFlag.code, rawQuery, normalizedQuery, queryTokens, searchMode)
                )
            val categoryMatches = !subFlagsOnlySearch && searchMode == FlagAnalysisSearchMode.PARTIAL &&
                matchesField(uFlag.category, rawQuery, normalizedQuery, queryTokens, searchMode)

            val matchingSubs = ArrayList<AnalyzedSubFlag>()
            val matchingSubCodes = HashSet<String>()
            for (sub in stateFilteredSubs) {
                val subHit = matchesField(sub.name, rawQuery, normalizedQuery, queryTokens, searchMode) ||
                    matchesField(sub.subCode, rawQuery, normalizedQuery, queryTokens, searchMode)
                if (subHit) {
                    matchingSubs.add(sub)
                    matchingSubCodes.add(sub.subCode)
                }
            }

            when {
                // Sub-flag match (either subFlagsOnlySearch is enabled OR parent didn't match)
                matchingSubs.isNotEmpty() && (!parentMatches && !categoryMatches || subFlagsOnlySearch) -> {
                    result.add(
                        FlagAnalysisDisplayItem(
                            flag = uFlag.copy(subFlags = matchingSubs),
                            matchKind = FlagAnalysisMatchKind.SUBFLAG_MATCH,
                            matchingSubCodes = matchingSubCodes,
                            totalStateFilteredSubCount = stateFilteredSubs.size
                        )
                    )
                }
                // Both parent AND one or more sub-flags match independently
                parentMatches && matchingSubs.isNotEmpty() -> {
                    val orderedSubs = if (matchingSubs.size == stateFilteredSubs.size) {
                        stateFilteredSubs
                    } else {
                        matchingSubs + stateFilteredSubs.filterNot { matchingSubCodes.contains(it.subCode) }
                    }
                    result.add(
                        FlagAnalysisDisplayItem(
                            flag = uFlag.copy(subFlags = orderedSubs),
                            matchKind = FlagAnalysisMatchKind.BOTH_PARENT_AND_SUB,
                            matchingSubCodes = matchingSubCodes,
                            totalStateFilteredSubCount = stateFilteredSubs.size
                        )
                    )
                }
                // Parent Universal Flag matched (show parent + its included sub-flags)
                parentMatches -> {
                    result.add(
                        FlagAnalysisDisplayItem(
                            flag = if (stateFilteredSubs === uFlag.subFlags) uFlag else uFlag.copy(subFlags = stateFilteredSubs),
                            matchKind = FlagAnalysisMatchKind.PARENT_MATCH,
                            matchingSubCodes = emptySet(),
                            totalStateFilteredSubCount = stateFilteredSubs.size
                        )
                    )
                }
                // Category name matched
                categoryMatches -> {
                    result.add(
                        FlagAnalysisDisplayItem(
                            flag = if (stateFilteredSubs === uFlag.subFlags) uFlag else uFlag.copy(subFlags = stateFilteredSubs),
                            matchKind = FlagAnalysisMatchKind.CATEGORY_MATCH,
                            matchingSubCodes = emptySet(),
                            totalStateFilteredSubCount = stateFilteredSubs.size
                        )
                    )
                }
            }
        }
        return result
    }

    /**
     * Highlights matching tokens/substrings in Compose text without expensive regex allocations.
     */
    fun buildHighlightedAnnotatedString(
        text: String,
        query: String,
        highlightBackground: Color,
        highlightForeground: Color
    ): AnnotatedString {
        val raw = query.trim()
        if (raw.isEmpty() || text.isEmpty()) return AnnotatedString(text)
        val tokens = normalizeTokenText(raw).split(' ').filter { it.length >= 2 }
            .ifEmpty { listOf(raw.lowercase(Locale.ROOT)) }

        val lowerText = text.lowercase(Locale.ROOT)
        return buildAnnotatedString {
            append(text)
            for (tok in tokens) {
                var startIdx = 0
                while (startIdx < lowerText.length) {
                    val found = lowerText.indexOf(tok, startIndex = startIdx)
                    if (found < 0) break
                    addStyle(
                        style = SpanStyle(
                            background = highlightBackground,
                            color = highlightForeground,
                            fontWeight = FontWeight.Bold
                        ),
                        start = found,
                        end = (found + tok.length).coerceAtMost(text.length)
                    )
                    startIdx = found + tok.length
                }
            }
        }
    }

    /**
     * Updates an individual sub-flag's raw/boolean value cleanly.
     */
    fun updateSubFlagValue(
        flags: List<AnalyzedUniversalFlag>,
        universalCode: String,
        subCode: String,
        newRawValue: String
    ): List<AnalyzedUniversalFlag> {
        val trimmed = newRawValue.trim()
        val parsedBool = when {
            trimmed.equals("true", ignoreCase = true) -> true
            trimmed.equals("false", ignoreCase = true) -> false
            else -> null
        }
        return flags.map { uFlag ->
            if (uFlag.code != universalCode) uFlag
            else uFlag.copy(
                subFlags = uFlag.subFlags.map { sub ->
                    if (sub.subCode != subCode) sub
                    else {
                        val updatedRaw = if (sub.rawEntryString.contains(": :")) {
                            val prefix = sub.rawEntryString.substringBefore(": :")
                            "$prefix: :$trimmed"
                        } else {
                            "$subCode: :$trimmed"
                        }
                        if (parsedBool != null) {
                            sub.copy(
                                isBooleanValue = true,
                                isEnabled = parsedBool,
                                rawEntryString = updatedRaw
                            )
                        } else {
                            sub.copy(
                                isBooleanValue = false,
                                rawEntryString = updatedRaw
                            )
                        }
                    }
                }
            )
        }
    }
}
