package com.example.ui.screens.filemanager

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.SettingsBackupRestore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.filemanager.FileManagerCapabilityCatalog
import com.example.data.filemanager.FileManagerFormatIntelligence
import com.example.data.filemanager.FileManagerStorageEngine
import com.example.data.filemanager.StorageAccessLevel
import com.example.model.FmBatchRenameRule
import com.example.model.FmCategory
import com.example.model.FmCrossToolAction
import com.example.model.FmFolderMeta
import com.example.model.FmItem
import com.example.model.FmSortDirection
import com.example.model.FmSortField
import com.example.model.FmStorageVolume
import com.example.model.FmTab
import com.example.model.FmViewMode
import com.example.ui.icons.SolarBoldIcons
import com.example.ui.icons.SolarIcon
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.FmClipboardOp
import com.example.viewmodel.FmUiState
import java.io.File

fun fmCategoryIcon(cat: FmCategory): ImageVector = when (cat) {
    FmCategory.IMAGES -> SolarBoldIcons.Image
    FmCategory.VIDEOS -> SolarBoldIcons.Video
    FmCategory.AUDIO -> SolarBoldIcons.Music
    FmCategory.ARCHIVES -> SolarBoldIcons.Archive
    FmCategory.APK -> SolarBoldIcons.ApkBox
    FmCategory.BACKUPS -> SolarBoldIcons.Backup
    FmCategory.JSON, FmCategory.XML -> SolarBoldIcons.CodeBrackets
    FmCategory.CODE -> SolarBoldIcons.CodeBrackets
    FmCategory.PDF -> SolarBoldIcons.Pdf
    FmCategory.OFFICE, FmCategory.DOCUMENTS, FmCategory.TEXT -> SolarBoldIcons.Document
    FmCategory.RECENT -> SolarBoldIcons.Clock
    FmCategory.DOWNLOADS -> SolarBoldIcons.Download
    else -> SolarBoldIcons.Document
}

