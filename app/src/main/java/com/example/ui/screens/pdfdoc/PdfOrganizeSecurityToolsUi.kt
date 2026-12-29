package com.example.ui.screens.pdfdoc

import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.pdfdoc.PdfCoreEngine
import com.example.model.PdfDocToolId
import com.example.model.PdfMetadataInfo
import com.example.model.PdfOrganizerPageItem
import com.example.ui.screens.tools.ToolBadgeChip
import com.example.ui.screens.tools.ToolPrimaryButton
import com.example.ui.screens.tools.ToolSecondaryButton
import com.example.ui.screens.tools.ToolSectionCard
import com.example.ui.screens.tools.ToolTextField
import com.example.ui.screens.tools.queryUriDisplayName
import com.example.ui.theme.LocalMetaTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

// --- #3 PDF Merger ---

@Composable
fun PdfMergerScreen(toolId: PdfDocToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    val scope = rememberCoroutineScope()

    data class MergeItem(val id: String = UUID.randomUUID().toString(), val file: File, val name: String, val pages: Int, val range: String = "")
    val items = remember { mutableStateListOf<MergeItem>() }
    var isBusy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val addPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            isBusy = true
            scope.launch {
                val added = withContext(Dispatchers.IO) {
                    uris.mapNotNull { uri ->
                        runCatching {
                            val tmp = PdfCoreEngine.copyUriToTempFile(context, uri, "merge_")
                            MergeItem(file = tmp, name = queryUriDisplayName(context, uri), pages = PdfCoreEngine.getPageCount(tmp))
                        }.getOrNull()
                    }
                }
                isBusy = false
                items.addAll(added)
                status = "Added ${added.size} PDF(s)."
            }
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null && items.isNotEmpty()) {
            isBusy = true
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                            PdfCoreEngine.mergePdfs(context, items.map { it.file to it.range }, out)
                        } ?: error("Cannot write merged PDF.")
                    }
                }
                isBusy = false
                res.onSuccess { count -> status = "Merged ${items.size} files ($count total pages)." }
                    .onFailure { error = "Merge failed: ${it.message}" }
            }
        }
    }

    PdfDocToolScaffold(toolId, onBack, modifier, isBusy, statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null }) {
        ToolSectionCard(title = "PDF Merge Queue (${items.size} files)") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolPrimaryButton("Add PDFs", icon = Icons.Default.Add, onClick = { addPicker.launch(arrayOf("application/pdf")) })
                ToolPrimaryButton("Merge & Export", icon = Icons.Default.MergeType, enabled = items.size >= 2, onClick = { saveLauncher.launch("merged.pdf") })
            }
            items.forEachIndexed { idx, item ->
                if (idx > 0) HorizontalDivider(color = theme.border)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${idx + 1}. ${item.name}", color = theme.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${item.pages} pages", color = theme.textTertiary, fontSize = 11.sp)
                        }
                        IconButton(onClick = { if (idx > 0) { val t = items.removeAt(idx); items.add(idx - 1, t) } }, enabled = idx > 0) {
                            Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Move up", tint = theme.textSecondary)
                        }
                        IconButton(onClick = { if (idx < items.lastIndex) { val t = items.removeAt(idx); items.add(idx + 1, t) } }, enabled = idx < items.lastIndex) {
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Move down", tint = theme.textSecondary)
                        }
                        IconButton(onClick = { items.removeAt(idx) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove", tint = Color(0xFFFF6B6B), modifier = Modifier.size(18.dp))
                        }
                    }
                    ToolTextField(
                        value = item.range,
                        onValueChange = { r -> items[idx] = item.copy(range = r) },
                        label = "Page range (blank = all, e.g. 1-3, 5)",
                        singleLine = true
                    )
                }
            }
        }
    }
}

// --- #4 PDF Splitter ---

