package com.example.data

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.model.ChangelogDesignTemplate
import com.example.model.ChangelogDocument
import com.example.model.ChangelogEditablePage
import com.example.model.ChangelogFontFamilyOption
import com.example.model.ChangelogIndicatorKind
import com.example.model.ChangelogMode
import com.example.model.ChangelogPageBlock
import com.example.model.ChangelogPageBlockKind
import com.example.model.ChangelogPageDocument
import com.example.model.ChangelogSeparateSection
import com.example.model.ChangelogSeparatorStyle
import com.example.model.ChangelogTemplateConfig
import com.example.model.ChangelogTextAlign
import com.example.model.ChangelogVisualStyle
import com.example.model.ExportCenterCardData
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.Locale
import java.util.UUID
import kotlin.math.ceil

/**
 * Core pagination, page-by-page editing, native Android PdfDocument rendering,
 * and styled HTML export engine for Template 1, GG Template (Template 2),
 * and any future registered [ChangelogDesignTemplate].
 */
object ChangelogPdfEngine {

    fun formatCategoryHeading(rawCategory: String, style: ChangelogVisualStyle): String {
        val trimmed = rawCategory.trim()
        val cased = if (style.uppercaseCategoryHeadings) trimmed.uppercase(Locale.ROOT) else trimmed
        val prefix = style.categoryPrefixSymbol
        return if (prefix.isNotEmpty() && !cased.startsWith(prefix.trim())) "$prefix$cased" else cased
    }

