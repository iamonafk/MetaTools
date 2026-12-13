package com.example

import com.example.data.FlagAnalysisSearchEngine
import com.example.data.MappingChangelogEngine
import com.example.data.MappingCompareEngine
import com.example.data.MappingDiagnosticsParser
import com.example.data.MappingVersionHistoryEngine
import com.example.data.MetaConfigParser
import com.example.model.AnalyzedSubFlag
import com.example.model.AnalyzedUniversalFlag
import com.example.model.CategoryOrderMode
import com.example.model.ChangelogExportFormat
import com.example.model.ChangelogSortMode
import com.example.model.CompareScopeMode
import com.example.model.ComparisonFilterConfig
import com.example.model.DiagnosticIssueType
import com.example.model.FlagAnalysisFilter
import com.example.model.FlagAnalysisMatchKind
import com.example.model.FlagAnalysisSearchMode
import com.example.model.SavedChangelogRecord
import com.example.model.SavedMappingVersionEntry
import com.example.model.SubFlag
import com.example.model.UniversalFlag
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MappingToolAndFlagAnalysisUpgradeTest {

    private fun makeFlag(
        code: String,
        name: String,
        subs: List<Pair<String, String>> = emptyList()
    ): UniversalFlag {
        val cat = MetaConfigParser.detectCategory(name)
        return UniversalFlag(
            code = code,
            name = name,
            subFlags = subs.map { (sc, sn) ->
                SubFlag(
                    code = sc,
                    name = sn,
                    parentFlagCode = code,
                    parentFlagName = name,
                    category = cat
                )
            },
            category = cat,
            originalEntry = "$code:$name"
        )
    }

    @Test
    fun smartChangelog_followsExactSixSections_andStrictIsolationRules() {
        val oldFlags = listOf(
            // Existing flag that gets updated: 1 added sub, 1 removed sub, 1 unchanged sub, 1 code-changed sub
            makeFlag(
                code = "1001",
                name = "ig_android_reels_player_v2",
                subs = listOf(
                    "10" to "enable_hd_playback",
                    "11" to "deprecated_prefetch_flag",
                    "12" to "buffer_size_tune"
                )
            ),
            // Existing flag that stays completely unchanged
            makeFlag(
                code = "1002",
                name = "ig_android_stories_sticker_pack",
                subs = listOf("20" to "enable_music_sticker")
            ),
            // Existing flag completely removed (has sub-flags that must NOT leak into Removed section individually)
            makeFlag(
                code = "1003",
                name = "ig_android_legacy_direct_drawer",
                subs = listOf("30" to "legacy_drawer_bounce_anim")
            )
        )

        val newFlags = listOf(
            makeFlag(
                code = "1001",
                name = "ig_android_reels_player_v2",
                subs = listOf(
                    "10" to "enable_hd_playback", // unchanged -> MUST NOT appear in Updated Flags
                    "120" to "buffer_size_tune", // code changed -> ~ buffer_size_tune (12 -> 120)
                    "13" to "enable_adaptive_hdr" // added -> + enable_adaptive_hdr
                )
            ),
            makeFlag(
                code = "1002",
                name = "ig_android_stories_sticker_pack",
                subs = listOf("20" to "enable_music_sticker")
            ),
            // Newly added Universal Flag (its sub-flags must NOT appear in What's New)
            makeFlag(
                code = "2001",
                name = "ig_android_clips_remix_audio",
                subs = listOf("40" to "new_parent_subflag_internal")
            )
        )

        val report = MappingCompareEngine.compare(oldFlags, newFlags, "old_map.json", "new_map.json")
        // Blank version -> MUST NEVER fabricate a version string
        val docNoVersion = MappingChangelogEngine.generateChangelog(report, application = "Instagram", version = "")
        assertEquals("Instagram", docNoVersion.application)
        assertEquals("", docNoVersion.version)

        val txtNoVersion = MappingChangelogEngine.formatAsTxt(docNoVersion)
        assertTrue(txtNoVersion.startsWith("Application: Instagram"))
        assertFalse("Blank version must never emit a Version header or fake version", txtNoVersion.contains("Version:"))

        // Exact 6-section order with user-supplied version
        val docWithVersion = MappingChangelogEngine.generateChangelog(report, application = "Instagram", version = "461.0.0.0.1")
        val txt = MappingChangelogEngine.formatAsTxt(docWithVersion)

        val idxApp = txt.indexOf("Application: Instagram")
        val idxVer = txt.indexOf("Version: 461.0.0.0.1")
        val idxWhatsNew = txt.indexOf("What's New")
        val idxUpdated = txt.indexOf("Updated Flags")
        val idxRemoved = txt.indexOf("Removed\n")
        val idxSummary = txt.indexOf("Summary\n")

        assertTrue(idxApp in 0 until idxVer)
        assertTrue(idxVer < idxWhatsNew)
        assertTrue(idxWhatsNew < idxUpdated)
        assertTrue(idxUpdated < idxRemoved)
        assertTrue(idxRemoved < idxSummary)

        // Isolate What's New: ONLY newly added Universal Flags, NO sub-flags
        val whatsNewBlock = txt.substring(idxWhatsNew, idxUpdated)
        assertTrue(whatsNewBlock.contains("ig_android_clips_remix_audio"))
        assertFalse(whatsNewBlock.contains("new_parent_subflag_internal"))
        assertFalse(whatsNewBlock.contains("ig_android_reels_player_v2"))

        // Isolate Updated Flags: ONLY existing updated parent + changed sub-flags, NEVER unchanged subs or new/removed parents
        val updatedBlock = txt.substring(idxUpdated, idxRemoved)
        assertTrue(updatedBlock.contains("ig_android_reels_player_v2"))
        assertTrue(updatedBlock.contains("- + enable_adaptive_hdr"))
        assertTrue(updatedBlock.contains("- - deprecated_prefetch_flag"))
        assertTrue(updatedBlock.contains("- ~ buffer_size_tune (12 -> 120)"))
        assertFalse("Unchanged sub-flag must never appear", updatedBlock.contains("enable_hd_playback"))
        assertFalse(updatedBlock.contains("ig_android_clips_remix_audio"))
        assertFalse(updatedBlock.contains("ig_android_legacy_direct_drawer"))

        // Isolate Removed: ONLY completely removed Universal Flags, NEVER removed sub-flags
        val removedBlock = txt.substring(idxRemoved, idxSummary)
        assertTrue(removedBlock.contains("ig_android_legacy_direct_drawer"))
        assertFalse("Removed sub-flag from existing parent must NOT appear in Removed", removedBlock.contains("deprecated_prefetch_flag"))
        assertFalse("Sub-flag of removed parent must NOT appear separately", removedBlock.contains("legacy_drawer_bounce_anim"))

        // Exact Summary Counts
        assertEquals(1, docWithVersion.summary.newFlagsCount)
        assertEquals(1, docWithVersion.summary.newSubFlagsCount) // 1 added to existing parent
        assertEquals(1, docWithVersion.summary.removedFlagsCount)
        assertEquals(1, docWithVersion.summary.removedSubFlagsCount) // 1 removed from existing parent
        assertEquals(1, docWithVersion.summary.modifiedUniversalFlagsCount)
        assertEquals(1, docWithVersion.summary.modifiedSubFlagsCount)
        assertEquals(1, docWithVersion.summary.unchangedUniversalFlagsCount)
        assertEquals(2, docWithVersion.summary.unchangedSubFlagsCount) // enable_hd_playback + enable_music_sticker
    }

    @Test
    fun smartChangelog_jsonAndHtmlExports_andTemplates_andComparisonDiffWork() {
        val oldFlags = listOf(
            makeFlag("10", "ig_android_feed_carousel", listOf("1" to "carousel_v1"))
        )
        val newFlags = listOf(
            makeFlag("10", "ig_android_feed_carousel", listOf("1" to "carousel_v1", "2" to "carousel_zoom")),
            makeFlag("20", "ig_android_notes_prompt")
        )
        val report = MappingCompareEngine.compare(oldFlags, newFlags, "a.json", "b.json")
        val compactTpl = MappingChangelogEngine.builtInTemplates().first { it.name == "Compact" }
        val doc = MappingChangelogEngine.generateChangelog(report, application = "Instagram", version = "1.2.3", template = compactTpl)

        // Exact 6 top-level JSON keys
        val jsonStr = MappingChangelogEngine.formatAsJson(doc, compactTpl)
        val parsed = JSONObject(jsonStr)
        assertEquals("Instagram", parsed.getString("application"))
        assertEquals("1.2.3", parsed.getString("version"))
        assertTrue(parsed.has("whats_new"))
        assertTrue(parsed.has("updated_flags"))
        assertTrue(parsed.has("removed"))
        assertTrue(parsed.has("summary"))
        assertEquals(1, parsed.getJSONObject("summary").getInt("new_flags"))
        assertEquals(1, parsed.getJSONObject("summary").getInt("modified_universal_flags"))

        // HTML offline document
        val html = MappingChangelogEngine.formatAsHtml(doc, compactTpl)
        assertTrue(html.contains("<!DOCTYPE html>"))
        assertTrue(html.contains("ig_android_notes_prompt"))
        assertTrue(html.contains("carousel_zoom"))

        // Manual raw override does not mutate report & can be bypassed when regenerating
        val editedDoc = doc.copy(rawTextOverride = "Custom Raw Output", isManuallyEdited = true)
        assertEquals("Custom Raw Output", MappingChangelogEngine.formatAsTxt(editedDoc, compactTpl, respectManualRawOverride = true))
        val regenerated = MappingChangelogEngine.formatAsTxt(editedDoc, compactTpl, respectManualRawOverride = false)
        assertTrue(regenerated.contains("ig_android_notes_prompt"))

        // Saved changelogs diff & multi-export
        val recA = SavedChangelogRecord(
            title = "Release A",
            application = "Instagram",
            version = "1.0",
            oldSourceName = "o",
            newSourceName = "n",
            txtContent = "Application: Instagram\n- flag_a",
            jsonContent = jsonStr,
            htmlContent = html
        )
        val recB = SavedChangelogRecord(
            title = "Release B",
            application = "Instagram",
            version = "1.1",
            oldSourceName = "o2",
            newSourceName = "n2",
            txtContent = "Application: Instagram\n- flag_a\n- flag_b",
            jsonContent = jsonStr,
            htmlContent = html
        )
        val cmp = MappingChangelogEngine.compareSavedChangelogs(recA, recB)
        assertEquals(1, cmp.addedLinesCount)
        assertEquals(0, cmp.removedLinesCount)
        val multiTxt = MappingChangelogEngine.buildMultiChangelogExport(listOf(recA, recB), ChangelogExportFormat.TXT)
        assertTrue(multiTxt.contains("### Release A"))
        assertTrue(multiTxt.contains("### Release B"))
    }

    @Test
    fun mappingDiagnostics_analytics_filters_andVersionHistoryTimelineWork() {
        // Missing parent relationship validation check
        val orphanJson = """["::555:orphan_sub_without_parent", "100:ig_android_reels_test:1:sub_a"]"""
        val diag = MappingDiagnosticsParser.parseJsonString(orphanJson, "orphan_test.json")
        assertTrue(diag.subFlagConsistencyIssues.any { it.type == DiagnosticIssueType.MISSING_PARENT_RELATIONSHIP })

        val v1Flags = listOf(
            makeFlag("100", "ig_android_reels_x", listOf("1" to "sub_one")),
            makeFlag("200", "ig_android_stories_y", listOf("2" to "sub_two"))
        )
        val v2Flags = listOf(
            makeFlag("100", "ig_android_reels_x", listOf("1" to "sub_one", "3" to "sub_added")),
            makeFlag("300", "ig_android_direct_z")
        )
        val report = MappingCompareEngine.compareWithDiagnostics(v1Flags, v2Flags, "v1.json", "v2.json", diag, diag)

        val metrics = MappingChangelogEngine.computeAnalyticsMetrics(report)
        assertEquals(2, metrics.oldUniversalCount)
        assertEquals(2, metrics.newUniversalCount)
        assertEquals(1, metrics.newUniversalCountDelta)
        assertEquals(1, metrics.removedUniversalCount)
        assertEquals(1, metrics.modifiedUniversalCount)
        assertEquals("1.00 : 1", metrics.addedToRemovedRatioText)

        // Apply comparison filters without mutating original report
        val filtered = MappingChangelogEngine.applyComparisonFilters(
            report,
            ComparisonFilterConfig(scopeMode = CompareScopeMode.ADDED_AND_REMOVED_ONLY)
        )
        assertEquals(1, filtered.newFlags.size)
        assertEquals(1, filtered.removedFlags.size)
        assertEquals(0, filtered.updatedSubFlags.size)
        assertEquals(1, report.newSubFlags.size) // original report untouched

        // Version History & Timeline Tracking — blank userVersion must stay null
        val snap1 = SavedMappingVersionEntry(label = "v1.json", sourceName = "v1.json", userVersion = null, importedAt = 1000L)
        val snap2 = SavedMappingVersionEntry(label = "v2.json", sourceName = "v2.json", userVersion = "462.0", importedAt = 2000L)
        val snap3 = SavedMappingVersionEntry(label = "v3.json", sourceName = "v3.json", userVersion = null, importedAt = 3000L)
        val v3Flags = listOf(makeFlag("300", "ig_android_direct_z")) // ig_android_reels_x removed in v3

        val lifecycle = MappingVersionHistoryEngine.computeFlagLifecycleFromSnapshots(
            queryName = "ig_android_reels_x",
            snapshotsChronological = listOf(snap1 to v1Flags, snap2 to v2Flags, snap3 to v3Flags)
        )
        assertNotNull(lifecycle)
        assertEquals("v1.json", lifecycle!!.firstSeenLabel)
        assertNull("Unprovided userVersion must remain null", lifecycle.firstSeenVersion)
        assertEquals("v2.json", lifecycle.lastSeenLabel)
        assertEquals("462.0", lifecycle.lastSeenVersion)
        assertEquals("v2.json", lifecycle.lastModifiedLabel)
        assertEquals("v3.json", lifecycle.removedLabel)
        assertNull(lifecycle.removedVersion)
    }

    @Test
    fun flagAnalysisSubFlagSearchFix_displaysOnlyMatchingSubFlags_whileKeepingParentVisible() {
        val parentA = AnalyzedUniversalFlag(
            code = "9001",
            rawKey = "9001",
            name = "ig_android_profile_toolbar",
            category = "Profile",
            isUnknown = false,
            subFlags = listOf(
                AnalyzedSubFlag("101", "profile_toolbar_animation", isUnknown = false, isEnabled = true, originalEnabled = true, rawEntryString = "101: :true"),
                AnalyzedSubFlag("102", "profile_toolbar_badge_dot", isUnknown = false, isEnabled = false, originalEnabled = false, rawEntryString = "102: :false"),
                AnalyzedSubFlag("103", "profile_toolbar_share_sheet", isUnknown = false, isEnabled = true, originalEnabled = false, rawEntryString = "103: :true")
            )
        )
        val parentB = AnalyzedUniversalFlag(
            code = "9002",
            rawKey = "9002",
            name = "ig_android_reels_audio_browser",
            category = "Reels",
            isUnknown = false,
            subFlags = listOf(
                AnalyzedSubFlag("201", "enable_trending_audio_badge", isUnknown = false, isEnabled = false, originalEnabled = false, rawEntryString = "201: :false")
            )
        )
        val allFlags = listOf(parentA, parentB)

        // 1. Sub-flag search MUST return parent A with ONLY "profile_toolbar_animation"
        val subHits = FlagAnalysisSearchEngine.filterAndClassifyFlags(
            flags = allFlags,
            query = "profile_toolbar_animation"
        )
        assertEquals(1, subHits.size)
        assertEquals("ig_android_profile_toolbar", subHits[0].flag.name)
        assertEquals("9001", subHits[0].flag.code)
        assertEquals(FlagAnalysisMatchKind.SUBFLAG_MATCH, subHits[0].matchKind)
        assertEquals(1, subHits[0].flag.subFlags.size)
        assertEquals("profile_toolbar_animation", subHits[0].flag.subFlags[0].name)
        assertEquals(3, subHits[0].totalStateFilteredSubCount)

        // 2. Underscore/space normalized sub-flag search
        val normalizedHits = FlagAnalysisSearchEngine.filterAndClassifyFlags(
            flags = allFlags,
            query = "badge dot"
        )
        assertEquals(1, normalizedHits.size)
        assertEquals(listOf("profile_toolbar_badge_dot"), normalizedHits[0].flag.subFlags.map { it.name })

        // 3. Parent name search displays BOTH_PARENT_AND_SUB or PARENT_MATCH and keeps all matching subs visible
        val parentHits = FlagAnalysisSearchEngine.filterAndClassifyFlags(
            flags = allFlags,
            query = "ig_android_reels_audio_browser"
        )
        assertEquals(1, parentHits.size)
        assertEquals(FlagAnalysisMatchKind.PARENT_MATCH, parentHits[0].matchKind)
        assertEquals(1, parentHits[0].flag.subFlags.size)

        // 4. Both parent & sub contain token "profile_toolbar" -> BOTH_PARENT_AND_SUB
        val bothHits = FlagAnalysisSearchEngine.filterAndClassifyFlags(
            flags = allFlags,
            query = "profile_toolbar"
        )
        assertEquals(1, bothHits.size)
        assertEquals(FlagAnalysisMatchKind.BOTH_PARENT_AND_SUB, bothHits[0].matchKind)
        assertEquals(3, bothHits[0].flag.subFlags.size)

        // 5. Sub-flag code search works and keeps parent visible
        val codeHit = FlagAnalysisSearchEngine.filterAndClassifyFlags(
            flags = allFlags,
            query = "102",
            searchMode = FlagAnalysisSearchMode.EXACT
        )
        assertEquals(1, codeHit.size)
        assertEquals("profile_toolbar_badge_dot", codeHit[0].flag.subFlags.single().name)

        // 6. Clearing query restores all sub-flags
        val cleared = FlagAnalysisSearchEngine.filterAndClassifyFlags(
            flags = allFlags,
            query = "",
            filter = FlagAnalysisFilter.ALL
        )
        assertEquals(2, cleared.size)
        assertEquals(3, cleared[0].flag.subFlags.size)

        // 7. Individual sub-flag value editor updates cleanly
        val edited = FlagAnalysisSearchEngine.updateSubFlagValue(allFlags, "9001", "102", "true")
        assertTrue(edited[0].subFlags.first { it.subCode == "102" }.isEnabled)
    }

    @Test
    fun largeScaleBenchmarks_500_to_50000_flags_completeFastWithoutError() {
        val tiers = listOf(500, 1_000, 5_000, 7_000, 10_000, 20_000, 50_000)
        for (size in tiers) {
            val oldList = ArrayList<UniversalFlag>(size)
            val newList = ArrayList<UniversalFlag>(size)
            val analyzedList = ArrayList<AnalyzedUniversalFlag>(size)

            for (i in 0 until size) {
                val uCode = (100_000 + i).toString()
                val uName = when (i % 5) {
                    0 -> "ig_android_reels_perf_$i"
                    1 -> "ig_android_stories_perf_$i"
                    2 -> "ig_android_direct_perf_$i"
                    3 -> "ig_android_feed_perf_$i"
                    else -> "ig_android_profile_perf_$i"
                }
                val s1 = SubFlag("${i * 2 + 1}", "sub_alpha_$i", uCode, uName, "Reels")
                val s2 = SubFlag("${i * 2 + 2}", "sub_beta_$i", uCode, uName, "Reels")

                if (i % 50 != 0) {
                    oldList.add(UniversalFlag(uCode, uName, listOf(s1), "Reels", "$uCode:$uName"))
                }
                if (i % 50 != 1) {
                    val subsForNew = if (i % 25 == 0) listOf(s1, s2) else listOf(s1)
                    newList.add(UniversalFlag(uCode, uName, subsForNew, "Reels", "$uCode:$uName"))
                }
                analyzedList.add(
                    AnalyzedUniversalFlag(
                        code = uCode,
                        rawKey = uCode,
                        name = uName,
                        category = "Reels",
                        isUnknown = false,
                        subFlags = listOf(
                            AnalyzedSubFlag(s1.code, s1.name, false, true, true, "${s1.code}: :true"),
                            AnalyzedSubFlag(s2.code, s2.name, false, false, false, "${s2.code}: :false")
                        )
                    )
                )
            }

            val startNs = System.nanoTime()
            val report = MappingCompareEngine.compare(oldList, newList, "old_$size.json", "new_$size.json")
            val doc = MappingChangelogEngine.generateChangelog(report, "Instagram", "")
            val txt = MappingChangelogEngine.formatAsTxt(doc)
            val json = MappingChangelogEngine.formatAsJson(doc)
            val html = MappingChangelogEngine.formatAsHtml(doc)
            val searchHits = FlagAnalysisSearchEngine.filterAndClassifyFlags(
                flags = analyzedList,
                query = "sub_beta_${size - 1}"
            )
            val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L

            assertTrue("TXT output non-empty for $size flags", txt.isNotEmpty())
            assertTrue("JSON output non-empty for $size flags", json.contains("\"summary\""))
            assertTrue("HTML output non-empty for $size flags", html.contains("</html>"))
            assertEquals("Expected exact single sub-flag match at scale $size", 1, searchHits.size)
            assertEquals(1, searchHits[0].flag.subFlags.size)
            assertTrue("Scale benchmark for $size flags took ${elapsedMs}ms", elapsedMs < 15_000L)
        }
    }
}