@Composable
fun PdfSplitterScreen(toolId: PdfDocToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeFile by remember { mutableStateOf<File?>(null) }
    var docName by remember { mutableStateOf("") }
    var pageCount by remember { mutableIntStateOf(0) }
    var mode by remember { mutableStateOf("INDIVIDUAL") } // INDIVIDUAL, RANGE, CHUNK
    var rangeSpec by remember { mutableStateOf("1-2") }
    var chunkSize by remember { mutableStateOf("2") }
    var isBusy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    val tmp = PdfCoreEngine.copyUriToTempFile(context, uri, "split_")
                    Triple(tmp, queryUriDisplayName(context, uri), PdfCoreEngine.getPageCount(tmp))
                }
            }.onSuccess { (f, n, c) -> activeFile = f; docName = n; pageCount = c; status = "Loaded $n ($c pages)." }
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
                            PdfCoreEngine.splitPdfToZip(
                                context, f, mode, rangeSpec,
                                chunkSize.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                                out, docName.substringBeforeLast('.').ifBlank { "split" }
                            )
                        } ?: error("Cannot write ZIP.")
                    }
                }
                isBusy = false
                res.onSuccess { parts -> status = "Exported $parts split PDF file(s) inside ZIP archive." }
                    .onFailure { error = "Split failed: ${it.message}" }
            }
        }
    }

    PdfDocToolScaffold(toolId, onBack, modifier, isBusy, statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null }) {
        ToolSectionCard(title = if (docName.isBlank()) "Select PDF to Split" else "$docName ($pageCount pages)") {
            ToolPrimaryButton("Open PDF", icon = Icons.Default.FolderOpen, onClick = { picker.launch(arrayOf("application/pdf")) })
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("INDIVIDUAL" to "Every Page", "RANGE" to "Custom Range", "CHUNK" to "Fixed Chunks").forEach { (k, lbl) ->
                    FilterChip(selected = mode == k, onClick = { mode = k }, label = { Text(lbl, fontSize = 11.5.sp) })
                }
            }
            if (mode == "RANGE") ToolTextField(value = rangeSpec, onValueChange = { rangeSpec = it }, label = "Range (e.g. 1-3, 5)", singleLine = true)
            if (mode == "CHUNK") ToolTextField(value = chunkSize, onValueChange = { chunkSize = it.filter { ch -> ch.isDigit() } }, label = "Pages per output PDF", singleLine = true)
            ToolPrimaryButton("Split & Export ZIP", icon = Icons.Default.Download, enabled = activeFile != null, onClick = { saveZip.launch("split_pdfs.zip") })
        }
    }
}

// --- #5 PDF Compressor ---

@Composable
fun PdfCompressorScreen(toolId: PdfDocToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    val scope = rememberCoroutineScope()

    var activeFile by remember { mutableStateOf<File?>(null) }
    var docName by remember { mutableStateOf("") }
    var origSize by remember { mutableStateOf(0L) }
    var quality by remember { mutableIntStateOf(65) }
    var widthPx by remember { mutableIntStateOf(1200) }
    var resultText by remember { mutableStateOf<String?>(null) }
    var isBusy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    val tmp = PdfCoreEngine.copyUriToTempFile(context, uri, "cmp_")
                    Triple(tmp, queryUriDisplayName(context, uri), tmp.length())
                }
            }.onSuccess { (f, n, sz) -> activeFile = f; docName = n; origSize = sz; resultText = null }
                .onFailure { error = it.message }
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
                            PdfCoreEngine.compressPdf(context, f, out, widthPx, quality)
                        } ?: error("Cannot write output PDF.")
                    }
                }
                isBusy = false
                res.onSuccess { (newSize, pages) ->
                    val pct = if (origSize > 0) ((origSize - newSize) * 100 / origSize) else 0
                    resultText = "Original: ${formatDocBytes(origSize)} → Compressed: ${formatDocBytes(newSize)} ($pct% change, $pages pages)"
                    status = "Compressed PDF saved."
                }.onFailure { error = "Compression failed: ${it.message}" }
            }
        }
    }

    PdfDocToolScaffold(toolId, onBack, modifier, isBusy, statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null }) {
        ToolSectionCard(title = if (docName.isBlank()) "Select PDF to Compress" else "$docName (${formatDocBytes(origSize)})") {
            ToolPrimaryButton("Open PDF", icon = Icons.Default.FolderOpen, onClick = { picker.launch(arrayOf("application/pdf")) })
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = quality == 45, onClick = { quality = 45; widthPx = 900 }, label = { Text("Small (45%)", fontSize = 11.5.sp) })
                FilterChip(selected = quality == 65, onClick = { quality = 65; widthPx = 1200 }, label = { Text("Balanced (65%)", fontSize = 11.5.sp) })
                FilterChip(selected = quality == 85, onClick = { quality = 85; widthPx = 1600 }, label = { Text("High (85%)", fontSize = 11.5.sp) })
            }
            Text("Target width: ${widthPx}px • JPEG quality: $quality%", color = theme.textSecondary, fontSize = 12.sp)
            Slider(value = quality.toFloat(), onValueChange = { quality = it.toInt() }, valueRange = 25f..95f)
            ToolPrimaryButton("Compress & Save", icon = Icons.Default.Download, enabled = activeFile != null, onClick = {
                saveLauncher.launch("compressed_${docName.ifBlank { "doc.pdf" }}")
            })
            resultText?.let { Text(it, color = theme.accent, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold) }
        }
    }
}

