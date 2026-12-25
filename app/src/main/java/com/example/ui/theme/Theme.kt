package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.theme.AppUiPresetController
import com.example.data.theme.LocalAppUiPreset
import com.example.data.theme.LocalAppUiPresetSpec
import com.example.data.theme.ThemeColorMath
import com.example.data.theme.ThemeFontManager
import com.example.data.theme.ThemePresetCatalog
import com.example.model.AppBarTitleAlign
import com.example.model.AppScreenTarget
import com.example.model.AppUiPreset
import com.example.model.AppUiPresetSpec
import com.example.model.CardContainerStyle
import com.example.model.MetaBrandPalettes
import com.example.model.MetaThemeConfig
import com.example.model.NavIndicatorShape
import com.example.model.RegisteredFontEntry
import com.example.model.SearchFieldShape
import com.example.viewmodel.ThemeEngineController

/**
 * Applies the selected [AppUiPreset] visual identity onto [base] without mutating user data.
 * - [AppUiPreset.DEFAULT]: Returns [base] 100% unchanged.
 * - [AppUiPreset.FLOATING]: Applies Purple + Indigo palette with elevated floating Material 3 tokens.
 * - [AppUiPreset.NON_FLOATING]: Applies Purple + Indigo palette with strictly zero elevation & flat tokens.
 */
