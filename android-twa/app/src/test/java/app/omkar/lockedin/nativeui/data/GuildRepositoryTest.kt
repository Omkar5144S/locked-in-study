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
class GuildRepositoryTest {
    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private val guilds = mutableMapOf<String, GuildEntity>()
    private val members = mutableMapOf<String, MutableList<GuildMemberEntity>>()
    private val invites = mutableMapOf<String, GuildInviteEntity>()

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("lockedin_guilds_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        GuildRepository.dbOverride = db
        GuildRepository.isOfflineOverride = { false }
        GuildRepository.currentUidOverride = { "owner_uid" }
        guilds.clear()
        members.clear()
        invites.clear()
        GuildRepository.remoteClientOverride = object : GuildRemoteClient {
            override suspend fun createGuild(guild: GuildEntity, creatorMember: GuildMemberEntity, invite: GuildInviteEntity): Result<Unit> {
                guilds[guild.guildId] = guild
                members.getOrPut(guild.guildId) { mutableListOf() }.apply {
                    removeAll { it.uid == creatorMember.uid }
                    add(creatorMember)
                }
                invites[invite.code] = invite
                return Result.success(Unit)
            }
            override suspend fun resolveInvite(code: String): Result<GuildInviteEntity?> = Result.success(invites[code])
            override suspend fun getGuild(guildId: String): Result<GuildEntity?> = Result.success(guilds[guildId])
            override suspend fun listMembers(guildId: String): Result<List<GuildMemberEntity>> =
                Result.success(members[guildId].orEmpty().toList())
            override suspend fun addMember(member: GuildMemberEntity, joinedViaCode: String?): Result<Unit> {
                members.getOrPut(member.guildId) { mutableListOf() }.apply {
                    removeAll { it.uid == member.uid }
                    add(member)
                }
                return Result.success(Unit)
            }
            override suspend fun deleteMember(guildId: String, uid: String): Result<Unit> {
                members[guildId]?.removeAll { it.uid == uid }
                return Result.success(Unit)
            }
            override suspend fun deleteGuildBatch(guildId: String, memberUids: List<String>, inviteCode: String): Result<Unit> {
                guilds.remove(guildId)
                members.remove(guildId)
                invites.remove(inviteCode)
                return Result.success(Unit)
            }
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
    fun createGuildIsIdempotentWithSameIdAndCode() = runBlocking {
        val first = GuildRepository.createGuild(
            context, "Physics Guild", GuildExamTarget.JEE, "12", 1800,
            guildIdOverride = "g_fixed", inviteCodeOverride = "ABC234"
        )
        val second = GuildRepository.createGuild(
            context, "Physics Guild", GuildExamTarget.JEE, "12", 1800,
            guildIdOverride = "g_fixed", inviteCodeOverride = "ABC234"
        )
        assertTrue(first is GuildActionResult.Success)
        assertTrue(second is GuildActionResult.Success)
        assertEquals(1, GuildRepository.listMyGuilds(context).size)
        assertEquals(1, GuildRepository.listMembers(context, "g_fixed").size)
    }

    @Test
    fun joinResolvesCodeAndRejectsFullGuild() = runBlocking {
        val created = (GuildRepository.createGuild(
            context, "NEET Squad", GuildExamTarget.NEET, "12", 600,
            guildIdOverride = "g_full", inviteCodeOverride = "NEE234"
        ) as GuildActionResult.Success).data

        // Fill up to 20 members
        val list = members.getOrPut(created.guildId) { mutableListOf() }
        for (i in 2..20) {
            list.add(GuildMemberEntity(created.guildId, "u$i", "M$i", i.toLong()))
        }

        GuildRepository.currentUidOverride = { "u_overflow" }
        val res = GuildRepository.joinGuild(context, "NEE234", "Late")
        assertTrue(res is GuildActionResult.Error)
        assertEquals("GUILD_FULL", (res as GuildActionResult.Error).code)
    }

    @Test
    fun leaveOwnAndOwnerKickAndDissolvePermissions() = runBlocking {
        val guild = (GuildRepository.createGuild(
            context, "Top Rankers", GuildExamTarget.JEE, "Dropper", 900,
            guildIdOverride = "g_perm", inviteCodeOverride = "TOP234"
        ) as GuildActionResult.Success).data

        // Member joins
        GuildRepository.currentUidOverride = { "mem_1" }
        assertTrue(GuildRepository.joinGuild(context, "TOP234", "Riya") is GuildActionResult.Success)

        // Non-owner cannot kick or dissolve
        val kickDenied = GuildRepository.kickMember(context, guild.guildId, "owner_uid")
        assertTrue(kickDenied is GuildActionResult.Error)
        assertEquals("NOT_OWNER", (kickDenied as GuildActionResult.Error).code)
        val dissolveDenied = GuildRepository.dissolveGuild(context, guild.guildId)
        assertTrue(dissolveDenied is GuildActionResult.Error)
        assertEquals("NOT_OWNER", (dissolveDenied as GuildActionResult.Error).code)

        // Member leaves own
        assertTrue(GuildRepository.leaveGuild(context, guild.guildId) is GuildActionResult.Success)

        // Rejoin & owner kicks
        assertTrue(GuildRepository.joinGuild(context, "TOP234", "Riya") is GuildActionResult.Success)
        GuildRepository.currentUidOverride = { "owner_uid" }
        assertTrue(GuildRepository.kickMember(context, guild.guildId, "mem_1") is GuildActionResult.Success)

        // Owner cannot leave without dissolving
        val ownerLeave = GuildRepository.leaveGuild(context, guild.guildId)
        assertTrue(ownerLeave is GuildActionResult.Error)
        assertEquals("OWNER_MUST_DISSOLVE", (ownerLeave as GuildActionResult.Error).code)

        // Owner dissolves
        assertTrue(GuildRepository.dissolveGuild(context, guild.guildId) is GuildActionResult.Success)
        assertNull(GuildRepository.getGuild(context, guild.guildId))
    }

    @Test
    fun queueAllowlistEnforcesGuildCollectionsOnly() {
        assertTrue(GuildLogic.isAllowedQueueCollection("guilds"))
        assertTrue(GuildLogic.isAllowedQueueCollection("guild_invites"))
        assertTrue(GuildLogic.isAllowedQueueCollection("guilds/g123/members"))
        val kept = GuildLogic.enqueueOp(
            emptyList(),
            QueuedGuildOp(GuildLogic.OP_CREATE, "forbidden_collection", "x", "{}", 1L)
        )
        assertTrue(kept.isEmpty())
    }
}
