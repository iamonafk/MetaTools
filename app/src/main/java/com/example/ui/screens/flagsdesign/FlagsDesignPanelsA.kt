package com.example.ui.screens.flagsdesign

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.flagsdesign.FlagsDesignCatalog
import com.example.model.*
import com.example.ui.components.telegram.TelegramSwitchRow
import com.example.ui.icons.SolarBoldIcons
import com.example.ui.icons.SolarIcon
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.FlagsDesignDestination
import com.example.viewmodel.FlagsDesignUiState
import com.example.viewmodel.FlagsDesignViewModel
import kotlin.math.roundToInt

/**
 * Tool panels Part A: Background Studio, Canvas Setup, Overlay Controls,
 * Corner Radius, Border Studio, and Cutout & Mask Shapes (34 shapes).
 */
@Composable
fun FdBackgroundPanel(
    state: FlagsDesignUiState,
    viewModel: FlagsDesignViewModel,
    onPickColor: (String, Long, (Long) -> Unit) -> Unit
) {
    val theme = LocalMetaTheme.current
    val bg = state.activeProject.background
    var bgSearch by remember { mutableStateOf("") }

    val bgPhotoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) viewModel.setAsCurrentBackground(uri.toString()) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Type tabs
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FdBackgroundType.entries.forEach { t ->
                FdChip(t.label, bg.type == t, {
                    viewModel.updateBackground(recordUndo = true) { it.copy(type = t) }
                })
            }
            FdChip("Reset", false, { viewModel.resetBackground() })
        }

        when (bg.type) {
            FdBackgroundType.SOLID -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(bg.solidColorHex))
                            .border(1.dp, theme.border, RoundedCornerShape(10.dp))
                            .clickable {
                                onPickColor("Background Color", bg.solidColorHex) { hex ->
                                    viewModel.updateBackground(recordUndo = true) { it.copy(solidColorHex = hex) }
                                }
                            }
                    )
                    Text(
                        String.format("HEX #%06X  (Tap to edit)", bg.solidColorHex and 0xFFFFFFL),
                        color = theme.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    (state.prefs.savedColors + state.prefs.recentColors + listOf(0xFF000000L, 0xFF161618L, 0xFF0F172AL, 0xFFFFFFFFL, 0xFF00E676L)).distinct().forEach { hex ->
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .border(if (hex == bg.solidColorHex) 2.dp else 0.8.dp, if (hex == bg.solidColorHex) theme.accent else theme.border, CircleShape)
                                .clickable { viewModel.updateBackground(recordUndo = true) { it.copy(solidColorHex = hex) } }
                        )
                    }
                }
            }

            FdBackgroundType.GRADIENT -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FdGradientType.entries.forEach { gt ->
                        FdChip(gt.label, bg.gradientType == gt, {
                            viewModel.updateBackground(recordUndo = true) { it.copy(gradientType = gt) }
                        })
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    bg.gradientStops.forEachIndexed { idx, stop ->
                        FdChip("Stop ${idx + 1}", false, {
                            onPickColor("Gradient Stop ${idx + 1}", stop.colorHex) { hex ->
                                val nextStops = bg.gradientStops.toMutableList().apply { set(idx, stop.copy(colorHex = hex)) }
                                viewModel.updateBackground(recordUndo = true) { it.copy(gradientStops = nextStops) }
                            }
                        })
                    }
                    if (bg.gradientStops.size < 4) {
                        FdChip("+ Stop", false, {
                            val nextStops = bg.gradientStops + FdGradientStop(0xFFE1306CL, 1f)
                            val normalized = nextStops.mapIndexed { i, s -> s.copy(position = i.toFloat() / (nextStops.size - 1).coerceAtLeast(1)) }
                            viewModel.updateBackground(recordUndo = true) { it.copy(gradientStops = normalized) }
                        })
                    }
                }
                if (bg.gradientType == FdGradientType.LINEAR) {
                    FdLabeledSlider("Angle", bg.gradientAngleDeg, 0f..360f, { v ->
                        viewModel.updateBackground { it.copy(gradientAngleDeg = v) }
                    }, valueText = "${bg.gradientAngleDeg.roundToInt()}°")
                } else {
                    FdLabeledSlider("Intensity", bg.gradientIntensity, 0.3f..1.8f, { v ->
                        viewModel.updateBackground { it.copy(gradientIntensity = v) }
                    }, valueText = "${(bg.gradientIntensity * 100).roundToInt()}%")
                }
            }

            FdBackgroundType.GALLERY -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { bgPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        colors = ButtonDefaults.buttonColors(containerColor = theme.accent, contentColor = theme.onAccent),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Pick Photo") }
                    OutlinedButton(
                        onClick = { viewModel.navigateTo(FlagsDesignDestination.GALLERY) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Open Gallery") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FdFitMode.entries.forEach { fm ->
                        FdChip(fm.label, bg.fitMode == fm, {
                            viewModel.updateBackground(recordUndo = true) { it.copy(fitMode = fm) }
                        })
                    }
                }
                FdLabeledSlider("Background Zoom", bg.zoom, 0.5f..3.0f, { v -> viewModel.updateBackground { it.copy(zoom = v) } }, valueText = "${String.format("%.2f", bg.zoom)}×")
                FdLabeledSlider("Pan X", bg.panX, -0.5f..0.5f, { v -> viewModel.updateBackground { it.copy(panX = v) } }, valueText = "${(bg.panX * 100).roundToInt()}%")
                FdLabeledSlider("Pan Y", bg.panY, -0.5f..0.5f, { v -> viewModel.updateBackground { it.copy(panY = v) } }, valueText = "${(bg.panY * 100).roundToInt()}%")
                FdLabeledSlider("Rotate", bg.rotationDeg, -180f..180f, { v -> viewModel.updateBackground { it.copy(rotationDeg = v) } }, valueText = "${bg.rotationDeg.roundToInt()}°")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FdChip("Flip H", bg.flipH, { viewModel.updateBackground(recordUndo = true) { it.copy(flipH = !it.flipH) } })
                    FdChip("Flip V", bg.flipV, { viewModel.updateBackground(recordUndo = true) { it.copy(flipV = !it.flipV) } })
                }
            }

            FdBackgroundType.BUILTIN -> {
                OutlinedTextField(
                    value = bgSearch,
                    onValueChange = { bgSearch = it },
                    placeholder = { Text("Search backgrounds…") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                val items = remember(bgSearch) {
                    val q = bgSearch.trim().lowercase()
                    FlagsDesignCatalog.builtInBackgrounds.filter { q.isEmpty() || it.title.lowercase().contains(q) || it.category.lowercase().contains(q) }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items.forEach { preset ->
                        val previewBrush = if (preset.stops.size >= 2) {
                            Brush.linearGradient(preset.stops.map { Color(it.colorHex) })
                        } else {
                            Brush.linearGradient(listOf(Color(preset.solidHex), Color(preset.solidHex)))
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(76.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { viewModel.applyBuiltInBackground(preset) }
                                .padding(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp, 46.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(previewBrush)
                                    .border(0.8.dp, theme.border, RoundedCornerShape(8.dp))
                            )
                            Text(
                                preset.title,
                                color = theme.textSecondary,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Common background opacity & transparent toggle
        FdLabeledSlider(
            label = "Background Opacity",
            value = bg.opacity,
            valueRange = 0f..1f,
            onValueChange = { v -> viewModel.updateBackground { it.copy(opacity = v) } },
            valueText = "${(bg.opacity * 100).roundToInt()}%"
        )
        TelegramSwitchRow(
            title = "Transparent Background",
            checked = state.activeProject.canvas.transparentBackground,
            onCheckedChange = { t -> viewModel.updateCanvas { it.copy(transparentBackground = t) } }
        )
    }
}

@Composable
fun FdCanvasPanel(state: FlagsDesignUiState, viewModel: FlagsDesignViewModel) {
    val theme = LocalMetaTheme.current
    val canvas = state.activeProject.canvas
    var resizeMode by remember { mutableStateOf(CanvasResizeMode.FIT) }
    var customW by remember(canvas.widthPx) { mutableStateOf(canvas.widthPx.toString()) }
    var customH by remember(canvas.heightPx) { mutableStateOf(canvas.heightPx.toString()) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Resize Behavior", color = theme.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CanvasResizeMode.entries.forEach { m ->
                FdChip(m.label, resizeMode == m, { resizeMode = m })
            }
        }
        Text("Aspect Ratio Presets", color = theme.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CanvasAspectPreset.entries.filterNot { it == CanvasAspectPreset.CUSTOM }.forEach { preset ->
                FdChip(preset.label, canvas.presetId == preset.id, {
                    viewModel.resizeCanvas(preset.widthPx, preset.heightPx, preset.id, resizeMode)
                })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = customW,
                onValueChange = { customW = it.filter(Char::isDigit).take(4) },
                label = { Text("W px") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = customH,
                onValueChange = { customH = it.filter(Char::isDigit).take(4) },
                label = { Text("H px") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    val w = customW.toIntOrNull() ?: canvas.widthPx
                    val h = customH.toIntOrNull() ?: canvas.heightPx
                    viewModel.resizeCanvas(w, h, CanvasAspectPreset.CUSTOM.id, resizeMode)
                },
                colors = ButtonDefaults.buttonColors(containerColor = theme.accent, contentColor = theme.onAccent),
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Apply") }
        }
        TelegramSwitchRow("Show Grid", canvas.showGrid, { v -> viewModel.updateCanvas(false) { it.copy(showGrid = v) } })
        TelegramSwitchRow("Show Rulers", canvas.showRulers, { v -> viewModel.updateCanvas(false) { it.copy(showRulers = v) } })
        TelegramSwitchRow("Alignment Guides & Snapping", canvas.enableSnapping, { v -> viewModel.updateCanvas(false) { it.copy(enableSnapping = v, showGuides = v) } })
    }
}

@Composable
fun FdOverlayPanel(state: FlagsDesignUiState, viewModel: FlagsDesignViewModel) {
    val theme = LocalMetaTheme.current
    val sel = state.selectedLayer
    val overlayPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) viewModel.addPhotoAsOverlay(uri.toString()) }

    val replacePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) viewModel.replaceSelectedLayerImage(uri.toString()) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { overlayPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                colors = ButtonDefaults.buttonColors(containerColor = theme.accent, contentColor = theme.onAccent),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                SolarIcon(SolarBoldIcons.Plus, contentDescription = null, tint = theme.onAccent, size = 16.dp)
                Spacer(Modifier.width(6.dp))
                Text("Add Overlay")
            }
            OutlinedButton(
                onClick = { viewModel.navigateTo(FlagsDesignDestination.GALLERY) },
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("From Gallery") }
            if (sel != null && sel.type == FdLayerType.IMAGE_OVERLAY) {
                OutlinedButton(
                    onClick = { replacePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Replace") }
            }
        }

        if (sel != null) {
            Text("Selected: ${sel.name}", color = theme.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FdChip("Duplicate", false, { viewModel.duplicateLayer(sel.id) })
                FdChip("Copy Style", false, { viewModel.copyLayerStyle(sel.id) })
                if (state.copiedStyleLayer != null) FdChip("Paste Style", false, { viewModel.pasteLayerStyle(sel.id) })
                FdChip(if (sel.locked) "Unlock" else "Lock", sel.locked, { viewModel.updateSelectedLayer(true) { it.copy(locked = !it.locked) } })
                FdChip(if (sel.visible) "Hide" else "Show", !sel.visible, { viewModel.updateSelectedLayer(true) { it.copy(visible = !it.visible) } })
                FdChip("Reset", false, { viewModel.resetSelectedLayerTransform() })
                FdChip("Delete", false, { viewModel.deleteLayer(sel.id) })
            }
            FdLabeledSlider("Layer Opacity", sel.opacity, 0f..1f, { v -> viewModel.updateSelectedLayer { it.copy(opacity = v) } }, valueText = "${(sel.opacity * 100).roundToInt()}%")
            FdLabeledSlider("Width", sel.widthRatio, 0.1f..1.6f, { v -> viewModel.updateSelectedLayer { it.copy(widthRatio = v) } }, valueText = "${(sel.widthRatio * 100).roundToInt()}%")
            FdLabeledSlider("Rotation", sel.rotationDeg, -180f..180f, { v -> viewModel.updateSelectedLayer { it.copy(rotationDeg = v) } }, valueText = "${sel.rotationDeg.roundToInt()}°")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FdChip("Flip H", sel.flipH, { viewModel.updateSelectedLayer(true) { it.copy(flipH = !it.flipH) } })
                FdChip("Flip V", sel.flipV, { viewModel.updateSelectedLayer(true) { it.copy(flipV = !it.flipV) } })
                FdChip("Front", false, { viewModel.bringToFront(sel.id) })
                FdChip("Back", false, { viewModel.sendToBack(sel.id) })
            }
        } else {
            Text("Tap an overlay on the canvas or add a photo to customize it.", color = theme.textSecondary, fontSize = 12.5.sp)
        }
    }
}

@Composable
fun FdCornerRadiusPanel(state: FlagsDesignUiState, viewModel: FlagsDesignViewModel) {
    val theme = LocalMetaTheme.current
    val sel = state.selectedLayer
    if (sel == null || (sel.type != FdLayerType.IMAGE_OVERLAY && sel.type != FdLayerType.SHAPE_ELEMENT)) {
        Text("Select an image overlay or card element to adjust corner radius.", color = theme.textSecondary, fontSize = 12.5.sp)
        return
    }
    val cr = sel.cornerRadius
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Square" to 0f, "Slightly" to 8f, "Medium" to 20f, "Highly" to 42f, "Full" to 180f).forEach { (label, r) ->
                FdChip(label, !cr.independent && cr.uniformDp == r, {
                    viewModel.updateSelectedLayer(true) { it.copy(cornerRadius = it.cornerRadius.copy(uniformDp = r, independent = false, topLeftDp = r, topRightDp = r, bottomRightDp = r, bottomLeftDp = r)) }
                })
            }
        }
        TelegramSwitchRow("Independent Corners", cr.independent, { ind ->
            viewModel.updateSelectedLayer(true) { it.copy(cornerRadius = cr.copy(independent = ind)) }
        })
        if (!cr.independent) {
            FdLabeledSlider("All Corners", cr.uniformDp, 0f..180f, { v ->
                viewModel.updateSelectedLayer { it.copy(cornerRadius = cr.copy(uniformDp = v, topLeftDp = v, topRightDp = v, bottomRightDp = v, bottomLeftDp = v)) }
            }, valueText = "${cr.uniformDp.roundToInt()}dp")
        } else {
            FdLabeledSlider("Top Left", cr.topLeftDp, 0f..180f, { v -> viewModel.updateSelectedLayer { it.copy(cornerRadius = cr.copy(topLeftDp = v)) } }, valueText = "${cr.topLeftDp.roundToInt()}dp")
            FdLabeledSlider("Top Right", cr.topRightDp, 0f..180f, { v -> viewModel.updateSelectedLayer { it.copy(cornerRadius = cr.copy(topRightDp = v)) } }, valueText = "${cr.topRightDp.roundToInt()}dp")
            FdLabeledSlider("Bottom Right", cr.bottomRightDp, 0f..180f, { v -> viewModel.updateSelectedLayer { it.copy(cornerRadius = cr.copy(bottomRightDp = v)) } }, valueText = "${cr.bottomRightDp.roundToInt()}dp")
            FdLabeledSlider("Bottom Left", cr.bottomLeftDp, 0f..180f, { v -> viewModel.updateSelectedLayer { it.copy(cornerRadius = cr.copy(bottomLeftDp = v)) } }, valueText = "${cr.bottomLeftDp.roundToInt()}dp")
        }
    }
}

