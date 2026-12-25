package com.example.data.direct

import android.content.Context
import android.os.Build
import com.example.R
import com.example.model.ConversationType
import com.example.model.DirectActivityType
import com.example.model.DirectBlockEntry
import com.example.model.DirectBookmarkEntry
import com.example.model.DirectConnectionEntry
import com.example.model.DirectConversation
import com.example.model.DirectConversationPresence
import com.example.model.DirectDeviceSession
import com.example.model.DirectGlobalPresence
import com.example.model.DirectMessage
import com.example.model.DirectReportReason
import com.example.model.DirectRestrictedEntry
import com.example.model.DirectSecurityEvent
import com.example.model.DirectUserProfile
import com.example.model.DirectUsernameValidator
import com.example.model.MediaQuality
import com.example.model.MessagePermission
import com.example.model.MessageStatus
import com.example.model.MessageType
import com.example.model.ProfileVisibility
import com.example.model.RequestState
import com.example.model.buildDirectConversationId
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class DirectRepository(private val appContext: Context) {
    private val db: FirebaseFirestore by lazy {
        val dbId = appContext.getString(R.string.firestore_database_id)
        FirebaseFirestore.getInstance(dbId)
    }

    private val auth get() = run {
        if (com.google.firebase.FirebaseApp.getApps(appContext).isEmpty()) {
            error("Firebase is not configured in this build.")
        }
        Firebase.auth
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: error("Sign in with Google to use MetaTools Direct.")

    private fun cleanMap(raw: Map<String, Any?>): Map<String, Any> =
        raw.filterValues { it != null }.mapValues { it.value!! }

    // ─── Profiles & Usernames ────────────────────────────────────────────────────

    fun observeMyProfile(uid: String): Flow<DirectUserProfile?> =
        db.collection("publicProfiles").document(uid)
            .snapshots()
            .map { snap ->
                if (!snap.exists()) null
                else snap.toObject(DirectUserProfile::class.java)
            }

    suspend fun getProfile(uid: String): Result<DirectUserProfile?> = runCatching {
        val snap = db.collection("publicProfiles").document(uid).get().await()
        if (!snap.exists()) null else snap.toObject(DirectUserProfile::class.java)
    }.onFailure { DirectErrorHandler.handleFirestoreError(it, OperationType.GET, "publicProfiles/$uid") }

    suspend fun isUsernameAvailable(rawUsername: String): Result<Boolean> = runCatching {
        val uid = requireUserId()
        val normalized = DirectUsernameValidator.normalize(rawUsername)
        val err = DirectUsernameValidator.validate(normalized)
        if (err != null) error(err)
        val snap = db.collection("usernames").document(normalized).get().await()
        if (!snap.exists()) true
        else snap.getString("ownerUid") == uid
    }.onFailure {
        DirectErrorHandler.handleFirestoreError(it, OperationType.GET, "usernames/$rawUsername")
    }

    suspend fun saveProfileWithUsername(
        displayName: String,
        rawUsername: String,
        bio: String,
        avatarBase64: String,
        visibility: ProfileVisibility,
        discoverable: Boolean,
        showOnlineStatus: Boolean,
        showLastSeen: Boolean,
        showTypingIndicator: Boolean,
        showActivityStatus: Boolean,
        allowMessageRequests: MessagePermission,
        readReceiptsEnabled: Boolean,
        minorSafeMode: Boolean,
        deactivated: Boolean = false
    ): Result<DirectUserProfile> = runCatching {
        val uid = requireUserId()
        val normalized = DirectUsernameValidator.normalize(rawUsername)
        DirectUsernameValidator.validate(normalized)?.let { error(it) }
        val cleanName = displayName.trim().take(60)
        require(cleanName.isNotEmpty()) { "Display name cannot be empty." }

        val profileRef = db.collection("publicProfiles").document(uid)
        val newUsernameRef = db.collection("usernames").document(normalized)

        db.runTransaction { tx ->
            val currentProfile = tx.get(profileRef)
            val oldUsername = currentProfile.getString("username").orEmpty()
            val targetClaim = tx.get(newUsernameRef)
            if (targetClaim.exists() && targetClaim.getString("ownerUid") != uid) {
                error("@$normalized is already taken. Try another username.")
            }

            if (oldUsername.isNotBlank() && oldUsername != normalized) {
                val oldRef = db.collection("usernames").document(oldUsername)
                val oldSnap = tx.get(oldRef)
                if (oldSnap.exists() && oldSnap.getString("ownerUid") == uid) {
                    tx.delete(oldRef)
                }
            }

            tx.set(
                newUsernameRef,
                mapOf("ownerUid" to uid, "updatedAt" to FieldValue.serverTimestamp())
            )

            val payload = cleanMap(
                mapOf(
                    "username" to normalized,
                    "displayName" to cleanName,
                    "bio" to bio.trim().take(240),
                    "avatarBase64" to avatarBase64.take(240_000),
                    "visibility" to visibility.name,
                    "discoverable" to (discoverable && !deactivated),
                    "deactivated" to deactivated,
                    "showOnlineStatus" to showOnlineStatus,
                    "showLastSeen" to showLastSeen,
                    "showTypingIndicator" to showTypingIndicator,
                    "showActivityStatus" to showActivityStatus,
                    "allowMessageRequests" to allowMessageRequests.name,
                    "readReceiptsEnabled" to readReceiptsEnabled,
                    "minorSafeMode" to minorSafeMode,
                    "appVersion" to "3.42.76",
                    "createdAt" to if (currentProfile.exists()) currentProfile.getTimestamp("createdAt") else FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            tx.set(profileRef, payload)
        }.await()

        DirectUserProfile(
            id = uid,
            username = normalized,
            displayName = cleanName,
            bio = bio.trim().take(240),
            avatarBase64 = avatarBase64,
            visibility = visibility.name,
            discoverable = discoverable && !deactivated,
            deactivated = deactivated,
            showOnlineStatus = showOnlineStatus,
            showLastSeen = showLastSeen,
            showTypingIndicator = showTypingIndicator,
            showActivityStatus = showActivityStatus,
            allowMessageRequests = allowMessageRequests.name,
            readReceiptsEnabled = readReceiptsEnabled,
            minorSafeMode = minorSafeMode
        )
    }.onFailure {
        DirectErrorHandler.handleFirestoreError(it, OperationType.WRITE, "publicProfiles")
    }

    suspend fun searchDiscoverableProfiles(query: String): Result<List<DirectUserProfile>> = runCatching {
        val uid = requireUserId()
        val snap = db.collection("publicProfiles")
            .whereEqualTo("discoverable", true)
            .whereEqualTo("deactivated", false)
            .limit(50)
            .get()
            .await()
        val q = query.trim().lowercase().removePrefix("@")
        snap.documents
            .mapNotNull { it.toObject(DirectUserProfile::class.java) }
            .filter { it.id != uid }
            .filter { profile ->
                q.isEmpty() ||
                    profile.username.lowercase().contains(q) ||
                    profile.displayName.lowercase().contains(q)
            }
    }.onFailure {
        DirectErrorHandler.handleFirestoreError(it, OperationType.LIST, "publicProfiles")
    }

    // ─── Private Settings Mirror ─────────────────────────────────────────────────

    suspend fun syncPrivatePreferences(overridesJson: String, totalCount: Int, minorSafeMode: Boolean): Result<Unit> = runCatching {
        val uid = requireUserId()
        val ref = db.collection("users").document(uid).collection("private").document("settings")
        val existing = ref.get().await()
        val data = cleanMap(
            mapOf(
                "preferencesJson" to overridesJson.take(240_000),
                "preferencesCount" to totalCount.coerceIn(0, 5000),
                "minorSafeMode" to minorSafeMode,
                "privacyAccepted" to true,
                "createdAt" to if (existing.exists()) existing.getTimestamp("createdAt") else FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        ref.set(data).await()
        Unit
    }.onFailure {
        DirectErrorHandler.handleFirestoreError(it, OperationType.WRITE, "users/private/settings")
    }

    // ─── Safety Collections (Blocks / Restricted / Connections / Bookmarks / Sessions / Events) ─

    fun observeBlocks(uid: String): Flow<List<DirectBlockEntry>> =
        db.collection("users").document(uid).collection("blocks")
            .snapshots()
            .map { snap -> snap.documents.mapNotNull { it.toObject(DirectBlockEntry::class.java) } }

    suspend fun blockUser(targetUid: String, username: String, displayName: String, reason: String = ""): Result<Unit> = runCatching {
        val uid = requireUserId()
        val data = cleanMap(
            mapOf(
                "blockedUid" to targetUid,
                "username" to username.take(30),
                "displayName" to displayName.take(60),
                "reason" to reason.take(200),
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        db.collection("users").document(uid).collection("blocks").document(targetUid).set(data).await()
        logSecurityEvent("Account blocked", "Blocked @$username", "WARNING")
        Unit
    }.onFailure {
        DirectErrorHandler.handleFirestoreError(it, OperationType.WRITE, "users/blocks/$targetUid")
    }

    suspend fun unblockUser(targetUid: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        db.collection("users").document(uid).collection("blocks").document(targetUid).delete().await()
        Unit
    }.onFailure {
        DirectErrorHandler.handleFirestoreError(it, OperationType.DELETE, "users/blocks/$targetUid")
    }

    fun observeRestricted(uid: String): Flow<List<DirectRestrictedEntry>> =
        db.collection("users").document(uid).collection("restricted")
            .snapshots()
            .map { snap -> snap.documents.mapNotNull { it.toObject(DirectRestrictedEntry::class.java) } }

    suspend fun restrictUser(targetUid: String, username: String, displayName: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        val data = cleanMap(
            mapOf(
                "restrictedUid" to targetUid,
                "username" to username.take(30),
                "displayName" to displayName.take(60),
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        db.collection("users").document(uid).collection("restricted").document(targetUid).set(data).await()
        Unit
    }.onFailure {
        DirectErrorHandler.handleFirestoreError(it, OperationType.WRITE, "users/restricted/$targetUid")
    }

    suspend fun unrestrictUser(targetUid: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        db.collection("users").document(uid).collection("restricted").document(targetUid).delete().await()
        Unit
    }.onFailure {
        DirectErrorHandler.handleFirestoreError(it, OperationType.DELETE, "users/restricted/$targetUid")
    }

    fun observeConnections(uid: String): Flow<List<DirectConnectionEntry>> =
        db.collection("users").document(uid).collection("connections")
            .snapshots()
            .map { snap -> snap.documents.mapNotNull { it.toObject(DirectConnectionEntry::class.java) } }

    suspend fun setConnection(targetUid: String, username: String, displayName: String, status: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        db.collection("users").document(uid).collection("connections").document(targetUid)
            .set(
                mapOf(
                    "targetUid" to targetUid,
                    "username" to username.take(30),
                    "displayName" to displayName.take(60),
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Unit
    }.onFailure {
        DirectErrorHandler.handleFirestoreError(it, OperationType.WRITE, "users/connections/$targetUid")
    }

    fun observeBookmarks(uid: String): Flow<List<DirectBookmarkEntry>> =
        db.collection("users").document(uid).collection("bookmarks")
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { it.toObject(DirectBookmarkEntry::class.java) }
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }

    suspend fun bookmarkMessage(conversationId: String, message: DirectMessage, senderName: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        val id = "${conversationId}_${message.id}".take(120)
        db.collection("users").document(uid).collection("bookmarks").document(id)
            .set(
                mapOf(
                    "conversationId" to conversationId,
                    "messageId" to message.id,
                    "senderName" to senderName.take(60),
                    "preview" to (message.text.ifBlank { message.type }).take(300),
                    "messageType" to message.type,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Unit
    }.onFailure {
        DirectErrorHandler.handleFirestoreError(it, OperationType.CREATE, "users/bookmarks")
    }

    suspend fun registerCurrentSession(sessionId: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        val ref = db.collection("users").document(uid).collection("sessions").document(sessionId)
        val snap = ref.get().await()
        val label = "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(80).ifBlank { "Android Device" }
        val payload = cleanMap(
            mapOf(
                "deviceLabel" to label,
                "appVersion" to "3.42.76",
                "revoked" to false,
                "lastActiveAt" to FieldValue.serverTimestamp(),
                "createdAt" to if (snap.exists()) snap.getTimestamp("createdAt") else FieldValue.serverTimestamp()
            )
        )
        ref.set(payload).await()
        Unit
    }.onFailure {
        DirectErrorHandler.handleFirestoreError(it, OperationType.WRITE, "users/sessions/$sessionId")
    }

    fun observeSessions(uid: String): Flow<List<DirectDeviceSession>> =
        db.collection("users").document(uid).collection("sessions")
            .snapshots()
            .map { snap -> snap.documents.mapNotNull { it.toObject(DirectDeviceSession::class.java) } }

    suspend fun revokeSession(sessionId: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        db.collection("users").document(uid).collection("sessions").document(sessionId)
            .update("revoked", true, "lastActiveAt", FieldValue.serverTimestamp()).await()
        logSecurityEvent("Session revoked", "Marked session $sessionId as revoked.", "INFO")
        Unit
    }.onFailure {
        DirectErrorHandler.handleFirestoreError(it, OperationType.UPDATE, "users/sessions/$sessionId")
    }

    fun observeSecurityEvents(uid: String): Flow<List<DirectSecurityEvent>> =
        db.collection("users").document(uid).collection("securityEvents")
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { it.toObject(DirectSecurityEvent::class.java) }
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }

    suspend fun logSecurityEvent(title: String, detail: String, severity: String = "INFO"): Result<Unit> = runCatching {
        val uid = requireUserId()
        db.collection("users").document(uid).collection("securityEvents").document()
            .set(
                mapOf(
                    "title" to title.take(100),
                    "detail" to detail.take(300),
                    "severity" to severity,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Unit
    }.onFailure {
        DirectErrorHandler.handleFirestoreError(it, OperationType.CREATE, "users/securityEvents")
    }

    suspend fun submitReport(
        reportedUid: String,
        reason: DirectReportReason,
        details: String,
        conversationId: String = "",
        messageId: String = ""
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val data = cleanMap(
            mapOf(
                "reporterUid" to uid,
                "reportedUid" to reportedUid,
                "conversationId" to conversationId.takeIf { it.isNotBlank() },
                "messageId" to messageId.takeIf { it.isNotBlank() },
                "reason" to reason.name,
                "details" to details.trim().take(1000),
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        db.collection("reports").document().set(data).await()
        logSecurityEvent("Report submitted", "Reported user for ${reason.label}", "INFO")
        Unit
    }.onFailure {
        DirectErrorHandler.handleFirestoreError(it, OperationType.CREATE, "reports")
    }

    // ─── Presence ────────────────────────────────────────────────────────────────

    suspend fun updateGlobalPresence(online: Boolean, visible: Boolean, activity: String = "Active"): Result<Unit> = runCatching {
        val uid = requireUserId()
        db.collection("presence").document(uid).set(
            mapOf(
                "online" to online,
                "visible" to visible,
                "activity" to activity.take(40),
                "lastSeenAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Unit
    }.onFailure {
        DirectErrorHandler.handleFirestoreError(it, OperationType.WRITE, "presence/current")
    }

    fun observeVisiblePresence(): Flow<Map<String, DirectGlobalPresence>> =
        db.collection("presence")
            .whereEqualTo("visible", true)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    doc.toObject(DirectGlobalPresence::class.java)?.let { doc.id to it }
                }.toMap()
            }

    suspend fun updateChatActivity(conversationId: String, memberUids: List<String>, activity: DirectActivityType): Result<Unit> = runCatching {
        val uid = requireUserId()
        db.collection("conversations").document(conversationId)
            .collection("presence").document(uid)
            .set(
                mapOf(
                    "memberUids" to memberUids,
                    "uid" to uid,
                    "activity" to activity.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Unit
    }.onFailure {
        DirectErrorHandler.handleFirestoreError(it, OperationType.WRITE, "conversations/$conversationId/presence")
    }

    fun observeChatPresence(conversationId: String, myUid: String): Flow<List<DirectConversationPresence>> =
        if (conversationId.isBlank()) emptyFlow()
        else db.collection("conversations").document(conversationId)
            .collection("presence")
            .whereArrayContains("memberUids", myUid)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull {
                    it.toObject(DirectConversationPresence::class.java)
                }.filter { it.uid != myUid }
            }

    // ─── Conversations ───────────────────────────────────────────────────────────

    fun observeConversations(uid: String): Flow<List<DirectConversation>> =
        db.collection("conversations")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    doc.toObject(DirectConversation::class.java)
                }.sortedByDescending { conv ->
                    val ts = conv.lastMessageAt ?: conv.updatedAt ?: conv.createdAt
                    ts?.toDate()?.time ?: 0L
                }
            }

    suspend fun getOrCreateDirectConversation(
        myProfile: DirectUserProfile,
        peerProfile: DirectUserProfile,
        isConnected: Boolean
    ): Result<DirectConversation> = runCatching {
        val uid = requireUserId()
        val cid = buildDirectConversationId(uid, peerProfile.id)
        val ref = db.collection("conversations").document(cid)
        val existing = ref.get().await()
        if (existing.exists()) {
            return@runCatching existing.toObject(DirectConversation::class.java)
                ?: error("Unable to open conversation.")
        }
        val initialRequest = when (MessagePermission.fromRaw(peerProfile.allowMessageRequests)) {
            MessagePermission.EVERYONE -> RequestState.ACCEPTED
            MessagePermission.CONNECTIONS_ONLY -> if (isConnected) RequestState.ACCEPTED else RequestState.PENDING
            MessagePermission.NOBODY -> RequestState.PENDING
        }
        val members = listOf(uid, peerProfile.id).sorted()
        val names = mapOf(
            uid to myProfile.displayName.ifBlank { "MetaTools User" },
            peerProfile.id to peerProfile.displayName.ifBlank { "MetaTools User" }
        )
        val usernames = mapOf(
            uid to myProfile.username,
            peerProfile.id to peerProfile.username
        )
        val avatars = mapOf(
            uid to myProfile.avatarBase64.take(20_000),
            peerProfile.id to peerProfile.avatarBase64.take(20_000)
        )
        val payload = mapOf(
            "type" to ConversationType.DIRECT.name,
            "memberUids" to members,
            "memberNames" to names,
            "memberUsernames" to usernames,
            "memberAvatars" to avatars,
            "requestState" to initialRequest.name,
            "initiatorUid" to uid,
            "unreadCounts" to mapOf(uid to 0L, peerProfile.id to 0L),
            "mutedByUids" to emptyList<String>(),
            "pinnedByUids" to emptyList<String>(),
            "archivedByUids" to emptyList<String>(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        ref.set(payload).await()
        DirectConversation(
            id = cid,
            type = ConversationType.DIRECT.name,
            memberUids = members,
            memberNames = names,
            memberUsernames = usernames,
            memberAvatars = avatars,
            requestState = initialRequest.name,
            initiatorUid = uid
        )
    }.onFailure {
        DirectErrorHandler.handleFirestoreError(it, OperationType.WRITE, "conversations")
    }

    suspend fun updateConversationRequestState(conversationId: String, state: RequestState): Result<Unit> = runCatching {
        db.collection("conversations").document(conversationId)
            .update("requestState", state.name, "updatedAt", FieldValue.serverTimestamp()).await()
        Unit
    }.onFailure {
        DirectErrorHandler.handleFirestoreError(it, OperationType.UPDATE, "conversations/$conversationId")
    }

    suspend fun toggleConversationListFlag(conversation: DirectConversation, field: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        val currentList = when (field) {
            "mutedByUids" -> conversation.mutedByUids
            "pinnedByUids" -> conversation.pinnedByUids
            "archivedByUids" -> conversation.archivedByUids
            else -> error("Invalid conversation flag")
        }
        val next = if (uid in currentList) currentList - uid else currentList + uid
        db.collection("conversations").document(conversation.id)
            .update(field, next, "updatedAt", FieldValue.serverTimestamp()).await()
        Unit
    }.onFailure {
        DirectErrorHandler.handleFirestoreError(it, OperationType.UPDATE, "conversations/${conversation.id}")
    }

    suspend fun setUnreadCount(conversation: DirectConversation, targetUid: String, count: Long): Result<Unit> = runCatching {
        val updated = conversation.unreadCounts.toMutableMap().apply { put(targetUid, count.coerceAtLeast(0L)) }
        db.collection("conversations").document(conversation.id)
            .update("unreadCounts", updated, "updatedAt", FieldValue.serverTimestamp()).await()
        Unit
    }.onFailure {
        DirectErrorHandler.handleFirestoreError(it, OperationType.UPDATE, "conversations/${conversation.id}")
    }

    suspend fun clearConversationForMe(conversation: DirectConversation): Result<Unit> = runCatching {
        val uid = requireUserId()
        val map = conversation.clearedAtByUid.toMutableMap().apply { put(uid, System.currentTimeMillis()) }
        db.collection("conversations").document(conversation.id)
            .update("clearedAtByUid", map, "updatedAt", FieldValue.serverTimestamp()).await()
        Unit
    }.onFailure {
        DirectErrorHandler.handleFirestoreError(it, OperationType.UPDATE, "conversations/${conversation.id}")
    }

    // ─── Messages ────────────────────────────────────────────────────────────────

    fun observeMessages(conversationId: String, myUid: String, limit: Int): Flow<List<DirectMessage>> =
        if (conversationId.isBlank()) emptyFlow()
        else db.collection("conversations").document(conversationId)
            .collection("messages")
            .whereArrayContains("memberUids", myUid)
            .limit(limit.toLong())
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    doc.toObject(DirectMessage::class.java)?.let { msg ->
                        if (msg.createdAt == null) {
                            msg.copy(createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
                        } else msg
                    }
                }.sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
            }

    suspend fun sendMessage(
        conversation: DirectConversation,
        type: MessageType,
        text: String,
        mediaPayload: EncodedMediaPayload? = null,
        mediaQuality: MediaQuality = MediaQuality.HD,
        mediaDurationMs: Long = 0L,
        replyToMessage: DirectMessage? = null,
        forwardedFrom: String = "",
        clientTempId: String = UUID.randomUUID().toString()
    ): Result<DirectMessage> = runCatching {
        val uid = requireUserId()
        val peerUid = conversation.peerUid(uid)
        val msgRef = db.collection("conversations").document(conversation.id)
            .collection("messages").document(clientTempId)

        val safeText = text.trim().take(4000)
        val payload = cleanMap(
            mapOf(
                "conversationId" to conversation.id,
                "memberUids" to conversation.memberUids,
                "senderUid" to uid,
                "clientTempId" to clientTempId.take(80),
                "type" to type.name,
                "text" to safeText,
                "mediaQuality" to mediaQuality.name,
                "mediaMimeType" to mediaPayload?.mimeType,
                "mediaFileName" to mediaPayload?.fileName?.take(160),
                "mediaSizeBytes" to mediaPayload?.sizeBytes,
                "mediaDurationMs" to mediaDurationMs.takeIf { it > 0L },
                "mediaBase64" to mediaPayload?.mediaBase64?.takeIf { it.isNotBlank() },
                "mediaThumbBase64" to mediaPayload?.thumbBase64?.takeIf { it.isNotBlank() },
                "mediaStorageNote" to mediaPayload?.storageNote?.takeIf { it.isNotBlank() },
                "replyToMessageId" to replyToMessage?.id?.takeIf { it.isNotBlank() },
                "replyToPreview" to replyToMessage?.let { (it.text.ifBlank { it.type }).take(240) },
                "forwardedFrom" to forwardedFrom.takeIf { it.isNotBlank() },
                "edited" to false,
                "deletedForEveryone" to false,
                "deletedForUids" to emptyList<String>(),
                "pinned" to false,
                "reactions" to emptyMap<String, String>(),
                "status" to MessageStatus.SENT.name,
                "deliveredToUids" to listOf(uid),
                "readByUids" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        msgRef.set(payload, SetOptions.merge()).await()

        val preview = when (type) {
            MessageType.PHOTO -> if (safeText.isNotBlank()) "📷 $safeText" else "📷 Photo"
            MessageType.VIDEO -> if (safeText.isNotBlank()) "🎥 $safeText" else "🎥 Video"
            MessageType.VOICE -> "🎤 Voice message"
            else -> safeText
        }.take(300)

        val nextUnread = conversation.unreadCounts.toMutableMap().apply {
            put(uid, 0L)
            if (peerUid != uid) put(peerUid, (this[peerUid] ?: 0L) + 1L)
        }
        db.collection("conversations").document(conversation.id).update(
            mapOf(
                "lastMessageId" to msgRef.id,
                "lastMessagePreview" to preview,
                "lastMessageSenderUid" to uid,
                "lastMessageType" to type.name,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "unreadCounts" to nextUnread,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        DirectMessage(
            id = msgRef.id,
            conversationId = conversation.id,
            memberUids = conversation.memberUids,
            senderUid = uid,
            clientTempId = clientTempId,
            type = type.name,
            text = safeText,
            mediaQuality = mediaQuality.name,
            status = MessageStatus.SENT.name
        )
    }.onFailure {
        DirectErrorHandler.handleFirestoreError(it, OperationType.CREATE, "conversations/${conversation.id}/messages")
    }

    suspend fun editMessageText(conversationId: String, messageId: String, newText: String): Result<Unit> = runCatching {
        db.collection("conversations").document(conversationId)
            .collection("messages").document(messageId)
            .update(
                mapOf(
                    "text" to newText.trim().take(4000),
                    "edited" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Unit
    }.onFailure {
        DirectErrorHandler.handleFirestoreError(it, OperationType.UPDATE, "conversations/$conversationId/messages/$messageId")
    }

    suspend fun deleteMessageForEveryone(conversationId: String, messageId: String): Result<Unit> = runCatching {
        db.collection("conversations").document(conversationId)
            .collection("messages").document(messageId)
            .update(
                mapOf(
                    "deletedForEveryone" to true,
                    "text" to "",
                    "mediaBase64" to "",
                    "mediaThumbBase64" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Unit
    }.onFailure {
        DirectErrorHandler.handleFirestoreError(it, OperationType.UPDATE, "conversations/$conversationId/messages/$messageId")
    }

    suspend fun deleteMessageForMe(conversationId: String, message: DirectMessage): Result<Unit> = runCatching {
        val uid = requireUserId()
        val updated = (message.deletedForUids + uid).distinct()
        db.collection("conversations").document(conversationId)
            .collection("messages").document(message.id)
            .update(
                mapOf(
                    "deletedForUids" to updated,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Unit
    }.onFailure {
        DirectErrorHandler.handleFirestoreError(it, OperationType.UPDATE, "conversations/$conversationId/messages/${message.id}")
    }

    suspend fun toggleReaction(conversationId: String, message: DirectMessage, emoji: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        val next = message.reactions.toMutableMap()
        if (next[uid] == emoji) next.remove(uid) else next[uid] = emoji
        db.collection("conversations").document(conversationId)
            .collection("messages").document(message.id)
            .update(
                mapOf(
                    "reactions" to next,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Unit
    }.onFailure {
        DirectErrorHandler.handleFirestoreError(it, OperationType.UPDATE, "conversations/$conversationId/messages/${message.id}")
    }

    suspend fun togglePinMessage(conversationId: String, message: DirectMessage): Result<Unit> = runCatching {
        db.collection("conversations").document(conversationId)
            .collection("messages").document(message.id)
            .update(
                mapOf(
                    "pinned" to !message.pinned,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Unit
    }.onFailure {
        DirectErrorHandler.handleFirestoreError(it, OperationType.UPDATE, "conversations/$conversationId/messages/${message.id}")
    }

    suspend fun markMessageRead(conversationId: String, message: DirectMessage): Result<Unit> = runCatching {
        val uid = requireUserId()
        if (uid in message.readByUids) return@runCatching
        val delivered = (message.deliveredToUids + uid).distinct()
        val read = (message.readByUids + uid).distinct()
        db.collection("conversations").document(conversationId)
            .collection("messages").document(message.id)
            .update(
                mapOf(
                    "status" to MessageStatus.READ.name,
                    "deliveredToUids" to delivered,
                    "readByUids" to read,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Unit
    }.onFailure {
        DirectErrorHandler.handleFirestoreError(it, OperationType.UPDATE, "conversations/$conversationId/messages/${message.id}")
    }
}
