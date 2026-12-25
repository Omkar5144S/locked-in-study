package app.omkar.lockedin.nativeui.focus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionRetroPayloadTest {

    @Test
    fun payloadContainsExactExpectedKeysAndTypes() {
        val record = MicroRetroRecord(
            sessionId = "sess_12345",
            rating = MicroRetroRating.SOLID,
            note = "  Clean kinematics recall  ",
            timestampMs = 1_700_000_000_000L
        )
        val payload = record.toFirestoreMap()

        assertEquals(
            setOf("sessionId", "rating", "note", "timestamp"),
            payload.keys
        )
        assertEquals("sess_12345", payload["sessionId"])
        assertEquals("SOLID", payload["rating"])
        assertEquals("Clean kinematics recall", payload["note"])
        assertEquals(1_700_000_000_000L, payload["timestamp"])
    }

    @Test
    fun payloadTrimAndTruncateNoteToMaxChars() {
        val raw = "  " + "x".repeat(MicroRetroRecord.MAX_NOTE_CHARS + 50) + "  "
        val record = MicroRetroRecord(
            sessionId = "sess_limit",
            rating = MicroRetroRating.STUCK,
            note = raw,
            timestampMs = 42L
        )
        val payload = record.toFirestoreMap()
        val note = payload["note"] as String
        assertEquals(MicroRetroRecord.MAX_NOTE_CHARS, note.length)
        assertTrue(note.all { it == 'x' })
    }

    @Test
    fun collectionPathMatchesFirestoreRulesWildcardCollection() {
        assertEquals("session_retros", MicroRetroRecord.COLLECTION)
    }
}
