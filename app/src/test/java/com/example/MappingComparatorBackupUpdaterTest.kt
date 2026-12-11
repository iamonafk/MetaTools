package com.example

import com.example.data.MappingUpdaterBackupEngine
import com.example.data.MappingUpdaterCompareEngine
import com.example.data.MappingUpdaterCompareEngine.codePairKey
import com.example.model.DiffStatus
import com.example.model.MappingFormatKind
import com.example.model.MappingOriginKind
import com.example.model.StudioBackupFormat
import com.example.model.StudioExportScope
import com.example.model.StudioMetadataOverride
import com.example.model.StudioPreviewFilter
import com.example.model.StudioSearchFilterState
import com.example.model.StudioTypedValue
import com.example.model.StudioValueType
import com.example.model.StudioWorkingOverlay
import com.example.model.ValueFilterMode
import kotlinx.coroutines.CancellationException
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Comprehensive JVM unit and scale tests for Mapping Comparator & Backup Updater Studio (v3.01.22).
 */
class MappingComparatorBackupUpdaterTest {

    @Test
    fun parseMappingFormatsAndValidation() {
        // 1. Colon-delimited JSON array
        val colonJson = """
            [
              "1001:ig_android_reels_player:0:enable_hdr:1:buffer_ms",
              "1002:ig_stories_tray:0:show_ring",
              "1002:ig_stories_tray_dup:0:dup_sub",
              ":orphan_without_code:0:sub_x",
              "invalid_no_colon"
            ]
        """.trimIndent()
        val bundle = MappingUpdaterCompareEngine.parseMappingText(colonJson, "ig_352.0.0.12.json", MappingOriginKind.SAF_DOCUMENT)
        assertTrue(bundle.validation.isValid)
        assertEquals(MappingFormatKind.COLON_STRING_ARRAY, bundle.formatKind)
        assertEquals("352.0.0.12", bundle.detectedVersion)
        assertEquals(3, bundle.totalUniversalFlags)
        assertEquals(1, bundle.validation.duplicateUniversalCodeCount)
        assertEquals(1, bundle.validation.orphanedSubFlagCount)
        assertEquals(1, bundle.validation.invalidEntryCount)
        assertFalse(bundle.validation.parentChildValid)

        // 2. Wrapped object mapping with version metadata
        val wrappedJson = """{"version":"360.1.0","flags":["2001:ig_clips_audio:0:enable_spatial"]}"""
        val wrapped = MappingUpdaterCompareEngine.parseMappingText(wrappedJson, "no_ver_name.json", MappingOriginKind.TEXT_INPUT)
        assertTrue(wrapped.validation.isValid)
        assertEquals(MappingFormatKind.WRAPPED_OBJECT_ARRAY, wrapped.formatKind)
        assertEquals("360.1.0", wrapped.detectedVersion)
        assertEquals(1, wrapped.totalUniversalFlags)

        // 3. Key-to-array map
        val mapJson = """{"3001:ig_direct_notes":["0:enable_reply","1:max_len"]}"""
        val mapped = MappingUpdaterCompareEngine.parseMappingText(mapJson, "map.json", MappingOriginKind.TEXT_INPUT)
        assertTrue(mapped.validation.isValid)
        assertEquals(MappingFormatKind.KEY_ARRAY_OBJECT, mapped.formatKind)
        assertEquals(2, mapped.totalSubFlags)
        assertNull(mapped.detectedVersion)

        // 4. Malformed JSON rejected safely
        val broken = MappingUpdaterCompareEngine.parseMappingText("""["1001:ig_broken""", "broken.json", MappingOriginKind.TEXT_INPUT)
        assertFalse(broken.validation.isValid)
        assertNotNull(broken.validation.errorSummary)
    }

