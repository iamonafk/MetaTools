package com.example.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.perf.OperationProgressState
import com.example.data.perf.ProcessingStage
import com.example.ui.theme.LocalMetaTheme

@Composable
fun OperationProgressBanner(
    state: OperationProgressState,
    onCancel: () -> Unit,
    onDismiss: () -> Unit = {},
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    testTag: String = "operation_progress_banner"
) {
    val theme = LocalMetaTheme.current
    val isError = state.stage == ProcessingStage.FAILED
    val isCancelled = state.stage == ProcessingStage.CANCELLED || state.isCancelled
    val borderColor = when {
        isError -> theme.errorColor.copy(alpha = 0.6f)
        isCancelled -> theme.warningColor.copy(alpha = 0.6f)
        else -> theme.accentBorder
    }

    val spec = com.example.data.theme.LocalAppUiPresetSpec.current
    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, borderColor, RoundedCornerShape(theme.cardRadius))
            .testTag(testTag),
        colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
        shape = RoundedCornerShape(theme.cardRadius),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (spec.isFloating && !theme.config.accessibility.disableDecorativeShadows) spec.cardElevation else 0.dp
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (isError) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = "Operation error",
                            tint = theme.errorColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Column {
                        Text(
                            text = state.stageLabel,
                            color = when {
                                isError -> theme.errorColor
                                isCancelled -> theme.warningColor
                                else -> theme.accent
                            },
                            fontFamily = theme.fontHeading,
                            fontSize = theme.scaledSp(12.5f),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (state.detail.isNotBlank()) {
                            Text(
                                text = state.detail,
                                color = theme.textSecondary,
                                fontFamily = theme.fontBody,
                                fontSize = theme.scaledSp(11f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (state.totalCount > 0) {
                    Text(
                        text = "${state.processedCount}/${state.totalCount}",
                        color = theme.textPrimary,
                        fontSize = theme.scaledSp(11f),
                        fontFamily = theme.fontFlagCode,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }

                if (state.isActive) {
                    OutlinedButton(
                        onClick = onCancel,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = theme.errorColor),
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier.testTag("${testTag}_cancel")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cancel operation",
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Cancel", fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                    }
                } else {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("${testTag}_dismiss")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Dismiss status",
                            tint = theme.textTertiary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (state.isActive) {
                val p = state.progress
                if (p != null) {
                    LinearProgressIndicator(
                        progress = { p.coerceIn(0f, 1f) },
                        color = theme.progressActive,
                        trackColor = theme.progressTrack,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                } else {
                    LinearProgressIndicator(
                        color = theme.progressActive,
                        trackColor = theme.progressTrack,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                }
            }

            if (isError && !state.errorMessage.isNullOrBlank()) {
                Text(
                    text = state.errorMessage,
                    color = theme.errorColor,
                    fontFamily = theme.fontBody,
                    fontSize = theme.scaledSp(11.5f)
                )
            }

            if ((isError || isCancelled) && onRetry != null && state.canRetry) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(
                        onClick = onRetry,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = theme.accent),
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier.testTag("${testTag}_retry")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Retry", fontFamily = theme.fontButton, fontSize = theme.scaledSp(11.5f), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
