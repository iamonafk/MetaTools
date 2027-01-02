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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.viewmodel.FlagsDesignUiState
import com.example.viewmodel.FlagsDesignViewModel
import kotlin.math.roundToInt

/**
 * Tool panels Part B: Text Studio, Brush & Drawing Studio, Image Adjustments,
 * Effect Presets, Graphic Elements, Crop & Transform, and Layer Management.
 */
@Composable
fun FdTextPanel(
    state: FlagsDesignUiState,
    viewModel: FlagsDesignViewModel,
    onPickColor: (String, Long, (Long) -> Unit) -> Unit
) {
    val theme = LocalMetaTheme.current
    val sel = state.selectedLayer
    val ts = sel?.textStyle
    var fontQuery by remember { mutableStateOf("") }
    var fontCat by remember { mutableStateOf("All") }

    val fontImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) viewModel.importCustomFont(uri) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { viewModel.addTextLayer() },
                colors = ButtonDefaults.buttonColors(containerColor = theme.accent, contentColor = theme.onAccent),
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("+ Add Text") }
            OutlinedButton(
                onClick = { fontImportLauncher.launch(arrayOf("font/ttf", "font/otf", "application/x-font-ttf", "application/octet-stream")) },
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Import TTF/OTF") }
            FlagsDesignCatalog.textPresets.forEach { preset ->
                FdChip(preset.name, false, {
                    if (sel?.type == FdLayerType.TEXT) {
                        viewModel.updateSelectedLayer(true) { it.copy(textStyle = preset.style.copy(text = ts?.text ?: preset.style.text)) }
                    } else {
                        viewModel.addTextLayer(preset.style)
                    }
                })
            }
        }

        if (ts == null) {
            Text("Tap + Add Text or select a text layer on the canvas to style it.", color = theme.textSecondary, fontSize = 12.5.sp)
            return@Column
        }

        OutlinedTextField(
            value = ts.text,
            onValueChange = { v -> viewModel.updateSelectedLayer { it.copy(textStyle = ts.copy(text = v)) } },
            label = { Text("Text Content (multiline supported)") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth()
        )

        // Formatting toggles
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FdChip("Bold", ts.isBold, { viewModel.updateSelectedLayer(true) { it.copy(textStyle = ts.copy(isBold = !ts.isBold)) } })
            FdChip("Italic", ts.isItalic, { viewModel.updateSelectedLayer(true) { it.copy(textStyle = ts.copy(isItalic = !ts.isItalic)) } })
            FdChip("Underline", ts.isUnderline, { viewModel.updateSelectedLayer(true) { it.copy(textStyle = ts.copy(isUnderline = !ts.isUnderline)) } })
            FdChip("Strike", ts.isStrikethrough, { viewModel.updateSelectedLayer(true) { it.copy(textStyle = ts.copy(isStrikethrough = !ts.isStrikethrough)) } })
            FdTextAlignment.entries.forEach { al ->
                FdChip(al.label, ts.alignment == al, { viewModel.updateSelectedLayer(true) { it.copy(textStyle = ts.copy(alignment = al)) } })
            }
        }

        // Fonts browser
        OutlinedTextField(
            value = fontQuery,
            onValueChange = { fontQuery = it },
            placeholder = { Text("Search fonts (${state.allFonts.size})…") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        val categories = remember(state.allFonts) { listOf("All", "Favorites", "Recent") + state.allFonts.map { it.category }.distinct() }
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            categories.forEach { c -> FdChip(c, fontCat == c, { fontCat = c }) }
        }
        val fonts = remember(state.allFonts, fontQuery, fontCat, state.prefs.favoriteFontIds, state.prefs.recentFontIds) {
            val q = fontQuery.trim().lowercase()
            state.allFonts.filter { f ->
                val catOk = when (fontCat) {
                    "All" -> true
                    "Favorites" -> f.id in state.prefs.favoriteFontIds
                    "Recent" -> f.id in state.prefs.recentFontIds
                    else -> f.category == fontCat
                }
                catOk && (q.isEmpty() || f.displayName.lowercase().contains(q) || f.category.lowercase().contains(q))
            }
        }
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            fonts.forEach { font ->
                val fav = font.id in state.prefs.favoriteFontIds
                Surface(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            viewModel.recordRecentFont(font.id)
                            viewModel.updateSelectedLayer(true) { it.copy(textStyle = ts.copy(fontId = font.id)) }
                        },
                    shape = RoundedCornerShape(10.dp),
                    color = if (ts.fontId == font.id) theme.accent.copy(alpha = 0.16f) else theme.surface,
                    border = BorderStroke(0.8.dp, if (ts.fontId == font.id) theme.accent else theme.border)
                ) {
                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(font.displayName, color = theme.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        IconButton(onClick = { viewModel.toggleFavoriteFont(font.id) }, modifier = Modifier.size(32.dp)) {
                            Icon(
                                if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Favorite font",
                                tint = if (fav) theme.accent else theme.textTertiary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }

        // Colors & styling controls
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FdChip("Text Color", false, {
                onPickColor("Text Color", ts.colorHex) { hex -> viewModel.updateSelectedLayer(true) { it.copy(textStyle = ts.copy(colorHex = hex)) } }
            })
            FdChip("Gradient", ts.gradientEnabled, { viewModel.updateSelectedLayer(true) { it.copy(textStyle = ts.copy(gradientEnabled = !ts.gradientEnabled)) } })
            if (ts.gradientEnabled) {
                FdChip("Grad Color 2", false, {
                    onPickColor("Text Gradient 2", ts.gradientColor2Hex) { hex -> viewModel.updateSelectedLayer(true) { it.copy(textStyle = ts.copy(gradientColor2Hex = hex)) } }
                })
            }
            FdChip("Background Pill", ts.bgEnabled, { viewModel.updateSelectedLayer(true) { it.copy(textStyle = ts.copy(bgEnabled = !ts.bgEnabled)) } })
            if (ts.bgEnabled) {
                FdChip("Pill Color", false, {
                    onPickColor("Pill Color", ts.bgColorHex) { hex -> viewModel.updateSelectedLayer(true) { it.copy(textStyle = ts.copy(bgColorHex = hex)) } }
                })
            }
            FdChip("Border", ts.borderEnabled, { viewModel.updateSelectedLayer(true) { it.copy(textStyle = ts.copy(borderEnabled = !ts.borderEnabled)) } })
            FdChip("Shadow", ts.shadowEnabled, { viewModel.updateSelectedLayer(true) { it.copy(textStyle = ts.copy(shadowEnabled = !ts.shadowEnabled)) } })
            FdChip("Glow", ts.glowEnabled, { viewModel.updateSelectedLayer(true) { it.copy(textStyle = ts.copy(glowEnabled = !ts.glowEnabled)) } })
            FdChip("Outline", ts.outlineEnabled, { viewModel.updateSelectedLayer(true) { it.copy(textStyle = ts.copy(outlineEnabled = !ts.outlineEnabled)) } })
        }

        FdLabeledSlider("Font Size", ts.fontSizeSp, 10f..96f, { v -> viewModel.updateSelectedLayer { it.copy(textStyle = ts.copy(fontSizeSp = v)) } }, valueText = "${ts.fontSizeSp.roundToInt()}sp")
        FdLabeledSlider("Letter Spacing", ts.letterSpacing, -0.1f..0.6f, { v -> viewModel.updateSelectedLayer { it.copy(textStyle = ts.copy(letterSpacing = v)) } }, valueText = String.format("%.2f", ts.letterSpacing))
        FdLabeledSlider("Line Height", ts.lineHeight, 0.8f..2.2f, { v -> viewModel.updateSelectedLayer { it.copy(textStyle = ts.copy(lineHeight = v)) } }, valueText = String.format("%.2f", ts.lineHeight))
        FdLabeledSlider("Curved Text", ts.curvedAmount, -1f..1f, { v -> viewModel.updateSelectedLayer { it.copy(textStyle = ts.copy(curvedAmount = v)) } }, valueText = "${(ts.curvedAmount * 100).roundToInt()}%")
        if (ts.bgEnabled) {
            FdLabeledSlider("Pill Padding", ts.bgPaddingDp, 2f..28f, { v -> viewModel.updateSelectedLayer { it.copy(textStyle = ts.copy(bgPaddingDp = v)) } }, valueText = "${ts.bgPaddingDp.roundToInt()}dp")
            FdLabeledSlider("Pill Radius", ts.bgRadiusDp, 0f..40f, { v -> viewModel.updateSelectedLayer { it.copy(textStyle = ts.copy(bgRadiusDp = v)) } }, valueText = "${ts.bgRadiusDp.roundToInt()}dp")
        }
    }
}

@Composable
fun FdBrushPanel(
    state: FlagsDesignUiState,
    viewModel: FlagsDesignViewModel,
    onPickColor: (String, Long, (Long) -> Unit) -> Unit
) {
    val theme = LocalMetaTheme.current
    val bs = state.brushSettings
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Draw directly on the canvas with your finger (13 brushes)", color = theme.textSecondary, fontSize = 12.sp)
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FdBrushType.entries.forEach { bt ->
                FdChip(bt.label, bs.brushType == bt, { viewModel.updateBrushSettings { it.copy(brushType = bt) } })
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(bs.colorHex))
                    .border(1.dp, theme.border, CircleShape)
                    .clickable {
                        onPickColor("Brush Color", bs.colorHex) { hex -> viewModel.updateBrushSettings { it.copy(colorHex = hex) } }
                    }
            )
            FdChip("Undo Stroke", false, { viewModel.undoLastStroke() })
            FdChip("Clear Layer", false, { viewModel.clearDrawingLayer() })
        }
        FdLabeledSlider("Brush Size", bs.sizeDp, 1f..42f, { v -> viewModel.updateBrushSettings { it.copy(sizeDp = v) } }, valueText = "${bs.sizeDp.roundToInt()}dp")
        FdLabeledSlider("Opacity", bs.opacity, 0.05f..1f, { v -> viewModel.updateBrushSettings { it.copy(opacity = v) } }, valueText = "${(bs.opacity * 100).roundToInt()}%")
        FdLabeledSlider("Hardness", bs.hardness, 0.1f..1f, { v -> viewModel.updateBrushSettings { it.copy(hardness = v) } }, valueText = "${(bs.hardness * 100).roundToInt()}%")
        FdLabeledSlider("Spacing", bs.spacing, 0.05f..1f, { v -> viewModel.updateBrushSettings { it.copy(spacing = v) } }, valueText = "${(bs.spacing * 100).roundToInt()}%")
    }
}