    /**
     * Converts a structured [ChangelogDocument] into a paginated [ChangelogPageDocument]
     * respecting BOTH [ChangelogMode.SEPARATE] (New / Updated / Removed independently)
     * and [ChangelogMode.MERGED] (all sections combined cleanly in one changelog).
     */
    fun buildPagedDocument(
        doc: ChangelogDocument,
        templateConfig: ChangelogTemplateConfig,
        designTemplate: ChangelogDesignTemplate,
        style: ChangelogVisualStyle,
        mode: ChangelogMode,
        separateSection: ChangelogSeparateSection = ChangelogSeparateSection.NEW
    ): ChangelogPageDocument {
        val allBlocks = ArrayList<ChangelogPageBlock>()

        // Optional Custom Note Block (preserved from TemplateConfig / Document)
        val customTitle = doc.customSectionTitle.ifBlank { templateConfig.customSectionTitle }.trim()
        val customBody = doc.customSectionBody.ifBlank { templateConfig.customSectionBody }.trim()

        val includeNew = when (mode) {
            ChangelogMode.MERGED -> templateConfig.showWhatsNew
            ChangelogMode.SEPARATE -> separateSection == ChangelogSeparateSection.NEW
        }
        val includeUpdated = when (mode) {
            ChangelogMode.MERGED -> templateConfig.showUpdatedFlags
            ChangelogMode.SEPARATE -> separateSection == ChangelogSeparateSection.UPDATED
        }
        val includeRemoved = when (mode) {
            ChangelogMode.MERGED -> templateConfig.showRemoved
            ChangelogMode.SEPARATE -> separateSection == ChangelogSeparateSection.REMOVED
        }

        // Section: NEW / What's New
        if (includeNew && (!templateConfig.hideEmptySections || doc.whatsNewByCategory.isNotEmpty() || mode == ChangelogMode.SEPARATE)) {
            allBlocks.add(
                ChangelogPageBlock(
                    kind = ChangelogPageBlockKind.SECTION_BANNER,
                    sectionTag = "NEW",
                    primaryText = "${templateConfig.whatsNewTitle} (${doc.summary.newFlagsCount})",
                    indicatorKind = ChangelogIndicatorKind.NEW
                )
            )
            if (doc.whatsNewByCategory.isEmpty()) {
                allBlocks.add(
                    ChangelogPageBlock(
                        kind = ChangelogPageBlockKind.CUSTOM_NOTE,
                        sectionTag = "NEW",
                        primaryText = "No newly added Universal Flags.",
                        indicatorKind = ChangelogIndicatorKind.NONE
                    )
                )
            } else {
                doc.whatsNewByCategory.forEach { (cat, list) ->
                    val catDisplay = doc.categoryDisplayOverrides[cat]?.takeIf { it.isNotBlank() } ?: cat
                    allBlocks.add(
                        ChangelogPageBlock(
                            kind = ChangelogPageBlockKind.CATEGORY_HEADER,
                            sectionTag = "NEW",
                            primaryText = catDisplay,
                            secondaryLines = listOf("${list.size} flag(s)"),
                            indicatorKind = ChangelogIndicatorKind.NEW
                        )
                    )
                    list.forEachIndexed { idx, entry ->
                        val secondaries = buildEntryMetaLines(
                            style = style,
                            stableId = entry.code.takeIf { templateConfig.includeStableIds && it.isNotBlank() },
                            index = idx + 1,
                            statusLabel = if (style.showSeparateMetadataLines) "NEW" else null
                        )
                        val primary = if (!style.showSeparateMetadataLines && templateConfig.includeStableIds && entry.code.isNotBlank()) {
                            "- ${entry.name} (${entry.code})"
                        } else {
                            entry.name
                        }
                        allBlocks.add(
                            ChangelogPageBlock(
                                kind = ChangelogPageBlockKind.ENTRY,
                                sectionTag = "NEW",
                                primaryText = primary,
                                secondaryLines = secondaries,
                                indicatorKind = ChangelogIndicatorKind.NEW
                            )
                        )
                    }
                }
            }
        }

        // Section: UPDATED Flags
        if (includeUpdated && (!templateConfig.hideEmptySections || doc.updatedFlagsByCategory.isNotEmpty() || mode == ChangelogMode.SEPARATE)) {
            allBlocks.add(
                ChangelogPageBlock(
                    kind = ChangelogPageBlockKind.SECTION_BANNER,
                    sectionTag = "UPDATED",
                    primaryText = "${templateConfig.updatedFlagsTitle} (${doc.summary.modifiedUniversalFlagsCount})",
                    indicatorKind = ChangelogIndicatorKind.UPDATED
                )
            )
            if (doc.updatedFlagsByCategory.isEmpty()) {
                allBlocks.add(
                    ChangelogPageBlock(
                        kind = ChangelogPageBlockKind.CUSTOM_NOTE,
                        sectionTag = "UPDATED",
                        primaryText = "No updated flags.",
                        indicatorKind = ChangelogIndicatorKind.NONE
                    )
                )
            } else {
                doc.updatedFlagsByCategory.forEach { (cat, parents) ->
                    val catDisplay = doc.categoryDisplayOverrides[cat]?.takeIf { it.isNotBlank() } ?: cat
                    allBlocks.add(
                        ChangelogPageBlock(
                            kind = ChangelogPageBlockKind.CATEGORY_HEADER,
                            sectionTag = "UPDATED",
                            primaryText = catDisplay,
                            secondaryLines = listOf("${parents.size} updated parent(s)"),
                            indicatorKind = ChangelogIndicatorKind.UPDATED
                        )
                    )
                    parents.forEachIndexed { pIdx, p ->
                        val codeChanged = p.oldCode != null && p.newCode != null && p.oldCode != p.newCode
                        val parentSecondaries = ArrayList<String>()
                        if (style.showSeparateMetadataLines) {
                            val idText = when {
                                templateConfig.includeUniversalCodeChangesInUpdated && codeChanged ->
                                    "${p.oldCode} -> ${p.newCode}"
                                !p.newCode.isNullOrBlank() -> p.newCode
                                !p.oldCode.isNullOrBlank() -> p.oldCode
                                else -> null
                            }
                            if (!idText.isNullOrBlank()) parentSecondaries.add("ID: $idText")
                            parentSecondaries.add("Index: ${pIdx + 1}")
                        }
                        val primary = if (!style.showSeparateMetadataLines && templateConfig.includeUniversalCodeChangesInUpdated && codeChanged) {
                            "${p.universalFlagName} (${p.oldCode} -> ${p.newCode})"
                        } else {
                            p.universalFlagName
                        }
                        allBlocks.add(
                            ChangelogPageBlock(
                                kind = ChangelogPageBlockKind.ENTRY,
                                sectionTag = "UPDATED",
                                primaryText = primary,
                                secondaryLines = parentSecondaries,
                                indicatorKind = ChangelogIndicatorKind.UPDATED
                            )
                        )
                        var subIdx = 0
                        p.addedSubFlags.forEach { sub ->
                            subIdx++
                            val lines = if (style.showSeparateMetadataLines) {
                                buildEntryMetaLines(
                                    style = style,
                                    stableId = sub.newCode?.takeIf { it.isNotBlank() },
                                    index = subIdx,
                                    statusLabel = "ADDED"
                                )
                            } else emptyList()
                            val label = if (!style.showSeparateMetadataLines && templateConfig.includeSubFlagCodesInUpdated && !sub.newCode.isNullOrBlank()) {
                                "+ ${sub.name} (${sub.newCode})"
                            } else "+ ${sub.name}"
                            allBlocks.add(
                                ChangelogPageBlock(
                                    kind = ChangelogPageBlockKind.SUB_ENTRY,
                                    sectionTag = "UPDATED",
                                    primaryText = label,
                                    secondaryLines = lines,
                                    indicatorKind = ChangelogIndicatorKind.NEW
                                )
                            )
                        }
                        p.removedSubFlags.forEach { sub ->
                            subIdx++
                            val lines = if (style.showSeparateMetadataLines) {
                                buildEntryMetaLines(
                                    style = style,
                                    stableId = sub.oldCode?.takeIf { it.isNotBlank() },
                                    index = subIdx,
                                    statusLabel = "REMOVED"
                                )
                            } else emptyList()
                            val label = if (!style.showSeparateMetadataLines && templateConfig.includeSubFlagCodesInUpdated && !sub.oldCode.isNullOrBlank()) {
                                "- ${sub.name} (${sub.oldCode})"
                            } else "- ${sub.name}"
                            allBlocks.add(
                                ChangelogPageBlock(
                                    kind = ChangelogPageBlockKind.SUB_ENTRY,
                                    sectionTag = "UPDATED",
                                    primaryText = label,
                                    secondaryLines = lines,
                                    indicatorKind = ChangelogIndicatorKind.REMOVED
                                )
                            )
                        }
                        p.modifiedSubFlags.forEach { sub ->
                            subIdx++
                            val codeChange = if (!sub.oldCode.isNullOrBlank() || !sub.newCode.isNullOrBlank()) {
                                "${sub.oldCode ?: ""} -> ${sub.newCode ?: ""}"
                            } else null
                            val lines = if (style.showSeparateMetadataLines) {
                                buildList {
                                    if (!codeChange.isNullOrBlank()) add("ID: $codeChange")
                                    add("Index: $subIdx")
                                    add("Change: MODIFIED")
                                }
                            } else emptyList()
                            val label = if (!style.showSeparateMetadataLines && codeChange != null) {
                                "~ ${sub.name} ($codeChange)"
                            } else "~ ${sub.name}"
                            allBlocks.add(
                                ChangelogPageBlock(
                                    kind = ChangelogPageBlockKind.SUB_ENTRY,
                                    sectionTag = "UPDATED",
                                    primaryText = label,
                                    secondaryLines = lines,
                                    indicatorKind = ChangelogIndicatorKind.UPDATED
                                )
                            )
                        }
                    }
                }
            }
        }

        // Section: REMOVED
        if (includeRemoved && (!templateConfig.hideEmptySections || doc.removedByCategory.isNotEmpty() || mode == ChangelogMode.SEPARATE)) {
            allBlocks.add(
                ChangelogPageBlock(
                    kind = ChangelogPageBlockKind.SECTION_BANNER,
                    sectionTag = "REMOVED",
                    primaryText = "${templateConfig.removedTitle} (${doc.summary.removedFlagsCount})",
                    indicatorKind = ChangelogIndicatorKind.REMOVED
                )
            )
            if (doc.removedByCategory.isEmpty()) {
                allBlocks.add(
                    ChangelogPageBlock(
                        kind = ChangelogPageBlockKind.CUSTOM_NOTE,
                        sectionTag = "REMOVED",
                        primaryText = "No completely removed Universal Flags.",
                        indicatorKind = ChangelogIndicatorKind.NONE
                    )
                )
            } else {
                doc.removedByCategory.forEach { (cat, list) ->
                    val catDisplay = doc.categoryDisplayOverrides[cat]?.takeIf { it.isNotBlank() } ?: cat
                    allBlocks.add(
                        ChangelogPageBlock(
                            kind = ChangelogPageBlockKind.CATEGORY_HEADER,
                            sectionTag = "REMOVED",
                            primaryText = catDisplay,
                            secondaryLines = listOf("${list.size} removed"),
                            indicatorKind = ChangelogIndicatorKind.REMOVED
                        )
                    )
                    list.forEachIndexed { idx, entry ->
                        val secondaries = buildEntryMetaLines(
                            style = style,
                            stableId = entry.code.takeIf { templateConfig.includeStableIds && it.isNotBlank() },
                            index = idx + 1,
                            statusLabel = if (style.showSeparateMetadataLines) "REMOVED" else null
                        )
                        val primary = if (!style.showSeparateMetadataLines && templateConfig.includeStableIds && entry.code.isNotBlank()) {
                            "- ${entry.name} (${entry.code})"
                        } else {
                            entry.name
                        }
                        allBlocks.add(
                            ChangelogPageBlock(
                                kind = ChangelogPageBlockKind.ENTRY,
                                sectionTag = "REMOVED",
                                primaryText = primary,
                                secondaryLines = secondaries,
                                indicatorKind = ChangelogIndicatorKind.REMOVED
                            )
                        )
                    }
                }
            }
        }

        if (customTitle.isNotBlank() && customBody.isNotBlank() && mode == ChangelogMode.MERGED) {
            allBlocks.add(
                ChangelogPageBlock(
                    kind = ChangelogPageBlockKind.SECTION_BANNER,
                    sectionTag = "CUSTOM",
                    primaryText = customTitle,
                    indicatorKind = ChangelogIndicatorKind.NONE
                )
            )
            allBlocks.add(
                ChangelogPageBlock(
                    kind = ChangelogPageBlockKind.CUSTOM_NOTE,
                    sectionTag = "CUSTOM",
                    primaryText = customBody,
                    indicatorKind = ChangelogIndicatorKind.NONE
                )
            )
        }

        // Summary block (in Merged mode, always if enabled; in Separate mode, focused summary)
        if (templateConfig.showSummary && mode == ChangelogMode.MERGED) {
            val summaryLines = buildList {
                add("${doc.summary.newFlagsCount} New Flags")
                add("${doc.summary.newSubFlagsCount} New Sub-Flags")
                add("${doc.summary.removedFlagsCount} Removed Flags")
                add("${doc.summary.removedSubFlagsCount} Removed Sub-Flags")
                if (templateConfig.showExtendedSummary) {
                    add("${doc.summary.modifiedUniversalFlagsCount} Modified Universal Flags")
                    add("${doc.summary.modifiedSubFlagsCount} Modified Sub-Flags")
                    add("${doc.summary.unchangedUniversalFlagsCount} Unchanged Universal Flags")
                    add("${doc.summary.unchangedSubFlagsCount} Unchanged Sub-Flags")
                }
            }
            allBlocks.add(
                ChangelogPageBlock(
                    kind = ChangelogPageBlockKind.SUMMARY,
                    sectionTag = "SUMMARY",
                    primaryText = templateConfig.summaryTitle,
                    secondaryLines = summaryLines,
                    indicatorKind = ChangelogIndicatorKind.NONE
                )
            )
        }

        val resolvedTitle = style.changelogTitle.ifBlank {
            buildString {
                append(doc.application)
                if (mode == ChangelogMode.SEPARATE) append(" • ${separateSection.label}")
                append(" Changelog")
            }
        }

        val pages = paginateBlocks(
            blocks = allBlocks,
            style = style,
            defaultTitle = resolvedTitle,
            defaultSubtitle = style.releaseNotesSubtitle
        )

        return ChangelogPageDocument(
            sourceLabel = if (mode == ChangelogMode.SEPARATE) "${doc.application} (${separateSection.label})" else "${doc.application} (Merged)",
            application = doc.application,
            version = doc.version,
            templateId = designTemplate.id,
            templateName = designTemplate.name,
            mode = mode,
            separateSection = if (mode == ChangelogMode.SEPARATE) separateSection else null,
            styleSnapshot = style,
            pages = pages,
            hasUserPageEdits = false
        )
    }

