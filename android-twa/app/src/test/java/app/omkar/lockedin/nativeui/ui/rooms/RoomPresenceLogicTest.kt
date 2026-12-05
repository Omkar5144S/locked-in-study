package app.omkar.lockedin.nativeui.ui.rooms

import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomPresenceLogicTest {
    @Test
    fun rosterAlwaysIncludesExactlyOneLocalSelfTile() {
        val self = RoomParticipant("me", "Scholar", "SC", "Maths", "FOCUSING", isSelf = true)
        val remote = RoomParticipant("peer", "Peer", "PE", "Physics", "LOCKED_IN")
        val solo = RoomSessionLogic.roster(emptyList(), self)
        assertEquals(1, solo.size)
        assertTrue(solo.single().isSelf)
        val withPeer = RoomSessionLogic.roster(listOf(self, remote), self)
        assertEquals(2, withPeer.size)
        assertEquals(1, withPeer.count { it.isSelf })
        assertEquals(setOf("me", "peer"), withPeer.map { it.peerId }.toSet())
    }

    @Test
    fun synchronizedTimerUsesEpochAndRoundsUpPartialSecond() {
        assertEquals(10, RoomSessionLogic.remainingSeconds(11_000L, 1_500L))
        assertEquals(0, RoomSessionLogic.remainingSeconds(1_000L, 1_001L))
    }

    @Test
    fun iceRetryBackoffIsThreeSixTwelveSeconds() {
        assertEquals(3_000L, RoomSessionLogic.iceRetryDelayMs(0))
        assertEquals(6_000L, RoomSessionLogic.iceRetryDelayMs(1))
        assertEquals(12_000L, RoomSessionLogic.iceRetryDelayMs(2))
        assertEquals(12_000L, RoomSessionLogic.iceRetryDelayMs(9))
    }

    @Test
    fun pcmBufferConversionNeverOverflows() {
        assertEquals(Short.MAX_VALUE, RoomSessionLogic.boundedPcmSample(1.5f))
        assertEquals((-Short.MAX_VALUE).toShort(), RoomSessionLogic.boundedPcmSample(-1.5f))
        assertEquals(0.toShort(), RoomSessionLogic.boundedPcmSample(0f))
    }

    @Test
    fun statsQualityMapsHealthyAndStalledMediaToStableBands() {
        assertEquals(35, RoomSessionLogic.connectionHealth(receivedFrames = 0, decodedFrames = 0))
        assertEquals(55, RoomSessionLogic.connectionHealth(receivedFrames = 10, decodedFrames = 0))
        assertEquals(100, RoomSessionLogic.connectionHealth(receivedFrames = 10, decodedFrames = 10))
        assertTrue(RoomSessionLogic.isVideoStalled(receivedFrames = 10, decodedFrames = 0))
        assertFalse(RoomSessionLogic.isVideoStalled(receivedFrames = 10, decodedFrames = 10))
    }

    @Test
    fun onlyAllowlistedStudyIntentsAreAccepted() {
        assertTrue(RoomSessionLogic.isValidStudyIntent("Deep Focus"))
        assertTrue(RoomSessionLogic.isValidStudyIntent("On Break"))
        assertFalse(RoomSessionLogic.isValidStudyIntent("Streaming"))
    }

    @Test
    fun timerPresetsAndCustomBoundsAreDeterministic() {
        assertEquals(25, RoomSessionLogic.applyTimerPreset(37, "25/5"))
        assertEquals(50, RoomSessionLogic.applyTimerPreset(37, "50/10"))
        assertEquals(180, RoomSessionLogic.applyTimerPreset(37, "Custom", 220))
        assertEquals(5, RoomSessionLogic.applyTimerPreset(37, "Custom", 1))
        assertEquals(null, RoomSessionLogic.applyTimerPreset(37, "other"))
    }

    @Test
    fun usageAggregationIgnoresNegativeDurations() {
        val sessions = listOf(
            app.omkar.lockedin.nativeui.data.StudySessionRecord("1", "2026-01-01", 25, "Math", "Deep Focus", 1L),
            app.omkar.lockedin.nativeui.data.StudySessionRecord("2", "2026-01-01", -4, "Math", "Break", 2L)
        )
        assertEquals(25, RoomSessionLogic.aggregateSessionMinutes(sessions))
    }

    @Test
    fun roomSessionSummaryIdentityChangesForNewSession() {
        assertEquals("room:100", RoomSessionLogic.sessionSummaryKey("room", 100L))
        assertFalse(RoomSessionLogic.sessionSummaryKey("room", 100L) == RoomSessionLogic.sessionSummaryKey("room", 200L))
    }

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
