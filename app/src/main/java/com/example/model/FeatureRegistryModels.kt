package com.example.model

/**
 * All 18 primary modules for the MetaTools 5,000-Feature expansion inventory.
 * The sum of [targetCount] across all entries is strictly 5,000.
 */
enum class FeatureModuleId(
    val id: String,
    val title: String,
    val shortTitle: String,
    val targetCount: Int,
    val primaryOwner: String
) {
    FLAGS_EXPLORER(
        id = "flags_explorer",
        title = "Flags Tab & Universal Flag Explorer",
        shortTitle = "Flags",
        targetCount = 500,
        primaryOwner = "FlagsScreen / FlagsStudioEngine"
    ),
    MAPPING_COMPARATOR(
        id = "mapping_comparator",
        title = "Mapping Comparator & Mapping Analyzer",
        shortTitle = "Comparator",
        targetCount = 350,
        primaryOwner = "MappingCompareEngine / MappingChangelogEngine"
    ),
    MAPPING_SOURCE_MERGE(
        id = "mapping_source_merge",
        title = "Mapping Source & Mapping Merge",
        shortTitle = "Mapping Merge",
        targetCount = 250,
        primaryOwner = "MappingMergeEngine / MappingIndexService"
    ),
    FLAG_ANALYSIS(
        id = "flag_analysis",
        title = "Flag Analysis",
        shortTitle = "Flag Analysis",
        targetCount = 300,
        primaryOwner = "FlagAnalysisEngine / FlagAnalysisAdvancedEngine"
    ),
    FLAG_INFO_PARSER(
        id = "flag_info_parser",
        title = "Flag Information & Flag Parser",
        shortTitle = "Flag Parser",
        targetCount = 200,
        primaryOwner = "FlagInformationParser / FlagInfoAdvancedEngine"
    ),
    FLAG_TRANSFER(
        id = "flag_transfer",
        title = "Flag Transfer Manager",
        shortTitle = "Transfer",
        targetCount = 300,
        primaryOwner = "FlagTransferEngine / FlagTransferViewModel"
    ),
    BACKUP_MAKER(
        id = "backup_maker",
        title = "Backup File Maker",
        shortTitle = "Backup Maker",
        targetCount = 350,
        primaryOwner = "BackupFileMakerEngine / BackupFileMakerViewModel"
    ),
    BACKUP_MERGE(
        id = "backup_merge",
        title = "Backup Merge Tool",
        shortTitle = "Backup Merge",
        targetCount = 300,
        primaryOwner = "BackupMergeEngine / BackupMergeViewModel"
    ),
    IBACKUP_CONVERTER(
        id = "ibackup_converter",
        title = "iBackup ↔ JSON Converter",
        shortTitle = "Converter",
        targetCount = 200,
        primaryOwner = "IBackupConverterEngine / IBackupAdvancedEngine"
    ),
    IMPORT_BACKUP(
        id = "import_backup",
        title = "Import Backup Settings",
        shortTitle = "Import Backup",
        targetCount = 250,
        primaryOwner = "FlagsStudioEngine / BackupProvenance"
    ),
    JSON_XML_DEV(
        id = "json_xml_dev",
        title = "JSON & XML Developer Utilities",
        shortTitle = "JSON/XML",
        targetCount = 350,
        primaryOwner = "JsonXmlDevToolsEngine / StreamingJsonIo"
    ),
    IG_RESEARCH(
        id = "ig_research",
        title = "Instagram Version & Feature Research",
        shortTitle = "Research",
        targetCount = 250,
        primaryOwner = "ResearchAndProductivityEngine / AdvancedToolsStore"
    ),
    FILE_MANAGEMENT(
        id = "file_management",
        title = "File Management & Backup Organizer",
        shortTitle = "Files",
        targetCount = 250,
        primaryOwner = "GlobalFileManagerEngine / AdvancedToolsStore"
    ),
    ANDROID_DEV_UTILS(
        id = "android_dev_utils",
        title = "Advanced Android Developer Utilities",
        shortTitle = "Android Utils",
        targetCount = 350,
        primaryOwner = "AndroidSystemToolsEngine / DisplayRefreshController"
    ),
    DIRECT_USERS(
        id = "direct_users",
        title = "Direct & MetaTools Users",
        shortTitle = "Direct",
        targetCount = 200,
        primaryOwner = "DirectRepository / DirectPreferencesRegistry"
    ),
    THEMES_SETTINGS(
        id = "themes_settings",
        title = "Themes, Personalization & Settings",
        shortTitle = "Themes",
        targetCount = 200,
        primaryOwner = "ThemeEngineController / ThemeFeatureRegistry"
    ),
    DEV_OPTIONS_DIAG(
        id = "dev_options_diag",
        title = "Developer Options & Diagnostics",
        shortTitle = "Dev Options",
        targetCount = 250,
        primaryOwner = "DevOptionsRegistry / PerformanceDiagnosticsManager"
    ),
    PRODUCTIVITY_UTILS(
        id = "productivity_utils",
        title = "Productivity & General Utilities",
        shortTitle = "Productivity",
        targetCount = 200,
        primaryOwner = "ResearchAndProductivityEngine / QrCodeEncoder"
    );

    companion object {
        /**
         * Exact sum of the 18 module allocations requested in the master specification (5,050),
         * which exceeds the headline 5,000 figure by 50. Kept exact so per-module totals match.
         */
        const val TOTAL_TARGET_FEATURES = 5050
        const val HEADLINE_TARGET_FEATURES = 5000

        fun fromId(id: String): FeatureModuleId? = entries.find { it.id == id }
    }
}

