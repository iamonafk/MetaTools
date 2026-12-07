package com.example.model

import java.util.UUID

enum class TransferFileSide(val label: String) {
    FILE_A("File A (Source)"),
    FILE_B("File B (Destination)")
}

enum class TransferFileFormat(val label: String) {
    MAPPING_ARRAY("MetaConfig Mapping Array JSON"),
    JSON_OVERRIDES("MetaConfig Overrides JSON"),
    IBACKUP_ENVELOPE("Instagram iBackup JSON")
}

data class TransferSubFlag(
    val id: String = UUID.randomUUID().toString(),
    val number: Int,
    val code: String,
    val name: String,
    val originalCode: String = code,
    val originalName: String = name,
    val isUnknown: Boolean = false,
    val rawValueSuffix: String? = null,
    val rawEntryString: String? = null,
    val isEnabled: Boolean = true,
    val isBooleanValue: Boolean = true,
    val isModified: Boolean = false,
    val lastEditedAt: Long? = null
)

data class TransferUniversalFlag(
    val id: String = UUID.randomUUID().toString(),
    val sequenceNumber: Int,
    val code: String,
    val name: String,
    val originalCode: String = code,
    val originalName: String = name,
    val category: String = "Other",
    val isUnknown: Boolean = false,
    val rawKeyString: String? = null,
    val rawEntryString: String = "",
    val subFlags: List<TransferSubFlag> = emptyList(),
    val originalSubFlags: List<TransferSubFlag> = subFlags,
    val isModified: Boolean = false,
    val isDraft: Boolean = false,
    val isPinned: Boolean = false,
    val isBookmarked: Boolean = false,
    val lastEditedAt: Long? = null,
    val lastTransferredAt: Long? = null,
    val transferCount: Int = 0
) {
    val enabledSubFlagsCount: Int get() = subFlags.count { it.isEnabled }
    val disabledSubFlagsCount: Int get() = subFlags.count { !it.isEnabled }
}

data class TransferFileMetadata(
    val fileName: String,
    val uriString: String? = null,
    val fileSizeBytes: Long = 0L,
    val lastModifiedMillis: Long? = null,
    val format: TransferFileFormat = TransferFileFormat.MAPPING_ARRAY,
    val totalUniversalFlags: Int = 0,
    val totalSubFlags: Int = 0,
    val isValid: Boolean = true,
    val validationSummary: String = "Valid",
    val validationWarnings: List<String> = emptyList(),
    val unknownEntriesCount: Int = 0,
    val duplicateEntriesCount: Int = 0,
    val emptySubFlagEntriesCount: Int = 0,
    val checksum: String = "",
    val envelopeHeaderJson: String? = null,
    val preservedExtraEntries: Map<String, String> = emptyMap(),
    val loadedAt: Long = System.currentTimeMillis()
)

data class ParsedTransferFile(
    val metadata: TransferFileMetadata,
    val flags: List<TransferUniversalFlag>
)

enum class TransferFilterType(val label: String) {
    ALL("All Flags"),
    SELECTED("Selected"),
    UNSELECTED("Unselected"),
    HAS_SUBFLAGS("Has Subflags"),
    NO_SUBFLAGS("No Subflags"),
    NEW_IN_A("New in File A"),
    ALREADY_IN_B("Already in File B"),
    MODIFIED("Modified"),
    DUPLICATE("Duplicate"),
    UNKNOWN("Unknown"),
    RECENTLY_EDITED("Recently Edited"),
    RECENTLY_TRANSFERRED("Recently Transferred"),
    PINNED("Pinned & Bookmarks")
}

enum class TransferSortOption(val label: String) {
    FLAG_NUMBER("Flag #"),
    ALPHABETICAL("Alphabetical"),
    UNIVERSAL_CODE("Universal Code"),
    SUBFLAG_CODE("Subflag Code"),
    SUBFLAG_COUNT("Subflag Count"),
    LAST_EDITED("Last Edited")
}

enum class ConflictResolutionAction(val label: String) {
    SKIP("Skip Duplicate"),
    REPLACE("Replace Existing Flag"),
    MERGE_SUBFLAGS("Merge Subflags"),
    KEEP_BOTH("Keep Both")
}

data class SubFlagConflictDetail(
    val subCode: String,
    val subName: String,
    val conflictReason: String,
    val existingSubCode: String?,
    val existingSubName: String?,
    val incomingSubCode: String,
    val incomingSubName: String
)

data class TransferConflictItem(
    val incomingFlag: TransferUniversalFlag,
    val existingFlagInB: TransferUniversalFlag,
    val matchReason: String,
    val subFlagConflicts: List<SubFlagConflictDetail>,
    val canKeepBoth: Boolean,
    val selectedAction: ConflictResolutionAction = ConflictResolutionAction.MERGE_SUBFLAGS,
    val selectedSubFlagIds: Set<String>? = null
)

