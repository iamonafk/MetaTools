package com.example.model

import java.util.UUID

/**
 * Dual changelog modes supported by Template 1, GG Template (Template 2),
 * and any future registered templates.
 */
enum class ChangelogMode(val label: String, val shortLabel: String) {
    SEPARATE("Separate Changelogs", "Separate"),
    MERGED("Merged Changelogs", "Merged")
}

/**
 * Independent section selector used when [ChangelogMode.SEPARATE] is active.
 */
enum class ChangelogSeparateSection(val label: String, val fileSlug: String) {
    NEW("New Entries", "new_entries"),
    UPDATED("Updated Entries", "updated_entries"),
    REMOVED("Removed Entries", "removed_entries")
}

enum class ChangelogFontFamilyOption(val label: String) {
    SANS("Sans Serif"),
    SERIF("Serif"),
    MONOSPACE("Monospace"),
    CONDENSED("Condensed")
}

enum class ChangelogTextAlign(val label: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right")
}

enum class ChangelogSeparatorStyle(val label: String) {
    NONE("None"),
    THIN_LINE("Thin Line"),
    DASHED("Dashed"),
    DOUBLE_LINE("Double Line"),
    ACCENT_BAR("Accent Bar")
}

enum class ChangelogPageSize(val label: String, val widthPt: Int, val heightPt: Int) {
    A4("A4 (210×297 mm)", 595, 842),
    LETTER("Letter (8.5×11 in)", 612, 792)
}

enum class ChangelogCustomizationGroup(val label: String) {
    TYPOGRAPHY("Typography"),
    COLORS("Colors"),
    LAYOUT("Layout"),
    HEADER_FOOTER("Header & Footer")
}

/**
 * Complete visual customization profile persisted independently per templateId.
 * Colors are stored as 32-bit ARGB Long values (e.g. 0xFF0B0E14) for exact JSON round-tripping.
 */
data class ChangelogVisualStyle(
    // Typography
    val categoryFontSizeSp: Float = 13.5f,
    val entryFontSizeSp: Float = 10.5f,
    val headingFontWeight: Int = 700,
    val entryFontWeight: Int = 400,
    val fontFamily: ChangelogFontFamilyOption = ChangelogFontFamilyOption.SANS,
    val textAlign: ChangelogTextAlign = ChangelogTextAlign.LEFT,
    val lineHeightMultiplier: Float = 1.38f,

    // Colors & Appearance (ARGB Long)
    val pageBackgroundColor: Long = 0xFF0B0E14,
    val categoryBackgroundColor: Long = 0x00000000,
    val categoryTextColor: Long = 0xFFD2A8FF,
    val entryTextColor: Long = 0xFFE6EDF3,
    val generalTextColor: Long = 0xFF9DA7B3,
    val newIndicatorColor: Long = 0xFF3FB950,
    val updatedIndicatorColor: Long = 0xFFD29922,
    val removedIndicatorColor: Long = 0xFFF85149,
    val separatorColor: Long = 0xFF2B3441,

    // Layout & Spacing
    val pageSize: ChangelogPageSize = ChangelogPageSize.A4,
    val pageMarginPt: Float = 36f,
    val categorySpacingPt: Float = 14f,
    val entrySpacingPt: Float = 5f,
    val lineSpacingPt: Float = 2.5f,
    val headerSpacingPt: Float = 14f,
    val footerSpacingPt: Float = 12f,
    val separatorStyle: ChangelogSeparatorStyle = ChangelogSeparatorStyle.THIN_LINE,
    val contentAlignment: ChangelogTextAlign = ChangelogTextAlign.LEFT,

    // Header & Footer
    val changelogTitle: String = "",
    val releaseNotesSubtitle: String = "Mapping Changelog Release Notes",
    val previousVersion: String = "",
    val currentVersion: String = "",
    val publisherName: String = "MetaTools",
    val footerText: String = "Generated with MetaTools",
    val showPageNumbering: Boolean = true,
    val showHeader: Boolean = true,
    val showFooter: Boolean = true,
    val showSubtitle: Boolean = true,
    val showVersions: Boolean = true,
    val showPublisher: Boolean = true,

    // Template-level heading & metadata presentation traits
    val uppercaseCategoryHeadings: Boolean = false,
    val categoryPrefixSymbol: String = "",
    val categoryCornerRadiusDp: Float = 0f,
    val showSeparateMetadataLines: Boolean = false,
    val categoryPaddingVerticalPt: Float = 3f,
    val categoryPaddingHorizontalPt: Float = 0f
)

