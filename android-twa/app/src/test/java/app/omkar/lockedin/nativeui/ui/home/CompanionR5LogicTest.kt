package app.omkar.lockedin.nativeui.ui.home

import app.omkar.lockedin.nativeui.data.PetAccessory
import app.omkar.lockedin.nativeui.data.StudyPetId
import app.omkar.lockedin.nativeui.ui.rooms.RoomPetPresence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** R5 "Companion" pure logic: motion gating, squash physics, idle machine and peer-pet presence. */
class CompanionR5LogicTest {

    // --- Reduce motion (Settings.Global.ANIMATOR_DURATION_SCALE == 0) ---

    @Test
    fun reduceMotionHonoursSystemAnimationScale() {
        assertTrue(CompanionAnimationPolicy.isReduceMotion(0f))
        assertTrue(CompanionAnimationPolicy.isReduceMotion(-1f))
        assertTrue(CompanionAnimationPolicy.isReduceMotion(Float.NaN))
        assertFalse(CompanionAnimationPolicy.isReduceMotion(1f))
        assertFalse(CompanionAnimationPolicy.isReduceMotion(0.5f))
    }

    @Test
    fun reduceMotionStopsAllCompanionAnimation() {
        val idle = CompanionAnimationPolicy.isAnimationActive(
            isResumed = true,
            isInteractive = true,
            isStandby = false,
            isLocked = false,
            petMood = app.omkar.lockedin.nativeui.data.PetMood.IDLE,
            reduceMotion = false
        )
        val reduced = CompanionAnimationPolicy.isAnimationActive(
            isResumed = true,
            isInteractive = true,
            isStandby = false,
            isLocked = false,
            petMood = app.omkar.lockedin.nativeui.data.PetMood.IDLE,
            reduceMotion = true
        )
        assertTrue(idle)
        assertFalse(reduced)
    }

    @Test
    fun animationStopsWhenLockedStandbyOrSleeping() {
        listOf(
            Triple(true, false, false),
            Triple(false, true, false),
            Triple(false, false, true)
        ).forEach { (standby, locked, sleeping) ->
            val active = CompanionAnimationPolicy.isAnimationActive(
                isResumed = true,
                isInteractive = true,
                isStandby = standby,
                isLocked = locked,
                petMood = if (sleeping) {
                    app.omkar.lockedin.nativeui.data.PetMood.SLEEPING
                } else {
                    app.omkar.lockedin.nativeui.data.PetMood.IDLE
                }
            )
            assertFalse("animation must pause for standby=$standby locked=$locked sleeping=$sleeping", active)
        }
    }

    // --- Adaptive footprint ---

    @Test
    fun petSizeScalesWithWindowWidthAndOrientation() {
        assertEquals(66f, CompanionAnimationPolicy.petSizeDp(320, isLandscape = false).value, 0.01f)
        assertEquals(76f, CompanionAnimationPolicy.petSizeDp(412, isLandscape = false).value, 0.01f)
        assertEquals(84f, CompanionAnimationPolicy.petSizeDp(720, isLandscape = false).value, 0.01f)
        assertEquals(96f, CompanionAnimationPolicy.petSizeDp(900, isLandscape = false).value, 0.01f)
        // Landscape shrinks so the orb clears the navigation dock.
        assertEquals(67f, CompanionAnimationPolicy.petSizeDp(412, isLandscape = true).value, 0.01f)
        assertTrue(
            CompanionAnimationPolicy.petSizeDp(412, isLandscape = true).value <
                CompanionAnimationPolicy.petSizeDp(412, isLandscape = false).value
        )
    }

    // --- Squash / stretch ---

    @Test
    fun impactSquashGrowsWithImpactAndStaysBounded() {
        val soft = CompanionAnimationPolicy.impactSquash(0f)
        val hard = CompanionAnimationPolicy.impactSquash(1f)
        assertEquals(0.16f, soft, 0.001f)
        assertEquals(0.50f, hard, 0.001f)
        assertTrue(hard > soft)
        assertEquals(0.50f, CompanionAnimationPolicy.impactSquash(5f), 0.001f)
        assertEquals(0.16f, CompanionAnimationPolicy.impactSquash(-2f), 0.001f)
    }

    @Test
    fun squashScaleWidensOnImpactAndNarrowsOnRecoil() {
        val rest = CompanionAnimationPolicy.squashScale(0f)
        assertEquals(1f, rest.first, 0.0001f)
        assertEquals(1f, rest.second, 0.0001f)

        val compressed = CompanionAnimationPolicy.squashScale(0.4f)
        assertTrue(compressed.first > 1f)   // wider
        assertTrue(compressed.second < 1f)  // shorter

        val stretched = CompanionAnimationPolicy.squashScale(-0.3f)
        assertTrue(stretched.first < 1f)    // narrower
        assertTrue(stretched.second > 1f)   // taller
    }

    @Test
    fun squashScaleIsClampedForExtremeValues() {
        val extreme = CompanionAnimationPolicy.squashScale(9f)
        assertTrue(extreme.first.isFinite())
        assertTrue(extreme.second.isFinite())
        assertTrue(extreme.first <= 1.35f)
        assertTrue(extreme.second >= 0.7f)
    }

    // --- Idle state machine ---

