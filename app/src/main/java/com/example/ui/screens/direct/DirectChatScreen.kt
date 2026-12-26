package com.example.ui.screens.direct

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.direct.DirectMediaManager
import com.example.data.direct.VoicePlaybackState
import com.example.data.direct.VoiceRecordingState
import com.example.model.DirectConversation
import com.example.model.DirectMessage
import com.example.model.DirectPendingAttachment
import com.example.model.DirectReportReason
import com.example.model.MediaQuality
import com.example.model.MessageStatus
import com.example.model.MessageType
import com.example.ui.theme.LocalMetaTheme
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DirectChatScreen(
    myUid: String,
    conversation: DirectConversation,
    allConversations: List<DirectConversation>,
    messages: List<DirectMessage>,
    pendingAttachment: DirectPendingAttachment?,
    voiceRecordingState: VoiceRecordingState,
    voicePlaybackState: VoicePlaybackState,
    busy: Boolean,
    statusBanner: String?,
    errorMessage: String?,
    onDismissBanner: () -> Unit,
    onBackClick: () -> Unit,
    onOpenGallery: () -> Unit,
    onLoadOlder: () -> Unit,
    onDraftChange: (String) -> Unit,
    onSendText: (String, DirectMessage?) -> Unit,
    onStageMediaUri: (android.net.Uri) -> Unit,
    onQualityChange: (MediaQuality) -> Unit,
    onClearAttachment: () -> Unit,
    onSendAttachment: (String, DirectMessage?) -> Unit,
    onStartVoice: () -> Unit,
    onToggleVoicePause: () -> Unit,
    onCancelVoice: () -> Unit,
    onFinishVoicePreview: () -> Unit,
    onSendVoice: (DirectMessage?) -> Unit,
    onPlayVoice: (DirectMessage) -> Unit,
    onSeekVoice: (Int) -> Unit,
    onCycleVoiceSpeed: () -> Unit,
    onEditMessage: (String, String) -> Unit,
    onDeleteForMe: (DirectMessage) -> Unit,
    onDeleteContentLocally: (String) -> Unit,
    onReact: (DirectMessage, String) -> Unit,
    onPinMessage: (DirectMessage) -> Unit,
    onBookmark: (DirectMessage, String) -> Unit,
    onForward: (DirectConversation, DirectMessage, String) -> Unit,
    onToggleMute: () -> Unit,
    onTogglePinChat: () -> Unit,
    onToggleArchive: () -> Unit,
    onExportConversation: () -> Unit,
    onClearChat: () -> Unit,
    onDeleteChat: () -> Unit,
    onBlockPeer: () -> Unit,
    onReportPeer: (DirectReportReason, String) -> Unit,
    onOpenMediaViewer: (DirectMessage) -> Unit
) {
    val theme = LocalMetaTheme.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val peerUid = conversation.peerUid(myUid)
    val peerName = conversation.peerDisplayName(myUid)
    val peerUsername = conversation.peerUsername(myUid)
    val peerAvatar = conversation.peerAvatarPath(myUid)

    var draft by remember(conversation.id) { mutableStateOf(conversation.draftText) }
    var replyTarget by remember { mutableStateOf<DirectMessage?>(null) }
    var editingMessage by remember { mutableStateOf<DirectMessage?>(null) }
    var editBuffer by remember { mutableStateOf("") }
    var actionTarget by remember { mutableStateOf<DirectMessage?>(null) }
    var forwardTarget by remember { mutableStateOf<DirectMessage?>(null) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var menuOpen by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var showMicRationale by remember { mutableStateOf(false) }
    var confirmDeleteChat by remember { mutableStateOf(false) }

    val clearedAfter = conversation.clearedAtByUid[myUid] ?: 0L
    val filteredMessages = remember(messages, myUid, searchQuery, clearedAfter) {
        val visible = messages
            .filter { myUid !in it.deletedForUids }
            .filter { it.createdAtMs >= clearedAfter }
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) visible
        else visible.filter { it.text.lowercase().contains(q) || it.mediaFileName.lowercase().contains(q) }
    }

    val pinnedMsg = remember(messages) { messages.lastOrNull { it.pinned && !it.deletedForMe } }
    val showJumpButton by remember {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 4 && last < total - 2
        }
    }

    LaunchedEffect(filteredMessages.size) {
        if (filteredMessages.isNotEmpty() && !showJumpButton) {
            listState.animateScrollToItem(filteredMessages.size - 1)
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onStageMediaUri(uri)
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onStartVoice()
    }

    val dayKeyFmt = remember { SimpleDateFormat("yyyyMMdd", Locale.US) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(theme.background)
            .padding(top = statusTop, bottom = navBottom)
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Surface(color = theme.toolbarBg, shadowElevation = 0.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            if (selectedIds.isNotEmpty()) selectedIds = emptySet()
                            else onBackClick()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("direct_chat_back_button")
                    ) {
                        Icon(
                            if (selectedIds.isNotEmpty()) Icons.Default.Close else Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = theme.textPrimary
                        )
                    }
                    if (selectedIds.isNotEmpty()) {
                        Text(
                            text = "${selectedIds.size} selected",
                            color = theme.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                filteredMessages.filter { it.id in selectedIds }.forEach { onDeleteForMe(it) }
                                selectedIds = emptySet()
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete selected for me", tint = theme.accent)
                        }
                    } else {
                        DirectAvatar(
                            displayName = peerName,
                            avatarFilePath = peerAvatar,
                            size = 40.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable(onClick = onOpenGallery)
                        ) {
                            Text(
                                text = peerName,
                                color = theme.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (peerUsername.isNotBlank()) "@$peerUsername · Local profile" else "Local profile · Saved on device",
                                color = theme.textSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { searchOpen = !searchOpen; if (!searchOpen) searchQuery = "" },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.Search, contentDescription = "Search in chat", tint = theme.textPrimary)
                        }
                        IconButton(
                            onClick = onOpenGallery,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("direct_chat_gallery_button")
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = "Local media gallery", tint = theme.textPrimary)
                        }
                        Box {
                            IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Default.MoreVert, contentDescription = "More options", tint = theme.textPrimary)
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(text = { Text("Pin / Unpin chat") }, onClick = { menuOpen = false; onTogglePinChat() })
                                DropdownMenuItem(text = { Text("Mute / Unmute alerts") }, onClick = { menuOpen = false; onToggleMute() })
                                DropdownMenuItem(text = { Text("Archive / Unarchive") }, onClick = { menuOpen = false; onToggleArchive() })
                                DropdownMenuItem(text = { Text("Export transcript (.txt)") }, onClick = { menuOpen = false; onExportConversation() })
                                DropdownMenuItem(text = { Text("Clear history for me") }, onClick = { menuOpen = false; onClearChat() })
                                DropdownMenuItem(
                                    text = { Text("Delete conversation", color = Color(0xFFFCA5A5)) },
                                    leadingIcon = { Icon(Icons.Default.DeleteForever, null, tint = Color(0xFFFCA5A5)) },
                                    onClick = { menuOpen = false; confirmDeleteChat = true }
                                )
                                DropdownMenuItem(
                                    text = { Text("Block locally") },
                                    leadingIcon = { Icon(Icons.Default.Block, null) },
                                    onClick = { menuOpen = false; onBlockPeer() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Record local report") },
                                    leadingIcon = { Icon(Icons.Default.Flag, null) },
                                    onClick = { menuOpen = false; showReportDialog = true }
                                )
                            }
                        }
                    }
                }
            }

            DirectBannerBar(statusBanner, errorMessage, onDismissBanner)

            if (searchOpen) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search messages in this chat…") },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(onClick = { searchQuery = ""; searchOpen = false }) {
                            Icon(Icons.Default.Close, "Close search")
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }

            if (pinnedMsg != null) {
                Surface(
                    color = theme.surface,
                    border = BorderStroke(1.dp, theme.accent.copy(alpha = 0.3f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.PushPin, null, tint = theme.accent, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = pinnedMsg.text.ifBlank { pinnedMsg.mediaFileName.ifBlank { pinnedMsg.type } },
                            color = theme.textPrimary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Messages List with Date Separators
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "local_chat_hint") {
                    Text(
                        text = "Messages are saved locally in Room on this device. No remote delivery.",
                        color = theme.textSecondary,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }

                if (messages.size >= 80) {
                    item(key = "load_older") {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            TextButton(onClick = onLoadOlder) {
                                Text("Load earlier messages", color = theme.accent, fontSize = 12.sp)
                            }
                        }
                    }
                }

                itemsIndexed(filteredMessages, key = { _, m -> m.clientTempId.ifBlank { m.id } }) { idx, msg ->
                    val showDateHeader = idx == 0 ||
                        dayKeyFmt.format(Date(filteredMessages[idx - 1].createdAtMs)) != dayKeyFmt.format(Date(msg.createdAtMs))

                    if (showDateHeader) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                color = theme.surface,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = formatDirectDateHeader(msg.createdAtMs),
                                    color = theme.textSecondary,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    val isMine = msg.senderUid == myUid
                    val isSelected = msg.id in selectedIds
                    val msgStatus = when {
                        msg.status == MessageStatus.FAILED.name -> MessageStatus.FAILED
                        msg.status == MessageStatus.DELETED.name || msg.deletedForMe -> MessageStatus.DELETED
                        peerUid in msg.readByUids || msg.status == MessageStatus.READ.name -> MessageStatus.READ
                        else -> MessageStatus.SAVED
                    }

                    MessageBubbleRow(
                        msg = msg,
                        isMine = isMine,
                        status = msgStatus,
                        selected = isSelected,
                        voicePlaybackState = voicePlaybackState,
                        onTap = {
                            if (selectedIds.isNotEmpty()) {
                                selectedIds = if (isSelected) selectedIds - msg.id else selectedIds + msg.id
                            } else if (msg.type == MessageType.PHOTO.name || msg.type == MessageType.VIDEO.name) {
                                onOpenMediaViewer(msg)
                            }
                        },
                        onLongPress = { actionTarget = msg },
                        onPlayVoice = { onPlayVoice(msg) },
                        onSeekVoice = onSeekVoice,
                        onCycleSpeed = onCycleVoiceSpeed,
                        onQuickReact = { emoji -> onReact(msg, emoji) }
                    )
                }
            }

            // Reply Banner
            if (replyTarget != null) {
                Surface(
                    color = theme.surface,
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, theme.border)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Reply, null, tint = theme.accent, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = replyTarget?.text?.ifBlank { replyTarget?.type.orEmpty() }.orEmpty(),
                            color = theme.textPrimary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { replyTarget = null }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Default.Close, "Cancel reply", tint = theme.textSecondary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // Pending Media Attachment + Quality Selector
            if (pendingAttachment != null) {
                val estBytes = DirectMediaManager.estimateCompressedSizeBytes(
                    pendingAttachment.originalSizeBytes,
                    pendingAttachment.quality,
                    pendingAttachment.type
                )
                Surface(
                    color = theme.surface,
                    border = BorderStroke(1.dp, theme.accent.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (pendingAttachment.type == MessageType.VIDEO) Icons.Default.Videocam else Icons.Default.PhotoLibrary,
                                null, tint = theme.accent, modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pendingAttachment.fileName, color = theme.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "Orig ${DirectMediaManager.formatBytes(pendingAttachment.originalSizeBytes)} → Est. ${DirectMediaManager.formatBytes(estBytes)}",
                                    color = theme.textSecondary, fontSize = 11.sp
                                )
                            }
                            IconButton(onClick = onClearAttachment, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Default.Close, "Remove attachment", tint = theme.textSecondary)
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MediaQuality.entries.forEach { q ->
                                FilterChip(
                                    selected = pendingAttachment.quality == q,
                                    onClick = { onQualityChange(q) },
                                    label = { Text(q.label, fontSize = 11.sp) }
                                )
                            }
                        }
                    }
                }
            }

            // Voice Recorder Bar
            if (voiceRecordingState.recording || voiceRecordingState.outputFilePath != null) {
                Surface(
                    color = theme.surface,
                    border = BorderStroke(1.dp, theme.accent.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onCancelVoice, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Default.Delete, "Cancel voice note", tint = Color(0xFFEF4444))
                            }
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(28.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                val bars = voiceRecordingState.amplitudes.ifEmpty { List(16) { 0.2f } }
                                bars.takeLast(28).forEach { amp ->
                                    Box(
                                        modifier = Modifier
                                            .width(3.dp)
                                            .height((4 + (amp * 22)).dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(theme.accent)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = formatDirectDuration(voiceRecordingState.durationMs),
                                color = theme.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (voiceRecordingState.recording) {
                                IconButton(onClick = onToggleVoicePause, modifier = Modifier.size(48.dp)) {
                                    Icon(
                                        if (voiceRecordingState.paused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                        contentDescription = "Pause/Resume",
                                        tint = theme.textPrimary
                                    )
                                }
                                IconButton(onClick = onFinishVoicePreview, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Default.Stop, "Stop & preview", tint = theme.accent)
                                }
                            } else {
                                Button(
                                    onClick = {
                                        onSendVoice(replyTarget)
                                        replyTarget = null
                                    },
                                    enabled = !busy,
                                    colors = ButtonDefaults.buttonColors(containerColor = theme.accent)
                                ) {
                                    Text("Save", color = Color.White)
                                }
                            }
                        }
                    }
                }
            }

            // Composer Bar
            Surface(color = theme.toolbarBg, border = BorderStroke(1.dp, theme.border)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("direct_attach_media_button")
                    ) {
                        Icon(Icons.Default.AttachFile, contentDescription = "Attach photo or video", tint = theme.textPrimary)
                    }

                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = theme.surface,
                        border = BorderStroke(1.dp, theme.border),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                            if (draft.isEmpty()) {
                                Text(
                                    text = if (pendingAttachment != null) "Add caption (optional)…" else "Write a local message…",
                                    color = theme.textSecondary,
                                    fontSize = 14.sp
                                )
                            }
                            BasicTextField(
                                value = draft,
                                onValueChange = {
                                    draft = it
                                    onDraftChange(it)
                                },
                                maxLines = 4,
                                textStyle = TextStyle(color = theme.textPrimary, fontSize = 14.sp),
                                cursorBrush = SolidColor(theme.accent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("direct_composer_input")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(4.dp))
                    if (draft.isNotBlank() || pendingAttachment != null) {
                        IconButton(
                            enabled = !busy,
                            onClick = {
                                if (pendingAttachment != null) {
                                    onSendAttachment(draft, replyTarget)
                                } else {
                                    onSendText(draft, replyTarget)
                                }
                                draft = ""
                                onDraftChange("")
                                replyTarget = null
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("direct_send_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(theme.accent),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Save message locally", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    } else {
                        IconButton(
                            onClick = {
                                val granted = ContextCompat.checkSelfPermission(
                                    context, Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) onStartVoice()
                                else showMicRationale = true
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("direct_voice_record_button")
                        ) {
                            Icon(Icons.Default.Mic, contentDescription = "Record voice message", tint = theme.accent)
                        }
                    }
                }
            }
        }

        if (showJumpButton) {
            SmallFloatingActionButton(
                onClick = {
                    scope.launch {
                        if (filteredMessages.isNotEmpty()) listState.animateScrollToItem(filteredMessages.size - 1)
                    }
                },
                containerColor = theme.surface,
                contentColor = theme.accent,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 78.dp)
            ) {
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Jump to latest")
            }
        }
    }

    actionTarget?.let { msg ->
        AlertDialog(
            onDismissRequest = { actionTarget = null },
            containerColor = theme.surface,
            title = { Text("Message Options", color = theme.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        listOf("👍", "❤️", "😂", "🔥", "🎉").forEach { emoji ->
                            Text(
                                text = emoji,
                                fontSize = 22.sp,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { onReact(msg, emoji); actionTarget = null }
                                    .padding(6.dp)
                            )
                        }
                    }
                    ActionMenuRow(Icons.AutoMirrored.Filled.Reply, "Reply") { replyTarget = msg; actionTarget = null }
                    ActionMenuRow(Icons.AutoMirrored.Filled.Forward, "Forward locally") { forwardTarget = msg; actionTarget = null }
                    if (msg.text.isNotBlank()) {
                        ActionMenuRow(Icons.Default.ContentCopy, "Copy text") {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Direct message", msg.text))
                            actionTarget = null
                        }
                    }
                    ActionMenuRow(Icons.Default.PushPin, if (msg.pinned) "Unpin" else "Pin message") {
                        onPinMessage(msg); actionTarget = null
                    }
                    ActionMenuRow(Icons.Default.Bookmark, "Bookmark") {
                        onBookmark(msg, if (msg.senderUid == myUid) "You" else peerName); actionTarget = null
                    }
                    if (msg.senderUid == myUid && msg.type == MessageType.TEXT.name && !msg.deletedForMe) {
                        ActionMenuRow(Icons.Default.Edit, "Edit message") {
                            editingMessage = msg; editBuffer = msg.text; actionTarget = null
                        }
                    }
                    ActionMenuRow(Icons.Default.Delete, "Delete for me") {
                        onDeleteForMe(msg); actionTarget = null
                    }
                    if (msg.senderUid == myUid && !msg.deletedForMe) {
                        ActionMenuRow(Icons.Default.DeleteForever, "Remove local content & file") {
                            onDeleteContentLocally(msg.id); actionTarget = null
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { actionTarget = null }) { Text("Close") } }
        )
    }

    editingMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { editingMessage = null },
            containerColor = theme.surface,
            title = { Text("Edit Message", color = theme.textPrimary) },
            text = {
                OutlinedTextField(
                    value = editBuffer,
                    onValueChange = { editBuffer = it.take(4000) },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 4
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (editBuffer.isNotBlank()) onEditMessage(msg.id, editBuffer)
                    editingMessage = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingMessage = null }) { Text("Cancel") } }
        )
    }

    forwardTarget?.let { msg ->
        AlertDialog(
            onDismissRequest = { forwardTarget = null },
            containerColor = theme.surface,
            title = { Text("Forward locally to…", color = theme.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    allConversations.filter { it.id != conversation.id }.take(10).forEach { target ->
                        Surface(
                            color = theme.cardHover,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onForward(target, msg, if (msg.senderUid == myUid) "You" else peerName)
                                    forwardTarget = null
                                }
                        ) {
                            Text(
                                text = target.peerDisplayName(myUid),
                                color = theme.textPrimary,
                                modifier = Modifier.padding(12.dp),
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    if (allConversations.size <= 1) {
                        Text("Start another local conversation first to forward messages.", color = theme.textSecondary, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { forwardTarget = null }) { Text("Close") } }
        )
    }

    if (showMicRationale) {
        AlertDialog(
            onDismissRequest = { showMicRationale = false },
            containerColor = theme.surface,
            title = { Text("Microphone Permission", color = theme.textPrimary) },
            text = {
                Text(
                    "MetaTools Direct needs microphone access only while you record a voice note. Recordings are saved strictly in app-private storage on this device.",
                    color = theme.textSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(onClick = {
                    showMicRationale = false
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }) { Text("Allow Microphone") }
            },
            dismissButton = { TextButton(onClick = { showMicRationale = false }) { Text("Not now") } }
        )
    }

    if (confirmDeleteChat) {
        AlertDialog(
            onDismissRequest = { confirmDeleteChat = false },
            containerColor = theme.surface,
            title = { Text("Delete Conversation?", color = theme.textPrimary) },
            text = { Text("Permanently remove this conversation and its local media files from this device.", color = theme.textSecondary) },
            confirmButton = {
                Button(
                    onClick = { confirmDeleteChat = false; onDeleteChat() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB91C1C))
                ) { Text("Delete", color = Color.White) }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteChat = false }) { Text("Cancel") } }
        )
    }

    if (showReportDialog) {
        DirectReportDialog(
            targetName = peerName,
            onDismiss = { showReportDialog = false },
            onSubmit = { reason, details ->
                showReportDialog = false
                onReportPeer(reason, details)
            }
        )
    }
}

@Composable
private fun ActionMenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val theme = LocalMetaTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = theme.accent, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Text(label, color = theme.textPrimary, fontSize = 14.sp)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubbleRow(
    msg: DirectMessage,
    isMine: Boolean,
    status: MessageStatus,
    selected: Boolean,
    voicePlaybackState: VoicePlaybackState,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onPlayVoice: () -> Unit,
    onSeekVoice: (Int) -> Unit,
    onCycleSpeed: () -> Unit,
    onQuickReact: (String) -> Unit
) {
    val theme = LocalMetaTheme.current
    val bubbleColor = when {
        selected -> theme.accent.copy(alpha = 0.45f)
        isMine -> theme.accent.copy(alpha = 0.22f)
        else -> theme.surface
    }
    val borderColor = if (isMine) theme.accent.copy(alpha = 0.45f) else theme.border

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
    ) {
        Surface(
            color = bubbleColor,
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isMine) 18.dp else 4.dp,
                bottomEnd = if (isMine) 4.dp else 18.dp
            ),
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
                .widthIn(max = 290.dp)
                .combinedClickable(onClick = onTap, onLongClick = onLongPress)
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                if (msg.forwardedFrom.isNotBlank()) {
                    Text(
                        text = "Forwarded from ${msg.forwardedFrom}",
                        color = theme.textSecondary,
                        fontSize = 10.sp,
                        fontStyle = FontStyle.Italic
                    )
                }
                if (msg.replyToPreview.isNotBlank()) {
                    Surface(
                        color = theme.background.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.padding(bottom = 4.dp)
                    ) {
                        Text(
                            text = msg.replyToPreview,
                            color = theme.textSecondary,
                            fontSize = 11.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                if (msg.deletedForMe) {
                    Text(
                        text = "Deleted locally",
                        color = theme.textSecondary,
                        fontStyle = FontStyle.Italic,
                        fontSize = 13.sp
                    )
                } else {
                    when (MessageType.fromRaw(msg.type)) {
                        MessageType.PHOTO -> {
                            val bmp = remember(msg.mediaThumbLocalPath, msg.mediaLocalPath) {
                                val p = msg.mediaThumbLocalPath.ifBlank { msg.mediaLocalPath }
                                if (p.isNotBlank()) DirectMediaManager.decodeFileBitmap(p, maxDim = 640) else null
                            }
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = msg.mediaFileName.ifBlank { "Local photo" },
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(170.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                            Text(
                                text = "${msg.mediaQuality} · ${DirectMediaManager.formatBytes(msg.mediaSizeBytes)}",
                                color = theme.textSecondary,
                                fontSize = 10.sp
                            )
                        }
                        MessageType.VIDEO -> {
                            val thumb = remember(msg.mediaThumbLocalPath) {
                                if (msg.mediaThumbLocalPath.isNotBlank()) DirectMediaManager.decodeFileBitmap(msg.mediaThumbLocalPath, maxDim = 480) else null
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(theme.background.copy(alpha = 0.5f))
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (thumb != null) {
                                    Image(
                                        bitmap = thumb.asImageBitmap(),
                                        contentDescription = "Video thumbnail",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp))
                                    )
                                } else {
                                    Icon(Icons.Default.Videocam, null, tint = theme.accent, modifier = Modifier.size(28.dp))
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(msg.mediaFileName.ifBlank { "Video" }, color = theme.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                    Text(
                                        "${msg.mediaQuality} · ${DirectMediaManager.formatBytes(msg.mediaSizeBytes)}",
                                        color = theme.textSecondary, fontSize = 10.sp
                                    )
                                }
                            }
                        }
                        MessageType.VOICE -> {
                            val isPlayingThis = voicePlaybackState.playingMessageId == msg.id && voicePlaybackState.playing
                            val isLoadedThis = voicePlaybackState.playingMessageId == msg.id
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = onPlayVoice, modifier = Modifier.size(48.dp)) {
                                    Icon(
                                        if (isPlayingThis) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = "Play voice note",
                                        tint = theme.accent
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Slider(
                                        value = if (isLoadedThis) voicePlaybackState.positionMs.toFloat() else 0f,
                                        onValueChange = { if (isLoadedThis) onSeekVoice(it.toInt()) },
                                        valueRange = 0f..(if (isLoadedThis) voicePlaybackState.durationMs else msg.mediaDurationMs.toInt().coerceAtLeast(1)).toFloat()
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            formatDirectDuration(if (isLoadedThis) voicePlaybackState.positionMs.toLong() else msg.mediaDurationMs),
                                            color = theme.textSecondary, fontSize = 10.sp
                                        )
                                        Text(
                                            "${voicePlaybackState.speed}x",
                                            color = theme.accent,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.clickable(onClick = onCycleSpeed)
                                        )
                                    }
                                }
                            }
                        }
                        else -> Unit
                    }

                    if (msg.text.isNotBlank()) {
                        Text(
                            text = msg.text,
                            color = theme.textPrimary,
                            fontSize = 14.sp,
                            lineHeight = 19.sp
                        )
                    }
                    if (msg.mediaStorageNote.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(msg.mediaStorageNote, color = Color(0xFFFCD34D), fontSize = 10.sp)
                    }
                }

                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (msg.pinned) {
                        Icon(Icons.Default.PushPin, null, tint = theme.accent, modifier = Modifier.size(11.dp))
                    }
                    if (msg.edited) {
                        Text("edited", color = theme.textSecondary, fontSize = 9.sp, fontStyle = FontStyle.Italic)
                    }
                    Text(
                        text = formatDirectTimestamp(msg.createdAtMs),
                        color = theme.textSecondary,
                        fontSize = 10.sp
                    )
                    if (isMine) DirectStatusTick(status)
                }
            }
        }

        if (msg.reactions.isNotEmpty()) {
            Row(
                modifier = Modifier.padding(top = 2.dp, start = 6.dp, end = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                msg.reactions.values.groupingBy { it }.eachCount().forEach { (emoji, count) ->
                    Surface(
                        color = theme.surface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, theme.border),
                        modifier = Modifier.clickable { onQuickReact(emoji) }
                    ) {
                        Text(
                            text = if (count > 1) "$emoji $count" else emoji,
                            fontSize = 11.sp,
                            color = theme.textPrimary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}