// --- #10 PDF Page Organizer ---

@Composable
fun PdfPageOrganizerScreen(toolId: PdfDocToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    val scope = rememberCoroutineScope()

    var activeFile by remember { mutableStateOf<File?>(null) }
    var docName by remember { mutableStateOf("") }
    val pageItems = remember { mutableStateListOf<PdfOrganizerPageItem>() }
    var isBusy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    val tmp = PdfCoreEngine.copyUriToTempFile(context, uri, "org_")
                    Triple(tmp, queryUriDisplayName(context, uri), PdfCoreEngine.getPageCount(tmp))
                }
            }.onSuccess { (f, n, c) ->
                activeFile = f; docName = n
                pageItems.clear()
                repeat(c) { i -> pageItems.add(PdfOrganizerPageItem(originalPageIndex = i)) }
                status = "Loaded $c pages."
            }.onFailure { error = it.message }
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val f = activeFile ?: return@rememberLauncherForActivityResult
        if (uri != null && pageItems.isNotEmpty()) {
            isBusy = true
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                            PdfCoreEngine.exportOrganizedPdf(context, f, pageItems.toList(), out)
                        } ?: error("Cannot write PDF.")
                    }
                }
                isBusy = false
                res.onSuccess { c -> status = "Exported organized PDF ($c pages)." }
                    .onFailure { error = it.message }
            }
        }
    }

    PdfDocToolScaffold(toolId, onBack, modifier, isBusy, statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null }) {
        ToolSectionCard(title = if (docName.isBlank()) "Select PDF to Organize" else "$docName (${pageItems.size} pages)") {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolPrimaryButton("Open PDF", icon = Icons.Default.FolderOpen, onClick = { picker.launch(arrayOf("application/pdf")) })
                ToolSecondaryButton("Insert Blank", icon = Icons.Default.Add, enabled = activeFile != null, onClick = {
                    pageItems.add(PdfOrganizerPageItem(originalPageIndex = -1, isBlank = true))
                })
                ToolPrimaryButton("Export Copy", icon = Icons.Default.Download, enabled = activeFile != null && pageItems.isNotEmpty(), onClick = {
                    saveLauncher.launch("organized_${docName.ifBlank { "doc.pdf" }}")
                })
            }
            pageItems.forEachIndexed { idx, item ->
                if (idx > 0) HorizontalDivider(color = theme.border)
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (item.isBlank) "${idx + 1}. Blank Page" else "${idx + 1}. Original Page ${item.originalPageIndex + 1}",
                            color = theme.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium
                        )
                        if (item.rotationDeg != 0) Text("Rotated ${item.rotationDeg}°", color = theme.accent, fontSize = 11.sp)
                    }
                    IconButton(onClick = { if (idx > 0) { val t = pageItems.removeAt(idx); pageItems.add(idx - 1, t) } }, enabled = idx > 0) {
                        Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Move up", tint = theme.textSecondary)
                    }
                    IconButton(onClick = { if (idx < pageItems.lastIndex) { val t = pageItems.removeAt(idx); pageItems.add(idx + 1, t) } }, enabled = idx < pageItems.lastIndex) {
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Move down", tint = theme.textSecondary)
                    }
                    IconButton(onClick = { pageItems[idx] = item.copy(rotationDeg = (item.rotationDeg + 90) % 360) }) {
                        Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = "Rotate 90", tint = theme.accent, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { pageItems.add(idx + 1, item.copy(id = UUID.randomUUID().toString())) }) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate page", tint = theme.textSecondary, modifier = Modifier.size(17.dp))
                    }
                    IconButton(onClick = { pageItems.removeAt(idx) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete page", tint = Color(0xFFFF6B6B), modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

// --- #11 PDF Protection Manager ---

@Composable
fun PdfProtectionScreen(toolId: PdfDocToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    val scope = rememberCoroutineScope()

    var activeFile by remember { mutableStateOf<File?>(null) }
    var docName by remember { mutableStateOf("") }
    var isEncrypted by remember { mutableStateOf(false) }
    var mode by remember { mutableStateOf("PROTECT") } // PROTECT, UNLOCK
    var userPass by remember { mutableStateOf("") }
    var ownerPass by remember { mutableStateOf("") }
    var allowPrint by remember { mutableStateOf(true) }
    var allowCopy by remember { mutableStateOf(false) }
    var allowModify by remember { mutableStateOf(false) }
    var isBusy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    val tmp = PdfCoreEngine.copyUriToTempFile(context, uri, "prot_")
                    val meta = PdfCoreEngine.readMetadata(context, tmp)
                    Triple(tmp, queryUriDisplayName(context, uri), meta.isEncrypted)
                }
            }.onSuccess { (f, n, enc) ->
                activeFile = f; docName = n; isEncrypted = enc
                mode = if (enc) "UNLOCK" else "PROTECT"
                status = if (enc) "This PDF is encrypted — enter authorized password to unlock." else "Loaded unprotected PDF."
            }.onFailure { error = it.message }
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
                            if (mode == "PROTECT") {
                                PdfCoreEngine.encryptPdf(context, f, out, userPass, ownerPass, allowPrint, allowCopy, allowModify)
                            } else {
                                PdfCoreEngine.decryptPdf(context, f, out, userPass)
                            }
                        } ?: error("Cannot write output PDF.")
                    }
                }
                isBusy = false
                res.onSuccess {
                    status = if (mode == "PROTECT") "Verified AES-128 encrypted PDF saved!" else "Unlocked PDF copy saved!"
                }.onFailure { error = "Operation failed: ${it.message}" }
            }
        }
    }

    PdfDocToolScaffold(toolId, onBack, modifier, isBusy, statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null }) {
        ToolSectionCard(
            title = if (docName.isBlank()) "Select PDF" else docName,
            subtitle = "Uses real AES-128 PDFBox encryption and verifies output before reporting success."
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolPrimaryButton("Open PDF", icon = Icons.Default.FolderOpen, onClick = { picker.launch(arrayOf("application/pdf")) })
                if (activeFile != null) ToolBadgeChip(if (isEncrypted) "Encrypted" else "Unencrypted")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = mode == "PROTECT", onClick = { mode = "PROTECT" }, label = { Text("Add Password", fontSize = 11.5.sp) })
                FilterChip(selected = mode == "UNLOCK", onClick = { mode = "UNLOCK" }, label = { Text("Remove Password", fontSize = 11.5.sp) })
            }
            ToolTextField(value = userPass, onValueChange = { userPass = it }, label = if (mode == "PROTECT") "User Password (required to open)" else "Current Authorized Password", singleLine = true)
            if (mode == "PROTECT") {
                ToolTextField(value = ownerPass, onValueChange = { ownerPass = it }, label = "Owner Password (optional)", singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(allowPrint, { allowPrint = it }); Text("Allow Printing", color = theme.textPrimary, fontSize = 12.5.sp) }
                Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(allowCopy, { allowCopy = it }); Text("Allow Text/Content Copy", color = theme.textPrimary, fontSize = 12.5.sp) }
                Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(allowModify, { allowModify = it }); Text("Allow Modifications", color = theme.textPrimary, fontSize = 12.5.sp) }
            }
            ToolPrimaryButton(
                text = if (mode == "PROTECT") "Encrypt & Save" else "Unlock & Save",
                icon = if (mode == "PROTECT") Icons.Default.Lock else Icons.Default.LockOpen,
                enabled = activeFile != null && userPass.isNotEmpty(),
                onClick = { saveLauncher.launch(if (mode == "PROTECT") "protected_$docName" else "unlocked_$docName") }
            )
        }
    }
}

