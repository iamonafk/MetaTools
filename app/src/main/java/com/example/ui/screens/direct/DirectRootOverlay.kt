package com.example.ui.screens.direct

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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

    val route by viewModel.currentRoute.collectAsStateWithLifecycle()
    val myUid by viewModel.activeProfileId.collectAsStateWithLifecycle()
    val myProfile by viewModel.myProfile.collectAsStateWithLifecycle()
    val allProfiles by viewModel.allProfiles.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val inboxFilter by viewModel.inboxFilter.collectAsStateWithLifecycle()
    val inboxSearch by viewModel.inboxSearchQuery.collectAsStateWithLifecycle()
    val globalSearchMessages by viewModel.globalSearchMessages.collectAsStateWithLifecycle()
    val activeMessages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val blocks by viewModel.blocks.collectAsStateWithLifecycle()
    val restricted by viewModel.restricted.collectAsStateWithLifecycle()
    val connections by viewModel.connections.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val recents by viewModel.recents.collectAsStateWithLifecycle()
    val reports by viewModel.reports.collectAsStateWithLifecycle()
    val securityEvents by viewModel.securityEvents.collectAsStateWithLifecycle()
    val pendingAttachment by viewModel.pendingAttachment.collectAsStateWithLifecycle()
    val voiceRecording by viewModel.voiceRecordingState.collectAsStateWithLifecycle()
    val voicePlayback by viewModel.voicePlaybackState.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val diagnosticsSnapshot by viewModel.diagnostics.collectAsStateWithLifecycle()
    val localBackups by viewModel.localBackups.collectAsStateWithLifecycle()
    val backupPreview by viewModel.backupPreview.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()

    var viewerMessage by remember { mutableStateOf<DirectMessage?>(null) }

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
        when (val r = route) {
            DirectRoute.Inbox -> {
                DirectInboxScreen(
                    myUid = myUid,
                    myProfile = myProfile,
                    allProfiles = allProfiles,
                    blocks = blocks,
                    connections = connections,
                    conversations = conversations,
                    globalSearchMessages = globalSearchMessages,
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
                    onStartChatWithProfile = viewModel::startChatWithProfile,
                    onConversationClick = { viewModel.openConversation(it.id) },
                    onTogglePin = { viewModel.toggleConversationFlag(it, "pinnedByUids") },
                    onToggleMute = { viewModel.toggleConversationFlag(it, "mutedByUids") },
                    onToggleArchive = { viewModel.toggleConversationFlag(it, "archivedByUids") },
                    onMarkRead = viewModel::markConversationRead,
                    onMarkUnread = viewModel::markConversationUnread,
                    onClearConversation = viewModel::clearConversation,
                    onDeleteConversation = viewModel::deleteConversation,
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
                        allProfiles = allProfiles,
                        blocks = blocks,
                        connections = connections,
                        conversations = conversations,
                        globalSearchMessages = globalSearchMessages,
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
                        onStartChatWithProfile = viewModel::startChatWithProfile,
                        onConversationClick = { viewModel.openConversation(it.id) },
                        onTogglePin = { viewModel.toggleConversationFlag(it, "pinnedByUids") },
                        onToggleMute = { viewModel.toggleConversationFlag(it, "mutedByUids") },
                        onToggleArchive = { viewModel.toggleConversationFlag(it, "archivedByUids") },
                        onMarkRead = viewModel::markConversationRead,
                        onMarkUnread = viewModel::markConversationUnread,
                        onClearConversation = viewModel::clearConversation,
                        onDeleteConversation = viewModel::deleteConversation,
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
                        onDraftChange = { viewModel.saveDraft(conv.id, it) },
                        onSendText = { text, reply -> viewModel.sendTextMessage(conv, text, reply) },
                        onStageMediaUri = viewModel::stageAttachmentFromUri,
                        onQualityChange = viewModel::setQualityPreset,
                        onClearAttachment = viewModel::clearPendingAttachment,
                        onSendAttachment = { caption, reply -> viewModel.sendPendingAttachment(conv, caption, reply) },
                        onStartVoice = viewModel::startVoiceRecording,
                        onToggleVoicePause = viewModel::toggleVoicePause,
                        onCancelVoice = viewModel::cancelVoiceRecording,
                        onFinishVoicePreview = viewModel::finishVoiceForPreview,
                        onSendVoice = { reply -> viewModel.sendVoiceNote(conv, reply) },
                        onPlayVoice = viewModel::playVoiceMessage,
                        onSeekVoice = viewModel::seekVoice,
                        onCycleVoiceSpeed = { viewModel.cycleVoiceSpeed() },
                        onEditMessage = viewModel::editMessage,
                        onDeleteForMe = viewModel::deleteForMe,
                        onDeleteContentLocally = viewModel::deleteMessageContentLocally,
                        onReact = viewModel::reactToMessage,
                        onPinMessage = viewModel::togglePinMessage,
                        onBookmark = { msg, name -> viewModel.bookmarkMessage(conv.id, msg, name) },
                        onForward = { target, msg, from -> viewModel.forwardMessage(target, msg, from) },
                        onToggleMute = { viewModel.toggleConversationFlag(conv, "mutedByUids") },
                        onTogglePinChat = { viewModel.toggleConversationFlag(conv, "pinnedByUids") },
                        onToggleArchive = { viewModel.toggleConversationFlag(conv, "archivedByUids") },
                        onExportConversation = { viewModel.exportConversation(conv) },
                        onClearChat = { viewModel.clearConversation(conv) },
                        onDeleteChat = { viewModel.deleteConversation(conv) },
                        onBlockPeer = { viewModel.blockUser(peerUid, conv.peerUsername(myUid), conv.peerDisplayName(myUid)) },
                        onReportPeer = { reason, details ->
                            viewModel.submitLocalReport(peerUid, conv.peerDisplayName(myUid), reason, details, conv.id)
                        },
                        onOpenMediaViewer = { viewerMessage = it }
                    )
                }
            }

            DirectRoute.Discovery -> {
                DirectDiscoveryScreen(
                    myUid = myUid,
                    allProfiles = allProfiles,
                    blocks = blocks,
                    connections = connections,
                    favorites = favorites,
                    statusBanner = statusBanner,
                    errorMessage = errorMessage,
                    onDismissBanner = viewModel::clearBanners,
                    onBackClick = { viewModel.navigateBack() },
                    onOpenUsersHub = { viewModel.navigateTo(DirectRoute.UsersHub) },
                    onStartChat = viewModel::startChatWithProfile,
                    onConnect = viewModel::connectWithUser,
                    onToggleFavorite = viewModel::toggleFavoriteProfile,
                    onBlock = { viewModel.blockUser(it.id, it.username, it.displayName) },
                    onReport = { peer, reason, details ->
                        viewModel.submitLocalReport(peer.id, peer.displayName, reason, details)
                    }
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
                val notifDiag = remember(preferences) { viewModel.getNotificationDiagnostics() }
                MetaToolsUsersScreen(
                    activeProfile = myProfile,
                    allProfiles = allProfiles,
                    blocks = blocks,
                    restricted = restricted,
                    favorites = favorites,
                    recents = recents,
                    reports = reports,
                    securityEvents = securityEvents,
                    diagnostics = notifDiag,
                    busy = busy,
                    statusBanner = statusBanner,
                    errorMessage = errorMessage,
                    onDismissBanner = viewModel::clearBanners,
                    onBackClick = { viewModel.navigateBack() },
                    onOpenSettingsBrowser = { viewModel.navigateTo(DirectRoute.SettingsBrowser) },
                    onOpenDiagnostics = { viewModel.navigateTo(DirectRoute.Diagnostics) },
                    onOpenBackupRestore = { viewModel.navigateTo(DirectRoute.BackupRestore) },
                    onSwitchProfile = viewModel::switchActiveProfile,
                    onCreateProfile = viewModel::createLocalProfile,
                    onDeleteProfile = viewModel::deleteSecondaryProfile,
                    onPickAvatarUri = viewModel::saveAvatarFromUri,
                    onCheckUsername = { viewModel.checkUsernameAvailability(it) },
                    onSaveProfile = viewModel::saveActiveProfile,
                    onUnblock = viewModel::unblockUser,
                    onUnrestrict = viewModel::unrestrictUser,
                    onOpenSystemNotifications = viewModel::openSystemNotificationSettings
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
                    onResetDefaults = viewModel::resetPreferencesToDefaults
                )
            }

            DirectRoute.Diagnostics -> {
                DirectDiagnosticsScreen(
                    snapshot = diagnosticsSnapshot,
                    statusBanner = statusBanner,
                    errorMessage = errorMessage,
                    onDismissBanner = viewModel::clearBanners,
                    onBackClick = { viewModel.navigateBack() },
                    onRefresh = viewModel::refreshDiagnostics,
                    onValidatePrefsJson = viewModel::validatePreferencesJsonNow,
                    onCleanOrphans = viewModel::cleanOrphanMediaFiles,
                    onClearCache = viewModel::clearLocalMediaCache,
                    onClearErrors = viewModel::clearRecentErrors,
                    onExportRedactedReport = { viewModel.exportDiagnosticsReport(redacted = true) }
                )
            }

            DirectRoute.BackupRestore -> {
                DirectBackupRestoreScreen(
                    localBackups = localBackups,
                    preview = backupPreview,
                    busy = busy,
                    statusBanner = statusBanner,
                    errorMessage = errorMessage,
                    onDismissBanner = viewModel::clearBanners,
                    onBackClick = { viewModel.navigateBack() },
                    onCreateBackup = viewModel::createDirectBackup,
                    onPickImportUri = viewModel::stageAndInspectBackupUri,
                    onInspectLocalBackup = viewModel::inspectBackupFile,
                    onShareBackup = viewModel::shareBackup,
                    onClearPreview = viewModel::clearBackupPreview,
                    onConfirmRestore = viewModel::confirmRestoreBackup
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
