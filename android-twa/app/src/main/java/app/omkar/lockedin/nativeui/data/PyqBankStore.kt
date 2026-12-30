package app.omkar.lockedin.nativeui.data

import android.content.Context
import app.omkar.lockedin.PresenceAuth
import app.omkar.lockedin.data.db.ChapterStatsEntity
import app.omkar.lockedin.data.db.ChapterAliasEntity
import app.omkar.lockedin.data.db.SyllabusChapterEntity
import app.omkar.lockedin.data.repository.PyqAttemptRepository
import app.omkar.lockedin.Application as LockedInApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import androidx.core.content.edit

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
    val source: String,
    /** v3.5.39 G2: Compact 16-bit failure mode mask per MCQ option index. */
    val distractorMasks: List<Int> = emptyList(),
    /** v3.5.39 G2/G4: Combined 16-bit expected cognitive trap mask for tripwire matching. */
    val expectedTrapMask: Int = 0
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

    fun uncoveredChapters(
        accuracies: List<PyqChapterAccuracy>,
        syllabusChapters: List<SyllabusChapterEntity>,
        aliases: List<ChapterAliasEntity>
    ): List<SyllabusChapterEntity> {
        val attemptedIds = aliases.filter { alias ->
            accuracies.any {
                it.attempted > 0 && it.subject.equals(alias.subject, true) &&
                    it.chapter.equals(alias.freeChapter, true)
            }
        }.map { it.canonicalChapterId }.toSet()
        return syllabusChapters.filterNot { it.id in attemptedIds }
    }

    fun weakestUncoveredChapters(
        accuracies: List<PyqChapterAccuracy>,
        syllabusChapters: List<SyllabusChapterEntity>,
        aliases: List<ChapterAliasEntity>,
        limit: Int
    ): List<SyllabusChapterEntity> = uncoveredChapters(accuracies, syllabusChapters, aliases)
        .sortedWith(compareByDescending<SyllabusChapterEntity> { it.weight }.thenBy { it.order })
        .take(limit.coerceAtLeast(0))

    fun masteryPercent(coveredChapters: Int, totalChapters: Int): Float =
        if (totalChapters <= 0) 0f else coveredChapters.coerceIn(0, totalChapters) * 100f / totalChapters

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
            val masksArr = obj.optJSONArray("distractorMasks") ?: obj.optJSONArray("failureModeMasks")
            val distractorMasks = if (masksArr != null) {
                (0 until masksArr.length()).map { idx -> masksArr.optInt(idx, 0) and 0xFFFF }
            } else {
                emptyList()
            }
            val expectedTrapMask = obj.optInt("expectedTrapMask", 0) and 0xFFFF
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
                distractorMasks = distractorMasks,
                expectedTrapMask = expectedTrapMask,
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
        distractorMasks: List<Int> = emptyList(),
        expectedTrapMask: Int = 0,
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
            source = cleanSource,
            distractorMasks = distractorMasks.map { it and 0xFFFF },
            expectedTrapMask = expectedTrapMask and 0xFFFF
        )
    }

    fun validateCustomQuestion(
        subject: String,
        chapter: String,
        q: String,
        opts: List<String>,
        ans: Int,
        solution: String,
        trap: String,
        exam: String = "JEE Main",
        difficulty: String = "medium"
    ): String? {
        if (subject.isBlank()) return "Subject is required."
        if (chapter.isBlank()) return "Chapter is required."
        if (exam.isBlank()) return "Exam is required."
        if (difficulty.isBlank()) return "Difficulty is required."
        if (q.trim().length < 10) return "Question must be at least 10 characters."
        if (opts.size != 4 || opts.any { it.isBlank() }) return "Exactly 4 non-empty options are required."
        if (ans !in 0..3) return "Correct answer index must be between 0 and 3."
        if (solution.isBlank()) return "Solution is required."
        if (trap.isBlank()) return "Trap note is required."
        return null
    }

    fun sortCustomNewestFirst(questions: List<PyqQuestion>): List<PyqQuestion> =
        questions.sortedByDescending { item ->
            item.id.removePrefix("custom-").toLongOrNull() ?: 0L
        }

    fun mergeBundledAndCustom(bundled: List<PyqQuestion>, custom: List<PyqQuestion>): List<PyqQuestion> {
        if (custom.isEmpty()) return bundled
        val byId = LinkedHashMap<String, PyqQuestion>(bundled.size + custom.size)
        for (item in bundled) byId[item.id] = item
        for (item in custom) byId[item.id] = item
        return byId.values.toList()
    }

    fun toJsonArray(questions: List<PyqQuestion>): String {
        val arr = JSONArray()
        for (item in questions) {
            arr.put(JSONObject().apply {
                put("id", item.id)
                put("subject", item.subject)
                put("chapter", item.chapter)
                put("exam", item.exam)
                put("difficulty", item.difficulty)
                put("q", item.q)
                put("opts", JSONArray(item.opts))
                put("ans", item.ans)
                put("solution", item.solution)
                put("trap", item.trap)
                put("tags", JSONArray(item.tags))
                put("source", item.source)
                if (item.distractorMasks.isNotEmpty()) {
                    put("distractorMasks", JSONArray(item.distractorMasks.map { it and 0xFFFF }))
                }
                if (item.expectedTrapMask != 0) {
                    put("expectedTrapMask", item.expectedTrapMask and 0xFFFF)
                }
            })
        }
        return arr.toString()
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

    /**
     * Phase 2: Room-backed accuracy from ChapterStatsEntity. When [questions]
     * is non-empty, rows are filtered to chapters present in that bank so the
     * result matches the legacy question-driven grouping. Callers fall back to
     * [chapterAccuracy] with stats_json when the repo is empty.
     */
    suspend fun chapterAccuracyFromRepo(
        repo: PyqAttemptRepository,
        questions: List<PyqQuestion> = emptyList()
    ): List<PyqChapterAccuracy> {
        val map = repo.getCachedChapterAccuracyMap()
        if (map.isEmpty()) return emptyList()
        val knownPairs: Set<Pair<String, String>>? =
            if (questions.isEmpty()) null else questions.map { it.chapter to it.subject }.toSet()
        return map.values
            .filter { knownPairs == null || (it.chapter to it.subject) in knownPairs }
            .sortedWith(
                compareBy<PyqChapterAccuracy> { it.accuracyPercent }
                    .thenByDescending { it.attempted }
            )
    }

    suspend fun weakestChaptersFromRepo(
        repo: PyqAttemptRepository,
        limit: Int = 5
    ): List<PyqChapterAccuracy> = weakestChapters(repo.getChapterAccuracy(), limit)

    internal fun chapterAccuracyFromStats(
        rows: List<ChapterStatsEntity>,
        questions: List<PyqQuestion>
    ): List<PyqChapterAccuracy> {
        if (rows.isEmpty()) return emptyList()
        val knownPairs: Set<Pair<String, String>>? =
            if (questions.isEmpty()) null else questions.map { it.chapter to it.subject }.toSet()
        return rows
            .filter { row ->
                row.totalCount > 0 && (knownPairs == null || (row.chapter to row.subject) in knownPairs)
            }
            .map { row ->
                val pct = ((row.correctCount * 100.0) / row.totalCount).toInt()
                PyqChapterAccuracy(
                    chapter = row.chapter,
                    subject = row.subject,
                    attempted = row.totalCount,
                    correct = row.correctCount,
                    accuracyPercent = pct
                )
            }
            .sortedWith(
                compareBy<PyqChapterAccuracy> { it.accuracyPercent }
                    .thenByDescending { it.attempted }
            )
    }

    fun timedSelection(
        questions: List<PyqQuestion>,
        count: Int = 20,
        seed: Long = System.currentTimeMillis()
    ): List<PyqQuestion> {
        if (questions.size <= count) return questions.shuffled(java.util.Random(seed))
        val rng = java.util.Random(seed)
        val subjects = listOf("Physics", "Chemistry", "Maths", "Biology")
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

    /**
     * Adaptive daily 10Q set prioritizing weak chapters, then unattempted questions,
     * deterministically ordered per [dayOfYear]. Works 100% offline.
     */
    fun dailyAdaptiveWeakSet(
        questions: List<PyqQuestion>,
        statsById: Map<String, PyqAttemptStat>,
        count: Int = 10,
        dayOfYear: Int = 1
    ): List<PyqQuestion> {
        if (questions.isEmpty() || count <= 0) return emptyList()
        val accuracies = chapterAccuracy(questions, statsById)
        val weakChapters = accuracies
            .filter { it.attempted > 0 && it.accuracyPercent < 75 }
            .map { it.chapter }
            .toSet()
            .ifEmpty { weakestChapters(accuracies, limit = 5).map { it.chapter }.toSet() }

        val rng = java.util.Random(dayOfYear.toLong().coerceAtLeast(1L) * 7919L)
        val shuffled = questions.shuffled(rng)
        val scored = shuffled.sortedByDescending { q ->
            val stat = statsById[q.id]
            val unattempted = stat == null || stat.attempted == 0
            val inWeak = q.chapter in weakChapters
            when {
                inWeak && unattempted -> 4
                inWeak -> 3
                unattempted -> 2
                else -> 1
            }
        }
        return scored.take(count)
    }

    fun filterQuestions(
        questions: List<PyqQuestion>,
        bookmarks: Set<String> = emptySet(),
        query: String = "",
        subject: String = "All",
        chapter: String = "All",
        difficulty: String = "All",
        examOrYear: String = "All",
        trapTag: String = "All",
        bookmarkedOnly: Boolean = false
    ): List<PyqQuestion> {
        val needle = query.trim().lowercase(Locale.ROOT)
        return questions.filter { q ->
            if (bookmarkedOnly && q.id !in bookmarks) return@filter false
            if (subject != "All" && !q.subject.equals(subject, ignoreCase = true)) return@filter false
            if (chapter != "All" && !q.chapter.equals(chapter, ignoreCase = true)) return@filter false
            if (difficulty != "All" && !q.difficulty.equals(difficulty, ignoreCase = true)) return@filter false
            if (examOrYear != "All" && !q.exam.contains(examOrYear, ignoreCase = true)) return@filter false
            if (trapTag != "All") {
                val hasTag = q.tags.any { it.equals(trapTag, ignoreCase = true) }
                val hasTrapWord = q.trap.contains(trapTag, ignoreCase = true)
                if (!hasTag && !hasTrapWord) return@filter false
            }
            if (needle.isNotEmpty()) {
                val hit = q.q.lowercase(Locale.ROOT).contains(needle) ||
                    q.chapter.lowercase(Locale.ROOT).contains(needle) ||
                    q.subject.lowercase(Locale.ROOT).contains(needle) ||
                    q.exam.lowercase(Locale.ROOT).contains(needle) ||
                    q.trap.lowercase(Locale.ROOT).contains(needle) ||
                    q.tags.any { it.lowercase(Locale.ROOT).contains(needle) }
                if (!hit) return@filter false
            }
            true
        }
    }

    fun extractTrapTags(questions: List<PyqQuestion>, limit: Int = 24): List<String> {
        return questions
            .asSequence()
            .flatMap { it.tags.asSequence() }
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(limit)
            .map { it.key }
    }

    fun extractExams(questions: List<PyqQuestion>): List<String> {
        return questions
            .map { it.exam.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
    }
}

suspend fun chapterAccuracyWithRepoFallback(context: Context, questions: List<PyqQuestion>): List<PyqChapterAccuracy> {
    val repository = (context.applicationContext as? LockedInApplication)?.getContainer()?.pyqAttemptRepository
    val roomRows = repository?.let { runCatching { PyqBankLogic.chapterAccuracyFromRepo(it, questions) }.getOrDefault(emptyList()) }
        .orEmpty()
    return roomRows.ifEmpty { PyqBankLogic.chapterAccuracy(questions, PyqBankStore.getStats(context)) }
}

object ChapterNormalizer {
    @Volatile private var aliases: Map<Pair<String, String>, String> = emptyMap()

    fun replaceAliases(rows: List<ChapterAliasEntity>) {
        aliases = rows.associate { (normalizeKey(it.subject) to normalizeKey(it.freeChapter)) to it.canonicalChapterId }
    }

    fun normalize(subject: String, chapter: String): String? =
        aliases[normalizeKey(subject) to normalizeKey(chapter)]

    private fun normalizeKey(value: String): String = value.trim().lowercase(Locale.ROOT)
}

object PyqBankStore {
    private const val PREFS_NAME = "pyq_bank_prefs"
    private const val KEY_STATS_JSON = "stats_json"
    private const val KEY_DAILY_STREAK = "daily_streak"
    private const val KEY_LAST_DAILY_KEY = "last_daily_key"
    private const val KEY_REMINDER_ENABLED = "daily_reminder_enabled"
    private const val KEY_REMINDER_HOUR = "daily_reminder_hour"
    private const val KEY_REMINDER_MINUTE = "daily_reminder_minute"
    private const val KEY_CUSTOM_JSON = "custom_pyq_json"
    private const val KEY_IMPORTED_JSON = "imported_pyq_json"
    private const val KEY_BOOKMARKS_JSON = "bookmarks_json"
    private const val FIRESTORE_BASE =
        "https://firestore.googleapis.com/v1/projects/my-study-project-c37cd/databases/(default)/documents"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadBundledOnly(context: Context): List<PyqQuestion> {
        val json = context.assets.open("pyq-bank.json").bufferedReader().use { it.readText() }
        return PyqBankLogic.parse(json)
    }

    fun loadBundled(context: Context): List<PyqQuestion> {
        val base = PyqBankLogic.mergeBundledAndCustom(loadBundledOnly(context), loadCachedCustom(context))
        return PyqBankLogic.mergeBundledAndCustom(base, loadImported(context))
    }

    fun bundledCount(context: Context): Int = runCatching { loadBundledOnly(context).size }.getOrDefault(0)

    fun customCount(context: Context): Int = loadCachedCustom(context).size

    fun loadImported(context: Context): List<PyqQuestion> {
        val raw = prefs(context).getString(KEY_IMPORTED_JSON, null) ?: return emptyList()
        return runCatching { PyqBankLogic.parse(raw) }.getOrDefault(emptyList())
    }

    fun saveImportedQuestions(context: Context, newQuestions: List<PyqQuestion>): Int {
        if (newQuestions.isEmpty()) return 0
        val existing = loadImported(context)
        val merged = PyqBankLogic.mergeBundledAndCustom(existing, newQuestions)
        prefs(context).edit().putString(KEY_IMPORTED_JSON, PyqBankLogic.toJsonArray(merged)).apply()
        return merged.size - existing.size
    }

    fun loadCachedCustom(context: Context): List<PyqQuestion> {
        val raw = prefs(context).getString(KEY_CUSTOM_JSON, null) ?: return emptyList()
        return runCatching { PyqBankLogic.parse(raw) }.getOrDefault(emptyList())
    }

    private fun saveCachedCustom(context: Context, list: List<PyqQuestion>) {
        prefs(context).edit().putString(KEY_CUSTOM_JSON, PyqBankLogic.toJsonArray(list)).apply()
    }

    suspend fun syncCustomFromFirestore(context: Context): List<PyqQuestion> = withContext(Dispatchers.IO) {
        runCatching {
            val apiKey = URLEncoder.encode(LeaderboardRepository.WEB_API_KEY, "UTF-8")
            val conn = (URL("$FIRESTORE_BASE/pyq_custom?pageSize=200&key=$apiKey").openConnection() as HttpURLConnection).apply {
                connectTimeout = 6_000
                readTimeout = 8_000
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            val body = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) return@withContext loadCachedCustom(context)
            val docs = JSONObject(body).optJSONArray("documents") ?: JSONArray()
            val parsed = (0 until docs.length()).mapNotNull { idx ->
                val doc = docs.optJSONObject(idx) ?: return@mapNotNull null
                fromFirestoreDocument(doc)
            }
            saveCachedCustom(context, parsed)
            parsed
        }.getOrElse { loadCachedCustom(context) }
    }

    suspend fun saveCustomQuestion(context: Context, question: PyqQuestion): Result<PyqQuestion> = withContext(Dispatchers.IO) {
        val token = PresenceAuth.getIdToken(context)
        if (token.isNullOrBlank()) {
            return@withContext Result.failure(IllegalStateException("Sign in as admin before saving custom PYQs."))
        }
        val clean = question.copy(
            id = question.id.ifBlank { "custom-${System.currentTimeMillis()}" },
            source = "custom"
        )
        runCatching {
            val apiKey = URLEncoder.encode(LeaderboardRepository.WEB_API_KEY, "UTF-8")
            val docId = URLEncoder.encode(clean.id, "UTF-8")
            val conn = (URL("$FIRESTORE_BASE/pyq_custom/$docId?key=$apiKey").openConnection() as HttpURLConnection).apply {
                requestMethod = "PATCH"
                connectTimeout = 6_000
                readTimeout = 8_000
                doOutput = true
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
            val payload = toFirestoreFields(clean).toString()
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val body = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                error("Firestore save failed (HTTP $code): ${body.take(180)}")
            }
            val updated = loadCachedCustom(context).filterNot { it.id == clean.id } + clean
            saveCachedCustom(context, updated)
            clean
        }
    }

    suspend fun deleteCustomQuestion(context: Context, questionId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val token = PresenceAuth.getIdToken(context)
        if (token.isNullOrBlank()) {
            return@withContext Result.failure(IllegalStateException("Sign in as admin before deleting custom PYQs."))
        }
        runCatching {
            val apiKey = URLEncoder.encode(LeaderboardRepository.WEB_API_KEY, "UTF-8")
            val docId = URLEncoder.encode(questionId, "UTF-8")
            val conn = (URL("$FIRESTORE_BASE/pyq_custom/$docId?key=$apiKey").openConnection() as HttpURLConnection).apply {
                requestMethod = "DELETE"
                connectTimeout = 6_000
                readTimeout = 8_000
                setRequestProperty("Authorization", "Bearer $token")
            }
            val code = conn.responseCode
            val body = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299 && code != 404) {
                error("Firestore delete failed (HTTP $code): ${body.take(180)}")
            }
            val updated = loadCachedCustom(context).filterNot { it.id == questionId }
            saveCachedCustom(context, updated)
        }
    }

    suspend fun testFirestoreReachable(): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val apiKey = URLEncoder.encode(LeaderboardRepository.WEB_API_KEY, "UTF-8")
            val conn = (URL("$FIRESTORE_BASE/pyq_custom?pageSize=1&key=$apiKey").openConnection() as HttpURLConnection).apply {
                connectTimeout = 4_000
                readTimeout = 5_000
            }
            conn.responseCode in 200..299
        }.getOrDefault(false)
    }

    private fun fromFirestoreDocument(doc: JSONObject): PyqQuestion? {
        val fields = doc.optJSONObject("fields") ?: return null
        val docName = doc.optString("name", "")
        val docId = docName.substringAfterLast('/').ifBlank { fields.optJSONObject("id")?.optString("stringValue", "") ?: "" }
        val optsValues = fields.optJSONObject("opts")?.optJSONObject("arrayValue")?.optJSONArray("values") ?: return null
        val opts = (0 until optsValues.length()).mapNotNull { idx ->
            optsValues.optJSONObject(idx)?.optString("stringValue")
        }
        val tagsValues = fields.optJSONObject("tags")?.optJSONObject("arrayValue")?.optJSONArray("values")
        val tags = if (tagsValues != null) {
            (0 until tagsValues.length()).mapNotNull { idx -> tagsValues.optJSONObject(idx)?.optString("stringValue") }
        } else {
            emptyList()
        }
        val ansStr = fields.optJSONObject("ans")?.optString("integerValue") ?: "0"
        return PyqBankLogic.normalizeQuestion(
            id = docId,
            subject = fields.optJSONObject("subject")?.optString("stringValue", "").orEmpty(),
            chapter = fields.optJSONObject("chapter")?.optString("stringValue", "").orEmpty(),
            exam = fields.optJSONObject("exam")?.optString("stringValue", "JEE Main").orEmpty(),
            difficulty = fields.optJSONObject("difficulty")?.optString("stringValue", "medium").orEmpty(),
            q = fields.optJSONObject("q")?.optString("stringValue", "").orEmpty(),
            opts = opts,
            ans = ansStr.toIntOrNull() ?: 0,
            solution = fields.optJSONObject("solution")?.optString("stringValue", "").orEmpty(),
            trap = fields.optJSONObject("trap")?.optString("stringValue", "").orEmpty(),
            tags = tags,
            source = fields.optJSONObject("source")?.optString("stringValue", "custom").orEmpty()
        )
    }

    private fun toFirestoreFields(q: PyqQuestion): JSONObject {
        fun strVal(v: String) = JSONObject().put("stringValue", v)
        fun arrVal(items: List<String>) = JSONObject().put(
            "arrayValue",
            JSONObject().put("values", JSONArray().apply { items.forEach { put(strVal(it)) } })
        )
        val fields = JSONObject()
            .put("id", strVal(q.id))
            .put("subject", strVal(q.subject))
            .put("chapter", strVal(q.chapter))
            .put("exam", strVal(q.exam))
            .put("difficulty", strVal(q.difficulty))
            .put("q", strVal(q.q))
            .put("opts", arrVal(q.opts))
            .put("ans", JSONObject().put("integerValue", q.ans.toString()))
            .put("solution", strVal(q.solution))
            .put("trap", strVal(q.trap))
            .put("tags", arrVal(q.tags))
            .put("source", strVal("custom"))
            .put("createdAt", JSONObject().put("timestampValue", java.time.Instant.now().toString()))
        return JSONObject().put("fields", fields)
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

    const val MAX_MISTAKE_NOTE_CHARS = 200

    fun formatMistakeNote(question: PyqQuestion): String {
        val ansText = question.opts.getOrNull(question.ans).orEmpty()
        return "${question.chapter}: ${question.q.take(MAX_MISTAKE_NOTE_CHARS)} -> Ans: $ansText"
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
            val note = formatMistakeNote(question)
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

    fun getDailyStreak(context: Context): Int = StreakStateProvider.load(context).current

    fun isDailyAnsweredToday(context: Context): Boolean =
        prefs(context).getString(KEY_LAST_DAILY_KEY, null) == todayKey()

    fun recordDailyAnswered(context: Context): Int {
        val p = prefs(context)
        val today = todayKey()
        val last = p.getString(KEY_LAST_DAILY_KEY, null)
        if (last == today) return p.getInt(KEY_DAILY_STREAK, 1)

        val currentStreak = p.getInt(KEY_DAILY_STREAK, 0)
        val nextStreak = if (last == yesterdayKey()) currentStreak + 1 else 1
        p.edit { putString(KEY_LAST_DAILY_KEY, today); putInt(KEY_DAILY_STREAK, nextStreak) }
        return nextStreak
    }

    fun isDailyReminderEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_REMINDER_ENABLED, false)

    fun setDailyReminderEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit { putBoolean(KEY_REMINDER_ENABLED, enabled) }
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

    fun getBookmarks(context: Context): Set<String> {
        val raw = prefs(context).getString(KEY_BOOKMARKS_JSON, null) ?: return emptySet()
        return runCatching {
            val arr = JSONArray(raw)
            buildSet {
                for (i in 0 until arr.length()) {
                    val id = arr.optString(i, "").trim()
                    if (id.isNotEmpty()) add(id)
                }
            }
        }.getOrDefault(emptySet())
    }

    fun toggleBookmark(context: Context, questionId: String): Set<String> {
        val current = getBookmarks(context).toMutableSet()
        if (!current.add(questionId)) {
            current.remove(questionId)
        }
        val arr = JSONArray()
        current.forEach { arr.put(it) }
        prefs(context).edit().putString(KEY_BOOKMARKS_JSON, arr.toString()).apply()
        return current
    }
}
