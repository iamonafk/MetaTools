package com.example.model

import android.os.Build
import java.util.UUID

/**
 * Supported interactive control types inside Developer Options.
 */
enum class DevControlType(val label: String) {
    SWITCH("Toggle"),
    DROPDOWN("Dropdown"),
    SEGMENTED("Segmented"),
    SLIDER("Slider"),
    NUMBER("Number"),
    TEXT("Text"),
    COLOR("Color"),
    ACTION("Action")
}

/**
 * Logging verbosity levels inside Developer Options.
 */
enum class DevLogLevel(val priority: Int, val label: String, val short: String) {
    ERROR(5, "Error", "ERR"),
    WARNING(4, "Warning", "WARN"),
    INFO(3, "Info", "INFO"),
    DEBUG(2, "Debug", "DBG"),
    VERBOSE(1, "Verbose", "VRB")
}

/**
 * High-level groups organizing the 110+ dedicated categories.
 */
enum class DevCategoryGroup(val label: String, val shortLabel: String) {
    CORE("Core & General", "Core"),
    UI_UX("UI & Appearance", "UI"),
    NAVIGATION("Navigation & Tabs", "Tabs"),
    DATA("Data & Formats", "Data"),
    PERFORMANCE("Performance & Engine", "Perf"),
    DIAGNOSTICS("Diagnostics & Logging", "Diag"),
    PLATFORM("Device & Platform", "Device"),
    SECURITY("Security & Privacy", "Security"),
    INSPECTORS("Inspectors & Analyzers", "Inspect"),
    TESTING("Playgrounds & Testing", "Testing"),
    WORKSPACE("Workspace & Governance", "Workspace")
}

/**
 * Top-level internal navigation tabs inside the hidden Developer Options screen.
 */
enum class DevModuleSection(val label: String, val shortLabel: String) {
    SETTINGS("Settings", "Settings"),
    DASHBOARD("Dashboard", "Dash"),
    INSPECTORS("Inspectors", "Inspect"),
    TOOLS("Tools", "Tools"),
    CONFIG("Config", "Config")
}

/**
 * Filter chips available on the Developer Options search/settings screen.
 */
enum class DevSettingFilter(val label: String) {
    ALL("All"),
    MODIFIED("Modified"),
    FAVORITES("Favorites"),
    PINNED("Pinned"),
    RECENT("Recent"),
    EXPERIMENTAL("Experimental"),
    RESTART("Restart Req"),
    UNSUPPORTED("Unsupported")
}

/**
 * Density presets for Developer Options layout.
 */
enum class DevLayoutDensity(val label: String) {
    COMPACT("Compact"),
    STANDARD("Standard"),
    EXPANDED("Expanded")
}

data class DevCategoryDef(
    val id: String,
    val title: String,
    val shortTitle: String,
    val group: DevCategoryGroup,
    val description: String,
    val isExtended: Boolean = false
)

/**
 * Metadata describing a single unique Developer Option.
 * Values are persisted as String tokens and safely coerced per [controlType].
 */
data class DevSettingDef(
    val id: String,
    val categoryId: String,
    val title: String,
    val description: String,
    val controlType: DevControlType,
    val defaultValue: String,
    val aliases: List<String> = emptyList(),
    val options: List<String> = emptyList(),
    val minValue: Float = 0f,
    val maxValue: Float = 100f,
    val step: Float = 1f,
    val unit: String = "",
    val requiresRestart: Boolean = false,
    val isExperimental: Boolean = false,
    val isRisky: Boolean = false,
    val dependsOnId: String? = null,
    val dependsOnValue: String? = null,
    val supportedMinApi: Int = 24,
    val unsupportedReason: String? = null,
    val effectScope: String = "Runtime Config",
    val actionId: String? = null,
    val isExtended: Boolean = false
) {
    val isSupportedOnDevice: Boolean
        get() = unsupportedReason == null && Build.VERSION.SDK_INT >= supportedMinApi

    fun supportedValuesSummary(): String = when (controlType) {
        DevControlType.SWITCH -> "true / false"
        DevControlType.DROPDOWN, DevControlType.SEGMENTED -> options.joinToString(" | ")
        DevControlType.SLIDER, DevControlType.NUMBER -> {
            val u = if (unit.isNotBlank()) " $unit" else ""
            val minStr = if (step >= 1f) minValue.toInt().toString() else "%.2f".format(minValue)
            val maxStr = if (step >= 1f) maxValue.toInt().toString() else "%.2f".format(maxValue)
            "$minStr – $maxStr$u"
        }
        DevControlType.COLOR -> "#AARRGGBB hex"
        DevControlType.TEXT -> "Free text"
        DevControlType.ACTION -> "Executable action"
    }
}

