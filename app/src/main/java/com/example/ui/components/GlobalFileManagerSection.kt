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
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FileCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ClipboardWriteResult
import com.example.data.DuplicateFileGroup
import com.example.data.FileSizeFilter
import com.example.data.GlobalFileManagerEngine
import com.example.data.ManagedFileCategory
import com.example.data.ManagedFileItem
import com.example.data.MetaToolsSharedUtils
import com.example.data.SafeClipboardHelper
import com.example.data.StorageDashboardBreakdown
import com.example.model.ChangelogCompareResult
import com.example.ui.components.flags.QuickStudioChip
import com.example.ui.components.flags.StatusPill
import com.example.ui.theme.LocalMetaTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GlobalFileManagerSection(
    onShareFileUri: (android.net.Uri, String, String) -> Unit,
    onShareBatchText: (String, String) -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    val scope = rememberCoroutineScope()

    var allFiles by remember { mutableStateOf<List<ManagedFileItem>>(emptyList()) }
    var duplicates by remember { mutableStateOf<List<DuplicateFileGroup>>(emptyList()) }
    var breakdown by remember { mutableStateOf<StorageDashboardBreakdown?>(null) }
    var isScanning by remember { mutableStateOf(false) }

    var searchQuery by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf(ManagedFileCategory.ALL) }
    var sizeFilter by remember { mutableStateOf(FileSizeFilter.ANY) }
    var duplicatesOnly by remember { mutableStateOf(false) }
    var selectedPaths by remember { mutableStateOf<Set<String>>(emptySet()) }
    var comparePairPaths by remember { mutableStateOf<List<String>>(emptyList()) }
    var compareDiff by remember { mutableStateOf<ChangelogCompareResult?>(null) }
    var visibleLimit by remember { mutableStateOf(20) }

    fun rescan() {
        scope.launch {
            isScanning = true
            val (scanned, dups, stats) = withContext(Dispatchers.IO) {
                val list = GlobalFileManagerEngine.scanManagedFiles(context)
                Triple(
                    list,
                    GlobalFileManagerEngine.detectDuplicates(list),
                    GlobalFileManagerEngine.computeDashboardBreakdown(list)
                )
            }
            allFiles = scanned
            duplicates = dups
            breakdown = stats
            selectedPaths = selectedPaths.intersect(scanned.mapTo(HashSet()) { it.absolutePath })
            isScanning = false
        }
    }

    LaunchedEffect(Unit) {
        rescan()
    }

    val filteredFiles = remember(allFiles, searchQuery, categoryFilter, sizeFilter, duplicatesOnly) {
        GlobalFileManagerEngine.filterFiles(
            files = allFiles,
            query = searchQuery,
            category = categoryFilter,
            sizeFilter = sizeFilter,
            duplicatesOnly = duplicatesOnly
        )
    }
    val selectedItems = remember(allFiles, selectedPaths) {
        allFiles.filter { selectedPaths.contains(it.absolutePath) }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
            .testTag("global_file_manager_section"),
        colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
        shape = RoundedCornerShape(theme.cardRadius)
    ) {
        Column(
            modifier = Modifier.padding(theme.cardPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "GLOBAL FILE MANAGER & INTEGRITY",
                        color = theme.accent,
                        fontFamily = theme.fontCategoryHeader,
                        fontSize = theme.scaledSp(11.5f),
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )
                    Text(
                        text = "Mappings, Backups, Changelogs, SHA-256 checksums, duplicates & 2-file compare",
                        color = theme.textSecondary,
                        fontSize = theme.scaledSp(11f)
                    )
                }
                IconButton(
                    onClick = { rescan() },
                    modifier = Modifier.testTag("button_rescan_global_files")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Rescan files", tint = theme.accent)
                }
            }

            // Storage Usage Dashboard
            breakdown?.let { stats ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(theme.background)
                        .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${stats.totalFilesCount} files • ${MetaToolsSharedUtils.formatBytes(stats.totalBytes)}",
                            color = theme.textPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = theme.scaledSp(12f),
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (stats.duplicateGroupsCount > 0) {
                                StatusPill(
                                    text = "${stats.duplicateGroupsCount} Dup Groups",
                                    color = theme.warningColor
                                )
                            }
                            if (stats.invalidFilesCount > 0) {
                                StatusPill(
                                    text = "${stats.invalidFilesCount} Invalid",
                                    color = theme.errorColor
                                )
                            }
                        }
                    }
                    stats.byCategoryBytes.entries
                        .filter { it.value > 0L }
                        .forEach { (cat, bytes) ->
                            val frac = if (stats.totalBytes > 0L) (bytes.toFloat() / stats.totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(cat.label, color = theme.textSecondary, fontSize = theme.scaledSp(10.5f))
                                    Text(MetaToolsSharedUtils.formatBytes(bytes), color = theme.textPrimary, fontFamily = FontFamily.Monospace, fontSize = theme.scaledSp(10.5f))
                                }
                                LinearProgressIndicator(
                                    progress = { frac },
                                    color = theme.accent,
                                    trackColor = theme.progressTrack,
                                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp))
                                )
                            }
                        }
                }
            }

            // Search & Category/Size/Duplicate Filters
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search file name, folder, or SHA-256...", fontSize = theme.scaledSp(11.5f)) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp)) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search", modifier = Modifier.size(16.dp))
                        }
                    }
                },
                singleLine = true,
                colors = theme.outlinedFieldColors(theme.inputBackground),
                shape = RoundedCornerShape(theme.searchRadius),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_global_file_search")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ManagedFileCategory.entries.forEach { cat ->
                    val sel = categoryFilter == cat
                    QuickStudioChip(
                        label = cat.label,
                        color = if (sel) theme.accent else theme.textSecondary,
                        onClick = { categoryFilter = cat },
                        testTag = "file_cat_${cat.name.lowercase()}"
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FileSizeFilter.entries.forEach { sf ->
                    val sel = sizeFilter == sf
                    QuickStudioChip(
                        label = sf.label,
                        color = if (sel) theme.infoColor else theme.textSecondary,
                        onClick = { sizeFilter = sf },
                        testTag = "file_size_${sf.name}"
                    )
                }
                QuickStudioChip(
                    label = if (duplicatesOnly) "Duplicates Only ✓" else "Duplicates Only",
                    color = if (duplicatesOnly) theme.warningColor else theme.textSecondary,
                    onClick = { duplicatesOnly = !duplicatesOnly },
                    testTag = "file_filter_duplicates"
                )
            }

            // Batch Actions & Compare Bar
            if (selectedItems.isNotEmpty() || comparePairPaths.size == 2) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(theme.accentContainer)
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (selectedItems.isNotEmpty()) {
                        QuickStudioChip(
                            label = "Batch Export (${selectedItems.size})",
                            color = theme.infoColor,
                            onClick = {
                                scope.launch {
                                    val manifest = withContext(Dispatchers.IO) {
                                        GlobalFileManagerEngine.buildBatchExportSummaryText(selectedItems)
                                    }
                                    onShareBatchText(manifest, "MetaTools File Manifest (${selectedItems.size})")
                                }
                            },
                            testTag = "button_batch_export_files"
                        )
                        QuickStudioChip(
                            label = "Batch Delete (${selectedItems.count { it.canSafelyDelete }})",
                            color = theme.errorColor,
                            onClick = {
                                scope.launch {
                                    val count = withContext(Dispatchers.IO) {
                                        GlobalFileManagerEngine.batchDeleteFiles(selectedItems)
                                    }
                                    selectedPaths = emptySet()
                                    rescan()
                                    onToast("Deleted $count file(s)")
                                }
                            },
                            testTag = "button_batch_delete_files"
                        )
                        QuickStudioChip(
                            label = "Clear Selection",
                            color = theme.textSecondary,
                            onClick = { selectedPaths = emptySet() },
                            testTag = "file_clear_selection"
                        )
                    }
                    if (comparePairPaths.size == 2) {
                        val fA = allFiles.firstOrNull { it.absolutePath == comparePairPaths[0] }
                        val fB = allFiles.firstOrNull { it.absolutePath == comparePairPaths[1] }
                        if (fA != null && fB != null) {
                            QuickStudioChip(
                                label = "Compare 2 Files",
                                color = theme.accent,
                                onClick = {
                                    scope.launch {
                                        compareDiff = withContext(Dispatchers.IO) {
                                            GlobalFileManagerEngine.compareTwoFiles(fA, fB)
                                        }
                                    }
                                },
                                testTag = "button_compare_two_files"
                            )
                        }
                    }
                }
            }

            if (compareDiff != null) {
                val d = compareDiff!!
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(theme.background)
                        .border(1.dp, theme.infoColor, RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${d.leftTitle} vs ${d.rightTitle} (+${d.addedLinesCount} / -${d.removedLinesCount})",
                            color = theme.infoColor,
                            fontSize = theme.scaledSp(11.5f),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { compareDiff = null; comparePairPaths = emptyList() }) {
                            Text("Close", fontSize = theme.scaledSp(11f), color = theme.textSecondary)
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 180.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        d.lines.take(80).forEach { line ->
                            val c = when (line.kind) {
                                "ADDED" -> theme.successColor
                                "REMOVED" -> theme.errorColor
                                else -> theme.textTertiary
                            }
                            val p = when (line.kind) {
                                "ADDED" -> "+ "
                                "REMOVED" -> "- "
                                else -> "  "
                            }
                            Text(p + line.text, color = c, fontFamily = FontFamily.Monospace, fontSize = theme.scaledSp(10.5f))
                        }
                    }
                }
            }

            if (duplicates.isNotEmpty()) {
                Text(
                    text = "DUPLICATE GROUPS (${duplicates.size} • ${MetaToolsSharedUtils.formatBytes(breakdown?.duplicateReclaimableBytes ?: 0L)} reclaimable)",
                    color = theme.warningColor,
                    fontSize = theme.scaledSp(10.5f),
                    fontWeight = FontWeight.Bold
                )
            }

            if (isScanning) {
                Text("Scanning internal files...", color = theme.textSecondary, fontSize = theme.scaledSp(12f))
            } else if (filteredFiles.isEmpty()) {
                Text("No managed files match current filters.", color = theme.textSecondary, fontSize = theme.scaledSp(12f))
            } else {
                filteredFiles.take(visibleLimit).forEach { item ->
                    val isSel = selectedPaths.contains(item.absolutePath)
                    val isCmp = comparePairPaths.contains(item.absolutePath)
                    val dateStr = remember(item.lastModified) {
                        SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(item.lastModified))
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSel) theme.accentContainer else theme.background)
                            .border(
                                1.dp,
                                when {
                                    isSel -> theme.accent
                                    !item.isIntegrityValid -> theme.errorColor
                                    item.duplicateGroupId != null -> theme.warningColor.copy(alpha = 0.6f)
                                    else -> theme.border
                                },
                                RoundedCornerShape(8.dp)
                            )
                            .padding(9.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    selectedPaths = if (isSel) selectedPaths - item.absolutePath else selectedPaths + item.absolutePath
                                }
                            ) {
                                Icon(
                                    imageVector = if (isSel) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                    contentDescription = "Select ${item.name}",
                                    tint = if (isSel) theme.accent else theme.textSecondary
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    color = theme.textPrimary,
                                    fontSize = theme.scaledSp(12.5f),
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${item.directoryLabel} • ${MetaToolsSharedUtils.formatBytes(item.sizeBytes)} • $dateStr",
                                    color = theme.textSecondary,
                                    fontSize = theme.scaledSp(10.5f)
                                )
                                Text(
                                    text = "SHA-256: ${item.sha256.take(16)}… • ${item.integrityNote}",
                                    color = if (item.isIntegrityValid) theme.successColor else theme.errorColor,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = theme.scaledSp(10f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (item.duplicateGroupId != null) {
                                StatusPill(text = "DUP", color = theme.warningColor)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            QuickStudioChip(
                                label = "Copy SHA",
                                color = theme.infoColor,
                                onClick = {
                                    when (val r = SafeClipboardHelper.copyToClipboard(context, item.name, item.sha256)) {
                                        is ClipboardWriteResult.Success -> onToast("Copied SHA-256")
                                        is ClipboardWriteResult.TooLarge -> onToast(r.message)
                                        is ClipboardWriteResult.Error -> onToast(r.message)
                                    }
                                },
                                testTag = "file_copy_sha_${item.name}"
                            )
                            QuickStudioChip(
                                label = if (isCmp) "Compare ✓" else "Compare",
                                color = if (isCmp) theme.accent else theme.textSecondary,
                                onClick = {
                                    comparePairPaths = if (isCmp) {
                                        comparePairPaths - item.absolutePath
                                    } else {
                                        (comparePairPaths + item.absolutePath).takeLast(2)
                                    }
                                },
                                testTag = "file_compare_${item.name}"
                            )
                            QuickStudioChip(
                                label = "Share",
                                color = theme.accent,
                                onClick = {
                                    scope.launch {
                                        val uri = withContext(Dispatchers.IO) {
                                            GlobalFileManagerEngine.createShareUriForFile(context, item)
                                        }
                                        if (uri != null) {
                                            val mime = if (item.extension == "json") "application/json" else "text/plain"
                                            onShareFileUri(uri, mime, "Share ${item.name}")
                                        } else {
                                            onToast("Unable to share ${item.name}")
                                        }
                                    }
                                },
                                testTag = "file_share_${item.name}"
                            )
                        }
                    }
                }

                if (filteredFiles.size > visibleLimit) {
                    OutlinedButton(
                        onClick = { visibleLimit += 20 },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Show more files (${filteredFiles.size - visibleLimit} remaining)", color = theme.accent)
                    }
                }
            }
        }
    }
}
