package com.example.data

import android.content.Context
import com.example.model.ChangelogDesignRegistry
import com.example.model.ChangelogDesignTemplate
import com.example.model.ChangelogFontFamilyOption
import com.example.model.ChangelogMode
import com.example.model.ChangelogPageSize
import com.example.model.ChangelogSeparateSection
import com.example.model.ChangelogSeparatorStyle
import com.example.model.ChangelogTextAlign
import com.example.model.ChangelogVisualStyle
import org.json.JSONObject
import java.io.File

/**
 * Persistent, strictly independent per-template customization storage.
 *
 * Each templateId writes to its own JSON file (`customizations/<safeId>.json`)
 * so saving or resetting Template 1 can never overwrite GG Template or any future template.
 */
object ChangelogDesignStorage {

    private const val DIR_NAME = "changelog_design"
    private const val CUSTOMIZATIONS_DIR = "customizations"
    private const val PREFS_NAME = "metatools_changelog_design_prefs"
    private const val KEY_ACTIVE_DESIGN_ID = "active_design_template_id"
    private const val KEY_ACTIVE_MODE = "active_changelog_mode"
    private const val KEY_ACTIVE_SEPARATE_SECTION = "active_separate_section"

    private fun rootDir(context: Context): File =
        File(context.filesDir, DIR_NAME).apply { mkdirs() }

    private fun customDir(context: Context): File =
        File(rootDir(context), CUSTOMIZATIONS_DIR).apply { mkdirs() }

    private fun templateFile(context: Context, templateId: String): File {
        val safe = templateId.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return File(customDir(context), "$safe.json")
    }

    private fun atomicWrite(file: File, content: String) {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(content, Charsets.UTF_8)
        if (!tmp.renameTo(file)) {
            tmp.copyTo(file, overwrite = true)
            tmp.delete()
        }
    }

