package app.omkar.lockedin.nativeui.data

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * G4 (Patch 4.5 rec #2): Non-PII diagnostic counters in WeeklyReviewRepository.
 */
class WeeklyReviewDiagnosticCountersTest {

    @Before
    fun setUp() {
        WeeklyReviewRepository.resetForTest()
    }

    @After
    fun tearDown() {
        WeeklyReviewRepository.resetForTest()
    }

    @Test
    fun timeoutIncrementsAckTimeoutCounter() {
        val latch = CountDownLatch(1)
        var outcome: Boolean? = null

        WeeklyReviewRepository.runWithAckTimeout(
            timeoutMs = 25L,
            onResult = { acked ->
                outcome = acked
                latch.countDown()
            },
            block = { /* never finishes -> triggers timeout */ }
        )

        assertTrue("timeout should settle", latch.await(2, TimeUnit.SECONDS))
        assertFalse(outcome ?: true)
        assertEquals(1L, WeeklyReviewRepository.diagnosticCounters()["ack_timeout_count"])
        assertEquals(0L, WeeklyReviewRepository.diagnosticCounters()["ack_permission_denied_count"])
        assertEquals(0L, WeeklyReviewRepository.diagnosticCounters()["ack_network_error_count"])
    }

    @Test
    fun classifyFailureIncrementsPermissionDeniedAndNetworkCounters() {
        WeeklyReviewRepository.classifyAndRecordAckFailure(RuntimeException("PERMISSION_DENIED: missing rules"))
        WeeklyReviewRepository.classifyAndRecordAckFailure(IOException("network reset"))
        WeeklyReviewRepository.classifyAndRecordAckFailure(RuntimeException("UNAVAILABLE"))

        val counters = WeeklyReviewRepository.diagnosticCounters()
        assertEquals(0L, counters["ack_timeout_count"])
        assertEquals(1L, counters["ack_permission_denied_count"])
        assertEquals(2L, counters["ack_network_error_count"])
    }
}
