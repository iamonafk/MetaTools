package com.example.ui.screens.jsonviewer

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.filemanager.FileManagerFormatIntelligence
import com.example.data.filemanager.MetaToolsFileRouter
import com.example.data.filemanager.PendingToolFilePayload
import com.example.data.jsonviewer.JsonViewerCapabilityCatalog
import com.example.data.jsonviewer.JsonViewerEngine
import com.example.data.jsonviewer.JsonViewerStore
import com.example.model.FmCrossToolAction
import com.example.model.JsonDocumentTab
import com.example.model.JsonFlatRow
import com.example.model.JsonNodeType
import com.example.model.JsonParseResult
import com.example.model.JsonSearchFilter
import com.example.model.JsonSearchMatch
import com.example.model.JsonSearchScope
import com.example.model.JsonTreeNode
import com.example.model.JsonViewMode
import com.example.model.JsonViewerPrefs
import com.example.ui.icons.SolarBoldIcons
import com.example.ui.icons.SolarIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

@Composable
fun JsonViewerScreen(
    initialPayload: PendingToolFilePayload? = null,
    onPayloadConsumed: (Long) -> Unit = {},
    onOpenBackupTool: (FmCrossToolAction, String, String) -> Unit = { _, _, _ -> },
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val store = remember(context) { JsonViewerStore(context) }

    var prefs by remember { mutableStateOf(store.load()) }
    fun updatePrefs(transform: (JsonViewerPrefs) -> JsonViewerPrefs) {
        val next = transform(prefs)
        prefs = next
        store.save(next)
    }

    var tabs by remember {
        mutableStateOf(
            listOf(
                JsonDocumentTab(
                    id = "welcome",
                    title = "sample.json",
                    rawText = DEFAULT_SAMPLE_JSON,
                    savedText = DEFAULT_SAMPLE_JSON
                )
            )
        )
    }
    var activeTabId by remember { mutableStateOf("welcome") }
    val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()

    var viewMode by remember { mutableStateOf(JsonViewMode.TREE) }
    var parseResult by remember { mutableStateOf<JsonParseResult?>(null) }
    var isParsing by remember { mutableStateOf(false) }
    var expandedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var searchFilter by remember { mutableStateOf(JsonSearchFilter()) }
    var showSearchBar by remember { mutableStateOf(false) }
    var matches by remember { mutableStateOf<List<JsonSearchMatch>>(emptyList()) }
    var activeMatchIdx by remember { mutableIntStateOf(0) }
    var searchJob by remember { mutableStateOf<Job?>(null) }
    var parseJob by remember { mutableStateOf<Job?>(null) }

    var statusMsg by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showJumpDialog by remember { mutableStateOf(false) }
    var showDiagnosticsDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showCapabilitiesDialog by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showNodeActionTarget by remember { mutableStateOf<JsonTreeNode?>(null) }
    var exportPreview by remember { mutableStateOf<Pair<String, String>?>(null) } // title to text
    var pendingSaveMime by remember { mutableStateOf("application/json") }
    var pendingSaveContent by remember { mutableStateOf("") }
    var discardTabCandidate by remember { mutableStateOf<JsonDocumentTab?>(null) }

    val treeListState = rememberLazyListState()

    fun updateActiveRaw(newText: String) {
        tabs = tabs.map { if (it.id == activeTab.id) it.copy(rawText = newText) else it }
    }

    fun openTextInTab(title: String, content: String, sourcePath: String? = null, readOnly: Boolean = false) {
        val newTab = JsonDocumentTab(
            id = UUID.randomUUID().toString(),
            title = title,
            sourcePathOrUri = sourcePath,
            rawText = content,
            savedText = content,
            isReadOnly = readOnly
        )
        tabs = (tabs.filterNot { it.id == "welcome" && !it.isDirty } + newTab).takeLast(8)
        activeTabId = newTab.id
        viewMode = JsonViewMode.TREE
        if (!sourcePath.isNullOrBlank()) {
            updatePrefs { p -> p.copy(recentFiles = (listOf(sourcePath) + p.recentFiles.filter { it != sourcePath }).take(30)) }
        }
    }

    // Consume incoming file directly from File Manager or Android Open With
    LaunchedEffect(initialPayload?.requestId) {
        val payload = initialPayload ?: return@LaunchedEffect
        val res = withContext(Dispatchers.IO) { MetaToolsFileRouter.readTextSafe(context, payload) }
        res.onSuccess { text ->
            openTextInTab(
                title = payload.displayName,
                content = text,
                sourcePath = payload.filePath ?: payload.uri.toString(),
                readOnly = payload.isReadOnly
            )
            statusMsg = "Loaded ${payload.displayName} (${FileManagerFormatIntelligence.formatBytes(text.toByteArray().size.toLong())})"
            errorMsg = null
        }.onFailure { err ->
            errorMsg = err.message ?: "Unable to read ${payload.displayName}."
        }
        onPayloadConsumed(payload.requestId)
    }

    // Re-parse on tab switch or content edit (debounced off main thread)
    LaunchedEffect(activeTab.id, activeTab.rawText) {
        parseJob?.cancel()
        parseJob = scope.launch {
            isParsing = true
            delay(120)
            val result = withContext(Dispatchers.Default) { JsonViewerEngine.parse(activeTab.rawText) }
            parseResult = result
            if (expandedIds.isEmpty() && result.root != null) {
                expandedIds = JsonViewerEngine.collectExpandableIds(result.root, maxDepth = 1)
            }
            isParsing = false
        }
    }

    // Re-run debounced search
    LaunchedEffect(parseResult?.root, searchFilter) {
        searchJob?.cancel()
        val root = parseResult?.root ?: run { matches = emptyList(); return@LaunchedEffect }
        searchJob = scope.launch {
            delay(180)
            val found = withContext(Dispatchers.Default) { JsonViewerEngine.search(root, searchFilter) }
            matches = found
            activeMatchIdx = 0
            if (searchFilter.query.isNotBlank() && found.isNotEmpty()) {
                val first = found.first()
                expandedIds = expandedIds + JsonViewerEngine.ancestorIdsForNode(root, first.nodeId)
                updatePrefs { p -> p.copy(searchHistory = (listOf(searchFilter.query.trim()) + p.searchHistory.filter { it != searchFilter.query.trim() }).take(30)) }
            }
        }
    }

    val openPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: error("Cannot read file stream.")
                    require(bytes.size <= 8 * 1024 * 1024) { "File exceeds 8 MB safe viewer limit." }
                    String(bytes, Charsets.UTF_8)
                }
            }
            res.onSuccess { text ->
                val name = uri.lastPathSegment?.substringAfterLast('/') ?: "picked.json"
                openTextInTab(name, text, uri.toString(), readOnly = false)
                statusMsg = "Opened $name"
                errorMsg = null
            }.onFailure { errorMsg = it.message ?: "Failed to open file." }
        }
    }

    val saveAsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(pendingSaveMime)) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(pendingSaveContent.toByteArray(Charsets.UTF_8))
                        out.flush()
                    } ?: error("Unable to open output destination.")
                }
            }
            res.onSuccess {
                if (pendingSaveMime == "application/json") {
                    tabs = tabs.map { if (it.id == activeTab.id) it.copy(savedText = activeTab.rawText) else it }
                }
                statusMsg = "Exported file successfully."
                errorMsg = null
            }.onFailure { errorMsg = it.message ?: "Export failed." }
        }
    }

    val matchIdSet = remember(matches) { matches.map { it.nodeId }.toSet() }
    val activeMatch = matches.getOrNull(activeMatchIdx)
    val flatRows: List<JsonFlatRow> = remember(parseResult?.root, expandedIds, matchIdSet, activeMatch?.nodeId) {
        JsonViewerEngine.flattenVisibleRows(parseResult?.root, expandedIds, matchIdSet, activeMatch?.nodeId)
    }

    fun jumpToNode(nodeId: String) {
        val root = parseResult?.root ?: return
        val nextExpanded = expandedIds + JsonViewerEngine.ancestorIdsForNode(root, nodeId)
        expandedIds = nextExpanded
        val nextRows = JsonViewerEngine.flattenVisibleRows(root, nextExpanded, matchIdSet, nodeId)
        val rowIdx = nextRows.indexOfFirst { it.node.id == nodeId }
        if (rowIdx >= 0) {
            scope.launch { treeListState.animateScrollToItem(rowIdx) }
        }
        viewMode = JsonViewMode.TREE
    }

    fun saveDirectIfWritable() {
        val path = activeTab.sourcePathOrUri
        val file = path?.takeIf { it.startsWith("/") }?.let(::File)
        if (file != null && file.canWrite() && !activeTab.isReadOnly) {
            val parsed = parseResult
            if (parsed != null && !parsed.isValid) {
                errorMsg = "Fix JSON errors before overwriting original file, or use Save As."
                return
            }
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        val tmp = File(file.parentFile, ".tmp_${System.nanoTime()}_${file.name}")
                        tmp.writeText(activeTab.rawText, Charsets.UTF_8)
                        if (!tmp.renameTo(file)) {
                            tmp.copyTo(file, overwrite = true)
                            tmp.delete()
                        }
                    }.isSuccess
                }
                if (ok) {
                    tabs = tabs.map { if (it.id == activeTab.id) it.copy(savedText = activeTab.rawText) else it }
                    statusMsg = "Saved ${file.name} atomically."
                } else {
                    errorMsg = "Could not overwrite file directly. Use Save As."
                }
            }
        } else {
            pendingSaveMime = "application/json"
            pendingSaveContent = activeTab.rawText
            saveAsLauncher.launch(activeTab.title.ifBlank { "formatted.json" })
        }
    }

    val colorScheme = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .testTag("json_viewer_screen")
    ) {
        // Top App Toolbar
        Surface(
            color = colorScheme.surface,
            tonalElevation = 2.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("json_viewer_back_button")
                ) {
                    SolarIcon(SolarBoldIcons.ArrowLeft, "Back", colorScheme.onSurface)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "JSON Viewer Pro",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            color = colorScheme.primaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "${JsonViewerCapabilityCatalog.all.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    val stats = parseResult?.stats
                    Text(
                        text = buildString {
                            append(activeTab.title)
                            if (activeTab.isDirty) append(" •")
                            if (stats != null) {
                                append("  ${FileManagerFormatIntelligence.formatBytes(stats.totalBytes.toLong())}")
                                append(" · ${stats.totalNodes} nodes · ${parseResult?.parseTimeMs ?: 0}ms")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = { showSearchBar = !showSearchBar },
                    modifier = Modifier.testTag("json_viewer_search_toggle")
                ) {
                    SolarIcon(SolarBoldIcons.Search, "Search JSON", if (showSearchBar) colorScheme.primary else colorScheme.onSurface)
                }
                IconButton(
                    onClick = { showJumpDialog = true },
                    modifier = Modifier.testTag("json_viewer_jump_button")
                ) {
                    SolarIcon(SolarBoldIcons.HashFingerprint, "Jump to path", colorScheme.onSurface)
                }
                Box {
                    IconButton(
                        onClick = { showOverflowMenu = true },
                        modifier = Modifier.testTag("json_viewer_more_button")
                    ) {
                        SolarIcon(SolarBoldIcons.MoreDots, "More options", colorScheme.onSurface)
                    }
                    DropdownMenu(expanded = showOverflowMenu, onDismissRequest = { showOverflowMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Open JSON File…") },
                            leadingIcon = { SolarIcon(SolarBoldIcons.FolderOpen, null, colorScheme.onSurface) },
                            onClick = {
                                showOverflowMenu = false
                                openPicker.launch(arrayOf("application/json", "text/json", "text/plain", "*/*"))
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Paste from Clipboard") },
                            leadingIcon = { SolarIcon(SolarBoldIcons.Copy, null, colorScheme.onSurface) },
                            onClick = {
                                showOverflowMenu = false
                                val txt = clipboard.getText()?.text
                                if (!txt.isNullOrBlank()) {
                                    openTextInTab("pasted.json", txt, null, readOnly = false)
                                    statusMsg = "Loaded JSON from clipboard."
                                } else errorMsg = "Clipboard is empty."
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("New Blank Tab") },
                            leadingIcon = { SolarIcon(SolarBoldIcons.Plus, null, colorScheme.onSurface) },
                            onClick = {
                                showOverflowMenu = false
                                openTextInTab("untitled_${tabs.size + 1}.json", "{\n  \n}", null, readOnly = false)
                            }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Beautify (2 spaces)") },
                            leadingIcon = { SolarIcon(SolarBoldIcons.Sparkle, null, colorScheme.onSurface) },
                            onClick = {
                                showOverflowMenu = false
                                JsonViewerEngine.format(activeTab.rawText, 2, false)
                                    .onSuccess { updateActiveRaw(it); statusMsg = "Formatted (2 spaces)." }
                                    .onFailure { errorMsg = it.message }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Beautify (4 spaces)") },
                            leadingIcon = { SolarIcon(SolarBoldIcons.Sparkle, null, colorScheme.onSurface) },
                            onClick = {
                                showOverflowMenu = false
                                JsonViewerEngine.format(activeTab.rawText, 4, false)
                                    .onSuccess { updateActiveRaw(it); statusMsg = "Formatted (4 spaces)." }
                                    .onFailure { errorMsg = it.message }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Sort Keys A–Z") },
                            leadingIcon = { SolarIcon(SolarBoldIcons.Sort, null, colorScheme.onSurface) },
                            onClick = {
                                showOverflowMenu = false
                                JsonViewerEngine.format(activeTab.rawText, prefs.indentSpaces, true)
                                    .onSuccess { updateActiveRaw(it); statusMsg = "Sorted object keys A–Z." }
                                    .onFailure { errorMsg = it.message }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Minify JSON") },
                            leadingIcon = { SolarIcon(SolarBoldIcons.Layers, null, colorScheme.onSurface) },
                            onClick = {
                                showOverflowMenu = false
                                JsonViewerEngine.format(activeTab.rawText, 0, false)
                                    .onSuccess { updateActiveRaw(it); statusMsg = "Minified JSON." }
                                    .onFailure { errorMsg = it.message }
                            }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Save / Save As") },
                            leadingIcon = { SolarIcon(SolarBoldIcons.Save, null, colorScheme.onSurface) },
                            onClick = { showOverflowMenu = false; saveDirectIfWritable() }
                        )
                        DropdownMenuItem(
                            text = { Text("Export / Convert (CSV, XML, Schema)") },
                            leadingIcon = { SolarIcon(SolarBoldIcons.Upload, null, colorScheme.onSurface) },
                            onClick = { showOverflowMenu = false; showExportDialog = true }
                        )
                        DropdownMenuItem(
                            text = { Text("Share JSON") },
                            leadingIcon = { SolarIcon(SolarBoldIcons.Share, null, colorScheme.onSurface) },
                            onClick = {
                                showOverflowMenu = false
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, activeTab.rawText.take(200_000))
                                    putExtra(Intent.EXTRA_SUBJECT, activeTab.title)
                                }
                                runCatching { context.startActivity(Intent.createChooser(share, "Share JSON")) }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Capabilities (${JsonViewerCapabilityCatalog.all.size})") },
                            leadingIcon = { SolarIcon(SolarBoldIcons.CheckCircle, null, colorScheme.onSurface) },
                            onClick = { showOverflowMenu = false; showCapabilitiesDialog = true }
                        )
                    }
                }
            }
        }

        // Open Document Tabs Strip
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(colorScheme.surfaceContainerLow)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(tabs, key = { it.id }) { tab ->
                val selected = tab.id == activeTab.id
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) colorScheme.primaryContainer else colorScheme.surfaceContainer,
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            activeTabId = tab.id
                            expandedIds = emptySet()
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SolarIcon(SolarBoldIcons.CodeBrackets, null, if (selected) colorScheme.primary else colorScheme.onSurfaceVariant, 16.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = tab.title + if (tab.isDirty) " •" else "",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            color = if (selected) colorScheme.onPrimaryContainer else colorScheme.onSurface
                        )
                        if (tabs.size > 1) {
                            Spacer(Modifier.width(4.dp))
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        if (tab.isDirty) discardTabCandidate = tab
                                        else {
                                            val rest = tabs.filterNot { it.id == tab.id }
                                            tabs = rest
                                            if (activeTabId == tab.id) activeTabId = rest.last().id
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                SolarIcon(SolarBoldIcons.Close, "Close tab", colorScheme.onSurfaceVariant, 14.dp)
                            }
                        }
                    }
                }
            }
        }

        // Validation Status Banner & Backup Quick Actions
        val pr = parseResult
        if (pr != null) {
            val dupCount = pr.stats.duplicateKeyCount
            Surface(
                color = when {
                    !pr.isValid -> colorScheme.errorContainer
                    dupCount > 0 -> colorScheme.tertiaryContainer
                    else -> colorScheme.secondaryContainer.copy(alpha = 0.5f)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showDiagnosticsDialog = true }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SolarIcon(
                        icon = if (pr.isValid) {
                            if (dupCount > 0) SolarBoldIcons.WarningTriangle else SolarBoldIcons.CheckCircle
                        } else SolarBoldIcons.WarningTriangle,
                        contentDescription = null,
                        tint = if (!pr.isValid) colorScheme.onErrorContainer else colorScheme.onSecondaryContainer,
                        size = 16.dp
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when {
                            !pr.isValid -> pr.diagnostics.firstOrNull()?.let {
                                "Invalid JSON (L${it.line}:C${it.column}): ${it.message}"
                            } ?: "Invalid JSON syntax"
                            dupCount > 0 -> "Valid JSON • $dupCount duplicate key warning(s) — tap to inspect"
                            pr.stats.isMetaConfigBackup -> "Valid MetaConfig Backup JSON${if (pr.stats.hasQeOverrides) " (_qe_overrides_)" else ""}"
                            else -> "Valid JSON • Depth ${pr.stats.maxDepth}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (!pr.isValid) colorScheme.onErrorContainer else colorScheme.onSecondaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "Details",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (!pr.isValid) colorScheme.onErrorContainer else colorScheme.primary
                    )
                }
            }
        }

        // MetaConfig Backup Tool Shortcuts (only shown when backup structure detected)
        if (pr?.stats?.isMetaConfigBackup == true) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = false,
                        onClick = { onOpenBackupTool(FmCrossToolAction.FLAG_ANALYSIS, activeTab.title, activeTab.rawText) },
                        label = { Text("Flag Analysis") },
                        leadingIcon = { SolarIcon(SolarBoldIcons.ChartBar, null, colorScheme.primary, 16.dp) }
                    )
                }
                item {
                    FilterChip(
                        selected = false,
                        onClick = { onOpenBackupTool(FmCrossToolAction.BACKUP_MERGE, activeTab.title, activeTab.rawText) },
                        label = { Text("Merge Tool") },
                        leadingIcon = { SolarIcon(SolarBoldIcons.Layers, null, colorScheme.primary, 16.dp) }
                    )
                }
                item {
                    FilterChip(
                        selected = false,
                        onClick = { onOpenBackupTool(FmCrossToolAction.MAPPING_COMPARATOR, activeTab.title, activeTab.rawText) },
                        label = { Text("Comparator") },
                        leadingIcon = { SolarIcon(SolarBoldIcons.Backup, null, colorScheme.primary, 16.dp) }
                    )
                }
            }
        }

        // Collapsible Advanced Search Bar
        if (showSearchBar) {
            Surface(
                color = colorScheme.surfaceContainer,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = searchFilter.query,
                            onValueChange = { searchFilter = searchFilter.copy(query = it) },
                            placeholder = { Text("Search keys, values, or regex…", maxLines = 1) },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("json_viewer_search_input"),
                            trailingIcon = {
                                if (searchFilter.query.isNotEmpty()) {
                                    IconButton(onClick = { searchFilter = searchFilter.copy(query = "") }) {
                                        SolarIcon(SolarBoldIcons.Close, "Clear search", colorScheme.onSurfaceVariant, 18.dp)
                                    }
                                }
                            }
                        )
                        if (matches.isNotEmpty()) {
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "${activeMatchIdx + 1}/${matches.size}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            IconButton(
                                onClick = {
                                    val prev = if (activeMatchIdx <= 0) matches.lastIndex else activeMatchIdx - 1
                                    activeMatchIdx = prev
                                    jumpToNode(matches[prev].nodeId)
                                }
                            ) {
                                SolarIcon(SolarBoldIcons.ChevronUp, "Previous match", colorScheme.onSurface)
                            }
                            IconButton(
                                onClick = {
                                    val next = (activeMatchIdx + 1) % matches.size
                                    activeMatchIdx = next
                                    jumpToNode(matches[next].nodeId)
                                }
                            ) {
                                SolarIcon(SolarBoldIcons.ChevronDown, "Next match", colorScheme.onSurface)
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = searchFilter.scope == JsonSearchScope.KEYS,
                                onClick = {
                                    searchFilter = searchFilter.copy(
                                        scope = if (searchFilter.scope == JsonSearchScope.KEYS) JsonSearchScope.BOTH else JsonSearchScope.KEYS
                                    )
                                },
                                label = { Text("Keys") }
                            )
                        }
                        item {
                            FilterChip(
                                selected = searchFilter.scope == JsonSearchScope.VALUES,
                                onClick = {
                                    searchFilter = searchFilter.copy(
                                        scope = if (searchFilter.scope == JsonSearchScope.VALUES) JsonSearchScope.BOTH else JsonSearchScope.VALUES
                                    )
                                },
                                label = { Text("Values") }
                            )
                        }
                        item {
                            FilterChip(
                                selected = searchFilter.exactMatch,
                                onClick = { searchFilter = searchFilter.copy(exactMatch = !searchFilter.exactMatch) },
                                label = { Text("Exact") }
                            )
                        }
                        item {
                            FilterChip(
                                selected = searchFilter.caseSensitive,
                                onClick = { searchFilter = searchFilter.copy(caseSensitive = !searchFilter.caseSensitive) },
                                label = { Text("Aa") }
                            )
                        }
                        item {
                            FilterChip(
                                selected = searchFilter.useRegex,
                                onClick = { searchFilter = searchFilter.copy(useRegex = !searchFilter.useRegex) },
                                label = { Text("Regex") }
                            )
                        }
                        item {
                            FilterChip(
                                selected = searchFilter.numberOnly,
                                onClick = { searchFilter = searchFilter.copy(numberOnly = !searchFilter.numberOnly, booleanOnly = false) },
                                label = { Text("Numbers") }
                            )
                        }
                        item {
                            FilterChip(
                                selected = searchFilter.booleanOnly,
                                onClick = { searchFilter = searchFilter.copy(booleanOnly = !searchFilter.booleanOnly, numberOnly = false) },
                                label = { Text("Booleans") }
                            )
                        }
                    }
                    if (matches.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(matches.take(25), key = { it.nodeId }) { m ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (m.nodeId == activeMatch?.nodeId) colorScheme.primaryContainer else colorScheme.surface,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            activeMatchIdx = matches.indexOf(m).coerceAtLeast(0)
                                            jumpToNode(m.nodeId)
                                        }
                                ) {
                                    Text(
                                        text = "${m.path} = ${m.valuePreview}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Mode Tabs (Tree / Raw / Stats)
        TabRow(selectedTabIndex = viewMode.ordinal) {
            JsonViewMode.entries.forEach { mode ->
                Tab(
                    selected = viewMode == mode,
                    onClick = { viewMode = mode },
                    text = { Text(mode.label, fontWeight = if (viewMode == mode) FontWeight.Bold else FontWeight.Medium) },
                    modifier = Modifier.testTag("json_viewer_tab_${mode.name.lowercase()}")
                )
            }
        }

        if (isParsing) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        // Inline Status / Error Feedback
        statusMsg?.let { msg ->
            Surface(
                color = colorScheme.primaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { statusMsg = null }
            ) {
                Text(
                    text = msg,
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
        errorMsg?.let { msg ->
            Surface(
                color = colorScheme.errorContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { errorMsg = null }
            ) {
                Text(
                    text = msg,
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.onErrorContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        // Main Content Pane
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (viewMode) {
                JsonViewMode.TREE -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Quick Tree Toolbar
                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colorScheme.surfaceContainerLowest)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            item {
                                TextButton(onClick = {
                                    expandedIds = JsonViewerEngine.collectExpandableIds(parseResult?.root)
                                }) { Text("Expand All") }
                            }
                            item {
                                TextButton(onClick = {
                                    expandedIds = parseResult?.root?.id?.let { setOf(it) } ?: emptySet()
                                }) { Text("Collapse All") }
                            }
                            item {
                                TextButton(onClick = {
                                    expandedIds = JsonViewerEngine.collectExpandableIds(parseResult?.root, maxDepth = 2)
                                }) { Text("Depth 2") }
                            }
                            item {
                                TextButton(onClick = {
                                    val next = (prefs.fontSizeSp - 1).coerceAtLeast(10)
                                    updatePrefs { it.copy(fontSizeSp = next) }
                                }) { Text("A−") }
                            }
                            item {
                                TextButton(onClick = {
                                    val next = (prefs.fontSizeSp + 1).coerceAtMost(20)
                                    updatePrefs { it.copy(fontSizeSp = next) }
                                }) { Text("A+") }
                            }
                        }
                        if (flatRows.isEmpty() && !isParsing) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                                    SolarIcon(SolarBoldIcons.WarningTriangle, null, colorScheme.onSurfaceVariant, 36.dp)
                                    Spacer(Modifier.height(8.dp))
                                    Text("No tree nodes to display", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Switch to Raw / Edit to fix syntax errors or paste JSON.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    Button(onClick = { viewMode = JsonViewMode.RAW }) { Text("Open Raw Editor") }
                                }
                            }
                        } else {
                            LazyColumn(
                                state = treeListState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                items(flatRows, key = { it.node.id }) { row ->
                                    JsonTreeRowItem(
                                        row = row,
                                        fontSizeSp = prefs.fontSizeSp,
                                        showIndentGuides = prefs.showIndentGuides,
                                        onToggle = {
                                            val id = row.node.id
                                            if (row.node.isContainer) {
                                                expandedIds = if (id in expandedIds) expandedIds - id else expandedIds + id
                                            } else {
                                                showNodeActionTarget = row.node
                                            }
                                        },
                                        onMore = { showNodeActionTarget = row.node }
                                    )
                                }
                            }
                        }
                    }
                }

                JsonViewMode.RAW -> {
                    val vScroll = rememberScrollState()
                    val hScroll = rememberScrollState()
                    val lines = remember(activeTab.rawText) { activeTab.rawText.split('\n') }
                    Column(modifier = Modifier.fillMaxSize()) {
                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colorScheme.surfaceContainerLowest)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            item {
                                FilterChip(
                                    selected = prefs.showLineNumbers,
                                    onClick = { updatePrefs { it.copy(showLineNumbers = !it.showLineNumbers) } },
                                    label = { Text("Lines") }
                                )
                            }
                            item {
                                FilterChip(
                                    selected = prefs.wordWrap,
                                    onClick = { updatePrefs { it.copy(wordWrap = !it.wordWrap) } },
                                    label = { Text("Wrap") }
                                )
                            }
                            item {
                                TextButton(onClick = {
                                    JsonViewerEngine.format(activeTab.rawText, 2, false)
                                        .onSuccess { updateActiveRaw(it); statusMsg = "Beautified." }
                                        .onFailure { errorMsg = it.message }
                                }) { Text("Format") }
                            }
                            item {
                                TextButton(onClick = {
                                    JsonViewerEngine.format(activeTab.rawText, 0, false)
                                        .onSuccess { updateActiveRaw(it); statusMsg = "Minified." }
                                        .onFailure { errorMsg = it.message }
                                }) { Text("Minify") }
                            }
                            item {
                                TextButton(onClick = { saveDirectIfWritable() }) { Text("Save") }
                            }
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(vScroll)
                                .padding(vertical = 6.dp)
                        ) {
                            if (prefs.showLineNumbers) {
                                Column(
                                    modifier = Modifier
                                        .background(colorScheme.surfaceContainerLow)
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                    horizontalAlignment = Alignment.End
                                ) {
                                    lines.indices.take(4000).forEach { idx ->
                                        Text(
                                            text = "${idx + 1}",
                                            style = TextStyle(
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = prefs.fontSizeSp.sp,
                                                lineHeight = (prefs.fontSizeSp + 6).sp,
                                                color = colorScheme.onSurfaceVariant
                                            )
                                        )
                                    }
                                }
                            }
                            val fieldMod = if (prefs.wordWrap) {
                                Modifier.weight(1f).padding(horizontal = 10.dp)
                            } else {
                                Modifier.weight(1f).horizontalScroll(hScroll).padding(horizontal = 10.dp)
                            }
                            BasicTextField(
                                value = activeTab.rawText,
                                onValueChange = { if (!activeTab.isReadOnly) updateActiveRaw(it) },
                                textStyle = TextStyle(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = prefs.fontSizeSp.sp,
                                    lineHeight = (prefs.fontSizeSp + 6).sp,
                                    color = colorScheme.onBackground
                                ),
                                cursorBrush = SolidColor(colorScheme.primary),
                                modifier = fieldMod.testTag("json_viewer_raw_editor")
                            )
                        }
                    }
                }

                JsonViewMode.STATS -> {
                    val st = parseResult?.stats
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 680.dp)
                            .align(Alignment.TopCenter),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            if (st == null) {
                                CircularProgressIndicator()
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = colorScheme.surfaceContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Document Metrics", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        StatLine("File Size", FileManagerFormatIntelligence.formatBytes(st.totalBytes.toLong()))
                                        StatLine("Lines", "${st.lineCount}")
                                        StatLine("Total Nodes", "${st.totalNodes}")
                                        StatLine("Max Nesting Depth", "${st.maxDepth}")
                                        StatLine("Top-Level Keys", "${st.topLevelKeys}")
                                        StatLine("Duplicate Key Warnings", "${st.duplicateKeyCount}")
                                        StatLine("Parse Time", "${parseResult?.parseTimeMs ?: 0} ms")
                                        StatLine("MetaConfig Backup", if (st.isMetaConfigBackup) "Yes" else "No")
                                        StatLine("_qe_overrides_ Present", if (st.hasQeOverrides) "Yes" else "No")
                                    }
                                }
                            }
                        }
                        if (st != null && st.totalNodes > 0) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = colorScheme.surfaceContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Type Distribution", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        TypeDistBar("Objects", st.objectCount, st.totalNodes, colorScheme.primary)
                                        TypeDistBar("Arrays", st.arrayCount, st.totalNodes, colorScheme.secondary)
                                        TypeDistBar("Strings", st.stringCount, st.totalNodes, colorScheme.tertiary)
                                        TypeDistBar("Numbers", st.numberCount, st.totalNodes, colorScheme.primary.copy(alpha = 0.7f))
                                        TypeDistBar("Booleans", st.booleanCount, st.totalNodes, colorScheme.secondary.copy(alpha = 0.7f))
                                        TypeDistBar("Nulls", st.nullCount, st.totalNodes, colorScheme.outline)
                                    }
                                }
                            }
                        }
                        if (prefs.favoritePaths.isNotEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = colorScheme.surfaceContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("Bookmarked JSON Paths", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        prefs.favoritePaths.forEach { fav ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(48.dp)
                                                    .clickable {
                                                        val found = JsonViewerEngine.findNodeByPath(parseResult?.root, fav)
                                                        if (found != null) jumpToNode(found.id)
                                                        else errorMsg = "Path '$fav' not found in current document."
                                                    },
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                SolarIcon(SolarBoldIcons.Bookmark, null, colorScheme.primary, 18.dp)
                                                Spacer(Modifier.width(8.dp))
                                                Text(fav, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                                IconButton(onClick = { updatePrefs { p -> p.copy(favoritePaths = p.favoritePaths - fav) } }) {
                                                    SolarIcon(SolarBoldIcons.Close, "Remove bookmark", colorScheme.onSurfaceVariant, 16.dp)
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
    }

    // --- Dialogs ---

    if (showJumpDialog) {
        var pathInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showJumpDialog = false },
            title = { Text("Jump to JSON Path") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Examples: $.flags[0], backup.50769[0], meta.version", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = pathInput,
                        onValueChange = { pathInput = it },
                        singleLine = true,
                        label = { Text("JSON Path") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val found = JsonViewerEngine.findNodeByPath(parseResult?.root, pathInput)
                    if (found != null) {
                        jumpToNode(found.id)
                        statusMsg = "Jumped to ${found.path}"
                        showJumpDialog = false
                    } else {
                        errorMsg = "Path '$pathInput' not found."
                    }
                }) { Text("Jump") }
            },
            dismissButton = { TextButton(onClick = { showJumpDialog = false }) { Text("Cancel") } }
        )
    }

    showNodeActionTarget?.let { node ->
        AlertDialog(
            onDismissRequest = { showNodeActionTarget = null },
            title = { Text(node.key ?: node.path, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Path: ${node.path}", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                    Text("Type: ${node.type.label}  •  Depth: ${node.depth}", style = MaterialTheme.typography.bodySmall)
                    if (!node.primitiveValue.isNullOrEmpty()) {
                        Surface(color = colorScheme.surfaceContainer, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = node.primitiveValue.take(600),
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                    HorizontalDivider()
                    NodeActionRow("Copy Path", SolarBoldIcons.HashFingerprint) {
                        clipboard.setText(AnnotatedString(node.path)); statusMsg = "Copied path."; showNodeActionTarget = null
                    }
                    if (node.key != null) {
                        NodeActionRow("Copy Key", SolarBoldIcons.Copy) {
                            clipboard.setText(AnnotatedString(node.key)); statusMsg = "Copied key."; showNodeActionTarget = null
                        }
                    }
                    NodeActionRow("Copy Value (Pretty JSON)", SolarBoldIcons.CodeBrackets) {
                        val v = if (node.isContainer) JsonViewerEngine.serializeNode(node, 2) else node.primitiveValue.orEmpty()
                        clipboard.setText(AnnotatedString(v)); statusMsg = "Copied value."; showNodeActionTarget = null
                    }
                    if (node.isContainer) {
                        NodeActionRow("Expand Branch", SolarBoldIcons.TreeBranch) {
                            expandedIds = expandedIds + JsonViewerEngine.collectBranchIds(node); showNodeActionTarget = null
                        }
                        NodeActionRow("Collapse Branch", SolarBoldIcons.TreeBranch) {
                            expandedIds = expandedIds - JsonViewerEngine.collectBranchIds(node); showNodeActionTarget = null
                        }
                    }
                    val isFav = node.path in prefs.favoritePaths
                    NodeActionRow(if (isFav) "Remove Path Bookmark" else "Bookmark Path", SolarBoldIcons.Bookmark) {
                        updatePrefs { p ->
                            p.copy(favoritePaths = if (isFav) p.favoritePaths - node.path else (listOf(node.path) + p.favoritePaths).take(50))
                        }
                        showNodeActionTarget = null
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showNodeActionTarget = null }) { Text("Close") } }
        )
    }

    if (showDiagnosticsDialog) {
        val list = parseResult?.diagnostics.orEmpty()
        AlertDialog(
            onDismissRequest = { showDiagnosticsDialog = false },
            title = { Text("Validation Diagnostics (${list.size})") },
            text = {
                if (list.isEmpty()) {
                    Text("No syntax errors or duplicate-key warnings detected.")
                } else {
                    LazyColumn(modifier = Modifier.height(260.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(list) { d ->
                            Surface(
                                color = if (d.severity == "ERROR") colorScheme.errorContainer else colorScheme.tertiaryContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("${d.severity} • Line ${d.line}, Col ${d.column}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                                    Text(d.message, style = MaterialTheme.typography.bodySmall)
                                    Text(d.path, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showDiagnosticsDialog = false }) { Text("Done") } }
        )
    }

    if (showExportDialog) {
        val root = parseResult?.root
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = { Text("Export & Convert JSON") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (root == null) {
                        Text("Fix JSON syntax errors before converting to CSV, XML, or JSON Schema.")
                    } else {
                        NodeActionRow("Export Formatted JSON (SAF)", SolarBoldIcons.Save) {
                            pendingSaveMime = "application/json"
                            pendingSaveContent = JsonViewerEngine.serializeNode(root, 2)
                            showExportDialog = false
                            saveAsLauncher.launch("${activeTab.title.substringBeforeLast('.')}_pretty.json")
                        }
                        NodeActionRow("Export Minified JSON (SAF)", SolarBoldIcons.Layers) {
                            pendingSaveMime = "application/json"
                            pendingSaveContent = JsonViewerEngine.serializeNode(root, 0)
                            showExportDialog = false
                            saveAsLauncher.launch("${activeTab.title.substringBeforeLast('.')}.min.json")
                        }
                        NodeActionRow("Convert & Preview CSV", SolarBoldIcons.Document) {
                            exportPreview = "CSV Export" to JsonViewerEngine.toCsv(root)
                            showExportDialog = false
                        }
                        NodeActionRow("Convert & Preview XML", SolarBoldIcons.CodeBrackets) {
                            exportPreview = "XML Export" to JsonViewerEngine.toXml(root)
                            showExportDialog = false
                        }
                        NodeActionRow("Generate Draft-07 Schema", SolarBoldIcons.ShieldCheck) {
                            exportPreview = "JSON Schema (Draft-07)" to JsonViewerEngine.toDraft07Schema(root, activeTab.title)
                            showExportDialog = false
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showExportDialog = false }) { Text("Close") } }
        )
    }

    exportPreview?.let { (title, content) ->
        AlertDialog(
            onDismissRequest = { exportPreview = null },
            title = { Text(title) },
            text = {
                Surface(color = colorScheme.surfaceContainer, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth().height(260.dp)) {
                    Text(
                        text = content.take(8000),
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.verticalScroll(rememberScrollState()).padding(10.dp)
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    clipboard.setText(AnnotatedString(content))
                    statusMsg = "Copied $title to clipboard."
                    exportPreview = null
                }) { Text("Copy") }
            },
            dismissButton = {
                OutlinedButton(onClick = {
                    val ext = when {
                        title.contains("CSV") -> "csv"
                        title.contains("XML") -> "xml"
                        else -> "schema.json"
                    }
                    pendingSaveMime = when (ext) {
                        "csv" -> "text/csv"
                        "xml" -> "application/xml"
                        else -> "application/json"
                    }
                    pendingSaveContent = content
                    exportPreview = null
                    saveAsLauncher.launch("${activeTab.title.substringBeforeLast('.')}.$ext")
                }) { Text("Save File") }
            }
        )
    }

    if (showCapabilitiesDialog) {
        var selectedDomain by remember { mutableStateOf("All") }
        val filtered = remember(selectedDomain) {
            if (selectedDomain == "All") JsonViewerCapabilityCatalog.all
            else JsonViewerCapabilityCatalog.all.filter { it.domain == selectedDomain }
        }
        AlertDialog(
            onDismissRequest = { showCapabilitiesDialog = false },
            title = { Text("JSON Viewer Pro (${JsonViewerCapabilityCatalog.all.size} Capabilities)") },
            text = {
                Column(modifier = Modifier.height(340.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(selected = selectedDomain == "All", onClick = { selectedDomain = "All" }, label = { Text("All") })
                        }
                        items(JsonViewerCapabilityCatalog.domains) { d ->
                            FilterChip(selected = selectedDomain == d, onClick = { selectedDomain = d }, label = { Text(d) })
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(filtered, key = { it.id }) { cap ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(cap.id, style = MaterialTheme.typography.labelSmall, color = colorScheme.primary, fontFamily = FontFamily.Monospace)
                                Spacer(Modifier.width(8.dp))
                                Text(cap.title, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCapabilitiesDialog = false }) { Text("Close") } }
        )
    }

    discardTabCandidate?.let { tab ->
        AlertDialog(
            onDismissRequest = { discardTabCandidate = null },
            title = { Text("Unsaved Changes") },
            text = { Text("'${tab.title}' has unsaved edits. Close without saving?") },
            confirmButton = {
                Button(onClick = {
                    val rest = tabs.filterNot { it.id == tab.id }
                    tabs = rest
                    if (activeTabId == tab.id) activeTabId = rest.last().id
                    discardTabCandidate = null
                }) { Text("Discard") }
            },
            dismissButton = { TextButton(onClick = { discardTabCandidate = null }) { Text("Keep Editing") } }
        )
    }
}

@Composable
private fun JsonTreeRowItem(
    row: JsonFlatRow,
    fontSizeSp: Int,
    showIndentGuides: Boolean,
    onToggle: () -> Unit,
    onMore: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val node = row.node
    val bgColor = when {
        row.isActiveMatch -> cs.primaryContainer
        row.isMatch -> cs.secondaryContainer.copy(alpha = 0.65f)
        else -> Color.Transparent
    }
    val valueColor = when (node.type) {
        JsonNodeType.STRING -> cs.tertiary
        JsonNodeType.NUMBER -> cs.primary
        JsonNodeType.BOOLEAN -> cs.secondary
        JsonNodeType.NULL -> cs.outline
        else -> cs.onSurfaceVariant
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .clickable(onClick = onToggle)
            .padding(start = (node.depth * 12).dp, top = 4.dp, bottom = 4.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showIndentGuides && node.depth > 0) {
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .height(22.dp)
                    .background(cs.outlineVariant.copy(alpha = 0.5f))
            )
            Spacer(Modifier.width(6.dp))
        }
        if (node.isContainer) {
            SolarIcon(
                icon = if (row.isExpanded) SolarBoldIcons.ChevronDown else SolarBoldIcons.ChevronRight,
                contentDescription = if (row.isExpanded) "Collapse" else "Expand",
                tint = cs.onSurfaceVariant,
                size = 16.dp
            )
        } else {
            Spacer(Modifier.width(16.dp))
        }
        Spacer(Modifier.width(4.dp))
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (node.key != null) {
                Text(
                    text = "${node.key}: ",
                    style = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = fontSizeSp.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val valText = when (node.type) {
                JsonNodeType.OBJECT -> if (row.isExpanded) "{${node.childCount}}" else "{… ${node.childCount} keys}"
                JsonNodeType.ARRAY -> if (row.isExpanded) "[${node.childCount}]" else "[… ${node.childCount} items]"
                JsonNodeType.STRING -> "\"${node.primitiveValue.orEmpty().take(120)}\""
                else -> node.primitiveValue.orEmpty()
            }
            Text(
                text = valText,
                style = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = fontSizeSp.sp,
                    color = valueColor
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
        }
        IconButton(onClick = onMore) {
            SolarIcon(SolarBoldIcons.MoreDots, "Node actions", cs.onSurfaceVariant, 16.dp)
        }
    }
}

@Composable
private fun NodeActionRow(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SolarIcon(icon, null, MaterialTheme.colorScheme.primary, 18.dp)
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun TypeDistBar(label: String, count: Int, total: Int, color: Color) {
    val frac = if (total <= 0) 0f else count.toFloat() / total.toFloat()
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text("$count (${(frac * 100).toInt()}%)", style = MaterialTheme.typography.labelMedium, fontFamily = FontFamily.Monospace)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(frac.coerceIn(0f, 1f))
                    .height(6.dp)
                    .background(color)
            )
        }
    }
}

private const val DEFAULT_SAMPLE_JSON = """{
  "app": "MetaTools",
  "version": "4.14.97",
  "viewer": "JSON Viewer Pro",
  "features": {
    "lazyTree": true,
    "regexSearch": true,
    "duplicateKeyCheck": true,
    "exportFormats": ["JSON", "CSV", "XML", "Draft-07 Schema"]
  },
  "backup": {
    "50769": [
      { "name": "sample_flag", "enabled": true }
    ]
  }
}"""