    @Test
    fun parseMappingZipValidAndRejectsZipSlip() {
        // Valid ZIP
        val validBytes = ByteArrayOutputStream().use { baos ->
            ZipOutputStream(baos).use { zos ->
                zos.putNextEntry(ZipEntry("nested/mapping_v355.0.0.json"))
                zos.write("""["4001:ig_feed_cache:0:enable_prefetch"]""".toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            baos.toByteArray()
        }
        val parsed = MappingUpdaterCompareEngine.parseMappingZipStream(ByteArrayInputStream(validBytes), "release.zip")
        assertTrue(parsed.validation.isValid)
        assertEquals(1, parsed.totalUniversalFlags)
        assertEquals("355.0.0", parsed.detectedVersion)

        // Zip Slip traversal attempt MUST be blocked
        val evilBytes = ByteArrayOutputStream().use { baos ->
            ZipOutputStream(baos).use { zos ->
                zos.putNextEntry(ZipEntry("../../etc/evil.json"))
                zos.write("""["4002:ig_evil:0:x"]""".toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            baos.toByteArray()
        }
        val blocked = MappingUpdaterCompareEngine.parseMappingZipStream(ByteArrayInputStream(evilBytes), "evil.zip")
        assertFalse(blocked.validation.isValid)
        assertTrue(blocked.validation.issues.any { it.code == "ZIP_SLIP_BLOCKED" })
    }

    @Test
    fun compareMappingsFollowsRule4AStrictly() {
        val base = MappingUpdaterCompareEngine.parseMappingText(
            """
            [
              "100:ig_feed_unchanged:0:sub_a",
              "101:ig_reels_add_sub:0:sub_a",
              "102:ig_stories_remove_sub:0:sub_a:1:sub_b",
              "103:ig_direct_removed:0:sub_old",
              "104:ig_camera_code_moved:0:sub_cam",
              "105:ig_explore_completely_old:0:sub_e1",
              "106:ig_profile_recycled_a:0:alpha:1:beta"
            ]
            """.trimIndent(),
            "base.json",
            MappingOriginKind.BUILT_IN
        )
        val target = MappingUpdaterCompareEngine.parseMappingText(
            """
            [
              "100:ig_feed_unchanged:0:sub_a",
              "101:ig_reels_add_sub:0:sub_a:1:sub_new",
              "102:ig_stories_remove_sub:0:sub_a",
              "904:ig_camera_code_moved:0:sub_cam",
              "205:ig_explore_completely_new:0:sub_e2",
              "106:ig_profile_recycled_b:2:gamma:3:delta",
              "300:ig_clips_brand_new:0:enable_remix:1:max_seconds"
            ]
            """.trimIndent(),
            "target.json",
            MappingOriginKind.SAF_DOCUMENT
        )

        val cmp = MappingUpdaterCompareEngine.compareMappings(base, target)
        assertEquals(DiffStatus.UNCHANGED, cmp.universalByCode["100"]!!.single().status)
        // New sub-flag MUST mark parent UPDATED, NEVER NEW
        val u101 = cmp.universalByCode["101"]!!.single()
        assertEquals(DiffStatus.UPDATED, u101.status)
        assertEquals(1, u101.newSubCount)
        assertEquals(DiffStatus.NEW, u101.subFlags.first { it.code == "1" }.status)
        // Removed sub-flag MUST mark parent UPDATED, NEVER REMOVED
        val u102 = cmp.universalByCode["102"]!!.single()
        assertEquals(DiffStatus.UPDATED, u102.status)
        assertEquals(1, u102.removedSubCount)
        // Removed universal
        assertEquals(DiffStatus.REMOVED, cmp.universalByCode["103"]!!.single().status)
        // Unique exact name with changed numeric code -> CODE_CHANGED
        val u904 = cmp.universalByCode["904"]!!.single()
        assertEquals(DiffStatus.CODE_CHANGED, u904.status)
        assertEquals("104", u904.previousCode)
        // Different code AND different name -> separate REMOVED + NEW (no fuzzy merge!)
        assertEquals(DiffStatus.REMOVED, cmp.universalByCode["105"]!!.single().status)
        assertEquals(DiffStatus.NEW, cmp.universalByCode["205"]!!.single().status)
        // Same code + different name + zero overlap across multi-sub entries -> UPDATED with ambiguous conflict
        val u106 = cmp.universalByCode["106"]!!.single()
        assertEquals(DiffStatus.UPDATED, u106.status)
        assertTrue(u106.nameChanged)
        assertTrue(u106.isConflicting)
        // Brand new universal
        assertEquals(DiffStatus.NEW, cmp.universalByCode["300"]!!.single().status)

        // "reels" search alias matches both Reels App and Clips without mutating canonical category names
        val reelsHits = MappingUpdaterCompareEngine.filterUniversalDiffs(
            cmp,
            StudioSearchFilterState(query = "reels", statusFilters = emptySet()),
            emptySet(),
            null
        )
        assertTrue(reelsHits.any { it.code == "101" })
        assertTrue(reelsHits.any { it.code == "300" })
    }

    @Test
    fun backupRoundTripPreservesMetadataUnknownKeysQeOverridesAndBlocksUnconfigured() {
        val backupJson = """
            {
              "manifest_version": 2,
              "custom_root_tag": {"keep": true, "nums": [1, 2]},
              "info": {
                "id": "orig-id-42",
                "name": "My Backup",
                "custom_info": "preserved"
              },
              "backup": {
                "_qe_overrides_": {"exp_1": {"group": "test", "enabled": true}},
                "101:": [
                  "0: : true",
                  "5: : 120",
                  "6: : 2.5",
                  "7: : https://instagram.com/reel",
                  "8: : ",
                  "9: : null",
                  {"raw_obj": [10, 20]}
                ],
                "custom_scalar_entry": "do_not_drop"
              }
            }
        """.trimIndent()

        val bkp = MappingUpdaterBackupEngine.parseBackupText(backupJson, "sample.ibackup")
        assertTrue(bkp.validation.isValid)
        assertEquals(StudioBackupFormat.IBACKUP, bkp.detectedFormat)
        assertTrue(bkp.validation.hasQeOverrides)
        assertEquals(1, bkp.validation.nonStringArrayElementCount)
        assertEquals("orig-id-42", bkp.metadata.backupId)
        assertEquals("My Backup", bkp.metadata.name)
        // Absent metadata fields MUST stay null (never invented!)
        assertNull(bkp.metadata.author)
        assertNull(bkp.metadata.version)
        assertNull(bkp.metadata.releaseId)

        // Malformed backup reports failure cleanly
        val badBkp = MappingUpdaterBackupEngine.parseBackupText("""{"backup": {broken}}""", "bad.ibackup")
        assertFalse(badBkp.validation.isValid)

        // Compare & analyze
        val base = MappingUpdaterCompareEngine.parseMappingText("""["101:ig_reels_test:0:en:5:timeout"]""", "base.json", MappingOriginKind.BUILT_IN)
        val target = MappingUpdaterCompareEngine.parseMappingText("""["101:ig_reels_test:0:en:5:timeout:10:new_sub","300:ig_new_flag:0:flag_toggle:1:flag_limit"]""", "new.json", MappingOriginKind.SAF_DOCUMENT)
        val cmp = MappingUpdaterCompareEngine.compareMappings(base, target)
        val match = MappingUpdaterBackupEngine.analyzeBackupAgainstMappings(bkp, base, target, cmp)
        assertEquals(1, match.stats.newlyAvailableUniversalMissingCount)
        assertEquals(3, match.stats.newlyAvailableSubMissingCount) // 101:10, 300:0, 300:1

        // Stage selected flags WITHOUT template -> MUST start strictly as UNCONFIGURED and skip existing 101:0 & 101:5
        val u101Key = cmp.universalByCode["101"]!!.single().key
        val u300Key = cmp.universalByCode["300"]!!.single().key
        val stageRes = MappingUpdaterBackupEngine.stageSelectedFlags(bkp, cmp, StudioWorkingOverlay(), setOf(u101Key, u300Key), emptySet(), template = null)
        assertEquals(3, stageRes.addedCount)
        assertEquals(3, stageRes.unconfiguredCount)
        assertEquals(2, stageRes.skippedExistingCount)
        assertTrue(stageRes.overlay.stagedEntries.values.all { it.value.type == StudioValueType.UNCONFIGURED })

        // Pre-export validation MUST block while unconfigured staged entries remain
        val blockedVal = MappingUpdaterBackupEngine.validateBeforeExport(
            bkp, stageRes.overlay, cmp, StudioBackupFormat.IBACKUP, StudioExportScope.FULL_UPDATED_BACKUP, emptySet(), emptySet(), null
        )
        assertFalse(blockedVal.canExport)
        assertTrue(blockedVal.hasCriticalFailures)

        // Non-Boolean entry (101:5 = integer 120) MUST NOT be coerced to Boolean by toggle
        val intSlotKey = bkp.subSlotKeysByCodePair[codePairKey("101", "5")]!!.single()
        val nonBoolToggle = MappingUpdaterBackupEngine.toggleExistingSubBoolean(bkp, stageRes.overlay, intSlotKey, "timeout", "Reels App")
        assertEquals(0, nonBoolToggle.toggledCount)
        assertEquals(1, nonBoolToggle.skippedNonBooleanCount)

        // Toggle Boolean entry (101:0 true -> false)
        val boolSlotKey = bkp.subSlotKeysByCodePair[codePairKey("101", "0")]!!.single()
        var ov = MappingUpdaterBackupEngine.toggleExistingSubBoolean(bkp, stageRes.overlay, boolSlotKey, "en", "Reels App").overlay

        // Explicitly configure all 3 newly staged entries (Boolean, String, Integer)
        ov = MappingUpdaterBackupEngine.applyValueEditToStaged(ov, codePairKey("101", "10"), StudioTypedValue.ofBoolean(true))
        ov = MappingUpdaterBackupEngine.applyValueEditToStaged(ov, codePairKey("300", "0"), StudioTypedValue.ofBoolean(false))
        ov = MappingUpdaterBackupEngine.applyValueEditToStaged(ov, codePairKey("300", "1"), StudioTypedValue.ofInteger("75"))

        // Edit validation checks
        assertNull(MappingUpdaterBackupEngine.validateTypedInput(StudioValueType.INTEGER, "12.3").first)
        assertNull(MappingUpdaterBackupEngine.validateTypedInput(StudioValueType.DECIMAL, "abc").first)
        assertNull(MappingUpdaterBackupEngine.validateTypedInput(StudioValueType.RAW_JSON, "{bad").first)
        assertNotNull(MappingUpdaterBackupEngine.validateTypedInput(StudioValueType.EMPTY_STRING, "").first)
        assertNotNull(MappingUpdaterBackupEngine.validateTypedInput(StudioValueType.NULL, "null").first)

        val readyVal = MappingUpdaterBackupEngine.validateBeforeExport(
            bkp, ov, cmp, StudioBackupFormat.IBACKUP, StudioExportScope.FULL_UPDATED_BACKUP, emptySet(), emptySet(), null
        )
        assertTrue(readyVal.canExport)
        assertTrue(readyVal.qeOverridesPreserved)

        // Stream export & verify full round-trip fidelity
        val outBuf = Buffer()
        val countWritten = MappingUpdaterBackupEngine.writeUpdatedBackupStreaming(
            sink = outBuf,
            backup = bkp,
            overlay = ov,
            comparison = cmp,
            format = StudioBackupFormat.IBACKUP,
            scope = StudioExportScope.FULL_UPDATED_BACKUP,
            selectedUniversalKeys = emptySet(),
            selectedSubKeys = emptySet(),
            template = null,
            pretty = true
        )
        val exportedBytes = outBuf.readByteArray()
        val exportedStr = exportedBytes.toString(Charsets.UTF_8)

        val verify = MappingUpdaterBackupEngine.verifyExportedStream(
            inputStream = ByteArrayInputStream(exportedBytes),
            fileName = "sample_updated.ibackup",
            expectedFormat = StudioBackupFormat.IBACKUP,
            scope = StudioExportScope.FULL_UPDATED_BACKUP,
            expectedEntryCount = countWritten,
            sourceBackup = bkp,
            overlay = ov,
            bytesWritten = exportedBytes.size.toLong(),
            durationMs = 5L
        )
        assertTrue(verify.summaryMessage, verify.success)
        assertTrue(verify.verifiedQeOverridesPreserved)
        assertEquals(4, verify.verifiedValuesTotal)
        assertEquals(4, verify.verifiedValuesMatched)
        assertTrue(exportedStr.contains("custom_root_tag"))
        assertTrue(exportedStr.contains("custom_info"))
        assertTrue(exportedStr.contains("custom_scalar_entry"))
        assertTrue(exportedStr.contains("https://instagram.com/reel"))
        assertTrue(exportedStr.contains("raw_obj"))
        // Still no invented author/version fields
        assertFalse(exportedStr.contains("\"author\""))
        assertFalse(exportedStr.contains("\"version\""))

        // Template default population test
        val tmpl = MappingUpdaterBackupEngine.parseTemplateStream(
            ByteArrayInputStream("""{"300:":["0: : true"]}""".toByteArray(Charsets.UTF_8)),
            "tmpl.json"
        )
        assertNotNull(tmpl)
        val stageWithTmpl = MappingUpdaterBackupEngine.stageSelectedFlags(bkp, cmp, StudioWorkingOverlay(), setOf(u300Key), emptySet(), template = tmpl)
        assertEquals(1, stageWithTmpl.addedFromTemplateCount)
        assertEquals(1, stageWithTmpl.unconfiguredCount)
        assertEquals(true, stageWithTmpl.overlay.stagedEntries[codePairKey("300", "0")]!!.value.boolValue)
        assertEquals(StudioValueType.UNCONFIGURED, stageWithTmpl.overlay.stagedEntries[codePairKey("300", "1")]!!.value.type)

        // Preview reflects exact updated formatting
        val addedPreview = MappingUpdaterBackupEngine.buildPreviewGroups(
            bkp, ov, base, target, cmp, StudioPreviewFilter.ADDED_ONLY, "", emptySet(), emptySet()
        )
        assertEquals(2, addedPreview.size)
        val fullRows = MappingUpdaterBackupEngine.buildParameterRows(bkp, ov, base, target, ValueFilterMode.ALL, "")
        assertTrue(fullRows.any { it.pairKey == codePairKey("101", "0") && it.currentValue.boolValue == false })

        // Explicit metadata override works without duplicating null info keys
        val ovWithMeta = ov.copy(metadataOverride = StudioMetadataOverride(name = "Renamed", author = "Tester", useOverride = true))
        val metaBuf = Buffer()
        MappingUpdaterBackupEngine.writeUpdatedBackupStreaming(metaBuf, bkp, ovWithMeta, cmp, StudioBackupFormat.IBACKUP, StudioExportScope.FULL_UPDATED_BACKUP, emptySet(), emptySet(), null)
        val reparsedMeta = MappingUpdaterBackupEngine.parseBackupText(metaBuf.readUtf8(), "meta.ibackup")
        assertEquals("Renamed", reparsedMeta.metadata.name)
        assertEquals("Tester", reparsedMeta.metadata.author)
        assertEquals("preserved", reparsedMeta.metadata.extraInfoRawJson["custom_info"]?.trim('"'))
    }

    @Test
    fun scalePerformanceAcross500To50000UniversalFlagsAndCancellation() {
        val tiers = intArrayOf(500, 1_000, 5_000, 7_000, 10_000, 20_000, 50_000)
        for (n in tiers) {
            val data = MappingUpdaterBackupEngine.generateSyntheticBenchmarkData(n, subsPerFlag = 2)
            val bkp = MappingUpdaterBackupEngine.parseBackupStream(
                ByteArrayInputStream(data.backupJson.toByteArray(Charsets.UTF_8)),
                "bench_$n.ibackup"
            )
            assertTrue("Backup $n should parse cleanly", bkp.validation.isValid)
            val cmp = MappingUpdaterCompareEngine.compareMappings(data.baseline, data.target)
            assertTrue("Compare $n should detect new flags", cmp.summary.newUniversalCount >= n / 10)
            val match = MappingUpdaterBackupEngine.analyzeBackupAgainstMappings(bkp, data.baseline, data.target, cmp)
            assertTrue(match.stats.backupUniversalCount > 0)

            // Verify fast O(1) incremental toggle without copying 50k backup
            val firstPair = bkp.subSlotKeysByCodePair.entries.first { (pair, _) -> pair.endsWith("\u00000") }
            val slotKey = firstPair.value.first()
            val t0 = System.nanoTime()
            var ov = StudioWorkingOverlay()
            repeat(20) {
                ov = MappingUpdaterBackupEngine.toggleExistingSubBoolean(bkp, ov, slotKey, "p0", "Feed").overlay
            }
            val toggleMs = (System.nanoTime() - t0) / 1_000_000L
            assertTrue("20 rapid toggles on $n-flag backup took ${toggleMs}ms", toggleMs < 250L)

            val sink = Buffer()
            val written = MappingUpdaterBackupEngine.writeUpdatedBackupStreaming(
                sink, bkp, ov, cmp, StudioBackupFormat.IBACKUP, StudioExportScope.FULL_UPDATED_BACKUP,
                emptySet(), emptySet(), null, pretty = false
            )
            assertEquals(bkp.entriesInOrder.size, written)
            sink.clear()
        }

        // Cooperative cancellation check + clean recovery
        val sample = MappingUpdaterBackupEngine.generateSyntheticBenchmarkData(5_000, subsPerFlag = 2)
        var calls = 0
        var cancelled = false
        try {
            MappingUpdaterCompareEngine.compareMappings(sample.baseline, sample.target, checkCancelled = {
                if (++calls >= 3) throw CancellationException("User cancelled")
            })
        } catch (_: CancellationException) {
            cancelled = true
        }
        assertTrue("Comparator must honor cooperative cancellation", cancelled)
        val recovered = MappingUpdaterCompareEngine.compareMappings(sample.baseline, sample.target)
        assertTrue(recovered.summary.newUniversalCount > 0)
    }
}
