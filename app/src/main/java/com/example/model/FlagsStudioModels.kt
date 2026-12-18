package com.example.model

import java.util.UUID

// =========================================================================
// Flags Tab Flag Management Studio — Core Data, Status, Search & Filter Models
// =========================================================================

enum class StudioParamDataType(val label: String, val shortTag: String) {
    UNSET("Unset", "UNSET"),
    BOOLEAN("Boolean", "BOOL"),
    STRING("String", "STR"),
    INTEGER("Integer", "INT"),
    LONG("Long", "LONG"),
    FLOAT("Float", "FLT"),
    DOUBLE("Double", "DBL"),
    JSON("JSON", "JSON"),
    NULL("Null", "NULL"),
    UNKNOWN("Unknown", "UNK")
}

/**
 * Strongly typed parameter value container that strictly preserves original types and raw values.
 * Never silently converts integers, longs, floats, doubles, JSON, null, or strings into booleans.
 */
data class FlagParamValue(
    val type: StudioParamDataType,
    val rawText: String,
    val boolValue: Boolean? = null,
    val longValue: Long? = null,
    val doubleValue: Double? = null
) {
    val displayValue: String
        get() = when (type) {
            StudioParamDataType.UNSET -> "Unset"
            StudioParamDataType.BOOLEAN -> if (boolValue == true) "true (Enabled)" else "false (Disabled)"
            StudioParamDataType.NULL -> "null"
            StudioParamDataType.STRING -> if (rawText.isEmpty()) "\"\"" else rawText
            else -> rawText
        }

    companion object {
        fun ofBoolean(value: Boolean): FlagParamValue =
            FlagParamValue(StudioParamDataType.BOOLEAN, value.toString(), boolValue = value)

        fun ofString(value: String): FlagParamValue =
            FlagParamValue(StudioParamDataType.STRING, value)

        fun ofInteger(value: Int): FlagParamValue =
            FlagParamValue(StudioParamDataType.INTEGER, value.toString(), longValue = value.toLong())

        fun ofLong(value: Long): FlagParamValue =
            FlagParamValue(StudioParamDataType.LONG, value.toString(), longValue = value)

        fun ofFloat(value: Float): FlagParamValue =
            FlagParamValue(StudioParamDataType.FLOAT, value.toString(), doubleValue = value.toDouble())

        fun ofDouble(value: Double): FlagParamValue =
            FlagParamValue(StudioParamDataType.DOUBLE, value.toString(), doubleValue = value)

        fun ofJson(rawJson: String): FlagParamValue =
            FlagParamValue(StudioParamDataType.JSON, rawJson)

        fun ofNull(): FlagParamValue =
            FlagParamValue(StudioParamDataType.NULL, "null")
    }
}

enum class StudioValidationSeverity(val label: String) {
    VALID("Valid"),
    INFO("Info"),
    WARNING("Warning"),
    ERROR("Error")
}

data class StudioValidationIssue(
    val id: String = UUID.randomUUID().toString().take(8),
    val severity: StudioValidationSeverity,
    val scope: String, // "ROOT", "UNIVERSAL", "SUBFLAG", "RELATIONSHIP"
    val universalCode: String,
    val universalName: String,
    val subCode: String? = null,
    val subName: String? = null,
    val code: String,
    val message: String
)

data class StudioValidationReport(
    val isValid: Boolean,
    val errorCount: Int,
    val warningCount: Int,
    val infoCount: Int,
    val totalFlagsChecked: Int,
    val totalSubFlagsChecked: Int,
    val duplicateIdCount: Int,
    val duplicateParamCount: Int,
    val nullValueCount: Int,
    val invalidRelationCount: Int,
    val issues: List<StudioValidationIssue>,
    val validatedAt: Long = System.currentTimeMillis()
)

enum class UniversalFlagDerivedStatus(val label: String) {
    UNSET("Unset"),
    ALL_ENABLED("All Enabled"),
    PARTIAL_ENABLED("Partial"),
    ALL_DISABLED("All Disabled"),
    NON_BOOLEAN_ONLY("Typed Params"),
    INVALID("Invalid")
}

/**
 * Sparse baseline parameter imported from a configuration file.
 */
