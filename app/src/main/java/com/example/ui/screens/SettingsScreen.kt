package com.example.ui.screens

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.theme.AppUiPresetController
import com.example.data.theme.LocalAppUiPresetSpec
import com.example.ui.components.preset.AppUiPresetSelectorScreen
import com.example.ui.components.preset.NothingDottedDivider
import com.example.ui.components.preset.PresetBrandHeroAccentBar
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.MetaToolsViewModel
import com.example.viewmodel.ThemeViewModel

/**
 * Redesigned Settings screen with finalized order:
 * 1. Read-only Active Mapping informational card
 * 2. Appearance & Personalization (grouped card)
 * 3. Mapping File Options (grouped card)
 * 4. Search & Developer Tools (grouped card)
 * Plus preserved MetaTools Users entry for Direct messaging.
 */
@Composable
fun SettingsScreen(
    viewModel: MetaToolsViewModel,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    themeViewModel: ThemeViewModel = viewModel(),
    onOpenMetaToolsUsers: () -> Unit = {},
    initialTarget: com.example.viewmodel.SettingsRouteTarget = com.example.viewmodel.SettingsRouteTarget.ROOT,
    directEntry: Boolean = false
) {
    val mappingSource by viewModel.mappingSource.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val isMergedActive by viewModel.isMergedMappingActive.collectAsStateWithLifecycle()
    val activeTheme by themeViewModel.activeConfig.collectAsStateWithLifecycle()
    val activePreset by AppUiPresetController.activePreset.collectAsStateWithLifecycle()
    val appearanceMode by AppUiPresetController.appearanceMode.collectAsStateWithLifecycle()
    var activeRoute by remember(initialTarget) { mutableStateOf(initialTarget) }

    val handleSubBack: () -> Unit = {
        if (directEntry && activeRoute == initialTarget && initialTarget != com.example.viewmodel.SettingsRouteTarget.ROOT) {
            onClose()
        } else {
            activeRoute = com.example.viewmodel.SettingsRouteTarget.ROOT
        }
    }

    com.example.ui.components.MetaToolsScreenTransition(
        targetState = activeRoute,
        directionOf = { from, to ->
            when {
                from == com.example.viewmodel.SettingsRouteTarget.ROOT && to != com.example.viewmodel.SettingsRouteTarget.ROOT -> 1
                from != com.example.viewmodel.SettingsRouteTarget.ROOT && to == com.example.viewmodel.SettingsRouteTarget.ROOT -> -1
                else -> 0
            }
        },
        label = "settings_subroute_transition"
    ) { route ->
        when (route) {
            com.example.viewmodel.SettingsRouteTarget.APP_UI_PRESET -> {
                AppUiPresetSelectorScreen(
                    onBack = handleSubBack,
                    modifier = modifier
                )
                return@MetaToolsScreenTransition
            }
            com.example.viewmodel.SettingsRouteTarget.THEMES_APPEARANCE -> {
                ThemeAppearanceScreen(
                    themeViewModel = themeViewModel,
                    initialCategory = com.example.data.theme.ThemeCategoryId.PRESETS,
                    onBack = handleSubBack,
                    modifier = modifier
                )
                return@MetaToolsScreenTransition
            }
            com.example.viewmodel.SettingsRouteTarget.DISPLAY_PREFERENCES -> {
                ThemeAppearanceScreen(
                    themeViewModel = themeViewModel,
                    initialCategory = com.example.data.theme.ThemeCategoryId.LAYOUT,
                    onBack = handleSubBack,
                    modifier = modifier
                )
                return@MetaToolsScreenTransition
            }
            com.example.viewmodel.SettingsRouteTarget.ROOT -> {
                SettingsRootContent(
                    viewModel = viewModel,
                    mappingSource = mappingSource,
                    categoriesCount = categories.size,
                    isMergedActive = isMergedActive,
                    activeTheme = activeTheme,
                    activePreset = activePreset,
                    appearanceMode = appearanceMode,
                    onClose = onClose,
                    onOpenMetaToolsUsers = onOpenMetaToolsUsers,
                    onNavigateRoute = { activeRoute = it },
                    modifier = modifier
                )
            }
        }
    }
}

