package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.data.db.ChapterAliasEntity
import app.omkar.lockedin.data.db.SyllabusChapterEntity
import app.omkar.lockedin.data.db.SyllabusSubjectEntity
import kotlin.math.roundToInt

enum class ReadinessTier {
    LOW,      // < 40%
    MEDIUM,   // 40..69%
    GOOD,     // 70..90%
    EXCELLENT // > 90%
}

data class ChapterReadiness(
    val chapterId: String,
    val chapterName: String,
    val subjectName: String,
    val accuracyPct: Int,
    val weight: Float,
    val attempted: Int
)

data class SubjectReadiness(
    val subjectName: String,
    val readinessPct: Int,
    val attemptedChapters: Int,
    val totalChapters: Int
)

data class ReadinessReport(
    val readinessPct: Int,
    val tier: ReadinessTier,
    val hasAttempts: Boolean,
    val hint: String?,
    val perSubject: List<SubjectReadiness>,
    val strongest: List<ChapterReadiness>,
    val weakest: List<ChapterReadiness>
)

/**
 * Pure JVM weighted readiness predictor (Milestone B2).
 * Readiness is weighted chapter mastery across attempted chapters — NOT an exam score prediction.
 */
object ReadinessPredictor {

    fun tierFor(pct: Int): ReadinessTier = when {
        pct < 40 -> ReadinessTier.LOW
        pct < 70 -> ReadinessTier.MEDIUM
        pct <= 90 -> ReadinessTier.GOOD
        else -> ReadinessTier.EXCELLENT
    }

    /**
     * Returns null when [syllabusChapters] is empty (no syllabus imported).
     * Returns 0% with hint "start practising" when syllabus is imported but no attempts exist.
     */
    fun compute(
        syllabusSubjects: List<SyllabusSubjectEntity>,
        syllabusChapters: List<SyllabusChapterEntity>,
        aliases: List<ChapterAliasEntity>,
        accuracies: List<PyqChapterAccuracy>
    ): ReadinessReport? {
        if (syllabusChapters.isEmpty()) return null

        val subjectNamesById = syllabusSubjects.associate { it.id to it.name }

        // Map canonicalChapterId -> aggregated (correct, attempted) across any matching aliases
        val attemptedByCanonical = HashMap<String, Pair<Int, Int>>()
        for (alias in aliases) {
            val matching = accuracies.filter {
                it.attempted > 0 &&
                    it.subject.equals(alias.subject, ignoreCase = true) &&
                    it.chapter.equals(alias.freeChapter, ignoreCase = true)
            }
            if (matching.isEmpty()) continue
            val prev = attemptedByCanonical[alias.canonicalChapterId] ?: (0 to 0)
            val addCorrect = matching.sumOf { it.correct }
            val addAttempted = matching.sumOf { it.attempted }
            attemptedByCanonical[alias.canonicalChapterId] =
                (prev.first + addCorrect) to (prev.second + addAttempted)
        }

        val chapterRows = ArrayList<ChapterReadiness>()
        var weightedSum = 0.0
        var totalWeight = 0.0

        data class SubjAccum(
            var weightedSum: Double = 0.0,
            var totalWeight: Double = 0.0,
            var attemptedCount: Int = 0,
            var totalCount: Int = 0
        )
        val subjectAccum = LinkedHashMap<String, SubjAccum>()

        for (ch in syllabusChapters) {
            val subjName = subjectNamesById[ch.subjectId] ?: ch.subjectId
            val acc = subjectAccum.getOrPut(subjName) { SubjAccum() }
            acc.totalCount++

            val counts = attemptedByCanonical[ch.id]
            if (counts != null && counts.second > 0) {
                val accuracyFraction = counts.first.toDouble() / counts.second.toDouble()
                val accuracyPct = (accuracyFraction * 100.0).roundToInt().coerceIn(0, 100)
                val w = ch.weight.coerceAtLeast(0.1f).toDouble()
                weightedSum += accuracyFraction * 100.0 * w
                totalWeight += w

                acc.weightedSum += accuracyFraction * 100.0 * w
                acc.totalWeight += w
                acc.attemptedCount++

                chapterRows += ChapterReadiness(
                    chapterId = ch.id,
                    chapterName = ch.name,
                    subjectName = subjName,
                    accuracyPct = accuracyPct,
                    weight = ch.weight,
                    attempted = counts.second
                )
            }
        }

        if (chapterRows.isEmpty() || totalWeight <= 0.0) {
            return ReadinessReport(
                readinessPct = 0,
                tier = ReadinessTier.LOW,
                hasAttempts = false,
                hint = "start practising",
                perSubject = subjectAccum.map { (name, a) ->
                    SubjectReadiness(name, 0, 0, a.totalCount)
                }.sortedBy { it.subjectName },
                strongest = emptyList(),
                weakest = emptyList()
            )
        }

        val overall = (weightedSum / totalWeight).roundToInt().coerceIn(0, 100)
        val perSubject = subjectAccum.map { (name, a) ->
            val pct = if (a.totalWeight > 0.0) (a.weightedSum / a.totalWeight).roundToInt().coerceIn(0, 100) else 0
            SubjectReadiness(name, pct, a.attemptedCount, a.totalCount)
        }.sortedBy { it.subjectName }

        val strongest = chapterRows
            .sortedWith(compareByDescending<ChapterReadiness> { it.accuracyPct }.thenByDescending { it.weight })
            .take(3)
        val weakest = chapterRows
            .sortedWith(compareBy<ChapterReadiness> { it.accuracyPct }.thenByDescending { it.weight })
            .take(3)

        return ReadinessReport(
            readinessPct = overall,
            tier = tierFor(overall),
            hasAttempts = true,
            hint = null,
            perSubject = perSubject,
            strongest = strongest,
            weakest = weakest
        )
    }
}
