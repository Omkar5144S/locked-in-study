package app.omkar.lockedin.nativeui.ui.ai.mastery

import app.omkar.lockedin.nativeui.data.DailyMissionEngine
import app.omkar.lockedin.nativeui.ui.ai.lesson.MiniJson

/** Four lightweight reasons only. No full-solution history is stored. */
enum class DiagnosticTag(val wire: String) {
    CONCEPT_GAP("Concept Gap"),
    TRAP_MISREAD("Trap/Misread"),
    CALC_SLIP("Calc Slip"),
    TIME_PRESSURE("Time Pressure");

    companion object {
        fun from(value: String?): DiagnosticTag? = values().firstOrNull { it.wire.equals(value, ignoreCase = true) }
    }
}

data class DiagnosticEvent(
    val tag: DiagnosticTag,
    val topic: String,
    val itemId: String = "",
    val atMs: Long = 0L
)

data class TopicTagSummary(val topic: String, val counts: Map<DiagnosticTag, Int>) {
    val total: Int get() = counts.values.sum()
    val dominant: DiagnosticTag? get() = counts.maxByOrNull { it.value }?.key
}

object DiagnosticTagRollup {
    /** Compressed: one line per topic with tag counts. No prompt/solution payload. */
    fun summarize(events: List<DiagnosticEvent>): List<TopicTagSummary> = events
        .groupBy { it.topic.trim().take(80).ifBlank { "General" } }
        .toSortedMap()
        .map { (topic, list) ->
            TopicTagSummary(topic, list.groupingBy { it.tag }.eachCount())
        }

    fun compress(events: List<DiagnosticEvent>): String = summarize(events).joinToString("; ") { s ->
        val parts = DiagnosticTag.values().filter { s.counts[it]?.let { n -> n > 0 } == true }
            .joinToString(",") { "${it.wire}:${s.counts[it] ?: 0}" }
        "${s.topic}|$parts"
    }
}

data class PracticeQuestion(
    val id: String,
    val prompt: String,
    val options: List<String>,
    val answerIndex: Int,
    val explanation: String,
    val mistakeTag: String = ""
)

object PracticeQuestionSchema {
    fun parse(raw: String): List<PracticeQuestion>? {
        val root = MiniJson.obj(MiniJson.parse(raw)) ?: return null
        if (MiniJson.number(root["schemaVersion"], 1.0).toInt() != 1) return null
        val arr = MiniJson.arr(root["questions"]) ?: return null
        val out = arr.mapNotNull { item ->
            val o = MiniJson.obj(item) ?: return@mapNotNull null
            val options = MiniJson.arr(o["options"])?.map { MiniJson.text(it).take(240) }?.take(6) ?: emptyList()
            val answerIndex = MiniJson.number(o["answer_index"], -1.0).toInt()
            if (options.size < 2 || answerIndex !in options.indices) return@mapNotNull null
            val prompt = MiniJson.text(o["prompt"]).take(1_000)
            if (prompt.isBlank()) return@mapNotNull null
            PracticeQuestion(
                id = MiniJson.text(o["id"]).take(48).ifBlank { "q${options.hashCode()}" },
                prompt = prompt,
                options = options,
                answerIndex = answerIndex,
                explanation = MiniJson.text(o["explanation"]).take(2_000),
                mistakeTag = MiniJson.text(o["mistake_tag"]).take(48)
            )
        }
        return if (out.isEmpty() || out.size > 5) null else out
    }
}

data class FlashcardDraft(
    val id: String,
    val front: String,
    val back: String,
    val topic: String = "",
    val sourceNoteId: String? = null,
    val sourcePage: Int? = null,
    val sourceLink: String? = null,
    val sourceTitle: String = ""
)

object MasteryDedupe {
    private fun normalize(text: String): String = text.lowercase().replace(Regex("\\s+"), " ").trim().take(300)

    fun key(card: FlashcardDraft): String = "${normalize(card.front)}::${normalize(card.back)}"

    fun dedupe(cards: List<FlashcardDraft>): List<FlashcardDraft> {
        val seen = HashSet<String>()
        return cards.filter { card ->
            if (card.front.isBlank() || card.back.isBlank()) false else seen.add(key(card))
        }.take(40)
    }

