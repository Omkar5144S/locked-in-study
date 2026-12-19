package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternSpotterLogicTest {

    private val dayMs = 24L * 60L * 60L * 1000L
    private val now = 1_800_000_000_000L

    private fun mistake(
        subject: String,
        errorClass: MistakeErrorClass,
        daysAgo: Int,
        resolved: Boolean = false,
        note: String = "note"
    ) = FlaggedMistakeEntry(
        dateKey = "2026-12-19",
        subject = subject,
        note = note,
        timestampMs = now - daysAgo * dayMs,
        isResolved = resolved,
        errorClass = errorClass
    )

    @Test
    fun thresholdIsThree() {
        val two = listOf(
            mistake("Physics", MistakeErrorClass.SILLY_MISTAKE, 1),
            mistake("Physics", MistakeErrorClass.SILLY_MISTAKE, 2)
        )
        assertNull(PatternSpotterLogic.computePattern(two, now))

        val three = two + mistake("Physics", MistakeErrorClass.SILLY_MISTAKE, 3)
        assertEquals(3, PatternSpotterLogic.computePattern(three, now)!!.count)
    }

    @Test
    fun strongestPatternWins() {
        val rows = listOf(
            mistake("Physics", MistakeErrorClass.SILLY_MISTAKE, 1),
            mistake("Physics", MistakeErrorClass.SILLY_MISTAKE, 2),
            mistake("Physics", MistakeErrorClass.SILLY_MISTAKE, 3),
            mistake("Maths", MistakeErrorClass.FORGOT_FORMULA, 1),
            mistake("Maths", MistakeErrorClass.FORGOT_FORMULA, 2),
            mistake("Maths", MistakeErrorClass.FORGOT_FORMULA, 3),
            mistake("Maths", MistakeErrorClass.FORGOT_FORMULA, 4)
        )
        val pattern = PatternSpotterLogic.computePattern(rows, now)!!
        assertEquals("Maths", pattern.subject)
        assertEquals(MistakeErrorClass.FORGOT_FORMULA, pattern.errorClass)
        assertEquals(4, pattern.count)
    }

    @Test
    fun oldAndResolvedMistakesIgnored() {
        val rows = listOf(
            mistake("Physics", MistakeErrorClass.CONCEPT, 8),
            mistake("Physics", MistakeErrorClass.CONCEPT, 9),
            mistake("Physics", MistakeErrorClass.CONCEPT, 10),
            mistake("Physics", MistakeErrorClass.CONCEPT, 1, resolved = true),
            mistake("Physics", MistakeErrorClass.CONCEPT, 2, resolved = true),
            mistake("Physics", MistakeErrorClass.CONCEPT, 3, resolved = true)
        )
        assertNull(PatternSpotterLogic.computePattern(rows, now))
    }

    @Test
    fun dismissedThisWeekHidesButNextWeekShows() {
        val rows = (1..3).map { mistake("Physics", MistakeErrorClass.TIME_PRESSURE, it) }
        val thisWeek = PatternSpotterLogic.cacheKey(now)
        assertNull(PatternSpotterLogic.shouldShow(rows, now, setOf(thisWeek)))
        assertTrue(PatternSpotterLogic.shouldShow(rows, now, emptySet()) != null)
        val nextWeek = PatternSpotterLogic.cacheKey(now + 7 * dayMs)
        assertTrue(nextWeek != thisWeek)
        val nextWeekRows = (1..3).map { mistake("Physics", MistakeErrorClass.TIME_PRESSURE, it) }
            .map { it.copy(timestampMs = it.timestampMs + 7 * dayMs) }
        assertTrue(
            PatternSpotterLogic.shouldShow(nextWeekRows, now + 7 * dayMs, setOf(thisWeek)) != null
        )
    }

    @Test
    fun cacheKeyIsStableWithinWeek() {
        assertEquals(PatternSpotterLogic.cacheKey(now), PatternSpotterLogic.cacheKey(now + dayMs))
    }
}
