package app.omkar.lockedin.nativeui.data

import android.content.Context
import androidx.core.content.edit

data class ExamNudgeMessage(
    val milestoneDays: Int,
    val title: String,
    val body: String
)

/**
 * Milestone L11: Exam countdown nudges at 30d, 14d, 7d, 1d milestones.
 * Each milestone fires once per exam via SP flag `exam_nudge_<N>d_sent_<examId>`.
 */
object ExamNudgeLogic {

    val MILESTONES = listOf(30, 14, 7, 1)

    fun buildNudge(
        daysLeft: Int,
        readinessPct: Int = 0,
        weakestChapter: String = "your weakest chapter",
        topWeightChapters: List<String> = listOf("Electrostatics", "Modern Physics", "Organic Mechanisms")
    ): ExamNudgeMessage? = when (daysLeft) {
        30 -> ExamNudgeMessage(
            milestoneDays = 30,
            title = "30 days to exam",
            body = "30 days. Current readiness: $readinessPct%. Weakest: $weakestChapter. Mock every 3 days?"
        )
        14 -> ExamNudgeMessage(
            milestoneDays = 14,
            title = "14 days · Exam Mode active",
            body = "14 days. Exam Mode active. Mocks + revision only."
        )
        7 -> ExamNudgeMessage(
            milestoneDays = 7,
            title = "1 week to exam",
            body = "1 week. Highest-weight chapters: ${topWeightChapters.take(3).joinToString(", ")}. Skip low-weight."
        )
        1 -> ExamNudgeMessage(
            milestoneDays = 1,
            title = "Exam tomorrow",
            body = "Tomorrow. Rest + Formula Bank + sleep 8h."
        )
        else -> null
    }

    fun flagKey(milestoneDays: Int, examId: String): String =
        "exam_nudge_${milestoneDays}d_sent_${examId.ifBlank { "default" }}"

    fun shouldSend(context: Context, milestoneDays: Int, examId: String): Boolean {
        if (!SenseiPreferences.isExamNudgesEnabled(context)) return false
        return !SenseiPreferences.prefs(context).getBoolean(flagKey(milestoneDays, examId), false)
    }

    fun markSent(context: Context, milestoneDays: Int, examId: String) {
        SenseiPreferences.prefs(context).edit {
            putBoolean(flagKey(milestoneDays, examId), true)
        }
    }
}
