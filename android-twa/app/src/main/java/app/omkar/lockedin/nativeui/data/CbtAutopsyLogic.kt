package app.omkar.lockedin.nativeui.data

data class CbtGroupBreakdown(
    val name: String,
    val total: Int,
    val attempted: Int,
    val correct: Int,
    val wrong: Int,
    val skipped: Int,
    val ungraded: Int,
    val avgSeconds: Int,
    val accuracyPercent: Int?
)

data class CbtTimeSink(
    val questionNumber: Int,
    val sectionName: String,
    val chapter: String,
    val activeSeconds: Int,
    val outcomeLabel: String
)

enum class CbtRepairActionType {
    CONCEPT_DRILL,
    SPEED_DRILL,
    MISTAKE_REVIEW
}

data class CbtRepairStep(
    val sessionNumber: Int,
    val title: String,
    val detail: String,
    val targetChapter: String,
    val actionType: CbtRepairActionType
)

data class CbtHistoryEntry(
    val sessionId: String,
    val title: String,
    val blueprintId: String,
    val timestampMs: Long,
    val totalQuestions: Int,
    val attempted: Int,
    val correct: Int,
    val wrong: Int,
    val skipped: Int,
    val ungraded: Int,
    val accuracyPercent: Int?,
    val score: Int?,
    val maxScore: Int?,
    val avgSecondsPerQuestion: Int,
    val weakestChapter: String?
)

data class CbtAutopsyReport(
    val totalQuestions: Int,
    val attempted: Int,
    val correct: Int,
    val wrong: Int,
    val skipped: Int,
    val ungraded: Int,
    val accuracyPercent: Int?,
    val score: Int?,
    val maxGradedScore: Int?,
    val totalActiveSeconds: Int,
    val avgSecondsPerQuestion: Int,
    val sillyMistakeCount: Int,
    val confidentCount: Int,
    val subjectBreakdowns: List<CbtGroupBreakdown>,
    val chapterBreakdowns: List<CbtGroupBreakdown>,
    val timeSinks: List<CbtTimeSink>,
    val weakestChapter: String?,
    val repairPlan: List<CbtRepairStep>
)

/**
 * Pure-JVM post-test autopsy engine: computes accuracy, pace, time sinks, subject/chapter
 * breakdowns, and a deterministic 3-session repair plan without inventing missing scores.
 */
object CbtAutopsyLogic {

    fun analyze(session: CbtSessionState): CbtAutopsyReport {
        val qs = session.questions
        val total = qs.size
        val attempted = qs.count { it.selectedOption != null }
        val skipped = total - attempted
        val correct = qs.count { it.selectedOption != null && it.isCorrect == true }
        val wrong = qs.count { it.selectedOption != null && it.isCorrect == false }
        val graded = correct + wrong
        val ungraded = qs.count { it.selectedOption != null && it.isCorrect == null }
        val accuracy = if (graded > 0) (correct * 100) / graded else null
        val score = if (graded > 0) (correct * 4) - wrong else null
        val maxGradedScore = if (graded > 0) graded * 4 else null

        val totalSec = qs.sumOf { it.activeSeconds }
        val visitedOrAttempted = qs.count { it.visited || it.selectedOption != null }.coerceAtLeast(1)
        val avgSec = if (attempted > 0) totalSec / attempted else totalSec / visitedOrAttempted

        val subjectBreakdowns = buildBreakdowns(qs) { it.sectionName.ifBlank { it.subjectName } }
        val chapterBreakdowns = buildBreakdowns(qs) { it.chapter.ifBlank { "General" } }
            .sortedWith(
                compareBy<CbtGroupBreakdown> { it.accuracyPercent ?: Int.MAX_VALUE }
                    .thenByDescending { it.wrong + it.skipped }
            )

        val sinkThreshold = maxOf(90, (avgSec * 1.6).toInt())
        val timeSinks = qs
            .filter { it.activeSeconds > 0 && (it.activeSeconds >= sinkThreshold || it.activeSeconds >= 60) }
            .sortedByDescending { it.activeSeconds }
            .take(5)
            .map { q ->
                val outcome = when {
                    q.selectedOption == null -> "Skipped"
                    q.isCorrect == true -> "Correct"
                    q.isCorrect == false -> "Wrong"
                    else -> "Ungraded"
                }
                CbtTimeSink(
                    questionNumber = q.number,
                    sectionName = q.sectionName.ifBlank { q.subjectName },
                    chapter = q.chapter.ifBlank { "General" },
                    activeSeconds = q.activeSeconds,
                    outcomeLabel = outcome
                )
            }

        val weakest = chapterBreakdowns.firstOrNull { it.wrong > 0 || (it.accuracyPercent != null && it.accuracyPercent < 70) }?.name
            ?: chapterBreakdowns.firstOrNull { it.attempted > 0 }?.name

        val sillyCount = qs.count { it.sillyMistake }
        val confidentCount = qs.count { it.confident }
        val repairPlan = buildRepairPlan(
            weakestChapter = weakest,
            timeSinks = timeSinks,
            wrongCount = wrong,
            sillyCount = sillyCount
        )

        return CbtAutopsyReport(
            totalQuestions = total,
            attempted = attempted,
            correct = correct,
            wrong = wrong,
            skipped = skipped,
            ungraded = ungraded,
            accuracyPercent = accuracy,
            score = score,
            maxGradedScore = maxGradedScore,
            totalActiveSeconds = totalSec,
            avgSecondsPerQuestion = avgSec,
            sillyMistakeCount = sillyCount,
            confidentCount = confidentCount,
            subjectBreakdowns = subjectBreakdowns,
            chapterBreakdowns = chapterBreakdowns,
            timeSinks = timeSinks,
            weakestChapter = weakest,
            repairPlan = repairPlan
        )
    }

