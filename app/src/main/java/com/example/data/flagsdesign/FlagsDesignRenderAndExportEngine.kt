package com.example.data.flagsdesign

import android.content.ContentValues
import android.content.Context
import android.graphics.*
import android.media.MediaCodecList
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.LruCache
import androidx.core.content.FileProvider
import com.example.model.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import kotlin.coroutines.coroutineContext
import kotlin.math.*

/**
 * High-resolution off-main-thread rendering and export engine for MetaTools Flags Design.
 *
 * Always renders directly from original image URIs and the non-destructive [FdProject]
 * model — never upscaling a low-resolution preview bitmap on export.
 * Supports:
 * - Solid, Multi-stop Gradient (Linear/Radial/Sweep), Gallery Photo, Built-in Patterns
 * - All 34 vector cutout/mask shapes via [FlagsDesignShapeEngine]
 * - Shape-hugging borders across all 12 border styles (Solid, Dashed, Dotted, Double,
 *   Gradient, Neon, Glow, Soft, Shadow, Inner, Outer, Multi-Color)
 * - Rich multiline text (custom TTF/OTF, gradient fill, pill bg, border, shadow, glow, outline, curve)
 * - All 18 vector graphic elements
 * - All 13 brush types (including real PorterDuff.Mode.CLEAR eraser, neon/glow, calligraphy, pixel)
 * - Full ColorMatrix image adjustments + fast stack blur + vignette + subtle grain + overlay tint
 * - OOM-safe fallback scaling & real MediaStore / SAF / FileProvider / PdfDocument export
 */
object FlagsDesignRenderAndExportEngine {