@Composable
private fun SettingsRootContent(
    viewModel: MetaToolsViewModel,
    mappingSource: com.example.model.MappingSource?,
    categoriesCount: Int,
    isMergedActive: Boolean,
    activeTheme: com.example.model.MetaThemeConfig,
    activePreset: com.example.model.AppUiPreset,
    appearanceMode: com.example.model.ThemeAppearanceMode,
    onClose: () -> Unit,
    onOpenMetaToolsUsers: () -> Unit,
    onNavigateRoute: (com.example.viewmodel.SettingsRouteTarget) -> Unit,
    modifier: Modifier = Modifier
) {

    val theme = LocalMetaTheme.current
    val spec = LocalAppUiPresetSpec.current
    val scrollState = rememberScrollState()
    val cardColor = theme.cardContainerColor()
    val cardShadow = if ((spec.isFloating || spec.usesInstagramGradient) && !theme.config.accessibility.disableDecorativeShadows) spec.cardElevation else 0.dp

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(
                horizontal = theme.screenHorizontalPadding.coerceAtLeast(14.dp),
                vertical = 12.dp
            ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Settings",
                color = theme.textPrimary,
                fontFamily = theme.fontHeading,
                fontSize = theme.headingSize,
                fontWeight = FontWeight.Bold
            )

            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("settings_close_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Close settings",
                    tint = theme.textPrimary
                )
            }
        }

        // 1. Read-Only Active Mapping Informational Showcase Card (NO buttons, NO click navigation)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_active_mapping_readonly"),
            shape = RoundedCornerShape(spec.cardCornerRadius),
            color = cardColor,
            shadowElevation = cardShadow,
            border = BorderStroke(spec.borderWidth, theme.border)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                PresetBrandHeroAccentBar()
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "ACTIVE MAPPING",
                        color = if (spec.usesNothingDotMatrix) theme.textSecondary else theme.accent,
                        fontFamily = theme.fontCategoryHeader,
                        fontSize = theme.scaledSp(10.5f),
                        fontWeight = FontWeight.Bold,
                        letterSpacing = theme.letterSpacing
                    )
                    if (isMergedActive) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(theme.infoColor.copy(alpha = 0.16f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .testTag("settings_active_merged_badge")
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
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Read-only information · Automatically updated",
                    color = theme.textTertiary,
                    fontSize = theme.scaledSp(10.5f)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = mappingSource?.name ?: "No mapping loaded",
                    color = theme.textPrimary,
                    fontFamily = theme.fontHeading,
                    fontSize = theme.scaledSp(15.5f),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                val sourceType = when {
                    mappingSource == null -> "Unavailable"
                    mappingSource?.isCustom == true -> "Custom User Mapping"
                    else -> "Built-in Default Mapping"
                }
                Text(
                    text = sourceType,
                    color = theme.textSecondary,
                    fontSize = theme.scaledSp(11.5f)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReadOnlyMetricPill(
                        label = "Universal",
                        value = "${mappingSource?.totalFlags ?: 0}",
                        modifier = Modifier.weight(1f)
                    )
                    ReadOnlyMetricPill(
                        label = "Sub-Flags",
                        value = "${mappingSource?.totalSubFlags ?: 0}",
                        modifier = Modifier.weight(1f)
                    )
                    ReadOnlyMetricPill(
                        label = "Categories",
                        value = "$categoriesCount",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 2. Appearance & Personalization (grouped card)
        SettingsGroupHeader("APPEARANCE & PERSONALIZATION")
        SettingsGroupedCard(cardColor = cardColor, cardShadow = cardShadow) {
            SettingsGroupRow(
                title = "App UI Preset",
                subtitle = "${activePreset.displayName} • ${if (activePreset.number >= 2) "${appearanceMode.label} (${if (theme.isLightSurface) "Light" else "Dark"})" else "Manual theme"}",
                icon = Icons.Default.ViewCarousel,
                onClick = { onNavigateRoute(com.example.viewmodel.SettingsRouteTarget.APP_UI_PRESET) },
                testTag = "settings_app_ui_preset",
                trailing = {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(theme.accentContainer)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = activePreset.shortName,
                            color = theme.accent,
                            fontSize = theme.scaledSp(10f),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            )
            SettingsGroupDivider()
            SettingsGroupRow(
                title = "Themes & Appearance",
                subtitle = "${activeTheme.themeName} • Colors, fonts & backgrounds",
                icon = Icons.Default.Palette,
                onClick = { onNavigateRoute(com.example.viewmodel.SettingsRouteTarget.THEMES_APPEARANCE) },
                testTag = "settings_themes_appearance",
                trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(
                            modifier = Modifier
                                .size(13.dp)
                                .clip(CircleShape)
                                .background(Color(activeTheme.colors.backgroundColor))
                                .border(1.dp, theme.borderHighlight, CircleShape)
                        )
                        Box(
                            modifier = Modifier
                                .size(13.dp)
                                .clip(CircleShape)
                                .background(Color(activeTheme.colors.accentColor))
                        )
                    }
                }
            )
        }

        // 3. Mapping File Options (grouped card)
        SettingsGroupHeader("MAPPING FILE OPTIONS")
        SettingsGroupedCard(cardColor = cardColor, cardShadow = cardShadow) {
            SettingsGroupRow(
                title = "Manage Mapping Source",
                subtitle = "Switch or import custom mapping file",
                icon = Icons.Default.Layers,
                onClick = { viewModel.openSourceDialog() },
                testTag = "settings_manage_source"
            )
            SettingsGroupDivider()
            SettingsGroupRow(
                title = "Restore Built-in Mapping",
                subtitle = "Revert to default Askxtylishh.json",
                icon = Icons.Default.Restore,
                onClick = { viewModel.restoreBuiltInMapping() },
                testTag = "settings_restore_builtin"
            )
            SettingsGroupDivider()
            SettingsGroupRow(
                title = "Merge Mapping",
                subtitle = "Safely merge an incoming mapping into active mapping",
                icon = Icons.Default.MergeType,
                onClick = { viewModel.openMergeMappingDialog() },
                testTag = "settings_merge_mapping"
            )
        }

        // 4. Search & Developer Tools (grouped card)
        SettingsGroupHeader("SEARCH & DEVELOPER TOOLS")
        SettingsGroupedCard(cardColor = cardColor, cardShadow = cardShadow) {
            SettingsGroupRow(
                title = "Clear Search History",
                subtitle = "Remove saved recent search queries",
                icon = Icons.Default.DeleteSweep,
                onClick = { viewModel.clearRecentSearches() },
                testTag = "settings_clear_search_history"
            )
            SettingsGroupDivider()
            SettingsGroupRow(
                title = "Performance Diagnostics",
                subtitle = "Heap usage, cache metrics & stage timings",
                icon = Icons.Default.Speed,
                onClick = { viewModel.openDiagnostics() },
                testTag = "settings_performance_diagnostics"
            )
        }

        // Preserved MetaTools Users entry for Direct messaging & privacy controls
        SettingsGroupHeader("METATOOLS USERS")
        SettingsGroupedCard(cardColor = cardColor, cardShadow = cardShadow) {
            SettingsGroupRow(
                title = "MetaTools Users",
                subtitle = "Direct profile, discovery, privacy & controls",
                icon = Icons.Default.ManageAccounts,
                onClick = onOpenMetaToolsUsers,
                testTag = "settings_metatools_users"
            )
        }

        Spacer(modifier = Modifier.height(spec.bottomContentExtraPadding + 10.dp))
    }
}

@Composable
private fun ReadOnlyMetricPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(theme.cardHover)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            color = theme.textPrimary,
            fontFamily = theme.fontHeading,
            fontSize = theme.scaledSp(14f),
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Text(
            text = label,
            color = theme.textTertiary,
            fontSize = theme.scaledSp(10f),
            maxLines = 1
        )
    }
}

