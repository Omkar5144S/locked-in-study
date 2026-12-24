package app.omkar.lockedin.nativeui.data

import android.content.Context
import androidx.room.Room
import app.omkar.lockedin.data.db.AppDatabase
import app.omkar.lockedin.data.db.GuildEntity
import app.omkar.lockedin.data.db.GuildInviteEntity
import app.omkar.lockedin.data.db.GuildMemberEntity
import app.omkar.lockedin.data.db.PublicProfileEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * Verifies ID-based reconcile matching when two guilds share the same display name.
 */
@RunWith(RobolectricTestRunner::class)
class GuildReconcileIdTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        GuildRepository.dbOverride = db
        GuildRepository.currentUidOverride = { "me_uid" }
        GuildRepository.isOfflineOverride = { false }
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
    fun twoGuildsSameNameOneKickedMatchesOnlyCorrectId(): Unit = runBlocking {
        val g1 = GuildEntity("g_keep", "JEE Warriors", "owner1", "JEE", "12", 600, 1L, "AAA111", 1L)
        val g2 = GuildEntity("g_kicked", "JEE Warriors", "owner2", "JEE", "12", 600, 2L, "BBB222", 2L)
        db.guildDao().upsertGuild(g1)
        db.guildDao().upsertGuild(g2)
        db.guildDao().upsertMember(GuildMemberEntity("g_keep", "me_uid", "Me", 1L))
        db.guildDao().upsertMember(GuildMemberEntity("g_kicked", "me_uid", "Me", 2L))

        GuildRepository.remoteClientOverride = object : GuildRemoteClient {
            override suspend fun createGuild(guild: GuildEntity, creatorMember: GuildMemberEntity, invite: GuildInviteEntity): Result<Unit> = Result.success(Unit)
            override suspend fun resolveInvite(code: String): Result<GuildInviteEntity?> = Result.success(null)
            override suspend fun getGuild(guildId: String): Result<GuildEntity?> =
                Result.success(if (guildId == "g_keep") g1 else if (guildId == "g_kicked") g2 else null)
            override suspend fun listMembers(guildId: String): Result<List<GuildMemberEntity>> =
                if (guildId == "g_keep") {
                    Result.success(listOf(GuildMemberEntity("g_keep", "me_uid", "Me", 1L)))
                } else {
                    Result.success(listOf(GuildMemberEntity("g_kicked", "owner2", "Owner", 2L)))
                }
            override suspend fun addMember(member: GuildMemberEntity, joinedViaCode: String?): Result<Unit> = Result.success(Unit)
            override suspend fun deleteMember(guildId: String, uid: String): Result<Unit> = Result.success(Unit)
            override suspend fun deleteGuildBatch(guildId: String, memberUids: List<String>, inviteCode: String): Result<Unit> = Result.success(Unit)
            override suspend fun updateGuild(guildId: String, updates: Map<String, Any>): Result<Unit> = Result.success(Unit)
            override suspend fun fetchPublicProfiles(uids: List<String>): Result<List<PublicProfileEntity>> = Result.success(emptyList())
        }

        val rec = GuildRepository.reconcileMyGuilds(context)
        assertTrue("g_kicked" in rec.kickedGuildIds)
        assertFalse("g_keep" in rec.kickedGuildIds)
        assertEquals(setOf("g_kicked"), rec.kickedGuildIds)
        assertNotNull(db.guildDao().getGuild("g_keep"))
        assertNull(db.guildDao().getGuild("g_kicked"))
    }
}
