package com.example.data.pdfdoc

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import com.example.model.DocBookmark
import com.example.model.DocFileRecord
import com.example.model.DocTemplateItem
import com.example.model.PdfDocStudioPrefs
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Offline on-device OCR (ML Kit Latin text recognition), Document Scanner image enhancement,
 * and local atomic JSON storage for the PDF & Document Tools ecosystem.
 */
object PdfOcrEngine {

    /**
     * Runs bundled on-device ML Kit Latin OCR completely offline (zero cloud upload).
     * Note: Bundled model covers Latin-script languages; non-Latin scripts require additional ML Kit models.
     */
    suspend fun recognizeTextFromBitmap(bitmap: Bitmap): Result<String> = runCatching {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            suspendCancellableCoroutine { cont ->
                val image = InputImage.fromBitmap(bitmap, 0)
                recognizer.process(image)
                    .addOnSuccessListener { result ->
                        if (cont.isActive) cont.resume(result.text.orEmpty())
                    }
                    .addOnFailureListener { e ->
                        if (cont.isActive) cont.resumeWithException(e)
                    }
            }
        } finally {
            runCatching { recognizer.close() }
        }
    }

    /**
     * Applies Document Scanner enhancement filter: "ORIGINAL", "ENHANCED", or "BW".
     */
    fun enhanceScannedPage(src: Bitmap, mode: String, contrast: Float = 1.25f): Bitmap {
        if (mode == "ORIGINAL") return src.copy(Bitmap.Config.ARGB_8888, false)
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val c = contrast.coerceIn(0.8f, 2.2f)
        val t = (-0.5f * c + 0.5f) * 255f
        val matrix = ColorMatrix()
        if (mode == "BW") {
            matrix.setSaturation(0f)
            val boost = ColorMatrix(floatArrayOf(
                c * 1.15f, 0f, 0f, 0f, t + 12f,
                0f, c * 1.15f, 0f, 0f, t + 12f,
                0f, 0f, c * 1.15f, 0f, t + 12f,
                0f, 0f, 0f, 1f, 0f
            ))
            matrix.postConcat(boost)
        } else {
            val boost = ColorMatrix(floatArrayOf(
                c, 0f, 0f, 0f, t + 8f,
                0f, c, 0f, 0f, t + 8f,
                0f, 0f, c, 0f, t + 8f,
                0f, 0f, 0f, 1f, 0f
            ))
            matrix.set(boost)
        }
        canvas.drawBitmap(src, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(matrix)
        })
        return out
    }

    fun sha256Short(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.take(6).joinToString("") { "%02x".format(it) }
    }
}

class PdfDocStore(context: Context) {

    private val dir = File(context.filesDir, "pdf_doc_studio").apply { mkdirs() }
    private val prefsFile = File(dir, "studio_prefs.json")
    private val draftFile = File(dir, "workspace_draft.json")

    private fun writeAtomic(file: File, content: String) {
        if (!dir.exists()) dir.mkdirs()
        val tmp = File(dir, "${file.name}.tmp")
        tmp.writeText(content, Charsets.UTF_8)
        if (!tmp.renameTo(file)) {
            file.writeText(content, Charsets.UTF_8)
            tmp.delete()
        }
    }

    fun loadPrefs(): PdfDocStudioPrefs {
        val raw = runCatching { if (prefsFile.exists()) prefsFile.readText(Charsets.UTF_8) else null }.getOrNull()
            ?: return PdfDocStudioPrefs()
        return runCatching {
            val o = JSONObject(raw)
            val favs = jsonToStringList(o.optJSONArray("favoriteToolKeys")).toSet()
            val recTools = jsonToStringList(o.optJSONArray("recentToolKeys"))
            val opHist = jsonToStringList(o.optJSONArray("operationHistory"))
            val files = o.optJSONArray("recentFiles")?.let { arr ->
                (0 until arr.length()).mapNotNull { i ->
                    val fo = arr.optJSONObject(i) ?: return@mapNotNull null
                    DocFileRecord(
                        uriString = fo.optString("uriString"),
                        name = fo.optString("name"),
                        mimeType = fo.optString("mimeType"),
                        sizeBytes = fo.optLong("sizeBytes", 0L),
                        sha256Short = fo.optString("sha256Short"),
                        isFavorite = fo.optBoolean("isFavorite", false),
                        lastOpenedMs = fo.optLong("lastOpenedMs", 0L),
                        lastPage = fo.optInt("lastPage", 0)
                    )
                }
            } ?: emptyList()
            val bms = o.optJSONArray("bookmarks")?.let { arr ->
                (0 until arr.length()).mapNotNull { i ->
                    val bo = arr.optJSONObject(i) ?: return@mapNotNull null
                    DocBookmark(
                        id = bo.optString("id"),
                        uriString = bo.optString("uriString"),
                        docName = bo.optString("docName"),
                        pageIndex = bo.optInt("pageIndex", 0),
                        label = bo.optString("label"),
                        createdAtMs = bo.optLong("createdAtMs", 0L)
                    )
                }
            } ?: emptyList()
            val tpls = o.optJSONArray("customTemplates")?.let { arr ->
                (0 until arr.length()).mapNotNull { i ->
                    val to = arr.optJSONObject(i) ?: return@mapNotNull null
                    DocTemplateItem(
                        id = to.optString("id"),
                        name = to.optString("name"),
                        category = to.optString("category"),
                        body = to.optString("body"),
                        isBuiltIn = false,
                        updatedAtMs = to.optLong("updatedAtMs", 0L)
                    )
                }
            } ?: emptyList()
            PdfDocStudioPrefs(favs, recTools, files, bms, tpls, opHist)
        }.getOrDefault(PdfDocStudioPrefs())
    }

