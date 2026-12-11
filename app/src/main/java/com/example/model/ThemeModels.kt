package com.example.model

import androidx.compose.runtime.Immutable

/**
 * Target scopes for per-screen or global theme overrides.
 */
enum class AppScreenTarget(val label: String) {
    GLOBAL("Global App"),
    HOME("Home Screen"),
    FLAGS("Flags Screen"),
    TOOLS("Tools Screen"),
    PROFILE("Profile Screen"),
    SETTINGS("Settings Screen"),
    DIALOGS("Dialogs & Sheets")
}

/**
 * 25 built-in Theme Presets (Category 1).
 * DEFAULT_BLACK_WHITE is the mandatory out-of-the-box default theme.
 */
enum class ThemePresetId(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val isLight: Boolean = false
) {
    DEFAULT_BLACK_WHITE("default_bw", "Default Black & White", "Pure AMOLED #000000, #121212 cards, clean B&W"),
    PURE_AMOLED_BLACK("pure_amoled", "Pure AMOLED Black", "Ultra-dark zero-glow AMOLED with subtle green"),
    MIDNIGHT_DARK("midnight_dark", "Midnight Dark", "Deep ink slate surfaces and cool silver text"),
    GRAPHITE_DARK("graphite_dark", "Graphite Dark", "Neutral matte graphite layers and sharp borders"),
    CHARCOAL_DARK("charcoal_dark", "Charcoal Dark", "Soft charcoal elevation with high legibility"),
    MINIMAL_WHITE("minimal_white", "Minimal White", "Crisp pure white daylight surface with ink black", isLight = true),
    LIGHT_GRAY("light_gray", "Light Gray", "Low-glare cool gray surface for bright lighting", isLight = true),
    OLED_DARK("oled_dark", "OLED Dark", "Battery-saver true black with crisp emerald accents"),
    DEEP_NAVY("deep_navy", "Deep Navy", "Oceanic midnight navy with icy cyan highlights"),
    OCEAN_BLUE("ocean_blue", "Ocean Blue", "Cobalt-tinted dark UI with vivid azure accents"),
    ROYAL_PURPLE("royal_purple", "Royal Purple", "Rich amethyst dark canvas with violet highlights"),
    CYBER_PURPLE("cyber_purple", "Cyber Purple", "Neon-violet AMOLED contrast with electric cyan"),
    EMERALD_GREEN("emerald_green", "Emerald Green", "Signature emerald developer theme on AMOLED black"),
    FOREST_GREEN("forest_green", "Forest Green", "Organic pine slate surfaces with sage accents"),
    CRIMSON_RED("crimson_red", "Crimson Red", "Bold ruby accent on obsidian black surfaces"),
    ROSE_PINK("rose_pink", "Rose Pink", "Warm rose blush highlights on dark plum glass"),
    SUNSET_ORANGE("sunset_orange", "Sunset Orange", "Amber-copper highlights over warm obsidian"),
    GOLDEN_THEME("golden_theme", "Golden Theme", "Warm champagne gold on true black surfaces"),
    SILVER_THEME("silver_theme", "Silver Theme", "Brushed titanium grays and platinum contrast"),
    MONOCHROME_THEME("monochrome_theme", "Monochrome Theme", "100% pure grayscale without chromatic tint"),
    MATERIAL_DARK("material_dark", "Material Dark", "Balanced M3 tonal dark elevation"),
    MATERIAL_LIGHT("material_light", "Material Light", "Clean M3 tonal light palette", isLight = true),
    HIGH_CONTRAST("high_contrast", "High Contrast", "WCAG AAA stark black & pure white borders"),
    MINIMAL_PROFESSIONAL("minimal_professional", "Minimal Professional", "Zero-distraction studio dark neutral palette"),
    CUSTOM_PRESET("custom_preset", "Custom Preset", "User-tailored configuration snapshot")
}

enum class PhotoScaleType(val label: String) {
    CENTER_CROP("Center Crop"),
    FIT_CENTER("Fit Center"),
    CENTER_INSIDE("Center Inside"),
    FILL_SCREEN("Fill Screen")
}

