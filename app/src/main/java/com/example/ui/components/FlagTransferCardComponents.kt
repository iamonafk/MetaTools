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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.MetaToolsSharedUtils
import com.example.model.TransferDashboardStats
import com.example.model.TransferFileMetadata
import com.example.model.TransferFileSide
import com.example.model.TransferSubFlag
import com.example.model.TransferUniversalFlag
import com.example.ui.theme.AccentGreen
import com.example.ui.theme.AccentGreenBorder
import com.example.ui.theme.AccentGreenContainer
import com.example.ui.theme.AmoledBackground
import com.example.ui.theme.AmoledBorder
import com.example.ui.theme.AmoledCard
import com.example.ui.theme.AmoledCardHover
import com.example.ui.theme.DangerRed
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.theme.UpdatedOrange
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TransferDashboardCard(
    stats: TransferDashboardStats,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, AmoledBorder, RoundedCornerShape(14.dp))
            .testTag("transfer_dashboard_card"),
        colors = CardDefaults.cardColors(containerColor = AmoledCard),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "TRANSFER DASHBOARD",
                color = AccentGreen,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DashboardMetricBox("File A Flags", stats.fileATotalFlags.toString(), InfoBlue, Modifier.weight(1f))
                DashboardMetricBox("File B Flags", stats.fileBTotalFlags.toString(), AccentGreen, Modifier.weight(1f))
                DashboardMetricBox("Sel Flags", stats.selectedFlagsCount.toString(), AccentGreen, Modifier.weight(1f))
                DashboardMetricBox("Sel Subs", stats.selectedSubFlagsCount.toString(), AccentGreen, Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DashboardMetricBox("Copied", stats.successfullyCopiedCount.toString(), AccentGreen, Modifier.weight(1f))
                DashboardMetricBox("Skipped", stats.skippedDuplicatesCount.toString(), UpdatedOrange, Modifier.weight(1f))
                DashboardMetricBox("Modified", stats.modifiedFlagsCount.toString(), InfoBlue, Modifier.weight(1f))
                DashboardMetricBox("Errors", stats.transferErrorsCount.toString(), if (stats.transferErrorsCount > 0) DangerRed else TextTertiary, Modifier.weight(1f))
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
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(AmoledBackground)
            .border(1.dp, AmoledBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            color = accent,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
        Text(
            text = label,
            color = TextTertiary,
            fontSize = 9.5.sp,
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
    val isFileA = side == TransferFileSide.FILE_A
    val accent = if (isFileA) InfoBlue else AccentGreen
    val tagPrefix = if (isFileA) "file_a" else "file_b"
    val fmt = SimpleDateFormat("MMM dd, HH:mm", Locale.US)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (metadata != null) accent.copy(alpha = 0.45f) else AmoledBorder,
                RoundedCornerShape(14.dp)
            )
            .testTag("${tagPrefix}_panel"),
        colors = CardDefaults.cardColors(containerColor = AmoledCard),
        shape = RoundedCornerShape(14.dp)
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
                            fontSize = 10.sp,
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
                                tint = if (metadata.isValid) AccentGreen else DangerRed,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (metadata.isValid) "Valid" else "Invalid",
                                color = if (metadata.isValid) AccentGreen else DangerRed,
                                fontSize = 10.5.sp,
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
                        tint = if (metadata != null) TextSecondary else TextTertiary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (metadata == null) {
                Text(
                    text = if (isFileA) "No source file imported yet." else "No destination file imported yet.",
                    color = TextSecondary,
                    fontSize = 12.5.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onImportOrReplace,
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("${tagPrefix}_import_btn")
                    ) {
                        Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isFileA) "Import File A" else "Import File B",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedButton(
                        onClick = onCreateBlankFileB ?: onLoadActiveMapping,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("${tagPrefix}_secondary_load_btn")
                    ) {
                        Text(
                            text = if (onCreateBlankFileB != null) "New Empty File B" else "Active Mapping",
                            color = TextPrimary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (onCreateBlankFileB != null) {
                    Text(
                        text = "Or use current active mapping in Tools",
                        color = accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clickable(onClick = onLoadActiveMapping)
                            .padding(vertical = 2.dp)
                    )
                }
            } else {
                Text(
                    text = metadata.fileName,
                    color = TextPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val modText = metadata.lastModifiedMillis?.let { " • Modified ${fmt.format(Date(it))}" }.orEmpty()
                Text(
                    text = "${MetaToolsSharedUtils.formatBytes(metadata.fileSizeBytes)} • ${metadata.totalUniversalFlags} flags • ${metadata.totalSubFlags} subflags$modText",
                    color = TextSecondary,
                    fontSize = 11.5.sp
                )
                Text(
                    text = metadata.validationSummary,
                    color = TextTertiary,
                    fontSize = 10.5.sp,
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
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("${tagPrefix}_replace_btn")
                    ) {
                        Icon(Icons.Default.FileOpen, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isFileA) "Replace File A" else "Replace File B", color = TextPrimary, fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = onViewFlags,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("${tagPrefix}_view_flags_btn")
                    ) {
                        Icon(Icons.Default.Visibility, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("View Flags (${metadata.totalUniversalFlags})", color = TextPrimary, fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = onLoadActiveMapping,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Active DB", color = TextSecondary, fontSize = 12.sp)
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
    val toggleState = when {
        flag.subFlags.isEmpty() -> if (isSelected) ToggleableState.On else ToggleableState.Off
        selectedSubFlagIds.size == flag.subFlags.size -> ToggleableState.On
        selectedSubFlagIds.isNotEmpty() -> ToggleableState.Indeterminate
        isSelected -> ToggleableState.On
        else -> ToggleableState.Off
    }
    val borderColor = when {
        toggleState == ToggleableState.On -> AccentGreen
        toggleState == ToggleableState.Indeterminate -> InfoBlue
        flag.isUnknown -> UpdatedOrange.copy(alpha = 0.7f)
        flag.isModified -> InfoBlue.copy(alpha = 0.65f)
        else -> AmoledBorder
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .testTag("transfer_flag_card_${side.name}_${flag.sequenceNumber}"),
        colors = CardDefaults.cardColors(
            containerColor = if (toggleState != ToggleableState.Off) AccentGreenContainer.copy(alpha = 0.35f) else AmoledCard
        ),
        shape = RoundedCornerShape(12.dp)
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
                    colors = CheckboxDefaults.colors(
                        checkedColor = AccentGreen,
                        uncheckedColor = TextTertiary,
                        checkmarkColor = Color.Black
                    ),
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
                                .background(AmoledCardHover)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "Flag #${flag.sequenceNumber}",
                                color = if (isSelected) AccentGreen else TextSecondary,
                                fontSize = 10.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (flag.code.isNotBlank()) {
                            Text(
                                text = flag.code,
                                color = InfoBlue,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (flag.isUnknown) {
                            SmallStatusTag("UNKNOWN", UpdatedOrange)
                        }
                        if (flag.isModified) {
                            SmallStatusTag("EDITED", InfoBlue)
                        }
                        if (flag.isDraft) {
                            SmallStatusTag("DRAFT", UpdatedOrange)
                        }
                        if (isAlreadyInPeer) {
                            SmallStatusTag(if (side == TransferFileSide.FILE_A) "IN B" else "IN A", AccentGreen)
                        }
                    }

                    Text(
                        text = flag.name,
                        color = if (flag.isUnknown) UpdatedOrange else TextPrimary,
                        fontSize = 13.5.sp,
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
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                        if (flag.subFlags.isNotEmpty()) {
                            Text(
                                text = "${flag.enabledSubFlagsCount} ON/${flag.disabledSubFlagsCount} OFF",
                                color = if (flag.disabledSubFlagsCount > 0) UpdatedOrange else AccentGreen,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (selectedSubFlagIds.isNotEmpty()) {
                            Text(
                                text = "${selectedSubFlagIds.size}/${flag.subFlags.size} sel",
                                color = AccentGreen,
                                fontSize = 10.5.sp,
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
                            tint = if (flag.isPinned) AccentGreen else TextTertiary,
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
                            tint = if (flag.isBookmarked) UpdatedOrange else TextTertiary,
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
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_edit_flag_${flag.sequenceNumber}")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, tint = InfoBlue, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Edit", color = TextPrimary, fontSize = 12.sp)
                }

                Button(
                    onClick = onPrimaryTransfer,
                    colors = ButtonDefaults.buttonColors(containerColor = AccentGreen, contentColor = Color.Black),
                    shape = RoundedCornerShape(8.dp),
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
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (onDelete != null) {
                    OutlinedButton(
                        onClick = onDelete,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_delete_file_b_${flag.sequenceNumber}")
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = DangerRed, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Delete", color = DangerRed, fontSize = 12.sp)
                    }
                }

                OutlinedButton(
                    onClick = onToggleExpand,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_expand_flag_${flag.sequenceNumber}")
                ) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (isExpanded) "Collapse subflags" else "Expand subflags",
                        tint = TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Subflags (${flag.subFlags.size})", color = TextSecondary, fontSize = 12.sp)
                }

                OutlinedButton(
                    onClick = onCopyAsJson,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("JSON", color = TextSecondary, fontSize = 11.5.sp)
                }

                OutlinedButton(
                    onClick = onDuplicateDraft,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Draft", color = TextSecondary, fontSize = 11.5.sp)
                }

                if (flag.isModified) {
                    OutlinedButton(
                        onClick = onResetFlag,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Reset", color = UpdatedOrange, fontSize = 11.5.sp)
                    }
                }
            }

            // Expanded Subflags Panel (Lazy-visible only when expanded)
            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(AmoledBackground)
                        .border(1.dp, AmoledBorder, RoundedCornerShape(10.dp))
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
                            color = AccentGreen,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (flag.subFlags.isNotEmpty()) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "All ON",
                                    color = AccentGreen,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clickable { onSetAllSubFlagsEnabledInParent(true) }
                                        .testTag("btn_all_subs_on_${side.name}_${flag.sequenceNumber}")
                                )
                                Text(
                                    text = "All OFF",
                                    color = UpdatedOrange,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clickable { onSetAllSubFlagsEnabledInParent(false) }
                                        .testTag("btn_all_subs_off_${side.name}_${flag.sequenceNumber}")
                                )
                                if (side == TransferFileSide.FILE_A) {
                                    if (selectedSubFlagIds.isNotEmpty()) {
                                        Text(
                                            text = "Copy Sel (${selectedSubFlagIds.size})",
                                            color = AccentGreen,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.clickable(onClick = onCopySelectedSubFlagsInParent)
                                        )
                                    }
                                    Text(
                                        text = "Copy All",
                                        color = InfoBlue,
                                        fontSize = 11.sp,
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
                            color = TextTertiary,
                            fontSize = 11.5.sp
                        )
                    } else {
                        flag.subFlags.forEach { sub ->
                            val subSelected = selectedSubFlagIds.contains(sub.id)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (subSelected) AccentGreenContainer.copy(alpha = 0.4f) else AmoledCard)
                                    .border(
                                        1.dp,
                                        if (subSelected) AccentGreenBorder else AmoledBorder,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Checkbox(
                                    checked = subSelected,
                                    onCheckedChange = { onToggleSubFlagSelect(sub.id) },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = AccentGreen,
                                        uncheckedColor = TextTertiary,
                                        checkmarkColor = Color.Black
                                    ),
                                    modifier = Modifier.testTag("checkbox_subflag_${side.name}_${flag.sequenceNumber}_${sub.number}")
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "#${sub.number}",
                                            color = TextTertiary,
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Monospace
                                        )
                                        if (sub.code.isNotBlank()) {
                                            Text(
                                                text = "Code ${sub.code}",
                                                color = InfoBlue,
                                                fontSize = 10.5.sp,
                                                fontFamily = FontFamily.Monospace
                                            )
                                        }
                                        if (sub.isBooleanValue) {
                                            SmallStatusTag(
                                                label = if (sub.isEnabled) "ON" else "OFF",
                                                accent = if (sub.isEnabled) AccentGreen else DangerRed
                                            )
                                        } else {
                                            SmallStatusTag(
                                                label = sub.rawValueSuffix?.removePrefix(":")?.trim()?.take(18) ?: "VALUE",
                                                accent = InfoBlue
                                            )
                                        }
                                        if (sub.isUnknown) SmallStatusTag("UNKNOWN", UpdatedOrange)
                                        if (sub.isModified) SmallStatusTag("EDITED", InfoBlue)
                                    }
                                    Text(
                                        text = sub.name,
                                        color = if (sub.isUnknown) UpdatedOrange else TextPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                if (sub.isBooleanValue) {
                                    Switch(
                                        checked = sub.isEnabled,
                                        onCheckedChange = { enabledNow -> onToggleSubFlagEnabled(sub.id, enabledNow) },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.Black,
                                            checkedTrackColor = AccentGreen,
                                            uncheckedThumbColor = TextSecondary,
                                            uncheckedTrackColor = AmoledBackground
                                        ),
                                        modifier = Modifier.testTag("switch_subflag_${side.name}_${flag.sequenceNumber}_${sub.number}")
                                    )
                                }
                                IconButton(
                                    onClick = onEdit,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit subflag", tint = TextSecondary, modifier = Modifier.size(16.dp))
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
                                            tint = AccentGreen,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = AmoledBorder)
                    Text(
                        text = "Original entry: ${flag.rawEntryString.take(140)}",
                        color = TextTertiary,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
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
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(accent.copy(alpha = 0.16f))
            .padding(horizontal = 5.dp, vertical = 1.dp)
    ) {
        Text(
            text = label,
            color = accent,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
