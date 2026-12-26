package com.example.ui.screens.tools

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.direct.DirectMediaManager
import com.example.data.theme.ThemeFontManager
import com.example.data.theme.ThemePresetCatalog
import com.example.data.tools.AndroidSystemToolsEngine
import com.example.data.tools.ApkInspectionReport
import com.example.data.tools.StorageBucketInfo
import com.example.model.RegisteredFontEntry
import com.example.data.tools.VisibleAppPermissions
import com.example.model.AdvancedToolId
import com.example.model.ThemePresetId
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.ThemeEngineController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// 41. APK Information Viewer
@Composable
fun ApkInfoViewerScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val theme = LocalMetaTheme.current
    var report by remember { mutableStateOf<ApkInspectionReport?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            loading = true; error = null
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    AndroidSystemToolsEngine.inspectApkFromUri(context, it, queryUriDisplayName(context, it))
                }
                res.onSuccess { report = it }.onFailure { error = it.message }
                loading = false
            }
        }
    }

    AdvancedToolScaffold(toolId, onBack, modifier, isLoading = loading, errorMessage = error, onDismissMessages = { error = null }) {
        ToolSectionCard("Select APK File", "Zero-permission inspection via Storage Access Framework. Temp copy is removed immediately after parsing.") {
            ToolPrimaryButton("Pick APK File", { picker.launch(arrayOf("application/vnd.android.package-archive", "*/*")) }, icon = Icons.Default.FileOpen)
        }
        report?.let { r ->
            ToolSectionCard(r.appLabel, r.packageName) {
                ToolKeyValueRow("File Name", r.fileName)
                ToolKeyValueRow("Size", DirectMediaManager.formatBytes(r.fileSizeBytes))
                ToolKeyValueRow("Version Name", r.versionName)
                ToolKeyValueRow("Version Code", "${r.versionCode}")
                ToolKeyValueRow("Min SDK", r.minSdk)
                ToolKeyValueRow("Target SDK", r.targetSdk)
                ToolKeyValueRow("Native ABIs", r.abis.joinToString(", "))
                ToolKeyValueRow("Cert SHA-256", r.certSha256.take(36) + if (r.certSha256.length > 36) "…" else "")
            }
            ToolSectionCard("Declared Permissions (${r.permissions.size})") {
                if (r.permissions.isEmpty()) Text("No permissions declared.", color = theme.textSecondary, fontSize = 12.sp)
                else ToolMonospaceBox(r.permissions.joinToString("\n"))
            }
        } ?: ToolEmptyState(Icons.Default.FileOpen, "No APK inspected", "Choose a local `.apk` file to view package metadata, SDKs, ABIs, permissions, and signing certificate.")
    }
}

// 42. App Permission Viewer
@Composable
fun AppPermissionViewerScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    var apps by remember { mutableStateOf<List<VisibleAppPermissions>>(emptyList()) }
    var search by remember { mutableStateOf("") }
    var expandedPkg by remember { mutableStateOf<String?>(context.packageName) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) { AndroidSystemToolsEngine.listVisiblePackagePermissions(context) }
        loading = false
    }

    val filtered = remember(apps, search) {
        val q = search.trim().lowercase()
        apps.filter { q.isEmpty() || it.appLabel.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
    }

    AdvancedToolScaffold(toolId, onBack, modifier, isLoading = loading) {
        ToolSectionCard("Package Visibility Notice", "Respects Android 11+ visibility rules (no QUERY_ALL_PACKAGES). Shows ${apps.size} visible package(s).") {
            ToolTextField(search, { search = it }, "Search visible apps", singleLine = true)
        }
        filtered.take(40).forEach { app ->
            val isOpen = expandedPkg == app.packageName
            ToolSectionCard(app.appLabel, "${app.packageName} • v${app.versionName} • ${app.requestedPermissions.size} perm(s)") {
                ToolSecondaryButton(if (isOpen) "Hide Permissions" else "Show Permissions", { expandedPkg = if (isOpen) null else app.packageName })
                if (isOpen) {
                    if (app.requestedPermissions.isEmpty()) Text("No requested permissions.", color = theme.textSecondary, fontSize = 12.sp)
                    app.requestedPermissions.forEach { (perm, granted) ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(perm.removePrefix("android.permission."), color = theme.textPrimary, fontFamily = FontFamily.Monospace, fontSize = 11.5.sp, modifier = Modifier.weight(1f))
                            ToolBadgeChip(if (granted) "GRANTED" else "DENIED", if (granted) Color(0xFF4CAF50) else Color(0xFFFFB74D))
                        }
                    }
                }
            }
        }
    }
}

