package com.example.model

import androidx.compose.runtime.Immutable
import com.example.data.MappingIndex

/**
 * Guided 7-step workflow for the unified Mapping Comparator & Backup Updater Studio.
 */
enum class StudioWorkflowStep(val stepNumber: Int, val shortLabel: String, val fullTitle: String) {
    MAPPING_IMPORT(1, "Mapping", "Import New Mapping"),
    COMPARISON(2, "Compare", "Automatic Comparison"),
    BACKUP_IMPORT(3, "Backup", "Import Existing Backup"),
    FLAG_SELECTION(4, "Select", "Select New Flags"),
    VALUE_CONFIG(5, "Configure", "Configure Values"),
    PREVIEW_REVIEW(6, "Preview", "Preview & Validation"),
    EXPORT(7, "Export", "Export Updated Backup")
}

/**
 * Primary workspace sections inside the single combined tool interface.
 */
enum class StudioWorkspaceTab(val label: String) {
    OVERVIEW("Dashboard"),
    UNIVERSAL("Universal"),
    SUBFLAGS("Sub-Flags"),
    VALUES("Values"),
    CONFLICTS("Conflicts"),
    PREVIEW("Preview"),
    EXPORT("Export"),
    HISTORY("History")
}

/**
 * Detected input syntax format for Instagram mapping files.
 */
enum class MappingFormatKind(val label: String) {
    COLON_STRING_ARRAY("Colon-Delimited JSON Array"),
    WRAPPED_OBJECT_ARRAY("Wrapped Object Mapping JSON"),
    KEY_ARRAY_OBJECT("Object Key → Sub-Flag Array"),
    NEWLINE_DELIMITED_TEXT("Newline-Delimited Entries"),
    ZIP_ARCHIVE("ZIP-Contained Mapping"),
    MERGED_MULTI_FILE("Merged Multi-File Mapping"),
    UNKNOWN("Unrecognized Format")
}

enum class MappingOriginKind(val label: String) {
    BUILT_IN("Built-In Mapping"),
    ACTIVE_CUSTOM("Active Custom Mapping"),
    SAVED_LIBRARY("Saved Source"),
    SAF_DOCUMENT("Device Document (SAF)"),
    CLIPBOARD("Clipboard Paste"),
    TEXT_INPUT("Direct Text Input"),
    ZIP_DOCUMENT("ZIP Archive (SAF)"),
    MULTI_DOCUMENT("Multiple Files (SAF)"),
    PREVIOUS_ACTIVE("Previous Active Snapshot")
}

enum class IssueSeverity(val label: String) {
    INFO("Info"),
    WARNING("Warning"),
    CRITICAL("Critical")
}

@Immutable
data class MappingIssueItem(
    val severity: IssueSeverity,
    val code: String,
    val message: String,
    val entryIndex: Int = -1
)

@Immutable
data class MappingValidationReport(
    val isValid: Boolean,
    val formatKind: MappingFormatKind,
    val totalRawEntries: Int,
    val validUniversalCount: Int,
    val totalSubFlagCount: Int,
    val invalidEntryCount: Int,
    val emptyParameterCount: Int,
    val duplicateUniversalCodeCount: Int,
    val duplicateUniversalNameCount: Int,
    val duplicateSubFlagCount: Int,
    val orphanedSubFlagCount: Int,
    val nonNumericCodeCount: Int,
    val parentChildValid: Boolean,
    val detectedVersion: String?,
    val lineError: Int? = null,
    val columnError: Int? = null,
    val errorSummary: String? = null,
    val issues: List<MappingIssueItem> = emptyList(),
    val confidencePercent: Int = 100,
    val statusLabel: String = "Validated"
)

/**
 * Saved custom mapping source entry tracked in local studio library storage.
 */
@Immutable
data class SavedMappingSourceRecord(
    val id: String,
    val displayName: String,
    val internalFileName: String,
    val originKind: MappingOriginKind,
    val formatKind: MappingFormatKind,
    val byteSize: Long,
    val sha256: String,
    val detectedVersion: String?,
    val universalCount: Int,
    val subFlagCount: Int,
    val importedAt: Long,
    val isFavorite: Boolean = false,
    val uriString: String? = null
)

