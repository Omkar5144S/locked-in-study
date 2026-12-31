package app.omkar.lockedin.nativeui.study

import app.omkar.lockedin.nativeui.data.FlashcardItem
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Pure-Kotlin offline extractive study engine (BUILD_SPEC §14.3).
 * Zero network, zero API key, zero Android framework dependencies.
 */
object OfflineStudyEngine {

    const val ERR_EMPTY_SUMMARY =
        "Not enough text to summarize yet. Write a few sentences first."
    const val ERR_EMPTY_CARDS =
        "Not enough text to build flashcards yet. Write a few sentences first."
    const val ERR_EMPTY_QUIZ =
        "Not enough structured text to build a quiz offline. Add a free AI key for great quizzes."
    const val MSG_ASK_EMPTY_SOURCE =
        "This note is empty. Add some notes, a transcript or PDF text first — then ask me anything about it."
    const val MSG_ASK_NO_HITS =
        "I couldn't find anything about that in this note. Try different words, or add a free AI key in ⚙ Settings for open-ended answers.\n\n*Offline engine: it only retrieves and quotes your own material.*"
    const val MSG_ASK_ALL_EMPTY =
        "No notes contain relevant material yet."
    const val FOOTER_SUMMARY =
        "> Offline extractive summary. Add a free AI key in ⚙ Settings for structured, exam-focused notes."
    const val FOOTER_ASK =
        "*Offline retrieval answer — quoted from your notes.*"

    data class QuizQuestion(
        val question: String,
        val options: List<String>,
        val answerIndex: Int,
        val explanation: String
    )

    data class RetrievedChunk(
        val noteId: String,
        val text: String,
        val score: Double,
        val words: Int
    )

    /** v3.6.11 G3: Clickable citation linking an AI tutor response back to a saved note. */
    data class NoteCitation(
        val noteId: String,
        val title: String,
        val snippet: String
    )

    val STOP: Set<String> = (
        "a an the and or but if then else of to in on at by for with from as is are was were " +
            "be been being am do does did done have has had having will would shall should can " +
            "could may might must this that these those it its it's they them their there here " +
            "we our you your i me my he she his her not no nor so than too very just also into " +
            "over under about above below between through during before after up down out off " +
            "again further once more most some such only own same both each few other any all " +
            "which who whom what when where why how"
        ).split(' ').toSet()

    private val TOKEN_REGEX = Regex("""[\p{L}\p{N}][\p{L}\p{N}-]{2,}""")
    private val SENTENCE_SPLIT_REGEX = Regex(
        """(?<=[.!?。！？])\s+(?=[A-Z0-9"'“‘(\p{IsHan}\p{IsHiragana}\p{IsKatakana}\p{IsArabic}\p{IsDevanagari}])"""
    )
    private val LEADING_MD_REGEX = Regex("""^[\s#>*\-•]+""")
    private val WHITESPACE_REGEX = Regex("""\s+""")
    private val STRIP_MD_REGEX = Regex("""[#*_`>|]""")
    private val UNWRAP_MATH_REGEX = Regex("""\$([^$]+)\$""")
    private val PURE_DIGITS_REGEX = Regex("""^\d+$""")
    private val FORMULA_BOOST_REGEX = Regex("""=|→| is | are | means | defined as """)
    private val DEF_CARD_REGEX = Regex(
        """^(?:The\s+|A\s+|An\s+)?([A-Z][\w-]*(?:\s+[\w-]+){0,3})\s+(?:is|are|means|refers to|is defined as|is called)\s+(.{25,})$"""
    )

    fun tokens(text: String): List<String> =
        TOKEN_REGEX.findAll(text.lowercase())
            .map { it.value }
            .filter { it.length > 2 && it !in STOP }
            .toList()

    fun stripMd(text: String): String =
        UNWRAP_MATH_REGEX.replace(text, "$1")
            .replace(STRIP_MD_REGEX, "")
            .trim()

    fun sentences(text: String): List<String> {
        val normalized = text.replace("\r\n", "\n").replace("\r", "\n")
        val out = ArrayList<String>()
        for (para in normalized.split(Regex("""\n+"""))) {
            val cleanedPara = para.trim()
            if (cleanedPara.isEmpty()) continue
            val parts = cleanedPara.split(SENTENCE_SPLIT_REGEX)
            for (part in parts) {
                val cleaned = part
                    .replace(LEADING_MD_REGEX, "")
                    .replace("**", "")
                    .replace(WHITESPACE_REGEX, " ")
                    .trim()
                if (cleaned.length in 30..420 && cleaned.count { it == ' ' } >= 4) {
                    out.add(cleaned)
                }
            }
        }
        return out
    }

