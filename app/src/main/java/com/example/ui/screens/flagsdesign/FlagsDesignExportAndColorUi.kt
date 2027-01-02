package com.example.ui.screens.flagsdesign

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.flagsdesign.FlagsDesignCatalog
import com.example.model.*
import com.example.ui.components.telegram.TelegramGroupedContainer
import com.example.ui.components.telegram.TelegramGroupedRow
import com.example.ui.components.telegram.TelegramSectionHeader
import com.example.ui.components.telegram.TelegramSwitchRow
import com.example.ui.icons.SolarBoldIcons
import com.example.ui.icons.SolarIcon
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.FlagsDesignDestination
import com.example.viewmodel.FlagsDesignUiState
import com.example.viewmodel.FlagsDesignViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Shared compact labeled slider used inside Flags Design editing panels.
 */
@Composable
fun FdLabeledSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueText: String = value.roundToInt().toString(),
    onValueChangeFinished: (() -> Unit)? = null
) {
    val theme = LocalMetaTheme.current
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = theme.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = valueText,
                color = theme.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = theme.accent,
                activeTrackColor = theme.accent,
                inactiveTrackColor = theme.border
            )
        )
    }
}

@Composable
fun FdChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) theme.accent.copy(alpha = 0.16f) else theme.surface,
        border = BorderStroke(if (selected) 1.2.dp else 0.6.dp, if (selected) theme.accent else theme.border)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (selected) theme.accent else theme.textPrimary,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Full HEX / RGB / Palette / Recent / Saved color picker dialog with Eyedropper trigger.
 */
@Composable
fun FdColorPickerDialog(
    title: String,
    initialColorHex: Long,
    recentColors: List<Long>,
    savedColors: List<Long>,
    onToggleSaveColor: (Long) -> Unit,
    onStartEyedropper: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onColorSelected: (Long) -> Unit
) {
    val theme = LocalMetaTheme.current
    var r by remember { mutableFloatStateOf(((initialColorHex shr 16) and 0xFF).toFloat()) }
    var g by remember { mutableFloatStateOf(((initialColorHex shr 8) and 0xFF).toFloat()) }
    var b by remember { mutableFloatStateOf((initialColorHex and 0xFF).toFloat()) }
    var a by remember { mutableFloatStateOf(((initialColorHex shr 24) and 0xFF).toFloat()) }
    var hexText by remember { mutableStateOf(String.format("%06X", initialColorHex and 0xFFFFFFL)) }

    val currentHex = remember(a, r, g, b) {
        ((a.roundToInt().toLong() and 0xFFL) shl 24) or
            ((r.roundToInt().toLong() and 0xFFL) shl 16) or
            ((g.roundToInt().toLong() and 0xFFL) shl 8) or
            (b.roundToInt().toLong() and 0xFFL)
    }

    fun applyHex(hex: Long) {
        a = ((hex shr 24) and 0xFF).coerceIn(20, 255).toFloat()
        r = ((hex shr 16) and 0xFF).toFloat()
        g = ((hex shr 8) and 0xFF).toFloat()
        b = (hex and 0xFF).toFloat()
        hexText = String.format("%06X", hex and 0xFFFFFFL)
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp),
            shape = RoundedCornerShape(20.dp),
            color = theme.dialog,
            border = BorderStroke(0.7.dp, theme.border)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(title, color = theme.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (onStartEyedropper != null) {
                            IconButton(
                                onClick = {
                                    onDismiss()
                                    onStartEyedropper()
                                },
                                modifier = Modifier.testTag("color_picker_eyedropper")
                            ) {
                                Icon(Icons.Rounded.Colorize, contentDescription = "Pick from canvas", tint = theme.accent)
                            }
                        }
                        IconButton(onClick = { onToggleSaveColor(currentHex) }) {
                            val isSaved = currentHex in savedColors
                            Icon(
                                if (isSaved) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Save color",
                                tint = if (isSaved) theme.accent else theme.textSecondary
                            )
                        }
                    }
                }

                // Preview + HEX field
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(currentHex))
                            .border(1.dp, theme.border, RoundedCornerShape(14.dp))
                    )
                    OutlinedTextField(
                        value = hexText,
                        onValueChange = { raw ->
                            val clean = raw.uppercase().filter { it in "0123456789ABCDEF" }.take(6)
                            hexText = clean
                            if (clean.length == 6) {
                                val rgb = clean.toLong(16)
                                r = ((rgb shr 16) and 0xFF).toFloat()
                                g = ((rgb shr 8) and 0xFF).toFloat()
                                b = (rgb and 0xFF).toFloat()
                            }
                        },
                        label = { Text("HEX #") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("color_picker_hex_input")
                    )
                }

                FdLabeledSlider("Red", r, 0f..255f, { r = it; hexText = String.format("%06X", currentHex and 0xFFFFFFL) })
                FdLabeledSlider("Green", g, 0f..255f, { g = it; hexText = String.format("%06X", currentHex and 0xFFFFFFL) })
                FdLabeledSlider("Blue", b, 0f..255f, { b = it; hexText = String.format("%06X", currentHex and 0xFFFFFFL) })
                FdLabeledSlider("Opacity", a, 0f..255f, { a = it }, valueText = "${((a / 255f) * 100).roundToInt()}%")

                Text("Recent & Saved", color = theme.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    (savedColors + recentColors).distinct().take(16).forEach { hex ->
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .border(
                                    width = if (hex == currentHex) 2.dp else 0.8.dp,
                                    color = if (hex == currentHex) theme.accent else theme.border,
                                    shape = CircleShape
                                )
                                .clickable { applyHex(hex) }
                        )
                    }
                }

                FlagsDesignCatalog.colorPalettes.forEach { pal ->
                    Text(pal.name, color = theme.textTertiary, fontSize = 11.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pal.colors.forEach { hex ->
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(hex))
                                    .border(0.8.dp, theme.border, RoundedCornerShape(8.dp))
                                    .clickable { applyHex(hex) }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onColorSelected(currentHex) },
                        colors = ButtonDefaults.buttonColors(containerColor = theme.accent, contentColor = theme.onAccent),
                        modifier = Modifier.testTag("color_picker_apply_button")
                    ) { Text("Apply") }
                }
            }
        }
    }
}

