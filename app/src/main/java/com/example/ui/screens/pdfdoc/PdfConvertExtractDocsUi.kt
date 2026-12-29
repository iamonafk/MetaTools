package com.example.ui.screens.pdfdoc

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.pdfdoc.OfficeAndTextEngine
import com.example.data.pdfdoc.PdfCoreEngine
import com.example.data.pdfdoc.PdfDocStore
import com.example.data.pdfdoc.PdfOcrEngine
import com.example.data.qr.QrDecoder
import com.example.model.DocFileRecord
import com.example.model.DocTemplateItem
import com.example.model.PdfDocToolId
import com.example.model.PdfExtractedTable
import com.example.ui.screens.tools.ToolBadgeChip
import com.example.ui.screens.tools.ToolPrimaryButton
import com.example.ui.screens.tools.ToolSecondaryButton
import com.example.ui.screens.tools.ToolSectionCard
import com.example.ui.screens.tools.ToolTextField
import com.example.ui.screens.tools.copyToolText
import com.example.ui.screens.tools.formatToolTimestamp
import com.example.ui.screens.tools.queryUriDisplayName
import com.example.ui.screens.tools.readUriTextSafe
import com.example.ui.screens.tools.writeUriTextSafe
import com.example.ui.theme.LocalMetaTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// --- #6 PDF to Word Converter ---

@Composable
fun PdfToWordScreen(toolId: PdfDocToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeFile by remember { mutableStateOf<File?>(null) }
    var docName by remember { mutableStateOf("") }
    var extractedText by remember { mutableStateOf("") }
    var isBusy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            isBusy = true
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val tmp = PdfCoreEngine.copyUriToTempFile(context, uri, "p2w_")
                        val text = PdfCoreEngine.extractTextPerPage(context, tmp).joinToString("\n\n") { (p, t) -> "## Page $p\n\n$t" }
                        Triple(tmp, queryUriDisplayName(context, uri), text)
                    }
                }
                isBusy = false
                res.onSuccess { (f, n, txt) ->
                    activeFile = f; docName = n; extractedText = txt
                    status = if (txt.replace("## Page", "").isBlank()) "No selectable text found — run PDF OCR Scanner first for scanned PDFs." else "Extracted text ready to save as .docx."
                }.onFailure { error = it.message }
            }
        }
    }

    val saveDocx = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.wordprocessingml.document")) { uri ->
        if (uri != null) {
            isBusy = true
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                            OfficeAndTextEngine.writeDocx(docName.substringBeforeLast('.'), extractedText, out)
                        } ?: error("Cannot write DOCX.")
                    }
                }
                isBusy = false
                res.onSuccess { status = "Exported editable .docx file!" }.onFailure { error = it.message }
            }
        }
    }

    PdfDocToolScaffold(toolId, onBack, modifier, isBusy, statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null }) {
        ToolSectionCard(title = "Convert PDF → Editable Word (.docx)", subtitle = "Preserves extracted headings, page breaks & paragraphs. Scanned image PDFs require OCR first.") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolPrimaryButton("Open PDF", icon = Icons.Default.FolderOpen, onClick = { picker.launch(arrayOf("application/pdf")) })
                ToolPrimaryButton("Export .docx", icon = Icons.Default.Download, enabled = activeFile != null && extractedText.isNotBlank(), onClick = {
                    saveDocx.launch("${docName.substringBeforeLast('.').ifBlank { "converted" }}.docx")
                })
            }
            if (extractedText.isNotBlank()) {
                ToolTextField(value = extractedText, onValueChange = { extractedText = it }, label = "Preview / Edit Before Export", minLines = 6, maxLines = 14)
            }
        }
    }
}

// --- #7 Word to PDF Converter ---

@Composable
fun WordToPdfScreen(toolId: PdfDocToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var docTitle by remember { mutableStateOf("Document") }
    var docText by remember { mutableStateOf("") }
    var isBusy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            isBusy = true
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val txt = context.contentResolver.openInputStream(uri)?.use { OfficeAndTextEngine.readDocxText(it) } ?: error("Cannot read DOCX.")
                        queryUriDisplayName(context, uri).substringBeforeLast('.') to txt
                    }
                }
                isBusy = false
                res.onSuccess { (t, body) -> docTitle = t; docText = body; status = "Loaded DOCX ($t)." }.onFailure { error = it.message }
            }
        }
    }

    val savePdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) {
            isBusy = true
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                            OfficeAndTextEngine.exportTextToPdf(docTitle, docText, out)
                        } ?: error("Cannot write PDF.")
                    }
                }
                isBusy = false
                res.onSuccess { pages -> status = "Exported PDF ($pages page(s))." }.onFailure { error = it.message }
            }
        }
    }

    PdfDocToolScaffold(toolId, onBack, modifier, isBusy, statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null }) {
        ToolSectionCard(title = "Convert Word (.docx) → PDF", subtitle = "Renders headings, paragraphs, lists & table rows into a multi-page A4 PDF.") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolPrimaryButton("Open .docx", icon = Icons.Default.FolderOpen, onClick = { picker.launch(arrayOf("*/*")) })
                ToolPrimaryButton("Export PDF", icon = Icons.Default.Download, enabled = docText.isNotBlank(), onClick = { savePdf.launch("$docTitle.pdf") })
            }
            if (docText.isNotBlank()) ToolTextField(value = docText, onValueChange = { docText = it }, label = "Extracted Content", minLines = 6, maxLines = 14)
        }
    }
}

