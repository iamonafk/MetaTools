package com.example.ui.screens.filemanager

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.filemanager.ExternalFileKind
import com.example.data.filemanager.ExternalFileRequest
import com.example.data.filemanager.FileManagerFormatIntelligence
import com.example.data.filemanager.MetaToolsFileRouter
import com.example.model.FmCategory
import com.example.model.FmCrossToolAction
import com.example.model.FmItem
import com.example.ui.components.telegram.TelegramCompactPopupMenu
import com.example.ui.components.telegram.TelegramPopupDivider
import com.example.ui.components.telegram.TelegramPopupMenuItem
import com.example.ui.icons.SolarBoldIcons
import com.example.ui.icons.SolarIcon
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.FmClipboardOp

/**
 * Compact, Telegram-inspired context-aware three-dot popup menu rendered identically across
 * List, Grid, Compact, Detailed, Thumbnail, Search, and Recent rows.
 * Limits initial visible height to ~6–7 compact rows while scrolling smoothly for remaining actions.
 */
@Composable
fun FileContextMenuDropdown(
    expanded: Boolean,
    item: FmItem,
    isPinned: Boolean,
    isFavorite: Boolean,
    isInTrash: Boolean,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onInspect: () -> Unit,
    onOpenWithDialog: () -> Unit,
    onLaunchCrossTool: (FmCrossToolAction, FmItem) -> Unit,
    onSystemOpenWith: () -> Unit,
    onRename: () -> Unit,
    onCopy: () -> Unit,
    onMove: () -> Unit,
    onDuplicate: () -> Unit,
    onCompressZip: () -> Unit,
    onInspectArchive: () -> Unit,
    onExtractArchive: () -> Unit,
    onVerifyArchive: () -> Unit,
    onCalculateFolderSize: () -> Unit,
    onCreateShortcut: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleFavorite: () -> Unit,
    onEditNote: () -> Unit,
    onShare: () -> Unit,
    onRestore: () -> Unit,
    onDelete: () -> Unit,
    showMutationActions: Boolean = true
) {
    val clipboard = LocalClipboardManager.current
    val isBackupOrMapping = remember(item) { FileManagerFormatIntelligence.isBackupOrMappingFile(item) }

    TelegramCompactPopupMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        width = 244.dp,
        maxHeight = 324.dp
    ) {
        if (isInTrash) {
            TelegramPopupMenuItem(
                text = "Restore to Original Path",
                icon = SolarBoldIcons.Restore,
                highlightAccent = true,
                onClick = { onDismiss(); onRestore() }
            )
            TelegramPopupMenuItem(
                text = "Inspect & Details",
                icon = SolarBoldIcons.InfoCircle,
                onClick = { onDismiss(); onInspect() }
            )
            TelegramPopupDivider()
            TelegramPopupMenuItem(
                text = "Delete Permanently",
                icon = SolarBoldIcons.Trash,
                isDestructive = true,
                onClick = { onDismiss(); onDelete() }
            )
            return@TelegramCompactPopupMenu
        }

        if (item.isDirectory) {
            TelegramPopupMenuItem(
                text = "Open Folder",
                icon = SolarBoldIcons.FolderOpen,
                highlightAccent = true,
                onClick = { onDismiss(); onOpen() }
            )
            if (showMutationActions) {
                TelegramPopupMenuItem(
                    text = "Rename",
                    icon = SolarBoldIcons.Edit,
                    onClick = { onDismiss(); onRename() }
                )
                TelegramPopupMenuItem(
                    text = "Copy",
                    icon = SolarBoldIcons.Copy,
                    onClick = { onDismiss(); onCopy() }
                )
                TelegramPopupMenuItem(
                    text = "Move / Cut",
                    icon = SolarBoldIcons.MoveFolder,
                    onClick = { onDismiss(); onMove() }
                )
                if (!item.isSafUri) {
                    TelegramPopupMenuItem(
                        text = "Calculate Folder Size",
                        icon = SolarBoldIcons.ChartBar,
                        onClick = { onDismiss(); onCalculateFolderSize() }
                    )
                }
                TelegramPopupMenuItem(
                    text = "Compress to ZIP",
                    icon = SolarBoldIcons.Archive,
                    onClick = { onDismiss(); onCompressZip() }
                )
                TelegramPopupMenuItem(
                    text = "Create Home Shortcut",
                    icon = SolarBoldIcons.OpenExternal,
                    onClick = { onDismiss(); onCreateShortcut() }
                )
                TelegramPopupDivider()
                TelegramPopupMenuItem(
                    text = if (isPinned) "Unpin from Dashboard" else "Pin to Dashboard",
                    icon = SolarBoldIcons.Pin,
                    onClick = { onDismiss(); onTogglePin() }
                )
                TelegramPopupMenuItem(
                    text = if (isFavorite) "Remove Favorite" else "Add Favorite",
                    icon = SolarBoldIcons.Star,
                    onClick = { onDismiss(); onToggleFavorite() }
                )
                TelegramPopupMenuItem(
                    text = "Notes / Version Label",
                    icon = SolarBoldIcons.Bookmark,
                    onClick = { onDismiss(); onEditNote() }
                )
                TelegramPopupDivider()
                TelegramPopupMenuItem(
                    text = "Delete",
                    icon = SolarBoldIcons.Trash,
                    isDestructive = true,
                    onClick = { onDismiss(); onDelete() }
                )
            }
            return@TelegramCompactPopupMenu
        }

        // Priority 1: File-type-specific MetaTools actions at the top
        when {
            item.category == FmCategory.JSON -> {
                TelegramPopupMenuItem(
                    text = "Open in JSON Viewer Pro",
                    icon = SolarBoldIcons.CodeBrackets,
                    highlightAccent = true,
                    onClick = { onDismiss(); onLaunchCrossTool(FmCrossToolAction.JSON_VIEWER, item) }
                )
                if (isBackupOrMapping) {
                    TelegramPopupMenuItem(
                        text = "Analyze Flags",
                        icon = SolarBoldIcons.ChartBar,
                        onClick = { onDismiss(); onLaunchCrossTool(FmCrossToolAction.FLAG_ANALYSIS, item) }
                    )
                    TelegramPopupMenuItem(
                        text = "Open in Backup Merge",
                        icon = SolarBoldIcons.Backup,
                        onClick = { onDismiss(); onLaunchCrossTool(FmCrossToolAction.BACKUP_MERGE, item) }
                    )
                }
                TelegramPopupMenuItem(
                    text = "Format / Beautify JSON",
                    icon = SolarBoldIcons.Sparkle,
                    onClick = { onDismiss(); onLaunchCrossTool(FmCrossToolAction.JSON_FORMATTER, item) }
                )
                TelegramPopupMenuItem(
                    text = "Validate JSON",
                    icon = SolarBoldIcons.ShieldCheck,
                    onClick = { onDismiss(); onLaunchCrossTool(FmCrossToolAction.JSON_VALIDATOR, item) }
                )
                TelegramPopupMenuItem(
                    text = "Compare JSON",
                    icon = SolarBoldIcons.Layers,
                    onClick = { onDismiss(); onLaunchCrossTool(FmCrossToolAction.JSON_COMPARE, item) }
                )
                TelegramPopupDivider()
            }
            item.category == FmCategory.PDF -> {
                TelegramPopupMenuItem(
                    text = "Open in PDF Reader Pro",
                    icon = SolarBoldIcons.Pdf,
                    highlightAccent = true,
                    onClick = { onDismiss(); onLaunchCrossTool(FmCrossToolAction.PDF_READER, item) }
                )
                TelegramPopupMenuItem(
                    text = "Edit / Annotate PDF",
                    icon = SolarBoldIcons.Edit,
                    onClick = { onDismiss(); onLaunchCrossTool(FmCrossToolAction.PDF_EDITOR, item) }
                )
                TelegramPopupMenuItem(
                    text = "Compress PDF",
                    icon = SolarBoldIcons.Layers,
                    onClick = { onDismiss(); onLaunchCrossTool(FmCrossToolAction.PDF_COMPRESS, item) }
                )
                TelegramPopupMenuItem(
                    text = "Extract Text",
                    icon = SolarBoldIcons.Document,
                    onClick = { onDismiss(); onLaunchCrossTool(FmCrossToolAction.PDF_EXTRACT_TEXT, item) }
                )
                TelegramPopupDivider()
            }
            item.category == FmCategory.XML -> {
                TelegramPopupMenuItem(
                    text = "Open in XML Viewer",
                    icon = SolarBoldIcons.CodeBrackets,
                    highlightAccent = true,
                    onClick = { onDismiss(); onLaunchCrossTool(FmCrossToolAction.XML_VIEWER, item) }
                )
                TelegramPopupMenuItem(
                    text = "Convert XML to JSON",
                    icon = SolarBoldIcons.Sparkle,
                    onClick = { onDismiss(); onLaunchCrossTool(FmCrossToolAction.XML_TO_JSON, item) }
                )
                TelegramPopupDivider()
            }
            item.category == FmCategory.BACKUPS || isBackupOrMapping -> {
                if (item.extension == "json") {
                    TelegramPopupMenuItem(
                        text = "Open in JSON Viewer Pro",
                        icon = SolarBoldIcons.CodeBrackets,
                        highlightAccent = true,
                        onClick = { onDismiss(); onLaunchCrossTool(FmCrossToolAction.JSON_VIEWER, item) }
                    )
                }
                TelegramPopupMenuItem(
                    text = "iBackup Converter",
                    icon = SolarBoldIcons.Backup,
                    highlightAccent = item.extension != "json",
                    onClick = { onDismiss(); onLaunchCrossTool(FmCrossToolAction.IBACKUP_CONVERTER, item) }
                )
                TelegramPopupMenuItem(
                    text = "Flag Analysis",
                    icon = SolarBoldIcons.ChartBar,
                    onClick = { onDismiss(); onLaunchCrossTool(FmCrossToolAction.FLAG_ANALYSIS, item) }
                )
                TelegramPopupMenuItem(
                    text = "Mapping Comparator",
                    icon = SolarBoldIcons.Layers,
                    onClick = { onDismiss(); onLaunchCrossTool(FmCrossToolAction.MAPPING_COMPARATOR, item) }
                )
                TelegramPopupDivider()
            }
            item.category == FmCategory.ARCHIVES && showMutationActions -> {
                TelegramPopupMenuItem(
                    text = "Browse Archive Contents",
                    icon = SolarBoldIcons.Archive,
                    highlightAccent = true,
                    onClick = { onDismiss(); onInspectArchive() }
                )
                TelegramPopupMenuItem(
                    text = "Extract Safely",
                    icon = SolarBoldIcons.FolderOpen,
                    onClick = { onDismiss(); onExtractArchive() }
                )
                TelegramPopupMenuItem(
                    text = "Verify Integrity",
                    icon = SolarBoldIcons.ShieldCheck,
                    onClick = { onDismiss(); onVerifyArchive() }
                )
                TelegramPopupDivider()
            }
            item.category == FmCategory.APK -> {
                TelegramPopupMenuItem(
                    text = "Inspect APK Info",
                    icon = SolarBoldIcons.ApkBox,
                    highlightAccent = true,
                    onClick = { onDismiss(); onInspect() }
                )
                TelegramPopupMenuItem(
                    text = "Open with Android Installer…",
                    icon = SolarBoldIcons.OpenExternal,
                    onClick = { onDismiss(); onSystemOpenWith() }
                )
                TelegramPopupDivider()
            }
        }

        // Priority 2: Most-used everyday actions visible immediately
        TelegramPopupMenuItem(
            text = "Open With…",
            icon = SolarBoldIcons.OpenExternal,
            onClick = { onDismiss(); onOpenWithDialog() }
        )
        TelegramPopupMenuItem(
            text = "Share",
            icon = SolarBoldIcons.Share,
            onClick = { onDismiss(); onShare() }
        )
        if (showMutationActions) {
            TelegramPopupMenuItem(
                text = "Copy",
                icon = SolarBoldIcons.Copy,
                onClick = { onDismiss(); onCopy() }
            )
            TelegramPopupMenuItem(
                text = "Move / Cut",
                icon = SolarBoldIcons.MoveFolder,
                onClick = { onDismiss(); onMove() }
            )
            TelegramPopupMenuItem(
                text = "Rename",
                icon = SolarBoldIcons.Edit,
                onClick = { onDismiss(); onRename() }
            )
        }
        TelegramPopupMenuItem(
            text = "Inspect & Checksums",
            icon = SolarBoldIcons.InfoCircle,
            onClick = { onDismiss(); onInspect() }
        )

        // Priority 3: Secondary actions smoothly accessible via internal popup scroll
        TelegramPopupDivider()
        TelegramPopupMenuItem(
            text = "Copy Path",
            icon = SolarBoldIcons.HashFingerprint,
            onClick = {
                clipboard.setText(AnnotatedString(item.pathOrUri))
                onDismiss()
            }
        )
        if (showMutationActions) {
            TelegramPopupMenuItem(
                text = "Duplicate",
                icon = SolarBoldIcons.DocumentAdd,
                onClick = { onDismiss(); onDuplicate() }
            )
            TelegramPopupMenuItem(
                text = "Compress to ZIP",
                icon = SolarBoldIcons.Archive,
                onClick = { onDismiss(); onCompressZip() }
            )
            TelegramPopupMenuItem(
                text = if (isPinned) "Unpin from Dashboard" else "Pin to Dashboard",
                icon = SolarBoldIcons.Pin,
                onClick = { onDismiss(); onTogglePin() }
            )
            TelegramPopupMenuItem(
                text = if (isFavorite) "Remove Favorite" else "Add Favorite",
                icon = SolarBoldIcons.Star,
                onClick = { onDismiss(); onToggleFavorite() }
            )
            TelegramPopupMenuItem(
                text = "Notes / Version Label",
                icon = SolarBoldIcons.Bookmark,
                onClick = { onDismiss(); onEditNote() }
            )
            TelegramPopupDivider()
            TelegramPopupMenuItem(
                text = "Delete",
                icon = SolarBoldIcons.Trash,
                isDestructive = true,
                onClick = { onDismiss(); onDelete() }
            )
        }
    }
}