// 43. Device Information
@Composable
fun DeviceInformationScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val info = remember { AndroidSystemToolsEngine.collectDeviceInfo(context) }
    var status by remember { mutableStateOf<String?>(null) }

    AdvancedToolScaffold(toolId, onBack, modifier, statusMessage = status, onDismissMessages = { status = null }) {
        ToolSectionCard("Hardware & OS Specs") {
            info.forEach { (k, v) -> ToolKeyValueRow(k, v) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolSecondaryButton("Copy Report", {
                    status = copyToolText(context, "Device Info", info.entries.joinToString("\n") { "${it.key}: ${it.value}" })
                }, icon = Icons.Default.ContentCopy)
                ToolSecondaryButton("Share", {
                    shareToolText(context, "Device Info", info.entries.joinToString("\n") { "${it.key}: ${it.value}" })
                }, icon = Icons.Default.Share)
            }
        }
    }
}

// 44. Screen Information
@Composable
fun ScreenInformationScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val info = remember { AndroidSystemToolsEngine.collectScreenInfo(context) }
    var status by remember { mutableStateOf<String?>(null) }

    AdvancedToolScaffold(toolId, onBack, modifier, statusMessage = status, onDismissMessages = { status = null }) {
        ToolSectionCard("Display & Metrics") {
            info.forEach { (k, v) -> ToolKeyValueRow(k, v) }
            ToolSecondaryButton("Copy Report", {
                status = copyToolText(context, "Screen Info", info.entries.joinToString("\n") { "${it.key}: ${it.value}" })
            }, icon = Icons.Default.ContentCopy)
        }
    }
}

