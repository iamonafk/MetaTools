package com.example.data.theme

/**
 * Searchable registry cataloging all 20 Theme Categories x 25 Features = 500 functional features
 * inside Settings -> Themes & Appearance.
 */
enum class ThemeCategoryId(val index: Int, val title: String, val subtitle: String) {
    PRESETS(1, "Theme Presets", "25 curated Black & White, AMOLED, Dark, Light & Color themes"),
    BACKGROUND(2, "App Background & Photo Theme", "Custom gallery photos, per-screen backgrounds & gradients"),
    COLORS(3, "Colors", "All 25 surface, text, border, accent, button & control color tokens"),
    FONTS(4, "Custom Fonts & Typography", "Device fonts, TTF/OTF import, per-section sizes, weight & spacing"),
    APP_BAR(5, "Toolbar / App Bar", "Height, title align, icon order, elevation, dividers & scroll behavior"),
    BOTTOM_NAV(6, "Bottom Navigation", "Height, icon/label sizing, indicator pills & active/inactive colors"),
    CARDS(7, "Cards & Containers", "Style, radius, borders, padding, density, shadows & transparency"),
    BUTTONS(8, "Buttons", "Variants, radius, borders, height, padding, states & uppercase toggle"),
    ICONS(9, "Icons", "Global/bar/flag icon sizing, colors, containers & vector rendering"),
    DIALOGS(10, "Dialogs & Bottom Sheets", "Modal scrim, corners, padding, title/body sizes & drag handle"),
    SEARCH_UI(11, "Search Appearance", "Search bar shape, border, highlight style & recent chips"),
    CONTROLS(12, "Switches & Controls", "Switch, checkbox, radio, slider, progress & haptic toggles"),
    ANIMATIONS(13, "Animations & Motion", "Transition styles, speed multiplier, reduced motion & perf mode"),
    LAYOUT(14, "Layout & Spacing", "Density presets, margins, item spacing, dividers & tablet width"),
    SYSTEM_BARS(15, "Status Bar & System UI", "Status/nav bar colors, icon brightness, cutouts & insets"),
    MANAGEMENT(16, "Theme Management", "Save, rename, duplicate, delete, JSON import/export & scheduling"),
    ACCESSIBILITY(17, "Accessibility & Readability", "WCAG contrast check, high contrast, large text & touch targets"),
    SETTINGS_UI(18, "Settings UI Customization", "Customize inspector cards, badges, dividers & preview strips"),
    ADVANCED(19, "Advanced Customization", "Per-screen overrides, raw JSON editor, presets & undo history"),
    PERFORMANCE(20, "Performance & Stability", "Bitmap/font LRU cache caps, downsampling, blur caps & diagnostics")
}

data class ThemeFeatureDescriptor(
    val globalNumber: Int,
    val category: ThemeCategoryId,
    val itemInCategory: Int,
    val title: String,
    val keywords: String
)

object ThemeFeatureRegistry {

