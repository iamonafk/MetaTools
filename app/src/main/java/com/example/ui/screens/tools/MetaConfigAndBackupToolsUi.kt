package com.example.ui.screens.tools

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.MappingIndexService
import com.example.data.direct.DirectMediaManager
import com.example.data.tools.AdvancedToolsStore
import com.example.data.tools.BackupIntegrityReport
import com.example.data.tools.BackupMetadataFields
import com.example.data.tools.DependencyFinding
import com.example.data.tools.DuplicateGroup
import com.example.data.tools.EditableMetaConfigEntry
import com.example.data.tools.FlagDiffRow
import com.example.data.tools.FlagDiffStatus
import com.example.data.tools.MetaConfigAndBackupToolsEngine
import com.example.model.AdvancedToolId
import com.example.model.BackupCatalogRecord
import com.example.model.FlagPresetRecord
import com.example.model.UniversalFlag
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.MetaToolsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

// 1. MetaConfig Editor
@Composable
fun MetaConfigEditorScreen(
    toolId: AdvancedToolId,
    viewModel: MetaToolsViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val theme = LocalMetaTheme.current
    var rawJson by remember { mutableStateOf("{\n  \"_qe_overrides_\": {\n    \"ig_android_example_flag\": {\n      \"enabled\": true\n    }\n  }\n}") }
    var entries by remember { mutableStateOf<List<EditableMetaConfigEntry>>(emptyList()) }
    var wrapQe by remember { mutableStateOf(true) }
    var showPreview by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) { readUriTextSafe(context, uri) }
                res.onSuccess {
                    rawJson = it
                    MetaConfigAndBackupToolsEngine.parseEditableEntries(it).onSuccess { parsed ->
                        entries = parsed
                        status = "Loaded ${parsed.size} editable entry row(s)."
                        error = null
                    }.onFailure { e -> error = e.message }
                }.onFailure { e -> error = e.message }
            }
        }
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val out = MetaConfigAndBackupToolsEngine.buildJsonFromEntries(entries, wrapQe)
            scope.launch {
                val res = withContext(Dispatchers.IO) { writeUriTextSafe(context, uri, out) }
                res.onSuccess {
                    AdvancedToolsStore.recordActivity(context, toolId.key, "Export", "Saved ${entries.size} entries")
                    status = "Exported validated MetaConfig JSON."
                }.onFailure { error = it.message }
            }
        }
    }

    AdvancedToolScaffold(toolId, onBack, modifier, statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null }) {
        ToolSectionCard("Source Payload", "Import JSON or edit below, then parse into structured rows.") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolSecondaryButton("Import", { importLauncher.launch(arrayOf("application/json", "text/*", "*/*")) }, icon = Icons.Default.FileOpen)
                ToolPrimaryButton("Parse Entries", {
                    MetaConfigAndBackupToolsEngine.parseEditableEntries(rawJson).onSuccess {
                        entries = it; status = "Parsed ${it.size} entries."; error = null
                    }.onFailure { error = it.message }
                })
                ToolSecondaryButton("Add Row", {
                    entries = entries + EditableMetaConfigEntry(UUID.randomUUID().toString(), "", "", "", "", "true", "BOOLEAN")
                }, icon = Icons.Default.Add)
            }
            ToolTextField(rawJson, { rawJson = it }, "Raw MetaConfig JSON", minLines = 3, maxLines = 6, monospace = true)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("Wrap output in \"_qe_overrides_\"", color = theme.textSecondary, fontSize = 12.5.sp)
                Switch(checked = wrapQe, onCheckedChange = { wrapQe = it })
            }
        }

        if (entries.isEmpty()) {
            ToolEmptyState(Icons.Default.Search, "No parsed entries yet", "Tap Parse Entries or Add Row to edit Universal Flags and SubFlags.")
        } else {
            entries.forEachIndexed { idx, entry ->
                val validationErr = MetaConfigAndBackupToolsEngine.validateEditableEntry(entry)
                ToolSectionCard("Entry #${idx + 1}", validationErr) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ToolTextField(entry.flagName, { v -> entries = entries.toMutableList().also { it[idx] = entry.copy(flagName = v) } }, "Universal Flag", singleLine = true, modifier = Modifier.weight(1f))
                        ToolTextField(entry.stableId, { v -> entries = entries.toMutableList().also { it[idx] = entry.copy(stableId = v) } }, "Stable ID", singleLine = true, modifier = Modifier.weight(0.6f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ToolTextField(entry.subFlagName, { v -> entries = entries.toMutableList().also { it[idx] = entry.copy(subFlagName = v) } }, "SubFlag Name", singleLine = true, modifier = Modifier.weight(1f))
                        ToolTextField(entry.subFlagId, { v -> entries = entries.toMutableList().also { it[idx] = entry.copy(subFlagId = v) } }, "SubFlag ID", singleLine = true, modifier = Modifier.weight(0.6f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        ToolTextField(entry.valueText, { v -> entries = entries.toMutableList().also { it[idx] = entry.copy(valueText = v) } }, "Value", singleLine = true, monospace = true, modifier = Modifier.weight(1f))
                        Row {
                            listOf("BOOLEAN", "NUMBER", "STRING", "JSON").forEach { t ->
                                if (entry.valueType == t) {
                                    ToolBadgeChip(t)
                                }
                            }
                        }
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("BOOLEAN", "NUMBER", "STRING", "JSON").forEach { t ->
                            ToolSelectableChip(t, entry.valueType == t) {
                                entries = entries.toMutableList().also { it[idx] = entry.copy(valueType = t) }
                            }
                        }
                        IconButton(onClick = { if (idx > 0) entries = entries.toMutableList().also { val tmp = it[idx - 1]; it[idx - 1] = it[idx]; it[idx] = tmp } }) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = "Move up", tint = theme.textSecondary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { if (idx < entries.lastIndex) entries = entries.toMutableList().also { val tmp = it[idx + 1]; it[idx + 1] = it[idx]; it[idx] = tmp } }) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = "Move down", tint = theme.textSecondary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { entries = entries.filterIndexed { i, _ -> i != idx } }) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove row", tint = Color(0xFFFF6B6B), modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            ToolSectionCard("Preview & Export") {
                val invalidCount = entries.count { MetaConfigAndBackupToolsEngine.validateEditableEntry(it) != null }
                Text(
                    if (invalidCount == 0) "All ${entries.size} entries valid." else "$invalidCount entry validation error(s) — fix before saving.",
                    color = if (invalidCount == 0) theme.accent else Color(0xFFFF6B6B),
                    fontSize = 12.5.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToolSecondaryButton(if (showPreview) "Hide Preview" else "Preview JSON", { showPreview = !showPreview })
                    ToolPrimaryButton("Export JSON", {
                        if (invalidCount > 0) error = "Resolve $invalidCount validation error(s) first."
                        else exportLauncher.launch("metaconfig_edited.json")
                    }, icon = Icons.Default.FileUpload, enabled = invalidCount == 0)
                    ToolSecondaryButton("Copy", {
                        status = copyToolText(context, "MetaConfig", MetaConfigAndBackupToolsEngine.buildJsonFromEntries(entries, wrapQe))
                    }, icon = Icons.Default.ContentCopy)
                }
                if (showPreview) {
                    ToolMonospaceBox(MetaConfigAndBackupToolsEngine.buildJsonFromEntries(entries, wrapQe))
                }
            }
        }
    }
}

