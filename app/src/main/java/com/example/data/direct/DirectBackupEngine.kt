package com.example.data.direct

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.room.withTransaction
import com.example.data.direct.db.DirectLocalDatabase
import com.example.data.direct.db.LocalBlockEntity
import com.example.data.direct.db.LocalBookmarkEntity
import com.example.data.direct.db.LocalConnectionEntity
import com.example.data.direct.db.LocalConversationEntity
import com.example.data.direct.db.LocalDirectProfileEntity
import com.example.data.direct.db.LocalMessageEntity
import com.example.data.direct.db.LocalReportEntity
import com.example.data.direct.db.LocalRestrictedEntity
import com.example.data.direct.db.LocalSecurityEventEntity
import com.example.model.BackupConflictMode
import com.example.model.DirectBackupPreview
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * Dedicated local backup & restore engine for MetaTools Direct ONLY.
 * Kept strictly separate from MetaConfig backups.
 * Format: ZIP containing manifest.json, database_export.json, preferences.json, and optional media/.
 */
object DirectBackupEngine {
    const val FORMAT_VERSION = 1
    private const val APP_VERSION = "3.55.81"
    private const val ENTRY_MANIFEST = "manifest.json"
    private const val ENTRY_DB = "database_export.json"
    private const val ENTRY_PREFS = "preferences.json"

