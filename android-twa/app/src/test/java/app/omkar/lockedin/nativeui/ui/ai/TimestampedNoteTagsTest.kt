package app.omkar.lockedin.nativeui.ui.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimestampedNoteTagsTest {

    @Test
    fun legacyFourFieldNotesDecodeWithNullTag() {
        val legacy = "n1|125.5|1700000000000|Torque \\| angular momentum\\ncheck"
        val decoded = TimestampedNotesStore.decode(legacy)
        assertEquals(1, decoded.size)
        assertEquals("n1", decoded[0].id)
        assertEquals(125.5f, decoded[0].second, 0.001f)
        assertEquals("Torque | angular momentum\ncheck", decoded[0].text)
        assertNull(decoded[0].tag)
    }

    @Test
    fun taggedNotesRoundTripCompatibly() {
        val notes = listOf(
            TimestampedNote("1", "vid1", 42f, "F = ma", 100L, NoteTag.FORMULA),
            TimestampedNote("2", "vid1", 90f, "Watch sign | units", 200L, NoteTag.TRAP),
            TimestampedNote("3", "vid1", 15f, "Revisit proof", 300L, null)
        )
        val encoded = TimestampedNotesStore.encode(notes)
        val decoded = TimestampedNotesStore.decode(encoded)

        assertEquals(3, decoded.size)
        // Sorted by second ascending
        assertEquals("3", decoded[0].id)
        assertNull(decoded[0].tag)
        assertEquals("1", decoded[1].id)
        assertEquals(NoteTag.FORMULA, decoded[1].tag)
        assertEquals("2", decoded[2].id)
        assertEquals("Watch sign | units", decoded[2].text)
        assertEquals(NoteTag.TRAP, decoded[2].tag)
    }

    @Test
    fun autoPauseTriggersOnlyOnFirstCharacterWhilePlaying() {
        assertTrue(TimestampedNoteLogic.shouldAutoPauseOnDraftChange("", "F", isVideoPlaying = true))
        assertFalse(TimestampedNoteLogic.shouldAutoPauseOnDraftChange("F", "Fo", isVideoPlaying = true))
        assertFalse(TimestampedNoteLogic.shouldAutoPauseOnDraftChange("", "F", isVideoPlaying = false))
        assertFalse(TimestampedNoteLogic.shouldAutoPauseOnDraftChange("abc", "", isVideoPlaying = true))
    }

    @Test
    fun createNoteUsesTagLabelWhenDraftBlankAndRejectsEmptyUntagged() {
        assertNull(
            TimestampedNoteLogic.createNote("v1", 10f, "   ", null, 1L, "id0")
        )
        val tagOnly = TimestampedNoteLogic.createNote("v1", -5f, "  ", NoteTag.REVISE, 2L, "id1")
        assertEquals("Revise", tagOnly?.text)
        assertEquals(NoteTag.REVISE, tagOnly?.tag)
        assertEquals(0f, tagOnly?.second ?: -1f, 0.001f)
    }
}