    private fun buildBreakdowns(
        questions: List<CbtQuestionState>,
        keySelector: (CbtQuestionState) -> String
    ): List<CbtGroupBreakdown> {
        return questions
            .groupBy(keySelector)
            .map { (group, list) ->
                val att = list.count { it.selectedOption != null }
                val cor = list.count { it.selectedOption != null && it.isCorrect == true }
                val wrg = list.count { it.selectedOption != null && it.isCorrect == false }
                val skp = list.size - att
                val ung = list.count { it.selectedOption != null && it.isCorrect == null }
                val grd = cor + wrg
                val sec = list.sumOf { it.activeSeconds }
                val avg = if (att > 0) sec / att else if (list.isNotEmpty()) sec / list.size else 0
                CbtGroupBreakdown(
                    name = group,
                    total = list.size,
                    attempted = att,
                    correct = cor,
                    wrong = wrg,
                    skipped = skp,
                    ungraded = ung,
                    avgSeconds = avg,
                    accuracyPercent = if (grd > 0) (cor * 100) / grd else null
                )
            }
    }

    private fun buildRepairPlan(
        weakestChapter: String?,
        timeSinks: List<CbtTimeSink>,
        wrongCount: Int,
        sillyCount: Int
    ): List<CbtRepairStep> {
        val primaryChapter = weakestChapter ?: "Weakest Chapter"
        val sinkChapter = timeSinks.firstOrNull()?.chapter ?: primaryChapter
        val step1 = CbtRepairStep(
            sessionNumber = 1,
            title = "Concept & Trap Repair: $primaryChapter",
            detail = if (wrongCount > 0) {
                "Solve 10 PYQs from $primaryChapter untimed and read every trap note."
            } else {
                "Run a 10Q Smart Practice set on $primaryChapter to lock in fundamentals."
            },
            targetChapter = primaryChapter,
            actionType = CbtRepairActionType.CONCEPT_DRILL
        )
        val step2 = CbtRepairStep(
            sessionNumber = 2,
            title = "15-Min Speed Drill: $sinkChapter",
            detail = if (timeSinks.isNotEmpty()) {
                "Cut ${timeSinks.first().activeSeconds}s time sinks with a 15m timed drill on $sinkChapter."
            } else {
                "Practice 15 questions in 15m to build pacing discipline."
            },
            targetChapter = sinkChapter,
            actionType = CbtRepairActionType.SPEED_DRILL
        )
        val step3 = CbtRepairStep(
            sessionNumber = 3,
            title = if (sillyCount > 0) "Silly-Mistake & Formula Check" else "Mistake Deck SM-2 Review",
            detail = if (sillyCount > 0) {
                "Review $sillyCount flagged silly mistakes in your Mistake Deck before the next mock."
            } else {
                "Complete your Mistake Revision deck due cards to lock in error fixes."
            },
            targetChapter = primaryChapter,
            actionType = CbtRepairActionType.MISTAKE_REVIEW
        )
        return listOf(step1, step2, step3)
    }

    fun recommendedNextBlueprint(report: CbtAutopsyReport): CbtBlueprintId {
        return when {
            report.totalQuestions >= 75 && report.weakestChapter != null -> CbtBlueprintId.DRILL_30
            report.avgSecondsPerQuestion > 120 -> CbtBlueprintId.DRILL_15
            else -> CbtBlueprintId.DRILL_30
        }
    }
}
