package com.example

import com.example.data.JsonCodeToNameEngine
import com.example.model.JsonFormatStyle
import com.example.model.SubFlag
import com.example.model.UniversalFlag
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
class JsonCodeToNameEngineTest {

    private val sampleMapping = listOf(
        UniversalFlag(
            code = "69718",
            name = "ig_android_camera_waterfall",
            subFlags = listOf(
                SubFlag("4", "is_recording_waterfall_enabled", "69718", "ig_android_camera_waterfall", "Camera"),
                SubFlag("1", "is_postcapture_waterfall_enabled", "69718", "ig_android_camera_waterfall", "Camera")
            ),
            category = "Camera",
            originalEntry = "69718:ig_android_camera_waterfall:4:is_recording_waterfall_enabled:1:is_postcapture_waterfall_enabled"
        ),
        UniversalFlag(
            code = "53982",
            name = "ig_android_reels_swipe_opt",
            subFlags = listOf(
                SubFlag("0", "is_enabled", "53982", "ig_android_reels_swipe_opt", "Reels"),
                SubFlag("5", "cache_depth", "53982", "ig_android_reels_swipe_opt", "Reels")
            ),
            category = "Reels",
            originalEntry = "53982:ig_android_reels_swipe_opt:0:is_enabled:5:cache_depth"
        ),
        UniversalFlag(
            code = "89103",
            name = "ig_android_long_press",
            subFlags = listOf(
                SubFlag("3", "direct_tab", "89103", "ig_android_long_press", "Direct")
            ),
            category = "Direct",
            originalEntry = "89103:ig_android_long_press:3:direct_tab"
        ),
        UniversalFlag(
            code = "24298",
            name = "ig_android_reels_clips_video_launching_bitrate",
            subFlags = listOf(
                SubFlag("0", "transcoding_bitrate", "24298", "ig_android_reels_clips_video_launching_bitrate", "Video")
            ),
            category = "Video",
            originalEntry = "24298:ig_android_reels_clips_video_launching_bitrate:0:transcoding_bitrate"
        )
    )

    private val sampleCodeJson = """
    {
      "69718:": ["4: : true", "1: : true"],
      "53982:": ["0: : true"],
      "89103:": ["3: : "],
      "24298:": ["0: : 8000000"],
      "99999:": ["7: : false"],
      "_qe_overrides_": []
    }
    """.trimIndent()

    @Test
    fun testConvertCodeToName() {
        val result = JsonCodeToNameEngine.convert(sampleCodeJson, sampleMapping)
        assertTrue(result.isSuccess)

        val res = result.getOrThrow()
        val pretty = res.convertedJsonPretty

        // 1. Verify mapped universal flags format: code:name
        assertTrue("Output should contain mapped key 69718:ig_android_camera_waterfall",
            pretty.contains("\"69718:ig_android_camera_waterfall\":"))
        assertTrue("Output should contain mapped key 53982:ig_android_reels_swipe_opt",
            pretty.contains("\"53982:ig_android_reels_swipe_opt\":"))
        assertTrue("Output should contain mapped key 89103:ig_android_long_press",
            pretty.contains("\"89103:ig_android_long_press\":"))
        assertTrue("Output should contain mapped key 24298:ig_android_reels_clips_video_launching_bitrate",
            pretty.contains("\"24298:ig_android_reels_clips_video_launching_bitrate\":"))

        // 2. Verify subflag output format: "code: subflag_name: value"
        assertTrue("Output should contain '4: is_recording_waterfall_enabled: true'",
            pretty.contains("\"4: is_recording_waterfall_enabled: true\""))
        assertTrue("Output should contain '1: is_postcapture_waterfall_enabled: true'",
            pretty.contains("\"1: is_postcapture_waterfall_enabled: true\""))
        assertTrue("Output should contain '0: is_enabled: true'",
            pretty.contains("\"0: is_enabled: true\""))
        assertTrue("Output should contain '0: transcoding_bitrate: 8000000'",
            pretty.contains("\"0: transcoding_bitrate: 8000000\""))
        assertTrue("Output should contain '3: direct_tab: '",
            pretty.contains("\"3: direct_tab: \""))

        // 3. Verify unmapped universal code retained
        assertTrue("Unmapped code 99999: should be preserved",
            pretty.contains("\"99999:\":"))

        // 4. Verify _qe_overrides_ preserved
        assertTrue("_qe_overrides_ must be preserved exactly",
            pretty.contains("\"_qe_overrides_\": []"))
    }

