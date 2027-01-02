package com.example.data.flagsdesign

import com.example.model.*

/**
 * Curated offline built-in assets for MetaTools Flags Design:
 * - Searchable Background Collection (solids, gradients, procedural patterns)
 * - 18+ Categorized Fonts (safe system typefaces + custom TTF/OTF import support)
 * - Border Style Presets, Text Style Presets, Color Palettes
 * - 14 Ready-Made Editable Instagram Flags & MetaConfig Templates
 */
object FlagsDesignCatalog {

    val colorPalettes: List<FdColorPalette> = listOf(
        FdColorPalette("meta_green", "MetaTools", listOf(0xFF00E676L, 0xFF00A854L, 0xFF161618L, 0xFF000000L, 0xFFFFFFFFL, 0xFF10B981L)),
        FdColorPalette("ig_gradient", "Instagram", listOf(0xFF833AB4L, 0xFFC13584L, 0xFFE1306CL, 0xFFFD1D1DL, 0xFFF77737L, 0xFFFCAF45L)),
        FdColorPalette("telegram", "Telegram Dark", listOf(0xFF0F172AL, 0xFF161618L, 0xFF2481CCL, 0xFF38BDF8L, 0xFFA8A8B2L, 0xFFFFFFFFL)),
        FdColorPalette("neon_cyber", "Neon", listOf(0xFF00F5D4L, 0xFF00BBF9L, 0xFF9B5DE5L, 0xFFF15BB5L, 0xFFFEE440L, 0xFF0D0D0FL)),
        FdColorPalette("editorial", "Editorial", listOf(0xFFF8F9FAL, 0xFFE9ECEFL, 0xFF111827L, 0xFF4B5563L, 0xFFD97706L, 0xFFDC2626L))
    )

    val builtInFonts: List<FdFontDescriptor> = listOf(
        FdFontDescriptor("modern_sans", "Modern Sans", "Sans Serif", systemFamily = "sans-serif"),
        FdFontDescriptor("bold_sans", "Bold Sans", "Bold Sans", systemFamily = "sans-serif", forceBold = true),
        FdFontDescriptor("clean_medium", "Medium UI", "Modern", systemFamily = "sans-serif-medium"),
        FdFontDescriptor("minimal_light", "Minimal Light", "Minimal", systemFamily = "sans-serif-light"),
        FdFontDescriptor("thin_display", "Thin Display", "Display", systemFamily = "sans-serif-thin"),
        FdFontDescriptor("condensed", "Condensed", "Technical", systemFamily = "sans-serif-condensed", forceBold = true),
        FdFontDescriptor("editorial_serif", "Editorial Serif", "Serif", systemFamily = "serif"),
        FdFontDescriptor("classic_serif", "Classic Serif", "Editorial", systemFamily = "serif", forceItalic = true),
        FdFontDescriptor("mono_code", "Code Mono", "Monospace", systemFamily = "monospace"),
        FdFontDescriptor("mono_bold", "Terminal Bold", "Technical", systemFamily = "monospace", forceBold = true),
        FdFontDescriptor("casual_script", "Handwriting", "Handwriting", systemFamily = "cursive"),
        FdFontDescriptor("calligraphy", "Calligraphy", "Calligraphy", systemFamily = "cursive", forceBold = true),
        FdFontDescriptor("vintage_serif", "Vintage Press", "Vintage", systemFamily = "serif", forceBold = true),
        FdFontDescriptor("rounded_ui", "Rounded Sans", "Rounded", systemFamily = "sans-serif-medium"),
        FdFontDescriptor("gothic_display", "Gothic Bold", "Gothic", systemFamily = "sans-serif-condensed", forceBold = true),
        FdFontDescriptor("deco_italic", "Decorative", "Decorative", systemFamily = "serif", forceItalic = true),
        FdFontDescriptor("pro_body", "Professional", "Professional", systemFamily = "sans-serif"),
        FdFontDescriptor("script_flow", "Script Flow", "Script", systemFamily = "cursive", forceItalic = true)
    )

