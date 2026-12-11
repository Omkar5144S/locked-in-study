package app.omkar.lockedin.nativeui.ui.notebook

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import app.omkar.lockedin.nativeui.ui.rooms.InkCrossFadeTransition
import app.omkar.lockedin.nativeui.ui.rooms.NoteDeck
import app.omkar.lockedin.nativeui.ui.rooms.NotesShelfLevel
import app.omkar.lockedin.nativeui.ui.rooms.NotesStorage
import app.omkar.lockedin.nativeui.ui.rooms.NotebookUserPreferences
import app.omkar.lockedin.nativeui.ui.rooms.RoomsUiState
import app.omkar.lockedin.nativeui.ui.rooms.SubjectFolderSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * R3 Step 1: notebook-owned state.
 *
 * The notebook no longer reads [RoomsUiState]: room directory/roster/timer changes can no
 * longer trigger notebook recomposition because this state only changes when a notebook
 * field changes ([from] is compared with `distinctUntilChanged` by the publisher).
 */
@Immutable
data class NotebookUiState(
    val folders: List<String> = NotesStorage.DEFAULT_FOLDERS,
    val selectedFolder: String = "Physics",
    val decks: List<NoteDeck> = emptyList(),
    val activeDeck: NoteDeck? = null,
    val notesShelfLevel: NotesShelfLevel = NotesShelfLevel.FOLDERS,
    val folderSummaries: List<SubjectFolderSummary> = emptyList(),
    val notebookPreferences: NotebookUserPreferences = NotebookUserPreferences(),
    val pinnedFormulaText: String? = null,
    val isNotebookOpen: Boolean = false,
    val isNotebookSettingsOpen: Boolean = false,
    val inkStatusMessage: String? = null,
    val inkCrossFade: InkCrossFadeTransition? = null,
    val ocrExtractedText: String? = null
) {
    companion object {
        /** Projects the notebook slice out of the room state until ownership moves fully (Step 1b). */
        fun from(roomState: RoomsUiState): NotebookUiState = NotebookUiState(
            folders = roomState.folders,
            selectedFolder = roomState.selectedFolder,
            decks = roomState.decks,
            activeDeck = roomState.activeDeck,
            notesShelfLevel = roomState.notesShelfLevel,
            folderSummaries = roomState.folderSummaries,
            notebookPreferences = roomState.notebookPreferences,
            pinnedFormulaText = roomState.pinnedFormulaText,
            isNotebookOpen = roomState.isNotebookOpen,
            isNotebookSettingsOpen = roomState.isNotebookSettingsOpen,
            inkStatusMessage = roomState.inkStatusMessage,
            inkCrossFade = roomState.inkCrossFade,
            ocrExtractedText = roomState.ocrExtractedText
        )
    }
}

/**
 * Owner of notebook state.
 *
 * Step 1b is staged: the UI and every reader now use this owner, while the notebook actions
 * still execute inside [app.omkar.lockedin.nativeui.ui.rooms.RoomsViewModel] (they share the
 * personal-stroke canvas with the room whiteboard). [publish] is the single write path until
 * those actions are moved here, so no caller can bypass the owner.
 */
class NotebookViewModel(application: Application) : AndroidViewModel(application) {

    private val _state = MutableStateFlow(NotebookUiState())
    val state: StateFlow<NotebookUiState> = _state.asStateFlow()

    /** Called by the room-state projection; ignores identical snapshots so rooms never recompose notes. */
    fun publish(next: NotebookUiState) {
        if (_state.value != next) _state.value = next
    }
}
