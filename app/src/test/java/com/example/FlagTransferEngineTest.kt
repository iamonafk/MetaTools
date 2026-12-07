package com.example

import android.app.Application
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.example.data.FlagTransferEngine
import com.example.data.FlagTransferParserEngine
import com.example.data.TransferSearchIndex
import com.example.model.ConflictResolutionAction
import com.example.model.SubFlag
import com.example.model.TransferFileFormat
import com.example.model.TransferFilterType
import com.example.model.TransferSortOption
import com.example.model.UniversalFlag
import com.example.viewmodel.FlagTransferViewModel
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
class FlagTransferEngineTest {

    private fun sampleDb(): List<UniversalFlag> = listOf(
        UniversalFlag(
            code = "130058",
            name = "ig_loot_android",
            category = "Direct",
            originalEntry = "130058:ig_loot_android:0:is_enabled:1:profile_toolbar_entrypoint_enabled",
            subFlags = listOf(
                SubFlag("0", "is_enabled", "130058", "ig_loot_android", "Direct"),
                SubFlag("1", "profile_toolbar_entrypoint_enabled", "130058", "ig_loot_android", "Direct")
            )
        ),
        UniversalFlag(
            code = "142330",
            name = "ig4a_maa_server_driven_headers",
            category = "Infra",
            originalEntry = "142330:ig4a_maa_server_driven_headers:0:is_killswitched",
            subFlags = listOf(
                SubFlag("0", "is_killswitched", "142330", "ig4a_maa_server_driven_headers", "Infra")
            )
        )
    )

    @Test
    fun `parse large 12000-flag mapping array and preserve unknown codes without inventing names`() {
        val sb = StringBuilder("[")
        for (i in 1..12000) {
            if (i > 1) sb.append(',')
            when (i) {
                1 -> sb.append("\"130058::0::1:\"")
                2 -> sb.append("\"999999:\"")
                else -> sb.append("\"${200000 + i}:ig_sample_flag_$i:0:sub_a:1:sub_b\"")
            }
        }
        sb.append("]")

        val parsed = FlagTransferParserEngine.parseJsonString(
            rawJson = sb.toString(),
            fileName = "large_12k.json",
            mappingFlags = sampleDb()
        ).getOrThrow()

        assertEquals(12000, parsed.flags.size)
        assertEquals(TransferFileFormat.MAPPING_ARRAY, parsed.metadata.format)

        // Flag 1 resolved from mapping DB
        assertEquals("ig_loot_android", parsed.flags[0].name)
        assertFalse(parsed.flags[0].isUnknown)
        assertEquals("is_enabled", parsed.flags[0].subFlags[0].name)

        // Flag 2 unmapped -> marked Unknown with original code preserved
        assertEquals("999999", parsed.flags[1].code)
        assertTrue(parsed.flags[1].isUnknown)
        assertTrue(parsed.flags[1].name.contains("Unknown"))
    }

    @Test
    fun `selecting only Flag 1 and Flag 3 out of 32 transfers only those 2 flags`() {
        val entries = (1..32).joinToString(",") { i -> "\"${1000 + i}:ig_flag_$i:0:sub_$i\"" }
        val fileA = FlagTransferParserEngine.parseJsonString("[$entries]", "file_a.json", emptyList()).getOrThrow()
        val selectedOnly = listOf(fileA.flags[0], fileA.flags[2]) // Flag 1 and Flag 3

        val pending = FlagTransferEngine.analyzePendingTransfer(
            title = "2 universal flags selected",
            candidates = selectedOnly,
            destinationFlags = emptyList()
        )
        val result = FlagTransferEngine.executeTransfer(
            currentDestination = emptyList(),
            nonConflicting = pending.nonConflictingFlags,
            resolvedConflicts = pending.conflicts
        )

        assertEquals(2, result.copiedCount)
        assertEquals(2, result.updatedDestination.size)
        assertEquals("ig_flag_1", result.updatedDestination[0].name)
        assertEquals("ig_flag_3", result.updatedDestination[1].name)
    }

