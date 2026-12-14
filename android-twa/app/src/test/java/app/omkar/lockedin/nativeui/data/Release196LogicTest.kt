package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.nativeui.audio.SoundThrottle
import app.omkar.lockedin.nativeui.audio.UiSoundEvent
import app.omkar.lockedin.nativeui.ui.theme.LockedInMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Release196LogicTest {

    @Test
    fun soundEventMapCoversAllTwelveRequiredEvents() {
        val expected = setOf(
            UiSoundEvent.TAB_CHANGE,
            UiSoundEvent.TAP,
            UiSoundEvent.TOGGLE_ON,
            UiSoundEvent.TOGGLE_OFF,
            UiSoundEvent.SUCCESS,
            UiSoundEvent.ERROR,
            UiSoundEvent.TIMER_START,
            UiSoundEvent.TIMER_COMPLETE,
            UiSoundEvent.COIN_AWARD,
            UiSoundEvent.PET_TAP,
            UiSoundEvent.STREAK_MILESTONE,
            UiSoundEvent.NOTE_SAVED
        )
        assertTrue(UiSoundEvent.entries.toSet().containsAll(expected))
    }

    @Test
    fun soundThrottleEnforces200MsMinimumInterval() {
        assertEquals(200L, SoundThrottle.MIN_INTERVAL_MS)
        assertTrue(SoundThrottle.shouldPlay(lastPlayedAtMs = 0L, nowMs = 500L))
        assertFalse(SoundThrottle.shouldPlay(lastPlayedAtMs = 500L, nowMs = 699L))
        assertTrue(SoundThrottle.shouldPlay(lastPlayedAtMs = 500L, nowMs = 700L))
    }

    @Test
    fun motionDurationRespectsAnimatorScaleAndCapsAt400Ms() {
        assertEquals(0, LockedInMotion.duration(baseMs = 300, scale = 0f))
        assertEquals(150, LockedInMotion.duration(baseMs = 300, scale = 0.5f))
        assertEquals(400, LockedInMotion.duration(baseMs = 300, scale = 2.0f))
        assertEquals(400, LockedInMotion.MAX_DURATION_MS)
    }
}