data class BaselineSubParam(
    val subCode: String,
    val subName: String,
    val value: FlagParamValue,
    val rawKeyPrefix: String = subCode,
    val rawEntryString: String? = null,
    val isUnknownSub: Boolean = false
)

/**
 * Sparse working modification record stored only for modified sub-flags.
 */
data class WorkingSubEdit(
    val universalCode: String,
    val universalName: String,
    val subCode: String,
    val subName: String,
    val category: String,
    val currentValue: FlagParamValue?,
    val firstModifiedAt: Long,
    val lastModifiedAt: Long,
    val modificationCount: Int,
    val lastModifiedSummary: String
)

/**
 * Preserved envelope & unknown fields from an imported JSON/iBackup configuration
 * so exports never strip _qe_overrides_, header metadata, or unmapped flags.
 */
data class PreservedBackupEnvelope(
    val fileName: String,
    val detectedFormat: StudioConfigFormat,
    val rawRootHeaderExtra: Map<String, String> = emptyMap(),
    val rawBackupExtra: Map<String, String> = emptyMap(),
    val qeOverridesRaw: String? = null,
    val unmappedBackupFlags: List<UniversalFlag> = emptyList(),
    val unmappedBaselineParams: Map<String, Map<String, BaselineSubParam>> = emptyMap(),
    val orderedUniversalKeys: List<String> = emptyList(),
    val duplicateIdentifiers: List<String> = emptyList(),
    val checksumSha256: String = ""
)

enum class StudioConfigFormat(val label: String) {
    FLAT_JSON("Flat MetaConfig JSON"),
    IBACKUP("iBackup Envelope"),
    INSTAAIR_OVERRIDES("InstaAir Overrides"),
    HUSHGRAM_OVERRIDES("HushGram Overrides"),
    COLON_MAPPING_ARRAY("Mapping Array")
}

enum class FlagsModificationSource(val label: String) {
    NONE("None"),
    BACKUP_IMPORT("Backup Import"),
    USER_TOGGLE("User Toggle"),
    USER_EDIT("User Value Edit"),
    BULK_OPERATION("Bulk Operation"),
    RESET("Reset"),
    ROLLBACK("Rollback")
}

data class BackupProvenanceRecord(
    val key: String, // universalCode for universal-level, "universalCode::subCode" for sub-flag level
    val universalCode: String,
    val subCode: String? = null,
    val includedInBackup: Boolean = true,
    val enabledByBackup: Boolean = false,
    val originalPreImportValue: FlagParamValue? = null,
    val importedBackupValue: FlagParamValue? = null,
    val manuallyModifiedAfterImport: Boolean = false,
    val lastModificationSource: FlagsModificationSource = FlagsModificationSource.BACKUP_IMPORT,
    val lastModificationTimestamp: Long = System.currentTimeMillis(),
    val importSessionId: String = "",
    val backupName: String = "",
    val backupFormat: StudioConfigFormat = StudioConfigFormat.FLAT_JSON
)

data class BackupImportSession(
    val sessionId: String = "bsess_${UUID.randomUUID().toString().take(8)}",
    val backupName: String,
    val backupFormat: StudioConfigFormat,
    val importedAt: Long = System.currentTimeMillis(),
    val checksumSha256: String = "",
    val mergeMode: StudioImportMergeMode = StudioImportMergeMode.MERGE_COMPATIBLE,
    val enabledUniversalCount: Int = 0,
    val enabledSubFlagCount: Int = 0,
    val disabledUniversalCount: Int = 0,
    val disabledSubFlagCount: Int = 0,
    val totalAppliedCount: Int = 0,
    val unmatchedCount: Int = 0,
    val conflictCount: Int = 0
)

/**
 * Materialized UI/Inspector model for a single Sub-Flag (built lazily on demand for visible/inspected items).
 */
