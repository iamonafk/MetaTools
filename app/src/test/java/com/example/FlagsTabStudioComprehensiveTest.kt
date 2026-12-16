package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.FlagsStudioEngine
import com.example.data.FlagsStudioSearchAndFilterEngine
import com.example.data.FlagsStudioStorage
import com.example.data.MappingIndex
import com.example.data.MappingIndexService
import com.example.data.MetaConfigParser
import com.example.model.*
import com.example.viewmodel.FlagsStudioController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FlagsTabStudioComprehensiveTest {

    private fun buildSyntheticFlags(count: Int): List<UniversalFlag> {
        val cats = listOf("Direct", "Reels", "Stories", "Feed", "Camera", "Privacy", "Calls")
        return List(count) { i ->
            val uCode = (100000 + i).toString()
            val uName = "ig_test_${cats[i % cats.size].lowercase()}_feature_$i"
            val cat = cats[i % cats.size]
            val subs = listOf(
                SubFlag("1", "is_enabled_$i", uCode, uName, cat),
                SubFlag("2", "timeout_ms_$i", uCode, uName, cat),
                SubFlag("3", "custom_tag_$i", uCode, uName, cat)
            )
            UniversalFlag(
                code = uCode,
                name = uName,
                subFlags = subs,
                category = cat,
                originalEntry = "$uCode:$uName:1:is_enabled_$i:2:timeout_ms_$i:3:custom_tag_$i"
            )
        }
    }

    @Test
    fun `test strict typed parsing validation and non-boolean coercion guard`() {
        val boolTrue = FlagsStudioEngine.inferTypedValueFromRaw("true")
        val boolFalse = FlagsStudioEngine.inferTypedValueFromRaw("false")
        val intVal = FlagsStudioEngine.inferTypedValueFromRaw("42")
        val longVal = FlagsStudioEngine.inferTypedValueFromRaw("999999999999")
        val floatVal = FlagsStudioEngine.inferTypedValueFromRaw("1.5f")
        val doubleVal = FlagsStudioEngine.inferTypedValueFromRaw("3.14159")
        val jsonVal = FlagsStudioEngine.inferTypedValueFromRaw("""{"mode":"fast","count":3}""")
        val nullVal = FlagsStudioEngine.inferTypedValueFromRaw("null")
        val emptyStr = FlagsStudioEngine.inferTypedValueFromRaw("")
        val textStr = FlagsStudioEngine.inferTypedValueFromRaw("hello_world")

        assertEquals(StudioParamDataType.BOOLEAN, boolTrue.type)
        assertEquals(true, boolTrue.boolValue)
        assertEquals(StudioParamDataType.BOOLEAN, boolFalse.type)
        assertEquals(false, boolFalse.boolValue)
        assertEquals(StudioParamDataType.INTEGER, intVal.type)
        assertEquals(StudioParamDataType.LONG, longVal.type)
        assertEquals(StudioParamDataType.FLOAT, floatVal.type)
        assertEquals(StudioParamDataType.DOUBLE, doubleVal.type)
        assertEquals(StudioParamDataType.JSON, jsonVal.type)
        assertEquals(StudioParamDataType.NULL, nullVal.type)
        assertEquals(StudioParamDataType.STRING, emptyStr.type)
        assertEquals("", emptyStr.rawText)
        assertEquals(StudioParamDataType.STRING, textStr.type)

        // Reject invalid inputs cleanly
        assertNotNull(FlagsStudioEngine.validateTypedInput(StudioParamDataType.INTEGER, "abc").second)
        assertNotNull(FlagsStudioEngine.validateTypedInput(StudioParamDataType.INTEGER, "999999999999").second)
        assertNotNull(FlagsStudioEngine.validateTypedInput(StudioParamDataType.FLOAT, "NaN").second)
        assertNotNull(FlagsStudioEngine.validateTypedInput(StudioParamDataType.DOUBLE, "Infinity").second)
        assertNotNull(FlagsStudioEngine.validateTypedInput(StudioParamDataType.JSON, "{broken_json").second)
        assertNotNull(FlagsStudioEngine.validateTypedInput(StudioParamDataType.BOOLEAN, "1").second)

        // Verify non-Boolean params are never silently turned into Boolean on Universal Enable
        val app = ApplicationProvider.getApplicationContext<Application>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val controller = FlagsStudioController(app, scope) {}
            val flag = UniversalFlag(
                code = "555001",
                name = "ig_mixed_types_test",
                subFlags = listOf(
                    SubFlag("1", "bool_param", "555001", "ig_mixed_types_test", "Direct"),
                    SubFlag("2", "str_param", "555001", "ig_mixed_types_test", "Direct"),
                    SubFlag("3", "int_param", "555001", "ig_mixed_types_test", "Direct"),
                    SubFlag("4", "json_param", "555001", "ig_mixed_types_test", "Direct")
                ),
                category = "Direct",
                originalEntry = ""
            )
            controller.onMappingReloaded(listOf(flag))
            controller.editSubFlagTypedValue(flag, "2", "str_param", StudioParamDataType.STRING, "reel_v2")
            controller.editSubFlagTypedValue(flag, "3", "int_param", StudioParamDataType.INTEGER, "250")
            controller.editSubFlagTypedValue(flag, "4", "json_param", StudioParamDataType.JSON, """{"ok":true}""")

            controller.setUniversalFlagEnabled(flag, true)
            val rv = controller.buildRuntimeView(flag)
            // Mixed Boolean + non-Boolean correctly derives PARTIAL_ENABLED rather than claiming ALL_ENABLED
            assertEquals(UniversalFlagDerivedStatus.PARTIAL_ENABLED, rv.derivedStatus)
            assertEquals(true, rv.subFlags[0].isEnabledOrNull)
            assertEquals(StudioParamDataType.STRING, rv.subFlags[1].effectiveType)
            assertEquals("reel_v2", rv.subFlags[1].effectiveValue?.rawText)
            assertEquals(StudioParamDataType.INTEGER, rv.subFlags[2].effectiveType)
            assertEquals("250", rv.subFlags[2].effectiveValue?.rawText)
            assertEquals(StudioParamDataType.JSON, rv.subFlags[3].effectiveType)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `test context aware search isolates subflag matches and preserves parent matches`() {
        val flagA = UniversalFlag(
            code = "20001",
            name = "ig_direct_notes_v2",
            subFlags = listOf(
                SubFlag("1", "notes_audio_reply", "20001", "ig_direct_notes_v2", "Direct"),
                SubFlag("2", "notes_video_bubble", "20001", "ig_direct_notes_v2", "Direct"),
                SubFlag("3", "notes_expiry_hours", "20001", "ig_direct_notes_v2", "Direct")
            ),
            category = "Direct",
            originalEntry = ""
        )
        val flagB = UniversalFlag(
            code = "20002",
            name = "ig_stories_stickers",
            subFlags = listOf(
                SubFlag("1", "poll_sticker_enabled", "20002", "ig_stories_stickers", "Stories"),
                SubFlag("2", "music_lyrics_enabled", "20002", "ig_stories_stickers", "Stories")
            ),
            category = "Stories",
            originalEntry = ""
        )

        val all = listOf(flagA, flagB)

        // Sub-flag-only match: should keep parent flagA visible, and show ONLY notes_video_bubble!
        val subOnlyRes = FlagsStudioSearchAndFilterEngine.queryAndFilter(
            allFlags = all,
            query = "video_bubble",
            searchMode = FlagsSearchMode.GLOBAL,
            searchScope = FlagsSearchScope.ALL_FLAGS,
            filterMode = FlagsFilterMode.ALL,
            sortMode = FlagsSortMode.DEFAULT_MAPPING,
            categoryFilter = null,
            baselineMap = emptyMap(),
            workingEdits = emptyMap(),
            favoriteUniversalCodes = emptySet(),
            favoriteSubKeys = emptySet(),
            pinnedCodes = emptySet(),
            favoriteLabels = emptyMap(),
            favoriteNotes = emptyMap(),
            categoryOverrides = emptyMap(),
            customCategoryOrder = emptyList(),
            selectedUniversalCodes = emptySet(),
            selectedSubKeys = emptySet(),
            newFlagCodes = emptySet(),
            removedFlagCodes = emptySet(),
            updatedFlagCodes = emptySet(),
            newSubKeys = emptySet(),
            removedSubKeys = emptySet(),
            updatedSubKeys = emptySet()
        )
        assertEquals(1, subOnlyRes.displayViews.size)
        assertEquals("20001", subOnlyRes.displayViews[0].flag.code)
        assertEquals(1, subOnlyRes.displayViews[0].subFlags.size)
        assertEquals("notes_video_bubble", subOnlyRes.displayViews[0].subFlags[0].subName)

        // Universal-flag match: should keep parent + ALL 3 sub-flags!
        val parentRes = FlagsStudioSearchAndFilterEngine.queryAndFilter(
            allFlags = all,
            query = "direct notes",
            searchMode = FlagsSearchMode.GLOBAL,
            searchScope = FlagsSearchScope.ALL_FLAGS,
            filterMode = FlagsFilterMode.ALL,
            sortMode = FlagsSortMode.DEFAULT_MAPPING,
            categoryFilter = null,
            baselineMap = emptyMap(),
            workingEdits = emptyMap(),
            favoriteUniversalCodes = emptySet(),
            favoriteSubKeys = emptySet(),
            pinnedCodes = emptySet(),
            favoriteLabels = emptyMap(),
            favoriteNotes = emptyMap(),
            categoryOverrides = emptyMap(),
            customCategoryOrder = emptyList(),
            selectedUniversalCodes = emptySet(),
            selectedSubKeys = emptySet(),
            newFlagCodes = emptySet(),
            removedFlagCodes = emptySet(),
            updatedFlagCodes = emptySet(),
            newSubKeys = emptySet(),
            removedSubKeys = emptySet(),
            updatedSubKeys = emptySet()
        )
        assertEquals(1, parentRes.displayViews.size)
        assertEquals(3, parentRes.displayViews[0].subFlags.size)

        // Invalid regex must safely return regexError without crashing
        val badRegexRes = FlagsStudioSearchAndFilterEngine.queryAndFilter(
            allFlags = all,
            query = "[unclosed(",
            searchMode = FlagsSearchMode.REGEX,
            searchScope = FlagsSearchScope.ALL_FLAGS,
            filterMode = FlagsFilterMode.ALL,
            sortMode = FlagsSortMode.DEFAULT_MAPPING,
            categoryFilter = null,
            baselineMap = emptyMap(),
            workingEdits = emptyMap(),
            favoriteUniversalCodes = emptySet(),
            favoriteSubKeys = emptySet(),
            pinnedCodes = emptySet(),
            favoriteLabels = emptyMap(),
            favoriteNotes = emptyMap(),
            categoryOverrides = emptyMap(),
            customCategoryOrder = emptyList(),
            selectedUniversalCodes = emptySet(),
            selectedSubKeys = emptySet(),
            newFlagCodes = emptySet(),
            removedFlagCodes = emptySet(),
            updatedFlagCodes = emptySet(),
            newSubKeys = emptySet(),
            removedSubKeys = emptySet(),
            updatedSubKeys = emptySet()
        )
        assertNotNull(badRegexRes.regexError)
        assertTrue(badRegexRes.displayViews.isEmpty())
    }

    @Test
    fun `test ibackup import merge qe_overrides preservation export and validation`() {
        val flags = listOf(
            UniversalFlag(
                code = "130058",
                name = "ig_loot_android",
                subFlags = listOf(
                    SubFlag("1", "enabled", "130058", "ig_loot_android", "Direct"),
                    SubFlag("2", "tier_limit", "130058", "ig_loot_android", "Direct")
                ),
                category = "Direct",
                originalEntry = ""
            )
        )
        val idx = MappingIndex.build(flags, "test.json", false, "fp1", 100L)

        val ibackupJson = """
            {
              "version": 2,
              "author": "MetaTester",
              "backup": {
                "_qe_overrides_": {
                  "some_qe": { "param": true }
                },
                "130058": ["1: :true", "2: :15"],
                "999888": ["1: :\"unmapped_str\""]
              }
            }
        """.trimIndent()

        val preview = FlagsStudioEngine.previewImportText(
            rawJson = ibackupJson,
            fileName = "tester_backup.json",
            mappingIndex = idx,
            currentBaseline = emptyMap(),
            currentWorkingEdits = emptyMap()
        )

        assertTrue(preview.isValid)
        assertEquals(StudioConfigFormat.IBACKUP, preview.detectedFormat)
        assertTrue(preview.hasQeOverrides)
        assertEquals(1, preview.unmappedCount)

        val (nextBase, nextEdits, mergedCount) = FlagsStudioEngine.mergeImportedConfiguration(
            preview = preview,
            mergeMode = StudioImportMergeMode.MERGE_COMPATIBLE,
            scope = StudioImportScope.ALL_ENTRIES,
            selectedCategory = null,
            selectedUniversalCodes = emptySet(),
            favoriteUniversalCodes = emptySet(),
            mappingIndex = idx,
            currentBaseline = emptyMap(),
            currentEdits = emptyMap()
        )
        assertEquals(3, mergedCount)
        assertEquals(true, nextBase["130058"]?.get("1")?.value?.boolValue)
        assertEquals(15L, nextBase["130058"]?.get("2")?.value?.longValue)

        // Modify one value and export ALL_FLAGS JSON — verify _qe_overrides_, unmapped entry & modified value preserved!
        val modKey = FlagsStudioEngine.compositeKey("130058", "1")
        val modifiedEdits = nextEdits + (modKey to WorkingSubEdit(
            universalCode = "130058",
            universalName = "ig_loot_android",
            subCode = "1",
            subName = "enabled",
            category = "Direct",
            currentValue = FlagParamValue.ofBoolean(false),
            firstModifiedAt = 1000L,
            lastModifiedAt = 2000L,
            modificationCount = 1,
            lastModifiedSummary = "Disabled"
        ))

        val (exportedJson, count) = FlagsStudioEngine.exportConfiguration(
            scope = FlagsExportScope.ALL_FLAGS,
            format = FlagsExportFormat.JSON,
            allFlags = flags,
            baselineMap = nextBase,
            workingEdits = modifiedEdits,
            envelope = preview.envelope,
            selectedUniversalCodes = emptySet(),
            selectedSubKeys = emptySet(),
            favoriteUniversalCodes = emptySet(),
            favoriteSubKeys = emptySet(),
            categoryOverrides = emptyMap()
        )
        assertEquals(2, count) // 130058 + preserved unmapped 999888
        assertTrue(exportedJson.contains("\"_qe_overrides_\""))
        assertTrue(exportedJson.contains("\"999888\""))
        assertTrue(exportedJson.contains("1: :false"))
        assertTrue(exportedJson.contains("2: :15"))

        val csv = FlagsStudioEngine.exportConfiguration(
            scope = FlagsExportScope.MODIFIED,
            format = FlagsExportFormat.CSV,
            allFlags = flags,
            baselineMap = nextBase,
            workingEdits = modifiedEdits,
            envelope = preview.envelope,
            selectedUniversalCodes = emptySet(),
            selectedSubKeys = emptySet(),
            favoriteUniversalCodes = emptySet(),
            favoriteSubKeys = emptySet(),
            categoryOverrides = emptyMap()
        ).first
        assertTrue(csv.contains("universal_code,universal_name"))
        assertTrue(csv.contains("130058"))
    }

    @Test
    fun `test controller undo redo snapshots atomic draft recovery and bulk rollback`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val controller = FlagsStudioController(app, scope) {}
            val flags = buildSyntheticFlags(20)
            controller.onMappingReloaded(flags)
            controller.updatePreferences { it.copy(confirmBulkOperations = false) }

            // Enable flag 0 & verify undo/redo
            controller.setUniversalFlagEnabled(flags[0], true)
            assertEquals(true, controller.buildRuntimeView(flags[0]).subFlags[0].isEnabledOrNull)
            assertTrue(controller.canUndo.value)

            assertTrue(controller.undoLastChange())
            assertNull(controller.buildRuntimeView(flags[0]).subFlags[0].isEnabledOrNull)
            assertTrue(controller.canRedo.value)

            assertTrue(controller.redoLastChange())
            assertEquals(true, controller.buildRuntimeView(flags[0]).subFlags[0].isEnabledOrNull)

            // Bulk enable all 20 flags, snapshot, and rollback
            controller.prepareBulkOperation("Bulk Enable All", FlagsBulkActionKind.ENABLE, flags)
            runBlocking {
                val deadline = System.currentTimeMillis() + 5000L
                while (controller.lastBulkReport.value == null && System.currentTimeMillis() < deadline) {
                    kotlinx.coroutines.delay(15)
                }
            }
            assertEquals(19, controller.lastBulkReport.value?.affectedUniversalCount)
            controller.createSnapshot("Checkpoint 20 Enabled")

            controller.rollbackLastBulkOperation()
            assertEquals(true, controller.buildRuntimeView(flags[0]).subFlags[0].isEnabledOrNull)
            assertNull(controller.buildRuntimeView(flags[1]).subFlags[0].isEnabledOrNull)

            // Restore snapshot back to all 20 enabled
            val snap = controller.snapshots.value.first { it.label == "Checkpoint 20 Enabled" }
            controller.restoreSnapshot(snap)
            assertEquals(true, controller.buildRuntimeView(flags[5]).subFlags[0].isEnabledOrNull)

            // Atomic working draft save + reload
            FlagsStudioStorage.saveWorkingDraft(
                context = app,
                baseline = controller.baselineMap.value,
                edits = controller.workingEdits.value,
                sourceLabel = "unit_test_draft"
            )
            val loadedDraft = FlagsStudioStorage.loadWorkingDraft(app)
            assertNotNull(loadedDraft)
            assertEquals(controller.workingEdits.value.size, loadedDraft!!.edits.size)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `stress test scale benchmarks from 500 up to 50000 universal flags`() {
        val sizes = listOf(500, 1000, 5000, 7000, 10000, 20000, 50000)
        for (size in sizes) {
            val flags = buildSyntheticFlags(size)
            val tStart = System.currentTimeMillis()

            // Search benchmark
            val queryRes = FlagsStudioSearchAndFilterEngine.queryAndFilter(
                allFlags = flags,
                query = "timeout_ms_${size - 1}",
                searchMode = FlagsSearchMode.GLOBAL,
                searchScope = FlagsSearchScope.ALL_FLAGS,
                filterMode = FlagsFilterMode.ALL,
                sortMode = FlagsSortMode.DEFAULT_MAPPING,
                categoryFilter = null,
                baselineMap = emptyMap(),
                workingEdits = emptyMap(),
                favoriteUniversalCodes = emptySet(),
                favoriteSubKeys = emptySet(),
                pinnedCodes = emptySet(),
                favoriteLabels = emptyMap(),
                favoriteNotes = emptyMap(),
                categoryOverrides = emptyMap(),
                customCategoryOrder = emptyList(),
                selectedUniversalCodes = emptySet(),
                selectedSubKeys = emptySet(),
                newFlagCodes = emptySet(),
                removedFlagCodes = emptySet(),
                updatedFlagCodes = emptySet(),
                newSubKeys = emptySet(),
                removedSubKeys = emptySet(),
                updatedSubKeys = emptySet(),
                maxMaterialize = 200
            )
            assertEquals(1, queryRes.totalMatchingCount)
            assertEquals(1, queryRes.displayViews[0].subFlags.size)
            assertEquals("timeout_ms_${size - 1}", queryRes.displayViews[0].subFlags[0].subName)

            val elapsedMs = System.currentTimeMillis() - tStart
            assertTrue("Query on $size flags took too long (${elapsedMs}ms)", elapsedMs < 4000L)
        }

        // Full 50,000 flag controller validation & export stress check
        val flags50k = buildSyntheticFlags(50_000)
        val validation = FlagsStudioEngine.validateConfiguration(
            allFlags = flags50k,
            baselineMap = emptyMap(),
            workingEdits = emptyMap(),
            envelope = null
        )
        assertTrue(validation.isValid)
        assertEquals(50_000, validation.totalFlagsChecked)
        assertEquals(150_000, validation.totalSubFlagsChecked)
    }

    @Test
    fun `test real built in mapping Askxtylishh loads cleanly into FlagsStudioController`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val idx = MappingIndexService.getOrLoadIndex(app, useCustom = false)
        assertTrue("Built-in mapping should have > 5000 flags", idx.flags.size > 5000)

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val controller = FlagsStudioController(app, scope) {}
            controller.onMappingReloaded(idx.flags)
            val analytics = FlagsStudioEngine.computeAnalytics(
                allFlags = idx.flags,
                baselineMap = emptyMap(),
                workingEdits = emptyMap(),
                favoriteUniversalCodes = emptySet(),
                favoriteSubKeys = emptySet(),
                newFlagCodes = emptySet(),
                removedFlagCodes = emptySet(),
                updatedFlagCodes = emptySet(),
                validationReport = null,
                historyEntries = emptyList(),
                categoryOverrides = emptyMap()
            )
            assertEquals(idx.flags.size, analytics.totalUniversalFlags)
            assertTrue(analytics.categoryBreakdown.isNotEmpty())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `test invalid filter mode, full filtered targets beyond cap, typed bulk edit, and restore original`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val validFlags = buildSyntheticFlags(550)
            val invalidFlag = UniversalFlag(
                code = "",
                name = "",
                subFlags = listOf(SubFlag("1", "broken_sub", "", "", "Direct")),
                category = "Direct",
                originalEntry = ""
            )
            val combined = validFlags + invalidFlag

            // 1. INVALID filter must still return invalidFlag even though query is empty and >400 valid flags precede it
            val invalidFilterRes = FlagsStudioSearchAndFilterEngine.queryAndFilter(
                allFlags = combined,
                query = "",
                searchMode = FlagsSearchMode.GLOBAL,
                searchScope = FlagsSearchScope.ALL_FLAGS,
                filterMode = FlagsFilterMode.INVALID,
                sortMode = FlagsSortMode.DEFAULT_MAPPING,
                categoryFilter = null,
                baselineMap = emptyMap(),
                workingEdits = emptyMap(),
                favoriteUniversalCodes = emptySet(),
                favoriteSubKeys = emptySet(),
                pinnedCodes = emptySet(),
                favoriteLabels = emptyMap(),
                favoriteNotes = emptyMap(),
                categoryOverrides = emptyMap(),
                customCategoryOrder = emptyList(),
                selectedUniversalCodes = emptySet(),
                selectedSubKeys = emptySet(),
                newFlagCodes = emptySet(),
                removedFlagCodes = emptySet(),
                updatedFlagCodes = emptySet(),
                newSubKeys = emptySet(),
                removedSubKeys = emptySet(),
                updatedSubKeys = emptySet(),
                maxMaterialize = 400
            )
            assertEquals(1, invalidFilterRes.totalMatchingCount)
            assertEquals(1, invalidFilterRes.displayViews.size)

            // 2. Controller targetsFilteredFlags() returns all 550 flags matching category even beyond display cap
            val controller = FlagsStudioController(app, scope) {}
            controller.onMappingReloaded(validFlags)
            controller.updatePreferences { it.copy(confirmBulkOperations = false) }
            controller.setSearchQuery("ig_test_")
            val filtered = controller.targetsFilteredFlags()
            assertEquals(550, filtered.size)

            // 3. Typed Bulk Edit sets STRING on UNSET/STRING sub-flags while preserving INTEGER baseline
            val typedFlag = UniversalFlag(
                code = "888001",
                name = "ig_bulk_typed_flag",
                subFlags = listOf(
                    SubFlag("1", "bool_s", "888001", "ig_bulk_typed_flag", "Direct"),
                    SubFlag("2", "unset_s", "888001", "ig_bulk_typed_flag", "Direct")
                ),
                category = "Direct",
                originalEntry = ""
            )
            controller.onMappingReloaded(listOf(typedFlag))
            controller.editSubFlagTypedValue(typedFlag, "1", "bool_s", StudioParamDataType.BOOLEAN, "true")
            controller.prepareBulkOperation(
                title = "Bulk Set String",
                actionKind = FlagsBulkActionKind.EDIT_VALUE,
                targetFlags = listOf(typedFlag),
                editValueText = "123",
                editValueType = StudioParamDataType.STRING
            )
            runBlocking {
                val deadline = System.currentTimeMillis() + 5000L
                while (controller.lastBulkReport.value == null && System.currentTimeMillis() < deadline) {
                    kotlinx.coroutines.delay(15)
                }
            }
            val rv = controller.buildRuntimeView(typedFlag)
            // bool_s remains BOOLEAN true (not coerced to STRING), unset_s becomes STRING "123"
            assertEquals(StudioParamDataType.BOOLEAN, rv.subFlags[0].effectiveType)
            assertEquals(true, rv.subFlags[0].effectiveValue?.boolValue)
            assertEquals(StudioParamDataType.STRING, rv.subFlags[1].effectiveType)
            assertEquals("123", rv.subFlags[1].effectiveValue?.rawText)

            // 4. restoreOriginalConfiguration clears working edits cleanly and supports Undo
            assertTrue(controller.workingEdits.value.isNotEmpty())
            controller.restoreOriginalConfiguration()
            assertTrue(controller.workingEdits.value.isEmpty())
            assertTrue(controller.canUndo.value)
            assertTrue(controller.undoLastChange())
            assertTrue(controller.workingEdits.value.isNotEmpty())
        } finally {
            scope.cancel()
        }
    }
}
