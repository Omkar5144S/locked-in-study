package app.omkar.lockedin.nativeui.data

import android.content.Context
import app.omkar.lockedin.data.db.AppDatabase
import app.omkar.lockedin.data.db.StudentContextEntity
import app.omkar.lockedin.data.db.StudentContextDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Milestone C5: pure aggregate builder for student context JSON.
 * Stored as a single Room row (`student_context`, id = "singleton") and fed
 * into AI prompts via [asSystemContext].
 */
object StudentContextLogic {
    const val ROW_ID = "singleton"
    const val THROTTLE_MS = 5 * 60 * 1000L

    data class WeakChapter(
        val chapter: String,
        val subject: String,
        val accuracyPercent: Int,
        val attempted: Int
    )

    data class MistakePattern(val tag: String, val count: Int)

    data class Streak(val current: Int, val longest: Int)

    data class RecentSession(val dateKey: String, val subject: String, val minutes: Int)

    data class SyllabusCompletion(
        val percent: Int,
        val nextChapter: String?,
        val nextSubject: String?
    )

    data class Input(
        val weakChapters: List<WeakChapter> = emptyList(),
        val mistakePatterns: List<MistakePattern> = emptyList(),
        val streak: Streak = Streak(0, 0),
        val daysToExam: Int? = null,
        val recentSessions: List<RecentSession> = emptyList(),
        val syllabusCompletion: SyllabusCompletion = SyllabusCompletion(0, null, null),
        val chapterStages: Map<String, ChapterStage> = emptyMap(),
        val lastUpdatedMs: Long = 0L
    )

    fun buildJson(input: Input): String {
        val root = JSONObject()
        val weak = JSONArray()
        input.weakChapters
            .sortedWith(compareBy<WeakChapter> { it.accuracyPercent }.thenByDescending { it.attempted })
            .take(5)
            .forEach { w ->
                weak.put(
                    JSONObject()
                        .put("chapter", w.chapter)
                        .put("subject", w.subject)
                        .put("accuracyPercent", w.accuracyPercent.coerceIn(0, 100))
                        .put("attempted", w.attempted.coerceAtLeast(0))
                )
            }
        root.put("weakChapters", weak)

        val patterns = JSONArray()
        input.mistakePatterns
            .sortedWith(compareByDescending<MistakePattern> { it.count }.thenBy { it.tag })
            .take(3)
            .forEach { p -> patterns.put(JSONObject().put("tag", p.tag).put("count", p.count)) }
        root.put("mistakePatterns", patterns)

        root.put(
            "streak",
            JSONObject()
                .put("current", input.streak.current.coerceAtLeast(0))
                .put("longest", input.streak.longest.coerceAtLeast(0))
        )
        if (input.daysToExam != null) root.put("daysToExam", input.daysToExam) else root.put("daysToExam", JSONObject.NULL)

        val sessions = JSONArray()
        input.recentSessions
            .sortedByDescending { it.dateKey }
            .take(5)
            .forEach { s ->
                sessions.put(
                    JSONObject()
                        .put("dateKey", s.dateKey)
                        .put("subject", s.subject)
                        .put("minutes", s.minutes.coerceAtLeast(0))
                )
            }
        root.put("recentSessions", sessions)

        root.put(
            "syllabusCompletion",
            JSONObject()
                .put("percent", input.syllabusCompletion.percent.coerceIn(0, 100))
                .put("nextChapter", input.syllabusCompletion.nextChapter ?: JSONObject.NULL)
                .put("nextSubject", input.syllabusCompletion.nextSubject ?: JSONObject.NULL)
        )
        if (input.chapterStages.isNotEmpty()) {
            val stagesObj = JSONObject()
            input.chapterStages.forEach { (id, stage) ->
                if (id.isNotBlank() && stage != ChapterStage.NOT_STARTED) {
                    stagesObj.put(id, stage.wire)
                }
            }
            root.put("chapterStages", stagesObj)
        }
        root.put("lastUpdatedMs", input.lastUpdatedMs)
        return root.toString()
    }

    /** I-6: Compact student context (≤ ~200 tokens): top 3 weak chapters, streak, daysToExam, 1 session. */
    fun buildCompactJson(input: Input): String {
        fun esc(s: String): String = s.replace("\\", "\\\\").replace("\"", "\\\"")
        val weakJson = input.weakChapters
            .sortedWith(compareBy<WeakChapter> { it.accuracyPercent }.thenByDescending { it.attempted })
            .take(3)
            .joinToString(",") { w ->
                """{"s":"${esc(w.subject.take(4))}","c":"${esc(w.chapter.take(28))}","a":${w.accuracyPercent.coerceIn(0, 100)}}"""
            }
        val parts = mutableListOf(
            """"weak":[$weakJson]""",
            """"streak":${input.streak.current.coerceAtLeast(0)}"""
        )
        if (input.daysToExam != null) parts += """"daysToExam":${input.daysToExam}"""
        input.recentSessions.maxByOrNull { it.dateKey }?.let { s ->
            parts += """"last":"${esc(s.subject.take(4))} ${s.minutes}m""""
        }
        return "{${parts.joinToString(",")}}"
    }

    /** Prefix used when injecting into AI system context. */
    fun asSystemContext(json: String): String =
        "STUDENT CONTEXT (JSON):\n$json"

