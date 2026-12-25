package com.example.ui.screens.direct

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.direct.DirectAuthState
import com.example.model.DirectMessage
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.DirectRoute
import com.example.viewmodel.DirectViewModel

@Composable
fun DirectRootOverlay(
    viewModel: DirectViewModel,
    onClose: () -> Unit
) {
    val theme = LocalMetaTheme.current
    val context = LocalContext.current

    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val route by viewModel.currentRoute.collectAsStateWithLifecycle()
    val myProfile by viewModel.myProfile.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val inboxFilter by viewModel.inboxFilter.collectAsStateWithLifecycle()
    val inboxSearch by viewModel.inboxSearchQuery.collectAsStateWithLifecycle()
    val activeMessages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val pendingFailed by viewModel.pendingFailedMessages.collectAsStateWithLifecycle()
    val chatPresence by viewModel.chatPresence.collectAsStateWithLifecycle()
    val globalPresence by viewModel.globalPresence.collectAsStateWithLifecycle()
    val discoveryResults by viewModel.discoveryResults.collectAsStateWithLifecycle()
    val blocks by viewModel.blocks.collectAsStateWithLifecycle()
    val restricted by viewModel.restricted.collectAsStateWithLifecycle()
    val connections by viewModel.connections.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val securityEvents by viewModel.securityEvents.collectAsStateWithLifecycle()
    val pendingAttachment by viewModel.pendingAttachment.collectAsStateWithLifecycle()
    val voiceRecording by viewModel.voiceRecordingState.collectAsStateWithLifecycle()
    val voicePlayback by viewModel.voicePlaybackState.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()

    var viewerMessage by remember { mutableStateOf<DirectMessage?>(null) }

    LaunchedEffect(Unit) {
        if (authState is DirectAuthState.SignedOut) {
            viewModel.tryAutoSignIn(context)
        }
    }

    BackHandler {
        if (viewerMessage != null) {
            viewerMessage = null
        } else {
            val handled = viewModel.navigateBack()
            if (!handled) onClose()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(theme.background)
    ) {
        val signedIn = authState as? DirectAuthState.SignedIn
        if (signedIn == null) {
            DirectAuthGateScreen(
                title = if (route is DirectRoute.UsersHub) "MetaTools Users" else "MetaTools Direct",
                authState = authState,
                onSignInClick = { viewModel.signInWithGoogle(context) },
                onBackClick = onClose
            )
            return@Box
        }

        val myUid = signedIn.uid
        when (val r = route) {
            DirectRoute.Inbox -> {
                DirectInboxScreen(
                    myUid = myUid,
                    myProfile = myProfile,
                    conversations = conversations,
                    globalPresence = globalPresence,
                    selectedFilter = inboxFilter,
                    searchQuery = inboxSearch,
                    statusBanner = statusBanner,
                    errorMessage = errorMessage,
                    onDismissBanner = viewModel::clearBanners,
                    onFilterChange = viewModel::setInboxFilter,
                    onSearchChange = viewModel::setInboxSearchQuery,
                    onBackClick = onClose,
                    onProfileClick = { viewModel.navigateTo(DirectRoute.UsersHub) },
                    onNewMessageClick = { viewModel.navigateTo(DirectRoute.Discovery) },
                    onConversationClick = { viewModel.openConversation(it.id) },
                    onTogglePin = { viewModel.toggleConversationFlag(it, "pinnedByUids") },
                    onToggleMute = { viewModel.toggleConversationFlag(it, "mutedByUids") },
                    onToggleArchive = { viewModel.toggleConversationFlag(it, "archivedByUids") },
                    onMarkUnread = viewModel::markConversationUnread,
                    onAcceptRequest = { viewModel.respondToRequest(it, true) },
                    onDeclineRequest = { viewModel.respondToRequest(it, false) }
                )
            }

            is DirectRoute.Chat -> {
                val conv = conversations.firstOrNull { it.id == r.conversationId }
                if (conv == null) {
                    DirectInboxScreen(
                        myUid = myUid,
                        myProfile = myProfile,
                        conversations = conversations,
                        globalPresence = globalPresence,
                        selectedFilter = inboxFilter,
                        searchQuery = inboxSearch,
                        statusBanner = statusBanner,
                        errorMessage = errorMessage ?: "Conversation is unavailable.",
                        onDismissBanner = viewModel::clearBanners,
                        onFilterChange = viewModel::setInboxFilter,
                        onSearchChange = viewModel::setInboxSearchQuery,
                        onBackClick = onClose,
                        onProfileClick = { viewModel.navigateTo(DirectRoute.UsersHub) },
                        onNewMessageClick = { viewModel.navigateTo(DirectRoute.Discovery) },
                        onConversationClick = { viewModel.openConversation(it.id) },
                        onTogglePin = { viewModel.toggleConversationFlag(it, "pinnedByUids") },
                        onToggleMute = { viewModel.toggleConversationFlag(it, "mutedByUids") },
                        onToggleArchive = { viewModel.toggleConversationFlag(it, "archivedByUids") },
                        onMarkUnread = viewModel::markConversationUnread,
                        onAcceptRequest = { viewModel.respondToRequest(it, true) },
                        onDeclineRequest = { viewModel.respondToRequest(it, false) }
                    )
                } else {
                    val peerUid = conv.peerUid(myUid)
                    DirectChatScreen(
                        myUid = myUid,
                        conversation = conv,
                        allConversations = conversations,
                        messages = activeMessages,
                        pendingFailed = pendingFailed,
                        chatPresence = chatPresence,
                        peerGlobalPresence = globalPresence[peerUid],
                        pendingAttachment = pendingAttachment,
                        voiceRecordingState = voiceRecording,
                        voicePlaybackState = voicePlayback,
                        busy = busy,
                        statusBanner = statusBanner,
                        errorMessage = errorMessage,
                        onDismissBanner = viewModel::clearBanners,
                        onBackClick = { viewModel.navigateBack() },
                        onOpenGallery = { viewModel.navigateTo(DirectRoute.MediaGallery(conv.id)) },
                        onLoadOlder = { viewModel.loadOlderMessages(conv.id) },
                        onReportActivity = { viewModel.reportActivity(conv, it) },
                        onSendText = { text, reply -> viewModel.sendTextMessage(conv, text, reply) },
                        onRetryFailed = { failed -> viewModel.retryFailedMessage(conv, failed) },
                        onStageMediaUri = viewModel::stageAttachmentFromUri,
                        onQualityChange = viewModel::setQualityPreset,
                        onClearAttachment = viewModel::clearPendingAttachment,
                        onSendAttachment = { caption, reply -> viewModel.sendPendingAttachment(conv, caption, reply) },
                        onStartVoice = { viewModel.startVoiceRecording(conv) },
                        onToggleVoicePause = viewModel::toggleVoicePause,
                        onCancelVoice = { viewModel.cancelVoiceRecording(conv) },
                        onFinishVoicePreview = viewModel::finishVoiceForPreview,
                        onSendVoice = { reply -> viewModel.sendVoiceNote(conv, reply) },
                        onPlayVoice = viewModel::playVoiceMessage,
                        onSeekVoice = viewModel::seekVoice,
                        onCycleVoiceSpeed = { viewModel.cycleVoiceSpeed() },
                        onEditMessage = { id, newText -> viewModel.editMessage(conv.id, id, newText) },
                        onDeleteForEveryone = { id -> viewModel.deleteForEveryone(conv.id, id) },
                        onDeleteForMe = { msg -> viewModel.deleteForMe(conv.id, msg) },
                        onReact = { msg, emoji -> viewModel.reactToMessage(conv.id, msg, emoji) },
                        onPinMessage = { msg -> viewModel.togglePinMessage(conv.id, msg) },
                        onBookmark = { msg, name -> viewModel.bookmarkMessage(conv.id, msg, name) },
                        onForward = { target, msg, from -> viewModel.forwardMessage(target, msg, from) },
                        onToggleMute = { viewModel.toggleConversationFlag(conv, "mutedByUids") },
                        onTogglePinChat = { viewModel.toggleConversationFlag(conv, "pinnedByUids") },
                        onToggleArchive = { viewModel.toggleConversationFlag(conv, "archivedByUids") },
                        onClearChat = { viewModel.clearConversation(conv) },
                        onBlockPeer = { viewModel.blockUser(peerUid, conv.peerUsername(myUid), conv.peerDisplayName(myUid)) },
                        onReportPeer = { reason, details -> viewModel.submitAbuseReport(peerUid, reason, details, conv.id) },
                        onOpenMediaViewer = { viewerMessage = it }
                    )
                }
            }

            DirectRoute.Discovery -> {
                DirectDiscoveryScreen(
                    results = discoveryResults,
                    connections = connections,
                    globalPresence = globalPresence,
                    busy = busy,
                    statusBanner = statusBanner,
                    errorMessage = errorMessage,
                    onDismissBanner = viewModel::clearBanners,
                    onBackClick = { viewModel.navigateBack() },
                    onSearch = viewModel::searchDiscovery,
                    onStartChat = viewModel::startChatWithProfile,
                    onConnect = viewModel::connectWithUser,
                    onBlock = { viewModel.blockUser(it.id, it.username, it.displayName) },
                    onReport = { peer, reason, details -> viewModel.submitAbuseReport(peer.id, reason, details) }
                )
            }

            is DirectRoute.MediaGallery -> {
                val conv = conversations.firstOrNull { it.id == r.conversationId }
                DirectMediaGalleryScreen(
                    peerName = conv?.peerDisplayName(myUid) ?: "Conversation",
                    messages = activeMessages,
                    cacheSizeBytes = viewModel.getMediaCacheBytes(),
                    onBackClick = { viewModel.navigateBack() },
                    onClearCache = viewModel::clearLocalMediaCache,
                    onPlayVoice = viewModel::playVoiceMessage,
                    onOpenMedia = { viewerMessage = it }
                )
            }

            DirectRoute.UsersHub -> {
                val diagnostics = remember(authState, preferences) { viewModel.getNotificationDiagnostics() }
                MetaToolsUsersScreen(
                    uid = myUid,
                    profile = myProfile,
                    blocks = blocks,
                    restricted = restricted,
                    sessions = sessions,
                    securityEvents = securityEvents,
                    diagnostics = diagnostics,
                    busy = busy,
                    statusBanner = statusBanner,
                    errorMessage = errorMessage,
                    onDismissBanner = viewModel::clearBanners,
                    onBackClick = { viewModel.navigateBack() },
                    onOpenSettingsBrowser = { viewModel.navigateTo(DirectRoute.SettingsBrowser) },
                    onCheckUsername = viewModel::checkUsernameAvailability,
                    onSaveProfile = viewModel::saveProfile,
                    onUnblock = viewModel::unblockUser,
                    onUnrestrict = viewModel::unrestrictUser,
                    onRevokeSession = viewModel::revokeSession,
                    onDeactivate = viewModel::deactivateAccount,
                    onSignOut = viewModel::signOut
                )
            }

            DirectRoute.SettingsBrowser -> {
                DirectSettingsBrowserScreen(
                    values = preferences,
                    statusBanner = statusBanner,
                    errorMessage = errorMessage,
                    onDismissBanner = viewModel::clearBanners,
                    onBackClick = { viewModel.navigateBack() },
                    onUpdateValue = viewModel::updatePreference,
                    onSyncCloud = viewModel::syncPreferencesToCloud,
                    onResetDefaults = viewModel::resetPreferencesToDefaults
                )
            }
        }

        viewerMessage?.let { msg ->
            DirectMediaViewerDialog(
                message = msg,
                onDismiss = { viewerMessage = null }
            )
        }
    }
}
