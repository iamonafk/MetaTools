package com.example.ui.screens.devoptions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.devoptions.DevOptionsDiagnosticsEngine
import com.example.data.devoptions.DevOptionsRegistry
import com.example.data.registry.FeatureRegistryEngine
import com.example.model.DevLogLevel
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.DevOptionsViewModel

@Composable
fun DevOptionsDashboardTab(
    viewModel: DevOptionsViewModel
) {
    val theme = LocalMetaTheme.current
    val config by viewModel.config.collectAsStateWithLifecycle()
    val snap by viewModel.diagnostics.collectAsStateWithLifecycle()
    val health by viewModel.moduleHealth.collectAsStateWithLifecycle()
    val recs by viewModel.recommendations.collectAsStateWithLifecycle()
    val logs by viewModel.logs.collectAsStateWithLifecycle()
    val stats by viewModel.usageStats.collectAsStateWithLifecycle()
    var showBuilder by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (snap == null) viewModel.refreshDiagnostics()
    }

    val orderedWidgets = remember(config.dashboardWidgets) {
        config.dashboardWidgets.sortedBy { it.order }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("dev_dashboard_list"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "dash_toolbar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                DevGhostButton(
                    text = "Refresh Live",
                    icon = Icons.Default.Refresh,
                    onClick = { viewModel.refreshDiagnostics() },
                    testTag = "dev_dash_refresh"
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DevGhostButton(
                        text = if (showBuilder) "Hide Builder" else "Widgets",
                        onClick = { showBuilder = !showBuilder }
                    )
                    DevPrimaryButton(
                        text = "Export Report",
                        icon = Icons.Default.Share,
                        onClick = {
                            val r = viewModel.exportDiagnosticReport(redact = true)
                            viewModel.shareText(r, "MetaTools Diagnostic Report (Redacted)")
                        }
                    )
                }
            }
        }

        item(key = "feature_registry_summary") {
            val regStats = remember { FeatureRegistryEngine.computeStats() }
            DevCard {
                DevSectionHeader(
                    title = "Central Feature Registry (5,000 Plan)",
                    subtitle = "${regStats.totalUniqueRegistered} audited / ${regStats.totalTarget} target • ${regStats.duplicateIdsCount} duplicates"
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Tested: ${regStats.testedCount} • Impl: ${regStats.implementedCount} • Planned: ${regStats.plannedCount} • Unsupported: ${regStats.unsupportedCount} • No Tests: ${regStats.missingTestsCount}",
                    color = theme.textSecondary,
                    fontSize = theme.scaledSp(11.5f)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Linked sub-catalogs (separate): Dev Options ${regStats.linkedSubCatalogs.devOptionsSettings} • Direct ${regStats.linkedSubCatalogs.directLocalControls} • Themes ${regStats.linkedSubCatalogs.themeFeatures} • Tools ${regStats.linkedSubCatalogs.advancedToolsCount}",
                    color = theme.textTertiary,
                    fontSize = theme.scaledSp(10.5f)
                )
            }
        }

        if (showBuilder) {
            item(key = "widget_builder") {
                DevCard {
                    DevSectionHeader(
                        title = "Dashboard Widget Builder",
                        subtitle = "Reorder or hide live diagnostic cards",
                        trailing = {
                            DevGhostButton("Reset", onClick = { viewModel.resetDashboardLayout() })
                        }
                    )
                    Spacer(Modifier.height(6.dp))
                    orderedWidgets.forEach { w ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(w.title, color = theme.textPrimary, fontSize = theme.scaledSp(12f), modifier = Modifier.weight(1f))
                            IconButton(onClick = { viewModel.moveWidget(w.id, -1) }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Default.ArrowUpward, contentDescription = "Move up", tint = theme.textSecondary, modifier = Modifier.size(16.dp))
                            }
                            IconButton(onClick = { viewModel.moveWidget(w.id, 1) }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Default.ArrowDownward, contentDescription = "Move down", tint = theme.textSecondary, modifier = Modifier.size(16.dp))
                            }
                            IconButton(onClick = { viewModel.toggleWidgetVisibility(w.id) }, modifier = Modifier.size(48.dp)) {
                                Icon(
                                    if (w.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = "Toggle visibility",
                                    tint = if (w.visible) theme.accent else theme.textTertiary,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        items(orderedWidgets.filter { it.visible }, key = { "w_${it.id}" }) { widget ->
            when (widget.id) {
                "system_summary" -> DevCard {
                    DevSectionHeader("System Summary", "Live Android telemetry (real public APIs)")
                    Spacer(Modifier.height(8.dp))
                    if (snap == null) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = theme.accent)
                    } else {
                        val s = snap!!
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DevStatTile("App", "v${s.appVersion}", Modifier.weight(1f), "code ${s.versionCode}", theme.accent)
                            DevStatTile("Android", "${s.androidRelease}", Modifier.weight(1f), "API ${s.sdkInt}")
                            DevStatTile("Model", s.model.take(12), Modifier.weight(1f), s.manufacturer)
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DevStatTile("Catalog", "${DevOptionsRegistry.totalSettings()}", Modifier.weight(1f), "${DevOptionsRegistry.totalCategories()} cats")
                            DevStatTile("Modified", "${viewModel.modifiedCount()}", Modifier.weight(1f), "vs defaults", theme.warningColor)
                            DevStatTile("Jobs / Err", "${s.activeJobsCount} / ${s.recentErrorsCount}", Modifier.weight(1f), "${s.activeThreads} threads")
                        }
                    }
                }

                "memory_storage" -> snap?.let { s ->
                    val heapRatio = (s.heapUsedBytes.toFloat() / s.heapMaxBytes.coerceAtLeast(1L)).coerceIn(0f, 1f)
                    DevCard {
                        DevSectionHeader("Memory, Storage & Battery")
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "JVM Heap: ${DevOptionsDiagnosticsEngine.formatBytes(s.heapUsedBytes)} / ${DevOptionsDiagnosticsEngine.formatBytes(s.heapMaxBytes)} (${(heapRatio * 100).toInt()}%)",
                            color = theme.textSecondary,
                            fontSize = theme.scaledSp(11.5f)
                        )
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { heapRatio },
                            modifier = Modifier.fillMaxWidth(),
                            color = if (heapRatio > 0.8f) theme.errorColor else theme.accent,
                            trackColor = theme.border
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DevStatTile("Free RAM", DevOptionsDiagnosticsEngine.formatBytes(s.availableRamBytes), Modifier.weight(1f), if (s.isLowMemory) "LOW MEM" else "OK")
                            DevStatTile("App Cache", DevOptionsDiagnosticsEngine.formatBytes(s.appCacheBytes), Modifier.weight(1f), "Dev: ${DevOptionsDiagnosticsEngine.formatBytes(s.devOptionsBytes)}")
                            DevStatTile(
                                "Battery",
                                s.batteryLevelPct?.let { "$it%" } ?: "N/A",
                                Modifier.weight(1f),
                                if (s.isPowerSaveMode) "Power Save" else if (s.isCharging == true) "Charging" else "Normal"
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        DevKeyValueRow("Free Volume Disk", "${DevOptionsDiagnosticsEngine.formatBytes(s.freeDiskBytes)} / ${DevOptionsDiagnosticsEngine.formatBytes(s.totalDiskBytes)}")
                        DevKeyValueRow("Native Heap", DevOptionsDiagnosticsEngine.formatBytes(s.nativeHeapBytes))
                    }
                }

                "display_render" -> snap?.let { s ->
                    DevCard {
                        DevSectionHeader("Display & Rendering")
                        Spacer(Modifier.height(6.dp))
                        DevKeyValueRow("Resolution", "${s.displayWidthPx} x ${s.displayHeightPx} px")
                        DevKeyValueRow("Density", "${s.densityDpi} dpi (${s.density}x) • Font ${s.fontScale}x")
                        DevKeyValueRow("Refresh Rate", "${"%.1f".format(s.refreshRateHz)} Hz (modes: ${s.supportedRefreshRates.joinToString { "%.0f".format(it) }} Hz)")
                        DevKeyValueRow("Rotation", "${s.rotationDegrees}° • Locale ${s.activeLocale}")
                    }
                }

                "module_health" -> DevCard {
                    DevSectionHeader("Module Health Checklist", "${health.size} subsystems verified")
                    Spacer(Modifier.height(6.dp))
                    health.forEach { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, color = theme.textPrimary, fontSize = theme.scaledSp(12f))
                                Text(item.detail, color = theme.textTertiary, fontSize = theme.scaledSp(10.5f))
                            }
                            DevBadge(
                                item.status,
                                if (item.status == "HEALTHY") theme.successColor else theme.warningColor
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                }

                "quick_actions" -> DevCard {
                    DevSectionHeader("Quick Actions")
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DevGhostButton(text = "Console", onClick = { viewModel.openTool("console") }, modifier = Modifier.weight(1f), icon = Icons.Default.Terminal)
                        DevGhostButton(text = "Self-Test", onClick = { viewModel.executeAction("run_test_suite") }, modifier = Modifier.weight(1f), icon = Icons.Default.BugReport)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DevGhostButton(text = "Benchmarks", onClick = { viewModel.executeAction("open_benchmark_lab") }, modifier = Modifier.weight(1f), icon = Icons.Default.Speed)
                        DevGhostButton(text = "Clear Cache", onClick = { viewModel.clearCacheCategory(null) }, modifier = Modifier.weight(1f), icon = Icons.Default.CleaningServices)
                    }
                }

                "recommendations" -> if (recs.isNotEmpty()) DevCard {
                    DevSectionHeader("Optimization Recommendations")
                    Spacer(Modifier.height(6.dp))
                    recs.forEach { rec ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rec.title, color = theme.textPrimary, fontSize = theme.scaledSp(12f))
                                Text(rec.reason, color = theme.textSecondary, fontSize = theme.scaledSp(10.5f))
                            }
                            DevGhostButton("Apply", onClick = {
                                viewModel.setValue(rec.settingId, rec.suggestedValue, source = "Recommendation")
                            })
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                }

                "recent_errors" -> {
                    val errs = logs.filter { it.level.priority >= DevLogLevel.WARNING.priority }.take(5)
                    DevCard {
                        DevSectionHeader("Recent Errors & Warnings", "${errs.size} shown")
                        Spacer(Modifier.height(4.dp))
                        if (errs.isEmpty()) {
                            Text("No internal warnings or errors recorded.", color = theme.successColor, fontSize = theme.scaledSp(11.5f))
                        } else {
                            errs.forEach { e ->
                                Text(
                                    "[${e.level.short}] ${e.tag}: ${e.message}",
                                    color = if (e.level == DevLogLevel.ERROR) theme.errorColor else theme.warningColor,
                                    fontSize = theme.scaledSp(11f)
                                )
                            }
                        }
                    }
                }

                "workspace" -> DevCard {
                    DevSectionHeader("Personal Workspace", "Pinned & favorite counts")
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DevStatTile("Favorites", "${config.favorites.size}", Modifier.weight(1f))
                        DevStatTile("Pinned", "${config.pinned.size}", Modifier.weight(1f))
                        DevStatTile("Recents", "${config.recentlyModified.size}", Modifier.weight(1f))
                    }
                }

                "usage_analytics" -> DevCard {
                    DevSectionHeader(
                        "Local Usage Analytics",
                        if (stats.trackingEnabled) "Stored on-device only (zero telemetry)" else "Tracking disabled",
                        trailing = {
                            DevGhostButton("Wipe", onClick = { viewModel.resetUsageAnalytics() })
                        }
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DevStatTile("Opens", "${stats.totalOpens}", Modifier.weight(1f))
                        DevStatTile("Searches", "${stats.totalSearches}", Modifier.weight(1f))
                        DevStatTile("Changes", "${stats.totalChanges}", Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DevStatTile("Diag Runs", "${stats.totalDiagnosticsRuns}", Modifier.weight(1f))
                        DevStatTile("Console", "${stats.totalConsoleCommands}", Modifier.weight(1f))
                        DevStatTile("Tests", "${stats.totalTestsRun}", Modifier.weight(1f))
                    }
                }
            }
        }
        item { Spacer(Modifier.height(28.dp)) }
    }
}
