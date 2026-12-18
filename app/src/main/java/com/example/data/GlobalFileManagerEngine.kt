package com.example.data

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.model.ChangelogDiffLine
import com.example.model.ChangelogCompareResult
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ManagedFileCategory(val label: String) {
    ALL("All"),
    MAPPING("Mappings"),
    BACKUP("Backups"),
    CHANGELOG_EXPORT("Changelogs"),
    HISTORY_SNAPSHOT("Snapshots & History"),
    CACHE("Cache & Temp")
}

enum class FileSizeFilter(val label: String) {
    ANY("All Sizes"),
    SMALL("< 10 KB"),
    MEDIUM("10 KB – 250 KB"),
    LARGE("> 250 KB")
}

data class ManagedFileItem(
    val absolutePath: String,
    val relativePath: String,
    val name: String,
    val directoryLabel: String,
    val category: ManagedFileCategory,
    val extension: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val sha256: String,
    val isIntegrityValid: Boolean,
    val integrityNote: String,
    val canSafelyDelete: Boolean,
    val duplicateGroupId: String? = null
)

data class DuplicateFileGroup(
    val sha256: String,
    val sizeBytes: Long,
    val files: List<ManagedFileItem>
) {
    val reclaimableBytes: Long get() = if (files.size > 1) sizeBytes * (files.size - 1) else 0L
}

data class StorageDashboardBreakdown(
    val totalBytes: Long,
    val totalFilesCount: Int,
    val byCategoryBytes: Map<ManagedFileCategory, Long>,
    val duplicateGroupsCount: Int,
    val duplicateReclaimableBytes: Long,
    val invalidFilesCount: Int
)

/**
 * Pure & IO-backed engine for Module I (Global File Management Features 191-200):
 * unified browser across MetaTools mapping/backup/changelog/snapshot/cache storage,
 * SHA-256 verification, duplicate detection, file version history, 2-file comparison,
 * batch export/share/delete, and storage usage dashboard.
 */
object GlobalFileManagerEngine {

    private const val STREAM_CHUNK = 8192

    fun scanManagedFiles(context: Context): List<ManagedFileItem> {
        val rawFiles = ArrayList<Triple<File, String, Boolean>>() // file, dirLabel, isCache

        // Top-level & bucket directories in filesDir
        val knownBuckets = listOf(
            "mapping_versions" to "Mapping Versions",
            "mapping_merges" to "Merged Mappings",
            "mapping_changelog" to "Changelog & Export History",
            "flags_studio" to "Flags Studio Profiles & Snapshots",
            "compare_history" to "Comparator Snapshots",
            "backup_maker" to "Backup Maker Templates",
            "flag_transfer" to "Flag Transfer Records"
        )

        context.filesDir.listFiles()?.forEach { child ->
            if (child.isFile) {
                rawFiles.add(Triple(child, "Internal Root", false))
            }
        }
        knownBuckets.forEach { (dirName, label) ->
            val dir = File(context.filesDir, dirName)
            if (dir.exists() && dir.isDirectory) {
                dir.walkTopDown().filter { it.isFile }.forEach { f ->
                    rawFiles.add(Triple(f, label, false))
                }
            }
        }
        context.cacheDir.walkTopDown().filter { it.isFile }.forEach { f ->
            rawFiles.add(Triple(f, "App Cache", true))
        }

        val itemsWithoutDup = rawFiles.map { (file, dirLabel, isCache) ->
            val ext = file.extension.lowercase(Locale.ROOT)
            val category = classifyFile(file, dirLabel, isCache)
            val relPath = when {
                isCache -> "cache/${file.relativeTo(context.cacheDir).path}"
                else -> "files/${file.relativeTo(context.filesDir).path}"
            }
            val sha = computeSha256Streaming(file)
            val (valid, note) = checkFileIntegrity(file, ext)
            val protectedFile = file.name == "custom_mapping.json" ||
                file.name == "metatools_theme_config.json" ||
                file.name == "backup_maker_prefs.json"

            ManagedFileItem(
                absolutePath = file.absolutePath,
                relativePath = relPath,
                name = file.name,
                directoryLabel = dirLabel,
                category = category,
                extension = ext,
                sizeBytes = file.length(),
                lastModified = file.lastModified(),
                sha256 = sha,
                isIntegrityValid = valid,
                integrityNote = note,
                canSafelyDelete = !protectedFile || isCache
            )
        }.sortedByDescending { it.lastModified }

        val shaCounts = itemsWithoutDup.groupingBy { it.sha256 }.eachCount()
        return itemsWithoutDup.map { item ->
            val isDup = item.sha256.isNotEmpty() && (shaCounts[item.sha256] ?: 0) > 1
            if (isDup) item.copy(duplicateGroupId = item.sha256.take(12)) else item
        }
    }