/**
 * In-memory parsed mapping metadata paired with raw flags and diagnostics.
 */
class ParsedMappingBundle(
    val id: String,
    val displayName: String,
    val originKind: MappingOriginKind,
    val formatKind: MappingFormatKind,
    val byteSize: Long,
    val sha256: String,
    val importedAt: Long,
    val detectedVersion: String?,
    val flags: List<UniversalFlag>,
    val validation: MappingValidationReport,
    val duplicateUniversalCodes: Set<String>,
    val duplicateUniversalNames: Set<String>,
    val duplicateSubKeys: Set<String>,
    val orphanedSubEntries: List<String>,
    val emptyParamUniversalCodes: Set<String>,
    val invalidRawSamples: List<String>,
    val parseDurationMs: Long,
    val sourceFileNames: List<String> = listOf(displayName),
    val existingIndex: MappingIndex? = null
) {
    val totalUniversalFlags: Int get() = flags.size
    val totalSubFlags: Int get() = validation.totalSubFlagCount
}

/**
 * Strict comparison classification per Rule 4A:
 * - A new/removed sub-flag never marks its parent NEW/REMOVED; parent becomes UPDATED.
 * - A renamed entry without reliable unique numeric-code identity stays REMOVED + NEW.
 * - A code change for a uniquely named entry is highlighted distinctly via CODE_CHANGED.
 */
enum class DiffStatus(val label: String) {
    NEW("New"),
    REMOVED("Removed"),
    UPDATED("Updated"),
    CODE_CHANGED("Code Changed"),
    UNCHANGED("Unchanged")
}

@Immutable
data class StudioSubFlagDiff(
    val key: String, // "$parentKey\u0000$subCode\u0000$subName"
    val parentKey: String,
    val parentCode: String,
    val parentName: String,
    val category: String,
    val code: String,
    val name: String,
    val previousCode: String? = null,
    val previousName: String? = null,
    val status: DiffStatus,
    val isDuplicate: Boolean = false,
    val isConflicting: Boolean = false,
    val isOrphaned: Boolean = false,
    val isCodeNumeric: Boolean = true,
    val conflictNote: String? = null
)

@Immutable
data class StudioUniversalDiff(
    val key: String, // stable identity key ("$code\u0000$name")
    val ordinal: Int,
    val code: String,
    val name: String,
    val previousCode: String? = null,
    val previousName: String? = null,
    val category: String,
    val previousCategory: String? = null,
    val status: DiffStatus,
    val subFlags: List<StudioSubFlagDiff>,
    val newSubCount: Int,
    val removedSubCount: Int,
    val updatedSubCount: Int,
    val unchangedSubCount: Int,
    val isDuplicateCode: Boolean = false,
    val isDuplicateName: Boolean = false,
    val isConflicting: Boolean = false,
    val hasEmptyParams: Boolean = false,
    val isCodeNumeric: Boolean = true,
    val nameChanged: Boolean = false,
    val codeChanged: Boolean = false,
    val categoryChanged: Boolean = false,
    val conflictNote: String? = null
) {
    val isDuplicate: Boolean get() = isDuplicateCode || isDuplicateName
    val totalSubCount: Int get() = subFlags.size
    val numericCodeOrNull: Long? get() = code.toLongOrNull()
}

enum class StudioConflictType(val label: String) {
    DUPLICATE_UNIVERSAL_CODE("Duplicate Universal Code"),
    DUPLICATE_UNIVERSAL_NAME("Duplicate Universal Name"),
    DUPLICATE_SUBFLAG_CODE("Duplicate Sub-Flag Code"),
    DUPLICATE_SUBFLAG_NAME("Duplicate Sub-Flag Name"),
    CONFLICTING_BACKUP_VALUE("Conflicting Backup Value"),
    CONFLICTING_PARENT("Conflicting Parent"),
    CONFLICTING_CATEGORY("Conflicting Category"),
    AMBIGUOUS_CODE_REASSIGNMENT("Ambiguous Code Change"),
    MISSING_PARENT("Missing Parent Definition"),
    MISSING_SUBFLAG("Missing Sub-Flag Definition"),
    EMPTY_PARAMETERS("Empty Parameter List"),
    INVALID_MAPPING_ENTRY("Invalid Mapping Entry")
}

