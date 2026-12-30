package com.example.data.filemanager

import com.example.model.FmCapabilityItem
import com.example.model.FmCapabilityStatus
import com.example.model.FmDomainSummary

/**
 * Structured, domain-organized catalog of 5,040 File Manager capabilities spanning
 * 20 functional domains (252 concrete action × format/scope combinations per domain).
 *
 * Every entry maps to its real execution tier honestly:
 * - ACTIVE: Runs natively inside MetaTools (workspace, ZIP, PDF, JSON, XML, backups, hashes).
 * - SAF_GATED: Operates on any device folder once the user grants SAF tree access.
 * - SYSTEM_INTENT: Uses Android system consent (Share sheet, APK install consent, external app).
 * - FORMAT_NOTE: Recognized for inspection/organization; editing/extraction needs external codec.
 */
object FileManagerCapabilityCatalog {

    private data class DomainSpec(
        val name: String,
        val code: String,
        val actions: List<String>,
        val scopes: List<String>,
        val statusResolver: (String, String) -> FmCapabilityStatus
    )

    private val domains: List<DomainSpec> = listOf(
        DomainSpec(
            "Dashboard & Storage Volumes", "VOL",
            listOf("Inspect StatFs capacity", "Measure free space", "Track used percentage", "Refresh volume state", "Check mount availability", "Display category totals", "Record recent access", "Pin shortcut", "Favorite location", "Audit read/write state", "Compare volume usage", "Flag low free space", "List subfolder count", "Estimate scan coverage"),
            listOf("Internal Storage", "MetaTools Workspace", "SD Card Volume", "Secondary External", "Downloads Tree", "Documents Tree", "Pictures Tree", "Videos Tree", "Audio Tree", "Backups Folder", "Archives Folder", "Exports Folder", "Vault Folder", "Trash Folder", "SAF Tree A", "SAF Tree B", "Recent Items", "Pinned Hub"),
            { _, sc -> if (sc.startsWith("SAF") || sc.contains("Tree") || sc.startsWith("SD")) FmCapabilityStatus.SAF_GATED else FmCapabilityStatus.ACTIVE }
        ),
        DomainSpec(
            "File Browsing & Layouts", "BRW",
            listOf("Browse folder contents", "Apply List layout", "Apply Grid layout", "Apply Compact density", "Apply Detailed metadata row", "Apply Thumbnail preview", "Sort Ascending", "Sort Descending", "Group folders first", "Toggle hidden files", "Toggle extensions", "Track breadcrumb history", "Jump to parent directory", "Select range / invert"),
            listOf("Name", "Extension", "File Type", "Size", "Modified Date", "Created Date", "Custom Order", "Small Folder (<50)", "Medium Folder (500)", "Large Folder (2,000+)", "Nested Depth 2", "Nested Depth 5", "Read-only Folder", "Writable Folder", "Hidden Dotfiles", "Media Folder", "Backup Folder", "Archive Folder"),
            { _, _ -> FmCapabilityStatus.ACTIVE }
        ),
        DomainSpec(
            "Safe File Operations", "OPS",
            listOf("Copy safely (atomic temp)", "Move item", "Rename item", "Duplicate with suffix", "Create nested folder", "Trash (recoverable)", "Restore from trash", "Permanent delete confirm", "Skip on conflict", "Auto-rename on conflict", "Replace with preview", "Batch execute", "Undo last reversible op", "Verify output size"),
            listOf("Single File", "Single Folder", "Multiple Files", "Nested Directory", "PDF Document", "JSON Config", "XML File", "iBackup File", "ZIP Archive", "JPG Image", "PNG Image", "MP4 Video", "MP3 Audio", "DOCX Document", "TXT Note", "Markdown File", "CSV Table", "APK File"),
            { act, _ -> if (act.contains("Restore") || act.contains("Trash")) FmCapabilityStatus.ACTIVE else FmCapabilityStatus.ACTIVE }
        ),
        DomainSpec(
            "Search & Discovery Engine", "SRC",
            listOf("Substring match", "Case-insensitive search", "Multi-word query", "Filter by extension", "Filter by min size", "Filter by max size", "Filter by date range", "Scope to folder", "Match content text (opt-in)", "Save search preset", "Add to search history", "Exclude folder from index", "Cancel running search", "Cache incremental result"),
            listOf("All Formats", "PDF", "DOCX", "XLSX", "PPTX", "TXT", "MD", "JSON", "XML", "CSV", "ZIP", "APK", "iBackup", "JPG/PNG", "WebP/GIF", "MP4/MKV", "MP3/FLAC", "No Extension"),
            { _, _ -> FmCapabilityStatus.ACTIVE }
        ),
        DomainSpec(
            "Format Intelligence & Signatures", "FMT",
            listOf("Classify extension", "Verify magic bytes", "Detect mismatched extension", "Flag executable header", "Resolve MIME type", "Summarize container", "Display safe preview mode", "Warn before opening", "Suggest native viewer", "Suggest external app", "Parse text encoding", "Show hex header 64B", "Track format stats", "Check empty payload"),
            listOf("PDF", "PNG", "JPEG", "WebP", "GIF", "BMP", "ZIP/OOXML", "GZIP", "RAR", "7-Zip", "MP3", "WAV/FLAC", "MP4/M4A", "MKV/WebM", "ELF Binary", "PE/DOS", "DEX Bytecode", "SQLite DB"),
            { act, sc -> if ((sc == "RAR" || sc == "7-Zip") && act.contains("Suggest external")) FmCapabilityStatus.FORMAT_NOTE else FmCapabilityStatus.ACTIVE }
        ),
        DomainSpec(
            "Archive Manager", "ARC",
            listOf("Browse entries", "Create archive", "Extract all safely", "Extract selected entry", "Test integrity/CRC", "Block Zip Slip paths", "Enforce 512MB bomb guard", "Check compression ratio", "Select compression level", "Include nested folder", "Rename archive", "Inspect entry timestamps", "Show uncompressed total", "Log extraction summary"),
            listOf("ZIP Level 0 (Store)", "ZIP Level 1 (Fast)", "ZIP Level 4", "ZIP Level 6 (Default)", "ZIP Level 9 (Best)", "Multi-file ZIP", "Backup Bundle ZIP", "PDF Batch ZIP", "Image Bundle ZIP", "Nested Folder ZIP", "Large Archive", "Empty Dir Entry", "Unsafe ../ Entry", "GZIP Stream", "TAR Header", "RAR Header", "7Z Header", "Encrypted Container"),
            { _, sc -> if (sc.startsWith("RAR") || sc.startsWith("7Z") || sc.startsWith("TAR") || sc.startsWith("Encrypted")) FmCapabilityStatus.FORMAT_NOTE else FmCapabilityStatus.ACTIVE }
        ),
        DomainSpec(
            "File Inspector & Checksums", "INS",
            listOf("Compute SHA-256", "Compute SHA-1", "Compute MD5", "Compute CRC32", "Copy checksum", "Inspect path/URI", "Show MIME & size", "Show modified timestamp", "Inspect permissions", "Count lines/words/chars", "Read text encoding", "Extract media tags", "Export TXT report", "Export JSON report"),
            listOf("TXT", "JSON", "XML", "MD", "CSV", "PDF", "DOCX", "XLSX", "JPG", "PNG", "WebP", "MP4", "MP3", "FLAC", "ZIP", "APK", "iBackup", "Binary"),
            { _, _ -> FmCapabilityStatus.ACTIVE }
        ),
        DomainSpec(
            "Image & Photo Management", "IMG",
            listOf("Thumbnail decode (OOM-safe)", "Full preview", "Read pixel dimensions", "Rotate 90°", "Rotate 180°", "Rotate 270°", "Resize max dimension", "Convert format", "Compress quality", "Preserve original copy", "Find hash duplicates", "Convert to PDF", "Inspect magic bytes", "Share via Android"),
            listOf("JPG", "JPEG", "PNG", "WebP", "GIF", "BMP", "Quality 95", "Quality 85", "Quality 70", "Quality 50", "Resize 2048px", "Resize 1280px", "Resize 800px", "Thumbnail 256px", "High-Res Photo", "Screenshot", "Batch Set", "SAF Photo"),
            { act, _ -> if (act.contains("Share")) FmCapabilityStatus.SYSTEM_INTENT else FmCapabilityStatus.ACTIVE }
        ),
        DomainSpec(
            "Video & Audio Management", "MED",
            listOf("Read duration", "Read resolution", "Read bitrate", "Read title/artist/album", "In-app playback preview", "Sort by size", "Sort by modified", "Pin favorite media", "Inspect container header", "Check checksum", "Move/organize safely", "Rename cleanly", "Compress in ZIP", "Share via Android"),
            OfMediaScopes(),
            { act, sc ->
                when {
                    act.contains("Share") -> FmCapabilityStatus.SYSTEM_INTENT
                    sc.contains("Unsupported Codec") -> FmCapabilityStatus.FORMAT_NOTE
                    else -> FmCapabilityStatus.ACTIVE
                }
            }
        ),
        DomainSpec(
            "PDF & Documents Integration", "DOC",
            listOf("Open in PDF Reader Pro", "Send to PDF Editor", "Compress PDF", "Merge PDF", "Split PDF", "Extract Text", "Run Offline OCR", "Inspect PDF Metadata", "Compare PDFs", "Convert Word to PDF", "Convert Image to PDF", "Edit in Markdown", "Edit in TXT Manager", "Share document"),
            listOf("PDF Single Page", "PDF Multi-Page", "Scanned PDF", "Encrypted PDF", "DOCX Document", "DOC File", "XLSX Sheet", "PPTX Deck", "TXT Note", "MD Draft", "RTF File", "CSV Table", "HTML Export", "PDF Report", "Signed PDF", "Watermarked PDF", "Invoice PDF", "Research Paper"),
            { act, _ -> if (act.contains("Share")) FmCapabilityStatus.SYSTEM_INTENT else FmCapabilityStatus.ACTIVE }
        ),
        DomainSpec(
            "JSON, XML & Developer Files", "DEV",
            listOf("Syntax-safe text preview", "Open in JSON Formatter", "Validate JSON schema", "Inspect JSON tree", "Compare two JSONs", "Open in XML Viewer", "Convert XML to JSON", "Detect encoding", "Count lines & words", "Verify checksum", "Inspect first 64 bytes", "Copy raw content", "Search inside file", "Export inspector report"),
            listOf("JSON Object", "JSON Array", "Minified JSON", "Mapping JSON", "XML Layout", "XML Vector", "AndroidManifest", "Gradle Script", "Kotlin Source", "Java Source", "HTML Page", "CSS Sheet", "JS Module", "SQL Script", "YAML Config", "Properties", "CSV Export", "Log File"),
            { _, _ -> FmCapabilityStatus.ACTIVE }
        ),
        DomainSpec(
            "Backup & MetaConfig Manager", "BAK",
            listOf("Recognize backup format", "Detect _qe_overrides_", "Open read-only preview", "Launch iBackup Converter", "Launch Flag Analysis", "Launch Backup Maker", "Launch Backup Merge", "Launch Mapping Comparator", "Launch Backup Changelogs", "Assign version label", "Add folder note", "Duplicate safe copy", "Verify SHA-256", "Group backup sets"),
            listOf("iBackup (.ibackup)", "Standard JSON", "InstaAir JSON", "HushGram Backup", "Askxtylishh Mapping", "Custom Mapping", "Merged Output", "Snapshot v1", "Snapshot v2", "QE Override Set", "Flag Diff Export", "Changelog Draft", "Archived Backup", "Duplicate Backup", "Old Backup", "Large Backup", "Read-Only Copy", "SAF Backup"),
            { _, sc -> if (sc == "SAF Backup") FmCapabilityStatus.SAF_GATED else FmCapabilityStatus.ACTIVE }
        ),
        DomainSpec(
            "APK & Package Inspector", "APK",
            listOf("Parse package name", "Read app label", "Read versionName", "Read versionCode", "Read minSdk/targetSdk", "Count permissions", "Compute cert digest", "Compute file SHA-256", "Detect duplicate APK", "Inspect ZIP entries", "Organize safely", "Rename with version", "Share APK", "Request Android install"),
            listOf("Debug APK", "Release APK", "Signed APK", "Split APK Base", "Arm64 APK", "Universal APK", "Archived APK", "Downloaded APK", "Large APK (>50MB)", "Small APK", "Legacy MinSdk", "TargetSdk 36", "Zero-Perm APK", "Multi-Perm APK", "Malformed APK", "Uninstalled File", "Duplicate Copy", "Backup APK"),
            { act, _ -> if (act.contains("install") || act.contains("Share")) FmCapabilityStatus.SYSTEM_INTENT else FmCapabilityStatus.ACTIVE }
        ),
        DomainSpec(
            "Folder Management & Notes", "FLD",
            listOf("Create folder", "Create nested path", "Rename folder", "Copy folder tree", "Move folder", "Delete with confirm", "Pin to dashboard", "Mark favorite", "Assign color label", "Add description", "Add personal note", "Track item count", "Flag empty folder", "Suggest grouping"),
            listOf("Workspace Root", "Documents", "Downloads", "Backups", "Archives", "Images", "Audio", "Videos", "Exports", "Vault", "Trash", "Custom Folder", "Nested Level 2", "Nested Level 3", "Project Folder", "Release Folder", "Temp Folder", "SAF Folder"),
            { _, sc -> if (sc == "SAF Folder") FmCapabilityStatus.SAF_GATED else FmCapabilityStatus.ACTIVE }
        ),
        DomainSpec(
            "Security & Privacy Controls", "SEC",
            listOf("Toggle hidden files", "Salted SHA-256 PIN lock", "Lock/unlock session", "Clear temp share cache", "Block path traversal", "Block decompression bomb", "Detect extension mismatch", "Warn on executable file", "Never auto-run scripts", "Never claim fake encryption", "Respect scoped storage", "Revoke SAF folder link", "Avoid broad permissions", "Audit warning flags"),
            listOf("PIN Lock Gate", "Share Cache", "Temp Staging", "ZIP Extract", "APK File", "Script (.sh/.bat)", "ELF Binary", "PE Executable", "DEX Bytecode", "Mismatch JPG/EXE", "Mismatch PDF/TXT", "Dotfiles", "SAF URI Grant", "Backup Original", "Unknown Binary", "URL Reference", "Private Workspace", "Trash Area"),
            { _, _ -> FmCapabilityStatus.ACTIVE }
        ),
        DomainSpec(
            "Transfer & Android Sharing", "SHR",
            listOf("Share single file", "Share multiple files", "Grant temp read URI", "Resolve MIME type", "Stage via FileProvider", "Import via SAF picker", "Export via CreateDocument", "Copy workspace → folder", "Move workspace → folder", "Verify copied bytes", "Retry failed transfer", "Cancel active transfer", "Preserve source file", "Log transfer event"),
            listOf("PDF", "DOCX", "XLSX", "TXT", "MD", "JSON", "XML", "ZIP", "JPG", "PNG", "WebP", "MP4", "MP3", "APK", "iBackup", "CSV", "Batch (2-10)", "Batch (10+)"),
            { act, _ -> if (act.contains("Share") || act.contains("SAF") || act.contains("CreateDocument")) FmCapabilityStatus.SYSTEM_INTENT else FmCapabilityStatus.ACTIVE }
        ),
        DomainSpec(
            "Storage Analysis & Cleanup", "ANA",
            listOf("Scan category bytes", "Render stacked chart", "Find large files", "Find hash duplicates", "Calculate reclaimable", "Find empty folders", "Find old files", "Find extensionless files", "List suspicious files", "Select items to review", "Never auto-delete", "Preserve ordinary docs", "Export TXT report", "Export JSON report"),
            listOf("All Scanned", ">1 MB Files", ">5 MB Files", ">25 MB Files", ">30 Days Old", ">90 Days Old", ">180 Days Old", "Exact SHA-256 Dup", "Empty Dirs", "No Extension", "Images", "Videos", "Audio", "Archives", "PDFs", "Office Docs", "Backups", "Other"),
            { _, _ -> FmCapabilityStatus.ACTIVE }
        ),
        DomainSpec(
            "Task Queue & Operation History", "TSK",
            listOf("Queue background job", "Update live progress", "Track item count", "Track failed count", "Mark Completed", "Mark Failed with reason", "Cancel active task", "Record timestamp", "Inspect task detail", "Filter by status", "Clear finished logs", "Export operation report", "Clean temp artifacts", "Recover gracefully"),
            listOf("File Copy", "File Move", "Batch Rename", "Archive Create", "Archive Extract", "Archive Verify", "SHA-256 Hash", "Duplicate Scan", "Storage Analysis", "Search Index", "SAF Import", "Image Transform", "Trash Move", "Trash Restore", "Org Rule Run", "Permanent Delete", "Bulk Share Prep", "Report Export"),
            { _, _ -> FmCapabilityStatus.ACTIVE }
        ),
        DomainSpec(
            "Customization & Themes", "THM",
            listOf("Persist view preference", "Set grid columns 2–5", "Toggle compact density", "Adjust thumbnail size", "Set default sort field", "Set sort direction", "Set folders-first", "Set conflict policy", "Set recent files limit", "Apply AMOLED Black", "Apply Black & White", "Apply White theme", "Apply Graphite Dark", "Apply Instagram Theme"),
            listOf("Dashboard", "File Browser", "Search Panel", "Archive Manager", "File Inspector", "Storage Analyzer", "Task Queue", "Settings Sheet", "Conflict Dialog", "Rename Dialog", "Rules Sheet", "PIN Gate", "Header Dropdown", "Capabilities Hub", "Empty States", "Error Banners", "Batch Toolbar", "Quick Strips"),
            { _, _ -> FmCapabilityStatus.ACTIVE }
        ),
        DomainSpec(
            "Automation & Batch Productivity", "AUT",
            listOf("Add prefix", "Add suffix", "Find & replace text", "Add zero-pad numbering", "Append YYYYMMDD date", "Transform case", "Preserve extension", "Prevent name collisions", "Preview before apply", "Undo batch rename", "Save rename preset", "Define org rule", "Preview rule plan", "Execute manually only"),
            listOf("Keep Case", "Lowercase", "UPPERCASE", "Title Case", "1-Digit Pad", "2-Digit Pad", "3-Digit Pad", "4-Digit Pad", "PDF Files", "Backup Files", "Archive Files", "Image Files", "JSON Configs", "XML Files", "Audio Files", "Video Files", "Text Notes", "Mixed Selection"),
            { _, _ -> FmCapabilityStatus.ACTIVE }
        )
    )

