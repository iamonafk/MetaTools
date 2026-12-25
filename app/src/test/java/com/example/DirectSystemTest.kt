package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.direct.DirectMediaManager
import com.example.data.direct.DirectPreferencesRegistry
import com.example.model.DirectUserProfile
import com.example.model.DirectUsernameValidator
import com.example.model.MediaQuality
import com.example.model.MessagePermission
import com.example.model.MessageType
import com.example.model.ProfileVisibility
import com.example.model.buildDirectConversationId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DirectSystemTest {

    @Test
    fun directRegistryHasOverThousandUniqueControls() {
        val all = DirectPreferencesRegistry.allSettings
        assertTrue("Expected >= 1000 Direct settings, got ${all.size}", all.size >= 1000)

        val uniqueIds = all.map { it.id }.toSet()
        assertEquals("Setting IDs must be strictly unique", all.size, uniqueIds.size)

        val uniqueTitles = all.map { it.title }.toSet()
        assertEquals("Setting titles must be strictly unique", all.size, uniqueTitles.size)

        assertEquals(16, DirectPreferencesRegistry.categories.size)
        val filtered = DirectPreferencesRegistry.search("voice", "Voice Messages & Audio")
        assertTrue("Expected matching voice settings", filtered.isNotEmpty())
    }

    @Test
    fun directPreferencesPersistAndExportOverrides() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val first = DirectPreferencesRegistry.allSettings.first()
        val initial = DirectPreferencesRegistry.loadValues(context)
        val flipped = if (first.defaultValue == "true") "false" else "true"
        initial[first.id] = flipped
        DirectPreferencesRegistry.saveValues(context, initial)

        val reloaded = DirectPreferencesRegistry.loadValues(context)
        assertEquals(flipped, reloaded[first.id])

        val overrides = DirectPreferencesRegistry.exportNonDefaultJson(reloaded)
        assertTrue(overrides.contains(first.id))
    }

    @Test
    fun usernameValidatorEnforcesSafeHandles() {
        assertNull(DirectUsernameValidator.validate("meta.dev_01"))
        assertNotNull(DirectUsernameValidator.validate("ab"))
        assertNotNull(DirectUsernameValidator.validate("bad..dots"))
        assertNotNull(DirectUsernameValidator.validate(".leading"))
        assertNotNull(DirectUsernameValidator.validate("invalid space"))
        assertEquals("alex.m", DirectUsernameValidator.normalize("  @Alex.M! "))
    }

    @Test
    fun conversationIdIsDeterministicAcrossBothUsers() {
        val ab = buildDirectConversationId("uid_alpha", "uid_beta")
        val ba = buildDirectConversationId("uid_beta", "uid_alpha")
        assertEquals(ab, ba)
    }

    @Test
    fun privacyDefaultsAreProtectiveByDefault() {
        val profile = DirectUserProfile()
        assertEquals(ProfileVisibility.PRIVATE.name, profile.visibility)
        assertEquals(false, profile.discoverable)
        assertEquals(false, profile.showLastSeen)
        assertEquals(MessagePermission.CONNECTIONS_ONLY.name, profile.allowMessageRequests)
        assertTrue(profile.minorSafeMode)
    }

    @Test
    fun mediaQualityEstimatesScaleMonotonically() {
        val orig = 2_000_000L
        val originalEst = DirectMediaManager.estimateCompressedSizeBytes(orig, MediaQuality.ORIGINAL, MessageType.PHOTO)
        val hdEst = DirectMediaManager.estimateCompressedSizeBytes(orig, MediaQuality.HD, MessageType.PHOTO)
        val stdEst = DirectMediaManager.estimateCompressedSizeBytes(orig, MediaQuality.STANDARD, MessageType.PHOTO)
        val saverEst = DirectMediaManager.estimateCompressedSizeBytes(orig, MediaQuality.DATA_SAVER, MessageType.PHOTO)

        assertTrue(originalEst > hdEst)
        assertTrue(hdEst > stdEst)
        assertTrue(stdEst > saverEst)
        assertNotEquals("", DirectMediaManager.formatBytes(hdEst))
    }

    @Test
    fun directAuthManagerInitializesSafelyWithoutFirebase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = com.example.data.direct.DirectAuthManager(context)
        assertEquals(com.example.data.direct.DirectAuthState.SignedOut, manager.authState.value)
        assertNull(manager.currentUser)
    }

    @Test
    fun mainActivityLaunchesWithoutCrashing() {
        val controller = org.robolectric.Robolectric.buildActivity(MainActivity::class.java)
        controller.create().start().resume()
        assertNotNull(controller.get())
        controller.pause().stop().destroy()
    }
}
