package app.omkar.lockedin.nativeui.ui.ai

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.omkar.lockedin.nativeui.ai.AiErrorFormatter
import app.omkar.lockedin.nativeui.ai.AiOfflinePolicy
import app.omkar.lockedin.nativeui.ai.AiProvider
import app.omkar.lockedin.nativeui.ai.AiRestClient
import app.omkar.lockedin.nativeui.ai.ByokConfig
import app.omkar.lockedin.nativeui.ai.ByokVault
import app.omkar.lockedin.nativeui.ai.ChatTurn
import app.omkar.lockedin.nativeui.ai.SenseiContextAssembler
import app.omkar.lockedin.nativeui.ai.SenseiPrompts
import app.omkar.lockedin.nativeui.ai.TutorMode
import app.omkar.lockedin.nativeui.data.AcademicStreams
import app.omkar.lockedin.nativeui.data.ChapterStageStore
import app.omkar.lockedin.nativeui.data.EconomyAndPetStore
import app.omkar.lockedin.nativeui.data.FlashcardItem
import app.omkar.lockedin.nativeui.data.RevisionDeck
import app.omkar.lockedin.nativeui.data.RevisionDeckStore
import app.omkar.lockedin.nativeui.focus.MicroRetroRingBufferStore
import app.omkar.lockedin.nativeui.study.OfflineStudyEngine
import app.omkar.lockedin.nativeui.ui.home.FocusViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import androidx.core.content.edit

data class DoubtHistoryEntry(
    val id: String,
    val timestampMs: Long,
    val streamName: String,
    val subject: String,
    val mode: TutorMode,
    val question: String,
    val answer: String,
    val providerName: String,
    val modelName: String,
    /** v3.6.11 G3: Source note citations backing this response for click-to-jump grounding. */
    val citations: List<OfflineStudyEngine.NoteCitation> = emptyList(),
    val fromCache: Boolean = false
)

/**
 * v3.6.11 G3: Pure-JVM throttler for progressive AI streaming deltas.
 * Caps UI re-renders to at most once per [minIntervalMs] (default 60ms) while guaranteeing
 * immediate first-token visibility and final flush on stream completion.
 */
class StreamDeltaThrottle(
    private val minIntervalMs: Long = 60L,
    private val nowMs: () -> Long = System::currentTimeMillis
) {
    private val buffer = StringBuilder()
    private var lastEmitMs: Long = -1L

    @Synchronized
    fun onDelta(delta: String): String? {
        buffer.append(delta)
        val now = nowMs()
        if (lastEmitMs < 0L || now - lastEmitMs >= minIntervalMs) {
            lastEmitMs = now
            return buffer.toString()
        }
        return null
    }

    @Synchronized
    fun flush(): String = buffer.toString()
}

/**
 * v3.6.11 G3: Pure-JVM LRU response cache for exact repeated AI tutor questions.
 */
class AiDoubtResponseCache(private val maxEntries: Int = 25) {
    private val entries = LinkedHashMap<String, DoubtHistoryEntry>(16, 0.75f, true)

    fun keyFor(subject: String, mode: TutorMode, prompt: String): String {
        val normSubject = subject.trim().lowercase(Locale.US)
        val normPrompt = prompt.trim().lowercase(Locale.US).replace(Regex("\\s+"), " ")
        return "$normSubject|${mode.id}|$normPrompt"
    }

    @Synchronized
    fun get(subject: String, mode: TutorMode, prompt: String): DoubtHistoryEntry? =
        entries[keyFor(subject, mode, prompt)]

    @Synchronized
    fun put(subject: String, mode: TutorMode, prompt: String, entry: DoubtHistoryEntry) {
        val key = keyFor(subject, mode, prompt)
        entries[key] = entry
        while (entries.size > maxEntries.coerceAtLeast(1)) {
            val eldest = entries.entries.iterator().next().key
            entries.remove(eldest)
        }
    }

    @Synchronized
    fun size(): Int = entries.size

    @Synchronized
    fun clear() {
        entries.clear()
    }
}

