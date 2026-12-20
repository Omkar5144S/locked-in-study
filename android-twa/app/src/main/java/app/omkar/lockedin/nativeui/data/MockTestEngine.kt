package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.data.db.MockResultEntity
import app.omkar.lockedin.data.db.MockTestEntity
import app.omkar.lockedin.di.AppContainer
import java.util.UUID
import kotlin.random.Random

/**
 * Standard exam format definition (O14).
 */
data class ExamFormatConfig(
    val name: String,
    val totalQ: Int,
    val durationMin: Int,
    val marksCorrect: Int,
    val marksWrong: Int,
    val marksUnanswered: Int
) {
    companion object {
        val JEE_MAIN = ExamFormatConfig(
            name = "JEE Main",
            totalQ = 75,
            durationMin = 180,
            marksCorrect = 4,
            marksWrong = -1,
            marksUnanswered = 0
        )
        val NEET = ExamFormatConfig(
            name = "NEET",
            totalQ = 200,
            durationMin = 200,
            marksCorrect = 4,
            marksWrong = -1,
            marksUnanswered = 0
        )
        fun forExamLabel(label: String): ExamFormatConfig =
            if (label.contains("NEET", ignoreCase = true)) NEET else JEE_MAIN
    }
}

/**
 * Configuration for starting a full Mock Test (Milestone B1).
 */
data class MockTestConfig(
    val examType: String = "JEE Main",
    val durationMin: Int = ExamFormatConfig.forExamLabel(examType).durationMin,
    val questionCount: Int = 30,
    val subjectFilter: String? = null,
    val seed: Long = System.currentTimeMillis()
)

data class MockChapterBreakdown(
    val chapter: String,
    val subject: String,
    val correct: Int,
    val total: Int,
    val accuracyPct: Int
)

data class MockSubjectBreakdown(
    val subject: String,
    val correct: Int,
    val total: Int,
    val accuracyPct: Int
)

data class MockGradeResult(
    val resultEntity: MockResultEntity,
    val totalScore: Int,
    val maxScore: Int,
    val accuracyPct: Int,
    val perChapter: List<MockChapterBreakdown>,
    val perSubject: List<MockSubjectBreakdown>,
    val wrongQuestionIds: List<String>,
    val elapsedSeconds: Int = 0
)

/**
 * Pure JVM-testable selection, grading, serialization, and Room submission logic
 * for full Mock Tests. Separate from existing Timed Practice flow.
 */
object MockTestEngine {

    const val SOURCE_SCREEN_MOCK = "mock_test"

    fun selectQuestions(
        pool: List<PyqQuestion>,
        config: MockTestConfig
    ): List<PyqQuestion> {
        val filtered = if (config.subjectFilter.isNullOrBlank() ||
            config.subjectFilter.equals("All", ignoreCase = true)
        ) {
            pool
        } else {
            pool.filter { it.subject.equals(config.subjectFilter, ignoreCase = true) }
        }
        if (filtered.isEmpty()) return emptyList()
        val shuffled = filtered.shuffled(Random(config.seed))
        return if (config.questionCount <= 0 || config.questionCount >= shuffled.size) {
            shuffled
        } else {
            shuffled.take(config.questionCount)
        }
    }

    fun createMockTestEntity(
        config: MockTestConfig,
        questions: List<PyqQuestion>,
        startedAtMs: Long = System.currentTimeMillis(),
        id: String = UUID.randomUUID().toString()
    ): MockTestEntity {
        val filterLabel = config.subjectFilter
            ?.takeIf { it.isNotBlank() && !it.equals("All", ignoreCase = true) }
            ?.let { " · $it" }
            .orEmpty()
        return MockTestEntity(
            id = id,
            name = "${config.examType} Mock$filterLabel (${questions.size}Q)",
            examType = config.examType,
            durationMin = config.durationMin,
            questionIds = questions.map { it.id },
            startedAt = startedAtMs,
            submittedAt = null
        )
    }

