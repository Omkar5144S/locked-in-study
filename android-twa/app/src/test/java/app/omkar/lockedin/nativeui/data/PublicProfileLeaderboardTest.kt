package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.data.db.FriendEntity
import app.omkar.lockedin.data.db.PublicProfileEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class PublicProfileLeaderboardTest {

    @Test
    fun leaderboardUsesLivePublicProfileWhenPresentAndFallsBackToCachedFriend() {
        val me = PublicProfileEntity("me", "Omkar", "OMK1", focusMinutes = 100)
        val liveFriend = FriendEntity("f1", "Riya", "RIY1", focusMinutes = 30, isMutual = true)
        val cachedOnlyFriend = FriendEntity("f2", "Kabir", "KAB1", focusMinutes = 80, isMutual = true)

        val liveProfiles = mapOf(
            "f1" to PublicProfileEntity("f1", "Riya Live", "RIY1", focusMinutes = 200)
        )
        val baselines = mapOf("me" to 50, "f1" to 40, "f2" to 20)

        val board = FriendsLogic.computeLeaderboardEntries(
            myProfile = me,
            mutualFriends = listOf(liveFriend, cachedOnlyFriend),
            profilesByUid = liveProfiles,
            baselineMinutesByUid = baselines
        )

        // f1: 200 - 40 = 160 (live profile overrides stale FriendEntity.focusMinutes = 30)
        assertEquals("f1", board[0].uid)
        assertEquals("Riya Live", board[0].displayName)
        assertEquals(160, board[0].deltaMinutes)
        assertEquals(200, board[0].totalMinutes)

        // f2: 80 - 20 = 60 (falls back to cached FriendEntity.focusMinutes)
        assertEquals("f2", board[1].uid)
        assertEquals(60, board[1].deltaMinutes)
        assertEquals(80, board[1].totalMinutes)

        // me: 100 - 50 = 50
        assertEquals("me", board[2].uid)
        assertEquals(50, board[2].deltaMinutes)
    }
}