    @Test
    fun `selecting individual subflags copies only those subflags into destination parent`() {
        val jsonA = """["130058:ig_loot_android:0:is_enabled:1:profile_toolbar_entrypoint_enabled:3:canvas_item_scale_enabled"]"""
        val fileA = FlagTransferParserEngine.parseJsonString(jsonA, "a.json", emptyList()).getOrThrow()
        val parent = fileA.flags[0]
        val secondSubOnly = setOf(parent.subFlags[1].id)

        val pending = FlagTransferEngine.analyzePendingTransfer(
            title = "Transfer 1 subflag",
            candidates = listOf(parent),
            destinationFlags = emptyList(),
            selectedSubFlagIdsByParentId = mapOf(parent.id to secondSubOnly)
        )
        val res = FlagTransferEngine.executeTransfer(emptyList(), pending.nonConflictingFlags, pending.conflicts)

        assertEquals(1, res.updatedDestination.size)
        assertEquals(1, res.updatedDestination[0].subFlags.size)
        assertEquals("profile_toolbar_entrypoint_enabled", res.updatedDestination[0].subFlags[0].name)
    }

    @Test
    fun `conflict detection detects duplicate universal flags and merges subflags safely`() {
        val a = FlagTransferParserEngine.parseJsonString(
            """["130058:ig_loot_android:0:is_enabled:1:new_subflag"]""",
            "a.json",
            emptyList()
        ).getOrThrow().flags
        val b = FlagTransferParserEngine.parseJsonString(
            """["130058:ig_loot_android:0:is_enabled:2:existing_only_sub"]""",
            "b.json",
            emptyList()
        ).getOrThrow().flags

        val pending = FlagTransferEngine.analyzePendingTransfer(
            title = "Merge test",
            candidates = a,
            destinationFlags = b,
            defaultAction = ConflictResolutionAction.MERGE_SUBFLAGS
        )

        assertEquals(0, pending.nonConflictingFlags.size)
        assertEquals(1, pending.conflicts.size)

        val exec = FlagTransferEngine.executeTransfer(b, pending.nonConflictingFlags, pending.conflicts)
        assertEquals(1, exec.updatedDestination.size)
        assertEquals(3, exec.updatedDestination[0].subFlags.size)
    }

    @Test
    fun `json overrides format preserves qe overrides and raw values`() {
        val input = """{
            "69718:": ["4: : true", "1: : true"],
            "_qe_overrides_": []
        }"""
        val parsed = FlagTransferParserEngine.parseJsonString(input, "backup.json", sampleDb()).getOrThrow()
        assertEquals(TransferFileFormat.JSON_OVERRIDES, parsed.metadata.format)
        assertEquals(1, parsed.flags.size)
        assertEquals("69718", parsed.flags[0].code)

        val serialized = FlagTransferParserEngine.serializeToJsonString(parsed.flags, parsed.metadata)
        assertTrue(serialized.contains("\"_qe_overrides_\""))
        assertTrue(serialized.contains("\"4: : true\""))
    }

    @Test
    fun `indexed search matches multiple keywords and number tokens accurately`() {
        val json = """[
            "130058:ig_loot_android:0:is_enabled",
            "142330:ig4a_maa_server_driven_headers:0:is_killswitched"
        ]"""
        val flags = FlagTransferParserEngine.parseJsonString(json, "test.json", emptyList()).getOrThrow().flags
        val index = TransferSearchIndex(flags)

        val byMultiKeyword = index.query(
            rawQuery = "headers server",
            filterType = TransferFilterType.ALL,
            categoryFilter = "All Categories",
            sortOption = TransferSortOption.FLAG_NUMBER,
            selectedIds = emptySet(),
            fileBCodes = emptySet(),
            fileBNames = emptySet(),
            duplicateSignatures = emptySet()
        )
        assertEquals(1, byMultiKeyword.size)
        assertEquals("142330", byMultiKeyword[0].code)
    }