enum class GradientType(val label: String) {
    NONE("Solid Color"),
    TWO_COLOR("2-Color Gradient"),
    THREE_COLOR("3-Color Gradient")
}

enum class GradientDirection(val label: String) {
    VERTICAL("Top → Bottom"),
    HORIZONTAL("Left → Right"),
    DIAGONAL_TL_BR("Diagonal ↘"),
    DIAGONAL_BL_TR("Diagonal ↗"),
    RADIAL("Radial Glow")
}

enum class FontSlot(val label: String, val sampleText: String) {
    GLOBAL("Global Default", "MetaTools Universal Configs"),
    HEADING("Headings", "Flags & Categories"),
    BODY("Body Text", "Explore MetaConfig parameters cleanly."),
    BUTTON("Buttons", "APPLY THEME"),
    NAVIGATION("Navigation Labels", "Home  Flags  Tools  Profile"),
    FLAG_NAME("Flag Names", "ig_android_launcher_universe"),
    FLAG_CODE("Flag Codes", "10002491 • 42910"),
    CATEGORY_HEADER("Category Headers", "Reels (125) • Stories (240)"),
    DIALOG("Dialogs & Sheets", "Confirm backup changes?"),
    INPUT("Inputs & Search", "Search flags, codes, themes...")
}

enum class ThemeTextAlignment(val label: String) {
    START("Left / Start"),
    CENTER("Center"),
    END("Right / End")
}

enum class AppBarTitleAlign(val label: String) {
    CENTER("Centered"),
    START("Left Aligned")
}

enum class AppBarIconOrder(val label: String) {
    SEARCH_LEFT_SETTINGS_RIGHT("Search Left • Settings Right"),
    BOTH_RIGHT_SEARCH_FIRST("Right Cluster (Search, Settings)"),
    BOTH_RIGHT_SETTINGS_FIRST("Right Cluster (Settings, Search)")
}

enum class AppBarScrollBehavior(val label: String) {
    PINNED("Pinned Sticky"),
    ENTER_ALWAYS("Reveal on Scroll Up"),
    COMPACT_ON_SCROLL("Shrink on Scroll")
}

enum class NavIndicatorShape(val label: String) {
    PILL("Pill"),
    ROUNDED_RECT("Rounded Box"),
    UNDERLINE("Underline Bar"),
    DOT("Minimal Dot")
}

enum class CardContainerStyle(val label: String) {
    FLAT_BORDERED("Flat Bordered"),
    ELEVATED("Elevated"),
    FILLED("Filled Surface"),
    OUTLINED("Crisp Outlined"),
    TRANSLUCENT("Glass Translucent")
}

enum class ButtonVisualVariant(val label: String) {
    FILLED("Filled Primary"),
    TONAL("Tonal Surface"),
    OUTLINED("Outlined"),
    TEXT("Text Only")
}

enum class ButtonWidthMode(val label: String) {
    WRAP("Fit Content"),
    FULL("Full Width"),
    BALANCED("Balanced Min Width")
}

enum class IconVisualStyle(val label: String) {
    ROUNDED("Rounded"),
    OUTLINED("Outlined"),
    FILLED("Filled"),
    MINIMAL("Minimal")
}

enum class IconContainerShape(val label: String) {
    CIRCLE("Circle"),
    ROUNDED_SQUARE("Rounded Square"),
    SQUARE("Sharp Square"),
    HEX_PILL("Capsule Pill")
}

/**
 * Interactive adjustment & crop model for a photo background (global or screen-specific).
 */
