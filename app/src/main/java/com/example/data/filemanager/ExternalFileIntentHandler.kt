package com.example.data.filemanager

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import com.example.model.FmCrossToolAction
import java.util.Locale

enum class ExternalFileKind(val label: String) {
    PDF("PDF Document"),
    JSON("JSON Document"),
    BACKUP_JSON("Backup / Mapping JSON"),
    IBACKUP("Instagram Backup"),
    XML("XML Document"),
    TEXT("Text / Markdown / CSV"),
    ZIP("ZIP Archive"),
    UNKNOWN("Unsupported / Unknown File")
}

data class ExternalFileRequest(
    val requestId: Long,
    val uri: Uri,
    val additionalUris: List<Uri> = emptyList(),
    val displayName: String,
    val mimeType: String,
    val kind: ExternalFileKind,
    val action: String,
    val suggestedTools: List<FmCrossToolAction>
)

/**
 * Safely parses incoming Android ACTION_VIEW, ACTION_SEND, and ACTION_SEND_MULTIPLE intents
 * for supported MetaTools file types (PDF, JSON, backup/mapping JSON, iBackup, XML, TXT/MD/CSV, ZIP).
 */
object ExternalFileIntentHandler {

    private val ALLOWED_SCHEMES = setOf("content", "file")

    fun parse(context: Context, intent: Intent?, requestId: Long): ExternalFileRequest? {
        if (intent == null) return null
        val action = intent.action ?: return null
        if (action !in setOf(Intent.ACTION_VIEW, Intent.ACTION_SEND, Intent.ACTION_SEND_MULTIPLE)) return null

        val uris = extractUris(intent, action).filter { it.scheme?.lowercase(Locale.US) in ALLOWED_SCHEMES }
        if (uris.isEmpty()) return null
        val primary = uris.first()

        // Try taking persistable read permission only when provider supports it
        if (primary.scheme?.lowercase(Locale.US) == "content" &&
            (intent.flags and Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION) != 0
        ) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    primary, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
        }

        val name = queryDisplayName(context, primary)
            ?: primary.lastPathSegment?.substringAfterLast('/')?.substringBefore('?')
            ?: "shared_file"

        val resolvedMime = intent.type?.lowercase(Locale.US)?.trim()?.takeIf {
            it.isNotBlank() && it != "*/*" && it != "application/octet-stream"
        } ?: context.contentResolver.getType(primary)?.lowercase(Locale.US)?.trim()?.takeIf {
            it.isNotBlank() && it != "*/*" && it != "application/octet-stream"
        } ?: FileManagerFormatIntelligence.guessMimeType(name)

        val kind = classify(name, resolvedMime)
        val tools = suggestedToolsFor(kind, name)

        return ExternalFileRequest(
            requestId = requestId,
            uri = primary,
            additionalUris = uris.drop(1),
            displayName = name,
            mimeType = resolvedMime,
            kind = kind,
            action = action,
            suggestedTools = tools
        )
    }

    fun classify(displayName: String, mimeType: String): ExternalFileKind {
        val ext = FileManagerFormatIntelligence.extensionOf(displayName)
        val lowerName = displayName.lowercase(Locale.US)
        val mime = mimeType.lowercase(Locale.US)
        return when {
            ext == "pdf" || mime == "application/pdf" -> ExternalFileKind.PDF
            ext in setOf("ibackup", "hushgram", "instaair", "metabak") ||
                lowerName.contains("ibackup") || lowerName.contains("hushgram") || lowerName.contains("instaair") ->
                ExternalFileKind.IBACKUP
            ext == "json" || mime == "application/json" || mime == "text/json" -> {
                if (lowerName.contains("backup") || lowerName.contains("mapping") ||
                    lowerName.contains("metaconfig") || lowerName.contains("askxtylishh")
                ) ExternalFileKind.BACKUP_JSON
                else ExternalFileKind.JSON
            }
            ext == "xml" || mime == "application/xml" || mime == "text/xml" -> ExternalFileKind.XML
            ext == "zip" || mime == "application/zip" || mime == "application/x-zip-compressed" -> ExternalFileKind.ZIP
            ext in setOf("txt", "md", "markdown", "csv", "log", "tsv", "ini", "cfg", "yaml", "yml") ||
                mime in setOf("text/plain", "text/markdown", "text/csv", "text/x-markdown") ->
                ExternalFileKind.TEXT
            else -> ExternalFileKind.UNKNOWN
        }
    }

    fun suggestedToolsFor(kind: ExternalFileKind, displayName: String): List<FmCrossToolAction> = when (kind) {
        ExternalFileKind.PDF -> listOf(
            FmCrossToolAction.PDF_READER,
            FmCrossToolAction.PDF_EDITOR,
            FmCrossToolAction.PDF_COMPRESS,
            FmCrossToolAction.PDF_SPLIT,
            FmCrossToolAction.PDF_EXTRACT_TEXT,
            FmCrossToolAction.PDF_METADATA
        )
        ExternalFileKind.JSON -> listOf(
            FmCrossToolAction.JSON_VIEWER,
            FmCrossToolAction.JSON_FORMATTER,
            FmCrossToolAction.JSON_VALIDATOR,
            FmCrossToolAction.JSON_COMPARE
        )
        ExternalFileKind.BACKUP_JSON -> listOf(
            FmCrossToolAction.JSON_VIEWER,
            FmCrossToolAction.FLAG_ANALYSIS,
            FmCrossToolAction.BACKUP_MERGE,
            FmCrossToolAction.MAPPING_COMPARATOR,
            FmCrossToolAction.BACKUP_CHANGELOGS,
            FmCrossToolAction.IBACKUP_CONVERTER
        )
        ExternalFileKind.IBACKUP -> listOf(
            FmCrossToolAction.IBACKUP_CONVERTER,
            FmCrossToolAction.FLAG_ANALYSIS,
            FmCrossToolAction.BACKUP_MERGE,
            FmCrossToolAction.BACKUP_MAKER
        )
        ExternalFileKind.XML -> listOf(
            FmCrossToolAction.XML_VIEWER,
            FmCrossToolAction.XML_TO_JSON
        )
        ExternalFileKind.TEXT -> {
            val ext = FileManagerFormatIntelligence.extensionOf(displayName)
            if (ext == "md" || ext == "markdown") {
                listOf(FmCrossToolAction.MARKDOWN_EDITOR, FmCrossToolAction.TXT_MANAGER)
            } else {
                listOf(FmCrossToolAction.TXT_MANAGER, FmCrossToolAction.MARKDOWN_EDITOR)
            }
        }
        ExternalFileKind.ZIP -> emptyList() // Handled directly by Archive Inspector inside File Manager
        ExternalFileKind.UNKNOWN -> emptyList()
    }

    private fun extractUris(intent: Intent, action: String): List<Uri> {
        return when (action) {
            Intent.ACTION_VIEW -> listOfNotNull(intent.data)
            Intent.ACTION_SEND -> {
                val stream = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                val clip = intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
                listOfNotNull(stream ?: clip ?: intent.data)
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                }
                if (!list.isNullOrEmpty()) list
                else buildList {
                    val clip = intent.clipData
                    if (clip != null) {
                        for (i in 0 until clip.itemCount) clip.getItemAt(i)?.uri?.let(::add)
                    }
                }
            }
            else -> emptyList()
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? = runCatching {
        if (uri.scheme?.lowercase(Locale.US) != "content") return@runCatching null
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0)?.takeIf { it.isNotBlank() } else null
        }
    }.getOrNull()
}