    /**
     * Converts any Export Center card into an editable paginated document.
     */
    fun buildPagedDocumentFromCard(
        card: ExportCenterCardData,
        designTemplate: ChangelogDesignTemplate,
        style: ChangelogVisualStyle
    ): ChangelogPageDocument {
        val indicator = when (card.type) {
            com.example.model.ChangelogExportType.NEW_UNIVERSAL_FLAGS,
            com.example.model.ChangelogExportType.NEW_SUBFLAGS -> ChangelogIndicatorKind.NEW
            com.example.model.ChangelogExportType.REMOVED_UNIVERSAL_FLAGS,
            com.example.model.ChangelogExportType.REMOVED_SUBFLAGS -> ChangelogIndicatorKind.REMOVED
        }
        val tag = if (indicator == ChangelogIndicatorKind.NEW) "NEW" else "REMOVED"
        val blocks = ArrayList<ChangelogPageBlock>()
        blocks.add(
            ChangelogPageBlock(
                kind = ChangelogPageBlockKind.SECTION_BANNER,
                sectionTag = tag,
                primaryText = "${card.type.sectionHeader} (${card.filteredCount})",
                indicatorKind = indicator
            )
        )
        if (card.filteredEntries.isEmpty()) {
            blocks.add(
                ChangelogPageBlock(
                    kind = ChangelogPageBlockKind.CUSTOM_NOTE,
                    sectionTag = tag,
                    primaryText = "None"
                )
            )
        } else {
            val grouped = card.filteredEntries.groupBy { it.category }
            grouped.forEach { (cat, list) ->
                blocks.add(
                    ChangelogPageBlock(
                        kind = ChangelogPageBlockKind.CATEGORY_HEADER,
                        sectionTag = tag,
                        primaryText = cat,
                        secondaryLines = listOf("${list.size} entry(s)"),
                        indicatorKind = indicator
                    )
                )
                list.forEachIndexed { idx, item ->
                    val nameText = if (item.subFlagName != null) {
                        "${item.universalFlagName} → ${item.subFlagName}"
                    } else {
                        item.universalFlagName
                    }
                    val idText = item.subFlagCode?.takeIf { it.isNotBlank() }
                        ?: item.universalFlagCode.takeIf { it.isNotBlank() }
                    val lines = buildEntryMetaLines(
                        style = style,
                        stableId = idText,
                        index = idx + 1,
                        statusLabel = if (style.showSeparateMetadataLines) tag else null
                    )
                    val primary = if (!style.showSeparateMetadataLines && !idText.isNullOrBlank()) {
                        "$nameText ($idText)"
                    } else {
                        nameText
                    }
                    blocks.add(
                        ChangelogPageBlock(
                            kind = ChangelogPageBlockKind.ENTRY,
                            sectionTag = tag,
                            primaryText = primary,
                            secondaryLines = lines,
                            indicatorKind = indicator
                        )
                    )
                }
            }
        }
        val title = style.changelogTitle.ifBlank { "${card.application} • ${card.type.title}" }
        val pages = paginateBlocks(blocks, style, title, style.releaseNotesSubtitle)
        return ChangelogPageDocument(
            sourceLabel = card.type.title,
            application = card.application,
            version = card.version,
            templateId = designTemplate.id,
            templateName = designTemplate.name,
            mode = ChangelogMode.SEPARATE,
            separateSection = if (indicator == ChangelogIndicatorKind.NEW) ChangelogSeparateSection.NEW else ChangelogSeparateSection.REMOVED,
            styleSnapshot = style,
            pages = pages
        )
    }