@Composable
fun FileManagerDashboardView(
    state: FmUiState,
    onOpenVolume: (FmStorageVolume) -> Unit,
    onRemoveSafVolume: (String) -> Unit,
    onGrantAllFilesAccess: () -> Unit = {},
    onRequestMediaAccess: () -> Unit = {},
    onGrantSafFolder: () -> Unit,
    onImportFile: () -> Unit,
    onOpenCategory: (FmCategory) -> Unit,
    onOpenTab: (FmTab) -> Unit,
    onOpenTrash: () -> Unit,
    onOpenPath: (String, Boolean, String) -> Unit,
    onInspectFile: (FmItem) -> Unit,
    onLaunchCrossTool: (FmCrossToolAction, FmItem) -> Unit = { _, _ -> },
    onRefresh: () -> Unit
) {
    val theme = LocalMetaTheme.current
    val totalFiles = state.allIndexedItems.count { !it.isDirectory }
    val totalFolders = state.allIndexedItems.count { it.isDirectory }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = theme.screenHorizontalPadding, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Storage Access Permission Status Banner (honest, explicit user grant flow)
        val access = state.accessStatus
        if (access.level != StorageAccessLevel.ALL_FILES_ACCESS && access.level != StorageAccessLevel.LEGACY_STORAGE) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(theme.cardRadius))
                    .background(theme.accentContainer.copy(alpha = 0.72f))
                    .border(theme.cardBorderWidth, theme.accent.copy(alpha = 0.6f), RoundedCornerShape(theme.cardRadius))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SolarIcon(SolarBoldIcons.ShieldCheck, null, theme.accent, 20.dp)
                    Text(
                        text = "Storage Access: ${access.level.label}",
                        color = theme.textPrimary,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(14f),
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(access.explanation, color = theme.textSecondary, fontSize = theme.scaledSp(12f))
                Text(access.policyNote, color = theme.textTertiary, fontSize = theme.scaledSp(10.5f))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (access.needsAllFilesSettingsFlow) {
                        Button(
                            onClick = onGrantAllFilesAccess,
                            colors = theme.primaryButtonColors(),
                            modifier = Modifier.weight(1f).testTag("fm_grant_all_files_button")
                        ) {
                            Text("All Files Access", maxLines = 1, fontSize = theme.scaledSp(12f))
                        }
                    }
                    OutlinedButton(
                        onClick = onRequestMediaAccess,
                        modifier = Modifier.weight(1f).testTag("fm_grant_media_button")
                    ) {
                        Text("Media Access", maxLines = 1, fontSize = theme.scaledSp(12f))
                    }
                }
            }
        }

        // Storage Volumes (real StatFs metrics)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(theme.cardRadius))
                .background(theme.cardContainerColor())
                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Storage Volumes", color = theme.textPrimary, fontFamily = theme.fontHeading, fontSize = theme.scaledSp(15f), fontWeight = FontWeight.Bold)
                    Text(
                        "$totalFiles files • $totalFolders folders indexed" +
                            if (state.lastScanDurationMs > 0L) " (${state.lastScanDurationMs}ms)" else "",
                        color = theme.textSecondary, fontSize = theme.scaledSp(12f)
                    )
                }
                IconButton(onClick = onRefresh, modifier = Modifier.size(48.dp).testTag("fm_refresh_dashboard")) {
                    SolarIcon(SolarBoldIcons.Refresh, "Refresh storage", theme.accent, 20.dp)
                }
            }

            state.volumes.forEach { vol ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (vol.isSafTree && !vol.accessible) onGrantSafFolder()
                            else onOpenVolume(vol)
                        }
                        .padding(vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Icon(
                            imageVector = when {
                                vol.isRemovable -> Icons.Default.SdStorage
                                vol.isSafTree -> Icons.Default.FolderOpen
                                else -> Icons.Default.Storage
                            },
                            contentDescription = null,
                            tint = if (vol.accessible) theme.accent else theme.errorColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(vol.label, color = theme.textPrimary, fontSize = theme.scaledSp(13.5f), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = if (vol.totalBytes > 0L) {
                                    "${FileManagerFormatIntelligence.formatBytes(vol.usedBytes)} used of ${FileManagerFormatIntelligence.formatBytes(vol.totalBytes)} • ${FileManagerFormatIntelligence.formatBytes(vol.availableBytes)} free"
                                } else vol.note,
                                color = if (vol.accessible) theme.textSecondary else theme.errorColor,
                                fontSize = theme.scaledSp(11.5f),
                                maxLines = 2
                            )
                        }
                        if (vol.isSafTree) {
                            IconButton(onClick = { onRemoveSafVolume(vol.rootPath) }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Unlink folder", tint = theme.textTertiary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    if (vol.totalBytes > 0L) {
                        LinearProgressIndicator(
                            progress = { vol.usedFraction },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                            color = if (vol.usedFraction > 0.9f) theme.errorColor else theme.accent,
                            trackColor = theme.border
                        )
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onGrantSafFolder,
                    colors = theme.primaryButtonColors(),
                    modifier = Modifier.weight(1f).testTag("fm_grant_saf_button")
                ) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Grant Folder", maxLines = 1, fontSize = theme.scaledSp(12.5f))
                }
                OutlinedButton(
                    onClick = onImportFile,
                    modifier = Modifier.weight(1f).testTag("fm_import_file_button")
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import File", maxLines = 1, fontSize = theme.scaledSp(12.5f))
                }
            }
        }

        // Discovered Device Quick Folders
        if (state.quickLocations.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                state.quickLocations.forEach { loc ->
                    FilterChip(
                        selected = false,
                        onClick = { onOpenPath(loc.pathOrUri, loc.isSafUri, loc.name) },
                        label = { Text(loc.name, maxLines = 1) },
                        leadingIcon = { SolarIcon(SolarBoldIcons.FolderBold, null, theme.accent, 16.dp) }
                    )
                }
            }
        }

        // Quick Actions strip
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(selected = false, onClick = { onOpenCategory(FmCategory.RECENT) }, label = { Text("Recent") }, leadingIcon = { SolarIcon(SolarBoldIcons.Clock, null, theme.textPrimary, 16.dp) })
            FilterChip(selected = false, onClick = { onOpenTab(FmTab.SEARCH) }, label = { Text("Deep Search") }, leadingIcon = { SolarIcon(SolarBoldIcons.Search, null, theme.textPrimary, 16.dp) })
            FilterChip(selected = false, onClick = { onOpenTab(FmTab.ANALYZER) }, label = { Text("Cleanup") }, leadingIcon = { SolarIcon(SolarBoldIcons.Storage, null, theme.textPrimary, 16.dp) })
            FilterChip(selected = false, onClick = { onOpenTab(FmTab.ARCHIVES) }, label = { Text("Archives") }, leadingIcon = { SolarIcon(SolarBoldIcons.Archive, null, theme.textPrimary, 16.dp) })
            FilterChip(selected = false, onClick = onOpenTrash, label = { Text("Trash (${state.trashManifest.size})") }, leadingIcon = { SolarIcon(SolarBoldIcons.Trash, null, theme.textPrimary, 16.dp) })
        }

        // Categories (real counts from indexed workspace + granted SAF trees)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(theme.cardRadius))
                .background(theme.cardContainerColor())
                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Categories", color = theme.textPrimary, fontFamily = theme.fontHeading, fontSize = theme.scaledSp(15f), fontWeight = FontWeight.Bold)
            Text("Counts reflect accessible workspace & granted SAF folders. Media categories also query Android MediaStore when permitted.", color = theme.textTertiary, fontSize = theme.scaledSp(11f))

            val pairs = state.categoryBreakdown.chunked(2)
            pairs.forEach { rowItems ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    rowItems.forEach { entry ->
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(theme.cardHover.copy(alpha = 0.55f))
                                .clickable { onOpenCategory(entry.category) }
                                .padding(horizontal = 10.dp, vertical = 10.dp)
                                .testTag("fm_cat_${entry.category.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(fmCategoryIcon(entry.category), contentDescription = null, tint = theme.accent, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.category.shortLabel, color = theme.textPrimary, fontSize = theme.scaledSp(12.5f), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${entry.fileCount} • ${FileManagerFormatIntelligence.formatBytes(entry.totalBytes)}",
                                    color = theme.textSecondary, fontSize = theme.scaledSp(10.5f), maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        // Pinned & Favorites
        if (state.prefs.pinnedPaths.isNotEmpty() || state.prefs.favoritePaths.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(theme.cardRadius))
                    .background(theme.cardContainerColor())
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Pinned & Favorites", color = theme.textPrimary, fontFamily = theme.fontHeading, fontSize = theme.scaledSp(15f), fontWeight = FontWeight.Bold)
                (state.prefs.pinnedPaths + state.prefs.favoritePaths).distinct().take(12).forEach { path ->
                    val name = path.substringAfterLast('/').substringAfterLast(':').ifBlank { path }
                    val isPinned = path in state.prefs.pinnedPaths
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val isSaf = path.startsWith("content://")
                                if (isSaf || File(path).isDirectory) onOpenPath(path, isSaf, name)
                                else {
                                    val file = File(path)
                                    if (file.exists()) onInspectFile(FileManagerStorageEngine.toFmItem(file))
                                }
                            }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(if (isPinned) Icons.Default.PushPin else Icons.Default.Star, null, tint = theme.accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(name, color = theme.textPrimary, fontSize = theme.scaledSp(13f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(path, color = theme.textTertiary, fontSize = theme.scaledSp(10.5f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // Recent Files
        val recentItems = remember(state.allIndexedItems, state.prefs.recentFilePaths) {
            val fromIndexed = state.allIndexedItems.filter { !it.isDirectory }.sortedByDescending { it.lastModifiedMs }.take(6)
            fromIndexed
        }
        if (recentItems.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(theme.cardRadius))
                    .background(theme.cardContainerColor())
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("Recent Activity", color = theme.textPrimary, fontFamily = theme.fontHeading, fontSize = theme.scaledSp(15f), fontWeight = FontWeight.Bold)
                recentItems.forEachIndexed { idx, item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onInspectFile(item) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(fmCategoryIcon(item.category), null, tint = theme.accent, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(item.name, color = theme.textPrimary, fontSize = theme.scaledSp(13f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${FileManagerFormatIntelligence.formatBytes(item.sizeBytes)} • ${FileManagerFormatIntelligence.formatTimestamp(item.lastModifiedMs)}", color = theme.textSecondary, fontSize = theme.scaledSp(11f))
                        }
                    }
                    if (idx < recentItems.lastIndex) HorizontalDivider(color = theme.border.copy(alpha = 0.5f))
                }
            }
        }

        // Ecosystem Summary (links directly to 5,040 Capabilities hub inside More)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(theme.cardRadius))
                .background(theme.cardContainerColor())
                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                .clickable { onOpenTab(FmTab.SETTINGS) }
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.CheckCircle, null, tint = theme.accent, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("${FileManagerCapabilityCatalog.totalCapabilityCount} Capabilities Catalog", color = theme.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = theme.scaledSp(13.5f))
                Text("20 domains • Safe ops, automation, rules, privacy & customization", color = theme.textSecondary, fontSize = theme.scaledSp(11.5f))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileManagerBrowserView(
    state: FmUiState,
    onNavigateBreadcrumb: (String, Boolean, String) -> Unit,
    onOpenItem: (FmItem) -> Unit,
    onInspectItem: (FmItem) -> Unit,
    onLaunchCrossTool: (FmCrossToolAction, FmItem) -> Unit = { _, _ -> },
    onSystemOpenWith: (FmItem) -> Unit = {},
    onInspectArchive: (FmItem) -> Unit = {},
    onExtractArchive: (FmItem) -> Unit = {},
    onVerifyArchive: (FmItem) -> Unit = {},
    onCalculateFolderSize: (FmItem) -> Unit = {},
    onCreateShortcut: (FmItem) -> Unit = {},
    onRestoreTrash: (List<FmItem>) -> Unit = {},
    onToggleSelect: (FmItem) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onInvertSelection: () -> Unit,
    onCreateFolder: (String) -> Unit,
    onCreateFile: (String, String) -> Unit,
    onRename: (FmItem, String) -> Unit,
    onDuplicate: (List<FmItem>) -> Unit,
    onStageClipboard: (List<FmItem>, FmClipboardOp) -> Unit,
    onPaste: () -> Unit,
    onClearClipboard: () -> Unit,
    onDelete: (List<FmItem>, Boolean) -> Unit,
    onZip: (List<FmItem>, String) -> Unit,
    onShare: (List<FmItem>) -> Unit,
    onBatchRename: (List<FmItem>, FmBatchRenameRule) -> Unit,
    onUndo: () -> Unit,
    onTogglePin: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onSaveFolderMeta: (FmFolderMeta) -> Unit,
    onUpdateViewMode: (FmViewMode) -> Unit,
    onUpdateSort: (FmSortField, FmSortDirection) -> Unit,
    onRefresh: () -> Unit,
    onImportFile: () -> Unit
) {
    val theme = LocalMetaTheme.current
    var showCreateFolder by remember { mutableStateOf(false) }
    var showCreateFile by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showViewMenu by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<FmItem?>(null) }
    var deleteConfirmItems by remember { mutableStateOf<List<FmItem>?>(null) }
    var openWithTarget by remember { mutableStateOf<FmItem?>(null) }
    var zipTargetItems by remember { mutableStateOf<List<FmItem>?>(null) }
    var showZipDialog by remember { mutableStateOf(false) }
    var showBatchRename by remember { mutableStateOf(false) }
    var folderNoteTarget by remember { mutableStateOf<FmItem?>(null) }
    val inTrashFolder = state.currentPathOrUri.endsWith("/.trash") || state.currentPathOrUri.contains("/.trash/")

    val selectedItems = remember(state.selectedIds, state.currentItems) {
        state.currentItems.filter { it.id in state.selectedIds }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Breadcrumb row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (state.activeCategoryFilter != null) {
                FilterChip(
                    selected = true,
                    onClick = onRefresh,
                    label = { Text(state.activeCategoryFilter.label) }
                )
            } else {
                state.breadcrumbs.forEachIndexed { idx, crumb ->
                    FilterChip(
                        selected = idx == state.breadcrumbs.lastIndex,
                        onClick = { onNavigateBreadcrumb(crumb.pathOrUri, crumb.isSafUri, crumb.label) },
                        label = { Text(crumb.label, maxLines = 1) }
                    )
                }
            }
        }

        // Toolbar (Create, View, Sort, Undo, Refresh)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (state.breadcrumbs.size > 1 && state.activeCategoryFilter == null) {
                    val parent = state.breadcrumbs[state.breadcrumbs.size - 2]
                    IconButton(onClick = { onNavigateBreadcrumb(parent.pathOrUri, parent.isSafUri, parent.label) }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Parent folder", tint = theme.textPrimary)
                    }
                }
                IconButton(onClick = { showCreateFolder = true }, modifier = Modifier.size(48.dp).testTag("fm_new_folder_button")) {
                    Icon(Icons.Default.CreateNewFolder, "New folder", tint = theme.accent)
                }
                IconButton(onClick = { showCreateFile = true }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.NoteAdd, "New text file", tint = theme.textPrimary)
                }
                IconButton(onClick = onImportFile, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.UploadFile, "Import file", tint = theme.textPrimary)
                }
                if (state.undoStack.isNotEmpty()) {
                    IconButton(onClick = onUndo, modifier = Modifier.size(48.dp).testTag("fm_undo_button")) {
                        Icon(Icons.AutoMirrored.Filled.Undo, "Undo", tint = theme.accent)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box {
                    IconButton(onClick = { showSortMenu = true }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.SwapVert, "Sort", tint = theme.textPrimary)
                    }
                    DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }, containerColor = theme.surface) {
                        FmSortField.entries.forEach { field ->
                            DropdownMenuItem(
                                text = { Text(field.label, color = if (state.prefs.sortField == field) theme.accent else theme.textPrimary) },
                                onClick = {
                                    val nextDir = if (state.prefs.sortField == field && state.prefs.sortDirection == FmSortDirection.ASC) {
                                        FmSortDirection.DESC
                                    } else FmSortDirection.ASC
                                    onUpdateSort(field, nextDir)
                                    showSortMenu = false
                                }
                            )
                        }
                    }
                }
                Box {
                    IconButton(onClick = { showViewMenu = true }, modifier = Modifier.size(48.dp)) {
                        Icon(if (state.prefs.viewMode == FmViewMode.GRID || state.prefs.viewMode == FmViewMode.THUMBNAIL) Icons.Default.GridView else Icons.Default.ViewList, "View mode", tint = theme.textPrimary)
                    }
                    DropdownMenu(expanded = showViewMenu, onDismissRequest = { showViewMenu = false }, containerColor = theme.surface) {
                        FmViewMode.entries.forEach { mode ->
                            DropdownMenuItem(
                                text = { Text(mode.label, color = if (state.prefs.viewMode == mode) theme.accent else theme.textPrimary) },
                                onClick = { onUpdateViewMode(mode); showViewMenu = false }
                            )
                        }
                    }
                }
                IconButton(onClick = onSelectAll, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.SelectAll, "Select all", tint = theme.textPrimary)
                }
            }
        }

        // Clipboard Paste Banner
        if (state.clipboardItems.isNotEmpty() && state.clipboardOp != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(theme.accentContainer)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "${state.clipboardItems.size} ready to ${if (state.clipboardOp == FmClipboardOp.COPY) "copy" else "move"}",
                    color = theme.textPrimary, fontSize = theme.scaledSp(12.5f), fontWeight = FontWeight.SemiBold
                )
                Row {
                    TextButton(onClick = onClearClipboard) { Text("Cancel", color = theme.textSecondary) }
                    Button(onClick = onPaste, colors = theme.primaryButtonColors()) { Text("Paste Here") }
                }
            }
        }

        // Multi-Select Action Bar
        if (selectedItems.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .background(theme.surface)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text("${selectedItems.size} sel.", color = theme.accent, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(12.5f), modifier = Modifier.padding(horizontal = 8.dp))
                if (inTrashFolder) {
                    TextButton(onClick = { onRestoreTrash(selectedItems) }) {
                        SolarIcon(SolarBoldIcons.Restore, null, theme.accent, 16.dp)
                        Spacer(Modifier.width(4.dp))
                        Text("Restore", color = theme.accent)
                    }
                } else {
                    IconButton(onClick = { onStageClipboard(selectedItems, FmClipboardOp.COPY) }, modifier = Modifier.size(48.dp)) { Icon(Icons.Default.ContentCopy, "Copy", tint = theme.textPrimary) }
                    IconButton(onClick = { onStageClipboard(selectedItems, FmClipboardOp.MOVE) }, modifier = Modifier.size(48.dp)) { Icon(Icons.Default.DriveFileMove, "Move", tint = theme.textPrimary) }
                    if (selectedItems.size == 1) {
                        IconButton(onClick = { renameTarget = selectedItems.first() }, modifier = Modifier.size(48.dp)) { Icon(Icons.Default.DriveFileRenameOutline, "Rename", tint = theme.textPrimary) }
                    } else {
                        TextButton(onClick = { showBatchRename = true }) { Text("Batch Rename", color = theme.accent) }
                    }
                    IconButton(onClick = { showZipDialog = true }, modifier = Modifier.size(48.dp)) { Icon(Icons.Default.FolderZip, "Compress ZIP", tint = theme.textPrimary) }
                    IconButton(onClick = { onShare(selectedItems) }, modifier = Modifier.size(48.dp)) { Icon(Icons.Default.Share, "Share", tint = theme.textPrimary) }
                    IconButton(onClick = { onDuplicate(selectedItems) }, modifier = Modifier.size(48.dp)) { Icon(Icons.Default.NoteAdd, "Duplicate", tint = theme.textPrimary) }
                }
                IconButton(onClick = { deleteConfirmItems = selectedItems }, modifier = Modifier.size(48.dp)) { Icon(Icons.Default.Delete, "Delete", tint = theme.errorColor) }
                TextButton(onClick = onInvertSelection) { Text("Invert", color = theme.textSecondary) }
                IconButton(onClick = onClearSelection, modifier = Modifier.size(48.dp)) { Icon(Icons.Default.Close, "Clear selection", tint = theme.textSecondary) }
            }
        }

        // File List / Grid
        if (state.isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = theme.accent) }
        } else if (state.currentItems.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.FolderOpen, null, tint = theme.textTertiary, modifier = Modifier.size(40.dp))
                    Text("This folder is empty", color = theme.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = theme.scaledSp(15f))
                    Text("Create a folder, import files, or grant access to a device directory via SAF.", color = theme.textSecondary, fontSize = theme.scaledSp(12.5f))
                }
            }
        } else if (state.prefs.viewMode == FmViewMode.GRID || state.prefs.viewMode == FmViewMode.THUMBNAIL) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(state.prefs.gridColumns.coerceIn(2, 5)),
                modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(state.currentItems, key = { it.id }) { item ->
                    val selected = item.id in state.selectedIds
                    var gridMenuOpen by remember { mutableStateOf(false) }
                    val cachedSize = state.folderSizeCache[item.pathOrUri]
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) theme.accentContainer else theme.cardContainerColor())
                            .border(1.dp, if (selected) theme.accent else theme.border, RoundedCornerShape(12.dp))
                            .combinedClickable(
                                onClick = {
                                    if (state.selectedIds.isNotEmpty()) onToggleSelect(item)
                                    else if (item.isDirectory) onOpenItem(item) else onInspectItem(item)
                                },
                                onLongClick = { onToggleSelect(item) }
                            )
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 10.dp, start = 8.dp, end = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            SolarIcon(
                                icon = if (item.isDirectory) SolarBoldIcons.FolderBold else fmCategoryIcon(item.category),
                                contentDescription = null,
                                tint = if (item.isDirectory) theme.accent else theme.textPrimary,
                                size = 30.dp
                            )
                            val displayName = if (!state.prefs.showFileExtensions && !item.isDirectory && item.extension.isNotEmpty()) {
                                item.name.substringBeforeLast('.')
                            } else item.name
                            Text(displayName, color = theme.textPrimary, fontSize = theme.scaledSp(11.5f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(
                                if (item.isDirectory) {
                                    cachedSize?.let { "${it.first} • ${FileManagerFormatIntelligence.formatBytes(it.second)}" }
                                        ?: item.childCount?.let { "$it items" }
                                        ?: "Folder"
                                } else FileManagerFormatIntelligence.formatBytes(item.sizeBytes),
                                color = theme.textTertiary, fontSize = theme.scaledSp(10f), maxLines = 1
                            )
                        }
                        Box(modifier = Modifier.align(Alignment.TopEnd)) {
                            IconButton(onClick = { gridMenuOpen = true }, modifier = Modifier.size(48.dp)) {
                                SolarIcon(SolarBoldIcons.MoreDots, "Item actions", theme.textTertiary, 18.dp)
                            }
                            FileContextMenuDropdown(
                                expanded = gridMenuOpen,
                                item = item,
                                isPinned = item.pathOrUri in state.prefs.pinnedPaths,
                                isFavorite = item.pathOrUri in state.prefs.favoritePaths,
                                isInTrash = inTrashFolder,
                                onDismiss = { gridMenuOpen = false },
                                onOpen = { onOpenItem(item) },
                                onInspect = { onInspectItem(item) },
                                onOpenWithDialog = { openWithTarget = item },
                                onLaunchCrossTool = onLaunchCrossTool,
                                onSystemOpenWith = { onSystemOpenWith(item) },
                                onRename = { renameTarget = item },
                                onCopy = { onStageClipboard(listOf(item), FmClipboardOp.COPY) },
                                onMove = { onStageClipboard(listOf(item), FmClipboardOp.MOVE) },
                                onDuplicate = { onDuplicate(listOf(item)) },
                                onCompressZip = { zipTargetItems = listOf(item); showZipDialog = true },
                                onInspectArchive = { onInspectArchive(item) },
                                onExtractArchive = { onExtractArchive(item) },
                                onVerifyArchive = { onVerifyArchive(item) },
                                onCalculateFolderSize = { onCalculateFolderSize(item) },
                                onCreateShortcut = { onCreateShortcut(item) },
                                onTogglePin = { onTogglePin(item.pathOrUri) },
                                onToggleFavorite = { onToggleFavorite(item.pathOrUri) },
                                onEditNote = { folderNoteTarget = item },
                                onShare = { onShare(listOf(item)) },
                                onRestore = { onRestoreTrash(listOf(item)) },
                                onDelete = { deleteConfirmItems = listOf(item) }
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
                items(state.currentItems, key = { it.id }) { item ->
                    val selected = item.id in state.selectedIds
                    var menuOpen by remember { mutableStateOf(false) }
                    val meta = state.folderMetaMap[item.pathOrUri]
                    val displayName = if (!state.prefs.showFileExtensions && !item.isDirectory && item.extension.isNotEmpty()) {
                        item.name.substringBeforeLast('.')
                    } else item.name
                    val isCompact = state.prefs.viewMode == FmViewMode.COMPACT || state.prefs.compactDensity

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) theme.accentContainer else Color.Transparent)
                            .combinedClickable(
                                onClick = {
                                    if (state.selectedIds.isNotEmpty()) onToggleSelect(item)
                                    else if (item.isDirectory) onOpenItem(item) else onInspectItem(item)
                                },
                                onLongClick = { onToggleSelect(item) }
                            )
                            .padding(vertical = if (isCompact) 6.dp else 10.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (state.selectedIds.isNotEmpty()) {
                            Checkbox(checked = selected, onCheckedChange = { onToggleSelect(item) })
                        } else {
                            Icon(
                                imageVector = if (item.isDirectory) Icons.Default.Folder else fmCategoryIcon(item.category),
                                contentDescription = null,
                                tint = if (item.isDirectory) theme.accent else theme.textPrimary,
                                modifier = Modifier.size(if (isCompact) 22.dp else 26.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(displayName, color = theme.textPrimary, fontSize = theme.scaledSp(if (isCompact) 13f else 14f), fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                if (item.isBackupFormat) {
                                    Text("BAK", color = theme.accent, fontSize = theme.scaledSp(9.5f), fontWeight = FontWeight.Bold)
                                }
                                if (item.isSuspicious) {
                                    Icon(Icons.Default.Warning, "Warning", tint = theme.errorColor, modifier = Modifier.size(14.dp))
                                }
                            }
                            if (state.prefs.viewMode == FmViewMode.DETAILED || !isCompact) {
                                val sub = buildString {
                                    if (item.isDirectory) append("${item.childCount ?: "—"} items")
                                    else append(FileManagerFormatIntelligence.formatBytes(item.sizeBytes))
                                    append(" • ")
                                    append(FileManagerFormatIntelligence.formatTimestamp(item.lastModifiedMs))
                                    if (state.prefs.viewMode == FmViewMode.DETAILED && item.extension.isNotEmpty()) {
                                        append(" • .${item.extension.uppercase()}")
                                    }
                                    if (!meta?.versionLabel.isNullOrBlank()) append(" • ${meta?.versionLabel}")
                                }
                                Text(sub, color = theme.textSecondary, fontSize = theme.scaledSp(11f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (!meta?.note.isNullOrBlank()) {
                                    Text(meta!!.note, color = theme.accent, fontSize = theme.scaledSp(10.5f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                        Box {
                            IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(48.dp)) {
                                SolarIcon(SolarBoldIcons.MoreDots, "Item actions", theme.textTertiary, 20.dp)
                            }
                            FileContextMenuDropdown(
                                expanded = menuOpen,
                                item = item,
                                isPinned = item.pathOrUri in state.prefs.pinnedPaths,
                                isFavorite = item.pathOrUri in state.prefs.favoritePaths,
                                isInTrash = inTrashFolder,
                                onDismiss = { menuOpen = false },
                                onOpen = { onOpenItem(item) },
                                onInspect = { onInspectItem(item) },
                                onOpenWithDialog = { openWithTarget = item },
                                onLaunchCrossTool = onLaunchCrossTool,
                                onSystemOpenWith = { onSystemOpenWith(item) },
                                onRename = { renameTarget = item },
                                onCopy = { onStageClipboard(listOf(item), FmClipboardOp.COPY) },
                                onMove = { onStageClipboard(listOf(item), FmClipboardOp.MOVE) },
                                onDuplicate = { onDuplicate(listOf(item)) },
                                onCompressZip = { zipTargetItems = listOf(item); showZipDialog = true },
                                onInspectArchive = { onInspectArchive(item) },
                                onExtractArchive = { onExtractArchive(item) },
                                onVerifyArchive = { onVerifyArchive(item) },
                                onCalculateFolderSize = { onCalculateFolderSize(item) },
                                onCreateShortcut = { onCreateShortcut(item) },
                                onTogglePin = { onTogglePin(item.pathOrUri) },
                                onToggleFavorite = { onToggleFavorite(item.pathOrUri) },
                                onEditNote = { folderNoteTarget = item },
                                onShare = { onShare(listOf(item)) },
                                onRestore = { onRestoreTrash(listOf(item)) },
                                onDelete = { deleteConfirmItems = listOf(item) }
                            )
                        }
                    }
                    HorizontalDivider(color = theme.border.copy(alpha = 0.35f))
                }
            }
        }
    }

    // Dialogs
    if (showCreateFolder) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateFolder = false },
            containerColor = theme.surface,
            title = { Text("New Folder", color = theme.textPrimary) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Folder name (use / for nested)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = { onCreateFolder(name); showCreateFolder = false }, enabled = name.isNotBlank()) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateFolder = false }) { Text("Cancel") } }
        )
    }

    if (showCreateFile) {
        var name by remember { mutableStateOf("note.txt") }
        var body by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateFile = false },
            containerColor = theme.surface,
            title = { Text("Create Text File", color = theme.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("File name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Initial content (optional)") }, minLines = 3, maxLines = 6, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = { onCreateFile(name, body); showCreateFile = false }, enabled = name.isNotBlank()) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateFile = false }) { Text("Cancel") } }
        )
    }

    renameTarget?.let { target ->
        var newName by remember { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = theme.surface,
            title = { Text("Rename Item", color = theme.textPrimary) },
            text = { OutlinedTextField(value = newName, onValueChange = { newName = it }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
            confirmButton = { Button(onClick = { onRename(target, newName); renameTarget = null }, enabled = newName.isNotBlank()) { Text("Rename") } },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }

    deleteConfirmItems?.let { items ->
        FmDeleteConfirmationDialog(
            items = items,
            onDismiss = { deleteConfirmItems = null },
            onConfirm = { permanent ->
                onDelete(items, permanent)
                deleteConfirmItems = null
            }
        )
    }

    openWithTarget?.let { target ->
        OpenWithChooserDialog(
            item = target,
            onDismiss = { openWithTarget = null },
            onSelectMetaTool = { action ->
                openWithTarget = null
                onLaunchCrossTool(action, target)
            },
            onSelectSystemApp = {
                openWithTarget = null
                onSystemOpenWith(target)
            }
        )
    }

    if (showZipDialog) {
        var zipName by remember { mutableStateOf("archive_${System.currentTimeMillis() / 1000}.zip") }
        val targets = zipTargetItems ?: selectedItems
        AlertDialog(
            onDismissRequest = { showZipDialog = false; zipTargetItems = null },
            containerColor = theme.surface,
            title = { Text("Create ZIP Archive", color = theme.textPrimary) },
            text = { OutlinedTextField(value = zipName, onValueChange = { zipName = it }, label = { Text("Archive name") }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
            confirmButton = { Button(onClick = { onZip(targets, zipName); showZipDialog = false; zipTargetItems = null }) { Text("Compress") } },
            dismissButton = { TextButton(onClick = { showZipDialog = false; zipTargetItems = null }) { Text("Cancel") } }
        )
    }

    if (showBatchRename) {
        var prefix by remember { mutableStateOf("") }
        var suffix by remember { mutableStateOf("") }
        var addNum by remember { mutableStateOf(true) }
        var addDate by remember { mutableStateOf(false) }
        val rule = FmBatchRenameRule(prefix = prefix, suffix = suffix, addNumbering = addNum, appendDate = addDate)
        val preview = FileManagerStorageEngine.previewBatchRename(selectedItems, rule).take(5)
        AlertDialog(
            onDismissRequest = { showBatchRename = false },
            containerColor = theme.surface,
            title = { Text("Batch Rename (${selectedItems.size} items)", color = theme.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = prefix, onValueChange = { prefix = it }, label = { Text("Prefix") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = suffix, onValueChange = { suffix = it }, label = { Text("Suffix") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = addNum, onCheckedChange = { addNum = it })
                        Text("Add numbering", color = theme.textPrimary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = addDate, onCheckedChange = { addDate = it })
                        Text("Append date", color = theme.textPrimary)
                    }
                    Text("Preview:", color = theme.accent, fontWeight = FontWeight.SemiBold, fontSize = theme.scaledSp(12f))
                    preview.forEach { (item, nextName) ->
                        Text("${item.name} → $nextName", color = theme.textSecondary, fontSize = theme.scaledSp(11f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            },
            confirmButton = { Button(onClick = { onBatchRename(selectedItems, rule); showBatchRename = false }) { Text("Apply Rename") } },
            dismissButton = { TextButton(onClick = { showBatchRename = false }) { Text("Cancel") } }
        )
    }

    folderNoteTarget?.let { item ->
        val existing = state.folderMetaMap[item.pathOrUri] ?: FmFolderMeta(item.pathOrUri)
        var note by remember { mutableStateOf(existing.note) }
        var version by remember { mutableStateOf(existing.versionLabel) }
        AlertDialog(
            onDismissRequest = { folderNoteTarget = null },
            containerColor = theme.surface,
            title = { Text("Metadata Note: ${item.name}", color = theme.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = version, onValueChange = { version = it }, label = { Text("Version label (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Note / description") }, minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = { onSaveFolderMeta(existing.copy(note = note, versionLabel = version)); folderNoteTarget = null }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { folderNoteTarget = null }) { Text("Cancel") } }
        )
    }
}
