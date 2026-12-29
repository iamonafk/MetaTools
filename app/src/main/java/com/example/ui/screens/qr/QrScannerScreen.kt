package com.example.ui.screens.qr

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.view.MotionEvent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.qr.MultiQrEngine
import com.example.data.qr.QrDecoder
import com.example.data.qr.QrScanRecord
import com.example.data.qr.QrStudioStore
import com.example.ui.screens.tools.ToolBadgeChip
import com.example.ui.screens.tools.ToolPrimaryButton
import com.example.ui.screens.tools.ToolSecondaryButton
import com.example.ui.screens.tools.ToolSectionCard
import com.example.ui.screens.tools.ToolStatusBanner
import com.example.ui.screens.tools.copyToolText
import com.example.ui.screens.tools.formatToolTimestamp
import com.example.ui.screens.tools.shareToolText
import com.example.ui.theme.LocalMetaTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

/**
 * Built-in offline CameraX + ZXing QR Code Scanner.
 * Never redirects to Chrome or Google Lens. Safely previews URLs before opening,
 * recognizes structured payloads, scans gallery images with crop controls,
 * and reconstructs MetaTools Multi-QR sessions in any order with resume support.
 */
@Composable
fun QrScannerScreen(
    onBack: () -> Unit,
    onOpenGenerator: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val store = remember(context) { QrStudioStore(context) }

    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCameraPerm = granted
    }

    var activeTab by rememberSaveable { mutableIntStateOf(0) } // 0=Scanner, 1=History, 2=Multi-QR Sessions
    var lensFacing by rememberSaveable { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var torchOn by remember { mutableStateOf(false) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }

    var lastRaw by remember { mutableStateOf<String?>(null) }
    var lastScanTimeMs by remember { mutableLongStateOf(0L) }
    var parsedResult by remember { mutableStateOf<MultiQrEngine.ParsedQrPayload?>(null) }
    var activeSession by remember { mutableStateOf<MultiQrEngine.MultiQrSession?>(null) }
    var savedSessions by remember { mutableStateOf(emptyList<MultiQrEngine.MultiQrSession>()) }
    var reconstructedText by remember { mutableStateOf<String?>(null) }
    var scanHistory by remember { mutableStateOf(emptyList<QrScanRecord>()) }

    var pendingOpenUri by remember { mutableStateOf<String?>(null) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    // Gallery image crop helper state
    var pendingCropBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var cropLeftPct by remember { mutableFloatStateOf(0f) }
    var cropTopPct by remember { mutableFloatStateOf(0f) }
    var cropScalePct by remember { mutableFloatStateOf(1f) }

    BackHandler(onBack = onBack)

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            scanHistory = store.loadScanHistory()
            savedSessions = store.loadIncompleteSessions()
        }
    }

    fun handleDecodedText(raw: String, source: String) {
        val now = System.currentTimeMillis()
        if (source == "camera" && raw == lastRaw && now - lastScanTimeMs < 1800L) return
        lastRaw = raw
        lastScanTimeMs = now

        val parsed = MultiQrEngine.analyzePayload(raw)
        parsedResult = parsed
        errorMsg = null

        val seg = parsed.multiQrSegment
        if (seg != null) {
            when (val r = MultiQrEngine.addSegmentToSession(activeSession, seg)) {
                is MultiQrEngine.AddSegmentResult.Added -> {
                    activeSession = r.session
                    if (r.isComplete) {
                        MultiQrEngine.reconstruct(r.session)
                            .onSuccess { full ->
                                reconstructedText = full
                                statusMsg = "All ${r.session.total} Multi-QR segments verified & reconstructed!"
                                val remaining = savedSessions.filterNot { it.docId == r.session.docId }
                                savedSessions = remaining
                                scope.launch(Dispatchers.IO) { store.saveIncompleteSessions(remaining) }
                            }
                            .onFailure { errorMsg = "Reconstruction error: ${it.message}" }
                    } else {
                        statusMsg = "Captured part ${seg.index}/${seg.total}. Missing: ${r.session.missingIndices.joinToString(", ")}"
                        val updated = (listOf(r.session) + savedSessions.filterNot { it.docId == r.session.docId })
                        savedSessions = updated
                        scope.launch(Dispatchers.IO) { store.saveIncompleteSessions(updated) }
                    }
                }
                is MultiQrEngine.AddSegmentResult.Duplicate -> {
                    statusMsg = "Segment #${r.index} already collected (duplicate ignored)."
                }
                is MultiQrEngine.AddSegmentResult.Corrupted -> errorMsg = r.reason
                is MultiQrEngine.AddSegmentResult.Mismatch -> errorMsg = r.reason
            }
        } else {
            val rec = QrScanRecord(raw = raw, kindLabel = parsed.kind.label, title = parsed.title)
            val next = (listOf(rec) + scanHistory).take(150)
            scanHistory = next
            scope.launch(Dispatchers.IO) { store.saveScanHistory(next) }
            statusMsg = "Scanned ${parsed.kind.label}."
        }
    }

    val galleryPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = withContext(Dispatchers.IO) { QrDecoder.loadBitmapFromUri(context, uri, 1600) }
                if (bmp != null) {
                    val direct = withContext(Dispatchers.Default) { QrDecoder.decodeBitmap(bmp) }
                    if (direct != null) {
                        handleDecodedText(direct, "gallery")
                    } else {
                        pendingCropBitmap = bmp
                        cropLeftPct = 0f
                        cropTopPct = 0f
                        cropScalePct = 0.7f
                        statusMsg = "QR not found automatically — adjust crop sliders to isolate it."
                    }
                } else {
                    errorMsg = "Could not load selected image."
                }
            }
        }
    }

    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    DisposableEffect(Unit) {
        onDispose { analysisExecutor.shutdown() }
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
            IconButton(onClick = onBack, modifier = Modifier.testTag("btn_qr_scan_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = theme.textPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("QR Code Scanner", color = theme.textPrimary, fontFamily = theme.fontHeading, fontSize = theme.scaledSp(16f), fontWeight = FontWeight.Bold)
                Text("In-App Camera & Multi-QR Reconstructor", color = theme.textSecondary, fontSize = theme.scaledSp(11f))
            }
            IconButton(onClick = { galleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = "Scan from gallery", tint = theme.accent)
            }
            IconButton(onClick = onOpenGenerator) {
                Icon(Icons.Default.QrCode2, contentDescription = "Open QR Generator", tint = theme.textSecondary)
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
            listOf("Scanner", "History (${scanHistory.size})", "Sessions (${savedSessions.size})").forEachIndexed { idx, label ->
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
                    Text(label, color = if (selected) theme.accent else theme.textSecondary, fontSize = 11.5.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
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
                    // Camera Preview Card
                    item(key = "camera_card") {
                        ToolSectionCard {
                            if (!hasCameraPerm) {
                                Text("Camera permission is needed for live QR scanning. You can also scan directly from Gallery with no camera permission.", color = theme.textSecondary, fontSize = 13.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ToolPrimaryButton("Grant Camera", onClick = { permLauncher.launch(Manifest.permission.CAMERA) }, modifier = Modifier.testTag("btn_grant_camera"))
                                    ToolSecondaryButton("Scan Gallery", icon = Icons.Default.PhotoLibrary, onClick = {
                                        galleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    })
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(270.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.Black)
                                ) {
                                    AndroidView(
                                        factory = { ctx ->
                                            val previewView = PreviewView(ctx)
                                            previewView.setOnTouchListener { v, ev ->
                                                if (ev.action == MotionEvent.ACTION_UP) {
                                                    val factory = previewView.meteringPointFactory
                                                    val pt = factory.createPoint(ev.x, ev.y)
                                                    val action = FocusMeteringAction.Builder(pt).build()
                                                    boundCamera?.cameraControl?.startFocusAndMetering(action)
                                                    v.performClick()
                                                }
                                                true
                                            }
                                            previewView
                                        },
                                        update = { previewView ->
                                            val providerFuture = ProcessCameraProvider.getInstance(context)
                                            providerFuture.addListener({
                                                runCatching {
                                                    val provider = providerFuture.get()
                                                    val preview = Preview.Builder().build().also {
                                                        it.setSurfaceProvider(previewView.surfaceProvider)
                                                    }
                                                    val analysis = ImageAnalysis.Builder()
                                                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                                        .build().apply {
                                                            setAnalyzer(analysisExecutor) { proxy ->
                                                                try {
                                                                    val plane = proxy.planes.firstOrNull()
                                                                    if (plane != null) {
                                                                        val buf = plane.buffer
                                                                        val bytes = ByteArray(buf.remaining())
                                                                        buf.get(bytes)
                                                                        val text = QrDecoder.decodeYPlane(bytes, proxy.width, proxy.height, plane.rowStride)
                                                                        if (!text.isNullOrEmpty()) {
                                                                            ContextCompat.getMainExecutor(context).execute {
                                                                                handleDecodedText(text, "camera")
                                                                            }
                                                                        }
                                                                    }
                                                                } finally {
                                                                    proxy.close()
                                                                }
                                                            }
                                                        }
                                                    val selector = CameraSelector.Builder().requireLensFacing(lensFacing).build()
                                                    provider.unbindAll()
                                                    val cam = provider.bindToLifecycle(lifecycleOwner, selector, preview, analysis)
                                                    boundCamera = cam
                                                    cam.cameraControl.enableTorch(torchOn)
                                                }.onFailure {
                                                    errorMsg = "Camera unavailable: ${it.message}"
                                                }
                                            }, ContextCompat.getMainExecutor(context))
                                        },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    // Minimal targeting frame
                                    Box(
                                        modifier = Modifier
                                            .size(180.dp)
                                            .align(Alignment.Center)
                                            .border(2.dp, theme.accent.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    ToolSecondaryButton(
                                        text = if (torchOn) "Torch Off" else "Torch On",
                                        icon = if (torchOn) Icons.Default.FlashOff else Icons.Default.FlashOn,
                                        onClick = {
                                            torchOn = !torchOn
                                            boundCamera?.cameraControl?.enableTorch(torchOn)
                                        }
                                    )
                                    ToolSecondaryButton(
                                        text = "Switch Cam",
                                        icon = Icons.Default.Cameraswitch,
                                        onClick = {
                                            lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                                                CameraSelector.LENS_FACING_FRONT
                                            } else CameraSelector.LENS_FACING_BACK
                                        }
                                    )
                                    ToolSecondaryButton(
                                        text = "Gallery",
                                        icon = Icons.Default.PhotoLibrary,
                                        onClick = {
                                            galleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Active Multi-QR Assembly Banner
                    activeSession?.let { sess ->
                        item(key = "multi_qr_progress") {
                            ToolSectionCard(
                                title = "Multi-QR Assembly: ${sess.docId}",
                                subtitle = "${sess.receivedChunks.size} / ${sess.total} segments collected (${sess.mode.label})"
                            ) {
                                LinearProgressIndicator(
                                    progress = { sess.progressFraction },
                                    color = theme.accent,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (!sess.isComplete) {
                                    Text("Missing: ${sess.missingIndices.joinToString(", ")}", color = theme.textSecondary, fontSize = 12.sp)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ToolSecondaryButton("Clear Session", icon = Icons.Default.Delete, onClick = {
                                        activeSession = null
                                        reconstructedText = null
                                    })
                                }
                            }
                        }
                    }

                    // Reconstructed Full Payload
                    reconstructedText?.let { full ->
                        item(key = "reconstructed_box") {
                            ToolSectionCard(title = "Reconstructed Content (${full.length} chars)") {
                                Text(full.take(600) + if (full.length > 600) "\n…(${full.length - 600} more chars)" else "", color = theme.textPrimary, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ToolPrimaryButton("Copy Full", icon = Icons.Default.ContentCopy, onClick = {
                                        statusMsg = copyToolText(context, "Reconstructed QR", full)
                                    })
                                    ToolSecondaryButton("Share Full", icon = Icons.Default.Share, onClick = {
                                        shareToolText(context, "Reconstructed QR Data", full)
                                    })
                                }
                            }
                        }
                    }

                    // Scanned Result Inspector (Safe — never auto-opens URLs)
                    parsedResult?.let { res ->
                        item(key = "scan_result") {
                            ToolSectionCard(title = "${res.kind.label}: ${res.title}", subtitle = res.summary) {
                                if (res.warningMessage != null) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.Warning, contentDescription = "Warning", tint = Color(0xFFFFB74D), modifier = Modifier.size(18.dp))
                                        Text(res.warningMessage, color = Color(0xFFFFB74D), fontSize = 12.sp)
                                    }
                                }
                                res.fields.forEach { (k, v) ->
                                    Text("$k: $v", color = theme.textSecondary, fontSize = 12.sp)
                                }
                                if (res.multiQrSegment == null) {
                                    HorizontalDivider(color = theme.border)
                                    Text(res.raw.take(500), color = theme.textPrimary, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                                }
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ToolPrimaryButton("Copy", icon = Icons.Default.ContentCopy, onClick = {
                                        statusMsg = copyToolText(context, "QR Scan", res.raw)
                                    })
                                    ToolSecondaryButton("Share", icon = Icons.Default.Share, onClick = {
                                        shareToolText(context, res.title, res.raw)
                                    })
                                    if (res.actionUri != null) {
                                        ToolSecondaryButton("Open Link…", icon = Icons.AutoMirrored.Filled.OpenInNew, onClick = {
                                            pendingOpenUri = res.actionUri
                                        })
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    item(key = "scan_hist_card") {
                        ToolSectionCard(title = "Scan History (${scanHistory.size})") {
                            if (scanHistory.isEmpty()) {
                                Text("No scanned QR codes yet.", color = theme.textSecondary, fontSize = 12.5.sp)
                            } else {
                                scanHistory.forEachIndexed { i, rec ->
                                    if (i > 0) HorizontalDivider(color = theme.border)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                parsedResult = MultiQrEngine.analyzePayload(rec.raw)
                                                activeTab = 0
                                            }
                                            .padding(vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(rec.title, color = theme.textPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${rec.kindLabel} • ${formatToolTimestamp(rec.scannedAtMs)}", color = theme.textTertiary, fontSize = 11.sp)
                                        }
                                        IconButton(onClick = { statusMsg = copyToolText(context, "QR Scan", rec.raw) }) {
                                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = theme.accent, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = {
                                            val next = scanHistory.filterNot { it.id == rec.id }
                                            scanHistory = next
                                            scope.launch(Dispatchers.IO) { store.saveScanHistory(next) }
                                        }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFFF6B6B), modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    item(key = "sessions_card") {
                        ToolSectionCard(title = "Incomplete Multi-QR Sessions (${savedSessions.size})") {
                            if (savedSessions.isEmpty()) {
                                Text("Partially scanned Multi-QR sessions are saved here so you can resume collecting missing segments anytime.", color = theme.textSecondary, fontSize = 12.5.sp)
                            } else {
                                savedSessions.forEachIndexed { i, sess ->
                                    if (i > 0) HorizontalDivider(color = theme.border)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                activeSession = sess
                                                activeTab = 0
                                                statusMsg = "Resumed session ${sess.docId}. Missing: ${sess.missingIndices.joinToString(", ")}"
                                            }
                                            .padding(vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Session ${sess.docId}", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                            Text("${sess.receivedChunks.size}/${sess.total} parts • Missing: ${sess.missingIndices.joinToString(", ")}", color = theme.textSecondary, fontSize = 11.5.sp)
                                        }
                                        IconButton(onClick = {
                                            val next = savedSessions.filterNot { it.docId == sess.docId }
                                            savedSessions = next
                                            scope.launch(Dispatchers.IO) { store.saveIncompleteSessions(next) }
                                        }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete session", tint = Color(0xFFFF6B6B), modifier = Modifier.size(18.dp))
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

    // Explicit URL confirmation dialog (never auto-opened!)
    pendingOpenUri?.let { uriStr ->
        AlertDialog(
            onDismissRequest = { pendingOpenUri = null },
            containerColor = theme.surface,
            title = { Text("Open External Destination?", color = theme.textPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("This QR code points to:\n\n$uriStr\n\nOnly open links you trust.", color = theme.textSecondary, fontSize = 13.sp) },
            confirmButton = {
                TextButton(onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uriStr)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }.onFailure { errorMsg = "No app can open this link." }
                    pendingOpenUri = null
                }) { Text("Open", color = theme.accent, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { pendingOpenUri = null }) { Text("Cancel", color = theme.textSecondary) }
            }
        )
    }

    // Gallery Manual Crop Dialog
    pendingCropBitmap?.let { src ->
        AlertDialog(
            onDismissRequest = { pendingCropBitmap = null },
            containerColor = theme.surface,
            title = { Text("Crop Gallery Image", color = theme.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Adjust sliders to isolate the QR code inside the image, then tap Scan Crop.", color = theme.textSecondary, fontSize = 12.sp)
                    Text("Horizontal offset: ${(cropLeftPct * 100).toInt()}%", color = theme.textSecondary, fontSize = 11.5.sp)
                    Slider(value = cropLeftPct, onValueChange = { cropLeftPct = it }, valueRange = 0f..0.6f)
                    Text("Vertical offset: ${(cropTopPct * 100).toInt()}%", color = theme.textSecondary, fontSize = 11.5.sp)
                    Slider(value = cropTopPct, onValueChange = { cropTopPct = it }, valueRange = 0f..0.6f)
                    Text("Crop size: ${(cropScalePct * 100).toInt()}%", color = theme.textSecondary, fontSize = 11.5.sp)
                    Slider(value = cropScalePct, onValueChange = { cropScalePct = it }, valueRange = 0.25f..1f)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        val decoded = withContext(Dispatchers.Default) {
                            val w = (src.width * cropScalePct).toInt().coerceIn(40, src.width)
                            val h = (src.height * cropScalePct).toInt().coerceIn(40, src.height)
                            val x = (src.width * cropLeftPct).toInt().coerceIn(0, src.width - w)
                            val y = (src.height * cropTopPct).toInt().coerceIn(0, src.height - h)
                            val cropped = Bitmap.createBitmap(src, x, y, w, h)
                            val text = QrDecoder.decodeBitmap(cropped)
                            if (cropped !== src) cropped.recycle()
                            text
                        }
                        pendingCropBitmap = null
                        if (decoded != null) handleDecodedText(decoded, "gallery_crop")
                        else errorMsg = "Still could not decode a QR code from this crop."
                    }
                }) { Text("Scan Crop", color = theme.accent, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { pendingCropBitmap = null }) { Text("Cancel", color = theme.textSecondary) }
            }
        )
    }
}
