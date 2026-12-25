package com.example.data.devoptions

import com.example.model.DevCategoryGroup

internal fun buildExtendedCatalogPart1(b: DevCatalogBuilder) {
    // Helper to define rich, unique per-category domain controls cleanly
    fun DevCategoryScope.stdSuite(
        prefix: String,
        scopeLabel: String,
        toggles: List<Pair<String, String>>,
        modeOptions: List<String>,
        thresholdLabel: String,
        thresholdUnit: String = "px",
        actionKey: String? = null,
        actionTitle: String? = null,
        actionId: String? = null
    ) {
        toggles.forEachIndexed { idx, (k, desc) ->
            sw(k, desc.substringBefore(" — "), desc, def = idx < 3, scope = scopeLabel)
        }
        dd("${prefix}_mode", "$scopeLabel Mode", "Active inspection mode for $scopeLabel.", modeOptions, modeOptions.first(), scope = scopeLabel)
        sl("${prefix}_threshold", thresholdLabel, "Numeric threshold applied inside $scopeLabel.", 16f, 0f, 128f, 2f, thresholdUnit, scope = scopeLabel)
        sw("${prefix}_show_overlay", "Show Diagnostic Badges", "Displays compact metric badges in $scopeLabel.", def = true, scope = scopeLabel)
        sw("${prefix}_export_json", "Include in Export Bundle", "Adds $scopeLabel snapshot when exporting diagnostics.", def = false, scope = scopeLabel)
        sw("${prefix}_auto_refresh", "Auto-Refresh on Resume", "Refreshes $scopeLabel readings whenever returning.", def = true, scope = scopeLabel)
        if (actionKey != null && actionTitle != null && actionId != null) {
            act(actionKey, actionTitle, "Opens or executes $scopeLabel.", actionId, scope = scopeLabel)
        }
    }

    b.cat("adv_ui_insp", "Advanced UI Inspector", DevCategoryGroup.INSPECTORS, "Inspect live Compose colors, surfaces, shapes, and active theme tokens.", "UI Insp") {
        stdSuite("uii", "UI Inspector", listOf(
            "show_surface_hex" to "Show Surface Hex Values — Displays ARGB hex values for active surfaces.",
            "show_corner_radii" to "Show Corner Radii — Lists active card, button, and dialog corner dp.",
            "show_border_widths" to "Show Border Widths — Reports stroke width applied to AMOLED cards.",
            "show_elevation_dp" to "Show Card Elevation — Reports tonal and shadow elevation values.",
            "show_alpha_layers" to "Show Card Alpha — Reports photo-overlay opacity values.",
            "highlight_spacing_grid" to "Verify 8dp Spacing Grid — Flags elements diverging from 8dp rhythm.",
            "show_active_theme_id" to "Show Active Theme ID — Displays selected MetaTools preset ID.",
            "show_light_surface_flag" to "Show Light/Dark Flag — Reports resolved isLightSurface state.",
            "show_component_counts" to "Count Active Token Entries — Counts inspected theme token entries.",
            "check_zero_elevation" to "Audit AMOLED Flatness — Checks flat surfaces for OLED efficiency.",
            "check_ripple_contrast" to "Check Ripple Contrast — Verifies ink feedback visibility on black.",
            "show_shape_family" to "Show Shape Scale — Displays small, medium, and large rounded shapes.",
            "show_button_height" to "Show Button Heights — Checks minimum 48dp touch height compliance.",
            "compare_default_bw" to "Compare vs Default B&W — Shows token deltas from pure AMOLED theme."
        ), listOf("Summary", "Tokens", "Grid", "Contrast"), "Tolerance Threshold", "dp", "launch_ui_insp", "Launch UI Inspector", "open_ui_inspector")
    }

    b.cat("layout_bounds", "Layout Bounds Inspector", DevCategoryGroup.INSPECTORS, "Inspect screen padding, card bounds, margins, and spacing metrics.", "Bounds") {
        stdSuite("lb", "Layout Bounds", listOf(
            "show_screen_margins" to "Show Screen Outer Margins — Reports horizontal & vertical screen padding.",
            "show_card_padding" to "Show Card Internal Padding — Reports inner padding values across cards.",
            "show_section_spacing" to "Show Section Vertical Gaps — Reports gap dp between adjacent sections.",
            "show_header_height" to "Show Top Bar Height — Measures standard header vertical height.",
            "show_bottom_bar_height" to "Show Bottom Nav Height — Measures sticky bottom navigation bar height.",
            "show_content_max_width" to "Show Tablet Max Width — Reports adaptive widthIn() constraint.",
            "check_overflow_risk" to "Flag Horizontal Overflow — Highlights tight rows at narrow widths.",
            "check_clipping_bounds" to "Audit Clipping Bounds — Notes rounded-clip containers.",
            "measure_safe_area" to "Measure Safe Content Box — Computes drawable height minus system bars.",
            "show_aspect_buckets" to "Show Aspect Ratio Bucket — Classifies tall, standard, and square ratios.",
            "show_baseline_grid" to "Show Baseline Rhythm — Displays 4dp/8dp grid alignment status.",
            "check_min_touch_rect" to "Verify 48x48dp Hit Rects — Checks interactive control target sizes.",
            "warn_zero_padding" to "Warn Zero-Padding Containers — Flags edge-touching text rows.",
            "show_divider_thickness" to "Show Hairline Width — Displays divider dp and pixel thickness."
        ), listOf("Metrics", "Checklist", "Wireframe"), "Warning Margin", "dp")
    }

    b.cat("component_insp", "Component Inspector", DevCategoryGroup.INSPECTORS, "Inspect MetaTools reusable Material 3 component configurations.", "Components") {
        stdSuite("cmp", "Component Inspector", listOf(
            "inspect_buttons" to "Inspect Buttons — Checks Primary, Outlined, and Pill button tokens.",
            "inspect_cards" to "Inspect Cards — Audits card radius, fill, and border rules.",
            "inspect_chips" to "Inspect Filter Chips — Checks selection contrast and spacing.",
            "inspect_text_fields" to "Inspect Text Inputs — Checks placeholder contrast and focus border.",
            "inspect_dialogs" to "Inspect Dialogs — Audits modal corner radius and scrim opacity.",
            "inspect_switches" to "Inspect Switches — Checks checked/unchecked track contrast.",
            "inspect_sliders" to "Inspect Sliders — Checks active track and thumb visibility.",
            "inspect_dividers" to "Inspect Dividers — Checks hairline color visibility on AMOLED.",
            "inspect_badges" to "Inspect Status Badges — Checks NEW/EXP/RISKY badge readability.",
            "inspect_headers" to "Inspect Section Headers — Checks uppercase tracking and weight.",
            "inspect_lists" to "Inspect Lazy List Rows — Checks uniform vertical padding.",
            "inspect_snackbars" to "Inspect Snackbar/Toasts — Checks contrast & dismissal timing.",
            "inspect_fabs" to "Inspect Action Pills — Checks icon+label spacing.",
            "inspect_dropdowns" to "Inspect Dropdown Menus — Checks menu border and row height."
        ), listOf("All Controls", "Interactive Only", "Issues Only"), "Component Spacing", "dp")
    }

    b.cat("view_hierarchy", "View Hierarchy Explorer", DevCategoryGroup.INSPECTORS, "Inspect active Activity, Window decor, and Compose host structure.", "Hierarchy") {
        stdSuite("vh", "View Hierarchy", listOf(
            "show_root_decor" to "Show DecorView Class — Displays root Android DecorView metadata.",
            "show_content_view" to "Show Content Host — Displays android.R.id.content child info.",
            "show_compose_view" to "Show ComposeView Node — Confirms Jetpack Compose root attachment.",
            "show_window_flags" to "Show Window Flags — Reads safe non-sensitive window flags.",
            "show_layer_count" to "Count Child Views — Reports exact Android ViewGroup child count.",
            "show_focus_view" to "Show Current Focus Node — Notes whether input focus is active.",
            "show_screen_hierarchy" to "Map MetaTools Tab Tree — Lists Home/Flags/Tools/Profile/Settings tree.",
            "show_overlay_stack" to "Show Active Overlay Stack — Lists open sheets, dialogs, and palette.",
            "detect_deep_nesting" to "Warn Deep View Nesting — Flags nesting depth beyond threshold.",
            "show_hardware_layer" to "Show Layer Type Status — Reports hardware vs software layer mode.",
            "show_visibility_flags" to "Show Visibility States — Lists visible/gone root layers.",
            "show_padding_totals" to "Show Root Insets Applied — Confirms zero double-inset padding.",
            "show_back_callbacks" to "List BackHandler Priority — Explains ordered back-press handling.",
            "redact_private_ids" to "Omit Internal Hash Codes — Keeps hierarchy output clean and readable."
        ), listOf("Tree", "Summary", "Overlays"), "Nesting Warning", "lvl")
    }

    b.cat("density_analyzer", "Screen Density Analyzer", DevCategoryGroup.INSPECTORS, "Analyze DPI buckets, px↔dp↔sp conversion, and asset scaling.", "Density") {
        stdSuite("da", "Density Analyzer", listOf(
            "show_exact_dpi" to "Show Exact densityDpi — Displays integer Android DPI bucket value.",
            "show_float_density" to "Show Float Density Factor — Displays exact px-per-dp multiplier.",
            "show_scaled_density" to "Show Font Scaled Factor — Displays exact px-per-sp multiplier.",
            "show_xdpi_ydpi" to "Show Physical xdpi/ydpi — Reports physical panel PPI estimates.",
            "show_dp_converter" to "Show Live dp↔px Table — Converts 8, 16, 24, 48dp to pixels.",
            "show_sp_converter" to "Show Live sp↔px Table — Converts 11, 14, 16, 22sp to pixels.",
            "show_smallest_width" to "Show swXXXdp Class — Reports Android resource qualifier bucket.",
            "check_xxhdpi_match" to "Check Asset Scale Bucket — Compares vector vs raster asset sharpness.",
            "show_screen_inches" to "Estimate Diagonal Inches — Calculates approximate screen diagonal.",
            "warn_nonstandard_dpi" to "Detect Display Zoom Override — Notes custom OS display size scaling.",
            "show_width_height_px" to "Show Raw Resolution (px) — Displays exact display pixel dimensions.",
            "show_width_height_dp" to "Show Logical Size (dp) — Displays exact logical canvas dimensions.",
            "check_vector_sharpness" to "Verify Vector Crispness — Confirms XML icons stay sharp at any DPI.",
            "compare_reference_360" to "Compare vs 360dp Baseline — Flags narrow phone layout constraints."
        ), listOf("Live Metrics", "Conversion Table", "Buckets"), "Baseline Width", "dp", "open_density", "Open Insets & Density Inspector", "open_insets_inspector")
    }

    b.cat("window_insets", "Window Insets Inspector", DevCategoryGroup.INSPECTORS, "Inspect live status bar, navigation bar, cutout, and IME insets.", "Insets") {
        stdSuite("wi", "Window Insets", listOf(
            "inspect_status_bar" to "Status Bar Inset — Reports top status bar px and dp height.",
            "inspect_nav_bar" to "Navigation Bar Inset — Reports bottom nav/gesture bar height.",
            "inspect_display_cutout" to "Display Cutout Inset — Reports notch/punch-hole safe margins.",
            "inspect_system_gestures" to "System Gesture Insets — Reports left/right back-gesture zones.",
            "inspect_mandatory_gestures" to "Mandatory Gesture Area — Reports non-overridable home bar area.",
            "inspect_tappable_element" to "Tappable System Insets — Reports clickable bar zones.",
            "inspect_ime_height" to "Live IME Keyboard Inset — Updates live while keyboard is open.",
            "inspect_waterfall" to "Waterfall Edge Inset — Reports curved-edge inset if present.",
            "verify_no_double_pad" to "Check Double-Inset Guard — Checks safe nested Scaffold padding.",
            "show_raw_px_insets" to "Show Raw Pixel Values — Displays px alongside rounded dp values.",
            "warn_nav_overlap" to "Warn Nav Bar Overlap — Highlights controls close to gesture bar.",
            "warn_cutout_overlap" to "Warn Cutout Overlap — Flags top elements touching notch area.",
            "track_ime_animation" to "Show IME Visibility Flag — Displays open/closed keyboard state.",
            "show_landscape_insets" to "Check Landscape Side Bars — Notes side nav bar insets when rotated."
        ), listOf("Live Bars", "Cutout", "Gestures"), "Safe Edge Buffer", "dp")
    }

    b.cat("edge_to_edge", "Edge-to-Edge Diagnostics", DevCategoryGroup.INSPECTORS, "Verify Android 15/16 edge-to-edge compliance and transparent bars.", "Edge-to-Edge") {
        stdSuite("e2e", "Edge-to-Edge", listOf(
            "check_enable_edge" to "Confirm enableEdgeToEdge() — Verifies MainActivity edge-to-edge setup.",
            "check_transparent_status" to "Transparent Status Overlay — Checks status bar transparency state.",
            "check_transparent_nav" to "Transparent Nav Overlay — Checks navigation bar transparency state.",
            "check_light_status_icons" to "Light Status Icon Contrast — Verifies icon readability on AMOLED.",
            "check_light_nav_icons" to "Light Nav Icon Contrast — Verifies bottom icon readability.",
            "check_contrast_enforce" to "Note Nav Contrast Enforcement — Reports API 29+ contrast scrim behavior.",
            "check_ime_resize" to "Verify IME Safe Scrolling — Confirms keyboard never hides inputs.",
            "check_landscape_cutout" to "Verify Landscape Cutout Mode — Checks notch layout mode safely.",
            "check_dialog_edge" to "Check Modal Dialog Insets — Verifies full-screen modals respect bars.",
            "check_bottom_sheet_nav" to "Check Bottom Sheet Padding — Confirms gesture bar clearance.",
            "check_sdk35_behavior" to "Audit API 35/36 Compliance — Flags edge-to-edge API 35+ rules.",
            "check_root_background" to "Check Root Canvas Bleed — Confirms #000000 fills behind bars.",
            "warn_legacy_fits" to "Warn Legacy fitsSystemWindows — Checks for conflicting XML flags.",
            "show_bar_colors" to "Show Resolved Bar Colors — Lists active status & nav bar hex."
        ), listOf("Compliance", "Colors", "Warnings"), "Bar Contrast", "%")
    }

    b.cat("status_bar_cfg", "Status Bar Customization", DevCategoryGroup.UI_UX, "Preview and tune status bar icon contrast and color overrides.", "Status Bar") {
        stdSuite("sb", "Status Bar", listOf(
            "match_amoled_bg" to "Match AMOLED Background — Blends status bar cleanly with #000000.",
            "force_light_icons" to "Light Foreground Icons — Renders white clock/battery icons on dark.",
            "show_icon_contrast_warn" to "Contrast Readability Check — Warns if bar color lowers icon clarity.",
            "preview_transparent_bar" to "Transparent Overlay Preview — Shows content flowing behind top bar.",
            "respect_theme_override" to "Follow MetaTools Theme Bar — Syncs with Theme Studio settings.",
            "show_bar_height_dp" to "Show Status Bar Height — Reports active top bar dp in header.",
            "protect_top_touch" to "Guard Top Swipe Zone — Prevents gesture conflict near notification shade.",
            "sync_dark_mode_auto" to "Auto-Flip on Light Theme — Switches to dark icons on light themes.",
            "warn_api35_color_note" to "API 35+ Deprecation Note — Explains OS transparent bar enforcement.",
            "log_bar_state_change" to "Log Bar Appearance Changes — Tracks icon flip events in debug log.",
            "keep_clock_clear" to "Keep Safe Top Clearance — Adds subtle padding below top bar.",
            "show_bar_hex_badge" to "Show Active Bar Hex — Displays hex token in Bar Inspector.",
            "dim_in_lock_modal" to "Dim Bar During Lock Modal — Blends backdrop evenly when locked.",
            "restore_on_exit" to "Restore App Bar on Close — Reapplies MetaTools theme bars on exit."
        ), listOf("AMOLED", "Transparent", "Match Theme"), "Top Clearance", "dp")
    }

    b.cat("nav_bar_cfg", "Navigation Bar Customization", DevCategoryGroup.UI_UX, "Tune bottom system bar appearance and gesture-pill clearance.", "Sys Nav Bar") {
        stdSuite("nb", "Nav Bar", listOf(
            "match_amoled_nav" to "Match Bottom Nav Surface — Blends system bar with #000000.",
            "force_light_nav_icons" to "Light Nav Icon Style — Uses crisp white system buttons on dark.",
            "add_gesture_clearance" to "Add Gesture Pill Clearance — Keeps bottom controls clear of pill.",
            "detect_3button_mode" to "Detect 3-Button Navigation — Adjusts spacing for 3-button bars.",
            "detect_gesture_mode" to "Detect Gesture Navigation — Optimizes bottom edge padding.",
            "sync_theme_nav_bar" to "Sync With MetaTools Theme — Follows active nav bar color token.",
            "preview_nav_scrim" to "Preview Subtle Bottom Scrim — Tests dark gradient near gesture bar.",
            "warn_bottom_clip" to "Warn Bottom Content Clip — Flags clipped last list items.",
            "keep_ime_clear" to "Clear Keyboard Overlap — Replaces nav inset cleanly with IME.",
            "show_nav_height_dp" to "Show Nav Bar Height — Displays live height dp in Inspector.",
            "log_nav_mode_change" to "Log Nav Mode Switches — Records gesture/3-button transitions.",
            "check_nav_contrast" to "Verify Nav Button Contrast — Checks luminance vs background.",
            "protect_back_zone" to "Preserve Edge Back Gesture — Avoids horizontal traps at screen edge.",
            "restore_nav_on_close" to "Restore App Nav on Close — Reapplies main app nav colors."
        ), listOf("Gesture", "3-Button", "Auto"), "Extra Padding", "dp")
    }

    b.cat("toolbar_cfg", "Toolbar Configuration", DevCategoryGroup.UI_UX, "Configure Developer Options top toolbar elements and density.", "Toolbar") {
        stdSuite("tb", "Toolbar", listOf(
            "show_logo_icon" to "Show MetaTools Logo — Displays supplied logo icon in Dev header.",
            "show_version_chip" to "Show v3.42.76 Chip — Displays compact version badge beside title.",
            "show_palette_action" to "Show Command Palette Icon — Quick-launch button in top toolbar.",
            "show_safe_mode_badge" to "Show Safe Mode Pill — Highlights active Safe Mode status.",
            "show_lock_action" to "Show Lock Toggle Button — Quick-lock button when PIN is set.",
            "show_hide_button" to "Show Hide Panel Button — Explicit button returning to Home.",
            "compact_toolbar_height" to "Compact Header Height — Slightly slimmer top bar for small phones.",
            "show_modified_badge" to "Show Modified Count Badge — Displays active non-default count.",
            "show_bottom_hairline" to "Show Bottom Divider Line — Separates header from search bar.",
            "enable_double_tap_top" to "Double-Tap Title to Scroll Top — Jumps active list to index 0.",
            "keep_title_single_line" to "Prevent Title Wrap — Keeps Developer Options title crisp.",
            "center_title_option" to "Centered Title Alignment — Optional centered header layout.",
            "show_section_subtitle" to "Show Active Tab Subtitle — Displays current section description.",
            "show_icon_tooltips" to "Expose Icon Content Labels — TalkBack labels on all bar actions."
        ), listOf("Standard", "Compact", "Minimal"), "Header Height", "dp")
    }

    b.cat("bottom_nav_diag", "Bottom Navigation Diagnostics", DevCategoryGroup.INSPECTORS, "Verify existing Home/Flags/Tools/Profile navigation integrity.", "Bottom Nav") {
        stdSuite("bnd", "Bottom Nav Diag", listOf(
            "verify_4_tabs_only" to "Enforce Original 4 Main Tabs — Confirms Home/Flags/Tools/Profile only.",
            "confirm_dev_hidden" to "Confirm Dev Tab Is Hidden — Verifies Dev Options is NOT a bottom tab.",
            "check_icon_xml_refs" to "Verify Supplied XML Icons — Confirms ic_home/flags/tools/profile load.",
            "check_tab_labels" to "Check Tab Label Lengths — Verifies zero truncation at large font scale.",
            "check_touch_targets" to "Check 48dp Tab Targets — Confirms full touch height on nav items.",
            "check_active_contrast" to "Check Active Tint Contrast — Audits selected vs inactive tab color.",
            "check_nav_amoled_bg" to "Check Pure Black Nav Bar — Verifies AMOLED black default styling.",
            "check_tab_preservation" to "Check Tab State Retention — Verifies returning keeps active tab.",
            "check_badge_overflow" to "Check Badge Clearance — Guards against overlapping notification dots.",
            "check_landscape_fit" to "Check Landscape Tab Spacing — Verifies wide-screen alignment.",
            "check_settings_access" to "Verify Top Settings Button — Confirms Settings access untouched.",
            "check_search_shortcut" to "Verify Top Search Shortcut — Confirms Search jumps to Flags.",
            "check_back_to_flags" to "Verify Default Back Behavior — Confirms existing back navigation.",
            "log_tab_health_pass" to "Record Nav Integrity Check — Logs check pass inside Timeline."
        ), listOf("Integrity", "Icons", "Spacing"), "Label Cap", "ch")
    }

    b.cat("card_layout", "Card Layout Controls", DevCategoryGroup.UI_UX, "Fine-tune card surfaces, borders, spacing, and grouping inside Dev UI.", "Cards") {
        stdSuite("cl", "Card Layout", listOf(
            "rounded_cards" to "Rounded Card Geometry — Applies clean rounded corners across cards.",
            "outlined_cards" to "Subtle Border Outlines — Draws thin dark-gray borders on AMOLED.",
            "surface_contrast_step" to "Elevated Card Surface Step — Distinguishes cards from pure black.",
            "nested_card_flat" to "Flatten Nested Sub-Cards — Avoids thick double borders inside cards.",
            "compact_card_margins" to "Compact Vertical Card Gap — Tighter spacing in compact mode.",
            "expanded_card_padding" to "Generous Inner Card Padding — Roomy padding for readability.",
            "group_header_tint" to "Tint Expanded Group Header — Softly highlights open categories.",
            "show_card_footer_bar" to "Show Footer Action Bar — Displays Reset/Copy row on expanded items.",
            "card_accent_strip" to "Modified Left Accent Strip — Marks non-default rows visually.",
            "card_divider_inset" to "Inset Internal Dividers — Aligns hairline dividers with row text.",
            "uniform_card_width" to "Full-Width Fluid Cards — Stretches cards cleanly across container.",
            "limit_tablet_card_w" to "Tablet Max Card Width — Centers cards cleanly on large screens.",
            "card_zero_shadow" to "Zero Drop Shadow (AMOLED) — Crisp flat cards with no muddiness.",
            "card_ripple_clip" to "Clip Ripple to Card Shape — Keeps touch feedback inside corners."
        ), listOf("AMOLED Flat", "Outlined", "Elevated"), "Corner Radius", "dp")
    }

    b.cat("typography_insp", "Typography Inspector", DevCategoryGroup.INSPECTORS, "Inspect font families, sizes, weights, line heights, and scaling.", "Typography") {
        stdSuite("ty", "Typography", listOf(
            "show_heading_spec" to "Inspect Heading Scale — Shows resolved sp, weight, and family.",
            "show_body_spec" to "Inspect Body Scale — Shows resolved body text metrics.",
            "show_label_spec" to "Inspect Label Scale — Shows chip and button typography.",
            "show_mono_spec" to "Inspect Monospace Style — Shows code/ID/value text rendering.",
            "check_line_height_ratio" to "Check Line Height Ratio — Flags cramped line spacing <1.2x.",
            "check_letter_spacing" to "Show Letter Spacing (sp) — Reports tracking on uppercase headers.",
            "check_min_font_size" to "Flag Sub-10sp Text — Identifies tiny hard-to-read labels.",
            "check_font_scale_live" to "Show OS Font Scale Factor — Reports live system scale ratio.",
            "show_loaded_fonts" to "List Built-In & Custom Fonts — Checks ThemeFontManager registry.",
            "preview_pangram" to "Show Crispness Specimen — Displays flag & code readability sample.",
            "check_bold_hierarchy" to "Verify Weight Hierarchy — Compares heading vs body weights.",
            "check_tabular_nums" to "Check Numeric Alignment — Checks monospace alignment in counters.",
            "warn_ellipsis_risk" to "Detect Truncation Risk — Flags long titles at 1.3x+ scale.",
            "check_fallback_font" to "Check Unicode Glyph Support — Tests ▸ • → ✓ symbol rendering."
        ), listOf("Scale", "Specimen", "Fonts"), "Min Size", "sp")
    }

    b.cat("font_render", "Font Rendering Analyzer", DevCategoryGroup.INSPECTORS, "Analyze anti-aliasing, hinting, glyph coverage, and contrast.", "Font Render") {
        stdSuite("fr", "Font Rendering", listOf(
            "show_aa_status" to "Anti-Aliasing Status — Reports crisp text rendering status.",
            "show_subpixel_hint" to "Subpixel Rendering Note — Reports Compose text pipeline mode.",
            "test_latin_glyphs" to "Test ASCII & Flag Characters — Tests underscores, hyphens, digits.",
            "test_symbols_glyphs" to "Test UI Symbol Glyphs — Tests ▸ • ← → ± µ ≥ ≤ rendering.",
            "test_long_identifiers" to "Test Long Flag Name Wrapping — Checks wrapping without clipping.",
            "test_bold_readability" to "Test Bold Contrast on #000 — Evaluates heavy weight clarity.",
            "test_mono_readability" to "Test Mono Code Contrast — Evaluates JSON/ID snippet clarity.",
            "test_dim_text_contrast" to "Audit Secondary Gray Text — Checks muted labels against WCAG.",
            "check_custom_ttf_ok" to "Verify Imported TTF Health — Checks user-loaded fonts safely.",
            "check_font_padding" to "Check IncludeFontPadding — Reports vertical baseline alignment.",
            "warn_thin_weights" to "Warn Hairline Weights (<300) — Flags hard-to-read ultra-thin fonts.",
            "show_scaled_preview" to "Compare 1.0x / 1.3x / 1.6x — Previews responsive text scaling.",
            "check_rtl_numerals" to "Check Mixed Bidir Text — Verifies Latin IDs inside RTL context.",
            "log_font_fallback" to "Log Font Load Fallback — Notes missing font file recovery."
        ), listOf("Readability", "Glyphs", "Scaling"), "Test Scale", "%")
    }

    b.cat("icon_insp", "Icon Resource Inspector", DevCategoryGroup.INSPECTORS, "Inspect supplied XML vector drawables and icon sizing consistency.", "Icons") {
        stdSuite("ii", "Icon Inspector", listOf(
            "inspect_xml_home" to "Verify ic_home.xml — Checks drawable load & viewport size.",
            "inspect_xml_flags" to "Verify ic_flags.xml — Checks drawable load & tintability.",
            "inspect_xml_tools" to "Verify ic_tools.xml — Checks drawable load & tintability.",
            "inspect_xml_profile" to "Verify ic_profile.xml — Checks drawable load & tintability.",
            "inspect_xml_search" to "Verify ic_search.xml — Checks drawable load & tintability.",
            "inspect_xml_settings" to "Verify ic_settings.xml — Checks drawable load & tintability.",
            "inspect_logo_png" to "Verify ic_metatools_logo — Checks brand logo resolution.",
            "check_tint_consistency" to "Check Icon Tint Contrast — Audits icon color on AMOLED black.",
            "check_size_uniformity" to "Audit 20/24dp Uniformity — Checks consistent glyph sizes.",
            "check_mirrored_rtl" to "Audit AutoMirrored Icons — Flags directional icons needing mirror.",
            "check_filled_outlined" to "Check Filled vs Outlined Use — Ensures clear active/inactive cues.",
            "check_missing_desc" to "Audit Icon Content Desc — Flags interactive icons missing labels.",
            "check_vector_memory" to "Check Vector Drawable Cost — Notes lightweight XML memory footprint.",
            "preview_all_xml" to "Show All Supplied Drawables — Renders live preview grid in Inspector."
        ), listOf("Supplied XML", "Grid", "Audit"), "Preview Size", "dp")
    }

    b.cat("xml_viewer", "XML Resource Viewer", DevCategoryGroup.INSPECTORS, "Read-only inspection of bundled app XML drawables and metadata.", "XML Viewer") {
        stdSuite("xv", "XML Viewer", listOf(
            "view_ic_home" to "Inspect ic_home Descriptor — Displays dimensions & resource ID.",
            "view_ic_flags" to "Inspect ic_flags Descriptor — Displays dimensions & resource ID.",
            "view_ic_tools" to "Inspect ic_tools Descriptor — Displays dimensions & resource ID.",
            "view_ic_profile" to "Inspect ic_profile Descriptor — Displays dimensions & resource ID.",
            "view_ic_search" to "Inspect ic_search Descriptor — Displays dimensions & resource ID.",
            "view_ic_settings" to "Inspect ic_settings Descriptor — Displays dimensions & resource ID.",
            "view_strings_summary" to "Inspect strings.xml Count — Reports app_name & key string entries.",
            "view_colors_summary" to "Inspect colors.xml Summary — Reports XML fallback color entries.",
            "view_file_paths" to "Inspect file_paths.xml Note — Displays FileProvider scope summary.",
            "view_backup_rules" to "Inspect Backup Rules Summary — Reports extraction rule status.",
            "show_resource_ids" to "Show Numeric R.id/drawable — Lists runtime resolved resource IDs.",
            "readonly_lock" to "Strictly Read-Only Viewer — Never mutates compiled APK resources.",
            "copy_resource_name" to "Allow Copy Resource Name — One-tap copy of resource identifier.",
            "check_adaptive_icon" to "Verify Adaptive Launcher Icon — Confirms foreground/background XML."
        ), listOf("Drawables", "Values", "Provider"), "Max Lines", "ln")
    }

    b.cat("theme_res", "Theme Resource Analyzer", DevCategoryGroup.INSPECTORS, "Analyze MetaTools theme presets, colors, and AMOLED compliance.", "Theme Res") {
        stdSuite("tr", "Theme Resources", listOf(
            "analyze_default_bw" to "Audit Default B&W Theme — Verifies #000000 bg and #121212 cards.",
            "analyze_active_preset" to "Audit Active Theme Tokens — Lists background, card, text, accent.",
            "analyze_error_success" to "Audit Semantic Status Colors — Checks green/amber/red contrast.",
            "analyze_border_tokens" to "Audit Border Tokens — Verifies visible dividers on dark bg.",
            "analyze_input_tokens" to "Audit Input Field Colors — Checks text, cursor, and placeholder.",
            "analyze_dialog_tokens" to "Audit Dialog Surface Tokens — Checks modal contrast vs backdrop.",
            "check_hardcoded_risk" to "Verify Dynamic Theme Usage — Confirms LocalMetaTheme wiring.",
            "check_photo_overlay" to "Audit Photo Background Mode — Checks card readability over photo.",
            "check_dynamic_color" to "Check Material You Support — Reports Android 12+ dynamic availability.",
            "check_custom_fonts" to "Check Registered Font Count — Reports active custom font list.",
            "check_bar_sync" to "Audit System Bar Theme Sync — Checks status/nav bar token pairing.",
            "check_light_theme_legib" to "Audit Light Theme Legibility — Verifies dark text on white surfaces.",
            "check_theme_persistence" to "Verify Theme Save Storage — Confirms theme config readability.",
            "compare_theme_contrast" to "Summarize All Pair Ratios — Computes key WCAG contrast scores."
        ), listOf("Active Theme", "All Pairs", "AMOLED"), "Target Ratio", "x")
    }

    b.cat("contrast_analyzer", "Color Contrast Analyzer", DevCategoryGroup.INSPECTORS, "Real WCAG 2.1 luminance & contrast ratio calculator for active colors.", "Contrast") {
        stdSuite("ca", "Contrast Analyzer", listOf(
            "check_primary_text" to "Primary Text vs Background — Computes live contrast ratio.",
            "check_secondary_text" to "Secondary Text vs Card — Audits muted gray legibility.",
            "check_tertiary_text" to "Tertiary Text vs Card — Flags dim labels below 3.0:1.",
            "check_accent_on_bg" to "Accent vs Background — Audits link/active chip contrast.",
            "check_on_accent" to "On-Accent vs Accent — Verifies button text readability.",
            "check_success_color" to "Success Green vs Card — Verifies NEW/PASS badge legibility.",
            "check_warning_color" to "Warning Amber vs Card — Verifies EXP/WARN badge legibility.",
            "check_error_color" to "Error Red vs Card — Verifies FAIL/RISKY badge legibility.",
            "check_border_delta" to "Border vs Card Luminance — Ensures subtle visible card edges.",
            "show_relative_lum" to "Show Relative Luminance — Displays exact WCAG L values.",
            "show_aa_badge" to "Show AA Pass/Fail Badges — Flags ≥ 4.5:1 normal text standard.",
            "show_aaa_badge" to "Show AAA Pass/Fail Badges — Flags ≥ 7.0:1 enhanced standard.",
            "show_large_text_aa" to "Check Large Text (3.0:1) — Evaluates heading contrast rule.",
            "suggest_fix_luminance" to "Suggest Brighter Fallback — Advises lightness adjustment on fail."
        ), listOf("Active Theme", "Custom Pair", "WCAG AAA"), "Min Ratio", "x", "open_contrast", "Open Color Contrast Analyzer", "open_contrast_analyzer")
    }

    b.cat("a11y_inspector", "Accessibility Inspector", DevCategoryGroup.INSPECTORS, "Inspect TalkBack labels, hit targets, roles, and reading order.", "A11y Insp") {
        stdSuite("ai", "Accessibility Inspector", listOf(
            "audit_icon_buttons" to "Audit IconButton Labels — Verifies every icon button has description.",
            "audit_touch_48dp" to "Audit 48dp Hit Targets — Confirms compliant interactive sizing.",
            "audit_switch_roles" to "Audit Switch Semantics — Checks toggle state announcements.",
            "audit_heading_order" to "Audit Heading Semantics — Verifies logical screen reader flow.",
            "audit_live_regions" to "Audit Result Count Live Region — Checks dynamic match count cues.",
            "audit_error_announce" to "Audit Error Announcements — Checks inline validation feedback.",
            "audit_color_alone" to "Audit Color-Only Indicators — Verifies text/icon accompanies color.",
            "audit_focus_order" to "Audit Tab Traversal Order — Checks top-to-bottom keyboard order.",
            "audit_contrast_aa" to "Audit Contrast Compliance — Links live WCAG ratio check.",
            "audit_text_scaling" to "Audit Font Scale Resilience — Checks layout at 1.3x and 1.5x.",
            "audit_ime_actions" to "Audit Search IME Actions — Confirms keyboard Search action works.",
            "audit_dialog_dismiss" to "Audit Dialog Escape/Back — Confirms accessible modal closing.",
            "audit_progress_labels" to "Audit Progress Descriptions — Checks loading bar semantics.",
            "audit_decorative_null" to "Verify Decorative Null Desc — Avoids noisy TalkBack chatter."
        ), listOf("Full Audit", "Failures Only", "Checklist"), "Target Size", "dp")
    }

    b.cat("ui_consistency", "UI Consistency Checker", DevCategoryGroup.INSPECTORS, "Verify design system consistency across MetaTools screens.", "Consistency") {
        stdSuite("uc", "UI Consistency", listOf(
            "check_button_radii" to "Check Button Radius Match — Confirms consistent button rounding.",
            "check_card_borders" to "Check Card Border Uniformity — Audits 1dp AMOLED border style.",
            "check_header_casing" to "Check Section Header Style — Audits uppercase tracking pattern.",
            "check_chip_heights" to "Check Filter Chip Heights — Ensures consistent pill sizing.",
            "check_dialog_padding" to "Check Modal Padding Rhythm — Verifies uniform dialog margins.",
            "check_icon_weight" to "Check Icon Style Consistency — Audits filled vs outlined usage.",
            "check_spacing_scale" to "Check 4dp/8dp Grid Adherence — Flags odd spacing literals.",
            "check_mono_usage" to "Check Monospace Consistency — Audits code/ID/hex font usage.",
            "check_empty_states" to "Check Empty State Style — Verifies clear icon+text+action layout.",
            "check_error_banners" to "Check Error Banner Style — Audits red/amber severity consistency.",
            "check_search_bars" to "Check Rounded Search Bars — Verifies corner radius & clear icon.",
            "check_nav_consistency" to "Check Back Navigation Rules — Audits consistent back handling.",
            "check_amoled_parity" to "Check Pure Black Parity — Audits #000000 default canvas.",
            "check_toast_clarity" to "Check Action Feedback Style — Audits concise user confirmations."
        ), listOf("All Screens", "Dev Panel", "Themes"), "Grid Unit", "dp")
    }

    b.cat("screenshot_test", "Screenshot Testing", DevCategoryGroup.TESTING, "Prepare clean deterministic UI capture states for visual review.", "Screenshots") {
        stdSuite("sst", "Screenshot Test", listOf(
            "hide_volatile_times" to "Freeze Timestamps in Preview — Displays stable sample timestamps.",
            "hide_toast_overlay" to "Suppress Toasts During Capture — Keeps preview frames clean.",
            "force_stable_counters" to "Use Deterministic Sample Counts — Consistent counts for comparisons.",
            "show_capture_frame" to "Show Aspect Frame Guide — Previews 9:20 phone or 16:10 tablet frame.",
            "capture_light_variant" to "Queue Light Theme Variant — Previews light surface screenshot.",
            "capture_dark_variant" to "Queue AMOLED Dark Variant — Previews pure black screenshot.",
            "capture_compact_variant" to "Queue Compact Density Frame — Tests high-density list layout.",
            "capture_expanded_variant" to "Queue Expanded Density Frame — Tests roomy layout spacing.",
            "capture_empty_search" to "Preview Zero-Match State — Checks search empty-state artwork.",
            "capture_error_state" to "Preview Error Banner State — Checks readable error presentation.",
            "capture_safe_mode" to "Preview Safe Mode Banner — Checks warning banner contrast.",
            "capture_dialog_sample" to "Preview Confirmation Modal — Checks dialog alignment & scrim.",
            "no_external_upload" to "Keep Captures Local Only — Never uploads previews anywhere.",
            "note_android_limit" to "Note OS Capture Restriction — Explains MediaProjection requires consent."
        ), listOf("Phone 9:20", "Tall 9:21", "Tablet 4:3"), "Frame Width", "dp")
    }

    b.cat("visual_regression", "Visual Regression Testing", DevCategoryGroup.TESTING, "Compare theme token snapshots & layout baselines safely.", "Visual Diff") {
        stdSuite("vr", "Visual Regression", listOf(
            "save_token_baseline" to "Save Active Token Baseline — Captures theme color/spacing baseline.",
            "compare_vs_baseline" to "Diff Current vs Baseline — Flags color, radius, or font changes.",
            "flag_contrast_regress" to "Flag Contrast Regressions — Alerts if ratio drops below prior.",
            "flag_padding_shift" to "Flag Spacing Drift >2dp — Detects unintended margin changes.",
            "flag_radius_drift" to "Flag Corner Radius Drift — Highlights shape token changes.",
            "flag_font_scale_shift" to "Flag Font Scale Drift — Highlights heading/body size changes.",
            "flag_color_delta" to "Compute Hex Color Delta — Shows RGB channel distance.",
            "track_baseline_history" to "Store Baseline Date Stamp — Notes when reference was captured.",
            "check_amoled_regression" to "Guard Pure Black Background — Warns if #000000 drifts lighter.",
            "check_touch_regression" to "Guard 48dp Touch Minimum — Alerts if any target shrinks.",
            "check_icon_regression" to "Guard Supplied XML Icons — Verifies all core drawables remain.",
            "export_diff_summary" to "Export Token Diff Summary — Writes concise text diff report.",
            "keep_light_dark_sep" to "Separate Light/Dark Baselines — Avoids false cross-mode diffs.",
            "auto_clear_old_diffs" to "Cap Retained Diff History — Keeps last 10 comparison snapshots."
        ), listOf("Tokens", "Geometry", "Contrast"), "RGB Delta", "pt")
    }

    b.cat("ui_state_sim", "UI State Simulator", DevCategoryGroup.TESTING, "Safely preview loading, empty, error, offline, and busy states.", "State Sim") {
        stdSuite("uss", "UI State Simulator", listOf(
            "sim_loading_state" to "Preview Loading Skeleton — Shows loading indicator preview locally.",
            "sim_empty_state" to "Preview Empty State Card — Tests zero-item message & action.",
            "sim_error_state" to "Preview Error State Banner — Tests recovery action layout.",
            "sim_offline_state" to "Preview Offline Mode Badge — Tests offline UX messaging.",
            "sim_low_storage" to "Preview Low Storage Warning — Tests storage caution banner.",
            "sim_low_memory" to "Preview Low Memory Alert — Tests memory pressure UI notice.",
            "sim_safe_mode" to "Preview Safe Mode Notice — Tests safe recovery banner.",
            "sim_long_titles" to "Preview Ultra-Long Titles — Checks ellipsis & wrapping safety.",
            "sim_many_chips" to "Preview 20+ Filter Chips — Checks horizontal scroll ergonomics.",
            "sim_busy_operation" to "Preview Active Job Banner — Tests progress & cancel controls.",
            "sim_locked_state" to "Preview Dependency Locked Row — Checks dimmed disabled state.",
            "sim_unsupported_row" to "Preview Unsupported OS Row — Checks N/A badge explanation.",
            "sim_toast_preview" to "Preview Toast Text Layout — Tests long toast readability.",
            "auto_clear_on_exit" to "Auto-Reset Simulator on Exit — Never leaks fake states into real UI."
        ), listOf("Normal", "Loading", "Empty", "Error", "Offline"), "Sim Delay", "ms")
    }

    b.cat("responsive_test", "Responsive Layout Testing", DevCategoryGroup.TESTING, "Test Compact/Medium/Expanded breakpoints and fluid layouts.", "Responsive") {
        stdSuite("rl", "Responsive Test", listOf(
            "test_320dp_narrow" to "Check 320dp Small Phone — Flags wrapping risks at minimum width.",
            "test_360dp_phone" to "Check 360dp Standard Phone — Evaluates baseline handheld layout.",
            "test_412dp_large" to "Check 412dp Large Phone — Checks generous horizontal balance.",
            "test_600dp_medium" to "Check 600dp Foldable Inner — Evaluates medium breakpoint shift.",
            "test_840dp_expanded" to "Check 840dp Tablet Landscape — Checks two-column grid fit.",
            "check_fluid_widths" to "Verify fillMaxWidth Fluidity — Flags rigid hardcoded widths.",
            "check_max_line_length" to "Check Readable Line Width — Prevents stretched prose on tablets.",
            "check_chip_wrap" to "Check FlowRow Chip Wrapping — Ensures tidy multi-line chips.",
            "check_dialog_max_w" to "Check Tablet Dialog Width — Avoids overly wide modal cards.",
            "check_console_wrap" to "Check Console Line Wrapping — Tests long monospace outputs.",
            "check_split_screen" to "Check 50% Split-Screen Mode — Evaluates compact multi-window.",
            "check_freeform_resize" to "Check Dynamic Resize Events — Tests smooth recomposition.",
            "show_live_breakpoint" to "Show Active Breakpoint Chip — Displays live Compact/Med/Exp.",
            "warn_fixed_height" to "Warn Fixed Height Containers — Prevents clipped scaled text."
        ), listOf("Compact", "Medium", "Expanded"), "Preview Width", "dp")
    }

    b.cat("multi_screen", "Multi-Screen Preview", DevCategoryGroup.TESTING, "Evaluate layout behavior across phone, tablet, foldable, and landscape.", "Multi-Screen") {
        stdSuite("ms", "Multi-Screen", listOf(
            "preview_phone_small" to "Preset: Small Phone (320dp) — Narrow width check.",
            "preview_phone_std" to "Preset: Standard Phone (390dp) — Typical modern Android.",
            "preview_phone_pro" to "Preset: Large Phone (432dp) — Wide handheld density.",
            "preview_fold_cover" to "Preset: Foldable Cover (340dp) — Tall narrow cover screen.",
            "preview_fold_open" to "Preset: Foldable Open (720dp) — Near-square inner display.",
            "preview_tablet_port" to "Preset: Tablet Portrait (768dp) — Vertical tablet view.",
            "preview_tablet_land" to "Preset: Tablet Landscape (1024dp) — Wide desktop-class view.",
            "preview_chromebook" to "Preset: Desktop Window (1280dp) — Wide resizable window.",
            "show_grid_overlay" to "Show Column Count Guide — Displays 1 vs 2 vs 3 column fit.",
            "compare_two_presets" to "Compare Current vs Target — Computes width & padding delta.",
            "check_nav_rail_ready" to "Report Rail Readiness — Notes expanded-screen navigation fit.",
            "check_keyboard_wide" to "Check Wide Keyboard Ergonomics — Evaluates Ctrl+F/Ctrl+Shift+P.",
            "check_dialog_fit" to "Check Modal Fit Across Sizes — Ensures buttons stay reachable.",
            "show_density_note" to "Show Target DPI Note — Explains logical dp independence."
        ), listOf("Phone", "Foldable", "Tablet", "Desktop"), "Simulated Width", "dp")
    }

    b.cat("tablet_test", "Tablet Layout Testing", DevCategoryGroup.TESTING, "Tablet-specific spacing, column balance, and readability checks.", "Tablet") {
        stdSuite("tt", "Tablet Test", listOf(
            "enable_wide_centering" to "Center Content Column — Caps prose width with balanced margins.",
            "two_col_dashboard" to "Two-Column Dashboard Cards — Tiles metrics side-by-side.",
            "two_col_inspectors" to "Two-Column Inspector Grid — Reduces vertical scrolling on tablet.",
            "check_thumb_reach" to "Check Bottom Control Reach — Evaluates large-screen ergonomics.",
            "check_dialog_center" to "Center Modal Dialogs — Avoids edge-to-edge stretched modals.",
            "check_search_width" to "Cap Rounded Search Bar Width — Maintains crisp search geometry.",
            "check_chip_density" to "Single-Row Expanded Filters — Displays all chips without scrolling.",
            "check_console_font" to "Slightly Larger Console Text — Improves wide-screen legibility.",
            "check_mouse_hover" to "Verify Trackpad Hover States — Highlights cards under pointer.",
            "check_kbd_shortcuts" to "Verify Hardware Keyboard Ops — Tests Ctrl+Shift+D / Ctrl+F.",
            "show_tablet_badge" to "Show Tablet Breakpoint Badge — Identifies sw600dp+ devices.",
            "check_split_view_ready" to "Check Master-Detail Readiness — Notes inspector list-detail fit.",
            "check_aspect_16_10" to "Check 16:10 Landscape Fit — Evaluates short-height layout.",
            "avoid_stretched_rows" to "Keep Value Chips Right-Aligned — Preserves scannability."
        ), listOf("Auto", "Force 2-Col", "Single Col"), "Max Column", "dp")
    }

    b.cat("foldable_test", "Foldable Device Testing", DevCategoryGroup.TESTING, "Hinge awareness, cover-to-inner continuity, and posture checks.", "Foldable") {
        stdSuite("ft", "Foldable Test", listOf(
            "check_fold_width_jump" to "Preserve State on Unfold — Keeps search/tab across size change.",
            "check_hinge_note" to "Note WindowLayoutInfo Support — Explains posture detection status.",
            "check_cover_narrow" to "Test Narrow Cover Screen — Checks 320–360dp header fit.",
            "check_inner_square" to "Test Square Inner Display — Checks ~700dp 2-column balance.",
            "check_tabletop_mode" to "Check Half-Folded Posture Note — Notes tabletop readiness.",
            "preserve_console_unfold" to "Keep Console Text on Unfold — Retains command history cleanly.",
            "preserve_dialog_unfold" to "Keep Active Dialog on Unfold — Prevents modal loss on hinge.",
            "avoid_fixed_aspect" to "Avoid Rigid Screen Ratios — Lets Canvas/cards resize fluidly.",
            "check_cutout_shift" to "Refresh Cutout on Fold — Updates safe margins after posture flip.",
            "check_density_change" to "Handle DPI Change Gracefully — Re-reads metrics on display switch.",
            "warn_center_hinge_btn" to "Avoid Centered Critical Controls — Keeps buttons clear of seam.",
            "check_keyboard_split" to "Check Split Keyboard Insets — Keeps search bar visible.",
            "log_fold_resize_event" to "Log Window Size Transitions — Records width dp jumps.",
            "show_posture_hint" to "Show Current Posture Estimate — Estimates Portrait/Square/Wide."
        ), listOf("Cover", "Unfolded", "Auto"), "Seam Clearance", "dp")
    }

    b.cat("orientation_test", "Orientation Testing", DevCategoryGroup.TESTING, "Portrait/landscape transitions, DisplayManager rotation, and short height.", "Orientation") {
        stdSuite("ot", "Orientation", listOf(
            "read_display_manager" to "Use DisplayManager Rotation — Modern API 24–37+ rotation lookup.",
            "show_rotation_angle" to "Show Live Rotation Angle — Displays 0°, 90°, 180°, or 270°.",
            "check_landscape_height" to "Check Short Landscape Height — Ensures search+list stay usable.",
            "keep_search_on_rotate" to "Preserve Search on Rotate — Retains query and results cleanly.",
            "keep_tab_on_rotate" to "Preserve Active Tab on Rotate — Returns to same section.",
            "keep_dialog_on_rotate" to "Keep Open Dialog on Rotate — ViewModel-backed modal safety.",
            "check_side_cutout_rot" to "Check Side Notch Insets — Guards left/right margins in 90°/270°.",
            "check_ime_landscape" to "Check Landscape Keyboard — Keeps input readable above IME.",
            "check_no_locked_orient" to "Confirm Free Orientation — Does not force portrait lock.",
            "compact_hdr_landscape" to "Slim Header in Landscape — Frees vertical reading space.",
            "check_bottom_bar_rot" to "Verify Bar Width in Landscape — Prevents clipped controls.",
            "check_console_scroll_rot" to "Keep Console Position on Rotate — Preserves latest output.",
            "log_rotation_events" to "Log Rotation Changes — Records orientation swaps in Timeline.",
            "show_aspect_live" to "Show Live W:H Aspect Ratio — Updates immediately on turn."
        ), listOf("Follow Sensor", "Portrait Check", "Landscape Check"), "Min Height", "dp")
    }

    b.cat("dark_mode_test", "Dark Mode Testing", DevCategoryGroup.TESTING, "AMOLED pure black verification, OLED contrast, and night mode audit.", "Dark Mode") {
        stdSuite("dm", "Dark Mode", listOf(
            "check_os_night_mode" to "Show System Night Mode — Displays OS dark theme state.",
            "verify_pure_black" to "Verify #000000 Background — Confirms true AMOLED pixel-off canvas.",
            "verify_card_step" to "Verify #121212 Card Lift — Checks clear card-to-bg separation.",
            "verify_muted_text" to "Verify Gray Text Contrast — Audits readability of secondary text.",
            "verify_no_white_flash" to "Check No White Flash on Open — Dark overlay background from frame 0.",
            "verify_dialog_dark" to "Verify Dark Modal Surfaces — Confirms zero bright un-themed dialogs.",
            "verify_dropdown_dark" to "Verify Dark Dropdown Menus — Checks menu backgrounds match theme.",
            "verify_input_cursor" to "Verify Visible Input Cursor — Checks caret & selection highlight.",
            "verify_bar_icons_white" to "Verify Light System Bar Icons — White icons over dark bars.",
            "verify_divider_subtle" to "Verify Subtle Gray Borders — Crisp edges without glare.",
            "verify_status_desat" to "Check Balanced Status Colors — Prevents harsh neon glare on OLED.",
            "verify_ripple_subtle" to "Check Subtle Dark Ripples — Clear feedback without white strobe.",
            "compare_graphite_dark" to "Compare vs Graphite Dark — Evaluates contrast delta.",
            "audit_night_consistency" to "Run Dark Mode Checklist — Logs AMOLED readiness score."
        ), listOf("Pure AMOLED", "Elevated Dark", "Graphite"), "Glare Limit", "%")
    }

    b.cat("light_mode_test", "Light Mode Testing", DevCategoryGroup.TESTING, "Light theme compatibility, shadow clarity, and glare-safe contrast.", "Light Mode") {
        stdSuite("lm", "Light Mode", listOf(
            "check_light_bg_contrast" to "Verify Dark Text on Light — Confirms crisp primary black ink.",
            "check_light_card_border" to "Verify Light Card Borders — Ensures cards stand out on white.",
            "check_light_sys_bars" to "Verify Dark System Bar Icons — Dark clock/nav icons on white.",
            "check_light_accent" to "Verify Accent Readability — Checks button/link contrast on white.",
            "check_light_chip_sel" to "Verify Selected Chip Clarity — Clear active state on light bg.",
            "check_light_disabled" to "Verify Disabled Row Legibility — Ensures muted items stay readable.",
            "check_light_error_red" to "Verify Error Red Contrast — Audits warning badges on white.",
            "check_light_success_grn" to "Verify Success Green Contrast — Audits pass badges on white.",
            "check_light_console" to "Verify Console Readability — Audits dark monospace on light or dark.",
            "check_light_dividers" to "Verify Hairline Visibility — Checks light gray divider alpha.",
            "check_light_dialogs" to "Verify Dialog Backdrop Scrim — Ensures clear modal separation.",
            "check_light_inputs" to "Verify Outlined Input Contrast — Checks border focus on light.",
            "check_light_icons" to "Verify Icon Tint Contrast — Ensures gray icons remain visible.",
            "audit_light_consistency" to "Run Light Mode Checklist — Logs light theme readiness score."
        ), listOf("Standard Light", "Soft Paper", "High Contrast"), "Min Contrast", "x")
    }

    b.cat("dynamic_color_test", "Dynamic Color Testing", DevCategoryGroup.TESTING, "Android 12+ Material You wallpaper palette inspection and fallback checks.", "Dynamic Color") {
        stdSuite("dc", "Dynamic Color", listOf(
            "check_api31_support" to "Detect API 31+ Support — Reports Material You availability.",
            "show_fallback_palette" to "Verify Pre-12 Fallback Theme — Ensures API 24–30 uses clean defaults.",
            "check_accent_harmony" to "Audit Accent Contrast — Checks dynamic accent against AMOLED black.",
            "check_container_pair" to "Audit Primary/Container Pair — Checks chip & pill legibility.",
            "check_semantic_preserve" to "Preserve Error/Success Hues — Keeps red/green meaning unambiguous.",
            "check_theme_override" to "Check Manual Theme Priority — Confirms user theme beats wallpaper.",
            "check_amoled_preserve" to "Preserve Pure Black Option — Keeps OLED black even with dynamic tint.",
            "preview_harmonic_tint" to "Preview Neutral Tint Step — Evaluates subtle surface tinting.",
            "check_bar_icon_flip" to "Check Dynamic Bar Contrast — Keeps system icons readable.",
            "check_wallpaper_change" to "Log Theme Refresh Events — Notes palette change on resume.",
            "check_color_blind_safe" to "Check Hue Independence — Pairs text labels with status tints.",
            "check_contrast_guard" to "Auto-Warn Low Dynamic Ratio — Flags pastel accent on white.",
            "show_pal_token_count" to "Count Active ColorScheme Slots — Inspects Material 3 color slots.",
            "audit_dynamic_ready" to "Run Dynamic Color Audit — Summarizes compatibility status."
        ), listOf("System Dynamic", "Fallback B&W", "Preview"), "Tint Alpha", "%")
    }
}
