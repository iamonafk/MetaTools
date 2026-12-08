package com.example.data.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.provider.OpenableColumns
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.model.PhotoTransformConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class ImportedPhotoResult(
    val internalPath: String,
    val displayName: String,
    val widthPx: Int,
    val heightPx: Int
)

/**
 * Memory-aware LruCache and background decoder for Custom Photo Themes.
 * Guarantees zero main-thread decoding and prevents OOM spikes on huge photos.
 */
object ThemeBitmapCache {

    private const val PHOTOS_DIR = "theme_photos"
    private var maxCacheKb: Int = 24 * 1024

    @Volatile
    var lastDecodeMs: Long = 0L
        private set

    @Volatile
    var lastDecodeError: String? = null
        private set

    private var cache: LruCache<String, ImageBitmap> = createCache(maxCacheKb)

    private fun createCache(limitKb: Int): LruCache<String, ImageBitmap> {
        val safeKb = limitKb.coerceIn(4096, 65536)
        return object : LruCache<String, ImageBitmap>(safeKb) {
            override fun sizeOf(key: String, value: ImageBitmap): Int {
                val bytes = value.width.toLong() * value.height.toLong() * 4L
                return max(1, (bytes / 1024L).toInt())
            }
        }
    }

    @Synchronized
    fun updateCacheLimitMb(limitMb: Int) {
        val newKb = limitMb.coerceIn(4, 64) * 1024
        if (newKb != maxCacheKb) {
            maxCacheKb = newKb
            cache.evictAll()
            cache = createCache(newKb)
        }
    }

    fun cacheStats(): Triple<Int, Int, Int> {
        return Triple(cache.snapshot().size, cache.size(), maxCacheKb)
    }

    fun clearAll() {
        cache.evictAll()
    }

    fun evictPath(path: String) {
        val keys = cache.snapshot().keys.filter { it.startsWith("$path|") }
        keys.forEach { cache.remove(it) }
    }

    fun buildCacheKey(config: PhotoTransformConfig, reqMaxPx: Int, effectiveBlur: Float): String {
        return listOf(
            config.internalFilePath.orEmpty(),
            reqMaxPx,
            config.rotationDegrees,
            (config.cropLeft * 100).roundToInt(),
            (config.cropTop * 100).roundToInt(),
            (config.cropRight * 100).roundToInt(),
            (config.cropBottom * 100).roundToInt(),
            (config.brightness * 100).roundToInt(),
            (config.contrast * 100).roundToInt(),
            (effectiveBlur * 10).roundToInt()
        ).joinToString("|")
    }

    /**
     * Copies a user-picked image into app-private filesDir so it survives restarts without needing
     * persistent external storage permissions.
     */
    suspend fun importPhotoFromUri(
        context: Context,
        uri: Uri,
        maxFileSizeMb: Int = 15
    ): Result<ImportedPhotoResult> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val displayName = queryName(context, uri) ?: "custom_bg.jpg"
            val dir = File(context.filesDir, PHOTOS_DIR).apply { if (!exists()) mkdirs() }
            val ext = displayName.substringAfterLast('.', "jpg").lowercase()
                .let { if (it in setOf("jpg", "jpeg", "png", "webp")) it else "jpg" }
            val destFile = File(dir, "bg_${UUID.randomUUID().toString().take(8)}.$ext")