enum class FeatureStatus(val label: String) {
    TESTED("Tested"),
    IMPLEMENTED("Implemented"),
    IN_DEVELOPMENT("In Development"),
    PLANNED("Planned"),
    UNSUPPORTED("Unsupported"),
    DEPRECATED("Deprecated")
}

data class FeatureRecord(
    val id: String,
    val name: String,
    val module: FeatureModuleId,
    val category: String,
    val description: String,
    val status: FeatureStatus,
    val requiredPermissions: String = "None",
    val dependencies: String = "Local only",
    val compatibility: String = "Android 8.0+ • Offline",
    val errorHandling: String = "Validates input and reports actionable errors without crashing",
    val testCoverage: String = "Pending",
    val phase: Int = 1
)

data class ModuleAuditSummary(
    val module: FeatureModuleId,
    val targetCount: Int,
    val registeredCount: Int,
    val testedCount: Int,
    val implementedCount: Int,
    val inDevelopmentCount: Int,
    val plannedCount: Int,
    val unsupportedCount: Int,
    val deprecatedCount: Int,
    val missingImplementationCount: Int,
    val missingTestsCount: Int
) {
    val verifiedOrImplementedCount: Int
        get() = testedCount + implementedCount

    val remainingToTarget: Int
        get() = (targetCount - registeredCount).coerceAtLeast(0)
}

data class LinkedSubCatalogStats(
    val devOptionsSettings: Int,
    val directLocalControls: Int,
    val themeFeatures: Int,
    val advancedToolsCount: Int
)

data class FeatureRegistryStats(
    val totalTarget: Int,
    val totalUniqueRegistered: Int,
    val duplicateIdsCount: Int,
    val duplicateIds: List<String>,
    val testedCount: Int,
    val implementedCount: Int,
    val inDevelopmentCount: Int,
    val plannedCount: Int,
    val unsupportedCount: Int,
    val deprecatedCount: Int,
    val missingImplementationCount: Int,
    val missingTestsCount: Int,
    val moduleSummaries: List<ModuleAuditSummary>,
    val linkedSubCatalogs: LinkedSubCatalogStats
) {
    val remainingToTarget: Int
        get() = (totalTarget - totalUniqueRegistered).coerceAtLeast(0)
}

data class FeatureRegistryPrefs(
    val favoriteIds: Set<String> = emptySet(),
    val pinnedIds: Set<String> = emptySet(),
    val recentTimestamps: Map<String, Long> = emptyMap()
)

enum class FeatureRegistryQuickFilter(val label: String) {
    ALL("All"),
    FAVORITES("Favorites"),
    PINNED("Pinned"),
    RECENT("Recent")
}
