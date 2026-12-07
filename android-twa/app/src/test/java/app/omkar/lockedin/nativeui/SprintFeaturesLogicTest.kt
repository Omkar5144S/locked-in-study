package app.omkar.lockedin.nativeui

import app.omkar.lockedin.nativeui.data.LeaderboardEntry
import app.omkar.lockedin.nativeui.data.LeaderboardLogic
import app.omkar.lockedin.nativeui.data.StudyAppAllowlistLogic
import app.omkar.lockedin.nativeui.data.EconomyState
import app.omkar.lockedin.nativeui.data.FlaggedMistakeEntry
import app.omkar.lockedin.nativeui.data.PetEvolutionTier
import app.omkar.lockedin.nativeui.data.PetMood
import app.omkar.lockedin.nativeui.data.StudyPetId
import app.omkar.lockedin.nativeui.ui.home.CompanionAnimationPolicy
import app.omkar.lockedin.nativeui.ui.home.PhoneDownDetectorLogic
import app.omkar.lockedin.nativeui.ui.rooms.DualWhiteboardState
import app.omkar.lockedin.nativeui.ui.rooms.ImmersivePenPillLogic
import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.PillCorner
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

    @Test
    fun infiniteCanvasAllowsUnrestrictedPanFitViewAndCalibratedInk() {
        val farPoint = WhiteboardModel.mapScreenToNormalizedCanvas(
            screenX = 2400f,
            screenY = 1800f,
            canvasWidth = 1000f,
            canvasHeight = 1000f,
            zoomScale = 0.25f,
            panOffsetX = -500f,
            panOffsetY = -400f,
            unrestricted = true
        )
        assertTrue("Expected x > 1f on unrestricted infinite board, got ${farPoint.x}", farPoint.x > 1f)
        assertTrue("Expected y > 1f on unrestricted infinite board, got ${farPoint.y}", farPoint.y > 1f)

        val strokes = listOf(
            SharedStroke(
                id = "s1",
                colorArgb = 0xFFFFFFFFL,
                thickness = 4f,
                points = listOf(NormalizedPoint(-1.0f, -0.5f), NormalizedPoint(2.0f, 1.5f))
            )
        )
        val (fitZoom, _, _) = WhiteboardModel.fitViewToStrokes(strokes, 1000f, 1000f, 0.25f, 5.0f)
        assertTrue(fitZoom in 0.25f..5.0f)
        assertEquals(0xFF111827L, WhiteboardModel.calibrateInkColorForPaper(0xFFFFFFFFL, isLightPaper = true))
        assertEquals(0xFFFFFFFFL, WhiteboardModel.calibrateInkColorForPaper(0xFF111827L, isLightPaper = false))
    }

    @Test
    fun companionEvolutionTiersAndCustomNameResolveCorrectly() {
        assertEquals(PetEvolutionTier.SPARK, PetEvolutionTier.forLevel(1))
        assertEquals(PetEvolutionTier.FLAME, PetEvolutionTier.forLevel(5))
        assertEquals(PetEvolutionTier.NOVA, PetEvolutionTier.forLevel(15))
        assertEquals(PetEvolutionTier.CELESTIAL, PetEvolutionTier.forLevel(30))

        val custom = EconomyState(activePet = StudyPetId.EMBER_FOX, petXp = 2900, petCustomName = "  Ignis  ")
        assertEquals(30, custom.petLevel)
        assertEquals("Ignis", custom.effectivePetName)
        assertTrue(custom.hasMaxTierBadge)

        val fallback = EconomyState(activePet = StudyPetId.ZEN_OWL, petXp = 400, petCustomName = "")
        assertEquals(5, fallback.petLevel)
        assertEquals("Astro Owl", fallback.effectivePetName)
        assertFalse(fallback.hasMaxTierBadge)

        assertEquals(
            setOf("Ember Fox", "Astro Axolotl", "Astro Owl", "Mecha Cube", "Sprout Dragon", "Cyber Cat"),
            StudyPetId.entries.map { it.displayName }.toSet()
        )
        assertEquals(StudyPetId.MECHA_CUBE, StudyPetId.fromId("mecha_cube"))
        assertEquals(StudyPetId.SPROUT_DRAGON, StudyPetId.fromId("sprout_dragon"))
    }

    @Test
    fun companionAnimationPausesWhenLockedOrInStandby() {
        assertTrue(
            CompanionAnimationPolicy.isAnimationActive(
                isResumed = true,
                isInteractive = true,
                isStandby = false,
                isLocked = false,
                petMood = PetMood.IDLE
            )
        )
        assertFalse(
            CompanionAnimationPolicy.isAnimationActive(
                isResumed = true,
                isInteractive = true,
                isStandby = true,
                isLocked = false,
                petMood = PetMood.STUDYING
            )
        )
        assertFalse(
            CompanionAnimationPolicy.isAnimationActive(
                isResumed = true,
                isInteractive = true,
                isStandby = false,
                isLocked = true,
                petMood = PetMood.IDLE
            )
        )
        assertFalse(
            CompanionAnimationPolicy.isAnimationActive(
                isResumed = true,
                isInteractive = true,
                isStandby = false,
                isLocked = false,
                petMood = PetMood.SLEEPING
            )
        )
    }

    @Test
    fun canvasRulerHitTestsSnapAnglesAndProjectStraightEdges() {
        assertEquals(0f, WhiteboardModel.snapRulerAngle(1.8f), 0.001f)
        assertEquals(45f, WhiteboardModel.snapRulerAngle(43.2f), 0.001f)
        assertEquals(-90f, WhiteboardModel.snapRulerAngle(-88.5f), 0.001f)
        assertEquals(18f, WhiteboardModel.snapRulerAngle(18f), 0.001f)

        val ruler = WhiteboardModel.CanvasRulerState(
            enabled = true,
            centerX = 0.5f,
            centerY = 0.5f,
            angleDeg = 0f,
            halfLengthFrac = 0.40f,
            halfThicknessPx = 40f
        )
        // Center hit -> BODY
        val bodyHit = WhiteboardModel.hitTestRuler(500f, 500f, ruler, 1000f, 1000f)
        assertEquals(WhiteboardModel.RulerHitZone.BODY, bodyHit.zone)

        // Right-end dial -> ROTATE_HANDLE
        val halfLen = WhiteboardModel.rulerHalfLengthPx(1000f, 1000f, 0.40f)
        val knobHit = WhiteboardModel.hitTestRuler(500f + halfLen - 34f, 500f, ruler, 1000f, 1000f)
        assertEquals(WhiteboardModel.RulerHitZone.ROTATE_HANDLE, knobHit.zone)

        // Just above top edge -> EDGE_SNAP (-1f)
        val topEdgeHit = WhiteboardModel.hitTestRuler(460f, 500f - 52f, ruler, 1000f, 1000f)
        assertEquals(WhiteboardModel.RulerHitZone.EDGE_SNAP, topEdgeHit.zone)
        assertEquals(-1f, topEdgeHit.edgeSign, 0.001f)

        // Projection locks Y onto top edge outside ruler body
        val (px, py) = WhiteboardModel.projectScreenPointOntoRulerEdge(
            screenX = 540f,
            screenY = 442f,
            ruler = ruler,
            edgeSign = -1f,
            canvasWidthPx = 1000f,
            canvasHeightPx = 1000f,
            inkGapPx = 2f
        )
        assertEquals(540f, px, 0.01f)
        assertEquals(500f - 42f, py, 0.01f)
    }

    @Test
    fun immersivePenPillLogicSelectsThreeQuickColorsAndNearestCorner() {
        val swatches = ImmersivePenPillLogic.quickColorSwatches(
            paletteColors = listOf(0xFFFFFFFFL, 0xFF00F5D4L, 0xFFFACC15L, 0xFF60A5FAL),
            selectedColorArgb = 0xFF60A5FAL
        )
        assertEquals(listOf(0xFFFFFFFFL, 0xFF00F5D4L, 0xFF60A5FAL), swatches)

        assertEquals(PillCorner.TOP_LEFT, ImmersivePenPillLogic.nearestCorner(100f, 100f, 1000f, 2000f))
        assertEquals(PillCorner.TOP_RIGHT, ImmersivePenPillLogic.nearestCorner(850f, 100f, 1000f, 2000f))
        assertEquals(PillCorner.BOTTOM_LEFT, ImmersivePenPillLogic.nearestCorner(100f, 1800f, 1000f, 2000f))
        assertEquals(PillCorner.BOTTOM_RIGHT, ImmersivePenPillLogic.nearestCorner(850f, 1800f, 1000f, 2000f))
    }

    @Test
    fun mistakeEntrySupportsPhotoAndVoiceAttachments() {
        val entry = FlaggedMistakeEntry(
            dateKey = "2026-12-07",
            subject = "Physics",
            note = "[Concept] Rotational inertia axis shift",
            timestampMs = 123456L,
            photoPath = "/data/user/0/app.omkar.lockedin/files/mistake_media/mistake_img_1.jpg",
            audioPath = "/data/user/0/app.omkar.lockedin/files/mistake_media/mistake_voice_1.m4a"
        )
        assertEquals("/data/user/0/app.omkar.lockedin/files/mistake_media/mistake_img_1.jpg", entry.photoPath)
        assertEquals("/data/user/0/app.omkar.lockedin/files/mistake_media/mistake_voice_1.m4a", entry.audioPath)
    }
}
