package com.example.ui.screens.direct

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.direct.DirectMediaManager
import com.example.model.DirectDiagnosticsSnapshot
import com.example.ui.components.preset.PresetSurfaceCard
import com.example.ui.theme.LocalMetaTheme

@Composable
fun DirectDiagnosticsScreen(
    snapshot: DirectDiagnosticsSnapshot,
    statusBanner: String?,
    errorMessage: String?,
    onDismissBanner: () -> Unit,
    onBackClick: () -> Unit,
    onRefresh: () -> Unit,
    onValidatePrefsJson: () -> Unit,
    onCleanOrphans: () -> Unit,
    onClearCache: () -> Unit,
    onClearErrors: () -> Unit,
    onExportRedactedReport: () -> Unit
) {
    val theme = LocalMetaTheme.current
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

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
                modifier = Modifier.size(48.dp).testTag("direct_diag_back_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = theme.textPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Local Diagnostics Center", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("Room DB, local storage & integrity checks", color = theme.textSecondary, fontSize = 11.sp)
            }
            IconButton(onClick = onRefresh, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.Refresh, "Refresh diagnostics", tint = theme.accent)
            }
        }

        DirectBannerBar(statusBanner, errorMessage, onDismissBanner)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PresetSurfaceCard(padding = 16.dp, accentBorder = snapshot.dbIntegrityOk) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (snapshot.dbIntegrityOk) Icons.Default.CheckCircle else Icons.Default.Error,
                            null,
                            tint = if (snapshot.dbIntegrityOk) Color(0xFF4ADE80) else Color(0xFFEF4444),
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Database Integrity: ${snapshot.dbIntegrityMessage}", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Database size: ${DirectMediaManager.formatBytes(snapshot.databaseSizeBytes)}", color = theme.textSecondary, fontSize = 12.sp)
                }
            }

            item {
                PresetSurfaceCard(padding = 16.dp) {
                    Text("Local Counts", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    StatRow("Local Profiles", snapshot.profileCount.toString())
                    StatRow("Conversations", snapshot.conversationCount.toString())
                    StatRow("Unread Conversations", snapshot.unreadConversationCount.toString())
                    StatRow("Total Messages", snapshot.messageCount.toString())
                    StatRow("Photos", snapshot.photoCount.toString())
                    StatRow("Videos", snapshot.videoCount.toString())
                    StatRow("Voice Recordings", snapshot.voiceCount.toString())
                    StatRow("Bookmarks / Blocks / Reports", "${snapshot.bookmarkCount} / ${snapshot.blockCount} / ${snapshot.reportCount}")
                }
            }

            item {
                PresetSurfaceCard(padding = 16.dp) {
                    Text("Storage Usage", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    StatRow("Room Database", DirectMediaManager.formatBytes(snapshot.databaseSizeBytes))
                    StatRow("Media Files (Photos & Videos)", DirectMediaManager.formatBytes(snapshot.mediaStorageBytes))
                    StatRow("Voice Recordings", DirectMediaManager.formatBytes(snapshot.voiceStorageBytes))
                    StatRow("Thumbnail & Temp Cache", DirectMediaManager.formatBytes(snapshot.cacheSizeBytes))
                    StatRow("Orphaned Files (Cleanup Preview)", "${snapshot.orphanMediaCount} file(s) · ${DirectMediaManager.formatBytes(snapshot.orphanMediaBytes)}")
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onClearCache, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.CleaningServices, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Clear Cache", fontSize = 12.sp)
                        }
                        OutlinedButton(
                            enabled = snapshot.orphanMediaCount > 0,
                            onClick = onCleanOrphans,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.DeleteSweep, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Clean Orphans", fontSize = 12.sp)
                        }
                    }
                }
            }

            item {
                PresetSurfaceCard(padding = 16.dp) {
                    Text("Validation & Privacy-Safe Export", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onValidatePrefsJson, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Verified, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Validate JSON", fontSize = 12.sp)
                        }
                        Button(
                            onClick = onExportRedactedReport,
                            colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Share, null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export Report", color = Color.White, fontSize = 12.sp)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Exported diagnostic reports redact local paths, usernames, and IDs by default.", color = theme.textSecondary, fontSize = 11.sp)
                }
            }

            item {
                PresetSurfaceCard(padding = 16.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Recent Local Errors (${snapshot.recentErrors.size})", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                        if (snapshot.recentErrors.isNotEmpty()) {
                            TextButton(onClick = onClearErrors) { Text("Clear") }
                        }
                    }
                    if (snapshot.recentErrors.isEmpty()) {
                        Text("No local errors recorded.", color = theme.textSecondary, fontSize = 12.sp)
                    } else {
                        snapshot.recentErrors.take(10).forEach { err ->
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "[${err.operation}] ${err.target}: ${err.message}",
                                color = Color(0xFFFCA5A5),
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    val theme = LocalMetaTheme.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = theme.textSecondary, fontSize = 12.sp)
        Text(value, color = theme.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}