    fun savePrefs(prefs: PdfDocStudioPrefs) {
        val o = JSONObject().apply {
            put("favoriteToolKeys", JSONArray(prefs.favoriteToolKeys.toList()))
            put("recentToolKeys", JSONArray(prefs.recentToolKeys.take(20)))
            put("operationHistory", JSONArray(prefs.operationHistory.take(60)))
            put("recentFiles", JSONArray().apply {
                prefs.recentFiles.take(40).forEach { f ->
                    put(JSONObject().apply {
                        put("uriString", f.uriString)
                        put("name", f.name)
                        put("mimeType", f.mimeType)
                        put("sizeBytes", f.sizeBytes)
                        put("sha256Short", f.sha256Short)
                        put("isFavorite", f.isFavorite)
                        put("lastOpenedMs", f.lastOpenedMs)
                        put("lastPage", f.lastPage)
                    })
                }
            })
            put("bookmarks", JSONArray().apply {
                prefs.bookmarks.take(100).forEach { b ->
                    put(JSONObject().apply {
                        put("id", b.id)
                        put("uriString", b.uriString)
                        put("docName", b.docName)
                        put("pageIndex", b.pageIndex)
                        put("label", b.label)
                        put("createdAtMs", b.createdAtMs)
                    })
                }
            })
            put("customTemplates", JSONArray().apply {
                prefs.customTemplates.forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("name", t.name)
                        put("category", t.category)
                        put("body", t.body)
                        put("updatedAtMs", t.updatedAtMs)
                    })
                }
            })
        }
        writeAtomic(prefsFile, o.toString())
    }

    fun saveDraft(key: String, title: String, content: String) {
        val root = loadAllDrafts().toMutableMap()
        root[key] = title to content
        val obj = JSONObject()
        root.forEach { (k, v) ->
            obj.put(k, JSONObject().apply {
                put("title", v.first)
                put("content", v.second)
            })
        }
        writeAtomic(draftFile, obj.toString())
    }

    fun loadDraft(key: String): Pair<String, String>? = loadAllDrafts()[key]

    private fun loadAllDrafts(): Map<String, Pair<String, String>> {
        val raw = runCatching { if (draftFile.exists()) draftFile.readText(Charsets.UTF_8) else null }.getOrNull()
            ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                obj.keys().forEach { k ->
                    val sub = obj.optJSONObject(k)
                    if (sub != null) put(k, sub.optString("title") to sub.optString("content"))
                }
            }
        }.getOrDefault(emptyMap())
    }

    fun recordToolOpened(context: Context, toolKey: String) {
        val cur = loadPrefs()
        val rec = (listOf(toolKey) + cur.recentToolKeys.filterNot { it == toolKey }).take(15)
        savePrefs(cur.copy(recentToolKeys = rec))
    }

    fun toggleFavoriteTool(toolKey: String): PdfDocStudioPrefs {
        val cur = loadPrefs()
        val next = if (toolKey in cur.favoriteToolKeys) cur.favoriteToolKeys - toolKey else cur.favoriteToolKeys + toolKey
        return cur.copy(favoriteToolKeys = next).also { savePrefs(it) }
    }

    fun recordOperation(entry: String) {
        val cur = loadPrefs()
        savePrefs(cur.copy(operationHistory = (listOf(entry) + cur.operationHistory).take(60)))
    }

    private fun jsonToStringList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val s = arr.optString(i)
                if (s.isNotEmpty()) add(s)
            }
        }
    }
}