// 45. Font Inspector
@Composable
fun FontInspectorScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val theme = LocalMetaTheme.current
    var fonts by remember { mutableStateOf<List<RegisteredFontEntry>>(emptyList()) }
    LaunchedEffect(Unit) {
        fonts = ThemeFontManager.discoverDeviceFonts()
    }
    var sample by remember { mutableStateOf("MetaTools v3.55.81 • 0123456789 AaBbCc") }
    var sizeSp by remember { mutableFloatStateOf(16f) }

    AdvancedToolScaffold(toolId, onBack, modifier) {
        ToolSectionCard("Typography Controls") {
            ToolTextField(sample, { sample = it }, "Sample Text", singleLine = true)
            Text("Preview Size: ${sizeSp.toInt()} sp", color = theme.textSecondary, fontSize = 12.sp)
            Slider(value = sizeSp, onValueChange = { sizeSp = it }, valueRange = 11f..30f)
        }
        fonts.take(25).forEach { f ->
            val family = remember(f.id, fonts) { ThemeFontManager.resolveFontFamily(f.id, emptyList(), fonts) }
            ToolSectionCard(f.displayName, f.familyCategory) {
                Text(sample, color = theme.textPrimary, fontFamily = family, fontSize = sizeSp.sp)
                Text("Regular • Medium • Bold sample", color = theme.textSecondary, fontFamily = family, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

// 46. Resource Explorer
@Composable
fun ResourceExplorerScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    val resources = remember { AndroidSystemToolsEngine.listBundledResources(context) }
    var filter by remember { mutableStateOf("All") }

    AdvancedToolScaffold(toolId, onBack, modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("All", "Drawable", "String", "XML").forEach { f -> ToolSelectableChip(f, filter == f) { filter = f } }
        }
        resources.filter { filter == "All" || it.kind == filter }.forEach { res ->
            ToolSectionCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (res.resId != null) {
                        Box(
                            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(theme.accentContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(painterResource(res.resId), contentDescription = res.name, tint = theme.accent, modifier = Modifier.size(22.dp))
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(res.name, color = theme.textPrimary, fontFamily = FontFamily.Monospace, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        Text(res.detail, color = theme.textSecondary, fontSize = 11.5.sp)
                    }
                    ToolBadgeChip(res.kind)
                }
            }
        }
    }
}

// 47. Layout Previewer
@Composable
fun LayoutPreviewerScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val theme = LocalMetaTheme.current
    var widthFraction by remember { mutableFloatStateOf(1f) }
    var selectedChip by remember { mutableIntStateOf(0) }

    AdvancedToolScaffold(toolId, onBack, modifier) {
        ToolSectionCard("Viewport Simulation") {
            Text("Container Width: ${(widthFraction * 100).toInt()}%", color = theme.textSecondary, fontSize = 12.sp)
            Slider(value = widthFraction, onValueChange = { widthFraction = it }, valueRange = 0.5f..1f)
        }
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(widthFraction)
                    .border(1.dp, theme.accentBorder, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Component Sandbox", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Primary", "Active", "Beta").forEachIndexed { idx, lbl ->
                        ToolSelectableChip(lbl, selectedChip == idx) { selectedChip = idx }
                    }
                }
                ToolPrimaryButton("Primary Action", {})
                ToolSecondaryButton("Secondary Action", {})
                ToolBadgeChip("Status Pill • Radius ${theme.cardRadius}")
                ToolKeyValueRow("Padding Token", "${theme.screenHorizontalPadding}")
            }
        }
    }
}

// 48. Theme Tester
@Composable
fun ThemeTesterScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val theme = LocalMetaTheme.current
    var applyTarget by remember { mutableStateOf<ThemePresetId?>(null) }
    var status by remember { mutableStateOf<String?>(null) }

    AdvancedToolScaffold(toolId, onBack, modifier, statusMessage = status, onDismissMessages = { status = null }) {
        ThemePresetId.entries.forEach { preset ->
            val cfg = remember(preset) { ThemePresetCatalog.buildPresetConfig(preset) }
            val pal = cfg.colors
            ToolSectionCard(preset.displayName, if (cfg.isLightTheme) "Light Palette" else "Dark / AMOLED Palette") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf(pal.backgroundColor, pal.surfaceColor, pal.accentColor, pal.secondaryColor, pal.primaryTextColor).forEach { argb ->
                        val c = Color(argb)
                        Box(modifier = Modifier.size(28.dp).clip(CircleShape).background(c).border(0.8.dp, theme.border, CircleShape))
                    }
                }
                ToolPrimaryButton("Apply Preset", { applyTarget = preset })
            }
        }
    }
    applyTarget?.let { target ->
        ToolConfirmDialog("Apply ${target.displayName}?", "Switch the active MetaTools theme to ${target.displayName}?", "Apply", false, {
            ThemeEngineController.selectPreset(target, applyImmediately = true)
            status = "Applied ${target.displayName}."
            applyTarget = null
        }, { applyTarget = null })
    }
}