    @Test
    fun idleActionCompletesAndReturnsToRest() {
        val blinking = PetIdleLogic.State(PetIdleLogic.Action.BLINK, actionStartMs = 0L)
        val mid = PetIdleLogic.update(nowMs = 100L, state = blinking, idleSeconds = 30L, wasSleeping = false)
        assertEquals(PetIdleLogic.Action.BLINK, mid.action)
        val midVisuals = PetIdleLogic.visuals(mid, 100L)
        assertTrue(midVisuals.blinkProgress > 0f)

        val finished = PetIdleLogic.update(nowMs = 260L, state = blinking, idleSeconds = 30L, wasSleeping = false)
        assertEquals(PetIdleLogic.Action.NONE, finished.action)
        assertTrue(finished.nextActionAtMs > 260L)
    }

    @Test
    fun wakingFromSleepStretchesFirst() {
        val resting = PetIdleLogic.State(PetIdleLogic.Action.NONE, actionStartMs = 0L, nextActionAtMs = 0L)
        val stretch = PetIdleLogic.update(nowMs = 1_000L, state = resting, idleSeconds = 1L, wasSleeping = true)
        assertEquals(PetIdleLogic.Action.STRETCH, stretch.action)
        val visuals = PetIdleLogic.visuals(stretch, 1_275L)
        assertTrue(visuals.stretchScale > 1f)
    }

    @Test
    fun idleSchedulerDoesNotSpinWithoutAnAction() {
        var state = PetIdleLogic.State(PetIdleLogic.Action.NONE, actionStartMs = 0L, nextActionAtMs = 0L)
        var now = 10_000L
        var sawAction = false
        repeat(40) {
            state = PetIdleLogic.update(nowMs = now, state = state, idleSeconds = 120L, wasSleeping = false)
            if (state.action != PetIdleLogic.Action.NONE) sawAction = true
            now += 1_000L
        }
        assertTrue("idle scheduler must eventually pick an action", sawAction)
    }

    @Test
    fun yawnVisualOpensMouthMidAction() {
        val yawning = PetIdleLogic.State(PetIdleLogic.Action.YAWN, actionStartMs = 0L)
        val midway = PetIdleLogic.visuals(yawning, 850L)
        assertTrue("mouth must be open mid-yawn", midway.mouthOpen > 0.9f)
        // The mouth is closed at the very start and very end of the action.
        assertTrue(PetIdleLogic.visuals(yawning, 0L).mouthOpen < 0.05f)
        assertTrue(PetIdleLogic.visuals(yawning, 1_699L).mouthOpen < 0.05f)
        assertEquals(0f, PetIdleLogic.visuals(PetIdleLogic.State(), 0L).mouthOpen, 0.0001f)
    }

    // --- Slot-aware mascot bounds ---

    @Test
    fun petBoundsFitFloatingDock() {
        val bounds = CompanionAnimationPolicy.petBounds(
            containerWidthPx = 120f,
            containerHeightPx = 120f,
            preferredPetSizePx = 76f
        )
        assertEquals(76f, bounds.petSizePx, 0.01f)
        assertEquals(44f, bounds.maxOffsetX, 0.01f)
        assertEquals(44f, bounds.maxOffsetY, 0.01f)
    }

    @Test
    fun petBoundsClampCompactPodsSlot() {
        // Study Pods renders the mascot in a 44dp slot while the preferred sprite is 76dp.
        val bounds = CompanionAnimationPolicy.petBounds(
            containerWidthPx = 44f,
            containerHeightPx = 44f,
            preferredPetSizePx = 76f
        )
        assertEquals(44f, bounds.petSizePx, 0.01f)
        assertEquals(0f, bounds.maxOffsetX, 0.01f)
        assertEquals(0f, bounds.maxOffsetY, 0.01f)
        assertTrue(bounds.petSizePx + bounds.maxOffsetX <= 44f)
    }

    @Test
    fun petBoundsHandleDegenerateOrNonFiniteContainers() {
        val zero = CompanionAnimationPolicy.petBounds(0f, 0f, 76f)
        assertEquals(0f, zero.petSizePx, 0.01f)
        assertEquals(0f, zero.maxOffsetX, 0.01f)
        assertEquals(0f, zero.maxOffsetY, 0.01f)

        val nan = CompanionAnimationPolicy.petBounds(Float.NaN, 120f, Float.NaN)
        assertEquals(0f, nan.petSizePx, 0.01f)
        assertEquals(0f, nan.maxOffsetX, 0.01f)
        assertEquals(0f, nan.maxOffsetY, 0.01f)
    }

    // --- Peer pets travel as enum names only ---

    @Test
    fun peerPetPresenceRoundTrips() {
        val accessories = setOf(PetAccessory.BERET, PetAccessory.HEADPHONES)
        val encodedId = RoomPetPresence.encodePetId(StudyPetId.ZEN_OWL)
        val encodedAcc = RoomPetPresence.encodeAccessories(accessories)

        assertEquals(StudyPetId.ZEN_OWL, RoomPetPresence.decodePetId(encodedId))
        assertEquals(accessories, RoomPetPresence.decodeAccessories(encodedAcc))
    }

    @Test
    fun peerPetPresenceDegradesSafely() {
        assertEquals(StudyPetId.EMBER_FOX, RoomPetPresence.decodePetId(""))
        assertEquals(StudyPetId.EMBER_FOX, RoomPetPresence.decodePetId("NOT_A_PET"))
        assertEquals(emptySet<PetAccessory>(), RoomPetPresence.decodeAccessories(""))
        // Unknown names are dropped, known ones survive.
        assertEquals(
            setOf(PetAccessory.SCARF),
            RoomPetPresence.decodeAccessories("SCARF,NOT_REAL")
        )
        assertTrue(RoomPetPresence.encodeAccessories(emptySet()).isEmpty())
    }
}
