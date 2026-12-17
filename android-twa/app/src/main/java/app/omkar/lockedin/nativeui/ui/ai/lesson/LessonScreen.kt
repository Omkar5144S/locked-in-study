package app.omkar.lockedin.nativeui.ui.ai.lesson

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.omkar.lockedin.nativeui.data.MistakeErrorClass
import app.omkar.lockedin.nativeui.data.RevisionDeckStore
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import app.omkar.lockedin.nativeui.ui.ai.mastery.DiagnosticTag
import app.omkar.lockedin.nativeui.ui.ai.mastery.DiagnosticTagChips
import app.omkar.lockedin.nativeui.ui.ai.mastery.FlashcardDraft
import app.omkar.lockedin.nativeui.ui.theme.MomentumSkeletonBar
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

class LessonViewModel(application: Application) : AndroidViewModel(application) {
    private val _uiState = MutableStateFlow(
        LessonStateMachine.start("lesson_new", LessonMode.CONCEPT, "")
    )
    val uiState: StateFlow<LessonSession> = _uiState.asStateFlow()

    private var job: Job? = null
    private var stream: String = "JEE"

    private fun lessonsDir(): File = File(getApplication<Application>().filesDir, "ai-lessons")

    fun start(question: String, subject: String, mode: LessonMode, stream: String = "JEE") {
        this.stream = stream
        job?.cancel()
        val id = "lesson_" + System.currentTimeMillis().toString(36)
        val session = LessonStateMachine.start(id, mode, question, subject)
        _uiState.value = session
        job = viewModelScope.launch {
            LessonRepository.plan(getApplication(), session, stream)
                .onSuccess { raw ->
                    val planned = LessonStateMachine.applyPlan(session, raw)
                    _uiState.value = planned
                    teachCurrent(planned, attempt = "", interrupt = "")
                }
                .onFailure { e -> _uiState.update { LessonStateMachine.fail(it, e.message ?: "Lesson failed") } }
        }
    }

    fun sendAttempt(text: String) {
        if (text.isBlank()) return
        val next = LessonStateMachine.recordAttempt(_uiState.value, text)
        _uiState.value = next
        teachCurrent(next, attempt = text, interrupt = "")
    }

    fun interrupt(text: String) {
        teachCurrent(_uiState.value, attempt = "", interrupt = text)
    }

    fun requestHint() {
        val cur = _uiState.value
        _uiState.value = cur.copy(hintLevel = (cur.hintLevel + 1).coerceAtMost(3))
        teachCurrent(_uiState.value, attempt = "", interrupt = "hint please")
    }

    fun revealAnswer(explicit: Boolean = true) {
        _uiState.update { LessonStateMachine.revealAnswer(it, explicit) }
    }

    fun save() {
        val s = _uiState.value
        viewModelScope.launch { LessonSessionStore.save(lessonsDir(), s) }
    }

    fun loadSaved(sessionId: String) {
        val loaded = LessonSessionStore.load(lessonsDir(), sessionId) ?: return
        job?.cancel()
        _uiState.value = loaded
    }

    fun savedIds(): List<String> = LessonSessionStore.listIds(lessonsDir())

    fun clearError() {
        _uiState.update { it.copy(error = "", phase = if (it.plan != null) GenerationPhase.TEACHING else GenerationPhase.IDLE) }
    }

    private fun teachCurrent(session: LessonSession, attempt: String, interrupt: String) {
        if (session.plan == null) return
        job?.cancel()
        job = viewModelScope.launch {
            _uiState.update { it.copy(phase = GenerationPhase.TEACHING) }
            LessonRepository.teach(getApplication(), session, attempt, interrupt)
                .onSuccess { raw ->
                    _uiState.update { LessonStateMachine.applyTeach(it, raw) }
                    save()
                }
                .onFailure { e -> _uiState.update { LessonStateMachine.fail(it, e.message ?: "Teach step failed") } }
        }
    }