@Immutable
data class PhotoTransformConfig(
    val internalFilePath: String? = null,
    val sourceDisplayName: String? = null,
    val widthPx: Int = 0,
    val heightPx: Int = 0,
    val scaleType: PhotoScaleType = PhotoScaleType.CENTER_CROP,
    val opacity: Float = 0.85f,
    val brightness: Float = 0.0f,       // -0.5f .. +0.5f
    val contrast: Float = 1.0f,         // 0.5f .. 2.0f
    val blurEnabled: Boolean = false,
    val blurIntensity: Float = 8.0f,    // 0f .. 25f
    val darkOverlayEnabled: Boolean = true,
    val darkOverlayOpacity: Float = 0.55f, // 0f .. 0.95f
    val autoReadabilityGuard: Boolean = true,
    val zoom: Float = 1.0f,             // 0.5f .. 3.0f
    val offsetX: Float = 0.0f,          // -1f .. +1f
    val offsetY: Float = 0.0f,          // -1f .. +1f
    val rotationDegrees: Int = 0,       // 0, 90, 180, 270 or custom
    val cropLeft: Float = 0.0f,         // normalized 0..1
    val cropTop: Float = 0.0f,
    val cropRight: Float = 1.0f,
    val cropBottom: Float = 1.0f
)

/**
 * Category 2: Background Customization (25 functional settings).
 */
@Immutable
data class BackgroundConfig(
    val globalPhoto: PhotoTransformConfig = PhotoTransformConfig(),
    val screenPhotos: Map<AppScreenTarget, PhotoTransformConfig> = emptyMap(),
    val perScreenColors: Map<AppScreenTarget, Long> = emptyMap(),
    val gradientType: GradientType = GradientType.NONE,
    val gradientColor1: Long = 0xFF000000L,
    val gradientColor2: Long = 0xFF101820L,
    val gradientColor3: Long = 0xFF1B2838L,
    val gradientDirection: GradientDirection = GradientDirection.VERTICAL,
    val gradientIntensity: Float = 0.7f,
    val presetTag: String = "AMOLED Solid"
)

/**
 * Category 3: Color Customization (All 25 explicit color tokens).
 */
@Immutable
data class ThemeColorConfig(
    val primaryColor: Long = 0xFFFFFFFFL,
    val secondaryColor: Long = 0xFFB0B0B0L,
    val accentColor: Long = 0xFF00E676L,
    val backgroundColor: Long = 0xFF000000L,
    val surfaceColor: Long = 0xFF0A0A0AL,
    val cardColor: Long = 0xFF121212L,
    val dialogColor: Long = 0xFF121212L,
    val navigationColor: Long = 0xFF000000L,
    val toolbarColor: Long = 0xFF000000L,
    val selectedItemColor: Long = 0xFFFFFFFFL,
    val unselectedItemColor: Long = 0xFF737373L,
    val primaryTextColor: Long = 0xFFFFFFFFL,
    val secondaryTextColor: Long = 0xFFA8A8A8L,
    val disabledTextColor: Long = 0xFF666666L,
    val borderColor: Long = 0xFF262626L,
    val dividerColor: Long = 0xFF262626L,
    val iconColor: Long = 0xFFFFFFFFL,
    val buttonColor: Long = 0xFFFFFFFFL,
    val switchColor: Long = 0xFF00E676L,
    val checkboxColor: Long = 0xFF00E676L,
    val sliderColor: Long = 0xFFFFFFFFL,
    val progressColor: Long = 0xFF00E676L,
    val searchHighlightColor: Long = 0xFF00E676L,
    val errorColor: Long = 0xFFEF4444L,
    val successColor: Long = 0xFF00E676L
)

@Immutable
data class RegisteredFontEntry(
    val id: String,
    val displayName: String,
    val filePath: String,
    val isSystemFont: Boolean,
    val familyCategory: String = "Sans",
    val isValid: Boolean = true,
    val addedAtMs: Long = 0L
)

@Immutable
data class FontSlotConfig(
    val fontId: String = "system_default",
    val scaleMultiplier: Float = 1.0f,
    val weight: Int = 500,
    val letterSpacingSp: Float = 0.0f
)

/**
 * Category 4: Font Customization (25 functional settings including per-section typography).
 */
