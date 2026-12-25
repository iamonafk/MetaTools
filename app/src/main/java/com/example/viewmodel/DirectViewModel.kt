package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.direct.DirectAuthManager
import com.example.data.direct.DirectAuthState
import com.example.data.direct.DirectErrorHandler
import com.example.data.direct.DirectMediaManager
import com.example.data.direct.DirectNotificationManager
import com.example.data.direct.DirectPreferencesRegistry
import com.example.data.direct.DirectRepository
import com.example.data.direct.DirectVoiceRecorder
import com.example.data.direct.OperationType
import com.example.data.direct.VoicePlaybackState
import com.example.data.direct.VoiceRecordingState
import com.example.model.DirectActivityType
import com.example.model.DirectBlockEntry
import com.example.model.DirectBookmarkEntry
import com.example.model.DirectConnectionEntry
import com.example.model.DirectConversation
import com.example.model.DirectConversationPresence
import com.example.model.DirectDeviceSession
import com.example.model.DirectGlobalPresence
import com.example.model.DirectInboxFilter
import com.example.model.DirectMessage
import com.example.model.DirectNotificationDiagnostics
import com.example.model.DirectPendingAttachment
import com.example.model.DirectReportReason
import com.example.model.DirectRestrictedEntry
import com.example.model.DirectSecurityEvent
import com.example.model.DirectUserProfile
import com.example.model.MediaQuality
import com.example.model.MessagePermission
import com.example.model.MessageStatus
import com.example.model.MessageType
import com.example.model.ProfileVisibility
import com.example.model.RequestState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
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
}

class DirectViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    val authManager = DirectAuthManager(appContext)
    val repository = DirectRepository(appContext)
    val voiceRecorder = DirectVoiceRecorder(appContext)

    private val sessionPrefs = appContext.getSharedPreferences("direct_session_meta", Context.MODE_PRIVATE)
    private val localSessionId: String = sessionPrefs.getString("session_id", null)
        ?: UUID.randomUUID().toString().also { sessionPrefs.edit().putString("session_id", it).apply() }

    val authState: StateFlow<DirectAuthState> = authManager.authState

    private val _isOverlayOpen = MutableStateFlow(false)
    val isOverlayOpen: StateFlow<Boolean> = _isOverlayOpen.asStateFlow()

    private val _currentRoute = MutableStateFlow<DirectRoute>(DirectRoute.Inbox)
    val currentRoute: StateFlow<DirectRoute> = _currentRoute.asStateFlow()

    private val _myProfile = MutableStateFlow<DirectUserProfile?>(null)
    val myProfile: StateFlow<DirectUserProfile?> = _myProfile.asStateFlow()

    private val _conversations = MutableStateFlow<List<DirectConversation>>(emptyList())
    val conversations: StateFlow<List<DirectConversation>> = _conversations.asStateFlow()

    private val _inboxFilter = MutableStateFlow(DirectInboxFilter.PRIMARY)
    val inboxFilter: StateFlow<DirectInboxFilter> = _inboxFilter.asStateFlow()

    private val _inboxSearchQuery = MutableStateFlow("")
    val inboxSearchQuery: StateFlow<String> = _inboxSearchQuery.asStateFlow()

    private val _activeMessages = MutableStateFlow<List<DirectMessage>>(emptyList())
    val activeMessages: StateFlow<List<DirectMessage>> = _activeMessages.asStateFlow()

    private val _pendingFailedMessages = MutableStateFlow<List<DirectMessage>>(emptyList())
    val pendingFailedMessages: StateFlow<List<DirectMessage>> = _pendingFailedMessages.asStateFlow()

    private val _activeMessageLimit = MutableStateFlow(60)
    val activeMessageLimit: StateFlow<Int> = _activeMessageLimit.asStateFlow()

    private val _chatPresence = MutableStateFlow<List<DirectConversationPresence>>(emptyList())
    val chatPresence: StateFlow<List<DirectConversationPresence>> = _chatPresence.asStateFlow()

    private val _globalPresence = MutableStateFlow<Map<String, DirectGlobalPresence>>(emptyMap())
    val globalPresence: StateFlow<Map<String, DirectGlobalPresence>> = _globalPresence.asStateFlow()

    private val _discoveryResults = MutableStateFlow<List<DirectUserProfile>>(emptyList())
    val discoveryResults: StateFlow<List<DirectUserProfile>> = _discoveryResults.asStateFlow()

    private val _blocks = MutableStateFlow<List<DirectBlockEntry>>(emptyList())
    val blocks: StateFlow<List<DirectBlockEntry>> = _blocks.asStateFlow()

    private val _restricted = MutableStateFlow<List<DirectRestrictedEntry>>(emptyList())
    val restricted: StateFlow<List<DirectRestrictedEntry>> = _restricted.asStateFlow()

    private val _connections = MutableStateFlow<List<DirectConnectionEntry>>(emptyList())
    val connections: StateFlow<List<DirectConnectionEntry>> = _connections.asStateFlow()

    private val _bookmarks = MutableStateFlow<List<DirectBookmarkEntry>>(emptyList())
    val bookmarks: StateFlow<List<DirectBookmarkEntry>> = _bookmarks.asStateFlow()

    private val _sessions = MutableStateFlow<List<DirectDeviceSession>>(emptyList())
    val sessions: StateFlow<List<DirectDeviceSession>> = _sessions.asStateFlow()

    private val _securityEvents = MutableStateFlow<List<DirectSecurityEvent>>(emptyList())
    val securityEvents: StateFlow<List<DirectSecurityEvent>> = _securityEvents.asStateFlow()

    private val _pendingAttachment = MutableStateFlow<DirectPendingAttachment?>(null)
    val pendingAttachment: StateFlow<DirectPendingAttachment?> = _pendingAttachment.asStateFlow()

    private val _selectedQuality = MutableStateFlow(MediaQuality.HD)
    val selectedQuality: StateFlow<MediaQuality> = _selectedQuality.asStateFlow()

    private val _preferences = MutableStateFlow<Map<String, String>>(emptyMap())
    val preferences: StateFlow<Map<String, String>> = _preferences.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    val voiceRecordingState: StateFlow<VoiceRecordingState> = voiceRecorder.recordingState
    val voicePlaybackState: StateFlow<VoicePlaybackState> = voiceRecorder.playbackState

    val totalUnreadCount: StateFlow<Int> = conversations
        .map { list ->
            val uid = (authState.value as? DirectAuthState.SignedIn)?.uid ?: return@map 0
            list.filter { uid !in it.archivedByUids }.sumOf { it.unreadFor(uid) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private var listenerJobs: List<Job> = emptyList()
    private var chatJobs: List<Job> = emptyList()
    private var heartbeatJob: Job? = null
    private var typingClearJob: Job? = null
    private var voicePollJob: Job? = null
    private var previousUnreadByConv: MutableMap<String, Int> = mutableMapOf()
    private var activeListenersUid: String? = null

    init {
        runCatching { DirectNotificationManager.ensureChannels(appContext) }
        viewModelScope.launch(Dispatchers.IO) {
            _preferences.value = runCatching {
                DirectPreferencesRegistry.loadValues(appContext)
            }.getOrDefault(emptyMap())
        }
        // Guarded listener activation: ONLY listen to Firestore when signed in!
        viewModelScope.launch {
            authState.collect { state ->
                when (state) {
                    is DirectAuthState.SignedIn -> {
                        if (activeListenersUid != state.uid) {
                            startUserListeners(state.uid)
                        }
                    }
                    is DirectAuthState.SignedOut -> {
                        stopAllListeners()
                    }
                    else -> Unit
                }
            }
        }
    }

    private fun startUserListeners(uid: String) {
        stopAllListeners()
        activeListenersUid = uid
        previousUnreadByConv.clear()

        val profileJob = viewModelScope.launch {
            repository.observeMyProfile(uid)
                .catch { e -> handleFlowError(e, OperationType.GET, "publicProfiles/$uid") }
                .collect { profile ->
                    _myProfile.value = profile
                    if (profile != null) {
                        repository.updateGlobalPresence(
                            online = true,
                            visible = profile.showOnlineStatus && !profile.deactivated
                        )
                    }
                }
        }

        val convJob = viewModelScope.launch {
            repository.observeConversations(uid)
                .catch { e -> handleFlowError(e, OperationType.LIST, "conversations") }
                .collect { list ->
                    maybeNotifyNewUnread(uid, list)
                    _conversations.value = list
                }
        }

        val presenceJob = viewModelScope.launch {
            repository.observeVisiblePresence()
                .catch { e -> handleFlowError(e, OperationType.LIST, "presence") }
                .collect { map -> _globalPresence.value = map }
        }

        val blocksJob = viewModelScope.launch {
            repository.observeBlocks(uid)
                .catch { e -> handleFlowError(e, OperationType.LIST, "users/blocks") }
                .collect { _blocks.value = it }
        }

        val restrictedJob = viewModelScope.launch {
            repository.observeRestricted(uid)
                .catch { e -> handleFlowError(e, OperationType.LIST, "users/restricted") }
                .collect { _restricted.value = it }
        }

        val connJob = viewModelScope.launch {
            repository.observeConnections(uid)
                .catch { e -> handleFlowError(e, OperationType.LIST, "users/connections") }
                .collect { _connections.value = it }
        }

        val bookmarksJob = viewModelScope.launch {
            repository.observeBookmarks(uid)
                .catch { e -> handleFlowError(e, OperationType.LIST, "users/bookmarks") }
                .collect { _bookmarks.value = it }
        }

        val sessionsJob = viewModelScope.launch {
            repository.observeSessions(uid)
                .catch { e -> handleFlowError(e, OperationType.LIST, "users/sessions") }
                .collect { _sessions.value = it }
        }

        val eventsJob = viewModelScope.launch {
            repository.observeSecurityEvents(uid)
                .catch { e -> handleFlowError(e, OperationType.LIST, "users/securityEvents") }
                .collect { _securityEvents.value = it }
        }

        listenerJobs = listOf(profileJob, convJob, presenceJob, blocksJob, restrictedJob, connJob, bookmarksJob, sessionsJob, eventsJob)

        viewModelScope.launch {
            repository.registerCurrentSession(localSessionId)
        }

        heartbeatJob = viewModelScope.launch {
            while (true) {
                delay(45_000L)
                val profile = _myProfile.value
                val visible = profile?.showOnlineStatus != false && profile?.deactivated != true
                repository.updateGlobalPresence(online = true, visible = visible)
            }
        }
    }

    private fun stopAllListeners() {
        listenerJobs.forEach { it.cancel() }
        listenerJobs = emptyList()
        chatJobs.forEach { it.cancel() }
        chatJobs = emptyList()
        heartbeatJob?.cancel()
        heartbeatJob = null
        typingClearJob?.cancel()
        typingClearJob = null
        activeListenersUid = null
        _myProfile.value = null
        _conversations.value = emptyList()
        _activeMessages.value = emptyList()
        _pendingFailedMessages.value = emptyList()
        _chatPresence.value = emptyList()
        _globalPresence.value = emptyMap()
        _discoveryResults.value = emptyList()
        _blocks.value = emptyList()
        _restricted.value = emptyList()
        _connections.value = emptyList()
        _bookmarks.value = emptyList()
        _sessions.value = emptyList()
        _securityEvents.value = emptyList()
    }

    private fun handleFlowError(error: Throwable, op: OperationType, path: String) {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (error is CancellationException && fsError == null) throw error
        _errorMessage.value = DirectErrorHandler.handleFirestoreError(error, op, path)
    }

    private fun maybeNotifyNewUnread(uid: String, nextList: List<DirectConversation>) {
        val activeChatId = (_currentRoute.value as? DirectRoute.Chat)?.conversationId
            ?.takeIf { _isOverlayOpen.value }
        val hideLockScreen = _preferences.value["notifications_alerts_ch_preview_0"]?.toBooleanStrictOrNull() ?: true

        nextList.forEach { conv ->
            val prev = previousUnreadByConv[conv.id]
            val unread = conv.unreadFor(uid)
            if (prev != null && unread > prev && conv.id != activeChatId && conv.lastMessageSenderUid != uid) {
                val muted = uid in conv.mutedByUids
                val channel = when {
                    conv.requestState == RequestState.PENDING.name -> DirectNotificationManager.CH_REQUESTS
                    conv.lastMessageType == MessageType.VOICE.name -> DirectNotificationManager.CH_VOICE
                    conv.lastMessageType == MessageType.PHOTO.name || conv.lastMessageType == MessageType.VIDEO.name -> DirectNotificationManager.CH_MEDIA
                    else -> DirectNotificationManager.CH_MESSAGES
                }
                DirectNotificationManager.showMessageNotification(
                    context = appContext,
                    conversationId = conv.id,
                    senderName = conv.peerDisplayName(uid),
                    previewText = conv.lastMessagePreview.ifBlank { "New message" },
                    channelId = channel,
                    hidePreviewOnLockScreen = hideLockScreen,
                    muted = muted
                )
            }
            previousUnreadByConv[conv.id] = unread
        }
    }

    // ─── Navigation & Auth ───────────────────────────────────────────────────────

    fun openDirect(initialConversationId: String? = null) {
        _isOverlayOpen.value = true
        if (!initialConversationId.isNullOrBlank()) {
            openConversation(initialConversationId)
        } else {
            _currentRoute.value = DirectRoute.Inbox
        }
    }

    fun openUsersHub() {
        _isOverlayOpen.value = true
        _currentRoute.value = DirectRoute.UsersHub
    }

    fun navigateTo(route: DirectRoute) {
        if (route is DirectRoute.Chat) {
            openConversation(route.conversationId)
        } else {
            stopChatListeners()
            _currentRoute.value = route
        }
    }

    fun navigateBack(): Boolean {
        return when (_currentRoute.value) {
            is DirectRoute.MediaGallery -> {
                val cid = (_currentRoute.value as DirectRoute.MediaGallery).conversationId
                _currentRoute.value = DirectRoute.Chat(cid)
                true
            }
            is DirectRoute.SettingsBrowser -> {
                _currentRoute.value = DirectRoute.UsersHub
                true
            }
            is DirectRoute.Chat, is DirectRoute.Discovery, is DirectRoute.UsersHub -> {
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

    fun tryAutoSignIn(activityContext: Context) {
        if (authState.value is DirectAuthState.SignedIn) return
        viewModelScope.launch {
            authManager.attemptAutoSignIn(activityContext)
        }
    }

    fun signInWithGoogle(activityContext: Context) {
        viewModelScope.launch {
            _errorMessage.value = null
            val res = authManager.signInWithGoogle(activityContext)
            res.onSuccess {
                _statusBanner.value = "Signed in as ${it.displayName ?: "MetaTools User"}."
            }.onFailure {
                _errorMessage.value = it.message ?: "Google Sign-In failed."
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            val uid = (authState.value as? DirectAuthState.SignedIn)?.uid
            if (uid != null) {
                runCatching { repository.updateGlobalPresence(online = false, visible = false) }
                runCatching { repository.revokeSession(localSessionId) }
            }
            stopAllListeners()
            authManager.signOut()
            _statusBanner.value = "Signed out of MetaTools Direct."
        }
    }

    fun clearBanners() {
        _statusBanner.value = null
        _errorMessage.value = null
    }

    // ─── Profile & Discovery ─────────────────────────────────────────────────────

    fun saveProfile(
        displayName: String,
        username: String,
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
        minorSafeMode: Boolean
    ) {
        viewModelScope.launch {
            _busy.value = true
            _errorMessage.value = null
            val result = repository.saveProfileWithUsername(
                displayName, username, bio, avatarBase64, visibility,
                discoverable, showOnlineStatus, showLastSeen, showTypingIndicator,
                showActivityStatus, allowMessageRequests, readReceiptsEnabled, minorSafeMode
            )
            _busy.value = false
            result.onSuccess {
                _myProfile.value = it
                _statusBanner.value = "Profile saved (@${it.username})."
            }.onFailure {
                _errorMessage.value = it.message ?: "Could not save profile."
            }
        }
    }

    fun deactivateAccount() {
        val current = _myProfile.value ?: return
        saveProfile(
            displayName = current.displayName,
            username = current.username,
            bio = current.bio,
            avatarBase64 = current.avatarBase64,
            visibility = ProfileVisibility.PRIVATE,
            discoverable = false,
            showOnlineStatus = false,
            showLastSeen = false,
            showTypingIndicator = false,
            showActivityStatus = false,
            allowMessageRequests = MessagePermission.NOBODY,
            readReceiptsEnabled = false,
            minorSafeMode = true
        )
        viewModelScope.launch {
            repository.saveProfileWithUsername(
                current.displayName, current.username, current.bio, current.avatarBase64,
                ProfileVisibility.PRIVATE, false, false, false, false, false,
                MessagePermission.NOBODY, false, true, deactivated = true
            )
            repository.logSecurityEvent("Account deactivated", "Profile hidden from discovery and presence.", "WARNING")
            signOut()
        }
    }

    suspend fun checkUsernameAvailability(username: String): Result<Boolean> =
        repository.isUsernameAvailable(username)

    fun searchDiscovery(query: String) {
        viewModelScope.launch {
            _busy.value = true
            val res = repository.searchDiscoverableProfiles(query)
            _busy.value = false
            val blockedIds = _blocks.value.map { it.blockedUid }.toSet()
            res.onSuccess { list ->
                _discoveryResults.value = list.filter { it.id !in blockedIds }
            }.onFailure {
                _errorMessage.value = it.message ?: "Unable to load profiles."
            }
        }
    }

    fun startChatWithProfile(peer: DirectUserProfile) {
        val myUid = (authState.value as? DirectAuthState.SignedIn)?.uid ?: return
        val mine = _myProfile.value ?: DirectUserProfile(
            id = myUid,
            username = "user_${myUid.take(6)}",
            displayName = (authState.value as? DirectAuthState.SignedIn)?.displayName ?: "MetaTools User"
        )
        val connected = _connections.value.any { it.targetUid == peer.id && it.status == "CONNECTED" }
        viewModelScope.launch {
            _busy.value = true
            val res = repository.getOrCreateDirectConversation(mine, peer, connected)
            _busy.value = false
            res.onSuccess { conv ->
                openConversation(conv.id)
            }.onFailure {
                _errorMessage.value = it.message ?: "Unable to open conversation."
            }
        }
    }

    // ─── Conversations & Messages ────────────────────────────────────────────────

    fun setInboxFilter(filter: DirectInboxFilter) {
        _inboxFilter.value = filter
    }

    fun setInboxSearchQuery(query: String) {
        _inboxSearchQuery.value = query
    }

    fun openConversation(conversationId: String) {
        val uid = (authState.value as? DirectAuthState.SignedIn)?.uid ?: return
        stopChatListeners()
        _activeMessageLimit.value = 60
        _currentRoute.value = DirectRoute.Chat(conversationId)

        val msgJob = viewModelScope.launch {
            repository.observeMessages(conversationId, uid, _activeMessageLimit.value)
                .catch { e -> handleFlowError(e, OperationType.LIST, "conversations/$conversationId/messages") }
                .collect { msgs ->
                    _activeMessages.value = msgs
                    markUnreadMessagesRead(conversationId, uid, msgs)
                }
        }
        val presJob = viewModelScope.launch {
            repository.observeChatPresence(conversationId, uid)
                .catch { e -> handleFlowError(e, OperationType.LIST, "conversations/$conversationId/presence") }
                .collect { _chatPresence.value = it }
        }
        chatJobs = listOf(msgJob, presJob)

        val conv = _conversations.value.firstOrNull { it.id == conversationId }
        if (conv != null && conv.unreadFor(uid) > 0) {
            viewModelScope.launch { repository.setUnreadCount(conv, uid, 0L) }
        }
    }

    fun loadOlderMessages(conversationId: String) {
        val uid = (authState.value as? DirectAuthState.SignedIn)?.uid ?: return
        _activeMessageLimit.value = (_activeMessageLimit.value + 50).coerceAtMost(500)
        chatJobs.firstOrNull()?.cancel()
        val msgJob = viewModelScope.launch {
            repository.observeMessages(conversationId, uid, _activeMessageLimit.value)
                .catch { e -> handleFlowError(e, OperationType.LIST, "conversations/$conversationId/messages") }
                .collect { _activeMessages.value = it }
        }
        chatJobs = listOfNotNull(msgJob, chatJobs.getOrNull(1))
    }

    private fun stopChatListeners() {
        val activeConvId = (_currentRoute.value as? DirectRoute.Chat)?.conversationId
        val activeConv = activeConvId?.let { id -> _conversations.value.firstOrNull { it.id == id } }
        if (activeConv != null) {
            viewModelScope.launch {
                repository.updateChatActivity(activeConv.id, activeConv.memberUids, DirectActivityType.NONE)
            }
        }
        chatJobs.forEach { it.cancel() }
        chatJobs = emptyList()
        _activeMessages.value = emptyList()
        _chatPresence.value = emptyList()
        _pendingAttachment.value = null
    }

    private fun markUnreadMessagesRead(conversationId: String, myUid: String, messages: List<DirectMessage>) {
        val readEnabled = _myProfile.value?.readReceiptsEnabled != false
        if (!readEnabled) return
        val unread = messages.filter { it.senderUid != myUid && myUid !in it.readByUids }.takeLast(15)
        if (unread.isEmpty()) return
        viewModelScope.launch {
            unread.forEach { repository.markMessageRead(conversationId, it) }
            val conv = _conversations.value.firstOrNull { it.id == conversationId }
            if (conv != null && conv.unreadFor(myUid) > 0) {
                repository.setUnreadCount(conv, myUid, 0L)
            }
        }
    }

    fun reportActivity(conversation: DirectConversation, activity: DirectActivityType) {
        val showTyping = _myProfile.value?.showTypingIndicator != false
        val showActivity = _myProfile.value?.showActivityStatus != false
        if (activity == DirectActivityType.TYPING && !showTyping) return
        if (activity != DirectActivityType.TYPING && activity != DirectActivityType.NONE && !showActivity) return

        viewModelScope.launch {
            repository.updateChatActivity(conversation.id, conversation.memberUids, activity)
        }
        typingClearJob?.cancel()
        if (activity != DirectActivityType.NONE) {
            typingClearJob = viewModelScope.launch {
                delay(4_500L)
                repository.updateChatActivity(conversation.id, conversation.memberUids, DirectActivityType.NONE)
            }
        }
    }

    fun sendTextMessage(conversation: DirectConversation, text: String, replyTo: DirectMessage? = null) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val myUid = (authState.value as? DirectAuthState.SignedIn)?.uid ?: return
        val tempId = "msg_${UUID.randomUUID()}"
        val optimistic = DirectMessage(
            id = tempId,
            conversationId = conversation.id,
            memberUids = conversation.memberUids,
            senderUid = myUid,
            clientTempId = tempId,
            type = MessageType.TEXT.name,
            text = trimmed,
            status = MessageStatus.SENDING.name,
            replyToMessageId = replyTo?.id.orEmpty(),
            replyToPreview = replyTo?.let { it.text.ifBlank { it.type } }.orEmpty()
        )
        _pendingFailedMessages.value = _pendingFailedMessages.value + optimistic
        viewModelScope.launch {
            reportActivity(conversation, DirectActivityType.SENDING_MESSAGE)
            val res = repository.sendMessage(
                conversation = conversation,
                type = MessageType.TEXT,
                text = trimmed,
                replyToMessage = replyTo,
                clientTempId = tempId
            )
            res.onSuccess {
                _pendingFailedMessages.value = _pendingFailedMessages.value.filterNot { m -> m.clientTempId == tempId }
                reportActivity(conversation, DirectActivityType.NONE)
            }.onFailure { err ->
                _pendingFailedMessages.value = _pendingFailedMessages.value.map { m ->
                    if (m.clientTempId == tempId) m.copy(status = MessageStatus.FAILED.name) else m
                }
                _errorMessage.value = err.message ?: "Message failed to send."
            }
        }
    }

    fun retryFailedMessage(conversation: DirectConversation, failed: DirectMessage) {
        _pendingFailedMessages.value = _pendingFailedMessages.value.filterNot { it.clientTempId == failed.clientTempId }
        sendTextMessage(conversation, failed.text)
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
        viewModelScope.launch {
            _busy.value = true
            reportActivity(conversation, DirectActivityType.UPLOADING_MEDIA)
            val uri = Uri.parse(att.uriString)
            val payloadRes = when (att.type) {
                MessageType.PHOTO -> DirectMediaManager.encodeImageFromUri(
                    appContext, uri, att.fileName, att.quality
                )
                MessageType.VIDEO -> DirectMediaManager.prepareVideoPayload(
                    appContext, uri, att.fileName, att.mimeType, att.originalSizeBytes, att.quality
                )
                else -> DirectMediaManager.encodeImageFromUri(appContext, uri, att.fileName, att.quality)
            }
            payloadRes.onSuccess { payload ->
                val sendRes = repository.sendMessage(
                    conversation = conversation,
                    type = att.type,
                    text = caption,
                    mediaPayload = payload,
                    mediaQuality = att.quality,
                    replyToMessage = replyTo
                )
                sendRes.onSuccess {
                    _pendingAttachment.value = null
                    if (payload.storageNote.isNotBlank()) _statusBanner.value = payload.storageNote
                }.onFailure { _errorMessage.value = it.message ?: "Media send failed." }
            }.onFailure {
                _errorMessage.value = it.message ?: "Could not prepare media."
            }
            _busy.value = false
            reportActivity(conversation, DirectActivityType.NONE)
        }
    }

    // ─── Voice Notes ─────────────────────────────────────────────────────────────

    fun startVoiceRecording(conversation: DirectConversation) {
        val res = voiceRecorder.startRecording()
        res.onSuccess {
            reportActivity(conversation, DirectActivityType.RECORDING_VOICE)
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

    fun cancelVoiceRecording(conversation: DirectConversation) {
        voicePollJob?.cancel()
        voiceRecorder.cancelRecording()
        reportActivity(conversation, DirectActivityType.NONE)
    }

    fun finishVoiceForPreview() {
        voicePollJob?.cancel()
        voiceRecorder.finishRecordingForPreview()
    }

    fun sendVoiceNote(conversation: DirectConversation, replyTo: DirectMessage? = null) {
        val state = voiceRecorder.recordingState.value
        val file = state.outputFilePath?.let(::File) ?: return
        viewModelScope.launch {
            _busy.value = true
            val base64 = voiceRecorder.encodeVoiceBase64(file)
            val note = if (base64 == null) {
                "Voice clip (${DirectMediaManager.formatBytes(file.length())}) exceeded inline Firestore limit; stored locally."
            } else ""
            val payload = com.example.data.direct.EncodedMediaPayload(
                mediaBase64 = base64.orEmpty(),
                thumbBase64 = "",
                mimeType = "audio/mp4",
                fileName = file.name,
                sizeBytes = file.length(),
                storageNote = note
            )
            repository.sendMessage(
                conversation = conversation,
                type = MessageType.VOICE,
                text = "",
                mediaPayload = payload,
                mediaQuality = _selectedQuality.value,
                mediaDurationMs = state.durationMs,
                replyToMessage = replyTo
            ).onSuccess {
                voiceRecorder.clearPreview()
                if (note.isNotBlank()) _statusBanner.value = note
            }.onFailure {
                _errorMessage.value = it.message ?: "Could not send voice note."
            }
            _busy.value = false
            reportActivity(conversation, DirectActivityType.NONE)
        }
    }

    fun playVoiceMessage(message: DirectMessage) {
        val file = voiceRecorder.materializeBase64ToCache(message.id, message.mediaBase64)
        if (file == null) {
            _errorMessage.value = "Audio payload not attached to this message."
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

    // ─── Message & Conversation Actions ──────────────────────────────────────────

    fun editMessage(cid: String, messageId: String, newText: String) {
        viewModelScope.launch {
            repository.editMessageText(cid, messageId, newText)
                .onFailure { _errorMessage.value = it.message }
        }
    }

    fun deleteForEveryone(cid: String, messageId: String) {
        viewModelScope.launch {
            repository.deleteMessageForEveryone(cid, messageId)
                .onFailure { _errorMessage.value = it.message }
        }
    }

    fun deleteForMe(cid: String, message: DirectMessage) {
        viewModelScope.launch {
            repository.deleteMessageForMe(cid, message)
                .onFailure { _errorMessage.value = it.message }
        }
    }

    fun reactToMessage(cid: String, message: DirectMessage, emoji: String) {
        viewModelScope.launch {
            repository.toggleReaction(cid, message, emoji)
                .onFailure { _errorMessage.value = it.message }
        }
    }

    fun togglePinMessage(cid: String, message: DirectMessage) {
        viewModelScope.launch {
            repository.togglePinMessage(cid, message)
                .onFailure { _errorMessage.value = it.message }
        }
    }

    fun bookmarkMessage(cid: String, message: DirectMessage, senderName: String) {
        viewModelScope.launch {
            repository.bookmarkMessage(cid, message, senderName)
                .onSuccess { _statusBanner.value = "Message bookmarked." }
                .onFailure { _errorMessage.value = it.message }
        }
    }

    fun forwardMessage(targetConv: DirectConversation, original: DirectMessage, fromName: String) {
        viewModelScope.launch {
            repository.sendMessage(
                conversation = targetConv,
                type = MessageType.fromRaw(original.type),
                text = original.text,
                forwardedFrom = fromName
            ).onSuccess {
                _statusBanner.value = "Forwarded to ${targetConv.peerDisplayName((authState.value as? DirectAuthState.SignedIn)?.uid.orEmpty())}."
            }.onFailure { _errorMessage.value = it.message }
        }
    }

    fun toggleConversationFlag(conversation: DirectConversation, field: String) {
        viewModelScope.launch {
            repository.toggleConversationListFlag(conversation, field)
                .onFailure { _errorMessage.value = it.message }
        }
    }

    fun markConversationUnread(conversation: DirectConversation) {
        val uid = (authState.value as? DirectAuthState.SignedIn)?.uid ?: return
        viewModelScope.launch {
            repository.setUnreadCount(conversation, uid, 1L)
        }
    }

    fun respondToRequest(conversationId: String, accept: Boolean) {
        viewModelScope.launch {
            repository.updateConversationRequestState(
                conversationId,
                if (accept) RequestState.ACCEPTED else RequestState.DECLINED
            ).onSuccess {
                _statusBanner.value = if (accept) "Request accepted." else "Request declined."
            }.onFailure { _errorMessage.value = it.message }
        }
    }

    fun clearConversation(conversation: DirectConversation) {
        viewModelScope.launch {
            repository.clearConversationForMe(conversation)
                .onSuccess { _statusBanner.value = "Conversation cleared on your account." }
                .onFailure { _errorMessage.value = it.message }
        }
    }

    // ─── Safety, Sessions & Reports ──────────────────────────────────────────────

    fun blockUser(targetUid: String, username: String, displayName: String, reason: String = "") {
        viewModelScope.launch {
            repository.blockUser(targetUid, username, displayName, reason)
                .onSuccess { _statusBanner.value = "@$username blocked." }
                .onFailure { _errorMessage.value = it.message }
        }
    }

    fun unblockUser(targetUid: String) {
        viewModelScope.launch {
            repository.unblockUser(targetUid)
                .onSuccess { _statusBanner.value = "User unblocked." }
                .onFailure { _errorMessage.value = it.message }
        }
    }

    fun restrictUser(targetUid: String, username: String, displayName: String) {
        viewModelScope.launch {
            repository.restrictUser(targetUid, username, displayName)
                .onSuccess { _statusBanner.value = "@$username restricted." }
                .onFailure { _errorMessage.value = it.message }
        }
    }

    fun unrestrictUser(targetUid: String) {
        viewModelScope.launch {
            repository.unrestrictUser(targetUid)
                .onSuccess { _statusBanner.value = "Restriction removed." }
                .onFailure { _errorMessage.value = it.message }
        }
    }

    fun connectWithUser(peer: DirectUserProfile) {
        viewModelScope.launch {
            repository.setConnection(peer.id, peer.username, peer.displayName, "CONNECTED")
                .onSuccess { _statusBanner.value = "Connected with @${peer.username}." }
                .onFailure { _errorMessage.value = it.message }
        }
    }

    fun revokeSession(sessionId: String) {
        viewModelScope.launch {
            repository.revokeSession(sessionId)
                .onSuccess { _statusBanner.value = "Session revoked." }
                .onFailure { _errorMessage.value = it.message }
        }
    }

    fun submitAbuseReport(
        reportedUid: String,
        reason: DirectReportReason,
        details: String,
        conversationId: String = "",
        messageId: String = ""
    ) {
        viewModelScope.launch {
            repository.submitReport(reportedUid, reason, details, conversationId, messageId)
                .onSuccess { _statusBanner.value = "Safety report submitted." }
                .onFailure { _errorMessage.value = it.message }
        }
    }

    // ─── 1,000+ Direct Preferences Registry ──────────────────────────────────────

    fun updatePreference(id: String, value: String) {
        val next = _preferences.value.toMutableMap().apply { put(id, value) }
        _preferences.value = next
        DirectPreferencesRegistry.saveValues(appContext, next)
    }

    fun syncPreferencesToCloud() {
        val overrides = DirectPreferencesRegistry.exportNonDefaultJson(_preferences.value)
        val minor = _myProfile.value?.minorSafeMode ?: true
        viewModelScope.launch {
            repository.syncPrivatePreferences(overrides, DirectPreferencesRegistry.totalCount, minor)
                .onSuccess { _statusBanner.value = "Synced ${DirectPreferencesRegistry.totalCount} Direct settings privately." }
                .onFailure { _errorMessage.value = it.message ?: "Could not sync settings." }
        }
    }

    fun resetPreferencesToDefaults() {
        val defaults = DirectPreferencesRegistry.allSettings.associate { it.id to it.defaultValue }
        _preferences.value = defaults
        DirectPreferencesRegistry.saveValues(appContext, defaults)
        _statusBanner.value = "Reset ${defaults.size} Direct settings to safe defaults."
    }

    fun clearLocalMediaCache() {
        val freed = DirectMediaManager.clearLocalMediaCache(appContext)
        _statusBanner.value = "Cleared ${DirectMediaManager.formatBytes(freed)} of local Direct cache."
    }

    fun getMediaCacheBytes(): Long = DirectMediaManager.calculateCacheSizeBytes(appContext)

    fun getNotificationDiagnostics(): DirectNotificationDiagnostics =
        DirectNotificationManager.getDiagnostics(
            context = appContext,
            realtimeListenerActive = activeListenersUid != null,
            lockScreenHidden = _preferences.value["notifications_alerts_ch_preview_0"]?.toBooleanStrictOrNull() ?: true
        )

    override fun onCleared() {
        super.onCleared()
        stopAllListeners()
        authManager.release()
        voiceRecorder.releaseAll()
    }
}
