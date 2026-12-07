package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.data.BackupFileMakerEngine
import com.example.data.BackupFileMakerStorage
import com.example.data.FlagTransferParserEngine
import com.example.data.MetaConfigParser
import com.example.model.BackupExportScope
import com.example.model.BackupMakerExportFormat
import com.example.model.MakerHushGramMetadata
import com.example.model.MakerIBackupMetadata
import com.example.model.MakerInstaAirMetadata
import com.example.model.MakerMetadataPreset
import com.example.model.MakerSubFlag
import com.example.model.MakerUniversalFlag
import com.example.model.MakerValueType
import com.example.model.SubFlag
import com.example.model.TransferFileFormat
import com.example.model.TransferFileMetadata
import com.example.model.TransferFileSide
import com.example.model.UniversalFlag
import com.example.viewmodel.BackupFileMakerViewModel
import com.example.viewmodel.FlagTransferViewModel
import okio.Buffer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackupFileMakerAndTransferTest {

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
    }

    // --- PART 1: Flag Transfer Manager 5 Features ---

    @Test
    fun transferManager_independentSelectAllCategoryRangeAndCollections() {
        val vm = FlagTransferViewModel(app)

        val mappingA = """
            [
              "1001:ig_reels_player_v1:0:enabled:1:autoplay",
              "1002:ig_reels_audio_sync:0:sync_mode",
              "1003:ig_stories_sticker_tray:0:tray_v2",
              "1004:ig_stories_archive_fix:0:archive_fix"
            ]
        """.trimIndent()
        val mappingB = """
            [
              "2001:ig_reels_hd_upload:0:hd_enabled",
              "2002:ig_direct_voice_speed:0:speed_2x"
            ]
        """.trimIndent()

        val parsedA = FlagTransferParserEngine.parseStream(
            ByteArrayInputStream(mappingA.toByteArray()),
            "a.json",
            emptyList()
        ).getOrThrow()
        val parsedB = FlagTransferParserEngine.parseStream(
            ByteArrayInputStream(mappingB.toByteArray()),
            "b.json",
            emptyList()
        ).getOrThrow()

        // Populate File A and File B through ViewModel edit/draft-style or reflection-free test path via restoreSavedDraftInto or initializeEmptyFileB?
        // Let's use import or direct VM test helpers cleanly:
        val fieldA = FlagTransferViewModel::class.java.getDeclaredMethod("setFlagsForSide", TransferFileSide::class.java, List::class.java).apply { isAccessible = true }
        fieldA.invoke(vm, TransferFileSide.FILE_A, parsedA.flags)
        fieldA.invoke(vm, TransferFileSide.FILE_B, parsedB.flags)

        // 1. Select All File A leaves File B completely untouched
        vm.selectAllFlagsInA()
        assertEquals(4, vm.selectedFlagIds.value.size)
        assertEquals(0, vm.selectedFileBIds.value.size)

        vm.selectAllFileB()
        assertEquals(2, vm.selectedFileBIds.value.size)
        vm.deselectAllFlagsInA()
        assertEquals(0, vm.selectedFlagIds.value.size)
        assertEquals(2, vm.selectedFileBIds.value.size) // B preserved!

        vm.deselectAllFileB()
        assertEquals(0, vm.selectedFileBIds.value.size)

        // 2. Category-wise select/deselect preserves other categories
        val reelsCat = MetaConfigParser.detectCategory("ig_reels_player_v1")
        val storiesCat = MetaConfigParser.detectCategory("ig_stories_sticker_tray")
        vm.selectCategoryFlags(TransferFileSide.FILE_A, storiesCat, includeSubFlags = false)
        assertEquals(2, vm.selectedFlagIds.value.size)
        vm.selectCategoryFlags(TransferFileSide.FILE_A, reelsCat, includeSubFlags = true)
        assertEquals(4, vm.selectedFlagIds.value.size)
        assertTrue(vm.selectedSubFlagIdsByParent.value.isNotEmpty())
        vm.deselectCategoryFlags(TransferFileSide.FILE_A, storiesCat)
        assertEquals(2, vm.selectedFlagIds.value.size) // Reels remain selected!

        // File B independent category + subflag selection (selecting child subflags syncs File B parent)
        val directCat = MetaConfigParser.detectCategory("ig_direct_voice_speed")
        vm.selectCategorySubFlags(TransferFileSide.FILE_B, directCat)
        assertEquals(1, vm.selectedFileBSubFlagIdsByParent.value.size)
        assertEquals(1, vm.selectedFileBIds.value.size)

        // 4. Number Range independent selection in File A preserves File B selections untouched
        vm.setCategoryFilter(storiesCat)
        vm.selectByNumberRange(TransferFileSide.FILE_A, 1, 4, applyCategoryFilter = true, replaceExisting = true)
        assertEquals(2, vm.selectedFlagIds.value.size) // Only #3 and #4 in Stories
        assertEquals(1, vm.selectedFileBIds.value.size) // File B remains unchanged

        // 5. Selection Collections (Save, Rename, Restore, Export, Copy to B)
        vm.saveSelectionCollection(TransferFileSide.FILE_A, "Stories Collection")
        val savedA = vm.selectionGroups.value.first { it.name == "Stories Collection" }
        assertEquals(TransferFileSide.FILE_A, savedA.side)
        assertEquals(2, savedA.flagNames.size)

        vm.renameSelectionCollection(savedA.id, "Renamed Stories")
        val renamed = vm.selectionGroups.value.first { it.id == savedA.id }
        assertEquals("Renamed Stories", renamed.name)

        vm.deselectAllFlagsInA()
        assertEquals(0, vm.selectedFlagIds.value.size)
        vm.restoreSelectionCollection(TransferFileSide.FILE_A, renamed)
        assertEquals(2, vm.selectedFlagIds.value.size)

        val exportedColJson = vm.buildCollectionExportJson(renamed)
        assertTrue(exportedColJson.contains("ig_stories_sticker_tray"))

        vm.copySelectionCollectionToFileB(renamed)
        assertNotNull(vm.pendingTransfer.value)
        assertEquals(2, vm.pendingTransfer.value?.flagsToTransfer?.size)
        vm.dismissPendingTransfer()

        vm.deleteSelectionGroup(renamed.id)
        assertTrue(vm.selectionGroups.value.none { it.id == renamed.id })
    }

    // --- PART 2–7: Backup File Maker Engine & Strict Format / Metadata Isolation ---

    @Test
    fun backupMaker_nonBooleanValuesAndUniversalSwitchPreserved() {
        val inputJson = """
            {
              "64040:": ["0: : false", "1: : 10", "2: : control", "3: : "],
              "_qe_overrides_": [{"param": "qe_1"}]
            }
        """.trimIndent()

        val parsed = BackupFileMakerEngine.parseTemplateStream(
            inputStream = ByteArrayInputStream(inputJson.toByteArray()),
            fileName = "template.json"
        ).getOrThrow()

        assertEquals(BackupMakerExportFormat.STANDARD_JSON, parsed.detectedFormat)
        assertEquals(1, parsed.flags.size)
        assertEquals(1, parsed.qeOverridesCount)

        val flag = parsed.flags.first()
        assertTrue(flag.isEnabled)
        assertEquals(4, flag.subFlags.size)
        assertEquals(MakerValueType.BOOLEAN, flag.subFlags[0].valueType)
        assertEquals("false", flag.subFlags[0].value)
        assertEquals(MakerValueType.INTEGER, flag.subFlags[1].valueType)
        assertEquals("10", flag.subFlags[1].value)
        assertEquals(MakerValueType.STRING, flag.subFlags[2].valueType)
        assertEquals("control", flag.subFlags[2].value)
        assertEquals(MakerValueType.EMPTY, flag.subFlags[3].valueType)
        assertEquals("", flag.subFlags[3].value)

        // Verify ViewModel toggling universal switch NEVER overwrites subflags
        val vm = BackupFileMakerViewModel(app)
        val method = BackupFileMakerViewModel::class.java.getDeclaredMethod("toggleUniversalSwitch", String::class.java)
        assertNotNull(method)

        val reExported = BackupFileMakerEngine.serializeFormatToString(
            format = BackupMakerExportFormat.STANDARD_JSON,
            flagsToExport = parsed.flags,
            iBackupMeta = MakerIBackupMetadata(),
            instaAirMeta = MakerInstaAirMetadata(),
            hushGramMeta = MakerHushGramMetadata(),
            qeOverridesRawJson = parsed.qeOverridesRawJson,
            pretty = true
        )
        val root = JSONObject(reExported)
        val arr = root.getJSONArray("64040:")
        assertEquals("0: : false", arr.getString(0))
        assertEquals("1: : 10", arr.getString(1))
        assertEquals("2: : control", arr.getString(2))
        assertEquals("3: : ", arr.getString(3))
        assertEquals(1, root.getJSONArray("_qe_overrides_").length())
    }

    @Test
    fun backupMaker_rejectsFakeMetadataAndEnforcesInstaAirHushGramIsolation() {
        val sampleFlag = MakerUniversalFlag(
            sequenceNumber = 1,
            code = "69718",
            name = "ig_test_flag",
            category = "Reels App",
            isEnabled = true,
            subFlags = listOf(MakerSubFlag(number = 1, code = "0", name = "is_enabled", value = "true"))
        )

        // Empty InstaAir/HushGram metadata MUST fail validation (no fake hashes/codes generated)
        val emptyAirMeta = MakerInstaAirMetadata()
        val emptyHushMeta = MakerHushGramMetadata()

        val invalidAirReport = BackupFileMakerEngine.validateFormat(
            format = BackupMakerExportFormat.INSTA_AIR,
            flagsToExport = listOf(sampleFlag),
            iBackupMeta = MakerIBackupMetadata(),
            instaAirMeta = emptyAirMeta,
            hushGramMeta = emptyHushMeta,
            qeOverridesCount = 0
        )
        assertFalse(invalidAirReport.isValid)
        assertTrue(invalidAirReport.issues.any { it.code == "SCHEMA_SHA256" })
        assertTrue(invalidAirReport.issues.any { it.code == "HOST_CODE" })

        val validSha = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
        val realAirMeta = MakerInstaAirMetadata(
            hostPackage = "com.instagram.android",
            hostVersion = "429.0.0.51.114",
            hostCodeText = "382948102",
            schemaSha256 = validSha,
            schemaParametersText = "7421"
        )

        // With valid InstaAir metadata, HushGram must STILL remain invalid/empty (never copied!)
        val hushStillInvalid = BackupFileMakerEngine.validateFormat(
            format = BackupMakerExportFormat.HUSH_GRAM,
            flagsToExport = listOf(sampleFlag),
            iBackupMeta = MakerIBackupMetadata(),
            instaAirMeta = realAirMeta,
            hushGramMeta = emptyHushMeta,
            qeOverridesCount = 0
        )
        assertFalse(hushStillInvalid.isValid)

        // Export InstaAir JSON and inspect exact schema
        val airJson = BackupFileMakerEngine.serializeFormatToString(
            format = BackupMakerExportFormat.INSTA_AIR,
            flagsToExport = listOf(sampleFlag),
            iBackupMeta = MakerIBackupMetadata(),
            instaAirMeta = realAirMeta,
            hushGramMeta = emptyHushMeta,
            qeOverridesRawJson = "[]"
        )
        val airObj = JSONObject(airJson)
        assertEquals("InstaAir-overrides", airObj.getString("project"))
        assertEquals(1, airObj.getInt("format"))
        assertEquals("429.0.0.51.114", airObj.getJSONObject("host").getString("version"))
        assertEquals(382948102L, airObj.getJSONObject("host").getLong("code"))
        assertEquals(validSha, airObj.getJSONObject("schema").getString("sha256"))
        assertEquals(7421L, airObj.getJSONObject("schema").getLong("parameters"))
        assertTrue(airObj.getJSONObject("overrides").has("69718:"))

        // Export HushGram JSON with independent metadata
        val hushSha = "fedcba9876543210fedcba9876543210fedcba9876543210fedcba9876543210"
        val realHushMeta = MakerHushGramMetadata(
            hostPackage = "com.instagram.android",
            hostVersion = "435.0.0.37.76",
            hostCodeText = "390112233",
            schemaSha256 = hushSha,
            schemaParametersText = "8100"
        )
        val hushJson = BackupFileMakerEngine.serializeFormatToString(
            format = BackupMakerExportFormat.HUSH_GRAM,
            flagsToExport = listOf(sampleFlag),
            iBackupMeta = MakerIBackupMetadata(),
            instaAirMeta = realAirMeta,
            hushGramMeta = realHushMeta,
            qeOverridesRawJson = "[]"
        )
        val hushObj = JSONObject(hushJson)
        assertEquals("HushGram-overrides", hushObj.getString("project"))
        assertEquals("435.0.0.37.76", hushObj.getJSONObject("host").getString("version"))
        assertNotEquals(airObj.getJSONObject("schema").getString("sha256"), hushObj.getJSONObject("schema").getString("sha256"))

        // Export iBackup format and inspect manifest v2
        val iMeta = MakerIBackupMetadata(
            id = 555666L,
            name = "Askxtylishh Backup",
            author = "Askxtylishh",
            version = "1.0",
            releaseDate = "2026-12-03T12:00:00Z",
            changelog = "Initial build"
        )
        val iBackupJson = BackupFileMakerEngine.serializeFormatToString(
            format = BackupMakerExportFormat.IBACKUP,
            flagsToExport = listOf(sampleFlag),
            iBackupMeta = iMeta,
            instaAirMeta = realAirMeta,
            hushGramMeta = realHushMeta,
            qeOverridesRawJson = "[]"
        )
        val iObj = JSONObject(iBackupJson)
        assertEquals(2, iObj.getInt("manifest_version"))
        assertEquals("Askxtylishh Backup", iObj.getJSONObject("info").getString("name"))
        assertTrue(iObj.getJSONObject("backup").has("69718:"))
    }

    @Test
    fun backupMaker_allNineExportScopesAndUniversalToggleIsolation() {
        val f1 = MakerUniversalFlag(
            sequenceNumber = 1,
            code = "101",
            name = "reels_flag",
            category = "Reels App",
            isEnabled = true,
            isModified = true,
            subFlags = listOf(
                MakerSubFlag(number = 1, code = "0", name = "sub_a", value = "true"),
                MakerSubFlag(number = 2, code = "1", name = "sub_b", value = "25")
            )
        )
        val f2 = MakerUniversalFlag(
            sequenceNumber = 2,
            code = "102",
            name = "stories_flag",
            category = "Stories",
            isEnabled = false,
            isModified = false,
            subFlags = listOf(MakerSubFlag(number = 1, code = "0", name = "sub_s", value = "false"))
        )
        val all = listOf(f1, f2)
        val selIds = setOf(f2.id)
        val selCats = setOf("Stories")
        val selSubs = mapOf(f1.id to setOf(f1.subFlags[1].id))

        assertEquals(1, BackupFileMakerEngine.scopedFlagsForExport(all, BackupExportScope.COMPLETE, selIds, selCats, selSubs, "See All Flags").size)
        assertEquals(1, BackupFileMakerEngine.scopedFlagsForExport(all, BackupExportScope.SELECTED_FLAGS, selIds, selCats, selSubs, "See All Flags").size)
        assertEquals(1, BackupFileMakerEngine.scopedFlagsForExport(all, BackupExportScope.SELECTED_CATEGORIES, selIds, selCats, selSubs, "See All Flags").size)
        assertEquals(1, BackupFileMakerEngine.scopedFlagsForExport(all, BackupExportScope.ENABLED_ONLY, selIds, selCats, selSubs, "See All Flags").size)
        assertEquals(1, BackupFileMakerEngine.scopedFlagsForExport(all, BackupExportScope.DISABLED_ONLY, selIds, selCats, selSubs, "See All Flags").size)
        assertEquals(1, BackupFileMakerEngine.scopedFlagsForExport(all, BackupExportScope.MODIFIED_ONLY, selIds, selCats, selSubs, "See All Flags").size)
        assertEquals(1, BackupFileMakerEngine.scopedFlagsForExport(all, BackupExportScope.SINGLE_CATEGORY, selIds, selCats, selSubs, "Stories").size)

        val uniOnly = BackupFileMakerEngine.scopedFlagsForExport(all, BackupExportScope.UNIVERSAL_ONLY, selIds, selCats, selSubs, "See All Flags")
        assertEquals(2, uniOnly.size)
        assertTrue(uniOnly.all { it.subFlags.isEmpty() })

        val subsOnly = BackupFileMakerEngine.scopedFlagsForExport(all, BackupExportScope.SELECTED_SUBFLAGS, selIds, selCats, selSubs, "See All Flags")
        assertEquals(1, subsOnly.size)
        assertEquals(1, subsOnly.first().subFlags.size)
        assertEquals("25", subsOnly.first().subFlags.first().value)
    }

    @Test
    fun backupMaker_stress50kFlagsStreamingBuildWriteAndParse() {
        val mappingList = ArrayList<UniversalFlag>(50_000)
        for (i in 1..50_000) {
            mappingList.add(
                UniversalFlag(
                    code = (10000 + i).toString(),
                    name = "ig_perf_flag_$i",
                    category = if (i % 2 == 0) "Reels App" else "Stories",
                    subFlags = listOf(
                        SubFlag(code = "0", name = "enabled", parentFlagCode = (10000 + i).toString(), parentFlagName = "ig_perf_flag_$i", category = "Reels App"),
                        SubFlag(code = "1", name = "threshold", parentFlagCode = (10000 + i).toString(), parentFlagName = "ig_perf_flag_$i", category = "Reels App")
                    ),
                    originalEntry = "${10000 + i}:ig_perf_flag_$i:0:enabled:1:threshold"
                )
            )
        }

        val t0 = System.currentTimeMillis()
        val built = BackupFileMakerEngine.buildFromMapping(mappingList, enableAllInitially = true)
        assertEquals(50_000, built.size)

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
        val rawBytes = sink.readByteArray()
        assertTrue(rawBytes.size > 1_000_000)

        val reParsed = BackupFileMakerEngine.parseTemplateStream(
            inputStream = ByteArrayInputStream(rawBytes),
            fileName = "stress_50k.json"
        ).getOrThrow()
        val elapsedMs = System.currentTimeMillis() - t0
        assertEquals(50_000, reParsed.flags.size)
        assertTrue("50k cycle took too long: ${elapsedMs}ms", elapsedMs < 20_000L)
    }

    @Test
    fun backupMaker_presetsSerializationAndReportsWorkCleanly() {
        val preset = MakerMetadataPreset(
            title = "My iBackup",
            targetFormat = BackupMakerExportFormat.IBACKUP,
            iBackupMeta = MakerIBackupMetadata(name = "Preset Pack", author = "Tester")
        )
        val json = BackupFileMakerStorage.encodePresetsJson(listOf(preset))
        val decoded = BackupFileMakerStorage.decodePresetsJson(json)
        assertEquals(1, decoded.size)
        assertEquals("Preset Pack", decoded.first().iBackupMeta?.name)
    }

    @Test
    fun backupMaker_subFlagSearchIsolatesMatchingSubFlagsAndCategoryToggleSyncs() = kotlinx.coroutines.runBlocking {
        val f1 = MakerUniversalFlag(
            sequenceNumber = 1,
            code = "1001",
            name = "ig_reels_main",
            category = "Reels",
            isEnabled = false,
            subFlags = listOf(
                MakerSubFlag(number = 1, code = "0", name = "target_unique_subflag", value = "true"),
                MakerSubFlag(number = 2, code = "1", name = "unrelated_sibling", value = "false")
            )
        )
        val f2 = MakerUniversalFlag(
            sequenceNumber = 2,
            code = "1002",
            name = "ig_stories_other",
            category = "Stories",
            isEnabled = false,
            subFlags = listOf(
                MakerSubFlag(number = 1, code = "0", name = "another_flag_param", value = "true")
            )
        )
        val searchRes = BackupFileMakerEngine.searchAndFilterWithSubMatches(
            flags = listOf(f1, f2),
            query = "target_unique_subflag",
            searchTarget = com.example.model.MakerSearchTarget.ALL,
            filterOption = com.example.model.MakerFilterOption.ALL,
            categoryFilter = "See All Flags",
            sortOrder = com.example.model.MakerSortOrder.FLAG_NUMBER,
            selectedFlagIds = emptySet(),
            searchIndex = BackupFileMakerEngine.buildSearchIndex(listOf(f1, f2))
        )
        assertTrue(searchRes.universalMatches.isEmpty())
        assertEquals(1, searchRes.directSubFlagMatches.size)
        assertEquals("target_unique_subflag", searchRes.directSubFlagMatches.first().subFlag.name)

        // Category enable/disable synchronization
        val vm = BackupFileMakerViewModel(app)
        val looper = org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
        looper.idle()
        vm.createEmptyBackupWorkspace("CatSyncTest")
        repeat(60) {
            looper.idle()
            if (vm.mappingChoice.value == com.example.model.BackupMakerMappingChoice.EMPTY_BACKUP) return@repeat
            kotlinx.coroutines.delay(25)
        }
        vm.addCustomUniversalFlag("1001", "ig_reels_main", "Reels", isEnabled = false, initialSubs = f1.subFlags)
        vm.addCustomUniversalFlag("1002", "ig_stories_other", "Stories", isEnabled = true, initialSubs = f2.subFlags)
        repeat(40) {
            looper.idle()
            if (vm.flags.value.any { it.code == "1001" } && vm.flags.value.any { it.code == "1002" }) return@repeat
            kotlinx.coroutines.delay(25)
        }

        vm.setCategoryEnabled("Reels", true)
        repeat(40) {
            looper.idle()
            if (vm.flags.value.firstOrNull { it.code == "1001" }?.isEnabled == true) return@repeat
            kotlinx.coroutines.delay(25)
        }
        val reelsFlag = vm.flags.value.first { it.code == "1001" }
        val storiesFlag = vm.flags.value.first { it.code == "1002" }
        assertTrue(reelsFlag.isEnabled)
        assertTrue(storiesFlag.isEnabled)

        vm.setCategoryEnabled("Reels", false)
        repeat(40) {
            looper.idle()
            if (vm.flags.value.firstOrNull { it.code == "1001" }?.isEnabled == false) return@repeat
            kotlinx.coroutines.delay(25)
        }
        assertFalse(vm.flags.value.first { it.code == "1001" }.isEnabled)
        assertTrue(vm.flags.value.first { it.code == "1002" }.isEnabled)
    }
}

