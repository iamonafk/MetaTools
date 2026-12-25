package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.RecentFileEntry
import com.example.data.RecentOperationEntry
import com.example.model.AppScreenTarget
import com.example.ui.theme.LocalMetaTheme
import com.example.ui.theme.ResolvedMetaTheme
import com.example.ui.theme.ScreenThemeScope
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ToolSubTabItem<T>(
    val key: T,
    val label: String,
    val badge: String? = null,
    val accent: Color? = null,
    val testTag: String
)

@Composable
fun <T> ToolSubTabStrip(
    tabs: List<ToolSubTabItem<T>>,
    selectedTab: T,
    onSelectTab: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        tabs.forEach { tab ->
            val selected = tab.key == selectedTab
            val tabAccent = tab.accent ?: theme.accent
            Row(
                modifier = Modifier
                    .heightIn(min = 40.dp)
                    .clip(RoundedCornerShape(theme.buttonRadius))
                    .background(if (selected) tabAccent.copy(alpha = 0.14f) else theme.cardContainerColor())
                    .border(
                        width = 1.dp,
                        color = if (selected) tabAccent else theme.border,
                        shape = RoundedCornerShape(theme.buttonRadius)
                    )
                    .clickable { onSelectTab(tab.key) }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag(tab.testTag),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = tab.label,
                    color = if (selected) tabAccent else theme.textSecondary,
                    fontFamily = theme.fontButton,
                    fontSize = theme.scaledSp(12f),
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false
                )
                if (!tab.badge.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (selected) tabAccent.copy(alpha = 0.22f) else theme.cardHover)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = tab.badge,
                            color = if (selected) tabAccent else theme.textTertiary,
                            fontSize = theme.scaledSp(10f),
                            fontFamily = theme.fontFlagCode,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

enum class BannerTone(val icon: ImageVector) {
    SUCCESS(Icons.Default.CheckCircle),
    WARNING(Icons.Default.Warning),
    ERROR(Icons.Default.ErrorOutline),
    INFO(Icons.Default.Info);

    fun color(theme: ResolvedMetaTheme): Color = when (this) {
        SUCCESS -> theme.successColor
        WARNING -> theme.warningColor
        ERROR -> theme.errorColor
        INFO -> theme.infoColor
    }
}

@Composable
fun ValidationNoticeBanner(
    title: String,
    message: String,
    tone: BannerTone = BannerTone.INFO,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null,
    testTag: String = "validation_notice_banner"
) {
    val theme = LocalMetaTheme.current
    val accent = tone.color(theme)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(theme.cardRadius))
            .background(accent.copy(alpha = 0.12f))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(theme.cardRadius))
            .padding(12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = tone.icon,
            contentDescription = title,
            tint = accent,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                color = accent,
                fontFamily = theme.fontHeading,
                fontSize = theme.scaledSp(12.5f),
                fontWeight = FontWeight.Bold
            )
            Text(
                text = message,
                color = theme.textSecondary,
                fontFamily = theme.fontBody,
                fontSize = theme.scaledSp(11.5f),
                lineHeight = 15.sp
            )
            if (actionLabel != null && onAction != null) {
                Text(
                    text = actionLabel,
                    color = accent,
                    fontFamily = theme.fontButton,
                    fontSize = theme.scaledSp(12f),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .clickable(onClick = onAction)
                        .testTag("${testTag}_action")
                )
            }
        }
        if (onDismiss != null) {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("${testTag}_dismiss")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Dismiss notice",
                    tint = theme.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun BatchProgressBanner(
    title: String,
    processedCount: Int,
    totalCount: Int,
    currentLabel: String,
    isPaused: Boolean,
    onPauseResume: () -> Unit,
    onCancel: () -> Unit,
    testTag: String = "batch_progress_banner"
) {
    val theme = LocalMetaTheme.current
    val spec = com.example.data.theme.LocalAppUiPresetSpec.current
    val progress = if (totalCount <= 0) 0f else (processedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, theme.accentBorder, RoundedCornerShape(theme.cardRadius))
            .testTag(testTag),
        colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
        shape = RoundedCornerShape(theme.cardRadius),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (spec.isFloating && !theme.config.accessibility.disableDecorativeShadows) spec.cardElevation else 0.dp
        )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isPaused) "$title (Paused)" else title,
                        color = theme.textPrimary,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(13f),
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "$processedCount / $totalCount • $currentLabel",
                        color = theme.textSecondary,
                        fontFamily = theme.fontBody,
                        fontSize = theme.scaledSp(11f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = onPauseResume,
                        modifier = Modifier.testTag("${testTag}_pause_resume")
                    ) {
                        Icon(
                            imageVector = if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                            contentDescription = if (isPaused) "Resume batch" else "Pause batch",
                            tint = theme.accent
                        )
                    }
                    IconButton(
                        onClick = onCancel,
                        modifier = Modifier.testTag("${testTag}_cancel")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Cancel,
                            contentDescription = "Cancel batch",
                            tint = theme.errorColor
                        )
                    }
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                color = theme.progressActive,
                trackColor = theme.progressTrack,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
            )
        }
    }
}