@Immutable
data class FontThemeConfig(
    val activeGlobalFontId: String = "system_default",
    val globalFontScale: Float = 1.0f,      // 0.80f .. 1.45f
    val headingSizeSp: Float = 20.0f,       // 16f .. 28f
    val bodySizeSp: Float = 14.0f,          // 11f .. 20f
    val globalFontWeight: Int = 500,        // 100 .. 900
    val letterSpacingSp: Float = 0.0f,      // -0.5f .. +2.5f
    val lineHeightMultiplier: Float = 1.35f,// 1.0f .. 1.85f
    val textAlignment: ThemeTextAlignment = ThemeTextAlignment.START,
    val fallbackMonospaceForCodes: Boolean = true,
    val applyHeadingToFlagNames: Boolean = false,
    val boldCategoryHeaders: Boolean = true,
    val slotConfigs: Map<FontSlot, FontSlotConfig> = emptyMap(),
    val importedFonts: List<RegisteredFontEntry> = emptyList(),
    val favoriteFontIds: Set<String> = emptySet(),
    val recentFontIds: List<String> = emptyList(),
    val fontPreviewSample: String = "MetaTools v3.01.22 • ig_android_reels_v2"
)

/**
 * Category 5: App Bar / Toolbar Customization (25 settings).
 */
@Immutable
data class AppBarConfig(
    val heightDp: Int = 56,
    val backgroundColorOverride: Long? = null,
    val textColorOverride: Long? = null,
    val iconColorOverride: Long? = null,
    val titleSizeSp: Float = 20f,
    val titleWeight: Int = 700,
    val titleAlign: AppBarTitleAlign = AppBarTitleAlign.CENTER,
    val showLogoInTitle: Boolean = true,
    val showSearchIcon: Boolean = true,
    val showSettingsIcon: Boolean = true,
    val iconOrder: AppBarIconOrder = AppBarIconOrder.SEARCH_LEFT_SETTINGS_RIGHT,
    val elevationDp: Float = 0f,
    val showBorder: Boolean = true,
    val borderColorOverride: Long? = null,
    val showDivider: Boolean = true,
    val transparency: Float = 1.0f,
    val horizontalPaddingDp: Int = 8,
    val compactMode: Boolean = false,
    val largeHeaderMode: Boolean = false,
    val stickyToolbar: Boolean = true,
    val scrollBehavior: AppBarScrollBehavior = AppBarScrollBehavior.PINNED,
    val animateTitleChange: Boolean = true,
    val hideInScrollFocus: Boolean = false,
    val presetStyle: String = "Clean AMOLED"
)

/**
 * Category 6: Bottom Navigation Customization (25 settings; always preserves Home, Flags, Tools, Profile).
 */
@Immutable
data class BottomNavConfig(
    val backgroundColorOverride: Long? = null,
    val heightDp: Int = 56,
    val iconSizeDp: Int = 24,
    val labelSizeSp: Float = 11f,
    val activeIconColorOverride: Long? = null,
    val inactiveIconColorOverride: Long? = null,
    val activeLabelColorOverride: Long? = null,
    val inactiveLabelColorOverride: Long? = null,
    val selectedBgColorOverride: Long? = null,
    val showTopBorder: Boolean = true,
    val borderColorOverride: Long? = null,
    val elevationDp: Float = 0f,
    val itemHorizontalPaddingDp: Int = 14,
    val iconLabelSpacingDp: Int = 2,
    val showLabels: Boolean = true,
    val showIcons: Boolean = true,
    val showActiveIndicator: Boolean = false,
    val indicatorShape: NavIndicatorShape = NavIndicatorShape.PILL,
    val indicatorColorOverride: Long? = null,
    val transparency: Float = 1.0f,
    val animateTabSwitch: Boolean = true,
    val compactNavMode: Boolean = false,
    val largeNavMode: Boolean = false,
    val boldSelectedLabel: Boolean = true,
    val presetStyle: String = "AMOLED Minimal"
)

/**
 * Category 7: Card Customization (25 settings).
 */
