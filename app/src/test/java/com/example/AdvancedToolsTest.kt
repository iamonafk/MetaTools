package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.tools.AdvancedToolCatalog
import com.example.data.tools.AdvancedToolsStore
import com.example.data.tools.BackupMetadataFields
import com.example.data.tools.EditableMetaConfigEntry
import com.example.data.tools.FlagDiffStatus
import com.example.data.tools.JsonXmlDevToolsEngine
import com.example.data.tools.MetaConfigAndBackupToolsEngine
import com.example.data.tools.QrCodeEncoder
import com.example.data.tools.ResearchAndProductivityEngine
import com.example.model.AdvancedToolCategory
import com.example.model.AdvancedToolId
import com.example.model.SubFlag
import com.example.model.UniversalFlag
import org.json.JSONObject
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
class AdvancedToolsTest {

    @Test
    fun catalogHasAll60UniqueToolsAcross7Categories() {
        val all = AdvancedToolCatalog.allTools
        assertEquals("Expected 61 advanced tools (60 core + JSON Viewer Pro)", 61, all.size)
        assertEquals("Expected 7 advanced tool categories", 7, AdvancedToolCategory.entries.size)

        assertEquals("Tool keys must be strictly unique", 61, all.map { it.key }.toSet().size)
        assertEquals("Tool titles must be strictly unique", 61, all.map { it.title }.toSet().size)

        val expectedCounts = mapOf(
            AdvancedToolCategory.METACONFIG_FLAGS to 5,
            AdvancedToolCategory.BACKUP_FILES to 5,
            AdvancedToolCategory.JSON_DEV to 11,
            AdvancedToolCategory.INSTAGRAM_RESEARCH to 10,
            AdvancedToolCategory.PRODUCTIVITY to 10,
            AdvancedToolCategory.ANDROID_SYSTEM to 10,
            AdvancedToolCategory.DIRECT_METATOOLS to 10
        )
        expectedCounts.forEach { (cat, count) ->
            assertEquals("Category ${cat.id} count mismatch", count, AdvancedToolCatalog.toolsInCategory(cat).size)
        }

        all.forEach { tool ->
            assertTrue("Short description missing for ${tool.key}", tool.shortDescription.isNotBlank())
            assertTrue("Detailed help missing for ${tool.key}", tool.detailedHelp.isNotBlank())
            assertNotNull("Icon missing for ${tool.key}", AdvancedToolCatalog.toolIcon(tool))
        }
    }

    @Test
    fun storeAtomicWriteSnapshotRestoreAndPreferencesWork() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        AdvancedToolsStore.writeTextAtomic(context, "test_atomic.json", """{"v":1}""")
        assertEquals("""{"v":1}""", AdvancedToolsStore.readTextSafe(context, "test_atomic.json"))

        AdvancedToolsStore.writeTextAtomic(context, "test_atomic.json", """{"v":2}""")
        assertEquals("""{"v":2}""", AdvancedToolsStore.readTextSafe(context, "test_atomic.json"))

        assertTrue(AdvancedToolsStore.restoreSnapshot(context, "test_atomic.json"))
        assertEquals("""{"v":1}""", AdvancedToolsStore.readTextSafe(context, "test_atomic.json"))

        AdvancedToolsStore.toggleFavorite(context, AdvancedToolId.QR_CODE_GENERATOR)
        AdvancedToolsStore.togglePinned(context, AdvancedToolId.JSON_FORMATTER)
        AdvancedToolsStore.toggleHiddenCategory(context, AdvancedToolCategory.PRODUCTIVITY.id)
        AdvancedToolsStore.setCompactMode(context, true)
        AdvancedToolsStore.markToolOpened(context, AdvancedToolId.METACONFIG_EDITOR)

        val reloaded = AdvancedToolsStore.loadPrefs(context)
        assertTrue(AdvancedToolId.QR_CODE_GENERATOR.key in reloaded.favoriteToolKeys)
        assertTrue(AdvancedToolId.JSON_FORMATTER.key in reloaded.pinnedToolKeys)
        assertTrue(AdvancedToolCategory.PRODUCTIVITY.id in reloaded.hiddenCategoryIds)
        assertTrue(reloaded.compactMode)
        assertTrue((reloaded.recentToolTimestamps[AdvancedToolId.METACONFIG_EDITOR.key] ?: 0L) > 0L)

        val history = AdvancedToolsStore.loadActivityHistory(context)
        assertTrue(history.any { it.toolId == AdvancedToolId.METACONFIG_EDITOR.key })