enum class StudioConflictResolutionAction(val label: String) {
    UNRESOLVED("Pending Review"),
    SKIP_ENTRY("Skip Entry"),
    KEEP_EXISTING_BACKUP("Keep Existing Backup"),
    USE_NEW_MAPPING_METADATA("Use New Mapping Label Only")
}

@Immutable
data class StudioConflictItem(
    val id: String,
    val type: StudioConflictType,
    val severity: IssueSeverity,
    val universalCode: String,
    val universalName: String,
    val subCode: String? = null,
    val subName: String? = null,
    val category: String,
    val baselineDetail: String,
    val targetDetail: String,
    val backupDetail: String? = null,
    val isAutoSkippableDuplicate: Boolean = false
)

@Immutable
data class StudioCategoryDiffStat(
    val category: String,
    val baselineUniversalCount: Int,
    val targetUniversalCount: Int,
    val newUniversalCount: Int,
    val removedUniversalCount: Int,
    val updatedUniversalCount: Int,
    val codeChangedCount: Int,
    val unchangedUniversalCount: Int,
    val newSubFlagCount: Int,
    val removedSubFlagCount: Int,
    val duplicateCount: Int,
    val conflictCount: Int
)

@Immutable
data class StudioComparisonSummary(
    val baselineName: String,
    val targetName: String,
    val baselineUniversalCount: Int,
    val baselineSubFlagCount: Int,
    val targetUniversalCount: Int,
    val targetSubFlagCount: Int,
    val newUniversalCount: Int,
    val newSubFlagCount: Int,
    val removedUniversalCount: Int,
    val removedSubFlagCount: Int,
    val updatedUniversalCount: Int,
    val updatedSubFlagCount: Int,
    val codeChangedUniversalCount: Int,
    val codeChangedSubFlagCount: Int,
    val unchangedUniversalCount: Int,
    val unchangedSubFlagCount: Int,
    val duplicateUniversalCount: Int,
    val duplicateSubFlagCount: Int,
    val conflictCount: Int,
    val missingEntryCount: Int,
    val emptyParameterCount: Int,
    val invalidEntryCount: Int,
    val orphanedSubFlagCount: Int,
    val parentChildValid: Boolean,
    val confidencePercent: Int,
    val validationStatusLabel: String,
    val durationMs: Long,
    val comparedAt: Long
)

/**
 * Full indexed comparison output supporting O(1) lookup by code/key and compact search keys for 50k+ flags.
 */
class StudioComparisonResult(
    val id: String,
    val baselineId: String,
    val targetId: String,
    val summary: StudioComparisonSummary,
    val universalDiffs: List<StudioUniversalDiff>,
    val universalByKey: Map<String, StudioUniversalDiff>,
    val universalByCode: Map<String, List<StudioUniversalDiff>>,
    val subDiffCount: Int,
    val conflicts: List<StudioConflictItem>,
    val categoryStats: List<StudioCategoryDiffStat>,
    val categoryStatMap: Map<String, StudioCategoryDiffStat>,
    val normalizedUniversalNames: Array<String>,
    val normalizedCategories: Array<String>,
    val allNewUniversalKeys: Set<String>,
    val allNewSubKeys: Set<String>
)

/**
 * Typed parameter value representation (never silently coerces numbers/strings/nulls to Boolean).
 */
enum class StudioValueType(val label: String) {
    UNCONFIGURED("Requires Config"),
    BOOLEAN("Boolean"),
    INTEGER("Integer"),
    DECIMAL("Decimal"),
    STRING("String"),
    EMPTY_STRING("Empty String"),
    NULL("Null"),
    RAW_JSON("Raw JSON")
}