// --- #8 PDF to Image Converter ---

@Composable
fun PdfToImageScreen(toolId: PdfDocToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    val scope = rememberCoroutineScope()
    var activeFile by remember { mutableStateOf<File?>(null) }
    var docName by remember { mutableStateOf("") }
    var pageCount by remember { mutableIntStateOf(0) }
    var rangeSpec by remember { mutableStateOf("") }
    var asPng by remember { mutableStateOf(true) }
    var dpiWidth by remember { mutableIntStateOf(1240) }
    var isBusy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    val tmp = PdfCoreEngine.copyUriToTempFile(context, uri, "p2i_")
                    Triple(tmp, queryUriDisplayName(context, uri), PdfCoreEngine.getPageCount(tmp))
                }
            }.onSuccess { (f, n, c) -> activeFile = f; docName = n; pageCount = c }
                .onFailure { error = it.message }
        }
    }

    val saveZip = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        val f = activeFile ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            isBusy = true
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                            PdfCoreEngine.exportPdfPagesToImageZip(f, rangeSpec, asPng, dpiWidth, out)
                        } ?: error("Cannot write ZIP.")
                    }
                }
                isBusy = false
                res.onSuccess { c -> status = "Exported $c page image(s) in ZIP." }.onFailure { error = it.message }
            }
        }
    }

    PdfDocToolScaffold(toolId, onBack, modifier, isBusy, statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null }) {
        ToolSectionCard(title = if (docName.isBlank()) "Select PDF to Convert" else "$docName ($pageCount pages)") {
            ToolPrimaryButton("Open PDF", icon = Icons.Default.FolderOpen, onClick = { picker.launch(arrayOf("application/pdf")) })
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = asPng, onClick = { asPng = true }, label = { Text("PNG (Sharp)", fontSize = 11.5.sp) })
                FilterChip(selected = !asPng, onClick = { asPng = false }, label = { Text("JPG (Compact)", fontSize = 11.5.sp) })
            }
            ToolTextField(value = rangeSpec, onValueChange = { rangeSpec = it }, label = "Pages (blank = all, e.g. 1-4)", singleLine = true)
            Text("Resolution Width: ${dpiWidth}px", color = theme.textSecondary, fontSize = 12.sp)
            Slider(value = dpiWidth.toFloat(), onValueChange = { dpiWidth = it.toInt() }, valueRange = 800f..2200f)
            ToolPrimaryButton("Export Images ZIP", icon = Icons.Default.Download, enabled = activeFile != null, onClick = { saveZip.launch("pdf_images.zip") })
        }
    }
}

// --- #9 Image to PDF Maker ---