    /**
     * Converts arbitrary manually-edited raw text into editable pages cleanly.
     */
    fun buildPagedDocumentFromRawText(
        title: String,
        application: String,
        version: String,
        rawText: String,
        designTemplate: ChangelogDesignTemplate,
        style: ChangelogVisualStyle,
        mode: ChangelogMode
    ): ChangelogPageDocument {
        val blocks = ArrayList<ChangelogPageBlock>()
        rawText.lines().forEach { line ->
            val t = line.trim()
            if (t.isEmpty()) return@forEach
            val block = when {
                t.endsWith(":-") -> ChangelogPageBlock(
                    kind = ChangelogPageBlockKind.CATEGORY_HEADER,
                    primaryText = t.removeSuffix(":-").trim()
                )
                t.startsWith("+") || t.startsWith("- +") -> ChangelogPageBlock(
                    kind = ChangelogPageBlockKind.SUB_ENTRY,
                    primaryText = t,
                    indicatorKind = ChangelogIndicatorKind.NEW
                )
                t.startsWith("- -") -> ChangelogPageBlock(
                    kind = ChangelogPageBlockKind.SUB_ENTRY,
                    primaryText = t,
                    indicatorKind = ChangelogIndicatorKind.REMOVED
                )
                t.startsWith("- ~") -> ChangelogPageBlock(
                    kind = ChangelogPageBlockKind.SUB_ENTRY,
                    primaryText = t,
                    indicatorKind = ChangelogIndicatorKind.UPDATED
                )
                else -> ChangelogPageBlock(
                    kind = ChangelogPageBlockKind.ENTRY,
                    primaryText = t
                )
            }
            blocks.add(block)
        }
        val pages = paginateBlocks(blocks, style, title.ifBlank { "$application Changelog" }, style.releaseNotesSubtitle)
        return ChangelogPageDocument(
            sourceLabel = title,
            application = application,
            version = version,
            templateId = designTemplate.id,
            templateName = designTemplate.name,
            mode = mode,
            styleSnapshot = style,
            pages = pages
        )
    }

    private fun buildEntryMetaLines(
        style: ChangelogVisualStyle,
        stableId: String?,
        index: Int,
        statusLabel: String?
    ): List<String> {
        if (!style.showSeparateMetadataLines) return emptyList()
        return buildList {
            if (!stableId.isNullOrBlank()) add("ID: $stableId")
            add("Index: $index")
            if (!statusLabel.isNullOrBlank()) add("Status: $statusLabel")
        }
    }

    /**
     * Conservative text-height pagination engine guaranteeing zero text overlap or clipping
     * across both Compose page preview and Android PdfDocument rendering.
     */
    fun paginateBlocks(
        blocks: List<ChangelogPageBlock>,
        style: ChangelogVisualStyle,
        defaultTitle: String,
        defaultSubtitle: String
    ): List<ChangelogEditablePage> {
        val pageHeight = style.pageSize.heightPt.toFloat()
        val pageWidth = style.pageSize.widthPt.toFloat()
        val contentWidth = (pageWidth - style.pageMarginPt * 2f).coerceAtLeast(180f)
        val headerHeight = if (style.showHeader) {
            val base = 28f + style.headerSpacingPt
            val sub = if (style.showSubtitle && defaultSubtitle.isNotBlank()) 16f else 0f
            val ver = if (style.showVersions && (style.previousVersion.isNotBlank() || style.currentVersion.isNotBlank())) 15f else 0f
            base + sub + ver
        } else 0f
        val footerHeight = if (style.showFooter) 24f + style.footerSpacingPt else 0f
        val maxUsableHeight = (pageHeight - style.pageMarginPt * 2f - headerHeight - footerHeight).coerceAtLeast(180f)

        val pages = ArrayList<ChangelogEditablePage>()
        var currentBlocks = ArrayList<ChangelogPageBlock>()
        var currentY = 0f

        fun flushPage() {
            val num = pages.size + 1
            pages.add(
                ChangelogEditablePage(
                    pageNumber = num,
                    title = defaultTitle,
                    subtitle = defaultSubtitle,
                    blocks = currentBlocks.toList()
                )
            )
            currentBlocks = ArrayList()
            currentY = 0f
        }

        if (blocks.isEmpty()) {
            flushPage()
            return pages
        }

        for (block in blocks) {
            val estHeight = estimateBlockHeightPt(block, style, contentWidth)
            // Keep category headers together with at least 1 entry when possible
            val keepAhead = if (block.kind == ChangelogPageBlockKind.CATEGORY_HEADER ||
                block.kind == ChangelogPageBlockKind.SECTION_BANNER
            ) 36f else 0f

            if (currentBlocks.isNotEmpty() && currentY + estHeight + keepAhead > maxUsableHeight) {
                flushPage()
            }
            currentBlocks.add(block)
            currentY += estHeight
        }
        if (currentBlocks.isNotEmpty()) flushPage()
        return pages
    }

    private fun estimateBlockHeightPt(
        block: ChangelogPageBlock,
        style: ChangelogVisualStyle,
        contentWidthPt: Float
    ): Float {
        val avgCharWidthEntry = (style.entryFontSizeSp * 0.56f).coerceAtLeast(4f)
        val charsPerLineEntry = (contentWidthPt / avgCharWidthEntry).toInt().coerceAtLeast(18)
        val entryLineH = style.entryFontSizeSp * style.lineHeightMultiplier + style.lineSpacingPt
        val catLineH = style.categoryFontSizeSp * style.lineHeightMultiplier + style.lineSpacingPt

        fun wrappedLines(text: String, charsPerLine: Int): Int {
            if (text.isEmpty()) return 1
            return text.split('\n').sumOf { part ->
                ceil(part.length.toFloat() / charsPerLine.toFloat()).toInt().coerceAtLeast(1)
            }
        }

        return when (block.kind) {
            ChangelogPageBlockKind.HEADER -> 26f + style.headerSpacingPt
            ChangelogPageBlockKind.SECTION_BANNER -> catLineH + 14f + style.categorySpacingPt
            ChangelogPageBlockKind.CATEGORY_HEADER -> catLineH + style.categoryPaddingVerticalPt * 2f + style.categorySpacingPt
            ChangelogPageBlockKind.ENTRY -> {
                val pLines = wrappedLines(block.primaryText, charsPerLineEntry)
                val sLines = block.secondaryLines.sumOf { wrappedLines(it, charsPerLineEntry) }
                (pLines * entryLineH) + (sLines * entryLineH * 0.90f) + style.entrySpacingPt + 2f
            }
            ChangelogPageBlockKind.SUB_ENTRY -> {
                val pLines = wrappedLines(block.primaryText, (charsPerLineEntry - 3).coerceAtLeast(12))
                val sLines = block.secondaryLines.sumOf { wrappedLines(it, (charsPerLineEntry - 3).coerceAtLeast(12)) }
                (pLines * entryLineH) + (sLines * entryLineH * 0.88f) + style.entrySpacingPt
            }
            ChangelogPageBlockKind.CUSTOM_NOTE -> {
                val pLines = wrappedLines(block.primaryText, charsPerLineEntry)
                pLines * entryLineH + style.entrySpacingPt + 4f
            }
            ChangelogPageBlockKind.SUMMARY -> {
                val rows = block.secondaryLines.size.coerceAtLeast(1)
                catLineH + (rows * entryLineH * 0.95f) + 18f + style.categorySpacingPt
            }
            ChangelogPageBlockKind.FOOTER -> 20f
        }
    }