@Composable
fun FdAdjustmentsPanel(state: FlagsDesignUiState, viewModel: FlagsDesignViewModel) {
    val theme = LocalMetaTheme.current
    val sel = state.selectedLayer
    val editingOverlay = sel != null && sel.type == FdLayerType.IMAGE_OVERLAY
    val adj = if (editingOverlay) sel!!.adjustments else state.activeProject.background.adjustments

    fun updateAdj(fn: (FdImageAdjustments) -> FdImageAdjustments) {
        if (editingOverlay) viewModel.updateSelectedLayer { it.copy(adjustments = fn(it.adjustments)) }
        else viewModel.updateBackground { it.copy(adjustments = fn(it.adjustments)) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (editingOverlay) "Editing Overlay: ${sel?.name}" else "Editing Background",
                color = theme.accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            FdChip("Reset", false, { updateAdj { FdImageAdjustments() } })
        }
        FdLabeledSlider("Brightness", adj.brightness, -1f..1f, { v -> updateAdj { it.copy(brightness = v) } }, valueText = "${(adj.brightness * 100).roundToInt()}")
        FdLabeledSlider("Contrast", adj.contrast, 0.2f..2.2f, { v -> updateAdj { it.copy(contrast = v) } }, valueText = "${(adj.contrast * 100).roundToInt()}%")
        FdLabeledSlider("Saturation", adj.saturation, 0f..2.5f, { v -> updateAdj { it.copy(saturation = v) } }, valueText = "${(adj.saturation * 100).roundToInt()}%")
        FdLabeledSlider("Exposure", adj.exposure, -1f..1f, { v -> updateAdj { it.copy(exposure = v) } }, valueText = "${(adj.exposure * 100).roundToInt()}")
        FdLabeledSlider("Highlights", adj.highlights, -1f..1f, { v -> updateAdj { it.copy(highlights = v) } }, valueText = "${(adj.highlights * 100).roundToInt()}")
        FdLabeledSlider("Shadows", adj.shadows, -1f..1f, { v -> updateAdj { it.copy(shadows = v) } }, valueText = "${(adj.shadows * 100).roundToInt()}")
        FdLabeledSlider("Temperature", adj.temperature, -1f..1f, { v -> updateAdj { it.copy(temperature = v) } }, valueText = "${(adj.temperature * 100).roundToInt()}")
        FdLabeledSlider("Tint", adj.tint, -1f..1f, { v -> updateAdj { it.copy(tint = v) } }, valueText = "${(adj.tint * 100).roundToInt()}")
        FdLabeledSlider("Clarity", adj.clarity, 0f..1f, { v -> updateAdj { it.copy(clarity = v) } }, valueText = "${(adj.clarity * 100).roundToInt()}%")
        FdLabeledSlider("Fade", adj.fade, 0f..1f, { v -> updateAdj { it.copy(fade = v) } }, valueText = "${(adj.fade * 100).roundToInt()}%")
        FdLabeledSlider("Vibrance", adj.vibrance, -1f..1f, { v -> updateAdj { it.copy(vibrance = v) } }, valueText = "${(adj.vibrance * 100).roundToInt()}")
        FdLabeledSlider("Hue", adj.hue, -180f..180f, { v -> updateAdj { it.copy(hue = v) } }, valueText = "${adj.hue.roundToInt()}°")
        FdLabeledSlider("Gamma", adj.gamma, 0.4f..2.2f, { v -> updateAdj { it.copy(gamma = v) } }, valueText = String.format("%.2f", adj.gamma))
        FdLabeledSlider("Blur", adj.blur, 0f..22f, { v -> updateAdj { it.copy(blur = v) } }, valueText = "${adj.blur.roundToInt()}")
        FdLabeledSlider("Vignette", adj.vignette, 0f..1f, { v -> updateAdj { it.copy(vignette = v) } }, valueText = "${(adj.vignette * 100).roundToInt()}%")
        FdLabeledSlider("Grain / Noise", adj.grain, 0f..1f, { v -> updateAdj { it.copy(grain = v, noise = v) } }, valueText = "${(adj.grain * 100).roundToInt()}%")
        FdLabeledSlider("Red Balance", adj.redBalance, 0.4f..1.6f, { v -> updateAdj { it.copy(redBalance = v) } }, valueText = "${(adj.redBalance * 100).roundToInt()}%")
        FdLabeledSlider("Green Balance", adj.greenBalance, 0.4f..1.6f, { v -> updateAdj { it.copy(greenBalance = v) } }, valueText = "${(adj.greenBalance * 100).roundToInt()}%")
        FdLabeledSlider("Blue Balance", adj.blueBalance, 0.4f..1.6f, { v -> updateAdj { it.copy(blueBalance = v) } }, valueText = "${(adj.blueBalance * 100).roundToInt()}%")
    }
}

