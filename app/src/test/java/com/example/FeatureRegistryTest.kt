package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.registry.FeatureRegistryCatalog
import com.example.data.registry.FeatureRegistryEngine
import com.example.model.FeatureModuleId
import com.example.model.FeatureRecord
import com.example.model.FeatureRegistryQuickFilter
import com.example.model.FeatureStatus
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FeatureRegistryTest {

    @Test
    fun eighteenModuleTargetsSumStrictlyTo5050() {
        assertEquals(18, FeatureModuleId.entries.size)
        val total = FeatureModuleId.entries.sumOf { it.targetCount }
        assertEquals(FeatureModuleId.TOTAL_TARGET_FEATURES, total)
        assertEquals(5050, total)
    }

    @Test
    fun catalogHasZeroDuplicateIdsAndHonestStatusCounts() {
        val records = FeatureRegistryCatalog.allRecords
        assertTrue("Expected non-empty audited catalog", records.size > 100)

        val stats = FeatureRegistryEngine.computeStats(records, includeLinkedSubCatalogs = true)
        assertEquals("Catalog must have zero duplicate IDs", 0, stats.duplicateIdsCount)
        assertEquals(records.size, stats.totalUniqueRegistered)
        assertEquals(5050, stats.totalTarget)
        assertEquals(5050 - records.size, stats.remainingToTarget)

        val statusSum = stats.testedCount +
            stats.implementedCount +
            stats.inDevelopmentCount +
            stats.plannedCount +
            stats.unsupportedCount +
            stats.deprecatedCount
        assertEquals(stats.totalUniqueRegistered, statusSum)

        // Ensure every module has at least one audited record
        stats.moduleSummaries.forEach { summary ->
            assertTrue("Module ${summary.module.id} should have >= 1 record", summary.registeredCount >= 1)
        }

        // Verify linked sub-catalogs reflect real registries separately
        assertTrue(stats.linkedSubCatalogs.devOptionsSettings >= 1000)
        assertTrue(stats.linkedSubCatalogs.directLocalControls >= 1000)
        assertEquals(500, stats.linkedSubCatalogs.themeFeatures)
        assertEquals(60, stats.linkedSubCatalogs.advancedToolsCount)

        records.forEach { r ->
            assertTrue("Blank name on ${r.id}", r.name.isNotBlank())
            assertTrue("Blank description on ${r.id}", r.description.isNotBlank())
            assertTrue("Blank category on ${r.id}", r.category.isNotBlank())
        }
    }

    @Test
    fun computeStatsDetectsDuplicatesWithoutDoubleCounting() {
        val a = FeatureRecord("DUP-1", "First", FeatureModuleId.FLAGS_EXPLORER, "Test", "Desc", FeatureStatus.IMPLEMENTED)
        val b = FeatureRecord("DUP-1", "Duplicate", FeatureModuleId.FLAGS_EXPLORER, "Test", "Desc", FeatureStatus.TESTED)
        val c = FeatureRecord("UNQ-2", "Second", FeatureModuleId.BACKUP_MAKER, "Test", "Desc", FeatureStatus.PLANNED)

        val stats = FeatureRegistryEngine.computeStats(listOf(a, b, c), includeLinkedSubCatalogs = false)
        assertEquals(1, stats.duplicateIdsCount)
        assertEquals(listOf("DUP-1"), stats.duplicateIds)
        assertEquals(2, stats.totalUniqueRegistered)
        assertEquals(1, stats.implementedCount)
        assertEquals(1, stats.plannedCount)
        assertEquals(0, stats.testedCount)
    }

    @Test
    fun searchFilterPrefsAndExportsWorkEndToEnd() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val records = FeatureRegistryCatalog.allRecords

        val qrMatches = FeatureRegistryEngine.filterRecords(records, "qr offline")
        assertTrue(qrMatches.any { it.id == "PRD-009" })

        val unsupMatches = FeatureRegistryEngine.filterRecords(
            records,
            "",
            selectedStatus = FeatureStatus.UNSUPPORTED
        )
        assertTrue(unsupMatches.isNotEmpty())
        assertTrue(unsupMatches.all { it.status == FeatureStatus.UNSUPPORTED })

        val noPerm = FeatureRegistryEngine.filterRecords(
            records,
            "",
            requiresNoPermissionOnly = true
        )
        assertTrue(noPerm.none { it.requiredPermissions.equals("SAF Read", ignoreCase = true) })

        FeatureRegistryEngine.toggleFavorite(context, "PRD-009")
        FeatureRegistryEngine.togglePinned(context, "FLG-001")
        FeatureRegistryEngine.markOpened(context, "CMP-005")

        val reloaded = FeatureRegistryEngine.loadPrefs(context)
        assertTrue("PRD-009" in reloaded.favoriteIds)
        assertTrue("FLG-001" in reloaded.pinnedIds)
        assertTrue((reloaded.recentTimestamps["CMP-005"] ?: 0L) > 0L)

        val favOnly = FeatureRegistryEngine.filterRecords(records, "", quickFilter = FeatureRegistryQuickFilter.FAVORITES, prefs = reloaded)
        assertTrue(favOnly.any { it.id == "PRD-009" })
        assertFalse(favOnly.any { it.id == "BKM-001" })

        val stats = FeatureRegistryEngine.computeStats(records)
        val jsonText = FeatureRegistryEngine.exportJson(stats, records)
        val parsed = JSONObject(jsonText)
        assertEquals(5050, parsed.getJSONObject("summary").getInt("totalTarget"))
        assertEquals(stats.totalUniqueRegistered, parsed.getJSONObject("summary").getInt("totalUniqueRegistered"))
        assertEquals(0, parsed.getJSONObject("summary").getInt("duplicateIdsCount"))

        val md = FeatureRegistryEngine.exportMarkdown(stats, records)
        assertTrue(md.contains("# MetaTools Feature Registry Audit Report"))
        assertTrue(md.contains("Askxtylishh"))

        val csv = FeatureRegistryEngine.exportCsv(records)
        assertEquals(records.size + 1, csv.trimEnd().lines().size)
    }
}
