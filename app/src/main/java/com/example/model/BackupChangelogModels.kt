package com.example.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Core data models for MetaTools — Backup Changelogs builder.
 * This tool strictly builds release changelogs and never modifies backup files.
 */
object BackupChangelogDefaults {
    const val FIXED_CHANNEL = "@instaconfigs"
    const val BUNDLED_ASSET_NAME = "Askxtylishh-changelogs.json"
    const val DATABASE_SCHEMA_VERSION = 1

    val PREDEFINED_BACKUP_NAMES = listOf(
        "Askxtylishh_v1",
        "Affan_backup_v1",
        "GG_backup_v1",
        "Raja_backup_v1",
        "Spidy_backup_v1",
        "Deep_backup_v1",
        "Abhii_backup_v1"
    )

    val PREDEFINED_VERSIONS = listOf(
        "v1", "v1.1", "v1.2", "v1.5",
        "v2", "v2.1", "v3",
        "v4", "v4.1", "v4.1.0",
        "v1.1F", "v1.2F", "v2F", "v3F", "v4F", "v5F"
    )

    val PREDEFINED_AUTHORS = listOf(
        "@askxtylishh",
        "@iabhii28",
        "@vmus46",
        "@DEEPAK_MORYA",
        "@its_affayyy",
        "@spidxy123",
        "@Ixxztaken"
    )

    val PREDEFINED_COMPATIBILITIES = listOf(
        "Instagram Base V461+",
        "Instagram Base V460+",
        "Instagram Base V459+",
        "Instagram Base V458+",
        "Instagram Base V457+",
        "Instagram Base V456+",
        "Instagram Base V455+",
        "Instagram Base V454+",
        "Instagram Base V453+",
        "Instagram Base V452+",
        "Instagram Base V450+"
    )

    val DATE_FORMATS = listOf(
        "dd.MM.yyyy",
        "dd/MM/yyyy",
        "yyyy-MM-dd",
        "MMM d, yyyy"
    )

    val EXTRA_METACONFIG_CATEGORIES = listOf(
        "Ads", "Analytics", "Avatars", "Basel", "Bloks", "Branded Content",
        "Business", "Business Growth", "Camera", "Clips", "Company Account Access",
        "Content Appreciation", "Creation", "Creators", "Creator AI",
        "Cross Meta Experiences", "Direct", "Direct Messages", "Explore", "Feed",
        "Friend Map", "GenAI", "Instagram Lite", "Instants", "Infrastructure",
        "Japan", "MetaConfig", "Messaging", "Music", "Notes", "Notifications",
        "P92", "Profile", "Reels", "Search", "Security", "Settings", "Stories",
        "Threads", "Video", "Media Quality", "Uploads", "Editing", "Effects",
        "Performance", "Optimization", "Bug Fixes", "Other"
    )

    fun currentDateFormatted(pattern: String = "dd.MM.yyyy"): String {
        val safePattern = pattern.takeIf { it in DATE_FORMATS } ?: "dd.MM.yyyy"
        return SimpleDateFormat(safePattern, Locale.US).format(Date())
    }
}

data class ChangelogSuggestion(
    val id: String,
    val category: String,
    val title: String,
    val description: String = "",
    val isCustom: Boolean = false,
    val isDuplicateInSource: Boolean = false,
    val createdAtMs: Long = 0L
)

data class ChangelogCategoryGroup(
    val name: String,
    val suggestions: List<ChangelogSuggestion>,
    val isCustom: Boolean = false,
    val isBundled: Boolean = true
)

data class ParsedChangelogDatabase(
    val schemaVersion: Int,
    val sourceName: String,
    val title: String,
    val formatDetected: String, // "JSON" or "PLAIN_TEXT"
    val categories: List<ChangelogCategoryGroup>,
    val duplicateCount: Int,
    val skippedMalformedLines: Int,
    val totalSuggestions: Int,
    val loadedAtMs: Long = System.currentTimeMillis()
)