@Composable
fun FdEffectsPanel(
    state: FlagsDesignUiState,
    viewModel: FlagsDesignViewModel,
    onPickColor: (String, Long, (Long) -> Unit) -> Unit
) {
    val theme = LocalMetaTheme.current
    val sel = state.selectedLayer
    val editingOverlay = sel != null && sel.type == FdLayerType.IMAGE_OVERLAY
    val adj = if (editingOverlay) sel!!.adjustments else state.activeProject.background.adjustments

    fun updateAdj(fn: (FdImageAdjustments) -> FdImageAdjustments) {
        if (editingOverlay) viewModel.updateSelectedLayer(true) { it.copy(adjustments = fn(it.adjustments)) }
        else viewModel.updateBackground(true) { it.copy(adjustments = fn(it.adjustments)) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(if (editingOverlay) "Filter Presets (${sel?.name})" else "Filter Presets (Background)", color = theme.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FdEffectPreset.entries.forEach { preset ->
                FdChip(preset.label, adj.effectPreset == preset, {
                    updateAdj { it.copy(effectPreset = preset) }
                })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FdChip("Tint Overlay Color", false, {
                onPickColor("Overlay Tint", adj.overlayColorHex.takeIf { it != 0L } ?: 0x8800E676L) { hex ->
                    updateAdj { it.copy(overlayColorHex = hex, overlayOpacity = if (it.overlayOpacity < 0.05f) 0.25f else it.overlayOpacity) }
                }
            })
            FdChip(if (state.beforeAfterMode) "Viewing Original" else "Compare Original", state.beforeAfterMode, {
                viewModel.toggleBeforeAfterMode()
            })
        }
        FdLabeledSlider(
            label = "Tint Overlay Opacity",
            value = adj.overlayOpacity,
            valueRange = 0f..1f,
            onValueChange = { v ->
                if (editingOverlay) viewModel.updateSelectedLayer { it.copy(adjustments = it.adjustments.copy(overlayOpacity = v)) }
                else viewModel.updateBackground { it.copy(adjustments = it.adjustments.copy(overlayOpacity = v)) }
            },
            valueText = "${(adj.overlayOpacity * 100).roundToInt()}%"
        )
    }
}

@Composable
fun FdElementsPanel(
    state: FlagsDesignUiState,
    viewModel: FlagsDesignViewModel,
    onPickColor: (String, Long, (Long) -> Unit) -> Unit
) {
    val theme = LocalMetaTheme.current
    val sel = state.selectedLayer
    val pngPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) viewModel.addPhotoAsOverlay(uri.toString()) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FdChip("Custom PNG Sticker", false, {
                pngPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            })
            if (sel?.type == FdLayerType.SHAPE_ELEMENT) {
                FdChip("Shape Color", false, {
                    onPickColor("Element Color", sel.shapeColorHex) { hex ->
                        viewModel.updateSelectedLayer(true) { it.copy(shapeColorHex = hex) }
                    }
                })
            }
        }
        val categories = remember { FdShapeElementKind.entries.map { it.category }.distinct() }
        categories.forEach { cat ->
            Text(cat, color = theme.textTertiary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FdShapeElementKind.entries.filter { it.category == cat }.forEach { kind ->
                    FdChip(kind.label, sel?.shapeKind == kind, { viewModel.addShapeElement(kind, 0xFF00E676L) })
                }
            }
        }
    }
}

