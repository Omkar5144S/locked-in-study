package app.omkar.lockedin.nativeui.ui.rooms

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomPresenceLogicTest {
    @Test
    fun heartbeatIsActiveThroughNinetySecondsAndExpiresAfterward() {
        val now = 1_000_000L
        assertTrue(FirebaseRoomsRepository.isParticipantHeartbeatActive(now - 90_000L, now))
        assertFalse(FirebaseRoomsRepository.isParticipantHeartbeatActive(now - 90_001L, now))
        assertFalse(FirebaseRoomsRepository.isParticipantHeartbeatActive(0L, now))
    }

    @Test
    fun onlyEmptyNonPermanentRoomsArePrunedAfterFiveMinutes() {
        val now = 1_000_000L
        assertFalse(FirebaseRoomsRepository.shouldPruneEmptyRoom("MAIN-STUDY-HALL", 0, now - 600_000L, now))
        assertFalse(FirebaseRoomsRepository.shouldPruneEmptyRoom("STUDY-123", 1, now - 600_000L, now))
        assertFalse(FirebaseRoomsRepository.shouldPruneEmptyRoom("STUDY-123", 0, now - 299_999L, now))
        assertTrue(FirebaseRoomsRepository.shouldPruneEmptyRoom("STUDY-123", 0, now - 300_000L, now))
    }
}
