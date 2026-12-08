package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.AppTab
import com.example.viewmodel.MetaToolsViewModel

@Composable
fun HomeScreen(
    viewModel: MetaToolsViewModel,
    modifier: Modifier = Modifier
) {
    val mappingSource by viewModel.mappingSource.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()
    val theme = LocalMetaTheme.current
    val hasPhoto = !theme.activePhoto.internalFilePath.isNullOrBlank()
    val cardColor = if (hasPhoto) theme.cardContainerColor().copy(alpha = 0.88f) else theme.cardContainerColor()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(
                horizontal = theme.screenHorizontalPadding,
                vertical = theme.screenVerticalPadding
            ),
        verticalArrangement = Arrangement.spacedBy(theme.sectionSpacing)
    ) {
        // Welcome Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(theme.cardRadius))
                .background(cardColor)
                .then(
                    if (theme.config.cards.showBorder) {
                        Modifier.border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                    } else Modifier
                )
                .padding(theme.cardPadding)
                .testTag("home_welcome_card")
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_metatools_logo),
                        contentDescription = "MetaTools Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "MetaTools",
                            color = theme.textPrimary,
                            fontFamily = theme.fontHeading,
                            fontSize = theme.headingSize,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "MetaConfig Flag Explorer",
                            color = theme.accent,
                            fontFamily = theme.fontBody,
                            fontSize = theme.scaledSp(12f),
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Welcome to MetaTools. Explore, categorize, search, copy, and share Instagram MetaConfig flags with individual codes and sub-flags in a clean AMOLED workspace.",
                    color = theme.textSecondary,
                    fontFamily = theme.fontBody,
                    fontSize = theme.bodySize,
                    lineHeight = theme.scaledSp(19f)
                )
            }
        }

        // Active Mapping Summary Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(theme.cardRadius))
                .then(
                    if (theme.config.cards.showBorder) {
                        Modifier.border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                    } else Modifier
                )
                .testTag("home_status_card"),
            colors = CardDefaults.cardColors(containerColor = cardColor),
            elevation = CardDefaults.cardElevation(defaultElevation = theme.cardElevation)
        ) {
            Column(modifier = Modifier.padding(theme.cardPadding)) {
                Text(
                    text = "ACTIVE MAPPING SOURCE",
                    color = theme.textTertiary,
                    fontFamily = theme.fontCategoryHeader,
                    fontSize = theme.scaledSp(11f),
                    fontWeight = FontWeight.Bold,
                    letterSpacing = theme.letterSpacing
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = mappingSource?.name ?: "Askxtylishh.json",
                            color = theme.textPrimary,
                            fontFamily = theme.fontHeading,
                            fontSize = theme.scaledSp(16f),
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (mappingSource?.isCustom == true) "User-Selected Custom File" else "Default Built-In Asset",
                            color = theme.textSecondary,
                            fontFamily = theme.fontBody,
                            fontSize = theme.scaledSp(12f)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(theme.accentContainer)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "${mappingSource?.totalFlags ?: 0} Flags",
                            color = theme.accent,
                            fontFamily = theme.fontButton,
                            fontSize = theme.scaledSp(12f),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Quick Navigation to Flags Tab
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(theme.cardRadius))
                .background(cardColor)
                .then(
                    if (theme.config.cards.showBorder) {
                        Modifier.border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                    } else Modifier
                )
                .clickable { viewModel.selectTab(AppTab.FLAGS) }
                .padding(theme.cardPadding)
                .testTag("home_go_to_flags"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_flags),
                    contentDescription = null,
                    tint = theme.accent,
                    modifier = Modifier.size(theme.config.icons.globalSizeDp.coerceIn(18, 30).dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Open Flags Explorer",
                        color = theme.textPrimary,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(14.5f),
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Browse 66 categories and universal flags",
                        color = theme.textSecondary,
                        fontFamily = theme.fontBody,
                        fontSize = theme.scaledSp(12f)
                    )
                }
            }

            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = theme.textTertiary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