@Composable
fun RecentActivityDrawerCard(
    recentFiles: List<RecentFileEntry>,
    recentOps: List<RecentOperationEntry>,
    onPickRecentFile: ((RecentFileEntry) -> Unit)? = null,
    testTag: String = "recent_activity_card"
) {
    if (recentFiles.isEmpty() && recentOps.isEmpty()) return
    val theme = LocalMetaTheme.current
    val fmt = SimpleDateFormat("MM-dd HH:mm", Locale.US)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
            .testTag(testTag),
        colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
        shape = RoundedCornerShape(theme.cardRadius)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.History, contentDescription = null, tint = theme.accent, modifier = Modifier.size(16.dp))
                Text(
                    text = "RECENT FILES & OPERATIONS",
                    color = theme.textTertiary,
                    fontFamily = theme.fontCategoryHeader,
                    fontSize = theme.scaledSp(11f),
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                )
            }

            if (recentFiles.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    recentFiles.take(8).forEach { file ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(theme.cardHover)
                                .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                                .clickable(enabled = onPickRecentFile != null) {
                                    onPickRecentFile?.invoke(file)
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Column {
                                Text(
                                    text = file.fileName,
                                    color = theme.textPrimary,
                                    fontFamily = theme.fontBody,
                                    fontSize = theme.scaledSp(11f),
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                if (file.summary.isNotBlank()) {
                                    Text(
                                        text = file.summary,
                                        color = theme.textTertiary,
                                        fontFamily = theme.fontBody,
                                        fontSize = theme.scaledSp(10f),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }

            recentOps.take(4).forEach { op ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = op.title,
                            color = if (op.success) theme.textPrimary else theme.errorColor,
                            fontFamily = theme.fontBody,
                            fontSize = theme.scaledSp(11.5f),
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = op.detail,
                            color = theme.textTertiary,
                            fontFamily = theme.fontBody,
                            fontSize = theme.scaledSp(10.5f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = fmt.format(Date(op.timestamp)),
                        color = theme.textTertiary,
                        fontSize = theme.scaledSp(10f),
                        fontFamily = theme.fontFlagCode
                    )
                }
            }
        }
    }
}

@Composable
fun ToolEmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    testTag: String = "tool_empty_state"
) {
    val theme = LocalMetaTheme.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
            .testTag(testTag),
        colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
        shape = RoundedCornerShape(theme.cardRadius)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(theme.accentContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = theme.accent, modifier = Modifier.size(22.dp))
            }
            Text(title, color = theme.textPrimary, fontFamily = theme.fontHeading, fontSize = theme.scaledSp(14f), fontWeight = FontWeight.Bold)
            Text(subtitle, color = theme.textSecondary, fontFamily = theme.fontBody, fontSize = theme.scaledSp(12f), lineHeight = 16.sp)
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onAction,
                    colors = theme.primaryButtonColors(),
                    shape = RoundedCornerShape(theme.buttonRadius),
                    modifier = Modifier.heightIn(min = theme.minTouchTarget)
                ) {
                    Text(actionLabel, fontFamily = theme.fontButton, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(13f))
                }
            }
        }
    }
}

@Composable
fun QuickTextExportModal(
    title: String,
    content: String,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onSaveToDevice: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        ScreenThemeScope(AppScreenTarget.DIALOGS) {
            val theme = LocalMetaTheme.current
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, theme.borderHighlight, RoundedCornerShape(theme.dialogRadius)),
                colors = CardDefaults.cardColors(containerColor = theme.dialog),
                shape = RoundedCornerShape(theme.dialogRadius)
            ) {
                Column(
                    modifier = Modifier.padding(theme.dialogPadding),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = title,
                            color = theme.textPrimary,
                            fontFamily = theme.fontDialog,
                            fontSize = theme.scaledSp(15f),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close export preview", tint = theme.textSecondary)
                        }
                    }
                    HorizontalDivider(color = theme.divider)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 140.dp, max = 320.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(theme.background)
                            .border(1.dp, theme.border, RoundedCornerShape(10.dp))
                            .verticalScroll(rememberScrollState())
                            .padding(10.dp)
                    ) {
                        Text(
                            text = content,
                            color = theme.textSecondary,
                            fontSize = theme.scaledSp(11f),
                            fontFamily = theme.fontFlagCode,
                            lineHeight = 15.sp
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onCopy,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = theme.minTouchTarget)
                                .testTag("export_modal_copy")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp), tint = theme.accent)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy", color = theme.textPrimary, fontFamily = theme.fontButton, fontSize = theme.scaledSp(12f))
                        }
                        OutlinedButton(
                            onClick = onShare,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = theme.minTouchTarget)
                                .testTag("export_modal_share")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp), tint = theme.infoColor)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share", color = theme.textPrimary, fontFamily = theme.fontButton, fontSize = theme.scaledSp(12f))
                        }
                    }
                    if (onSaveToDevice != null) {
                        Button(
                            onClick = onSaveToDevice,
                            colors = theme.primaryButtonColors(),
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = theme.minTouchTarget)
                                .testTag("export_modal_save")
                        ) {
                            Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Save to Device Storage", fontFamily = theme.fontButton, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(13f))
                        }
                    } else {
                        TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                            Text("Close", color = theme.textSecondary)
                        }
                    }
                }
            }
        }
    }
}