// --- #22 PDF Metadata Editor ---

@Composable
fun PdfMetadataScreen(toolId: PdfDocToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeFile by remember { mutableStateOf<File?>(null) }
    var docName by remember { mutableStateOf("") }
    var meta by remember { mutableStateOf(PdfMetadataInfo()) }
    var isBusy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            isBusy = true
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val tmp = PdfCoreEngine.copyUriToTempFile(context, uri, "meta_")
                    Triple(tmp, queryUriDisplayName(context, uri), PdfCoreEngine.readMetadata(context, tmp))
                }
            }
            isBusy = false
            res.onSuccess { (f, n, m) -> activeFile = f; docName = n; meta = m; status = "Loaded metadata (${m.pageCount} pages)." }
                .onFailure { error = it.message }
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
                            PdfCoreEngine.writeMetadata(context, f, out, meta)
                        } ?: error("Cannot write PDF.")
                    }
                }
                isBusy = false
                res.onSuccess { status = "Updated PDF metadata saved safely." }
                    .onFailure { error = it.message }
            }
        }
    }

    PdfDocToolScaffold(toolId, onBack, modifier, isBusy, statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null }) {
        ToolSectionCard(title = if (docName.isBlank()) "Select PDF to Inspect Metadata" else "$docName • ${formatDocBytes(meta.fileSizeBytes)}") {
            ToolPrimaryButton("Open PDF", icon = Icons.Default.FolderOpen, onClick = { picker.launch(arrayOf("application/pdf")) })
            if (activeFile != null) {
                ToolTextField(value = meta.title, onValueChange = { meta = meta.copy(title = it) }, label = "Title", singleLine = true)
                ToolTextField(value = meta.author, onValueChange = { meta = meta.copy(author = it) }, label = "Author", singleLine = true)
                ToolTextField(value = meta.subject, onValueChange = { meta = meta.copy(subject = it) }, label = "Subject", singleLine = true)
                ToolTextField(value = meta.keywords, onValueChange = { meta = meta.copy(keywords = it) }, label = "Keywords", singleLine = true)
                ToolTextField(value = meta.creator, onValueChange = { meta = meta.copy(creator = it) }, label = "Creator", singleLine = true)
                ToolPrimaryButton("Save Updated PDF", icon = Icons.Default.Download, onClick = { saveLauncher.launch("meta_$docName") })
            }
        }
    }
}

