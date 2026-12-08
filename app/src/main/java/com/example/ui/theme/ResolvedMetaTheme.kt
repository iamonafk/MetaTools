package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.theme.ThemeColorMath
import com.example.data.theme.ThemeFontManager
import com.example.data.theme.ThemePresetCatalog
import com.example.model.*

/**
 * Resolved immutable theme tokens consumed in real time across the entire MetaTools Compose tree.
 * Combines Global Theme + Accessibility/Performance Guards + Screen-Specific Overrides.
 */
@Immutable
data class ResolvedMetaTheme(
    val config: MetaThemeConfig,
    val screenTarget: AppScreenTarget,
    val isLightSurface: Boolean,
    val deviceFonts: List<RegisteredFontEntry>,

    // Core colors
    val primary: Color,
    val secondary: Color,
    val accent: Color,
    val accentContainer: Color,
    val background: Color,
    val surface: Color,
    val card: Color,
    val cardHover: Color,
    val dialog: Color,
    val navigationBg: Color,
    val toolbarBg: Color,
    val selectedItem: Color,
    val unselectedItem: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val border: Color,
    val borderHighlight: Color,
    val divider: Color,
    val iconTint: Color,
    val buttonBg: Color,
    val buttonContent: Color,
    val switchTrackActive: Color,
    val checkboxActive: Color,
    val sliderActive: Color,
    val progressActive: Color,
    val searchHighlight: Color,
    val errorColor: Color,
    val successColor: Color,

    // Fonts & Typography
    val fontGlobal: FontFamily,
    val fontHeading: FontFamily,
    val fontBody: FontFamily,
    val fontButton: FontFamily,
    val fontNav: FontFamily,
    val fontFlagName: FontFamily,
    val fontFlagCode: FontFamily,
    val fontCategoryHeader: FontFamily,
    val fontDialog: FontFamily,
    val fontInput: FontFamily,
    val effectiveFontScale: Float,
    val headingSize: TextUnit,
    val bodySize: TextUnit,
    val baseWeight: FontWeight,
    val letterSpacing: TextUnit,
    val lineHeightScale: Float,
    val textAlign: TextAlign,

    // Component dimensions & guards
    val cardRadius: Dp,
    val cardPadding: Dp,
    val cardBorderWidth: Dp,
    val cardElevation: Dp,
    val cardAlpha: Float,
    val cardSpacing: Dp,
    val screenHorizontalPadding: Dp,
    val screenVerticalPadding: Dp,
    val sectionSpacing: Dp,
    val buttonRadius: Dp,
    val buttonHeight: Dp,
    val dialogRadius: Dp,
    val dialogPadding: Dp,
    val searchRadius: Dp,
    val searchHeight: Dp,
    val minTouchTarget: Dp,
    val toolbarHeight: Dp,
    val bottomNavHeight: Dp,
    val effectiveBlurEnabled: Boolean,
    val effectiveBlurRadius: Float,
    val effectiveAnimationsEnabled: Boolean,
    val activePhoto: PhotoTransformConfig,
    val contrastAudit: ContrastAuditResult
) {
    fun scaledSp(baseSp: Float): TextUnit = (baseSp * effectiveFontScale).coerceIn(8f, 38f).sp

    fun cardContainerColor(): Color = card.copy(alpha = cardAlpha)

    fun textStyle(
        slot: FontSlot = FontSlot.BODY,
        baseSp: Float = 14f,
        weight: FontWeight? = null,
        color: Color = textPrimary
    ): TextStyle {
        val family = when (slot) {
            FontSlot.GLOBAL -> fontGlobal
            FontSlot.HEADING -> fontHeading
            FontSlot.BODY -> fontBody
            FontSlot.BUTTON -> fontButton
            FontSlot.NAVIGATION -> fontNav
            FontSlot.FLAG_NAME -> fontFlagName
            FontSlot.FLAG_CODE -> fontFlagCode
            FontSlot.CATEGORY_HEADER -> fontCategoryHeader
            FontSlot.DIALOG -> fontDialog
            FontSlot.INPUT -> fontInput
        }
        val sz = (baseSp * effectiveFontScale).coerceIn(9f, 36f)
        return TextStyle(
            fontFamily = family,
            fontSize = sz.sp,
            fontWeight = weight ?: baseWeight,
            letterSpacing = letterSpacing,
            lineHeight = (sz * lineHeightScale).sp,
            color = color
        )
    }
}