    val builtInBackgrounds: List<FdBuiltInBackground> = listOf(
        // Gradients
        FdBuiltInBackground("grad_emerald", "Emerald Depth", "Gradients", FdBackgroundType.GRADIENT, angleDeg = 135f, stops = listOf(FdGradientStop(0xFF0A0F14L, 0f), FdGradientStop(0xFF102A22L, 0.55f), FdGradientStop(0xFF00A854L, 1f))),
        FdBuiltInBackground("grad_ig", "Sunset Prism", "Gradients", FdBackgroundType.GRADIENT, angleDeg = 45f, stops = listOf(FdGradientStop(0xFF833AB4L, 0f), FdGradientStop(0xFFE1306CL, 0.5f), FdGradientStop(0xFFFCAF45L, 1f))),
        FdBuiltInBackground("grad_midnight", "Midnight Blue", "Gradients", FdBackgroundType.GRADIENT, angleDeg = 160f, stops = listOf(FdGradientStop(0xFF050816L, 0f), FdGradientStop(0xFF0F172AL, 0.5f), FdGradientStop(0xFF1E3A8AL, 1f))),
        FdBuiltInBackground("grad_aurora", "Cyber Aurora", "Gradients", FdBackgroundType.GRADIENT, gradientType = FdGradientType.RADIAL, stops = listOf(FdGradientStop(0xFF00F5D4L, 0f), FdGradientStop(0xFF1E1B4BL, 0.55f), FdGradientStop(0xFF09090BL, 1f))),
        FdBuiltInBackground("grad_crimson", "Crimson Alert", "Gradients", FdBackgroundType.GRADIENT, angleDeg = 120f, stops = listOf(FdGradientStop(0xFF1A060AL, 0f), FdGradientStop(0xFF7F1D1DL, 0.6f), FdGradientStop(0xFFDC2626L, 1f))),
        FdBuiltInBackground("grad_light_mist", "Clean Mist", "Light", FdBackgroundType.GRADIENT, angleDeg = 180f, stops = listOf(FdGradientStop(0xFFFFFFFFL, 0f), FdGradientStop(0xFFF1F5F9L, 0.6f), FdGradientStop(0xFFE2E8F0L, 1f))),
        // Procedural Textures & Patterns
        FdBuiltInBackground("pat_grid_dark", "Tech Blueprint Grid", "Patterns", FdBackgroundType.BUILTIN, solidHex = 0xFF0B0E14L, patternId = "grid_dark"),
        FdBuiltInBackground("pat_dots_amoled", "Dot Matrix AMOLED", "Patterns", FdBackgroundType.BUILTIN, solidHex = 0xFF000000L, patternId = "dots_amoled"),
        FdBuiltInBackground("pat_mesh_emerald", "Emerald Mesh Glow", "Abstract", FdBackgroundType.BUILTIN, solidHex = 0xFF0A0D10L, patternId = "mesh_dark_emerald"),
        FdBuiltInBackground("pat_mesh_violet", "Violet Prism Glow", "Abstract", FdBackgroundType.BUILTIN, solidHex = 0xFF0E0916L, patternId = "mesh_violet"),
        FdBuiltInBackground("pat_stripes", "Diagonal Carbon", "Textures", FdBackgroundType.BUILTIN, solidHex = 0xFF121215L, patternId = "diagonal_carbon"),
        FdBuiltInBackground("pat_grid_light", "Studio Light Grid", "Light", FdBackgroundType.BUILTIN, solidHex = 0xFFF7F8FAL, patternId = "grid_light"),
        // Minimal Solids
        FdBuiltInBackground("sol_amoled", "AMOLED Black", "Minimal", FdBackgroundType.SOLID, solidHex = 0xFF000000L),
        FdBuiltInBackground("sol_telegram", "Telegram Charcoal", "Minimal", FdBackgroundType.SOLID, solidHex = 0xFF161618L),
        FdBuiltInBackground("sol_slate", "Slate Surface", "Minimal", FdBackgroundType.SOLID, solidHex = 0xFF1E293BL),
        FdBuiltInBackground("sol_white", "Pure White", "Light", FdBackgroundType.SOLID, solidHex = 0xFFFFFFFFL)
    )

