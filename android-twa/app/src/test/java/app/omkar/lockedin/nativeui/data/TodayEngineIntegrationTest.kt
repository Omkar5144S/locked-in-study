package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.nativeui.data.DailyMissionEngine.MissionType
import app.omkar.lockedin.nativeui.data.GlobalSearchEngine.ResultType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TodayEngineIntegrationTest {

    @Test
    fun `today snapshot assembles countdown missions and continuity`() {
        val snapshot = TodaySnapshot.build(
            streakDays = 5,
            minutesToday = 10,
            dueCards = 8,
            weakChapters = listOf(TodaySnapshot.WeakChapter("Thermodynamics", "Physics", 42)),
            daysToExam = 40,
            examLabel = "JEE Main",
            recentNotes = listOf(
                TodaySnapshot.RecentNote("deck_1", "Organic Reactions", 0, "Gauss law notes")
            )
        )
        assertEquals("40 days to JEE Main", snapshot.examHeadline)
        assertEquals(8, snapshot.dueCards)
        assertEquals(MissionType.REVIEW, snapshot.missions.first().type)
        assertTrue(snapshot.missions.any { it.type == MissionType.WEAK_CHAPTER })
        assertEquals(listOf(TodaySnapshot.RecentNote("deck_1", "Organic Reactions", 0, "Gauss law notes")), snapshot.recentNotes)
        assertEquals(listOf("Physics: Thermodynamics"), snapshot.weakChapterLabels)
    }

    @Test
    fun `command index carries notes pyqs decks videos and settings commands`() {
        val source = CommandIndex.Source(
            notes = listOf(CommandIndex.Entry("n1", "Electrostatics", "Gauss law")),
            pyqs = listOf(CommandIndex.Entry("p1", "Rotational Motion PYQ")),
            decks = listOf(CommandIndex.Entry("d1", "Formula deck")),
            videos = listOf(CommandIndex.Entry("v1", "Kinematics lecture")),
            recentIds = listOf("d1")
        )
        val items = CommandIndex.build(source)
        assertTrue(items.any { it.type == ResultType.NOTE })
        assertTrue(items.any { it.type == ResultType.PYQ })
        assertTrue(items.any { it.type == ResultType.DECK })
        assertTrue(items.any { it.type == ResultType.VIDEO })
        assertTrue(items.any { it.type == ResultType.COMMAND })
        val ranked = GlobalSearchEngine.rank("doubt", items, recentIds = source.recentIds)
        assertTrue(ranked.any { it.item.payload == "action:doubt" })
    }

    @Test
    fun `todays three notification respects quiet hours and target`() {
        val quiet = TodaysThreeLogic.QuietHours(22, 6)
        assertTrue(TodaysThreeLogic.isQuietHour(23, quiet))
        assertTrue(TodaysThreeLogic.isQuietHour(2, quiet))
        assertFalse(TodaysThreeLogic.isQuietHour(9, quiet))
        assertFalse(TodaysThreeLogic.isQuietHour(23, null))
        assertFalse(TodaysThreeLogic.canSend(true, quiet, 23))

        val snapshot = TodaySnapshot.build(dueCards = 3, daysToExam = 4, examLabel = "NEET")
        val (title, body) = TodaysThreeLogic.notificationText(snapshot)
        assertTrue(title.startsWith("Today's 3"))
        assertTrue(body.contains("missions ready"))
    }
}