// 2. Flag Diff Viewer
@Composable
fun FlagDiffViewerScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val theme = LocalMetaTheme.current
    var rawA by remember { mutableStateOf("") }
    var rawB by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf<FlagDiffStatus?>(null) }
    var rows by remember { mutableStateOf<List<FlagDiffRow>>(emptyList()) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val pickA = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { scope.launch { withContext(Dispatchers.IO) { readUriTextSafe(context, it) }.onSuccess { rawA = it; status = "Loaded Config A." }.onFailure { error = it.message } } }
    }
    val pickB = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { scope.launch { withContext(Dispatchers.IO) { readUriTextSafe(context, it) }.onSuccess { rawB = it; status = "Loaded Config B." }.onFailure { error = it.message } } }
    }

    AdvancedToolScaffold(toolId, onBack, modifier, statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null }) {
        ToolSectionCard("Configuration Inputs", "Supports MetaConfig JSON and key=value iBackup text.") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolSecondaryButton("Import A", { pickA.launch(arrayOf("*/*")) }, icon = Icons.Default.FileOpen)
                ToolSecondaryButton("Import B", { pickB.launch(arrayOf("*/*")) }, icon = Icons.Default.FileOpen)
            }
            ToolTextField(rawA, { rawA = it }, "Configuration A (Baseline)", minLines = 3, maxLines = 6, monospace = true)
            ToolTextField(rawB, { rawB = it }, "Configuration B (Updated)", minLines = 3, maxLines = 6, monospace = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolPrimaryButton("Compare", {
                    MetaConfigAndBackupToolsEngine.diffFlagConfigs(rawA, rawB).onSuccess {
                        rows = it; error = null; status = "Compared ${it.size} keys."
                    }.onFailure { error = it.message }
                })
                if (rows.isNotEmpty()) {
                    ToolSecondaryButton("Share Diff", {
                        val txt = rows.filter { it.status != FlagDiffStatus.UNCHANGED }.joinToString("\n") { "[${it.status.label}] ${it.key}: ${it.oldValue ?: "∅"} → ${it.newValue ?: "∅"}" }
                        shareToolText(context, "Flag Diff Report", txt.ifBlank { "No differences found." })
                    }, icon = Icons.Default.Share)
                }
            }
        }
        if (rows.isNotEmpty()) {
            val counts = rows.groupingBy { it.status }.eachCount()
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ToolSelectableChip("All (${rows.size})", filter == null) { filter = null }
                FlagDiffStatus.entries.forEach { st ->
                    ToolSelectableChip("${st.label} (${counts[st] ?: 0})", filter == st) { filter = st }
                }
            }
            val shown = rows.filter { filter == null || it.status == filter }.take(150)
            shown.forEach { row ->
                val c = when (row.status) {
                    FlagDiffStatus.ADDED -> Color(0xFF4CAF50)
                    FlagDiffStatus.REMOVED -> Color(0xFFFF6B6B)
                    FlagDiffStatus.MODIFIED -> Color(0xFFFFB74D)
                    FlagDiffStatus.UNCHANGED -> theme.textTertiary
                }
                ToolSectionCard {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(row.key, color = theme.textPrimary, fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        ToolBadgeChip(row.status.label, c)
                    }
                    if (row.oldValue != null && row.status != FlagDiffStatus.ADDED) {
                        Text("− ${row.oldValue}", color = Color(0xFFFF8A80), fontFamily = FontFamily.Monospace, fontSize = 11.5.sp)
                    }
                    if (row.newValue != null && row.status != FlagDiffStatus.REMOVED) {
                        Text("+ ${row.newValue}", color = Color(0xFF81C784), fontFamily = FontFamily.Monospace, fontSize = 11.5.sp)
                    }
                }
            }
        } else {
            ToolEmptyState(Icons.Default.Search, "No diff computed", "Import or paste two flag configs and tap Compare.")
        }
    }
}

