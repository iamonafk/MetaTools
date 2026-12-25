package com.example

import com.example.data.FlagSearchMatcher
import com.example.data.IBackupAdvancedEngine
import com.example.data.IBackupConverterEngine
import com.example.model.AppUiPreset
import com.example.model.AppUiPresetSpec
import com.example.model.CodeToNameMappingSource
import com.example.model.ConversionMode
import com.example.model.FontSlot
import com.example.model.JsonFormatStyle
import com.example.model.MetaThemeConfig
import com.example.ui.theme.applyAppUiPresetOverlay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MetaToolsLatestEnhancementsTest {

    @Test
    fun appUiPresets_haveFiveEntriesInExactOrder_andSystemSync() {
        val entries = AppUiPreset.entries
        assertEquals(5, entries.size)
        assertEquals(AppUiPreset.DEFAULT, entries[0])
        assertEquals(AppUiPreset.FLOATING, entries[1])
        assertEquals(AppUiPreset.NON_FLOATING, entries[2])
        assertEquals(AppUiPreset.INSTAGRAM, entries[3])
        assertEquals(AppUiPreset.NOTHING_UI, entries[4])

        val baseLight = MetaThemeConfig(isLightTheme = true)
        val baseDark = MetaThemeConfig(isLightTheme = false)

        // Preset 1 preserves explicit user choice
        assertTrue(applyAppUiPresetOverlay(baseLight, AppUiPreset.DEFAULT, systemDark = true).isLightTheme)
        assertFalse(applyAppUiPresetOverlay(baseDark, AppUiPreset.DEFAULT, systemDark = false).isLightTheme)

        // Presets 2-5 auto-sync with Android system Light/Dark
        listOf(
            AppUiPreset.FLOATING,
            AppUiPreset.NON_FLOATING,
            AppUiPreset.INSTAGRAM,
            AppUiPreset.NOTHING_UI
        ).forEach { preset ->
            assertTrue(AppUiPresetSpec.forPreset(preset).followsSystemTheme)
            assertFalse(applyAppUiPresetOverlay(baseLight, preset, systemDark = true).isLightTheme)
            assertTrue(applyAppUiPresetOverlay(baseDark, preset, systemDark = false).isLightTheme)
        }

        // Nothing UI applies monospace slot typography
        val nothingOverlay = applyAppUiPresetOverlay(baseDark, AppUiPreset.NOTHING_UI, systemDark = true)
        assertEquals("system_monospace", nothingOverlay.fonts.slotConfigs[FontSlot.HEADING]?.fontId)
        assertEquals("system_monospace", nothingOverlay.fonts.slotConfigs[FontSlot.BUTTON]?.fontId)
    }

    @Test
    fun flagSearchMatcher_normalizesSeparatorsAndRanksRelevance() {
        assertEquals("ig android reels v2", FlagSearchMatcher.normalize("IG_Android-Reels.v2"))
        assertTrue(FlagSearchMatcher.matchesPartial("ig_android_reels_v2", "android reels"))
        assertTrue(FlagSearchMatcher.matchesPartial("ig_android_reels_v2", "reels android"))
        assertFalse(FlagSearchMatcher.matchesPartial("ig_android_stories", "reels"))

        val exact = FlagSearchMatcher.relevanceScore("reels_enabled", "reels_enabled")
        val prefix = FlagSearchMatcher.relevanceScore("reels_enabled", "reels")
        val partial = FlagSearchMatcher.relevanceScore("ig_reels_enabled", "reels")
        assertTrue(exact > prefix)
        assertTrue(prefix > partial)
    }

    @Test
    fun backupConverter_exposesExactlyThreeModes_andConvertsToInstaAir() {
        assertEquals(3, ConversionMode.entries.size)
        assertEquals(
            setOf(
                ConversionMode.JSON_TO_IBACKUP,
                ConversionMode.IBACKUP_TO_JSON,
                ConversionMode.JSON_TO_INSTAAIR_JSON
            ),
            ConversionMode.entries.toSet()
        )

        val inputJson = """{"1001":["1:true","2:hello"],"1002":["0:false"]}"""
        val ordered = IBackupAdvancedEngine.convertJsonToInstaAirOrdered(
            inputContent = inputJson,
            sourceFileName = "sample.json",
            formatStyle = JsonFormatStyle.PRETTY,
            hostVersion = "350.0.0.0.100"
        )
        assertTrue(ordered.isSuccess)
        val (output, preview, fileName) = ordered.getOrThrow()
        assertEquals(ConversionMode.JSON_TO_INSTAAIR_JSON, preview.mode)
        assertEquals(2, preview.totalUniversalFlags)
        assertEquals(3, preview.totalSubFlagEntries)
        assertTrue(fileName.endsWith("_instaair.json"))
        assertTrue(output.contains("\"project\": \"InstaAir-overrides\""))
        assertTrue(output.contains("\"parameters\": 3"))
        assertTrue(output.contains("\"overrides\""))
        assertTrue(output.contains("\"sha256\""))
        assertTrue(output.contains("\"350.0.0.0.100\""))

        // Empty input fails gracefully
        assertTrue(IBackupConverterEngine.convertJsonToInstaAir("   ").isFailure)
        assertTrue(IBackupAdvancedEngine.convertJsonToInstaAirOrdered("   ").isFailure)
    }

    @Test
    fun codeToNameMappingSource_includesLocalImportOption() {
        assertEquals(
            setOf(
                CodeToNameMappingSource.BUILT_IN,
                CodeToNameMappingSource.CUSTOM,
                CodeToNameMappingSource.IMPORTED_LOCAL
            ),
            CodeToNameMappingSource.entries.toSet()
        )
    }
}
