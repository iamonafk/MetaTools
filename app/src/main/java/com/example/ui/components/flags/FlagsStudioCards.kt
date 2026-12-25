package com.example.ui.components.flags

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.*
import com.example.ui.theme.LocalMetaTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FlagsStudioCard(
    runtimeView: UniversalFlagRuntimeView,
    preferences: FlagsStudioPreferences,
    isExpanded: Boolean,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    selectedSubKeys: Set<String>,
    favoriteSubKeys: Set<String>,
    onToggleExpand: () -> Unit,
    onToggleSelect: () -> Unit,
    onToggleSubSelect: (String) -> Unit,
    onEnableUniversal: () -> Unit,
    onDisableUniversal: () -> Unit,
    onResetUniversal: () -> Unit,
    onToggleFavorite: () -> Unit,
    onTogglePin: () -> Unit,
    onInspect: () -> Unit,
    onToggleSubBoolean: (SubFlagRuntimeState) -> Unit,
    onEditSubValue: (SubFlagRuntimeState) -> Unit,
    onResetSub: (SubFlagRuntimeState) -> Unit,
    onToggleFavoriteSub: (SubFlagRuntimeState) -> Unit,
    onCopyUniversalName: () -> Unit,
    onCopyUniversalCode: () -> Unit,
    onCopySubName: (SubFlagRuntimeState) -> Unit,
    onCopySubCode: (SubFlagRuntimeState) -> Unit,
    onShareFlag: () -> Unit,
    onShareSubFlag: (SubFlagRuntimeState) -> Unit,
    modifier: Modifier = Modifier,
    showCategoryPill: Boolean = false
) {
    val theme = LocalMetaTheme.current
    val cardsCfg = theme.config.cards
    val applyFlagCard = cardsCfg.applyToFlagCards
    val cardRadius = if (applyFlagCard) theme.cardRadius else 10.dp
    val flag = runtimeView.flag
    val densityPad = when (preferences.cardDensity) {
        FlagCardDensity.COMPACT -> 8.dp
        FlagCardDensity.COMFORTABLE -> 12.dp
        FlagCardDensity.DETAILED -> 14.dp
    }

    val rotationState by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        label = "studio_flag_chevron"
    )

    val statusColor = when (runtimeView.derivedStatus) {
        UniversalFlagDerivedStatus.ALL_ENABLED -> theme.successColor
        UniversalFlagDerivedStatus.PARTIAL_ENABLED -> theme.warningColor
        UniversalFlagDerivedStatus.ALL_DISABLED -> theme.textSecondary
        UniversalFlagDerivedStatus.NON_BOOLEAN_ONLY -> theme.infoColor
        UniversalFlagDerivedStatus.INVALID -> theme.errorColor
        UniversalFlagDerivedStatus.UNSET -> theme.textTertiary
    }

    val borderCol = when {
        isSelected -> theme.accent
        runtimeView.invalidCount > 0 -> theme.errorColor.copy(alpha = 0.7f)
        runtimeView.isModified -> theme.updatedColor.copy(alpha = 0.65f)
        else -> theme.border
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(cardRadius))
            .background(theme.cardContainerColor())
            .then(
                if (!applyFlagCard || cardsCfg.showBorder || isSelected) {
                    Modifier.border(
                        width = if (isSelected) 1.5.dp else theme.cardBorderWidth,
                        color = borderCol,
                        shape = RoundedCornerShape(cardRadius)
                    )
                } else Modifier
            )
            .testTag("flag_card_${flag.code}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(densityPad)
        ) {
            // Row 1: Checkbox (if selecting) + Code badge + Status pills + Expand/Inspect
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (isSelectionMode) {
                        Checkbox(
                            checked = isSelected,
                            onCheckedChange = { onToggleSelect() },
                            colors = theme.checkboxColors(),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(34.dp)
                                .testTag("select_flag_${flag.code}")
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }

                    // Universal Flag Code Badge (tap copies raw code)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(theme.accentContainer)
                            .border(1.dp, theme.accent.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                            .clickable(onClick = onCopyUniversalCode)
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                            .testTag("copy_code_badge_${flag.code}")
                    ) {
                        Text(
                            text = flag.code,
                            color = theme.accent,
                            fontSize = theme.scaledSp(11.5f),
                            fontWeight = FontWeight.Bold,
                            fontFamily = theme.fontFlagCode,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copy universal code",
                            tint = theme.accent,
                            modifier = Modifier.size(11.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    // Derived Status Pill
                    StatusPill(
                        text = runtimeView.derivedStatus.label,
                        color = statusColor,
                        modifier = Modifier.testTag("status_badge_${flag.code}")
                    )

                    if (runtimeView.hasBackupSourceBadge) {
                        Spacer(modifier = Modifier.width(4.dp))
                        StatusPill(
                            text = "BACKUP",
                            color = theme.infoColor,
                            modifier = Modifier.testTag("backup_badge_u_${flag.code}")
                        )
                    }

                    if (runtimeView.isPinned) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = "Pinned",
                            tint = theme.accent,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(34.dp)
                            .testTag("fav_btn_${flag.code}")
                    ) {
                        Icon(
                            imageVector = if (runtimeView.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                            contentDescription = if (runtimeView.isFavorite) "Remove favorite" else "Add favorite",
                            tint = if (runtimeView.isFavorite) theme.warningColor else theme.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = onInspect,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(34.dp)
                            .testTag("inspect_btn_${flag.code}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "Inspect flag",
                            tint = theme.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    if (runtimeView.subFlags.isNotEmpty()) {
                        IconButton(
                            onClick = onToggleExpand,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(34.dp)
                                .testTag("expand_btn_${flag.code}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = if (isExpanded) "Collapse sub-flags" else "Expand sub-flags",
                                tint = theme.textPrimary,
                                modifier = Modifier
                                    .size(20.dp)
                                    .rotate(rotationState)
                            )
                        }
                    }
                }
            }

            // Metadata Badges Row (Modified, New, Removed, Updated, Invalid, Sub-count, Category)
            if (preferences.showMetadataBadges) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showCategoryPill) {
                        StatusPill(text = runtimeView.effectiveCategory, color = theme.textSecondary)
                    }
                    StatusPill(
                        text = "${runtimeView.subFlags.size}/${runtimeView.totalSubFlagCount} subs",
                        color = theme.textSecondary
                    )
                    if (runtimeView.modifiedCount > 0) {
                        StatusPill(text = "MODIFIED (${runtimeView.modifiedCount})", color = theme.updatedColor)
                    }
                    if (runtimeView.isModifiedAfterBackupImport && runtimeView.hasBackupSourceBadge) {
                        StatusPill(
                            text = "EDITED POST-BACKUP",
                            color = theme.updatedColor,
                            modifier = Modifier.testTag("backup_edited_u_${flag.code}")
                        )
                    }
                    if (!runtimeView.backupSessionName.isNullOrBlank()) {
                        StatusPill(text = runtimeView.backupSessionName, color = theme.infoColor)
                    }
                    if (runtimeView.isNewFromCompare) {
                        StatusPill(text = "NEW", color = theme.successColor)
                    }
                    if (runtimeView.isUpdatedFromCompare) {
                        StatusPill(text = "UPDATED", color = theme.infoColor)
                    }
                    if (runtimeView.isRemovedFromCompare) {
                        StatusPill(text = "REMOVED", color = theme.errorColor)
                    }
                    if (runtimeView.invalidCount > 0) {
                        StatusPill(text = "INVALID (${runtimeView.invalidCount})", color = theme.errorColor)
                    }
                    if (runtimeView.isUnknown) {
                        StatusPill(text = "UNKNOWN", color = theme.warningColor)
                    }
                    if (!runtimeView.favoriteLabel.isNullOrBlank()) {
                        StatusPill(text = runtimeView.favoriteLabel, color = theme.accent)
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Universal Flag Name Box + Independent Universal ON/OFF Switch
            val canToggleUniversal = runtimeView.subFlags.any { it.isBooleanSupported } || runtimeView.enabledCount > 0
            val universalChecked = runtimeView.derivedStatus == UniversalFlagDerivedStatus.ALL_ENABLED ||
                runtimeView.derivedStatus == UniversalFlagDerivedStatus.PARTIAL_ENABLED ||
                runtimeView.enabledCount > 0
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(theme.cardHover)
                        .border(1.dp, theme.border, RoundedCornerShape(6.dp))
                        .clickable(onClick = onCopyUniversalName)
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                        .testTag("copy_name_box_${flag.code}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = flag.name,
                        color = theme.textPrimary,
                        fontSize = theme.scaledSp(13.5f),
                        fontFamily = theme.fontFlagName,
                        fontWeight = FontWeight.Medium,
                        maxLines = if (preferences.cardDensity == FlagCardDensity.COMPACT) 1 else 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Copy universal name",
                        tint = theme.textTertiary,
                        modifier = Modifier.size(14.dp)
                    )
                }

                if (canToggleUniversal) {
                    Switch(
                        checked = universalChecked,
                        onCheckedChange = { wantEnabled ->
                            if (wantEnabled) onEnableUniversal() else onDisableUniversal()
                        },
                        colors = theme.switchColors(),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .padding(start = 8.dp)
                            .testTag("switch_universal_${flag.code}")
                    )
                }
            }

            // Detailed Metadata: notes & timestamps
            if (preferences.cardDensity == FlagCardDensity.DETAILED) {
                if (!runtimeView.favoriteNote.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Note: ${runtimeView.favoriteNote}",
                        color = theme.textSecondary,
                        fontFamily = theme.fontBody,
                        fontSize = theme.scaledSp(11f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (preferences.showTimestamps && runtimeView.lastModifiedAt != null) {
                    val ts = SimpleDateFormat("MMM dd, HH:mm", Locale.US).format(Date(runtimeView.lastModifiedAt))
                    Text(
                        text = "Last edited $ts (${runtimeView.totalModificationCount}x): ${runtimeView.lastModifiedSummary ?: ""}",
                        color = theme.textTertiary,
                        fontFamily = theme.fontBody,
                        fontSize = theme.scaledSp(10.5f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Quick Actions Row
            if (preferences.cardDensity != FlagCardDensity.COMPACT || isExpanded) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QuickStudioChip(
                        label = "Enable",
                        color = theme.successColor,
                        onClick = onEnableUniversal,
                        testTag = "enable_universal_${flag.code}"
                    )
                    QuickStudioChip(
                        label = "Disable",
                        color = theme.textSecondary,
                        onClick = onDisableUniversal,
                        testTag = "disable_universal_${flag.code}"
                    )
                    if (runtimeView.isModified) {
                        QuickStudioChip(
                            label = "Reset",
                            color = theme.warningColor,
                            onClick = onResetUniversal,
                            testTag = "reset_universal_${flag.code}"
                        )
                    }
                    QuickStudioChip(
                        label = if (runtimeView.isPinned) "Unpin" else "Pin",
                        color = if (runtimeView.isPinned) theme.accent else theme.textSecondary,
                        onClick = onTogglePin,
                        testTag = "pin_universal_${flag.code}"
                    )
                    QuickStudioChip(
                        label = "Share",
                        color = theme.accent,
                        onClick = onShareFlag,
                        testTag = "share_universal_${flag.code}"
                    )
                }
            }
        }

        // Sub-Flags Disclosure Section
        AnimatedVisibility(
            visible = isExpanded && runtimeView.subFlags.isNotEmpty(),
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(theme.background.copy(alpha = 0.55f))
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                HorizontalDivider(color = theme.divider, thickness = 1.dp)
                Spacer(modifier = Modifier.height(6.dp))

                val headerText = if (runtimeView.matchedSubCodes.isNotEmpty() && runtimeView.subFlags.size < runtimeView.totalSubFlagCount) {
                    "MATCHING SUB-FLAGS (${runtimeView.subFlags.size} OF ${runtimeView.totalSubFlagCount})"
                } else {
                    "SUB-FLAGS (${runtimeView.subFlags.size})"
                }
                Text(
                    text = headerText,
                    color = theme.textTertiary,
                    fontFamily = theme.fontCategoryHeader,
                    fontSize = theme.scaledSp(10f),
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                )

                runtimeView.subFlags.forEach { sf ->
                    val subKey = "${flag.code}::${sf.subCode}"
                    StudioSubFlagRow(
                        subState = sf,
                        showSubCode = preferences.showSubFlagCodes,
                        isHighlighted = runtimeView.matchedSubCodes.contains(sf.subCode),
                        isSelectionMode = isSelectionMode,
                        isSelected = selectedSubKeys.contains(subKey),
                        isFavorite = favoriteSubKeys.contains(subKey),
                        onToggleSelect = { onToggleSubSelect(sf.subCode) },
                        onToggleBoolean = { onToggleSubBoolean(sf) },
                        onEditValue = { onEditSubValue(sf) },
                        onResetSub = { onResetSub(sf) },
                        onToggleFavoriteSub = { onToggleFavoriteSub(sf) },
                        onCopyName = { onCopySubName(sf) },
                        onCopyCode = { onCopySubCode(sf) },
                        onShare = { onShareSubFlag(sf) }
                    )
                }
            }
        }
    }
}

@Composable
fun StudioSubFlagRow(
    subState: SubFlagRuntimeState,
    showSubCode: Boolean,
    isHighlighted: Boolean,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    isFavorite: Boolean,
    onToggleSelect: () -> Unit,
    onToggleBoolean: () -> Unit,
    onEditValue: () -> Unit,
    onResetSub: () -> Unit,
    onToggleFavoriteSub: () -> Unit,
    onCopyName: () -> Unit,
    onCopyCode: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    val borderCol = when {
        subState.validationSeverity == StudioValidationSeverity.ERROR -> theme.errorColor
        isHighlighted -> theme.accent
        subState.isModified -> theme.updatedColor.copy(alpha = 0.7f)
        else -> theme.border
    }
    val bgCol = when {
        isHighlighted -> theme.accentContainer.copy(alpha = 0.35f)
        subState.isModified -> theme.updatedContainer
        else -> theme.cardContainerColor()
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bgCol)
            .border(1.dp, borderCol, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag("subflag_row_${subState.parentCode}_${subState.subCode}")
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
                if (isSelectionMode) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = { onToggleSelect() },
                        colors = theme.checkboxColors(),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                if (showSubCode) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(theme.background.copy(alpha = 0.7f))
                            .border(1.dp, theme.border, RoundedCornerShape(4.dp))
                            .clickable(onClick = onCopyCode)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                            .testTag("copy_sub_code_${subState.subCode}")
                    ) {
                        Text(
                            text = subState.subCode,
                            color = theme.accent,
                            fontSize = theme.scaledSp(10.5f),
                            fontWeight = FontWeight.Bold,
                            fontFamily = theme.fontFlagCode
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }
                StatusPill(
                    text = subState.effectiveType.shortTag,
                    color = when (subState.effectiveType) {
                        StudioParamDataType.BOOLEAN -> if (subState.isEnabledOrNull == true) theme.successColor else theme.textSecondary
                        StudioParamDataType.JSON -> theme.infoColor
                        StudioParamDataType.NULL, StudioParamDataType.UNSET -> theme.textTertiary
                        else -> theme.accent
                    }
                )
                if (subState.hasBackupSourceBadge) {
                    Spacer(modifier = Modifier.width(4.dp))
                    StatusPill(
                        text = "BACKUP",
                        color = theme.infoColor,
                        modifier = Modifier.testTag("backup_badge_sub_${subState.parentCode}_${subState.subCode}")
                    )
                }
                if (subState.isModified) {
                    Spacer(modifier = Modifier.width(4.dp))
                    StatusPill(text = "MOD", color = theme.updatedColor)
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onToggleFavoriteSub,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(26.dp)
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = "Favorite sub-flag",
                        tint = if (isFavorite) theme.warningColor else theme.textTertiary,
                        modifier = Modifier.size(14.dp)
                    )
                }
                if (subState.isModified) {
                    IconButton(
                        onClick = onResetSub,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(26.dp)
                            .testTag("reset_sub_${subState.parentCode}_${subState.subCode}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = "Reset sub-flag",
                            tint = theme.warningColor,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onEditValue,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(26.dp)
                        .testTag("edit_sub_${subState.parentCode}_${subState.subCode}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit sub-flag value",
                        tint = theme.accent,
                        modifier = Modifier.size(14.dp)
                    )
                }
                IconButton(
                    onClick = onShare,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(26.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Share sub-flag",
                        tint = theme.textSecondary,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onCopyName)
                    .testTag("copy_sub_name_${subState.subName}")
            ) {
                Text(
                    text = subState.subName,
                    color = if (isHighlighted) theme.accent else theme.textPrimary,
                    fontFamily = theme.fontFlagName,
                    fontSize = theme.scaledSp(12f),
                    fontWeight = if (isHighlighted) FontWeight.Bold else FontWeight.Medium
                )
                val valText = subState.effectiveValue?.displayValue ?: "Unset (not overridden)"
                Text(
                    text = if (subState.isModified && subState.originalValue != null) {
                        "Value: $valText (was ${subState.originalValue.displayValue})"
                    } else {
                        "Value: $valText"
                    },
                    color = theme.textSecondary,
                    fontFamily = theme.fontFlagCode,
                    fontSize = theme.scaledSp(11f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (subState.isBooleanSupported) {
                Switch(
                    checked = subState.isEnabledOrNull == true,
                    onCheckedChange = { onToggleBoolean() },
                    colors = theme.switchColors(),
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .testTag("switch_sub_${subState.parentCode}_${subState.subCode}")
                )
            } else {
                Box(
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(theme.cardHover)
                        .border(1.dp, theme.border, RoundedCornerShape(6.dp))
                        .clickable(onClick = onEditValue)
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "Edit ${subState.effectiveType.shortTag}",
                        color = theme.accent,
                        fontFamily = theme.fontButton,
                        fontSize = theme.scaledSp(10.5f),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun CategoryActionsRow(
    categoryName: String,
    onEnableCategory: () -> Unit,
    onDisableCategory: () -> Unit,
    onResetCategory: () -> Unit,
    onSelectCategory: () -> Unit,
    onFavoriteCategory: () -> Unit,
    onExportCategory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        QuickStudioChip("Enable Category", theme.successColor, onEnableCategory, "cat_enable_$categoryName")
        QuickStudioChip("Disable Category", theme.textSecondary, onDisableCategory, "cat_disable_$categoryName")
        QuickStudioChip("Reset Category", theme.warningColor, onResetCategory, "cat_reset_$categoryName")
        QuickStudioChip("Select All", theme.accent, onSelectCategory, "cat_select_$categoryName")
        QuickStudioChip("Favorite All", theme.warningColor, onFavoriteCategory, "cat_fav_$categoryName")
        QuickStudioChip("Export", theme.infoColor, onExportCategory, "cat_export_$categoryName")
    }
}

@Composable
fun StatusPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(color.copy(alpha = 0.14f))
            .border(0.7.dp, color.copy(alpha = 0.45f), RoundedCornerShape(5.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            color = color,
            fontFamily = theme.fontButton,
            fontSize = theme.scaledSp(10f),
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
fun QuickStudioChip(
    label: String,
    color: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val theme = LocalMetaTheme.current
    val spec = com.example.data.theme.LocalAppUiPresetSpec.current
    val chipRadius = if (spec.isFloating) 16.dp else 6.dp
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(chipRadius))
            .background(color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(chipRadius))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            color = color,
            fontFamily = theme.fontButton,
            fontSize = theme.scaledSp(11f),
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false
        )
    }
}
