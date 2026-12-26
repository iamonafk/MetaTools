package com.example.data.direct

import android.content.Context
import androidx.room.withTransaction
import com.example.data.LocalProfileStore
import com.example.data.direct.db.DirectLocalDatabase
import com.example.data.direct.db.LocalBlockEntity
import com.example.data.direct.db.LocalBookmarkEntity
import com.example.data.direct.db.LocalConnectionEntity
import com.example.data.direct.db.LocalConversationEntity
import com.example.data.direct.db.LocalDirectProfileEntity
import com.example.data.direct.db.LocalErrorLogEntity
import com.example.data.direct.db.LocalFavoriteProfileEntity
import com.example.data.direct.db.LocalMessageEntity
import com.example.data.direct.db.LocalRecentProfileEntity
import com.example.data.direct.db.LocalReportEntity
import com.example.data.direct.db.LocalRestrictedEntity
import com.example.data.direct.db.LocalSecurityEventEntity
import com.example.model.BackupConflictMode
import com.example.model.ConversationType
import com.example.model.DirectBackupPreview
import com.example.model.DirectBlockEntry
import com.example.model.DirectBookmarkEntry
import com.example.model.DirectConnectionEntry
import com.example.model.DirectConversation
import com.example.model.DirectDiagnosticsSnapshot
import com.example.model.DirectFavoriteProfileEntry
import com.example.model.DirectMessage
import com.example.model.DirectPrivacyEvaluator
import com.example.model.DirectRecentProfileEntry
import com.example.model.DirectReportReason
import com.example.model.DirectReportRecord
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * 100% local repository for MetaTools Direct backed by Room + LocalProfileStore + DataStore.
 * Zero Firebase, zero cloud authentication, zero remote server calls.
 */
class DirectRepository(private val appContext: Context) {
    val db: DirectLocalDatabase = DirectLocalDatabase.getInstance(appContext)
    private val dao = db.directDao()

    companion object {
        const val PRIMARY_PROFILE_ID = "local_primary_metatools_user"
    }

    private suspend fun recordDbError(error: Throwable, op: OperationType, target: String): String {
        val msg = DirectErrorHandler.recordLocalError(error, op, target)
        runCatching {
            dao.insertErrorLog(
                LocalErrorLogEntity(
                    id = "err_${UUID.randomUUID()}",
                    operation = op.name,
                    target = target,
                    message = msg,
                    createdAtMs = System.currentTimeMillis()
                )
            )
        }
        return msg
    }

    // ─── Single Identity Source: Sync with LocalProfileStore ─────────────────────

    suspend fun ensurePrimaryProfileSynced(): DirectUserProfile {
        LocalProfileStore.ensureLoaded(appContext)
        val local = LocalProfileStore.profile.value
        val existing = dao.getProfileById(PRIMARY_PROFILE_ID)?.toModel()
        val displayName = local.displayName.trim().ifBlank { existing?.displayName.orEmpty().ifBlank { "MetaTools User" } }
        val rawHandle = local.username.trim().ifBlank { existing?.username.orEmpty().ifBlank { "metatools.local" } }
        val normalized = DirectUsernameValidator.normalize(rawHandle).ifBlank { "metatools.local" }
        val avatarPath = local.avatarFilePath?.takeIf { File(it).exists() } ?: existing?.avatarFilePath.orEmpty()
        val now = System.currentTimeMillis()

        val updated = (existing ?: DirectUserProfile(
            id = PRIMARY_PROFILE_ID,
            isPrimaryIdentity = true,
            visibility = ProfileVisibility.PUBLIC.name,
            discoverable = true,
            allowMessageRequests = MessagePermission.EVERYONE.name,
            readReceiptsEnabled = true,
            minorSafeMode = true,
            createdAtMs = now
        )).copy(
            displayName = displayName,
            username = normalized,
            avatarFilePath = avatarPath,
            avatarPresetIndex = local.avatarPresetIndex,
            isPrimaryIdentity = true,
            deactivated = false,
            updatedAtMs = now
        )

        val changed = existing == null ||
            existing.displayName != updated.displayName ||
            existing.username != updated.username ||
            existing.avatarFilePath != updated.avatarFilePath ||
            existing.avatarPresetIndex != updated.avatarPresetIndex

        if (changed) {
            db.withTransaction {
                dao.upsertProfile(LocalDirectProfileEntity.fromModel(updated))
                propagateProfileToConversations(updated)
            }
        }
        return updated
    }

