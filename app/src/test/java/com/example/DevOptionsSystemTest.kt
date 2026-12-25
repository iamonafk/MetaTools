package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.devoptions.DevOptionsDiagnosticsEngine
import com.example.data.devoptions.DevOptionsRegistry
import com.example.data.devoptions.DevOptionsSearchEngine
import com.example.data.devoptions.DevOptionsStorage
import com.example.data.devoptions.DevOptionsToolsEngine
import com.example.model.DevOptionsConfigFile
import com.example.model.DevSettingFilter
import com.example.viewmodel.DevOptionsViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DevOptionsSystemTest {

    private lateinit var app: Application
    private lateinit var context: Context

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        context = app
        DevOptionsStorage.rootDir(context).deleteRecursively()
    }

    @Test
    fun versionMatches34276() {
        assertEquals("3.42.76", DevOptionsConfigFile.APP_VERSION)
        assertEquals("3.42.76", BuildConfig.VERSION_NAME)
        assertEquals(34276, BuildConfig.VERSION_CODE)
    }

    @Test
    fun catalogHasOver2000UniqueSettingsAndZeroDuplicates() {
        val core = DevOptionsRegistry.coreCount
        val ext = DevOptionsRegistry.extendedCount
        val total = DevOptionsRegistry.totalSettings()
        val cats = DevOptionsRegistry.totalCategories()
        val dups = DevOptionsRegistry.duplicateIdsDetected()

        assertTrue("Expected core >= 1000, got $core", core >= 1000)
        assertTrue("Expected extended >= 1000, got $ext", ext >= 1000)
        assertTrue("Expected total >= 2000, got $total", total >= 2000)
        assertTrue("Expected categories >= 100, got $cats", cats >= 100)
        assertTrue("Duplicate setting IDs found: $dups", dups.isEmpty())
    }

    @Test
    fun allDependencyParentReferencesResolveCleanly() {
        val broken = DevOptionsRegistry.settings.filter {
            it.dependsOnId != null && DevOptionsRegistry.getSetting(it.dependsOnId) == null
        }
        assertTrue("Broken dependsOnId entries: ${broken.map { it.id to it.dependsOnId }}", broken.isEmpty())
    }

    @Test
    fun invertedSearchEngineMatchesIdTitleAliasAndFilters() {
        DevOptionsSearchEngine.rebuildIndex()
        val byKeyword = DevOptionsSearchEngine.search(
            "long press", DevSettingFilter.ALL, null,
            emptyMap(), emptySet(), emptySet(), emptyList()
        )
        assertTrue("Expected matches for 'long press'", byKeyword.totalMatches > 0)
        assertTrue(byKeyword.executionTimeMicros >= 0L)

        val byId = DevOptionsSearchEngine.search(
            "gestures.long_press_ms", DevSettingFilter.ALL, null,
            emptyMap(), emptySet(), emptySet(), emptyList()
        )
        assertTrue(byId.items.any { it.id == "gestures.long_press_ms" })

        val modifiedValues = mapOf("gestures.long_press_ms" to "900")
        val modOnly = DevOptionsSearchEngine.search(
            "", DevSettingFilter.MODIFIED, null,
            modifiedValues, setOf("gestures.long_press_ms"), emptySet(), listOf("gestures.long_press_ms")
        )
        assertEquals(1, modOnly.totalMatches)
        assertEquals("gestures.long_press_ms", modOnly.items.first().id)

        val favOnly = DevOptionsSearchEngine.search(
            "", DevSettingFilter.FAVORITES, null,
            modifiedValues, setOf("gestures.long_press_ms"), emptySet(), emptyList()
        )
        assertEquals(1, favOnly.totalMatches)
    }

    @Test
    fun storageIsIsolatedWithChecksumMigrationAndRecovery() {
        val devDir = DevOptionsStorage.rootDir(context)
        assertEquals("developer_options", devDir.name)
        assertEquals(context.filesDir, devDir.parentFile)

        // Create a sentinel user backup file and verify recovery never touches it
        val userBackup = File(context.filesDir, "user_backup_sentinel.json")
        userBackup.writeText("""{"keep":true}""")

        val cfg = DevOptionsConfigFile(values = mapOf("gestures.long_press_ms" to "850"), favorites = setOf("general.toast_on_change"))
        DevOptionsStorage.saveConfig(context, cfg)
        val (loaded, notice) = DevOptionsStorage.loadConfig(context)
        assertEquals("850", loaded.values["gestures.long_press_ms"])
        assertTrue(loaded.favorites.contains("general.toast_on_change"))
        assertTrue(notice == null)

        // Test v1 -> v2 migration
        val v1Json = """{"schemaVersion":1,"values":{"dev.log_level":"DEBUG","dev.experimental":"true"}}"""
        val preview = DevOptionsStorage.previewMigration(v1Json)
        assertEquals(2, preview.migratedKeys.size)
        val migrated = DevOptionsStorage.migrateConfig(DevOptionsStorage.parseConfigJson(v1Json))
        assertEquals("DEBUG", migrated.values["logging.level"])
        assertEquals("true", migrated.values["general.experimental_mode"])

        // Test corrupt config recovery
        File(devDir, "config.json").writeText("{not valid json!!!")
        val (recovered, recNotice) = DevOptionsStorage.loadConfig(context)
        assertEquals(DevOptionsConfigFile.CURRENT_SCHEMA_VERSION, recovered.schemaVersion)
        assertTrue("Expected recovery notice, got: $recNotice", recNotice != null)
        assertTrue("User backup file must remain untouched", userBackup.exists())
        userBackup.delete()
    }

    @Test
    fun consoleCommandsAndJsonPlaygroundWork() {
        var cfg = DevOptionsConfigFile()
        val (helpOut, helpErr) = DevOptionsToolsEngine.executeConsoleCommand(
            context, "help", cfg, { _, _ -> true }, { true }, { 0L }, {}, {}, emptyList()
        )
        assertFalse(helpErr)
        assertTrue(helpOut.contains("status"))

        val (setOut, setErr) = DevOptionsToolsEngine.executeConsoleCommand(
            context, "set gestures.long_press_ms 950", cfg,
            onSetValue = { id, v -> cfg = cfg.copy(values = cfg.values + (id to v)); true },
            onResetValue = { true }, onClearCache = { 0L }, onToggleSafeMode = {}, onClearConsole = {}, recentLogs = emptyList()
        )
        assertFalse(setErr)
        assertTrue(setOut.contains("950"))
        assertEquals("950", cfg.values["gestures.long_press_ms"])

        val fmt = DevOptionsToolsEngine.formatJson("""{"a":1,"b":{"c":[10,20]}}""")
        assertTrue(fmt.ok)
        val min = DevOptionsToolsEngine.minifyJson(fmt.output)
        assertTrue(min.ok && min.output.length < fmt.output.length)
        val found = DevOptionsToolsEngine.lookupJsonPath(fmt.output, "$.b.c[1]")
        assertTrue(found.ok && found.output == "20")
        val tree = DevOptionsToolsEngine.buildJsonTreeSummary(fmt.output)
        assertTrue(tree.ok && tree.output.contains("▸ b"))
        val diff = DevOptionsToolsEngine.compareJsonKeys("""{"a":1,"b":2}""", """{"a":1,"b":3,"c":4}""")
        assertTrue(diff.ok && diff.output.contains("~ b") && diff.output.contains("+ c"))
    }

    @Test
    fun privacyRedactionAndWcagContrastAreAccurate() {
        val sample = "Contact dev@example.com path /data/user/0/com.example/files/a.json Bearer mySecretToken99 ip 192.168.1.42"
        val (redacted, hits) = DevOptionsDiagnosticsEngine.redactText(sample)
        assertTrue("Expected >= 4 redactions, got $hits", hits >= 4)
        assertFalse(redacted.contains("dev@example.com"))
        assertFalse(redacted.contains("mySecretToken99"))
        assertFalse(redacted.contains("192.168.1.42"))

        val ratio = DevOptionsDiagnosticsEngine.contrastRatio(0xFFFFFFFFL, 0xFF000000L)
        assertTrue("Expected ~21.0, got $ratio", ratio in 20.9..21.1)
    }

    @Test
    fun automatedSelfTestSuitePassesAllChecks() {
        val suite = DevOptionsToolsEngine.runAutomatedTestSuite(context, DevOptionsConfigFile())
        assertEquals("Self-test failures: ${suite.items.filterNot { it.passed }}", 0, suite.failed)
        assertEquals(10, suite.passed)
    }

    @Test
    fun viewModelPinLockUsesSha256HashAndUndoRedoWorks() {
        val vm = DevOptionsViewModel(app)
        vm.configurePin("4276")
        val hash = vm.config.value.accessLockPinHash
        assertEquals(64, hash.length)
        assertNotEquals("4276", hash)

        vm.lockNow()
        assertFalse(vm.isUnlocked.value)
        assertFalse(vm.unlockWithPin("0000"))
        assertTrue(vm.unlockWithPin("4276"))
        assertTrue(vm.isUnlocked.value)

        // Undo / redo & granular reset
        vm.setValue("gestures.long_press_ms", "1100")
        assertEquals(1100, vm.longPressDurationMs())
        assertTrue(vm.canUndo.value)
        vm.undo()
        assertEquals(650, vm.longPressDurationMs())
        assertTrue(vm.canRedo.value)
        vm.redo()
        assertEquals(1100, vm.longPressDurationMs())
        vm.resetCategory("gestures")
        assertEquals(650, vm.longPressDurationMs())
    }
}
