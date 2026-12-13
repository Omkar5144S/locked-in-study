package app.omkar.lockedin.nativeui.ui.theme

import android.os.Build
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
        return runCatching {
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

    /** Button tap and generic success. */
    fun confirm() = perform(HapticFeedbackConstants.CONFIRM)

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
            HapticFeedbackConstants.CONFIRM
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

    /** Short clock tick for a finished focus timer. */
    fun timerComplete() = perform(HapticFeedbackConstants.CLOCK_TICK)
}

@Composable
fun rememberLockedInHaptics(): LockedInHaptics {
    val view = LocalView.current
    return remember(view) { LockedInHaptics(view) }
}
