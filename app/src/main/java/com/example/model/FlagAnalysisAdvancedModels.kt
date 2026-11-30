package com.example.model

import java.util.UUID

enum class OriginalStateFilter(val label: String) {
    ANY("Original: Any"),
    ORIG_ENABLED("Original: Enabled"),
    ORIG_DISABLED("Original: Disabled"),
    ORIG_MIXED("Original: Mixed")
}

enum class ModifiedStateFilter(val label: String) {
    ANY("Edit State: Any"),
    FLIPPED_ON("Changed → Enabled"),
    FLIPPED_OFF("Changed → Disabled"),
    UNCHANGED("Unchanged Only")
}

enum class UniversalRollupState(val label: String) {
    ALL_ENABLED("All Enabled"),
    ALL_DISABLED("All Disabled"),
    MIXED("Mixed"),
    EMPTY("No Subflags")
}

data class LoadedBackupSlot(
    val id: String = UUID.randomUUID().toString(),
    val state: ParsedBackupState,
    val rawContent: String,
    val checksum: String,
    val detectedSchemaLabel: String,
    val loadedAt: Long = System.currentTimeMillis()
)

data class FlagChangeHistoryEntry(
    val id: String = UUID.randomUUID().toString(),
    val universalCode: String,
    val universalName: String,
    val subCode: String,
    val subName: String,
    val category: String,
    val previousState: Boolean,
    val newState: Boolean,
    val actionSource: String, // "Toggle", "Bulk Enable", "Bulk Disable", "Restore", "Apply Collection"
    val timestamp: Long = System.currentTimeMillis()
)

data class CategoryDistributionStat(
    val category: String,
    val universalCount: Int,
    val subFlagCount: Int,
    val enabledCount: Int,
    val disabledCount: Int,
    val enabledPercent: Float,
    val disabledPercent: Float,
    val turnedOnCount: Int,
    val turnedOffCount: Int
)

data class BackupDiffEntry(
    val universalCode: String,
    val universalName: String,
    val subCode: String,
    val subName: String,
    val category: String,
    val stateInA: Boolean?,
    val stateInB: Boolean?,
    val diffKind: String // "ADDED_IN_B", "REMOVED_IN_B", "CHANGED_STATE", "IDENTICAL"
)

data class BackupComparisonReport(
    val labelA: String,
    val labelB: String,
    val sharedFlagsCount: Int,
    val addedInBCount: Int,
    val removedInBCount: Int,
    val changedStateCount: Int,
    val entries: List<BackupDiffEntry>
)

data class BackupIntegrityReport(
    val detectedSchema: String,
    val fileChecksum: String,
    val integrityScore: Int,
    val duplicateRawKeys: List<String>,
    val duplicateSubFlagEntries: List<String>,
    val unsupportedEntries: List<String>,
    val conflictingStates: List<String>,
    val unknownUniversalCount: Int,
    val unknownSubFlagCount: Int,
    val manifestErrors: List<String>
)

data class CollectionFlagEntry(
    val universalCode: String,
    val universalName: String,
    val subCode: String,
    val subName: String,
    val category: String,
    val desiredEnabled: Boolean
)

data class SavedFlagCollection(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val entries: List<CollectionFlagEntry>
)

data class CollectionComparisonResult(
    val collectionAName: String,
    val collectionBName: String,
    val sharedSameStateCount: Int,
    val stateConflictsCount: Int,
    val onlyInACount: Int,
    val onlyInBCount: Int,
    val details: List<BackupDiffEntry>
)
