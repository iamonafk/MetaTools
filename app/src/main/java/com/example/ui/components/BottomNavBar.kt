package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.NavIndicatorShape
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.AppTab

@Composable
fun StickyBottomNavBar(
    selectedTab: AppTab,
    onTabSelected: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    val navCfg = theme.config.bottomNav
    val navBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val borderColor = navCfg.borderColorOverride?.let { Color(it) } ?: theme.border

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = theme.navigationBg,
        shadowElevation = if (theme.config.accessibility.disableDecorativeShadows) 0.dp else navCfg.elevationDp.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    if (navCfg.showTopBorder) {
                        val strokeWidth = 1.dp.toPx()
                        drawLine(
                            color = borderColor,
                            start = Offset(0f, 0f),
                            end = Offset(size.width, 0f),
                            strokeWidth = strokeWidth
                        )
                    }
                }
                .padding(bottom = navBarPadding)
                .height(theme.bottomNavHeight)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup(),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                NavBarItem(
                    label = "Home",
                    iconRes = R.drawable.ic_home,
                    isSelected = selectedTab == AppTab.HOME,
                    onClick = { onTabSelected(AppTab.HOME) },
                    testTag = "nav_tab_home"
                )

                NavBarItem(
                    label = "Flags",
                    iconRes = R.drawable.ic_flags,
                    isSelected = selectedTab == AppTab.FLAGS,
                    onClick = { onTabSelected(AppTab.FLAGS) },
                    testTag = "nav_tab_flags"
                )

                NavBarItem(
                    label = "Tools",
                    iconRes = R.drawable.ic_tools,
                    isSelected = selectedTab == AppTab.TOOLS,
                    onClick = { onTabSelected(AppTab.TOOLS) },
                    testTag = "nav_tab_tools"
                )

                NavBarItem(
                    label = "Profile",
                    iconRes = R.drawable.ic_profile,
                    isSelected = selectedTab == AppTab.PROFILE,
                    onClick = { onTabSelected(AppTab.PROFILE) },
                    testTag = "nav_tab_profile"
                )
            }
        }
    }
}

@Composable
private fun NavBarItem(
    label: String,
    iconRes: Int,
    isSelected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    val navCfg = theme.config.bottomNav
    val interactionSource = remember { MutableInteractionSource() }

    val activeIconTint = navCfg.activeIconColorOverride?.let { Color(it) } ?: theme.selectedItem
    val inactiveIconTint = navCfg.inactiveIconColorOverride?.let { Color(it) } ?: theme.unselectedItem
    val activeLabelTint = navCfg.activeLabelColorOverride?.let { Color(it) } ?: theme.selectedItem
    val inactiveLabelTint = navCfg.inactiveLabelColorOverride?.let { Color(it) } ?: theme.unselectedItem

    val iconTint = if (isSelected) activeIconTint else inactiveIconTint
    val labelTint = if (isSelected) activeLabelTint else inactiveLabelTint
    val fontWeight = if (isSelected && navCfg.boldSelectedLabel) FontWeight.SemiBold else FontWeight.Normal

    val selectedBg = when {
        isSelected && navCfg.selectedBgColorOverride != null -> Color(navCfg.selectedBgColorOverride)
        isSelected && navCfg.showActiveIndicator && navCfg.indicatorShape in setOf(NavIndicatorShape.PILL, NavIndicatorShape.ROUNDED_RECT) ->
            (navCfg.indicatorColorOverride?.let { Color(it) } ?: theme.accent).copy(alpha = 0.16f)
        else -> Color.Transparent
    }

    val shape = when (navCfg.indicatorShape) {
        NavIndicatorShape.ROUNDED_RECT -> RoundedCornerShape(10.dp)
        else -> RoundedCornerShape(18.dp)
    }

    val itemRipple = if (theme.config.animations.rippleEffectEnabled) {
        ripple(bounded = false, radius = 24.dp)
    } else null

    Column(
        modifier = modifier
            .testTag(testTag)
            .clip(shape)
            .background(selectedBg)
            .clickable(
                interactionSource = interactionSource,
                indication = itemRipple,
                onClick = onClick
            )
            .padding(
                horizontal = navCfg.itemHorizontalPaddingDp.coerceIn(6, 24).dp,
                vertical = 4.dp
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (navCfg.showIcons) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = label,
                tint = iconTint,
                modifier = Modifier.size(navCfg.iconSizeDp.coerceIn(16, 32).dp)
            )
        }
        if (navCfg.showLabels) {
            Text(
                text = label,
                color = labelTint,
                fontFamily = theme.fontNav,
                fontSize = (navCfg.labelSizeSp * theme.effectiveFontScale).coerceIn(9f, 16f).sp,
                fontWeight = fontWeight,
                letterSpacing = 0.2.sp,
                maxLines = 1,
                modifier = Modifier.padding(top = navCfg.iconLabelSpacingDp.coerceIn(0, 8).dp)
            )
        }
        if (isSelected && navCfg.showActiveIndicator && navCfg.indicatorShape == NavIndicatorShape.UNDERLINE) {
            Box(
                modifier = Modifier
                    .padding(top = 2.dp)
                    .width(20.dp)
                    .height(2.dp)
                    .clip(CircleShape)
                    .background(navCfg.indicatorColorOverride?.let { Color(it) } ?: theme.accent)
            )
        } else if (isSelected && navCfg.showActiveIndicator && navCfg.indicatorShape == NavIndicatorShape.DOT) {
            Box(
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(navCfg.indicatorColorOverride?.let { Color(it) } ?: theme.accent)
            )
        }
    }
}