@Composable
fun ImageToPdfScreen(toolId: PdfDocToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    val scope = rememberCoroutineScope()
    val images = remember { mutableStateListOf<Pair<String, Bitmap>>() }
    var pageSize by remember { mutableStateOf("A4") }
    var landscape by remember { mutableStateOf(false) }
    var quality by remember { mutableIntStateOf(85) }
    var margin by remember { mutableFloatStateOf(24f) }
    var isBusy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
        if (uris.isNotEmpty()) scope.launch {
            isBusy = true
            val loaded = withContext(Dispatchers.IO) {
                uris.mapNotNull { u -> QrDecoder.loadBitmapFromUri(context, u, 1600)?.let { queryUriDisplayName(context, u) to it } }
            }
            isBusy = false
            images.addAll(loaded)
            status = "Added ${loaded.size} image(s)."
        }
    }

    val savePdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null && images.isNotEmpty()) {
            isBusy = true
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                            PdfCoreEngine.createPdfFromImages(context, images.map { it.second }, out, pageSize, landscape, margin, quality)
                        } ?: error("Cannot write PDF.")
                    }
                }
                isBusy = false
                res.onSuccess { c -> status = "Created $c-page PDF from images." }.onFailure { error = it.message }
            }
        }
    }

    PdfDocToolScaffold(toolId, onBack, modifier, isBusy, statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null }) {
        ToolSectionCard(title = "Images Queue (${images.size})") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolPrimaryButton("Pick Images", icon = Icons.Default.Add, onClick = {
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                })
                ToolPrimaryButton("Build PDF", icon = Icons.Default.Download, enabled = images.isNotEmpty(), onClick = { savePdf.launch("images.pdf") })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("A4", "LETTER", "FIT").forEach { s ->
                    FilterChip(selected = pageSize == s, onClick = { pageSize = s }, label = { Text(s, fontSize = 11.5.sp) })
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(landscape, { landscape = it }); Text("Landscape orientation", color = theme.textPrimary, fontSize = 12.5.sp) }
            Text("Margin: ${margin.toInt()}pt • Quality: $quality%", color = theme.textSecondary, fontSize = 12.sp)
            Slider(value = margin, onValueChange = { margin = it }, valueRange = 0f..64f)
            Slider(value = quality.toFloat(), onValueChange = { quality = it.toInt() }, valueRange = 40f..100f)
            images.forEachIndexed { idx, (name, _) ->
                if (idx > 0) HorizontalDivider(color = theme.border)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${idx + 1}. $name", color = theme.textPrimary, fontSize = 12.5.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    IconButton(onClick = { images.removeAt(idx) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Remove", tint = Color(0xFFFF6B6B), modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

// --- #13 PDF OCR Scanner ---

@Composable
fun PdfOcrScannerScreen(toolId: PdfDocToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var recognizedText by remember { mutableStateOf("") }
    var lastBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isBusy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            isBusy = true
            scope.launch {
                val bmp = withContext(Dispatchers.IO) { QrDecoder.loadBitmapFromUri(context, uri, 1800) }
                if (bmp != null) {
                    lastBitmap = bmp
                    PdfOcrEngine.recognizeTextFromBitmap(bmp)
                        .onSuccess { recognizedText = it; status = "Offline OCR completed (${it.length} chars)." }
                        .onFailure { error = "OCR failed: ${it.message}" }
                } else error = "Could not load image."
                isBusy = false
            }
        }
    }

    val pickPdf = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            isBusy = true
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val tmp = PdfCoreEngine.copyUriToTempFile(context, uri, "ocr_")
                        val pages = minOf(PdfCoreEngine.getPageCount(tmp), 10)
                        val sb = StringBuilder()
                        var firstBmp: Bitmap? = null
                        for (i in 0 until pages) {
                            val bmp = PdfCoreEngine.renderPageBitmap(tmp, i, 1400)
                            if (i == 0) firstBmp = bmp
                            val txt = PdfOcrEngine.recognizeTextFromBitmap(bmp).getOrDefault("")
                            sb.append("=== Page ${i + 1} ===\n").append(txt).append("\n\n")
                            if (i > 0) bmp.recycle()
                        }
                        firstBmp to sb.toString().trim()
                    }
                }
                isBusy = false
                res.onSuccess { (bmp, txt) -> lastBitmap = bmp; recognizedText = txt; status = "OCR processed up to 10 pages offline." }
                    .onFailure { error = it.message }
            }
        }
    }

    val saveSearchablePdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val bmp = lastBitmap ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            isBusy = true
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                            PdfCoreEngine.createSearchablePdfFromPages(context, listOf(bmp to recognizedText), out)
                        } ?: error("Cannot write PDF.")
                    }
                }
                isBusy = false
                res.onSuccess { status = "Searchable PDF saved!" }.onFailure { error = it.message }
            }
        }
    }

    PdfDocToolScaffold(toolId, onBack, modifier, isBusy, busyLabel = "Running on-device OCR…", statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null }) {
        ToolSectionCard(title = "Offline On-Device OCR", subtitle = "Bundled ML Kit Latin-script model runs 100% locally with zero uploads.") {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolPrimaryButton("Scan Image", onClick = { pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) })
                ToolSecondaryButton("Scan PDF (first 10p)", onClick = { pickPdf.launch(arrayOf("application/pdf")) })
            }
            if (recognizedText.isNotBlank()) {
                ToolTextField(value = recognizedText, onValueChange = { recognizedText = it }, label = "Recognized Text", minLines = 6, maxLines = 16)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToolPrimaryButton("Copy Text", icon = Icons.Default.ContentCopy, onClick = { status = copyToolText(context, "OCR Text", recognizedText) })
                    ToolSecondaryButton("Save Searchable PDF", icon = Icons.Default.Download, enabled = lastBitmap != null, onClick = { saveSearchablePdf.launch("ocr_searchable.pdf") })
                }
            }
        }
    }
}

// --- #14 PDF Text Extractor ---

