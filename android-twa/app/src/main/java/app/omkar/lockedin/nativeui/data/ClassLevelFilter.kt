package app.omkar.lockedin.nativeui.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import app.omkar.lockedin.data.ChapterClassCatalog
import app.omkar.lockedin.data.db.SyllabusChapterEntity

/**
 * Milestone V: shared class-level (Class 11 / Class 12 / both) preference and
 * visibility rules. Preferences live in `lockedin_native_prefs` so profile,
 * settings and the Focus ViewModel all observe the same values.
 */
object ClassLevelFilter {
    const val PREFS_NAME = "lockedin_native_prefs"
    const val KEY_USER_CLASS = "user_class_level"
    const val KEY_COACHING_BATCH = "user_coaching_batch"
    const val KEY_SHOW_ALL = "show_all_classes"
    const val KEY_STUDENT_TARGET = "student_exam_target"

    const val CLASS_11 = "11"
    const val CLASS_12 = "12"
    const val BOTH = "both"
    const val MAX_COACHING_LENGTH = 40
    const val DEFAULT_CLASS = CLASS_11

    data class Config(
        val userClass: String = DEFAULT_CLASS,
        val showAllClasses: Boolean = false
    )

    fun normalizeClass(raw: String?): String = when (raw?.trim()?.lowercase()) {
        "11", "class 11", "class11", "11th", "xi" -> CLASS_11
        "12", "class 12", "class12", "12th", "xii" -> CLASS_12
        "both", "all" -> BOTH
        else -> DEFAULT_CLASS
    }

    fun normalizeChapterClass(raw: String?): String = when (raw?.trim()?.lowercase()) {
        "11", "class 11", "class11", "11th", "xi" -> CLASS_11
        "12", "class 12", "class12", "12th", "xii" -> CLASS_12
        "both", "all" -> BOTH
        else -> BOTH
    }

    /**
     * Infer class level for existing users from their free-form exam target.
     * Explicit "Class 11/12", dropper or Boards wins; otherwise an exam year
     * in the current or next session means Class 12, later years mean Class 11.
     */
    fun inferClassFromTarget(
        target: String?,
        currentYear: Int = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
    ): String {
        val raw = target?.trim().orEmpty()
        if (raw.isEmpty()) return DEFAULT_CLASS
        val lower = raw.lowercase()
        if (Regex("\\bclass\\s*11\\b|\\b11th\\b|\\bxi\\b").containsMatchIn(lower)) return CLASS_11
        if (Regex("\\bclass\\s*12\\b|\\b12th\\b|\\bxii\\b|\\bdropper\\b|\\bboards?\\b").containsMatchIn(lower)) {
            return CLASS_12
        }
        val year = Regex("\\b(20\\d{2})\\b").find(raw)?.groupValues?.getOrNull(1)?.toIntOrNull()
        if (year != null) {
            return if (year <= currentYear + 1) CLASS_12 else CLASS_11
        }
        return DEFAULT_CLASS
    }

    fun readConfig(prefs: SharedPreferences): Config {
        val stored = prefs.getString(KEY_USER_CLASS, null)
        val target = prefs.getString(KEY_STUDENT_TARGET, null)
        val userClass = if (stored.isNullOrBlank()) inferClassFromTarget(target) else normalizeClass(stored)
        return Config(
            userClass = userClass,
            showAllClasses = prefs.getBoolean(KEY_SHOW_ALL, false)
        )
    }

    fun readConfig(context: Context): Config =
        readConfig(context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE))

    fun userClassLevel(context: Context): String = readConfig(context).userClass

    fun userClassLevel(prefs: SharedPreferences): String = readConfig(prefs).userClass

    fun showAllClasses(context: Context): Boolean = readConfig(context).showAllClasses

    fun coachingBatch(prefs: SharedPreferences): String =
        sanitizeCoachingBatch(prefs.getString(KEY_COACHING_BATCH, null))

    fun coachingBatch(context: Context): String =
        coachingBatch(context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE))

    fun sanitizeCoachingBatch(raw: String?): String =
        raw.orEmpty().trim().take(MAX_COACHING_LENGTH)

    fun isVisible(chapterClass: String?, config: Config): Boolean {
        if (config.showAllClasses) return true
        val level = normalizeChapterClass(chapterClass)
        return level == BOTH || level == config.userClass
    }

    fun chapterClass(subject: String?, chapter: String?): String =
        normalizeChapterClass(ChapterClassCatalog.classLevelForName(subject, chapter))

    fun isChapterVisible(subject: String?, chapter: String?, config: Config): Boolean =
        isVisible(chapterClass(subject, chapter), config)

    fun <T> filterByChapter(
        items: List<T>,
        config: Config,
        subject: (T) -> String?,
        chapter: (T) -> String?
    ): List<T> = items.filter { isChapterVisible(subject(it), chapter(it), config) }

    fun filterQuestions(questions: List<PyqQuestion>, config: Config): List<PyqQuestion> =
        filterByChapter(questions, config, { it.subject }, { it.chapter })

    fun filterChapters(
        chapters: List<SyllabusChapterEntity>,
        config: Config
    ): List<SyllabusChapterEntity> = chapters.filter { isVisible(it.classLevel, config) }

    fun saveProfilePrefs(prefs: SharedPreferences, classLevel: String, coachingBatch: String) {
        prefs.edit {
            putString(KEY_USER_CLASS, normalizeClass(classLevel))
            putString(KEY_COACHING_BATCH, sanitizeCoachingBatch(coachingBatch))
        }
    }

    fun setShowAllClasses(prefs: SharedPreferences, showAll: Boolean) {
        prefs.edit { putBoolean(KEY_SHOW_ALL, showAll) }
    }

    fun setShowAllClasses(context: Context, showAll: Boolean) {
        setShowAllClasses(context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE), showAll)
    }
}