/**
 * High-Quality Export Studio for PNG, JPG, WebP, HEIC (honest encoder check), and PDF.
 */
@Composable
fun FlagsDesignExportScreen(
    state: FlagsDesignUiState,
    viewModel: FlagsDesignViewModel,
    onBack: () -> Unit
) {
    val theme = LocalMetaTheme.current
    val ctx = LocalContext.current
    val exp = state.exportState
    val cfg = exp.config

    val safLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(cfg.format.mimeType)
    ) { uri ->
        if (uri != null) viewModel.exportToSafUri(uri)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(theme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("fd_export_back_button")) {
                SolarIcon(SolarBoldIcons.ArrowLeft, contentDescription = "Back", tint = theme.textPrimary)
            }
            Text(
                "Export Studio",
                color = theme.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            if (exp.isExporting) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = theme.accent)
                Spacer(Modifier.width(12.dp))
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // File name
            TelegramSectionHeader("Output File")
            TelegramGroupedContainer {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = cfg.fileName,
                        onValueChange = { name -> viewModel.updateExportConfig { it.copy(fileName = name) } },
                        label = { Text("File name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("fd_export_filename_input")
                    )
                    Text(
                        text = "Preview: ${cfg.fileName.ifBlank { "flags_design" }}.${cfg.format.ext}",
                        color = theme.textSecondary,
                        fontSize = 12.sp
                    )
                }
            }

            // Format
            TelegramSectionHeader("Format")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FdExportFormat.entries.forEach { fmt ->
                    FdChip(
                        label = fmt.label,
                        selected = cfg.format == fmt,
                        onClick = { viewModel.updateExportConfig { it.copy(format = fmt) } },
                        modifier = Modifier.testTag("fd_export_fmt_${fmt.name.lowercase()}")
                    )
                }
            }
            if (cfg.format == FdExportFormat.HEIC && !exp.heicSupported) {
                TelegramGroupedContainer {
                    Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        SolarIcon(SolarBoldIcons.WarningTriangle, contentDescription = null, tint = theme.warningColor, size = 20.dp)
                        Text(
                            "Native HEIC encoding is unavailable on this device. Choose WebP, PNG, or JPG for reliable high-quality export.",
                            color = theme.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            // Quality & Resolution
            TelegramSectionHeader("Quality & Resolution")
            TelegramGroupedContainer {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FdExportQualityPreset.entries.forEach { qp ->
                            FdChip(
                                label = qp.label,
                                selected = cfg.qualityPreset == qp,
                                onClick = { viewModel.updateExportConfig { it.copy(qualityPreset = qp) } }
                            )
                        }
                    }

                    val outW = if (cfg.qualityPreset == FdExportQualityPreset.CUSTOM) cfg.widthPx else (cfg.widthPx * cfg.qualityPreset.scaleFactor).toInt()
                    val outH = if (cfg.qualityPreset == FdExportQualityPreset.CUSTOM) cfg.heightPx else (cfg.heightPx * cfg.qualityPreset.scaleFactor).toInt()
                    Text(
                        "Output Resolution: $outW × $outH px (rendered directly from original assets)",
                        color = theme.textSecondary,
                        fontSize = 12.sp
                    )

                    if (cfg.qualityPreset == FdExportQualityPreset.CUSTOM) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = cfg.widthPx.toString(),
                                onValueChange = { s -> s.toIntOrNull()?.let { v -> viewModel.updateExportConfig { it.copy(widthPx = v.coerceIn(200, 4096)) } } },
                                label = { Text("Width px") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = cfg.heightPx.toString(),
                                onValueChange = { s -> s.toIntOrNull()?.let { v -> viewModel.updateExportConfig { it.copy(heightPx = v.coerceIn(200, 4096)) } } },
                                label = { Text("Height px") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (cfg.format.supportsQuality) {
                            FdLabeledSlider(
                                label = "Compression Quality",
                                value = cfg.customQuality.toFloat(),
                                valueRange = 20f..100f,
                                onValueChange = { q -> viewModel.updateExportConfig { it.copy(customQuality = q.roundToInt()) } },
                                valueText = "${cfg.customQuality}%"
                            )
                        }
                    }
                }
            }

            if (cfg.format.supportsTransparency) {
                TelegramGroupedContainer {
                    TelegramSwitchRow(
                        title = "Preserve Transparency",
                        subtitle = "Keep background transparent where supported",
                        checked = cfg.preserveTransparency,
                        onCheckedChange = { v -> viewModel.updateExportConfig { it.copy(preserveTransparency = v) } },
                        icon = SolarBoldIcons.Layers
                    )
                }
            }

            if (cfg.format == FdExportFormat.PDF) {
                TelegramSectionHeader("PDF Page Options")
                TelegramGroupedContainer {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FdPdfPageSize.entries.forEach { sz ->
                                FdChip(
                                    label = sz.label,
                                    selected = cfg.pdfPageSize == sz,
                                    onClick = { viewModel.updateExportConfig { it.copy(pdfPageSize = sz) } }
                                )
                            }
                        }
                        if (cfg.pdfPageSize != FdPdfPageSize.FIT_CANVAS) {
                            TelegramSwitchRow(
                                title = "Landscape Orientation",
                                checked = cfg.pdfLandscape,
                                onCheckedChange = { v -> viewModel.updateExportConfig { it.copy(pdfLandscape = v) } }
                            )
                        }
                    }
                }
            }

            // Status / Error
            exp.errorMessage?.let { err ->
                TelegramGroupedContainer {
                    Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        SolarIcon(SolarBoldIcons.WarningTriangle, contentDescription = null, tint = theme.errorColor)
                        Text(err, color = theme.errorColor, fontSize = 12.5.sp)
                    }
                }
            }
            exp.lastResult?.let { res ->
                TelegramGroupedContainer {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            SolarIcon(SolarBoldIcons.CheckCircle, contentDescription = null, tint = theme.accent)
                            Text("Export Complete", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                        Text(
                            "${res.format.label} • ${res.widthPx}×${res.heightPx} px • ${String.format(Locale.US, "%.1f KB", res.sizeBytes / 1024f)}",
                            color = theme.textSecondary,
                            fontSize = 12.sp
                        )
                        if (res.displayPath.isNotBlank()) {
                            Text(res.displayPath, color = theme.textTertiary, fontSize = 11.5.sp)
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }

        // Actions
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(theme.surface)
                .border(0.6.dp, theme.border)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { viewModel.exportToGallery() },
                enabled = !exp.isExporting && !(cfg.format == FdExportFormat.HEIC && !exp.heicSupported),
                colors = ButtonDefaults.buttonColors(containerColor = theme.accent, contentColor = theme.onAccent),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("fd_export_save_gallery_button")
            ) {
                SolarIcon(SolarBoldIcons.Download, contentDescription = null, tint = theme.onAccent, size = 18.dp)
                Spacer(Modifier.width(8.dp))
                Text(if (exp.isExporting) "Rendering High Resolution…" else "Save to Device", fontWeight = FontWeight.Bold)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { safLauncher.launch("${cfg.fileName.ifBlank { "flags_design" }}.${cfg.format.ext}") },
                    enabled = !exp.isExporting && !(cfg.format == FdExportFormat.HEIC && !exp.heicSupported),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("fd_export_saf_button")
                ) {
                    SolarIcon(SolarBoldIcons.FolderOpen, contentDescription = null, tint = theme.textPrimary, size = 16.dp)
                    Spacer(Modifier.width(6.dp))
                    Text("Save As…", color = theme.textPrimary)
                }
                OutlinedButton(
                    onClick = {
                        viewModel.prepareShareExport { uri, mime ->
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = mime
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            ctx.startActivity(Intent.createChooser(shareIntent, "Share Flags Design"))
                        }
                    },
                    enabled = !exp.isExporting && !(cfg.format == FdExportFormat.HEIC && !exp.heicSupported),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("fd_export_share_button")
                ) {
                    SolarIcon(SolarBoldIcons.Share, contentDescription = null, tint = theme.textPrimary, size = 16.dp)
                    Spacer(Modifier.width(6.dp))
                    Text("Share", color = theme.textPrimary)
                }
            }
        }
    }
}

