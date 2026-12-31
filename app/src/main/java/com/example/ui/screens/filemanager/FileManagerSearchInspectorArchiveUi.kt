package com.example.ui.screens.filemanager

import android.graphics.Bitmap
import android.media.MediaPlayer
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Rotate90DegreesCw
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.filemanager.FileManagerFormatIntelligence
import com.example.data.filemanager.FileManagerStorageEngine
import com.example.model.FmCategory
import com.example.model.FmCrossToolAction
import com.example.model.FmFileInspection
import com.example.model.FmItem
import com.example.model.FmSearchQuery
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.FmUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun FileManagerSearchView(
    state: FmUiState,
    onUpdateQuery: (FmSearchQuery) -> Unit,
    onSaveSearch: (String) -> Unit,
    onDeleteSavedSearch: (String) -> Unit,
    onInspectItem: (FmItem) -> Unit,
    onOpenDirectory: (FmItem) -> Unit,
    onLaunchCrossTool: (FmCrossToolAction, FmItem) -> Unit = { _, _ -> },
    onSystemOpenWith: (FmItem) -> Unit = {},
    onShare: (FmItem) -> Unit = {}
) {
    val theme = LocalMetaTheme.current
    val q = state.searchQuery
    var openWithTarget by remember { mutableStateOf<FmItem?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = theme.screenHorizontalPadding, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedTextField(
            value = q.queryText,
            onValueChange = { onUpdateQuery(q.copy(queryText = it, discoveryMode = "NONE")) },
            label = { Text("Search names, extensions, or text content") },
            leadingIcon = { com.example.ui.icons.SolarIcon(com.example.ui.icons.SolarBoldIcons.Search, null, theme.textSecondary, 20.dp) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("fm_search_input")
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = q.extensionFilter,
                onValueChange = { onUpdateQuery(q.copy(extensionFilter = it, discoveryMode = "NONE")) },
                label = { Text("Ext (e.g. pdf)") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = { onSaveSearch(q.queryText.ifBlank { q.discoveryMode.ifBlank { "Filter" } }) },
                modifier = Modifier.align(Alignment.CenterVertically)
            ) {
                com.example.ui.icons.SolarIcon(com.example.ui.icons.SolarBoldIcons.Bookmark, null, theme.accent, 16.dp)
                Spacer(Modifier.width(4.dp))
                Text("Save")
            }
        }

        // Discovery Quick Modes
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "NONE" to "Standard",
                "RECENT" to "Recent",
                "DUPLICATES" to "Duplicates (SHA-256)",
                "LARGE_FILES" to "Large (>5 MB)",
                "OLD_FILES" to "Old (>90d)",
                "EMPTY_FOLDERS" to "Empty Folders",
                "NO_EXT" to "No Extension"
            ).forEach { (mode, label) ->
                FilterChip(
                    selected = q.discoveryMode == mode,
                    onClick = { onUpdateQuery(q.copy(discoveryMode = mode)) },
                    label = { Text(label, maxLines = 1) }
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = q.includeContent, onCheckedChange = { onUpdateQuery(q.copy(includeContent = it)) })
            Text("Search inside local text/JSON/XML files (opt-in)", color = theme.textSecondary, fontSize = theme.scaledSp(12f))
        }

        if (state.savedSearches.isNotEmpty() && q.queryText.isEmpty() && q.discoveryMode == "NONE") {
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                state.savedSearches.take(8).forEach { saved ->
                    FilterChip(
                        selected = false,
                        onClick = { onUpdateQuery(saved.query) },
                        label = { Text(saved.name) }
                    )
                }
            }
        }

        if (state.isSearching) {
            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = theme.accent)
            }
        } else {
            Text("${state.searchResults.size} matching item(s)", color = theme.textSecondary, fontSize = theme.scaledSp(12f))
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(state.searchResults, key = { it.id }) { item ->
                    var menuOpen by remember { mutableStateOf(false) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { if (item.isDirectory) onOpenDirectory(item) else onInspectItem(item) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        com.example.ui.icons.SolarIcon(
                            if (item.isDirectory) com.example.ui.icons.SolarBoldIcons.FolderBold else fmCategoryIcon(item.category),
                            null, theme.accent, 22.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(item.name, color = theme.textPrimary, fontSize = theme.scaledSp(13.5f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${FileManagerFormatIntelligence.formatBytes(item.sizeBytes)} • ${item.parentPathOrUri.substringAfterLast('/')}",
                                color = theme.textSecondary, fontSize = theme.scaledSp(11f), maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box {
                            IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(48.dp)) {
                                com.example.ui.icons.SolarIcon(com.example.ui.icons.SolarBoldIcons.MoreDots, "Item actions", theme.textTertiary, 18.dp)
                            }
                            FileContextMenuDropdown(
                                expanded = menuOpen,
                                item = item,
                                isPinned = item.pathOrUri in state.prefs.pinnedPaths,
                                isFavorite = item.pathOrUri in state.prefs.favoritePaths,
                                isInTrash = item.pathOrUri.contains("/.trash/"),
                                onDismiss = { menuOpen = false },
                                onOpen = { onOpenDirectory(item) },
                                onInspect = { onInspectItem(item) },
                                onOpenWithDialog = { openWithTarget = item },
                                onLaunchCrossTool = onLaunchCrossTool,
                                onSystemOpenWith = { onSystemOpenWith(item) },
                                onRename = {},
                                onCopy = {},
                                onMove = {},
                                onDuplicate = {},
                                onCompressZip = {},
                                onInspectArchive = {},
                                onExtractArchive = {},
                                onVerifyArchive = {},
                                onCalculateFolderSize = {},
                                onCreateShortcut = {},
                                onTogglePin = {},
                                onToggleFavorite = {},
                                onEditNote = {},
                                onShare = { onShare(item) },
                                onRestore = {},
                                onDelete = {},
                                showMutationActions = false
                            )
                        }
                    }
                    HorizontalDivider(color = theme.border.copy(alpha = 0.4f))
                }
            }
        }
    }

    openWithTarget?.let { target ->
        OpenWithChooserDialog(
            item = target,
            onDismiss = { openWithTarget = null },
            onSelectMetaTool = { action -> openWithTarget = null; onLaunchCrossTool(action, target) },
            onSelectSystemApp = { openWithTarget = null; onSystemOpenWith(target) }
        )
    }
}

