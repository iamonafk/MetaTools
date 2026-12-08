package com.example.ui.components.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.theme.ThemeFontManager
import com.example.data.theme.ThemePresetCatalog
import com.example.model.*
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.ThemeViewModel

@Composable
fun ThemeBackgroundAndPhotoContent(
    cfg: MetaThemeConfig,
    viewModel: ThemeViewModel,
    onPickPhotoPicker: (AppScreenTarget) -> Unit,
    onPickPhotoSaf: (AppScreenTarget) -> Unit,
    onPickColorToken: (String, Long, (Long) -> Unit) -> Unit
) {
    val theme = LocalMetaTheme.current
    var photoTarget by remember { mutableStateOf(AppScreenTarget.GLOBAL) }
    val activePhoto = if (photoTarget == AppScreenTarget.GLOBAL) cfg.background.globalPhoto
    else cfg.background.screenPhotos[photoTarget] ?: PhotoTransformConfig()

    fun updatePhoto(transform: (PhotoTransformConfig) -> PhotoTransformConfig) {
        viewModel.updateDraft { c ->
            if (photoTarget == AppScreenTarget.GLOBAL) {
                c.copy(background = c.background.copy(globalPhoto = transform(c.background.globalPhoto)))
            } else {
                val cur = c.background.screenPhotos[photoTarget] ?: PhotoTransformConfig()
                c.copy(background = c.background.copy(screenPhotos = c.background.screenPhotos + (photoTarget to transform(cur))))
            }
        }
    }

    ThemeChoiceChipsRow(
        title = "BACKGROUND TARGET SCOPE",
        options = AppScreenTarget.entries.map { it to it.label },
        selected = photoTarget,
        onSelect = { photoTarget = it }
    )

    // Photo Picker & SAF buttons (zero storage permissions!)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = { onPickPhotoPicker(photoTarget) },
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(theme.buttonRadius),
            colors = ButtonDefaults.buttonColors(containerColor = theme.buttonBg, contentColor = theme.buttonContent)
        ) {
            Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (activePhoto.internalFilePath == null) "Photo Picker" else "Replace Photo", maxLines = 1, fontSize = 12.5.sp)
        }
        OutlinedButton(
            onClick = { onPickPhotoSaf(photoTarget) },
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(theme.buttonRadius),
            border = androidx.compose.foundation.BorderStroke(1.dp, theme.border)
        ) {
            Icon(Icons.Default.FolderOpen, contentDescription = null, tint = theme.textPrimary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Gallery / Files", color = theme.textPrimary, maxLines = 1, fontSize = 12.5.sp)
        }
    }

    if (!activePhoto.internalFilePath.isNullOrBlank()) {
        // Interactive Live Photo Pan & Transform Studio
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(theme.background)
                .border(1.dp, theme.border, RoundedCornerShape(12.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${activePhoto.sourceDisplayName ?: "Custom Photo"} (${activePhoto.widthPx}x${activePhoto.heightPx})",
                    color = theme.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        updatePhoto { it.copy(rotationDegrees = (it.rotationDegrees + 90) % 360) }
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(Icons.Default.RotateRight, contentDescription = "Rotate 90 degrees", tint = theme.accent)
                }
                IconButton(
                    onClick = { viewModel.removePhoto(photoTarget) },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = "Remove photo", tint = theme.errorColor)
                }
            }

            // Drag-to-pan preview pad
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, theme.borderHighlight, RoundedCornerShape(10.dp))
                    .pointerInput(photoTarget) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val dx = dragAmount.x / size.width.toFloat().coerceAtLeast(1f)
                            val dy = dragAmount.y / size.height.toFloat().coerceAtLeast(1f)
                            updatePhoto {
                                it.copy(
                                    offsetX = (it.offsetX + dx).coerceIn(-1f, 1f),
                                    offsetY = (it.offsetY + dy).coerceIn(-1f, 1f)
                                )
                            }
                        }
                    },
                contentAlignment = Alignment.BottomCenter
            ) {
                PhotoPreviewViewport(
                    photo = activePhoto,
                    baseColor = theme.background,
                    isLightSurface = theme.isLightSurface,
                    maxDimPx = cfg.performance.limitPreviewThumbPx,
                    blurRadius = if (activePhoto.blurEnabled) activePhoto.blurIntensity else 0f,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .padding(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "Drag to pan • Rot ${activePhoto.rotationDegrees}° • Zoom ${String.format("%.1fx", activePhoto.zoom)}",
                        color = Color.White,
                        fontSize = 10.5.sp
                    )
                }
            }

            ThemeChoiceChipsRow(
                title = "IMAGE SCALING MODE",
                options = PhotoScaleType.entries.map { it to it.label },
                selected = activePhoto.scaleType,
                onSelect = { sc -> updatePhoto { it.copy(scaleType = sc) } }
            )

            ThemeSliderRow("Zoom Level", String.format("%.2fx", activePhoto.zoom), activePhoto.zoom, 0.5f..3.0f, { v -> updatePhoto { it.copy(zoom = v) } })
            ThemeSliderRow("Opacity", "${(activePhoto.opacity * 100).toInt()}%", activePhoto.opacity, 0.1f..1.0f, { v -> updatePhoto { it.copy(opacity = v) } })
            ThemeSliderRow("Brightness", String.format("%+.2f", activePhoto.brightness), activePhoto.brightness, -0.5f..0.5f, { v -> updatePhoto { it.copy(brightness = v) } })
            ThemeSliderRow("Contrast", String.format("%.2fx", activePhoto.contrast), activePhoto.contrast, 0.5f..2.0f, { v -> updatePhoto { it.copy(contrast = v) } })

            // Crop Controls (Left/Right/Top/Bottom insets)
            ThemeSliderRow("Horizontal Crop Trim", "${((1f - (activePhoto.cropRight - activePhoto.cropLeft)) * 100).toInt()}%", 1f - (activePhoto.cropRight - activePhoto.cropLeft), 0f..0.75f, { trim ->
                val half = trim / 2f
                updatePhoto { it.copy(cropLeft = half, cropRight = 1f - half) }
            })
            ThemeSliderRow("Vertical Crop Trim", "${((1f - (activePhoto.cropBottom - activePhoto.cropTop)) * 100).toInt()}%", 1f - (activePhoto.cropBottom - activePhoto.cropTop), 0f..0.75f, { trim ->
                val half = trim / 2f
                updatePhoto { it.copy(cropTop = half, cropBottom = 1f - half) }
            })

            ThemeToggleRow(
                title = "Background Blur",
                subtitle = if (cfg.animations.performanceMode) "Automatically bypassed in Performance Mode" else "Smooth downsampled Gaussian blur",
                checked = activePhoto.blurEnabled,
                onCheckedChange = { en -> updatePhoto { it.copy(blurEnabled = en) } }
            )
            if (activePhoto.blurEnabled) {
                ThemeSliderRow("Blur Intensity", "${activePhoto.blurIntensity.toInt()} px", activePhoto.blurIntensity, 1f..cfg.performance.maxBlurRadiusCap, { v -> updatePhoto { it.copy(blurIntensity = v) } })
            }

            ThemeToggleRow(
                title = "Readability Scrim Overlay",
                subtitle = "Improves text legibility over busy photos",
                checked = activePhoto.darkOverlayEnabled,
                onCheckedChange = { en -> updatePhoto { it.copy(darkOverlayEnabled = en) } }
            )
            if (activePhoto.darkOverlayEnabled) {
                ThemeSliderRow("Overlay Opacity", "${(activePhoto.darkOverlayOpacity * 100).toInt()}%", activePhoto.darkOverlayOpacity, 0f..0.95f, { v -> updatePhoto { it.copy(darkOverlayOpacity = v) } })
            }

            OutlinedButton(
                onClick = {
                    updatePhoto {
                        it.copy(
                            scaleType = PhotoScaleType.CENTER_CROP,
                            opacity = 0.85f, brightness = 0f, contrast = 1f,
                            zoom = 1f, offsetX = 0f, offsetY = 0f, rotationDegrees = 0,
                            cropLeft = 0f, cropTop = 0f, cropRight = 1f, cropBottom = 1f
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(theme.buttonRadius)
            ) {
                Text("Reset Photo Transform", color = theme.textPrimary)
            }
        }
    }

    HorizontalDivider(color = theme.divider)

    // Gradient Background Builder + Per-screen solid color override
    if (photoTarget != AppScreenTarget.GLOBAL) {
        val screenColor = cfg.background.perScreenColors[photoTarget] ?: cfg.colors.backgroundColor
        ThemeColorSwatchRow(
            label = "${photoTarget.label} Solid Color Override",
            colorArgb = screenColor,
            onPickClick = {
                onPickColorToken("${photoTarget.label} Background", screenColor) { col ->
                    viewModel.updateDraft { c ->
                        c.copy(background = c.background.copy(perScreenColors = c.background.perScreenColors + (photoTarget to col)))
                    }
                }
            }
        )
    }

    ThemeChoiceChipsRow(
        title = "GRADIENT BACKGROUND TYPE",
        options = GradientType.entries.map { it to it.label },
        selected = cfg.background.gradientType,
        onSelect = { gt -> viewModel.updateDraft { it.copy(background = it.background.copy(gradientType = gt)) } }
    )

    if (cfg.background.gradientType != GradientType.NONE) {
        ThemeChoiceChipsRow(
            title = "GRADIENT DIRECTION",
            options = GradientDirection.entries.map { it to it.label },
            selected = cfg.background.gradientDirection,
            onSelect = { dir -> viewModel.updateDraft { it.copy(background = it.background.copy(gradientDirection = dir)) } }
        )
        ThemeColorSwatchRow("Gradient Stop 1", cfg.background.gradientColor1) {
            onPickColorToken("Gradient Stop 1", cfg.background.gradientColor1) { col ->
                viewModel.updateDraft { it.copy(background = it.background.copy(gradientColor1 = col)) }
            }
        }
        ThemeColorSwatchRow("Gradient Stop 2", cfg.background.gradientColor2) {
            onPickColorToken("Gradient Stop 2", cfg.background.gradientColor2) { col ->
                viewModel.updateDraft { it.copy(background = it.background.copy(gradientColor2 = col)) }
            }
        }
        if (cfg.background.gradientType == GradientType.THREE_COLOR) {
            ThemeColorSwatchRow("Gradient Stop 3", cfg.background.gradientColor3) {
                onPickColorToken("Gradient Stop 3", cfg.background.gradientColor3) { col ->
                    viewModel.updateDraft { it.copy(background = it.background.copy(gradientColor3 = col)) }
                }
            }
        }
        ThemeSliderRow("Gradient Intensity", "${(cfg.background.gradientIntensity * 100).toInt()}%", cfg.background.gradientIntensity, 0.1f..1.0f, { v ->
            viewModel.updateDraft { it.copy(background = it.background.copy(gradientIntensity = v)) }
        })
    }

    ThemeChoiceChipsRow(
        title = "BACKGROUND PRESETS",
        options = ThemePresetCatalog.gradientPresets.map { it to it.name },
        selected = ThemePresetCatalog.gradientPresets.firstOrNull { it.name == cfg.background.presetTag }
            ?: ThemePresetCatalog.gradientPresets.first(),
        onSelect = { gp ->
            viewModel.updateDraft {
                it.copy(
                    background = it.background.copy(
                        gradientType = gp.type,
                        gradientDirection = gp.direction,
                        gradientColor1 = gp.color1,
                        gradientColor2 = gp.color2,
                        gradientColor3 = gp.color3,
                        gradientIntensity = gp.intensity,
                        presetTag = gp.name
                    )
                )
            }
        }
    )
}

