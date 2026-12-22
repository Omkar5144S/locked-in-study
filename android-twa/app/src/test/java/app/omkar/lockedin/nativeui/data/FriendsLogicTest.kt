package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.data.db.FriendEntity
import app.omkar.lockedin.data.db.PublicProfileEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

class FriendsLogicTest {

    @Test
    fun enqueueOpIsIdempotentForSameTypeAndTarget() {
        val first = QueuedFriendOp(FriendsLogic.OP_SEND_REQUEST, "uid_b", "{\"sentAt\":1}", 100L)
        val second = QueuedFriendOp(FriendsLogic.OP_SEND_REQUEST, "uid_b", "{\"sentAt\":2}", 200L)
        val other = QueuedFriendOp(FriendsLogic.OP_DECLINE_REQUEST, "uid_c", "{}", 150L)

        val queue = FriendsLogic.enqueueOp(listOf(first, other), second)
        assertEquals(2, queue.size)
        val updated = queue.first { it.targetUid == "uid_b" }
        assertEquals(200L, updated.createdAtMs)
        assertTrue(updated.payloadJson.contains("2"))
    }

    @Test
    fun acceptDeclineRemoveQueueOperationsTrackIndependently() {
        val accept = QueuedFriendOp(FriendsLogic.OP_ACCEPT_REQUEST, "u1", "{}", 1L)
        val decline = QueuedFriendOp(FriendsLogic.OP_DECLINE_REQUEST, "u2", "{}", 2L)
        val remove = QueuedFriendOp(FriendsLogic.OP_REMOVE_FRIEND, "u3", "{}", 3L)
        var queue = emptyList<QueuedFriendOp>()
        queue = FriendsLogic.enqueueOp(queue, accept)
        queue = FriendsLogic.enqueueOp(queue, decline)
        queue = FriendsLogic.enqueueOp(queue, remove)
        assertEquals(3, queue.size)
    }

    @Test
    fun compareTilesComputeExactDeltas() {
        val me = PublicProfileEntity("me", "Omkar", "OMK1", streak = 10, xp = 500, focusMinutes = 120, chaptersDone = 14, examTarget = "JEE 2028")
        val friend = PublicProfileEntity("f1", "Riya", "RIY1", streak = 7, xp = 620, focusMinutes = 120, chaptersDone = 10, examTarget = "JEE 2028")

        val tiles = FriendsLogic.computeCompareTiles(me, friend).associateBy { it.label }
        assertEquals("+3", tiles["Streak"]!!.deltaText)
        assertEquals(1, tiles["Streak"]!!.deltaSign)
        assertEquals("0", tiles["Focus today"]!!.deltaText)
        assertEquals(0, tiles["Focus today"]!!.deltaSign)
        assertEquals("-120", tiles["XP this week"]!!.deltaText)
        assertEquals(-1, tiles["XP this week"]!!.deltaSign)
        assertEquals("+4", tiles["Chapters done"]!!.deltaText)
        assertEquals("Same", tiles["Exam target"]!!.deltaText)
    }

    @Test
    fun weeklyChallengeWindowIsDstSafeAcrossSpringForward() {
        val ny = ZoneId.of("America/New_York")
        // Sunday March 8, 2026 (DST spring forward day in US)
        val sample = ZonedDateTime.of(2026, 3, 8, 12, 0, 0, 0, ny).toInstant().toEpochMilli()
        val window = FriendsLogic.computeCurrentWeekWindow(sample, ny)

        val start = Instant.ofEpochMilli(window.startMs).atZone(ny)
        val end = Instant.ofEpochMilli(window.endMs).atZone(ny)
        assertEquals(DayOfWeek.MONDAY, start.dayOfWeek)
        assertEquals(0, start.hour)
        assertEquals(0, start.minute)
        assertEquals(DayOfWeek.SUNDAY, end.dayOfWeek)
        assertEquals(23, end.hour)
        assertEquals(59, end.minute)
        assertTrue(window.endMs > window.startMs)
    }

    @Test
    fun leaderboardSortsByFocusDeltaDescending() {
        val me = PublicProfileEntity("me", "Omkar", "OMK1", focusMinutes = 150)
        val f1 = FriendEntity("f1", "Riya", "RIY1", focusMinutes = 200, isMutual = true)
        val f2 = FriendEntity("f2", "Kabir", "KAB1", focusMinutes = 90, isMutual = true)
        val baselines = mapOf("me" to 50, "f1" to 180, "f2" to 10)

        val board = FriendsLogic.computeLeaderboardEntries(me, listOf(f1, f2), emptyMap(), baselines)
        assertEquals("me", board[0].uid)
        assertEquals(100, board[0].deltaMinutes)
        assertEquals("f2", board[1].uid)
        assertEquals(80, board[1].deltaMinutes)
        assertEquals("f1", board[2].uid)
        assertEquals(20, board[2].deltaMinutes)
    }

    @Test
    fun whatsappNudgeUriContainsFriendNameAndInviteCode() {
        val uri = FriendsLogic.buildWhatsAppNudgeUrl("Riya", "OMK123")
        assertTrue(uri.startsWith("https://wa.me/?text="))
        assertTrue(uri.contains("Riya"))
        assertTrue(uri.contains("OMK123"))
    }
}
