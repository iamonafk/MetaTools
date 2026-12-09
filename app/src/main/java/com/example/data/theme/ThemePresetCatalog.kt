package com.example.data.theme

import com.example.model.AccessibilityConfig
import com.example.model.BackgroundConfig
import com.example.model.GradientDirection
import com.example.model.GradientType
import com.example.model.MetaThemeConfig
import com.example.model.ThemeColorConfig
import com.example.model.ThemePresetId

data class GradientPresetOption(
    val id: String,
    val name: String,
    val type: GradientType,
    val direction: GradientDirection,
    val color1: Long,
    val color2: Long,
    val color3: Long,
    val intensity: Float
)

/**
 * Provides all 25 Built-In Theme Presets + background gradients + quick component presets.
 */
object ThemePresetCatalog {

    val allPresets: List<ThemePresetId> = ThemePresetId.entries

    val gradientPresets: List<GradientPresetOption> = listOf(
        GradientPresetOption("solid", "Pure Solid", GradientType.NONE, GradientDirection.VERTICAL, 0xFF000000L, 0xFF000000L, 0xFF000000L, 0f),
        GradientPresetOption("obsidian_mist", "Obsidian Mist", GradientType.TWO_COLOR, GradientDirection.VERTICAL, 0xFF000000L, 0xFF141820L, 0xFF000000L, 0.85f),
        GradientPresetOption("emerald_abyss", "Emerald Abyss", GradientType.THREE_COLOR, GradientDirection.DIAGONAL_TL_BR, 0xFF000000L, 0xFF062614L, 0xFF00140AL, 0.75f),
        GradientPresetOption("midnight_cobalt", "Midnight Cobalt", GradientType.THREE_COLOR, GradientDirection.VERTICAL, 0xFF030816L, 0xFF0A1B3DL, 0xFF040914L, 0.80f),
        GradientPresetOption("amethyst_dusk", "Amethyst Dusk", GradientType.TWO_COLOR, GradientDirection.DIAGONAL_BL_TR, 0xFF0B0514L, 0xFF28124AL, 0xFF0B0514L, 0.75f),
        GradientPresetOption("crimson_ember", "Crimson Ember", GradientType.THREE_COLOR, GradientDirection.RADIAL, 0xFF24080CL, 0xFF0D0305L, 0xFF000000L, 0.75f),
        GradientPresetOption("titanium_sheen", "Titanium Sheen", GradientType.TWO_COLOR, GradientDirection.VERTICAL, 0xFF0A0A0CL, 0xFF1E2024L, 0xFF0A0A0CL, 0.8f),
        GradientPresetOption("aurora_cyan", "Aurora Cyan", GradientType.THREE_COLOR, GradientDirection.DIAGONAL_TL_BR, 0xFF021118L, 0xFF062B38L, 0xFF071B14L, 0.75f)
    )

    fun defaultBlackAndWhiteTheme(): MetaThemeConfig = buildPresetConfig(ThemePresetId.DEFAULT_BLACK_WHITE)

    fun buildPresetConfig(
        preset: ThemePresetId,
        preservePhotoAndFonts: Boolean = false,
        current: MetaThemeConfig? = null
    ): MetaThemeConfig {
        val colors = paletteFor(preset)
        val isLight = preset.isLight
        val bgConfig = when (preset) {
            ThemePresetId.DEEP_NAVY -> BackgroundConfig(
                gradientType = GradientType.TWO_COLOR,
                gradientColor1 = 0xFF040B1AL,
                gradientColor2 = 0xFF091B36L,
                gradientDirection = GradientDirection.VERTICAL,
                gradientIntensity = 0.65f,
                presetTag = "Deep Navy Vertical"
            )
            ThemePresetId.CYBER_PURPLE -> BackgroundConfig(
                gradientType = GradientType.TWO_COLOR,
                gradientColor1 = 0xFF090414L,
                gradientColor2 = 0xFF1C0A3BL,
                gradientDirection = GradientDirection.DIAGONAL_TL_BR,
                gradientIntensity = 0.65f,
                presetTag = "Cyber Violet Glow"
            )
            else -> BackgroundConfig(
                gradientType = GradientType.NONE,
                gradientColor1 = colors.backgroundColor,
                gradientColor2 = colors.surfaceColor,
                gradientColor3 = colors.cardColor,
                presetTag = if (isLight) "Clean Light Solid" else "Pure AMOLED Solid"
            )
        }

        val accessibility = if (preset == ThemePresetId.HIGH_CONTRAST) {
            AccessibilityConfig(
                highContrastMode = true,
                extraContrastTextBoost = true,
                showButtonOutlines = true,
                minimumTargetContrastRatio = 7.0f,
                presetStyle = "WCAG AAA Strict"
            )
        } else {
            current?.accessibility ?: AccessibilityConfig()
        }

        val base = MetaThemeConfig(
            presetId = preset,
            themeName = preset.displayName,
            isLightTheme = isLight,
            colors = colors,
            background = bgConfig,
            accessibility = accessibility
        )

        return if (preservePhotoAndFonts && current != null) {
            base.copy(
                background = base.background.copy(
                    globalPhoto = current.background.globalPhoto,
                    screenPhotos = current.background.screenPhotos
                ),
                fonts = current.fonts,
                screenOverrides = current.screenOverrides,
                schedule = current.schedule,
                performance = current.performance
            )
        } else {
            base
        }
    }

