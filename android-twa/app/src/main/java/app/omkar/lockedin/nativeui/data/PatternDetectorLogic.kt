package app.omkar.lockedin.nativeui.data

import android.content.Context
import androidx.core.content.edit
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DetectedPattern(
    val id: String,
    val priority: Int,
    val message: String,
    val whyLine: String? = null
)

data class PatternDetectorInput(
    val subjectDaysSinceLastStudy: Map<String, Int> = emptyMap(),
    val recentMockScoresPct: List<Int> = emptyList(), // newest last
    val unchangedWeakChapter: String? = null,
    val unchangedWeakDays: Int = 0,
    val streakLostDaysAgo: Int = 0
)

/**
 * Milestone L10: Pure Kotlin cross-day study pattern detector (max 1 highest-priority pattern/day).
 */
object PatternDetectorLogic {

    fun todayKey(nowMs: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMs))

    fun detectHighestPriority(input: PatternDetectorInput): DetectedPattern? {
        val candidates = mutableListOf<DetectedPattern>()

        // Priority 100: Streak lost
        if (input.streakLostDaysAgo >= 2) {
            candidates.add(
                DetectedPattern(
                    id = "streak_lost_${input.streakLostDaysAgo}",
                    priority = 100,
                    message = "Streak lost — last studied ${input.streakLostDaysAgo} days ago"
                )
            )
        }

        // Priority 90: Mock scores dropped over last 2 mocks
        if (input.recentMockScoresPct.size >= 2) {
            val prev = input.recentMockScoresPct[input.recentMockScoresPct.size - 2]
            val latest = input.recentMockScoresPct.last()
            val drop = prev - latest
            if (drop >= 5) {
                candidates.add(
                    DetectedPattern(
                        id = "mock_drop_$drop",
                        priority = 90,
                        message = "Mock scores dropped $drop% over last 2 mocks"
                    )
                )
            }
        }

        // Priority 80: Weak chapter unchanged for 7+ days
        if (!input.unchangedWeakChapter.isNullOrBlank() && input.unchangedWeakDays >= 7) {
            candidates.add(
                DetectedPattern(
                    id = "weak_unchanged_${input.unchangedWeakChapter}",
                    priority = 80,
                    message = "Weak chapter ${input.unchangedWeakChapter} unchanged for ${input.unchangedWeakDays} days"
                )
            )
        }

        // Priority 70: Haven't studied <subject> in N days (>= 3 days)
        val neglected = input.subjectDaysSinceLastStudy.entries
            .filter { it.value >= 3 }
            .maxByOrNull { it.value }
        if (neglected != null) {
            candidates.add(
                DetectedPattern(
                    id = "subject_gap_${neglected.key}_${neglected.value}",
                    priority = 70,
                    message = "Haven't studied ${neglected.key} in ${neglected.value} days"
                )
            )
        }

        return candidates.maxByOrNull { it.priority }
    }

    fun isDismissedToday(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean =
        SenseiPreferences.prefs(context).getBoolean("pattern_dismissed_${todayKey(nowMs)}", false)

    fun dismissToday(context: Context, nowMs: Long = System.currentTimeMillis()) {
        SenseiPreferences.prefs(context).edit {
            putBoolean("pattern_dismissed_${todayKey(nowMs)}", true)
        }
    }
}
