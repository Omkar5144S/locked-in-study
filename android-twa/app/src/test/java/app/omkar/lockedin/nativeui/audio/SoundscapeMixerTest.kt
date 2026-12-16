package app.omkar.lockedin.nativeui.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundscapeMixerTest {

    @Test
    fun volumeClampingHandlesOutOfBoundsAndNonFinite() {
        assertEquals(0f, SoundscapeMixLogic.clampVolume(-0.4f), 0.001f)
        assertEquals(1f, SoundscapeMixLogic.clampVolume(1.8f), 0.001f)
        assertEquals(0f, SoundscapeMixLogic.clampVolume(Float.NaN), 0.001f)
        assertEquals(0f, SoundscapeMixLogic.clampVolume(Float.POSITIVE_INFINITY), 0.001f)
        assertEquals(0.65f, SoundscapeMixLogic.clampVolume(0.65f), 0.001f)
    }

    @Test
    fun effectiveGainsMultiplyMasterAndRespectSecondaryEnabled() {
        val disabled = SoundscapeState(
            volume = 0.8f,
            primaryVolume = 0.5f,
            secondaryEnabled = false,
            secondaryVolume = 0.9f
        )
        assertEquals(0.4f, SoundscapeMixLogic.effectivePrimaryGain(disabled), 0.001f)
        assertEquals(0f, SoundscapeMixLogic.effectiveSecondaryGain(disabled), 0.001f)

        val enabled = disabled.copy(secondaryEnabled = true)
        assertEquals(0.72f, SoundscapeMixLogic.effectiveSecondaryGain(enabled), 0.001f)
    }

    @Test
    fun balanceCrossfadesPrimaryAndSecondary() {
        val base = SoundscapeState()
        val left = SoundscapeMixLogic.applyBalance(base, 0f)
        assertEquals(1f, left.primaryVolume, 0.001f)
        assertEquals(0f, left.secondaryVolume, 0.001f)
        assertTrue(left.secondaryEnabled)

        val mid = SoundscapeMixLogic.applyBalance(base, 0.5f)
        assertEquals(1f, mid.primaryVolume, 0.001f)
        assertEquals(1f, mid.secondaryVolume, 0.001f)

        val right = SoundscapeMixLogic.applyBalance(base, 1f)
        assertEquals(0f, right.primaryVolume, 0.001f)
        assertEquals(1f, right.secondaryVolume, 0.001f)
    }

    @Test
    fun prefsSnapshotRoundTripsAndClamps() {
        val original = SoundscapeState(
            activeTrack = SoundscapeTrack.LOFI_STUDY_WARMTH,
            isPlaying = true,
            volume = 0.6f,
            autoStopWithTimer = true,
            primaryVolume = 0.9f,
            secondaryTrack = SoundscapeTrack.CRACKLING_FIREPLACE,
            secondaryEnabled = true,
            secondaryVolume = 0.4f
        )
        val restored = SoundscapeMixLogic.fromPrefsMap(SoundscapeMixLogic.toPrefsMap(original))
        assertEquals(original.activeTrack, restored.activeTrack)
        assertFalse(restored.isPlaying) // never auto-plays on cold restore
        assertEquals(0.6f, restored.volume, 0.001f)
        assertTrue(restored.autoStopWithTimer)
        assertEquals(0.9f, restored.primaryVolume, 0.001f)
        assertEquals(SoundscapeTrack.CRACKLING_FIREPLACE, restored.secondaryTrack)
        assertTrue(restored.secondaryEnabled)
        assertEquals(0.4f, restored.secondaryVolume, 0.001f)
    }

    @Test
    fun secondaryLayerPausesWhenPrimaryLosesAudioFocus() {
        val playingDual = SoundscapeState(isPlaying = true, secondaryEnabled = true)
        assertTrue(SoundscapeMixLogic.shouldSecondaryPlay(playingDual))

        val focusLost = playingDual.copy(isPlaying = false)
        assertFalse(SoundscapeMixLogic.shouldSecondaryPlay(focusLost))
    }
}
