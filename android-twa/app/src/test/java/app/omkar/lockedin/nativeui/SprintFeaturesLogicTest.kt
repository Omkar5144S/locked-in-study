package app.omkar.lockedin.nativeui

import app.omkar.lockedin.nativeui.data.LeaderboardEntry
import app.omkar.lockedin.nativeui.data.LeaderboardLogic
import app.omkar.lockedin.nativeui.data.StudyAppAllowlistLogic
import app.omkar.lockedin.nativeui.ui.home.PhoneDownDetectorLogic
import app.omkar.lockedin.nativeui.ui.rooms.DualWhiteboardState
import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import app.omkar.lockedin.nativeui.ui.rooms.WhiteboardMode
import app.omkar.lockedin.nativeui.ui.rooms.WhiteboardModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SprintFeaturesLogicTest {

    @Test
    fun phoneDownDetectorTriggersOnSustainedFlatStillnessAndExitsOnPickup() {
        val tracker = PhoneDownDetectorLogic.Tracker(holdConfirmMs = 10_000L)
        val faceUp = PhoneDownDetectorLogic.AccelSample(0.05f, -0.05f, 9.81f)
        val faceDown = PhoneDownDetectorLogic.AccelSample(0.02f, 0.04f, -9.79f)
        val tilted = PhoneDownDetectorLogic.AccelSample(5.5f, 5.2f, 5.9f)

        assertFalse(tracker.onSample(faceUp, 1_000L))
        assertFalse(tracker.onSample(faceUp, 6_000L))
        assertTrue(tracker.onSample(faceUp, 11_500L))

        // Face-down flat stays active
        tracker.reset()
        assertFalse(tracker.onSample(faceDown, 1_000L))
        assertTrue(tracker.onSample(faceDown, 12_000L))

        // Pickup hysteresis clears after 2 tilted/moving samples
        assertTrue(tracker.onSample(tilted, 12_500L))
        assertFalse(tracker.onSample(tilted, 13_000L))
    }

    @Test
    fun leaderboardPointsAndRankingsApplyPhoneDownMultiplier() {
        assertEquals(50, LeaderboardLogic.calculatePoints(totalMinutes = 25, phoneDownMinutes = 0))
        assertEquals(75, LeaderboardLogic.calculatePoints(totalMinutes = 25, phoneDownMinutes = 25))
        assertEquals(65, LeaderboardLogic.calculatePoints(totalMinutes = 25, phoneDownMinutes = 15))

        val entries = listOf(
            LeaderboardEntry("u1", "Rohan", "RO", "Physics", minutes = 30, points = 75, phoneDownMinutes = 15),
            LeaderboardEntry("u2", "Ananya", "AN", "Maths", minutes = 40, points = 110, phoneDownMinutes = 30),
            LeaderboardEntry("u3", "Kabir", "KA", "Chem", minutes = 20, points = 40, phoneDownMinutes = 0)
        )
        val (ranked, selfRank, selfEntry) = LeaderboardLogic.rankEntries(entries, selfUid = "u1")
        assertEquals(listOf("u2", "u1", "u3"), ranked.map { it.uid })
        assertEquals(2, selfRank)
        assertEquals(75, selfEntry?.points)
    }

    @Test
    fun dualWhiteboardIsolatesPersonalScratchpadFromSharedRoomSync() {
        var state = DualWhiteboardState()
        val personalStroke = SharedStroke(
            id = "p1",
            colorArgb = 0xFFFFFFFFL,
            thickness = 4f,
            points = listOf(NormalizedPoint(0.1f, 0.2f), NormalizedPoint(0.4f, 0.6f))
        )
        val sharedStroke = SharedStroke(
            id = "s1",
            colorArgb = 0xFFFFC857L,
            thickness = 5f,
            points = listOf(NormalizedPoint(0.3f, 0.3f), NormalizedPoint(0.8f, 0.8f)),
            authorUid = "u1",
            epoch = 0,
            createdAtMs = 100L
        )

        state = WhiteboardModel.addStroke(state, personalStroke, WhiteboardMode.PERSONAL)
        assertEquals(1, state.personalStrokes.size)
        assertTrue(state.sharedStrokes.isEmpty())

        state = WhiteboardModel.addStroke(state, sharedStroke, WhiteboardMode.SHARED)
        assertEquals(1, state.personalStrokes.size)
        assertEquals(1, state.sharedStrokes.size)

        val remoteStroke = SharedStroke(
            id = "s2",
            colorArgb = 0xFF42D9E8L,
            thickness = 3f,
            points = listOf(NormalizedPoint(0.2f, 0.8f), NormalizedPoint(0.7f, 0.2f)),
            authorUid = "u2",
            epoch = 0,
            createdAtMs = 200L
        )
        state = WhiteboardModel.mergeRemoteShared(state, listOf(remoteStroke), remoteClearEpoch = 0, pendingLocalStrokes = listOf(sharedStroke))
        assertEquals(2, state.sharedStrokes.size)
        assertEquals(1, state.personalStrokes.size)

        // Clear shared board bumps clearEpoch and preserves personal strokes
        state = WhiteboardModel.clearActive(state, WhiteboardMode.SHARED)
        assertTrue(state.sharedStrokes.isEmpty())
        assertEquals(1, state.clearEpoch)
        assertEquals(1, state.personalStrokes.size)

        // Personal strokes survive serialization round-trip
        val json = WhiteboardModel.serializePersonalStrokes(state.personalStrokes)
        val restored = WhiteboardModel.deserializePersonalStrokes(json)
        assertEquals(1, restored.size)
        assertEquals("p1", restored.first().id)
    }

    @Test
    fun studyAppAllowlistAllowsYouTubeAndPhysicsWallahAndProtectsFullscreenLectures() {
        val protectedPkgs = setOf("app.omkar.lockedin", "com.android.systemui")
        val customAllow = setOf("org.khanacademy.android")
        val blockedPkgs = setOf("com.instagram.android", "xyz.penpencil.physicswala")

        // Enabling allowYouTube / allowPhysicsWallah overrides stale blocks
        assertTrue(
            StudyAppAllowlistLogic.isPackageAllowed(
                pkg = "com.google.android.youtube",
                allowYouTube = true,
                allowPhysicsWallah = true,
                customAllowlist = customAllow,
                protectedPackages = protectedPkgs,
                blockedPackages = blockedPkgs,
                isFocusing = true,
                isStrictMode = true
            )
        )
        assertTrue(
            StudyAppAllowlistLogic.isPackageAllowed(
                pkg = "xyz.penpencil.physicswala",
                allowYouTube = true,
                allowPhysicsWallah = true,
                customAllowlist = customAllow,
                protectedPackages = protectedPkgs,
                blockedPackages = blockedPkgs,
                isFocusing = true,
                isStrictMode = true
            )
        )
        // Distracting non-study app is blocked during Strict Focus
        assertFalse(
            StudyAppAllowlistLogic.isPackageAllowed(
                pkg = "com.instagram.android",
                allowYouTube = true,
                allowPhysicsWallah = true,
                customAllowlist = customAllow,
                protectedPackages = protectedPkgs,
                blockedPackages = blockedPkgs,
                isFocusing = true,
                isStrictMode = true
            )
        )
        // Fullscreen YouTube lecture should not falsely trigger overlay when channel label hides
        assertTrue(
            StudyAppAllowlistLogic.shouldSuppressFullscreenChannelBlock(
                channelText = "",
                isWatchPage = true,
                lastVerifiedWatchAtMs = 1_000_000L,
                nowMs = 1_060_000L
            )
        )
        // Extended 90-minute JEE lecture in fullscreen remains protected without interruption
        assertTrue(
            StudyAppAllowlistLogic.shouldSuppressFullscreenChannelBlock(
                channelText = "",
                isWatchPage = true,
                lastVerifiedWatchAtMs = 1_000_000L,
                nowMs = 1_000_000L + 90 * 60_000L
            )
        )
        assertFalse(
            StudyAppAllowlistLogic.shouldSuppressFullscreenChannelBlock(
                channelText = "Gaming Vlog",
                isWatchPage = true,
                lastVerifiedWatchAtMs = 1_000_000L,
                nowMs = 1_060_000L
            )
        )
    }

    @Test
    fun phoneDownDetectorSupportsAngledDeskStandAndIgnoresSpeakerMicroVibrations() {
        val tracker = PhoneDownDetectorLogic.Tracker(holdConfirmMs = 10_000L)
        // ~31-degree angled study stand: zRatio = 8.4 / 9.81 ≈ 0.856 >= 0.82
        val angledStand = PhoneDownDetectorLogic.AccelSample(0.0f, 5.05f, 8.41f)
        val speakerVibration = PhoneDownDetectorLogic.AccelSample(0.6f, 5.75f, 8.15f)

        assertFalse(tracker.onSample(angledStand, 1_000L))
        // Single transient speaker micro-vibration mid-streak should not reset the 10s hold
        assertFalse(tracker.onSample(speakerVibration, 5_000L))
        assertFalse(tracker.onSample(angledStand, 6_000L))
        assertTrue(tracker.onSample(angledStand, 11_500L))

        // Active state survives brief speaker micro-vibration
        assertTrue(tracker.onSample(speakerVibration, 12_000L))
        assertTrue(tracker.onSample(angledStand, 12_500L))
    }
}