@Composable
fun OpenWithChooserDialog(
    item: FmItem,
    onDismiss: () -> Unit,
    onSelectMetaTool: (FmCrossToolAction) -> Unit,
    onSelectSystemApp: () -> Unit
) {
    val context = LocalContext.current
    val tools = remember(item) { FileManagerFormatIntelligence.relevantCrossToolActions(item) }
    var rememberDefault by remember(item) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Open '${item.name}' With", maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (tools.isNotEmpty()) {
                    Text("MetaTools Built-In Tools", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    tools.forEach { action ->
                        ChooserRow(action.label, toolIconForAction(action)) {
                            if (rememberDefault && item.extension.isNotEmpty()) {
                                MetaToolsFileRouter.setDefaultAction(context, item.extension, action)
                            }
                            onSelectMetaTool(action)
                        }
                    }
                    if (item.extension.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = rememberDefault, onCheckedChange = { rememberDefault = it })
                            Text("Always use for .${item.extension} files", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    HorizontalDivider()
                }
                Text("Android Apps", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                ChooserRow("Choose External Android App…", SolarBoldIcons.OpenExternal) {
                    onSelectSystemApp()
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun FmDeleteConfirmationDialog(
    items: List<FmItem>,
    onDismiss: () -> Unit,
    onConfirm: (permanent: Boolean) -> Unit
) {
    val anySaf = items.any { it.isSafUri }
    val inTrash = items.any { it.pathOrUri.contains("/.trash/") }
    val isPermanent = anySaf || inTrash
    val totalBytes = remember(items) { items.filter { !it.isDirectory }.sumOf { it.sizeBytes } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isPermanent) "Delete Permanently?" else "Move to Recoverable Trash?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    if (isPermanent) "This action cannot be undone. ${items.size} item(s) (${FileManagerFormatIntelligence.formatBytes(totalBytes)}) will be permanently removed."
                    else "${items.size} item(s) (${FileManagerFormatIntelligence.formatBytes(totalBytes)}) will be moved to Trash with original-path restore."
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        items.take(4).forEach { it ->
                            Text(
                                text = it.pathOrUri,
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (items.size > 4) {
                            Text("…and ${items.size - 4} more item(s)", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(isPermanent) }) {
                Text(if (isPermanent) "Delete Permanently" else "Move to Trash")
            }
        },
        dismissButton = {
            if (!isPermanent && items.none { it.isSafUri }) {
                OutlinedButton(onClick = { onConfirm(true) }) { Text("Permanent") }
            } else {
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@Composable
fun FmFolderSizeDialog(
    name: String,
    fileCount: Int,
    totalBytes: Long,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Folder Size: $name", maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Files discovered: $fileCount")
                Text("Total size: ${FileManagerFormatIntelligence.formatBytes(totalBytes)}", fontWeight = FontWeight.Bold)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun ExternalFileChooserDialog(
    request: ExternalFileRequest,
    onDismiss: () -> Unit,
    onSelectTool: (FmCrossToolAction) -> Unit,
    onOpenInFileManager: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (request.kind == ExternalFileKind.UNKNOWN) "Unsupported File Type" else "Open with MetaTools") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(request.displayName, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${request.kind.label} • ${request.mimeType}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (request.kind == ExternalFileKind.UNKNOWN) {
                    Text(
                        "MetaTools cannot directly preview this file format. You can still inspect it inside File Manager or open it with another Android app.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    ChooserRow("Open MetaTools File Manager", SolarBoldIcons.FolderBold, onOpenInFileManager)
                } else {
                    request.suggestedTools.forEach { tool ->
                        ChooserRow(tool.label, toolIconForAction(tool)) { onSelectTool(tool) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun ChooserRow(label: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SolarIcon(icon, null, MaterialTheme.colorScheme.primary, 18.dp)
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private fun toolIconForAction(action: FmCrossToolAction): ImageVector = when (action) {
    FmCrossToolAction.JSON_VIEWER, FmCrossToolAction.JSON_TREE, FmCrossToolAction.XML_VIEWER -> SolarBoldIcons.CodeBrackets
    FmCrossToolAction.JSON_FORMATTER, FmCrossToolAction.XML_TO_JSON, FmCrossToolAction.DOC_CONVERTER -> SolarBoldIcons.Sparkle
    FmCrossToolAction.JSON_VALIDATOR -> SolarBoldIcons.ShieldCheck
    FmCrossToolAction.JSON_COMPARE, FmCrossToolAction.PDF_COMPARE, FmCrossToolAction.MAPPING_COMPARATOR -> SolarBoldIcons.Layers
    FmCrossToolAction.FLAG_ANALYSIS -> SolarBoldIcons.ChartBar
    FmCrossToolAction.BACKUP_MERGE, FmCrossToolAction.BACKUP_MAKER, FmCrossToolAction.BACKUP_CHANGELOGS, FmCrossToolAction.IBACKUP_CONVERTER -> SolarBoldIcons.Backup
    FmCrossToolAction.PDF_READER, FmCrossToolAction.PDF_EDITOR, FmCrossToolAction.PDF_COMPRESS, FmCrossToolAction.PDF_MERGE, FmCrossToolAction.PDF_SPLIT, FmCrossToolAction.PDF_EXTRACT_TEXT, FmCrossToolAction.PDF_METADATA, FmCrossToolAction.PDF_OCR, FmCrossToolAction.WORD_TO_PDF, FmCrossToolAction.IMAGE_TO_PDF -> SolarBoldIcons.Pdf
    FmCrossToolAction.MARKDOWN_EDITOR, FmCrossToolAction.TXT_MANAGER -> SolarBoldIcons.Document
}