// 3. Universal Flag Explorer
@Composable
fun UniversalFlagExplorerScreen(
    toolId: AdvancedToolId,
    viewModel: MetaToolsViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    val mappingSource by viewModel.mappingSource.collectAsStateWithLifecycle()
    var allFlags by remember { mutableStateOf<List<UniversalFlag>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }
    var selectedCat by remember { mutableStateOf("All") }
    var sortBySubCount by remember { mutableStateOf(false) }
    var expandedCode by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(mappingSource?.name, mappingSource?.isCustom) {
        loading = true
        allFlags = withContext(Dispatchers.IO) { MappingIndexService.getOrLoadActiveIndex(context).flags }
        loading = false
    }

    val categories = remember(allFlags) { listOf("All") + allFlags.map { it.category }.distinct().sorted() }
    val filtered = remember(allFlags, query, selectedCat, sortBySubCount) {
        val q = query.trim().lowercase()
        allFlags.asSequence()
            .filter { selectedCat == "All" || it.category == selectedCat }
            .filter { f ->
                q.isEmpty() || f.name.lowercase().contains(q) || f.code.contains(q) ||
                    f.subFlags.any { it.name.lowercase().contains(q) || it.code.contains(q) }
            }
            .let { seq -> if (sortBySubCount) seq.sortedByDescending { it.subFlags.size } else seq.sortedBy { it.name } }
            .take(120)
            .toList()
    }

    AdvancedToolScaffold(toolId, onBack, modifier, isLoading = loading, statusMessage = status, onDismissMessages = { status = null }) {
        ToolSectionCard("Active Mapping: ${mappingSource?.name ?: "None"}", "${allFlags.size} Universal Flags • ${mappingSource?.totalSubFlags ?: 0} SubFlags") {
            ToolTextField(query, { query = it }, "Search Universal Flags, Stable IDs, or SubFlags", singleLine = true)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ToolSelectableChip("Sort: SubFlags", sortBySubCount) { sortBySubCount = !sortBySubCount }
                categories.take(20).forEach { cat ->
                    ToolSelectableChip(cat, selectedCat == cat) { selectedCat = cat }
                }
            }
        }
        if (filtered.isEmpty() && !loading) {
            ToolEmptyState(Icons.Default.Search, "No matching flags", "Try another flag name, numeric code, or category.")
        } else {
            filtered.forEach { flag ->
                val isExpanded = expandedCode == flag.code
                ToolSectionCard {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(flag.name, color = theme.textPrimary, fontFamily = FontFamily.Monospace, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            Text("ID: ${flag.code} • ${flag.category} • ${flag.subFlags.size} SubFlags", color = theme.textSecondary, fontSize = 11.5.sp)
                        }
                        IconButton(onClick = { status = copyToolText(context, flag.name, "${flag.code}: ${flag.name}") }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy flag", tint = theme.accent, modifier = Modifier.size(18.dp))
                        }
                    }
                    ToolSecondaryButton(if (isExpanded) "Hide SubFlags" else "Inspect ${flag.subFlags.size} SubFlags", {
                        expandedCode = if (isExpanded) null else flag.code
                    })
                    if (isExpanded) {
                        flag.subFlags.take(40).forEach { sf ->
                            ToolKeyValueRow(sf.code, sf.name)
                        }
                        if (flag.subFlags.size > 40) {
                            Text("Showing first 40 of ${flag.subFlags.size} SubFlags.", color = theme.textTertiary, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

// 4. Flag Dependency Analyzer
@Composable
fun FlagDependencyAnalyzerScreen(
    toolId: AdvancedToolId,
    viewModel: MetaToolsViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val theme = LocalMetaTheme.current
    val mappingSource by viewModel.mappingSource.collectAsStateWithLifecycle()
    var optionalBackup by remember { mutableStateOf("") }
    var findings by remember { mutableStateOf<List<DependencyFinding>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    AdvancedToolScaffold(toolId, onBack, modifier, isLoading = loading, statusMessage = status, onDismissMessages = { status = null }) {
        ToolSectionCard("Structural Analysis (${mappingSource?.name ?: "None"})", "Reports only verified relationships: duplicate codes, shared prefixes, large parent hubs, and unmapped backup keys.") {
            ToolTextField(optionalBackup, { optionalBackup = it }, "Optional backup JSON for cross-check", minLines = 3, maxLines = 6, monospace = true)
            ToolPrimaryButton("Analyze Relationships", {
                loading = true
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        val flags = MappingIndexService.getOrLoadActiveIndex(context).flags
                        MetaConfigAndBackupToolsEngine.analyzeDependencies(flags, optionalBackup)
                    }
                    findings = result
                    loading = false
                    status = "Found ${result.size} structural relationship(s)."
                }
            })
        }
        if (findings.isEmpty()) {
            ToolEmptyState(Icons.Default.Verified, "No findings loaded yet", "Run analysis to inspect real mapping structure and optional backup conflicts.")
        } else {
            findings.forEach { f ->
                val color = when (f.kind) {
                    "CONFLICT" -> Color(0xFFFF6B6B)
                    "WARNING" -> Color(0xFFFFB74D)
                    "CLUSTER" -> theme.infoColor
                    else -> theme.accent
                }
                ToolSectionCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(f.title, color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, modifier = Modifier.weight(1f))
                        ToolBadgeChip(f.kind, color)
                    }
                    Text(f.detail, color = theme.textSecondary, fontSize = 12.sp)
                    ToolMonospaceBox(f.relatedKeys.joinToString("\n"))
                }
            }
        }
    }
}

// 5. Flag Preset Manager
@Composable
fun FlagPresetManagerScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val theme = LocalMetaTheme.current
    var presets by remember { mutableStateOf(AdvancedToolsStore.loadPresets(context)) }
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var tagsText by remember { mutableStateOf("") }
    var jsonText by remember { mutableStateOf("{\n  \"_qe_overrides_\": {}\n}") }
    var deleteTarget by remember { mutableStateOf<FlagPresetRecord?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            scope.launch {
                withContext(Dispatchers.IO) { readUriTextSafe(context, it) }.onSuccess { raw ->
                    runCatching {
                        val arr = JSONArray(raw)
                        val imported = (0 until arr.length()).map { i ->
                            val o = arr.getJSONObject(i)
                            FlagPresetRecord(
                                id = UUID.randomUUID().toString(),
                                name = o.optString("name", "Imported Preset"),
                                description = o.optString("description"),
                                entriesJson = o.optString("entriesJson", "{}"),
                                entryCount = o.optInt("entryCount", 0)
                            )
                        }
                        presets = presets + imported
                        AdvancedToolsStore.savePresets(context, presets)
                        status = "Imported ${imported.size} preset(s)."
                    }.onFailure { error = "Invalid preset pack JSON." }
                }.onFailure { error = it.message }
            }
        }
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let {
            scope.launch {
                val arr = JSONArray()
                presets.forEach { p ->
                    arr.put(JSONObject().put("name", p.name).put("description", p.description).put("entriesJson", p.entriesJson).put("entryCount", p.entryCount))
                }
                withContext(Dispatchers.IO) { writeUriTextSafe(context, it, arr.toString(2)) }
                    .onSuccess { status = "Exported ${presets.size} presets." }
                    .onFailure { error = it.message }
            }
        }
    }

    AdvancedToolScaffold(toolId, onBack, modifier, statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null }) {
        ToolSectionCard("Create Flag Preset") {
            ToolTextField(name, { name = it }, "Preset Name", singleLine = true)
            ToolTextField(desc, { desc = it }, "Description", singleLine = true)
            ToolTextField(tagsText, { tagsText = it }, "Tags (comma-separated)", singleLine = true)
            ToolTextField(jsonText, { jsonText = it }, "Preset JSON Payload", minLines = 3, maxLines = 5, monospace = true)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolPrimaryButton("Save Preset", {
                    if (name.isBlank()) { error = "Enter a preset name."; return@ToolPrimaryButton }
                    val valid = runCatching { JSONObject(jsonText.trim()) }.getOrNull()
                    if (valid == null) { error = "Preset JSON is invalid."; return@ToolPrimaryButton }
                    val count = valid.optJSONObject("_qe_overrides_")?.length() ?: valid.length()
                    val rec = FlagPresetRecord(
                        id = UUID.randomUUID().toString(),
                        name = name.trim(),
                        description = desc.trim(),
                        tags = tagsText.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                        entriesJson = jsonText.trim(),
                        entryCount = count
                    )
                    presets = listOf(rec) + presets
                    AdvancedToolsStore.savePresets(context, presets)
                    AdvancedToolsStore.recordActivity(context, toolId.key, "Save", rec.name)
                    name = ""; desc = ""; tagsText = ""; status = "Saved preset '${rec.name}'."; error = null
                }, icon = Icons.Default.Save)
                ToolSecondaryButton("Import", { importLauncher.launch(arrayOf("application/json", "text/*")) }, icon = Icons.Default.FileOpen)
                ToolSecondaryButton("Export All", { exportLauncher.launch("metatools_flag_presets.json") }, icon = Icons.Default.FileUpload)
                ToolSecondaryButton("Restore Snapshot", {
                    if (AdvancedToolsStore.restoreLastPresetsSnapshot(context)) {
                        presets = AdvancedToolsStore.loadPresets(context)
                        status = "Restored previous presets snapshot."
                    } else error = "No snapshot available yet."
                }, icon = Icons.Default.Restore)
            }
        }
        if (presets.isEmpty()) {
            ToolEmptyState(Icons.Default.Save, "No presets saved", "Create reusable MetaConfig flag presets above.")
        } else {
            presets.forEach { p ->
                ToolSectionCard(p.name, "${p.entryCount} entries • ${formatToolTimestamp(p.updatedAtMs)}") {
                    if (p.description.isNotBlank()) Text(p.description, color = theme.textSecondary, fontSize = 12.sp)
                    if (p.tags.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { p.tags.forEach { ToolBadgeChip(it) } }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ToolSecondaryButton("Duplicate", {
                            presets = listOf(p.copy(id = UUID.randomUUID().toString(), name = "${p.name} (Copy)", updatedAtMs = System.currentTimeMillis())) + presets
                            AdvancedToolsStore.savePresets(context, presets)
                            status = "Duplicated '${p.name}'."
                        })
                        ToolSecondaryButton("Copy JSON", { status = copyToolText(context, p.name, p.entriesJson) }, icon = Icons.Default.ContentCopy)
                        ToolSecondaryButton("Delete", { deleteTarget = p }, icon = Icons.Default.Delete)
                    }
                }
            }
        }
    }
    deleteTarget?.let { target ->
        ToolConfirmDialog("Delete Preset?", "Delete '${target.name}'? A rolling recovery snapshot is kept automatically.", "Delete", true, {
            presets = presets.filterNot { it.id == target.id }
            AdvancedToolsStore.savePresets(context, presets)
            deleteTarget = null; status = "Deleted '${target.name}'."
        }, { deleteTarget = null })
    }
}