    override fun onCleared() {
        job?.cancel()
        super.onCleared()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LessonScreen(
    question: String,
    subject: String,
    mode: LessonMode,
    onBack: () -> Unit,
    onOpenDeck: (List<FlashcardDraft>) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val vm: LessonViewModel = viewModel()
    val session by vm.uiState.collectAsState()
    var selectedMode by remember { mutableStateOf(mode) }
    var attemptText by remember { mutableStateOf("") }
    var startedFor by remember { mutableStateOf("") }

    LaunchedEffect(question, subject) {
        val key = "$subject|$question"
        if (startedFor != key) {
            startedFor = key
            vm.start(question, subject, selectedMode)
        }
    }

    val activeStep = session.steps.firstOrNull { it.id == session.activeStepId } ?: session.steps.firstOrNull()
    val activeVisual = session.visuals.firstOrNull { it.id == activeStep?.visualId } ?: session.visuals.firstOrNull()

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TextButtonBack(onBack)
        Text("Guided Lesson", style = MaterialTheme.typography.titleLarge)
        if (subject.isNotBlank()) Text(subject, style = MaterialTheme.typography.labelMedium)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LessonMode.entries.forEach { m ->
                FilterChip(
                    selected = selectedMode == m,
                    onClick = {
                        selectedMode = m
                        startedFor = "$subject|$question"
                        vm.start(question, subject, m)
                    },
                    label = { Text(m.label) }
                )
            }
        }

        if (session.error.isNotBlank()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(session.error, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { vm.clearError(); vm.start(question, subject, selectedMode) }) { Text("Retry") }
                        OutlinedButton(onClick = onBack) { Text("Back") }
                    }
                }
            }
        }

        if (session.phase == GenerationPhase.PLANNING) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator()
                Text("Planning your lesson…")
            }
            MomentumSkeletonBar(width = 220.dp, index = 0)
            MomentumSkeletonBar(width = 160.dp, index = 1)
            MomentumSkeletonBar(width = 190.dp, index = 2)
        }

        activeVisual?.let { visual ->
            LessonCanvas(visual = visual)
        }

        session.messages.forEach { msg ->
            val isTutor = msg.role == "tutor"
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(if (isTutor) "Tutor" else "You", style = MaterialTheme.typography.labelMedium)
                    Text(msg.text, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        val quiz = session.plan?.quizSeeds?.firstOrNull { it.id !in session.completedStepIds }
        if (quiz != null) {
            QuizCard(
                seed = quiz,
                onAnswered = { correct, tag ->
                    if (!correct) {
                        val cls = when (tag) {
                            DiagnosticTag.CONCEPT_GAP -> MistakeErrorClass.CONCEPT
                            DiagnosticTag.TRAP_MISREAD -> MistakeErrorClass.MISREAD
                            DiagnosticTag.CALC_SLIP -> MistakeErrorClass.ALGEBRA
                            DiagnosticTag.TIME_PRESSURE -> MistakeErrorClass.TIME_PRESSURE
                            null -> MistakeErrorClass.CONCEPT
                        }
                        StudyHistoryStore.logNotebookMistake(
                            context, subject.ifBlank { "General" }, cls,
                            "Quiz: ${quiz.prompt.take(100)}"
                        )
                        RevisionDeckStore.syncMistakeRevisionDeck(context)
                    }
                },
                onPracticeRemember = { drafts -> onOpenDeck(drafts) }
            )
        }

        if (session.mode == LessonMode.HOMEWORK_HINT && !session.revealFinalAnswer) {
            OutlinedButton(onClick = { vm.revealAnswer(true) }) { Text("Reveal answer") }
            Text(
                "Final answer stays locked until you try a step, or reveal it yourself.",
                style = MaterialTheme.typography.labelSmall
            )
        }
        if (session.revealFinalAnswer) {
            session.plan?.workedSolution?.forEach { line ->
                Text("• $line", style = MaterialTheme.typography.bodyMedium)
            }
        }

        OutlinedTextField(
            value = attemptText,
            onValueChange = { attemptText = it },
            label = { Text("Your attempt") },
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { vm.sendAttempt(attemptText); attemptText = "" }) { Text("Send attempt") }
            OutlinedButton(onClick = { vm.requestHint() }) { Text("Hint") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("I'm stuck", "try another way", "check my step").forEach { label ->
                FilterChip(selected = false, onClick = { vm.interrupt(label) }, label = { Text(label) })
            }
        }

        val saved = remember(session.sessionId) { vm.savedIds() }
        if (saved.isNotEmpty()) {
            Text("Saved lessons", style = MaterialTheme.typography.labelLarge)
            saved.take(5).forEach { id ->
                OutlinedButton(onClick = { vm.loadSaved(id) }) { Text(id) }
            }
        }
        OutlinedButton(onClick = { vm.save() }) { Text("Save lesson") }
    }
}

@Composable
private fun TextButtonBack(onBack: () -> Unit) {
    androidx.compose.material3.TextButton(onClick = onBack) { Text("Back") }
}

private val LessonMode.label: String
    get() = when (this) {
        LessonMode.CONCEPT -> "Concept"
        LessonMode.EXAM_DRILL -> "Exam Drill"
        LessonMode.HOMEWORK_HINT -> "Homework Hint"
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuizCard(
    seed: QuizSeed,
    onAnswered: (Boolean, DiagnosticTag?) -> Unit,
    onPracticeRemember: (List<FlashcardDraft>) -> Unit
) {
    var picked by remember(seed.id) { mutableStateOf<Int?>(null) }
    var tag by remember(seed.id) { mutableStateOf<DiagnosticTag?>(null) }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Quick check", style = MaterialTheme.typography.labelMedium)
            Text(seed.prompt, style = MaterialTheme.typography.bodyMedium)
            seed.options.forEachIndexed { index, option ->
                val isPicked = picked == index
                val isCorrect = index == seed.answerIndex
                OutlinedButton(
                    onClick = {
                        picked = index
                        onAnswered(isCorrect, tag)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text((if (isPicked && isCorrect) "✓ " else if (isPicked) "✗ " else "") + option)
                }
            }
            if (picked != null) {
                Text(seed.explanation, style = MaterialTheme.typography.bodySmall)
                if (picked != seed.answerIndex) {
                    Text("Why did you miss it?", style = MaterialTheme.typography.labelMedium)
                    DiagnosticTagChips(selected = tag, onSelect = { tag = it; onAnswered(false, it) })
                }
                Button(
                    onClick = {
                        onPracticeRemember(
                            listOf(
                                FlashcardDraft(
                                    id = "quiz_${seed.id}",
                                    front = seed.prompt,
                                    back = seed.options.getOrElse(seed.answerIndex) { "" } +
                                        if (seed.explanation.isNotBlank()) "\n${seed.explanation}" else "",
                                    topic = seed.stepId
                                )
                            )
                        )
                    }
                ) { Text("Practice + Remember") }
            }
        }
    }
}