    @Test
    fun testStatsAndCoverageCalculation() {
        val result = JsonCodeToNameEngine.convert(sampleCodeJson, sampleMapping)
        val res = result.getOrThrow()
        val stats = res.stats

        // Total universal flags = 5 (69718, 53982, 89103, 24298, 99999) - _qe_overrides_ is non-flag
        assertEquals(5, stats.totalUniversalFlags)
        assertEquals(4, stats.mappedUniversalFlags)
        assertEquals(1, stats.unmappedUniversalCodes)

        // Total subflags = 6 ("4", "1", "0", "3", "0", "7")
        assertEquals(6, stats.totalSubFlags)
        assertEquals(5, stats.mappedSubFlags)
        assertEquals(1, stats.unmappedSubflagCodes)

        // Coverage: 9 of 11 codes mapped = 81.8%
        assertTrue(stats.mappingCoveragePercentage > 80f)
        assertEquals(1, res.unmappedItems.size)
        assertEquals("99999", res.unmappedItems[0].universalCode)
    }

    @Test
    fun testParseSubFlagCodeAndValueHelper() {
        val pair1 = JsonCodeToNameEngine.parseSubFlagCodeAndValue("4: : true")
        assertEquals("4", pair1.first)
        assertEquals("true", pair1.second)

        val pair2 = JsonCodeToNameEngine.parseSubFlagCodeAndValue("0: transcoding_bitrate: 8000000")
        assertEquals("0", pair2.first)
        assertEquals("8000000", pair2.second)

        val pair3 = JsonCodeToNameEngine.parseSubFlagCodeAndValue("3: : ")
        assertEquals("3", pair3.first)
        assertEquals("", pair3.second)

        val pair4 = JsonCodeToNameEngine.parseSubFlagCodeAndValue("15: false")
        assertEquals("15", pair4.first)
        assertEquals("false", pair4.second)
    }

    @Test
    fun testCodeLookup() {
        val lookupUniversal = JsonCodeToNameEngine.lookupCode("89103", sampleMapping)
        assertFalse(lookupUniversal.isEmpty())
        assertTrue(lookupUniversal[0].first.contains("ig_android_long_press"))

        val lookupSub = JsonCodeToNameEngine.lookupCode("4", sampleMapping)
        assertFalse(lookupSub.isEmpty())
        assertTrue(lookupSub.any { it.first.contains("is_recording_waterfall_enabled") })
    }

    @Test
    fun testCompactAndPrettyJsonSerialization() {
        val result = JsonCodeToNameEngine.convert(sampleCodeJson, sampleMapping)
        val res = result.getOrThrow()

        val pretty = res.convertedJsonPretty
        assertTrue(pretty.contains("\n"))
        assertTrue(pretty.contains("  "))

        val compact = res.convertedJsonCompact
        assertFalse(compact.contains("\n"))
    }

    @Test
    fun testJsonValidationWithLineAndColumnAndReformatIndent() {
        val emptyReport = com.example.data.MetaToolsSharedUtils.validateJsonWithLocation("   ")
        assertFalse(emptyReport.isValid)
        assertEquals(1, emptyReport.line)
        assertEquals(1, emptyReport.column)

        val missingColon = "{\n  \"key\" \"value\"\n}"
        val missingColonReport = com.example.data.MetaToolsSharedUtils.validateJsonWithLocation(missingColon)
        assertFalse(missingColonReport.isValid)
        assertEquals(2, missingColonReport.line)
        assertTrue(missingColonReport.formattedMessage().contains("Line 2"))

        val trailingComma = "{\n  \"a\": [1, 2,],\n  \"b\": true\n}"
        val trailingReport = com.example.data.MetaToolsSharedUtils.validateJsonWithLocation(trailingComma)
        assertFalse(trailingReport.isValid)
        assertEquals(2, trailingReport.line)

        val unterminated = "{\n  \"a\": \"unclosed\n}"
        val unterminatedReport = com.example.data.MetaToolsSharedUtils.validateJsonWithLocation(unterminated)
        assertFalse(unterminatedReport.isValid)
        assertEquals(2, unterminatedReport.line)

        // Format with 4-space indent and Minify
        val rawMin = """{"69718:":["4: : true"],"_qe_overrides_":[]}"""
        val pretty4 = JsonCodeToNameEngine.reformatJson(
            rawMin,
            pretty = true,
            indentOption = com.example.model.JsonIndentOption.FOUR_SPACES
        ).getOrThrow()
        assertTrue(pretty4.contains("\n    \"69718:\""))
        assertTrue(pretty4.contains("\n        \"4: : true\""))

        val backMin = JsonCodeToNameEngine.reformatJson(pretty4, pretty = false).getOrThrow()
        assertFalse(backMin.contains("\n"))
        assertTrue(JsonCodeToNameEngine.reformatJson(trailingComma, pretty = true).isFailure)
    }

