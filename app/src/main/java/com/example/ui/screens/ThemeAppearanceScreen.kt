package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.theme.ThemeCategoryId
import com.example.data.theme.ThemeFeatureRegistry
import com.example.model.AppScreenTarget
import com.example.model.FontSlot
import com.example.ui.components.theme.*
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.ThemeViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun ThemeAppearanceScreen(
    themeViewModel: ThemeViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    initialCategory: ThemeCategoryId? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val theme = LocalMetaTheme.current

    val cfg by themeViewModel.editingConfig.collectAsStateWithLifecycle()
    val hasUnapplied by themeViewModel.hasUnappliedChanges.collectAsStateWithLifecycle()
    val livePreview by themeViewModel.livePreviewEnabled.collectAsStateWithLifecycle()
    val savedThemes by themeViewModel.savedThemes.collectAsStateWithLifecycle()
    val historyEntries by themeViewModel.historyEntries.collectAsStateWithLifecycle()
    val deviceFonts by themeViewModel.deviceFonts.collectAsStateWithLifecycle()
    val diagnostics by themeViewModel.diagnostics.collectAsStateWithLifecycle()
    val statusBanner by themeViewModel.statusBanner.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        themeViewModel.startEditing()
    }

    BackHandler(onBack = onBack)

    var searchQuery by remember { mutableStateOf("") }
    var expandedCategories by remember(initialCategory) {
        mutableStateOf(
            when {
                initialCategory != null -> setOf(initialCategory)
                cfg.settingsUi.expandFirstSectionByDefault -> setOf(ThemeCategoryId.PRESETS)
                else -> emptySet()
            }
        )
    }

    // Active Color Picker Modal state
    var colorPickerState by remember { mutableStateOf<Triple<String, Long, (Long) -> Unit>?>(null) }

    // Target states for Photo & Font pickers
    var pendingPhotoTarget by remember { mutableStateOf(AppScreenTarget.GLOBAL) }
    var pendingFontSlot by remember { mutableStateOf(FontSlot.GLOBAL) }
    var pendingJsonPayload by remember { mutableStateOf("") }

    // 1. Zero-Permission Android Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            themeViewModel.importPhoto(uri, pendingPhotoTarget)
        }
    }

    // 2. Gallery / SAF OpenDocument Fallback for Photo
    val safPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            themeViewModel.importPhoto(uri, pendingPhotoTarget)
        }
    }

    // 3. SAF OpenDocument for Custom Fonts (.ttf / .otf)
    val fontPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            themeViewModel.importFont(uri, pendingFontSlot)
        }
    }

    // 4. SAF CreateDocument / OpenDocument for Theme JSON Export & Import
    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null && pendingJsonPayload.isNotEmpty()) {
            scope.launch(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                        it.write(pendingJsonPayload)
                    }
                }
            }
            Toast.makeText(context, "Theme JSON exported", Toast.LENGTH_SHORT).show()
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val raw = runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
                if (!raw.isNullOrBlank()) {
                    themeViewModel.importThemeJson(raw, applyImmediately = false)
                }
            }
        }
    }

    val matchingCategories = remember(searchQuery) {
        ThemeFeatureRegistry.matchingCategories(searchQuery)
    }
    val searchMatches = remember(searchQuery) {
        ThemeFeatureRegistry.searchFeatures(searchQuery)
    }

    fun toggleCategory(cat: ThemeCategoryId) {
        expandedCategories = if (cat in expandedCategories) {
            expandedCategories - cat
        } else if (cfg.settingsUi.collapseOtherAccordionsOnExpand) {
            setOf(cat)
        } else {
            expandedCategories + cat
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("theme_appearance_screen")
    ) {
        // Sticky Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(theme.card.copy(alpha = 0.92f))
                .border(0.5.dp, theme.border)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(40.dp).testTag("theme_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to Settings",
                    tint = theme.textPrimary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Themes & Appearance",
                    color = theme.textPrimary,
                    fontFamily = theme.fontHeading,
                    fontSize = theme.scaledSp(17f),
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "500 customizations • 20 categories • ${cfg.themeName}",
                    color = theme.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 1
                )
            }
            IconButton(
                onClick = { themeViewModel.restoreDefaultTheme() },
                modifier = Modifier.size(40.dp).testTag("theme_restore_default_button")
            ) {
                Icon(
                    imageVector = Icons.Default.RestartAlt,
                    contentDescription = "Restore Default Black & White Theme",
                    tint = theme.accent
                )
            }
        }

        // Sticky Live Preview & Apply / Cancel Action Bar
        if (cfg.settingsUi.stickyApplyBarEnabled) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(theme.background.copy(alpha = 0.85f))
                    .border(0.5.dp, theme.border)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { themeViewModel.setLivePreview(!livePreview) }
                ) {
                    Checkbox(
                        checked = livePreview,
                        onCheckedChange = { themeViewModel.setLivePreview(it) },
                        colors = CheckboxDefaults.colors(checkedColor = theme.checkboxActive)
                    )
                    Text(
                        text = if (livePreview) "Live Preview ON" else "Preview OFF",
                        color = if (livePreview) theme.accent else theme.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (hasUnapplied) {
                        OutlinedButton(
                            onClick = { themeViewModel.cancelDraft() },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier.testTag("theme_cancel_button")
                        ) {
                            Text("Cancel", color = theme.textSecondary, fontSize = 12.sp)
                        }
                    }
                    Button(
                        onClick = { themeViewModel.applyDraft() },
                        enabled = hasUnapplied,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(theme.buttonRadius),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = theme.buttonBg,
                            contentColor = theme.buttonContent
                        ),
                        modifier = Modifier.testTag("theme_apply_button")
                    ) {
                        Text(if (hasUnapplied) "Apply" else "Applied", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Status Feedback Banner
        statusBanner?.let { msg ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(theme.accentContainer)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(msg, color = theme.accent, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                IconButton(onClick = { themeViewModel.dismissBanner() }, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = theme.accent, modifier = Modifier.size(16.dp))
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("theme_appearance_list"),
            contentPadding = PaddingValues(horizontal = theme.screenHorizontalPadding, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Current Theme Summary Card
            if (cfg.settingsUi.showActiveThemeSummaryCard) {
                item(key = "active_theme_summary") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(theme.cardRadius))
                            .background(theme.cardContainerColor())
                            .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("CURRENT THEME", color = theme.textTertiary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                            Text(cfg.themeName, color = theme.textPrimary, fontFamily = theme.fontHeading, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Text(
                                text = "Contrast ${theme.contrastAudit.summary} • Photo: ${cfg.background.globalPhoto.sourceDisplayName ?: "None"}",
                                color = theme.textSecondary,
                                fontSize = 11.5.sp
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            listOf(
                                cfg.colors.backgroundColor,
                                cfg.colors.cardColor,
                                cfg.colors.primaryTextColor,
                                cfg.colors.accentColor
                            ).forEach { col ->
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(Color(col))
                                        .border(1.dp, theme.borderHighlight, CircleShape)
                                )
                            }
                        }
                    }
                }
            }

            // Search Bar across all 500 Theme Features
            if (cfg.settingsUi.showSearchBarInAppearance) {
                item(key = "theme_search_bar") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(theme.searchHeight)
                            .clip(RoundedCornerShape(theme.searchRadius))
                            .background(theme.cardContainerColor())
                            .border(1.dp, theme.border, RoundedCornerShape(theme.searchRadius))
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Search, contentDescription = null, tint = theme.textSecondary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (searchQuery.isEmpty()) {
                                Text("Search 500 theme settings (photo, font, toolbar, blur...)", color = theme.textTertiary, fontSize = 12.5.sp, maxLines = 1)
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = TextStyle(color = theme.textPrimary, fontSize = 13.5.sp, fontFamily = theme.fontInput),
                                cursorBrush = SolidColor(theme.accent),
                                modifier = Modifier.fillMaxWidth().testTag("theme_settings_search_input")
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear", tint = theme.textSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            if (searchQuery.isNotBlank()) {
                item(key = "theme_search_count") {
                    Text(
                        text = "${searchMatches.size} matching theme settings across ${matchingCategories.size} categories",
                        color = theme.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // All 20 Expandable Categories
            ThemeCategoryId.entries.filter { it in matchingCategories }.forEach { category ->
                item(key = "cat_${category.name}") {
                    val isExp = if (searchQuery.isNotBlank()) true else category in expandedCategories
                    val matchedInCat = if (searchQuery.isNotBlank()) {
                        searchMatches.filter { it.category == category }
                    } else {
                        emptyList()
                    }
                    ThemeAccordionCategory(
                        title = "${category.index}. ${category.title}",
                        subtitle = category.subtitle,
                        icon = iconForCategory(category),
                        badgeText = "25",
                        expanded = isExp,
                        onToggle = { toggleCategory(category) },
                        onResetSection = { themeViewModel.resetSection(category) },
                        testTag = "theme_category_${category.name.lowercase()}"
                    ) {
                        if (matchedInCat.isNotEmpty()) {
                            ThemeSearchMatchedChips(matchedInCat)
                        }
                        RenderCategoryBody(
                            category = category,
                            cfg = cfg,
                            deviceFonts = deviceFonts,
                            savedThemes = savedThemes,
                            historyEntries = historyEntries,
                            diagnostics = diagnostics,
                            viewModel = themeViewModel,
                            onPickPhotoPicker = { target ->
                                pendingPhotoTarget = target
                                photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            onPickPhotoSaf = { target ->
                                pendingPhotoTarget = target
                                safPhotoLauncher.launch(arrayOf("image/*"))
                            },
                            onImportFont = { slot ->
                                pendingFontSlot = slot
                                fontPickerLauncher.launch(arrayOf("font/*", "application/x-font-ttf", "application/x-font-opentype", "application/octet-stream", "*/*"))
                            },
                            onPickColorToken = { title, currentArgb, callback ->
                                colorPickerState = Triple(title, currentArgb, callback)
                            },
                            onExportThemeJson = {
                                pendingJsonPayload = themeViewModel.exportThemeJson()
                                exportJsonLauncher.launch("metatools_theme.json")
                            },
                            onExportAllBackup = {
                                pendingJsonPayload = themeViewModel.exportFullBackupJson()
                                exportJsonLauncher.launch("metatools_themes_backup.json")
                            },
                            onShareThemeJson = {
                                val json = themeViewModel.exportThemeJson()
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, json)
                                }
                                context.startActivity(Intent.createChooser(intent, "Share MetaTools Theme JSON"))
                            },
                            onImportThemeFile = {
                                importJsonLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
                            }
                        )
                    }
                }
            }
        }
    }

    // Color Picker Dialog Overlay
    colorPickerState?.let { (label, initialCol, onPicked) ->
        ThemeColorPickerDialog(
            title = label,
            initialColorArgb = initialCol,
            contrastReferenceArgb = cfg.colors.backgroundColor,
            onDismiss = { colorPickerState = null },
            onColorSelected = { selected ->
                onPicked(selected)
                colorPickerState = null
            }
        )
    }
}

@Composable
private fun RenderCategoryBody(
    category: ThemeCategoryId,
    cfg: com.example.model.MetaThemeConfig,
    deviceFonts: List<com.example.model.RegisteredFontEntry>,
    savedThemes: List<com.example.model.SavedCustomTheme>,
    historyEntries: List<com.example.model.ThemeHistoryEntry>,
    diagnostics: com.example.model.ThemeDiagnosticsSnapshot,
    viewModel: ThemeViewModel,
    onPickPhotoPicker: (AppScreenTarget) -> Unit,
    onPickPhotoSaf: (AppScreenTarget) -> Unit,
    onImportFont: (FontSlot) -> Unit,
    onPickColorToken: (String, Long, (Long) -> Unit) -> Unit,
    onExportThemeJson: () -> Unit,
    onExportAllBackup: () -> Unit,
    onShareThemeJson: () -> Unit,
    onImportThemeFile: () -> Unit
) {
    when (category) {
        ThemeCategoryId.PRESETS -> ThemePresetsSectionContent(cfg, viewModel)
        ThemeCategoryId.BACKGROUND -> ThemeBackgroundAndPhotoContent(cfg, viewModel, onPickPhotoPicker, onPickPhotoSaf, onPickColorToken)
        ThemeCategoryId.COLORS -> ThemeColorsSectionContent(cfg, viewModel, onPickColorToken)
        ThemeCategoryId.FONTS -> ThemeCustomFontContent(cfg, deviceFonts, viewModel, onImportFont)
        ThemeCategoryId.APP_BAR -> ThemeAppBarSectionContent(cfg, viewModel, onPickColorToken)
        ThemeCategoryId.BOTTOM_NAV -> ThemeBottomNavSectionContent(cfg, viewModel, onPickColorToken)
        ThemeCategoryId.CARDS -> ThemeCardsAndButtonsAndIconsContent("CARDS", cfg, viewModel, onPickColorToken)
        ThemeCategoryId.BUTTONS -> ThemeCardsAndButtonsAndIconsContent("BUTTONS", cfg, viewModel, onPickColorToken)
        ThemeCategoryId.ICONS -> ThemeCardsAndButtonsAndIconsContent("ICONS", cfg, viewModel, onPickColorToken)
        ThemeCategoryId.DIALOGS -> ThemeDialogsSearchControlsContent("DIALOGS", cfg, viewModel, onPickColorToken)
        ThemeCategoryId.SEARCH_UI -> ThemeDialogsSearchControlsContent("SEARCH", cfg, viewModel, onPickColorToken)
        ThemeCategoryId.CONTROLS -> ThemeDialogsSearchControlsContent("CONTROLS", cfg, viewModel, onPickColorToken)
        ThemeCategoryId.ANIMATIONS -> ThemeDialogsSearchControlsContent("ANIMATIONS", cfg, viewModel, onPickColorToken)
        ThemeCategoryId.LAYOUT -> ThemeDialogsSearchControlsContent("LAYOUT", cfg, viewModel, onPickColorToken)
        ThemeCategoryId.SYSTEM_BARS -> ThemeDialogsSearchControlsContent("SYSTEM_BARS", cfg, viewModel, onPickColorToken)
        ThemeCategoryId.MANAGEMENT -> ThemeManagementAndAdvancedContent("MANAGEMENT", cfg, savedThemes, historyEntries, diagnostics, viewModel, onExportThemeJson, onExportAllBackup, onShareThemeJson, onImportThemeFile)
        ThemeCategoryId.ACCESSIBILITY -> ThemeManagementAndAdvancedContent("ACCESSIBILITY", cfg, savedThemes, historyEntries, diagnostics, viewModel, onExportThemeJson, onExportAllBackup, onShareThemeJson, onImportThemeFile)
        ThemeCategoryId.SETTINGS_UI -> ThemeManagementAndAdvancedContent("SETTINGS_UI", cfg, savedThemes, historyEntries, diagnostics, viewModel, onExportThemeJson, onExportAllBackup, onShareThemeJson, onImportThemeFile)
        ThemeCategoryId.ADVANCED -> ThemeManagementAndAdvancedContent("ADVANCED", cfg, savedThemes, historyEntries, diagnostics, viewModel, onExportThemeJson, onExportAllBackup, onShareThemeJson, onImportThemeFile)
        ThemeCategoryId.PERFORMANCE -> ThemeManagementAndAdvancedContent("PERFORMANCE", cfg, savedThemes, historyEntries, diagnostics, viewModel, onExportThemeJson, onExportAllBackup, onShareThemeJson, onImportThemeFile)
    }
}

private fun iconForCategory(category: ThemeCategoryId): ImageVector = when (category) {
    ThemeCategoryId.PRESETS -> Icons.Default.Palette
    ThemeCategoryId.BACKGROUND -> Icons.Default.Wallpaper
    ThemeCategoryId.COLORS -> Icons.Default.ColorLens
    ThemeCategoryId.FONTS -> Icons.Default.FontDownload
    ThemeCategoryId.APP_BAR -> Icons.Default.ViewDay
    ThemeCategoryId.BOTTOM_NAV -> Icons.Default.SpaceDashboard
    ThemeCategoryId.CARDS -> Icons.Default.ViewAgenda
    ThemeCategoryId.BUTTONS -> Icons.Default.SmartButton
    ThemeCategoryId.ICONS -> Icons.Default.Widgets
    ThemeCategoryId.DIALOGS -> Icons.Default.Layers
    ThemeCategoryId.SEARCH_UI -> Icons.Default.Search
    ThemeCategoryId.CONTROLS -> Icons.Default.ToggleOn
    ThemeCategoryId.ANIMATIONS -> Icons.Default.Animation
    ThemeCategoryId.LAYOUT -> Icons.Default.ViewCompact
    ThemeCategoryId.SYSTEM_BARS -> Icons.Default.StayCurrentPortrait
    ThemeCategoryId.MANAGEMENT -> Icons.Default.SaveAlt
    ThemeCategoryId.ACCESSIBILITY -> Icons.Default.AccessibilityNew
    ThemeCategoryId.SETTINGS_UI -> Icons.Default.Tune
    ThemeCategoryId.ADVANCED -> Icons.Default.Code
    ThemeCategoryId.PERFORMANCE -> Icons.Default.Speed
}