    fun termFreq(text: String): Map<String, Int> {
        val freq = LinkedHashMap<String, Int>()
        for (tok in tokens(text)) {
            freq[tok] = (freq[tok] ?: 0) + 1
        }
        return freq
    }

    fun keyTerms(text: String, n: Int): List<String> {
        if (n <= 0) return emptyList()
        return termFreq(text)
            .entries
            .filter { (tok, _) -> tok.length >= 4 && !PURE_DIGITS_REGEX.matches(tok) }
            .sortedByDescending { it.value }
            .take(n)
            .map { it.key }
    }

    fun topSentences(text: String, n: Int): List<String> {
        if (n <= 0) return emptyList()
        val sents = sentences(text)
        if (sents.isEmpty()) return emptyList()
        val freq = termFreq(text)
        data class Scored(val index: Int, val text: String, val score: Double)
        val scored = sents.mapIndexed { idx, s ->
            val unique = tokens(s).toSet()
            var score = unique.sumOf { freq[it] ?: 0 }.toDouble() / sqrt(unique.size + 3.0)
            if (idx == 0 || idx == 1) score *= 1.25
            if (FORMULA_BOOST_REGEX.containsMatchIn(s)) score *= 1.12
            Scored(idx, s, score)
        }
        return scored
            .sortedByDescending { it.score }
            .take(n)
            .sortedBy { it.index }
            .map { it.text }
    }

    fun localSummary(source: String): String {
        val top = topSentences(source, 7)
        if (top.isEmpty()) throw IllegalArgumentException(ERR_EMPTY_SUMMARY)
        val terms = keyTerms(source, 6)
        val allSents = sentences(source)
        val sb = StringBuilder()
        sb.appendLine("## Big picture")
        sb.appendLine(stripMd(top[0]))
        if (top.size > 1) {
            sb.appendLine()
            sb.appendLine("## Key points")
            for (s in top.drop(1)) {
                sb.appendLine("- ${stripMd(s)}")
            }
        }
        sb.appendLine()
        sb.appendLine("## Key terms to know")
        for (term in terms) {
            val lower = term.lowercase()
            val hit = allSents.firstOrNull { it.lowercase().contains(lower) }
            val desc = if (hit != null) stripMd(hit) else "appears repeatedly in this material."
            sb.appendLine("- **${capitalizeWord(term)}** — $desc")
        }
        sb.appendLine()
        sb.append(FOOTER_SUMMARY)
        return sb.toString().trim()
    }

    fun localCards(
        source: String,
        count: Int = 10,
        deckId: String = "offline_local",
        subject: String = "Notes",
        nowMs: Long = System.currentTimeMillis()
    ): List<FlashcardItem> {
        if (count <= 0) throw IllegalArgumentException(ERR_EMPTY_CARDS)
        val sents = sentences(source)
        if (sents.isEmpty()) throw IllegalArgumentException(ERR_EMPTY_CARDS)
        val freq = termFreq(source)
        val topTerms = keyTerms(source, 25)
        val seen = HashSet<String>()
        val cards = ArrayList<FlashcardItem>()

        fun emit(dedupeKey: String, question: String, answer: String, tag: String) {
            if (cards.size >= count) return
            if (!seen.add(dedupeKey)) return
            cards.add(
                newCard(
                    deckId = deckId,
                    subject = subject,
                    front = question,
                    back = answer,
                    sourceTag = tag,
                    sourceId = dedupeKey,
                    nowMs = nowMs
                )
            )
        }

        // 1. Definition cards
        for (s in sents) {
            if (cards.size >= count) break
            val m = DEF_CARD_REGEX.matchEntire(s) ?: continue
            val term = m.groupValues[1].trim()
            if (term.split(WHITESPACE_REGEX).size >= 4) continue
            val rhs = m.groupValues[2].trim().trimEnd('.')
            if (rhs.isEmpty()) continue
            val dedupeKey = "def:${term.lowercase()}"
            emit(
                dedupeKey = dedupeKey,
                question = "What is $term?",
                answer = "${capitalizeWord(rhs)}.",
                tag = "Offline • Definition"
            )
        }

        // 2. Cloze cards (sorted by term freq desc)
        if (cards.size < count && topTerms.isNotEmpty()) {
            val rankedTerms = topTerms.filter { it.length >= 4 }.sortedByDescending { freq[it] ?: 0 }
            for (s in sents) {
                if (cards.size >= count) break
                val matched = rankedTerms.firstOrNull { term ->
                    Regex("""\b${Regex.escape(term)}\b""", RegexOption.IGNORE_CASE).containsMatchIn(s)
                } ?: continue
                val termRegex = Regex("""\b${Regex.escape(matched)}\b""", RegexOption.IGNORE_CASE)
                val blanked = termRegex.replaceFirst(s, "_____")
                val dedupeKey = "cloze:${matched.lowercase()}:${s.take(24)}"
                emit(
                    dedupeKey = dedupeKey,
                    question = "Fill in the blank: $blanked",
                    answer = capitalizeWord(matched),
                    tag = "Offline • Cloze"
                )
            }
        }

        // 3. Fallback cards from remaining sentences
        if (cards.size < count) {
            for (s in sents) {
                if (cards.size >= count) break
                val topTok = tokens(s).maxByOrNull { freq[it] ?: 0 } ?: continue
                val dedupeKey = "misc:${s.take(30)}"
                emit(
                    dedupeKey = dedupeKey,
                    question = "Complete the statement about \"${capitalizeWord(topTok)}\":",
                    answer = s,
                    tag = "Offline • Recall"
                )
            }
        }

        if (cards.isEmpty()) throw IllegalArgumentException(ERR_EMPTY_CARDS)
        return cards.take(count)
    }

