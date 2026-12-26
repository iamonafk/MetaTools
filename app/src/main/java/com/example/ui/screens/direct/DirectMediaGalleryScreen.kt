package com.example.ui.screens.direct

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.direct.DirectMediaManager
import com.example.model.DirectMessage
import com.example.model.MessageType
import com.example.ui.components.preset.PresetSurfaceCard
import com.example.ui.theme.LocalMetaTheme
import java.io.File

@Composable
fun DirectMediaGalleryScreen(
    peerName: String,
    messages: List<DirectMessage>,
    cacheSizeBytes: Long,
    onBackClick: () -> Unit,
    onClearCache: () -> Unit,
    onPlayVoice: (DirectMessage) -> Unit,
    onOpenMedia: (DirectMessage) -> Unit
) {
    val theme = LocalMetaTheme.current
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val tabTypes = listOf(MessageType.PHOTO, MessageType.VIDEO, MessageType.VOICE)
    val tabLabels = listOf("Photos", "Videos", "Voice")

    val itemsForTab = remember(messages, selectedTab, search) {
        val targetType = tabTypes[selectedTab]
        val q = search.trim().lowercase()
        messages.filter {
            !it.deletedForMe &&
                MessageType.fromRaw(it.type) == targetType &&
                (q.isEmpty() || it.mediaFileName.lowercase().contains(q) || it.text.lowercase().contains(q))
        }.reversed()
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
                    .testTag("direct_gallery_back_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = theme.textPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Local Media Gallery", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("$peerName · Cache ${DirectMediaManager.formatBytes(cacheSizeBytes)}", color = theme.textSecondary, fontSize = 12.sp)
            }
            IconButton(
                onClick = onClearCache,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("direct_gallery_clear_cache")
            ) {
                Icon(Icons.Default.CleaningServices, "Clear thumbnail cache", tint = theme.accent)
            }
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Filter by filename or caption…") },
            leadingIcon = { Icon(Icons.Default.Search, null) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp)
        )

        TabRow(selectedTabIndex = selectedTab, containerColor = theme.background) {
            tabLabels.forEachIndexed { index, label ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(label) }
                )
            }
        }

        if (itemsForTab.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text("No local ${tabLabels[selectedTab].lowercase()} saved in this chat yet.", color = theme.textSecondary, fontSize = 13.sp)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(itemsForTab, key = { it.id }) { msg ->
                    val exists = remember(msg.mediaLocalPath) {
                        msg.mediaLocalPath.isNotBlank() && File(msg.mediaLocalPath).exists()
                    }
                    val thumb = remember(msg.mediaThumbLocalPath, msg.mediaLocalPath) {
                        val path = msg.mediaThumbLocalPath.ifBlank { msg.mediaLocalPath }
                        if (msg.type != MessageType.VOICE.name && path.isNotBlank()) {
                            DirectMediaManager.decodeFileBitmap(path, maxDim = 256)
                        } else null
                    }

                    PresetSurfaceCard(
                        padding = 12.dp,
                        onClick = {
                            if (msg.type == MessageType.VOICE.name) onPlayVoice(msg)
                            else onOpenMedia(msg)
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(theme.cardHover),
                                contentAlignment = Alignment.Center
                            ) {
                                when {
                                    thumb != null -> Image(
                                        bitmap = thumb.asImageBitmap(),
                                        contentDescription = msg.mediaFileName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    msg.type == MessageType.VIDEO.name -> Icon(Icons.Default.Videocam, null, tint = theme.accent)
                                    else -> Icon(Icons.Default.GraphicEq, null, tint = theme.accent)
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = msg.mediaFileName.ifBlank { msg.type },
                                    color = theme.textPrimary,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${msg.mediaQuality} · ${DirectMediaManager.formatBytes(msg.mediaSizeBytes)}" +
                                        (if (msg.mediaDurationMs > 0L) " · ${formatDirectDuration(msg.mediaDurationMs)}" else "") +
                                        if (!exists) " · Missing file" else "",
                                    color = theme.textSecondary,
                                    fontSize = 11.sp
                                )
                                if (msg.text.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(msg.text, color = theme.textSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            if (msg.type == MessageType.VOICE.name && exists) {
                                IconButton(onClick = { onPlayVoice(msg) }, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Default.PlayArrow, "Play voice", tint = theme.accent)
                                }
                            }
                            if (exists) {
                                IconButton(
                                    onClick = {
                                        DirectMediaManager.shareLocalFile(context, msg.mediaLocalPath, msg.mediaMimeType)
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.Share, "Share local file", tint = theme.textSecondary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
