package app.omkar.lockedin.nativeui.ocr

import app.omkar.lockedin.nativeui.data.FlaggedMistakeEntry
import app.omkar.lockedin.nativeui.data.PyqBankLogic
import app.omkar.lockedin.nativeui.data.PyqQuestion
import java.util.Locale
import kotlin.math.min

enum class DocumentImportPurpose(val label: String) {
    PYQ_BANK("PYQ Auto-Importer"),
    STUDENT_REFERENCE("Student Reference")
}

data class CropRect(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f
) {
    fun normalized(): CropRect {
        val l = left.coerceIn(0f, 0.9f)
        val t = top.coerceIn(0f, 0.9f)
        val r = right.coerceIn(l + 0.05f, 1f)
        val b = bottom.coerceIn(t + 0.05f, 1f)
        return CropRect(l, t, r, b)
    }

    val isFullFrame: Boolean
        get() = left <= 0.001f && top <= 0.001f && right >= 0.999f && bottom >= 0.999f
}

data class PdfPagePlan(
    val rawPageCount: Int,
    val cappedPages: Int,
    val isTruncated: Boolean
)

data class PdfRenderProgress(
    val currentPage: Int,
    val totalRawPages: Int,
    val cappedPages: Int,
    val isTruncated: Boolean
) {
    val progressFraction: Float
        get() = if (cappedPages <= 0) 0f else (currentPage.toFloat() / cappedPages.toFloat()).coerceIn(0f, 1f)
}

data class DuplicateMatch(
    val sourceLabel: String,
    val matchedId: String,
    val similarity: Float
)

data class ExtractedQuestionDraft(
    val id: String,
    val q: String,
    val opts: List<String>,
    val ansIndex: Int?,
    val subject: String,
    val chapter: String,
    val exam: String,
    val difficulty: String,
    val solution: String,
    val trap: String,
    val isAccepted: Boolean = true,
    val duplicateMatch: DuplicateMatch? = null
) {
    val isAnswerConfirmed: Boolean get() = ansIndex != null && ansIndex in 0..3
    val hasFourOptions: Boolean get() = opts.size == 4 && opts.all { it.isNotBlank() }
    val ansLetter: String get() = when (ansIndex) {
        0 -> "A"
        1 -> "B"
        2 -> "C"
        3 -> "D"
        else -> "Unconfirmed"
    }
}

sealed class ExtractionParseResult {
    data class Success(
        val questions: List<ExtractedQuestionDraft>,
        val warnings: List<String> = emptyList()
    ) : ExtractionParseResult()

    data class Failure(val reason: String) : ExtractionParseResult()
}

data class PendingExtractionItem(
    val id: String,
    val createdAtMs: Long,
    val purpose: DocumentImportPurpose,
    val sourceLabel: String,
    val rawOcrText: String,
    val subjectHint: String,
    val photoPath: String? = null
)

/**
 * Pure-JVM document OCR normalization, Gemini structured JSON validation,
 * PDF page-cap planning, duplicate detection, and review-state helpers.
 */
object DocumentImportLogic {

    const val MAX_PDF_PAGES = 10
    const val MAX_IMAGE_DIMENSION_PX = 1600
    private const val DUPLICATE_JACCARD_THRESHOLD = 0.78f

    fun computePdfPagePlan(rawPageCount: Int, maxPages: Int = MAX_PDF_PAGES): PdfPagePlan {
        val safeRaw = rawPageCount.coerceAtLeast(0)
        val safeCap = maxPages.coerceAtLeast(1)
        val capped = min(safeRaw, safeCap)
        return PdfPagePlan(
            rawPageCount = safeRaw,
            cappedPages = capped,
            isTruncated = safeRaw > safeCap
        )
    }

