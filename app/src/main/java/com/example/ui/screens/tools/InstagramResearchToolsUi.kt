package com.example.ui.screens.tools

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.MappingIndexService
import com.example.data.tools.AdvancedToolsStore
import com.example.data.tools.CategoryStatRow
import com.example.data.tools.MetaConfigAndBackupToolsEngine
import com.example.data.tools.ResearchAndProductivityEngine
import com.example.model.AdvancedToolId
import com.example.model.FeatureNoteRecord
import com.example.model.FeatureTrackerRecord
import com.example.model.FlagCollectionRecord
import com.example.model.IgVersionRecord
import com.example.model.ToolMappingSnapshotRecord
import com.example.model.SubFlag
import com.example.model.TrackedFeatureStatus
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.MetaToolsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

// 21. Instagram Version Tracker
@Composable
fun IgVersionTrackerScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    var records by remember { mutableStateOf(AdvancedToolsStore.loadIgVersions(context)) }
    var version by remember { mutableStateOf("") }
    var buildCode by remember { mutableStateOf("") }
    var channel by remember { mutableStateOf("Stable") }
    var notes by remember { mutableStateOf("") }
    var compareA by remember { mutableStateOf<String?>(null) }
    var compareB by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf<String?>(null) }

    AdvancedToolScaffold(toolId, onBack, modifier, statusMessage = status, onDismissMessages = { status = null }) {
        ToolSectionCard("Record Version", "User-managed Instagram build log (strictly offline).") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolTextField(version, { version = it }, "Version (e.g. 362.0.0)", singleLine = true, modifier = Modifier.weight(1f))
                ToolTextField(buildCode, { buildCode = it }, "Build Code", singleLine = true, modifier = Modifier.weight(0.7f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Stable", "Beta", "Alpha", "Clone").forEach { c ->
                    ToolSelectableChip(c, channel == c) { channel = c }
                }
            }
            ToolTextField(notes, { notes = it }, "Release / Research Notes", minLines = 2, maxLines = 4)
            ToolPrimaryButton("Save Version", {
                if (version.isNotBlank()) {
                    val rec = IgVersionRecord(UUID.randomUUID().toString(), version.trim(), buildCode.trim(), channel, formatToolTimestamp(System.currentTimeMillis()), notes.trim())
                    records = listOf(rec) + records
                    AdvancedToolsStore.saveIgVersions(context, records)
                    version = ""; buildCode = ""; notes = ""; status = "Logged ${rec.version}."
                }
            }, icon = Icons.Default.Add)
        }
        if (compareA != null && compareB != null) {
            val a = records.firstOrNull { it.id == compareA }
            val b = records.firstOrNull { it.id == compareB }
            if (a != null && b != null) {
                ToolSectionCard("Comparison") {
                    ToolKeyValueRow("Version", "${a.version} → ${b.version}")
                    ToolKeyValueRow("Build Code", "${a.buildCode.ifBlank { "—" }} → ${b.buildCode.ifBlank { "—" }}")
                    ToolKeyValueRow("Channel", "${a.channel} → ${b.channel}")
                    Text("A: ${a.notes}", color = theme.textSecondary, fontSize = 12.sp)
                    Text("B: ${b.notes}", color = theme.textPrimary, fontSize = 12.sp)
                    ToolSecondaryButton("Clear Comparison", { compareA = null; compareB = null })
                }
            }
        }
        if (records.isEmpty()) ToolEmptyState(Icons.Default.Search, "No versions recorded", "Track Instagram releases you inspect locally.")
        records.forEach { r ->
            ToolSectionCard("${r.version} (${r.channel})", "Build: ${r.buildCode.ifBlank { "—" }} • ${r.releaseDate}") {
                if (r.notes.isNotBlank()) Text(r.notes, color = theme.textSecondary, fontSize = 12.5.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToolSelectableChip("Pick A", compareA == r.id) { compareA = r.id }
                    ToolSelectableChip("Pick B", compareB == r.id) { compareB = r.id }
                    IconButton(onClick = {
                        records = records.filterNot { it.id == r.id }
                        AdvancedToolsStore.saveIgVersions(context, records)
                    }) { Icon(Icons.Default.Delete, contentDescription = "Delete version", tint = Color(0xFFFF6B6B), modifier = Modifier.size(18.dp)) }
                }
            }
        }
    }
}

