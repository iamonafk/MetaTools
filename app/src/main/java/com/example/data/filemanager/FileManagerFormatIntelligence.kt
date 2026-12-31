package com.example.data.filemanager

import com.example.model.FmCategory
import com.example.model.FmCrossToolAction
import com.example.model.FmItem
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * File-type classification, magic-byte signature verification, mismatch/suspicious file checks,
 * MetaTools backup format detection, and safe path-traversal confinement helpers.
 */
object FileManagerFormatIntelligence {

    private val imageExts = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "avif", "tif", "tiff", "svg")
    private val videoExts = setOf("mp4", "mkv", "mov", "avi", "webm", "3gp", "m4v", "flv", "wmv")
    private val audioExts = setOf("mp3", "m4a", "wav", "flac", "ogg", "opus", "aac", "amr", "mid")
    private val archiveExts = setOf("zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "xz", "iso")
    private val officeExts = setOf("doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "odp")
    private val textExts = setOf("txt", "log", "md", "markdown", "rtf", "ini", "cfg", "conf", "env", "csv", "tsv", "yml", "yaml", "properties")
    private val codeExts = setOf("kt", "kts", "java", "js", "ts", "jsx", "tsx", "py", "c", "cpp", "h", "hpp", "cs", "go", "rs", "rb", "php", "html", "htm", "css", "scss", "sql", "sh", "bat", "gradle")
    private val backupExts = setOf("ibackup", "bak", "backup", "hushgram", "instaair", "metabak")

    fun extensionOf(name: String): String {
        val base = name.substringAfterLast('/')
        if (base.startsWith(".") && base.indexOf('.', 1) == -1) return ""
        val dot = base.lastIndexOf('.')
        return if (dot > 0 && dot < base.length - 1) base.substring(dot + 1).lowercase(Locale.US) else ""
    }

    fun categoryFor(name: String, mimeType: String = "", parentPath: String = ""): FmCategory {
        val ext = extensionOf(name)
        val lowerMime = mimeType.lowercase(Locale.US)
        val lowerName = name.lowercase(Locale.US)
        return when {
            ext == "apk" || lowerMime == "application/vnd.android.package-archive" -> FmCategory.APK
            ext in backupExts ||
                lowerName.contains("ibackup") ||
                lowerName.contains("instaair") ||
                lowerName.contains("hushgram") ||
                lowerName.contains("askxtylishh") ||
                (ext == "json" && (lowerName.contains("backup") || lowerName.contains("mapping") || lowerName.contains("metaconfig"))) ->
                FmCategory.BACKUPS
            ext == "pdf" || lowerMime == "application/pdf" -> FmCategory.PDF
            ext == "json" || lowerMime == "application/json" -> FmCategory.JSON
            ext == "xml" || lowerMime == "text/xml" || lowerMime == "application/xml" -> FmCategory.XML
            ext in officeExts || lowerMime.contains("word") || lowerMime.contains("spreadsheet") || lowerMime.contains("presentation") || lowerMime.contains("officedocument") ->
                FmCategory.OFFICE
            ext in archiveExts || lowerMime.contains("zip") || lowerMime.contains("tar") || lowerMime.contains("gzip") || lowerMime.contains("rar") || lowerMime.contains("7z") ->
                FmCategory.ARCHIVES
            ext in imageExts || lowerMime.startsWith("image/") -> FmCategory.IMAGES
            ext in videoExts || lowerMime.startsWith("video/") -> FmCategory.VIDEOS
            ext in audioExts || lowerMime.startsWith("audio/") -> FmCategory.AUDIO
            ext in codeExts -> FmCategory.CODE
            ext in textExts || lowerMime.startsWith("text/") -> FmCategory.TEXT
            parentPath.contains("download", ignoreCase = true) -> FmCategory.DOWNLOADS
            else -> FmCategory.OTHER
        }
    }

    fun guessMimeType(name: String): String = when (extensionOf(name)) {
        "pdf" -> "application/pdf"
        "json" -> "application/json"
        "xml" -> "application/xml"
        "txt", "log", "cfg", "ini", "conf", "properties" -> "text/plain"
        "md", "markdown" -> "text/markdown"
        "csv" -> "text/csv"
        "rtf" -> "application/rtf"
        "html", "htm" -> "text/html"
        "css" -> "text/css"
        "js" -> "application/javascript"
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "bmp" -> "image/bmp"
        "svg" -> "image/svg+xml"
        "mp4", "m4v" -> "video/mp4"
        "mkv" -> "video/x-matroska"
        "mov" -> "video/quicktime"
        "webm" -> "video/webm"
        "3gp" -> "video/3gpp"
        "mp3" -> "audio/mpeg"
        "m4a" -> "audio/mp4"
        "wav" -> "audio/wav"
        "flac" -> "audio/flac"
        "ogg", "opus" -> "audio/ogg"
        "aac" -> "audio/aac"
        "zip" -> "application/zip"
        "gz", "tgz" -> "application/gzip"
        "tar" -> "application/x-tar"
        "rar" -> "application/vnd.rar"
        "7z" -> "application/x-7z-compressed"
        "apk" -> "application/vnd.android.package-archive"
        "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "doc" -> "application/msword"
        "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        "xls" -> "application/vnd.ms-excel"
        "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
        "ppt" -> "application/vnd.ms-powerpoint"
        "ibackup", "bak", "backup", "hushgram", "instaair" -> "application/octet-stream"
        else -> "application/octet-stream"
    }

    /**
     * Identifies actual file container format from magic bytes.
     */
    fun detectSignature(header: ByteArray): String {
        if (header.isEmpty()) return "Empty file"
        fun startsWith(vararg bytes: Int): Boolean {
            if (header.size < bytes.size) return false
            for (i in bytes.indices) {
                if ((header[i].toInt() and 0xFF) != bytes[i]) return false
            }
            return true
        }
        return when {
            startsWith(0x25, 0x50, 0x44, 0x46) -> "PDF Document"
            startsWith(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A) -> "PNG Image"
            startsWith(0xFF, 0xD8, 0xFF) -> "JPEG Image"
            startsWith(0x47, 0x49, 0x46, 0x38) -> "GIF Image"
            startsWith(0x52, 0x49, 0x46, 0x46) && header.size >= 12 &&
                String(header, 8, 4, Charsets.US_ASCII) == "WEBP" -> "WebP Image"
            startsWith(0x52, 0x49, 0x46, 0x46) && header.size >= 12 &&
                String(header, 8, 4, Charsets.US_ASCII) == "WAVE" -> "WAV Audio"
            startsWith(0x50, 0x4B, 0x03, 0x04) || startsWith(0x50, 0x4B, 0x05, 0x06) || startsWith(0x50, 0x4B, 0x07, 0x08) ->
                "ZIP / OOXML / APK Container"
            startsWith(0x1F, 0x8B) -> "GZIP Compressed"
            startsWith(0x52, 0x61, 0x72, 0x21, 0x1A, 0x07) -> "RAR Archive"
            startsWith(0x37, 0x7A, 0xBC, 0xAF, 0x27, 0x1C) -> "7-Zip Archive"
            startsWith(0x49, 0x44, 0x33) || startsWith(0xFF, 0xFB) || startsWith(0xFF, 0xF3) -> "MP3 Audio"
            startsWith(0x66, 0x4C, 0x61, 0x43) -> "FLAC Audio"
            startsWith(0x4F, 0x67, 0x67, 0x53) -> "OGG Media"
            header.size >= 8 && String(header, 4, 4, Charsets.US_ASCII) == "ftyp" -> "MP4 / M4A / MOV Media"
            startsWith(0x1A, 0x45, 0xDF, 0xA3) -> "MKV / WebM Video"
            startsWith(0x7F, 0x45, 0x4C, 0x46) -> "ELF Binary (Executable)"
            startsWith(0x4D, 0x5A) -> "PE/DOS Executable"
            startsWith(0x64, 0x65, 0x78, 0x0A) -> "Android DEX Bytecode"
            startsWith(0x53, 0x51, 0x4C, 0x69, 0x74, 0x65) -> "SQLite Database"
            startsWith(0x42, 0x4D) -> "BMP Image"
            startsWith(0x7B, 0x5C, 0x72, 0x74, 0x66) -> "RTF Document"
            else -> {
                val sample = header.take(64).toByteArray().toString(Charsets.UTF_8).trimStart('\uFEFF').trimStart()
                when {
                    sample.startsWith("{") || sample.startsWith("[") -> "JSON / Text Data"
                    sample.startsWith("<?xml", true) || sample.startsWith("<") -> "XML / HTML Markup"
                    sample.startsWith("#!") -> "Shell / Script File"
                    header.all { b -> val c = b.toInt() and 0xFF; c == 9 || c == 10 || c == 13 || (c in 32..126) || c >= 128 } -> "UTF-8 / Text"
                    else -> "Binary Data"
                }
            }
        }
    }

    /**
     * Checks if file content signature strongly contradicts the extension, or flags executable/script risks.
     */
    fun evaluateRiskAndMismatch(fileName: String, signature: String): Pair<Boolean, String?> {
        val ext = extensionOf(fileName)
        val execLike = signature.contains("Executable") || signature.contains("DEX Bytecode") || signature.contains("Shell / Script")
        if (execLike && ext !in setOf("sh", "dex", "so", "bin")) {
            return true to "Content looks like $signature even though the extension is .$ext."
        }
        val mismatch = when (ext) {
            "jpg", "jpeg", "png", "webp", "gif", "bmp" ->
                signature != "Empty file" && !signature.contains("Image")
            "pdf" -> signature != "Empty file" && !signature.contains("PDF")
            "zip", "apk", "docx", "xlsx", "pptx" ->
                signature != "Empty file" && !signature.contains("ZIP")
            "txt", "md", "csv" -> signature.contains("Executable") || signature.contains("DEX")
            else -> false
        }
        if (mismatch) {
            return true to "Extension .$ext does not match detected content ($signature)."
        }
        if (ext in setOf("sh", "bat", "cmd", "ps1", "vbs", "exe")) {
            return false to "Executable/script file type (.$ext). MetaTools will not run it automatically."
        }
        return false to null
    }

    /**
     * Recognizes MetaTools/Instagram backup conventions without mutating the file.
     */
    fun detectBackupMetadata(fileName: String, textSnippet: String): Triple<Boolean, String?, Boolean> {
        val lower = fileName.lowercase(Locale.US)
        val trimmed = textSnippet.trimStart()
        val hasQe = textSnippet.contains("\"_qe_overrides_\"")
        return when {
            lower.endsWith(".ibackup") || lower.contains("ibackup") ->
                Triple(true, "Instagram iBackup", hasQe)
            lower.contains("hushgram") ->
                Triple(true, "HushGram Backup", hasQe)
            lower.contains("instaair") ->
                Triple(true, "InstaAir JSON Backup", hasQe)
            hasQe ->
                Triple(true, "MetaConfig JSON (_qe_overrides_)", true)
            lower.endsWith(".json") && (lower.contains("mapping") || trimmed.contains("\"stable_id\"") || trimmed.contains("\"subflags\"")) ->
                Triple(true, "Mapping / Config JSON", false)
            lower.endsWith(".json") && lower.contains("backup") ->
                Triple(true, "JSON Backup", hasQe)
            else -> Triple(false, null, false)
        }
    }

    fun relevantCrossToolActions(item: FmItem): List<FmCrossToolAction> {
        if (item.isDirectory) return emptyList()
        return when (item.category) {
            FmCategory.PDF -> listOf(
                FmCrossToolAction.PDF_READER,
                FmCrossToolAction.PDF_EDITOR,
                FmCrossToolAction.PDF_COMPRESS,
                FmCrossToolAction.PDF_MERGE,
                FmCrossToolAction.PDF_SPLIT,
                FmCrossToolAction.PDF_EXTRACT_TEXT,
                FmCrossToolAction.PDF_OCR,
                FmCrossToolAction.PDF_METADATA,
                FmCrossToolAction.PDF_COMPARE
            )
            FmCategory.OFFICE -> when (item.extension) {
                "doc", "docx" -> listOf(FmCrossToolAction.WORD_TO_PDF, FmCrossToolAction.DOC_CONVERTER)
                else -> listOf(FmCrossToolAction.DOC_CONVERTER)
            }
            FmCategory.IMAGES -> listOf(FmCrossToolAction.IMAGE_TO_PDF)
            FmCategory.JSON -> buildList {
                add(FmCrossToolAction.JSON_VIEWER)
                add(FmCrossToolAction.JSON_FORMATTER)
                add(FmCrossToolAction.JSON_VALIDATOR)
                add(FmCrossToolAction.JSON_TREE)
                add(FmCrossToolAction.JSON_COMPARE)
                if (item.isBackupFormat || isBackupOrMappingFile(item)) {
                    add(FmCrossToolAction.FLAG_ANALYSIS)
                    add(FmCrossToolAction.BACKUP_MERGE)
                    add(FmCrossToolAction.MAPPING_COMPARATOR)
                    add(FmCrossToolAction.BACKUP_CHANGELOGS)
                    add(FmCrossToolAction.BACKUP_MAKER)
                }
            }
            FmCategory.XML -> listOf(FmCrossToolAction.XML_VIEWER, FmCrossToolAction.XML_TO_JSON)
            FmCategory.BACKUPS -> buildList {
                if (item.extension == "json") {
                    add(FmCrossToolAction.JSON_VIEWER)
                }
                add(FmCrossToolAction.IBACKUP_CONVERTER)
                add(FmCrossToolAction.FLAG_ANALYSIS)
                add(FmCrossToolAction.BACKUP_MAKER)
                add(FmCrossToolAction.BACKUP_MERGE)
                add(FmCrossToolAction.MAPPING_COMPARATOR)
                add(FmCrossToolAction.BACKUP_CHANGELOGS)
                if (item.extension == "json") {
                    add(FmCrossToolAction.JSON_FORMATTER)
                    add(FmCrossToolAction.JSON_VALIDATOR)
                    add(FmCrossToolAction.JSON_COMPARE)
                }
            }
            FmCategory.TEXT -> when (item.extension) {
                "md", "markdown" -> listOf(FmCrossToolAction.MARKDOWN_EDITOR, FmCrossToolAction.TXT_MANAGER, FmCrossToolAction.DOC_CONVERTER)
                else -> listOf(FmCrossToolAction.TXT_MANAGER, FmCrossToolAction.MARKDOWN_EDITOR, FmCrossToolAction.DOC_CONVERTER)
            }
            else -> emptyList()
        }
    }

    fun isBackupOrMappingFile(item: FmItem): Boolean {
        val lower = item.name.lowercase(Locale.US)
        return item.isBackupFormat ||
            item.hasQeOverridesKey ||
            lower.endsWith(".ibackup") ||
            lower.endsWith(".hushgram") ||
            lower.endsWith(".instaair") ||
            lower.contains("backup") ||
            lower.contains("mapping") ||
            lower.contains("metaconfig") ||
            lower.contains("ibackup") ||
            lower.contains("hushgram") ||
            lower.contains("instaair") ||
            lower.contains("askxtylishh")
    }

    /**
     * Prevents Zip Slip / path traversal by ensuring normalized child stays strictly inside baseDir.
     */
    fun resolveSafeChild(baseDir: File, relativeName: String): File? {
        val cleaned = relativeName.replace('\\', '/').trimStart('/')
        if (cleaned.isEmpty() || cleaned.contains('\u0000')) return null
        val canonicalBase = baseDir.canonicalFile
        val candidate = File(canonicalBase, cleaned).canonicalFile
        val basePrefix = if (canonicalBase.path.endsWith(File.separator)) canonicalBase.path else canonicalBase.path + File.separator
        return if (candidate.path.startsWith(basePrefix)) candidate else null
    }

    fun isSafeArchiveEntryName(entryName: String): Boolean {
        val normalized = entryName.replace('\\', '/')
        if (normalized.startsWith("/") || normalized.contains('\u0000')) return false
        if (Regex("^[A-Za-z]:").containsMatchIn(normalized)) return false
        val segments = normalized.split('/')
        return segments.none { it == ".." }
    }

    fun sanitizeFileName(raw: String): String {
        val cleaned = raw
            .replace(Regex("[\\\\/:*?\"<>|\u0000-\u001F]"), "_")
            .trim()
            .trim('.')
        return cleaned.ifEmpty { "untitled" }.take(180)
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 0L) return "Unknown"
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.2f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2f GB", gb)
    }

    fun formatTimestamp(ms: Long): String {
        if (ms <= 0L) return "Unknown"
        return SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.US).format(Date(ms))
    }

    fun formatDuration(ms: Long?): String {
        if (ms == null || ms <= 0L) return "Unknown"
        val totalSec = ms / 1000L
        val h = totalSec / 3600L
        val m = (totalSec % 3600L) / 60L
        val s = totalSec % 60L
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        else String.format(Locale.US, "%d:%02d", m, s)
    }
}