    suspend fun exportBackup(
        context: Context,
        db: DirectLocalDatabase,
        includeMedia: Boolean = true,
        prefix: String = "direct_backup"
    ): Result<File> = runCatching {
        val dao = db.directDao()
        val profiles = dao.getAllProfiles()
        val conversations = dao.getAllConversations()
        val messages = dao.getAllMessages()
        val blocks = dao.getAllBlocks()
        val restricted = dao.getAllRestricted()
        val connections = dao.getAllConnections()
        val bookmarks = dao.getAllBookmarks()
        val reports = dao.getAllReports()
        val secEvents = dao.getAllSecurityEvents()
        val prefsJson = DirectPreferencesStore.exportOverridesJson(context)

        val dbJson = JSONObject().apply {
            put("profiles", JSONArray().apply { profiles.forEach { put(profileToJson(it)) } })
            put("conversations", JSONArray().apply { conversations.forEach { put(convToJson(it)) } })
            put("messages", JSONArray().apply { messages.forEach { put(msgToJson(it)) } })
            put("blocks", JSONArray().apply { blocks.forEach { put(blockToJson(it)) } })
            put("restricted", JSONArray().apply { restricted.forEach { put(restrictedToJson(it)) } })
            put("connections", JSONArray().apply { connections.forEach { put(connToJson(it)) } })
            put("bookmarks", JSONArray().apply { bookmarks.forEach { put(bookmarkToJson(it)) } })
            put("reports", JSONArray().apply { reports.forEach { put(reportToJson(it)) } })
            put("securityEvents", JSONArray().apply { secEvents.forEach { put(secToJson(it)) } })
        }.toString()

        val dbBytes = dbJson.toByteArray(Charsets.UTF_8)
        val dbSha = sha256Hex(dbBytes)

        val mediaFiles = if (includeMedia) collectReferencedFiles(profiles, messages) else emptyList()
        val manifestJson = JSONObject().apply {
            put("format", "metatools-direct-local-backup")
            put("formatVersion", FORMAT_VERSION)
            put("appVersion", APP_VERSION)
            put("exportedAtMs", System.currentTimeMillis())
            put("includeMedia", includeMedia)
            put("dbSha256", dbSha)
            put("profileCount", profiles.size)
            put("conversationCount", conversations.size)
            put("messageCount", messages.size)
            put("settingsOverrideCount", runCatching { JSONObject(prefsJson).length() }.getOrDefault(0))
            put("mediaFileCount", mediaFiles.size)
        }.toString(2)

        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val outFile = File(DirectMediaManager.backupsDir(context), "${prefix}_${stamp}.mtdirect.zip")
        ZipOutputStream(BufferedOutputStream(FileOutputStream(outFile))).use { zip ->
            writeZipText(zip, ENTRY_MANIFEST, manifestJson)
            writeZipBytes(zip, ENTRY_DB, dbBytes)
            writeZipText(zip, ENTRY_PREFS, prefsJson)
            mediaFiles.forEach { file ->
                val safeRel = when {
                    file.parentFile?.name == "direct_voice" -> "voice/${file.name}"
                    file.parentFile?.name == "direct_avatars" -> "avatars/${file.name}"
                    else -> "media/${file.name}"
                }
                zip.putNextEntry(ZipEntry(safeRel))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
        outFile
    }.onFailure {
        DirectErrorHandler.recordLocalError(it, OperationType.BACKUP, "DirectBackupEngine.exportBackup")
    }

    suspend fun inspectBackupFile(
        context: Context,
        db: DirectLocalDatabase,
        file: File
    ): Result<DirectBackupPreview> = runCatching {
        require(file.exists() && file.length() > 0L) { "Backup file does not exist or is empty." }
        ZipFile(file).use { zip ->
            val manifestEntry = zip.getEntry(ENTRY_MANIFEST) ?: error("Missing manifest.json in backup archive.")
            val dbEntry = zip.getEntry(ENTRY_DB) ?: error("Missing database_export.json in backup archive.")
            val manifest = JSONObject(zip.getInputStream(manifestEntry).bufferedReader().readText())
            val dbBytes = zip.getInputStream(dbEntry).readBytes()
            val expectedSha = manifest.optString("dbSha256", "")
            val actualSha = sha256Hex(dbBytes)
            val checksumValid = expectedSha.isNotBlank() && expectedSha.equals(actualSha, ignoreCase = true)

            val dbObj = JSONObject(String(dbBytes, Charsets.UTF_8))
            val convArr = dbObj.optJSONArray("conversations") ?: JSONArray()
            val msgArr = dbObj.optJSONArray("messages") ?: JSONArray()
            val dao = db.directDao()
            val existingConvIds = dao.getAllConversations().map { it.id }.toSet()
            val existingMsgIds = dao.getAllMessages().map { it.id }.toSet()

            var dupConvs = 0
            for (i in 0 until convArr.length()) {
                if (convArr.optJSONObject(i)?.optString("id") in existingConvIds) dupConvs++
            }
            var dupMsgs = 0
            for (i in 0 until msgArr.length()) {
                if (msgArr.optJSONObject(i)?.optString("id") in existingMsgIds) dupMsgs++
            }

            val warnings = buildList {
                if (!checksumValid) add("Checksum mismatch — backup may have been modified or corrupted.")
                if (manifest.optInt("formatVersion", 1) > FORMAT_VERSION) {
                    add("Backup was created by a newer format version.")
                }
                if (dupConvs > 0 || dupMsgs > 0) {
                    add("Detected $dupConvs duplicate chat(s) and $dupMsgs duplicate message(s).")
                }
            }

            DirectBackupPreview(
                fileName = file.name,
                formatVersion = manifest.optInt("formatVersion", 1),
                exportedAtMs = manifest.optLong("exportedAtMs", 0L),
                appVersion = manifest.optString("appVersion", "unknown"),
                sha256Checksum = actualSha,
                checksumValid = checksumValid,
                profileCount = manifest.optInt("profileCount", dbObj.optJSONArray("profiles")?.length() ?: 0),
                conversationCount = manifest.optInt("conversationCount", convArr.length()),
                messageCount = manifest.optInt("messageCount", msgArr.length()),
                settingsCount = manifest.optInt("settingsOverrideCount", 0),
                mediaFileCount = manifest.optInt("mediaFileCount", 0),
                duplicateConversationCount = dupConvs,
                duplicateMessageCount = dupMsgs,
                rawFilePath = file.absolutePath,
                warnings = warnings
            )
        }
    }.onFailure {
        DirectErrorHandler.recordLocalError(it, OperationType.RESTORE, "DirectBackupEngine.inspectBackupFile")
    }

    suspend fun stageBackupFromUri(context: Context, uri: Uri): Result<File> = runCatching {
        val dest = File(DirectMediaManager.backupsDir(context), "imported_${System.currentTimeMillis()}.mtdirect.zip")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(dest).use { out -> input.copyTo(out) }
        } ?: error("Could not read selected backup file.")
        dest
    }

    suspend fun restoreBackup(
        context: Context,
        db: DirectLocalDatabase,
        backupFile: File,
        conflictMode: BackupConflictMode
    ): Result<String> = runCatching {
        val preview = inspectBackupFile(context, db, backupFile).getOrThrow()
        require(preview.checksumValid) { "Restore aborted: SHA-256 integrity check failed." }

        // Create an automatic recovery snapshot before mutating local data
        exportBackup(context, db, includeMedia = false, prefix = "recovery_snapshot")

        var restoredProfiles = 0
        var restoredConvs = 0
        var restoredMsgs = 0
        var restoredPrefs = 0

        ZipFile(backupFile).use { zip ->
            val dbEntry = zip.getEntry(ENTRY_DB) ?: error("Missing database_export.json")
            val dbObj = JSONObject(zip.getInputStream(dbEntry).bufferedReader().readText())
            val prefsEntry = zip.getEntry(ENTRY_PREFS)
            val prefsRaw = prefsEntry?.let { zip.getInputStream(it).bufferedReader().readText() }

            // Restore media files safely inside app-private directories (prevent zip-slip)
            val restoredPaths = HashMap<String, String>()
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                if (entry.isDirectory) continue
                val name = entry.name
                val targetDir = when {
                    name.startsWith("media/") -> DirectMediaManager.mediaDir(context)
                    name.startsWith("voice/") -> DirectMediaManager.voiceDir(context)
                    name.startsWith("avatars/") -> DirectMediaManager.avatarsDir(context)
                    else -> null
                } ?: continue
                val safeFileName = File(name).name
                val dest = File(targetDir, safeFileName)
                if (!dest.canonicalPath.startsWith(targetDir.canonicalPath)) continue
                if (!dest.exists() || conflictMode == BackupConflictMode.REPLACE_EXISTING) {
                    zip.getInputStream(entry).use { input ->
                        FileOutputStream(dest).use { out -> input.copyTo(out) }
                    }
                }
                restoredPaths[safeFileName] = dest.absolutePath
            }

            val dao = db.directDao()
            db.withTransaction {
                val profiles = dbObj.optJSONArray("profiles") ?: JSONArray()
                for (i in 0 until profiles.length()) {
                    val o = profiles.optJSONObject(i) ?: continue
                    val e = profileFromJson(o, restoredPaths)
                    if (conflictMode == BackupConflictMode.REPLACE_EXISTING) dao.upsertProfile(e)
                    else dao.insertProfileIfAbsent(e)
                    restoredProfiles++
                }
                val convs = dbObj.optJSONArray("conversations") ?: JSONArray()
                for (i in 0 until convs.length()) {
                    val o = convs.optJSONObject(i) ?: continue
                    val e = convFromJson(o)
                    if (conflictMode == BackupConflictMode.REPLACE_EXISTING) dao.upsertConversation(e)
                    else dao.insertConversationIfAbsent(e)
                    restoredConvs++
                }
                val msgs = dbObj.optJSONArray("messages") ?: JSONArray()
                for (i in 0 until msgs.length()) {
                    val o = msgs.optJSONObject(i) ?: continue
                    val e = msgFromJson(o, restoredPaths)
                    if (conflictMode == BackupConflictMode.REPLACE_EXISTING) dao.upsertMessage(e)
                    else dao.insertMessageIfAbsent(e)
                    restoredMsgs++
                }
                val blocks = dbObj.optJSONArray("blocks") ?: JSONArray()
                for (i in 0 until blocks.length()) {
                    blocks.optJSONObject(i)?.let { dao.upsertBlock(blockFromJson(it)) }
                }
                val restricted = dbObj.optJSONArray("restricted") ?: JSONArray()
                for (i in 0 until restricted.length()) {
                    restricted.optJSONObject(i)?.let { dao.upsertRestricted(restrictedFromJson(it)) }
                }
                val conns = dbObj.optJSONArray("connections") ?: JSONArray()
                for (i in 0 until conns.length()) {
                    conns.optJSONObject(i)?.let { dao.upsertConnection(connFromJson(it)) }
                }
                val bookmarks = dbObj.optJSONArray("bookmarks") ?: JSONArray()
                for (i in 0 until bookmarks.length()) {
                    bookmarks.optJSONObject(i)?.let { dao.upsertBookmark(bookmarkFromJson(it)) }
                }
                val reports = dbObj.optJSONArray("reports") ?: JSONArray()
                for (i in 0 until reports.length()) {
                    reports.optJSONObject(i)?.let { dao.upsertReport(reportFromJson(it)) }
                }
                val sec = dbObj.optJSONArray("securityEvents") ?: JSONArray()
                for (i in 0 until sec.length()) {
                    sec.optJSONObject(i)?.let { dao.upsertSecurityEvent(secFromJson(it)) }
                }
            }

            if (!prefsRaw.isNullOrBlank()) {
                restoredPrefs = DirectPreferencesStore.importOverridesJson(
                    context,
                    prefsRaw,
                    merge = (conflictMode == BackupConflictMode.SKIP_EXISTING)
                )
            }
        }

        "Restored $restoredProfiles profile(s), $restoredConvs chat(s), $restoredMsgs message(s), $restoredPrefs setting(s). Recovery snapshot saved."
    }.onFailure {
        DirectErrorHandler.recordLocalError(it, OperationType.RESTORE, "DirectBackupEngine.restoreBackup")
    }

