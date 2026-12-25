package app.omkar.lockedin.nativeui.ink

import app.omkar.lockedin.nativeui.ui.rooms.NoteDeck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class BacklinksTest {

    @Test
    fun findRelatedNotes_returnsSameChapterExcludingSelf_sortedNewestFirst() {
        val current = NoteDeck(deckId = "n0", title = "Rotational Motion", folderName = "Physics", updatedAtMs = 100L)
        val r1 = NoteDeck(deckId = "n1", title = "Torque Notes", folderName = "Physics", updatedAtMs = 200L)
        val r2 = NoteDeck(deckId = "n2", title = "Inertia Notes", folderName = "physics", updatedAtMs = 500L)
        val r3 = NoteDeck(deckId = "n3", title = "Rotational Motion", folderName = "Revision", updatedAtMs = 300L)
        val unrelated = NoteDeck(deckId = "n4", title = "Alkanes", folderName = "Chemistry", updatedAtMs = 999L)

        val related = BacklinksLogic.findRelatedNotes(current, listOf(current, r1, r2, r3, unrelated))
        assertEquals(3, related.size)
        assertEquals(listOf("n2", "n3", "n1"), related.map { it.deckId })
        assertFalse(related.any { it.deckId == "n0" || it.deckId == "n4" })
    }
}
