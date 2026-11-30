package com.example.model

import java.util.UUID

enum class ParameterValueType(val label: String) {
    BOOLEAN("Boolean"),
    INTEGER("Integer"),
    FLOAT("Float"),
    STRING("String"),
    EMPTY("Empty")
}

enum class FlagInfoFormatPreset(val label: String) {
    STANDARD("Standard Clean"),
    COMPACT("Compact One-Block"),
    DISCORD_MARKDOWN("Discord / Markdown"),
    KEY_VALUE_FLAT("Flat Key=Value")
}

enum class RecognizedFlagTemplateKind(val label: String) {
    INSTAGRAM_STANDARD("Instagram Standard"),
    THREADS_BARCELONA("Threads / Barcelona"),
    QE_EXPERIMENT("QE / MobileConfig Block"),
    MARKDOWN_SHARED("Markdown / Discord Shared"),
    COMPACT_KV("Compact Key-Value")
}

data class CustomFlagField(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val value: String,
    val isUnknownPreserved: Boolean = false
)

data class FlagInfoTemplate(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val fieldOrder: List<String> = listOf("Application", "Universe", "Stable Id", "Parameters", "Use", "Version", "Custom"),
    val divider: String = "---",
    val boldHeaders: Boolean = false,
    val includeEmptyFields: Boolean = false
)

data class EnhancedParsedFlagData(
    val itemId: String,
    val detectedTemplate: RecognizedFlagTemplateKind,
    val detectedFieldOrder: List<String>,
    val duplicateFieldsInBlock: List<String>,
    val duplicateParameterNames: List<String>,
    val normalizedVersion: String,
    val unknownPreservedFields: List<CustomFlagField>,
    val customFields: List<CustomFlagField>,
    val parameterTypes: Map<String, ParameterValueType> // param.id -> type
)

data class FlagInfoFieldDiff(
    val fieldName: String,
    val valueA: String,
    val valueB: String,
    val isDifferent: Boolean
)

data class FlagInfoSideBySideComparison(
    val flagATitle: String,
    val flagBTitle: String,
    val fieldDiffs: List<FlagInfoFieldDiff>,
    val parameterDiffs: List<FlagInfoFieldDiff>
)

data class FlagInfoTextSearchHit(
    val lineNumber: Int,
    val lineText: String
)