    private fun classifyFile(file: File, dirLabel: String, isCache: Boolean): ManagedFileCategory {
        val lower = file.name.lowercase(Locale.ROOT)
        return when {
            isCache -> ManagedFileCategory.CACHE
            dirLabel == "Changelog & Export History" || lower.contains("changelog") -> ManagedFileCategory.CHANGELOG_EXPORT
            dirLabel == "Mapping Versions" || dirLabel == "Merged Mappings" || lower.contains("mapping") -> ManagedFileCategory.MAPPING
            dirLabel == "Backup Maker Templates" || dirLabel == "Flag Transfer Records" || lower.contains("backup") -> ManagedFileCategory.BACKUP
            else -> ManagedFileCategory.HISTORY_SNAPSHOT
        }
    }

    fun computeSha256Streaming(file: File): String {
        return runCatching {
            val md = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buf = ByteArray(STREAM_CHUNK)
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    md.update(buf, 0, read)
                }
            }
            md.digest().joinToString("") { "%02x".format(it) }
        }.getOrDefault("")
    }

    fun checkFileIntegrity(file: File, ext: String): Pair<Boolean, String> {
        if (!file.exists()) return false to "Missing file"
        val size = file.length()
        if (size == 0L) return false to "Empty (0 bytes)"
        if (ext == "json" || ext == "ibackup") {
            if (size > 15_000_000L) {
                return true to "Large JSON/Backup (${MetaToolsSharedUtils.formatBytes(size)})"
            }
            return runCatching {
                val head = file.bufferedReader(Charsets.UTF_8).use { reader ->
                    val arr = CharArray(128)
                    val read = reader.read(arr)
                    if (read > 0) String(arr, 0, read).trimStart() else ""
                }
                if (head.startsWith("{") || head.startsWith("[")) {
                    // Quick full JSON parse validation for reasonable size files (< 3 MB)
                    if (size <= 3_000_000L) {
                        val content = file.readText(Charsets.UTF_8).trim()
                        if (content.startsWith("{")) org.json.JSONObject(content) else org.json.JSONArray(content)
                    }
                    true to "Valid JSON structure"
                } else {
                    false to "Malformed JSON header"
                }
            }.getOrElse { ex ->
                false to "Invalid JSON: ${ex.message?.take(45) ?: "parse error"}"
            }
        }
        return true to "Readable (${MetaToolsSharedUtils.formatBytes(size)})"
    }

    fun detectDuplicates(files: List<ManagedFileItem>): List<DuplicateFileGroup> {
        return files
            .filter { it.sha256.isNotEmpty() }
            .groupBy { it.sha256 }
            .values
            .filter { it.size > 1 }
            .map { group ->
                DuplicateFileGroup(
                    sha256 = group.first().sha256,
                    sizeBytes = group.first().sizeBytes,
                    files = group.sortedByDescending { it.lastModified }
                )
            }
            .sortedByDescending { it.reclaimableBytes }
    }

    fun computeDashboardBreakdown(files: List<ManagedFileItem>): StorageDashboardBreakdown {
        val byCat = ManagedFileCategory.entries
            .filter { it != ManagedFileCategory.ALL }
            .associateWith { cat -> files.filter { it.category == cat }.sumOf { it.sizeBytes } }
        val dups = detectDuplicates(files)
        return StorageDashboardBreakdown(
            totalBytes = files.sumOf { it.sizeBytes },
            totalFilesCount = files.size,
            byCategoryBytes = byCat,
            duplicateGroupsCount = dups.size,
            duplicateReclaimableBytes = dups.sumOf { it.reclaimableBytes },
            invalidFilesCount = files.count { !it.isIntegrityValid }
        )
    }

    fun filterFiles(
        files: List<ManagedFileItem>,
        query: String,
        category: ManagedFileCategory,
        sizeFilter: FileSizeFilter,
        duplicatesOnly: Boolean
    ): List<ManagedFileItem> {
        val q = query.trim().lowercase(Locale.ROOT)
        return files.filter { item ->
            if (category != ManagedFileCategory.ALL && item.category != category) return@filter false
            if (duplicatesOnly && item.duplicateGroupId == null) return@filter false
            val sizeOk = when (sizeFilter) {
                FileSizeFilter.ANY -> true
                FileSizeFilter.SMALL -> item.sizeBytes < 10_240L
                FileSizeFilter.MEDIUM -> item.sizeBytes in 10_240L..256_000L
                FileSizeFilter.LARGE -> item.sizeBytes > 256_000L
            }
            if (!sizeOk) return@filter false
            if (q.isNotEmpty()) {
                val match = item.name.lowercase(Locale.ROOT).contains(q) ||
                    item.relativePath.lowercase(Locale.ROOT).contains(q) ||
                    item.directoryLabel.lowercase(Locale.ROOT).contains(q) ||
                    item.sha256.startsWith(q)
                if (!match) return@filter false
            }
            true
        }
    }

    fun compareTwoFiles(left: ManagedFileItem, right: ManagedFileItem): ChangelogCompareResult {
        val leftLines = runCatching { File(left.absolutePath).readLines(Charsets.UTF_8) }.getOrDefault(emptyList())
            .filter { it.isNotBlank() }.take(400)
        val rightLines = runCatching { File(right.absolutePath).readLines(Charsets.UTF_8) }.getOrDefault(emptyList())
            .filter { it.isNotBlank() }.take(400)
        val leftSet = leftLines.toSet()
        val rightSet = rightLines.toSet()
        val diff = ArrayList<ChangelogDiffLine>(leftLines.size + rightLines.size)
        var added = 0
        var removed = 0
        var same = 0
        leftLines.forEach { l ->
            if (!rightSet.contains(l)) {
                removed++
                diff.add(ChangelogDiffLine("REMOVED", l))
            }
        }
        rightLines.forEach { r ->
            if (!leftSet.contains(r)) {
                added++
                diff.add(ChangelogDiffLine("ADDED", r))
            } else {
                same++
                diff.add(ChangelogDiffLine("SAME", r))
            }
        }
        return ChangelogCompareResult(
            leftTitle = left.name,
            rightTitle = right.name,
            addedLinesCount = added,
            removedLinesCount = removed,
            unchangedLinesCount = same,
            lines = diff
        )
    }

    fun batchDeleteFiles(items: List<ManagedFileItem>): Int {
        var deleted = 0
        items.forEach { item ->
            if (item.canSafelyDelete) {
                val f = File(item.absolutePath)
                if (f.exists() && f.delete()) deleted++
            }
        }
        return deleted
    }

    fun buildBatchExportSummaryText(items: List<ManagedFileItem>): String {
        val df = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        return buildString {
            appendLine("=== MetaTools Batch File Manifest & Export (${items.size} files) ===")
            appendLine("Generated: ${df.format(Date())}")
            appendLine()
            items.forEach { item ->
                appendLine("FILE: ${item.name} (${item.relativePath})")
                appendLine("Category: ${item.category.label} | Size: ${MetaToolsSharedUtils.formatBytes(item.sizeBytes)} | SHA-256: ${item.sha256}")
                appendLine("Integrity: ${item.integrityNote}")
                val f = File(item.absolutePath)
                if (f.exists() && f.length() <= 64_000L && item.extension in setOf("json", "txt", "html", "md")) {
                    appendLine("--- Content ---")
                    appendLine(runCatching { f.readText(Charsets.UTF_8) }.getOrDefault("<unreadable>"))
                }
                appendLine("--------------------------------------------------")
            }
        }
    }

    fun createShareUriForFile(context: Context, item: ManagedFileItem): Uri? {
        return runCatching {
            val src = File(item.absolutePath)
            if (!src.exists()) return null
            val shareDir = File(context.cacheDir, "shared_exports").apply { mkdirs() }
            val safeCopy = File(shareDir, src.name)
            if (src.absolutePath != safeCopy.absolutePath) {
                src.copyTo(safeCopy, overwrite = true)
            }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", safeCopy)
        }.getOrNull()
    }
}
