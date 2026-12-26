package com.example.data.direct.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.model.DirectBlockEntry
import com.example.model.DirectBookmarkEntry
import com.example.model.DirectConnectionEntry
import com.example.model.DirectConversation
import com.example.model.DirectErrorLogEntry
import com.example.model.DirectFavoriteProfileEntry
import com.example.model.DirectMessage
import com.example.model.DirectRecentProfileEntry
import com.example.model.DirectReportRecord
import com.example.model.DirectRestrictedEntry
import com.example.model.DirectSecurityEvent
import com.example.model.DirectUserProfile
import org.json.JSONArray
import org.json.JSONObject

internal object DirectJsonCodec {
    fun encodeStringList(list: List<String>): String =
        JSONArray().apply { list.forEach { put(it) } }.toString()

    fun decodeStringList(raw: String): List<String> = runCatching {
        if (raw.isBlank()) return emptyList()
        val arr = JSONArray(raw)
        List(arr.length()) { idx -> arr.optString(idx) }.filter { it.isNotEmpty() }
    }.getOrDefault(emptyList())

    fun encodeStringMap(map: Map<String, String>): String =
        JSONObject().apply { map.forEach { (k, v) -> put(k, v) } }.toString()

    fun decodeStringMap(raw: String): Map<String, String> = runCatching {
        if (raw.isBlank()) return emptyMap()
        val obj = JSONObject(raw)
        val out = LinkedHashMap<String, String>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            out[k] = obj.optString(k, "")
        }
        out
    }.getOrDefault(emptyMap())

    fun encodeLongMap(map: Map<String, Long>): String =
        JSONObject().apply { map.forEach { (k, v) -> put(k, v) } }.toString()

    fun decodeLongMap(raw: String): Map<String, Long> = runCatching {
        if (raw.isBlank()) return emptyMap()
        val obj = JSONObject(raw)
        val out = LinkedHashMap<String, Long>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            out[k] = obj.optLong(k, 0L)
        }
        out
    }.getOrDefault(emptyMap())
}

@Entity(
    tableName = "local_direct_profiles",
    indices = [Index(value = ["username"], unique = true)]
)
data class LocalDirectProfileEntity(
    @PrimaryKey val id: String,
    val username: String,
    val displayName: String,
    val bio: String,
    val avatarFilePath: String,
    val avatarPresetIndex: Int,
    val isPrimaryIdentity: Boolean,
    val visibility: String,
    val discoverable: Boolean,
    val deactivated: Boolean,
    val allowMessageRequests: String,
    val readReceiptsEnabled: Boolean,
    val minorSafeMode: Boolean,
    val appVersion: String,
    val createdAtMs: Long,
    val updatedAtMs: Long
) {
    fun toModel() = DirectUserProfile(
        id = id,
        username = username,
        displayName = displayName,
        bio = bio,
        avatarFilePath = avatarFilePath,
        avatarPresetIndex = avatarPresetIndex,
        isPrimaryIdentity = isPrimaryIdentity,
        visibility = visibility,
        discoverable = discoverable,
        deactivated = deactivated,
        allowMessageRequests = allowMessageRequests,
        readReceiptsEnabled = readReceiptsEnabled,
        minorSafeMode = minorSafeMode,
        appVersion = appVersion,
        createdAtMs = createdAtMs,
        updatedAtMs = updatedAtMs
    )

    companion object {
        fun fromModel(p: DirectUserProfile) = LocalDirectProfileEntity(
            id = p.id,
            username = p.username,
            displayName = p.displayName,
            bio = p.bio,
            avatarFilePath = p.avatarFilePath,
            avatarPresetIndex = p.avatarPresetIndex,
            isPrimaryIdentity = p.isPrimaryIdentity,
            visibility = p.visibility,
            discoverable = p.discoverable,
            deactivated = p.deactivated,
            allowMessageRequests = p.allowMessageRequests,
            readReceiptsEnabled = p.readReceiptsEnabled,
            minorSafeMode = p.minorSafeMode,
            appVersion = p.appVersion,
            createdAtMs = p.createdAtMs,
            updatedAtMs = p.updatedAtMs
        )
    }
}

