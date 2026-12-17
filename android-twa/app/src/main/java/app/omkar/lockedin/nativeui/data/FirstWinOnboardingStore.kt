package app.omkar.lockedin.nativeui.data

import android.content.Context

/** R1 first-win setup: local, offline, skippable. No account or BYOK required. */
object FirstWinOnboardingStore {
    const val PREFS_NAME = "lockedin_first_win_v1"
    private const val KEY_COMPLETE = "complete"
    private const val KEY_STREAM_ID = "stream_id"
    private const val KEY_EXAM_YEAR = "exam_year"
    private const val KEY_EXAM_DATE = "exam_date"
    private const val KEY_SUBJECTS = "subjects"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isComplete(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_COMPLETE, false)

    fun save(
        ctx: Context,
        streamId: String,
        examYear: String,
        examDate: String,
        subjects: List<String>
    ) {
        prefs(ctx).edit()
            .putBoolean(KEY_COMPLETE, true)
            .putString(KEY_STREAM_ID, streamId)
            .putString(KEY_EXAM_YEAR, examYear)
            .putString(KEY_EXAM_DATE, examDate)
            .putString(KEY_SUBJECTS, subjects.joinToString("|"))
            .apply()
        if (examDate.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) {
            StudyHistoryStore.setExamDateKey(ctx, examDate)
        }
    }

    fun selectedSubjects(ctx: Context): List<String> =
        prefs(ctx).getString(KEY_SUBJECTS, "")
            ?.split('|')?.filter { it.isNotBlank() }.orEmpty()
}