@Composable
fun FdCropTransformPanel(state: FlagsDesignUiState, viewModel: FlagsDesignViewModel) {
    val theme = LocalMetaTheme.current
    val sel = state.selectedLayer
    val editingOverlay = sel != null && sel.type == FdLayerType.IMAGE_OVERLAY
    val crop = if (editingOverlay) sel!!.crop else state.activeProject.background.crop

    fun updateCrop(fn: (FdCropRect) -> FdCropRect) {
        if (editingOverlay) viewModel.updateSelectedLayer { it.copy(crop = fn(it.crop).normalized()) }
        else viewModel.updateBackground { it.copy(crop = fn(it.crop).normalized()) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            if (editingOverlay) "Crop & Transform: ${sel?.name}" else "Crop & Transform: Background",
            color = theme.accent,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FdCropRatio.entries.forEach { r ->
                FdChip(r.label, crop.ratioMode == r, {
                    updateCrop {
                        if (r.ratio == null) it.copy(ratioMode = r)
                        else {
                            val pad = if (r.ratio > 1f) 0.12f else 0.10f
                            FdCropRect(pad, pad, 1f - pad, 1f - pad, r).normalized()
                        }
                    }
                })
            }
            FdChip("Reset", false, { updateCrop { FdCropRect() } })
        }
        FdLabeledSlider("Crop Left", crop.left, 0f..0.45f, { v -> updateCrop { it.copy(left = v) } }, valueText = "${(crop.left * 100).roundToInt()}%")
        FdLabeledSlider("Crop Top", crop.top, 0f..0.45f, { v -> updateCrop { it.copy(top = v) } }, valueText = "${(crop.top * 100).roundToInt()}%")
        FdLabeledSlider("Crop Right", crop.right, 0.55f..1f, { v -> updateCrop { it.copy(right = v) } }, valueText = "${(crop.right * 100).roundToInt()}%")
        FdLabeledSlider("Crop Bottom", crop.bottom, 0.55f..1f, { v -> updateCrop { it.copy(bottom = v) } }, valueText = "${(crop.bottom * 100).roundToInt()}%")

        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FdChip("Rotate -90°", false, {
                if (editingOverlay) viewModel.updateSelectedLayer(true) { it.copy(rotationDeg = (it.rotationDeg - 90f) % 360f) }
                else viewModel.updateBackground(true) { it.copy(rotationDeg = (it.rotationDeg - 90f) % 360f) }
            })
            FdChip("Rotate +90°", false, {
                if (editingOverlay) viewModel.updateSelectedLayer(true) { it.copy(rotationDeg = (it.rotationDeg + 90f) % 360f) }
                else viewModel.updateBackground(true) { it.copy(rotationDeg = (it.rotationDeg + 90f) % 360f) }
            })
            FdChip("Flip H", if (editingOverlay) sel!!.flipH else state.activeProject.background.flipH, {
                if (editingOverlay) viewModel.updateSelectedLayer(true) { it.copy(flipH = !it.flipH) }
                else viewModel.updateBackground(true) { it.copy(flipH = !it.flipH) }
            })
            FdChip("Flip V", if (editingOverlay) sel!!.flipV else state.activeProject.background.flipV, {
                if (editingOverlay) viewModel.updateSelectedLayer(true) { it.copy(flipV = !it.flipV) }
                else viewModel.updateBackground(true) { it.copy(flipV = !it.flipV) }
            })
        }
    }
}