// 6. Backup Organizer
@Composable
fun BackupOrganizerScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    var items by remember { mutableStateOf(AdvancedToolsStore.loadBackupCatalog(context)) }
    var name by remember { mutableStateOf("") }
    var folder by remember { mutableStateOf("General") }
    var version by remember { mutableStateOf("") }
    var tags by remember { mutableStateOf("") }
    var format by remember { mutableStateOf("JSON") }
    var filterQuery by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<BackupCatalogRecord?>(null) }
    var status by remember { mutableStateOf<String?>(null) }

    val filtered = remember(items, filterQuery) {
        val q = filterQuery.trim().lowercase()
        items.filter { q.isEmpty() || it.name.lowercase().contains(q) || it.folder.lowercase().contains(q) || it.tags.any { t -> t.lowercase().contains(q) } }
            .sortedWith(compareByDescending<BackupCatalogRecord> { it.isFavorite }.thenByDescending { it.updatedAtMs })
    }

    AdvancedToolScaffold(toolId, onBack, modifier, statusMessage = status, onDismissMessages = { status = null }) {
        ToolSectionCard("Add Backup Entry") {
            ToolTextField(name, { name = it }, "Backup Name", singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolTextField(folder, { folder = it }, "Folder", singleLine = true, modifier = Modifier.weight(1f))
                ToolTextField(version, { version = it }, "Version", singleLine = true, modifier = Modifier.weight(1f))
            }
            ToolTextField(tags, { tags = it }, "Tags (comma-separated)", singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("JSON", "iBackup", "InstaAir", "HushGram").forEach { f ->
                    ToolSelectableChip(f, format == f) { format = f }
                }
            }
            ToolPrimaryButton("Add to Organizer", {
                if (name.isNotBlank()) {
                    val rec = BackupCatalogRecord(
                        id = UUID.randomUUID().toString(), name = name.trim(), folder = folder.trim().ifEmpty { "General" },
                        version = version.trim(), tags = tags.split(",").map { it.trim() }.filter { it.isNotEmpty() }, format = format
                    )
                    items = listOf(rec) + items
                    AdvancedToolsStore.saveBackupCatalog(context, items)
                    name = ""; version = ""; tags = ""; status = "Added '${rec.name}'."
                }
            }, icon = Icons.Default.Add)
        }
        ToolTextField(filterQuery, { filterQuery = it }, "Filter by name, folder, or tag", singleLine = true)
        if (filtered.isEmpty()) {
            ToolEmptyState(Icons.Default.Save, "Catalog is empty", "Organize backup files with folders, versions, tags, and favorites.")
        } else {
            filtered.forEach { rec ->
                ToolSectionCard {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rec.name, color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("${rec.folder} • ${rec.format} ${if (rec.version.isNotBlank()) "• v${rec.version}" else ""}", color = theme.textSecondary, fontSize = 12.sp)
                        }
                        IconButton(onClick = {
                            items = items.map { if (it.id == rec.id) it.copy(isFavorite = !it.isFavorite) else it }
                            AdvancedToolsStore.saveBackupCatalog(context, items)
                        }) {
                            Icon(if (rec.isFavorite) Icons.Default.Star else Icons.Default.StarBorder, contentDescription = "Toggle favorite", tint = if (rec.isFavorite) Color(0xFFFFC107) else theme.textSecondary)
                        }
                        IconButton(onClick = { deleteTarget = rec }) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove record", tint = Color(0xFFFF6B6B))
                        }
                    }
                    if (rec.tags.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { rec.tags.forEach { ToolBadgeChip(it) } }
                    }
                }
            }
        }
    }
    deleteTarget?.let { t ->
        ToolConfirmDialog("Remove Entry?", "Removes '${t.name}' from the Organizer catalog only. External backup files are untouched.", "Remove", true, {
            items = items.filterNot { it.id == t.id }
            AdvancedToolsStore.saveBackupCatalog(context, items)
            deleteTarget = null
        }, { deleteTarget = null })
    }
}

