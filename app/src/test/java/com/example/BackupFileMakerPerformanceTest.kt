package com.example

import android.app.Application
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.data.BackupFileMakerEngine
import com.example.data.BackupFileMakerStorage
import com.example.data.MappingIndexService
import com.example.data.StreamingJsonIo
import com.example.data.perf.PerformanceDiagnosticsManager
import com.example.model.BackupExportScope
import com.example.model.BackupMakerExportFormat
import com.example.model.BackupMakerMappingChoice
import com.example.model.BackupMakerSection
import com.example.model.BackupMakerWorkspaceSummary
import com.example.model.MakerFilterOption
import com.example.model.MakerHushGramMetadata
import com.example.model.MakerIBackupMetadata
import com.example.model.MakerInstaAirMetadata
import com.example.model.MakerSearchTarget
import com.example.model.MakerSortOrder
import com.example.model.SubFlag
import com.example.model.UniversalFlag
import com.example.viewmodel.BackupFileMakerViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import okio.Buffer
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
import java.io.ByteArrayInputStream
import java.io.File

/**
 * Dedicated benchmark and stress suite for Backup File Maker across 500 -> 50,000+ flags,
 * heavy multi-subflag entries, indexed search & O(1) toggle latency, streaming Moshi storage,
 * atomic SAF exports for all 4 formats, and ViewModel undo/redo/selection stability.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackupFileMakerPerformanceTest {

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        PerformanceDiagnosticsManager.resetMetrics()
        MappingIndexService.invalidateAll()
    }

    private fun generateMappingFlags(count: Int, subsPerFlag: Int = 3): List<UniversalFlag> {
        val cats = arrayOf("Reels", "Stories", "Direct", "Feed", "Camera", "Explore", "Other")
        val prefixes = arrayOf("ig_reels", "ig_stories", "ig_direct", "ig_feed", "ig_camera", "ig_explore", "ig4a_misc")
        val list = ArrayList<UniversalFlag>(count)
        for (i in 0 until count) {
            val code = (200_000 + i).toString()
            val cat = cats[i % cats.size]
            val name = "${prefixes[i % prefixes.size]}_maker_flag_$i"
            val subs = ArrayList<SubFlag>(subsPerFlag)
            for (s in 0 until subsPerFlag) {
                subs.add(
                    SubFlag(
                        code = s.toString(),
                        name = "sub_param_${s}_flag_$i",
                        parentFlagCode = code,
                        parentFlagName = name,
                        category = cat
                    )
                )
            }
            list.add(
                UniversalFlag(
                    code = code,
                    name = name,
                    subFlags = subs,
                    category = cat,
                    originalEntry = "$code:$name"
                )
            )
        }
        return list
    }

    @Test
    fun `benchmark BackupFileMaker across 500 to 50000 universal flags`() {
        val scales = listOf(500, 5_000, 7_000, 10_000, 20_000, 50_000)
        for (scale in scales) {
            val rawMapping = generateMappingFlags(scale, subsPerFlag = 2)

            val tStart = System.currentTimeMillis()
            val makerFlags = BackupFileMakerEngine.buildFromMapping(rawMapping, enableAllInitially = (scale == 50_000))
            assertEquals(scale, makerFlags.size)

            val searchIndex = BackupFileMakerEngine.buildSearchIndex(makerFlags)
            assertEquals(scale, searchIndex.flagsCount)

            val stats = BackupFileMakerEngine.computeDashboardStats(makerFlags, emptySet(), emptyMap(), 0)
            val catStats = BackupFileMakerEngine.computeCategoryStats(makerFlags, emptySet())
            assertEquals(scale, stats.totalUniversalFlags)
            assertEquals(scale * 2, stats.totalSubFlags)
            assertTrue(catStats.isNotEmpty())

            // Indexed search on tail item
            val targetName = "maker_flag_${scale - 1}"
            val searchRes = BackupFileMakerEngine.searchAndFilter(
                flags = makerFlags,
                query = targetName,
                searchTarget = MakerSearchTarget.ALL,
                filterOption = MakerFilterOption.ALL,
                categoryFilter = "See All Flags",
                sortOrder = MakerSortOrder.FLAG_NUMBER,
                selectedFlagIds = emptySet(),
                searchIndex = searchIndex
            )
            assertEquals(1, searchRes.size)
            assertEquals((200_000 + scale - 1).toString(), searchRes.first().code)

            // O(1) incremental stats update latency check
            val before = makerFlags[scale - 1]
            val after = before.copy(isEnabled = !before.isEnabled, isModified = true)
            val tToggleStart = System.nanoTime()
            val (nextStats, _) = BackupFileMakerEngine.updateStatsAfterSingleFlagChange(stats, catStats, before, after)
            val toggleMicros = (System.nanoTime() - tToggleStart) / 1_000L
            assertEquals(stats.modifiedFlags + 1, nextStats.modifiedFlags)
            assertTrue("O(1) stats update took ${toggleMicros}us at scale=$scale", toggleMicros < 50_000L)

            // Fast capped live preview check
            val preview = BackupFileMakerEngine.buildLivePreview(
                format = BackupMakerExportFormat.IBACKUP,
                flagsToExport = makerFlags,
                iBackupMeta = MakerIBackupMetadata(name = "Bench_$scale", author = "QA", releaseDate = "2026-12-04T00:00:00Z"),
                instaAirMeta = MakerInstaAirMetadata(),
                hushGramMeta = MakerHushGramMetadata(),
                qeOverridesRawJson = "[]",
                maxFlagsInPreview = 40
            )
            assertTrue(preview.contains("\"manifest_version\""))
            val elapsedMs = System.currentTimeMillis() - tStart
            assertTrue("Scale $scale pipeline exceeded budget: ${elapsedMs}ms", elapsedMs < 25_000L)
        }
    }

    @Test
    fun `heavy multi-subflag benchmark 1000 flags and 600 subflags single parent stream cleanly`() {
        // 1 flag with 600 subflags + 999 normal flags
        val subHeavyList = ArrayList<UniversalFlag>(1_000)
        val giantSubs = (0 until 600).map { s ->
            SubFlag(code = s.toString(), name = "mega_sub_$s", parentFlagCode = "999000", parentFlagName = "ig_mega_container", category = "Reels")
        }
        subHeavyList.add(UniversalFlag(code = "999000", name = "ig_mega_container", subFlags = giantSubs, category = "Reels", originalEntry = "999000:ig_mega_container"))
        subHeavyList.addAll(generateMappingFlags(999, subsPerFlag = 10))

        val built = BackupFileMakerEngine.buildFromMapping(subHeavyList, enableAllInitially = true)
        val idx = BackupFileMakerEngine.buildSearchIndex(built)
        val found = BackupFileMakerEngine.searchAndFilter(
            flags = built,
            query = "mega_sub_599",
            searchTarget = MakerSearchTarget.SUBFLAG_NAME,
            filterOption = MakerFilterOption.ALL,
            categoryFilter = "See All Flags",
            sortOrder = MakerSortOrder.FLAG_NUMBER,
            selectedFlagIds = emptySet(),
            searchIndex = idx
        )
        assertEquals(1, found.size)
        assertEquals("999000", found.first().code)

        // Export and re-parse checking all 600 subflags survive intact
        val sink = Buffer()
        BackupFileMakerEngine.writeFormatToSink(
            sink = sink,
            format = BackupMakerExportFormat.STANDARD_JSON,
            flagsToExport = built,
            iBackupMeta = MakerIBackupMetadata(),
            instaAirMeta = MakerInstaAirMetadata(),
            hushGramMeta = MakerHushGramMetadata(),
            qeOverridesRawJson = "[]",
            pretty = false
        )
        val bytes = sink.readByteArray()
        val parsed = BackupFileMakerEngine.parseTemplateStream(ByteArrayInputStream(bytes), "heavy_subs.json").getOrThrow()
        assertEquals(1_000, parsed.flags.size)
        val mega = parsed.flags.first { it.code == "999000" }
        assertEquals(600, mega.subFlags.size)
    }

    @Test
    fun `atomic writeToUriSafeAtomic exports all 4 formats cleanly and cleans up temp files`() = runBlocking<Unit> {
        val sampleFlags = BackupFileMakerEngine.buildFromMapping(generateMappingFlags(250, subsPerFlag = 2), enableAllInitially = true)
        val iMeta = MakerIBackupMetadata(id = 777L, name = "AtomicIBackup", author = "Tester", version = "2.11.83", releaseDate = "2026-12-04T12:00:00Z")
        val airMeta = MakerInstaAirMetadata(
            hostPackage = "com.instagram.android",
            hostVersion = "430.0.0.10.100",
            hostCodeText = "400100100",
            schemaSha256 = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
            schemaParametersText = "7000"
        )
        val hushMeta = MakerHushGramMetadata(
            hostPackage = "com.instagram.android",
            hostVersion = "431.0.0.20.200",
            hostCodeText = "400200200",
            schemaSha256 = "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb",
            schemaParametersText = "7500"
        )

        val tempDir = File(app.cacheDir, "atomic_test_out").apply { mkdirs() }
        for (fmt in BackupMakerExportFormat.entries) {
            val validation = BackupFileMakerEngine.validateFormat(fmt, sampleFlags, iMeta, airMeta, hushMeta, 0)
            assertTrue("Expected valid format ${fmt.name}", validation.isValid)

            val outFile = File(tempDir, "out_${fmt.name}${fmt.extension}")
            val outUri = Uri.fromFile(outFile)
            val bytesWritten = StreamingJsonIo.writeToUriSafeAtomic(app, outUri, "backup_file_maker_test") { sink ->
                BackupFileMakerEngine.writeFormatToSink(
                    sink = sink,
                    format = fmt,
                    flagsToExport = sampleFlags,
                    iBackupMeta = iMeta,
                    instaAirMeta = airMeta,
                    hushGramMeta = hushMeta,
                    qeOverridesRawJson = "[\"qe_keep\"]",
                    pretty = false
                )
            }
            assertTrue(bytesWritten > 100L)
            assertTrue(outFile.exists() && outFile.length() == bytesWritten)
            val rootObj = JSONObject(outFile.readText())
            when (fmt) {
                BackupMakerExportFormat.STANDARD_JSON -> assertTrue(rootObj.has("200000:"))
                BackupMakerExportFormat.IBACKUP -> assertEquals(2, rootObj.getInt("manifest_version"))
                BackupMakerExportFormat.INSTA_AIR -> assertEquals("InstaAir-overrides", rootObj.getString("project"))
                BackupMakerExportFormat.HUSH_GRAM -> assertEquals("HushGram-overrides", rootObj.getString("project"))
            }
            outFile.delete()
        }

        // Verify cancellation inside atomic writer leaves no stray .tmp files
        val cancelFile = File(tempDir, "cancelled.json")
        var cancelledThrown = false
        try {
            StreamingJsonIo.writeToUriSafeAtomic(app, Uri.fromFile(cancelFile), "cancel_probe") {
                throw CancellationException("Simulated user cancel mid-export")
            }
        } catch (_: CancellationException) {
            cancelledThrown = true
        }
        assertTrue(cancelledThrown)
        val leftoverTmps = app.cacheDir.listFiles { _, name -> name.startsWith("cancel_probe_stage_") }
        assertTrue("Expected zero leftover stage temp files", leftoverTmps == null || leftoverTmps.isEmpty())
        tempDir.deleteRecursively()
    }

    @Test
    fun `streaming Moshi workspace storage roundtrips 10000 flags accurately and quickly`() {
        val rawMapping = generateMappingFlags(10_000, subsPerFlag = 2)
        val built = BackupFileMakerEngine.buildFromMapping(rawMapping, enableAllInitially = false).toMutableList()
        // Modify first and last flag
        built[0] = built[0].copy(isEnabled = true, isModified = true, note = "Top note")
        built[9_999] = built[9_999].copy(isEnabled = true, isFavorite = true, isModified = true)
        val selIds = setOf(built[0].id, built[9_999].id)

        val summary = BackupMakerWorkspaceSummary(
            id = "ws_perf_10k",
            name = "Perf Workspace 10K",
            mappingChoice = BackupMakerMappingChoice.BUILT_IN,
            sourceLabel = "synthetic_10k.json",
            universalCount = built.size,
            enabledCount = 2,
            modifiedCount = 2
        )
        val airMeta = MakerInstaAirMetadata(hostVersion = "429.0", hostCodeText = "12345", schemaSha256 = "0".repeat(64), schemaParametersText = "500")
        val hushMeta = MakerHushGramMetadata() // strictly isolated & untouched!

        val t0 = System.currentTimeMillis()
        BackupFileMakerStorage.saveWorkspacePayload(
            context = app,
            summary = summary,
            iBackupMeta = MakerIBackupMetadata(name = "WS10K"),
            instaAirMeta = airMeta,
            hushGramMeta = hushMeta,
            qeOverridesRawJson = "[\"qe_1\"]",
            preservedExtraEntries = mapOf("custom_extra" to "42"),
            flags = built,
            selectedFlagIds = selIds
        )
        val loaded = BackupFileMakerStorage.loadWorkspacePayload(app, "ws_perf_10k")
        val elapsedMs = System.currentTimeMillis() - t0

        assertNotNull(loaded)
        assertEquals(10_000, loaded!!.flags.size)
        assertEquals(2, loaded.selectedFlagIds.size)
        assertTrue(loaded.flags[0].isEnabled)
        assertEquals("Top note", loaded.flags[0].note)
        assertTrue(loaded.flags[9_999].isFavorite)
        assertEquals("429.0", loaded.instaAirMeta.hostVersion)
        assertEquals("", loaded.hushGramMeta.hostVersion) // strictly isolated!
        assertEquals("42", loaded.preservedExtraEntries["custom_extra"])
        assertTrue("10K save+load exceeded 8s: ${elapsedMs}ms", elapsedMs < 8_000L)

        BackupFileMakerStorage.deleteWorkspace(app, "ws_perf_10k")
    }

    @Test
    fun `viewModel O1 toggle preserves subflag values supports delta undo redo and category selection`() = runBlocking<Unit> {
        val vm = BackupFileMakerViewModel(app)
        vm.createEmptyBackupWorkspace("BenchVM")
        delay(120)

        vm.addCustomUniversalFlag(
            code = "77100",
            name = "ig_reels_bench_switch",
            category = "Reels",
            isEnabled = false,
            initialSubs = listOf(
                com.example.model.MakerSubFlag(number = 1, code = "0", name = "keep_false_val", value = "false"),
                com.example.model.MakerSubFlag(number = 2, code = "1", name = "keep_int_val", value = "250")
            )
        )
        delay(120)
        val created = vm.flags.value.firstOrNull()
        assertNotNull(created)
        assertFalse(created!!.isEnabled)

        // Toggle universal switch ON -> must NOT overwrite subflag values!
        vm.toggleUniversalSwitch(created.id)
        val afterToggle = vm.flags.value.first()
        assertTrue(afterToggle.isEnabled)
        assertEquals("false", afterToggle.subFlags[0].value)
        assertEquals("250", afterToggle.subFlags[1].value)
        assertEquals(1, vm.dashboardStats.value.enabledFlags)

        // Delta Undo -> reverts switch back to false
        assertTrue(vm.canUndo.value)
        vm.undo()
        assertFalse(vm.flags.value.first().isEnabled)
        assertEquals(0, vm.dashboardStats.value.enabledFlags)

        // Delta Redo -> restores switch back to true
        assertTrue(vm.canRedo.value)
        vm.redo()
        assertTrue(vm.flags.value.first().isEnabled)

        // Selection & category expand checks
        vm.toggleSelectFlag(created.id)
        assertEquals(1, vm.selectedFlagIds.value.size)
        assertEquals(1, vm.dashboardStats.value.selectedFlags)

        vm.setSection(BackupMakerSection.EXPORT)
        vm.toggleCategoryExpanded("Reels")
        assertTrue(vm.expandedCategoryNames.value.contains("Reels"))

        // Validation blocks empty InstaAir even with valid flags
        val scopeFlags = vm.getScopedFlags(BackupExportScope.COMPLETE)
        assertEquals(1, scopeFlags.size)
        val airReport = vm.validateFormat(BackupMakerExportFormat.INSTA_AIR, BackupExportScope.COMPLETE)
        assertFalse(airReport.isValid)
    }
}
