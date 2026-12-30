package com.example.ui.components.preset

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.theme.AppUiPresetController
import com.example.data.theme.LocalAppUiPresetSpec
import com.example.model.AppUiPreset
import com.example.model.InstagramPalettes
import com.example.model.MetaBrandPalettes
import com.example.model.NothingPalettes
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.ThemeEngineController

/**
 * Dedicated Settings -> App UI Preset screen with interactive visual previews of all 5 presets,
 * active status indicator, instant live switching, persistence, and automatic system theme sync info.
 */
@Composable
fun AppUiPresetSelectorScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activePreset by AppUiPresetController.activePreset.collectAsStateWithLifecycle()
    val theme = LocalMetaTheme.current
    val spec = LocalAppUiPresetSpec.current
    val activeThemeConfig by ThemeEngineController.activeConfig.collectAsStateWithLifecycle()

    BackHandler(onBack = onBack)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(
                horizontal = theme.screenHorizontalPadding,
                vertical = theme.screenVerticalPadding
            )
            .testTag("app_ui_preset_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header adapting to active preset
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(spec.cardCornerRadius),
            color = if (spec.isFloating) theme.cardContainerColor() else Color.Transparent,
            shadowElevation = if (spec.isFloating && !theme.config.accessibility.disableDecorativeShadows) 4.dp else 0.dp,
            border = if (spec.isFloating) BorderStroke(spec.borderWidth, theme.border) else null
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (spec.isFloating) 8.dp else 0.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("preset_selector_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Settings",
                        tint = theme.textPrimary
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "App UI Preset",
                        color = theme.textPrimary,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(19f),
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Active: ${activePreset.displayName}",
                        color = theme.accent,
                        fontFamily = theme.fontBody,
                        fontSize = theme.scaledSp(12f),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Info card explaining dynamic live switching & automatic system Light/Dark sync
        PresetSurfaceCard(accentBorder = spec.usesPurpleIndigoBrand || spec.usesInstagramGradient || spec.usesNothingDotMatrix) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Layers,
                    contentDescription = null,
                    tint = theme.accent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Instant Live Switching",
                    color = theme.textPrimary,
                    fontFamily = theme.fontHeading,
                    fontSize = theme.scaledSp(14f),
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Switching presets updates every tab, tool, dialog, and setting immediately and persists across restarts. Your mappings, flags, backups, and history are never modified.",
                color = theme.textSecondary,
                fontFamily = theme.fontBody,
                fontSize = theme.scaledSp(12f),
                lineHeight = theme.scaledSp(17f)
            )
            if (activePreset == AppUiPreset.DEFAULT) {
                Spacer(modifier = Modifier.height(12.dp))
                PresetLightDarkQuickSwitch(
                    isLight = theme.isLightSurface,
                    onSelectLight = { wantLight ->
                        if (wantLight && !theme.isLightSurface) {
                            ThemeEngineController.selectPreset(
                                com.example.model.ThemePresetId.MINIMAL_WHITE,
                                preservePhotoAndFonts = true,
                                applyImmediately = true
                            )
                        } else if (!wantLight && theme.isLightSurface) {
                            ThemeEngineController.selectPreset(
                                com.example.model.ThemePresetId.DEFAULT_BLACK_WHITE,
                                preservePhotoAndFonts = true,
                                applyImmediately = true
                            )
                        }
                    }
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Base mode: ${if (activeThemeConfig.isLightTheme) "Material Light" else "AMOLED Dark"} • Preset 1 uses your manual theme configuration.",
                    color = theme.textTertiary,
                    fontSize = theme.scaledSp(10.5f)
                )
            } else {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Synced with Android system theme: currently ${if (theme.isLightSurface) "Light Mode" else "Dark Mode"}. Changing device appearance updates this preset automatically without restarting.",
                    color = theme.accent,
                    fontSize = theme.scaledSp(11f),
                    fontWeight = FontWeight.Medium,
                    lineHeight = theme.scaledSp(15.5f)
                )
            }
        }

        PresetSectionLabel(title = "Choose Interface Preset", badge = "${AppUiPreset.entries.size} PRESETS")

        AppUiPreset.entries.forEach { preset ->
            val isSelected = preset == activePreset
            PresetOptionCard(
                preset = preset,
                isSelected = isSelected,
                isLightPreview = theme.isLightSurface,
                onSelect = { AppUiPresetController.selectPreset(preset, context) }
            )
        }

        Spacer(modifier = Modifier.height(spec.bottomContentExtraPadding + 16.dp))
    }
}

