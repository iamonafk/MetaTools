package com.example.model

import java.util.UUID

enum class BackupInputFormat(val label: String, val badge: String) {
    JSON_DIRECT("Standard JSON", "JSON"),
    JSON_NESTED("Nested JSON", "JSON"),
    IBACKUP_V2("iBackup v2", "iBackup"),
    IBACKUP_OTHER("iBackup (Other Manifest)", "iBackup"),
    UNKNOWN("Unknown / Invalid", "Invalid")
}

enum class BackupOutputFormat(
    val label: String,
    val extension: String,
    val mimeType: String
) {
    JSON("JSON", "json", "application/json"),
    IBACKUP("iBackup", "ibackup", "application/octet-stream")
}

enum class BackupMergeSection(val title: String) {
    SELECT_FILES("Select Files"),
    MERGE_SETTINGS("Merge Settings"),
    CONFLICTS("Conflicts"),
    PREVIEW("Preview"),
    EXPORT("Export")
}

enum class BackupFileSortMode(val label: String) {
    PRIORITY("Priority"),
    NAME("Name"),
    SIZE("Size"),
    FORMAT("Format"),
    DATE("Date")
}

enum class BackupValueType(val label: String) {
    BOOLEAN("Boolean"),
    INTEGER("Integer"),
    DECIMAL("Decimal"),
    STRING("String"),
    NULL("Null"),
    ARRAY("Array"),
    OBJECT("Object"),
    EMPTY("Empty")
}

enum class BackupIssueSeverity {
    ERROR,
    WARNING
}

data class BackupValidationIssue(
    val severity: BackupIssueSeverity,
    val code: String,
    val message: String,
    val location: String = ""
)

/**
 * Normalized representation of a single SubFlag / setting entry while preserving its exact original value & type.
 */
data class BackupMergeSubFlag(
    val reliableKey: String,
    val code: String,
    val name: String,
    val rawKeyToken: String,
    val rawEntry: String,
    val valueType: BackupValueType,
    val rawValueJson: String,
    val displayValue: String,
    val isEnabledBool: Boolean?,
    val sourceFileId: String,
    val sourceFileName: String,
    val isInvalidEntry: Boolean = false,
    val isStructuredEntry: Boolean = false,
    val isStringArrayItem: Boolean = true,
    val hasExplicitSeparator: Boolean = false,
    val separator: String = "="
)

/**
 * Normalized representation of a Universal Flag inside a backup file.
 */
data class BackupMergeUniversalFlag(
    val reliableKey: String,
    val code: String,
    val name: String,
    val rawBackupKey: String,
    val category: String,
    val isUnknown: Boolean,
    val isObjectValue: Boolean = false,
    val rawNonArrayValueJson: String? = null,
    val subFlags: LinkedHashMap<String, BackupMergeSubFlag> = LinkedHashMap(),
    val sourceFileId: String,
    val sourceFileName: String,
    val hasInvalidCode: Boolean = false,
    val duplicateSubKeysSeen: Int = 0
)

/**
 * Parsed metadata + indexed flags for a single imported backup file.
 */
data class BackupMergeSourceFile(
    val id: String = UUID.randomUUID().toString(),
    val displayLabel: String,
    val fileName: String,
    val extension: String,
    val uriString: String? = null,
    val sizeBytes: Long = 0L,
    val lastModifiedMillis: Long? = null,
    val hasReliableTimestamp: Boolean = false,
    val sha256: String = "",
    val detectedFormat: BackupInputFormat = BackupInputFormat.UNKNOWN,
    val manifestVersion: Int? = null,
    val backupVersion: String = "",
    val packageName: String = "",
    val infoName: String = "",
    val author: String = "",
    val authorId: String = "",
    val releaseId: String = "",
    val releaseDate: String = "",
    val changelog: String = "",
    val universalFlagCount: Int = 0,
    val subFlagCount: Int = 0,
    val totalSettingsCount: Int = 0,
    val duplicateUniversalCount: Int = 0,
    val duplicateSubFlagCount: Int = 0,
    val isValid: Boolean = false,
    val isEmptyBackup: Boolean = false,
    val isDuplicateContent: Boolean = false,
    val duplicateOfFileId: String? = null,
    val includeExplicitDuplicate: Boolean = false,
    val errors: List<BackupValidationIssue> = emptyList(),
    val warnings: List<BackupValidationIssue> = emptyList(),
    val flagsByKey: LinkedHashMap<String, BackupMergeUniversalFlag> = LinkedHashMap(),
    val qeOverridesRawJson: String? = null,
    val qeOverridesKeyName: String = "_qe_overrides_",
    val preservedBackupExtras: LinkedHashMap<String, String> = LinkedHashMap(),
    val preservedRootMetadata: LinkedHashMap<String, String> = LinkedHashMap(),
    val priorityIndex: Int = 0
) {
    val validationBadge: String
        get() = when {
            !isValid -> "Error"
            isEmptyBackup -> "Empty"
            warnings.isNotEmpty() -> "Warning (${warnings.size})"
            else -> "Valid"
        }

    val effectiveName: String
        get() = displayLabel.ifBlank { fileName }
}

