package com.example.model

enum class IBackupInputStructure(val label: String) {
    IBACKUP_ENVELOPE("Instagram iBackup"),
    CODE_BASED_JSON("Code-Based JSON Backup"),
    NAME_BASED_JSON("Name-Based JSON Backup"),
    MIXED_OR_CUSTOM_JSON("Custom JSON Object"),
    INVALID("Invalid / Empty")
}

data class IBackupStructureAnalysis(
    val detectedStructure: IBackupInputStructure,
    val recommendedMode: ConversionMode,
    val hasManifestVersion: Boolean,
    val manifestVersionValue: Int?,
    val hasInfoBlock: Boolean,
    val hasBackupBlock: Boolean,
    val extraRootKeys: List<String>,
    val emptyArrayKeys: List<String>,
    val qeOverridesCount: Int,
    val totalUniversalKeys: Int,
    val totalSubFlagEntries: Int,
    val numericUniversalCount: Int,
    val namedUniversalCount: Int,
    val unknownBackupPropertyCount: Int,
    val duplicateRawJsonKeys: List<String>,
    val inputSha256: String,
    val byteSize: Long
)

data class IBackupValidationIssue(
    val field: String,
    val severity: ValidationSeverity,
    val message: String,
    val autoFixHint: String? = null
)

enum class ValidationSeverity {
    ERROR,
    WARNING,
    INFO
}

data class IBackupValidationReport(
    val isValidForConversion: Boolean,
    val manifestValid: Boolean,
    val metadataValid: Boolean,
    val releaseIdValid: Boolean,
    val backupIdValid: Boolean,
    val backupPayloadValid: Boolean,
    val issues: List<IBackupValidationIssue>
)

data class IBackupMetadataPreset(
    val id: String,
    val presetName: String,
    val backupName: String,
    val author: String,
    val authorId: Long,
    val version: String,
    val changelog: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class IBackupChangelogTemplate(
    val id: String,
    val title: String,
    val content: String
)

data class IBackupMetadataDiffItem(
    val field: String,
    val leftValue: String,
    val rightValue: String,
    val changed: Boolean
)

data class IBackupBackupDiffItem(
    val key: String,
    val status: String, // ADDED, REMOVED, MODIFIED
    val beforeSummary: String,
    val afterSummary: String
)

data class IBackupComparisonResult(
    val metadataDiffs: List<IBackupMetadataDiffItem>,
    val backupDiffs: List<IBackupBackupDiffItem>,
    val addedBackupKeys: Int,
    val removedBackupKeys: Int,
    val modifiedBackupKeys: Int,
    val unchangedBackupKeys: Int
)

data class IBackupConversionVerification(
    val inputBackupKeyCount: Int,
    val outputBackupKeyCount: Int,
    val inputUniversalFlags: Int,
    val outputUniversalFlags: Int,
    val inputSubFlagEntries: Int,
    val outputSubFlagEntries: Int,
    val emptyArraysPreserved: Boolean,
    val qeOverridesPreserved: Boolean,
    val countsMatchExactly: Boolean,
    val inputSha256: String,
    val outputSha256: String,
    val inputBytes: Long,
    val outputBytes: Long,
    val warnings: List<String>
)

data class IBackupBatchQueueItem(
    val id: String,
    val fileName: String,
    val rawContent: String,
    val direction: ConversionMode,
    val detectedStructure: IBackupInputStructure,
    val status: BatchItemStatus = BatchItemStatus.QUEUED,
    val progressPercent: Int = 0,
    val outputContent: String? = null,
    val suggestedOutputName: String? = null,
    val preview: ConversionPreview? = null,
    val verification: IBackupConversionVerification? = null,
    val errorMessage: String? = null
)

data class IBackupHistoryRecord(
    val id: String,
    val timestamp: Long,
    val sourceFileName: String,
    val suggestedOutputName: String,
    val mode: ConversionMode,
    val universalCount: Int,
    val subFlagCount: Int,
    val inputSha256Short: String,
    val outputSha256Short: String,
    val validationPassed: Boolean
)

data class IBackupRecoverySession(
    val mode: ConversionMode,
    val sourceFileName: String?,
    val rawInputContent: String,
    val convertedOutput: String?,
    val inputBackupName: String,
    val inputAuthor: String,
    val inputVersion: String,
    val inputChangelog: String,
    val inputBackupId: String,
    val inputAuthorId: String,
    val savedAt: Long
)
