package com.example.ui.screens.tools

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ClipboardWriteResult
import com.example.data.SafeClipboardHelper
import com.example.data.tools.AdvancedToolCatalog
import com.example.data.tools.AdvancedToolsStore
import com.example.model.AdvancedToolId
import com.example.ui.theme.LocalMetaTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AdvancedToolScaffold(
    toolId: AdvancedToolId,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    statusMessage: String? = null,
    errorMessage: String? = null,
    onDismissMessages: () -> Unit = {},
    headerActions: @Composable () -> Unit = {},
    scrollable: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    val prefs by AdvancedToolsStore.prefsFlow.collectAsStateWithLifecycle()
    val isFavorite = toolId.key in prefs.favoriteToolKeys
    val isPinned = toolId.key in prefs.pinnedToolKeys
    var showHelpDialog by remember { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(theme.background)
    ) {
        // Consistent MetaTools Tool Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(theme.surface)
                .border(0.5.dp, theme.border)
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("btn_tool_back_${toolId.key}")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to Tools",
                    tint = theme.textPrimary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = toolId.title,
                    color = theme.textPrimary,
                    fontFamily = theme.fontHeading,
                    fontSize = theme.scaledSp(15.5f),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = toolId.category.title,
                    color = theme.textSecondary,
                    fontFamily = theme.fontBody,
                    fontSize = theme.scaledSp(11f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            headerActions()
            IconButton(
                onClick = { AdvancedToolsStore.togglePinned(context, toolId) },
                modifier = Modifier.testTag("btn_tool_pin_${toolId.key}")
            ) {
                Icon(
                    imageVector = if (isPinned) Icons.Default.PushPin else Icons.Outlined.PushPin,
                    contentDescription = if (isPinned) "Unpin tool" else "Pin tool",
                    tint = if (isPinned) theme.accent else theme.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = { AdvancedToolsStore.toggleFavorite(context, toolId) },
                modifier = Modifier.testTag("btn_tool_fav_${toolId.key}")
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites",
                    tint = if (isFavorite) Color(0xFFFFC107) else theme.textSecondary,
                    modifier = Modifier.size(21.dp)
                )
            }
            IconButton(
                onClick = { showHelpDialog = true },
                modifier = Modifier.testTag("btn_tool_help_${toolId.key}")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                    contentDescription = "Tool help",
                    tint = theme.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        val bodyModifier = if (scrollable) {
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = theme.screenHorizontalPadding, vertical = 12.dp)
        } else {
            Modifier
                .fillMaxSize()
                .padding(horizontal = theme.screenHorizontalPadding, vertical = 12.dp)
        }

        Column(
            modifier = bodyModifier,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isLoading) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(theme.accentContainer)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        color = theme.accent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Text("Processing locally…", color = theme.textPrimary, fontSize = 13.sp)
                }
            }
            AnimatedVisibility(visible = !statusMessage.isNullOrBlank()) {
                ToolStatusBanner(
                    text = statusMessage.orEmpty(),
                    isError = false,
                    onDismiss = onDismissMessages
                )
            }
            AnimatedVisibility(visible = !errorMessage.isNullOrBlank()) {
                ToolStatusBanner(
                    text = errorMessage.orEmpty(),
                    isError = true,
                    onDismiss = onDismissMessages
                )
            }
            content()
            Spacer(modifier = Modifier.height(18.dp))
        }
    }

    if (showHelpDialog) {
        AlertDialog(
            onDismissRequest = { showHelpDialog = false },
            containerColor = theme.surface,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(AdvancedToolCatalog.toolIcon(toolId), contentDescription = null, tint = theme.accent, modifier = Modifier.size(22.dp))
                    Text(toolId.title, color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(toolId.shortDescription, color = theme.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                    Text(toolId.detailedHelp, color = theme.textSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                    Text("Tool ID: ${toolId.key}", color = theme.textTertiary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                }
            },
            confirmButton = {
                TextButton(onClick = { showHelpDialog = false }) {
                    Text("Got it", color = theme.accent)
                }
            }
        )
    }
}

@Composable
fun ToolSectionCard(
    title: String? = null,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val theme = LocalMetaTheme.current
    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
        shape = RoundedCornerShape(theme.cardRadius),
        colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor())
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!title.isNullOrBlank()) {
                Column {
                    Text(
                        text = title,
                        color = theme.textPrimary,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(14.5f),
                        fontWeight = FontWeight.Bold
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            color = theme.textSecondary,
                            fontFamily = theme.fontBody,
                            fontSize = theme.scaledSp(12f)
                        )
                    }
                }
            }
            content()
        }
    }
}

