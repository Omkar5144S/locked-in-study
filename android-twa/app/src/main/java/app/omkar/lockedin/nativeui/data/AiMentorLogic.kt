package app.omkar.lockedin.nativeui.data

import android.content.Context

/**
 * Pure JVM local strategy engine for AI Mentor Check-in card (Milestone B8).
 * Local v1 is default; optional AI override sits behind SP flag `ai_mentor_ai_enabled` (default false).
 */
object AiMentorLogic {
    const val PREFS_NAME = "lockedin_focus_prefs"
    const val PREF_AI_ENABLED = "ai_mentor_ai_enabled"

    data class Inputs(
        val dueCards: Int = 0,
        val dueErrorTaggedCards: Int = 0,
        val weakChapterName: String? = null,
        val weakChapterAccuracyPct: Int? = null,
        val nextSyllabusChapter: String? = null,
        val streakDays: Int = 0,
        val minutesToday: Int = 0,
        val dailyTargetMinutes: Int = 60
    )

    fun dismissedKey(dateKey: String): String = "ai_mentor_dismissed_$dateKey"

    fun isDismissedToday(context: Context, dateKey: String): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(dismissedKey(dateKey), false)

    fun dismissToday(context: Context, dateKey: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(dismissedKey(dateKey), true)
            .apply()
    }

    fun isAiEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(PREF_AI_ENABLED, false)

    /**
     * Deterministic priority order (first match wins).
     */
    fun localStrategy(inputs: Inputs): String = when {
        inputs.dueErrorTaggedCards > 0 ->
            "Retry ${inputs.dueErrorTaggedCards} tagged mistake${if (inputs.dueErrorTaggedCards == 1) "" else "s"} due now"
        inputs.dueCards > 10 ->
            "Review 3 due cards now — 5 min"
        !inputs.weakChapterName.isNullOrBlank() &&
            inputs.weakChapterAccuracyPct != null &&
            inputs.weakChapterAccuracyPct < 50 ->
            "Focus on ${inputs.weakChapterName} — accuracy ${inputs.weakChapterAccuracyPct}%"
        !inputs.nextSyllabusChapter.isNullOrBlank() ->
            "Next: ${inputs.nextSyllabusChapter} from syllabus"
        inputs.streakDays >= 7 && inputs.minutesToday < inputs.dailyTargetMinutes ->
            "10 more min keeps your streak"
        inputs.minutesToday >= 60 ->
            "You're done. Rest or review."
        else ->
            "Start a 25-min session"
    }
}
