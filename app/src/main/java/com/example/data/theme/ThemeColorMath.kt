package com.example.data.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.example.model.ContrastAuditResult
import com.example.model.ContrastValidationLevel
import com.example.model.GradientDirection
import com.example.model.GradientType
import kotlin.math.max
import kotlin.math.min

object ThemeColorMath {

    fun Long.toComposeColor(): Color = Color(this)

    fun Color.toArgbLong(): Long = (this.toArgb().toLong() and 0xFFFFFFFFL)

    fun formatHex(argb: Long, includeAlpha: Boolean = false): String {
        val clean = argb and 0xFFFFFFFFL
        return if (includeAlpha) {
            String.format("#%08X", clean)
        } else {
            String.format("#%06X", clean and 0xFFFFFFL)
        }
    }

    fun parseHexColor(input: String): Long? {
        val cleaned = input.trim().removePrefix("#")
        return when (cleaned.length) {
            6 -> cleaned.toLongOrNull(16)?.let { 0xFF000000L or it }
            8 -> cleaned.toLongOrNull(16)
            else -> null
        }
    }

    /**
     * Computes WCAG 2.1 contrast ratio (1.0 .. 21.0) between foreground and background colors.
     */
    fun computeContrastRatio(foregroundArgb: Long, backgroundArgb: Long): Float {
        val fg = Color(foregroundArgb)
        val bg = Color(backgroundArgb)
        val l1 = fg.luminance()
        val l2 = bg.luminance()
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return ((lighter + 0.05f) / (darker + 0.05f)).coerceIn(1.0f, 21.0f)
    }

    fun isLightColor(argb: Long): Boolean = Color(argb).luminance() > 0.36f

    fun auditContrast(foregroundArgb: Long, backgroundArgb: Long, minimumTarget: Float = 4.5f): ContrastAuditResult {
        val ratio = computeContrastRatio(foregroundArgb, backgroundArgb)
        val level = when {
            ratio >= 7.0f -> ContrastValidationLevel.AAA
            ratio >= 4.5f -> ContrastValidationLevel.AA
            ratio >= 3.0f -> ContrastValidationLevel.AA_LARGE
            else -> ContrastValidationLevel.FAIL
        }
        val warning = ratio < minimumTarget
        val summary = String.format("%.2f:1 (%s)", ratio, level.label)
        return ContrastAuditResult(
            ratio = ratio,
            level = level,
            isLowContrastWarning = warning,
            summary = summary
        )
    }

    /**
     * Adjusts a foreground color so it meets at least the target contrast against backgroundArgb.
     */
    fun ensureReadableForeground(
        foregroundArgb: Long,
        backgroundArgb: Long,
        minRatio: Float = 4.5f
    ): Long {
        if (computeContrastRatio(foregroundArgb, backgroundArgb) >= minRatio) {
            return foregroundArgb
        }
        return if (isLightColor(backgroundArgb)) 0xFF111827L else 0xFFFFFFFFL
    }

    /**
     * Preserves the chromatic hue of an accent/status color while darkening (on light surfaces)
     * or lightening (on dark surfaces) until it meets minRatio against cardArgb.
     */
    fun ensureContrastOnSurface(
        foregroundArgb: Long,
        surfaceArgb: Long,
        minRatio: Float = 3.5f
    ): Long {
        if (computeContrastRatio(foregroundArgb, surfaceArgb) >= minRatio) {
            return foregroundArgb
        }
        val target = if (isLightColor(surfaceArgb)) 0xFF0F172AL else 0xFFFFFFFFL
        for (step in 1..8) {
            val candidate = lerpArgb(foregroundArgb, target, step / 8f)
            if (computeContrastRatio(candidate, surfaceArgb) >= minRatio) {
                return candidate
            }
        }
        return target
    }

    /**
     * Blends two ARGB Long colors smoothly (fraction 0f..1f).
     */
    fun lerpArgb(startArgb: Long, endArgb: Long, fraction: Float): Long {
        val t = fraction.coerceIn(0f, 1f)
        val a1 = ((startArgb shr 24) and 0xFF).toInt()
        val r1 = ((startArgb shr 16) and 0xFF).toInt()
        val g1 = ((startArgb shr 8) and 0xFF).toInt()
        val b1 = (startArgb and 0xFF).toInt()

        val a2 = ((endArgb shr 24) and 0xFF).toInt()
        val r2 = ((endArgb shr 16) and 0xFF).toInt()
        val g2 = ((endArgb shr 8) and 0xFF).toInt()
        val b2 = (endArgb and 0xFF).toInt()

        val a = (a1 + (a2 - a1) * t).toInt().coerceIn(0, 255)
        val r = (r1 + (r2 - r1) * t).toInt().coerceIn(0, 255)
        val g = (g1 + (g2 - g1) * t).toInt().coerceIn(0, 255)
        val b = (b1 + (b2 - b1) * t).toInt().coerceIn(0, 255)
        return ((a.toLong() shl 24) or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong())
    }

    fun buildGradientBrush(
        type: GradientType,
        direction: GradientDirection,
        color1Argb: Long,
        color2Argb: Long,
        color3Argb: Long,
        intensity: Float,
        baseBackgroundArgb: Long
    ): Brush? {
        if (type == GradientType.NONE) return null
        val t = intensity.coerceIn(0.05f, 1.0f)
        val c1 = Color(lerpArgb(baseBackgroundArgb, color1Argb, t))
        val c2 = Color(lerpArgb(baseBackgroundArgb, color2Argb, t))
        val c3 = Color(lerpArgb(baseBackgroundArgb, color3Argb, t))
        val stops = if (type == GradientType.THREE_COLOR) listOf(c1, c2, c3) else listOf(c1, c2)

        return when (direction) {
            GradientDirection.VERTICAL -> Brush.verticalGradient(stops)
            GradientDirection.HORIZONTAL -> Brush.horizontalGradient(stops)
            GradientDirection.DIAGONAL_TL_BR -> Brush.linearGradient(
                colors = stops,
                start = Offset.Zero,
                end = Offset(1200f, 1800f)
            )
            GradientDirection.DIAGONAL_BL_TR -> Brush.linearGradient(
                colors = stops,
                start = Offset(0f, 1800f),
                end = Offset(1200f, 0f)
            )
            GradientDirection.RADIAL -> Brush.radialGradient(colors = stops, radius = 1400f)
        }
    }
}
