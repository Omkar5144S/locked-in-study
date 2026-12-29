package app.omkar.lockedin.nativeui.ui.mock

import app.omkar.lockedin.nativeui.haptics.hapticClickable
import app.omkar.lockedin.nativeui.ui.theme.GlassAlertDialog

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.Application as LockedInApplication
import app.omkar.lockedin.data.db.MockResultEntity
import app.omkar.lockedin.data.db.MockTestEntity
import app.omkar.lockedin.nativeui.ai.AiRestClient
import app.omkar.lockedin.nativeui.ai.ByokVault
import app.omkar.lockedin.nativeui.data.AiMockGenerator
import app.omkar.lockedin.nativeui.data.ClassLevelFilter
import app.omkar.lockedin.nativeui.data.EconomyAndPetStore
import app.omkar.lockedin.nativeui.data.PetMood
import app.omkar.lockedin.nativeui.data.AiMockRequest
import app.omkar.lockedin.nativeui.data.MockGradeResult
import app.omkar.lockedin.nativeui.data.MockTestConfig
import app.omkar.lockedin.nativeui.data.MockTestEngine
import app.omkar.lockedin.nativeui.data.PyqBankStore
import app.omkar.lockedin.nativeui.data.PyqQuestion
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.CrimsonAlert
import app.omkar.lockedin.nativeui.ui.theme.SlateBorder
import app.omkar.lockedin.nativeui.ui.theme.SlateElevated
import app.omkar.lockedin.nativeui.ui.theme.TextMuted
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class MockPhase { START, RUN, RESULT }

/**
 * Full-screen Mock Test flow (Milestone B1): Start -> Run -> Result.
 * Optional [initialResultTestId] jumps directly into a past result from Insights history.
 */
