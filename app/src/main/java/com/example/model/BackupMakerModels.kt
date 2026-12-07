package com.example.model

import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

internal object MakerFastId {
    private val seq = AtomicLong(1L)
    fun nextFlagId(): String = "mf_${seq.getAndIncrement()}"
    fun nextSubId(): String = "ms_${seq.getAndIncrement()}"
}

enum class BackupMakerSection(val title: String) {
    DETAILS("Backup Details"),
    MAPPING_SOURCE("Mapping Source"),
    CATEGORIES("Flag Categories"),
    UNIVERSAL_FLAGS("Universal Flags"),
    SUBFLAGS("Subflags"),
    SELECTED_FLAGS("Selected Flags"),
    PREVIEW("Backup Preview"),
    EXPORT("Export Backup")
}

enum class BackupMakerExportFormat(
    val title: String,
    val extension: String,
    val defaultFileName: String,
    val badge: String
) {
    IBACKUP(
        title = "iBackup (.ibackup)",
        extension = ".ibackup",
        defaultFileName = "Askxtylishh_Backup.ibackup",
        badge = "manifest_v2"
    ),
    STANDARD_JSON(
        title = "Standard JSON (.json)",
        extension = ".json",
        defaultFileName = "Askxtylishh_Backup.json",
        badge = "numeric"
    ),
    INSTA_AIR(
        title = "InstaAir JSON (.json)",
        extension = ".json",
        defaultFileName = "Askxtylishh_InstaAir.json",
        badge = "InstaAir"
    ),
    HUSH_GRAM(
        title = "HushGram JSON (.json)",
        extension = ".json",
        defaultFileName = "Askxtylishh_HushGram.json",
        badge = "HushGram"
    )
}

enum class BackupExportScope(val label: String) {
    COMPLETE("Complete Backup"),
    SELECTED_FLAGS("Selected Flags Only"),
    SELECTED_CATEGORIES("Selected Categories Only"),
    ENABLED_ONLY("Enabled Flags Only"),
    DISABLED_ONLY("Disabled Flags Only"),
    MODIFIED_ONLY("Modified Flags Only"),
    SINGLE_CATEGORY("Specific Category"),
    UNIVERSAL_ONLY("Universal Flags Only (No Subflags)"),
    SELECTED_SUBFLAGS("Selected Subflags Only"),
    CURRENT_SEARCH("Current Search Results")
}

enum class BackupMakerMappingChoice(val label: String) {
    BUILT_IN("Built-in Mapping"),
    CUSTOM_ACTIVE("Active Custom Mapping"),
    IMPORTED_FILE("Imported Mapping File"),
    TEMPLATE_BACKUP("Compatible Backup Template"),
    EMPTY_BACKUP("Empty Backup Workspace")
}

enum class MakerValueType(val label: String) {
    BOOLEAN("Boolean"),
    INTEGER("Integer"),
    DECIMAL("Decimal"),
    STRING("String"),
    EMPTY("Empty")
}

enum class MakerFilterOption(val label: String) {
    ALL("All"),
    ENABLED("Enabled"),
    DISABLED("Disabled"),
    MODIFIED("Modified"),
    UNMODIFIED("Unmodified"),
    NO_SUBFLAGS("No Subflags"),
    HAS_SUBFLAGS("Has Subflags"),
    UNKNOWN("Unknown"),
    DUPLICATE("Duplicates"),
    SELECTED("Selected"),
    FAVORITE("Favorites")
}

enum class MakerSearchTarget(val label: String) {
    ALL("All Fields"),
    UNIVERSAL_CODE("Universal Code"),
    SUBFLAG_CODE("Subflag Code"),
    UNIVERSAL_NAME("Universal Name"),
    SUBFLAG_NAME("Subflag Name"),
    CATEGORY("Category"),
    VALUE("Value")
}

enum class MakerSortOrder(val label: String) {
    FLAG_NUMBER("# Order"),
    NAME_ASC("Name A-Z"),
    CODE_ASC("Code Asc"),
    SUBFLAGS_DESC("Most Subflags"),
    MODIFIED_FIRST("Modified First")
}

data class MakerDirectSubFlagMatch(
    val parentFlagId: String,
    val parentSequenceNumber: Int,
    val parentCode: String,
    val parentName: String,
    val parentCategory: String,
    val parentIsEnabled: Boolean,
    val subFlag: MakerSubFlag
)

data class MakerSubFlag(
    val id: String = MakerFastId.nextSubId(),
    val number: Int,
    val code: String,
    val name: String,
    val value: String = "true",
    val valueType: MakerValueType = MakerValueType.BOOLEAN,
    val isIncluded: Boolean = true,
    val rawKeyPrefix: String = "",
    val originalCode: String = code,
    val originalName: String = name,
    val originalValue: String = value,
    val originalIsIncluded: Boolean = isIncluded,
    val isUnknown: Boolean = false,
    val isModified: Boolean = false,
    val note: String = ""
) {
    fun toBackupArrayEntry(): String =
        if (code.isNotBlank()) "${code.trim()}: : $value" else value
}

