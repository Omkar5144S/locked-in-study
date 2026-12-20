package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.data.db.PyqAttemptEntity
import app.omkar.lockedin.data.db.SessionEntity

/**
 * Milestone G2: Session Replay.
 * Builds a chronological timeline of focus, questions, mistakes, and breaks for a session.
 */
object SessionReplayLogic {

    enum class SegmentType { FOCUS, BREAK, QUESTION, MISTAKE, PARKED }

    data class Segment(
        val startMs: Long,
        val endMs: Long,
        val type: SegmentType,
        val label: String
    )

    data class Replay(
        val sessionId: String,
        val subject: String,
        val totalMinutes: Int,
        val segments: List<Segment>
    )

    fun buildReplay(
        session: SessionEntity,
        attempts: List<PyqAttemptEntity>,
        parkedLabels: List<String> = emptyList()
    ): Replay {
        val durationMs = session.minutes.coerceAtLeast(1) * 60_000L
        val endMs = session.timestampMs
        val startMs = (endMs - durationMs).coerceAtLeast(0L)
        val inRange = attempts
            .filter { it.timestampMs in startMs..endMs }
            .sortedBy { it.timestampMs }

        val segments = mutableListOf<Segment>()
        var cursor = startMs
        inRange.forEach { a ->
            val qStart = (a.timestampMs - a.timeMs.coerceAtLeast(1000L)).coerceAtLeast(cursor)
            if (qStart > cursor) {
                segments += Segment(cursor, qStart, SegmentType.FOCUS, "Focus")
            }
            val type = if (a.correct) SegmentType.QUESTION else SegmentType.MISTAKE
            val label = "${a.chapter}: ${if (a.correct) "Correct" else "Mistake"} (${a.timeMs / 1000L}s)"
            segments += Segment(qStart, a.timestampMs.coerceAtLeast(qStart + 1000L), type, label)
            cursor = a.timestampMs.coerceAtLeast(cursor)
        }
        if (cursor < endMs) {
            segments += Segment(cursor, endMs, SegmentType.FOCUS, "Focus")
        }
        parkedLabels.forEach { parked ->
            segments += Segment(endMs, endMs, SegmentType.PARKED, "Parked: $parked")
        }
        return Replay(
            sessionId = session.id,
            subject = session.subject,
            totalMinutes = session.minutes,
            segments = segments
        )
    }
}