@Composable
fun MockTestScreen(
    initialResultTestId: String? = null,
    onClose: () -> Unit,
    onReviseWeakChapters: (List<String>) -> Unit = { onClose() },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = LocalLockedInPalette.current
    val defaultExamLabel = remember {
        StudyHistoryStore.getExamLabel(context).ifBlank { "JEE Main" }
    }

    var phase by remember { mutableStateOf(MockPhase.START) }
    var examType by remember { mutableStateOf(defaultExamLabel) }
    var durationMin by remember { mutableIntStateOf(60) }
    var questionCount by remember { mutableIntStateOf(30) }
    var subjectFilter by remember { mutableStateOf("All") }

    var allQuestions by remember { mutableStateOf<List<PyqQuestion>>(emptyList()) }
    var activeMockTest by remember { mutableStateOf<MockTestEntity?>(null) }
    var activeQuestions by remember { mutableStateOf<List<PyqQuestion>>(emptyList()) }
    var currentIndex by remember { mutableIntStateOf(0) }
    val selectedAnswers = remember { mutableStateMapOf<String, Int>() }
    val timePerQuestionMs = remember { mutableStateMapOf<String, Long>() }
    var questionEnteredAtMs by remember { mutableLongStateOf(0L) }
    var remainingSeconds by remember { mutableIntStateOf(0) }
    var showJumpGrid by remember { mutableStateOf(false) }
    var showSubmitConfirm by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var gradeResult by remember { mutableStateOf<MockGradeResult?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var byokConfig by remember(context) { mutableStateOf(ByokVault.cachedConfig()) }
    val hasByokKey = byokConfig?.isConfigured == true
    LaunchedEffect(context) {
        byokConfig = runCatching { ByokVault.getConfigAsync(context) }.getOrNull()
    }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                scope.launch {
                    byokConfig = runCatching { ByokVault.getConfigAsync(context) }.getOrNull()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var showAiMockModal by remember { mutableStateOf(false) }
    var isGeneratingAiMock by remember { mutableStateOf(false) }
    var aiMockError by remember { mutableStateOf<String?>(null) }
    var lastAiRequest by remember { mutableStateOf<AiMockRequest?>(null) }

    fun runAiMockGeneration(request: AiMockRequest) {
        val cfg = byokConfig ?: return
        lastAiRequest = request
        isGeneratingAiMock = true
        aiMockError = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                val resp = runCatching {
                    AiRestClient.generateStructuredJson(
                        config = cfg,
                        systemPrompt = "You are an exam question generator. Return strict JSON array only.",
                        userPrompt = AiMockGenerator.buildPrompt(request),
                        maxOutputTokens = 4096
                    )
                }.getOrElse {
                    return@withContext Result.failure(it)
                }
                if (!resp.ok) {
                    return@withContext Result.failure(IllegalStateException(resp.errorMessage.ifBlank { "Generation failed." }))
                }
                val parsed = AiMockGenerator.parseGeneratedQuestions(resp.text)
                if (parsed.isEmpty()) {
                    return@withContext Result.failure(IllegalStateException("AI returned no valid questions. Try again."))
                }
                val entity = AiMockGenerator.toMockTestEntity(request, parsed)
                val app = context.applicationContext as? LockedInApplication
                runCatching { app?.getContainer()?.mockTestRepository?.insert(entity) }
                Result.success(entity to parsed)
            }
            isGeneratingAiMock = false
            result.onSuccess { (entity, parsed) ->
                showAiMockModal = false
                selectedAnswers.clear()
                timePerQuestionMs.clear()
                activeQuestions = parsed
                activeMockTest = entity
                currentIndex = 0
                remainingSeconds = request.durationMin * 60
                phase = MockPhase.RUN
            }.onFailure { err ->
                aiMockError = err.message ?: "Failed to generate AI mock."
            }
        }
    }

    LaunchedEffect(Unit) {
        allQuestions = withContext(Dispatchers.IO) {
            val classConfig = ClassLevelFilter.readConfig(context)
            ClassLevelFilter.filterQuestions(
                runCatching { PyqBankStore.loadBundled(context) }.getOrDefault(emptyList()),
                classConfig
            )
        }
    }

    LaunchedEffect(initialResultTestId) {
        if (initialResultTestId != null) {
            val app = context.applicationContext as? LockedInApplication ?: return@LaunchedEffect
            val loaded = withContext(Dispatchers.IO) {
                val container = app.getContainer()
                val mock = container.mockTestRepository.getById(initialResultTestId)
                val result = container.mockResultRepository.getByMockTestId(initialResultTestId)
                mock to result
            }
            val mock = loaded.first
            val result = loaded.second
            if (mock != null && result != null) {
                val perChapter = MockTestEngine.parsePerChapterJson(result.perChapterJson)
                val perSubject = MockTestEngine.buildSubjectBreakdown(perChapter)
                val pct = if (result.maxScore > 0) ((result.totalScore * 100.0) / result.maxScore).toInt() else 0
                activeMockTest = mock
                gradeResult = MockGradeResult(
                    resultEntity = result,
                    totalScore = result.totalScore,
                    maxScore = result.maxScore,
                    accuracyPct = pct,
                    perChapter = perChapter,
                    perSubject = perSubject,
                    wrongQuestionIds = result.wrongQuestionIds,
                    elapsedSeconds = MockTestEngine.elapsedSecondsFromResult(result).toInt()
                )
                phase = MockPhase.RESULT
            }
        }
    }

    fun recordCurrentQuestionElapsed() {
        val currentQ = activeQuestions.getOrNull(currentIndex) ?: return
        val now = System.currentTimeMillis()
        if (questionEnteredAtMs > 0L && now > questionEnteredAtMs) {
            val prev = timePerQuestionMs[currentQ.id] ?: 0L
            timePerQuestionMs[currentQ.id] = prev + (now - questionEnteredAtMs)
        }
        questionEnteredAtMs = now
    }

    fun submitMock() {
        val mock = activeMockTest ?: return
        if (isSubmitting) return
        isSubmitting = true
        recordCurrentQuestionElapsed()
        val answersSnapshot = selectedAnswers.toMap()
        val timesSnapshot = timePerQuestionMs.toMap()
        val questionsSnapshot = activeQuestions
        scope.launch {
            val app = context.applicationContext as? LockedInApplication
            val graded = withContext(Dispatchers.IO) {
                if (app != null) {
                    MockTestEngine.submitMockToRoom(
                        container = app.getContainer(),
                        mockTest = mock,
                        questions = questionsSnapshot,
                        answers = answersSnapshot,
                        timePerQuestionMs = timesSnapshot
                    )
                } else {
                    MockTestEngine.grade(
                        mockTestId = mock.id,
                        questions = questionsSnapshot,
                        answers = answersSnapshot,
                        timePerQuestionMs = timesSnapshot
                    )
                }
            }
            gradeResult = graded
            EconomyAndPetStore.setPetMood(PetMood.PROUD)
            isSubmitting = false
            phase = MockPhase.RESULT
        }
    }

    LaunchedEffect(phase, activeMockTest?.id) {
        if (phase != MockPhase.RUN) return@LaunchedEffect
        questionEnteredAtMs = System.currentTimeMillis()
        while (remainingSeconds > 0 && phase == MockPhase.RUN) {
            delay(1000L)
            remainingSeconds--
            if (remainingSeconds == 0) {
                submitMock()
            }
        }
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = palette.surface0
    ) {
        when (phase) {
            MockPhase.START -> MockStartContent(
                examType = examType,
                defaultExamLabel = defaultExamLabel,
                durationMin = durationMin,
                questionCount = questionCount,
                subjectFilter = subjectFilter,
                availableCount = allQuestions.size,
                errorMessage = errorMessage,
                hasByokKey = hasByokKey,
                onExamTypeChange = { examType = it },
                onDurationChange = { durationMin = it },
                onQuestionCountChange = { questionCount = it },
                onSubjectFilterChange = { subjectFilter = it },
                onBack = onClose,
                onGenerateAiMock = {
                    scope.launch {
                        byokConfig = runCatching { ByokVault.getConfigAsync(context) }.getOrNull()
                        showAiMockModal = true
                    }
                },
                onStart = {
                    val config = MockTestConfig(
                        examType = examType,
                        durationMin = durationMin,
                        questionCount = questionCount,
                        subjectFilter = subjectFilter.takeUnless { it == "All" }
                    )
                    val picked = MockTestEngine.selectQuestions(allQuestions, config)
                    if (picked.isEmpty()) {
                        errorMessage = "No questions available for this filter."
                        return@MockStartContent
                    }
                    errorMessage = null
                    val entity = MockTestEngine.createMockTestEntity(config, picked)
                    selectedAnswers.clear()
                    timePerQuestionMs.clear()
                    activeQuestions = picked
                    activeMockTest = entity
                    currentIndex = 0
                    remainingSeconds = durationMin * 60
                    phase = MockPhase.RUN
                    scope.launch(Dispatchers.IO) {
                        val app = context.applicationContext as? LockedInApplication
                        runCatching { app?.getContainer()?.mockTestRepository?.insert(entity) }
                    }
                }
            )

            MockPhase.RUN -> MockRunContent(
                mockName = activeMockTest?.name ?: "Mock Test",
                questions = activeQuestions,
                currentIndex = currentIndex,
                selectedAnswers = selectedAnswers,
                remainingSeconds = remainingSeconds,
                isSubmitting = isSubmitting,
                onSelectOption = { qId, optIndex -> selectedAnswers[qId] = optIndex },
                onPrev = {
                    if (currentIndex > 0) {
                        recordCurrentQuestionElapsed()
                        currentIndex--
                    }
                },
                onNext = {
                    if (currentIndex < activeQuestions.lastIndex) {
                        recordCurrentQuestionElapsed()
                        currentIndex++
                    }
                },
                onJumpClick = { showJumpGrid = true },
                onSubmitClick = { showSubmitConfirm = true },
                onClose = { showSubmitConfirm = true }
            )

            MockPhase.RESULT -> {
                val res = gradeResult
                if (res != null) {
                    MockResultContent(
                        mockName = activeMockTest?.name ?: "Mock Test",
                        result = res,
                        isAiGenerated = activeMockTest?.examType?.contains(AiMockGenerator.SOURCE_AI_GENERATED) == true,
                        onRetake = {
                            phase = MockPhase.START
                            gradeResult = null
                        },
                        onBackHome = onClose,
                        onReviseWeak = {
                            val weak = MockTestEngine.weakestChapters(res.perChapter, 5)
                                .map { it.chapter }
                            onReviseWeakChapters(weak)
                        }
                    )
                }
            }
        }
    }

    if (showJumpGrid) {
        GlassAlertDialog(
            onDismissRequest = { showJumpGrid = false },
            title = { Text("Jump to question") },
            text = {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(5),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.height(260.dp)
                ) {
                    itemsIndexed(activeQuestions) { idx, q ->
                        val answered = selectedAnswers.containsKey(q.id)
                        val isCurrent = idx == currentIndex
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(Dimens.radiusSm))
                                .background(
                                    when {
                                        isCurrent -> palette.primary
                                        answered -> EmeraldFocus.copy(alpha = 0.25f)
                                        else -> SlateBorder.copy(alpha = 0.2f)
                                    }
                                )
                                .border(
                                    1.dp,
                                    if (isCurrent) palette.primaryBright else SlateBorder.copy(alpha = 0.4f),
                                    RoundedCornerShape(Dimens.radiusSm)
                                )
                                .hapticClickable {
                                    recordCurrentQuestionElapsed()
                                    currentIndex = idx
                                    showJumpGrid = false
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${idx + 1}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isCurrent) Color.White else TextPrimary
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showJumpGrid = false }) { Text("Close") }
            }
        )
    }

    if (showSubmitConfirm) {
        val answered = selectedAnswers.size
        GlassAlertDialog(
            onDismissRequest = { showSubmitConfirm = false },
            title = { Text("Submit mock test?") },
            text = {
                Text("Answered $answered / ${activeQuestions.size} questions. Unanswered count as wrong.")
            },
            confirmButton = {
                Button(onClick = {
                    showSubmitConfirm = false
                    submitMock()
                }) { Text("Submit") }
            },
            dismissButton = {
                TextButton(onClick = { showSubmitConfirm = false }) { Text("Keep going") }
            }
        )
    }

    if (showAiMockModal) {
        AiMockConfigDialog(
            examLabel = defaultExamLabel,
            allQuestions = allQuestions,
            isGenerating = isGeneratingAiMock,
            onDismiss = { if (!isGeneratingAiMock) showAiMockModal = false },
            onGenerate = { req -> runAiMockGeneration(req) }
        )
    }

    aiMockError?.let { err ->
        GlassAlertDialog(
            onDismissRequest = { aiMockError = null },
            title = { Text("AI Mock Generation Failed") },
            text = { Text(err) },
            confirmButton = {
                Button(onClick = {
                    val req = lastAiRequest
                    aiMockError = null
                    if (req != null) runAiMockGeneration(req)
                }) { Text("Retry") }
            },
            dismissButton = {
                TextButton(onClick = { aiMockError = null }) { Text("Close") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MockStartContent(
    examType: String,
    defaultExamLabel: String,
    durationMin: Int,
    questionCount: Int,
    subjectFilter: String,
    availableCount: Int,
    errorMessage: String?,
    hasByokKey: Boolean,
    onExamTypeChange: (String) -> Unit,
    onDurationChange: (Int) -> Unit,
    onQuestionCountChange: (Int) -> Unit,
    onSubjectFilterChange: (String) -> Unit,
    onBack: () -> Unit,
    onGenerateAiMock: () -> Unit,
    onStart: () -> Unit
) {
    val palette = LocalLockedInPalette.current
    val examOptions = remember(defaultExamLabel) {
        listOf(defaultExamLabel, "JEE Main", "JEE Advanced", "NEET").distinct()
    }
    val durationOptions = listOf(60, 120, 180)
    val countOptions = listOf(30, 60, 90, 0) // 0 = all
    val subjectOptions = listOf("All", "Physics", "Chemistry", "Maths", "Biology")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = TextPrimary)
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = "Mock Test",
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
        }

        Text(
            text = "Full-length timed test using your offline PYQ bank ($availableCount questions loaded). Results feed chapter accuracy and readiness.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )

        MockOptionGroup("Exam type") {
            examOptions.forEach { option ->
                FilterChip(
                    selected = examType == option,
                    onClick = { onExamTypeChange(option) },
                    label = { Text(option) }
                )
            }
        }

        MockOptionGroup("Duration") {
            durationOptions.forEach { min ->
                FilterChip(
                    selected = durationMin == min,
                    onClick = { onDurationChange(min) },
                    label = { Text("${min}m") }
                )
            }
        }

        MockOptionGroup("Questions") {
            countOptions.forEach { cnt ->
                FilterChip(
                    selected = questionCount == cnt,
                    onClick = { onQuestionCountChange(cnt) },
                    label = { Text(if (cnt == 0) "All" else "$cnt") }
                )
            }
        }

        MockOptionGroup("Subject") {
            subjectOptions.forEach { subj ->
                FilterChip(
                    selected = subjectFilter == subj,
                    onClick = { onSubjectFilterChange(subj) },
                    label = { Text(subj) }
                )
            }
        }

        errorMessage?.let {
            Text(text = it, color = CrimsonAlert, style = MaterialTheme.typography.bodyMedium)
        }

        Spacer(Modifier.height(8.dp))
        Button(
            onClick = onStart,
            enabled = availableCount > 0,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(Dimens.radiusMd),
            colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null) // decorative
            Spacer(Modifier.width(8.dp))
            Text("Start Mock Test", fontWeight = FontWeight.SemiBold)
        }
        TooltipBox(
            positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
            tooltip = {
                if (!hasByokKey) {
                    PlainTooltip { Text("Add Sensei key in Settings") }
                }
            },
            state = rememberTooltipState(),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = onGenerateAiMock,
                enabled = hasByokKey,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(Dimens.radiusMd)
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null) // decorative
                Spacer(Modifier.width(8.dp))
                Text("Generate AI mock", fontWeight = FontWeight.Medium)
            }
        }
        if (!hasByokKey) {
            Text(
                text = "Add Sensei key in Settings to generate AI mocks.",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }
    }
}

