package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.BatchControlSignal
import com.example.data.CodeToNameAdvancedEngine
import com.example.data.FlagAnalysisAdvancedEngine
import com.example.data.FlagAnalysisEngine
import com.example.data.FlagInfoAdvancedEngine
import com.example.data.FlagInformationParser
import com.example.data.IBackupAdvancedEngine
import com.example.data.MappingCompareEngine
import com.example.data.MappingGovernanceEngine
import com.example.data.MetaToolsSharedUtils
import com.example.model.CodeToNameConversionOptions
import com.example.model.ConversionMode
import com.example.model.CustomFlagField
import com.example.model.CustomRuleType
import com.example.model.CustomValidationRule
import com.example.model.DetectedJsonFormat
import com.example.model.ExportFileFormat
import com.example.model.FlagInfoFormatPreset
import com.example.model.FlagInfoTemplate
import com.example.model.IBackupInfo
import com.example.model.IBackupInputStructure
import com.example.model.JsonFormatStyle
import com.example.model.ManualCodeCorrection
import com.example.model.ModifiedStateFilter
import com.example.model.OriginalStateFilter
import com.example.model.ParameterValueType
import com.example.model.SubFlag
import com.example.model.UniversalFlag
import com.example.model.UniversalRollupState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdvancedEnginesTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    // ========== SHARED UTILS ==========

    @Test
    fun testDuplicateRawJsonKeyDetectionAndStructureValidation() {
        val dupJson = """
            {
              "100:": ["0: : true"],
              "200:": ["1: : false"],
              "100:": ["0: : false"]
            }
        """.trimIndent()
        val dups = MetaToolsSharedUtils.scanDuplicateJsonKeys(dupJson)
        assertEquals(listOf("$.100:"), dups)

        val issues = MetaToolsSharedUtils.validateJsonStructure(dupJson)
        assertTrue(issues.any { it.contains("Duplicate key '100:'") })
        assertEquals(64, MetaToolsSharedUtils.sha256("hello").length)
    }

    // ========== TOOL 1: MAPPING GOVERNANCE ENGINE ==========

    @Test
    fun testMappingGovernanceThreeWayAuditRulesAndSnapshots() {
        val base = listOf(
            UniversalFlag("100", "ig_reels_player", listOf(SubFlag("0", "enabled", "100", "ig_reels_player", "Reels")), "Reels", "100:ig_reels_player:0:enabled"),
            UniversalFlag("200", "ig_stories_tray", listOf(SubFlag("0", "is_enabled", "200", "ig_stories_tray", "Stories")), "Stories", "200:ig_stories_tray:0:is_enabled")
        )
        val a = listOf(
            UniversalFlag("100", "ig_reels_player", listOf(SubFlag("0", "enabled", "100", "ig_reels_player", "Reels")), "Reels", "100:ig_reels_player:0:enabled"),
            UniversalFlag("300", "ig_dm_voice", listOf(SubFlag("0", "enabled", "300", "ig_dm_voice", "DM / Direct")), "DM / Direct", "300:ig_dm_voice:0:enabled")
        )
        val b = listOf(
            UniversalFlag("100", "ig_reels_player", listOf(SubFlag("0", "enabled", "100", "ig_reels_player", "Reels"), SubFlag("1", "hdr", "100", "ig_reels_player", "Reels")), "Reels", "100:ig_reels_player:0:enabled:1:hdr"),
            UniversalFlag("400", "ig_feed_cache", listOf(SubFlag("0", "enabled", "400", "ig_feed_cache", "Feed")), "Feed", "400:ig_feed_cache:0:enabled")
        )

        val threeWay = MappingGovernanceEngine.compareThreeWay("base.json", base, "a.json", a, "b.json", b)
        assertEquals(1, threeWay.addedInAOnly)
        assertEquals(1, threeWay.addedInBOnly)
        assertEquals(1, threeWay.conflictBetweenAAndB)

        val report = MappingCompareEngine.compare(base, b, "430.0.0.10_old.json", "435.0.0.12_new.json")
        val rules = listOf(
            CustomValidationRule(
                id = "r1",
                name = "Require ig_ prefix",
                type = CustomRuleType.REQUIRED_PREFIX,
                patternOrValue = "ig_",
                targetCategory = "All Categories",
                isEnabled = true
            )
        )
        val audit = MappingGovernanceEngine.buildGovernanceAudit(report, rules)
        assertEquals("430.0.0.10", audit.oldVersionIdentity.detectedAppVersion)
        assertEquals("435.0.0.12", audit.newVersionIdentity.detectedAppVersion)
        assertTrue(audit.integrityScore in 0..100)
        assertTrue(audit.customRuleViolations.isEmpty())

        val forecast = MappingGovernanceEngine.computeGrowthForecast(report, emptyList(), emptyList())
        assertEquals(b.size, forecast.currentTotalFlags)

        val snap = MappingGovernanceEngine.createSnapshot(context, "v435 snap", report, audit)
        val loadedSnaps = MappingGovernanceEngine.loadSnapshots(context)
        assertTrue(loadedSnaps.any { it.id == snap.id })
        val restored = MappingGovernanceEngine.restoreSnapshotReport(context, snap.id)
        assertNotNull(restored)
        assertEquals(report.summary.newSourceName, restored?.summary?.newSourceName)
        MappingGovernanceEngine.deleteSnapshot(context, snap.id)
    }

    // ========== TOOL 2: JSON CODE TO NAME ADVANCED ENGINE ==========

    @Test
    fun testCodeToNameAdvancedPreservesKeyOrderTypesNullsEmptyAndManualOverrides() {
        val mappings = listOf(
            UniversalFlag("69718", "ig_reels_hdr", listOf(SubFlag("1", "hdr_enabled", "69718", "ig_reels_hdr", "Reels")), "Reels", "69718:ig_reels_hdr:1:hdr_enabled"),
            UniversalFlag("69718", "ig_reels_hdr_alt", listOf(SubFlag("1", "hdr_alt", "69718", "ig_reels_hdr_alt", "Reels")), "Reels", "69718:ig_reels_hdr_alt:1:hdr_alt"),
            UniversalFlag("100", "ig_stories_ui", listOf(SubFlag("0", "enabled", "100", "ig_stories_ui", "Stories")), "Stories", "100:ig_stories_ui:0:enabled")
        )
        val inputJson = """
            {
              "99999:": ["0: : true"],
              "69718:": ["1: : true", "9: : 42"],
              "empty_flag:": [],
              "null_holder": null,
              "custom_number": 123,
              "_qe_overrides_": []
            }
        """.trimIndent()

        val detected = CodeToNameAdvancedEngine.analyzeInputJson(inputJson, mappings, emptyList())
        assertEquals(DetectedJsonFormat.CODE_BASED_BACKUP, detected.format)
        assertTrue(detected.hasQeOverrides)

        val corrections = listOf(
            ManualCodeCorrection(
                id = "m1",
                scope = "UNIVERSAL",
                universalCode = "99999",
                assignedName = "custom_fixed_universal"
            )
        )
        val res = CodeToNameAdvancedEngine.convertAdvanced(
            inputJson = inputJson,
            mappingFlags = mappings,
            manualCorrections = corrections,
            options = CodeToNameConversionOptions(preserveUnknownProperties = true, useManualCorrections = true)
        ).getOrThrow()

        // Manual correction applied & collision detected
        assertTrue(res.baseResult.convertedJsonPretty.contains("\"99999:custom_fixed_universal\""))
        assertTrue(res.collisions.any { it.code == "69718" && it.candidateNames.size == 2 })
        // Key ordering preserved (99999 before 69718 before null_holder before custom_number before _qe_overrides_)
        val json = res.baseResult.convertedJsonPretty
        assertTrue(json.indexOf("99999:custom_fixed_universal") < json.indexOf("69718:ig_reels_hdr"))
        assertTrue(json.indexOf("\"null_holder\": null") < json.indexOf("\"custom_number\": 123"))
        assertTrue(json.contains("\"_qe_overrides_\": []"))
        assertTrue(res.verification.isVerifiedMatch)
        assertEquals(1, res.verification.nullPreservedCount)

        // Category exclusion
        val excludedRes = CodeToNameAdvancedEngine.convertAdvanced(
            inputJson = inputJson,
            mappingFlags = mappings,
            options = CodeToNameConversionOptions(excludeCategories = setOf("Reels"))
        ).getOrThrow()
        assertTrue(excludedRes.baseResult.convertedJsonPretty.contains("\"69718:\""))
        assertFalse(excludedRes.baseResult.convertedJsonPretty.contains("69718:ig_reels_hdr"))

        // Partial recovery test
        val broken = """{"53982:": ["0: : true"], BROKEN_GARBAGE {"69718:": ["1: : true"]}"""
        val recovered = CodeToNameAdvancedEngine.recoverPartialJsonEntries(broken)
        assertTrue(recovered.contains("\"53982:\""))
        assertTrue(recovered.contains("\"69718:\""))
    }

    // ========== TOOL 3: FLAG INFO ADVANCED ENGINE ==========

    @Test
    fun testFlagInfoAdvancedAnalysisTypesComparisonMergeAndPresets() {
        val rawA = """
            Application: IG
            Universe: p92_feed_refresh
            Stable Id: 112233
            CustomOwner: @qa_team
            Parameters:
            - is_enabled: true (Sub Flag)
            - timeout_ms: 2500
            - scale_ratio: 1.5
            Use: Improves feed responsiveness.
            Threads Version: —350.0.0.12.90
        """.trimIndent()
        val rawB = """
            Application: Threads
            Universe: p92_feed_refresh
            Stable Id: 112233
            Parameters:
            is_enabled: false (Sub Flag)
            max_items: 10
            Use: Second description.
            Threads Version: v351.0.0.1.10
        """.trimIndent()

        val itemA = FlagInformationParser.parse(rawA).first()
        val itemB = FlagInformationParser.parse(rawB).first()

        val enhanced = FlagInfoAdvancedEngine.analyzeParsedItem(itemA)
        assertEquals("Instagram", FlagInfoAdvancedEngine.inferApplicationName(itemA))
        assertEquals("350.0.0.12.90", enhanced.normalizedVersion)
        assertTrue(enhanced.unknownPreservedFields.any { it.label == "CustomOwner" && it.value == "@qa_team" })
        assertEquals(ParameterValueType.INTEGER, FlagInfoAdvancedEngine.identifyParameterType("2500"))
        assertEquals(ParameterValueType.FLOAT, FlagInfoAdvancedEngine.identifyParameterType("1.5"))
        assertEquals(ParameterValueType.BOOLEAN, FlagInfoAdvancedEngine.identifyParameterType("true"))
        assertEquals(ParameterValueType.EMPTY, FlagInfoAdvancedEngine.identifyParameterType("  "))

        val comp = FlagInfoAdvancedEngine.compareTwoFlags(itemA, itemB)
        assertTrue(comp.parameterDiffs.any { it.fieldName == "is_enabled" && it.isDifferent })

        val merged = FlagInfoAdvancedEngine.mergeFlags(listOf(itemA, itemB))
        assertNotNull(merged)
        assertTrue(merged!!.parameters.any { it.name == "max_items" })

        val compact = FlagInfoAdvancedEngine.formatWithPreset(
            itemA,
            FlagInfoFormatPreset.COMPACT,
            listOf(CustomFlagField(label = "Note", value = "Safe"))
        )
        assertTrue(compact.contains("p92_feed_refresh"))

        val tpl = FlagInfoTemplate(id = "t1", name = "Short", fieldOrder = listOf("Universe", "Parameters"), boldHeaders = true)
        val formattedTpl = FlagInfoAdvancedEngine.formatWithPreset(itemA, FlagInfoFormatPreset.STANDARD, customTemplate = tpl)
        assertTrue(formattedTpl.contains("**Universe:** p92_feed_refresh"))
    }

    // ========== TOOL 4: FLAG ANALYSIS ADVANCED ENGINE ==========

    @Test
    fun testFlagAnalysisAdvancedIntegrityBulkCollectionsAndComparison() {
        val mappings = listOf(
            UniversalFlag("100", "ig_reels_opt", listOf(SubFlag("0", "enabled", "100", "ig_reels_opt", "Reels"), SubFlag("1", "prefetch", "100", "ig_reels_opt", "Reels")), "Reels", "100:ig_reels_opt:0:enabled:1:prefetch"),
            UniversalFlag("200", "ig_stories_hdr", listOf(SubFlag("0", "is_enabled", "200", "ig_stories_hdr", "Stories")), "Stories", "200:ig_stories_hdr:0:is_enabled")
        )
        val rawA = """
            {
              "100:": ["0: : true", "1: : false", "1: : true"],
              "200:": ["0: : false"],
              "_qe_overrides_": []
            }
        """.trimIndent()
        val rawB = """
            {
              "100:": ["0: : true", "1: : true"],
              "200:": ["0: : true"],
              "_qe_overrides_": []
            }
        """.trimIndent()

        val stateA = FlagAnalysisEngine.parseBackup(rawA, "a.json", mappings).getOrThrow()
        val stateB = FlagAnalysisEngine.parseBackup(rawB, "b.json", mappings).getOrThrow()

        val integrity = FlagAnalysisAdvancedEngine.verifyBackupIntegrity(stateA, rawA)
        assertTrue(integrity.duplicateSubFlagEntries.isNotEmpty())
        assertTrue(integrity.conflictingStates.isNotEmpty())

        assertEquals(UniversalRollupState.ALL_ENABLED, FlagAnalysisAdvancedEngine.getUniversalRollupState(stateB.flags[0]))
        val dist = FlagAnalysisAdvancedEngine.getCategoryDistributionStats(stateA.flags)
        assertTrue(dist.any { it.category == "Reels" })

        val comp = FlagAnalysisAdvancedEngine.compareBackups(stateA, stateB)
        assertTrue(comp.changedStateCount >= 1)

        // Bulk enable all in Stories
        val storiesKeys = FlagAnalysisAdvancedEngine.selectAllInCategory(stateA.flags, "Stories")
        val (updatedFlags, history) = FlagAnalysisAdvancedEngine.applyBulkStateToSelectedSubFlags(
            flags = stateA.flags,
            selectedSubKeys = storiesKeys,
            newEnabled = true,
            actionSource = "Test Bulk"
        )
        assertEquals(1, history.size)
        val updatedStory = updatedFlags.first { it.code == "200" }
        assertTrue(updatedStory.subFlags.first().isEnabled)
        assertTrue(
            FlagAnalysisAdvancedEngine.matchesOriginalAndModifiedFilters(
                updatedStory,
                OriginalStateFilter.ORIG_DISABLED,
                ModifiedStateFilter.FLIPPED_ON
            )
        )

        // Collection roundtrip
        val col = FlagAnalysisAdvancedEngine.buildCollectionFromSelection("My Reels", "Enable", updatedFlags, storiesKeys)
        FlagAnalysisAdvancedEngine.saveCollections(context, listOf(col))
        val loadedCols = FlagAnalysisAdvancedEngine.loadCollections(context)
        assertEquals(1, loadedCols.size)
        assertEquals("My Reels", loadedCols.first().name)
    }

    // ========== TOOL 5: IBACKUP ADVANCED ENGINE ==========

    @Test
    fun testIBackupAdvancedOrderedRoundTripVerificationCompareAndBatch() = runBlocking {
        val rawJson = """
            {
              "73763:": ["0: : true", "5: : false"],
              "empty_flag:": [],
              "custom_str": "hello",
              "custom_num": 42,
              "custom_bool": true,
              "_qe_overrides_": []
            }
        """.trimIndent()

        val analysis = IBackupAdvancedEngine.analyzeStructure(rawJson)
        assertEquals(IBackupInputStructure.CODE_BASED_JSON, analysis.detectedStructure)
        assertEquals(ConversionMode.JSON_TO_IBACKUP, analysis.recommendedMode)
        assertTrue(analysis.emptyArrayKeys.contains("empty_flag:"))
        assertEquals(3, analysis.unknownBackupPropertyCount)

        val info = IBackupInfo(
            id = 555666L,
            releaseId = "899fb7bc-1063-4622-9b6b-378609e128ce",
            name = "Ordered Test",
            author = "Tester",
            authorId = 123L,
            version = "2.1",
            releaseDate = "2026-11-29T12:00:00.000Z",
            changelog = "Initial changelog"
        )
        val validation = IBackupAdvancedEngine.validateIBackupOrJson(rawJson, ConversionMode.JSON_TO_IBACKUP, info)
        assertTrue(validation.isValidForConversion)
        assertTrue(validation.releaseIdValid)

        val (ibackupText, _, _) = IBackupAdvancedEngine.convertJsonToIbackupOrdered(
            inputContent = rawJson,
            info = info,
            formatStyle = JsonFormatStyle.PRETTY
        ).getOrThrow()

        // Order check: 73763: before empty_flag: before custom_str before custom_num before custom_bool before _qe_overrides_
        assertTrue(ibackupText.indexOf("\"73763:\"") < ibackupText.indexOf("\"empty_flag:\""))
        assertTrue(ibackupText.indexOf("\"custom_str\": \"hello\"") < ibackupText.indexOf("\"custom_num\": 42"))
        assertTrue(ibackupText.contains("\"custom_bool\": true"))
        assertTrue(ibackupText.contains("\"_qe_overrides_\": []"))

        val verification = IBackupAdvancedEngine.verifyConversion(rawJson, ibackupText)
        assertTrue(verification.countsMatchExactly)
        assertTrue(verification.emptyArraysPreserved)
        assertTrue(verification.qeOverridesPreserved)

        val comp = IBackupAdvancedEngine.comparePayloads(rawJson, ibackupText)
        assertEquals(0, comp.addedBackupKeys)
        assertEquals(0, comp.removedBackupKeys)
        assertEquals(0, comp.modifiedBackupKeys)

        val queue = listOf(IBackupAdvancedEngine.createBatchQueueItem("test.json", rawJson, ConversionMode.JSON_TO_IBACKUP))
        val processed = IBackupAdvancedEngine.processBatchQueue(
            items = queue,
            baseInfo = info,
            formatStyle = JsonFormatStyle.COMPACT,
            controlSignal = BatchControlSignal(),
            onItemUpdated = {}
        )
        assertEquals(1, processed.size)
        assertNotNull(processed.first().outputContent)
        assertEquals("2.2", IBackupAdvancedEngine.incrementVersionString("2.1"))
    }
}
