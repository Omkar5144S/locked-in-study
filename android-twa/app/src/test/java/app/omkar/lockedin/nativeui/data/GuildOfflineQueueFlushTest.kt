package app.omkar.lockedin.nativeui.data

import android.content.Context
import app.omkar.lockedin.data.db.GuildEntity
import app.omkar.lockedin.data.db.GuildInviteEntity
import app.omkar.lockedin.data.db.GuildMemberEntity
import app.omkar.lockedin.data.db.PublicProfileEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = [34], application = android.app.Application::class)
class GuildOfflineQueueFlushTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("lockedin_guilds_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences(FirestoreSyncManager.PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(FirestoreSyncManager.KEY_AUTO_SYNC, false)
            .commit()
        GuildRepository.currentUidOverride = { "owner_uid" }
        GuildRepository.clearLastError()
        AutoSyncTrigger.resetForTest()
    }

    @After
    fun tearDown() {
        GuildRepository.remoteClientOverride = null
        GuildRepository.currentUidOverride = null
        GuildRepository.isOfflineOverride = null
        GuildRepository.dbOverride = null
        GuildRepository.clearLastError()
        context.getSharedPreferences("lockedin_guilds_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        AutoSyncTrigger.resetForTest()
    }

    @Test
    fun onNetworkAvailableFlushesPendingCreateGuildWhenAutoSyncDisabled() = runBlocking {
        val latch = CountDownLatch(1)
        val calls = AtomicInteger(0)
        GuildRepository.remoteClientOverride = stubClient(
            onCreateGuild = { _, _, _ ->
                calls.incrementAndGet()
                latch.countDown()
                Result.success(Unit)
            }
        )

        // Seed 1 pending createGuild while offline
        GuildRepository.isOfflineOverride = { true }
        val res = GuildRepository.createGuild(
            context,
            name = "Offline Squad",
            examTarget = GuildExamTarget.JEE,
            classLevel = "12",
            weeklyGoalMinutes = 600,
            guildIdOverride = "g_queued_1",
            inviteCodeOverride = "QUE234"
        )
        assertTrue(res is GuildActionResult.Success)
        assertFalse(GuildRepository.isGuildQueueEmpty(context))

        // Auto-sync is OFF; reconnect should still drain guild queue
        assertFalse(FirestoreSyncManager.isAutoSyncEnabled(context))
        GuildRepository.isOfflineOverride = { false }
        AutoSyncTrigger.onNetworkAvailable(context)

        assertTrue("Expected pending guild queue to flush", latch.await(5, TimeUnit.SECONDS))
        var waited = 0
        while (!GuildRepository.isGuildQueueEmpty(context) && waited < 40) {
            Thread.sleep(25)
            waited++
        }
        assertEquals(1, calls.get())
        assertTrue(GuildRepository.isGuildQueueEmpty(context))
    }

    @Test
    fun permissionDeniedDropsOpWithoutRequeueingAndSurfacesError() = runBlocking {
        GuildRepository.remoteClientOverride = stubClient(
            onCreateGuild = { _, _, _ ->
                Result.failure(RuntimeException("PERMISSION_DENIED: missing privileges"))
            }
        )
        GuildRepository.isOfflineOverride = { true }
        GuildRepository.createGuild(
            context,
            name = "Denied Squad",
            examTarget = GuildExamTarget.NEET,
            classLevel = "11",
            weeklyGoalMinutes = 300,
            guildIdOverride = "g_denied_1",
            inviteCodeOverride = "DEN234"
        )
        assertFalse(GuildRepository.isGuildQueueEmpty(context))

        GuildRepository.isOfflineOverride = { false }
        val flushed = GuildRepository.flushOfflineQueue(context)
        assertEquals(0, flushed)
        assertTrue(GuildRepository.isGuildQueueEmpty(context))
        assertNotNull(GuildRepository.lastError.value)
        assertTrue(GuildRepository.lastError.value!!.contains("PERMISSION_DENIED"))
    }

    @Test
    fun transientFailureKeepsOpQueued() = runBlocking {
        GuildRepository.remoteClientOverride = stubClient(
            onCreateGuild = { _, _, _ ->
                Result.failure(RuntimeException("UNAVAILABLE: network timeout"))
            }
        )
        GuildRepository.isOfflineOverride = { true }
        GuildRepository.createGuild(
            context,
            name = "Retry Squad",
            examTarget = GuildExamTarget.JEE,
            classLevel = "12",
            weeklyGoalMinutes = 300,
            guildIdOverride = "g_retry_1",
            inviteCodeOverride = "RET234"
        )
        assertFalse(GuildRepository.isGuildQueueEmpty(context))

        GuildRepository.isOfflineOverride = { false }
        val flushed = GuildRepository.flushOfflineQueue(context)
        assertEquals(0, flushed)
        assertFalse(GuildRepository.isGuildQueueEmpty(context))
        assertTrue(GuildRepository.isGuildPending(context, "g_retry_1"))
    }

    private fun stubClient(
        onCreateGuild: suspend (GuildEntity, GuildMemberEntity, GuildInviteEntity) -> Result<Unit>
    ) = object : GuildRemoteClient {
        override suspend fun createGuild(guild: GuildEntity, creatorMember: GuildMemberEntity, invite: GuildInviteEntity) =
            onCreateGuild(guild, creatorMember, invite)
        override suspend fun resolveInvite(code: String): Result<GuildInviteEntity?> = Result.success(null)
        override suspend fun getGuild(guildId: String): Result<GuildEntity?> = Result.success(null)
        override suspend fun listMembers(guildId: String): Result<List<GuildMemberEntity>> = Result.success(emptyList())
        override suspend fun addMember(member: GuildMemberEntity, joinedViaCode: String?): Result<Unit> = Result.success(Unit)
        override suspend fun deleteMember(guildId: String, uid: String): Result<Unit> = Result.success(Unit)
        override suspend fun deleteGuildBatch(guildId: String, memberUids: List<String>, inviteCode: String): Result<Unit> = Result.success(Unit)
        override suspend fun updateGuild(guildId: String, updates: Map<String, Any>): Result<Unit> = Result.success(Unit)
        override suspend fun fetchPublicProfiles(uids: List<String>): Result<List<PublicProfileEntity>> = Result.success(emptyList())
    }
}