    private suspend fun propagateProfileToConversations(profile: DirectUserProfile) {
        val allConvs = dao.getAllConversations()
        allConvs.forEach { entity ->
            val conv = entity.toModel()
            if (profile.id in conv.memberUids) {
                val updated = conv.copy(
                    memberNames = conv.memberNames.toMutableMap().apply { put(profile.id, profile.displayName) },
                    memberUsernames = conv.memberUsernames.toMutableMap().apply { put(profile.id, profile.username) },
                    memberAvatars = conv.memberAvatars.toMutableMap().apply { put(profile.id, profile.avatarFilePath) }
                )
                dao.upsertConversation(LocalConversationEntity.fromModel(updated))
            }
        }
    }

    fun observeAllProfiles(): Flow<List<DirectUserProfile>> =
        dao.observeAllProfiles().map { list -> list.map { it.toModel() } }

    suspend fun getAllProfiles(): List<DirectUserProfile> =
        dao.getAllProfiles().map { it.toModel() }

    suspend fun getProfileById(id: String): DirectUserProfile? =
        dao.getProfileById(id)?.toModel()

    suspend fun isUsernameAvailable(rawUsername: String, currentProfileId: String): Result<Boolean> = runCatching {
        val normalized = DirectUsernameValidator.normalize(rawUsername)
        DirectUsernameValidator.validate(normalized)?.let { error(it) }
        val owner = dao.getProfileByUsername(normalized)
        owner == null || owner.id == currentProfileId
    }

    suspend fun saveProfile(
        profileId: String,
        displayName: String,
        rawUsername: String,
        bio: String,
        avatarFilePath: String,
        avatarPresetIndex: Int,
        visibility: ProfileVisibility,
        discoverable: Boolean,
        allowMessageRequests: MessagePermission,
        readReceiptsEnabled: Boolean,
        minorSafeMode: Boolean,
        deactivated: Boolean = false
    ): Result<DirectUserProfile> = runCatching {
        val normalized = DirectUsernameValidator.normalize(rawUsername)
        DirectUsernameValidator.validate(normalized)?.let { error(it) }
        val cleanName = displayName.trim().take(60)
        require(cleanName.isNotEmpty()) { "Display name cannot be empty." }

        val existingOwner = dao.getProfileByUsername(normalized)
        if (existingOwner != null && existingOwner.id != profileId) {
            error("@$normalized is already used by another local profile.")
        }

        val existing = dao.getProfileById(profileId)?.toModel()
        val now = System.currentTimeMillis()
        val updated = DirectUserProfile(
            id = profileId,
            username = normalized,
            displayName = cleanName,
            bio = bio.trim().take(240),
            avatarFilePath = avatarFilePath,
            avatarPresetIndex = avatarPresetIndex,
            isPrimaryIdentity = (profileId == PRIMARY_PROFILE_ID) || (existing?.isPrimaryIdentity == true),
            visibility = visibility.name,
            discoverable = discoverable && !deactivated,
            deactivated = deactivated,
            allowMessageRequests = allowMessageRequests.name,
            readReceiptsEnabled = readReceiptsEnabled,
            minorSafeMode = minorSafeMode,
            createdAtMs = existing?.createdAtMs ?: now,
            updatedAtMs = now
        )

        db.withTransaction {
            dao.upsertProfile(LocalDirectProfileEntity.fromModel(updated))
            propagateProfileToConversations(updated)
        }

        // Keep MetaTools Profile tab identity synchronized when editing the primary profile
        if (updated.isPrimaryIdentity) {
            LocalProfileStore.updateProfile(
                context = appContext,
                displayName = updated.displayName,
                username = updated.username,
                avatarPresetIndex = updated.avatarPresetIndex
            )
            if (avatarFilePath.isBlank()) {
                LocalProfileStore.clearCustomAvatar(appContext)
            }
        }
        updated
    }.onFailure { recordDbError(it, OperationType.WRITE, "local_direct_profiles/$profileId") }

    suspend fun createLocalProfile(
        displayName: String,
        rawUsername: String,
        bio: String,
        visibility: ProfileVisibility,
        allowMessageRequests: MessagePermission
    ): Result<DirectUserProfile> {
        val newId = "local_${UUID.randomUUID().toString().take(12)}"
        return saveProfile(
            profileId = newId,
            displayName = displayName,
            rawUsername = rawUsername,
            bio = bio,
            avatarFilePath = "",
            avatarPresetIndex = (0..5).random(),
            visibility = visibility,
            discoverable = true,
            allowMessageRequests = allowMessageRequests,
            readReceiptsEnabled = true,
            minorSafeMode = true
        )
    }

