package com.example.ui.components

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MappingChangelogExportCenterEngine
import com.example.model.AmbiguousResolutionAction
import com.example.model.ChangelogCompareResult
import com.example.model.ChangelogExportFormat
import com.example.model.ChangelogExportType
import com.example.model.ComparisonReport
import com.example.model.ExportCenterCardData
import com.example.model.ExportCenterHistoryRecord
import com.example.model.ExportCenterSortMode
import com.example.ui.theme.LocalMetaTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ExportCenterUiCallbacks(
    val onSearchChange: (ChangelogExportType, String) -> Unit = { _, _ -> },
    val onToggleCategory: (ChangelogExportType, String) -> Unit = { _, _ -> },
    val onClearCategories: (ChangelogExportType) -> Unit = {},
    val onSortChange: (ChangelogExportType, ExportCenterSortMode) -> Unit = { _, _ -> },
    val onToggleIncludeMetadata: (ChangelogExportType, Boolean) -> Unit = { _, _ -> },
    val onToggleIncludeTimestamp: (ChangelogExportType, Boolean) -> Unit = { _, _ -> },
    val onToggleEntrySelection: (ChangelogExportType, String) -> Unit = { _, _ -> },
    val onSelectAllEntries: (ChangelogExportType) -> Unit = {},
    val onDeselectAllEntries: (ChangelogExportType) -> Unit = {},
    val onEditText: (ChangelogExportType, String) -> Unit = { _, _ -> },
    val onResetText: (ChangelogExportType) -> Unit = {},
    val onCopyCard: (ChangelogExportType, Boolean) -> Unit = { _, _ -> },
    val onShareCardText: (ChangelogExportType, Boolean) -> Unit = { _, _ -> },
    val onShareCardFile: (ChangelogExportType, ChangelogExportFormat, Boolean) -> Unit = { _, _, _ -> },
    val onExportCardSaf: (ChangelogExportType, ChangelogExportFormat, Boolean) -> Unit = { _, _, _ -> },
    val onSaveCardToHistory: (ChangelogExportType) -> Unit = {},
    val onReopenHistoryRecord: (ExportCenterHistoryRecord) -> Unit = {},
    val onDeleteHistoryRecord: (String) -> Unit = {},
    val onCompareHistoryRecords: (ExportCenterHistoryRecord, ExportCenterHistoryRecord) -> Unit = { _, _ -> },
    val onClearHistoryCompare: () -> Unit = {},
    val onResolveAmbiguousMatch: (String, AmbiguousResolutionAction) -> Unit = { _, _ -> },
    val onToggleSplitReliableRename: (String) -> Unit = {},
    val onCommitVersionPreset: (String) -> Unit = {},
    val onSelectRecentVersion: (String) -> Unit = {}
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChangelogExportCenterSection(
    report: ComparisonReport,
    cards: Map<ChangelogExportType, ExportCenterCardData>,
    versionInput: String,
    recentVersions: List<String>,
    ambiguousResolutions: Map<String, AmbiguousResolutionAction>,
    overriddenSplitReliableKeys: Set<String>,
    exportHistory: List<ExportCenterHistoryRecord>,
    historyCompareResult: ChangelogCompareResult?,
    callbacks: ExportCenterUiCallbacks
) {
    val theme = LocalMetaTheme.current
    var activePreviewCardType by remember { mutableStateOf<ChangelogExportType?>(null) }
    var showRenameReview by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("changelog_export_center_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header Card & Summary Strip
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(theme.cardRadius))
                .background(theme.cardContainerColor())
                .border(theme.cardBorderWidth, theme.accentBorder, RoundedCornerShape(theme.cardRadius))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "CHANGELOG EXPORT CENTER",
                        color = theme.accent,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(12.5f),
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Four independent export cards with preview, edit, selection & TXT/JSON/HTML export",
                        color = theme.textSecondary,
                        fontSize = theme.scaledSp(11f)
                    )
                }
            }

            // Quick summary counts row across the 4 independent exports
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ChangelogExportType.entries.forEach { type ->
                    val c = cards[type]
                    val accent = when (type) {
                        ChangelogExportType.NEW_UNIVERSAL_FLAGS, ChangelogExportType.NEW_SUBFLAGS -> theme.successColor
                        ChangelogExportType.REMOVED_UNIVERSAL_FLAGS, ChangelogExportType.REMOVED_SUBFLAGS -> theme.errorColor
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(accent.copy(alpha = 0.12f))
                            .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(type.shortLabel, color = theme.textPrimary, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "${c?.filteredCount ?: 0}",
                            color = accent,
                            fontFamily = FontFamily.Monospace,
                            fontSize = theme.scaledSp(11.5f),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Version Preset Bar (never fabricates fake versions)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (versionInput.isNotBlank()) {
                    ExportActionChip(
                        label = "Save Version Preset ($versionInput)",
                        icon = Icons.Default.BookmarkAdd,
                        accent = theme.infoColor,
                        onClick = { callbacks.onCommitVersionPreset(versionInput) },
                        testTag = "button_save_version_preset"
                    )
                }
                if (recentVersions.isNotEmpty()) {
                    Text("Saved Versions:", color = theme.textTertiary, fontSize = theme.scaledSp(10.5f))
                    recentVersions.forEach { ver ->
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (ver == versionInput.trim()) theme.accentContainer else theme.inputBackground)
                                .border(1.dp, if (ver == versionInput.trim()) theme.accent else theme.border, RoundedCornerShape(6.dp))
                                .clickable { callbacks.onSelectRecentVersion(ver) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = ver,
                                color = if (ver == versionInput.trim()) theme.accent else theme.textSecondary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = theme.scaledSp(11f)
                            )
                        }
                    }
                }
            }
        }

        // Reliable Renames & Ambiguous Matches Review Strip
        if (report.reliableRenames.isNotEmpty() || report.ambiguousMatches.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(theme.cardRadius))
                    .background(theme.cardContainerColor())
                    .border(theme.cardBorderWidth, theme.warningColor.copy(alpha = 0.55f), RoundedCornerShape(theme.cardRadius))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clickable { showRenameReview = !showRenameReview },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "IDENTITY & RENAME REVIEW (${report.reliableRenames.size} reliable • ${report.ambiguousMatches.size} ambiguous)",
                            color = theme.warningColor,
                            fontFamily = theme.fontHeading,
                            fontSize = theme.scaledSp(11.5f),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Reliably matched renames are excluded from duplicate New/Removed entries; review ambiguous collisions below.",
                            color = theme.textSecondary,
                            fontSize = theme.scaledSp(10.5f)
                        )
                    }
                    Icon(
                        imageVector = if (showRenameReview) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = "Toggle rename review",
                        tint = theme.warningColor
                    )
                }

                if (showRenameReview) {
                    HorizontalDivider(color = theme.divider)
                    if (report.reliableRenames.isNotEmpty()) {
                        Text("Reliable Identity-Matched Renames", color = theme.successColor, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                        report.reliableRenames.take(25).forEach { rel ->
                            val rKey = MappingChangelogExportCenterEngine.reliableKey(rel.scope, rel.stableId, rel.oldName, rel.newName, rel.parentFlagName)
                            val isSplit = overriddenSplitReliableKeys.contains(rKey)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(theme.inputBackground)
                                    .padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "[${rel.scope.label} #${rel.stableId}] ${rel.oldName} -> ${rel.newName}",
                                        color = theme.textPrimary,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = theme.scaledSp(11f)
                                    )
                                    Text(rel.confidenceReason, color = theme.textTertiary, fontSize = theme.scaledSp(10f))
                                }
                                ExportActionChip(
                                    label = if (isSplit) "Re-Exclude Rename" else "Split Add+Rem",
                                    icon = Icons.Default.CompareArrows,
                                    accent = if (isSplit) theme.successColor else theme.warningColor,
                                    onClick = { callbacks.onToggleSplitReliableRename(rKey) },
                                    testTag = "toggle_reliable_split_${rel.stableId}"
                                )
                            }
                        }
                    }
                    if (report.ambiguousMatches.isNotEmpty()) {
                        Text("Ambiguous Matches for Manual Review", color = theme.warningColor, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                        report.ambiguousMatches.take(25).forEach { amb ->
                            val action = ambiguousResolutions[amb.resolutionKey] ?: AmbiguousResolutionAction.UNRESOLVED
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(theme.inputBackground)
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "[${amb.scope.label} ID=${amb.stableId}] ${amb.oldNames.joinToString()} -> ${amb.newNames.joinToString()}",
                                    color = theme.textPrimary,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = theme.scaledSp(11f)
                                )
                                Text("${amb.reason} • Status: ${action.label}", color = theme.textSecondary, fontSize = theme.scaledSp(10f))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    AmbiguousResolutionAction.entries.forEach { act ->
                                        val selected = action == act
                                        Box(
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(if (selected) theme.accentContainer else theme.cardContainerColor())
                                                .border(1.dp, if (selected) theme.accent else theme.border, RoundedCornerShape(6.dp))
                                                .clickable { callbacks.onResolveAmbiguousMatch(amb.resolutionKey, act) }
                                                .padding(horizontal = 8.dp, vertical = 5.dp)
                                        ) {
                                            Text(act.label, color = if (selected) theme.accent else theme.textSecondary, fontSize = theme.scaledSp(10.5f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4 Independent Export Option Cards
        ChangelogExportType.entries.forEach { type ->
            val card = cards[type]
            if (card != null) {
                IndependentExportCard(
                    card = card,
                    callbacks = callbacks,
                    onOpenPreviewModal = { activePreviewCardType = type }
                )
            }
        }

        // Export Center History & Comparison Section
        ExportCenterHistoryCard(
            records = exportHistory,
            compareResult = historyCompareResult,
            callbacks = callbacks
        )
    }

    val previewCard = activePreviewCardType?.let { cards[it] }
    if (previewCard != null) {
        ExportCenterPreviewEditDialog(
            card = previewCard,
            onDismiss = { activePreviewCardType = null },
            onEditText = { callbacks.onEditText(previewCard.type, it) },
            onResetText = { callbacks.onResetText(previewCard.type) },
            onCopyAll = { callbacks.onCopyCard(previewCard.type, false) },
            onSaveHistory = { callbacks.onSaveCardToHistory(previewCard.type) }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IndependentExportCard(
    card: ExportCenterCardData,
    callbacks: ExportCenterUiCallbacks,
    onOpenPreviewModal: () -> Unit
) {
    val theme = LocalMetaTheme.current
    val accent = when (card.type) {
        ChangelogExportType.NEW_UNIVERSAL_FLAGS, ChangelogExportType.NEW_SUBFLAGS -> theme.successColor
        ChangelogExportType.REMOVED_UNIVERSAL_FLAGS, ChangelogExportType.REMOVED_SUBFLAGS -> theme.errorColor
    }
    var showControls by remember(card.type) { mutableStateOf(false) }
    var showEntryPicker by remember(card.type) { mutableStateOf(false) }
    var exportMenuOpen by remember(card.type) { mutableStateOf(false) }
    var shareMenuOpen by remember(card.type) { mutableStateOf(false) }

    val selectedCount = card.options.selectedEntryKeys.count { key -> card.entries.any { it.entryKey == key } }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(theme.cardRadius))
            .background(theme.cardContainerColor())
            .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
            .padding(12.dp)
            .testTag("export_center_card_${card.type.fileSlug}"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Card Title & Counts
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = card.type.title,
                        color = accent,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(13.5f),
                        fontWeight = FontWeight.Bold
                    )
                    if (card.isEdited) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(theme.warningContainer)
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Text("EDITED", color = theme.warningColor, fontSize = theme.scaledSp(9.5f), fontWeight = FontWeight.Bold)
                        }
                    }
                }
                val metaSummary = when (card.type) {
                    ChangelogExportType.NEW_SUBFLAGS, ChangelogExportType.REMOVED_SUBFLAGS ->
                        "${card.filteredCount} subflags • ${card.parentCount} parents • ${card.categoryCount} categories"
                    else ->
                        "${card.filteredCount} flags • ${card.categoryCount} categories"
                }
                Text(metaSummary, color = theme.textSecondary, fontSize = theme.scaledSp(11f))
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(accent.copy(alpha = 0.16f))
                    .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text(
                    text = if (card.filteredCount == card.totalCount) "${card.totalCount}" else "${card.filteredCount}/${card.totalCount}",
                    color = accent,
                    fontFamily = FontFamily.Monospace,
                    fontSize = theme.scaledSp(12f),
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Action Bar (Preview / Edit / Copy All / Copy Selected / Export / Share / History / Controls)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ExportActionChip(
                label = "Preview & Edit",
                icon = if (card.isEdited) Icons.Default.Edit else Icons.Default.Preview,
                accent = theme.accent,
                onClick = onOpenPreviewModal,
                testTag = "export_center_preview_${card.type.fileSlug}"
            )
            if (card.isEdited) {
                ExportActionChip(
                    label = "Restore Original",
                    icon = Icons.Default.Restore,
                    accent = theme.warningColor,
                    onClick = { callbacks.onResetText(card.type) },
                    testTag = "export_center_restore_${card.type.fileSlug}"
                )
            }
            ExportActionChip(
                label = "Copy All",
                icon = Icons.Default.ContentCopy,
                accent = accent,
                onClick = { callbacks.onCopyCard(card.type, false) },
                testTag = "export_center_copy_all_${card.type.fileSlug}"
            )
            if (selectedCount > 0) {
                ExportActionChip(
                    label = "Copy Selected ($selectedCount)",
                    icon = Icons.Default.ContentCopy,
                    accent = theme.infoColor,
                    onClick = { callbacks.onCopyCard(card.type, true) },
                    testTag = "export_center_copy_selected_${card.type.fileSlug}"
                )
            }
            Box {
                ExportActionChip(
                    label = "Export",
                    icon = Icons.Default.Download,
                    accent = theme.warningColor,
                    onClick = { exportMenuOpen = true },
                    testTag = "export_center_export_menu_${card.type.fileSlug}"
                )
                DropdownMenu(
                    expanded = exportMenuOpen,
                    onDismissRequest = { exportMenuOpen = false },
                    modifier = Modifier
                        .background(theme.dialog)
                        .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                ) {
                    ChangelogExportFormat.entries.forEach { fmt ->
                        DropdownMenuItem(
                            text = { Text("Export All (.${fmt.extension})", color = theme.textPrimary, fontSize = theme.scaledSp(12f)) },
                            onClick = {
                                exportMenuOpen = false
                                callbacks.onExportCardSaf(card.type, fmt, false)
                            }
                        )
                    }
                    if (selectedCount > 0) {
                        HorizontalDivider(color = theme.divider)
                        ChangelogExportFormat.entries.forEach { fmt ->
                            DropdownMenuItem(
                                text = { Text("Export Selected ($selectedCount) (.${fmt.extension})", color = theme.infoColor, fontSize = theme.scaledSp(12f)) },
                                onClick = {
                                    exportMenuOpen = false
                                    callbacks.onExportCardSaf(card.type, fmt, true)
                                }
                            )
                        }
                    }
                }
            }
            Box {
                ExportActionChip(
                    label = "Share",
                    icon = Icons.Default.Share,
                    accent = theme.infoColor,
                    onClick = { shareMenuOpen = true },
                    testTag = "export_center_share_menu_${card.type.fileSlug}"
                )
                DropdownMenu(
                    expanded = shareMenuOpen,
                    onDismissRequest = { shareMenuOpen = false },
                    modifier = Modifier
                        .background(theme.dialog)
                        .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                ) {
                    DropdownMenuItem(
                        text = { Text("Share Text", color = theme.textPrimary, fontSize = theme.scaledSp(12f)) },
                        onClick = {
                            shareMenuOpen = false
                            callbacks.onShareCardText(card.type, false)
                        }
                    )
                    ChangelogExportFormat.entries.forEach { fmt ->
                        DropdownMenuItem(
                            text = { Text("Share .${fmt.extension} File", color = theme.textPrimary, fontSize = theme.scaledSp(12f)) },
                            onClick = {
                                shareMenuOpen = false
                                callbacks.onShareCardFile(card.type, fmt, false)
                            }
                        )
                    }
                }
            }
            ExportActionChip(
                label = "Save History",
                icon = Icons.Default.BookmarkAdd,
                accent = theme.textPrimary,
                onClick = { callbacks.onSaveCardToHistory(card.type) },
                testTag = "export_center_save_history_${card.type.fileSlug}"
            )
            ExportActionChip(
                label = if (showControls) "Hide Options" else "Filter / Sort",
                icon = Icons.Default.Tune,
                accent = theme.textSecondary,
                onClick = { showControls = !showControls },
                testTag = "export_center_controls_${card.type.fileSlug}"
            )
            ExportActionChip(
                label = if (showEntryPicker) "Done Selecting" else "Select Entries ($selectedCount)",
                icon = Icons.Default.FilterList,
                accent = if (selectedCount > 0) theme.infoColor else theme.textSecondary,
                onClick = { showEntryPicker = !showEntryPicker },
                testTag = "export_center_select_toggle_${card.type.fileSlug}"
            )
        }

        // Per-card Search, Category Filter, Sort, Metadata & Timestamp Toggles
        if (showControls) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(theme.inputBackground)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = card.options.searchQuery,
                    onValueChange = { callbacks.onSearchChange(card.type, it) },
                    placeholder = { Text("Search within ${card.type.shortLabel}...", fontSize = theme.scaledSp(11.5f)) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    trailingIcon = {
                        if (card.options.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { callbacks.onSearchChange(card.type, "") }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear card search", modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    singleLine = true,
                    colors = theme.outlinedFieldColors(theme.cardContainerColor()),
                    shape = RoundedCornerShape(theme.searchRadius),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("export_center_search_${card.type.fileSlug}")
                )

                // Category filter chips
                if (card.availableCategories.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val allSelected = card.options.selectedCategories.isEmpty()
                        FilterChipPill(
                            label = "All Categories",
                            selected = allSelected,
                            onClick = { callbacks.onClearCategories(card.type) }
                        )
                        card.availableCategories.forEach { cat ->
                            val sel = card.options.selectedCategories.contains(cat)
                            FilterChipPill(
                                label = cat,
                                selected = sel,
                                onClick = { callbacks.onToggleCategory(card.type, cat) }
                            )
                        }
                    }
                }

                // Sort + Metadata + Timestamp
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Sort:", color = theme.textTertiary, fontSize = theme.scaledSp(11f))
                    ExportCenterSortMode.entries.forEach { mode ->
                        FilterChipPill(
                            label = mode.label,
                            selected = card.options.sortMode == mode,
                            onClick = { callbacks.onSortChange(card.type, mode) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Include Metadata (App & Version)", color = theme.textPrimary, fontSize = theme.scaledSp(11.5f))
                    Switch(
                        checked = card.options.includeMetadata,
                        onCheckedChange = { callbacks.onToggleIncludeMetadata(card.type, it) }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Include Timestamp", color = theme.textPrimary, fontSize = theme.scaledSp(11.5f))
                    Switch(
                        checked = card.options.includeTimestamp,
                        onCheckedChange = { callbacks.onToggleIncludeTimestamp(card.type, it) }
                    )
                }
            }
        }

        // Entry Selector Checklist
        if (showEntryPicker) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(theme.inputBackground)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Select Specific Entries ($selectedCount selected)", color = theme.textPrimary, fontSize = theme.scaledSp(11.5f), fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = { callbacks.onSelectAllEntries(card.type) }) {
                            Text("Select All", fontSize = theme.scaledSp(11f), color = theme.accent)
                        }
                        TextButton(onClick = { callbacks.onDeselectAllEntries(card.type) }) {
                            Text("Deselect All", fontSize = theme.scaledSp(11f), color = theme.errorColor)
                        }
                    }
                }
                if (card.filteredEntries.isEmpty()) {
                    Text("No matching entries to select.", color = theme.textTertiary, fontSize = theme.scaledSp(11f))
                } else {
                    card.filteredEntries.take(40).forEach { item ->
                        val checked = card.options.selectedEntryKeys.contains(item.entryKey)
                        val label = when {
                            item.subFlagName != null -> "${item.universalFlagName} -> ${item.subFlagName} (${item.subFlagCode ?: "-"})"
                            item.universalFlagCode.isNotBlank() -> "${item.universalFlagName} (${item.universalFlagCode})"
                            else -> item.universalFlagName
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (checked) theme.accentContainer else theme.cardContainerColor())
                                .clickable { callbacks.onToggleEntrySelection(card.type, item.entryKey) }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (checked) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                contentDescription = "Toggle $label",
                                tint = if (checked) theme.accent else theme.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = label,
                                    color = theme.textPrimary,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = theme.scaledSp(11f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(item.category, color = theme.textTertiary, fontSize = theme.scaledSp(10f))
                            }
                        }
                    }
                    if (card.filteredEntries.size > 40) {
                        Text(
                            text = "Showing first 40 of ${card.filteredEntries.size}. Use search or category filter to narrow selection.",
                            color = theme.textTertiary,
                            fontSize = theme.scaledSp(10f)
                        )
                    }
                }
            }
        }

        // Compact Formatted Text Snippet Preview
        val previewLines = remember(card.effectiveText) { card.effectiveText.lines() }
        val snippet = remember(previewLines) { previewLines.take(12).joinToString("\n") }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(theme.background)
                .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                .clickable(onClick = onOpenPreviewModal)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = snippet,
                color = theme.textPrimary,
                fontFamily = FontFamily.Monospace,
                fontSize = theme.scaledSp(11f),
                lineHeight = theme.scaledSp(15f)
            )
            if (previewLines.size > 12) {
                Text(
                    text = "... +${previewLines.size - 12} more lines (tap Preview & Edit to inspect or edit all)",
                    color = theme.accent,
                    fontSize = theme.scaledSp(10.5f),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExportCenterHistoryCard(
    records: List<ExportCenterHistoryRecord>,
    compareResult: ChangelogCompareResult?,
    callbacks: ExportCenterUiCallbacks
) {
    val theme = LocalMetaTheme.current
    var selectedCompareIds by remember { mutableStateOf<List<String>>(emptyList()) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(theme.cardRadius))
            .background(theme.cardContainerColor())
            .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.History, contentDescription = null, tint = theme.accent, modifier = Modifier.size(16.dp))
                Text(
                    text = "EXPORT CENTER HISTORY (${records.size})",
                    color = theme.accent,
                    fontFamily = theme.fontHeading,
                    fontSize = theme.scaledSp(11.5f),
                    fontWeight = FontWeight.Bold
                )
            }
            if (selectedCompareIds.size == 2) {
                val left = records.firstOrNull { it.id == selectedCompareIds[0] }
                val right = records.firstOrNull { it.id == selectedCompareIds[1] }
                if (left != null && right != null) {
                    ExportActionChip(
                        label = "Compare 2 Selected",
                        icon = Icons.Default.CompareArrows,
                        accent = theme.infoColor,
                        onClick = { callbacks.onCompareHistoryRecords(left, right) },
                        testTag = "button_compare_export_history"
                    )
                }
            }
        }

        if (records.isEmpty()) {
            Text(
                text = "Tap 'Save History' on any of the 4 export cards to snapshot and reopen or diff previous exports.",
                color = theme.textTertiary,
                fontSize = theme.scaledSp(11f)
            )
        } else {
            records.take(12).forEach { rec ->
                val isMarkedForDiff = selectedCompareIds.contains(rec.id)
                val ts = remember(rec.createdAt) {
                    SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(rec.createdAt))
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isMarkedForDiff) theme.accentContainer else theme.inputBackground)
                        .border(1.dp, if (isMarkedForDiff) theme.accent else theme.border, RoundedCornerShape(8.dp))
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = rec.title,
                            color = theme.textPrimary,
                            fontSize = theme.scaledSp(12f),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${rec.exportType.shortLabel} • ${rec.entryCount} entries • $ts",
                            color = theme.textSecondary,
                            fontSize = theme.scaledSp(10.5f)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { callbacks.onReopenHistoryRecord(rec) }) {
                            Text("Reopen", fontSize = theme.scaledSp(11f), color = theme.accent)
                        }
                        IconButton(onClick = {
                            selectedCompareIds = if (selectedCompareIds.contains(rec.id)) {
                                selectedCompareIds - rec.id
                            } else {
                                (selectedCompareIds + rec.id).takeLast(2)
                            }
                        }) {
                            Icon(
                                Icons.Default.CompareArrows,
                                contentDescription = "Select for comparison",
                                tint = if (isMarkedForDiff) theme.infoColor else theme.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = { callbacks.onDeleteHistoryRecord(rec.id) }) {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = "Delete history record",
                                tint = theme.errorColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        if (compareResult != null) {
            HorizontalDivider(color = theme.divider)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Diff: +${compareResult.addedLinesCount} added / -${compareResult.removedLinesCount} removed",
                    color = theme.infoColor,
                    fontSize = theme.scaledSp(11.5f),
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = callbacks.onClearHistoryCompare) {
                    Text("Close Diff", color = theme.textSecondary, fontSize = theme.scaledSp(11f))
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 200.dp)
                    .verticalScroll(rememberScrollState())
                    .clip(RoundedCornerShape(6.dp))
                    .background(theme.background)
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                compareResult.lines.take(80).forEach { line ->
                    val prefix = when (line.kind) {
                        "ADDED" -> "+ "
                        "REMOVED" -> "- "
                        else -> "  "
                    }
                    val color = when (line.kind) {
                        "ADDED" -> theme.successColor
                        "REMOVED" -> theme.errorColor
                        else -> theme.textTertiary
                    }
                    Text(
                        text = "$prefix${line.text}",
                        color = color,
                        fontFamily = FontFamily.Monospace,
                        fontSize = theme.scaledSp(10.5f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ExportCenterPreviewEditDialog(
    card: ExportCenterCardData,
    onDismiss: () -> Unit,
    onEditText: (String) -> Unit,
    onResetText: () -> Unit,
    onCopyAll: () -> Unit,
    onSaveHistory: () -> Unit
) {
    val theme = LocalMetaTheme.current
    var draftText by remember(card.effectiveText, card.type) { mutableStateOf(card.effectiveText) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = theme.dialog,
        title = {
            Column {
                Text(card.type.title, color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(15f))
                Text(
                    text = "${card.filteredCount} items • ${draftText.lines().size} lines",
                    color = theme.textSecondary,
                    fontSize = theme.scaledSp(11f)
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = draftText,
                    onValueChange = { draftText = it },
                    minLines = 10,
                    maxLines = 16,
                    colors = theme.outlinedFieldColors(theme.inputBackground),
                    textStyle = androidx.compose.ui.text.TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = theme.scaledSp(11.5f),
                        color = theme.textPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_export_center_editor")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onResetText()
                            draftText = card.generatedText
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Restore Original", fontSize = theme.scaledSp(11f), color = theme.warningColor)
                    }
                    OutlinedButton(
                        onClick = {
                            onEditText(draftText)
                            onCopyAll()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Apply & Copy", fontSize = theme.scaledSp(11f), color = theme.accent)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onEditText(draftText)
                    onSaveHistory()
                    onDismiss()
                },
                colors = theme.primaryButtonColors()
            ) {
                Text("Save Changes", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = {
                onEditText(draftText)
                onDismiss()
            }) {
                Text("Done", color = theme.textSecondary)
            }
        }
    )
}

@Composable
private fun ExportActionChip(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    testTag: String = ""
) {
    val theme = LocalMetaTheme.current
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(theme.buttonRadius))
            .background(theme.inputBackground)
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(theme.buttonRadius))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .let { if (testTag.isNotEmpty()) it.testTag(testTag) else it },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
        Text(
            text = label,
            color = accent,
            fontSize = theme.scaledSp(11f),
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun FilterChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val theme = LocalMetaTheme.current
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) theme.accentContainer else theme.cardContainerColor())
            .border(1.dp, if (selected) theme.accent else theme.border, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = if (selected) theme.accent else theme.textSecondary,
            fontSize = theme.scaledSp(11f),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}