@Composable
private fun AiMockConfigDialog(
    examLabel: String,
    allQuestions: List<PyqQuestion>,
    isGenerating: Boolean,
    onDismiss: () -> Unit,
    onGenerate: (AiMockRequest) -> Unit
) {
    var subject by remember { mutableStateOf("All") }
    var chapter by remember { mutableStateOf("") }
    var count by remember { mutableIntStateOf(15) }
    var difficulty by remember { mutableStateOf("Medium") }
    var duration by remember { mutableIntStateOf(30) }

    val subjectOptions = listOf("All", "Physics", "Chemistry", "Maths", "Biology")
    val countOptions = listOf(15, 30, 60)
    val difficultyOptions = listOf("Easy", "Medium", "Hard")
    val durationOptions = listOf(30, 60, 90, 180)
    val chapterSuggestions = remember(allQuestions, subject) {
        allQuestions
            .filter { subject == "All" || it.subject.equals(subject, ignoreCase = true) }
            .map { it.chapter }
            .distinct()
            .sorted()
            .take(12)
    }

    var dialogEntered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { dialogEntered = true }
    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Generate AI mock") },
        text = {
            app.omkar.lockedin.nativeui.ui.theme.DialogScaleEntry(visible = dialogEntered) {
            if (isGenerating) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(vertical = 12.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                    Text("Generating $count questions…", style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MockOptionGroup("Subject") {
                        subjectOptions.forEach { s ->
                            FilterChip(selected = subject == s, onClick = { subject = s }, label = { Text(s) })
                        }
                    }
                    OutlinedTextField(
                        value = chapter,
                        onValueChange = { chapter = it },
                        label = { Text("Chapter (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (chapterSuggestions.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            chapterSuggestions.forEach { ch ->
                                FilterChip(
                                    selected = chapter.equals(ch, ignoreCase = true),
                                    onClick = { chapter = if (chapter == ch) "" else ch },
                                    label = { Text(ch, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                )
                            }
                        }
                    }
                    MockOptionGroup("Count") {
                        countOptions.forEach { c ->
                            FilterChip(selected = count == c, onClick = { count = c }, label = { Text("$c") })
                        }
                    }
                    MockOptionGroup("Difficulty") {
                        difficultyOptions.forEach { d ->
                            FilterChip(selected = difficulty == d, onClick = { difficulty = d }, label = { Text(d) })
                        }
                    }
                    MockOptionGroup("Duration") {
                        durationOptions.forEach { m ->
                            FilterChip(selected = duration == m, onClick = { duration = m }, label = { Text("${m}m") })
                        }
                    }
                }
            }
            }
        },
        confirmButton = {
            Button(
                enabled = !isGenerating,
                onClick = {
                    onGenerate(
                        AiMockRequest(
                            subject = subject,
                            chapter = chapter.trim(),
                            questionCount = count,
                            difficulty = difficulty,
                            durationMin = duration,
                            examLabel = examLabel
                        )
                    )
                }
            ) { Text("Generate") }
        },
        dismissButton = {
            TextButton(enabled = !isGenerating, onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun MockOptionGroup(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = TextSecondary
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun MockRunContent(
    mockName: String,
    questions: List<PyqQuestion>,
    currentIndex: Int,
    selectedAnswers: Map<String, Int>,
    remainingSeconds: Int,
    isSubmitting: Boolean,
    onSelectOption: (String, Int) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onJumpClick: () -> Unit,
    onSubmitClick: () -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalLockedInPalette.current
    val question = questions.getOrNull(currentIndex) ?: return
    val selectedOpt = selectedAnswers[question.id]
    val h = remainingSeconds / 3600
    val m = (remainingSeconds % 3600) / 60
    val s = remainingSeconds % 60
    val timerLabel = if (h > 0) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%02d:%02d", m, s)
    }
    val progress = if (questions.isNotEmpty()) (currentIndex + 1).toFloat() / questions.size else 0f

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = TextPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = mockName,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Q ${currentIndex + 1}/${questions.size} · ${selectedAnswers.size} answered",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(if (remainingSeconds < 300) CrimsonAlert.copy(alpha = 0.2f) else SlateElevated)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Rounded.Timer,
                    contentDescription = null,
                    tint = if (remainingSeconds < 300) CrimsonAlert else AmberStreak,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = timerLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (remainingSeconds < 300) CrimsonAlert else TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
            IconButton(onClick = onJumpClick) {
                Icon(Icons.Rounded.Apps, contentDescription = "Question grid", tint = TextPrimary)
            }
        }

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            color = palette.primary
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "${question.subject} · ${question.chapter}",
                style = MaterialTheme.typography.labelMedium,
                color = palette.primaryBright
            )
            Text(
                text = question.q,
                style = MaterialTheme.typography.bodyLarge,
                color = TextPrimary
            )

            question.opts.forEachIndexed { idx, opt ->
                val isSelected = selectedOpt == idx
                val shape = RoundedCornerShape(Dimens.radiusMd)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(
                            if (isSelected) palette.primary.copy(alpha = 0.22f) else SlateElevated
                        )
                        .border(
                            1.dp,
                            if (isSelected) palette.primaryBright else SlateBorder.copy(alpha = 0.45f),
                            shape
                        )
                        .hapticClickable { onSelectOption(question.id, idx) }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${('A' + idx)}.",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) palette.primaryBright else TextMuted,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = opt,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onPrev,
                enabled = currentIndex > 0,
                modifier = Modifier.weight(1f)
            ) { Text("Prev") }
            if (currentIndex < questions.lastIndex) {
                Button(
                    onClick = onNext,
                    modifier = Modifier.weight(1f)
                ) { Text("Next") }
            }
            Button(
                onClick = onSubmitClick,
                enabled = !isSubmitting,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldFocus),
                modifier = Modifier.weight(1f)
            ) { Text(if (isSubmitting) "Saving..." else "Submit") }
        }
    }
}

