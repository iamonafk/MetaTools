package com.example.data.filemanager

import android.content.Context
import android.net.Uri
import com.example.model.FmCrossToolAction
import com.example.model.FmItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.concurrent.atomic.AtomicLong

/**
 * Shared payload delivered from File Manager or Android Open With intents directly into
 * the destination MetaTools tool without forcing the user to pick the file a second time.
 */
data class PendingToolFilePayload(
    val requestId: Long,
    val action: FmCrossToolAction,
    val uri: Uri,
    val filePath: String? = null,
    val displayName: String,
    val mimeType: String,
    val initialMode: String? = null,
    val isReadOnly: Boolean = true
)

/**
 * Centralized file-to-tool router and explicit per-extension default-viewer preferences.
 * Preserves original files and avoids unnecessary file duplication.
 */
object MetaToolsFileRouter {

    private val seq = AtomicLong(0L)
    private val _pending = MutableStateFlow<PendingToolFilePayload?>(null)
    val pendingPayload: StateFlow<PendingToolFilePayload?> = _pending.asStateFlow()

    private const val PREFS_NAME = "metatools_file_router_prefs"
    private const val KEY_DEFAULT_PREFIX = "default_ext_"

    fun dispatchFromFmItem(
        context: Context,
        action: FmCrossToolAction,
        item: FmItem,
        initialMode: String? = null
    ): Result<PendingToolFilePayload> = runCatching {
        val uri = FileManagerStorageEngine.getShareableUri(context, item).getOrElse {
            if (item.isSafUri) Uri.parse(item.pathOrUri)
            else Uri.fromFile(File(item.pathOrUri))
        }
        val payload = PendingToolFilePayload(
            requestId = seq.incrementAndGet(),
            action = action,
            uri = uri,
            filePath = if (!item.isSafUri) item.pathOrUri else null,
            displayName = item.name,
            mimeType = item.mimeType,
            initialMode = initialMode,
            isReadOnly = !item.isWritable
        )
        _pending.value = payload
        payload
    }

    fun dispatchExternalUri(
        action: FmCrossToolAction,
        uri: Uri,
        displayName: String,
        mimeType: String,
        filePath: String? = null,
        initialMode: String? = null
    ): PendingToolFilePayload {
        val payload = PendingToolFilePayload(
            requestId = seq.incrementAndGet(),
            action = action,
            uri = uri,
            filePath = filePath,
            displayName = displayName,
            mimeType = mimeType,
            initialMode = initialMode,
            isReadOnly = true
        )
        _pending.value = payload
        return payload
    }

    fun consume(requestId: Long): PendingToolFilePayload? {
        val current = _pending.value ?: return null
        if (current.requestId != requestId) return null
        _pending.value = null
        return current
    }

    fun clear() {
        _pending.value = null
    }

    fun readTextSafe(context: Context, payload: PendingToolFilePayload, maxBytes: Int = 8 * 1024 * 1024): Result<String> =
        runCatching {
            val localFile = payload.filePath?.let(::File)?.takeIf { it.exists() && it.canRead() }
            if (localFile != null) {
                require(localFile.length() <= maxBytes) {
                    "File exceeds safe in-memory text limit (${FileManagerFormatIntelligence.formatBytes(maxBytes.toLong())})."
                }
                return@runCatching localFile.readText(Charsets.UTF_8)
            }
            val stream = context.contentResolver.openInputStream(payload.uri)
                ?: error("Cannot open file stream. Access permission may have expired.")
            stream.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(64 * 1024)
                var total = 0
                while (true) {
                    val r = input.read(buf)
                    if (r <= 0) break
                    total += r
                    if (total > maxBytes) {
                        error("File exceeds safe in-memory text limit (${FileManagerFormatIntelligence.formatBytes(maxBytes.toLong())}).")
                    }
                    out.write(buf, 0, r)
                }
                out.toString(Charsets.UTF_8.name())
            }
        }

    // --- Explicit Default Viewer Preference per extension ---

    fun getDefaultAction(context: Context, extension: String): FmCrossToolAction? {
        val ext = extension.trim().trimStart('.').lowercase()
        if (ext.isEmpty()) return null
        val saved = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("$KEY_DEFAULT_PREFIX$ext", null) ?: return null
        return FmCrossToolAction.entries.firstOrNull { it.name == saved }
    }

    fun setDefaultAction(context: Context, extension: String, action: FmCrossToolAction?) {
        val ext = extension.trim().trimStart('.').lowercase()
        if (ext.isEmpty()) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        if (action == null) prefs.remove("$KEY_DEFAULT_PREFIX$ext")
        else prefs.putString("$KEY_DEFAULT_PREFIX$ext", action.name)
        prefs.apply()
    }
}
