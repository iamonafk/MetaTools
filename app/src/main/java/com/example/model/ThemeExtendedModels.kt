package com.example.model

import androidx.compose.runtime.Immutable

enum class DialogPositionStyle(val label: String) {
    CENTER("Center Dialog"),
    BOTTOM_SHEET("Bottom Sheet"),
    EXPANDED_MODAL("Expanded Modal")
}

enum class SearchFieldShape(val label: String) {
    PILL("Pill Capsule"),
    ROUNDED("Rounded Box"),
    SHARP("Subtle Crisp")
}

enum class SearchResultHighlightStyle(val label: String) {
    ACCENT_TINT("Accent Highlight"),
    UNDERLINE("Underline Match"),
    BADGE_PILL("Chip Highlight")
}

enum class SwitchThumbStyle(val label: String) {
    CIRCLE("Classic Circle"),
    PILL("Modern Pill"),
    COMPACT("Compact Dot")
}

enum class TransitionMotionStyle(val label: String) {
    SMOOTH_FADE("Smooth Fade"),
    SLIDE_HORIZONTAL("Crisp Slide"),
    SCALE_POP("Subtle Scale"),
    INSTANT("Instant (Zero Delay)")
}

enum class LayoutDensityMode(val label: String) {
    COMPACT("Compact"),
    STANDARD("Standard"),
    SPACIOUS("Comfortable")
}

enum class ContrastValidationLevel(val label: String) {
    FAIL("Below 3.0:1 (Low)"),
    AA_LARGE("WCAG AA Large (3.0+)"),
    AA("WCAG AA (4.5+)"),
    AAA("WCAG AAA (7.0+)")
}

/**
 * Category 10: Dialog & Bottom Sheet Customization (25 settings).
 */
@Immutable
data class DialogSheetConfig(
    val backgroundColorOverride: Long? = null,
    val scrimColor: Long = 0xFF000000L,
    val scrimAlpha: Float = 0.72f,
    val cornerRadiusDp: Int = 16,
    val showBorder: Boolean = true,
    val borderColorOverride: Long? = null,
    val borderWidthDp: Float = 1.0f,
    val paddingDp: Int = 20,
    val titleColorOverride: Long? = null,
    val titleSizeSp: Float = 18f,
    val bodyColorOverride: Long? = null,
    val bodySizeSp: Float = 13.5f,
    val buttonRowSpacingDp: Int = 10,
    val elevationDp: Float = 8f,
    val transparency: Float = 1.0f,
    val showDragHandle: Boolean = true,
    val dragHandleColorOverride: Long? = null,
    val preferredPosition: DialogPositionStyle = DialogPositionStyle.CENTER,
    val maxWidthDp: Int = 520,
    val maxHeightFraction: Float = 0.86f,
    val dividerColorOverride: Long? = null,
    val animateEnterExit: Boolean = true,
    val blurBackdropWhenSupported: Boolean = false,
    val closeOnBackdropTap: Boolean = true,
    val presetStyle: String = "AMOLED Panel"
)

/**
 * Category 11: Search UI Customization (25 settings).
 */
@Immutable
data class SearchUiConfig(
    val backgroundColorOverride: Long? = null,
    val textColorOverride: Long? = null,
    val placeholderColorOverride: Long? = null,
    val iconColorOverride: Long? = null,
    val clearIconColorOverride: Long? = null,
    val showBorder: Boolean = true,
    val borderColorOverride: Long? = null,
    val focusedBorderColorOverride: Long? = null,
    val borderWidthDp: Float = 1.0f,
    val heightDp: Int = 50,
    val cornerRadiusDp: Int = 25,
    val shapeStyle: SearchFieldShape = SearchFieldShape.PILL,
    val cursorColorOverride: Long? = null,
    val highlightColorOverride: Long? = null,
    val highlightStyle: SearchResultHighlightStyle = SearchResultHighlightStyle.ACCENT_TINT,
    val showRecentSearchChips: Boolean = true,
    val chipBackgroundColorOverride: Long? = null,
    val chipTextColorOverride: Long? = null,
    val chipRadiusDp: Int = 16,
    val horizontalPaddingDp: Int = 16,
    val textSizeSp: Float = 14.5f,
    val showVoiceOrFilterBadge: Boolean = true,
    val animateFocusBorder: Boolean = true,
    val compactSearchBar: Boolean = false,
    val presetStyle: String = "AMOLED Pill"
)