    val borderPresets: List<FdBorderPreset> = listOf(
        FdBorderPreset("none", "None", FdBorderConfig(enabled = false)),
        FdBorderPreset("emerald_clean", "Emerald", FdBorderConfig(enabled = true, style = FdBorderStyle.SOLID, colorHex = 0xFF00E676L, thicknessDp = 3f)),
        FdBorderPreset("white_crisp", "Crisp White", FdBorderConfig(enabled = true, style = FdBorderStyle.SOLID, colorHex = 0xFFFFFFFFL, thicknessDp = 2.5f)),
        FdBorderPreset("ig_ring", "Prism Gradient", FdBorderConfig(enabled = true, style = FdBorderStyle.GRADIENT, colorHex = 0xFF833AB4L, gradientColor2Hex = 0xFFE1306CL, gradientColor3Hex = 0xFFFCAF45L, thicknessDp = 4f)),
        FdBorderPreset("neon_cyan", "Neon Glow", FdBorderConfig(enabled = true, style = FdBorderStyle.NEON, colorHex = 0xFF00F5D4L, glowColorHex = 0xFF00F5D4L, thicknessDp = 3f, glowIntensity = 0.85f, glowSpreadDp = 14f)),
        FdBorderPreset("dashed_gold", "Dashed Amber", FdBorderConfig(enabled = true, style = FdBorderStyle.DASHED, colorHex = 0xFFF59E0BL, thicknessDp = 3f)),
        FdBorderPreset("dotted_white", "Dotted", FdBorderConfig(enabled = true, style = FdBorderStyle.DOTTED, colorHex = 0xFFE5E7EBL, thicknessDp = 3.5f)),
        FdBorderPreset("double_mint", "Double Frame", FdBorderConfig(enabled = true, style = FdBorderStyle.DOUBLE, colorHex = 0xFF10B981L, thicknessDp = 4f)),
        FdBorderPreset("soft_shadow", "Elevated Drop", FdBorderConfig(enabled = true, style = FdBorderStyle.SHADOW, colorHex = 0x44FFFFFFL, thicknessDp = 1.5f, shadowIntensity = 0.7f, shadowBlurDp = 16f, shadowDistanceDp = 8f)),
        FdBorderPreset("rainbow", "Multi-Color", FdBorderConfig(enabled = true, style = FdBorderStyle.MULTI_COLOR, thicknessDp = 4.5f))
    )

    val textPresets: List<FdTextPreset> = listOf(
        FdTextPreset("headline", "Bold Headline", FdTextStyle(text = "NEW FLAG UPDATE", fontId = "bold_sans", fontSizeSp = 32f, isBold = true, colorHex = 0xFFFFFFFFL)),
        FdTextPreset("pill_green", "Emerald Badge", FdTextStyle(text = "ENABLED", fontId = "condensed", fontSizeSp = 18f, isBold = true, colorHex = 0xFF000000L, bgEnabled = true, bgColorHex = 0xFF00E676L, bgPaddingDp = 10f, bgRadiusDp = 16f)),
        FdTextPreset("code_tag", "Stable ID", FdTextStyle(text = "id: 42910384", fontId = "mono_bold", fontSizeSp = 18f, colorHex = 0xFF00E676L, bgEnabled = true, bgColorHex = 0xCC111827L, bgPaddingDp = 10f, bgRadiusDp = 8f, borderEnabled = true, borderColorHex = 0xFF00E676L)),
        FdTextPreset("neon_glow", "Neon Title", FdTextStyle(text = "META CONFIG", fontId = "bold_sans", fontSizeSp = 30f, isBold = true, colorHex = 0xFF00F5D4L, glowEnabled = true, glowColorHex = 0xFF00F5D4L, glowIntensity = 0.9f)),
        FdTextPreset("ig_grad", "Gradient Pop", FdTextStyle(text = "FEATURE DROP", fontId = "bold_sans", fontSizeSp = 30f, isBold = true, gradientEnabled = true, colorHex = 0xFFE1306CL, gradientColor2Hex = 0xFFFCAF45L)),
        FdTextPreset("outline", "Outlined", FdTextStyle(text = "ANNOUNCEMENT", fontId = "condensed", fontSizeSp = 32f, isBold = true, colorHex = 0xFFFFFFFFL, outlineEnabled = true, outlineColorHex = 0xFF000000L, outlineWidthDp = 3f))
    )

