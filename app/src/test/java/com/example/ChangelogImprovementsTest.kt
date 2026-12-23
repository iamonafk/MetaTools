package com.example

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.test.core.app.ApplicationProvider
import com.example.data.ChangelogDesignStorage
import com.example.data.ChangelogPdfEngine
import com.example.data.MappingChangelogEngine
import com.example.model.ChangelogDesignRegistry
import com.example.model.ChangelogDesignTemplate
import com.example.model.ChangelogDocument
import com.example.model.ChangelogExportFormat
import com.example.model.ChangelogFontFamilyOption
import com.example.model.ChangelogIndicatorKind
import com.example.model.ChangelogMode
import com.example.model.ChangelogPageBlockKind
import com.example.model.ChangelogPageSize
import com.example.model.ChangelogSeparateSection
import com.example.model.ChangelogSeparatorStyle
import com.example.model.ChangelogSubFlagDelta
import com.example.model.ChangelogSummaryCounts
import com.example.model.ChangelogTemplateConfig
import com.example.model.ChangelogTextAlign
import com.example.model.ChangelogUniversalEntry
import com.example.model.ChangelogUpdatedParentEntry
import com.example.model.ChangelogVisualStyle
import com.example.viewmodel.ChangelogDesignViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ChangelogImprovementsTest {

    private lateinit var app: Application
    private lateinit var context: Context

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        context = app
        ChangelogDesignRegistry.clearCustomRegistered()
        // Reset persisted files for clean test isolation
        ChangelogDesignStorage.resetCustomizationToDefault(context, ChangelogDesignRegistry.template1)
        ChangelogDesignStorage.resetCustomizationToDefault(context, ChangelogDesignRegistry.ggTemplate)
        ChangelogDesignStorage.saveActiveTemplateId(context, ChangelogDesignRegistry.TEMPLATE_1_ID)
        ChangelogDesignStorage.saveActiveMode(context, ChangelogMode.MERGED)
        ChangelogDesignStorage.saveActiveSeparateSection(context, ChangelogSeparateSection.NEW)
    }

    @After
    fun tearDown() {
        ChangelogDesignRegistry.clearCustomRegistered()
    }

    private fun sampleDocument(manyEntries: Boolean = false): ChangelogDocument {
        val newCamera = if (manyEntries) {
            (1..35).map { ChangelogUniversalEntry("ig_camera_flag_$it", "100$it", "Camera") }
        } else {
            listOf(
                ChangelogUniversalEntry("ig_camera_hdr_capture", "10421", "Camera"),
                ChangelogUniversalEntry("ig_camera_night_boost", "10422", "Camera")
            )
        }
        val newDirect = listOf(
            ChangelogUniversalEntry("ig_direct_voice_notes", "20881", "Direct")
        )
        val updatedStories = listOf(
            ChangelogUpdatedParentEntry(
                universalFlagName = "ig_stories_composer_v2",
                oldCode = "30100",
                newCode = "30105",
                category = "Stories",
                addedSubFlags = listOf(
                    ChangelogSubFlagDelta("sticker_grid_enabled", newCode = "30110", isAdded = true)
                ),
                removedSubFlags = listOf(
                    ChangelogSubFlagDelta("legacy_crop_mode", oldCode = "30101", isRemoved = true)
                ),
                modifiedSubFlags = listOf(
                    ChangelogSubFlagDelta("max_duration_sec", oldCode = "15", newCode = "60", isCodeChanged = true)
                )
            )
        )
        val removedFeed = listOf(
            ChangelogUniversalEntry("ig_feed_old_carousel", "40500", "Feed")
        )
        return ChangelogDocument(
            application = "Instagram",
            version = "345.0.0.12.99",
            whatsNewByCategory = linkedMapOf(
                "Camera" to newCamera,
                "Direct" to newDirect
            ),
            updatedFlagsByCategory = linkedMapOf(
                "Stories" to updatedStories
            ),
            removedByCategory = linkedMapOf(
                "Feed" to removedFeed
            ),
            summary = ChangelogSummaryCounts(
                newFlagsCount = newCamera.size + newDirect.size,
                newSubFlagsCount = 1,
                removedFlagsCount = removedFeed.size,
                removedSubFlagsCount = 1,
                modifiedUniversalFlagsCount = 1,
                modifiedSubFlagsCount = 1,
                unchangedUniversalFlagsCount = 240,
                unchangedSubFlagsCount = 610
            )
        )
    }

    @Test
    fun exportFormats_includePdfAlongsideExistingFormats() {
        val formats = ChangelogExportFormat.entries
        assertTrue(formats.contains(ChangelogExportFormat.TXT))
        assertTrue(formats.contains(ChangelogExportFormat.JSON))
        assertTrue(formats.contains(ChangelogExportFormat.HTML))
        assertTrue(formats.contains(ChangelogExportFormat.PDF))
        assertEquals("pdf", ChangelogExportFormat.PDF.extension)
        assertEquals("application/pdf", ChangelogExportFormat.PDF.mimeType)
    }

    @Test
    fun template1Defaults_remainUnchanged() {
        val t1 = ChangelogDesignRegistry.template1
        val style = t1.defaultStyle
        assertFalse(style.uppercaseCategoryHeadings)
        assertEquals("", style.categoryPrefixSymbol)
        assertEquals(0x00000000L, style.categoryBackgroundColor)
        assertEquals(ChangelogFontFamilyOption.MONOSPACE, style.fontFamily)
        assertEquals(400, style.entryFontWeight)
        assertFalse(style.showSeparateMetadataLines)
        assertEquals("Camera", ChangelogPdfEngine.formatCategoryHeading("Camera", style))
    }

    @Test
    fun ggTemplateDefaults_haveUppercasePurpleHeadingsNormalWeightAndSeparateLines() {
        val gg = ChangelogDesignRegistry.ggTemplate
        val style = gg.defaultStyle
        assertTrue(style.uppercaseCategoryHeadings)
        assertEquals("▸ ", style.categoryPrefixSymbol)
        // Subtle purple background (alpha > 0 and blue > green)
        assertTrue((style.categoryBackgroundColor ushr 24) > 0L)
        val r = (style.categoryBackgroundColor ushr 16) and 0xFF
        val g = (style.categoryBackgroundColor ushr 8) and 0xFF
        val b = style.categoryBackgroundColor and 0xFF
        assertTrue("Expected purple-tinted category background, got R=$r G=$g B=$b", b > g && r > g)
        // Strictly normal font weight for flags/subflags
        assertEquals(400, style.entryFontWeight)
        assertTrue(style.showSeparateMetadataLines)
        assertEquals("▸ CAMERA", ChangelogPdfEngine.formatCategoryHeading("Camera", style))
        assertEquals("▸ DIRECT", ChangelogPdfEngine.formatCategoryHeading("direct", style))
        assertEquals("▸ STORIES", ChangelogPdfEngine.formatCategoryHeading("Stories", style))
        // Does not double-prefix if already prefixed
        assertEquals("▸ CAMERA", ChangelogPdfEngine.formatCategoryHeading("▸ CAMERA", style))
    }

    @Test
    fun ggTemplate_supportsBothSeparateAndMergedModes() {
        val doc = sampleDocument()
        val tplCfg = ChangelogTemplateConfig()
        val gg = ChangelogDesignRegistry.ggTemplate
        val ggStyle = gg.defaultStyle

        // MERGED mode includes NEW, UPDATED, and REMOVED together
        val merged = ChangelogPdfEngine.buildPagedDocument(
            doc = doc,
            templateConfig = tplCfg,
            designTemplate = gg,
            style = ggStyle,
            mode = ChangelogMode.MERGED
        )
        val mergedBlocks = merged.pages.flatMap { it.blocks }
        assertTrue(mergedBlocks.any { it.sectionTag == "NEW" && it.primaryText.contains("ig_camera_hdr_capture") })
        assertTrue(mergedBlocks.any { it.sectionTag == "UPDATED" && it.primaryText.contains("ig_stories_composer_v2") })
        assertTrue(mergedBlocks.any { it.sectionTag == "REMOVED" && it.primaryText.contains("ig_feed_old_carousel") })

        // Verify GG separate metadata lines appear on separate lines
        val hdrBlock = mergedBlocks.first { it.primaryText == "ig_camera_hdr_capture" }
        assertTrue(hdrBlock.secondaryLines.any { it.startsWith("ID: 10421") })
        assertTrue(hdrBlock.secondaryLines.any { it.startsWith("Index: ") })
        assertTrue(hdrBlock.secondaryLines.any { it.contains("NEW") })

        // SEPARATE mode: NEW only
        val sepNew = ChangelogPdfEngine.buildPagedDocument(
            doc = doc,
            templateConfig = tplCfg,
            designTemplate = gg,
            style = ggStyle,
            mode = ChangelogMode.SEPARATE,
            separateSection = ChangelogSeparateSection.NEW
        )
        val newBlocks = sepNew.pages.flatMap { it.blocks }
        assertTrue(newBlocks.any { it.sectionTag == "NEW" && it.primaryText.contains("ig_camera_hdr_capture") })
        assertFalse(newBlocks.any { it.sectionTag == "UPDATED" })
        assertFalse(newBlocks.any { it.sectionTag == "REMOVED" })

        // SEPARATE mode: UPDATED only
        val sepUpdated = ChangelogPdfEngine.buildPagedDocument(
            doc = doc,
            templateConfig = tplCfg,
            designTemplate = gg,
            style = ggStyle,
            mode = ChangelogMode.SEPARATE,
            separateSection = ChangelogSeparateSection.UPDATED
        )
        val updBlocks = sepUpdated.pages.flatMap { it.blocks }
        assertFalse(updBlocks.any { it.sectionTag == "NEW" })
        assertTrue(updBlocks.any { it.sectionTag == "UPDATED" && it.primaryText.contains("ig_stories_composer_v2") })
        assertFalse(updBlocks.any { it.sectionTag == "REMOVED" })

        // SEPARATE mode: REMOVED only
        val sepRemoved = ChangelogPdfEngine.buildPagedDocument(
            doc = doc,
            templateConfig = tplCfg,
            designTemplate = gg,
            style = ggStyle,
            mode = ChangelogMode.SEPARATE,
            separateSection = ChangelogSeparateSection.REMOVED
        )
        val remBlocks = sepRemoved.pages.flatMap { it.blocks }
        assertFalse(remBlocks.any { it.sectionTag == "NEW" })
        assertFalse(remBlocks.any { it.sectionTag == "UPDATED" })
        assertTrue(remBlocks.any { it.sectionTag == "REMOVED" && it.primaryText.contains("ig_feed_old_carousel") })
    }

    @Test
    fun customizationPersistence_isStrictlyIndependentPerTemplateAndSurvivesModeSwitch() {
        val t1 = ChangelogDesignRegistry.template1
        val gg = ChangelogDesignRegistry.ggTemplate

        val customT1 = t1.defaultStyle.copy(
            pageBackgroundColor = 0xFF102030,
            categoryFontSizeSp = 17f,
            entryFontSizeSp = 12f,
            changelogTitle = "Classic Custom Title",
            publisherName = "Team Classic",
            separatorStyle = ChangelogSeparatorStyle.DOUBLE_LINE,
            pageSize = ChangelogPageSize.LETTER
        )
        val customGg = gg.defaultStyle.copy(
            pageBackgroundColor = 0xFF191229,
            categoryBackgroundColor = 0xFF3A2466,
            categoryTextColor = 0xFFE9D8FD,
            footerText = "GG Custom Footer",
            textAlign = ChangelogTextAlign.CENTER,
            showPageNumbering = false
        )

        ChangelogDesignStorage.saveCustomization(context, t1.id, customT1)
        ChangelogDesignStorage.saveCustomization(context, gg.id, customGg)

        // Switching modes via ViewModel must never reset saved customizations
        val vm = ChangelogDesignViewModel(app)
        vm.selectChangelogMode(ChangelogMode.SEPARATE)
        vm.selectSeparateSection(ChangelogSeparateSection.UPDATED)
        vm.selectChangelogMode(ChangelogMode.MERGED)

        val reloadedT1 = ChangelogDesignStorage.loadCustomization(context, t1)
        val reloadedGg = ChangelogDesignStorage.loadCustomization(context, gg)

        assertEquals(0xFF102030L, reloadedT1.pageBackgroundColor)
        assertEquals(17f, reloadedT1.categoryFontSizeSp, 0.01f)
        assertEquals("Classic Custom Title", reloadedT1.changelogTitle)
        assertEquals(ChangelogPageSize.LETTER, reloadedT1.pageSize)
        assertEquals(ChangelogSeparatorStyle.DOUBLE_LINE, reloadedT1.separatorStyle)

        assertEquals(0xFF191229L, reloadedGg.pageBackgroundColor)
        assertEquals(0xFF3A2466L, reloadedGg.categoryBackgroundColor)
        assertEquals("GG Custom Footer", reloadedGg.footerText)
        assertEquals(ChangelogTextAlign.CENTER, reloadedGg.textAlign)
        assertFalse(reloadedGg.showPageNumbering)

        // Ensure values did not cross-contaminate
        assertNotEquals(reloadedT1.pageBackgroundColor, reloadedGg.pageBackgroundColor)
        assertNotEquals(reloadedT1.footerText, reloadedGg.footerText)
    }

    @Test
    fun resetCustomization_resetsOnlySelectedTemplate() {
        val t1 = ChangelogDesignRegistry.template1
        val gg = ChangelogDesignRegistry.ggTemplate

        val customT1 = t1.defaultStyle.copy(changelogTitle = "T1 Keep Me", pageMarginPt = 52f)
        val customGg = gg.defaultStyle.copy(changelogTitle = "GG Reset Me", pageMarginPt = 28f)

        ChangelogDesignStorage.saveCustomization(context, t1.id, customT1)
        ChangelogDesignStorage.saveCustomization(context, gg.id, customGg)

        val vm = ChangelogDesignViewModel(app)
        vm.resetTemplateCustomization(gg.id)

        val afterGg = vm.styleForTemplate(gg.id)
        val afterT1 = vm.styleForTemplate(t1.id)

        // GG reset to defaults
        assertEquals(gg.defaultStyle.changelogTitle, afterGg.changelogTitle)
        assertEquals(gg.defaultStyle.pageMarginPt, afterGg.pageMarginPt, 0.01f)
        assertFalse(ChangelogDesignStorage.hasSavedCustomization(context, gg.id))

        // Template 1 strictly untouched
        assertEquals("T1 Keep Me", afterT1.changelogTitle)
        assertEquals(52f, afterT1.pageMarginPt, 0.01f)
        assertTrue(ChangelogDesignStorage.hasSavedCustomization(context, t1.id))
    }

    @Test
    fun futureRegisteredTemplate_getsIndependentStorageAndPdfSupport() {
        val futureTemplate = ChangelogDesignTemplate(
            id = "tpl_minimal_3",
            name = "Minimal 3",
            shortLabel = "Minimal",
            description = "Future registered template",
            isBuiltIn = false,
            defaultStyle = ChangelogVisualStyle(
                pageBackgroundColor = 0xFFFFFFFF,
                categoryBackgroundColor = 0xFFEFEFEF,
                categoryTextColor = 0xFF111111,
                entryTextColor = 0xFF222222,
                fontFamily = ChangelogFontFamilyOption.SERIF,
                uppercaseCategoryHeadings = false,
                categoryPrefixSymbol = "• "
            )
        )
        ChangelogDesignRegistry.registerTemplate(futureTemplate)
        val vm = ChangelogDesignViewModel(app)
        vm.refreshTemplates()
        assertTrue(vm.availableDesignTemplates.value.any { it.id == "tpl_minimal_3" })

        val customFuture = futureTemplate.defaultStyle.copy(footerText = "Minimal Custom Footer")
        vm.selectDesignTemplate("tpl_minimal_3")
        vm.saveTemplateCustomization("tpl_minimal_3", customFuture, showToast = false)

        val loadedFuture = ChangelogDesignStorage.loadCustomization(context, futureTemplate)
        assertEquals("Minimal Custom Footer", loadedFuture.footerText)
        assertEquals(
            ChangelogDesignRegistry.ggTemplate.defaultStyle.footerText,
            ChangelogDesignStorage.loadCustomization(context, ChangelogDesignRegistry.ggTemplate).footerText
        )

        val paged = ChangelogPdfEngine.buildPagedDocument(
            doc = sampleDocument(),
            templateConfig = ChangelogTemplateConfig(),
            designTemplate = futureTemplate,
            style = loadedFuture,
            mode = ChangelogMode.MERGED
        )
        val style = loadedFuture
        val bitmap = Bitmap.createBitmap(style.pageSize.widthPt, style.pageSize.heightPt, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            ChangelogPdfEngine.drawPageToCanvas(
                canvas = canvas,
                pageDoc = paged,
                editablePage = paged.pages.first(),
                pageIndex = 0,
                totalPages = paged.pages.size,
                style = style
            )
            // Verify the page was actually rendered with the custom white background & content
            assertEquals(style.pageBackgroundColor.toInt(), bitmap.getPixel(0, 0))
        } finally {
            bitmap.recycle()
        }

        // Cleanup
        ChangelogDesignStorage.resetCustomizationToDefault(context, futureTemplate)
    }

    @Test
    fun pageEditor_editsOnePageWithoutAffectingOthersOrTemplateCustomization() {
        val doc = sampleDocument(manyEntries = true)
        val gg = ChangelogDesignRegistry.ggTemplate
        val savedStyle = gg.defaultStyle.copy(changelogTitle = "Saved GG Title", footerText = "Saved GG Footer")
        ChangelogDesignStorage.saveCustomization(context, gg.id, savedStyle)

        val paged = ChangelogPdfEngine.buildPagedDocument(
            doc = doc,
            templateConfig = ChangelogTemplateConfig(),
            designTemplate = gg,
            style = savedStyle,
            mode = ChangelogMode.MERGED
        )
        assertTrue("Expected multi-page document for 35+ entries, got ${paged.pages.size}", paged.pages.size >= 2)

        val originalPage2Title = paged.pages[1].title
        val originalPage2Blocks = paged.pages[1].blocks
        val targetBlock = paged.pages[0].blocks.first { it.kind == ChangelogPageBlockKind.ENTRY }

        var edited = ChangelogPdfEngine.updateBlockOnPage(
            doc = paged,
            pageNumber = 1,
            blockId = targetBlock.id,
            newPrimaryText = "custom_edited_flag_name",
            newSecondaryLines = listOf("ID: 99999", "Custom note")
        )
        edited = ChangelogPdfEngine.updateSinglePage(edited, 1) { p ->
            p.copy(title = "Edited Page 1 Title")
        }
        edited = ChangelogPdfEngine.addBlockToPage(
            doc = edited,
            pageNumber = 1,
            kind = ChangelogPageBlockKind.CUSTOM_NOTE,
            primaryText = "User added description on Page 1",
            indicatorKind = ChangelogIndicatorKind.NONE
        )

        // Page 1 modified
        assertTrue(edited.pages[0].isModified)
        assertEquals("Edited Page 1 Title", edited.pages[0].title)
        assertTrue(edited.pages[0].blocks.any { it.primaryText == "custom_edited_flag_name" })
        assertTrue(edited.pages[0].blocks.any { it.primaryText == "User added description on Page 1" })

        // Page 2 strictly untouched
        assertFalse(edited.pages[1].isModified)
        assertEquals(originalPage2Title, edited.pages[1].title)
        assertEquals(originalPage2Blocks, edited.pages[1].blocks)

        // Remove added block on page 1
        val addedBlock = edited.pages[0].blocks.first { it.primaryText == "User added description on Page 1" }
        val afterRemove = ChangelogPdfEngine.removeBlockFromPage(edited, 1, addedBlock.id)
        assertFalse(afterRemove.pages[0].blocks.any { it.id == addedBlock.id })

        // Add blank page
        val withBlank = ChangelogPdfEngine.addBlankPage(afterRemove, title = "Release Notes Extra")
        assertEquals(paged.pages.size + 1, withBlank.pages.size)
        assertEquals("Release Notes Extra", withBlank.pages.last().title)

        // ViewModel saveEditedPageDocument preserves user edits without overwriting template settings
        val vm = ChangelogDesignViewModel(app)
        vm.saveEditedPageDocument(withBlank, showToast = false)
        assertEquals(withBlank.pages.size, vm.activePageDocument.value?.pages?.size)
        assertEquals("Edited Page 1 Title", vm.activePageDocument.value?.pages?.get(0)?.title)

        // Saved template customization untouched
        val reloaded = ChangelogDesignStorage.loadCustomization(context, gg)
        assertEquals("Saved GG Title", reloaded.changelogTitle)
        assertEquals("Saved GG Footer", reloaded.footerText)
    }

    @Test
    fun pdfPageCanvasRenderer_rendersTemplate1AndGgTemplateModesCleanly() {
        val doc = sampleDocument()
        val cfg = ChangelogTemplateConfig()

        listOf(
            ChangelogDesignRegistry.template1 to ChangelogMode.MERGED,
            ChangelogDesignRegistry.ggTemplate to ChangelogMode.MERGED,
            ChangelogDesignRegistry.ggTemplate to ChangelogMode.SEPARATE
        ).forEach { (tpl, mode) ->
            val style = tpl.defaultStyle
            val paged = ChangelogPdfEngine.buildPagedDocument(
                doc = doc,
                templateConfig = cfg,
                designTemplate = tpl,
                style = style,
                mode = mode,
                separateSection = ChangelogSeparateSection.NEW
            )
            assertTrue("Expected at least one page for ${tpl.name} / $mode", paged.pages.isNotEmpty())
            val bitmap = Bitmap.createBitmap(style.pageSize.widthPt, style.pageSize.heightPt, Bitmap.Config.ARGB_8888)
            try {
                val canvas = Canvas(bitmap)
                paged.pages.forEachIndexed { idx, page ->
                    ChangelogPdfEngine.drawPageToCanvas(
                        canvas = canvas,
                        pageDoc = paged,
                        editablePage = page,
                        pageIndex = idx,
                        totalPages = paged.pages.size,
                        style = style
                    )
                }
                assertEquals(
                    "Expected background pixel color for ${tpl.name} / $mode",
                    style.pageBackgroundColor.toInt(),
                    bitmap.getPixel(0, 0)
                )
            } finally {
                bitmap.recycle()
            }
        }
    }

    @Test
    fun styledHtmlAndLegacyExports_bothWorkCorrectly() {
        val doc = sampleDocument()
        val cfg = ChangelogTemplateConfig()

        // Existing TXT, JSON, HTML exports remain intact
        val txt = MappingChangelogEngine.formatAsTxt(doc, cfg)
        val json = MappingChangelogEngine.formatAsJson(doc, cfg)
        val html = MappingChangelogEngine.formatAsHtml(doc, cfg)
        assertTrue(txt.contains("ig_camera_hdr_capture"))
        assertTrue(json.contains("ig_camera_hdr_capture"))
        assertTrue(html.contains("ig_camera_hdr_capture"))

        // Styled HTML reflects GG Template purple heading style & uppercase prefix
        val gg = ChangelogDesignRegistry.ggTemplate
        val paged = ChangelogPdfEngine.buildPagedDocument(
            doc = doc,
            templateConfig = cfg,
            designTemplate = gg,
            style = gg.defaultStyle,
            mode = ChangelogMode.MERGED
        )
        val styledHtml = ChangelogPdfEngine.renderHtmlWithDesign(paged, gg.defaultStyle)
        assertTrue(styledHtml.contains("#241B38"))
        assertTrue(styledHtml.contains("#CDB4FF"))
        assertTrue(styledHtml.contains("▸ CAMERA"))
        assertTrue(styledHtml.contains("font-weight:400"))

        // Suggested PDF filenames
        assertEquals(
            "Instagram_345.0.0.12.99_merged_changelog.pdf",
            ChangelogPdfEngine.suggestedPdfFileName("Instagram", "345.0.0.12.99", ChangelogMode.MERGED)
        )
        assertEquals(
            "Instagram_345.0.0.12.99_updated_entries_changelog.pdf",
            ChangelogPdfEngine.suggestedPdfFileName(
                "Instagram",
                "345.0.0.12.99",
                ChangelogMode.SEPARATE,
                ChangelogSeparateSection.UPDATED
            )
        )
    }
}
