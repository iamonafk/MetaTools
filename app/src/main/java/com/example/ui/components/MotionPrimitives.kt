package com.example.ui.components

import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.viewmodel.AppTab
import kotlinx.coroutines.launch

/**
 * Reads the system animator duration scale so transitions and icon animations
 * gracefully honor Android reduced-motion / accessibility preferences.
 */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
            scale <= 0.01f
        }.getOrDefault(false)
    }
}

/**
 * Shared animated bottom-navigation icon giving each tab its own crisp,
 * one-shot selection animation that works identically across all presets
 * and Light/Dark/System modes. Never loops continuously and stays safe
 * under rapid tab switching.
 */
@Composable
fun AnimatedNavTabIcon(
    tab: AppTab,
    iconRes: Int,
    contentDescription: String,
    tint: Color,
    isSelected: Boolean,
    iconSize: Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberReducedMotion()
    val scale = remember { Animatable(1f) }
    val rotation = remember { Animatable(0f) }
    val offsetY = remember { Animatable(0f) }
    val density = LocalDensity.current
    val hopPx = remember(density) { with(density) { 3.dp.toPx() } }

    LaunchedEffect(isSelected, reducedMotion) {
        if (!isSelected || reducedMotion) {
            scale.snapTo(1f)
            rotation.snapTo(0f)
            offsetY.snapTo(0f)
            return@LaunchedEffect
        }

        // Reset before playing the one-shot tab signature gesture
        scale.snapTo(1f)
        rotation.snapTo(0f)
        offsetY.snapTo(0f)

        when (tab) {
            AppTab.HOME -> {
                launch {
                    offsetY.animateTo(-hopPx, tween(110, easing = FastOutSlowInEasing))
                    offsetY.animateTo(
                        0f,
                        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
                    )
                }
                scale.animateTo(1.20f, tween(110, easing = FastOutSlowInEasing))
                scale.animateTo(
                    1f,
                    spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
                )
            }

            AppTab.FLAGS -> {
                launch {
                    scale.animateTo(1.14f, tween(100, easing = FastOutSlowInEasing))
                    scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                }
                rotation.animateTo(-12f, tween(80, easing = FastOutSlowInEasing))
                rotation.animateTo(10f, tween(95, easing = FastOutSlowInEasing))
                rotation.animateTo(-4f, tween(75, easing = FastOutSlowInEasing))
                rotation.animateTo(0f, tween(80, easing = FastOutSlowInEasing))
            }

            AppTab.TOOLS -> {
                launch {
                    scale.animateTo(1.14f, tween(100, easing = FastOutSlowInEasing))
                    scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                }
                rotation.animateTo(24f, tween(115, easing = FastOutSlowInEasing))
                rotation.animateTo(-10f, tween(110, easing = FastOutSlowInEasing))
                rotation.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
            }

            AppTab.PROFILE -> {
                launch {
                    offsetY.animateTo(-hopPx * 0.55f, tween(100, easing = FastOutSlowInEasing))
                    offsetY.animateTo(0f, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium))
                }
                scale.animateTo(0.92f, tween(65, easing = FastOutSlowInEasing))
                scale.animateTo(1.18f, tween(115, easing = FastOutSlowInEasing))
                scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
            }
        }
    }

    Icon(
        painter = painterResource(id = iconRes),
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier
            .size(iconSize)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                rotationZ = rotation.value
                translationY = offsetY.value
            }
    )
}

/**
 * Lightweight, reduced-motion-aware fade + subtle directional slide/scale transition
 * used across tabs, Settings sub-screens, and Tools panels.
 */
@Composable
fun <S> MetaToolsScreenTransition(
    targetState: S,
    modifier: Modifier = Modifier,
    directionOf: ((initial: S, target: S) -> Int)? = null,
    label: String = "metatools_screen_transition",
    content: @Composable (S) -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    AnimatedContent(
        targetState = targetState,
        modifier = modifier,
        label = label,
        transitionSpec = {
            if (reducedMotion) {
                fadeIn(tween(1)) togetherWith fadeOut(tween(1))
            } else {
                val dir = directionOf?.invoke(initialState, targetState) ?: 0
                if (dir != 0) {
                    val slideSpec = tween<androidx.compose.ui.unit.IntOffset>(
                        durationMillis = 220,
                        easing = FastOutSlowInEasing
                    )
                    (fadeIn(tween(200, easing = FastOutSlowInEasing)) +
                        slideInHorizontally(slideSpec) { fullWidth ->
                            if (dir > 0) fullWidth / 16 else -fullWidth / 16
                        }) togetherWith
                        (fadeOut(tween(130, easing = FastOutSlowInEasing)) +
                            slideOutHorizontally(tween(150, easing = FastOutSlowInEasing)) { fullWidth ->
                                if (dir > 0) -fullWidth / 20 else fullWidth / 20
                            })
                } else {
                    (fadeIn(tween(210, easing = FastOutSlowInEasing)) +
                        scaleIn(initialScale = 0.985f, animationSpec = tween(210, easing = FastOutSlowInEasing))) togetherWith
                        fadeOut(tween(130, easing = FastOutSlowInEasing))
                }
            }
        }
    ) { state ->
        content(state)
    }
}