/**
 * Scalable template descriptor. Adding a new template to [ChangelogDesignRegistry]
 * automatically grants it independent defaults, persistent customization storage,
 * live preview, page-by-page editing, and PDF export compatibility.
 */
data class ChangelogDesignTemplate(
    val id: String,
    val name: String,
    val shortLabel: String,
    val description: String,
    val isBuiltIn: Boolean = true,
    val defaultStyle: ChangelogVisualStyle,
    val supportedOptions: Set<ChangelogCustomizationGroup> = ChangelogCustomizationGroup.entries.toSet()
)

object ChangelogDesignRegistry {

    const val TEMPLATE_1_ID = "tpl_classic_1"
    const val TEMPLATE_GG_ID = "tpl_gg_2"

    /**
     * Template 1 — Preserves the existing MetaTools classic changelog aesthetic unchanged.
     */
    val template1: ChangelogDesignTemplate = ChangelogDesignTemplate(
        id = TEMPLATE_1_ID,
        name = "Template 1",
        shortLabel = "Template 1",
        description = "Original MetaTools changelog layout preserved unchanged.",
        isBuiltIn = true,
        defaultStyle = ChangelogVisualStyle(
            categoryFontSizeSp = 13f,
            entryFontSizeSp = 10.5f,
            headingFontWeight = 700,
            entryFontWeight = 400,
            fontFamily = ChangelogFontFamilyOption.MONOSPACE,
            textAlign = ChangelogTextAlign.LEFT,
            lineHeightMultiplier = 1.38f,
            pageBackgroundColor = 0xFF0B0E14,
            categoryBackgroundColor = 0x00000000,
            categoryTextColor = 0xFFD2A8FF,
            entryTextColor = 0xFFE6EDF3,
            generalTextColor = 0xFF9DA7B3,
            newIndicatorColor = 0xFF3FB950,
            updatedIndicatorColor = 0xFFD29922,
            removedIndicatorColor = 0xFFF85149,
            separatorColor = 0xFF2B3441,
            pageSize = ChangelogPageSize.A4,
            pageMarginPt = 36f,
            categorySpacingPt = 13f,
            entrySpacingPt = 4f,
            lineSpacingPt = 2f,
            headerSpacingPt = 14f,
            footerSpacingPt = 12f,
            separatorStyle = ChangelogSeparatorStyle.THIN_LINE,
            contentAlignment = ChangelogTextAlign.LEFT,
            changelogTitle = "",
            releaseNotesSubtitle = "",
            previousVersion = "",
            currentVersion = "",
            publisherName = "",
            footerText = "MetaTools Changelog",
            showPageNumbering = true,
            showHeader = true,
            showFooter = true,
            showSubtitle = false,
            showVersions = true,
            showPublisher = false,
            uppercaseCategoryHeadings = false,
            categoryPrefixSymbol = "",
            categoryCornerRadiusDp = 0f,
            showSeparateMetadataLines = false,
            categoryPaddingVerticalPt = 2f,
            categoryPaddingHorizontalPt = 0f
        )
    )

