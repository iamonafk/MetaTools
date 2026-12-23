package com.example

import com.example.data.BackupMergeEngine
import com.example.data.BackupMergeParserEngine
import com.example.model.BackupConflictResolutionEntry
import com.example.model.BackupConflictRule
import com.example.model.BackupInputFormat
import com.example.model.BackupMergeExportMetadata
import com.example.model.BackupMergeRuleConfig
import com.example.model.BackupMergeStrategy
import com.example.model.BackupOutputFormat
import com.example.model.BackupValueType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackupMergeToolAcceptanceTest {

    private fun directJson(vararg entries: Pair<String, List<String>>): String {
        val obj = JSONObject()
        for ((key, list) in entries) {
            obj.put(key, org.json.JSONArray(list))
        }
        return obj.toString(2)
    }

    private fun ibackupJson(
        backupEntries: Map<String, Any>,
        manifestVersion: Int = 2,
        name: String? = null,
        author: String? = null,
        authorId: String? = null,
        releaseId: String? = null,
        version: String? = null,
        changelog: String? = null
    ): String {
        val root = JSONObject()
        root.put("manifest_version", manifestVersion)
        val info = JSONObject()
        if (name != null) info.put("name", name)
        if (author != null) info.put("author", author)
        if (authorId != null) info.put("author_id", authorId)
        if (releaseId != null) info.put("release_id", releaseId)
        if (version != null) info.put("version", version)
        if (changelog != null) info.put("changelog", changelog)
        if (info.length() > 0) root.put("info", info)
        val backup = JSONObject()
        for ((k, v) in backupEntries) {
            backup.put(k, v)
        }
        root.put("backup", backup)
        return root.toString(2)
    }

    private suspend fun roundTripAssertValid(
        jsonOut: String,
        expectedFormat: BackupOutputFormat,
        fileName: String
    ) {
        val validation = BackupMergeEngine.validateOutputStream(
            inputStream = ByteArrayInputStream(jsonOut.toByteArray(Charsets.UTF_8)),
            expectedFormat = expectedFormat,
            byteSize = jsonOut.toByteArray(Charsets.UTF_8).size.toLong()
        )
        assertTrue("Expected valid $expectedFormat output, errors=${validation.errors}", validation.isValid)
        val reparsed = BackupMergeParserEngine.parseString(jsonOut, fileName)
        assertTrue("Expected reparsed file to be valid, errors=${reparsed.errors}", reparsed.isValid)
    }

    // 1. JSON + JSON -> JSON
    @Test
    fun test01_jsonPlusJsonToJson() = runBlocking {
        val f1 = BackupMergeParserEngine.parseString(
            directJson("1001" to listOf("0:true", "1:10")),
            "a.json"
        )
        val f2 = BackupMergeParserEngine.parseString(
            directJson("1002" to listOf("0:false", "1:hello")),
            "b.json"
        )
        val meta = BackupMergeExportMetadata(outputFormat = BackupOutputFormat.JSON)
        val result = BackupMergeEngine.merge(listOf(f1, f2), BackupMergeRuleConfig(), meta)
        val out = BackupMergeEngine.serializeToString(result, meta)
        roundTripAssertValid(out, BackupOutputFormat.JSON, "merged.json")

        val reparsed = BackupMergeParserEngine.parseString(out, "merged.json")
        assertEquals(2, reparsed.universalFlagCount)
        assertEquals(4, reparsed.subFlagCount)
        assertEquals(BackupInputFormat.JSON_DIRECT, reparsed.detectedFormat)
    }

    // 2. JSON + JSON -> iBackup
    @Test
    fun test02_jsonPlusJsonToIBackup() = runBlocking {
        val f1 = BackupMergeParserEngine.parseString(
            directJson("1001" to listOf("0:true")),
            "a.json"
        )
        val f2 = BackupMergeParserEngine.parseString(
            directJson("1002" to listOf("0:42")),
            "b.json"
        )
        val meta = BackupMergeExportMetadata(
            outputFormat = BackupOutputFormat.IBACKUP,
            outputFileName = "Askxtylishh_Merged_Backup"
        )
        val result = BackupMergeEngine.merge(listOf(f1, f2), BackupMergeRuleConfig(), meta)
        val out = BackupMergeEngine.serializeToString(result, meta)
        roundTripAssertValid(out, BackupOutputFormat.IBACKUP, "merged.ibackup")

        val root = JSONObject(out)
        assertEquals(2, root.getInt("manifest_version"))
        assertTrue(root.has("backup"))
        val reparsed = BackupMergeParserEngine.parseString(out, "merged.ibackup")
        assertEquals(BackupInputFormat.IBACKUP_V2, reparsed.detectedFormat)
        assertEquals(2, reparsed.universalFlagCount)
    }

    // 3. iBackup + iBackup -> JSON
    @Test
    fun test03_ibackupPlusIBackupToJson() = runBlocking {
        val f1 = BackupMergeParserEngine.parseString(
            ibackupJson(
                mapOf("2001" to org.json.JSONArray(listOf("0:true", "1:1.5"))),
                name = "One",
                author = "Alice"
            ),
            "one.ibackup"
        )
        val f2 = BackupMergeParserEngine.parseString(
            ibackupJson(
                mapOf("2002" to org.json.JSONArray(listOf("0:abc"))),
                name = "Two"
            ),
            "two.ibackup"
        )
        val meta = BackupMergeExportMetadata(outputFormat = BackupOutputFormat.JSON)
        val result = BackupMergeEngine.merge(listOf(f1, f2), BackupMergeRuleConfig(), meta)
        val out = BackupMergeEngine.serializeToString(result, meta)
        roundTripAssertValid(out, BackupOutputFormat.JSON, "merged.json")

        val root = JSONObject(out)
        assertFalse("JSON output must not wrap in manifest_version", root.has("manifest_version"))
        assertTrue(root.has("2001"))
        assertTrue(root.has("2002"))
    }

    // 4. iBackup + iBackup -> iBackup
    @Test
    fun test04_ibackupPlusIBackupToIBackup() = runBlocking {
        val f1 = BackupMergeParserEngine.parseString(
            ibackupJson(
                mapOf("2001" to org.json.JSONArray(listOf("0:true"))),
                author = "Tester",
                version = "350.0.0"
            ),
            "one.ibackup"
        )
        val f2 = BackupMergeParserEngine.parseString(
            ibackupJson(
                mapOf("2002" to org.json.JSONArray(listOf("0:false")))
            ),
            "two.ibackup"
        )
        val meta = BackupMergeExportMetadata(outputFormat = BackupOutputFormat.IBACKUP)
        val result = BackupMergeEngine.merge(listOf(f1, f2), BackupMergeRuleConfig(), meta)
        val out = BackupMergeEngine.serializeToString(result, meta)
        roundTripAssertValid(out, BackupOutputFormat.IBACKUP, "merged.ibackup")

        val reparsed = BackupMergeParserEngine.parseString(out, "merged.ibackup")
        assertEquals(2, reparsed.universalFlagCount)
        assertEquals("Tester", reparsed.author)
        assertEquals("350.0.0", reparsed.backupVersion)
    }

    // 5. JSON + iBackup -> JSON
    @Test
    fun test05_jsonPlusIBackupToJson() = runBlocking {
        val f1 = BackupMergeParserEngine.parseString(
            directJson("3001" to listOf("0:true")),
            "a.json"
        )
        val f2 = BackupMergeParserEngine.parseString(
            ibackupJson(mapOf("3002" to org.json.JSONArray(listOf("0:99")))),
            "b.ibackup"
        )
        val meta = BackupMergeExportMetadata(outputFormat = BackupOutputFormat.JSON)
        val result = BackupMergeEngine.merge(listOf(f1, f2), BackupMergeRuleConfig(), meta)
        val out = BackupMergeEngine.serializeToString(result, meta)
        roundTripAssertValid(out, BackupOutputFormat.JSON, "merged.json")

        val reparsed = BackupMergeParserEngine.parseString(out, "merged.json")
        assertEquals(2, reparsed.universalFlagCount)
    }

    // 6. JSON + iBackup -> iBackup
    @Test
    fun test06_jsonPlusIBackupToIBackup() = runBlocking {
        val f1 = BackupMergeParserEngine.parseString(
            directJson("3001" to listOf("0:true")),
            "a.json"
        )
        val f2 = BackupMergeParserEngine.parseString(
            ibackupJson(mapOf("3002" to org.json.JSONArray(listOf("0:99")))),
            "b.ibackup"
        )
        val meta = BackupMergeExportMetadata(outputFormat = BackupOutputFormat.IBACKUP)
        val result = BackupMergeEngine.merge(listOf(f1, f2), BackupMergeRuleConfig(), meta)
        val out = BackupMergeEngine.serializeToString(result, meta)
        roundTripAssertValid(out, BackupOutputFormat.IBACKUP, "merged.ibackup")

        val reparsed = BackupMergeParserEngine.parseString(out, "merged.ibackup")
        assertEquals(2, reparsed.universalFlagCount)
    }

    // 7. Multiple JSON + multiple iBackup -> JSON
    @Test
    fun test07_multiMixedToJson() = runBlocking {
        val inputs = listOf(
            BackupMergeParserEngine.parseString(directJson("101" to listOf("0:true")), "j1.json"),
            BackupMergeParserEngine.parseString(directJson("102" to listOf("0:10")), "j2.json"),
            BackupMergeParserEngine.parseString(directJson("103" to listOf("0:3.14")), "j3.json"),
            BackupMergeParserEngine.parseString(ibackupJson(mapOf("201" to org.json.JSONArray(listOf("0:false")))), "i1.ibackup"),
            BackupMergeParserEngine.parseString(ibackupJson(mapOf("202" to org.json.JSONArray(listOf("0:hi")))), "i2.ibackup")
        )
        val meta = BackupMergeExportMetadata(outputFormat = BackupOutputFormat.JSON)
        val result = BackupMergeEngine.merge(inputs, BackupMergeRuleConfig(), meta)
        val out = BackupMergeEngine.serializeToString(result, meta)
        roundTripAssertValid(out, BackupOutputFormat.JSON, "multi.json")

        val reparsed = BackupMergeParserEngine.parseString(out, "multi.json")
        assertEquals(5, reparsed.universalFlagCount)
    }

    // 8. Multiple JSON + multiple iBackup -> iBackup
    @Test
    fun test08_multiMixedToIBackup() = runBlocking {
        val inputs = listOf(
            BackupMergeParserEngine.parseString(directJson("101" to listOf("0:true")), "j1.json"),
            BackupMergeParserEngine.parseString(directJson("102" to listOf("0:10")), "j2.json"),
            BackupMergeParserEngine.parseString(ibackupJson(mapOf("201" to org.json.JSONArray(listOf("0:false")))), "i1.ibackup"),
            BackupMergeParserEngine.parseString(ibackupJson(mapOf("202" to org.json.JSONArray(listOf("0:hi")))), "i2.ibackup"),
            BackupMergeParserEngine.parseString(ibackupJson(mapOf("203" to org.json.JSONArray(listOf("0:null")))), "i3.ibackup")
        )
        val meta = BackupMergeExportMetadata(outputFormat = BackupOutputFormat.IBACKUP)
        val result = BackupMergeEngine.merge(inputs, BackupMergeRuleConfig(), meta)
        val out = BackupMergeEngine.serializeToString(result, meta)
        roundTripAssertValid(out, BackupOutputFormat.IBACKUP, "multi.ibackup")

        val reparsed = BackupMergeParserEngine.parseString(out, "multi.ibackup")
        assertEquals(5, reparsed.universalFlagCount)
    }

    // 9. Duplicate Universal Flag handling
    @Test
    fun test09_duplicateUniversalFlagHandling() = runBlocking {
        val f1 = BackupMergeParserEngine.parseString(
            directJson("5001" to listOf("0:true")),
            "f1.json"
        )
        val f2 = BackupMergeParserEngine.parseString(
            directJson("5001" to listOf("1:false")),
            "f2.json"
        )
        val meta = BackupMergeExportMetadata(outputFormat = BackupOutputFormat.JSON)
        val result = BackupMergeEngine.merge(listOf(f1, f2), BackupMergeRuleConfig(), meta)
        assertEquals("Parent universal flag must not be duplicated", 1, result.mergedFlags.size)
        val uni = result.mergedFlags.values.first()
        assertEquals("Both subflags must be retained under the single parent", 2, uni.subFlags.size)
    }

    // 10. Duplicate SubFlag handling (within-file & cross-file)
    @Test
    fun test10_duplicateSubFlagHandling() = runBlocking {
        val withinFileJson = directJson("6001" to listOf("0:true", "0:false", "1:10"))
        val f1 = BackupMergeParserEngine.parseString(withinFileJson, "dup_within.json")
        assertTrue(f1.duplicateSubFlagCount >= 1)

        val f2 = BackupMergeParserEngine.parseString(directJson("6001" to listOf("0:false", "1:10")), "dup_cross.json")
        val meta = BackupMergeExportMetadata(outputFormat = BackupOutputFormat.JSON)
        val result = BackupMergeEngine.merge(listOf(f1, f2), BackupMergeRuleConfig(), meta)
        assertEquals(1, result.mergedFlags.size)
        assertEquals(2, result.mergedFlags.values.first().subFlags.size)
    }

    // 11. Conflicting Boolean values across rules
    @Test
    fun test11_conflictingBooleanValues() = runBlocking {
        val f1 = BackupMergeParserEngine.parseString(
            directJson("7001" to listOf("0:true")),
            "first.json",
            lastModifiedMillis = 1000L,
            hasReliableTimestamp = true,
            id = "id_first"
        )
        val f2 = BackupMergeParserEngine.parseString(
            directJson("7001" to listOf("0:false")),
            "second.json",
            lastModifiedMillis = 5000L,
            hasReliableTimestamp = true,
            id = "id_second"
        )
        val meta = BackupMergeExportMetadata(outputFormat = BackupOutputFormat.JSON)

        val keepFirst = BackupMergeEngine.merge(
            listOf(f1, f2),
            BackupMergeRuleConfig(globalConflictRule = BackupConflictRule.KEEP_FIRST),
            meta
        )
        assertEquals("true", keepFirst.mergedFlags.values.first().subFlags.values.first().displayValue)

        val keepLast = BackupMergeEngine.merge(
            listOf(f1, f2),
            BackupMergeRuleConfig(globalConflictRule = BackupConflictRule.KEEP_LAST),
            meta
        )
        assertEquals("false", keepLast.mergedFlags.values.first().subFlags.values.first().displayValue)

        val newest = BackupMergeEngine.merge(
            listOf(f1, f2),
            BackupMergeRuleConfig(globalConflictRule = BackupConflictRule.USE_NEWEST_TIMESTAMP),
            meta
        )
        assertEquals("false", newest.mergedFlags.values.first().subFlags.values.first().displayValue)

        val askAll = BackupMergeEngine.merge(
            listOf(f1, f2),
            BackupMergeRuleConfig(globalConflictRule = BackupConflictRule.ASK_EVERY_CONFLICT),
            meta
        )
        assertTrue(askAll.stats.unresolvedConflicts >= 1)
    }

    // 12. Conflicting non-Boolean values (Int, Decimal, String, type mismatch, manual override, skip)
    @Test
    fun test12_conflictingNonBooleanValues() = runBlocking {
        val f1 = BackupMergeParserEngine.parseString(
            directJson(
                "8001" to listOf("0:100", "1:3.5", "2:alpha")
            ),
            "a.json",
            id = "file_a"
        )
        val f2 = BackupMergeParserEngine.parseString(
            directJson(
                "8001" to listOf("0:250", "1:3.50", "2:true")
            ),
            "b.json",
            id = "file_b"
        )
        val meta = BackupMergeExportMetadata(outputFormat = BackupOutputFormat.JSON)
        val initial = BackupMergeEngine.merge(
            listOf(f1, f2),
            BackupMergeRuleConfig(
                globalConflictRule = BackupConflictRule.KEEP_SELECTED_FILE,
                selectedPriorityFileId = "file_b"
            ),
            meta
        )
        assertTrue(initial.stats.totalConflicts >= 2)
        val sub0Conflict = initial.conflicts.firstOrNull { it.subFlagCode == "0" }
        assertNotNull(sub0Conflict)

        val manual = BackupMergeEngine.merge(
            listOf(f1, f2),
            BackupMergeRuleConfig(
                globalConflictRule = BackupConflictRule.KEEP_FIRST,
                conflictResolutions = mapOf(
                    sub0Conflict!!.conflictId to BackupConflictResolutionEntry(
                        rule = BackupConflictRule.MANUAL_VALUE,
                        manualRawValue = "999",
                        manualValueType = BackupValueType.INTEGER
                    )
                )
            ),
            meta
        )
        val resolvedSub0 = manual.mergedFlags.values.first().subFlags.values.first { it.code == "0" }
        assertEquals("999", resolvedSub0.displayValue)

        val skipped = BackupMergeEngine.merge(
            listOf(f1, f2),
            BackupMergeRuleConfig(
                globalConflictRule = BackupConflictRule.KEEP_FIRST,
                conflictResolutions = mapOf(
                    sub0Conflict.conflictId to BackupConflictResolutionEntry(rule = BackupConflictRule.SKIP_ENTRY)
                )
            ),
            meta
        )
        assertFalse(skipped.mergedFlags.values.first().subFlags.values.any { it.code == "0" })
    }

    // 13. Missing metadata — never invent author_id, release_id, hashes, or version codes
    @Test
    fun test13_missingMetadataNeverFabricated() = runBlocking {
        val f1 = BackupMergeParserEngine.parseString(directJson("9001" to listOf("0:true")), "bare1.json")
        val f2 = BackupMergeParserEngine.parseString(directJson("9002" to listOf("0:false")), "bare2.json")
        val meta = BackupMergeExportMetadata(
            outputFormat = BackupOutputFormat.IBACKUP,
            outputFileName = "Askxtylishh_Merged_Backup"
        )
        val result = BackupMergeEngine.merge(listOf(f1, f2), BackupMergeRuleConfig(), meta)
        assertEquals("", result.mergedMetadata.authorId)
        assertEquals("", result.mergedMetadata.releaseId)
        assertEquals("", result.mergedMetadata.version)

        val out = BackupMergeEngine.serializeToString(result, meta)
        val root = JSONObject(out)
        assertFalse("Must not invent author_id", root.has("author_id"))
        assertFalse("Must not invent release_id", root.has("release_id"))
        assertFalse("Must not invent fake hash", root.has("sha256"))
        assertFalse("Must not invent version code", root.has("version"))
    }

    // 14. Invalid JSON handling
    @Test
    fun test14_invalidJsonSkippedSafely() = runBlocking {
        val bad = BackupMergeParserEngine.parseString("{ invalid json ::: ", "broken.json")
        assertFalse(bad.isValid)
        assertTrue(bad.errors.isNotEmpty())

        val good = BackupMergeParserEngine.parseString(directJson("1234" to listOf("0:true")), "good.json")
        val meta = BackupMergeExportMetadata(outputFormat = BackupOutputFormat.JSON)
        val result = BackupMergeEngine.merge(listOf(bad, good), BackupMergeRuleConfig(), meta)
        assertEquals(1, result.mergedFlags.size)
        assertTrue(result.validationWarnings.any { it.contains("broken.json") })
    }

    // 15. Empty backup handling
    @Test
    fun test15_emptyBackupHandledCleanly() = runBlocking {
        val emptyDirect = BackupMergeParserEngine.parseString("{}", "empty.json")
        assertTrue(emptyDirect.isValid)
        assertTrue(emptyDirect.isEmptyBackup)
        assertEquals(0, emptyDirect.universalFlagCount)

        val emptyIBackup = BackupMergeParserEngine.parseString(
            ibackupJson(emptyMap()),
            "empty.ibackup"
        )
        assertTrue(emptyIBackup.isValid)
        assertTrue(emptyIBackup.isEmptyBackup)

        val meta = BackupMergeExportMetadata(outputFormat = BackupOutputFormat.IBACKUP)
        val result = BackupMergeEngine.merge(listOf(emptyDirect, emptyIBackup), BackupMergeRuleConfig(), meta)
        val out = BackupMergeEngine.serializeToString(result, meta)
        roundTripAssertValid(out, BackupOutputFormat.IBACKUP, "empty_merged.ibackup")
    }

    // 16. Unknown fields & "_qe_overrides_" preservation
    @Test
    fun test16_unknownFieldsAndQeOverridesPreserved() = runBlocking {
        val raw1 = """
            {
              "manifest_version": 2,
              "backup": {
                "4444": ["0:true", "1:42"],
                "custom_unknown_section": {"nested": [1, 2, 3]},
                "empty_array_flag": [],
                "_qe_overrides_": {
                  "qe_alpha": ["override_1", "override_2"]
                }
              }
            }
        """.trimIndent()
        val raw2 = """
            {
              "5555": ["0:hello"],
              "another_unknown_section": "preserved_text",
              "_qe_overrides_": {
                "qe_alpha": ["override_2", "override_3"],
                "qe_beta": ["override_b"]
              }
            }
        """.trimIndent()
        val f1 = BackupMergeParserEngine.parseString(raw1, "qe1.ibackup")
        val f2 = BackupMergeParserEngine.parseString(raw2, "qe2.json")
        val meta = BackupMergeExportMetadata(outputFormat = BackupOutputFormat.IBACKUP)
        val result = BackupMergeEngine.merge(listOf(f1, f2), BackupMergeRuleConfig(), meta)
        assertNotNull(result.mergedQeOverridesJson)

        val out = BackupMergeEngine.serializeToString(result, meta)
        roundTripAssertValid(out, BackupOutputFormat.IBACKUP, "qe_merged.ibackup")
        val backup = JSONObject(out).getJSONObject("backup")
        assertTrue(backup.has("custom_unknown_section"))
        assertTrue(backup.has("another_unknown_section"))
        assertTrue(backup.has("_qe_overrides_"))
        val qe = backup.getJSONObject("_qe_overrides_")
        assertEquals(3, qe.getJSONArray("qe_alpha").length())
        assertEquals(1, qe.getJSONArray("qe_beta").length())
        assertTrue(backup.has("empty_array_flag"))
        assertEquals(0, backup.getJSONArray("empty_array_flag").length())
    }

    // 17. Cancel during merge
    @Test
    fun test17_cancelDuringMergePropagatesCancellation() = runBlocking {
        val files = (1..30).map { fi ->
            val entries = (1..80).map { ui ->
                "${fi * 1000 + ui}" to listOf("0:true", "1:$ui", "2:val_${fi}_$ui")
            }.toTypedArray()
            BackupMergeParserEngine.parseString(directJson(*entries), "batch_$fi.json")
        }
        val meta = BackupMergeExportMetadata(outputFormat = BackupOutputFormat.JSON)
        var cancelledCaught = false
        val job = Job()
        val runner = launch(job) {
            try {
                BackupMergeEngine.merge(
                    sourceFiles = files,
                    config = BackupMergeRuleConfig(),
                    exportMetadata = meta,
                    onProgress = { processed, _, _ ->
                        if (processed >= 2) job.cancel()
                    }
                )
            } catch (_: CancellationException) {
                cancelledCaught = true
            }
        }
        runner.join()
        assertTrue("Expected CancellationException when cancelled mid-merge", cancelledCaught)
    }

    // 18. Export failure & recovery validation
    @Test
    fun test18_exportValidationDetectsCorruptOutput() = runBlocking {
        val corruptBytes = "{ \"backup\": { \"1001\": [\"0:true\"".toByteArray(Charsets.UTF_8)
        val report = BackupMergeEngine.validateOutputStream(
            inputStream = ByteArrayInputStream(corruptBytes),
            expectedFormat = BackupOutputFormat.IBACKUP,
            byteSize = corruptBytes.size.toLong()
        )
        assertFalse(report.isValid)
        assertTrue(report.errors.isNotEmpty())

        val missingBackup = "{\"manifest_version\": 2}".toByteArray(Charsets.UTF_8)
        val missingReport = BackupMergeEngine.validateOutputStream(
            inputStream = ByteArrayInputStream(missingBackup),
            expectedFormat = BackupOutputFormat.IBACKUP,
            byteSize = missingBackup.size.toLong()
        )
        assertFalse(missingReport.isValid)
    }

    // 19. Large multi-file backups (25 files x 500 flags = 12,500+ settings)
    @Test
    fun test19_largeMultiFileBackupsMergeAndValidate() = runBlocking {
        val fileCount = 25
        val flagsPerFile = 500
        val files = (0 until fileCount).map { fi ->
            val pairs = (0 until flagsPerFile).map { ui ->
                val code = "${100000 + fi * 1000 + ui}"
                code to listOf("0:${ui % 2 == 0}", "1:$ui")
            }.toTypedArray()
            BackupMergeParserEngine.parseString(directJson(*pairs), "large_$fi.json")
        }
        val meta = BackupMergeExportMetadata(outputFormat = BackupOutputFormat.IBACKUP)
        val result = BackupMergeEngine.merge(files, BackupMergeRuleConfig(strategy = BackupMergeStrategy.COMBINE_ALL_UNIQUE), meta)
        assertEquals(fileCount * flagsPerFile, result.mergedFlags.size)

        val out = BackupMergeEngine.serializeToString(result, meta)
        val validation = BackupMergeEngine.validateOutputStream(
            inputStream = ByteArrayInputStream(out.toByteArray(Charsets.UTF_8)),
            expectedFormat = BackupOutputFormat.IBACKUP,
            byteSize = out.toByteArray(Charsets.UTF_8).size.toLong()
        )
        assertTrue("Large merged output must validate cleanly: ${validation.errors}", validation.isValid)
        assertEquals(fileCount * flagsPerFile, validation.universalFlagCount)
    }

    // 20. Round-trip verification retaining exact intended merged settings & types
    @Test
    fun test20_roundTripRetainsExactMergedSettingsAndTypes() = runBlocking {
        val f1 = BackupMergeParserEngine.parseString(
            directJson(
                "9901" to listOf("0:true", "1:42", "2:3.1415", "3:hello_world", "4:null")
            ),
            "types_a.json"
        )
        val f2 = BackupMergeParserEngine.parseString(
            ibackupJson(
                mapOf("9902" to org.json.JSONArray(listOf("0:false", "1:-7")))
            ),
            "types_b.ibackup"
        )
        val meta = BackupMergeExportMetadata(outputFormat = BackupOutputFormat.JSON)
        val result = BackupMergeEngine.merge(listOf(f1, f2), BackupMergeRuleConfig(), meta)
        val out = BackupMergeEngine.serializeToString(result, meta)
        roundTripAssertValid(out, BackupOutputFormat.JSON, "roundtrip.json")

        val reparsed = BackupMergeParserEngine.parseString(out, "roundtrip.json")
        val flag9901 = reparsed.flagsByKey.values.first { it.code == "9901" }
        assertEquals(BackupValueType.BOOLEAN, flag9901.subFlags.values.first { it.code == "0" }.valueType)
        assertEquals(BackupValueType.INTEGER, flag9901.subFlags.values.first { it.code == "1" }.valueType)
        assertEquals(BackupValueType.DECIMAL, flag9901.subFlags.values.first { it.code == "2" }.valueType)
        assertEquals(BackupValueType.STRING, flag9901.subFlags.values.first { it.code == "3" }.valueType)
        assertEquals(BackupValueType.NULL, flag9901.subFlags.values.first { it.code == "4" }.valueType)
        assertNull(result.validationErrors.firstOrNull())
    }
}