@Immutable
data class StudioTypedValue(
    val type: StudioValueType,
    val rawText: String,
    val boolValue: Boolean? = null,
    val fromTemplate: Boolean = false
) {
    val isConfigured: Boolean get() = type != StudioValueType.UNCONFIGURED
    val isBoolean: Boolean get() = type == StudioValueType.BOOLEAN && boolValue != null

    fun displayLabel(): String = when (type) {
        StudioValueType.UNCONFIGURED -> "Requires configuration"
        StudioValueType.BOOLEAN -> if (boolValue == true) "true (Enabled)" else "false (Disabled)"
        StudioValueType.EMPTY_STRING -> "\"\" (empty)"
        StudioValueType.NULL -> "null"
        else -> rawText
    }

    companion object {
        val UNCONFIGURED = StudioTypedValue(StudioValueType.UNCONFIGURED, "", null, false)
        fun ofBoolean(value: Boolean, fromTemplate: Boolean = false) =
            StudioTypedValue(StudioValueType.BOOLEAN, value.toString(), value, fromTemplate)
        fun ofInteger(text: String, fromTemplate: Boolean = false) =
            StudioTypedValue(StudioValueType.INTEGER, text.trim(), null, fromTemplate)
        fun ofDecimal(text: String, fromTemplate: Boolean = false) =
            StudioTypedValue(StudioValueType.DECIMAL, text.trim(), null, fromTemplate)
        fun ofString(text: String, fromTemplate: Boolean = false) =
            if (text.isEmpty()) StudioTypedValue(StudioValueType.EMPTY_STRING, "", null, fromTemplate)
            else StudioTypedValue(StudioValueType.STRING, text, null, fromTemplate)
        fun ofNull(fromTemplate: Boolean = false) =
            StudioTypedValue(StudioValueType.NULL, "null", null, fromTemplate)
    }
}

enum class StudioBackupFormat(val label: String, val defaultExtension: String) {
    IBACKUP("Instagram iBackup (.ibackup)", "ibackup"),
    STANDARD_JSON("Standard JSON (.json)", "json"),
    TEMPLATE_WRAPPED("Compatible Template (.json)", "json")
}

enum class BackupKeyStyle {
    CODE_WITH_COLON, // "69718:"
    CODE_ONLY,       // "69718"
    CODE_AND_NAME    // "69718:ig_flag_name"
}

enum class BackupSubStyle {
    CODE_DOUBLE_COLON_SPACE, // "4: : true"
    CODE_DOUBLE_COLON_TIGHT, // "4: :true"
    CODE_SINGLE_COLON,       // "4:true"
    NAME_DOUBLE_COLON_SPACE, // "4:sub_name: : true"
    NAME_SINGLE_COLON_SPACE  // "4:sub_name: true"
}

/**
 * Backup metadata fields read directly from the imported file.
 * Null fields indicate absence in the source file — never invented or backfilled.
 */
@Immutable
data class StudioBackupMetadata(
    val manifestVersion: Int? = null,
    val backupId: String? = null,
    val releaseId: String? = null,
    val name: String? = null,
    val author: String? = null,
    val authorId: String? = null,
    val version: String? = null,
    val releaseDate: String? = null,
    val changelog: String? = null,
    val extraInfoRawJson: Map<String, String> = emptyMap(),
    val wrapperObjectKey: String? = null, // "backup", "overrides", or null for flat root
    val hasInfoObject: Boolean = false,
    val rawRootEnvelopeOrder: List<String> = emptyList(),
    val rawRootEnvelopeFields: Map<String, String> = emptyMap() // unknown root props preserved verbatim
)

/**
 * Represents a single item inside a universal flag array in the immutable imported backup.
 */
data class StudioBackupSubRecord(
    val slotKey: String,        // "$rawKey\u0000$indexInArray"
    val indexInArray: Int,
    val isRawJsonElement: Boolean, // true when element is object/array/number/bool/null rather than string
    val rawElement: String,        // exact verbatim string or raw JSON fragment
    val subCode: String,
    val embeddedSubName: String?,
    val prefixBeforeValue: String, // exact delimiter prefix preserved on edit (e.g. "4: : ")
    val originalValue: StudioTypedValue,
    val hasMalformedDelimiter: Boolean = false
)

/**
 * Represents an entry in the backup map in original source order.
 * Either a Universal Flag array (`isFlagArray = true`) or a verbatim raw entry (`_qe_overrides_`, nested object, unknown scalar).
 */
data class StudioBackupEntrySlot(
    val rawKey: String,
    val orderIndex: Int,
    val isFlagArray: Boolean,
    val isQeOverrides: Boolean = false,
    val rawNonArrayJson: String? = null,
    val universalCode: String = "",
    val embeddedUniversalName: String? = null,
    val subRecords: List<StudioBackupSubRecord> = emptyList()
)

