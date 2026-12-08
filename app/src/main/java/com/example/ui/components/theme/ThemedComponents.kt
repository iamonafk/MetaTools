package com.example.ui.components.theme

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import com.example.data.theme.ThemeBitmapCache
import com.example.data.theme.ThemeColorMath
import com.example.model.AppScreenTarget
import com.example.model.GradientType
import com.example.model.PhotoScaleType
import com.example.model.PhotoTransformConfig
import com.example.ui.theme.LocalMetaTheme
import com.example.ui.theme.ScreenThemeScope

/**
 * Renders the full reactive background stack for any screen:
 * Solid Color -> Optional Gradient -> Cached/Transformed Custom Photo -> Readability Overlay -> Content.
 */
@Composable
fun ThemedScreenBackground(
    target: AppScreenTarget,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    ScreenThemeScope(target = target) {
        val theme = LocalMetaTheme.current
        val bgCfg = theme.config.background
        val photoCfg = theme.activePhoto
        val hasPhoto = !photoCfg.internalFilePath.isNullOrBlank()

        var decodedBitmap by remember(photoCfg.internalFilePath) { mutableStateOf<ImageBitmap?>(null) }

        val maxDim = theme.config.performance.maxBitmapDimensionPx
        val blurRadius = theme.effectiveBlurRadius
        val cacheKey = remember(photoCfg, maxDim, blurRadius) {
            ThemeBitmapCache.buildCacheKey(photoCfg, maxDim, blurRadius)
        }

        LaunchedEffect(cacheKey, hasPhoto) {
            if (!hasPhoto) {
                decodedBitmap = null
            } else {
                decodedBitmap = ThemeBitmapCache.loadTransformedBitmap(
                    config = photoCfg,
                    reqMaxDimPx = maxDim,
                    effectiveBlurRadius = blurRadius
                )
            }
        }

        val gradientBrush = remember(
            bgCfg.gradientType,
            bgCfg.gradientDirection,
            bgCfg.gradientColor1,
            bgCfg.gradientColor2,
            bgCfg.gradientColor3,
            bgCfg.gradientIntensity,
            theme.background,
            theme.config.accessibility.simplifyGradientsForReadability
        ) {
            if (theme.config.accessibility.simplifyGradientsForReadability || bgCfg.gradientType == GradientType.NONE) {
                null
            } else {
                ThemeColorMath.buildGradientBrush(
                    type = bgCfg.gradientType,
                    direction = bgCfg.gradientDirection,
                    color1Argb = bgCfg.gradientColor1,
                    color2Argb = bgCfg.gradientColor2,
                    color3Argb = bgCfg.gradientColor3,
                    intensity = bgCfg.gradientIntensity,
                    baseBackgroundArgb = theme.config.colors.backgroundColor
                )
            }
        }

        Box(
            modifier = modifier
                .fillMaxSize()
                .background(theme.background)
        ) {
            if (gradientBrush != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(gradientBrush)
                )
            }

            val bmp = decodedBitmap
            if (bmp != null) {
                val scale = when (photoCfg.scaleType) {
                    PhotoScaleType.CENTER_CROP -> ContentScale.Crop
                    PhotoScaleType.FIT_CENTER -> ContentScale.Fit
                    PhotoScaleType.CENTER_INSIDE -> ContentScale.Inside
                    PhotoScaleType.FILL_SCREEN -> ContentScale.FillBounds
                }
                val effectiveAlpha = if (theme.config.accessibility.reduceTransparency) 1f else photoCfg.opacity.coerceIn(0.05f, 1f)
                Image(
                    bitmap = bmp,
                    contentDescription = "Theme Background Photo",
                    contentScale = scale,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = photoCfg.zoom.coerceIn(0.5f, 3f)
                            scaleY = photoCfg.zoom.coerceIn(0.5f, 3f)
                            translationX = photoCfg.offsetX * size.width * 0.45f
                            translationY = photoCfg.offsetY * size.height * 0.45f
                            alpha = effectiveAlpha
                        }
                )

                val overlayNeeded = photoCfg.darkOverlayEnabled ||
                    (photoCfg.autoReadabilityGuard && theme.config.accessibility.autoDarkOverlayOnPhoto)
                if (overlayNeeded) {
                    val overlayBase = if (theme.isLightSurface) Color.White else Color.Black
                    val overlayAlpha = if (photoCfg.darkOverlayEnabled) {
                        photoCfg.darkOverlayOpacity.coerceIn(0f, 0.95f)
                    } else {
                        0.42f
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(overlayBase.copy(alpha = overlayAlpha))
                    )
                }
            }

            content()
        }
    }
}

/**
 * Compact live photo preview canvas used inside the interactive Photo Theme Editor sheet/panel.
 */
@Composable
fun PhotoPreviewViewport(
    photo: PhotoTransformConfig,
    baseColor: Color,
    isLightSurface: Boolean,
    maxDimPx: Int,
    blurRadius: Float,
    modifier: Modifier = Modifier
) {
    var previewBmp by remember(photo.internalFilePath) { mutableStateOf<ImageBitmap?>(null) }
    val key = remember(photo, maxDimPx, blurRadius) {
        ThemeBitmapCache.buildCacheKey(photo, maxDimPx, blurRadius)
    }
    LaunchedEffect(key) {
        previewBmp = ThemeBitmapCache.loadTransformedBitmap(photo, maxDimPx, blurRadius)
    }

    Box(modifier = modifier.background(baseColor)) {
        val bmp = previewBmp
        if (bmp != null) {
            val scale = when (photo.scaleType) {
                PhotoScaleType.CENTER_CROP -> ContentScale.Crop
                PhotoScaleType.FIT_CENTER -> ContentScale.Fit
                PhotoScaleType.CENTER_INSIDE -> ContentScale.Inside
                PhotoScaleType.FILL_SCREEN -> ContentScale.FillBounds
            }
            Image(
                bitmap = bmp,
                contentDescription = "Photo theme preview",
                contentScale = scale,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = photo.zoom.coerceIn(0.5f, 3f)
                        scaleY = photo.zoom.coerceIn(0.5f, 3f)
                        translationX = photo.offsetX * size.width * 0.45f
                        translationY = photo.offsetY * size.height * 0.45f
                        alpha = photo.opacity.coerceIn(0.05f, 1f)
                    }
            )
            if (photo.darkOverlayEnabled) {
                val scrimColor = if (isLightSurface) Color.White else Color.Black
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(scrimColor.copy(alpha = photo.darkOverlayOpacity.coerceIn(0f, 0.95f)))
                )
            }
        }
    }
}
