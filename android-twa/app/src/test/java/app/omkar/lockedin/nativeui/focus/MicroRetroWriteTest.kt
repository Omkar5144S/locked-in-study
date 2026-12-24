package app.omkar.lockedin.nativeui.focus

import app.omkar.lockedin.nativeui.data.FirestoreDocCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MicroRetroWriteTest {

    @Test
    fun submitWritesExpectedPathAndTruncatesNoteTo200Chars() {
        var capturedPath = ""
        var capturedFields: Map<String, Any> = emptyMap()
        val controller = MicroRetroController(
            writer = { path, fields ->
                capturedPath = path
                capturedFields = fields
            },
            nowMs = { 123456789L }
        )

        val longNote = "a".repeat(260)
        val saved = controller.submit("uid-7", "sess-9", MicroRetroRating.PARTIAL, longNote)

        assertNotNull(saved)
        assertEquals("users/uid-7/session_retros/sess-9", capturedPath)
        assertEquals("sess-9", capturedFields["sessionId"])
        assertEquals("PARTIAL", capturedFields["rating"])
        assertEquals(200, (capturedFields["note"] as String).length)
        assertEquals(123456789L, capturedFields["timestamp"])
        assertFalse(controller.shouldShowFor("sess-9"))
        assertTrue(FirestoreDocCodec.COLLECTIONS.contains("session_retros"))
    }
}
