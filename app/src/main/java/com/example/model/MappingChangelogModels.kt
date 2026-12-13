package com.example.model

import java.util.UUID

/**
 * Sorting and ordering options for Smart Changelog generation & preview.
 */
enum class ChangelogSortMode(val label: String) {
    ALPHABETICAL("Alphabetical (A–Z)"),
    STABLE_ID("Stable ID"),
    ORIGINAL("Mapping Order")
}

enum class CategoryOrderMode(val label: String) {
    METACONFIG_ORDER("MetaTools Default"),
    ALPHABETICAL("Alphabetical"),
    CHANGE_VOLUME_DESC("Most Changed First"),
    CUSTOM("Custom Order")
}

enum class ChangelogExportFormat(val extension: String, val mimeType: String, val label: String) {
    TXT("txt", "text/plain", "TXT"),
    JSON("json", "application/json", "JSON"),
    HTML("html", "text/html", "HTML")
}

enum class ChangelogSectionType(val title: String) {
    HEADER("Application & Version"),
    WHATS_NEW("What's New"),
    UPDATED_FLAGS("Updated Flags"),
    REMOVED("Removed"),
    SUMMARY("Summary"),
    COMPLETE("Complete Changelog")
}

/**
 * Editable template & formatting configuration for Smart Changelog Generator.
 */
data class ChangelogTemplateConfig(
    val id: String = "tpl_default",
    val name: String = "Default",
    val isBuiltIn: Boolean = false,
    val showApplication: Boolean = true,
    val showVersion: Boolean = true,
    val showWhatsNew: Boolean = true,
    val showUpdatedFlags: Boolean = true,
    val showRemoved: Boolean = true,
    val showSummary: Boolean = true,
    val showExtendedSummary: Boolean = true,
    val includeStableIds: Boolean = true,
    val includeSubFlagCodesInUpdated: Boolean = false,
    val includeUniversalCodeChangesInUpdated: Boolean = true,
    val hideEmptySections: Boolean = false,
    val hideEmptyCategories: Boolean = true,
    val compactFormat: Boolean = false,
    val sortMode: ChangelogSortMode = ChangelogSortMode.ALPHABETICAL,
    val categoryOrderMode: CategoryOrderMode = CategoryOrderMode.METACONFIG_ORDER,
    val customCategoryOrder: List<String> = emptyList(),
    val applicationLabel: String = "Application",
    val versionLabel: String = "Version",
    val whatsNewTitle: String = "What's New",
    val updatedFlagsTitle: String = "Updated Flags",
    val removedTitle: String = "Removed",
    val summaryTitle: String = "Summary",
    val customSectionTitle: String = "",
    val customSectionBody: String = ""
)

data class ChangelogUniversalEntry(
    val name: String,
    val code: String,
    val category: String
)

data class ChangelogSubFlagDelta(
    val name: String,
    val oldCode: String? = null,
    val newCode: String? = null,
    val isAdded: Boolean = false,
    val isRemoved: Boolean = false,
    val isCodeChanged: Boolean = false
)

data class ChangelogUpdatedParentEntry(
    val universalFlagName: String,
    val oldCode: String?,
    val newCode: String?,
    val category: String,
    val addedSubFlags: List<ChangelogSubFlagDelta> = emptyList(),
    val removedSubFlags: List<ChangelogSubFlagDelta> = emptyList(),
    val modifiedSubFlags: List<ChangelogSubFlagDelta> = emptyList()
)

data class ChangelogSummaryCounts(
    val newFlagsCount: Int = 0,
    val newSubFlagsCount: Int = 0,
    val removedFlagsCount: Int = 0,
    val removedSubFlagsCount: Int = 0,
    val modifiedUniversalFlagsCount: Int = 0,
    val modifiedSubFlagsCount: Int = 0,
    val unchangedUniversalFlagsCount: Int = 0,
    val unchangedSubFlagsCount: Int = 0
)

/**
 * Structured representation of a generated or edited Smart Changelog.
 * Preserves category grouping, manual edits, and strict separation of New / Updated / Removed.
 */
data class ChangelogDocument(
    val application: String = "Instagram",
    val version: String = "",
    val whatsNewByCategory: LinkedHashMap<String, List<ChangelogUniversalEntry>> = linkedMapOf(),
    val updatedFlagsByCategory: LinkedHashMap<String, List<ChangelogUpdatedParentEntry>> = linkedMapOf(),
    val removedByCategory: LinkedHashMap<String, List<ChangelogUniversalEntry>> = linkedMapOf(),
    val summary: ChangelogSummaryCounts = ChangelogSummaryCounts(),
    val categoryDisplayOverrides: Map<String, String> = emptyMap(),
    val summaryLabelOverrides: Map<String, String> = emptyMap(),
    val customSectionTitle: String = "",
    val customSectionBody: String = "",
    val rawTextOverride: String? = null,
    val isManuallyEdited: Boolean = false,
    val generatedAt: Long = System.currentTimeMillis()
)

