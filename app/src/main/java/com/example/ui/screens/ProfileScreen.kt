package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.theme.LocalAppUiPreset
import com.example.data.theme.LocalAppUiPresetSpec
import com.example.model.AppUiPreset
import com.example.ui.components.preset.PresetBrandHeroAccentBar
import com.example.ui.components.preset.PresetSectionLabel
import com.example.ui.components.preset.PresetStatCard
import com.example.ui.components.preset.PresetSurfaceCard
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.MetaToolsViewModel

@Composable
fun ProfileScreen(
    viewModel: MetaToolsViewModel,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    val preset = LocalAppUiPreset.current
    val spec = LocalAppUiPresetSpec.current
    val hasPhoto = !theme.activePhoto.internalFilePath.isNullOrBlank()
    val cardBg = if (hasPhoto) theme.cardContainerColor().copy(alpha = 0.88f) else theme.cardContainerColor()

    if (preset == AppUiPreset.FLOATING || preset == AppUiPreset.NON_FLOATING) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Profile",
                color = theme.textPrimary,
                fontFamily = theme.fontHeading,
                fontSize = theme.headingSize,
                fontWeight = FontWeight.Bold
            )

            PresetSurfaceCard(
                accentBorder = spec.isFloating,
                tonalContainerColor = cardBg,
                modifier = Modifier.testTag("profile_card")
            ) {
                PresetBrandHeroAccentBar()
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(theme.accent, theme.secondary))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_profile),
                            contentDescription = "Profile Avatar",
                            tint = theme.onAccent,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "MetaTools User",
                            color = theme.textPrimary,
                            fontFamily = theme.fontHeading,
                            fontSize = theme.scaledSp(17.5f),
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Local Explorer • ${if (theme.isLightSurface) "Material Light" else "AMOLED Dark"}",
                            color = theme.textSecondary,
                            fontFamily = theme.fontBody,
                            fontSize = theme.scaledSp(12f)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(if (spec.isFloating) 10.dp else 6.dp))
                                .background(theme.accentContainer)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = preset.displayName,
                                color = theme.accent,
                                fontSize = theme.scaledSp(10.5f),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PresetStatCard(
                    label = "App Version",
                    value = "v3.42.76",
                    icon = Icons.Default.Verified,
                    accentColor = theme.accent,
                    modifier = Modifier.weight(1f)
                )
                PresetStatCard(
                    label = "Active Preset",
                    value = preset.shortName,
                    icon = Icons.Default.Layers,
                    accentColor = theme.secondary,
                    subtitle = if (spec.isFloating) "Elevated M3" else "Zero Elevation",
                    modifier = Modifier.weight(1f)
                )
            }

            PresetSectionLabel(title = "About MetaTools")
            PresetSurfaceCard(tonalContainerColor = cardBg) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_metatools_logo),
                        contentDescription = "MetaTools Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(if (spec.isFloating) 10.dp else 6.dp))
                    )
                    Column {
                        Text(
                            text = "MetaTools v3.42.76",
                            color = theme.textPrimary,
                            fontFamily = theme.fontHeading,
                            fontSize = theme.scaledSp(15f),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Instagram MetaConfig Workspace",
                            color = theme.accent,
                            fontSize = theme.scaledSp(11.5f),
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "A modern Android client for analyzing, categorizing, comparing, converting, and managing Instagram MetaConfig flags, universal codes, and sub-flags with full backup tooling.",
                    color = theme.textSecondary,
                    fontFamily = theme.fontBody,
                    fontSize = theme.scaledSp(12.5f),
                    lineHeight = theme.scaledSp(18.5f)
                )
            }

            if (spec.bottomContentExtraPadding > 0.dp) {
                Spacer(modifier = Modifier.height(spec.bottomContentExtraPadding))
            }
        }
        return
    }

    // Preset 1 – Original inbuilt MetaTools Profile layout (100% preserved)
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(
                horizontal = theme.screenHorizontalPadding,
                vertical = theme.screenVerticalPadding
            ),
        verticalArrangement = Arrangement.spacedBy(theme.sectionSpacing)
    ) {
        Text(
            text = "Profile",
            color = theme.textPrimary,
            fontFamily = theme.fontHeading,
            fontSize = theme.headingSize,
            fontWeight = FontWeight.Bold
        )

        // Basic Profile Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(theme.cardRadius))
                .then(
                    if (theme.config.cards.showBorder) {
                        Modifier.border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                    } else Modifier
                )
                .testTag("profile_card"),
            colors = CardDefaults.cardColors(
                containerColor = if (hasPhoto) theme.cardContainerColor().copy(alpha = 0.88f) else theme.cardContainerColor()
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = theme.cardElevation)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(theme.cardPadding),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(theme.accentContainer)
                        .border(1.dp, theme.accent.copy(alpha = 0.5f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_profile),
                        contentDescription = "Profile Avatar",
                        tint = theme.accent,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column {
                    Text(
                        text = "MetaTools User",
                        color = theme.textPrimary,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(16f),
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Local Explorer Profile • Theme: ${theme.config.themeName}",
                        color = theme.textSecondary,
                        fontFamily = theme.fontBody,
                        fontSize = theme.scaledSp(12f)
                    )
                }
            }
        }

        // App Information Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(theme.cardRadius))
                .then(
                    if (theme.config.cards.showBorder) {
                        Modifier.border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                    } else Modifier
                ),
            colors = CardDefaults.cardColors(
                containerColor = if (hasPhoto) theme.cardContainerColor().copy(alpha = 0.88f) else theme.cardContainerColor()
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = theme.cardElevation)
        ) {
            Column(modifier = Modifier.padding(theme.cardPadding)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = theme.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "ABOUT METATOOLS",
                        color = theme.textTertiary,
                        fontFamily = theme.fontCategoryHeader,
                        fontSize = theme.scaledSp(11f),
                        fontWeight = FontWeight.Bold,
                        letterSpacing = theme.letterSpacing
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_metatools_logo),
                        contentDescription = "MetaTools Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "MetaTools v3.42.76",
                        color = theme.textPrimary,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(14f),
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "A modern AMOLED Android client for analyzing, categorizing, and searching Instagram MetaConfig flags, universal codes, and sub-flags.",
                    color = theme.textSecondary,
                    fontFamily = theme.fontBody,
                    fontSize = theme.scaledSp(12.5f),
                    lineHeight = theme.scaledSp(18f)
                )
            }
        }
    }
}
