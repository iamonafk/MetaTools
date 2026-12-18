package com.example.model

import java.util.UUID

// =========================================================================
// Part A — Mapping Merge System Models (Settings -> Mapping File Options)
// =========================================================================

enum class IncomingMappingFormat(val label: String) {
    METATOOLS_COLON_ARRAY("MetaTools Colon Array"),
    STRUCTURED_MAPPING_JSON("Structured Mapping Object"),
    KEYED_OBJECT_MAP("Keyed JSON Map"),
    UNKNOWN("Unsupported / Invalid")
}

enum class MergeDiffKind(val label: String) {
    NEW_UNIVERSAL("New Flags"),
    NEW_SUBFLAG("New Sub-Flags"),
    UPDATED_UNIVERSAL("Updated Flags"),
    UPDATED_SUBFLAG("Updated Sub-Flags"),
    UNCHANGED("Unchanged"),
    REMOVED_OUTDATED("Removed / Outdated"),
    DUPLICATE("Duplicates"),
    CONFLICT("Conflicts"),
    INVALID("Invalid"),
    SKIPPED("Skipped")
}

enum class MergeConflictKind(val label: String) {
    NONE("None"),
    SAME_CODE_DIFF_NAME("Same ID / Different Name"),
    SAME_NAME_DIFF_CODE("Same Name / Different ID"),
    DUPLICATE_IN_INCOMING("Duplicate in Incoming"),
    SUBFLAG_COLLISION("Sub-Flag Code Conflict")
}

enum class MergeConflictResolution(val label: String, val description: String) {
    KEEP_BASE("Keep Active Base", "Preserve existing active mapping entry on conflict"),
    PREFER_INCOMING("Prefer Incoming", "Use incoming entry details when selected"),
    SKIP_CONFLICTS("Skip Conflicts", "Leave conflicting entries untouched")
}

enum class MergeExecutionMode(val label: String, val description: String) {
    FULL_ADDITIVE(
        "Additive Safe Merge",
        "Add new Universal Flags & Sub-Flags while preserving all existing base entries"
    ),
    NEW_FLAGS_ONLY(
        "New Universal Flags Only",
        "Import only brand-new Universal Flags; keep existing ones unchanged"
    ),
    NEW_SUBFLAGS_ONLY(
        "New Sub-Flags Only",
        "Attach only new Sub-Flags onto existing matching Universal Flags"
    ),
    UPDATE_METADATA(
        "Additive + Update Matching",
        "Add new items and apply selected metadata/name updates on matching entries"
    ),
    STRICT_CONFIRMED_SYNC(
        "Confirmed Sync (Allow Removals)",
        "Add/update selected items and remove only explicitly selected Outdated entries"
    )
}

data class MergeLineIssue(
    val entryIndex: Int,
    val rawSnippet: String,
    val reason: String,
    val severity: String = "ERROR"
)

data class MergePreviewEntry(
    val id: String,
    val diffKind: MergeDiffKind,
    val universalCode: String,
    val universalName: String,
    val category: String,
    val subCode: String? = null,
    val subName: String? = null,
    val baseSummary: String,
    val incomingSummary: String,
    val conflictKind: MergeConflictKind = MergeConflictKind.NONE,
    val isSelectable: Boolean = true,
    val isSelected: Boolean = false,
    val incomingSubFlags: List<SubFlag> = emptyList(),
    val matchedBaseCode: String? = null
)

data class MergeCategoryBreakdown(
    val category: String,
    val newCount: Int,
    val updatedCount: Int,
    val conflictCount: Int,
    val removedCount: Int,
    val unchangedCount: Int
)

data class MergePreviewReport(
    val incomingSourceName: String,
    val incomingFormat: IncomingMappingFormat,
    val incomingByteSize: Long,
    val incomingSha256: String,
    val baseSourceName: String,
    val baseIsCustom: Boolean,
    val baseUniversalCount: Int,
    val baseSubFlagCount: Int,
    val isValid: Boolean,
    val validationError: String? = null,
    val rawIncomingEntriesCount: Int = 0,
    val parsedIncomingUniversalCount: Int = 0,
    val parsedIncomingSubFlagCount: Int = 0,
    val lineIssues: List<MergeLineIssue> = emptyList(),
    val newUniversalCount: Int = 0,
    val newSubFlagCount: Int = 0,
    val updatedUniversalCount: Int = 0,
    val updatedSubFlagCount: Int = 0,
    val unchangedCount: Int = 0,
    val removedOutdatedCount: Int = 0,
    val duplicateCount: Int = 0,
    val conflictCount: Int = 0,
    val invalidCount: Int = 0,
    val skippedCount: Int = 0,
    val categoryBreakdown: List<MergeCategoryBreakdown> = emptyList(),
    val entries: List<MergePreviewEntry> = emptyList(),
    val incomingParsedFlags: List<UniversalFlag> = emptyList()
)

data class MappingMergeResult(
    val success: Boolean,
    val message: String,
    val snapshotId: String? = null,
    val mergedUniversalCount: Int = 0,
    val mergedSubFlagCount: Int = 0,
    val addedUniversalsCount: Int = 0,
    val addedSubFlagsCount: Int = 0,
    val updatedCount: Int = 0,
    val removedCount: Int = 0,
    val preservedCount: Int = 0,
    val skippedCount: Int = 0,
    val verificationSha256: String = "",
    val historyRecord: MappingMergeHistoryRecord? = null
)

data class MappingMergeHistoryRecord(
    val id: String = "mrg_${UUID.randomUUID().toString().take(8)}",
    val timestamp: Long = System.currentTimeMillis(),
    val baseSourceName: String,
    val incomingSourceName: String,
    val mergeMode: MergeExecutionMode,
    val conflictResolution: MergeConflictResolution,
    val snapshotId: String,
    val preMergeUniversalCount: Int,
    val preMergeSubFlagCount: Int,
    val postMergeUniversalCount: Int,
    val postMergeSubFlagCount: Int,
    val addedUniversals: Int,
    val addedSubFlags: Int,
    val updatedEntries: Int,
    val removedEntries: Int,
    val conflictsDetected: Int,
    val postMergeSha256: String,
    val success: Boolean = true,
    val notes: String = ""
)

data class MappingMergeSnapshotRecord(
    val id: String,
    val timestamp: Long,
    val sourceName: String,
    val wasCustom: Boolean,
    val universalCount: Int,
    val subFlagCount: Int,
    val sha256: String,
    val fileName: String
)
