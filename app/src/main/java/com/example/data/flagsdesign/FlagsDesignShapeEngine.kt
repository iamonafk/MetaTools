package com.example.data.flagsdesign

import android.graphics.Matrix
import android.graphics.Path
import android.graphics.RectF
import com.example.model.FdCornerRadiusConfig
import com.example.model.FdMaskShape
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Generates crisp anti-aliased Android vector [Path] silhouettes for all 34 cutout/mask shapes.
 * Used identically for image clipping AND shape-hugging borders/glows/shadows so borders
 * always follow the real shape geometry rather than drawing an unrelated rectangle.
 */
object FlagsDesignShapeEngine {

    fun buildMaskPath(
        shape: FdMaskShape,
        rect: RectF,
        cornerRadius: FdCornerRadiusConfig,
        densityScale: Float,
        maskRotationDeg: Float = 0f
    ): Path {
        val w = rect.width().coerceAtLeast(1f)
        val h = rect.height().coerceAtLeast(1f)
        val cx = rect.centerX()
        val cy = rect.centerY()
        val minDim = min(w, h)
        val maxR = minDim / 2f

        val path = Path()
        when (shape) {
            FdMaskShape.SQUARE -> path.addRect(rect, Path.Direction.CW)
            FdMaskShape.ROUNDED_RECT -> {
                val radii = cornerRadius.effectiveRadii(maxR, densityScale)
                path.addRoundRect(rect, radii, Path.Direction.CW)
            }
            FdMaskShape.CIRCLE -> path.addCircle(cx, cy, maxR, Path.Direction.CW)
            FdMaskShape.OVAL -> path.addOval(rect, Path.Direction.CW)
            FdMaskShape.CAPSULE -> path.addRoundRect(rect, maxR, maxR, Path.Direction.CW)
            FdMaskShape.TRIANGLE -> addPolygon(path, cx, cy, minDim * 0.5f, 3, -90f, w / minDim, h / minDim)
            FdMaskShape.ROUNDED_TRIANGLE -> {
                addRoundedPolygon(path, cx, cy, minDim * 0.48f, 3, -90f, 0.18f, w / minDim, h / minDim)
            }
            FdMaskShape.DIAMOND -> {
                path.moveTo(cx, rect.top)
                path.lineTo(rect.right, cy)
                path.lineTo(cx, rect.bottom)
                path.lineTo(rect.left, cy)
                path.close()
            }
            FdMaskShape.ROUNDED_DIAMOND -> {
                addRoundedPolygon(path, cx, cy, minDim * 0.5f, 4, -90f, 0.18f, w / minDim, h / minDim)
            }
            FdMaskShape.PENTAGON -> addPolygon(path, cx, cy, minDim * 0.5f, 5, -90f, w / minDim, h / minDim)
            FdMaskShape.HEXAGON -> addPolygon(path, cx, cy, minDim * 0.5f, 6, -90f, w / minDim, h / minDim)
            FdMaskShape.OCTAGON -> addPolygon(path, cx, cy, minDim * 0.5f, 8, -22.5f, w / minDim, h / minDim)
            FdMaskShape.STAR -> addStar(path, cx, cy, minDim * 0.5f, minDim * 0.22f, 5, w / minDim, h / minDim)
            FdMaskShape.ROUNDED_STAR -> addStar(path, cx, cy, minDim * 0.49f, minDim * 0.29f, 5, w / minDim, h / minDim)
            FdMaskShape.BADGE -> addStar(path, cx, cy, minDim * 0.5f, minDim * 0.39f, 10, w / minDim, h / minDim)
            FdMaskShape.FLOWER -> addFlower(path, cx, cy, minDim * 0.5f, 6)
            FdMaskShape.HEART -> {
                path.moveTo(cx, rect.top + h * 0.88f)
                path.cubicTo(
                    rect.left + w * 0.04f, rect.top + h * 0.56f,
                    rect.left + w * 0.04f, rect.top + h * 0.08f,
                    cx, rect.top + h * 0.28f
                )
                path.cubicTo(
                    rect.right - w * 0.04f, rect.top + h * 0.08f,
                    rect.right - w * 0.04f, rect.top + h * 0.56f,
                    cx, rect.top + h * 0.88f
                )
                path.close()
            }
            FdMaskShape.CLOUD -> {
                path.addCircle(rect.left + w * 0.30f, rect.top + h * 0.58f, minDim * 0.22f, Path.Direction.CW)
                path.addCircle(rect.left + w * 0.46f, rect.top + h * 0.42f, minDim * 0.26f, Path.Direction.CW)
                path.addCircle(rect.left + w * 0.68f, rect.top + h * 0.49f, minDim * 0.23f, Path.Direction.CW)
                path.addRoundRect(
                    RectF(rect.left + w * 0.16f, rect.top + h * 0.50f, rect.right - w * 0.16f, rect.top + h * 0.80f),
                    minDim * 0.15f, minDim * 0.15f, Path.Direction.CW
                )
            }
            FdMaskShape.SHIELD -> {
                path.moveTo(cx, rect.top)
                path.lineTo(rect.right - w * 0.06f, rect.top + h * 0.14f)
                path.lineTo(rect.right - w * 0.06f, rect.top + h * 0.50f)
                path.cubicTo(
                    rect.right - w * 0.06f, rect.top + h * 0.78f,
                    cx + w * 0.20f, rect.top + h * 0.90f,
                    cx, rect.bottom
                )
                path.cubicTo(
                    cx - w * 0.20f, rect.top + h * 0.90f,
                    rect.left + w * 0.06f, rect.top + h * 0.78f,
                    rect.left + w * 0.06f, rect.top + h * 0.50f
                )
                path.lineTo(rect.left + w * 0.06f, rect.top + h * 0.14f)
                path.close()
            }
            FdMaskShape.SPEECH_BUBBLE -> {
                val r = minDim * 0.16f
                val bodyBottom = rect.bottom - h * 0.16f
                path.moveTo(rect.left + r, rect.top)
                path.lineTo(rect.right - r, rect.top)
                path.quadTo(rect.right, rect.top, rect.right, rect.top + r)
                path.lineTo(rect.right, bodyBottom - r)
                path.quadTo(rect.right, bodyBottom, rect.right - r, bodyBottom)
                path.lineTo(rect.left + w * 0.36f, bodyBottom)
                path.lineTo(rect.left + w * 0.20f, rect.bottom)
                path.lineTo(rect.left + w * 0.24f, bodyBottom)
                path.lineTo(rect.left + r, bodyBottom)
                path.quadTo(rect.left, bodyBottom, rect.left, bodyBottom - r)
                path.lineTo(rect.left, rect.top + r)
                path.quadTo(rect.left, rect.top, rect.left + r, rect.top)
                path.close()
            }
            FdMaskShape.RIBBON -> {
                val notch = w * 0.10f
                path.moveTo(rect.left, rect.top + h * 0.15f)
                path.lineTo(rect.right, rect.top + h * 0.15f)
                path.lineTo(rect.right - notch, cy)
                path.lineTo(rect.right, rect.bottom - h * 0.15f)
                path.lineTo(rect.left, rect.bottom - h * 0.15f)
                path.lineTo(rect.left + notch, cy)
                path.close()
            }
            FdMaskShape.TICKET -> {
                val cut = minDim * 0.12f
                val r = minDim * 0.08f
                path.addRoundRect(rect, r, r, Path.Direction.CW)
                val leftCut = Path().apply { addCircle(rect.left, cy, cut, Path.Direction.CW) }
                val rightCut = Path().apply { addCircle(rect.right, cy, cut, Path.Direction.CW) }
                path.op(leftCut, Path.Op.DIFFERENCE)
                path.op(rightCut, Path.Op.DIFFERENCE)
            }
            FdMaskShape.ARCH -> {
                val archR = w / 2f
                val archTop = rect.top + min(archR, h * 0.5f)
                path.moveTo(rect.left, rect.bottom)
                path.lineTo(rect.left, archTop)
                path.arcTo(RectF(rect.left, rect.top, rect.right, rect.top + min(w, h)), 180f, 180f, false)
                path.lineTo(rect.right, rect.bottom)
                path.close()
            }
            FdMaskShape.CROSS -> {
                val t = 0.34f
                val l1 = rect.left + w * t
                val r1 = rect.right - w * t
                val t1 = rect.top + h * t
                val b1 = rect.bottom - h * t
                path.moveTo(l1, rect.top)
                path.lineTo(r1, rect.top)
                path.lineTo(r1, t1)
                path.lineTo(rect.right, t1)
                path.lineTo(rect.right, b1)
                path.lineTo(r1, b1)
                path.lineTo(r1, rect.bottom)
                path.lineTo(l1, rect.bottom)
                path.lineTo(l1, b1)
                path.lineTo(rect.left, b1)
                path.lineTo(rect.left, t1)
                path.lineTo(l1, t1)
                path.close()
            }
            FdMaskShape.BLOB -> addBlob(path, cx, cy, w * 0.48f, h * 0.48f, seed = 0.35f)
            FdMaskShape.ORGANIC -> addBlob(path, cx, cy, w * 0.47f, h * 0.47f, seed = 1.2f)
            FdMaskShape.WAVE -> {
                path.moveTo(rect.left, rect.top + h * 0.14f)
                path.cubicTo(
                    rect.left + w * 0.32f, rect.top - h * 0.04f,
                    rect.left + w * 0.68f, rect.top + h * 0.28f,
                    rect.right, rect.top + h * 0.10f
                )
                path.lineTo(rect.right, rect.bottom - h * 0.14f)
                path.cubicTo(
                    rect.left + w * 0.68f, rect.bottom + h * 0.04f,
                    rect.left + w * 0.32f, rect.bottom - h * 0.28f,
                    rect.left, rect.bottom - h * 0.10f
                )
                path.close()
            }
            FdMaskShape.SLANTED_RECT -> {
                val skew = h * 0.12f
                path.moveTo(rect.left, rect.top + skew)
                path.lineTo(rect.right, rect.top)
                path.lineTo(rect.right, rect.bottom - skew)
                path.lineTo(rect.left, rect.bottom)
                path.close()
            }
            FdMaskShape.PARALLELOGRAM -> {
                val offset = w * 0.15f
                path.moveTo(rect.left + offset, rect.top)
                path.lineTo(rect.right, rect.top)
                path.lineTo(rect.right - offset, rect.bottom)
                path.lineTo(rect.left, rect.bottom)
                path.close()
            }
            FdMaskShape.TRAPEZOID -> {
                val inset = w * 0.14f
                path.moveTo(rect.left + inset, rect.top)
                path.lineTo(rect.right - inset, rect.top)
                path.lineTo(rect.right, rect.bottom)
                path.lineTo(rect.left, rect.bottom)
                path.close()
            }
            FdMaskShape.CIRCLE_FRAME -> {
                path.addCircle(cx, cy, maxR, Path.Direction.CW)
                val inner = Path().apply { addCircle(cx, cy, maxR * 0.72f, Path.Direction.CW) }
                path.op(inner, Path.Op.DIFFERENCE)
            }
            FdMaskShape.RING -> {
                path.addCircle(cx, cy, maxR, Path.Direction.CW)
                val inner = Path().apply { addCircle(cx, cy, maxR * 0.56f, Path.Direction.CW) }
                path.op(inner, Path.Op.DIFFERENCE)
            }
            FdMaskShape.HALF_CIRCLE -> {
                val oval = RectF(cx - maxR, rect.top, cx + maxR, rect.top + maxR * 2f)
                path.arcTo(oval, 180f, 180f, true)
                path.close()
            }
            FdMaskShape.QUARTER_CIRCLE -> {
                val oval = RectF(rect.left, rect.top, rect.left + w * 2f, rect.top + h * 2f)
                path.moveTo(rect.right, rect.bottom)
                path.lineTo(rect.left, rect.bottom)
                path.lineTo(rect.left, rect.top)
                path.arcTo(oval, 180f, 90f, false)
                path.close()
            }
        }

        if (maskRotationDeg != 0f) {
            val m = Matrix()
            m.postRotate(maskRotationDeg, cx, cy)
            path.transform(m)
        }
        return path
    }

