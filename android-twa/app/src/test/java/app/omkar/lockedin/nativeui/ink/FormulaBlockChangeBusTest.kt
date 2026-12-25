package app.omkar.lockedin.nativeui.ink

import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class FormulaBlockChangeBusTest {

    @Test
    fun notifyChanged_emitsToActiveCollector() = runBlocking {
        val deferred = async {
            FormulaBlockChangeBus.events.first()
        }
        // Yield once so collector subscribes before tryEmit
        kotlinx.coroutines.yield()
        FormulaBlockChangeBus.notifyChanged()
        assertEquals(Unit, deferred.await())
    }
}