        // Clean up toggled states so tests stay deterministic
        AdvancedToolsStore.toggleHiddenCategory(context, AdvancedToolCategory.PRODUCTIVITY.id)
        AdvancedToolsStore.setCompactMode(context, false)
    }

    @Test
    fun metaConfigAndBackupEngineValidatesDiffsAndPreservesUnknownFields() {
        val raw = """
            {
              "name": "Original Backup",
              "author": "Tester",
              "version": "1.0",
              "customExtraField": 42,
              "_qe_overrides_": {
                "ig_reels_toggle": {
                  "enabled": true,
                  "threshold": 10
                }
              }
            }
        """.trimIndent()

        val entries = MetaConfigAndBackupToolsEngine.parseEditableEntries(raw).getOrThrow()
        assertTrue(entries.isNotEmpty())
        assertTrue(MetaConfigAndBackupToolsEngine.validateEditableEntry(entries.first()) == null)
        val invalidEntry = EditableMetaConfigEntry("bad", "", "", "", "", "not_a_number", "NUMBER")
        assertNotNull(MetaConfigAndBackupToolsEngine.validateEditableEntry(invalidEntry))

        val rebuilt = MetaConfigAndBackupToolsEngine.buildJsonFromEntries(entries, wrapQeOverrides = true)
        assertTrue(JSONObject(rebuilt).has("_qe_overrides_"))

        val diffRows = MetaConfigAndBackupToolsEngine.diffFlagConfigs(
            """{"a": true, "b": 1, "c": "keep"}""",
            """{"a": false, "c": "keep", "d": 99}"""
        ).getOrThrow()
        assertEquals(FlagDiffStatus.MODIFIED, diffRows.first { it.key == "a" }.status)
        assertEquals(FlagDiffStatus.REMOVED, diffRows.first { it.key == "b" }.status)
        assertEquals(FlagDiffStatus.UNCHANGED, diffRows.first { it.key == "c" }.status)
        assertEquals(FlagDiffStatus.ADDED, diffRows.first { it.key == "d" }.status)

        val integrity = MetaConfigAndBackupToolsEngine.checkBackupIntegrity(raw)
        assertTrue(integrity.isValid)
        assertTrue(integrity.qeOverrideCount >= 1)

        val updatedMeta = MetaConfigAndBackupToolsEngine.applyBackupMetadata(
            raw,
            BackupMetadataFields("Updated", "Alex", "2.0", "Edited metadata", 1, true)
        ).getOrThrow()
        val updatedObj = JSONObject(updatedMeta)
        assertEquals("Updated", updatedObj.getJSONObject("_metadata").getString("name"))
        assertEquals(42, updatedObj.getInt("customExtraField"))
        assertTrue(updatedObj.has("_qe_overrides_"))

        val page = MetaConfigAndBackupToolsEngine.formatHexPage("MetaTools".toByteArray(), 0L, 8, false)
        assertTrue(page.lines.isNotEmpty())
        val hits = MetaConfigAndBackupToolsEngine.findBytesInArray("Hello MetaTools!".toByteArray(), "Meta")
        assertEquals(listOf(6), hits)
    }

    @Test
    fun jsonXmlDevToolsEngineWorksCorrectly() {
        val sample = """{"app":"MetaTools","version":"3.55.81","features":{"count":60,"offline":true}}"""
        val pretty = JsonXmlDevToolsEngine.formatJson(sample, 2).getOrThrow()
        assertTrue(pretty.contains("\n  \"app\""))
        assertFalse(JsonXmlDevToolsEngine.minifyJson(pretty).getOrThrow().contains("\n"))

        val paths = JsonXmlDevToolsEngine.findJsonPaths(sample, "count").getOrThrow()
        assertTrue(paths.any { it.path.contains("count") })

        val schema = JsonXmlDevToolsEngine.generateJsonSchema(sample).getOrThrow()
        assertTrue(JSONObject(schema).getString("\$schema").contains("json-schema.org/draft-07"))

        val valid = JsonXmlDevToolsEngine.validateJsonPro(sample, schema)
        assertTrue(valid.isValid)
        val invalid = JsonXmlDevToolsEngine.validateJsonPro("""{"broken": }""")
        assertFalse(invalid.isValid)
        assertTrue(invalid.issues.isNotEmpty())

        val tree = JsonXmlDevToolsEngine.buildJsonTree(sample).getOrThrow()
        assertTrue(tree.children.isNotEmpty())

        val compare = JsonXmlDevToolsEngine.compareJsonDocuments(
            listOf("A" to """{"x":1,"y":2}""", "B" to """{"x":1,"y":3,"z":4}""")
        ).getOrThrow()
        assertTrue(compare.any { it.status == "CHANGED" })
        assertTrue(compare.any { it.status == "ADDED" })

        val xml = """<config version="2"><flag name="reels">true</flag></config>"""
        val parsedXml = JsonXmlDevToolsEngine.parseXmlTree(xml).getOrThrow()
        assertEquals("config", parsedXml.first.tag)
        assertTrue(JsonXmlDevToolsEngine.formatXml(parsedXml.first).contains("<flag"))
        val xmlToJson = JsonXmlDevToolsEngine.convertXmlToJson(xml).getOrThrow()
        assertTrue(xmlToJson.json.contains("reels"))

        val b64 = JsonXmlDevToolsEngine.encodeBase64("MetaTools".toByteArray(), urlSafe = false, noWrap = true)
        assertEquals("MetaTools", String(JsonXmlDevToolsEngine.decodeBase64(b64).getOrThrow()))

        val hashes = JsonXmlDevToolsEngine.computeHashes("abc".toByteArray())
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", hashes["SHA-256"])
        assertEquals(128, hashes["SHA-512"]?.length)
        assertEquals(32, hashes["MD5"]?.length)
    }

    @Test
    fun researchAndProductivityEngineAndQrEncoderWork() {
        val flags = listOf(
            UniversalFlag(
                code = "101",
                name = "ig_reels_player",
                subFlags = listOf(
                    SubFlag(
                        code = "1",
                        name = "enable_hdr",
                        parentFlagCode = "101",
                        parentFlagName = "ig_reels_player",
                        category = "Reels"
                    )
                ),
                category = "Reels",
                originalEntry = "101:ig_reels_player"
            )
        )
        val stats = ResearchAndProductivityEngine.analyzeCategories(flags)
        assertEquals(1, stats.size)
        assertTrue(ResearchAndProductivityEngine.exportCategoryStatsCsv(stats).contains("Reels"))

        val names = ResearchAndProductivityEngine.generateFlagNameSuggestions("Enable dark mode toggle", "ig_android")
        assertTrue(names.isNotEmpty())

        val diffBuilds = ResearchAndProductivityEngine.compareBuildMetadata("ver=1\nsdk=35", "ver=2\nsdk=35")
        assertTrue(diffBuilds.any { it.first == "ver" && it.second != it.third })

        val changelog = ResearchAndProductivityEngine.buildChangelogMarkdown(
            appName = "MetaTools",
            version = "3.55.81",
            categoryTitle = "Tools",
            newFlags = "ig_reels_player",
            updatedSubFlags = "enable_hdr",
            removedEntries = "",
            notes = "Added 60 tools"
        )
        assertTrue(changelog.contains("3.55.81"))

        val textDiff = ResearchAndProductivityEngine.diffTextLines("a\nb\nc", "a\nx\nc")
        assertTrue(textDiff.any { it.kind == "REMOVE" && it.text == "b" })
        assertTrue(textDiff.any { it.kind == "ADD" && it.text == "x" })

        val rx = ResearchAndProductivityEngine.evaluateRegex(
            pattern = "(\\w+)=(\\d+)",
            sample = "a=10 b=20",
            replacement = "$1:[$2]",
            ignoreCase = false,
            multiline = false,
            dotAll = false
        )
        assertEquals(2, rx.matchCount)
        assertEquals("a:[10] b:[20]", rx.replacedText)

        val epoch = ResearchAndProductivityEngine.parseTimestampInput("1700000000")
        assertNotNull(epoch)
        assertTrue(ResearchAndProductivityEngine.formatTimestampDetails(epoch!!).isNotEmpty())

        val argb = ResearchAndProductivityEngine.parseHexColor("#FF00E676")
        assertNotNull(argb)
        val color = ResearchAndProductivityEngine.convertColor(argb!!)
        assertTrue(color.contrastOnBlack > 1.0)

        assertTrue(ResearchAndProductivityEngine.convertDataBytes(1.0, "MiB").isNotEmpty())
        assertTrue(ResearchAndProductivityEngine.convertDisplayUnits(16.0, "dp", 3.0f, 1.0f).isNotEmpty())
        assertTrue(ResearchAndProductivityEngine.convertTimeUnits(60.0, "s").isNotEmpty())

        val qr = QrCodeEncoder.encode("MetaTools v3.55.81", QrCodeEncoder.EccLevel.M).getOrThrow()
        assertTrue(qr.size >= 21)
        // Top-left finder pattern corner modules must be dark
        assertTrue(qr.modules[0][0])
        assertTrue(qr.modules[0][6])
        assertTrue(qr.modules[6][0])
        assertTrue(qr.modules[6][6])
        assertTrue(QrCodeEncoder.encode("").isFailure)
        assertTrue(QrCodeEncoder.encode("X".repeat(2000), QrCodeEncoder.EccLevel.M).isSuccess)
        assertTrue(QrCodeEncoder.encode("X".repeat(3100), QrCodeEncoder.EccLevel.L).isFailure)
    }
}
