package com.example.ui.screens.filemanager

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.filemanager.FileManagerCapabilityCatalog
import com.example.data.filemanager.FileManagerFormatIntelligence
import com.example.data.filemanager.FileManagerStorageEngine
import com.example.model.FmCapabilityStatus
import com.example.model.FmCategory
import com.example.model.FmConflictPolicy
import com.example.model.FmItem
import com.example.model.FmOrgRule
import com.example.model.FmPrefs
import com.example.model.FmTaskStatus
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.FmUiState

@Composable
fun FileManagerAnalyzerView(
    state: FmUiState,
    onRunAnalysis: () -> Unit,
    onCancelAnalysis: () -> Unit,
    onInspectItem: (FmItem) -> Unit,
    onDeleteReviewed: (List<FmItem>) -> Unit
) {
    val theme = LocalMetaTheme.current
    val clipboard = LocalClipboardManager.current
    val analysis = state.storageAnalysis
    var reviewSection by remember { mutableStateOf("LARGE") }
    var deleteConfirmList by remember { mutableStateOf<List<FmItem>?>(null) }

    val chartColors = listOf(
        theme.accent,
        Color(0xFF42A5F5),
        Color(0xFF66BB6A),
        Color(0xFFFFA726),
        Color(0xFFAB47BC),
        Color(0xFF26A69A),
        Color(0xFFEF5350),
        Color(0xFF8D6E63)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = theme.screenHorizontalPadding, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Storage Analysis & Cleanup", color = theme.textPrimary, fontFamily = theme.fontHeading, fontSize = theme.scaledSp(16f), fontWeight = FontWeight.Bold)
                Text("Never deletes personal files automatically. Ordinary documents are never labeled junk.", color = theme.textSecondary, fontSize = theme.scaledSp(11f))
            }
            if (state.isAnalyzing) {
                TextButton(onClick = onCancelAnalysis) { Text("Cancel", color = theme.errorColor) }
            } else {
                IconButton(onClick = onRunAnalysis, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Refresh, "Rescan storage", tint = theme.accent)
                }
            }
        }

        if (state.isAnalyzing) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CircularProgressIndicator(color = theme.accent, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Text("Scanning files & verifying SHA-256 duplicate hashes…", color = theme.textSecondary, fontSize = theme.scaledSp(12.5f))
            }
        }

        if (analysis != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(theme.cardRadius))
                    .background(theme.cardContainerColor())
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "${analysis.totalScannedFiles} files • ${analysis.totalScannedFolders} folders • ${FileManagerFormatIntelligence.formatBytes(analysis.totalScannedBytes)}",
                    color = theme.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = theme.scaledSp(13.5f)
                )
                // Horizontal stacked category distribution bar
                val total = analysis.totalScannedBytes.coerceAtLeast(1L).toFloat()
                if (analysis.breakdown.isNotEmpty()) {
                    Canvas(modifier = Modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(8.dp))) {
                        var x = 0f
                        analysis.breakdown.forEachIndexed { idx, entry ->
                            val w = (entry.totalBytes / total) * size.width
                            drawRect(color = chartColors[idx % chartColors.size], topLeft = Offset(x, 0f), size = Size(w, size.height))
                            x += w
                        }
                    }
                    analysis.breakdown.take(8).forEachIndexed { idx, entry ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(chartColors[idx % chartColors.size]))
                                Spacer(Modifier.width(8.dp))
                                Text("${entry.category.shortLabel} (${entry.fileCount})", color = theme.textPrimary, fontSize = theme.scaledSp(12f))
                            }
                            Text(FileManagerFormatIntelligence.formatBytes(entry.totalBytes), color = theme.textSecondary, fontSize = theme.scaledSp(12f))
                        }
                    }
                }
                OutlinedButton(onClick = {
                    val report = buildString {
                        appendLine("MetaTools Storage Report")
                        appendLine("Files: ${analysis.totalScannedFiles}, Folders: ${analysis.totalScannedFolders}, Total: ${FileManagerFormatIntelligence.formatBytes(analysis.totalScannedBytes)}")
                        analysis.breakdown.forEach { appendLine("- ${it.category.label}: ${it.fileCount} files, ${FileManagerFormatIntelligence.formatBytes(it.totalBytes)}") }
                        appendLine("Duplicate groups (SHA-256 verified): ${analysis.duplicateGroups.size}")
                        appendLine("Large files (>5 MB): ${analysis.largeFiles.size}")
                        appendLine("Empty folders: ${analysis.emptyFolders.size}")
                    }
                    clipboard.setText(AnnotatedString(report))
                }) { Text("Copy Storage Report") }
            }

            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = reviewSection == "LARGE", onClick = { reviewSection = "LARGE" }, label = { Text("Large (${analysis.largeFiles.size})") })
                FilterChip(selected = reviewSection == "DUPES", onClick = { reviewSection = "DUPES" }, label = { Text("Duplicates (${analysis.duplicateGroups.size})") })
                FilterChip(selected = reviewSection == "EMPTY", onClick = { reviewSection = "EMPTY" }, label = { Text("Empty (${analysis.emptyFolders.size})") })
                FilterChip(selected = reviewSection == "OLD", onClick = { reviewSection = "OLD" }, label = { Text("Old 90d+ (${analysis.oldFiles.size})") })
                FilterChip(selected = reviewSection == "NOEXT", onClick = { reviewSection = "NOEXT" }, label = { Text("No Ext (${analysis.filesWithoutExtension.size})") })
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(theme.cardRadius))
                    .background(theme.cardContainerColor())
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                when (reviewSection) {
                    "DUPES" -> {
                        if (analysis.duplicateGroups.isEmpty()) Text("No byte-identical duplicate files found.", color = theme.textSecondary)
                        else analysis.duplicateGroups.forEach { g ->
                            Text("SHA-256 ${g.sha256.take(12)}… • ${g.files.size} copies • ${FileManagerFormatIntelligence.formatBytes(g.reclaimableBytes)} reclaimable", color = theme.accent, fontWeight = FontWeight.SemiBold, fontSize = theme.scaledSp(12f))
                            g.files.forEach { f ->
                                Row(modifier = Modifier.fillMaxWidth().clickable { onInspectItem(f) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(f.name, color = theme.textPrimary, fontSize = theme.scaledSp(12.5f), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    IconButton(onClick = { deleteConfirmList = listOf(f) }, modifier = Modifier.size(48.dp)) {
                                        Icon(Icons.Default.Delete, "Review delete", tint = theme.errorColor, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            HorizontalDivider(color = theme.border.copy(alpha = 0.4f))
                        }
                    }
                    else -> {
                        val list = when (reviewSection) {
                            "LARGE" -> analysis.largeFiles
                            "EMPTY" -> analysis.emptyFolders
                            "OLD" -> analysis.oldFiles
                            else -> analysis.filesWithoutExtension
                        }
                        if (list.isEmpty()) Text("No items in this category.", color = theme.textSecondary)
                        else list.take(60).forEach { f ->
                            Row(modifier = Modifier.fillMaxWidth().clickable { onInspectItem(f) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(f.name, color = theme.textPrimary, fontSize = theme.scaledSp(13f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        if (f.isDirectory) f.pathOrUri else "${FileManagerFormatIntelligence.formatBytes(f.sizeBytes)} • ${FileManagerFormatIntelligence.formatTimestamp(f.lastModifiedMs)}",
                                        color = theme.textSecondary, fontSize = theme.scaledSp(11f), maxLines = 1, overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { deleteConfirmList = listOf(f) }, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Default.Delete, "Delete item", tint = theme.errorColor, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    deleteConfirmList?.let { items ->
        AlertDialog(
            onDismissRequest = { deleteConfirmList = null },
            containerColor = theme.surface,
            title = { Text("Confirm Cleanup", color = theme.textPrimary) },
            text = {
                Text("Move '${items.firstOrNull()?.name}' (${FileManagerFormatIntelligence.formatBytes(items.sumOf { it.sizeBytes })}) to recoverable Trash? SAF files are deleted permanently.", color = theme.textSecondary)
            },
            confirmButton = { Button(onClick = { onDeleteReviewed(items); deleteConfirmList = null }) { Text("Confirm") } },
            dismissButton = { TextButton(onClick = { deleteConfirmList = null }) { Text("Cancel") } }
        )
    }
}

@Composable
fun FileManagerTasksView(
    state: FmUiState,
    onClearHistory: () -> Unit
) {
    val theme = LocalMetaTheme.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = theme.screenHorizontalPadding, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Operation Queue & History", color = theme.textPrimary, fontFamily = theme.fontHeading, fontSize = theme.scaledSp(16f), fontWeight = FontWeight.Bold)
                Text("${state.tasks.size} recorded operations", color = theme.textSecondary, fontSize = theme.scaledSp(12f))
            }
            TextButton(onClick = onClearHistory) { Text("Clear Log", color = theme.accent) }
        }
        if (state.tasks.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No file operations logged yet.", color = theme.textSecondary)
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.tasks, key = { it.id }) { t ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(theme.cardRadius))
                            .background(theme.cardContainerColor())
                            .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text(t.title, color = theme.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = theme.scaledSp(13f), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Icon(
                                imageVector = if (t.status == FmTaskStatus.FAILED) Icons.Default.Error else Icons.Default.CheckCircle,
                                contentDescription = t.status.label,
                                tint = if (t.status == FmTaskStatus.FAILED) theme.errorColor else theme.accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text("${t.operationType} • ${t.status.label} • ${FileManagerFormatIntelligence.formatTimestamp(t.startedAtMs)}", color = theme.textSecondary, fontSize = theme.scaledSp(11f))
                        if (t.detail.isNotBlank()) Text(t.detail, color = theme.textTertiary, fontSize = theme.scaledSp(11f))
                        if (!t.errorMessage.isNullOrBlank()) Text(t.errorMessage!!, color = theme.errorColor, fontSize = theme.scaledSp(11f))
                        if (t.status == FmTaskStatus.RUNNING) {
                            LinearProgressIndicator(progress = { t.progressFraction }, modifier = Modifier.fillMaxWidth().height(4.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FileManagerSettingsAndCapabilitiesView(
    state: FmUiState,
    onUpdatePrefs: ((FmPrefs) -> FmPrefs) -> Unit,
    onEnablePin: (String) -> Unit,
    onDisablePin: () -> Unit,
    onLockNow: () -> Unit,
    onClearShareCache: () -> Unit,
    onAddOrgRule: (FmOrgRule) -> Unit,
    onDeleteOrgRule: (String) -> Unit,
    onExecuteOrgPlan: (List<Pair<FmItem, String>>) -> Unit
) {
    val theme = LocalMetaTheme.current
    var showCapabilities by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var showAddRule by remember { mutableStateOf(false) }
    var previewPlan by remember { mutableStateOf<List<Pair<FmItem, String>>?>(null) }

    if (showCapabilities) {
        CapabilitiesExplorerSubView(onBack = { showCapabilities = false })
        return
    }

    val p = state.prefs
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = theme.screenHorizontalPadding, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 5,040 Capabilities Hub entry
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(theme.cardRadius))
                .background(theme.accentContainer)
                .border(1.dp, theme.accent.copy(alpha = 0.5f), RoundedCornerShape(theme.cardRadius))
                .clickable { showCapabilities = true }
                .padding(14.dp)
                .testTag("fm_open_capabilities_catalog"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.CheckCircle, null, tint = theme.accent, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Capabilities Explorer (${FileManagerCapabilityCatalog.totalCapabilityCount})", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(14f))
                Text("Browse all 20 domains & honest availability tiers", color = theme.textSecondary, fontSize = theme.scaledSp(11.5f))
            }
        }

        // Display & Browsing Preferences
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(theme.cardRadius))
                .background(theme.cardContainerColor())
                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Display & Browsing", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(14.5f))
            ToggleRow("Folders first", p.foldersFirst) { onUpdatePrefs { it.copy(foldersFirst = !it.foldersFirst) } }
            ToggleRow("Show hidden files (dotfiles)", p.showHiddenFiles) { onUpdatePrefs { it.copy(showHiddenFiles = !it.showHiddenFiles) } }
            ToggleRow("Show file extensions", p.showFileExtensions) { onUpdatePrefs { it.copy(showFileExtensions = !it.showFileExtensions) } }
            ToggleRow("Compact list density", p.compactDensity) { onUpdatePrefs { it.copy(compactDensity = !it.compactDensity) } }
            Text("Grid columns: ${p.gridColumns}", color = theme.textSecondary, fontSize = theme.scaledSp(12f))
            Slider(
                value = p.gridColumns.toFloat(),
                onValueChange = { v -> onUpdatePrefs { it.copy(gridColumns = v.toInt().coerceIn(2, 5)) } },
                valueRange = 2f..5f, steps = 2
            )
            Text("Default conflict handling", color = theme.textSecondary, fontSize = theme.scaledSp(12f))
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FmConflictPolicy.entries.forEach { pol ->
                    FilterChip(selected = p.conflictPolicy == pol, onClick = { onUpdatePrefs { it.copy(conflictPolicy = pol) } }, label = { Text(pol.label, maxLines = 1) })
                }
            }
        }

        // Privacy & Security
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(theme.cardRadius))
                .background(theme.cardContainerColor())
                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Lock, null, tint = theme.accent, modifier = Modifier.size(18.dp))
                Text("Privacy & Access Protection", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(14.5f))
            }
            Text(
                "Optional PIN lock stores a salted SHA-256 hash to guard entry into File Manager. It does NOT encrypt files on disk.",
                color = theme.textTertiary, fontSize = theme.scaledSp(11f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (p.lockEnabled) {
                    Button(onClick = onLockNow) { Text("Lock Now") }
                    OutlinedButton(onClick = onDisablePin) { Text("Disable PIN") }
                } else {
                    Button(onClick = { showPinDialog = true }) { Text("Set File Manager PIN") }
                }
                OutlinedButton(onClick = onClearShareCache) { Text("Clear Temp Cache") }
            }
        }

        // Manual Organization Rules (Preview-First!)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(theme.cardRadius))
                .background(theme.cardContainerColor())
                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Organization Rules (Manual)", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(14.5f))
                IconButton(onClick = { showAddRule = true }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Add, "Add rule", tint = theme.accent)
                }
            }
            Text("Rules never move files automatically. Always preview planned changes first.", color = theme.textTertiary, fontSize = theme.scaledSp(11f))
            state.orgRules.forEach { rule ->
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(rule.name, color = theme.textPrimary, fontSize = theme.scaledSp(13f), fontWeight = FontWeight.Medium)
                        Text("→ ${rule.targetSubfolderName} (${rule.matchCategory.shortLabel})", color = theme.textSecondary, fontSize = theme.scaledSp(11f))
                    }
                    IconButton(onClick = { onDeleteOrgRule(rule.id) }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Delete, "Delete rule", tint = theme.errorColor, modifier = Modifier.size(18.dp))
                    }
                }
            }
            Button(
                onClick = { previewPlan = FileManagerStorageEngine.previewOrganizationPlan(state.currentItems, state.orgRules) },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Preview Rules on Current Folder") }
        }
    }

    if (showPinDialog) {
        var pin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            containerColor = theme.surface,
            title = { Text("Set File Manager PIN", color = theme.textPrimary) },
            text = {
                OutlinedTextField(
                    value = pin, onValueChange = { pin = it },
                    label = { Text("PIN (4+ characters)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = { Button(onClick = { onEnablePin(pin); showPinDialog = false }, enabled = pin.length >= 4) { Text("Enable") } },
            dismissButton = { TextButton(onClick = { showPinDialog = false }) { Text("Cancel") } }
        )
    }

    if (showAddRule) {
        var name by remember { mutableStateOf("") }
        var ext by remember { mutableStateOf("") }
        var dest by remember { mutableStateOf("Documents") }
        AlertDialog(
            onDismissRequest = { showAddRule = false },
            containerColor = theme.surface,
            title = { Text("New Organization Rule", color = theme.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Rule name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = ext, onValueChange = { ext = it }, label = { Text("Extension (e.g. pdf, json)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = dest, onValueChange = { dest = it }, label = { Text("Target workspace subfolder") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    onAddOrgRule(FmOrgRule(name = name.ifBlank { "Move .$ext" }, matchExtension = ext, targetSubfolderName = dest))
                    showAddRule = false
                }, enabled = dest.isNotBlank()) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAddRule = false }) { Text("Cancel") } }
        )
    }

    previewPlan?.let { plan ->
        AlertDialog(
            onDismissRequest = { previewPlan = null },
            containerColor = theme.surface,
            title = { Text("Organization Preview (${plan.size} moves)", color = theme.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (plan.isEmpty()) Text("No files in this folder matched your rules.", color = theme.textSecondary)
                    else plan.take(10).forEach { (item, folder) ->
                        Text("${item.name} → $folder/", color = theme.textSecondary, fontSize = theme.scaledSp(12f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            },
            confirmButton = {
                if (plan.isNotEmpty()) Button(onClick = { onExecuteOrgPlan(plan); previewPlan = null }) { Text("Execute Moves") }
                else Button(onClick = { previewPlan = null }) { Text("OK") }
            },
            dismissButton = { if (plan.isNotEmpty()) TextButton(onClick = { previewPlan = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun CapabilitiesExplorerSubView(onBack: () -> Unit) {
    val theme = LocalMetaTheme.current
    var query by remember { mutableStateOf("") }
    var selectedDomain by remember { mutableStateOf<String?>(null) }
    var statusFilter by remember { mutableStateOf<FmCapabilityStatus?>(null) }

    val domains = remember { FileManagerCapabilityCatalog.domainSummaries }
    val results = remember(query, selectedDomain, statusFilter) {
        FileManagerCapabilityCatalog.searchCapabilities(query, selectedDomain, statusFilter, limit = 150)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = theme.screenHorizontalPadding, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text("${FileManagerCapabilityCatalog.totalCapabilityCount} Capabilities Catalog", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(15.5f))
                Text("${domains.size} domains • Honest execution-tier labels", color = theme.textSecondary, fontSize = theme.scaledSp(11.5f))
            }
            TextButton(onClick = onBack) { Text("Back", color = theme.accent) }
        }
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            label = { Text("Filter capabilities (e.g. zip, sha, pdf, backup)") },
            leadingIcon = { Icon(Icons.Default.Search, null) },
            singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = statusFilter == null, onClick = { statusFilter = null }, label = { Text("All") })
            FmCapabilityStatus.entries.forEach { st ->
                FilterChip(selected = statusFilter == st, onClick = { statusFilter = st }, label = { Text(st.label, maxLines = 1) })
            }
        }
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = selectedDomain == null, onClick = { selectedDomain = null }, label = { Text("All Domains") })
            domains.forEach { d ->
                FilterChip(selected = selectedDomain == d.domain, onClick = { selectedDomain = d.domain }, label = { Text("${d.domain.substringBefore(" ")} (${d.count})", maxLines = 1) })
            }
        }
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(results, key = { it.id }) { cap ->
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(cap.title, color = theme.textPrimary, fontSize = theme.scaledSp(12.5f), fontWeight = FontWeight.Medium)
                        Text("${cap.id} • ${cap.domain}", color = theme.textTertiary, fontSize = theme.scaledSp(10.5f))
                    }
                    Text(cap.status.label, color = if (cap.status == FmCapabilityStatus.ACTIVE) theme.accent else theme.textSecondary, fontSize = theme.scaledSp(10.5f), fontWeight = FontWeight.SemiBold)
                }
                HorizontalDivider(color = theme.border.copy(alpha = 0.3f))
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onToggle: () -> Unit) {
    val theme = LocalMetaTheme.current
    Row(modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = theme.textPrimary, fontSize = theme.scaledSp(13.5f))
        Switch(checked = checked, onCheckedChange = { onToggle() })
    }
}
