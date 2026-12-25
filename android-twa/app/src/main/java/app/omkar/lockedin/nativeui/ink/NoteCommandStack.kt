package app.omkar.lockedin.nativeui.ink

/**
 * v3.4.1.4 G2: In-memory undo/redo command stack with save-point tracking.
 *
 * - [markSaved] records the current stack depth without clearing redo history.
 * - [undoToLastSave] pops commands back to [savePointIndex] and returns the popped commands
 *   in reverse-application order.
 * - Not persisted across app restarts (version snapshots handle disk recovery).
 */
class NoteCommandStack(private val maxDepth: Int = 100) {
    private val undoStack = mutableListOf<NoteCommand>()
    private val redoStack = mutableListOf<NoteCommand>()
    private var savePointIndex: Int = 0

    val undoSize: Int get() = undoStack.size
    val redoSize: Int get() = redoStack.size

    fun push(cmd: NoteCommand) {
        if (undoStack.size >= maxDepth) {
            undoStack.removeAt(0)
            savePointIndex = (savePointIndex - 1).coerceAtLeast(0)
        }
        undoStack.add(cmd)
        redoStack.clear()
    }

    fun undo(): NoteCommand? {
        if (undoStack.isEmpty()) return null
        val cmd = undoStack.removeAt(undoStack.lastIndex)
        redoStack.add(cmd)
        return cmd
    }

    fun redo(): NoteCommand? {
        if (redoStack.isEmpty()) return null
        val cmd = redoStack.removeAt(redoStack.lastIndex)
        undoStack.add(cmd)
        return cmd
    }

    /** Records the current undo stack depth as the last save point. Does NOT clear redoStack. */
    fun markSaved() {
        savePointIndex = undoStack.size
    }

    /**
     * Pops commands until [undoStack.size] == [savePointIndex] (clamped at 0), moving each
     * undone command to [redoStack]. Returns the undone commands in order to call [NoteCommand.reverse].
     */
    fun undoToLastSave(): List<NoteCommand> {
        val target = savePointIndex.coerceIn(0, undoStack.size)
        if (undoStack.size <= target) return emptyList()
        val undone = mutableListOf<NoteCommand>()
        while (undoStack.size > target) {
            val cmd = undoStack.removeAt(undoStack.lastIndex)
            redoStack.add(cmd)
            undone.add(cmd)
        }
        return undone
    }

    fun canUndo(): Boolean = undoStack.isNotEmpty()
    fun canRedo(): Boolean = redoStack.isNotEmpty()
    fun hasChangesSinceSave(): Boolean = undoStack.size > savePointIndex.coerceIn(0, undoStack.size)

    fun clear() {
        undoStack.clear()
        redoStack.clear()
        savePointIndex = 0
    }
}
