package com.example.ui.screens.pdfdoc

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.pdfdoc.PdfCoreEngine
import com.example.data.pdfdoc.PdfDocStore
import com.example.model.DocBookmark
import com.example.model.DocFileRecord
import com.example.model.PdfCompareResult
import com.example.model.PdfDocToolId
import com.example.model.PdfPageOverlay
import com.example.ui.screens.tools.ToolBadgeChip
import com.example.ui.screens.tools.ToolPrimaryButton
import com.example.ui.screens.tools.ToolSecondaryButton
import com.example.ui.screens.tools.ToolSectionCard
import com.example.ui.screens.tools.ToolTextField
import com.example.ui.screens.tools.copyToolText
import com.example.ui.screens.tools.queryUriDisplayName
import com.example.ui.theme.LocalMetaTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// --- #1 PDF Reader Pro ---

@Composable
fun PdfReaderProScreen(
    toolId: PdfDocToolId,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    initialPdfUri: android.net.Uri? = null,
    initialPdfRequestId: Long = 0L
) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    val scope = rememberCoroutineScope()
    val store = remember(context) { PdfDocStore(context) }

    var activeFile by remember { mutableStateOf<File?>(null) }
    var docName by remember { mutableStateOf("") }
    var uriStr by remember { mutableStateOf("") }
    var pageCount by remember { mutableIntStateOf(0) }
    var pageIndex by remember { mutableIntStateOf(0) }
    var rotationDeg by remember { mutableIntStateOf(0) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var nightMode by remember { mutableStateOf(false) }
    var pageBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var searchMatches by remember { mutableStateOf<List<Int>>(emptyList()) }
    var bookmarks by remember { mutableStateOf(store.loadPrefs().bookmarks) }
    var isBusy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    fun loadPdfFromUri(uri: android.net.Uri) {
        isBusy = true
        error = null
        status = null
        searchMatches = emptyList()
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    PdfCoreEngine.cleanupWorkspaceTempFiles(context)
                    val name = queryUriDisplayName(context, uri)
                    val tmp = PdfCoreEngine.copyUriToTempFile(context, uri, "reader_")
                    val count = PdfCoreEngine.getPageCount(tmp)
                    if (count <= 0) error("This PDF contains no readable pages.")
                    val prefs = store.loadPrefs()
                    val rec = DocFileRecord(uri.toString(), name, "application/pdf", tmp.length())
                    store.savePrefs(prefs.copy(recentFiles = (listOf(rec) + prefs.recentFiles.filterNot { it.uriString == uri.toString() }).take(40)))
                    Triple(tmp, name, count)
                }
            }
            isBusy = false
            res.onSuccess { (f, n, c) ->
                activeFile = f
                docName = n
                uriStr = uri.toString()
                pageCount = c
                pageIndex = 0
                rotationDeg = 0
                zoomScale = 1f
                status = "Opened $n ($c page${if (c == 1) "" else "s"})."
            }.onFailure {
                activeFile = null
                pageCount = 0
                pageBitmap = null
                error = com.example.data.pdfdoc.ExternalPdfIntentHandler.classifyPdfLoadError(it)
            }
        }
    }

    LaunchedEffect(initialPdfUri, initialPdfRequestId) {
        if (initialPdfUri != null) {
            loadPdfFromUri(initialPdfUri)
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) loadPdfFromUri(uri)
    }

    LaunchedEffect(activeFile, pageIndex, rotationDeg, nightMode, zoomScale) {
        val f = activeFile ?: return@LaunchedEffect
        isBusy = true
        val widthPx = (960 * zoomScale).toInt().coerceIn(720, 2000)
        val res = withContext(Dispatchers.IO) {
            runCatching { PdfCoreEngine.renderPageBitmap(f, pageIndex, widthPx, rotationDeg, nightMode) }
        }
        isBusy = false
        res.onSuccess { pageBitmap = it }.onFailure {
            error = com.example.data.pdfdoc.ExternalPdfIntentHandler.classifyPdfLoadError(it)
        }
    }

    PdfDocToolScaffold(toolId, onBack, modifier, isBusy, statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null }) {
        ToolSectionCard(title = if (docName.isBlank()) "Open a PDF" else docName) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ToolPrimaryButton("Open PDF", icon = Icons.Default.FolderOpen, onClick = { picker.launch(arrayOf("application/pdf")) })
                if (activeFile != null) {
                    ToolSecondaryButton("Bookmark Page", icon = Icons.Default.Bookmark, onClick = {
                        val bm = DocBookmark(uriString = uriStr, docName = docName, pageIndex = pageIndex, label = "Page ${pageIndex + 1}")
                        val prefs = store.loadPrefs()
                        val next = (listOf(bm) + prefs.bookmarks).take(100)
                        store.savePrefs(prefs.copy(bookmarks = next))
                        bookmarks = next
                        status = "Bookmarked page ${pageIndex + 1}."
                    })
                    ToolSecondaryButton(if (nightMode) "Day Mode" else "Night Mode", icon = Icons.Default.Contrast, onClick = { nightMode = !nightMode })
                }
            }
        }

        if (activeFile != null && pageCount > 0) {
            ToolSectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { if (pageIndex > 0) pageIndex-- }, enabled = pageIndex > 0) {
                        Icon(Icons.Default.ChevronLeft, contentDescription = "Previous page", tint = theme.textPrimary)
                    }
                    Text("Page ${pageIndex + 1} / $pageCount", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    IconButton(onClick = { if (pageIndex < pageCount - 1) pageIndex++ }, enabled = pageIndex < pageCount - 1) {
                        Icon(Icons.Default.ChevronRight, contentDescription = "Next page", tint = theme.textPrimary)
                    }
                    IconButton(onClick = { zoomScale = (zoomScale - 0.25f).coerceAtLeast(0.75f) }) {
                        Icon(Icons.Default.ZoomOut, contentDescription = "Zoom out", tint = theme.textSecondary)
                    }
                    IconButton(onClick = { zoomScale = (zoomScale + 0.25f).coerceAtMost(2.0f) }) {
                        Icon(Icons.Default.ZoomIn, contentDescription = "Zoom in", tint = theme.textSecondary)
                    }
                    IconButton(onClick = { rotationDeg = (rotationDeg + 90) % 360 }) {
                        Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = "Rotate page", tint = theme.accent)
                    }
                }
                pageBitmap?.let { bmp ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "PDF page ${pageIndex + 1}",
                            modifier = Modifier.fillMaxWidth().padding(4.dp)
                        )
                    }
                }
                // Quick jump thumbnail strip
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (0 until minOf(pageCount, 30)).forEach { p ->
                        FilterChip(
                            selected = pageIndex == p,
                            onClick = { pageIndex = p },
                            label = { Text("${p + 1}", fontSize = 11.sp) }
                        )
                    }
                }
            }

            ToolSectionCard(title = "Search Text Inside PDF") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToolTextField(value = searchQuery, onValueChange = { searchQuery = it }, label = "Keyword", singleLine = true, modifier = Modifier.weight(1f))
                    ToolPrimaryButton("Find", enabled = searchQuery.isNotBlank(), onClick = {
                        val f = activeFile ?: return@ToolPrimaryButton
                        isBusy = true
                        scope.launch {
                            val hits = withContext(Dispatchers.IO) {
                                runCatching {
                                    PdfCoreEngine.extractTextPerPage(context, f)
                                        .filter { it.second.contains(searchQuery, true) }
                                        .map { it.first }
                                }.getOrDefault(emptyList())
                            }
                            isBusy = false
                            searchMatches = hits
                            status = if (hits.isEmpty()) "No matches found." else "Found on page(s): ${hits.joinToString(", ")}"
                            if (hits.isNotEmpty()) pageIndex = hits.first() - 1
                        }
                    })
                }
                if (searchMatches.isNotEmpty()) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        searchMatches.forEach { pg ->
                            FilterChip(selected = pageIndex == pg - 1, onClick = { pageIndex = pg - 1 }, label = { Text("p.$pg", fontSize = 11.sp) })
                        }
                    }
                }
            }
        }

        if (bookmarks.isNotEmpty()) {
            ToolSectionCard(title = "Saved Bookmarks (${bookmarks.size})") {
                bookmarks.take(8).forEachIndexed { i, bm ->
                    if (i > 0) HorizontalDivider(color = theme.border)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { if (bm.uriString == uriStr && bm.pageIndex < pageCount) pageIndex = bm.pageIndex }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${bm.docName} — ${bm.label}", color = theme.textPrimary, fontSize = 12.5.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        IconButton(onClick = {
                            val prefs = store.loadPrefs()
                            val next = prefs.bookmarks.filterNot { it.id == bm.id }
                            store.savePrefs(prefs.copy(bookmarks = next))
                            bookmarks = next
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove bookmark", tint = Color(0xFFFF6B6B), modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

// --- #2 PDF Editor ---

@Composable
fun PdfEditorScreen(toolId: PdfDocToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    val scope = rememberCoroutineScope()

    var activeFile by remember { mutableStateOf<File?>(null) }
    var docName by remember { mutableStateOf("") }
    var pageCount by remember { mutableIntStateOf(0) }
    var pageIndex by remember { mutableIntStateOf(0) }
    var overlays by remember { mutableStateOf(emptyList<PdfPageOverlay>()) }
    var ovKind by remember { mutableStateOf("TEXT") }
    var ovText by remember { mutableStateOf("Edited note") }
    var ovX by remember { mutableFloatStateOf(0.10f) }
    var ovY by remember { mutableFloatStateOf(0.15f) }
    var ovSize by remember { mutableFloatStateOf(16f) }
    var isBusy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val tmp = PdfCoreEngine.copyUriToTempFile(context, uri, "edit_")
                        Triple(tmp, queryUriDisplayName(context, uri), PdfCoreEngine.getPageCount(tmp))
                    }
                }
                res.onSuccess { (f, n, c) -> activeFile = f; docName = n; pageCount = c; pageIndex = 0; overlays = emptyList() }
                    .onFailure { error = it.message }
            }
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val f = activeFile ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            isBusy = true
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                            PdfCoreEngine.applyOverlaysAndSignature(context, f, out, overlays = overlays)
                        } ?: error("Cannot write output PDF.")
                    }
                }
                isBusy = false
                res.onSuccess { status = "Saved edited PDF with ${overlays.size} overlay(s)." }
                    .onFailure { error = "Export failed: ${it.message}" }
            }
        }
    }

    PdfDocToolScaffold(toolId, onBack, modifier, isBusy, statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null }) {
        ToolSectionCard(
            title = if (docName.isBlank()) "Select PDF to Edit" else docName,
            subtitle = "Adds real editable overlays (text, highlight, rectangle, comment). Scanned/flattened page text is preserved separately."
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolPrimaryButton("Open PDF", icon = Icons.Default.FolderOpen, onClick = { picker.launch(arrayOf("application/pdf")) })
                ToolPrimaryButton("Export Copy", icon = Icons.Default.Download, enabled = activeFile != null && overlays.isNotEmpty(), onClick = {
                    saveLauncher.launch("edited_${docName.ifBlank { "document.pdf" }}")
                })
            }
        }
        if (activeFile != null) {
            ToolSectionCard(title = "Add Overlay on Page ${pageIndex + 1} / $pageCount") {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("TEXT", "HIGHLIGHT", "RECT", "COMMENT").forEach { k ->
                        FilterChip(selected = ovKind == k, onClick = { ovKind = k }, label = { Text(k, fontSize = 11.5.sp) })
                    }
                }
                if (ovKind == "TEXT" || ovKind == "COMMENT") {
                    ToolTextField(value = ovText, onValueChange = { ovText = it }, label = "Text / Comment", singleLine = true)
                }
                Text("Page: ${pageIndex + 1}", color = theme.textSecondary, fontSize = 12.sp)
                Slider(value = pageIndex.toFloat(), onValueChange = { pageIndex = it.toInt() }, valueRange = 0f..maxOf(0, pageCount - 1).toFloat())
                Text("Horizontal Position: ${(ovX * 100).toInt()}%", color = theme.textSecondary, fontSize = 12.sp)
                Slider(value = ovX, onValueChange = { ovX = it }, valueRange = 0.05f..0.85f)
                Text("Vertical Position: ${(ovY * 100).toInt()}%", color = theme.textSecondary, fontSize = 12.sp)
                Slider(value = ovY, onValueChange = { ovY = it }, valueRange = 0.05f..0.92f)
                Text("Size: ${ovSize.toInt()}pt", color = theme.textSecondary, fontSize = 12.sp)
                Slider(value = ovSize, onValueChange = { ovSize = it }, valueRange = 10f..36f)
                ToolPrimaryButton("Add Overlay", icon = Icons.Default.Add, onClick = {
                    val color = when (ovKind) {
                        "HIGHLIGHT" -> "#FACC15"
                        "RECT" -> "#0F766E"
                        else -> "#111827"
                    }
                    overlays = overlays + PdfPageOverlay(pageIndex = pageIndex, kind = ovKind, xFraction = ovX, yFraction = ovY, text = ovText, fontSize = ovSize, colorHex = color)
                    status = "Queued $ovKind overlay on page ${pageIndex + 1}."
                })
            }

            if (overlays.isNotEmpty()) {
                ToolSectionCard(title = "Queued Overlays (${overlays.size})") {
                    overlays.forEachIndexed { idx, ov ->
                        if (idx > 0) HorizontalDivider(color = theme.border)
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("p.${ov.pageIndex + 1} • ${ov.kind} ${if (ov.text.isNotBlank()) "\"${ov.text}\"" else ""}", color = theme.textPrimary, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                            IconButton(onClick = { overlays = overlays.filterNot { it.id == ov.id } }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete overlay", tint = Color(0xFFFF6B6B), modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

// --- #12 PDF Sign & Stamp ---

@Composable
fun PdfSignStampScreen(toolId: PdfDocToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    val scope = rememberCoroutineScope()

    var activeFile by remember { mutableStateOf<File?>(null) }
    var docName by remember { mutableStateOf("") }
    var pageCount by remember { mutableIntStateOf(0) }
    var targetPage by remember { mutableIntStateOf(0) }
    var sigX by remember { mutableFloatStateOf(0.55f) }
    var sigY by remember { mutableFloatStateOf(0.80f) }
    var sigW by remember { mutableFloatStateOf(0.30f) }
    var stampMode by remember { mutableStateOf("DRAW") } // DRAW, TYPED, DATE, APPROVED
    var typedName by remember { mutableStateOf("Askxtylishh") }
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var currentStroke by remember { mutableStateOf(emptyList<Offset>()) }
    var isBusy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val tmp = PdfCoreEngine.copyUriToTempFile(context, uri, "sign_")
                        Triple(tmp, queryUriDisplayName(context, uri), PdfCoreEngine.getPageCount(tmp))
                    }
                }
                res.onSuccess { (f, n, c) -> activeFile = f; docName = n; pageCount = c; targetPage = c - 1 }
                    .onFailure { error = it.message }
            }
        }
    }

    fun buildStampBitmap(): Bitmap {
        val w = 600
        val h = 200
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = AndroidCanvas(bmp)
        val p = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            color = if (stampMode == "APPROVED") AndroidColor.parseColor("#0F766E") else AndroidColor.parseColor("#111827")
            strokeWidth = 7f
            style = AndroidPaint.Style.STROKE
            strokeCap = AndroidPaint.Cap.ROUND
            textSize = 54f
        }
        when (stampMode) {
            "DRAW" -> {
                val all = strokes.toList()
                all.forEach { pts ->
                    if (pts.size >= 2) {
                        val path = AndroidPath().apply {
                            moveTo(pts.first().x * w, pts.first().y * h)
                            pts.drop(1).forEach { lineTo(it.x * w, it.y * h) }
                        }
                        c.drawPath(path, p)
                    }
                }
            }
            "TYPED" -> {
                p.style = AndroidPaint.Style.FILL
                c.drawText(typedName.ifBlank { "Signature" }, 24f, 120f, p)
            }
            "DATE" -> {
                p.style = AndroidPaint.Style.FILL
                p.textSize = 44f
                val d = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date())
                c.drawText("Signed: $d", 24f, 118f, p)
            }
            "APPROVED" -> {
                p.strokeWidth = 8f
                c.drawRect(14f, 20f, w - 14f, h - 20f, p)
                p.style = AndroidPaint.Style.FILL
                p.textAlign = AndroidPaint.Align.CENTER
                c.drawText("APPROVED", w / 2f, 120f, p)
            }
        }
        return bmp
    }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val f = activeFile ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            isBusy = true
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val bmp = buildStampBitmap()
                        try {
                            context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                                PdfCoreEngine.applyOverlaysAndSignature(
                                    context, f, out,
                                    signatureBitmap = bmp,
                                    signaturePageIndex = targetPage.coerceIn(0, maxOf(0, pageCount - 1)),
                                    sigXFraction = sigX,
                                    sigYFraction = sigY,
                                    sigWidthFraction = sigW
                                )
                            } ?: error("Cannot write signed PDF.")
                        } finally {
                            bmp.recycle()
                        }
                    }
                }
                isBusy = false
                res.onSuccess { status = "Signed PDF exported safely!" }
                    .onFailure { error = "Sign failed: ${it.message}" }
            }
        }
    }

    PdfDocToolScaffold(toolId, onBack, modifier, isBusy, statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null }) {
        ToolSectionCard(title = if (docName.isBlank()) "Select PDF to Sign" else docName) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolPrimaryButton("Open PDF", icon = Icons.Default.FolderOpen, onClick = { picker.launch(arrayOf("application/pdf")) })
                ToolPrimaryButton("Export Signed", icon = Icons.Default.Download, enabled = activeFile != null, onClick = {
                    saveLauncher.launch("signed_${docName.ifBlank { "document.pdf" }}")
                })
            }
        }
        ToolSectionCard(title = "Signature / Stamp Mode") {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("DRAW", "TYPED", "DATE", "APPROVED").forEach { m ->
                    FilterChip(selected = stampMode == m, onClick = { stampMode = m }, label = { Text(m, fontSize = 11.5.sp) })
                }
            }
            if (stampMode == "DRAW") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White)
                        .border(1.dp, theme.border, RoundedCornerShape(10.dp))
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { off ->
                                    currentStroke = listOf(Offset(off.x / size.width, off.y / size.height))
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    currentStroke = currentStroke + Offset(
                                        (change.position.x / size.width).coerceIn(0f, 1f),
                                        (change.position.y / size.height).coerceIn(0f, 1f)
                                    )
                                },
                                onDragEnd = {
                                    if (currentStroke.size >= 2) strokes.add(currentStroke)
                                    currentStroke = emptyList()
                                }
                            )
                        }
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        (strokes.toList() + listOf(currentStroke)).forEach { pts ->
                            if (pts.size >= 2) {
                                val path = Path().apply {
                                    moveTo(pts.first().x * size.width, pts.first().y * size.height)
                                    pts.drop(1).forEach { lineTo(it.x * size.width, it.y * size.height) }
                                }
                                drawPath(path, Color.Black, style = Stroke(width = 6f, cap = StrokeCap.Round))
                            }
                        }
                    }
                }
                ToolSecondaryButton("Clear Signature", icon = Icons.Default.Delete, onClick = { strokes.clear(); currentStroke = emptyList() })
            } else if (stampMode == "TYPED") {
                ToolTextField(value = typedName, onValueChange = { typedName = it }, label = "Typed Signature", singleLine = true)
            }
        }
        if (activeFile != null) {
            ToolSectionCard(title = "Placement on Page ${targetPage + 1} / $pageCount") {
                Slider(value = targetPage.toFloat(), onValueChange = { targetPage = it.toInt() }, valueRange = 0f..maxOf(0, pageCount - 1).toFloat())
                Text("X: ${(sigX * 100).toInt()}% • Y: ${(sigY * 100).toInt()}% • Width: ${(sigW * 100).toInt()}%", color = theme.textSecondary, fontSize = 12.sp)
                Slider(value = sigX, onValueChange = { sigX = it }, valueRange = 0.05f..0.75f)
                Slider(value = sigY, onValueChange = { sigY = it }, valueRange = 0.05f..0.90f)
                Slider(value = sigW, onValueChange = { sigW = it }, valueRange = 0.15f..0.60f)
            }
        }
    }
}

