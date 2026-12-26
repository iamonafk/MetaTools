package com.example.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.LocalProfileStore
import com.example.data.direct.DirectBackupEngine
import com.example.data.direct.DirectDiagnosticsEngine
import com.example.data.direct.DirectMediaManager
import com.example.data.direct.DirectNotificationManager
import com.example.data.direct.DirectPreferencesRegistry
import com.example.data.direct.DirectPreferencesStore
import com.example.data.direct.DirectRepository
import com.example.data.direct.DirectVoiceRecorder
import com.example.data.direct.VoicePlaybackState
import com.example.data.direct.VoiceRecordingState
import com.example.model.BackupConflictMode
import com.example.model.DirectBackupPreview
import com.example.model.DirectBlockEntry
import com.example.model.DirectBookmarkEntry
import com.example.model.DirectConnectionEntry
import com.example.model.DirectConversation
import com.example.model.DirectDiagnosticsSnapshot
import com.example.model.DirectFavoriteProfileEntry
import com.example.model.DirectInboxFilter
import com.example.model.DirectMessage
import com.example.model.DirectNotificationDiagnostics
import com.example.model.DirectPendingAttachment
import com.example.model.DirectRecentProfileEntry
import com.example.model.DirectReportReason
import com.example.model.DirectReportRecord
import com.example.model.DirectRestrictedEntry
import com.example.model.DirectSecurityEvent
import com.example.model.DirectUserProfile
import com.example.model.MediaQuality
import com.example.model.MessagePermission
import com.example.model.MessageStatus
import com.example.model.MessageType
import com.example.model.ProfileVisibility
import com.example.model.RequestState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

sealed interface DirectRoute {
    data object Inbox : DirectRoute
    data class Chat(val conversationId: String) : DirectRoute
    data object Discovery : DirectRoute
    data class MediaGallery(val conversationId: String) : DirectRoute
    data object UsersHub : DirectRoute
    data object SettingsBrowser : DirectRoute
    data object Diagnostics : DirectRoute
    data object BackupRestore : DirectRoute
}

class DirectViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    val repository = DirectRepository(appContext)
    val voiceRecorder = DirectVoiceRecorder(appContext)

    private val _isOverlayOpen = MutableStateFlow(false)
    val isOverlayOpen: StateFlow<Boolean> = _isOverlayOpen.asStateFlow()

    private val _currentRoute = MutableStateFlow<DirectRoute>(DirectRoute.Inbox)
    val currentRoute: StateFlow<DirectRoute> = _currentRoute.asStateFlow()

    private val _activeProfileId = MutableStateFlow(DirectRepository.PRIMARY_PROFILE_ID)
    val activeProfileId: StateFlow<String> = _activeProfileId.asStateFlow()

    private val _allProfiles = MutableStateFlow<List<DirectUserProfile>>(emptyList())
    val allProfiles: StateFlow<List<DirectUserProfile>> = _allProfiles.asStateFlow()

    val myProfile: StateFlow<DirectUserProfile?> = combine(_allProfiles, _activeProfileId) { list, activeId ->
        list.firstOrNull { it.id == activeId } ?: list.firstOrNull { it.isPrimaryIdentity } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _conversations = MutableStateFlow<List<DirectConversation>>(emptyList())
    val conversations: StateFlow<List<DirectConversation>> = _conversations.asStateFlow()

    private val _inboxFilter = MutableStateFlow(DirectInboxFilter.PRIMARY)
    val inboxFilter: StateFlow<DirectInboxFilter> = _inboxFilter.asStateFlow()

    private val _inboxSearchQuery = MutableStateFlow("")
    val inboxSearchQuery: StateFlow<String> = _inboxSearchQuery.asStateFlow()

    private val _globalSearchMessages = MutableStateFlow<List<DirectMessage>>(emptyList())
    val globalSearchMessages: StateFlow<List<DirectMessage>> = _globalSearchMessages.asStateFlow()

    private val _activeMessages = MutableStateFlow<List<DirectMessage>>(emptyList())
    val activeMessages: StateFlow<List<DirectMessage>> = _activeMessages.asStateFlow()

    private val _activeMessageLimit = MutableStateFlow(80)

    private val _blocks = MutableStateFlow<List<DirectBlockEntry>>(emptyList())
    val blocks: StateFlow<List<DirectBlockEntry>> = _blocks.asStateFlow()

    private val _restricted = MutableStateFlow<List<DirectRestrictedEntry>>(emptyList())
    val restricted: StateFlow<List<DirectRestrictedEntry>> = _restricted.asStateFlow()

    private val _connections = MutableStateFlow<List<DirectConnectionEntry>>(emptyList())
    val connections: StateFlow<List<DirectConnectionEntry>> = _connections.asStateFlow()

    private val _favorites = MutableStateFlow<List<DirectFavoriteProfileEntry>>(emptyList())
    val favorites: StateFlow<List<DirectFavoriteProfileEntry>> = _favorites.asStateFlow()

    private val _recents = MutableStateFlow<List<DirectRecentProfileEntry>>(emptyList())
    val recents: StateFlow<List<DirectRecentProfileEntry>> = _recents.asStateFlow()

    private val _bookmarks = MutableStateFlow<List<DirectBookmarkEntry>>(emptyList())
    val bookmarks: StateFlow<List<DirectBookmarkEntry>> = _bookmarks.asStateFlow()

    private val _reports = MutableStateFlow<List<DirectReportRecord>>(emptyList())
    val reports: StateFlow<List<DirectReportRecord>> = _reports.asStateFlow()

    private val _securityEvents = MutableStateFlow<List<DirectSecurityEvent>>(emptyList())
    val securityEvents: StateFlow<List<DirectSecurityEvent>> = _securityEvents.asStateFlow()

    private val _pendingAttachment = MutableStateFlow<DirectPendingAttachment?>(null)
    val pendingAttachment: StateFlow<DirectPendingAttachment?> = _pendingAttachment.asStateFlow()

    private val _selectedQuality = MutableStateFlow(MediaQuality.HD)
    val selectedQuality: StateFlow<MediaQuality> = _selectedQuality.asStateFlow()

    private val _preferences = MutableStateFlow<Map<String, String>>(emptyMap())
    val preferences: StateFlow<Map<String, String>> = _preferences.asStateFlow()

    private val _diagnostics = MutableStateFlow(DirectDiagnosticsSnapshot())
    val diagnostics: StateFlow<DirectDiagnosticsSnapshot> = _diagnostics.asStateFlow()

    private val _localBackups = MutableStateFlow<List<File>>(emptyList())
    val localBackups: StateFlow<List<File>> = _localBackups.asStateFlow()

    private val _backupPreview = MutableStateFlow<DirectBackupPreview?>(null)
    val backupPreview: StateFlow<DirectBackupPreview?> = _backupPreview.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    val voiceRecordingState: StateFlow<VoiceRecordingState> = voiceRecorder.recordingState
    val voicePlaybackState: StateFlow<VoicePlaybackState> = voiceRecorder.playbackState

    val totalUnreadCount: StateFlow<Int> = combine(_conversations, _activeProfileId) { list, uid ->
        list.filter { uid !in it.archivedByUids }.sumOf { it.unreadFor(uid) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private var userObserverJobs: List<Job> = emptyList()
    private var chatMessageJob: Job? = null
    private var voicePollJob: Job? = null
    private var searchJob: Job? = null

    init {
        runCatching { DirectNotificationManager.ensureChannels(appContext) }
        viewModelScope.launch(Dispatchers.IO) {
            _preferences.value = runCatching { DirectPreferencesStore.loadValues(appContext) }
                .getOrElse { DirectPreferencesRegistry.loadValues(appContext) }
            val syncedPrimary = repository.ensurePrimaryProfileSynced()
            val savedActiveId = DirectPreferencesStore.getActiveProfileId(appContext)
            val resolvedId = savedActiveId?.takeIf { repository.getProfileById(it) != null } ?: syncedPrimary.id
            _activeProfileId.value = resolvedId
            startProfileObservers(resolvedId)
            refreshBackupsList()
        }
        // Observe live changes to MetaTools Profile tab (LocalProfileStore)
        viewModelScope.launch(Dispatchers.IO) {
            LocalProfileStore.profile.collect {
                repository.ensurePrimaryProfileSynced()
            }
        }
        // Always observe all local profiles & local reports
        viewModelScope.launch {
            repository.observeAllProfiles().collect { _allProfiles.value = it }
        }
        viewModelScope.launch {
            repository.observeReports().collect { _reports.value = it }
        }
    }

    private fun startProfileObservers(uid: String) {
        userObserverJobs.forEach { it.cancel() }
        userObserverJobs = listOf(
            viewModelScope.launch {
                repository.observeConversationsForUser(uid).collect { _conversations.value = it }
            },
            viewModelScope.launch {
                repository.observeBlocks(uid).collect { _blocks.value = it }
            },
            viewModelScope.launch {
                repository.observeRestricted(uid).collect { _restricted.value = it }
            },
            viewModelScope.launch {
                repository.observeConnections(uid).collect { _connections.value = it }
            },
            viewModelScope.launch {
                repository.observeFavorites(uid).collect { _favorites.value = it }
            },
            viewModelScope.launch {
                repository.observeRecents(uid).collect { _recents.value = it }
            },
            viewModelScope.launch {
                repository.observeBookmarks(uid).collect { _bookmarks.value = it }
            },
            viewModelScope.launch {
                repository.observeSecurityEvents(uid).collect { _securityEvents.value = it }
            }
        )
    }

    // ─── Navigation ──────────────────────────────────────────────────────────────

    fun openDirect(initialConversationId: String? = null) {
        _isOverlayOpen.value = true
        viewModelScope.launch(Dispatchers.IO) { repository.ensurePrimaryProfileSynced() }
        if (!initialConversationId.isNullOrBlank()) {
            openConversation(initialConversationId)
        } else {
            _currentRoute.value = DirectRoute.Inbox
        }
    }

    fun openUsersHub() {
        _isOverlayOpen.value = true
        viewModelScope.launch(Dispatchers.IO) { repository.ensurePrimaryProfileSynced() }
        _currentRoute.value = DirectRoute.UsersHub
    }

    fun navigateTo(route: DirectRoute) {
        when (route) {
            is DirectRoute.Chat -> openConversation(route.conversationId)
            DirectRoute.Diagnostics -> {
                stopChatListeners()
                _currentRoute.value = route
                refreshDiagnostics()
            }
            DirectRoute.BackupRestore -> {
                stopChatListeners()
                _currentRoute.value = route
                refreshBackupsList()
            }
            else -> {
                stopChatListeners()
                _currentRoute.value = route
            }
        }
    }

    fun navigateBack(): Boolean {
        return when (val r = _currentRoute.value) {
            is DirectRoute.MediaGallery -> {
                _currentRoute.value = DirectRoute.Chat(r.conversationId)
                true
            }
            DirectRoute.SettingsBrowser, DirectRoute.Diagnostics, DirectRoute.BackupRestore -> {
                _currentRoute.value = DirectRoute.UsersHub
                true
            }
            is DirectRoute.Chat, DirectRoute.Discovery, DirectRoute.UsersHub -> {
                stopChatListeners()
                _currentRoute.value = DirectRoute.Inbox
                true
            }
            DirectRoute.Inbox -> {
                closeOverlay()
                true
            }
        }
    }

    fun closeOverlay() {
        stopChatListeners()
        voiceRecorder.stopPlayback()
        _isOverlayOpen.value = false
    }

    fun clearBanners() {
        _statusBanner.value = null
        _errorMessage.value = null
    }

    // ─── Local Profiles (Single Identity Source) ─────────────────────────────────

    fun switchActiveProfile(profileId: String) {
        if (profileId == _activeProfileId.value) return
        viewModelScope.launch {
            stopChatListeners()
            _activeProfileId.value = profileId
            DirectPreferencesStore.setActiveProfileId(appContext, profileId)
            startProfileObservers(profileId)
            val target = _allProfiles.value.firstOrNull { it.id == profileId }
            _statusBanner.value = "Switched active local profile to ${target?.displayName ?: "profile"}."
        }
    }

    suspend fun checkUsernameAvailability(username: String, profileId: String = _activeProfileId.value): Result<Boolean> =
        repository.isUsernameAvailable(username, profileId)

    fun saveActiveProfile(
        displayName: String,
        username: String,
        bio: String,
        avatarFilePath: String,
        avatarPresetIndex: Int,
        visibility: ProfileVisibility,
        discoverable: Boolean,
        allowMessageRequests: MessagePermission,
        readReceiptsEnabled: Boolean,
        minorSafeMode: Boolean
    ) {
        val pid = _activeProfileId.value
        viewModelScope.launch {
            _busy.value = true
            _errorMessage.value = null
            repository.saveProfile(
                profileId = pid,
                displayName = displayName,
                rawUsername = username,
                bio = bio,
                avatarFilePath = avatarFilePath,
                avatarPresetIndex = avatarPresetIndex,
                visibility = visibility,
                discoverable = discoverable,
                allowMessageRequests = allowMessageRequests,
                readReceiptsEnabled = readReceiptsEnabled,
                minorSafeMode = minorSafeMode
            ).onSuccess {
                _statusBanner.value = "Local profile saved (@${it.username})."
            }.onFailure {
                _errorMessage.value = it.message ?: "Could not save local profile."
            }
            _busy.value = false
        }
    }

    fun saveAvatarFromUri(uri: Uri) {
        val current = myProfile.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            _busy.value = true
            val (name, mime, _) = DirectMediaManager.queryMetadata(appContext, uri)
            if (current.isPrimaryIdentity) {
                val ok = LocalProfileStore.saveAvatarFromUri(appContext, uri)
                if (ok) {
                    repository.ensurePrimaryProfileSynced()
                    _statusBanner.value = "Profile photo updated locally."
                } else {
                    _errorMessage.value = "Could not load selected photo."
                }
            } else {
                DirectMediaManager.saveImageFromUri(
                    appContext, uri, name, mime, MediaQuality.STANDARD, avatarMode = true
                ).onSuccess { payload ->
                    repository.saveProfile(
                        profileId = current.id,
                        displayName = current.displayName,
                        rawUsername = current.username,
                        bio = current.bio,
                        avatarFilePath = payload.localFilePath,
                        avatarPresetIndex = current.avatarPresetIndex,
                        visibility = ProfileVisibility.fromRaw(current.visibility),
                        discoverable = current.discoverable,
                        allowMessageRequests = MessagePermission.fromRaw(current.allowMessageRequests),
                        readReceiptsEnabled = current.readReceiptsEnabled,
                        minorSafeMode = current.minorSafeMode
                    )
                    _statusBanner.value = "Local profile photo updated."
                }.onFailure {
                    _errorMessage.value = it.message ?: "Could not save avatar."
                }
            }
            _busy.value = false
        }
    }

    fun createLocalProfile(
        displayName: String,
        username: String,
        bio: String,
        visibility: ProfileVisibility,
        allowMessageRequests: MessagePermission
    ) {
        viewModelScope.launch {
            _busy.value = true
            repository.createLocalProfile(displayName, username, bio, visibility, allowMessageRequests)
                .onSuccess {
                    _statusBanner.value = "Created local profile @${it.username} on this device."
                }
                .onFailure {
                    _errorMessage.value = it.message ?: "Could not create local profile."
                }
            _busy.value = false
        }
    }

    fun deleteSecondaryProfile(profileId: String) {
        viewModelScope.launch {
            if (_activeProfileId.value == profileId) {
                switchActiveProfile(DirectRepository.PRIMARY_PROFILE_ID)
            }
            repository.deleteSecondaryProfile(profileId)
                .onSuccess { _statusBanner.value = "Local profile deleted." }
                .onFailure { _errorMessage.value = it.message }
        }
    }

    fun toggleFavoriteProfile(profileId: String) {
        val uid = _activeProfileId.value
        val isFav = _favorites.value.any { it.profileId == profileId }
        viewModelScope.launch {
            repository.toggleFavoriteProfile(uid, profileId, isFav)
        }
    }

    fun recordViewedProfile(profileId: String) {
        val uid = _activeProfileId.value
        viewModelScope.launch {
            repository.recordViewedProfile(uid, profileId)
        }
    }

    fun startChatWithProfile(peer: DirectUserProfile) {
        val mine = myProfile.value ?: return
        if (peer.id == mine.id) {
            _errorMessage.value = "Switch active profile or choose another local MetaTools profile."
            return
        }
        val isBlocked = _blocks.value.any { it.blockedUid == peer.id }
        val isConnected = _connections.value.any { it.targetUid == peer.id && it.status == "CONNECTED" }
        viewModelScope.launch {
            _busy.value = true
            repository.recordViewedProfile(mine.id, peer.id)
            repository.getOrCreateDirectConversation(mine, peer, isBlocked, isConnected)
                .onSuccess { conv ->
                    openConversation(conv.id)
                }
                .onFailure {
                    _errorMessage.value = it.message ?: "Unable to start local conversation."
                }
            _busy.value = false
        }
    }

    // ─── Inbox & Search ──────────────────────────────────────────────────────────

    fun setInboxFilter(filter: DirectInboxFilter) {
        _inboxFilter.value = filter
    }

    fun setInboxSearchQuery(query: String) {
        _inboxSearchQuery.value = query
        searchJob?.cancel()
        if (query.isBlank()) {
            _globalSearchMessages.value = emptyList()
            return
        }
        searchJob = viewModelScope.launch(Dispatchers.IO) {
            delay(180L)
            _globalSearchMessages.value = repository.searchAllMessages(query)
        }
    }

    fun openConversation(conversationId: String) {
        val uid = _activeProfileId.value
        stopChatListeners()
        _activeMessageLimit.value = 80
        _currentRoute.value = DirectRoute.Chat(conversationId)

        chatMessageJob = viewModelScope.launch {
            repository.observeMessages(conversationId, _activeMessageLimit.value).collect { msgs ->
                _activeMessages.value = msgs
                markUnreadReadLocally(conversationId, uid, msgs)
            }
        }
        viewModelScope.launch {
            repository.setUnreadCount(conversationId, uid, 0L)
        }
    }

    fun loadOlderMessages(conversationId: String) {
        _activeMessageLimit.value = (_activeMessageLimit.value + 60).coerceAtMost(1000)
        chatMessageJob?.cancel()
        chatMessageJob = viewModelScope.launch {
            repository.observeMessages(conversationId, _activeMessageLimit.value).collect { msgs ->
                _activeMessages.value = msgs
            }
        }
    }

    fun saveDraft(conversationId: String, draft: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateConversationDraft(conversationId, draft)
        }
    }

    private fun stopChatListeners() {
        chatMessageJob?.cancel()
        chatMessageJob = null
        _activeMessages.value = emptyList()
        _pendingAttachment.value = null
    }

    private fun markUnreadReadLocally(conversationId: String, myUid: String, messages: List<DirectMessage>) {
        val readEnabled = myProfile.value?.readReceiptsEnabled != false
        if (!readEnabled) return
        val unread = messages.filter { it.senderUid != myUid && myUid !in it.readByUids }
        if (unread.isEmpty()) return
        viewModelScope.launch {
            unread.forEach { repository.markMessageRead(myUid, it.id) }
            repository.setUnreadCount(conversationId, myUid, 0L)
        }
    }

    // ─── Sending Text, Media & Voice (Local) ─────────────────────────────────────

    fun sendTextMessage(conversation: DirectConversation, text: String, replyTo: DirectMessage? = null) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val myUid = _activeProfileId.value
        val tempId = "msg_${UUID.randomUUID()}"
        viewModelScope.launch {
            repository.sendMessage(
                myUid = myUid,
                conversation = conversation,
                type = MessageType.TEXT,
                text = trimmed,
                replyToMessage = replyTo,
                clientTempId = tempId
            ).onSuccess {
                maybePostLocalNotification(conversation, myUid, trimmed, DirectNotificationManager.CH_MESSAGES)
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Failed to save message locally."
            }
        }
    }

    fun stageAttachmentFromUri(uri: Uri) {
        val (name, mime, size) = DirectMediaManager.queryMetadata(appContext, uri)
        val type = DirectMediaManager.inferMessageType(mime)
        if (!DirectMediaManager.isValidMediaMime(mime, type)) {
            _errorMessage.value = "Unsupported file format selected."
            return
        }
        _pendingAttachment.value = DirectPendingAttachment(
            uriString = uri.toString(),
            fileName = name,
            mimeType = mime,
            type = type,
            originalSizeBytes = size,
            quality = _selectedQuality.value
        )
    }

    fun setQualityPreset(quality: MediaQuality) {
        _selectedQuality.value = quality
        _pendingAttachment.value = _pendingAttachment.value?.copy(quality = quality)
    }

    fun clearPendingAttachment() {
        _pendingAttachment.value = null
    }

    fun sendPendingAttachment(conversation: DirectConversation, caption: String, replyTo: DirectMessage? = null) {
        val att = _pendingAttachment.value ?: return
        val myUid = _activeProfileId.value
        viewModelScope.launch(Dispatchers.IO) {
            _busy.value = true
            val uri = Uri.parse(att.uriString)
            val payloadRes = when (att.type) {
                MessageType.PHOTO -> DirectMediaManager.saveImageFromUri(
                    appContext, uri, att.fileName, att.mimeType, att.quality
                )
                MessageType.VIDEO -> DirectMediaManager.saveVideoFromUri(
                    appContext, uri, att.fileName, att.mimeType, att.originalSizeBytes, att.quality
                )
                else -> DirectMediaManager.saveImageFromUri(
                    appContext, uri, att.fileName, att.mimeType, att.quality
                )
            }
            payloadRes.onSuccess { payload ->
                repository.sendMessage(
                    myUid = myUid,
                    conversation = conversation,
                    type = att.type,
                    text = caption,
                    mediaPayload = payload,
                    mediaQuality = att.quality,
                    mediaDurationMs = payload.durationMs,
                    replyToMessage = replyTo
                ).onSuccess {
                    _pendingAttachment.value = null
                    if (payload.storageNote.isNotBlank()) _statusBanner.value = payload.storageNote
                    maybePostLocalNotification(
                        conversation,
                        myUid,
                        if (att.type == MessageType.VIDEO) "Saved video attachment" else "Saved photo attachment",
                        DirectNotificationManager.CH_MEDIA
                    )
                }.onFailure { _errorMessage.value = it.message ?: "Could not save media message." }
            }.onFailure {
                _errorMessage.value = it.message ?: "Could not save media file."
            }
            _busy.value = false
        }
    }

    // ─── Voice Notes ─────────────────────────────────────────────────────────────

    fun startVoiceRecording() {
        voiceRecorder.startRecording().onSuccess {
            voicePollJob?.cancel()
            voicePollJob = viewModelScope.launch {
                while (voiceRecorder.recordingState.value.recording) {
                    voiceRecorder.sampleAmplitude()
                    delay(120L)
                }
            }
        }.onFailure { _errorMessage.value = it.message ?: "Microphone unavailable." }
    }

    fun toggleVoicePause() = voiceRecorder.togglePauseResume()

    fun cancelVoiceRecording() {
        voicePollJob?.cancel()
        voiceRecorder.cancelRecording()
    }

    fun finishVoiceForPreview() {
        voicePollJob?.cancel()
        voiceRecorder.finishRecordingForPreview()
    }

    fun sendVoiceNote(conversation: DirectConversation, replyTo: DirectMessage? = null) {
        val state = voiceRecorder.recordingState.value
        val file = voiceRecorder.consumePreviewKeepingFile() ?: return
        val myUid = _activeProfileId.value
        viewModelScope.launch {
            _busy.value = true
            val payload = com.example.data.direct.LocalMediaPayload(
                localFilePath = file.absolutePath,
                thumbFilePath = "",
                mimeType = "audio/mp4",
                fileName = file.name,
                sizeBytes = file.length(),
                durationMs = state.durationMs
            )
            repository.sendMessage(
                myUid = myUid,
                conversation = conversation,
                type = MessageType.VOICE,
                text = "",
                mediaPayload = payload,
                mediaQuality = _selectedQuality.value,
                mediaDurationMs = state.durationMs,
                replyToMessage = replyTo
            ).onSuccess {
                maybePostLocalNotification(conversation, myUid, "Saved voice note", DirectNotificationManager.CH_VOICE)
            }.onFailure {
                _errorMessage.value = it.message ?: "Could not save voice note."
            }
            _busy.value = false
        }
    }

    fun playVoiceMessage(message: DirectMessage) {
        val file = message.mediaLocalPath.takeIf { it.isNotBlank() }?.let(::File)
        if (file == null || !file.exists()) {
            _errorMessage.value = "Voice recording file is missing from local storage."
            return
        }
        voiceRecorder.playFile(message.id, file)
        viewModelScope.launch {
            while (voiceRecorder.playbackState.value.playing) {
                voiceRecorder.pollPlaybackPosition()
                delay(150L)
            }
        }
    }

    fun seekVoice(posMs: Int) = voiceRecorder.seekTo(posMs)
    fun cycleVoiceSpeed() = voiceRecorder.cycleSpeed()

    // ─── Message & Conversation Operations ───────────────────────────────────────

    fun editMessage(messageId: String, newText: String) {
        viewModelScope.launch {
            repository.editMessageText(messageId, newText)
                .onFailure { _errorMessage.value = it.message }
        }
    }

    fun deleteForMe(message: DirectMessage) {
        val myUid = _activeProfileId.value
        viewModelScope.launch {
            repository.deleteMessageForMe(myUid, message.id)
                .onFailure { _errorMessage.value = it.message }
        }
    }

    fun deleteMessageContentLocally(messageId: String) {
        viewModelScope.launch {
            repository.deleteMessageContentLocally(messageId)
                .onFailure { _errorMessage.value = it.message }
        }
    }

    fun reactToMessage(message: DirectMessage, emoji: String) {
        val myUid = _activeProfileId.value
        viewModelScope.launch {
            repository.toggleReaction(myUid, message.id, emoji)
                .onFailure { _errorMessage.value = it.message }
        }
    }

    fun togglePinMessage(message: DirectMessage) {
        viewModelScope.launch {
            repository.togglePinMessage(message.id)
                .onFailure { _errorMessage.value = it.message }
        }
    }

    fun bookmarkMessage(conversationId: String, message: DirectMessage, senderName: String) {
        val myUid = _activeProfileId.value
        viewModelScope.launch {
            repository.bookmarkMessage(myUid, conversationId, message, senderName)
                .onSuccess { _statusBanner.value = "Message bookmarked locally." }
                .onFailure { _errorMessage.value = it.message }
        }
    }

    fun forwardMessage(targetConv: DirectConversation, original: DirectMessage, fromName: String) {
        val myUid = _activeProfileId.value
        viewModelScope.launch {
            repository.sendMessage(
                myUid = myUid,
                conversation = targetConv,
                type = MessageType.fromRaw(original.type),
                text = original.text,
                mediaPayload = if (original.mediaLocalPath.isNotBlank()) {
                    com.example.data.direct.LocalMediaPayload(
                        localFilePath = original.mediaLocalPath,
                        thumbFilePath = original.mediaThumbLocalPath,
                        mimeType = original.mediaMimeType,
                        fileName = original.mediaFileName,
                        sizeBytes = original.mediaSizeBytes,
                        durationMs = original.mediaDurationMs
                    )
                } else null,
                forwardedFrom = fromName
            ).onSuccess {
                _statusBanner.value = "Forwarded locally to ${targetConv.peerDisplayName(myUid)}."
            }.onFailure { _errorMessage.value = it.message }
        }
    }

    fun toggleConversationFlag(conversation: DirectConversation, field: String) {
        val myUid = _activeProfileId.value
        viewModelScope.launch {
            repository.toggleConversationFlag(myUid, conversation.id, field)
                .onFailure { _errorMessage.value = it.message }
        }
    }

    fun markConversationRead(conversation: DirectConversation) {
        val myUid = _activeProfileId.value
        viewModelScope.launch { repository.setUnreadCount(conversation.id, myUid, 0L) }
    }

    fun markConversationUnread(conversation: DirectConversation) {
        val myUid = _activeProfileId.value
        viewModelScope.launch { repository.setUnreadCount(conversation.id, myUid, 1L) }
    }

    fun respondToRequest(conversationId: String, accept: Boolean) {
        viewModelScope.launch {
            repository.updateConversationRequestState(
                conversationId,
                if (accept) RequestState.ACCEPTED else RequestState.DECLINED
            ).onSuccess {
                _statusBanner.value = if (accept) "Local request accepted." else "Local request declined."
            }.onFailure { _errorMessage.value = it.message }
        }
    }

    fun clearConversation(conversation: DirectConversation) {
        val myUid = _activeProfileId.value
        viewModelScope.launch {
            repository.clearConversationForMe(myUid, conversation.id)
                .onSuccess { _statusBanner.value = "Conversation history cleared locally." }
                .onFailure { _errorMessage.value = it.message }
        }
    }

    fun deleteConversation(conversation: DirectConversation) {
        viewModelScope.launch {
            repository.deleteConversationPermanently(conversation.id)
                .onSuccess {
                    if ((_currentRoute.value as? DirectRoute.Chat)?.conversationId == conversation.id) {
                        _currentRoute.value = DirectRoute.Inbox
                    }
                    _statusBanner.value = "Conversation deleted permanently from device."
                }
                .onFailure { _errorMessage.value = it.message }
        }
    }

    fun exportConversation(conversation: DirectConversation) {
        val myUid = _activeProfileId.value
        viewModelScope.launch(Dispatchers.IO) {
            repository.exportConversationTranscript(myUid, conversation)
                .onSuccess { file ->
                    runCatching {
                        val uri = FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        appContext.startActivity(Intent.createChooser(intent, "Export Chat Transcript").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                    _statusBanner.value = "Exported ${file.name}"
                }
                .onFailure { _errorMessage.value = it.message ?: "Export failed." }
        }
    }

    // ─── Safety & Local Reporting ────────────────────────────────────────────────

    fun blockUser(targetUid: String, username: String, displayName: String, reason: String = "") {
        val myUid = _activeProfileId.value
        viewModelScope.launch {
            repository.blockUser(myUid, targetUid, username, displayName, reason)
                .onSuccess { _statusBanner.value = "@$username blocked locally." }
                .onFailure { _errorMessage.value = it.message }
        }
    }

    fun unblockUser(targetUid: String) {
        val myUid = _activeProfileId.value
        viewModelScope.launch {
            repository.unblockUser(myUid, targetUid)
                .onSuccess { _statusBanner.value = "Local block removed." }
                .onFailure { _errorMessage.value = it.message }
        }
    }

    fun restrictUser(targetUid: String, username: String, displayName: String) {
        val myUid = _activeProfileId.value
        viewModelScope.launch {
            repository.restrictUser(myUid, targetUid, username, displayName)
                .onSuccess { _statusBanner.value = "@$username restricted locally." }
                .onFailure { _errorMessage.value = it.message }
        }
    }

    fun unrestrictUser(targetUid: String) {
        val myUid = _activeProfileId.value
        viewModelScope.launch {
            repository.unrestrictUser(myUid, targetUid)
                .onSuccess { _statusBanner.value = "Restriction removed." }
                .onFailure { _errorMessage.value = it.message }
        }
    }

    fun connectWithUser(peer: DirectUserProfile) {
        val myUid = _activeProfileId.value
        viewModelScope.launch {
            repository.setConnection(myUid, peer.id, peer.username, peer.displayName, "CONNECTED")
                .onSuccess { _statusBanner.value = "Connected locally with @${peer.username}." }
                .onFailure { _errorMessage.value = it.message }
        }
    }

    fun submitLocalReport(
        reportedUid: String,
        reportedName: String,
        reason: DirectReportReason,
        details: String,
        conversationId: String = "",
        messageId: String = ""
    ) {
        val myUid = _activeProfileId.value
        viewModelScope.launch {
            repository.submitLocalReport(myUid, reportedUid, reportedName, reason, details, conversationId, messageId)
                .onSuccess { _statusBanner.value = "Report recorded locally on this device (not sent remotely)." }
                .onFailure { _errorMessage.value = it.message }
        }
    }

    // ─── Preferences (DataStore) ─────────────────────────────────────────────────

    fun updatePreference(id: String, value: String) {
        val next = _preferences.value.toMutableMap().apply { put(id, value) }
        _preferences.value = next
        viewModelScope.launch(Dispatchers.IO) {
            DirectPreferencesStore.saveValues(appContext, next)
            DirectPreferencesRegistry.saveValues(appContext, next)
        }
    }

    fun resetPreferencesToDefaults() {
        val defaults = DirectPreferencesRegistry.allSettings.associate { it.id to it.defaultValue }
        _preferences.value = defaults
        viewModelScope.launch(Dispatchers.IO) {
            DirectPreferencesStore.saveValues(appContext, defaults)
            DirectPreferencesRegistry.saveValues(appContext, defaults)
        }
        _statusBanner.value = "Reset ${defaults.size} local Direct settings to defaults."
    }

    // ─── Notifications (Local Only) ──────────────────────────────────────────────

    private fun maybePostLocalNotification(
        conversation: DirectConversation,
        senderUid: String,
        preview: String,
        channelId: String
    ) {
        val myUid = _activeProfileId.value
        val hideLockScreen = _preferences.value["notifications_ch_preview_0"]?.toBooleanStrictOrNull() ?: true
        val soundEnabled = _preferences.value["notifications_ch_sound_0"]?.toBooleanStrictOrNull() ?: true
        val vibEnabled = _preferences.value["notifications_ch_vib_0"]?.toBooleanStrictOrNull() ?: true
        val groupEnabled = _preferences.value["notifications_ch_group_0"]?.toBooleanStrictOrNull() ?: true
        val muted = myUid in conversation.mutedByUids
        val activeChatId = (_currentRoute.value as? DirectRoute.Chat)?.conversationId?.takeIf { _isOverlayOpen.value }
        if (conversation.id == activeChatId && senderUid == myUid) return
        DirectNotificationManager.showLocalNotification(
            context = appContext,
            conversationId = conversation.id,
            senderName = conversation.peerDisplayName(myUid),
            previewText = preview,
            channelId = channelId,
            hidePreviewOnLockScreen = hideLockScreen,
            soundEnabled = soundEnabled,
            vibrationEnabled = vibEnabled,
            groupingEnabled = groupEnabled,
            muted = muted
        )
    }

    fun getNotificationDiagnostics(): DirectNotificationDiagnostics =
        DirectNotificationManager.getDiagnostics(
            context = appContext,
            lockScreenHidden = _preferences.value["notifications_ch_preview_0"]?.toBooleanStrictOrNull() ?: true
        )

    fun openSystemNotificationSettings() =
        DirectNotificationManager.openSystemNotificationSettings(appContext)

    // ─── Cache, Diagnostics & Direct Backup/Restore ──────────────────────────────

    fun clearLocalMediaCache() {
        viewModelScope.launch(Dispatchers.IO) {
            val freed = DirectMediaManager.clearLocalCacheOnly(appContext)
            _statusBanner.value = "Cleared ${DirectMediaManager.formatBytes(freed)} of thumbnail & temp cache."
            refreshDiagnostics()
        }
    }

    fun getMediaCacheBytes(): Long = DirectMediaManager.calculateCacheBytes(appContext)

    fun refreshDiagnostics() {
        viewModelScope.launch(Dispatchers.IO) {
            _diagnostics.value = repository.collectDiagnostics(_activeProfileId.value)
        }
    }

    fun cleanOrphanMediaFiles() {
        viewModelScope.launch(Dispatchers.IO) {
            val (count, bytes) = repository.cleanOrphanMedia()
            _statusBanner.value = "Removed $count orphaned file(s) (${DirectMediaManager.formatBytes(bytes)})."
            refreshDiagnostics()
        }
    }

    fun validatePreferencesJsonNow() {
        viewModelScope.launch(Dispatchers.IO) {
            val raw = DirectPreferencesStore.exportOverridesJson(appContext)
            val (_, msg) = DirectDiagnosticsEngine.validatePreferencesJson(raw)
            _statusBanner.value = msg
        }
    }

    fun clearRecentErrors() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.clearErrorLogs()
            refreshDiagnostics()
            _statusBanner.value = "Cleared local diagnostic error logs."
        }
    }

    fun exportDiagnosticsReport(redacted: Boolean = true) {
        viewModelScope.launch(Dispatchers.IO) {
            val snap = repository.collectDiagnostics(_activeProfileId.value)
            _diagnostics.value = snap
            val report = DirectDiagnosticsEngine.buildReportJson(snap, redacted = redacted)
            DirectDiagnosticsEngine.shareDiagnosticsReport(appContext, report)
                .onSuccess {
                    _statusBanner.value = if (redacted) "Exported redacted diagnostics report." else "Exported full diagnostics report."
                }
                .onFailure { _errorMessage.value = it.message ?: "Export failed." }
        }
    }

    fun refreshBackupsList() {
        viewModelScope.launch(Dispatchers.IO) {
            _localBackups.value = DirectBackupEngine.listLocalBackups(appContext)
        }
    }

    fun createDirectBackup(includeMedia: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            _busy.value = true
            repository.exportDirectBackup(includeMedia)
                .onSuccess { file ->
                    _localBackups.value = DirectBackupEngine.listLocalBackups(appContext)
                    _statusBanner.value = "Backup created: ${file.name} (${DirectMediaManager.formatBytes(file.length())})"
                }
                .onFailure { _errorMessage.value = it.message ?: "Backup failed." }
            _busy.value = false
        }
    }

    fun inspectBackupFile(file: File) {
        viewModelScope.launch(Dispatchers.IO) {
            _busy.value = true
            repository.inspectDirectBackup(file)
                .onSuccess { _backupPreview.value = it }
                .onFailure { _errorMessage.value = it.message ?: "Invalid backup archive." }
            _busy.value = false
        }
    }

    fun stageAndInspectBackupUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            _busy.value = true
            DirectBackupEngine.stageBackupFromUri(appContext, uri)
                .onSuccess { file ->
                    repository.inspectDirectBackup(file)
                        .onSuccess { _backupPreview.value = it }
                        .onFailure { _errorMessage.value = it.message ?: "Invalid backup archive." }
                }
                .onFailure { _errorMessage.value = it.message ?: "Could not read backup file." }
            _busy.value = false
        }
    }

    fun clearBackupPreview() {
        _backupPreview.value = null
    }

    fun confirmRestoreBackup(conflictMode: BackupConflictMode) {
        val preview = _backupPreview.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            _busy.value = true
            repository.restoreDirectBackup(File(preview.rawFilePath), conflictMode)
                .onSuccess { msg ->
                    _backupPreview.value = null
                    _preferences.value = DirectPreferencesStore.loadValues(appContext)
                    _localBackups.value = DirectBackupEngine.listLocalBackups(appContext)
                    _statusBanner.value = msg
                }
                .onFailure { _errorMessage.value = it.message ?: "Restore failed." }
            _busy.value = false
        }
    }

    fun shareBackup(file: File) {
        DirectBackupEngine.shareBackupFile(appContext, file)
            .onFailure { _errorMessage.value = it.message ?: "Share failed." }
    }

    override fun onCleared() {
        super.onCleared()
        userObserverJobs.forEach { it.cancel() }
        stopChatListeners()
        voiceRecorder.releaseAll()
    }
}
