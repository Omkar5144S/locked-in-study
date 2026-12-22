package app.omkar.lockedin.nativeui.data

/**
 * Milestone U1: pure auto-update availability rules (no Android deps so unit tests run on JVM).
 */
object UpdateAvailabilityLogic {
    /** Silent check throttle: once per 12h. */
    const val CHECK_INTERVAL_MS: Long = 12L * 60L * 60L * 1000L

    /** Latest release tag helpers strip a leading "v"/"V". */
    fun normalizeVersion(raw: String): String = raw.trim().trimStart('v', 'V')

    /** True when a new check is allowed by the 12h throttle (or clock moved backwards/never checked). */
    fun shouldCheck(nowMs: Long, lastCheckMs: Long): Boolean {
        if (lastCheckMs <= 0L) return true
        if (nowMs < lastCheckMs) return true
        return (nowMs - lastCheckMs) >= CHECK_INTERVAL_MS
    }

    /** Numeric semver comparison (major.minor.patch, ignores pre-release suffixes). */
    fun isNewer(remote: String, installed: String): Boolean {
        val r = parseParts(remote)
        val i = parseParts(installed)
        for (idx in 0 until 3) {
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
     * has not dismissed the banner for that version. Null when nothing to show.
     */
    fun bannerVersion(latestVersion: String?, installedVersion: String, dismissed: Boolean): String? {
        val latest = latestVersion?.trim().orEmpty()
        if (latest.isBlank() || dismissed) return null
        if (!isNewer(latest, installedVersion)) return null
        return normalizeVersion(latest)
    }

    /** Spoken/label form for a version: "v3.2.11". */
    fun versionLabel(raw: String): String = "v${normalizeVersion(raw)}"
}
