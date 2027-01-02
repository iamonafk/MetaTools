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
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.theme.LocalAppUiPresetSpec
import com.example.data.ui.LocalUiGovernance
import com.example.model.FlagCategory
import com.example.model.SubFlag
import com.example.model.UniversalFlag
import com.example.ui.components.telegram.SolarCategoryIconMapper
import com.example.ui.icons.SolarIcon
import com.example.ui.theme.LocalMetaTheme

@Composable
fun CategoryCard(
    category: FlagCategory,
    isExpanded: Boolean,
    flags: List<UniversalFlag>?,
    expandedFlagCodes: Set<String>,
    onToggleCategory: () -> Unit,
    onToggleFlag: (String) -> Unit,
    onCopyUniversalName: (UniversalFlag) -> Unit,
    onCopyUniversalCode: (UniversalFlag) -> Unit,
    onCopySubFlagName: (SubFlag) -> Unit,
    onCopySubFlagCode: (SubFlag) -> Unit,
    onShareFlag: (UniversalFlag) -> Unit,
    onShareSubFlag: (SubFlag) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    val spec = LocalAppUiPresetSpec.current
    val cardsCfg = theme.config.cards
    val applyCardStyle = cardsCfg.applyToCategoryCards
    val cardColor = if (applyCardStyle) theme.cardContainerColor() else theme.card
    val cardRadius = if (applyCardStyle) theme.cardRadius else 12.dp
    val shadowElev = if (spec.isFloating && !theme.config.accessibility.disableDecorativeShadows) {
        (spec.cardElevation - 1.dp).coerceAtLeast(2.dp)
    } else 0.dp
    val rotationState by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        label = "chevron_rotation"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("category_card_${category.id}"),
        shape = RoundedCornerShape(cardRadius),
        color = cardColor,
        shadowElevation = shadowElev,
        border = if (!applyCardStyle || cardsCfg.showBorder) {
            androidx.compose.foundation.BorderStroke(theme.cardBorderWidth, theme.border)
        } else null
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
        // Main row header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleCategory)
                .padding(horizontal = theme.cardPadding, vertical = if (cardsCfg.compactDensity) 10.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val showIcons = LocalUiGovernance.current.showCategoryIcons
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f, fill = false)
            ) {
                if (showIcons) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(theme.accent.copy(alpha = 0.13f)),
                        contentAlignment = Alignment.Center
                    ) {
                        SolarIcon(
                            icon = SolarCategoryIconMapper.forFlagCategory(category.name),
                            contentDescription = null,
                            tint = theme.accent,
                            size = 17.dp
                        )
                    }
                }
                Text(
                    text = category.name,
                    color = theme.textPrimary,
                    fontFamily = theme.fontCategoryHeader,
                    fontSize = theme.scaledSp(15f),
                    fontWeight = if (category.isAllFlagsSpecial || theme.config.fonts.boldCategoryHeaders) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("category_title_${category.id}")
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Right side: Compact count badge + chevron
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(theme.background.copy(alpha = 0.78f))
                        .border(1.dp, theme.border, RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${category.flagCount}",
                        color = theme.accent,
                        fontFamily = theme.fontFlagCode,
                        fontSize = theme.scaledSp(12f),
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.3.sp,
                        modifier = Modifier.testTag("category_count_${category.id}")
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = if (isExpanded) "Collapse category" else "Expand category",
                    tint = theme.textSecondary,
                    modifier = Modifier
                        .size(20.dp)
                        .rotate(rotationState)
                )
            }
        }

        // Expanded content: flags list
        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                if (flags == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = theme.progressActive,
                            modifier = Modifier.size(28.dp),
                            strokeWidth = 2.5.dp
                        )
                    }
                } else if (flags.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No flags available in this category",
                            color = theme.textTertiary,
                            fontFamily = theme.fontBody,
                            fontSize = theme.scaledSp(13f)
                        )
                    }
                } else {
                    // For performance, display the list of flags
                    flags.forEach { flag ->
                        FlagCard(
                            flag = flag,
                            isExpanded = expandedFlagCodes.contains(flag.code),
                            onToggleExpand = { onToggleFlag(flag.code) },
                            onCopyUniversalName = { onCopyUniversalName(flag) },
                            onCopyUniversalCode = { onCopyUniversalCode(flag) },
                            onCopySubFlagName = onCopySubFlagName,
                            onCopySubFlagCode = onCopySubFlagCode,
                            onShareFlag = { onShareFlag(flag) },
                            onShareSubFlag = onShareSubFlag,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
fun CategoryHeaderCard(
    category: FlagCategory,
    isExpanded: Boolean,
    isLoadingFlags: Boolean,
    isEmptyAfterLoad: Boolean,
    onToggleCategory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    val spec = LocalAppUiPresetSpec.current
    val cardsCfg = theme.config.cards
    val applyCardStyle = cardsCfg.applyToCategoryCards
    val cardColor = if (applyCardStyle) theme.cardContainerColor() else theme.card
    val cardRadius = if (applyCardStyle) theme.cardRadius else 12.dp
    val shadowElev = if (spec.isFloating && !theme.config.accessibility.disableDecorativeShadows) {
        (spec.cardElevation - 1.dp).coerceAtLeast(2.dp)
    } else 0.dp
    val rotationState by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        label = "chevron_rotation_header"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("category_card_${category.id}"),
        shape = RoundedCornerShape(cardRadius),
        color = cardColor,
        shadowElevation = shadowElev,
        border = if (!applyCardStyle || cardsCfg.showBorder) {
            androidx.compose.foundation.BorderStroke(theme.cardBorderWidth, theme.border)
        } else null
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleCategory)
                .padding(horizontal = theme.cardPadding, vertical = if (cardsCfg.compactDensity) 10.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val showIcons = LocalUiGovernance.current.showCategoryIcons
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f, fill = false)
            ) {
                if (showIcons) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(theme.accent.copy(alpha = 0.13f)),
                        contentAlignment = Alignment.Center
                    ) {
                        SolarIcon(
                            icon = SolarCategoryIconMapper.forFlagCategory(category.name),
                            contentDescription = null,
                            tint = theme.accent,
                            size = 17.dp
                        )
                    }
                }
                Text(
                    text = category.name,
                    color = theme.textPrimary,
                    fontFamily = theme.fontCategoryHeader,
                    fontSize = theme.scaledSp(15f),
                    fontWeight = if (category.isAllFlagsSpecial || theme.config.fonts.boldCategoryHeaders) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("category_title_${category.id}")
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(theme.background.copy(alpha = 0.78f))
                        .border(1.dp, theme.border, RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${category.flagCount}",
                        color = theme.accent,
                        fontFamily = theme.fontFlagCode,
                        fontSize = theme.scaledSp(12f),
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.3.sp,
                        modifier = Modifier.testTag("category_count_${category.id}")
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = if (isExpanded) "Collapse category" else "Expand category",
                    tint = theme.textSecondary,
                    modifier = Modifier
                        .size(20.dp)
                        .rotate(rotationState)
                )
            }
        }

        if (isExpanded && (isLoadingFlags || isEmptyAfterLoad)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isLoadingFlags) {
                    CircularProgressIndicator(
                        color = theme.progressActive,
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.5.dp
                    )
                } else {
                    Text(
                        text = "No flags available in this category",
                        color = theme.textTertiary,
                        fontFamily = theme.fontBody,
                        fontSize = theme.scaledSp(13f)
                    )
                }
            }
        }
        }
    }
}

