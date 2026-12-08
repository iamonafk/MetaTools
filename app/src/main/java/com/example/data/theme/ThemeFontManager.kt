package com.example.data.theme

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import android.util.LruCache
import androidx.compose.ui.text.font.FontFamily
import com.example.model.RegisteredFontEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Manages built-in styles, accessible /system/fonts discovery, and user-imported TTF/OTF fonts.
 * Uses bounded LruCache and validates binary headers + Typeface load before activation.
 */
object ThemeFontManager {

    private const val FONTS_DIR = "theme_fonts"
    private var maxFontEntries = 24

    @Volatile
    var lastFontLoadMs: Long = 0L
        private set

    @Volatile
    var lastFontError: String? = null
        private set

    private var fontCache: LruCache<String, FontFamily> = LruCache(maxFontEntries)

    val builtInFonts: List<RegisteredFontEntry> = listOf(
        RegisteredFontEntry("system_default", "System Default (Clean Sans)", "builtin:sans", true, "Sans", true),
        RegisteredFontEntry("system_serif", "Editorial Serif", "builtin:serif", true, "Serif", true),
        RegisteredFontEntry("system_monospace", "Developer Monospace", "builtin:mono", true, "Monospace", true),
        RegisteredFontEntry("system_cursive", "Expressive Cursive", "builtin:cursive", true, "Display", true)
    )

    @Synchronized
    fun updateCacheCapacity(maxEntries: Int) {
        val safe = maxEntries.coerceIn(8, 64)
        if (safe != maxFontEntries) {
            maxFontEntries = safe
            fontCache.evictAll()
            fontCache = LruCache(safe)
        }
    }

    fun cacheCount(): Int = fontCache.snapshot().size

    fun clearCache() {
        fontCache.evictAll()
    }

    /**
     * Discovers readable device system fonts cleanly without failing on restricted OEM directories.
     */
    suspend fun discoverDeviceFonts(): List<RegisteredFontEntry> = withContext(Dispatchers.IO) {
        val dir = File("/system/fonts")
        if (!dir.exists() || !dir.isDirectory || !dir.canRead()) {
            return@withContext builtInFonts
        }
        val files = runCatching {
            dir.listFiles { file ->
                file.isFile && file.canRead() &&
                    (file.name.endsWith(".ttf", true) || file.name.endsWith(".otf", true))
            }?.sortedBy { it.name.lowercase() }
        }.getOrNull().orEmpty()

        val discovered = files
            .filter { !it.name.contains("Emoji", ignoreCase = true) && !it.name.contains("Fallback", ignoreCase = true) }
            .take(45)
            .map { file ->
                val cleanName = file.nameWithoutExtension
                    .replace('-', ' ')
                    .replace('_', ' ')
                val category = when {
                    cleanName.contains("Mono", true) || cleanName.contains("Code", true) -> "Monospace"
                    cleanName.contains("Serif", true) -> "Serif"
                    else -> "Device"
                }
                RegisteredFontEntry(
                    id = "sys_${file.name}",
                    displayName = cleanName,
                    filePath = file.absolutePath,
                    isSystemFont = true,
                    familyCategory = category,
                    isValid = true
                )
            }
        builtInFonts + discovered
    }