    fun listLocalBackups(context: Context): List<File> =
        DirectMediaManager.backupsDir(context)
            .listFiles { f -> f.isFile && f.name.endsWith(".zip") }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()

    fun shareBackupFile(context: Context, file: File): Result<Unit> = runCatching {
        require(file.exists()) { "Backup file not found." }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share Direct Backup").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun collectReferencedFiles(
        profiles: List<LocalDirectProfileEntity>,
        messages: List<LocalMessageEntity>
    ): List<File> {
        val paths = LinkedHashSet<String>()
        profiles.forEach { if (it.avatarFilePath.isNotBlank()) paths += it.avatarFilePath }
        messages.forEach { if (it.mediaLocalPath.isNotBlank()) paths += it.mediaLocalPath }
        return paths.map(::File).filter { it.exists() && it.isFile }
    }

    private fun writeZipText(zip: ZipOutputStream, name: String, content: String) {
        writeZipBytes(zip, name, content.toByteArray(Charsets.UTF_8))
    }

    private fun writeZipBytes(zip: ZipOutputStream, name: String, bytes: ByteArray) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(bytes)
        zip.closeEntry()
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun profileToJson(e: LocalDirectProfileEntity) = JSONObject().apply {
        put("id", e.id); put("username", e.username); put("displayName", e.displayName)
        put("bio", e.bio); put("avatarFileName", File(e.avatarFilePath).name)
        put("avatarPresetIndex", e.avatarPresetIndex); put("isPrimaryIdentity", e.isPrimaryIdentity)
        put("visibility", e.visibility); put("discoverable", e.discoverable)
        put("deactivated", e.deactivated); put("allowMessageRequests", e.allowMessageRequests)
        put("readReceiptsEnabled", e.readReceiptsEnabled); put("minorSafeMode", e.minorSafeMode)
        put("appVersion", e.appVersion); put("createdAtMs", e.createdAtMs); put("updatedAtMs", e.updatedAtMs)
    }