// 7. Backup Integrity Checker
@Composable
fun BackupIntegrityCheckerScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val theme = LocalMetaTheme.current
    var raw by remember { mutableStateOf("") }
    var report by remember { mutableStateOf<BackupIntegrityReport?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            scope.launch {
                withContext(Dispatchers.IO) { readUriTextSafe(context, it) }.onSuccess {
                    raw = it
                    report = MetaConfigAndBackupToolsEngine.checkBackupIntegrity(it)
                    status = "Validated ${queryUriDisplayName(context, uri)}."
                }.onFailure { error = it.message }
            }
        }
    }

    AdvancedToolScaffold(toolId, onBack, modifier, statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null }) {
        ToolSectionCard("Backup Payload", "Validates JSON, `_qe_overrides_`, iBackup, HushGram, and InstaAir structures.") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolSecondaryButton("Import File", { picker.launch(arrayOf("*/*")) }, icon = Icons.Default.FileOpen)
                ToolPrimaryButton("Validate", {
                    report = MetaConfigAndBackupToolsEngine.checkBackupIntegrity(raw)
                }, icon = Icons.Default.Verified)
            }
            ToolTextField(raw, { raw = it }, "Paste backup JSON / iBackup text", minLines = 5, maxLines = 10, monospace = true)
        }
        report?.let { r ->
            ToolSectionCard("Integrity Report", r.summaryText) {
                ToolKeyValueRow("Format Detected", r.formatDetected)
                ToolKeyValueRow("Status", if (r.isValid) "VALID" else "INVALID")
                ToolKeyValueRow("Top-Level Keys", "${r.totalKeys}")
                ToolKeyValueRow("Override Entries", "${r.qeOverrideCount}")
                ToolKeyValueRow("Has Metadata", if (r.hasMetadata) "Yes" else "No")
                if (r.issues.isNotEmpty()) {
                    r.issues.forEach { issue ->
                        val c = when (issue.severity) {
                            "ERROR" -> Color(0xFFFF6B6B)
                            "WARNING" -> Color(0xFFFFB74D)
                            else -> theme.infoColor
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            ToolBadgeChip(issue.severity, c)
                            Text("${issue.field}: ${issue.message}", color = theme.textPrimary, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

// 8. Backup Metadata Editor
@Composable
fun BackupMetadataEditorScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var raw by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var author by remember { mutableStateOf("") }
    var version by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var updatedPreview by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            scope.launch {
                withContext(Dispatchers.IO) { readUriTextSafe(context, it) }.onSuccess { text ->
                    raw = text
                    MetaConfigAndBackupToolsEngine.readBackupMetadata(text).onSuccess { f ->
                        name = f.name; author = f.author; version = f.version; description = f.description
                        status = "Loaded metadata (${f.extraKeyCount} top keys, _qe_overrides_=${f.hasQeOverrides})."; error = null
                    }.onFailure { error = it.message }
                }.onFailure { error = it.message }
            }
        }
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let {
            scope.launch {
                withContext(Dispatchers.IO) { writeUriTextSafe(context, it, updatedPreview) }
                    .onSuccess { status = "Saved updated backup copy safely." }
                    .onFailure { error = it.message }
            }
        }
    }

    AdvancedToolScaffold(toolId, onBack, modifier, statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null }) {
        ToolSectionCard("Load Backup JSON", "Preserves all unrelated keys, value types, and `_qe_overrides_`.") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolSecondaryButton("Import JSON", { picker.launch(arrayOf("application/json", "text/*")) }, icon = Icons.Default.FileOpen)
                ToolSecondaryButton("Read Fields", {
                    MetaConfigAndBackupToolsEngine.readBackupMetadata(raw).onSuccess { f ->
                        name = f.name; author = f.author; version = f.version; description = f.description
                        status = "Loaded metadata fields."; error = null
                    }.onFailure { error = it.message }
                })
            }
            ToolTextField(raw, { raw = it }, "Source Backup JSON", minLines = 3, maxLines = 6, monospace = true)
        }
        ToolSectionCard("Metadata Fields") {
            ToolTextField(name, { name = it }, "Backup Name", singleLine = true)
            ToolTextField(author, { author = it }, "Author", singleLine = true)
            ToolTextField(version, { version = it }, "Version", singleLine = true)
            ToolTextField(description, { description = it }, "Description", minLines = 2, maxLines = 4)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolPrimaryButton("Preview Update", {
                    MetaConfigAndBackupToolsEngine.applyBackupMetadata(raw, BackupMetadataFields(name, author, version, description, 0, false))
                        .onSuccess { updatedPreview = it; status = "Metadata merged safely."; error = null }
                        .onFailure { error = it.message }
                })
                ToolSecondaryButton("Export Copy", { exporter.launch("backup_with_metadata.json") }, icon = Icons.Default.FileUpload, enabled = updatedPreview.isNotBlank())
            }
        }
        if (updatedPreview.isNotBlank()) {
            ToolSectionCard("Validated Preview") {
                ToolMonospaceBox(updatedPreview.take(4000))
            }
        }
    }
}