    fun localQuiz(
        source: String,
        count: Int = 6,
        random: Random = Random.Default
    ): List<QuizQuestion> {
        val cards = localCards(source, count + 4)
        val pool = keyTerms(source, 20).map(::capitalizeWord)
        val out = ArrayList<QuizQuestion>()
        for (card in cards) {
            if (out.size >= count) break
            val answer = card.back.trim()
            if (answer.length > 60 || pool.isEmpty()) continue
            val distractors = pool
                .filter { !it.equals(answer, ignoreCase = true) && it.length >= 4 }
                .take(12)
            if (distractors.size < 3) continue
            val chosen = distractors.shuffled(random).take(3)
            val options = (listOf(answer) + chosen).shuffled(random)
            val answerIndex = options.indexOf(answer)
            out.add(
                QuizQuestion(
                    question = card.front,
                    options = options,
                    answerIndex = answerIndex,
                    explanation = "The correct answer is \"$answer\" — it appears in your notes in this context."
                )
            )
        }
        if (out.isEmpty()) throw IllegalArgumentException(ERR_EMPTY_QUIZ)
        return out
    }

    fun overlapScore(queryTokens: List<String>, text: String): Double {
        if (queryTokens.isEmpty()) return 0.0
        val textTokens = tokens(text).toSet()
        if (textTokens.isEmpty()) return 0.0
        var score = 0.0
        for (qt in queryTokens) {
            when {
                qt in textTokens -> score += 1.0
                qt.length > 5 && textTokens.any { tt -> tt.length > 5 && tt.startsWith(qt.take(5)) } -> score += 0.5
            }
        }
        return score
    }

    fun localAsk(question: String, source: String): String {
        val pool = sentences(source)
        if (pool.isEmpty()) return MSG_ASK_EMPTY_SOURCE
        val qTokens = tokens(question)
        val hits = pool
            .map { s -> s to overlapScore(qTokens, s) }
            .filter { (_, score) -> score > 0.0 }
            .sortedByDescending { it.second }
            .take(4)
        if (hits.isEmpty()) return MSG_ASK_NO_HITS
        val bullets = hits.joinToString("\n") { (s, _) -> "- ${capitalizeWord(stripMd(s))}" }
        return "Here's what your notes say about that:\n\n$bullets\n\n$FOOTER_ASK"
    }

