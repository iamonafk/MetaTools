package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.theme.ThemeColorMath
import com.example.data.MetaToolsSharedUtils
import com.example.model.TransferDashboardStats
import com.example.model.TransferFileMetadata
import com.example.model.TransferFileSide
import com.example.model.TransferSubFlag
import com.example.model.TransferUniversalFlag
import com.example.ui.theme.LocalMetaTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TransferDashboardCard(
    stats: TransferDashboardStats,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
            .testTag("transfer_dashboard_card"),
        colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
        shape = RoundedCornerShape(theme.cardRadius)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "TRANSFER DASHBOARD",
                color = theme.accent,
                fontFamily = theme.fontCategoryHeader,
                fontSize = theme.scaledSp(11f),
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DashboardMetricBox("File A Flags", stats.fileATotalFlags.toString(), theme.infoColor, Modifier.weight(1f))
                DashboardMetricBox("File B Flags", stats.fileBTotalFlags.toString(), theme.accent, Modifier.weight(1f))
                DashboardMetricBox("Sel Flags", stats.selectedFlagsCount.toString(), theme.accent, Modifier.weight(1f))
                DashboardMetricBox("Sel Subs", stats.selectedSubFlagsCount.toString(), theme.accent, Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DashboardMetricBox("Copied", stats.successfullyCopiedCount.toString(), theme.successColor, Modifier.weight(1f))
                DashboardMetricBox("Skipped", stats.skippedDuplicatesCount.toString(), theme.updatedColor, Modifier.weight(1f))
                DashboardMetricBox("Modified", stats.modifiedFlagsCount.toString(), theme.infoColor, Modifier.weight(1f))
                DashboardMetricBox("Errors", stats.transferErrorsCount.toString(), if (stats.transferErrorsCount > 0) theme.errorColor else theme.textTertiary, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun DashboardMetricBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(theme.background)
            .border(1.dp, theme.border, RoundedCornerShape(8.dp))
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            color = accent,
            fontSize = theme.scaledSp(14f),
            fontWeight = FontWeight.Bold,
            fontFamily = theme.fontFlagCode
        )
        Text(
            text = label,
            color = theme.textTertiary,
            fontSize = theme.scaledSp(9.5f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun TransferFilePanelCard(
    side: TransferFileSide,
    metadata: TransferFileMetadata?,
    onImportOrReplace: () -> Unit,
    onViewFlags: () -> Unit,
    onRefresh: () -> Unit,
    onLoadActiveMapping: () -> Unit,
    onCreateBlankFileB: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    val isFileA = side == TransferFileSide.FILE_A
    val accent = if (isFileA) theme.infoColor else theme.accent
    val tagPrefix = if (isFileA) "file_a" else "file_b"
    val fmt = SimpleDateFormat("MMM dd, HH:mm", Locale.US)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(
                theme.cardBorderWidth,
                if (metadata != null) accent.copy(alpha = 0.45f) else theme.border,
                RoundedCornerShape(theme.cardRadius)
            )
            .testTag("${tagPrefix}_panel"),
        colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
        shape = RoundedCornerShape(theme.cardRadius)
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(accent.copy(alpha = 0.16f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (isFileA) "FILE A • SOURCE" else "FILE B • DESTINATION",
                            color = accent,
                            fontSize = theme.scaledSp(10f),
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (metadata != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (metadata.isValid) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                                contentDescription = metadata.validationSummary,
                                tint = if (metadata.isValid) theme.successColor else theme.errorColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (metadata.isValid) "Valid" else "Invalid",
                                color = if (metadata.isValid) theme.successColor else theme.errorColor,
                                fontSize = theme.scaledSp(10.5f),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onRefresh,
                    enabled = metadata != null,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("${tagPrefix}_refresh_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh ${side.label}",
                        tint = if (metadata != null) theme.textSecondary else theme.textTertiary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (metadata == null) {
                Text(
                    text = if (isFileA) "No source file imported yet." else "No destination file imported yet.",
                    color = theme.textSecondary,
                    fontSize = theme.scaledSp(12.5f)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val onFileAAccent = Color(ThemeColorMath.ensureReadableForeground(0xFFFFFFFFL, accent.toArgb().toLong()))
                    Button(
                        onClick = onImportOrReplace,
                        colors = if (isFileA) ButtonDefaults.buttonColors(containerColor = accent, contentColor = onFileAAccent) else theme.primaryButtonColors(),
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("${tagPrefix}_import_btn")
                    ) {
                        Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isFileA) "Import File A" else "Import File B",
                            fontFamily = theme.fontButton,
                            fontSize = theme.scaledSp(12.5f),
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedButton(
                        onClick = onCreateBlankFileB ?: onLoadActiveMapping,
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("${tagPrefix}_secondary_load_btn")
                    ) {
                        Text(
                            text = if (onCreateBlankFileB != null) "New Empty File B" else "Active Mapping",
                            color = theme.textPrimary,
                            fontFamily = theme.fontButton,
                            fontSize = theme.scaledSp(12f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (onCreateBlankFileB != null) {
                    Text(
                        text = "Or use current active mapping in Tools",
                        color = accent,
                        fontSize = theme.scaledSp(11f),
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clickable(onClick = onLoadActiveMapping)
                            .padding(vertical = 2.dp)
                    )
                }
            } else {
                Text(
                    text = metadata.fileName,
                    color = theme.textPrimary,
                    fontFamily = theme.fontHeading,
                    fontSize = theme.scaledSp(13.5f),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val modText = metadata.lastModifiedMillis?.let { " • Modified ${fmt.format(Date(it))}" }.orEmpty()
                Text(
                    text = "${MetaToolsSharedUtils.formatBytes(metadata.fileSizeBytes)} • ${metadata.totalUniversalFlags} flags • ${metadata.totalSubFlags} subflags$modText",
                    color = theme.textSecondary,
                    fontSize = theme.scaledSp(11.5f)
                )
                Text(
                    text = metadata.validationSummary,
                    color = theme.textTertiary,
                    fontSize = theme.scaledSp(10.5f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onImportOrReplace,
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("${tagPrefix}_replace_btn")
                    ) {
                        Icon(Icons.Default.FileOpen, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isFileA) "Replace File A" else "Replace File B", color = theme.textPrimary, fontFamily = theme.fontButton, fontSize = theme.scaledSp(12f))
                    }
                    OutlinedButton(
                        onClick = onViewFlags,
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("${tagPrefix}_view_flags_btn")
                    ) {
                        Icon(Icons.Default.Visibility, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("View Flags (${metadata.totalUniversalFlags})", color = theme.textPrimary, fontFamily = theme.fontButton, fontSize = theme.scaledSp(12f))
                    }
                    OutlinedButton(
                        onClick = onLoadActiveMapping,
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Active DB", color = theme.textSecondary, fontFamily = theme.fontButton, fontSize = theme.scaledSp(12f))
                    }
                }
            }
        }
    }
}

@Composable
fun TransferUniversalFlagCard(
    flag: TransferUniversalFlag,
    side: TransferFileSide,
    isSelected: Boolean,
    isExpanded: Boolean,
    isAlreadyInPeer: Boolean,
    selectedSubFlagIds: Set<String>,
    onToggleSelect: () -> Unit,
    onToggleExpand: () -> Unit,
    onEdit: () -> Unit,
    onPrimaryTransfer: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onTogglePin: () -> Unit,
    onToggleBookmark: () -> Unit,
    onCopyAsJson: () -> Unit,
    onDuplicateDraft: () -> Unit,
    onResetFlag: () -> Unit,
    onToggleSubFlagSelect: (String) -> Unit,
    onToggleSubFlagEnabled: (String, Boolean) -> Unit = { _, _ -> },
    onSetAllSubFlagsEnabledInParent: (Boolean) -> Unit = {},
    onCopySingleSubFlag: (TransferSubFlag) -> Unit,
    onCopySelectedSubFlagsInParent: () -> Unit,
    onCopyAllSubFlagsInParent: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    val toggleState = when {
        flag.subFlags.isEmpty() -> if (isSelected) ToggleableState.On else ToggleableState.Off
        selectedSubFlagIds.size == flag.subFlags.size -> ToggleableState.On
        selectedSubFlagIds.isNotEmpty() -> ToggleableState.Indeterminate
        isSelected -> ToggleableState.On
        else -> ToggleableState.Off
    }
    val borderColor = when {
        toggleState == ToggleableState.On -> theme.accent
        toggleState == ToggleableState.Indeterminate -> theme.infoColor
        flag.isUnknown -> theme.updatedColor.copy(alpha = 0.7f)
        flag.isModified -> theme.infoColor.copy(alpha = 0.65f)
        else -> theme.border
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(theme.cardBorderWidth, borderColor, RoundedCornerShape(theme.cardRadius))
            .testTag("transfer_flag_card_${side.name}_${flag.sequenceNumber}"),
        colors = CardDefaults.cardColors(
            containerColor = if (toggleState != ToggleableState.Off) theme.accentContainer else theme.cardContainerColor()
        ),
        shape = RoundedCornerShape(theme.cardRadius)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                TriStateCheckbox(
                    state = toggleState,
                    onClick = onToggleSelect,
                    colors = theme.checkboxColors(),
                    modifier = Modifier.testTag("checkbox_flag_${side.name}_${flag.sequenceNumber}")
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onToggleExpand() },
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(theme.cardHover)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "Flag #${flag.sequenceNumber}",
                                color = if (isSelected) theme.accent else theme.textSecondary,
                                fontSize = theme.scaledSp(10.5f),
                                fontFamily = theme.fontFlagCode,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (flag.code.isNotBlank()) {
                            Text(
                                text = flag.code,
                                color = theme.infoColor,
                                fontSize = theme.scaledSp(11f),
                                fontFamily = theme.fontFlagCode,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (flag.isUnknown) {
                            SmallStatusTag("UNKNOWN", theme.updatedColor)
                        }
                        if (flag.isModified) {
                            SmallStatusTag("EDITED", theme.infoColor)
                        }
                        if (flag.isDraft) {
                            SmallStatusTag("DRAFT", theme.updatedColor)
                        }
                        if (isAlreadyInPeer) {
                            SmallStatusTag(if (side == TransferFileSide.FILE_A) "IN B" else "IN A", theme.accent)
                        }
                    }

                    Text(
                        text = flag.name,
                        color = if (flag.isUnknown) theme.updatedColor else theme.textPrimary,
                        fontFamily = theme.fontFlagName,
                        fontSize = theme.scaledSp(13.5f),
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${flag.category} • ${flag.subFlags.size} subflag${if (flag.subFlags.size == 1) "" else "s"}",
                            color = theme.textSecondary,
                            fontSize = theme.scaledSp(11f)
                        )
                        if (flag.subFlags.isNotEmpty()) {
                            Text(
                                text = "${flag.enabledSubFlagsCount} ON/${flag.disabledSubFlagsCount} OFF",
                                color = if (flag.disabledSubFlagsCount > 0) theme.updatedColor else theme.successColor,
                                fontSize = theme.scaledSp(10.5f),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (selectedSubFlagIds.isNotEmpty()) {
                            Text(
                                text = "${selectedSubFlagIds.size}/${flag.subFlags.size} sel",
                                color = theme.accent,
                                fontSize = theme.scaledSp(10.5f),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Row {
                    IconButton(
                        onClick = onTogglePin,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = if (flag.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            contentDescription = if (flag.isPinned) "Unpin flag" else "Pin flag",
                            tint = if (flag.isPinned) theme.accent else theme.textTertiary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(
                        onClick = onToggleBookmark,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = if (flag.isBookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                            contentDescription = if (flag.isBookmarked) "Remove bookmark" else "Bookmark flag",
                            tint = if (flag.isBookmarked) theme.updatedColor else theme.textTertiary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Action Buttons Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onEdit,
                    shape = RoundedCornerShape(theme.buttonRadius),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_edit_flag_${flag.sequenceNumber}")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, tint = theme.infoColor, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Edit", color = theme.textPrimary, fontFamily = theme.fontButton, fontSize = theme.scaledSp(12f))
                }

                Button(
                    onClick = onPrimaryTransfer,
                    colors = theme.primaryButtonColors(),
                    shape = RoundedCornerShape(theme.buttonRadius),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_copy_flag_${side.name}_${flag.sequenceNumber}")
                ) {
                    Icon(
                        imageVector = if (side == TransferFileSide.FILE_A) Icons.AutoMirrored.Filled.ArrowForward else Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (side == TransferFileSide.FILE_A) "Copy to B" else "Copy to A",
                        fontFamily = theme.fontButton,
                        fontSize = theme.scaledSp(12f),
                        fontWeight = FontWeight.Bold
                    )
                }

                if (onDelete != null) {
                    OutlinedButton(
                        onClick = onDelete,
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_delete_file_b_${flag.sequenceNumber}")
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = theme.errorColor, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Delete", color = theme.errorColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(12f))
                    }
                }

                OutlinedButton(
                    onClick = onToggleExpand,
                    shape = RoundedCornerShape(theme.buttonRadius),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_expand_flag_${flag.sequenceNumber}")
                ) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (isExpanded) "Collapse subflags" else "Expand subflags",
                        tint = theme.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Subflags (${flag.subFlags.size})", color = theme.textSecondary, fontFamily = theme.fontButton, fontSize = theme.scaledSp(12f))
                }

                OutlinedButton(
                    onClick = onCopyAsJson,
                    shape = RoundedCornerShape(theme.buttonRadius),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, tint = theme.textSecondary, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("JSON", color = theme.textSecondary, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11.5f))
                }

                OutlinedButton(
                    onClick = onDuplicateDraft,
                    shape = RoundedCornerShape(theme.buttonRadius),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = theme.textSecondary, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Draft", color = theme.textSecondary, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11.5f))
                }

                if (flag.isModified) {
                    OutlinedButton(
                        onClick = onResetFlag,
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Reset", color = theme.updatedColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11.5f))
                    }
                }
            }

            // Expanded Subflags Panel (Lazy-visible only when expanded)
            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(theme.background)
                        .border(1.dp, theme.border, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "SUBFLAGS (${flag.subFlags.size})",
                            color = theme.accent,
                            fontSize = theme.scaledSp(10.5f),
                            fontWeight = FontWeight.Bold
                        )
                        if (flag.subFlags.isNotEmpty()) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "All ON",
                                    color = theme.successColor,
                                    fontSize = theme.scaledSp(11f),
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clickable { onSetAllSubFlagsEnabledInParent(true) }
                                        .testTag("btn_all_subs_on_${side.name}_${flag.sequenceNumber}")
                                )
                                Text(
                                    text = "All OFF",
                                    color = theme.updatedColor,
                                    fontSize = theme.scaledSp(11f),
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clickable { onSetAllSubFlagsEnabledInParent(false) }
                                        .testTag("btn_all_subs_off_${side.name}_${flag.sequenceNumber}")
                                )
                                if (side == TransferFileSide.FILE_A) {
                                    if (selectedSubFlagIds.isNotEmpty()) {
                                        Text(
                                            text = "Copy Sel (${selectedSubFlagIds.size})",
                                            color = theme.accent,
                                            fontSize = theme.scaledSp(11f),
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.clickable(onClick = onCopySelectedSubFlagsInParent)
                                        )
                                    }
                                    Text(
                                        text = "Copy All",
                                        color = theme.infoColor,
                                        fontSize = theme.scaledSp(11f),
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.clickable(onClick = onCopyAllSubFlagsInParent)
                                    )
                                }
                            }
                        }
                    }

                    if (flag.subFlags.isEmpty()) {
                        Text(
                            text = "No subflags attached. Tap Edit to add subflags.",
                            color = theme.textTertiary,
                            fontSize = theme.scaledSp(11.5f)
                        )
                    } else {
                        flag.subFlags.forEach { sub ->
                            val subSelected = selectedSubFlagIds.contains(sub.id)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (subSelected) theme.accentContainer else theme.cardContainerColor())
                                    .border(
                                        1.dp,
                                        if (subSelected) theme.accentBorder else theme.border,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Checkbox(
                                    checked = subSelected,
                                    onCheckedChange = { onToggleSubFlagSelect(sub.id) },
                                    colors = theme.checkboxColors(),
                                    modifier = Modifier.testTag("checkbox_subflag_${side.name}_${flag.sequenceNumber}_${sub.number}")
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "#${sub.number}",
                                            color = theme.textTertiary,
                                            fontSize = theme.scaledSp(10f),
                                            fontFamily = theme.fontFlagCode
                                        )
                                        if (sub.code.isNotBlank()) {
                                            Text(
                                                text = "Code ${sub.code}",
                                                color = theme.infoColor,
                                                fontSize = theme.scaledSp(10.5f),
                                                fontFamily = theme.fontFlagCode
                                            )
                                        }
                                        if (sub.isBooleanValue) {
                                            SmallStatusTag(
                                                label = if (sub.isEnabled) "ON" else "OFF",
                                                accent = if (sub.isEnabled) theme.successColor else theme.errorColor
                                            )
                                        } else {
                                            SmallStatusTag(
                                                label = sub.rawValueSuffix?.removePrefix(":")?.trim()?.take(18) ?: "VALUE",
                                                accent = theme.infoColor
                                            )
                                        }
                                        if (sub.isUnknown) SmallStatusTag("UNKNOWN", theme.updatedColor)
                                        if (sub.isModified) SmallStatusTag("EDITED", theme.infoColor)
                                    }
                                    Text(
                                        text = sub.name,
                                        color = if (sub.isUnknown) theme.updatedColor else theme.textPrimary,
                                        fontFamily = theme.fontFlagName,
                                        fontSize = theme.scaledSp(12f),
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                if (sub.isBooleanValue) {
                                    Switch(
                                        checked = sub.isEnabled,
                                        onCheckedChange = { enabledNow -> onToggleSubFlagEnabled(sub.id, enabledNow) },
                                        colors = theme.switchColors(),
                                        modifier = Modifier.testTag("switch_subflag_${side.name}_${flag.sequenceNumber}_${sub.number}")
                                    )
                                }
                                IconButton(
                                    onClick = onEdit,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit subflag", tint = theme.textSecondary, modifier = Modifier.size(16.dp))
                                }
                                if (side == TransferFileSide.FILE_A) {
                                    IconButton(
                                        onClick = { onCopySingleSubFlag(sub) },
                                        modifier = Modifier
                                            .size(36.dp)
                                            .testTag("btn_copy_subflag_${flag.sequenceNumber}_${sub.number}")
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.ArrowForward,
                                            contentDescription = "Copy subflag to B",
                                            tint = theme.accent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = theme.divider)
                    Text(
                        text = "Original entry: ${flag.rawEntryString.take(140)}",
                        color = theme.textTertiary,
                        fontSize = theme.scaledSp(10f),
                        fontFamily = theme.fontFlagCode,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun SmallStatusTag(
    label: String,
    accent: Color
) {
    val theme = LocalMetaTheme.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(accent.copy(alpha = 0.16f))
            .padding(horizontal = 5.dp, vertical = 1.dp)
    ) {
        Text(
            text = label,
            color = accent,
            fontSize = theme.scaledSp(9f),
            fontWeight = FontWeight.Bold
        )
    }
}