// 9. Binary File Inspector
@Composable
fun BinaryFileInspectorScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val theme = LocalMetaTheme.current
    var bytes by remember { mutableStateOf<ByteArray?>(null) }
    var fileName by remember { mutableStateOf("") }
    var pageIdx by remember { mutableIntStateOf(0) }
    var showBinary by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var matches by remember { mutableStateOf<List<Int>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    val pageSize = 256

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        val stream = context.contentResolver.openInputStream(it) ?: error("Unable to open file.")
                        stream.use { s -> s.readBytes().take(512 * 1024).toByteArray() }
                    }
                }.onSuccess { data ->
                    bytes = data; fileName = queryUriDisplayName(context, it); pageIdx = 0; matches = emptyList(); error = null
                }.onFailure { error = it.message }
            }
        }
    }

    AdvancedToolScaffold(toolId, onBack, modifier, errorMessage = error, onDismissMessages = { error = null }) {
        ToolSectionCard("Read-Only Binary Inspector", "Loads up to 512 KB into memory safely for hex/binary/ASCII inspection.") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolPrimaryButton("Pick File", { picker.launch(arrayOf("*/*")) }, icon = Icons.Default.FileOpen)
                ToolSelectableChip(if (showBinary) "Binary" else "Hex", true) { showBinary = !showBinary }
            }
            bytes?.let { data ->
                Text("$fileName • ${DirectMediaManager.formatBytes(data.size.toLong())}", color = theme.textSecondary, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    ToolTextField(search, { search = it }, "Search hex (e.g. 7F 45) or ASCII", singleLine = true, modifier = Modifier.weight(1f))
                    ToolSecondaryButton("Find", { matches = MetaConfigAndBackupToolsEngine.findBytesInArray(data, search) })
                }
                if (matches.isNotEmpty()) {
                    Text("${matches.size} match(es) at offsets: ${matches.take(8).joinToString { "0x${it.toString(16).uppercase()}" }}", color = theme.accent, fontSize = 11.5.sp)
                }
                val start = (pageIdx * pageSize).coerceAtMost(data.size)
                val end = (start + pageSize).coerceAtMost(data.size)
                val page = MetaConfigAndBackupToolsEngine.formatHexPage(data.copyOfRange(start, end), start.toLong(), if (showBinary) 4 else 8, showBinary)
                ToolMonospaceBox(page.lines.joinToString("\n"))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    ToolSecondaryButton("Prev", { if (pageIdx > 0) pageIdx-- }, enabled = pageIdx > 0)
                    Text("Page ${pageIdx + 1} / ${maxOf(1, (data.size + pageSize - 1) / pageSize)}", color = theme.textSecondary, fontSize = 12.sp)
                    ToolSecondaryButton("Next", { if (end < data.size) pageIdx++ }, enabled = end < data.size)
                }
            } ?: ToolEmptyState(Icons.Default.FileOpen, "No file selected", "Tap Pick File to inspect bytes read-only.")
        }
    }
}