@Composable
private fun PresetOptionCard(
    preset: AppUiPreset,
    isSelected: Boolean,
    isLightPreview: Boolean,
    onSelect: () -> Unit
) {
    val theme = LocalMetaTheme.current
    val activeSpec = LocalAppUiPresetSpec.current
    val shape = RoundedCornerShape(activeSpec.cardCornerRadius)
    val borderColor = if (isSelected) theme.accent else theme.border
    val borderWidth = if (isSelected) 2.dp else activeSpec.borderWidth

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .testTag("select_preset_${preset.id}"),
        shape = shape,
        color = if (isSelected) theme.accentContainer.copy(alpha = if (theme.isLightSurface) 0.55f else 0.30f) else theme.cardContainerColor(),
        shadowElevation = if (activeSpec.isFloating && !theme.config.accessibility.disableDecorativeShadows) 5.dp else 0.dp,
        border = if (isSelected && activeSpec.usesInstagramGradient) {
            BorderStroke(2.dp, PresetThemeDecorations.instagramBrandBrush())
        } else {
            BorderStroke(borderWidth, borderColor)
        }
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = preset.displayName,
                            color = theme.textPrimary,
                            fontFamily = theme.fontHeading,
                            fontSize = theme.scaledSp(15f),
                            fontWeight = FontWeight.Bold
                        )
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .then(
                                        if (activeSpec.usesInstagramGradient) {
                                            Modifier.background(PresetThemeDecorations.instagramHorizontalBrush())
                                        } else {
                                            Modifier.background(theme.accent)
                                        }
                                    )
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "ACTIVE",
                                    color = if (activeSpec.usesInstagramGradient) Color.White else theme.onAccent,
                                    fontSize = theme.scaledSp(9.5f),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    Text(
                        text = preset.tagline,
                        color = if (isSelected) theme.accent else theme.textSecondary,
                        fontSize = theme.scaledSp(11.5f),
                        fontWeight = FontWeight.Medium
                    )
                }
                Icon(
                    imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                    contentDescription = if (isSelected) "Selected" else "Select ${preset.displayName}",
                    tint = if (isSelected) theme.accent else theme.textTertiary,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PresetMiniMockup(preset = preset, isLight = isLightPreview)

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = preset.description,
                        color = theme.textSecondary,
                        fontSize = theme.scaledSp(11.5f),
                        lineHeight = theme.scaledSp(15.5f)
                    )
                    preset.highlights.forEach { bullet ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(theme.accent)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = bullet,
                                color = theme.textPrimary,
                                fontSize = theme.scaledSp(10.5f),
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetMiniMockup(
    preset: AppUiPreset,
    isLight: Boolean
) {
    val isFloatingPreset = preset == AppUiPreset.FLOATING ||
        preset == AppUiPreset.INSTAGRAM ||
        preset == AppUiPreset.TWITTER_FLOATING
    val bg = when (preset) {
        AppUiPreset.DEFAULT -> if (isLight) Color(0xFFFFFFFF) else Color(0xFF000000)
        AppUiPreset.INSTAGRAM -> if (isLight) Color(InstagramPalettes.LIGHT_BG) else Color(InstagramPalettes.DARK_BG)
        AppUiPreset.NOTHING_UI -> if (isLight) Color(NothingPalettes.LIGHT_BG) else Color(NothingPalettes.DARK_BG)
        AppUiPreset.TWITTER_FLOATING, AppUiPreset.TWITTER_NON_FLOATING ->
            if (isLight) Color(com.example.model.TwitterPalettes.LIGHT_BG) else Color(com.example.model.TwitterPalettes.DARK_BG)
        else -> if (isLight) Color(MetaBrandPalettes.LIGHT_BG) else Color(MetaBrandPalettes.DARK_BG)
    }
    val card = when (preset) {
        AppUiPreset.DEFAULT -> if (isLight) Color(0xFFF3F4F6) else Color(0xFF141414)
        AppUiPreset.INSTAGRAM -> if (isLight) Color(InstagramPalettes.LIGHT_CARD) else Color(InstagramPalettes.DARK_CARD)
        AppUiPreset.NOTHING_UI -> if (isLight) Color(NothingPalettes.LIGHT_CARD) else Color(NothingPalettes.DARK_CARD)
        AppUiPreset.FLOATING -> if (isLight) Color.White else Color(MetaBrandPalettes.DARK_CARD_FLOATING)
        AppUiPreset.NON_FLOATING -> if (isLight) Color.White else Color(MetaBrandPalettes.DARK_CARD_FLAT)
        AppUiPreset.TWITTER_FLOATING ->
            if (isLight) Color(com.example.model.TwitterPalettes.LIGHT_CARD) else Color(com.example.model.TwitterPalettes.DARK_CARD_FLOATING)
        AppUiPreset.TWITTER_NON_FLOATING ->
            if (isLight) Color(com.example.model.TwitterPalettes.LIGHT_CARD) else Color(com.example.model.TwitterPalettes.DARK_CARD_FLAT)
    }
    val accent = when (preset) {
        AppUiPreset.DEFAULT -> if (isLight) Color(0xFF111827) else Color(0xFFFFFFFF)
        AppUiPreset.INSTAGRAM -> if (isLight) Color(InstagramPalettes.LIGHT_PRIMARY) else Color(InstagramPalettes.DARK_PRIMARY)
        AppUiPreset.NOTHING_UI -> if (isLight) Color(NothingPalettes.LIGHT_PRIMARY) else Color(NothingPalettes.DARK_PRIMARY)
        AppUiPreset.TWITTER_FLOATING, AppUiPreset.TWITTER_NON_FLOATING ->
            Color(com.example.model.TwitterPalettes.LIGHT_PRIMARY)
        else -> if (isLight) Color(MetaBrandPalettes.LIGHT_PURPLE_ACCENT) else Color(MetaBrandPalettes.DARK_PURPLE_ACCENT)
    }
    val secondary = when (preset) {
        AppUiPreset.DEFAULT -> accent.copy(alpha = 0.5f)
        AppUiPreset.INSTAGRAM -> Color(InstagramPalettes.GRAD_ORANGE)
        AppUiPreset.NOTHING_UI -> if (isLight) Color(NothingPalettes.LIGHT_SECONDARY) else Color(NothingPalettes.DARK_SECONDARY)
        AppUiPreset.TWITTER_FLOATING, AppUiPreset.TWITTER_NON_FLOATING ->
            if (isLight) Color(com.example.model.TwitterPalettes.LIGHT_TEXT_SECONDARY) else Color(com.example.model.TwitterPalettes.DARK_SECONDARY)
        else -> if (isLight) Color(MetaBrandPalettes.LIGHT_INDIGO_SECONDARY) else Color(MetaBrandPalettes.DARK_INDIGO_SECONDARY)
    }
    val stroke = when (preset) {
        AppUiPreset.NOTHING_UI -> if (isLight) Color(NothingPalettes.LIGHT_BORDER) else Color(NothingPalettes.DARK_BORDER)
        AppUiPreset.INSTAGRAM -> if (isLight) Color(InstagramPalettes.LIGHT_BORDER) else Color(InstagramPalettes.DARK_BORDER)
        AppUiPreset.TWITTER_FLOATING, AppUiPreset.TWITTER_NON_FLOATING ->
            if (isLight) Color(com.example.model.TwitterPalettes.LIGHT_BORDER) else Color(com.example.model.TwitterPalettes.DARK_BORDER)
        else -> if (isLight) Color(0xFFD4CCE8) else Color(0xFF2D2748)
    }

    Box(
        modifier = Modifier
            .width(78.dp)
            .height(132.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .then(
                if (preset == AppUiPreset.NOTHING_UI) {
                    Modifier.nothingDotMatrixBackground(stroke.copy(alpha = 0.55f), spacingDp = 9f, radiusDp = 0.8f)
                } else Modifier
            )
            .border(1.2.dp, stroke, RoundedCornerShape(14.dp))
            .padding(if (isFloatingPreset) 6.dp else 0.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(16.dp)
                    .clip(RoundedCornerShape(if (isFloatingPreset) 8.dp else 0.dp))
                    .background(card)
                    .border(0.6.dp, if (isFloatingPreset) accent.copy(alpha = 0.35f) else stroke, RoundedCornerShape(if (isFloatingPreset) 8.dp else 0.dp))
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Box(
                    modifier = Modifier
                        .width(22.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .then(
                            if (preset == AppUiPreset.INSTAGRAM) {
                                Modifier.background(PresetThemeDecorations.instagramHorizontalBrush())
                            } else {
                                Modifier.background(accent)
                            }
                        )
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Search / content cards
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = if (isFloatingPreset) 0.dp else 5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .clip(RoundedCornerShape(if (isFloatingPreset || preset == AppUiPreset.NOTHING_UI) 8.dp else 3.dp))
                        .background(card)
                        .border(
                            0.6.dp,
                            if (isFloatingPreset) accent.copy(alpha = 0.5f) else stroke,
                            RoundedCornerShape(if (isFloatingPreset || preset == AppUiPreset.NOTHING_UI) 8.dp else 3.dp)
                        )
                )
                repeat(2) { idx ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(24.dp)
                            .clip(RoundedCornerShape(if (isFloatingPreset) 7.dp else 4.dp))
                            .background(card)
                            .border(
                                0.6.dp,
                                if (preset == AppUiPreset.INSTAGRAM && idx == 0) accent.copy(alpha = 0.5f) else stroke,
                                RoundedCornerShape(if (isFloatingPreset) 7.dp else 4.dp)
                            )
                            .padding(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(if (idx == 0) 34.dp else 26.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .then(
                                    if (preset == AppUiPreset.INSTAGRAM && idx == 0) {
                                        Modifier.background(PresetThemeDecorations.instagramHorizontalBrush())
                                    } else {
                                        Modifier.background(if (idx == 0) accent else secondary)
                                    }
                                )
                        )
                    }
                }
            }

            // Bottom nav
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(18.dp)
                    .clip(RoundedCornerShape(if (isFloatingPreset) 10.dp else 0.dp))
                    .background(card)
                    .border(
                        0.6.dp,
                        if (isFloatingPreset) accent.copy(alpha = 0.4f) else stroke,
                        RoundedCornerShape(if (isFloatingPreset) 10.dp else 0.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    repeat(4) { i ->
                        Box(
                            modifier = Modifier
                                .size(if (i == 0) 6.dp else 4.dp)
                                .clip(CircleShape)
                                .then(
                                    if (i == 0 && preset == AppUiPreset.INSTAGRAM) {
                                        Modifier.background(PresetThemeDecorations.instagramBrandBrush())
                                    } else {
                                        Modifier.background(if (i == 0) accent else stroke)
                                    }
                                )
                        )
                    }
                }
            }
        }

        // FAB indicator exclusively in Preset 2 preview
        if (preset == AppUiPreset.FLOATING) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 3.dp, bottom = 22.dp)
                    .size(15.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
        }
    }
}