// --- #21 PDF Compare ---

@Composable
fun PdfCompareScreen(toolId: PdfDocToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    val scope = rememberCoroutineScope()

    var fileA by remember { mutableStateOf<File?>(null) }
    var fileB by remember { mutableStateOf<File?>(null) }
    var nameA by remember { mutableStateOf("Select File A") }
    var nameB by remember { mutableStateOf("Select File B") }
    var result by remember { mutableStateOf<PdfCompareResult?>(null) }
    var showOnlyChanges by remember { mutableStateOf(true) }
    var isBusy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val pickA = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            withContext(Dispatchers.IO) { runCatching { PdfCoreEngine.copyUriToTempFile(context, uri, "cmpA_") } }
                .onSuccess { fileA = it; nameA = queryUriDisplayName(context, uri) }
                .onFailure { error = it.message }
        }
    }
    val pickB = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            withContext(Dispatchers.IO) { runCatching { PdfCoreEngine.copyUriToTempFile(context, uri, "cmpB_") } }
                .onSuccess { fileB = it; nameB = queryUriDisplayName(context, uri) }
                .onFailure { error = it.message }
        }
    }

    PdfDocToolScaffold(toolId, onBack, modifier, isBusy, statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null }) {
        ToolSectionCard(title = "Select Two PDFs to Compare") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolSecondaryButton("A: ${nameA.take(16)}", onClick = { pickA.launch(arrayOf("application/pdf")) }, modifier = Modifier.weight(1f))
                ToolSecondaryButton("B: ${nameB.take(16)}", onClick = { pickB.launch(arrayOf("application/pdf")) }, modifier = Modifier.weight(1f))
            }
            ToolPrimaryButton("Compare PDFs", enabled = fileA != null && fileB != null, onClick = {
                isBusy = true
                scope.launch {
                    val res = withContext(Dispatchers.IO) { runCatching { PdfCoreEngine.comparePdfs(context, fileA!!, fileB!!) } }
                    isBusy = false
                    res.onSuccess {
                        result = it
                        status = "Compared ${it.totalPagesA} vs ${it.totalPagesB} pages."
                    }.onFailure { error = "Compare failed: ${it.message}" }
                }
            })
        }
        result?.let { r ->
            ToolSectionCard(title = "Diff Summary") {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToolBadgeChip("+${r.addedCount} Added", Color(0xFF4ADE80))
                    ToolBadgeChip("-${r.removedCount} Removed", Color(0xFFFF6B6B))
                    ToolBadgeChip("${r.unchangedCount} Same")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = showOnlyChanges, onClick = { showOnlyChanges = !showOnlyChanges }, label = { Text("Changes Only", fontSize = 11.5.sp) })
                    ToolSecondaryButton("Copy Diff", onClick = {
                        val txt = r.pageDiffs.joinToString("\n\n") { (p, ls) ->
                            "=== Page $p ===\n" + ls.joinToString("\n") { l -> "${if (l.kind == "ADDED") "+" else if (l.kind == "REMOVED") "-" else " "} ${l.text}" }
                        }
                        status = copyToolText(context, "PDF Diff", txt)
                    })
                }
                r.pageDiffs.forEach { (p, lines) ->
                    val vis = if (showOnlyChanges) lines.filter { it.kind != "SAME" } else lines
                    if (vis.isNotEmpty()) {
                        HorizontalDivider(color = theme.border)
                        Text("Page $p", color = theme.accent, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        vis.take(40).forEach { l ->
                            val col = when (l.kind) {
                                "ADDED" -> Color(0xFF4ADE80)
                                "REMOVED" -> Color(0xFFFF6B6B)
                                else -> theme.textSecondary
                            }
                            val prefix = when (l.kind) {
                                "ADDED" -> "+ "
                                "REMOVED" -> "- "
                                else -> "  "
                            }
                            Text("$prefix${l.text}", color = col, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}
