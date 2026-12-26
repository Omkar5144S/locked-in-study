package app.omkar.lockedin.nativeui.habits

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.util.Calendar

class SenseiSuggestionCacheTest {
    @Test
    fun cacheKeyIsStableWithinSameDayAndChangesNextDay() {
        val cal = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 26, 9, 0, 0) }
        val morningKey = SenseiSuggestionCache.keyForDate(SenseiSuggestionCache.dateKey(cal.timeInMillis))
        cal.set(Calendar.HOUR_OF_DAY, 21)
        val eveningKey = SenseiSuggestionCache.keyForDate(SenseiSuggestionCache.dateKey(cal.timeInMillis))
        assertEquals(morningKey, eveningKey)
        assertEquals("sensei_suggestion_20261226", morningKey)

        cal.add(Calendar.DAY_OF_YEAR, 1)
        val nextDayKey = SenseiSuggestionCache.keyForDate(SenseiSuggestionCache.dateKey(cal.timeInMillis))
        assertNotEquals(morningKey, nextDayKey)
    }

    @Test
    fun sanitizeTrimsNewlinesQuotesAndLength() {
        val cleaned = SenseiSuggestionCache.sanitizeSuggestion("  \"Revise\n   Rotational Motion today.\"  ")
        assertEquals("Revise Rotational Motion today.", cleaned)
    }
}
