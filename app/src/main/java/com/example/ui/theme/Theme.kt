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
import com.example.data.theme.LocalThemeAppearanceMode
import com.example.data.theme.ThemeColorMath
import com.example.data.theme.ThemeFontManager
import com.example.data.theme.ThemePresetCatalog
import com.example.model.AppBarTitleAlign
import com.example.model.AppScreenTarget
import com.example.model.AppUiPreset
import com.example.model.AppUiPresetSpec
import com.example.model.CardContainerStyle
import com.example.model.FontSlot
import com.example.model.FontSlotConfig
import com.example.model.InstagramPalettes
import com.example.model.MetaBrandPalettes
import com.example.model.MetaThemeConfig
import com.example.model.NavIndicatorShape
import com.example.model.NothingPalettes
import com.example.model.RegisteredFontEntry
import com.example.model.SearchFieldShape
import com.example.model.ThemeAppearanceMode
import com.example.model.TwitterPalettes
import com.example.viewmodel.ThemeEngineController

/**
 * Applies the selected [AppUiPreset] visual identity onto [base] without mutating user data.
 * - [AppUiPreset.DEFAULT]: Returns [base] 100% unchanged.
 * - [AppUiPreset.FLOATING], [AppUiPreset.NON_FLOATING], [AppUiPreset.INSTAGRAM], [AppUiPreset.NOTHING_UI]:
 *   Automatically synchronize Light/Dark mode with Android's system theme ([systemDark]).
 */