/**
 * Category 12: Switches & Controls (25 settings).
 */
@Immutable
data class ControlsStyleConfig(
    val switchActiveTrackOverride: Long? = null,
    val switchInactiveTrackOverride: Long? = null,
    val switchActiveThumbOverride: Long? = null,
    val switchInactiveThumbOverride: Long? = null,
    val switchScale: Float = 1.0f,
    val switchThumbStyle: SwitchThumbStyle = SwitchThumbStyle.CIRCLE,
    val checkboxCheckedOverride: Long? = null,
    val checkboxUncheckedOverride: Long? = null,
    val checkboxCheckmarkOverride: Long? = null,
    val radioActiveOverride: Long? = null,
    val radioInactiveOverride: Long? = null,
    val sliderActiveTrackOverride: Long? = null,
    val sliderInactiveTrackOverride: Long? = null,
    val sliderThumbOverride: Long? = null,
    val sliderTrackHeightDp: Int = 4,
    val sliderThumbSizeDp: Int = 18,
    val progressActiveOverride: Long? = null,
    val progressTrackOverride: Long? = null,
    val progressThicknessDp: Float = 4f,
    val chipSelectedBgOverride: Long? = null,
    val chipUnselectedBgOverride: Long? = null,
    val chipRadiusDp: Int = 10,
    val hapticFeedbackOnToggle: Boolean = true,
    val controlMinTouchTargetDp: Int = 48,
    val presetStyle: String = "Tactile Crisp"
)

/**
 * Category 13: Animation & Motion (25 settings).
 */
@Immutable
data class AnimationMotionConfig(
    val animationsEnabled: Boolean = true,
    val reducedMotion: Boolean = false,
    val performanceMode: Boolean = false,
    val durationMultiplier: Float = 1.0f,      // 0.25f .. 2.0f
    val screenTransitionStyle: TransitionMotionStyle = TransitionMotionStyle.SMOOTH_FADE,
    val tabSwitchAnimation: Boolean = true,
    val cardExpandAnimation: Boolean = true,
    val buttonPressAnimation: Boolean = true,
    val dialogFadeAnimation: Boolean = true,
    val searchExpandAnimation: Boolean = true,
    val rippleEffectEnabled: Boolean = true,
    val rippleAlpha: Float = 0.20f,
    val listItemFadeIn: Boolean = false,
    val progressSmoothAnimation: Boolean = true,
    val scrollOverscrollGlow: Boolean = true,
    val headerElevationTransition: Boolean = true,
    val colorMorphAnimation: Boolean = true,
    val springDampingRatio: Float = 0.8f,
    val springStiffness: Float = 400f,
    val disableBlurInPerformanceMode: Boolean = true,
    val disableListAnimAboveThreshold: Int = 500,
    val liveThemePreviewTransitionMs: Int = 180,
    val bottomSheetSlideMs: Int = 220,
    val snackbarSlideAnimation: Boolean = true,
    val presetStyle: String = "Balanced Crisp"
)

/**
 * Category 14: Layout & Spacing (25 settings).
 */
@Immutable
data class LayoutSpacingConfig(
    val densityMode: LayoutDensityMode = LayoutDensityMode.STANDARD,
    val screenPaddingHorizontalDp: Int = 16,
    val screenPaddingVerticalDp: Int = 12,
    val sectionSpacingDp: Int = 16,
    val itemSpacingDp: Int = 10,
    val flagCardSpacingDp: Int = 8,
    val categoryCardSpacingDp: Int = 10,
    val dividerThicknessDp: Float = 1.0f,
    val dividerHorizontalInsetDp: Int = 0,
    val dividerOpacity: Float = 1.0f,
    val gridColumnSpacingDp: Int = 10,
    val maxContentWidthDp: Int = 720,
    val tabletCenterContent: Boolean = true,
    val compactListRowHeightDp: Int = 52,
    val comfortableListRowHeightDp: Int = 64,
    val badgeHorizontalPaddingDp: Int = 8,
    val badgeVerticalPaddingDp: Int = 4,
    val iconTextGapDp: Int = 10,
    val scrollbarPaddingDp: Int = 4,
    val bottomClearanceDp: Int = 16,
    val cornerRadiusScale: Float = 1.0f,
    val borderThicknessScale: Float = 1.0f,
    val headerGapBelowDp: Int = 8,
    val dialogContentGapDp: Int = 12,
    val presetStyle: String = "Material 8dp Grid"
)