    private fun addPolygon(
        path: Path, cx: Float, cy: Float, radius: Float,
        sides: Int, startDeg: Float, sx: Float, sy: Float
    ) {
        val step = (2.0 * PI) / sides
        val start = Math.toRadians(startDeg.toDouble())
        for (i in 0 until sides) {
            val angle = start + i * step
            val px = cx + (radius * cos(angle)).toFloat() * sx
            val py = cy + (radius * sin(angle)).toFloat() * sy
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
    }

    private fun addRoundedPolygon(
        path: Path, cx: Float, cy: Float, radius: Float,
        sides: Int, startDeg: Float, roundFactor: Float, sx: Float, sy: Float
    ) {
        val pts = Array(sides) { i ->
            val a = Math.toRadians(startDeg.toDouble()) + i * (2.0 * PI / sides)
            Pair(cx + (radius * cos(a)).toFloat() * sx, cy + (radius * sin(a)).toFloat() * sy)
        }
        for (i in 0 until sides) {
            val prev = pts[(i - 1 + sides) % sides]
            val curr = pts[i]
            val next = pts[(i + 1) % sides]
            val ax = curr.first + (prev.first - curr.first) * roundFactor
            val ay = curr.second + (prev.second - curr.second) * roundFactor
            val bx = curr.first + (next.first - curr.first) * roundFactor
            val by = curr.second + (next.second - curr.second) * roundFactor
            if (i == 0) path.moveTo(ax, ay) else path.lineTo(ax, ay)
            path.quadTo(curr.first, curr.second, bx, by)
        }
        path.close()
    }

    private fun addStar(
        path: Path, cx: Float, cy: Float, outerR: Float, innerR: Float,
        points: Int, sx: Float, sy: Float
    ) {
        val total = points * 2
        val step = PI / points
        val start = -PI / 2.0
        for (i in 0 until total) {
            val r = if (i % 2 == 0) outerR else innerR
            val a = start + i * step
            val px = cx + (r * cos(a)).toFloat() * sx
            val py = cy + (r * sin(a)).toFloat() * sy
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
    }

    private fun addFlower(path: Path, cx: Float, cy: Float, r: Float, petals: Int) {
        val steps = 72
        for (i in 0..steps) {
            val a = (2.0 * PI * i) / steps
            val wave = 0.72 + 0.28 * cos(petals * a)
            val px = cx + (r * wave * cos(a)).toFloat()
            val py = cy + (r * wave * sin(a)).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
    }

    private fun addBlob(path: Path, cx: Float, cy: Float, rx: Float, ry: Float, seed: Float) {
        val steps = 64
        for (i in 0..steps) {
            val a = (2.0 * PI * i) / steps
            val mod = 0.86 + 0.14 * sin(3.0 * a + seed) + 0.08 * cos(5.0 * a - seed)
            val px = cx + (rx * mod * cos(a)).toFloat()
            val py = cy + (ry * mod * sin(a)).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
    }
}
