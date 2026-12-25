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
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.model.DirectConnectionEntry
import com.example.model.DirectGlobalPresence
import com.example.model.DirectReportReason
import com.example.model.DirectUserProfile
import com.example.ui.components.preset.PresetSurfaceCard
import com.example.ui.theme.LocalMetaTheme

@Composable
fun DirectDiscoveryScreen(
    results: List<DirectUserProfile>,
    connections: List<DirectConnectionEntry>,
    globalPresence: Map<String, DirectGlobalPresence>,
    busy: Boolean,
    statusBanner: String?,
    errorMessage: String?,
    onDismissBanner: () -> Unit,
    onBackClick: () -> Unit,
    onSearch: (String) -> Unit,
    onStartChat: (DirectUserProfile) -> Unit,
    onConnect: (DirectUserProfile) -> Unit,
    onBlock: (DirectUserProfile) -> Unit,
    onReport: (DirectUserProfile, DirectReportReason, String) -> Unit
) {
    val theme = LocalMetaTheme.current
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var query by remember { mutableStateOf("") }
    var reportTarget by remember { mutableStateOf<DirectUserProfile?>(null) }

    LaunchedEffect(Unit) { onSearch("") }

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
                Text("Find People", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("Only opted-in public profiles appear here", color = theme.textSecondary, fontSize = 11.sp)
            }
        }

        DirectBannerBar(statusBanner, errorMessage, onDismissBanner)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = {
                    query = it
                    onSearch(it)
                },
                placeholder = { Text("Search by @username or name…") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("direct_discovery_search_input")
            )
        }

        if (busy) {
            Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = theme.accent)
            }
        }

        if (!busy && results.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                PresetSurfaceCard(padding = 20.dp) {
                    Text(
                        text = "No discoverable profiles matched.",
                        color = theme.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Enable discovery under Settings → MetaTools Users to let other users find you without exposing your email or phone.",
                        color = theme.textSecondary,
                        fontSize = 12.sp
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(results, key = { it.id }) { profile ->
                    val connected = connections.any { it.targetUid == profile.id && it.status == "CONNECTED" }
                    val online = globalPresence[profile.id]?.recentlyOnline() == true
                    PresetSurfaceCard(padding = 12.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DirectAvatar(
                                displayName = profile.displayName,
                                avatarBase64 = profile.avatarBase64,
                                size = 48.dp,
                                online = online
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(profile.displayName, color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("@${profile.username}", color = theme.accent, fontSize = 12.sp)
                                if (profile.bio.isNotBlank()) {
                                    Text(profile.bio, color = theme.textSecondary, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onStartChat(profile) },
                                colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Chat, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Message", color = Color.White)
                            }
                            if (!connected) {
                                OutlinedButton(
                                    onClick = { onConnect(profile) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.PersonAdd, null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Connect")
                                }
                            }
                            IconButton(onClick = { onBlock(profile) }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Default.Block, "Block user", tint = theme.textSecondary)
                            }
                            IconButton(onClick = { reportTarget = profile }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Default.Flag, "Report user", tint = theme.textSecondary)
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
