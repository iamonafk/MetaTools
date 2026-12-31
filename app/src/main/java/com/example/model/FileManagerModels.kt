package com.example.model

import java.util.UUID

enum class FmTab(val label: String) {
    DASHBOARD("Home"),
    BROWSER("Files"),
    SEARCH("Search"),
    ARCHIVES("Archives"),
    ANALYZER("Storage"),
    TASKS("Tasks"),
    SETTINGS("More")
}

enum class FmCategory(val label: String, val shortLabel: String) {
    ALL("All Files", "All"),
    RECENT("Recent Files", "Recent"),
    DOWNLOADS("Downloads", "Downloads"),
    DOCUMENTS("Documents", "Docs"),
    IMAGES("Images", "Images"),
    VIDEOS("Videos", "Videos"),
    AUDIO("Audio", "Audio"),
    ARCHIVES("Archives", "Archives"),
    APK("APK Files", "APKs"),
    BACKUPS("Backup Files", "Backups"),
    JSON("JSON Files", "JSON"),
    XML("XML Files", "XML"),
    TEXT("Text Files", "Text"),
    PDF("PDF Files", "PDF"),
    OFFICE("Office Documents", "Office"),
    CODE("Code & Scripts", "Code"),
    OTHER("Other Files", "Other")
}

enum class FmViewMode(val label: String) {
    LIST("List"),
    GRID("Grid"),
    COMPACT("Compact"),
    DETAILED("Detailed"),
    THUMBNAIL("Thumbs")
}

enum class FmSortField(val label: String) {
    NAME("Name"),
    TYPE("Type"),
    EXTENSION("Extension"),
    SIZE("Size"),
    MODIFIED("Modified"),
    CREATED("Created"),
    CUSTOM("Custom")
}

enum class FmSortDirection(val label: String) {
    ASC("Ascending"),
    DESC("Descending")
}

enum class FmConflictPolicy(val label: String) {
    ASK("Ask every time"),
    SKIP("Skip existing"),
    AUTO_RENAME("Auto-rename copy"),
    REPLACE("Replace existing")
}

enum class FmTaskStatus(val label: String) {
    PENDING("Pending"),
    RUNNING("Running"),
    PAUSED("Paused"),
    COMPLETED("Completed"),
    FAILED("Failed"),
    CANCELLED("Cancelled")
}

enum class FmCapabilityStatus(val label: String) {
    ACTIVE("Available"),
    SAF_GATED("Needs Folder Access"),
    SYSTEM_INTENT("Android Consent"),
    FORMAT_NOTE("External App")
}

enum class FmCrossToolAction(val label: String) {
    PDF_READER("Open in PDF Reader"),
    PDF_EDITOR("Edit PDF"),
    PDF_COMPRESS("Compress PDF"),
    PDF_MERGE("Merge PDF"),
    PDF_SPLIT("Split PDF"),
    PDF_EXTRACT_TEXT("Extract Text"),
    PDF_METADATA("PDF Metadata"),
    PDF_OCR("OCR Scan PDF"),
    PDF_COMPARE("Compare PDF"),
    WORD_TO_PDF("Word to PDF"),
    IMAGE_TO_PDF("Image to PDF"),
    MARKDOWN_EDITOR("Markdown Editor"),
    TXT_MANAGER("TXT Manager"),
    DOC_CONVERTER("Format Converter"),
    JSON_VIEWER("Open in JSON Viewer"),
    JSON_FORMATTER("Format JSON"),
    JSON_VALIDATOR("Validate JSON"),
    JSON_TREE("JSON Tree Viewer"),
    JSON_COMPARE("Compare JSON"),
    XML_VIEWER("XML Viewer"),
    XML_TO_JSON("XML to JSON"),
    BACKUP_MAKER("Backup Maker"),
    BACKUP_MERGE("Backup Merge Tool"),
    BACKUP_CHANGELOGS("Backup Changelogs"),
    FLAG_ANALYSIS("Flag Analysis"),
    MAPPING_COMPARATOR("Mapping Comparator"),
    IBACKUP_CONVERTER("iBackup Converter")
}