// 22. Feature Tracker
@Composable
fun IgFeatureTrackerScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    var items by remember { mutableStateOf(AdvancedToolsStore.loadFeatures(context)) }
    var title by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf("Reels") }
    var linkedFlag by remember { mutableStateOf("") }
    var selectedStatus by remember { mutableStateOf(TrackedFeatureStatus.NEW) }
    var filterStatus by remember { mutableStateOf<TrackedFeatureStatus?>(null) }
    var notes by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }

    AdvancedToolScaffold(toolId, onBack, modifier, statusMessage = status, onDismissMessages = { status = null }) {
        ToolSectionCard("Add Feature Record") {
            ToolTextField(title, { title = it }, "Feature Title", singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolTextField(cat, { cat = it }, "Category", singleLine = true, modifier = Modifier.weight(1f))
                ToolTextField(linkedFlag, { linkedFlag = it }, "Flag Code / Name", singleLine = true, modifier = Modifier.weight(1f))
            }
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TrackedFeatureStatus.entries.forEach { st ->
                    ToolSelectableChip(st.label, selectedStatus == st) { selectedStatus = st }
                }
            }
            ToolTextField(notes, { notes = it }, "Notes", minLines = 2, maxLines = 3)
            ToolPrimaryButton("Track Feature", {
                if (title.isNotBlank()) {
                    val r = FeatureTrackerRecord(UUID.randomUUID().toString(), title.trim(), cat.trim(), selectedStatus, linkedFlag.trim(), notes.trim())
                    items = listOf(r) + items
                    AdvancedToolsStore.saveFeatures(context, items)
                    title = ""; linkedFlag = ""; notes = ""; status = "Tracked '${r.title}'."
                }
            }, icon = Icons.Default.Add)
        }
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ToolSelectableChip("All (${items.size})", filterStatus == null) { filterStatus = null }
            TrackedFeatureStatus.entries.forEach { st ->
                ToolSelectableChip(st.label, filterStatus == st) { filterStatus = st }
            }
        }
        items.filter { filterStatus == null || it.status == filterStatus }.forEach { r ->
            val badgeColor = when (r.status) {
                TrackedFeatureStatus.NEW -> Color(0xFF64B5F6)
                TrackedFeatureStatus.TESTING -> Color(0xFFFFB74D)
                TrackedFeatureStatus.AVAILABLE -> Color(0xFF81C784)
                TrackedFeatureStatus.ROLLED_OUT -> Color(0xFF4CAF50)
                TrackedFeatureStatus.UPDATED -> theme.accent
                TrackedFeatureStatus.REMOVED -> Color(0xFFFF6B6B)
            }
            ToolSectionCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(r.title, color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, modifier = Modifier.weight(1f))
                    ToolBadgeChip(r.status.label, badgeColor)
                }
                Text("${r.category}${if (r.linkedFlag.isNotBlank()) " • ${r.linkedFlag}" else ""}", color = theme.textSecondary, fontSize = 11.5.sp)
                if (r.notes.isNotBlank()) Text(r.notes, color = theme.textPrimary, fontSize = 12.sp)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TrackedFeatureStatus.entries.forEach { next ->
                        ToolSelectableChip(next.label, r.status == next) {
                            items = items.map { if (it.id == r.id) it.copy(status = next, updatedAtMs = System.currentTimeMillis()) else it }
                            AdvancedToolsStore.saveFeatures(context, items)
                        }
                    }
                    IconButton(onClick = {
                        items = items.filterNot { it.id == r.id }
                        AdvancedToolsStore.saveFeatures(context, items)
                    }) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFFF6B6B), modifier = Modifier.size(18.dp)) }
                }
            }
        }
    }
}

