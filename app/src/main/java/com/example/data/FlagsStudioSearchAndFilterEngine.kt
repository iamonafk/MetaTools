package com.example.data

import com.example.model.*
import java.util.Locale

/**
 * High-performance off-Main Search, Filter, Sort, and Bulk-Targeting engine for Flags Studio.
 *
 * Strictly enforces Part 5 context-aware search:
 * - Universal Flag matches preserve the parent and display its included Sub-Flags.
 * - Individual Sub-Flag matches keep the parent Universal Flag visible and show ONLY matching Sub-Flags,
 *   hiding unrelated Sub-Flags across every category.
 */
object FlagsStudioSearchAndFilterEngine {

    fun normalizeTokensText(raw: String): String {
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

    fun matchText(
        value: String,
        rawQueryLower: String,
        normQuery: String,
        queryTokens: List<String>,
        searchMode: FlagsSearchMode,
        compiledRegex: Regex?
    ): Boolean {
        if (rawQueryLower.isEmpty()) return true
        if (searchMode == FlagsSearchMode.REGEX) {
            return compiledRegex?.containsMatchIn(value) == true
        }
        val lower = value.lowercase(Locale.ROOT)
        val norm = normalizeTokensText(value)
        return when (searchMode) {
            FlagsSearchMode.EXACT -> lower == rawQueryLower || (normQuery.isNotEmpty() && norm == normQuery)
            FlagsSearchMode.PREFIX -> lower.startsWith(rawQueryLower) || (normQuery.isNotEmpty() && norm.startsWith(normQuery))
            FlagsSearchMode.SUFFIX -> lower.endsWith(rawQueryLower) || (normQuery.isNotEmpty() && norm.endsWith(normQuery))
            else -> {
                if (lower.contains(rawQueryLower)) return true
                if (normQuery.isNotEmpty() && norm.contains(normQuery)) return true
                if (queryTokens.size > 1) {
                    queryTokens.all { tok -> lower.contains(tok) || norm.contains(tok) }
                } else false
            }
        }
    }

    /**
     * Evaluates search, filter, scope, category, and sorting across up to 50,000+ Universal Flags.
     * Materializes [UniversalFlagRuntimeView] only for matching entries, keeping allocations minimal.
     */
    fun queryAndFilter(
        allFlags: List<UniversalFlag>,
        query: String,
        searchMode: FlagsSearchMode,
        searchScope: FlagsSearchScope,
        filterMode: FlagsFilterMode,
        sortMode: FlagsSortMode,
        categoryFilter: String?,
        baselineMap: Map<String, Map<String, BaselineSubParam>>,
        workingEdits: Map<String, WorkingSubEdit>,
        favoriteUniversalCodes: Set<String>,
        favoriteSubKeys: Set<String>,
        pinnedCodes: Set<String>,
        favoriteLabels: Map<String, String>,
        favoriteNotes: Map<String, String>,
        categoryOverrides: Map<String, String>,
        customCategoryOrder: List<String>,
        selectedUniversalCodes: Set<String>,
        selectedSubKeys: Set<String>,
        newFlagCodes: Set<String>,
        removedFlagCodes: Set<String>,
        updatedFlagCodes: Set<String>,
        newSubKeys: Set<String>,
        removedSubKeys: Set<String>,
        updatedSubKeys: Set<String>,
        maxMaterialize: Int = 500,
        universalProvenanceMap: Map<String, BackupProvenanceRecord> = emptyMap(),
        subProvenanceMap: Map<String, BackupProvenanceRecord> = emptyMap(),
        backupSessionsById: Map<String, BackupImportSession> = emptyMap(),
        activeBackupSessionIdFilter: String? = null
    ): FlagsStudioComputedView {
        val trimmedQuery = query.trim()
        val rawLower = trimmedQuery.lowercase(Locale.ROOT)
        val normQuery = normalizeTokensText(rawLower)
        val queryTokens = if (normQuery.isEmpty()) emptyList() else normQuery.split(' ').filter { it.isNotEmpty() }

        var compiledRegex: Regex? = null
        var regexError: String? = null
        if (searchMode == FlagsSearchMode.REGEX && trimmedQuery.isNotEmpty()) {
            try {
                compiledRegex = Regex(trimmedQuery, RegexOption.IGNORE_CASE)
            } catch (e: Exception) {
                regexError = e.localizedMessage ?: "Invalid regular expression"
                return FlagsStudioComputedView(
                    isFilteredOrSorted = true,
                    regexError = regexError
                )
            }
        }

        val hasQuery = trimmedQuery.isNotEmpty()
        val isFiltered = hasQuery ||
            filterMode != FlagsFilterMode.ALL ||
            searchScope != FlagsSearchScope.ALL_FLAGS ||
            sortMode != FlagsSortMode.DEFAULT_MAPPING ||
            activeBackupSessionIdFilter != null ||
            (!categoryFilter.isNullOrBlank() && categoryFilter != "See All Flags")

        // Build per-universal modification quick lookup from sparse workingEdits (O(edits) instead of O(50k))
        val modifiedUniversalLookup = HashMap<String, Pair<Long, Int>>(workingEdits.size)
        for (edit in workingEdits.values) {
            val prev = modifiedUniversalLookup[edit.universalCode]
            if (prev == null) {
                modifiedUniversalLookup[edit.universalCode] = edit.lastModifiedAt to edit.modificationCount
            } else {
                modifiedUniversalLookup[edit.universalCode] = maxOf(prev.first, edit.lastModifiedAt) to (prev.second + edit.modificationCount)
            }
        }

        val matchedCandidates = ArrayList<UniversalFlagRuntimeView>(minOf(allFlags.size, 256))
        var totalMatches = 0
        var totalMatchedSubs = 0

        for (uFlag in allFlags) {
            val effCat = categoryOverrides[uFlag.code] ?: uFlag.category
            if (!categoryFilter.isNullOrBlank() && categoryFilter != "See All Flags" && effCat != categoryFilter) {
                continue
            }

            // Scope pre-filter
            val anyFavSub = uFlag.subFlags.any { favoriteSubKeys.contains(FlagsStudioEngine.compositeKey(uFlag.code, it.code)) }
            val isFav = favoriteUniversalCodes.contains(uFlag.code) || anyFavSub
            val isMod = modifiedUniversalLookup.containsKey(uFlag.code)
            val isSel = selectedUniversalCodes.contains(uFlag.code) ||
                uFlag.subFlags.any { selectedSubKeys.contains(FlagsStudioEngine.compositeKey(uFlag.code, it.code)) }

            when (searchScope) {
                FlagsSearchScope.FAVORITES -> if (!isFav) continue
                FlagsSearchScope.RECENTLY_MODIFIED -> if (!isMod) continue
                FlagsSearchScope.SELECTED -> if (!isSel) continue
                FlagsSearchScope.ALL_FLAGS -> Unit
            }

            if (!activeBackupSessionIdFilter.isNullOrBlank()) {
                val uSess = universalProvenanceMap[uFlag.code]?.importSessionId
                val anySubSess = uFlag.subFlags.any {
                    subProvenanceMap[FlagsStudioEngine.compositeKey(uFlag.code, it.code)]?.importSessionId == activeBackupSessionIdFilter
                }
                if (uSess != activeBackupSessionIdFilter && !anySubSess) continue
            }

            // Quick filter pre-check before building sub-flag views
            if (!passesFilterQuickCheck(
                    uFlag = uFlag,
                    filterMode = filterMode,
                    isFav = isFav,
                    isMod = isMod,
                    newFlagCodes = newFlagCodes,
                    removedFlagCodes = removedFlagCodes,
                    updatedFlagCodes = updatedFlagCodes,
                    baselineMap = baselineMap,
                    workingEdits = workingEdits,
                    universalProvenanceMap = universalProvenanceMap
                )
            ) {
                continue
            }

            if (!hasQuery) {
                val needDetailed = filterMode != FlagsFilterMode.ALL
                val needMaterialize = matchedCandidates.size < maxMaterialize || sortMode != FlagsSortMode.DEFAULT_MAPPING
                if (needDetailed || needMaterialize) {
                    val view = FlagsStudioEngine.buildUniversalRuntimeView(
                        flag = uFlag,
                        baselineMap = baselineMap,
                        workingEdits = workingEdits,
                        favoriteUniversalCodes = favoriteUniversalCodes,
                        favoriteSubKeys = favoriteSubKeys,
                        pinnedCodes = pinnedCodes,
                        favoriteLabels = favoriteLabels,
                        favoriteNotes = favoriteNotes,
                        categoryOverrides = categoryOverrides,
                        newFlagCodes = newFlagCodes,
                        removedFlagCodes = removedFlagCodes,
                        updatedFlagCodes = updatedFlagCodes,
                        newSubKeys = newSubKeys,
                        removedSubKeys = removedSubKeys,
                        updatedSubKeys = updatedSubKeys,
                        universalProvenanceMap = universalProvenanceMap,
                        subProvenanceMap = subProvenanceMap,
                        backupSessionsById = backupSessionsById
                    )
                    if (passesDetailedFilter(view, filterMode)) {
                        totalMatches++
                        totalMatchedSubs += uFlag.subFlags.size
                        if (needMaterialize) matchedCandidates.add(view)
                    }
                } else {
                    totalMatches++
                    totalMatchedSubs += uFlag.subFlags.size
                }
                continue
            }

            // Evaluate query against Universal & Sub-Flags according to SearchMode
            val parentNameHit = when (searchMode) {
                FlagsSearchMode.UNIVERSAL_NAME ->
                    matchText(uFlag.name, rawLower, normQuery, queryTokens, FlagsSearchMode.CONTAINS, compiledRegex)
                FlagsSearchMode.STABLE_ID ->
                    matchText(uFlag.code, rawLower, normQuery, queryTokens, FlagsSearchMode.CONTAINS, compiledRegex)
                FlagsSearchMode.CATEGORY ->
                    matchText(effCat, rawLower, normQuery, queryTokens, FlagsSearchMode.CONTAINS, compiledRegex)
                FlagsSearchMode.SUBFLAG_NAME, FlagsSearchMode.SUBFLAG_CODE,
                FlagsSearchMode.SUBFLAG_VALUE, FlagsSearchMode.DATA_TYPE -> false
                else ->
                    matchText(uFlag.name, rawLower, normQuery, queryTokens, searchMode, compiledRegex) ||
                        matchText(uFlag.code, rawLower, normQuery, queryTokens, searchMode, compiledRegex) ||
                        (searchMode == FlagsSearchMode.GLOBAL && matchText(effCat, rawLower, normQuery, queryTokens, FlagsSearchMode.CONTAINS, compiledRegex))
            }

            val baseSubs = baselineMap[uFlag.code]
            val matchingSubCodes = HashSet<String>()
            for (sf in uFlag.subFlags) {
                val comp = FlagsStudioEngine.compositeKey(uFlag.code, sf.code)
                val edit = workingEdits[comp]
                val baseVal = baseSubs?.get(sf.code)?.value
                val effVal = edit?.currentValue ?: baseVal
                val effType = effVal?.type ?: StudioParamDataType.UNSET

                val hit = when (searchMode) {
                    FlagsSearchMode.UNIVERSAL_NAME,
                    FlagsSearchMode.STABLE_ID, FlagsSearchMode.CATEGORY -> false
                    FlagsSearchMode.SUBFLAG_NAME ->
                        matchText(sf.name, rawLower, normQuery, queryTokens, FlagsSearchMode.CONTAINS, compiledRegex)
                    FlagsSearchMode.SUBFLAG_CODE ->
                        matchText(sf.code, rawLower, normQuery, queryTokens, FlagsSearchMode.CONTAINS, compiledRegex)
                    FlagsSearchMode.SUBFLAG_VALUE -> {
                        val valTxt = effVal?.rawText ?: "unset"
                        val dispTxt = effVal?.displayValue ?: "unset"
                        matchText(valTxt, rawLower, normQuery, queryTokens, FlagsSearchMode.CONTAINS, compiledRegex) ||
                            matchText(dispTxt, rawLower, normQuery, queryTokens, FlagsSearchMode.CONTAINS, compiledRegex)
                    }
                    FlagsSearchMode.DATA_TYPE ->
                        matchText(effType.label, rawLower, normQuery, queryTokens, FlagsSearchMode.CONTAINS, compiledRegex) ||
                            matchText(effType.shortTag, rawLower, normQuery, queryTokens, FlagsSearchMode.CONTAINS, compiledRegex)
                    else -> {
                        matchText(sf.name, rawLower, normQuery, queryTokens, searchMode, compiledRegex) ||
                            matchText(sf.code, rawLower, normQuery, queryTokens, searchMode, compiledRegex) ||
                            (searchMode == FlagsSearchMode.GLOBAL && (
                                matchText(effVal?.rawText ?: "", rawLower, normQuery, queryTokens, FlagsSearchMode.CONTAINS, compiledRegex) ||
                                    matchText(effType.label, rawLower, normQuery, queryTokens, FlagsSearchMode.CONTAINS, compiledRegex)
                                ))
                    }
                }
                if (hit) matchingSubCodes.add(sf.code)
            }

            if (!parentNameHit && matchingSubCodes.isEmpty()) continue

            // Part 5 strict rule: If sub-flags matched WITHOUT parent matching, show ONLY matching sub-flags!
            val restrictToMatchedSubs = matchingSubCodes.isNotEmpty() && !parentNameHit
            val view = FlagsStudioEngine.buildUniversalRuntimeView(
                flag = uFlag,
                baselineMap = baselineMap,
                workingEdits = workingEdits,
                favoriteUniversalCodes = favoriteUniversalCodes,
                favoriteSubKeys = favoriteSubKeys,
                pinnedCodes = pinnedCodes,
                favoriteLabels = favoriteLabels,
                favoriteNotes = favoriteNotes,
                categoryOverrides = categoryOverrides,
                newFlagCodes = newFlagCodes,
                removedFlagCodes = removedFlagCodes,
                updatedFlagCodes = updatedFlagCodes,
                newSubKeys = newSubKeys,
                removedSubKeys = removedSubKeys,
                updatedSubKeys = updatedSubKeys,
                matchedSubCodes = matchingSubCodes,
                restrictToMatchedSubs = restrictToMatchedSubs,
                universalProvenanceMap = universalProvenanceMap,
                subProvenanceMap = subProvenanceMap,
                backupSessionsById = backupSessionsById
            )

            if (passesDetailedFilter(view, filterMode)) {
                totalMatches++
                totalMatchedSubs += view.subFlags.size
                if (matchedCandidates.size < maxMaterialize || sortMode != FlagsSortMode.DEFAULT_MAPPING) {
                    matchedCandidates.add(view)
                }
            }
        }

        val sorted = applySort(matchedCandidates, sortMode, customCategoryOrder)
        val finalViews = if (sorted.size > maxMaterialize) sorted.subList(0, maxMaterialize) else sorted

        return FlagsStudioComputedView(
            isFilteredOrSorted = isFiltered,
            displayViews = finalViews,
            totalMatchingCount = totalMatches,
            matchingSubFlagCount = totalMatchedSubs,
            regexError = null
        )
    }

    private fun passesFilterQuickCheck(
        uFlag: UniversalFlag,
        filterMode: FlagsFilterMode,
        isFav: Boolean,
        isMod: Boolean,
        newFlagCodes: Set<String>,
        removedFlagCodes: Set<String>,
        updatedFlagCodes: Set<String>,
        baselineMap: Map<String, Map<String, BaselineSubParam>>,
        workingEdits: Map<String, WorkingSubEdit>,
        universalProvenanceMap: Map<String, BackupProvenanceRecord>
    ): Boolean {
        return when (filterMode) {
            FlagsFilterMode.ALL -> true
            FlagsFilterMode.FAVORITES -> isFav
            FlagsFilterMode.MODIFIED -> isMod
            FlagsFilterMode.UNMODIFIED -> !isMod
            FlagsFilterMode.NEW -> newFlagCodes.contains(uFlag.code)
            FlagsFilterMode.REMOVED -> removedFlagCodes.contains(uFlag.code)
            FlagsFilterMode.UPDATED -> isMod || updatedFlagCodes.contains(uFlag.code)
            FlagsFilterMode.INVALID -> true
            FlagsFilterMode.BACKUP_SOURCE_ONLY,
            FlagsFilterMode.BACKUP_UNIVERSALS,
            FlagsFilterMode.BACKUP_SUBFLAGS,
            FlagsFilterMode.BACKUP_MODIFIED_POST_IMPORT,
            FlagsFilterMode.BACKUP_UNCHANGED_POST_IMPORT,
            FlagsFilterMode.BACKUP_DIFFERS_FROM_IMPORTED -> universalProvenanceMap.containsKey(uFlag.code)
            FlagsFilterMode.HIDE_BACKUP_SOURCE -> true
            FlagsFilterMode.ENABLED, FlagsFilterMode.DISABLED,
            FlagsFilterMode.TYPE_BOOLEAN, FlagsFilterMode.TYPE_STRING, FlagsFilterMode.TYPE_INTEGER,
            FlagsFilterMode.TYPE_LONG, FlagsFilterMode.TYPE_FLOAT, FlagsFilterMode.TYPE_DOUBLE,
            FlagsFilterMode.TYPE_JSON -> {
                // Fast check: must have at least one configured/edited sub-flag unless ALL
                val hasBase = baselineMap.containsKey(uFlag.code)
                hasBase || isMod
            }
        }
    }

    private fun passesDetailedFilter(view: UniversalFlagRuntimeView, filterMode: FlagsFilterMode): Boolean {
        return when (filterMode) {
            FlagsFilterMode.ALL -> true
            FlagsFilterMode.ENABLED -> view.enabledCount > 0
            FlagsFilterMode.DISABLED -> view.disabledCount > 0
            FlagsFilterMode.MODIFIED -> view.isModified
            FlagsFilterMode.UNMODIFIED -> !view.isModified
            FlagsFilterMode.FAVORITES -> view.isFavorite
            FlagsFilterMode.NEW -> view.isNewFromCompare
            FlagsFilterMode.REMOVED -> view.isRemovedFromCompare
            FlagsFilterMode.UPDATED -> view.isUpdatedFromCompare
            FlagsFilterMode.INVALID -> view.invalidCount > 0
            FlagsFilterMode.TYPE_BOOLEAN -> view.subFlags.any { it.effectiveType == StudioParamDataType.BOOLEAN }
            FlagsFilterMode.TYPE_STRING -> view.subFlags.any { it.effectiveType == StudioParamDataType.STRING }
            FlagsFilterMode.TYPE_INTEGER -> view.subFlags.any { it.effectiveType == StudioParamDataType.INTEGER }
            FlagsFilterMode.TYPE_LONG -> view.subFlags.any { it.effectiveType == StudioParamDataType.LONG }
            FlagsFilterMode.TYPE_FLOAT -> view.subFlags.any { it.effectiveType == StudioParamDataType.FLOAT }
            FlagsFilterMode.TYPE_DOUBLE -> view.subFlags.any { it.effectiveType == StudioParamDataType.DOUBLE }
            FlagsFilterMode.TYPE_JSON -> view.subFlags.any { it.effectiveType == StudioParamDataType.JSON }
            FlagsFilterMode.BACKUP_SOURCE_ONLY -> view.hasBackupSourceBadge
            FlagsFilterMode.HIDE_BACKUP_SOURCE -> !view.hasBackupSourceBadge
            FlagsFilterMode.BACKUP_UNIVERSALS -> view.backupProvenance?.enabledByBackup == true
            FlagsFilterMode.BACKUP_SUBFLAGS -> view.subFlags.any { it.hasBackupSourceBadge }
            FlagsFilterMode.BACKUP_MODIFIED_POST_IMPORT -> view.hasBackupSourceBadge && view.isModifiedAfterBackupImport
            FlagsFilterMode.BACKUP_UNCHANGED_POST_IMPORT -> view.hasBackupSourceBadge && !view.isModifiedAfterBackupImport
            FlagsFilterMode.BACKUP_DIFFERS_FROM_IMPORTED -> view.subFlags.any { sf ->
                sf.backupProvenance?.includedInBackup == true && sf.effectiveValue != sf.backupProvenance.importedBackupValue
            }
        }
    }

    fun applySort(
        list: List<UniversalFlagRuntimeView>,
        sortMode: FlagsSortMode,
        customCategoryOrder: List<String>
    ): List<UniversalFlagRuntimeView> {
        return when (sortMode) {
            FlagsSortMode.DEFAULT_MAPPING -> list
            FlagsSortMode.ALPHABETICAL_ASC -> list.sortedBy { it.flag.name.lowercase(Locale.ROOT) }
            FlagsSortMode.ALPHABETICAL_DESC -> list.sortedByDescending { it.flag.name.lowercase(Locale.ROOT) }
            FlagsSortMode.STABLE_ID_ASC -> list.sortedWith(
                compareBy({ it.flag.code.toLongOrNull() ?: Long.MAX_VALUE }, { it.flag.code })
            )
            FlagsSortMode.STABLE_ID_DESC -> list.sortedWith(
                compareByDescending<UniversalFlagRuntimeView> { it.flag.code.toLongOrNull() ?: Long.MIN_VALUE }
                    .thenByDescending { it.flag.code }
            )
            FlagsSortMode.SUBFLAG_COUNT_DESC -> list.sortedByDescending { it.totalSubFlagCount }
            FlagsSortMode.CATEGORY_ASC -> list.sortedWith(
                compareBy({ it.effectiveCategory.lowercase(Locale.ROOT) }, { it.flag.name.lowercase(Locale.ROOT) })
            )
            FlagsSortMode.RECENTLY_MODIFIED_DESC -> list.sortedByDescending { it.lastModifiedAt ?: 0L }
            FlagsSortMode.OLDEST_MODIFIED_ASC -> list.sortedWith(
                compareBy({ it.firstModifiedAt ?: Long.MAX_VALUE }, { it.flag.name.lowercase(Locale.ROOT) })
            )
            FlagsSortMode.MODIFICATION_COUNT_DESC -> list.sortedByDescending { it.totalModificationCount }
            FlagsSortMode.CUSTOM_CATEGORY_ORDER -> {
                val orderIdx = customCategoryOrder.withIndex().associate { it.value to it.index }
                list.sortedWith(
                    compareBy(
                        { orderIdx[it.effectiveCategory] ?: Int.MAX_VALUE },
                        { it.effectiveCategory },
                        { it.flag.name.lowercase(Locale.ROOT) }
                    )
                )
            }
        }
    }

    fun selectByStableIdRange(
        allFlags: List<UniversalFlag>,
        startIdInclusive: Long,
        endIdInclusive: Long
    ): Set<String> {
        val lo = minOf(startIdInclusive, endIdInclusive)
        val hi = maxOf(startIdInclusive, endIdInclusive)
        val result = LinkedHashSet<String>()
        for (f in allFlags) {
            val numeric = f.code.toLongOrNull() ?: continue
            if (numeric in lo..hi) result.add(f.code)
        }
        return result
    }

    fun selectByNumberRange(
        allFlags: List<UniversalFlag>,
        startOneBased: Int,
        endOneBased: Int
    ): Set<String> {
        if (allFlags.isEmpty()) return emptySet()
        val lo = (minOf(startOneBased, endOneBased) - 1).coerceIn(0, allFlags.lastIndex)
        val hi = (maxOf(startOneBased, endOneBased) - 1).coerceIn(0, allFlags.lastIndex)
        val result = LinkedHashSet<String>(hi - lo + 1)
        for (i in lo..hi) {
            result.add(allFlags[i].code)
        }
        return result
    }
}
