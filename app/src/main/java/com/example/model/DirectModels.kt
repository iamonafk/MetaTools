package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ProfileVisibility {
    PUBLIC,
    PRIVATE;

    companion object {
        fun fromRaw(raw: String?): ProfileVisibility =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PRIVATE
    }
}

enum class MessagePermission {
    EVERYONE,
    CONNECTIONS_ONLY,
    NOBODY;

    companion object {
        fun fromRaw(raw: String?): MessagePermission =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CONNECTIONS_ONLY
    }
}

enum class ConversationType {
    DIRECT,
    GROUP;

    companion object {
        fun fromRaw(raw: String?): ConversationType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DIRECT
    }
}

enum class RequestState {
    ACCEPTED,
    PENDING,
    DECLINED;

    companion object {
        fun fromRaw(raw: String?): RequestState =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class MessageType {
    TEXT,
    PHOTO,
    VIDEO,
    VOICE,
    SYSTEM;

    companion object {
        fun fromRaw(raw: String?): MessageType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: TEXT
    }
}

enum class MessageStatus {
    SENDING,
    SENT,
    DELIVERED,
    READ,
    FAILED;

    companion object {
        fun fromRaw(raw: String?): MessageStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SENT
    }
}

enum class MediaQuality(
    val label: String,
    val description: String,
    val maxDimensionPx: Int,
    val jpegQuality: Int,
    val sizeRatio: Float
) {
    ORIGINAL("Original", "Highest available fidelity (up to inline limit)", 1920, 95, 1.0f),
    HD("HD", "Sharp detail, balanced size", 1280, 82, 0.55f),
    STANDARD("Standard", "Fast transfer for everyday chats", 860, 68, 0.28f),
    DATA_SAVER("Data Saver", "Minimal data usage", 540, 50, 0.12f);

    companion object {
        fun fromRaw(raw: String?): MediaQuality =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: HD
    }
}

enum class DirectActivityType(val label: String) {
    NONE(""),
    TYPING("Typing…"),
    RECORDING_VOICE("Recording voice…"),
    CHOOSING_MEDIA("Choosing media…"),
    UPLOADING_MEDIA("Uploading media…"),
    SENDING_MESSAGE("Sending…");

    companion object {
        fun fromRaw(raw: String?): DirectActivityType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NONE
    }
}

enum class DirectReportReason(val label: String) {
    SPAM("Spam or unwanted messages"),
    HARASSMENT("Harassment or bullying"),
    IMPERSONATION("Impersonation"),
    INAPPROPRIATE_CONTENT("Inappropriate content"),
    SCAM("Scam or fraud"),
    SAFETY_CONCERN("Safety concern"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String?): DirectReportReason =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OTHER
    }
}

enum class DirectInboxFilter(val label: String) {
    PRIMARY("Primary"),
    UNREAD("Unread"),
    REQUESTS("Requests"),
    PINNED("Pinned"),
    ARCHIVED("Archived")
}

@Keep
@IgnoreExtraProperties
data class DirectUserProfile(
    @DocumentId val id: String = "",
    val username: String = "",
    val displayName: String = "",
    val bio: String = "",
    val avatarBase64: String = "",
    val visibility: String = ProfileVisibility.PRIVATE.name,
    val discoverable: Boolean = false,
    val deactivated: Boolean = false,
    val showOnlineStatus: Boolean = true,
    val showLastSeen: Boolean = false,
    val showTypingIndicator: Boolean = true,
    val showActivityStatus: Boolean = true,
    val allowMessageRequests: String = MessagePermission.CONNECTIONS_ONLY.name,
    val readReceiptsEnabled: Boolean = true,
    val minorSafeMode: Boolean = true,
    val appVersion: String = "3.42.76",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DirectConversation(
    @DocumentId val id: String = "",
    val type: String = ConversationType.DIRECT.name,
    val memberUids: List<String> = emptyList(),
    val memberNames: Map<String, String> = emptyMap(),
    val memberUsernames: Map<String, String> = emptyMap(),
    val memberAvatars: Map<String, String> = emptyMap(),
    val requestState: String = RequestState.ACCEPTED.name,
    val initiatorUid: String = "",
    val lastMessageId: String = "",
    val lastMessagePreview: String = "",
    val lastMessageSenderUid: String = "",
    val lastMessageType: String = MessageType.TEXT.name,
    val lastMessageAt: Timestamp? = null,
    val unreadCounts: Map<String, Long> = emptyMap(),
    val mutedByUids: List<String> = emptyList(),
    val pinnedByUids: List<String> = emptyList(),
    val archivedByUids: List<String> = emptyList(),
    val clearedAtByUid: Map<String, Long> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun peerUid(myUid: String): String =
        memberUids.firstOrNull { it != myUid } ?: myUid

    fun peerDisplayName(myUid: String): String {
        val peer = peerUid(myUid)
        return memberNames[peer]?.takeIf { it.isNotBlank() } ?: "MetaTools User"
    }

    fun peerUsername(myUid: String): String {
        val peer = peerUid(myUid)
        return memberUsernames[peer].orEmpty()
    }

    fun peerAvatarBase64(myUid: String): String {
        val peer = peerUid(myUid)
        return memberAvatars[peer].orEmpty()
    }

    fun unreadFor(uid: String): Int =
        (unreadCounts[uid] ?: 0L).toInt().coerceAtLeast(0)
}

@Keep
@IgnoreExtraProperties
data class DirectMessage(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val memberUids: List<String> = emptyList(),
    val senderUid: String = "",
    val clientTempId: String = "",
    val type: String = MessageType.TEXT.name,
    val text: String = "",
    val mediaQuality: String = MediaQuality.HD.name,
    val mediaMimeType: String = "",
    val mediaFileName: String = "",
    val mediaSizeBytes: Long = 0L,
    val mediaDurationMs: Long = 0L,
    val mediaBase64: String = "",
    val mediaThumbBase64: String = "",
    val mediaStorageNote: String = "",
    val replyToMessageId: String = "",
    val replyToPreview: String = "",
    val forwardedFrom: String = "",
    val edited: Boolean = false,
    val deletedForEveryone: Boolean = false,
    val deletedForUids: List<String> = emptyList(),
    val pinned: Boolean = false,
    val reactions: Map<String, String> = emptyMap(),
    val status: String = MessageStatus.SENT.name,
    val deliveredToUids: List<String> = emptyList(),
    val readByUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DirectConversationPresence(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val uid: String = "",
    val activity: String = DirectActivityType.NONE.name,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DirectGlobalPresence(
    @DocumentId val id: String = "",
    val online: Boolean = false,
    val visible: Boolean = true,
    val activity: String = "Active",
    val lastSeenAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun recentlyOnline(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!online || !visible) return false
        val updatedMs = updatedAt?.toDate()?.time ?: lastSeenAt?.toDate()?.time ?: return false
        return (nowMs - updatedMs) <= 120_000L
    }
}

@Keep
@IgnoreExtraProperties
data class DirectBlockEntry(
    @DocumentId val id: String = "",
    val blockedUid: String = "",
    val username: String = "",
    val displayName: String = "",
    val reason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DirectRestrictedEntry(
    @DocumentId val id: String = "",
    val restrictedUid: String = "",
    val username: String = "",
    val displayName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DirectConnectionEntry(
    @DocumentId val id: String = "",
    val targetUid: String = "",
    val username: String = "",
    val displayName: String = "",
    val status: String = "CONNECTED",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DirectBookmarkEntry(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val messageId: String = "",
    val senderName: String = "",
    val preview: String = "",
    val messageType: String = MessageType.TEXT.name,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DirectDeviceSession(
    @DocumentId val id: String = "",
    val deviceLabel: String = "",
    val appVersion: String = "3.42.76",
    val revoked: Boolean = false,
    val lastActiveAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DirectSecurityEvent(
    @DocumentId val id: String = "",
    val title: String = "",
    val detail: String = "",
    val severity: String = "INFO",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class DirectPendingAttachment(
    val uriString: String,
    val fileName: String,
    val mimeType: String,
    val type: MessageType,
    val originalSizeBytes: Long,
    val durationMs: Long = 0L,
    val quality: MediaQuality = MediaQuality.HD
)

data class DirectNotificationDiagnostics(
    val postNotificationGranted: Boolean,
    val channelsRegistered: Int,
    val inAppRealtimeActive: Boolean,
    val lockScreenPrivacyHidden: Boolean,
    val fcmConfigured: Boolean,
    val lastAlertSummary: String
)

object DirectUsernameValidator {
    private val USERNAME_REGEX = Regex("^[a-z0-9._]{3,30}$")

    fun normalize(raw: String): String =
        raw.trim().lowercase().removePrefix("@").filter { it.isLetterOrDigit() || it == '.' || it == '_' }

    fun validate(raw: String): String? {
        val normalized = raw.trim().lowercase().removePrefix("@")
        if (normalized.length < 3) return "Username must be at least 3 characters."
        if (normalized.length > 30) return "Username must be 30 characters or fewer."
        if (!USERNAME_REGEX.matches(normalized)) {
            return "Use only lowercase letters, numbers, dots, and underscores."
        }
        if (normalized.startsWith(".") || normalized.endsWith(".") || normalized.contains("..")) {
            return "Username cannot start, end, or repeat dots."
        }
        return null
    }
}

fun buildDirectConversationId(uidA: String, uidB: String): String {
    val pair = listOf(uidA, uidB).sorted()
    return "${pair[0]}_${pair[1]}"
}
