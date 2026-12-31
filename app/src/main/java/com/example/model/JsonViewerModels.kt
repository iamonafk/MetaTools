package com.example.model

enum class JsonNodeType(val label: String) {
    OBJECT("Object"),
    ARRAY("Array"),
    STRING("String"),
    NUMBER("Number"),
    BOOLEAN("Boolean"),
    NULL("Null")
}

enum class JsonViewMode(val label: String) {
    TREE("Tree"),
    RAW("Raw / Edit"),
    STATS("Stats")
}

enum class JsonSearchScope(val label: String) {
    BOTH("Keys & Values"),
    KEYS("Keys Only"),
    VALUES("Values Only")
}

data class JsonDiagnostic(
    val severity: String, // ERROR, WARNING, INFO
    val line: Int,
    val column: Int,
    val message: String,
    val path: String = "$"
)

data class JsonTreeNode(
    val id: String,
    val key: String?,
    val path: String,
    val depth: Int,
    val type: JsonNodeType,
    val primitiveValue: String? = null,
    val childCount: Int = 0,
    val children: List<JsonTreeNode> = emptyList()
) {
    val isContainer: Boolean get() = type == JsonNodeType.OBJECT || type == JsonNodeType.ARRAY
}

data class JsonFlatRow(
    val node: JsonTreeNode,
    val isExpanded: Boolean,
    val isMatch: Boolean,
    val isActiveMatch: Boolean
)

data class JsonStats(
    val totalBytes: Int = 0,
    val lineCount: Int = 0,
    val totalNodes: Int = 0,
    val objectCount: Int = 0,
    val arrayCount: Int = 0,
    val stringCount: Int = 0,
    val numberCount: Int = 0,
    val booleanCount: Int = 0,
    val nullCount: Int = 0,
    val maxDepth: Int = 0,
    val duplicateKeyCount: Int = 0,
    val topLevelKeys: Int = 0,
    val isMetaConfigBackup: Boolean = false,
    val hasQeOverrides: Boolean = false
)

data class JsonSearchFilter(
    val query: String = "",
    val scope: JsonSearchScope = JsonSearchScope.BOTH,
    val exactMatch: Boolean = false,
    val caseSensitive: Boolean = false,
    val useRegex: Boolean = false,
    val typeFilter: JsonNodeType? = null,
    val maxDepthFilter: Int? = null,
    val numberOnly: Boolean = false,
    val booleanOnly: Boolean = false
)

data class JsonSearchMatch(
    val nodeId: String,
    val path: String,
    val key: String?,
    val valuePreview: String,
    val type: JsonNodeType
)

data class JsonDocumentTab(
    val id: String,
    val title: String,
    val sourcePathOrUri: String? = null,
    val rawText: String,
    val savedText: String,
    val isReadOnly: Boolean = false,
    val lastOpenedMs: Long = System.currentTimeMillis()
) {
    val isDirty: Boolean get() = rawText != savedText
}

data class JsonFormatProfile(
    val id: String,
    val name: String,
    val indentSpaces: Int, // 0 = minify, -1 = tab, 2, 4
    val sortKeys: Boolean
)

data class JsonViewerPrefs(
    val fontSizeSp: Int = 12,
    val wordWrap: Boolean = true,
    val showLineNumbers: Boolean = true,
    val showIndentGuides: Boolean = true,
    val indentSpaces: Int = 2,
    val recentFiles: List<String> = emptyList(),
    val favoritePaths: List<String> = emptyList(),
    val searchHistory: List<String> = emptyList(),
    val savedPatterns: List<String> = emptyList(),
    val formatProfiles: List<JsonFormatProfile> = listOf(
        JsonFormatProfile("p2", "Pretty (2 spaces)", 2, false),
        JsonFormatProfile("p4", "Readable (4 spaces)", 4, false),
        JsonFormatProfile("pt", "Tab Indented", -1, false),
        JsonFormatProfile("ps", "Sorted Keys (2 spaces)", 2, true),
        JsonFormatProfile("pm", "Compact Minify", 0, false)
    )
)

data class JsonViewerCapability(
    val id: String,
    val domain: String,
    val title: String,
    val description: String
)

data class JsonParseResult(
    val root: JsonTreeNode?,
    val diagnostics: List<JsonDiagnostic>,
    val stats: JsonStats,
    val parseTimeMs: Long,
    val isValid: Boolean
)