    fun allNotesChunks(
        query: String,
        notes: List<Pair<String, String>>,
        limit: Int = 6
    ): List<RetrievedChunk> {
        if (limit <= 0) return emptyList()
        val qTokens = tokens(query)
        if (qTokens.isEmpty()) return emptyList()
        val candidates = ArrayList<RetrievedChunk>()
        for ((noteId, sourceText) in notes) {
            val sents = sentences(sourceText)
            if (sents.isEmpty()) continue
            val windows = if (sents.size == 1) {
                listOf(sents[0])
            } else {
                (0 until sents.lastIndex).map { i -> "${sents[i]} ${sents[i + 1]}" }
            }
            for (chunk in windows) {
                if (chunk.length < 30) continue
                val score = overlapScore(qTokens, chunk)
                if (score <= 0.0) continue
                val words = tokens(chunk).toSet().size
                candidates.add(RetrievedChunk(noteId = noteId, text = chunk, score = score, words = words))
            }
        }
        val sorted = candidates.sortedByDescending { it.score }
        val perNote = HashMap<String, Int>()
        val result = ArrayList<RetrievedChunk>(limit)
        for (item in sorted) {
            if (result.size >= limit) break
            val used = perNote[item.noteId] ?: 0
            if (used >= 2) continue
            perNote[item.noteId] = used + 1
            result.add(item)
        }
        return result
    }

    fun localAskAllNotes(
        question: String,
        currentNoteSource: String?,
        notes: List<Pair<String, String>>,
        noteTitles: Map<String, String> = emptyMap()
    ): String {
        val qTokens = tokens(question)
        val hasCurrent = !currentNoteSource.isNullOrBlank() && sentences(currentNoteSource).isNotEmpty()
        val currentHits = if (hasCurrent && currentNoteSource != null) {
            sentences(currentNoteSource)
                .map { it to overlapScore(qTokens, it) }
                .filter { it.second > 0.0 }
                .sortedByDescending { it.second }
                .take(4)
                .map { it.first }
        } else {
            emptyList()
        }
        val retrieved = allNotesChunks(question, notes, limit = 6)
        if (retrieved.isEmpty() && currentHits.isEmpty()) {
            return if (hasCurrent) MSG_ASK_NO_HITS else MSG_ASK_ALL_EMPTY
        }

        val lines = ArrayList<String>()
        val seen = HashSet<String>()
        for (sent in currentHits) {
            val cleaned = stripMd(sent)
            val key = cleaned.lowercase().replace(WHITESPACE_REGEX, " ").trim()
            if (seen.add(key)) {
                lines.add("- From **Current note**: ${capitalizeWord(cleaned)}")
            }
        }
        for (chunk in retrieved) {
            val cleaned = stripMd(chunk.text)
            val key = cleaned.lowercase().replace(WHITESPACE_REGEX, " ").trim()
            val duplicatesCurrent = key in seen || seen.any { key.contains(it) }
            if (duplicatesCurrent) continue
            seen.add(key)
            val title = noteTitles[chunk.noteId]?.takeIf { it.isNotBlank() } ?: chunk.noteId
            lines.add("- From **$title**: $cleaned")
        }
        return "Here's what your notes say about that:\n\n${lines.joinToString("\n")}\n\n$FOOTER_ASK"
    }

    /** v3.6.11 G3: Extracts unique clickable note citations matching [question]. */
    fun retrieveNoteCitations(
        question: String,
        notes: List<Pair<String, String>>,
        noteTitles: Map<String, String> = emptyMap(),
        limit: Int = 4
    ): List<NoteCitation> {
        if (limit <= 0 || notes.isEmpty()) return emptyList()
        val chunks = allNotesChunks(question, notes, limit = limit * 2)
        val seenNoteIds = LinkedHashSet<String>()
        val citations = ArrayList<NoteCitation>(limit)
        for (chunk in chunks) {
            if (citations.size >= limit) break
            if (!seenNoteIds.add(chunk.noteId)) continue
            val title = noteTitles[chunk.noteId]?.takeIf { it.isNotBlank() } ?: chunk.noteId
            val snippet = stripMd(chunk.text).replace(WHITESPACE_REGEX, " ").trim().take(120)
            citations.add(NoteCitation(noteId = chunk.noteId, title = title, snippet = snippet))
        }
        return citations
    }

    fun newCard(
        deckId: String,
        subject: String,
        front: String,
        back: String,
        sourceTag: String = "Offline",
        sourceId: String? = null,
        nowMs: Long = System.currentTimeMillis()
    ): FlashcardItem = FlashcardItem(
        deckId = deckId,
        subject = subject,
        front = front,
        back = back,
        sourceTag = sourceTag,
        dueAtMs = nowMs,
        sourceId = sourceId,
        sourceType = "offline_engine"
    )

    internal fun capitalizeWord(text: String): String {
        if (text.isEmpty()) return text
        return text.replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase() else ch.toString() }
    }
}