data class ChangelogEditorSnapshot(
    val document: ChangelogDocument,
    val description: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class SavedChangelogRevision(
    val revisionNumber: Int,
    val savedAt: Long,
    val application: String,
    val version: String,
    val txtContent: String,
    val note: String = ""
)

data class SavedChangelogRecord(
    val id: String = "chg_${UUID.randomUUID().toString().take(8)}",
    val title: String,
    val application: String,
    val version: String,
    val oldSourceName: String,
    val newSourceName: String,
    val txtContent: String,
    val jsonContent: String,
    val htmlContent: String,
    val templateId: String = "tpl_default",
    val summary: ChangelogSummaryCounts = ChangelogSummaryCounts(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isFavorite: Boolean = false,
    val isPinned: Boolean = false,
    val revisions: List<SavedChangelogRevision> = emptyList()
)

data class ChangelogDiffLine(
    val kind: String, // "ADDED", "REMOVED", "SAME"
    val text: String
)

data class ChangelogCompareResult(
    val leftTitle: String,
    val rightTitle: String,
    val addedLinesCount: Int,
    val removedLinesCount: Int,
    val unchangedLinesCount: Int,
    val lines: List<ChangelogDiffLine>
)

// =========================================================================
// Advanced Comparison Controls, Analytics & Mapping Version History Models
// =========================================================================

enum class CompareScopeMode(val label: String) {
    ALL_CHANGES("All Flags"),
    ACTUAL_CHANGES_ONLY("Actual Changes Only"),
    CODE_CHANGES_ONLY("Code Changes Only"),
    RENAME_CANDIDATES_ONLY("Potential Renames"),
    PARENT_CHILD_ONLY("Parent-Child Moves"),
    ADDED_AND_REMOVED_ONLY("Added & Removed Only")
}

data class ComparisonFilterConfig(
    val id: String = "flt_default",
    val name: String = "Default Filter",
    val scopeMode: CompareScopeMode = CompareScopeMode.ALL_CHANGES,
    val includedCategories: Set<String> = emptySet(),
    val excludedCategories: Set<String> = emptySet(),
    val excludedUniversalNames: Set<String> = emptySet(),
    val excludedSubFlagNames: Set<String> = emptySet(),
    val compareCodesOnly: Boolean = false,
    val compareNamesOnly: Boolean = false,
    val hideUnchanged: Boolean = false
)

data class MappingAnalyticsSummaryMetrics(
    val oldUniversalCount: Int,
    val newUniversalCount: Int,
    val oldSubFlagCount: Int,
    val newSubFlagCount: Int,
    val newUniversalCountDelta: Int,
    val removedUniversalCount: Int,
    val modifiedUniversalCount: Int,
    val unchangedUniversalCount: Int,
    val newSubFlagsCount: Int,
    val removedSubFlagsCount: Int,
    val modifiedSubFlagsCount: Int,
    val unchangedSubFlagsCount: Int,
    val totalMappingGrowthPercent: Float,
    val subFlagGrowthPercent: Float,
    val mappingChangePercent: Float,
    val addedToRemovedRatioText: String,
    val mappingCoveragePercent: Float,
    val duplicateCount: Int,
    val validationErrorsCount: Int,
    val potentialRenamesCount: Int,
    val completionStatus: String
)

/**
 * Saved mapping version entry in Mapping History & Version Tracking.
 * `userVersion` is strictly null unless explicitly supplied by the user — never fabricated.
 */
data class SavedMappingVersionEntry(
    val id: String = "ver_${UUID.randomUUID().toString().take(8)}",
    val label: String,
    val sourceName: String,
    val userVersion: String? = null,
    val importedAt: Long = System.currentTimeMillis(),
    val universalCount: Int = 0,
    val subFlagCount: Int = 0,
    val fingerprintSha256: String = "",
    val byteSize: Long = 0L,
    val healthScore: Int = 100
)

data class FlagTimelinePoint(
    val versionId: String,
    val versionLabel: String,
    val userVersion: String?,
    val timestamp: Long,
    val status: String, // "FIRST_SEEN", "MODIFIED", "PRESENT", "REMOVED"
    val code: String?,
    val category: String?,
    val subFlagCount: Int
)

data class FlagVersionLifecycle(
    val flagName: String,
    val scope: String, // "UNIVERSAL" or "SUBFLAG"
    val parentFlagName: String? = null,
    val firstSeenLabel: String,
    val firstSeenVersion: String?,
    val firstSeenTimestamp: Long,
    val lastSeenLabel: String,
    val lastSeenVersion: String?,
    val lastSeenTimestamp: Long,
    val lastModifiedLabel: String?,
    val lastModifiedVersion: String?,
    val removedLabel: String?,
    val removedVersion: String?,
    val points: List<FlagTimelinePoint>
)

// =========================================================================
// Flag Analysis Advanced Search & Edit Models
// =========================================================================

enum class FlagAnalysisSearchMode(val label: String) {
    PARTIAL("Partial"),
    EXACT("Exact"),
    PREFIX("Prefix"),
    SUFFIX("Suffix")
}

enum class FlagAnalysisMatchKind(val badgeLabel: String) {
    NONE(""),
    PARENT_MATCH("Universal Match"),
    SUBFLAG_MATCH("Sub-Flag Match"),
    BOTH_PARENT_AND_SUB("Parent + Sub Match"),
    CATEGORY_MATCH("Category Match")
}

data class FlagAnalysisDisplayItem(
    val flag: AnalyzedUniversalFlag,
    val matchKind: FlagAnalysisMatchKind = FlagAnalysisMatchKind.NONE,
    val matchingSubCodes: Set<String> = emptySet(),
    val totalStateFilteredSubCount: Int = flag.subFlags.size,
    val showAllSubsExpanded: Boolean = false
)
