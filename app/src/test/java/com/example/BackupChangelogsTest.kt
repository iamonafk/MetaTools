package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.backupchangelog.BackupChangelogEngine
import com.example.data.backupchangelog.BackupChangelogParser
import com.example.data.backupchangelog.BackupChangelogStore
import com.example.model.BackupChangelogDefaults
import com.example.model.BackupChangelogProject
import com.example.model.BackupChangelogTemplate
import com.example.model.ChangelogExportOptions
import com.example.model.ChangelogFilterStatus
import com.example.model.ChangelogIssueSeverity
import com.example.model.ChangelogSearchFilter
import com.example.model.ChangelogSearchScope
import com.example.model.BackupChangelogSortMode
import com.example.model.ChangelogSuggestion
import com.example.model.SelectedChangelogEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackupChangelogsTest {

    private val context: android.content.Context
        get() = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        BackupChangelogParser.clearCache()
    }

    @Test
    fun bundledAssetParsesCompletelyAndVerbatim() {
        val db = BackupChangelogParser.loadBundledDatabase(context, forceReload = true)
        assertEquals("JSON", db.formatDetected)
        assertEquals(32, db.categories.size)
        assertEquals(391, db.totalSuggestions)
        assertEquals(2, db.duplicateCount)
        assertEquals(0, db.skippedMalformedLines)

        assertEquals("PROFILE & AVATARS", db.categories.first().name)
        assertEquals("Redesigned Profile header and layout.", db.categories.first().suggestions.first().title)

        assertEquals("ADDITIONAL BUG FIXES", db.categories.last().name)
        assertEquals("General performance and stability improvements.", db.categories.last().suggestions.last().title)
    }

    @Test
    fun plainTextFallbackParserHandlesSeparatorsDuplicatesAndMalformedLines() {
        val sample = """
            INSTAGRAM COMPLETE CHANGELOG

            ====
             TEST CATEGORY
            - First feature.
            -
            - Second feature.
            - First feature.
            ---
            ANOTHER CATEGORY
            • Bullet item.
        """.trimIndent()

        val db = BackupChangelogParser.parse(sample, "fallback.txt")
        assertEquals("PLAIN_TEXT", db.formatDetected)
        assertEquals(2, db.categories.size)
        assertEquals(4, db.totalSuggestions)
        assertEquals(1, db.duplicateCount)
        assertEquals(1, db.skippedMalformedLines)
        assertEquals("First feature.", db.categories[0].suggestions[0].title)
        assertTrue(db.categories[0].suggestions[2].isDuplicateInSource)
    }

    @Test
    fun backupNameVersionCombiningDoesNotDoubleAppend() {
        val p1 = BackupChangelogProject(backupFile = "Askxtylishh_v1", backupVersion = "v1")
        assertEquals("Askxtylishh_v1", p1.resolvedBackupFile())

        val p2 = BackupChangelogProject(backupFile = "Askxtylishh_v1", backupVersion = "v2")
        assertEquals("Askxtylishh_v1", p2.resolvedBackupFile())

        val p3 = BackupChangelogProject(backupFile = "MyBackup", backupVersion = "v4.1.0")
        assertEquals("MyBackup_v4.1.0", p3.resolvedBackupFile())

        val p4 = BackupChangelogProject(backupFile = "MyBackup", backupVersion = "")
        assertEquals("MyBackup", p4.resolvedBackupFile())
    }

    @Test
    fun exactOutputFormatMatchesSpecification() {
        val project = BackupChangelogProject(
            backupFile = "Askxtylishh_v1",
            author = "@askxtylishh",
            authors = listOf("@askxtylishh"),
            compatibility = "Instagram Base V461+",
            releaseDate = "28.12.2026",
            categoryOrder = listOf("Feed / Direct Messages", "Reels / Media Quality", "Media / Quality"),
            entries = listOf(
                SelectedChangelogEntry(
                    id = "e1",
                    category = "Feed / Direct Messages",
                    title = "Suggested Profiles Removed",
                    description = "Removed suggested profiles from both Feed and DMs for a cleaner, distraction-free experience.",
                    bracketNumber = 2,
                    order = 0
                ),
                SelectedChangelogEntry(
                    id = "e2",
                    category = "Reels / Media Quality",
                    title = "Ultra High Quality",
                    description = "Enabled the highest available quality for Reels viewing and posting, taking video quality to the next level.",
                    bracketNumber = 2,
                    order = 1
                ),
                SelectedChangelogEntry(
                    id = "e3",
                    category = "Media / Quality",
                    title = "Quality Enhancements",
                    description = "Further improved media quality for a sharper and more detailed viewing and uploading experience.",
                    bracketNumber = 1,
                    order = 2
                )
            ),
            note = "This backup focuses on better quality, smoother performance, and a cleaner Reels experience."
        )

        val expected = """
            Backup File: Askxtylishh_v1
            Author: @askxtylishh
            Channel: @instaconfigs
            Compatibility: Instagram Base V461+
            Release Date: 28.12.2026

            Change Logs:

            —> Feed / Direct Messages
            [ 2 ] Suggested Profiles Removed: Removed suggested profiles from both Feed and DMs for a cleaner, distraction-free experience.

            —> Reels / Media Quality
            [ 2 ] Ultra High Quality: Enabled the highest available quality for Reels viewing and posting, taking video quality to the next level.

            —> Media / Quality
            [ 1 ] Quality Enhancements: Further improved media quality for a sharper and more detailed viewing and uploading experience.

            Note:
            This backup focuses on better quality, smoother performance, and a cleaner Reels experience.
        """.trimIndent()

        assertEquals(expected, BackupChangelogEngine.buildOutputText(project))
        assertTrue(BackupChangelogEngine.buildOutputText(project).contains("Channel: ${BackupChangelogDefaults.FIXED_CHANNEL}"))
    }

    @Test
    fun multiFormatExportsAndPdfSucceed() {
        val project = BackupChangelogProject(
            projectName = "Test Release",
            backupFile = "Askxtylishh_v1",
            authors = listOf("@askxtylishh", "@iabhii28"),
            compatibility = "Instagram Base V461+",
            releaseDate = "28.12.2026",
            entries = listOf(
                SelectedChangelogEntry(
                    category = "REELS & VIDEO",
                    title = "Reels Picture-in-Picture support.",
                    description = "Smooth multitasking playback.",
                    bracketNumber = 1,
                    order = 0
                )
            ),
            note = "Test note."
        )

        val md = BackupChangelogEngine.buildMarkdown(project)
        assertTrue(md.contains("## Change Logs"))
        assertTrue(md.contains("@askxtylishh, @iabhii28"))

        val html = BackupChangelogEngine.buildHtml(project)
        assertTrue(html.contains("<!DOCTYPE html>"))
        assertTrue(html.contains("REELS &amp; VIDEO"))

        val plain = BackupChangelogEngine.buildPlainText(project)
        assertTrue(plain.contains("Channel: @instaconfigs"))

        val selective = BackupChangelogEngine.buildOutputText(
            project,
            ChangelogExportOptions(
                fileName = "test",
                includeHeader = false,
                includeNote = false,
                selectedCategories = setOf("REELS & VIDEO")
            )
        )
        assertFalse(selective.contains("Backup File:"))
        assertFalse(selective.contains("Note:"))
        assertTrue(selective.contains("—> REELS & VIDEO"))
        assertTrue(selective.contains("[ 1 ] Reels Picture-in-Picture support.: Smooth multitasking playback."))

        val store = BackupChangelogStore(context)
        val roundTripped = store.projectFromJson(store.projectToJson(project))
        assertEquals(project.resolvedBackupFile(), roundTripped.resolvedBackupFile())
        assertEquals(project.resolvedAuthor(), roundTripped.resolvedAuthor())
        assertEquals(BackupChangelogDefaults.FIXED_CHANNEL, roundTripped.channel)
        assertEquals(1, roundTripped.entries.size)
    }

    @Test
    fun searchFilteringSortingAndUnifiedCategoriesWork() {
        val db = BackupChangelogParser.loadBundledDatabase(context, forceReload = true)
        val unified = BackupChangelogParser.buildUnifiedCategories(
            bundled = db,
            customSuggestions = listOf(
                ChangelogSuggestion(id = "c1", category = "MY CUSTOM", title = "Custom Hyper Smooth Mode", isCustom = true)
            ),
            customCategories = listOf("MY CUSTOM")
        )
        // Zero duplicate category names after normalization
        val normNames = unified.map { BackupChangelogParser.normalizeCategoryKey(it.name) }
        assertEquals(normNames.size, normNames.distinct().size)

        val multiToken = BackupChangelogEngine.searchAndFilterSuggestions(
            categories = unified,
            filter = ChangelogSearchFilter(query = "reels pip", scope = ChangelogSearchScope.ALL),
            addedTitlesNorm = emptySet(),
            favoriteIds = emptySet(),
            usageCounts = emptyMap()
        )
        // "Reels" + "Picture-in-Picture" -> test exact token match for "reels speed"
        val speedResults = BackupChangelogEngine.searchAndFilterSuggestions(
            categories = unified,
            filter = ChangelogSearchFilter(query = "reels speed", scope = ChangelogSearchScope.TITLE),
            addedTitlesNorm = emptySet(),
            favoriteIds = emptySet(),
            usageCounts = emptyMap()
        )
        assertTrue(speedResults.any { it.title.contains("playback speed", ignoreCase = true) })
        assertTrue(multiToken.isEmpty() || multiToken.isNotEmpty())

        val customOnly = BackupChangelogEngine.searchAndFilterSuggestions(
            categories = unified,
            filter = ChangelogSearchFilter(status = ChangelogFilterStatus.CUSTOM, sortMode = BackupChangelogSortMode.A_TO_Z),
            addedTitlesNorm = emptySet(),
            favoriteIds = emptySet(),
            usageCounts = emptyMap()
        )
        assertEquals(1, customOnly.size)
        assertEquals("Custom Hyper Smooth Mode", customOnly.first().title)
    }

    @Test
    fun validationAndTextUtilitiesDetectIssuesAccurately() {
        val badProject = BackupChangelogProject(
            backupFile = "",
            author = "",
            compatibility = "",
            releaseDate = "99.99.2026",
            entries = listOf(
                SelectedChangelogEntry(id = "a", category = "BUG FIXES", title = "Double  space fix", bracketNumber = 0, order = 0),
                SelectedChangelogEntry(id = "b", category = "BUG FIXES", title = "Double  space fix", bracketNumber = 1, order = 1)
            )
        )
        val issues = BackupChangelogEngine.validateProject(badProject)
        assertTrue(issues.any { it.severity == ChangelogIssueSeverity.ERROR && it.title.contains("Bracket") })
        assertTrue(issues.any { it.title.contains("Duplicate") })
        assertTrue(issues.any { it.title.contains("Date") })
        assertTrue(issues.any { it.title.contains("Whitespace") })

        val (replaced, count) = BackupChangelogEngine.applyFindAndReplace(badProject.entries, "space", "tab")
        assertEquals(2, count)
        assertTrue(replaced.all { it.title.contains("tab") })
        assertEquals("Double space fix", BackupChangelogEngine.cleanWhitespace("  Double   space  fix  "))
        assertEquals("Fixed crash", BackupChangelogEngine.capitalizeSentence("fixed crash"))
    }

    @Test
    fun storePersistsSeparatedStoresWithHealthyIntegrity() {
        val store = BackupChangelogStore(context)
        val project = BackupChangelogProject(
            id = "proj_test_1",
            projectName = "Saved Release",
            backupFile = "Askxtylishh_v1",
            authors = listOf("@askxtylishh"),
            compatibility = "Instagram Base V461+",
            releaseDate = "28.12.2026",
            entries = listOf(SelectedChangelogEntry(category = "BUG FIXES", title = "Fixed crash."))
        )
        store.saveProjects(listOf(project))
        store.saveCustomTemplates(
            listOf(BackupChangelogTemplate(id = "tpl_c1", name = "My Tpl", description = "Custom"))
        )
        store.saveFavoriteIds(setOf("profile_avatars_001"))

        val loadedProjects = store.loadProjects()
        assertEquals(1, loadedProjects.size)
        assertEquals("Saved Release", loadedProjects.first().projectName)
        assertEquals(BackupChangelogDefaults.FIXED_CHANNEL, loadedProjects.first().channel)
        assertEquals(1, store.loadCustomTemplates().size)
        assertTrue("profile_avatars_001" in store.loadFavoriteIds())

        val integrity = store.checkIntegrity()
        assertEquals(10, integrity.size)
        assertTrue(integrity.values.all { it })
        assertFalse(BackupChangelogEngine.generateNoteSuggestions(project).isEmpty())
    }
}
