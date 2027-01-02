package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.BuildConfig
import com.example.data.theme.AppUiPresetController
import com.example.data.theme.ThemeCategoryId
import com.example.data.ui.UiPreferencesRepository
import com.example.model.AppUiPreset
import com.example.model.FlagCategory
import com.example.model.MappingSource
import com.example.model.MetaThemeConfig
import com.example.model.ThemeAppearanceMode
import com.example.model.UiGovernanceState
import com.example.ui.components.MetaToolsScreenTransition
import com.example.ui.components.preset.AppUiPresetSelectorScreen
import com.example.ui.components.telegram.TelegramGroupedContainer
import com.example.ui.components.telegram.TelegramNavigationRow
import com.example.ui.components.telegram.TelegramRowDivider
import com.example.ui.components.telegram.TelegramSectionHeader
import com.example.ui.components.telegram.TelegramSwitchRow
import com.example.ui.icons.SolarBoldIcons
import com.example.ui.icons.SolarIcon
import com.example.ui.screens.settings.CategoriesManagementScreen
import com.example.ui.screens.settings.PersonalizationScreen
import com.example.ui.screens.settings.SettingsManagementScreen
import com.example.ui.screens.settings.SettingsSearchRegistry
import com.example.ui.screens.settings.ThemeVariantsScreen
import com.example.ui.screens.settings.ToolsManagementScreen
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.MetaToolsViewModel
import com.example.viewmodel.SettingsRouteTarget
import com.example.viewmodel.ThemeViewModel

private enum class RecoveryAction(val title: String, val message: String) {
    APPEARANCE(
        "Restore Default Appearance?",
        "Resets theme variant to Default Dark, card density, corner radius, animation intensity, icon/text scales, Tools layout, and Home dashboard section toggles. Your files, flags, tools, and saved backups remain untouched."
    ),
    TOOLS(
        "Restore Default Tool Visibility?",
        "Re-enables all disabled tools across MetaTools. No tool data, notes, or files are deleted."
    ),
    SETTINGS(
        "Restore Default Settings Visibility?",
        "Makes all optional settings and settings groups visible again. Your preferences stay intact."
    ),
    CATEGORIES(
        "Restore Default Category Visibility?",
        "Restores visibility for all Flags, Tools, and PDF & Documents categories, enables category icons, and restores default ordering."
    )
}

