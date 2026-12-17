package app.omkar.lockedin.nativeui.ui.rooms

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

data class StudyPod(
    val podId: String,
    val name: String,
    val examGoal: String = "JEE Main",
    val weeklyTargetMinutes: Int = 900,
    val scheduleText: String = "Daily 7:00 PM • 50/10",
    val isPrivate: Boolean = true,
    val lowBandwidthMode: Boolean = false,
    val memberCount: Int = 1,
    val hostUid: String = "",
    val createdAtMs: Long = 0L
)

data class PodCheckIn(
    val id: String,
    val senderUid: String,
    val senderName: String,
    val minutesStudied: Int,
    val note: String,
    val dayKey: String,
    val timestampMs: Long
)

data class PodSevenDaySummary(
    val totalMinutes: Int,
    val targetMinutes: Int,
    val progressFraction: Float,
    val podStreakDays: Int,
    val todayCheckInCount: Int
)

/**
 * Pure-JVM Study Pods 2.0 logic: 7-day shared focus target, pod streak,
 * async check-in wire encoding over existing room messages, deep links,
 * and report/block filtering.
 */
object PodLogic {
    private const val CHECKIN_PREFIX = "[POD_CHECKIN|"
    private val dayFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)

    val DEFAULT_EXAM_GOALS = listOf("JEE Main", "JEE Advanced", "NEET", "Boards", "Custom")
    val DEFAULT_WEEKLY_TARGETS = listOf(600, 900, 1200, 1800)

    fun encodeCheckIn(minutesStudied: Int, dayKey: String, note: String): String {
        val safeMinutes = minutesStudied.coerceIn(1, 1440)
        val safeNote = note.trim().replace("\n", " ").take(300)
        return "${CHECKIN_PREFIX}m=$safeMinutes|d=$dayKey] $safeNote".trim()
    }

    fun isCheckInText(text: String): Boolean = text.startsWith(CHECKIN_PREFIX)

    fun decodeCheckIn(message: RoomMessage): PodCheckIn? {
        val text = message.text
        if (!text.startsWith(CHECKIN_PREFIX)) return null
        val closeIdx = text.indexOf(']')
        if (closeIdx <= CHECKIN_PREFIX.length) return null
        val meta = text.substring(CHECKIN_PREFIX.length, closeIdx)
        val note = text.substring(closeIdx + 1).trim()
        var minutes = 0
        var dayKey = ""
        meta.split('|').forEach { part ->
            when {
                part.startsWith("m=") -> minutes = part.removePrefix("m=").toIntOrNull() ?: 0
                part.startsWith("d=") -> dayKey = part.removePrefix("d=").trim()
            }
        }
        if (minutes <= 0 || dayKey.length != 10) return null
        return PodCheckIn(
            id = message.id,
            senderUid = message.senderUid.ifBlank { message.senderName },
            senderName = message.senderName,
            minutesStudied = minutes,
            note = note,
            dayKey = dayKey,
            timestampMs = message.timestampMs
        )
    }

    fun lastSevenDayKeys(todayKey: String): Set<String> {
        val today = runCatching { LocalDate.parse(todayKey, dayFmt) }.getOrNull() ?: return setOf(todayKey)
        return (0L..6L).map { today.minusDays(it).format(dayFmt) }.toSet()
    }

    fun computeSevenDaySummary(
        checkIns: List<PodCheckIn>,
        weeklyTargetMinutes: Int,
        blockedUids: Set<String>,
        todayKey: String
    ): PodSevenDaySummary {
        val visible = filterVisibleCheckIns(checkIns, blockedUids)
        val weekKeys = lastSevenDayKeys(todayKey)
        val weekMinutes = visible.filter { it.dayKey in weekKeys }.sumOf { it.minutesStudied.coerceAtLeast(0) }
        val safeTarget = weeklyTargetMinutes.coerceAtLeast(60)
        val streak = computePodStreak(visible, emptySet(), todayKey)
        val todayCount = visible.count { it.dayKey == todayKey }
        return PodSevenDaySummary(
            totalMinutes = weekMinutes,
            targetMinutes = safeTarget,
            progressFraction = (weekMinutes.toFloat() / safeTarget.toFloat()).coerceIn(0f, 1f),
            podStreakDays = streak,
            todayCheckInCount = todayCount
        )
    }

    fun computePodStreak(
        checkIns: List<PodCheckIn>,
        blockedUids: Set<String>,
        todayKey: String
    ): Int {
        val activeDays = filterVisibleCheckIns(checkIns, blockedUids)
            .map { it.dayKey }
            .toSet()
        if (activeDays.isEmpty()) return 0
        val today = runCatching { LocalDate.parse(todayKey, dayFmt) }.getOrNull() ?: return 0
        var cursor = if (todayKey in activeDays) today else today.minusDays(1)
        var streak = 0
        while (cursor.format(dayFmt) in activeDays && streak < 365) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    fun filterVisibleCheckIns(checkIns: List<PodCheckIn>, blockedUids: Set<String>): List<PodCheckIn> =
        if (blockedUids.isEmpty()) checkIns else checkIns.filterNot { it.senderUid in blockedUids }

    fun filterVisibleMessages(messages: List<RoomMessage>, blockedUids: Set<String>): List<RoomMessage> =
        if (blockedUids.isEmpty()) messages else messages.filterNot {
            (it.senderUid.isNotBlank() && it.senderUid in blockedUids) || it.senderName in blockedUids
        }

    fun buildInviteDeepLink(podCode: String): String =
        "lockedin://pod/${RoomSessionLogic.canonicalRoomId(podCode)}"

    fun parsePodDeepLink(rawUri: String?): String? {
        if (rawUri.isNullOrBlank()) return null
        val trimmed = rawUri.trim()
        val rawCode = when {
            trimmed.startsWith("lockedin://pod/", ignoreCase = true) ->
                trimmed.substringAfter("lockedin://pod/").substringBefore('?').substringBefore('/')
            trimmed.contains("/pod/", ignoreCase = true) ->
                trimmed.substringAfter("/pod/").substringBefore('?').substringBefore('/')
            else -> return null
        }
        val canonical = RoomSessionLogic.canonicalRoomId(rawCode)
        return canonical.takeIf { it.length in 4..24 }
    }

    fun buildInviteShareText(pod: StudyPod, referralCode: String?): String {
        val link = buildInviteDeepLink(pod.podId)
        val refPart = referralCode?.takeIf { it.isNotBlank() }?.let { "\nReferral code: $it" } ?: ""
        return "Join my LOCKED-IN Study Pod \"${pod.name}\" (${pod.examGoal}) — 7-day target ${pod.weeklyTargetMinutes}m!\nCode: ${pod.podId}\n$link$refPart"
    }
}