data class SubFlagRuntimeState(
    val subCode: String,
    val subName: String,
    val parentCode: String,
    val parentName: String,
    val category: String,
    val originalValue: FlagParamValue?,
    val currentValue: FlagParamValue?,
    val isUnknownFromBackup: Boolean = false,
    val isNewFromCompare: Boolean = false,
    val isRemovedFromCompare: Boolean = false,
    val isUpdatedFromCompare: Boolean = false,
    val firstModifiedAt: Long? = null,
    val lastModifiedAt: Long? = null,
    val modificationCount: Int = 0,
    val lastModifiedSummary: String? = null,
    val validationSeverity: StudioValidationSeverity = StudioValidationSeverity.VALID,
    val validationMessage: String? = null,
    val isDuplicateWarning: Boolean = false,
    val hasBackupSourceBadge: Boolean = false,
    val backupProvenance: BackupProvenanceRecord? = null,
    val isModifiedAfterBackupImport: Boolean = false
) {
    val effectiveValue: FlagParamValue?
        get() = currentValue ?: originalValue

    val effectiveType: StudioParamDataType
        get() = effectiveValue?.type ?: StudioParamDataType.UNSET

    val isModified: Boolean
        get() = currentValue != null && currentValue != originalValue

    val isBooleanSupported: Boolean
        get() = effectiveType == StudioParamDataType.BOOLEAN || effectiveType == StudioParamDataType.UNSET

    val isEnabledOrNull: Boolean?
        get() = if (effectiveType == StudioParamDataType.BOOLEAN) effectiveValue?.boolValue else null

    val compositeKey: String
        get() = "$parentCode::$subCode"
}

/**
 * Materialized UI/Inspector view for a Universal Flag (built lazily on demand).
 */
data class UniversalFlagRuntimeView(
    val flag: UniversalFlag,
    val effectiveCategory: String,
    val derivedStatus: UniversalFlagDerivedStatus,
    val subFlags: List<SubFlagRuntimeState>,
    val totalSubFlagCount: Int,
    val enabledCount: Int,
    val disabledCount: Int,
    val modifiedCount: Int,
    val invalidCount: Int,
    val nonBooleanCount: Int,
    val isFavorite: Boolean,
    val isPinned: Boolean,
    val isUnknown: Boolean = false,
    val isNewFromCompare: Boolean = false,
    val isRemovedFromCompare: Boolean = false,
    val isUpdatedFromCompare: Boolean = false,
    val matchedSubCodes: Set<String> = emptySet(),
    val firstModifiedAt: Long? = null,
    val lastModifiedAt: Long? = null,
    val totalModificationCount: Int = 0,
    val lastModifiedSummary: String? = null,
    val favoriteLabel: String? = null,
    val favoriteNote: String? = null,
    val hasBackupSourceBadge: Boolean = false,
    val backupProvenance: BackupProvenanceRecord? = null,
    val isModifiedAfterBackupImport: Boolean = false,
    val backupSessionName: String? = null
) {
    val isModified: Boolean get() = modifiedCount > 0
}

// =========================================================================
// Studio Navigation, Search, Filter, Sort, Presets & Selection Models
// =========================================================================

enum class FlagsStudioSectionTab(val label: String) {
    BROWSER("Flags"),
    FAVORITES("Favorites"),
    RECENTLY_MODIFIED("Recent"),
    HISTORY("History"),
    ANALYTICS("Analytics")
}

enum class FlagsSearchMode(val label: String) {
    GLOBAL("Global"),
    CONTAINS("Contains"),
    EXACT("Exact"),
    PREFIX("Prefix"),
    SUFFIX("Suffix"),
    REGEX("Regex"),
    UNIVERSAL_NAME("Universal"),
    STABLE_ID("Stable ID"),
    SUBFLAG_NAME("Sub-Flag"),
    SUBFLAG_CODE("Sub Code"),
    SUBFLAG_VALUE("Value"),
    DATA_TYPE("Type"),
    CATEGORY("Category")
}

enum class FlagsSearchScope(val label: String) {
    ALL_FLAGS("All Flags"),
    FAVORITES("Favorites"),
    RECENTLY_MODIFIED("Modified"),
    SELECTED("Selected")
}

