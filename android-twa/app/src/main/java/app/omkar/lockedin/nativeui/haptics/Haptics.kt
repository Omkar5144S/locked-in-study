package app.omkar.lockedin.nativeui.haptics

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.platform.LocalView
import app.omkar.lockedin.nativeui.audio.UiSoundPlayer

/**
 * Reusable tactile haptic waveform definitions (v3.5.7 G4; consolidated v3.5.8 G0.5).
 *
 * Note: basic LRAs (e.g. Vivo Y33s) may collapse multi-pulse waveforms to a
 * single buzz when `hasAmplitudeControl()` is false; amplitude-less fallback is
 * handled automatically in [LockedInHaptics.performPattern].
 */
data class HapticWaveform(
    val timings: LongArray,
    val amplitudes: IntArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is HapticWaveform) return false
        return timings.contentEquals(other.timings) && amplitudes.contentEquals(other.amplitudes)
    }

    override fun hashCode(): Int = 31 * timings.contentHashCode() + amplitudes.contentHashCode()
}

object TactileWaveforms {
    val CELEBRATE = HapticWaveform(
        timings = longArrayOf(0L, 50L, 100L, 50L, 100L),
        amplitudes = intArrayOf(0, 255, 0, 128, 0)
    )
    val STAMP = HapticWaveform(
        timings = longArrayOf(0L, 40L, 80L),
        amplitudes = intArrayOf(0, 255, 100)
    )
    val SETTLE = HapticWaveform(
        timings = longArrayOf(0L, 20L),
        amplitudes = intArrayOf(0, 50)
    )
    /** Crisp double-tick waveform for shape conversion snap (v3.5.8 G0.5 rec3 / G4). */
    val SNAP = HapticWaveform(
        timings = longArrayOf(0L, 20L, 40L, 20L, 40L),
        amplitudes = intArrayOf(0, 180, 0, 180, 0)
    )
    /** Subtle single-tick waveform for flashcard mastery (v3.5.9 G3). */
    val MASTER = HapticWaveform(
        timings = longArrayOf(0L, 15L),
        amplitudes = intArrayOf(0, 100)
    )
}

/**
 * Unified tactile haptic feedback facade (consolidated from dual Haptics.kt files in v3.5.8 G0.5).
 *
 * Rules:
 * - Call only on the UI thread in response to user interactions or discrete state transitions.
 * - Never fire on every recomposition.
 * - Respects system haptic feedback settings (delegated to OS on API 33+, checked via Settings.System on API < 33).
 * - Never uses FLAG_IGNORE_GLOBAL_SETTING.
 */
object Haptics {

    internal fun isSystemHapticEnabled(context: Context): Boolean {
        // On API 33+, Settings.System.HAPTIC_FEEDBACK_ENABLED is deprecated and
        // View.performHapticFeedback() respects the system setting natively without FLAG_IGNORE_GLOBAL_SETTING.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return true
        return runCatching {
            @Suppress("DEPRECATION")
            Settings.System.getInt(
                context.contentResolver,
                Settings.System.HAPTIC_FEEDBACK_ENABLED,
                1
            ) != 0
        }.getOrDefault(true)
    }