@Composable
fun FileManagerArchiveView(
    state: FmUiState,
    onInspectArchive: (FmItem) -> Unit,
    onExtractArchive: (FmItem, Set<String>?) -> Unit,
    onVerifyArchive: (FmItem) -> Unit,
    onBackFromArchive: () -> Unit
) {
    val theme = LocalMetaTheme.current
    val archives = remember(state.allIndexedItems) {
        state.allIndexedItems.filter { !it.isDirectory && it.category == FmCategory.ARCHIVES }
    }
    var selectedEntries by remember { mutableStateOf(setOf<String>()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = theme.screenHorizontalPadding, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        val current = state.inspectedArchiveItem
        if (current != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { selectedEntries = emptySet(); onBackFromArchive() }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = theme.textPrimary)
                }
                Column(Modifier.weight(1f)) {
                    Text(current.name, color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(15f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${state.archiveEntries.size} entries • ${FileManagerFormatIntelligence.formatBytes(current.sizeBytes)}", color = theme.textSecondary, fontSize = theme.scaledSp(11.5f))
                }
            }
            Text(
                "Protected against path traversal (Zip Slip) and decompression bombs (512 MB cap). Note: native create/extract/verify supports ZIP; RAR/7Z/TAR require an external archive app.",
                color = theme.textTertiary, fontSize = theme.scaledSp(11f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onExtractArchive(current, selectedEntries.ifEmpty { null }) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Unarchive, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (selectedEntries.isEmpty()) "Extract All" else "Extract (${selectedEntries.size})")
                }
                OutlinedButton(onClick = { onVerifyArchive(current) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.VerifiedUser, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Verify")
                }
            }
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(state.archiveEntries) { entry ->
                    val checked = entry.name in selectedEntries
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (!entry.isUnsafePath && !entry.isDirectory) {
                                    selectedEntries = if (checked) selectedEntries - entry.name else selectedEntries + entry.name
                                }
                            }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!entry.isDirectory && !entry.isUnsafePath) {
                            Checkbox(checked = checked, onCheckedChange = {
                                selectedEntries = if (it) selectedEntries + entry.name else selectedEntries - entry.name
                            })
                        } else if (entry.isUnsafePath) {
                            Icon(Icons.Default.Warning, "Blocked unsafe path", tint = theme.errorColor, modifier = Modifier.padding(12.dp).size(18.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text(entry.name, color = if (entry.isUnsafePath) theme.errorColor else theme.textPrimary, fontSize = theme.scaledSp(12.5f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                if (entry.isUnsafePath) "Blocked unsafe path entry"
                                else "${FileManagerFormatIntelligence.formatBytes(entry.uncompressedBytes)} uncompressed",
                                color = if (entry.isUnsafePath) theme.errorColor else theme.textSecondary, fontSize = theme.scaledSp(10.5f)
                            )
                        }
                    }
                    HorizontalDivider(color = theme.border.copy(alpha = 0.35f))
                }
            }
        } else {
            Text("Archive Manager", color = theme.textPrimary, fontFamily = theme.fontHeading, fontSize = theme.scaledSp(16f), fontWeight = FontWeight.Bold)
            Text("Browse, verify, and safely extract ZIP archives. Select multiple files in the Files tab to create new ZIP archives.", color = theme.textSecondary, fontSize = theme.scaledSp(12f))
            if (archives.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.FolderZip, null, tint = theme.textTertiary, modifier = Modifier.size(38.dp))
                        Text("No archives found yet", color = theme.textPrimary, fontWeight = FontWeight.SemiBold)
                        Text("Import a ZIP file or compress files from the Files tab.", color = theme.textSecondary, fontSize = theme.scaledSp(12f))
                    }
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(archives, key = { it.id }) { arch ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (arch.extension == "zip") onInspectArchive(arch)
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Archive, null, tint = theme.accent, modifier = Modifier.size(24.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(arch.name, color = theme.textPrimary, fontWeight = FontWeight.Medium, fontSize = theme.scaledSp(13.5f))
                                Text(
                                    "${FileManagerFormatIntelligence.formatBytes(arch.sizeBytes)} • ${if (arch.extension == "zip") "Tap to browse/extract" else "External codec needed for .${arch.extension}"}",
                                    color = theme.textSecondary, fontSize = theme.scaledSp(11f)
                                )
                            }
                        }
                        HorizontalDivider(color = theme.border.copy(alpha = 0.4f))
                    }
                }
            }
        }
    }
}