    fun paletteFor(preset: ThemePresetId): ThemeColorConfig {
        return when (preset) {
            ThemePresetId.DEFAULT_BLACK_WHITE -> ThemeColorConfig(
                primaryColor = 0xFFFFFFFFL,
                secondaryColor = 0xFFB0B0B0L,
                accentColor = 0xFF00E676L,
                backgroundColor = 0xFF000000L,
                surfaceColor = 0xFF0A0A0AL,
                cardColor = 0xFF121212L,
                dialogColor = 0xFF121212L,
                navigationColor = 0xFF000000L,
                toolbarColor = 0xFF000000L,
                selectedItemColor = 0xFFFFFFFFL,
                unselectedItemColor = 0xFF737373L,
                primaryTextColor = 0xFFFFFFFFL,
                secondaryTextColor = 0xFFA8A8A8L,
                disabledTextColor = 0xFF666666L,
                borderColor = 0xFF262626L,
                dividerColor = 0xFF222222L,
                iconColor = 0xFFFFFFFFL,
                buttonColor = 0xFFFFFFFFL,
                switchColor = 0xFF00E676L,
                checkboxColor = 0xFF00E676L,
                sliderColor = 0xFFFFFFFFL,
                progressColor = 0xFF00E676L,
                searchHighlightColor = 0xFF00E676L,
                errorColor = 0xFFEF4444L,
                successColor = 0xFF00E676L
            )

            ThemePresetId.PURE_AMOLED_BLACK -> darkPalette(
                accent = 0xFF00E676L,
                bg = 0xFF000000L,
                card = 0xFF0B0B0BL,
                border = 0xFF1E1E1EL,
                button = 0xFF00E676L
            )

            ThemePresetId.MIDNIGHT_DARK -> darkPalette(
                accent = 0xFF60A5FAL,
                bg = 0xFF070B12L,
                card = 0xFF111824L,
                border = 0xFF1F2A3CL,
                button = 0xFF60A5FAL
            )

            ThemePresetId.GRAPHITE_DARK -> darkPalette(
                accent = 0xFFE5E7EBL,
                bg = 0xFF101114L,
                card = 0xFF1A1C20L,
                border = 0xFF2D3038L,
                button = 0xFFE5E7EBL
            )

            ThemePresetId.CHARCOAL_DARK -> darkPalette(
                accent = 0xFFF3F4F6L,
                bg = 0xFF141414L,
                card = 0xFF1F1F1FL,
                border = 0xFF333333L,
                button = 0xFFFFFFFFL
            )

            ThemePresetId.MINIMAL_WHITE -> lightPalette(
                accent = 0xFF111827L,
                bg = 0xFFFFFFFFL,
                card = 0xFFF3F4F6L,
                border = 0xFFD1D5DBL,
                button = 0xFF111827L
            )

            ThemePresetId.LIGHT_GRAY -> lightPalette(
                accent = 0xFF047857L,
                bg = 0xFFF1F5F9L,
                card = 0xFFFFFFFFL,
                border = 0xFFCBD5E1L,
                button = 0xFF0F172AL
            )

            ThemePresetId.OLED_DARK -> darkPalette(
                accent = 0xFF10B981L,
                bg = 0xFF000000L,
                card = 0xFF0F1311L,
                border = 0xFF1E2A24L,
                button = 0xFF10B981L
            )

            ThemePresetId.DEEP_NAVY -> darkPalette(
                accent = 0xFF38BDF8L,
                bg = 0xFF040B1AL,
                card = 0xFF0C182EL,
                border = 0xFF1B2E4FL,
                button = 0xFF38BDF8L
            )

            ThemePresetId.OCEAN_BLUE -> darkPalette(
                accent = 0xFF0EA5E9L,
                bg = 0xFF05111CL,
                card = 0xFF0D2033L,
                border = 0xFF1A3A59L,
                button = 0xFF0EA5E9L
            )

            ThemePresetId.ROYAL_PURPLE -> darkPalette(
                accent = 0xFFA855F7L,
                bg = 0xFF0C0714L,
                card = 0xFF170F26L,
                border = 0xFF2D1E47L,
                button = 0xFFA855F7L
            )

            ThemePresetId.CYBER_PURPLE -> darkPalette(
                accent = 0xFFC084FCL,
                bg = 0xFF07030EL,
                card = 0xFF130924L,
                border = 0xFF311859L,
                button = 0xFFC084FCL
            )

            ThemePresetId.EMERALD_GREEN -> darkPalette(
                accent = 0xFF00E676L,
                bg = 0xFF000000L,
                card = 0xFF101612L,
                border = 0xFF1D3324L,
                button = 0xFF00E676L
            )

            ThemePresetId.FOREST_GREEN -> darkPalette(
                accent = 0xFF4ADE80L,
                bg = 0xFF07100AL,
                card = 0xFF101F16L,
                border = 0xFF213C2BL,
                button = 0xFF4ADE80L
            )

            ThemePresetId.CRIMSON_RED -> darkPalette(
                accent = 0xFFFB7185L,
                bg = 0xFF0B0406L,
                card = 0xFF1A0B0EL,
                border = 0xFF38161DL,
                button = 0xFFF43F5EL
            )

            ThemePresetId.ROSE_PINK -> darkPalette(
                accent = 0xFFF472B6L,
                bg = 0xFF0E060BL,
                card = 0xFF1C0E17L,
                border = 0xFF3A1D2FL,
                button = 0xFFF472B6L
            )

            ThemePresetId.SUNSET_ORANGE -> darkPalette(
                accent = 0xFFFB923CL,
                bg = 0xFF0E0804L,
                card = 0xFF1D120AL,
                border = 0xFF3C2514L,
                button = 0xFFF97316L
            )

            ThemePresetId.GOLDEN_THEME -> darkPalette(
                accent = 0xFFFACC15L,
                bg = 0xFF050400L,
                card = 0xFF141108L,
                border = 0xFF2E2712L,
                button = 0xFFEAB308L
            )

            ThemePresetId.SILVER_THEME -> darkPalette(
                accent = 0xFFD4D4D8L,
                bg = 0xFF09090BL,
                card = 0xFF18181BL,
                border = 0xFF323238L,
                button = 0xFFE4E4E7L
            )

            ThemePresetId.MONOCHROME_THEME -> darkPalette(
                accent = 0xFFFFFFFFL,
                bg = 0xFF000000L,
                card = 0xFF121212L,
                border = 0xFF2E2E2EL,
                button = 0xFFFFFFFFL
            ).copy(
                switchColor = 0xFFFFFFFFL,
                checkboxColor = 0xFFFFFFFFL,
                progressColor = 0xFFFFFFFFL,
                searchHighlightColor = 0xFFFFFFFFL,
                successColor = 0xFFE5E5E5L
            )

            ThemePresetId.MATERIAL_DARK -> darkPalette(
                accent = 0xFFD0BCFFL,
                bg = 0xFF121216L,
                card = 0xFF1E1E24L,
                border = 0xFF34343EL,
                button = 0xFFD0BCFFL
            )

            ThemePresetId.MATERIAL_LIGHT -> lightPalette(
                accent = 0xFF4F46E5L,
                bg = 0xFFFAF9FDL,
                card = 0xFFFFFFFFL,
                border = 0xFFE2E0ECL,
                button = 0xFF4F46E5L
            )

            ThemePresetId.HIGH_CONTRAST -> ThemeColorConfig(
                primaryColor = 0xFFFFFFFFL,
                secondaryColor = 0xFFE5E5E5L,
                accentColor = 0xFF00FF88L,
                backgroundColor = 0xFF000000L,
                surfaceColor = 0xFF000000L,
                cardColor = 0xFF0A0A0AL,
                dialogColor = 0xFF0A0A0AL,
                navigationColor = 0xFF000000L,
                toolbarColor = 0xFF000000L,
                selectedItemColor = 0xFFFFFFFFL,
                unselectedItemColor = 0xFFBDBDBDL,
                primaryTextColor = 0xFFFFFFFFL,
                secondaryTextColor = 0xFFE0E0E0L,
                disabledTextColor = 0xFF8C8C8CL,
                borderColor = 0xFFFFFFFFL,
                dividerColor = 0xFFA3A3A3L,
                iconColor = 0xFFFFFFFFL,
                buttonColor = 0xFFFFFFFFL,
                switchColor = 0xFF00FF88L,
                checkboxColor = 0xFF00FF88L,
                sliderColor = 0xFFFFFFFFL,
                progressColor = 0xFF00FF88L,
                searchHighlightColor = 0xFF00FF88L,
                errorColor = 0xFFFF5252L,
                successColor = 0xFF00FF88L
            )

            ThemePresetId.MINIMAL_PROFESSIONAL -> darkPalette(
                accent = 0xFFE2E8F0L,
                bg = 0xFF08090AL,
                card = 0xFF131517L,
                border = 0xFF262A2FL,
                button = 0xFFF8FAACL.let { 0xFFE2E8F0L }
            )

            ThemePresetId.CUSTOM_PRESET -> ThemeColorConfig()
        }
    }

