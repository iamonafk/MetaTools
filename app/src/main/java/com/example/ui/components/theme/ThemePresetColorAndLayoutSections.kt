package com.example.ui.components.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.theme.ThemePresetCatalog
import com.example.model.*
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.ThemeViewModel
import kotlin.math.roundToInt

/**
 * Category 1 (25 Theme Presets), Category 3 (25 Color Tokens),
 * Categories 5-9 (Toolbar, Bottom Nav, Cards, Buttons, Icons).
 */
@Composable
fun ThemePresetsSectionContent(
    cfg: MetaThemeConfig,
    viewModel: ThemeViewModel
) {
    val theme = LocalMetaTheme.current
    var preserveMedia by remember { mutableStateOf(true) }

    ThemeToggleRow(
        title = "Keep Photo & Font When Switching",
        subtitle = "Apply preset palette while preserving custom photo/font",
        checked = preserveMedia,
        onCheckedChange = { preserveMedia = it }
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ThemePresetId.entries.chunked(2).forEach { pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { preset ->
                    val palette = remember(preset) { ThemePresetCatalog.paletteFor(preset) }
                    val selected = cfg.presetId == preset
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(palette.cardColor))
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) Color(palette.accentColor) else Color(palette.borderColor),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { viewModel.selectPreset(preset, preserveMedia) }
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf(
                                    palette.backgroundColor,
                                    palette.cardColor,
                                    palette.primaryTextColor,
                                    palette.accentColor
                                ).forEach { argb ->
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(Color(argb))
                                            .border(0.7.dp, Color.Gray.copy(alpha = 0.5f), CircleShape)
                                    )
                                }
                            }
                            if (selected) {
                                Text("ACTIVE", color = Color(palette.accentColor), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Text(
                            text = preset.displayName,
                            color = Color(palette.primaryTextColor),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = preset.subtitle,
                            color = Color(palette.secondaryTextColor),
                            fontSize = 10.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun ThemeColorsSectionContent(
    cfg: MetaThemeConfig,
    viewModel: ThemeViewModel,
    onPickColorToken: (String, Long, (Long) -> Unit) -> Unit
) {
    val c = cfg.colors
    fun updateC(block: (ThemeColorConfig) -> ThemeColorConfig) {
        viewModel.updateDraft {
            it.copy(presetId = ThemePresetId.CUSTOM_PRESET, colors = block(it.colors))
        }
    }

    val tokens = listOf(
        Triple("Primary Color", c.primaryColor) { col: Long -> updateC { it.copy(primaryColor = col) } },
        Triple("Secondary Color", c.secondaryColor) { col: Long -> updateC { it.copy(secondaryColor = col) } },
        Triple("Accent Color", c.accentColor) { col: Long -> updateC { it.copy(accentColor = col) } },
        Triple("Background Color", c.backgroundColor) { col: Long -> updateC { it.copy(backgroundColor = col) } },
        Triple("Surface Color", c.surfaceColor) { col: Long -> updateC { it.copy(surfaceColor = col) } },
        Triple("Card Color", c.cardColor) { col: Long -> updateC { it.copy(cardColor = col) } },
        Triple("Dialog Color", c.dialogColor) { col: Long -> updateC { it.copy(dialogColor = col) } },
        Triple("Navigation Bar Color", c.navigationColor) { col: Long -> updateC { it.copy(navigationColor = col) } },
        Triple("Toolbar Color", c.toolbarColor) { col: Long -> updateC { it.copy(toolbarColor = col) } },
        Triple("Selected Item Color", c.selectedItemColor) { col: Long -> updateC { it.copy(selectedItemColor = col) } },
        Triple("Unselected Item Color", c.unselectedItemColor) { col: Long -> updateC { it.copy(unselectedItemColor = col) } },
        Triple("Primary Text Color", c.primaryTextColor) { col: Long -> updateC { it.copy(primaryTextColor = col) } },
        Triple("Secondary Text Color", c.secondaryTextColor) { col: Long -> updateC { it.copy(secondaryTextColor = col) } },
        Triple("Disabled Text Color", c.disabledTextColor) { col: Long -> updateC { it.copy(disabledTextColor = col) } },
        Triple("Border Color", c.borderColor) { col: Long -> updateC { it.copy(borderColor = col) } },
        Triple("Divider Color", c.dividerColor) { col: Long -> updateC { it.copy(dividerColor = col) } },
        Triple("Icon Color", c.iconColor) { col: Long -> updateC { it.copy(iconColor = col) } },
        Triple("Button Color", c.buttonColor) { col: Long -> updateC { it.copy(buttonColor = col) } },
        Triple("Switch Color", c.switchColor) { col: Long -> updateC { it.copy(switchColor = col) } },
        Triple("Checkbox Color", c.checkboxColor) { col: Long -> updateC { it.copy(checkboxColor = col) } },
        Triple("Slider Color", c.sliderColor) { col: Long -> updateC { it.copy(sliderColor = col) } },
        Triple("Progress Color", c.progressColor) { col: Long -> updateC { it.copy(progressColor = col) } },
        Triple("Search Highlight Color", c.searchHighlightColor) { col: Long -> updateC { it.copy(searchHighlightColor = col) } },
        Triple("Error Color", c.errorColor) { col: Long -> updateC { it.copy(errorColor = col) } },
        Triple("Success Color", c.successColor) { col: Long -> updateC { it.copy(successColor = col) } }
    )

    tokens.forEach { (label, value, setter) ->
        ThemeColorSwatchRow(label = label, colorArgb = value) {
            onPickColorToken(label, value, setter)
        }
    }
}

@Composable
fun ThemeAppBarSectionContent(
    cfg: MetaThemeConfig,
    viewModel: ThemeViewModel,
    onPickColorToken: (String, Long, (Long) -> Unit) -> Unit
) {
    val a = cfg.appBar
    fun upd(block: (AppBarConfig) -> AppBarConfig) = viewModel.updateDraft { it.copy(appBar = block(it.appBar)) }

    ThemeSliderRow("Toolbar Height", "${a.heightDp} dp", a.heightDp.toFloat(), 44f..80f, { upd { it.copy(heightDp = it.roundToIntSafe(it2 = it.heightDp)) } }.let {
        { v: Float -> upd { it.copy(heightDp = v.roundToInt()) } }
    })
    ThemeSliderRow("Title Font Size", "${a.titleSizeSp.toInt()} sp", a.titleSizeSp, 15f..26f, { v -> upd { it.copy(titleSizeSp = v) } })
    ThemeSliderRow("Toolbar Opacity", "${(a.transparency * 100).toInt()}%", a.transparency, 0.35f..1.0f, { v -> upd { it.copy(transparency = v) } })
    ThemeSliderRow("Horizontal Padding", "${a.horizontalPaddingDp} dp", a.horizontalPaddingDp.toFloat(), 4f..24f, { v -> upd { it.copy(horizontalPaddingDp = v.roundToInt()) } })
    ThemeSliderRow("Toolbar Elevation", "${a.elevationDp.toInt()} dp", a.elevationDp, 0f..12f, { v -> upd { it.copy(elevationDp = v) } })

    ThemeChoiceChipsRow("TITLE ALIGNMENT", AppBarTitleAlign.entries.map { it to it.label }, a.titleAlign) { al ->
        upd { it.copy(titleAlign = al) }
    }
    ThemeChoiceChipsRow("ICON ARRANGEMENT", AppBarIconOrder.entries.map { it to it.label }, a.iconOrder) { ord ->
        upd { it.copy(iconOrder = ord) }
    }
    ThemeChoiceChipsRow("SCROLL BEHAVIOR", AppBarScrollBehavior.entries.map { it to it.label }, a.scrollBehavior) { sb ->
        upd { it.copy(scrollBehavior = sb) }
    }

    ThemeColorSwatchRow("Toolbar BG Override", a.backgroundColorOverride ?: cfg.colors.toolbarColor) {
        onPickColorToken("Toolbar Background", a.backgroundColorOverride ?: cfg.colors.toolbarColor) { col ->
            upd { it.copy(backgroundColorOverride = col) }
        }
    }
    ThemeColorSwatchRow("Toolbar Text Override", a.textColorOverride ?: cfg.colors.primaryTextColor) {
        onPickColorToken("Toolbar Text Color", a.textColorOverride ?: cfg.colors.primaryTextColor) { col ->
            upd { it.copy(textColorOverride = col) }
        }
    }
    ThemeColorSwatchRow("Toolbar Icon Override", a.iconColorOverride ?: cfg.colors.iconColor) {
        onPickColorToken("Toolbar Icon Color", a.iconColorOverride ?: cfg.colors.iconColor) { col ->
            upd { it.copy(iconColorOverride = col) }
        }
    }

    ThemeToggleRow("Show MetaTools Logo in Title", null, a.showLogoInTitle) { en -> upd { it.copy(showLogoInTitle = en) } }
    ThemeToggleRow("Show Search Button", null, a.showSearchIcon) { en -> upd { it.copy(showSearchIcon = en) } }
    ThemeToggleRow("Show Settings Button", null, a.showSettingsIcon) { en -> upd { it.copy(showSettingsIcon = en) } }
    ThemeToggleRow("Show Bottom Border / Divider", null, a.showBorder) { en -> upd { it.copy(showBorder = en, showDivider = en) } }
    ThemeToggleRow("Compact Toolbar Mode", null, a.compactMode) { en -> upd { it.copy(compactMode = en, largeHeaderMode = if (en) false else it.largeHeaderMode) } }
    ThemeToggleRow("Large Header Mode", null, a.largeHeaderMode) { en -> upd { it.copy(largeHeaderMode = en, compactMode = if (en) false else it.compactMode) } }
    ThemeToggleRow("Sticky Toolbar", null, a.stickyToolbar) { en -> upd { it.copy(stickyToolbar = en) } }
}

private fun <T> T.it2Or(v: Boolean): Boolean = v
private fun AppBarConfig.roundToIntSafe(it2: Int): Int = it2

@Composable
fun ThemeBottomNavSectionContent(
    cfg: MetaThemeConfig,
    viewModel: ThemeViewModel,
    onPickColorToken: (String, Long, (Long) -> Unit) -> Unit
) {
    val n = cfg.bottomNav
    fun upd(block: (BottomNavConfig) -> BottomNavConfig) = viewModel.updateDraft { it.copy(bottomNav = block(it.bottomNav)) }

    ThemeSliderRow("Nav Bar Height", "${n.heightDp} dp", n.heightDp.toFloat(), 44f..80f, { v -> upd { it.copy(heightDp = v.roundToInt()) } })
    ThemeSliderRow("Nav Icon Size", "${n.iconSizeDp} dp", n.iconSizeDp.toFloat(), 16f..34f, { v -> upd { it.copy(iconSizeDp = v.roundToInt()) } })
    ThemeSliderRow("Nav Label Size", "${n.labelSizeSp.toInt()} sp", n.labelSizeSp, 9f..15f, { v -> upd { it.copy(labelSizeSp = v) } })
    ThemeSliderRow("Nav Opacity", "${(n.transparency * 100).toInt()}%", n.transparency, 0.4f..1.0f, { v -> upd { it.copy(transparency = v) } })
    ThemeSliderRow("Icon-Label Spacing", "${n.iconLabelSpacingDp} dp", n.iconLabelSpacingDp.toFloat(), 0f..8f, { v -> upd { it.copy(iconLabelSpacingDp = v.roundToInt()) } })

    ThemeChoiceChipsRow("INDICATOR SHAPE", NavIndicatorShape.entries.map { it to it.label }, n.indicatorShape) { sh ->
        upd { it.copy(indicatorShape = sh, showActiveIndicator = true) }
    }

    ThemeColorSwatchRow("Nav Background", n.backgroundColorOverride ?: cfg.colors.navigationColor) {
        onPickColorToken("Nav Background", n.backgroundColorOverride ?: cfg.colors.navigationColor) { col -> upd { it.copy(backgroundColorOverride = col) } }
    }
    ThemeColorSwatchRow("Active Icon Color", n.activeIconColorOverride ?: cfg.colors.selectedItemColor) {
        onPickColorToken("Active Icon", n.activeIconColorOverride ?: cfg.colors.selectedItemColor) { col -> upd { it.copy(activeIconColorOverride = col) } }
    }
    ThemeColorSwatchRow("Inactive Icon Color", n.inactiveIconColorOverride ?: cfg.colors.unselectedItemColor) {
        onPickColorToken("Inactive Icon", n.inactiveIconColorOverride ?: cfg.colors.unselectedItemColor) { col -> upd { it.copy(inactiveIconColorOverride = col) } }
    }
    ThemeColorSwatchRow("Active Label Color", n.activeLabelColorOverride ?: cfg.colors.selectedItemColor) {
        onPickColorToken("Active Label", n.activeLabelColorOverride ?: cfg.colors.selectedItemColor) { col -> upd { it.copy(activeLabelColorOverride = col) } }
    }

    ThemeToggleRow("Show Active Tab Indicator", null, n.showActiveIndicator) { en -> upd { it.copy(showActiveIndicator = en) } }
    ThemeToggleRow("Show Nav Labels", "Order preserved: Home, Flags, Tools, Profile", n.showLabels) { en -> upd { it.copy(showLabels = en) } }
    ThemeToggleRow("Show Nav Icons", null, n.showIcons) { en -> upd { it.copy(showIcons = en) } }
    ThemeToggleRow("Show Top Nav Border", null, n.showTopBorder) { en -> upd { it.copy(showTopBorder = en) } }
    ThemeToggleRow("Bold Selected Label", null, n.boldSelectedLabel) { en -> upd { it.copy(boldSelectedLabel = en) } }
    ThemeToggleRow("Compact Nav Mode", null, n.compactNavMode) { en -> upd { it.copy(compactNavMode = en, largeNavMode = if (en) false else it.largeNavMode) } }
    ThemeToggleRow("Large Nav Mode", null, n.largeNavMode) { en -> upd { it.copy(largeNavMode = en, compactNavMode = if (en) false else it.compactNavMode) } }
}

@Composable
fun ThemeCardsAndButtonsAndIconsContent(
    categoryMode: String, // CARDS | BUTTONS | ICONS
    cfg: MetaThemeConfig,
    viewModel: ThemeViewModel,
    onPickColorToken: (String, Long, (Long) -> Unit) -> Unit
) {
    when (categoryMode) {
        "CARDS" -> {
            val c = cfg.cards
            fun upd(block: (CardStyleConfig) -> CardStyleConfig) = viewModel.updateDraft { it.copy(cards = block(it.cards)) }
            ThemeChoiceChipsRow("CARD CONTAINER STYLE", CardContainerStyle.entries.map { it to it.label }, c.containerStyle) { st ->
                upd { it.copy(containerStyle = st) }
            }
            ThemeSliderRow("Corner Radius", "${c.cornerRadiusDp} dp", c.cornerRadiusDp.toFloat(), 0f..26f, { v -> upd { it.copy(cornerRadiusDp = v.roundToInt()) } })
            ThemeSliderRow("Inner Padding", "${c.innerPaddingDp} dp", c.innerPaddingDp.toFloat(), 8f..26f, { v -> upd { it.copy(innerPaddingDp = v.roundToInt()) } })
            ThemeSliderRow("Card Border Width", String.format("%.1f dp", c.borderWidthDp), c.borderWidthDp, 0.5f..3.0f, { v -> upd { it.copy(borderWidthDp = v) } })
            ThemeSliderRow("Card Transparency", "${(c.transparency * 100).toInt()}%", c.transparency, 0.35f..1.0f, { v -> upd { it.copy(transparency = v) } })
            ThemeSliderRow("Card Elevation", "${c.elevationDp.toInt()} dp", c.elevationDp, 0f..16f, { v -> upd { it.copy(elevationDp = v) } })
            ThemeColorSwatchRow("Card Background", c.backgroundColorOverride ?: cfg.colors.cardColor) {
                onPickColorToken("Card Background", c.backgroundColorOverride ?: cfg.colors.cardColor) { col -> upd { it.copy(backgroundColorOverride = col) } }
            }
            ThemeColorSwatchRow("Card Border", c.borderColorOverride ?: cfg.colors.borderColor) {
                onPickColorToken("Card Border", c.borderColorOverride ?: cfg.colors.borderColor) { col -> upd { it.copy(borderColorOverride = col) } }
            }
            ThemeToggleRow("Show Card Borders", null, c.showBorder) { en -> upd { it.copy(showBorder = en) } }
            ThemeToggleRow("Compact Card Density", null, c.compactDensity) { en -> upd { it.copy(compactDensity = en, expandedDensity = if (en) false else it.expandedDensity) } }
            ThemeToggleRow("Apply to Category & Flag Cards", null, c.applyToFlagCards && c.applyToCategoryCards) { en ->
                upd { it.copy(applyToFlagCards = en, applyToCategoryCards = en) }
            }
        }

        "BUTTONS" -> {
            val b = cfg.buttons
            fun upd(block: (ButtonStyleConfig) -> ButtonStyleConfig) = viewModel.updateDraft { it.copy(buttons = block(it.buttons)) }
            ThemeChoiceChipsRow("BUTTON VARIANT", ButtonVisualVariant.entries.map { it to it.label }, b.defaultVariant) { v -> upd { it.copy(defaultVariant = v) } }
            ThemeChoiceChipsRow("BUTTON WIDTH MODE", ButtonWidthMode.entries.map { it to it.label }, b.widthMode) { m -> upd { it.copy(widthMode = m) } }
            ThemeSliderRow("Button Height", "${b.heightDp} dp", b.heightDp.toFloat(), 36f..60f, { v -> upd { it.copy(heightDp = v.roundToInt()) } })
            ThemeSliderRow("Corner Radius", "${b.cornerRadiusDp} dp", b.cornerRadiusDp.toFloat(), 0f..28f, { v -> upd { it.copy(cornerRadiusDp = v.roundToInt()) } })
            ThemeSliderRow("Text Size", "${b.textSizeSp.toInt()} sp", b.textSizeSp, 11f..18f, { v -> upd { it.copy(textSizeSp = v) } })
            ThemeColorSwatchRow("Button Background", b.backgroundColorOverride ?: cfg.colors.buttonColor) {
                onPickColorToken("Button Background", b.backgroundColorOverride ?: cfg.colors.buttonColor) { col -> upd { it.copy(backgroundColorOverride = col) } }
            }
            ThemeColorSwatchRow("Button Text Color", b.textColorOverride ?: cfg.colors.backgroundColor) {
                onPickColorToken("Button Text", b.textColorOverride ?: cfg.colors.backgroundColor) { col -> upd { it.copy(textColorOverride = col) } }
            }
            ThemeToggleRow("Show Button Border", null, b.showBorder) { en -> upd { it.copy(showBorder = en) } }
            ThemeToggleRow("Uppercase Button Labels", null, b.uppercaseLabels) { en -> upd { it.copy(uppercaseLabels = en) } }
            ThemeToggleRow("Press Scale Animation", null, b.animatePress) { en -> upd { it.copy(animatePress = en) } }
        }

        "ICONS" -> {
            val i = cfg.icons
            fun upd(block: (IconStyleConfig) -> IconStyleConfig) = viewModel.updateDraft { it.copy(icons = block(it.icons)) }
            ThemeChoiceChipsRow("ICON VISUAL STYLE", IconVisualStyle.entries.map { it to it.label }, i.visualStyle) { s -> upd { it.copy(visualStyle = s) } }
            ThemeChoiceChipsRow("ICON BADGE SHAPE", IconContainerShape.entries.map { it to it.label }, i.iconBgShape) { s -> upd { it.copy(iconBgShape = s) } }
            ThemeSliderRow("Global Icon Size", "${i.globalSizeDp} dp", i.globalSizeDp.toFloat(), 16f..32f, { v -> upd { it.copy(globalSizeDp = v.roundToInt()) } })
            ThemeSliderRow("Toolbar Icon Size", "${i.toolbarIconSizeDp} dp", i.toolbarIconSizeDp.toFloat(), 16f..32f, { v -> upd { it.copy(toolbarIconSizeDp = v.roundToInt()) } })
            ThemeSliderRow("Flag Action Icon Size", "${i.flagActionIconSizeDp} dp", i.flagActionIconSizeDp.toFloat(), 14f..26f, { v -> upd { it.copy(flagActionIconSizeDp = v.roundToInt()) } })
            ThemeSliderRow("Icon Opacity", "${(i.iconAlpha * 100).toInt()}%", i.iconAlpha, 0.35f..1.0f, { v -> upd { it.copy(iconAlpha = v) } })
            ThemeColorSwatchRow("Primary Icon Tint", i.primaryColorOverride ?: cfg.colors.iconColor) {
                onPickColorToken("Primary Icon Color", i.primaryColorOverride ?: cfg.colors.iconColor) { col -> upd { it.copy(primaryColorOverride = col) } }
            }
            ThemeToggleRow("Show Icon Container Badge", null, i.showIconBackground) { en -> upd { it.copy(showIconBackground = en) } }
            ThemeToggleRow("Preserve Custom MetaTools XML Icons", "Home, Flags, Tools, Profile & Settings vectors stay crisp", i.preserveCustomXmlIcons) { en ->
                upd { it.copy(preserveCustomXmlIcons = en) }
            }
        }
    }
}
