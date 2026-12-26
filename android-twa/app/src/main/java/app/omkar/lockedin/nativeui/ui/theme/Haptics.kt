package app.omkar.lockedin.nativeui.ui.theme

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

/**
 * R4 haptic vocabulary. One place maps an event to a system haptic, and the
 * system "haptic feedback" setting is always respected — never vibrate on
 * scroll and never bypass the user's choice with FLAG_IGNORE_GLOBAL_SETTING.
 */
class LockedInHaptics(private val view: View) {
    private fun isEnabled(): Boolean {
        if (!app.omkar.lockedin.nativeui.audio.UiSoundPlayer.isHapticsSettingEnabled(view.context)) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return true
        return runCatching {
            @Suppress("DEPRECATION")
            Settings.System.getInt(
                view.context.contentResolver,
                Settings.System.HAPTIC_FEEDBACK_ENABLED,
                1
            ) == 1
        }.getOrDefault(true)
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

    private fun performPattern(timings: LongArray, amplitudes: IntArray) {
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
                view.performHapticFeedback(confirmConstant())
            }
        } else {
            view.performHapticFeedback(confirmConstant())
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
}

@Composable
fun rememberLockedInHaptics(): LockedInHaptics {
    val view = LocalView.current
    return remember(view) { LockedInHaptics(view) }
}