@Composable
fun PdfTextExtractorScreen(toolId: PdfDocToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    val scope = rememberCoroutineScope()
    var rangeSpec by remember { mutableStateOf("") }
    var text by remember { mutableStateOf("") }
    var pageCount by remember { mutableIntStateOf(0) }
    var isBusy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            isBusy = true
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val tmp = PdfCoreEngine.copyUriToTempFile(context, uri, "txt_")
                        val pages = PdfCoreEngine.extractTextPerPage(context, tmp, rangeSpec)
                        pages.size to pages.joinToString("\n\n") { (p, t) -> "--- Page $p ---\n$t" }
                    }
                }
                isBusy = false
                res.onSuccess { (c, body) -> pageCount = c; text = body; status = "Extracted text from $c page(s)." }
                    .onFailure { error = it.message }
            }
        }
    }

    val saveTxt = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) writeUriTextSafe(context, uri, text).onSuccess { status = "Saved TXT." }.onFailure { error = it.message }
    }

    val stats = remember(text, pageCount) { PdfCoreEngine.computeTextStats(text, pageCount) }

    PdfDocToolScaffold(toolId, onBack, modifier, isBusy, statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null }) {
        ToolSectionCard(title = "Extract Selectable Text") {
            ToolTextField(value = rangeSpec, onValueChange = { rangeSpec = it }, label = "Page range (blank = all)", singleLine = true)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolPrimaryButton("Open PDF", icon = Icons.Default.FolderOpen, onClick = { picker.launch(arrayOf("application/pdf")) })
                ToolSecondaryButton("Copy", icon = Icons.Default.ContentCopy, enabled = text.isNotBlank(), onClick = { status = copyToolText(context, "PDF Text", text) })
                ToolSecondaryButton("Export TXT", icon = Icons.Default.Download, enabled = text.isNotBlank(), onClick = { saveTxt.launch("extracted.txt") })
            }
            if (text.isNotBlank()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ToolBadgeChip("${stats.words} words")
                    ToolBadgeChip("${stats.characters} chars")
                    ToolBadgeChip("~${stats.readingMinutes} min read")
                }
                ToolTextField(value = text, onValueChange = { text = it }, label = "Extracted Output", minLines = 6, maxLines = 16, monospace = true)
            }
        }
    }
}

// --- #15 PDF Table Extractor ---

@Composable
fun PdfTableExtractorScreen(toolId: PdfDocToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    val scope = rememberCoroutineScope()
    var tables by remember { mutableStateOf(emptyList<PdfExtractedTable>()) }
    var isBusy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            isBusy = true
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val tmp = PdfCoreEngine.copyUriToTempFile(context, uri, "tbl_")
                        PdfCoreEngine.extractTables(context, tmp)
                    }
                }
                isBusy = false
                res.onSuccess { tables = it; status = "Detected ${it.size} table(s)." }.onFailure { error = it.message }
            }
        }
    }

    val saveCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null && tables.isNotEmpty()) {
            val allRows = tables.flatMap { it.rows }
            writeUriTextSafe(context, uri, OfficeAndTextEngine.rowsToCsv(allRows))
                .onSuccess { status = "Exported CSV." }.onFailure { error = it.message }
        }
    }
    val saveXlsx = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")) { uri ->
        if (uri != null && tables.isNotEmpty()) {
            isBusy = true
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                            OfficeAndTextEngine.writeXlsx(tables.flatMap { it.rows }, out)
                        } ?: error("Cannot write XLSX.")
                    }
                }
                isBusy = false
                res.onSuccess { status = "Exported genuine .xlsx spreadsheet!" }.onFailure { error = it.message }
            }
        }
    }

    PdfDocToolScaffold(toolId, onBack, modifier, isBusy, statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null }) {
        ToolSectionCard(title = "Detect & Export PDF Tables", subtitle = "Heuristic column detection for structured/aligned PDF text → CSV or XLSX.") {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolPrimaryButton("Open PDF", icon = Icons.Default.FolderOpen, onClick = { picker.launch(arrayOf("application/pdf")) })
                ToolSecondaryButton("Export CSV", enabled = tables.isNotEmpty(), onClick = { saveCsv.launch("tables.csv") })
                ToolSecondaryButton("Export XLSX", enabled = tables.isNotEmpty(), onClick = { saveXlsx.launch("tables.xlsx") })
            }
            tables.forEachIndexed { idx, t ->
                HorizontalDivider(color = theme.border)
                Text("Table ${idx + 1} (Page ${t.pageIndex + 1}, ${t.rows.size} rows)", color = theme.accent, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                t.rows.take(15).forEach { row ->
                    Text(row.joinToString(" | "), color = theme.textPrimary, fontFamily = FontFamily.Monospace, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

// --- #16 Document Scanner ---

@Composable
fun DocumentScannerScreen(toolId: PdfDocToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    val scope = rememberCoroutineScope()
    val pages = remember { mutableStateListOf<Bitmap>() }
    var filterMode by remember { mutableStateOf("ENHANCED") } // ORIGINAL, ENHANCED, BW
    var contrast by remember { mutableFloatStateOf(1.25f) }
    var isBusy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val galleryPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
        if (uris.isNotEmpty()) {
            isBusy = true
            scope.launch {
                val scanned = withContext(Dispatchers.IO) {
                    uris.mapNotNull { u ->
                        QrDecoder.loadBitmapFromUri(context, u, 1600)?.let { src ->
                            PdfOcrEngine.enhanceScannedPage(src, filterMode, contrast).also { if (it !== src) src.recycle() }
                        }
                    }
                }
                isBusy = false
                pages.addAll(scanned)
                status = "Added ${scanned.size} enhanced page(s)."
            }
        }
    }

    val savePdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null && pages.isNotEmpty()) {
            isBusy = true
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                            PdfCoreEngine.createPdfFromImages(context, pages.toList(), out, "A4", false, 16f, 82)
                        } ?: error("Cannot write PDF.")
                    }
                }
                isBusy = false
                res.onSuccess { c -> status = "Exported scanned PDF ($c pages)." }.onFailure { error = it.message }
            }
        }
    }

    PdfDocToolScaffold(toolId, onBack, modifier, isBusy, statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null }) {
        ToolSectionCard(title = "Clean Document Scanner (${pages.size} pages)", subtitle = "Enhance contrast, remove shadows & export clean multi-page PDF.") {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("ORIGINAL", "ENHANCED", "BW").forEach { m ->
                    FilterChip(selected = filterMode == m, onClick = { filterMode = m }, label = { Text(m, fontSize = 11.5.sp) })
                }
            }
            Text("Contrast: ${String.format(Locale.US, "%.2f", contrast)}x", color = theme.textSecondary, fontSize = 12.sp)
            Slider(value = contrast, onValueChange = { contrast = it }, valueRange = 0.8f..2.0f)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolPrimaryButton("Add Pages", icon = Icons.Default.CameraAlt, onClick = {
                    galleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                })
                ToolPrimaryButton("Export PDF", icon = Icons.Default.Download, enabled = pages.isNotEmpty(), onClick = { savePdf.launch("scanned_doc.pdf") })
            }
            if (pages.isNotEmpty()) {
                ToolSecondaryButton("Clear Queue", icon = Icons.Default.Delete, onClick = { pages.clear() })
            }
        }
    }
}