    private fun darkPalette(
        accent: Long,
        bg: Long,
        card: Long,
        border: Long,
        button: Long
    ) = ThemeColorConfig(
        primaryColor = 0xFFFFFFFFL,
        secondaryColor = 0xFFB5B5B5L,
        accentColor = accent,
        backgroundColor = bg,
        surfaceColor = bg,
        cardColor = card,
        dialogColor = card,
        navigationColor = bg,
        toolbarColor = bg,
        selectedItemColor = accent,
        unselectedItemColor = 0xFF7A7A7AL,
        primaryTextColor = 0xFFFFFFFFL,
        secondaryTextColor = 0xFFAAB0B8L,
        disabledTextColor = 0xFF666B73L,
        borderColor = border,
        dividerColor = border,
        iconColor = 0xFFFFFFFFL,
        buttonColor = button,
        switchColor = accent,
        checkboxColor = accent,
        sliderColor = accent,
        progressColor = accent,
        searchHighlightColor = accent,
        errorColor = 0xFFEF4444L,
        successColor = 0xFF22C55EL
    )

    private fun lightPalette(
        accent: Long,
        bg: Long,
        card: Long,
        border: Long,
        button: Long
    ) = ThemeColorConfig(
        primaryColor = 0xFF111827L,
        secondaryColor = 0xFF475569L,
        accentColor = accent,
        backgroundColor = bg,
        surfaceColor = if (bg == 0xFFFFFFFFL) 0xFFF9FAFB else bg,
        cardColor = card,
        dialogColor = 0xFFFFFFFFL,
        navigationColor = 0xFFFFFFFFL,
        toolbarColor = 0xFFFFFFFFL,
        selectedItemColor = accent,
        unselectedItemColor = 0xFF64748BL,
        primaryTextColor = 0xFF111827L,
        secondaryTextColor = 0xFF475569L,
        disabledTextColor = 0xFF6B7280L,
        borderColor = border,
        dividerColor = border,
        iconColor = 0xFF111827L,
        buttonColor = button,
        switchColor = accent,
        checkboxColor = accent,
        sliderColor = accent,
        progressColor = accent,
        searchHighlightColor = accent,
        errorColor = 0xFFDC2626L,
        successColor = 0xFF059669L
    )
}
