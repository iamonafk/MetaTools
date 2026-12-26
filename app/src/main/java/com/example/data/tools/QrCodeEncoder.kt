package com.example.data.tools

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.abs

/**
 * Pure-Kotlin ISO/IEC 18004 QR Code encoder (Byte mode, Versions 1..10, ECC Levels L & M).
 * Zero external dependencies — produces genuinely scannable QR code matrices and PNG bitmaps offline.
 */
object QrCodeEncoder {

    enum class EccLevel(val formatBits: Int) {
        L(1), // ~7% recovery
        M(0)  // ~15% recovery
    }

    private data class VersionSpec(
        val version: Int,
        val totalDataCodewordsL: Int,
        val ecPerBlockL: Int,
        val blocksL: Int,
        val totalDataCodewordsM: Int,
        val ecPerBlockM: Int,
        val blocksM: Int,
        val alignCenters: IntArray
    )

    // Standard single-group / multi-group specs from ISO/IEC 18004 Table 9 (V1–V10)
    private val SPECS = listOf(
        VersionSpec(1, 19, 7, 1, 16, 10, 1, intArrayOf()),
        VersionSpec(2, 34, 10, 1, 28, 16, 1, intArrayOf(6, 18)),
        VersionSpec(3, 55, 15, 1, 44, 26, 1, intArrayOf(6, 22)),
        VersionSpec(4, 80, 20, 1, 64, 18, 2, intArrayOf(6, 26)),
        VersionSpec(5, 108, 26, 1, 86, 24, 2, intArrayOf(6, 30)),
        VersionSpec(6, 136, 18, 2, 108, 16, 4, intArrayOf(6, 34)),
        VersionSpec(7, 156, 20, 2, 124, 18, 4, intArrayOf(6, 22, 38)),
        VersionSpec(8, 194, 24, 2, 154, 22, 4, intArrayOf(6, 24, 42)),
        VersionSpec(9, 232, 30, 2, 182, 22, 5, intArrayOf(6, 26, 46)),
        VersionSpec(10, 274, 18, 4, 216, 26, 5, intArrayOf(6, 28, 50))
    )

    // Version info bits for V7..V10 (ISO/IEC 18004 Annex D)
    private val VERSION_INFO = mapOf(
        7 to 0x07C94,
        8 to 0x085BC,
        9 to 0x09A99,
        10 to 0x0A4D3
    )