fun applyAppUiPresetOverlay(base: MetaThemeConfig, preset: AppUiPreset): MetaThemeConfig {
    if (preset == AppUiPreset.DEFAULT) return base

    val spec = AppUiPresetSpec.forPreset(preset)
    val isFloating = spec.isFloating
    val isLight = base.isLightTheme || ThemeColorMath.isLightColor(base.colors.backgroundColor)

    val colors = if (isLight) {
        base.colors.copy(
            primaryColor = MetaBrandPalettes.LIGHT_PURPLE_PRIMARY,
            secondaryColor = MetaBrandPalettes.LIGHT_INDIGO_SECONDARY,
            accentColor = MetaBrandPalettes.LIGHT_PURPLE_ACCENT,
            backgroundColor = MetaBrandPalettes.LIGHT_BG,
            surfaceColor = MetaBrandPalettes.LIGHT_SURFACE,
            cardColor = if (isFloating) MetaBrandPalettes.LIGHT_CARD_FLOATING else MetaBrandPalettes.LIGHT_CARD_FLAT,
            dialogColor = MetaBrandPalettes.LIGHT_DIALOG,
            navigationColor = if (isFloating) MetaBrandPalettes.LIGHT_NAV_FLOATING else MetaBrandPalettes.LIGHT_NAV_FLAT,
            toolbarColor = if (isFloating) MetaBrandPalettes.LIGHT_NAV_FLOATING else MetaBrandPalettes.LIGHT_NAV_FLAT,
            selectedItemColor = MetaBrandPalettes.LIGHT_PURPLE_PRIMARY,
            unselectedItemColor = MetaBrandPalettes.LIGHT_TEXT_TERTIARY,
            primaryTextColor = MetaBrandPalettes.LIGHT_TEXT_PRIMARY,
            secondaryTextColor = MetaBrandPalettes.LIGHT_TEXT_SECONDARY,
            disabledTextColor = MetaBrandPalettes.LIGHT_TEXT_TERTIARY,
            borderColor = MetaBrandPalettes.LIGHT_BORDER,
            dividerColor = MetaBrandPalettes.LIGHT_DIVIDER,
            iconColor = MetaBrandPalettes.LIGHT_PURPLE_PRIMARY,
            buttonColor = MetaBrandPalettes.LIGHT_PURPLE_PRIMARY,
            switchColor = MetaBrandPalettes.LIGHT_PURPLE_ACCENT,
            checkboxColor = MetaBrandPalettes.LIGHT_PURPLE_ACCENT,
            sliderColor = MetaBrandPalettes.LIGHT_INDIGO_SECONDARY,
            progressColor = MetaBrandPalettes.LIGHT_PURPLE_ACCENT,
            searchHighlightColor = MetaBrandPalettes.LIGHT_INDIGO_SECONDARY,
            errorColor = MetaBrandPalettes.ERROR_LIGHT,
            successColor = MetaBrandPalettes.SUCCESS_LIGHT
        )
    } else {
        base.colors.copy(
            primaryColor = MetaBrandPalettes.DARK_PURPLE_PRIMARY,
            secondaryColor = MetaBrandPalettes.DARK_INDIGO_SECONDARY,
            accentColor = MetaBrandPalettes.DARK_PURPLE_ACCENT,
            backgroundColor = MetaBrandPalettes.DARK_BG,
            surfaceColor = MetaBrandPalettes.DARK_SURFACE,
            cardColor = if (isFloating) MetaBrandPalettes.DARK_CARD_FLOATING else MetaBrandPalettes.DARK_CARD_FLAT,
            dialogColor = MetaBrandPalettes.DARK_DIALOG,
            navigationColor = if (isFloating) MetaBrandPalettes.DARK_NAV_FLOATING else MetaBrandPalettes.DARK_NAV_FLAT,
            toolbarColor = if (isFloating) MetaBrandPalettes.DARK_NAV_FLOATING else MetaBrandPalettes.DARK_NAV_FLAT,
            selectedItemColor = MetaBrandPalettes.DARK_PURPLE_PRIMARY,
            unselectedItemColor = MetaBrandPalettes.DARK_TEXT_TERTIARY,
            primaryTextColor = MetaBrandPalettes.DARK_TEXT_PRIMARY,
            secondaryTextColor = MetaBrandPalettes.DARK_TEXT_SECONDARY,
            disabledTextColor = MetaBrandPalettes.DARK_TEXT_TERTIARY,
            borderColor = MetaBrandPalettes.DARK_BORDER,
            dividerColor = MetaBrandPalettes.DARK_DIVIDER,
            iconColor = MetaBrandPalettes.DARK_TEXT_PRIMARY,
            buttonColor = MetaBrandPalettes.DARK_PURPLE_PRIMARY,
            switchColor = MetaBrandPalettes.DARK_PURPLE_ACCENT,
            checkboxColor = MetaBrandPalettes.DARK_PURPLE_ACCENT,
            sliderColor = MetaBrandPalettes.DARK_INDIGO_SECONDARY,
            progressColor = MetaBrandPalettes.DARK_PURPLE_ACCENT,
            searchHighlightColor = MetaBrandPalettes.DARK_INDIGO_SECONDARY,
            errorColor = MetaBrandPalettes.ERROR_DARK,
            successColor = MetaBrandPalettes.SUCCESS_DARK
        )
    }

    val effectiveCardBg = colors.cardColor
    val effectiveBarBg = colors.toolbarColor
    val effectiveNavBg = colors.navigationColor

    return base.copy(
        colors = colors,
        appBar = base.appBar.copy(
            backgroundColorOverride = effectiveBarBg,
            textColorOverride = colors.primaryTextColor,
            iconColorOverride = if (isLight) MetaBrandPalettes.LIGHT_PURPLE_PRIMARY else MetaBrandPalettes.DARK_PURPLE_PRIMARY,
            elevationDp = if (isFloating) 6f else 0f,
            showBorder = true,
            showDivider = !isFloating,
            borderColorOverride = colors.borderColor,
            titleAlign = if (isFloating) AppBarTitleAlign.START else AppBarTitleAlign.CENTER,
            horizontalPaddingDp = if (isFloating) 12 else 10,
            presetStyle = if (isFloating) "Floating Pill" else "Flat Anchored"
        ),
        bottomNav = base.bottomNav.copy(
            backgroundColorOverride = effectiveNavBg,
            heightDp = if (isFloating) 62 else 58,
            activeIconColorOverride = colors.selectedItemColor,
            inactiveIconColorOverride = colors.unselectedItemColor,
            activeLabelColorOverride = colors.selectedItemColor,
            inactiveLabelColorOverride = colors.unselectedItemColor,
            elevationDp = if (isFloating) spec.barElevationDp else 0f,
            showTopBorder = !isFloating,
            borderColorOverride = colors.borderColor,
            showActiveIndicator = true,
            indicatorShape = if (isFloating) NavIndicatorShape.PILL else NavIndicatorShape.UNDERLINE,
            indicatorColorOverride = colors.accentColor,
            presetStyle = if (isFloating) "Floating Capsule" else "Anchored Flat"
        ),
        cards = base.cards.copy(
            containerStyle = if (isFloating) CardContainerStyle.ELEVATED else CardContainerStyle.FLAT_BORDERED,
            backgroundColorOverride = effectiveCardBg,
            showBorder = true,
            borderColorOverride = colors.borderColor,
            borderWidthDp = spec.borderWidthDp,
            cornerRadiusDp = spec.cardCornerRadiusDp.toInt(),
            elevationDp = spec.cardElevationDp,
            shadowIntensity = if (isFloating) 0.22f else 0f,
            presetStyle = if (isFloating) "Floating Elevated" else "Flat Bordered"
        ),
        buttons = base.buttons.copy(
            cornerRadiusDp = spec.buttonCornerRadiusDp.toInt(),
            elevationDp = if (isFloating) 2f else 0f,
            borderColorOverride = colors.borderColor,
            presetStyle = if (isFloating) "Soft Floating Pill" else "Crisp Flat"
        ),
        dialogs = base.dialogs.copy(
            backgroundColorOverride = colors.dialogColor,
            cornerRadiusDp = spec.dialogCornerRadiusDp.toInt(),
            borderColorOverride = colors.borderColor,
            elevationDp = if (isFloating) 10f else 0f,
            showBorder = true,
            presetStyle = if (isFloating) "Floating Modal" else "Flat Bordered Panel"
        ),
        searchUi = base.searchUi.copy(
            backgroundColorOverride = effectiveCardBg,
            textColorOverride = colors.primaryTextColor,
            placeholderColorOverride = colors.secondaryTextColor,
            iconColorOverride = colors.accentColor,
            borderColorOverride = colors.borderColor,
            focusedBorderColorOverride = colors.accentColor,
            cornerRadiusDp = spec.searchCornerRadiusDp.toInt(),
            shapeStyle = if (isFloating) SearchFieldShape.PILL else SearchFieldShape.ROUNDED,
            presetStyle = if (isFloating) "Floating Capsule Search" else "Anchored Flat Search"
        ),
        accessibility = base.accessibility.copy(
            disableDecorativeShadows = !isFloating
        ),
        performance = base.performance.copy(
            reduceShadowOverdraw = !isFloating
        )
    )
}

