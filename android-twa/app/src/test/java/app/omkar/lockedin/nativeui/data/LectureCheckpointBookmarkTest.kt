package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LectureCheckpointBookmarkTest {

    @Test
    fun formatsTimestampsAndBookmarkLabels() {
        assertEquals("1:12:40", LectureCheckpointBookmarkLogic.formatTimestamp(4360))
        assertEquals("3:05", LectureCheckpointBookmarkLogic.formatTimestamp(185))
        assertEquals(
            "1:12:40 — Angular momentum conservation",
            LectureCheckpointBookmarkLogic.formatBookmarkLabel("1:12:40", "Angular momentum conservation")
        )
    }

    @Test
    fun buildsAndParsesOptionalSingleLineDoubt() {
        val note = LectureCheckpointBookmarkLogic.buildCheckpointNote(
            elapsedLabel = "1:12:40",
            topic = "Angular momentum conservation",
            pendingDoubt = "Why is external torque zero\nin rolling?"
        )
        val (label, doubt) = LectureCheckpointBookmarkLogic.parsePrompt(note)
        assertEquals("1:12:40 — Angular momentum conservation", label)
        assertEquals("Why is external torque zero in rolling?", doubt)

        val (plainLabel, plainDoubt) = LectureCheckpointBookmarkLogic.parsePrompt("1:12:40 — Rolling")
        assertEquals("1:12:40 — Rolling", plainLabel)
        assertNull(plainDoubt)
    }

    @Test
    fun latestCheckpointPicksHighestTimestamp() {
        val cp1 = LectureCheckpoint("1", "2026-12-25", "Physics", "10:00", "A", 100L)
        val cp2 = LectureCheckpoint("2", "2026-12-25", "Physics", "1:12:40", "B", 500L)
        val cp3 = LectureCheckpoint("3", "2026-12-25", "Maths", "20:00", "C", 250L)
        assertEquals("2", LectureCheckpointBookmarkLogic.latestCheckpoint(listOf(cp1, cp2, cp3))?.id)
        assertNull(LectureCheckpointBookmarkLogic.latestCheckpoint(emptyList()))
    }
}
