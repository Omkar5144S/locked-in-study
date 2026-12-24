package app.omkar.lockedin

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PresenceDedupTest {
    @Test
    fun firstWriteAlwaysReports() {
        assertTrue(
            PresenceReporter.shouldReportPresence("", "", "", 0L, "ROOM1", "com.app", "IN_ROOM", 10_000L)
        )
    }

    @Test
    fun unchangedStateWithinHeartbeatSkipsWrite() {
        assertFalse(
            PresenceReporter.shouldReportPresence(
                "ROOM1", "com.youtube", "STUDYING", 100_000L,
                "ROOM1", "com.youtube", "STUDYING", 100_000L + 12_000L
            )
        )
    }

    @Test
    fun changedPkgOrStatusOrRoomTriggersWrite() {
        assertTrue(
            PresenceReporter.shouldReportPresence(
                "ROOM1", "com.youtube", "STUDYING", 100_000L,
                "ROOM1", "com.instagram", "AWAY", 100_000L + 5_000L
            )
        )
        assertTrue(
            PresenceReporter.shouldReportPresence(
                "ROOM1", "com.youtube", "STUDYING", 100_000L,
                "ROOM2", "com.youtube", "STUDYING", 100_000L + 5_000L
            )
        )
    }

    @Test
    fun unchangedStateAfterHeartbeatIntervalTriggersWrite() {
        assertTrue(
            PresenceReporter.shouldReportPresence(
                "ROOM1", "com.youtube", "STUDYING", 100_000L,
                "ROOM1", "com.youtube", "STUDYING", 100_000L + PresenceReporter.HEARTBEAT_INTERVAL_MS
            )
        )
    }
}
