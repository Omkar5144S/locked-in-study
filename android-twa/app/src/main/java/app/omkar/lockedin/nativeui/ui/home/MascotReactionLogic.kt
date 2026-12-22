package app.omkar.lockedin.nativeui.ui.home

import app.omkar.lockedin.nativeui.data.PetMood

/**
 * Pure mascot reaction constants/functions shared by the Focus companion UI and unit tests.
 * Every motion-producing helper honors reduced motion by returning a neutral/empty result.
 */
internal object MascotReactionLogic {
    const val IDLE_BOB_LOOP_MS = 3000
    const val SAD_REACTION_MS = 2000L
    const val SPARKLE_PARTICLES = 5
    const val SPARKLE_DURATION_MS = 400L

    /** 0 when motion is reduced or there is no gain; otherwise 1..5 scaled by gain/2. */
    fun sparkleCountForXpGain(xpGain: Int, reducedMotion: Boolean): Int {
        if (reducedMotion || xpGain <= 0) return 0
        return (xpGain / 2).coerceIn(1, SPARKLE_PARTICLES)
    }

    /** A broken streak (had days, now zero) triggers a short sad reaction. */
    fun shouldPlaySadReaction(previousStreakDays: Int, currentStreakDays: Int): Boolean =
        previousStreakDays > 0 && currentStreakDays == 0

    /** Sad always settles back to idle; reduced motion just skips the transition. */
    @Suppress("UNUSED_PARAMETER")
    fun nextMoodAfterSad(reducedMotion: Boolean): PetMood = PetMood.IDLE

    /** Celebration always settles back to idle; reduced motion just skips the transition. */
    @Suppress("UNUSED_PARAMETER")
    fun nextMoodAfterCelebrate(reducedMotion: Boolean): PetMood = PetMood.IDLE
}
