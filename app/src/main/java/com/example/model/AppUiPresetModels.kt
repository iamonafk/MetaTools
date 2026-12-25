package com.example.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Independently selectable MetaTools application UI presets.
 * - [DEFAULT]: Existing inbuilt MetaTools interface (Preset 1).
 * - [FLOATING]: Complete Material 3 Floating UI redesign with Purple + Indigo accents (Preset 2).
 * - [NON_FLOATING]: Complete Material 3 Non-Floating UI redesign with zero floating components (Preset 3).
 */
enum class AppUiPreset(
    val id: String,
    val number: Int,
    val displayName: String,
    val shortName: String,
    val tagline: String,
    val description: String,
    val highlights: List<String>
) {
    DEFAULT(
        id = "preset_1_default",
        number = 1,
        displayName = "Preset 1 – Default UI",
        shortName = "Default",
        tagline = "Classic Inbuilt MetaTools Interface",
        description = "Preserves the original MetaTools visual design, layout spacing, theme customization, and anchored navigation exactly as built.",
        highlights = listOf(
            "Original inbuilt MetaTools design",
            "Full custom theme engine support",
            "Classic sticky header & bottom bar"
        )
    ),
    FLOATING(
        id = "preset_2_floating",
        number = 2,
        displayName = "Preset 2 – Floating UI",
        shortName = "Floating",
        tagline = "Modern Material 3 Floating Surfaces",
        description = "Elevated Purple + Indigo floating navigation capsule, floating header pill, floating search bars, floating quick-action panels, and smooth Material 3 depth.",
        highlights = listOf(
            "Floating capsule nav & pill header",
            "Floating search, toolbars & quick-action FAB menu",
            "Purple + Indigo Light & AMOLED Dark palettes"
        )
    ),
    NON_FLOATING(
        id = "preset_3_non_floating",
        number = 3,
        displayName = "Preset 3 – Non-Floating UI",
        shortName = "Non-Floating",
        tagline = "Clean In-Layout Material 3 Precision",
        description = "Minimalist, structured layout with zero floating elements, zero FABs, and zero drop shadows — every control stays anchored neatly inside the page grid.",
        highlights = listOf(
            "Strictly zero floating UI elements or FABs",
            "Flat bordered cards & anchored navigation",
            "Purple + Indigo Light & AMOLED Dark palettes"
        )
    );

    companion object {
        fun fromId(id: String?): AppUiPreset =
            entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

/**
 * Design-system behavioral and dimensional specification derived from [AppUiPreset].
 * Keeps Preset 1 untouched, Preset 2 genuinely floating, and Preset 3 strictly non-floating.
 */
@Immutable
data class AppUiPresetSpec(
    val preset: AppUiPreset,
    val isFloating: Boolean,
    val usesPurpleIndigoBrand: Boolean,
    val floatingBottomNav: Boolean,
    val floatingTopHeader: Boolean,
    val floatingSearchBar: Boolean,
    val floatingToolbars: Boolean,
    val showFabMenus: Boolean,
    val cardElevationDp: Float,
    val barElevationDp: Float,
    val fabElevationDp: Float,
    val cardCornerRadiusDp: Float,
    val searchCornerRadiusDp: Float,
    val buttonCornerRadiusDp: Float,
    val navCornerRadiusDp: Float,
    val dialogCornerRadiusDp: Float,
    val bottomContentExtraPaddingDp: Float,
    val borderWidthDp: Float,
    val usesSpringMotion: Boolean
) {
    val cardElevation: Dp get() = cardElevationDp.dp
    val barElevation: Dp get() = barElevationDp.dp
    val fabElevation: Dp get() = fabElevationDp.dp
    val cardCornerRadius: Dp get() = cardCornerRadiusDp.dp
    val searchCornerRadius: Dp get() = searchCornerRadiusDp.dp
    val buttonCornerRadius: Dp get() = buttonCornerRadiusDp.dp
    val navCornerRadius: Dp get() = navCornerRadiusDp.dp
    val dialogCornerRadius: Dp get() = dialogCornerRadiusDp.dp
    val bottomContentExtraPadding: Dp get() = bottomContentExtraPaddingDp.dp
    val borderWidth: Dp get() = borderWidthDp.dp

    companion object {
        val DEFAULT_SPEC = AppUiPresetSpec(
            preset = AppUiPreset.DEFAULT,
            isFloating = false,
            usesPurpleIndigoBrand = false,
            floatingBottomNav = false,
            floatingTopHeader = false,
            floatingSearchBar = false,
            floatingToolbars = false,
            showFabMenus = false,
            cardElevationDp = 0f,
            barElevationDp = 0f,
            fabElevationDp = 0f,
            cardCornerRadiusDp = 12f,
            searchCornerRadiusDp = 12f,
            buttonCornerRadiusDp = 10f,
            navCornerRadiusDp = 0f,
            dialogCornerRadiusDp = 16f,
            bottomContentExtraPaddingDp = 0f,
            borderWidthDp = 1f,
            usesSpringMotion = false
        )

        val FLOATING_SPEC = AppUiPresetSpec(
            preset = AppUiPreset.FLOATING,
            isFloating = true,
            usesPurpleIndigoBrand = true,
            floatingBottomNav = true,
            floatingTopHeader = true,
            floatingSearchBar = true,
            floatingToolbars = true,
            showFabMenus = true,
            cardElevationDp = 5f,
            barElevationDp = 10f,
            fabElevationDp = 8f,
            cardCornerRadiusDp = 20f,
            searchCornerRadiusDp = 28f,
            buttonCornerRadiusDp = 16f,
            navCornerRadiusDp = 30f,
            dialogCornerRadiusDp = 26f,
            bottomContentExtraPaddingDp = 18f,
            borderWidthDp = 1f,
            usesSpringMotion = true
        )

        val NON_FLOATING_SPEC = AppUiPresetSpec(
            preset = AppUiPreset.NON_FLOATING,
            isFloating = false,
            usesPurpleIndigoBrand = true,
            floatingBottomNav = false,
            floatingTopHeader = false,
            floatingSearchBar = false,
            floatingToolbars = false,
            showFabMenus = false,
            cardElevationDp = 0f,
            barElevationDp = 0f,
            fabElevationDp = 0f,
            cardCornerRadiusDp = 10f,
            searchCornerRadiusDp = 10f,
            buttonCornerRadiusDp = 8f,
            navCornerRadiusDp = 0f,
            dialogCornerRadiusDp = 14f,
            bottomContentExtraPaddingDp = 0f,
            borderWidthDp = 1f,
            usesSpringMotion = false
        )

        fun forPreset(preset: AppUiPreset): AppUiPresetSpec = when (preset) {
            AppUiPreset.DEFAULT -> DEFAULT_SPEC
            AppUiPreset.FLOATING -> FLOATING_SPEC
            AppUiPreset.NON_FLOATING -> NON_FLOATING_SPEC
        }
    }
}

/**
 * Purple + Indigo Material 3 palette tokens shared by Preset 2 (Floating) and Preset 3 (Non-Floating)
 * across both Material Light and AMOLED Dark surfaces.
 */
object MetaBrandPalettes {
    // AMOLED Dark — True black background with deep slate/violet elevated surfaces
    const val DARK_BG = 0xFF000000L
    const val DARK_SURFACE = 0xFF0B0A14L
    const val DARK_CARD_FLOATING = 0xFF141122L
    const val DARK_CARD_FLAT = 0xFF0E0C18L
    const val DARK_CARD_HOVER = 0xFF1E1A33L
    const val DARK_DIALOG = 0xFF161326L
    const val DARK_NAV_FLOATING = 0xFF171329L
    const val DARK_NAV_FLAT = 0xFF0A0812L
    const val DARK_PURPLE_PRIMARY = 0xFFA78BFAL
    const val DARK_INDIGO_SECONDARY = 0xFF818CF8L
    const val DARK_PURPLE_ACCENT = 0xFF9F7AF9L
    const val DARK_TEXT_PRIMARY = 0xFFF5F3FFL
    const val DARK_TEXT_SECONDARY = 0xFFC4BFE0L
    const val DARK_TEXT_TERTIARY = 0xFF8E88AEL
    const val DARK_BORDER = 0xFF2B2547L
    const val DARK_DIVIDER = 0xFF1F1B36L

    // Material Light — Crisp soft lavender-white surfaces with rich Purple + Indigo accents
    const val LIGHT_BG = 0xFFF6F4FCL
    const val LIGHT_SURFACE = 0xFFFFFFFFL
    const val LIGHT_CARD_FLOATING = 0xFFFFFFFFL
    const val LIGHT_CARD_FLAT = 0xFFFFFFFFL
    const val LIGHT_CARD_HOVER = 0xFFECE7FAL
    const val LIGHT_DIALOG = 0xFFFFFFFFL
    const val LIGHT_NAV_FLOATING = 0xFFFFFFFFL
    const val LIGHT_NAV_FLAT = 0xFFFFFFFFL
    const val LIGHT_PURPLE_PRIMARY = 0xFF6D28D9L
    const val LIGHT_INDIGO_SECONDARY = 0xFF4338CAL
    const val LIGHT_PURPLE_ACCENT = 0xFF7C3AEDL
    const val LIGHT_TEXT_PRIMARY = 0xFF18122BL
    const val LIGHT_TEXT_SECONDARY = 0xFF4C436BL
    const val LIGHT_TEXT_TERTIARY = 0xFF756C94L
    const val LIGHT_BORDER = 0xFFD9D1F2L
    const val LIGHT_DIVIDER = 0xFFE5DFF6L

    const val SUCCESS_DARK = 0xFF34D399L
    const val SUCCESS_LIGHT = 0xFF059669L
    const val ERROR_DARK = 0xFFFB7185L
    const val ERROR_LIGHT = 0xFFE11D48L
}