// 23. MetaConfig History
@Composable
fun MetaConfigHistoryScreen(toolId: AdvancedToolId, viewModel: MetaToolsViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val theme = LocalMetaTheme.current
    val mappingSource by viewModel.mappingSource.collectAsStateWithLifecycle()
    var snapshots by remember { mutableStateOf(AdvancedToolsStore.loadMappingSnapshots(context)) }
    var label by remember { mutableStateOf("") }
    var snapA by remember { mutableStateOf<ToolMappingSnapshotRecord?>(null) }
    var snapB by remember { mutableStateOf<ToolMappingSnapshotRecord?>(null) }
    var loading by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    AdvancedToolScaffold(toolId, onBack, modifier, isLoading = loading, statusMessage = status, onDismissMessages = { status = null }) {
        ToolSectionCard("Save Mapping Snapshot", "Active source: ${mappingSource?.name ?: "None"} (${mappingSource?.totalFlags ?: 0} flags)") {
            ToolTextField(label, { label = it }, "Snapshot Label", singleLine = true, placeholder = "e.g. Pre-Update Baseline")
            ToolPrimaryButton("Capture Snapshot", {
                loading = true
                scope.launch {
                    val rec = withContext(Dispatchers.IO) {
                        val idx = MappingIndexService.getOrLoadActiveIndex(context)
                        ToolMappingSnapshotRecord(
                            id = UUID.randomUUID().toString(),
                            label = label.trim().ifEmpty { "Snapshot ${snapshots.size + 1}" },
                            sourceName = idx.sourceName,
                            flagCount = idx.flags.size,
                            subFlagCount = idx.totalSubFlags,
                            flagKeys = idx.flags.map { "${it.code}:${it.name}" }
                        )
                    }
                    snapshots = listOf(rec) + snapshots
                    AdvancedToolsStore.saveMappingSnapshots(context, snapshots)
                    label = ""; loading = false; status = "Captured '${rec.label}'."
                }
            })
        }
        if (snapA != null && snapB != null) {
            val added = snapB!!.flagKeys.toSet() - snapA!!.flagKeys.toSet()
            val removed = snapA!!.flagKeys.toSet() - snapB!!.flagKeys.toSet()
            ToolSectionCard("Snapshot Diff: ${snapA!!.label} → ${snapB!!.label}") {
                ToolKeyValueRow("Added Entries", "+${added.size}")
                ToolKeyValueRow("Removed Entries", "−${removed.size}")
                if (added.isNotEmpty()) ToolMonospaceBox(added.take(25).joinToString("\n") { "+ $it" })
                if (removed.isNotEmpty()) ToolMonospaceBox(removed.take(25).joinToString("\n") { "− $it" })
            }
        }
        snapshots.forEach { s ->
            ToolSectionCard(s.label, "${s.sourceName} • ${s.flagCount} flags / ${s.subFlagCount} SubFlags • ${formatToolTimestamp(s.createdAtMs)}") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToolSelectableChip("Baseline A", snapA?.id == s.id) { snapA = s }
                    ToolSelectableChip("Compare B", snapB?.id == s.id) { snapB = s }
                    IconButton(onClick = {
                        snapshots = snapshots.filterNot { it.id == s.id }
                        AdvancedToolsStore.saveMappingSnapshots(context, snapshots)
                    }) { Icon(Icons.Default.Delete, contentDescription = "Delete snapshot", tint = Color(0xFFFF6B6B), modifier = Modifier.size(18.dp)) }
                }
            }
        }
    }
}

// 24. Feature Notes Manager
@Composable
fun FeatureNotesManagerScreen(toolId: AdvancedToolId, viewModel: MetaToolsViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    var notes by remember { mutableStateOf(AdvancedToolsStore.loadFeatureNotes(context)) }
    var flagCode by remember { mutableStateOf("") }
    var flagName by remember { mutableStateOf("") }
    var subFlagCode by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var reference by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }

    AdvancedToolScaffold(toolId, onBack, modifier, statusMessage = status, onDismissMessages = { status = null }) {
        ToolSectionCard("Attach Research Note") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolTextField(flagCode, { flagCode = it }, "Flag Code", singleLine = true, modifier = Modifier.weight(0.5f))
                ToolTextField(flagName, { flagName = it }, "Flag Name", singleLine = true, modifier = Modifier.weight(1f))
            }
            ToolTextField(subFlagCode, { subFlagCode = it }, "SubFlag Code (optional)", singleLine = true)
            ToolTextField(body, { body = it }, "Observation / Note", minLines = 3, maxLines = 6)
            ToolTextField(reference, { reference = it }, "Reference URL / Source (optional)", singleLine = true)
            ToolPrimaryButton("Save Note", {
                if ((flagCode.isNotBlank() || flagName.isNotBlank()) && body.isNotBlank()) {
                    val rec = FeatureNoteRecord(UUID.randomUUID().toString(), flagCode.trim(), flagName.trim(), subFlagCode.trim(), body.trim(), reference.trim())
                    notes = listOf(rec) + notes
                    AdvancedToolsStore.saveFeatureNotes(context, notes)
                    flagCode = ""; flagName = ""; subFlagCode = ""; body = ""; reference = ""; status = "Saved feature note."
                }
            }, icon = Icons.Default.Add)
        }
        notes.forEach { n ->
            ToolSectionCard("${n.flagName.ifBlank { n.flagCode }}${if (n.subFlagCode.isNotBlank()) " #${n.subFlagCode}" else ""}", "Code: ${n.flagCode.ifBlank { "—" }} • ${formatToolTimestamp(n.updatedAtMs)}") {
                Text(n.note, color = theme.textPrimary, fontSize = 12.5.sp)
                if (n.reference.isNotBlank()) Text(n.reference, color = theme.infoColor, fontSize = 11.5.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToolSecondaryButton("Copy", { status = copyToolText(context, n.flagName, "${n.flagName} (${n.flagCode}): ${n.note}") }, icon = Icons.Default.ContentCopy)
                    IconButton(onClick = {
                        notes = notes.filterNot { it.id == n.id }
                        AdvancedToolsStore.saveFeatureNotes(context, notes)
                    }) { Icon(Icons.Default.Delete, contentDescription = "Delete note", tint = Color(0xFFFF6B6B), modifier = Modifier.size(18.dp)) }
                }
            }
        }
    }
}

