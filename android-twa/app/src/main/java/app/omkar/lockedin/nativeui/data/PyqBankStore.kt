package app.omkar.lockedin.nativeui.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class PyqQuestion(
    val id: String,
    val subject: String,
    val chapter: String,
    val exam: String,
    val difficulty: String,
    val q: String,
    val opts: List<String>,
    val ans: Int,
    val solution: String,
    val trap: String,
    val tags: List<String>,
    val source: String
)

data class PyqAttemptStat(
    val attempted: Int = 0,
    val correct: Int = 0
)

data class PyqChapterAccuracy(
    val chapter: String,
    val subject: String,
    val attempted: Int,
    val correct: Int,
    val accuracyPercent: Int
)

object PyqBankLogic {

    fun parse(json: String): List<PyqQuestion> {
        if (json.isBlank()) return emptyList()
        val array = JSONArray(json)
        val result = ArrayList<PyqQuestion>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val optsArr = obj.optJSONArray("opts") ?: continue
            val opts = (0 until optsArr.length()).map { idx -> optsArr.optString(idx, "") }
            val tagsArr = obj.optJSONArray("tags")
            val tags = if (tagsArr != null) {
                (0 until tagsArr.length()).map { idx -> tagsArr.optString(idx, "") }
            } else {
                emptyList()
            }
            val q = normalizeQuestion(
                id = obj.optString("id", ""),
                subject = obj.optString("subject", ""),
                chapter = obj.optString("chapter", ""),
                exam = obj.optString("exam", ""),
                difficulty = obj.optString("difficulty", ""),
                q = obj.optString("q", ""),
                opts = opts,
                ans = obj.optInt("ans", 0),
                solution = obj.optString("solution", ""),
                trap = obj.optString("trap", ""),
                tags = tags,
                source = obj.optString("source", ""),
                index = i
            )
            if (q != null) result.add(q)
        }
        return result
    }

    fun normalizeQuestion(
        id: String = "",
        subject: String = "",
        chapter: String = "",
        exam: String = "",
        difficulty: String = "",
        q: String = "",
        opts: List<String>,
        ans: Int = 0,
        solution: String = "",
        trap: String = "",
        tags: List<String> = emptyList(),
        source: String = "",
        index: Int = 0
    ): PyqQuestion? {
        val qText = q.trim()
        if (qText.isBlank() || opts.size < 2) return null

        val cleanAns = ans.coerceIn(0, opts.size - 1)
        val cleanChapter = chapter.trim().ifBlank { "General" }
        val cleanExam = exam.trim().ifBlank { "JEE Main" }
        val cleanTrap = trap.trim()
        val cleanId = id.trim().ifBlank { "legacy-$index" }
        val cleanSubject = subject.trim().ifBlank { inferSubject(cleanChapter) }
        val cleanDifficulty = difficulty.trim().lowercase(Locale.ROOT)
            .takeIf { it in setOf("easy", "medium", "hard") } ?: "medium"
        val cleanSolution = solution.trim().ifBlank { cleanTrap }
        val cleanSource = source.trim().ifBlank { "original" }
        val cleanTags = tags.map { it.trim() }.filter { it.isNotBlank() }

        return PyqQuestion(
            id = cleanId,
            subject = cleanSubject,
            chapter = cleanChapter,
            exam = cleanExam,
            difficulty = cleanDifficulty,
            q = qText,
            opts = opts,
            ans = cleanAns,
            solution = cleanSolution,
            trap = cleanTrap,
            tags = cleanTags,
            source = cleanSource
        )
    }

    fun inferSubject(chapter: String): String {
        val lower = chapter.lowercase(Locale.ROOT)
        return when {
            lower.contains("rotational") || lower.contains("electrostatic") ||
                lower.contains("current") || lower.contains("modern physics") ||
                lower.contains("kinematics") || lower.contains("motion") ||
                lower.contains("gravitation") || lower.contains("optics") ||
                lower.contains("magnet") || lower.contains("emi") ||
                lower.contains("waves") -> "Physics"

            lower.contains("bonding") || lower.contains("goc") ||
                lower.contains("isomerism") || lower.contains("equilibrium") ||
                lower.contains("kinetics") || lower.contains("hydrocarbon") ||
                lower.contains("coordination") || lower.contains("amine") ||
                lower.contains("aldehyde") || lower.contains("haloalkane") ||
                lower.contains("mole") || lower.contains("atomic") -> "Chemistry"

            lower.contains("integration") || lower.contains("derivative") ||
                lower.contains("matrix") || lower.contains("determinant") ||
                lower.contains("vector") || lower.contains("probability") ||
                lower.contains("conic") || lower.contains("trigonometr") ||
                lower.contains("quadratic") || lower.contains("sequence") ||
                lower.contains("limit") -> "Maths"

            else -> "General"
        }
    }

    /**
     * Deterministic selection: questions[dayOfYear % questions.size].
     * No server, no randomness, same question for everyone on the same day.
     */
    fun dailyQuestion(questions: List<PyqQuestion>, dayOfYear: Int): PyqQuestion? {
        if (questions.isEmpty()) return null
        val safeDay = dayOfYear.coerceAtLeast(0)
        return questions[safeDay % questions.size]
    }

    fun chapterAccuracy(
        questions: List<PyqQuestion>,
        statsById: Map<String, PyqAttemptStat>
    ): List<PyqChapterAccuracy> {
        val grouped = LinkedHashMap<Pair<String, String>, Pair<Int, Int>>()
        for (q in questions) {
            val stat = statsById[q.id] ?: continue
            if (stat.attempted <= 0) continue
            val key = q.chapter to q.subject
            val prev = grouped[key] ?: (0 to 0)
            grouped[key] = (prev.first + stat.attempted) to (prev.second + stat.correct)
        }
        return grouped.map { (key, counts) ->
            val (attempted, correct) = counts
            val pct = if (attempted > 0) ((correct * 100.0) / attempted).toInt() else 0
            PyqChapterAccuracy(
                chapter = key.first,
                subject = key.second,
                attempted = attempted,
                correct = correct,
                accuracyPercent = pct
            )
        }.sortedWith(compareBy<PyqChapterAccuracy> { it.accuracyPercent }.thenByDescending { it.attempted })
    }

    fun weakestChapters(
        accuracies: List<PyqChapterAccuracy>,
        limit: Int = 5
    ): List<PyqChapterAccuracy> {
        return accuracies
            .filter { it.attempted > 0 }
            .sortedWith(compareBy<PyqChapterAccuracy> { it.accuracyPercent }.thenByDescending { it.attempted })
            .take(limit)
    }

    fun timedSelection(
        questions: List<PyqQuestion>,
        count: Int = 20,
        seed: Long = System.currentTimeMillis()
    ): List<PyqQuestion> {
        if (questions.size <= count) return questions.shuffled(java.util.Random(seed))
        val rng = java.util.Random(seed)
        val subjects = listOf("Physics", "Chemistry", "Maths")
        val perSubject = count / subjects.size
        val picked = ArrayList<PyqQuestion>(count)
        val usedIds = HashSet<String>()

        for (subj in subjects) {
            val pool = questions.filter { it.subject.equals(subj, ignoreCase = true) }.shuffled(rng)
            pool.take(perSubject).forEach {
                picked.add(it)
                usedIds.add(it.id)
            }
        }
        val remaining = questions.filterNot { it.id in usedIds }.shuffled(rng)
        for (q in remaining) {
            if (picked.size >= count) break
            picked.add(q)
        }
        return picked
    }

    fun buildRevisionDeckForChapters(
        questions: List<PyqQuestion>,
        chapters: List<String>
    ): RevisionDeck {
        val targetSet = chapters.toSet()
        val matching = if (targetSet.isEmpty()) {
            questions.take(15)
        } else {
            questions.filter { it.chapter in targetSet }.take(30)
        }
        val cards = matching.map { q ->
            val correctOpt = q.opts.getOrElse(q.ans) { "" }
            val back = buildString {
                append("Answer: ").append(correctOpt)
                if (q.trap.isNotBlank()) append("\n\nTrap: ").append(q.trap)
                if (q.solution.isNotBlank()) append("\n\nSolution: ").append(q.solution)
            }
            FlashcardItem(
                id = "pyq_${q.id}",
                deckId = "pyq_weak_chapters",
                subject = q.subject,
                front = "[${q.chapter}] ${q.q}",
                back = back,
                sourceTag = "${q.exam} • ${q.difficulty}"
            )
        }
        return RevisionDeck(
            deckId = "pyq_weak_chapters",
            title = if (chapters.isEmpty()) "PYQ Quick Revision" else "Weak Chapters Revision",
            subject = "PYQ Bank",
            cards = cards
        )
    }
}