@Immutable
data class StudioBackupValidationReport(
    val isValid: Boolean,
    val detectedFormat: StudioBackupFormat,
    val byteSize: Long,
    val sha256: String,
    val totalEntryCount: Int,
    val universalFlagCount: Int,
    val subFlagCount: Int,
    val hasQeOverrides: Boolean,
    val unknownKeyCount: Int,
    val duplicateUniversalKeyCount: Int,
    val duplicateSubCodeCount: Int,
    val emptyParameterListCount: Int,
    val nonStringArrayElementCount: Int,
    val malformedEntryCount: Int,
    val lineError: Int? = null,
    val columnError: Int? = null,
    val errorSummary: String? = null,
    val issues: List<MappingIssueItem> = emptyList()
)

/**
 * Strictly immutable snapshot of the user's imported backup file.
 * Never mutated in place; edits live inside [StudioWorkingOverlay].
 */
class StudioBackupDocument(
    val id: String,
    val fileName: String,
    val internalCopyFileName: String?,
    val uriString: String?,
    val importedAt: Long,
    val detectedFormat: StudioBackupFormat,
    val keyStyle: BackupKeyStyle,
    val subStyle: BackupSubStyle,
    val metadata: StudioBackupMetadata,
    val entriesInOrder: List<StudioBackupEntrySlot>,
    val flagIndicesByUniversalCode: Map<String, List<Int>>,
    val flagIndicesByNameLower: Map<String, List<Int>>,
    val subRecordBySlotKey: Map<String, Pair<Int, Int>>, // slotKey -> (entryIndex, subIndex)
    val subSlotKeysByCodePair: Map<String, List<String>>, // "$uCode\u0000$sCode" -> slotKeys
    val duplicateUniversalKeys: List<String>,
    val duplicateSubPairs: List<String>,
    val conflictingSubValuePairs: List<String>,
    val validation: StudioBackupValidationReport,
    val parseDurationMs: Long
)

/**
 * Optional compatible template imported explicitly by the user to provide envelope structure
 * and/or documented default parameter values for newly added entries.
 */
class StudioTemplateDocument(
    val fileName: String,
    val format: StudioBackupFormat,
    val keyStyle: BackupKeyStyle,
    val subStyle: BackupSubStyle,
    val metadata: StudioBackupMetadata,
    val defaultValuesByCodePair: Map<String, StudioTypedValue>, // "$uCode\u0000$sCode" -> typed value
    val importedAt: Long
)

@Immutable
data class StudioBackupCategoryStat(
    val category: String,
    val universalCount: Int,
    val subFlagCount: Int,
    val missingNewUniversalCount: Int,
    val missingNewSubFlagCount: Int,
    val enabledCount: Int,
    val disabledCount: Int,
    val nonBooleanCount: Int
)

@Immutable
data class StudioBackupAnalysisStats(
    val totalBackupEntries: Int,
    val backupUniversalCount: Int,
    val backupSubFlagCount: Int,
    val presentInActiveMappingCount: Int,
    val presentOnlyInNewMappingCount: Int,
    val unmappedBackupUniversalCount: Int,
    val unknownBackupSubCodeCount: Int,
    val missingUniversalDefCount: Int,
    val newlyAvailableUniversalMissingCount: Int,
    val newlyAvailableSubMissingCount: Int,
    val existingMatchedUniversalCount: Int,
    val duplicateBackupEntryCount: Int,
    val conflictingBackupValueCount: Int,
    val emptyParameterListCount: Int,
    val enabledBooleanCount: Int,
    val disabledBooleanCount: Int,
    val partialParentCount: Int,
    val booleanSubCount: Int,
    val nonBooleanSubCount: Int,
    val activeMappingCoveragePercent: Float,
    val newMappingCoveragePercent: Float,
    val backupMappingCoveragePercent: Float,
    val unmatchedEntryCount: Int,
    val statusLabel: String
)