    fun withBacklink(card: FlashcardDraft, noteId: String?, page: Int?, title: String?): FlashcardDraft =
        if (noteId.isNullOrBlank() && page == null) card
        else card.copy(
            sourceNoteId = card.sourceNoteId ?: noteId?.take(80),
            sourcePage = card.sourcePage ?: page,
            sourceTitle = card.sourceTitle.ifBlank { title?.take(120) ?: "" }
        )
}

data class FeynmanGap(val gap: String, val why: String, val fix: String = "")
data class FeynmanResult(val gaps: List<FeynmanGap>, val followUp: String, val topic: String = "")

object FeynmanSchema {
    /** Never emits or invents a score. A numeric `score` in model output is ignored. */
    fun parse(raw: String): FeynmanResult? {
        val root = MiniJson.obj(MiniJson.parse(raw)) ?: return null
        if (MiniJson.number(root["schemaVersion"], 1.0).toInt() != 1) return null
        val gaps = MiniJson.arr(root["gaps"])?.mapNotNull { item ->
            val o = MiniJson.obj(item) ?: return@mapNotNull null
            val gap = MiniJson.text(o["gap"]).take(300)
            if (gap.isBlank()) return@mapNotNull null
            FeynmanGap(gap, MiniJson.text(o["why"]).take(300), MiniJson.text(o["fix"]).take(300))
        }?.take(5) ?: return null
        val followUp = MiniJson.text(root["follow_up"]).take(500)
        if (followUp.isBlank()) return null
        return FeynmanResult(gaps, followUp, MiniJson.text(root["topic"]).take(120))
    }

    fun gapsToCards(result: FeynmanResult, noteId: String? = null): List<FlashcardDraft> =
        result.gaps.mapIndexed { index, gap ->
            FlashcardDraft(
                id = "feynman_${result.topic.hashCode()}_$index",
                front = "Explain: ${gap.gap.take(200)}",
                back = gap.fix.ifBlank { gap.why }.take(400),
                topic = result.topic,
                sourceNoteId = noteId
            )
        }
}

data class RecallPrompt(val text: String, val timestampSec: Int)

data class LectureDigest(
    val videoId: String,
    val outline: List<String>,
    val flashcards: List<FlashcardDraft>,
    val recallPrompts: List<RecallPrompt>,
    val transcriptUsed: Boolean = false
)

object LectureDigestSchema {
    fun parse(raw: String, videoId: String, transcriptAvailable: Boolean): LectureDigest? {
        val root = MiniJson.obj(MiniJson.parse(raw)) ?: return null
        if (MiniJson.number(root["schemaVersion"], 1.0).toInt() != 1) return null
        val outline = MiniJson.arr(root["outline"])?.map { MiniJson.text(it).take(300) }?.take(12) ?: emptyList()
        val cards = MiniJson.arr(root["flashcards"])?.mapNotNull { item ->
            val o = MiniJson.obj(item) ?: return@mapNotNull null
            val front = MiniJson.text(o["front"]).take(300)
            val back = MiniJson.text(o["back"]).take(600)
            if (front.isBlank() || back.isBlank()) return@mapNotNull null
            FlashcardDraft(
                id = MiniJson.text(o["id"]).take(64).ifBlank { "lecture_${videoId.hashCode()}_${front.hashCode()}" },
                front = front, back = back,
                topic = MiniJson.text(o["topic"]).take(80),
                sourceLink = MiniJson.text(o["source_link"]).take(300)
            )
        }?.take(5) ?: emptyList()
        val prompts = MiniJson.arr(root["recall_prompts"])?.mapNotNull { item ->
            val o = MiniJson.obj(item) ?: return@mapNotNull null
            val text = MiniJson.text(o["text"]).take(300)
            if (text.isBlank()) return@mapNotNull null
            RecallPrompt(text, MiniJson.number(o["timestamp_sec"]).toInt().coerceAtLeast(0))
        }?.take(3) ?: emptyList()
        if (outline.isEmpty() && cards.isEmpty() && prompts.isEmpty()) return null
        return LectureDigest(
            videoId = videoId.take(120),
            outline = outline,
            flashcards = MasteryDedupe.dedupe(cards),
            recallPrompts = prompts,
            transcriptUsed = transcriptAvailable && MiniJson.bool(root["transcript_used"]) == true
        )
    }

