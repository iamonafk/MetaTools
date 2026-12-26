package com.example.ui.screens.direct

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.MarkChatRead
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
import com.example.model.DirectBlockEntry
import com.example.model.DirectConnectionEntry
import com.example.model.DirectConversation
import com.example.model.DirectInboxFilter
import com.example.model.DirectMessage
import com.example.model.DirectPrivacyEvaluator
import com.example.model.DirectUserProfile
import com.example.model.MessageStatus
import com.example.model.ProfileVisibility
import com.example.model.RequestState
import com.example.ui.components.preset.PresetSurfaceCard
import com.example.ui.theme.LocalMetaTheme

@Composable
fun DirectInboxScreen(
    myUid: String,
    myProfile: DirectUserProfile?,
    allProfiles: List<DirectUserProfile>,
    blocks: List<DirectBlockEntry>,
    connections: List<DirectConnectionEntry>,
    conversations: List<DirectConversation>,
    globalSearchMessages: List<DirectMessage>,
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
    onStartChatWithProfile: (DirectUserProfile) -> Unit,
    onConversationClick: (DirectConversation) -> Unit,
    onTogglePin: (DirectConversation) -> Unit,
    onToggleMute: (DirectConversation) -> Unit,
    onToggleArchive: (DirectConversation) -> Unit,
    onMarkRead: (DirectConversation) -> Unit,
    onMarkUnread: (DirectConversation) -> Unit,
    onClearConversation: (DirectConversation) -> Unit,
    onDeleteConversation: (DirectConversation) -> Unit,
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
    val blockedIds = remember(blocks) { blocks.map { it.blockedUid }.toSet() }

    val filteredConversations = remember(conversations, selectedFilter, searchQuery, myUid) {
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
                .thenByDescending { if (it.lastMessageAtMs > 0L) it.lastMessageAtMs else it.updatedAtMs }
        )
    }

    // Direct inline profile search inside the inbox when user types a query
    val matchingProfiles = remember(allProfiles, searchQuery, myUid, blockedIds) {
        val q = searchQuery.trim().lowercase().removePrefix("@")
        if (q.isEmpty()) emptyList()
        else allProfiles.filter { p ->
            p.id != myUid && p.id !in blockedIds && !p.deactivated &&
                (p.displayName.lowercase().contains(q) || p.username.lowercase().contains(q))
        }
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
                    text = if (myProfile != null) "@${myProfile.username} · Local profile" else "Local Direct",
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
                Icon(Icons.Default.Edit, contentDescription = "Browse local profiles", tint = theme.accent)
            }
        }

        DirectBannerBar(statusBanner, errorMessage, onDismissBanner)

        LocalOnlyModePill(
            text = "Local-only messaging on this installation · Profiles & messages never leave this device",
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)
        )

        // Rounded Search Bar (searches conversations, local MetaTools Users, and messages)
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
                        Text("Search chats, local profiles, messages…", color = theme.textSecondary, fontSize = 14.sp)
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

        val hasAnyResults = filteredConversations.isNotEmpty() || matchingProfiles.isNotEmpty() ||
            (searchQuery.isNotBlank() && globalSearchMessages.isNotEmpty())

        if (!hasAnyResults) {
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
                            text = when {
                                searchQuery.isNotBlank() -> "No matches for \"$searchQuery\""
                                selectedFilter == DirectInboxFilter.REQUESTS -> "No pending local requests"
                                selectedFilter == DirectInboxFilter.UNREAD -> "All caught up!"
                                selectedFilter == DirectInboxFilter.ARCHIVED -> "No archived conversations"
                                selectedFilter == DirectInboxFilter.PINNED -> "No pinned conversations yet"
                                else -> "Start a local Direct chat"
                            },
                            color = theme.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Search existing local MetaTools Users profiles or open MetaTools Users to add/switch local profiles on this device.",
                            color = theme.textSecondary,
                            fontSize = 12.sp
                        )
                        if (selectedFilter == DirectInboxFilter.PRIMARY && searchQuery.isBlank()) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = onNewMessageClick,
                                colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                                modifier = Modifier.testTag("direct_empty_discover_button")
                            ) {
                                Text("Browse Local Profiles", color = Color.White)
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
                // Inline MetaTools Users Profile matches when searching
                if (matchingProfiles.isNotEmpty()) {
                    item(key = "header_profiles") {
                        Text(
                            "LOCAL METATOOLS PROFILES",
                            color = theme.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                        )
                    }
                    items(matchingProfiles, key = { "prof_${it.id}" }) { profile ->
                        val connected = connections.any { it.targetUid == profile.id && it.status == "CONNECTED" }
                        val (canMsg, _) = DirectPrivacyEvaluator.canStartConversation(profile, isBlocked = false, isConnected = connected)
                        PresetSurfaceCard(
                            padding = 12.dp,
                            onClick = { if (canMsg) onStartChatWithProfile(profile) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                DirectAvatar(profile.displayName, profile.avatarFilePath, size = 42.dp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(profile.displayName, color = theme.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                        if (profile.visibility == ProfileVisibility.PRIVATE.name) {
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Icon(Icons.Default.Lock, "Private", tint = theme.textSecondary, modifier = Modifier.size(13.dp))
                                        }
                                    }
                                    Text("@${profile.username} · Local profile", color = theme.textSecondary, fontSize = 11.sp)
                                }
                                OutlinedButton(
                                    enabled = canMsg,
                                    onClick = { onStartChatWithProfile(profile) }
                                ) {
                                    Text(if (canMsg) "Chat" else "Restricted", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }

                // Conversations
                if (filteredConversations.isNotEmpty()) {
                    if (searchQuery.isNotBlank()) {
                        item(key = "header_convs") {
                            Text(
                                "CONVERSATIONS",
                                color = theme.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(start = 4.dp, top = 6.dp)
                            )
                        }
                    }
                    items(filteredConversations, key = { it.id }) { conv ->
                        val peerUid = conv.peerUid(myUid)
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
                                    avatarFilePath = conv.peerAvatarPath(myUid),
                                    size = 48.dp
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
                                            text = formatDirectTimestamp(if (conv.lastMessageAtMs > 0L) conv.lastMessageAtMs else conv.updatedAtMs),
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
                                        if (conv.draftText.isNotBlank()) {
                                            DirectStatusTick(MessageStatus.DRAFT)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Draft: ${conv.draftText}",
                                                color = theme.accent,
                                                fontSize = 13.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                        } else {
                                            if (conv.lastMessageSenderUid == myUid && conv.lastMessagePreview.isNotBlank()) {
                                                DirectStatusTick(
                                                    status = if ((conv.unreadCounts[peerUid] ?: 0L) == 0L) MessageStatus.READ else MessageStatus.SAVED
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                            }
                                            Text(
                                                text = conv.lastMessagePreview.ifBlank { "Tap to start writing locally" },
                                                color = if (unread > 0) theme.textPrimary else theme.textSecondary,
                                                fontWeight = if (unread > 0) FontWeight.Medium else FontWeight.Normal,
                                                fontSize = 13.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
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
                                    IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(48.dp)) {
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
                                        if (unread > 0) {
                                            DropdownMenuItem(
                                                text = { Text("Mark as read") },
                                                leadingIcon = { Icon(Icons.Default.MarkChatRead, null) },
                                                onClick = { menuOpen = false; onMarkRead(conv) }
                                            )
                                        } else {
                                            DropdownMenuItem(
                                                text = { Text("Mark as unread") },
                                                leadingIcon = { Icon(Icons.Default.MarkChatUnread, null) },
                                                onClick = { menuOpen = false; onMarkUnread(conv) }
                                            )
                                        }
                                        DropdownMenuItem(
                                            text = { Text("Clear history") },
                                            leadingIcon = { Icon(Icons.Default.Clear, null) },
                                            onClick = { menuOpen = false; onClearConversation(conv) }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Delete conversation", color = Color(0xFFFCA5A5)) },
                                            leadingIcon = { Icon(Icons.Default.Delete, null, tint = Color(0xFFFCA5A5)) },
                                            onClick = { menuOpen = false; onDeleteConversation(conv) }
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

                // Matching message snippets across local chats
                if (searchQuery.isNotBlank() && globalSearchMessages.isNotEmpty()) {
                    item(key = "header_msgs") {
                        Text(
                            "MESSAGES",
                            color = theme.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 4.dp, top = 6.dp)
                        )
                    }
                    items(globalSearchMessages.take(15), key = { "gmsg_${it.id}" }) { msg ->
                        val parent = conversations.firstOrNull { it.id == msg.conversationId }
                        PresetSurfaceCard(
                            padding = 10.dp,
                            onClick = { parent?.let(onConversationClick) }
                        ) {
                            Text(
                                text = parent?.peerDisplayName(myUid) ?: "Local chat",
                                color = theme.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = msg.text.ifBlank { msg.mediaFileName.ifBlank { msg.type } },
                                color = theme.textPrimary,
                                fontSize = 13.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