    private val GF_EXP = IntArray(512)
    private val GF_LOG = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            GF_EXP[i] = x
            GF_LOG[x] = i
            x = x shl 1
            if (x and 0x100 != 0) x = x xor 0x11D
        }
        for (i in 255 until 512) GF_EXP[i] = GF_EXP[i - 255]
    }

    private fun gfMul(a: Int, b: Int): Int =
        if (a == 0 || b == 0) 0 else GF_EXP[GF_LOG[a] + GF_LOG[b]]

    private fun rsGeneratorPoly(ecLen: Int): IntArray {
        var poly = intArrayOf(1)
        for (i in 0 until ecLen) {
            val next = IntArray(poly.size + 1)
            val factor = GF_EXP[i]
            for (j in poly.indices) {
                next[j] = next[j] xor poly[j]
                next[j + 1] = next[j + 1] xor gfMul(poly[j], factor)
            }
            poly = next
        }
        return poly
    }

    private fun rsComputeEc(data: ByteArray, ecLen: Int): ByteArray {
        val gen = rsGeneratorPoly(ecLen)
        val result = IntArray(ecLen)
        for (b in data) {
            val factor = (b.toInt() and 0xFF) xor result[0]
            System.arraycopy(result, 1, result, 0, ecLen - 1)
            result[ecLen - 1] = 0
            for (j in 0 until ecLen) {
                result[j] = result[j] xor gfMul(gen[j + 1], factor)
            }
        }
        return ByteArray(ecLen) { result[it].toByte() }
    }

    data class QrMatrix(
        val version: Int,
        val size: Int,
        val modules: Array<BooleanArray>
    )

    fun encode(text: String, ecc: EccLevel = EccLevel.M): Result<QrMatrix> = runCatching {
        val payload = text.toByteArray(Charsets.UTF_8)
        require(payload.isNotEmpty()) { "Enter text or a URL to generate a QR code." }

        val spec = SPECS.firstOrNull { s ->
            val cap = if (ecc == EccLevel.L) s.totalDataCodewordsL else s.totalDataCodewordsM
            val lenBits = if (s.version <= 9) 8 else 16
            val totalBits = 4 + lenBits + payload.size * 8
            totalBits <= cap * 8
        } ?: error("Payload too long (${payload.size} bytes). Keep it under 270 bytes for QR Versions 1–10.")

        val dataCap = if (ecc == EccLevel.L) spec.totalDataCodewordsL else spec.totalDataCodewordsM
        val ecPerBlock = if (ecc == EccLevel.L) spec.ecPerBlockL else spec.ecPerBlockM
        val numBlocks = if (ecc == EccLevel.L) spec.blocksL else spec.blocksM

        val bits = BitBuffer()
        bits.append(0b0100, 4) // Byte mode
        val lenBits = if (spec.version <= 9) 8 else 16
        bits.append(payload.size, lenBits)
        for (b in payload) bits.append(b.toInt() and 0xFF, 8)

        // Terminator & padding
        val maxBits = dataCap * 8
        bits.append(0, minOf(4, maxBits - bits.length))
        while (bits.length % 8 != 0) bits.append(0, 1)
        val padBytes = intArrayOf(0xEC, 0x11)
        var padIdx = 0
        while (bits.length < maxBits) {
            bits.append(padBytes[padIdx % 2], 8)
            padIdx++
        }
        val dataBytes = bits.toBytes()

        // Split into blocks & interleave (handles uneven blocks for V8/V9/V10)
        val shortBlockLen = dataCap / numBlocks
        val numLongBlocks = dataCap % numBlocks
        val dataBlocks = ArrayList<ByteArray>(numBlocks)
        val ecBlocks = ArrayList<ByteArray>(numBlocks)
        var offset = 0
        for (b in 0 until numBlocks) {
            val len = shortBlockLen + if (b >= numBlocks - numLongBlocks) 1 else 0
            val block = dataBytes.copyOfRange(offset, offset + len)
            offset += len
            dataBlocks += block
            ecBlocks += rsComputeEc(block, ecPerBlock)
        }
        val finalStream = ArrayList<Byte>()
        val maxDataBlockLen = shortBlockLen + if (numLongBlocks > 0) 1 else 0
        for (i in 0 until maxDataBlockLen) {
            for (block in dataBlocks) {
                if (i < block.size) finalStream += block[i]
            }
        }
        for (i in 0 until ecPerBlock) {
            for (block in ecBlocks) finalStream += block[i]
        }

        val size = 17 + spec.version * 4
        val modules = Array(size) { BooleanArray(size) }
        val isFunc = Array(size) { BooleanArray(size) }

        drawFinder(modules, isFunc, 0, 0)
        drawFinder(modules, isFunc, size - 7, 0)
        drawFinder(modules, isFunc, 0, size - 7)

        // Timing patterns
        for (i in 8 until size - 8) {
            val v = i % 2 == 0
            setFunc(modules, isFunc, i, 6, v)
            setFunc(modules, isFunc, 6, i, v)
        }

        // Alignment patterns
        val centers = spec.alignCenters
        for (cy in centers) {
            for (cx in centers) {
                if ((cx <= 8 && cy <= 8) || (cx >= size - 9 && cy <= 8) || (cx <= 8 && cy >= size - 9)) continue
                drawAlignment(modules, isFunc, cx, cy)
            }
        }

        // Dark module
        setFunc(modules, isFunc, 8, 4 * spec.version + 9, true)

        // Reserve format info bits
        for (i in 0..8) {
            if (i != 6) {
                reserveFunc(isFunc, 8, i)
                reserveFunc(isFunc, i, 8)
            }
        }
        for (i in 0..7) {
            reserveFunc(isFunc, size - 1 - i, 8)
            reserveFunc(isFunc, 8, size - 1 - i)
        }
        // Version info (V7+)
        VERSION_INFO[spec.version]?.let { vInfo ->
            for (i in 0 until 18) {
                val bit = ((vInfo ushr i) and 1) != 0
                val a = size - 11 + (i % 3)
                val b = i / 3
                setFunc(modules, isFunc, a, b, bit)
                setFunc(modules, isFunc, b, a, bit)
            }
        }

        // Place data bits (zigzag right-to-left)
        val totalCodeBits = finalStream.size * 8
        var bitIdx = 0
        var right = size - 1
        while (right >= 1) {
            if (right == 6) right = 5
            for (vert in 0 until size) {
                for (j in 0..1) {
                    val x = right - j
                    val upward = ((right + 1) and 2) == 0
                    val y = if (upward) size - 1 - vert else vert
                    if (!isFunc[y][x] && bitIdx < totalCodeBits) {
                        val b = finalStream[bitIdx / 8].toInt() and 0xFF
                        modules[y][x] = ((b ushr (7 - (bitIdx % 8))) and 1) != 0
                        bitIdx++
                    }
                }
            }
            right -= 2
        }

        // Pick best mask (0..7) by penalty score
        var bestMask = 0
        var bestPenalty = Int.MAX_VALUE
        var bestModules: Array<BooleanArray>? = null
        for (mask in 0..7) {
            val candidate = Array(size) { r -> modules[r].clone() }
            for (y in 0 until size) {
                for (x in 0 until size) {
                    if (!isFunc[y][x] && maskCondition(mask, x, y)) {
                        candidate[y][x] = !candidate[y][x]
                    }
                }
            }
            drawFormatBits(candidate, size, ecc, mask)
            val p = penaltyScore(candidate, size)
            if (p < bestPenalty) {
                bestPenalty = p
                bestMask = mask
                bestModules = candidate
            }
        }
        QrMatrix(spec.version, size, bestModules ?: modules)
    }

    fun renderBitmap(matrix: QrMatrix, pixelSize: Int = 720, quietZoneModules: Int = 4, darkColor: Int = Color.BLACK, lightColor: Int = Color.WHITE): Bitmap {
        val totalModules = matrix.size + quietZoneModules * 2
        val scale = maxOf(1, pixelSize / totalModules)
        val dim = totalModules * scale
        val bmp = Bitmap.createBitmap(dim, dim, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(lightColor)
        val pixels = IntArray(dim * dim) { lightColor }
        for (y in 0 until matrix.size) {
            for (x in 0 until matrix.size) {
                if (matrix.modules[y][x]) {
                    val startX = (x + quietZoneModules) * scale
                    val startY = (y + quietZoneModules) * scale
                    for (dy in 0 until scale) {
                        val rowOffset = (startY + dy) * dim
                        for (dx in 0 until scale) {
                            pixels[rowOffset + startX + dx] = darkColor
                        }
                    }
                }
            }
        }
        bmp.setPixels(pixels, 0, dim, 0, 0, dim, dim)
        return bmp
    }

    private fun maskCondition(mask: Int, x: Int, y: Int): Boolean = when (mask) {
        0 -> (x + y) % 2 == 0
        1 -> y % 2 == 0
        2 -> x % 3 == 0
        3 -> (x + y) % 3 == 0
        4 -> (y / 2 + x / 3) % 2 == 0
        5 -> (x * y) % 2 + (x * y) % 3 == 0
        6 -> ((x * y) % 2 + (x * y) % 3) % 2 == 0
        else -> ((x + y) % 2 + (x * y) % 3) % 2 == 0
    }

    private fun drawFormatBits(m: Array<BooleanArray>, size: Int, ecc: EccLevel, mask: Int) {
        val data = (ecc.formatBits shl 3) or mask
        var rem = data
        for (i in 0 until 10) rem = (rem shl 1) xor (((rem ushr 9) and 1) * 0x537)
        val bits = ((data shl 10) or rem) xor 0x5412

        for (i in 0..5) m[i][8] = ((bits ushr i) and 1) != 0
        m[7][8] = ((bits ushr 6) and 1) != 0
        m[8][8] = ((bits ushr 7) and 1) != 0
        m[8][7] = ((bits ushr 8) and 1) != 0
        for (i in 9..14) m[8][14 - i] = ((bits ushr i) and 1) != 0

        for (i in 0..7) m[8][size - 1 - i] = ((bits ushr i) and 1) != 0
        for (i in 8..14) m[size - 15 + i][8] = ((bits ushr i) and 1) != 0
        m[size - 8][8] = true
    }

    private fun penaltyScore(m: Array<BooleanArray>, size: Int): Int {
        var score = 0
        var darkCount = 0
        for (y in 0 until size) {
            var runLen = 1
            var prev = m[y][0]
            if (prev) darkCount++
            for (x in 1 until size) {
                val cur = m[y][x]
                if (cur) darkCount++
                if (cur == prev) runLen++ else {
                    if (runLen >= 5) score += 3 + (runLen - 5)
                    prev = cur; runLen = 1
                }
            }
            if (runLen >= 5) score += 3 + (runLen - 5)
        }
        for (x in 0 until size) {
            var runLen = 1
            var prev = m[0][x]
            for (y in 1 until size) {
                val cur = m[y][x]
                if (cur == prev) runLen++ else {
                    if (runLen >= 5) score += 3 + (runLen - 5)
                    prev = cur; runLen = 1
                }
            }
            if (runLen >= 5) score += 3 + (runLen - 5)
        }
        val pct = darkCount * 100 / (size * size)
        score += (abs(pct - 50) / 5) * 10
        return score
    }

    private fun drawFinder(m: Array<BooleanArray>, f: Array<BooleanArray>, ox: Int, oy: Int) {
        for (dy in -1..7) {
            for (dx in -1..7) {
                val x = ox + dx
                val y = oy + dy
                if (x in m.indices && y in m.indices) {
                    val dark = dx in 0..6 && dy in 0..6 && (
                        dx == 0 || dx == 6 || dy == 0 || dy == 6 || (dx in 2..4 && dy in 2..4)
                        )
                    setFunc(m, f, x, y, dark)
                }
            }
        }
    }

    private fun drawAlignment(m: Array<BooleanArray>, f: Array<BooleanArray>, cx: Int, cy: Int) {
        for (dy in -2..2) {
            for (dx in -2..2) {
                val dark = abs(dx) == 2 || abs(dy) == 2 || (dx == 0 && dy == 0)
                setFunc(m, f, cx + dx, cy + dy, dark)
            }
        }
    }

    private fun setFunc(m: Array<BooleanArray>, f: Array<BooleanArray>, x: Int, y: Int, dark: Boolean) {
        m[y][x] = dark
        f[y][x] = true
    }

    private fun reserveFunc(f: Array<BooleanArray>, x: Int, y: Int) {
        f[y][x] = true
    }

    private class BitBuffer {
        private val bytes = ArrayList<Int>()
        var length = 0
            private set

        fun append(value: Int, bitCount: Int) {
            for (i in bitCount - 1 downTo 0) {
                val bit = (value ushr i) and 1
                if (length % 8 == 0) bytes += 0
                val idx = bytes.lastIndex
                bytes[idx] = bytes[idx] or (bit shl (7 - (length % 8)))
                length++
            }
        }

        fun toBytes(): ByteArray = ByteArray(bytes.size) { bytes[it].toByte() }
    }
}