    /**
     * GG Template (Template 2) — Clean, minimal, premium layout with distinct
     * uppercase purple-highlighted category headings (▸ CAMERA, ▸ DIRECT, ▸ STORIES),
     * normal-weight flags/subflags, and IDs/Index/Values on separate readable lines.
     */
    val ggTemplate: ChangelogDesignTemplate = ChangelogDesignTemplate(
        id = TEMPLATE_GG_ID,
        name = "GG Template",
        shortLabel = "GG Template (T2)",
        description = "Uppercase purple-highlighted category headings with normal-weight flags & structured ID lines.",
        isBuiltIn = true,
        defaultStyle = ChangelogVisualStyle(
            categoryFontSizeSp = 12f,
            entryFontSizeSp = 10f,
            headingFontWeight = 700,
            entryFontWeight = 400, // Strictly normal weight for flags & subflags
            fontFamily = ChangelogFontFamilyOption.SANS,
            textAlign = ChangelogTextAlign.LEFT,
            lineHeightMultiplier = 1.42f,
            pageBackgroundColor = 0xFF0E1018,
            categoryBackgroundColor = 0xFF241B38, // Subtle purple-highlighted background
            categoryTextColor = 0xFFCDB4FF,       // Refined readable purple text
            entryTextColor = 0xFFEAECEF,
            generalTextColor = 0xFF9AA3B2,
            newIndicatorColor = 0xFF3FB950,
            updatedIndicatorColor = 0xFFE3B341,
            removedIndicatorColor = 0xFFF85149,
            separatorColor = 0xFF2B2640,
            pageSize = ChangelogPageSize.A4,
            pageMarginPt = 36f,
            categorySpacingPt = 16f,
            entrySpacingPt = 6f,
            lineSpacingPt = 2.5f,
            headerSpacingPt = 16f,
            footerSpacingPt = 12f,
            separatorStyle = ChangelogSeparatorStyle.ACCENT_BAR,
            contentAlignment = ChangelogTextAlign.LEFT,
            changelogTitle = "",
            releaseNotesSubtitle = "Release Notes • GG Template",
            previousVersion = "",
            currentVersion = "",
            publisherName = "MetaTools",
            footerText = "GG Template • MetaTools",
            showPageNumbering = true,
            showHeader = true,
            showFooter = true,
            showSubtitle = true,
            showVersions = true,
            showPublisher = true,
            uppercaseCategoryHeadings = true,
            categoryPrefixSymbol = "▸ ",
            categoryCornerRadiusDp = 6f,
            showSeparateMetadataLines = true,
            categoryPaddingVerticalPt = 6f,
            categoryPaddingHorizontalPt = 10f
        )
    )

    private val customRegistered = mutableListOf<ChangelogDesignTemplate>()

    fun allTemplates(): List<ChangelogDesignTemplate> =
        listOf(template1, ggTemplate) + customRegistered

    fun registerTemplate(template: ChangelogDesignTemplate) {
        val idx = customRegistered.indexOfFirst { it.id == template.id }
        if (idx >= 0) customRegistered[idx] = template else customRegistered.add(template)
    }

    fun getById(id: String): ChangelogDesignTemplate =
        allTemplates().firstOrNull { it.id == id } ?: template1

    fun clearCustomRegistered() {
        customRegistered.clear()
    }
}

// =========================================================================
// Pre-Export Page-by-Page Editor Models
// =========================================================================

enum class ChangelogPageBlockKind(val label: String) {
    HEADER("Header"),
    SECTION_BANNER("Section Title"),
    CATEGORY_HEADER("Category Heading"),
    ENTRY("Flag Entry"),
    SUB_ENTRY("Sub-Flag Entry"),
    CUSTOM_NOTE("Description / Note"),
    SUMMARY("Summary"),
    FOOTER("Footer Note")
}

enum class ChangelogIndicatorKind {
    NONE,
    NEW,
    UPDATED,
    REMOVED
}

data class ChangelogPageBlock(
    val id: String = "blk_${UUID.randomUUID().toString().take(8)}",
    val kind: ChangelogPageBlockKind,
    val sectionTag: String = "", // "NEW", "UPDATED", "REMOVED", "SUMMARY", "HEADER", "CUSTOM"
    val primaryText: String,
    val secondaryLines: List<String> = emptyList(),
    val indicatorKind: ChangelogIndicatorKind = ChangelogIndicatorKind.NONE
)

data class ChangelogEditablePage(
    val pageNumber: Int,
    val title: String,
    val subtitle: String = "",
    val blocks: List<ChangelogPageBlock>,
    val isModified: Boolean = false
)

data class ChangelogPageDocument(
    val sourceLabel: String,
    val application: String,
    val version: String,
    val templateId: String,
    val templateName: String,
    val mode: ChangelogMode,
    val separateSection: ChangelogSeparateSection? = null,
    val styleSnapshot: ChangelogVisualStyle,
    val pages: List<ChangelogEditablePage>,
    val hasUserPageEdits: Boolean = false
)
