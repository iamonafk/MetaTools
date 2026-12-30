package com.example.ui.screens.qr

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.data.qr.MultiQrEngine
import com.example.data.qr.QrDecoder
import com.example.data.qr.QrHistoryEntry
import com.example.data.qr.QrStudioStore
import com.example.data.qr.QrStylePreset
import com.example.data.tools.QrCodeEncoder
import com.example.ui.screens.tools.ToolBadgeChip
import com.example.ui.screens.tools.ToolPrimaryButton
import com.example.ui.screens.tools.ToolSecondaryButton
import com.example.ui.screens.tools.ToolSectionCard
import com.example.ui.screens.tools.ToolStatusBanner
import com.example.ui.screens.tools.ToolTextField
import com.example.ui.screens.tools.copyToolText
import com.example.ui.screens.tools.formatToolTimestamp
import com.example.ui.screens.tools.shareToolText
import com.example.ui.theme.LocalMetaTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

@Composable
fun AdvancedQrGeneratorScreen(
    onBack: () -> Unit,
    onOpenScanner: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val store = remember(context) { QrStudioStore(context) }

    var inputText by rememberSaveable { mutableStateOf("") }
    var enableCompression by rememberSaveable { mutableStateOf(true) }
    var forceMultiQr by rememberSaveable { mutableStateOf(false) }
    var ecc by remember { mutableStateOf(QrCodeEncoder.EccLevel.M) }
    var imageFormat by remember { mutableStateOf(QrCodeEncoder.ImageExportFormat.PNG) }
    var pixelSize by rememberSaveable { mutableIntStateOf(960) }
    var quietZone by rememberSaveable { mutableIntStateOf(4) }
    var borderPx by rememberSaveable { mutableIntStateOf(0) }
    var exportQuality by rememberSaveable { mutableIntStateOf(95) }
    var darkColor by rememberSaveable { mutableIntStateOf(AndroidColor.BLACK) }
    var lightColor by rememberSaveable { mutableIntStateOf(AndroidColor.WHITE) }
    var transparentBg by rememberSaveable { mutableStateOf(false) }
    var logoBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var logoRatio by rememberSaveable { mutableFloatStateOf(0.20f) }

    var batchMode by rememberSaveable { mutableStateOf(false) }
    var activeSegmentIndex by rememberSaveable { mutableIntStateOf(0) }
    var isGenerating by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var plan by remember { mutableStateOf<MultiQrEngine.MultiQrPlan?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var history by remember { mutableStateOf(emptyList<QrHistoryEntry>()) }
    var presets by remember { mutableStateOf(emptyList<QrStylePreset>()) }
    var activeTab by rememberSaveable { mutableIntStateOf(0) } // 0=Generate, 1=Customize, 2=History/Presets
    var newPresetName by remember { mutableStateOf("") }

    BackHandler(onBack = onBack)

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            history = store.loadGenHistory()
            presets = store.loadPresets()
        }
    }

    val effectiveEcc = if (logoBitmap != null && ecc.ordinal < QrCodeEncoder.EccLevel.Q.ordinal) {
        QrCodeEncoder.EccLevel.H
    } else ecc

    val renderOptions = remember(pixelSize, quietZone, darkColor, lightColor, transparentBg, borderPx, logoBitmap, logoRatio) {
        QrCodeEncoder.QrRenderOptions(
            pixelSize = pixelSize,
            quietZoneModules = quietZone,
            darkColor = darkColor,
            lightColor = lightColor,
            transparentBackground = transparentBg,
            borderWidthPx = borderPx,
            borderColor = darkColor,
            logoBitmap = logoBitmap,
            logoSizeRatio = logoRatio
        )
    }

    // Build QR plan & preview off main thread whenever inputs change
    LaunchedEffect(inputText, effectiveEcc, enableCompression, forceMultiQr, activeSegmentIndex, renderOptions) {
        if (inputText.isEmpty()) {
            plan = null
            previewBitmap = null
            errorMsg = null
            return@LaunchedEffect
        }
        isGenerating = true
        errorMsg = null
        val result = withContext(Dispatchers.Default) {
            runCatching {
                val p = MultiQrEngine.buildPlan(
                    text = inputText,
                    ecc = effectiveEcc,
                    enableCompression = enableCompression,
                    forceMultiQr = forceMultiQr
                )
                val safeIdx = activeSegmentIndex.coerceIn(0, maxOf(0, p.segments.lastIndex))
                val frameText = if (p.fitsInSingleQr) inputText else p.segments[safeIdx].encodedFrame
                val matrix = QrCodeEncoder.encode(frameText, effectiveEcc).getOrThrow()
                val bmp = QrCodeEncoder.renderBitmap(matrix, renderOptions)
                Triple(p, bmp, safeIdx)
            }
        }
        isGenerating = false
        result.onSuccess { (p, bmp, idx) ->
            plan = p
            previewBitmap = bmp
            activeSegmentIndex = idx
        }.onFailure {
            errorMsg = it.message ?: "Unable to generate QR code."
        }
    }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = withContext(Dispatchers.IO) { QrDecoder.loadBitmapFromUri(context, uri, 320) }
                if (bmp != null) {
                    logoBitmap = bmp
                    statusMsg = "Logo added (ECC auto-boosted to H for reliable scanning)."
                } else {
                    errorMsg = "Could not load logo image."
                }
            }
        }
    }

    val saveSingleImageLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(imageFormat.mimeType)
    ) { uri ->
        val bmp = previewBitmap ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val bytes = QrCodeEncoder.compressBitmap(bmp, imageFormat, exportQuality)
                        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(bytes) }
                            ?: error("Unable to open destination file.")
                    }
                }
                res.onSuccess { statusMsg = "Saved QR image (${imageFormat.label})." }
                    .onFailure { errorMsg = "Save failed: ${it.message}" }
            }
        }
    }

    val saveSheetPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val p = plan ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            isGenerating = true
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val items = if (batchMode) {
                            inputText.lines().map { it.trim() }.filter { it.isNotEmpty() }.mapIndexed { i, line ->
                                val m = QrCodeEncoder.encode(line, effectiveEcc).getOrThrow()
                                val b = QrCodeEncoder.renderBitmap(m, renderOptions.copy(pixelSize = 720))
                                "Item ${i + 1}: ${line.take(22)}" to b
                            }
                        } else if (p.fitsInSingleQr) {
                            listOf("QR Code (Single)" to (previewBitmap ?: error("No preview")))
                        } else {
                            p.segments.map { seg ->
                                val m = QrCodeEncoder.encode(seg.encodedFrame, effectiveEcc).getOrThrow()
                                val b = QrCodeEncoder.renderBitmap(m, renderOptions.copy(pixelSize = 720))
                                "Part ${seg.index} / ${seg.total} (${seg.docId})" to b
                            }
                        }
                        val out = context.contentResolver.openOutputStream(uri, "wt")
                            ?: error("Unable to open PDF destination.")
                        val pages = out.use {
                            QrCodeEncoder.exportPrintableQrSheetPdf(
                                title = if (batchMode) "Batch QR Sheet" else "MetaTools QR Session ${p.docId}",
                                segments = items,
                                outputStream = it,
                                columns = if (items.size <= 1) 1 else 2,
                                includeSummary = "${p.originalBytes} bytes • ${p.chosenMode.label}"
                            )
                        }
                        pages to items.size
                    }
                }
                isGenerating = false
                res.onSuccess { (pages, count) ->
                    statusMsg = "Exported printable PDF ($count QR code${if (count == 1) "" else "s"}, $pages page${if (pages == 1) "" else "s"})."
                }.onFailure {
                    errorMsg = "PDF export failed: ${it.message}"
                }
            }
        }
    }

    fun recordGeneration() {
        val p = plan ?: return
        val entry = QrHistoryEntry(
            text = inputText,
            label = inputText.replace('\n', ' ').take(48),
            eccName = effectiveEcc.name,
            segmentCount = if (p.fitsInSingleQr) 1 else p.segments.size
        )
        val next = (listOf(entry) + history.filterNot { it.text == inputText }).take(100)
        history = next
        scope.launch(Dispatchers.IO) { store.saveGenHistory(next) }
    }

    fun shareCurrentImage() {
        val bmp = previewBitmap ?: run {
            errorMsg = "Generate a QR code before sharing."
            return
        }
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = QrCodeEncoder.compressBitmap(bmp, imageFormat, exportQuality)
                    require(bytes.isNotEmpty()) { "Encoded QR image is empty." }
                    val shareDir = File(context.cacheDir, "qr_shares").apply { mkdirs() }
                    // Prune stale temp files older than 2 hours to avoid unbounded cache growth
                    val cutoff = System.currentTimeMillis() - 2 * 60 * 60 * 1000L
                    shareDir.listFiles()?.forEach { existing ->
                        if (existing.isFile && existing.lastModified() < cutoff) {
                            existing.delete()
                        }
                    }
                    val file = File(shareDir, "metatools_qr_${System.currentTimeMillis()}.${imageFormat.extension}")
                    file.outputStream().use { out ->
                        out.write(bytes)
                        out.flush()
                    }
                    require(file.exists() && file.length() > 0L) { "Failed to stage QR image for sharing." }
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    file to uri
                }
            }
            res.onSuccess { (_, uri) ->
                try {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = imageFormat.mimeType
                        putExtra(Intent.EXTRA_STREAM, uri)
                        clipData = android.content.ClipData.newRawUri("MetaTools QR Code", uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    val chooser = Intent.createChooser(intent, "Share QR Code").apply {
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        if (context !is android.app.Activity) {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    }
                    context.startActivity(chooser)
                    statusMsg = "Opened share sheet for QR image."
                } catch (e: android.content.ActivityNotFoundException) {
                    errorMsg = "No app available to share this QR image."
                } catch (e: Exception) {
                    errorMsg = "Share failed: ${e.message ?: "Unable to launch share sheet."}"
                }
            }.onFailure { errorMsg = "Share failed: ${it.message ?: "Unable to prepare QR image."}" }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(theme.background)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(theme.surface)
                .border(0.5.dp, theme.border)
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("btn_qr_gen_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = theme.textPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Advanced QR Studio",
                    color = theme.textPrimary,
                    fontFamily = theme.fontHeading,
                    fontSize = theme.scaledSp(16f),
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Single & Multi-QR • V1–V40 • GZIP • Offline",
                    color = theme.textSecondary,
                    fontSize = theme.scaledSp(11f)
                )
            }
            IconButton(onClick = onOpenScanner, modifier = Modifier.testTag("btn_open_qr_scanner_from_gen")) {
                Icon(Icons.Default.QrCodeScanner, contentDescription = "Open QR Scanner", tint = theme.accent)
            }
        }

        // Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(theme.surface)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Generate", "Customize", "History (${history.size})").forEachIndexed { idx, label ->
                val selected = activeTab == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) theme.accentContainer else theme.background)
                        .border(if (selected) 1.dp else 0.5.dp, if (selected) theme.accentBorder else theme.border, RoundedCornerShape(10.dp))
                        .clickable { activeTab = idx }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, color = if (selected) theme.accent else theme.textSecondary, fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
                }
            }
        }

        AnimatedVisibility(visible = !statusMsg.isNullOrBlank()) {
            Box(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                ToolStatusBanner(statusMsg.orEmpty(), isError = false) { statusMsg = null }
            }
        }
        AnimatedVisibility(visible = !errorMsg.isNullOrBlank()) {
            Box(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                ToolStatusBanner(errorMsg.orEmpty(), isError = true) { errorMsg = null }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = theme.screenHorizontalPadding, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeTab) {
                0 -> {
                    item(key = "qr_input") {
                        ToolSectionCard(
                            title = "Content Input (No Short Limit)",
                            subtitle = "Paste text, articles, JSON, XML, URLs, vCards, or batch lines."
                        ) {
                            ToolTextField(
                                value = inputText,
                                onValueChange = { inputText = it; activeSegmentIndex = 0 },
                                label = if (batchMode) "One item per line for Batch QR PDF" else "QR Content (arbitrary length supported)",
                                minLines = 4,
                                maxLines = 10,
                                placeholder = "Enter any length of text, JSON, XML, URL, contact card…",
                                modifier = Modifier.testTag("input_qr_content")
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ToolSecondaryButton("Paste", icon = Icons.Default.ContentPaste, onClick = {
                                    clipboard.getText()?.text?.let { inputText = it }
                                })
                                ToolSecondaryButton("Copy", icon = Icons.Default.ContentCopy, enabled = inputText.isNotEmpty(), onClick = {
                                    statusMsg = copyToolText(context, "QR Content", inputText)
                                })
                                ToolSecondaryButton("Save History", icon = Icons.Default.Save, enabled = plan != null, onClick = {
                                    recordGeneration()
                                    statusMsg = "Saved to QR history."
                                })
                                FilterChip(
                                    selected = enableCompression,
                                    onClick = { enableCompression = !enableCompression },
                                    label = { Text("Auto GZIP", fontSize = 11.5.sp) }
                                )
                                FilterChip(
                                    selected = forceMultiQr,
                                    onClick = { forceMultiQr = !forceMultiQr },
                                    label = { Text("Force Multi-QR", fontSize = 11.5.sp) }
                                )
                                FilterChip(
                                    selected = batchMode,
                                    onClick = { batchMode = !batchMode },
                                    label = { Text("Batch PDF", fontSize = 11.5.sp) }
                                )
                            }
                            if (inputText.isNotEmpty()) {
                                val bytes = inputText.toByteArray(Charsets.UTF_8).size
                                Text(
                                    "${inputText.length} chars • $bytes UTF-8 bytes • Single cap at ECC ${effectiveEcc.name}: ${QrCodeEncoder.maxByteCapacity(effectiveEcc)} bytes",
                                    color = theme.textTertiary,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }

                    item(key = "qr_preview") {
                        ToolSectionCard(
                            title = when {
                                plan == null -> "QR Preview"
                                plan!!.fitsInSingleQr -> "Single QR Code Ready"
                                else -> "Multi-QR Sequence (${plan!!.segments.size} Parts)"
                            }
                        ) {
                            if (isGenerating) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    CircularProgressIndicator(color = theme.accent, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                    Text("Encoding QR code off main thread…", color = theme.textSecondary, fontSize = 12.5.sp)
                                }
                            }
                            plan?.let { p ->
                                if (!p.fitsInSingleQr) {
                                    Text(
                                        "Content (${p.originalBytes} bytes) exceeds a single QR code capacity. Split losslessly into ${p.segments.size} sequential QR codes (Session ${p.docId}, Hash ${p.fullSha8}, ${p.chosenMode.label}).",
                                        color = theme.accent,
                                        fontSize = 12.sp
                                    )
                                } else {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        ToolBadgeChip("Hash ${p.fullSha8}")
                                        ToolBadgeChip("ECC ${effectiveEcc.name}")
                                    }
                                }
                            }

                            previewBitmap?.let { bmp ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (transparentBg) theme.background else Color.White, RoundedCornerShape(10.dp))
                                        .padding(12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Generated QR code preview",
                                        modifier = Modifier.size(260.dp)
                                    )
                                }
                            }

                            // Segment Navigation
                            plan?.takeIf { !it.fitsInSingleQr }?.let { p ->
                                val idx = activeSegmentIndex.coerceIn(0, p.segments.lastIndex)
                                val seg = p.segments[idx]
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(onClick = { if (idx > 0) activeSegmentIndex = idx - 1 }, enabled = idx > 0) {
                                        Icon(Icons.Default.ChevronLeft, contentDescription = "Previous segment", tint = if (idx > 0) theme.textPrimary else theme.textTertiary)
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("Part ${seg.index} of ${seg.total}", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                                        Text("Chunk SHA: ${seg.chunkSha8}", color = theme.textTertiary, fontFamily = FontFamily.Monospace, fontSize = 10.5.sp)
                                    }
                                    IconButton(onClick = { if (idx < p.segments.lastIndex) activeSegmentIndex = idx + 1 }, enabled = idx < p.segments.lastIndex) {
                                        Icon(Icons.Default.ChevronRight, contentDescription = "Next segment", tint = if (idx < p.segments.lastIndex) theme.textPrimary else theme.textTertiary)
                                    }
                                }
                            }

                            // Actions
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ToolPrimaryButton(
                                    text = "Save ${imageFormat.label}",
                                    icon = Icons.Default.Download,
                                    enabled = previewBitmap != null,
                                    onClick = {
                                        recordGeneration()
                                        val suffix = plan?.takeIf { !it.fitsInSingleQr }?.let { "_part${activeSegmentIndex + 1}_of_${it.segments.size}" } ?: ""
                                        saveSingleImageLauncher.launch("metatools_qr$suffix.${imageFormat.extension}")
                                    }
                                )
                                ToolPrimaryButton(
                                    text = if (plan?.fitsInSingleQr == false) "Export All PDF Sheet" else "Export PDF Sheet",
                                    icon = Icons.Default.PictureAsPdf,
                                    enabled = plan != null || (batchMode && inputText.isNotBlank()),
                                    onClick = {
                                        recordGeneration()
                                        saveSheetPdfLauncher.launch("metatools_qr_sheet.pdf")
                                    }
                                )
                                ToolSecondaryButton(
                                    text = "Share Image",
                                    icon = Icons.Default.Share,
                                    enabled = previewBitmap != null,
                                    onClick = { shareCurrentImage() }
                                )
                                ToolSecondaryButton(
                                    text = "Share Text",
                                    icon = Icons.Default.Share,
                                    enabled = inputText.isNotEmpty(),
                                    onClick = { shareToolText(context, "QR Payload", inputText) }
                                )
                            }
                        }
                    }
                }

                1 -> {
                    item(key = "qr_customize") {
                        ToolSectionCard(title = "Error Correction & Output Format") {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                QrCodeEncoder.EccLevel.entries.forEach { level ->
                                    FilterChip(
                                        selected = effectiveEcc == level,
                                        onClick = { ecc = level },
                                        label = { Text(level.label, fontSize = 11.5.sp) }
                                    )
                                }
                            }
                            if (logoBitmap != null && ecc.ordinal < QrCodeEncoder.EccLevel.Q.ordinal) {
                                Text("ECC automatically boosted to H (30%) while center logo is enabled.", color = theme.accent, fontSize = 11.sp)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                QrCodeEncoder.ImageExportFormat.entries.forEach { fmt ->
                                    FilterChip(
                                        selected = imageFormat == fmt,
                                        onClick = { imageFormat = fmt },
                                        label = { Text(fmt.label, fontSize = 11.5.sp) }
                                    )
                                }
                            }
                            Text("Resolution: ${pixelSize}px", color = theme.textSecondary, fontSize = 12.sp)
                            Slider(value = pixelSize.toFloat(), onValueChange = { pixelSize = it.toInt() }, valueRange = 400f..2048f)
                            Text("Quiet Zone Margin: $quietZone modules", color = theme.textSecondary, fontSize = 12.sp)
                            Slider(value = quietZone.toFloat(), onValueChange = { quietZone = it.toInt() }, valueRange = 0f..8f)
                            Text("Border Width: ${borderPx}px", color = theme.textSecondary, fontSize = 12.sp)
                            Slider(value = borderPx.toFloat(), onValueChange = { borderPx = it.toInt() }, valueRange = 0f..24f)
                            Text("JPG/WEBP Quality: $exportQuality%", color = theme.textSecondary, fontSize = 12.sp)
                            Slider(value = exportQuality.toFloat(), onValueChange = { exportQuality = it.toInt() }, valueRange = 40f..100f)

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = transparentBg, onCheckedChange = { transparentBg = it })
                                Text("Transparent background (PNG/WEBP)", color = theme.textPrimary, fontSize = 12.5.sp)
                            }
                        }
                    }

                    item(key = "qr_colors_logo") {
                        ToolSectionCard(title = "Colors & Center Logo") {
                            Text("Foreground Color", color = theme.textSecondary, fontSize = 12.sp)
                            val fgPalette = listOf(
                                "Black" to AndroidColor.BLACK,
                                "Teal" to AndroidColor.parseColor("#0F766E"),
                                "Blue" to AndroidColor.parseColor("#1D4ED8"),
                                "Purple" to AndroidColor.parseColor("#6D28D9"),
                                "Crimson" to AndroidColor.parseColor("#BE123C"),
                                "White" to AndroidColor.WHITE
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                fgPalette.forEach { (name, col) ->
                                    FilterChip(
                                        selected = darkColor == col,
                                        onClick = { darkColor = col },
                                        label = { Text(name, fontSize = 11.sp) }
                                    )
                                }
                            }
                            Text("Background Color", color = theme.textSecondary, fontSize = 12.sp)
                            val bgPalette = listOf(
                                "White" to AndroidColor.WHITE,
                                "Cream" to AndroidColor.parseColor("#FFFBEB"),
                                "Ice" to AndroidColor.parseColor("#EFF6FF"),
                                "Dark" to AndroidColor.parseColor("#0A0A0A")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                bgPalette.forEach { (name, col) ->
                                    FilterChip(
                                        selected = lightColor == col && !transparentBg,
                                        onClick = { lightColor = col; transparentBg = false },
                                        label = { Text(name, fontSize = 11.sp) }
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ToolSecondaryButton("Pick Center Logo", icon = Icons.Default.Image, onClick = {
                                    logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                })
                                if (logoBitmap != null) {
                                    ToolSecondaryButton("Remove Logo", icon = Icons.Default.Delete, onClick = { logoBitmap = null })
                                }
                            }
                            if (logoBitmap != null) {
                                Text("Logo Size: ${(logoRatio * 100).toInt()}%", color = theme.textSecondary, fontSize = 12.sp)
                                Slider(value = logoRatio, onValueChange = { logoRatio = it }, valueRange = 0.10f..0.24f)
                            }
                        }
                    }

                    item(key = "qr_save_preset") {
                        ToolSectionCard(title = "Save Style Preset") {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ToolTextField(value = newPresetName, onValueChange = { newPresetName = it }, label = "Preset name", singleLine = true, modifier = Modifier.weight(1f))
                                ToolPrimaryButton("Save", enabled = newPresetName.isNotBlank(), onClick = {
                                    val p = QrStylePreset(
                                        name = newPresetName.trim(),
                                        darkColor = darkColor,
                                        lightColor = lightColor,
                                        transparentBg = transparentBg,
                                        eccName = effectiveEcc.name,
                                        quietZone = quietZone,
                                        borderPx = borderPx
                                    )
                                    val next = presets + p
                                    presets = next
                                    newPresetName = ""
                                    scope.launch(Dispatchers.IO) { store.savePresets(next) }
                                    statusMsg = "Saved preset '${p.name}'."
                                })
                            }
                        }
                    }
                }

                2 -> {
                    item(key = "qr_presets_list") {
                        ToolSectionCard(title = "Style Presets (${presets.size})") {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                presets.forEach { pr ->
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            darkColor = pr.darkColor
                                            lightColor = pr.lightColor
                                            transparentBg = pr.transparentBg
                                            ecc = QrCodeEncoder.EccLevel.entries.find { it.name == pr.eccName } ?: QrCodeEncoder.EccLevel.M
                                            quietZone = pr.quietZone
                                            borderPx = pr.borderPx
                                            statusMsg = "Applied preset '${pr.name}'."
                                            activeTab = 0
                                        },
                                        label = { Text(pr.name, fontSize = 11.5.sp) }
                                    )
                                }
                            }
                        }
                    }

                    item(key = "qr_history_section") {
                        ToolSectionCard(title = "Generation History (${history.size})") {
                            if (history.isEmpty()) {
                                Text("Generated QR codes saved to history will appear here.", color = theme.textSecondary, fontSize = 12.5.sp)
                            } else {
                                history.sortedByDescending { it.isFavorite }.forEachIndexed { idx, h ->
                                    if (idx > 0) HorizontalDivider(color = theme.border)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                inputText = h.text
                                                activeTab = 0
                                            }
                                            .padding(vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(h.label, color = theme.textPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${h.segmentCount} QR • ECC ${h.eccName} • ${formatToolTimestamp(h.createdAtMs)}", color = theme.textTertiary, fontSize = 11.sp)
                                        }
                                        IconButton(onClick = {
                                            val next = history.map { if (it.id == h.id) it.copy(isFavorite = !it.isFavorite) else it }
                                            history = next
                                            scope.launch(Dispatchers.IO) { store.saveGenHistory(next) }
                                        }) {
                                            Icon(
                                                imageVector = if (h.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                                                contentDescription = "Favorite",
                                                tint = if (h.isFavorite) Color(0xFFFFC107) else theme.textSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(onClick = {
                                            val next = history.filterNot { it.id == h.id }
                                            history = next
                                            scope.launch(Dispatchers.IO) { store.saveGenHistory(next) }
                                        }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFFF6B6B), modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
