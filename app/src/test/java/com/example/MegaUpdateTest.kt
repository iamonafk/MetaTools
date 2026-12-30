package com.example

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.data.IBackupConverterEngine
import com.example.data.pdfdoc.ExternalPdfIntentHandler
import com.example.data.theme.AppUiPresetController
import com.example.data.theme.AppUiPresetStorage
import com.example.data.theme.ThemePresetCatalog
import com.example.model.AppUiPreset
import com.example.model.AppUiPresetSpec
import com.example.model.DevOptionsConfigFile
import com.example.model.ThemeAppearanceMode
import com.example.ui.theme.applyAppUiPresetOverlay
import com.example.viewmodel.AppTab
import com.example.viewmodel.SettingsRouteTarget
import com.example.viewmodel.TabHistoryStack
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
class MegaUpdateTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun versionIsUpdatedTo4_14_97() {
        assertEquals("4.14.97", DevOptionsConfigFile.APP_VERSION)
        assertEquals("4.14.97", BuildConfig.VERSION_NAME)
        assertEquals(41497, BuildConfig.VERSION_CODE)
    }

    @Test
    fun presetsIncludeInstagramFloatingNothingAndTwitterPair() {
        val entries = AppUiPreset.entries
        assertTrue(entries.contains(AppUiPreset.INSTAGRAM))
        assertTrue(entries.contains(AppUiPreset.NOTHING_UI))
        assertTrue(entries.contains(AppUiPreset.TWITTER_FLOATING))
        assertTrue(entries.contains(AppUiPreset.TWITTER_NON_FLOATING))

        val igSpec = AppUiPresetSpec.forPreset(AppUiPreset.INSTAGRAM)
        assertTrue("Instagram preset should be floating", igSpec.isFloating)
        assertTrue(igSpec.floatingBottomNav)
        assertTrue(igSpec.floatingTopHeader)
        assertTrue(igSpec.usesInstagramGradient)

        val nothingSpec = AppUiPresetSpec.forPreset(AppUiPreset.NOTHING_UI)
        assertFalse(nothingSpec.isFloating)
        assertTrue(nothingSpec.usesNothingDotMatrix)

        val twFloatSpec = AppUiPresetSpec.forPreset(AppUiPreset.TWITTER_FLOATING)
        assertTrue(twFloatSpec.isFloating)
        assertTrue(twFloatSpec.floatingBottomNav)
        assertTrue(twFloatSpec.floatingTopHeader)
        assertTrue(twFloatSpec.usesTwitterBrand)

        val twFlatSpec = AppUiPresetSpec.forPreset(AppUiPreset.TWITTER_NON_FLOATING)
        assertFalse(twFlatSpec.isFloating)
        assertFalse(twFlatSpec.floatingBottomNav)
        assertFalse(twFlatSpec.floatingTopHeader)
        assertTrue(twFlatSpec.usesTwitterBrand)
        assertEquals(0f, twFlatSpec.cardElevationDp, 0.01f)
    }

    @Test
    fun appearanceModePersistsAndOverridesSystemTheme() {
        AppUiPresetController.resetForTest()
        AppUiPresetController.selectPresetSync(AppUiPreset.TWITTER_FLOATING, context)
        AppUiPresetController.selectAppearanceModeSync(ThemeAppearanceMode.LIGHT, context)

        assertEquals(AppUiPreset.TWITTER_FLOATING, AppUiPresetStorage.loadPreset(context))
        assertEquals(ThemeAppearanceMode.LIGHT, AppUiPresetStorage.loadAppearanceMode(context))

        val base = ThemePresetCatalog.defaultBlackAndWhiteTheme()
        val lightOverride = applyAppUiPresetOverlay(
            base = base,
            preset = AppUiPreset.TWITTER_FLOATING,
            systemDark = true,
            appearanceMode = ThemeAppearanceMode.LIGHT
        )
        assertTrue(lightOverride.isLightTheme)

        val darkOverride = applyAppUiPresetOverlay(
            base = base,
            preset = AppUiPreset.INSTAGRAM,
            systemDark = false,
            appearanceMode = ThemeAppearanceMode.DARK
        )
        assertFalse(darkOverride.isLightTheme)

        val systemFollowsDark = applyAppUiPresetOverlay(
            base = base,
            preset = AppUiPreset.TWITTER_NON_FLOATING,
            systemDark = true,
            appearanceMode = ThemeAppearanceMode.SYSTEM
        )
        assertFalse(systemFollowsDark.isLightTheme)

        AppUiPresetController.resetForTest()
    }

    @Test
    fun filePathsXmlDeclaresQrSharesDirectory() {
        val parser = context.resources.getXml(R.xml.file_paths)
        val paths = mutableListOf<String>()
        var event = parser.eventType
        while (event != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
            if (event == org.xmlpull.v1.XmlPullParser.START_TAG) {
                val p = parser.getAttributeValue(null, "path")
                if (p != null) paths.add(p)
            }
            event = parser.next()
        }
        assertTrue("file_paths.xml must declare qr_shares/ for QR sharing", paths.contains("qr_shares/"))
    }

    @Test
    fun externalPdfIntentHandlerValidatesSchemesAndMimeTypes() {
        val viewContent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse("content://com.example.docs/sample.pdf"), "application/pdf")
        }
        val parsedView = ExternalPdfIntentHandler.parse(viewContent, requestId = 1L)
        assertNotNull(parsedView)
        assertEquals(1L, parsedView?.requestId)

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, Uri.parse("content://com.example.docs/shared.pdf"))
        }
        val parsedSend = ExternalPdfIntentHandler.parse(sendIntent, requestId = 2L)
        assertNotNull(parsedSend)
        assertEquals(2L, parsedSend?.requestId)

        val unsupportedHttp = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse("https://example.com/doc.pdf"), "application/pdf")
        }
        assertNull(ExternalPdfIntentHandler.parse(unsupportedHttp, requestId = 3L))

        val wrongMime = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse("content://com.example.docs/photo.png"), "image/png")
        }
        assertNull(ExternalPdfIntentHandler.parse(wrongMime, requestId = 4L))

        assertTrue(
            ExternalPdfIntentHandler.classifyPdfLoadError(SecurityException("Permission revoked"))
                .contains("denied", ignoreCase = true)
        )
        assertTrue(
            ExternalPdfIntentHandler.classifyPdfLoadError(IllegalStateException("File is encrypted with password"))
                .contains("password", ignoreCase = true)
        )
    }

    @Test
    fun tabHistoryStackPopsInExactReverseLifoOrderWithoutDuplicates() {
        val stack = TabHistoryStack(AppTab.FLAGS)
        stack.visit(AppTab.HOME)
        stack.visit(AppTab.TOOLS)
        stack.visit(AppTab.PROFILE)
        // Revisiting HOME moves it to top instead of duplicating
        stack.visit(AppTab.HOME)

        assertEquals(AppTab.HOME, stack.current)
        assertEquals(AppTab.PROFILE, stack.pop())
        assertEquals(AppTab.TOOLS, stack.pop())
        assertEquals(AppTab.FLAGS, stack.pop())
        assertNull(stack.pop())
    }

    @Test
    fun settingsRouteTargetsExposeDirectSubscreens() {
        val all = SettingsRouteTarget.entries.toSet()
        assertTrue(all.contains(SettingsRouteTarget.ROOT))
        assertTrue(all.contains(SettingsRouteTarget.APP_UI_PRESET))
        assertTrue(all.contains(SettingsRouteTarget.THEMES_APPEARANCE))
        assertTrue(all.contains(SettingsRouteTarget.DISPLAY_PREFERENCES))
    }

    @Test
    fun customJsonBackupFilenameSanitizationPreservesSpacesAndBlocksTraversal() {
        assertEquals(
            "My Backup (2026) v4.14.97",
            IBackupConverterEngine.sanitizeFileName("My Backup (2026) v4.14.97")
        )
        assertEquals(
            "secret.json",
            IBackupConverterEngine.sanitizeFileName("../../etc/secret.json")
        )
        assertEquals(
            "Reels Tweaks Plus",
            IBackupConverterEngine.sanitizeFileName("  Reels:  Tweaks*?   Plus  ")
        )
        assertEquals(
            "backup",
            IBackupConverterEngine.sanitizeFileName("///...***")
        )
    }
}