/**
 * Category 15: Status Bar & System UI (25 settings).
 */
@Immutable
data class SystemBarConfig(
    val statusBarColorOverride: Long? = null,
    val navigationBarColorOverride: Long? = null,
    val matchToolbarColorForStatusBar: Boolean = true,
    val matchBottomNavColorForNavBar: Boolean = true,
    val lightStatusBarIcons: Boolean? = null,   // null = auto from luminance
    val lightNavBarIcons: Boolean? = null,      // null = auto from luminance
    val transparentStatusBarOverlay: Boolean = false,
    val transparentNavBarOverlay: Boolean = false,
    val edgeToEdgeEnabled: Boolean = true,
    val respectDisplayCutout: Boolean = true,
    val respectGestureNavigation: Boolean = true,
    val respectImeInsets: Boolean = true,
    val hideStatusBarDivider: Boolean = true,
    val navigationBarContrastEnforced: Boolean = false,
    val followSystemDarkMode: Boolean = false,
    val autoDarkThemeId: String = ThemePresetId.DEFAULT_BLACK_WHITE.id,
    val autoLightThemeId: String = ThemePresetId.MINIMAL_WHITE.id,
    val highContrastSystemIcons: Boolean = false,
    val statusBarScrimOpacity: Float = 0.0f,
    val navBarScrimOpacity: Float = 0.0f,
    val landscapeCompactSystemBars: Boolean = false,
    val dialogDimStatusBar: Boolean = true,
    val statusBarTintOnCustomPhoto: Boolean = true,
    val enforceReadableBarIcons: Boolean = true,
    val presetStyle: String = "True Black System Bars"
)

/**
 * Category 17: Accessibility & Readability (25 settings).
 */
@Immutable
data class AccessibilityConfig(
    val highContrastMode: Boolean = false,
    val largeTextMode: Boolean = false,
    val extraContrastTextBoost: Boolean = false,
    val reduceTransparency: Boolean = false,
    val reduceBlur: Boolean = false,
    val largerTouchTargets: Boolean = false,
    val touchTargetMinDp: Int = 48,
    val autoDarkOverlayOnPhoto: Boolean = true,
    val minimumTargetContrastRatio: Float = 4.5f,
    val warnOnLowContrast: Boolean = true,
    val autoFixLowContrastButtons: Boolean = false,
    val boldImportantLabels: Boolean = false,
    val showButtonOutlines: Boolean = false,
    val preventTextClipping: Boolean = true,
    val underlineInteractiveLinks: Boolean = false,
    val colorBlindSafeStatusBadges: Boolean = false,
    val highVisibilityFocusRing: Boolean = false,
    val disableDecorativeShadows: Boolean = true,
    val simplifyGradientsForReadability: Boolean = false,
    val enforceReadableFlagCodes: Boolean = true,
    val minimumFontScaleFloor: Float = 0.85f,
    val maximumFontScaleCeiling: Float = 1.45f,
    val announceThemeChangesSemantics: Boolean = true,
    val screenReaderVerboseBadges: Boolean = true,
    val presetStyle: String = "Standard WCAG AA"
)

/**
 * Category 18: Settings UI Customization (25 settings).
 */
