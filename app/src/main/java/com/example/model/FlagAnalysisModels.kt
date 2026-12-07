package com.example.model

import org.json.JSONObject

enum class BackupFileType {
    IBACKUP,
    JSON
}

enum class FlagAnalysisExportFormat(
    val displayName: String,
    val extension: String,
    val badge: String
) {
    JSON("JSON", ".json", "JSON"),
    IBACKUP("iBackup", ".ibackup", "iBackup"),
    HUSH_GRAM("HushGram", ".json", "HushGram"),
    INSTA_AIR("InstaAir", ".json", "InstaAir")
}

data class AnalysisIBackupExportMeta(
    val id: Long = 1000001L,
    val releaseId: String = "",
    val name: String = "",
    val author: String = "",
    val authorId: String = "",
    val version: String = "1.0",
    val releaseDate: String = "",
    val changelog: String = ""
)

/**
 * Strictly isolated InstaAir metadata container. Empty defaults prevent fabricated SHA-256 or host codes.
 */
data class AnalysisInstaAirExportMeta(
    val project: String = "InstaAir-overrides",
    val format: Int = 1,
    val hostPackage: String = "com.instagram.android",
    val hostVersion: String = "",
    val hostCodeText: String = "",
    val schemaSha256: String = "",
    val schemaParametersText: String = ""
)

/**
 * Strictly isolated HushGram metadata container. Empty defaults prevent cross-contamination from InstaAir.
 */
data class AnalysisHushGramExportMeta(
    val project: String = "HushGram-overrides",
    val format: Int = 1,
    val hostPackage: String = "com.instagram.android",
    val hostVersion: String = "",
    val hostCodeText: String = "",
    val schemaSha256: String = "",
    val schemaParametersText: String = ""
)

data class AnalysisExportOptions(
    val format: FlagAnalysisExportFormat = FlagAnalysisExportFormat.JSON,
    val iBackupMeta: AnalysisIBackupExportMeta = AnalysisIBackupExportMeta(),
    val instaAirMeta: AnalysisInstaAirExportMeta = AnalysisInstaAirExportMeta(),
    val hushGramMeta: AnalysisHushGramExportMeta = AnalysisHushGramExportMeta()
)

/**
 * Filter mode for flag search and browsing in Flag Analysis.
 */
enum class FlagAnalysisFilter {
    ALL,
    ENABLED,
    DISABLED,
    MODIFIED,
    UNKNOWN
}

/**
 * Represents an analyzed subflag entry from the backup.
 */
data class AnalyzedSubFlag(
    val subCode: String,
    val name: String,
    val isUnknown: Boolean,
    val isEnabled: Boolean,
    val originalEnabled: Boolean,
    val rawEntryString: String,
    val isBooleanValue: Boolean = true
) {
    val isModified: Boolean
        get() = isBooleanValue && isEnabled != originalEnabled

    val nonBooleanValueText: String
        get() {
            val idxDouble = rawEntryString.indexOf(": :")
            if (idxDouble >= 0) return rawEntryString.substring(idxDouble + 3).trim()
            val idxSingle = rawEntryString.indexOf(':')
            return if (idxSingle >= 0) rawEntryString.substring(idxSingle + 1).trim() else rawEntryString
        }
}

/**
 * Represents an analyzed universal flag entry from the backup containing its subflags.
 */
data class AnalyzedUniversalFlag(
    val code: String,
    val rawKey: String,
    val name: String,
    val category: String,
    val isUnknown: Boolean,
    val subFlags: List<AnalyzedSubFlag>
) {
    val totalSubFlags: Int
        get() = subFlags.size

    val enabledSubFlags: Int
        get() = subFlags.count { it.isBooleanValue && it.isEnabled }

    val disabledSubFlags: Int
        get() = subFlags.count { it.isBooleanValue && !it.isEnabled }

    val hasUnknownSubFlags: Boolean
        get() = subFlags.any { it.isUnknown }

    val isModified: Boolean
        get() = subFlags.any { it.isModified }
}