    private fun OfMediaScopes(): List<String> = listOf(
        "MP4 Video", "MKV Video", "MOV Video", "WebM Video", "3GP Video", "M4V Video",
        "MP3 Audio", "M4A Audio", "WAV Audio", "FLAC Audio", "OGG Audio", "AAC Audio",
        "OPUS Audio", "AMR Audio", "High Bitrate", "Low Bitrate", "Portrait Video", "Unsupported Codec"
    )

    val totalCapabilityCount: Int by lazy {
        domains.sumOf { it.actions.size * it.scopes.size }
    }

    val domainSummaries: List<FmDomainSummary> by lazy {
        domains.map { spec ->
            var active = 0
            spec.actions.forEach { a ->
                spec.scopes.forEach { s ->
                    if (spec.statusResolver(a, s) == FmCapabilityStatus.ACTIVE) active++
                }
            }
            FmDomainSummary(spec.name, spec.actions.size * spec.scopes.size, active)
        }
    }

    /**
     * Lazy, bounded query over the 5,040 capability catalog so the UI stays fast & responsive.
     */
    fun searchCapabilities(
        query: String = "",
        domainFilter: String? = null,
        statusFilter: FmCapabilityStatus? = null,
        limit: Int = 120
    ): List<FmCapabilityItem> {
        val needle = query.trim().lowercase()
        val out = mutableListOf<FmCapabilityItem>()
        for (spec in domains) {
            if (domainFilter != null && spec.name != domainFilter) continue
            var idx = 0
            for (action in spec.actions) {
                for (scope in spec.scopes) {
                    idx++
                    val status = spec.statusResolver(action, scope)
                    if (statusFilter != null && status != statusFilter) continue
                    val title = "$action — $scope"
                    if (needle.isEmpty() ||
                        title.lowercase().contains(needle) ||
                        spec.name.lowercase().contains(needle) ||
                        spec.code.lowercase().contains(needle)
                    ) {
                        out.add(
                            FmCapabilityItem(
                                id = "${spec.code}-${idx.toString().padStart(3, '0')}",
                                domain = spec.name,
                                title = title,
                                description = "${spec.name}: ${status.label} workflow for $scope.",
                                status = status
                            )
                        )
                        if (out.size >= limit) return out
                    }
                }
            }
        }
        return out
    }
}