    fun emptyFor(videoId: String) = LectureDigest(videoId.take(120), emptyList(), emptyList(), emptyList(), false)
}

data class PendingCapture(
    val id: String,
    val text: String,
    val source: String,
    val createdAtMs: Long,
    val title: String = ""
)

object MasteryOfflineQueue {
    fun enqueue(queue: List<PendingCapture>, item: PendingCapture): List<PendingCapture> =
        if (item.text.isBlank()) queue else (queue + item.copy(text = item.text.take(20_000))).takeLast(20)

    fun drain(queue: List<PendingCapture>, id: String): List<PendingCapture> = queue.filterNot { it.id == id }

    fun enabled(hasKey: Boolean, offline: Boolean): Boolean = hasKey && !offline
}

data class CardSpec(
    val id: String,
    val front: String,
    val back: String,
    val subject: String = "",
    val sourceTag: String = "",
    val sourceNoteId: String? = null,
    val sourcePage: Int? = null
)

object MasteryDeckSync {
    fun fromWrongAnswer(
        questionId: String,
        front: String,
        back: String,
        subject: String,
        mistakeTag: String
    ): CardSpec = CardSpec(
        id = "wrong_${questionId.hashCode().toUInt()}",
        front = front.take(600),
        back = back.take(1_000),
        subject = subject.take(80),
        sourceTag = "Doubt • $mistakeTag"
    )

    /** Deterministic merge by id; caller maps the result into FlashcardItem and calls syncMistakeRevisionDeck. */
    fun merge(existing: List<CardSpec>, incoming: List<CardSpec>): List<CardSpec> {
        val byId = LinkedHashMap<String, CardSpec>()
        existing.forEach { byId[it.id] = it }
        incoming.forEach { byId[it.id] = it }
        return byId.values.take(200)
    }
}

data class DeckStatus(val deckId: String, val title: String, val due: Int, val total: Int, val leechCount: Int = 0) {
    val isLeech: Boolean get() = leechCount >= 3
}

data class ReviewHubSnapshot(val decks: List<DeckStatus>, val dueTotal: Int, val sessionMinutes: Int = 10) {
    val todayDeck: DeckStatus? get() = decks.maxByOrNull { it.due }
}

object ReviewHubLogic {
    /** 10-minute session: due cards first, then leeches, then remaining cards. */
    fun sessionOrder(cards: List<Pair<String, Boolean>>, dueIds: Set<String>, maxCards: Int = 20): List<String> {
        val ordered = cards.sortedWith(
            compareByDescending<Pair<String, Boolean>> { it.first in dueIds }.thenByDescending { it.second }.thenBy { it.first }
        )
        return ordered.take(maxCards.coerceAtLeast(0)).map { it.first }
    }

    fun summarize(decks: List<DeckStatus>): ReviewHubSnapshot = ReviewHubSnapshot(
        decks = decks.sortedWith(compareByDescending<DeckStatus> { it.due }.thenBy { it.deckId }),
        dueTotal = decks.sumOf { it.due }
    )
}

object MasteryMissionBridge {
    fun inputs(
        dueCards: Int,
        weakChapters: List<DailyMissionEngine.ChapterStrength>,
        recentNoteTitles: List<String>,
        minutesToday: Int = 0,
        streakDays: Int = 0,
        daysToExam: Int? = null,
        availableMinutes: Int = DailyMissionEngine.DEFAULT_AVAILABLE_MINUTES
    ): DailyMissionEngine.Inputs = DailyMissionEngine.Inputs(
        minutesToday = minutesToday,
        streakDays = streakDays,
        dueCards = dueCards,
        weakChapters = weakChapters,
        recentNoteTitles = recentNoteTitles,
        daysToExam = daysToExam,
        availableMinutes = availableMinutes
    )

    fun rankedMasteryMissions(inputs: DailyMissionEngine.Inputs): List<DailyMissionEngine.Mission> =
        DailyMissionEngine.rank(inputs).filter { it.type in setOf(
            DailyMissionEngine.MissionType.REVIEW,
            DailyMissionEngine.MissionType.WEAK_CHAPTER,
            DailyMissionEngine.MissionType.NOTES_CONTINUITY
        ) }
}