    suspend fun deleteSecondaryProfile(profileId: String): Result<Unit> = runCatching {
        require(profileId != PRIMARY_PROFILE_ID) { "Cannot delete the primary MetaTools profile." }
        dao.deleteSecondaryProfile(profileId)
    }.onFailure { recordDbError(it, OperationType.DELETE, "local_direct_profiles/$profileId") }

    // ─── Conversations ───────────────────────────────────────────────────────────

    fun observeConversationsForUser(myUid: String): Flow<List<DirectConversation>> =
        dao.observeAllConversations().map { rows ->
            rows.map { it.toModel() }.filter { myUid in it.memberUids }
        }

    suspend fun getOrCreateDirectConversation(
        myProfile: DirectUserProfile,
        peerProfile: DirectUserProfile,
        isBlocked: Boolean,
        isConnected: Boolean
    ): Result<DirectConversation> = runCatching {
        val cid = buildDirectConversationId(myProfile.id, peerProfile.id)
        val existing = dao.getConversationById(cid)?.toModel()
        if (existing != null) {
            return@runCatching existing
        }

        val (allowed, initialRequest) = DirectPrivacyEvaluator.canStartConversation(
            target = peerProfile,
            isBlocked = isBlocked,
            isConnected = isConnected
        )
        if (!allowed) {
            error("Cannot message @${peerProfile.username}: blocked or messaging disabled by profile privacy.")
        }

        val members = listOf(myProfile.id, peerProfile.id).distinct().sorted()
        val now = System.currentTimeMillis()
        val created = DirectConversation(
            id = cid,
            type = ConversationType.DIRECT.name,
            memberUids = members,
            memberNames = mapOf(myProfile.id to myProfile.displayName, peerProfile.id to peerProfile.displayName),
            memberUsernames = mapOf(myProfile.id to myProfile.username, peerProfile.id to peerProfile.username),
            memberAvatars = mapOf(myProfile.id to myProfile.avatarFilePath, peerProfile.id to peerProfile.avatarFilePath),
            requestState = initialRequest.name,
            initiatorUid = myProfile.id,
            unreadCounts = members.associateWith { 0L },
            createdAtMs = now,
            updatedAtMs = now
        )
        dao.upsertConversation(LocalConversationEntity.fromModel(created))
        created
    }.onFailure { recordDbError(it, OperationType.WRITE, "local_conversations") }

    suspend fun updateConversationDraft(conversationId: String, draft: String) {
        runCatching {
            dao.updateDraft(conversationId, draft.take(4000), System.currentTimeMillis())
        }
    }

    suspend fun updateConversationRequestState(conversationId: String, state: RequestState): Result<Unit> = runCatching {
        val conv = dao.getConversationById(conversationId)?.toModel() ?: error("Conversation not found.")
        dao.upsertConversation(LocalConversationEntity.fromModel(conv.copy(requestState = state.name, updatedAtMs = System.currentTimeMillis())))
    }.onFailure { recordDbError(it, OperationType.UPDATE, "local_conversations/$conversationId") }

    suspend fun toggleConversationFlag(myUid: String, conversationId: String, field: String): Result<Unit> = runCatching {
        val conv = dao.getConversationById(conversationId)?.toModel() ?: error("Conversation not found.")
        val updated = when (field) {
            "mutedByUids" -> conv.copy(mutedByUids = toggleUid(conv.mutedByUids, myUid))
            "pinnedByUids" -> conv.copy(pinnedByUids = toggleUid(conv.pinnedByUids, myUid))
            "archivedByUids" -> conv.copy(archivedByUids = toggleUid(conv.archivedByUids, myUid))
            else -> error("Unknown flag")
        }.copy(updatedAtMs = System.currentTimeMillis())
        dao.upsertConversation(LocalConversationEntity.fromModel(updated))
    }.onFailure { recordDbError(it, OperationType.UPDATE, "local_conversations/$conversationId") }

