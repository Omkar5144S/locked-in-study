package app.omkar.lockedin.nativeui

import app.omkar.lockedin.nativeui.data.LeaderboardEntry
import app.omkar.lockedin.nativeui.data.LeaderboardLogic
import app.omkar.lockedin.nativeui.data.StudyAppAllowlistLogic
import app.omkar.lockedin.nativeui.data.AppThemeId
import app.omkar.lockedin.nativeui.data.EconomyLedger
import app.omkar.lockedin.nativeui.data.EconomyLogic
import app.omkar.lockedin.nativeui.data.EconomyState
import app.omkar.lockedin.nativeui.data.FlaggedMistakeEntry
import app.omkar.lockedin.nativeui.data.PetEvolutionTier
import app.omkar.lockedin.nativeui.data.PetMood
import app.omkar.lockedin.nativeui.data.StudyPetId
import app.omkar.lockedin.nativeui.ui.home.CompanionAnimationPolicy
import app.omkar.lockedin.nativeui.ui.home.FocusMode
import app.omkar.lockedin.nativeui.ui.home.FocusTimerLogic
import app.omkar.lockedin.nativeui.ui.home.FocusUiState
import app.omkar.lockedin.nativeui.ui.home.PhoneDownDetectorLogic
import app.omkar.lockedin.nativeui.ui.rooms.DualWhiteboardState
import app.omkar.lockedin.nativeui.ui.rooms.ImmersivePenPillLogic
import app.omkar.lockedin.nativeui.ui.rooms.NoteDeck
import app.omkar.lockedin.nativeui.ui.rooms.NotePage
import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.NotebookCanvasFormat
import app.omkar.lockedin.nativeui.ui.rooms.PenStyle
import app.omkar.lockedin.nativeui.ui.rooms.PillCorner
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import app.omkar.lockedin.nativeui.ui.rooms.WhiteboardGridMode
import app.omkar.lockedin.nativeui.ui.rooms.WhiteboardMode
import app.omkar.lockedin.nativeui.ui.rooms.WhiteboardModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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

    @Test
    fun landscapeHourTimerFormatsHmmSsAndStaysInsideCompactStepperBounds() {
        val oneHour = FocusUiState(
            remainingMs = 60 * 60 * 1000L,
            totalDurationMs = 60 * 60 * 1000L
        )
        assertEquals("1:00:00", oneHour.formattedTime)

        val threeHours = oneHour.copy(
            remainingMs = 180 * 60 * 1000L,
            totalDurationMs = 180 * 60 * 1000L
        )
        assertEquals("3:00:00", threeHours.formattedTime)

        // Minutes-only timers keep the short MM:SS form.
        assertEquals("25:00", oneHour.copy(remainingMs = 25 * 60 * 1000L).formattedTime)
        assertEquals("00:01", oneHour.copy(remainingMs = 1L).formattedTime)

        // Stopwatch crosses the hour boundary with the same H:MM:SS contract.
        assertEquals(
            "1:02:03",
            FocusUiState(mode = FocusMode.Stopwatch, elapsedMs = (1 * 3600L + 2 * 60L + 3L) * 1000L).formattedTime
        )

        // Landscape H:MM:SS type scale must stay in the compact 34.sp-36.sp band.
        assertTrue(FocusTimerLogic.landscapeTimerFontSizeSp("1:00:00") in 34f..36f)
        assertTrue(FocusTimerLogic.landscapeTimerFontSizeSp("3:00:00") in 34f..36f)
        assertEquals(
            FocusTimerLogic.DEFAULT_LANDSCAPE_TIMER_SP,
            FocusTimerLogic.landscapeTimerFontSizeSp("25:00"),
            0.01f
        )

        // Duration stepper bounds survive repeated +5m / -5m taps.
        assertEquals(60_000L, FocusTimerLogic.clampSessionDurationMs(0L))
        assertEquals(180L * 60_000L, FocusTimerLogic.clampSessionDurationMs(999L * 60_000L))
        assertEquals(60L * 60_000L, FocusTimerLogic.clampSessionDurationMs(60L * 60_000L))
    }

    @Test
    fun coinAwardsAndStoreDeductionsPersistAcrossLedgerRestart() {
        var persisted = EconomyState(coins = 50)
        val ledger = EconomyLedger(persisted) { next -> persisted = next }

        // 25 completed minutes with a 4-day streak => 30 coins (25 base + streak bonus).
        val award = EconomyLogic.focusCoinAward(focusMinutes = 25, streakDays = 4)
        assertEquals(30, award.coins)
        val earned = ledger.updateWithResult { current ->
            EconomyLogic.applyFocusAward(current, award) to award.coins
        }
        assertEquals(30, earned)
        assertEquals(80, ledger.value.coins)
        assertEquals(50, ledger.value.totalXp)
        assertEquals(25, ledger.value.petXp)

        // Full-session completion bonus lands in the same reactive ledger.
        ledger.update { EconomyLogic.applyCompletionBonus(it) }
        assertEquals(90, ledger.value.coins)

        // Partial-session rule: under 5m earns nothing, >= 5m is eligible.
        assertFalse(EconomyLogic.isPartialSessionEligible(4))
        assertTrue(EconomyLogic.isPartialSessionEligible(5))

        // Insufficient store balance must not deduct anything.
        assertNull(EconomyLogic.purchaseTheme(ledger.value, AppThemeId.SAKURA_DUSK))

        ledger.update { it.copy(coins = 200) }
        val purchased = ledger.updateWithResult { current ->
            val next = EconomyLogic.purchaseTheme(current, AppThemeId.CYBER_EMERALD)!!
            next to next
        }
        assertEquals(50, purchased.coins)
        assertTrue(AppThemeId.CYBER_EMERALD in purchased.unlockedThemes)
        assertEquals(AppThemeId.CYBER_EMERALD, purchased.activeTheme)

        // Simulate process restart: a fresh ledger reads the persisted snapshot.
        val restarted = EconomyLedger(persisted)
        assertEquals(50, restarted.value.coins)
        assertEquals(purchased.totalXp, restarted.value.totalXp)
        assertTrue(AppThemeId.CYBER_EMERALD in restarted.value.unlockedThemes)
    }

    @Test
    fun inkStrokeSerializationKeepsLongPointSequencesWithoutTruncation() {
        // A dense >300-point freehand stroke must serialize every sampled coordinate —
        // the legacy decimation pass silently truncated points shorter than the ink threshold.
        val points = (0 until 350).map { NormalizedPoint(x = it * 0.0005f, y = 0.5f) }
        val encoded = WhiteboardModel.encodePoints(points)
        val decoded = WhiteboardModel.decodePoints(encoded)
        assertEquals(350, decoded.size)
        assertEquals(points, decoded)
    }

    @Test
    fun perPointStrokeWidthsSurviveInkCommitWithoutLoss() {
        val points = listOf(
            NormalizedPoint(0.12f, 0.5f),
            NormalizedPoint(0.32f, 0.48f),
            NormalizedPoint(0.52f, 0.52f),
            NormalizedPoint(0.72f, 0.46f),
            NormalizedPoint(0.92f, 0.5f)
        )
        val widths = listOf(2f, 4f, 6f, 8f, 10f)

        val stroke = WhiteboardModel.newStroke(
            colorArgb = 0xFF00F5D4L,
            thickness = 6f,
            points = points,
            pointWidths = widths,
            penStyle = PenStyle.BALLPOINT.id,
            shape = "freehand"
        )

        // Per-point widths stay aligned 1:1 with the committed stroke points (no collapse to a single width).
        assertEquals(points.size, stroke.pointWidths.size)
        // Raw ink sampling preserves per-point pressure derived from the sampled widths / stroke thickness.
        assertEquals(points.size, stroke.rawPoints.size)
        assertEquals(4f / 6f, stroke.rawPoints[1].pressure, 0.001f)
        assertEquals(10f / 6f, stroke.rawPoints[4].pressure, 0.001f)

        val uniformWidths = listOf(5f, 5f, 5f, 5f, 5f)
        val uniformStroke = WhiteboardModel.newStroke(
            colorArgb = 0xFF00F5D4L,
            thickness = 6f,
            points = points,
            pointWidths = uniformWidths,
            penStyle = PenStyle.BALLPOINT.id,
            shape = "freehand"
        )
        assertEquals(uniformWidths.size, uniformStroke.pointWidths.size)
        assertTrue(uniformStroke.pointWidths.all { it == 5f })
    }

    @Test
    fun unrestrictedInfiniteCanvasCoordinatesRoundTripOutsideUnitRange() {
        val first = WhiteboardModel.mapScreenToNormalizedCanvas(
            screenX = 2400f,
            screenY = 1800f,
            canvasWidth = 1000f,
            canvasHeight = 1000f,
            zoomScale = 0.25f,
            panOffsetX = -500f,
            panOffsetY = -400f,
            unrestricted = true
        )
        val second = WhiteboardModel.mapScreenToNormalizedCanvas(
            screenX = 1200f,
            screenY = 1400f,
            canvasWidth = 1000f,
            canvasHeight = 1000f,
            zoomScale = 0.5f,
            panOffsetX = 100f,
            panOffsetY = 50f,
            unrestricted = true
        )
        assertTrue("Expected coordinates beyond the unit square on unrestricted board", first.x > 1f && first.y > 1f)
        assertTrue("Expected coordinates beyond the unit square on unrestricted board", second.x > 1f && second.y > 1f)

        val stroke = WhiteboardModel.newStroke(
            colorArgb = 0xFFFFFFFFL,
            thickness = 4f,
            points = listOf(first, second),
            shape = "freehand"
        )
        val decoded = WhiteboardModel.decodePoints(WhiteboardModel.encodePoints(stroke.points))
        assertEquals(listOf(first, second), decoded)
    }

    @Test
    fun unrestrictedInfiniteCanvasCoordinatesStayOutsideUnitSquareWhenDeepPanned() {
        val farPoint = WhiteboardModel.mapScreenToNormalizedCanvas(
            screenX = 3000f,
            screenY = 3200f,
            canvasWidth = 1000f,
            canvasHeight = 1000f,
            zoomScale = 0.25f,
            panOffsetX = -1200f,
            panOffsetY = -1400f,
            unrestricted = true
        );
        assertTrue("Expected x > 1f on unrestricted infinite board, got ${farPoint.x}", farPoint.x > 1f);
        assertTrue("Expected y > 1f on unrestricted infinite board, got ${farPoint.y}", farPoint.y > 1f);

        val pastOrigin = WhiteboardModel.mapScreenToNormalizedCanvas(
            screenX = 100f,
            screenY = 120f,
            canvasWidth = 1000f,
            canvasHeight = 1000f,
            zoomScale = 0.25f,
            panOffsetX = -60f,
            panOffsetY = -80f,
            unrestricted = true
        );
        assertTrue("Expected x < 0f on unrestricted infinite board, got ${pastOrigin.x}", pastOrigin.x < 0f);
        assertTrue("Expected y < 0f on unrestricted infinite board, got ${pastOrigin.y}", pastOrigin.y < 0f);
    }

    @Test
    fun eraserHitTestsRemainInvariantAcrossZoomLevelsInNormalizedSpace() {
        val strokes = listOf(
            SharedStroke(
                id = "s-rt-eraser",
                colorArgb = 0xFFFFFFFFL,
                thickness = 4f,
                points = listOf(NormalizedPoint(0.2f, 0.2f), NormalizedPoint(0.8f, 0.8f)),
                shape = "freehand"
            )
        );
        val hitRadius = (0.014f + 4f * 0.0022f).coerceIn(0.016f, 0.068f);

        val hitUnderLowZoom = WhiteboardModel.mapScreenToNormalizedCanvas(
            screenX = 750f,
            screenY = 750f,
            canvasWidth = 1000f,
            canvasHeight = 1000f,
            zoomScale = 0.5f,
            panOffsetX = 250f,
            panOffsetY = 250f
        );
        val hitUnderHighZoom = WhiteboardModel.mapScreenToNormalizedCanvas(
            screenX = 500f,
            screenY = 500f,
            canvasWidth = 1000f,
            canvasHeight = 1000f,
            zoomScale = 2f,
            panOffsetX = 0f,
            panOffsetY = 0f
        );
        assertEquals(NormalizedPoint(0.5f, 0.5f), hitUnderLowZoom);
        assertEquals(NormalizedPoint(0.5f, 0.5f), hitUnderHighZoom);

        val remainingLowZoom = WhiteboardModel.eraseWholeStrokes(strokes, hitUnderLowZoom, hitRadius = hitRadius);
        val remainingHighZoom = WhiteboardModel.eraseWholeStrokes(strokes, hitUnderHighZoom, hitRadius = hitRadius);
        assertEquals(remainingHighZoom.size, remainingLowZoom.size);
        assertTrue("Normalized-space eraser radius must erase the crossing stroke", remainingLowZoom.isEmpty());
    }

    @Test
    fun notePageStrokeAndRedoStackSerializeRoundTripPreservesNotebookV1Fields() {
        val stroke = SharedStroke(
            id = "s-rt-main",
            colorArgb = 0xFFFFFFFFL,
            thickness = 4f,
            points = listOf(NormalizedPoint(0.1f, 0.1f), NormalizedPoint(0.5f, 0.5f), NormalizedPoint(0.9f, 0.9f)),
            shape = "freehand",
            isDashed = false,
            alpha = 1f,
            text = "",
            imageUri = "",
            penStyle = "fountain"
        );
        val highlighter = SharedStroke(
            id = "s-rt-hi",
            colorArgb = 0xFFFACC15L,
            thickness = 6f,
            points = listOf(NormalizedPoint(0.2f, 0.2f), NormalizedPoint(0.4f, 0.3f)),
            shape = "freehand",
            isDashed = true,
            alpha = 0.42f,
            text = "",
            imageUri = "",
            penStyle = "brush"
        );
        val redoStroke = SharedStroke(
            id = "s-rt-redo",
            colorArgb = 0xFF00F5D4L,
            thickness = 3f,
            points = listOf(NormalizedPoint(0.15f, 0.85f), NormalizedPoint(0.85f, 0.15f)),
            shape = "line",
            isDashed = true,
            alpha = 1f,
            text = "derived",
            imageUri = "",
            penStyle = "fountain"
        );

        val deck = NoteDeck(
            id = "deck-rt",
            folderName = "Physics",
            title = "RoundTrip Deck",
            pages = listOf(
                NotePage(
                    pageId = "pg-rt",
                    strokes = listOf(stroke, highlighter),
                    redoStack = listOf(redoStroke)
                )
            ),
            currentPageIndex = 0,
            updatedAtMs = 1712345678000L,
            coverAccentArgb = 0xFF6366F1,
            canvasFormat = NotebookCanvasFormat.A4_PORTRAIT,
            defaultGridMode = WhiteboardGridMode.DOTS,
            paperBackgroundArgb = 0xFF101722,
            smartInkRefinement = true
        );
        assertEquals("deck-rt", deck.id);
        assertEquals("Physics", deck.folderName);
        assertEquals("RoundTrip Deck", deck.title);
        assertEquals(0, deck.currentPageIndex);
        assertEquals(NotebookCanvasFormat.A4_PORTRAIT, deck.canvasFormat);
        assertEquals(WhiteboardGridMode.DOTS, deck.defaultGridMode);
        assertEquals(0xFF101722L, deck.paperBackgroundArgb);
        assertEquals(1, deck.pages.size);
        assertEquals(2, deck.pages[0].strokes.size);
        assertEquals(1, deck.pages[0].redoStack.size);

        val strokesEncoded = WhiteboardModel.encodeNotebookStrokes(deck.pages[0].strokes);
        val strokesDecoded = WhiteboardModel.decodeNotebookStrokes(strokesEncoded);
        assertEquals(2, strokesDecoded.size);
        val roundTrippedStroke = strokesDecoded[0];
        assertEquals("s-rt-main", roundTrippedStroke.id);
        assertEquals("freehand", roundTrippedStroke.shape);
        assertEquals(false, roundTrippedStroke.isDashed);
        assertEquals(1f, roundTrippedStroke.alpha);
        assertEquals("fountain", roundTrippedStroke.penStyle);
        assertEquals(4f, roundTrippedStroke.thickness);
        assertEquals(listOf(NormalizedPoint(0.1f, 0.1f), NormalizedPoint(0.5f, 0.5f), NormalizedPoint(0.9f, 0.9f)), roundTrippedStroke.points);

        val roundTrippedHighlighter = strokesDecoded[1];
        assertEquals("s-rt-hi", roundTrippedHighlighter.id);
        assertEquals(true, roundTrippedHighlighter.isDashed);
        assertEquals(0.42f, roundTrippedHighlighter.alpha);
        assertEquals("brush", roundTrippedHighlighter.penStyle);

        val redoEncoded = WhiteboardModel.encodeNotebookStrokes(deck.pages[0].redoStack);
        val redoDecoded = WhiteboardModel.decodeNotebookStrokes(redoEncoded);
        assertEquals(1, redoDecoded.size);
        val roundTrippedRedo = redoDecoded[0];
        assertEquals("s-rt-redo", roundTrippedRedo.id);
        assertEquals("line", roundTrippedRedo.shape);
        assertEquals(true, roundTrippedRedo.isDashed);
        assertEquals("derived", roundTrippedRedo.text);
    }
}