@Immutable
data class SettingsUiConfig(
    val categoryCardStyle: CardContainerStyle = CardContainerStyle.FLAT_BORDERED,
    val categoryHeaderSizeSp: Float = 12f,
    val itemTitleSizeSp: Float = 14.5f,
    val itemSubtitleSizeSp: Float = 11.5f,
    val showCategoryIcons: Boolean = true,
    val showFeatureCountBadges: Boolean = true,
    val showSettingPreviews: Boolean = true,
    val showResetShortcutPerSection: Boolean = true,
    val showSearchBarInAppearance: Boolean = true,
    val expandFirstSectionByDefault: Boolean = true,
    val collapseOtherAccordionsOnExpand: Boolean = false,
    val groupDividersVisible: Boolean = true,
    val compactSettingsRows: Boolean = false,
    val highlightModifiedSections: Boolean = true,
    val showActiveThemeSummaryCard: Boolean = true,
    val showPresetQuickStrip: Boolean = true,
    val showContrastAuditBanner: Boolean = true,
    val iconTintFollowsAccent: Boolean = true,
    val chevronTintOverride: Long? = null,
    val badgeBgColorOverride: Long? = null,
    val stickyPreviewBarEnabled: Boolean = true,
    val stickyApplyBarEnabled: Boolean = true,
    val showExperimentalBadges: Boolean = true,
    val animateSectionExpand: Boolean = true,
    val presetStyle: String = "Clean Inspector"
)

/**
 * Category 19: Advanced Customization & Overrides (25 settings).
 */
@Immutable
data class AdvancedThemeConfig(
    val allowScreenSpecificOverrides: Boolean = true,
    val activeEditTarget: AppScreenTarget = AppScreenTarget.GLOBAL,
    val overridePriorityNote: String = "Screen Override > Accessibility/Perf Guard > Global Theme > Default B&W",
    val maxUndoHistoryEntries: Int = 25,
    val autoSaveCustomDraftOnPause: Boolean = true,
    val validateJsonOnImportStrict: Boolean = true,
    val enableRawJsonEditor: Boolean = true,
    val customPaletteLabel: String = "Default Black & White",
    val componentColorPreset: String = "Monochrome",
    val typographyPreset: String = "Clean Sans",
    val spacingPreset: String = "Standard 8dp",
    val radiusPreset: String = "Balanced 12dp",
    val buttonPreset: String = "Clean Contrast",
    val cardPreset: String = "AMOLED Flat",
    val navPreset: String = "True Black Bar",
    val toolbarPreset: String = "Crisp Header",
    val dialogPreset: String = "AMOLED Dialog",
    val searchPreset: String = "AMOLED Pill",
    val diffHighlightEnabled: Boolean = true,
    val exportIncludeScreenOverrides: Boolean = true,
    val exportIncludeFontMetadata: Boolean = true,
    val exportIncludePhotoTransforms: Boolean = true,
    val showDiagnosticsPanel: Boolean = true,
    val resetAllOverridesConfirmedCount: Int = 0,
    val themeSchemaVersion: Int = 21197
)

/**
 * Category 20: Performance & Stability Controls (25 settings).
 */
@Immutable
data class PerformanceStabilityConfig(
    val maxBitmapCacheMb: Int = 24,
    val maxBitmapDimensionPx: Int = 1440,
    val maxFontCacheEntries: Int = 24,
    val downsampleLargeImages: Boolean = true,
    val decodeOnBackgroundDispatcher: Boolean = true,
    val releaseOldBitmapsOnSwitch: Boolean = true,
    val clearBlurCacheOnMemoryPressure: Boolean = true,
    val skipBlurWhenPerformanceMode: Boolean = true,
    val reduceShadowOverdraw: Boolean = true,
    val maxBlurRadiusCap: Float = 20f,
    val debounceDiskPersistMs: Long = 350L,
    val hardwareAccelerationHint: Boolean = true,
    val safeFontFallbackEnabled: Boolean = true,
    val safeCorruptImageRecovery: Boolean = true,
    val avoidPerRecompositionDecoding: Boolean = true,
    val cacheResolvedGradients: Boolean = true,
    val limitPreviewThumbPx: Int = 512,
    val trackThemePerfMetrics: Boolean = true,
    val autoTrimCacheOnBackground: Boolean = true,
    val maxUndoSnapshotsRetained: Int = 25,
    val safeLowRamFallback: Boolean = true,
    val strictFileSizeCapMb: Int = 15,
    val strictFontSizeCapMb: Int = 12,
    val diagnosticsAutoRefresh: Boolean = true,
    val presetProfile: String = "Balanced Zero-Lag"
)

/**
 * Screen-specific override subset (Home, Flags, Tools, Profile, Settings, Dialogs).
 */