fun applyAppUiPresetOverlay(
    base: MetaThemeConfig,
    preset: AppUiPreset,
    systemDark: Boolean = !base.isLightTheme,
    appearanceMode: ThemeAppearanceMode = ThemeAppearanceMode.SYSTEM
): MetaThemeConfig {
    if (preset == AppUiPreset.DEFAULT) return base

    val spec = AppUiPresetSpec.forPreset(preset)
    val isFloating = spec.isFloating
    val isLight = when (appearanceMode) {
        ThemeAppearanceMode.LIGHT -> true
        ThemeAppearanceMode.DARK -> false
        ThemeAppearanceMode.SYSTEM -> if (spec.followsSystemTheme) {
            !systemDark
        } else {
            base.isLightTheme || ThemeColorMath.isLightColor(base.colors.backgroundColor)
        }
    }

    val colors = when (preset) {
        AppUiPreset.TWITTER_FLOATING, AppUiPreset.TWITTER_NON_FLOATING -> if (isLight) {
            base.colors.copy(
                primaryColor = TwitterPalettes.LIGHT_PRIMARY,
                secondaryColor = TwitterPalettes.LIGHT_SECONDARY,
                accentColor = TwitterPalettes.LIGHT_ACCENT,
                backgroundColor = TwitterPalettes.LIGHT_BG,
                surfaceColor = TwitterPalettes.LIGHT_SURFACE,
                cardColor = TwitterPalettes.LIGHT_CARD,
                dialogColor = TwitterPalettes.LIGHT_DIALOG,
                navigationColor = TwitterPalettes.LIGHT_NAV,
                toolbarColor = TwitterPalettes.LIGHT_NAV,
                selectedItemColor = TwitterPalettes.LIGHT_PRIMARY,
                unselectedItemColor = TwitterPalettes.LIGHT_TEXT_TERTIARY,
                primaryTextColor = TwitterPalettes.LIGHT_TEXT_PRIMARY,
                secondaryTextColor = TwitterPalettes.LIGHT_TEXT_SECONDARY,
                disabledTextColor = TwitterPalettes.LIGHT_TEXT_TERTIARY,
                borderColor = TwitterPalettes.LIGHT_BORDER,
                dividerColor = TwitterPalettes.LIGHT_DIVIDER,
                iconColor = TwitterPalettes.LIGHT_TEXT_PRIMARY,
                buttonColor = TwitterPalettes.LIGHT_PRIMARY,
                switchColor = TwitterPalettes.LIGHT_PRIMARY,
                checkboxColor = TwitterPalettes.LIGHT_PRIMARY,
                sliderColor = TwitterPalettes.LIGHT_PRIMARY,
                progressColor = TwitterPalettes.LIGHT_PRIMARY,
                searchHighlightColor = TwitterPalettes.LIGHT_PRIMARY,
                errorColor = TwitterPalettes.LIGHT_ERROR,
                successColor = TwitterPalettes.LIGHT_SUCCESS
            )
        } else {
            base.colors.copy(
                primaryColor = TwitterPalettes.DARK_PRIMARY,
                secondaryColor = TwitterPalettes.DARK_SECONDARY,
                accentColor = TwitterPalettes.DARK_ACCENT,
                backgroundColor = TwitterPalettes.DARK_BG,
                surfaceColor = TwitterPalettes.DARK_SURFACE,
                cardColor = if (isFloating) TwitterPalettes.DARK_CARD_FLOATING else TwitterPalettes.DARK_CARD_FLAT,
                dialogColor = TwitterPalettes.DARK_DIALOG,
                navigationColor = if (isFloating) TwitterPalettes.DARK_NAV_FLOATING else TwitterPalettes.DARK_NAV_FLAT,
                toolbarColor = if (isFloating) TwitterPalettes.DARK_NAV_FLOATING else TwitterPalettes.DARK_NAV_FLAT,
                selectedItemColor = TwitterPalettes.DARK_PRIMARY,
                unselectedItemColor = TwitterPalettes.DARK_TEXT_TERTIARY,
                primaryTextColor = TwitterPalettes.DARK_TEXT_PRIMARY,
                secondaryTextColor = TwitterPalettes.DARK_TEXT_SECONDARY,
                disabledTextColor = TwitterPalettes.DARK_TEXT_TERTIARY,
                borderColor = TwitterPalettes.DARK_BORDER,
                dividerColor = TwitterPalettes.DARK_DIVIDER,
                iconColor = TwitterPalettes.DARK_TEXT_PRIMARY,
                buttonColor = TwitterPalettes.DARK_PRIMARY,
                switchColor = TwitterPalettes.DARK_PRIMARY,
                checkboxColor = TwitterPalettes.DARK_PRIMARY,
                sliderColor = TwitterPalettes.DARK_PRIMARY,
                progressColor = TwitterPalettes.DARK_PRIMARY,
                searchHighlightColor = TwitterPalettes.DARK_PRIMARY,
                errorColor = TwitterPalettes.DARK_ERROR,
                successColor = TwitterPalettes.DARK_SUCCESS
            )
        }

        AppUiPreset.INSTAGRAM -> if (isLight) {
            base.colors.copy(
                primaryColor = InstagramPalettes.LIGHT_PRIMARY,
                secondaryColor = InstagramPalettes.LIGHT_SECONDARY,
                accentColor = InstagramPalettes.LIGHT_ACCENT,
                backgroundColor = InstagramPalettes.LIGHT_BG,
                surfaceColor = InstagramPalettes.LIGHT_SURFACE,
                cardColor = InstagramPalettes.LIGHT_CARD,
                dialogColor = InstagramPalettes.LIGHT_DIALOG,
                navigationColor = InstagramPalettes.LIGHT_NAV,
                toolbarColor = InstagramPalettes.LIGHT_NAV,
                selectedItemColor = InstagramPalettes.LIGHT_PRIMARY,
                unselectedItemColor = InstagramPalettes.LIGHT_TEXT_TERTIARY,
                primaryTextColor = InstagramPalettes.LIGHT_TEXT_PRIMARY,
                secondaryTextColor = InstagramPalettes.LIGHT_TEXT_SECONDARY,
                disabledTextColor = InstagramPalettes.LIGHT_TEXT_TERTIARY,
                borderColor = InstagramPalettes.LIGHT_BORDER,
                dividerColor = InstagramPalettes.LIGHT_DIVIDER,
                iconColor = InstagramPalettes.LIGHT_TEXT_PRIMARY,
                buttonColor = InstagramPalettes.LIGHT_PRIMARY,
                switchColor = InstagramPalettes.LIGHT_ACCENT,
                checkboxColor = InstagramPalettes.LIGHT_ACCENT,
                sliderColor = InstagramPalettes.LIGHT_SECONDARY,
                progressColor = InstagramPalettes.LIGHT_PRIMARY,
                searchHighlightColor = InstagramPalettes.LIGHT_ACCENT,
                errorColor = InstagramPalettes.LIGHT_ERROR,
                successColor = InstagramPalettes.LIGHT_SUCCESS
            )
        } else {
            base.colors.copy(
                primaryColor = InstagramPalettes.DARK_PRIMARY,
                secondaryColor = InstagramPalettes.DARK_SECONDARY,
                accentColor = InstagramPalettes.DARK_ACCENT,
                backgroundColor = InstagramPalettes.DARK_BG,
                surfaceColor = InstagramPalettes.DARK_SURFACE,
                cardColor = InstagramPalettes.DARK_CARD,
                dialogColor = InstagramPalettes.DARK_DIALOG,
                navigationColor = InstagramPalettes.DARK_NAV,
                toolbarColor = InstagramPalettes.DARK_NAV,
                selectedItemColor = InstagramPalettes.DARK_PRIMARY,
                unselectedItemColor = InstagramPalettes.DARK_TEXT_TERTIARY,
                primaryTextColor = InstagramPalettes.DARK_TEXT_PRIMARY,
                secondaryTextColor = InstagramPalettes.DARK_TEXT_SECONDARY,
                disabledTextColor = InstagramPalettes.DARK_TEXT_TERTIARY,
                borderColor = InstagramPalettes.DARK_BORDER,
                dividerColor = InstagramPalettes.DARK_DIVIDER,
                iconColor = InstagramPalettes.DARK_TEXT_PRIMARY,
                buttonColor = InstagramPalettes.DARK_PRIMARY,
                switchColor = InstagramPalettes.DARK_ACCENT,
                checkboxColor = InstagramPalettes.DARK_ACCENT,
                sliderColor = InstagramPalettes.DARK_SECONDARY,
                progressColor = InstagramPalettes.DARK_PRIMARY,
                searchHighlightColor = InstagramPalettes.DARK_ACCENT,
                errorColor = InstagramPalettes.DARK_ERROR,
                successColor = InstagramPalettes.DARK_SUCCESS
            )
        }

        AppUiPreset.NOTHING_UI -> if (isLight) {
            base.colors.copy(
                primaryColor = NothingPalettes.LIGHT_PRIMARY,
                secondaryColor = NothingPalettes.LIGHT_SECONDARY,
                accentColor = NothingPalettes.LIGHT_ACCENT,
                backgroundColor = NothingPalettes.LIGHT_BG,
                surfaceColor = NothingPalettes.LIGHT_SURFACE,
                cardColor = NothingPalettes.LIGHT_CARD,
                dialogColor = NothingPalettes.LIGHT_DIALOG,
                navigationColor = NothingPalettes.LIGHT_NAV,
                toolbarColor = NothingPalettes.LIGHT_NAV,
                selectedItemColor = NothingPalettes.LIGHT_PRIMARY,
                unselectedItemColor = NothingPalettes.LIGHT_TEXT_TERTIARY,
                primaryTextColor = NothingPalettes.LIGHT_TEXT_PRIMARY,
                secondaryTextColor = NothingPalettes.LIGHT_TEXT_SECONDARY,
                disabledTextColor = NothingPalettes.LIGHT_TEXT_TERTIARY,
                borderColor = NothingPalettes.LIGHT_BORDER,
                dividerColor = NothingPalettes.LIGHT_DIVIDER,
                iconColor = NothingPalettes.LIGHT_PRIMARY,
                buttonColor = NothingPalettes.LIGHT_PRIMARY,
                switchColor = NothingPalettes.LIGHT_PRIMARY,
                checkboxColor = NothingPalettes.LIGHT_PRIMARY,
                sliderColor = NothingPalettes.LIGHT_PRIMARY,
                progressColor = NothingPalettes.LIGHT_PRIMARY,
                searchHighlightColor = NothingPalettes.LIGHT_PRIMARY,
                errorColor = NothingPalettes.LIGHT_ERROR,
                successColor = NothingPalettes.LIGHT_SUCCESS
            )
        } else {
            base.colors.copy(
                primaryColor = NothingPalettes.DARK_PRIMARY,
                secondaryColor = NothingPalettes.DARK_SECONDARY,
                accentColor = NothingPalettes.DARK_ACCENT,
                backgroundColor = NothingPalettes.DARK_BG,
                surfaceColor = NothingPalettes.DARK_SURFACE,
                cardColor = NothingPalettes.DARK_CARD,
                dialogColor = NothingPalettes.DARK_DIALOG,
                navigationColor = NothingPalettes.DARK_NAV,
                toolbarColor = NothingPalettes.DARK_NAV,
                selectedItemColor = NothingPalettes.DARK_PRIMARY,
                unselectedItemColor = NothingPalettes.DARK_TEXT_TERTIARY,
                primaryTextColor = NothingPalettes.DARK_TEXT_PRIMARY,
                secondaryTextColor = NothingPalettes.DARK_TEXT_SECONDARY,
                disabledTextColor = NothingPalettes.DARK_TEXT_TERTIARY,
                borderColor = NothingPalettes.DARK_BORDER,
                dividerColor = NothingPalettes.DARK_DIVIDER,
                iconColor = NothingPalettes.DARK_PRIMARY,
                buttonColor = NothingPalettes.DARK_PRIMARY,
                switchColor = NothingPalettes.DARK_PRIMARY,
                checkboxColor = NothingPalettes.DARK_PRIMARY,
                sliderColor = NothingPalettes.DARK_PRIMARY,
                progressColor = NothingPalettes.DARK_PRIMARY,
                searchHighlightColor = NothingPalettes.DARK_PRIMARY,
                errorColor = NothingPalettes.DARK_ERROR,
                successColor = NothingPalettes.DARK_SUCCESS
            )
        }

        else -> if (isLight) {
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
    }

    val effectiveCardBg = colors.cardColor
    val effectiveBarBg = colors.toolbarColor
    val effectiveNavBg = colors.navigationColor
    val fontsOverlay = if (preset == AppUiPreset.NOTHING_UI) {
        val monoSlot = FontSlotConfig(fontId = "system_monospace", weight = 600, letterSpacingSp = 0.25f)
        base.fonts.copy(
            letterSpacingSp = 0.25f,
            slotConfigs = base.fonts.slotConfigs + mapOf(
                FontSlot.HEADING to monoSlot,
                FontSlot.BUTTON to monoSlot.copy(weight = 700, letterSpacingSp = 0.4f),
                FontSlot.FLAG_CODE to monoSlot.copy(weight = 500, letterSpacingSp = 0.15f),
                FontSlot.CATEGORY_HEADER to monoSlot.copy(weight = 700, letterSpacingSp = 0.5f),
                FontSlot.NAVIGATION to monoSlot.copy(weight = 600, letterSpacingSp = 0.35f)
            )
        )
    } else {
        base.fonts
    }

    return base.copy(
        isLightTheme = isLight,
        colors = colors,
        fonts = fontsOverlay,
        appBar = base.appBar.copy(
            backgroundColorOverride = effectiveBarBg,
            textColorOverride = colors.primaryTextColor,
            iconColorOverride = when (preset) {
                AppUiPreset.INSTAGRAM -> colors.primaryTextColor
                AppUiPreset.NOTHING_UI -> colors.primaryTextColor
                else -> if (isLight) MetaBrandPalettes.LIGHT_PURPLE_PRIMARY else MetaBrandPalettes.DARK_PURPLE_PRIMARY
            },
            elevationDp = if (isFloating) 6f else 0f,
            showBorder = true,
            showDivider = !isFloating,
            borderColorOverride = colors.borderColor,
            titleAlign = if (isFloating || preset == AppUiPreset.INSTAGRAM) AppBarTitleAlign.START else AppBarTitleAlign.CENTER,
            horizontalPaddingDp = if (isFloating) 12 else 10,
            presetStyle = when (preset) {
                AppUiPreset.INSTAGRAM -> "Instagram Floating"
                AppUiPreset.NOTHING_UI -> "Nothing Monochrome"
                AppUiPreset.TWITTER_FLOATING -> "Twitter Floating"
                AppUiPreset.TWITTER_NON_FLOATING -> "Twitter Flat"
                else -> if (isFloating) "Floating Pill" else "Flat Anchored"
            }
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
            indicatorShape = when (preset) {
                AppUiPreset.NOTHING_UI -> NavIndicatorShape.DOT
                AppUiPreset.INSTAGRAM, AppUiPreset.TWITTER_FLOATING -> NavIndicatorShape.PILL
                else -> if (isFloating) NavIndicatorShape.PILL else NavIndicatorShape.UNDERLINE
            },
            indicatorColorOverride = colors.accentColor,
            presetStyle = when (preset) {
                AppUiPreset.INSTAGRAM -> "Instagram Floating Bar"
                AppUiPreset.NOTHING_UI -> "Nothing Dot Bar"
                AppUiPreset.TWITTER_FLOATING -> "Twitter Floating Capsule"
                AppUiPreset.TWITTER_NON_FLOATING -> "Twitter Flat Bar"
                else -> if (isFloating) "Floating Capsule" else "Anchored Flat"
            }
        ),
        cards = base.cards.copy(
            containerStyle = if (isFloating || preset == AppUiPreset.INSTAGRAM && isLight) CardContainerStyle.ELEVATED else CardContainerStyle.FLAT_BORDERED,
            backgroundColorOverride = effectiveCardBg,
            showBorder = true,
            borderColorOverride = colors.borderColor,
            borderWidthDp = spec.borderWidthDp,
            cornerRadiusDp = spec.cardCornerRadiusDp.toInt(),
            elevationDp = spec.cardElevationDp,
            shadowIntensity = if (isFloating) 0.20f else if (preset == AppUiPreset.INSTAGRAM && isLight) 0.08f else 0f,
            presetStyle = when (preset) {
                AppUiPreset.INSTAGRAM -> "Instagram Floating Card"
                AppUiPreset.NOTHING_UI -> "Nothing Flat Dot"
                AppUiPreset.TWITTER_FLOATING -> "Twitter Floating Card"
                AppUiPreset.TWITTER_NON_FLOATING -> "Twitter Flat Card"
                else -> if (isFloating) "Floating Elevated" else "Flat Bordered"
            }
        ),
        buttons = base.buttons.copy(
            cornerRadiusDp = spec.buttonCornerRadiusDp.toInt(),
            elevationDp = if (isFloating) 2f else 0f,
            borderColorOverride = colors.borderColor,
            presetStyle = when (preset) {
                AppUiPreset.INSTAGRAM -> "Gradient Pill"
                AppUiPreset.NOTHING_UI -> "Monochrome Capsule"
                AppUiPreset.TWITTER_FLOATING, AppUiPreset.TWITTER_NON_FLOATING -> "Twitter Blue Pill"
                else -> if (isFloating) "Soft Floating Pill" else "Crisp Flat"
            }
        ),
        dialogs = base.dialogs.copy(
            backgroundColorOverride = colors.dialogColor,
            cornerRadiusDp = spec.dialogCornerRadiusDp.toInt(),
            borderColorOverride = colors.borderColor,
            elevationDp = if (isFloating) 10f else 0f,
            showBorder = true,
            presetStyle = when (preset) {
                AppUiPreset.INSTAGRAM -> "Instagram Modal"
                AppUiPreset.NOTHING_UI -> "Nothing Matrix Panel"
                AppUiPreset.TWITTER_FLOATING -> "Twitter Floating Modal"
                AppUiPreset.TWITTER_NON_FLOATING -> "Twitter Flat Panel"
                else -> if (isFloating) "Floating Modal" else "Flat Bordered Panel"
            }
        ),
        searchUi = base.searchUi.copy(
            backgroundColorOverride = effectiveCardBg,
            textColorOverride = colors.primaryTextColor,
            placeholderColorOverride = colors.secondaryTextColor,
            iconColorOverride = colors.accentColor,
            borderColorOverride = colors.borderColor,
            focusedBorderColorOverride = colors.accentColor,
            cornerRadiusDp = spec.searchCornerRadiusDp.toInt(),
            shapeStyle = if (isFloating || preset == AppUiPreset.NOTHING_UI || spec.usesTwitterBrand) SearchFieldShape.PILL else SearchFieldShape.ROUNDED,
            presetStyle = when (preset) {
                AppUiPreset.INSTAGRAM -> "Instagram Floating Search"
                AppUiPreset.NOTHING_UI -> "Nothing Pill Search"
                AppUiPreset.TWITTER_FLOATING -> "Twitter Floating Search"
                AppUiPreset.TWITTER_NON_FLOATING -> "Twitter Flat Search"
                else -> if (isFloating) "Floating Capsule Search" else "Anchored Flat Search"
            }
        ),
        accessibility = base.accessibility.copy(
            disableDecorativeShadows = !isFloating && preset != AppUiPreset.INSTAGRAM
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
    val appearanceMode by AppUiPresetController.appearanceMode.collectAsStateWithLifecycle()
    val presetSpec = remember(activePreset) { AppUiPresetSpec.forPreset(activePreset) }

    val systemDark = isSystemInDarkTheme()
    val effectiveSystemDark = when (appearanceMode) {
        ThemeAppearanceMode.LIGHT -> false
        ThemeAppearanceMode.DARK -> true
        ThemeAppearanceMode.SYSTEM -> systemDark
    }
    LaunchedEffect(effectiveSystemDark, themeConfig.schedule, themeConfig.systemBars.followSystemDarkMode) {
        ThemeEngineController.syncAutomaticScheduleIfNeeded(effectiveSystemDark)
    }

    val effectiveThemeConfig = remember(themeConfig, activePreset, systemDark, appearanceMode) {
        applyAppUiPresetOverlay(themeConfig, activePreset, systemDark, appearanceMode)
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

    val uiGov by com.example.data.ui.UiPreferencesRepository.state.collectAsStateWithLifecycle()

    CompositionLocalProvider(
        LocalMetaTheme provides resolved,
        LocalAppUiPreset provides activePreset,
        LocalAppUiPresetSpec provides presetSpec,
        LocalThemeAppearanceMode provides appearanceMode,
        com.example.data.ui.LocalUiGovernance provides uiGov
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = dynamicTypography,
            shapes = dynamicShapes,
            content = content
        )
    }
}
