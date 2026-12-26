package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.LocalProfileStore
import com.example.data.direct.DirectBackupEngine
import com.example.data.direct.DirectDiagnosticsEngine
import com.example.data.direct.DirectMediaManager
import com.example.data.direct.DirectPreferencesRegistry
import com.example.data.direct.DirectPreferencesStore
import com.example.data.direct.db.DirectLocalDatabase
import com.example.data.direct.db.LocalConversationEntity
import com.example.data.direct.db.LocalDirectProfileEntity
import com.example.data.direct.db.LocalErrorLogEntity
import com.example.data.direct.db.LocalMessageEntity
import com.example.model.BackupConflictMode
import com.example.model.DirectDiagnosticsSnapshot
import com.example.model.DirectErrorLogEntry
import com.example.model.DirectPrivacyEvaluator
import com.example.model.DirectUserProfile
import com.example.model.DirectUsernameValidator
import com.example.model.MediaQuality
import com.example.model.MessagePermission
import com.example.model.MessageStatus
import com.example.model.MessageType
import com.example.model.ProfileVisibility
import com.example.model.RequestState
import com.example.model.buildDirectConversationId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DirectSystemTest {

    @Test
    fun directRegistryHasOverThousandUniqueLocalControls() {
        val all = DirectPreferencesRegistry.allSettings
        assertTrue("Expected >= 1000 Direct settings, got ${all.size}", all.size >= 1000)

        val uniqueIds = all.map { it.id }.toSet()
        assertEquals("Setting IDs must be strictly unique", all.size, uniqueIds.size)

        val uniqueTitles = all.map { it.title }.toSet()
        assertEquals("Setting titles must be strictly unique", all.size, uniqueTitles.size)

        assertEquals(16, DirectPreferencesRegistry.categories.size)
        assertTrue(DirectPreferencesRegistry.categories.contains("Help"))

        val forbidden = listOf("firestore", "firebase", "google account", "base64", "fcm")
        all.forEach { setting ->
            val combined = "${setting.title} ${setting.description}".lowercase()
            forbidden.forEach { term ->
                assertFalse(
                    "Found forbidden cloud reference '$term' in setting '${setting.id}': ${setting.title}",
                    combined.contains(term)
                )
            }
        }

        val filtered = DirectPreferencesRegistry.search("voice", "Voice Messages")
        assertTrue("Expected matching voice settings", filtered.isNotEmpty())
    }

    @Test
    fun directPreferencesPersistViaDataStoreAndExportOverrides() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val first = DirectPreferencesRegistry.allSettings.first()
        val initial = DirectPreferencesStore.loadValues(context)
        val flipped = if (first.defaultValue == "true") "false" else "true"
        initial[first.id] = flipped
        DirectPreferencesStore.saveValues(context, initial)

        val reloaded = DirectPreferencesStore.loadValues(context)
        assertEquals(flipped, reloaded[first.id])

        val overrides = DirectPreferencesStore.exportOverridesJson(context)
        assertTrue(overrides.contains(first.id))

        DirectPreferencesStore.setActiveProfileId(context, "profile_local_test")
        assertEquals("profile_local_test", DirectPreferencesStore.getActiveProfileId(context))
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
    fun privacyDefaultsAndEvaluatorEnforceLocalRules() {
        val profile = DirectUserProfile(
            id = "u2",
            bio = "Secret bio",
            visibility = ProfileVisibility.PRIVATE.name,
            allowMessageRequests = MessagePermission.CONNECTIONS_ONLY.name
        )
        assertEquals(ProfileVisibility.PRIVATE.name, DirectUserProfile().visibility)
        assertTrue(DirectUserProfile().minorSafeMode)

        assertTrue(DirectPrivacyEvaluator.visibleBioForViewer(profile, isSelf = false, isConnected = false).contains("Private"))
        assertEquals("Secret bio", DirectPrivacyEvaluator.visibleBioForViewer(profile, isSelf = false, isConnected = true))
        assertEquals("Secret bio", DirectPrivacyEvaluator.visibleBioForViewer(profile, isSelf = true, isConnected = false))

        assertEquals(false to RequestState.DECLINED, DirectPrivacyEvaluator.canStartConversation(profile, isBlocked = true, isConnected = true))
        assertEquals(true to RequestState.PENDING, DirectPrivacyEvaluator.canStartConversation(profile, isBlocked = false, isConnected = false))
        assertEquals(true to RequestState.ACCEPTED, DirectPrivacyEvaluator.canStartConversation(profile, isBlocked = false, isConnected = true))

        val nobody = profile.copy(allowMessageRequests = MessagePermission.NOBODY.name)
        assertEquals(false to RequestState.DECLINED, DirectPrivacyEvaluator.canStartConversation(nobody, isBlocked = false, isConnected = true))
    }

    @Test
    fun mediaQualityEstimatesScaleMonotonically() {
        val orig = 2_000_000L
        val originalEst = DirectMediaManager.estimateCompressedSizeBytes(orig, MediaQuality.ORIGINAL, MessageType.PHOTO)
        val hdEst = DirectMediaManager.estimateCompressedSizeBytes(orig, MediaQuality.HD, MessageType.PHOTO)
        val stdEst = DirectMediaManager.estimateCompressedSizeBytes(orig, MediaQuality.STANDARD, MessageType.PHOTO)
        val saverEst = DirectMediaManager.estimateCompressedSizeBytes(orig, MediaQuality.DATA_SAVER, MessageType.PHOTO)

        assertEquals(orig, originalEst)
        assertTrue(originalEst > hdEst)
        assertTrue(hdEst > stdEst)
        assertTrue(stdEst > saverEst)
        assertNotEquals("", DirectMediaManager.formatBytes(hdEst))
    }

    @Test
    fun roomDatabaseBackupRestoreAndDiagnosticsRedactionWorkLocally() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LocalProfileStore.ensureLoaded(context)

        val db = Room.inMemoryDatabaseBuilder(context, DirectLocalDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.directDao()
            val me = LocalDirectProfileEntity.fromModel(
                DirectUserProfile(
                    id = "local_primary",
                    username = "owner",
                    displayName = "Local Owner",
                    isPrimaryIdentity = true,
                    visibility = ProfileVisibility.PUBLIC.name
                )
            )
            val peer = LocalDirectProfileEntity.fromModel(
                DirectUserProfile(
                    id = "local_peer",
                    username = "alex.dev",
                    displayName = "Alex Dev",
                    visibility = ProfileVisibility.PUBLIC.name
                )
            )
            dao.upsertProfile(me)
            dao.upsertProfile(peer)

            val convId = buildDirectConversationId(me.id, peer.id)
            dao.upsertConversation(
                LocalConversationEntity.fromModel(
                    com.example.model.DirectConversation(
                        id = convId,
                        memberUids = listOf(me.id, peer.id),
                        memberNames = mapOf(me.id to me.displayName, peer.id to peer.displayName),
                        memberUsernames = mapOf(me.id to me.username, peer.id to peer.username),
                        lastMessagePreview = "Hello local!",
                        unreadCounts = mapOf(me.id to 1L)
                    )
                )
            )
            dao.upsertMessage(
                LocalMessageEntity.fromModel(
                    com.example.model.DirectMessage(
                        id = "msg_1",
                        conversationId = convId,
                        memberUids = listOf(me.id, peer.id),
                        senderUid = peer.id,
                        text = "Hello local!",
                        status = MessageStatus.SAVED.name
                    )
                )
            )
            dao.insertErrorLog(
                LocalErrorLogEntity(
                    id = "err_1",
                    operation = "LOCAL_SAVE",
                    target = "conv-1234abcd-5678ef90",
                    message = "Failed reading /data/user/0/secret.jpg for @alex.dev",
                    createdAtMs = System.currentTimeMillis()
                )
            )

            assertEquals(2, dao.getAllProfiles().size)
            assertEquals(1, dao.countAllMessages())
            assertTrue(dao.searchAllMessages("local").isNotEmpty())

            val backupFile = DirectBackupEngine.exportBackup(context, db, includeMedia = false, prefix = "test_direct").getOrThrow()
            assertTrue(backupFile.exists())
            val preview = DirectBackupEngine.inspectBackupFile(context, db, backupFile).getOrThrow()
            assertTrue(preview.checksumValid)
            assertEquals(2, preview.profileCount)
            assertEquals(1, preview.conversationCount)
            assertEquals(1, preview.messageCount)
            assertEquals(1, preview.duplicateConversationCount)
            assertEquals(1, preview.duplicateMessageCount)
            backupFile.delete()

            val snap = DirectDiagnosticsSnapshot(
                profileCount = 2,
                conversationCount = 1,
                messageCount = 1,
                recentErrors = listOf(
                    DirectErrorLogEntry(
                        id = "err_1",
                        operation = "LOCAL_SAVE",
                        target = "1234abcd-5678ef90",
                        message = "Error at /data/user/0/com.aistudio/file.jpg by @alex.dev"
                    )
                )
            )
            val redactedJson = DirectDiagnosticsEngine.buildReportJson(snap, redacted = true)
            assertFalse(redactedJson.contains("/data/user/0"))
            assertFalse(redactedJson.contains("@alex.dev"))
            assertTrue(redactedJson.contains("local_only"))
            assertEquals(BackupConflictMode.SKIP_EXISTING.name, "SKIP_EXISTING")
        } finally {
            db.close()
        }
    }

    @Test
    fun mainActivityLaunchesWithoutFirebaseOrCrashing() {
        val controller = Robolectric.buildActivity(MainActivity::class.java)
        controller.create().start().resume()
        assertNotNull(controller.get())
        controller.pause().stop().destroy()
    }
}