    fun normalizeOcrText(raw: String): String {
        if (raw.isBlank()) return ""
        val unified = raw
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .replace('\u00A0', ' ')
            .replace("\u200B", "")
            .replace("\uFEFF", "")
            .replace('\u2018', '\'')
            .replace('\u2019', '\'')
            .replace('\u201C', '"')
            .replace('\u201D', '"')

        // Rejoin hyphenated line wraps like "accelera-\ntion" -> "acceleration"
        val dehyphenated = Regex("([A-Za-z])-\\s*\\n\\s*([A-Za-z])").replace(unified) { m ->
            "${m.groupValues[1]}${m.groupValues[2]}"
        }

        val cleanedLines = dehyphenated.split('\n').map { line ->
            line.replace(Regex("[ \\t]+"), " ").trim()
        }

        val sb = StringBuilder()
        var pendingBlank = false
        for (line in cleanedLines) {
            if (line.isEmpty()) {
                if (sb.isNotEmpty()) pendingBlank = true
            } else {
                if (sb.isNotEmpty()) {
                    sb.append('\n')
                    if (pendingBlank) sb.append('\n')
                }
                pendingBlank = false
                sb.append(line)
            }
        }
        return sb.toString().trim()
    }

    /**
     * Strictly parses A/B/C/D or integer 0..3.
     * Any other value (E, 4, -1, blank, "None", etc.) returns null (unconfirmed).
     */
    fun parseAnswerIndex(raw: Any?): Int? {
        if (raw == null) return null
        return when (raw) {
            is Number -> {
                val i = raw.toInt()
                if (i.toDouble() == raw.toDouble() && i in 0..3) i else null
            }
            is String -> {
                when (raw.trim().uppercase(Locale.ROOT)) {
                    "A" -> 0
                    "B" -> 1
                    "C" -> 2
                    "D" -> 3
                    "0" -> 0
                    "1" -> 1
                    "2" -> 2
                    "3" -> 3
                    else -> null
                }
            }
            else -> null
        }
    }

