package com.example.data.qr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * On-device QR decoding helpers (camera Y-plane + gallery/cropped bitmaps)
 * powered by ZXing Core — zero external browser or Play Services dependency.
 */
object QrDecoder {

    private val decodeHints = mapOf(
        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
        DecodeHintType.CHARACTER_SET to "UTF-8",
        DecodeHintType.TRY_HARDER to true
    )

    fun decodeBitmap(bitmap: Bitmap): String? {
        val maxSide = 1400
        val scaled = if (bitmap.width > maxSide || bitmap.height > maxSide) {
            val ratio = maxSide.toFloat() / maxOf(bitmap.width, bitmap.height)
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * ratio).toInt().coerceAtLeast(1),
                (bitmap.height * ratio).toInt().coerceAtLeast(1),
                true
            )
        } else bitmap

        return try {
            val w = scaled.width
            val h = scaled.height
            val pixels = IntArray(w * h)
            scaled.getPixels(pixels, 0, w, 0, 0, w, h)
            val source = RGBLuminanceSource(w, h, pixels)
            val reader = MultiFormatReader().apply { setHints(decodeHints) }
            runCatching { reader.decode(BinaryBitmap(HybridBinarizer(source))).text }.getOrNull()
        } finally {
            if (scaled !== bitmap) scaled.recycle()
        }
    }

    fun decodeYPlane(
        yData: ByteArray,
        width: Int,
        height: Int,
        rowStride: Int
    ): String? {
        val clean = if (rowStride == width) {
            yData
        } else {
            ByteArray(width * height).also { out ->
                for (row in 0 until height) {
                    System.arraycopy(yData, row * rowStride, out, row * width, width)
                }
            }
        }
        val source = PlanarYUVLuminanceSource(clean, width, height, 0, 0, width, height, false)
        val reader = MultiFormatReader().apply { setHints(decodeHints) }
        return runCatching { reader.decode(BinaryBitmap(HybridBinarizer(source))).text }.getOrNull()
    }

    fun loadBitmapFromUri(context: Context, uri: Uri, maxDim: Int = 1600): Bitmap? = runCatching {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        var sample = 1
        while (opts.outWidth / sample > maxDim || opts.outHeight / sample > maxDim) sample *= 2
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
    }.getOrNull()
}

