package app.omkar.lockedin.nativeui.data

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class ConstellationConceptNode(
    val tag: String,
    val questionCount: Int,
    val attempted: Int,
    val correct: Int,
    val masteryScore: Float
)

data class ConstellationChapterNode(
    val id: String,
    val subject: String,
    val chapter: String,
    val totalQuestions: Int,
    val attempted: Int,
    val correct: Int,
    val unresolvedMistakes: Int,
    val cardCount: Int,
    val dueCardCount: Int,
    val lastActivityMs: Long,
    val masteryScore: Float,
    val recencyScore: Float,
    val glowIntensity: Float,
    val x: Float,
    val y: Float,
    val concepts: List<ConstellationConceptNode>,
    val classLevel: String = "both"
)

data class ConstellationSubjectNode(
    val subject: String,
    val chapters: List<ConstellationChapterNode>,
    val masteryScore: Float,
    val recencyScore: Float,
    val glowIntensity: Float,
    val x: Float,
    val y: Float
)

data class ConstellationGraph(
    val subjects: List<ConstellationSubjectNode>,
    val totalChapters: Int,
    val masteredChapters: Int,
    val weakChapters: List<ConstellationChapterNode>
)

/**
 * Pure-JVM local mastery graph builder: Subject -> Chapter -> ConceptTag
 * combining PYQ attempt stats, Mistake Log entries, and SM-2 Flashcard progress.
 */
object ConstellationEngine {
    private const val THIRTY_DAYS_MS = 30L * 24L * 60L * 60L * 1000L

    fun computeRecencyScore(lastActivityMs: Long, nowMs: Long): Float {
        if (lastActivityMs <= 0L || nowMs <= 0L) return 0f
        val ageMs = (nowMs - lastActivityMs).coerceAtLeast(0L)
        if (ageMs >= THIRTY_DAYS_MS) return 0f
        return (1f - (ageMs.toFloat() / THIRTY_DAYS_MS.toFloat())).coerceIn(0f, 1f)
    }

    fun computeChapterMastery(
        attempted: Int,
        correct: Int,
        unresolvedMistakes: Int,
        reviewedCards: Int,
        avgCardEase: Float
    ): Float {
        val hasPyq = attempted > 0
        val hasCards = reviewedCards > 0
        if (!hasPyq && !hasCards && unresolvedMistakes == 0) return 0f

        var score = 0f
        var weightSum = 0f

        if (hasPyq) {
            val pyqAcc = (correct.toFloat() / attempted.toFloat()).coerceIn(0f, 1f)
            // Confidence ramp: 1-2 attempts shouldn't instantly hit 100% mastery.
            val confidence = (attempted.toFloat() / 5f).coerceIn(0.35f, 1f)
            score += (pyqAcc * confidence) * 0.75f
            weightSum += 0.75f
        }
        if (hasCards) {
            val cardFactor = ((avgCardEase - 1.3f) / 1.4f).coerceIn(0.2f, 1f)
            score += cardFactor * 0.25f
            weightSum += 0.25f
        }
        val base = if (weightSum > 0f) (score / weightSum) else 0.15f
        val penalty = (unresolvedMistakes * 0.08f).coerceAtMost(0.45f)
        return (base - penalty).coerceIn(0f, 1f)
    }

