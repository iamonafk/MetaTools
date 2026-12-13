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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.MappingCompareEngine
import com.example.model.AppScreenTarget
import com.example.model.CatalogFlagItem
import com.example.model.ComparisonReport
import com.example.model.FlagChangeStatus
import com.example.model.FlagVersionLifecycle
import com.example.model.SavedMappingVersionEntry
import com.example.ui.theme.LocalMetaTheme
import com.example.ui.theme.ScreenThemeScope
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SideBySideComparisonSection(
    report: ComparisonReport,
    searchQuery: String,
    onOpenFlagDetail: (CatalogFlagItem) -> Unit
) {
    val theme = LocalMetaTheme.current
    var showOnlyChanged by remember { mutableStateOf(true) }
    var visibleLimit by remember(report, searchQuery, showOnlyChanged) { mutableIntStateOf(50) }

    val filtered = remember(report.catalogFlags, searchQuery, showOnlyChanged) {
        report.catalogFlags.filter { item ->
            (!showOnlyChanged || item.status != FlagChangeStatus.UNCHANGED) &&
                (searchQuery.isBlank() || MappingCompareEngine.matchesQuery(
                    searchQuery,
                    item.name,
                    item.category,
                    item.oldCode ?: "",
                    item.newCode ?: "",
                    item.subFlags.joinToString(" ") { it.name }
                ))
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(theme.cardRadius))
                .background(theme.cardContainerColor())
                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                .padding(10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "SIDE-BY-SIDE: OLD VS NEW",
                    color = theme.accent,
                    fontFamily = theme.fontHeading,
                    fontSize = theme.scaledSp(11.5f),
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${report.summary.oldSourceName} ↔ ${report.summary.newSourceName}",
                    color = theme.textSecondary,
                    fontSize = theme.scaledSp(10.5f),
                    maxLines = 1
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (showOnlyChanged) theme.accentContainer else theme.inputBackground)
                    .border(1.dp, if (showOnlyChanged) theme.accent else theme.border, RoundedCornerShape(6.dp))
                    .clickable { showOnlyChanged = !showOnlyChanged }
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            ) {
                Text(
                    text = if (showOnlyChanged) "Changed Only" else "All (${filtered.size})",
                    color = if (showOnlyChanged) theme.accent else theme.textSecondary,
                    fontSize = theme.scaledSp(10.5f),
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("No matching entries for side-by-side comparison.", color = theme.textTertiary, fontSize = theme.scaledSp(12.5f))
            }
        } else {
            Text(
                text = "Showing ${minOf(visibleLimit, filtered.size)} of ${filtered.size} entries",
                color = theme.textTertiary,
                fontSize = theme.scaledSp(11f)
            )
            filtered.take(visibleLimit).forEach { item ->
                val badgeColor = when (item.status) {
                    FlagChangeStatus.NEW -> theme.successColor
                    FlagChangeStatus.REMOVED -> theme.errorColor
                    FlagChangeStatus.UPDATED -> theme.updatedColor
                    FlagChangeStatus.UNCHANGED -> theme.textSecondary
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(theme.cardRadius))
                        .background(theme.cardContainerColor())
                        .border(theme.cardBorderWidth, badgeColor.copy(alpha = 0.45f), RoundedCornerShape(theme.cardRadius))
                        .clickable { onOpenFlagDetail(item) }
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.name,
                            color = theme.textPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = theme.scaledSp(12f),
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(badgeColor.copy(alpha = 0.16f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = item.status.name,
                                color = badgeColor,
                                fontSize = theme.scaledSp(9.5f),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // OLD Column
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(theme.inputBackground)
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text("OLD MAPPING", color = theme.textTertiary, fontSize = theme.scaledSp(9.5f), fontWeight = FontWeight.Bold)
                            Text(
                                text = if (item.oldCode != null) "Code: ${item.oldCode}" else "— (Absent)",
                                color = if (item.oldCode != null) theme.textPrimary else theme.textTertiary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = theme.scaledSp(11f)
                            )
                            Text(
                                text = "Subs: ${item.oldSubFlagCount}",
                                color = theme.textSecondary,
                                fontSize = theme.scaledSp(10.5f)
                            )
                        }

                        // NEW Column
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(theme.inputBackground)
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text("NEW MAPPING", color = theme.textTertiary, fontSize = theme.scaledSp(9.5f), fontWeight = FontWeight.Bold)
                            Text(
                                text = if (item.newCode != null) "Code: ${item.newCode}" else "— (Removed)",
                                color = if (item.newCode != null) badgeColor else theme.errorColor,
                                fontFamily = FontFamily.Monospace,
                                fontSize = theme.scaledSp(11f)
                            )
                            Text(
                                text = "Subs: ${item.newSubFlagCount}",
                                color = theme.textSecondary,
                                fontSize = theme.scaledSp(10.5f)
                            )
                        }
                    }

                    val changedSubs = item.subFlags.filter { it.status != FlagChangeStatus.UNCHANGED }
                    if (changedSubs.isNotEmpty()) {
                        changedSubs.take(6).forEach { sub ->
                            val (prefix, color) = when (sub.status) {
                                FlagChangeStatus.NEW -> "+ " to theme.successColor
                                FlagChangeStatus.REMOVED -> "- " to theme.errorColor
                                FlagChangeStatus.UPDATED -> "~ " to theme.updatedColor
                                FlagChangeStatus.UNCHANGED -> "" to theme.textSecondary
                            }
                            Text(
                                text = "$prefix${sub.name}",
                                color = color,
                                fontFamily = FontFamily.Monospace,
                                fontSize = theme.scaledSp(10.5f)
                            )
                        }
                        if (changedSubs.size > 6) {
                            Text(
                                text = "... +${changedSubs.size - 6} more sub-flag changes (tap card to inspect)",
                                color = theme.textTertiary,
                                fontSize = theme.scaledSp(10f)
                            )
                        }
                    }
                }
            }

            if (filtered.size > visibleLimit) {
                OutlinedButton(
                    onClick = { visibleLimit += 80 },
                    shape = RoundedCornerShape(theme.buttonRadius),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Load More (+${minOf(80, filtered.size - visibleLimit)} remaining)", color = theme.accent, fontSize = theme.scaledSp(11.5f))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MappingVersionHistoryAndTimelineSection(
    versions: List<SavedMappingVersionEntry>,
    timelineQuery: String,
    timelineResult: FlagVersionLifecycle?,
    onSaveCurrentVersion: (isNewSide: Boolean, customLabel: String, userVersion: String?) -> Unit,
    onRenameVersion: (id: String, newLabel: String, newUserVersion: String?) -> Unit,
    onDeleteVersion: (id: String) -> Unit,
    onCompareTwoVersions: (SavedMappingVersionEntry, SavedMappingVersionEntry) -> Unit,
    onRestoreVersionIntoCompare: (SavedMappingVersionEntry, asOld: Boolean) -> Unit,
    onLookupFlagTimeline: (String) -> Unit,
    onExportHistory: (asJson: Boolean) -> Unit
) {
    val theme = LocalMetaTheme.current
    val fmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US) }
    var selectedForCompare by remember { mutableStateOf<List<String>>(emptyList()) }
    var showSaveDialogForNewSide by remember { mutableStateOf<Boolean?>(null) }
    var renameTarget by remember { mutableStateOf<SavedMappingVersionEntry?>(null) }
    var deleteTarget by remember { mutableStateOf<SavedMappingVersionEntry?>(null) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Save Mapping Snapshot + Export History Controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(theme.cardRadius))
                .background(theme.cardContainerColor())
                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "MAPPING VERSION HISTORY (${versions.size})",
                color = theme.accent,
                fontFamily = theme.fontHeading,
                fontSize = theme.scaledSp(11.5f),
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Save imported mappings to compare historical releases and track flag lifecycles.",
                color = theme.textSecondary,
                fontSize = theme.scaledSp(11f)
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = { showSaveDialogForNewSide = false },
                    shape = RoundedCornerShape(theme.buttonRadius),
                    modifier = Modifier.testTag("button_save_old_mapping_version")
                ) {
                    Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Save Old Mapping", fontSize = theme.scaledSp(11f))
                }
                OutlinedButton(
                    onClick = { showSaveDialogForNewSide = true },
                    shape = RoundedCornerShape(theme.buttonRadius),
                    modifier = Modifier.testTag("button_save_new_mapping_version")
                ) {
                    Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Save New Mapping", fontSize = theme.scaledSp(11f))
                }
                if (versions.isNotEmpty()) {
                    OutlinedButton(onClick = { onExportHistory(false) }, shape = RoundedCornerShape(theme.buttonRadius)) {
                        Text("Export TXT", fontSize = theme.scaledSp(11f))
                    }
                    OutlinedButton(onClick = { onExportHistory(true) }, shape = RoundedCornerShape(theme.buttonRadius)) {
                        Text("Export JSON", fontSize = theme.scaledSp(11f))
                    }
                }
            }
        }

        // 2. Flag Lifecycle Timeline Search
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(theme.cardRadius))
                .background(theme.cardContainerColor())
                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.Timeline, contentDescription = null, tint = theme.infoColor, modifier = Modifier.size(16.dp))
                Text("FLAG LIFECYCLE TIMELINE", color = theme.infoColor, fontFamily = theme.fontHeading, fontSize = theme.scaledSp(11.5f), fontWeight = FontWeight.Bold)
            }
            OutlinedTextField(
                value = timelineQuery,
                onValueChange = onLookupFlagTimeline,
                placeholder = { Text("Enter Universal Flag or Sub-Flag name/code...", fontSize = theme.scaledSp(11.5f), color = theme.textTertiary) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = theme.textSecondary, modifier = Modifier.size(16.dp)) },
                singleLine = true,
                colors = theme.outlinedFieldColors(theme.inputBackground),
                shape = RoundedCornerShape(theme.searchRadius),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_flag_timeline_search")
            )
            if (timelineResult != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(theme.inputBackground)
                        .border(1.dp, theme.infoColor.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "${timelineResult.flagName} (${timelineResult.scope})",
                        color = theme.textPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = theme.scaledSp(12f)
                    )
                    if (!timelineResult.parentFlagName.isNullOrBlank()) {
                        Text("Parent: ${timelineResult.parentFlagName}", color = theme.textSecondary, fontSize = theme.scaledSp(11f))
                    }
                    Text("First Seen: ${timelineResult.firstSeenVersion ?: timelineResult.firstSeenLabel}", color = theme.successColor, fontSize = theme.scaledSp(11f))
                    Text("Last Seen: ${timelineResult.lastSeenVersion ?: timelineResult.lastSeenLabel}", color = theme.textPrimary, fontSize = theme.scaledSp(11f))
                    Text("Last Modified: ${timelineResult.lastModifiedVersion ?: timelineResult.lastModifiedLabel ?: "Unchanged"}", color = theme.updatedColor, fontSize = theme.scaledSp(11f))
                    if (timelineResult.removedLabel != null) {
                        Text("Removed: ${timelineResult.removedVersion ?: timelineResult.removedLabel}", color = theme.errorColor, fontSize = theme.scaledSp(11f))
                    }
                    HorizontalDivider(color = theme.divider, modifier = Modifier.padding(vertical = 4.dp))
                    timelineResult.points.forEach { pt ->
                        Text(
                            text = "• ${pt.userVersion ?: pt.versionLabel} • ${pt.status}${pt.code?.let { " ($it)" } ?: ""}",
                            color = theme.textSecondary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = theme.scaledSp(10.5f)
                        )
                    }
                }
            } else if (timelineQuery.isNotBlank()) {
                Text(
                    text = if (versions.isEmpty()) "Save at least one mapping version above to inspect flag timelines." else "No saved version contains '$timelineQuery'.",
                    color = theme.textTertiary,
                    fontSize = theme.scaledSp(11.5f)
                )
            }
        }

        // 3. Saved Versions List
        if (versions.size >= 2) {
            val ready = selectedForCompare.size == 2
            Button(
                enabled = ready,
                onClick = {
                    val a = versions.firstOrNull { it.id == selectedForCompare[0] }
                    val b = versions.firstOrNull { it.id == selectedForCompare[1] }
                    if (a != null && b != null) {
                        val ordered = if (a.importedAt <= b.importedAt) a to b else b to a
                        onCompareTwoVersions(ordered.first, ordered.second)
                    }
                },
                colors = theme.primaryButtonColors(),
                shape = RoundedCornerShape(theme.buttonRadius),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.CompareArrows, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (ready) "Compare Selected 2 Versions" else "Tap 2 Saved Versions to Compare (${selectedForCompare.size}/2)",
                    fontWeight = FontWeight.Bold,
                    fontSize = theme.scaledSp(12f)
                )
            }
        }

        versions.forEach { entry ->
            val sel = selectedForCompare.contains(entry.id)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(theme.cardRadius))
                    .background(if (sel) theme.accentContainer else theme.cardContainerColor())
                    .border(theme.cardBorderWidth, if (sel) theme.accent else theme.border, RoundedCornerShape(theme.cardRadius))
                    .clickable {
                        selectedForCompare = if (sel) selectedForCompare.filterNot { it == entry.id }
                        else (selectedForCompare + entry.id).takeLast(2)
                    }
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(entry.label, color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(12.5f))
                        Text(
                            text = buildString {
                                if (!entry.userVersion.isNullOrBlank()) append("Version ${entry.userVersion} • ")
                                append("${entry.universalCount} flags / ${entry.subFlagCount} subs • ")
                                append(fmt.format(Date(entry.importedAt)))
                            },
                            color = theme.textSecondary,
                            fontSize = theme.scaledSp(10.5f)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(theme.inputBackground)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text("Health ${entry.healthScore}%", color = theme.accent, fontSize = theme.scaledSp(10f), fontWeight = FontWeight.Bold)
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    VersionActionChip("Use as Old", Icons.Default.Restore) { onRestoreVersionIntoCompare(entry, true) }
                    VersionActionChip("Use as New", Icons.Default.Restore) { onRestoreVersionIntoCompare(entry, false) }
                    VersionActionChip("Rename", Icons.Default.DriveFileRenameOutline) { renameTarget = entry }
                    VersionActionChip("Delete", Icons.Default.Delete, isError = true) { deleteTarget = entry }
                }
            }
        }
    }

    showSaveDialogForNewSide?.let { isNew ->
        var label by remember { mutableStateOf("") }
        var userVer by remember { mutableStateOf("") }
        Dialog(onDismissRequest = { showSaveDialogForNewSide = null }) {
            ScreenThemeScope(AppScreenTarget.DIALOGS) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.dialogRadius)),
                    colors = CardDefaults.cardColors(containerColor = theme.dialog),
                    shape = RoundedCornerShape(theme.dialogRadius)
                ) {
                    Column(modifier = Modifier.padding(theme.dialogPadding), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (isNew) "Save New Mapping Version" else "Save Old Mapping Version",
                            color = theme.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = theme.scaledSp(15f)
                        )
                        OutlinedTextField(
                            value = label,
                            onValueChange = { label = it },
                            label = { Text("Label (Optional)", fontSize = theme.scaledSp(11f)) },
                            singleLine = true,
                            colors = theme.outlinedFieldColors(theme.inputBackground),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = userVer,
                            onValueChange = { userVer = it },
                            label = { Text("Version Tag (Optional — left blank if empty)", fontSize = theme.scaledSp(11f)) },
                            placeholder = { Text("e.g. 460.0.0.0.13", fontSize = theme.scaledSp(12f)) },
                            singleLine = true,
                            colors = theme.outlinedFieldColors(theme.inputBackground),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { showSaveDialogForNewSide = null }) { Text("Cancel", color = theme.textSecondary) }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    onSaveCurrentVersion(isNew, label, userVer.takeIf { it.isNotBlank() })
                                    showSaveDialogForNewSide = null
                                },
                                colors = theme.primaryButtonColors(),
                                shape = RoundedCornerShape(theme.buttonRadius)
                            ) { Text("Save", fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }
    }

    renameTarget?.let { entry ->
        var label by remember(entry.id) { mutableStateOf(entry.label) }
        var userVer by remember(entry.id) { mutableStateOf(entry.userVersion.orEmpty()) }
        Dialog(onDismissRequest = { renameTarget = null }) {
            ScreenThemeScope(AppScreenTarget.DIALOGS) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.dialogRadius)),
                    colors = CardDefaults.cardColors(containerColor = theme.dialog),
                    shape = RoundedCornerShape(theme.dialogRadius)
                ) {
                    Column(modifier = Modifier.padding(theme.dialogPadding), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Rename Version", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(15f))
                        OutlinedTextField(
                            value = label,
                            onValueChange = { label = it },
                            label = { Text("Label", fontSize = theme.scaledSp(11f)) },
                            singleLine = true,
                            colors = theme.outlinedFieldColors(theme.inputBackground),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = userVer,
                            onValueChange = { userVer = it },
                            label = { Text("Version Tag (Optional)", fontSize = theme.scaledSp(11f)) },
                            singleLine = true,
                            colors = theme.outlinedFieldColors(theme.inputBackground),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { renameTarget = null }) { Text("Cancel", color = theme.textSecondary) }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    onRenameVersion(entry.id, label, userVer.takeIf { it.isNotBlank() })
                                    renameTarget = null
                                },
                                colors = theme.primaryButtonColors(),
                                shape = RoundedCornerShape(theme.buttonRadius)
                            ) { Text("Save", fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }
    }

    deleteTarget?.let { entry ->
        ScreenThemeScope(AppScreenTarget.DIALOGS) {
            AlertDialog(
                onDismissRequest = { deleteTarget = null },
                containerColor = theme.dialog,
                title = { Text("Delete Saved Version?", color = theme.textPrimary) },
                text = { Text("Remove '${entry.label}' from mapping version history?", color = theme.textSecondary) },
                confirmButton = {
                    TextButton(onClick = {
                        onDeleteVersion(entry.id)
                        deleteTarget = null
                    }) { Text("Delete", color = theme.errorColor, fontWeight = FontWeight.Bold) }
                },
                dismissButton = {
                    TextButton(onClick = { deleteTarget = null }) { Text("Cancel", color = theme.textSecondary) }
                }
            )
        }
    }
}

@Composable
private fun VersionActionChip(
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
            .background(theme.inputBackground)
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
