package com.example

import android.content.Context
import androidx.compose.ui.text.font.FontFamily
import androidx.test.core.app.ApplicationProvider
import com.example.data.theme.*
import com.example.model.*
import com.example.ui.theme.resolveMetaTheme
import com.example.viewmodel.ThemeEngineController
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ThemeSystemEngineTest {

    @Test
    fun defaultBlackAndWhiteThemeHasExactAmoledPalette() {
        val def = ThemePresetCatalog.defaultBlackAndWhiteTheme()
        assertEquals(ThemePresetId.DEFAULT_BLACK_WHITE, def.presetId)
        assertFalse(def.isLightTheme)
        assertEquals(0xFF000000L, def.colors.backgroundColor)
        assertEquals(0xFF121212L, def.colors.cardColor)
        assertEquals(0xFFFFFFFFL, def.colors.primaryTextColor)
        assertEquals(0xFFA8A8A8L, def.colors.secondaryTextColor)
        assertEquals(0xFF262626L, def.colors.borderColor)
        assertEquals(0xFF00E676L, def.colors.accentColor)
    }

    @Test
    fun all25PresetsAnd500FeaturesAreRegisteredAndSearchable() {
        assertEquals(25, ThemePresetCatalog.allPresets.size)
        assertEquals(20, ThemeCategoryId.entries.size)
        assertEquals(500, ThemeFeatureRegistry.allFeatures.size)

        val blurMatches = ThemeFeatureRegistry.searchFeatures("blur")
        assertTrue(blurMatches.isNotEmpty())
        assertTrue(ThemeCategoryId.BACKGROUND in ThemeFeatureRegistry.matchingCategories("blur"))
    }

    @Test
    fun jsonExportAndImportRoundTripPreservesAllSectionsAndRejectsCorruptInput() {
        val base = ThemePresetCatalog.buildPresetConfig(ThemePresetId.CYBER_PURPLE).copy(
            background = BackgroundConfig(
                globalPhoto = PhotoTransformConfig(
                    internalFilePath = "/tmp/sample.jpg",
                    sourceDisplayName = "sample.jpg",
                    rotationDegrees = 90,
                    blurEnabled = true,
                    blurIntensity = 12f,
                    zoom = 1.6f
                ),
                gradientType = GradientType.TWO_COLOR
            ),
            screenOverrides = mapOf(
                AppScreenTarget.HOME to ScreenThemeOverride(
                    enabled = true,
                    cardRadiusOverrideDp = 22,
                    fontScaleOverride = 1.15f
                )
            ),
            schedule = ThemeScheduleConfig(
                scheduledAutoSwitchEnabled = true,
                dayStartHour = 6,
                nightStartHour = 20
            )
        )

        val exported = ThemeStorageRepository.exportThemeJson(base)
        val parsed = ThemeStorageRepository.importThemeJson(exported, strictValidation = true)
        assertTrue(parsed.isSuccess)
        val restored = parsed.getOrThrow()

        assertEquals(ThemePresetId.CYBER_PURPLE, restored.presetId)
        assertEquals(90, restored.background.globalPhoto.rotationDegrees)
        assertTrue(restored.background.globalPhoto.blurEnabled)
        assertEquals(1.6f, restored.background.globalPhoto.zoom, 0.01f)
        assertEquals(22, restored.screenOverrides[AppScreenTarget.HOME]?.cardRadiusOverrideDp)
        assertTrue(restored.schedule.scheduledAutoSwitchEnabled)

        val invalid = ThemeStorageRepository.importThemeJson("{not valid json", strictValidation = true)
        assertTrue(invalid.isFailure)
        val missingColors = ThemeStorageRepository.importThemeJson("{\"themeName\":\"Bad\"}", strictValidation = true)
        assertTrue(missingColors.isFailure)
    }

    @Test
    fun overridePriorityAndPerformanceModeGuardsWorkDeterministically() {
        val cfg = ThemePresetCatalog.defaultBlackAndWhiteTheme().copy(
            background = BackgroundConfig(
                globalPhoto = PhotoTransformConfig(
                    internalFilePath = "/tmp/bg.png",
                    blurEnabled = true,
                    blurIntensity = 15f
                )
            ),
            animations = AnimationMotionConfig(performanceMode = true),
            performance = PerformanceStabilityConfig(skipBlurWhenPerformanceMode = true),
            accessibility = AccessibilityConfig(largerTouchTargets = true),
            screenOverrides = mapOf(
                AppScreenTarget.FLAGS to ScreenThemeOverride(
                    enabled = true,
                    cardRadiusOverrideDp = 24,
                    fontScaleOverride = 1.2f
                )
            )
        )

        val flagsResolved = resolveMetaTheme(cfg, emptyList(), AppScreenTarget.FLAGS)
        val homeResolved = resolveMetaTheme(cfg, emptyList(), AppScreenTarget.HOME)

        assertFalse(flagsResolved.effectiveBlurEnabled)
        assertEquals(0f, flagsResolved.effectiveBlurRadius, 0.01f)
        assertFalse(flagsResolved.effectiveAnimationsEnabled)
        assertTrue(flagsResolved.minTouchTarget.value >= 52f)
        assertEquals(24f, flagsResolved.cardRadius.value, 0.1f)
        assertEquals(12f, homeResolved.cardRadius.value, 0.1f)
    }

    @Test
    fun wcagContrastMathAndAutoFixAreAccurate() {
        val bwRatio = ThemeColorMath.computeContrastRatio(0xFFFFFFFFL, 0xFF000000L)
        assertEquals(21.0f, bwRatio, 0.2f)

        val lowAudit = ThemeColorMath.auditContrast(0xFF222222L, 0xFF181818L, 4.5f)
        assertTrue(lowAudit.isLowContrastWarning)

        val fixed = ThemeColorMath.ensureReadableForeground(0xFF222222L, 0xFF181818L, 4.5f)
        assertEquals(0xFFFFFFFFL, fixed)
    }

    @Test
    fun bitmapDownsamplingAndCorruptFontFallbackNeverCrash() {
        val sample = ThemeBitmapCache.computeInSampleSize(6000, 4000, 1440, 1440)
        assertTrue(sample >= 2)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val bogusFont = File(context.cacheDir, "corrupt_test.ttf").apply {
            writeBytes(byteArrayOf(0x01, 0x02, 0x03, 0x04, 0x05, 0x06, 0x07, 0x08))
        }
        assertFalse(ThemeFontManager.validateFontBinaryAndTypeface(bogusFont))

        val family = ThemeFontManager.resolveFontFamily("nonexistent_id", emptyList(), emptyList())
        assertEquals(FontFamily.Default, family)
        bogusFont.delete()
    }

    @Test
    fun scheduleAndControllerApplyCancelRestoreFlow() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        ThemeEngineController.ensureInitialized(context)

        val schConfig = ThemePresetCatalog.defaultBlackAndWhiteTheme().copy(
            schedule = ThemeScheduleConfig(
                scheduledAutoSwitchEnabled = true,
                dayStartHour = 7,
                nightStartHour = 19,
                dayThemeId = ThemePresetId.MINIMAL_WHITE.id,
                nightThemeId = ThemePresetId.DEFAULT_BLACK_WHITE.id
            )
        )
        assertEquals(
            ThemePresetId.MINIMAL_WHITE,
            ThemeStorageRepository.evaluateAutomaticPreset(schConfig, isSystemDark = true, currentHour24 = 12)
        )

        ThemeEngineController.startEditingSession()
        ThemeEngineController.selectPreset(ThemePresetId.OCEAN_BLUE, preservePhotoAndFonts = false, applyImmediately = false)
        assertEquals(ThemePresetId.OCEAN_BLUE, ThemeEngineController.editingConfig.value.presetId)

        ThemeEngineController.cancelDraft()
        assertEquals(ThemePresetId.DEFAULT_BLACK_WHITE, ThemeEngineController.editingConfig.value.presetId)

        ThemeEngineController.selectPreset(ThemePresetId.EMERALD_GREEN, preservePhotoAndFonts = false, applyImmediately = false)
        ThemeEngineController.applyDraft("Test Apply")
        assertEquals(ThemePresetId.EMERALD_GREEN, ThemeEngineController.appliedConfig.value.presetId)

        ThemeEngineController.restoreDefaultBlackAndWhite(applyImmediately = true)
        assertEquals(ThemePresetId.DEFAULT_BLACK_WHITE, ThemeEngineController.appliedConfig.value.presetId)
    }
}
