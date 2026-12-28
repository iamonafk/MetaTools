package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.registry.FeatureRegistryCatalog
import com.example.data.registry.FeatureRegistryEngine
import com.example.model.FeatureModuleId
import com.example.model.FeatureRecord
import com.example.model.FeatureRegistryQuickFilter
import com.example.model.FeatureRegistryStats
import com.example.model.FeatureStatus
import com.example.model.ModuleAuditSummary
import com.example.ui.screens.tools.formatToolTimestamp
import com.example.ui.screens.tools.writeUriTextSafe
import com.example.ui.theme.LocalMetaTheme
import kotlinx.coroutines.delay

@Composable
fun FeatureRegistryDashboardScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current

    BackHandler(onBack = onBack)

    LaunchedEffect(Unit) {
        FeatureRegistryEngine.ensurePrefsLoaded(context)
    }

    val prefs by FeatureRegistryEngine.prefsFlow.collectAsStateWithLifecycle()
    val allRecords = remember { FeatureRegistryCatalog.allRecords }
    val stats = remember(allRecords) { FeatureRegistryEngine.computeStats(allRecords) }

    var rawQuery by rememberSaveable { mutableStateOf("") }
    var debouncedQuery by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(rawQuery) {
        delay(150L)
        debouncedQuery = rawQuery
    }

    var selectedModuleId by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedModule = remember(selectedModuleId) {
        selectedModuleId?.let { FeatureModuleId.fromId(it) }
    }
    var selectedStatusName by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedStatus = remember(selectedStatusName) {
        selectedStatusName?.let { n -> FeatureStatus.entries.find { it.name == n } }
    }
    var quickFilterName by rememberSaveable { mutableStateOf(FeatureRegistryQuickFilter.ALL.name) }
    val quickFilter = remember(quickFilterName) {
        FeatureRegistryQuickFilter.entries.find { it.name == quickFilterName } ?: FeatureRegistryQuickFilter.ALL
    }
    var noPermOnly by rememberSaveable { mutableStateOf(false) }
    var showModulesMatrix by rememberSaveable { mutableStateOf(false) }
    var showExportMenu by remember { mutableStateOf(false) }
    var showAuditNote by remember { mutableStateOf(false) }
    var pendingExportFormat by remember { mutableStateOf("json") }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var expandedIds by remember { mutableStateOf(setOf<String>()) }

    val filteredRecords = remember(allRecords, debouncedQuery, selectedModule, selectedStatus, quickFilter, noPermOnly, prefs) {
        FeatureRegistryEngine.filterRecords(
            records = allRecords,
            query = debouncedQuery,
            selectedModule = selectedModule,
            selectedStatus = selectedStatus,
            quickFilter = quickFilter,
            requiresNoPermissionOnly = noPermOnly,
            prefs = prefs
        )
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        if (uri != null) {
            val content = when (pendingExportFormat) {
                "md" -> FeatureRegistryEngine.exportMarkdown(stats, filteredRecords)
                "csv" -> FeatureRegistryEngine.exportCsv(filteredRecords)
                else -> FeatureRegistryEngine.exportJson(stats, filteredRecords)
            }
            val res = writeUriTextSafe(context, uri, content)
            statusBanner = res.fold(
                onSuccess = { "Exported ${filteredRecords.size} records as ${pendingExportFormat.uppercase()}." },
                onFailure = { "Export failed: ${it.message}" }
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(theme.background)
    ) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(theme.surface)
                .border(0.5.dp, theme.border)
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("button_registry_back")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = theme.textPrimary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Central Feature Registry",
                    color = theme.textPrimary,
                    fontFamily = theme.fontHeading,
                    fontSize = theme.scaledSp(16f),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Askxtylishh • ${stats.totalUniqueRegistered} audited / ${stats.totalTarget} target",
                    color = theme.textSecondary,
                    fontSize = theme.scaledSp(11.5f),
                    maxLines = 1
                )
            }
            IconButton(
                onClick = { showAuditNote = true },
                modifier = Modifier.testTag("button_registry_info")
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = "Audit methodology",
                    tint = theme.textSecondary
                )
            }
            Box {
                IconButton(
                    onClick = { showExportMenu = true },
                    modifier = Modifier.testTag("button_registry_export")
                ) {
                    Icon(
                        imageVector = Icons.Default.FileDownload,
                        contentDescription = "Export inventory report",
                        tint = theme.accent
                    )
                }
                DropdownMenu(
                    expanded = showExportMenu,
                    onDismissRequest = { showExportMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Export JSON Audit Report") },
                        onClick = {
                            showExportMenu = false
                            pendingExportFormat = "json"
                            exportLauncher.launch("metatools_feature_registry.json")
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Export Markdown Summary") },
                        onClick = {
                            showExportMenu = false
                            pendingExportFormat = "md"
                            exportLauncher.launch("metatools_feature_registry.md")
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Export CSV Table") },
                        onClick = {
                            showExportMenu = false
                            pendingExportFormat = "csv"
                            exportLauncher.launch("metatools_feature_registry.csv")
                        }
                    )
                }
            }
        }

        statusBanner?.let { msg ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(theme.accentContainer)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(msg, color = theme.accent, fontSize = 12.sp, modifier = Modifier.weight(1f))
                IconButton(onClick = { statusBanner = null }) {
                    Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = theme.accent, modifier = Modifier.size(18.dp))
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = theme.screenHorizontalPadding, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Honest Feature-Count Dashboard Card
            item(key = "stats_dashboard") {
                RegistryStatsDashboardCard(stats = stats)
            }

            // Linked Sub-Catalogs Card (explicitly separated so nothing is double-counted)
            item(key = "linked_catalogs") {
                val linked = stats.linkedSubCatalogs
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
                    shape = RoundedCornerShape(theme.cardRadius),
                    colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor())
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "LINKED SUB-CATALOGS (NOT DOUBLE-COUNTED)",
                            color = theme.infoColor,
                            fontFamily = theme.fontCategoryHeader,
                            fontSize = theme.scaledSp(10.5f),
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            LinkedMetricMini("Dev Options", "${linked.devOptionsSettings}")
                            LinkedMetricMini("Direct Controls", "${linked.directLocalControls}")
                            LinkedMetricMini("Theme Items", "${linked.themeFeatures}")
                            LinkedMetricMini("Adv. Tools", "${linked.advancedToolsCount}")
                        }
                    }
                }
            }

            // Expandable 18-Module Allocation Matrix
            item(key = "modules_matrix") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
                    shape = RoundedCornerShape(theme.cardRadius),
                    colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor())
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showModulesMatrix = !showModulesMatrix }
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                                .testTag("button_toggle_modules_matrix"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "18-Module Target Allocation Matrix",
                                    color = theme.textPrimary,
                                    fontFamily = theme.fontHeading,
                                    fontSize = theme.scaledSp(13.5f),
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Targets sum strictly to ${stats.totalTarget} • Tap any module to filter",
                                    color = theme.textSecondary,
                                    fontSize = theme.scaledSp(11.5f)
                                )
                            }
                            Icon(
                                imageVector = if (showModulesMatrix) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (showModulesMatrix) "Collapse modules" else "Expand modules",
                                tint = theme.textSecondary
                            )
                        }
                        AnimatedVisibility(visible = showModulesMatrix) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                stats.moduleSummaries.forEach { summary ->
                                    ModuleAllocationRow(
                                        summary = summary,
                                        selected = selectedModule == summary.module,
                                        onClick = {
                                            selectedModuleId = if (selectedModule == summary.module) null else summary.module.id
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Global Feature Search & Filter Controls
            item(key = "search_filters") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rawQuery,
                        onValueChange = { rawQuery = it },
                        placeholder = { Text("Search feature IDs, names, modules, engines...", fontSize = 13.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (rawQuery.isNotEmpty()) {
                                IconButton(onClick = { rawQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = theme.accent,
                            unfocusedBorderColor = theme.border,
                            focusedTextColor = theme.textPrimary,
                            unfocusedTextColor = theme.textPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("registry_search_input")
                    )

                    // Quick filters + No-Permission filter
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FeatureRegistryQuickFilter.entries.forEach { qf ->
                            FilterChip(
                                selected = quickFilter == qf,
                                onClick = { quickFilterName = qf.name },
                                label = { Text(qf.label, fontSize = 11.5.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = theme.accentContainer,
                                    selectedLabelColor = theme.accent
                                )
                            )
                        }
                        FilterChip(
                            selected = noPermOnly,
                            onClick = { noPermOnly = !noPermOnly },
                            label = { Text("No Permission", fontSize = 11.5.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = theme.infoContainer,
                                selectedLabelColor = theme.infoColor
                            )
                        )
                    }

                    // Status filter chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedStatus == null,
                            onClick = { selectedStatusName = null },
                            label = { Text("All Statuses", fontSize = 11.5.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = theme.accentContainer,
                                selectedLabelColor = theme.accent
                            )
                        )
                        FeatureStatus.entries.forEach { st ->
                            FilterChip(
                                selected = selectedStatus == st,
                                onClick = {
                                    selectedStatusName = if (selectedStatus == st) null else st.name
                                },
                                label = { Text(st.label, fontSize = 11.5.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = statusColor(st).copy(alpha = 0.2f),
                                    selectedLabelColor = statusColor(st)
                                )
                            )
                        }
                    }

                    // Active module chip indicator
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Showing ${filteredRecords.size} unique record(s)" +
                                (selectedModule?.let { " in ${it.shortTitle}" } ?: ""),
                            color = theme.textSecondary,
                            fontSize = 12.sp
                        )
                        if (selectedModule != null || selectedStatus != null || rawQuery.isNotEmpty() || noPermOnly || quickFilter != FeatureRegistryQuickFilter.ALL) {
                            TextButton(onClick = {
                                rawQuery = ""
                                debouncedQuery = ""
                                selectedModuleId = null
                                selectedStatusName = null
                                quickFilterName = FeatureRegistryQuickFilter.ALL.name
                                noPermOnly = false
                            }) {
                                Text("Reset", color = theme.accent, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            if (filteredRecords.isEmpty()) {
                item(key = "empty_state") {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
                        shape = RoundedCornerShape(theme.cardRadius),
                        colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor())
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Search, contentDescription = null, tint = theme.textTertiary, modifier = Modifier.size(28.dp))
                            Text("No matching feature records", color = theme.textPrimary, fontWeight = FontWeight.SemiBold)
                            Text("Try clearing filters or searching another keyword.", color = theme.textSecondary, fontSize = 12.sp)
                        }
                    }
                }
            } else {
                items(items = filteredRecords, key = { it.id }) { record ->
                    FeatureRecordCard(
                        record = record,
                        isExpanded = record.id in expandedIds,
                        isFavorite = record.id in prefs.favoriteIds,
                        isPinned = record.id in prefs.pinnedIds,
                        lastOpenedMs = prefs.recentTimestamps[record.id] ?: 0L,
                        onToggleExpand = {
                            val expanding = record.id !in expandedIds
                            expandedIds = if (expanding) expandedIds + record.id else expandedIds - record.id
                            if (expanding) FeatureRegistryEngine.markOpened(context, record.id)
                        },
                        onToggleFavorite = { FeatureRegistryEngine.toggleFavorite(context, record.id) },
                        onTogglePinned = { FeatureRegistryEngine.togglePinned(context, record.id) }
                    )
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showAuditNote) {
        AlertDialog(
            onDismissRequest = { showAuditNote = false },
            containerColor = theme.surface,
            title = {
                Text("Honest Audit Policy", color = theme.textPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    text = "Every record in this registry maps to a unique ID with zero filler or duplicates. " +
                        "Only verified capabilities backed by real code and tests are marked Tested, " +
                        "existing code pending dedicated tests is marked Implemented, " +
                        "future roadmap entries are marked Planned, and impossible or prohibited capabilities " +
                        "(such as private Meta API access or cloud Direct sync) are honestly marked Unsupported.\n\n" +
                        "Existing sub-catalogs (Dev Options, Direct, Themes, and the 60 Advanced Tools) are " +
                        "reported separately so nothing is ever double-counted.",
                    color = theme.textSecondary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
            },
            confirmButton = {
                TextButton(onClick = { showAuditNote = false }) {
                    Text("Got it", color = theme.accent, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun RegistryStatsDashboardCard(stats: FeatureRegistryStats) {
    val theme = LocalMetaTheme.current
    val registeredFraction = (stats.totalUniqueRegistered.toFloat() / stats.totalTarget.coerceAtLeast(1)).coerceIn(0f, 1f)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(theme.cardBorderWidth, theme.accentBorder, RoundedCornerShape(theme.cardRadius))
            .testTag("registry_stats_dashboard"),
        shape = RoundedCornerShape(theme.cardRadius),
        colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor())
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = "PHASE 1 AUDIT INVENTORY",
                        color = theme.accent,
                        fontFamily = theme.fontCategoryHeader,
                        fontSize = theme.scaledSp(10.5f),
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    )
                    Text(
                        text = "${stats.totalUniqueRegistered} / ${stats.totalTarget} Registered",
                        color = theme.textPrimary,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(18f),
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "${stats.remainingToTarget} remaining",
                    color = theme.textSecondary,
                    fontSize = theme.scaledSp(11.5f)
                )
            }

            LinearProgressIndicator(
                progress = { registeredFraction },
                color = theme.accent,
                trackColor = theme.border,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                StatusMetricPill("Tested", stats.testedCount, statusColor(FeatureStatus.TESTED))
                StatusMetricPill("Impl", stats.implementedCount, statusColor(FeatureStatus.IMPLEMENTED))
                StatusMetricPill("In Dev", stats.inDevelopmentCount, statusColor(FeatureStatus.IN_DEVELOPMENT))
                StatusMetricPill("Planned", stats.plannedCount, statusColor(FeatureStatus.PLANNED))
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                StatusMetricPill("Unsup.", stats.unsupportedCount, statusColor(FeatureStatus.UNSUPPORTED))
                StatusMetricPill("Depr.", stats.deprecatedCount, statusColor(FeatureStatus.DEPRECATED))
                StatusMetricPill("Dup IDs", stats.duplicateIdsCount, if (stats.duplicateIdsCount == 0) Color(0xFF00E676) else Color(0xFFFF6B6B))
                StatusMetricPill("No Tests", stats.missingTestsCount, Color(0xFFFFB74D))
            }
        }
    }
}

@Composable
private fun StatusMetricPill(label: String, count: Int, tint: Color) {
    val theme = LocalMetaTheme.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(74.dp)
    ) {
        Text(
            text = "$count",
            color = tint,
            fontFamily = FontFamily.Monospace,
            fontSize = theme.scaledSp(15f),
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            color = theme.textSecondary,
            fontSize = theme.scaledSp(10.5f),
            maxLines = 1
        )
    }
}

@Composable
private fun LinkedMetricMini(label: String, value: String) {
    val theme = LocalMetaTheme.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            color = theme.textPrimary,
            fontFamily = FontFamily.Monospace,
            fontSize = theme.scaledSp(13.5f),
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            color = theme.textTertiary,
            fontSize = theme.scaledSp(10f),
            maxLines = 1
        )
    }
}

@Composable
private fun ModuleAllocationRow(
    summary: ModuleAuditSummary,
    selected: Boolean,
    onClick: () -> Unit
) {
    val theme = LocalMetaTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) theme.accentContainer else theme.cardHover.copy(alpha = 0.45f))
            .border(
                width = if (selected) 1.dp else 0.5.dp,
                color = if (selected) theme.accentBorder else theme.border,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = summary.module.title,
                color = theme.textPrimary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Tested ${summary.testedCount} • Impl ${summary.implementedCount} • Plan ${summary.plannedCount} • Unsup ${summary.unsupportedCount}",
                color = theme.textTertiary,
                fontSize = 10.5.sp
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "${summary.registeredCount}/${summary.targetCount}",
            color = if (selected) theme.accent else theme.textSecondary,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun FeatureRecordCard(
    record: FeatureRecord,
    isExpanded: Boolean,
    isFavorite: Boolean,
    isPinned: Boolean,
    lastOpenedMs: Long,
    onToggleExpand: () -> Unit,
    onToggleFavorite: () -> Unit,
    onTogglePinned: () -> Unit
) {
    val theme = LocalMetaTheme.current
    val badgeColor = statusColor(record.status)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = theme.cardBorderWidth,
                color = if (isPinned) theme.accentBorder else theme.border,
                shape = RoundedCornerShape(theme.cardRadius)
            )
            .clickable(onClick = onToggleExpand)
            .testTag("feature_record_${record.id}"),
        shape = RoundedCornerShape(theme.cardRadius),
        colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor())
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = record.id,
                    color = theme.accent,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(badgeColor.copy(alpha = 0.16f))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = record.status.label,
                        color = badgeColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onTogglePinned) {
                    Icon(
                        imageVector = if (isPinned) Icons.Default.PushPin else Icons.Outlined.PushPin,
                        contentDescription = if (isPinned) "Unpin feature" else "Pin feature",
                        tint = if (isPinned) theme.accent else theme.textTertiary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = if (isFavorite) "Remove favorite" else "Add favorite",
                        tint = if (isFavorite) theme.accent else theme.textTertiary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Text(
                text = record.name,
                color = theme.textPrimary,
                fontFamily = theme.fontHeading,
                fontSize = theme.scaledSp(13.5f),
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "${record.module.shortTitle} • ${record.category} • Phase ${record.phase}",
                color = theme.textTertiary,
                fontSize = 11.sp
            )
            Text(
                text = record.description,
                color = theme.textSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(theme.cardHover.copy(alpha = 0.55f))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    DetailLine("Dependencies", record.dependencies)
                    DetailLine("Permissions", record.requiredPermissions)
                    DetailLine("Compatibility", record.compatibility)
                    DetailLine("Error Handling", record.errorHandling)
                    DetailLine("Test Coverage", record.testCoverage)
                    if (lastOpenedMs > 0L) {
                        DetailLine("Last Inspected", formatToolTimestamp(lastOpenedMs))
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    val theme = LocalMetaTheme.current
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "$label: ",
            color = theme.textTertiary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(104.dp)
        )
        Text(
            text = value,
            color = theme.textPrimary,
            fontSize = 11.sp,
            modifier = Modifier.weight(1f)
        )
    }
}

private fun statusColor(status: FeatureStatus): Color = when (status) {
    FeatureStatus.TESTED -> Color(0xFF00E676)
    FeatureStatus.IMPLEMENTED -> Color(0xFF4FC3F7)
    FeatureStatus.IN_DEVELOPMENT -> Color(0xFFFFB74D)
    FeatureStatus.PLANNED -> Color(0xFFB39DDB)
    FeatureStatus.UNSUPPORTED -> Color(0xFFFF6B6B)
    FeatureStatus.DEPRECATED -> Color(0xFF90A4AE)
}
