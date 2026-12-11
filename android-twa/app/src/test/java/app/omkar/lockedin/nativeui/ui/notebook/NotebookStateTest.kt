package app.omkar.lockedin.nativeui.ui.notebook

import app.omkar.lockedin.nativeui.ui.rooms.JoinPhase
import app.omkar.lockedin.nativeui.ui.rooms.NoteDeck
import app.omkar.lockedin.nativeui.ui.rooms.RoomsUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * R3 Step 1: the notebook must not recompose when room state changes.
 * These tests pin the projection contract that guarantees it.
 */
class NotebookStateTest {

    @Test
    fun roomOnlyChangesProduceEqualNotebookState() {
        val base = RoomsUiState()
        val busyLobby = base.copy(
            rooms = base.rooms,
            isLoadingDirectory = true,
            joinPhase = JoinPhase.CONNECTING_PEERS,
            chatInput = "hello",
            participants = emptyList(),
            roomRemainingSeconds = 42,
            roomTimerRunning = true,
            statusBanner = "Cloud sync retrying",
            syncErrorReason = "HTTP 403",
            connectionDiagnostics = "Auth uid=abcdef… bearer=true"
        )
        assertEquals(NotebookUiState.from(base), NotebookUiState.from(busyLobby))
    }

    @Test
    fun notebookChangesProduceDifferentNotebookState() {
        val base = RoomsUiState()
        val deck = NoteDeck(id = "deck-1", folderName = base.selectedFolder, title = "Electrostatics")
        val opened = base.copy(activeDeck = deck, isNotebookOpen = true)
        assertNotEquals(NotebookUiState.from(base), NotebookUiState.from(opened))
        assertEquals(deck, NotebookUiState.from(opened).activeDeck)
        assertEquals(true, NotebookUiState.from(opened).isNotebookOpen)
    }

    @Test
    fun defaultsMatchTheRoomStateDefaults() {
        val projected = NotebookUiState.from(RoomsUiState())
        assertEquals(RoomsUiState().folders, projected.folders)
        assertEquals(RoomsUiState().selectedFolder, projected.selectedFolder)
        assertEquals(RoomsUiState().notebookPreferences, projected.notebookPreferences)
    }
}