    @Test
    fun testBidirectionalNameToCodeConversionAndManualOverrides() {
        val nameBasedInput = """
        {
          "69718:ig_android_camera_waterfall": [
            "4: is_recording_waterfall_enabled: true",
            "is_postcapture_waterfall_enabled: false"
          ],
          "ig_android_reels_swipe_opt": [
            "is_enabled: true",
            "5: cache_depth: 12"
          ],
          "unicode_meta": "café ☕",
          "_qe_overrides_": []
        }
        """.trimIndent()

        val result = JsonCodeToNameEngine.convert(
            inputJson = nameBasedInput,
            mappingFlags = sampleMapping,
            direction = com.example.model.ConversionDirection.NAME_TO_CODE,
            indentOption = com.example.model.JsonIndentOption.FOUR_SPACES
        ).getOrThrow()

        val out = result.convertedJsonPretty
        assertTrue(out.contains("    \"69718:\": ["))
        assertTrue(out.contains("\"4: : true\""))
        assertTrue(out.contains("\"1: : false\""))
        assertTrue(out.contains("    \"53982:\": ["))
        assertTrue(out.contains("\"0: : true\""))
        assertTrue(out.contains("\"5: : 12\""))
        assertTrue(out.contains("\"unicode_meta\": \"café ☕\""))
        assertTrue(out.contains("\"_qe_overrides_\": []"))

        // Also test CodeToNameAdvancedEngine with nested object map & manual reverse override
        val advInput = """
        {
          "custom_manual_uni": [
            "custom_manual_sub: true"
          ],
          "ig_android_camera_waterfall": {
            "is_recording_waterfall_enabled": true
          }
        }
        """.trimIndent()
        val overrides = listOf(
            com.example.model.ManualCodeCorrection(
                id = "m1",
                scope = "UNIVERSAL",
                universalCode = "55555",
                assignedName = "custom_manual_uni"
            ),
            com.example.model.ManualCodeCorrection(
                id = "m2",
                scope = "SUBFLAG",
                universalCode = "55555",
                subFlagCode = "7",
                assignedName = "custom_manual_sub"
            )
        )
        val advOut = com.example.data.CodeToNameAdvancedEngine.convertAdvanced(
            inputJson = advInput,
            mappingFlags = sampleMapping,
            manualCorrections = overrides,
            options = com.example.model.CodeToNameConversionOptions(
                direction = com.example.model.ConversionDirection.NAME_TO_CODE,
                indentOption = com.example.model.JsonIndentOption.TWO_SPACES
            )
        ).getOrThrow()
        val advPretty = advOut.baseResult.convertedJsonPretty
        assertTrue(advPretty.contains("\"55555:\": ["))
        assertTrue(advPretty.contains("\"7: : true\""))
        assertTrue(advPretty.contains("\"69718:\": {"))
        assertTrue(advPretty.contains("\"4\": true"))
    }

    @Test
    fun testSafeClipboardHelperGuardsLimitsAndEmptyClips() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager

        // Clear/empty clip read
        cm.clearPrimaryClip()
        assertEquals(com.example.data.ClipboardReadResult.Empty, com.example.data.SafeClipboardHelper.readClipboardText(context))

        // Valid write & read roundtrip
        val payload = """{"69718:":["4: : true"]}"""
        val writeRes = com.example.data.SafeClipboardHelper.copyToClipboard(context, "MetaTools Test", payload)
        assertTrue(writeRes is com.example.data.ClipboardWriteResult.Success)
        val readRes = com.example.data.SafeClipboardHelper.readClipboardText(context)
        assertTrue(readRes is com.example.data.ClipboardReadResult.Success)
        assertEquals(payload, (readRes as com.example.data.ClipboardReadResult.Success).text)

        // Oversized (>700KB) write must gracefully return TooLarge without throwing TransactionTooLargeException
        val huge = "x".repeat(com.example.data.SafeClipboardHelper.MAX_SAFE_IPC_BYTES + 1024)
        val hugeWrite = com.example.data.SafeClipboardHelper.copyToClipboard(context, "Huge", huge)
        assertTrue(hugeWrite is com.example.data.ClipboardWriteResult.TooLarge)

        // MIME helpers
        assertTrue(com.example.data.SafeClipboardHelper.isSupportedTextMime("application/json"))
        assertTrue(com.example.data.SafeClipboardHelper.isSupportedTextMime("text/plain"))
        assertTrue(com.example.data.SafeClipboardHelper.isExplicitBinaryMime("image/png"))
        assertFalse(com.example.data.SafeClipboardHelper.isExplicitBinaryMime("application/json"))
    }
}