class StudioBackupMatchReport(
    val stats: StudioBackupAnalysisStats,
    val presentInActiveCodes: Set<String>,
    val presentOnlyInNewCodes: Set<String>,
    val unmappedBackupCodes: Set<String>,
    val existingBackupUniversalCodes: Set<String>,
    val existingBackupSubPairs: Set<String>, // "$uCode\u0000$sCode"
    val missingNewUniversalCodes: Set<String>,
    val missingNewSubPairs: Set<String>,
    val categoryStats: List<StudioBackupCategoryStat>,
    val backupConflicts: List<StudioConflictItem>,
    val analyzedAt: Long
)

/**
 * Newly added (staged/integrated) sub-flag entry inside the working overlay.
 */
@Immutable
data class StudioStagedSubEntry(
    val universalCode: String,
    val universalName: String,
    val subCode: String,
    val subName: String,
    val category: String,
    val value: StudioTypedValue,
    val defaultValueSnapshot: StudioTypedValue = StudioTypedValue.UNCONFIGURED,
    val isCommittedToBackup: Boolean = true,
    val addedAt: Long = System.currentTimeMillis()
) {
    val pairKey: String get() = "$universalCode\u0000$subCode"
}

/**
 * Incremental mutation of an existing sub-flag inside the immutable backup document.
 */
@Immutable
data class StudioExistingValueEdit(
    val slotKey: String,
    val universalCode: String,
    val subCode: String,
    val subName: String,
    val category: String,
    val originalValue: StudioTypedValue,
    val updatedValue: StudioTypedValue,
    val editedAt: Long = System.currentTimeMillis()
)

@Immutable
data class StudioMetadataOverride(
    val name: String? = null,
    val author: String? = null,
    val version: String? = null,
    val releaseDate: String? = null,
    val changelog: String? = null,
    val backupId: String? = null,
    val releaseId: String? = null,
    val useOverride: Boolean = false
)

/**
 * Compact incremental overlay applied on top of [StudioBackupDocument] without copying 50k entries.
 */
data class StudioWorkingOverlay(
    val stagedEntries: Map<String, StudioStagedSubEntry> = emptyMap(), // "$uCode\u0000$sCode"
    val stagedOrder: List<String> = emptyList(),
    val existingEdits: Map<String, StudioExistingValueEdit> = emptyMap(), // slotKey
    val skippedPairKeys: Set<String> = emptySet(), // "$uCode\u0000$sCode"
    val labelMetadataOverrides: Map<String, String> = emptyMap(), // uCode -> mapped label adopted
    val conflictResolutions: Map<String, StudioConflictResolutionAction> = emptyMap(),
    val metadataOverride: StudioMetadataOverride = StudioMetadataOverride()
) {
    val addedCount: Int get() = stagedEntries.values.count { it.isCommittedToBackup && it.pairKey !in skippedPairKeys }
    val unconfiguredAddedCount: Int
        get() = stagedEntries.values.count {
            it.isCommittedToBackup && it.pairKey !in skippedPairKeys && !it.value.isConfigured
        }
    val modifiedExistingCount: Int get() = existingEdits.size
    val skippedCount: Int get() = skippedPairKeys.size
    val hasChanges: Boolean
        get() = stagedEntries.isNotEmpty() || existingEdits.isNotEmpty() || skippedPairKeys.isNotEmpty() ||
            conflictResolutions.isNotEmpty() || metadataOverride.useOverride
}

@Immutable
data class StudioLiveCounts(
    val enabledCount: Int = 0,
    val disabledCount: Int = 0,
    val nonBooleanCount: Int = 0,
    val partialParentCount: Int = 0,
    val addedUniversalCount: Int = 0,
    val addedSubCount: Int = 0,
    val modifiedExistingCount: Int = 0,
    val skippedCount: Int = 0,
    val preservedUniversalCount: Int = 0,
    val preservedSubCount: Int = 0,
    val unconfiguredStagedCount: Int = 0,
    val resolvedConflictCount: Int = 0,
    val unresolvedConflictCount: Int = 0,
    val estimatedExportBytes: Long = 0L
)

enum class StudioUndoKind(val label: String) {
    SELECTION("Selection"),
    ADD_FLAGS("Add Flags"),
    VALUE_EDIT("Value Edit"),
    CONFLICT_RESOLUTION("Conflict Resolution"),
    RESTORE_BACKUP("Restore Backup"),
    METADATA_EDIT("Metadata Edit")
}