data class QrHistoryEntry(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val label: String,
    val eccName: String,
    val segmentCount: Int,
    val isFavorite: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class QrScanRecord(
    val id: String = UUID.randomUUID().toString(),
    val raw: String,
    val kindLabel: String,
    val title: String,
    val isFavorite: Boolean = false,
    val scannedAtMs: Long = System.currentTimeMillis()
)

data class QrStylePreset(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val darkColor: Int,
    val lightColor: Int,
    val transparentBg: Boolean,
    val eccName: String,
    val quietZone: Int,
    val borderPx: Int
)

/**
 * Separated local JSON store for QR Generator history, presets, favorites,
 * scan history, and resumable incomplete Multi-QR scan sessions.
 */
class QrStudioStore(context: Context) {

    private val dir = File(context.filesDir, "qr_studio").apply { mkdirs() }
    private val genHistoryFile = File(dir, "gen_history.json")
    private val scanHistoryFile = File(dir, "scan_history.json")
    private val presetsFile = File(dir, "style_presets.json")
    private val sessionsFile = File(dir, "multi_qr_sessions.json")

    private fun writeAtomic(file: File, content: String) {
        if (!dir.exists()) dir.mkdirs()
        val tmp = File(dir, "${file.name}.tmp")
        tmp.writeText(content, Charsets.UTF_8)
        if (!tmp.renameTo(file)) {
            file.writeText(content, Charsets.UTF_8)
            tmp.delete()
        }
    }

    private fun readSafe(file: File): String? =
        runCatching { if (file.exists()) file.readText(Charsets.UTF_8) else null }.getOrNull()

    fun loadGenHistory(): List<QrHistoryEntry> {
        val raw = readSafe(genHistoryFile) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                QrHistoryEntry(
                    id = o.optString("id"),
                    text = o.optString("text"),
                    label = o.optString("label"),
                    eccName = o.optString("eccName", "M"),
                    segmentCount = o.optInt("segmentCount", 1),
                    isFavorite = o.optBoolean("isFavorite", false),
                    createdAtMs = o.optLong("createdAtMs", 0L)
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveGenHistory(items: List<QrHistoryEntry>) {
        val arr = JSONArray()
        items.take(100).forEach { e ->
            arr.put(JSONObject().apply {
                put("id", e.id)
                put("text", e.text)
                put("label", e.label)
                put("eccName", e.eccName)
                put("segmentCount", e.segmentCount)
                put("isFavorite", e.isFavorite)
                put("createdAtMs", e.createdAtMs)
            })
        }
        writeAtomic(genHistoryFile, arr.toString())
    }

    fun loadScanHistory(): List<QrScanRecord> {
        val raw = readSafe(scanHistoryFile) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                QrScanRecord(
                    id = o.optString("id"),
                    raw = o.optString("raw"),
                    kindLabel = o.optString("kindLabel"),
                    title = o.optString("title"),
                    isFavorite = o.optBoolean("isFavorite", false),
                    scannedAtMs = o.optLong("scannedAtMs", 0L)
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveScanHistory(items: List<QrScanRecord>) {
        val arr = JSONArray()
        items.take(150).forEach { e ->
            arr.put(JSONObject().apply {
                put("id", e.id)
                put("raw", e.raw)
                put("kindLabel", e.kindLabel)
                put("title", e.title)
                put("isFavorite", e.isFavorite)
                put("scannedAtMs", e.scannedAtMs)
            })
        }
        writeAtomic(scanHistoryFile, arr.toString())
    }

    fun loadPresets(): List<QrStylePreset> {
        val raw = readSafe(presetsFile) ?: return defaultPresets()
        return runCatching {
            val arr = JSONArray(raw)
            val list = (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                QrStylePreset(
                    id = o.optString("id"),
                    name = o.optString("name"),
                    darkColor = o.optInt("darkColor", android.graphics.Color.BLACK),
                    lightColor = o.optInt("lightColor", android.graphics.Color.WHITE),
                    transparentBg = o.optBoolean("transparentBg", false),
                    eccName = o.optString("eccName", "M"),
                    quietZone = o.optInt("quietZone", 4),
                    borderPx = o.optInt("borderPx", 0)
                )
            }
            if (list.isEmpty()) defaultPresets() else list
        }.getOrDefault(defaultPresets())
    }

    fun savePresets(items: List<QrStylePreset>) {
        val arr = JSONArray()
        items.forEach { p ->
            arr.put(JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("darkColor", p.darkColor)
                put("lightColor", p.lightColor)
                put("transparentBg", p.transparentBg)
                put("eccName", p.eccName)
                put("quietZone", p.quietZone)
                put("borderPx", p.borderPx)
            })
        }
        writeAtomic(presetsFile, arr.toString())
    }

    fun loadIncompleteSessions(): List<MultiQrEngine.MultiQrSession> {
        val raw = readSafe(sessionsFile) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val frames = o.optJSONArray("frames") ?: JSONArray()
                val chunks = mutableMapOf<Int, MultiQrEngine.MultiQrSegment>()
                for (j in 0 until frames.length()) {
                    val seg = MultiQrEngine.tryParseMultiQrFrame(frames.optString(j)) ?: continue
                    chunks[seg.index] = seg
                }
                val mode = if (o.optString("mode") == "Z") MultiQrEngine.CompressionChoice.GZIP else MultiQrEngine.CompressionChoice.RAW
                MultiQrEngine.MultiQrSession(
                    docId = o.optString("docId"),
                    total = o.optInt("total", 0),
                    mode = mode,
                    fullSha8 = o.optString("fullSha8"),
                    receivedChunks = chunks,
                    createdAtMs = o.optLong("createdAtMs", 0L)
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveIncompleteSessions(sessions: List<MultiQrEngine.MultiQrSession>) {
        val arr = JSONArray()
        sessions.filter { !it.isComplete }.take(15).forEach { s ->
            arr.put(JSONObject().apply {
                put("docId", s.docId)
                put("total", s.total)
                put("mode", s.mode.code)
                put("fullSha8", s.fullSha8)
                put("createdAtMs", s.createdAtMs)
                put("frames", JSONArray(s.receivedChunks.values.map { it.encodedFrame }))
            })
        }
        writeAtomic(sessionsFile, arr.toString())
    }

    private fun defaultPresets(): List<QrStylePreset> = listOf(
        QrStylePreset("p_classic", "Classic", android.graphics.Color.BLACK, android.graphics.Color.WHITE, false, "M", 4, 0),
        QrStylePreset("p_high_res", "Print High-ECC", android.graphics.Color.BLACK, android.graphics.Color.WHITE, false, "H", 4, 10),
        QrStylePreset("p_teal", "Meta Teal", android.graphics.Color.parseColor("#0F766E"), android.graphics.Color.WHITE, false, "Q", 4, 6),
        QrStylePreset("p_dark", "Inverted Dark", android.graphics.Color.WHITE, android.graphics.Color.parseColor("#0A0A0A"), false, "M", 4, 8),
        QrStylePreset("p_trans", "Transparent", android.graphics.Color.BLACK, android.graphics.Color.WHITE, true, "H", 2, 0)
    )
}
