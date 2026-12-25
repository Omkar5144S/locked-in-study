package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Test

class CalendarDedupeTest {

    @Test
    fun dedupeEventsRemovesCrossAccountHolidayDuplicates() {
        val raw = listOf(
            CalendarSyncLogic.StudyEvent("Christmas", 60_000L, 120_000L),
            CalendarSyncLogic.StudyEvent("  christmas  ", 60_500L, 120_000L),
            CalendarSyncLogic.StudyEvent("CHRISTMAS", 61_000L, 120_000L),
            CalendarSyncLogic.StudyEvent("New Year's Day", 180_000L, 240_000L),
            CalendarSyncLogic.StudyEvent("new year's day", 180_500L, 240_000L)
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
            RawEvent("Christmas", 60_000L),
            RawEvent("Christmas", 60_000L),
            RawEvent("christmas ", 60_500L),
            RawEvent("Physics Mock", 120_000L),
            RawEvent("New Year's Day", 180_000L),
            RawEvent("New Year's Day", 180_000L),
            RawEvent("New Year's Day", 180_500L)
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
            CalendarSyncLogic.StudyEvent("Physics Class", 60_000L, 120_000L),
            CalendarSyncLogic.StudyEvent("Physics Class", 180_000L, 240_000L)
        )
        val result = CalendarSyncLogic.dedupeEvents(raw)
        assertEquals(2, result.size)
    }
}