    fun asCompactSystemContext(input: Input): String =
        "CTX:\n${buildCompactJson(input)}"

    fun shouldRefresh(cachedAtMs: Long?, nowMs: Long, throttleMs: Long = THROTTLE_MS): Boolean =
        cachedAtMs == null || nowMs - cachedAtMs >= throttleMs || nowMs < cachedAtMs
}

/** Room-backed repository with 5-minute throttle. */
class StudentContextRepository(
    private val dao: StudentContextDao,
    private val appContext: Context?,
    private val nowMs: () -> Long = { System.currentTimeMillis() }
) {
    constructor(context: Context, database: AppDatabase) : this(
        database.studentContextDao(),
        context.applicationContext
    )

    suspend fun getCached(): StudentContextEntity? = withContext(Dispatchers.IO) { dao.get() }

    /** Computes and upserts the aggregate unless throttled. */
    suspend fun refresh(force: Boolean = false): String = withContext(Dispatchers.IO) {
        val now = nowMs()
        val cached = dao.get()
        if (!force && cached != null && !StudentContextLogic.shouldRefresh(cached.refreshedAtMs, now)) {
            return@withContext cached.json
        }
        val json = buildAggregate(now)
        dao.upsert(StudentContextEntity(id = StudentContextLogic.ROW_ID, json = json, refreshedAtMs = now))
        json
    }

    suspend fun asSystemContext(): String = StudentContextLogic.asSystemContext(getCached()?.json ?: "{}")

    private suspend fun buildAggregate(now: Long): String {
        val ctx = appContext ?: return StudentContextLogic.buildJson(StudentContextLogic.Input(lastUpdatedMs = now))
        val app = ctx.applicationContext as? app.omkar.lockedin.Application
        val container = app?.getContainer()
        val db = container?.database
        val today = StudyHistoryStore.todayKey()

        val accuracy = runCatching {
            if (container != null) PyqBankLogic.chapterAccuracyFromRepo(container.pyqAttemptRepository)
            else emptyList()
        }.getOrDefault(emptyList())
        val weak = accuracy
            .filter { it.attempted > 0 }
            .sortedWith(compareBy<PyqChapterAccuracy> { it.accuracyPercent }.thenByDescending { it.attempted })
            .take(5)
            .map { StudentContextLogic.WeakChapter(it.chapter, it.subject, it.accuracyPercent, it.attempted) }

        val mistakes = runCatching { db?.mistakeEntityDao()?.getAll().orEmpty() }.getOrDefault(emptyList())
        val patternCounts = mistakes.groupingBy { MistakeErrorClass.fromTag(it.errorClass).label }.eachCount()
        val patterns = patternCounts.map { StudentContextLogic.MistakePattern(it.key, it.value) }

        val dailyMap = StudyHistoryStore.getDailyMinutesMap(ctx)
        val streak = StudentContextLogic.Streak(
            current = StudyHistoryStore.computeCurrentStreak(dailyMap, today, StudyHistoryStore.getRecoveredDates(ctx)),
            longest = StudyHistoryStore.computeLongestStreak(dailyMap)
        )
        val daysToExam = ExamCountdownLogic.daysUntilExam(StudyHistoryStore.getExamDateKey(ctx), today)

        val recent = runCatching { db?.sessionEntityDao()?.getAll().orEmpty() }
            .getOrDefault(emptyList())
            .sortedByDescending { it.timestampMs }
            .take(5)
            .map { StudentContextLogic.RecentSession(it.dateKey, it.subject, it.minutes) }
        val historyRecent = if (recent.isEmpty()) {
            StudyHistoryStore.getAllSessionsByDate(ctx)
                .flatMap { (date, list) -> list.map { StudentContextLogic.RecentSession(date, it.subject, it.minutes) } }
                .sortedByDescending { it.dateKey }
                .take(5)
        } else emptyList()

        val syllabus = runCatching {
            container?.syllabusRepository?.let { repo ->
                val classConfig = ClassLevelFilter.readConfig(ctx)
                val classFilter: (app.omkar.lockedin.data.db.SyllabusChapterEntity) -> Boolean =
                    { ClassLevelFilter.isVisible(it.classLevel, classConfig) }
                val summary = repo.getCompletion(chapterFilter = classFilter)
                val nextId = summary.uncoveredChapterIds.firstOrNull()
                val allChapters = repo.getSubjects().flatMap { s ->
                    repo.getChapters(s.id).filter(classFilter).map { s.name to it }
                }
                val next = allChapters.firstOrNull { it.second.id == nextId }
                StudentContextLogic.SyllabusCompletion(
                    percent = summary.masteryPercent.toInt(),
                    nextChapter = next?.second?.name,
                    nextSubject = next?.first
                )
            }
        }.getOrNull() ?: StudentContextLogic.SyllabusCompletion(0, null, null)

        return StudentContextLogic.buildJson(
            StudentContextLogic.Input(
                weakChapters = weak,
                mistakePatterns = patterns,
                streak = streak,
                daysToExam = daysToExam,
                recentSessions = recent.ifEmpty { historyRecent },
                syllabusCompletion = syllabus,
                chapterStages = ChapterStageStore.getAllStages(ctx),
                lastUpdatedMs = now
            )
        )
    }
}
