package com.example.model

import java.util.UUID

enum class ClassificationConfidence(val label: String) {
    HIGH("High"),
    MEDIUM("Medium"),
    LOW("Low"),
    UNCLASSIFIED("Unclassified")
}

enum class CustomRuleType(val label: String) {
    REQUIRED_PREFIX("Required Prefix"),
    FORBIDDEN_SUBSTRING("Forbidden Substring"),
    NAME_REGEX("Flag Name Regex"),
    MIN_SUBFLAGS("Min Subflags Count"),
    MAX_SUBFLAGS("Max Subflags Count"),
    NUMERIC_CODE_REQUIRED("Numeric Code Only")
}

data class CustomValidationRule(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val type: CustomRuleType,
    val patternOrValue: String,
    val targetCategory: String = "All Categories",
    val isEnabled: Boolean = true
)

data class RuleViolationItem(
    val ruleName: String,
    val ruleType: CustomRuleType,
    val flagName: String,
    val flagCode: String,
    val category: String,
    val detail: String
)

data class ThreeWayFlagEntry(
    val flagName: String,
    val category: String,
    val baseCode: String?,
    val sourceACode: String?,
    val sourceBCode: String?,
    val baseSubCount: Int,
    val sourceASubCount: Int,
    val sourceBSubCount: Int,
    val resolutionStatus: String // "IDENTICAL", "ONLY_IN_A", "ONLY_IN_B", "REMOVED_IN_BOTH", "CONFLICT_A_B", "UPDATED_AGREE"
)

data class ThreeWayComparisonReport(
    val baseName: String,
    val sourceAName: String,
    val sourceBName: String,
    val totalUniqueFlags: Int,
    val identicalAllThree: Int,
    val addedInAOnly: Int,
    val addedInBOnly: Int,
    val addedInBothAgree: Int,
    val conflictBetweenAAndB: Int,
    val removedFromBase: Int,
    val entries: List<ThreeWayFlagEntry>
)

data class MappingVersionIdentity(
    val sourceName: String,
    val detectedAppVersion: String?,
    val detectedReleaseTag: String?,
    val fingerprintHash: String,
    val flagCount: Int,
    val subFlagCount: Int
)

data class StructuralConflictItem(
    val conflictKind: String, // "UNIVERSAL_CODE", "SUBFLAG_CODE", "CROSS_CATEGORY", "DUPLICATE_NAMESPACE", "ORPHAN_SUBFLAG", "MISSING_CODE", "INVALID_CHAR"
    val severity: String, // "HIGH", "MEDIUM", "LOW"
    val flagName: String,
    val flagCode: String,
    val subFlagName: String = "",
    val subFlagCode: String = "",
    val category: String = "",
    val description: String,
    val sourceSide: String = "New"
)

data class NamespaceConsistencyItem(
    val namespace: String,
    val totalFlags: Int,
    val snakeCaseCount: Int,
    val camelOrMixedCount: Int,
    val invalidCharCount: Int,
    val consistencyPercent: Int,
    val dominantCategory: String
)

data class CategoryConfidenceSummary(
    val category: String,
    val totalFlags: Int,
    val highCount: Int,
    val mediumCount: Int,
    val lowCount: Int,
    val averageConfidenceScore: Int
)

data class UnclassifiedSuggestionItem(
    val flagName: String,
    val flagCode: String,
    val suggestedCategory: String,
    val confidenceScore: Int,
    val reason: String
)

data class CategoryMigrationItem(
    val flagName: String,
    val oldCategory: String,
    val newCategory: String,
    val oldCode: String?,
    val newCode: String?,
    val migrationReason: String
)

data class FlagRelationshipEdge(
    val fromFlag: String,
    val toFlag: String,
    val relationshipType: String, // "SHARED_CODE", "REPARENTED_SUBFLAG", "SHARED_SUBFLAG", "COMMON_STEM"
    val label: String
)

data class SubFlagRelationshipItem(
    val subFlagName: String,
    val parentFlags: List<String>,
    val parentCategories: List<String>,
    val distinctCodes: List<String>
)