data class MakerUniversalFlag(
    val id: String = MakerFastId.nextFlagId(),
    val sequenceNumber: Int,
    val code: String,
    val name: String,
    val category: String,
    val isEnabled: Boolean = false,
    val subFlags: List<MakerSubFlag> = emptyList(),
    val rawBackupKey: String = if (code.isNotBlank()) "${code.trim()}:" else name,
    val originalCode: String = code,
    val originalName: String = name,
    val originalIsEnabled: Boolean = isEnabled,
    val originalSubFlags: List<MakerSubFlag>? = null,
    val isUnknown: Boolean = false,
    val isModified: Boolean = false,
    val isCustomAdded: Boolean = false,
    val isFavorite: Boolean = false,
    val wasInTemplate: Boolean = false,
    val note: String = "",
    val lastEditedAt: Long = 0L
)

data class MakerPreviewState(
    val text: String = "",
    val isGenerating: Boolean = false,
    val error: String? = null,
    val totalFlagsInScope: Int = 0
)

data class MakerIBackupMetadata(
    val id: Long = 1000001L,
    val releaseId: String = UUID.randomUUID().toString(),
    val name: String = "Askxtylishh Backup",
    val author: String = "MetaTools User",
    val authorId: String = "",
    val version: String = "1.0",
    val releaseDate: String = "",
    val changelog: String = "Created with MetaTools Backup File Maker"
)

/**
 * Strictly isolated InstaAir metadata. Never auto-fills or copies into HushGram.
 * Empty defaults require explicit user entry or compatible InstaAir template import.
 */
data class MakerInstaAirMetadata(
    val project: String = "InstaAir-overrides",
    val format: Int = 1,
    val hostPackage: String = "com.instagram.android",
    val hostVersion: String = "",
    val hostCodeText: String = "",
    val schemaSha256: String = "",
    val schemaParametersText: String = ""
)

/**
 * Strictly isolated HushGram metadata. Never auto-fills or copies into InstaAir.
 * Empty defaults require explicit user entry or compatible HushGram template import.
 */
data class MakerHushGramMetadata(
    val project: String = "HushGram-overrides",
    val format: Int = 1,
    val hostPackage: String = "com.instagram.android",
    val hostVersion: String = "",
    val hostCodeText: String = "",
    val schemaSha256: String = "",
    val schemaParametersText: String = ""
)

data class MakerMetadataPreset(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val targetFormat: BackupMakerExportFormat,
    val iBackupMeta: MakerIBackupMetadata? = null,
    val instaAirMeta: MakerInstaAirMetadata? = null,
    val hushGramMeta: MakerHushGramMetadata? = null,
    val createdAt: Long = System.currentTimeMillis()
)

data class MakerDashboardStats(
    val totalUniversalFlags: Int = 0,
    val totalSubFlags: Int = 0,
    val enabledFlags: Int = 0,
    val disabledFlags: Int = 0,
    val modifiedFlags: Int = 0,
    val selectedFlags: Int = 0,
    val selectedSubFlags: Int = 0,
    val unknownFlags: Int = 0,
    val duplicateCount: Int = 0,
    val duplicateSubFlagsCount: Int = 0,
    val qeOverridesCount: Int = 0,
    val estimatedExportBytes: Long = 0L
)

data class MakerCategoryStat(
    val categoryName: String,
    val universalCount: Int,
    val subFlagCount: Int,
    val enabledCount: Int,
    val disabledCount: Int,
    val modifiedCount: Int,
    val selectedCount: Int
)

enum class MakerValidationSeverity {
    ERROR,
    WARNING,
    INFO
}

data class MakerValidationIssue(
    val severity: MakerValidationSeverity,
    val code: String,
    val message: String,
    val targetFormat: BackupMakerExportFormat? = null
)

data class MakerValidationReport(
    val format: BackupMakerExportFormat,
    val isValid: Boolean,
    val issues: List<MakerValidationIssue> = emptyList(),
    val exportedUniversalCount: Int = 0,
    val exportedSubFlagCount: Int = 0
)

data class MakerEntryChangeRecord(
    val id: String = UUID.randomUUID().toString(),
    val flagId: String,
    val flagCode: String,
    val flagName: String,
    val fieldChanged: String,
    val oldValue: String,
    val newValue: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class BackupMakerWorkspaceSummary(
    val id: String,
    val name: String,
    val mappingChoice: BackupMakerMappingChoice,
    val sourceLabel: String,
    val universalCount: Int,
    val enabledCount: Int,
    val modifiedCount: Int,
    val updatedAt: Long = System.currentTimeMillis()
)

data class BackupMakerDraft(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val sourceLabel: String,
    val iBackupMeta: MakerIBackupMetadata,
    val instaAirMeta: MakerInstaAirMetadata,
    val hushGramMeta: MakerHushGramMetadata,
    val qeOverridesRawJson: String = "[]",
    val modifiedFlagsPayload: String = "[]",
    val universalCount: Int = 0,
    val enabledCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

data class BackupMakerExportHistoryEntry(
    val id: String = UUID.randomUUID().toString(),
    val fileName: String,
    val format: BackupMakerExportFormat,
    val scope: BackupExportScope,
    val universalCount: Int,
    val subFlagCount: Int,
    val byteSize: Long,
    val snapshotPayload: String = "",
    val exportedAt: Long = System.currentTimeMillis()
)