enum class FlagsFilterMode(val label: String) {
    ALL("All"),
    ENABLED("Enabled"),
    DISABLED("Disabled"),
    MODIFIED("Modified"),
    UNMODIFIED("Unmodified"),
    FAVORITES("Favorites"),
    NEW("New"),
    REMOVED("Removed"),
    UPDATED("Updated"),
    INVALID("Invalid"),
    TYPE_BOOLEAN("Boolean"),
    TYPE_STRING("String"),
    TYPE_INTEGER("Integer"),
    TYPE_LONG("Long"),
    TYPE_FLOAT("Float"),
    TYPE_DOUBLE("Double"),
    TYPE_JSON("JSON"),
    BACKUP_SOURCE_ONLY("BACKUP Only"),
    HIDE_BACKUP_SOURCE("Hide BACKUP"),
    BACKUP_UNIVERSALS("Backup Universals"),
    BACKUP_SUBFLAGS("Backup Sub-Flags"),
    BACKUP_MODIFIED_POST_IMPORT("Backup Edited"),
    BACKUP_UNCHANGED_POST_IMPORT("Backup Unchanged"),
    BACKUP_DIFFERS_FROM_IMPORTED("Current ≠ Backup")
}

enum class FlagsSortMode(val label: String) {
    DEFAULT_MAPPING("Mapping Order"),
    ALPHABETICAL_ASC("Name (A–Z)"),
    ALPHABETICAL_DESC("Name (Z–A)"),
    STABLE_ID_ASC("Stable ID ↑"),
    STABLE_ID_DESC("Stable ID ↓"),
    SUBFLAG_COUNT_DESC("Sub-Flags ↓"),
    CATEGORY_ASC("Category (A–Z)"),
    RECENTLY_MODIFIED_DESC("Recently Modified"),
    OLDEST_MODIFIED_ASC("Oldest Modified"),
    MODIFICATION_COUNT_DESC("Most Modified"),
    CUSTOM_CATEGORY_ORDER("Custom Category Order")
}

enum class FlagCardDensity(val label: String) {
    COMPACT("Compact"),
    COMFORTABLE("Comfortable"),
    DETAILED("Detailed")
}

