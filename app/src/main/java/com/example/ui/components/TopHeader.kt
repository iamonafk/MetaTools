package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.theme.LocalAppUiPreset
import com.example.data.theme.LocalAppUiPresetSpec
import com.example.model.AppBarIconOrder
import com.example.model.AppBarTitleAlign
import com.example.model.AppUiPreset
import com.example.ui.components.preset.PresetThemeDecorations
import com.example.ui.components.preset.nothingDottedBottomBorder
import com.example.ui.theme.LocalMetaTheme

@Composable
fun StickyTopHeader(
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
    showSearchButton: Boolean = true,
    directUnreadCount: Int = 0,
    onDirectClick: () -> Unit = {}
) {
    val theme = LocalMetaTheme.current
    val preset = LocalAppUiPreset.current
    val spec = LocalAppUiPresetSpec.current
    val statusBarPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    if (preset == AppUiPreset.INSTAGRAM) {
        Surface(
            modifier = modifier.fillMaxWidth(),
            color = theme.toolbarBg,
            shadowElevation = 0.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        drawLine(
                            color = theme.border,
                            start = Offset(0f, size.height - 0.5.dp.toPx()),
                            end = Offset(size.width, size.height - 0.5.dp.toPx()),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                    .padding(top = statusBarPadding)
                    .height(56.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.testTag("header_title_text")
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(PresetThemeDecorations.instagramBrandBrush())
                            .padding(2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(theme.toolbarBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_metatools_logo),
                                contentDescription = "MetaTools Logo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(RoundedCornerShape(5.dp))
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "MetaTools",
                        color = theme.textPrimary,
                        fontFamily = theme.fontHeading,
                        fontSize = (19f * theme.effectiveFontScale).coerceIn(16f, 24f).sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    DirectHeaderIconButton(
                        unreadCount = directUnreadCount,
                        onClick = onDirectClick,
                        floatingPill = false,
                        tint = theme.textPrimary
                    )
                    if (showSearchButton) {
                        IconButton(
                            onClick = onSearchClick,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("header_search_button")
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_search),
                                contentDescription = "Search",
                                tint = theme.textPrimary,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onSettingsClick,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("header_settings_button")
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_settings),
                            contentDescription = "Settings",
                            tint = theme.textPrimary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }
        }
        return
    }

    if (preset == AppUiPreset.NOTHING_UI) {
        Surface(
            modifier = modifier.fillMaxWidth(),
            color = theme.toolbarBg,
            shadowElevation = 0.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .nothingDottedBottomBorder(color = theme.border, strokeDp = 1.4f, gapDp = 6f)
                    .padding(top = statusBarPadding)
                    .height(54.dp)
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                if (showSearchButton) {
                    IconButton(
                        onClick = onSearchClick,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .size(48.dp)
                            .testTag("header_search_button")
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_search),
                            contentDescription = "Search",
                            tint = theme.textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .testTag("header_title_text")
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_metatools_logo),
                        contentDescription = "MetaTools Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "METATOOLS",
                        color = theme.textPrimary,
                        fontFamily = theme.fontHeading,
                        fontSize = (15f * theme.effectiveFontScale).coerceIn(13f, 20f).sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.8.sp
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.align(Alignment.CenterEnd)
                ) {
                    DirectHeaderIconButton(
                        unreadCount = directUnreadCount,
                        onClick = onDirectClick,
                        floatingPill = false,
                        tint = theme.textPrimary
                    )
                    IconButton(
                        onClick = onSettingsClick,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("header_settings_button")
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_settings),
                            contentDescription = "Settings",
                            tint = theme.textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
        return
    }

    if (preset == AppUiPreset.FLOATING && spec.floatingTopHeader) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .background(theme.background)
                .padding(top = statusBarPadding + 6.dp, start = 12.dp, end = 12.dp, bottom = 6.dp)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = theme.toolbarBg,
                shadowElevation = 6.dp,
                border = BorderStroke(1.dp, theme.accent.copy(alpha = 0.24f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(start = 6.dp)
                            .testTag("header_title_text")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(theme.accent, theme.secondary)
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_metatools_logo),
                                contentDescription = "MetaTools Logo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(RoundedCornerShape(6.dp))
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "MetaTools",
                            color = theme.textPrimary,
                            fontFamily = theme.fontHeading,
                            fontSize = (18f * theme.effectiveFontScale).coerceIn(15f, 24f).sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.25).sp
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DirectHeaderIconButton(
                            unreadCount = directUnreadCount,
                            onClick = onDirectClick,
                            floatingPill = true,
                            tint = theme.accent
                        )
                        if (showSearchButton) {
                            IconButton(
                                onClick = onSearchClick,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("header_search_button")
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = theme.accent.copy(alpha = 0.14f),
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_search),
                                            contentDescription = "Search",
                                            tint = theme.accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                        IconButton(
                            onClick = onSettingsClick,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("header_settings_button")
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = theme.secondary.copy(alpha = 0.14f),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_settings),
                                        contentDescription = "Settings",
                                        tint = theme.secondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        return
    }

    if (preset == AppUiPreset.NON_FLOATING) {
        Surface(
            modifier = modifier.fillMaxWidth(),
            color = theme.toolbarBg,
            shadowElevation = 0.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        val strokeWidth = 1.dp.toPx()
                        val y = size.height - strokeWidth / 2
                        drawLine(
                            color = theme.border,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = strokeWidth
                        )
                    }
                    .padding(top = statusBarPadding)
                    .height(54.dp)
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                if (showSearchButton) {
                    IconButton(
                        onClick = onSearchClick,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .size(48.dp)
                            .testTag("header_search_button")
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_search),
                            contentDescription = "Search",
                            tint = theme.accent,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .testTag("header_title_text")
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_metatools_logo),
                        contentDescription = "MetaTools Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(5.dp))
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "MetaTools",
                        color = theme.textPrimary,
                        fontFamily = theme.fontHeading,
                        fontSize = (18f * theme.effectiveFontScale).coerceIn(15f, 24f).sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.2).sp
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.align(Alignment.CenterEnd)
                ) {
                    DirectHeaderIconButton(
                        unreadCount = directUnreadCount,
                        onClick = onDirectClick,
                        floatingPill = false,
                        tint = theme.accent
                    )
                    IconButton(
                        onClick = onSettingsClick,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("header_settings_button")
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_settings),
                            contentDescription = "Settings",
                            tint = theme.secondary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }
        }
        return
    }

    // Preset 1 – Original inbuilt MetaTools header (100% preserved)
    val appBar = theme.config.appBar
    val iconCfg = theme.config.icons

    val bg = theme.toolbarBg
    val borderColor = appBar.borderColorOverride?.let { Color(it) } ?: theme.border
    val textColor = appBar.textColorOverride?.let { Color(it) } ?: theme.textPrimary
    val iconColor = appBar.iconColorOverride?.let { Color(it) } ?: theme.iconTint
    val barIconSize = iconCfg.toolbarIconSizeDp.coerceIn(16, 32).dp

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = bg,
        shadowElevation = if (theme.config.accessibility.disableDecorativeShadows) 0.dp else appBar.elevationDp.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    if (appBar.showBorder || appBar.showDivider) {
                        val strokeWidth = 1.dp.toPx()
                        val y = size.height - strokeWidth / 2
                        drawLine(
                            color = borderColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = strokeWidth
                        )
                    }
                }
                .padding(top = statusBarPadding)
                .height(theme.toolbarHeight)
                .padding(horizontal = appBar.horizontalPaddingDp.coerceIn(4, 24).dp),
            contentAlignment = if (appBar.titleAlign == AppBarTitleAlign.CENTER) Alignment.Center else Alignment.CenterStart
        ) {
            if (showSearchButton && appBar.iconOrder == AppBarIconOrder.SEARCH_LEFT_SETTINGS_RIGHT && appBar.showSearchIcon) {
                IconButton(
                    onClick = onSearchClick,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(theme.minTouchTarget)
                        .testTag("header_search_button")
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_search),
                        contentDescription = "Search",
                        tint = iconColor,
                        modifier = Modifier.size(barIconSize)
                    )
                }
            }

            // Title + official logo
            val titleStartPadding = if (showSearchButton && appBar.titleAlign == AppBarTitleAlign.START &&
                appBar.iconOrder == AppBarIconOrder.SEARCH_LEFT_SETTINGS_RIGHT &&
                appBar.showSearchIcon
            ) 52.dp else 8.dp

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .align(if (appBar.titleAlign == AppBarTitleAlign.CENTER) Alignment.Center else Alignment.CenterStart)
                    .padding(start = titleStartPadding)
                    .testTag("header_title_text")
            ) {
                if (appBar.showLogoInTitle) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_metatools_logo),
                        contentDescription = "MetaTools Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(24.dp)
                            .clip(RoundedCornerShape(6.dp))
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = "MetaTools",
                    color = textColor,
                    fontFamily = theme.fontHeading,
                    fontSize = (appBar.titleSizeSp * theme.effectiveFontScale).coerceIn(15f, 28f).sp,
                    fontWeight = FontWeight(appBar.titleWeight.coerceIn(400, 900)),
                    letterSpacing = (-0.3).sp
                )
            }

            // Right actions
            Row(
                modifier = Modifier.align(Alignment.CenterEnd),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DirectHeaderIconButton(
                    unreadCount = directUnreadCount,
                    onClick = onDirectClick,
                    floatingPill = false,
                    tint = iconColor
                )
                if (showSearchButton && appBar.iconOrder == AppBarIconOrder.BOTH_RIGHT_SEARCH_FIRST && appBar.showSearchIcon) {
                    IconButton(
                        onClick = onSearchClick,
                        modifier = Modifier
                            .size(theme.minTouchTarget)
                            .testTag("header_search_button")
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_search),
                            contentDescription = "Search",
                            tint = iconColor,
                            modifier = Modifier.size(barIconSize)
                        )
                    }
                }
                if (appBar.showSettingsIcon) {
                    IconButton(
                        onClick = onSettingsClick,
                        modifier = Modifier
                            .size(theme.minTouchTarget)
                            .testTag("header_settings_button")
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_settings),
                            contentDescription = "Settings",
                            tint = iconColor,
                            modifier = Modifier.size(barIconSize)
                        )
                    }
                }
                if (showSearchButton && appBar.iconOrder == AppBarIconOrder.BOTH_RIGHT_SETTINGS_FIRST && appBar.showSearchIcon) {
                    IconButton(
                        onClick = onSearchClick,
                        modifier = Modifier
                            .size(theme.minTouchTarget)
                            .testTag("header_search_button")
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_search),
                            contentDescription = "Search",
                            tint = iconColor,
                            modifier = Modifier.size(barIconSize)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DirectHeaderIconButton(
    unreadCount: Int,
    onClick: () -> Unit,
    floatingPill: Boolean,
    tint: Color
) {
    val theme = LocalMetaTheme.current
    val iconRes = if (unreadCount > 0) R.drawable.inbox_unread else R.drawable.inbox
    val desc = if (unreadCount > 0) "Direct ($unreadCount unread)" else "Direct messages"

    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(48.dp)
            .testTag("header_direct_button")
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (floatingPill) {
                Surface(
                    shape = CircleShape,
                    color = theme.accent.copy(alpha = 0.14f),
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(id = iconRes),
                            contentDescription = desc,
                            tint = tint,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            } else {
                Icon(
                    painter = painterResource(id = iconRes),
                    contentDescription = desc,
                    tint = tint,
                    modifier = Modifier.size(22.dp)
                )
            }
            if (unreadCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .clip(CircleShape)
                        .background(theme.accent)
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (unreadCount > 99) "99+" else unreadCount.toString(),
                        color = Color.White,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