            val maxBytes = maxFileSizeMb.coerceIn(2, 50) * 1024L * 1024L
            var copiedBytes = 0L
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        copiedBytes += read
                        if (copiedBytes > maxBytes) {
                            throw IllegalArgumentException("Image exceeds ${maxFileSizeMb}MB safety cap")
                        }
                        output.write(buffer, 0, read)
                    }
                }
            } ?: throw IllegalStateException("Unable to open selected image")

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(destFile.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                destFile.delete()
                throw IllegalArgumentException("Unsupported or corrupted image format")
            }

            ImportedPhotoResult(
                internalPath = destFile.absolutePath,
                displayName = displayName,
                widthPx = bounds.outWidth,
                heightPx = bounds.outHeight
            )
        }.onFailure { err ->
            lastDecodeError = err.message
        }
    }

    fun deletePhotoFileIfInternal(context: Context, path: String?) {
        if (path.isNullOrBlank()) return
        runCatching {
            val photosRoot = File(context.filesDir, PHOTOS_DIR).canonicalPath
            val target = File(path)
            if (target.canonicalPath.startsWith(photosRoot) && target.exists()) {
                target.delete()
            }
            evictPath(path)
        }
    }

    suspend fun loadTransformedBitmap(
        config: PhotoTransformConfig,
        reqMaxDimPx: Int,
        effectiveBlurRadius: Float
    ): ImageBitmap? = withContext(Dispatchers.IO) {
        val path = config.internalFilePath ?: return@withContext null
        val file = File(path)
        if (!file.exists() || !file.isFile) {
            lastDecodeError = "Photo file no longer exists"
            return@withContext null
        }

        val clampedDim = reqMaxDimPx.coerceIn(256, 2048)
        val clampedBlur = effectiveBlurRadius.coerceIn(0f, 25f)
        val key = buildCacheKey(config, clampedDim, clampedBlur)
        cache.get(key)?.let { return@withContext it }

        val startedAt = System.currentTimeMillis()
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                lastDecodeError = "Corrupted image bounds"
                return@withContext null
            }

            val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, clampedDim, clampedDim)
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = BitmapFactory.decodeFile(path, decodeOpts) ?: run {
                lastDecodeError = "Failed to decode bitmap"
                return@withContext null
            }

            val croppedAndRotated = applyCropAndRotation(raw, config)
            if (croppedAndRotated !== raw) raw.recycle()

            val colorAdjusted = applyBrightnessContrast(croppedAndRotated, config.brightness, config.contrast)
            if (colorAdjusted !== croppedAndRotated) croppedAndRotated.recycle()

            val finalBitmap = if (clampedBlur >= 1.0f) {
                val blurred = fastDownsampledBlur(colorAdjusted, clampedBlur)
                if (blurred !== colorAdjusted) colorAdjusted.recycle()
                blurred
            } else {
                colorAdjusted
            }

            val imageBitmap = finalBitmap.asImageBitmap()
            cache.put(key, imageBitmap)
            lastDecodeMs = System.currentTimeMillis() - startedAt
            lastDecodeError = null
            imageBitmap
        } catch (t: Throwable) {
            lastDecodeError = t.message ?: "Bitmap decode error"
            null
        }
    }

    internal fun computeInSampleSize(srcW: Int, srcH: Int, reqW: Int, reqH: Int): Int {
        var inSampleSize = 1
        if (srcH > reqH || srcW > reqW) {
            val halfH = srcH / 2
            val halfW = srcW / 2
            while ((halfH / inSampleSize) >= reqH && (halfW / inSampleSize) >= reqW) {
                inSampleSize *= 2
            }
        }
        return max(1, inSampleSize)
    }

    private fun applyCropAndRotation(src: Bitmap, config: PhotoTransformConfig): Bitmap {
        val left = (config.cropLeft.coerceIn(0f, 0.9f) * src.width).toInt()
        val top = (config.cropTop.coerceIn(0f, 0.9f) * src.height).toInt()
        val right = (config.cropRight.coerceIn(0.1f, 1.0f) * src.width).toInt().coerceAtLeast(left + 1)
        val bottom = (config.cropBottom.coerceIn(0.1f, 1.0f) * src.height).toInt().coerceAtLeast(top + 1)
        val cropW = (right - left).coerceIn(1, src.width - left)
        val cropH = (bottom - top).coerceIn(1, src.height - top)

        val needsCrop = left > 0 || top > 0 || cropW < src.width || cropH < src.height
        val needsRotate = (config.rotationDegrees % 360) != 0
        if (!needsCrop && !needsRotate) return src

        val matrix = Matrix()
        if (needsRotate) {
            matrix.postRotate((config.rotationDegrees % 360).toFloat())
        }
        return Bitmap.createBitmap(src, left, top, cropW, cropH, matrix, true)
    }

    private fun applyBrightnessContrast(src: Bitmap, brightness: Float, contrast: Float): Bitmap {
        val b = brightness.coerceIn(-0.5f, 0.5f)
        val c = contrast.coerceIn(0.5f, 2.0f)
        if (kotlin.math.abs(b) < 0.01f && kotlin.math.abs(c - 1.0f) < 0.01f) return src

        val translate = (-0.5f * c + 0.5f + b) * 255f
        val cm = ColorMatrix(
            floatArrayOf(
                c, 0f, 0f, 0f, translate,
                0f, c, 0f, 0f, translate,
                0f, 0f, c, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(cm)
        }
        canvas.drawBitmap(src, 0f, 0f, paint)
        return out
    }

    /**
     * Fast box/stack-approximated blur on a bounded downscaled canvas for universal API 24+
     * support and instant frame rendering without main-thread stalls.
     */
    private fun fastDownsampledBlur(src: Bitmap, radius: Float): Bitmap {
        val scaleFactor = if (max(src.width, src.height) > 360) 0.28f else 0.5f
        val w = max(16, (src.width * scaleFactor).roundToInt())
        val h = max(16, (src.height * scaleFactor).roundToInt())
        val small = Bitmap.createScaledBitmap(src, w, h, true)
        val r = (radius * scaleFactor).roundToInt().coerceIn(1, 14)
        stackBlurInPlace(small, r)
        return small
    }

    private fun stackBlurInPlace(bitmap: Bitmap, radius: Int) {
        val w = bitmap.width
        val h = bitmap.height
        val pix = IntArray(w * h)
        bitmap.getPixels(pix, 0, w, 0, 0, w, h)
        val wm = w - 1
        val hm = h - 1
        val div = radius + radius + 1
        val r = IntArray(w * h)
        val g = IntArray(w * h)
        val b = IntArray(w * h)
        val vmin = IntArray(max(w, h))

        // Horizontal pass
        var yw = 0
        for (y in 0 until h) {
            var rSum = 0
            var gSum = 0
            var bSum = 0
            for (i in -radius..radius) {
                val p = pix[yw + min(wm, max(i, 0))]
                rSum += (p shr 16) and 0xFF
                gSum += (p shr 8) and 0xFF
                bSum += p and 0xFF
            }
            for (x in 0 until w) {
                val idx = yw + x
                r[idx] = rSum / div
                g[idx] = gSum / div
                b[idx] = bSum / div
                val pNext = pix[yw + min(wm, x + radius + 1)]
                val pPrev = pix[yw + max(0, x - radius)]
                rSum += ((pNext shr 16) and 0xFF) - ((pPrev shr 16) and 0xFF)
                gSum += ((pNext shr 8) and 0xFF) - ((pPrev shr 8) and 0xFF)
                bSum += (pNext and 0xFF) - (pPrev and 0xFF)
            }
            yw += w
        }

        // Vertical pass
        for (x in 0 until w) {
            var rSum = 0
            var gSum = 0
            var bSum = 0
            for (i in -radius..radius) {
                val yi = max(0, min(hm, i)) * w + x
                rSum += r[yi]
                gSum += g[yi]
                bSum += b[yi]
            }
            for (y in 0 until h) {
                val idx = y * w + x
                val alpha = (pix[idx] ushr 24) and 0xFF
                pix[idx] = (alpha shl 24) or ((rSum / div) shl 16) or ((gSum / div) shl 8) or (bSum / div)
                val yiNext = min(hm, y + radius + 1) * w + x
                val yiPrev = max(0, y - radius) * w + x
                rSum += r[yiNext] - r[yiPrev]
                gSum += g[yiNext] - g[yiPrev]
                bSum += b[yiNext] - b[yiPrev]
            }
            vmin[x] = 0
        }
        bitmap.setPixels(pix, 0, w, 0, 0, w, h)
    }

    private fun queryName(context: Context, uri: Uri): String? {
        if (uri.scheme == "content") {
            runCatching {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) return cursor.getString(idx)
                    }
                }
            }
        }
        return uri.path?.substringAfterLast('/')
    }
}