    private fun profileFromJson(o: JSONObject, mediaMap: Map<String, String>) = LocalDirectProfileEntity(
        id = o.optString("id"),
        username = o.optString("username"),
        displayName = o.optString("displayName"),
        bio = o.optString("bio"),
        avatarFilePath = mediaMap[o.optString("avatarFileName")].orEmpty(),
        avatarPresetIndex = o.optInt("avatarPresetIndex", 0),
        isPrimaryIdentity = o.optBoolean("isPrimaryIdentity", false),
        visibility = o.optString("visibility", "PRIVATE"),
        discoverable = o.optBoolean("discoverable", true),
        deactivated = o.optBoolean("deactivated", false),
        allowMessageRequests = o.optString("allowMessageRequests", "EVERYONE"),
        readReceiptsEnabled = o.optBoolean("readReceiptsEnabled", true),
        minorSafeMode = o.optBoolean("minorSafeMode", true),
        appVersion = o.optString("appVersion", APP_VERSION),
        createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis()),
        updatedAtMs = o.optLong("updatedAtMs", System.currentTimeMillis())
    )

    private fun convToJson(e: LocalConversationEntity) = JSONObject().apply {
        put("id", e.id); put("type", e.type); put("memberUidsJson", e.memberUidsJson)
        put("memberNamesJson", e.memberNamesJson); put("memberUsernamesJson", e.memberUsernamesJson)
        put("memberAvatarsJson", e.memberAvatarsJson); put("requestState", e.requestState)
        put("initiatorUid", e.initiatorUid); put("lastMessageId", e.lastMessageId)
        put("lastMessagePreview", e.lastMessagePreview); put("lastMessageSenderUid", e.lastMessageSenderUid)
        put("lastMessageType", e.lastMessageType); put("lastMessageAtMs", e.lastMessageAtMs)
        put("draftText", e.draftText); put("unreadCountsJson", e.unreadCountsJson)
        put("mutedByUidsJson", e.mutedByUidsJson); put("pinnedByUidsJson", e.pinnedByUidsJson)
        put("archivedByUidsJson", e.archivedByUidsJson); put("clearedAtByUidJson", e.clearedAtByUidJson)
        put("createdAtMs", e.createdAtMs); put("updatedAtMs", e.updatedAtMs)
    }

    private fun convFromJson(o: JSONObject) = LocalConversationEntity(
        id = o.optString("id"),
        type = o.optString("type", "DIRECT"),
        memberUidsJson = o.optString("memberUidsJson", "[]"),
        memberNamesJson = o.optString("memberNamesJson", "{}"),
        memberUsernamesJson = o.optString("memberUsernamesJson", "{}"),
        memberAvatarsJson = o.optString("memberAvatarsJson", "{}"),
        requestState = o.optString("requestState", "ACCEPTED"),
        initiatorUid = o.optString("initiatorUid"),
        lastMessageId = o.optString("lastMessageId"),
        lastMessagePreview = o.optString("lastMessagePreview"),
        lastMessageSenderUid = o.optString("lastMessageSenderUid"),
        lastMessageType = o.optString("lastMessageType", "TEXT"),
        lastMessageAtMs = o.optLong("lastMessageAtMs", 0L),
        draftText = o.optString("draftText"),
        unreadCountsJson = o.optString("unreadCountsJson", "{}"),
        mutedByUidsJson = o.optString("mutedByUidsJson", "[]"),
        pinnedByUidsJson = o.optString("pinnedByUidsJson", "[]"),
        archivedByUidsJson = o.optString("archivedByUidsJson", "[]"),
        clearedAtByUidJson = o.optString("clearedAtByUidJson", "{}"),
        createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis()),
        updatedAtMs = o.optLong("updatedAtMs", System.currentTimeMillis())
    )

    private fun msgToJson(e: LocalMessageEntity) = JSONObject().apply {
        put("id", e.id); put("conversationId", e.conversationId); put("memberUidsJson", e.memberUidsJson)
        put("senderUid", e.senderUid); put("clientTempId", e.clientTempId); put("type", e.type)
        put("text", e.text); put("mediaQuality", e.mediaQuality); put("mediaMimeType", e.mediaMimeType)
        put("mediaFileName", e.mediaFileName); put("mediaSizeBytes", e.mediaSizeBytes)
        put("mediaDurationMs", e.mediaDurationMs); put("mediaDiskName", File(e.mediaLocalPath).name)
        put("mediaStorageNote", e.mediaStorageNote); put("replyToMessageId", e.replyToMessageId)
        put("replyToPreview", e.replyToPreview); put("forwardedFrom", e.forwardedFrom)
        put("edited", e.edited); put("deletedForMe", e.deletedForMe); put("deletedForUidsJson", e.deletedForUidsJson)
        put("pinned", e.pinned); put("reactionsJson", e.reactionsJson); put("status", e.status)
        put("readByUidsJson", e.readByUidsJson); put("createdAtMs", e.createdAtMs); put("updatedAtMs", e.updatedAtMs)
    }

    private fun msgFromJson(o: JSONObject, mediaMap: Map<String, String>) = LocalMessageEntity(
        id = o.optString("id"),
        conversationId = o.optString("conversationId"),
        memberUidsJson = o.optString("memberUidsJson", "[]"),
        senderUid = o.optString("senderUid"),
        clientTempId = o.optString("clientTempId", o.optString("id")),
        type = o.optString("type", "TEXT"),
        text = o.optString("text"),
        mediaQuality = o.optString("mediaQuality", "HD"),
        mediaMimeType = o.optString("mediaMimeType"),
        mediaFileName = o.optString("mediaFileName"),
        mediaSizeBytes = o.optLong("mediaSizeBytes", 0L),
        mediaDurationMs = o.optLong("mediaDurationMs", 0L),
        mediaLocalPath = mediaMap[o.optString("mediaDiskName")].orEmpty(),
        mediaThumbLocalPath = "",
        mediaStorageNote = o.optString("mediaStorageNote"),
        replyToMessageId = o.optString("replyToMessageId"),
        replyToPreview = o.optString("replyToPreview"),
        forwardedFrom = o.optString("forwardedFrom"),
        edited = o.optBoolean("edited", false),
        deletedForMe = o.optBoolean("deletedForMe", false),
        deletedForUidsJson = o.optString("deletedForUidsJson", "[]"),
        pinned = o.optBoolean("pinned", false),
        reactionsJson = o.optString("reactionsJson", "{}"),
        status = o.optString("status", "SAVED"),
        readByUidsJson = o.optString("readByUidsJson", "[]"),
        createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis()),
        updatedAtMs = o.optLong("updatedAtMs", System.currentTimeMillis())
    )

    private fun blockToJson(e: LocalBlockEntity) = JSONObject().apply {
        put("keyId", e.keyId); put("ownerUid", e.ownerUid); put("blockedUid", e.blockedUid)
        put("username", e.username); put("displayName", e.displayName); put("reason", e.reason); put("createdAtMs", e.createdAtMs)
    }
    private fun blockFromJson(o: JSONObject) = LocalBlockEntity(
        o.optString("keyId"), o.optString("ownerUid"), o.optString("blockedUid"),
        o.optString("username"), o.optString("displayName"), o.optString("reason"), o.optLong("createdAtMs", 0L)
    )

    private fun restrictedToJson(e: LocalRestrictedEntity) = JSONObject().apply {
        put("keyId", e.keyId); put("ownerUid", e.ownerUid); put("restrictedUid", e.restrictedUid)
        put("username", e.username); put("displayName", e.displayName); put("createdAtMs", e.createdAtMs)
    }
    private fun restrictedFromJson(o: JSONObject) = LocalRestrictedEntity(
        o.optString("keyId"), o.optString("ownerUid"), o.optString("restrictedUid"),
        o.optString("username"), o.optString("displayName"), o.optLong("createdAtMs", 0L)
    )

    private fun connToJson(e: LocalConnectionEntity) = JSONObject().apply {
        put("keyId", e.keyId); put("ownerUid", e.ownerUid); put("targetUid", e.targetUid)
        put("username", e.username); put("displayName", e.displayName); put("status", e.status); put("updatedAtMs", e.updatedAtMs)
    }
    private fun connFromJson(o: JSONObject) = LocalConnectionEntity(
        o.optString("keyId"), o.optString("ownerUid"), o.optString("targetUid"),
        o.optString("username"), o.optString("displayName"), o.optString("status", "CONNECTED"), o.optLong("updatedAtMs", 0L)
    )

    private fun bookmarkToJson(e: LocalBookmarkEntity) = JSONObject().apply {
        put("id", e.id); put("ownerUid", e.ownerUid); put("conversationId", e.conversationId)
        put("messageId", e.messageId); put("senderName", e.senderName); put("preview", e.preview)
        put("messageType", e.messageType); put("createdAtMs", e.createdAtMs)
    }
    private fun bookmarkFromJson(o: JSONObject) = LocalBookmarkEntity(
        o.optString("id"), o.optString("ownerUid"), o.optString("conversationId"),
        o.optString("messageId"), o.optString("senderName"), o.optString("preview"),
        o.optString("messageType", "TEXT"), o.optLong("createdAtMs", 0L)
    )

    private fun reportToJson(e: LocalReportEntity) = JSONObject().apply {
        put("id", e.id); put("reporterUid", e.reporterUid); put("reportedUid", e.reportedUid)
        put("reportedName", e.reportedName); put("conversationId", e.conversationId); put("messageId", e.messageId)
        put("reason", e.reason); put("details", e.details); put("createdAtMs", e.createdAtMs)
    }
    private fun reportFromJson(o: JSONObject) = LocalReportEntity(
        o.optString("id"), o.optString("reporterUid"), o.optString("reportedUid"),
        o.optString("reportedName"), o.optString("conversationId"), o.optString("messageId"),
        o.optString("reason", "OTHER"), o.optString("details"), o.optLong("createdAtMs", 0L)
    )

    private fun secToJson(e: LocalSecurityEventEntity) = JSONObject().apply {
        put("id", e.id); put("ownerUid", e.ownerUid); put("title", e.title)
        put("detail", e.detail); put("severity", e.severity); put("createdAtMs", e.createdAtMs)
    }
    private fun secFromJson(o: JSONObject) = LocalSecurityEventEntity(
        o.optString("id"), o.optString("ownerUid"), o.optString("title"),
        o.optString("detail"), o.optString("severity", "INFO"), o.optLong("createdAtMs", 0L)
    )
}
