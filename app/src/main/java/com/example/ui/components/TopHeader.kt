package com.example.ui.components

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AppBarIconOrder
import com.example.model.AppBarTitleAlign
import com.example.ui.theme.LocalMetaTheme

@Composable
fun StickyTopHeader(
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    val appBar = theme.config.appBar
    val iconCfg = theme.config.icons
    val statusBarPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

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
            if (appBar.iconOrder == AppBarIconOrder.SEARCH_LEFT_SETTINGS_RIGHT && appBar.showSearchIcon) {
                IconButton(
                    onClick = onSearchClick,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(theme.minTouchTarget)
                        .testTag("header_search_button")
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_search),
                        contentDescription = "Search MetaConfig",
                        tint = iconColor,
                        modifier = Modifier.size(barIconSize)
                    )
                }
            }

            // Title + official logo
            val titleStartPadding = if (appBar.titleAlign == AppBarTitleAlign.START &&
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
                if (appBar.iconOrder == AppBarIconOrder.BOTH_RIGHT_SEARCH_FIRST && appBar.showSearchIcon) {
                    IconButton(
                        onClick = onSearchClick,
                        modifier = Modifier
                            .size(theme.minTouchTarget)
                            .testTag("header_search_button")
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_search),
                            contentDescription = "Search MetaConfig",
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
                if (appBar.iconOrder == AppBarIconOrder.BOTH_RIGHT_SETTINGS_FIRST && appBar.showSearchIcon) {
                    IconButton(
                        onClick = onSearchClick,
                        modifier = Modifier
                            .size(theme.minTouchTarget)
                            .testTag("header_search_button")
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_search),
                            contentDescription = "Search MetaConfig",
                            tint = iconColor,
                            modifier = Modifier.size(barIconSize)
                        )
                    }
                }
            }
        }
    }
}