// 49. Animation Tester
@Composable
fun AnimationTesterScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val theme = LocalMetaTheme.current
    var toggled by remember { mutableStateOf(false) }
    var durationMs by remember { mutableFloatStateOf(320f) }
    var useSpring by remember { mutableStateOf(true) }

    val scale by animateFloatAsState(
        targetValue = if (toggled) 1.25f else 0.9f,
        animationSpec = if (useSpring) spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
        else tween(durationMs.toInt(), easing = FastOutSlowInEasing),
        label = "scale"
    )
    val rot by animateFloatAsState(
        targetValue = if (toggled) 360f else 0f,
        animationSpec = tween(durationMs.toInt(), easing = LinearEasing),
        label = "rot"
    )
    val alpha by animateFloatAsState(
        targetValue = if (toggled) 1f else 0.45f,
        animationSpec = tween(durationMs.toInt()),
        label = "alpha"
    )
    val offsetX by animateDpAsState(
        targetValue = if (toggled) 48.dp else (-48).dp,
        animationSpec = if (useSpring) spring(dampingRatio = Spring.DampingRatioLowBouncy) else tween(durationMs.toInt()),
        label = "offset"
    )

    AdvancedToolScaffold(toolId, onBack, modifier) {
        ToolSectionCard("Motion Playground") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolSelectableChip("Spring Physics", useSpring) { useSpring = true }
                ToolSelectableChip("Tween Easing", !useSpring) { useSpring = false }
            }
            Text("Duration: ${durationMs.toInt()} ms", color = theme.textSecondary, fontSize = 12.sp)
            Slider(value = durationMs, onValueChange = { durationMs = it }, valueRange = 100f..1200f)
            ToolPrimaryButton("Trigger Animation", { toggled = !toggled })
        }
        ToolSectionCard("Preview Stage") {
            Box(modifier = Modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .offset(x = offsetX)
                        .scale(scale)
                        .rotate(rot)
                        .alpha(alpha)
                        .size(64.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(theme.accent),
                    contentAlignment = Alignment.Center
                ) {
                    Text("MT", color = Color.Black, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                }
            }
        }
    }
}

// 50. Storage Analyzer
@Composable
fun StorageAnalyzerScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val theme = LocalMetaTheme.current
    var buckets by remember { mutableStateOf<List<StorageBucketInfo>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var confirmClearCache by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    fun refresh() {
        loading = true
        scope.launch {
            buckets = withContext(Dispatchers.IO) { AndroidSystemToolsEngine.analyzeAppStorage(context) }
            loading = false
        }
    }
    LaunchedEffect(Unit) { refresh() }

    val maxBytes = (buckets.maxOfOrNull { it.bytes } ?: 1L).coerceAtLeast(1L)
    AdvancedToolScaffold(toolId, onBack, modifier, isLoading = loading, statusMessage = status, onDismissMessages = { status = null }) {
        ToolSectionCard("App-Private Storage Only", "Inspects MetaTools files, databases, Direct folders, and cache without broad storage permissions.") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolSecondaryButton("Refresh", { refresh() }, icon = Icons.Default.Refresh)
                ToolPrimaryButton("Clear Cache", { confirmClearCache = true }, icon = Icons.Default.DeleteSweep)
            }
        }
        buckets.forEach { b ->
            ToolSectionCard(b.label, "${b.pathHint} • ${b.fileCount} file(s)") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(DirectMediaManager.formatBytes(b.bytes), color = theme.accent, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                    if (b.clearable) ToolBadgeChip("Clearable")
                }
                Box(modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(theme.background)) {
                    Box(modifier = Modifier.fillMaxWidth((b.bytes.toFloat() / maxBytes).coerceIn(0.02f, 1f)).height(6.dp).clip(RoundedCornerShape(3.dp)).background(theme.accent))
                }
            }
        }
    }
    if (confirmClearCache) {
        ToolConfirmDialog("Clear App Cache?", "Deletes temporary files inside `cacheDir/`. Your backups, Direct chats, and notes are kept safe.", "Clear", true, {
            runCatching { context.cacheDir.listFiles()?.forEach { it.deleteRecursively() } }
            confirmClearCache = false; status = "Cache cleared."; refresh()
        }, { confirmClearCache = false })
    }
}
