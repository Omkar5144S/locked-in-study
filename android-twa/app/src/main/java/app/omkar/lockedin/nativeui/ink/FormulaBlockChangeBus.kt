package app.omkar.lockedin.nativeui.ink

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * v3.4.1.3 G2: Process-local change bus emitted whenever any [ExtraBlock.FormulaBlock]
 * is added, updated, deleted, or undone so Formula Sprint reloads reactively.
 */
object FormulaBlockChangeBus {
    private val _events = MutableSharedFlow<Unit>(extraBufferCapacity = 16)
    val events: SharedFlow<Unit> = _events.asSharedFlow()

    fun notifyChanged() {
        _events.tryEmit(Unit)
    }
}
