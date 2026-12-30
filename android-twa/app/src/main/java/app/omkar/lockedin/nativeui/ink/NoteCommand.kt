package app.omkar.lockedin.nativeui.ink

import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import java.util.UUID

/**
 * Snapshot of the active page's mutable ink + block collections operated on by [NoteCommand].
 */
data class NoteCommandState(
    val strokes: List<SharedStroke>,
    val blocks: List<ExtraBlock>
)

/**
 * v3.4.1.4 G2: Unified reversible command log for strokes and blocks on the active page.
 * All mutations (single stroke, erase, block CRUD, bulk lasso/rect edit, snapshot restore)
 * flow through one undo/redo stack in [NoteCommandStack].
 */
sealed class NoteCommand {
    /** v3.5.0 G1: Canonical OIIX UUIDs for all strokes touched by this command. */
    open val affectedStrokeIds: List<UUID> get() = emptyList()

    abstract fun apply(state: NoteCommandState): NoteCommandState
    abstract fun reverse(state: NoteCommandState): NoteCommandState

    data class AddStroke(val stroke: SharedStroke) : NoteCommand() {
        override val affectedStrokeIds: List<UUID> get() = listOf(OiiXBinding.toUUID(stroke.id))

        override fun apply(state: NoteCommandState): NoteCommandState =
            state.copy(strokes = state.strokes.filterNot { it.id == stroke.id } + stroke)

        override fun reverse(state: NoteCommandState): NoteCommandState =
            state.copy(strokes = state.strokes.filterNot { it.id == stroke.id })
    }

    data class DeleteStroke(val strokeId: String, val stroke: SharedStroke) : NoteCommand() {
        override val affectedStrokeIds: List<UUID> get() = listOf(OiiXBinding.toUUID(strokeId))

        override fun apply(state: NoteCommandState): NoteCommandState =
            state.copy(strokes = state.strokes.filterNot { it.id == strokeId })

        override fun reverse(state: NoteCommandState): NoteCommandState =
            state.copy(strokes = state.strokes.filterNot { it.id == stroke.id } + stroke)
    }

    data class EraseStroke(val strokeId: String, val stroke: SharedStroke) : NoteCommand() {
        override val affectedStrokeIds: List<UUID> get() = listOf(OiiXBinding.toUUID(strokeId))

        override fun apply(state: NoteCommandState): NoteCommandState =
            state.copy(strokes = state.strokes.filterNot { it.id == strokeId })

        override fun reverse(state: NoteCommandState): NoteCommandState =
            state.copy(strokes = state.strokes.filterNot { it.id == stroke.id } + stroke)
    }

    data class PixelErase(
        val oldStroke: SharedStroke,
        val newStrokes: List<SharedStroke>
    ) : NoteCommand() {
        override val affectedStrokeIds: List<UUID>
            get() = (listOf(oldStroke) + newStrokes).map { OiiXBinding.toUUID(it.id) }.distinct()

        override fun apply(state: NoteCommandState): NoteCommandState {
            val idx = state.strokes.indexOfFirst { it.id == oldStroke.id }
            if (idx < 0) return state
            val next = state.strokes.toMutableList()
            next.removeAt(idx)
            next.addAll(idx, newStrokes)
            return state.copy(strokes = next)
        }

        override fun reverse(state: NoteCommandState): NoteCommandState {
            val newIds = newStrokes.mapTo(HashSet()) { it.id }
            val next = state.strokes.filterNot { it.id in newIds }.toMutableList()
            if (next.none { it.id == oldStroke.id }) next.add(oldStroke)
            return state.copy(strokes = next)
        }
    }

