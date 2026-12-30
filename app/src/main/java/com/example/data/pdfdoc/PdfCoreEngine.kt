package com.example.data.pdfdoc

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.example.model.PdfCompareResult
import com.example.model.PdfDiffLine
import com.example.model.PdfExtractedTable
import com.example.model.PdfMetadataInfo
import com.example.model.PdfOrganizerPageItem
import com.example.model.PdfPageOverlay
import com.example.model.PdfTextStats
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDDocumentInformation
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.util.Matrix as PdfMatrix
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * Real offline PDF processing engine combining Apache PDFBox-Android (manipulation,
 * encryption, metadata, text/table extraction, overlays, watermarks, signatures)
 * and Android PdfRenderer (fast lazy page rendering & thumbnails).
 *
 * Always run heavy methods on Dispatchers.IO / Dispatchers.Default.
 */
object PdfCoreEngine {

    @Volatile
    private var pdfBoxReady = false

    fun ensureInit(context: Context) {
        if (!pdfBoxReady) {
            synchronized(this) {
                if (!pdfBoxReady) {
                    PDFBoxResourceLoader.init(context.applicationContext)
                    pdfBoxReady = true
                }
            }
        }
    }

    /** Copies a SAF Uri safely into a private temp file for random-access PdfRenderer / PDFBox. */
    fun copyUriToTempFile(context: Context, uri: Uri, prefix: String = "pdf_work"): File {
        val dir = File(context.cacheDir, "pdf_workspace").apply { mkdirs() }
        val tmp = File.createTempFile(prefix, ".pdf", dir)
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                tmp.outputStream().use { output -> input.copyTo(output) }
            } ?: error("Cannot open selected PDF document.")
            if (tmp.length() <= 0L) {
                error("Selected PDF file is empty.")
            }
            return tmp
        } catch (t: Throwable) {
            runCatching { tmp.delete() }
            throw t
        }
    }

    fun cleanupWorkspaceTempFiles(context: Context, maxAgeMs: Long = 3 * 60 * 60 * 1000L) {
        val dir = File(context.cacheDir, "pdf_workspace")
        if (!dir.exists()) return
        val cutoff = System.currentTimeMillis() - maxAgeMs
        dir.listFiles()?.forEach { f ->
            if (f.lastModified() < cutoff) runCatching { f.delete() }
        }
    }

    // --- Fast Lazy Page Rendering via Android PdfRenderer ---

    fun getPageCount(file: File): Int {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                return renderer.pageCount
            }
        }
    }

    fun renderPageBitmap(
        file: File,
        pageIndex: Int,
        targetWidthPx: Int = 1080,
        rotationDeg: Int = 0,
        invertColors: Boolean = false
    ): Bitmap {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val idx = pageIndex.coerceIn(0, max(0, renderer.pageCount - 1))
                renderer.openPage(idx).use { page ->
                    val ratio = page.height.toFloat() / max(1, page.width)
                    val w = targetWidthPx.coerceIn(120, 2600)
                    val h = (w * ratio).toInt().coerceIn(120, 3600)
                    val raw = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    raw.eraseColor(Color.WHITE)
                    page.render(raw, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                    var out = raw
                    if (rotationDeg % 360 != 0) {
                        val m = Matrix().apply { postRotate(rotationDeg.toFloat()) }
                        val rot = Bitmap.createBitmap(out, 0, 0, out.width, out.height, m, true)
                        if (rot !== out) out.recycle()
                        out = rot
                    }
                    if (invertColors) {
                        val inverted = Bitmap.createBitmap(out.width, out.height, Bitmap.Config.ARGB_8888)
                        val c = Canvas(inverted)
                        val cm = ColorMatrix(floatArrayOf(
                            -1f, 0f, 0f, 0f, 255f,
                            0f, -1f, 0f, 0f, 255f,
                            0f, 0f, -1f, 0f, 255f,
                            0f, 0f, 0f, 1f, 0f
                        ))
                        c.drawBitmap(out, 0f, 0f, Paint().apply { colorFilter = ColorMatrixColorFilter(cm) })
                        if (out !== inverted) out.recycle()
                        out = inverted
                    }
                    return out
                }
            }
        }
    }

    fun isLikelyBlankPage(bitmap: Bitmap): Boolean {
        val sampleStep = max(1, min(bitmap.width, bitmap.height) / 40)
        var nonWhite = 0
        var total = 0
        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                val p = bitmap.getPixel(x, y)
                val lum = (Color.red(p) + Color.green(p) + Color.blue(p)) / 3
                if (lum < 245) nonWhite++
                total++
                x += sampleStep
            }
            y += sampleStep
        }
        return total > 0 && nonWhite.toFloat() / total < 0.004f
    }

    // --- Page Range Parser ("1-3, 5, 7-9") ---

    fun parsePageRange(rangeSpec: String, totalPages: Int): List<Int> {
        if (totalPages <= 0) return emptyList()
        val trimmed = rangeSpec.trim()
        if (trimmed.isEmpty() || trimmed.equals("all", true)) {
            return (0 until totalPages).toList()
        }
        val result = mutableListOf<Int>()
        trimmed.split(',').forEach { part ->
            val p = part.trim()
            if (p.contains('-')) {
                val bounds = p.split('-').mapNotNull { it.trim().toIntOrNull() }
                if (bounds.size == 2) {
                    val start = bounds[0].coerceIn(1, totalPages)
                    val end = bounds[1].coerceIn(1, totalPages)
                    val step = if (start <= end) 1 else -1
                    var cur = start
                    while (true) {
                        result.add(cur - 1)
                        if (cur == end) break
                        cur += step
                    }
                }
            } else {
                p.toIntOrNull()?.takeIf { it in 1..totalPages }?.let { result.add(it - 1) }
            }
        }
        return result.distinct()
    }

    // --- Metadata Read & Write ---

    fun readMetadata(context: Context, file: File, password: String = ""): PdfMetadataInfo {
        ensureInit(context)
        return runCatching {
            val doc = if (password.isNotEmpty()) PDDocument.load(file, password) else PDDocument.load(file)
            doc.use {
                val info = it.documentInformation ?: PDDocumentInformation()
                PdfMetadataInfo(
                    title = info.title.orEmpty(),
                    author = info.author.orEmpty(),
                    subject = info.subject.orEmpty(),
                    keywords = info.keywords.orEmpty(),
                    creator = info.creator.orEmpty(),
                    producer = info.producer.orEmpty(),
                    pageCount = it.numberOfPages,
                    isEncrypted = it.isEncrypted,
                    fileSizeBytes = file.length()
                )
            }
        }.getOrElse {
            val encrypted = it.message?.contains("password", true) == true || it.message?.contains("decrypt", true) == true
            PdfMetadataInfo(isEncrypted = encrypted, fileSizeBytes = file.length())
        }
    }

    fun writeMetadata(context: Context, input: File, output: OutputStream, meta: PdfMetadataInfo, password: String = "") {
        ensureInit(context)
        val doc = if (password.isNotEmpty()) PDDocument.load(input, password) else PDDocument.load(input)
        doc.use {
            val info = it.documentInformation ?: PDDocumentInformation()
            info.title = meta.title
            info.author = meta.author
            info.subject = meta.subject
            info.keywords = meta.keywords
            info.creator = meta.creator.ifBlank { "MetaTools" }
            info.producer = meta.producer.ifBlank { "MetaTools PDF Engine" }
            it.documentInformation = info
            it.save(output)
        }
    }

    // --- Merge PDFs ---

    fun mergePdfs(
        context: Context,
        inputs: List<Pair<File, String>>, // file + pageRange
        output: OutputStream
    ): Int {
        ensureInit(context)
        val target = PDDocument()
        val openedDocs = mutableListOf<PDDocument>()
        try {
            for ((file, range) in inputs) {
                val src = PDDocument.load(file)
                openedDocs.add(src)
                val pages = parsePageRange(range, src.numberOfPages)
                for (pIdx in pages) {
                    target.importPage(src.getPage(pIdx))
                }
            }
            val total = target.numberOfPages
            target.save(output)
            return total
        } finally {
            runCatching { target.close() }
            openedDocs.forEach { runCatching { it.close() } }
        }
    }

    // --- Split PDF ---

    fun splitPdfToZip(
        context: Context,
        input: File,
        mode: String, // "INDIVIDUAL", "RANGE", "CHUNK"
        rangeSpec: String,
        chunkSize: Int,
        outputZip: OutputStream,
        baseName: String = "split"
    ): Int {
        ensureInit(context)
        PDDocument.load(input).use { src ->
            val total = src.numberOfPages
            val groups: List<List<Int>> = when (mode) {
                "RANGE" -> listOf(parsePageRange(rangeSpec, total)).filter { it.isNotEmpty() }
                "CHUNK" -> (0 until total).chunked(chunkSize.coerceAtLeast(1))
                else -> (0 until total).map { listOf(it) }
            }
            ZipOutputStream(outputZip).use { zos ->
                groups.forEachIndexed { gIdx, pageIndices ->
                    val partDoc = PDDocument()
                    try {
                        pageIndices.forEach { partDoc.importPage(src.getPage(it)) }
                        val baos = ByteArrayOutputStream()
                        partDoc.save(baos)
                        val label = if (pageIndices.size == 1) "page_${pageIndices.first() + 1}" else "part_${gIdx + 1}"
                        zos.putNextEntry(ZipEntry("${baseName}_$label.pdf"))
                        zos.write(baos.toByteArray())
                        zos.closeEntry()
                    } finally {
                        partDoc.close()
                    }
                }
            }
            return groups.size
        }
    }

    // --- Organize Pages ---

    fun exportOrganizedPdf(
        context: Context,
        input: File,
        items: List<PdfOrganizerPageItem>,
        output: OutputStream
    ): Int {
        ensureInit(context)
        PDDocument.load(input).use { src ->
            val out = PDDocument()
            try {
                for (item in items) {
                    if (item.isBlank || item.originalPageIndex < 0) {
                        val blank = PDPage(PDRectangle.A4)
                        blank.rotation = item.rotationDeg % 360
                        out.addPage(blank)
                    } else if (item.originalPageIndex < src.numberOfPages) {
                        val imported = out.importPage(src.getPage(item.originalPageIndex))
                        imported.rotation = (imported.rotation + item.rotationDeg) % 360
                    }
                }
                val count = out.numberOfPages
                out.save(output)
                return count
            } finally {
                out.close()
            }
        }
    }

    // --- Compress PDF (real page rasterize + JPEG recompress; reports actual bytes) ---

    fun compressPdf(
        context: Context,
        input: File,
        output: OutputStream,
        targetWidthPx: Int = 1200,
        jpegQuality: Int = 65
    ): Pair<Long, Int> {
        ensureInit(context)
        val tempOut = File.createTempFile("compressed_", ".pdf", context.cacheDir)
        try {
            val pageCount = getPageCount(input)
            val doc = PdfDocument()
            try {
                for (i in 0 until pageCount) {
                    val bmp = renderPageBitmap(input, i, targetWidthPx = targetWidthPx)
                    val jpgBytes = ByteArrayOutputStream().use { bos ->
                        bmp.compress(Bitmap.CompressFormat.JPEG, jpegQuality.coerceIn(20, 95), bos)
                        bos.toByteArray()
                    }
                    bmp.recycle()
                    val decoded = BitmapFactory.decodeByteArray(jpgBytes, 0, jpgBytes.size)
                    val page = doc.startPage(PdfDocument.PageInfo.Builder(595, (595f * decoded.height / max(1, decoded.width)).toInt().coerceAtLeast(100), i + 1).create())
                    page.canvas.drawBitmap(decoded, null, android.graphics.Rect(0, 0, page.info.pageWidth, page.info.pageHeight), null)
                    decoded.recycle()
                    doc.finishPage(page)
                }
                tempOut.outputStream().use { doc.writeTo(it) }
            } finally {
                runCatching { doc.close() }
            }
            val finalSize = tempOut.length()
            tempOut.inputStream().use { it.copyTo(output) }
            return finalSize to pageCount
        } finally {
            tempOut.delete()
        }
    }

    // --- Real PDF Encryption / Decryption (AES-128 via PDFBox) ---

    fun encryptPdf(
        context: Context,
        input: File,
        output: OutputStream,
        userPassword: String,
        ownerPassword: String,
        allowPrint: Boolean = true,
        allowCopy: Boolean = false,
        allowModify: Boolean = false
    ): Boolean {
        ensureInit(context)
        require(userPassword.isNotEmpty() || ownerPassword.isNotEmpty()) { "Enter at least a user or owner password." }
        val verifyFile = File.createTempFile("enc_check_", ".pdf", context.cacheDir)
        try {
            PDDocument.load(input).use { doc ->
                val perms = AccessPermission().apply {
                    setCanPrint(allowPrint)
                    setCanExtractContent(allowCopy)
                    setCanModify(allowModify)
                    setCanAssembleDocument(allowModify)
                }
                val owner = ownerPassword.ifBlank { userPassword }
                val spp = StandardProtectionPolicy(owner, userPassword, perms).apply {
                    encryptionKeyLength = 128
                }
                doc.protect(spp)
                verifyFile.outputStream().use { doc.save(it) }
            }
            // Honestly verify that the output file actually requires decryption
            val isActuallyEncrypted = runCatching {
                PDDocument.load(verifyFile).use { it.isEncrypted }
            }.getOrElse { true }
            if (!isActuallyEncrypted) {
                error("Encryption verification failed — output was not encrypted.")
            }
            verifyFile.inputStream().use { it.copyTo(output) }
            return true
        } finally {
            verifyFile.delete()
        }
    }

    fun decryptPdf(
        context: Context,
        input: File,
        output: OutputStream,
        password: String
    ) {
        ensureInit(context)
        PDDocument.load(input, password).use { doc ->
            doc.isAllSecurityToBeRemoved = true
            doc.save(output)
        }
    }

    // --- Watermark Studio ---

    fun addTextWatermark(
        context: Context,
        input: File,
        output: OutputStream,
        watermarkText: String,
        opacity: Float = 0.25f,
        fontSize: Float = 42f,
        rotationDeg: Float = 45f,
        tiled: Boolean = false,
        pageRangeSpec: String = "",
        colorHex: String = "#0F766E"
    ) {
        ensureInit(context)
        val c = runCatching { Color.parseColor(colorHex) }.getOrDefault(Color.DKGRAY)
        PDDocument.load(input).use { doc ->
            val targets = parsePageRange(pageRangeSpec, doc.numberOfPages).toSet()
            for (i in 0 until doc.numberOfPages) {
                if (i !in targets) continue
                val page = doc.getPage(i)
                val box = page.mediaBox
                PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                    val gs = PDExtendedGraphicsState().apply { nonStrokingAlphaConstant = opacity.coerceIn(0.05f, 1f) }
                    cs.setGraphicsStateParameters(gs)
                    cs.setNonStrokingColor(Color.red(c) / 255f, Color.green(c) / 255f, Color.blue(c) / 255f)
                    val font = PDType1Font.HELVETICA_BOLD
                    val rad = Math.toRadians(rotationDeg.toDouble())
                    if (tiled) {
                        var y = 80f
                        while (y < box.height) {
                            var x = 60f
                            while (x < box.width) {
                                cs.beginText()
                                cs.setFont(font, (fontSize * 0.65f).coerceAtLeast(12f))
                                cs.setTextMatrix(PdfMatrix.getRotateInstance(rad, x, y))
                                cs.showText(sanitizePdfWinAnsi(watermarkText))
                                cs.endText()
                                x += 220f
                            }
                            y += 180f
                        }
                    } else {
                        cs.beginText()
                        cs.setFont(font, fontSize.coerceIn(12f, 120f))
                        cs.setTextMatrix(PdfMatrix.getRotateInstance(rad, box.width * 0.22f, box.height * 0.42f))
                        cs.showText(sanitizePdfWinAnsi(watermarkText))
                        cs.endText()
                    }
                }
            }
            doc.save(output)
        }
    }

    // --- Overlays / Editor / Sign & Stamp ---

    fun applyOverlaysAndSignature(
        context: Context,
        input: File,
        output: OutputStream,
        overlays: List<PdfPageOverlay> = emptyList(),
        signatureBitmap: Bitmap? = null,
        signaturePageIndex: Int = 0,
        sigXFraction: Float = 0.55f,
        sigYFraction: Float = 0.80f,
        sigWidthFraction: Float = 0.30f
    ) {
        ensureInit(context)
        PDDocument.load(input).use { doc ->
            // Apply vector text / shape / highlight overlays
            overlays.groupBy { it.pageIndex }.forEach { (pIdx, items) ->
                if (pIdx !in 0 until doc.numberOfPages) return@forEach
                val page = doc.getPage(pIdx)
                val box = page.mediaBox
                PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                    for (ov in items) {
                        val c = runCatching { Color.parseColor(ov.colorHex) }.getOrDefault(Color.parseColor("#0F766E"))
                        val x = box.width * ov.xFraction.coerceIn(0f, 0.95f)
                        val w = box.width * ov.widthFraction.coerceIn(0.05f, 0.9f)
                        val h = box.height * ov.heightFraction.coerceIn(0.02f, 0.5f)
                        val yTop = box.height * (1f - ov.yFraction.coerceIn(0f, 0.95f))
                        when (ov.kind) {
                            "HIGHLIGHT" -> {
                                val gs = PDExtendedGraphicsState().apply { nonStrokingAlphaConstant = 0.30f }
                                cs.setGraphicsStateParameters(gs)
                                cs.setNonStrokingColor(Color.red(c) / 255f, Color.green(c) / 255f, Color.blue(c) / 255f)
                                cs.addRect(x, yTop - h, w, h)
                                cs.fill()
                                cs.setGraphicsStateParameters(PDExtendedGraphicsState().apply { nonStrokingAlphaConstant = 1f })
                            }
                            "RECT" -> {
                                cs.setStrokingColor(Color.red(c) / 255f, Color.green(c) / 255f, Color.blue(c) / 255f)
                                cs.setLineWidth(1.5f)
                                cs.addRect(x, yTop - h, w, h)
                                cs.stroke()
                            }
                            else -> {
                                cs.beginText()
                                cs.setFont(PDType1Font.HELVETICA_BOLD, ov.fontSize.coerceIn(8f, 48f))
                                cs.setNonStrokingColor(Color.red(c) / 255f, Color.green(c) / 255f, Color.blue(c) / 255f)
                                cs.newLineAtOffset(x, yTop)
                                cs.showText(sanitizePdfWinAnsi(ov.text))
                                cs.endText()
                            }
                        }
                    }
                }
            }

            // Stamp handwritten/typed signature image
            if (signatureBitmap != null && signaturePageIndex in 0 until doc.numberOfPages) {
                val page = doc.getPage(signaturePageIndex)
                val box = page.mediaBox
                val pdImg = LosslessFactory.createFromImage(doc, signatureBitmap)
                val targetW = box.width * sigWidthFraction.coerceIn(0.10f, 0.80f)
                val targetH = targetW * (signatureBitmap.height.toFloat() / max(1, signatureBitmap.width))
                val x = box.width * sigXFraction.coerceIn(0f, 0.9f)
                val y = box.height * (1f - sigYFraction.coerceIn(0.05f, 0.98f)) - targetH
                PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                    cs.drawImage(pdImg, x, max(8f, y), targetW, targetH)
                }
            }

            doc.save(output)
        }
    }

    // --- Text Extraction & Stats ---

    fun extractTextPerPage(context: Context, file: File, pageRangeSpec: String = "", password: String = ""): List<Pair<Int, String>> {
        ensureInit(context)
        val doc = if (password.isNotEmpty()) PDDocument.load(file, password) else PDDocument.load(file)
        doc.use {
            val targets = parsePageRange(pageRangeSpec, it.numberOfPages)
            val stripper = PDFTextStripper()
            return targets.map { idx ->
                stripper.startPage = idx + 1
                stripper.endPage = idx + 1
                (idx + 1) to stripper.getText(it).trim()
            }
        }
    }

    fun computeTextStats(text: String, pageCount: Int = 1): PdfTextStats {
        val trimmed = text.trim()
        val words = if (trimmed.isEmpty()) 0 else trimmed.split(Regex("\\s+")).size
        val lines = if (trimmed.isEmpty()) 0 else trimmed.lines().size
        val readingMin = max(if (words > 0) 1 else 0, ceil(words / 220.0).toInt())
        return PdfTextStats(words = words, characters = text.length, lines = lines, pages = pageCount, readingMinutes = readingMin)
    }

    // --- Heuristic Table Extractor ---

    fun extractTables(context: Context, file: File): List<PdfExtractedTable> {
        val pages = extractTextPerPage(context, file)
        return pages.mapNotNull { (pageNum, text) ->
            val rows = text.lines()
                .map { it.trimEnd() }
                .filter { it.isNotBlank() }
                .mapNotNull { line ->
                    val cols = when {
                        line.contains('\t') -> line.split('\t').map { it.trim() }
                        line.contains('|') -> line.split('|').map { it.trim() }.filter { it.isNotEmpty() }
                        Regex("""\s{2,}""").containsMatchIn(line) -> line.split(Regex("""\s{2,}""")).map { it.trim() }
                        else -> null
                    }
                    if (cols != null && cols.size >= 2) cols else null
                }
            if (rows.size >= 2) PdfExtractedTable(pageIndex = pageNum - 1, rows = rows) else null
        }
    }

    // --- PDF Compare (Text Diff per page) ---

    fun comparePdfs(context: Context, fileA: File, fileB: File): PdfCompareResult {
        val pagesA = extractTextPerPage(context, fileA).toMap()
        val pagesB = extractTextPerPage(context, fileB).toMap()
        val maxPages = max(pagesA.size, pagesB.size)
        var added = 0
        var removed = 0
        var unchanged = 0
        val diffs = mutableListOf<Pair<Int, List<PdfDiffLine>>>()

        for (p in 1..maxPages) {
            val linesA = pagesA[p].orEmpty().lines().map { it.trim() }.filter { it.isNotEmpty() }
            val linesB = pagesB[p].orEmpty().lines().map { it.trim() }.filter { it.isNotEmpty() }
            val setA = linesA.toSet()
            val setB = linesB.toSet()
            val pageLines = mutableListOf<PdfDiffLine>()
            linesA.forEach { l ->
                if (l in setB) {
                    unchanged++
                    pageLines.add(PdfDiffLine("SAME", l))
                } else {
                    removed++
                    pageLines.add(PdfDiffLine("REMOVED", l))
                }
            }
            linesB.forEach { l ->
                if (l !in setA) {
                    added++
                    pageLines.add(PdfDiffLine("ADDED", l))
                }
            }
            diffs.add(p to pageLines)
        }
        return PdfCompareResult(pagesA.size, pagesB.size, added, removed, unchanged, diffs)
    }

    // --- Images -> PDF ---

    fun createPdfFromImages(
        context: Context,
        images: List<Bitmap>,
        output: OutputStream,
        pageSizeName: String = "A4", // A4, LETTER, FIT
        landscape: Boolean = false,
        marginPx: Float = 24f,
        jpegQuality: Int = 85
    ): Int {
        val doc = PdfDocument()
        try {
            images.forEachIndexed { idx, src ->
                val baseW = when (pageSizeName) {
                    "LETTER" -> 612
                    "FIT" -> src.width.coerceIn(200, 1600)
                    else -> 595
                }
                val baseH = when (pageSizeName) {
                    "LETTER" -> 792
                    "FIT" -> src.height.coerceIn(200, 2200)
                    else -> 842
                }
                val pw = if (landscape && pageSizeName != "FIT") baseH else baseW
                val ph = if (landscape && pageSizeName != "FIT") baseW else baseH
                val page = doc.startPage(PdfDocument.PageInfo.Builder(pw, ph, idx + 1).create())
                val c = page.canvas
                c.drawColor(Color.WHITE)

                val availW = max(20f, pw - marginPx * 2)
                val availH = max(20f, ph - marginPx * 2)
                val scale = min(availW / max(1, src.width), availH / max(1, src.height))
                val dw = src.width * scale
                val dh = src.height * scale
                val left = (pw - dw) / 2f
                val top = (ph - dh) / 2f

                // Compress via JPEG for sensible file sizes
                val jpg = ByteArrayOutputStream().use { bos ->
                    src.compress(Bitmap.CompressFormat.JPEG, jpegQuality.coerceIn(30, 100), bos)
                    bos.toByteArray()
                }
                val compressed = BitmapFactory.decodeByteArray(jpg, 0, jpg.size)
                c.drawBitmap(compressed, null, android.graphics.RectF(left, top, left + dw, top + dh), Paint(Paint.FILTER_BITMAP_FLAG))
                compressed.recycle()
                doc.finishPage(page)
            }
            doc.writeTo(output)
            return images.size
        } finally {
            runCatching { doc.close() }
        }
    }

    // --- PDF -> Images ZIP ---

    fun exportPdfPagesToImageZip(
        file: File,
        pageRangeSpec: String,
        asPng: Boolean,
        dpiWidthPx: Int,
        outputZip: OutputStream
    ): Int {
        val total = getPageCount(file)
        val targets = parsePageRange(pageRangeSpec, total)
        val ext = if (asPng) "png" else "jpg"
        val fmt = if (asPng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
        ZipOutputStream(outputZip).use { zos ->
            targets.forEach { idx ->
                val bmp = renderPageBitmap(file, idx, targetWidthPx = dpiWidthPx)
                val bos = ByteArrayOutputStream()
                bmp.compress(fmt, if (asPng) 100 else 90, bos)
                bmp.recycle()
                zos.putNextEntry(ZipEntry("page_${idx + 1}.$ext"))
                zos.write(bos.toByteArray())
                zos.closeEntry()
            }
        }
        return targets.size
    }

    // --- Searchable PDF from OCR text ---

    fun createSearchablePdfFromPages(
        context: Context,
        pages: List<Pair<Bitmap, String>>,
        output: OutputStream
    ): Int {
        ensureInit(context)
        val doc = PDDocument()
        try {
            pages.forEach { (bmp, text) ->
                val pw = 595f
                val ph = (pw * bmp.height / max(1, bmp.width)).coerceAtLeast(200f)
                val page = PDPage(PDRectangle(pw, ph))
                doc.addPage(page)
                val pdImg = JPEGFactory.createFromImage(doc, bmp, 0.80f)
                PDPageContentStream(doc, page).use { cs ->
                    cs.drawImage(pdImg, 0f, 0f, pw, ph)
                    if (text.isNotBlank()) {
                        val gs = PDExtendedGraphicsState().apply { nonStrokingAlphaConstant = 0.01f }
                        cs.setGraphicsStateParameters(gs)
                        cs.beginText()
                        cs.setFont(PDType1Font.HELVETICA, 8f)
                        cs.newLineAtOffset(12f, ph - 20f)
                        val lines = text.lines().take(60)
                        lines.forEach { line ->
                            cs.showText(sanitizePdfWinAnsi(line.take(110)))
                            cs.newLineAtOffset(0f, -11f)
                        }
                        cs.endText()
                    }
                }
            }
            val count = doc.numberOfPages
            doc.save(output)
            return count
        } finally {
            doc.close()
        }
    }

    /** Replaces non-WinAnsi chars cleanly so PDFBox Type1 Helvetica never throws. */
    fun sanitizePdfWinAnsi(text: String): String =
        text.map { ch -> if (ch.code in 32..126 || ch.code in 160..255) ch else ' ' }.joinToString("")
}