    fun grade(
        mockTestId: String,
        questions: List<PyqQuestion>,
        answers: Map<String, Int>,
        timePerQuestionMs: Map<String, Long> = emptyMap(),
        resultId: String = UUID.randomUUID().toString()
    ): MockGradeResult {
        var totalScore = 0
        val maxScore = questions.size
        val wrongIds = ArrayList<String>()

        data class Counter(var correct: Int = 0, var total: Int = 0)

        val chapterCounters = LinkedHashMap<Pair<String, String>, Counter>()
        val subjectCounters = LinkedHashMap<String, Counter>()

        for (q in questions) {
            val selected = answers[q.id]
            val isCorrect = selected != null && selected == q.ans
            if (isCorrect) {
                totalScore++
            } else {
                wrongIds.add(q.id)
            }

            val chKey = q.subject to q.chapter
            val chCounter = chapterCounters.getOrPut(chKey) { Counter() }
            chCounter.total++
            if (isCorrect) chCounter.correct++

            val subjCounter = subjectCounters.getOrPut(q.subject) { Counter() }
            subjCounter.total++
            if (isCorrect) subjCounter.correct++
        }

        val perChapter = chapterCounters.map { (key, c) ->
            MockChapterBreakdown(
                chapter = key.second,
                subject = key.first,
                correct = c.correct,
                total = c.total,
                accuracyPct = if (c.total > 0) ((c.correct * 100.0) / c.total).toInt() else 0
            )
        }.sortedWith(compareBy<MockChapterBreakdown> { it.accuracyPct }.thenByDescending { it.total })

        val perSubject = subjectCounters.map { (subject, c) ->
            MockSubjectBreakdown(
                subject = subject,
                correct = c.correct,
                total = c.total,
                accuracyPct = if (c.total > 0) ((c.correct * 100.0) / c.total).toInt() else 0
            )
        }.sortedBy { it.subject }

        val perChapterJson = serializePerChapter(perChapter)
        val timeJson = serializeTimes(timePerQuestionMs)
        val accuracyPct = if (maxScore > 0) ((totalScore * 100.0) / maxScore).toInt() else 0

        val entity = MockResultEntity(
            id = resultId,
            mockTestId = mockTestId,
            totalScore = totalScore,
            maxScore = maxScore,
            perChapterJson = perChapterJson,
            wrongQuestionIds = wrongIds,
            timePerQuestionJson = timeJson
        )

        val totalElapsedSeconds = (timePerQuestionMs.values.sum() / 1000L).toInt().coerceAtLeast(0)
        return MockGradeResult(
            resultEntity = entity,
            totalScore = totalScore,
            maxScore = maxScore,
            accuracyPct = accuracyPct,
            perChapter = perChapter,
            perSubject = perSubject,
            wrongQuestionIds = wrongIds,
            elapsedSeconds = totalElapsedSeconds
        )
    }

    fun weakestChapters(
        perChapter: List<MockChapterBreakdown>,
        limit: Int = 5
    ): List<MockChapterBreakdown> =
        perChapter
            .sortedWith(compareBy<MockChapterBreakdown> { it.accuracyPct }.thenByDescending { it.total })
            .take(limit)

    fun serializePerChapter(list: List<MockChapterBreakdown>): String {
        val sb = StringBuilder("[")
        list.forEachIndexed { idx, item ->
            if (idx > 0) sb.append(',')
            sb.append('{')
            sb.append("\"chapter\":\"").append(escapeJson(item.chapter)).append("\",")
            sb.append("\"subject\":\"").append(escapeJson(item.subject)).append("\",")
            sb.append("\"correct\":").append(item.correct).append(',')
            sb.append("\"total\":").append(item.total).append(',')
            sb.append("\"accuracyPct\":").append(item.accuracyPct)
            sb.append('}')
        }
        sb.append(']')
        return sb.toString()
    }

