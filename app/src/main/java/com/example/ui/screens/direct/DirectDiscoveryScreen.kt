package com.example.ui.screens.direct

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DirectBlockEntry
import com.example.model.DirectConnectionEntry
import com.example.model.DirectFavoriteProfileEntry
import com.example.model.DirectPrivacyEvaluator
import com.example.model.DirectReportReason
import com.example.model.DirectUserProfile
import com.example.model.MessagePermission
import com.example.model.ProfileVisibility
import com.example.ui.components.preset.PresetSurfaceCard
import com.example.ui.theme.LocalMetaTheme

@Composable
fun DirectDiscoveryScreen(
    myUid: String,
    allProfiles: List<DirectUserProfile>,
    blocks: List<DirectBlockEntry>,
    connections: List<DirectConnectionEntry>,
    favorites: List<DirectFavoriteProfileEntry>,
    statusBanner: String?,
    errorMessage: String?,
    onDismissBanner: () -> Unit,
    onBackClick: () -> Unit,
    onOpenUsersHub: () -> Unit,
    onStartChat: (DirectUserProfile) -> Unit,
    onConnect: (DirectUserProfile) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onBlock: (DirectUserProfile) -> Unit,
    onReport: (DirectUserProfile, DirectReportReason, String) -> Unit
) {
    val theme = LocalMetaTheme.current
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var query by remember { mutableStateOf("") }
    var reportTarget by remember { mutableStateOf<DirectUserProfile?>(null) }

    val blockedIds = remember(blocks) { blocks.map { it.blockedUid }.toSet() }
    val favIds = remember(favorites) { favorites.map { it.profileId }.toSet() }

    val filtered = remember(allProfiles, query, myUid, blockedIds) {
        val q = query.trim().lowercase().removePrefix("@")
        allProfiles
            .filter { it.id != myUid && it.id !in blockedIds && !it.deactivated }
            .filter { p ->
                q.isEmpty() ||
                    p.displayName.lowercase().contains(q) ||
                    p.username.lowercase().contains(q)
            }
            .sortedByDescending { it.id in favIds }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(theme.background)
            .padding(top = statusTop, bottom = navBottom)
    ) {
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
                    .testTag("direct_discovery_back_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = theme.textPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Local MetaTools Users", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("Profiles stored on this installation only", color = theme.textSecondary, fontSize = 11.sp)
            }
            IconButton(onClick = onOpenUsersHub, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.ManageAccounts, "Manage Local Profiles", tint = theme.accent)
            }
        }

        DirectBannerBar(statusBanner, errorMessage, onDismissBanner)

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search local profiles by @username or name…") },
            leadingIcon = { Icon(Icons.Default.Search, null) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp)
                .testTag("direct_discovery_search_input")
        )

        LocalOnlyModePill(
            text = "Only local MetaTools Users on this device are listed. Remote online accounts are not available.",
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
        )

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                PresetSurfaceCard(padding = 20.dp) {
                    Text(
                        text = if (allProfiles.size <= 1) "Only your primary profile exists yet." else "No local profiles matched \"$query\".",
                        color = theme.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Add another local MetaTools profile in Settings → MetaTools Users to message and test privacy controls on this device.",
                        color = theme.textSecondary,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = onOpenUsersHub,
                        colors = ButtonDefaults.buttonColors(containerColor = theme.accent)
                    ) {
                        Text("Open MetaTools Users", color = Color.White)
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered, key = { it.id }) { profile ->
                    val connected = connections.any { it.targetUid == profile.id && it.status == "CONNECTED" }
                    val isFav = profile.id in favIds
                    val isPrivate = profile.visibility == ProfileVisibility.PRIVATE.name
                    val (canMsg, _) = DirectPrivacyEvaluator.canStartConversation(profile, isBlocked = false, isConnected = connected)
                    val visibleBio = DirectPrivacyEvaluator.visibleBioForViewer(profile, isSelf = false, isConnected = connected)

                    PresetSurfaceCard(padding = 12.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DirectAvatar(
                                displayName = profile.displayName,
                                avatarFilePath = profile.avatarFilePath,
                                size = 48.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        profile.displayName,
                                        color = theme.textPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (isPrivate) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Icon(Icons.Default.Lock, "Private profile", tint = theme.textSecondary, modifier = Modifier.size(14.dp))
                                    }
                                }
                                Text("@${profile.username} · Local profile", color = theme.accent, fontSize = 11.sp)
                                if (visibleBio.isNotBlank()) {
                                    Text(visibleBio, color = theme.textSecondary, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            IconButton(onClick = { onToggleFavorite(profile.id) }, modifier = Modifier.size(48.dp)) {
                                Icon(
                                    if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = if (isFav) "Unfavorite" else "Favorite",
                                    tint = if (isFav) theme.accent else theme.textSecondary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                enabled = canMsg,
                                onClick = { onStartChat(profile) },
                                colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Chat, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    when {
                                        !canMsg -> "Messaging Off"
                                        profile.allowMessageRequests == MessagePermission.CONNECTIONS_ONLY.name && !connected -> "Send Request"
                                        else -> "Message"
                                    },
                                    color = Color.White,
                                    fontSize = 12.sp
                                )
                            }
                            if (!connected) {
                                OutlinedButton(
                                    onClick = { onConnect(profile) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.PersonAdd, null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Connect", fontSize = 12.sp)
                                }
                            }
                            IconButton(onClick = { onBlock(profile) }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Default.Block, "Block locally", tint = theme.textSecondary)
                            }
                            IconButton(onClick = { reportTarget = profile }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Default.Flag, "Record local report", tint = theme.textSecondary)
                            }
                        }
                    }
                }
            }
        }
    }

    reportTarget?.let { target ->
        DirectReportDialog(
            targetName = target.displayName,
            onDismiss = { reportTarget = null },
            onSubmit = { reason, details ->
                reportTarget = null
                onReport(target, reason, details)
            }
        )
    }
}