    /**
     * Exact-list stroke transition used for multi-stroke erase gestures, clear, hold-to-snap,
     * and bulk lasso/rectangle selection transforms/recolors/deletes as a single undo step.
     */
    data class BulkStrokeCommand(
        val oldStrokes: List<SharedStroke>,
        val newStrokes: List<SharedStroke>
    ) : NoteCommand() {
        override val affectedStrokeIds: List<UUID>
            get() = (oldStrokes + newStrokes).map { OiiXBinding.toUUID(it.id) }.distinct()

        override fun apply(state: NoteCommandState): NoteCommandState =
            state.copy(strokes = newStrokes)

        override fun reverse(state: NoteCommandState): NoteCommandState =
            state.copy(strokes = oldStrokes)
    }

    data class AddBlock(val block: ExtraBlock) : NoteCommand() {
        override val affectedStrokeIds: List<UUID> get() = block.strokeIds

        override fun apply(state: NoteCommandState): NoteCommandState =
            state.copy(blocks = state.blocks.filterNot { it.id == block.id } + block)

        override fun reverse(state: NoteCommandState): NoteCommandState =
            state.copy(blocks = state.blocks.filterNot { it.id == block.id })
    }

    data class DeleteBlock(val block: ExtraBlock) : NoteCommand() {
        override val affectedStrokeIds: List<UUID> get() = block.strokeIds

        override fun apply(state: NoteCommandState): NoteCommandState =
            state.copy(blocks = state.blocks.filterNot { it.id == block.id })

        override fun reverse(state: NoteCommandState): NoteCommandState =
            state.copy(blocks = state.blocks.filterNot { it.id == block.id } + block)
    }

    data class UpdateBlock(val old: ExtraBlock, val new: ExtraBlock) : NoteCommand() {
        override val affectedStrokeIds: List<UUID> get() = (old.strokeIds + new.strokeIds).distinct()

        override fun apply(state: NoteCommandState): NoteCommandState =
            state.copy(blocks = state.blocks.map { if (it.id == old.id) new else it })

        override fun reverse(state: NoteCommandState): NoteCommandState =
            state.copy(blocks = state.blocks.map { if (it.id == new.id) old else it })
    }

    /**
     * v3.4.1.4 G3: Replaces the entire active page state when restoring a version snapshot.
     * Restoring pushes one undoable command so the user can always undo back.
     */
    data class RestoreSnapshotCommand(
        val oldState: NoteCommandState,
        val newState: NoteCommandState
    ) : NoteCommand() {
        override val affectedStrokeIds: List<UUID>
            get() = (
                oldState.strokes.map { OiiXBinding.toUUID(it.id) } +
                    newState.strokes.map { OiiXBinding.toUUID(it.id) } +
                    oldState.blocks.flatMap { it.strokeIds } +
                    newState.blocks.flatMap { it.strokeIds }
                ).distinct()

        override fun apply(state: NoteCommandState): NoteCommandState = newState
        override fun reverse(state: NoteCommandState): NoteCommandState = oldState
    }

    /**
     * v3.6.2 G2: Shape snap / dwell-to-straighten undo command keeping [originalPoints]
     * and [originalRawPoints] verbatim so undo and SVG export can restore exact raw ink.
     */
    data class SnapShapeCommand(
        val oldStroke: SharedStroke,
        val newStroke: SharedStroke,
        val originalPoints: List<app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint> = oldStroke.points,
        val originalRawPoints: List<app.omkar.lockedin.nativeui.ui.rooms.InkPoint> = oldStroke.rawPoints
    ) : NoteCommand() {
        override val affectedStrokeIds: List<UUID>
            get() = listOf(OiiXBinding.toUUID(oldStroke.id), OiiXBinding.toUUID(newStroke.id)).distinct()

        override fun apply(state: NoteCommandState): NoteCommandState =
            state.copy(
                strokes = state.strokes.map { if (it.id == oldStroke.id) newStroke else it }
            )

        override fun reverse(state: NoteCommandState): NoteCommandState =
            state.copy(
                strokes = state.strokes.map {
                    if (it.id == newStroke.id) {
                        oldStroke.copy(points = originalPoints, rawPoints = originalRawPoints)
                    } else {
                        it
                    }
                }
            )
    }
}