@Composable
fun ToolStatusBanner(
    text: String,
    isError: Boolean,
    onDismiss: () -> Unit
) {
    val theme = LocalMetaTheme.current
    val fg = if (isError) Color(0xFFFF6B6B) else theme.accent
    val bg = if (isError) Color(0xFF3A1A1A) else theme.accentContainer
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(0.8.dp, fg.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (isError) Icons.Default.ErrorOutline else Icons.Default.CheckCircle,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(text, color = theme.textPrimary, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
        IconButton(onClick = onDismiss) {
            Icon(Icons.Default.Close, contentDescription = "Dismiss message", tint = theme.textSecondary, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
fun ToolEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    val theme = LocalMetaTheme.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(theme.cardRadius))
            .background(theme.surface)
            .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, contentDescription = null, tint = theme.textTertiary, modifier = Modifier.size(30.dp))
        Text(title, color = theme.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp)
        Text(subtitle, color = theme.textSecondary, fontSize = 12.5.sp)
    }
}

@Composable
fun ToolMonospaceBox(
    text: String,
    maxLines: Int = Int.MAX_VALUE,
    horizontalScroll: Boolean = true
) {
    val theme = LocalMetaTheme.current
    val mod = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(8.dp))
        .background(theme.background)
        .border(0.6.dp, theme.border, RoundedCornerShape(8.dp))
        .let { if (horizontalScroll) it.horizontalScroll(rememberScrollState()) else it }
        .padding(10.dp)
    Box(modifier = mod) {
        Text(
            text = text,
            color = theme.textPrimary,
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            maxLines = maxLines
        )
    }
}

@Composable
fun ToolKeyValueRow(label: String, value: String) {
    val theme = LocalMetaTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(label, color = theme.textSecondary, fontSize = 12.sp, modifier = Modifier.weight(0.42f))
        Spacer(Modifier.width(8.dp))
        Text(
            text = value,
            color = theme.textPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.weight(0.58f)
        )
    }
}

@Composable
fun ToolTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = false,
    minLines: Int = if (singleLine) 1 else 3,
    maxLines: Int = if (singleLine) 1 else 8,
    monospace: Boolean = false,
    placeholder: String? = null
) {
    val theme = LocalMetaTheme.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 12.sp) },
        placeholder = placeholder?.let { p -> { Text(p, fontSize = 12.sp, color = theme.textTertiary) } },
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        textStyle = androidx.compose.ui.text.TextStyle(
            fontFamily = if (monospace) FontFamily.Monospace else theme.fontBody,
            fontSize = if (monospace) 12.sp else 13.5.sp,
            color = theme.textPrimary
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = theme.accent,
            unfocusedBorderColor = theme.border,
            focusedLabelColor = theme.accent,
            unfocusedLabelColor = theme.textSecondary,
            cursorColor = theme.accent,
            focusedContainerColor = theme.background,
            unfocusedContainerColor = theme.background
        ),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun ToolPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true
) {
    val theme = LocalMetaTheme.current
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = theme.accent,
            contentColor = Color.Black
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        modifier = modifier
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun ToolSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true
) {
    val theme = LocalMetaTheme.current
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        modifier = modifier
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = theme.accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, color = theme.textPrimary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun ToolBadgeChip(text: String, color: Color? = null) {
    val theme = LocalMetaTheme.current
    val fg = color ?: theme.accent
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(fg.copy(alpha = 0.16f))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(text, color = fg, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
fun ToolSelectableChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val theme = LocalMetaTheme.current
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontSize = 12.sp, maxLines = 1) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = theme.accentContainer,
            selectedLabelColor = theme.accent
        )
    )
}

@Composable
fun ToolConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String = "Confirm",
    destructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalMetaTheme.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = theme.surface,
        title = { Text(title, color = theme.textPrimary, fontWeight = FontWeight.Bold) },
        text = { Text(message, color = theme.textSecondary, fontSize = 13.5.sp) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirmLabel, color = if (destructive) Color(0xFFFF6B6B) else theme.accent, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = theme.textSecondary)
            }
        }
    )
}

fun copyToolText(context: Context, label: String, text: String): String =
    when (val r = SafeClipboardHelper.copyToClipboard(context, label, text)) {
        is ClipboardWriteResult.Success -> "Copied to clipboard."
        is ClipboardWriteResult.TooLarge -> r.message
        is ClipboardWriteResult.Error -> r.message
    }

fun shareToolText(context: Context, title: String, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

fun readUriTextSafe(context: Context, uri: Uri, maxBytes: Int = 4 * 1024 * 1024): Result<String> = runCatching {
    val stream = context.contentResolver.openInputStream(uri) ?: error("Unable to open document.")
    stream.use { input ->
        val bytes = input.readBytes()
        require(bytes.size <= maxBytes) { "File exceeds ${maxBytes / (1024 * 1024)} MB safe text preview limit." }
        bytes.toString(Charsets.UTF_8)
    }
}

fun writeUriTextSafe(context: Context, uri: Uri, content: String): Result<Unit> = runCatching {
    val stream = context.contentResolver.openOutputStream(uri, "wt") ?: error("Unable to write to document.")
    stream.use { it.write(content.toByteArray(Charsets.UTF_8)) }
}

fun queryUriDisplayName(context: Context, uri: Uri): String {
    if (uri.scheme == "content") {
        runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return cursor.getString(idx)
                }
            }
        }
    }
    return uri.path?.substringAfterLast('/') ?: "selected_file"
}

fun formatToolTimestamp(ms: Long): String {
    if (ms <= 0L) return "Never"
    return SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(ms))
}