@Immutable
data class ScreenThemeOverride(
    val enabled: Boolean = false,
    val backgroundColorOverride: Long? = null,
    val cardColorOverride: Long? = null,
    val textPrimaryOverride: Long? = null,
    val accentOverride: Long? = null,
    val photoOverride: PhotoTransformConfig? = null,
    val gradientEnabled: Boolean? = null,
    val cardRadiusOverrideDp: Int? = null,
    val screenPaddingHorizontalOverrideDp: Int? = null,
    val fontScaleOverride: Float? = null
)

/**
 * Category 16: Theme Management (Scheduling, Saved Themes, History, Favorites).
 */
@Immutable
data class ThemeScheduleConfig(
    val scheduledAutoSwitchEnabled: Boolean = false,
    val dayStartHour: Int = 7,
    val nightStartHour: Int = 19,
    val dayThemeId: String = ThemePresetId.MINIMAL_WHITE.id,
    val nightThemeId: String = ThemePresetId.DEFAULT_BLACK_WHITE.id
)

@Immutable
data class SavedCustomTheme(
    val id: String,
    val name: String,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val isFavorite: Boolean = false,
    val config: MetaThemeConfig
)

@Immutable
data class ThemeHistoryEntry(
    val id: String,
    val label: String,
    val timestampMs: Long,
    val config: MetaThemeConfig
)

/**
 * Root immutable configuration holding all 20 Categories of Theme & UI Customization.
 */
@Immutable
data class MetaThemeConfig(
    val presetId: ThemePresetId = ThemePresetId.DEFAULT_BLACK_WHITE,
    val themeName: String = ThemePresetId.DEFAULT_BLACK_WHITE.displayName,
    val isLightTheme: Boolean = false,
    val background: BackgroundConfig = BackgroundConfig(),
    val colors: ThemeColorConfig = ThemeColorConfig(),
    val fonts: FontThemeConfig = FontThemeConfig(),
    val appBar: AppBarConfig = AppBarConfig(),
    val bottomNav: BottomNavConfig = BottomNavConfig(),
    val cards: CardStyleConfig = CardStyleConfig(),
    val buttons: ButtonStyleConfig = ButtonStyleConfig(),
    val icons: IconStyleConfig = IconStyleConfig(),
    val dialogs: DialogSheetConfig = DialogSheetConfig(),
    val searchUi: SearchUiConfig = SearchUiConfig(),
    val controls: ControlsStyleConfig = ControlsStyleConfig(),
    val animations: AnimationMotionConfig = AnimationMotionConfig(),
    val layout: LayoutSpacingConfig = LayoutSpacingConfig(),
    val systemBars: SystemBarConfig = SystemBarConfig(),
    val accessibility: AccessibilityConfig = AccessibilityConfig(),
    val settingsUi: SettingsUiConfig = SettingsUiConfig(),
    val advanced: AdvancedThemeConfig = AdvancedThemeConfig(),
    val performance: PerformanceStabilityConfig = PerformanceStabilityConfig(),
    val screenOverrides: Map<AppScreenTarget, ScreenThemeOverride> = emptyMap(),
    val schedule: ThemeScheduleConfig = ThemeScheduleConfig()
)

@Immutable
data class ContrastAuditResult(
    val ratio: Float,
    val level: ContrastValidationLevel,
    val isLowContrastWarning: Boolean,
    val summary: String
)

@Immutable
data class ThemeDiagnosticsSnapshot(
    val activePresetName: String = "Default Black & White",
    val bitmapCacheCount: Int = 0,
    val bitmapCacheBytesKb: Int = 0,
    val bitmapCacheMaxKb: Int = 24576,
    val fontCacheCount: Int = 0,
    val importedFontCount: Int = 0,
    val savedThemeCount: Int = 0,
    val historyCount: Int = 0,
    val screenOverrideCount: Int = 0,
    val lastPhotoDecodeMs: Long = 0L,
    val lastFontLoadMs: Long = 0L,
    val lastErrorMessage: String? = null,
    val primaryContrastRatio: Float = 21.0f,
    val secondaryContrastRatio: Float = 8.4f,
    val performanceModeActive: Boolean = false,
    val blurActive: Boolean = false
)