@Entity(tableName = "local_conversations")
data class LocalConversationEntity(
    @PrimaryKey val id: String,
    val type: String,
    val memberUidsJson: String,
    val memberNamesJson: String,
    val memberUsernamesJson: String,
    val memberAvatarsJson: String,
    val requestState: String,
    val initiatorUid: String,
    val lastMessageId: String,
    val lastMessagePreview: String,
    val lastMessageSenderUid: String,
    val lastMessageType: String,
    val lastMessageAtMs: Long,
    val draftText: String,
    val unreadCountsJson: String,
    val mutedByUidsJson: String,
    val pinnedByUidsJson: String,
    val archivedByUidsJson: String,
    val clearedAtByUidJson: String,
    val createdAtMs: Long,
    val updatedAtMs: Long
) {
    fun toModel() = DirectConversation(
        id = id,
        type = type,
        memberUids = DirectJsonCodec.decodeStringList(memberUidsJson),
        memberNames = DirectJsonCodec.decodeStringMap(memberNamesJson),
        memberUsernames = DirectJsonCodec.decodeStringMap(memberUsernamesJson),
        memberAvatars = DirectJsonCodec.decodeStringMap(memberAvatarsJson),
        requestState = requestState,
        initiatorUid = initiatorUid,
        lastMessageId = lastMessageId,
        lastMessagePreview = lastMessagePreview,
        lastMessageSenderUid = lastMessageSenderUid,
        lastMessageType = lastMessageType,
        lastMessageAtMs = lastMessageAtMs,
        draftText = draftText,
        unreadCounts = DirectJsonCodec.decodeLongMap(unreadCountsJson),
        mutedByUids = DirectJsonCodec.decodeStringList(mutedByUidsJson),
        pinnedByUids = DirectJsonCodec.decodeStringList(pinnedByUidsJson),
        archivedByUids = DirectJsonCodec.decodeStringList(archivedByUidsJson),
        clearedAtByUid = DirectJsonCodec.decodeLongMap(clearedAtByUidJson),
        createdAtMs = createdAtMs,
        updatedAtMs = updatedAtMs
    )

    companion object {
        fun fromModel(c: DirectConversation) = LocalConversationEntity(
            id = c.id,
            type = c.type,
            memberUidsJson = DirectJsonCodec.encodeStringList(c.memberUids),
            memberNamesJson = DirectJsonCodec.encodeStringMap(c.memberNames),
            memberUsernamesJson = DirectJsonCodec.encodeStringMap(c.memberUsernames),
            memberAvatarsJson = DirectJsonCodec.encodeStringMap(c.memberAvatars),
            requestState = c.requestState,
            initiatorUid = c.initiatorUid,
            lastMessageId = c.lastMessageId,
            lastMessagePreview = c.lastMessagePreview,
            lastMessageSenderUid = c.lastMessageSenderUid,
            lastMessageType = c.lastMessageType,
            lastMessageAtMs = c.lastMessageAtMs,
            draftText = c.draftText,
            unreadCountsJson = DirectJsonCodec.encodeLongMap(c.unreadCounts),
            mutedByUidsJson = DirectJsonCodec.encodeStringList(c.mutedByUids),
            pinnedByUidsJson = DirectJsonCodec.encodeStringList(c.pinnedByUids),
            archivedByUidsJson = DirectJsonCodec.encodeStringList(c.archivedByUids),
            clearedAtByUidJson = DirectJsonCodec.encodeLongMap(c.clearedAtByUid),
            createdAtMs = c.createdAtMs,
            updatedAtMs = c.updatedAtMs
        )
    }
}