    @Test
    fun `instantiate FlagTransferViewModel cleanly via AndroidViewModelFactory`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = ViewModelProvider.AndroidViewModelFactory.getInstance(app)
            .create(FlagTransferViewModel::class.java)
        assertNotNull(vm)
    }

    @Test
    fun `parent-child checkbox sync and subflag ON-OFF switches preserve non-boolean values`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = FlagTransferViewModel(app)
        val overridesJson = """
        {
          "130058:": [
            "0: : true",
            "1: : false",
            "2: : 10",
            "3: : control"
          ],
          "_qe_overrides_": []
        }
        """.trimIndent()
        val parsedA = FlagTransferParserEngine.parseJsonString(overridesJson, "overrides_a.json", sampleDb()).getOrThrow()
        val parsedB = FlagTransferParserEngine.parseJsonString("""{"130058:": ["0: : false"]}""", "overrides_b.json", sampleDb()).getOrThrow()

        val setMethod = FlagTransferViewModel::class.java.getDeclaredMethod(
            "setFlagsForSide",
            com.example.model.TransferFileSide::class.java,
            List::class.java
        ).apply { isAccessible = true }
        setMethod.invoke(vm, com.example.model.TransferFileSide.FILE_A, parsedA.flags)
        setMethod.invoke(vm, com.example.model.TransferFileSide.FILE_B, parsedB.flags)

        val parentA = vm.fileAFlags.value.first()
        val sub0A = parentA.subFlags[0]
        val sub1A = parentA.subFlags[1]
        val nonBoolSub = parentA.subFlags[2]

        // Selecting a single child subflag automatically selects the parent in File A
        vm.toggleSubFlagSelection(parentA.id, sub1A.id)
        assertTrue(vm.selectedFlagIds.value.contains(parentA.id))
        assertEquals(setOf(sub1A.id), vm.selectedSubFlagIdsByParent.value[parentA.id])

        // Toggling off the only selected child subflag deselects the parent automatically
        vm.toggleSubFlagSelection(parentA.id, sub1A.id)
        assertFalse(vm.selectedFlagIds.value.contains(parentA.id))
        assertFalse(vm.selectedSubFlagIdsByParent.value.containsKey(parentA.id))

        // Toggling parent selects ALL subflags; toggling again deselects parent & children
        vm.toggleFlagSelection(parentA.id)
        assertEquals(4, vm.selectedSubFlagIdsByParent.value[parentA.id]?.size)
        vm.toggleFlagSelection(parentA.id)
        assertFalse(vm.selectedFlagIds.value.contains(parentA.id))

        // Same parent-child synchronization in File B independently
        val parentB = vm.fileBFlags.value.first()
        val sub0B = parentB.subFlags.first()
        vm.toggleFileBSubFlagSelection(parentB.id, sub0B.id)
        assertTrue(vm.selectedFileBIds.value.contains(parentB.id))
        vm.toggleFileBSelection(parentB.id)
        assertFalse(vm.selectedFileBIds.value.contains(parentB.id))

        // Subflag ON/OFF switch updates boolean subflags & leaves non-boolean subflag untouched
        assertFalse(nonBoolSub.isBooleanValue)
        vm.setSubFlagEnabled(com.example.model.TransferFileSide.FILE_A, parentA.id, sub1A.id, true)
        vm.setSubFlagEnabled(com.example.model.TransferFileSide.FILE_A, parentA.id, nonBoolSub.id, true)
        val updatedParentA = vm.fileAFlags.value.first()
        val updatedSub1A = updatedParentA.subFlags.first { it.id == sub1A.id }
        val updatedNonBool = updatedParentA.subFlags.first { it.id == nonBoolSub.id }
        assertTrue(updatedSub1A.isEnabled)
        assertEquals(": : true", updatedSub1A.rawValueSuffix?.trim())
        assertEquals(": : 10", updatedNonBool.rawValueSuffix?.trim())
        assertTrue(updatedParentA.subFlags.first { it.id == sub0A.id }.isBooleanValue)
    }
}