// --- #17 DOCX Document Editor ---

@Composable
fun DocxEditorScreen(toolId: PdfDocToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember(context) { PdfDocStore(context) }
    var title by remember { mutableStateOf(store.loadDraft("docx")?.first ?: "Untitled Document") }
    var body by remember { mutableStateOf(store.loadDraft("docx")?.second ?: "") }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val openDocx = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    val txt = context.contentResolver.openInputStream(uri)?.use { OfficeAndTextEngine.readDocxText(it) } ?: error("Invalid DOCX")
                    queryUriDisplayName(context, uri).substringBeforeLast('.') to txt
                }
            }.onSuccess { (t, b) -> title = t; body = b; status = "Opened $t.docx" }.onFailure { error = it.message }
        }
    }
    val saveDocx = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.wordprocessingml.document")) { uri ->
        if (uri != null) scope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri, "wt")?.use { OfficeAndTextEngine.writeDocx(title, body, it) } ?: error("Write failed")
                }
            }.onSuccess { status = "Saved $title.docx" }.onFailure { error = it.message }
        }
    }
    val savePdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) scope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri, "wt")?.use { OfficeAndTextEngine.exportTextToPdf(title, body, it) } ?: error("Write failed")
                }
            }.onSuccess { status = "Exported PDF." }.onFailure { error = it.message }
        }
    }

    val stats = remember(body) { PdfCoreEngine.computeTextStats(body) }

    PdfDocToolScaffold(toolId, onBack, modifier, statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null }) {
        ToolSectionCard(title = "DOCX Editor", subtitle = "Use # / ## / ### for headings and - for bullets. Draft autosaves locally.") {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolSecondaryButton("Open .docx", icon = Icons.Default.FolderOpen, onClick = { openDocx.launch(arrayOf("*/*")) })
                ToolSecondaryButton("Save Draft", icon = Icons.Default.Save, onClick = { store.saveDraft("docx", title, body); status = "Draft saved locally." })
                ToolPrimaryButton("Save .docx", icon = Icons.Default.Download, onClick = { saveDocx.launch("$title.docx") })
                ToolSecondaryButton("Export PDF", onClick = { savePdf.launch("$title.pdf") })
            }
            ToolTextField(value = title, onValueChange = { title = it }, label = "Document Title", singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ToolBadgeChip("${stats.words} words")
                ToolBadgeChip("${stats.characters} chars")
                ToolBadgeChip("~${stats.readingMinutes} min read")
            }
            ToolTextField(value = body, onValueChange = { body = it }, label = "Document Content", minLines = 10, maxLines = 24)
        }
    }
}