    fun loadActiveTemplateId(context: Context): String {
        val saved = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ACTIVE_DESIGN_ID, ChangelogDesignRegistry.TEMPLATE_1_ID)
            ?: ChangelogDesignRegistry.TEMPLATE_1_ID
        return if (ChangelogDesignRegistry.allTemplates().any { it.id == saved }) saved
        else ChangelogDesignRegistry.TEMPLATE_1_ID
    }

    fun saveActiveTemplateId(context: Context, templateId: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ACTIVE_DESIGN_ID, templateId)
            .apply()
    }

    fun loadActiveMode(context: Context): ChangelogMode {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ACTIVE_MODE, ChangelogMode.MERGED.name)
        return runCatching { ChangelogMode.valueOf(raw ?: ChangelogMode.MERGED.name) }
            .getOrDefault(ChangelogMode.MERGED)
    }

    fun saveActiveMode(context: Context, mode: ChangelogMode) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ACTIVE_MODE, mode.name)
            .apply()
    }

    fun loadActiveSeparateSection(context: Context): ChangelogSeparateSection {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ACTIVE_SEPARATE_SECTION, ChangelogSeparateSection.NEW.name)
        return runCatching { ChangelogSeparateSection.valueOf(raw ?: ChangelogSeparateSection.NEW.name) }
            .getOrDefault(ChangelogSeparateSection.NEW)
    }

    fun saveActiveSeparateSection(context: Context, section: ChangelogSeparateSection) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ACTIVE_SEPARATE_SECTION, section.name)
            .apply()
    }

    fun loadAllCustomizations(context: Context): Map<String, ChangelogVisualStyle> {
        return ChangelogDesignRegistry.allTemplates().associate { tpl ->
            tpl.id to loadCustomization(context, tpl)
        }
    }

    fun loadCustomization(context: Context, template: ChangelogDesignTemplate): ChangelogVisualStyle {
        val file = templateFile(context, template.id)
        if (!file.exists()) return template.defaultStyle
        val def = template.defaultStyle
        return runCatching {
            val o = JSONObject(file.readText(Charsets.UTF_8))
            ChangelogVisualStyle(
                categoryFontSizeSp = o.optDouble("categoryFontSizeSp", def.categoryFontSizeSp.toDouble()).toFloat().coerceIn(8f, 32f),
                entryFontSizeSp = o.optDouble("entryFontSizeSp", def.entryFontSizeSp.toDouble()).toFloat().coerceIn(7f, 24f),
                headingFontWeight = o.optInt("headingFontWeight", def.headingFontWeight).coerceIn(400, 900),
                entryFontWeight = o.optInt("entryFontWeight", def.entryFontWeight).coerceIn(300, 800),
                fontFamily = runCatching { ChangelogFontFamilyOption.valueOf(o.optString("fontFamily")) }.getOrDefault(def.fontFamily),
                textAlign = runCatching { ChangelogTextAlign.valueOf(o.optString("textAlign")) }.getOrDefault(def.textAlign),
                lineHeightMultiplier = o.optDouble("lineHeightMultiplier", def.lineHeightMultiplier.toDouble()).toFloat().coerceIn(1.0f, 2.4f),

                pageBackgroundColor = o.optLong("pageBackgroundColor", def.pageBackgroundColor),
                categoryBackgroundColor = o.optLong("categoryBackgroundColor", def.categoryBackgroundColor),
                categoryTextColor = o.optLong("categoryTextColor", def.categoryTextColor),
                entryTextColor = o.optLong("entryTextColor", def.entryTextColor),
                generalTextColor = o.optLong("generalTextColor", def.generalTextColor),
                newIndicatorColor = o.optLong("newIndicatorColor", def.newIndicatorColor),
                updatedIndicatorColor = o.optLong("updatedIndicatorColor", def.updatedIndicatorColor),
                removedIndicatorColor = o.optLong("removedIndicatorColor", def.removedIndicatorColor),
                separatorColor = o.optLong("separatorColor", def.separatorColor),

                pageSize = runCatching { ChangelogPageSize.valueOf(o.optString("pageSize")) }.getOrDefault(def.pageSize),
                pageMarginPt = o.optDouble("pageMarginPt", def.pageMarginPt.toDouble()).toFloat().coerceIn(16f, 72f),
                categorySpacingPt = o.optDouble("categorySpacingPt", def.categorySpacingPt.toDouble()).toFloat().coerceIn(2f, 40f),
                entrySpacingPt = o.optDouble("entrySpacingPt", def.entrySpacingPt.toDouble()).toFloat().coerceIn(0f, 24f),
                lineSpacingPt = o.optDouble("lineSpacingPt", def.lineSpacingPt.toDouble()).toFloat().coerceIn(0f, 14f),
                headerSpacingPt = o.optDouble("headerSpacingPt", def.headerSpacingPt.toDouble()).toFloat().coerceIn(2f, 40f),
                footerSpacingPt = o.optDouble("footerSpacingPt", def.footerSpacingPt.toDouble()).toFloat().coerceIn(2f, 40f),
                separatorStyle = runCatching { ChangelogSeparatorStyle.valueOf(o.optString("separatorStyle")) }.getOrDefault(def.separatorStyle),
                contentAlignment = runCatching { ChangelogTextAlign.valueOf(o.optString("contentAlignment")) }.getOrDefault(def.contentAlignment),

                changelogTitle = o.optString("changelogTitle", def.changelogTitle),
                releaseNotesSubtitle = o.optString("releaseNotesSubtitle", def.releaseNotesSubtitle),
                previousVersion = o.optString("previousVersion", def.previousVersion),
                currentVersion = o.optString("currentVersion", def.currentVersion),
                publisherName = o.optString("publisherName", def.publisherName),
                footerText = o.optString("footerText", def.footerText),
                showPageNumbering = o.optBoolean("showPageNumbering", def.showPageNumbering),
                showHeader = o.optBoolean("showHeader", def.showHeader),
                showFooter = o.optBoolean("showFooter", def.showFooter),
                showSubtitle = o.optBoolean("showSubtitle", def.showSubtitle),
                showVersions = o.optBoolean("showVersions", def.showVersions),
                showPublisher = o.optBoolean("showPublisher", def.showPublisher),

                uppercaseCategoryHeadings = o.optBoolean("uppercaseCategoryHeadings", def.uppercaseCategoryHeadings),
                categoryPrefixSymbol = o.optString("categoryPrefixSymbol", def.categoryPrefixSymbol),
                categoryCornerRadiusDp = o.optDouble("categoryCornerRadiusDp", def.categoryCornerRadiusDp.toDouble()).toFloat().coerceIn(0f, 18f),
                showSeparateMetadataLines = o.optBoolean("showSeparateMetadataLines", def.showSeparateMetadataLines),
                categoryPaddingVerticalPt = o.optDouble("categoryPaddingVerticalPt", def.categoryPaddingVerticalPt.toDouble()).toFloat().coerceIn(0f, 16f),
                categoryPaddingHorizontalPt = o.optDouble("categoryPaddingHorizontalPt", def.categoryPaddingHorizontalPt.toDouble()).toFloat().coerceIn(0f, 20f)
            )
        }.getOrDefault(def)
    }

    fun saveCustomization(context: Context, templateId: String, style: ChangelogVisualStyle) {
        val obj = JSONObject().apply {
            put("categoryFontSizeSp", style.categoryFontSizeSp.toDouble())
            put("entryFontSizeSp", style.entryFontSizeSp.toDouble())
            put("headingFontWeight", style.headingFontWeight)
            put("entryFontWeight", style.entryFontWeight)
            put("fontFamily", style.fontFamily.name)
            put("textAlign", style.textAlign.name)
            put("lineHeightMultiplier", style.lineHeightMultiplier.toDouble())

            put("pageBackgroundColor", style.pageBackgroundColor)
            put("categoryBackgroundColor", style.categoryBackgroundColor)
            put("categoryTextColor", style.categoryTextColor)
            put("entryTextColor", style.entryTextColor)
            put("generalTextColor", style.generalTextColor)
            put("newIndicatorColor", style.newIndicatorColor)
            put("updatedIndicatorColor", style.updatedIndicatorColor)
            put("removedIndicatorColor", style.removedIndicatorColor)
            put("separatorColor", style.separatorColor)

            put("pageSize", style.pageSize.name)
            put("pageMarginPt", style.pageMarginPt.toDouble())
            put("categorySpacingPt", style.categorySpacingPt.toDouble())
            put("entrySpacingPt", style.entrySpacingPt.toDouble())
            put("lineSpacingPt", style.lineSpacingPt.toDouble())
            put("headerSpacingPt", style.headerSpacingPt.toDouble())
            put("footerSpacingPt", style.footerSpacingPt.toDouble())
            put("separatorStyle", style.separatorStyle.name)
            put("contentAlignment", style.contentAlignment.name)

            put("changelogTitle", style.changelogTitle)
            put("releaseNotesSubtitle", style.releaseNotesSubtitle)
            put("previousVersion", style.previousVersion)
            put("currentVersion", style.currentVersion)
            put("publisherName", style.publisherName)
            put("footerText", style.footerText)
            put("showPageNumbering", style.showPageNumbering)
            put("showHeader", style.showHeader)
            put("showFooter", style.showFooter)
            put("showSubtitle", style.showSubtitle)
            put("showVersions", style.showVersions)
            put("showPublisher", style.showPublisher)

            put("uppercaseCategoryHeadings", style.uppercaseCategoryHeadings)
            put("categoryPrefixSymbol", style.categoryPrefixSymbol)
            put("categoryCornerRadiusDp", style.categoryCornerRadiusDp.toDouble())
            put("showSeparateMetadataLines", style.showSeparateMetadataLines)
            put("categoryPaddingVerticalPt", style.categoryPaddingVerticalPt.toDouble())
            put("categoryPaddingHorizontalPt", style.categoryPaddingHorizontalPt.toDouble())
        }
        atomicWrite(templateFile(context, templateId), obj.toString(2))
    }

    /**
     * Deletes ONLY the selected template's saved customization file, restoring its original defaults.
     * Other templates remain completely unaffected.
     */
    fun resetCustomizationToDefault(context: Context, template: ChangelogDesignTemplate): ChangelogVisualStyle {
        val file = templateFile(context, template.id)
        if (file.exists()) {
            file.delete()
        }
        return template.defaultStyle
    }

    fun hasSavedCustomization(context: Context, templateId: String): Boolean {
        return templateFile(context, templateId).exists()
    }
}
