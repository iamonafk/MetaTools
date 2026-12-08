package com.example.ui.components.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.theme.ThemeStorageRepository
import com.example.model.*
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.ThemeViewModel
import kotlin.math.roundToInt

/**
 * Categories 10-15: Dialogs, Search UI, Controls, Animations/Motion, Layout/Spacing, System Bars.
 */
@Composable
fun ThemeDialogsSearchControlsContent(
    mode: String, // DIALOGS | SEARCH | CONTROLS | ANIMATIONS | LAYOUT | SYSTEM_BARS
    cfg: MetaThemeConfig,
    viewModel: ThemeViewModel,
    onPickColorToken: (String, Long, (Long) -> Unit) -> Unit
) {
    val theme = LocalMetaTheme.current
    when (mode) {
        "DIALOGS" -> {
            val d = cfg.dialogs
            fun upd(b: (DialogSheetConfig) -> DialogSheetConfig) = viewModel.updateDraft { it.copy(dialogs = b(it.dialogs)) }
            ThemeChoiceChipsRow("PREFERRED MODAL STYLE", DialogPositionStyle.entries.map { it to it.label }, d.preferredPosition) { p -> upd { it.copy(preferredPosition = p) } }
            ThemeSliderRow("Dialog Corner Radius", "${d.cornerRadiusDp} dp", d.cornerRadiusDp.toFloat(), 4f..28f, { v -> upd { it.copy(cornerRadiusDp = v.roundToInt()) } })
            ThemeSliderRow("Dialog Inner Padding", "${d.paddingDp} dp", d.paddingDp.toFloat(), 12f..32f, { v -> upd { it.copy(paddingDp = v.roundToInt()) } })
            ThemeSliderRow("Backdrop Scrim Opacity", "${(d.scrimAlpha * 100).toInt()}%", d.scrimAlpha, 0.2f..0.92f, { v -> upd { it.copy(scrimAlpha = v) } })
            ThemeSliderRow("Dialog Transparency", "${(d.transparency * 100).toInt()}%", d.transparency, 0.5f..1.0f, { v -> upd { it.copy(transparency = v) } })
            ThemeColorSwatchRow("Dialog Surface Color", d.backgroundColorOverride ?: cfg.colors.dialogColor) {
                onPickColorToken("Dialog Surface", d.backgroundColorOverride ?: cfg.colors.dialogColor) { col -> upd { it.copy(backgroundColorOverride = col) } }
            }
            ThemeToggleRow("Show Dialog Borders", null, d.showBorder) { en -> upd { it.copy(showBorder = en) } }
            ThemeToggleRow("Show Bottom Sheet Handle", null, d.showDragHandle) { en -> upd { it.copy(showDragHandle = en) } }
            ThemeToggleRow("Animate Dialog Enter/Exit", null, d.animateEnterExit) { en -> upd { it.copy(animateEnterExit = en) } }
        }

        "SEARCH" -> {
            val s = cfg.searchUi
            fun upd(b: (SearchUiConfig) -> SearchUiConfig) = viewModel.updateDraft { it.copy(searchUi = b(it.searchUi)) }
            ThemeChoiceChipsRow("SEARCH FIELD SHAPE", SearchFieldShape.entries.map { it to it.label }, s.shapeStyle) { sh -> upd { it.copy(shapeStyle = sh) } }
            ThemeChoiceChipsRow("MATCH HIGHLIGHT STYLE", SearchResultHighlightStyle.entries.map { it to it.label }, s.highlightStyle) { hs -> upd { it.copy(highlightStyle = hs) } }
            ThemeSliderRow("Search Height", "${s.heightDp} dp", s.heightDp.toFloat(), 40f..64f, { v -> upd { it.copy(heightDp = v.roundToInt()) } })
            ThemeSliderRow("Search Radius", "${s.cornerRadiusDp} dp", s.cornerRadiusDp.toFloat(), 4f..30f, { v -> upd { it.copy(cornerRadiusDp = v.roundToInt()) } })
            ThemeColorSwatchRow("Search Background", s.backgroundColorOverride ?: cfg.colors.cardColor) {
                onPickColorToken("Search Background", s.backgroundColorOverride ?: cfg.colors.cardColor) { col -> upd { it.copy(backgroundColorOverride = col) } }
            }
            ThemeColorSwatchRow("Highlight Color", s.highlightColorOverride ?: cfg.colors.searchHighlightColor) {
                onPickColorToken("Search Highlight", s.highlightColorOverride ?: cfg.colors.searchHighlightColor) { col -> upd { it.copy(highlightColorOverride = col) } }
            }
            ThemeToggleRow("Show Recent Search Chips", null, s.showRecentSearchChips) { en -> upd { it.copy(showRecentSearchChips = en) } }
            ThemeToggleRow("Show Search Field Border", null, s.showBorder) { en -> upd { it.copy(showBorder = en) } }
            ThemeToggleRow("Compact Search Bar", null, s.compactSearchBar) { en -> upd { it.copy(compactSearchBar = en) } }
        }

        "CONTROLS" -> {
            val ct = cfg.controls
            fun upd(b: (ControlsStyleConfig) -> ControlsStyleConfig) = viewModel.updateDraft { it.copy(controls = b(it.controls)) }
            ThemeChoiceChipsRow("SWITCH THUMB STYLE", SwitchThumbStyle.entries.map { it to it.label }, ct.switchThumbStyle) { ts -> upd { it.copy(switchThumbStyle = ts) } }
            ThemeColorSwatchRow("Switch Active Track", ct.switchActiveTrackOverride ?: cfg.colors.switchColor) {
                onPickColorToken("Switch Track", ct.switchActiveTrackOverride ?: cfg.colors.switchColor) { col -> upd { it.copy(switchActiveTrackOverride = col) } }
            }
            ThemeColorSwatchRow("Slider Active Track", ct.sliderActiveTrackOverride ?: cfg.colors.sliderColor) {
                onPickColorToken("Slider Active", ct.sliderActiveTrackOverride ?: cfg.colors.sliderColor) { col -> upd { it.copy(sliderActiveTrackOverride = col) } }
            }
            ThemeColorSwatchRow("Progress Indicator Color", ct.progressActiveOverride ?: cfg.colors.progressColor) {
                onPickColorToken("Progress Color", ct.progressActiveOverride ?: cfg.colors.progressColor) { col -> upd { it.copy(progressActiveOverride = col) } }
            }
            ThemeSliderRow("Chip Corner Radius", "${ct.chipRadiusDp} dp", ct.chipRadiusDp.toFloat(), 4f..20f, { v -> upd { it.copy(chipRadiusDp = v.roundToInt()) } })
            ThemeSliderRow("Minimum Touch Target", "${ct.controlMinTouchTargetDp} dp", ct.controlMinTouchTargetDp.toFloat(), 48f..64f, { v -> upd { it.copy(controlMinTouchTargetDp = v.roundToInt()) } })
            ThemeToggleRow("Haptic Toggle Feedback", null, ct.hapticFeedbackOnToggle) { en -> upd { it.copy(hapticFeedbackOnToggle = en) } }
        }

        "ANIMATIONS" -> {
            val an = cfg.animations
            fun upd(b: (AnimationMotionConfig) -> AnimationMotionConfig) = viewModel.updateDraft { it.copy(animations = b(it.animations)) }
            ThemeToggleRow("Performance Mode", "Disables blur & heavy motion for zero lag", an.performanceMode) { en -> upd { it.copy(performanceMode = en) } }
            ThemeToggleRow("Enable UI Animations", null, an.animationsEnabled) { en -> upd { it.copy(animationsEnabled = en) } }
            ThemeToggleRow("Reduced Motion", "Accessibility friendly instant transitions", an.reducedMotion) { en -> upd { it.copy(reducedMotion = en) } }
            ThemeChoiceChipsRow("SCREEN TRANSITION STYLE", TransitionMotionStyle.entries.map { it to it.label }, an.screenTransitionStyle) { st -> upd { it.copy(screenTransitionStyle = st) } }
            ThemeSliderRow("Duration Scale", String.format("%.2fx", an.durationMultiplier), an.durationMultiplier, 0.25f..2.0f, { v -> upd { it.copy(durationMultiplier = v) } })
            ThemeToggleRow("Card Expand/Collapse Animation", null, an.cardExpandAnimation) { en -> upd { it.copy(cardExpandAnimation = en) } }
            ThemeToggleRow("Tab Switch Animation", null, an.tabSwitchAnimation) { en -> upd { it.copy(tabSwitchAnimation = en) } }
            ThemeToggleRow("Ripple Touch Feedback", null, an.rippleEffectEnabled) { en -> upd { it.copy(rippleEffectEnabled = en) } }
        }

        "LAYOUT" -> {
            val l = cfg.layout
            fun upd(b: (LayoutSpacingConfig) -> LayoutSpacingConfig) = viewModel.updateDraft { it.copy(layout = b(it.layout)) }
            ThemeChoiceChipsRow("LAYOUT DENSITY PRESET", LayoutDensityMode.entries.map { it to it.label }, l.densityMode) { dm -> upd { it.copy(densityMode = dm) } }
            ThemeSliderRow("Screen Horizontal Margin", "${l.screenPaddingHorizontalDp} dp", l.screenPaddingHorizontalDp.toFloat(), 8f..28f, { v -> upd { it.copy(screenPaddingHorizontalDp = v.roundToInt()) } })
            ThemeSliderRow("Section Spacing", "${l.sectionSpacingDp} dp", l.sectionSpacingDp.toFloat(), 8f..28f, { v -> upd { it.copy(sectionSpacingDp = v.roundToInt()) } })
            ThemeSliderRow("Global Radius Multiplier", String.format("%.2fx", l.cornerRadiusScale), l.cornerRadiusScale, 0.4f..1.8f, { v -> upd { it.copy(cornerRadiusScale = v) } })
            ThemeSliderRow("Border Thickness Scale", String.format("%.2fx", l.borderThicknessScale), l.borderThicknessScale, 0.5f..2.0f, { v -> upd { it.copy(borderThicknessScale = v) } })
            ThemeSliderRow("Divider Opacity", "${(l.dividerOpacity * 100).toInt()}%", l.dividerOpacity, 0.1f..1.0f, { v -> upd { it.copy(dividerOpacity = v) } })
            ThemeToggleRow("Center Wide Content on Tablets", null, l.tabletCenterContent) { en -> upd { it.copy(tabletCenterContent = en) } }
        }

        "SYSTEM_BARS" -> {
            val sb = cfg.systemBars
            fun upd(b: (SystemBarConfig) -> SystemBarConfig) = viewModel.updateDraft { it.copy(systemBars = b(it.systemBars)) }
            ThemeToggleRow("Match Status Bar to Toolbar", null, sb.matchToolbarColorForStatusBar) { en -> upd { it.copy(matchToolbarColorForStatusBar = en) } }
            ThemeToggleRow("Match Nav Bar to Bottom Nav", null, sb.matchBottomNavColorForNavBar) { en -> upd { it.copy(matchBottomNavColorForNavBar = en) } }
            ThemeToggleRow("Transparent Status Overlay", null, sb.transparentStatusBarOverlay) { en -> upd { it.copy(transparentStatusBarOverlay = en) } }
            ThemeToggleRow("Transparent Nav Overlay", null, sb.transparentNavBarOverlay) { en -> upd { it.copy(transparentNavBarOverlay = en) } }
            ThemeToggleRow("Enforce Readable System Icons", "Auto-switches light/dark status icons from luminance", sb.enforceReadableBarIcons) { en -> upd { it.copy(enforceReadableBarIcons = en) } }
            ThemeToggleRow("Follow System Dark/Light Mode", "Automatically switches theme when Android night mode flips", sb.followSystemDarkMode) { en -> upd { it.copy(followSystemDarkMode = en) } }
            ThemeColorSwatchRow("Custom Status Bar Color", sb.statusBarColorOverride ?: cfg.colors.toolbarColor) {
                onPickColorToken("Status Bar Color", sb.statusBarColorOverride ?: cfg.colors.toolbarColor) { col ->
                    upd { it.copy(statusBarColorOverride = col, matchToolbarColorForStatusBar = false) }
                }
            }
            ThemeColorSwatchRow("Custom Nav Bar Color", sb.navigationBarColorOverride ?: cfg.colors.navigationColor) {
                onPickColorToken("Nav Bar Color", sb.navigationBarColorOverride ?: cfg.colors.navigationColor) { col ->
                    upd { it.copy(navigationBarColorOverride = col, matchBottomNavColorForNavBar = false) }
                }
            }
        }
    }
}

