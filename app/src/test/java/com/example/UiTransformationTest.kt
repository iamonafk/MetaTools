package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.ui.UiPreferencesRepository
import com.example.model.AdvancedToolCategory
import com.example.model.FmCategory
import com.example.model.MetaThemeVariant
import com.example.model.PdfDocGroup
import com.example.model.ToolListLayoutMode
import com.example.model.UiAnimationIntensity
import com.example.model.UiCardDensity
import com.example.model.UiCornerPreset
import com.example.ui.components.telegram.SolarCategoryIconMapper
import com.example.ui.screens.settings.SettingsSearchRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UiTransformationTest {

    private val context get() = ApplicationProvider.getApplicationContext<android.app.Application>()

    @Before
    fun setUp() {
        UiPreferencesRepository.prefsFile(context).delete()
        UiPreferencesRepository.resetForTest()
    }

    @Test
    fun defaultThemeVariantIsDefaultDarkAndThreeVariantsAreDistinct() {
        assertEquals(MetaThemeVariant.DEFAULT_DARK, UiPreferencesRepository.state.value.themeVariant)
        assertEquals(3, MetaThemeVariant.entries.size)

        val dark = MetaThemeVariant.DEFAULT_DARK
        val light = MetaThemeVariant.LIGHT
        val amoled = MetaThemeVariant.AMOLED

        assertFalse(dark.isLight)
        assertTrue(light.isLight)
        assertFalse(amoled.isLight)

        assertNotEquals(dark.cardHex, light.cardHex)
        assertNotEquals(dark.cardHex, amoled.cardHex)
        assertNotEquals(light.bgHex, dark.bgHex)
        assertEquals(0xFF000000L, amoled.bgHex)

        val cfgLight = UiPreferencesRepository.buildThemeConfigForVariant(light)
        assertTrue(cfgLight.isLightTheme)
        assertEquals(light.bgHex, cfgLight.colors.backgroundColor)
        assertEquals(light.cardHex, cfgLight.colors.cardColor)
    }

    @Test
    fun preferencesPersistAcrossReinitialization() {
        UiPreferencesRepository.updateSync(context) { s ->
            s.copy(
                themeVariant = MetaThemeVariant.AMOLED,
                cardDensity = UiCardDensity.COMPACT,
                cornerPreset = UiCornerPreset.ROUNDED,
                animationIntensity = UiAnimationIntensity.REDUCED,
                toolListLayout = ToolListLayoutMode.COMPACT_GRID,
                iconSizeScale = 1.15f,
                textSizeScale = 1.1f,
                showCategoryIcons = false,
                categorySortAlphabetical = true,
                disabledToolKeys = setOf("json_formatter", "pdf_merger"),
                hiddenFlagCategoryIds = setOf("Reels"),
                hiddenToolCategoryKeys = setOf(AdvancedToolCategory.PRODUCTIVITY.id),
                hiddenPdfCategoryKeys = setOf(PdfDocGroup.CONVERT.name)
            )
        }

        UiPreferencesRepository.resetForTest()
        assertEquals(MetaThemeVariant.DEFAULT_DARK, UiPreferencesRepository.state.value.themeVariant)

        UiPreferencesRepository.ensureInitialized(context)
        val loaded = UiPreferencesRepository.state.value
        assertEquals(MetaThemeVariant.AMOLED, loaded.themeVariant)
        assertEquals(UiCardDensity.COMPACT, loaded.cardDensity)
        assertEquals(UiCornerPreset.ROUNDED, loaded.cornerPreset)
        assertEquals(UiAnimationIntensity.REDUCED, loaded.animationIntensity)
        assertEquals(ToolListLayoutMode.COMPACT_GRID, loaded.toolListLayout)
        assertEquals(1.15f, loaded.iconSizeScale, 0.01f)
        assertEquals(1.1f, loaded.textSizeScale, 0.01f)
        assertFalse(loaded.showCategoryIcons)
        assertTrue(loaded.categorySortAlphabetical)
        assertEquals(setOf("json_formatter", "pdf_merger"), loaded.disabledToolKeys)
        assertEquals(setOf("Reels"), loaded.hiddenFlagCategoryIds)
        assertEquals(setOf(AdvancedToolCategory.PRODUCTIVITY.id), loaded.hiddenToolCategoryKeys)
        assertEquals(setOf(PdfDocGroup.CONVERT.name), loaded.hiddenPdfCategoryKeys)
    }

    @Test
    fun protectedSettingsAndGroupsCannotBeHidden() {
        UiPreferencesRepository.PROTECTED_SETTING_IDS.forEach { id ->
            UiPreferencesRepository.setSettingVisible(id, false, context)
            assertFalse("Protected setting $id must stay visible", id in UiPreferencesRepository.state.value.hiddenSettingIds)
        }
        UiPreferencesRepository.PROTECTED_SETTING_GROUP_IDS.forEach { groupId ->
            UiPreferencesRepository.setSettingGroupVisible(groupId, false, context)
            assertFalse("Protected group $groupId must stay visible", groupId in UiPreferencesRepository.state.value.hiddenSettingGroupIds)
        }

        UiPreferencesRepository.hideOptionalSettings(
            optionalSettingIds = SettingsSearchRegistry.allSettings.map { it.id },
            optionalGroupIds = SettingsSearchRegistry.allGroups.map { it.id },
            context = context
        )
        assertTrue(UiPreferencesRepository.state.value.hiddenSettingIds.none { it in UiPreferencesRepository.PROTECTED_SETTING_IDS })
        assertTrue(UiPreferencesRepository.state.value.hiddenSettingGroupIds.none { it in UiPreferencesRepository.PROTECTED_SETTING_GROUP_IDS })
    }

    @Test
    fun fourSeparateRecoveryActionsAreIndependent() {
        UiPreferencesRepository.update(context) { s ->
            s.copy(
                themeVariant = MetaThemeVariant.LIGHT,
                cardDensity = UiCardDensity.COMFORTABLE,
                disabledToolKeys = setOf("json_viewer_pro"),
                hiddenSettingIds = setOf("notif_backup_alerts"),
                hiddenFlagCategoryIds = setOf("Stories")
            )
        }

        UiPreferencesRepository.restoreDefaultAppearance(context, syncEngine = false)
        assertEquals(MetaThemeVariant.DEFAULT_DARK, UiPreferencesRepository.state.value.themeVariant)
        assertEquals(UiCardDensity.STANDARD, UiPreferencesRepository.state.value.cardDensity)
        assertTrue("json_viewer_pro" in UiPreferencesRepository.state.value.disabledToolKeys)
        assertTrue("notif_backup_alerts" in UiPreferencesRepository.state.value.hiddenSettingIds)
        assertTrue("Stories" in UiPreferencesRepository.state.value.hiddenFlagCategoryIds)

        UiPreferencesRepository.restoreDefaultToolVisibility(context)
        assertTrue(UiPreferencesRepository.state.value.disabledToolKeys.isEmpty())
        assertTrue("notif_backup_alerts" in UiPreferencesRepository.state.value.hiddenSettingIds)
        assertTrue("Stories" in UiPreferencesRepository.state.value.hiddenFlagCategoryIds)

        UiPreferencesRepository.restoreDefaultSettingsVisibility(context)
        assertTrue(UiPreferencesRepository.state.value.hiddenSettingIds.isEmpty())
        assertTrue("Stories" in UiPreferencesRepository.state.value.hiddenFlagCategoryIds)

        UiPreferencesRepository.restoreDefaultCategoryVisibility(context)
        assertTrue(UiPreferencesRepository.state.value.hiddenFlagCategoryIds.isEmpty())
    }

    @Test
    fun settingsSearchRegistryCoversAllEighteenSections() {
        assertEquals(18, SettingsSearchRegistry.allGroups.size)
        assertTrue(SettingsSearchRegistry.search("theme").isNotEmpty())
        assertTrue(SettingsSearchRegistry.search("tools").isNotEmpty())
        assertTrue(SettingsSearchRegistry.search("density").isNotEmpty())
        assertTrue(SettingsSearchRegistry.search("recovery").isNotEmpty())
        assertTrue(SettingsSearchRegistry.search("nonexistent_xyz_123").isEmpty())
    }

    @Test
    fun solarCategoryIconMapperCoversAllEnums() {
        AdvancedToolCategory.entries.forEach { cat ->
            assertNotNull(SolarCategoryIconMapper.forAdvancedToolCategory(cat))
        }
        PdfDocGroup.entries.forEach { group ->
            assertNotNull(SolarCategoryIconMapper.forPdfCategory(group))
        }
        FmCategory.entries.forEach { fm ->
            assertNotNull(SolarCategoryIconMapper.forFileCategory(fm))
        }
        assertNotNull(SolarCategoryIconMapper.forFlagCategory("Reels & Video"))
        assertNotNull(SolarCategoryIconMapper.forFlagCategory("Unknown Custom Category"))
    }
}
