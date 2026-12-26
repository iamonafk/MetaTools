package com.example.data.direct

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.direct.db.DirectLocalDatabase
import com.example.model.DirectDiagnosticsSnapshot
import com.example.model.MessageType
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object DirectDiagnosticsEngine {

    suspend fun collectSnapshot(
        context: Context,
        db: DirectLocalDatabase,
        activeProfileId: String
    ): DirectDiagnosticsSnapshot {
        val dao = db.directDao()
        val profiles = dao.getAllProfiles()
        val conversations = dao.getAllConversations()
        val unreadCount = conversations.count { conv ->
            val model = conv.toModel()
            activeProfileId !in model.archivedByUids && model.unreadFor(activeProfileId) > 0
        }
        val msgCount = dao.countAllMessages()
        val photoCount = dao.countMessagesByType(MessageType.PHOTO.name)
        val videoCount = dao.countMessagesByType(MessageType.VIDEO.name)
        val voiceCount = dao.countMessagesByType(MessageType.VOICE.name)
        val bookmarkCount = dao.getAllBookmarks().size
        val reportCount = dao.getAllReports().size
        val blockCount = dao.getAllBlocks().size

        val dbFile = context.getDatabasePath(DirectLocalDatabase.DB_NAME)
        val dbBytes = (if (dbFile.exists()) dbFile.length() else 0L) +
            File("${dbFile.absolutePath}-wal").takeIf { it.exists() }?.length().orZero() +
            File("${dbFile.absolutePath}-shm").takeIf { it.exists() }?.length().orZero()

        val (integrityOk, integrityMsg) = db.runIntegrityCheck()
        val orphans = findOrphanMediaFiles(context, db)
        val recentErrors = (DirectErrorHandler.getRecentErrors() + dao.getRecentErrorLogs().map { it.toModel() })
            .distinctBy { it.id }
            .sortedByDescending { it.createdAtMs }
            .take(25)

        return DirectDiagnosticsSnapshot(
            profileCount = profiles.size,
            conversationCount = conversations.size,
            messageCount = msgCount,
            unreadConversationCount = unreadCount,
            photoCount = photoCount,
            videoCount = videoCount,
            voiceCount = voiceCount,
            bookmarkCount = bookmarkCount,
            reportCount = reportCount,
            blockCount = blockCount,
            databaseSizeBytes = dbBytes,
            mediaStorageBytes = DirectMediaManager.calculateMediaBytes(context),
            voiceStorageBytes = DirectMediaManager.calculateVoiceBytes(context),
            cacheSizeBytes = DirectMediaManager.calculateCacheBytes(context),
            dbIntegrityOk = integrityOk,
            dbIntegrityMessage = integrityMsg,
            orphanMediaCount = orphans.size,
            orphanMediaBytes = orphans.sumOf { it.length() },
            recentErrors = recentErrors,
            generatedAtMs = System.currentTimeMillis()
        )
    }

    suspend fun findOrphanMediaFiles(context: Context, db: DirectLocalDatabase): List<File> {
        val dao = db.directDao()
        val referenced = HashSet<String>()
        dao.getAllReferencedMediaPaths().forEach { referenced += File(it).canonicalPathSafe() }
        dao.getAllReferencedThumbPaths().forEach { referenced += File(it).canonicalPathSafe() }
        dao.getAllReferencedAvatarPaths().forEach { referenced += File(it).canonicalPathSafe() }

        val folders = listOf(
            DirectMediaManager.mediaDir(context),
            DirectMediaManager.voiceDir(context),
            DirectMediaManager.thumbsDir(context)
        )
        return folders.flatMap { dir ->
            dir.listFiles()?.filter { it.isFile && it.canonicalPathSafe() !in referenced }.orEmpty()
        }
    }

    suspend fun cleanOrphanMediaFiles(context: Context, db: DirectLocalDatabase): Pair<Int, Long> {
        val orphans = findOrphanMediaFiles(context, db)
        var freed = 0L
        var count = 0
        orphans.forEach { file ->
            val len = file.length()
            if (file.delete()) {
                count++
                freed += len
            }
        }
        return count to freed
    }

    fun validatePreferencesJson(rawJson: String): Pair<Boolean, String> = runCatching {
        val obj = JSONObject(rawJson)
        true to "Valid JSON with ${obj.length()} override key(s)."
    }.getOrElse { false to "Invalid JSON: ${it.message ?: "parse error"}" }

    fun buildReportJson(
        snapshot: DirectDiagnosticsSnapshot,
        redacted: Boolean = true
    ): String {
        val errorsArray = JSONArray().apply {
            snapshot.recentErrors.forEach { err ->
                put(
                    JSONObject().apply {
                        put("operation", err.operation)
                        put("target", if (redacted) redactTarget(err.target) else err.target)
                        put("message", if (redacted) redactMessage(err.message) else err.message)
                        put("timestampMs", err.createdAtMs)
                    }
                )
            }
        }
        return JSONObject().apply {
            put("mode", "local_only")
            put("redacted", redacted)
            put("generatedAtMs", snapshot.generatedAtMs)
            put("counts", JSONObject().apply {
                put("profiles", snapshot.profileCount)
                put("conversations", snapshot.conversationCount)
                put("messages", snapshot.messageCount)
                put("unreadConversations", snapshot.unreadConversationCount)
                put("photos", snapshot.photoCount)
                put("videos", snapshot.videoCount)
                put("voiceNotes", snapshot.voiceCount)
                put("bookmarks", snapshot.bookmarkCount)
                put("reports", snapshot.reportCount)
                put("blocks", snapshot.blockCount)
            })
            put("storageBytes", JSONObject().apply {
                put("database", snapshot.databaseSizeBytes)
                put("media", snapshot.mediaStorageBytes)
                put("voice", snapshot.voiceStorageBytes)
                put("cache", snapshot.cacheSizeBytes)
                put("orphanFilesCount", snapshot.orphanMediaCount)
                put("orphanFilesBytes", snapshot.orphanMediaBytes)
            })
            put("integrity", JSONObject().apply {
                put("ok", snapshot.dbIntegrityOk)
                put("detail", snapshot.dbIntegrityMessage)
            })
            put("recentErrors", errorsArray)
        }.toString(2)
    }

    fun shareDiagnosticsReport(context: Context, jsonReport: String): Result<Unit> = runCatching {
        val file = File(DirectMediaManager.cacheMediaDir(context), "metatools_direct_diagnostics.json")
        file.writeText(jsonReport)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Export Diagnostics Report").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun redactTarget(raw: String): String =
        raw.replace(Regex("[a-f0-9-]{8,}", RegexOption.IGNORE_CASE), "[id]")

    private fun redactMessage(raw: String): String =
        raw.replace(Regex("/[\\w./-]+"), "[local-path]")
            .replace(Regex("@[a-zA-Z0-9._]+"), "@[user]")

    private fun File.canonicalPathSafe(): String = runCatching { canonicalPath }.getOrDefault(absolutePath)
    private fun Long?.orZero(): Long = this ?: 0L
}