    suspend fun setUnreadCount(conversationId: String, targetUid: String, count: Long): Result<Unit> = runCatching {
        val conv = dao.getConversationById(conversationId)?.toModel() ?: error("Conversation not found.")
        val next = conv.unreadCounts.toMutableMap().apply { put(targetUid, count.coerceAtLeast(0L)) }
        dao.upsertConversation(LocalConversationEntity.fromModel(conv.copy(unreadCounts = next, updatedAtMs = System.currentTimeMillis())))
    }.onFailure { recordDbError(it, OperationType.UPDATE, "local_conversations/$conversationId") }

    suspend fun clearConversationForMe(myUid: String, conversationId: String): Result<Unit> = runCatching {
        val conv = dao.getConversationById(conversationId)?.toModel() ?: error("Conversation not found.")
        val cleared = conv.clearedAtByUid.toMutableMap().apply { put(myUid, System.currentTimeMillis()) }
        val unread = conv.unreadCounts.toMutableMap().apply { put(myUid, 0L) }
        dao.upsertConversation(
            LocalConversationEntity.fromModel(
                conv.copy(
                    clearedAtByUid = cleared,
                    unreadCounts = unread,
                    lastMessagePreview = "",
                    updatedAtMs = System.currentTimeMillis()
                )
            )
        )
    }.onFailure { recordDbError(it, OperationType.UPDATE, "local_conversations/$conversationId") }

    suspend fun deleteConversationPermanently(conversationId: String): Result<Unit> = runCatching {
        val msgs = dao.getMessagesForConversation(conversationId)
        db.withTransaction {
            dao.deleteMessagesByConversation(conversationId)
            dao.deleteConversationById(conversationId)
        }
        msgs.forEach {
            DirectMediaManager.deleteFileSafely(it.mediaLocalPath)
            DirectMediaManager.deleteFileSafely(it.mediaThumbLocalPath)
        }
    }.onFailure { recordDbError(it, OperationType.DELETE, "local_conversations/$conversationId") }

    // ─── Messages ────────────────────────────────────────────────────────────────

    fun observeMessages(conversationId: String, limit: Int): Flow<List<DirectMessage>> =
        if (conversationId.isBlank()) emptyFlow()
        else dao.observeMessages(conversationId, limit).map { rows -> rows.map { it.toModel() } }

    suspend fun searchAllMessages(query: String): List<DirectMessage> {
        if (query.isBlank()) return emptyList()
        return dao.searchAllMessages(query.trim()).map { it.toModel() }
    }

    suspend fun sendMessage(
        myUid: String,
        conversation: DirectConversation,
        type: MessageType,
        text: String,
        mediaPayload: LocalMediaPayload? = null,
        mediaQuality: MediaQuality = MediaQuality.HD,
        mediaDurationMs: Long = 0L,
        replyToMessage: DirectMessage? = null,
        forwardedFrom: String = "",
        clientTempId: String = "msg_${UUID.randomUUID()}"
    ): Result<DirectMessage> = runCatching {
        val now = System.currentTimeMillis()
        val safeText = text.trim().take(4000)
        val peerUid = conversation.peerUid(myUid)

        val msg = DirectMessage(
            id = clientTempId,
            conversationId = conversation.id,
            memberUids = conversation.memberUids,
            senderUid = myUid,
            clientTempId = clientTempId,
            type = type.name,
            text = safeText,
            mediaQuality = mediaQuality.name,
            mediaMimeType = mediaPayload?.mimeType.orEmpty(),
            mediaFileName = mediaPayload?.fileName?.take(160).orEmpty(),
            mediaSizeBytes = mediaPayload?.sizeBytes ?: 0L,
            mediaDurationMs = if (mediaDurationMs > 0L) mediaDurationMs else (mediaPayload?.durationMs ?: 0L),
            mediaLocalPath = mediaPayload?.localFilePath.orEmpty(),
            mediaThumbLocalPath = mediaPayload?.thumbFilePath.orEmpty(),
            mediaStorageNote = mediaPayload?.storageNote.orEmpty(),
            replyToMessageId = replyToMessage?.id.orEmpty(),
            replyToPreview = replyToMessage?.let { (it.text.ifBlank { it.type }).take(240) }.orEmpty(),
            forwardedFrom = forwardedFrom.take(80),
            status = MessageStatus.SAVED.name,
            readByUids = listOf(myUid),
            createdAtMs = now,
            updatedAtMs = now
        )

        val preview = when (type) {
            MessageType.PHOTO -> if (safeText.isNotBlank()) "Photo: $safeText" else "Photo"
            MessageType.VIDEO -> if (safeText.isNotBlank()) "Video: $safeText" else "Video"
            MessageType.VOICE -> "Voice message"
            else -> safeText
        }.take(240)

        db.withTransaction {
            val freshConv = dao.getConversationById(conversation.id)?.toModel() ?: conversation
            val nextUnread = freshConv.unreadCounts.toMutableMap().apply {
                put(myUid, 0L)
                if (peerUid != myUid) put(peerUid, (this[peerUid] ?: 0L) + 1L)
            }
            dao.upsertMessage(LocalMessageEntity.fromModel(msg))
            dao.upsertConversation(
                LocalConversationEntity.fromModel(
                    freshConv.copy(
                        lastMessageId = msg.id,
                        lastMessagePreview = preview,
                        lastMessageSenderUid = myUid,
                        lastMessageType = type.name,
                        lastMessageAtMs = now,
                        draftText = "",
                        unreadCounts = nextUnread,
                        updatedAtMs = now
                    )
                )
            )
        }
        msg
    }.onFailure { recordDbError(it, OperationType.CREATE, "local_messages/${conversation.id}") }