@Composable
fun MetaToolsTheme(
    themeConfig: MetaThemeConfig = ThemePresetCatalog.defaultBlackAndWhiteTheme(),
    deviceFonts: List<RegisteredFontEntry> = ThemeFontManager.builtInFonts,
    content: @Composable () -> Unit
) {
    val activePreset by AppUiPresetController.activePreset.collectAsStateWithLifecycle()
    val presetSpec = remember(activePreset) { AppUiPresetSpec.forPreset(activePreset) }

    val systemDark = isSystemInDarkTheme()
    LaunchedEffect(systemDark, themeConfig.schedule, themeConfig.systemBars.followSystemDarkMode) {
        ThemeEngineController.syncAutomaticScheduleIfNeeded(systemDark)
    }

    val effectiveThemeConfig = remember(themeConfig, activePreset) {
        applyAppUiPresetOverlay(themeConfig, activePreset)
    }

    val resolved = remember(effectiveThemeConfig, deviceFonts) {
        resolveMetaTheme(effectiveThemeConfig, deviceFonts, AppScreenTarget.GLOBAL)
    }

    val colorScheme = remember(resolved) {
        if (resolved.isLightSurface) {
            lightColorScheme(
                primary = resolved.accent,
                onPrimary = resolved.onAccent,
                primaryContainer = resolved.accentContainer,
                onPrimaryContainer = resolved.accent,
                secondary = resolved.secondary,
                onSecondary = resolved.background,
                secondaryContainer = resolved.cardHover,
                onSecondaryContainer = resolved.textPrimary,
                tertiary = resolved.infoColor,
                onTertiary = Color.White,
                background = resolved.background,
                onBackground = resolved.textPrimary,
                surface = resolved.card,
                onSurface = resolved.textPrimary,
                surfaceVariant = resolved.cardHover,
                onSurfaceVariant = resolved.textSecondary,
                surfaceContainerLowest = resolved.background,
                surfaceContainerLow = resolved.surface,
                surfaceContainer = resolved.card,
                surfaceContainerHigh = resolved.dialog,
                surfaceContainerHighest = resolved.cardHover,
                surfaceBright = resolved.background,
                surfaceDim = resolved.cardHover,
                outline = resolved.border,
                outlineVariant = resolved.borderHighlight,
                error = resolved.errorColor,
                onError = Color.White,
                errorContainer = resolved.errorContainer,
                onErrorContainer = resolved.errorContent
            )
        } else {
            darkColorScheme(
                primary = resolved.accent,
                onPrimary = resolved.onAccent,
                primaryContainer = resolved.accentContainer,
                onPrimaryContainer = resolved.accent,
                secondary = resolved.secondary,
                onSecondary = resolved.background,
                secondaryContainer = resolved.cardHover,
                onSecondaryContainer = resolved.textPrimary,
                tertiary = resolved.infoColor,
                onTertiary = Color.Black,
                background = resolved.background,
                onBackground = resolved.textPrimary,
                surface = resolved.card,
                onSurface = resolved.textPrimary,
                surfaceVariant = resolved.cardHover,
                onSurfaceVariant = resolved.textSecondary,
                surfaceContainerLowest = resolved.background,
                surfaceContainerLow = resolved.surface,
                surfaceContainer = resolved.card,
                surfaceContainerHigh = resolved.dialog,
                surfaceContainerHighest = resolved.cardHover,
                surfaceBright = resolved.cardHover,
                surfaceDim = resolved.background,
                outline = resolved.border,
                outlineVariant = resolved.borderHighlight,
                error = resolved.errorColor,
                onError = Color.White,
                errorContainer = resolved.errorContainer,
                onErrorContainer = resolved.errorContent
            )
        }
    }

    val dynamicTypography = remember(resolved) {
        Typography(
            headlineSmall = TextStyle(
                fontFamily = resolved.fontHeading,
                fontWeight = FontWeight.Bold,
                fontSize = resolved.headingSize,
                letterSpacing = resolved.letterSpacing
            ),
            titleMedium = TextStyle(
                fontFamily = resolved.fontHeading,
                fontWeight = FontWeight.SemiBold,
                fontSize = (16f * resolved.effectiveFontScale).sp,
                letterSpacing = resolved.letterSpacing
            ),
            bodyLarge = TextStyle(
                fontFamily = resolved.fontBody,
                fontWeight = resolved.baseWeight,
                fontSize = (15f * resolved.effectiveFontScale).sp,
                lineHeight = (15f * resolved.effectiveFontScale * resolved.lineHeightScale).sp,
                letterSpacing = resolved.letterSpacing
            ),
            bodyMedium = TextStyle(
                fontFamily = resolved.fontBody,
                fontWeight = resolved.baseWeight,
                fontSize = resolved.bodySize,
                lineHeight = (resolved.bodySize.value * resolved.lineHeightScale).sp,
                letterSpacing = resolved.letterSpacing
            ),
            labelMedium = TextStyle(
                fontFamily = resolved.fontButton,
                fontWeight = FontWeight(themeConfig.buttons.fontWeight.coerceIn(300, 900)),
                fontSize = (12f * resolved.effectiveFontScale).sp,
                letterSpacing = resolved.letterSpacing
            )
        )
    }

    val dynamicShapes = remember(resolved) {
        Shapes(
            small = RoundedCornerShape((resolved.buttonRadius.value * 0.8f).coerceAtLeast(4f).dp),
            medium = RoundedCornerShape(resolved.cardRadius),
            large = RoundedCornerShape(resolved.dialogRadius)
        )
    }

    // Apply System Status & Navigation Bars dynamically
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val bars = themeConfig.systemBars
            val statusColor = when {
                bars.transparentStatusBarOverlay -> Color.Transparent.toArgb()
                bars.statusBarColorOverride != null -> Color(bars.statusBarColorOverride).toArgb()
                bars.matchToolbarColorForStatusBar -> resolved.toolbarBg.copy(alpha = 1f).toArgb()
                else -> resolved.background.toArgb()
            }
            val navColor = when {
                bars.transparentNavBarOverlay -> Color.Transparent.toArgb()
                bars.navigationBarColorOverride != null -> Color(bars.navigationBarColorOverride).toArgb()
                bars.matchBottomNavColorForNavBar -> resolved.navigationBg.copy(alpha = 1f).toArgb()
                else -> resolved.background.toArgb()
            }

            @Suppress("DEPRECATION")
            window.statusBarColor = statusColor
            @Suppress("DEPRECATION")
            window.navigationBarColor = navColor

            val controller = WindowCompat.getInsetsController(window, view)
            val statusIsLight = bars.lightStatusBarIcons ?: if (bars.transparentStatusBarOverlay) resolved.isLightSurface
            else ThemeColorMath.isLightColor(statusColor.toLong() and 0xFFFFFFFFL)
            val navIsLight = bars.lightNavBarIcons ?: if (bars.transparentNavBarOverlay) resolved.isLightSurface
            else ThemeColorMath.isLightColor(navColor.toLong() and 0xFFFFFFFFL)

            controller.isAppearanceLightStatusBars = if (bars.enforceReadableBarIcons) statusIsLight else (bars.lightStatusBarIcons ?: false)
            controller.isAppearanceLightNavigationBars = if (bars.enforceReadableBarIcons) navIsLight else (bars.lightNavBarIcons ?: false)
        }
    }

    CompositionLocalProvider(
        LocalMetaTheme provides resolved,
        LocalAppUiPreset provides activePreset,
        LocalAppUiPresetSpec provides presetSpec
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = dynamicTypography,
            shapes = dynamicShapes,
            content = content
        )
    }
}
