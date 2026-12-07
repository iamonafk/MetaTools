package com.example.data

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.os.TransactionTooLargeException
import java.io.InputStreamReader

sealed class ClipboardReadResult {
    data class Success(val text: String, val byteSize: Int) : ClipboardReadResult()
    data object Empty : ClipboardReadResult()
    data class NonText(val mimeTypes: List<String>) : ClipboardReadResult()
    data class TooLarge(val message: String) : ClipboardReadResult()
    data class Error(val message: String) : ClipboardReadResult()
}

sealed class ClipboardWriteResult {
    data class Success(val byteSize: Int) : ClipboardWriteResult()
    data class TooLarge(val message: String) : ClipboardWriteResult()
    data class Error(val message: String) : ClipboardWriteResult()
}

/**
 * Crash-safe, Binder-guarded Android Clipboard wrapper for large JSON payloads and edge-case clips
 * (empty clipboard, image/binary MIME clips, content URI clips, TransactionTooLargeException, SecurityException).
 */
object SafeClipboardHelper {

    /**
     * Keep well under Android's 1 MB Binder IPC transaction limit to prevent TransactionTooLargeException
     * and SystemUI/Process instability.
     */
    const val MAX_SAFE_IPC_BYTES = 700 * 1024

    /**
     * Upper cap when streaming a text/json content URI from the clipboard (2.5 MB).
     */
    const val MAX_URI_CLIP_READ_BYTES = 2_500_000

    fun validateWritePayloadSize(text: String, maxBytes: Int = MAX_SAFE_IPC_BYTES): String? {
        if (text.isEmpty()) return "Nothing to copy."
        // Fast pre-check before allocating UTF-8 bytes
        if (text.length > maxBytes) {
            return "Content is too large (${MetaToolsSharedUtils.formatBytes(text.length.toLong())}) for Android clipboard. Use Export JSON instead."
        }
        val byteLen = text.toByteArray(Charsets.UTF_8).size
        if (byteLen > maxBytes) {
            return "Content is too large (${MetaToolsSharedUtils.formatBytes(byteLen.toLong())}) for Android clipboard. Use Export JSON instead."
        }
        return null
    }

    fun isSupportedTextMime(mime: String?): Boolean {
        if (mime.isNullOrBlank()) return false
        val lower = mime.lowercase()
        return lower.startsWith("text/") ||
            lower == "application/json" ||
            lower.endsWith("+json") ||
            lower == ClipDescription.MIMETYPE_TEXT_PLAIN ||
            lower == ClipDescription.MIMETYPE_TEXT_HTML
    }

    fun isExplicitBinaryMime(mime: String?): Boolean {
        if (mime.isNullOrBlank()) return false
        val lower = mime.lowercase()
        return lower.startsWith("image/") ||
            lower.startsWith("video/") ||
            lower.startsWith("audio/") ||
            lower == "application/octet-stream" ||
            lower == "application/zip"
    }