data class SelectedChangelogEntry(
    val id: String = UUID.randomUUID().toString(),
    val sourceSuggestionId: String? = null,
    val category: String,
    val title: String,
    val description: String = "",
    val bracketNumber: Int = 1,
    val order: Int = 0,
    val isCustom: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class BackupChangelogProject(
    val id: String = UUID.randomUUID().toString(),
    val projectName: String = "Untitled Changelog",
    val backupFile: String = "",
    val backupVersion: String = "",
    val author: String = "",
    val authors: List<String> = emptyList(),
    val channel: String = BackupChangelogDefaults.FIXED_CHANNEL,
    val compatibility: String = "",
    val releaseDate: String = BackupChangelogDefaults.currentDateFormatted(),
    val dateFormat: String = "dd.MM.yyyy",
    val hasCustomDate: Boolean = false,
    val entries: List<SelectedChangelogEntry> = emptyList(),
    val categoryOrder: List<String> = emptyList(),
    val hiddenCategories: Set<String> = emptySet(),
    val note: String = "",
    val includeHeader: Boolean = true,
    val includeNote: Boolean = true,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
    val isFavorite: Boolean = false,
    val isArchived: Boolean = false
) {
    /**
     * Resolves display Backup File name without double-appending an already-present version suffix.
     */
    fun resolvedBackupFile(): String {
        val base = backupFile.trim()
        val ver = backupVersion.trim()
        if (base.isEmpty()) return ver
        if (ver.isEmpty()) return base
        val verLower = ver.lowercase(Locale.ROOT)
        val baseLower = base.lowercase(Locale.ROOT)
        if (baseLower.endsWith("_$verLower") || baseLower.endsWith("-$verLower") || baseLower.endsWith(" $verLower") || baseLower == verLower) {
            return base
        }
        val alreadyVersioned = Regex("""[_\-\s]v\d+(\.\d+)*[a-zA-Z]*$""", RegexOption.IGNORE_CASE).containsMatchIn(base)
        return if (alreadyVersioned) {
            base
        } else {
            "${base}_$ver"
        }
    }

    fun resolvedAuthor(): String {
        val cleaned = if (authors.isNotEmpty()) {
            authors.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        } else {
            author.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        }
        return cleaned.joinToString(", ")
    }
}

data class BackupChangelogTemplate(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val description: String,
    val isBuiltIn: Boolean = false,
    val backupFileHint: String = "",
    val compatibilityHint: String = "Instagram Base V461+",
    val defaultCategories: List<String> = emptyList(),
    val defaultNote: String = "",
    val sampleEntries: List<SelectedChangelogEntry> = emptyList(),
    val createdAtMs: Long = System.currentTimeMillis()
)

data class SavedNoteEntry(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val body: String,
    val isTemplate: Boolean = false,
    val isFavorite: Boolean = false,
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class ChangelogExportRecord(
    val id: String = UUID.randomUUID().toString(),
    val projectId: String,
    val projectName: String,
    val fileName: String,
    val format: String, // TXT, PDF, JSON, MD, HTML, SHARE, COPY
    val entryCount: Int,
    val categoryCount: Int,
    val exportedAtMs: Long = System.currentTimeMillis()
)

enum class ChangelogSearchScope(val label: String) {
    ALL("All"),
    TITLE("Title"),
    DESCRIPTION("Description"),
    CATEGORY("Category")
}

enum class ChangelogFilterStatus(val label: String) {
    ALL("All"),
    ADDED("Added"),
    UNADDED("Unadded"),
    FAVORITES("Favorites"),
    CUSTOM("Custom")
}

enum class BackupChangelogSortMode(val label: String) {
    SOURCE_ORDER("Default"),
    A_TO_Z("A–Z"),
    Z_TO_A("Z–A"),
    POPULARITY("Most Used"),
    RECENT("Recently Added"),
    CATEGORY("Category"),
    TITLE_LENGTH("Title Length")
}

data class ChangelogSearchFilter(
    val query: String = "",
    val scope: ChangelogSearchScope = ChangelogSearchScope.ALL,
    val status: ChangelogFilterStatus = ChangelogFilterStatus.ALL,
    val sortMode: BackupChangelogSortMode = BackupChangelogSortMode.SOURCE_ORDER,
    val exactPhrase: Boolean = false,
    val compactView: Boolean = false
)

enum class ChangelogIssueSeverity { ERROR, WARNING, INFO }

data class ChangelogValidationIssue(
    val severity: ChangelogIssueSeverity,
    val title: String,
    val message: String,
    val entryId: String? = null
)

data class ChangelogExportOptions(
    val fileName: String = "changelog",
    val includeHeader: Boolean = true,
    val includeNote: Boolean = true,
    val selectedCategories: Set<String> = emptySet(), // empty means all visible
    val selectedEntryIds: Set<String> = emptySet(), // empty means all matching
    val customSeparator: String = "—>",
    val compactFormat: Boolean = false
)

data class BackupChangelogPresets(
    val customBackupNames: List<String> = emptyList(),
    val favoriteBackupNames: Set<String> = emptySet(),
    val recentBackupNames: List<String> = emptyList(),
    val customVersions: List<String> = emptyList(),
    val customAuthors: List<String> = emptyList(),
    val favoriteAuthors: Set<String> = emptySet(),
    val recentAuthors: List<String> = emptyList(),
    val customCompatibilities: List<String> = emptyList(),
    val recentCompatibilities: List<String> = emptyList(),
    val recentCategories: List<String> = emptyList(),
    val defaultDateFormat: String = "dd.MM.yyyy",
    val defaultAuthor: String = "",
    val defaultCompatibility: String = "",
    val autoSaveEnabled: Boolean = true
)

data class BackupChangelogUsageStats(
    val suggestionUseCounts: Map<String, Int> = emptyMap(),
    val totalExports: Int = 0,
    val totalCopies: Int = 0,
    val lastOpenedProjectId: String? = null,
    val databaseVersion: Int = BackupChangelogDefaults.DATABASE_SCHEMA_VERSION,
    val actionHistory: List<String> = emptyList()
)

data class BackupChangelogSnapshot(
    val project: BackupChangelogProject,
    val label: String
)

enum class BackupChangelogTab(val label: String) {
    BUILDER("Builder"),
    SUGGESTIONS("Suggestions"),
    PREVIEW("Preview"),
    PROJECTS("Projects")
}
