package com.example.ui.screens.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ui.UiPreferencesRepository
import com.example.model.MetaThemeVariant
import com.example.ui.components.telegram.TelegramGroupedContainer
import com.example.ui.components.telegram.TelegramNavigationRow
import com.example.ui.components.telegram.TelegramSectionHeader
import com.example.ui.icons.SolarBoldIcons
import com.example.ui.icons.SolarIcon
import com.example.ui.theme.LocalMetaTheme

@Composable
fun ThemeVariantsScreen(
    onBack: () -> Unit,
    onOpenFullStudio: () -> Unit,
    onOpenUiPresets: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    val gov by UiPreferencesRepository.state.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SettingsSubHeader(
            title = "Themes",
            subtitle = "Choose one of MetaTools' three primary theme variants",
            onBack = onBack,
            backTestTag = "theme_variants_back_button"
        )

        TelegramSectionHeader("PRIMARY THEME VARIANTS")

        MetaThemeVariant.entries.forEach { variant ->
            val isSelected = gov.themeVariant == variant
            ThemeVariantPreviewCard(
                variant = variant,
                selected = isSelected,
                onClick = {
                    UiPreferencesRepository.selectThemeVariant(variant, context, syncEngine = true)
                }
            )
        }

        Spacer(Modifier.height(4.dp))
        TelegramSectionHeader("ADVANCED CUSTOMIZATION")
        TelegramGroupedContainer {
            TelegramNavigationRow(
                title = "Themes & Appearance Studio",
                subtitle = "Fine-tune colors, fonts, borders & 500+ options",
                icon = SolarBoldIcons.Palette,
                onClick = onOpenFullStudio,
                showDivider = true,
                testTag = "theme_variants_open_studio"
            )
            TelegramNavigationRow(
                title = "App UI Presets",
                subtitle = "Explore MetaTools' additional branded UI presets",
                icon = SolarBoldIcons.Layers,
                onClick = onOpenUiPresets,
                testTag = "theme_variants_open_presets"
            )
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ThemeVariantPreviewCard(
    variant: MetaThemeVariant,
    selected: Boolean,
    onClick: () -> Unit
) {
    val theme = LocalMetaTheme.current
    val bg = Color(variant.bgHex)
    val card = Color(variant.cardHex)
    val divider = Color(variant.dividerHex)
    val accent = Color(variant.accentHex)
    val textPri = Color(variant.primaryTextHex)
    val textSec = Color(variant.secondaryTextHex)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("theme_variant_${variant.id}"),
        shape = RoundedCornerShape(16.dp),
        color = theme.cardContainerColor(),
        border = BorderStroke(
            width = if (selected) 1.6.dp else 0.7.dp,
            color = if (selected) theme.accent else theme.border
        ),
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    val icon = when (variant) {
                        MetaThemeVariant.DEFAULT_DARK -> SolarBoldIcons.Moon
                        MetaThemeVariant.LIGHT -> SolarBoldIcons.Sun
                        MetaThemeVariant.AMOLED -> SolarBoldIcons.Sparkle
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        SolarIcon(icon, null, accent, 18.dp)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = variant.displayName,
                                color = theme.textPrimary,
                                fontFamily = theme.fontHeading,
                                fontSize = theme.scaledSp(15f),
                                fontWeight = FontWeight.SemiBold
                            )
                            if (variant == MetaThemeVariant.DEFAULT_DARK) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(theme.accent.copy(alpha = 0.15f))
                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = "DEFAULT",
                                        color = theme.accent,
                                        fontSize = theme.scaledSp(9f),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        Text(
                            text = variant.shortDescription,
                            color = theme.textSecondary,
                            fontSize = theme.scaledSp(11.5f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(if (selected) theme.accent else Color.Transparent)
                        .border(1.5.dp, if (selected) theme.accent else theme.border, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) {
                        SolarIcon(
                            icon = SolarBoldIcons.Check,
                            contentDescription = "Selected",
                            tint = if (variant.isLight && theme.isLightSurface) Color.White else Color.Black,
                            size = 15.dp
                        )
                    }
                }
            }

            // Crisp miniature Telegram-style surface preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(bg)
                    .border(0.6.dp, divider, RoundedCornerShape(12.dp))
                    .padding(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = card,
                    border = BorderStroke(0.5.dp, divider),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(accent)
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.52f)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(textPri.copy(alpha = 0.88f))
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.32f)
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(textSec.copy(alpha = 0.65f))
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(width = 22.dp, height = 11.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(accent.copy(alpha = 0.25f)),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(end = 2.dp)
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(accent)
                                )
                            }
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 34.dp),
                            thickness = 0.5.dp,
                            color = divider
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(textSec.copy(alpha = 0.28f))
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.42f)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(textPri.copy(alpha = 0.72f))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SettingsSubHeader(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    backTestTag: String
) {
    val theme = LocalMetaTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag(backTestTag)
        ) {
            SolarIcon(
                icon = SolarBoldIcons.ArrowLeft,
                contentDescription = "Back",
                tint = theme.textPrimary,
                size = 22.dp
            )
        }
        Spacer(Modifier.width(4.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = theme.textPrimary,
                fontFamily = theme.fontHeading,
                fontSize = theme.headingSize,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = theme.textSecondary,
                    fontSize = theme.scaledSp(12f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
