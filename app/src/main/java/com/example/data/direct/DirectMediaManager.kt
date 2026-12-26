package com.example.data.direct

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.model.MediaQuality
import com.example.model.MessageType
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToLong

data class LocalMediaPayload(
    val localFilePath: String,
    val thumbFilePath: String,
    val mimeType: String,
    val fileName: String,
    val sizeBytes: Long,
    val durationMs: Long = 0L,
    val storageNote: String = ""
)

object DirectMediaManager {
    private val ALLOWED_IMAGE_MIMES = setOf("image/jpeg", "image/jpg", "image/png", "image/webp", "image/gif")
    private val ALLOWED_VIDEO_MIMES = setOf("video/mp4", "video/3gpp", "video/webm", "video/quicktime")

    fun mediaDir(context: Context): File = File(context.filesDir, "direct_media").apply { mkdirs() }
    fun voiceDir(context: Context): File = File(context.filesDir, "direct_voice").apply { mkdirs() }
    fun avatarsDir(context: Context): File = File(context.filesDir, "direct_avatars").apply { mkdirs() }
    fun thumbsDir(context: Context): File = File(context.filesDir, "direct_thumbs").apply { mkdirs() }
    fun backupsDir(context: Context): File = File(context.filesDir, "direct_backups").apply { mkdirs() }
    fun cacheMediaDir(context: Context): File = File(context.cacheDir, "direct_cache").apply { mkdirs() }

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
        if (quality == MediaQuality.ORIGINAL) return originalBytes
        return when (type) {
            MessageType.PHOTO -> (originalBytes * quality.sizeRatio).roundToLong().coerceAtLeast(8_000L)
            MessageType.VIDEO -> (originalBytes * quality.sizeRatio).roundToLong().coerceAtLeast(48_000L)
            else -> originalBytes
        }
    }

    fun formatBytes(bytes: Long): String = when {
        bytes >= 1_073_741_824L -> String.format("%.2f GB", bytes / 1_073_741_824.0)
        bytes >= 1_048_576L -> String.format("%.1f MB", bytes / 1_048_576.0)
        bytes >= 1_024L -> String.format("%.0f KB", bytes / 1_024.0)
        else -> "$bytes B"
    }

    /**
     * Stores an image in app-private storage.
     * - MediaQuality.ORIGINAL preserves the EXACT original bytes unmodified!
     * - HD / Standard / Data Saver resize and JPEG-compress safely for compact local storage.
     */
    fun saveImageFromUri(
        context: Context,
        uri: Uri,
        fileName: String,
        mimeType: String,
        quality: MediaQuality,
        avatarMode: Boolean = false
    ): Result<LocalMediaPayload> = runCatching {
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Could not read selected image.")
        val targetDir = if (avatarMode) avatarsDir(context) else mediaDir(context)

        if (!avatarMode && quality == MediaQuality.ORIGINAL) {
            val ext = extensionForMime(mimeType, fileName, "jpg")
            val dest = File(targetDir, "img_orig_${UUID.randomUUID()}.$ext")
            dest.writeBytes(rawBytes)
            val thumbPath = createImageThumbnail(context, rawBytes)
            return@runCatching LocalMediaPayload(
                localFilePath = dest.absolutePath,
                thumbFilePath = thumbPath,
                mimeType = mimeType.ifBlank { "image/jpeg" },
                fileName = fileName,
                sizeBytes = dest.length(),
                storageNote = "Saved unmodified original bytes locally."
            )
        }

        val maxDim = if (avatarMode) 512 else quality.maxDimensionPx
        val jpegQ = if (avatarMode) 86 else quality.jpegQuality
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        val longest = max(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        var sample = 1
        while (longest / sample > maxDim * 2) sample *= 2
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: error("Unsupported image format.")
        val scaled = scaleBitmap(decoded, maxDim)
        val compressed = compressJpeg(scaled, jpegQ)

        val dest = File(targetDir, if (avatarMode) "avatar_${UUID.randomUUID()}.jpg" else "img_${UUID.randomUUID()}.jpg")
        dest.writeBytes(compressed)

        val thumbPath = if (avatarMode) dest.absolutePath else createImageThumbnailFromBitmap(context, scaled)
        if (scaled !== decoded) scaled.recycle()
        decoded.recycle()

        LocalMediaPayload(
            localFilePath = dest.absolutePath,
            thumbFilePath = thumbPath,
            mimeType = "image/jpeg",
            fileName = fileName,
            sizeBytes = dest.length(),
            storageNote = ""
        )
    }

    /**
     * Copies a selected video into app-private storage with real local thumbnail extraction.
     * No artificial Firestore 560 KB size cap!
     */
    fun saveVideoFromUri(
        context: Context,
        uri: Uri,
        fileName: String,
        mimeType: String,
        originalSizeBytes: Long,
        quality: MediaQuality
    ): Result<LocalMediaPayload> = runCatching {
        val ext = extensionForMime(mimeType, fileName, "mp4")
        val dest = File(mediaDir(context), "vid_${UUID.randomUUID()}.$ext")
        val copied = context.contentResolver.openInputStream(uri)?.use { input ->
            dest.outputStream().use { out -> input.copyTo(out) }
        } ?: originalSizeBytes

        var durationMs = 0L
        var thumbPath = ""
        runCatching {
            val retriever = MediaMetadataRetriever()
            retriever.setDataSource(dest.absolutePath)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val frame = retriever.getFrameAtTime(0L)
            if (frame != null) {
                thumbPath = createImageThumbnailFromBitmap(context, frame)
                frame.recycle()
            }
            retriever.release()
        }

        val note = if (quality == MediaQuality.ORIGINAL) {
            "Original video file preserved locally."
        } else {
            "Saved locally (${quality.label} selected; Android preserves source video container without re-encoding)."
        }

        LocalMediaPayload(
            localFilePath = dest.absolutePath,
            thumbFilePath = thumbPath,
            mimeType = mimeType.ifBlank { "video/mp4" },
            fileName = fileName,
            sizeBytes = if (dest.exists()) dest.length() else copied,
            durationMs = durationMs,
            storageNote = note
        )
    }

    fun decodeFileBitmap(path: String, maxDim: Int = 1280): Bitmap? {
        if (path.isBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val longest = max(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            var sample = 1
            while (longest / sample > maxDim * 2) sample *= 2
            BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
        }.getOrNull()
    }

    fun shareLocalFile(context: Context, localPath: String, mimeType: String, title: String = "Share media"): Result<Unit> = runCatching {
        val file = File(localPath)
        require(file.exists()) { "Local file not found on this device." }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType.ifBlank { "application/octet-stream" }
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun openLocalVideoExternal(context: Context, localPath: String, mimeType: String): Result<Unit> = runCatching {
        val file = File(localPath)
        require(file.exists()) { "Video file not found on this device." }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType.ifBlank { "video/mp4" })
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun deleteFileSafely(path: String): Boolean {
        if (path.isBlank()) return false
        return runCatching { File(path).takeIf { it.exists() }?.delete() ?: false }.getOrDefault(false)
    }

    fun folderSizeBytes(dir: File): Long =
        if (!dir.exists()) 0L else dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    fun calculateMediaBytes(context: Context): Long =
        folderSizeBytes(mediaDir(context))

    fun calculateVoiceBytes(context: Context): Long =
        folderSizeBytes(voiceDir(context))

    fun calculateCacheBytes(context: Context): Long =
        folderSizeBytes(thumbsDir(context)) + folderSizeBytes(cacheMediaDir(context))

    fun calculateTotalDirectFilesBytes(context: Context): Long =
        calculateMediaBytes(context) + calculateVoiceBytes(context) + calculateCacheBytes(context)

    fun clearLocalCacheOnly(context: Context): Long {
        val before = calculateCacheBytes(context)
        thumbsDir(context).listFiles()?.forEach { it.delete() }
        cacheMediaDir(context).listFiles()?.forEach { it.delete() }
        return before
    }

    private fun createImageThumbnail(context: Context, rawBytes: ByteArray): String = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        val longest = max(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        var sample = 1
        while (longest / sample > 480) sample *= 2
        val bmp = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return ""
        val path = createImageThumbnailFromBitmap(context, bmp)
        bmp.recycle()
        path
    }.getOrDefault("")

    private fun createImageThumbnailFromBitmap(context: Context, source: Bitmap): String = runCatching {
        val thumb = scaleBitmap(source, 260)
        val dest = File(thumbsDir(context), "thumb_${UUID.randomUUID()}.jpg")
        dest.writeBytes(compressJpeg(thumb, 65))
        if (thumb !== source) thumb.recycle()
        dest.absolutePath
    }.getOrDefault("")

    private fun extensionForMime(mime: String, fileName: String, fallback: String): String {
        val fromName = fileName.substringAfterLast('.', "").lowercase().filter { it.isLetterOrDigit() }
        if (fromName.length in 2..5) return fromName
        return when (mime.lowercase()) {
            "image/png" -> "png"
            "image/webp" -> "webp"
            "image/gif" -> "gif"
            "video/webm" -> "webm"
            "video/3gpp" -> "3gp"
            "video/quicktime" -> "mov"
            else -> fallback
        }
    }

    private fun scaleBitmap(source: Bitmap, maxDim: Int): Bitmap {
        val w = source.width
        val h = source.height
        val longest = max(w, h)
        if (longest <= maxDim) return source
        val ratio = maxDim.toFloat() / longest.toFloat()
        return Bitmap.createScaledBitmap(
            source,
            (w * ratio).toInt().coerceAtLeast(1),
            (h * ratio).toInt().coerceAtLeast(1),
            true
        )
    }

    private fun compressJpeg(bitmap: Bitmap, quality: Int): ByteArray {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(20, 100), out)
        return out.toByteArray()
    }
}