@Composable
fun SettingsScreen(
    viewModel: MetaToolsViewModel,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    themeViewModel: ThemeViewModel = viewModel(),
    onOpenMetaToolsUsers: () -> Unit = {},
    initialTarget: SettingsRouteTarget = SettingsRouteTarget.ROOT,
    directEntry: Boolean = false
) {
    val mappingSource by viewModel.mappingSource.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val isMergedActive by viewModel.isMergedMappingActive.collectAsStateWithLifecycle()
    val activeTheme by themeViewModel.activeConfig.collectAsStateWithLifecycle()
    val activePreset by AppUiPresetController.activePreset.collectAsStateWithLifecycle()
    val appearanceMode by AppUiPresetController.appearanceMode.collectAsStateWithLifecycle()
    val gov by UiPreferencesRepository.state.collectAsStateWithLifecycle()

    var activeRoute by remember(initialTarget) { mutableStateOf(initialTarget) }
    // Hoisted scroll state preserves exact Settings scroll position across sub-screen navigation
    val rootScrollState = rememberScrollState()

    val handleSubBack: () -> Unit = {
        if (directEntry && activeRoute == initialTarget && initialTarget != SettingsRouteTarget.ROOT) {
            onClose()
        } else {
            activeRoute = SettingsRouteTarget.ROOT
        }
    }

    MetaToolsScreenTransition(
        targetState = activeRoute,
        directionOf = { from, to ->
            when {
                from == SettingsRouteTarget.ROOT && to != SettingsRouteTarget.ROOT -> 1
                from != SettingsRouteTarget.ROOT && to == SettingsRouteTarget.ROOT -> -1
                else -> 0
            }
        },
        label = "settings_subroute_transition"
    ) { route ->
        when (route) {
            SettingsRouteTarget.THEME_VARIANTS -> {
                ThemeVariantsScreen(
                    onBack = handleSubBack,
                    onOpenFullStudio = { activeRoute = SettingsRouteTarget.THEMES_APPEARANCE },
                    onOpenUiPresets = { activeRoute = SettingsRouteTarget.APP_UI_PRESET },
                    modifier = modifier
                )
            }
            SettingsRouteTarget.PERSONALIZATION -> {
                PersonalizationScreen(
                    onBack = handleSubBack,
                    modifier = modifier
                )
            }
            SettingsRouteTarget.TOOLS_MANAGEMENT -> {
                ToolsManagementScreen(
                    onBack = handleSubBack,
                    modifier = modifier
                )
            }
            SettingsRouteTarget.SETTINGS_MANAGEMENT -> {
                SettingsManagementScreen(
                    onBack = handleSubBack,
                    modifier = modifier
                )
            }
            SettingsRouteTarget.CATEGORIES_MANAGEMENT -> {
                CategoriesManagementScreen(
                    flagCategories = categories,
                    onBack = handleSubBack,
                    modifier = modifier
                )
            }
            SettingsRouteTarget.APP_UI_PRESET -> {
                AppUiPresetSelectorScreen(
                    onBack = handleSubBack,
                    modifier = modifier
                )
            }
            SettingsRouteTarget.THEMES_APPEARANCE -> {
                ThemeAppearanceScreen(
                    themeViewModel = themeViewModel,
                    initialCategory = ThemeCategoryId.PRESETS,
                    onBack = handleSubBack,
                    modifier = modifier
                )
            }
            SettingsRouteTarget.DISPLAY_PREFERENCES -> {
                ThemeAppearanceScreen(
                    themeViewModel = themeViewModel,
                    initialCategory = ThemeCategoryId.LAYOUT,
                    onBack = handleSubBack,
                    modifier = modifier
                )
            }
            SettingsRouteTarget.ROOT -> {
                SettingsRootContent(
                    viewModel = viewModel,
                    mappingSource = mappingSource,
                    categories = categories,
                    isMergedActive = isMergedActive,
                    activeTheme = activeTheme,
                    activePreset = activePreset,
                    appearanceMode = appearanceMode,
                    gov = gov,
                    scrollState = rootScrollState,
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
    mappingSource: MappingSource?,
    categories: List<FlagCategory>,
    isMergedActive: Boolean,
    activeTheme: MetaThemeConfig,
    activePreset: AppUiPreset,
    appearanceMode: ThemeAppearanceMode,
    gov: UiGovernanceState,
    scrollState: androidx.compose.foundation.ScrollState,
    onClose: () -> Unit,
    onOpenMetaToolsUsers: () -> Unit,
    onNavigateRoute: (SettingsRouteTarget) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    var searchQuery by remember { mutableStateOf("") }
    var pendingRecovery by remember { mutableStateOf<RecoveryAction?>(null) }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    var showStorageInfo by remember { mutableStateOf(false) }

    val isSearching = searchQuery.isNotBlank()
    val searchResults = remember(searchQuery) {
        if (isSearching) SettingsSearchRegistry.search(searchQuery) else emptyList()
    }

    val groupVisible: (String) -> Boolean = { groupId ->
        groupId in UiPreferencesRepository.PROTECTED_SETTING_GROUP_IDS ||
            groupId !in gov.hiddenSettingGroupIds
    }
    val itemVisible: (String) -> Boolean = { id ->
        id in UiPreferencesRepository.PROTECTED_SETTING_IDS ||
            id !in gov.hiddenSettingIds
    }

    val handleSearchResultClick: (String) -> Unit = { id ->
        when (id) {
            "theme_variants" -> onNavigateRoute(SettingsRouteTarget.THEME_VARIANTS)
            "themes_appearance" -> onNavigateRoute(SettingsRouteTarget.THEMES_APPEARANCE)
            "app_ui_preset" -> onNavigateRoute(SettingsRouteTarget.APP_UI_PRESET)
            "display_preferences" -> onNavigateRoute(SettingsRouteTarget.DISPLAY_PREFERENCES)
            "card_density", "corner_preset", "personalization_studio", "icon_scale",
            "tool_list_layout", "home_sections", "animation_intensity", "text_scale" ->
                onNavigateRoute(SettingsRouteTarget.PERSONALIZATION)
            "tools_management", "json_viewer_link" -> onNavigateRoute(SettingsRouteTarget.TOOLS_MANAGEMENT)
            "categories_management", "category_sort_alpha", "pdf_categories_link", "show_category_icons" ->
                onNavigateRoute(SettingsRouteTarget.CATEGORIES_MANAGEMENT)
            "settings_management" -> onNavigateRoute(SettingsRouteTarget.SETTINGS_MANAGEMENT)
            "manage_mapping_source" -> viewModel.openSourceDialog()
            "restore_builtin_mapping" -> viewModel.restoreBuiltInMapping()
            "merge_mapping" -> viewModel.openMergeMappingDialog()
            "clear_search_history" -> {
                viewModel.clearRecentSearches()
                statusNotice = "Recent search history cleared."
            }
            "performance_diagnostics" -> viewModel.openDiagnostics()
            "metatools_users" -> onOpenMetaToolsUsers()
            "storage_permissions" -> showStorageInfo = true
            "recovery_appearance" -> pendingRecovery = RecoveryAction.APPEARANCE
            "recovery_tools" -> pendingRecovery = RecoveryAction.TOOLS
            "recovery_settings" -> pendingRecovery = RecoveryAction.SETTINGS
            "recovery_categories" -> pendingRecovery = RecoveryAction.CATEGORIES
            else -> { searchQuery = "" }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Settings",
                    color = theme.textPrimary,
                    fontFamily = theme.fontHeading,
                    fontSize = theme.headingSize,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${gov.themeVariant.displayName} • Telegram-style grouped UI",
                    color = theme.textSecondary,
                    fontSize = theme.scaledSp(11.5f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("settings_close_button")
            ) {
                SolarIcon(
                    icon = SolarBoldIcons.Close,
                    contentDescription = "Close settings",
                    tint = theme.textPrimary,
                    size = 21.dp
                )
            }
        }

        // Settings Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search settings, themes, tools, privacy…") },
            leadingIcon = { SolarIcon(SolarBoldIcons.Search, null, theme.textSecondary, 18.dp) },
            trailingIcon = if (searchQuery.isNotEmpty()) {
                {
                    IconButton(onClick = { searchQuery = "" }) {
                        SolarIcon(SolarBoldIcons.Close, "Clear search", theme.textSecondary, 16.dp)
                    }
                }
            } else null,
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_search_input")
        )

        if (!statusNotice.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = theme.accent.copy(alpha = 0.14f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SolarIcon(SolarBoldIcons.CheckCircle, null, theme.accent, 18.dp)
                    Text(
                        text = statusNotice!!,
                        color = theme.textPrimary,
                        fontSize = theme.scaledSp(12.5f),
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { statusNotice = null }) {
                        Text("OK", color = theme.accent)
                    }
                }
            }
        }

        if (isSearching) {
            TelegramSectionHeader("SEARCH RESULTS (${searchResults.size})")
            if (searchResults.isEmpty()) {
                TelegramGroupedContainer {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SolarIcon(SolarBoldIcons.Search, null, theme.textTertiary, 24.dp)
                        Text("No matching settings", color = theme.textPrimary, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Try searching for Theme, Tools, Density, Backup, or Recovery.",
                            color = theme.textSecondary,
                            fontSize = theme.scaledSp(12f)
                        )
                    }
                }
            } else {
                TelegramGroupedContainer {
                    searchResults.forEachIndexed { idx, s ->
                        TelegramNavigationRow(
                            title = s.title,
                            subtitle = "${s.groupTitle} • ${s.description}",
                            icon = if (s.isProtected) SolarBoldIcons.Lock else SolarBoldIcons.Sliders,
                            onClick = { handleSearchResultClick(s.id) },
                            showDivider = idx < searchResults.lastIndex,
                            testTag = "settings_search_hit_${s.id}"
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
            return@Column
        }

        // Read-Only Active Mapping Informational Showcase Card (preserved testTags)
        TelegramGroupedContainer(modifier = Modifier.testTag("settings_active_mapping_readonly")) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "ACTIVE MAPPING",
                        color = theme.accent,
                        fontFamily = theme.fontCategoryHeader,
                        fontSize = theme.scaledSp(11f),
                        fontWeight = FontWeight.Bold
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
                Text(
                    text = mappingSource?.name ?: "No mapping loaded",
                    color = theme.textPrimary,
                    fontFamily = theme.fontHeading,
                    fontSize = theme.scaledSp(15.5f),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReadOnlyMetricPill("Universal", "${mappingSource?.totalFlags ?: 0}", Modifier.weight(1f))
                    ReadOnlyMetricPill("Sub-Flags", "${mappingSource?.totalSubFlags ?: 0}", Modifier.weight(1f))
                    ReadOnlyMetricPill("Categories", "${categories.size}", Modifier.weight(1f))
                }
            }
        }

        // 1. Appearance (Protected)
        if (groupVisible("appearance")) {
            TelegramSectionHeader("APPEARANCE")
            TelegramGroupedContainer {
                TelegramNavigationRow(
                    title = "Theme Variant",
                    subtitle = gov.themeVariant.shortDescription,
                    valueText = gov.themeVariant.displayName,
                    icon = when (gov.themeVariant) {
                        com.example.model.MetaThemeVariant.LIGHT -> SolarBoldIcons.Sun
                        com.example.model.MetaThemeVariant.AMOLED -> SolarBoldIcons.Sparkle
                        else -> SolarBoldIcons.Moon
                    },
                    onClick = { onNavigateRoute(SettingsRouteTarget.THEME_VARIANTS) },
                    showDivider = true,
                    testTag = "settings_theme_variants"
                )
                TelegramNavigationRow(
                    title = "Themes & Appearance Studio",
                    subtitle = "${activeTheme.themeName} • Colors, fonts & backgrounds",
                    icon = SolarBoldIcons.Palette,
                    onClick = { onNavigateRoute(SettingsRouteTarget.THEMES_APPEARANCE) },
                    testTag = "settings_themes_appearance"
                )
            }
        }

        // 2. Themes
        if (groupVisible("themes") && (itemVisible("app_ui_preset") || itemVisible("display_preferences"))) {
            TelegramSectionHeader("THEMES")
            TelegramGroupedContainer {
                if (itemVisible("app_ui_preset")) {
                    TelegramNavigationRow(
                        title = "App UI Preset",
                        subtitle = "${activePreset.displayName} • ${if (activePreset.number >= 2) appearanceMode.label else "Manual"}",
                        valueText = activePreset.shortName,
                        icon = SolarBoldIcons.Layers,
                        onClick = { onNavigateRoute(SettingsRouteTarget.APP_UI_PRESET) },
                        showDivider = itemVisible("display_preferences"),
                        testTag = "settings_app_ui_preset"
                    )
                }
                if (itemVisible("display_preferences")) {
                    TelegramNavigationRow(
                        title = "Layout & Surface Controls",
                        subtitle = "Spacing, card borders, shadows & depth",
                        icon = SolarBoldIcons.Sliders,
                        onClick = { onNavigateRoute(SettingsRouteTarget.DISPLAY_PREFERENCES) },
                        testTag = "settings_display_preferences"
                    )
                }
            }
        }

        // 3. Interface Customization
        if (groupVisible("interface") && itemVisible("personalization_studio")) {
            TelegramSectionHeader("INTERFACE CUSTOMIZATION")
            TelegramGroupedContainer {
                TelegramNavigationRow(
                    title = "Personalization",
                    subtitle = "${gov.cardDensity.label} • ${gov.cornerPreset.label}",
                    icon = SolarBoldIcons.Sliders,
                    onClick = { onNavigateRoute(SettingsRouteTarget.PERSONALIZATION) },
                    testTag = "settings_personalization"
                )
            }
        }

        // 4. Iconography
        if (groupVisible("iconography")) {
            TelegramSectionHeader("ICONOGRAPHY")
            TelegramGroupedContainer {
                if (itemVisible("show_category_icons")) {
                    TelegramSwitchRow(
                        title = "Show Category Icons",
                        subtitle = "Display Solar Bold icons beside category headers",
                        icon = SolarBoldIcons.CategoryGrid,
                        checked = gov.showCategoryIcons,
                        onCheckedChange = { c -> UiPreferencesRepository.update(context) { it.copy(showCategoryIcons = c) } },
                        showDivider = true,
                        testTag = "settings_show_category_icons"
                    )
                }
                TelegramNavigationRow(
                    title = "Protected Primary Icons",
                    subtitle = "Search, Direct, Settings, Files, Home, Flags, Tools & Profile are preserved",
                    valueText = "${(gov.iconSizeScale * 100).toInt()}%",
                    icon = SolarBoldIcons.ShieldCheck,
                    onClick = { onNavigateRoute(SettingsRouteTarget.PERSONALIZATION) }
                )
            }
        }

        // 5. Navigation
        if (groupVisible("navigation")) {
            TelegramSectionHeader("NAVIGATION")
            TelegramGroupedContainer {
                if (itemVisible("tool_list_layout")) {
                    TelegramNavigationRow(
                        title = "Tools Layout & Home Sections",
                        subtitle = "Customize dashboard visibility & Tools grid/list",
                        valueText = gov.toolListLayout.label,
                        icon = SolarBoldIcons.Grid,
                        onClick = { onNavigateRoute(SettingsRouteTarget.PERSONALIZATION) },
                        testTag = "settings_navigation_layout"
                    )
                }
            }
        }

        // 6. Tools Management
        if (groupVisible("tools_management") && itemVisible("tools_management")) {
            TelegramSectionHeader("TOOLS MANAGEMENT")
            TelegramGroupedContainer {
                TelegramNavigationRow(
                    title = "Manage Tools",
                    subtitle = "Non-destructively enable or disable individual tools",
                    valueText = if (gov.disabledToolKeys.isEmpty()) "All On" else "${gov.disabledToolKeys.size} Off",
                    icon = SolarBoldIcons.ToggleOn,
                    onClick = { onNavigateRoute(SettingsRouteTarget.TOOLS_MANAGEMENT) },
                    testTag = "settings_tools_management"
                )
            }
        }

        // 7. Categories Management
        if (groupVisible("categories_management") && itemVisible("categories_management")) {
            TelegramSectionHeader("CATEGORIES MANAGEMENT")
            TelegramGroupedContainer {
                val hiddenTotal = gov.hiddenFlagCategoryIds.size + gov.hiddenToolCategoryKeys.size + gov.hiddenPdfCategoryKeys.size
                TelegramNavigationRow(
                    title = "Manage Categories",
                    subtitle = "Flags, Tools & PDF categories • Icons & A–Z sort",
                    valueText = if (hiddenTotal == 0) "All Shown" else "$hiddenTotal Hidden",
                    icon = SolarBoldIcons.FolderBold,
                    onClick = { onNavigateRoute(SettingsRouteTarget.CATEGORIES_MANAGEMENT) },
                    showDivider = itemVisible("category_sort_alpha"),
                    testTag = "settings_categories_management"
                )
                if (itemVisible("category_sort_alpha")) {
                    TelegramSwitchRow(
                        title = "Sort Categories Alphabetically",
                        icon = SolarBoldIcons.Sort,
                        checked = gov.categorySortAlphabetical,
                        onCheckedChange = { c -> UiPreferencesRepository.update(context) { it.copy(categorySortAlphabetical = c) } }
                    )
                }
            }
        }

        // 8. File Manager Preferences
        if (groupVisible("file_manager_prefs") && itemVisible("fm_popup_hint")) {
            TelegramSectionHeader("FILE MANAGER PREFERENCES")
            TelegramGroupedContainer {
                TelegramSwitchRow(
                    title = "Compact Scrollable Overflow Menus",
                    subtitle = "Limits visible popup rows to ~6–7 with smooth scrolling",
                    icon = SolarBoldIcons.ListRows,
                    checked = gov.showCompactPopupScrollHint,
                    onCheckedChange = { c -> UiPreferencesRepository.update(context) { it.copy(showCompactPopupScrollHint = c) } }
                )
            }
        }

        // 9. PDF & Documents Preferences
        if (groupVisible("pdf_prefs") && itemVisible("pdf_categories_link")) {
            TelegramSectionHeader("PDF & DOCUMENTS PREFERENCES")
            TelegramGroupedContainer {
                TelegramNavigationRow(
                    title = "PDF Categories & Tools",
                    subtitle = "Control PDF Reader, Editor, OCR & Converter visibility",
                    icon = SolarBoldIcons.Pdf,
                    onClick = { onNavigateRoute(SettingsRouteTarget.CATEGORIES_MANAGEMENT) }
                )
            }
        }

        // 10. JSON Viewer Preferences
        if (groupVisible("json_prefs") && itemVisible("json_viewer_link")) {
            TelegramSectionHeader("JSON VIEWER PREFERENCES")
            TelegramGroupedContainer {
                TelegramNavigationRow(
                    title = "JSON & Developer Tools",
                    subtitle = "Manage JSON Viewer Pro, Formatter, Validator & XML",
                    icon = SolarBoldIcons.CodeBrackets,
                    onClick = { onNavigateRoute(SettingsRouteTarget.TOOLS_MANAGEMENT) }
                )
            }
        }

        // 11. Backup Preferences
        if (groupVisible("backup_prefs")) {
            TelegramSectionHeader("BACKUP PREFERENCES")
            TelegramGroupedContainer {
                TelegramNavigationRow(
                    title = "Manage Mapping Source",
                    subtitle = "Switch or import custom mapping file",
                    icon = SolarBoldIcons.Layers,
                    onClick = { viewModel.openSourceDialog() },
                    showDivider = true,
                    testTag = "settings_manage_source"
                )
                TelegramNavigationRow(
                    title = "Restore Built-in Mapping",
                    subtitle = "Revert to default Askxtylishh.json",
                    icon = SolarBoldIcons.Restore,
                    onClick = { viewModel.restoreBuiltInMapping() },
                    showDivider = true,
                    testTag = "settings_restore_builtin"
                )
                TelegramNavigationRow(
                    title = "Merge Mapping",
                    subtitle = "Safely merge an incoming mapping into active mapping",
                    icon = SolarBoldIcons.Backup,
                    onClick = { viewModel.openMergeMappingDialog() },
                    testTag = "settings_merge_mapping"
                )
            }
        }

        // 12. Notifications
        if (groupVisible("notifications")) {
            TelegramSectionHeader("NOTIFICATIONS")
            TelegramGroupedContainer {
                TelegramSwitchRow(
                    title = "Backup Alerts",
                    subtitle = "Notify when exports or merges complete",
                    icon = SolarBoldIcons.Bell,
                    checked = gov.notificationsBackupAlerts,
                    onCheckedChange = { c -> UiPreferencesRepository.update(context) { it.copy(notificationsBackupAlerts = c) } },
                    showDivider = true
                )
                TelegramSwitchRow(
                    title = "Update & Release Alerts",
                    subtitle = "Show changelog & mapping update notices",
                    icon = SolarBoldIcons.Sparkle,
                    checked = gov.notificationsUpdateAlerts,
                    onCheckedChange = { c -> UiPreferencesRepository.update(context) { it.copy(notificationsUpdateAlerts = c) } }
                )
            }
        }

        // 13. Privacy & Security (Protected)
        if (groupVisible("privacy_security")) {
            TelegramSectionHeader("PRIVACY & SECURITY")
            TelegramGroupedContainer {
                TelegramNavigationRow(
                    title = "MetaTools Users",
                    subtitle = "Local Direct profile, discovery, privacy & controls",
                    icon = SolarBoldIcons.User,
                    onClick = onOpenMetaToolsUsers,
                    showDivider = true,
                    testTag = "settings_metatools_users"
                )
                if (itemVisible("privacy_hide_previews")) {
                    TelegramSwitchRow(
                        title = "Hide Sensitive Previews",
                        subtitle = "Keep recent previews discreet",
                        icon = SolarBoldIcons.EyeOff,
                        checked = gov.privacyHidePreviewsInRecents,
                        onCheckedChange = { c -> UiPreferencesRepository.update(context) { it.copy(privacyHidePreviewsInRecents = c) } },
                        showDivider = true
                    )
                }
                TelegramNavigationRow(
                    title = "Storage & Access Info",
                    subtitle = "Review local-first storage permissions & recovery safety",
                    icon = SolarBoldIcons.ShieldCheck,
                    onClick = { showStorageInfo = true },
                    testTag = "settings_storage_info"
                )
            }
        }

        // 14. Storage & Cache
        if (groupVisible("storage_cache") && itemVisible("clear_search_history")) {
            TelegramSectionHeader("STORAGE & CACHE")
            TelegramGroupedContainer {
                TelegramNavigationRow(
                    title = "Clear Search History",
                    subtitle = "Remove saved recent search queries",
                    icon = SolarBoldIcons.Trash,
                    onClick = {
                        viewModel.clearRecentSearches()
                        statusNotice = "Recent search history cleared."
                    },
                    testTag = "settings_clear_search_history"
                )
            }
        }

        // 15. Performance
        if (groupVisible("performance")) {
            TelegramSectionHeader("PERFORMANCE")
            TelegramGroupedContainer {
                TelegramNavigationRow(
                    title = "Performance Diagnostics",
                    subtitle = "Heap usage, cache metrics & stage timings",
                    icon = SolarBoldIcons.ChartBar,
                    onClick = { viewModel.openDiagnostics() },
                    showDivider = true,
                    testTag = "settings_performance_diagnostics"
                )
                TelegramNavigationRow(
                    title = "Animation Intensity",
                    subtitle = "Switch between Off, Reduced, or Standard motion",
                    valueText = gov.animationIntensity.label,
                    icon = SolarBoldIcons.Zap,
                    onClick = { onNavigateRoute(SettingsRouteTarget.PERSONALIZATION) }
                )
            }
        }

        // 16. Accessibility
        if (groupVisible("accessibility")) {
            TelegramSectionHeader("ACCESSIBILITY")
            TelegramGroupedContainer {
                TelegramSwitchRow(
                    title = "Haptic Feedback",
                    subtitle = "Subtle vibration confirmation on key actions",
                    icon = SolarBoldIcons.Accessibility,
                    checked = gov.hapticFeedbackEnabled,
                    onCheckedChange = { c -> UiPreferencesRepository.update(context) { it.copy(hapticFeedbackEnabled = c) } },
                    showDivider = true
                )
                TelegramNavigationRow(
                    title = "Interface Text Scale",
                    subtitle = "Adjust typography size across MetaTools",
                    valueText = "${(gov.textSizeScale * 100).toInt()}%",
                    icon = SolarBoldIcons.Document,
                    onClick = { onNavigateRoute(SettingsRouteTarget.PERSONALIZATION) }
                )
            }
        }

        // 17. Advanced Settings & Independent Recovery Actions
        if (groupVisible("advanced")) {
            TelegramSectionHeader("ADVANCED SETTINGS")
            TelegramGroupedContainer {
                TelegramNavigationRow(
                    title = "Settings Management",
                    subtitle = "Show or hide optional settings and groups",
                    valueText = if (gov.hiddenSettingIds.isEmpty() && gov.hiddenSettingGroupIds.isEmpty()) "All Shown" else "${gov.hiddenSettingIds.size + gov.hiddenSettingGroupIds.size} Hidden",
                    icon = SolarBoldIcons.Eye,
                    onClick = { onNavigateRoute(SettingsRouteTarget.SETTINGS_MANAGEMENT) },
                    showDivider = true,
                    testTag = "settings_management_row"
                )
                TelegramNavigationRow(
                    title = "Restore Default Appearance",
                    subtitle = "Theme variant, density, corners & scales only",
                    icon = SolarBoldIcons.Palette,
                    onClick = { pendingRecovery = RecoveryAction.APPEARANCE },
                    showDivider = true,
                    testTag = "settings_recovery_appearance"
                )
                TelegramNavigationRow(
                    title = "Restore Default Tool Visibility",
                    subtitle = "Re-enable all disabled tools",
                    icon = SolarBoldIcons.ToggleOn,
                    onClick = { pendingRecovery = RecoveryAction.TOOLS },
                    showDivider = true,
                    testTag = "settings_recovery_tools"
                )
                TelegramNavigationRow(
                    title = "Restore Default Settings Visibility",
                    subtitle = "Show all hidden settings & groups",
                    icon = SolarBoldIcons.Eye,
                    onClick = { pendingRecovery = RecoveryAction.SETTINGS },
                    showDivider = true,
                    testTag = "settings_recovery_settings"
                )
                TelegramNavigationRow(
                    title = "Restore Default Category Visibility",
                    subtitle = "Restore all Flags, Tools & PDF categories",
                    icon = SolarBoldIcons.Restore,
                    onClick = { pendingRecovery = RecoveryAction.CATEGORIES },
                    testTag = "settings_recovery_categories"
                )
            }
        }

        // 18. About MetaTools (Protected)
        if (groupVisible("about")) {
            TelegramSectionHeader("ABOUT METATOOLS")
            TelegramGroupedContainer {
                TelegramNavigationRow(
                    title = "MetaTools v${BuildConfig.VERSION_NAME}",
                    subtitle = "By Askxtylishh • All user data remains strictly local & preserved",
                    icon = SolarBoldIcons.InfoCircle,
                    onClick = { showStorageInfo = true },
                    testTag = "settings_about_metatools"
                )
            }
        }

        Spacer(Modifier.height(32.dp))
    }

    pendingRecovery?.let { action ->
        AlertDialog(
            onDismissRequest = { pendingRecovery = null },
            title = { Text(action.title) },
            text = { Text(action.message) },
            confirmButton = {
                TextButton(
                    onClick = {
                        when (action) {
                            RecoveryAction.APPEARANCE -> {
                                UiPreferencesRepository.restoreDefaultAppearance(context, syncEngine = true)
                                statusNotice = "Appearance restored to Default Dark."
                            }
                            RecoveryAction.TOOLS -> {
                                UiPreferencesRepository.restoreDefaultToolVisibility(context)
                                statusNotice = "All tools re-enabled."
                            }
                            RecoveryAction.SETTINGS -> {
                                UiPreferencesRepository.restoreDefaultSettingsVisibility(context)
                                statusNotice = "All settings and groups are now visible."
                            }
                            RecoveryAction.CATEGORIES -> {
                                UiPreferencesRepository.restoreDefaultCategoryVisibility(context)
                                statusNotice = "All categories restored."
                            }
                        }
                        pendingRecovery = null
                    }
                ) {
                    Text("Restore", color = theme.accent, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRecovery = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showStorageInfo) {
        AlertDialog(
            onDismissRequest = { showStorageInfo = false },
            title = { Text("MetaTools Privacy & Storage") },
            text = {
                Text(
                    "Version ${BuildConfig.VERSION_NAME} stores preferences locally in app-private storage (metatools_ui_governance.json). Disabling tools, hiding settings, hiding categories, or running any recovery action never deletes your files, flags, SubFlags, backups, or mappings."
                )
            },
            confirmButton = {
                TextButton(onClick = { showStorageInfo = false }) { Text("Done", color = theme.accent) }
            }
        )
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
            .clip(RoundedCornerShape(10.dp))
            .background(theme.cardHover)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            color = theme.textPrimary,
            fontFamily = theme.fontHeading,
            fontSize = theme.scaledSp(14.5f),
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Text(
            text = label,
            color = theme.textTertiary,
            fontSize = theme.scaledSp(10.5f),
            maxLines = 1
        )
    }
}
