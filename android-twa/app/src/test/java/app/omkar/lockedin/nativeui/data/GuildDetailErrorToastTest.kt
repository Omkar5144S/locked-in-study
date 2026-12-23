package app.omkar.lockedin.nativeui.data

import android.content.Context
import androidx.room.Room
import app.omkar.lockedin.data.db.AppDatabase
import app.omkar.lockedin.data.db.GuildEntity
import app.omkar.lockedin.data.db.GuildMemberEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * Verifies offline kick / dissolve / update return [GuildActionResult.QueuedOffline]
 * so GuildDetailContent can show R.string.guild_queued_offline toast + Pending chip.
 */
@RunWith(RobolectricTestRunner::class)
class GuildDetailErrorToastTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        GuildRepository.dbOverride = db
        GuildRepository.currentUidOverride = { "owner_uid" }
        GuildRepository.isOfflineOverride = { true }
        GuildRepository.remoteClientOverride = null
        context.getSharedPreferences("lockedin_guilds_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @After
    fun tearDown() {
        GuildRepository.dbOverride = null
        GuildRepository.currentUidOverride = null
        GuildRepository.isOfflineOverride = null
        GuildRepository.remoteClientOverride = null
        db.close()
    }

    @Test
    fun offlineKickReturnsQueuedOfflineAndEnqueues(): Unit = runBlocking {
        val guild = GuildEntity("g1", "Alpha", "owner_uid", "JEE", "12", 600, 1L, "AAA111", 1L)
        db.guildDao().upsertGuild(guild)
        db.guildDao().upsertMember(GuildMemberEntity("g1", "owner_uid", "Owner", 1L))
        db.guildDao().upsertMember(GuildMemberEntity("g1", "mem_1", "Mem", 2L))

        val res = GuildRepository.kickMember(context, "g1", "mem_1")
        assertTrue("Expected QueuedOffline for offline kick, got $res", res is GuildActionResult.QueuedOffline)
        assertFalse(GuildRepository.isGuildQueueEmpty(context))
    }

    @Test
    fun offlineUpdateAndDissolveReturnQueuedOffline(): Unit = runBlocking {
        val guild = GuildEntity("g2", "Beta", "owner_uid", "JEE", "12", 600, 1L, "BBB222", 1L)
        db.guildDao().upsertGuild(guild)
        db.guildDao().upsertMember(GuildMemberEntity("g2", "owner_uid", "Owner", 1L))

        val updRes = GuildRepository.updateGuild(context, "g2", weeklyGoalMinutes = 900)
        assertTrue("Expected QueuedOffline for offline update, got $updRes", updRes is GuildActionResult.QueuedOffline)

        val disRes = GuildRepository.dissolveGuild(context, "g2")
        assertTrue("Expected QueuedOffline for offline dissolve, got $disRes", disRes is GuildActionResult.QueuedOffline)
    }
}
