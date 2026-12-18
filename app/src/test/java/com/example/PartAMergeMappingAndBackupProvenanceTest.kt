package com.example

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.data.FlagsStudioSearchAndFilterEngine
import com.example.data.MappingIndexService
import com.example.data.MappingMergeEngine
import com.example.data.MappingMergeStorage
import com.example.data.MappingResult
import com.example.data.MetaConfigRepository
import com.example.data.perf.PerformanceDiagnosticsManager
import com.example.model.*
import com.example.viewmodel.FlagsStudioController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PartAMergeMappingAndBackupProvenanceTest {

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("metatools_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        File(app.filesDir, "custom_mapping.json").delete()
        File(app.filesDir, "mapping_merges").deleteRecursively()
        File(app.filesDir, "flags_studio").deleteRecursively()
        MappingIndexService.invalidateAll()
    }

    private fun buildSyntheticFlags(count: Int, startCode: Int = 100000): List<UniversalFlag> {
        val cats = listOf("Direct", "Reels", "Stories", "Feed", "Camera", "Privacy")
        return List(count) { i ->
            val uCode = (startCode + i).toString()
            val uName = "ig_test_${cats[i % cats.size].lowercase()}_flag_$i"
            val cat = cats[i % cats.size]
            val subs = listOf(
                SubFlag("1", "enabled", uCode, uName, cat),
                SubFlag("2", "sub_opt_$i", uCode, uName, cat)
            )
            UniversalFlag(
                code = uCode,
                name = uName,
                subFlags = subs,
                category = cat,
                originalEntry = "$uCode:$uName:1:enabled:2:sub_opt_$i"
            )
        }
    }

    private fun uFlag(code: String, name: String, cat: String, subs: List<SubFlag>): UniversalFlag {
        return UniversalFlag(code = code, name = name, subFlags = subs, category = cat, originalEntry = "$code:$name")
    }

    private fun runProvFilter(
        flags: List<UniversalFlag>,
        ctrl: FlagsStudioController,
        mode: FlagsFilterMode,
        provU: Map<String, BackupProvenanceRecord> = ctrl.universalProvenance.value,
        provS: Map<String, BackupProvenanceRecord> = ctrl.subProvenance.value,
        sessions: Map<String, BackupImportSession> = ctrl.backupSessions.value.associateBy { it.sessionId },
        sessionFilterId: String? = null
    ): FlagsStudioComputedView {
        return FlagsStudioSearchAndFilterEngine.queryAndFilter(
            allFlags = flags,
            query = "",
            searchMode = FlagsSearchMode.CONTAINS,
            searchScope = FlagsSearchScope.ALL_FLAGS,
            filterMode = mode,
            sortMode = FlagsSortMode.DEFAULT_MAPPING,
            categoryFilter = null,
            baselineMap = ctrl.baselineMap.value,
            workingEdits = ctrl.workingEdits.value,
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
            maxMaterialize = 1000,
            universalProvenanceMap = provU,
            subProvenanceMap = provS,
            backupSessionsById = sessions,
            activeBackupSessionIdFilter = sessionFilterId
        )
    }

    // ==================== PART A: MERGE MAPPING (SCENARIOS 1 - 11) ====================

    @Test
    fun `part A scenarios 1 to 4 - multi-format parsing, validation errors, and full diff counts`() {
        val baseFlags = listOf(
            uFlag("100", "ig_stories_sticker", "Stories", listOf(SubFlag("1", "enabled", "100", "ig_stories_sticker", "Stories"))),
            uFlag("200", "ig_reels_hdr", "Reels", listOf(SubFlag("1", "is_hdr", "200", "ig_reels_hdr", "Reels"))),
            uFlag("300", "ig_old_deprecated", "General", listOf(SubFlag("1", "legacy", "300", "ig_old_deprecated", "General")))
        )

        // Format 1: METATOOLS_COLON_ARRAY with new universal, new subflag, same-ID conflict, duplicate, malformed line
        val colonIncoming = """
            [
              "100:ig_stories_sticker:1:enabled:2:poll_enabled",
              "200:ig_reels_hdr_renamed:1:is_hdr",
              "400:ig_direct_notes_v2:1:enabled",
              "400:ig_direct_notes_v2:1:enabled",
              "bad_entry_missing_colon"
            ]
        """.trimIndent()
        val colonPreview = MappingMergeEngine.analyzeMergeFromText(colonIncoming, "colon.json", baseFlags, "Askxtylishh.json", false)
        assertTrue(colonPreview.isValid)
        assertEquals(IncomingMappingFormat.METATOOLS_COLON_ARRAY, colonPreview.incomingFormat)
        assertTrue(colonPreview.newUniversalCount >= 1)
        assertTrue(colonPreview.newSubFlagCount >= 1)
        assertTrue(colonPreview.conflictCount >= 1)
        assertTrue(colonPreview.duplicateCount >= 1)
        assertTrue(colonPreview.removedOutdatedCount >= 1)
        assertTrue(colonPreview.lineIssues.isNotEmpty())

        // Format 2: STRUCTURED_MAPPING_JSON
        val structuredIncoming = """
            {
              "mappings": [
                {
                  "code": "500",
                  "name": "ig_camera_night_mode",
                  "category": "Camera",
                  "subFlags": [
                    {"code": "1", "name": "is_enabled"},
                    {"code": "2", "name": "exposure_ms"}
                  ]
                }
              ]
            }
        """.trimIndent()
        val structPreview = MappingMergeEngine.analyzeMergeFromText(structuredIncoming, "structured.json", baseFlags, "Askxtylishh.json", false)
        assertTrue(structPreview.isValid)
        assertEquals(IncomingMappingFormat.STRUCTURED_MAPPING_JSON, structPreview.incomingFormat)
        assertEquals(1, structPreview.newUniversalCount)

        // Format 3: KEYED_OBJECT_MAP
        val keyedIncoming = """
            {
              "600": {
                "name": "ig_feed_carousel_zoom",
                "sub_flags": {"1": "enabled", "2": "max_scale"}
              }
            }
        """.trimIndent()
        val keyedPreview = MappingMergeEngine.analyzeMergeFromText(keyedIncoming, "keyed.json", baseFlags, "Askxtylishh.json", false)
        assertTrue(keyedPreview.isValid)
        assertEquals(IncomingMappingFormat.KEYED_OBJECT_MAP, keyedPreview.incomingFormat)
        assertEquals(1, keyedPreview.newUniversalCount)

        // Scenario 3: Malformed / invalid mapping file rejected prior to any write
        val broken = """{ invalid json !!!"""
        val invalidPreview = MappingMergeEngine.analyzeMergeFromText(broken, "broken.json", baseFlags, "Askxtylishh.json", false)
        assertFalse(invalidPreview.isValid)
        assertNotNull(invalidPreview.validationError)
    }

    @Test
    fun `part A scenarios 5 to 11 - transactional merge on builtin and custom, conflict strategies, idempotency, snapshot rollback, and backup isolation`() = runBlocking {
        val repo = MetaConfigRepository(app)
        val initialFlags = repo.getAllFlags()
        val initialSource = repo.getActiveMappingSource()
        assertFalse(initialSource.isCustom)
        assertTrue(initialFlags.isNotEmpty())
        val baseCount = initialFlags.size
        val sampleExisting = initialFlags.first()

        // Setup a user backup toggle BEFORE merging mapping
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val studio = FlagsStudioController(app, scope) {}
        studio.onMappingReloaded(initialFlags)
        studio.setUniversalFlagEnabled(sampleExisting, true)
        assertTrue(studio.buildRuntimeView(sampleExisting).enabledCount > 0)

        // Scenario 5 & 6: Merge new Universal + new Sub-Flag onto existing entry into Built-in active mapping
        val incomingJson = """
            [
              "${sampleExisting.code}:${sampleExisting.name}:9991:extra_merged_subflag",
              "999901:ig_merged_new_feature:1:enable_flag:2:threshold",
              "999902:ig_merged_second_feature:1:active"
            ]
        """.trimIndent()
        val preview = MappingMergeEngine.analyzeMergeFromText(
            rawJson = incomingJson,
            incomingName = "incoming_update.json",
            baseFlags = initialFlags,
            baseSourceName = initialSource.name,
            baseIsCustom = false
        )
        assertTrue(preview.isValid)
        assertEquals(2, preview.newUniversalCount)
        assertTrue(preview.newSubFlagCount >= 1)

        val (mergeResult, mergedSource) = repo.executeTransactionalMerge(
            preview = preview,
            mode = MergeExecutionMode.FULL_ADDITIVE,
            conflictResolution = MergeConflictResolution.KEEP_BASE
        )
        assertTrue(mergeResult.success)
        assertEquals("Mapping Merged Successfully!", mergeResult.message)
        assertNotNull(mergedSource)
        assertTrue(MappingMergeStorage.isMergedMappingActive(app))
        assertEquals(baseCount + 2, mergeResult.mergedUniversalCount)
        assertTrue(mergeResult.verificationSha256.isNotBlank())

        // Reload flags cleanly and verify existing entries + new merged entries + backup toggle preservation
        val postMergeFlags = repo.getAllFlags()
        studio.onMappingReloaded(postMergeFlags)
        assertEquals(baseCount + 2, postMergeFlags.size)
        assertNotNull(postMergeFlags.firstOrNull { it.code == "999901" })
        val updatedSample = postMergeFlags.first { it.code == sampleExisting.code }
        assertTrue(updatedSample.subFlags.any { it.code == "9991" && it.name == "extra_merged_subflag" })
        // Scenario 10: User flag edit survived mapping merge untouched!
        assertTrue(studio.buildRuntimeView(updatedSample).enabledCount > 0)

        // Scenario 9: Idempotent re-merge of exact same incoming file yields 0 new items
        val secondPreview = MappingMergeEngine.analyzeMergeFromText(
            rawJson = incomingJson,
            incomingName = "incoming_update.json",
            baseFlags = postMergeFlags,
            baseSourceName = mergedSource!!.name,
            baseIsCustom = true
        )
        assertEquals(0, secondPreview.newUniversalCount)
        assertEquals(0, secondPreview.newSubFlagCount)

        // Scenario 6B: Merge onto existing custom mapping base + Scenario 7: Conflict resolution
        val customBaseUri = File(app.filesDir, "temp_custom.json").apply {
            writeText("""["888001:custom_base_flag:1:enabled", "888002:custom_conflict_flag:1:flag_v1"]""")
        }
        val importCustomRes = repo.importCustomMapping(Uri.fromFile(customBaseUri), "my_custom.json")
        assertTrue(importCustomRes is MappingResult.Success)
        val customFlags = repo.getAllFlags()
        val conflictIncoming = """["888002:custom_renamed_conflict:1:flag_v1", "888003:added_to_custom:1:enabled"]"""

        // Test PREFER_INCOMING conflict strategy
        val customPreview = MappingMergeEngine.analyzeMergeFromText(conflictIncoming, "custom_patch.json", customFlags, "my_custom.json", true)
        assertTrue(customPreview.conflictCount >= 1)
        val preferSelected = customPreview.copy(entries = customPreview.entries.map {
            if (it.diffKind == MergeDiffKind.CONFLICT) it.copy(isSelected = true) else it
        })
        val (customMergeRes, _) = repo.executeTransactionalMerge(
            preview = preferSelected,
            mode = MergeExecutionMode.STRICT_CONFIRMED_SYNC,
            conflictResolution = MergeConflictResolution.PREFER_INCOMING
        )
        assertTrue(customMergeRes.success)
        val afterCustomMerge = repo.getAllFlags()
        assertEquals("custom_renamed_conflict", afterCustomMerge.first { it.code == "888002" }.name)
        assertNotNull(afterCustomMerge.firstOrNull { it.code == "888003" })

        // Scenario 11: Snapshot restore reverts to pre-merge custom base, and restoreBuiltInMapping clears merged marker
        val restoreRes = repo.restorePreMergeSnapshot(customMergeRes.snapshotId!!)
        assertTrue(restoreRes is MappingResult.Success)
        assertEquals(2, repo.getAllFlags().size)
        assertEquals("custom_conflict_flag", repo.getAllFlags().first { it.code == "888002" }.name)

        val builtInRestore = repo.restoreBuiltInMapping()
        assertTrue(builtInRestore is MappingResult.Success)
        assertFalse(MappingMergeStorage.isMergedMappingActive(app))

        scope.cancel()
    }

    @Test
    fun `part A scenarios 7 and 8 - merge modes and selective entry filtering`() {
        val base = listOf(
            uFlag("10", "flag_alpha", "Reels", listOf(SubFlag("1", "on", "10", "flag_alpha", "Reels"))),
            uFlag("20", "flag_beta", "Stories", listOf(SubFlag("1", "on", "20", "flag_beta", "Stories")))
        )
        val incoming = """
            [
              "10:flag_alpha:2:new_sub_on_alpha",
              "30:flag_gamma:1:enabled",
              "40:flag_delta:1:enabled"
            ]
        """.trimIndent()
        val preview = MappingMergeEngine.analyzeMergeFromText(incoming, "selective.json", base, "base.json", false)

        // NEW_FLAGS_ONLY ignores new sub-flag on flag_alpha when applied cleanly
        val (onlyNewFlags, statsNewOnly) = MappingMergeEngine.applyMergeTransform(
            baseFlags = base,
            preview = preview,
            mode = MergeExecutionMode.NEW_FLAGS_ONLY,
            conflictResolution = MergeConflictResolution.KEEP_BASE
        )
        assertEquals(4, onlyNewFlags.size)
        assertEquals(1, onlyNewFlags.first { it.code == "10" }.subFlags.size)
        assertEquals(2, statsNewOnly.addedUniversals)
        assertEquals(2, statsNewOnly.addedSubFlags)

        // Selective preview entries: pick ONLY flag_gamma ("30"), skip flag_delta ("40")
        val manualSelection = preview.copy(
            entries = preview.entries.map { entry ->
                entry.copy(isSelected = entry.universalCode == "30")
            }
        )
        val (selectiveMerged, _) = MappingMergeEngine.applyMergeTransform(
            baseFlags = base,
            preview = manualSelection,
            mode = MergeExecutionMode.FULL_ADDITIVE,
            conflictResolution = MergeConflictResolution.KEEP_BASE
        )
        assertNotNull(selectiveMerged.firstOrNull { it.code == "30" })
        assertNull(selectiveMerged.firstOrNull { it.code == "40" })
    }

    // ==================== PART B: BACKUP PROVENANCE & CONTROLS (SCENARIOS 12 - 22) ====================

    private suspend fun awaitCondition(timeoutMs: Long = 5000L, predicate: () -> Boolean) {
        val start = System.currentTimeMillis()
        while (!predicate()) {
            if (System.currentTimeMillis() - start > timeoutMs) {
                fail("Timed out after ${timeoutMs}ms waiting for condition")
            }
            delay(15)
        }
    }

    @Test
    fun `part B scenarios 12 to 22 - backup badges, manual toggle isolation, filters, clear provenance, and cold reopen persistence`() = runBlocking {
        val flags = listOf(
            uFlag(
                code = "1001",
                name = "ig_backup_enabled_u",
                cat = "Reels",
                subs = listOf(
                    SubFlag("1", "enabled", "1001", "ig_backup_enabled_u", "Reels"),
                    SubFlag("2", "sub_off_in_backup", "1001", "ig_backup_enabled_u", "Reels")
                )
            ),
            uFlag(
                code = "1002",
                name = "ig_backup_disabled_u",
                cat = "Stories",
                subs = listOf(
                    SubFlag("1", "enabled", "1002", "ig_backup_disabled_u", "Stories")
                )
            ),
            uFlag(
                code = "1003",
                name = "ig_manual_only_u",
                cat = "Direct",
                subs = listOf(
                    SubFlag("1", "enabled", "1003", "ig_manual_only_u", "Direct")
                )
            )
        )

        val backupJson = """
            {
              "1001": [
                "1: :true",
                "2: :false"
              ],
              "1002": [
                "1: :false"
              ]
            }
        """.trimIndent()

        val scope1 = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val ctrl1 = FlagsStudioController(app, scope1) {}
            awaitCondition { ctrl1.initialLoadDone.value }
            ctrl1.onMappingReloaded(flags)

            // Scenario 20: Enhanced Import Preview counts Universals & Sub-Flags enable/disable
            ctrl1.previewImportFromRawJson(backupJson, "test_backup.json")
            awaitCondition { ctrl1.importPreview.value != null && ctrl1.busyMessage.value == null }
            val preview = ctrl1.importPreview.value!!
            assertTrue(preview.isValid)
            assertEquals(1, preview.universalsToEnableCount)
            assertEquals(0, preview.universalsToDisableCount)
            assertEquals(1, preview.subsToEnableCount)
            assertEquals(2, preview.subsToDisableCount)

            // Apply backup
            ctrl1.applyImportPreview(StudioImportMergeMode.MERGE_COMPATIBLE, StudioImportScope.ALL_ENTRIES, null, false)
            awaitCondition { ctrl1.importPreview.value == null && ctrl1.busyMessage.value == null }

            // Scenario 12 & 13: Backup-enabled Universal & Sub-Flag show BACKUP badge
            val rv1001 = ctrl1.buildRuntimeView(flags[0])
            assertTrue(rv1001.hasBackupSourceBadge)
            assertTrue(rv1001.subFlags[0].hasBackupSourceBadge) // 1: true -> BACKUP badge
            assertFalse(rv1001.subFlags[1].hasBackupSourceBadge) // 2: false -> NO badge!

            // Scenario 14: Backup-disabled Universal flag has NO BACKUP badge
            val rv1002 = ctrl1.buildRuntimeView(flags[1])
            assertFalse(rv1002.hasBackupSourceBadge)
            assertFalse(rv1002.subFlags[0].hasBackupSourceBadge)

            // Scenario 15: Manually enabling a non-backup flag OR a backup-disabled flag does NOT add BACKUP badge
            ctrl1.setUniversalFlagEnabled(flags[1], true)
            ctrl1.setUniversalFlagEnabled(flags[2], true)
            assertFalse(ctrl1.buildRuntimeView(flags[1]).hasBackupSourceBadge)
            assertFalse(ctrl1.buildRuntimeView(flags[2]).hasBackupSourceBadge)
            assertTrue(ctrl1.buildRuntimeView(flags[2]).enabledCount > 0)

            // Scenario 16 & 17: Toggling backup-enabled flag OFF preserves BACKUP badge & marks modified-post-import
            ctrl1.setUniversalFlagEnabled(flags[0], false)
            val rv1001AfterOff = ctrl1.buildRuntimeView(flags[0])
            assertEquals(0, rv1001AfterOff.enabledCount)
            assertTrue(rv1001AfterOff.hasBackupSourceBadge)
            assertTrue(rv1001AfterOff.isModifiedAfterBackupImport)
            assertTrue(rv1001AfterOff.subFlags[0].hasBackupSourceBadge)

            // Scenario 19: Filter checks (BACKUP_SOURCE_ONLY, HIDE_BACKUP_SOURCE, BACKUP_DIFFERS_FROM_IMPORTED)
            val onlyBackupRes = runProvFilter(flags, ctrl1, FlagsFilterMode.BACKUP_SOURCE_ONLY)
            assertEquals(listOf("1001"), onlyBackupRes.displayViews.map { it.flag.code })

            val hideBackupRes = runProvFilter(flags, ctrl1, FlagsFilterMode.HIDE_BACKUP_SOURCE)
            assertEquals(listOf("1002", "1003"), hideBackupRes.displayViews.map { it.flag.code })

            val differsRes = runProvFilter(flags, ctrl1, FlagsFilterMode.BACKUP_DIFFERS_FROM_IMPORTED)
            assertTrue(differsRes.displayViews.any { it.flag.code == "1001" })

            // Scenario 18: Toggle backup flag back ON, then recreate controller to simulate full cold reopen
            ctrl1.setUniversalFlagEnabled(flags[0], true)
            ctrl1.flushPendingPersistence()
        } finally {
            scope1.cancel()
        }

        // Cold Reopen Check (new FlagsStudioController loads persisted draft + backup_provenance.json)
        val scope2 = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val ctrl2 = FlagsStudioController(app, scope2) {}
            awaitCondition { ctrl2.initialLoadDone.value }
            ctrl2.onMappingReloaded(flags)
            val reopened1001 = ctrl2.buildRuntimeView(flags[0])
            val reopened1003 = ctrl2.buildRuntimeView(flags[2])
            assertEquals(2, reopened1001.enabledCount)
            assertTrue(reopened1001.hasBackupSourceBadge)
            assertTrue(reopened1001.subFlags[0].hasBackupSourceBadge)
            assertFalse(reopened1001.subFlags[1].hasBackupSourceBadge)
            assertFalse(reopened1003.hasBackupSourceBadge)
            assertEquals(1, reopened1003.enabledCount)

            // Independent Sub-Flag toggle works without mutating sibling sub-flag or provenance badge
            ctrl2.toggleSubFlagBoolean(flags[0], flags[0].subFlags[1], desiredEnabled = false)
            assertEquals(1, ctrl2.buildRuntimeView(flags[0]).enabledCount)

            // Scenario 21 & 22: Clear All Provenance strips BACKUP badges WITHOUT flipping active flag states!
            ctrl2.clearAllProvenance()
            ctrl2.flushPendingPersistence()
            val afterClear1001 = ctrl2.buildRuntimeView(flags[0])
            assertFalse(afterClear1001.hasBackupSourceBadge)
            assertFalse(afterClear1001.subFlags[0].hasBackupSourceBadge)
            assertEquals(1, afterClear1001.enabledCount) // Still ON!
            assertEquals(true, afterClear1001.subFlags[0].isEnabledOrNull)
            assertEquals(false, afterClear1001.subFlags[1].isEnabledOrNull)
        } finally {
            scope2.cancel()
        }
    }

    // ==================== SCALE & PERFORMANCE BENCHMARKS (10k / 50k + SELF-CHECK) ====================

    @Test
    fun `scale benchmark 10k merge and 50k provenance filtering and live diagnostics self-check`() {
        val base10k = buildSyntheticFlags(10_000, startCode = 100000)
        val incoming2kText = buildString {
            append('[')
            for (i in 0 until 1000) {
                if (i > 0) append(',')
                val c = 100000 + i
                append("\"$c:ig_test_direct_flag_$i:1:enabled\"")
            }
            for (i in 0 until 1000) {
                val c = 900000 + i
                append(",\"$c:ig_new_scale_flag_$i:1:enabled\"")
            }
            append(']')
        }

        val t0 = System.nanoTime()
        val diffReport = MappingMergeEngine.analyzeMergeFromText(incoming2kText, "scale.json", base10k, "base10k.json", false)
        val (merged11k, _) = MappingMergeEngine.applyMergeTransform(base10k, diffReport, MergeExecutionMode.FULL_ADDITIVE, MergeConflictResolution.KEEP_BASE)
        val mergeMs = (System.nanoTime() - t0) / 1_000_000L
        assertEquals(11_000, merged11k.size)
        assertTrue("10k+ merge took ${mergeMs}ms", mergeMs < 15_000L)

        // 50,000 flags provenance filtering benchmark
        val flags50k = buildSyntheticFlags(50_000, startCode = 200000)
        val provU = HashMap<String, BackupProvenanceRecord>(500)
        for (i in 0 until 500) {
            val code = (200000 + i * 50).toString()
            provU[code] = BackupProvenanceRecord(
                key = code,
                universalCode = code,
                includedInBackup = true,
                enabledByBackup = true,
                importSessionId = "bench_sess",
                backupName = "bench.json"
            )
        }
        val tFilter0 = System.nanoTime()
        val filter50kRes = FlagsStudioSearchAndFilterEngine.queryAndFilter(
            allFlags = flags50k,
            query = "",
            searchMode = FlagsSearchMode.CONTAINS,
            searchScope = FlagsSearchScope.ALL_FLAGS,
            filterMode = FlagsFilterMode.BACKUP_SOURCE_ONLY,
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
            maxMaterialize = 600,
            universalProvenanceMap = provU,
            subProvenanceMap = emptyMap(),
            backupSessionsById = emptyMap()
        )
        val filter50kMs = (System.nanoTime() - tFilter0) / 1_000_000L
        assertEquals(500, filter50kRes.totalMatchingCount)
        assertTrue("50k provenance filter took ${filter50kMs}ms", filter50kMs < 10_000L)

        // Live Diagnostics QA Self-Check passes 4/4
        val qa = PerformanceDiagnosticsManager.runSelfCheckVerification(app, flags50k.take(100))
        assertEquals(qa.totalCount, qa.passedCount)
        assertTrue(qa.totalCount >= 4)
    }
}