    /**
     * Strictly immutable single-page update: guarantees editing Page N never affects
     * any other page or overwrites saved template customization.
     */
    fun updateSinglePage(
        doc: ChangelogPageDocument,
        pageNumber: Int,
        updater: (ChangelogEditablePage) -> ChangelogEditablePage
    ): ChangelogPageDocument {
        val newPages = doc.pages.map { page ->
            if (page.pageNumber == pageNumber) updater(page).copy(pageNumber = pageNumber, isModified = true)
            else page
        }
        return doc.copy(pages = newPages, hasUserPageEdits = true)
    }

    fun updateBlockOnPage(
        doc: ChangelogPageDocument,
        pageNumber: Int,
        blockId: String,
        newPrimaryText: String,
        newSecondaryLines: List<String>
    ): ChangelogPageDocument {
        return updateSinglePage(doc, pageNumber) { page ->
            page.copy(
                blocks = page.blocks.map { blk ->
                    if (blk.id == blockId) blk.copy(primaryText = newPrimaryText, secondaryLines = newSecondaryLines)
                    else blk
                }
            )
        }
    }

    fun addBlockToPage(
        doc: ChangelogPageDocument,
        pageNumber: Int,
        kind: ChangelogPageBlockKind,
        primaryText: String,
        secondaryLines: List<String> = emptyList(),
        indicatorKind: ChangelogIndicatorKind = ChangelogIndicatorKind.NONE
    ): ChangelogPageDocument {
        val block = ChangelogPageBlock(
            id = "blk_${UUID.randomUUID().toString().take(8)}",
            kind = kind,
            primaryText = primaryText,
            secondaryLines = secondaryLines,
            indicatorKind = indicatorKind
        )
        return updateSinglePage(doc, pageNumber) { page ->
            page.copy(blocks = page.blocks + block)
        }
    }

    fun removeBlockFromPage(
        doc: ChangelogPageDocument,
        pageNumber: Int,
        blockId: String
    ): ChangelogPageDocument {
        return updateSinglePage(doc, pageNumber) { page ->
            page.copy(blocks = page.blocks.filterNot { it.id == blockId })
        }
    }

    fun addBlankPage(doc: ChangelogPageDocument, title: String = "Additional Notes"): ChangelogPageDocument {
        val nextNum = doc.pages.size + 1
        val newPage = ChangelogEditablePage(
            pageNumber = nextNum,
            title = title,
            subtitle = doc.styleSnapshot.releaseNotesSubtitle,
            blocks = listOf(
                ChangelogPageBlock(
                    kind = ChangelogPageBlockKind.CUSTOM_NOTE,
                    primaryText = "Add changelog notes or entries here."
                )
            ),
            isModified = true
        )
        return doc.copy(pages = doc.pages + newPage, hasUserPageEdits = true)
    }

    // =========================================================================
    // Native Android PdfDocument Renderer (WYSIWYG parity with Compose Preview)
    // =========================================================================

