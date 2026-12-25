package com.example.data.direct

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import androidx.core.content.FileProvider
import com.example.model.MediaQuality
import com.example.model.MessageType
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToLong

data class EncodedMediaPayload(
    val mediaBase64: String,
    val thumbBase64: String,
    val mimeType: String,
    val fileName: String,
    val sizeBytes: Long,
    val storageNote: String
)

object DirectMediaManager {
    private const val MAX_INLINE_BYTES = 560_000 // keeps base64 safely below Firestore 1 MiB limit
    private const val MAX_AVATAR_BYTES = 160_000

    private val ALLOWED_IMAGE_MIMES = setOf("image/jpeg", "image/jpg", "image/png", "image/webp")
    private val ALLOWED_VIDEO_MIMES = setOf("video/mp4", "video/3gpp", "video/webm", "video/quicktime")

    fun mediaDir(context: Context): File = File(context.filesDir, "direct_media").apply { mkdirs() }

    fun queryMetadata(context: Context, uri: Uri): Triple<String, String, Long> {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri) ?: "application/octet-stream"
        var name = "attachment_${System.currentTimeMillis()}"
        var size = 0L
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { name = it }
                        if (sizeIdx >= 0) size = cursor.getLong(sizeIdx).coerceAtLeast(0L)
                    }
                }
        }
        return Triple(name, mime, size)
    }

    fun inferMessageType(mimeType: String): MessageType = when {
        mimeType.startsWith("image/") -> MessageType.PHOTO
        mimeType.startsWith("video/") -> MessageType.VIDEO
        mimeType.startsWith("audio/") -> MessageType.VOICE
        else -> MessageType.PHOTO
    }

    fun isValidMediaMime(mimeType: String, type: MessageType): Boolean = when (type) {
        MessageType.PHOTO -> mimeType.lowercase() in ALLOWED_IMAGE_MIMES || mimeType.startsWith("image/")
        MessageType.VIDEO -> mimeType.lowercase() in ALLOWED_VIDEO_MIMES || mimeType.startsWith("video/")
        MessageType.VOICE -> mimeType.startsWith("audio/")
        else -> true
    }

    fun estimateCompressedSizeBytes(originalBytes: Long, quality: MediaQuality, type: MessageType): Long {
        if (originalBytes <= 0L) return 0L
        return when (type) {
            MessageType.PHOTO -> (originalBytes * quality.sizeRatio).roundToLong().coerceAtLeast(12_000L)
            MessageType.VIDEO -> (originalBytes * quality.sizeRatio).roundToLong().coerceAtLeast(48_000L)
            else -> originalBytes
        }
    }

    fun formatBytes(bytes: Long): String {
        return when {
            bytes >= 1_048_576L -> String.format("%.1f MB", bytes / 1_048_576.0)
            bytes >= 1_024L -> String.format("%.0f KB", bytes / 1_024.0)
            else -> "$bytes B"
        }
    }

    fun encodeImageFromUri(
        context: Context,
        uri: Uri,
        fileName: String,
        quality: MediaQuality,
        avatarMode: Boolean = false
    ): Result<EncodedMediaPayload> = runCatching {
        val maxDim = if (avatarMode) 360 else quality.maxDimensionPx
        val targetMaxBytes = if (avatarMode) MAX_AVATAR_BYTES else MAX_INLINE_BYTES
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Could not read selected image.")
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        val longest = max(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        var sample = 1
        while (longest / sample > maxDim * 2) sample *= 2
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
            ?: error("Unsupported image format.")
        val scaled = scaleBitmap(decoded, maxDim)

        var jpegQ = if (avatarMode) 82 else quality.jpegQuality
        var compressed = compressJpeg(scaled, jpegQ)
        while (compressed.size > targetMaxBytes && jpegQ > 28) {
            jpegQ -= 10
            compressed = compressJpeg(scaled, jpegQ)
        }
        val thumbScaled = scaleBitmap(scaled, 180)
        val thumbBytes = compressJpeg(thumbScaled, 48)

        // Cache locally for instant viewing & sharing
        val cached = File(mediaDir(context), "img_${UUID.randomUUID()}.jpg")
        cached.writeBytes(compressed)

        val finalBase64 = if (compressed.size <= targetMaxBytes) {
            Base64.encodeToString(compressed, Base64.NO_WRAP)
        } else ""
        val note = if (finalBase64.isEmpty()) {
            "Compressed copy exceeds inline Firestore transfer limit (${formatBytes(targetMaxBytes.toLong())}). Saved locally; connect Firebase Storage for larger files."
        } else if (quality == MediaQuality.ORIGINAL && compressed.size < rawBytes.size) {
            "Optimized to ${formatBytes(compressed.size.toLong())} for cross-device inline delivery."
        } else {
            ""
        }

        if (thumbScaled !== scaled) thumbScaled.recycle()
        if (scaled !== decoded) scaled.recycle()
        decoded.recycle()

        EncodedMediaPayload(
            mediaBase64 = finalBase64,
            thumbBase64 = Base64.encodeToString(thumbBytes, Base64.NO_WRAP),
            mimeType = "image/jpeg",
            fileName = fileName,
            sizeBytes = compressed.size.toLong(),
            storageNote = note
        )
    }

    fun prepareVideoPayload(
        context: Context,
        uri: Uri,
        fileName: String,
        mimeType: String,
        originalSizeBytes: Long,
        quality: MediaQuality
    ): Result<EncodedMediaPayload> = runCatching {
        val localFile = File(mediaDir(context), "vid_${UUID.randomUUID()}.mp4")
        val copiedBytes = context.contentResolver.openInputStream(uri)?.use { input ->
            localFile.outputStream().use { out -> input.copyTo(out) }
        } ?: originalSizeBytes

        val finalBase64 = if (localFile.exists() && localFile.length() in 1L..MAX_INLINE_BYTES.toLong()) {
            Base64.encodeToString(localFile.readBytes(), Base64.NO_WRAP)
        } else ""

        val note = if (finalBase64.isEmpty()) {
            "Video (${formatBytes(copiedBytes)}) exceeds inline Firestore limit (~560 KB). Stored locally for preview; enable Firebase Storage in Console for full cross-device video delivery."
        } else ""

        EncodedMediaPayload(
            mediaBase64 = finalBase64,
            thumbBase64 = "",
            mimeType = mimeType.ifBlank { "video/mp4" },
            fileName = fileName,
            sizeBytes = copiedBytes,
            storageNote = note
        )
    }

    fun decodeBase64Bitmap(base64: String): Bitmap? {
        if (base64.isBlank()) return null
        return runCatching {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }

    fun shareMediaBase64(context: Context, fileName: String, mimeType: String, base64: String): Result<Unit> = runCatching {
        require(base64.isNotBlank()) { "No transferable media bytes attached to this message." }
        val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "direct_media" }
        val outFile = File(mediaDir(context), "share_$safeName")
        outFile.writeBytes(Base64.decode(base64, Base64.DEFAULT))
        val contentUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType.ifBlank { "application/octet-stream" }
            putExtra(Intent.EXTRA_STREAM, contentUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share media").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun calculateCacheSizeBytes(context: Context): Long {
        val m = mediaDir(context).walkTopDown().filter { it.isFile }.sumOf { it.length() }
        val v = File(context.filesDir, "direct_voice").takeIf { it.exists() }
            ?.walkTopDown()?.filter { it.isFile }?.sumOf { it.length() } ?: 0L
        return m + v
    }

    fun clearLocalMediaCache(context: Context): Long {
        val before = calculateCacheSizeBytes(context)
        mediaDir(context).listFiles()?.forEach { it.delete() }
        File(context.filesDir, "direct_voice").listFiles()?.forEach { it.delete() }
        return before
    }

    private fun scaleBitmap(source: Bitmap, maxDim: Int): Bitmap {
        val w = source.width
        val h = source.height
        val longest = max(w, h)
        if (longest <= maxDim) return source
        val ratio = maxDim.toFloat() / longest.toFloat()
        val nw = (w * ratio).toInt().coerceAtLeast(1)
        val nh = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, nw, nh, true)
    }

    private fun compressJpeg(bitmap: Bitmap, quality: Int): ByteArray {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(20, 100), out)
        return out.toByteArray()
    }
}