@Composable
fun FdBorderPanel(
    state: FlagsDesignUiState,
    viewModel: FlagsDesignViewModel,
    onPickColor: (String, Long, (Long) -> Unit) -> Unit
) {
    val theme = LocalMetaTheme.current
    val sel = state.selectedLayer
    if (sel == null || (sel.type != FdLayerType.IMAGE_OVERLAY && sel.type != FdLayerType.SHAPE_ELEMENT)) {
        Text("Select an image overlay or shape to edit its shape-hugging border.", color = theme.textSecondary, fontSize = 12.5.sp)
        return
    }
    val b = sel.border
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TelegramSwitchRow("Enable Border", b.enabled, { en ->
            viewModel.updateSelectedLayer(true) { it.copy(border = b.copy(enabled = en)) }
        })
        Text("Presets", color = theme.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FlagsDesignCatalog.borderPresets.forEach { preset ->
                FdChip(preset.name, b == preset.config, {
                    viewModel.updateSelectedLayer(true) { it.copy(border = preset.config) }
                })
            }
        }
        Text("Border Style (12)", color = theme.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FdBorderStyle.entries.forEach { st ->
                FdChip(st.label, b.style == st, {
                    viewModel.updateSelectedLayer(true) { it.copy(border = b.copy(enabled = true, style = st)) }
                })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FdBorderPosition.entries.forEach { pos ->
                FdChip(pos.label, b.position == pos, {
                    viewModel.updateSelectedLayer(true) { it.copy(border = b.copy(position = pos)) }
                })
            }
        }
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FdChip("Primary Color", false, {
                onPickColor("Border Color", b.colorHex) { hex -> viewModel.updateSelectedLayer(true) { it.copy(border = b.copy(colorHex = hex, enabled = true)) } }
            })
            if (b.style == FdBorderStyle.GRADIENT) {
                FdChip("Color 2", false, {
                    onPickColor("Gradient 2", b.gradientColor2Hex) { hex -> viewModel.updateSelectedLayer(true) { it.copy(border = b.copy(gradientColor2Hex = hex)) } }
                })
                FdChip("Color 3", false, {
                    onPickColor("Gradient 3", b.gradientColor3Hex) { hex -> viewModel.updateSelectedLayer(true) { it.copy(border = b.copy(gradientColor3Hex = hex)) } }
                })
            }
            FdChip("Glow Color", false, {
                onPickColor("Glow Color", b.glowColorHex) { hex -> viewModel.updateSelectedLayer(true) { it.copy(border = b.copy(glowColorHex = hex)) } }
            })
        }
        FdLabeledSlider("Thickness", b.thicknessDp, 0.5f..32f, { v -> viewModel.updateSelectedLayer { it.copy(border = b.copy(thicknessDp = v, enabled = true)) } }, valueText = "${String.format("%.1f", b.thicknessDp)}dp")
        FdLabeledSlider("Opacity", b.opacity, 0f..1f, { v -> viewModel.updateSelectedLayer { it.copy(border = b.copy(opacity = v)) } }, valueText = "${(b.opacity * 100).roundToInt()}%")
        FdLabeledSlider("Blur / Softness", b.blurDp, 0f..20f, { v -> viewModel.updateSelectedLayer { it.copy(border = b.copy(blurDp = v)) } }, valueText = "${b.blurDp.roundToInt()}dp")
        FdLabeledSlider("Glow Intensity", b.glowIntensity, 0f..1f, { v -> viewModel.updateSelectedLayer { it.copy(border = b.copy(glowIntensity = v)) } }, valueText = "${(b.glowIntensity * 100).roundToInt()}%")
        FdLabeledSlider("Glow Spread", b.glowSpreadDp, 2f..36f, { v -> viewModel.updateSelectedLayer { it.copy(border = b.copy(glowSpreadDp = v)) } }, valueText = "${b.glowSpreadDp.roundToInt()}dp")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FdChip("Outer Glow", b.outerGlow, { viewModel.updateSelectedLayer(true) { it.copy(border = b.copy(outerGlow = !b.outerGlow)) } })
            FdChip("Inner Glow", b.innerGlow, { viewModel.updateSelectedLayer(true) { it.copy(border = b.copy(innerGlow = !b.innerGlow)) } })
        }
        FdLabeledSlider("Shadow Intensity", b.shadowIntensity, 0f..1f, { v -> viewModel.updateSelectedLayer { it.copy(border = b.copy(shadowIntensity = v)) } }, valueText = "${(b.shadowIntensity * 100).roundToInt()}%")
        FdLabeledSlider("Shadow Distance", b.shadowDistanceDp, 0f..32f, { v -> viewModel.updateSelectedLayer { it.copy(border = b.copy(shadowDistanceDp = v)) } }, valueText = "${b.shadowDistanceDp.roundToInt()}dp")
        FdLabeledSlider("Shadow Angle", b.shadowAngleDeg, 0f..360f, { v -> viewModel.updateSelectedLayer { it.copy(border = b.copy(shadowAngleDeg = v)) } }, valueText = "${b.shadowAngleDeg.roundToInt()}°")
    }
}