// 25. Instagram Build Comparator
@Composable
fun IgBuildComparatorScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val theme = LocalMetaTheme.current
    var buildA by remember { mutableStateOf("version=360.0.0\nversionCode=3600001\nminSdk=28\ntargetSdk=35") }
    var buildB by remember { mutableStateOf("version=362.0.0\nversionCode=3620004\nminSdk=28\ntargetSdk=36") }
    var rows by remember { mutableStateOf<List<Triple<String, String, String>>>(emptyList()) }

    AdvancedToolScaffold(toolId, onBack, modifier) {
        ToolSectionCard("Build Metadata Inputs", "Paste JSON or key=value specs for two builds.") {
            ToolTextField(buildA, { buildA = it }, "Build A Metadata", minLines = 4, maxLines = 8, monospace = true)
            ToolTextField(buildB, { buildB = it }, "Build B Metadata", minLines = 4, maxLines = 8, monospace = true)
            ToolPrimaryButton("Compare Builds", { rows = ResearchAndProductivityEngine.compareBuildMetadata(buildA, buildB) })
        }
        if (rows.isNotEmpty()) {
            ToolSectionCard("Comparison Results") {
                rows.forEach { (k, a, b) ->
                    val changed = a != b
                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(k, color = theme.accent, fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            if (changed) ToolBadgeChip("CHANGED", Color(0xFFFFB74D))
                        }
                        Text("A: $a  →  B: $b", color = theme.textPrimary, fontFamily = FontFamily.Monospace, fontSize = 11.5.sp)
                    }
                }
            }
        }
    }
}

// 26. Flag Category Analyzer
@Composable
fun FlagCategoryAnalyzerScreen(toolId: AdvancedToolId, viewModel: MetaToolsViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    val mappingSource by viewModel.mappingSource.collectAsStateWithLifecycle()
    var stats by remember { mutableStateOf<List<CategoryStatRow>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(mappingSource?.name, mappingSource?.isCustom) {
        loading = true
        stats = withContext(Dispatchers.IO) {
            ResearchAndProductivityEngine.analyzeCategories(MappingIndexService.getOrLoadActiveIndex(context).flags)
        }
        loading = false
    }

    val maxSubs = (stats.maxOfOrNull { it.subFlagCount } ?: 1).coerceAtLeast(1)
    AdvancedToolScaffold(toolId, onBack, modifier, isLoading = loading, statusMessage = status, onDismissMessages = { status = null }) {
        ToolSectionCard("Overview: ${mappingSource?.name ?: "None"}", "${stats.size} Categories • ${mappingSource?.totalFlags ?: 0} Flags • ${mappingSource?.totalSubFlags ?: 0} SubFlags") {
            ToolSecondaryButton("Copy CSV Report", {
                status = copyToolText(context, "Category Stats CSV", ResearchAndProductivityEngine.exportCategoryStatsCsv(stats))
            }, icon = Icons.Default.ContentCopy)
        }
        stats.forEach { row ->
            ToolSectionCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(row.category, color = theme.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Text("${row.flagCount} flags • ${row.subFlagCount} subs", color = theme.textSecondary, fontSize = 11.5.sp)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(theme.background)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth((row.subFlagCount.toFloat() / maxSubs).coerceIn(0.03f, 1f))
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(theme.accent)
                    )
                }
            }
        }
    }
}

