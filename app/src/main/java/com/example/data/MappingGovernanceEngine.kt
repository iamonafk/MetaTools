package com.example.data

import android.content.Context
import com.example.model.CatalogDisplayMode
import com.example.model.CatalogFlagItem
import com.example.model.CatalogScopeFilter
import com.example.model.CatalogSortOption
import com.example.model.CategoryAnalyticsItem
import com.example.model.CategoryBalanceMetrics
import com.example.model.CategoryConfidenceSummary
import com.example.model.CategoryDependencyItem
import com.example.model.CategoryMigrationItem
import com.example.model.CategoryValidationResult
import com.example.model.CompareHistoryRecord
import com.example.model.CompareQuickFilter
import com.example.model.CompareFilterPreferences
import com.example.model.ComparisonReport
import com.example.model.CustomRuleType
import com.example.model.CustomValidationRule
import com.example.model.ExportFileFormat
import com.example.model.FlagActivityHistoryItem
import com.example.model.FlagChangeStatus
import com.example.model.FlagRelationshipEdge
import com.example.model.FrequentlyModifiedFlagItem
import com.example.model.GrowthForecastReport
import com.example.model.MappingGovernanceAuditReport
import com.example.model.MappingParseDiagnostics
import com.example.model.MappingSnapshotRecord
import com.example.model.MappingVersionIdentity
import com.example.model.NamespaceConsistencyItem
import com.example.model.RuleViolationItem
import com.example.model.StructuralConflictItem
import com.example.model.SubFlagRelationshipItem
import com.example.model.ThreeWayComparisonReport
import com.example.model.ThreeWayFlagEntry
import com.example.model.UnclassifiedSuggestionItem
import com.example.model.UniversalFlag
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object MappingGovernanceEngine {

    private const val PREFS_NAME = "metatools_mapping_governance"
    private const val KEY_RULES = "custom_validation_rules_v1"
    private const val KEY_FILTER_PREFS = "compare_filter_prefs_v1"
    private const val KEY_SNAPSHOT_INDEX = "mapping_snapshots_index_v1"

    private val VALID_NAME_REGEX = Regex("""^[A-Za-z0-9_.-]+$""")
    private val VERSION_PATTERN = Regex("""(?:^|[^0-9])(\d{2,3}\.\d+\.\d+(?:\.\d+){1,2})(?:$|[^0-9])""")
    private val RELEASE_TAG_PATTERN = Regex("""(?i)(?:^|[^a-z0-9])(v\d+(?:\.\d+)*|20\d{2}[-_]\d{2}[-_]\d{2}|alpha|beta|rc\d+)(?:$|[^a-z0-9])""")

    /**
     * #6 Automatic mapping version identification from source filename and flag fingerprint.
     */
    fun identifyMappingVersion(
        sourceName: String,
        flags: List<UniversalFlag>
    ): MappingVersionIdentity {
        val versionMatch = VERSION_PATTERN.find(sourceName)?.groupValues?.getOrNull(1)
        val tagMatch = RELEASE_TAG_PATTERN.find(sourceName)?.groupValues?.getOrNull(1)
        val fingerprintSeed = flags.take(200).joinToString("|") { "${it.code}:${it.name}:${it.subFlags.size}" }
        val hash = MetaToolsSharedUtils.shortChecksum("$sourceName|${flags.size}|$fingerprintSeed")
        val subCount = flags.sumOf { it.subFlags.size }
        return MappingVersionIdentity(
            sourceName = sourceName,
            detectedAppVersion = versionMatch,
            detectedReleaseTag = tagMatch,
            fingerprintHash = hash,
            flagCount = flags.size,
            subFlagCount = subCount
        )
    }

    /**
     * #1 Three-way mapping comparison (Base vs Source A vs Source B).
     */
    fun compareThreeWay(
        baseName: String,
        baseFlags: List<UniversalFlag>,
        sourceAName: String,
        sourceAFlags: List<UniversalFlag>,
        sourceBName: String,
        sourceBFlags: List<UniversalFlag>
    ): ThreeWayComparisonReport {
        val baseMap = baseFlags.associateBy { it.name }
        val mapA = sourceAFlags.associateBy { it.name }
        val mapB = sourceBFlags.associateBy { it.name }

        val allNames = LinkedHashSet<String>(baseMap.size + mapA.size + mapB.size)
        allNames.addAll(baseMap.keys)
        allNames.addAll(mapA.keys)
        allNames.addAll(mapB.keys)

        var identical = 0
        var onlyA = 0
        var onlyB = 0
        var bothAgree = 0
        var conflictAB = 0
        var removedFromBase = 0

        val entries = ArrayList<ThreeWayFlagEntry>(allNames.size)

        for (name in allNames) {
            val fBase = baseMap[name]
            val fA = mapA[name]
            val fB = mapB[name]
            val cat = fB?.category ?: fA?.category ?: fBase?.category ?: "Other"

            val sigBase = fBase?.let { "${it.code}:${it.subFlags.joinToString(",") { s -> "${s.code}=${s.name}" }}" }
            val sigA = fA?.let { "${it.code}:${it.subFlags.joinToString(",") { s -> "${s.code}=${s.name}" }}" }
            val sigB = fB?.let { "${it.code}:${it.subFlags.joinToString(",") { s -> "${s.code}=${s.name}" }}" }

            val status = when {
                fBase != null && fA == null && fB == null -> {
                    removedFromBase++
                    "REMOVED_IN_BOTH"
                }
                fBase == null && fA != null && fB == null -> {
                    onlyA++
                    "ONLY_IN_A"
                }
                fBase == null && fA == null && fB != null -> {
                    onlyB++
                    "ONLY_IN_B"
                }
                sigBase == sigA && sigBase == sigB -> {
                    identical++
                    "IDENTICAL"
                }
                sigA == sigB && sigA != sigBase -> {
                    bothAgree++
                    "UPDATED_AGREE"
                }
                else -> {
                    conflictAB++
                    "CONFLICT_A_B"
                }
            }

            entries.add(
                ThreeWayFlagEntry(
                    flagName = name,
                    category = cat,
                    baseCode = fBase?.code,
                    sourceACode = fA?.code,
                    sourceBCode = fB?.code,
                    baseSubCount = fBase?.subFlags?.size ?: 0,
                    sourceASubCount = fA?.subFlags?.size ?: 0,
                    sourceBSubCount = fB?.subFlags?.size ?: 0,
                    resolutionStatus = status
                )
            )
        }

        return ThreeWayComparisonReport(
            baseName = baseName,
            sourceAName = sourceAName,
            sourceBName = sourceBName,
            totalUniqueFlags = allNames.size,
            identicalAllThree = identical,
            addedInAOnly = onlyA,
            addedInBOnly = onlyB,
            addedInBothAgree = bothAgree,
            conflictBetweenAAndB = conflictAB,
            removedFromBase = removedFromBase,
            entries = entries
        )
    }

    /**
     * #7-#32 Full governance audit across Old & New mappings + ComparisonReport + Custom Validation Rules.
     */
    fun buildGovernanceAudit(
        report: ComparisonReport,
        customRules: List<CustomValidationRule> = emptyList()
    ): MappingGovernanceAuditReport {
        val oldFlags = report.oldDiagnostics?.validFlags ?: report.catalogFlags.mapNotNull { item ->
            item.oldCode?.let { code ->
                UniversalFlag(
                    code = code,
                    name = item.name,
                    subFlags = emptyList(),
                    category = item.category,
                    originalEntry = "$code:${item.name}"
                )
            }
        }
        val newFlags = report.newDiagnostics?.validFlags ?: report.catalogFlags.mapNotNull { item ->
            item.newCode?.let { code ->
                UniversalFlag(
                    code = code,
                    name = item.name,
                    subFlags = emptyList(),
                    category = item.category,
                    originalEntry = "$code:${item.name}"
                )
            }
        }

        val oldIdentity = identifyMappingVersion(report.summary.oldSourceName, oldFlags)
        val newIdentity = identifyMappingVersion(report.summary.newSourceName, newFlags)

        val universalConflicts = ArrayList<StructuralConflictItem>()
        val subFlagConflicts = ArrayList<StructuralConflictItem>()
        val crossCategoryDups = ArrayList<StructuralConflictItem>()
        val duplicateNamespaces = ArrayList<StructuralConflictItem>()
        val orphanedSubFlags = ArrayList<StructuralConflictItem>()
        val missingCodes = ArrayList<StructuralConflictItem>()
        val invalidChars = ArrayList<StructuralConflictItem>()

        var parentPassed = 0
        var parentFailed = 0

        fun scanSide(side: String, flags: List<UniversalFlag>, diag: MappingParseDiagnostics?) {
            // #7 Universal flag code conflict detection (same universal code -> multiple flag names)
            val flagsByCode = flags.groupBy { it.code.trim() }
            for ((code, group) in flagsByCode) {
                val distinctNames = group.map { it.name }.distinct()
                if (code.isNotEmpty() && distinctNames.size > 1) {
                    universalConflicts.add(
                        StructuralConflictItem(
                            conflictKind = "UNIVERSAL_CODE",
                            severity = "HIGH",
                            flagName = distinctNames.joinToString(", "),
                            flagCode = code,
                            category = group.first().category,
                            description = "Universal code $code assigned to ${distinctNames.size} distinct flags in $side",
                            sourceSide = side
                        )
                    )
                }
            }

            // #8 Subflag code conflict detection + #11 Orphaned + #12 Parent Validation + #13/#14 Missing Code + #15 Invalid Char
            for (flag in flags) {
                var flagValid = true
                if (flag.code.isBlank() || !flag.code.all { it.isDigit() }) {
                    flagValid = false
                    missingCodes.add(
                        StructuralConflictItem(
                            conflictKind = "MISSING_CODE",
                            severity = "HIGH",
                            flagName = flag.name,
                            flagCode = flag.code,
                            category = flag.category,
                            description = "Universal flag '${flag.name}' has missing or non-numeric code '${flag.code}'",
                            sourceSide = side
                        )
                    )
                }

                if (!VALID_NAME_REGEX.matches(flag.name)) {
                    flagValid = false
                    invalidChars.add(
                        StructuralConflictItem(
                            conflictKind = "INVALID_CHAR",
                            severity = "MEDIUM",
                            flagName = flag.name,
                            flagCode = flag.code,
                            category = flag.category,
                            description = "Universal flag '${flag.name}' contains invalid characters",
                            sourceSide = side
                        )
                    )
                }

                val subByCode = flag.subFlags.groupBy { it.code.trim() }
                for ((subCode, subGroup) in subByCode) {
                    if (subCode.isBlank() || !subCode.all { it.isDigit() }) {
                        flagValid = false
                        missingCodes.add(
                            StructuralConflictItem(
                                conflictKind = "MISSING_CODE",
                                severity = "MEDIUM",
                                flagName = flag.name,
                                flagCode = flag.code,
                                subFlagName = subGroup.first().name,
                                subFlagCode = subCode,
                                category = flag.category,
                                description = "Subflag '${subGroup.first().name}' missing valid numeric code",
                                sourceSide = side
                            )
                        )
                    }
                    val distinctSubNames = subGroup.map { it.name }.distinct()
                    if (subCode.isNotBlank() && distinctSubNames.size > 1) {
                        flagValid = false
                        subFlagConflicts.add(
                            StructuralConflictItem(
                                conflictKind = "SUBFLAG_CODE",
                                severity = "HIGH",
                                flagName = flag.name,
                                flagCode = flag.code,
                                subFlagName = distinctSubNames.joinToString(", "),
                                subFlagCode = subCode,
                                category = flag.category,
                                description = "Subflag code '$subCode' collides inside '${flag.name}': ${distinctSubNames.joinToString(" vs ")}",
                                sourceSide = side
                            )
                        )
                    }
                }

                for (sub in flag.subFlags) {
                    if (sub.name.isBlank() || sub.parentFlagName.isBlank() || sub.parentFlagCode.isBlank()) {
                        flagValid = false
                        orphanedSubFlags.add(
                            StructuralConflictItem(
                                conflictKind = "ORPHAN_SUBFLAG",
                                severity = "HIGH",
                                flagName = flag.name,
                                flagCode = flag.code,
                                subFlagName = sub.name,
                                subFlagCode = sub.code,
                                category = flag.category,
                                description = "Orphaned or incomplete subflag '${sub.name}' under '${flag.name}'",
                                sourceSide = side
                            )
                        )
                    } else if (!VALID_NAME_REGEX.matches(sub.name)) {
                        flagValid = false
                        invalidChars.add(
                            StructuralConflictItem(
                                conflictKind = "INVALID_CHAR",
                                severity = "LOW",
                                flagName = flag.name,
                                flagCode = flag.code,
                                subFlagName = sub.name,
                                subFlagCode = sub.code,
                                category = flag.category,
                                description = "Subflag '${sub.name}' contains invalid characters",
                                sourceSide = side
                            )
                        )
                    }
                }

                if (flagValid) parentPassed++ else parentFailed++
            }

            // Include parser-level malformed/missing/empty subflags as orphans/missing
            diag?.emptySubFlagEntries?.forEach { issue ->
                orphanedSubFlags.add(
                    StructuralConflictItem(
                        conflictKind = "ORPHAN_SUBFLAG",
                        severity = "MEDIUM",
                        flagName = issue.flagName,
                        flagCode = issue.flagCode,
                        description = issue.reason,
                        sourceSide = side
                    )
                )
            }
            diag?.missingNameEntries?.forEach { issue ->
                missingCodes.add(
                    StructuralConflictItem(
                        conflictKind = "MISSING_CODE",
                        severity = "HIGH",
                        flagName = issue.flagName.ifBlank { "(missing)" },
                        flagCode = issue.flagCode,
                        description = issue.reason,
                        sourceSide = side
                    )
                )
            }
        }

        scanSide("New", newFlags, report.newDiagnostics)

        // Also detect cross-mapping universal code conflicts (same code -> different name between Old & New)
        val oldByCode = oldFlags.associateBy { it.code.trim() }
        for (nf in newFlags) {
            val matchOld = oldByCode[nf.code.trim()]
            if (matchOld != null && matchOld.name != nf.name) {
                universalConflicts.add(
                    StructuralConflictItem(
                        conflictKind = "UNIVERSAL_CODE",
                        severity = "MEDIUM",
                        flagName = "${matchOld.name} ↔ ${nf.name}",
                        flagCode = nf.code,
                        category = nf.category,
                        description = "Code ${nf.code} maps to '${matchOld.name}' in Old and '${nf.name}' in New",
                        sourceSide = "Old→New"
                    )
                )
            }
        }

        // #9 Cross-category duplicate detection (same normalized stem appearing in different categories via prefix variance)
        val byStem = HashMap<String, MutableList<UniversalFlag>>()
        for (f in newFlags) {
            val stem = f.name.substringAfter('_', f.name).lowercase(Locale.ROOT)
            if (stem.length >= 8) {
                byStem.getOrPut(stem) { ArrayList(2) }.add(f)
            }
        }
        for ((stem, group) in byStem) {
            val cats = group.map { it.category }.distinct()
            if (cats.size > 1 && crossCategoryDups.size < 100) {
                crossCategoryDups.add(
                    StructuralConflictItem(
                        conflictKind = "CROSS_CATEGORY",
                        severity = "LOW",
                        flagName = group.joinToString(", ") { it.name },
                        flagCode = group.first().code,
                        category = cats.joinToString(" / "),
                        description = "Shared stem '$stem' appears across categories: ${cats.joinToString(", ")}",
                        sourceSide = "New"
                    )
                )
            }
            // #10 Duplicate namespace detection (same feature stem in ig_ and ig4a_ etc.)
            val prefixes = group.map { MappingIntelligenceAnalyzer.extractNamespacePrefix(it.name) }.distinct()
            if (prefixes.size > 1 && duplicateNamespaces.size < 100) {
                duplicateNamespaces.add(
                    StructuralConflictItem(
                        conflictKind = "DUPLICATE_NAMESPACE",
                        severity = "LOW",
                        flagName = group.joinToString(", ") { it.name },
                        flagCode = group.first().code,
                        category = group.first().category,
                        description = "Stem '$stem' exists across prefixes: ${prefixes.joinToString(", ")}",
                        sourceSide = "New"
                    )
                )
            }
        }

        // #11 Also mark re-parented subflags as parent-child structural shifts in orphans if parent removed
        val newNamesSet = newFlags.map { it.name }.toSet()
        for (shift in report.parentChildChanges) {
            if (!newNamesSet.contains(shift.oldParentFlagName)) {
                orphanedSubFlags.add(
                    StructuralConflictItem(
                        conflictKind = "ORPHAN_SUBFLAG",
                        severity = "LOW",
                        flagName = "${shift.oldParentFlagName} → ${shift.newParentFlagName}",
                        flagCode = shift.newParentCode,
                        subFlagName = shift.subFlagName,
                        subFlagCode = shift.newSubCode,
                        category = shift.category,
                        description = "Subflag '${shift.subFlagName}' re-parented after '${shift.oldParentFlagName}' disappeared",
                        sourceSide = "Migration"
                    )
                )
            }
        }

        // #16 & #17 Namespace naming & prefix consistency analysis
        val namespaceConsistency = analyzeNamespaceConsistency(newFlags)

        // #18 Category classification confidence & #19 Unclassified flag suggestions
        val (categoryConfidence, unclassifiedSuggestions) = analyzeCategoryConfidenceAndSuggestions(newFlags)

        // #20 Category migration detection
        val categoryMigrations = detectCategoryMigrations(oldFlags, newFlags, report)

        // #21 & #22 & #23 Graphs & Category dependency visualization
        val universalGraph = buildUniversalRelationshipGraph(report)
        val subFlagGraph = buildSubFlagRelationshipGraph(newFlags)
        val categoryDependencies = buildCategoryDependencyMatrix(newFlags)

        // #28 & #29 Category balance & largest categories
        val categoryBalance = analyzeCategoryBalance(report.categoryAnalytics)

        // #33 Custom validation rules evaluation
        val ruleViolations = evaluateCustomRules(newFlags, customRules)

        // #31 & #32 Composite Integrity & Consistency Scores
        val total = maxOf(1, newFlags.size).toFloat()
        val integrityPenalty = (missingCodes.size * 2.5f + orphanedSubFlags.size * 2f + invalidChars.size * 1.2f) / total * 100f
        val integrityScore = (100f - integrityPenalty.coerceAtMost(100f)).toInt().coerceIn(0, 100)

        val avgNsConsistency = if (namespaceConsistency.isEmpty()) 100 else {
            namespaceConsistency.map { it.consistencyPercent }.average().toInt()
        }
        val conflictPenalty = (universalConflicts.size * 3f + subFlagConflicts.size * 2.5f) / total * 100f
        val consistencyScore = ((avgNsConsistency * 0.7f) + ((100f - conflictPenalty.coerceAtMost(100f)) * 0.3f))
            .toInt().coerceIn(0, 100)

        return MappingGovernanceAuditReport(
            oldVersionIdentity = oldIdentity,
            newVersionIdentity = newIdentity,
            integrityScore = integrityScore,
            consistencyScore = consistencyScore,
            universalCodeConflicts = universalConflicts.take(250),
            subFlagCodeConflicts = subFlagConflicts.take(250),
            crossCategoryDuplicates = crossCategoryDups.take(150),
            duplicateNamespaceIssues = duplicateNamespaces.take(150),
            orphanedSubFlags = orphanedSubFlags.take(250),
            missingCodeIssues = missingCodes.take(250),
            invalidCharIssues = invalidChars.take(250),
            parentValidationPassedCount = parentPassed,
            parentValidationFailedCount = parentFailed,
            namespaceConsistency = namespaceConsistency,
            categoryConfidence = categoryConfidence,
            unclassifiedSuggestions = unclassifiedSuggestions.take(200),
            categoryMigrations = categoryMigrations,
            universalRelationships = universalGraph,
            subFlagRelationships = subFlagGraph,
            categoryDependencies = categoryDependencies,
            categoryBalance = categoryBalance,
            customRuleViolations = ruleViolations.take(300)
        )
    }

    /**
     * #16 & #17 Namespace & prefix naming consistency analysis.
     */
    fun analyzeNamespaceConsistency(flags: List<UniversalFlag>): List<NamespaceConsistencyItem> {
        val snakeCaseRegex = Regex("""^[a-z0-9]+(?:_[a-z0-9]+)*$""")
        return flags.groupBy { MappingIntelligenceAnalyzer.extractNamespacePrefix(it.name) }
            .map { (ns, list) ->
                val snakeCount = list.count { snakeCaseRegex.matches(it.name) }
                val invalidCount = list.count { !VALID_NAME_REGEX.matches(it.name) }
                val mixedCount = list.size - snakeCount
                val pct = if (list.isEmpty()) 100 else ((snakeCount.toFloat() / list.size.toFloat()) * 100f).toInt()
                val dominantCat = list.groupingBy { it.category }.eachCount().maxByOrNull { it.value }?.key ?: "Other"
                NamespaceConsistencyItem(
                    namespace = ns,
                    totalFlags = list.size,
                    snakeCaseCount = snakeCount,
                    camelOrMixedCount = mixedCount,
                    invalidCharCount = invalidCount,
                    consistencyPercent = pct,
                    dominantCategory = dominantCat
                )
            }
            .sortedByDescending { it.totalFlags }
    }

    /**
     * #18 Category classification confidence & #19 Unclassified flag suggestions.
     */
    fun analyzeCategoryConfidenceAndSuggestions(
        flags: List<UniversalFlag>
    ): Pair<List<CategoryConfidenceSummary>, List<UnclassifiedSuggestionItem>> {
        val prefixDominantCat = flags.filter { it.category != "Other" }
            .groupBy { MappingIntelligenceAnalyzer.extractNamespacePrefix(it.name) }
            .mapValues { (_, list) ->
                list.groupingBy { it.category }.eachCount().maxByOrNull { it.value }?.key ?: "Other"
            }

        val summaries = ArrayList<CategoryConfidenceSummary>()
        val suggestions = ArrayList<UnclassifiedSuggestionItem>()

        val grouped = flags.groupBy { it.category }
        for ((cat, list) in grouped) {
            var high = 0
            var med = 0
            var low = 0
            var scoreSum = 0

            for (flag in list) {
                val lower = flag.name.lowercase(Locale.ROOT)
                val catToken = cat.lowercase(Locale.ROOT).substringBefore('/').substringBefore(' ')
                val hasDirectToken = cat != "Other" && catToken.length >= 3 && lower.contains(catToken)
                val hasSubMatch = flag.subFlags.any { s ->
                    cat != "Other" && catToken.length >= 3 && s.name.lowercase(Locale.ROOT).contains(catToken)
                }

                when {
                    cat == "Other" -> {
                        low++
                        scoreSum += 20
                        val ns = MappingIntelligenceAnalyzer.extractNamespacePrefix(flag.name)
                        val neighborCat = prefixDominantCat[ns]?.takeIf { it != "Other" }
                        val inferredFromSub = flag.subFlags.firstNotNullOfOrNull { s ->
                            val subCat = MetaConfigParser.detectCategory(s.name)
                            subCat.takeIf { it != "Other" }
                        }
                        val best = inferredFromSub ?: neighborCat ?: suggestByTokenHeuristic(lower)
                        if (best != null) {
                            suggestions.add(
                                UnclassifiedSuggestionItem(
                                    flagName = flag.name,
                                    flagCode = flag.code,
                                    suggestedCategory = best,
                                    confidenceScore = if (inferredFromSub != null) 82 else 64,
                                    reason = if (inferredFromSub != null) {
                                        "Matched via subflag domain keywords"
                                    } else {
                                        "Matched via prefix '$ns' dominant category ($best)"
                                    }
                                )
                            )
                        }
                    }
                    hasDirectToken || hasSubMatch -> {
                        high++
                        scoreSum += 95
                    }
                    flag.subFlags.isNotEmpty() -> {
                        med++
                        scoreSum += 75
                    }
                    else -> {
                        med++
                        scoreSum += 68
                    }
                }
            }

            summaries.add(
                CategoryConfidenceSummary(
                    category = cat,
                    totalFlags = list.size,
                    highCount = high,
                    mediumCount = med,
                    lowCount = low,
                    averageConfidenceScore = if (list.isEmpty()) 0 else scoreSum / list.size
                )
            )
        }

        return summaries.sortedByDescending { it.totalFlags } to suggestions
    }

    private fun suggestByTokenHeuristic(lowerName: String): String? {
        return when {
            lowerName.contains("cache") || lowerName.contains("disk") || lowerName.contains("sqlite") || lowerName.contains("perf") -> "Infra"
            lowerName.contains("render") || lowerName.contains("compose") || lowerName.contains("layout") || lowerName.contains("theme") -> "UI Infra"
            lowerName.contains("media") || lowerName.contains("codec") || lowerName.contains("abr") -> "Media Solutions"
            lowerName.contains("privacy") || lowerName.contains("consent") || lowerName.contains("block") -> "Privacy"
            lowerName.contains("trust") || lowerName.contains("integrity") || lowerName.contains("spam") -> "Trust"
            lowerName.contains("log") || lowerName.contains("funnel") || lowerName.contains("telemetry") -> "Analytics"
            lowerName.contains("growth") || lowerName.contains("onboard") || lowerName.contains("signup") -> "Growth"
            lowerName.contains("save") || lowerName.contains("bookmark") || lowerName.contains("collection") -> "Save"
            else -> null
        }
    }

    /**
     * #20 Category migration detection between Old and New mappings.
     */
    fun detectCategoryMigrations(
        oldFlags: List<UniversalFlag>,
        newFlags: List<UniversalFlag>,
        report: ComparisonReport
    ): List<CategoryMigrationItem> {
        val migrations = ArrayList<CategoryMigrationItem>()
        val oldMap = oldFlags.associateBy { it.name }
        for (nf in newFlags) {
            val of = oldMap[nf.name]
            if (of != null && of.category != nf.category) {
                migrations.add(
                    CategoryMigrationItem(
                        flagName = nf.name,
                        oldCategory = of.category,
                        newCategory = nf.category,
                        oldCode = of.code,
                        newCode = nf.code,
                        migrationReason = "Flag category updated from ${of.category} to ${nf.category}"
                    )
                )
            }
        }
        // Also report re-parented subflags shifting categories
        for (shift in report.parentChildChanges) {
            val oldParentCat = oldMap[shift.oldParentFlagName]?.category ?: "Other"
            if (oldParentCat != shift.category) {
                migrations.add(
                    CategoryMigrationItem(
                        flagName = "${shift.subFlagName} (Subflag)",
                        oldCategory = oldParentCat,
                        newCategory = shift.category,
                        oldCode = shift.oldSubCode,
                        newCode = shift.newSubCode,
                        migrationReason = "Subflag moved from ${shift.oldParentFlagName} ($oldParentCat) to ${shift.newParentFlagName} (${shift.category})"
                    )
                )
            }
        }
        return migrations
    }

    /**
     * #21 Universal flag relationship graph.
     */
    fun buildUniversalRelationshipGraph(report: ComparisonReport): List<FlagRelationshipEdge> {
        val edges = ArrayList<FlagRelationshipEdge>()
        // 1. Potential rename links (shared universal code)
        for (cand in report.potentialRenames.take(60)) {
            if (cand.scope == "UNIVERSAL") {
                edges.add(
                    FlagRelationshipEdge(
                        fromFlag = cand.oldName,
                        toFlag = cand.newName,
                        relationshipType = "SHARED_CODE",
                        label = "Same Universal Code ${cand.sharedCode}"
                    )
                )
            }
        }
        // 2. Re-parented subflag parent links
        for (shift in report.parentChildChanges.take(60)) {
            edges.add(
                FlagRelationshipEdge(
                    fromFlag = shift.oldParentFlagName,
                    toFlag = shift.newParentFlagName,
                    relationshipType = "REPARENTED_SUBFLAG",
                    label = "Moved subflag: ${shift.subFlagName}"
                )
            )
        }
        // 3. Flags sharing non-trivial subflag names (excluding generic "enabled"/"is_enabled")
        val genericSubs = setOf("is_enabled", "enabled", "is_killswitched", "killswitch", "timeout", "mode")
        val flagsBySub = HashMap<String, MutableList<String>>()
        for (item in report.catalogFlags) {
            for (sub in item.subFlags) {
                if (sub.name.length >= 6 && !genericSubs.contains(sub.name)) {
                    flagsBySub.getOrPut(sub.name) { ArrayList(2) }.add(item.name)
                }
            }
        }
        for ((subName, parents) in flagsBySub) {
            if (parents.size in 2..4 && edges.size < 180) {
                for (i in 0 until parents.size - 1) {
                    edges.add(
                        FlagRelationshipEdge(
                            fromFlag = parents[i],
                            toFlag = parents[i + 1],
                            relationshipType = "SHARED_SUBFLAG",
                            label = "Shared subflag: $subName"
                        )
                    )
                }
            }
        }
        return edges.take(180)
    }

    /**
     * #22 Subflag relationship graph (subflags referenced across multiple universal flags).
     */
    fun buildSubFlagRelationshipGraph(flags: List<UniversalFlag>): List<SubFlagRelationshipItem> {
        val parentsBySub = HashMap<String, MutableList<UniversalFlag>>()
        val codesBySub = HashMap<String, MutableSet<String>>()
        for (flag in flags) {
            for (sub in flag.subFlags) {
                parentsBySub.getOrPut(sub.name) { ArrayList(2) }.add(flag)
                codesBySub.getOrPut(sub.name) { LinkedHashSet() }.add(sub.code)
            }
        }
        return parentsBySub.entries
            .filter { it.value.size > 1 }
            .sortedByDescending { it.value.size }
            .take(120)
            .map { (subName, parents) ->
                SubFlagRelationshipItem(
                    subFlagName = subName,
                    parentFlags = parents.map { it.name }.distinct(),
                    parentCategories = parents.map { it.category }.distinct(),
                    distinctCodes = codesBySub[subName]?.toList() ?: emptyList()
                )
            }
    }

    /**
     * #23 Category dependency visualization.
     */
    fun buildCategoryDependencyMatrix(flags: List<UniversalFlag>): List<CategoryDependencyItem> {
        val catBySubName = HashMap<String, MutableSet<String>>()
        val genericSubs = setOf("is_enabled", "enabled", "is_killswitched", "killswitch")
        for (f in flags) {
            for (s in f.subFlags) {
                if (s.name.length >= 6 && !genericSubs.contains(s.name)) {
                    catBySubName.getOrPut(s.name) { HashSet() }.add(f.category)
                }
            }
        }
        val pairTokens = HashMap<Pair<String, String>, MutableList<String>>()
        for ((subName, cats) in catBySubName) {
            if (cats.size in 2..5) {
                val sortedCats = cats.sorted()
                for (i in sortedCats.indices) {
                    for (j in i + 1 until sortedCats.size) {
                        pairTokens.getOrPut(sortedCats[i] to sortedCats[j]) { ArrayList() }.add(subName)
                    }
                }
            }
        }
        return pairTokens.entries
            .map { (pair, tokens) ->
                CategoryDependencyItem(
                    categoryA = pair.first,
                    categoryB = pair.second,
                    sharedSubFlagsCount = tokens.size,
                    sharedPrefixesCount = 0,
                    sampleSharedTokens = tokens.distinct().take(5)
                )
            }
            .sortedByDescending { it.sharedSubFlagsCount }
            .take(50)
    }

    /**
     * #28 Largest mapping categories & #29 Category balance analysis.
     */
    fun analyzeCategoryBalance(analytics: List<CategoryAnalyticsItem>): CategoryBalanceMetrics {
        val active = analytics.filter { it.totalUniqueFlags > 0 }.sortedByDescending { it.totalUniqueFlags }
        val emptyCount = analytics.count { it.totalUniqueFlags == 0 }
        val totalFlags = active.sumOf { it.totalUniqueFlags }
        val mean = if (active.isEmpty()) 0f else totalFlags.toFloat() / active.size.toFloat()
        val median = if (active.isEmpty()) 0 else active[active.size / 2].totalUniqueFlags
        val top = active.firstOrNull()
        val topShare = if (totalFlags > 0 && top != null) (top.totalUniqueFlags.toFloat() / totalFlags.toFloat()) * 100f else 0f
        val balanceScore = when {
            active.isEmpty() -> 0
            else -> (100f - (topShare * 1.4f)).toInt().coerceIn(10, 100)
        }
        return CategoryBalanceMetrics(
            activeCategoriesCount = active.size,
            emptyCategoriesCount = emptyCount,
            meanFlagsPerCategory = mean,
            medianFlagsPerCategory = median,
            topCategoryName = top?.categoryName ?: "None",
            topCategoryCount = top?.totalUniqueFlags ?: 0,
            topCategorySharePercent = topShare,
            balanceScore = balanceScore,
            largestCategories = active.take(15)
        )
    }

    /**
     * #30 Mapping growth forecast based on historical snapshots & current report.
     */
    fun computeGrowthForecast(
        currentReport: ComparisonReport,
        snapshots: List<MappingSnapshotRecord>,
        history: List<CompareHistoryRecord>
    ): GrowthForecastReport {
        val orderedTotals = ArrayList<Pair<Int, Int>>()
        snapshots.sortedBy { it.timestamp }.forEach {
            orderedTotals.add(it.totalFlags to it.totalSubFlags)
        }
        if (orderedTotals.size < 2 && history.isNotEmpty()) {
            history.sortedBy { it.timestamp }.forEach {
                orderedTotals.add(it.totalNewFlags to (it.totalNewFlags * 2))
            }
        }
        // Always include Old -> New from current comparison as baseline sample
        if (orderedTotals.size < 2) {
            orderedTotals.clear()
            orderedTotals.add(currentReport.summary.totalOldFlags to currentReport.summary.totalOldSubFlags)
            orderedTotals.add(currentReport.summary.totalNewFlags to currentReport.summary.totalNewSubFlags)
        }

        val deltasFlags = ArrayList<Int>()
        val deltasSubs = ArrayList<Int>()
        for (i in 1 until orderedTotals.size) {
            deltasFlags.add(orderedTotals[i].first - orderedTotals[i - 1].first)
            deltasSubs.add(orderedTotals[i].second - orderedTotals[i - 1].second)
        }
        val avgDeltaFlags = if (deltasFlags.isEmpty()) 0f else deltasFlags.average().toFloat()
        val avgDeltaSubs = if (deltasSubs.isEmpty()) 0f else deltasSubs.average().toFloat()
        val currentTotal = currentReport.summary.totalNewFlags

        val direction = when {
            avgDeltaFlags > 3f -> "GROWING"
            avgDeltaFlags < -3f -> "SHRINKING"
            else -> "STABLE"
        }

        return GrowthForecastReport(
            basedOnSnapshotsCount = orderedTotals.size,
            avgDeltaFlagsPerRelease = avgDeltaFlags,
            avgDeltaSubFlagsPerRelease = avgDeltaSubs,
            currentTotalFlags = currentTotal,
            projectedNext1Release = maxOf(0, (currentTotal + avgDeltaFlags).toInt()),
            projectedNext3Releases = maxOf(0, (currentTotal + avgDeltaFlags * 3f).toInt()),
            projectedNext5Releases = maxOf(0, (currentTotal + avgDeltaFlags * 5f).toInt()),
            trendDirection = direction
        )
    }

    /**
     * #26 & #27 Frequently modified flags & per-flag activity history across saved snapshots/comparisons.
     */
    fun analyzeHistoricalFlagActivity(
        historyReports: List<Pair<String, ComparisonReport>>,
        targetFlagName: String? = null
    ): Pair<List<FrequentlyModifiedFlagItem>, List<FlagActivityHistoryItem>> {
        val modCounts = HashMap<String, Int>()
        val appearCounts = HashMap<String, Int>()
        val catMap = HashMap<String, String>()
        val latestStatusMap = HashMap<String, String>()
        val activityTimeline = ArrayList<FlagActivityHistoryItem>()

        for ((label, rep) in historyReports.sortedBy { it.second.summary.timestamp }) {
            for (item in rep.catalogFlags) {
                appearCounts[item.name] = (appearCounts[item.name] ?: 0) + 1
                catMap[item.name] = item.category
                latestStatusMap[item.name] = item.status.label
                if (item.status != FlagChangeStatus.UNCHANGED) {
                    modCounts[item.name] = (modCounts[item.name] ?: 0) + 1
                }
                if (targetFlagName != null && item.name.equals(targetFlagName, ignoreCase = true)) {
                    activityTimeline.add(
                        FlagActivityHistoryItem(
                            flagName = item.name,
                            snapshotLabel = label,
                            status = item.status.label,
                            code = item.newCode ?: item.oldCode,
                            subFlagCount = item.subFlags.size,
                            timestamp = rep.summary.timestamp
                        )
                    )
                }
            }
        }

        val freqList = modCounts.entries
            .sortedByDescending { it.value }
            .take(60)
            .map { (name, count) ->
                FrequentlyModifiedFlagItem(
                    flagName = name,
                    category = catMap[name] ?: "Other",
                    modificationCount = count,
                    totalAppearances = appearCounts[name] ?: count,
                    latestStatus = latestStatusMap[name] ?: "Unknown"
                )
            }

        return freqList to activityTimeline
    }

    /**
     * #33 Custom validation rule evaluator & #34 Bulk validation of selected categories.
     */
    fun evaluateCustomRules(
        flags: List<UniversalFlag>,
        rules: List<CustomValidationRule>
    ): List<RuleViolationItem> {
        val enabled = rules.filter { it.isEnabled }
        if (enabled.isEmpty()) return emptyList()
        val violations = ArrayList<RuleViolationItem>()

        for (rule in enabled) {
            val compiledRegex = if (rule.type == CustomRuleType.NAME_REGEX) {
                runCatching { Regex(rule.patternOrValue) }.getOrNull()
            } else null

            for (flag in flags) {
                if (rule.targetCategory != "All Categories" && flag.category != rule.targetCategory) continue
                val failed = when (rule.type) {
                    CustomRuleType.REQUIRED_PREFIX -> !flag.name.startsWith(rule.patternOrValue, ignoreCase = true)
                    CustomRuleType.FORBIDDEN_SUBSTRING -> rule.patternOrValue.isNotBlank() && flag.name.contains(rule.patternOrValue, ignoreCase = true)
                    CustomRuleType.NAME_REGEX -> compiledRegex != null && !compiledRegex.containsMatchIn(flag.name)
                    CustomRuleType.MIN_SUBFLAGS -> {
                        val min = rule.patternOrValue.toIntOrNull() ?: 0
                        flag.subFlags.size < min
                    }
                    CustomRuleType.MAX_SUBFLAGS -> {
                        val max = rule.patternOrValue.toIntOrNull() ?: Int.MAX_VALUE
                        flag.subFlags.size > max
                    }
                    CustomRuleType.NUMERIC_CODE_REQUIRED -> flag.code.isBlank() || !flag.code.all { it.isDigit() }
                }
                if (failed) {
                    violations.add(
                        RuleViolationItem(
                            ruleName = rule.name,
                            ruleType = rule.type,
                            flagName = flag.name,
                            flagCode = flag.code,
                            category = flag.category,
                            detail = "Violated rule '${rule.name}' (${rule.type.label}: ${rule.patternOrValue})"
                        )
                    )
                    if (violations.size >= 400) return violations
                }
            }
        }
        return violations
    }

    fun validateSelectedCategories(
        report: ComparisonReport,
        selectedCategories: Set<String>,
        customRules: List<CustomValidationRule>
    ): List<CategoryValidationResult> {
        val targetCats = if (selectedCategories.isEmpty()) {
            report.categoryAnalytics.filter { it.totalUniqueFlags > 0 }.map { it.categoryName }
        } else {
            selectedCategories.toList()
        }
        val newFlags = report.newDiagnostics?.validFlags ?: report.catalogFlags.mapNotNull { item ->
            item.newCode?.let { code ->
                UniversalFlag(
                    code = code,
                    name = item.name,
                    subFlags = emptyList(),
                    category = item.category,
                    originalEntry = "$code:${item.name}"
                )
            }
        }
        val audit = buildGovernanceAudit(report, customRules)
        val conflictsByCat = (audit.universalCodeConflicts + audit.subFlagCodeConflicts + audit.missingCodeIssues + audit.invalidCharIssues)
            .groupBy { it.category }
        val violationsByCat = audit.customRuleViolations.groupBy { it.category }

        return targetCats.map { cat ->
            val catFlags = newFlags.filter { it.category == cat }
            val conflicts = conflictsByCat[cat]?.size ?: 0
            val ruleV = violationsByCat[cat]?.size ?: 0
            val failedEstimate = minOf(catFlags.size, conflicts + ruleV)
            val valid = (catFlags.size - failedEstimate).coerceAtLeast(0)
            val passPct = if (catFlags.isEmpty()) 100 else ((valid.toFloat() / catFlags.size.toFloat()) * 100f).toInt()
            CategoryValidationResult(
                categoryName = cat,
                totalFlags = catFlags.size,
                validFlags = valid,
                conflictsCount = conflicts,
                ruleViolationsCount = ruleV,
                passRatePercent = passPct
            )
        }.sortedBy { it.passRatePercent }
    }

    /**
     * #35, #36, #37, #38, #39 Specialized Exports (Multi-Category, Selected Universal Flags, Selected Subflags, Category Comparison, Full Audit Report).
     */
    fun generateMultiCategoryExport(
        report: ComparisonReport,
        categories: Set<String>,
        format: ExportFileFormat
    ): String {
        val items = if (categories.isEmpty()) report.catalogFlags else report.catalogFlags.filter { categories.contains(it.category) }
        val title = if (categories.isEmpty()) "All Categories" else "Categories (${categories.size}): ${categories.take(3).joinToString(", ")}"
        return MappingIntelligenceAnalyzer.generateCatalogListExport(title, items, format)
    }

    fun generateSelectedUniversalFlagsExport(
        items: List<CatalogFlagItem>,
        format: ExportFileFormat
    ): String {
        return MappingIntelligenceAnalyzer.generateCatalogListExport(
            title = "Selected Universal Flags (${items.size})",
            items = items,
            format = format
        )
    }

    fun generateSelectedSubFlagsExport(
        report: ComparisonReport,
        selectedSubKeys: Set<String>, // format: "parentFlag::subFlagName"
        format: ExportFileFormat
    ): String {
        val matched = ArrayList<Triple<String, String, com.example.model.CatalogSubFlagDetail>>()
        for (item in report.catalogFlags) {
            for (sub in item.subFlags) {
                if (selectedSubKeys.contains("${item.name}::${sub.name}")) {
                    matched.add(Triple(item.name, item.category, sub))
                }
            }
        }
        if (format == ExportFileFormat.JSON) {
            return JSONObject().apply {
                put("title", "Selected Subflags Export")
                put("count", matched.size)
                put("subFlags", JSONArray().apply {
                    matched.forEach { (parent, cat, sub) ->
                        put(JSONObject().apply {
                            put("parentFlag", parent)
                            put("category", cat)
                            put("subFlagName", sub.name)
                            put("oldCode", sub.oldCode ?: JSONObject.NULL)
                            put("newCode", sub.newCode ?: JSONObject.NULL)
                            put("status", sub.status.name)
                        })
                    }
                })
            }.toString(2)
        }
        return buildString {
            appendLine("=== Selected Subflags Export (${matched.size}) ===")
            matched.forEach { (parent, cat, sub) ->
                appendLine("[${sub.status.label}] $parent -> ${sub.name} | Old=${sub.oldCode ?: "-"} New=${sub.newCode ?: "-"} | $cat")
            }
        }
    }

    fun generateCategoryComparisonReport(
        report: ComparisonReport,
        categoryName: String,
        format: ExportFileFormat
    ): String {
        val catItems = report.catalogFlags.filter { it.category == categoryName }
        val analytics = report.categoryAnalytics.firstOrNull { it.categoryName == categoryName }
        val newFlags = catItems.filter { it.status == FlagChangeStatus.NEW }
        val remFlags = catItems.filter { it.status == FlagChangeStatus.REMOVED }
        val updFlags = catItems.filter { it.status == FlagChangeStatus.UPDATED }

        if (format == ExportFileFormat.JSON) {
            return JSONObject().apply {
                put("reportType", "Category Comparison Report")
                put("category", categoryName)
                put("oldSource", report.summary.oldSourceName)
                put("newSource", report.summary.newSourceName)
                put("oldCount", analytics?.oldCount ?: 0)
                put("newCount", analytics?.newCount ?: 0)
                put("newFlagsCount", newFlags.size)
                put("removedFlagsCount", remFlags.size)
                put("updatedFlagsCount", updFlags.size)
                put("flags", JSONArray().apply {
                    catItems.forEach { item ->
                        put(JSONObject().apply {
                            put("name", item.name)
                            put("oldCode", item.oldCode ?: JSONObject.NULL)
                            put("newCode", item.newCode ?: JSONObject.NULL)
                            put("status", item.status.name)
                            put("subFlagCount", item.subFlags.size)
                        })
                    }
                })
            }.toString(2)
        }
        return buildString {
            appendLine("=== Category Comparison Report: $categoryName ===")
            appendLine("Old: ${report.summary.oldSourceName} -> New: ${report.summary.newSourceName}")
            appendLine("Flags: Old=${analytics?.oldCount ?: 0}, New=${analytics?.newCount ?: 0} | +${newFlags.size} New, -${remFlags.size} Removed, ~${updFlags.size} Updated")
            appendLine()
            catItems.forEach { item ->
                appendLine("[${item.status.label}] ${item.name} (Old=${item.oldCode ?: "-"}, New=${item.newCode ?: "-"}, ${item.subFlags.size} subs)")
            }
        }
    }

    fun generateGovernanceAuditReport(
        report: ComparisonReport,
        audit: MappingGovernanceAuditReport,
        forecast: GrowthForecastReport?,
        format: ExportFileFormat
    ): String {
        if (format == ExportFileFormat.JSON) {
            return JSONObject().apply {
                put("reportType", "MetaTools Mapping Governance Audit")
                put("generatedAt", SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date()))
                put("oldSource", audit.oldVersionIdentity.sourceName)
                put("newSource", audit.newVersionIdentity.sourceName)
                put("oldVersionDetected", audit.oldVersionIdentity.detectedAppVersion ?: JSONObject.NULL)
                put("newVersionDetected", audit.newVersionIdentity.detectedAppVersion ?: JSONObject.NULL)
                put("integrityScore", audit.integrityScore)
                put("consistencyScore", audit.consistencyScore)
                put("universalCodeConflictsCount", audit.universalCodeConflicts.size)
                put("subFlagCodeConflictsCount", audit.subFlagCodeConflicts.size)
                put("orphanedSubFlagsCount", audit.orphanedSubFlags.size)
                put("missingCodesCount", audit.missingCodeIssues.size)
                put("invalidCharsCount", audit.invalidCharIssues.size)
                put("unclassifiedSuggestionsCount", audit.unclassifiedSuggestions.size)
                put("categoryMigrationsCount", audit.categoryMigrations.size)
                put("customRuleViolationsCount", audit.customRuleViolations.size)
                if (forecast != null) {
                    put("forecastTrend", forecast.trendDirection)
                    put("projectedNext1Release", forecast.projectedNext1Release)
                    put("projectedNext3Releases", forecast.projectedNext3Releases)
                }
            }.toString(2)
        }

        return buildString {
            appendLine("=== MetaTools Mapping Governance Audit Report ===")
            appendLine("Old: ${audit.oldVersionIdentity.sourceName} [Hash: ${audit.oldVersionIdentity.fingerprintHash}]")
            appendLine("New: ${audit.newVersionIdentity.sourceName} [Hash: ${audit.newVersionIdentity.fingerprintHash}]")
            appendLine("Integrity Score: ${audit.integrityScore}% | Consistency Score: ${audit.consistencyScore}%")
            appendLine("Parent Validation: ${audit.parentValidationPassedCount} passed, ${audit.parentValidationFailedCount} issues")
            appendLine("Conflicts: Universal=${audit.universalCodeConflicts.size}, Subflag=${audit.subFlagCodeConflicts.size}, CrossCat=${audit.crossCategoryDuplicates.size}")
            appendLine("Structural Issues: Orphans=${audit.orphanedSubFlags.size}, MissingCodes=${audit.missingCodeIssues.size}, InvalidChars=${audit.invalidCharIssues.size}")
            appendLine("Category Balance Score: ${audit.categoryBalance.balanceScore}% | Largest: ${audit.categoryBalance.topCategoryName} (${audit.categoryBalance.topCategoryCount})")
            if (forecast != null) {
                appendLine("Growth Forecast (${forecast.trendDirection}): Next 1=${forecast.projectedNext1Release}, Next 3=${forecast.projectedNext3Releases}")
            }
            if (audit.customRuleViolations.isNotEmpty()) {
                appendLine("\n--- Custom Rule Violations (${audit.customRuleViolations.size}) ---")
                audit.customRuleViolations.take(40).forEach { v ->
                    appendLine("  • [${v.ruleName}] ${v.flagName} (${v.flagCode}): ${v.detail}")
                }
            }
            if (audit.unclassifiedSuggestions.isNotEmpty()) {
                appendLine("\n--- Unclassified Flag Suggestions (${audit.unclassifiedSuggestions.size}) ---")
                audit.unclassifiedSuggestions.take(40).forEach { s ->
                    appendLine("  • ${s.flagName} -> Suggested: ${s.suggestedCategory} (${s.confidenceScore}%)")
                }
            }
        }
    }

    // --- Local Persistence for Snapshots (#4, #5), Custom Rules (#33), & Filter/Sort Prefs (#40) ---

    fun saveCustomRules(context: Context, rules: List<CustomValidationRule>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val arr = JSONArray()
        rules.forEach { r ->
            arr.put(JSONObject().apply {
                put("id", r.id)
                put("name", r.name)
                put("type", r.type.name)
                put("patternOrValue", r.patternOrValue)
                put("targetCategory", r.targetCategory)
                put("isEnabled", r.isEnabled)
            })
        }
        prefs.edit().putString(KEY_RULES, arr.toString()).apply()
    }

    fun loadCustomRules(context: Context): List<CustomValidationRule> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_RULES, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { idx ->
                val o = arr.getJSONObject(idx)
                CustomValidationRule(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    type = runCatching { CustomRuleType.valueOf(o.getString("type")) }.getOrDefault(CustomRuleType.REQUIRED_PREFIX),
                    patternOrValue = o.getString("patternOrValue"),
                    targetCategory = o.optString("targetCategory", "All Categories"),
                    isEnabled = o.optBoolean("isEnabled", true)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveFilterPreferences(context: Context, prefsModel: CompareFilterPreferences) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val obj = JSONObject().apply {
            put("sortOption", prefsModel.sortOption.name)
            put("displayMode", prefsModel.displayMode.name)
            put("scopeFilter", prefsModel.scopeFilter.name)
            put("quickFilter", prefsModel.quickFilter.name)
            put("namespaceFilter", prefsModel.namespaceFilter)
            put("onlyInOneMapping", prefsModel.onlyInOneMapping)
            put("favoritesOnly", prefsModel.favoritesOnly)
            put("selectedCategories", JSONArray(prefsModel.selectedCategories.toList()))
            put("expandAllCategories", prefsModel.expandAllCategories)
        }
        prefs.edit().putString(KEY_FILTER_PREFS, obj.toString()).apply()
    }

    fun loadFilterPreferences(context: Context): CompareFilterPreferences {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_FILTER_PREFS, null) ?: return CompareFilterPreferences()
        return try {
            val o = JSONObject(raw)
            val catsArr = o.optJSONArray("selectedCategories")
            val cats = HashSet<String>()
            if (catsArr != null) {
                for (i in 0 until catsArr.length()) cats.add(catsArr.getString(i))
            }
            CompareFilterPreferences(
                sortOption = runCatching { CatalogSortOption.valueOf(o.optString("sortOption")) }.getOrDefault(CatalogSortOption.ALPHABETICAL),
                displayMode = runCatching { CatalogDisplayMode.valueOf(o.optString("displayMode")) }.getOrDefault(CatalogDisplayMode.EXPANDED),
                scopeFilter = runCatching { CatalogScopeFilter.valueOf(o.optString("scopeFilter")) }.getOrDefault(CatalogScopeFilter.ALL),
                quickFilter = runCatching { CompareQuickFilter.valueOf(o.optString("quickFilter")) }.getOrDefault(CompareQuickFilter.ALL),
                namespaceFilter = o.optString("namespaceFilter", "All"),
                onlyInOneMapping = o.optBoolean("onlyInOneMapping", false),
                favoritesOnly = o.optBoolean("favoritesOnly", false),
                selectedCategories = cats,
                expandAllCategories = o.optBoolean("expandAllCategories", false)
            )
        } catch (_: Exception) {
            CompareFilterPreferences()
        }
    }

    private fun snapshotDir(context: Context): File =
        File(context.filesDir, "mapping_snapshots").apply { if (!exists()) mkdirs() }

    fun createSnapshot(
        context: Context,
        label: String,
        report: ComparisonReport,
        audit: MappingGovernanceAuditReport
    ): MappingSnapshotRecord {
        val ts = System.currentTimeMillis()
        val id = "snap_$ts"
        val file = File(snapshotDir(context), "$id.json")
        file.writeText(MappingCompareEngine.serializeSnapshot(report))

        val catCounts = report.categoryAnalytics.filter { it.newCount > 0 }.associate { it.categoryName to it.newCount }
        val record = MappingSnapshotRecord(
            id = id,
            label = label.ifBlank { "Snapshot ${SimpleDateFormat("MM-dd HH:mm", Locale.US).format(Date(ts))}" },
            sourceName = report.summary.newSourceName,
            totalFlags = report.summary.totalNewFlags,
            totalSubFlags = report.summary.totalNewSubFlags,
            healthScore = report.summary.newHealthScore,
            integrityScore = audit.integrityScore,
            consistencyScore = audit.consistencyScore,
            versionTag = audit.newVersionIdentity.detectedAppVersion ?: audit.newVersionIdentity.detectedReleaseTag,
            fingerprintHash = audit.newVersionIdentity.fingerprintHash,
            timestamp = ts,
            categoryCounts = catCounts
        )
        val list = loadSnapshots(context).toMutableList()
        list.add(0, record)
        val trimmed = list.take(25)
        saveSnapshotsIndex(context, trimmed)
        return record
    }

    fun loadSnapshots(context: Context): List<MappingSnapshotRecord> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_SNAPSHOT_INDEX, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val catObj = o.optJSONObject("categoryCounts")
                val catMap = HashMap<String, Int>()
                if (catObj != null) {
                    val keys = catObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        catMap[k] = catObj.optInt(k, 0)
                    }
                }
                MappingSnapshotRecord(
                    id = o.getString("id"),
                    label = o.getString("label"),
                    sourceName = o.getString("sourceName"),
                    totalFlags = o.optInt("totalFlags", 0),
                    totalSubFlags = o.optInt("totalSubFlags", 0),
                    healthScore = o.optInt("healthScore", 100),
                    integrityScore = o.optInt("integrityScore", 100),
                    consistencyScore = o.optInt("consistencyScore", 100),
                    versionTag = o.optString("versionTag").takeIf { it.isNotBlank() && it != "null" },
                    fingerprintHash = o.optString("fingerprintHash", ""),
                    timestamp = o.optLong("timestamp", 0L),
                    categoryCounts = catMap
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun restoreSnapshotReport(context: Context, snapshotId: String): ComparisonReport? {
        val file = File(snapshotDir(context), "$snapshotId.json")
        if (!file.exists()) return null
        return MappingCompareEngine.deserializeSnapshot(file.readText())
    }

    fun deleteSnapshot(context: Context, snapshotId: String): List<MappingSnapshotRecord> {
        File(snapshotDir(context), "$snapshotId.json").delete()
        val updated = loadSnapshots(context).filterNot { it.id == snapshotId }
        saveSnapshotsIndex(context, updated)
        return updated
    }

    private fun saveSnapshotsIndex(context: Context, list: List<MappingSnapshotRecord>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val arr = JSONArray()
        list.forEach { r ->
            arr.put(JSONObject().apply {
                put("id", r.id)
                put("label", r.label)
                put("sourceName", r.sourceName)
                put("totalFlags", r.totalFlags)
                put("totalSubFlags", r.totalSubFlags)
                put("healthScore", r.healthScore)
                put("integrityScore", r.integrityScore)
                put("consistencyScore", r.consistencyScore)
                put("versionTag", r.versionTag ?: "")
                put("fingerprintHash", r.fingerprintHash)
                put("timestamp", r.timestamp)
                put("categoryCounts", JSONObject(r.categoryCounts))
            })
        }
        prefs.edit().putString(KEY_SNAPSHOT_INDEX, arr.toString()).apply()
    }
}
