package app.omkar.lockedin.nativeui.ui.notebook

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.omkar.lockedin.nativeui.ai.local.LiteRtInferenceSession
import app.omkar.lockedin.nativeui.data.FlashcardItem
import app.omkar.lockedin.nativeui.data.RevisionDeckStore
import app.omkar.lockedin.nativeui.study.OfflineStudyEngine
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

@Immutable
data class StudyAidMcqItem(
    val id: String,
    val question: String,
    val options: List<String>,
    val answerIndex: Int,
    val explanation: String
)

@Immutable
data class StudyAidStreamChunk(
    val id: String,
    val text: String,
    val isDone: Boolean = false
)

@Immutable
data class StudyAidUiState(
    val isGenerating: Boolean = false,
    val isStreaming: Boolean = false,
    val sourceText: String = "",
    val mcqs: List<StudyAidMcqItem> = emptyList(),
    val streamChunks: List<StudyAidStreamChunk> = emptyList(),
    val usedLocalLlm: Boolean = false,
    val statusMessage: String = "",
    val error: String? = null
)

/**
 * Pure-JVM prompt builder and defensive JSON parser for local Gemma 4 E2B study aids.
 * Zero network calls, zero Android framework dependencies.
 */
object StudyAidPromptBuilder {

    const val FLASHCARD_SYSTEM_PROMPT =
        "You are a concise JEE/NEET tutor running locally on-device. " +
            "Output ONLY valid JSON matching the exact schema with no markdown fences or extra prose."

    const val FLASHCARD_JSON_SCHEMA =
        """{"items":[{"question":"string","options":["string","string","string","string"],"answerIndex":0,"explanation":"string"}]}"""

    const val DOUBT_SYSTEM_PROMPT =
        "You are a concise JEE/NEET doubt solver running locally on-device. " +
            "Answer strictly as valid JSON matching the schema."

    const val DOUBT_JSON_SCHEMA =
        """{"answer":"string"}"""

    private const val MAX_SOURCE_CHARS = 1800

    fun buildFlashcardPrompt(selectedText: String, count: Int = 3): String {
        val safeCount = count.coerceIn(3, 5)
        val clipped = selectedText.trim().take(MAX_SOURCE_CHARS)
        return "Output exactly $safeCount JEE/NEET MCQs in JSON format from these notes. " +
            "Each item must have 4 short options, integer answerIndex (0-3), and a 1-sentence explanation.\n\n" +
            "NOTES:\n$clipped"
    }

    fun buildDoubtPrompt(selectedText: String, question: String): String {
        val clipped = selectedText.trim().take(MAX_SOURCE_CHARS)
        val q = question.trim().ifBlank { "Explain this concept step by step for JEE/NEET revision." }
        return "NOTES:\n$clipped\n\nQUESTION:\n$q"
    }

    fun parseMcqJson(rawJson: String): List<StudyAidMcqItem> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return emptyList()
        return runCatching {
            val root = JSONObject(trimmed)
            val arr = root.optJSONArray("items") ?: return@runCatching emptyList()
            val out = ArrayList<StudyAidMcqItem>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val question = obj.optString("question").trim()
                val optionsArr = obj.optJSONArray("options") ?: continue
                val options = ArrayList<String>(optionsArr.length())
                for (j in 0 until optionsArr.length()) {
                    val opt = optionsArr.optString(j).trim()
                    if (opt.isNotEmpty()) options.add(opt)
                }
                val answerIndex = obj.optInt("answerIndex", -1)
                if (question.isEmpty() || options.size < 2 || answerIndex !in options.indices) continue
                val explanation = obj.optString("explanation").trim()
                    .ifBlank { "Correct answer: ${options[answerIndex]}" }
                val stableId = "mcq_${i}_${question.hashCode().toUInt().toString(16)}"
                out.add(
                    StudyAidMcqItem(
                        id = stableId,
                        question = question,
                        options = options,
                        answerIndex = answerIndex,
                        explanation = explanation
                    )
                )
            }
            out
        }.getOrDefault(emptyList())
    }

    fun parseDoubtAnswerJson(rawJson: String): String = runCatching {
        JSONObject(rawJson.trim()).optString("answer").trim()
    }.getOrDefault("")

    /**
     * Splits an explanation into stable, UI-friendly chunks so a 60Hz `LazyColumn`
     * renders progressively with minimal recomposition churn.
     */
    fun splitForStreaming(fullText: String, targetChunkChars: Int = 72): List<StudyAidStreamChunk> {
        val clean = fullText.trim()
        if (clean.isEmpty()) return emptyList()
        val lines = clean.split(Regex("""\n+""")).map { it.trim() }.filter { it.isNotEmpty() }
        val pieces = ArrayList<String>()
        for (line in lines) {
            if (line.length <= targetChunkChars) {
                pieces.add(line)
            } else {
                val words = line.split(Regex("""\s+"""))
                val buf = StringBuilder()
                for (w in words) {
                    if (buf.isNotEmpty() && buf.length + 1 + w.length > targetChunkChars) {
                        pieces.add(buf.toString())
                        buf.setLength(0)
                    }
                    if (buf.isNotEmpty()) buf.append(' ')
                    buf.append(w)
                }
                if (buf.isNotEmpty()) pieces.add(buf.toString())
            }
        }
        return pieces.mapIndexed { idx, chunk ->
            StudyAidStreamChunk(
                id = "stream_chunk_$idx",
                text = chunk,
                isDone = idx == pieces.lastIndex
            )
        }
    }
}