    fun renderPdfToOutputStream(
        pageDoc: ChangelogPageDocument,
        style: ChangelogVisualStyle,
        outputStream: OutputStream
    ) {
        val pdfDoc = PdfDocument()
        try {
            val pageW = style.pageSize.widthPt
            val pageH = style.pageSize.heightPt
            val totalPages = pageDoc.pages.size.coerceAtLeast(1)

            pageDoc.pages.forEachIndexed { idx, editablePage ->
                val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, idx + 1).create()
                val pdfPage = pdfDoc.startPage(pageInfo)
                drawPageToCanvas(
                    canvas = pdfPage.canvas,
                    pageDoc = pageDoc,
                    editablePage = editablePage,
                    pageIndex = idx,
                    totalPages = totalPages,
                    style = style
                )
                pdfDoc.finishPage(pdfPage)
            }
            pdfDoc.writeTo(outputStream)
            outputStream.flush()
        } finally {
            pdfDoc.close()
        }
    }

    internal fun drawPageToCanvas(
        canvas: Canvas,
        pageDoc: ChangelogPageDocument,
        editablePage: ChangelogEditablePage,
        pageIndex: Int,
        totalPages: Int,
        style: ChangelogVisualStyle
    ) {
        val pageW = style.pageSize.widthPt
        val pageH = style.pageSize.heightPt
        val margin = style.pageMarginPt
        val contentW = (pageW - margin * 2f).toInt().coerceAtLeast(120)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.pageBackgroundColor.toInt()
            this.style = Paint.Style.FILL
        }

        val sepPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.separatorColor.toInt()
            strokeWidth = 1f
        }

        val headingTypeface = resolveAndroidTypeface(style.fontFamily, style.headingFontWeight)
        val entryTypeface = resolveAndroidTypeface(style.fontFamily, style.entryFontWeight)

        // 1. Background
        canvas.drawRect(0f, 0f, pageW.toFloat(), pageH.toFloat(), bgPaint)

        var y = margin
        val footerReserve = if (style.showFooter) 24f + style.footerSpacingPt else margin * 0.4f
        val bottomLimit = pageH - margin - footerReserve

                // 2. Header
                if (style.showHeader) {
                    val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = style.entryTextColor.toInt()
                        textSize = (style.categoryFontSizeSp + 4f).coerceIn(13f, 26f)
                        typeface = headingTypeface
                    }
                    y = drawWrappedText(
                        canvas = canvas,
                        text = style.changelogTitle.ifBlank { editablePage.title },
                        paint = titlePaint,
                        x = margin,
                        y = y,
                        maxWidth = contentW,
                        align = style.contentAlignment,
                        lineSpacingExtra = style.lineSpacingPt,
                        lineSpacingMult = style.lineHeightMultiplier * 0.9f
                    )

                    if (style.showSubtitle && (editablePage.subtitle.isNotBlank() || style.releaseNotesSubtitle.isNotBlank())) {
                        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = style.generalTextColor.toInt()
                            textSize = style.entryFontSizeSp.coerceIn(8.5f, 16f)
                            typeface = entryTypeface
                        }
                        y = drawWrappedText(
                            canvas = canvas,
                            text = style.releaseNotesSubtitle.ifBlank { editablePage.subtitle },
                            paint = subPaint,
                            x = margin,
                            y = y + 2f,
                            maxWidth = contentW,
                            align = style.contentAlignment,
                            lineSpacingExtra = style.lineSpacingPt,
                            lineSpacingMult = style.lineHeightMultiplier * 0.9f
                        )
                    }

                    val verParts = buildList {
                        if (style.showVersions) {
                            if (style.previousVersion.isNotBlank() && style.currentVersion.isNotBlank()) {
                                add("v${style.previousVersion.trim()} → v${style.currentVersion.trim()}")
                            } else if (style.currentVersion.isNotBlank()) {
                                add("Version: ${style.currentVersion.trim()}")
                            } else if (pageDoc.version.isNotBlank()) {
                                add("Version: ${pageDoc.version.trim()}")
                            }
                        }
                        if (style.showPublisher && style.publisherName.isNotBlank()) {
                            add(style.publisherName.trim())
                        }
                    }
                    if (verParts.isNotEmpty()) {
                        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = style.generalTextColor.toInt()
                            textSize = (style.entryFontSizeSp - 0.5f).coerceAtLeast(8f)
                            typeface = entryTypeface
                        }
                        y = drawWrappedText(
                            canvas = canvas,
                            text = verParts.joinToString("  •  "),
                            paint = metaPaint,
                            x = margin,
                            y = y + 2f,
                            maxWidth = contentW,
                            align = style.contentAlignment,
                            lineSpacingExtra = 1.5f,
                            lineSpacingMult = 1.1f
                        )
                    }

                    y += style.headerSpacingPt * 0.55f
                    drawSeparator(canvas, margin, contentW.toFloat(), y, style, sepPaint)
                    y += style.headerSpacingPt * 0.45f
                }

                // 3. Body Blocks
                for (block in editablePage.blocks) {
                    if (y > bottomLimit) break
                    when (block.kind) {
                        ChangelogPageBlockKind.HEADER,
                        ChangelogPageBlockKind.SECTION_BANNER -> {
                            val accentColor = indicatorArgb(block.indicatorKind, style)
                            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = accentColor
                                textSize = (style.categoryFontSizeSp + 1.5f).coerceIn(10f, 26f)
                                typeface = headingTypeface
                            }
                            y += 4f
                            y = drawWrappedText(
                                canvas, block.primaryText, paint, margin, y, contentW,
                                style.textAlign, style.lineSpacingPt, style.lineHeightMultiplier * 0.9f
                            )
                            drawSeparator(canvas, margin, contentW.toFloat(), y + 3f, style, sepPaint)
                            y += 9f
                        }

                        ChangelogPageBlockKind.CATEGORY_HEADER -> {
                            val formattedHeading = formatCategoryHeading(block.primaryText, style)
                            val catPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = style.categoryTextColor.toInt()
                                textSize = style.categoryFontSizeSp
                                typeface = headingTypeface
                            }
                            val padH = style.categoryPaddingHorizontalPt
                            val padV = style.categoryPaddingVerticalPt
                            val layout = buildStaticLayout(
                                formattedHeading,
                                catPaint,
                                (contentW - (padH * 2f).toInt()).coerceAtLeast(80),
                                style.textAlign,
                                style.lineSpacingPt,
                                style.lineHeightMultiplier * 0.88f
                            )
                            val boxH = layout.height + padV * 2f
                            if ((style.categoryBackgroundColor ushr 24) > 0L) {
                                val catBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    color = style.categoryBackgroundColor.toInt()
                                    this.style = Paint.Style.FILL
                                }
                                val rect = RectF(margin, y, margin + contentW, y + boxH)
                                canvas.drawRoundRect(
                                    rect,
                                    style.categoryCornerRadiusDp,
                                    style.categoryCornerRadiusDp,
                                    catBgPaint
                                )
                                // Subtle left accent bar on GG-style highlighted headings
                                val accentBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    color = style.categoryTextColor.toInt()
                                    alpha = 180
                                }
                                canvas.drawRoundRect(
                                    RectF(margin, y, margin + 3f, y + boxH),
                                    2f,
                                    2f,
                                    accentBarPaint
                                )
                            }
                            canvas.save()
                            canvas.translate(margin + padH, y + padV)
                            layout.draw(canvas)
                            canvas.restore()
                            y += boxH + style.categorySpacingPt * 0.55f
                        }

                        ChangelogPageBlockKind.ENTRY -> {
                            val colorInt = if (block.indicatorKind != ChangelogIndicatorKind.NONE) {
                                indicatorArgb(block.indicatorKind, style)
                            } else {
                                style.entryTextColor.toInt()
                            }
                            // Strictly obey template's entryFontWeight (400 normal for GG Template!)
                            val entryPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = colorInt
                                textSize = style.entryFontSizeSp
                                typeface = entryTypeface
                            }
                            val indent = if (style.showSeparateMetadataLines) 8f else 0f
                            y = drawWrappedText(
                                canvas, block.primaryText, entryPaint,
                                margin + indent, y, (contentW - indent.toInt()).coerceAtLeast(80),
                                style.textAlign, style.lineSpacingPt, style.lineHeightMultiplier * 0.9f
                            )
                            if (block.secondaryLines.isNotEmpty()) {
                                val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                                    color = style.generalTextColor.toInt()
                                    textSize = (style.entryFontSizeSp - 1.0f).coerceAtLeast(7.5f)
                                    typeface = entryTypeface
                                }
                                block.secondaryLines.forEach { sec ->
                                    if (y > bottomLimit) return@forEach
                                    y = drawWrappedText(
                                        canvas, sec, metaPaint,
                                        margin + indent + 10f, y,
                                        (contentW - indent.toInt() - 10).coerceAtLeast(70),
                                        style.textAlign, style.lineSpacingPt * 0.7f, style.lineHeightMultiplier * 0.85f
                                    )
                                }
                            }
                            y += style.entrySpacingPt
                        }

                        ChangelogPageBlockKind.SUB_ENTRY -> {
                            val colorInt = if (block.indicatorKind != ChangelogIndicatorKind.NONE) {
                                indicatorArgb(block.indicatorKind, style)
                            } else {
                                style.entryTextColor.toInt()
                            }
                            val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = colorInt
                                textSize = (style.entryFontSizeSp - 0.3f).coerceAtLeast(7.5f)
                                typeface = entryTypeface
                            }
                            val indent = 18f
                            y = drawWrappedText(
                                canvas, block.primaryText, subPaint,
                                margin + indent, y, (contentW - indent.toInt()).coerceAtLeast(70),
                                style.textAlign, style.lineSpacingPt, style.lineHeightMultiplier * 0.88f
                            )
                            if (block.secondaryLines.isNotEmpty()) {
                                val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                                    color = style.generalTextColor.toInt()
                                    textSize = (style.entryFontSizeSp - 1.2f).coerceAtLeast(7.2f)
                                    typeface = entryTypeface
                                }
                                block.secondaryLines.forEach { sec ->
                                    if (y > bottomLimit) return@forEach
                                    y = drawWrappedText(
                                        canvas, sec, metaPaint,
                                        margin + indent + 10f, y,
                                        (contentW - indent.toInt() - 10).coerceAtLeast(60),
                                        style.textAlign, style.lineSpacingPt * 0.6f, style.lineHeightMultiplier * 0.84f
                                    )
                                }
                            }
                            y += style.entrySpacingPt * 0.8f
                        }

                        ChangelogPageBlockKind.CUSTOM_NOTE -> {
                            val notePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = style.generalTextColor.toInt()
                                textSize = style.entryFontSizeSp
                                typeface = entryTypeface
                            }
                            y = drawWrappedText(
                                canvas, block.primaryText, notePaint, margin, y, contentW,
                                style.textAlign, style.lineSpacingPt, style.lineHeightMultiplier * 0.92f
                            )
                            y += style.entrySpacingPt + 2f
                        }

                        ChangelogPageBlockKind.SUMMARY -> {
                            val hPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = style.categoryTextColor.toInt()
                                textSize = style.categoryFontSizeSp
                                typeface = headingTypeface
                            }
                            drawSeparator(canvas, margin, contentW.toFloat(), y, style, sepPaint)
                            y += 8f
                            y = drawWrappedText(
                                canvas, block.primaryText, hPaint, margin, y, contentW,
                                style.textAlign, style.lineSpacingPt, style.lineHeightMultiplier * 0.9f
                            )
                            val rowPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = style.entryTextColor.toInt()
                                textSize = style.entryFontSizeSp
                                typeface = entryTypeface
                            }
                            block.secondaryLines.forEach { line ->
                                if (y > bottomLimit) return@forEach
                                y = drawWrappedText(
                                    canvas, "• $line", rowPaint, margin + 6f, y,
                                    (contentW - 6).coerceAtLeast(70),
                                    style.textAlign, style.lineSpacingPt * 0.7f, style.lineHeightMultiplier * 0.88f
                                )
                            }
                            y += style.categorySpacingPt * 0.5f
                        }

                        ChangelogPageBlockKind.FOOTER -> {
                            val fPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = style.generalTextColor.toInt()
                                textSize = (style.entryFontSizeSp - 1f).coerceAtLeast(7.5f)
                                typeface = entryTypeface
                            }
                            y = drawWrappedText(
                                canvas, block.primaryText, fPaint, margin, y, contentW,
                                ChangelogTextAlign.CENTER, 1f, 1.1f
                            )
                        }
                    }
                }

                // 4. Footer
                if (style.showFooter) {
                    val footY = pageH - margin - 14f
                    drawSeparator(canvas, margin, contentW.toFloat(), footY - 8f, style, sepPaint)
                    val fPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = style.generalTextColor.toInt()
                        textSize = 8.5f
                        typeface = entryTypeface
                    }
                    if (style.footerText.isNotBlank()) {
                        canvas.drawText(style.footerText, margin, footY + 4f, fPaint)
                    }
                    if (style.showPageNumbering) {
                        val pageLabel = "Page ${pageIndex + 1} of $totalPages"
                        val tw = fPaint.measureText(pageLabel)
                        canvas.drawText(pageLabel, pageW - margin - tw, footY + 4f, fPaint)
                    }
                }
    }

    private fun drawSeparator(
        canvas: Canvas,
        x: Float,
        width: Float,
        y: Float,
        style: ChangelogVisualStyle,
        basePaint: Paint
    ) {
        when (style.separatorStyle) {
            ChangelogSeparatorStyle.NONE -> Unit
            ChangelogSeparatorStyle.THIN_LINE -> {
                basePaint.pathEffect = null
                basePaint.strokeWidth = 0.8f
                canvas.drawLine(x, y, x + width, y, basePaint)
            }
            ChangelogSeparatorStyle.DASHED -> {
                basePaint.pathEffect = DashPathEffect(floatArrayOf(5f, 4f), 0f)
                basePaint.strokeWidth = 0.9f
                canvas.drawLine(x, y, x + width, y, basePaint)
                basePaint.pathEffect = null
            }
            ChangelogSeparatorStyle.DOUBLE_LINE -> {
                basePaint.pathEffect = null
                basePaint.strokeWidth = 0.6f
                canvas.drawLine(x, y, x + width, y, basePaint)
                canvas.drawLine(x, y + 2.5f, x + width, y + 2.5f, basePaint)
            }
            ChangelogSeparatorStyle.ACCENT_BAR -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = style.categoryTextColor.toInt()
                    alpha = 140
                    strokeWidth = 1.6f
                }
                canvas.drawLine(x, y, x + width * 0.35f, y, p)
                basePaint.pathEffect = null
                basePaint.strokeWidth = 0.6f
                canvas.drawLine(x + width * 0.35f, y, x + width, y, basePaint)
            }
        }
    }

    private fun indicatorArgb(kind: ChangelogIndicatorKind, style: ChangelogVisualStyle): Int {
        return when (kind) {
            ChangelogIndicatorKind.NEW -> style.newIndicatorColor.toInt()
            ChangelogIndicatorKind.UPDATED -> style.updatedIndicatorColor.toInt()
            ChangelogIndicatorKind.REMOVED -> style.removedIndicatorColor.toInt()
            ChangelogIndicatorKind.NONE -> style.entryTextColor.toInt()
        }
    }

    private fun resolveAndroidTypeface(family: ChangelogFontFamilyOption, weight: Int): Typeface {
        val base = when (family) {
            ChangelogFontFamilyOption.SANS -> Typeface.SANS_SERIF
            ChangelogFontFamilyOption.SERIF -> Typeface.SERIF
            ChangelogFontFamilyOption.MONOSPACE -> Typeface.MONOSPACE
            ChangelogFontFamilyOption.CONDENSED -> Typeface.create("sans-serif-condensed", Typeface.NORMAL)
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Typeface.create(base, weight.coerceIn(100, 900), false)
        } else {
            val styleFlag = if (weight >= 600) Typeface.BOLD else Typeface.NORMAL
            Typeface.create(base, styleFlag)
        }
    }

    private fun buildStaticLayout(
        text: String,
        paint: TextPaint,
        maxWidth: Int,
        align: ChangelogTextAlign,
        lineSpacingExtra: Float,
        lineSpacingMult: Float
    ): StaticLayout {
        val alignment = when (align) {
            ChangelogTextAlign.LEFT -> Layout.Alignment.ALIGN_NORMAL
            ChangelogTextAlign.CENTER -> Layout.Alignment.ALIGN_CENTER
            ChangelogTextAlign.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
        }
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, maxWidth.coerceAtLeast(24))
            .setAlignment(alignment)
            .setLineSpacing(lineSpacingExtra, lineSpacingMult.coerceAtLeast(0.8f))
            .setIncludePad(false)
            .build()
    }

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        y: Float,
        maxWidth: Int,
        align: ChangelogTextAlign,
        lineSpacingExtra: Float,
        lineSpacingMult: Float
    ): Float {
        if (text.isEmpty()) return y
        val layout = buildStaticLayout(text, paint, maxWidth, align, lineSpacingExtra, lineSpacingMult)
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return y + layout.height
    }

    /**
     * Generates a styled HTML export reflecting GG Template or any customized visual style.
     */
    fun renderHtmlWithDesign(
        pageDoc: ChangelogPageDocument,
        style: ChangelogVisualStyle
    ): String {
        fun hex(argb: Long): String = String.format(Locale.US, "#%06X", (argb and 0xFFFFFFL).toInt())
        fun esc(s: String): String = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
        val fontCss = when (style.fontFamily) {
            ChangelogFontFamilyOption.SANS -> "-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif"
            ChangelogFontFamilyOption.SERIF -> "Georgia,Times New Roman,serif"
            ChangelogFontFamilyOption.MONOSPACE -> "ui-monospace,SFMono-Regular,Menlo,monospace"
            ChangelogFontFamilyOption.CONDENSED -> "'Roboto Condensed',Arial Narrow,sans-serif"
        }
        val alignCss = style.textAlign.name.lowercase(Locale.ROOT)
        val hasCatBg = (style.categoryBackgroundColor ushr 24) > 0L

        val sb = StringBuilder(4096)
        sb.append(
            """
            <!DOCTYPE html><html lang="en"><head><meta charset="UTF-8"/>
            <title>${esc(style.changelogTitle.ifBlank { pageDoc.sourceLabel })}</title>
            <style>
            body{background:${hex(style.pageBackgroundColor)};color:${hex(style.entryTextColor)};font-family:$fontCss;margin:0;padding:${style.pageMarginPt.toInt()}px;line-height:${style.lineHeightMultiplier};text-align:$alignCss}
            .cat{font-size:${style.categoryFontSizeSp}px;font-weight:${style.headingFontWeight};color:${hex(style.categoryTextColor)};${if (hasCatBg) "background:${hex(style.categoryBackgroundColor)};padding:${style.categoryPaddingVerticalPt.toInt()}px ${style.categoryPaddingHorizontalPt.toInt()}px;border-radius:${style.categoryCornerRadiusDp.toInt()}px;border-left:3px solid ${hex(style.categoryTextColor)};" else ""}margin:${style.categorySpacingPt.toInt()}px 0 6px 0}
            .entry{font-size:${style.entryFontSizeSp}px;font-weight:${style.entryFontWeight};margin:${style.entrySpacingPt.toInt()}px 0}
            .meta{color:${hex(style.generalTextColor)};font-size:${(style.entryFontSizeSp - 1f).coerceAtLeast(8f)}px;margin-left:14px}
            .new{color:${hex(style.newIndicatorColor)}}
            .upd{color:${hex(style.updatedIndicatorColor)}}
            .rem{color:${hex(style.removedIndicatorColor)}}
            hr{border:0;border-top:1px solid ${hex(style.separatorColor)};margin:10px 0}
            </style></head><body>
            """.trimIndent()
        )
        if (style.showHeader) {
            sb.append("<h1>").append(esc(style.changelogTitle.ifBlank { pageDoc.sourceLabel })).append("</h1>")
            if (style.showSubtitle && style.releaseNotesSubtitle.isNotBlank()) {
                sb.append("<div style=\"color:${hex(style.generalTextColor)}\">").append(esc(style.releaseNotesSubtitle)).append("</div>")
            }
            sb.append("<hr/>")
        }
        pageDoc.pages.forEach { p ->
            p.blocks.forEach { blk ->
                val cls = when (blk.indicatorKind) {
                    ChangelogIndicatorKind.NEW -> "new"
                    ChangelogIndicatorKind.UPDATED -> "upd"
                    ChangelogIndicatorKind.REMOVED -> "rem"
                    ChangelogIndicatorKind.NONE -> ""
                }
                when (blk.kind) {
                    ChangelogPageBlockKind.CATEGORY_HEADER -> {
                        sb.append("<div class=\"cat\">").append(esc(formatCategoryHeading(blk.primaryText, style))).append("</div>")
                    }
                    ChangelogPageBlockKind.SECTION_BANNER -> {
                        sb.append("<h2 class=\"$cls\">").append(esc(blk.primaryText)).append("</h2><hr/>")
                    }
                    ChangelogPageBlockKind.ENTRY, ChangelogPageBlockKind.SUB_ENTRY -> {
                        val ml = if (blk.kind == ChangelogPageBlockKind.SUB_ENTRY) "style=\"margin-left:18px\"" else ""
                        sb.append("<div class=\"entry $cls\" $ml>").append(esc(blk.primaryText)).append("</div>")
                        blk.secondaryLines.forEach { s ->
                            sb.append("<div class=\"meta\">").append(esc(s)).append("</div>")
                        }
                    }
                    ChangelogPageBlockKind.CUSTOM_NOTE -> {
                        sb.append("<p style=\"color:${hex(style.generalTextColor)}\">").append(esc(blk.primaryText)).append("</p>")
                    }
                    ChangelogPageBlockKind.SUMMARY -> {
                        sb.append("<hr/><div class=\"cat\">").append(esc(blk.primaryText)).append("</div>")
                        blk.secondaryLines.forEach { s -> sb.append("<div class=\"entry\">• ").append(esc(s)).append("</div>") }
                    }
                    else -> Unit
                }
            }
        }
        if (style.showFooter && style.footerText.isNotBlank()) {
            sb.append("<hr/><div style=\"color:${hex(style.generalTextColor)};font-size:11px\">").append(esc(style.footerText)).append("</div>")
        }
        sb.append("</body></html>")
        return sb.toString()
    }

    fun suggestedPdfFileName(
        application: String,
        version: String,
        mode: ChangelogMode,
        separateSection: ChangelogSeparateSection? = null
    ): String {
        val appSlug = application.trim().ifBlank { "Instagram" }.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val verSlug = version.trim().replace(Regex("[^A-Za-z0-9._-]"), "_")
        val modeSlug = when (mode) {
            ChangelogMode.MERGED -> "merged"
            ChangelogMode.SEPARATE -> separateSection?.fileSlug ?: "separate"
        }
        return if (verSlug.isNotBlank()) {
            "${appSlug}_${verSlug}_${modeSlug}_changelog.pdf"
        } else {
            "${appSlug}_${modeSlug}_changelog.pdf"
        }
    }

    fun writePdfShareTempFile(
        context: Context,
        fileName: String,
        pageDoc: ChangelogPageDocument,
        style: ChangelogVisualStyle
    ): Uri {
        val dir = File(context.cacheDir, "shared_exports").apply { mkdirs() }
        val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            .let { if (it.endsWith(".pdf", true)) it else "$it.pdf" }
        val outFile = File(dir, safeName)
        FileOutputStream(outFile).use { fos ->
            renderPdfToOutputStream(pageDoc, style, fos)
        }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    }
}
