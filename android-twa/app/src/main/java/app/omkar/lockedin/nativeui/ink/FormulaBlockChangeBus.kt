package app.omkar.lockedin.nativeui.ink

import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.util.UUID

/**
 * v3.5.0 G1: Structured formula change event carrying bound OIIX stroke IDs.
 */
data class FormulaBlockChangeEvent(
    val blockId: String? = null,
    val strokeIds: List<UUID> = emptyList()
)

/**
 * v3.4.1.3 G2 + v3.5.0 G1: Process-local change bus emitted whenever any [ExtraBlock.FormulaBlock]
 * is added, updated, deleted, or undone so Formula Sprint reloads reactively.
 * Exposes both legacy [events] (`Unit`) and stroke-ID-bound [blockEvents].
 */
object FormulaBlockChangeBus {
    private val _events = MutableSharedFlow<Unit>(extraBufferCapacity = 16)
    val events: SharedFlow<Unit> = _events.asSharedFlow()

    private val _blockEvents = MutableSharedFlow<FormulaBlockChangeEvent>(extraBufferCapacity = 16)
    val blockEvents: SharedFlow<FormulaBlockChangeEvent> = _blockEvents.asSharedFlow()

    fun notifyChanged(blockId: String? = null, strokeIds: List<UUID> = emptyList()) {
        _events.tryEmit(Unit)
        _blockEvents.tryEmit(FormulaBlockChangeEvent(blockId = blockId, strokeIds = strokeIds))
    }

    /** Resolves bound stroke IDs on [event] against the supplied page [strokes]. */
    fun resolveStrokes(event: FormulaBlockChangeEvent, strokes: List<SharedStroke>): List<SharedStroke> =
        OiiXBinding.resolveStrokes(event.strokeIds, strokes)
}