    fun parsePerChapterJson(json: String): List<MockChapterBreakdown> {
        val trimmed = json.trim()
        if (!trimmed.startsWith("[") || !trimmed.endsWith("]")) return emptyList()
        val objRegex = Regex("""\{([^{}]*)\}""")
        val strField = { body: String, key: String ->
            Regex(""""$key"\s*:\s*"((?:\\.|[^"\\])*)"""").find(body)?.groupValues?.get(1)
                ?.replace("\\\"", "\"")
                ?.replace("\\\\", "\\")
                .orEmpty()
        }
        val intField = { body: String, key: String ->
            Regex(""""$key"\s*:\s*(-?\d+)""").find(body)?.groupValues?.get(1)?.toIntOrNull()
        }
        return objRegex.findAll(trimmed).mapNotNull { match ->
            val body = match.groupValues[1]
            val chapter = strField(body, "chapter")
            val subject = strField(body, "subject")
            val total = intField(body, "total") ?: 0
            val correct = intField(body, "correct") ?: 0
            if (chapter.isBlank() && subject.isBlank() && total == 0) return@mapNotNull null
            MockChapterBreakdown(
                chapter = chapter,
                subject = subject,
                correct = correct,
                total = total,
                accuracyPct = intField(body, "accuracyPct")
                    ?: if (total > 0) ((correct * 100.0) / total).toInt() else 0
            )
        }.toList()
    }

    fun buildSubjectBreakdown(perChapter: List<MockChapterBreakdown>): List<MockSubjectBreakdown> {
        data class Counter(var correct: Int = 0, var total: Int = 0)
        val map = LinkedHashMap<String, Counter>()
        for (ch in perChapter) {
            val c = map.getOrPut(ch.subject) { Counter() }
            c.correct += ch.correct
            c.total += ch.total
        }
        return map.map { (subject, c) ->
            MockSubjectBreakdown(
                subject = subject,
                correct = c.correct,
                total = c.total,
                accuracyPct = if (c.total > 0) ((c.correct * 100.0) / c.total).toInt() else 0
            )
        }.sortedBy { it.subject }
    }

    fun elapsedSecondsFromResult(result: MockResultEntity): Long {
        val raw = result.timePerQuestionJson.trim()
        if (!raw.startsWith("{") || !raw.endsWith("}")) return 0L
        var totalMs = 0L
        Regex(""":\s*(\d+)""").findAll(raw).forEach { match ->
            totalMs += match.groupValues[1].toLongOrNull() ?: 0L
        }
        return (totalMs / 1000L).coerceAtLeast(0L)
    }

    private fun serializeTimes(timePerQuestionMs: Map<String, Long>): String {
        val sb = StringBuilder("{")
        var first = true
        for ((k, v) in timePerQuestionMs) {
            if (!first) sb.append(',')
            first = false
            sb.append('"').append(escapeJson(k)).append("\":").append(v)
        }
        sb.append('}')
        return sb.toString()
    }

    private fun escapeJson(value: String): String =
        value.replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")

    /**
     * Persists submission to Room:
     * 1. Updates MockTestEntity.submittedAt
     * 2. Inserts MockResultEntity
     * 3. Records each answered question as a PyqAttemptEntity (dual write with ChapterStatsEntity)
     *    so chapterAccuracyFromRepo, weak chapters, and readiness prediction update automatically.
     */
    suspend fun submitMockToRoom(
        container: AppContainer,
        mockTest: MockTestEntity,
        questions: List<PyqQuestion>,
        answers: Map<String, Int>,
        timePerQuestionMs: Map<String, Long> = emptyMap(),
        submittedAtMs: Long = System.currentTimeMillis()
    ): MockGradeResult {
        val graded = grade(
            mockTestId = mockTest.id,
            questions = questions,
            answers = answers,
            timePerQuestionMs = timePerQuestionMs
        )
        container.mockTestRepository.insert(mockTest.copy(submittedAt = submittedAtMs))
        container.mockResultRepository.insert(graded.resultEntity)

        for (q in questions) {
            val selected = answers[q.id] ?: continue
            val isCorrect = selected == q.ans
            val elapsed = timePerQuestionMs[q.id] ?: -1L
            runCatching {
                container.pyqAttemptRepository.recordAttempt(
                    questionId = q.id,
                    subject = q.subject,
                    chapter = q.chapter,
                    correct = isCorrect,
                    timeMs = elapsed,
                    timestampMs = submittedAtMs,
                    errorClass = null,
                    sourceScreen = SOURCE_SCREEN_MOCK
                )
            }
        }
        return graded
    }
}