data class DevChangeRecord(
    val id: String = UUID.randomUUID().toString().take(8),
    val timestamp: Long = System.currentTimeMillis(),
    val settingId: String,
    val oldValue: String,
    val newValue: String,
    val source: String = "User"
)

data class DevActivityEvent(
    val id: String = UUID.randomUUID().toString().take(8),
    val timestamp: Long = System.currentTimeMillis(),
    val kind: String, // SETTING, IMPORT, EXPORT, RESET, DIAGNOSTIC, TEST, CONSOLE, PROFILE, SECURITY
    val title: String,
    val detail: String
)

data class DevProfile(
    val id: String = "prof_${UUID.randomUUID().toString().take(8)}",
    val name: String,
    val description: String = "",
    val values: Map<String, String>,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val triggerEvent: String = "Manual"
)

data class DevSnapshot(
    val id: String = "snap_${UUID.randomUUID().toString().take(8)}",
    val label: String,
    val schemaVersion: Int,
    val values: Map<String, String>,
    val createdAt: Long = System.currentTimeMillis(),
    val checksumSha256: String = ""
)

data class DevNote(
    val id: String = "note_${UUID.randomUUID().toString().take(8)}",
    val targetId: String,
    val targetType: String, // SETTING, MODULE, TEST, PROFILE
    val content: String,
    val updatedAt: Long = System.currentTimeMillis()
)

data class DevLogEntry(
    val id: String = UUID.randomUUID().toString().take(8),
    val timestamp: Long = System.currentTimeMillis(),
    val level: DevLogLevel,
    val tag: String,
    val message: String
)

data class DevConsoleEntry(
    val id: String = UUID.randomUUID().toString().take(8),
    val timestamp: Long = System.currentTimeMillis(),
    val input: String,
    val output: String,
    val isError: Boolean = false
)

data class DevTestSuiteResult(
    val id: String = "tst_${UUID.randomUUID().toString().take(8)}",
    val suiteName: String,
    val passed: Int,
    val failed: Int,
    val durationMs: Long,
    val items: List<DevTestCheckItem>,
    val timestamp: Long = System.currentTimeMillis()
)

data class DevTestCheckItem(
    val name: String,
    val passed: Boolean,
    val detail: String,
    val durationMs: Long
)

data class DevDiffEntry(
    val settingId: String,
    val title: String,
    val categoryId: String,
    val status: String, // ADDED, REMOVED, MODIFIED, UNCHANGED
    val leftValue: String,
    val rightValue: String
)

data class DevRecommendation(
    val id: String,
    val settingId: String,
    val title: String,
    val reason: String,
    val suggestedValue: String,
    val severity: String // INFO, PERF, SAFETY
)

data class DevUsageStats(
    val totalOpens: Int = 0,
    val totalSearches: Int = 0,
    val totalChanges: Int = 0,
    val totalDiagnosticsRuns: Int = 0,
    val totalConsoleCommands: Int = 0,
    val totalTestsRun: Int = 0,
    val trackingEnabled: Boolean = true,
    val lastOpenedAt: Long = 0L
)