// --- #18 TXT Document Manager ---

@Composable
fun TxtManagerScreen(toolId: PdfDocToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var encoding by remember { mutableStateOf("UTF-8") }
    var find by remember { mutableStateOf("") }
    var replace by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val openTxt = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("Read failed")
                    OfficeAndTextEngine.detectEncodingAndDecode(bytes)
                }
            }.onSuccess { (enc, content) -> encoding = enc; text = content; status = "Loaded as $enc." }.onFailure { error = it.message }
        }
    }
    val saveTxt = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) writeUriTextSafe(context, uri, text).onSuccess { status = "Saved TXT file." }.onFailure { error = it.message }
    }

    PdfDocToolScaffold(toolId, onBack, modifier, statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null }) {
        ToolSectionCard(title = "TXT Manager • Encoding: $encoding") {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolPrimaryButton("Open TXT", icon = Icons.Default.FolderOpen, onClick = { openTxt.launch(arrayOf("text/*", "*/*")) })
                ToolSecondaryButton("Save TXT", icon = Icons.Default.Download, onClick = { saveTxt.launch("document.txt") })
                ToolSecondaryButton("Trim Spaces", onClick = { text = text.lines().joinToString("\n") { it.trim() }; status = "Trimmed lines." })
                ToolSecondaryButton("Sort A–Z", onClick = { text = text.lines().sorted().joinToString("\n"); status = "Sorted lines." })
                ToolSecondaryButton("Dedupe Lines", onClick = { text = text.lines().distinct().joinToString("\n"); status = "Removed duplicate lines." })
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ToolTextField(value = find, onValueChange = { find = it }, label = "Find", singleLine = true, modifier = Modifier.weight(1f))
                ToolTextField(value = replace, onValueChange = { replace = it }, label = "Replace", singleLine = true, modifier = Modifier.weight(1f))
                ToolSecondaryButton("Go", enabled = find.isNotEmpty(), onClick = { text = text.replace(find, replace, true); status = "Replaced matches." })
            }
            ToolTextField(value = text, onValueChange = { text = it }, label = "Plain Text (${text.length} chars, ${text.lines().size} lines)", minLines = 8, maxLines = 22, monospace = true)
        }
    }
}

// --- #19 Markdown Editor & Converter ---

@Composable
fun MarkdownEditorScreen(toolId: PdfDocToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var md by remember { mutableStateOf("# Heading\n\nWrite **Markdown** with `code`, lists, and links.\n\n- Item 1\n- Item 2") }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val saveHtml = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/html")) { uri ->
        if (uri != null) writeUriTextSafe(context, uri, OfficeAndTextEngine.markdownToHtml(md)).onSuccess { status = "Exported HTML." }.onFailure { error = it.message }
    }
    val savePdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) scope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri, "wt")?.use { OfficeAndTextEngine.exportTextToPdf("", md, it) } ?: error("Write failed")
                }
            }.onSuccess { status = "Exported PDF." }.onFailure { error = it.message }
        }
    }
    val saveDocx = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.wordprocessingml.document")) { uri ->
        if (uri != null) scope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri, "wt")?.use { OfficeAndTextEngine.writeDocx("", md, it) } ?: error("Write failed")
                }
            }.onSuccess { status = "Exported DOCX." }.onFailure { error = it.message }
        }
    }

    PdfDocToolScaffold(toolId, onBack, modifier, statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null }) {
        ToolSectionCard(title = "Markdown Editor & Exporter") {
            ToolTextField(value = md, onValueChange = { md = it }, label = "Markdown Source", minLines = 10, maxLines = 22, monospace = true)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolPrimaryButton("Export HTML", onClick = { saveHtml.launch("document.html") })
                ToolSecondaryButton("Export PDF", onClick = { savePdf.launch("document.pdf") })
                ToolSecondaryButton("Export DOCX", onClick = { saveDocx.launch("document.docx") })
                ToolSecondaryButton("Copy HTML", icon = Icons.Default.ContentCopy, onClick = { status = copyToolText(context, "HTML", OfficeAndTextEngine.markdownToHtml(md)) })
            }
        }
    }
}

// --- #20 Document Format Converter ---

