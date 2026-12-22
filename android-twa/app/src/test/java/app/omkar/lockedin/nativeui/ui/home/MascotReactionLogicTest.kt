package app.omkar.lockedin.nativeui.ui.home

import app.omkar.lockedin.nativeui.data.PetMood
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MascotReactionLogicTest {

    @Test
    fun constantsMatchSpec() {
        assertEquals(3000, MascotReactionLogic.IDLE_BOB_LOOP_MS)
        assertEquals(2000L, MascotReactionLogic.SAD_REACTION_MS)
        assertEquals(5, MascotReactionLogic.SPARKLE_PARTICLES)
        assertEquals(400L, MascotReactionLogic.SPARKLE_DURATION_MS)
    }

    @Test
    fun sparkleCountHonoursReducedMotionAndGainBounds() {
        assertEquals(0, MascotReactionLogic.sparkleCountForXpGain(10, reducedMotion = true))
        assertEquals(0, MascotReactionLogic.sparkleCountForXpGain(0, reducedMotion = false))
        assertEquals(0, MascotReactionLogic.sparkleCountForXpGain(-4, reducedMotion = false))
        assertEquals(1, MascotReactionLogic.sparkleCountForXpGain(1, reducedMotion = false))
        assertEquals(1, MascotReactionLogic.sparkleCountForXpGain(2, reducedMotion = false))
        assertEquals(2, MascotReactionLogic.sparkleCountForXpGain(5, reducedMotion = false))
        assertEquals(5, MascotReactionLogic.sparkleCountForXpGain(10, reducedMotion = false))
        assertEquals(5, MascotReactionLogic.sparkleCountForXpGain(999, reducedMotion = false))
    }

    @Test
    fun sadReactionOnlyOnBrokenStreak() {
        assertTrue(MascotReactionLogic.shouldPlaySadReaction(previousStreakDays = 5, currentStreakDays = 0))
        assertFalse(MascotReactionLogic.shouldPlaySadReaction(previousStreakDays = 0, currentStreakDays = 0))
        assertFalse(MascotReactionLogic.shouldPlaySadReaction(previousStreakDays = 5, currentStreakDays = 6))
        assertFalse(MascotReactionLogic.shouldPlaySadReaction(previousStreakDays = 0, currentStreakDays = 1))
    }

    @Test
    fun moodSettlesBackToIdleRegardlessOfReducedMotion() {
        assertEquals(PetMood.IDLE, MascotReactionLogic.nextMoodAfterSad(reducedMotion = false))
        assertEquals(PetMood.IDLE, MascotReactionLogic.nextMoodAfterSad(reducedMotion = true))
        assertEquals(PetMood.IDLE, MascotReactionLogic.nextMoodAfterCelebrate(reducedMotion = false))
        assertEquals(PetMood.IDLE, MascotReactionLogic.nextMoodAfterCelebrate(reducedMotion = true))
    }

    @Test
    fun sadMoodHasLabel() {
        assertTrue(PetMood.SAD.label.isNotBlank())
    }
}