data class DevDashboardWidgetConfig(
    val id: String,
    val title: String,
    val visible: Boolean = true,
    val order: Int = 0
)

data class DevShortcutBinding(
    val actionId: String,
    val label: String,
    val keyChord: String
)

/**
 * Versioned Developer Options configuration persisted strictly separately from
 * user backup data and mapping files under `filesDir/developer_options/`.
 */
data class DevOptionsConfigFile(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val appVersion: String = APP_VERSION,
    val savedAt: Long = System.currentTimeMillis(),
    val values: Map<String, String> = emptyMap(),
    val favorites: Set<String> = emptySet(),
    val pinned: Set<String> = emptySet(),
    val recentSearches: List<String> = emptyList(),
    val recentlyModified: List<String> = emptyList(),
    val favoriteCommands: Set<String> = emptySet(),
    val pinnedTools: Set<String> = emptySet(),
    val dashboardWidgets: List<DevDashboardWidgetConfig> = defaultDashboardWidgets(),
    val shortcutBindings: List<DevShortcutBinding> = defaultShortcutBindings(),
    val safeModeEnabled: Boolean = false,
    val experimentalModeEnabled: Boolean = false,
    val accessLockEnabled: Boolean = false,
    val accessLockPinHash: String = "",
    val longPressDurationMs: Int = 650,
    val showQuickAccessPin: Boolean = false,
    val layoutDensity: DevLayoutDensity = DevLayoutDensity.STANDARD,
    val checksumSha256: String = ""
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 2
        const val APP_VERSION = "3.42.76"

        fun defaultDashboardWidgets(): List<DevDashboardWidgetConfig> = listOf(
            DevDashboardWidgetConfig("system_summary", "System Summary", true, 0),
            DevDashboardWidgetConfig("memory_storage", "Memory & Storage", true, 1),
            DevDashboardWidgetConfig("display_render", "Display & Rendering", true, 2),
            DevDashboardWidgetConfig("module_health", "Module Health", true, 3),
            DevDashboardWidgetConfig("quick_actions", "Quick Actions", true, 4),
            DevDashboardWidgetConfig("recommendations", "Recommendations", true, 5),
            DevDashboardWidgetConfig("recent_errors", "Recent Errors", true, 6),
            DevDashboardWidgetConfig("workspace", "Personal Workspace", true, 7),
            DevDashboardWidgetConfig("usage_analytics", "Local Usage Analytics", true, 8)
        )

        fun defaultShortcutBindings(): List<DevShortcutBinding> = listOf(
            DevShortcutBinding("open_dev_options", "Open / Close Developer Options", "Ctrl+Shift+D"),
            DevShortcutBinding("focus_search", "Focus Search Bar", "Ctrl+F"),
            DevShortcutBinding("open_palette", "Open Command Palette", "Ctrl+Shift+P"),
            DevShortcutBinding("open_console", "Open Developer Console", "Ctrl+`"),
            DevShortcutBinding("run_diagnostics", "Run Quick Diagnostics", "Ctrl+Shift+R"),
            DevShortcutBinding("undo_change", "Undo Last Setting Change", "Ctrl+Z"),
            DevShortcutBinding("redo_change", "Redo Setting Change", "Ctrl+Shift+Z")
        )
    }
}

/**
 * Search query result including exact match scoring and execution timing for Search Analyzer.
 */
data class DevSearchResult(
    val query: String,
    val items: List<DevSettingDef>,
    val totalMatches: Int,
    val executionTimeMicros: Long,
    val suggestions: List<String> = emptyList(),
    val matchingCategoryIds: Set<String> = emptySet()
)

data class DevMigrationPreview(
    val sourceSchemaVersion: Int,
    val targetSchemaVersion: Int,
    val compatibleKeys: Int,
    val migratedKeys: List<Pair<String, String>>,
    val deprecatedKeys: List<String>,
    val unknownKeys: List<String>,
    val canMigrateSafely: Boolean
)
