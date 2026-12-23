package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BackupMergeEngine
import com.example.data.MetaToolsSharedUtils
import com.example.model.BackupMergeExportMetadata
import com.example.model.BackupMergeHistoryRecord
import com.example.model.BackupMergePreviewFilterState
import com.example.model.BackupMergePreviewStatus
import com.example.model.BackupMergeResult
import com.example.model.BackupOutputFormat
import com.example.model.BackupOutputValidationReport
import com.example.model.BackupStateFilter
import com.example.ui.components.flags.QuickStudioChip
import com.example.ui.components.flags.StatusPill
import com.example.ui.theme.LocalMetaTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BackupMergePreviewSection(
    result: BackupMergeResult?,
    filter: BackupMergePreviewFilterState,
    onUpdateFilter: ((BackupMergePreviewFilterState) -> BackupMergePreviewFilterState) -> Unit,
    onCopySummary: () -> Unit,
    onCopyEntry: (String, String) -> Unit,
    onBackToFiles: () -> Unit
) {
    val theme = LocalMetaTheme.current
    var visibleLimit by remember { mutableIntStateOf(40) }
    var expandedKeys by remember { mutableStateOf<Set<String>>(emptySet()) }

    if (result == null) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
            colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
            shape = RoundedCornerShape(theme.cardRadius)
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("No merge preview generated yet.", color = theme.textPrimary, fontWeight = FontWeight.SemiBold)
                Text("Add backups and tap 'Configure Merge & Preview' to inspect the combined output.", color = theme.textSecondary, fontSize = theme.scaledSp(12f))
                OutlinedButton(onClick = onBackToFiles) { Text("Back to Select Files", color = theme.accent) }
            }
        }
        return
    }

    val s = result.stats
    val filteredEntries = remember(result, filter) {
        BackupMergeEngine.filterPreviewEntries(result.previewEntries, filter)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Stats Dashboard Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(theme.cardBorderWidth, theme.accentBorder, RoundedCornerShape(theme.cardRadius)),
            colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
            shape = RoundedCornerShape(theme.cardRadius)
        ) {
            Column(modifier = Modifier.padding(theme.cardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "PRE-MERGE ANALYSIS & PREVIEW",
                        color = theme.accent,
                        fontFamily = theme.fontCategoryHeader,
                        fontSize = theme.scaledSp(11f),
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedButton(
                        onClick = onCopySummary,
                        border = BorderStroke(1.dp, theme.border),
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier.testTag("merge_copy_summary_btn")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp), tint = theme.accent)
                        Spacer(Modifier.width(4.dp))
                        Text("Copy Summary", fontSize = theme.scaledSp(11f), color = theme.accent)
                    }
                }
                Text(
                    text = "Files: ${s.validInputFiles}/${s.totalInputFiles} • Universal: ${s.uniqueUniversal} unique (${s.newUniversal} new, ${s.duplicateUniversal} dup, ${s.totalUniversalFound} total)",
                    color = theme.textPrimary,
                    fontSize = theme.scaledSp(12f),
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "SubFlags: ${s.uniqueSubFlags} unique (${s.newSubFlags} new, ${s.duplicateSubFlags} dup, ${s.totalSubFlagsFound} total)",
                    color = theme.textSecondary,
                    fontSize = theme.scaledSp(11.5f)
                )
                Text(
                    text = "Conflicts: ${s.totalConflicts} (${s.autoResolvedConflicts} auto, ${s.unresolvedConflicts} unresolved) • Unchanged: ${s.unchangedSettings} • Excluded: ${s.excludedEntries}",
                    color = if (s.unresolvedConflicts > 0) theme.warningColor else theme.successColor,
                    fontSize = theme.scaledSp(11.5f)
                )
                Text(
                    text = "_qe_overrides_: ${if (s.hasQeOverrides) "Preserved" else "None"} • Unknown Extra Keys: ${s.preservedExtraKeys}",
                    color = theme.infoColor,
                    fontSize = theme.scaledSp(11f)
                )

                if (s.fileContributions.isNotEmpty()) {
                    HorizontalDivider(color = theme.border)
                    Text("File Contributions:", color = theme.textTertiary, fontSize = theme.scaledSp(10.5f), fontWeight = FontWeight.Bold)
                    s.fileContributions.forEach { fc ->
                        Text(
                            text = "• ${fc.fileName} [${fc.format.badge}]: ${fc.universalContributed} universal, ${fc.subFlagsContributed} subflags, ${fc.conflictsInvolved} conflicts",
                            color = theme.textSecondary,
                            fontSize = theme.scaledSp(11f)
                        )
                    }
                }
            }
        }

        // Multi-Facet Search & Filter Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
            colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
            shape = RoundedCornerShape(theme.cardRadius)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = filter.searchQuery,
                    onValueChange = { q -> onUpdateFilter { it.copy(searchQuery = q) } },
                    label = { Text("Search flags, codes, subflags or values") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("merge_preview_search")
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QuickStudioChip(
                        label = "All Status",
                        color = if (filter.statusFilter == null) theme.accent else theme.textSecondary,
                        onClick = { onUpdateFilter { it.copy(statusFilter = null) } },
                        testTag = "merge_pf_all"
                    )
                    BackupMergePreviewStatus.entries.forEach { st ->
                        QuickStudioChip(
                            label = st.label,
                            color = when {
                                filter.statusFilter != st -> theme.textSecondary
                                st == BackupMergePreviewStatus.NEW -> theme.successColor
                                st == BackupMergePreviewStatus.UPDATED -> theme.infoColor
                                st == BackupMergePreviewStatus.CONFLICTING -> theme.warningColor
                                else -> theme.accent
                            },
                            onClick = { onUpdateFilter { it.copy(statusFilter = st) } },
                            testTag = "merge_pf_${st.name}"
                        )
                    }
                    BackupStateFilter.entries.forEach { sf ->
                        if (sf != BackupStateFilter.ALL) {
                            QuickStudioChip(
                                label = sf.label,
                                color = if (filter.stateFilter == sf) theme.infoColor else theme.textSecondary,
                                onClick = {
                                    onUpdateFilter { cur ->
                                        cur.copy(stateFilter = if (cur.stateFilter == sf) BackupStateFilter.ALL else sf)
                                    }
                                },
                                testTag = "merge_psf_${sf.name}"
                            )
                        }
                    }
                }
                if (result.availableCategories.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        QuickStudioChip(
                            label = "All Categories",
                            color = if (filter.selectedCategory == null) theme.accent else theme.textSecondary,
                            onClick = { onUpdateFilter { it.copy(selectedCategory = null) } },
                            testTag = "merge_pcat_all"
                        )
                        result.availableCategories.forEach { cat ->
                            QuickStudioChip(
                                label = cat,
                                color = if (filter.selectedCategory == cat) theme.accent else theme.textSecondary,
                                onClick = { onUpdateFilter { it.copy(selectedCategory = cat) } },
                                testTag = "merge_pcat_$cat"
                            )
                        }
                    }
                }
                if (s.fileContributions.size > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        QuickStudioChip(
                            label = "All Sources",
                            color = if (filter.selectedSourceFileName == null) theme.accent else theme.textSecondary,
                            onClick = { onUpdateFilter { it.copy(selectedSourceFileName = null) } },
                            testTag = "merge_psrc_all"
                        )
                        s.fileContributions.forEach { fc ->
                            QuickStudioChip(
                                label = fc.fileName,
                                color = if (filter.selectedSourceFileName == fc.fileName) theme.infoColor else theme.textSecondary,
                                onClick = { onUpdateFilter { it.copy(selectedSourceFileName = fc.fileName) } },
                                testTag = "merge_psrc_${fc.fileId}"
                            )
                        }
                    }
                }
            }
        }

        // Expandable Flag Preview Entries
        Text(
            text = "Showing ${minOf(visibleLimit, filteredEntries.size)} of ${filteredEntries.size} entries",
            color = theme.textSecondary,
            fontSize = theme.scaledSp(11.5f)
        )

        filteredEntries.take(visibleLimit).forEach { entry ->
            val isExpanded = expandedKeys.contains(entry.reliableKey)
            val badgeColor = when (entry.status) {
                BackupMergePreviewStatus.NEW -> theme.successColor
                BackupMergePreviewStatus.UPDATED -> theme.infoColor
                BackupMergePreviewStatus.CONFLICTING -> theme.warningColor
                BackupMergePreviewStatus.EXCLUDED -> theme.errorColor
                BackupMergePreviewStatus.UNCHANGED -> theme.textSecondary
            }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
                colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
                shape = RoundedCornerShape(theme.cardRadius)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                expandedKeys = if (isExpanded) expandedKeys - entry.reliableKey else expandedKeys + entry.reliableKey
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${entry.name}${if (entry.code.isNotBlank()) " (${entry.code})" else ""}",
                                color = theme.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = theme.scaledSp(13f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${entry.category} • ${entry.subFlags.size} SubFlags • ${entry.sourceFileNames.joinToString(", ")}",
                                color = theme.textSecondary,
                                fontSize = theme.scaledSp(11f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        StatusPill(text = entry.status.label, color = badgeColor)
                        IconButton(
                            onClick = {
                                val text = buildString {
                                    appendLine("${entry.rawBackupKey} [${entry.category}] (${entry.status.label})")
                                    entry.subFlags.forEach { sf ->
                                        appendLine("  ${sf.code.ifBlank { "-" }}:${sf.name} = ${sf.displayValue} (${sf.valueType.label})")
                                    }
                                }.trimEnd()
                                onCopyEntry(entry.name, text)
                            }
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy entry", tint = theme.accent, modifier = Modifier.size(16.dp))
                        }
                        Icon(
                            imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = theme.textTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    if (isExpanded && entry.subFlags.isNotEmpty()) {
                        HorizontalDivider(color = theme.border)
                        entry.subFlags.forEach { sf ->
                            val sc = when (sf.status) {
                                BackupMergePreviewStatus.NEW -> theme.successColor
                                BackupMergePreviewStatus.UPDATED -> theme.infoColor
                                BackupMergePreviewStatus.CONFLICTING -> theme.warningColor
                                BackupMergePreviewStatus.EXCLUDED -> theme.errorColor
                                BackupMergePreviewStatus.UNCHANGED -> theme.textSecondary
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${sf.code.ifBlank { "" }}${if (sf.code.isNotBlank()) ":" else ""}${sf.name}",
                                        color = theme.textPrimary,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = theme.scaledSp(11.5f),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "${sf.displayValue} [${sf.valueType.label}]",
                                        color = sc,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = theme.scaledSp(11f)
                                    )
                                }
                                if (sf.rawComparisonValues.size > 1) {
                                    Text(
                                        text = "Compare: " + sf.rawComparisonValues.entries.joinToString(" | ") { "${it.key}=${it.value}" },
                                        color = theme.textTertiary,
                                        fontSize = theme.scaledSp(10.5f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (filteredEntries.size > visibleLimit) {
            OutlinedButton(
                onClick = { visibleLimit += 40 },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Show more (${filteredEntries.size - visibleLimit} remaining)", color = theme.accent)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BackupMergeExportSection(
    result: BackupMergeResult?,
    metadata: BackupMergeExportMetadata,
    validationReport: BackupOutputValidationReport?,
    history: List<BackupMergeHistoryRecord>,
    onUpdateMetadata: ((BackupMergeExportMetadata) -> BackupMergeExportMetadata) -> Unit,
    onValidateOutput: () -> Unit,
    onSaveOutput: (String) -> Unit,
    onCopyOutput: () -> Unit,
    onShareOutput: () -> Unit,
    onReopenHistory: (BackupMergeHistoryRecord) -> Unit,
    onDeleteHistory: (String) -> Unit
) {
    val theme = LocalMetaTheme.current

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Output Format & Metadata Card (User ALWAYS explicitly chooses JSON or iBackup)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(theme.cardBorderWidth, theme.accentBorder, RoundedCornerShape(theme.cardRadius)),
            colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
            shape = RoundedCornerShape(theme.cardRadius)
        ) {
            Column(modifier = Modifier.padding(theme.cardPadding), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "OUTPUT FORMAT (USER SELECTED)",
                    color = theme.accent,
                    fontFamily = theme.fontCategoryHeader,
                    fontSize = theme.scaledSp(11f),
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BackupOutputFormat.entries.forEach { fmt ->
                        val selected = metadata.outputFormat == fmt
                        QuickStudioChip(
                            label = "Export as ${fmt.label} (.${fmt.extension})",
                            color = if (selected) theme.accent else theme.textSecondary,
                            onClick = { onUpdateMetadata { it.copy(outputFormat = fmt) } },
                            testTag = "merge_output_format_${fmt.name}"
                        )
                    }
                }

                val finalFileName = remember(metadata.outputFileName, metadata.outputFormat) {
                    BackupMergeEngine.buildSafeOutputFileName(metadata.outputFileName, metadata.outputFormat)
                }
                OutlinedTextField(
                    value = metadata.outputFileName,
                    onValueChange = { name -> onUpdateMetadata { it.copy(outputFileName = name) } },
                    label = { Text("Output Filename") },
                    supportingText = { Text("Will save as: $finalFileName") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("merge_output_filename_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Pretty-print formatted JSON", color = theme.textPrimary, fontSize = theme.scaledSp(12.5f))
                    Switch(
                        checked = metadata.prettyPrint,
                        onCheckedChange = { checked -> onUpdateMetadata { it.copy(prettyPrint = checked) } }
                    )
                }

                if (metadata.outputFormat == BackupOutputFormat.IBACKUP) {
                    HorizontalDivider(color = theme.border)
                    Text(
                        text = "iBackup Metadata (optional — missing IDs/hashes are never fabricated)",
                        color = theme.textSecondary,
                        fontSize = theme.scaledSp(11.5f),
                        fontWeight = FontWeight.Medium
                    )
                    OutlinedTextField(
                        value = metadata.name,
                        onValueChange = { v -> onUpdateMetadata { it.copy(name = v) } },
                        label = { Text("Backup Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = metadata.version,
                        onValueChange = { v -> onUpdateMetadata { it.copy(version = v) } },
                        label = { Text("Version (leave blank if unknown)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = metadata.author,
                        onValueChange = { v -> onUpdateMetadata { it.copy(author = v) } },
                        label = { Text("Author (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = metadata.changelog,
                        onValueChange = { v -> onUpdateMetadata { it.copy(changelog = v) } },
                        label = { Text("Changelog / Notes (optional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (result != null) {
                    HorizontalDivider(color = theme.border)
                    Text(
                        text = "Final Stats: ${result.stats.uniqueUniversal} Universal Flags • ${result.stats.uniqueSubFlags} SubFlags • ${result.stats.unresolvedConflicts} Unresolved Conflicts",
                        color = if (result.stats.unresolvedConflicts > 0) theme.warningColor else theme.successColor,
                        fontSize = theme.scaledSp(12f),
                        fontWeight = FontWeight.SemiBold
                    )
                }

                validationReport?.let { rep ->
                    Text(
                        text = if (rep.isValid) {
                            "✓ Verified ${rep.format.label}: ${rep.universalFlagCount} flags, ${rep.subFlagCount} subflags, ${MetaToolsSharedUtils.formatBytes(rep.byteSize)}" +
                                if (rep.hasQeOverrides) " • _qe_overrides_ OK" else ""
                        } else {
                            "✕ Validation failed: ${rep.errors.joinToString("; ")}"
                        },
                        color = if (rep.isValid) theme.successColor else theme.errorColor,
                        fontSize = theme.scaledSp(11.5f),
                        fontWeight = FontWeight.SemiBold
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onSaveOutput(finalFileName) },
                        enabled = result != null,
                        colors = theme.primaryButtonColors(),
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier.testTag("merge_save_output_btn")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save .${metadata.outputFormat.extension}", fontFamily = theme.fontButton, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onValidateOutput,
                        enabled = result != null,
                        border = BorderStroke(1.dp, theme.border),
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier.testTag("merge_validate_output_btn")
                    ) {
                        Icon(Icons.Default.Verified, contentDescription = null, modifier = Modifier.size(17.dp), tint = theme.successColor)
                        Spacer(Modifier.width(4.dp))
                        Text("Validate", color = theme.successColor)
                    }
                    OutlinedButton(
                        onClick = onCopyOutput,
                        enabled = result != null,
                        border = BorderStroke(1.dp, theme.border),
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier.testTag("merge_copy_output_btn")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(17.dp), tint = theme.infoColor)
                        Spacer(Modifier.width(4.dp))
                        Text("Copy", color = theme.infoColor)
                    }
                    OutlinedButton(
                        onClick = onShareOutput,
                        enabled = result != null,
                        border = BorderStroke(1.dp, theme.border),
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier.testTag("merge_share_output_btn")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(17.dp), tint = theme.accent)
                        Spacer(Modifier.width(4.dp))
                        Text("Share", color = theme.accent)
                    }
                }
            }
        }

        // Merge History Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
            colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
            shape = RoundedCornerShape(theme.cardRadius)
        ) {
            Column(modifier = Modifier.padding(theme.cardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.History, contentDescription = null, tint = theme.accent, modifier = Modifier.size(18.dp))
                    Text(
                        text = "MERGE HISTORY (${history.size})",
                        color = theme.textTertiary,
                        fontFamily = theme.fontCategoryHeader,
                        fontSize = theme.scaledSp(11f),
                        fontWeight = FontWeight.Bold
                    )
                }
                if (history.isEmpty()) {
                    Text("No saved merges yet. Export a merged backup to record history.", color = theme.textSecondary, fontSize = theme.scaledSp(12f))
                } else {
                    history.take(20).forEach { rec ->
                        val dateText = remember(rec.timestamp) {
                            SimpleDateFormat("MMM d, yyyy HH:mm", Locale.US).format(Date(rec.timestamp))
                        }
                        HorizontalDivider(color = theme.border)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rec.outputFileName, color = theme.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = theme.scaledSp(12.5f))
                                Text(
                                    text = "$dateText • ${rec.strategyLabel} • ${rec.outputFormat.label}",
                                    color = theme.textSecondary,
                                    fontSize = theme.scaledSp(11f)
                                )
                                Text(
                                    text = "${rec.sourceFileNames.size} source(s) • ${rec.resultSummary}",
                                    color = theme.textTertiary,
                                    fontSize = theme.scaledSp(10.5f)
                                )
                            }
                            TextButton(onClick = { onReopenHistory(rec) }) {
                                Text("Reopen", color = theme.accent)
                            }
                            IconButton(onClick = { onDeleteHistory(rec.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete history entry", tint = theme.errorColor, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