data class CategoryDependencyItem(
    val categoryA: String,
    val categoryB: String,
    val sharedSubFlagsCount: Int,
    val sharedPrefixesCount: Int,
    val sampleSharedTokens: List<String>
)

data class CategoryBalanceMetrics(
    val activeCategoriesCount: Int,
    val emptyCategoriesCount: Int,
    val meanFlagsPerCategory: Float,
    val medianFlagsPerCategory: Int,
    val topCategoryName: String,
    val topCategoryCount: Int,
    val topCategorySharePercent: Float,
    val balanceScore: Int,
    val largestCategories: List<CategoryAnalyticsItem>
)

data class GrowthForecastReport(
    val basedOnSnapshotsCount: Int,
    val avgDeltaFlagsPerRelease: Float,
    val avgDeltaSubFlagsPerRelease: Float,
    val currentTotalFlags: Int,
    val projectedNext1Release: Int,
    val projectedNext3Releases: Int,
    val projectedNext5Releases: Int,
    val trendDirection: String // "GROWING", "SHRINKING", "STABLE"
)

data class MappingSnapshotRecord(
    val id: String,
    val label: String,
    val sourceName: String,
    val totalFlags: Int,
    val totalSubFlags: Int,
    val healthScore: Int,
    val integrityScore: Int,
    val consistencyScore: Int,
    val versionTag: String?,
    val fingerprintHash: String,
    val timestamp: Long,
    val categoryCounts: Map<String, Int> = emptyMap()
)

data class FlagActivityHistoryItem(
    val flagName: String,
    val snapshotLabel: String,
    val status: String,
    val code: String?,
    val subFlagCount: Int,
    val timestamp: Long
)

data class FrequentlyModifiedFlagItem(
    val flagName: String,
    val category: String,
    val modificationCount: Int,
    val totalAppearances: Int,
    val latestStatus: String
)

data class CategoryValidationResult(
    val categoryName: String,
    val totalFlags: Int,
    val validFlags: Int,
    val conflictsCount: Int,
    val ruleViolationsCount: Int,
    val passRatePercent: Int
)

data class MappingGovernanceAuditReport(
    val oldVersionIdentity: MappingVersionIdentity,
    val newVersionIdentity: MappingVersionIdentity,
    val integrityScore: Int,
    val consistencyScore: Int,
    val universalCodeConflicts: List<StructuralConflictItem>,
    val subFlagCodeConflicts: List<StructuralConflictItem>,
    val crossCategoryDuplicates: List<StructuralConflictItem>,
    val duplicateNamespaceIssues: List<StructuralConflictItem>,
    val orphanedSubFlags: List<StructuralConflictItem>,
    val missingCodeIssues: List<StructuralConflictItem>,
    val invalidCharIssues: List<StructuralConflictItem>,
    val parentValidationPassedCount: Int,
    val parentValidationFailedCount: Int,
    val namespaceConsistency: List<NamespaceConsistencyItem>,
    val categoryConfidence: List<CategoryConfidenceSummary>,
    val unclassifiedSuggestions: List<UnclassifiedSuggestionItem>,
    val categoryMigrations: List<CategoryMigrationItem>,
    val universalRelationships: List<FlagRelationshipEdge>,
    val subFlagRelationships: List<SubFlagRelationshipItem>,
    val categoryDependencies: List<CategoryDependencyItem>,
    val categoryBalance: CategoryBalanceMetrics,
    val customRuleViolations: List<RuleViolationItem>
)

data class CompareFilterPreferences(
    val sortOption: CatalogSortOption = CatalogSortOption.ALPHABETICAL,
    val displayMode: CatalogDisplayMode = CatalogDisplayMode.EXPANDED,
    val scopeFilter: CatalogScopeFilter = CatalogScopeFilter.ALL,
    val quickFilter: CompareQuickFilter = CompareQuickFilter.ALL,
    val namespaceFilter: String = "All",
    val onlyInOneMapping: Boolean = false,
    val favoritesOnly: Boolean = false,
    val selectedCategories: Set<String> = emptySet(),
    val expandAllCategories: Boolean = false
)
