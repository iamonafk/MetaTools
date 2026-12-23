package com.example.ui.components.changelog

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ChangelogPdfEngine
import com.example.model.ChangelogDesignTemplate
import com.example.model.ChangelogDocument
import com.example.model.ChangelogEditablePage
import com.example.model.ChangelogFontFamilyOption
import com.example.model.ChangelogIndicatorKind
import com.example.model.ChangelogMode
import com.example.model.ChangelogPageBlock
import com.example.model.ChangelogPageBlockKind
import com.example.model.ChangelogSeparateSection
import com.example.model.ChangelogSeparatorStyle
import com.example.model.ChangelogTemplateConfig
import com.example.model.ChangelogTextAlign
import com.example.model.ChangelogVisualStyle
import com.example.ui.theme.LocalMetaTheme

fun resolveComposeFontFamily(option: ChangelogFontFamilyOption): FontFamily {
    return when (option) {
        ChangelogFontFamilyOption.SANS -> FontFamily.SansSerif
        ChangelogFontFamilyOption.SERIF -> FontFamily.Serif
        ChangelogFontFamilyOption.MONOSPACE -> FontFamily.Monospace
        ChangelogFontFamilyOption.CONDENSED -> FontFamily.SansSerif
    }
}

fun resolveComposeTextAlign(align: ChangelogTextAlign): TextAlign {
    return when (align) {
        ChangelogTextAlign.LEFT -> TextAlign.Start
        ChangelogTextAlign.CENTER -> TextAlign.Center
        ChangelogTextAlign.RIGHT -> TextAlign.End
    }
}

fun resolveComposeWeight(weight: Int): FontWeight {
    return when {
        weight >= 800 -> FontWeight.ExtraBold
        weight >= 700 -> FontWeight.Bold
        weight >= 600 -> FontWeight.SemiBold
        weight >= 500 -> FontWeight.Medium
        else -> FontWeight.Normal
    }
}

