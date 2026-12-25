package com.example.ui.screens.direct

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.MarkChatUnread
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DirectConversation
import com.example.model.DirectGlobalPresence
import com.example.model.DirectInboxFilter
import com.example.model.DirectUserProfile
import com.example.model.MessageStatus
import com.example.model.RequestState
import com.example.ui.components.preset.PresetSurfaceCard
import com.example.ui.theme.LocalMetaTheme

@Composable
fun DirectInboxScreen(
    myUid: String,
    myProfile: DirectUserProfile?,
    conversations: List<DirectConversation>,
    globalPresence: Map<String, DirectGlobalPresence>,
    selectedFilter: DirectInboxFilter,
    searchQuery: String,
    statusBanner: String?,
    errorMessage: String?,
    onDismissBanner: () -> Unit,
    onFilterChange: (DirectInboxFilter) -> Unit,
    onSearchChange: (String) -> Unit,
    onBackClick: () -> Unit,
    onProfileClick: () -> Unit,
    onNewMessageClick: () -> Unit,
    onConversationClick: (DirectConversation) -> Unit,
    onTogglePin: (DirectConversation) -> Unit,
    onToggleMute: (DirectConversation) -> Unit,
    onToggleArchive: (DirectConversation) -> Unit,
    onMarkUnread: (DirectConversation) -> Unit,
    onAcceptRequest: (String) -> Unit,
    onDeclineRequest: (String) -> Unit
) {
    val theme = LocalMetaTheme.current
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val requestCount = remember(conversations, myUid) {
        conversations.count { it.requestState == RequestState.PENDING.name && it.initiatorUid != myUid }
    }
    val unreadTotal = remember(conversations, myUid) {
        conversations.count { myUid !in it.archivedByUids && it.unreadFor(myUid) > 0 }
    }

    val filtered = remember(conversations, selectedFilter, searchQuery, myUid) {
        val q = searchQuery.trim().lowercase()
        conversations.filter { conv ->
            val archived = myUid in conv.archivedByUids
            val pinned = myUid in conv.pinnedByUids
            val isPendingIncoming = conv.requestState == RequestState.PENDING.name && conv.initiatorUid != myUid
            val matchesFilter = when (selectedFilter) {
                DirectInboxFilter.PRIMARY -> !archived && !isPendingIncoming && conv.requestState != RequestState.DECLINED.name
                DirectInboxFilter.UNREAD -> !archived && conv.unreadFor(myUid) > 0
                DirectInboxFilter.REQUESTS -> isPendingIncoming
                DirectInboxFilter.PINNED -> !archived && pinned
                DirectInboxFilter.ARCHIVED -> archived
            }
            val matchesQuery = q.isEmpty() ||
                conv.peerDisplayName(myUid).lowercase().contains(q) ||
                conv.peerUsername(myUid).lowercase().contains(q) ||
                conv.lastMessagePreview.lowercase().contains(q)
            matchesFilter && matchesQuery
        }.sortedWith(
            compareByDescending<DirectConversation> { myUid in it.pinnedByUids }
                .thenByDescending { (it.lastMessageAt ?: it.updatedAt ?: it.createdAt)?.toDate()?.time ?: 0L }
        )
    }

    val onlinePeers = remember(conversations, globalPresence, myUid) {
        conversations.mapNotNull { conv ->
            val peer = conv.peerUid(myUid)
            val pres = globalPresence[peer]
            if (pres != null && pres.recentlyOnline()) conv else null
        }.distinctBy { it.peerUid(myUid) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(theme.background)
            .padding(top = statusTop, bottom = navBottom)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("direct_inbox_back_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to MetaTools", tint = theme.textPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Direct",
                    color = theme.textPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (myProfile != null) "@${myProfile.username}" else "Set up your profile",
                    color = theme.textSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onProfileClick,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("direct_profile_shortcut")
            ) {
                Icon(Icons.Default.ManageAccounts, contentDescription = "MetaTools Users & Settings", tint = theme.textPrimary)
            }
            IconButton(
                onClick = onNewMessageClick,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("direct_new_message_button")
            ) {
                Icon(Icons.Default.Edit, contentDescription = "New message", tint = theme.accent)
            }
        }

        DirectBannerBar(statusBanner, errorMessage, onDismissBanner)

        // Rounded Search Bar
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            shape = RoundedCornerShape(24.dp),
            color = theme.surface,
            border = BorderStroke(1.dp, theme.border)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Search, contentDescription = null, tint = theme.textSecondary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text("Search chats, people, messages…", color = theme.textSecondary, fontSize = 14.sp)
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        singleLine = true,
                        textStyle = TextStyle(color = theme.textPrimary, fontSize = 14.sp),
                        cursorBrush = SolidColor(theme.accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("direct_inbox_search_input")
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onSearchChange("") },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear search", tint = theme.textSecondary, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DirectInboxFilter.entries.forEach { filter ->
                val badge = when (filter) {
                    DirectInboxFilter.UNREAD -> if (unreadTotal > 0) " ($unreadTotal)" else ""
                    DirectInboxFilter.REQUESTS -> if (requestCount > 0) " ($requestCount)" else ""
                    else -> ""
                }
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { onFilterChange(filter) },
                    label = { Text("${filter.label}$badge", fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = theme.accent.copy(alpha = 0.2f),
                        selectedLabelColor = theme.accent
                    ),
                    modifier = Modifier.testTag("direct_filter_${filter.name.lowercase()}")
                )
            }
        }

        // Online Users Strip
        if (onlinePeers.isNotEmpty() && selectedFilter == DirectInboxFilter.PRIMARY) {
            Text(
                text = "ACTIVE NOW",
                color = theme.textSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 4.dp)
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(onlinePeers, key = { it.peerUid(myUid) }) { conv ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(64.dp)
                            .clickable { onConversationClick(conv) }
                    ) {
                        DirectAvatar(
                            displayName = conv.peerDisplayName(myUid),
                            avatarBase64 = conv.peerAvatarBase64(myUid),
                            size = 50.dp,
                            online = true
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = conv.peerDisplayName(myUid).substringBefore(" "),
                            color = theme.textPrimary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Conversation List
        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                PresetSurfaceCard(padding = 24.dp) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.PersonSearch,
                            contentDescription = null,
                            tint = theme.accent,
                            modifier = Modifier.size(38.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = when (selectedFilter) {
                                DirectInboxFilter.REQUESTS -> "No pending message requests"
                                DirectInboxFilter.UNREAD -> "All caught up!"
                                DirectInboxFilter.ARCHIVED -> "No archived conversations"
                                DirectInboxFilter.PINNED -> "No pinned conversations yet"
                                else -> "Start your first Direct chat"
                            },
                            color = theme.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Discover opted-in MetaTools users to connect and message in real time.",
                            color = theme.textSecondary,
                            fontSize = 12.sp
                        )
                        if (selectedFilter == DirectInboxFilter.PRIMARY) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = onNewMessageClick,
                                colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                                modifier = Modifier.testTag("direct_empty_discover_button")
                            ) {
                                Text("Find Users", color = Color.White)
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered, key = { it.id }) { conv ->
                    val peerUid = conv.peerUid(myUid)
                    val online = globalPresence[peerUid]?.recentlyOnline() == true
                    val unread = conv.unreadFor(myUid)
                    val isPinned = myUid in conv.pinnedByUids
                    val isMuted = myUid in conv.mutedByUids
                    val isArchived = myUid in conv.archivedByUids
                    val isIncomingRequest = conv.requestState == RequestState.PENDING.name && conv.initiatorUid != myUid
                    var menuOpen by remember { mutableStateOf(false) }

                    PresetSurfaceCard(
                        padding = 12.dp,
                        onClick = { onConversationClick(conv) },
                        accentBorder = unread > 0,
                        modifier = Modifier.testTag("direct_conv_row_${conv.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DirectAvatar(
                                displayName = conv.peerDisplayName(myUid),
                                avatarBase64 = conv.peerAvatarBase64(myUid),
                                size = 48.dp,
                                online = online
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = conv.peerDisplayName(myUid),
                                        color = theme.textPrimary,
                                        fontWeight = if (unread > 0) FontWeight.Bold else FontWeight.SemiBold,
                                        fontSize = 15.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (isPinned) {
                                        Icon(Icons.Default.PushPin, "Pinned", tint = theme.accent, modifier = Modifier.size(13.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                    }
                                    if (isMuted) {
                                        Icon(Icons.Default.VolumeOff, "Muted", tint = theme.textSecondary, modifier = Modifier.size(13.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                    }
                                    Text(
                                        text = formatDirectTimestamp((conv.lastMessageAt ?: conv.updatedAt)?.toDate()?.time),
                                        color = if (unread > 0) theme.accent else theme.textSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                                if (conv.peerUsername(myUid).isNotBlank()) {
                                    Text(
                                        text = "@${conv.peerUsername(myUid)}",
                                        color = theme.textSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (conv.lastMessageSenderUid == myUid && conv.lastMessagePreview.isNotBlank()) {
                                        DirectStatusTick(
                                            status = if ((conv.unreadCounts[peerUid] ?: 0L) == 0L) MessageStatus.READ else MessageStatus.SENT
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                    }
                                    Text(
                                        text = conv.lastMessagePreview.ifBlank { "Tap to start chatting" },
                                        color = if (unread > 0) theme.textPrimary else theme.textSecondary,
                                        fontWeight = if (unread > 0) FontWeight.Medium else FontWeight.Normal,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (unread > 0) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(theme.accent)
                                                .padding(horizontal = 7.dp, vertical = 2.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = if (unread > 99) "99+" else unread.toString(),
                                                color = Color.White,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }

                            Box {
                                IconButton(
                                    onClick = { menuOpen = true },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "Conversation actions", tint = theme.textSecondary)
                                }
                                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                    DropdownMenuItem(
                                        text = { Text(if (isPinned) "Unpin" else "Pin chat") },
                                        leadingIcon = { Icon(Icons.Default.PushPin, null) },
                                        onClick = { menuOpen = false; onTogglePin(conv) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (isMuted) "Unmute" else "Mute notifications") },
                                        leadingIcon = { Icon(Icons.Default.NotificationsOff, null) },
                                        onClick = { menuOpen = false; onToggleMute(conv) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (isArchived) "Unarchive" else "Archive") },
                                        leadingIcon = { Icon(if (isArchived) Icons.Default.Unarchive else Icons.Default.Archive, null) },
                                        onClick = { menuOpen = false; onToggleArchive(conv) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Mark as unread") },
                                        leadingIcon = { Icon(Icons.Default.MarkChatUnread, null) },
                                        onClick = { menuOpen = false; onMarkUnread(conv) }
                                    )
                                }
                            }
                        }

                        if (isIncomingRequest) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onAcceptRequest(conv.id) },
                                    colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Accept", color = Color.White)
                                }
                                OutlinedButton(
                                    onClick = { onDeclineRequest(conv.id) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Close, null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Decline")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
