package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Divider
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.theme.LocalAppUiPresetSpec
import com.example.model.SubFlag
import com.example.model.UniversalFlag
import com.example.ui.theme.LocalMetaTheme

@Composable
fun FlagCard(
    flag: UniversalFlag,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onCopyUniversalName: () -> Unit,
    onCopyUniversalCode: () -> Unit,
    onCopySubFlagName: (SubFlag) -> Unit,
    onCopySubFlagCode: (SubFlag) -> Unit,
    onShareFlag: () -> Unit,
    onShareSubFlag: (SubFlag) -> Unit,
    modifier: Modifier = Modifier,
    highlightedSubFlag: SubFlag? = null
) {
    val theme = LocalMetaTheme.current
    val spec = LocalAppUiPresetSpec.current
    val cardsCfg = theme.config.cards
    val applyFlagCard = cardsCfg.applyToFlagCards
    val cardRadius = if (applyFlagCard) theme.cardRadius else 10.dp
    val actionIconSize = theme.config.icons.flagActionIconSizeDp.coerceIn(14, 24).dp
    val shadowElev = if (spec.isFloating && !theme.config.accessibility.disableDecorativeShadows) {
        (spec.cardElevation - 2.dp).coerceAtLeast(1.dp)
    } else 0.dp
    val rotationState by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        label = "flag_chevron_rotation"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("flag_card_${flag.code}"),
        shape = RoundedCornerShape(cardRadius),
        color = if (spec.usesPurpleIndigoBrand) theme.cardContainerColor() else theme.background.copy(alpha = 0.88f),
        shadowElevation = shadowElev,
        border = if (!applyFlagCard || cardsCfg.showBorder) {
            androidx.compose.foundation.BorderStroke(theme.cardBorderWidth, theme.border)
        } else null
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
        // Flag Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            // Top Row: Code Badge + Sub-flags count + Share & Expand Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Universal Flag Code Badge (clickable to copy code)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(theme.accentContainer)
                        .border(1.dp, theme.accent.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                        .clickable(onClick = onCopyUniversalCode)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("copy_code_badge_${flag.code}")
                ) {
                    Text(
                        text = "CODE ",
                        color = theme.textTertiary,
                        fontSize = theme.scaledSp(10f),
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = flag.code,
                        color = theme.accent,
                        fontSize = theme.scaledSp(12f),
                        fontWeight = FontWeight.Bold,
                        fontFamily = theme.fontFlagCode
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Copy universal code",
                        tint = theme.accent,
                        modifier = Modifier.size(12.dp)
                    )
                }

                // Sub-flags count pill + Share & Expand button
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (flag.subFlags.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(theme.cardHover)
                                .border(1.dp, theme.border, RoundedCornerShape(12.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "${flag.subFlags.size} sub-flag${if (flag.subFlags.size > 1) "s" else ""}",
                                color = theme.textSecondary,
                                fontFamily = theme.fontBody,
                                fontSize = theme.scaledSp(11f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    IconButton(
                        onClick = onShareFlag,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Share Flag",
                            tint = theme.textSecondary,
                            modifier = Modifier.size(actionIconSize)
                        )
                    }

                    if (flag.subFlags.isNotEmpty()) {
                        IconButton(
                            onClick = onToggleExpand,
                            modifier = Modifier.size(36.dp)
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

            Spacer(modifier = Modifier.height(8.dp))

            // Universal Flag Name (Tap anywhere on name chip to copy universal name)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(theme.cardHover)
                    .border(1.dp, theme.border, RoundedCornerShape(6.dp))
                    .clickable(onClick = onCopyUniversalName)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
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
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Copy universal name",
                        tint = theme.textTertiary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Copy",
                        color = theme.textTertiary,
                        fontSize = theme.scaledSp(11f)
                    )
                }
            }
        }

        // Sub-flags section
        AnimatedVisibility(
            visible = isExpanded && flag.subFlags.isNotEmpty(),
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(theme.cardContainerColor())
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                HorizontalDivider(color = theme.divider, thickness = 1.dp)
                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "ASSOCIATED SUB-FLAGS (${flag.subFlags.size})",
                    color = theme.textTertiary,
                    fontFamily = theme.fontCategoryHeader,
                    fontSize = theme.scaledSp(10f),
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                )

                flag.subFlags.forEach { subFlag ->
                    val isHighlighted = highlightedSubFlag?.name == subFlag.name &&
                            highlightedSubFlag.code == subFlag.code

                    SubFlagRow(
                        subFlag = subFlag,
                        isHighlighted = isHighlighted,
                        onCopyName = { onCopySubFlagName(subFlag) },
                        onCopyCode = { onCopySubFlagCode(subFlag) },
                        onShare = { onShareSubFlag(subFlag) }
                    )
                }
            }
        }
        }
    }
}

@Composable
fun SubFlagRow(
    subFlag: SubFlag,
    isHighlighted: Boolean,
    onCopyName: () -> Unit,
    onCopyCode: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    val borderColor = if (isHighlighted) theme.accent else theme.border
    val backgroundColor = if (isHighlighted) theme.accentContainer.copy(alpha = 0.5f) else theme.background.copy(alpha = 0.85f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(backgroundColor)
            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Code Badge (Clickable to copy code)
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(theme.card)
                .border(1.dp, if (isHighlighted) theme.accent else theme.borderHighlight, RoundedCornerShape(4.dp))
                .clickable(onClick = onCopyCode)
                .padding(horizontal = 6.dp, vertical = 3.dp)
                .testTag("copy_sub_code_${subFlag.code}"),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = subFlag.code,
                    color = theme.accent,
                    fontSize = theme.scaledSp(11f),
                    fontWeight = FontWeight.Bold,
                    fontFamily = theme.fontFlagCode
                )
                Spacer(modifier = Modifier.width(3.dp))
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = "Copy code",
                    tint = theme.textTertiary,
                    modifier = Modifier.size(10.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Sub-flag name (Clickable to copy name)
        Row(
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onCopyName)
                .padding(horizontal = 4.dp, vertical = 2.dp)
                .testTag("copy_sub_name_${subFlag.name}"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = subFlag.name,
                color = if (isHighlighted) theme.accent else theme.textPrimary,
                fontSize = theme.scaledSp(12f),
                fontFamily = theme.fontFlagName,
                fontWeight = if (isHighlighted) FontWeight.Bold else FontWeight.Normal,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Default.ContentCopy,
                contentDescription = "Copy sub-flag name",
                tint = theme.textTertiary,
                modifier = Modifier.size(12.dp)
            )
        }

        // Share button
        IconButton(
            onClick = onShare,
            modifier = Modifier.size(28.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Share,
                contentDescription = "Share sub-flag",
                tint = theme.textSecondary,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}