    fun stripJsonCodeFences(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("```")) return trimmed
        val firstNewline = trimmed.indexOf('\n')
        val withoutStart = if (firstNewline >= 0) trimmed.substring(firstNewline + 1) else trimmed.removePrefix("```")
        return withoutStart.removeSuffix("```").trim()
    }

    fun parseExtractedQuestionsJson(
        rawJson: String,
        defaultSubject: String = "General",
        defaultExam: String = "JEE Main",
        idPrefix: String = "draft"
    ): ExtractionParseResult {
        val cleaned = stripJsonCodeFences(rawJson)
        if (cleaned.isBlank()) {
            return ExtractionParseResult.Failure("Empty extraction response.")
        }

        val parsedRoot = try {
            PureJson.parse(cleaned)
        } catch (e: Exception) {
            return ExtractionParseResult.Failure("Malformed JSON: ${e.message ?: "parse error"}")
        }

        val itemsList: List<Any?> = when (parsedRoot) {
            is List<*> -> parsedRoot
            is Map<*, *> -> {
                val qArr = parsedRoot["questions"] ?: parsedRoot["items"]
                (qArr as? List<*>) ?: return ExtractionParseResult.Failure("JSON object missing 'questions' array.")
            }
            else -> return ExtractionParseResult.Failure("Response is not valid JSON.")
        }

        val drafts = ArrayList<ExtractedQuestionDraft>(itemsList.size)
        val warnings = mutableListOf<String>()

        for (i in itemsList.indices) {
            @Suppress("UNCHECKED_CAST")
            val obj = itemsList[i] as? Map<String, Any?>
            if (obj == null) {
                warnings.add("Skipped non-object item at index $i")
                continue
            }
            val qText = ((obj["q"] ?: obj["question"])?.toString() ?: "").trim()
            if (qText.isBlank()) {
                warnings.add("Skipped item $i with blank question text")
                continue
            }

            val optsRaw = (obj["opts"] ?: obj["options"]) as? List<*>
            val parsedOpts = optsRaw
                ?.take(4)
                ?.mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotBlank() } }
                ?: emptyList()
            if (parsedOpts.size < 4) {
                warnings.add("Question ${i + 1} has ${parsedOpts.size}/4 options extracted.")
            }

            val rawAns: Any? = obj["ans"] ?: obj["answer"] ?: obj["correct_option"]
            val ansIdx = parseAnswerIndex(rawAns)
            if (ansIdx == null) {
                warnings.add("Question ${i + 1} answer is unconfirmed.")
            }

            val rawChapter = (obj["chapter"]?.toString() ?: "").trim()
            val rawSubject = (obj["subject"]?.toString() ?: "").trim()
            val resolvedSubject = rawSubject.ifBlank {
                val inferred = PyqBankLogic.inferSubject(rawChapter)
                if (inferred != "General") inferred else defaultSubject.ifBlank { "General" }
            }
            val rawExam = (obj["exam"]?.toString() ?: "").trim().ifBlank { defaultExam }
            val rawDiff = (obj["difficulty"]?.toString() ?: "").trim().lowercase(Locale.ROOT)
                .takeIf { it in setOf("easy", "medium", "hard") } ?: "medium"
            val solution = (obj["solution"]?.toString() ?: "").trim()
            val trap = (obj["trap"]?.toString() ?: "").trim()

            drafts.add(
                ExtractedQuestionDraft(
                    id = "${idPrefix}_${i + 1}",
                    q = qText,
                    opts = parsedOpts,
                    ansIndex = ansIdx,
                    subject = resolvedSubject,
                    chapter = rawChapter.ifBlank { "General" },
                    exam = rawExam,
                    difficulty = rawDiff,
                    solution = solution,
                    trap = trap,
                    isAccepted = true
                )
            )
        }

        if (drafts.isEmpty()) {
            return ExtractionParseResult.Failure("No valid questions found in extracted output.")
        }
        return ExtractionParseResult.Success(drafts, warnings)
    }

    fun normalizeForDuplicateCheck(text: String): String =
        text.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    fun tokenJaccardSimilarity(aNormalized: String, bNormalized: String): Float {
        if (aNormalized.isBlank() || bNormalized.isBlank()) return 0f
        if (aNormalized == bNormalized) return 1f
        val tokensA = aNormalized.split(' ').filter { it.length >= 2 }.toSet()
        val tokensB = bNormalized.split(' ').filter { it.length >= 2 }.toSet()
        if (tokensA.isEmpty() || tokensB.isEmpty()) return 0f
        val intersection = tokensA.intersect(tokensB).size
        val union = tokensA.union(tokensB).size
        return if (union == 0) 0f else intersection.toFloat() / union.toFloat()
    }

    fun detectDuplicates(
        drafts: List<ExtractedQuestionDraft>,
        existingPyqs: List<PyqQuestion>,
        existingMistakes: List<FlaggedMistakeEntry>
    ): List<ExtractedQuestionDraft> {
        val pyqIndex = existingPyqs.map { it to normalizeForDuplicateCheck(it.q) }
            .filter { it.second.isNotBlank() }
        val mistakeIndex = existingMistakes.map {
            val cleanNote = it.note.substringAfter("] ", it.note)
            it to normalizeForDuplicateCheck(cleanNote)
        }.filter { it.second.isNotBlank() }

        return drafts.map { draft ->
            val normDraft = normalizeForDuplicateCheck(draft.q)
            if (normDraft.length < 10) return@map draft

            var bestMatch: DuplicateMatch? = null

            for ((pyq, normPyq) in pyqIndex) {
                val sim = tokenJaccardSimilarity(normDraft, normPyq)
                if (normDraft == normPyq || sim >= DUPLICATE_JACCARD_THRESHOLD) {
                    if (bestMatch == null || sim > bestMatch.similarity) {
                        bestMatch = DuplicateMatch("PYQ Bank", pyq.id, sim)
                    }
                }
            }

            for ((mistake, normMistake) in mistakeIndex) {
                val sim = tokenJaccardSimilarity(normDraft, normMistake)
                if (normDraft == normMistake || normMistake.contains(normDraft) || sim >= DUPLICATE_JACCARD_THRESHOLD) {
                    val effectiveSim = if (normMistake.contains(normDraft)) 0.9f else sim
                    if (bestMatch == null || effectiveSim > bestMatch.similarity) {
                        bestMatch = DuplicateMatch("Mistake Log", mistake.key, effectiveSim)
                    }
                }
            }

            if (bestMatch != null) {
                draft.copy(duplicateMatch = bestMatch, isAccepted = false)
            } else {
                draft.copy(duplicateMatch = null)
            }
        }
    }

    fun toggleAccept(drafts: List<ExtractedQuestionDraft>, id: String): List<ExtractedQuestionDraft> =
        drafts.map { if (it.id == id) it.copy(isAccepted = !it.isAccepted) else it }

    fun acceptAllNonDuplicates(drafts: List<ExtractedQuestionDraft>): List<ExtractedQuestionDraft> =
        drafts.map { it.copy(isAccepted = it.duplicateMatch == null) }

    fun rejectAll(drafts: List<ExtractedQuestionDraft>): List<ExtractedQuestionDraft> =
        drafts.map { it.copy(isAccepted = false) }

    fun updateDraft(
        drafts: List<ExtractedQuestionDraft>,
        id: String,
        transform: (ExtractedQuestionDraft) -> ExtractedQuestionDraft
    ): List<ExtractedQuestionDraft> =
        drafts.map { if (it.id == id) transform(it) else it }

    fun acceptedDrafts(drafts: List<ExtractedQuestionDraft>): List<ExtractedQuestionDraft> =
        drafts.filter { it.isAccepted }

    fun validateForPyqCommit(draft: ExtractedQuestionDraft): String? {
        if (draft.q.trim().length < 8) return "Question text is too short."
        if (!draft.hasFourOptions) return "All 4 options (A-D) are required before committing to PYQ Bank."
        if (!draft.isAnswerConfirmed) return "Select a confirmed answer (A-D) before committing to PYQ Bank."
        return null
    }

    fun toPyqQuestion(
        draft: ExtractedQuestionDraft,
        uniqueId: String = "imported_${System.currentTimeMillis()}_${draft.id}"
    ): PyqQuestion? {
        if (validateForPyqCommit(draft) != null) return null
        return PyqBankLogic.normalizeQuestion(
            id = uniqueId,
            subject = draft.subject,
            chapter = draft.chapter,
            exam = draft.exam,
            difficulty = draft.difficulty,
            q = draft.q,
            opts = draft.opts.take(4),
            ans = draft.ansIndex ?: return null,
            solution = draft.solution,
            trap = draft.trap,
            tags = listOf("ocr-imported"),
            source = "imported"
        )
    }

    fun toMistakeNote(draft: ExtractedQuestionDraft): String {
        val ansPart = draft.ansIndex?.let { idx ->
            val optText = draft.opts.getOrNull(idx).orEmpty()
            if (optText.isNotBlank()) "Ans (${draft.ansLetter}): $optText" else "Ans: ${draft.ansLetter}"
        } ?: "Ans: Unconfirmed"
        val cleanQ = draft.q.replace('\n', ' ').trim().take(70)
        return "$cleanQ -> $ansPart".take(110)
    }

    fun serializePendingItems(items: List<PendingExtractionItem>): String {
        val sb = StringBuilder("[")
        items.forEachIndexed { idx, item ->
            if (idx > 0) sb.append(',')
            sb.append('{')
            sb.append("\"id\":").append(PureJson.quote(item.id)).append(',')
            sb.append("\"createdAtMs\":").append(item.createdAtMs).append(',')
            sb.append("\"purpose\":").append(PureJson.quote(item.purpose.name)).append(',')
            sb.append("\"sourceLabel\":").append(PureJson.quote(item.sourceLabel)).append(',')
            sb.append("\"rawOcrText\":").append(PureJson.quote(item.rawOcrText)).append(',')
            sb.append("\"subjectHint\":").append(PureJson.quote(item.subjectHint))
            if (!item.photoPath.isNullOrBlank()) {
                sb.append(",\"photoPath\":").append(PureJson.quote(item.photoPath))
            }
            sb.append('}')
        }
        sb.append(']')
        return sb.toString()
    }

    fun parsePendingItems(rawJson: String?): List<PendingExtractionItem> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = PureJson.parse(rawJson) as? List<*> ?: return emptyList()
            arr.mapNotNull { rawObj ->
                @Suppress("UNCHECKED_CAST")
                val obj = rawObj as? Map<String, Any?> ?: return@mapNotNull null
                val id = (obj["id"]?.toString() ?: "").trim()
                val text = (obj["rawOcrText"]?.toString() ?: "").trim()
                if (id.isBlank() || text.isBlank()) return@mapNotNull null
                val purpose = runCatching {
                    DocumentImportPurpose.valueOf((obj["purpose"]?.toString() ?: DocumentImportPurpose.STUDENT_REFERENCE.name))
                }.getOrDefault(DocumentImportPurpose.STUDENT_REFERENCE)
                val createdAtMs = (obj["createdAtMs"] as? Number)?.toLong() ?: 0L
                PendingExtractionItem(
                    id = id,
                    createdAtMs = createdAtMs,
                    purpose = purpose,
                    sourceLabel = (obj["sourceLabel"]?.toString() ?: "Document").ifBlank { "Document" },
                    rawOcrText = text,
                    subjectHint = (obj["subjectHint"]?.toString() ?: "General").ifBlank { "General" },
                    photoPath = obj["photoPath"]?.toString()?.takeIf { it.isNotBlank() }
                )
            }
        }.getOrDefault(emptyList())
    }
}

