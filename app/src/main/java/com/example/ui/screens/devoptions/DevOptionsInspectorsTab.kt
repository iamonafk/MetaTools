package com.example.ui.screens.devoptions

import android.content.res.Configuration
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.devoptions.DevOptionsDiagnosticsEngine
import com.example.data.devoptions.DevOptionsRegistry
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.DevOptionsViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DevOptionsInspectorsTab(
    viewModel: DevOptionsViewModel
) {
    val theme = LocalMetaTheme.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val cfg = LocalConfiguration.current
    val activeSub by viewModel.activeInspectorSubKey.collectAsStateWithLifecycle()
    val snap by viewModel.diagnostics.collectAsStateWithLifecycle()
    val dbReport by viewModel.dbReport.collectAsStateWithLifecycle()
    val cacheStats by viewModel.cacheStats.collectAsStateWithLifecycle()
    val files by viewModel.fileList.collectAsStateWithLifecycle()
    val fileRoot by viewModel.selectedFileRoot.collectAsStateWithLifecycle()
    val perms by viewModel.permissions.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.refreshDiagnostics()
        viewModel.refreshInspectorData()
    }

    val subTabs = remember {
        listOf(
            "app" to "App",
            "ui" to "UI/Insets",
            "contrast" to "Contrast",
            "flags" to "Flags",
            "backup" to "Backup",
            "files" to "Files",
            "db" to "Database",
            "cache" to "Cache",
            "perms" to "Perms",
            "compat" to "Compat",
            "locale" to "Locale/Deps"
        )
    }

    Column(modifier = Modifier.fillMaxSize().testTag("dev_inspectors_tab")) {
        Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
            DevMiniChipRow(
                items = subTabs,
                selectedKey = activeSub,
                onSelect = { viewModel.openInspector(it) },
                tagPrefix = "dev_insp"
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (activeSub) {
                "app" -> item {
                    DevCard {
                        DevSectionHeader("App & Build Inspector")
                        Spacer(Modifier.height(6.dp))
                        snap?.let { s ->
                            DevKeyValueRow("Package ID", s.packageId)
                            DevKeyValueRow("Version", "${s.appVersion} (code ${s.versionCode})")
                            DevKeyValueRow("Build Type", if (s.isDebugBuild) "DEBUG" else "RELEASE")
                            DevKeyValueRow("Android OS", "${s.androidRelease} (API ${s.sdkInt})")
                            DevKeyValueRow("Security Patch", s.securityPatch)
                            DevKeyValueRow("Device", "${s.manufacturer} ${s.model}")
                            DevKeyValueRow("Hardware", s.hardware)
                            DevKeyValueRow("ABIs", s.supportedAbis)
                            DevKeyValueRow("CPU / Threads", "${s.cpuCores} cores • ${s.activeThreads} active")
                            DevKeyValueRow("Memory Class", "${s.memoryClassMb} MB (large ${s.largeMemoryClassMb} MB)")
                        } ?: Text("Loading...", color = theme.textSecondary)
                        Spacer(Modifier.height(8.dp))
                        DevGhostButton("Open Android App Info", onClick = { viewModel.openAndroidAppSettings() })
                    }
                }

                "ui" -> {
                    item {
                        val topPx = WindowInsets.statusBars.getTop(density)
                        val botPx = WindowInsets.navigationBars.getBottom(density)
                        DevCard {
                            DevSectionHeader("Layout, Density & Window Insets")
                            Spacer(Modifier.height(6.dp))
                            DevKeyValueRow("Screen dp", "${cfg.screenWidthDp} x ${cfg.screenHeightDp} dp")
                            DevKeyValueRow("Orientation", if (cfg.orientation == Configuration.ORIENTATION_LANDSCAPE) "Landscape" else "Portrait")
                            DevKeyValueRow("Density", "${density.density}x • FontScale ${density.fontScale}x")
                            DevKeyValueRow("Status Bar Inset", "$topPx px")
                            DevKeyValueRow("Nav Bar Inset", "$botPx px")
                            DevKeyValueRow("Card / Button Radius", "${theme.cardRadius} / ${theme.buttonRadius}")
                            DevKeyValueRow("Horizontal Padding", "${theme.screenHorizontalPadding}")
                            DevKeyValueRow("Dynamic Theme Bg", "#%06X".format(theme.background.toArgb() and 0xFFFFFF))
                        }
                    }
                    item {
                        DevCard {
                            DevSectionHeader("Supplied XML Icon Inspector", "Original MetaTools vector & brand assets")
                            Spacer(Modifier.height(8.dp))
                            val icons = listOf(
                                R.drawable.ic_home to "ic_home",
                                R.drawable.ic_flags to "ic_flags",
                                R.drawable.ic_tools to "ic_tools",
                                R.drawable.ic_profile to "ic_profile",
                                R.drawable.ic_search to "ic_search",
                                R.drawable.ic_settings to "ic_settings"
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                icons.forEach { (resId, name) ->
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(theme.cardHover)
                                                .border(1.dp, theme.border, RoundedCornerShape(10.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(painterResource(resId), contentDescription = name, tint = theme.accent, modifier = Modifier.size(22.dp))
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(name.removePrefix("ic_"), color = theme.textTertiary, fontSize = theme.scaledSp(9.5f))
                                    }
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Image(
                                    painter = painterResource(R.drawable.ic_metatools_logo),
                                    contentDescription = "MetaTools logo",
                                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(8.dp))
                                )
                                Spacer(Modifier.width(10.dp))
                                Text("ic_metatools_logo • Verified active theme asset", color = theme.textSecondary, fontSize = theme.scaledSp(11.5f))
                            }
                        }
                    }
                }

                "contrast" -> item {
                    val pairs = listOf(
                        DevOptionsDiagnosticsEngine.evaluateThemeContrast("Primary Text / Bg", theme.textPrimary.toArgb().toLong(), theme.background.toArgb().toLong()),
                        DevOptionsDiagnosticsEngine.evaluateThemeContrast("Secondary Text / Card", theme.textSecondary.toArgb().toLong(), theme.cardContainerColor().toArgb().toLong()),
                        DevOptionsDiagnosticsEngine.evaluateThemeContrast("Accent / Bg", theme.accent.toArgb().toLong(), theme.background.toArgb().toLong()),
                        DevOptionsDiagnosticsEngine.evaluateThemeContrast("Black Text / Accent", 0xFF000000L, theme.accent.toArgb().toLong()),
                        DevOptionsDiagnosticsEngine.evaluateThemeContrast("White / Pure Black", 0xFFFFFFFFL, 0xFF000000L)
                    )
                    DevCard {
                        DevSectionHeader("WCAG 2.1 Color Contrast Analyzer", "Live ratios for the active MetaTools theme")
                        Spacer(Modifier.height(8.dp))
                        pairs.forEach { res ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(theme.cardHover)
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(res.label, color = theme.textPrimary, fontSize = theme.scaledSp(12f), fontWeight = FontWeight.SemiBold)
                                    Text("${res.fgHex} on ${res.bgHex}", color = theme.textTertiary, fontFamily = FontFamily.Monospace, fontSize = theme.scaledSp(10f))
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        "${"%.2f".format(res.ratio)}:1",
                                        color = if (res.passAA) theme.successColor else theme.warningColor,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        DevBadge(if (res.passAAA) "AAA" else if (res.passAA) "AA" else if (res.passLargeAA) "AA-LG" else "FAIL",
                                            if (res.passAA) theme.successColor else if (res.passLargeAA) theme.warningColor else theme.errorColor)
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                        }
                    }
                }

                "flags" -> item {
                    val coreCats = DevOptionsRegistry.categories.count { !it.isExtended }
                    val extCats = DevOptionsRegistry.categories.count { it.isExtended }
                    val expCount = DevOptionsRegistry.settings.count { it.isExperimental }
                    val unsupCount = DevOptionsRegistry.settings.count { !it.isSupportedOnDevice }
                    DevCard {
                        DevSectionHeader("Flag & Developer Catalog Inspector")
                        Spacer(Modifier.height(6.dp))
                        DevKeyValueRow("Total Dev Settings", "${DevOptionsRegistry.totalSettings()}")
                        DevKeyValueRow("Core / Extended", "${DevOptionsRegistry.coreCount} / ${DevOptionsRegistry.extendedCount}")
                        DevKeyValueRow("Categories (Core/Ext)", "$coreCats / $extCats (${DevOptionsRegistry.totalCategories()} total)")
                        DevKeyValueRow("Duplicate IDs", "${DevOptionsRegistry.duplicateIdsDetected().size}", valueColor = theme.successColor)
                        DevKeyValueRow("Experimental Items", "$expCount")
                        DevKeyValueRow("Unsupported on Device", "$unsupCount")
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Instagram MetaConfig mapping flags remain read-only inside Developer Options to prevent accidental mutation of user flag presets.",
                            color = theme.textSecondary,
                            fontSize = theme.scaledSp(11.5f)
                        )
                    }
                }

                "backup" -> item {
                    DevCard {
                        DevSectionHeader("Backup & Storage Isolation Inspector")
                        Spacer(Modifier.height(6.dp))
                        DevKeyValueRow("Dev Config Location", "filesDir/developer_options/")
                        DevKeyValueRow("User Backups Impacted", "NONE (Strictly isolated)", valueColor = theme.successColor)
                        DevKeyValueRow("Supported Formats", "JSON (.json), iBackup (.ibackup)")
                        DevKeyValueRow("Dev Folder Size", snap?.let { DevOptionsDiagnosticsEngine.formatBytes(it.devOptionsBytes) } ?: "Scanning...")
                        DevKeyValueRow("Schema Version", "v2 (SHA-256 checksum verified)")
                    }
                }

                "files" -> {
                    item {
                        DevMiniChipRow(
                            items = listOf(
                                "filesDir" to "files/",
                                "dev_options" to "developer_options/",
                                "cacheDir" to "cache/",
                                "ext_cache" to "ext_cache/"
                            ),
                            selectedKey = fileRoot,
                            onSelect = { viewModel.selectFileRoot(it) },
                            tagPrefix = "dev_fileroot"
                        )
                    }
                    if (files.isEmpty()) {
                        item { DevCard { Text("No files found in $fileRoot.", color = theme.textSecondary) } }
                    } else {
                        items(files.take(60), key = { it.relativePath }) { f ->
                            val dateStr = remember(f.lastModified) {
                                SimpleDateFormat("MM-dd HH:mm", Locale.US).format(Date(f.lastModified))
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(theme.cardContainerColor())
                                    .border(1.dp, theme.border, RoundedCornerShape(10.dp))
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(f.relativePath, color = theme.textPrimary, fontFamily = FontFamily.Monospace, fontSize = theme.scaledSp(11f))
                                    Text("${f.extension} • $dateStr${if (f.isTemp) " • temp" else ""}", color = theme.textTertiary, fontSize = theme.scaledSp(10f))
                                }
                                Text(DevOptionsDiagnosticsEngine.formatBytes(f.bytes), color = theme.accent, fontFamily = FontFamily.Monospace, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                "db" -> item {
                    DevCard {
                        DevSectionHeader(
                            "Room Database Inspector",
                            "metatools_cache.db (Read-only telemetry)",
                            trailing = {
                                DevGhostButton("Refresh", icon = Icons.Default.Refresh, onClick = { viewModel.refreshInspectorData() })
                            }
                        )
                        Spacer(Modifier.height(6.dp))
                        dbReport?.let { rep ->
                            DevKeyValueRow("Schema Version", "v${rep.schemaVersion}")
                            DevKeyValueRow("DB / WAL Size", "${DevOptionsDiagnosticsEngine.formatBytes(rep.dbFileBytes)} / ${DevOptionsDiagnosticsEngine.formatBytes(rep.walBytes)}")
                            DevKeyValueRow("PRAGMA quick_check", rep.integrityResult, valueColor = if (rep.integrityResult == "ok") theme.successColor else theme.warningColor)
                            DevKeyValueRow("Query Time", "${rep.queryDurationMs} ms")
                            Spacer(Modifier.height(8.dp))
                            rep.tables.forEach { t ->
                                DevKeyValueRow(t.tableName, "${t.rowCount} rows (${t.indexCount} idx)")
                            }
                        } ?: Text("Inspecting database...", color = theme.textSecondary)
                    }
                }

                "cache" -> item {
                    DevCard {
                        DevSectionHeader(
                            "Cache Inspector",
                            "Breakdown & safe temp cleanup",
                            trailing = {
                                DevPrimaryButton("Clear Safe", icon = Icons.Default.CleaningServices, onClick = { viewModel.clearCacheCategory(null) })
                            }
                        )
                        Spacer(Modifier.height(8.dp))
                        cacheStats.forEach { c ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(theme.cardHover)
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(c.label, color = theme.textPrimary, fontSize = theme.scaledSp(12f), fontWeight = FontWeight.SemiBold)
                                    Text("${c.relativePath} • ${c.fileCount} files (${c.expiredCount} expired)", color = theme.textTertiary, fontSize = theme.scaledSp(10f))
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(DevOptionsDiagnosticsEngine.formatBytes(c.bytes), color = theme.accent, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                                    DevGhostButton("Clear", onClick = { viewModel.clearCacheCategory(c.id) })
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                        }
                    }
                }

                "perms" -> item {
                    DevCard {
                        DevSectionHeader("Permission Inspector", "Honest Android manifest & OS restrictions")
                        Spacer(Modifier.height(8.dp))
                        perms.forEach { p ->
                            val col = when (p.status) {
                                "GRANTED" -> theme.successColor
                                "DENIED" -> theme.warningColor
                                "RESTRICTED" -> theme.errorColor
                                else -> theme.textTertiary
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(p.label, color = theme.textPrimary, fontSize = theme.scaledSp(12f), fontWeight = FontWeight.SemiBold)
                                    Text("${p.name} • ${p.protection}", color = theme.textTertiary, fontFamily = FontFamily.Monospace, fontSize = theme.scaledSp(9.5f))
                                    Text(p.explanation, color = theme.textSecondary, fontSize = theme.scaledSp(10.5f))
                                }
                                DevBadge(p.status, col)
                            }
                        }
                    }
                }

                "compat" -> item {
                    val features = listOf(
                        "Material Dynamic Color (API 31+)" to (android.os.Build.VERSION.SDK_INT >= 31),
                        "Predictive Back (API 33+)" to (android.os.Build.VERSION.SDK_INT >= 33),
                        "Notification Channels (API 26+)" to (android.os.Build.VERSION.SDK_INT >= 26),
                        "Android Edge-to-Edge" to true,
                        "Storage Access Framework (SAF)" to true,
                        "Scoped Developer Storage" to true
                    )
                    DevCard {
                        DevSectionHeader("Feature Compatibility Matrix", "Evaluated on API ${android.os.Build.VERSION.SDK_INT}")
                        Spacer(Modifier.height(6.dp))
                        features.forEach { (label, supported) ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(label, color = theme.textPrimary, fontSize = theme.scaledSp(12f))
                                DevBadge(if (supported) "SUPPORTED" else "UNSUPPORTED", if (supported) theme.successColor else theme.errorColor)
                            }
                        }
                    }
                }

                "locale" -> item {
                    DevCard {
                        DevSectionHeader("Localization & Dependencies")
                        Spacer(Modifier.height(6.dp))
                        DevKeyValueRow("Active Locale", Locale.getDefault().toLanguageTag())
                        DevKeyValueRow("Layout Direction", if (cfg.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL) "RTL" else "LTR")
                        DevKeyValueRow("Time Zone", java.util.TimeZone.getDefault().id)
                        DevKeyValueRow("Package", context.packageName)
                        Spacer(Modifier.height(8.dp))
                        Text("Module Dependency Graph", color = theme.textTertiary, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "HomeScreen → DevOptionsViewModel (stealth long-press)\n" +
                                "DevOptionsViewModel → Registry + SearchEngine + Storage\n" +
                                "DevOptionsDiagnosticsEngine → Build / ActivityManager / Room\n" +
                                "DevOptionsToolsEngine → Console / JSON / Benchmarks / Tests",
                            color = theme.textSecondary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = theme.scaledSp(10.5f)
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(28.dp)) }
        }
    }
}