@Composable
fun FileInspectorScreen(
    inspection: FmFileInspection,
    onBack: () -> Unit,
    onShare: (FmItem) -> Unit,
    onCrossToolAction: (FmCrossToolAction, FmItem) -> Unit,
    onTransformImage: (FmItem, Float, Int, Bitmap.CompressFormat, String, Int) -> Unit,
    onRequestInstallApk: (FmItem) -> Unit,
    onInspectArchive: (FmItem) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val theme = LocalMetaTheme.current
    val item = inspection.item
    val actions = remember(item) { FileManagerFormatIntelligence.relevantCrossToolActions(item) }

    var previewBitmap by remember(item.id) { mutableStateOf<Bitmap?>(null) }
    var mediaPlaying by remember { mutableStateOf(false) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var quality by remember { mutableFloatStateOf(85f) }

    LaunchedEffect(item.id) {
        if (item.category == FmCategory.IMAGES) {
            previewBitmap = withContext(Dispatchers.IO) {
                FileManagerStorageEngine.decodeSampledBitmap(context, item, maxDimPx = 1080)
            }
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            runCatching { mediaPlayer?.release() }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = theme.screenHorizontalPadding, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = theme.textPrimary)
            }
            Column(Modifier.weight(1f)) {
                Text(item.name, color = theme.textPrimary, fontFamily = theme.fontHeading, fontSize = theme.scaledSp(16f), fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${inspection.detectedSignature} • ${FileManagerFormatIntelligence.formatBytes(item.sizeBytes)}", color = theme.textSecondary, fontSize = theme.scaledSp(12f))
            }
            IconButton(onClick = { onShare(item) }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.Share, "Share", tint = theme.accent)
            }
        }

        // Risk / Mismatch Warning
        if (item.warningReason != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(theme.errorColor.copy(alpha = 0.14f))
                    .border(1.dp, theme.errorColor.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Warning, null, tint = theme.errorColor, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(item.warningReason!!, color = theme.textPrimary, fontSize = theme.scaledSp(12f))
            }
        }

        // Image Preview & Local Transforms
        previewBitmap?.let { bmp ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(theme.cardRadius))
                    .background(theme.cardContainerColor())
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Image(bitmap = bmp.asImageBitmap(), contentDescription = item.name, modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp).clip(RoundedCornerShape(8.dp)))
                Text("Image quality for converted copy: ${quality.toInt()}%", color = theme.textSecondary, fontSize = theme.scaledSp(11.5f))
                Slider(value = quality, onValueChange = { quality = it }, valueRange = 30f..100f)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onTransformImage(item, 90f, 0, Bitmap.CompressFormat.JPEG, "jpg", quality.toInt()) }) {
                        Icon(Icons.Default.Rotate90DegreesCw, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Rotate 90°")
                    }
                    OutlinedButton(onClick = { onTransformImage(item, 0f, 1280, Bitmap.CompressFormat.JPEG, "jpg", quality.toInt()) }) { Text("Resize 1280px") }
                    OutlinedButton(onClick = { onTransformImage(item, 0f, 0, Bitmap.CompressFormat.PNG, "png", 100) }) { Text("To PNG") }
                    OutlinedButton(onClick = { onTransformImage(item, 0f, 0, Bitmap.CompressFormat.WEBP, "webp", quality.toInt()) }) { Text("To WebP") }
                }
            }
        }

        // Audio Playback Preview
        if (item.category == FmCategory.AUDIO) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(theme.cardRadius))
                    .background(theme.cardContainerColor())
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text(inspection.mediaTitle ?: item.name, color = theme.textPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${inspection.mediaArtist ?: "Unknown artist"} • ${FileManagerFormatIntelligence.formatDuration(item.mediaDurationMs)}", color = theme.textSecondary, fontSize = theme.scaledSp(11.5f))
                }
                IconButton(
                    onClick = {
                        if (mediaPlaying) {
                            runCatching { mediaPlayer?.stop(); mediaPlayer?.release() }
                            mediaPlayer = null
                            mediaPlaying = false
                        } else {
                            runCatching {
                                val mp = MediaPlayer()
                                if (item.isSafUri) mp.setDataSource(context, Uri.parse(item.pathOrUri))
                                else mp.setDataSource(item.pathOrUri)
                                mp.setOnCompletionListener { mediaPlaying = false; it.release(); mediaPlayer = null }
                                mp.prepare()
                                mp.start()
                                mediaPlayer = mp
                                mediaPlaying = true
                            }
                        }
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(if (mediaPlaying) Icons.Default.Stop else Icons.Default.PlayArrow, "Play/Stop audio", tint = theme.accent)
                }
            }
        }

        // Relevant MetaTools Cross-Tool Actions
        if (actions.isNotEmpty() || item.extension == "zip") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(theme.cardRadius))
                    .background(theme.cardContainerColor())
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Open With MetaTools", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(14f))
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (item.extension == "zip") {
                        Button(onClick = { onInspectArchive(item) }) { Text("Browse / Extract ZIP") }
                    }
                    actions.forEach { act ->
                        OutlinedButton(onClick = { onCrossToolAction(act, item) }) { Text(act.label, maxLines = 1) }
                    }
                }
            }
        }

        // APK Metadata & Consent Install
        inspection.apkInfo?.let { apk ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(theme.cardRadius))
                    .background(theme.cardContainerColor())
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Android, null, tint = theme.accent)
                    Text("APK Package Inspector", color = theme.textPrimary, fontWeight = FontWeight.Bold)
                }
                InfoRow("Label", apk.appLabel ?: "Unknown")
                InfoRow("Package", apk.packageName ?: "Unknown")
                InfoRow("Version", "${apk.versionName ?: "?"} (${apk.versionCode ?: "?"})")
                InfoRow("SDK", "min ${apk.minSdk ?: "?"} / target ${apk.targetSdk ?: "?"}")
                InfoRow("Permissions", "${apk.permissionCount} declared")
                InfoRow("Cert SHA-256", apk.signatureDigest ?: "Unavailable")
                Text(apk.notes, color = theme.textTertiary, fontSize = theme.scaledSp(11f))
                Spacer(Modifier.height(4.dp))
                Button(onClick = { onRequestInstallApk(item) }) { Text("Install (Android System Prompt)") }
            }
        }

        // Core Metadata & Checksums
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(theme.cardRadius))
                .background(theme.cardContainerColor())
                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text("File Details & Checksums", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(14f))
            InfoRow("Path / URI", item.pathOrUri)
            InfoRow("MIME Type", item.mimeType)
            InfoRow("Modified", FileManagerFormatIntelligence.formatTimestamp(item.lastModifiedMs))
            InfoRow("Permissions", inspection.permissionsText)
            if (item.imageWidth != null && item.imageHeight != null) InfoRow("Dimensions", "${item.imageWidth}×${item.imageHeight} px")
            if (inspection.pdfPageCount != null) InfoRow("PDF Pages", "${inspection.pdfPageCount}")
            if (inspection.mediaResolution != null) InfoRow("Resolution", inspection.mediaResolution!!)
            if (inspection.mediaBitrate != null) InfoRow("Bitrate", inspection.mediaBitrate!!)
            if (inspection.encodingLabel != null) InfoRow("Encoding", inspection.encodingLabel!!)
            if (inspection.lineCount != null) InfoRow("Lines / Words", "${inspection.lineCount} lines • ${inspection.wordCount ?: 0} words")
            if (item.backupFormatLabel != null) InfoRow("Backup Format", item.backupFormatLabel!! + if (item.hasQeOverridesKey) " (_qe_overrides_)" else "")
            if (inspection.sha256.isNotEmpty()) {
                HorizontalDivider(color = theme.border.copy(alpha = 0.4f), modifier = Modifier.padding(vertical = 4.dp))
                InfoRow("SHA-256", inspection.sha256)
                InfoRow("SHA-1", inspection.sha1)
                InfoRow("MD5", inspection.md5)
                InfoRow("CRC32", inspection.crc32)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                OutlinedButton(onClick = { clipboard.setText(AnnotatedString(inspection.sha256)) }) {
                    Icon(Icons.Default.ContentCopy, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Copy SHA-256")
                }
                OutlinedButton(onClick = {
                    val report = buildString {
                        appendLine("Name: ${item.name}")
                        appendLine("Path: ${item.pathOrUri}")
                        appendLine("Size: ${item.sizeBytes} bytes")
                        appendLine("Signature: ${inspection.detectedSignature}")
                        appendLine("MIME: ${item.mimeType}")
                        appendLine("SHA-256: ${inspection.sha256}")
                        appendLine("MD5: ${inspection.md5}")
                    }
                    clipboard.setText(AnnotatedString(report))
                }) { Text("Copy Report") }
            }
        }

        // Text / JSON / XML Preview
        if (!inspection.textPreview.isNullOrEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(theme.cardRadius))
                    .background(theme.cardContainerColor())
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Content Preview (Read-Only)", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(13.5f))
                SelectionContainer {
                    Text(inspection.textPreview!!, color = theme.textSecondary, fontFamily = FontFamily.Monospace, fontSize = theme.scaledSp(11f))
                }
            }
        }

        // Hex Header
        if (inspection.hexHeader.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(theme.cardRadius))
                    .background(theme.cardContainerColor())
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Magic Header (First 64 Bytes)", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(13f))
                SelectionContainer {
                    Text(inspection.hexHeader, color = theme.textSecondary, fontFamily = FontFamily.Monospace, fontSize = theme.scaledSp(10.5f))
                }
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    val theme = LocalMetaTheme.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, color = theme.textTertiary, fontSize = theme.scaledSp(11.5f), modifier = Modifier.width(100.dp))
        SelectionContainer(modifier = Modifier.weight(1f)) {
            Text(value, color = theme.textPrimary, fontSize = theme.scaledSp(11.5f))
        }
    }
}
