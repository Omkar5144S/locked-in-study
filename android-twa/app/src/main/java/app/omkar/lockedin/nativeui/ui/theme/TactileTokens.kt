package app.omkar.lockedin.nativeui.ui.theme

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Immutable
import app.omkar.lockedin.nativeui.haptics.HapticWaveform
import app.omkar.lockedin.nativeui.haptics.TactileWaveforms

/**
 * Tactile Focus reusable token bundle (v3.5.7 G5).
 *
 * Defines elevation stops, spring/flip motion specs, and haptic waveform references
 * without force-binding existing screens (screen adoption is Batch 2).
 */
@Immutable
data class TactileMotionSpecs(
    val snappyStiffness: Float = 400f,
    val snappyDamping: Float = 0.7f,
    val stampStiffness: Float = 300f,
    val stampDamping: Float = 0.6f,
    val cardFlipDurationMs: Int = 360
) {
    fun <T> snappySpring(): SpringSpec<T> = spring(
        stiffness = snappyStiffness,
        dampingRatio = snappyDamping
    )

    fun <T> stampSpring(): SpringSpec<T> = spring(
        stiffness = stampStiffness,
        dampingRatio = stampDamping
    )

    fun <T> cardFlip(): TweenSpec<T> = tween(
        durationMillis = cardFlipDurationMs,
        easing = FastOutSlowInEasing
    )

    companion object {
        val Default = TactileMotionSpecs()
    }
}

enum class TactileHaptic(val waveform: HapticWaveform) {
    CELEBRATE(TactileWaveforms.CELEBRATE),
    STAMP(TactileWaveforms.STAMP),
    SETTLE(TactileWaveforms.SETTLE),
    SNAP(TactileWaveforms.SNAP),
    MASTER(TactileWaveforms.MASTER)
}

@Immutable
data class TactileElevationStops(
    val l0: MatteElevationSpec = MatteElevationTokens.L0,
    val l1: MatteElevationSpec = MatteElevationTokens.L1,
    val l2: MatteElevationSpec = MatteElevationTokens.L2
) {
    fun forLevel(level: MatteElevationLevel): MatteElevationSpec = when (level) {
        MatteElevationLevel.L0 -> l0
        MatteElevationLevel.L1 -> l1
        MatteElevationLevel.L2 -> l2
    }

    companion object {
        val Default = TactileElevationStops()
    }
}

object TactileTokens {
    val elevation: TactileElevationStops = TactileElevationStops.Default
    val motion: TactileMotionSpecs = TactileMotionSpecs.Default
    val haptics: List<TactileHaptic> = TactileHaptic.entries
}