data class StudioUndoAction(
    val kind: StudioUndoKind,
    val description: String,
    val timestamp: Long = System.currentTimeMillis(),
    val prevSelectedUniversalKeys: Set<String>? = null,
    val nextSelectedUniversalKeys: Set<String>? = null,
    val prevSelectedSubKeys: Set<String>? = null,
    val nextSelectedSubKeys: Set<String>? = null,
    val prevOverlay: StudioWorkingOverlay? = null,
    val nextOverlay: StudioWorkingOverlay? = null
)

enum class StudioPreviewFilter(val label: String) {
    FULL_UPDATED("Full Updated"),
    ADDED_ONLY("Added"),
    PRESERVED_ONLY("Preserved"),
    MODIFIED_ONLY("Modified"),
    SKIPPED_ONLY("Skipped"),
    SELECTED_UNIVERSAL("Selected Flags"),
    SELECTED_SUBFLAGS("Selected Subs"),
    ENABLED_ONLY("Enabled"),
    DISABLED_ONLY("Disabled"),
    BY_CATEGORY("By Category"),
    ORIGINAL_BACKUP("Original"),
    SIDE_BY_SIDE("Side-by-Side")
}

@Immutable
data class StudioPreviewSubLine(
    val pairKey: String,
    val slotKey: String?,
    val subCode: String,
    val subName: String,
    val originalFormatted: String?,
    val updatedFormatted: String?,
    val value: StudioTypedValue,
    val badge: String, // "NEW", "MODIFIED", "PRESERVED", "SKIPPED", "UNCONFIGURED", "RAW"
    val isRawJson: Boolean = false
)

@Immutable
data class StudioPreviewFlagGroup(
    val groupKey: String,
    val rawKey: String,
    val universalCode: String,
    val universalName: String,
    val category: String,
    val badge: String, // "NEW", "UPDATED", "PRESERVED", "SKIPPED", "QE", "EXTRA"
    val subLines: List<StudioPreviewSubLine>,
    val rawExtraJson: String? = null
)

enum class StudioExportScope(val label: String) {
    FULL_UPDATED_BACKUP("Full Updated Backup"),
    SELECTED_ENTRIES_ONLY("Selected Entries Only")
}

@Immutable
data class StudioExportValidationReport(
    val canExport: Boolean,
    val hasCriticalFailures: Boolean,
    val warningCount: Int,
    val criticalCount: Int,
    val originalEntryCount: Int,
    val projectedEntryCount: Int,
    val originalSubCount: Int,
    val projectedSubCount: Int,
    val addedSubCount: Int,
    val modifiedSubCount: Int,
    val skippedSubCount: Int,
    val qeOverridesPreserved: Boolean,
    val originalMetadataPreserved: Boolean,
    val parentChildValid: Boolean,
    val estimatedBytes: Long,
    val integrityStatusLabel: String,
    val issues: List<MappingIssueItem>
)

@Immutable
data class StudioExportVerificationResult(
    val success: Boolean,
    val fileName: String,
    val format: StudioBackupFormat,
    val scope: StudioExportScope,
    val bytesWritten: Long,
    val verifiedJsonValid: Boolean,
    val verifiedStructureValid: Boolean,
    val verifiedMetadataValid: Boolean,
    val verifiedEntryCount: Int,
    val expectedEntryCount: Int,
    val verifiedValuesMatched: Int,
    val verifiedValuesTotal: Int,
    val verifiedQeOverridesPreserved: Boolean,
    val durationMs: Long,
    val exportedAt: Long,
    val summaryMessage: String
)

enum class StudioHistoryKind(val label: String) {
    COMPARISON("Comparisons"),
    MAPPING_IMPORT("Mappings"),
    BACKUP_IMPORT("Backups"),
    BACKUP_UPDATE("Updates"),
    EXPORT("Exports"),
    CONFLICT("Conflicts")
}

@Immutable
data class StudioHistoryEntry(
    val id: String,
    val kind: StudioHistoryKind,
    val title: String,
    val detail: String,
    val timestamp: Long,
    val success: Boolean = true
)

