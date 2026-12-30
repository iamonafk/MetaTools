package com.example.data.pdfdoc

import android.content.Intent
import android.net.Uri
import android.os.Build

/**
 * Validated request extracted from an external ACTION_VIEW or ACTION_SEND PDF intent.
 */
data class ExternalPdfRequest(
    val requestId: Long,
    val uri: Uri,
    val mimeType: String,
    val action: String
)

/**
 * Parses and validates incoming Android intents for external PDF opening.
 * Accepts only `content://` and `file://` URIs whose MIME type or path indicates a PDF document.
 */
object ExternalPdfIntentHandler {

    private const val PDF_MIME = "application/pdf"
    private val ALLOWED_SCHEMES = setOf("content", "file")

    fun parse(intent: Intent?, requestId: Long): ExternalPdfRequest? {
        if (intent == null) return null
        val action = intent.action ?: return null

        val candidateUri: Uri = when (action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> extractSendStreamUri(intent)
                ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
            else -> null
        } ?: return null

        if (!isSupportedPdfUri(candidateUri, intent.type)) return null

        val effectiveMime = intent.type?.lowercase()?.trim()?.takeIf { it.isNotBlank() } ?: PDF_MIME
        return ExternalPdfRequest(
            requestId = requestId,
            uri = candidateUri,
            mimeType = effectiveMime,
            action = action
        )
    }

    fun isSupportedPdfUri(uri: Uri?, intentMimeType: String?): Boolean {
        if (uri == null) return false
        val scheme = uri.scheme?.lowercase() ?: return false
        if (scheme !in ALLOWED_SCHEMES) return false

        val normalizedMime = intentMimeType?.lowercase()?.trim()
        if (normalizedMime == PDF_MIME) return true

        val path = (uri.lastPathSegment ?: uri.path ?: "").lowercase()
        val hasPdfExt = path.substringBefore('?').endsWith(".pdf")
        if (normalizedMime == null || normalizedMime == "*/*" || normalizedMime == "application/octet-stream") {
            return hasPdfExt
        }
        return false
    }

    fun classifyPdfLoadError(throwable: Throwable): String {
        val msg = (throwable.message ?: "").lowercase()
        return when {
            throwable is SecurityException || msg.contains("permission") || msg.contains("revoked") ->
                "Access to this PDF was denied or expired. Please reopen it from your file manager."
            msg.contains("password") || msg.contains("encrypted") || msg.contains("security") ->
                "This PDF is password-protected. Use PDF Protection Manager to unlock it first."
            msg.contains("empty") || msg.contains("0 byte") ->
                "The selected PDF file appears to be empty."
            msg.contains("corrupt") || msg.contains("format") || msg.contains("header") || msg.contains("cannot create document") ->
                "This PDF file appears corrupted or unsupported."
            throwable is OutOfMemoryError ->
                "This PDF is too large to render right now. Try closing other tools and reopening."
            else ->
                "Could not open PDF: ${throwable.message ?: "Unsupported or unreadable file."}"
        }
    }

    private fun extractSendStreamUri(intent: Intent): Uri? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
    }
}
