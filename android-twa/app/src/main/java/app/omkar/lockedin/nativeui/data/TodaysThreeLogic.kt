/*
 * Pure-JVM logic for the "Today's 3" notification: pick the first mission,
 * format a quiet-hours-safe reminder, and respect per-type toggles.
 */
package app.omkar.lockedin.nativeui.data

object TodaysThreeLogic {

    data class QuietHours(val startHour: Int, val endHour: Int)

    fun isQuietHour(hour: Int, quiet: QuietHours?): Boolean {
        if (quiet == null) return false
        val start = quiet.startHour.coerceIn(0, 23)
        val end = quiet.endHour.coerceIn(0, 23)
        return if (start == end) false else if (start < end) hour in start until end else hour >= start || hour < end
    }

    fun notificationText(snapshot: TodaySnapshot): Pair<String, String> {
        val first = snapshot.missions.firstOrNull()
        val title = if (first == null) "Today's 3" else "Today's 3: ${first.title}"
        val body = if (first == null) {
            "Open Today to see what to study next."
        } else {
            "${first.reason} About ${first.estimateMinutes} min. ${snapshot.missions.size} missions ready."
        }
        return title to body
    }

    fun canSend(enabled: Boolean, quiet: QuietHours?, hour: Int): Boolean =
        enabled && !isQuietHour(hour, quiet)
}
