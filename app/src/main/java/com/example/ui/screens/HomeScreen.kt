package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.ManageSearch
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.LocalProfileStore
import com.example.data.MetaToolsSharedUtils
import com.example.data.RecentOperationEntry
import com.example.data.theme.LocalAppUiPreset
import com.example.data.theme.LocalAppUiPresetSpec
import com.example.data.ui.LocalUiGovernance
import com.example.ui.components.preset.NothingDottedDivider
import com.example.ui.components.preset.PresetBrandHeroAccentBar
import com.example.ui.components.preset.PresetSectionLabel
import com.example.ui.components.preset.PresetStatCard
import com.example.ui.components.preset.PresetSurfaceCard
import com.example.ui.components.preset.PresetThemeDecorations
import com.example.ui.icons.SolarBoldIcons
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.ActiveToolTab
import com.example.viewmodel.AppTab
import com.example.viewmodel.DevOptionsViewModel
import com.example.viewmodel.MetaToolsViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.hypot

@Composable
fun HomeScreen(
    viewModel: MetaToolsViewModel,
    devOptionsViewModel: DevOptionsViewModel? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    LaunchedEffect(context) {
        LocalProfileStore.ensureLoaded(context)
    }

    val profile by LocalProfileStore.profile.collectAsStateWithLifecycle()
    val mappingSource by viewModel.mappingSource.collectAsStateWithLifecycle()
    val isMergedActive by viewModel.isMergedMappingActive.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()
    val theme = LocalMetaTheme.current
    val preset = LocalAppUiPreset.current
    val spec = LocalAppUiPresetSpec.current
    val uiGov = LocalUiGovernance.current
    val haptics = LocalHapticFeedback.current
    val hasPhoto = !theme.activePhoto.internalFilePath.isNullOrBlank()
    val cardColor = if (hasPhoto) theme.cardContainerColor().copy(alpha = 0.88f) else theme.cardContainerColor()

    val recentOps = remember(mappingSource, categories.size) {
        MetaToolsSharedUtils.getRecentOperations(context).take(5)
    }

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

    val totalFlags = mappingSource?.totalFlags ?: 0
    val totalSubFlags = mappingSource?.totalSubFlags ?: 0
    val totalCategories = categories.size
    val greetingName = profile.displayName.takeIf { it.isNotBlank() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .then(stealthLongPressModifier)
            .verticalScroll(scrollState)
            .padding(
                horizontal = theme.screenHorizontalPadding.coerceAtLeast(14.dp),
                vertical = 12.dp
            ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Compact Welcome Header
        PresetSurfaceCard(
            accentBorder = spec.isFloating || spec.usesInstagramGradient || spec.usesNothingDotMatrix,
            tonalContainerColor = cardColor,
            padding = 14.dp,
            modifier = Modifier.testTag("home_welcome_card")
        ) {
            PresetBrandHeroAccentBar()
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val logoBg = when {
                    spec.usesInstagramGradient -> PresetThemeDecorations.instagramBrandBrush()
                    spec.usesNothingDotMatrix -> Brush.linearGradient(listOf(theme.textPrimary, theme.textSecondary))
                    else -> Brush.linearGradient(listOf(theme.accent, theme.secondary))
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(if (spec.usesNothingDotMatrix) 10.dp else 13.dp))
                        .background(logoBg)
                        .padding(2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_metatools_logo),
                        contentDescription = "MetaTools Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(if (spec.usesNothingDotMatrix) 8.dp else 11.dp))
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (greetingName != null) "Welcome back, $greetingName" else "Welcome to MetaTools",
                        color = theme.textPrimary,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(17.5f),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Instagram MetaConfig Workspace",
                        color = if (spec.usesNothingDotMatrix) theme.textSecondary else theme.accent,
                        fontFamily = theme.fontBody,
                        fontSize = theme.scaledSp(12f),
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // 2. Active Workspace Card (clickable to manage mapping source)
        PresetSectionLabel(title = "Active Workspace")
        PresetSurfaceCard(
            onClick = { viewModel.openSourceDialog() },
            tonalContainerColor = cardColor,
            padding = 14.dp,
            modifier = Modifier.testTag("home_status_card")
        ) {
            if (mappingSource == null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Layers,
                        contentDescription = null,
                        tint = theme.textTertiary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "No mapping loaded",
                            color = theme.textPrimary,
                            fontFamily = theme.fontHeading,
                            fontSize = theme.scaledSp(14.5f),
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Tap to load built-in or import a custom mapping file",
                            color = theme.textSecondary,
                            fontSize = theme.scaledSp(11.5f)
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = theme.textTertiary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                val src = mappingSource!!
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(if (spec.isFloating) 12.dp else 9.dp))
                            .background(theme.accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Layers,
                            contentDescription = null,
                            tint = theme.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = src.name,
                                color = theme.textPrimary,
                                fontFamily = theme.fontHeading,
                                fontSize = theme.scaledSp(15f),
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (isMergedActive) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(theme.infoColor.copy(alpha = 0.16f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "MERGED",
                                        color = theme.infoColor,
                                        fontSize = theme.scaledSp(9.5f),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        val sourceType = if (src.isCustom) "Custom User Mapping" else "Built-in Mapping"
                        Text(
                            text = "$sourceType • Tap to switch or import",
                            color = theme.textSecondary,
                            fontFamily = theme.fontBody,
                            fontSize = theme.scaledSp(11.5f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .then(
                                if (spec.usesInstagramGradient) {
                                    Modifier.background(PresetThemeDecorations.instagramHorizontalBrush())
                                } else {
                                    Modifier.background(theme.accentContainer)
                                }
                            )
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "$totalFlags",
                            color = if (spec.usesInstagramGradient) Color.White else theme.accent,
                            fontFamily = theme.fontHeading,
                            fontSize = theme.scaledSp(12f),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // 3. Workspace Overview (live metrics)
        if (uiGov.homeShowStats) {
        PresetSectionLabel(title = "Workspace Overview")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PresetStatCard(
                label = "Universal Flags",
                value = "$totalFlags",
                icon = SolarBoldIcons.Flag,
                accentColor = theme.accent,
                modifier = Modifier.weight(1f)
            )
            PresetStatCard(
                label = "Sub-Flags",
                value = "$totalSubFlags",
                icon = SolarBoldIcons.Sliders,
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
                value = "$totalCategories",
                icon = SolarBoldIcons.CategoryGrid,
                accentColor = theme.secondary,
                modifier = Modifier.weight(1f)
            )
            PresetStatCard(
                label = "Theme Variant",
                value = uiGov.themeVariant.displayName,
                icon = SolarBoldIcons.Palette,
                accentColor = theme.accent,
                subtitle = if (theme.isLightSurface) "Light Mode" else "Dark Mode",
                modifier = Modifier.weight(1f)
            )
        }
        }

        // 4. Quick Access
        if (uiGov.homeShowQuickActions) {
        PresetSectionLabel(title = "Quick Access")
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            HomeQuickAccessRow(
                title = "Flags Explorer",
                subtitle = "Browse categories, search & toggle MetaConfig flags",
                icon = Icons.Default.Flag,
                tint = theme.accent,
                onClick = { viewModel.selectTab(AppTab.FLAGS) },
                testTag = "home_go_to_flags"
            )
            HomeQuickAccessRow(
                title = "Tools Studio",
                subtitle = "Converters, compare, updater & backup utilities",
                icon = Icons.Default.Build,
                tint = theme.secondary,
                onClick = { viewModel.selectTab(AppTab.TOOLS) },
                testTag = "home_go_to_tools"
            )
            HomeQuickAccessRow(
                title = "Backup File Maker",
                subtitle = "Create and export JSON or iBackup files",
                icon = Icons.Default.FolderZip,
                tint = theme.accent,
                onClick = {
                    viewModel.selectToolTab(ActiveToolTab.BACKUP_FILE_MAKER)
                    viewModel.selectTab(AppTab.TOOLS)
                },
                testTag = "home_go_to_backup_maker"
            )
            HomeQuickAccessRow(
                title = "Mapping Manager",
                subtitle = "Switch, import, or restore the active mapping file",
                icon = Icons.Default.ManageSearch,
                tint = theme.secondary,
                onClick = { viewModel.openSourceDialog() },
                testTag = "home_go_to_mapping_manager"
            )
            HomeQuickAccessRow(
                title = "Flag Analysis",
                subtitle = "Inspect backup flags, statuses & breakdowns",
                icon = Icons.Default.Analytics,
                tint = theme.accent,
                onClick = {
                    viewModel.selectToolTab(ActiveToolTab.FLAG_ANALYSIS)
                    viewModel.selectTab(AppTab.TOOLS)
                },
                testTag = "home_go_to_flag_analysis"
            )
            HomeQuickAccessRow(
                title = "Mapping Comparator & Updater",
                subtitle = "Diff mappings and safely update backups",
                icon = Icons.Default.CompareArrows,
                tint = theme.secondary,
                onClick = {
                    viewModel.selectToolTab(ActiveToolTab.MAPPING_COMPARATOR_BACKUP_UPDATER)
                    viewModel.selectTab(AppTab.TOOLS)
                },
                testTag = "home_go_to_comparator"
            )
        }
        }

        // 5. Recent Activity (real local operations only)
        if (uiGov.homeShowRecentActivity) {
        PresetSectionLabel(title = "Recent Activity")
        PresetSurfaceCard(
            tonalContainerColor = cardColor,
            padding = 14.dp,
            modifier = Modifier.testTag("home_recent_activity_card")
        ) {
            if (recentOps.isEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = theme.textTertiary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "No recent activity yet",
                            color = theme.textPrimary,
                            fontFamily = theme.fontHeading,
                            fontSize = theme.scaledSp(13.5f),
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Your conversions, comparisons, and exports will appear here.",
                            color = theme.textSecondary,
                            fontSize = theme.scaledSp(11.5f)
                        )
                    }
                }
            } else {
                recentOps.forEachIndexed { idx, entry ->
                    if (idx > 0) {
                        if (spec.usesNothingDotMatrix) {
                            NothingDottedDivider(
                                color = theme.divider,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        } else {
                            HorizontalDivider(
                                color = theme.divider,
                                thickness = 0.8.dp,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }
                    RecentActivityRow(entry = entry)
                }
            }
        }
        }

        // Hidden quick-access pin (only when enabled in Developer Options)
        if (showQuickPin && devOptionsViewModel != null) {
            HomeQuickAccessRow(
                title = "Developer Options",
                subtitle = "Hidden diagnostic controls",
                icon = Icons.Default.Tune,
                tint = theme.accent,
                onClick = { devOptionsViewModel.openDeveloperOptions() },
                testTag = "home_dev_quick_pin"
            )
        }

        if (spec.bottomContentExtraPadding > 0.dp) {
            Spacer(modifier = Modifier.height(spec.bottomContentExtraPadding))
        }
    }
}

@Composable
private fun HomeQuickAccessRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val theme = LocalMetaTheme.current
    val spec = LocalAppUiPresetSpec.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(spec.cardCornerRadius),
        color = theme.cardContainerColor(),
        shadowElevation = if (spec.isFloating && !theme.config.accessibility.disableDecorativeShadows) 3.dp else 0.dp,
        border = BorderStroke(spec.borderWidth, theme.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(if (spec.isFloating) 11.dp else 8.dp))
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(19.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = theme.textPrimary,
                    fontFamily = theme.fontHeading,
                    fontSize = theme.scaledSp(14f),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    color = theme.textSecondary,
                    fontFamily = theme.fontBody,
                    fontSize = theme.scaledSp(11.5f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = theme.textTertiary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun RecentActivityRow(entry: RecentOperationEntry) {
    val theme = LocalMetaTheme.current
    val formattedTime = remember(entry.timestamp) {
        if (entry.timestamp > 0L) {
            SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(entry.timestamp))
        } else ""
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (entry.success) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
            contentDescription = null,
            tint = if (entry.success) theme.successColor else theme.errorColor,
            modifier = Modifier.size(18.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.title,
                color = theme.textPrimary,
                fontFamily = theme.fontHeading,
                fontSize = theme.scaledSp(13f),
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (entry.detail.isNotBlank()) {
                Text(
                    text = entry.detail,
                    color = theme.textSecondary,
                    fontSize = theme.scaledSp(11f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (formattedTime.isNotBlank()) {
            Text(
                text = formattedTime,
                color = theme.textTertiary,
                fontSize = theme.scaledSp(10.5f)
            )
        }
    }
}
