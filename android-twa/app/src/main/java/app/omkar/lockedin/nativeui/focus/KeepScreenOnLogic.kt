package app.omkar.lockedin.nativeui.focus

/**
 * S1: Screen keep-on policy during active focus sessions.
 * Uses Activity window FLAG_KEEP_SCREEN_ON (zero extra permissions; auto-releases on pause).
 */
object KeepScreenOnLogic {
    const val PREF_KEY = "keep_screen_on_during_focus"
    const val DEFAULT_ENABLED = true
    const val BACKGROUND_GRACE_MS = 30_000L

    fun shouldKeepScreenOn(
        isFocusing: Boolean,
        isPaused: Boolean,
        settingEnabled: Boolean,
        backgroundElapsedMs: Long = 0L
    ): Boolean {
        if (!settingEnabled) return false
        if (!isFocusing || isPaused) return false
        if (backgroundElapsedMs >= BACKGROUND_GRACE_MS) return false
        return true
    }
}