data class FlagsFilterPreset(
    val id: String = "fp_${UUID.randomUUID().toString().take(8)}",
    val name: String,
    val isBuiltIn: Boolean = false,
    val isFavorite: Boolean = false,
    val searchQuery: String = "",
    val searchMode: FlagsSearchMode = FlagsSearchMode.GLOBAL,
    val searchScope: FlagsSearchScope = FlagsSearchScope.ALL_FLAGS,
    val filterMode: FlagsFilterMode = FlagsFilterMode.ALL,
    val sortMode: FlagsSortMode = FlagsSortMode.DEFAULT_MAPPING,
    val categoryFilter: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

data class FlagsSelectionGroup(
    val id: String = "sg_${UUID.randomUUID().toString().take(8)}",
    val name: String,
    val isFavorite: Boolean = false,
    val universalCodes: Set<String> = emptySet(),
    val subFlagKeys: Set<String> = emptySet(),
    val createdAt: Long = System.currentTimeMillis()
)

enum class FlagsHistoryOperation(val label: String) {
    ENABLE("Enable"),
    DISABLE("Disable"),
    TOGGLE("Toggle"),
    EDIT_VALUE("Edit Value"),
    RESET("Reset"),
    INVERT("Invert Bool"),
    BULK_ENABLE("Bulk Enable"),
    BULK_DISABLE("Bulk Disable"),
    BULK_RESET("Bulk Reset"),
    BULK_EDIT("Bulk Edit"),
    IMPORT("Import"),
    ROLLBACK("Rollback"),
    SNAPSHOT_RESTORE("Snapshot Restore")
}

data class FlagsHistoryEntry(
    val id: String = "fh_${UUID.randomUUID().toString().take(8)}",
    val timestamp: Long = System.currentTimeMillis(),
    val universalCode: String,
    val universalName: String,
    val subCode: String? = null,
    val subName: String? = null,
    val category: String,
    val operation: FlagsHistoryOperation,
    val previousValueSummary: String,
    val newValueSummary: String,
    val sourceLabel: String = "Manual",
    val snapshotPayloadJson: String? = null,
    val isUndone: Boolean = false
)

data class FlagsUndoTransaction(
    val id: String = "tx_${UUID.randomUUID().toString().take(8)}",
    val label: String,
    val timestamp: Long = System.currentTimeMillis(),
    val beforeEdits: Map<String, WorkingSubEdit>,
    val afterEdits: Map<String, WorkingSubEdit>,
    val historyEntryIds: List<String> = emptyList()
)

data class FlagsSnapshotRecord(
    val id: String = "snap_${UUID.randomUUID().toString().take(8)}",
    val label: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isAutoCheckpoint: Boolean = false,
    val modifiedCount: Int,
    val edits: Map<String, WorkingSubEdit>
)

data class FlagsBulkPreview(
    val title: String,
    val actionKind: FlagsBulkActionKind,
    val targetUniversalCount: Int,
    val targetSubFlagCount: Int,
    val compatibleSubCount: Int,
    val skippedNonBooleanCount: Int,
    val sampleNames: List<String>,
    val editValueText: String? = null,
    val editValueType: StudioParamDataType? = null
)

enum class FlagsBulkActionKind(val label: String) {
    ENABLE("Enable"),
    DISABLE("Disable"),
    RESET("Reset"),
    INVERT_BOOLEAN("Invert Booleans"),
    EDIT_VALUE("Bulk Edit Value"),
    FAVORITE("Add to Favorites"),
    UNFAVORITE("Remove Favorites")
}

data class FlagsBulkOperationReport(
    val title: String,
    val affectedUniversalCount: Int,
    val affectedSubFlagCount: Int,
    val skippedCount: Int,
    val transactionId: String?,
    val timestamp: Long = System.currentTimeMillis()
)

// =========================================================================
// Import / Merge / Comparison / Export / Analytics Models
// =========================================================================

enum class StudioImportMergeMode(val label: String, val description: String) {
    SKIP_EXISTING("Skip Existing", "Only import new entries not already configured"),
    KEEP_EXISTING("Keep Existing Values", "Keep current working values and add missing parameters"),
    REPLACE_AFTER_CONFIRM("Replace Existing", "Replace matching entries with imported values"),
    MERGE_COMPATIBLE("Merge Compatible", "Update matching types safely and skip type conflicts")
}

enum class StudioImportScope(val label: String) {
    ALL_ENTRIES("All Entries"),
    CATEGORY_ONLY("Selected Category"),
    UNIVERSAL_ONLY("Selected Universal Flags"),
    MODIFIED_ONLY("Only Changed Values"),
    FAVORITES_ONLY("Favorites Only")
}

enum class StudioConflictKind(val label: String) {
    NEW_ENTRY("New Entry"),
    VALUE_DIFF("Value Conflict"),
    TYPE_MISMATCH("Type Conflict"),
    DUPLICATE_ID("Duplicate Identifier"),
    MISSING_PARENT("Missing Parent")
}

data class StudioImportConflictItem(
    val universalCode: String,
    val universalName: String,
    val subCode: String,
    val subName: String,
    val kind: StudioConflictKind,
    val existingValueSummary: String,
    val importedValueSummary: String
)

data class BackupImportPreviewEntry(
    val compositeKey: String,
    val universalCode: String,
    val universalName: String,
    val category: String,
    val subCode: String,
    val subName: String,
    val importedValue: FlagParamValue,
    val currentValue: FlagParamValue?,
    val isMapped: Boolean,
    val actionLabel: String // "ENABLE", "DISABLE", "VALUE_UPDATE", "UNCHANGED", "CONFLICT"
)

data class FlagsImportPreviewResult(
    val fileName: String,
    val detectedFormat: StudioConfigFormat,
    val isValid: Boolean,
    val errorMessage: String? = null,
    val totalUniversalInFile: Int = 0,
    val totalSubFlagsInFile: Int = 0,
    val newEntriesCount: Int = 0,
    val updatedEntriesCount: Int = 0,
    val conflictCount: Int = 0,
    val duplicateCount: Int = 0,
    val invalidCount: Int = 0,
    val unmappedCount: Int = 0,
    val hasQeOverrides: Boolean = false,
    val conflicts: List<StudioImportConflictItem> = emptyList(),
    val validationReport: StudioValidationReport? = null,
    val parsedBaseline: Map<String, Map<String, BaselineSubParam>> = emptyMap(),
    val envelope: PreservedBackupEnvelope? = null,
    val importedFavorites: Set<String> = emptySet(),
    val universalsToEnableCount: Int = 0,
    val universalsToDisableCount: Int = 0,
    val subsToEnableCount: Int = 0,
    val subsToDisableCount: Int = 0,
    val unchangedCount: Int = 0,
    val previewEntries: List<BackupImportPreviewEntry> = emptyList()
)

enum class FlagsExportScope(val label: String) {
    ALL_FLAGS("All Configured Flags"),
    SELECTED("Selected Flags"),
    MODIFIED("Modified Only"),
    UNMODIFIED("Unmodified Only"),
    FAVORITES("Favorites Only"),
    ENABLED("Enabled Only"),
    DISABLED("Disabled Only"),
    CATEGORY("Single Category"),
    UNIVERSAL_ONLY("Universal Flags Only"),
    SUBFLAGS_ONLY("Sub-Flags Only")
}

enum class FlagsExportFormat(val label: String, val extension: String, val mimeType: String) {
    JSON("JSON Config", "json", "application/json"),
    TXT("TXT Report", "txt", "text/plain"),
    CSV("CSV Table", "csv", "text/csv")
}

data class FlagsConfigComparisonItem(
    val universalCode: String,
    val universalName: String,
    val category: String,
    val subCode: String? = null,
    val subName: String? = null,
    val changeKind: String, // "ADDED", "REMOVED", "MODIFIED", "TYPE_CHANGED", "NAME_CHANGED", "ID_CHANGED", "UNCHANGED"
    val leftSummary: String,
    val rightSummary: String
)

data class FlagsConfigComparisonReport(
    val leftLabel: String,
    val rightLabel: String,
    val addedCount: Int,
    val removedCount: Int,
    val modifiedCount: Int,
    val unchangedCount: Int,
    val typeChangeCount: Int,
    val duplicateCount: Int,
    val missingParentCount: Int,
    val categoryCounts: Map<String, Int>,
    val items: List<FlagsConfigComparisonItem>
)

data class FlagsAnalyticsReport(
    val totalUniversalFlags: Int,
    val totalSubFlags: Int,
    val configuredSubFlags: Int,
    val enabledSubFlags: Int,
    val disabledSubFlags: Int,
    val modifiedUniversalFlags: Int,
    val modifiedSubFlags: Int,
    val unmodifiedUniversalFlags: Int,
    val favoriteUniversalCount: Int,
    val favoriteSubCount: Int,
    val newFlagCount: Int,
    val removedFlagCount: Int,
    val updatedFlagCount: Int,
    val invalidCount: Int,
    val changePercentage: Float,
    val typeDistribution: Map<StudioParamDataType, Int>,
    val categoryBreakdown: List<FlagsCategoryAnalyticsRow>,
    val mostModifiedFlags: List<Pair<String, Int>>,
    val recentlyChangedCategories: List<String>,
    val integritySummary: String
)

data class FlagsCategoryAnalyticsRow(
    val category: String,
    val universalCount: Int,
    val subFlagCount: Int,
    val enabledCount: Int,
    val disabledCount: Int,
    val modifiedCount: Int
)

data class FlagsStudioPreferences(
    val cardDensity: FlagCardDensity = FlagCardDensity.COMFORTABLE,
    val showMetadataBadges: Boolean = true,
    val showSubFlagCodes: Boolean = true,
    val showTimestamps: Boolean = true,
    val confirmBulkOperations: Boolean = true,
    val confirmClearHistory: Boolean = true,
    val confirmDestructiveImport: Boolean = true,
    val autosaveEnabled: Boolean = true,
    val rememberSearchPreferences: Boolean = true,
    val rememberExpandedCards: Boolean = true,
    val blockExportOnValidationError: Boolean = true,
    val customCategoryOrder: List<String> = emptyList(),
    val lastOpenedCategory: String? = null
)

data class FlagsStudioComputedView(
    val isFilteredOrSorted: Boolean = false,
    val displayViews: List<UniversalFlagRuntimeView> = emptyList(),
    val totalMatchingCount: Int = 0,
    val matchingSubFlagCount: Int = 0,
    val favoriteViews: List<UniversalFlagRuntimeView> = emptyList(),
    val recentlyModifiedViews: List<UniversalFlagRuntimeView> = emptyList(),
    val categoryCounts: Map<String, FlagsCategoryAnalyticsRow> = emptyMap(),
    val regexError: String? = null
)
