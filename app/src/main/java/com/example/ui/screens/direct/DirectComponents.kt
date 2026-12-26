package com.example.ui.screens.direct

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.direct.DirectMediaManager
import com.example.model.DirectReportReason
import com.example.model.MessageStatus
import com.example.ui.theme.LocalMetaTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DirectAvatar(
    displayName: String,
    avatarFilePath: String,
    size: Dp = 46.dp,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    val bitmap: Bitmap? = remember(avatarFilePath) {
        if (avatarFilePath.isNotBlank()) DirectMediaManager.decodeFileBitmap(avatarFilePath, maxDim = 256) else null
    }
    val initials = remember(displayName) {
        displayName.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifBlank { "M" }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    listOf(theme.accent.copy(alpha = 0.85f), theme.secondary.copy(alpha = 0.85f))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "$displayName avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = initials,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.36f).sp
            )
        }
    }
}

/**
 * Renders honest local message status icons (Draft, Saved locally, Read, Deleted, Failed).
 */
@Composable
fun DirectStatusTick(status: MessageStatus, modifier: Modifier = Modifier) {
    val theme = LocalMetaTheme.current
    val (icon, tint, desc) = when (status) {
        MessageStatus.DRAFT -> Triple(Icons.Default.EditNote, theme.textSecondary, "Draft")
        MessageStatus.SAVED -> Triple(Icons.Default.Check, theme.textSecondary, "Saved locally")
        MessageStatus.READ -> Triple(Icons.Default.DoneAll, theme.accent, "Read")
        MessageStatus.DELETED -> Triple(Icons.Default.DeleteOutline, theme.textSecondary, "Deleted")
        MessageStatus.FAILED -> Triple(Icons.Default.ErrorOutline, Color(0xFFEF4444), "Failed")
    }
    Icon(
        imageVector = icon,
        contentDescription = desc,
        tint = tint,
        modifier = modifier.size(15.dp)
    )
}

@Composable
fun LocalOnlyModePill(
    text: String = "Local-only on this device · No cross-device sync",
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = theme.surface,
        border = BorderStroke(1.dp, theme.border),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Smartphone, null, tint = theme.accent, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = text,
                color = theme.textSecondary,
                fontSize = 11.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun DirectBannerBar(
    statusMessage: String?,
    errorMessage: String?,
    onDismiss: () -> Unit
) {
    val msg = errorMessage ?: statusMessage ?: return
    val isError = errorMessage != null
    val bg = if (isError) Color(0xFF3F1D1D) else Color(0xFF172554)
    val fg = if (isError) Color(0xFFFCA5A5) else Color(0xFFBFDBFE)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        color = bg,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = msg,
                color = fg,
                fontSize = 12.sp,
                modifier = Modifier.weight(1f),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.Close, contentDescription = "Dismiss notice", tint = fg, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
fun DirectReportDialog(
    targetName: String,
    onDismiss: () -> Unit,
    onSubmit: (DirectReportReason, String) -> Unit
) {
    val theme = LocalMetaTheme.current
    var selected by remember { mutableStateOf(DirectReportReason.SPAM) }
    var details by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = theme.surface,
        title = { Text("Record Report: $targetName", color = theme.textPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Local-only mode: this report is recorded privately on this device for your reference and is not transmitted to any remote server.",
                    color = theme.textSecondary,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                DirectReportReason.entries.forEach { reason ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selected = reason }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selected == reason, onClick = { selected = reason })
                        Text(reason.label, color = theme.textPrimary, fontSize = 13.sp)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it.take(500) },
                    label = { Text("Notes (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(selected, details) },
                modifier = Modifier.testTag("direct_report_submit_button")
            ) {
                Text("Save Report")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

fun formatDirectTimestamp(millis: Long?): String {
    if (millis == null || millis <= 0L) return ""
    val now = System.currentTimeMillis()
    val diff = now - millis
    return when {
        diff < 60_000L -> "Now"
        diff < 3_600_000L -> "${diff / 60_000L}m"
        diff < 86_400_000L -> SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(millis))
        diff < 604_800_000L -> SimpleDateFormat("EEE", Locale.getDefault()).format(Date(millis))
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(millis))
    }
}

fun formatDirectDateHeader(millis: Long): String {
    val today = SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(Date())
    val day = SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(Date(millis))
    return if (day == today) "Today"
    else SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault()).format(Date(millis))
}

fun formatDirectDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return String.format(Locale.getDefault(), "%d:%02d", min, sec)
}
