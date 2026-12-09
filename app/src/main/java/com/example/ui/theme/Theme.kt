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
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.example.data.theme.ThemeColorMath
import com.example.data.theme.ThemeFontManager
import com.example.data.theme.ThemePresetCatalog
import com.example.model.AppScreenTarget
import com.example.model.MetaThemeConfig
import com.example.model.RegisteredFontEntry
import com.example.viewmodel.ThemeEngineController

@Composable
fun MetaToolsTheme(
    themeConfig: MetaThemeConfig = ThemePresetCatalog.defaultBlackAndWhiteTheme(),
    deviceFonts: List<RegisteredFontEntry> = ThemeFontManager.builtInFonts,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    LaunchedEffect(systemDark, themeConfig.schedule, themeConfig.systemBars.followSystemDarkMode) {
        ThemeEngineController.syncAutomaticScheduleIfNeeded(systemDark)
    }

    val resolved = remember(themeConfig, deviceFonts) {
        resolveMetaTheme(themeConfig, deviceFonts, AppScreenTarget.GLOBAL)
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

    CompositionLocalProvider(LocalMetaTheme provides resolved) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = dynamicTypography,
            shapes = dynamicShapes,
            content = content
        )
    }
}