data class SampleSolvedDoubt(
    val id: String,
    val subject: String,
    val title: String,
    val question: String,
    val answer: String
)

data class VideoContextMetadata(
    val videoTitle: String,
    val channelName: String = "",
    val subject: String = "",
    val chapter: String = "",
    val timestampSec: Float = 0f
)

object PromptContextFormatter {
    fun formatWithContext(
        question: String,
        context: VideoContextMetadata?,
        hasAttachment: Boolean = false
    ): String {
        val clean = question.trim()
        if (context == null) {
            return if (hasAttachment) "$clean\n\n[Note: Student attached a reference image/screenshot.]" else clean
        }
        val stamp = TheaterLayoutLogic.formatTimestamp(context.timestampSec)
        val metaLines = buildList {
            add("Lecture: ${context.videoTitle.trim().take(120)}")
            if (context.channelName.isNotBlank()) add("Channel: ${context.channelName.trim().take(60)}")
            if (context.subject.isNotBlank()) add("Subject: ${context.subject.trim()}")
            if (context.chapter.isNotBlank()) add("Chapter: ${context.chapter.trim()}")
            add("Timestamp: $stamp")
            if (hasAttachment) add("Attachment: Student attached a photo/screenshot.")
        }.joinToString(" | ")
        return "[Hidden Lecture Context: $metaLines]\n\nStudent Question: $clean"
    }

    fun explainMomentPrompt(context: VideoContextMetadata): String {
        val stamp = TheaterLayoutLogic.formatTimestamp(context.timestampSec)
        return "Explain this moment at $stamp in \"${context.videoTitle.trim().take(100)}\". " +
            "Break down the key concept, formula, or exam trap likely being taught right here."
    }
}

data class AiDoubtUiState(
    val streamId: String = "",
    val streamName: String = "Science (JEE)",
    val subjects: List<String> = emptyList(),
    val selectedSubject: String = "Physics",
    val selectedMode: TutorMode = TutorMode.STEP_BY_STEP,
    val questionInput: String = "",
    val isLoading: Boolean = false,
    val activeEntry: DoubtHistoryEntry? = null,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
    val history: List<DoubtHistoryEntry> = emptyList(),
    val byokConfig: ByokConfig = ByokConfig(),
    val videoContext: VideoContextMetadata? = null,
    val attachedImageLabel: String? = null,
    /** v3.5.6 G2: offline fallback options when BYOK is not configured. */
    val searchAllNotesOffline: Boolean = false,
    val currentNoteSource: String? = null
)

class AiDoubtViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        private const val HISTORY_PREFS = "lockedin_ai_history_v1"
        private const val KEY_ENTRIES = "entries_json"
        private const val KEY_RESPONSE_CACHE = "response_cache_lru_json"
        private const val MAX_HISTORY = 40
        private const val MAX_CACHE_ENTRIES = 25
        internal const val MAX_CONTEXT_TURNS = 5
        internal const val STREAM_THROTTLE_MS = 60L
        const val GENERAL_KNOWLEDGE_DISCLAIMER =
            "\n\n*General knowledge disclaimer: No matching excerpt was found in your saved notes for this answer.*"

        /** R1: lightweight read-only doubt index for the global command palette. */
        fun recentDoubtQuestions(context: Context): List<Pair<String, String>> {
            val raw = context.getSharedPreferences(HISTORY_PREFS, Context.MODE_PRIVATE)
                .getString(KEY_ENTRIES, null) ?: return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val question = o.optString("question", "").trim()
                        if (question.isBlank()) continue
                        add(o.optString("id", "d_$i") to question)
                    }
                }.take(10)
            }.getOrDefault(emptyList())
        }

        val SAMPLE_SOLVED_DOUBTS: List<SampleSolvedDoubt> = listOf(
            SampleSolvedDoubt(
                id = "sample_physics",
                subject = "Physics",
                title = "Pure Rolling Friction Work",
                question = "Why does static friction do zero work during pure rolling down an incline?",
                answer = """
### Core Principle
Work done by a force over an infinitesimal interval is `dW = F · ds = F · v_contact dt`.

### Step-by-Step Breakdown
1. **No-slip condition:** For pure rolling (`v_cm = ωR`), the bottom-most point touching the incline has backward tangential speed `ωR` that cancels forward translation `v_cm`.
2. **Instantaneous rest:** Therefore `v_contact = v_cm - ωR = 0`, meaning `ds_contact = 0`.
3. **Zero net work:** Even though `f_s != 0` provides torque `τ = f_s R` to spin the wheel, it transfers zero mechanical energy out of the system (`dW = 0`).

**Exam Takeaway:** Mechanical energy stays conserved in pure rolling on a fixed incline — use `mgh = 1/2 mv^2 (1 + k^2/R^2)` directly!
                """.trimIndent()
            ),
            SampleSolvedDoubt(
                id = "sample_biology",
                subject = "Biology",
                title = "Bohr Effect & Oxyhemoglobin",
                question = "How does high CO2 during exercise shift the oxygen-hemoglobin dissociation curve?",
                answer = """
### NCERT Physiological Pathway
`Alveolar Air (pO2 104 mmHg)` -> `Partial Pressure Gradient` -> `Oxyhemoglobin (HbO2)` -> `Tissue Unloading`

### Step-by-Step Mechanism
1. **Metabolic CO2 rise:** Active skeletal muscles release CO2, forming `H2CO3` via carbonic anhydrase and increasing `H+` (lower pH).
2. **Allosteric affinity drop:** Higher `pCO2`, higher `H+`, and higher temperature stabilize the tense (T) state of hemoglobin, lowering its affinity for O2.
3. **Rightward shift (Bohr Effect):** The sigmoid dissociation curve shifts **to the right**, meaning a higher `pO2` is needed for 50% saturation (`P50` rises) and more O2 unloads into tissues.

**NCERT Checkpoint:** In alveoli (high `pO2`, low `pCO2`, lower temp), the curve shifts left to favour `HbO2` formation.
                """.trimIndent()
            ),
            SampleSolvedDoubt(
                id = "sample_coding",
                subject = "Informatics Practices",
                title = "SQL WHERE vs HAVING Clause",
                question = "When should I filter with WHERE before GROUP BY versus HAVING after GROUP BY in SQL?",
                answer = """
### SQL Logical Execution Order
`FROM` -> `WHERE` -> `GROUP BY` -> `HAVING` -> `SELECT` -> `ORDER BY`

### Step-by-Step Rule
1. **Row-level filter (`WHERE`):** Runs *before* grouping. Use it for individual column conditions like `WHERE subject = 'Physics'` so irrelevant rows are discarded early.
2. **Group-level filter (`HAVING`):** Runs *after* `GROUP BY` and aggregate functions (`COUNT`, `SUM`, `AVG`). Use it for aggregate conditions like `HAVING SUM(minutes) >= 120`.
3. **Sample Query:**
```sql
SELECT subject, SUM(minutes) AS total_mins
FROM study_sessions
WHERE minutes >= 5
GROUP BY subject
HAVING SUM(minutes) >= 120;
```
**Board Trap:** Putting an aggregate like `COUNT(*) > 2` inside `WHERE` raises a syntax error!
                """.trimIndent()
            )
        )
    }

    private val appContext = application.applicationContext
    private val focusPrefs = appContext.getSharedPreferences(FocusViewModel.PREFS_NAME, Context.MODE_PRIVATE)
    private val historyPrefs = appContext.getSharedPreferences(HISTORY_PREFS, Context.MODE_PRIVATE)

    private val _uiState = MutableStateFlow(loadInitialState())
    val uiState: StateFlow<AiDoubtUiState> = _uiState.asStateFlow()
    private var activeJob: Job? = null

    init {
        viewModelScope.launch {
            val config = runCatching { ByokVault.getConfigAsync(appContext) }.getOrNull() ?: return@launch
            _uiState.update { it.copy(byokConfig = config) }
        }
    }

    private fun loadInitialState(): AiDoubtUiState {
        val stream = AcademicStreams.getSelectedStream(focusPrefs)
        val config = ByokVault.cachedConfig() ?: app.omkar.lockedin.nativeui.ai.ByokConfig()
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
        _uiState.update { state ->
            val subjectStillValid = stream.subjects.contains(state.selectedSubject)
            state.copy(
                streamId = stream.id,
                streamName = stream.displayName,
                subjects = stream.subjects,
                selectedSubject = if (subjectStillValid) state.selectedSubject else (stream.subjects.firstOrNull() ?: "General")
            )
        }
        viewModelScope.launch {
            val config = runCatching { ByokVault.getConfigAsync(appContext) }.getOrNull() ?: return@launch
            _uiState.update { it.copy(byokConfig = config) }
        }
    }

    /** S2: Pre-fill Sensei doubt screen from an incoming ACTION_SEND text share (WhatsApp / external apps). */
    fun prefillSharedText(sharedText: String) {
        val clean = sharedText.trim().take(2000)
        if (clean.isEmpty()) return
        _uiState.update { state ->
            state.copy(
                questionInput = clean,
                activeEntry = null,
                errorMessage = null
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
     * v2.3.0: Store video metadata + timestamp as hidden context instead of prefilling
     * the visible input box.
     */
    fun setVideoContext(
        videoTitle: String,
        channelName: String,
        subject: String,
        chapter: String,
        positionSeconds: Float
    ) {
        _uiState.update { state ->
            state.copy(
                videoContext = VideoContextMetadata(
                    videoTitle = videoTitle,
                    channelName = channelName,
                    subject = subject,
                    chapter = chapter,
                    timestampSec = positionSeconds
                ),
                errorMessage = null
            )
        }
    }

    fun attachImage(label: String) {
        _uiState.update { it.copy(attachedImageLabel = label.take(40).ifBlank { "Screenshot attached" }) }
    }

    fun clearAttachment() {
        _uiState.update { it.copy(attachedImageLabel = null) }
    }

    /** v3.5.6 G2: toggle cross-notebook retrieval for offline Ask fallback. */
    fun setSearchAllNotesOffline(enabled: Boolean) {
        _uiState.update { it.copy(searchAllNotesOffline = enabled) }
    }

    /** v3.5.6 G2: supply active notebook plain text for single-note offline Ask. */
    fun setCurrentNoteSource(source: String?) {
        _uiState.update { it.copy(currentNoteSource = source) }
    }

    fun explainThisMoment() {
        val ctx = _uiState.value.videoContext ?: return
        if (_uiState.value.isLoading) return
        val prompt = PromptContextFormatter.explainMomentPrompt(ctx)
        submitDoubtInternal(prompt)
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

    fun openSampleDoubt(sample: SampleSolvedDoubt) {
        val sampleEntry = DoubtHistoryEntry(
            id = sample.id,
            timestampMs = System.currentTimeMillis(),
            streamName = _uiState.value.streamName,
            subject = sample.subject,
            mode = TutorMode.STEP_BY_STEP,
            question = sample.question,
            answer = sample.answer,
            providerName = "Sample Guide",
            modelName = "Offline Preview"
        )
        _uiState.update { state ->
            val matchedSubject = state.subjects.firstOrNull { it.equals(sample.subject, ignoreCase = true) }
            state.copy(
                selectedSubject = matchedSubject ?: state.selectedSubject,
                questionInput = sample.question,
                activeEntry = sampleEntry,
                errorMessage = null,
                statusMessage = "Sample doubt loaded — add a free Gemini key anytime for custom questions."
            )
        }
    }

    fun clearHistory() {
        historyPrefs.edit { remove(KEY_ENTRIES) }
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
        val updatedDeck = existing.copy(cards = deduped)
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            RevisionDeckStore.saveDeck(appContext, updatedDeck)
        }
        _uiState.update { it.copy(statusMessage = "Saved to Revision Deck (AI Tutor).") }
    }

    fun submitDoubt() {
        val cleanQuestion = _uiState.value.questionInput.trim()
        val emptyErr = AiErrorFormatter.validatePrompt(cleanQuestion)
        if (emptyErr != null) {
            _uiState.update { it.copy(errorMessage = emptyErr) }
            return
        }
        submitDoubtInternal(cleanQuestion)
    }

    private fun submitDoubtInternal(cleanQuestion: String) {
        val state = _uiState.value
        if (cleanQuestion.isEmpty() || state.isLoading) return

        val cached = lookupCachedEntry(state.selectedSubject, state.selectedMode, cleanQuestion)
        if (cached != null) {
            val now = System.currentTimeMillis()
            val entry = cached.copy(id = "doubt_$now", timestampMs = now, fromCache = true)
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

        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            val config = ByokVault.getConfigAsync(appContext)
            if (!config.isConfigured) {
                // v3.5.6 G2 / v3.6.11 G3: offline extractive retrieval fallback with clickable citations
                _uiState.update {
                    it.copy(
                        byokConfig = config,
                        isLoading = true,
                        errorMessage = null,
                        statusMessage = "Searching notes offline…"
                    )
                }
                val (answer, citations) = withContext(Dispatchers.IO) {
                    val useAllNotes = state.searchAllNotesOffline || state.currentNoteSource.isNullOrBlank()
                    if (!useAllNotes) {
                        val src = state.currentNoteSource.orEmpty()
                        val localAns = OfflineStudyEngine.localAsk(question = cleanQuestion, source = src)
                        localAns to emptyList()
                    } else {
                        val decks = app.omkar.lockedin.nativeui.ui.rooms.NotesStorage.loadAllExistingDecks(
                            context = appContext,
                            hydrateAllPages = true
                        )
                        val notePairs = ArrayList<Pair<String, String>>()
                        val titles = HashMap<String, String>()
                        for (deck in decks) {
                            val combined = deck.pages.mapNotNull { page ->
                                app.omkar.lockedin.nativeui.ui.notebook.NotebookEditorChromeLogic
                                    .extractNoteTextForSummary(page)
                                    .takeIf { it.isNotBlank() }
                            }.joinToString("\n")
                            if (combined.isNotBlank()) {
                                notePairs.add(deck.id to combined)
                                titles[deck.id] = deck.title.ifBlank { deck.folderName }
                            }
                        }
                        val foundCitations = OfflineStudyEngine.retrieveNoteCitations(
                            question = cleanQuestion,
                            notes = notePairs,
                            noteTitles = titles,
                            limit = 4
                        )
                        val localAns = if (state.searchAllNotesOffline) {
                            OfflineStudyEngine.localAskAllNotes(
                                question = cleanQuestion,
                                currentNoteSource = state.currentNoteSource,
                                notes = notePairs,
                                noteTitles = titles
                            )
                        } else if (notePairs.isEmpty()) {
                            OfflineStudyEngine.MSG_ASK_EMPTY_SOURCE
                        } else {
                            OfflineStudyEngine.localAskAllNotes(
                                question = cleanQuestion,
                                currentNoteSource = null,
                                notes = notePairs,
                                noteTitles = titles
                            )
                        }
                        localAns to foundCitations
                    }
                }
                val now = System.currentTimeMillis()
                val entry = DoubtHistoryEntry(
                    id = "offline_$now",
                    timestampMs = now,
                    streamName = state.streamName,
                    subject = state.selectedSubject,
                    mode = state.selectedMode,
                    question = cleanQuestion,
                    answer = answer,
                    providerName = "Offline",
                    modelName = "extractive-v1",
                    citations = citations
                )
                putCachedEntry(state.selectedSubject, state.selectedMode, cleanQuestion, entry)
                val updatedHistory = (listOf(entry) + state.history).take(MAX_HISTORY)
                saveHistory(updatedHistory)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        questionInput = "",
                        activeEntry = entry,
                        history = updatedHistory,
                        errorMessage = null,
                        statusMessage = "Offline retrieval answer",
                        byokConfig = config
                    )
                }
                return@launch
            }

            val now = System.currentTimeMillis()
            val streamId = "doubt_$now"
            val draftEntry = DoubtHistoryEntry(
                id = streamId,
                timestampMs = now,
                streamName = state.streamName,
                subject = state.selectedSubject,
                mode = state.selectedMode,
                question = cleanQuestion,
                answer = "",
                providerName = config.provider.shortName,
                modelName = config.model
            )
            _uiState.update {
                it.copy(
                    isLoading = true,
                    activeEntry = draftEntry,
                    errorMessage = null,
                    statusMessage = "thinking...",
                    byokConfig = config
                )
            }
            EconomyAndPetStore.setPetMood(app.omkar.lockedin.nativeui.data.PetMood.THINKING)
            try {
                val fullPrompt = PromptContextFormatter.formatWithContext(
                    question = cleanQuestion,
                    context = state.videoContext,
                    hasAttachment = state.attachedImageLabel != null
                )
                val task = SenseiPrompts.taskForTutorMode(state.selectedMode)
                val tuning = SenseiPrompts.resolveTuning(config, task)
                val studentCtx = runCatching {
                    (appContext as? app.omkar.lockedin.Application)
                        ?.container?.database?.studentContextDao()?.get()?.json
                }.getOrNull()
                val baseSystemPrompt = SenseiPrompts.buildSystemPrompt(
                    streamName = state.streamName,
                    subject = state.selectedSubject,
                    task = task,
                    studentContextSummary = studentCtx?.take(400)
                )
                // v3.4.1.9 G4: deepened offline live context wiring (chapters, due/overdue cards,
                // 7d error tags, streak/today minutes, PYQ accuracy, latest 3 retros).
                // v3.6.11 G3: Load matching note citations on IO for grounding & disclaimer policy.
                val noteCitations = withContext(Dispatchers.IO) {
                    val decks = runCatching {
                        app.omkar.lockedin.nativeui.ui.rooms.NotesStorage.loadAllExistingDecks(
                            context = appContext,
                            hydrateAllPages = false
                        )
                    }.getOrDefault(emptyList())
                    val pairs = ArrayList<Pair<String, String>>()
                    val titles = HashMap<String, String>()
                    for (deck in decks) {
                        val combined = deck.pages.mapNotNull { page ->
                            app.omkar.lockedin.nativeui.ui.notebook.NotebookEditorChromeLogic
                                .extractNoteTextForSummary(page)
                                .takeIf { it.isNotBlank() }
                        }.joinToString("\n")
                        if (combined.isNotBlank()) {
                            pairs.add(deck.id to combined)
                            titles[deck.id] = deck.title.ifBlank { deck.folderName }
                        }
                    }
                    OfflineStudyEngine.retrieveNoteCitations(cleanQuestion, pairs, titles, limit = 4)
                }
                val contextBlock = withContext(Dispatchers.IO) {
                    SenseiContextAssembler.loadLiveBlock(appContext)
                }
                val systemPrompt = SenseiContextAssembler.appendToSystemPrompt(baseSystemPrompt, contextBlock)
                // v3.6.11 G3: Keep last 5 prior Q/A turns (10 messages) for coherent follow-ups.
                val priorTurns = state.history
                    .filter { it.subject.equals(state.selectedSubject, ignoreCase = true) }
                    .take(MAX_CONTEXT_TURNS)
                    .reversed()
                    .flatMap { listOf(ChatTurn("user", it.question), ChatTurn("model", it.answer)) }

                val streamConfig = config.copy(model = tuning.effectiveModel)
                val throttle = StreamDeltaThrottle(minIntervalMs = STREAM_THROTTLE_MS)
                AiRestClient.streamFlow(
                    config = streamConfig,
                    systemPrompt = systemPrompt,
                    userPrompt = fullPrompt,
                    maxOutputTokens = tuning.maxOutputTokens,
                    thinkingBudget = tuning.thinkingBudget,
                    history = priorTurns,
                    tier = app.omkar.lockedin.nativeui.ai.SenseiRouter.selectTier(
                        app.omkar.lockedin.nativeui.ai.SenseiRouter.taskHintForMode(state.selectedMode)
                    )
                ).collect { delta ->
                    val snapshot = throttle.onDelta(delta) ?: return@collect
                    _uiState.update { current ->
                        current.copy(
                            activeEntry = draftEntry.copy(
                                answer = snapshot,
                                modelName = tuning.effectiveModel,
                                citations = noteCitations
                            ),
                            statusMessage = "Streaming via ${config.provider.shortName}..."
                        )
                    }
                }
                val rawFinal = throttle.flush().trim()
                val finalAnswer = if (rawFinal.isNotEmpty() && noteCitations.isEmpty() && !rawFinal.contains("general knowledge", ignoreCase = true)) {
                    rawFinal + GENERAL_KNOWLEDGE_DISCLAIMER
                } else {
                    rawFinal
                }
                if (finalAnswer.isNotEmpty()) {
                    EconomyAndPetStore.awardDoubtSolved(appContext)
                    val finalEntry = draftEntry.copy(
                        answer = finalAnswer,
                        modelName = tuning.effectiveModel,
                        citations = noteCitations
                    )
                    putCachedEntry(state.selectedSubject, state.selectedMode, cleanQuestion, finalEntry)
                    val updatedHistory = (listOf(finalEntry) + _uiState.value.history).take(MAX_HISTORY)
                    saveHistory(updatedHistory)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            questionInput = "",
                            activeEntry = finalEntry,
                            history = updatedHistory,
                            errorMessage = null,
                            statusMessage = "Solved via ${config.provider.shortName} (${tuning.effectiveModel})."
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            statusMessage = null,
                            errorMessage = AiErrorFormatter.NETWORK_FAIL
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
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        statusMessage = null,
                        errorMessage = e.message?.takeIf { m -> m.isNotBlank() } ?: AiErrorFormatter.NETWORK_FAIL
                    )
                }
            } finally {
                activeJob = null
                if (EconomyAndPetStore.state.value.petMood == app.omkar.lockedin.nativeui.data.PetMood.THINKING) {
                    EconomyAndPetStore.setPetMood(app.omkar.lockedin.nativeui.data.PetMood.IDLE)
                }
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
                        modelName = o.optString("modelName", AiProvider.GEMINI.defaultModel),
                        citations = decodeCitations(o.optJSONArray("citations"))
                    )
                )
            }
            list
        } catch (_: Exception) {
            mutableListOf()
        }
    }

    private fun encodeCitations(citations: List<OfflineStudyEngine.NoteCitation>): JSONArray {
        val arr = JSONArray()
        for (c in citations) {
            arr.put(
                JSONObject().apply {
                    put("noteId", c.noteId)
                    put("title", c.title)
                    put("snippet", c.snippet)
                }
            )
        }
        return arr
    }

    private fun decodeCitations(arr: JSONArray?): List<OfflineStudyEngine.NoteCitation> {
        if (arr == null) return emptyList()
        val out = mutableListOf<OfflineStudyEngine.NoteCitation>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val noteId = o.optString("noteId", "")
            val title = o.optString("title", "")
            if (noteId.isNotBlank() && title.isNotBlank()) {
                out.add(OfflineStudyEngine.NoteCitation(noteId, title, o.optString("snippet", "")))
            }
        }
        return out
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
                    if (e.citations.isNotEmpty()) put("citations", encodeCitations(e.citations))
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
                        modelName = o.optString("modelName", AiProvider.GEMINI.defaultModel),
                        citations = decodeCitations(o.optJSONArray("citations"))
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
                    if (e.citations.isNotEmpty()) put("citations", encodeCitations(e.citations))
                }
            )
        }
        historyPrefs.edit().putString(KEY_ENTRIES, arr.toString()).apply()
    }
}