    val builtInTemplates: List<FdProject> by lazy {
        listOf(
            makeTemplate("tpl_new_flag", "New Flag Announcement", "Announcements", 0xFF00E676L, "NEW FLAG", "Feature Name Here", "Universe: ig_android_feature", "Added • Ready to enable", "mesh_dark_emerald"),
            makeTemplate("tpl_updated_flag", "Updated Flag", "Announcements", 0xFF38BDF8L, "UPDATED FLAG", "Behavior Changed", "Check updated SubFlags", "Updated • Verify parameters", "grid_dark"),
            makeTemplate("tpl_removed_flag", "Removed Flag", "Announcements", 0xFFEF4444L, "REMOVED FLAG", "Deprecated Entry", "No longer present in build", "Removed • Cleaned up", "diagonal_carbon"),
            makeTemplate("tpl_stable_id", "Stable ID Card", "MetaConfig", 0xFF10B981L, "STABLE ID", "1048293041", "Copy exact identifier", "Verified MetaConfig Key", "dots_amoled"),
            makeTemplate("tpl_universe", "Universe Information", "MetaConfig", 0xFF8B5CF6L, "UNIVERSE INFO", "ig_android_universe", "Parent container details", "Contains linked SubFlags", "mesh_violet"),
            makeTemplate("tpl_subflag", "SubFlag Details", "MetaConfig", 0xFF06B6D4L, "SUBFLAG DETAIL", "is_enabled = true", "Type: Boolean • Safe", "Override inside MetaConfig", "grid_dark"),
            makeTemplate("tpl_ig_feature", "Instagram Feature Announcement", "Instagram", 0xFFE1306CL, "NEW ON INSTAGRAM", "Feature Spotlight", "Preview upcoming UI tweak", "Swipe or check flags", "mesh_violet"),
            makeTemplate("tpl_backup_release", "Backup Release Announcement", "Backups", 0xFF00E676L, "BACKUP RELEASE", "v4.14.97 Ready", "Tested & Organized Pack", "Edit author & changelog", "mesh_dark_emerald"),
            makeTemplate("tpl_dev_credits", "Developer Credits", "Community", 0xFFF59E0BL, "CREDITS", "Your Name Here", "Designer & Maintainer", "Fully editable card", "diagonal_carbon"),
            makeTemplate("tpl_changelog", "Changelog Graphic", "Backups", 0xFF3B82F6L, "CHANGELOG", "• Added new flags\n• Fixed layout bugs\n• Improved stability", "Release Summary", "Customizable notes", "grid_dark"),
            makeTemplate("tpl_comparison", "Feature Comparison", "MetaConfig", 0xFF14B8A6L, "BEFORE / AFTER", "Compare Visual Changes", "Drag two screenshots here", "Use Overlay + Border", "dots_amoled"),
            makeTemplate("tpl_version_info", "Version Information", "Instagram", 0xFFA855F7L, "BUILD INFO", "IG Alpha Build", "Compatibility & Notes", "Tap text to customize", "mesh_violet"),
            makeTemplate("tpl_ig_update", "Instagram Update Post", "Instagram", 0xFFF77737L, "UPDATE POST", "What's New Today", "Drop photo as background", "1080×1350 IG Post", "grid_light", lightBg = true),
            makeTemplate("tpl_community", "Community Announcement", "Community", 0xFF00A854L, "COMMUNITY", "Share Your Setup", "Editable announcement card", "No forced watermark", "mesh_dark_emerald")
        )
    }

