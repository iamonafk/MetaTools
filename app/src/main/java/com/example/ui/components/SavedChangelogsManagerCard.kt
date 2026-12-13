package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.StarOutline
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.model.AppScreenTarget
import com.example.model.ChangelogCompareResult
import com.example.model.ChangelogExportFormat
import com.example.model.SavedChangelogRecord
import com.example.ui.theme.LocalMetaTheme
import com.example.ui.theme.ScreenThemeScope
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SavedChangelogsManagerCard(
    savedChangelogs: List<SavedChangelogRecord>,
    compareResult: ChangelogCompareResult?,
    onLoad: (SavedChangelogRecord) -> Unit,
    onRename: (String, String) -> Unit,
    onDuplicate: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onDelete: (String) -> Unit,
    onCompareTwo: (SavedChangelogRecord, SavedChangelogRecord) -> Unit,
    onClearCompare: () -> Unit,
    onMultiExport: (List<SavedChangelogRecord>, ChangelogExportFormat) -> Unit,
    onLoadRevisionText: (String) -> Unit
) {
    val theme = LocalMetaTheme.current
    var search by remember { mutableStateOf("") }
    var favoritesOnly by remember { mutableStateOf(false) }
    var selectedIdsForCompare by remember { mutableStateOf<List<String>>(emptyList()) }
    var renameTarget by remember { mutableStateOf<SavedChangelogRecord?>(null) }
    var deleteTarget by remember { mutableStateOf<SavedChangelogRecord?>(null) }
    var revisionsTarget by remember { mutableStateOf<SavedChangelogRecord?>(null) }

    val filtered = remember(savedChangelogs, search, favoritesOnly) {
        val q = search.trim().lowercase(Locale.ROOT)
        savedChangelogs.filter { rec ->
            (!favoritesOnly || rec.isFavorite) &&
                (q.isEmpty() || rec.title.lowercase(Locale.ROOT).contains(q) ||
                    rec.application.lowercase(Locale.ROOT).contains(q) ||
                    rec.version.lowercase(Locale.ROOT).contains(q))
        }
    }

    val fmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(theme.cardRadius))
            .background(theme.cardContainerColor())
            .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "SAVED CHANGELOGS LIBRARY (${savedChangelogs.size})",
                color = theme.accent,
                fontFamily = theme.fontHeading,
                fontSize = theme.scaledSp(11.5f),
                fontWeight = FontWeight.Bold
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (favoritesOnly) theme.warningContainer else theme.inputBackground)
                    .border(1.dp, if (favoritesOnly) theme.warningColor else theme.border, RoundedCornerShape(6.dp))
                    .clickable { favoritesOnly = !favoritesOnly }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = if (favoritesOnly) "★ Favorites" else "☆ Favorites",
                    color = if (favoritesOnly) theme.warningColor else theme.textSecondary,
                    fontSize = theme.scaledSp(10.5f),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (savedChangelogs.isNotEmpty()) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search saved changelogs...", fontSize = theme.scaledSp(12f), color = theme.textTertiary) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = theme.textSecondary, modifier = Modifier.size(16.dp)) },
                singleLine = true,
                colors = theme.outlinedFieldColors(theme.inputBackground),
                shape = RoundedCornerShape(theme.searchRadius),
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (filtered.isEmpty()) {
            Text(
                text = if (savedChangelogs.isEmpty()) "No saved changelogs yet. Tap 'Save to Library' above to archive one." else "No saved changelogs match filter.",
                color = theme.textTertiary,
                fontSize = theme.scaledSp(12f)
            )
        } else {
            if (savedChangelogs.size >= 2) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val readyCompare = selectedIdsForCompare.size == 2
                    OutlinedButton(
                        enabled = readyCompare,
                        onClick = {
                            val left = savedChangelogs.firstOrNull { it.id == selectedIdsForCompare[0] }
                            val right = savedChangelogs.firstOrNull { it.id == selectedIdsForCompare[1] }
                            if (left != null && right != null) onCompareTwo(left, right)
                        },
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.CompareArrows, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (readyCompare) "Compare 2 Selected" else "Select 2 to Diff (${selectedIdsForCompare.size}/2)",
                            fontSize = theme.scaledSp(11f)
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            val targets = if (selectedIdsForCompare.isNotEmpty()) {
                                savedChangelogs.filter { selectedIdsForCompare.contains(it.id) }
                            } else filtered
                            onMultiExport(targets, ChangelogExportFormat.TXT)
                        },
                        shape = RoundedCornerShape(theme.buttonRadius)
                    ) {
                        Text("Bundle TXT", fontSize = theme.scaledSp(11f))
                    }
                    OutlinedButton(
                        onClick = {
                            val targets = if (selectedIdsForCompare.isNotEmpty()) {
                                savedChangelogs.filter { selectedIdsForCompare.contains(it.id) }
                            } else filtered
                            onMultiExport(targets, ChangelogExportFormat.JSON)
                        },
                        shape = RoundedCornerShape(theme.buttonRadius)
                    ) {
                        Text("Bundle JSON", fontSize = theme.scaledSp(11f))
                    }
                }
            }

            filtered.forEach { rec ->
                val isSelectedForCompare = selectedIdsForCompare.contains(rec.id)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelectedForCompare) theme.accentContainer else theme.inputBackground)
                        .border(1.dp, if (isSelectedForCompare) theme.accent else theme.border, RoundedCornerShape(8.dp))
                        .clickable {
                            selectedIdsForCompare = if (isSelectedForCompare) {
                                selectedIdsForCompare.filterNot { it == rec.id }
                            } else {
                                (selectedIdsForCompare + rec.id).takeLast(2)
                            }
                        }
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = rec.title,
                                color = theme.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = theme.scaledSp(12.5f)
                            )
                            Text(
                                text = buildString {
                                    append(rec.application)
                                    if (rec.version.isNotBlank()) append(" ${rec.version}")
                                    append(" • +${rec.summary.newFlagsCount} / -${rec.summary.removedFlagsCount} • ")
                                    append(fmt.format(Date(rec.updatedAt)))
                                },
                                color = theme.textSecondary,
                                fontSize = theme.scaledSp(10.5f)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onTogglePin(rec.id) }) {
                                Icon(
                                    imageVector = if (rec.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                    contentDescription = "Pin changelog",
                                    tint = if (rec.isPinned) theme.accent else theme.textTertiary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            IconButton(onClick = { onToggleFavorite(rec.id) }) {
                                Icon(
                                    imageVector = if (rec.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                    contentDescription = "Favorite changelog",
                                    tint = if (rec.isFavorite) theme.warningColor else theme.textTertiary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        MiniChip("Load", Icons.Default.FileOpen) { onLoad(rec) }
                        MiniChip("Rename", Icons.Default.DriveFileRenameOutline) { renameTarget = rec }
                        MiniChip("Duplicate", Icons.Default.ContentCopy) { onDuplicate(rec.id) }
                        MiniChip("Revisions (${rec.revisions.size})", Icons.Default.History) { revisionsTarget = rec }
                        MiniChip("Delete", Icons.Default.Delete, isError = true) { deleteTarget = rec }
                    }
                }
            }
        }

        if (compareResult != null) {
            HorizontalDivider(color = theme.divider)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(theme.inputBackground)
                    .border(1.dp, theme.infoColor.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${compareResult.leftTitle} vs ${compareResult.rightTitle}",
                        color = theme.infoColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = theme.scaledSp(12f),
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onClearCompare) {
                        Text("Close", color = theme.textSecondary, fontSize = theme.scaledSp(11f))
                    }
                }
                Text(
                    text = "+${compareResult.addedLinesCount} added lines • -${compareResult.removedLinesCount} removed • ${compareResult.unchangedLinesCount} unchanged",
                    color = theme.textSecondary,
                    fontSize = theme.scaledSp(11f)
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 200.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    compareResult.lines.filter { it.kind != "SAME" }.take(120).forEach { line ->
                        val prefix = if (line.kind == "ADDED") "+ " else "- "
                        val color = if (line.kind == "ADDED") theme.successColor else theme.errorColor
                        Text(
                            text = prefix + line.text,
                            color = color,
                            fontFamily = FontFamily.Monospace,
                            fontSize = theme.scaledSp(10.5f)
                        )
                    }
                }
            }
        }
    }

    renameTarget?.let { target ->
        Dialog(onDismissRequest = { renameTarget = null }) {
            ScreenThemeScope(AppScreenTarget.DIALOGS) {
                var newTitle by remember(target.id) { mutableStateOf(target.title) }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.dialogRadius)),
                    colors = CardDefaults.cardColors(containerColor = theme.dialog),
                    shape = RoundedCornerShape(theme.dialogRadius)
                ) {
                    Column(modifier = Modifier.padding(theme.dialogPadding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Rename Saved Changelog", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(15f))
                        OutlinedTextField(
                            value = newTitle,
                            onValueChange = { newTitle = it },
                            singleLine = true,
                            colors = theme.outlinedFieldColors(theme.inputBackground),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { renameTarget = null }) { Text("Cancel", color = theme.textSecondary) }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    onRename(target.id, newTitle)
                                    renameTarget = null
                                },
                                colors = theme.primaryButtonColors(),
                                shape = RoundedCornerShape(theme.buttonRadius)
                            ) { Text("Rename", fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }
    }

    deleteTarget?.let { target ->
        ScreenThemeScope(AppScreenTarget.DIALOGS) {
            AlertDialog(
                onDismissRequest = { deleteTarget = null },
                containerColor = theme.dialog,
                title = { Text("Delete Changelog?", color = theme.textPrimary) },
                text = { Text("Permanently remove '${target.title}' from saved changelogs?", color = theme.textSecondary) },
                confirmButton = {
                    TextButton(onClick = {
                        onDelete(target.id)
                        deleteTarget = null
                    }) { Text("Delete", color = theme.errorColor, fontWeight = FontWeight.Bold) }
                },
                dismissButton = {
                    TextButton(onClick = { deleteTarget = null }) { Text("Cancel", color = theme.textSecondary) }
                }
            )
        }
    }

    revisionsTarget?.let { target ->
        SavedChangelogRevisionsDialog(
            record = target,
            onDismiss = { revisionsTarget = null },
            onLoadRevisionText = onLoadRevisionText
        )
    }
}

@Composable
private fun MiniChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isError: Boolean = false,
    onClick: () -> Unit
) {
    val theme = LocalMetaTheme.current
    val tint = if (isError) theme.errorColor else theme.textSecondary
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(theme.cardContainerColor())
            .border(1.dp, if (isError) theme.errorColor.copy(alpha = 0.5f) else theme.border, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(12.dp))
        Text(text = label, color = tint, fontSize = theme.scaledSp(10.5f), fontWeight = FontWeight.SemiBold)
    }
}