    private val rawCategoryItems: Map<ThemeCategoryId, List<String>> = mapOf(
        ThemeCategoryId.PRESETS to listOf(
            "Default Black & White", "Pure AMOLED Black", "Midnight Dark", "Graphite Dark", "Charcoal Dark",
            "Minimal White", "Light Gray", "OLED Dark", "Deep Navy", "Ocean Blue",
            "Royal Purple", "Cyber Purple", "Emerald Green", "Forest Green", "Crimson Red",
            "Rose Pink", "Sunset Orange", "Golden Theme", "Silver Theme", "Monochrome Theme",
            "Material Dark", "Material Light", "High Contrast", "Minimal Professional", "Custom Preset"
        ),
        ThemeCategoryId.BACKGROUND to listOf(
            "Global solid background color", "Global image background (Photo Picker / SAF)",
            "Home screen background", "Flags screen background", "Tools screen background",
            "Profile screen background", "Settings screen background", "Dialog background",
            "Two-color gradient background", "Three-color gradient background",
            "Gradient direction", "Gradient intensity", "Background blur toggle",
            "Background blur level", "Background brightness", "Background contrast",
            "Background opacity", "Background dark overlay", "Background overlay opacity",
            "Background image scaling", "Background image position / pan", "Background image crop",
            "Background rotation", "Background reset", "Background presets & live preview"
        ),
        ThemeCategoryId.COLORS to listOf(
            "Primary color", "Secondary color", "Accent color", "Background color", "Surface color",
            "Card color", "Dialog color", "Navigation color", "Toolbar color", "Selected item color",
            "Unselected item color", "Primary text color", "Secondary text color", "Disabled text color",
            "Border color", "Divider color", "Icon color", "Button color", "Switch color",
            "Checkbox color", "Slider color", "Progress color", "Search highlight color",
            "Error color", "Success color"
        ),
        ThemeCategoryId.FONTS to listOf(
            "Default system font selection", "Browse device fonts", "Import custom TTF font",
            "Import custom OTF font", "Validate font file", "Preview font before applying",
            "Global font application", "Heading font", "Body font", "Button font",
            "Navigation font", "Flag name font", "Flag code font", "Category header font",
            "Font scale / size adjustment", "Heading size adjustment", "Body size adjustment",
            "Font weight control", "Letter spacing adjustment", "Line height adjustment",
            "Text alignment options", "Favorite fonts list", "Recent fonts list",
            "Reset font settings", "Remove imported fonts"
        ),
        ThemeCategoryId.APP_BAR to listOf(
            "Toolbar height", "Toolbar background color", "Toolbar text color", "Toolbar icon color",
            "Title font size", "Title font weight", "Title alignment", "Search icon visibility & align",
            "Settings icon visibility & align", "Toolbar elevation", "Toolbar border",
            "Toolbar divider", "Toolbar transparency", "Toolbar padding", "Toolbar icon arrangement",
            "Centered title toggle", "Compact toolbar mode", "Large header mode", "Sticky toolbar toggle",
            "Toolbar scroll behavior", "Toolbar animation", "Show logo in header",
            "Hide toolbar during scroll focus", "Toolbar presets", "Reset toolbar"
        ),
        ThemeCategoryId.BOTTOM_NAV to listOf(
            "Navigation bar background color", "Navigation bar height", "Icon size", "Label size",
            "Active icon color", "Inactive icon color", "Active label color", "Inactive label color",
            "Selected item background", "Navigation border", "Navigation elevation",
            "Navigation item padding", "Icon and label spacing", "Show or hide labels",
            "Show or hide icons", "Active indicator toggle", "Indicator shape", "Indicator color",
            "Navigation transparency", "Tab transition animation", "Compact navigation mode",
            "Large navigation mode", "Bold selected label", "Navigation presets",
            "Reset navigation settings"
        ),
        ThemeCategoryId.CARDS to listOf(
            "Card background color", "Card border toggle", "Card border color", "Card border thickness",
            "Card corner radius", "Card inner padding", "Card outer margin", "Card elevation",
            "Card shadow intensity", "Card transparency", "Card minimum height", "Card maximum width",
            "Compact card mode", "Expanded card mode", "Card spacing", "Card divider visibility",
            "Selected card color", "Pressed card opacity", "Disabled card opacity",
            "Card state animation", "Accent strip indicator", "Card container style",
            "Apply to Flag & Category cards", "Card style presets", "Reset card settings"
        ),
        ThemeCategoryId.BUTTONS to listOf(
            "Button background color", "Button text color", "Button icon color", "Button height",
            "Button width mode", "Button corner radius", "Button border toggle", "Button border color",
            "Button border width", "Button padding", "Button text size", "Button font weight",
            "Button elevation", "Button transparency", "Primary vs tonal variant",
            "Outlined button style", "Text button underline", "Pressed button scale",
            "Disabled button opacity", "Loading state spinner", "Button icon spacing",
            "Uppercase labels toggle", "Button press animation", "Button presets", "Reset buttons"
        ),
        ThemeCategoryId.ICONS to listOf(
            "Global icon size", "Toolbar icon size", "Navigation icon size", "Settings icon size",
            "Flag action icon size", "Global icon color", "Active icon color", "Inactive icon color",
            "Icon background toggle", "Icon background color", "Icon background shape", "Icon padding",
            "Icon stroke alpha", "Icon transparency", "Rounded vs Outlined vs Filled vs Minimal",
            "High contrast icon tint", "Monochrome icons toggle", "Icon alignment",
            "Icon-label spacing", "Badge accent tint", "Icon tint animation", "Icon set preset",
            "Preserve custom MetaTools XML icons", "Primary action accent tint", "Reset icons"
        ),
        ThemeCategoryId.DIALOGS to listOf(
            "Dialog background color", "Dialog overlay scrim color", "Scrim darkness opacity",
            "Dialog corner radius", "Dialog border toggle", "Dialog border color", "Dialog border thickness",
            "Dialog padding", "Dialog title color", "Dialog title size", "Dialog content color",
            "Dialog content size", "Dialog button spacing", "Dialog elevation",
            "Dialog transparency", "Bottom sheet handle toggle", "Bottom sheet handle color",
            "Preferred dialog position", "Dialog maximum width", "Dialog maximum height fraction",
            "Dialog divider color", "Dialog enter/exit animation", "Backdrop blur when supported",
            "Dialog presets", "Reset dialogs"
        ),
        ThemeCategoryId.SEARCH_UI to listOf(
            "Search bar background", "Search bar text color", "Search placeholder color",
            "Search icon color", "Clear icon color", "Search border toggle", "Search border color",
            "Focused search border color", "Search border thickness", "Search bar height",
            "Search bar radius", "Search field shape", "Search cursor color",
            "Search result highlight color", "Search highlight style", "Recent search chips toggle",
            "Recent chip background color", "Recent chip text color", "Recent chip radius",
            "Search horizontal padding", "Search input text size", "Focus badge toggle",
            "Search focus animation", "Compact search mode", "Reset search UI"
        ),
        ThemeCategoryId.CONTROLS to listOf(
            "Switch active track color", "Switch inactive track color", "Switch active thumb color",
            "Switch inactive thumb color", "Switch size scale", "Switch thumb shape",
            "Checkbox active color", "Checkbox inactive border", "Checkbox checkmark tint",
            "Radio active color", "Radio inactive color", "Slider active track color",
            "Slider inactive track color", "Slider thumb color", "Slider track thickness",
            "Slider thumb size", "Progress bar active color", "Progress bar track color",
            "Progress stroke thickness", "Selected chip fill", "Unselected chip fill",
            "Control chip radius", "Haptic toggle feedback", "48dp minimum touch target", "Reset controls"
        ),
        ThemeCategoryId.ANIMATIONS to listOf(
            "Master animations toggle", "Animation duration scale", "Reduced motion mode",
            "Performance mode (zero lag)", "Screen transition style", "Tab switching animation",
            "Card expand/collapse animation", "Button press animation", "Dialog fade animation",
            "Search expand animation", "Ripple effect toggle", "Ripple alpha strength",
            "List item fade toggle", "Progress smooth animation", "Overscroll glow toggle",
            "Header elevation transition", "Theme color morph animation", "Spring damping",
            "Spring stiffness", "Disable blur in performance mode", "Large list anim threshold",
            "Preview transition duration", "Sheet slide duration", "Snackbar animation", "Reset animations"
        ),
        ThemeCategoryId.LAYOUT to listOf(
            "Layout density mode", "Screen horizontal padding", "Screen vertical padding",
            "Section spacing", "Item spacing", "Flag card spacing", "Category card spacing",
            "Divider thickness", "Divider horizontal inset", "Divider opacity",
            "Grid column spacing", "Maximum readable content width", "Tablet centered layout",
            "Compact row height", "Comfortable row height", "Badge horizontal padding",
            "Badge vertical padding", "Icon-text gap", "Scrollbar edge padding",
            "Bottom scroll clearance", "Global corner radius scale", "Global border thickness scale",
            "Header gap below", "Dialog inner gap", "Reset layout spacing"
        ),
        ThemeCategoryId.SYSTEM_BARS to listOf(
            "Status bar background color", "Status bar icon brightness", "Navigation bar color",
            "Navigation bar icon brightness", "Match toolbar color", "Match bottom nav color",
            "Transparent status overlay", "Transparent nav overlay", "Edge-to-edge system bars",
            "Display cutout insets compatibility", "Gesture navigation bar compatibility",
            "Keyboard / IME insets compatibility", "Hide status bar divider",
            "Navigation bar contrast guard", "Follow system dark/light mode",
            "Auto dark theme selection", "Auto light theme selection", "High contrast system icons",
            "Status scrim opacity", "Nav scrim opacity", "Compact landscape bars",
            "Dim status bar behind dialogs", "Status bar tint over photo",
            "Enforce readable system icons", "Reset system bar settings"
        ),
        ThemeCategoryId.MANAGEMENT to listOf(
            "Create custom theme", "Save current edits as theme", "Rename custom theme",
            "Duplicate custom theme", "Delete custom theme", "Apply theme instantly",
            "Live preview draft before applying", "Theme change history timeline",
            "Restore previous theme (Undo)", "Recent themes list", "Favorite themes toggle",
            "Export theme configuration JSON", "Share theme JSON externally",
            "Import theme configuration JSON", "Reset theme to Default Black & White",
            "Reset current edited section", "Backup & restore all themes JSON",
            "Scheduled auto theme switch toggle", "Day/Night schedule hours",
            "System theme auto sync", "Custom theme gallery browser",
            "Theme schema version check", "Theme JSON validation",
            "Compatibility check", "Theme search filter"
        ),
        ThemeCategoryId.ACCESSIBILITY to listOf(
            "High contrast mode", "Large text accessibility mode", "Extra contrast text boost",
            "Reduce transparency", "Reduce blur effects", "Larger touch targets",
            "Custom minimum touch target dp", "Auto dark readability overlay on photos",
            "Target WCAG contrast ratio selector", "Live low-contrast warning indicator",
            "Auto-fix low contrast buttons", "Bold important labels", "Force button outlines",
            "Prevent text clipping", "Underline interactive links", "Color-blind safe status badges",
            "High-visibility focus ring", "Disable decorative shadows",
            "Simplify gradients for readability", "Enforce readable flag code font",
            "Minimum font scale floor", "Maximum font scale ceiling",
            "Verbose accessibility semantics", "Accessibility presets", "Reset accessibility"
        ),
        ThemeCategoryId.SETTINGS_UI to listOf(
            "Settings section card style", "Category header text size", "Setting item title size",
            "Setting item subtitle size", "Show category icons toggle", "Show feature count badges",
            "Show inline setting previews", "Show per-section reset shortcuts",
            "Show Themes & Appearance search bar", "Expand first category by default",
            "Single-accordion expand mode", "Group dividers visibility", "Compact settings rows",
            "Highlight modified sections", "Active theme summary card visibility",
            "Quick preset strip visibility", "Contrast audit banner visibility",
            "Icon tint follows accent", "Chevron tint override", "Badge background override",
            "Sticky live preview strip toggle", "Sticky Apply/Cancel bar toggle",
            "Advanced capability badges", "Accordion expand animation", "Reset settings UI"
        ),
        ThemeCategoryId.ADVANCED to listOf(
            "Enable screen-specific overrides", "Select target screen (Global/Home/Flags/Tools/Profile/Settings/Dialogs)",
            "Override priority indicator", "Maximum undo history capacity", "Auto-save draft on pause",
            "Strict JSON import validation", "Raw JSON theme config editor", "Custom palette label",
            "Quick component color presets", "Quick typography presets", "Quick spacing presets",
            "Quick corner radius presets", "Quick button presets", "Quick card presets",
            "Quick navigation presets", "Quick toolbar presets", "Quick dialog presets",
            "Quick search UI presets", "Live diff vs default count", "Export include screen overrides",
            "Export include font metadata", "Export include photo transform metadata",
            "Show live diagnostics card", "Clear all screen overrides", "Schema compatibility metadata"
        ),
        ThemeCategoryId.PERFORMANCE to listOf(
            "Bitmap LRU cache size cap (MB)", "Bitmap max decode dimension cap (px)",
            "Font LRU cache entry limit", "Downsample large images automatically",
            "Decode photos on background Dispatcher.IO", "Release stale bitmaps on theme switch",
            "Clear blur cache on memory trim", "Skip blur automatically in Performance Mode",
            "Reduce shadow overdraw", "Maximum blur radius cap", "Disk save debounce interval (ms)",
            "Hardware acceleration hint", "Safe fallback on corrupt/missing font",
            "Safe recovery on corrupt/missing photo", "Zero recomposition decoding lock",
            "Cache gradient brushes cleanly", "Bounded preview thumbnail size",
            "Track photo & font load timing metrics", "Auto trim memory caches in background",
            "History snapshot retention cap", "Low-RAM safe fallback profile",
            "Imported photo file size safety cap", "Imported font file size safety cap",
            "Live theme performance diagnostics viewer", "Clear image & font caches now"
        )
    )

    val allFeatures: List<ThemeFeatureDescriptor> by lazy {
        var counter = 1
        ThemeCategoryId.entries.flatMap { cat ->
            val items = rawCategoryItems[cat].orEmpty()
            items.mapIndexed { idx, title ->
                ThemeFeatureDescriptor(
                    globalNumber = counter++,
                    category = cat,
                    itemInCategory = idx + 1,
                    title = title,
                    keywords = "${cat.title} ${cat.subtitle} $title".lowercase()
                )
            }
        }
    }

    fun featuresForCategory(category: ThemeCategoryId): List<ThemeFeatureDescriptor> =
        allFeatures.filter { it.category == category }

    fun searchFeatures(query: String): List<ThemeFeatureDescriptor> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        return allFeatures.filter { it.keywords.contains(q) }
    }

    fun matchingCategories(query: String): Set<ThemeCategoryId> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return ThemeCategoryId.entries.toSet()
        return allFeatures
            .filter { it.keywords.contains(q) }
            .map { it.category }
            .toSet()
    }
}