enum class BackupMergeStrategy(val label: String, val description: String) {
    COMBINE_ALL_UNIQUE("Combine All Unique", "Keep every unique Universal Flag and SubFlag from all files"),
    FIRST_FILE_PRIORITY("First File Priority", "Keep values from the highest-priority (first) file on conflict"),
    LAST_FILE_PRIORITY("Last File Priority", "Keep values from the lowest-priority (last) file on conflict"),
    SELECTED_FILE_PRIORITY("Selected File Priority", "Favor one chosen source file whenever conflicts occur"),
    MANUAL_CONFLICT_RESOLUTION("Manual Resolution", "Ask for every conflicting setting before finalizing"),
    KEEP_EXISTING_ADD_NEW("Keep Existing + Add New", "Keep base file values untouched and only add missing flags"),
    ONLY_NEW_UNIVERSAL("Only New Universal Flags", "Only integrate Universal Flags absent from the base file"),
    ONLY_NEW_SUBFLAGS("Only New SubFlags", "Only add missing SubFlags under existing Universal Flags"),
    UNIVERSAL_AND_SUBFLAGS("Universal & SubFlags", "Merge both Universal Flags and SubFlags across all files")
}

enum class BackupStateFilter(val label: String) {
    ALL("All States"),
    ENABLED_ONLY("Enabled Only"),
    DISABLED_ONLY("Disabled Only")
}

enum class BackupConflictRule(val label: String, val isDestructive: Boolean = false) {
    KEEP_FIRST("Keep First File"),
    KEEP_LAST("Keep Last File", isDestructive = true),
    KEEP_SELECTED_FILE("Keep Selected File", isDestructive = true),
    KEEP_EXISTING("Keep Existing Value"),
    USE_NEWEST_TIMESTAMP("Use Newest Timestamp", isDestructive = true),
    MANUAL_VALUE("Manual Value"),
    SKIP_ENTRY("Skip Conflicting Entry", isDestructive = true),
    ASK_EVERY_CONFLICT("Ask Every Conflict"),
    MERGE_NON_CONFLICTING("Merge Non-Conflicting Only")
}

enum class BackupConflictScope(val label: String) {
    UNIVERSAL("Universal Flag"),
    SUBFLAG("SubFlag"),
    METADATA("Metadata")
}

data class BackupConflictValueOption(
    val sourceFileId: String,
    val sourceFileName: String,
    val sourcePriority: Int,
    val rawValueJson: String,
    val displayValue: String,
    val valueType: BackupValueType,
    val rawEntry: String,
    val timestampMillis: Long? = null,
    val hasReliableTimestamp: Boolean = false,
    val subFlagCount: Int = 0
)

data class BackupConflictResolutionEntry(
    val rule: BackupConflictRule,
    val chosenSourceFileId: String? = null,
    val manualRawValue: String? = null,
    val manualValueType: BackupValueType? = null
)

data class BackupConflictItem(
    val conflictId: String,
    val scope: BackupConflictScope,
    val reliableKey: String,
    val parentFlagKey: String,
    val parentFlagName: String,
    val parentFlagCode: String,
    val subFlagKey: String? = null,
    val subFlagName: String? = null,
    val subFlagCode: String? = null,
    val category: String,
    val options: List<BackupConflictValueOption>,
    val hasReliableTimestamps: Boolean,
    val isResolved: Boolean,
    val isAutoResolved: Boolean,
    val appliedRule: BackupConflictRule,
    val chosenSourceFileId: String? = null,
    val resolvedDisplayValue: String = "",
    val note: String = ""
)

data class BackupMergeRuleConfig(
    val strategy: BackupMergeStrategy = BackupMergeStrategy.COMBINE_ALL_UNIQUE,
    val selectedPriorityFileId: String? = null,
    val globalConflictRule: BackupConflictRule = BackupConflictRule.KEEP_FIRST,
    val preserveExistingValues: Boolean = true,
    val useImportedValues: Boolean = false,
    val stateFilter: BackupStateFilter = BackupStateFilter.ALL,
    val includedCategories: Set<String> = emptySet(),
    val excludedCategories: Set<String> = emptySet(),
    val includedUniversalKeys: Set<String> = emptySet(),
    val excludedUniversalKeys: Set<String> = emptySet(),
    val includedSubFlagKeys: Set<String> = emptySet(),
    val excludedSubFlagKeys: Set<String> = emptySet(),
    val perFileStrategies: Map<String, BackupMergeStrategy> = emptyMap(),
    val categoryRuleOverrides: Map<String, BackupConflictRule> = emptyMap(),
    val parentSubFlagRuleOverrides: Map<String, BackupConflictRule> = emptyMap(),
    val conflictResolutions: Map<String, BackupConflictResolutionEntry> = emptyMap()
)

enum class BackupMergePreviewStatus(val label: String) {
    NEW("New"),
    UPDATED("Updated"),
    CONFLICTING("Conflict"),
    UNCHANGED("Unchanged"),
    EXCLUDED("Excluded")
}