@Entity(
    tableName = "local_messages",
    indices = [
        Index(value = ["conversationId", "createdAtMs"]),
        Index(value = ["clientTempId"], unique = true)
    ]
)
data class LocalMessageEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val memberUidsJson: String,
    val senderUid: String,
    val clientTempId: String,
    val type: String,
    val text: String,
    val mediaQuality: String,
    val mediaMimeType: String,
    val mediaFileName: String,
    val mediaSizeBytes: Long,
    val mediaDurationMs: Long,
    val mediaLocalPath: String,
    val mediaThumbLocalPath: String,
    val mediaStorageNote: String,
    val replyToMessageId: String,
    val replyToPreview: String,
    val forwardedFrom: String,
    val edited: Boolean,
    val deletedForMe: Boolean,
    val deletedForUidsJson: String,
    val pinned: Boolean,
    val reactionsJson: String,
    val status: String,
    val readByUidsJson: String,
    val createdAtMs: Long,
    val updatedAtMs: Long
) {
    fun toModel() = DirectMessage(
        id = id,
        conversationId = conversationId,
        memberUids = DirectJsonCodec.decodeStringList(memberUidsJson),
        senderUid = senderUid,
        clientTempId = clientTempId,
        type = type,
        text = text,
        mediaQuality = mediaQuality,
        mediaMimeType = mediaMimeType,
        mediaFileName = mediaFileName,
        mediaSizeBytes = mediaSizeBytes,
        mediaDurationMs = mediaDurationMs,
        mediaLocalPath = mediaLocalPath,
        mediaThumbLocalPath = mediaThumbLocalPath,
        mediaStorageNote = mediaStorageNote,
        replyToMessageId = replyToMessageId,
        replyToPreview = replyToPreview,
        forwardedFrom = forwardedFrom,
        edited = edited,
        deletedForMe = deletedForMe,
        deletedForUids = DirectJsonCodec.decodeStringList(deletedForUidsJson),
        pinned = pinned,
        reactions = DirectJsonCodec.decodeStringMap(reactionsJson),
        status = status,
        readByUids = DirectJsonCodec.decodeStringList(readByUidsJson),
        createdAtMs = createdAtMs,
        updatedAtMs = updatedAtMs
    )

    companion object {
        fun fromModel(m: DirectMessage) = LocalMessageEntity(
            id = m.id,
            conversationId = m.conversationId,
            memberUidsJson = DirectJsonCodec.encodeStringList(m.memberUids),
            senderUid = m.senderUid,
            clientTempId = m.clientTempId.ifBlank { m.id },
            type = m.type,
            text = m.text,
            mediaQuality = m.mediaQuality,
            mediaMimeType = m.mediaMimeType,
            mediaFileName = m.mediaFileName,
            mediaSizeBytes = m.mediaSizeBytes,
            mediaDurationMs = m.mediaDurationMs,
            mediaLocalPath = m.mediaLocalPath,
            mediaThumbLocalPath = m.mediaThumbLocalPath,
            mediaStorageNote = m.mediaStorageNote,
            replyToMessageId = m.replyToMessageId,
            replyToPreview = m.replyToPreview,
            forwardedFrom = m.forwardedFrom,
            edited = m.edited,
            deletedForMe = m.deletedForMe,
            deletedForUidsJson = DirectJsonCodec.encodeStringList(m.deletedForUids),
            pinned = m.pinned,
            reactionsJson = DirectJsonCodec.encodeStringMap(m.reactions),
            status = m.status,
            readByUidsJson = DirectJsonCodec.encodeStringList(m.readByUids),
            createdAtMs = m.createdAtMs,
            updatedAtMs = m.updatedAtMs
        )
    }
}

