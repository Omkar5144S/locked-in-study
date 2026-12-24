package app.omkar.lockedin.nativeui.data

/**
 * Milestone U1: pure auto-update availability rules (no Android deps so unit tests run on JVM).
 */
object UpdateAvailabilityLogic {
    /** Silent check throttle: once per 12h. */
    const val CHECK_INTERVAL_MS: Long = 12L * 60L * 60L * 1000L

    /** "Later" snooze duration: 24h. */
    const val LATER_SUPPRESS_MS: Long = 24L * 60L * 60L * 1000L

    enum class UpdateDownloadAction {
        DIRECT_DOWNLOAD,
        PERMISSION_GATED,
        OPEN_RELEASE_PAGE
    }

    /** Resolves which update action runs when user taps Download. */
    fun resolveDownloadAction(
        apkUrl: String?,
        canRequestPackageInstalls: Boolean
    ): UpdateDownloadAction = when {
        apkUrl.isNullOrBlank() -> UpdateDownloadAction.OPEN_RELEASE_PAGE
        !canRequestPackageInstalls -> UpdateDownloadAction.PERMISSION_GATED
        else -> UpdateDownloadAction.DIRECT_DOWNLOAD
    }

    /** True while a "Later" snooze window is still active. */
    fun isSuppressedByLater(nowMs: Long, snoozedUntilMs: Long): Boolean =
        snoozedUntilMs > 0L && nowMs < snoozedUntilMs

    /** Latest release tag helpers strip a leading "v"/"V". */
    fun normalizeVersion(raw: String): String = raw.trim().trimStart('v', 'V')

    /** True when a new check is allowed by the 12h throttle (or clock moved backwards/never checked). */
    fun shouldCheck(nowMs: Long, lastCheckMs: Long): Boolean {
        if (lastCheckMs <= 0L) return true
        if (nowMs < lastCheckMs) return true
        return (nowMs - lastCheckMs) >= CHECK_INTERVAL_MS
    }

    /** Numeric version comparison (supports 3, 4, or 5 dot-separated segments). */
    fun isNewer(remote: String, installed: String): Boolean {
        val r = parseParts(remote)
        val i = parseParts(installed)
        val len = maxOf(3, r.size, i.size)
        for (idx in 0 until len) {
            val a = r.getOrElse(idx) { 0 }
            val b = i.getOrElse(idx) { 0 }
            if (a != b) return a > b
        }
        return false
    }

    private fun parseParts(raw: String): List<Int> =
        normalizeVersion(raw).substringBefore('-').split('.').map { seg ->
            seg.takeWhile { it.isDigit() }.toIntOrNull() ?: 0
        }

    /** Human relative label for the last successful check, e.g. "2 min ago". */
    fun relativeAge(checkedAtMs: Long, nowMs: Long): String {
        if (checkedAtMs <= 0L) return "never"
        val diff = (nowMs - checkedAtMs).coerceAtLeast(0L)
        val mins = diff / 60_000L
        if (mins < 1L) return "just now"
        if (mins < 60L) return "$mins min ago"
        val hours = mins / 60L
        if (hours < 24L) return "$hours h ago"
        return "${hours / 24L} d ago"
    }

    /**
     * Banner version to show (normalized without "v") when a newer release exists and the user
     * has not dismissed or snoozed it via "Later" within the last 24h. Null when nothing to show.
     */
    fun bannerVersion(
        latestVersion: String?,
        installedVersion: String,
        dismissed: Boolean,
        nowMs: Long = 0L,
        snoozedUntilMs: Long = 0L
    ): String? {
        val latest = latestVersion?.trim().orEmpty()
        if (latest.isBlank() || dismissed) return null
        if (isSuppressedByLater(nowMs, snoozedUntilMs)) return null
        if (!isNewer(latest, installedVersion)) return null
        return normalizeVersion(latest)
    }

    /** Spoken/label form for a version: "v3.2.11". */
    fun versionLabel(raw: String): String = "v${normalizeVersion(raw)}"
}
