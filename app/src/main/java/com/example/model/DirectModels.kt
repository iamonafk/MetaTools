package com.example.model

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

/**
 * Honest local-only message lifecycle states.
 * Deliberately excludes fake network/remote delivery states ("Sent", "Delivered", "Active Now").
 */
enum class MessageStatus(val label: String) {
    DRAFT("Draft"),
    SAVED("Saved locally"),
    READ("Read"),
    DELETED("Deleted"),
    FAILED("Failed");

    companion object {
        fun fromRaw(raw: String?): MessageStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SAVED
    }
}

enum class MediaQuality(
    val label: String,
    val description: String,
    val maxDimensionPx: Int,
    val jpegQuality: Int,
    val sizeRatio: Float
) {
    ORIGINAL("Original Quality", "Preserves original file bytes unmodified", Int.MAX_VALUE, 100, 1.0f),
    HD("HD Quality", "Sharp detail, resized up to 1600px", 1600, 86, 0.58f),
    STANDARD("Standard Quality", "Balanced storage for everyday chats", 1024, 72, 0.30f),
    DATA_SAVER("Data Saver", "Compact local storage footprint", 640, 52, 0.14f);

    companion object {
        fun fromRaw(raw: String?): MediaQuality =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: HD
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

/**
 * Local MetaTools User profile used as the single identity source for Direct.
 * Stored strictly on this installation — never synced to remote servers.
 */
data class DirectUserProfile(
    val id: String = "",
    val username: String = "",
    val displayName: String = "",
    val bio: String = "",
    val avatarFilePath: String = "",
    val avatarPresetIndex: Int = 0,
    val isPrimaryIdentity: Boolean = false,
    val visibility: String = ProfileVisibility.PRIVATE.name,
    val discoverable: Boolean = true,
    val deactivated: Boolean = false,
    val allowMessageRequests: String = MessagePermission.EVERYONE.name,
    val readReceiptsEnabled: Boolean = true,
    val minorSafeMode: Boolean = true,
    val appVersion: String = "3.55.81",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class DirectConversation(
    val id: String = "",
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
    val lastMessageAtMs: Long = 0L,
    val draftText: String = "",
    val unreadCounts: Map<String, Long> = emptyMap(),
    val mutedByUids: List<String> = emptyList(),
    val pinnedByUids: List<String> = emptyList(),
    val archivedByUids: List<String> = emptyList(),
    val clearedAtByUid: Map<String, Long> = emptyMap(),
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    fun peerUid(myUid: String): String =
        memberUids.firstOrNull { it != myUid } ?: myUid

    fun peerDisplayName(myUid: String): String {
        val peer = peerUid(myUid)
        return memberNames[peer]?.takeIf { it.isNotBlank() } ?: "Local MetaTools User"
    }

    fun peerUsername(myUid: String): String {
        val peer = peerUid(myUid)
        return memberUsernames[peer].orEmpty()
    }

    fun peerAvatarPath(myUid: String): String {
        val peer = peerUid(myUid)
        return memberAvatars[peer].orEmpty()
    }

    fun unreadFor(uid: String): Int =
        (unreadCounts[uid] ?: 0L).toInt().coerceAtLeast(0)
}

data class DirectMessage(
    val id: String = "",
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
    val mediaLocalPath: String = "",
    val mediaThumbLocalPath: String = "",
    val mediaStorageNote: String = "",
    val replyToMessageId: String = "",
    val replyToPreview: String = "",
    val forwardedFrom: String = "",
    val edited: Boolean = false,
    val deletedForMe: Boolean = false,
    val deletedForUids: List<String> = emptyList(),
    val pinned: Boolean = false,
    val reactions: Map<String, String> = emptyMap(),
    val status: String = MessageStatus.SAVED.name,
    val readByUids: List<String> = emptyList(),
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class DirectBlockEntry(
    val id: String = "",
    val blockedUid: String = "",
    val username: String = "",
    val displayName: String = "",
    val reason: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

data class DirectRestrictedEntry(
    val id: String = "",
    val restrictedUid: String = "",
    val username: String = "",
    val displayName: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

data class DirectConnectionEntry(
    val id: String = "",
    val targetUid: String = "",
    val username: String = "",
    val displayName: String = "",
    val status: String = "CONNECTED",
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class DirectFavoriteProfileEntry(
    val profileId: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

data class DirectRecentProfileEntry(
    val profileId: String = "",
    val viewedAtMs: Long = System.currentTimeMillis()
)

data class DirectBookmarkEntry(
    val id: String = "",
    val conversationId: String = "",
    val messageId: String = "",
    val senderName: String = "",
    val preview: String = "",
    val messageType: String = MessageType.TEXT.name,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class DirectReportRecord(
    val id: String = "",
    val reporterUid: String = "",
    val reportedUid: String = "",
    val reportedName: String = "",
    val conversationId: String = "",
    val messageId: String = "",
    val reason: String = DirectReportReason.OTHER.name,
    val details: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

data class DirectSecurityEvent(
    val id: String = "",
    val title: String = "",
    val detail: String = "",
    val severity: String = "INFO",
    val createdAtMs: Long = System.currentTimeMillis()
)

data class DirectErrorLogEntry(
    val id: String = "",
    val operation: String = "",
    val target: String = "",
    val message: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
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
    val lockScreenPrivacyHidden: Boolean,
    val localOnlyMode: Boolean = true,
    val lastAlertSummary: String
)

data class DirectDiagnosticsSnapshot(
    val profileCount: Int = 0,
    val conversationCount: Int = 0,
    val messageCount: Int = 0,
    val unreadConversationCount: Int = 0,
    val photoCount: Int = 0,
    val videoCount: Int = 0,
    val voiceCount: Int = 0,
    val bookmarkCount: Int = 0,
    val reportCount: Int = 0,
    val blockCount: Int = 0,
    val databaseSizeBytes: Long = 0L,
    val mediaStorageBytes: Long = 0L,
    val voiceStorageBytes: Long = 0L,
    val cacheSizeBytes: Long = 0L,
    val dbIntegrityOk: Boolean = true,
    val dbIntegrityMessage: String = "Not checked",
    val orphanMediaCount: Int = 0,
    val orphanMediaBytes: Long = 0L,
    val recentErrors: List<DirectErrorLogEntry> = emptyList(),
    val generatedAtMs: Long = System.currentTimeMillis()
)

enum class BackupConflictMode(val label: String, val description: String) {
    SKIP_EXISTING("Skip Duplicates", "Keep existing local rows untouched"),
    REPLACE_EXISTING("Replace Existing", "Overwrite matching local IDs with backup data")
}

data class DirectBackupPreview(
    val fileName: String,
    val formatVersion: Int,
    val exportedAtMs: Long,
    val appVersion: String,
    val sha256Checksum: String,
    val checksumValid: Boolean,
    val profileCount: Int,
    val conversationCount: Int,
    val messageCount: Int,
    val settingsCount: Int,
    val mediaFileCount: Int,
    val duplicateConversationCount: Int,
    val duplicateMessageCount: Int,
    val rawFilePath: String,
    val warnings: List<String> = emptyList()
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

object DirectPrivacyEvaluator {
    fun canStartConversation(
        target: DirectUserProfile,
        isBlocked: Boolean,
        isConnected: Boolean
    ): Pair<Boolean, RequestState> {
        if (isBlocked || target.deactivated) return false to RequestState.DECLINED
        return when (MessagePermission.fromRaw(target.allowMessageRequests)) {
            MessagePermission.EVERYONE -> true to RequestState.ACCEPTED
            MessagePermission.CONNECTIONS_ONLY -> {
                if (isConnected) true to RequestState.ACCEPTED else true to RequestState.PENDING
            }
            MessagePermission.NOBODY -> false to RequestState.DECLINED
        }
    }

    fun visibleBioForViewer(target: DirectUserProfile, isSelf: Boolean, isConnected: Boolean): String {
        if (isSelf || target.visibility == ProfileVisibility.PUBLIC.name || isConnected) {
            return target.bio
        }
        return "Private local profile — connect or accept a request to view details."
    }
}

fun buildDirectConversationId(uidA: String, uidB: String): String {
    val pair = listOf(uidA, uidB).sorted()
    return "${pair[0]}_${pair[1]}"
}
