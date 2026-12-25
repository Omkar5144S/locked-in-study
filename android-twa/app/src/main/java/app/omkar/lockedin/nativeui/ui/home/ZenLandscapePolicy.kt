package app.omkar.lockedin.nativeui.ui.home

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import androidx.core.content.edit

/**
 * Persistence & orientation helpers for the Zen Landscape toggle (workaround for devices
 * like Vivo Y33s / Funtouch OS where system auto-rotate may be restricted) and ambient glow phase.
 */
object ZenLandscapePolicy {
    const val PREFS_NAME = "locked_in_focus_prefs"
    const val KEY_ZEN_LANDSCAPE_ENABLED = "zen_landscape_enabled"

    fun findActivity(context: Context): Activity? {
        var current: Context? = context
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return null
    }

    fun shouldShowLandscapeDashboard(
        isLandscape: Boolean,
        widthDp: Int,
        zenLandscapeEnabled: Boolean
    ): Boolean = isLandscape && (shouldUseSplitView(widthDp) || zenLandscapeEnabled)

    fun requestedOrientationFor(enabled: Boolean): Int =
        if (enabled) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED

    fun toggle(current: Boolean): Boolean = !current

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_ZEN_LANDSCAPE_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_ZEN_LANDSCAPE_ENABLED, enabled) }
    }

    /**
     * Timer visual phase for the ambient glow border:
     * - 0–5m: WARMING_UP (Amber)
     * - 5–20m: DEEP_FOCUS (Indigo)
     * - 20m+: RECOVERY (Emerald)
     */
    enum class GlowPhase {
        WARMING_UP,
        DEEP_FOCUS,
        RECOVERY
    }

    fun resolveGlowPhase(elapsedMs: Long, isPowerBreak: Boolean): GlowPhase {
        if (isPowerBreak) return GlowPhase.RECOVERY
        val elapsedMinutes = (elapsedMs / 60_000L).coerceAtLeast(0L)
        return when {
            elapsedMinutes < 5L -> GlowPhase.WARMING_UP
            elapsedMinutes < 20L -> GlowPhase.DEEP_FOCUS
            else -> GlowPhase.RECOVERY
        }
    }

    /**
     * Adaptive Study landscape layout breakpoint (matches complete-and-verify.md 720dp rule).
     * >= 720dp renders two-pane split view (timer | notes); narrower windows stay single column.
     */
    fun shouldUseSplitView(widthDp: Int): Boolean = widthDp >= 720

    /**
     * Prefer reduced ambient/blur effects in landscape to keep 60/120Hz frame pacing stable
     * on mid-range GPUs (e.g. Vivo Y33s) without changing portrait visuals.
     */
    fun shouldReduceEffectsInLandscape(isLandscape: Boolean): Boolean = isLandscape

    /**
     * Force PerformanceMode.REDUCED-equivalent draw budget in landscape when GPU-bound.
     * Matches v3.3.0.8.1.2 G1b: disables infinite radial glow pulse and continuous transitions.
     */
    fun shouldForceReducedPerformance(isLandscape: Boolean): Boolean = isLandscape
}
