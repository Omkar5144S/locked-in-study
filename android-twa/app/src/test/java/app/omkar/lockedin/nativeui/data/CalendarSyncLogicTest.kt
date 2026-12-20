package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarSyncLogicTest {
    @Test
    fun filtersStudyEventsAndSuggestsPrepSlot() {
        val events = listOf(
            CalendarSyncLogic.StudyEvent("Dentist appointment", 2_000_000L, 3_000_000L),
            CalendarSyncLogic.StudyEvent("Physics Lecture", 6_000_000L, 9_600_000L),
            CalendarSyncLogic.StudyEvent("Weekly Mock Test", 12_000_000L, 22_000_000L)
        )
        val filtered = CalendarSyncLogic.filterStudyEvents(events)
        assertEquals(2, filtered.size)
        assertTrue(filtered.none { it.title.contains("Dentist") })
        val suggestion = CalendarSyncLogic.suggestSlotBefore(events, nowMs = 1_000_000L, prepMinutes = 45)
        assertNotNull(suggestion)
        assertEquals("Physics Lecture", suggestion!!.forEvent)
        assertEquals(45, suggestion.suggestedMinutes)
    }
}
