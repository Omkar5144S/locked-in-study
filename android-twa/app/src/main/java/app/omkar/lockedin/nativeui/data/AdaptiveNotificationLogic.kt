package app.omkar.lockedin.nativeui.data

import kotlin.math.abs

/**
 * Pure JVM peak-hour computation and context-aware copy for adaptive notifications
 * (Milestone B6). Keeps notification frequency at once/day.
 */
object AdaptiveNotificationLogic {
    const val PREF_KEY_ADAPTIVE_HOUR = "adaptive_notification_hour"
    const val MIN_SESSIONS_FOR_ADAPTIVE = 5

    data class SessionHourSample(
        val hourOfDay: Int,
        val durationMinutes: Int
    )

    fun computePeakHour(
        samples: List<SessionHourSample>,
        defaultHour: Int
    ): Int {
        if (samples.size < MIN_SESSIONS_FOR_ADAPTIVE) return defaultHour.coerceIn(0, 23)
        val totalsByHour = IntArray(24)
        for (sample in samples) {
            val h = sample.hourOfDay.coerceIn(0, 23)
            totalsByHour[h] += sample.durationMinutes.coerceAtLeast(0)
        }
        var bestHour = defaultHour.coerceIn(0, 23)
        var bestMinutes = -1
        for (h in 0..23) {
            if (totalsByHour[h] > bestMinutes) {
                bestMinutes = totalsByHour[h]
                bestHour = h
            }
        }
        return if (bestMinutes > 0) bestHour else defaultHour.coerceIn(0, 23)
    }

    fun shouldReschedule(storedHour: Int, computedHour: Int): Boolean {
        if (storedHour !in 0..23) return true
        return abs(storedHour - computedHour.coerceIn(0, 23)) > 1
    }

    fun contextAwareCopy(
        dueCards: Int,
        weakChapter: String?,
        defaultTitle: String,
        defaultBody: String
    ): Pair<String, String> = when {
        dueCards > 0 -> defaultTitle to "$dueCards cards due — 5 min"
        !weakChapter.isNullOrBlank() -> defaultTitle to "$weakChapter — one card"
        else -> defaultTitle to defaultBody
    }
}
