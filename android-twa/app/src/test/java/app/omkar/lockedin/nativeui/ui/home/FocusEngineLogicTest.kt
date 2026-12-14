package app.omkar.lockedin.nativeui.ui.home

import app.omkar.lockedin.nativeui.audio.SoundThrottle
import app.omkar.lockedin.nativeui.audio.UiSoundEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusEngineLogicTest {

    @Test
    fun `bento column weights sum to 1 with 32-38-30 split`() {
        assertEquals(0.32f, FocusEngineLogic.COLUMN_WEIGHT_FOCUS, 0.0001f)
        assertEquals(0.38f, FocusEngineLogic.COLUMN_WEIGHT_PLAN, 0.0001f)
        assertEquals(0.30f, FocusEngineLogic.COLUMN_WEIGHT_METRICS, 0.0001f)
        val sum = FocusEngineLogic.COLUMN_WEIGHT_FOCUS +
            FocusEngineLogic.COLUMN_WEIGHT_PLAN +
            FocusEngineLogic.COLUMN_WEIGHT_METRICS
        assertEquals(1.0f, sum, 0.0001f)
    }

    @Test
    fun `orbital ring is 240 degree arc not full circle`() {
        assertEquals(240f, FocusEngineLogic.ORBITAL_SWEEP_ANGLE, 0.0001f)
        assertTrue(FocusEngineLogic.ORBITAL_SWEEP_ANGLE < 360f)
    }

    @Test
    fun `momentum thresholds transition at 5, 25, and 60 minutes`() {
        assertEquals(MomentumState.WARMING_UP, FocusEngineLogic.momentumForElapsedMinutes(0L))
        assertEquals(MomentumState.WARMING_UP, FocusEngineLogic.momentumForElapsedMinutes(4L))
        assertEquals(MomentumState.LOCKED_IN, FocusEngineLogic.momentumForElapsedMinutes(5L))
        assertEquals(MomentumState.LOCKED_IN, FocusEngineLogic.momentumForElapsedMinutes(24L))
        assertEquals(MomentumState.IN_FLOW, FocusEngineLogic.momentumForElapsedMinutes(25L))
        assertEquals(MomentumState.IN_FLOW, FocusEngineLogic.momentumForElapsedMinutes(59L))
        assertEquals(MomentumState.OVERDRIVE, FocusEngineLogic.momentumForElapsedMinutes(60L))
        assertEquals(MomentumState.OVERDRIVE, FocusEngineLogic.momentumForElapsedMinutes(120L))
    }

    @Test
    fun `elapsed focus minutes computed for countdown and stopwatch modes`() {
        val countdownMins = FocusEngineLogic.elapsedFocusMinutes(
            mode = FocusMode.Pomodoro,
            totalDurationMs = 25 * 60_000L,
            remainingMs = 18 * 60_000L,
            elapsedMs = 0L
        )
        assertEquals(7L, countdownMins)

        val stopwatchMins = FocusEngineLogic.elapsedFocusMinutes(
            mode = FocusMode.Stopwatch,
            totalDurationMs = 0L,
            remainingMs = 0L,
            elapsedMs = 32 * 60_000L
        )
        assertEquals(32L, stopwatchMins)
    }

    @Test
    fun `preset mapping covers 25, 50, 90, and Flow`() {
        assertEquals(listOf("25", "50", "90", "Flow"), FocusPreset.entries.map { it.label })
        assertEquals(FocusPreset.P25, FocusEngineLogic.activePreset(FocusMode.Pomodoro, 25 * 60_000L))
        assertEquals(FocusPreset.P50, FocusEngineLogic.activePreset(FocusMode.DeepWork, 50 * 60_000L))
        assertEquals(FocusPreset.P90, FocusEngineLogic.activePreset(FocusMode.Custom, 90 * 60_000L))
        assertNull(FocusEngineLogic.activePreset(FocusMode.Custom, 35 * 60_000L))
        assertEquals(FocusPreset.FLOW, FocusEngineLogic.activePreset(FocusMode.Stopwatch, 0L))
    }

    @Test
    fun `sound throttle enforces 200ms minimum interval and preset sound event exists`() {
        assertEquals(200L, SoundThrottle.MIN_INTERVAL_MS)
        assertTrue(SoundThrottle.shouldPlay(0L, 100L))
        assertFalse(SoundThrottle.shouldPlay(1000L, 1199L))
        assertTrue(SoundThrottle.shouldPlay(1000L, 1200L))
        assertTrue(UiSoundEvent.entries.contains(UiSoundEvent.PRESET_CHANGE))
    }
}
