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
class GuildColdStartFlushOnceTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("lockedin_guilds_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences(FirestoreSyncManager.PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(FirestoreSyncManager.KEY_AUTO_SYNC, false)
            .commit()
        GuildRepository.currentUidOverride = { "me_uid" }
        AutoSyncTrigger.resetForTest()
    }

    @After
    fun tearDown() {
        GuildRepository.remoteClientOverride = null
        GuildRepository.currentUidOverride = null
        GuildRepository.isOfflineOverride = null
        GuildRepository.dbOverride = null
        context.getSharedPreferences("lockedin_guilds_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        AutoSyncTrigger.resetForTest()
    }

    @Test
    fun rapidColdStartAuthReadyCallbacksFlushGuildQueueOnce() = runBlocking {
        val latch = CountDownLatch(1)
        val calls = AtomicInteger(0)
        GuildRepository.remoteClientOverride = object : GuildRemoteClient {
            override suspend fun createGuild(guild: GuildEntity, creatorMember: GuildMemberEntity, invite: GuildInviteEntity): Result<Unit> {
                calls.incrementAndGet()
                latch.countDown()
                return Result.success(Unit)
            }
            override suspend fun resolveInvite(code: String): Result<GuildInviteEntity?> = Result.success(null)
            override suspend fun getGuild(guildId: String): Result<GuildEntity?> = Result.success(null)
            override suspend fun listMembers(guildId: String): Result<List<GuildMemberEntity>> = Result.success(emptyList())
            override suspend fun addMember(member: GuildMemberEntity, joinedViaCode: String?): Result<Unit> = Result.success(Unit)
            override suspend fun deleteMember(guildId: String, uid: String): Result<Unit> = Result.success(Unit)
            override suspend fun deleteGuildBatch(guildId: String, memberUids: List<String>, inviteCode: String): Result<Unit> = Result.success(Unit)
            override suspend fun updateGuild(guildId: String, updates: Map<String, Any>): Result<Unit> = Result.success(Unit)
            override suspend fun fetchPublicProfiles(uids: List<String>): Result<List<PublicProfileEntity>> = Result.success(emptyList())
        }

        GuildRepository.isOfflineOverride = { true }
        val res = GuildRepository.createGuild(
            context,
            name = "Cold Start Guild",
            examTarget = GuildExamTarget.JEE,
            classLevel = "11",
            weeklyGoalMinutes = 450,
            guildIdOverride = "g_cold_1",
            inviteCodeOverride = "CLD234"
        )
        assertTrue(res is GuildActionResult.Success)
        assertFalse(GuildRepository.isGuildQueueEmpty(context))

        assertFalse(FirestoreSyncManager.isAutoSyncEnabled(context))
        GuildRepository.isOfflineOverride = { false }
        AutoSyncTrigger.onColdStartAuthReady(context, "me_uid")
        AutoSyncTrigger.onColdStartAuthReady(context, "me_uid")

        assertTrue("Expected cold-start guild flush", latch.await(5, TimeUnit.SECONDS))
        var waited = 0
        while (!GuildRepository.isGuildQueueEmpty(context) && waited < 40) {
            Thread.sleep(25)
            waited++
        }
        assertEquals(1, calls.get())
        assertTrue(GuildRepository.isGuildQueueEmpty(context))
    }
}