// --- #23 PDF Watermark Studio ---

@Composable
fun PdfWatermarkScreen(toolId: PdfDocToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    val scope = rememberCoroutineScope()

    var activeFile by remember { mutableStateOf<File?>(null) }
    var docName by remember { mutableStateOf("") }
    var wmText by remember { mutableStateOf("CONFIDENTIAL") }
    var opacity by remember { mutableFloatStateOf(0.25f) }
    var fontSize by remember { mutableFloatStateOf(42f) }
    var rotation by remember { mutableFloatStateOf(45f) }
    var tiled by remember { mutableStateOf(true) }
    var pageRange by remember { mutableStateOf("") }
    var isBusy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            withContext(Dispatchers.IO) {
                runCatching { PdfCoreEngine.copyUriToTempFile(context, uri, "wm_") to queryUriDisplayName(context, uri) }
            }.onSuccess { (f, n) -> activeFile = f; docName = n }
                .onFailure { error = it.message }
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
                            PdfCoreEngine.addTextWatermark(context, f, out, wmText, opacity, fontSize, rotation, tiled, pageRange)
                        } ?: error("Cannot write PDF.")
                    }
                }
                isBusy = false
                res.onSuccess { status = "Watermarked PDF saved!" }
                    .onFailure { error = it.message }
            }
        }
    }

    PdfDocToolScaffold(toolId, onBack, modifier, isBusy, statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null }) {
        ToolSectionCard(title = if (docName.isBlank()) "Select PDF to Watermark" else docName) {
            ToolPrimaryButton("Open PDF", icon = Icons.Default.FolderOpen, onClick = { picker.launch(arrayOf("application/pdf")) })
            ToolTextField(value = wmText, onValueChange = { wmText = it }, label = "Watermark Text", singleLine = true)
            ToolTextField(value = pageRange, onValueChange = { pageRange = it }, label = "Pages (blank = all, e.g. 1-3)", singleLine = true)
            Text("Opacity: ${(opacity * 100).toInt()}%", color = theme.textSecondary, fontSize = 12.sp)
            Slider(value = opacity, onValueChange = { opacity = it }, valueRange = 0.08f..0.85f)
            Text("Font size: ${fontSize.toInt()}pt", color = theme.textSecondary, fontSize = 12.sp)
            Slider(value = fontSize, onValueChange = { fontSize = it }, valueRange = 18f..96f)
            Text("Rotation: ${rotation.toInt()}°", color = theme.textSecondary, fontSize = 12.sp)
            Slider(value = rotation, onValueChange = { rotation = it }, valueRange = -90f..90f)
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(tiled, { tiled = it }); Text("Repeat watermark across page", color = theme.textPrimary, fontSize = 12.5.sp) }
            ToolPrimaryButton("Apply & Save", icon = Icons.Default.Download, enabled = activeFile != null && wmText.isNotBlank(), onClick = {
                saveLauncher.launch("watermarked_$docName")
            })
        }
    }
}