@Immutable
data class CardStyleConfig(
    val containerStyle: CardContainerStyle = CardContainerStyle.FLAT_BORDERED,
    val backgroundColorOverride: Long? = null,
    val showBorder: Boolean = true,
    val borderColorOverride: Long? = null,
    val borderWidthDp: Float = 1.0f,
    val cornerRadiusDp: Int = 12,
    val innerPaddingDp: Int = 14,
    val horizontalMarginDp: Int = 0,
    val verticalSpacingDp: Int = 10,
    val elevationDp: Float = 0f,
    val shadowIntensity: Float = 0f,
    val transparency: Float = 1.0f,
    val minHeightDp: Int = 52,
    val maxWidthDp: Int = 840,
    val compactDensity: Boolean = false,
    val expandedDensity: Boolean = false,
    val showInternalDividers: Boolean = true,
    val selectedBgColorOverride: Long? = null,
    val pressedAlpha: Float = 0.85f,
    val disabledAlpha: Float = 0.45f,
    val animateStateChange: Boolean = true,
    val showAccentStrip: Boolean = false,
    val applyToFlagCards: Boolean = true,
    val applyToCategoryCards: Boolean = true,
    val presetStyle: String = "Sharp Dark Card"
)

/**
 * Category 8: Button Customization (25 settings).
 */
@Immutable
data class ButtonStyleConfig(
    val defaultVariant: ButtonVisualVariant = ButtonVisualVariant.FILLED,
    val widthMode: ButtonWidthMode = ButtonWidthMode.WRAP,
    val backgroundColorOverride: Long? = null,
    val textColorOverride: Long? = null,
    val iconColorOverride: Long? = null,
    val heightDp: Int = 46,
    val cornerRadiusDp: Int = 10,
    val showBorder: Boolean = true,
    val borderColorOverride: Long? = null,
    val borderWidthDp: Float = 1.0f,
    val horizontalPaddingDp: Int = 16,
    val verticalPaddingDp: Int = 10,
    val textSizeSp: Float = 13.5f,
    val fontWeight: Int = 600,
    val elevationDp: Float = 0f,
    val transparency: Float = 1.0f,
    val pressedScale: Float = 0.98f,
    val disabledAlpha: Float = 0.4f,
    val showLoadingSpinnerOnBusy: Boolean = true,
    val iconSpacingDp: Int = 8,
    val uppercaseLabels: Boolean = false,
    val animatePress: Boolean = true,
    val outlinedUseAccentBorder: Boolean = true,
    val textButtonUnderline: Boolean = false,
    val presetStyle: String = "Clean Contrast"
)

/**
 * Category 9: Icon Customization (25 settings — respects existing XML vector icons).
 */
@Immutable
data class IconStyleConfig(
    val globalSizeDp: Int = 22,
    val toolbarIconSizeDp: Int = 22,
    val navIconSizeDp: Int = 24,
    val settingsIconSizeDp: Int = 20,
    val flagActionIconSizeDp: Int = 18,
    val primaryColorOverride: Long? = null,
    val activeColorOverride: Long? = null,
    val inactiveColorOverride: Long? = null,
    val showIconBackground: Boolean = false,
    val iconBgColorOverride: Long? = null,
    val iconBgShape: IconContainerShape = IconContainerShape.ROUNDED_SQUARE,
    val iconPaddingDp: Int = 6,
    val strokeAlpha: Float = 1.0f,
    val iconAlpha: Float = 1.0f,
    val visualStyle: IconVisualStyle = IconVisualStyle.ROUNDED,
    val highContrastIcons: Boolean = false,
    val monochromeIcons: Boolean = false,
    val centerAlignIcons: Boolean = true,
    val labelIconSpacingDp: Int = 10,
    val badgeDotColorOverride: Long? = null,
    val animateIconTint: Boolean = true,
    val iconSetPreset: String = "MetaTools Crisp",
    val preserveCustomXmlIcons: Boolean = true,
    val accentTintForPrimaryActions: Boolean = true,
    val crispVectorRendering: Boolean = true
)