// 10. Duplicate File Finder
@Composable
fun DuplicateFileFinderScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val theme = LocalMetaTheme.current
    var groups by remember { mutableStateOf<List<DuplicateGroup>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    var deletePath by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf<String?>(null) }

    fun scan() {
        loading = true
        scope.launch {
            groups = withContext(Dispatchers.IO) { MetaConfigAndBackupToolsEngine.findDuplicatesInAppDirs(context) }
            loading = false; searched = true
            status = "Scan complete: ${groups.size} duplicate group(s)."
        }
    }

    AdvancedToolScaffold(toolId, onBack, modifier, isLoading = loading, statusMessage = status, onDismissMessages = { status = null }) {
        ToolSectionCard("SHA-256 Duplicate Scan", "Scans MetaTools-accessible folders (`filesDir`, `cacheDir`). Files are never removed without your confirmation.") {
            ToolPrimaryButton("Scan for Duplicates", { scan() }, icon = Icons.Default.Search)
        }
        if (searched && groups.isEmpty()) {
            ToolEmptyState(Icons.Default.Verified, "No duplicates found", "All scanned files inside MetaTools folders have unique SHA-256 hashes.")
        } else {
            groups.forEach { g ->
                ToolSectionCard("${g.files.size} Identical Files", "Each: ${DirectMediaManager.formatBytes(g.sizeBytes)} • SHA-256: ${g.sha256.take(16)}…") {
                    g.files.forEach { item ->
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, color = theme.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                                Text(item.sourceLabel, color = theme.textTertiary, fontSize = 11.sp)
                            }
                            IconButton(onClick = { deletePath = item.path }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete copy", tint = Color(0xFFFF6B6B), modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
    deletePath?.let { path ->
        val f = File(path)
        ToolConfirmDialog("Delete Duplicate Copy?", "Permanently delete '${f.name}' (${DirectMediaManager.formatBytes(f.length())})?", "Delete", true, {
            runCatching { f.delete() }
            deletePath = null
            scan()
        }, { deletePath = null })
    }
}
