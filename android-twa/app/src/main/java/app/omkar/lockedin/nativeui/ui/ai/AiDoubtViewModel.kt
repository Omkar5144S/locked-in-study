package app.omkar.lockedin.nativeui.ui.ai

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.omkar.lockedin.nativeui.ai.AiProvider
import app.omkar.lockedin.nativeui.ai.AiRestClient
import app.omkar.lockedin.nativeui.ai.ByokConfig
import app.omkar.lockedin.nativeui.ai.ByokVault
import app.omkar.lockedin.nativeui.ai.TutorMode
import app.omkar.lockedin.nativeui.data.AcademicStreams
import app.omkar.lockedin.nativeui.data.EconomyAndPetStore
import app.omkar.lockedin.nativeui.data.FlashcardItem
import app.omkar.lockedin.nativeui.data.RevisionDeck
import app.omkar.lockedin.nativeui.data.RevisionDeckStore
import app.omkar.lockedin.nativeui.ui.home.FocusViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class DoubtHistoryEntry(
    val id: String,
    val timestampMs: Long,
    val streamName: String,
    val subject: String,
    val mode: TutorMode,
    val question: String,
    val answer: String,
    val providerName: String,
    val modelName: String
)

data class AiDoubtUiState(
    val streamId: String = "",
    val streamName: String = "Science (JEE / NEET)",
    val subjects: List<String> = emptyList(),
    val selectedSubject: String = "Physics",
    val selectedMode: TutorMode = TutorMode.STEP_BY_STEP,
    val questionInput: String = "",
    val isLoading: Boolean = false,
    val activeEntry: DoubtHistoryEntry? = null,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
    val history: List<DoubtHistoryEntry> = emptyList(),
    val byokConfig: ByokConfig = ByokConfig()
)

class AiDoubtViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        private const val HISTORY_PREFS = "lockedin_ai_history_v1"
        private const val KEY_ENTRIES = "entries_json"
        private const val KEY_RESPONSE_CACHE = "response_cache_lru_json"
        private const val MAX_HISTORY = 40
        private const val MAX_CACHE_ENTRIES = 25
    }

    private val appContext = application.applicationContext
    private val focusPrefs = appContext.getSharedPreferences(FocusViewModel.PREFS_NAME, Context.MODE_PRIVATE)
    private val historyPrefs = appContext.getSharedPreferences(HISTORY_PREFS, Context.MODE_PRIVATE)

    private val _uiState = MutableStateFlow(loadInitialState())
    val uiState: StateFlow<AiDoubtUiState> = _uiState.asStateFlow()
    private var activeJob: Job? = null

    private fun loadInitialState(): AiDoubtUiState {
        val stream = AcademicStreams.getSelectedStream(focusPrefs)
        val config = ByokVault.getConfig(appContext)
        val history = loadHistory()
        return AiDoubtUiState(
            streamId = stream.id,
            streamName = stream.displayName,
            subjects = stream.subjects,
            selectedSubject = stream.subjects.firstOrNull() ?: "General",
            byokConfig = config,
            history = history,
            activeEntry = history.firstOrNull()
        )
    }

    fun refreshConfigAndStream() {
        val stream = AcademicStreams.getSelectedStream(focusPrefs)
        val config = ByokVault.getConfig(appContext)
        _uiState.update { state ->
            val subjectStillValid = stream.subjects.contains(state.selectedSubject)
            state.copy(
                streamId = stream.id,
                streamName = stream.displayName,
                subjects = stream.subjects,
                selectedSubject = if (subjectStillValid) state.selectedSubject else (stream.subjects.firstOrNull() ?: "General"),
                byokConfig = config
            )
        }
    }

    fun prefillFromFocusCheckIn(subject: String, distractingApp: String) {
        val app = distractingApp.trim().ifBlank { "another app" }.take(64)
        _uiState.update { state ->
            val chosenSubject = subject.trim().ifBlank { state.selectedSubject }
            state.copy(
                selectedSubject = chosenSubject,
                questionInput = "I opened $app during my $chosenSubject focus session. Help me work through this doubt: ",
                activeEntry = null,
                errorMessage = null
            )
        }
    }

    /**
     * v2.0.7 Split Study: prefill the doubt box with the playing lecture and
     * the current timestamp, so the student only adds the actual question.
     * Uses the existing AI client/state only — no new provider.
     */
    fun prefillFromVideo(videoTitle: String, channelName: String, positionSeconds: Float) {
        val title = videoTitle.trim().take(120).ifBlank { "this lecture" }
        val channel = channelName.trim().take(60)
        val stamp = TheaterLayoutLogic.formatTimestamp(positionSeconds)
        val prompt = if (channel.isBlank()) {
            "I'm watching \"$title\" at $stamp. My doubt: "
        } else {
            "I'm watching \"$title\" by $channel at $stamp. My doubt: "
        }
        _uiState.update { state ->
            state.copy(
                questionInput = prompt,
                activeEntry = null,
                errorMessage = null
            )
        }
    }

    fun selectSubject(subject: String) {
        _uiState.update { it.copy(selectedSubject = subject, errorMessage = null) }
    }

    fun selectMode(mode: TutorMode) {
        _uiState.update { it.copy(selectedMode = mode, errorMessage = null) }
    }

    fun updateQuestion(text: String) {
        _uiState.update { it.copy(questionInput = text, errorMessage = null) }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun openHistoryEntry(entry: DoubtHistoryEntry) {
        _uiState.update {
            it.copy(
                activeEntry = entry,
                selectedMode = entry.mode,
                errorMessage = null
            )
        }
    }

    fun clearHistory() {
        historyPrefs.edit().remove(KEY_ENTRIES).apply()
        _uiState.update { it.copy(history = emptyList(), activeEntry = null) }
    }

    fun cancelDoubt() {
        activeJob?.cancel()
        activeJob = null
        _uiState.update {
            it.copy(
                isLoading = false,
                errorMessage = null,
                statusMessage = "Request cancelled."
            )
        }
    }

    fun saveEntryToRevisionDeck(entry: DoubtHistoryEntry) {
        val deckId = "ai_tutor"
        val existing = RevisionDeckStore.loadDeck(appContext, deckId)
            ?: RevisionDeck(deckId = deckId, title = "AI Tutor Saved Doubts", subject = "Mixed")
        val card = FlashcardItem(
            id = "ai_${entry.id}",
            deckId = deckId,
            subject = entry.subject,
            front = entry.question.take(280),
            back = entry.answer.take(1600),
            sourceTag = "AI Tutor"
        )
        val deduped = existing.cards.filterNot { it.id == card.id } + card
        RevisionDeckStore.saveDeck(appContext, existing.copy(cards = deduped))
        _uiState.update { it.copy(statusMessage = "Saved to Revision Deck (AI Tutor).") }
    }

    fun submitDoubt() {
        val state = _uiState.value
        val cleanQuestion = state.questionInput.trim()
        if (cleanQuestion.isEmpty() || state.isLoading) return

        val cached = lookupCachedEntry(state.selectedSubject, state.selectedMode, cleanQuestion)
        if (cached != null) {
            val now = System.currentTimeMillis()
            val entry = cached.copy(id = "doubt_$now", timestampMs = now)
            val updatedHistory = (listOf(entry) + _uiState.value.history.filterNot { it.id == cached.id }).take(MAX_HISTORY)
            saveHistory(updatedHistory)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    questionInput = "",
                    activeEntry = entry,
                    history = updatedHistory,
                    errorMessage = null,
                    statusMessage = "Loaded from local cache."
                )
            }
            return
        }

        val config = ByokVault.getConfig(appContext)
        if (!config.isConfigured) {
            _uiState.update {
                it.copy(
                    byokConfig = config,
                    statusMessage = null,
                    errorMessage = "Add your API key in Settings -> AI Key / BYOK first."
                )
            }
            return
        }

        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null, byokConfig = config) }
            try {
                val response = AiRestClient.solveDoubt(
                    config = config,
                    streamName = state.streamName,
                    subject = state.selectedSubject,
                    mode = state.selectedMode,
                    question = cleanQuestion
                )
                if (response.ok) {
                    EconomyAndPetStore.awardDoubtSolved(appContext)
                    val now = System.currentTimeMillis()
                    val entry = DoubtHistoryEntry(
                        id = "doubt_$now",
                        timestampMs = now,
                        streamName = state.streamName,
                        subject = state.selectedSubject,
                        mode = state.selectedMode,
                        question = cleanQuestion,
                        answer = response.text,
                        providerName = config.provider.shortName,
                        modelName = config.model
                    )
                    putCachedEntry(state.selectedSubject, state.selectedMode, cleanQuestion, entry)
                    val updatedHistory = (listOf(entry) + _uiState.value.history).take(MAX_HISTORY)
                    saveHistory(updatedHistory)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            questionInput = "",
                            activeEntry = entry,
                            history = updatedHistory,
                            errorMessage = null,
                            statusMessage = "Solved via ${config.provider.shortName}."
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            statusMessage = null,
                            errorMessage = response.errorMessage.ifBlank { "Request failed." }
                        )
                    }
                }
            } catch (_: CancellationException) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = null,
                        statusMessage = "Request cancelled."
                    )
                }
            } finally {
                activeJob = null
            }
        }
    }

    private fun buildCacheKey(subject: String, mode: TutorMode, prompt: String): String {
        val normSubject = subject.trim().lowercase(Locale.US)
        val normPrompt = prompt.trim().lowercase(Locale.US).replace(Regex("\\s+"), " ")
        return "$normSubject|${mode.id}|$normPrompt"
    }

    private fun loadCacheList(): MutableList<Pair<String, DoubtHistoryEntry>> {
        val raw = historyPrefs.getString(KEY_RESPONSE_CACHE, null) ?: return mutableListOf()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<Pair<String, DoubtHistoryEntry>>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val key = o.optString("cacheKey", "")
                if (key.isBlank()) continue
                val modeId = o.optString("mode", TutorMode.STEP_BY_STEP.id)
                val mode = TutorMode.entries.firstOrNull { it.id == modeId } ?: TutorMode.STEP_BY_STEP
                list.add(
                    key to DoubtHistoryEntry(
                        id = o.optString("id", "c_$i"),
                        timestampMs = o.optLong("timestampMs", 0L),
                        streamName = o.optString("streamName", "Science"),
                        subject = o.optString("subject", "Physics"),
                        mode = mode,
                        question = o.optString("question", ""),
                        answer = o.optString("answer", ""),
                        providerName = o.optString("providerName", AiProvider.GEMINI.shortName),
                        modelName = o.optString("modelName", AiProvider.GEMINI.defaultModel)
                    )
                )
            }
            list
        } catch (_: Exception) {
            mutableListOf()
        }
    }

    private fun saveCacheList(entries: List<Pair<String, DoubtHistoryEntry>>) {
        val arr = JSONArray()
        for ((key, e) in entries.take(MAX_CACHE_ENTRIES)) {
            arr.put(
                JSONObject().apply {
                    put("cacheKey", key)
                    put("id", e.id)
                    put("timestampMs", e.timestampMs)
                    put("streamName", e.streamName)
                    put("subject", e.subject)
                    put("mode", e.mode.id)
                    put("question", e.question)
                    put("answer", e.answer)
                    put("providerName", e.providerName)
                    put("modelName", e.modelName)
                }
            )
        }
        historyPrefs.edit().putString(KEY_RESPONSE_CACHE, arr.toString()).apply()
    }

    private fun lookupCachedEntry(subject: String, mode: TutorMode, prompt: String): DoubtHistoryEntry? {
        val key = buildCacheKey(subject, mode, prompt)
        val cache = loadCacheList()
        val idx = cache.indexOfFirst { it.first == key }
        if (idx < 0) return null
        val hit = cache.removeAt(idx)
        cache.add(0, hit)
        saveCacheList(cache)
        return hit.second
    }

    private fun putCachedEntry(subject: String, mode: TutorMode, prompt: String, entry: DoubtHistoryEntry) {
        val key = buildCacheKey(subject, mode, prompt)
        val cache = loadCacheList()
        cache.removeAll { it.first == key }
        cache.add(0, key to entry)
        saveCacheList(cache.take(MAX_CACHE_ENTRIES))
    }

    private fun loadHistory(): List<DoubtHistoryEntry> {
        val raw = historyPrefs.getString(KEY_ENTRIES, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<DoubtHistoryEntry>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val modeId = o.optString("mode", TutorMode.STEP_BY_STEP.id)
                val mode = TutorMode.entries.firstOrNull { it.id == modeId } ?: TutorMode.STEP_BY_STEP
                list.add(
                    DoubtHistoryEntry(
                        id = o.optString("id", "d_$i"),
                        timestampMs = o.optLong("timestampMs", 0L),
                        streamName = o.optString("streamName", "Science"),
                        subject = o.optString("subject", "Physics"),
                        mode = mode,
                        question = o.optString("question", ""),
                        answer = o.optString("answer", ""),
                        providerName = o.optString("providerName", AiProvider.GEMINI.shortName),
                        modelName = o.optString("modelName", AiProvider.GEMINI.defaultModel)
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveHistory(entries: List<DoubtHistoryEntry>) {
        val arr = JSONArray()
        for (e in entries) {
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("timestampMs", e.timestampMs)
                    put("streamName", e.streamName)
                    put("subject", e.subject)
                    put("mode", e.mode.id)
                    put("question", e.question)
                    put("answer", e.answer)
                    put("providerName", e.providerName)
                    put("modelName", e.modelName)
                }
            )
        }
        historyPrefs.edit().putString(KEY_ENTRIES, arr.toString()).apply()
    }
}