/**
 * Clean control strip inside Changelogs section providing:
 * - Design Template selector (Template 1, GG Template / T2, plus any future registered templates)
 * - Dual Changelog Mode selector (Separate Changelogs vs Merged Changelogs)
 * - Separate Section selector (New / Updated / Removed) when in Separate mode
 * - Quick actions: Customize Template, Preview & Edit Pages, Export PDF
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChangelogDesignControlBar(
    availableTemplates: List<ChangelogDesignTemplate>,
    activeTemplateId: String,
    mode: ChangelogMode,
    separateSection: ChangelogSeparateSection,
    onSelectTemplate: (String) -> Unit,
    onSelectMode: (ChangelogMode) -> Unit,
    onSelectSeparateSection: (ChangelogSeparateSection) -> Unit,
    onOpenCustomizeTemplate: () -> Unit,
    onOpenPageEditor: () -> Unit,
    onExportPdfDirect: () -> Unit
) {
    val theme = LocalMetaTheme.current
    val activeTpl = availableTemplates.firstOrNull { it.id == activeTemplateId } ?: availableTemplates.firstOrNull()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(theme.cardRadius))
            .background(theme.cardContainerColor())
            .border(theme.cardBorderWidth, theme.accentBorder, RoundedCornerShape(theme.cardRadius))
            .padding(12.dp)
            .testTag("changelog_design_control_bar"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "CHANGELOG DESIGN, MODE & PDF",
                    color = theme.accent,
                    fontFamily = theme.fontHeading,
                    fontSize = theme.scaledSp(11.5f),
                    fontWeight = FontWeight.Bold
                )
                if (activeTpl != null) {
                    Text(
                        text = activeTpl.description,
                        color = theme.textSecondary,
                        fontSize = theme.scaledSp(10.5f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Design Template Chips (scales automatically with future templates!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Design:",
                color = theme.textTertiary,
                fontSize = theme.scaledSp(11f),
                fontWeight = FontWeight.SemiBold
            )
            availableTemplates.forEach { tpl ->
                val selected = tpl.id == activeTemplateId
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 38.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) theme.accentContainer else theme.inputBackground)
                        .border(1.dp, if (selected) theme.accent else theme.border, RoundedCornerShape(8.dp))
                        .clickable { onSelectTemplate(tpl.id) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                        .testTag("changelog_design_template_${tpl.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tpl.shortLabel,
                        color = if (selected) theme.accent else theme.textSecondary,
                        fontSize = theme.scaledSp(11.5f),
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }

        // Dual Mode Selector (Separate Changelogs vs Merged Changelogs)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Mode:",
                color = theme.textTertiary,
                fontSize = theme.scaledSp(11f),
                fontWeight = FontWeight.SemiBold
            )
            ChangelogMode.entries.forEach { m ->
                val selected = mode == m
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 38.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) theme.infoContainer else theme.inputBackground)
                        .border(1.dp, if (selected) theme.infoColor else theme.border, RoundedCornerShape(8.dp))
                        .clickable { onSelectMode(m) }
                        .padding(horizontal = 11.dp, vertical = 7.dp)
                        .testTag("changelog_mode_${m.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = m.label,
                        color = if (selected) theme.infoColor else theme.textSecondary,
                        fontSize = theme.scaledSp(11.5f),
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }

        // Section selector shown when Separate Changelogs mode is active
        if (mode == ChangelogMode.SEPARATE) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Section:",
                    color = theme.textTertiary,
                    fontSize = theme.scaledSp(11f),
                    fontWeight = FontWeight.SemiBold
                )
                ChangelogSeparateSection.entries.forEach { sec ->
                    val selected = separateSection == sec
                    val accentColor = when (sec) {
                        ChangelogSeparateSection.NEW -> theme.successColor
                        ChangelogSeparateSection.UPDATED -> theme.updatedColor
                        ChangelogSeparateSection.REMOVED -> theme.errorColor
                    }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 36.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (selected) accentColor.copy(alpha = 0.16f) else theme.inputBackground)
                            .border(1.dp, if (selected) accentColor else theme.border, RoundedCornerShape(6.dp))
                            .clickable { onSelectSeparateSection(sec) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("changelog_separate_section_${sec.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = sec.label,
                            color = if (selected) accentColor else theme.textSecondary,
                            fontSize = theme.scaledSp(11f),
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }

        // Primary Actions: Customize Template | Preview & Edit Pages | Export PDF
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onOpenCustomizeTemplate,
                shape = RoundedCornerShape(theme.buttonRadius),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("button_customize_changelog_template")
            ) {
                Icon(Icons.Default.Palette, contentDescription = null, tint = theme.accent, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Customize Template", color = theme.accent, fontSize = theme.scaledSp(11.5f), fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
                onClick = onOpenPageEditor,
                shape = RoundedCornerShape(theme.buttonRadius),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("button_open_pdf_page_editor")
            ) {
                Icon(Icons.Default.EditNote, contentDescription = null, tint = theme.infoColor, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Preview & Edit Pages", color = theme.infoColor, fontSize = theme.scaledSp(11.5f), fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
                onClick = onExportPdfDirect,
                shape = RoundedCornerShape(theme.buttonRadius),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("button_export_changelog_pdf")
            ) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = theme.errorColor, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Export PDF", color = theme.errorColor, fontSize = theme.scaledSp(11.5f), fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * WYSIWYG Compose renderer for a single [ChangelogEditablePage] matching the
 * native Android PdfDocument output (colors, typography, weights, spacing,
 * headers, footers, separators, and GG Template's purple uppercase category headings).
 */