    fun copyToClipboard(context: Context, label: String, text: String): ClipboardWriteResult {
        val sizeIssue = validateWritePayloadSize(text)
        if (sizeIssue != null) {
            return if (text.isEmpty()) {
                ClipboardWriteResult.Error(sizeIssue)
            } else {
                ClipboardWriteResult.TooLarge(sizeIssue)
            }
        }
        return try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                ?: return ClipboardWriteResult.Error("Clipboard service unavailable.")
            val byteSize = text.toByteArray(Charsets.UTF_8).size
            clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
            ClipboardWriteResult.Success(byteSize)
        } catch (_: TransactionTooLargeException) {
            ClipboardWriteResult.TooLarge("Payload exceeds Android clipboard IPC limit. Use Export JSON instead.")
        } catch (se: SecurityException) {
            ClipboardWriteResult.Error("Clipboard access denied: ${se.message ?: "permission restricted"}")
        } catch (t: Throwable) {
            if (isTransactionTooLargeThrowable(t)) {
                ClipboardWriteResult.TooLarge("Payload exceeds Android clipboard IPC limit. Use Export JSON instead.")
            } else {
                ClipboardWriteResult.Error("Failed to copy to clipboard: ${t.message ?: t.javaClass.simpleName}")
            }
        }
    }

    /**
     * Reads clipboard safely off Main thread (or safely if called from UI) while handling:
     * - Null/empty clipboard
     * - Binary/image MIME items
     * - Text/JSON URI items
     * - TransactionTooLargeException & SecurityException
     */
    fun readClipboardText(context: Context): ClipboardReadResult {
        return try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                ?: return ClipboardReadResult.Error("Clipboard service unavailable.")

            if (!clipboard.hasPrimaryClip()) {
                return ClipboardReadResult.Empty
            }

            val clip = clipboard.primaryClip ?: return ClipboardReadResult.Empty
            if (clip.itemCount <= 0) {
                return ClipboardReadResult.Empty
            }

            val desc = clip.description
            val mimeTypes = if (desc != null) {
                (0 until desc.mimeTypeCount).map { desc.getMimeType(it) }
            } else {
                emptyList()
            }

            val item = clip.getItemAt(0) ?: return ClipboardReadResult.Empty

            // 1. Direct CharSequence text on ClipData.Item (most common path)
            val directText = item.text
            if (directText != null) {
                val raw = directText.toString()
                if (raw.isBlank()) return ClipboardReadResult.Empty
                val utf8Len = raw.length.coerceAtLeast(1)
                return ClipboardReadResult.Success(raw, utf8Len)
            }

            // 2. HTML fallback if present
            val htmlText = item.htmlText
            if (!htmlText.isNullOrBlank()) {
                return ClipboardReadResult.Success(htmlText, htmlText.length)
            }

            // 3. Reject explicit binary media MIME clips (images/videos/audio) before coercion
            if (mimeTypes.isNotEmpty() && mimeTypes.all { isExplicitBinaryMime(it) }) {
                return ClipboardReadResult.NonText(mimeTypes)
            }

            // 4. Content URI item handling (e.g. file managers or shared text URI on clipboard)
            val clipUri = item.uri
            if (clipUri != null) {
                return readTextFromClipUri(context, clipUri, mimeTypes)
            }

            // 5. Final safe coerceToText fallback for text/* / uri-list clips
            if (mimeTypes.isEmpty() || mimeTypes.any { isSupportedTextMime(it) }) {
                val coerced = item.coerceToText(context)?.toString()
                if (!coerced.isNullOrBlank()) {
                    return ClipboardReadResult.Success(coerced, coerced.length)
                }
                return ClipboardReadResult.Empty
            }

            ClipboardReadResult.NonText(mimeTypes)
        } catch (_: TransactionTooLargeException) {
            ClipboardReadResult.TooLarge("Clipboard payload is too large for Android IPC. Save to a .json file and use Import instead.")
        } catch (se: SecurityException) {
            ClipboardReadResult.Error("Clipboard access denied: ${se.message ?: "URI/Clipboard permission restricted"}")
        } catch (t: Throwable) {
            if (isTransactionTooLargeThrowable(t)) {
                ClipboardReadResult.TooLarge("Clipboard payload is too large for Android IPC. Use Import instead.")
            } else {
                ClipboardReadResult.Error("Failed to read clipboard: ${t.message ?: t.javaClass.simpleName}")
            }
        }
    }

    private fun readTextFromClipUri(
        context: Context,
        uri: Uri,
        clipMimes: List<String>
    ): ClipboardReadResult {
        val resolvedMime = runCatching { context.contentResolver.getType(uri) }.getOrNull()
        if (isExplicitBinaryMime(resolvedMime)) {
            return ClipboardReadResult.NonText(listOfNotNull(resolvedMime) + clipMimes)
        }
        return try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: return ClipboardReadResult.NonText(listOfNotNull(resolvedMime) + clipMimes)
            stream.use { input ->
                val reader = InputStreamReader(input, Charsets.UTF_8)
                val sb = StringBuilder(4096)
                val buf = CharArray(8192)
                var totalChars = 0
                while (true) {
                    val n = reader.read(buf)
                    if (n < 0) break
                    totalChars += n
                    if (totalChars > MAX_URI_CLIP_READ_BYTES) {
                        return ClipboardReadResult.TooLarge("Clipboard URI file exceeds 2.5 MB. Please use the Import button instead.")
                    }
                    sb.appendRange(buf, 0, n)
                }
                val text = sb.toString()
                if (text.isBlank()) ClipboardReadResult.Empty
                else ClipboardReadResult.Success(text, text.length)
            }
        } catch (se: SecurityException) {
            ClipboardReadResult.Error("Cannot read clipboard URI: permission expired. Use Import instead.")
        } catch (t: Throwable) {
            ClipboardReadResult.Error("Cannot read clipboard URI: ${t.message ?: t.javaClass.simpleName}")
        }
    }

    private fun isTransactionTooLargeThrowable(t: Throwable?): Boolean {
        var cur: Throwable? = t
        var depth = 0
        while (cur != null && depth < 8) {
            if (cur is TransactionTooLargeException) return true
            if (cur.message?.contains("TransactionTooLarge", ignoreCase = true) == true) return true
            cur = cur.cause
            depth++
        }
        return false
    }
}
