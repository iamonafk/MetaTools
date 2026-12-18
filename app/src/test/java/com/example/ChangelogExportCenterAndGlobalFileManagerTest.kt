package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.FileSizeFilter
import com.example.data.FlagInfoAdvancedEngine
import com.example.data.FlagInformationParser
import com.example.data.GlobalFileManagerEngine
import com.example.data.ManagedFileCategory
import com.example.data.MappingChangelogExportCenterEngine
import com.example.data.MappingChangelogStorage
import com.example.data.MappingCompareEngine
import com.example.model.AmbiguousResolutionAction
import com.example.model.ChangelogExportFormat
import com.example.model.ChangelogExportType
import com.example.model.ExportCenterCardOptions
import com.example.model.ExportCenterSortMode
import com.example.model.SubFlag
import com.example.model.UniversalFlag
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ChangelogExportCenterAndGlobalFileManagerTest {

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("metatools_changelog_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    private fun makeFlag(
        code: String,
        name: String,
        category: String,
        subs: List<Pair<String, String>> = emptyList()
    ): UniversalFlag {
        val subModels = subs.map { (sc, sn) ->
            SubFlag(
                code = sc,
                name = sn,
                parentFlagCode = code,
                parentFlagName = name,
                category = category
            )
        }
        return UniversalFlag(
            code = code,
            name = name,
            subFlags = subModels,
            category = category,
            originalEntry = "$code:$name"
        )
    }

    @Test
    fun allFourExportOptions_followExactTextFormatsAndIsolation() {
        val oldFlags = listOf(
            makeFlag("100", "ig_unchanged", "Feed", listOf("0" to "is_enabled")),
            makeFlag("200", "ig_stories_parent", "Stories", listOf("0" to "keep_sub", "1" to "old_removed_sub")),
            makeFlag("300", "ig_removed_alpha", "Reels", listOf("0" to "sub_r"))
        )
        val newFlags = listOf(
            makeFlag("100", "ig_unchanged", "Feed", listOf("0" to "is_enabled")),
            makeFlag("200", "ig_stories_parent", "Stories", listOf("0" to "keep_sub", "2" to "new_sub_one", "3" to "new_sub_two")),
            makeFlag("400", "ig_new_story_flag", "Stories", listOf("0" to "sub_x")),
            makeFlag("500", "ig_new_feed_flag", "Feed", listOf("0" to "sub_y"))
        )

        val report = MappingCompareEngine.compare(oldFlags, newFlags, "old.json", "new.json")
        val cards = MappingChangelogExportCenterEngine.buildAllCards(
            report = report,
            application = "Instagram",
            version = "",
            timestampMillis = 1_700_000_000_000L
        )

        // 1. New Universal flags
        val newUni = cards.getValue(ChangelogExportType.NEW_UNIVERSAL_FLAGS)
        assertEquals(2, newUni.totalCount)
        assertEquals(
            """
            Application: Instagram
            Version:
            New Universal flags

            What's new

            Feed:-
            ig_new_feed_flag (500)

            Stories:-
            ig_new_story_flag (400)
            """.trimIndent(),
            newUni.generatedText
        )
        assertFalse(newUni.generatedText.contains("- ig_"))
        assertFalse(newUni.generatedText.contains("sub_x"))
        assertFalse(newUni.generatedText.contains("ig_unchanged"))

        // 2. New SubFlags (grouped under parent, only new subflags)
        val newSub = cards.getValue(ChangelogExportType.NEW_SUBFLAGS)
        assertEquals(2, newSub.totalCount)
        assertEquals(1, newSub.parentCount)
        assertEquals(
            """
            Application: Instagram
            Version:
            New SubFlags

            Stories:-
            ig_stories_parent (200)
              + new_sub_one (2)
              + new_sub_two (3)
            """.trimIndent(),
            newSub.generatedText
        )
        assertFalse(newSub.generatedText.contains("keep_sub"))
        assertFalse(newSub.generatedText.contains("old_removed_sub"))

        // 3. Removed Universal flags (does NOT include ig_stories_parent which only changed subflags)
        val remUni = cards.getValue(ChangelogExportType.REMOVED_UNIVERSAL_FLAGS)
        assertEquals(1, remUni.totalCount)
        assertEquals(
            """
            Application: Instagram
            Version:
            Removed Universal flags

            Reels:-
            ig_removed_alpha (300)
            """.trimIndent(),
            remUni.generatedText
        )
        assertFalse(remUni.generatedText.contains("ig_stories_parent"))

        // 4. Removed SubFlags
        val remSub = cards.getValue(ChangelogExportType.REMOVED_SUBFLAGS)
        assertEquals(1, remSub.totalCount)
        assertEquals(
            """
            Application: Instagram
            Version:
            Removed SubFlags

            Stories:-
            ig_stories_parent (200)
              - old_removed_sub (1)
            """.trimIndent(),
            remSub.generatedText
        )
    }

    @Test
    fun versionMetadataTimestampOptions_andVersionPresetsWorkProperly() {
        val report = MappingCompareEngine.compare(
            oldFlags = emptyList(),
            newFlags = listOf(makeFlag("777", "ig_brand_new", "Direct")),
            oldSourceName = "o",
            newSourceName = "n"
        )

        val withVersionAndTs = MappingChangelogExportCenterEngine.buildCard(
            report = report,
            type = ChangelogExportType.NEW_UNIVERSAL_FLAGS,
            application = "Instagram",
            version = "460.0.0.0.13",
            options = ExportCenterCardOptions(includeMetadata = true, includeTimestamp = true),
            timestampMillis = 1_700_000_000_000L
        )
        assertTrue(withVersionAndTs.generatedText.contains("Application: Instagram"))
        assertTrue(withVersionAndTs.generatedText.contains("Version: 460.0.0.0.13"))
        assertTrue(withVersionAndTs.generatedText.contains("Generated: "))

        val withoutMetadata = MappingChangelogExportCenterEngine.buildCard(
            report = report,
            type = ChangelogExportType.NEW_UNIVERSAL_FLAGS,
            application = "Instagram",
            version = "460.0.0.0.13",
            options = ExportCenterCardOptions(includeMetadata = false, includeTimestamp = false)
        )
        assertFalse(withoutMetadata.generatedText.contains("Application:"))
        assertFalse(withoutMetadata.generatedText.contains("Version:"))
        assertTrue(withoutMetadata.generatedText.startsWith("New Universal flags\n\nWhat's new"))

        // Persist recent versions safely without fabricating any version
        assertTrue(MappingChangelogStorage.loadRecentVersions(context).isEmpty())
        MappingChangelogStorage.recordRecentVersion(context, "460.0.0.0.13")
        MappingChangelogStorage.recordRecentVersion(context, "461.0.0.0.0")
        assertEquals(listOf("461.0.0.0.0", "460.0.0.0.13"), MappingChangelogStorage.loadRecentVersions(context))
    }

    @Test
    fun reliableRenameAndAmbiguousMatches_handleSafelyWithoutBlindGuessing() {
        val oldFlags = listOf(
            // Reliable universal rename: same unique Stable ID 901 + shared subflag "enabled"
            makeFlag("901", "ig_old_renamed_universe", "Stories", listOf("0" to "enabled", "1" to "duration")),
            // Ambiguous universal collision: same Stable ID 902 but completely unrelated empty flags
            makeFlag("902", "ig_checkout_wallet_pay", "Other"),
            // Same parent flag with subflag rename at non-generic ID 42 and generic index 0
            makeFlag("950", "ig_sub_rename_parent", "Feed", listOf("42" to "legacy_threshold", "0" to "alpha_toggle"))
        )
        val newFlags = listOf(
            makeFlag("901", "ig_new_renamed_universe", "Stories", listOf("0" to "enabled", "1" to "duration")),
            makeFlag("902", "ig_camera_ar_sparkles", "Other"),
            makeFlag("950", "ig_sub_rename_parent", "Feed", listOf("42" to "modern_threshold", "0" to "beta_switch"))
        )

        val report = MappingCompareEngine.compare(oldFlags, newFlags, "old", "new")

        // Reliable renames include 901 universal and 42 subflag
        assertTrue(report.reliableRenames.any { it.stableId == "901" && it.oldName == "ig_old_renamed_universe" && it.newName == "ig_new_renamed_universe" })
        assertTrue(report.reliableRenames.any { it.stableId == "42" && it.oldName == "legacy_threshold" && it.newName == "modern_threshold" })

        // Ambiguous matches include 902 universal and index-0 subflag switch
        val ambUni = report.ambiguousMatches.firstOrNull { it.stableId == "902" }
        assertNotNull(ambUni)
        assertTrue(report.ambiguousMatches.any { it.stableId == "0" && it.parentFlagName == "ig_sub_rename_parent" })

        // Default cards exclude reliable renames from New/Removed, while keeping ambiguous ones visible as New+Removed
        val defaultCards = MappingChangelogExportCenterEngine.buildAllCards(report, "Instagram", "")
        val newUniDefault = defaultCards.getValue(ChangelogExportType.NEW_UNIVERSAL_FLAGS)
        assertFalse(newUniDefault.filteredEntries.any { it.universalFlagName == "ig_new_renamed_universe" })
        assertTrue(newUniDefault.filteredEntries.any { it.universalFlagName == "ig_camera_ar_sparkles" })

        // Confirming ambiguous match as TREAT_AS_RENAMED removes it from New/Removed lists
        val resolvedCards = MappingChangelogExportCenterEngine.buildAllCards(
            report = report,
            application = "Instagram",
            version = "",
            ambiguousResolutions = mapOf(ambUni!!.resolutionKey to AmbiguousResolutionAction.TREAT_AS_RENAMED)
        )
        assertFalse(resolvedCards.getValue(ChangelogExportType.NEW_UNIVERSAL_FLAGS).filteredEntries.any { it.universalFlagName == "ig_camera_ar_sparkles" })
        assertFalse(resolvedCards.getValue(ChangelogExportType.REMOVED_UNIVERSAL_FLAGS).filteredEntries.any { it.universalFlagName == "ig_checkout_wallet_pay" })

        // Splitting a reliable rename puts it back into New + Removed
        val relUni = report.reliableRenames.first { it.stableId == "901" }
        val splitKey = MappingChangelogExportCenterEngine.reliableKey(relUni.scope, relUni.stableId, relUni.oldName, relUni.newName)
        val splitCards = MappingChangelogExportCenterEngine.buildAllCards(
            report = report,
            application = "Instagram",
            version = "",
            overriddenSplitReliableKeys = setOf(splitKey)
        )
        assertTrue(splitCards.getValue(ChangelogExportType.NEW_UNIVERSAL_FLAGS).filteredEntries.any { it.universalFlagName == "ig_new_renamed_universe" })
        assertTrue(splitCards.getValue(ChangelogExportType.REMOVED_UNIVERSAL_FLAGS).filteredEntries.any { it.universalFlagName == "ig_old_renamed_universe" })
    }

    @Test
    fun edgeCases_missingIds_emptyNames_duplicates_malformedAndLargeMappings() {
        // Missing IDs, blank names, duplicates, subflag code changes without parent New+Removed
        val oldFlags = listOf(
            makeFlag("10", "ig_parent_code_shift", "Direct", listOf("1" to "send_speed")),
            makeFlag("88", "removed_new_cat_flag", "CustomNewCatOldOnly")
        )
        val newFlags = listOf(
            makeFlag("10", "ig_parent_code_shift", "Direct", listOf("9" to "send_speed")),
            makeFlag("", "flag_without_id", "CustomIntroducedCategory"),
            makeFlag("", "flag_without_id", "CustomIntroducedCategory"), // duplicate
            makeFlag("99", "   ", "Stories") // empty name skipped safely
        )

        val report = MappingCompareEngine.compare(oldFlags, newFlags, "o", "n")
        val cards = MappingChangelogExportCenterEngine.buildAllCards(report, "Instagram", "")
        val newUni = cards.getValue(ChangelogExportType.NEW_UNIVERSAL_FLAGS)
        assertEquals(1, newUni.totalCount)
        assertTrue(newUni.generatedText.contains("CustomIntroducedCategory:-"))
        assertTrue(newUni.generatedText.contains("flag_without_id"))
        assertFalse(newUni.generatedText.contains("()"))
        assertFalse(newUni.generatedText.contains("ig_parent_code_shift"))

        val remUni = cards.getValue(ChangelogExportType.REMOVED_UNIVERSAL_FLAGS)
        assertEquals(1, remUni.totalCount)
        assertTrue(remUni.generatedText.contains("CustomNewCatOldOnly:-"))
        assertTrue(remUni.generatedText.contains("removed_new_cat_flag (88)"))

        // Malformed / Empty report produces clean empty card
        val emptyReport = MappingCompareEngine.compare(emptyList(), emptyList(), "empty1", "empty2")
        val emptyCard = MappingChangelogExportCenterEngine.buildCard(emptyReport, ChangelogExportType.NEW_UNIVERSAL_FLAGS)
        assertEquals(0, emptyCard.totalCount)
        assertTrue(emptyCard.generatedText.endsWith("None"))

        // Large mapping (~1,500 flags) handles cleanly without drops or duplicates
        val largeOld = (1..500).map { i -> makeFlag("$i", "large_flag_$i", if (i % 2 == 0) "Feed" else "Stories") }
        val largeNew = (251..1500).map { i -> makeFlag("$i", "large_flag_$i", if (i % 2 == 0) "Feed" else "Stories") }
        val largeReport = MappingCompareEngine.compare(largeOld, largeNew, "old_big", "new_big")
        val largeCards = MappingChangelogExportCenterEngine.buildAllCards(largeReport, "Instagram", "462.0")
        assertEquals(1000, largeCards.getValue(ChangelogExportType.NEW_UNIVERSAL_FLAGS).totalCount)
        assertEquals(250, largeCards.getValue(ChangelogExportType.REMOVED_UNIVERSAL_FLAGS).totalCount)
    }

    @Test
    fun filtersSortingSelectiveExportJsonHtmlEditRestoreAndHistoryCompare() {
        val report = MappingCompareEngine.compare(
            oldFlags = emptyList(),
            newFlags = listOf(
                makeFlag("900", "zeta_feed", "Feed"),
                makeFlag("100", "alpha_feed", "Feed"),
                makeFlag("50", "beta_stories", "Stories")
            ),
            oldSourceName = "o",
            newSourceName = "n"
        )

        // Alphabetical vs Stable ID sort
        val alphaCard = MappingChangelogExportCenterEngine.buildCard(
            report,
            ChangelogExportType.NEW_UNIVERSAL_FLAGS,
            options = ExportCenterCardOptions(sortMode = ExportCenterSortMode.ALPHABETICAL)
        )
        assertEquals(listOf("beta_stories", "alpha_feed", "zeta_feed").toSet(), alphaCard.filteredEntries.map { it.universalFlagName }.toSet())

        val idSortedCard = MappingChangelogExportCenterEngine.buildCard(
            report,
            ChangelogExportType.NEW_UNIVERSAL_FLAGS,
            options = ExportCenterCardOptions(
                selectedCategories = setOf("Feed"),
                sortMode = ExportCenterSortMode.STABLE_ID
            )
        )
        assertEquals(listOf("alpha_feed", "zeta_feed"), idSortedCard.filteredEntries.map { it.universalFlagName })

        // Selected-only export
        val selectedKey = idSortedCard.filteredEntries.last().entryKey
        val selectedCard = idSortedCard.copy(
            options = idSortedCard.options.copy(selectedEntryKeys = setOf(selectedKey))
        )
        val selTxt = MappingChangelogExportCenterEngine.formatCard(selectedCard, ChangelogExportFormat.TXT, selectedOnly = true)
        assertTrue(selTxt.contains("zeta_feed (900)"))
        assertFalse(selTxt.contains("alpha_feed"))

        // JSON and HTML formats
        val jsonStr = MappingChangelogExportCenterEngine.formatCard(selectedCard, ChangelogExportFormat.JSON, selectedOnly = false)
        val json = JSONObject(jsonStr)
        assertEquals("new_universal_flags", json.getString("export_type"))
        assertEquals(2, json.getInt("total_count"))

        val htmlStr = MappingChangelogExportCenterEngine.formatCard(selectedCard, ChangelogExportFormat.HTML, selectedOnly = false)
        assertTrue(htmlStr.contains("<!DOCTYPE html>"))
        assertTrue(htmlStr.contains("alpha_feed (100)"))

        // Manual edit + Restore
        val editedCard = MappingChangelogExportCenterEngine.buildCard(
            report,
            ChangelogExportType.NEW_UNIVERSAL_FLAGS,
            options = ExportCenterCardOptions(customTextOverride = "Custom Release Header\nalpha_feed (100)")
        )
        assertTrue(editedCard.isEdited)
        assertEquals("Custom Release Header\nalpha_feed (100)", MappingChangelogExportCenterEngine.formatCard(editedCard, ChangelogExportFormat.TXT))

        // History comparison
        val recA = com.example.model.ExportCenterHistoryRecord(
            exportType = ChangelogExportType.NEW_UNIVERSAL_FLAGS,
            title = "v1",
            application = "Instagram",
            version = "1.0",
            entryCount = 1,
            categoryCount = 1,
            txtContent = "Application: Instagram\nVersion: 1.0\nNew Universal flags\n\nWhat's new\n\nFeed:-\nalpha_feed (100)",
            jsonContent = "{}",
            htmlContent = ""
        )
        val recB = recA.copy(
            id = "rec_b",
            title = "v2",
            version = "2.0",
            txtContent = "Application: Instagram\nVersion: 2.0\nNew Universal flags\n\nWhat's new\n\nFeed:-\nalpha_feed (100)\nzeta_feed (900)"
        )
        val diff = MappingChangelogExportCenterEngine.compareHistoryRecords(recA, recB)
        assertEquals(2, diff.addedLinesCount) // "Version: 2.0" + "zeta_feed (900)"
        assertEquals(1, diff.removedLinesCount) // "Version: 1.0"

        // Export Center History persistence round-trip
        MappingChangelogStorage.saveExportCenterHistory(context, listOf(recA, recB))
        val loadedHist = MappingChangelogStorage.loadExportCenterHistory(context)
        assertEquals(2, loadedHist.size)
        assertEquals("v2", loadedHist[1].title)
    }

    @Test
    fun flagInfoMarkdownExport_producesValidMarkdownDocument() {
        val parsed = FlagInformationParser.parse(
            """
            Universe: ig_stories_sticker
            Stable ID: 9876
            Description: Test markdown export
            """.trimIndent()
        )
        val md = FlagInfoAdvancedEngine.exportFlagsAsMarkdown(parsed)
        assertTrue(md.contains("ig_stories_sticker"))
        assertTrue(md.contains("9876"))
    }

    @Test
    fun globalFileManager_scansVerifiesChecksumsDetectsDuplicatesComparesAndDeletesSafely() {
        context.filesDir.mkdirs()
        context.cacheDir.mkdirs()
        val snapDir = File(context.filesDir, "mapping_versions").apply { mkdirs() }
        val customProtected = File(context.filesDir, "custom_mapping.json").apply {
            writeText("""{"100:test_flag":["0:enabled"]}""")
        }
        val validJsonA = File(snapDir, "snapshot_a.json").apply {
            writeText("""{"flag":"alpha","enabled":true}""")
        }
        val dupJsonB = File(snapDir, "snapshot_a_copy.json").apply {
            writeText("""{"flag":"alpha","enabled":true}""")
        }
        val malformedJson = File(context.cacheDir, "corrupt_cache.json").apply {
            writeText("{not valid json")
        }

        val items = GlobalFileManagerEngine.scanManagedFiles(context)
        val itemCustom = items.first { it.name == "custom_mapping.json" }
        val itemA = items.first { it.name == "snapshot_a.json" }
        val itemB = items.first { it.name == "snapshot_a_copy.json" }
        val itemBad = items.first { it.name == "corrupt_cache.json" }

        assertEquals(64, itemA.sha256.length)
        assertEquals(itemA.sha256, itemB.sha256)
        assertTrue(itemA.isIntegrityValid)
        assertFalse(itemBad.isIntegrityValid)
        assertFalse(itemCustom.canSafelyDelete)
        assertTrue(itemA.canSafelyDelete)

        val dups = GlobalFileManagerEngine.detectDuplicates(items)
        assertEquals(1, dups.size)
        assertEquals(2, dups[0].files.size)

        val stats = GlobalFileManagerEngine.computeDashboardBreakdown(items)
        assertTrue(stats.totalFilesCount >= 4)
        assertEquals(1, stats.duplicateGroupsCount)
        assertTrue(stats.invalidFilesCount >= 1)

        val filteredBad = GlobalFileManagerEngine.filterFiles(
            files = items,
            query = "corrupt",
            category = ManagedFileCategory.CACHE,
            sizeFilter = FileSizeFilter.ANY,
            duplicatesOnly = false
        )
        assertEquals(1, filteredBad.size)

        // Compare 2 files
        val diff = GlobalFileManagerEngine.compareTwoFiles(itemA, itemCustom)
        assertTrue(diff.addedLinesCount > 0)
        assertTrue(diff.removedLinesCount > 0)

        // Batch export manifest
        val manifest = GlobalFileManagerEngine.buildBatchExportSummaryText(listOf(itemA, itemCustom))
        assertTrue(manifest.contains("SHA-256: ${itemA.sha256}"))

        // Batch delete skips protected custom_mapping.json while deleting snapshot_a_copy.json & corrupt_cache.json
        val deletedCount = GlobalFileManagerEngine.batchDeleteFiles(listOf(itemCustom, itemB, itemBad))
        assertEquals(2, deletedCount)
        assertTrue(customProtected.exists())
        assertFalse(dupJsonB.exists())
        assertFalse(malformedJson.exists())
        assertTrue(validJsonA.exists())
    }
}