/**
 * Saved Projects & 14 Ready-Made Editable Flags Design Templates Hub.
 */
@Composable
fun FlagsDesignProjectsTemplatesScreen(
    state: FlagsDesignUiState,
    viewModel: FlagsDesignViewModel,
    onBack: () -> Unit
) {
    val theme = LocalMetaTheme.current
    var tabIndex by remember { mutableIntStateOf(0) } // 0 = Projects, 1 = Templates
    var search by remember { mutableStateOf("") }
    var deleteCandidate by remember { mutableStateOf<FdProject?>(null) }
    var renameCandidate by remember { mutableStateOf<FdProject?>(null) }
    var renameText by remember { mutableStateOf("") }
    val df = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    val customTemplates = remember(state.projects) { state.projects.filter { it.isTemplate } }
    val savedProjects = remember(state.projects, search) {
        val q = search.trim().lowercase()
        state.projects.filter { !it.isTemplate && (q.isEmpty() || it.name.lowercase().contains(q)) }
    }
    val allTemplates = remember(customTemplates, search) {
        val q = search.trim().lowercase()
        (customTemplates + FlagsDesignCatalog.builtInTemplates).filter {
            q.isEmpty() || it.name.lowercase().contains(q) || it.templateCategory.lowercase().contains(q)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(theme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("fd_projects_back_button")) {
                SolarIcon(SolarBoldIcons.ArrowLeft, contentDescription = "Back", tint = theme.textPrimary)
            }
            Text("Projects & Templates", color = theme.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = { viewModel.startBlankProject() }) {
                Text("New Blank", color = theme.accent, fontWeight = FontWeight.SemiBold)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FdChip("Projects (${savedProjects.size})", tabIndex == 0, { tabIndex = 0 }, Modifier.weight(1f))
            FdChip("Templates (${allTemplates.size})", tabIndex == 1, { tabIndex = 1 }, Modifier.weight(1f))
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text(if (tabIndex == 0) "Search saved designs…" else "Search templates…") },
            singleLine = true,
            leadingIcon = { SolarIcon(SolarBoldIcons.Search, contentDescription = null, tint = theme.textSecondary, size = 18.dp) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (tabIndex == 0) {
                if (savedProjects.isEmpty()) {
                    item {
                        TelegramGroupedContainer {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SolarIcon(SolarBoldIcons.Layers, contentDescription = null, tint = theme.textTertiary, size = 32.dp)
                                Text("No saved projects yet", color = theme.textPrimary, fontWeight = FontWeight.SemiBold)
                                Text("Save your designs in the editor to reopen, duplicate, or export them anytime.", color = theme.textSecondary, fontSize = 12.sp)
                            }
                        }
                    }
                } else {
                    items(savedProjects, key = { it.id }) { proj ->
                        TelegramGroupedContainer {
                            TelegramGroupedRow(
                                title = proj.name,
                                subtitle = "${proj.canvas.widthPx}×${proj.canvas.heightPx} • ${proj.layers.size} layers • ${df.format(Date(proj.updatedAtMs))}",
                                icon = SolarBoldIcons.Palette,
                                iconTint = theme.accent,
                                onClick = { viewModel.openProject(proj, fromTemplate = false) },
                                trailing = {
                                    Row {
                                        IconButton(onClick = { viewModel.toggleProjectFavorite(proj) }) {
                                            Icon(
                                                if (proj.favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                                contentDescription = "Favorite project",
                                                tint = if (proj.favorite) theme.accent else theme.textSecondary
                                            )
                                        }
                                        IconButton(onClick = { renameCandidate = proj; renameText = proj.name }) {
                                            SolarIcon(SolarBoldIcons.Edit, contentDescription = "Rename", tint = theme.textSecondary, size = 18.dp)
                                        }
                                        IconButton(onClick = { viewModel.duplicateProject(proj) }) {
                                            SolarIcon(SolarBoldIcons.Copy, contentDescription = "Duplicate", tint = theme.textSecondary, size = 18.dp)
                                        }
                                        IconButton(onClick = { deleteCandidate = proj }) {
                                            SolarIcon(SolarBoldIcons.Trash, contentDescription = "Delete", tint = theme.errorColor, size = 18.dp)
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            } else {
                items(allTemplates, key = { it.id }) { tpl ->
                    val isFav = tpl.id in state.prefs.favoriteTemplateIds
                    val accent = Color(
                        tpl.layers.firstOrNull { it.type == FdLayerType.SHAPE_ELEMENT && it.border.enabled }?.border?.colorHex
                            ?: 0xFF00E676L
                    )
                    TelegramGroupedContainer {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.openProject(tpl, fromTemplate = true) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp, 70.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(accent.copy(alpha = 0.35f), theme.background)
                                        )
                                    )
                                    .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    tpl.templateCategory.take(4).uppercase(),
                                    color = accent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tpl.name, color = theme.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp)
                                Text(
                                    "${tpl.templateCategory} • ${tpl.layers.size} editable layers • ${tpl.canvas.widthPx}×${tpl.canvas.heightPx}",
                                    color = theme.textSecondary,
                                    fontSize = 12.sp
                                )
                            }
                            IconButton(onClick = { viewModel.toggleTemplateFavorite(tpl.id) }) {
                                Icon(
                                    if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = "Favorite template",
                                    tint = if (isFav) theme.accent else theme.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    deleteCandidate?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Delete Project?") },
            text = { Text("Delete \"${target.name}\"? Your original gallery photos will never be touched.") },
            confirmButton = {
                TextButton(onClick = { viewModel.deleteProject(target.id); deleteCandidate = null }) {
                    Text("Delete", color = theme.errorColor, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) { Text("Cancel") }
            }
        )
    }

    renameCandidate?.let { target ->
        AlertDialog(
            onDismissRequest = { renameCandidate = null },
            title = { Text("Rename Project") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    label = { Text("Project name") }
                )
            },
            confirmButton = {
                TextButton(onClick = { viewModel.renameProject(target.id, renameText); renameCandidate = null }) {
                    Text("Save", color = theme.accent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { renameCandidate = null }) { Text("Cancel") }
            }
        )
    }
}
