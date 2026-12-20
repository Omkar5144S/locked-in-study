package app.omkar.lockedin.nativeui.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncErrorPropagationTest {

    @Test
    fun exportThrowPreventsUploadSyncStateFlipAndQueueClear() = runBlocking {
        var uploaded = false
        var markedSynced = false
        var queueCleared = false

        val res = SyncRepository.runPropagatingSyncStep(
            exportFn = { error("Room export failed") },
            uploadFn = { uploaded = true },
            applyFn = {},
            markSyncedFn = { markedSynced = true },
            clearQueueFn = { queueCleared = true }
        )

        assertTrue(res.isFailure)
        assertFalse(uploaded)
        assertFalse(markedSynced)
        assertFalse(queueCleared)
    }

    @Test
    fun applyThrowPreventsUploadSyncStateFlipAndQueueClear() = runBlocking {
        var uploaded = false
        var markedSynced = false
        var queueCleared = false

        val res = SyncRepository.runPropagatingSyncStep(
            exportFn = { SyncPayload(updatedAtMs = 1L) },
            uploadFn = { uploaded = true },
            applyFn = { error("Room apply failed") },
            markSyncedFn = { markedSynced = true },
            clearQueueFn = { queueCleared = true }
        )

        assertTrue(res.isFailure)
        assertFalse(uploaded)
        assertFalse(markedSynced)
        assertFalse(queueCleared)
    }

    @Test
    fun queueCapsAt100AndFlagsOverflow() {
        var json = "[]"
        var sawOverflow = false
        for (i in 1..120) {
            val (next, overflowed) = SyncOfflineQueue.enqueueJsonWithOverflow(json, "revision_deck:d$i", i.toLong())
            json = next
            if (overflowed) sawOverflow = true
        }
        val parsed = SyncOfflineQueue.parse(json)
        assertEquals(SyncOfflineQueue.MAX_QUEUE_SIZE, parsed.size)
        assertTrue(sawOverflow)
        assertEquals("revision_deck:d21", parsed.first().tag)
        assertEquals("revision_deck:d120", parsed.last().tag)
    }

    @Test
    fun meaningfulLocalDataIgnoresSingletonMetadata() {
        val empty = SyncPayload(
            updatedAtMs = 10L,
            data = mapOf(
                "streak_state" to listOf(SyncEntityRecord("s", 10L, "{}")),
                "focus_goals" to listOf(SyncEntityRecord("f", 10L, "{}"))
            )
        )
        assertFalse(SyncRepository.hasMeaningfulLocalData(empty))

        val populated = SyncPayload(
            updatedAtMs = 10L,
            data = mapOf("sessions" to listOf(SyncEntityRecord("s1", 10L, "{}")))
        )
        assertTrue(SyncRepository.hasMeaningfulLocalData(populated))
    }

    @Test
    fun payloadSizeLimitConstantIsFiveMegabytes() {
        assertEquals(5L * 1024L * 1024L, SyncRepository.MAX_SAFE_PAYLOAD_BYTES)
    }
}