    private fun makeTemplate(
        id: String,
        title: String,
        category: String,
        accentHex: Long,
        badge: String,
        headline: String,
        subtitle: String,
        footer: String,
        patternId: String,
        lightBg: Boolean = false
    ): FdProject {
        val textPri = if (lightBg) 0xFF111827L else 0xFFFFFFFFL
        val textSec = if (lightBg) 0xFF4B5563L else 0xFFB0B3BCL
        val cardBg = if (lightBg) 0xFFFFFFFFL else 0xCC161618L
        return FdProject(
            id = id,
            name = title,
            isTemplate = true,
            templateCategory = category,
            canvas = FdCanvasConfig(widthPx = 1080, heightPx = 1350, presetId = CanvasAspectPreset.PORTRAIT_4_5.id),
            background = FdBackgroundState(
                type = FdBackgroundType.BUILTIN,
                solidColorHex = if (lightBg) 0xFFF2F3F5L else 0xFF0D0E12L,
                builtInPatternId = patternId
            ),
            layers = listOf(
                FdLayer(
                    name = "Backdrop Card",
                    type = FdLayerType.SHAPE_ELEMENT,
                    x = 0.5f, y = 0.52f, widthRatio = 0.86f, heightRatio = 0.62f,
                    shapeKind = FdShapeElementKind.ROUNDED_RECT,
                    shapeColorHex = cardBg,
                    cornerRadius = FdCornerRadiusConfig(uniformDp = 24f),
                    border = FdBorderConfig(enabled = true, style = FdBorderStyle.SOLID, colorHex = accentHex, thicknessDp = 2.5f, opacity = 0.7f)
                ),
                FdLayer(
                    name = "Badge",
                    type = FdLayerType.TEXT,
                    x = 0.5f, y = 0.25f, widthRatio = 0.7f, heightRatio = 0.08f,
                    textStyle = FdTextStyle(
                        text = badge, fontId = "condensed", fontSizeSp = 17f, isBold = true,
                        colorHex = if (lightBg) 0xFFFFFFFFL else 0xFF000000L,
                        bgEnabled = true, bgColorHex = accentHex, bgPaddingDp = 10f, bgRadiusDp = 18f, letterSpacing = 0.08f
                    )
                ),
                FdLayer(
                    name = "Headline",
                    type = FdLayerType.TEXT,
                    x = 0.5f, y = 0.44f, widthRatio = 0.78f, heightRatio = 0.22f,
                    textStyle = FdTextStyle(
                        text = headline, fontId = "bold_sans", fontSizeSp = 36f, isBold = true,
                        colorHex = textPri, lineHeight = 1.15f
                    )
                ),
                FdLayer(
                    name = "Subtitle",
                    type = FdLayerType.TEXT,
                    x = 0.5f, y = 0.64f, widthRatio = 0.74f, heightRatio = 0.10f,
                    textStyle = FdTextStyle(
                        text = subtitle, fontId = "modern_sans", fontSizeSp = 19f, isBold = false,
                        colorHex = textSec
                    )
                ),
                FdLayer(
                    name = "Accent Line",
                    type = FdLayerType.SHAPE_ELEMENT,
                    x = 0.5f, y = 0.72f, widthRatio = 0.46f, heightRatio = 0.015f,
                    shapeKind = FdShapeElementKind.DIVIDER,
                    shapeColorHex = accentHex
                ),
                FdLayer(
                    name = "Footer Note",
                    type = FdLayerType.TEXT,
                    x = 0.5f, y = 0.78f, widthRatio = 0.72f, heightRatio = 0.07f,
                    textStyle = FdTextStyle(
                        text = footer, fontId = "mono_bold", fontSizeSp = 15f, isBold = false,
                        colorHex = accentHex
                    )
                )
            )
        )
    }
}