data class FmItem(
    val id: String,
    val name: String,
    val pathOrUri: String,
    val parentPathOrUri: String = "",
    val isSafUri: Boolean = false,
    val isDirectory: Boolean = false,
    val sizeBytes: Long = 0L,
    val lastModifiedMs: Long = 0L,
    val createdMs: Long = 0L,
    val mimeType: String = "application/octet-stream",
    val extension: String = "",
    val category: FmCategory = FmCategory.OTHER,
    val isHidden: Boolean = false,
    val isWritable: Boolean = true,
    val childCount: Int? = null,
    val detectedFormatLabel: String = "",
    val signatureMismatch: Boolean = false,
    val isSuspicious: Boolean = false,
    val warningReason: String? = null,
    val isBackupFormat: Boolean = false,
    val backupFormatLabel: String? = null,
    val hasQeOverridesKey: Boolean = false,
    val mediaDurationMs: Long? = null,
    val imageWidth: Int? = null,
    val imageHeight: Int? = null
)

data class FmStorageVolume(
    val id: String,
    val label: String,
    val rootPath: String,
    val isRemovable: Boolean,
    val isSafTree: Boolean,
    val totalBytes: Long,
    val availableBytes: Long,
    val usedBytes: Long,
    val accessible: Boolean,
    val note: String = ""
) {
    val usedFraction: Float
        get() = if (totalBytes <= 0L) 0f else (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
}

data class FmCategoryBreakdown(
    val category: FmCategory,
    val fileCount: Int,
    val totalBytes: Long
)

data class FmBreadcrumb(
    val label: String,
    val pathOrUri: String,
    val isSafUri: Boolean
)

data class FmSearchQuery(
    val queryText: String = "",
    val extensionFilter: String = "",
    val categoryFilter: FmCategory = FmCategory.ALL,
    val minSizeBytes: Long = 0L,
    val maxSizeBytes: Long = 0L,
    val modifiedAfterMs: Long = 0L,
    val modifiedBeforeMs: Long = 0L,
    val includeContent: Boolean = false,
    val currentFolderOnly: Boolean = false,
    val discoveryMode: String = "NONE" // NONE, DUPLICATES, EMPTY_FOLDERS, LARGE_FILES, OLD_FILES, NO_EXT, RECENT
)

data class FmSavedSearch(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val query: FmSearchQuery,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class FmFolderMeta(
    val pathOrUri: String,
    val customColorHex: String? = null,
    val description: String = "",
    val note: String = "",
    val isPinned: Boolean = false,
    val isFavorite: Boolean = false,
    val versionLabel: String = ""
)

data class FmTaskRecord(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val operationType: String,
    val status: FmTaskStatus,
    val totalItems: Int = 1,
    val completedItems: Int = 0,
    val failedItems: Int = 0,
    val detail: String = "",
    val errorMessage: String? = null,
    val startedAtMs: Long = System.currentTimeMillis(),
    val finishedAtMs: Long? = null
) {
    val progressFraction: Float
        get() = if (totalItems <= 0) 0f else (completedItems.toFloat() / totalItems.toFloat()).coerceIn(0f, 1f)
}

data class FmUndoAction(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val type: String, // RENAME, CREATE_FOLDER, TRASH_MOVE, COPY_CREATED, BATCH_RENAME
    val sourcePath: String,
    val targetPath: String,
    val extraPairs: List<Pair<String, String>> = emptyList(),
    val timestampMs: Long = System.currentTimeMillis()
)

data class FmTrashEntry(
    val trashPath: String,
    val originalPath: String,
    val name: String,
    val isDirectory: Boolean = false,
    val sizeBytes: Long = 0L,
    val deletedAtMs: Long = System.currentTimeMillis()
)

data class FmArchiveEntry(
    val name: String,
    val isDirectory: Boolean,
    val compressedBytes: Long,
    val uncompressedBytes: Long,
    val lastModifiedMs: Long,
    val crc: Long,
    val isUnsafePath: Boolean = false
)

data class FmApkInfo(
    val fileName: String,
    val fileSizeBytes: Long,
    val packageName: String?,
    val appLabel: String?,
    val versionName: String?,
    val versionCode: Long?,
    val minSdk: Int?,
    val targetSdk: Int?,
    val permissionCount: Int,
    val signatureDigest: String?,
    val notes: String
)

data class FmFileInspection(
    val item: FmItem,
    val sha256: String = "",
    val sha1: String = "",
    val md5: String = "",
    val crc32: String = "",
    val hexHeader: String = "",
    val encodingLabel: String? = null,
    val lineCount: Int? = null,
    val wordCount: Int? = null,
    val charCount: Int? = null,
    val textPreview: String? = null,
    val pdfPageCount: Int? = null,
    val mediaTitle: String? = null,
    val mediaArtist: String? = null,
    val mediaAlbum: String? = null,
    val mediaBitrate: String? = null,
    val mediaResolution: String? = null,
    val permissionsText: String = "",
    val apkInfo: FmApkInfo? = null,
    val detectedSignature: String = "Unknown"
)

data class FmBatchRenameRule(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "Custom Rename",
    val prefix: String = "",
    val suffix: String = "",
    val findText: String = "",
    val replaceText: String = "",
    val addNumbering: Boolean = false,
    val startNumber: Int = 1,
    val padDigits: Int = 2,
    val appendDate: Boolean = false,
    val caseMode: String = "KEEP", // KEEP, LOWER, UPPER, TITLE
    val preserveExtension: Boolean = true
)

data class FmOrgRule(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val matchExtension: String = "",
    val matchNameContains: String = "",
    val matchCategory: FmCategory = FmCategory.ALL,
    val targetSubfolderName: String
)

data class FmDuplicateGroup(
    val sha256: String,
    val sizeBytes: Long,
    val files: List<FmItem>
) {
    val reclaimableBytes: Long get() = sizeBytes * (files.size - 1).coerceAtLeast(0)
}

data class FmStorageAnalysis(
    val scannedAtMs: Long = System.currentTimeMillis(),
    val totalScannedFiles: Int = 0,
    val totalScannedFolders: Int = 0,
    val totalScannedBytes: Long = 0L,
    val breakdown: List<FmCategoryBreakdown> = emptyList(),
    val largeFiles: List<FmItem> = emptyList(),
    val duplicateGroups: List<FmDuplicateGroup> = emptyList(),
    val emptyFolders: List<FmItem> = emptyList(),
    val oldFiles: List<FmItem> = emptyList(),
    val filesWithoutExtension: List<FmItem> = emptyList(),
    val suspiciousFiles: List<FmItem> = emptyList()
)

data class FmPrefs(
    val viewMode: FmViewMode = FmViewMode.LIST,
    val gridColumns: Int = 3,
    val compactDensity: Boolean = false,
    val thumbnailSizeDp: Int = 56,
    val sortField: FmSortField = FmSortField.NAME,
    val sortDirection: FmSortDirection = FmSortDirection.ASC,
    val foldersFirst: Boolean = true,
    val showHiddenFiles: Boolean = false,
    val showFileExtensions: Boolean = true,
    val defaultStartMode: String = "DASHBOARD",
    val recentLimit: Int = 40,
    val conflictPolicy: FmConflictPolicy = FmConflictPolicy.ASK,
    val indexContentLocally: Boolean = false,
    val excludedIndexPaths: Set<String> = emptySet(),
    val lockEnabled: Boolean = false,
    val lockPinSalt: String = "",
    val lockPinHash: String = "",
    val safTreeUris: List<String> = emptyList(),
    val pinnedPaths: List<String> = emptyList(),
    val favoritePaths: List<String> = emptyList(),
    val recentFilePaths: List<String> = emptyList(),
    val recentLocations: List<String> = emptyList(),
    val searchHistory: List<String> = emptyList()
)

data class FmCapabilityItem(
    val id: String,
    val domain: String,
    val title: String,
    val description: String,
    val status: FmCapabilityStatus
)

data class FmDomainSummary(
    val domain: String,
    val count: Int,
    val activeCount: Int
)