    internal fun confirmConstantForApi(sdkInt: Int): Int =
        if (sdkInt >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM
        else HapticFeedbackConstants.VIRTUAL_KEY

    internal fun warnConstantForApi(sdkInt: Int): Int =
        if (sdkInt >= Build.VERSION_CODES.R) HapticFeedbackConstants.REJECT
        else HapticFeedbackConstants.LONG_PRESS

    internal fun celebrateConstantForApi(sdkInt: Int): Int =
        if (sdkInt >= Build.VERSION_CODES.R) HapticFeedbackConstants.VIRTUAL_KEY_RELEASE
        else HapticFeedbackConstants.CLOCK_TICK

    fun select(v: View) {
        if (!isSystemHapticEnabled(v.context)) return
        v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    fun confirm(v: View) {
        if (!isSystemHapticEnabled(v.context)) return
        v.performHapticFeedback(confirmConstantForApi(Build.VERSION.SDK_INT))
    }

    fun warn(v: View) {
        if (!isSystemHapticEnabled(v.context)) return
        v.performHapticFeedback(warnConstantForApi(Build.VERSION.SDK_INT))
    }

    fun celebrate(v: View) {
        if (!isSystemHapticEnabled(v.context)) return
        v.performHapticFeedback(celebrateConstantForApi(Build.VERSION.SDK_INT))
    }
}

/**
 * R4 haptic vocabulary. One place maps an event to a system haptic, and the
 * system "haptic feedback" setting is always respected — never vibrate on
 * scroll and never bypass the user's choice with FLAG_IGNORE_GLOBAL_SETTING.
 */
class LockedInHaptics(private val view: View) {
    private fun isEnabled(): Boolean {
        if (!UiSoundPlayer.isHapticsSettingEnabled(view.context)) return false
        return Haptics.isSystemHapticEnabled(view.context)
    }

    private fun perform(constant: Int) {
        if (isEnabled()) view.performHapticFeedback(constant)
    }

    private fun confirmConstant(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }

    /** Button tap and generic success. */
    fun confirm() = perform(confirmConstant())

    /** Validation failure / rejected action. */
    fun reject() = perform(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.REJECT
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
    )

    fun toggleOn() = perform(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.TOGGLE_ON
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
    )

    fun toggleOff() = perform(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.TOGGLE_OFF
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
    )

    fun longPress() = perform(HapticFeedbackConstants.LONG_PRESS)

    /** Subtle tick for tab switches and selection steps. */
    fun textureTick() = perform(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HapticFeedbackConstants.SEGMENT_TICK
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
    )

    private fun performPattern(
        timings: LongArray,
        amplitudes: IntArray,
        fallback: () -> Unit = { view.performHapticFeedback(confirmConstant()) }
    ) {
        if (!isEnabled()) return
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (view.context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            view.context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator != null && vibrator.hasVibrator()) {
            runCatching {
                if (vibrator.hasAmplitudeControl()) {
                    vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
                } else {
                    vibrator.vibrate(VibrationEffect.createWaveform(timings, -1))
                }
            }.onFailure {
                fallback()
            }
        } else {
            fallback()
        }
    }

    /** Rising three-pulse pattern for a finished focus timer. */
    fun timerComplete() = performPattern(
        timings = longArrayOf(0L, 35L, 55L, 45L, 55L, 65L),
        amplitudes = intArrayOf(0, 110, 0, 175, 0, 240)
    )

    /** Celebratory pattern for a streak milestone. */
    fun streakMilestone() = performPattern(
        timings = longArrayOf(0L, 40L, 50L, 45L, 50L, 80L),
        amplitudes = intArrayOf(0, 140, 0, 190, 0, 255)
    )

    /** v3.5.7 G4 tactile waveform: celebrate (`[0,50,100,50,100]` / `[0,255,0,128,0]`). */
    fun celebrate() = performPattern(
        timings = TactileWaveforms.CELEBRATE.timings,
        amplitudes = TactileWaveforms.CELEBRATE.amplitudes
    )

    /** v3.5.7 G4 tactile waveform: stamp (`[0,40,80]` / `[0,255,100]`). */
    fun stamp() = performPattern(
        timings = TactileWaveforms.STAMP.timings,
        amplitudes = TactileWaveforms.STAMP.amplitudes
    )

    /** v3.5.7 G4 tactile waveform: settle (`[0,20]` / `[0,50]`). */
    fun settle() = performPattern(
        timings = TactileWaveforms.SETTLE.timings,
        amplitudes = TactileWaveforms.SETTLE.amplitudes
    )

    /** v3.5.8 G0.5 rec3 / G4 tactile waveform: crisp double-tick snap (`[0,20,40,20,40]` / `[0,180,0,180,0]`). */
    fun snap() = performPattern(
        timings = TactileWaveforms.SNAP.timings,
        amplitudes = TactileWaveforms.SNAP.amplitudes,
        fallback = {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            view.postDelayed({ view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }, 40L)
        }
    )

    /**
     * v3.5.9 G3 tactile haptic for card mastery completion.
     * Uses `PRIMITIVE_TICK` on API 31+ when supported, otherwise dispatches [TactileWaveforms.MASTER]
     * (`[0,15]` / `[0,100]`) with `CLOCK_TICK` fallback on API 26–30.
     */
    fun master() {
        if (!isEnabled()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibrator = (view.context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            if (vibrator != null && vibrator.hasVibrator() &&
                runCatching { vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_TICK) }.getOrDefault(false)
            ) {
                runCatching {
                    vibrator.vibrate(
                        VibrationEffect.startComposition()
                            .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.7f)
                            .compose()
                    )
                    return
                }
            }
        }
        performPattern(
            timings = TactileWaveforms.MASTER.timings,
            amplitudes = TactileWaveforms.MASTER.amplitudes,
            fallback = { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
        )
    }

    /** Dispatch a [HapticWaveform] using VibratorManager (API 31+) or Vibrator (API 26–30). */
    fun performWaveform(waveform: HapticWaveform) = performPattern(
        timings = waveform.timings,
        amplitudes = waveform.amplitudes
    )
}

@Composable
fun rememberLockedInHaptics(): LockedInHaptics {
    val view = LocalView.current
    return remember(view) { LockedInHaptics(view) }
}

class HapticsController(private val viewProvider: () -> View?) {
    fun select() {
        viewProvider()?.let(Haptics::select)
    }

    fun confirm() {
        viewProvider()?.let(Haptics::confirm)
    }

    fun warn() {
        viewProvider()?.let(Haptics::warn)
    }

    fun celebrate() {
        viewProvider()?.let(Haptics::celebrate)
    }
}

val LocalHaptics = compositionLocalOf { HapticsController { null } }

@Composable
fun rememberHapticsController(): HapticsController {
    val view = LocalView.current
    return remember(view) { HapticsController { view } }
}

/**
 * Tactile clickable modifier (v3.4.1.8 G6): fires [Haptics.select] on tap before [onClick].
 * Respects system haptic feedback settings automatically.
 */
fun Modifier.hapticClickable(
    enabled: Boolean = true,
    onClickLabel: String? = null,
    onClick: () -> Unit
): Modifier = composed {
    val view = LocalView.current
    this.clickable(
        enabled = enabled,
        onClickLabel = onClickLabel
    ) {
        runCatching { Haptics.select(view) }
        onClick()
    }
}
