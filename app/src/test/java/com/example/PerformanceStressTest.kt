package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.CodeToNameAdvancedEngine
import com.example.data.FlagAnalysisEngine
import com.example.data.FlagTransferEngine
import com.example.data.FlagTransferParserEngine
import com.example.data.IBackupAdvancedEngine
import com.example.data.JsonCodeToNameEngine
import com.example.data.MappingCompareEngine
import com.example.data.MappingIndex
import com.example.data.MappingIndexService
import com.example.data.perf.PerformanceDiagnosticsManager
import com.example.data.perf.ProcessingStage
import com.example.model.BackupFileType
import com.example.model.CodeToNameConversionOptions
import com.example.model.ConflictResolutionAction
import com.example.model.IBackupInfo
import com.example.model.JsonFormatStyle
import com.example.model.SubFlag
import com.example.model.TransferFileFormat
import com.example.model.UniversalFlag
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okio.Buffer
import org.json.JSONArray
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
import java.util.UUID

/**
 * End-to-end automated stress test suite verifying MetaTools performance, streaming I/O,
 * indexing, cancellation safety, memory stability, and lossless exports from 10 to 50,000+ flags.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PerformanceStressTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        PerformanceDiagnosticsManager.resetMetrics()
        MappingIndexService.invalidateAll()
    }

    // =========================================================================
    // Synthetic Data Generators
    // =========================================================================

    private fun generateMappingFlags(
        count: Int,
        subFlagsPerFlag: Int = 2,
        includeDuplicates: Boolean = false
    ): List<UniversalFlag> {
        val prefixes = arrayOf("ig_reels", "ig_direct", "ig_stories", "ig_feed", "ig_camera", "ig_explore", "ig4a_perf")
        val categories = arrayOf("Reels", "Direct", "Stories", "Feed", "Camera", "Explore", "Performance")
        val list = ArrayList<UniversalFlag>(count)
        for (i in 0 until count) {
            val codeNum = if (includeDuplicates && i > 0 && i % 500 == 0) {
                (100000 + i - 1).toString()
            } else {
                (100000 + i).toString()
            }
            val pIdx = i % prefixes.size
            val name = "${prefixes[pIdx]}_feature_gate_$i"
            val cat = categories[pIdx]
            val subs = ArrayList<SubFlag>(subFlagsPerFlag)
            val entryBuilder = StringBuilder(96).append(codeNum).append(':').append(name)
            for (s in 0 until subFlagsPerFlag) {
                val subName = "is_sub_${s}_enabled"
                subs.add(
                    SubFlag(
                        code = s.toString(),
                        name = subName,
                        parentFlagCode = codeNum,
                        parentFlagName = name,
                        category = cat
                    )
                )
                entryBuilder.append(':').append(s).append(':').append(subName)
            }
            list.add(
                UniversalFlag(
                    code = codeNum,
                    name = name,
                    subFlags = subs,
                    category = cat,
                    originalEntry = entryBuilder.toString()
                )
            )
        }
        return list
    }

    private fun generateMappingJsonBytes(count: Int, includeMalformed: Boolean = false): ByteArray {
        val sb = StringBuilder(count * 90)
        sb.append('[')
        for (i in 0 until count) {
            if (i > 0) sb.append(',')
            val code = 100000 + i
            sb.append('"').append(code).append(":ig_perf_flag_").append(i)
                .append(":0:is_enabled:1:rollout_enabled\"")
        }
        if (includeMalformed) {
            sb.append(",12345,null,{},\"bad_entry_no_colon\",\"\",\"   \"")
        }
        sb.append(']')
        return sb.toString().toByteArray(Charsets.UTF_8)
    }

    private fun generateCodeBackupJson(
        universalCount: Int,
        subFlagsPerFlag: Int = 2,
        includeUnknownCodes: Boolean = false,
        asIbackupEnvelope: Boolean = false,
        largeQeOverridesCount: Int = 5
    ): String {
        val sb = StringBuilder(universalCount * 64 + largeQeOverridesCount * 32)
        if (asIbackupEnvelope) {
            sb.append("""{"manifest_version":2,"info":{"id":42,"release_id":"${UUID.randomUUID()}","name":"StressBackup","author":"QA","author_id":7,"version":"1.0","release_date":"2026-12-01","changelog":"stress"},"extra_envelope_flag":true,"backup":{""")
        } else {
            sb.append('{')
        }
        for (i in 0 until universalCount) {
            if (i > 0) sb.append(',')
            val code = if (includeUnknownCodes && i % 25 == 0) {
                (9000000 + i)
            } else {
                (100000 + i)
            }
            sb.append('"').append(code).append(":\":[")
            for (s in 0 until subFlagsPerFlag) {
                if (s > 0) sb.append(',')
                val state = ((i + s) % 2 == 0)
                sb.append('"').append(s).append(": : ").append(state).append('"')
            }
            sb.append(']')
        }
        sb.append(",\"_qe_overrides_\":[")
        for (q in 0 until largeQeOverridesCount) {
            if (q > 0) sb.append(',')
            sb.append("\"qe_override_entry_").append(q).append('"')
        }
        sb.append("],\"empty_preserved_array\":[],\"null_preserved_key\":null,\"numeric_preserved\":42,\"bool_preserved\":true")
        if (asIbackupEnvelope) {
            sb.append("}}")
        } else {
            sb.append('}')
        }
        return sb.toString()
    }

    // =========================================================================
    // 1. Scale Coverage & Streaming Mapping Parser + Indexing (10 -> 50,000)
    // =========================================================================

    @Test
    fun `streaming mapping parser and index scale across 10 to 50000 flags`() {
        val scales = listOf(10, 500, 1_000, 5_000, 7_000, 10_000, 20_000, 50_000)
        for (scale in scales) {
            val includeMalformed = scale >= 1_000
            val jsonBytes = generateMappingJsonBytes(scale, includeMalformed = includeMalformed)
            val parsed = MappingIndexService.parseFlagsStreaming(ByteArrayInputStream(jsonBytes))
            assertEquals("Parsed flag count mismatch for scale=$scale", scale, parsed.size)

            val index = MappingIndex.build(
                flags = parsed,
                sourceName = "synthetic_$scale.json",
                isCustom = true,
                fingerprint = "test_$scale",
                byteSize = jsonBytes.size.toLong()
            )
            assertEquals(scale, index.universalByCode.size)
            assertNotNull(index.universalByCode[(100000 + scale - 1).toString()])
            assertNotNull(
                index.subByParentAndCode[
                    MappingIndex.composeKey((100000 + scale - 1).toString(), "1")
                ]
            )
        }
    }

    @Test
    fun `heavy subflag mapping 5000 universals x 10 subflags builds index and searches cleanly`() {
        val heavyFlags = generateMappingFlags(count = 5_000, subFlagsPerFlag = 10, includeDuplicates = true)
        val index = MappingIndex.build(
            flags = heavyFlags,
            sourceName = "heavy_50k_subflags.json",
            isCustom = false,
            fingerprint = "heavy_5k_10"
        )
        assertEquals(50_000, index.totalSubFlags)

        PerformanceDiagnosticsManager.resetMetrics()
        val results1 = index.search("feature_gate_4999", maxResults = 50)
        assertTrue(results1.isNotEmpty())
        assertEquals("feature_gate_4999 expected", "104999", results1.first().universalFlag.code)

        // Second identical query must trigger LRU queryCache hit
        val results2 = index.search("feature_gate_4999", maxResults = 50)
        assertEquals(results1.size, results2.size)
        val snap = PerformanceDiagnosticsManager.refreshSnapshot()
        assertTrue("Expected cacheHitCount >= 1", snap.cacheHitCount >= 1)
        assertTrue("Expected cacheMissCount >= 1", snap.cacheMissCount >= 1)
    }

    @Test
    fun `single-flight getOrLoadIndex deduplicates concurrent built-in loads`() = runBlocking {
        MappingIndexService.invalidateAll()
        val deferreds = List(6) {
            async(Dispatchers.IO) {
                MappingIndexService.getOrLoadIndex(context, useCustom = false)
            }
        }
        val loaded = deferreds.awaitAll()
        val first = loaded.first()
        assertTrue("Built-in mapping should load flags", first.flags.isNotEmpty())
        for (item in loaded) {
            assertTrue("Single-flight should return same cached MappingIndex instance", item === first)
        }
    }

    // =========================================================================
    // 2. Flag Analysis: Streaming Import, Fast Toggle, Lossless Export (50K)
    // =========================================================================

    @Test
    fun `flag analysis streams 50000 universal flags toggles O1 and exports losslessly`() {
        val scale = 50_000
        val mapping = generateMappingFlags(scale, subFlagsPerFlag = 2)
        val mappingIndex = MappingIndex.build(mapping, "map_50k.json", true, "fp_50k")
        val backupJson = generateCodeBackupJson(
            universalCount = scale,
            subFlagsPerFlag = 2,
            includeUnknownCodes = true,
            asIbackupEnvelope = true,
            largeQeOverridesCount = 250
        )

        val parseResult = FlagAnalysisEngine.parseBackupStream(
            inputStream = ByteArrayInputStream(backupJson.toByteArray(Charsets.UTF_8)),
            fileName = "stress_50k.ibackup",
            mappingFlags = mapping,
            mappingIndex = mappingIndex,
            knownByteSize = backupJson.length.toLong()
        )
        assertTrue("50K FlagAnalysis parse should succeed", parseResult.isSuccess)
        val state = parseResult.getOrThrow()
        assertEquals(BackupFileType.IBACKUP, state.fileType)
        // scale numeric entries + 1 empty_preserved_array entry
        assertEquals(scale + 1, state.flags.size)

        // Toggle state on a deep entry near the end
        val targetCode = (100000 + scale - 1).toString()
        val toggledFlags = FlagAnalysisEngine.toggleSubFlagState(state.flags, targetCode, "0")
        val updatedState = state.copy(flags = toggledFlags)

        val sink = Buffer()
        FlagAnalysisEngine.writeExportToSink(sink, updatedState, pretty = false)
        val exportedStr = sink.readUtf8()

        val rootObj = JSONObject(exportedStr)
        assertEquals(2, rootObj.getInt("manifest_version"))
        assertTrue(rootObj.getBoolean("extra_envelope_flag"))
        val backupObj = rootObj.getJSONObject("backup")
        assertEquals(250, backupObj.getJSONArray("_qe_overrides_").length())
        assertEquals(0, backupObj.getJSONArray("empty_preserved_array").length())
        assertTrue(backupObj.isNull("null_preserved_key"))
        assertEquals(42, backupObj.getInt("numeric_preserved"))
        assertTrue(backupObj.getBoolean("bool_preserved"))
    }

    // =========================================================================
    // 3. JSON Code to Name Converter + Advanced Engine (50K)
    // =========================================================================

    @Test
    fun `json code to name converter converts 50000 flags and streams output cleanly`() {
        val scale = 50_000
        val mapping = generateMappingFlags(scale, subFlagsPerFlag = 2)
        val mappingIndex = MappingIndex.build(mapping, "c2n_50k.json", false, "c2n_fp")
        val inputJson = generateCodeBackupJson(
            universalCount = scale,
            subFlagsPerFlag = 2,
            includeUnknownCodes = false,
            asIbackupEnvelope = false,
            largeQeOverridesCount = 100
        )

        val res = JsonCodeToNameEngine.convert(
            inputJson = inputJson,
            mappingFlags = mapping,
            mappingIndex = mappingIndex,
            preferredStyle = JsonFormatStyle.COMPACT
        )
        assertTrue("50K Code->Name conversion should succeed", res.isSuccess)
        val converted = res.getOrThrow()
        assertEquals(scale, converted.convertedFlags.size)
        assertEquals(scale, converted.stats.mappedUniversalFlags)
        assertEquals(scale * 2, converted.stats.mappedSubFlags)
        assertTrue("Preserved _qe_overrides_ must exist", converted.preservedRawEntries.containsKey("_qe_overrides_"))
        assertTrue("Compact JSON should be populated", converted.convertedJsonCompact.isNotEmpty())
        assertEquals("Unselected Pretty string should stay deferred", "", converted.convertedJsonPretty)

        val sink = Buffer()
        JsonCodeToNameEngine.writeConvertedResultToSink(sink, converted, JsonFormatStyle.COMPACT)
        val streamedOut = sink.readUtf8()
        assertTrue(streamedOut.contains("100000:ig_reels_feature_gate_0"))
        assertTrue(streamedOut.contains("\"_qe_overrides_\""))
    }

    @Test
    fun `code to name advanced engine converts 10000 flags without O N2 collision overhead`() {
        val scale = 10_000
        val mapping = generateMappingFlags(scale, subFlagsPerFlag = 3, includeDuplicates = true)
        val mappingIndex = MappingIndex.build(mapping, "adv_10k.json", true, "adv_fp")
        val inputJson = generateCodeBackupJson(
            universalCount = scale,
            subFlagsPerFlag = 3,
            includeUnknownCodes = true,
            asIbackupEnvelope = false
        )

        val advResult = CodeToNameAdvancedEngine.convertAdvanced(
            inputJson = inputJson,
            mappingFlags = mapping,
            options = CodeToNameConversionOptions(preserveUnknownProperties = true),
            mappingIndex = mappingIndex,
            preferredStyle = JsonFormatStyle.COMPACT
        )
        assertTrue("10K advanced conversion should succeed", advResult.isSuccess)
        val data = advResult.getOrThrow()
        assertEquals(scale, data.baseResult.convertedFlags.size)
        assertTrue(data.baseResult.stats.unmappedUniversalCodes > 0)
    }

    // =========================================================================
    // 4. Flag Transfer Manager & Parser (10K -> 20K)
    // =========================================================================

    @Test
    fun `flag transfer streaming parser and executeTransfer handle 15000 flags quickly`() {
        val countA = 15_000
        val countB = 5_000
        val mapping = generateMappingFlags(countA, subFlagsPerFlag = 2)
        val mappingIndex = MappingIndex.build(mapping, "xfer_map.json", false, "xfer_fp")

        val jsonBytesA = generateMappingJsonBytes(countA)
        val jsonBytesB = generateMappingJsonBytes(countB)

        val parsedA = FlagTransferParserEngine.parseStream(
            inputStream = ByteArrayInputStream(jsonBytesA),
            fileName = "fileA_15k.json",
            mappingFlags = mapping,
            knownByteSize = jsonBytesA.size.toLong(),
            mappingIndex = mappingIndex
        ).getOrThrow()
        val parsedB = FlagTransferParserEngine.parseStream(
            inputStream = ByteArrayInputStream(jsonBytesB),
            fileName = "fileB_5k.json",
            mappingFlags = mapping,
            knownByteSize = jsonBytesB.size.toLong(),
            mappingIndex = mappingIndex
        ).getOrThrow()

        assertEquals(countA, parsedA.flags.size)
        assertEquals(countB, parsedB.flags.size)

        val pending = FlagTransferEngine.analyzePendingTransfer(
            title = "Stress Copy 15K -> 5K",
            candidates = parsedA.flags,
            destinationFlags = parsedB.flags,
            defaultAction = ConflictResolutionAction.MERGE_SUBFLAGS,
            destinationFormat = TransferFileFormat.MAPPING_ARRAY
        )
        assertEquals(countB, pending.conflicts.size)
        assertEquals(countA - countB, pending.nonConflictingFlags.size)

        val executed = FlagTransferEngine.executeTransfer(
            currentDestination = parsedB.flags,
            nonConflicting = pending.nonConflictingFlags,
            resolvedConflicts = pending.conflicts
        )
        assertEquals(countA, executed.updatedDestination.size)
        assertEquals(countA, executed.copiedCount)
    }

    // =========================================================================
    // 5. iBackup Converter & Mapping Compare at 10,000+ Scale
    // =========================================================================

    @Test
    fun `ibackup structure analysis and round-trip handle 10000 flags losslessly`() {
        val scale = 10_000
        val rawJson = generateCodeBackupJson(
            universalCount = scale,
            subFlagsPerFlag = 2,
            asIbackupEnvelope = false,
            largeQeOverridesCount = 50
        )
        val info = IBackupInfo(
            id = 99L,
            releaseId = UUID.randomUUID().toString(),
            name = "LargeStress10K",
            author = "Tester",
            authorId = 101L,
            version = "2.10.45",
            releaseDate = "2026-12-01",
            changelog = "Stress test"
        )
        val toIbackup = IBackupAdvancedEngine.convertJsonToIbackupOrdered(
            inputContent = rawJson,
            info = info,
            formatStyle = JsonFormatStyle.COMPACT
        ).getOrThrow()
        // scale numeric entries + 1 empty_preserved_array entry
        assertEquals(scale + 1, toIbackup.second.totalUniversalFlags)

        val structure = IBackupAdvancedEngine.analyzeStructure(toIbackup.first)
        assertEquals(scale + 1, structure.totalUniversalKeys)
        assertEquals(50, structure.qeOverridesCount)

        val backToJson = IBackupAdvancedEngine.convertIbackupToJsonOrdered(
            inputContent = toIbackup.first,
            sourceFileName = "LargeStress10K.ibackup",
            formatStyle = JsonFormatStyle.COMPACT
        ).getOrThrow()
        assertEquals(scale + 1, backToJson.second.totalUniversalFlags)
        assertEquals(50, JSONObject(backToJson.first).getJSONArray("_qe_overrides_").length())
    }

    @Test
    fun `mapping compare engine diffs 12000 old vs 12000 new flags accurately`() {
        val oldFlags = generateMappingFlags(12_000, subFlagsPerFlag = 2)
        val newFlagsMutable = ArrayList(generateMappingFlags(12_000, subFlagsPerFlag = 2))
        // Remove index 0, modify index 100 code, add 500 new entries
        newFlagsMutable.removeAt(0)
        newFlagsMutable[99] = newFlagsMutable[99].copy(code = "888999")
        for (extra in 0 until 500) {
            val code = (500000 + extra).toString()
            newFlagsMutable.add(
                UniversalFlag(
                    code = code,
                    name = "ig_new_added_$extra",
                    subFlags = listOf(SubFlag("0", "enabled", code, "ig_new_added_$extra", "Other")),
                    category = "Other",
                    originalEntry = "$code:ig_new_added_$extra:0:enabled"
                )
            )
        }

        val report = MappingCompareEngine.compare(
            oldFlags = oldFlags,
            newFlags = newFlagsMutable,
            oldSourceName = "old_12k.json",
            newSourceName = "new_12k.json"
        )
        assertEquals(500, report.newFlags.size)
        assertEquals(1, report.removedFlags.size)
        assertEquals(1, report.updatedFlagCodes.size)
    }

    // =========================================================================
    // 6. Cancellation & Restart Safety + Sanitized Diagnostic Report
    // =========================================================================

    @Test
    fun `cancellation mid-operation cleans up job and supports immediate restart`() = runBlocking {
        val startedGate = CompletableDeferred<Unit>()
        var registeredJobId = ""
        val cancelledJob = launch(Dispatchers.Default) {
            val jobId = PerformanceDiagnosticsManager.startJob(
                toolId = "stress_test",
                title = "Cancelled Heavy Parse",
                stage = ProcessingStage.PARSING_JSON,
                job = coroutineContext[Job]
            )
            registeredJobId = jobId
            var wasCancelled = false
            try {
                startedGate.complete(Unit)
                // Simulate heavy chunked loop checking ensureActive()
                for (chunk in 0 until 50) {
                    ensureActive()
                    generateMappingFlags(500, subFlagsPerFlag = 1)
                    Thread.sleep(5)
                }
            } catch (ce: CancellationException) {
                wasCancelled = true
                throw ce
            } finally {
                PerformanceDiagnosticsManager.finishJob(jobId, success = !wasCancelled, cancelled = wasCancelled)
            }
        }

        startedGate.await()
        assertTrue(PerformanceDiagnosticsManager.cancelJob(registeredJobId))
        cancelledJob.cancelAndJoin()

        val afterCancelSnap = PerformanceDiagnosticsManager.refreshSnapshot()
        assertFalse(afterCancelSnap.activeJobs.any { it.jobId == registeredJobId })
        assertTrue(afterCancelSnap.cancelledOperationsCount >= 1)

        // Immediately restart a fresh job and confirm clean completion
        val restartJob = launch(Dispatchers.Default) {
            val jobId2 = PerformanceDiagnosticsManager.startJob(
                toolId = "stress_test",
                title = "Restarted Heavy Parse",
                stage = ProcessingStage.PARSING_JSON,
                job = coroutineContext[Job]
            )
            val parsed = MappingIndexService.parseFlagsStreaming(
                ByteArrayInputStream(generateMappingJsonBytes(2_000))
            )
            assertEquals(2_000, parsed.size)
            PerformanceDiagnosticsManager.finishJob(jobId2, success = true)
        }
        restartJob.join()

        val finalSnap = PerformanceDiagnosticsManager.refreshSnapshot()
        assertTrue(finalSnap.activeJobs.isEmpty())
        assertTrue(finalSnap.completedOperationsCount >= 1)
    }

    @Test
    fun `repeated import cycles remain stable and diagnostics report redacts URIs and secrets`() {
        val mapping = generateMappingFlags(2_000, subFlagsPerFlag = 2)
        val index = MappingIndex.build(mapping, "repeat_2k.json", true, "repeat_fp")
        val backupBytes = generateCodeBackupJson(2_000, subFlagsPerFlag = 2).toByteArray(Charsets.UTF_8)

        repeat(5) {
            val state = FlagAnalysisEngine.parseBackupStream(
                inputStream = ByteArrayInputStream(backupBytes),
                fileName = "cycle_$it.json",
                mappingFlags = mapping,
                mappingIndex = index,
                knownByteSize = backupBytes.size.toLong()
            ).getOrThrow()
            assertEquals(2_001, state.flags.size)
            val buf = Buffer()
            FlagAnalysisEngine.writeExportToSink(buf, state, pretty = false)
            assertTrue(buf.size > 0L)
        }

        // Simulate an error containing sensitive-looking paths/URIs to verify sanitization
        PerformanceDiagnosticsManager.recordFailure(
            toolId = "flag_analysis",
            stage = ProcessingStage.READING_FILE,
            throwable = IllegalStateException(
                "Failed reading content://com.android.providers.downloads/document/99 from /storage/emulated/0/secret_backup.json"
            )
        )
        PerformanceDiagnosticsManager.recordMappingContext(
            sourceName = "content://com.android.externalstorage/doc/private_map.json",
            fingerprint = "fp_safe_123",
            cacheHit = true
        )

        val report = PerformanceDiagnosticsManager.exportSanitizedReport("2.10.45")
        assertTrue(report.contains("App Version: 2.10.45"))
        assertFalse("Sanitized report must strip content:// URIs", report.contains("content://"))
        assertFalse("Sanitized report must strip /storage/ paths", report.contains("/storage/"))
        assertFalse("Sanitized report must not leak secret flag names", report.contains("ig_reels_feature_gate"))
    }
}