// 27. SubFlag Code Finder
@Composable
fun SubFlagCodeFinderScreen(toolId: AdvancedToolId, viewModel: MetaToolsViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val theme = LocalMetaTheme.current
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<SubFlag>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    AdvancedToolScaffold(toolId, onBack, modifier, isLoading = loading, statusMessage = status, onDismissMessages = { status = null }) {
        ToolSectionCard("Lookup SubFlag ID or Name", "Uses the single active MetaTools Mapping Source.") {
            ToolTextField(query, { query = it }, "SubFlag numeric code or keyword", singleLine = true)
            ToolPrimaryButton("Search", {
                loading = true
                scope.launch {
                    results = withContext(Dispatchers.IO) {
                        MetaConfigAndBackupToolsEngine.filterSubFlagsByQuery(
                            MappingIndexService.getOrLoadActiveIndex(context).flags,
                            query
                        )
                    }
                    loading = false
                }
            }, icon = Icons.Default.Search)
        }
        if (results.isEmpty() && !loading) {
            ToolEmptyState(Icons.Default.Search, "No SubFlags matched", "Enter a SubFlag ID (e.g. 1, 24) or name fragment.")
        } else {
            results.forEach { sf ->
                ToolSectionCard(sf.name, "SubFlag ID: ${sf.code} • ${sf.category}") {
                    ToolKeyValueRow("Parent Flag", sf.parentFlagName)
                    ToolKeyValueRow("Parent Stable ID", sf.parentFlagCode)
                    ToolSecondaryButton("Copy Full Reference", {
                        status = copyToolText(context, sf.name, "${sf.parentFlagName} (${sf.parentFlagCode}) -> ${sf.code}: ${sf.name}")
                    }, icon = Icons.Default.ContentCopy)
                }
            }
        }
    }
}

// 28. Flag Name Generator
@Composable
fun FlagNameGeneratorScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    var description by remember { mutableStateOf("") }
    var prefix by remember { mutableStateOf("ig_android") }
    var suggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var status by remember { mutableStateOf<String?>(null) }

    AdvancedToolScaffold(toolId, onBack, modifier, statusMessage = status, onDismissMessages = { status = null }) {
        ToolSectionCard("Generate Suggested Names", "Suggestions only — never modifies your active mapping files.") {
            ToolTextField(prefix, { prefix = it }, "Area Prefix", singleLine = true)
            ToolTextField(description, { description = it }, "Describe the feature", minLines = 2, maxLines = 4, placeholder = "e.g. AI generated caption sticker for Reels")
            ToolPrimaryButton("Suggest Names", {
                suggestions = ResearchAndProductivityEngine.generateFlagNameSuggestions(description, prefix)
            })
        }
        suggestions.forEach { s ->
            ToolSectionCard {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(s, color = theme.accent, fontFamily = FontFamily.Monospace, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                    IconButton(onClick = { status = copyToolText(context, "Flag Name", s) }) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy name", tint = theme.accent, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

// 29. Feature Changelog Maker
@Composable
fun FeatureChangelogMakerScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var appName by remember { mutableStateOf("Instagram") }
    var version by remember { mutableStateOf("362.0.0") }
    var category by remember { mutableStateOf("Reels & Direct") }
    var added by remember { mutableStateOf("") }
    var updated by remember { mutableStateOf("") }
    var removed by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }

    val markdown = ResearchAndProductivityEngine.buildChangelogMarkdown(appName, version, category, added, updated, removed, notes)
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri ->
        uri?.let { scope.launch { withContext(Dispatchers.IO) { writeUriTextSafe(context, it, markdown) }.onSuccess { status = "Saved changelog Markdown." } } }
    }

    AdvancedToolScaffold(toolId, onBack, modifier, statusMessage = status, onDismissMessages = { status = null }) {
        ToolSectionCard("Changelog Fields") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolTextField(appName, { appName = it }, "App Name", singleLine = true, modifier = Modifier.weight(1f))
                ToolTextField(version, { version = it }, "Version", singleLine = true, modifier = Modifier.weight(0.7f))
            }
            ToolTextField(category, { category = it }, "Category Heading", singleLine = true)
            ToolTextField(added, { added = it }, "New Flags (one per line)", minLines = 2, maxLines = 5, monospace = true)
            ToolTextField(updated, { updated = it }, "Updated SubFlags (one per line)", minLines = 2, maxLines = 5, monospace = true)
            ToolTextField(removed, { removed = it }, "Removed Entries (one per line)", minLines = 2, maxLines = 4, monospace = true)
            ToolTextField(notes, { notes = it }, "Notes", minLines = 2, maxLines = 4)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolSecondaryButton("Copy", { status = copyToolText(context, "Changelog", markdown) }, icon = Icons.Default.ContentCopy)
                ToolSecondaryButton("Share", { shareToolText(context, "Feature Changelog", markdown) }, icon = Icons.Default.Share)
                ToolPrimaryButton("Export .md", { exporter.launch("${appName}_$version.md") }, icon = Icons.Default.FileUpload)
            }
        }
        ToolSectionCard("Preview") { ToolMonospaceBox(markdown) }
    }
}

