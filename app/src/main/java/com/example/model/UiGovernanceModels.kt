package com.example.model

/**
 * The three primary built-in MetaTools theme variants requested by the user.
 * DEFAULT_DARK remains the default selection for new and existing users unless
 * they explicitly pick another variant.
 */
enum class MetaThemeVariant(
    val id: String,
    val displayName: String,
    val shortDescription: String,
    val isLight: Boolean,
    val bgHex: Long,
    val surfaceHex: Long,
    val cardHex: Long,
    val cardHoverHex: Long,
    val dividerHex: Long,
    val borderHex: Long,
    val accentHex: Long,
    val primaryTextHex: Long,
    val secondaryTextHex: Long,
    val tertiaryTextHex: Long
) {
    DEFAULT_DARK(
        id = "default_dark",
        displayName = "Default Dark",
        shortDescription = "Signature MetaTools black background, Telegram-style dark-grey grouped cards, and green accent.",
        isLight = false,
        bgHex = 0xFF000000L,
        surfaceHex = 0xFF0C0C0EL,
        cardHex = 0xFF161618L,
        cardHoverHex = 0xFF202024L,
        dividerHex = 0xFF26262AL,
        borderHex = 0xFF26262AL,
        accentHex = 0xFF00E676L,
        primaryTextHex = 0xFFFFFFFFL,
        secondaryTextHex = 0xFFA8A8B2L,
        tertiaryTextHex = 0xFF6E6E78L
    ),
    LIGHT(
        id = "light",
        displayName = "Light",
        shortDescription = "Clean soft-white canvas with crisp white grouped cards, dark typography, and refined green accent.",
        isLight = true,
        bgHex = 0xFFF2F3F5L,
        surfaceHex = 0xFFFFFFFFL,
        cardHex = 0xFFFFFFFFL,
        cardHoverHex = 0xFFE9ECEFL,
        dividerHex = 0xFFE5E7EBL,
        borderHex = 0xFFE2E5E9L,
        accentHex = 0xFF00A854L,
        primaryTextHex = 0xFF111827L,
        secondaryTextHex = 0xFF4B5563L,
        tertiaryTextHex = 0xFF8A94A6L
    ),
    AMOLED(
        id = "amoled",
        displayName = "AMOLED",
        shortDescription = "True pure-black battery-saving background with subtly lifted near-black cards and crisp white text.",
        isLight = false,
        bgHex = 0xFF000000L,
        surfaceHex = 0xFF000000L,
        cardHex = 0xFF0D0D0FL,
        cardHoverHex = 0xFF18181BL,
        dividerHex = 0xFF1C1C20L,
        borderHex = 0xFF1F1F24L,
        accentHex = 0xFF00E676L,
        primaryTextHex = 0xFFFFFFFFL,
        secondaryTextHex = 0xFFA1A1AAL,
        tertiaryTextHex = 0xFF66666EL
    );

    companion object {
        fun fromId(id: String?): MetaThemeVariant =
            entries.firstOrNull { it.id == id } ?: DEFAULT_DARK
    }
}

enum class UiCardDensity(
    val id: String,
    val label: String,
    val rowHeightDp: Int,
    val verticalPaddingDp: Int,
    val sectionGapDp: Int
) {
    COMPACT("compact", "Compact", 48, 8, 12),
    STANDARD("standard", "Standard", 54, 11, 16),
    COMFORTABLE("comfortable", "Comfortable", 62, 14, 20);

    companion object {
        fun fromId(id: String?): UiCardDensity =
            entries.firstOrNull { it.id == id } ?: STANDARD
    }
}

enum class UiCornerPreset(
    val id: String,
    val label: String,
    val radiusDp: Int
) {
    SUBTLE("subtle", "Subtle (12dp)", 12),
    TELEGRAM("telegram", "Telegram (16dp)", 16),
    ROUNDED("rounded", "Rounded (20dp)", 20);

    companion object {
        fun fromId(id: String?): UiCornerPreset =
            entries.firstOrNull { it.id == id } ?: TELEGRAM
    }
}

enum class UiAnimationIntensity(
    val id: String,
    val label: String
) {
    OFF("off", "Off"),
    REDUCED("reduced", "Reduced"),
    STANDARD("standard", "Standard");

    companion object {
        fun fromId(id: String?): UiAnimationIntensity =
            entries.firstOrNull { it.id == id } ?: STANDARD
    }
}

enum class ToolListLayoutMode(
    val id: String,
    val label: String
) {
    GROUPED_LIST("grouped_list", "Grouped List"),
    COMPACT_GRID("compact_grid", "Compact Grid");

    companion object {
        fun fromId(id: String?): ToolListLayoutMode =
            entries.firstOrNull { it.id == id } ?: GROUPED_LIST
    }
}

/**
 * Centralized persisted UI customization, visibility, and governance state.
 * Disabling tools, settings, or categories NEVER deletes user data, flags,
 * files, backups, or saved configurations.
 */
data class UiGovernanceState(
    val schemaVersion: Int = 1,
    val themeVariant: MetaThemeVariant = MetaThemeVariant.DEFAULT_DARK,

    // Personalization preferences
    val cardDensity: UiCardDensity = UiCardDensity.STANDARD,
    val cornerPreset: UiCornerPreset = UiCornerPreset.TELEGRAM,
    val animationIntensity: UiAnimationIntensity = UiAnimationIntensity.STANDARD,
    val iconSizeScale: Float = 1.0f,
    val textSizeScale: Float = 1.0f,
    val toolListLayout: ToolListLayoutMode = ToolListLayoutMode.GROUPED_LIST,
    val showCategoryIcons: Boolean = true,
    val categorySortAlphabetical: Boolean = false,
    val showCompactPopupScrollHint: Boolean = true,

    // Home dashboard customizable sections
    val homeShowStats: Boolean = true,
    val homeShowQuickActions: Boolean = true,
    val homeShowRecentTools: Boolean = true,
    val homeShowRecentBackups: Boolean = true,
    val homeShowRecentActivity: Boolean = true,

    // Notifications & Preference switches wired inside Settings
    val notificationsBackupAlerts: Boolean = true,
    val notificationsUpdateAlerts: Boolean = true,
    val privacyHidePreviewsInRecents: Boolean = false,
    val hapticFeedbackEnabled: Boolean = true,

    // Visibility management (strictly non-destructive)
    val disabledToolKeys: Set<String> = emptySet(),
    val hiddenSettingIds: Set<String> = emptySet(),
    val hiddenSettingGroupIds: Set<String> = emptySet(),
    val hiddenFlagCategoryIds: Set<String> = emptySet(),
    val hiddenToolCategoryKeys: Set<String> = emptySet(),
    val hiddenPdfCategoryKeys: Set<String> = emptySet()
)

data class GovernedSettingDescriptor(
    val id: String,
    val groupId: String,
    val groupTitle: String,
    val title: String,
    val description: String,
    val isProtected: Boolean = false
)
