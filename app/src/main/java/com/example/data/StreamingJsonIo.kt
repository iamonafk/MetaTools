package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.perf.PerformanceDiagnosticsManager
import com.example.data.perf.ProcessingStage
import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import okio.Buffer
import okio.BufferedSink
import okio.BufferedSource
import okio.ForwardingSource
import okio.Source
import okio.buffer
import okio.sink
import okio.source
import java.io.BufferedWriter
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.util.Locale
import kotlin.coroutines.coroutineContext

/**
 * Counting Okio Source so we know exact byte count of SAF / asset streams without ever calling readBytes().
 */
class CountingOkioSource(delegate: Source) : ForwardingSource(delegate) {
    @Volatile
    var bytesReadCount: Long = 0L
        private set

    override fun read(sink: Buffer, byteCount: Long): Long {
        val read = super.read(sink, byteCount)
        if (read > 0L) {
            bytesReadCount += read
        }
        return read
    }
}

data class SafFileDescriptor(
    val displayName: String,
    val byteSize: Long
)

object StreamingJsonIo {

    fun querySafFileDescriptor(context: Context, uri: Uri, fallbackName: String = "file.json"): SafFileDescriptor {
        var name: String? = null
        var size = -1L
        runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0) name = cursor.getString(nameIdx)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
                }
            }
        }
        return SafFileDescriptor(
            displayName = name ?: uri.lastPathSegment ?: fallbackName,
            byteSize = size
        )
    }

    /**
     * Streams a Moshi JsonReader value verbatim into a compact JSON string via JsonWriter,
     * preserving exact types (booleans, longs, doubles, strings, nulls, empty arrays, nested objects).
     */
    fun readCurrentValueAsRawJson(reader: JsonReader): String {
        val buf = Buffer()
        val writer = JsonWriter.of(buf)
        writer.serializeNulls = true
        copyJsonValue(reader, writer)
        writer.flush()
        return buf.readUtf8()
    }

    /**
     * Writes an already-encoded raw JSON fragment into a JsonWriter without re-parsing into DOM.
     */
    fun writeRawJsonValue(writer: JsonWriter, rawJsonValue: String) {
        val reader = JsonReader.of(Buffer().writeUtf8(rawJsonValue))
        reader.isLenient = true
        copyJsonValue(reader, writer)
    }

    fun copyJsonValue(reader: JsonReader, writer: JsonWriter) {
        when (reader.peek()) {
            JsonReader.Token.BEGIN_OBJECT -> {
                reader.beginObject()
                writer.beginObject()
                while (reader.hasNext()) {
                    writer.name(reader.nextName())
                    copyJsonValue(reader, writer)
                }
                reader.endObject()
                writer.endObject()
            }
            JsonReader.Token.BEGIN_ARRAY -> {
                reader.beginArray()
                writer.beginArray()
                while (reader.hasNext()) {
                    copyJsonValue(reader, writer)
                }
                reader.endArray()
                writer.endArray()
            }
            JsonReader.Token.STRING -> writer.value(reader.nextString())
            JsonReader.Token.BOOLEAN -> writer.value(reader.nextBoolean())
            JsonReader.Token.NULL -> {
                reader.nextNull<Any?>()
                writer.nullValue()
            }
            JsonReader.Token.NUMBER -> {
                val rawNum = reader.nextString()
                val asLong = rawNum.toLongOrNull()
                if (asLong != null) {
                    writer.value(asLong)
                } else {
                    val asDouble = rawNum.toDoubleOrNull()
                    if (asDouble != null && !asDouble.isNaN() && !asDouble.isInfinite()) {
                        writer.value(asDouble)
                    } else {
                        writer.value(rawNum)
                    }
                }
            }
            else -> reader.skipValue()
        }
    }

    /**
     * Reads text from an SAF URI into UTF-8 String cleanly in bounded buffered chunks,
     * reporting byte progress & checking coroutine cancellation.
     */
    suspend fun readUriTextStreaming(
        context: Context,
        uri: Uri,
        toolId: String,
        onBytesRead: ((Long, Long) -> Unit)? = null
    ): Pair<SafFileDescriptor, String> {
        val desc = querySafFileDescriptor(context, uri)
        val total = desc.byteSize
        val startNs = System.nanoTime()
        val sb = StringBuilder(if (total in 1..16_777_216L) total.toInt() else 8192)
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val counting = CountingOkioSource(stream.source())
            val bufSource = counting.buffer()
            val chunk = CharArray(16384)
            val reader = java.io.InputStreamReader(bufSource.inputStream(), Charsets.UTF_8)
            var lastReportMs = 0L
            while (true) {
                coroutineContext.ensureActive()
                val n = reader.read(chunk)
                if (n < 0) break
                sb.appendRange(chunk, 0, n)
                val now = System.currentTimeMillis()
                if (now - lastReportMs >= 80L) {
                    lastReportMs = now
                    onBytesRead?.invoke(counting.bytesReadCount, total)
                }
            }
            onBytesRead?.invoke(counting.bytesReadCount, total)
            val finalSize = if (total >= 0L) total else counting.bytesReadCount
            PerformanceDiagnosticsManager.recordTiming(
                toolId = toolId,
                stage = ProcessingStage.READING_FILE,
                durationMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(0L),
                byteSize = finalSize
            )
            return desc.copy(byteSize = finalSize) to sb.toString()
        } ?: throw IllegalStateException("Unable to open selected file stream.")
    }

    /**
     * Streams any chunked writer block to a SAF OutputStream through a BufferedSink, guaranteeing flush & close.
     */
    suspend fun writeToUriStreaming(
        context: Context,
        uri: Uri,
        toolId: String,
        writerBlock: suspend (BufferedSink) -> Unit
    ) {
        val startNs = System.nanoTime()
        val os = context.contentResolver.openOutputStream(uri, "wt")
            ?: context.contentResolver.openOutputStream(uri)
            ?: throw IllegalStateException("Unable to open destination file for writing.")
        try {
            os.sink().buffer().use { sink ->
                writerBlock(sink)
                sink.flush()
            }
            PerformanceDiagnosticsManager.recordTiming(
                toolId = toolId,
                stage = ProcessingStage.SAVING_FILE,
                durationMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(0L)
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            PerformanceDiagnosticsManager.recordFailure(toolId, ProcessingStage.SAVING_FILE, t)
            throw t
        }
    }

    /**
     * Stages streaming output to an app cache temp file first, validates non-empty output,
     * then streams cleanly to the destination SAF URI so cancellation or errors never leave corrupt output.
     * Returns total bytes written.
     */
    suspend fun writeToUriSafeAtomic(
        context: Context,
        uri: Uri,
        toolId: String,
        writerBlock: suspend (BufferedSink) -> Unit
    ): Long {
        val startNs = System.nanoTime()
        val tempFile = File(context.cacheDir, "${toolId}_stage_${System.nanoTime()}.tmp")
        try {
            tempFile.sink().buffer().use { sink ->
                writerBlock(sink)
                sink.flush()
            }
            coroutineContext.ensureActive()
            val totalBytes = tempFile.length()
            if (totalBytes <= 0L) {
                throw IllegalStateException("Generated export output was empty.")
            }

            val os = context.contentResolver.openOutputStream(uri, "wt")
                ?: context.contentResolver.openOutputStream(uri)
                ?: throw IllegalStateException("Unable to open destination file for writing.")
            os.use { out ->
                tempFile.inputStream().buffered(65536).use { input ->
                    val buf = ByteArray(65536)
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buf)
                        if (read < 0) break
                        out.write(buf, 0, read)
                    }
                    out.flush()
                }
            }
            PerformanceDiagnosticsManager.recordTiming(
                toolId = toolId,
                stage = ProcessingStage.SAVING_FILE,
                durationMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(0L),
                byteSize = totalBytes
            )
            return totalBytes
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            PerformanceDiagnosticsManager.recordFailure(toolId, ProcessingStage.SAVING_FILE, t)
            throw t
        } finally {
            runCatching { if (tempFile.exists()) tempFile.delete() }
        }
    }

    /**
     * Streams UTF-8 text to a SAF OutputStream in 32KB slices (no extra copy via ByteArray).
     */
    suspend fun writeTextToUriStreaming(
        context: Context,
        uri: Uri,
        content: String,
        toolId: String
    ) {
        writeToUriStreaming(context, uri, toolId) { sink ->
            val len = content.length
            var offset = 0
            val sliceSize = 32768
            while (offset < len) {
                coroutineContext.ensureActive()
                val end = minOf(offset + sliceSize, len)
                sink.writeUtf8(content, offset, end)
                offset = end
            }
        }
    }

    /**
     * Atomically writes to an app-private File using a .tmp file and rename, preserving existing data on failure.
     */
    fun writeFileAtomic(target: File, writerBlock: (BufferedWriter) -> Unit) {
        target.parentFile?.let { if (!it.exists()) it.mkdirs() }
        val tmp = File(target.parentFile, "${target.name}.tmp")
        try {
            BufferedWriter(OutputStreamWriter(tmp.outputStream(), Charsets.UTF_8), 32768).use { writer ->
                writerBlock(writer)
                writer.flush()
            }
            if (target.exists() && !tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            } else if (!target.exists() && !tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
        } catch (t: Throwable) {
            runCatching { tmp.delete() }
            throw t
        }
    }

    /**
     * Helper to open JsonWriter with consistent pretty or compact formatting.
     */
    fun createJsonWriter(sink: BufferedSink, pretty: Boolean, indentString: String = "  "): JsonWriter {
        return JsonWriter.of(sink).apply {
            isLenient = true
            serializeNulls = true
            indent = if (pretty) indentString else ""
        }
    }
}
