package app.omkar.lockedin.nativeui.haptics

import android.content.Context
import android.os.Build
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

/**
 * Unified tactile haptic feedback helpers (v3.3.0.8.1.4).
 *
 * Rules:
 * - Call only on the UI thread in response to user interactions or discrete state transitions.
 * - Never fire on every recomposition.
 * - Respects system haptic feedback settings (delegated to OS on API 33+, checked via Settings.System on API < 33).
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
