package com.example.ui.theme

import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CheckboxColors
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.TextFieldColors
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
    val onAccent: Color,
    val accentContainer: Color,
    val accentBorder: Color,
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
    val switchThumbActive: Color,
    val switchTrackInactive: Color,
    val switchThumbInactive: Color,
    val checkboxActive: Color,
    val sliderActive: Color,
    val progressActive: Color,
    val progressTrack: Color,
    val searchHighlight: Color,
    val inputBackground: Color,
    val errorColor: Color,
    val errorContainer: Color,
    val errorContent: Color,
    val successColor: Color,
    val warningColor: Color,
    val warningContainer: Color,
    val updatedColor: Color,
    val updatedContainer: Color,
    val infoColor: Color,
    val infoContainer: Color,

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

    fun cardContainerColor(): Color {
        val hasPhoto = !activePhoto.internalFilePath.isNullOrBlank()
        val a = if (hasPhoto && !config.accessibility.reduceTransparency) minOf(cardAlpha, 0.90f) else cardAlpha
        return card.copy(alpha = a)
    }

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

    @Composable
    fun outlinedFieldColors(
        container: Color = inputBackground
    ): TextFieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = container,
        unfocusedContainerColor = container,
        disabledContainerColor = container.copy(alpha = 0.6f),
        focusedBorderColor = accent,
        unfocusedBorderColor = border,
        disabledBorderColor = divider,
        focusedTextColor = textPrimary,
        unfocusedTextColor = textPrimary,
        disabledTextColor = textTertiary,
        focusedLabelColor = accent,
        unfocusedLabelColor = textSecondary,
        focusedPlaceholderColor = textTertiary,
        unfocusedPlaceholderColor = textTertiary,
        cursorColor = accent
    )

    @Composable
    fun switchColors(): SwitchColors = SwitchDefaults.colors(
        checkedThumbColor = switchThumbActive,
        checkedTrackColor = switchTrackActive,
        checkedBorderColor = switchTrackActive,
        uncheckedThumbColor = switchThumbInactive,
        uncheckedTrackColor = switchTrackInactive,
        uncheckedBorderColor = border
    )

    @Composable
    fun checkboxColors(): CheckboxColors = CheckboxDefaults.colors(
        checkedColor = checkboxActive,
        checkmarkColor = onAccent,
        uncheckedColor = textSecondary
    )

    @Composable
    fun sliderColors(): SliderColors = SliderDefaults.colors(
        thumbColor = sliderActive,
        activeTrackColor = sliderActive,
        inactiveTrackColor = border
    )

    @Composable
    fun primaryButtonColors(): ButtonColors = ButtonDefaults.buttonColors(
        containerColor = accent,
        contentColor = onAccent,
        disabledContainerColor = cardHover,
        disabledContentColor = textTertiary
    )

    @Composable
    fun actionButtonColors(): ButtonColors = ButtonDefaults.buttonColors(
        containerColor = buttonBg,
        contentColor = buttonContent,
        disabledContainerColor = cardHover,
        disabledContentColor = textTertiary
    )

    @Composable
    fun dangerButtonColors(): ButtonColors = ButtonDefaults.buttonColors(
        containerColor = errorColor,
        contentColor = Color.White,
        disabledContainerColor = cardHover,
        disabledContentColor = textTertiary
    )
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
    val dialogBgArgb = config.dialogs.backgroundColorOverride ?: c.dialogColor
    val rawAccentArgb = screenOv?.accentOverride ?: c.accentColor
    val adaptedAccentArgb = ThemeColorMath.ensureContrastOnSurface(rawAccentArgb, rawCardArgb, minRatio = 3.2f)
    val onAccentArgb = ThemeColorMath.ensureReadableForeground(
        if (ThemeColorMath.isLightColor(adaptedAccentArgb)) 0xFF0F172AL else 0xFFFFFFFFL,
        adaptedAccentArgb,
        4.5f
    )

    val rawPrimaryText = screenOv?.textPrimaryOverride ?: c.primaryTextColor

    // Accessibility / readability contrast guards
    val finalPrimaryText = if (acc.highContrastMode || acc.extraContrastTextBoost) {
        ThemeColorMath.ensureReadableForeground(rawPrimaryText, bgArgb, if (acc.highContrastMode) 7.0f else 4.5f)
    } else {
        ThemeColorMath.ensureReadableForeground(rawPrimaryText, rawCardArgb, 4.5f)
    }

    val finalBorderArgb = when {
        acc.highContrastMode -> if (isLight) 0xFF1F2937L else 0xFFFFFFFFL
        else -> config.cards.borderColorOverride ?: c.borderColor
    }

    val rawButtonBg = config.buttons.backgroundColorOverride ?: c.buttonColor
    val safeButtonBg = if (acc.autoFixLowContrastButtons && ThemeColorMath.computeContrastRatio(rawButtonBg, bgArgb) < 2.2f) {
        if (isLight) 0xFF111827L else 0xFFFFFFFFL
    } else rawButtonBg

    val rawBtnText = config.buttons.textColorOverride ?: ThemeColorMath.ensureReadableForeground(
        if (ThemeColorMath.isLightColor(safeButtonBg)) 0xFF0F172AL else 0xFFFFFFFFL,
        safeButtonBg,
        4.5f
    )

    val adaptedErrorArgb = ThemeColorMath.ensureContrastOnSurface(c.errorColor, rawCardArgb, 3.6f)
    val adaptedSuccessArgb = ThemeColorMath.ensureContrastOnSurface(c.successColor, rawCardArgb, 3.4f)
    val baseWarningArgb = if (isLight) 0xFFB45309L else 0xFFF59E0BL
    val adaptedWarningArgb = ThemeColorMath.ensureContrastOnSurface(baseWarningArgb, rawCardArgb, 3.4f)
    val baseUpdatedArgb = if (isLight) 0xFFC2410CL else 0xFFFF9800L
    val adaptedUpdatedArgb = ThemeColorMath.ensureContrastOnSurface(baseUpdatedArgb, rawCardArgb, 3.4f)
    val baseInfoArgb = if (isLight) 0xFF0284C7L else 0xFF38BDF8L
    val adaptedInfoArgb = ThemeColorMath.ensureContrastOnSurface(baseInfoArgb, rawCardArgb, 3.4f)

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

    val cardHoverArgb = ThemeColorMath.lerpArgb(rawCardArgb, if (isLight) 0xFFE2E8F0L else 0xFF262626L, 0.45f)
    val switchTrackArgb = ThemeColorMath.ensureContrastOnSurface(
        config.controls.switchActiveTrackOverride ?: c.switchColor,
        rawCardArgb,
        2.6f
    )
    val switchThumbActiveArgb = config.controls.switchActiveThumbOverride ?: ThemeColorMath.ensureReadableForeground(
        if (ThemeColorMath.isLightColor(switchTrackArgb)) 0xFF0F172AL else 0xFFFFFFFFL,
        switchTrackArgb,
        4.5f
    )
    val inputBgArgb = if (isLight) {
        ThemeColorMath.lerpArgb(bgArgb, rawCardArgb, 0.35f)
    } else {
        ThemeColorMath.lerpArgb(bgArgb, rawCardArgb, 0.2f)
    }
    val errorContainerArgb = ThemeColorMath.lerpArgb(rawCardArgb, adaptedErrorArgb, if (isLight) 0.12f else 0.18f)
    val errorContentArgb = ThemeColorMath.ensureReadableForeground(
        if (isLight) adaptedErrorArgb else ThemeColorMath.lerpArgb(adaptedErrorArgb, 0xFFFFFFFFL, 0.65f),
        errorContainerArgb,
        4.5f
    )

    return ResolvedMetaTheme(
        config = config,
        screenTarget = screenTarget,
        isLightSurface = isLight,
        deviceFonts = deviceFonts,
        primary = Color(c.primaryColor),
        secondary = Color(c.secondaryColor),
        accent = Color(adaptedAccentArgb),
        onAccent = Color(onAccentArgb),
        accentContainer = Color(adaptedAccentArgb).copy(alpha = if (isLight) 0.12f else 0.16f),
        accentBorder = Color(adaptedAccentArgb).copy(alpha = if (isLight) 0.45f else 0.55f),
        background = Color(bgArgb),
        surface = Color(c.surfaceColor),
        card = Color(rawCardArgb),
        cardHover = Color(cardHoverArgb),
        dialog = Color(dialogBgArgb),
        navigationBg = Color(config.bottomNav.backgroundColorOverride ?: c.navigationColor)
            .copy(alpha = if (acc.reduceTransparency) 1f else config.bottomNav.transparency.coerceIn(0.4f, 1f)),
        toolbarBg = Color(config.appBar.backgroundColorOverride ?: c.toolbarColor)
            .copy(alpha = if (acc.reduceTransparency) 1f else config.appBar.transparency.coerceIn(0.4f, 1f)),
        selectedItem = Color(ThemeColorMath.ensureContrastOnSurface(c.selectedItemColor, config.bottomNav.backgroundColorOverride ?: c.navigationColor, 3.2f)),
        unselectedItem = Color(ThemeColorMath.ensureReadableForeground(c.unselectedItemColor, config.bottomNav.backgroundColorOverride ?: c.navigationColor, 3.0f)),
        textPrimary = Color(finalPrimaryText),
        textSecondary = Color(ThemeColorMath.ensureReadableForeground(c.secondaryTextColor, rawCardArgb, 3.5f)),
        textTertiary = Color(ThemeColorMath.ensureReadableForeground(c.disabledTextColor, rawCardArgb, 2.8f)),
        border = Color(finalBorderArgb),
        borderHighlight = Color(ThemeColorMath.lerpArgb(finalBorderArgb, adaptedAccentArgb, 0.35f)),
        divider = Color(c.dividerColor).copy(alpha = layout.dividerOpacity.coerceIn(0.15f, 1f)),
        iconTint = Color(ThemeColorMath.ensureReadableForeground(config.icons.primaryColorOverride ?: c.iconColor, rawCardArgb, 3.2f))
            .copy(alpha = config.icons.iconAlpha.coerceIn(0.3f, 1f)),
        buttonBg = Color(safeButtonBg).copy(alpha = if (acc.reduceTransparency) 1f else config.buttons.transparency),
        buttonContent = Color(rawBtnText),
        switchTrackActive = Color(switchTrackArgb),
        switchThumbActive = Color(switchThumbActiveArgb),
        switchTrackInactive = Color(config.controls.switchInactiveTrackOverride ?: cardHoverArgb),
        switchThumbInactive = Color(config.controls.switchInactiveThumbOverride ?: ThemeColorMath.ensureReadableForeground(c.secondaryTextColor, cardHoverArgb, 3.0f)),
        checkboxActive = Color(ThemeColorMath.ensureContrastOnSurface(config.controls.checkboxCheckedOverride ?: c.checkboxColor, rawCardArgb, 3.0f)),
        sliderActive = Color(ThemeColorMath.ensureContrastOnSurface(config.controls.sliderActiveTrackOverride ?: c.sliderColor, rawCardArgb, 3.0f)),
        progressActive = Color(ThemeColorMath.ensureContrastOnSurface(config.controls.progressActiveOverride ?: c.progressColor, rawCardArgb, 3.0f)),
        progressTrack = Color(cardHoverArgb),
        searchHighlight = Color(ThemeColorMath.ensureContrastOnSurface(config.searchUi.highlightColorOverride ?: c.searchHighlightColor, rawCardArgb, 3.2f)),
        inputBackground = Color(inputBgArgb),
        errorColor = Color(adaptedErrorArgb),
        errorContainer = Color(errorContainerArgb),
        errorContent = Color(errorContentArgb),
        successColor = Color(adaptedSuccessArgb),
        warningColor = Color(adaptedWarningArgb),
        warningContainer = Color(adaptedWarningArgb).copy(alpha = if (isLight) 0.13f else 0.16f),
        updatedColor = Color(adaptedUpdatedArgb),
        updatedContainer = Color(adaptedUpdatedArgb).copy(alpha = if (isLight) 0.13f else 0.16f),
        infoColor = Color(adaptedInfoArgb),
        infoContainer = Color(adaptedInfoArgb).copy(alpha = if (isLight) 0.13f else 0.16f),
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