@Composable
private fun MockResultContent(
    mockName: String,
    result: MockGradeResult,
    isAiGenerated: Boolean = false,
    onRetake: () -> Unit,
    onBackHome: () -> Unit,
    onReviseWeak: () -> Unit
) {
    val palette = LocalLockedInPalette.current
    val weakest = remember(result) { MockTestEngine.weakestChapters(result.perChapter, 5) }
    var showResultTick by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(1200L)
        showResultTick = false
    }
    val scoreColor = when {
        result.accuracyPct >= 75 -> EmeraldFocus
        result.accuracyPct >= 45 -> AmberStreak
        else -> CrimsonAlert
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Mock Result",
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
            if (showResultTick) {
                app.omkar.lockedin.nativeui.ui.theme.SuccessTick(modifier = Modifier.size(28.dp))
            }
        }
        Text(text = mockName, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        if (isAiGenerated) {
            Text(
                text = AiMockGenerator.REVIEW_DISCLAIMER,
                style = MaterialTheme.typography.labelSmall,
                color = AmberStreak,
                modifier = Modifier
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(AmberStreak.copy(alpha = 0.14f))
                    .border(1.dp, AmberStreak.copy(alpha = 0.35f), RoundedCornerShape(Dimens.radiusSm))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Dimens.radiusMd))
                .background(SlateElevated)
                .border(1.dp, SlateBorder.copy(alpha = 0.5f), RoundedCornerShape(Dimens.radiusMd))
                .padding(16.dp)
        ) {
            Text(
                text = "${result.totalScore} / ${result.maxScore}",
                style = MaterialTheme.typography.displaySmall,
                color = scoreColor,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${result.accuracyPct}% accuracy · ${result.wrongQuestionIds.size} wrong",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            val calibration = remember(result.accuracyPct, result.elapsedSeconds) {
                app.omkar.lockedin.nativeui.data.MockCalibrationLogic.calibrate(
                    accuracyPct = result.accuracyPct,
                    elapsedSeconds = result.elapsedSeconds,
                    allowedSeconds = 3600
                )
            }
            Text(
                text = "Projected: ${calibration.projectedPct}% · speed: ${if (calibration.speedPenaltyPct >= 0) "+${calibration.speedPenaltyPct}" else "${calibration.speedPenaltyPct}"}%",
                style = MaterialTheme.typography.labelMedium,
                color = app.omkar.lockedin.nativeui.ui.theme.AiTutorColors.StepByStepCyan,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 4.dp)
            )
            app.omkar.lockedin.nativeui.ui.ai.SenseiMarkdownText(
                markdown = calibration.detail,
                textColor = TextSecondary
            )
            val shareCtx = LocalContext.current
            TextButton(
                onClick = {
                    val shareText = app.omkar.lockedin.nativeui.data.ShareInRouter.mockResultShareText(
                        scoreText = "${result.totalScore}/${result.maxScore}",
                        accuracyPct = result.accuracyPct
                    )
                    val sendIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(android.content.Intent.EXTRA_TEXT, shareText)
                    }
                    runCatching {
                        shareCtx.startActivity(android.content.Intent.createChooser(sendIntent, "Share result"))
                    }
                }
            ) {
                Text("Share result", color = scoreColor, fontWeight = FontWeight.SemiBold)
            }
        }

        if (result.perSubject.isNotEmpty()) {
            Text(
                text = "By subject",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold
            )
            result.perSubject.forEach { subj ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusSm))
                        .background(SlateElevated)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(subj.subject, color = TextPrimary, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "${subj.correct}/${subj.total} (${subj.accuracyPct}%)",
                        color = if (subj.accuracyPct >= 60) EmeraldFocus else AmberStreak,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        if (weakest.isNotEmpty()) {
            Text(
                text = "Weakest chapters",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold
            )
            weakest.forEach { ch ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusSm))
                        .background(SlateElevated)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ch.chapter, color = TextPrimary, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(ch.subject, color = TextMuted, style = MaterialTheme.typography.labelSmall)
                    }
                    Text(
                        "${ch.correct}/${ch.total} (${ch.accuracyPct}%)",
                        color = CrimsonAlert,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        Button(
            onClick = onReviseWeak,
            colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Revise weak chapters") }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(onClick = onRetake, modifier = Modifier.weight(1f)) { Text("Retake") }
            OutlinedButton(onClick = onBackHome, modifier = Modifier.weight(1f)) { Text("Back to home") }
        }
    }
}