    suspend fun editMessageText(messageId: String, newText: String): Result<Unit> = runCatching {
        val msg = dao.getMessageById(messageId)?.toModel() ?: error("Message not found.")
        val updated = msg.copy(text = newText.trim().take(4000), edited = true, updatedAtMs = System.currentTimeMillis())
        dao.upsertMessage(LocalMessageEntity.fromModel(updated))
    }.onFailure { recordDbError(it, OperationType.UPDATE, "local_messages/$messageId") }

    suspend fun deleteMessageForMe(myUid: String, messageId: String): Result<Unit> = runCatching {
        val msg = dao.getMessageById(messageId)?.toModel() ?: error("Message not found.")
        val updated = msg.copy(
            deletedForMe = true,
            deletedForUids = (msg.deletedForUids + myUid).distinct(),
            status = MessageStatus.DELETED.name,
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertMessage(LocalMessageEntity.fromModel(updated))
    }.onFailure { recordDbError(it, OperationType.DELETE, "local_messages/$messageId") }

    suspend fun deleteMessageContentLocally(messageId: String): Result<Unit> = runCatching {
        val msg = dao.getMessageById(messageId)?.toModel() ?: error("Message not found.")
        DirectMediaManager.deleteFileSafely(msg.mediaLocalPath)
        DirectMediaManager.deleteFileSafely(msg.mediaThumbLocalPath)
        val updated = msg.copy(
            text = "",
            mediaLocalPath = "",
            mediaThumbLocalPath = "",
            deletedForMe = true,
            status = MessageStatus.DELETED.name,
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertMessage(LocalMessageEntity.fromModel(updated))
    }.onFailure { recordDbError(it, OperationType.DELETE, "local_messages/$messageId") }

    suspend fun toggleReaction(myUid: String, messageId: String, emoji: String): Result<Unit> = runCatching {
        val msg = dao.getMessageById(messageId)?.toModel() ?: error("Message not found.")
        val next = msg.reactions.toMutableMap()
        if (next[myUid] == emoji) next.remove(myUid) else next[myUid] = emoji
        dao.upsertMessage(LocalMessageEntity.fromModel(msg.copy(reactions = next, updatedAtMs = System.currentTimeMillis())))
    }.onFailure { recordDbError(it, OperationType.UPDATE, "local_messages/$messageId") }

    suspend fun togglePinMessage(messageId: String): Result<Unit> = runCatching {
        val msg = dao.getMessageById(messageId)?.toModel() ?: error("Message not found.")
        dao.upsertMessage(LocalMessageEntity.fromModel(msg.copy(pinned = !msg.pinned, updatedAtMs = System.currentTimeMillis())))
    }.onFailure { recordDbError(it, OperationType.UPDATE, "local_messages/$messageId") }

    suspend fun markMessageRead(myUid: String, messageId: String): Result<Unit> = runCatching {
        val msg = dao.getMessageById(messageId)?.toModel() ?: return@runCatching
        if (myUid in msg.readByUids) return@runCatching
        val updated = msg.copy(
            readByUids = (msg.readByUids + myUid).distinct(),
            status = if (msg.status == MessageStatus.DELETED.name) msg.status else MessageStatus.READ.name,
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertMessage(LocalMessageEntity.fromModel(updated))
    }

    suspend fun exportConversationTranscript(myUid: String, conversation: DirectConversation): Result<File> = runCatching {
        val msgs = dao.getMessagesForConversation(conversation.id).map { it.toModel() }
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        val body = buildString {
            appendLine("MetaTools Direct — Local Conversation Export")
            appendLine("Peer: ${conversation.peerDisplayName(myUid)} (@${conversation.peerUsername(myUid)})")
            appendLine("Messages: ${msgs.size}")
            appendLine("Note: Stored locally on this installation only.")
            appendLine("---")
            msgs.filter { myUid !in it.deletedForUids }.forEach { m ->
                val who = if (m.senderUid == myUid) "You" else conversation.peerDisplayName(myUid)
                val ts = fmt.format(Date(m.createdAtMs))
                val content = when (MessageType.fromRaw(m.type)) {
                    MessageType.TEXT -> m.text
                    else -> "[${m.type}] ${m.mediaFileName} ${m.text}".trim()
                }
                appendLine("[$ts] $who: $content")
            }
        }
        val safeName = conversation.peerUsername(myUid).ifBlank { "chat" }.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val file = File(DirectMediaManager.cacheMediaDir(appContext), "direct_export_${safeName}.txt")
        file.writeText(body)
        file
    }.onFailure { recordDbError(it, OperationType.BACKUP, "exportConversationTranscript") }

    // ─── Blocks, Restricted, Connections, Favorites, Recents, Bookmarks, Reports ─

    fun observeBlocks(ownerUid: String): Flow<List<DirectBlockEntry>> =
        dao.observeBlocks(ownerUid).map { list -> list.map { it.toModel() } }

    suspend fun blockUser(ownerUid: String, targetUid: String, username: String, displayName: String, reason: String = ""): Result<Unit> = runCatching {
        dao.upsertBlock(
            LocalBlockEntity(
                keyId = "${ownerUid}_${targetUid}",
                ownerUid = ownerUid,
                blockedUid = targetUid,
                username = username.take(30),
                displayName = displayName.take(60),
                reason = reason.take(200),
                createdAtMs = System.currentTimeMillis()
            )
        )
        logSecurityEvent(ownerUid, "Profile blocked locally", "Blocked @$username on this device.", "WARNING")
    }

    suspend fun unblockUser(ownerUid: String, targetUid: String): Result<Unit> = runCatching {
        dao.deleteBlock(ownerUid, targetUid)
        logSecurityEvent(ownerUid, "Profile unblocked", "Removed local block.", "INFO")
    }

    fun observeRestricted(ownerUid: String): Flow<List<DirectRestrictedEntry>> =
        dao.observeRestricted(ownerUid).map { list -> list.map { it.toModel() } }

    suspend fun restrictUser(ownerUid: String, targetUid: String, username: String, displayName: String): Result<Unit> = runCatching {
        dao.upsertRestricted(
            LocalRestrictedEntity(
                keyId = "${ownerUid}_${targetUid}",
                ownerUid = ownerUid,
                restrictedUid = targetUid,
                username = username.take(30),
                displayName = displayName.take(60),
                createdAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun unrestrictUser(ownerUid: String, targetUid: String): Result<Unit> = runCatching {
        dao.deleteRestricted(ownerUid, targetUid)
    }

    fun observeConnections(ownerUid: String): Flow<List<DirectConnectionEntry>> =
        dao.observeConnections(ownerUid).map { list -> list.map { it.toModel() } }

    suspend fun setConnection(ownerUid: String, targetUid: String, username: String, displayName: String, status: String): Result<Unit> = runCatching {
        dao.upsertConnection(
            LocalConnectionEntity(
                keyId = "${ownerUid}_${targetUid}",
                ownerUid = ownerUid,
                targetUid = targetUid,
                username = username.take(30),
                displayName = displayName.take(60),
                status = status,
                updatedAtMs = System.currentTimeMillis()
            )
        )
    }

    fun observeFavorites(ownerUid: String): Flow<List<DirectFavoriteProfileEntry>> =
        dao.observeFavorites(ownerUid).map { list -> list.map { it.toModel() } }

    suspend fun toggleFavoriteProfile(ownerUid: String, profileId: String, currentlyFav: Boolean) {
        if (currentlyFav) dao.deleteFavorite(ownerUid, profileId)
        else dao.upsertFavorite(
            LocalFavoriteProfileEntity(
                keyId = "${ownerUid}_${profileId}",
                ownerUid = ownerUid,
                profileId = profileId,
                createdAtMs = System.currentTimeMillis()
            )
        )
    }

    fun observeRecents(ownerUid: String): Flow<List<DirectRecentProfileEntry>> =
        dao.observeRecents(ownerUid).map { list -> list.map { it.toModel() } }

    suspend fun recordViewedProfile(ownerUid: String, profileId: String) {
        if (ownerUid == profileId) return
        runCatching {
            dao.upsertRecent(
                LocalRecentProfileEntity(
                    keyId = "${ownerUid}_${profileId}",
                    ownerUid = ownerUid,
                    profileId = profileId,
                    viewedAtMs = System.currentTimeMillis()
                )
            )
        }
    }

    fun observeBookmarks(ownerUid: String): Flow<List<DirectBookmarkEntry>> =
        dao.observeBookmarks(ownerUid).map { list -> list.map { it.toModel() } }

    suspend fun bookmarkMessage(ownerUid: String, conversationId: String, message: DirectMessage, senderName: String): Result<Unit> = runCatching {
        dao.upsertBookmark(
            LocalBookmarkEntity(
                id = "${ownerUid}_${conversationId}_${message.id}".take(140),
                ownerUid = ownerUid,
                conversationId = conversationId,
                messageId = message.id,
                senderName = senderName.take(60),
                preview = (message.text.ifBlank { message.type }).take(300),
                messageType = message.type,
                createdAtMs = System.currentTimeMillis()
            )
        )
    }

    fun observeReports(): Flow<List<DirectReportRecord>> =
        dao.observeReports().map { list -> list.map { it.toModel() } }

    suspend fun submitLocalReport(
        reporterUid: String,
        reportedUid: String,
        reportedName: String,
        reason: DirectReportReason,
        details: String,
        conversationId: String = "",
        messageId: String = ""
    ): Result<Unit> = runCatching {
        dao.upsertReport(
            LocalReportEntity(
                id = "rep_${UUID.randomUUID()}",
                reporterUid = reporterUid,
                reportedUid = reportedUid,
                reportedName = reportedName.take(60),
                conversationId = conversationId,
                messageId = messageId,
                reason = reason.name,
                details = details.trim().take(1000),
                createdAtMs = System.currentTimeMillis()
            )
        )
        logSecurityEvent(reporterUid, "Local report recorded", "Logged ${reason.label} for $reportedName (stored on device).", "INFO")
    }

    fun observeSecurityEvents(ownerUid: String): Flow<List<DirectSecurityEvent>> =
        dao.observeSecurityEvents(ownerUid).map { list -> list.map { it.toModel() } }

    suspend fun logSecurityEvent(ownerUid: String, title: String, detail: String, severity: String = "INFO") {
        runCatching {
            dao.upsertSecurityEvent(
                LocalSecurityEventEntity(
                    id = "sec_${UUID.randomUUID()}",
                    ownerUid = ownerUid,
                    title = title.take(100),
                    detail = detail.take(300),
                    severity = severity,
                    createdAtMs = System.currentTimeMillis()
                )
            )
        }
    }

    // ─── Diagnostics & Local Backup/Restore ──────────────────────────────────────

    suspend fun collectDiagnostics(activeProfileId: String): DirectDiagnosticsSnapshot =
        DirectDiagnosticsEngine.collectSnapshot(appContext, db, activeProfileId)

    suspend fun cleanOrphanMedia(): Pair<Int, Long> =
        DirectDiagnosticsEngine.cleanOrphanMediaFiles(appContext, db)

    suspend fun clearErrorLogs() {
        DirectErrorHandler.clearRecentErrors()
        dao.clearErrorLogs()
    }

    suspend fun exportDirectBackup(includeMedia: Boolean): Result<File> =
        DirectBackupEngine.exportBackup(appContext, db, includeMedia)

    suspend fun inspectDirectBackup(file: File): Result<DirectBackupPreview> =
        DirectBackupEngine.inspectBackupFile(appContext, db, file)

    suspend fun restoreDirectBackup(file: File, conflictMode: BackupConflictMode): Result<String> =
        DirectBackupEngine.restoreBackup(appContext, db, file, conflictMode)

    private fun toggleUid(list: List<String>, uid: String): List<String> =
        if (uid in list) list - uid else list + uid
}
