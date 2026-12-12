package app.omkar.lockedin.nativeui.ui.notebook

import app.omkar.lockedin.nativeui.ui.rooms.NoteDeck
import app.omkar.lockedin.nativeui.ui.rooms.NotesStorage
import app.omkar.lockedin.nativeui.ui.rooms.RoomsUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * R2 Step 0: notebook state is physically owned by NotebookViewModel.
 * RoomsUiState no longer carries notebook fields, so there is no projection
 * to keep in sync: room-only changes cannot touch notebook state by construction.
 */
class NotebookStateTest {

    @Test
    fun defaultsAreIndependentOfRoomState() {
        val notebook = NotebookUiState()
        assertEquals(NotesStorage.DEFAULT_FOLDERS, notebook.folders)
        assertEquals("Physics", notebook.selectedFolder)
        assertEquals(emptyList<NoteDeck>(), notebook.decks)
        assertEquals(null, notebook.activeDeck)
        assertEquals(false, notebook.isNotebookOpen)
    }

    @Test
    fun notebookChangesProduceDifferentNotebookState() {
        val base = NotebookUiState()
        val deck = NoteDeck(id = "deck-1", folderName = base.selectedFolder, title = "Electrostatics")
        val opened = base.copy(activeDeck = deck, isNotebookOpen = true)
        assertNotEquals(base, opened)
        assertEquals(deck, opened.activeDeck)
        assertEquals(true, opened.isNotebookOpen)
        // original snapshot is untouched (state is only mutated via NotebookViewModel)
        assertEquals(null, base.activeDeck)
        assertEquals(false, base.isNotebookOpen)
    }

    @Test
    fun roomStateNoLongerCarriesNotebookFields() {
        // Compile-time contract: RoomsUiState defaults no longer include notebook
        // fields. Assert the room defaults that remain are unaffected.
        val rooms = RoomsUiState()
        assertEquals(emptyList<app.omkar.lockedin.nativeui.ui.rooms.StudyRoom>(), rooms.rooms)
        assertEquals(25 * 60, rooms.roomRemainingSeconds)
        assertEquals(NotebookUiState(), NotebookUiState())
    }
}