data class BackupMergeSubFlagPreview(
    val reliableKey: String,
    val code: String,
    val name: String,
    val displayValue: String,
    val valueType: BackupValueType,
    val isEnabledBool: Boolean?,
    val status: BackupMergePreviewStatus,
    val sourceFileNames: List<String>,
    val conflictId: String? = null,
    val rawComparisonValues: Map<String, String> = emptyMap()
)

data class BackupMergePreviewEntry(
    val reliableKey: String,
    val code: String,
    val name: String,
    val rawBackupKey: String,
    val category: String,
    val status: BackupMergePreviewStatus,
    val sourceFileNames: List<String>,
    val subFlags: List<BackupMergeSubFlagPreview>,
    val newSubCount: Int,
    val conflictSubCount: Int,
    val isObjectValue: Boolean = false,
    val objectSummary: String = ""
)

data class BackupCategoryMergeSummary(
    val category: String,
    val totalFlags: Int,
    val newFlags: Int,
    val updatedFlags: Int,
    val conflictFlags: Int,
    val excludedFlags: Int
)

data class BackupFileContribution(
    val fileId: String,
    val fileName: String,
    val format: BackupInputFormat,
    val universalContributed: Int,
    val subFlagsContributed: Int,
    val conflictsInvolved: Int
)

data class BackupMergePreviewStats(
    val totalInputFiles: Int = 0,
    val validInputFiles: Int = 0,
    val totalUniversalFound: Int = 0,
    val uniqueUniversal: Int = 0,
    val newUniversal: Int = 0,
    val duplicateUniversal: Int = 0,
    val totalSubFlagsFound: Int = 0,
    val uniqueSubFlags: Int = 0,
    val newSubFlags: Int = 0,
    val duplicateSubFlags: Int = 0,
    val totalConflicts: Int = 0,
    val autoResolvedConflicts: Int = 0,
    val unresolvedConflicts: Int = 0,
    val unchangedSettings: Int = 0,
    val excludedEntries: Int = 0,
    val preservedExtraKeys: Int = 0,
    val hasQeOverrides: Boolean = false,
    val categorySummaries: List<BackupCategoryMergeSummary> = emptyList(),
    val fileContributions: List<BackupFileContribution> = emptyList()
)

data class BackupMergeExportMetadata(
    val outputFileName: String = "Askxtylishh_Merged_Backup",
    val outputFormat: BackupOutputFormat = BackupOutputFormat.JSON,
    val prettyPrint: Boolean = true,
    val name: String = "Askxtylishh_Merged_Backup",
    val author: String = "",
    val authorId: String = "",
    val releaseId: String = "",
    val version: String = "",
    val releaseDate: String = "",
    val changelog: String = "",
    val includeManifestVersion2: Boolean = true
)

data class BackupMergeResult(
    val stats: BackupMergePreviewStats,
    val previewEntries: List<BackupMergePreviewEntry>,
    val conflicts: List<BackupConflictItem>,
    val mergedFlags: LinkedHashMap<String, BackupMergeUniversalFlag>,
    val qeOverridesKeyName: String = "_qe_overrides_",
    val mergedQeOverridesJson: String? = null,
    val mergedBackupExtras: LinkedHashMap<String, String> = LinkedHashMap(),
    val mergedMetadata: BackupMergeExportMetadata,
    val availableCategories: List<String>,
    val validationErrors: List<String> = emptyList(),
    val validationWarnings: List<String> = emptyList()
)

data class BackupMergePreset(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val config: BackupMergeRuleConfig,
    val createdAt: Long = System.currentTimeMillis()
)

data class BackupMergeHistoryRecord(
    val id: String = UUID.randomUUID().toString(),
    val timestamp: Long = System.currentTimeMillis(),
    val sourceFileNames: List<String>,
    val sourceUriStrings: List<String>,
    val strategyLabel: String,
    val outputFormat: BackupOutputFormat,
    val outputFileName: String,
    val totalUniversal: Int,
    val totalSubFlags: Int,
    val totalConflicts: Int,
    val unresolvedConflicts: Int,
    val resultSummary: String,
    val configSnapshot: BackupMergeRuleConfig
)

data class BackupMergePreviewFilterState(
    val searchQuery: String = "",
    val selectedCategory: String? = null,
    val selectedSourceFileName: String? = null,
    val universalFilter: String = "",
    val subFlagFilter: String = "",
    val statusFilter: BackupMergePreviewStatus? = null,
    val stateFilter: BackupStateFilter = BackupStateFilter.ALL,
    val conflictsOnly: Boolean = false
)

data class BackupOutputValidationReport(
    val isValid: Boolean,
    val format: BackupOutputFormat,
    val byteSize: Long,
    val universalFlagCount: Int,
    val subFlagCount: Int,
    val hasQeOverrides: Boolean,
    val hasBackupObject: Boolean,
    val manifestVersion: Int? = null,
    val errors: List<String> = emptyList(),
    val warnings: List<String> = emptyList()
)