@Immutable
data class StudioChangeLogEntry(
    val id: String,
    val timestamp: Long,
    val category: String,
    val summary: String
)

@Immutable
data class StudioNamedSession(
    val id: String,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long,
    val baselineSourceName: String,
    val baselineIsCustom: Boolean,
    val targetSavedSourceId: String?,
    val targetDisplayName: String?,
    val backupInternalFileName: String?,
    val backupDisplayName: String?,
    val summaryText: String,
    val addedCount: Int,
    val modifiedCount: Int,
    val selectedUniversalCount: Int,
    val selectedSubCount: Int,
    val isAutoSave: Boolean = false
)

@Immutable
data class StudioConfigDraft(
    val id: String,
    val name: String,
    val savedAt: Long,
    val entryCount: Int,
    val entriesJson: String
)

enum class ValueFilterMode(val label: String) {
    ALL("All"),
    UNCONFIGURED("Needs Config"),
    MODIFIED("Modified"),
    UNMODIFIED("Unmodified"),
    STAGED_NEW("New Staged"),
    BOOLEAN_ONLY("Boolean"),
    NON_BOOLEAN("Non-Boolean")
}

enum class SelectionFilterMode(val label: String) {
    ALL("All"),
    SELECTED_ONLY("Selected"),
    UNSELECTED_ONLY("Unselected")
}

@Immutable
data class StudioSearchFilterState(
    val query: String = "",
    val statusFilters: Set<DiffStatus> = setOf(DiffStatus.NEW),
    val duplicatesOnly: Boolean = false,
    val conflictsOnly: Boolean = false,
    val missingFromBackupOnly: Boolean = false,
    val selectedCategories: Set<String> = emptySet(), // empty = all
    val categorySearchQuery: String = "",
    val selectionFilter: SelectionFilterMode = SelectionFilterMode.ALL,
    val compactCards: Boolean = false
) {
    val activeFilterCount: Int
        get() = (if (query.isNotBlank()) 1 else 0) +
            (if (statusFilters.isNotEmpty() && statusFilters.size < DiffStatus.entries.size) 1 else 0) +
            (if (duplicatesOnly) 1 else 0) +
            (if (conflictsOnly) 1 else 0) +
            (if (missingFromBackupOnly) 1 else 0) +
            (if (selectedCategories.isNotEmpty()) 1 else 0) +
            (if (selectionFilter != SelectionFilterMode.ALL) 1 else 0)
}

@Immutable
data class StudioParameterRow(
    val rowId: String,
    val isStagedNew: Boolean,
    val pairKey: String,
    val slotKey: String?,
    val universalCode: String,
    val universalName: String,
    val subCode: String,
    val subName: String,
    val category: String,
    val originalValue: StudioTypedValue,
    val currentValue: StudioTypedValue,
    val isModified: Boolean,
    val isSkipped: Boolean,
    val isRawJson: Boolean = false
)

@Immutable
data class StudioWorkflowChecklistItem(
    val step: StudioWorkflowStep,
    val title: String,
    val subtitle: String,
    val isComplete: Boolean,
    val hasWarning: Boolean = false
)

@Immutable
data class StudioBenchmarkResult(
    val flagCount: Int,
    val subFlagCount: Int,
    val parseMs: Long,
    val compareMs: Long,
    val backupMatchMs: Long,
    val exportMs: Long,
    val peakDeltaKb: Long,
    val completedAt: Long
)

@Immutable
data class StudioErrorState(
    val title: String,
    val detail: String,
    val line: Int? = null,
    val column: Int? = null,
    val recoveryHint: String
)

enum class StudioReportKind(val label: String, val fileSlug: String) {
    COMPARISON_DETAILED("Detailed Comparison Report", "comparison_detailed"),
    COMPARISON_COMPACT("Compact Comparison Report", "comparison_compact"),
    BACKUP_ANALYSIS("Backup Analysis Report", "backup_analysis"),
    CONFLICT_RESOLUTION("Conflict Resolution Report", "conflict_resolution"),
    VALIDATION("Validation & Integrity Report", "validation_report"),
    SELECTED_FLAGS("Selected Flags Report", "selected_flags"),
    CATEGORY_WISE("Category-Wise Comparison Report", "category_comparison")
}
