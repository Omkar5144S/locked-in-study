package app.omkar.lockedin.nativeui.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class AutoSyncTriggerTest {

    @Test
    fun syncDiagnosticsConstantsMatchContract() {
        assertEquals(5_000L, SyncDiagnostics.LOCAL_WRITE_DEBOUNCE_MS)
        assertEquals(2_000L, SyncDiagnostics.RECONNECT_DEBOUNCE_MS)
    }

    @Test
    fun reconnectBurstFiresOnceAfterDebounce() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val fires = AtomicInteger(0)
            val scheduler = DebouncedSyncScheduler(scope) { fires.incrementAndGet() }

            repeat(5) {
                scheduler.schedule(150L)
                delay(40L)
            }
            assertEquals(0, fires.get())

            delay(260L)
            assertEquals(1, fires.get())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun cancelPreventsPendingSyncFire() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val fires = AtomicInteger(0)
            val scheduler = DebouncedSyncScheduler(scope) { fires.incrementAndGet() }

            scheduler.schedule(150L)
            delay(50L)
            scheduler.cancel()
            delay(220L)
            assertEquals(0, fires.get())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun singleNetworkCallbackRegistrationPerLifecycle() {
        AutoSyncTrigger.resetForTest()
        val registrations = AtomicInteger(0)

        val first = AutoSyncTrigger.ensureSingleRegistration {
            registrations.incrementAndGet()
            true
        }
        val second = AutoSyncTrigger.ensureSingleRegistration {
            registrations.incrementAndGet()
            true
        }
        assertEquals(true, first)
        assertEquals(false, second)
        assertEquals(1, registrations.get())
        assertEquals(1, AutoSyncTrigger.activeRegistrationCount.get())
        AutoSyncTrigger.resetForTest()
    }
}