    fun buildGraph(
        questions: List<PyqQuestion>,
        statsById: Map<String, PyqAttemptStat>,
        mistakes: List<FlaggedMistakeEntry> = emptyList(),
        cards: List<FlashcardItem> = emptyList(),
        nowMs: Long = 0L,
        syllabusChapters: List<app.omkar.lockedin.data.db.SyllabusChapterEntity> = emptyList(),
        syllabusSubjects: List<app.omkar.lockedin.data.db.SyllabusSubjectEntity> = emptyList()
    ): ConstellationGraph {
        if (questions.isEmpty() && mistakes.isEmpty() && cards.isEmpty() && syllabusChapters.isEmpty()) {
            return ConstellationGraph(emptyList(), 0, 0, emptyList())
        }

        // Single source of truth: seed EVERY imported syllabus chapter (no hardcoded caps).
        val subjectNameById = syllabusSubjects.associate { it.id to it.name.trim().ifBlank { it.id } }
        val chapterQuestions = LinkedHashMap<Pair<String, String>, MutableList<PyqQuestion>>()
        val chapterClassByKey = HashMap<Pair<String, String>, String>()
        val normalizedSeedKey = HashMap<Pair<String, String>, Pair<String, String>>()

        syllabusChapters.forEach { ch ->
            val subj = subjectNameById[ch.subjectId]
                ?: ch.subjectId.replaceFirstChar { it.uppercase() }.ifBlank { "General" }
            val chapName = ch.name.trim().ifBlank { ch.id }
            val key = subj to chapName
            chapterQuestions.getOrPut(key) { mutableListOf() }
            val resolvedClass = ch.classLevel.trim().takeIf { it == "11" || it == "12" || it == "both" }
                ?: app.omkar.lockedin.data.ChapterClassCatalog.classLevelForId(ch.id)
                    .takeIf { it == "11" || it == "12" || it == "both" }
                ?: app.omkar.lockedin.data.ChapterClassCatalog.classLevelForName(subj, chapName)
            chapterClassByKey[key] = resolvedClass
            normalizedSeedKey[subj.lowercase() to app.omkar.lockedin.data.ChapterClassCatalog.normChapter(chapName)] = key
            normalizedSeedKey[subj.lowercase() to app.omkar.lockedin.data.ChapterClassCatalog.normChapter(ch.id)] = key
        }

        fun resolveCanonicalKey(rawSubj: String, rawChap: String): Pair<String, String> {
            val subj = rawSubj.trim().ifBlank { "General" }
            val chap = rawChap.trim().ifBlank { "General" }
            val normKey = subj.lowercase() to app.omkar.lockedin.data.ChapterClassCatalog.normChapter(chap)
            normalizedSeedKey[normKey]?.let { return it }
            chapterQuestions.keys.firstOrNull { (s, c) -> s.equals(subj, true) && c.equals(chap, true) }?.let { return it }
            return subj to chap
        }

        // Group PYQ questions by (Subject, Chapter), mapping onto imported syllabus nodes first.
        questions.forEach { q ->
            val key = resolveCanonicalKey(q.subject, q.chapter)
            chapterQuestions.getOrPut(key) { mutableListOf() }.add(q)
            chapterClassByKey.putIfAbsent(
                key,
                app.omkar.lockedin.data.ChapterClassCatalog.classLevelForName(key.first, key.second)
            )
        }

        // Index mistakes by (Subject, matching chapter prefix or General)
        val unresolvedMistakesByChap = HashMap<Pair<String, String>, Int>()
        val latestMistakeMsByChap = HashMap<Pair<String, String>, Long>()
        mistakes.forEach { m ->
            val subj = m.subject.trim().ifBlank { "General" }
            val strippedNote = m.note.trim().replace(Regex("^\\[[^\\]]+]\\s*"), "")
            val colonIdx = strippedNote.indexOf(':')
            val rawChap = if (colonIdx in 2..48) strippedNote.substring(0, colonIdx).trim() else "General"
            val matchedChap = chapterQuestions.keys
                .firstOrNull { (s, c) -> s.equals(subj, true) && c.equals(rawChap, true) }
                ?.second ?: rawChap
            val key = subj to matchedChap
            if (!m.isResolved) {
                unresolvedMistakesByChap[key] = (unresolvedMistakesByChap[key] ?: 0) + 1
            }
            val prevMs = latestMistakeMsByChap[key] ?: 0L
            if (m.timestampMs > prevMs) latestMistakeMsByChap[key] = m.timestampMs
            chapterQuestions.getOrPut(key) { mutableListOf() }
        }

        // Index flashcards by matching chapter/subject
        val cardsByChap = HashMap<Pair<String, String>, MutableList<FlashcardItem>>()
        cards.forEach { c ->
            val subj = c.subject.trim().ifBlank { "General" }
            val frontChap = Regex("^\\[([^\\]]+)]").find(c.front)?.groupValues?.getOrNull(1)?.trim()
            val matchedChap = if (!frontChap.isNullOrBlank()) {
                chapterQuestions.keys.firstOrNull { (s, ch) -> s.equals(subj, true) && ch.equals(frontChap, true) }?.second
                    ?: frontChap
            } else {
                "General"
            }
            val key = subj to matchedChap
            cardsByChap.getOrPut(key) { mutableListOf() }.add(c)
            chapterQuestions.getOrPut(key) { mutableListOf() }
        }

        val bySubject = chapterQuestions.entries.groupBy { it.key.first }
        val subjectEntries = bySubject.entries.sortedBy { it.key }
        val totalSubjects = subjectEntries.size.coerceAtLeast(1)

        val subjectNodes = subjectEntries.mapIndexed { sIdx, (subject, chapEntries) ->
            val sAngle = (2.0 * PI * sIdx) / totalSubjects - (PI / 2.0)
            val sRadius = if (totalSubjects == 1) 0f else 0.27f
            val sx = (0.5f + sRadius * cos(sAngle).toFloat()).coerceIn(0.16f, 0.84f)
            val sy = (0.5f + sRadius * sin(sAngle).toFloat()).coerceIn(0.18f, 0.82f)

            val sortedChaps = chapEntries.sortedBy { it.key.second }
            val chapCount = sortedChaps.size.coerceAtLeast(1)

            val chapterNodes = sortedChaps.mapIndexed { cIdx, (key, qList) ->
                val (_, chapter) = key
                var attempted = 0
                var correct = 0
                val tagMap = LinkedHashMap<String, Triple<Int, Int, Int>>() // count, att, cor

                qList.forEach { q ->
                    val st = statsById[q.id]
                    val a = st?.attempted ?: 0
                    val c = st?.correct ?: 0
                    attempted += a
                    correct += c
                    val effectiveTags = if (q.tags.isNotEmpty()) q.tags else listOf(chapter)
                    effectiveTags.forEach { t ->
                        val prev = tagMap[t] ?: Triple(0, 0, 0)
                        tagMap[t] = Triple(prev.first + 1, prev.second + a, prev.third + c)
                    }
                }

                val chapCards = cardsByChap[key].orEmpty()
                val reviewedCards = chapCards.count { it.reps > 0 || it.lastReviewedAtMs > 0L }
                val avgEase = if (reviewedCards > 0) {
                    chapCards.filter { it.reps > 0 || it.lastReviewedAtMs > 0L }
                        .map { it.easeFactor.toFloat() }
                        .average()
                        .toFloat()
                } else {
                    2.5f
                }
                val dueCards = if (nowMs > 0L) chapCards.count { it.dueAtMs <= nowMs } else 0
                val lastCardMs = chapCards.maxOfOrNull { it.lastReviewedAtMs } ?: 0L
                val lastMistakeMs = latestMistakeMsByChap[key] ?: 0L
                val lastActMs = maxOf(lastCardMs, lastMistakeMs)
                val unresolved = unresolvedMistakesByChap[key] ?: 0

                val mastery = computeChapterMastery(
                    attempted = attempted,
                    correct = correct,
                    unresolvedMistakes = unresolved,
                    reviewedCards = reviewedCards,
                    avgCardEase = avgEase
                )
                val recency = computeRecencyScore(lastActMs, nowMs)
                val glow = if (mastery == 0f && recency == 0f) 0f else (mastery * 0.65f + recency * 0.35f).coerceIn(0f, 1f)

                val cAngle = (2.0 * PI * cIdx) / chapCount + sAngle
                val ring = if (cIdx % 2 == 0) 0.14f else 0.21f
                val cx = (sx + ring * cos(cAngle).toFloat()).coerceIn(0.06f, 0.94f)
                val cy = (sy + ring * sin(cAngle).toFloat()).coerceIn(0.08f, 0.92f)

                val conceptNodes = tagMap.entries
                    .sortedByDescending { it.value.first }
                    .take(8)
                    .map { (tag, counts) ->
                        val (tCount, tAtt, tCor) = counts
                        val tMastery = if (tAtt > 0) (tCor.toFloat() / tAtt.toFloat()).coerceIn(0f, 1f) else 0f
                        ConstellationConceptNode(
                            tag = tag,
                            questionCount = tCount,
                            attempted = tAtt,
                            correct = tCor,
                            masteryScore = tMastery
                        )
                    }

                ConstellationChapterNode(
                    id = "${subject}::$chapter",
                    subject = subject,
                    chapter = chapter,
                    totalQuestions = qList.size,
                    attempted = attempted,
                    correct = correct,
                    unresolvedMistakes = unresolved,
                    cardCount = chapCards.size,
                    dueCardCount = dueCards,
                    lastActivityMs = lastActMs,
                    masteryScore = mastery,
                    recencyScore = recency,
                    glowIntensity = glow,
                    x = cx,
                    y = cy,
                    concepts = conceptNodes,
                    classLevel = chapterClassByKey[key]
                        ?: app.omkar.lockedin.data.ChapterClassCatalog.classLevelForName(subject, chapter)
                )
            }

            val sMastery = if (chapterNodes.isNotEmpty()) {
                chapterNodes.map { it.masteryScore }.average().toFloat()
            } else 0f
            val sRecency = if (chapterNodes.isNotEmpty()) {
                chapterNodes.maxOf { it.recencyScore }
            } else 0f
            val sGlow = if (sMastery == 0f && sRecency == 0f) 0f else (sMastery * 0.65f + sRecency * 0.35f).coerceIn(0f, 1f)

            ConstellationSubjectNode(
                subject = subject,
                chapters = chapterNodes,
                masteryScore = sMastery,
                recencyScore = sRecency,
                glowIntensity = sGlow,
                x = sx,
                y = sy
            )
        }

        val allChapters = subjectNodes.flatMap { it.chapters }
        val mastered = allChapters.count { it.masteryScore >= 0.7f }
        val weak = allChapters
            .filter { (it.attempted > 0 || it.unresolvedMistakes > 0) && it.masteryScore < 0.6f }
            .sortedBy { it.masteryScore }
            .take(5)

        return ConstellationGraph(
            subjects = subjectNodes,
            totalChapters = allChapters.size,
            masteredChapters = mastered,
            weakChapters = weak
        )
    }

    fun buildClusterSummaryPrompt(node: ConstellationChapterNode): String {
        val concepts = node.concepts.take(5).joinToString(", ") { "${it.tag} (${(it.masteryScore * 100).toInt()}%)" }
        val accText = if (node.attempted > 0) "${(node.correct * 100) / node.attempted}%" else "unattempted"
        return """
            Give a crisp 3-bullet study strategy for ${node.subject} — ${node.chapter}.
            Student stats: PYQ accuracy $accText (${node.correct}/${node.attempted}), unresolved mistakes ${node.unresolvedMistakes}, due flashcards ${node.dueCardCount}.
            Concept tags: ${concepts.ifBlank { node.chapter }}.
            Keep it under 110 words: 1) Core concept trap, 2) Next 15-min drill, 3) Formula/recall focus.
        """.trimIndent()
    }
}
