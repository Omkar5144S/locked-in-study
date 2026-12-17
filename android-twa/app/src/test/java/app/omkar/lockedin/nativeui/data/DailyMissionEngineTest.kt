package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.nativeui.data.DailyMissionEngine.Inputs
import app.omkar.lockedin.nativeui.data.DailyMissionEngine.MissionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyMissionEngineTest {

    @Test
    fun `empty data still yields a focus mission within budget`() {
        val missions = Inputs().let { DailyMissionEngine.rank(it) }
        assertTrue(missions.isNotEmpty())
        assertEquals(MissionType.FOCUS, missions.first().type)
        assertTrue(missions.size <= DailyMissionEngine.MAX_MISSIONS)
        assertTrue(missions.all { it.estimateMinutes <= Inputs().availableMinutes })
    }

    @Test
    fun `zero or negative available minutes yields no missions`() {
        assertTrue(DailyMissionEngine.rank(Inputs(availableMinutes = 0)).isEmpty())
        assertTrue(DailyMissionEngine.rank(Inputs(availableMinutes = -5)).isEmpty())
    }

    @Test
    fun `exam proximity promotes timed PYQ over generic focus`() {
        val near = DailyMissionEngine.rank(Inputs(daysToExam = 2)).first()
        assertEquals(MissionType.PYQ_PRACTICE, near.type)
        assertTrue(near.title.contains(" Exam", true) || near.title.contains("Exam", true))

        val far = DailyMissionEngine.rank(Inputs(daysToExam = 20)).first()
        assertEquals(MissionType.FOCUS, far.type)
    }

    @Test
    fun `weak chapter outranks generic focus and carries a reason`() {
        val missions = DailyMissionEngine.rank(
            Inputs(weakChapters = listOf(DailyMissionEngine.ChapterStrength("Rotational Motion", "Physics", 0.35f)))
        )
        assertEquals(MissionType.WEAK_CHAPTER, missions.first().type)
        assertTrue(missions.first().reason.contains("35%"))
        assertTrue(missions.first().target.startsWith("pyq:"))
        assertTrue(missions.first().reasonHi.isNotBlank())
    }

    @Test
    fun `due cards are the first mission`() {
        val missions = DailyMissionEngine.rank(Inputs(dueCards = 12))
        assertEquals(MissionType.REVIEW, missions.first().type)
        assertTrue(missions.first().reason.contains("due") || missions.first().reason.contains("Spaced"))
        assertEquals("review", missions.first().target)
    }

    @Test
    fun `time budget clamps estimates and stops at three missions`() {
        val missions = DailyMissionEngine.rank(
            Inputs(dueCards = 20, weakChapters = listOf(DailyMissionEngine.ChapterStrength("EM Waves", "Physics", 0.4f)), availableMinutes = 30)
        )
        assertTrue(missions.size <= DailyMissionEngine.MAX_MISSIONS)
        assertTrue(missions.sumOf { it.estimateMinutes } <= 30)
        assertTrue(missions.all { it.estimateMinutes >= 3 })
    }

    @Test
    fun `tight budget keeps only the top mission`() {
        val missions = DailyMissionEngine.rank(Inputs(dueCards = 9, availableMinutes = 5))
        assertEquals(1, missions.size)
        assertEquals(5, missions.first().estimateMinutes)
        assertEquals(MissionType.REVIEW, missions.first().type)
    }

    @Test
    fun `recent notes create a continuity mission`() {
        val missions = DailyMissionEngine.rank(Inputs(recentNoteTitles = listOf("Electrostatics")))
        assertTrue(missions.any { it.type == MissionType.NOTES_CONTINUITY })
        assertEquals("note:Electrostatics", missions.first { it.type == MissionType.NOTES_CONTINUITY }.target)
    }

    @Test
    fun `heavy focus day suggests recovery`() {
        assertEquals(MissionType.REST, DailyMissionEngine.rank(Inputs(minutesToday = 150)).first().type)
    }

    @Test
    fun `ranking is deterministic for identical inputs`() {
        val inputs = Inputs(dueCards = 6, streakDays = 4, daysToExam = 9, availableMinutes = 45)
        assertEquals(DailyMissionEngine.rank(inputs), DailyMissionEngine.rank(inputs))
    }
}
