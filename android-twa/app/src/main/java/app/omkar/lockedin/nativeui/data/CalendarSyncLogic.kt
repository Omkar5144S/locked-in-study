package app.omkar.lockedin.nativeui.data

import android.content.Context
import android.provider.CalendarContract

/**
 * Milestone G6: Calendar-Sync Planner (read-only).
 * Detects class/exam/lecture events and suggests study slots before them.
 */
object CalendarSyncLogic {

    private val KEYWORDS = listOf(
        "class", "lecture", "exam", "test", "quiz", "mock",
        "physics", "chemistry", "maths", "mathematics", "biology", "coaching", "lab"
    )

    data class StudyEvent(
        val title: String,
        val startMs: Long,
        val endMs: Long
    )

    data class StudySlotSuggestion(
        val forEvent: String,
        val suggestedStartMs: Long,
        val suggestedMinutes: Int,
        val headline: String
    )

    fun isStudyRelated(title: String): Boolean {
        val lower = title.lowercase()
        return KEYWORDS.any { lower.contains(it) }
    }

    fun filterStudyEvents(events: List<StudyEvent>): List<StudyEvent> =
        events.filter { isStudyRelated(it.title) }.sortedBy { it.startMs }

    fun suggestSlotBefore(
        events: List<StudyEvent>,
        nowMs: Long = System.currentTimeMillis(),
        prepMinutes: Int = 45
    ): StudySlotSuggestion? {
        val next = filterStudyEvents(events).firstOrNull { it.startMs > nowMs } ?: return null
        val minsUntil = ((next.startMs - nowMs) / 60_000L).toInt()
        val slotMins = minOf(prepMinutes, minsUntil.coerceAtLeast(15))
        return StudySlotSuggestion(
            forEvent = next.title,
            suggestedStartMs = (next.startMs - slotMins * 60_000L).coerceAtLeast(nowMs),
            suggestedMinutes = slotMins,
            headline = "Next: ${next.title} · Suggested prep: ${slotMins}m before"
        )
    }

    /** v3.3.0.8.1 G2a: Dedupe device calendar events across multiple synced accounts by (title, startMinute). */
    fun dedupeEvents(events: List<StudyEvent>): List<StudyEvent> =
        dedupeByTitleAndStart(events, titleSelector = { it.title }, startSelector = { it.startMs })

    /** Shared read/write path dedupe helper: normalizes title and deduplicates by (title, startMinute). */
    fun <T> dedupeByTitleAndStart(
        events: List<T>,
        titleSelector: (T) -> String,
        startSelector: (T) -> Long
    ): List<T> = events.distinctBy { titleSelector(it).trim().lowercase() to (startSelector(it) / 60_000L) }

    fun readUpcomingEvents(context: Context, daysAhead: Int = 7): List<StudyEvent> = runCatching {
        val now = System.currentTimeMillis()
        val end = now + daysAhead * 24L * 60L * 60L * 1000L
        val projection = arrayOf(
            CalendarContract.Events.TITLE,
            CalendarContract.Events.DTSTART,
            CalendarContract.Events.DTEND
        )
        val selection = "${CalendarContract.Events.DTSTART} >= ? AND ${CalendarContract.Events.DTSTART} <= ?"
        val args = arrayOf(now.toString(), end.toString())
        val out = mutableListOf<StudyEvent>()
        context.contentResolver.query(
            CalendarContract.Events.CONTENT_URI,
            projection,
            selection,
            args,
            "${CalendarContract.Events.DTSTART} ASC"
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val title = cursor.getString(0).orEmpty()
                val start = cursor.getLong(1)
                val endMs = cursor.getLong(2).takeIf { it > start } ?: (start + 3_600_000L)
                if (title.isNotBlank()) out.add(StudyEvent(title, start, endMs))
            }
        }
        dedupeEvents(filterStudyEvents(out))
    }.getOrDefault(emptyList())
}
