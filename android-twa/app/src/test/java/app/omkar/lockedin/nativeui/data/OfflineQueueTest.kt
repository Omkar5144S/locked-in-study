package app.omkar.lockedin.nativeui.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OfflineQueueTest {

    @Test
    fun offlineWrite_reconnectFlush_leavesZeroPending() = runBlocking {
        val ctx = RuntimeEnvironment.getApplication()
        val prefs = ctx.getSharedPreferences("test_sync_queue", 0)
        SyncOfflineQueue.clear(prefs)

        SyncOfflineQueue.enqueue(prefs, "session:1", nowMs = 100L)
        SyncOfflineQueue.enqueue(prefs, "mistake:2", nowMs = 200L)
        // Deduplicate same tag
        SyncOfflineQueue.enqueue(prefs, "session:1", nowMs = 300L)

        assertEquals(2, SyncOfflineQueue.pendingCount(prefs))

        // Failed upload retains queue
        val remainingAfterFail = SyncOfflineQueue.flush(prefs) { false }
        assertEquals(2, remainingAfterFail)
        assertEquals(2, SyncOfflineQueue.pendingCount(prefs))

        // Reconnect succeeds -> 0 pending
        var uploadedCount = 0
        val remainingAfterOk = SyncOfflineQueue.flush(prefs) { items ->
            uploadedCount = items.size
            true
        }
        assertEquals(2, uploadedCount)
        assertEquals(0, remainingAfterOk)
        assertEquals(0, SyncOfflineQueue.pendingCount(prefs))
    }
}
