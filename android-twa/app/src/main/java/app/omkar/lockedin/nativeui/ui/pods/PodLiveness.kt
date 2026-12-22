package app.omkar.lockedin.nativeui.ui.pods

import android.content.Intent
import android.net.Uri
import app.omkar.lockedin.data.db.PublicProfileEntity
import app.omkar.lockedin.nativeui.data.FriendsLogic
import app.omkar.lockedin.nativeui.data.PetMood
import app.omkar.lockedin.nativeui.data.SyncRepository
import java.net.URLEncoder
import java.time.ZoneId
import java.util.Locale

enum class LastActiveTier {
    TODAY,     // <= 24h
    YESTERDAY, // > 24h && <= 48h
    STALE      // > 48h
}

data class LastActiveStatus(
    val tier: LastActiveTier,
    val label: String,
    val daysAgo: Int
)

data class PodWeeklyGoalProgress(
    val totalMinutes: Int,
    val goalMinutes: Int,
    val fraction: Float,
    val percent: Int,
    val label: String
)

/**
 * Pure-JVM helpers for Study Pods liveness (P1-P6) and shared Guild UI badges.
 */
object PodLiveness {
    const val DAY_MS = 24L * 60L * 60L * 1000L
    const val TWO_DAYS_MS = 48L * 60L * 60L * 1000L
    const val MAX_PROFILE_BATCH = 20

    /**
     * P1: Classifies member last-active status from `public_profiles.lastSyncedAt`.
     * Returns null when [profile] is missing or has no timestamp.
     */
    fun lastActiveStatus(
        profile: PublicProfileEntity?,
        nowMs: Long = System.currentTimeMillis()
    ): LastActiveStatus? {
        val updatedAt = profile?.lastSyncedAt ?: return null
        if (updatedAt <= 0L) return null
        val ageMs = (nowMs - updatedAt).coerceAtLeast(0L)
        return when {
            ageMs <= DAY_MS -> LastActiveStatus(LastActiveTier.TODAY, "Active today", 0)
            ageMs <= TWO_DAYS_MS -> LastActiveStatus(LastActiveTier.YESTERDAY, "Active yesterday", 1)
            else -> {
                val days = (ageMs / DAY_MS).toInt().coerceAtLeast(2)
                LastActiveStatus(LastActiveTier.STALE, "Last seen ${days}d ago", days)
            }
        }
    }

    /**
     * P2: Top 3 profiles updated within the last 24h, newest first.
     */
    fun recentActivityTicker(
        profiles: Collection<PublicProfileEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): List<String> {
        val cutoff = nowMs - DAY_MS
        val active = profiles
            .filter { it.lastSyncedAt in (cutoff + 1)..nowMs }
            .sortedByDescending { it.lastSyncedAt }
            .take(3)
        return active.map { p ->
            val name = p.displayName.trim().ifBlank { "A member" }
            val ago = SyncRepository.formatRelativeAgo(p.lastSyncedAt, nowMs)
            "$name wrapped a session · $ago"
        }
    }

    /**
     * P3: DST-safe weekly goal progress from current week window (Monday 00:00 device tz).
     * Returns null when [goalMinutes] <= 0.
     */
    fun computeWeeklyGoalProgress(
        memberFocusMinutesByUid: Map<String, Int>,
        baselineMinutesByUid: Map<String, Int>,
        goalMinutes: Int
    ): PodWeeklyGoalProgress? {
        if (goalMinutes <= 0) return null
        val totalDelta = memberFocusMinutesByUid.entries.sumOf { (uid, current) ->
            val base = baselineMinutesByUid[uid] ?: 0
            (current - base).coerceAtLeast(0)
        }
        val fraction = (totalDelta.toFloat() / goalMinutes.toFloat()).coerceIn(0f, 1f)
        val percent = ((totalDelta.toFloat() / goalMinutes.toFloat()) * 100f).toInt().coerceAtLeast(0)
        val hrsDone = formatHours(totalDelta)
        val hrsGoal = formatHours(goalMinutes)
        return PodWeeklyGoalProgress(
            totalMinutes = totalDelta,
            goalMinutes = goalMinutes,
            fraction = fraction,
            percent = percent,
            label = "$hrsDone / $hrsGoal hrs · $percent%"
        )
    }

    /**
     * P4: Computes PetMood from progress vs elapsed fraction of current DST-safe week.
     * No goal set -> IDLE. Ratio >= 80% -> PROUD, 40-79% -> THINKING, < 40% -> SAD.
     */
    fun computePodPetMood(
        progress: PodWeeklyGoalProgress?,
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): PetMood {
        if (progress == null || progress.goalMinutes <= 0) return PetMood.IDLE
        val window = FriendsLogic.computeCurrentWeekWindow(nowMs, zoneId)
        val span = (window.endMs - window.startMs).coerceAtLeast(1L).toDouble()
        val elapsedFraction = ((nowMs - window.startMs).toDouble() / span).coerceIn(0.05, 1.0)
        val actualFraction = (progress.totalMinutes.toDouble() / progress.goalMinutes.toDouble()).coerceAtLeast(0.0)
        val paceRatio = actualFraction / elapsedFraction
        return when {
            paceRatio >= 0.80 -> PetMood.PROUD
            paceRatio >= 0.40 -> PetMood.THINKING
            else -> PetMood.SAD
        }
    }

    /**
     * P6: Builds WhatsApp deep-link URL for nudging a stale member (>2d inactive).
     */
    fun buildStaleNudgeUrl(displayName: String, daysAgo: Int): String {
        val name = displayName.trim().ifBlank { "buddy" }
        val days = daysAgo.coerceAtLeast(2)
        val msg = "Hey $name, haven't seen you in ${days}d — join me for a session? https://github.com/Omkar5144S/locked-in-study/releases/latest"
        return "https://wa.me/?text=" + URLEncoder.encode(msg, "UTF-8").replace("+", "%20")
    }

    fun buildStaleNudgeIntent(displayName: String, daysAgo: Int): Intent =
        Intent(Intent.ACTION_VIEW, Uri.parse(buildStaleNudgeUrl(displayName, daysAgo))).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun formatHours(minutes: Int): String {
        val hrs = minutes / 60.0
        return if (hrs == hrs.toLong().toDouble()) {
            hrs.toLong().toString()
        } else {
            String.format(Locale.US, "%.1f", hrs)
        }
    }
}