    private val previewBitmapCache = object : LruCache<String, Bitmap>(28 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    private val customTypefaceCache = mutableMapOf<String, Typeface>()

    data class ExportResult(
        val format: FdExportFormat,
        val widthPx: Int,
        val heightPx: Int,
        val sizeBytes: Long,
        val uriString: String? = null,
        val displayPath: String = "",
        val file: File? = null
    )

    fun clearPreviewCache() {
        previewBitmapCache.evictAll()
    }

    /**
     * Checks honestly whether this device provides a genuine HEIC/HEIF encoder.
     * Standard Android Bitmap.CompressFormat does not include HEIC encoding; we never
     * mislabel a JPEG/WebP file as .heic.
     */
    fun isHeicEncodingSupported(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        return runCatching {
            MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.any { info ->
                info.isEncoder && info.supportedTypes.any { t ->
                    t.equals("image/vnd.android.heic", ignoreCase = true) ||
                        t.equals("image/heic", ignoreCase = true) ||
                        t.equals("image/heif", ignoreCase = true)
                }
            }
        }.getOrDefault(false)
    }

    fun resolveTypeface(fontId: String, customFonts: List<FdFontDescriptor>, bold: Boolean, italic: Boolean): Typeface {
        val style = when {
            bold && italic -> Typeface.BOLD_ITALIC
            bold -> Typeface.BOLD
            italic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        val custom = customFonts.firstOrNull { it.id == fontId }
        if (custom?.customFilePath != null) {
            val base = customTypefaceCache.getOrPut(custom.customFilePath) {
                runCatching { Typeface.createFromFile(File(custom.customFilePath)) }
                    .getOrDefault(Typeface.SANS_SERIF)
            }
            return Typeface.create(base, style)
        }
        val desc = FlagsDesignCatalog.builtInFonts.firstOrNull { it.id == fontId }
        val effectiveStyle = when {
            (bold || desc?.forceBold == true) && (italic || desc?.forceItalic == true) -> Typeface.BOLD_ITALIC
            bold || desc?.forceBold == true -> Typeface.BOLD
            italic || desc?.forceItalic == true -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        return runCatching { Typeface.create(desc?.systemFamily ?: "sans-serif", effectiveStyle) }
            .getOrDefault(Typeface.create(Typeface.SANS_SERIF, effectiveStyle))
    }

    suspend fun loadBitmapSafely(
        context: Context,
        uriString: String?,
        maxSidePx: Int,
        useCache: Boolean = true
    ): Bitmap? = withContext(Dispatchers.IO) {
        if (uriString.isNullOrBlank()) return@withContext null
        val key = "$uriString@$maxSidePx"
        if (useCache) {
            previewBitmapCache.get(key)?.takeIf { !it.isRecycled }?.let { return@withContext it }
        }
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return@withContext null
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            openStreamForUri(context, uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

            var sample = 1
            val longest = max(bounds.outWidth, bounds.outHeight)
            while (longest / (sample * 2) >= maxSidePx) {
                sample *= 2
            }

            var attemptSample = sample
            repeat(3) {
                try {
                    val opts = BitmapFactory.Options().apply {
                        inSampleSize = attemptSample
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                    val decoded = openStreamForUri(context, uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                    if (decoded != null) {
                        if (useCache && maxSidePx <= 1280) previewBitmapCache.put(key, decoded)
                        return@withContext decoded
                    }
                } catch (_: OutOfMemoryError) {
                    attemptSample *= 2
                }
            }
            null
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private fun openStreamForUri(context: Context, uri: Uri) = when (uri.scheme?.lowercase()) {
        "file" -> uri.path?.let { File(it).takeIf(File::exists)?.inputStream() }
        null -> File(uri.toString()).takeIf(File::exists)?.inputStream()
        else -> runCatching { context.contentResolver.openInputStream(uri) }.getOrNull()
    }

    /**
     * Renders the complete project to a new ARGB_8888 [Bitmap] at exact target dimensions.
     */
    suspend fun renderProject(
        context: Context,
        project: FdProject,
        outWidth: Int,
        outHeight: Int,
        customFonts: List<FdFontDescriptor> = emptyList(),
        isPreview: Boolean = true,
        beforeCompareOriginal: Boolean = false,
        skipCheckerboardForTransparency: Boolean = false
    ): Bitmap = withContext(Dispatchers.Default) {
        val safeW = outWidth.coerceIn(64, 4096)
        val safeH = outHeight.coerceIn(64, 4096)
        val scale = min(safeW.toFloat() / 360f, safeH.toFloat() / 450f).coerceAtLeast(0.5f)
        val maxDecode = if (isPreview) max(safeW, safeH).coerceAtMost(1280) else max(safeW, safeH).coerceAtMost(3200)

        val bitmap = try {
            Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        } catch (_: OutOfMemoryError) {
            Bitmap.createBitmap((safeW * 0.7f).toInt().coerceAtLeast(64), (safeH * 0.7f).toInt().coerceAtLeast(64), Bitmap.Config.ARGB_8888)
        }
        val w = bitmap.width.toFloat()
        val h = bitmap.height.toFloat()
        val canvas = Canvas(bitmap)

        // 1. Background
        if (project.canvas.transparentBackground) {
            canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
            if (!skipCheckerboardForTransparency) {
                drawCheckerboard(canvas, w, h, (14f * scale).coerceAtLeast(8f))
            }
        } else {
            val bgBitmap = if (project.background.type == FdBackgroundType.GALLERY && project.background.imageUri != null) {
                loadBitmapSafely(context, project.background.imageUri, maxDecode, useCache = isPreview)
            } else null
            drawBackground(
                canvas = canvas,
                w = w,
                h = h,
                bg = project.background,
                bgBitmap = bgBitmap,
                ignoreAdjustments = beforeCompareOriginal
            )
        }

        coroutineContext.ensureActive()

        // 2. Layers in z-order (bottom -> top)
        project.layers.forEach { layer ->
            coroutineContext.ensureActive()
            if (!layer.visible || layer.opacity <= 0.005f) return@forEach

            when (layer.type) {
                FdLayerType.IMAGE_OVERLAY -> {
                    val img = loadBitmapSafely(context, layer.imageUri, maxDecode, useCache = isPreview)
                    drawImageOverlayLayer(canvas, w, h, layer, img, scale, beforeCompareOriginal)
                }
                FdLayerType.TEXT -> {
                    drawTextLayer(canvas, w, h, layer, customFonts, scale)
                }
                FdLayerType.SHAPE_ELEMENT -> {
                    drawShapeElementLayer(canvas, w, h, layer, scale)
                }
                FdLayerType.DRAWING -> {
                    drawDrawingLayer(canvas, w, h, layer, scale)
                }
            }
        }

        bitmap
    }

    private fun drawCheckerboard(canvas: Canvas, w: Float, h: Float, cell: Float) {
        val light = Paint().apply { color = Color.rgb(226, 232, 240) }
        val dark = Paint().apply { color = Color.rgb(190, 200, 212) }
        var row = 0
        var y = 0f
        while (y < h) {
            var col = 0
            var x = 0f
            while (x < w) {
                val p = if ((row + col) % 2 == 0) light else dark
                canvas.drawRect(x, y, min(x + cell, w), min(y + cell, h), p)
                x += cell
                col++
            }
            y += cell
            row++
        }
    }

    private fun drawBackground(
        canvas: Canvas,
        w: Float,
        h: Float,
        bg: FdBackgroundState,
        bgBitmap: Bitmap?,
        ignoreAdjustments: Boolean
    ) {
        val alphaPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            alpha = (bg.opacity.coerceIn(0f, 1f) * 255).toInt()
        }
        val adj = if (ignoreAdjustments) FdImageAdjustments() else bg.adjustments
        if (!adj.isDefault) {
            alphaPaint.colorFilter = ColorMatrixColorFilter(buildColorMatrix(adj))
        }

        val drawLayer: (Canvas) -> Unit = { c ->
            when (bg.type) {
                FdBackgroundType.SOLID -> {
                    c.drawColor(bg.solidColorHex.toInt())
                }
                FdBackgroundType.GRADIENT -> {
                    drawGradientRect(c, RectF(0f, 0f, w, h), bg, alphaPaint)
                }
                FdBackgroundType.BUILTIN -> {
                    c.drawColor(bg.solidColorHex.toInt())
                    drawBuiltInPattern(c, w, h, bg.builtInPatternId)
                }
                FdBackgroundType.GALLERY -> {
                    c.drawColor(bg.solidColorHex.toInt())
                    if (bgBitmap != null) {
                        val processed = applySpatialEffects(bgBitmap, adj)
                        c.save()
                        c.translate(w / 2f + bg.panX * w, h / 2f + bg.panY * h)
                        c.rotate(bg.rotationDeg)
                        c.scale(if (bg.flipH) -bg.zoom else bg.zoom, if (bg.flipV) -bg.zoom else bg.zoom)
                        val crop = bg.crop.normalized()
                        val src = Rect(
                            (crop.left * processed.width).toInt().coerceIn(0, processed.width - 1),
                            (crop.top * processed.height).toInt().coerceIn(0, processed.height - 1),
                            (crop.right * processed.width).toInt().coerceIn(1, processed.width),
                            (crop.bottom * processed.height).toInt().coerceIn(1, processed.height)
                        )
                        val srcW = src.width().toFloat().coerceAtLeast(1f)
                        val srcH = src.height().toFloat().coerceAtLeast(1f)
                        val dst = computeFittedRect(srcW, srcH, w, h, bg.fitMode)
                        dst.offset(-w / 2f, -h / 2f)
                        c.drawBitmap(processed, src, dst, alphaPaint)
                        c.restore()
                        if (processed !== bgBitmap) processed.recycle()
                    } else {
                        drawBuiltInPattern(c, w, h, bg.builtInPatternId)
                    }
                }
            }
            if (adj.overlayOpacity > 0.005f) {
                val ov = Paint().apply {
                    color = adj.overlayColorHex.toInt()
                    alpha = (adj.overlayOpacity.coerceIn(0f, 1f) * 255).toInt()
                }
                c.drawRect(0f, 0f, w, h, ov)
            }
            if (adj.vignette > 0.005f) drawVignette(c, RectF(0f, 0f, w, h), adj.vignette)
            if (adj.grain > 0.005f || adj.noise > 0.005f) {
                drawGrain(c, RectF(0f, 0f, w, h), max(adj.grain, adj.noise))
            }
        }

        if (bg.opacity < 0.999f || bg.type == FdBackgroundType.GALLERY) {
            val saved = canvas.saveLayer(0f, 0f, w, h, null)
            drawLayer(canvas)
            canvas.restoreToCount(saved)
        } else {
            drawLayer(canvas)
        }
    }

    private fun drawGradientRect(canvas: Canvas, rect: RectF, bg: FdBackgroundState, paint: Paint) {
        val stops = bg.gradientStops.sortedBy { it.position }.ifEmpty {
            listOf(FdGradientStop(0xFF0E141BL, 0f), FdGradientStop(0xFF0E2A22L, 1f))
        }
        val colors = stops.map { it.colorHex.toInt() }.toIntArray()
        val positions = stops.map { it.position.coerceIn(0f, 1f) }.toFloatArray()
        val w = rect.width()
        val h = rect.height()
        val cx = rect.left + bg.gradientCenterX.coerceIn(0f, 1f) * w
        val cy = rect.top + bg.gradientCenterY.coerceIn(0f, 1f) * h
        val shader = when (bg.gradientType) {
            FdGradientType.LINEAR -> {
                val rad = Math.toRadians(bg.gradientAngleDeg.toDouble())
                val dx = cos(rad).toFloat() * w * 0.65f
                val dy = sin(rad).toFloat() * h * 0.65f
                LinearGradient(cx - dx, cy - dy, cx + dx, cy + dy, colors, positions, Shader.TileMode.CLAMP)
            }
            FdGradientType.RADIAL -> {
                val radius = (max(w, h) * 0.72f * bg.gradientIntensity.coerceIn(0.2f, 2f)).coerceAtLeast(1f)
                RadialGradient(cx, cy, radius, colors, positions, Shader.TileMode.CLAMP)
            }
            FdGradientType.SWEEP -> {
                SweepGradient(cx, cy, colors, positions)
            }
        }
        val gp = Paint(paint).apply { this.shader = shader }
        canvas.drawRect(rect, gp)
    }

    private fun drawBuiltInPattern(canvas: Canvas, w: Float, h: Float, patternId: String) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        when (patternId) {
            "grid_dark" -> {
                val step = max(w, h) / 18f
                p.color = Color.argb(38, 0, 230, 118)
                p.strokeWidth = max(1f, w / 540f)
                var x = 0f
                while (x <= w) { canvas.drawLine(x, 0f, x, h, p); x += step }
                var y = 0f
                while (y <= h) { canvas.drawLine(0f, y, w, y, p); y += step }
            }
            "grid_light" -> {
                val step = max(w, h) / 18f
                p.color = Color.argb(26, 15, 23, 42)
                p.strokeWidth = max(1f, w / 540f)
                var x = 0f
                while (x <= w) { canvas.drawLine(x, 0f, x, h, p); x += step }
                var y = 0f
                while (y <= h) { canvas.drawLine(0f, y, w, y, p); y += step }
            }
            "dots_amoled" -> {
                val step = max(w, h) / 22f
                val r = max(1.4f, w / 360f)
                p.color = Color.argb(58, 255, 255, 255)
                var y = step / 2f
                while (y < h) {
                    var x = step / 2f
                    while (x < w) {
                        canvas.drawCircle(x, y, r, p)
                        x += step
                    }
                    y += step
                }
            }
            "mesh_dark_emerald" -> {
                p.shader = RadialGradient(w * 0.2f, h * 0.15f, w * 0.8f, Color.argb(120, 0, 168, 84), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                canvas.drawRect(0f, 0f, w, h, p)
                p.shader = RadialGradient(w * 0.85f, h * 0.85f, w * 0.75f, Color.argb(110, 16, 185, 129), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                canvas.drawRect(0f, 0f, w, h, p)
            }
            "mesh_violet" -> {
                p.shader = RadialGradient(w * 0.18f, h * 0.22f, w * 0.8f, Color.argb(125, 131, 58, 180), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                canvas.drawRect(0f, 0f, w, h, p)
                p.shader = RadialGradient(w * 0.85f, h * 0.78f, w * 0.8f, Color.argb(115, 225, 48, 108), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                canvas.drawRect(0f, 0f, w, h, p)
            }
            "diagonal_carbon" -> {
                val step = max(w, h) / 26f
                p.color = Color.argb(26, 255, 255, 255)
                p.strokeWidth = step * 0.35f
                var i = -h
                while (i < w + h) {
                    canvas.drawLine(i, 0f, i - h, h, p)
                    i += step
                }
            }
        }
    }

    private fun drawImageOverlayLayer(
        canvas: Canvas,
        canvasW: Float,
        canvasH: Float,
        layer: FdLayer,
        bitmap: Bitmap?,
        scale: Float,
        beforeCompareOriginal: Boolean
    ) {
        val lw = layer.widthRatio * canvasW
        val lh = layer.heightRatio * canvasW
        val cx = layer.x * canvasW
        val cy = layer.y * canvasH
        val rect = RectF(-lw / 2f, -lh / 2f, lw / 2f, lh / 2f)
        val maskPath = FlagsDesignShapeEngine.buildMaskPath(
            shape = layer.maskShape,
            rect = rect,
            cornerRadius = layer.cornerRadius,
            densityScale = scale,
            maskRotationDeg = layer.maskRotationDeg
        )

        val layerAlpha = (layer.opacity.coerceIn(0f, 1f) * 255).toInt()
        val adj = if (beforeCompareOriginal) FdImageAdjustments() else layer.adjustments

        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(layer.rotationDeg)
        canvas.scale(if (layer.flipH) -1f else 1f, if (layer.flipV) -1f else 1f)

        // Outer Shadow / Outer Glow behind shape
        if (layer.border.enabled) {
            drawShapeShadowAndGlow(canvas, maskPath, layer.border, scale, behind = true)
        }

        // Clipped image content
        val layerSave = canvas.saveLayer(rect.left - 80f, rect.top - 80f, rect.right + 80f, rect.bottom + 80f, Paint().apply { alpha = layerAlpha })
        canvas.clipPath(maskPath)

        if (bitmap != null) {
            val processed = applySpatialEffects(bitmap, adj)
            val crop = layer.crop.normalized()
            val src = Rect(
                (crop.left * processed.width).toInt().coerceIn(0, processed.width - 1),
                (crop.top * processed.height).toInt().coerceIn(0, processed.height - 1),
                (crop.right * processed.width).toInt().coerceIn(1, processed.width),
                (crop.bottom * processed.height).toInt().coerceIn(1, processed.height)
            )
            val dst = computeFittedRect(src.width().toFloat(), src.height().toFloat(), lw, lh, FdFitMode.FILL)
            dst.offset(-lw / 2f, -lh / 2f)
            val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            if (!adj.isDefault) p.colorFilter = ColorMatrixColorFilter(buildColorMatrix(adj))
            canvas.drawBitmap(processed, src, dst, p)
            if (processed !== bitmap) processed.recycle()
        } else {
            val placeholder = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(42, 46, 56) }
            canvas.drawRect(rect, placeholder)
        }

        if (adj.overlayOpacity > 0.005f) {
            val ov = Paint().apply {
                color = adj.overlayColorHex.toInt()
                alpha = (adj.overlayOpacity.coerceIn(0f, 1f) * 255).toInt()
            }
            canvas.drawRect(rect, ov)
        }
        if (adj.vignette > 0.005f) drawVignette(canvas, rect, adj.vignette)
        if (adj.grain > 0.005f || adj.noise > 0.005f) drawGrain(canvas, rect, max(adj.grain, adj.noise))

        // Inner glow / Inner border inside clip
        if (layer.border.enabled && (layer.border.innerGlow || layer.border.style == FdBorderStyle.INNER || layer.border.position == FdBorderPosition.INSIDE)) {
            drawShapeBorderStroke(canvas, maskPath, rect, layer.border, scale, insideOnly = true)
        }
        canvas.restoreToCount(layerSave)

        // Shape-hugging outer/center border
        if (layer.border.enabled) {
            drawShapeBorderStroke(canvas, maskPath, rect, layer.border, scale, insideOnly = false)
        }
        canvas.restore()
    }

    private fun drawShapeShadowAndGlow(canvas: Canvas, path: Path, border: FdBorderConfig, scale: Float, behind: Boolean) {
        if (!behind) return
        if (border.shadowIntensity > 0.01f || border.style == FdBorderStyle.SHADOW) {
            val rad = Math.toRadians(border.shadowAngleDeg.toDouble())
            val dist = border.shadowDistanceDp * scale
            val dx = (cos(rad) * dist).toFloat()
            val dy = (sin(rad) * dist).toFloat()
            val intensity = if (border.style == FdBorderStyle.SHADOW) max(border.shadowIntensity, 0.55f) else border.shadowIntensity
            val blur = (border.shadowBlurDp * scale).coerceAtLeast(1f)
            val sp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = border.shadowColorHex.toInt()
                alpha = (intensity.coerceIn(0f, 1f) * Color.alpha(border.shadowColorHex.toInt())).toInt()
                maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
            }
            canvas.save()
            canvas.translate(dx, dy)
            canvas.drawPath(path, sp)
            canvas.restore()
        }
        val glowStrength = when (border.style) {
            FdBorderStyle.NEON -> max(border.glowIntensity, 0.85f)
            FdBorderStyle.GLOW -> max(border.glowIntensity, 0.7f)
            else -> border.glowIntensity
        }
        if (glowStrength > 0.01f && border.outerGlow) {
            val gp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = ((border.thicknessDp + border.glowSpreadDp * 0.9f) * scale).coerceAtLeast(2f)
                strokeJoin = Paint.Join.ROUND
                strokeCap = Paint.Cap.ROUND
                color = border.glowColorHex.toInt()
                alpha = (glowStrength.coerceIn(0f, 1f) * 210).toInt()
                maskFilter = BlurMaskFilter((border.glowSpreadDp * scale).coerceAtLeast(2f), BlurMaskFilter.Blur.NORMAL)
            }
            canvas.drawPath(path, gp)
        }
    }

    private fun drawShapeBorderStroke(
        canvas: Canvas,
        path: Path,
        rect: RectF,
        border: FdBorderConfig,
        scale: Float,
        insideOnly: Boolean
    ) {
        val rawThick = (border.thicknessDp * scale).coerceAtLeast(0.5f)
        if (insideOnly && !border.innerGlow && border.position != FdBorderPosition.INSIDE && border.style != FdBorderStyle.INNER) return
        if (!insideOnly && (border.position == FdBorderPosition.INSIDE || border.style == FdBorderStyle.INNER)) return

        val strokeW = when (border.position) {
            FdBorderPosition.INSIDE -> rawThick * 2f
            FdBorderPosition.OUTSIDE -> rawThick * 2f
            FdBorderPosition.CENTER -> rawThick
        }

        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = if (border.style == FdBorderStyle.DOUBLE) rawThick * 0.55f else strokeW
            strokeJoin = Paint.Join.ROUND
            strokeCap = if (border.style == FdBorderStyle.DOTTED) Paint.Cap.ROUND else Paint.Cap.BUTT
            color = border.colorHex.toInt()
            alpha = (border.opacity.coerceIn(0f, 1f) * 255).toInt()
        }

        if (border.blurDp > 0.2f || border.style == FdBorderStyle.SOFT) {
            val b = if (border.style == FdBorderStyle.SOFT) max(border.blurDp, 4f) else border.blurDp
            p.maskFilter = BlurMaskFilter((b * scale).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
        }

        when (border.style) {
            FdBorderStyle.DASHED -> p.pathEffect = DashPathEffect(floatArrayOf(rawThick * 3.5f, rawThick * 2.2f), 0f)
            FdBorderStyle.DOTTED -> p.pathEffect = DashPathEffect(floatArrayOf(0.5f, rawThick * 2.4f), 0f)
            FdBorderStyle.GRADIENT -> {
                p.shader = LinearGradient(
                    rect.left, rect.top, rect.right, rect.bottom,
                    intArrayOf(border.colorHex.toInt(), border.gradientColor2Hex.toInt(), border.gradientColor3Hex.toInt()),
                    floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
                )
            }
            FdBorderStyle.MULTI_COLOR -> {
                p.shader = SweepGradient(
                    rect.centerX(), rect.centerY(),
                    intArrayOf(
                        0xFFFF006E.toInt(), 0xFFFFBE0B.toInt(), 0xFF00E676.toInt(),
                        0xFF3A86FF.toInt(), 0xFF8338EC.toInt(), 0xFFFF006E.toInt()
                    ),
                    null
                )
            }
            FdBorderStyle.DOUBLE -> {
                p.strokeWidth = rawThick * 0.5f
                canvas.drawPath(path, p)
                val innerM = Matrix().apply {
                    val f = ((min(rect.width(), rect.height()) - rawThick * 3.2f) / max(1f, min(rect.width(), rect.height()))).coerceIn(0.6f, 0.99f)
                    setScale(f, f, rect.centerX(), rect.centerY())
                }
                val innerPath = Path(path).apply { transform(innerM) }
                canvas.drawPath(innerPath, p)
                return
            }
            FdBorderStyle.NEON -> {
                p.color = Color.WHITE
                p.strokeWidth = (rawThick * 0.65f).coerceAtLeast(1.2f)
            }
            else -> Unit
        }

        if (border.innerGlow && insideOnly) {
            val gp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = (border.glowSpreadDp * 1.4f * scale).coerceAtLeast(2f)
                color = border.glowColorHex.toInt()
                alpha = (border.glowIntensity.coerceIn(0.25f, 1f) * 190).toInt()
                maskFilter = BlurMaskFilter((border.glowSpreadDp * scale).coerceAtLeast(2f), BlurMaskFilter.Blur.NORMAL)
            }
            canvas.drawPath(path, gp)
        }

        canvas.drawPath(path, p)
    }

    private fun drawTextLayer(
        canvas: Canvas,
        canvasW: Float,
        canvasH: Float,
        layer: FdLayer,
        customFonts: List<FdFontDescriptor>,
        scale: Float
    ) {
        val ts = layer.textStyle ?: return
        val content = ts.text.ifEmpty { " " }
        val maxTextW = (layer.widthRatio * canvasW).toInt().coerceAtLeast(48)
        val cx = layer.x * canvasW
        val cy = layer.y * canvasH

        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = (ts.fontSizeSp * scale).coerceAtLeast(6f)
            typeface = resolveTypeface(ts.fontId, customFonts, ts.isBold, ts.isItalic)
            color = ts.colorHex.toInt()
            alpha = (layer.opacity.coerceIn(0f, 1f) * Color.alpha(ts.colorHex.toInt())).toInt()
            isUnderlineText = ts.isUnderline
            isStrikeThruText = ts.isStrikethrough
            letterSpacing = ts.letterSpacing
            if (ts.shadowEnabled) {
                setShadowLayer(
                    (ts.shadowBlurDp * scale).coerceAtLeast(1f),
                    0f,
                    ts.shadowOffsetY * scale,
                    ts.shadowColorHex.toInt()
                )
            }
        }

        val displayContent = if (ts.wordSpacing > 0.01f) {
            val extra = " ".repeat((ts.wordSpacing * 2f).roundToInt().coerceIn(0, 6))
            content.replace(" ", " $extra")
        } else content

        val alignment = when (ts.alignment) {
            FdTextAlignment.LEFT -> Layout.Alignment.ALIGN_NORMAL
            FdTextAlignment.CENTER -> Layout.Alignment.ALIGN_CENTER
            FdTextAlignment.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
        }

        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(layer.rotationDeg)
        canvas.scale(if (layer.flipH) -1f else 1f, if (layer.flipV) -1f else 1f)

        if (abs(ts.curvedAmount) > 0.04f) {
            val arcW = maxTextW.toFloat()
            val bend = -ts.curvedAmount * arcW * 0.45f
            val path = Path().apply {
                moveTo(-arcW / 2f, 0f)
                quadTo(0f, bend, arcW / 2f, 0f)
            }
            tp.textAlign = Paint.Align.CENTER
            if (ts.glowEnabled) {
                val gp = TextPaint(tp).apply {
                    color = ts.glowColorHex.toInt()
                    maskFilter = BlurMaskFilter((10f * ts.glowIntensity * scale).coerceAtLeast(2f), BlurMaskFilter.Blur.NORMAL)
                }
                canvas.drawTextOnPath(displayContent.replace('\n', ' '), path, 0f, 0f, gp)
            }
            if (ts.outlineEnabled) {
                val op = TextPaint(tp).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = (ts.outlineWidthDp * scale).coerceAtLeast(1f)
                    color = ts.outlineColorHex.toInt()
                }
                canvas.drawTextOnPath(displayContent.replace('\n', ' '), path, 0f, 0f, op)
            }
            if (ts.gradientEnabled) {
                tp.shader = LinearGradient(-arcW / 2f, 0f, arcW / 2f, 0f, ts.colorHex.toInt(), ts.gradientColor2Hex.toInt(), Shader.TileMode.CLAMP)
            }
            canvas.drawTextOnPath(displayContent.replace('\n', ' '), path, 0f, 0f, tp)
            canvas.restore()
            return
        }

        val layout = StaticLayout.Builder.obtain(displayContent, 0, displayContent.length, tp, maxTextW)
            .setAlignment(alignment)
            .setLineSpacing(0f, ts.lineHeight.coerceIn(0.7f, 2.5f))
            .setIncludePad(false)
            .build()

        val textH = layout.height.toFloat()
        val pad = if (ts.bgEnabled || ts.borderEnabled) ts.bgPaddingDp * scale else 0f
        val bgRect = RectF(-maxTextW / 2f - pad, -textH / 2f - pad * 0.7f, maxTextW / 2f + pad, textH / 2f + pad * 0.7f)
        val radius = ts.bgRadiusDp * scale

        if (ts.bgEnabled) {
            val bgP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ts.bgColorHex.toInt()
                alpha = (layer.opacity.coerceIn(0f, 1f) * Color.alpha(ts.bgColorHex.toInt())).toInt()
            }
            canvas.drawRoundRect(bgRect, radius, radius, bgP)
        }
        if (ts.borderEnabled) {
            val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = (ts.borderWidthDp * scale).coerceAtLeast(1f)
                color = ts.borderColorHex.toInt()
                alpha = (layer.opacity.coerceIn(0f, 1f) * 255).toInt()
            }
            canvas.drawRoundRect(bgRect, radius, radius, bp)
        }

        canvas.translate(-maxTextW / 2f, -textH / 2f)

        if (ts.glowEnabled) {
            val gp = TextPaint(tp).apply {
                color = ts.glowColorHex.toInt()
                maskFilter = BlurMaskFilter((12f * ts.glowIntensity * scale).coerceAtLeast(2f), BlurMaskFilter.Blur.NORMAL)
            }
            StaticLayout.Builder.obtain(displayContent, 0, displayContent.length, gp, maxTextW)
                .setAlignment(alignment).setLineSpacing(0f, ts.lineHeight.coerceIn(0.7f, 2.5f)).setIncludePad(false).build()
                .draw(canvas)
        }

        if (ts.outlineEnabled) {
            val op = TextPaint(tp).apply {
                style = Paint.Style.STROKE
                strokeWidth = (ts.outlineWidthDp * scale).coerceAtLeast(1f)
                color = ts.outlineColorHex.toInt()
            }
            StaticLayout.Builder.obtain(displayContent, 0, displayContent.length, op, maxTextW)
                .setAlignment(alignment).setLineSpacing(0f, ts.lineHeight.coerceIn(0.7f, 2.5f)).setIncludePad(false).build()
                .draw(canvas)
        }

        if (ts.gradientEnabled) {
            tp.shader = LinearGradient(0f, 0f, maxTextW.toFloat(), textH, ts.colorHex.toInt(), ts.gradientColor2Hex.toInt(), Shader.TileMode.CLAMP)
        }
        layout.draw(canvas)
        canvas.restore()
    }

    private fun drawShapeElementLayer(
        canvas: Canvas,
        canvasW: Float,
        canvasH: Float,
        layer: FdLayer,
        scale: Float
    ) {
        val kind = layer.shapeKind ?: return
        val lw = layer.widthRatio * canvasW
        val lh = layer.heightRatio * canvasW
        val rect = RectF(-lw / 2f, -lh / 2f, lw / 2f, lh / 2f)
        val cx = layer.x * canvasW
        val cy = layer.y * canvasH

        val fillP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = layer.shapeColorHex.toInt()
            alpha = (layer.opacity.coerceIn(0f, 1f) * Color.alpha(layer.shapeColorHex.toInt())).toInt()
        }

        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(layer.rotationDeg)
        canvas.scale(if (layer.flipH) -1f else 1f, if (layer.flipV) -1f else 1f)

        val maskPath = when (kind) {
            FdShapeElementKind.RECTANGLE -> Path().apply { addRect(rect, Path.Direction.CW) }
            FdShapeElementKind.ROUNDED_RECT -> FlagsDesignShapeEngine.buildMaskPath(FdMaskShape.ROUNDED_RECT, rect, layer.cornerRadius, scale)
            FdShapeElementKind.CIRCLE -> Path().apply { addOval(rect, Path.Direction.CW) }
            FdShapeElementKind.BADGE -> Path().apply { addRoundRect(rect, min(lw, lh) / 2f, min(lw, lh) / 2f, Path.Direction.CW) }
            FdShapeElementKind.LABEL -> FlagsDesignShapeEngine.buildMaskPath(FdMaskShape.ROUNDED_RECT, rect, FdCornerRadiusConfig(uniformDp = 8f), scale)
            FdShapeElementKind.BANNER -> FlagsDesignShapeEngine.buildMaskPath(FdMaskShape.PARALLELOGRAM, rect, layer.cornerRadius, scale)
            FdShapeElementKind.RIBBON -> FlagsDesignShapeEngine.buildMaskPath(FdMaskShape.RIBBON, rect, layer.cornerRadius, scale)
            FdShapeElementKind.CALLOUT -> FlagsDesignShapeEngine.buildMaskPath(FdMaskShape.SPEECH_BUBBLE, rect, layer.cornerRadius, scale)
            FdShapeElementKind.STAR -> FlagsDesignShapeEngine.buildMaskPath(FdMaskShape.STAR, rect, layer.cornerRadius, scale)
            FdShapeElementKind.HEART -> FlagsDesignShapeEngine.buildMaskPath(FdMaskShape.HEART, rect, layer.cornerRadius, scale)
            FdShapeElementKind.SHIELD -> FlagsDesignShapeEngine.buildMaskPath(FdMaskShape.SHIELD, rect, layer.cornerRadius, scale)
            FdShapeElementKind.DIAMOND -> FlagsDesignShapeEngine.buildMaskPath(FdMaskShape.DIAMOND, rect, layer.cornerRadius, scale)
            FdShapeElementKind.HEXAGON -> FlagsDesignShapeEngine.buildMaskPath(FdMaskShape.HEXAGON, rect, layer.cornerRadius, scale)
            else -> null
        }

        when (kind) {
            FdShapeElementKind.LINE, FdShapeElementKind.DIVIDER -> {
                val strokeP = Paint(fillP).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = max(2f * scale, lh)
                    strokeCap = Paint.Cap.ROUND
                }
                canvas.drawLine(rect.left, 0f, rect.right, 0f, strokeP)
            }
            FdShapeElementKind.ARROW -> {
                val strokeP = Paint(fillP).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = max(3f * scale, min(lw, lh) * 0.16f)
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                val head = min(lw * 0.28f, lh * 0.65f)
                canvas.drawLine(rect.left, 0f, rect.right - head * 0.25f, 0f, strokeP)
                val ah = Path().apply {
                    moveTo(rect.right - head, -head * 0.65f)
                    lineTo(rect.right, 0f)
                    lineTo(rect.right - head, head * 0.65f)
                }
                canvas.drawPath(ah, strokeP)
            }
            FdShapeElementKind.FRAME -> {
                val fp = Path().apply { addRoundRect(rect, 12f * scale, 12f * scale, Path.Direction.CW) }
                val strokeP = Paint(fillP).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = max(4f * scale, min(lw, lh) * 0.05f)
                }
                canvas.drawPath(fp, strokeP)
            }
            FdShapeElementKind.DOT_GRID -> {
                val cols = 6
                val rows = 4
                val sx = lw / cols
                val sy = lh / rows
                val r = min(sx, sy) * 0.20f
                for (row in 0 until rows) {
                    for (col in 0 until cols) {
                        canvas.drawCircle(rect.left + sx * (col + 0.5f), rect.top + sy * (row + 0.5f), r, fillP)
                    }
                }
            }
            else -> {
                if (maskPath != null) {
                    if (layer.border.enabled) drawShapeShadowAndGlow(canvas, maskPath, layer.border, scale, behind = true)
                    canvas.drawPath(maskPath, fillP)
                    if (layer.border.enabled) {
                        drawShapeBorderStroke(canvas, maskPath, rect, layer.border, scale, insideOnly = false)
                        if (layer.border.position == FdBorderPosition.INSIDE || layer.border.style == FdBorderStyle.INNER) {
                            drawShapeBorderStroke(canvas, maskPath, rect, layer.border, scale, insideOnly = true)
                        }
                    }
                }
            }
        }
        canvas.restore()
    }

    private fun drawDrawingLayer(canvas: Canvas, w: Float, h: Float, layer: FdLayer, scale: Float) {
        if (layer.strokes.isEmpty()) return
        val save = canvas.saveLayer(0f, 0f, w, h, Paint().apply { alpha = (layer.opacity.coerceIn(0f, 1f) * 255).toInt() })
        layer.strokes.forEach { stroke ->
            if (stroke.points.isEmpty()) return@forEach
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = (stroke.sizeDp * scale).coerceAtLeast(1.5f)
                color = stroke.colorHex.toInt()
                alpha = (stroke.opacity.coerceIn(0f, 1f) * 255).toInt()
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            when (stroke.brushType) {
                FdBrushType.ERASER -> {
                    p.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                    p.alpha = 255
                }
                FdBrushType.SOFT -> {
                    p.maskFilter = BlurMaskFilter((stroke.sizeDp * (1.2f - stroke.hardness.coerceIn(0f, 0.9f)) * scale).coerceAtLeast(2f), BlurMaskFilter.Blur.NORMAL)
                }
                FdBrushType.HIGHLIGHTER -> {
                    p.alpha = (stroke.opacity.coerceIn(0f, 1f) * 95).toInt()
                    p.strokeCap = Paint.Cap.SQUARE
                    p.strokeWidth *= 1.8f
                }
                FdBrushType.MARKER -> {
                    p.alpha = (stroke.opacity.coerceIn(0f, 1f) * 200).toInt()
                    p.strokeCap = Paint.Cap.SQUARE
                }
                FdBrushType.CALLIGRAPHY -> {
                    p.strokeCap = Paint.Cap.BUTT
                    p.strokeWidth *= 1.3f
                }
                FdBrushType.PENCIL -> {
                    p.alpha = (stroke.opacity.coerceIn(0f, 1f) * 165).toInt()
                    p.strokeWidth = (p.strokeWidth * 0.6f).coerceAtLeast(1f)
                }
                FdBrushType.NEON -> {
                    val glowP = Paint(p).apply {
                        strokeWidth = p.strokeWidth * 2.2f
                        alpha = (stroke.opacity.coerceIn(0f, 1f) * 170).toInt()
                        maskFilter = BlurMaskFilter((stroke.sizeDp * 1.4f * scale).coerceAtLeast(3f), BlurMaskFilter.Blur.NORMAL)
                    }
                    val path = buildSmoothPath(stroke.points, w, h)
                    canvas.drawPath(path, glowP)
                    p.color = Color.WHITE
                    p.strokeWidth *= 0.6f
                    canvas.drawPath(path, p)
                    return@forEach
                }
                FdBrushType.GLOW -> {
                    p.maskFilter = BlurMaskFilter((stroke.sizeDp * 1.1f * scale).coerceAtLeast(3f), BlurMaskFilter.Blur.NORMAL)
                }
                FdBrushType.DOTTED -> {
                    val step = max(4f, stroke.sizeDp * (1.8f + stroke.spacing * 4f) * scale)
                    p.pathEffect = DashPathEffect(floatArrayOf(0.5f, step), 0f)
                }
                FdBrushType.DASHED -> {
                    val dash = max(6f, stroke.sizeDp * 2.6f * scale)
                    val gap = max(5f, stroke.sizeDp * 1.8f * scale)
                    p.pathEffect = DashPathEffect(floatArrayOf(dash, gap), 0f)
                }
                FdBrushType.PIXEL -> {
                    val cell = (stroke.sizeDp * scale).coerceAtLeast(4f)
                    p.style = Paint.Style.FILL
                    stroke.points.forEach { pt ->
                        val qx = floor((pt.x * w) / cell) * cell
                        val qy = floor((pt.y * h) / cell) * cell
                        canvas.drawRect(qx, qy, qx + cell, qy + cell, p)
                    }
                    return@forEach
                }
                else -> Unit
            }

            if (stroke.points.size == 1) {
                val pt = stroke.points.first()
                p.style = Paint.Style.FILL
                canvas.drawCircle(pt.x * w, pt.y * h, p.strokeWidth / 2f, p)
            } else {
                canvas.drawPath(buildSmoothPath(stroke.points, w, h), p)
            }
        }
        canvas.restoreToCount(save)
    }

    private fun buildSmoothPath(points: List<FdStrokePoint>, w: Float, h: Float): Path {
        val path = Path()
        if (points.isEmpty()) return path
        path.moveTo(points[0].x * w, points[0].y * h)
        for (i in 1 until points.size) {
            val prev = points[i - 1]
            val curr = points[i]
            val midX = ((prev.x + curr.x) / 2f) * w
            val midY = ((prev.y + curr.y) / 2f) * h
            path.quadTo(prev.x * w, prev.y * h, midX, midY)
        }
        val last = points.last()
        path.lineTo(last.x * w, last.y * h)
        return path
    }

    private fun computeFittedRect(srcW: Float, srcH: Float, dstW: Float, dstH: Float, mode: FdFitMode): RectF {
        return when (mode) {
            FdFitMode.STRETCH -> RectF(0f, 0f, dstW, dstH)
            FdFitMode.CENTER -> RectF((dstW - srcW) / 2f, (dstH - srcH) / 2f, (dstW + srcW) / 2f, (dstH + srcH) / 2f)
            FdFitMode.FIT -> {
                val s = min(dstW / srcW.coerceAtLeast(1f), dstH / srcH.coerceAtLeast(1f))
                val rw = srcW * s
                val rh = srcH * s
                RectF((dstW - rw) / 2f, (dstH - rh) / 2f, (dstW + rw) / 2f, (dstH + rh) / 2f)
            }
            FdFitMode.FILL -> {
                val s = max(dstW / srcW.coerceAtLeast(1f), dstH / srcH.coerceAtLeast(1f))
                val rw = srcW * s
                val rh = srcH * s
                RectF((dstW - rw) / 2f, (dstH - rh) / 2f, (dstW + rw) / 2f, (dstH + rh) / 2f)
            }
        }
    }

    // --- Color Matrix & Spatial Adjustments ---

    fun buildColorMatrix(adj: FdImageAdjustments): ColorMatrix {
        val m = ColorMatrix()

        // Effect preset baseline
        when (adj.effectPreset) {
            FdEffectPreset.BLACK_WHITE -> {
                m.setSaturation(0f)
                m.postConcat(contrastMatrix(1.25f))
            }
            FdEffectPreset.GRAYSCALE -> m.setSaturation(0f)
            FdEffectPreset.SEPIA -> {
                m.postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            0.393f, 0.769f, 0.189f, 0f, 0f,
                            0.349f, 0.686f, 0.168f, 0f, 0f,
                            0.272f, 0.534f, 0.131f, 0f, 0f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            FdEffectPreset.VINTAGE -> {
                m.setSaturation(0.75f)
                m.postConcat(contrastMatrix(0.95f))
                m.postConcat(rgbScaleMatrix(1.08f, 1.0f, 0.84f, 12f))
            }
            FdEffectPreset.VIVID -> {
                m.setSaturation(1.45f)
                m.postConcat(contrastMatrix(1.12f))
            }
            FdEffectPreset.NOIR -> {
                m.setSaturation(0f)
                m.postConcat(contrastMatrix(1.5f))
                m.postConcat(brightnessMatrix(-18f))
            }
            FdEffectPreset.COOL_TONE -> m.postConcat(rgbScaleMatrix(0.92f, 1.0f, 1.14f, 0f))
            FdEffectPreset.WARM_GLOW -> m.postConcat(rgbScaleMatrix(1.12f, 1.03f, 0.86f, 6f))
            else -> Unit
        }

        // Saturation + vibrance approximation
        val sat = (adj.saturation * (1f + adj.vibrance * 0.4f)).coerceIn(0f, 3f)
        if (abs(sat - 1f) > 0.01f) {
            val sMat = ColorMatrix().apply { setSaturation(sat) }
            m.postConcat(sMat)
        }

        // Contrast + clarity + fade
        val c = (adj.contrast + adj.clarity * 0.25f - adj.fade * 0.22f).coerceIn(0.2f, 2.5f)
        if (abs(c - 1f) > 0.01f) m.postConcat(contrastMatrix(c))

        // Brightness + exposure + highlights/shadows + gamma approx
        val bShift = adj.brightness * 90f + adj.exposure * 75f + (adj.shadows - adj.highlights * 0.4f) * 28f + (adj.gamma - 1f) * 35f + adj.fade * 24f
        if (abs(bShift) > 0.5f) m.postConcat(brightnessMatrix(bShift))

        // Temperature, tint & RGB balance
        val rScale = (adj.redBalance + adj.temperature * 0.18f).coerceIn(0.2f, 2f)
        val gScale = (adj.greenBalance - adj.tint * 0.12f).coerceIn(0.2f, 2f)
        val bScale = (adj.blueBalance - adj.temperature * 0.18f + adj.tint * 0.10f).coerceIn(0.2f, 2f)
        if (abs(rScale - 1f) > 0.01f || abs(gScale - 1f) > 0.01f || abs(bScale - 1f) > 0.01f) {
            m.postConcat(rgbScaleMatrix(rScale, gScale, bScale, 0f))
        }

        // Hue rotation
        if (abs(adj.hue) > 0.5f) m.postConcat(hueMatrix(adj.hue))
        return m
    }

    private fun contrastMatrix(c: Float): ColorMatrix {
        val t = (1f - c) / 2f * 255f
        return ColorMatrix(
            floatArrayOf(
                c, 0f, 0f, 0f, t,
                0f, c, 0f, 0f, t,
                0f, 0f, c, 0f, t,
                0f, 0f, 0f, 1f, 0f
            )
        )
    }

    private fun brightnessMatrix(shift: Float) = ColorMatrix(
        floatArrayOf(
            1f, 0f, 0f, 0f, shift,
            0f, 1f, 0f, 0f, shift,
            0f, 0f, 1f, 0f, shift,
            0f, 0f, 0f, 1f, 0f
        )
    )

    private fun rgbScaleMatrix(r: Float, g: Float, b: Float, offset: Float) = ColorMatrix(
        floatArrayOf(
            r, 0f, 0f, 0f, offset,
            0f, g, 0f, 0f, offset,
            0f, 0f, b, 0f, offset,
            0f, 0f, 0f, 1f, 0f
        )
    )

    private fun hueMatrix(deg: Float): ColorMatrix {
        val rad = Math.toRadians(deg.toDouble())
        val cosV = cos(rad).toFloat()
        val sinV = sin(rad).toFloat()
        val lumR = 0.213f; val lumG = 0.715f; val lumB = 0.072f
        return ColorMatrix(
            floatArrayOf(
                lumR + cosV * (1 - lumR) + sinV * (-lumR), lumG + cosV * (-lumG) + sinV * (-lumG), lumB + cosV * (-lumB) + sinV * (1 - lumB), 0f, 0f,
                lumR + cosV * (-lumR) + sinV * 0.143f, lumG + cosV * (1 - lumG) + sinV * 0.140f, lumB + cosV * (-lumB) + sinV * (-0.283f), 0f, 0f,
                lumR + cosV * (-lumR) + sinV * (-(1 - lumR)), lumG + cosV * (-lumG) + sinV * lumG, lumB + cosV * (1 - lumB) + sinV * lumB, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    }

    private fun applySpatialEffects(source: Bitmap, adj: FdImageAdjustments): Bitmap {
        val blurRadius = if (adj.effectPreset == FdEffectPreset.SOFT_FOCUS) max(adj.blur, 5f) else adj.blur
        if (blurRadius < 0.8f) return source
        // Fast downscale-upscale stack blur: smooth, zero JNI overhead, OOM-safe
        val factor = (1f + blurRadius * 0.55f).coerceIn(1.5f, 16f)
        val sw = (source.width / factor).toInt().coerceAtLeast(16)
        val sh = (source.height / factor).toInt().coerceAtLeast(16)
        return runCatching {
            val tiny = Bitmap.createScaledBitmap(source, sw, sh, true)
            val blurred = Bitmap.createScaledBitmap(tiny, source.width, source.height, true)
            if (tiny !== source) tiny.recycle()
            blurred
        }.getOrDefault(source)
    }

    private fun drawVignette(canvas: Canvas, rect: RectF, strength: Float) {
        val cx = rect.centerX()
        val cy = rect.centerY()
        val r = (max(rect.width(), rect.height()) * 0.72f).coerceAtLeast(1f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, r,
                intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, Color.argb((strength.coerceIn(0f, 1f) * 210).toInt(), 0, 0, 0)),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect, p)
    }

    private fun drawGrain(canvas: Canvas, rect: RectF, strength: Float) {
        val count = (rect.width() * rect.height() / 320f * strength).toInt().coerceIn(80, 2600)
        val p = Paint().apply {
            color = Color.WHITE
            alpha = (strength.coerceIn(0f, 1f) * 58).toInt()
        }
        var seed = 1337L
        val w = rect.width()
        val h = rect.height()
        repeat(count) {
            seed = (seed * 6364136223846793005L + 1442695040888963407L)
            val rx = ((seed ushr 32) and 0xFFFFL).toFloat() / 65535f
            seed = (seed * 6364136223846793005L + 1442695040888963407L)
            val ry = ((seed ushr 32) and 0xFFFFL).toFloat() / 65535f
            canvas.drawPoint(rect.left + rx * w, rect.top + ry * h, p)
        }
    }

    // --- Export Engine ---

    suspend fun exportToBytes(
        context: Context,
        project: FdProject,
        config: FdExportConfig,
        customFonts: List<FdFontDescriptor> = emptyList()
    ): Result<Pair<ByteArray, Pair<Int, Int>>> = withContext(Dispatchers.IO) {
        runCatching {
            if (config.format == FdExportFormat.HEIC && !isHeicEncodingSupported()) {
                error("HEIC hardware encoding is not available on this device. Please select WebP, PNG, or JPG.")
            }
            val effW = (config.widthPx * config.qualityPreset.scaleFactor).toInt().coerceIn(200, 4096)
            val effH = (config.heightPx * config.qualityPreset.scaleFactor).toInt().coerceIn(200, 4096)
            val useCustomDim = config.qualityPreset == FdExportQualityPreset.CUSTOM
            val outW = if (useCustomDim) config.widthPx.coerceIn(200, 4096) else effW
            val outH = if (useCustomDim) config.heightPx.coerceIn(200, 4096) else effH
            val quality = if (useCustomDim) config.customQuality.coerceIn(10, 100) else config.qualityPreset.quality

            val rendered = renderProject(
                context = context,
                project = if (config.preserveTransparency && config.format.supportsTransparency) {
                    project.copy(canvas = project.canvas.copy(transparentBackground = true))
                } else project,
                outWidth = outW,
                outHeight = outH,
                customFonts = customFonts,
                isPreview = false,
                skipCheckerboardForTransparency = true
            )

            val baos = ByteArrayOutputStream()
            encodeBitmap(context, rendered, config, quality, baos)
            val bytes = baos.toByteArray()
            val rw = rendered.width
            val rh = rendered.height
            rendered.recycle()
            bytes to (rw to rh)
        }
    }

    private fun encodeBitmap(context: Context, bitmap: Bitmap, config: FdExportConfig, quality: Int, out: OutputStream) {
        when (config.format) {
            FdExportFormat.PNG -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            FdExportFormat.JPEG -> {
                val flat = flattenOnBlackIfTransparent(bitmap)
                flat.compress(Bitmap.CompressFormat.JPEG, quality, out)
                if (flat !== bitmap) flat.recycle()
            }
            FdExportFormat.WEBP -> {
                val fmt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    if (quality >= 100) Bitmap.CompressFormat.WEBP_LOSSLESS else Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    @Suppress("DEPRECATION")
                    Bitmap.CompressFormat.WEBP
                }
                bitmap.compress(fmt, quality, out)
            }
            FdExportFormat.HEIC -> error("Native HEIC encoder is unavailable on this device.")
            FdExportFormat.PDF -> {
                runCatching { PDFBoxResourceLoader.init(context.applicationContext) }
                val pageW: Float
                val pageH: Float
                if (config.pdfPageSize == FdPdfPageSize.FIT_CANVAS) {
                    pageW = bitmap.width.toFloat().coerceAtLeast(100f)
                    pageH = bitmap.height.toFloat().coerceAtLeast(100f)
                } else {
                    pageW = (if (config.pdfLandscape) config.pdfPageSize.heightPt else config.pdfPageSize.widthPt).toFloat()
                    pageH = (if (config.pdfLandscape) config.pdfPageSize.widthPt else config.pdfPageSize.heightPt).toFloat()
                }
                PDDocument().use { doc ->
                    val page = PDPage(PDRectangle(pageW, pageH))
                    doc.addPage(page)
                    val flat = flattenOnBlackIfTransparent(bitmap)
                    val pdImg = if (quality >= 98) {
                        LosslessFactory.createFromImage(doc, flat)
                    } else {
                        JPEGFactory.createFromImage(doc, flat, (quality / 100f).coerceIn(0.4f, 0.98f))
                    }
                    if (flat !== bitmap) flat.recycle()
                    val dst = computeFittedRect(bitmap.width.toFloat(), bitmap.height.toFloat(), pageW, pageH, FdFitMode.FIT)
                    // PDF coordinate origin is bottom-left
                    val pdfY = pageH - dst.bottom
                    PDPageContentStream(doc, page).use { cs ->
                        cs.drawImage(pdImg, dst.left, pdfY, dst.width(), dst.height())
                    }
                    doc.save(out)
                }
            }
        }
    }

    private fun flattenOnBlackIfTransparent(src: Bitmap): Bitmap {
        if (!src.hasAlpha()) return src
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(Color.BLACK)
        c.drawBitmap(src, 0f, 0f, null)
        return out
    }

    suspend fun exportToGallery(
        context: Context,
        project: FdProject,
        config: FdExportConfig,
        customFonts: List<FdFontDescriptor> = emptyList()
    ): Result<ExportResult> = withContext(Dispatchers.IO) {
        exportToBytes(context, project, config, customFonts).mapCatching { (bytes, dims) ->
            val safeName = config.fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "flags_design" }
            val fullName = "${safeName}_${System.currentTimeMillis()}.${config.format.ext}"
            val isPdf = config.format == FdExportFormat.PDF
            val collection = when {
                isPdf && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> MediaStore.Downloads.EXTERNAL_CONTENT_URI
                isPdf -> MediaStore.Files.getContentUri("external")
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                else -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }
            val relPath = if (isPdf) "${Environment.DIRECTORY_DOWNLOADS}/FlagsDesign" else "${Environment.DIRECTORY_PICTURES}/FlagsDesign"
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fullName)
                put(MediaStore.MediaColumns.MIME_TYPE, config.format.mimeType)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relPath)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
            }
            val uri = context.contentResolver.insert(collection, values)
                ?: error("Could not create export entry in storage.")
            context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                ?: error("Failed to write exported file.")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                context.contentResolver.update(uri, values, null, null)
            }
            ExportResult(
                format = config.format,
                widthPx = dims.first,
                heightPx = dims.second,
                sizeBytes = bytes.size.toLong(),
                uriString = uri.toString(),
                displayPath = "$relPath/$fullName"
            )
        }
    }

    suspend fun exportToSafUri(
        context: Context,
        project: FdProject,
        config: FdExportConfig,
        targetUri: Uri,
        customFonts: List<FdFontDescriptor> = emptyList()
    ): Result<ExportResult> = withContext(Dispatchers.IO) {
        exportToBytes(context, project, config, customFonts).mapCatching { (bytes, dims) ->
            context.contentResolver.openOutputStream(targetUri)?.use { it.write(bytes) }
                ?: error("Unable to open chosen save location.")
            ExportResult(
                format = config.format,
                widthPx = dims.first,
                heightPx = dims.second,
                sizeBytes = bytes.size.toLong(),
                uriString = targetUri.toString(),
                displayPath = targetUri.lastPathSegment ?: config.fileName
            )
        }
    }

    suspend fun saveTempForShare(
        context: Context,
        project: FdProject,
        config: FdExportConfig,
        customFonts: List<FdFontDescriptor> = emptyList()
    ): Result<ExportResult> = withContext(Dispatchers.IO) {
        exportToBytes(context, project, config, customFonts).mapCatching { (bytes, dims) ->
            val dir = File(context.cacheDir, "shared_exports").apply { mkdirs() }
            val safeName = config.fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "flags_design" }
            val outFile = File(dir, "${safeName}.${config.format.ext}")
            outFile.writeBytes(bytes)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            ExportResult(
                format = config.format,
                widthPx = dims.first,
                heightPx = dims.second,
                sizeBytes = bytes.size.toLong(),
                uriString = uri.toString(),
                displayPath = outFile.name,
                file = outFile
            )
        }
    }
}
