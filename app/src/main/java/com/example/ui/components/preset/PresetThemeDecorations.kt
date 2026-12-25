package com.example.ui.components.preset

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.InstagramPalettes

/**
 * Lightweight, reusable visual treatments for Preset 4 (Instagram Theme) and Preset 5 (Nothing UI).
 */
object PresetThemeDecorations {

    private val instagramColors = listOf(
        Color(InstagramPalettes.GRAD_PURPLE),
        Color(InstagramPalettes.GRAD_VIOLET),
        Color(InstagramPalettes.GRAD_MAGENTA),
        Color(InstagramPalettes.GRAD_PINK),
        Color(InstagramPalettes.GRAD_ORANGE),
        Color(InstagramPalettes.GRAD_AMBER)
    )

    private val instagramAccentColors = listOf(
        Color(InstagramPalettes.GRAD_VIOLET),
        Color(InstagramPalettes.GRAD_PINK),
        Color(InstagramPalettes.GRAD_ORANGE)
    )

    fun instagramBrandBrush(): Brush = Brush.linearGradient(colors = instagramColors)

    fun instagramHorizontalBrush(): Brush = Brush.horizontalGradient(colors = instagramAccentColors)

    fun instagramSubtleBorderBrush(alpha: Float = 0.55f): Brush = Brush.linearGradient(
        colors = listOf(
            Color(InstagramPalettes.GRAD_VIOLET).copy(alpha = alpha),
            Color(InstagramPalettes.GRAD_PINK).copy(alpha = alpha),
            Color(InstagramPalettes.GRAD_ORANGE).copy(alpha = alpha)
        )
    )
}

/**
 * Subtle horizontal dot-matrix divider for Nothing UI. Zero bitmap allocations and very cheap to draw.
 */
@Composable
fun NothingDottedDivider(
    color: Color,
    modifier: Modifier = Modifier,
    dotRadius: Dp = 1.dp,
    spacing: Dp = 6.dp
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height((dotRadius * 2).coerceAtLeast(2.dp))
    ) {
        val r = dotRadius.toPx()
        val step = spacing.toPx().coerceAtLeast(r * 3f)
        val y = size.height / 2f
        var x = r
        while (x < size.width) {
            drawCircle(color = color, radius = r, center = Offset(x, y))
            x += step
        }
    }
}

/**
 * Subtle background dot-matrix pattern for hero cards and containers in Nothing UI.
 */
fun Modifier.nothingDotMatrixBackground(
    dotColor: Color,
    spacingDp: Float = 14f,
    radiusDp: Float = 1f
): Modifier = this.drawBehind {
    val step = spacingDp.dp.toPx().coerceAtLeast(6f)
    val radius = radiusDp.dp.toPx().coerceAtLeast(0.8f)
    var y = step / 2f
    while (y < size.height) {
        var x = step / 2f
        while (x < size.width) {
            drawCircle(
                color = dotColor,
                radius = radius,
                center = Offset(x, y)
            )
            x += step
        }
        y += step
    }
}

/**
 * Draws a crisp dotted bottom border (e.g., for Nothing UI header).
 */
fun Modifier.nothingDottedBottomBorder(
    color: Color,
    strokeDp: Float = 1.2f,
    gapDp: Float = 5f
): Modifier = this.drawBehind {
    val y = size.height - strokeDp.dp.toPx() / 2f
    val step = gapDp.dp.toPx().coerceAtLeast(4f)
    val r = (strokeDp.dp.toPx() / 2f).coerceAtLeast(0.8f)
    var x = r
    while (x < size.width) {
        drawLine(
            color = color,
            start = Offset(x, y),
            end = Offset(x + 0.5f, y),
            strokeWidth = r * 2f,
            cap = StrokeCap.Round
        )
        x += step
    }
}

/**
 * Draws a crisp dotted top border (e.g., for Nothing UI bottom navigation bar).
 */
fun Modifier.nothingDottedTopBorder(
    color: Color,
    strokeDp: Float = 1.2f,
    gapDp: Float = 5f
): Modifier = this.drawBehind {
    val y = strokeDp.dp.toPx() / 2f
    val step = gapDp.dp.toPx().coerceAtLeast(4f)
    val r = (strokeDp.dp.toPx() / 2f).coerceAtLeast(0.8f)
    var x = r
    while (x < size.width) {
        drawLine(
            color = color,
            start = Offset(x, y),
            end = Offset(x + 0.5f, y),
            strokeWidth = r * 2f,
            cap = StrokeCap.Round
        )
        x += step
    }
}
