package app.omkar.lockedin.nativeui.ui.ai.mastery

import app.omkar.lockedin.nativeui.data.DailyMissionEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MasteryMissionIntegrationTest {

    @Test fun inputsBridgeMapsDueAndWeakChapters() {
        val inputs = MasteryMissionBridge.inputs(
            dueCards = 12,
            weakChapters = listOf(DailyMissionEngine.ChapterStrength("Ray Optics", "Physics", 0.42f)),
            recentNoteTitles = listOf("Optics revision")
        )
        assertEquals(12, inputs.dueCards)
        assertEquals("Ray Optics", inputs.weakChapters[0].chapter)
        assertEquals(listOf("Optics revision"), inputs.recentNoteTitles)
    }

    @Test fun rankedMasteryMissionsSurfaceReviewAndWeakChapter() {
        val inputs = MasteryMissionBridge.inputs(
            dueCards = 10,
            weakChapters = listOf(DailyMissionEngine.ChapterStrength("Ray Optics", "Physics", 0.40f)),
            recentNoteTitles = listOf("Optics")
        )
        val missions = MasteryMissionBridge.rankedMasteryMissions(inputs)
        val types = missions.map { it.type }.toSet()
        assertTrue(DailyMissionEngine.MissionType.REVIEW in types)
        assertTrue(DailyMissionEngine.MissionType.WEAK_CHAPTER in types)
        assertTrue(missions.all { it.type != DailyMissionEngine.MissionType.FOCUS })
    }

    @Test fun deterministicRanking() {
        val inputs = MasteryMissionBridge.inputs(
            dueCards = 7,
            weakChapters = listOf(DailyMissionEngine.ChapterStrength("Waves", "Physics", 0.55f)),
            recentNoteTitles = emptyList(),
            minutesToday = 20,
            streakDays = 3
        )
        val first = MasteryMissionBridge.rankedMasteryMissions(inputs)
        val second = MasteryMissionBridge.rankedMasteryMissions(inputs)
        assertEquals(first, second)
    }

    @Test fun zeroBudgetYieldsNoMissions() {
        val inputs = MasteryMissionBridge.inputs(
            dueCards = 5,
            weakChapters = emptyList(),
            recentNoteTitles = emptyList(),
            availableMinutes = 0
        )
        assertTrue(MasteryMissionBridge.rankedMasteryMissions(inputs).isEmpty())
    }
}
