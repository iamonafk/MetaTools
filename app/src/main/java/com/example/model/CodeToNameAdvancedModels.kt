package com.example.model

import java.util.UUID

enum class DetectedJsonFormat(val label: String, val description: String) {
    CODE_BASED_BACKUP("Code-Based MetaConfig Backup", "Numeric universal & subflag codes in colon format"),
    NAME_BASED_BACKUP("Name-Based MetaConfig Backup", "Already contains resolved universal & subflag names"),
    IBACKUP_ENVELOPE("Instagram iBackup Envelope", "Wrapped with manifest_version, info, and backup object"),
    NESTED_OBJECT_CODES("Nested Object Code Structure", "Numeric universal codes mapping to JSON sub-objects"),
    MAPPING_ARRAY("MetaConfig Mapping Array", "Root JSON array of colon-separated mapping definitions"),
    UNKNOWN("Unrecognized / Custom JSON", "Valid JSON but does not match standard MetaConfig schema")
}

data class JsonFormatDetectionReport(
    val format: DetectedJsonFormat,
    val totalTopKeys: Int,
    val numericCodeKeys: Int,
    val alreadyNamedKeys: Int,
    val hasQeOverrides: Boolean,
    val hasNestedBackupEnvelope: Boolean,
    val validationIssues: List<String>,
    val recommendedSource: CodeToNameMappingSource,
    val builtInMatchRate: Float,
    val customMatchRate: Float
)

data class MappingCollisionItem(
    val scope: String, // "UNIVERSAL" or "SUBFLAG"
    val code: String,
    val parentCode: String? = null,
    val candidateNames: List<String>
)

data class ManualCodeCorrection(
    val id: String = UUID.randomUUID().toString(),
    val scope: String, // "UNIVERSAL" or "SUBFLAG"
    val universalCode: String,
    val subFlagCode: String = "",
    val assignedName: String,
    val updatedAt: Long = System.currentTimeMillis()
)

data class MappingConfidenceReport(
    val exactUniversalMatches: Int,
    val manualUniversalOverrides: Int,
    val ambiguousUniversalCodes: Int,
    val unmappedUniversalCodes: Int,
    val exactSubFlagMatches: Int,
    val manualSubFlagOverrides: Int,
    val ambiguousSubFlagCodes: Int,
    val unmappedSubFlagCodes: Int
)

data class EntryCountVerification(
    val inputTopKeys: Int,
    val outputTopKeys: Int,
    val inputUniversalCount: Int,
    val outputUniversalCount: Int,
    val inputSubFlagCount: Int,
    val outputSubFlagCount: Int,
    val inputNonFlagCount: Int,
    val outputNonFlagCount: Int,
    val nullPreservedCount: Int,
    val emptyPreservedCount: Int,
    val isVerifiedMatch: Boolean
)

data class CodeToNameDiffItem(
    val scope: String, // "UNIVERSAL" or "SUBFLAG"
    val parentCode: String,
    val originalKeyOrEntry: String,
    val convertedKeyOrEntry: String,
    val category: String
)

data class CodeToNameConversionOptions(
    val includeOnlyCategories: Set<String> = emptySet(),
    val excludeCategories: Set<String> = emptySet(),
    val selectedUniversalCodes: Set<String>? = null, // null = all
    val excludedSubFlagKeys: Set<String> = emptySet(), // "uCode::subCode"
    val useManualCorrections: Boolean = true,
    val preserveUnknownProperties: Boolean = true,
    val preserveKeyOrder: Boolean = true,
    val direction: ConversionDirection = ConversionDirection.CODE_TO_NAME,
    val indentOption: JsonIndentOption = JsonIndentOption.TWO_SPACES
)

data class AdvancedCodeToNameResult(
    val baseResult: CodeToNameResult,
    val inputChecksum: String,
    val outputChecksum: String,
    val verification: EntryCountVerification,
    val confidenceReport: MappingConfidenceReport,
    val collisions: List<MappingCollisionItem>,
    val diffItems: List<CodeToNameDiffItem>,
    val flagCategories: Map<String, String> // numericCode -> category
)

enum class BatchItemStatus(val label: String) {
    QUEUED("Queued"),
    RUNNING("Converting"),
    COMPLETED("Completed"),
    FAILED("Failed"),
    PAUSED("Paused"),
    CANCELLED("Cancelled")
}

data class BatchConversionItem(
    val id: String = UUID.randomUUID().toString(),
    val fileName: String,
    val rawContent: String,
    val byteSize: Long,
    val status: BatchItemStatus = BatchItemStatus.QUEUED,
    val processedEntries: Int = 0,
    val totalEntries: Int = 0,
    val result: AdvancedCodeToNameResult? = null,
    val errorMessage: String? = null
)

data class CodeToNameRecoveryDraft(
    val inputJson: String,
    val fileName: String,
    val mappingSource: CodeToNameMappingSource,
    val timestamp: Long
)