/**
 * Dependency-free pure-JVM JSON parser and string escaper so unit tests run
 * without Android `org.json` stubs.
 */
private object PureJson {
    fun quote(s: String): String {
        val sb = StringBuilder(s.length + 4).append('"')
        for (ch in s) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                else -> if (ch < ' ') {
                    sb.append(String.format(Locale.US, "\\u%04x", ch.code))
                } else {
                    sb.append(ch)
                }
            }
        }
        return sb.append('"').toString()
    }

    fun parse(input: String): Any? {
        val p = Parser(input)
        val value = p.readValue()
        p.skipWs()
        if (p.pos != input.length) error("Trailing characters at ${p.pos}")
        return value
    }

    private class Parser(private val s: String) {
        var pos = 0

        fun skipWs() {
            while (pos < s.length && s[pos].isWhitespace()) pos++
        }

        fun readValue(): Any? {
            skipWs()
            if (pos >= s.length) error("Unexpected EOF")
            return when (s[pos]) {
                '{' -> readObject()
                '[' -> readArray()
                '"' -> readString()
                't' -> { expect("true"); true }
                'f' -> { expect("false"); false }
                'n' -> { expect("null"); null }
                '-', in '0'..'9' -> readNumber()
                else -> error("Unexpected char '${s[pos]}' at $pos")
            }
        }

        private fun expect(lit: String) {
            if (!s.startsWith(lit, pos)) error("Expected '$lit' at $pos")
            pos += lit.length
        }

        private fun readObject(): Map<String, Any?> {
            pos++ // '{'
            val map = LinkedHashMap<String, Any?>()
            skipWs()
            if (pos < s.length && s[pos] == '}') {
                pos++
                return map
            }
            while (true) {
                skipWs()
                if (pos >= s.length || s[pos] != '"') error("Expected string key at $pos")
                val key = readString()
                skipWs()
                if (pos >= s.length || s[pos] != ':') error("Expected ':' at $pos")
                pos++
                map[key] = readValue()
                skipWs()
                if (pos >= s.length) error("Unterminated object")
                when (s[pos]) {
                    ',' -> pos++
                    '}' -> { pos++; return map }
                    else -> error("Expected ',' or '}' at $pos")
                }
            }
        }

        private fun readArray(): List<Any?> {
            pos++ // '['
            val list = ArrayList<Any?>()
            skipWs()
            if (pos < s.length && s[pos] == ']') {
                pos++
                return list
            }
            while (true) {
                list.add(readValue())
                skipWs()
                if (pos >= s.length) error("Unterminated array")
                when (s[pos]) {
                    ',' -> pos++
                    ']' -> { pos++; return list }
                    else -> error("Expected ',' or ']' at $pos")
                }
            }
        }

        private fun readString(): String {
            pos++ // '"'
            val sb = StringBuilder()
            while (pos < s.length) {
                val ch = s[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= s.length) error("Unterminated escape")
                        when (val esc = s[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > s.length) error("Invalid unicode escape")
                                sb.append(s.substring(pos, pos + 4).toInt(16).toChar())
                                pos += 4
                            }
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            error("Unterminated string")
        }

        private fun readNumber(): Number {
            val start = pos
            if (s[pos] == '-') pos++
            var isFloat = false
            while (pos < s.length && s[pos].isDigit()) pos++
            if (pos < s.length && s[pos] == '.') {
                isFloat = true
                pos++
                while (pos < s.length && s[pos].isDigit()) pos++
            }
            if (pos < s.length && (s[pos] == 'e' || s[pos] == 'E')) {
                isFloat = true
                pos++
                if (pos < s.length && (s[pos] == '+' || s[pos] == '-')) pos++
                while (pos < s.length && s[pos].isDigit()) pos++
            }
            val raw = s.substring(start, pos)
            return if (isFloat) raw.toDouble() else (raw.toLongOrNull() ?: raw.toDouble())
        }
    }
}
