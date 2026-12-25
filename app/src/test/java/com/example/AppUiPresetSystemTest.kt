package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.theme.AppUiPresetController
import com.example.data.theme.AppUiPresetStorage
import com.example.data.theme.ThemePresetCatalog
import com.example.model.AppUiPreset
import com.example.model.AppUiPresetSpec
import com.example.model.MetaBrandPalettes
import com.example.ui.theme.applyAppUiPresetOverlay
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.math.pow

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppUiPresetSystemTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        AppUiPresetController.resetForTest()
        val presetFile = File(context.filesDir, "app_ui_preset.json")
        if (presetFile.exists()) presetFile.delete()
    }

    @After
    fun tearDown() {
        AppUiPresetController.resetForTest()
    }

    @Test
    fun defaultPresetIsInbuiltDefaultUi() {
        assertEquals(AppUiPreset.DEFAULT, AppUiPresetController.activePreset.value)
        assertEquals(1, AppUiPreset.DEFAULT.number)
        assertEquals(2, AppUiPreset.FLOATING.number)
        assertEquals(3, AppUiPreset.NON_FLOATING.number)
    }

    @Test
    fun switchingPresetsUpdatesLiveStateWithoutTouchingUserFiles() {
        val sentinelFile = File(context.filesDir, "user_backup_sentinel.json")
        val originalContent = """{"universal_flag_1":{"enabled":true}}"""
        sentinelFile.writeText(originalContent)

        AppUiPresetController.selectPresetSync(AppUiPreset.FLOATING, context)
        assertEquals(AppUiPreset.FLOATING, AppUiPresetController.activePreset.value)

        AppUiPresetController.selectPresetSync(AppUiPreset.NON_FLOATING, context)
        assertEquals(AppUiPreset.NON_FLOATING, AppUiPresetController.activePreset.value)

        AppUiPresetController.selectPresetSync(AppUiPreset.DEFAULT, context)
        assertEquals(AppUiPreset.DEFAULT, AppUiPresetController.activePreset.value)

        assertTrue(sentinelFile.exists())
        assertEquals(originalContent, sentinelFile.readText())
        sentinelFile.delete()
    }

    @Test
    fun persistenceRoundTripAndCorruptFallbackWorkCleanly() {
        AppUiPresetStorage.savePreset(context, AppUiPreset.FLOATING)
        assertEquals(AppUiPreset.FLOATING, AppUiPresetStorage.loadPreset(context))

        AppUiPresetStorage.savePreset(context, AppUiPreset.NON_FLOATING)
        assertEquals(AppUiPreset.NON_FLOATING, AppUiPresetStorage.loadPreset(context))

        // Corrupt JSON must fall back safely to Preset 1 (DEFAULT)
        val presetFile = File(context.filesDir, "app_ui_preset.json")
        presetFile.writeText("{not-valid-json")
        assertEquals(AppUiPreset.DEFAULT, AppUiPresetStorage.loadPreset(context))
    }

    @Test
    fun floatingPresetSpecEnablesAllFloatingCapabilities() {
        val spec = AppUiPresetSpec.forPreset(AppUiPreset.FLOATING)
        assertTrue(spec.isFloating)
        assertTrue(spec.usesPurpleIndigoBrand)
        assertTrue(spec.floatingBottomNav)
        assertTrue(spec.floatingTopHeader)
        assertTrue(spec.floatingSearchBar)
        assertTrue(spec.floatingToolbars)
        assertTrue(spec.showFabMenus)
        assertTrue(spec.cardElevationDp > 0f)
        assertTrue(spec.barElevationDp > 0f)
        assertTrue(spec.fabElevationDp > 0f)
        assertTrue(spec.bottomContentExtraPaddingDp > 0f)
    }

    @Test
    fun nonFloatingPresetSpecStrictlyDisablesEveryFloatingFeature() {
        val spec = AppUiPresetSpec.forPreset(AppUiPreset.NON_FLOATING)
        assertFalse(spec.isFloating)
        assertTrue(spec.usesPurpleIndigoBrand)
        assertFalse(spec.floatingBottomNav)
        assertFalse(spec.floatingTopHeader)
        assertFalse(spec.floatingSearchBar)
        assertFalse(spec.floatingToolbars)
        assertFalse(spec.showFabMenus)
        assertEquals(0f, spec.cardElevationDp, 0.001f)
        assertEquals(0f, spec.barElevationDp, 0.001f)
        assertEquals(0f, spec.fabElevationDp, 0.001f)
        assertEquals(0f, spec.bottomContentExtraPaddingDp, 0.001f)
    }

    @Test
    fun overlayLeavesPreset1UntouchedAndAppliesPurpleIndigoWithWcagContrast() {
        val baseDark = ThemePresetCatalog.defaultBlackAndWhiteTheme()
        val preset1Result = applyAppUiPresetOverlay(baseDark, AppUiPreset.DEFAULT)
        assertEquals(baseDark, preset1Result)

        // Preset 2 AMOLED Dark
        val p2Dark = applyAppUiPresetOverlay(baseDark, AppUiPreset.FLOATING)
        assertEquals(MetaBrandPalettes.DARK_PURPLE_ACCENT, p2Dark.colors.accentColor)
        assertEquals(MetaBrandPalettes.DARK_INDIGO_SECONDARY, p2Dark.colors.secondaryColor)
        assertFalse(p2Dark.accessibility.disableDecorativeShadows)
        assertTrue(contrastRatio(p2Dark.colors.primaryTextColor, p2Dark.colors.backgroundColor) >= 4.5)
        assertTrue(contrastRatio(p2Dark.colors.primaryTextColor, p2Dark.colors.cardColor) >= 4.5)

        // Preset 3 AMOLED Dark — strictly zero shadows
        val p3Dark = applyAppUiPresetOverlay(baseDark, AppUiPreset.NON_FLOATING)
        assertEquals(MetaBrandPalettes.DARK_PURPLE_ACCENT, p3Dark.colors.accentColor)
        assertEquals(MetaBrandPalettes.DARK_INDIGO_SECONDARY, p3Dark.colors.secondaryColor)
        assertTrue(p3Dark.accessibility.disableDecorativeShadows)
        assertEquals(0f, p3Dark.cards.elevationDp, 0.001f)
        assertEquals(0f, p3Dark.appBar.elevationDp, 0.001f)
        assertEquals(0f, p3Dark.bottomNav.elevationDp, 0.001f)
        assertEquals(0f, p3Dark.dialogs.elevationDp, 0.001f)
        assertTrue(contrastRatio(p3Dark.colors.primaryTextColor, p3Dark.colors.backgroundColor) >= 4.5)
        assertTrue(contrastRatio(p3Dark.colors.primaryTextColor, p3Dark.colors.cardColor) >= 4.5)

        // Preset 2 & 3 Material Light
        val baseLight = baseDark.copy(isLightTheme = true)
        val p2Light = applyAppUiPresetOverlay(baseLight, AppUiPreset.FLOATING)
        assertEquals(MetaBrandPalettes.LIGHT_PURPLE_ACCENT, p2Light.colors.accentColor)
        assertEquals(MetaBrandPalettes.LIGHT_INDIGO_SECONDARY, p2Light.colors.secondaryColor)
        assertTrue(contrastRatio(p2Light.colors.primaryTextColor, p2Light.colors.backgroundColor) >= 4.5)
        assertTrue(contrastRatio(p2Light.colors.primaryTextColor, p2Light.colors.cardColor) >= 4.5)

        val p3Light = applyAppUiPresetOverlay(baseLight, AppUiPreset.NON_FLOATING)
        assertTrue(p3Light.accessibility.disableDecorativeShadows)
        assertEquals(0f, p3Light.cards.elevationDp, 0.001f)
        assertTrue(contrastRatio(p3Light.colors.primaryTextColor, p3Light.colors.backgroundColor) >= 4.5)
        assertTrue(contrastRatio(p3Light.colors.primaryTextColor, p3Light.colors.cardColor) >= 4.5)
    }

    private fun contrastRatio(fgArgb: Long, bgArgb: Long): Double {
        val l1 = relativeLuminance(fgArgb)
        val l2 = relativeLuminance(bgArgb)
        val lighter = maxOf(l1, l2)
        val darker = minOf(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun relativeLuminance(argb: Long): Double {
        fun channel(shift: Int): Double {
            val c = ((argb shr shift) and 0xFFL) / 255.0
            return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
    }
}