object PyqBankStore {
    private const val PREFS_NAME = "pyq_bank_prefs"
    private const val KEY_STATS_JSON = "stats_json"
    private const val KEY_DAILY_STREAK = "daily_streak"
    private const val KEY_LAST_DAILY_KEY = "last_daily_key"
    private const val KEY_REMINDER_ENABLED = "daily_reminder_enabled"
    private const val KEY_REMINDER_HOUR = "daily_reminder_hour"
    private const val KEY_REMINDER_MINUTE = "daily_reminder_minute"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadBundled(context: Context): List<PyqQuestion> {
        val json = context.assets.open("pyq-bank.json").bufferedReader().use { it.readText() }
        return PyqBankLogic.parse(json)
    }

    fun getStats(context: Context): Map<String, PyqAttemptStat> {
        val raw = prefs(context).getString(KEY_STATS_JSON, null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val map = HashMap<String, PyqAttemptStat>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val id = keys.next()
                val item = obj.optJSONObject(id) ?: continue
                map[id] = PyqAttemptStat(
                    attempted = item.optInt("a", 0),
                    correct = item.optInt("c", 0)
                )
            }
            map
        }.getOrDefault(emptyMap())
    }

    fun recordAttempt(context: Context, question: PyqQuestion, selectedOption: Int): Boolean {
        val isCorrect = selectedOption == question.ans
        val p = prefs(context)
        val obj = runCatching {
            val raw = p.getString(KEY_STATS_JSON, null)
            if (raw.isNullOrBlank()) JSONObject() else JSONObject(raw)
        }.getOrDefault(JSONObject())

        val prev = obj.optJSONObject(question.id) ?: JSONObject()
        val updated = JSONObject().apply {
            put("a", prev.optInt("a", 0) + 1)
            put("c", prev.optInt("c", 0) + if (isCorrect) 1 else 0)
        }
        obj.put(question.id, updated)
        p.edit().putString(KEY_STATS_JSON, obj.toString()).apply()

        if (!isCorrect) {
            val ansText = question.opts.getOrNull(question.ans).orEmpty()
            val note = "${question.chapter}: ${question.q.take(65)} -> Ans: $ansText"
            StudyHistoryStore.logNotebookMistake(
                ctx = context,
                subject = question.subject,
                errorClass = MistakeErrorClass.CONCEPT,
                note = note
            )
        }
        return isCorrect
    }

    fun todayKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().time)

    fun yesterdayKey(): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -1)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    fun getDailyStreak(context: Context): Int = prefs(context).getInt(KEY_DAILY_STREAK, 0)

    fun isDailyAnsweredToday(context: Context): Boolean =
        prefs(context).getString(KEY_LAST_DAILY_KEY, null) == todayKey()

    fun recordDailyAnswered(context: Context): Int {
        val p = prefs(context)
        val today = todayKey()
        val last = p.getString(KEY_LAST_DAILY_KEY, null)
        if (last == today) return p.getInt(KEY_DAILY_STREAK, 1)

        val currentStreak = p.getInt(KEY_DAILY_STREAK, 0)
        val nextStreak = if (last == yesterdayKey()) currentStreak + 1 else 1
        p.edit()
            .putString(KEY_LAST_DAILY_KEY, today)
            .putInt(KEY_DAILY_STREAK, nextStreak)
            .apply()
        return nextStreak
    }

    fun isDailyReminderEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_REMINDER_ENABLED, false)

    fun setDailyReminderEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_REMINDER_ENABLED, enabled).apply()
    }

    fun getDailyReminderHour(context: Context): Int =
        prefs(context).getInt(KEY_REMINDER_HOUR, 8)

    fun getDailyReminderMinute(context: Context): Int =
        prefs(context).getInt(KEY_REMINDER_MINUTE, 0)

    fun setDailyReminderTime(context: Context, hour: Int, minute: Int) {
        prefs(context).edit()
            .putInt(KEY_REMINDER_HOUR, hour.coerceIn(0, 23))
            .putInt(KEY_REMINDER_MINUTE, minute.coerceIn(0, 59))
            .apply()
    }
}