    /**
     * Validates an external font stream (TTF/OTF magic bytes + Android Typeface load) and copies
     * into app-private storage so fonts persist cleanly across restarts.
     */
    suspend fun importFontFromUri(
        context: Context,
        uri: Uri,
        maxFileSizeMb: Int = 12
    ): Result<RegisteredFontEntry> = withContext(Dispatchers.IO) {
        runCatching {
            val rawName = queryName(context, uri) ?: "custom_font.ttf"
            val ext = rawName.substringAfterLast('.', "").lowercase()
            if (ext !in setOf("ttf", "otf")) {
                throw IllegalArgumentException("Only .ttf and .otf font files are supported")
            }

            val dir = File(context.filesDir, FONTS_DIR).apply { if (!exists()) mkdirs() }
            val destFile = File(dir, "font_${UUID.randomUUID().toString().take(8)}.$ext")
            val maxBytes = maxFileSizeMb.coerceIn(1, 30) * 1024L * 1024L
            var totalBytes = 0L

            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        totalBytes += read
                        if (totalBytes > maxBytes) {
                            throw IllegalArgumentException("Font exceeds ${maxFileSizeMb}MB safety limit")
                        }
                        output.write(buf, 0, read)
                    }
                }
            } ?: throw IllegalStateException("Could not open selected font file")

            if (!validateFontBinaryAndTypeface(destFile)) {
                destFile.delete()
                throw IllegalArgumentException("Corrupted or invalid TTF/OTF font file")
            }

            val cleanDisplay = rawName.substringBeforeLast('.')
                .replace('_', ' ')
                .replace('-', ' ')
                .trim()
                .ifBlank { "Custom Font" }

            RegisteredFontEntry(
                id = "custom_${UUID.randomUUID().toString().take(8)}",
                displayName = cleanDisplay,
                filePath = destFile.absolutePath,
                isSystemFont = false,
                familyCategory = if (ext == "otf") "OpenType" else "TrueType",
                isValid = true,
                addedAtMs = System.currentTimeMillis()
            )
        }.onFailure {
            lastFontError = it.message
        }
    }

    /**
     * Checks sfnt table header magic bytes AND constructs a Typeface to guarantee zero runtime crashes.
     */
    fun validateFontBinaryAndTypeface(file: File): Boolean {
        if (!file.exists() || file.length() < 12) return false
        val headerValid = runCatching {
            file.inputStream().use { stream ->
                val header = ByteArray(4)
                if (stream.read(header) < 4) return@use false
                val b0 = header[0].toInt() and 0xFF
                val b1 = header[1].toInt() and 0xFF
                val b2 = header[2].toInt() and 0xFF
                val b3 = header[3].toInt() and 0xFF
                val isTtf = (b0 == 0x00 && b1 == 0x01 && b2 == 0x00 && b3 == 0x00)
                val ascii = String(header, Charsets.US_ASCII)
                val isOtf = ascii == "OTTO" || ascii == "true" || ascii == "ttcf"
                isTtf || isOtf
            }
        }.getOrDefault(false)

        if (!headerValid) return false

        val tf = runCatching { Typeface.createFromFile(file) }.getOrNull() ?: return false
        return tf !== Typeface.DEFAULT
    }

    fun deleteImportedFontFile(context: Context, entry: RegisteredFontEntry) {
        if (entry.isSystemFont) return
        runCatching {
            val fontsRoot = File(context.filesDir, FONTS_DIR).canonicalPath
            val target = File(entry.filePath)
            if (target.canonicalPath.startsWith(fontsRoot) && target.exists()) {
                target.delete()
            }
            fontCache.remove(entry.id)
        }
    }

    /**
     * Resolves a font ID into a Compose FontFamily cleanly, with caching and safe fallback.
     */
    fun resolveFontFamily(
        fontId: String,
        importedFonts: List<RegisteredFontEntry>,
        deviceFonts: List<RegisteredFontEntry>
    ): FontFamily {
        when (fontId) {
            "system_default", "" -> return FontFamily.Default
            "system_serif" -> return FontFamily.Serif
            "system_monospace" -> return FontFamily.Monospace
            "system_cursive" -> return FontFamily.Cursive
        }

        fontCache.get(fontId)?.let { return it }

        val started = System.currentTimeMillis()
        val entry = importedFonts.firstOrNull { it.id == fontId }
            ?: deviceFonts.firstOrNull { it.id == fontId }
            ?: return FontFamily.Default

        if (entry.filePath.startsWith("builtin:")) {
            return when (entry.filePath) {
                "builtin:serif" -> FontFamily.Serif
                "builtin:mono" -> FontFamily.Monospace
                "builtin:cursive" -> FontFamily.Cursive
                else -> FontFamily.Default
            }
        }

        val resolved = runCatching {
            val file = File(entry.filePath)
            if (!file.exists() || !file.canRead()) {
                lastFontError = "Missing font file: ${entry.displayName}"
                return@runCatching FontFamily.Default
            }
            val tf = Typeface.createFromFile(file)
            FontFamily(tf)
        }.getOrElse { err ->
            lastFontError = err.message ?: "Failed loading font"
            FontFamily.Default
        }

        lastFontLoadMs = System.currentTimeMillis() - started
        if (resolved !== FontFamily.Default) {
            fontCache.put(fontId, resolved)
        }
        return resolved
    }

    private fun queryName(context: Context, uri: Uri): String? {
        if (uri.scheme == "content") {
            runCatching {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) return cursor.getString(idx)
                    }
                }
            }
        }
        return uri.path?.substringAfterLast('/')
    }
}