// 30. Flag Collection Manager
@Composable
fun FlagCollectionManagerScreen(toolId: AdvancedToolId, viewModel: MetaToolsViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val theme = LocalMetaTheme.current
    var collections by remember { mutableStateOf(AdvancedToolsStore.loadCollections(context)) }
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var itemsText by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            scope.launch {
                withContext(Dispatchers.IO) { readUriTextSafe(context, it) }.onSuccess { raw ->
                    runCatching {
                        val arr = JSONArray(raw)
                        val loaded = (0 until arr.length()).map { i ->
                            val o = arr.getJSONObject(i)
                            val list = o.optJSONArray("items")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()
                            FlagCollectionRecord(UUID.randomUUID().toString(), o.optString("name", "Imported"), o.optString("description"), list)
                        }
                        collections = loaded + collections
                        AdvancedToolsStore.saveCollections(context, collections)
                        status = "Imported ${loaded.size} collection(s)."
                    }.onFailure { error = "Invalid collections JSON." }
                }
            }
        }
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let {
            scope.launch {
                val arr = JSONArray()
                collections.forEach { c -> arr.put(JSONObject().put("name", c.name).put("description", c.description).put("items", JSONArray(c.items))) }
                withContext(Dispatchers.IO) { writeUriTextSafe(context, it, arr.toString(2)) }.onSuccess { status = "Exported collections JSON." }
            }
        }
    }

    AdvancedToolScaffold(toolId, onBack, modifier, statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null }) {
        ToolSectionCard("Create Collection") {
            ToolTextField(name, { name = it }, "Collection Name", singleLine = true)
            ToolTextField(desc, { desc = it }, "Description", singleLine = true)
            ToolTextField(itemsText, { itemsText = it }, "Flags / SubFlags (one per line)", minLines = 3, maxLines = 6, monospace = true)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolPrimaryButton("Save", {
                    if (name.isNotBlank()) {
                        val list = itemsText.lines().map { it.trim() }.filter { it.isNotEmpty() }
                        val rec = FlagCollectionRecord(UUID.randomUUID().toString(), name.trim(), desc.trim(), list)
                        collections = listOf(rec) + collections
                        AdvancedToolsStore.saveCollections(context, collections)
                        name = ""; desc = ""; itemsText = ""; status = "Saved collection '${rec.name}'."
                    }
                }, icon = Icons.Default.Add)
                ToolSecondaryButton("Import", { importer.launch(arrayOf("application/json", "text/*")) }, icon = Icons.Default.FileOpen)
                ToolSecondaryButton("Export", { exporter.launch("flag_collections.json") }, icon = Icons.Default.FileUpload)
            }
        }
        collections.forEach { c ->
            ToolSectionCard(c.name, "${c.items.size} items • ${c.description}") {
                if (c.items.isNotEmpty()) ToolMonospaceBox(c.items.joinToString("\n"))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToolSecondaryButton("Share", { shareToolText(context, c.name, "${c.name}\n${c.items.joinToString("\n")}") }, icon = Icons.Default.Share)
                    IconButton(onClick = {
                        collections = collections.filterNot { it.id == c.id }
                        AdvancedToolsStore.saveCollections(context, collections)
                    }) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFFF6B6B), modifier = Modifier.size(18.dp)) }
                }
            }
        }
    }
}