data class PendingTransferRequest(
    val title: String,
    val flagsToTransfer: List<TransferUniversalFlag>,
    val selectedSubFlagIdsByParentId: Map<String, Set<String>> = emptyMap(),
    val nonConflictingFlags: List<TransferUniversalFlag> = emptyList(),
    val conflicts: List<TransferConflictItem> = emptyList(),
    val toFileB: Boolean = true,
    val isCopyAllAction: Boolean = false
)

data class TransferHistoryEntry(
    val id: String = UUID.randomUUID().toString(),
    val directionLabel: String,
    val flagCount: Int,
    val subFlagCount: Int,
    val copiedCount: Int,
    val skippedCount: Int,
    val errorCount: Int,
    val flagSummaries: List<String>,
    val timestamp: Long = System.currentTimeMillis()
)

data class TransferFlagChangeEntry(
    val id: String = UUID.randomUUID().toString(),
    val flagId: String,
    val flagCode: String,
    val flagName: String,
    val fieldChanged: String,
    val oldValue: String,
    val newValue: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class SavedSelectionGroup(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val side: TransferFileSide = TransferFileSide.FILE_A,
    val flagCodes: List<String>,
    val flagNames: List<String>,
    val subFlagKeys: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
)

data class SavedFlagDraft(
    val id: String = UUID.randomUUID().toString(),
    val draftName: String,
    val flag: TransferUniversalFlag,
    val savedAt: Long = System.currentTimeMillis()
)

data class TransferPreset(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val defaultConflictAction: ConflictResolutionAction,
    val batchSize: Int = 50,
    val pageSize: Int = 50,
    val filterType: TransferFilterType = TransferFilterType.ALL,
    val sortOption: TransferSortOption = TransferSortOption.FLAG_NUMBER,
    val createdAt: Long = System.currentTimeMillis()
)

data class TransferSnapshotRecord(
    val id: String = UUID.randomUUID().toString(),
    val side: TransferFileSide,
    val fileName: String,
    val flagCount: Int,
    val subFlagCount: Int,
    val timestamp: Long = System.currentTimeMillis()
)

data class TransferConflictReportEntry(
    val universalCode: String,
    val universalName: String,
    val conflictType: String,
    val fileASummary: String,
    val fileBSummary: String,
    val severity: String
)

data class TransferFileComparisonReport(
    val missingFromB: List<TransferUniversalFlag>,
    val missingFromA: List<TransferUniversalFlag>,
    val identicalFlags: List<TransferUniversalFlag>,
    val modifiedFlags: List<Pair<TransferUniversalFlag, TransferUniversalFlag>>,
    val universalCodeConflicts: List<TransferConflictReportEntry>,
    val universalNameConflicts: List<TransferConflictReportEntry>,
    val subFlagConflicts: List<TransferConflictReportEntry>,
    val duplicateUniversalInA: List<TransferUniversalFlag>,
    val duplicateUniversalInB: List<TransferUniversalFlag>,
    val duplicateSubFlagsInA: List<String>,
    val duplicateSubFlagsInB: List<String>,
    val renamedCandidates: List<Pair<TransferUniversalFlag, TransferUniversalFlag>>
)

data class TransferBatchProgress(
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val processedCount: Int = 0,
    val totalCount: Int = 0,
    val currentFlagLabel: String = "",
    val failedFlagIds: Set<String> = emptySet(),
    val lastError: String? = null
)

data class TransferDashboardStats(
    val fileATotalFlags: Int = 0,
    val fileBTotalFlags: Int = 0,
    val selectedFlagsCount: Int = 0,
    val selectedSubFlagsCount: Int = 0,
    val successfullyCopiedCount: Int = 0,
    val skippedDuplicatesCount: Int = 0,
    val modifiedFlagsCount: Int = 0,
    val transferErrorsCount: Int = 0
)

enum class TransferExportKind(val title: String, val defaultFileName: String) {
    FILE_A("Export File A", "file_a_mapping.json"),
    FILE_B("Export File B", "file_b_mapping.json"),
    SELECTED_FLAGS("Export Selected Flags", "selected_flags.json"),
    SELECTED_SUBFLAGS("Export Selected Subflags", "selected_subflags.json"),
    MODIFIED_FLAGS("Export Modified Flags", "modified_flags.json"),
    EDITED_DRAFTS("Export Edited Flags Separately", "edited_flags.json"),
    CATEGORY_WISE("Export Selected Category", "category_flags.json"),
    DUPLICATES("Export Duplicate Flags", "duplicate_flags.json"),
    CONFLICT_REPORT("Export Conflict Report", "conflict_report.json"),
    TRANSFER_REPORT("Export Transfer Summary Report", "transfer_report.json"),
    BEFORE_AFTER_REPORT("Export Before & After Report", "before_after_report.json"),
    STATS_REPORT("Export File A & B Stats Report", "file_stats_report.json"),
    DIFF_REPORT("Export File A vs File B Diff Report", "file_a_vs_b_diff_report.json"),
    HISTORY_REPORT("Export Transfer History", "transfer_history_report.json"),
    COLLECTION_EXPORT("Export Selection Collection", "selection_collection.json")
}
