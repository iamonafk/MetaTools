package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.theme.LocalAppUiPreset
import com.example.data.theme.LocalAppUiPresetSpec
import com.example.model.AppUiPreset
import com.example.ui.components.preset.PresetActionRow
import com.example.ui.components.preset.PresetBrandHeroAccentBar
import com.example.ui.components.preset.PresetSectionLabel
import com.example.ui.components.preset.PresetStatCard
import com.example.ui.components.preset.PresetSurfaceCard
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.ActiveToolTab
import com.example.viewmodel.AppTab
import com.example.viewmodel.DevOptionsViewModel
import com.example.viewmodel.MetaToolsViewModel
import kotlin.math.hypot

@Composable
fun HomeScreen(
    viewModel: MetaToolsViewModel,
    devOptionsViewModel: DevOptionsViewModel? = null,
    modifier: Modifier = Modifier
) {
    val mappingSource by viewModel.mappingSource.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()
    val theme = LocalMetaTheme.current
    val preset = LocalAppUiPreset.current
    val spec = LocalAppUiPresetSpec.current
    val haptics = LocalHapticFeedback.current
    val hasPhoto = !theme.activePhoto.internalFilePath.isNullOrBlank()
    val cardColor = if (hasPhoto) theme.cardContainerColor().copy(alpha = 0.88f) else theme.cardContainerColor()

    val devConfig = devOptionsViewModel?.config?.collectAsStateWithLifecycle()?.value
    val longPressEnabled = devOptionsViewModel != null && devOptionsViewModel.isHomeLongPressEnabled()
    val longPressDurationMs = devOptionsViewModel?.longPressDurationMs()?.toLong() ?: 650L
    val showQuickPin = devConfig != null && devOptionsViewModel.showQuickAccessPin()

    val stealthLongPressModifier = if (longPressEnabled) {
        Modifier.pointerInput(longPressEnabled, longPressDurationMs) {
            val touchSlop = viewConfiguration.touchSlop
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val startPos = down.position
                var triggered = false
                try {
                    val result = withTimeoutOrNull(longPressDurationMs) {
                        while (true) {
                            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            val dx = change.position.x - startPos.x
                            val dy = change.position.y - startPos.y
                            if (hypot(dx, dy) > touchSlop) break
                        }
                        false
                    }
                    if (result == null) {
                        triggered = true
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        devOptionsViewModel?.openDeveloperOptions()
                    }
                } finally {
                    if (triggered) {
                        waitForUpOrCancellation(pass = PointerEventPass.Initial)
                    }
                }
            }
        }
    } else Modifier

    if (preset == AppUiPreset.FLOATING || preset == AppUiPreset.NON_FLOATING) {
        val totalFlags = mappingSource?.totalFlags ?: 0
        val totalSubFlags = mappingSource?.totalSubFlags ?: 0
        val totalCategories = categories.size

        Column(
            modifier = modifier
                .fillMaxSize()
                .then(stealthLongPressModifier)
                .verticalScroll(scrollState)
                .padding(
                    horizontal = 16.dp,
                    vertical = 12.dp
                ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Branding Hero Card
            PresetSurfaceCard(
                accentBorder = spec.isFloating,
                tonalContainerColor = cardColor,
                modifier = Modifier.testTag("home_welcome_card")
            ) {
                PresetBrandHeroAccentBar()
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(if (spec.isFloating) 16.dp else 10.dp))
                            .background(Brush.linearGradient(listOf(theme.accent, theme.secondary))),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_metatools_logo),
                            contentDescription = "MetaTools Logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(if (spec.isFloating) 10.dp else 6.dp))
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "MetaTools",
                            color = theme.textPrimary,
                            fontFamily = theme.fontHeading,
                            fontSize = theme.scaledSp(20f),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "v3.42.76 • ${preset.shortName} Workspace",
                            color = theme.accent,
                            fontFamily = theme.fontBody,
                            fontSize = theme.scaledSp(12f),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Explore, categorize, analyze, compare, and back up Instagram MetaConfig flags with precision in a unified workspace.",
                    color = theme.textSecondary,
                    fontFamily = theme.fontBody,
                    fontSize = theme.scaledSp(13f),
                    lineHeight = theme.scaledSp(19f)
                )
            }

            // Active Mapping Summary Card
            PresetSectionLabel(title = "Active Mapping")
            PresetSurfaceCard(
                tonalContainerColor = cardColor,
                modifier = Modifier.testTag("home_status_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(if (spec.isFloating) 12.dp else 8.dp))
                            .background(theme.secondary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Layers,
                            contentDescription = null,
                            tint = theme.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = mappingSource?.name ?: "Askxtylishh.json",
                            color = theme.textPrimary,
                            fontFamily = theme.fontHeading,
                            fontSize = theme.scaledSp(15.5f),
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (mappingSource?.isCustom == true) "Custom User Mapping" else "Built-In Default Mapping",
                            color = theme.textSecondary,
                            fontFamily = theme.fontBody,
                            fontSize = theme.scaledSp(11.5f)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(if (spec.isFloating) 12.dp else 6.dp))
                            .background(theme.accentContainer)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "$totalFlags Flags",
                            color = theme.accent,
                            fontFamily = theme.fontButton,
                            fontSize = theme.scaledSp(11.5f),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Stats Overview Grid
            PresetSectionLabel(title = "Mapping Overview")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PresetStatCard(
                    label = "Universal Flags",
                    value = "$totalFlags",
                    icon = Icons.Default.Flag,
                    accentColor = theme.accent,
                    modifier = Modifier.weight(1f)
                )
                PresetStatCard(
                    label = "Sub-Flags",
                    value = "$totalSubFlags",
                    icon = Icons.Default.Tune,
                    accentColor = theme.secondary,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PresetStatCard(
                    label = "Categories",
                    value = if (totalCategories > 0) "$totalCategories" else "66",
                    icon = Icons.Default.Category,
                    accentColor = theme.secondary,
                    modifier = Modifier.weight(1f)
                )
                PresetStatCard(
                    label = "UI Style",
                    value = preset.shortName,
                    icon = Icons.Default.Layers,
                    accentColor = theme.accent,
                    subtitle = if (theme.isLightSurface) "Material Light" else "AMOLED Dark",
                    modifier = Modifier.weight(1f)
                )
            }

            // Quick Actions
            PresetSectionLabel(title = "Quick Actions")
            PresetActionRow(
                title = "Open Flags Explorer",
                subtitle = "Browse categories, search universal & sub-flags",
                icon = Icons.Default.Flag,
                accentIconTint = theme.accent,
                onClick = { viewModel.selectTab(AppTab.FLAGS) },
                testTag = "home_go_to_flags"
            )
            PresetActionRow(
                title = "Tools Studio",
                subtitle = "Converters, Flag Analysis, Compare & Transfer",
                icon = Icons.Default.Build,
                accentIconTint = theme.secondary,
                onClick = { viewModel.selectTab(AppTab.TOOLS) },
                testTag = "home_go_to_tools"
            )
            PresetActionRow(
                title = "Mapping Comparator & Updater",
                subtitle = "Compare mappings and update backups seamlessly",
                icon = Icons.Default.CompareArrows,
                accentIconTint = theme.accent,
                onClick = {
                    viewModel.selectToolTab(ActiveToolTab.MAPPING_COMPARATOR_BACKUP_UPDATER)
                    viewModel.selectTab(AppTab.TOOLS)
                },
                testTag = "home_go_to_comparator"
            )
            PresetActionRow(
                title = "Backup File Maker",
                subtitle = "Generate and export JSON or iBackup configurations",
                icon = Icons.Default.FolderZip,
                accentIconTint = theme.secondary,
                onClick = {
                    viewModel.selectToolTab(ActiveToolTab.BACKUP_FILE_MAKER)
                    viewModel.selectTab(AppTab.TOOLS)
                },
                testTag = "home_go_to_backup_maker"
            )

            // Hidden quick-access pin (only when enabled in Developer Options)
            if (showQuickPin && devOptionsViewModel != null) {
                PresetActionRow(
                    title = "Developer Options",
                    subtitle = "Hidden diagnostic controls",
                    icon = Icons.Default.Tune,
                    accentIconTint = theme.accent,
                    onClick = { devOptionsViewModel.openDeveloperOptions() },
                    testTag = "home_dev_quick_pin"
                )
            }

            if (spec.bottomContentExtraPadding > 0.dp) {
                Spacer(modifier = Modifier.height(spec.bottomContentExtraPadding))
            }
        }
        return
    }

    // Preset 1 – Original inbuilt MetaTools Home layout (100% preserved)
    Column(
        modifier = modifier
            .fillMaxSize()
            .then(stealthLongPressModifier)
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

        // Optional quick-access pin — hidden unless explicitly enabled inside Developer Options
        if (showQuickPin && devOptionsViewModel != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(theme.cardRadius))
                    .background(cardColor)
                    .border(1.dp, theme.accent.copy(alpha = 0.45f), RoundedCornerShape(theme.cardRadius))
                    .clickable { devOptionsViewModel.openDeveloperOptions() }
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("home_dev_quick_pin"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Developer Options",
                    color = theme.accent,
                    fontFamily = theme.fontHeading,
                    fontSize = theme.scaledSp(12.5f),
                    fontWeight = FontWeight.SemiBold
                )
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "Open Developer Options",
                    tint = theme.accent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