/**
 * Represents complete parsed backup state in memory.
 * Preserves the exact original JSON objects for untouched metadata,
 * `qe_overrides`, and untouched flags.
 */
data class ParsedBackupState(
    val fileName: String,
    val fileType: BackupFileType,
    val rawRootJson: JSONObject = JSONObject(),
    val rawBackupJson: JSONObject = JSONObject(),
    val info: IBackupInfo? = null,
    val manifestVersion: Int? = null,
    val flags: List<AnalyzedUniversalFlag> = emptyList(),
    val envelopeHeaderRawJson: Map<String, String> = emptyMap(),
    val preservedBackupExtraRawJson: Map<String, String> = emptyMap(),
    val duplicateRawKeys: List<String> = emptyList(),
    val unsupportedRawEntries: List<String> = emptyList(),
    val fileChecksumSha256: String = "",
    val byteSize: Long = 0L,
    val hasQeOverrides: Boolean = false,
    val namedKeysCount: Int = 0,
    val codeKeysCount: Int = 0,
    val detectedExportFormat: FlagAnalysisExportFormat =
        if (fileType == BackupFileType.IBACKUP) FlagAnalysisExportFormat.IBACKUP else FlagAnalysisExportFormat.JSON,
    val sourceInstaAirMeta: AnalysisInstaAirExportMeta? = null,
    val sourceHushGramMeta: AnalysisHushGramExportMeta? = null
) {
    val totalUniversalFlags: Int
        get() = flags.size

    val totalSubFlags: Int
        get() = flags.sumOf { it.totalSubFlags }

    val totalEnabledSubFlags: Int
        get() = flags.sumOf { it.enabledSubFlags }

    val totalDisabledSubFlags: Int
        get() = flags.sumOf { it.disabledSubFlags }

    val totalUnknownFlags: Int
        get() = flags.count { it.isUnknown } + flags.sumOf { f -> f.subFlags.count { it.isUnknown } }

    val totalModifiedSubFlags: Int
        get() = flags.sumOf { f -> f.subFlags.count { it.isModified } }

    val enabledPercentage: Float
        get() {
            val boolTotal = totalEnabledSubFlags + totalDisabledSubFlags
            return if (boolTotal == 0) 0f else (totalEnabledSubFlags.toFloat() / boolTotal.toFloat()) * 100f
        }
}

/**
 * Compact summary stats displayed in the Flag Analysis dashboard.
 */
data class AnalysisDashboardStats(
    val totalUniversalFlags: Int,
    val totalSubFlags: Int,
    val enabledSubFlags: Int,
    val disabledSubFlags: Int,
    val unknownCount: Int,
    val modifiedCount: Int,
    val enabledPercentage: Float,
    val allEnabledUniversalCount: Int = 0,
    val allDisabledUniversalCount: Int = 0,
    val mixedUniversalCount: Int = 0,
    val nonBooleanSubFlags: Int = 0,
    val originalByteSize: Long = 0L,
    val estimatedExportBytes: Long = 0L
)

/**
 * Breakdown of flags per category.
 */
data class CategoryAnalysisSummary(
    val category: String,
    val universalCount: Int,
    val subFlagCount: Int,
    val enabledCount: Int,
    val disabledCount: Int,
    val modifiedCount: Int
)

/**
 * Item used in change tracking and compare views.
 */
data class ModifiedFlagItem(
    val universalCode: String,
    val universalName: String,
    val subCode: String,
    val subName: String,
    val category: String,
    val originalState: Boolean,
    val currentState: Boolean
)

/**
 * Item for unmapped flags inspector.
 */
data class UnmappedFlagItem(
    val universalCode: String,
    val rawKey: String,
    val unmappedSubCodes: List<String>,
    val isUniversalUnmapped: Boolean
)