@Entity(tableName = "local_blocks")
data class LocalBlockEntity(
    @PrimaryKey val keyId: String,
    val ownerUid: String,
    val blockedUid: String,
    val username: String,
    val displayName: String,
    val reason: String,
    val createdAtMs: Long
) {
    fun toModel() = DirectBlockEntry(
        id = keyId,
        blockedUid = blockedUid,
        username = username,
        displayName = displayName,
        reason = reason,
        createdAtMs = createdAtMs
    )
}

@Entity(tableName = "local_restricted")
data class LocalRestrictedEntity(
    @PrimaryKey val keyId: String,
    val ownerUid: String,
    val restrictedUid: String,
    val username: String,
    val displayName: String,
    val createdAtMs: Long
) {
    fun toModel() = DirectRestrictedEntry(
        id = keyId,
        restrictedUid = restrictedUid,
        username = username,
        displayName = displayName,
        createdAtMs = createdAtMs
    )
}

@Entity(tableName = "local_connections")
data class LocalConnectionEntity(
    @PrimaryKey val keyId: String,
    val ownerUid: String,
    val targetUid: String,
    val username: String,
    val displayName: String,
    val status: String,
    val updatedAtMs: Long
) {
    fun toModel() = DirectConnectionEntry(
        id = keyId,
        targetUid = targetUid,
        username = username,
        displayName = displayName,
        status = status,
        updatedAtMs = updatedAtMs
    )
}

@Entity(tableName = "local_favorite_profiles")
data class LocalFavoriteProfileEntity(
    @PrimaryKey val keyId: String,
    val ownerUid: String,
    val profileId: String,
    val createdAtMs: Long
) {
    fun toModel() = DirectFavoriteProfileEntry(profileId = profileId, createdAtMs = createdAtMs)
}

@Entity(tableName = "local_recent_profiles")
data class LocalRecentProfileEntity(
    @PrimaryKey val keyId: String,
    val ownerUid: String,
    val profileId: String,
    val viewedAtMs: Long
) {
    fun toModel() = DirectRecentProfileEntry(profileId = profileId, viewedAtMs = viewedAtMs)
}

@Entity(tableName = "local_bookmarks")
data class LocalBookmarkEntity(
    @PrimaryKey val id: String,
    val ownerUid: String,
    val conversationId: String,
    val messageId: String,
    val senderName: String,
    val preview: String,
    val messageType: String,
    val createdAtMs: Long
) {
    fun toModel() = DirectBookmarkEntry(
        id = id,
        conversationId = conversationId,
        messageId = messageId,
        senderName = senderName,
        preview = preview,
        messageType = messageType,
        createdAtMs = createdAtMs
    )
}

@Entity(tableName = "local_reports")
data class LocalReportEntity(
    @PrimaryKey val id: String,
    val reporterUid: String,
    val reportedUid: String,
    val reportedName: String,
    val conversationId: String,
    val messageId: String,
    val reason: String,
    val details: String,
    val createdAtMs: Long
) {
    fun toModel() = DirectReportRecord(
        id = id,
        reporterUid = reporterUid,
        reportedUid = reportedUid,
        reportedName = reportedName,
        conversationId = conversationId,
        messageId = messageId,
        reason = reason,
        details = details,
        createdAtMs = createdAtMs
    )
}

@Entity(tableName = "local_security_events")
data class LocalSecurityEventEntity(
    @PrimaryKey val id: String,
    val ownerUid: String,
    val title: String,
    val detail: String,
    val severity: String,
    val createdAtMs: Long
) {
    fun toModel() = DirectSecurityEvent(
        id = id,
        title = title,
        detail = detail,
        severity = severity,
        createdAtMs = createdAtMs
    )
}

@Entity(tableName = "local_error_logs")
data class LocalErrorLogEntity(
    @PrimaryKey val id: String,
    val operation: String,
    val target: String,
    val message: String,
    val createdAtMs: Long
) {
    fun toModel() = DirectErrorLogEntry(
        id = id,
        operation = operation,
        target = target,
        message = message,
        createdAtMs = createdAtMs
    )
}