@Composable
fun FdMaskShapePanel(state: FlagsDesignUiState, viewModel: FlagsDesignViewModel) {
    val theme = LocalMetaTheme.current
    val sel = state.selectedLayer
    if (sel == null || sel.type != FdLayerType.IMAGE_OVERLAY) {
        Text("Select an image overlay to apply one of 34 cutout mask shapes.", color = theme.textSecondary, fontSize = 12.5.sp)
        return
    }
    var category by remember { mutableStateOf<FdMaskCategory?>(null) }
    var search by remember { mutableStateOf("") }
    val filtered = remember(category, search) {
        val q = search.trim().lowercase()
        FdMaskShape.entries.filter {
            (category == null || it.category == category) && (q.isEmpty() || it.label.lowercase().contains(q))
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Search 34 mask shapes…") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FdChip("All", category == null, { category = null })
            FdMaskCategory.entries.forEach { cat ->
                FdChip(cat.label, category == cat, { category = cat })
            }
        }
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            filtered.forEach { shape ->
                FdChip(
                    label = shape.label,
                    selected = sel.maskShape == shape,
                    onClick = { viewModel.updateSelectedLayer(true) { it.copy(maskShape = shape) } }
                )
            }
        }
        FdLabeledSlider(
            label = "Mask Rotation",
            value = sel.maskRotationDeg,
            valueRange = -180f..180f,
            onValueChange = { v -> viewModel.updateSelectedLayer { it.copy(maskRotationDeg = v) } },
            valueText = "${sel.maskRotationDeg.roundToInt()}°"
        )
    }
}