/**
 * Local-first notebook Study Aid controller.
 * All AI inference and fallback generation strictly execute on [inferenceDispatcher]
 * (`Dispatchers.Default`); persistence strictly runs on [ioDispatcher] (`Dispatchers.IO`).
 */
class StudyAidViewModel(
    private val inferenceDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val inferenceSession: LiteRtInferenceSession? = null,
    private val externalScope: CoroutineScope? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(StudyAidUiState())
    val uiState: StateFlow<StudyAidUiState> = _uiState.asStateFlow()

    private var activeJob: Job? = null

    private fun launchScope(): CoroutineScope = externalScope ?: viewModelScope

    fun generateFlashcards(selectedText: String, count: Int = 3): Job {
        activeJob?.cancel()
        val trimmed = selectedText.trim()
        val safeCount = count.coerceIn(3, 5)
        val job = launchScope().launch(inferenceDispatcher) {
            if (trimmed.isEmpty()) {
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        isStreaming = false,
                        error = OfflineStudyEngine.ERR_EMPTY_CARDS,
                        mcqs = emptyList()
                    )
                }
                return@launch
            }
            _uiState.update {
                it.copy(
                    isGenerating = true,
                    isStreaming = false,
                    sourceText = trimmed,
                    mcqs = emptyList(),
                    error = null,
                    statusMessage = "Generating local study aids…"
                )
            }

            var usedLlm = false
            var parsed: List<StudyAidMcqItem> = emptyList()

            if (inferenceSession != null) {
                val result = runCatching {
                    inferenceSession.classifyStructuredJson(
                        baseSystemPrompt = StudyAidPromptBuilder.FLASHCARD_SYSTEM_PROMPT,
                        jsonSchema = StudyAidPromptBuilder.FLASHCARD_JSON_SCHEMA,
                        userPrompt = StudyAidPromptBuilder.buildFlashcardPrompt(trimmed, safeCount),
                        temperature = LiteRtInferenceSession.DEFAULT_TEMPERATURE,
                        maxOutputTokens = LiteRtInferenceSession.MAX_OUTPUT_TOKENS
                    )
                }.getOrNull()
                if (result != null && result.ok && !result.json.isNullOrBlank()) {
                    parsed = StudyAidPromptBuilder.parseMcqJson(result.json)
                    usedLlm = parsed.isNotEmpty()
                }
            }

            if (parsed.isEmpty()) {
                parsed = buildOfflineFallbackMcqs(trimmed, safeCount)
            }

            if (parsed.isEmpty()) {
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        usedLocalLlm = false,
                        mcqs = emptyList(),
                        statusMessage = "",
                        error = OfflineStudyEngine.ERR_EMPTY_CARDS
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        usedLocalLlm = usedLlm,
                        mcqs = parsed,
                        error = null,
                        statusMessage = if (usedLlm) {
                            "Generated locally with Gemma 4 E2B"
                        } else {
                            "Generated offline from selected notes"
                        }
                    )
                }
            }
        }
        activeJob = job
        return job
    }

    fun askAi(selectedText: String, question: String = "", streamDelayMs: Long = 16L): Job {
        activeJob?.cancel()
        val trimmed = selectedText.trim()
        val trimmedQuestion = question.trim()
        val job = launchScope().launch(inferenceDispatcher) {
            if (trimmed.isEmpty()) {
                _uiState.update {
                    it.copy(
                        isStreaming = false,
                        isGenerating = false,
                        streamChunks = emptyList(),
                        error = OfflineStudyEngine.MSG_ASK_EMPTY_SOURCE
                    )
                }
                return@launch
            }
            _uiState.update {
                it.copy(
                    isGenerating = false,
                    isStreaming = true,
                    sourceText = trimmed,
                    streamChunks = emptyList(),
                    error = null,
                    statusMessage = "Thinking locally…"
                )
            }

            var usedLlm = false
            var answerText = ""

            if (inferenceSession != null) {
                val result = runCatching {
                    inferenceSession.classifyStructuredJson(
                        baseSystemPrompt = StudyAidPromptBuilder.DOUBT_SYSTEM_PROMPT,
                        jsonSchema = StudyAidPromptBuilder.DOUBT_JSON_SCHEMA,
                        userPrompt = StudyAidPromptBuilder.buildDoubtPrompt(trimmed, trimmedQuestion),
                        temperature = LiteRtInferenceSession.DEFAULT_TEMPERATURE,
                        maxOutputTokens = LiteRtInferenceSession.MAX_OUTPUT_TOKENS
                    )
                }.getOrNull()
                if (result != null && result.ok && !result.json.isNullOrBlank()) {
                    answerText = StudyAidPromptBuilder.parseDoubtAnswerJson(result.json)
                    usedLlm = answerText.isNotBlank()
                }
            }

            if (answerText.isBlank()) {
                answerText = OfflineStudyEngine.localAsk(
                    question = trimmedQuestion.ifBlank { trimmed.take(120) },
                    source = trimmed
                )
            }

            val chunks = StudyAidPromptBuilder.splitForStreaming(answerText)
            val emitted = ArrayList<StudyAidStreamChunk>(chunks.size)
            for ((idx, chunk) in chunks.withIndex()) {
                emitted.add(chunk)
                val snapshot = emitted.toList()
                val done = idx == chunks.lastIndex
                _uiState.update {
                    it.copy(
                        streamChunks = snapshot,
                        isStreaming = !done,
                        usedLocalLlm = usedLlm,
                        statusMessage = if (done) {
                            if (usedLlm) "Answered locally with Gemma 4 E2B" else "Answered offline from selection"
                        } else {
                            "Streaming local response…"
                        }
                    )
                }
                if (!done && streamDelayMs > 0L) delay(streamDelayMs)
            }
            if (chunks.isEmpty()) {
                _uiState.update { it.copy(isStreaming = false, error = OfflineStudyEngine.MSG_ASK_NO_HITS) }
            }
        }
        activeJob = job
        return job
    }

    fun saveMcqAsFlashcard(
        context: Context,
        deckId: String,
        deckTitle: String,
        subject: String,
        item: StudyAidMcqItem,
        onResult: (Boolean) -> Unit = {}
    ): Job = launchScope().launch(ioDispatcher) {
        val correctAnswer = item.options.getOrNull(item.answerIndex).orEmpty()
        val card = FlashcardItem(
            deckId = deckId,
            subject = subject.ifBlank { "General" },
            front = item.question,
            back = buildString {
                append(correctAnswer)
                if (item.explanation.isNotBlank()) {
                    append("\n\n")
                    append(item.explanation)
                }
            },
            sourceTag = "Local AI • MCQ",
            dueAtMs = System.currentTimeMillis(),
            sourceId = item.id,
            sourceType = "local_study_aid"
        )
        val added = runCatching {
            RevisionDeckStore.addAutoCard(
                context = context,
                deckId = deckId,
                card = card,
                deckTitle = deckTitle
            )
        }.getOrDefault(false)
        withContext(Dispatchers.Main) {
            onResult(added)
        }
    }

    fun clear() {
        activeJob?.cancel()
        activeJob = null
        _uiState.value = StudyAidUiState()
    }

    override fun onCleared() {
        activeJob?.cancel()
        super.onCleared()
    }

    private fun buildOfflineFallbackMcqs(source: String, count: Int): List<StudyAidMcqItem> {
        val quiz = runCatching { OfflineStudyEngine.localQuiz(source, count = count) }.getOrDefault(emptyList())
        if (quiz.isNotEmpty()) {
            return quiz.mapIndexed { idx, q ->
                StudyAidMcqItem(
                    id = "offline_mcq_${idx}_${q.question.hashCode().toUInt().toString(16)}",
                    question = q.question,
                    options = q.options,
                    answerIndex = q.answerIndex.coerceIn(0, (q.options.size - 1).coerceAtLeast(0)),
                    explanation = q.explanation
                )
            }
        }
        val cards = runCatching { OfflineStudyEngine.localCards(source, count = count) }.getOrDefault(emptyList())
        return cards.mapIndexed { idx, c ->
            StudyAidMcqItem(
                id = "offline_card_${idx}_${c.front.hashCode().toUInt().toString(16)}",
                question = c.front,
                options = listOf(c.back, "Check notes to verify"),
                answerIndex = 0,
                explanation = c.back
            )
        }
    }
}
