package com.example.ui.screens.flagsdesign

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.FdEditorTool
import com.example.model.FdLayerType
import com.example.model.FdStrokePoint
import com.example.ui.components.telegram.TelegramCompactPopupMenu
import com.example.ui.components.telegram.TelegramPopupMenuItem
import com.example.ui.icons.SolarBoldIcons
import com.example.ui.icons.SolarIcon
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.FlagsDesignDestination
import com.example.viewmodel.FlagsDesignUiState
import com.example.viewmodel.FlagsDesignViewModel
import kotlin.math.abs

private data class ActiveColorRequest(
    val title: String,
    val initialHex: Long,
    val onApply: (Long) -> Unit
)

/**
 * Full professional Flags Design editing workspace:
 * - Prominent centered canvas rendering real high-quality preview bitmap
 * - Live finger drag, pinch-to-zoom, and two-finger rotate on selected layer
 * - Direct finger brush drawing when BRUSH tool is active
 * - Direct canvas pixel eyedropper when eyedropper mode is active
 * - Optional grid, rulers, and alignment center snapping guides
 * - Scrollable bottom tool rail with collapsible focused panel
 */
@Composable
fun FlagsDesignEditorScreen(
    state: FlagsDesignUiState,
    viewModel: FlagsDesignViewModel,
    onBack: () -> Unit
) {
    val theme = LocalMetaTheme.current
    var colorRequest by remember { mutableStateOf<ActiveColorRequest?>(null) }
    var saveMenuOpen by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showSaveAsDialog by remember { mutableStateOf(false) }
    var dialogText by remember { mutableStateOf("") }
    var showSaveTemplateDialog by remember { mutableStateOf(false) }
    var liveStroke by remember { mutableStateOf<List<FdStrokePoint>>(emptyList()) }

    val activeProject = state.activeProject
    val canvasConfig = activeProject.canvas
    val currentOnPickColor: (String, Long, (Long) -> Unit) -> Unit = { title, hex, cb ->
        colorRequest = ActiveColorRequest(title, hex) { selected ->
            viewModel.recordRecentColor(selected)
            cb(selected)
        }
    }

    if (state.fullScreenPreview) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable { viewModel.toggleFullScreenPreview(false) }
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.Center
        ) {
            state.previewBitmap?.let { bmp ->
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .aspectRatio(canvasConfig.aspectRatio.coerceIn(0.4f, 2.2f))
                ) {
                    drawImage(
                        image = bmp.asImageBitmap(),
                        dstSize = IntSize(size.width.toInt(), size.height.toInt())
                    )
                }
            }
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp),
                shape = RoundedCornerShape(20.dp),
                color = Color.Black.copy(alpha = 0.65f)
            ) {
                Text("Tap anywhere to exit preview", color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(theme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .background(theme.surface)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("fd_editor_back_button")) {
                SolarIcon(SolarBoldIcons.ArrowLeft, contentDescription = "Back", tint = theme.textPrimary)
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { dialogText = activeProject.name; showRenameDialog = true }
                    .padding(horizontal = 4.dp, vertical = 4.dp)
            ) {
                Text(
                    activeProject.name,
                    color = theme.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${canvasConfig.widthPx}×${canvasConfig.heightPx} • ${activeProject.layers.size} layers",
                    color = theme.textSecondary,
                    fontSize = 10.5.sp,
                    maxLines = 1
                )
            }
            IconButton(onClick = { viewModel.undo() }, enabled = state.canUndo, modifier = Modifier.testTag("fd_editor_undo_button")) {
                SolarIcon(SolarBoldIcons.Undo, contentDescription = "Undo", tint = if (state.canUndo) theme.textPrimary else theme.textTertiary, size = 19.dp)
            }
            IconButton(onClick = { viewModel.redo() }, enabled = state.canRedo, modifier = Modifier.testTag("fd_editor_redo_button")) {
                Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo", tint = if (state.canRedo) theme.textPrimary else theme.textTertiary, modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = { viewModel.toggleFullScreenPreview(true) }, modifier = Modifier.testTag("fd_editor_preview_button")) {
                SolarIcon(SolarBoldIcons.Eye, contentDescription = "Full-screen preview", tint = theme.textPrimary, size = 19.dp)
            }
            Box {
                IconButton(onClick = { saveMenuOpen = true }, modifier = Modifier.testTag("fd_editor_save_menu_button")) {
                    SolarIcon(SolarBoldIcons.Save, contentDescription = "Save options", tint = theme.accent, size = 19.dp)
                }
                TelegramCompactPopupMenu(expanded = saveMenuOpen, onDismissRequest = { saveMenuOpen = false }) {
                    TelegramPopupMenuItem("Save Project", SolarBoldIcons.Save, { viewModel.saveCurrentProject(); saveMenuOpen = false }, highlightAccent = true)
                    TelegramPopupMenuItem("Save As Copy…", SolarBoldIcons.Copy, { dialogText = "${activeProject.name} Copy"; showSaveAsDialog = true; saveMenuOpen = false })
                    TelegramPopupMenuItem("Save as Template…", SolarBoldIcons.Bookmark, { dialogText = activeProject.name; showSaveTemplateDialog = true; saveMenuOpen = false })
                    TelegramPopupMenuItem(if (state.beforeAfterMode) "Exit Compare" else "Before / After", SolarBoldIcons.Eye, { viewModel.toggleBeforeAfterMode(); saveMenuOpen = false })
                    TelegramPopupMenuItem("Projects & Templates", SolarBoldIcons.Layers, { viewModel.navigateTo(FlagsDesignDestination.PROJECTS_TEMPLATES); saveMenuOpen = false })
                    TelegramPopupMenuItem("Open Gallery", SolarBoldIcons.Image, { viewModel.navigateTo(FlagsDesignDestination.GALLERY); saveMenuOpen = false })
                }
            }
            IconButton(
                onClick = { viewModel.navigateTo(FlagsDesignDestination.EXPORT) },
                modifier = Modifier.testTag("fd_editor_export_button")
            ) {
                SolarIcon(SolarBoldIcons.Download, contentDescription = "Export", tint = theme.accent, size = 20.dp)
            }
        }

        // Eyedropper active banner
        if (state.eyedropperMode) {
            Surface(color = theme.accent.copy(alpha = 0.16f), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Tap anywhere on the canvas to sample a color", color = theme.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = { viewModel.toggleEyedropperMode(false) }) { Text("Cancel") }
                }
            }
        }

        // Center Canvas Area
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(if (theme.isLightSurface) Color(0xFFE9EDF2) else Color(0xFF07080A))
                .padding(14.dp),
            contentAlignment = Alignment.Center
        ) {
            val isBrushActive = state.activeTool == FdEditorTool.BRUSH && !state.eyedropperMode
            val accentColor = theme.accent
            val selectedLayer = state.selectedLayer

            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .aspectRatio(canvasConfig.aspectRatio.coerceIn(0.45f, 2.1f), matchHeightConstraintsFirst = false)
                    .clip(RoundedCornerShape(4.dp))
                    .border(0.8.dp, theme.border, RoundedCornerShape(4.dp))
                    .pointerInput(state.eyedropperMode, activeProject.layers) {
                        detectTapGestures { offset ->
                            val nx = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            val ny = (offset.y / size.height.toFloat()).coerceIn(0f, 1f)
                            if (state.eyedropperMode) {
                                viewModel.pickColorFromCanvasNormalized(nx, ny)
                            } else if (!isBrushActive) {
                                val hit = viewModel.hitTestLayerAt(nx, ny)
                                viewModel.selectLayer(hit?.id)
                            }
                        }
                    }
                    .then(
                        if (isBrushActive) {
                            Modifier.pointerInput(state.brushSettings) {
                                detectDragGestures(
                                    onDragStart = { start ->
                                        liveStroke = listOf(FdStrokePoint((start.x / size.width).coerceIn(0f, 1f), (start.y / size.height).coerceIn(0f, 1f)))
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        val pt = FdStrokePoint((change.position.x / size.width).coerceIn(0f, 1f), (change.position.y / size.height).coerceIn(0f, 1f))
                                        liveStroke = liveStroke + pt
                                    },
                                    onDragEnd = {
                                        if (liveStroke.isNotEmpty()) viewModel.appendBrushStroke(liveStroke)
                                        liveStroke = emptyList()
                                    },
                                    onDragCancel = { liveStroke = emptyList() }
                                )
                            }
                        } else {
                            Modifier.pointerInput(state.selectedLayerId, canvasConfig.enableSnapping) {
                                detectTransformGestures { _, pan, zoom, rotation ->
                                    if (state.selectedLayerId != null && !state.eyedropperMode) {
                                        val dx = pan.x / size.width.toFloat()
                                        val dy = pan.y / size.height.toFloat()
                                        viewModel.transformSelectedLayerLive(dx, dy, zoom, rotation)
                                    }
                                }
                            }
                        }
                    )
            ) {
                Canvas(modifier = Modifier.fillMaxSize().testTag("fd_editor_live_canvas")) {
                    // Rendered project bitmap
                    state.previewBitmap?.let { bmp ->
                        drawImage(
                            image = bmp.asImageBitmap(),
                            dstSize = IntSize(size.width.toInt(), size.height.toInt())
                        )
                    }

                    // Live brush preview stroke while finger is down
                    if (liveStroke.size >= 2) {
                        val strokeColor = Color(state.brushSettings.colorHex).copy(alpha = state.brushSettings.opacity.coerceIn(0.1f, 1f))
                        for (i in 1 until liveStroke.size) {
                            drawLine(
                                color = strokeColor,
                                start = Offset(liveStroke[i - 1].x * size.width, liveStroke[i - 1].y * size.height),
                                end = Offset(liveStroke[i].x * size.width, liveStroke[i].y * size.height),
                                strokeWidth = state.brushSettings.sizeDp * density * 0.7f
                            )
                        }
                    }

                    // Optional Grid overlay
                    if (canvasConfig.showGrid) {
                        val gp = Color.White.copy(alpha = 0.22f)
                        for (i in 1..2) {
                            val gx = size.width * i / 3f
                            val gy = size.height * i / 3f
                            drawLine(gp, Offset(gx, 0f), Offset(gx, size.height), 1f)
                            drawLine(gp, Offset(0f, gy), Offset(size.width, gy), 1f)
                        }
                    }

                    // Optional Rulers
                    if (canvasConfig.showRulers) {
                        val rp = Color.White.copy(alpha = 0.45f)
                        for (i in 0..10) {
                            val rx = size.width * i / 10f
                            val ry = size.height * i / 10f
                            drawLine(rp, Offset(rx, 0f), Offset(rx, if (i % 5 == 0) 14f else 7f), 1.5f)
                            drawLine(rp, Offset(0f, ry), Offset(if (i % 5 == 0) 14f else 7f, ry), 1.5f)
                        }
                    }

                    // Center snapping guides when selected layer snaps to center
                    if (canvasConfig.showGuides && selectedLayer != null) {
                        val guideP = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                        if (abs(selectedLayer.x - 0.5f) < 0.008f) {
                            drawLine(accentColor.copy(alpha = 0.8f), Offset(size.width / 2f, 0f), Offset(size.width / 2f, size.height), 1.5f, pathEffect = guideP)
                        }
                        if (abs(selectedLayer.y - 0.5f) < 0.008f) {
                            drawLine(accentColor.copy(alpha = 0.8f), Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), 1.5f, pathEffect = guideP)
                        }
                    }

                    // Selection frame + corner handles
                    if (selectedLayer != null && selectedLayer.visible && selectedLayer.type != FdLayerType.DRAWING && !isBrushActive) {
                        val lw = selectedLayer.widthRatio * size.width
                        val lh = selectedLayer.heightRatio * size.width
                        val cx = selectedLayer.x * size.width
                        val cy = selectedLayer.y * size.height
                        rotate(selectedLayer.rotationDeg, pivot = Offset(cx, cy)) {
                            val tl = Offset(cx - lw / 2f, cy - lh / 2f)
                            drawRect(
                                color = accentColor,
                                topLeft = tl,
                                size = Size(lw, lh),
                                style = Stroke(width = 2.5f)
                            )
                            val hr = 6.dp.toPx()
                            listOf(
                                tl,
                                Offset(tl.x + lw, tl.y),
                                Offset(tl.x, tl.y + lh),
                                Offset(tl.x + lw, tl.y + lh)
                            ).forEach { corner ->
                                drawCircle(Color.White, radius = hr, center = corner)
                                drawCircle(accentColor, radius = hr, center = corner, style = Stroke(2f))
                            }
                        }
                    }
                }

                if (state.beforeAfterMode) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                    ) {
                        Text("BEFORE (Original)", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                }
            }

            if (state.isRenderingPreview) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(18.dp),
                    strokeWidth = 2.dp,
                    color = theme.accent
                )
            }
        }

        // Collapsible active tool panel
        AnimatedVisibility(visible = state.toolPanelExpanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 265.dp)
                    .background(theme.cardContainerColor())
                    .border(BorderStroke(0.6.dp, theme.border))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        state.activeTool.label,
                        color = theme.accent,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(
                        onClick = { viewModel.setToolPanelExpanded(false) },
                        modifier = Modifier.size(36.dp)
                    ) {
                        SolarIcon(SolarBoldIcons.ChevronDown, contentDescription = "Collapse panel", tint = theme.textSecondary, size = 18.dp)
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                        .padding(bottom = 10.dp)
                ) {
                    when (state.activeTool) {
                        FdEditorTool.BACKGROUND -> FdBackgroundPanel(state, viewModel, currentOnPickColor)
                        FdEditorTool.CANVAS -> FdCanvasPanel(state, viewModel)
                        FdEditorTool.OVERLAY -> FdOverlayPanel(state, viewModel)
                        FdEditorTool.CORNER -> FdCornerRadiusPanel(state, viewModel)
                        FdEditorTool.BORDER -> FdBorderPanel(state, viewModel, currentOnPickColor)
                        FdEditorTool.MASK -> FdMaskShapePanel(state, viewModel)
                        FdEditorTool.TEXT -> FdTextPanel(state, viewModel, currentOnPickColor)
                        FdEditorTool.BRUSH -> FdBrushPanel(state, viewModel, currentOnPickColor)
                        FdEditorTool.ELEMENTS -> FdElementsPanel(state, viewModel, currentOnPickColor)
                        FdEditorTool.CROP -> FdCropTransformPanel(state, viewModel)
                        FdEditorTool.ADJUST -> FdAdjustmentsPanel(state, viewModel)
                        FdEditorTool.EFFECTS -> FdEffectsPanel(state, viewModel, currentOnPickColor)
                        FdEditorTool.LAYERS -> FdLayersPanel(state, viewModel)
                    }
                }
            }
        }

        // Bottom Scrollable Tool Rail
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(theme.surface)
                .border(0.5.dp, theme.border)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            FdEditorTool.entries.forEach { tool ->
                val selected = state.activeTool == tool && state.toolPanelExpanded
                Column(
                    modifier = Modifier
                        .widthIn(min = 60.dp)
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) theme.accent.copy(alpha = 0.14f) else Color.Transparent)
                        .clickable { viewModel.selectEditorTool(tool) }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .testTag("fd_tool_${tool.name.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = toolIcon(tool),
                        contentDescription = tool.label,
                        tint = if (selected) theme.accent else theme.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        tool.label,
                        color = if (selected) theme.accent else theme.textSecondary,
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }

    // Color picker modal
    colorRequest?.let { req ->
        FdColorPickerDialog(
            title = req.title,
            initialColorHex = req.initialHex,
            recentColors = state.prefs.recentColors,
            savedColors = state.prefs.savedColors,
            onToggleSaveColor = { viewModel.toggleSaveColor(it) },
            onStartEyedropper = { viewModel.toggleEyedropperMode(true) },
            onDismiss = { colorRequest = null },
            onColorSelected = { hex ->
                req.onApply(hex)
                colorRequest = null
            }
        )
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename Design") },
            text = { OutlinedTextField(value = dialogText, onValueChange = { dialogText = it }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = { viewModel.renameActiveProject(dialogText); showRenameDialog = false }) { Text("Save", color = theme.accent) }
            },
            dismissButton = { TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") } }
        )
    }

    if (showSaveAsDialog) {
        AlertDialog(
            onDismissRequest = { showSaveAsDialog = false },
            title = { Text("Save Project Copy") },
            text = { OutlinedTextField(value = dialogText, onValueChange = { dialogText = it }, singleLine = true, label = { Text("New project name") }) },
            confirmButton = {
                TextButton(onClick = { viewModel.saveCurrentProject(asNewName = dialogText); showSaveAsDialog = false }) { Text("Save", color = theme.accent) }
            },
            dismissButton = { TextButton(onClick = { showSaveAsDialog = false }) { Text("Cancel") } }
        )
    }

    if (showSaveTemplateDialog) {
        AlertDialog(
            onDismissRequest = { showSaveTemplateDialog = false },
            title = { Text("Save as Custom Template") },
            text = { OutlinedTextField(value = dialogText, onValueChange = { dialogText = it }, singleLine = true, label = { Text("Template name") }) },
            confirmButton = {
                TextButton(onClick = { viewModel.saveCurrentAsTemplate(dialogText); showSaveTemplateDialog = false }) { Text("Save", color = theme.accent) }
            },
            dismissButton = { TextButton(onClick = { showSaveTemplateDialog = false }) { Text("Cancel") } }
        )
    }
}

private fun toolIcon(tool: FdEditorTool): ImageVector = when (tool) {
    FdEditorTool.BACKGROUND -> Icons.Rounded.Wallpaper
    FdEditorTool.CANVAS -> Icons.Rounded.AspectRatio
    FdEditorTool.OVERLAY -> Icons.Rounded.AddPhotoAlternate
    FdEditorTool.CORNER -> Icons.Rounded.RoundedCorner
    FdEditorTool.BORDER -> Icons.Rounded.BorderOuter
    FdEditorTool.MASK -> Icons.Rounded.AutoAwesomeMosaic
    FdEditorTool.TEXT -> Icons.Rounded.TextFields
    FdEditorTool.BRUSH -> Icons.Rounded.Brush
    FdEditorTool.ELEMENTS -> Icons.Rounded.Category
    FdEditorTool.CROP -> Icons.Rounded.Crop
    FdEditorTool.ADJUST -> Icons.Rounded.Tune
    FdEditorTool.EFFECTS -> Icons.Rounded.AutoFixHigh
    FdEditorTool.LAYERS -> Icons.Rounded.Layers
}