@Composable
fun DocFormatConverterScreen(toolId: PdfDocToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var content by remember { mutableStateOf("") }
    var targetFmt by remember { mutableStateOf("PDF") } // PDF, DOCX, HTML, TXT, RTF, MD
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val openAny = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val name = queryUriDisplayName(context, uri).lowercase(Locale.ROOT)
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    when {
                        name.endsWith(".docx") -> context.contentResolver.openInputStream(uri)?.use { OfficeAndTextEngine.readDocxText(it) } ?: ""
                        name.endsWith(".pdf") -> {
                            val tmp = PdfCoreEngine.copyUriToTempFile(context, uri, "conv_")
                            PdfCoreEngine.extractTextPerPage(context, tmp).joinToString("\n\n") { it.second }
                        }
                        name.endsWith(".rtf") -> OfficeAndTextEngine.stripRtfToText(readUriTextSafe(context, uri).getOrThrow())
                        else -> readUriTextSafe(context, uri).getOrThrow()
                    }
                }
            }
            res.onSuccess { content = it; status = "Loaded $name." }.onFailure { error = it.message }
        }
    }

    val mime = when (targetFmt) {
        "PDF" -> "application/pdf"
        "DOCX" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "HTML" -> "text/html"
        "RTF" -> "application/rtf"
        else -> "text/plain"
    }

    val saveOut = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(mime)) { uri ->
        if (uri != null) scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                        when (targetFmt) {
                            "PDF" -> OfficeAndTextEngine.exportTextToPdf("", content, out)
                            "DOCX" -> OfficeAndTextEngine.writeDocx("", content, out)
                            "HTML" -> out.write(OfficeAndTextEngine.markdownToHtml(content).toByteArray())
                            "RTF" -> out.write(OfficeAndTextEngine.textToRtf(content).toByteArray())
                            else -> out.write(content.toByteArray())
                        }
                    } ?: error("Cannot write output.")
                }
            }
            res.onSuccess { status = "Converted & saved as .$targetFmt." }.onFailure { error = it.message }
        }
    }

    PdfDocToolScaffold(toolId, onBack, modifier, statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null }) {
        ToolSectionCard(title = "Universal Document Converter", subtitle = "Supports PDF, DOCX, TXT, HTML, Markdown & RTF locally. Complex embedded graphics/styles may simplify to clean text.") {
            ToolPrimaryButton("Open Source File", icon = Icons.Default.FolderOpen, onClick = { openAny.launch(arrayOf("*/*")) })
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("PDF", "DOCX", "HTML", "MD", "RTF", "TXT").forEach { f ->
                    FilterChip(selected = targetFmt == f, onClick = { targetFmt = f }, label = { Text(f, fontSize = 11.5.sp) })
                }
            }
            if (content.isNotBlank()) ToolTextField(value = content, onValueChange = { content = it }, label = "Content Preview", minLines = 6, maxLines = 14)
            ToolPrimaryButton("Convert & Save .$targetFmt", icon = Icons.Default.Download, enabled = content.isNotBlank(), onClick = {
                saveOut.launch("converted.${targetFmt.lowercase(Locale.ROOT)}")
            })
        }
    }
}

// --- #24 Document Template Maker ---

@Composable
fun DocTemplateMakerScreen(toolId: PdfDocToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember(context) { PdfDocStore(context) }
    var templates by remember { mutableStateOf(OfficeAndTextEngine.builtInTemplates() + store.loadPrefs().customTemplates) }
    var title by remember { mutableStateOf("Quarterly Release") }
    var author by remember { mutableStateOf("Askxtylishh") }
    var recipient by remember { mutableStateOf("Team") }
    var body by remember { mutableStateOf(templates.first().body) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val resolved = remember(body, title, author, recipient) {
        val today = SimpleDateFormat("dd.MM.yyyy", Locale.US).format(Date())
        body.replace("{{TITLE}}", title)
            .replace("{{AUTHOR}}", author)
            .replace("{{RECIPIENT}}", recipient)
            .replace("{{DATE}}", today)
    }

    val savePdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) scope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri, "wt")?.use { OfficeAndTextEngine.exportTextToPdf(title, resolved, it) } ?: error("Write failed")
                }
            }.onSuccess { status = "Exported template PDF." }.onFailure { error = it.message }
        }
    }

    PdfDocToolScaffold(toolId, onBack, modifier, statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null }) {
        ToolSectionCard(title = "Choose or Save Template") {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                templates.forEach { t ->
                    FilterChip(selected = false, onClick = { body = t.body; status = "Loaded '${t.name}'." }, label = { Text(t.name, fontSize = 11.5.sp) })
                }
            }
            ToolTextField(value = title, onValueChange = { title = it }, label = "{{TITLE}}", singleLine = true)
            ToolTextField(value = author, onValueChange = { author = it }, label = "{{AUTHOR}}", singleLine = true)
            ToolTextField(value = recipient, onValueChange = { recipient = it }, label = "{{RECIPIENT}}", singleLine = true)
            ToolTextField(value = body, onValueChange = { body = it }, label = "Template Body", minLines = 6, maxLines = 14)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolPrimaryButton("Export PDF", icon = Icons.Default.Download, onClick = { savePdf.launch("${title.replace(' ', '_')}.pdf") })
                ToolSecondaryButton("Save Custom Template", icon = Icons.Default.Save, onClick = {
                    val prefs = store.loadPrefs()
                    val item = DocTemplateItem(name = title.ifBlank { "Custom" }, category = "Custom", body = body, isBuiltIn = false)
                    val nextCustom = prefs.customTemplates + item
                    store.savePrefs(prefs.copy(customTemplates = nextCustom))
                    templates = OfficeAndTextEngine.builtInTemplates() + nextCustom
                    status = "Saved template '${item.name}'."
                })
                ToolSecondaryButton("Copy Filled", icon = Icons.Default.ContentCopy, onClick = { status = copyToolText(context, "Template", resolved) })
            }
        }
    }
}

