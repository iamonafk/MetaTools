package com.example.data.tools

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Upgraded ISO/IEC 18004 QR Code encoder powered by ZXing Core.
 * Supports Versions 1..40, all 4 ECC levels (L/M/Q/H), up to ~2,953 UTF-8 bytes
 * in a single QR code, transparent backgrounds, borders, safe logo placement,
 * PNG/JPG/WEBP exports, and printable multi-QR PDF sheets.
 *
 * Preserves full backward compatibility with existing callers expecting EccLevel.L/M,
 * QrMatrix, encode(text, ecc), and renderBitmap(...).
 */
object QrCodeEncoder {

    enum class EccLevel(val formatBits: Int, val label: String, val recoveryPercent: Int) {
        L(1, "L (7%)", 7),
        M(0, "M (15%)", 15),
        Q(3, "Q (25%)", 25),
        H(2, "H (30%)", 30);

        fun toZxing(): ErrorCorrectionLevel = when (this) {
            L -> ErrorCorrectionLevel.L
            M -> ErrorCorrectionLevel.M
            Q -> ErrorCorrectionLevel.Q
            H -> ErrorCorrectionLevel.H
        }
    }

    enum class ImageExportFormat(val extension: String, val mimeType: String, val label: String) {
        PNG("png", "image/png", "PNG"),
        JPG("jpg", "image/jpeg", "JPG"),
        WEBP("webp", "image/webp", "WEBP")
    }

    data class QrRenderOptions(
        val pixelSize: Int = 900,
        val quietZoneModules: Int = 4,
        val darkColor: Int = Color.BLACK,
        val lightColor: Int = Color.WHITE,
        val transparentBackground: Boolean = false,
        val borderWidthPx: Int = 0,
        val borderColor: Int = Color.BLACK,
        val logoBitmap: Bitmap? = null,
        val logoSizeRatio: Float = 0.20f,
        val cornerRadiusPx: Float = 0f
    )

    data class QrMatrix(
        val version: Int,
        val size: Int,
        val modules: Array<BooleanArray>
    )

    /**
     * Approximate max UTF-8 byte capacity for a single ISO/IEC 18004 V40 QR code in Byte mode.
     */
    fun maxByteCapacity(ecc: EccLevel): Int = when (ecc) {
        EccLevel.L -> 2953
        EccLevel.M -> 2331
        EccLevel.Q -> 1663
        EccLevel.H -> 1273
    }

