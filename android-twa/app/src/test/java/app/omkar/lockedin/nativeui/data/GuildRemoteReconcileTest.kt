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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = [34], application = android.app.Application::class)
class GuildRemoteReconcileTest {
    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private val remoteGuilds = mutableMapOf<String, GuildEntity>()
    private val remoteMembers = mutableMapOf<String, List<GuildMemberEntity>>()

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("lockedin_guilds_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        GuildRepository.dbOverride = db
        GuildRepository.isOfflineOverride = { false }
        GuildRepository.currentUidOverride = { "me_uid" }
        remoteGuilds.clear()
        remoteMembers.clear()
        GuildRepository.remoteClientOverride = object : GuildRemoteClient {
            override suspend fun createGuild(guild: GuildEntity, creatorMember: GuildMemberEntity, invite: GuildInviteEntity) = Result.success(Unit)
            override suspend fun resolveInvite(code: String): Result<GuildInviteEntity?> = Result.success(null)
            override suspend fun getGuild(guildId: String): Result<GuildEntity?> = Result.success(remoteGuilds[guildId])
            override suspend fun listMembers(guildId: String): Result<List<GuildMemberEntity>> =
                Result.success(remoteMembers[guildId].orEmpty())
            override suspend fun addMember(member: GuildMemberEntity, joinedViaCode: String?): Result<Unit> = Result.success(Unit)
            override suspend fun deleteMember(guildId: String, uid: String): Result<Unit> = Result.success(Unit)
            override suspend fun deleteGuildBatch(guildId: String, memberUids: List<String>, inviteCode: String): Result<Unit> = Result.success(Unit)
            override suspend fun updateGuild(guildId: String, updates: Map<String, Any>): Result<Unit> = Result.success(Unit)
            override suspend fun fetchPublicProfiles(uids: List<String>): Result<List<PublicProfileEntity>> = Result.success(emptyList())
        }
    }

    @After
    fun tearDown() {
        GuildRepository.remoteClientOverride = null
        GuildRepository.currentUidOverride = null
        GuildRepository.dbOverride = null
        GuildRepository.isOfflineOverride = null
        db.close()
    }

    @Test
    fun reconcileRemovesStaleMemberAndAddsRemoteMember() = runBlocking {
        val guild = GuildEntity("g1", "Physics Squad", "owner", "JEE", "12", 600, 1_000L, "PHY234", 1_000L)
        db.guildDao().upsertGuild(guild)
        db.guildDao().upsertMembers(
            listOf(
                GuildMemberEntity("g1", "me_uid", "Me", 1_000L),
                GuildMemberEntity("g1", "member_a", "Aarav", 1_100L)
            )
        )

        remoteGuilds["g1"] = guild
        remoteMembers["g1"] = listOf(
            GuildMemberEntity("g1", "me_uid", "Me", 1_000L),
            GuildMemberEntity("g1", "member_b", "Bhavna", 1_200L)
        )

        val result = GuildRepository.reconcileMyGuilds(context)
        assertEquals(1, result.updatedCount)
        assertTrue(result.kickedGuildNames.isEmpty())
        assertTrue(result.dissolvedGuildNames.isEmpty())

        val uids = db.guildDao().listMembers("g1").map { it.uid }.toSet()
        assertEquals(setOf("me_uid", "member_b"), uids)
    }

    @Test
    fun reconcileRemovesDissolvedGuildWhenMissingRemotely() = runBlocking {
        val guild = GuildEntity("g_gone", "Old Squad", "owner", "NEET", "11", 300, 1_000L, "OLD234", 1_000L)
        db.guildDao().upsertGuild(guild)
        db.guildDao().upsertMember(GuildMemberEntity("g_gone", "me_uid", "Me", 1_000L))
        // remoteGuilds does not contain "g_gone"

        val result = GuildRepository.reconcileMyGuilds(context)
        assertEquals(listOf("Old Squad"), result.dissolvedGuildNames)
        assertNull(db.guildDao().getGuild("g_gone"))
        assertTrue(db.guildDao().listMembers("g_gone").isEmpty())
    }

    @Test
    fun reconcileRemovesGuildWhenCurrentUserIsKicked() = runBlocking {
        val guild = GuildEntity("g_kick", "Elite Squad", "owner", "JEE", "Dropper", 900, 1_000L, "ELT234", 1_000L)
        db.guildDao().upsertGuild(guild)
        db.guildDao().upsertMember(GuildMemberEntity("g_kick", "me_uid", "Me", 1_000L))

        remoteGuilds["g_kick"] = guild
        remoteMembers["g_kick"] = listOf(GuildMemberEntity("g_kick", "owner", "Owner", 1_000L))

        val result = GuildRepository.reconcileMyGuilds(context)
        assertEquals(listOf("Elite Squad"), result.kickedGuildNames)
        assertNull(db.guildDao().getGuild("g_kick"))
        assertTrue(db.guildDao().listMembers("g_kick").isEmpty())
    }
}