// --- #25 Document File Manager ---

@Composable
fun DocFileManagerScreen(toolId: PdfDocToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    val scope = rememberCoroutineScope()
    val store = remember(context) { PdfDocStore(context) }
    var files by remember { mutableStateOf(store.loadPrefs().recentFiles) }
    var search by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val addFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) scope.launch {
            val newRecords = withContext(Dispatchers.IO) {
                uris.mapNotNull { uri ->
                    runCatching {
                        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
                        DocFileRecord(
                            uriString = uri.toString(),
                            name = queryUriDisplayName(context, uri),
                            mimeType = context.contentResolver.getType(uri) ?: "application/octet-stream",
                            sizeBytes = bytes.size.toLong(),
                            sha256Short = PdfOcrEngine.sha256Short(bytes)
                        )
                    }.getOrNull()
                }
            }
            val prefs = store.loadPrefs()
            val merged = (newRecords + prefs.recentFiles.filterNot { r -> newRecords.any { it.uriString == r.uriString } }).take(80)
            store.savePrefs(prefs.copy(recentFiles = merged))
            files = merged
            status = "Indexed ${newRecords.size} document(s) with SHA-256 hash."
        }
    }

    val filtered = remember(files, search) {
        files.filter { search.isBlank() || it.name.contains(search, true) }
            .sortedWith(compareByDescending<DocFileRecord> { it.isFavorite }.thenByDescending { it.lastOpenedMs })
    }
    val dupHashes = remember(files) {
        files.filter { it.sha256Short.isNotEmpty() }.groupBy { it.sha256Short }.filter { it.value.size > 1 }.keys
    }

    PdfDocToolScaffold(toolId, onBack, modifier, statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null }) {
        ToolSectionCard(title = "SAF Document File Manager (${files.size} indexed)", subtitle = "Total tracked: ${formatDocBytes(files.sumOf { it.sizeBytes })} • ${dupHashes.size} duplicate hash group(s)") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolPrimaryButton("Index Documents", icon = Icons.Default.Add, onClick = { addFiles.launch(arrayOf("*/*")) })
                ToolSecondaryButton("Clean Temp Cache", icon = Icons.Default.Delete, onClick = {
                    PdfCoreEngine.cleanupWorkspaceTempFiles(context, 0L)
                    status = "Cleared PDF workspace temp cache."
                })
            }
            ToolTextField(value = search, onValueChange = { search = it }, label = "Search documents", singleLine = true)
            filtered.forEachIndexed { i, f ->
                if (i > 0) HorizontalDivider(color = theme.border)
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(f.name, color = theme.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${formatDocBytes(f.sizeBytes)} • SHA:${f.sha256Short.ifBlank { "—" }} • ${formatToolTimestamp(f.lastOpenedMs)}" +
                                if (f.sha256Short in dupHashes) " • DUP" else "",
                            color = if (f.sha256Short in dupHashes) Color(0xFFFFB74D) else theme.textTertiary,
                            fontSize = 11.sp
                        )
                    }
                    IconButton(onClick = {
                        val prefs = store.loadPrefs()
                        val next = prefs.recentFiles.map { if (it.uriString == f.uriString) it.copy(isFavorite = !it.isFavorite) else it }
                        store.savePrefs(prefs.copy(recentFiles = next))
                        files = next
                    }) {
                        Icon(if (f.isFavorite) Icons.Default.Star else Icons.Default.StarBorder, contentDescription = "Favorite", tint = if (f.isFavorite) Color(0xFFFFC107) else theme.textSecondary, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = {
                        val prefs = store.loadPrefs()
                        val next = prefs.recentFiles.filterNot { it.uriString == f.uriString }
                        store.savePrefs(prefs.copy(recentFiles = next))
                        files = next
                    }) {
                        Icon(Icons.Default.Delete, contentDescription = "Remove", tint = Color(0xFFFF6B6B), modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