@Composable
fun ThemeCustomFontContent(
    cfg: MetaThemeConfig,
    deviceFonts: List<RegisteredFontEntry>,
    viewModel: ThemeViewModel,
    onImportFontClick: (FontSlot) -> Unit
) {
    val theme = LocalMetaTheme.current
    var selectedSlot by remember { mutableStateOf(FontSlot.GLOBAL) }
    var fontFilter by remember { mutableStateOf("ALL") } // ALL, IMPORTED, FAVORITES, RECENT

    val f = cfg.fonts
    val allEntries = remember(f.importedFonts, deviceFonts) { f.importedFonts + deviceFonts }
    val filteredEntries = remember(allEntries, fontFilter, f.favoriteFontIds, f.recentFontIds) {
        when (fontFilter) {
            "IMPORTED" -> f.importedFonts
            "FAVORITES" -> allEntries.filter { it.id in f.favoriteFontIds }
            "RECENT" -> f.recentFontIds.mapNotNull { rid -> allEntries.firstOrNull { it.id == rid } }
            else -> allEntries
        }
    }

    val currentSlotFontId = if (selectedSlot == FontSlot.GLOBAL) f.activeGlobalFontId
    else f.slotConfigs[selectedSlot]?.fontId ?: f.activeGlobalFontId

    val previewFamily = remember(currentSlotFontId, f.importedFonts, deviceFonts) {
        ThemeFontManager.resolveFontFamily(currentSlotFontId, f.importedFonts, deviceFonts)
    }

    // Live Font Preview Box
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(theme.background.copy(alpha = 0.7f))
            .border(1.dp, theme.border, RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "LIVE PREVIEW (${selectedSlot.label.uppercase()})",
            color = theme.accent,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = selectedSlot.sampleText,
            color = theme.textPrimary,
            fontFamily = previewFamily,
            fontSize = (f.bodySizeSp * f.globalFontScale).sp,
            fontWeight = FontWeight(f.globalFontWeight.coerceIn(100, 900)),
            letterSpacing = f.letterSpacingSp.sp,
            lineHeight = (f.bodySizeSp * f.globalFontScale * f.lineHeightMultiplier).sp,
            textAlign = theme.textAlign,
            modifier = Modifier.fillMaxWidth()
        )
    }

    ThemeChoiceChipsRow(
        title = "TYPOGRAPHY TARGET SLOT",
        options = FontSlot.entries.map { it to it.label },
        selected = selectedSlot,
        onSelect = { selectedSlot = it }
    )

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = { onImportFontClick(selectedSlot) },
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(theme.buttonRadius),
            colors = ButtonDefaults.buttonColors(containerColor = theme.buttonBg, contentColor = theme.buttonContent)
        ) {
            Icon(Icons.Default.FontDownload, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Import .TTF / .OTF", fontSize = 12.5.sp)
        }
        OutlinedButton(
            onClick = { viewModel.resetSection(com.example.data.theme.ThemeCategoryId.FONTS) },
            shape = RoundedCornerShape(theme.buttonRadius)
        ) {
            Text("Reset Fonts", color = theme.textPrimary, fontSize = 12.5.sp)
        }
    }

    ThemeChoiceChipsRow(
        title = "FONT LIBRARY FILTER",
        options = listOf(
            "ALL" to "All (${allEntries.size})",
            "IMPORTED" to "Imported (${f.importedFonts.size})",
            "FAVORITES" to "Favorites (${f.favoriteFontIds.size})",
            "RECENT" to "Recent (${f.recentFontIds.size})"
        ),
        selected = fontFilter,
        onSelect = { fontFilter = it }
    )

    // Compact scrollable font picker list (capped height cleanly inside accordion)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 240.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(theme.background.copy(alpha = 0.5f))
            .border(1.dp, theme.border, RoundedCornerShape(10.dp))
            .verticalScroll(rememberScrollState())
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (filteredEntries.isEmpty()) {
            Text(
                text = "No fonts in this filter yet. Import a .ttf or .otf file above.",
                color = theme.textTertiary,
                fontSize = 12.sp,
                modifier = Modifier.padding(10.dp)
            )
        } else {
            filteredEntries.take(25).forEach { entry ->
                val isSelected = entry.id == currentSlotFontId
                val isFav = entry.id in f.favoriteFontIds
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) theme.accentContainer else Color.Transparent)
                        .border(
                            1.dp,
                            if (isSelected) theme.accent else theme.border.copy(alpha = 0.4f),
                            RoundedCornerShape(8.dp)
                        )
                        .clickable { viewModel.selectFont(entry.id, selectedSlot) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.displayName,
                            color = if (isSelected) theme.accent else theme.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${entry.familyCategory} • ${if (entry.isSystemFont) "System" else "Imported"}",
                            color = theme.textTertiary,
                            fontSize = 10.5.sp
                        )
                    }
                    if (isSelected) {
                        Text("ACTIVE", color = theme.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(6.dp))
                    }
                    IconButton(onClick = { viewModel.toggleFavoriteFont(entry.id) }, modifier = Modifier.size(30.dp)) {
                        Icon(
                            imageVector = if (isFav) Icons.Default.Star else Icons.Default.StarBorder,
                            contentDescription = "Favorite font",
                            tint = if (isFav) theme.accent else theme.textTertiary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    if (!entry.isSystemFont) {
                        IconButton(onClick = { viewModel.removeFont(entry) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove imported font", tint = theme.errorColor, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }

    ThemeSliderRow("Global Font Scale", String.format("%.2fx", f.globalFontScale), f.globalFontScale, 0.8f..1.45f, { v ->
        viewModel.updateDraft { it.copy(fonts = it.fonts.copy(globalFontScale = v)) }
    })
    ThemeSliderRow("Heading Size", "${f.headingSizeSp.toInt()} sp", f.headingSizeSp, 16f..28f, { v ->
        viewModel.updateDraft { it.copy(fonts = it.fonts.copy(headingSizeSp = v)) }
    })
    ThemeSliderRow("Body Size", "${f.bodySizeSp.toInt()} sp", f.bodySizeSp, 11f..20f, { v ->
        viewModel.updateDraft { it.copy(fonts = it.fonts.copy(bodySizeSp = v)) }
    })
    ThemeSliderRow("Font Weight", "${f.globalFontWeight}", f.globalFontWeight.toFloat(), 300f..800f, { v ->
        viewModel.updateDraft { it.copy(fonts = it.fonts.copy(globalFontWeight = (v / 100f).toInt() * 100)) }
    }, steps = 4)
    ThemeSliderRow("Letter Spacing", String.format("%.2f sp", f.letterSpacingSp), f.letterSpacingSp, -0.5f..2.5f, { v ->
        viewModel.updateDraft { it.copy(fonts = it.fonts.copy(letterSpacingSp = v)) }
    })
    ThemeSliderRow("Line Height Scale", String.format("%.2fx", f.lineHeightMultiplier), f.lineHeightMultiplier, 1.0f..1.85f, { v ->
        viewModel.updateDraft { it.copy(fonts = it.fonts.copy(lineHeightMultiplier = v)) }
    })

    ThemeChoiceChipsRow(
        title = "TEXT ALIGNMENT",
        options = ThemeTextAlignment.entries.map { it to it.label },
        selected = f.textAlignment,
        onSelect = { align -> viewModel.updateDraft { it.copy(fonts = it.fonts.copy(textAlignment = align)) } }
    )
    ThemeToggleRow("Monospace for Flag Codes", "Keep numeric flag codes crisp & aligned", f.fallbackMonospaceForCodes) { en ->
        viewModel.updateDraft { it.copy(fonts = it.fonts.copy(fallbackMonospaceForCodes = en)) }
    }
    ThemeToggleRow("Bold Category Headers", null, f.boldCategoryHeaders) { en ->
        viewModel.updateDraft { it.copy(fonts = it.fonts.copy(boldCategoryHeaders = en)) }
    }
}
