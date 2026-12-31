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
import com.example.ui.icons.SolarBoldIcons
import com.example.ui.icons.SolarIcon
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.FmClipboardOp

/**
 * Dynamic context-aware three-dot menu rendered identically across List, Grid, Compact,
 * Detailed, Thumbnail, Search, and Recent rows. Only functional actions are shown.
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
    val theme = LocalMetaTheme.current
    val clipboard = LocalClipboardManager.current
    val isBackupOrMapping = remember(item) { FileManagerFormatIntelligence.isBackupOrMappingFile(item) }
    val primaryColor = theme.textPrimary
    val accent = theme.accent

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = theme.surface
    ) {
        if (isInTrash) {
            DropdownMenuItem(
                text = { Text("Restore to Original Path", color = accent, fontWeight = FontWeight.SemiBold) },
                leadingIcon = { SolarIcon(SolarBoldIcons.Restore, null, accent, 18.dp) },
                onClick = { onDismiss(); onRestore() }
            )
            DropdownMenuItem(
                text = { Text("Inspect & Details") },
                leadingIcon = { SolarIcon(SolarBoldIcons.InfoCircle, null, primaryColor, 18.dp) },
                onClick = { onDismiss(); onInspect() }
            )
            DropdownMenuItem(
                text = { Text("Delete Permanently", color = theme.errorColor) },
                leadingIcon = { SolarIcon(SolarBoldIcons.Trash, null, theme.errorColor, 18.dp) },
                onClick = { onDismiss(); onDelete() }
            )
            return@DropdownMenu
        }

        if (item.isDirectory) {
            DropdownMenuItem(
                text = { Text("Open Folder", fontWeight = FontWeight.SemiBold) },
                leadingIcon = { SolarIcon(SolarBoldIcons.FolderOpen, null, accent, 18.dp) },
                onClick = { onDismiss(); onOpen() }
            )
            if (showMutationActions) {
                if (!item.isSafUri) {
                    DropdownMenuItem(
                        text = { Text("Calculate Folder Size") },
                        leadingIcon = { SolarIcon(SolarBoldIcons.ChartBar, null, primaryColor, 18.dp) },
                        onClick = { onDismiss(); onCalculateFolderSize() }
                    )
                }
                DropdownMenuItem(
                    text = { Text("Create Home Shortcut") },
                    leadingIcon = { SolarIcon(SolarBoldIcons.OpenExternal, null, primaryColor, 18.dp) },
                    onClick = { onDismiss(); onCreateShortcut() }
                )
                DropdownMenuItem(
                    text = { Text("Compress to ZIP") },
                    leadingIcon = { SolarIcon(SolarBoldIcons.Archive, null, primaryColor, 18.dp) },
                    onClick = { onDismiss(); onCompressZip() }
                )
            }
        } else {
            // File-type-specific top actions
            when {
                item.category == FmCategory.JSON -> {
                    DropdownMenuItem(
                        text = { Text("Open in JSON Viewer Pro", color = accent, fontWeight = FontWeight.SemiBold) },
                        leadingIcon = { SolarIcon(SolarBoldIcons.CodeBrackets, null, accent, 18.dp) },
                        onClick = { onDismiss(); onLaunchCrossTool(FmCrossToolAction.JSON_VIEWER, item) }
                    )
                    DropdownMenuItem(
                        text = { Text("Format / Beautify JSON") },
                        leadingIcon = { SolarIcon(SolarBoldIcons.Sparkle, null, primaryColor, 18.dp) },
                        onClick = { onDismiss(); onLaunchCrossTool(FmCrossToolAction.JSON_FORMATTER, item) }
                    )
                    DropdownMenuItem(
                        text = { Text("Validate JSON") },
                        leadingIcon = { SolarIcon(SolarBoldIcons.ShieldCheck, null, primaryColor, 18.dp) },
                        onClick = { onDismiss(); onLaunchCrossTool(FmCrossToolAction.JSON_VALIDATOR, item) }
                    )
                    DropdownMenuItem(
                        text = { Text("Compare JSON") },
                        leadingIcon = { SolarIcon(SolarBoldIcons.Layers, null, primaryColor, 18.dp) },
                        onClick = { onDismiss(); onLaunchCrossTool(FmCrossToolAction.JSON_COMPARE, item) }
                    )
                    if (isBackupOrMapping) {
                        DropdownMenuItem(
                            text = { Text("Analyze Flags in MetaTools") },
                            leadingIcon = { SolarIcon(SolarBoldIcons.ChartBar, null, accent, 18.dp) },
                            onClick = { onDismiss(); onLaunchCrossTool(FmCrossToolAction.FLAG_ANALYSIS, item) }
                        )
                        DropdownMenuItem(
                            text = { Text("Open in Backup Merge Tool") },
                            leadingIcon = { SolarIcon(SolarBoldIcons.Backup, null, primaryColor, 18.dp) },
                            onClick = { onDismiss(); onLaunchCrossTool(FmCrossToolAction.BACKUP_MERGE, item) }
                        )
                    }
                    HorizontalDivider()
                }
                item.category == FmCategory.PDF -> {
                    DropdownMenuItem(
                        text = { Text("Open in PDF Reader Pro", color = accent, fontWeight = FontWeight.SemiBold) },
                        leadingIcon = { SolarIcon(SolarBoldIcons.Pdf, null, accent, 18.dp) },
                        onClick = { onDismiss(); onLaunchCrossTool(FmCrossToolAction.PDF_READER, item) }
                    )
                    DropdownMenuItem(
                        text = { Text("Edit / Annotate PDF") },
                        leadingIcon = { SolarIcon(SolarBoldIcons.Edit, null, primaryColor, 18.dp) },
                        onClick = { onDismiss(); onLaunchCrossTool(FmCrossToolAction.PDF_EDITOR, item) }
                    )
                    DropdownMenuItem(
                        text = { Text("Compress PDF") },
                        leadingIcon = { SolarIcon(SolarBoldIcons.Layers, null, primaryColor, 18.dp) },
                        onClick = { onDismiss(); onLaunchCrossTool(FmCrossToolAction.PDF_COMPRESS, item) }
                    )
                    DropdownMenuItem(
                        text = { Text("Extract Text") },
                        leadingIcon = { SolarIcon(SolarBoldIcons.Document, null, primaryColor, 18.dp) },
                        onClick = { onDismiss(); onLaunchCrossTool(FmCrossToolAction.PDF_EXTRACT_TEXT, item) }
                    )
                    HorizontalDivider()
                }
                item.category == FmCategory.XML -> {
                    DropdownMenuItem(
                        text = { Text("Open in XML Viewer", color = accent, fontWeight = FontWeight.SemiBold) },
                        leadingIcon = { SolarIcon(SolarBoldIcons.CodeBrackets, null, accent, 18.dp) },
                        onClick = { onDismiss(); onLaunchCrossTool(FmCrossToolAction.XML_VIEWER, item) }
                    )
                    DropdownMenuItem(
                        text = { Text("Convert XML to JSON") },
                        leadingIcon = { SolarIcon(SolarBoldIcons.Sparkle, null, primaryColor, 18.dp) },
                        onClick = { onDismiss(); onLaunchCrossTool(FmCrossToolAction.XML_TO_JSON, item) }
                    )
                    HorizontalDivider()
                }
                item.category == FmCategory.BACKUPS || isBackupOrMapping -> {
                    if (item.extension == "json") {
                        DropdownMenuItem(
                            text = { Text("Open in JSON Viewer Pro", color = accent, fontWeight = FontWeight.SemiBold) },
                            leadingIcon = { SolarIcon(SolarBoldIcons.CodeBrackets, null, accent, 18.dp) },
                            onClick = { onDismiss(); onLaunchCrossTool(FmCrossToolAction.JSON_VIEWER, item) }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Open in iBackup Converter", fontWeight = FontWeight.SemiBold) },
                        leadingIcon = { SolarIcon(SolarBoldIcons.Backup, null, accent, 18.dp) },
                        onClick = { onDismiss(); onLaunchCrossTool(FmCrossToolAction.IBACKUP_CONVERTER, item) }
                    )
                    DropdownMenuItem(
                        text = { Text("Flag Analysis") },
                        leadingIcon = { SolarIcon(SolarBoldIcons.ChartBar, null, primaryColor, 18.dp) },
                        onClick = { onDismiss(); onLaunchCrossTool(FmCrossToolAction.FLAG_ANALYSIS, item) }
                    )
                    DropdownMenuItem(
                        text = { Text("Mapping Comparator") },
                        leadingIcon = { SolarIcon(SolarBoldIcons.Layers, null, primaryColor, 18.dp) },
                        onClick = { onDismiss(); onLaunchCrossTool(FmCrossToolAction.MAPPING_COMPARATOR, item) }
                    )
                    HorizontalDivider()
                }
                item.category == FmCategory.ARCHIVES && showMutationActions -> {
                    DropdownMenuItem(
                        text = { Text("Browse Archive Contents", color = accent, fontWeight = FontWeight.SemiBold) },
                        leadingIcon = { SolarIcon(SolarBoldIcons.Archive, null, accent, 18.dp) },
                        onClick = { onDismiss(); onInspectArchive() }
                    )
                    DropdownMenuItem(
                        text = { Text("Extract Safely") },
                        leadingIcon = { SolarIcon(SolarBoldIcons.FolderOpen, null, primaryColor, 18.dp) },
                        onClick = { onDismiss(); onExtractArchive() }
                    )
                    DropdownMenuItem(
                        text = { Text("Verify Integrity") },
                        leadingIcon = { SolarIcon(SolarBoldIcons.ShieldCheck, null, primaryColor, 18.dp) },
                        onClick = { onDismiss(); onVerifyArchive() }
                    )
                    HorizontalDivider()
                }
                item.category == FmCategory.APK -> {
                    DropdownMenuItem(
                        text = { Text("Inspect APK Info", color = accent, fontWeight = FontWeight.SemiBold) },
                        leadingIcon = { SolarIcon(SolarBoldIcons.ApkBox, null, accent, 18.dp) },
                        onClick = { onDismiss(); onInspect() }
                    )
                    DropdownMenuItem(
                        text = { Text("Open with Android Installer…") },
                        leadingIcon = { SolarIcon(SolarBoldIcons.OpenExternal, null, primaryColor, 18.dp) },
                        onClick = { onDismiss(); onSystemOpenWith() }
                    )
                    HorizontalDivider()
                }
            }

            DropdownMenuItem(
                text = { Text("Open With…") },
                leadingIcon = { SolarIcon(SolarBoldIcons.OpenExternal, null, primaryColor, 18.dp) },
                onClick = { onDismiss(); onOpenWithDialog() }
            )
            DropdownMenuItem(
                text = { Text("Inspect & Checksums") },
                leadingIcon = { SolarIcon(SolarBoldIcons.InfoCircle, null, primaryColor, 18.dp) },
                onClick = { onDismiss(); onInspect() }
            )
            DropdownMenuItem(
                text = { Text("Copy Path") },
                leadingIcon = { SolarIcon(SolarBoldIcons.HashFingerprint, null, primaryColor, 18.dp) },
                onClick = {
                    clipboard.setText(AnnotatedString(item.pathOrUri))
                    onDismiss()
                }
            )
        }

        if (showMutationActions) {
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text("Rename") },
                leadingIcon = { SolarIcon(SolarBoldIcons.Edit, null, primaryColor, 18.dp) },
                onClick = { onDismiss(); onRename() }
            )
            DropdownMenuItem(
                text = { Text("Copy") },
                leadingIcon = { SolarIcon(SolarBoldIcons.Copy, null, primaryColor, 18.dp) },
                onClick = { onDismiss(); onCopy() }
            )
            DropdownMenuItem(
                text = { Text("Move / Cut") },
                leadingIcon = { SolarIcon(SolarBoldIcons.MoveFolder, null, primaryColor, 18.dp) },
                onClick = { onDismiss(); onMove() }
            )
            if (!item.isDirectory) {
                DropdownMenuItem(
                    text = { Text("Duplicate") },
                    leadingIcon = { SolarIcon(SolarBoldIcons.DocumentAdd, null, primaryColor, 18.dp) },
                    onClick = { onDismiss(); onDuplicate() }
                )
                DropdownMenuItem(
                    text = { Text("Compress to ZIP") },
                    leadingIcon = { SolarIcon(SolarBoldIcons.Archive, null, primaryColor, 18.dp) },
                    onClick = { onDismiss(); onCompressZip() }
                )
            }
            DropdownMenuItem(
                text = { Text(if (isPinned) "Unpin from Dashboard" else "Pin to Dashboard") },
                leadingIcon = { SolarIcon(SolarBoldIcons.Pin, null, primaryColor, 18.dp) },
                onClick = { onDismiss(); onTogglePin() }
            )
            DropdownMenuItem(
                text = { Text(if (isFavorite) "Remove Favorite" else "Add Favorite") },
                leadingIcon = { SolarIcon(SolarBoldIcons.Star, null, primaryColor, 18.dp) },
                onClick = { onDismiss(); onToggleFavorite() }
            )
            DropdownMenuItem(
                text = { Text("Notes / Version Label") },
                leadingIcon = { SolarIcon(SolarBoldIcons.Bookmark, null, primaryColor, 18.dp) },
                onClick = { onDismiss(); onEditNote() }
            )
        }
        if (!item.isDirectory) {
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text("Share") },
                leadingIcon = { SolarIcon(SolarBoldIcons.Share, null, primaryColor, 18.dp) },
                onClick = { onDismiss(); onShare() }
            )
        }
        if (showMutationActions) {
            DropdownMenuItem(
                text = { Text("Delete", color = theme.errorColor) },
                leadingIcon = { SolarIcon(SolarBoldIcons.Trash, null, theme.errorColor, 18.dp) },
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
