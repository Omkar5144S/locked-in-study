package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Test

class CalendarDedupeTest {

    @Test
    fun dedupeEventsRemovesCrossAccountHolidayDuplicates() {
        val raw = listOf(
            CalendarSyncLogic.StudyEvent("Christmas", 1000L, 2000L),
            CalendarSyncLogic.StudyEvent("  christmas  ", 1000L, 2000L),
            CalendarSyncLogic.StudyEvent("CHRISTMAS", 1000L, 2000L),
            CalendarSyncLogic.StudyEvent("New Year's Day", 5000L, 6000L),
            CalendarSyncLogic.StudyEvent("new year's day", 5000L, 6000L)
        )
        val result = CalendarSyncLogic.dedupeEvents(raw)
        assertEquals(2, result.size)
        assertEquals("Christmas", result[0].title)
        assertEquals("New Year's Day", result[1].title)
    }

    @Test
    fun dedupeByTitleAndStartCoversDeviceCalendarReadPath() {
        data class RawEvent(val title: String, val beginMs: Long)
        val rows = listOf(
            RawEvent("Christmas", 1000L),
            RawEvent("Christmas", 1000L),
            RawEvent("christmas ", 1000L),
            RawEvent("Physics Mock", 3000L),
            RawEvent("New Year's Day", 5000L),
            RawEvent("New Year's Day", 5000L),
            RawEvent("New Year's Day", 5000L)
        )
        val deduped = CalendarSyncLogic.dedupeByTitleAndStart(
            events = rows,
            titleSelector = { it.title },
            startSelector = { it.beginMs }
        )
        assertEquals(3, deduped.size)
        assertEquals(listOf("Christmas", "Physics Mock", "New Year's Day"), deduped.map { it.title })
    }

    @Test
    fun dedupeKeepsSameTitleAtDifferentTimes() {
        val raw = listOf(
            CalendarSyncLogic.StudyEvent("Physics Class", 1000L, 2000L),
            CalendarSyncLogic.StudyEvent("Physics Class", 9000L, 10000L)
        )
        val result = CalendarSyncLogic.dedupeEvents(raw)
        assertEquals(2, result.size)
    }
}
