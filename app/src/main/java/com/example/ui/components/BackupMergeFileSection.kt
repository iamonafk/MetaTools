package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MetaToolsSharedUtils
import com.example.model.BackupFileSortMode
import com.example.model.BackupMergeSourceFile
import com.example.ui.components.flags.QuickStudioChip
import com.example.ui.components.flags.StatusPill
import com.example.ui.theme.LocalMetaTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BackupMergeSelectFilesSection(
    files: List<BackupMergeSourceFile>,
    sortMode: BackupFileSortMode,
    onAddMultipleFiles: () -> Unit,
    onAddSingleFile: () -> Unit,
    onAddFolder: () -> Unit,
    onReplaceFile: (String) -> Unit,
    onRemoveFile: (String) -> Unit,
    onClearAllFiles: () -> Unit,
    onRenameLabel: (String, String) -> Unit,
    onMovePriority: (String, Boolean) -> Unit,
    onToggleIncludeDuplicate: (String) -> Unit,
    onChangeSortMode: (BackupFileSortMode) -> Unit,
    onProceedToSettings: () -> Unit
) {
    val theme = LocalMetaTheme.current
    val totalBytes = remember(files) { files.sumOf { it.sizeBytes } }
    val validCount = remember(files) { files.count { it.isValid } }
    val totalUni = remember(files) { files.filter { it.isValid }.sumOf { it.universalFlagCount } }
    val totalSub = remember(files) { files.filter { it.isValid }.sumOf { it.subFlagCount } }

    var renameTarget by remember { mutableStateOf<BackupMergeSourceFile?>(null) }
    var renameText by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Primary Import Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(theme.cardBorderWidth, theme.accentBorder, RoundedCornerShape(theme.cardRadius)),
            colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
            shape = RoundedCornerShape(theme.cardRadius)
        ) {
            Column(
                modifier = Modifier.padding(theme.cardPadding),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "ADD BACKUP FILES (JSON & iBACKUP)",
                    color = theme.accent,
                    fontFamily = theme.fontCategoryHeader,
                    fontSize = theme.scaledSp(11f),
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Select 2, 5, 10, 20, 50 or more backups in any mix of JSON and iBackup formats. Original files are never modified.",
                    color = theme.textSecondary,
                    fontFamily = theme.fontBody,
                    fontSize = theme.scaledSp(12f)
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onAddMultipleFiles,
                        colors = theme.primaryButtonColors(),
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier.testTag("merge_add_multi_files")
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Multiple", fontFamily = theme.fontButton, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onAddSingleFile,
                        border = BorderStroke(1.dp, theme.border),
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier.testTag("merge_add_single_file")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp), tint = theme.accent)
                        Spacer(Modifier.width(4.dp))
                        Text("Add One", fontFamily = theme.fontButton, color = theme.textPrimary)
                    }
                    OutlinedButton(
                        onClick = onAddFolder,
                        border = BorderStroke(1.dp, theme.border),
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier.testTag("merge_add_folder")
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp), tint = theme.infoColor)
                        Spacer(Modifier.width(4.dp))
                        Text("Add Folder", fontFamily = theme.fontButton, color = theme.textPrimary)
                    }
                }

                if (files.isNotEmpty()) {
                    HorizontalDivider(color = theme.border)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${files.size} selected ($validCount valid) • ${MetaToolsSharedUtils.formatBytes(totalBytes)}",
                            color = theme.textPrimary,
                            fontSize = theme.scaledSp(12f),
                            fontWeight = FontWeight.SemiBold
                        )
                        TextButton(
                            onClick = onClearAllFiles,
                            modifier = Modifier.testTag("merge_clear_all_files")
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp), tint = theme.errorColor)
                            Spacer(Modifier.width(4.dp))
                            Text("Clear All", color = theme.errorColor, fontSize = theme.scaledSp(11.5f))
                        }
                    }
                    Text(
                        text = "Total found: $totalUni Universal Flags • $totalSub SubFlags",
                        color = theme.textSecondary,
                        fontSize = theme.scaledSp(11.5f)
                    )
                }
            }
        }

        // Sort Bar
        if (files.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Sort:",
                    color = theme.textTertiary,
                    fontSize = theme.scaledSp(11.5f),
                    fontWeight = FontWeight.Bold
                )
                BackupFileSortMode.entries.forEach { mode ->
                    QuickStudioChip(
                        label = mode.label,
                        color = if (sortMode == mode) theme.accent else theme.textSecondary,
                        onClick = { onChangeSortMode(mode) },
                        testTag = "merge_sort_${mode.name}"
                    )
                }
            }
        }

        // Empty State or Compact File List (one rounded card per file entry)
        if (files.isEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
                colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
                shape = RoundedCornerShape(theme.cardRadius)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp, horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.UploadFile,
                        contentDescription = "No backup files selected",
                        tint = theme.textTertiary,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = "No backup files selected yet",
                        color = theme.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = theme.scaledSp(14f)
                    )
                    Text(
                        text = "Tap 'Add Multiple' to pick JSON and iBackup files from any folder.",
                        color = theme.textSecondary,
                        fontSize = theme.scaledSp(12f)
                    )
                }
            }
        } else {
            files.forEachIndexed { index, file ->
                BackupMergeSourceFileCard(
                    file = file,
                    index = index,
                    totalCount = files.size,
                    onMoveUp = { onMovePriority(file.id, true) },
                    onMoveDown = { onMovePriority(file.id, false) },
                    onRename = {
                        renameTarget = file
                        renameText = file.effectiveName
                    },
                    onReplace = { onReplaceFile(file.id) },
                    onRemove = { onRemoveFile(file.id) },
                    onToggleDuplicate = { onToggleIncludeDuplicate(file.id) }
                )
            }

            if (validCount >= 1) {
                Button(
                    onClick = onProceedToSettings,
                    colors = theme.primaryButtonColors(),
                    shape = RoundedCornerShape(theme.buttonRadius),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("merge_proceed_to_settings")
                ) {
                    Text(
                        text = "Configure Merge & Preview ($validCount file${if (validCount == 1) "" else "s"})",
                        fontFamily = theme.fontButton,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = theme.dialog,
            shape = RoundedCornerShape(theme.dialogRadius),
            title = { Text("Rename Display Label", color = theme.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Updates the label shown inside Backup Merge only. Original file '${target.fileName}' is untouched.",
                        color = theme.textSecondary,
                        fontSize = theme.scaledSp(12f)
                    )
                    OutlinedTextField(
                        value = renameText,
                        onValueChange = { renameText = it },
                        singleLine = true,
                        label = { Text("Display Label") },
                        modifier = Modifier.fillMaxWidth().testTag("merge_rename_label_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenameLabel(target.id, renameText)
                        renameTarget = null
                    },
                    colors = theme.primaryButtonColors()
                ) {
                    Text("Save Label")
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text("Cancel", color = theme.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun BackupMergeSourceFileCard(
    file: BackupMergeSourceFile,
    index: Int,
    totalCount: Int,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRename: () -> Unit,
    onReplace: () -> Unit,
    onRemove: () -> Unit,
    onToggleDuplicate: () -> Unit
) {
    val theme = LocalMetaTheme.current
    var expanded by remember { mutableStateOf(false) }
    val statusColor = when {
        !file.isValid -> theme.errorColor
        file.isDuplicateContent && !file.includeExplicitDuplicate -> theme.warningColor
        file.warnings.isNotEmpty() || file.isEmptyBackup -> theme.warningColor
        else -> theme.successColor
    }
    val dateLabel = remember(file.lastModifiedMillis) {
        file.lastModifiedMillis?.let {
            SimpleDateFormat("MMM d, yyyy HH:mm", Locale.US).format(Date(it))
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                theme.cardBorderWidth,
                if (!file.isValid) theme.errorColor else theme.border,
                RoundedCornerShape(theme.cardRadius)
            )
            .testTag("merge_file_card_$index"),
        colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
        shape = RoundedCornerShape(theme.cardRadius)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "#${index + 1}",
                    color = theme.accent,
                    fontWeight = FontWeight.Bold,
                    fontSize = theme.scaledSp(12f)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = file.effectiveName,
                        color = theme.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = theme.scaledSp(13.5f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(file.fileName)
                            append(" • ")
                            append(MetaToolsSharedUtils.formatBytes(file.sizeBytes))
                            if (file.backupVersion.isNotBlank()) append(" • v${file.backupVersion}")
                        },
                        color = theme.textSecondary,
                        fontSize = theme.scaledSp(11f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StatusPill(text = file.detectedFormat.badge, color = theme.infoColor)
                StatusPill(text = file.validationBadge, color = statusColor)
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse details" else "Expand details",
                    tint = theme.textTertiary,
                    modifier = Modifier.size(18.dp)
                )
            }

            Text(
                text = buildString {
                    append("${file.universalFlagCount} Universal • ${file.subFlagCount} SubFlags • ${file.totalSettingsCount} Settings")
                    if (file.packageName.isNotBlank()) append(" • ${file.packageName}")
                    if (dateLabel != null) append(" • $dateLabel")
                },
                color = theme.textSecondary,
                fontSize = theme.scaledSp(11f)
            )

            if (file.isDuplicateContent) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (file.includeExplicitDuplicate) "Duplicate content included explicitly" else "Duplicate content detected (excluded by default)",
                        color = theme.warningColor,
                        fontSize = theme.scaledSp(11f),
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onToggleDuplicate) {
                        Text(
                            text = if (file.includeExplicitDuplicate) "Exclude" else "Include Anyway",
                            color = theme.warningColor,
                            fontSize = theme.scaledSp(11f)
                        )
                    }
                }
            }

            if (expanded) {
                HorizontalDivider(color = theme.border)
                Text(
                    text = buildString {
                        append("Format: ${file.detectedFormat.label}")
                        if (file.manifestVersion != null) append(" (manifest v${file.manifestVersion})")
                        if (file.author.isNotBlank()) append(" • Author: ${file.author}")
                        if (file.sha256.isNotEmpty()) append("\nSHA-256: ${file.sha256.take(16)}…")
                        if (file.qeOverridesRawJson != null) append(" • _qe_overrides_: Present")
                        if (file.preservedBackupExtras.isNotEmpty()) append(" • ${file.preservedBackupExtras.size} extra key(s)")
                    },
                    color = theme.textSecondary,
                    fontSize = theme.scaledSp(11f)
                )
                file.errors.forEach { err ->
                    Text(
                        text = "ERROR: ${err.message}",
                        color = theme.errorColor,
                        fontSize = theme.scaledSp(11f),
                        fontWeight = FontWeight.SemiBold
                    )
                }
                file.warnings.take(8).forEach { warn ->
                    Text(
                        text = "WARN: ${warn.message}",
                        color = theme.warningColor,
                        fontSize = theme.scaledSp(11f)
                    )
                }
            }

            // Priority & File Actions Row (all IconButtons remain unsized for 48dp touch targets)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onMoveUp, enabled = index > 0) {
                        Icon(
                            Icons.Default.ArrowUpward,
                            contentDescription = "Move priority up",
                            tint = if (index > 0) theme.textPrimary else theme.textTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onMoveDown, enabled = index < totalCount - 1) {
                        Icon(
                            Icons.Default.ArrowDownward,
                            contentDescription = "Move priority down",
                            tint = if (index < totalCount - 1) theme.textPrimary else theme.textTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onRename) {
                        Icon(Icons.Default.Edit, contentDescription = "Rename display label", tint = theme.accent, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onReplace) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = "Replace file", tint = theme.infoColor, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onRemove) {
                        Icon(Icons.Default.Delete, contentDescription = "Remove file", tint = theme.errorColor, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
