package com.example.ui.components

import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.MetaToolsSharedUtils
import com.example.model.*
import com.example.ui.components.flags.QuickStudioChip
import com.example.ui.components.flags.StatusPill
import com.example.ui.theme.LocalMetaTheme
import com.example.ui.theme.ScreenThemeScope
import com.example.viewmodel.MetaToolsViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class MergeDialogTab(val label: String) {
    MERGE("Merge"),
    CATEGORIES("Categories"),
    HISTORY("History & Snapshots")
}

@Composable
fun MergeMappingDialog(
    viewModel: MetaToolsViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val preview by viewModel.mergePreviewReport.collectAsStateWithLifecycle()
    val mergeMode by viewModel.mergeMode.collectAsStateWithLifecycle()
    val conflictRes by viewModel.mergeConflictResolution.collectAsStateWithLifecycle()
    val searchQuery by viewModel.mergeSearchQuery.collectAsStateWithLifecycle()
    val diffFilter by viewModel.mergeDiffFilter.collectAsStateWithLifecycle()
    val categoryFilter by viewModel.mergeCategoryFilter.collectAsStateWithLifecycle()
    val isMerging by viewModel.isMergingMapping.collectAsStateWithLifecycle()
    val lastResult by viewModel.lastMergeResult.collectAsStateWithLifecycle()
    val mergeHistory by viewModel.mergeHistory.collectAsStateWithLifecycle()
    val mergeSnapshots by viewModel.mergeSnapshots.collectAsStateWithLifecycle()
    val activeSource by viewModel.mappingSource.collectAsStateWithLifecycle()
    val isMergedActive by viewModel.isMergedMappingActive.collectAsStateWithLifecycle()

    val safPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val name = queryMergeUriDisplayName(context, uri) ?: "incoming_mapping.json"
            viewModel.inspectMergeMappingFromUri(uri, name)
        }
    }

    var activeTab by remember { mutableStateOf(MergeDialogTab.MERGE) }
    var pastedJson by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ScreenThemeScope(AppScreenTarget.DIALOGS) {
            val theme = LocalMetaTheme.current
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(theme.background.copy(alpha = 0.76f))
                    .padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.94f)
                        .clip(RoundedCornerShape(theme.dialogRadius))
                        .background(theme.dialog)
                        .border(1.dp, theme.border, RoundedCornerShape(theme.dialogRadius))
                        .padding(14.dp)
                        .testTag("merge_mapping_dialog")
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(
                                    imageVector = Icons.Default.MergeType,
                                    contentDescription = null,
                                    tint = theme.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Merge Mapping",
                                    color = theme.textPrimary,
                                    fontFamily = theme.fontHeading,
                                    fontSize = theme.scaledSp(16.5f),
                                    fontWeight = FontWeight.Bold
                                )
                                if (isMergedActive) {
                                    StatusPill(text = "MERGED", color = theme.infoColor)
                                }
                            }
                            Text(
                                text = "Base: ${activeSource?.name ?: "Askxtylishh.json"} (${activeSource?.totalFlags ?: 0}U / ${activeSource?.totalSubFlags ?: 0}S)",
                                color = theme.textSecondary,
                                fontSize = theme.scaledSp(11.5f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("merge_dialog_close_btn")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close Merge Mapping", tint = theme.textPrimary)
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Dialog Tab Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MergeDialogTab.entries.forEach { tab ->
                            val badge = when (tab) {
                                MergeDialogTab.MERGE -> if (preview != null) "Ready" else null
                                MergeDialogTab.CATEGORIES -> preview?.categoryBreakdown?.size?.takeIf { it > 0 }?.toString()
                                MergeDialogTab.HISTORY -> (mergeSnapshots.size).takeIf { it > 0 }?.toString()
                            }
                            val label = if (badge != null) "${tab.label} ($badge)" else tab.label
                            QuickStudioChip(
                                label = label,
                                color = if (activeTab == tab) theme.accent else theme.textSecondary,
                                onClick = { activeTab = tab },
                                testTag = "merge_tab_${tab.name}"
                            )
                        }
                    }

                    if (isMerging) {
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            color = theme.progressActive,
                            trackColor = theme.progressTrack,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // Success / Result Banner
                    lastResult?.let { res ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (res.success) theme.successColor.copy(alpha = 0.14f) else theme.errorContainer)
                                .border(
                                    1.dp,
                                    if (res.success) theme.successColor else theme.errorColor,
                                    RoundedCornerShape(10.dp)
                                )
                                .padding(10.dp)
                                .testTag("merge_result_banner")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = res.message,
                                    color = if (res.success) theme.successColor else theme.errorColor,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = theme.scaledSp(13f),
                                    modifier = Modifier.weight(1f)
                                )
                                if (res.success && !res.snapshotId.isNullOrBlank()) {
                                    TextButton(
                                        onClick = { viewModel.restorePreMergeSnapshot(res.snapshotId) },
                                        modifier = Modifier.testTag("merge_banner_undo_btn")
                                    ) {
                                        Text("Restore Snapshot", color = theme.warningColor, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(11f))
                                    }
                                }
                            }
                            if (res.success) {
                                Text(
                                    text = "+${res.addedUniversalsCount} Universals, +${res.addedSubFlagsCount} Sub-Flags • Updated ${res.updatedCount} • Preserved ${res.preservedCount} • Total ${res.mergedUniversalCount}U/${res.mergedSubFlagCount}S",
                                    color = theme.textPrimary,
                                    fontSize = theme.scaledSp(11f)
                                )
                                if (res.verificationSha256.isNotBlank()) {
                                    Text(
                                        text = "Verified SHA-256: ${res.verificationSha256.take(18)}...",
                                        color = theme.textSecondary,
                                        fontFamily = theme.fontFlagCode,
                                        fontSize = theme.scaledSp(10.5f)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    when (activeTab) {
                        MergeDialogTab.MERGE -> {
                            MergeWorkspaceContent(
                                preview = preview,
                                mergeMode = mergeMode,
                                conflictRes = conflictRes,
                                searchQuery = searchQuery,
                                diffFilter = diffFilter,
                                categoryFilter = categoryFilter,
                                isMerging = isMerging,
                                pastedJson = pastedJson,
                                onPastedJsonChange = { pastedJson = it },
                                onPickSafFile = { safPicker.launch(arrayOf("application/json", "text/*", "*/*")) },
                                onLoadClipboard = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    val clip = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                                    if (clip.isBlank()) {
                                        viewModel.inspectMergeMappingFromText("", "Clipboard")
                                    } else {
                                        pastedJson = clip
                                        viewModel.inspectMergeMappingFromText(clip, "Clipboard Mapping")
                                    }
                                },
                                onInspectPasted = { viewModel.inspectMergeMappingFromText(pastedJson, "Pasted Mapping") },
                                onClearPreview = { viewModel.clearMergePreview() },
                                onSetMode = { viewModel.setMergeMode(it) },
                                onSetConflictResolution = { viewModel.setMergeConflictResolution(it) },
                                onSearchQueryChange = { viewModel.setMergeSearchQuery(it) },
                                onDiffFilterChange = { viewModel.setMergeDiffFilter(it) },
                                onCategoryFilterChange = { viewModel.setMergeCategoryFilter(it) },
                                onToggleEntry = { viewModel.toggleMergePreviewEntry(it) },
                                onSelectAllVisible = { select ->
                                    viewModel.selectMergeEntries(diffFilter, categoryFilter, select)
                                },
                                onExecuteMerge = { viewModel.executeMergeMapping() },
                                onSharePreviewReport = { rep ->
                                    val txt = buildMergeSummaryReportText(rep, lastResult)
                                    viewModel.shareText(txt, "MetaTools Merge Report")
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        MergeDialogTab.CATEGORIES -> {
                            MergeCategoryBreakdownTab(
                                breakdown = preview?.categoryBreakdown.orEmpty(),
                                onSelectCategory = { cat ->
                                    viewModel.setMergeCategoryFilter(cat)
                                    activeTab = MergeDialogTab.MERGE
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        MergeDialogTab.HISTORY -> {
                            MergeHistoryAndSnapshotsTab(
                                history = mergeHistory,
                                snapshots = mergeSnapshots,
                                onRestoreSnapshot = { viewModel.restorePreMergeSnapshot(it) },
                                onClearAll = { viewModel.clearMergeSnapshotsAndHistory() },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MergeWorkspaceContent(
    preview: MergePreviewReport?,
    mergeMode: MergeExecutionMode,
    conflictRes: MergeConflictResolution,
    searchQuery: String,
    diffFilter: MergeDiffKind?,
    categoryFilter: String?,
    isMerging: Boolean,
    pastedJson: String,
    onPastedJsonChange: (String) -> Unit,
    onPickSafFile: () -> Unit,
    onLoadClipboard: () -> Unit,
    onInspectPasted: () -> Unit,
    onClearPreview: () -> Unit,
    onSetMode: (MergeExecutionMode) -> Unit,
    onSetConflictResolution: (MergeConflictResolution) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onDiffFilterChange: (MergeDiffKind?) -> Unit,
    onCategoryFilterChange: (String?) -> Unit,
    onToggleEntry: (String) -> Unit,
    onSelectAllVisible: (Boolean) -> Unit,
    onExecuteMerge: () -> Unit,
    onSharePreviewReport: (MergePreviewReport) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current

    Column(modifier = modifier.fillMaxWidth()) {
        // Source Selection Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onPickSafFile,
                enabled = !isMerging,
                colors = theme.primaryButtonColors(),
                shape = RoundedCornerShape(theme.buttonRadius),
                modifier = Modifier
                    .weight(1f)
                    .testTag("merge_pick_file_btn")
            ) {
                Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Select Mapping File", fontSize = theme.scaledSp(12f), maxLines = 1)
            }
            OutlinedButton(
                onClick = onLoadClipboard,
                enabled = !isMerging,
                shape = RoundedCornerShape(theme.buttonRadius),
                modifier = Modifier
                    .weight(1f)
                    .testTag("merge_paste_clipboard_btn")
            ) {
                Icon(Icons.Default.ContentPaste, contentDescription = null, tint = theme.accent, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Paste Clipboard", color = theme.textPrimary, fontSize = theme.scaledSp(12f), maxLines = 1)
            }
        }

        if (preview == null) {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = pastedJson,
                onValueChange = onPastedJsonChange,
                label = { Text("Or paste JSON mapping (Colon Array, Structured, or Keyed Map)") },
                minLines = 6,
                maxLines = 11,
                colors = theme.outlinedFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("merge_raw_input")
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = onInspectPasted,
                enabled = pastedJson.isNotBlank() && !isMerging,
                colors = theme.primaryButtonColors(),
                shape = RoundedCornerShape(theme.buttonRadius),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("merge_inspect_raw_btn")
            ) {
                Text("Analyze & Preview Diff", fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(theme.card)
                    .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text("Safe Transactional Merge Guarantees", color = theme.accent, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(11.5f))
                Text("• Supports Built-in and Custom active mappings as merge base", color = theme.textSecondary, fontSize = theme.scaledSp(11f))
                Text("• Pre-merge snapshot created automatically with SHA-256 verification", color = theme.textSecondary, fontSize = theme.scaledSp(11f))
                Text("• User backup values & flag toggle states are never modified", color = theme.textSecondary, fontSize = theme.scaledSp(11f))
            }
            return
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Incoming Validation & Summary Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(theme.card)
                .border(1.dp, if (preview.isValid) theme.border else theme.errorColor, RoundedCornerShape(10.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = preview.incomingSourceName,
                    color = theme.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = theme.scaledSp(13f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                StatusPill(text = preview.incomingFormat.label, color = if (preview.isValid) theme.accent else theme.errorColor)
            }
            if (!preview.isValid) {
                Text(
                    text = preview.validationError ?: "Invalid mapping structure",
                    color = theme.errorColor,
                    fontSize = theme.scaledSp(11.5f),
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag("merge_validation_error_text")
                )
            } else {
                Text(
                    text = "${MetaToolsSharedUtils.formatBytes(preview.incomingByteSize)} • ${preview.parsedIncomingUniversalCount} Universals / ${preview.parsedIncomingSubFlagCount} Sub-Flags",
                    color = theme.textSecondary,
                    fontSize = theme.scaledSp(11f)
                )
            }
            if (preview.lineIssues.isNotEmpty()) {
                Text(
                    text = "Issues (${preview.lineIssues.size}): Line #${preview.lineIssues.first().entryIndex} — ${preview.lineIssues.first().reason}",
                    color = theme.warningColor,
                    fontSize = theme.scaledSp(11f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            // Diff summary counts strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                StatusPill(text = "+${preview.newUniversalCount} NewU", color = theme.successColor)
                StatusPill(text = "+${preview.newSubFlagCount} NewS", color = theme.successColor)
                StatusPill(text = "~${preview.updatedUniversalCount + preview.updatedSubFlagCount} Upd", color = theme.infoColor)
                StatusPill(text = "${preview.unchangedCount} Same", color = theme.textSecondary)
                if (preview.conflictCount > 0) StatusPill(text = "${preview.conflictCount} Conflict", color = theme.warningColor)
                if (preview.duplicateCount > 0) StatusPill(text = "${preview.duplicateCount} Dup", color = theme.warningColor)
                if (preview.removedOutdatedCount > 0) StatusPill(text = "${preview.removedOutdatedCount} Outdated", color = theme.errorColor)
                if (preview.invalidCount > 0) StatusPill(text = "${preview.invalidCount} Invalid", color = theme.errorColor)
            }
        }

        if (!preview.isValid) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(onClick = onClearPreview, modifier = Modifier.fillMaxWidth()) {
                Text("Clear & Pick Another File", color = theme.textPrimary)
            }
            return
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Merge Mode & Conflict Strategy Selectors
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            MergeExecutionMode.entries.forEach { m ->
                QuickStudioChip(
                    label = m.label,
                    color = if (mergeMode == m) theme.accent else theme.textSecondary,
                    onClick = { onSetMode(m) },
                    testTag = "merge_mode_${m.name}"
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            MergeConflictResolution.entries.forEach { r ->
                QuickStudioChip(
                    label = "Conflict: ${r.label}",
                    color = if (conflictRes == r) theme.infoColor else theme.textSecondary,
                    onClick = { onSetConflictResolution(r) },
                    testTag = "merge_conflict_res_${r.name}"
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Search + Diff Filter Row
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            singleLine = true,
            placeholder = { Text("Search diff by flag name, ID, sub-flag, category...") },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear search", tint = theme.textSecondary)
                    }
                }
            },
            colors = theme.outlinedFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("merge_diff_search_input")
        )

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            QuickStudioChip(
                label = "All (${preview.entries.size})",
                color = if (diffFilter == null) theme.accent else theme.textSecondary,
                onClick = { onDiffFilterChange(null) },
                testTag = "merge_filter_ALL"
            )
            MergeDiffKind.entries.forEach { kind ->
                val count = preview.entries.count { it.diffKind == kind }
                if (count > 0) {
                    QuickStudioChip(
                        label = "${kind.label} ($count)",
                        color = if (diffFilter == kind) theme.accent else theme.textSecondary,
                        onClick = { onDiffFilterChange(kind) },
                        testTag = "merge_filter_${kind.name}"
                    )
                }
            }
        }

        if (categoryFilter != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusPill(text = "Category: $categoryFilter", color = theme.infoColor)
                QuickStudioChip("Clear Category", theme.warningColor, { onCategoryFilterChange(null) }, "merge_clear_cat_btn")
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Selection controls + Selected count
        val filteredEntries = remember(preview.entries, searchQuery, diffFilter, categoryFilter) {
            val q = searchQuery.trim()
            preview.entries.filter { entry ->
                val okKind = diffFilter == null || entry.diffKind == diffFilter
                val okCat = categoryFilter == null || entry.category.equals(categoryFilter, ignoreCase = true)
                val okQ = q.isEmpty() ||
                    entry.universalCode.contains(q, ignoreCase = true) ||
                    entry.universalName.contains(q, ignoreCase = true) ||
                    (entry.subCode?.contains(q, ignoreCase = true) == true) ||
                    (entry.subName?.contains(q, ignoreCase = true) == true) ||
                    entry.category.contains(q, ignoreCase = true)
                okKind && okCat && okQ
            }
        }
        val selectedTotalCount = remember(preview.entries) { preview.entries.count { it.isSelectable && it.isSelected } }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Showing ${filteredEntries.size} • Selected: $selectedTotalCount",
                color = theme.textSecondary,
                fontSize = theme.scaledSp(11f),
                fontWeight = FontWeight.SemiBold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                QuickStudioChip("Select View", theme.successColor, { onSelectAllVisible(true) }, "merge_select_visible_btn")
                QuickStudioChip("Deselect View", theme.textSecondary, { onSelectAllVisible(false) }, "merge_deselect_visible_btn")
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Virtualized Diff Preview List
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("merge_diff_list"),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (filteredEntries.isEmpty()) {
                item {
                    Text(
                        text = "No entries match current filter.",
                        color = theme.textSecondary,
                        fontSize = theme.scaledSp(12f),
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                items(
                    items = filteredEntries.take(800),
                    key = { it.id }
                ) { entry ->
                    val pillColor = when (entry.diffKind) {
                        MergeDiffKind.NEW_UNIVERSAL, MergeDiffKind.NEW_SUBFLAG -> theme.successColor
                        MergeDiffKind.UPDATED_UNIVERSAL, MergeDiffKind.UPDATED_SUBFLAG -> theme.infoColor
                        MergeDiffKind.CONFLICT, MergeDiffKind.DUPLICATE -> theme.warningColor
                        MergeDiffKind.REMOVED_OUTDATED, MergeDiffKind.INVALID -> theme.errorColor
                        else -> theme.textSecondary
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(theme.card)
                            .border(
                                1.dp,
                                if (entry.isSelected) theme.accent.copy(alpha = 0.6f) else theme.border,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable(enabled = entry.isSelectable) { onToggleEntry(entry.id) }
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (entry.isSelectable) {
                            Checkbox(
                                checked = entry.isSelected,
                                onCheckedChange = { onToggleEntry(entry.id) },
                                colors = theme.checkboxColors(),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("merge_chk_${entry.id}")
                            )
                        } else {
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${entry.universalName} (${entry.universalCode})",
                                    color = theme.textPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = theme.scaledSp(12f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                StatusPill(text = entry.diffKind.label, color = pillColor)
                            }
                            if (!entry.subName.isNullOrBlank()) {
                                Text(
                                    text = "Sub: ${entry.subName} (${entry.subCode ?: ""})",
                                    color = theme.accent,
                                    fontFamily = theme.fontFlagCode,
                                    fontSize = theme.scaledSp(10.5f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "${entry.category} • ${entry.baseSummary} -> ${entry.incomingSummary}",
                                color = theme.textSecondary,
                                fontSize = theme.scaledSp(10.5f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Action Footer
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onClearPreview,
                shape = RoundedCornerShape(theme.buttonRadius),
                modifier = Modifier.weight(0.8f)
            ) {
                Text("Reset", color = theme.textPrimary, fontSize = theme.scaledSp(11.5f))
            }
            OutlinedButton(
                onClick = { onSharePreviewReport(preview) },
                shape = RoundedCornerShape(theme.buttonRadius),
                modifier = Modifier.weight(0.9f)
            ) {
                Icon(Icons.Default.Share, contentDescription = null, tint = theme.accent, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Report", color = theme.accent, fontSize = theme.scaledSp(11.5f))
            }
            Button(
                onClick = onExecuteMerge,
                enabled = !isMerging && selectedTotalCount > 0,
                colors = theme.primaryButtonColors(),
                shape = RoundedCornerShape(theme.buttonRadius),
                modifier = Modifier
                    .weight(1.5f)
                    .testTag("confirm_execute_merge_btn")
            ) {
                Text("Confirm & Merge ($selectedTotalCount)", fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(12f))
            }
        }
    }
}

@Composable
private fun MergeCategoryBreakdownTab(
    breakdown: List<MergeCategoryBreakdown>,
    onSelectCategory: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (breakdown.isEmpty()) {
            item {
                Text(
                    text = "Analyze an incoming mapping file first to inspect category breakdown.",
                    color = theme.textSecondary,
                    fontSize = theme.scaledSp(12f),
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            items(breakdown, key = { it.category }) { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(theme.card)
                        .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                        .clickable { onSelectCategory(row.category) }
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(row.category, color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(13f))
                        Text(
                            text = "Unchanged: ${row.unchangedCount}",
                            color = theme.textTertiary,
                            fontSize = theme.scaledSp(11f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        if (row.newCount > 0) StatusPill("+${row.newCount}", theme.successColor)
                        if (row.updatedCount > 0) StatusPill("~${row.updatedCount}", theme.infoColor)
                        if (row.conflictCount > 0) StatusPill("!${row.conflictCount}", theme.warningColor)
                        if (row.removedCount > 0) StatusPill("-${row.removedCount}", theme.errorColor)
                    }
                }
            }
        }
    }
}

@Composable
private fun MergeHistoryAndSnapshotsTab(
    history: List<MappingMergeHistoryRecord>,
    snapshots: List<MappingMergeSnapshotRecord>,
    onRestoreSnapshot: (String) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    val df = remember { SimpleDateFormat("MMM dd, HH:mm", Locale.US) }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "PRE-MERGE SNAPSHOTS (${snapshots.size})",
                    color = theme.textTertiary,
                    fontSize = theme.scaledSp(11f),
                    fontWeight = FontWeight.Bold
                )
                if (snapshots.isNotEmpty() || history.isNotEmpty()) {
                    QuickStudioChip("Clear All", theme.errorColor, onClearAll, "merge_clear_history_btn")
                }
            }
        }
        if (snapshots.isEmpty()) {
            item {
                Text(
                    text = "No pre-merge snapshots stored yet.",
                    color = theme.textSecondary,
                    fontSize = theme.scaledSp(11.5f)
                )
            }
        } else {
            items(snapshots, key = { it.id }) { snap ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(theme.card)
                        .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(snap.sourceName, color = theme.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = theme.scaledSp(12f))
                        Text(
                            text = "${df.format(Date(snap.timestamp))} • ${snap.universalCount}U / ${snap.subFlagCount}S",
                            color = theme.textSecondary,
                            fontSize = theme.scaledSp(11f)
                        )
                    }
                    OutlinedButton(
                        onClick = { onRestoreSnapshot(snap.id) },
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier.testTag("restore_snap_${snap.id}")
                    ) {
                        Text("Restore", color = theme.accent, fontSize = theme.scaledSp(11.5f))
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "MERGE AUDIT LOG (${history.size})",
                color = theme.textTertiary,
                fontSize = theme.scaledSp(11f),
                fontWeight = FontWeight.Bold
            )
        }
        items(history, key = { it.id }) { rec ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(theme.card)
                    .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                    .padding(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = "${rec.incomingSourceName} → ${rec.baseSourceName}",
                        color = theme.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = theme.scaledSp(12f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    StatusPill(text = rec.mergeMode.label, color = if (rec.success) theme.accent else theme.errorColor)
                }
                Text(
                    text = "${df.format(Date(rec.timestamp))} • +${rec.addedUniversals}U +${rec.addedSubFlags}S • Total ${rec.postMergeUniversalCount}U/${rec.postMergeSubFlagCount}S",
                    color = theme.textSecondary,
                    fontSize = theme.scaledSp(11f)
                )
            }
        }
    }
}

private fun buildMergeSummaryReportText(
    preview: MergePreviewReport,
    result: MappingMergeResult?
): String = buildString {
    appendLine("=== MetaTools Mapping Merge Report ===")
    appendLine("Base: ${preview.baseSourceName} (${preview.baseUniversalCount}U / ${preview.baseSubFlagCount}S)")
    appendLine("Incoming: ${preview.incomingSourceName} [${preview.incomingFormat.label}]")
    appendLine("Incoming SHA-256: ${preview.incomingSha256}")
    appendLine("Diff Summary: +${preview.newUniversalCount} NewU, +${preview.newSubFlagCount} NewS, ~${preview.updatedUniversalCount + preview.updatedSubFlagCount} Updated, ${preview.conflictCount} Conflicts, ${preview.duplicateCount} Duplicates, ${preview.removedOutdatedCount} Outdated, ${preview.unchangedCount} Unchanged")
    if (result != null) {
        appendLine("Result: ${result.message}")
        appendLine("Post-Merge Total: ${result.mergedUniversalCount}U / ${result.mergedSubFlagCount}S (SHA: ${result.verificationSha256})")
    }
}

private fun queryMergeUriDisplayName(context: Context, uri: Uri): String? {
    if (uri.scheme == "content") {
        runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return cursor.getString(idx)
                }
            }
        }
    }
    return uri.path?.substringAfterLast('/')
}