/**
 * Category 16 (Theme Management), Category 17 (Accessibility), Category 18 (Settings UI),
 * Category 19 (Advanced Customization + Screen Overrides + Raw JSON), Category 20 (Perf & Diagnostics).
 */
@Composable
fun ThemeManagementAndAdvancedContent(
    mode: String, // MANAGEMENT | ACCESSIBILITY | SETTINGS_UI | ADVANCED | PERFORMANCE
    cfg: MetaThemeConfig,
    savedThemes: List<SavedCustomTheme>,
    historyEntries: List<ThemeHistoryEntry>,
    diagnostics: ThemeDiagnosticsSnapshot,
    viewModel: ThemeViewModel,
    onExportThemeJsonClick: () -> Unit,
    onExportAllBackupClick: () -> Unit,
    onShareThemeJsonClick: () -> Unit,
    onImportThemeFileClick: () -> Unit
) {
    val theme = LocalMetaTheme.current
    when (mode) {
        "MANAGEMENT" -> {
            var newThemeName by remember { mutableStateOf("") }
            var showJsonPasteDialog by remember { mutableStateOf(false) }

            // Save Custom Theme
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(theme.background)
                        .border(1.dp, theme.border, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    if (newThemeName.isEmpty()) {
                        Text("Custom theme name...", color = theme.textTertiary, fontSize = 13.sp)
                    }
                    BasicTextField(
                        value = newThemeName,
                        onValueChange = { newThemeName = it },
                        singleLine = true,
                        textStyle = TextStyle(color = theme.textPrimary, fontSize = 13.sp),
                        cursorBrush = SolidColor(theme.accent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Button(
                    onClick = {
                        viewModel.saveCustomTheme(newThemeName)
                        newThemeName = ""
                    },
                    shape = RoundedCornerShape(theme.buttonRadius),
                    colors = ButtonDefaults.buttonColors(containerColor = theme.buttonBg, contentColor = theme.buttonContent)
                ) {
                    Text("Save Theme", fontSize = 12.sp)
                }
            }

            // Export / Share / Import JSON
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onExportThemeJsonClick, modifier = Modifier.weight(1f), shape = RoundedCornerShape(theme.buttonRadius)) {
                    Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp), tint = theme.textPrimary)
                    Spacer(Modifier.width(4.dp))
                    Text("Export JSON", color = theme.textPrimary, fontSize = 11.5.sp)
                }
                OutlinedButton(onClick = onShareThemeJsonClick, modifier = Modifier.weight(1f), shape = RoundedCornerShape(theme.buttonRadius)) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp), tint = theme.textPrimary)
                    Spacer(Modifier.width(4.dp))
                    Text("Share", color = theme.textPrimary, fontSize = 11.5.sp)
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onImportThemeFileClick, modifier = Modifier.weight(1f), shape = RoundedCornerShape(theme.buttonRadius)) {
                    Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp), tint = theme.textPrimary)
                    Spacer(Modifier.width(4.dp))
                    Text("Import File", color = theme.textPrimary, fontSize = 11.5.sp)
                }
                OutlinedButton(onClick = { showJsonPasteDialog = true }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(theme.buttonRadius)) {
                    Text("Paste JSON", color = theme.textPrimary, fontSize = 11.5.sp)
                }
            }
            OutlinedButton(onClick = onExportAllBackupClick, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(theme.buttonRadius)) {
                Text("Backup All Saved Themes JSON", color = theme.accent, fontSize = 12.sp)
            }

            // Scheduled Auto Switch
            ThemeToggleRow(
                title = "Scheduled Auto Theme Switch",
                subtitle = "Day (${cfg.schedule.dayStartHour}:00) vs Night (${cfg.schedule.nightStartHour}:00)",
                checked = cfg.schedule.scheduledAutoSwitchEnabled
            ) { en ->
                viewModel.updateDraft { it.copy(schedule = it.schedule.copy(scheduledAutoSwitchEnabled = en)) }
            }
            if (cfg.schedule.scheduledAutoSwitchEnabled) {
                ThemeSliderRow("Day Start Hour", "${cfg.schedule.dayStartHour}:00", cfg.schedule.dayStartHour.toFloat(), 4f..11f, { v ->
                    viewModel.updateDraft { it.copy(schedule = it.schedule.copy(dayStartHour = v.roundToInt())) }
                })
                ThemeSliderRow("Night Start Hour", "${cfg.schedule.nightStartHour}:00", cfg.schedule.nightStartHour.toFloat(), 16f..23f, { v ->
                    viewModel.updateDraft { it.copy(schedule = it.schedule.copy(nightStartHour = v.roundToInt())) }
                })
            }

            // Saved Themes Gallery
            Text("SAVED CUSTOM THEMES (${savedThemes.size})", color = theme.textTertiary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            if (savedThemes.isEmpty()) {
                ThemeSectionSubtleNote("No saved custom themes yet. Save your current look above.")
            } else {
                savedThemes.forEach { st ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(theme.background.copy(alpha = 0.55f))
                            .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                            .clickable { viewModel.applySavedTheme(st.id) }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(st.name, color = theme.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("Preset base: ${st.config.presetId.displayName}", color = theme.textTertiary, fontSize = 10.5.sp)
                        }
                        IconButton(onClick = { viewModel.toggleFavoriteSavedTheme(st.id) }, modifier = Modifier.size(30.dp)) {
                            Icon(if (st.isFavorite) Icons.Default.Star else Icons.Default.StarBorder, contentDescription = "Favorite", tint = theme.accent, modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = { viewModel.duplicateSavedTheme(st.id) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate", tint = theme.textSecondary, modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = { viewModel.deleteSavedTheme(st.id) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = theme.errorColor, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // History Timeline
            if (historyEntries.isNotEmpty()) {
                Text("THEME HISTORY TIMELINE (${historyEntries.size})", color = theme.textTertiary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                historyEntries.take(8).forEach { hist ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(theme.background.copy(alpha = 0.4f))
                            .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                            .clickable { viewModel.restoreHistory(hist.id) }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(hist.label, color = theme.textPrimary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Icon(Icons.Default.Restore, contentDescription = "Restore snapshot", tint = theme.accent, modifier = Modifier.size(16.dp))
                    }
                }
            }

            if (showJsonPasteDialog) {
                ThemeJsonImportDialog(
                    initialJson = ThemeStorageRepository.exportThemeJson(cfg),
                    onDismiss = { showJsonPasteDialog = false },
                    onImport = { raw ->
                        viewModel.importThemeJson(raw, applyImmediately = false)
                        showJsonPasteDialog = false
                    }
                )
            }
        }

        "ACCESSIBILITY" -> {
            val ac = cfg.accessibility
            fun upd(b: (AccessibilityConfig) -> AccessibilityConfig) = viewModel.updateDraft { it.copy(accessibility = b(it.accessibility)) }

            val audit = theme.contrastAudit
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (audit.isLowContrastWarning) theme.errorColor.copy(alpha = 0.14f) else theme.accentContainer)
                    .border(1.dp, if (audit.isLowContrastWarning) theme.errorColor else theme.accent, RoundedCornerShape(10.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("WCAG Contrast Audit", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(audit.summary, color = if (audit.isLowContrastWarning) theme.errorColor else theme.accent, fontSize = 11.5.sp)
                }
                if (audit.isLowContrastWarning) {
                    TextButton(onClick = {
                        viewModel.updateDraft { c ->
                            c.copy(
                                colors = c.colors.copy(primaryTextColor = if (c.isLightTheme) 0xFF111111L else 0xFFFFFFFFL),
                                accessibility = c.accessibility.copy(extraContrastTextBoost = true)
                            )
                        }
                    }) {
                        Text("Fix", color = theme.accent, fontWeight = FontWeight.Bold)
                    }
                }
            }

            ThemeToggleRow("High Contrast Mode", "WCAG AAA crisp outlines and maximum legibility", ac.highContrastMode) { en -> upd { it.copy(highContrastMode = en) } }
            ThemeToggleRow("Large Text Mode", "Scales typography cleanly without clipping", ac.largeTextMode) { en -> upd { it.copy(largeTextMode = en) } }
            ThemeToggleRow("Extra Text Contrast Boost", null, ac.extraContrastTextBoost) { en -> upd { it.copy(extraContrastTextBoost = en) } }
            ThemeToggleRow("Reduce Transparency", "Solidifies translucent surfaces and bars", ac.reduceTransparency) { en -> upd { it.copy(reduceTransparency = en) } }
            ThemeToggleRow("Reduce Blur Effects", null, ac.reduceBlur) { en -> upd { it.copy(reduceBlur = en) } }
            ThemeToggleRow("Larger Touch Targets (52dp+)", null, ac.largerTouchTargets) { en -> upd { it.copy(largerTouchTargets = en) } }
            ThemeToggleRow("Auto Dark Overlay on Photo", null, ac.autoDarkOverlayOnPhoto) { en -> upd { it.copy(autoDarkOverlayOnPhoto = en) } }
            ThemeToggleRow("Auto-Fix Low Contrast Buttons", null, ac.autoFixLowContrastButtons) { en -> upd { it.copy(autoFixLowContrastButtons = en) } }
            ThemeToggleRow("Disable Decorative Shadows", null, ac.disableDecorativeShadows) { en -> upd { it.copy(disableDecorativeShadows = en) } }
        }

        "SETTINGS_UI" -> {
            val su = cfg.settingsUi
            fun upd(b: (SettingsUiConfig) -> SettingsUiConfig) = viewModel.updateDraft { it.copy(settingsUi = b(it.settingsUi)) }
            ThemeToggleRow("Show Category Icons", null, su.showCategoryIcons) { en -> upd { it.copy(showCategoryIcons = en) } }
            ThemeToggleRow("Show Feature Count Badges", null, su.showFeatureCountBadges) { en -> upd { it.copy(showFeatureCountBadges = en) } }
            ThemeToggleRow("Compact Settings Rows", null, su.compactSettingsRows) { en -> upd { it.copy(compactSettingsRows = en) } }
            ThemeToggleRow("Group Dividers Visible", null, su.groupDividersVisible) { en -> upd { it.copy(groupDividersVisible = en) } }
            ThemeToggleRow("Single Accordion Expand Mode", "Collapse other categories when opening one", su.collapseOtherAccordionsOnExpand) { en -> upd { it.copy(collapseOtherAccordionsOnExpand = en) } }
            ThemeToggleRow("Show Sticky Live Preview Bar", null, su.stickyPreviewBarEnabled) { en -> upd { it.copy(stickyPreviewBarEnabled = en) } }
            ThemeToggleRow("Show Contrast Audit Banner", null, su.showContrastAuditBanner) { en -> upd { it.copy(showContrastAuditBanner = en) } }
        }

        "ADVANCED" -> {
            val adv = cfg.advanced
            var selectedScreen by remember { mutableStateOf(AppScreenTarget.HOME) }
            val currentOv = cfg.screenOverrides[selectedScreen] ?: ScreenThemeOverride()
            var showRawJsonEditor by remember { mutableStateOf(false) }

            ThemeSectionSubtleNote("Override Priority: ${adv.overridePriorityNote}")

            ThemeToggleRow("Allow Screen-Specific Overrides", null, adv.allowScreenSpecificOverrides) { en ->
                viewModel.updateDraft { it.copy(advanced = it.advanced.copy(allowScreenSpecificOverrides = en)) }
            }

            if (adv.allowScreenSpecificOverrides) {
                ThemeChoiceChipsRow(
                    title = "PER-SCREEN OVERRIDE TARGET",
                    options = AppScreenTarget.entries.filter { it != AppScreenTarget.GLOBAL }.map { it to it.label },
                    selected = selectedScreen,
                    onSelect = { selectedScreen = it }
                )
                ThemeToggleRow("Enable Override for ${selectedScreen.label}", null, currentOv.enabled) { en ->
                    viewModel.updateDraft { c ->
                        c.copy(screenOverrides = c.screenOverrides + (selectedScreen to currentOv.copy(enabled = en)))
                    }
                }
                if (currentOv.enabled) {
                    ThemeSliderRow(
                        "${selectedScreen.label} Card Radius",
                        "${currentOv.cardRadiusOverrideDp ?: cfg.cards.cornerRadiusDp} dp",
                        (currentOv.cardRadiusOverrideDp ?: cfg.cards.cornerRadiusDp).toFloat(),
                        2f..28f,
                        { v ->
                            viewModel.updateDraft { c ->
                                c.copy(screenOverrides = c.screenOverrides + (selectedScreen to currentOv.copy(cardRadiusOverrideDp = v.roundToInt())))
                            }
                        }
                    )
                    ThemeSliderRow(
                        "${selectedScreen.label} Font Scale",
                        String.format("%.2fx", currentOv.fontScaleOverride ?: 1.0f),
                        currentOv.fontScaleOverride ?: 1.0f,
                        0.8f..1.4f,
                        { v ->
                            viewModel.updateDraft { c ->
                                c.copy(screenOverrides = c.screenOverrides + (selectedScreen to currentOv.copy(fontScaleOverride = v)))
                            }
                        }
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { showRawJsonEditor = true }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(theme.buttonRadius)) {
                    Text("Raw JSON Editor", color = theme.textPrimary, fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = { viewModel.updateDraft { it.copy(screenOverrides = emptyMap()) } },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(theme.buttonRadius)
                ) {
                    Text("Clear Overrides", color = theme.errorColor, fontSize = 12.sp)
                }
            }

            if (showRawJsonEditor) {
                ThemeJsonImportDialog(
                    initialJson = ThemeStorageRepository.exportThemeJson(cfg),
                    onDismiss = { showRawJsonEditor = false },
                    onImport = { raw ->
                        viewModel.importThemeJson(raw, applyImmediately = false)
                        showRawJsonEditor = false
                    }
                )
            }
        }

        "PERFORMANCE" -> {
            val p = cfg.performance
            fun upd(b: (PerformanceStabilityConfig) -> PerformanceStabilityConfig) =
                viewModel.updateDraft { it.copy(performance = b(it.performance)) }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(theme.background.copy(alpha = 0.65f))
                    .border(1.dp, theme.border, RoundedCornerShape(10.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("LIVE THEME DIAGNOSTICS", color = theme.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Bitmap Cache: ${diagnostics.bitmapCacheCount} items (${diagnostics.bitmapCacheBytesKb} KB / ${diagnostics.bitmapCacheMaxKb} KB)",
                    color = theme.textPrimary, fontSize = 12.sp, fontFamily = FontFamily.Monospace
                )
                Text(
                    "Fonts Cached: ${diagnostics.fontCacheCount} • Imported Fonts: ${diagnostics.importedFontCount}",
                    color = theme.textSecondary, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace
                )
                Text(
                    "Last Decode: ${diagnostics.lastPhotoDecodeMs}ms • Last Font: ${diagnostics.lastFontLoadMs}ms",
                    color = theme.textSecondary, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace
                )
                if (!diagnostics.lastErrorMessage.isNullOrBlank()) {
                    Text("Recovery Note: ${diagnostics.lastErrorMessage}", color = theme.errorColor, fontSize = 11.sp)
                }
            }

            ThemeSliderRow("Bitmap LRU Cache Limit", "${p.maxBitmapCacheMb} MB", p.maxBitmapCacheMb.toFloat(), 4f..64f, { v -> upd { it.copy(maxBitmapCacheMb = v.roundToInt()) } })
            ThemeSliderRow("Max Decoded Image Dim", "${p.maxBitmapDimensionPx} px", p.maxBitmapDimensionPx.toFloat(), 512f..2048f, { v -> upd { it.copy(maxBitmapDimensionPx = v.roundToInt()) } })
            ThemeSliderRow("Max Blur Radius Cap", "${p.maxBlurRadiusCap.toInt()} px", p.maxBlurRadiusCap, 4f..25f, { v -> upd { it.copy(maxBlurRadiusCap = v) } })
            ThemeToggleRow("Downsample Large Photos Automatically", null, p.downsampleLargeImages) { en -> upd { it.copy(downsampleLargeImages = en) } }
            ThemeToggleRow("Skip Blur in Performance Mode", null, p.skipBlurWhenPerformanceMode) { en -> upd { it.copy(skipBlurWhenPerformanceMode = en) } }
            ThemeToggleRow("Safe Fallback on Corrupt Fonts/Images", null, p.safeFontFallbackEnabled && p.safeCorruptImageRecovery) { en ->
                upd { it.copy(safeFontFallbackEnabled = en, safeCorruptImageRecovery = en) }
            }

            Button(
                onClick = { viewModel.clearCaches() },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(theme.buttonRadius),
                colors = ButtonDefaults.buttonColors(containerColor = theme.buttonBg, contentColor = theme.buttonContent)
            ) {
                Text("Clear Image & Font Memory Caches")
            }
        }
    }
}

@Composable
private fun ThemeJsonImportDialog(
    initialJson: String,
    onDismiss: () -> Unit,
    onImport: (String) -> Unit
) {
    val theme = LocalMetaTheme.current
    var text by remember { mutableStateOf(initialJson) }
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(theme.dialogRadius))
                .border(1.dp, theme.borderHighlight, RoundedCornerShape(theme.dialogRadius)),
            colors = CardDefaults.cardColors(containerColor = theme.dialog)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Theme JSON Config", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(theme.background)
                        .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                        .padding(10.dp)
                ) {
                    BasicTextField(
                        value = text,
                        onValueChange = { text = it },
                        textStyle = TextStyle(color = theme.textPrimary, fontFamily = FontFamily.Monospace, fontSize = 11.sp),
                        cursorBrush = SolidColor(theme.accent),
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Close", color = theme.textSecondary) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onImport(text) },
                        colors = ButtonDefaults.buttonColors(containerColor = theme.buttonBg, contentColor = theme.buttonContent)
                    ) {
                        Text("Load into Preview")
                    }
                }
            }
        }
    }
}
