package com.example

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.data.filemanager.ExternalFileIntentHandler
import com.example.data.filemanager.ExternalFileKind
import com.example.data.filemanager.FileManagerPermissionHelper
import com.example.data.filemanager.FileManagerStorageEngine
import com.example.data.filemanager.MetaToolsFileRouter
import com.example.data.jsonviewer.JsonViewerCapabilityCatalog
import com.example.data.jsonviewer.JsonViewerEngine
import com.example.model.FmCrossToolAction
import com.example.model.JsonSearchFilter
import com.example.model.JsonSearchScope
import com.example.ui.icons.SolarBoldIcons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FileManagerAndJsonViewerTest {

    private fun context(): Context = ApplicationProvider.getApplicationContext()

    @Test
    fun permissionHelper_reportsHonestStatusAndCreatesSettingsIntent() {
        val ctx = context()
        val status = FileManagerPermissionHelper.inspectStatus(ctx)
        assertNotNull(status.level)
        assertTrue(status.explanation.isNotBlank())
        assertTrue(status.policyNote.isNotBlank())
        val intent = FileManagerPermissionHelper.createAllFilesAccessIntent(ctx)
        assertNotNull(intent.action)
    }

    @Test
    fun storageEngine_trashAndRestorePreservesOriginalPathAndContent() {
        val ctx = context()
        val tempDir = File(ctx.cacheDir, "fm_test_restore_${System.nanoTime()}").apply { mkdirs() }
        try {
            val file = File(tempDir, "sample_backup.json").apply { writeText("""{"backup":true}""") }
            val originalPath = file.absolutePath
            val item = FileManagerStorageEngine.toFmItem(file)
            assertNull(item.childCount) // fast path skips eager child listing

            val trashResult = FileManagerStorageEngine.moveItemToTrash(ctx, item)
            assertTrue("Move to trash should succeed: ${trashResult.exceptionOrNull()}", trashResult.isSuccess)
            val trashed = trashResult.getOrThrow()
            assertTrue(trashed.exists())
            assertFalse(file.exists())

            val restoredResult = FileManagerStorageEngine.restoreFromTrash(ctx, trashed, originalPath)
            assertTrue("Restore should succeed: ${restoredResult.exceptionOrNull()}", restoredResult.isSuccess)
            val restored = restoredResult.getOrThrow()
            assertEquals(originalPath, restored.absolutePath)
            assertEquals("""{"backup":true}""", restored.readText())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun storageEngine_calculateFolderSizeCountsNestedFiles() {
        val ctx = context()
        val root = File(ctx.cacheDir, "fm_size_test_${System.nanoTime()}").apply { mkdirs() }
        try {
            val sub = File(root, "nested").apply { mkdirs() }
            File(root, "a.txt").writeText("12345")
            File(sub, "b.json").writeText("0123456789")
            val (count, bytes) = FileManagerStorageEngine.calculateFolderSize(root)
            assertEquals(2, count)
            assertEquals(15L, bytes)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun fileRouter_dispatchConsumeDefaultPreferenceAndReadText() {
        val ctx = context()
        MetaToolsFileRouter.clear()
        val temp = File(ctx.cacheDir, "router_test.json").apply { writeText("""{"ok":1}""") }
        try {
            val payload = MetaToolsFileRouter.dispatchExternalUri(
                action = FmCrossToolAction.JSON_VIEWER,
                uri = Uri.fromFile(temp),
                displayName = temp.name,
                mimeType = "application/json",
                filePath = temp.absolutePath
            )
            assertEquals(payload.requestId, MetaToolsFileRouter.pendingPayload.value?.requestId)
            val text = MetaToolsFileRouter.readTextSafe(ctx, payload).getOrThrow()
            assertEquals("""{"ok":1}""", text)

            assertNotNull(MetaToolsFileRouter.consume(payload.requestId))
            assertNull(MetaToolsFileRouter.consume(payload.requestId))

            MetaToolsFileRouter.setDefaultAction(ctx, ".json", FmCrossToolAction.JSON_VIEWER)
            assertEquals(FmCrossToolAction.JSON_VIEWER, MetaToolsFileRouter.getDefaultAction(ctx, "json"))
            MetaToolsFileRouter.setDefaultAction(ctx, "json", null)
            assertNull(MetaToolsFileRouter.getDefaultAction(ctx, "json"))
        } finally {
            MetaToolsFileRouter.clear()
            temp.delete()
        }
    }

    @Test
    fun externalFileIntentHandler_classifiesSupportedFormatsAndParsesIntents() {
        val ctx = context()
        assertEquals(ExternalFileKind.PDF, ExternalFileIntentHandler.classify("doc.pdf", "application/pdf"))
        assertEquals(ExternalFileKind.JSON, ExternalFileIntentHandler.classify("config.json", "application/json"))
        assertEquals(ExternalFileKind.BACKUP_JSON, ExternalFileIntentHandler.classify("Askxtylishh_backup.json", "application/json"))
        assertEquals(ExternalFileKind.IBACKUP, ExternalFileIntentHandler.classify("ig_settings.ibackup", "application/octet-stream"))
        assertEquals(ExternalFileKind.XML, ExternalFileIntentHandler.classify("AndroidManifest.xml", "text/xml"))
        assertEquals(ExternalFileKind.TEXT, ExternalFileIntentHandler.classify("notes.md", "text/markdown"))
        assertEquals(ExternalFileKind.ZIP, ExternalFileIntentHandler.classify("bundle.zip", "application/zip"))
        assertEquals(ExternalFileKind.UNKNOWN, ExternalFileIntentHandler.classify("mystery.bin", "application/octet-stream"))

        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse("file:///storage/emulated/0/Download/sample_backup.json"), "application/json")
        }
        val parsed = ExternalFileIntentHandler.parse(ctx, viewIntent, 42L)
        assertNotNull(parsed)
        assertEquals(ExternalFileKind.BACKUP_JSON, parsed!!.kind)
        assertTrue(parsed.suggestedTools.contains(FmCrossToolAction.JSON_VIEWER))

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/xml"
            putExtra(Intent.EXTRA_STREAM, Uri.parse("content://example.provider/rules.xml"))
        }
        val parsedSend = ExternalFileIntentHandler.parse(ctx, sendIntent, 43L)
        assertNotNull(parsedSend)
        assertEquals(ExternalFileKind.XML, parsedSend!!.kind)
    }

    @Test
    fun jsonViewerEngine_parseDiagnosticsDuplicatesAndBackupDetection() {
        val raw = """
            {
              "_qe_overrides_": { "flag": true },
              "backup": { "50769": [10, 20, "enabled"] },
              "dup": 1,
              "dup": 2
            }
        """.trimIndent()
        val parsed = JsonViewerEngine.parse(raw)
        assertTrue(parsed.isValid)
        assertNotNull(parsed.root)
        assertTrue(parsed.stats.hasQeOverrides)
        assertTrue(parsed.diagnostics.any { it.severity == "WARNING" && it.message.contains("dup") })

        val bad = JsonViewerEngine.parse("""{"a": [1, 2, }""")
        assertFalse(bad.isValid)
        assertTrue(bad.diagnostics.any { it.severity == "ERROR" && it.line >= 1 && it.column >= 1 })
    }

    @Test
    fun jsonViewerEngine_treeFlattenPathJumpSearchFormatAndExports() {
        val raw = """
            {
              "backup": {
                "50769": [
                  { "name": "ReelsHD", "enabled": true, "score": 99 }
                ]
              },
              "alpha": "hello"
            }
        """.trimIndent()
        val parsed = JsonViewerEngine.parse(raw)
        val root = parsed.root!!

        // Expand/collapse flattening
        val collapsed = JsonViewerEngine.flattenVisibleRows(root, emptySet(), emptySet(), null)
        assertEquals(1, collapsed.size)
        val expandedRoot = JsonViewerEngine.flattenVisibleRows(root, setOf(root.id), emptySet(), null)
        assertTrue(expandedRoot.size >= 3)

        // JSONPath jump
        val target = JsonViewerEngine.findNodeByPath(root, "backup.50769[0]")
        assertNotNull(target)
        assertTrue(target!!.children.any { it.key == "name" && it.primitiveValue == "ReelsHD" })

        // Advanced search
        val byKey = JsonViewerEngine.search(root, JsonSearchFilter(query = "50769", scope = JsonSearchScope.KEYS))
        assertEquals(1, byKey.size)
        val bools = JsonViewerEngine.search(root, JsonSearchFilter(booleanOnly = true))
        assertEquals(1, bools.size)
        val nums = JsonViewerEngine.search(root, JsonSearchFilter(numberOnly = true))
        assertEquals(1, nums.size)
        val regexHits = JsonViewerEngine.search(root, JsonSearchFilter(query = "Reels.*", useRegex = true))
        assertEquals(1, regexHits.size)

        // Format / sort / minify
        val sorted = JsonViewerEngine.format(raw, indentSpaces = 2, sortKeys = true).getOrThrow()
        assertTrue(sorted.indexOf("\"alpha\"") < sorted.indexOf("\"backup\""))
        val minified = JsonViewerEngine.format(raw, indentSpaces = 0).getOrThrow()
        assertFalse(minified.contains('\n'))

        // Schema, CSV, XML export
        val schema = JsonViewerEngine.toDraft07Schema(root, "BackupSchema")
        assertTrue(schema.contains("draft-07"))
        val csv = JsonViewerEngine.toCsv(target.parentArrayOrSelf(root))
        assertTrue(csv.contains("name") && csv.contains("ReelsHD"))
        val xml = JsonViewerEngine.toXml(root, "metatools")
        assertTrue(xml.contains("<metatools>") && xml.contains("<alpha>hello</alpha>"))
    }

    private fun com.example.model.JsonTreeNode.parentArrayOrSelf(root: com.example.model.JsonTreeNode): com.example.model.JsonTreeNode {
        return JsonViewerEngine.findNodeByPath(root, "backup.50769") ?: this
    }

    @Test
    fun jsonViewerCapabilityCatalog_hasAtLeast300UniqueEntries() {
        val all = JsonViewerCapabilityCatalog.all
        assertTrue("Expected >= 300 capabilities, got ${all.size}", all.size >= 300)
        assertEquals(all.size, all.map { it.id }.distinct().size)
        assertEquals(all.size, all.map { it.title }.distinct().size)
        assertTrue(JsonViewerCapabilityCatalog.domains.size >= 10)
    }

    @Test
    fun solarBoldIcons_vectorsAreNonNull() {
        val icons = listOf(
            SolarBoldIcons.ArrowLeft,
            SolarBoldIcons.FolderBold,
            SolarBoldIcons.FolderOpen,
            SolarBoldIcons.CodeBrackets,
            SolarBoldIcons.Archive,
            SolarBoldIcons.Trash,
            SolarBoldIcons.Restore,
            SolarBoldIcons.MoreDots,
            SolarBoldIcons.ShieldCheck,
            SolarBoldIcons.OpenExternal
        )
        assertTrue(icons.all { it.name.startsWith("SolarBold.") })
    }
}
