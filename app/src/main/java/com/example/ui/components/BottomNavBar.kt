package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.getValue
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
import com.example.data.theme.LocalAppUiPreset
import com.example.data.theme.LocalAppUiPresetSpec
import com.example.model.AppUiPreset
import com.example.model.NavIndicatorShape
import com.example.ui.components.preset.PresetThemeDecorations
import com.example.ui.components.preset.nothingDottedTopBorder
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.AppTab

@Composable
fun StickyBottomNavBar(
    selectedTab: AppTab,
    onTabSelected: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    val preset = LocalAppUiPreset.current
    val spec = LocalAppUiPresetSpec.current
    val navBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    if (preset == AppUiPreset.INSTAGRAM) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .background(theme.background)
                .padding(
                    start = 14.dp,
                    end = 14.dp,
                    top = 6.dp,
                    bottom = navBarPadding + 10.dp
                )
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(spec.navCornerRadius),
                color = theme.navigationBg,
                shadowElevation = if (theme.config.accessibility.disableDecorativeShadows) 0.dp else spec.barElevation,
                border = BorderStroke(1.dp, PresetThemeDecorations.instagramSubtleBorderBrush(0.50f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(62.dp)
                        .padding(horizontal = 8.dp)
                        .selectableGroup(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val items = listOf(
                        Triple("Home", R.drawable.ic_home, AppTab.HOME to "nav_tab_home"),
                        Triple("Flags", R.drawable.ic_flags, AppTab.FLAGS to "nav_tab_flags"),
                        Triple("Tools", R.drawable.ic_tools, AppTab.TOOLS to "nav_tab_tools"),
                        Triple("Profile", R.drawable.ic_profile, AppTab.PROFILE to "nav_tab_profile")
                    )
                    items.forEach { (label, iconRes, pair) ->
                        val (tab, tag) = pair
                        val isSelected = selectedTab == tab
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .testTag(tag)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { onTabSelected(tab) }
                                .padding(vertical = 5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 42.dp, height = 28.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .then(
                                        if (isSelected) {
                                            Modifier.background(PresetThemeDecorations.instagramHorizontalBrush())
                                        } else {
                                            Modifier
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                AnimatedNavTabIcon(
                                    tab = tab,
                                    iconRes = iconRes,
                                    contentDescription = label,
                                    tint = if (isSelected) Color.White else theme.unselectedItem,
                                    isSelected = isSelected,
                                    iconSize = 19.dp
                                )
                            }
                            Text(
                                text = label,
                                color = if (isSelected) theme.textPrimary else theme.unselectedItem,
                                fontFamily = theme.fontNav,
                                fontSize = (10.5f * theme.effectiveFontScale).coerceIn(9f, 13f).sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                    }
                }
            }
        }
        return
    }

    if (preset == AppUiPreset.TWITTER_FLOATING) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .background(theme.background)
                .padding(
                    start = 14.dp,
                    end = 14.dp,
                    top = 6.dp,
                    bottom = navBarPadding + 10.dp
                )
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(spec.navCornerRadius),
                color = theme.navigationBg,
                shadowElevation = if (theme.config.accessibility.disableDecorativeShadows) 0.dp else spec.barElevation,
                border = BorderStroke(1.dp, theme.accent.copy(alpha = 0.28f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(62.dp)
                        .padding(horizontal = 8.dp)
                        .selectableGroup(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FloatingNavCapsuleItem(
                        tab = AppTab.HOME,
                        label = "Home",
                        iconRes = R.drawable.ic_home,
                        isSelected = selectedTab == AppTab.HOME,
                        onClick = { onTabSelected(AppTab.HOME) },
                        testTag = "nav_tab_home",
                        modifier = Modifier.weight(1f)
                    )
                    FloatingNavCapsuleItem(
                        tab = AppTab.FLAGS,
                        label = "Flags",
                        iconRes = R.drawable.ic_flags,
                        isSelected = selectedTab == AppTab.FLAGS,
                        onClick = { onTabSelected(AppTab.FLAGS) },
                        testTag = "nav_tab_flags",
                        modifier = Modifier.weight(1f)
                    )
                    FloatingNavCapsuleItem(
                        tab = AppTab.TOOLS,
                        label = "Tools",
                        iconRes = R.drawable.ic_tools,
                        isSelected = selectedTab == AppTab.TOOLS,
                        onClick = { onTabSelected(AppTab.TOOLS) },
                        testTag = "nav_tab_tools",
                        modifier = Modifier.weight(1f)
                    )
                    FloatingNavCapsuleItem(
                        tab = AppTab.PROFILE,
                        label = "Profile",
                        iconRes = R.drawable.ic_profile,
                        isSelected = selectedTab == AppTab.PROFILE,
                        onClick = { onTabSelected(AppTab.PROFILE) },
                        testTag = "nav_tab_profile",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        return
    }

    if (preset == AppUiPreset.TWITTER_NON_FLOATING) {
        Surface(
            modifier = modifier.fillMaxWidth(),
            color = theme.navigationBg,
            shadowElevation = 0.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        drawLine(
                            color = theme.border,
                            start = Offset(0f, 0f),
                            end = Offset(size.width, 0f),
                            strokeWidth = 0.8.dp.toPx()
                        )
                    }
                    .padding(bottom = navBarPadding)
                    .height(58.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectableGroup(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FlatAnchoredNavItem(
                        tab = AppTab.HOME,
                        label = "Home",
                        iconRes = R.drawable.ic_home,
                        isSelected = selectedTab == AppTab.HOME,
                        onClick = { onTabSelected(AppTab.HOME) },
                        testTag = "nav_tab_home",
                        modifier = Modifier.weight(1f)
                    )
                    FlatAnchoredNavItem(
                        tab = AppTab.FLAGS,
                        label = "Flags",
                        iconRes = R.drawable.ic_flags,
                        isSelected = selectedTab == AppTab.FLAGS,
                        onClick = { onTabSelected(AppTab.FLAGS) },
                        testTag = "nav_tab_flags",
                        modifier = Modifier.weight(1f)
                    )
                    FlatAnchoredNavItem(
                        tab = AppTab.TOOLS,
                        label = "Tools",
                        iconRes = R.drawable.ic_tools,
                        isSelected = selectedTab == AppTab.TOOLS,
                        onClick = { onTabSelected(AppTab.TOOLS) },
                        testTag = "nav_tab_tools",
                        modifier = Modifier.weight(1f)
                    )
                    FlatAnchoredNavItem(
                        tab = AppTab.PROFILE,
                        label = "Profile",
                        iconRes = R.drawable.ic_profile,
                        isSelected = selectedTab == AppTab.PROFILE,
                        onClick = { onTabSelected(AppTab.PROFILE) },
                        testTag = "nav_tab_profile",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        return
    }

    if (preset == AppUiPreset.NOTHING_UI) {
        Surface(
            modifier = modifier.fillMaxWidth(),
            color = theme.navigationBg,
            shadowElevation = 0.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .nothingDottedTopBorder(color = theme.border, strokeDp = 1.4f, gapDp = 6f)
                    .padding(bottom = navBarPadding)
                    .height(58.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectableGroup(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val items = listOf(
                        Triple("HOME", R.drawable.ic_home, AppTab.HOME to "nav_tab_home"),
                        Triple("FLAGS", R.drawable.ic_flags, AppTab.FLAGS to "nav_tab_flags"),
                        Triple("TOOLS", R.drawable.ic_tools, AppTab.TOOLS to "nav_tab_tools"),
                        Triple("PROFILE", R.drawable.ic_profile, AppTab.PROFILE to "nav_tab_profile")
                    )
                    items.forEach { (label, iconRes, pair) ->
                        val (tab, tag) = pair
                        val isSelected = selectedTab == tab
                        val tint = if (isSelected) theme.textPrimary else theme.unselectedItem
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .testTag(tag)
                                .heightIn(min = 48.dp)
                                .clickable { onTabSelected(tab) }
                                .padding(vertical = 5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            AnimatedNavTabIcon(
                                tab = tab,
                                iconRes = iconRes,
                                contentDescription = label,
                                tint = tint,
                                isSelected = isSelected,
                                iconSize = 20.dp
                            )
                            Text(
                                text = label,
                                color = tint,
                                fontFamily = theme.fontNav,
                                fontSize = (9.5f * theme.effectiveFontScale).coerceIn(8.5f, 12f).sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                letterSpacing = 0.8.sp,
                                maxLines = 1,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(4.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) theme.textPrimary else Color.Transparent)
                            )
                        }
                    }
                }
            }
        }
        return
    }

    if (preset == AppUiPreset.FLOATING && spec.floatingBottomNav) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .background(theme.background)
                .padding(
                    start = 14.dp,
                    end = 14.dp,
                    top = 6.dp,
                    bottom = navBarPadding + 10.dp
                )
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(spec.navCornerRadius),
                color = theme.navigationBg,
                shadowElevation = spec.barElevation,
                border = BorderStroke(1.dp, theme.accent.copy(alpha = 0.24f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(62.dp)
                        .padding(horizontal = 8.dp)
                        .selectableGroup(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FloatingNavCapsuleItem(
                        tab = AppTab.HOME,
                        label = "Home",
                        iconRes = R.drawable.ic_home,
                        isSelected = selectedTab == AppTab.HOME,
                        onClick = { onTabSelected(AppTab.HOME) },
                        testTag = "nav_tab_home",
                        modifier = Modifier.weight(1f)
                    )
                    FloatingNavCapsuleItem(
                        tab = AppTab.FLAGS,
                        label = "Flags",
                        iconRes = R.drawable.ic_flags,
                        isSelected = selectedTab == AppTab.FLAGS,
                        onClick = { onTabSelected(AppTab.FLAGS) },
                        testTag = "nav_tab_flags",
                        modifier = Modifier.weight(1f)
                    )
                    FloatingNavCapsuleItem(
                        tab = AppTab.TOOLS,
                        label = "Tools",
                        iconRes = R.drawable.ic_tools,
                        isSelected = selectedTab == AppTab.TOOLS,
                        onClick = { onTabSelected(AppTab.TOOLS) },
                        testTag = "nav_tab_tools",
                        modifier = Modifier.weight(1f)
                    )
                    FloatingNavCapsuleItem(
                        tab = AppTab.PROFILE,
                        label = "Profile",
                        iconRes = R.drawable.ic_profile,
                        isSelected = selectedTab == AppTab.PROFILE,
                        onClick = { onTabSelected(AppTab.PROFILE) },
                        testTag = "nav_tab_profile",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        return
    }

    if (preset == AppUiPreset.NON_FLOATING) {
        Surface(
            modifier = modifier.fillMaxWidth(),
            color = theme.navigationBg,
            shadowElevation = 0.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        val strokeWidth = 1.dp.toPx()
                        drawLine(
                            color = theme.border,
                            start = Offset(0f, 0f),
                            end = Offset(size.width, 0f),
                            strokeWidth = strokeWidth
                        )
                    }
                    .padding(bottom = navBarPadding)
                    .height(58.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectableGroup(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FlatAnchoredNavItem(
                        tab = AppTab.HOME,
                        label = "Home",
                        iconRes = R.drawable.ic_home,
                        isSelected = selectedTab == AppTab.HOME,
                        onClick = { onTabSelected(AppTab.HOME) },
                        testTag = "nav_tab_home",
                        modifier = Modifier.weight(1f)
                    )
                    FlatAnchoredNavItem(
                        tab = AppTab.FLAGS,
                        label = "Flags",
                        iconRes = R.drawable.ic_flags,
                        isSelected = selectedTab == AppTab.FLAGS,
                        onClick = { onTabSelected(AppTab.FLAGS) },
                        testTag = "nav_tab_flags",
                        modifier = Modifier.weight(1f)
                    )
                    FlatAnchoredNavItem(
                        tab = AppTab.TOOLS,
                        label = "Tools",
                        iconRes = R.drawable.ic_tools,
                        isSelected = selectedTab == AppTab.TOOLS,
                        onClick = { onTabSelected(AppTab.TOOLS) },
                        testTag = "nav_tab_tools",
                        modifier = Modifier.weight(1f)
                    )
                    FlatAnchoredNavItem(
                        tab = AppTab.PROFILE,
                        label = "Profile",
                        iconRes = R.drawable.ic_profile,
                        isSelected = selectedTab == AppTab.PROFILE,
                        onClick = { onTabSelected(AppTab.PROFILE) },
                        testTag = "nav_tab_profile",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        return
    }

    // Preset 1 – Original inbuilt MetaTools bottom nav bar (with animated tab selection icons)
    val navCfg = theme.config.bottomNav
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
                    tab = AppTab.HOME,
                    label = "Home",
                    iconRes = R.drawable.ic_home,
                    isSelected = selectedTab == AppTab.HOME,
                    onClick = { onTabSelected(AppTab.HOME) },
                    testTag = "nav_tab_home"
                )

                NavBarItem(
                    tab = AppTab.FLAGS,
                    label = "Flags",
                    iconRes = R.drawable.ic_flags,
                    isSelected = selectedTab == AppTab.FLAGS,
                    onClick = { onTabSelected(AppTab.FLAGS) },
                    testTag = "nav_tab_flags"
                )

                NavBarItem(
                    tab = AppTab.TOOLS,
                    label = "Tools",
                    iconRes = R.drawable.ic_tools,
                    isSelected = selectedTab == AppTab.TOOLS,
                    onClick = { onTabSelected(AppTab.TOOLS) },
                    testTag = "nav_tab_tools"
                )

                NavBarItem(
                    tab = AppTab.PROFILE,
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
private fun FloatingNavCapsuleItem(
    tab: AppTab,
    label: String,
    iconRes: Int,
    isSelected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    val pillBg by animateColorAsState(
        targetValue = if (isSelected) theme.accent.copy(alpha = 0.18f) else Color.Transparent,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "floating_nav_bg"
    )
    val contentTint by animateColorAsState(
        targetValue = if (isSelected) theme.accent else theme.unselectedItem,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "floating_nav_tint"
    )

    Column(
        modifier = modifier
            .testTag(testTag)
            .heightIn(min = 48.dp)
            .padding(horizontal = 3.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(pillBg)
            .clickable(onClick = onClick)
            .padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AnimatedNavTabIcon(
            tab = tab,
            iconRes = iconRes,
            contentDescription = label,
            tint = contentTint,
            isSelected = isSelected,
            iconSize = 21.dp
        )
        Text(
            text = label,
            color = contentTint,
            fontFamily = theme.fontNav,
            fontSize = (10.5f * theme.effectiveFontScale).coerceIn(9f, 13f).sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

@Composable
private fun FlatAnchoredNavItem(
    tab: AppTab,
    label: String,
    iconRes: Int,
    isSelected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    val tint = if (isSelected) theme.accent else theme.unselectedItem

    Box(
        modifier = modifier
            .testTag(testTag)
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (isSelected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .width(28.dp)
                    .height(2.5.dp)
                    .background(theme.accent)
            )
        }
        Column(
            modifier = Modifier.padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            AnimatedNavTabIcon(
                tab = tab,
                iconRes = iconRes,
                contentDescription = label,
                tint = tint,
                isSelected = isSelected,
                iconSize = 21.dp
            )
            Text(
                text = label,
                color = tint,
                fontFamily = theme.fontNav,
                fontSize = (10.5f * theme.effectiveFontScale).coerceIn(9f, 13f).sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

@Composable
private fun NavBarItem(
    tab: AppTab,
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
            AnimatedNavTabIcon(
                tab = tab,
                iconRes = iconRes,
                contentDescription = label,
                tint = iconTint,
                isSelected = isSelected,
                iconSize = navCfg.iconSizeDp.coerceIn(16, 32).dp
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
