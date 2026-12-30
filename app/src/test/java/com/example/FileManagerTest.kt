package com.example

import com.example.data.filemanager.FileManagerCapabilityCatalog
import com.example.data.filemanager.FileManagerFormatIntelligence
import com.example.data.filemanager.FileManagerStorageEngine
import com.example.data.filemanager.FileManagerStore
import com.example.model.FmBatchRenameRule
import com.example.model.FmCapabilityStatus
import com.example.model.FmCategory
import com.example.model.FmCrossToolAction
import com.example.model.FmFolderMeta
import com.example.model.FmOrgRule
import com.example.model.FmPrefs
import com.example.model.FmSavedSearch
import com.example.model.FmSearchQuery
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FileManagerTest {

    @Test
    fun formatIntelligenceDetectsSignaturesMismatchesBackupsAndPathTraversal() {
        assertEquals("PDF Document", FileManagerFormatIntelligence.detectSignature(byteArrayOf(0x25, 0x50, 0x44, 0x46, 0x2D)))
        assertEquals("PNG Image", FileManagerFormatIntelligence.detectSignature(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)))
        assertEquals("JPEG Image", FileManagerFormatIntelligence.detectSignature(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())))
        assertEquals("ZIP / OOXML / APK Container", FileManagerFormatIntelligence.detectSignature(byteArrayOf(0x50, 0x4B, 0x03, 0x04)))
        assertEquals("ELF Binary (Executable)", FileManagerFormatIntelligence.detectSignature(byteArrayOf(0x7F, 0x45, 0x4C, 0x46)))

        val (risk, warn) = FileManagerFormatIntelligence.evaluateRiskAndMismatch("photo.jpg", "ELF Binary (Executable)")
        assertTrue(risk)
        assertNotNull(warn)

        val (safeRisk, safeWarn) = FileManagerFormatIntelligence.evaluateRiskAndMismatch("report.pdf", "PDF Document")
        assertFalse(safeRisk)
        assertNull(safeWarn)

        val (isBak, bakLabel, hasQe) = FileManagerFormatIntelligence.detectBackupMetadata("my_backup.json", """{"_qe_overrides_":{"a":1}}""")
        assertTrue(isBak)
        assertTrue(hasQe)
        assertNotNull(bakLabel)

        val pdfItem = FileManagerFormatIntelligence.categoryFor("doc.pdf")
        assertEquals(FmCategory.PDF, pdfItem)

        // Zip Slip / Path traversal blocking
        assertFalse(FileManagerFormatIntelligence.isSafeArchiveEntryName("../../evil.sh"))
        assertFalse(FileManagerFormatIntelligence.isSafeArchiveEntryName("/etc/passwd"))
        assertFalse(FileManagerFormatIntelligence.isSafeArchiveEntryName("C:\\Windows\\system32\\cmd.exe"))
        assertTrue(FileManagerFormatIntelligence.isSafeArchiveEntryName("docs/readme.txt"))

        val ctx = RuntimeEnvironment.getApplication()
        val base = File(ctx.cacheDir, "fm_safe_test").apply { mkdirs() }
        assertNull(FileManagerFormatIntelligence.resolveSafeChild(base, "../escape.txt"))
        assertNotNull(FileManagerFormatIntelligence.resolveSafeChild(base, "sub/ok.txt"))
    }

    @Test
    fun storageEngineHandlesZipSecurityDuplicatesChecksumsAndBatchRename() {
        val ctx = RuntimeEnvironment.getApplication()
        val tempRoot = File(ctx.cacheDir, "fm_engine_test_${System.nanoTime()}").apply { mkdirs() }

        val f1 = File(tempRoot, "alpha.txt")
        val f2 = File(tempRoot, "beta_copy.txt")
        val f3 = File(tempRoot, "same_name_diff_content.txt")
        FileManagerStorageEngine.writeBytesAtomic(f1, "Identical MetaTools payload!".toByteArray())
        FileManagerStorageEngine.writeBytesAtomic(f2, "Identical MetaTools payload!".toByteArray())
        FileManagerStorageEngine.writeBytesAtomic(f3, "Completely different content.".toByteArray())

        val items = listOf(f1, f2, f3).map { FileManagerStorageEngine.toFmItem(it) }

        // Checksums
        val sums1 = FileManagerStorageEngine.computeChecksums(ctx, items[0]).getOrThrow()
        val sums2 = FileManagerStorageEngine.computeChecksums(ctx, items[1]).getOrThrow()
        val sums3 = FileManagerStorageEngine.computeChecksums(ctx, items[2]).getOrThrow()
        assertEquals(sums1["SHA-256"], sums2["SHA-256"])
        assertNotEquals(sums1["SHA-256"], sums3["SHA-256"])

        // Duplicate analysis (must verify content hash, not name!)
        val analysis = FileManagerStorageEngine.analyzeFiles(ctx, items)
        assertEquals(1, analysis.duplicateGroups.size)
        assertEquals(2, analysis.duplicateGroups.first().files.size)

        // Create, inspect, verify & extract safe ZIP
        val zipFile = File(tempRoot, "bundle.zip")
        val created = FileManagerStorageEngine.createZipArchive(ctx, listOf(items[0], items[2]), zipFile)
        assertTrue(created.isSuccess)
        val zipItem = FileManagerStorageEngine.toFmItem(zipFile)
        val entries = FileManagerStorageEngine.inspectZipEntries(ctx, zipItem).getOrThrow()
        assertEquals(2, entries.size)
        assertTrue(FileManagerStorageEngine.verifyZipIntegrity(ctx, zipItem).isSuccess)
        val extractDir = File(tempRoot, "out")
        val extracted = FileManagerStorageEngine.extractZipSafely(ctx, zipItem, extractDir)
        assertEquals(2, extracted.getOrThrow())
        assertTrue(File(extractDir, "alpha.txt").exists())

        // Zip Slip malicious archive must be BLOCKED
        val evilZip = File(tempRoot, "evil.zip")
        ZipOutputStream(FileOutputStream(evilZip)).use { zos ->
            zos.putNextEntry(ZipEntry("../../escaped.txt"))
            zos.write("bad".toByteArray())
            zos.closeEntry()
        }
        val evilItem = FileManagerStorageEngine.toFmItem(evilZip)
        val evilExtract = FileManagerStorageEngine.extractZipSafely(ctx, evilItem, File(tempRoot, "evil_out"))
        assertTrue(evilExtract.isFailure)

        // Batch rename preview prevents collisions & preserves extension
        val rule = FmBatchRenameRule(prefix = "release_", addNumbering = true, startNumber = 1, padDigits = 2)
        val renamed = FileManagerStorageEngine.previewBatchRename(items, rule)
        assertEquals("release_alpha_01.txt", renamed[0].second)
        assertEquals("release_beta_copy_02.txt", renamed[1].second)

        // Organization plan preview
        val orgRule = FmOrgRule(name = "Text to Docs", matchExtension = "txt", targetSubfolderName = "Documents")
        val orgPlan = FileManagerStorageEngine.previewOrganizationPlan(items, listOf(orgRule))
        assertEquals(3, orgPlan.size)

        // Cross-tool action suggestions
        val pdfMock = items[0].copy(name = "guide.pdf", extension = "pdf", category = FmCategory.PDF)
        val actions = FileManagerFormatIntelligence.relevantCrossToolActions(pdfMock)
        assertTrue(FmCrossToolAction.PDF_READER in actions)
        assertTrue(FmCrossToolAction.PDF_COMPRESS in actions)

        tempRoot.deleteRecursively()
    }

    @Test
    fun storePersistsPrefsNotesSavedSearchesAndSaltedPinLock() {
        val ctx = RuntimeEnvironment.getApplication()
        val store = FileManagerStore(ctx)
        val salt = store.generateSaltHex()
        val hash = store.hashPinWithSalt("4829", salt)
        assertNotEquals("4829", hash)

        val prefs = FmPrefs(lockEnabled = true, lockPinSalt = salt, lockPinHash = hash, showHiddenFiles = true, gridColumns = 4)
        store.savePrefs(prefs)
        val loaded = store.loadPrefs()
        assertTrue(loaded.lockEnabled)
        assertTrue(loaded.showHiddenFiles)
        assertEquals(4, loaded.gridColumns)
        assertTrue(store.verifyPin(loaded, "4829"))
        assertFalse(store.verifyPin(loaded, "0000"))

        store.saveFolderMeta(mapOf("/demo" to FmFolderMeta("/demo", note = "Keep backup", versionLabel = "v3.55")))
        assertEquals("Keep backup", store.loadFolderMetaMap()["/demo"]?.note)

        store.saveSavedSearches(listOf(FmSavedSearch(name = "PDFs", query = FmSearchQuery(extensionFilter = "pdf"))))
        assertEquals("pdf", store.loadSavedSearches().first().query.extensionFilter)
    }

    @Test
    fun capabilityCatalogHasOver5000UniqueEntriesAcross20Domains() {
        assertTrue("Expected >= 5,000 capabilities, got ${FileManagerCapabilityCatalog.totalCapabilityCount}", FileManagerCapabilityCatalog.totalCapabilityCount >= 5000)
        assertEquals(20, FileManagerCapabilityCatalog.domainSummaries.size)
        val sample = FileManagerCapabilityCatalog.searchCapabilities(query = "zip", limit = 100)
        assertTrue(sample.isNotEmpty())
        assertEquals(sample.size, sample.map { it.id }.toSet().size)
        val safOnly = FileManagerCapabilityCatalog.searchCapabilities(statusFilter = FmCapabilityStatus.SAF_GATED, limit = 50)
        assertTrue(safOnly.isNotEmpty())
    }
}