fun resolveMetaTheme(
    config: MetaThemeConfig,
    deviceFonts: List<RegisteredFontEntry>,
    screenTarget: AppScreenTarget = AppScreenTarget.GLOBAL
): ResolvedMetaTheme {
    val c = config.colors
    val acc = config.accessibility
    val anim = config.animations
    val perf = config.performance
    val layout = config.layout

    val screenOv = if (config.advanced.allowScreenSpecificOverrides && screenTarget != AppScreenTarget.GLOBAL) {
        config.screenOverrides[screenTarget]?.takeIf { it.enabled }
    } else null

    // Background color priority: ScreenOverride > PerScreenColor > Global Background
    val bgArgb = screenOv?.backgroundColorOverride
        ?: config.background.perScreenColors[screenTarget]
        ?: c.backgroundColor

    val isLight = ThemeColorMath.isLightColor(bgArgb)

    val rawCardArgb = screenOv?.cardColorOverride ?: config.cards.backgroundColorOverride ?: c.cardColor
    val rawAccentArgb = screenOv?.accentOverride ?: c.accentColor
    val rawPrimaryText = screenOv?.textPrimaryOverride ?: c.primaryTextColor

    // Accessibility high contrast / boost guards
    val finalPrimaryText = if (acc.highContrastMode || acc.extraContrastTextBoost) {
        ThemeColorMath.ensureReadableForeground(rawPrimaryText, bgArgb, if (acc.highContrastMode) 7.0f else 4.5f)
    } else rawPrimaryText

    val finalBorderArgb = when {
        acc.highContrastMode -> if (isLight) 0xFF1F2937L else 0xFFFFFFFFL
        else -> config.cards.borderColorOverride ?: c.borderColor
    }

    val rawButtonBg = config.buttons.backgroundColorOverride ?: c.buttonColor
    val safeButtonBg = if (acc.autoFixLowContrastButtons && ThemeColorMath.computeContrastRatio(rawButtonBg, bgArgb) < 3.0f) {
        if (isLight) 0xFF111111L else 0xFFFFFFFFL
    } else rawButtonBg

    val rawBtnText = config.buttons.textColorOverride ?: ThemeColorMath.ensureReadableForeground(
        if (ThemeColorMath.isLightColor(safeButtonBg)) 0xFF000000L else 0xFFFFFFFFL,
        safeButtonBg,
        4.5f
    )

    val activePhoto = screenOv?.photoOverride?.takeIf { !it.internalFilePath.isNullOrBlank() }
        ?: config.background.screenPhotos[screenTarget]?.takeIf { !it.internalFilePath.isNullOrBlank() }
        ?: config.background.globalPhoto

    val perfDisableBlur = anim.performanceMode && perf.skipBlurWhenPerformanceMode
    val blurEnabled = activePhoto.blurEnabled && !acc.reduceBlur && !perfDisableBlur
    val blurRadius = if (blurEnabled) activePhoto.blurIntensity.coerceIn(0f, perf.maxBlurRadiusCap) else 0f

    val densityFactor = when (layout.densityMode) {
        LayoutDensityMode.COMPACT -> 0.85f
        LayoutDensityMode.STANDARD -> 1.0f
        LayoutDensityMode.SPACIOUS -> 1.18f
    }

    val scaleBase = config.fonts.globalFontScale * (screenOv?.fontScaleOverride ?: 1.0f) *
        (if (acc.largeTextMode) 1.16f else 1.0f)
    val clampedScale = scaleBase.coerceIn(acc.minimumFontScaleFloor, acc.maximumFontScaleCeiling)

    fun resolveSlotFont(slot: FontSlot): FontFamily {
        val slotId = config.fonts.slotConfigs[slot]?.fontId?.takeIf { it.isNotBlank() }
            ?: config.fonts.activeGlobalFontId
        return ThemeFontManager.resolveFontFamily(slotId, config.fonts.importedFonts, deviceFonts)
    }

    val codeFont = if (config.fonts.slotConfigs[FontSlot.FLAG_CODE]?.fontId?.isNotBlank() == true) {
        resolveSlotFont(FontSlot.FLAG_CODE)
    } else if (config.fonts.fallbackMonospaceForCodes || acc.enforceReadableFlagCodes) {
        FontFamily.Monospace
    } else {
        resolveSlotFont(FontSlot.GLOBAL)
    }

    val radiusScale = layout.cornerRadiusScale.coerceIn(0.4f, 1.8f)
    val baseCardRadius = screenOv?.cardRadiusOverrideDp ?: config.cards.cornerRadiusDp
    val cardAlpha = if (acc.reduceTransparency) 1.0f else config.cards.transparency.coerceIn(0.35f, 1f)
    val minTouch = if (acc.largerTouchTargets) acc.touchTargetMinDp.coerceAtLeast(52) else acc.touchTargetMinDp.coerceAtLeast(48)

    val fontWeightVal = config.fonts.globalFontWeight.coerceIn(100, 900)
    val resolvedWeight = FontWeight(fontWeightVal)

    val audit = ThemeColorMath.auditContrast(finalPrimaryText, bgArgb, acc.minimumTargetContrastRatio)

    return ResolvedMetaTheme(
        config = config,
        screenTarget = screenTarget,
        isLightSurface = isLight,
        deviceFonts = deviceFonts,
        primary = Color(c.primaryColor),
        secondary = Color(c.secondaryColor),
        accent = Color(rawAccentArgb),
        accentContainer = Color(rawAccentArgb).copy(alpha = if (isLight) 0.14f else 0.16f),
        background = Color(bgArgb),
        surface = Color(c.surfaceColor),
        card = Color(rawCardArgb),
        cardHover = Color(ThemeColorMath.lerpArgb(rawCardArgb, if (isLight) 0xFFE5E7EBL else 0xFF242424L, 0.35f)),
        dialog = Color(config.dialogs.backgroundColorOverride ?: c.dialogColor),
        navigationBg = Color(config.bottomNav.backgroundColorOverride ?: c.navigationColor)
            .copy(alpha = if (acc.reduceTransparency) 1f else config.bottomNav.transparency.coerceIn(0.4f, 1f)),
        toolbarBg = Color(config.appBar.backgroundColorOverride ?: c.toolbarColor)
            .copy(alpha = if (acc.reduceTransparency) 1f else config.appBar.transparency.coerceIn(0.4f, 1f)),
        selectedItem = Color(c.selectedItemColor),
        unselectedItem = Color(c.unselectedItemColor),
        textPrimary = Color(finalPrimaryText),
        textSecondary = Color(ThemeColorMath.ensureReadableForeground(c.secondaryTextColor, rawCardArgb, 3.0f)),
        textTertiary = Color(c.disabledTextColor),
        border = Color(finalBorderArgb),
        borderHighlight = Color(ThemeColorMath.lerpArgb(finalBorderArgb, rawAccentArgb, 0.35f)),
        divider = Color(c.dividerColor).copy(alpha = layout.dividerOpacity.coerceIn(0.1f, 1f)),
        iconTint = Color(config.icons.primaryColorOverride ?: c.iconColor)
            .copy(alpha = config.icons.iconAlpha.coerceIn(0.3f, 1f)),
        buttonBg = Color(safeButtonBg).copy(alpha = if (acc.reduceTransparency) 1f else config.buttons.transparency),
        buttonContent = Color(rawBtnText),
        switchTrackActive = Color(config.controls.switchActiveTrackOverride ?: c.switchColor),
        checkboxActive = Color(config.controls.checkboxCheckedOverride ?: c.checkboxColor),
        sliderActive = Color(config.controls.sliderActiveTrackOverride ?: c.sliderColor),
        progressActive = Color(config.controls.progressActiveOverride ?: c.progressColor),
        searchHighlight = Color(config.searchUi.highlightColorOverride ?: c.searchHighlightColor),
        errorColor = Color(c.errorColor),
        successColor = Color(c.successColor),
        fontGlobal = resolveSlotFont(FontSlot.GLOBAL),
        fontHeading = resolveSlotFont(FontSlot.HEADING),
        fontBody = resolveSlotFont(FontSlot.BODY),
        fontButton = resolveSlotFont(FontSlot.BUTTON),
        fontNav = resolveSlotFont(FontSlot.NAVIGATION),
        fontFlagName = if (config.fonts.applyHeadingToFlagNames) resolveSlotFont(FontSlot.HEADING) else resolveSlotFont(FontSlot.FLAG_NAME),
        fontFlagCode = codeFont,
        fontCategoryHeader = resolveSlotFont(FontSlot.CATEGORY_HEADER),
        fontDialog = resolveSlotFont(FontSlot.DIALOG),
        fontInput = resolveSlotFont(FontSlot.INPUT),
        effectiveFontScale = clampedScale,
        headingSize = (config.fonts.headingSizeSp * clampedScale).sp,
        bodySize = (config.fonts.bodySizeSp * clampedScale).sp,
        baseWeight = resolvedWeight,
        letterSpacing = config.fonts.letterSpacingSp.sp,
        lineHeightScale = config.fonts.lineHeightMultiplier,
        textAlign = when (config.fonts.textAlignment) {
            ThemeTextAlignment.START -> TextAlign.Start
            ThemeTextAlignment.CENTER -> TextAlign.Center
            ThemeTextAlignment.END -> TextAlign.End
        },
        cardRadius = (baseCardRadius * radiusScale).roundToIntSafe().dp,
        cardPadding = (config.cards.innerPaddingDp * densityFactor).roundToIntSafe().coerceIn(8, 28).dp,
        cardBorderWidth = (config.cards.borderWidthDp * layout.borderThicknessScale).coerceIn(0.5f, 3f).dp,
        cardElevation = if (acc.disableDecorativeShadows || anim.performanceMode) 0.dp else config.cards.elevationDp.dp,
        cardAlpha = cardAlpha,
        cardSpacing = (config.cards.verticalSpacingDp * densityFactor).roundToIntSafe().coerceIn(4, 24).dp,
        screenHorizontalPadding = ((screenOv?.screenPaddingHorizontalOverrideDp ?: layout.screenPaddingHorizontalDp) * densityFactor).roundToIntSafe().coerceIn(8, 32).dp,
        screenVerticalPadding = (layout.screenPaddingVerticalDp * densityFactor).roundToIntSafe().coerceIn(6, 28).dp,
        sectionSpacing = (layout.sectionSpacingDp * densityFactor).roundToIntSafe().coerceIn(8, 28).dp,
        buttonRadius = (config.buttons.cornerRadiusDp * radiusScale).roundToIntSafe().dp,
        buttonHeight = config.buttons.heightDp.coerceIn(38, 64).dp,
        dialogRadius = (config.dialogs.cornerRadiusDp * radiusScale).roundToIntSafe().dp,
        dialogPadding = config.dialogs.paddingDp.coerceIn(12, 32).dp,
        searchRadius = (config.searchUi.cornerRadiusDp * radiusScale).roundToIntSafe().dp,
        searchHeight = (if (config.searchUi.compactSearchBar) 42 else config.searchUi.heightDp).coerceIn(40, 64).dp,
        minTouchTarget = minTouch.dp,
        toolbarHeight = (if (config.appBar.compactMode) 48 else if (config.appBar.largeHeaderMode) 68 else config.appBar.heightDp).coerceIn(44, 84).dp,
        bottomNavHeight = (if (config.bottomNav.compactNavMode) 48 else if (config.bottomNav.largeNavMode) 68 else config.bottomNav.heightDp).coerceIn(44, 80).dp,
        effectiveBlurEnabled = blurEnabled,
        effectiveBlurRadius = blurRadius,
        effectiveAnimationsEnabled = anim.animationsEnabled && !anim.reducedMotion && !anim.performanceMode,
        activePhoto = activePhoto,
        contrastAudit = audit
    )
}

private fun Float.roundToIntSafe(): Int = kotlin.math.round(this).toInt()

val LocalMetaTheme = staticCompositionLocalOf {
    resolveMetaTheme(ThemePresetCatalog.defaultBlackAndWhiteTheme(), emptyList(), AppScreenTarget.GLOBAL)
}

@Composable
fun ScreenThemeScope(
    target: AppScreenTarget,
    content: @Composable () -> Unit
) {
    val parent = LocalMetaTheme.current
    val scoped = remember(parent.config, parent.deviceFonts, target) {
        if (parent.screenTarget == target) parent
        else resolveMetaTheme(parent.config, parent.deviceFonts, target)
    }
    CompositionLocalProvider(LocalMetaTheme provides scoped, content = content)
}
