package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.data.db.GuildEntity
import app.omkar.lockedin.data.db.GuildMemberEntity
import app.omkar.lockedin.data.db.PublicProfileEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GuildLeaderboardTest {

    private val guild = GuildEntity(
        guildId = "g1",
        name = "JEE 2027",
        ownerUid = "u1",
        examTarget = "JEE",
        classLevel = "12",
        weeklyGoalMinutes = 1200,
        createdAt = 1_000L,
        inviteCode = "JEE234",
        lastSyncedAt = 1_000L
    )

    private fun profile(uid: String, name: String, focusMinutes: Int, lastSyncedAt: Long = 5_000L) =
        PublicProfileEntity(
            uid = uid,
            displayName = name,
            inviteCode = "TST123",
            streak = 3,
            xp = 150,
            focusMinutes = focusMinutes,
            chaptersDone = 4,
            examTarget = "JEE",
            classLevel = "12",
            lastSyncedAt = lastSyncedAt
        )

    @Test
    fun emptyGuildReturnsEmptyLeaderboard() {
        val rows = GuildLogic.computeLeaderboard(guild, emptyList(), emptyMap(), emptyMap(), "u1")
        assertTrue(rows.isEmpty())
    }

    @Test
    fun deltasComputedFromPublicProfilesAndBaselineAndSortedDesc() {
        val members = listOf(
            GuildMemberEntity("g1", "u1", "Arjun", 1_000L),
            GuildMemberEntity("g1", "u2", "Meera", 2_000L),
            GuildMemberEntity("g1", "u3", "Kabir", 3_000L)
        )
        val profiles = mapOf(
            "u1" to profile("u1", "Arjun", 500),
            "u2" to profile("u2", "Meera", 750),
            "u3" to profile("u3", "Kabir", 200)
        )
        val baselines = mapOf("u1" to 200, "u2" to 150, "u3" to 250)
        val rows = GuildLogic.computeLeaderboard(guild, members, profiles, baselines, myUid = "u1")

        assertEquals(3, rows.size)
        assertEquals("u2", rows[0].uid)
        assertEquals(600, rows[0].deltaMinutes)
        assertEquals("u1", rows[1].uid)
        assertEquals(300, rows[1].deltaMinutes)
        assertTrue(rows[1].isOwner)
        assertTrue(rows[1].isMe)
        assertEquals("u3", rows[2].uid)
        assertEquals(0, rows[2].deltaMinutes)
    }

    @Test
    fun inviteCodeExcludesConfusingCharacters() {
        repeat(50) {
            val code = GuildLogic.generateInviteCode()
            assertEquals(6, code.length)
            assertTrue(code.none { it in setOf('0', 'O', '1', 'I') })
        }
    }
}