    fun encode(text: String, ecc: EccLevel = EccLevel.M): Result<QrMatrix> = runCatching {
        val payload = text.toByteArray(Charsets.UTF_8)
        require(payload.isNotEmpty()) { "Enter text, URL, JSON, or data to generate a QR code." }
        val maxCap = maxByteCapacity(ecc)
        require(payload.size <= maxCap) {
            "Content (${payload.size} bytes) exceeds single QR capacity ($maxCap bytes at ECC ${ecc.name}). Use Multi-QR mode to split automatically without losing data."
        }

        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ecc.toZxing(),
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.MARGIN to 0
        )
        val bitMatrix = QRCodeWriter().encode(text, com.google.zxing.BarcodeFormat.QR_CODE, 0, 0, hints)
        val size = bitMatrix.width
        val version = ((size - 17) / 4).coerceIn(1, 40)
        val modules = Array(size) { y ->
            BooleanArray(size) { x -> bitMatrix.get(x, y) }
        }
        QrMatrix(version = version, size = size, modules = modules)
    }

    /**
     * Convenience overload preserving exact compatibility with previous call sites.
     */
    fun renderBitmap(
        matrix: QrMatrix,
        pixelSize: Int = 720,
        quietZoneModules: Int = 4,
        darkColor: Int = Color.BLACK,
        lightColor: Int = Color.WHITE
    ): Bitmap = renderBitmap(
        matrix = matrix,
        options = QrRenderOptions(
            pixelSize = pixelSize,
            quietZoneModules = quietZoneModules,
            darkColor = darkColor,
            lightColor = lightColor
        )
    )

    fun renderBitmap(matrix: QrMatrix, options: QrRenderOptions): Bitmap {
        val safeQuiet = options.quietZoneModules.coerceIn(0, 12)
        val totalModules = matrix.size + safeQuiet * 2
        val targetSize = options.pixelSize.coerceIn(200, 3200)
        val scale = max(1, targetSize / totalModules)
        val coreDim = totalModules * scale
        val border = options.borderWidthPx.coerceIn(0, 48)
        val dim = coreDim + border * 2

        val bg = if (options.transparentBackground) Color.TRANSPARENT else options.lightColor
        val bmp = Bitmap.createBitmap(dim, dim, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        if (!options.transparentBackground) {
            canvas.drawColor(bg)
        }

        if (border > 0) {
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = options.borderColor
                style = Paint.Style.STROKE
                strokeWidth = border.toFloat()
            }
            val half = border / 2f
            canvas.drawRect(half, half, dim - half, dim - half, borderPaint)
        }

        val pixels = IntArray(coreDim * coreDim) { bg }
        for (y in 0 until matrix.size) {
            for (x in 0 until matrix.size) {
                if (matrix.modules[y][x]) {
                    val startX = (x + safeQuiet) * scale
                    val startY = (y + safeQuiet) * scale
                    for (dy in 0 until scale) {
                        val rowOffset = (startY + dy) * coreDim
                        for (dx in 0 until scale) {
                            pixels[rowOffset + startX + dx] = options.darkColor
                        }
                    }
                }
            }
        }
        val coreBmp = Bitmap.createBitmap(pixels, coreDim, coreDim, Bitmap.Config.ARGB_8888)
        canvas.drawBitmap(coreBmp, border.toFloat(), border.toFloat(), null)
        coreBmp.recycle()

        // Safe centered logo overlay (recommended when ECC Q/H is enabled)
        options.logoBitmap?.let { logo ->
            val ratio = options.logoSizeRatio.coerceIn(0.08f, 0.24f)
            val logoDim = (coreDim * ratio).roundToInt().coerceAtLeast(16)
            val cx = dim / 2f
            val cy = dim / 2f
            val pad = max(4f, logoDim * 0.14f)
            val bgRect = RectF(cx - logoDim / 2f - pad, cy - logoDim / 2f - pad, cx + logoDim / 2f + pad, cy + logoDim / 2f + pad)
            val padPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (options.transparentBackground) Color.WHITE else options.lightColor
                style = Paint.Style.FILL
            }
            canvas.drawRoundRect(bgRect, logoDim * 0.18f, logoDim * 0.18f, padPaint)
            val dstRect = RectF(cx - logoDim / 2f, cy - logoDim / 2f, cx + logoDim / 2f, cy + logoDim / 2f)
            canvas.drawBitmap(logo, null, dstRect, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        }

        return bmp
    }

    fun compressBitmap(bitmap: Bitmap, format: ImageExportFormat, quality: Int = 95): ByteArray {
        val out = ByteArrayOutputStream()
        val safeQ = quality.coerceIn(10, 100)
        val cf = when (format) {
            ImageExportFormat.PNG -> Bitmap.CompressFormat.PNG
            ImageExportFormat.JPG -> Bitmap.CompressFormat.JPEG
            ImageExportFormat.WEBP -> Bitmap.CompressFormat.WEBP_LOSSY
        }
        val toCompress = if (format == ImageExportFormat.JPG && bitmap.hasAlpha()) {
            val flattened = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
            val c = Canvas(flattened)
            c.drawColor(Color.WHITE)
            c.drawBitmap(bitmap, 0f, 0f, null)
            flattened
        } else bitmap
        toCompress.compress(cf, safeQ, out)
        if (toCompress !== bitmap) toCompress.recycle()
        return out.toByteArray()
    }

    /**
     * Exports one or more QR code segments onto a clean, printable multi-page A4 PDF sheet.
     */
    fun exportPrintableQrSheetPdf(
        title: String,
        segments: List<Pair<String, Bitmap>>,
        outputStream: OutputStream,
        columns: Int = 2,
        includeSummary: String? = null
    ): Int {
        val pageWidth = 595
        val pageHeight = 842
        val margin = 36f
        val cols = columns.coerceIn(1, 3)
        val rowsPerPage = when (cols) {
            1 -> 1
            2 -> 2
            else -> 3
        }
        val perPage = cols * rowsPerPage
        val cellGap = 16f
        val cellWidth = (pageWidth - margin * 2 - cellGap * (cols - 1)) / cols
        val headerHeight = 52f
        val footerHeight = 28f
        val usableHeight = pageHeight - margin * 2 - headerHeight - footerHeight
        val cellHeight = (usableHeight - cellGap * (rowsPerPage - 1)) / rowsPerPage

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4B5563")
            textSize = 9.5f
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D1D5DB")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }

        val doc = PdfDocument()
        try {
            val totalPages = max(1, (segments.size + perPage - 1) / perPage)
            for (pageIdx in 0 until totalPages) {
                val page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIdx + 1).create())
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)

                canvas.drawText(title.ifBlank { "MetaTools QR Sheet" }, margin, margin + 16f, titlePaint)
                val info = buildString {
                    append("${segments.size} QR Code${if (segments.size == 1) "" else "s"}")
                    if (!includeSummary.isNullOrBlank()) append(" • $includeSummary")
                }
                canvas.drawText(info, margin, margin + 32f, subPaint)

                val slice = segments.subList(pageIdx * perPage, min(segments.size, (pageIdx + 1) * perPage))
                slice.forEachIndexed { i, (label, bmp) ->
                    val r = i / cols
                    val c = i % cols
                    val left = margin + c * (cellWidth + cellGap)
                    val top = margin + headerHeight + r * (cellHeight + cellGap)
                    val cardRect = RectF(left, top, left + cellWidth, top + cellHeight)
                    canvas.drawRoundRect(cardRect, 8f, 8f, borderPaint)

                    val qrMax = min(cellWidth - 20f, cellHeight - 38f)
                    val qrLeft = left + (cellWidth - qrMax) / 2f
                    val qrTop = top + 10f
                    canvas.drawBitmap(bmp, null, RectF(qrLeft, qrTop, qrLeft + qrMax, qrTop + qrMax), null)
                    canvas.drawText(label, left + cellWidth / 2f, top + cellHeight - 10f, labelPaint)
                }

                canvas.drawText(
                    "MetaTools • Page ${pageIdx + 1} of $totalPages",
                    margin,
                    pageHeight - 18f,
                    subPaint
                )
                doc.finishPage(page)
            }
            doc.writeTo(outputStream)
            return totalPages
        } finally {
            runCatching { doc.close() }
        }
    }
}
