package com.example.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Independent appearance mode selector persisted alongside [AppUiPreset].
 * Users can override System Default with Light or Dark without restarting the app.
 */
enum class ThemeAppearanceMode(val id: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromId(id: String?): ThemeAppearanceMode =
            entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

/**
 * Independently selectable MetaTools application UI presets.
 * - [DEFAULT]: Existing inbuilt MetaTools interface (Preset 1).
 * - [FLOATING]: Complete Material 3 Floating UI redesign with Purple + Indigo accents (Preset 2).
 * - [NON_FLOATING]: Complete Material 3 Non-Floating UI redesign with zero floating components (Preset 3).
 * - [INSTAGRAM]: Instagram-inspired Floating UI with signature gradient accents & capsule navigation (Preset 4).
 * - [NOTHING_UI]: Monochromatic Nothing-inspired dot-matrix minimalist UI (Preset 5).
 * - [TWITTER_FLOATING]: Twitter-inspired Floating UI with signature blue accent & capsule surfaces (Preset 6).
 * - [TWITTER_NON_FLOATING]: Twitter-inspired Non-Floating flat UI with crisp hairline dividers (Preset 7).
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
        description = "Elevated Purple + Indigo floating navigation capsule, floating header pill, floating search bars, and smooth Material 3 depth with Light/Dark/System modes.",
        highlights = listOf(
            "Floating capsule nav & pill header",
            "Supports Light, Dark & System Default",
            "Purple + Indigo Light & AMOLED Dark palettes"
        )
    ),
    NON_FLOATING(
        id = "preset_3_non_floating",
        number = 3,
        displayName = "Preset 3 – Non-Floating UI",
        shortName = "Non-Floating",
        tagline = "Clean In-Layout Material 3 Precision",
        description = "Minimalist, structured layout with zero floating elements, zero FABs, and zero drop shadows — supports Light, Dark & System modes.",
        highlights = listOf(
            "Strictly zero floating UI elements or FABs",
            "Supports Light, Dark & System Default",
            "Purple + Indigo Light & AMOLED Dark palettes"
        )
    ),
    INSTAGRAM(
        id = "preset_4_instagram",
        number = 4,
        displayName = "Instagram Theme",
        shortName = "Instagram",
        tagline = "Floating Gradient Capsule & Clean Surfaces",
        description = "Vibrant purple, violet, magenta, pink, orange, and yellow gradient accents paired with floating capsule navigation, elevated rounded cards, and Light/Dark/System modes.",
        highlights = listOf(
            "Floating capsule nav & gradient pill header",
            "Signature purple-pink-orange gradient accents",
            "Supports Light, Dark & System Default"
        )
    ),
    NOTHING_UI(
        id = "preset_5_nothing",
        number = 5,
        displayName = "Nothing UI",
        shortName = "Nothing",
        tagline = "Monochrome Dot-Matrix Technical Design",
        description = "Crisp black, white, and grey monochrome surfaces with subtle dot-matrix patterns, dotted separators, and technical typography.",
        highlights = listOf(
            "Pure monochrome black/white/grey palette",
            "Subtle dot-matrix patterns & dotted dividers",
            "Supports Light, Dark & System Default"
        )
    ),
    TWITTER_FLOATING(
        id = "preset_6_twitter_floating",
        number = 6,
        displayName = "Twitter Floating",
        shortName = "Twitter Float",
        tagline = "Sky Blue Floating Capsules & Crisp Cards",
        description = "Clean, high-contrast social feed aesthetic with signature blue accents, floating pill header, floating navigation capsule, and soft card depth.",
        highlights = listOf(
            "Floating blue-accent pill header & nav bar",
            "Clean high-contrast feed cards & spacing",
            "Supports Light, Dark & System Default"
        )
    ),
    TWITTER_NON_FLOATING(
        id = "preset_7_twitter_non_floating",
        number = 7,
        displayName = "Twitter Non-Floating",
        shortName = "Twitter Flat",
        tagline = "Edge-to-Edge Flat Blue Minimalism",
        description = "Same crisp blue identity with strictly flat, anchored bars, hairline dividers, zero shadows, and zero floating elements.",
        highlights = listOf(
            "Flat anchored header & bottom bar",
            "Hairline dividers with zero drop shadows",
            "Supports Light, Dark & System Default"
        )
    );

    companion object {
        fun fromId(id: String?): AppUiPreset =
            entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

/**
 * Design-system behavioral and dimensional specification derived from [AppUiPreset].
 */
@Immutable
data class AppUiPresetSpec(
    val preset: AppUiPreset,
    val isFloating: Boolean,
    val usesPurpleIndigoBrand: Boolean,
    val usesInstagramGradient: Boolean = false,
    val usesNothingDotMatrix: Boolean = false,
    val usesTwitterBrand: Boolean = false,
    val followsSystemTheme: Boolean = false,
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
            followsSystemTheme = false,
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
            followsSystemTheme = true,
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
            followsSystemTheme = true,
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

        val INSTAGRAM_SPEC = AppUiPresetSpec(
            preset = AppUiPreset.INSTAGRAM,
            isFloating = true,
            usesPurpleIndigoBrand = false,
            usesInstagramGradient = true,
            followsSystemTheme = true,
            floatingBottomNav = true,
            floatingTopHeader = true,
            floatingSearchBar = true,
            floatingToolbars = true,
            showFabMenus = false,
            cardElevationDp = 4f,
            barElevationDp = 8f,
            fabElevationDp = 4f,
            cardCornerRadiusDp = 20f,
            searchCornerRadiusDp = 24f,
            buttonCornerRadiusDp = 16f,
            navCornerRadiusDp = 28f,
            dialogCornerRadiusDp = 24f,
            bottomContentExtraPaddingDp = 16f,
            borderWidthDp = 1f,
            usesSpringMotion = true
        )

        val NOTHING_SPEC = AppUiPresetSpec(
            preset = AppUiPreset.NOTHING_UI,
            isFloating = false,
            usesPurpleIndigoBrand = false,
            usesNothingDotMatrix = true,
            followsSystemTheme = true,
            floatingBottomNav = false,
            floatingTopHeader = false,
            floatingSearchBar = false,
            floatingToolbars = false,
            showFabMenus = false,
            cardElevationDp = 0f,
            barElevationDp = 0f,
            fabElevationDp = 0f,
            cardCornerRadiusDp = 14f,
            searchCornerRadiusDp = 24f,
            buttonCornerRadiusDp = 24f,
            navCornerRadiusDp = 0f,
            dialogCornerRadiusDp = 20f,
            bottomContentExtraPaddingDp = 0f,
            borderWidthDp = 1f,
            usesSpringMotion = false
        )

        val TWITTER_FLOATING_SPEC = AppUiPresetSpec(
            preset = AppUiPreset.TWITTER_FLOATING,
            isFloating = true,
            usesPurpleIndigoBrand = false,
            usesTwitterBrand = true,
            followsSystemTheme = true,
            floatingBottomNav = true,
            floatingTopHeader = true,
            floatingSearchBar = true,
            floatingToolbars = true,
            showFabMenus = false,
            cardElevationDp = 4f,
            barElevationDp = 8f,
            fabElevationDp = 6f,
            cardCornerRadiusDp = 18f,
            searchCornerRadiusDp = 28f,
            buttonCornerRadiusDp = 24f,
            navCornerRadiusDp = 28f,
            dialogCornerRadiusDp = 22f,
            bottomContentExtraPaddingDp = 16f,
            borderWidthDp = 1f,
            usesSpringMotion = true
        )

        val TWITTER_NON_FLOATING_SPEC = AppUiPresetSpec(
            preset = AppUiPreset.TWITTER_NON_FLOATING,
            isFloating = false,
            usesPurpleIndigoBrand = false,
            usesTwitterBrand = true,
            followsSystemTheme = true,
            floatingBottomNav = false,
            floatingTopHeader = false,
            floatingSearchBar = false,
            floatingToolbars = false,
            showFabMenus = false,
            cardElevationDp = 0f,
            barElevationDp = 0f,
            fabElevationDp = 0f,
            cardCornerRadiusDp = 12f,
            searchCornerRadiusDp = 24f,
            buttonCornerRadiusDp = 24f,
            navCornerRadiusDp = 0f,
            dialogCornerRadiusDp = 16f,
            bottomContentExtraPaddingDp = 0f,
            borderWidthDp = 1f,
            usesSpringMotion = false
        )

        fun forPreset(preset: AppUiPreset): AppUiPresetSpec = when (preset) {
            AppUiPreset.DEFAULT -> DEFAULT_SPEC
            AppUiPreset.FLOATING -> FLOATING_SPEC
            AppUiPreset.NON_FLOATING -> NON_FLOATING_SPEC
            AppUiPreset.INSTAGRAM -> INSTAGRAM_SPEC
            AppUiPreset.NOTHING_UI -> NOTHING_SPEC
            AppUiPreset.TWITTER_FLOATING -> TWITTER_FLOATING_SPEC
            AppUiPreset.TWITTER_NON_FLOATING -> TWITTER_NON_FLOATING_SPEC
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

/**
 * Instagram-inspired gradient accent & clean rounded surface palette tokens (Preset 4).
 */
object InstagramPalettes {
    // Signature gradient stops (Purple -> Violet -> Magenta -> Pink -> Orange -> Amber)
    const val GRAD_PURPLE = 0xFF515BD4L
    const val GRAD_VIOLET = 0xFF8134AFL
    const val GRAD_MAGENTA = 0xFFC13584L
    const val GRAD_PINK = 0xFFE1306CL
    const val GRAD_ORANGE = 0xFFF56040L
    const val GRAD_AMBER = 0xFFFCAF45L

    // Light Mode — crisp white & soft neutral surfaces with high-contrast dark text
    const val LIGHT_BG = 0xFFFAFAFAL
    const val LIGHT_SURFACE = 0xFFFFFFFFL
    const val LIGHT_CARD = 0xFFFFFFFFL
    const val LIGHT_DIALOG = 0xFFFFFFFFL
    const val LIGHT_NAV = 0xFFFFFFFFL
    const val LIGHT_PRIMARY = 0xFFE1306CL
    const val LIGHT_SECONDARY = 0xFFF56040L
    const val LIGHT_ACCENT = 0xFFC13584L
    const val LIGHT_TEXT_PRIMARY = 0xFF111111L
    const val LIGHT_TEXT_SECONDARY = 0xFF5C5C66L
    const val LIGHT_TEXT_TERTIARY = 0xFF8E8E98L
    const val LIGHT_BORDER = 0xFFE6E6EBL
    const val LIGHT_DIVIDER = 0xFFEFEFF4L
    const val LIGHT_SUCCESS = 0xFF16A34AL
    const val LIGHT_ERROR = 0xFFDC2626L

    // Dark Mode — true black & rich charcoal surfaces with luminous gradient accents
    const val DARK_BG = 0xFF000000L
    const val DARK_SURFACE = 0xFF0F0F12L
    const val DARK_CARD = 0xFF16161AL
    const val DARK_DIALOG = 0xFF1D1D22L
    const val DARK_NAV = 0xFF0B0B0EL
    const val DARK_PRIMARY = 0xFFFD4F86L
    const val DARK_SECONDARY = 0xFFFC9E4FL
    const val DARK_ACCENT = 0xFFD9469AL
    const val DARK_TEXT_PRIMARY = 0xFFFAFAFAL
    const val DARK_TEXT_SECONDARY = 0xFFB8B8C2L
    const val DARK_TEXT_TERTIARY = 0xFF7D7D88L
    const val DARK_BORDER = 0xFF28282FL
    const val DARK_DIVIDER = 0xFF1F1F26L
    const val DARK_SUCCESS = 0xFF4ADE80L
    const val DARK_ERROR = 0xFFFB7185L
}

/**
 * Nothing UI monochromatic dot-matrix palette tokens (Preset 5).
 */
object NothingPalettes {
    // Light Mode — crisp stark white/off-white with deep black & neutral greys
    const val LIGHT_BG = 0xFFF2F2F2L
    const val LIGHT_SURFACE = 0xFFFFFFFFL
    const val LIGHT_CARD = 0xFFFFFFFFL
    const val LIGHT_DIALOG = 0xFFF9F9F9L
    const val LIGHT_NAV = 0xFFF7F7F7L
    const val LIGHT_PRIMARY = 0xFF111111L
    const val LIGHT_SECONDARY = 0xFF5A5A5AL
    const val LIGHT_ACCENT = 0xFF111111L
    const val LIGHT_TEXT_PRIMARY = 0xFF0D0D0DL
    const val LIGHT_TEXT_SECONDARY = 0xFF4F4F4FL
    const val LIGHT_TEXT_TERTIARY = 0xFF808080L
    const val LIGHT_BORDER = 0xFFD1D1D1L
    const val LIGHT_DIVIDER = 0xFFBEBEBEL
    const val LIGHT_SUCCESS = 0xFF2B2B2BL
    const val LIGHT_ERROR = 0xFFD71921L

    // Dark Mode — true AMOLED black with clean charcoal/matte surfaces & crisp white ink
    const val DARK_BG = 0xFF000000L
    const val DARK_SURFACE = 0xFF0D0D0DL
    const val DARK_CARD = 0xFF141414L
    const val DARK_DIALOG = 0xFF1B1B1BL
    const val DARK_NAV = 0xFF0A0A0AL
    const val DARK_PRIMARY = 0xFFF2F2F2L
    const val DARK_SECONDARY = 0xFFA3A3A3L
    const val DARK_ACCENT = 0xFFFFFFFFL
    const val DARK_TEXT_PRIMARY = 0xFFFFFFFFL
    const val DARK_TEXT_SECONDARY = 0xFFB5B5B5L
    const val DARK_TEXT_TERTIARY = 0xFF7A7A7AL
    const val DARK_BORDER = 0xFF2E2E2EL
    const val DARK_DIVIDER = 0xFF3A3A3AL
    const val DARK_SUCCESS = 0xFFD4D4D4L
    const val DARK_ERROR = 0xFFFF3B30L
}

/**
 * Twitter/X-inspired crisp blue accent palette tokens (Presets 6 & 7).
 */
object TwitterPalettes {
    // Light Mode — crisp pure white background with subtle slate surfaces & classic blue accent
    const val LIGHT_BG = 0xFFF7F9F9L
    const val LIGHT_SURFACE = 0xFFFFFFFFL
    const val LIGHT_CARD = 0xFFFFFFFFL
    const val LIGHT_DIALOG = 0xFFFFFFFFL
    const val LIGHT_NAV = 0xFFFFFFFFL
    const val LIGHT_PRIMARY = 0xFF1D9BF0L
    const val LIGHT_SECONDARY = 0xFF0F1419L
    const val LIGHT_ACCENT = 0xFF1D9BF0L
    const val LIGHT_TEXT_PRIMARY = 0xFF0F1419L
    const val LIGHT_TEXT_SECONDARY = 0xFF536471L
    const val LIGHT_TEXT_TERTIARY = 0xFF71767BL
    const val LIGHT_BORDER = 0xFFEFF3F4L
    const val LIGHT_DIVIDER = 0xFFE1E8EDL
    const val LIGHT_SUCCESS = 0xFF00BA7CL
    const val LIGHT_ERROR = 0xFFF4212EL

    // Dark Mode — true black Lights Out canvas with elevated slate cards & vivid sky blue accent
    const val DARK_BG = 0xFF000000L
    const val DARK_SURFACE = 0xFF0A0E12L
    const val DARK_CARD_FLOATING = 0xFF16181CL
    const val DARK_CARD_FLAT = 0xFF0D0F12L
    const val DARK_DIALOG = 0xFF16181CL
    const val DARK_NAV_FLOATING = 0xFF16181CL
    const val DARK_NAV_FLAT = 0xFF000000L
    const val DARK_PRIMARY = 0xFF1D9BF0L
    const val DARK_SECONDARY = 0xFF8ECDF8L
    const val DARK_ACCENT = 0xFF1D9BF0L
    const val DARK_TEXT_PRIMARY = 0xFFE7E9EAL
    const val DARK_TEXT_SECONDARY = 0xFF8B98A5L
    const val DARK_TEXT_TERTIARY = 0xFF6B7280L
    const val DARK_BORDER = 0xFF2F3336L
    const val DARK_DIVIDER = 0xFF202327L
    const val DARK_SUCCESS = 0xFF00BA7CL
    const val DARK_ERROR = 0xFFF4212EL
}