/**
 * Reusable Mock History card for Insights (Milestone B1e).
 */
@Composable
fun MockHistorySection(
    onStartMock: () -> Unit,
    onOpenResult: (mockTestId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var items by remember { mutableStateOf<List<Pair<MockTestEntity, MockResultEntity?>>>(emptyList()) }
    val dateFmt = remember { SimpleDateFormat("dd MMM", Locale.getDefault()) }

    LaunchedEffect(Unit) {
        val app = context.applicationContext as? LockedInApplication ?: return@LaunchedEffect
        items = withContext(Dispatchers.IO) {
            runCatching {
                val container = app.getContainer()
                val tests = container.mockTestRepository.getAll().filter { it.submittedAt != null }
                val resultsByTest = container.mockResultRepository.getAll().associateBy { it.mockTestId }
                tests.map { it to resultsByTest[it.id] }
            }.getOrDefault(emptyList())
        }
    }

    val shape = RoundedCornerShape(Dimens.radiusMd)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(SlateElevated)
            .border(1.dp, SlateBorder.copy(alpha = 0.5f), shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Mock Tests",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
            TextButton(onClick = onStartMock) { Text("Start mock") }
        }

        if (items.isEmpty()) {
            Text(
                text = "No mocks submitted yet. Take a timed mock to benchmark readiness.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
        } else {
            items.take(8).forEach { (test, res) ->
                val scoreText = res?.let { "${it.totalScore}/${it.maxScore}" } ?: "—"
                val accPct = if (res != null && res.maxScore > 0) ((res.totalScore * 100.0) / res.maxScore).toInt() else 0
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusSm))
                        .background(SlateBorder.copy(alpha = 0.14f))
                        .hapticClickable { onOpenResult(test.id) }
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = test.examType,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = dateFmt.format(Date(test.submittedAt ?: test.startedAt)),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                    Text(
                        text = "$scoreText · $accPct%",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (accPct >= 60) EmeraldFocus else AmberStreak
                    )
                }
            }
        }
    }
}
