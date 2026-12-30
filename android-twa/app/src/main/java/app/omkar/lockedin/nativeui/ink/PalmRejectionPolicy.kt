package app.omkar.lockedin.nativeui.ink

/**
 * v3.5.0 G4: Pure-Kotlin palm rejection policy complementing touch-major heuristics.
 * Ignores finger touches within [DEFAULT_WINDOW_NS] (2500 ms) of the last stylus event
 * unless the user is intentionally using a Pan/Zoom tool.
 */
object PalmRejectionPolicy {
    const val DEFAULT_WINDOW_NS: Long = 2_500_000_000L
    const val DEFAULT_WINDOW_MS: Long = 2_500L

    fun shouldRejectFingerTouch(
        isStylus: Boolean,
        isMouse: Boolean,
        isPanOrZoomTool: Boolean,
        nowNs: Long,
        lastPenEventNs: Long,
        windowNs: Long = DEFAULT_WINDOW_NS
    ): Boolean {
        if (isStylus || isMouse || isPanOrZoomTool) return false
        if (lastPenEventNs <= 0L || windowNs <= 0L) return false
        val elapsed = nowNs - lastPenEventNs
        return elapsed in 0L until windowNs
    }

    /** Millisecond convenience overload matching the exact 2500ms palm rejection cooldown. */
    fun shouldRejectFingerTouchMs(
        isStylus: Boolean,
        isMouse: Boolean,
        isPanToolActive: Boolean,
        nowMs: Long,
        lastPenEventMs: Long,
        windowMs: Long = DEFAULT_WINDOW_MS
    ): Boolean {
        if (isStylus || isMouse || isPanToolActive) return false
        if (lastPenEventMs <= 0L || windowMs <= 0L) return false
        val elapsed = nowMs - lastPenEventMs
        return elapsed in 0L until windowMs
    }
}