@Composable
fun FdLayersPanel(state: FlagsDesignUiState, viewModel: FlagsDesignViewModel) {
    val theme = LocalMetaTheme.current
    val layers = state.activeProject.layers.asReversed() // top layer first
    var renamingLayer by remember { mutableStateOf<FdLayer?>(null) }
    var renameText by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.multiSelectedLayerIds.size >= 2) {
                FdChip("Group (${state.multiSelectedLayerIds.size})", true, { viewModel.groupSelectedLayers() })
                FdChip("Merge Draw", false, { viewModel.mergeSelectedDrawingLayers() })
            }
            if (state.selectedLayer?.groupId != null) {
                FdChip("Ungroup", false, { viewModel.ungroupSelectedLayer() })
            }
            if (state.selectedLayer != null) {
                FdChip("Copy", false, { viewModel.copyLayer() })
            }
            if (state.clipboardLayer != null) {
                FdChip("Paste", false, { viewModel.pasteLayer() })
            }
        }

        if (layers.isEmpty()) {
            Text("No layers yet. Add an overlay, text, shape, or brush drawing.", color = theme.textSecondary, fontSize = 12.5.sp)
        } else {
            layers.forEach { layer ->
                val isSelected = layer.id == state.selectedLayerId
                val isMulti = layer.id in state.multiSelectedLayerIds
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { viewModel.selectLayer(layer.id) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) theme.accent.copy(alpha = 0.14f) else theme.surface,
                    border = BorderStroke(if (isSelected || isMulti) 1.2.dp else 0.6.dp, if (isSelected || isMulti) theme.accent else theme.border)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Checkbox(
                                checked = isMulti,
                                onCheckedChange = { viewModel.toggleLayerMultiSelect(layer.id) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(layer.name, color = theme.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${layer.type.label}${if (layer.groupId != null) " • Grouped" else ""} • ${(layer.opacity * 100).roundToInt()}%",
                                    color = theme.textSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            IconButton(onClick = { viewModel.updateLayerById(layer.id) { it.copy(visible = !it.visible) } }) {
                                SolarIcon(if (layer.visible) SolarBoldIcons.Eye else SolarBoldIcons.EyeOff, contentDescription = "Toggle visibility", tint = theme.textSecondary, size = 18.dp)
                            }
                            IconButton(onClick = { viewModel.updateLayerById(layer.id) { it.copy(locked = !it.locked) } }) {
                                SolarIcon(SolarBoldIcons.Lock, contentDescription = "Toggle lock", tint = if (layer.locked) theme.accent else theme.textTertiary, size = 17.dp)
                            }
                        }
                        if (isSelected) {
                            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FdChip("Up", false, { viewModel.reorderLayer(layer.id, moveUp = true) })
                                FdChip("Down", false, { viewModel.reorderLayer(layer.id, moveUp = false) })
                                FdChip("Front", false, { viewModel.bringToFront(layer.id) })
                                FdChip("Back", false, { viewModel.sendToBack(layer.id) })
                                FdChip("Rename", false, { renamingLayer = layer; renameText = layer.name })
                                FdChip("Duplicate", false, { viewModel.duplicateLayer(layer.id) })
                                FdChip("Delete", false, { viewModel.deleteLayer(layer.id) })
                            }
                        }
                    }
                }
            }
        }
    }

    renamingLayer?.let { target ->
        AlertDialog(
            onDismissRequest = { renamingLayer = null },
            title = { Text("Rename Layer") },
            text = { OutlinedTextField(value = renameText, onValueChange = { renameText = it }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    val clean = renameText.trim()
                    if (clean.isNotEmpty()) viewModel.updateLayerById(target.id) { it.copy(name = clean) }
                    renamingLayer = null
                }) { Text("Save", color = theme.accent) }
            },
            dismissButton = { TextButton(onClick = { renamingLayer = null }) { Text("Cancel") } }
        )
    }
}