@Composable
fun ChangelogRenderedPageSheet(
    page: ChangelogEditablePage,
    totalPages: Int,
    style: ChangelogVisualStyle,
    versionFallback: String = "",
    modifier: Modifier = Modifier,
    enforceAspectRatio: Boolean = true,
    onBlockClick: ((ChangelogPageBlock) -> Unit)? = null
) {
    val pageBg = Color(style.pageBackgroundColor)
    val catBg = Color(style.categoryBackgroundColor)
    val catText = Color(style.categoryTextColor)
    val entryText = Color(style.entryTextColor)
    val generalText = Color(style.generalTextColor)
    val sepColor = Color(style.separatorColor)
    val fontFamily = resolveComposeFontFamily(style.fontFamily)
    val textAlign = resolveComposeTextAlign(style.textAlign)
    val contentAlign = resolveComposeTextAlign(style.contentAlignment)
    val headingWeight = resolveComposeWeight(style.headingFontWeight)
    val entryWeight = resolveComposeWeight(style.entryFontWeight)

    val aspect = style.pageSize.widthPt.toFloat() / style.pageSize.heightPt.toFloat()
    val scale = 0.72f // Comfortable reading proportion inside phone viewport

    val containerModifier = modifier
        .fillMaxWidth()
        .then(if (enforceAspectRatio) Modifier.aspectRatio(aspect, matchHeightConstraintsFirst = false) else Modifier)
        .clip(RoundedCornerShape(6.dp))
        .background(pageBg)
        .border(1.dp, sepColor.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
        .padding((style.pageMarginPt * 0.45f).dp)

    Column(
        modifier = containerModifier,
        verticalArrangement = Arrangement.spacedBy((style.lineSpacingPt * 0.9f).dp)
    ) {
        // Header
        if (style.showHeader) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = style.changelogTitle.ifBlank { page.title },
                    color = entryText,
                    fontFamily = fontFamily,
                    fontWeight = headingWeight,
                    fontSize = ((style.categoryFontSizeSp + 3f) * scale).sp,
                    textAlign = contentAlign,
                    modifier = Modifier.fillMaxWidth()
                )
                if (style.showSubtitle && (style.releaseNotesSubtitle.isNotBlank() || page.subtitle.isNotBlank())) {
                    Text(
                        text = style.releaseNotesSubtitle.ifBlank { page.subtitle },
                        color = generalText,
                        fontFamily = fontFamily,
                        fontWeight = entryWeight,
                        fontSize = (style.entryFontSizeSp * scale).sp,
                        textAlign = contentAlign,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                val metaParts = buildList {
                    if (style.showVersions) {
                        if (style.previousVersion.isNotBlank() && style.currentVersion.isNotBlank()) {
                            add("v${style.previousVersion.trim()} → v${style.currentVersion.trim()}")
                        } else if (style.currentVersion.isNotBlank()) {
                            add("Version: ${style.currentVersion.trim()}")
                        } else if (versionFallback.isNotBlank()) {
                            add("Version: ${versionFallback.trim()}")
                        }
                    }
                    if (style.showPublisher && style.publisherName.isNotBlank()) {
                        add(style.publisherName.trim())
                    }
                }
                if (metaParts.isNotEmpty()) {
                    Text(
                        text = metaParts.joinToString("  •  "),
                        color = generalText,
                        fontFamily = fontFamily,
                        fontWeight = entryWeight,
                        fontSize = ((style.entryFontSizeSp - 0.8f).coerceAtLeast(7f) * scale).sp,
                        textAlign = contentAlign,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(modifier = Modifier.height((style.headerSpacingPt * 0.28f).dp))
                StyledSeparatorLine(style.separatorStyle, sepColor, catText)
                Spacer(modifier = Modifier.height((style.headerSpacingPt * 0.22f).dp))
            }
        }

        // Blocks
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (enforceAspectRatio) Modifier.weight(1f) else Modifier),
            verticalArrangement = Arrangement.spacedBy((style.entrySpacingPt * 0.6f).dp)
        ) {
            page.blocks.forEach { blk ->
                val indicatorColor = when (blk.indicatorKind) {
                    ChangelogIndicatorKind.NEW -> Color(style.newIndicatorColor)
                    ChangelogIndicatorKind.UPDATED -> Color(style.updatedIndicatorColor)
                    ChangelogIndicatorKind.REMOVED -> Color(style.removedIndicatorColor)
                    ChangelogIndicatorKind.NONE -> entryText
                }
                val blockMod = Modifier
                    .fillMaxWidth()
                    .then(if (onBlockClick != null) Modifier.clickable { onBlockClick(blk) } else Modifier)

                when (blk.kind) {
                    ChangelogPageBlockKind.HEADER,
                    ChangelogPageBlockKind.SECTION_BANNER -> {
                        Column(modifier = blockMod.padding(top = 4.dp)) {
                            Text(
                                text = blk.primaryText,
                                color = indicatorColor,
                                fontFamily = fontFamily,
                                fontWeight = headingWeight,
                                fontSize = ((style.categoryFontSizeSp + 1f) * scale).sp,
                                textAlign = textAlign,
                                modifier = Modifier.fillMaxWidth()
                            )
                            StyledSeparatorLine(style.separatorStyle, sepColor, catText)
                        }
                    }

                    ChangelogPageBlockKind.CATEGORY_HEADER -> {
                        val hasBg = (style.categoryBackgroundColor ushr 24) > 0L
                        val heading = ChangelogPdfEngine.formatCategoryHeading(blk.primaryText, style)
                        Row(
                            modifier = blockMod
                                .padding(top = (style.categorySpacingPt * 0.35f).dp)
                                .then(
                                    if (hasBg) {
                                        Modifier
                                            .clip(RoundedCornerShape(style.categoryCornerRadiusDp.dp))
                                            .background(catBg)
                                            .border(
                                                width = 1.dp,
                                                color = catText.copy(alpha = 0.25f),
                                                shape = RoundedCornerShape(style.categoryCornerRadiusDp.dp)
                                            )
                                    } else Modifier
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (hasBg) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(22.dp)
                                        .background(catText.copy(alpha = 0.85f))
                                )
                            }
                            Text(
                                text = heading,
                                color = catText,
                                fontFamily = fontFamily,
                                fontWeight = headingWeight,
                                fontSize = (style.categoryFontSizeSp * scale).sp,
                                textAlign = textAlign,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(
                                        horizontal = (style.categoryPaddingHorizontalPt * 0.7f).dp,
                                        vertical = (style.categoryPaddingVerticalPt * 0.6f).dp
                                    )
                            )
                        }
                    }

                    ChangelogPageBlockKind.ENTRY -> {
                        Column(
                            modifier = blockMod.padding(start = if (style.showSeparateMetadataLines) 6.dp else 0.dp),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Text(
                                text = blk.primaryText,
                                color = if (blk.indicatorKind != ChangelogIndicatorKind.NONE) indicatorColor else entryText,
                                fontFamily = fontFamily,
                                fontWeight = entryWeight, // Strictly normal weight for GG Template!
                                fontSize = (style.entryFontSizeSp * scale).sp,
                                lineHeight = (style.entryFontSizeSp * style.lineHeightMultiplier * scale).sp,
                                textAlign = textAlign,
                                modifier = Modifier.fillMaxWidth()
                            )
                            blk.secondaryLines.forEach { sec ->
                                Text(
                                    text = sec,
                                    color = generalText,
                                    fontFamily = fontFamily,
                                    fontWeight = FontWeight.Normal,
                                    fontSize = ((style.entryFontSizeSp - 1f).coerceAtLeast(7f) * scale).sp,
                                    textAlign = textAlign,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 8.dp)
                                )
                            }
                        }
                    }

                    ChangelogPageBlockKind.SUB_ENTRY -> {
                        Column(
                            modifier = blockMod.padding(start = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Text(
                                text = blk.primaryText,
                                color = if (blk.indicatorKind != ChangelogIndicatorKind.NONE) indicatorColor else entryText,
                                fontFamily = fontFamily,
                                fontWeight = entryWeight,
                                fontSize = ((style.entryFontSizeSp - 0.3f).coerceAtLeast(7f) * scale).sp,
                                textAlign = textAlign,
                                modifier = Modifier.fillMaxWidth()
                            )
                            blk.secondaryLines.forEach { sec ->
                                Text(
                                    text = sec,
                                    color = generalText,
                                    fontFamily = fontFamily,
                                    fontWeight = FontWeight.Normal,
                                    fontSize = ((style.entryFontSizeSp - 1.2f).coerceAtLeast(6.8f) * scale).sp,
                                    textAlign = textAlign,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 8.dp)
                                )
                            }
                        }
                    }

                    ChangelogPageBlockKind.CUSTOM_NOTE -> {
                        Text(
                            text = blk.primaryText,
                            color = generalText,
                            fontFamily = fontFamily,
                            fontWeight = entryWeight,
                            fontSize = (style.entryFontSizeSp * scale).sp,
                            textAlign = textAlign,
                            modifier = blockMod
                        )
                    }

                    ChangelogPageBlockKind.SUMMARY -> {
                        Column(modifier = blockMod.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            StyledSeparatorLine(style.separatorStyle, sepColor, catText)
                            Text(
                                text = blk.primaryText,
                                color = catText,
                                fontFamily = fontFamily,
                                fontWeight = headingWeight,
                                fontSize = (style.categoryFontSizeSp * scale).sp
                            )
                            blk.secondaryLines.forEach { s ->
                                Text(
                                    text = "• $s",
                                    color = entryText,
                                    fontFamily = fontFamily,
                                    fontWeight = entryWeight,
                                    fontSize = (style.entryFontSizeSp * scale).sp
                                )
                            }
                        }
                    }

                    ChangelogPageBlockKind.FOOTER -> {
                        Text(
                            text = blk.primaryText,
                            color = generalText,
                            fontFamily = fontFamily,
                            fontSize = ((style.entryFontSizeSp - 1f).coerceAtLeast(7f) * scale).sp,
                            textAlign = TextAlign.Center,
                            modifier = blockMod
                        )
                    }
                }
            }
        }

        // Footer
        if (style.showFooter) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                StyledSeparatorLine(style.separatorStyle, sepColor, catText)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = style.footerText,
                        color = generalText,
                        fontFamily = fontFamily,
                        fontSize = (8.5f * scale + 1.5f).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (style.showPageNumbering) {
                        Text(
                            text = "Page ${page.pageNumber} of $totalPages",
                            color = generalText,
                            fontFamily = fontFamily,
                            fontSize = (8.5f * scale + 1.5f).sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StyledSeparatorLine(
    separatorStyle: ChangelogSeparatorStyle,
    separatorColor: Color,
    accentColor: Color
) {
    when (separatorStyle) {
        ChangelogSeparatorStyle.NONE -> Unit
        ChangelogSeparatorStyle.THIN_LINE -> HorizontalDivider(color = separatorColor, thickness = 1.dp)
        ChangelogSeparatorStyle.DASHED -> HorizontalDivider(color = separatorColor.copy(alpha = 0.75f), thickness = 1.dp)
        ChangelogSeparatorStyle.DOUBLE_LINE -> {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                HorizontalDivider(color = separatorColor, thickness = 0.7.dp)
                HorizontalDivider(color = separatorColor, thickness = 0.7.dp)
            }
        }
        ChangelogSeparatorStyle.ACCENT_BAR -> {
            Row(modifier = Modifier.fillMaxWidth()) {
                Box(modifier = Modifier.weight(0.35f).height(1.8.dp).background(accentColor.copy(alpha = 0.65f)))
                Box(modifier = Modifier.weight(0.65f).height(1.dp).align(Alignment.CenterVertically).background(separatorColor))
            }
        }
    }
}

/**
 * Compact inline preview card rendered in Changelogs tab when GG Template (or a customized style)
 * is selected — displays the exact first page of the current mode (Separate or Merged) while
 * keeping Template 1's existing structured preview completely untouched when unmodified!
 */
@Composable
fun StyledChangelogInlinePreview(
    document: ChangelogDocument,
    templateConfig: ChangelogTemplateConfig,
    designTemplate: ChangelogDesignTemplate,
    style: ChangelogVisualStyle,
    mode: ChangelogMode,
    separateSection: ChangelogSeparateSection,
    onOpenFullPageEditor: () -> Unit
) {
    val theme = LocalMetaTheme.current
    val paged = androidx.compose.runtime.remember(document, templateConfig, designTemplate, style, mode, separateSection) {
        ChangelogPdfEngine.buildPagedDocument(
            doc = document,
            templateConfig = templateConfig,
            designTemplate = designTemplate,
            style = style,
            mode = mode,
            separateSection = separateSection
        )
    }
    val firstPage = paged.pages.firstOrNull() ?: return

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${designTemplate.name} Preview (${mode.shortLabel} • ${paged.pages.size} page${if (paged.pages.size == 1) "" else "s"})",
                color = theme.accent,
                fontFamily = theme.fontHeading,
                fontSize = theme.scaledSp(12f),
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Tap to edit pages →",
                color = theme.infoColor,
                fontSize = theme.scaledSp(11f),
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clickable(onClick = onOpenFullPageEditor)
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }

        ChangelogRenderedPageSheet(
            page = firstPage,
            totalPages = paged.pages.size,
            style = style,
            versionFallback = document.version,
            enforceAspectRatio = false,
            modifier = Modifier.clickable(onClick = onOpenFullPageEditor)
        )
    }
}
