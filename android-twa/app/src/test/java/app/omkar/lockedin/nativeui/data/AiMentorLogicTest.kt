package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Test

class AiMentorLogicTest {

    @Test
    fun strategyLogicTest_followsExactPriorityOrder() {
        // 1. dueCards > 10 wins over everything
        assertEquals(
            "Review 3 due cards now — 5 min",
            AiMentorLogic.localStrategy(
                AiMentorLogic.Inputs(
                    dueCards = 12,
                    weakChapterName = "Kinematics",
                    weakChapterAccuracyPct = 30,
                    nextSyllabusChapter = "Optics",
                    streakDays = 10,
                    minutesToday = 10
                )
            )
        )

        // 2. weak chapter accuracy < 50%
        assertEquals(
            "Focus on Kinematics — accuracy 42%",
            AiMentorLogic.localStrategy(
                AiMentorLogic.Inputs(
                    dueCards = 5,
                    weakChapterName = "Kinematics",
                    weakChapterAccuracyPct = 42,
                    nextSyllabusChapter = "Optics",
                    streakDays = 10,
                    minutesToday = 10
                )
            )
        )

        // 3. next syllabus chapter
        assertEquals(
            "Next: Electrostatics from syllabus",
            AiMentorLogic.localStrategy(
                AiMentorLogic.Inputs(
                    dueCards = 2,
                    weakChapterName = "Kinematics",
                    weakChapterAccuracyPct = 65,
                    nextSyllabusChapter = "Electrostatics",
                    streakDays = 10,
                    minutesToday = 10
                )
            )
        )

        // 4. streak >= 7 and minutesToday < target
        assertEquals(
            "10 more min keeps your streak",
            AiMentorLogic.localStrategy(
                AiMentorLogic.Inputs(
                    dueCards = 0,
                    streakDays = 7,
                    minutesToday = 20,
                    dailyTargetMinutes = 60
                )
            )
        )

        // 5. minutesToday >= 60
        assertEquals(
            "You're done. Rest or review.",
            AiMentorLogic.localStrategy(
                AiMentorLogic.Inputs(
                    dueCards = 0,
                    streakDays = 2,
                    minutesToday = 65
                )
            )
        )

        // 6. default fallback
        assertEquals(
            "Start a 25-min session",
            AiMentorLogic.localStrategy(AiMentorLogic.Inputs())
        )
    }

    @Test
    fun dismissedKey_isScopedPerDateKey() {
        assertEquals("ai_mentor_dismissed_2026-12-20", AiMentorLogic.dismissedKey("2026-12-20"))
    }
}