@Composable
private fun SettingsGroupHeader(title: String) {
    val theme = LocalMetaTheme.current
    val spec = LocalAppUiPresetSpec.current
    Text(
        text = title,
        color = if (spec.usesPurpleIndigoBrand || spec.usesInstagramGradient || spec.usesTwitterBrand) theme.accent else theme.textTertiary,
        fontFamily = theme.fontCategoryHeader,
        fontSize = theme.scaledSp(10.5f),
        fontWeight = FontWeight.Bold,
        letterSpacing = theme.letterSpacing,
        modifier = Modifier.padding(start = 4.dp, top = 2.dp)
    )
}

@Composable
private fun SettingsGroupedCard(
    cardColor: Color,
    cardShadow: androidx.compose.ui.unit.Dp,
    content: @Composable () -> Unit
) {
    val theme = LocalMetaTheme.current
    val spec = LocalAppUiPresetSpec.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(spec.cardCornerRadius),
        color = cardColor,
        shadowElevation = cardShadow,
        border = BorderStroke(spec.borderWidth, theme.border)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            content()
        }
    }
}

@Composable
private fun SettingsGroupDivider() {
    val theme = LocalMetaTheme.current
    val spec = LocalAppUiPresetSpec.current
    if (spec.usesNothingDotMatrix) {
        NothingDottedDivider(
            color = theme.divider,
            modifier = Modifier.padding(horizontal = 14.dp)
        )
    } else {
        HorizontalDivider(
            color = theme.divider,
            thickness = 0.8.dp,
            modifier = Modifier.padding(horizontal = 14.dp)
        )
    }
}

@Composable
private fun SettingsGroupRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
    trailing: (@Composable () -> Unit)? = null
) {
    val theme = LocalMetaTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (LocalAppUiPresetSpec.current.usesNothingDotMatrix) theme.textPrimary else theme.accent,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = theme.textPrimary,
                fontFamily = theme.fontHeading,
                fontSize = theme.scaledSp(14f),
                fontWeight = FontWeight.Medium,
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
        trailing?.invoke()
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = theme.textTertiary,
            modifier = Modifier.size(18.dp)
        )
    }
}
